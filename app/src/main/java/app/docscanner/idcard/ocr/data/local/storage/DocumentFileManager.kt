package app.docscanner.idcard.ocr.data.local.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * OOM-safe local storage manager for scanned pages, thumbnails, and exported PDFs.
 * Keeps all user documents strictly in app-private scoped storage (zero external storage permissions).
 */
@Singleton
class DocumentFileManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val documentsDir: File
        get() = File(context.filesDir, "documents").apply { mkdirs() }

    private val exportsDir: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    private val shareCacheDir: File
        get() = File(context.cacheDir, "share").apply { mkdirs() }

    fun createPageFile(prefix: String = "page"): File =
        File(documentsDir, "${prefix}_${UUID.randomUUID()}.jpg")

    fun createExportPdfFile(safeBaseName: String): File {
        val sanitized = safeBaseName
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .ifBlank { "DocID_Scan_${System.currentTimeMillis()}" }
        val fileName = if (sanitized.endsWith(".pdf", ignoreCase = true)) sanitized else "$sanitized.pdf"
        return File(exportsDir, fileName)
    }

    /**
     * Decodes a Uri into a memory-safe, EXIF-rotated Bitmap bounded by [maxDimensionPx].
     */
    fun decodeSampledBitmapFromUri(uri: Uri, maxDimensionPx: Int = 2200): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                maxDimensionPx
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val exifRotation = readExifRotation(uri)
        return if (exifRotation != 0) {
            val matrix = Matrix().apply { postRotate(exifRotation.toFloat()) }
            val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            if (rotated != rawBitmap) rawBitmap.recycle()
            rotated
        } else {
            rawBitmap
        }
    }

    fun decodeSampledBitmapFromFile(filePath: String, maxDimensionPx: Int = 2200): Bitmap? {
        val file = File(filePath)
        if (!file.exists()) return null

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(filePath, boundsOptions)
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                maxDimensionPx
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(filePath, decodeOptions)
    }

    fun saveBitmapAsJpeg(bitmap: Bitmap, destination: File, quality: Int = 92): File {
        destination.parentFile?.mkdirs()
        FileOutputStream(destination).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 100), out)
        }
        return destination
    }

    fun generateThumbnail(sourceFilePath: String): String? {
        val bitmap = decodeSampledBitmapFromFile(sourceFilePath, maxDimensionPx = 480) ?: return null
        return try {
            val thumbFile = File(documentsDir, "thumb_${UUID.randomUUID()}.jpg")
            saveBitmapAsJpeg(bitmap, thumbFile, quality = 80)
            thumbFile.absolutePath
        } finally {
            bitmap.recycle()
        }
    }

    fun copyFileToUri(sourceFile: File, targetUri: Uri) {
        context.contentResolver.openOutputStream(targetUri)?.use { output ->
            sourceFile.inputStream().use { input ->
                input.copyTo(output)
            }
        }
    }

    fun deleteFileQuietly(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    fun calculateTotalStorageBytes(): Long {
        return folderSize(documentsDir) + folderSize(exportsDir) + folderSize(shareCacheDir)
    }

    fun clearExportAndShareCache(): Long {
        val freed = folderSize(exportsDir) + folderSize(shareCacheDir)
        exportsDir.listFiles()?.forEach { it.delete() }
        shareCacheDir.listFiles()?.forEach { it.delete() }
        return freed
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.listFiles()?.sumOf { file ->
            if (file.isDirectory) folderSize(file) else file.length()
        } ?: 0L
    }

    private fun readExifRotation(uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = maxOf(width, height)
        while (largest / inSampleSize > maxDim) {
            inSampleSize *= 2
        }
        return inSampleSize
    }
}
