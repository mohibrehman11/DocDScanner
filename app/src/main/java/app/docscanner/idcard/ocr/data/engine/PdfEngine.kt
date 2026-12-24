package app.docscanner.idcard.ocr.data.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import app.docscanner.idcard.ocr.data.local.storage.DocumentFileManager
import app.docscanner.idcard.ocr.domain.model.PdfExportOptions
import app.docscanner.idcard.ocr.domain.model.PdfPageSize
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/**
 * Clean, zero-forced-watermark PDF engine built on PdfBox-Android.
 * Supports compression presets (for government/job portal size limits), A4/Letter/Fit layouts,
 * optional user-chosen security watermarks, and multi-document merging.
 */
@Singleton
class PdfEngine @Inject constructor(
    private val fileManager: DocumentFileManager,
    private val imageFilterEngine: ImageFilterEngine
) {
    suspend fun createPdfFromImagePaths(
        imagePaths: List<String>,
        options: PdfExportOptions
    ): File = withContext(Dispatchers.IO) {
        require(imagePaths.isNotEmpty()) { "At least one page is required to create a PDF." }

        val outputFile = fileManager.createExportPdfFile(options.fileName)
        val qualityFloat = (options.compression.jpegQuality / 100f).coerceIn(0.35f, 1.0f)

        PDDocument().use { pdDocument ->
            for (path in imagePaths) {
                val decoded = fileManager.decodeSampledBitmapFromFile(
                    filePath = path,
                    maxDimensionPx = options.compression.maxDimensionPx
                ) ?: continue

                val pageBitmap = prepareBitmapForPdf(decoded, options.customWatermark)
                try {
                    val pageRect = when (options.pageSize) {
                        PdfPageSize.A4 -> PDRectangle.A4
                        PdfPageSize.LETTER -> PDRectangle.LETTER
                        PdfPageSize.FIT_IMAGE -> PDRectangle(
                            pageBitmap.width.toFloat(),
                            pageBitmap.height.toFloat()
                        )
                    }

                    val pdPage = PDPage(pageRect)
                    pdDocument.addPage(pdPage)

                    val pdImage = JPEGFactory.createFromImage(pdDocument, pageBitmap, qualityFloat)
                    val margin = if (options.pageSize == PdfPageSize.FIT_IMAGE) 0f else 18f
                    val availableW = (pageRect.width - margin * 2).coerceAtLeast(1f)
                    val availableH = (pageRect.height - margin * 2).coerceAtLeast(1f)

                    val scale = min(
                        availableW / pageBitmap.width.coerceAtLeast(1),
                        availableH / pageBitmap.height.coerceAtLeast(1)
                    )
                    val drawW = pageBitmap.width * scale
                    val drawH = pageBitmap.height * scale
                    val x = (pageRect.width - drawW) / 2f
                    val y = (pageRect.height - drawH) / 2f

                    PDPageContentStream(pdDocument, pdPage).use { content ->
                        content.drawImage(pdImage, x, y, drawW, drawH)
                    }
                } finally {
                    if (pageBitmap !== decoded) pageBitmap.recycle()
                    decoded.recycle()
                }
            }
            pdDocument.save(outputFile)
        }
        outputFile
    }

    private fun prepareBitmapForPdf(source: Bitmap, customWatermark: String): Bitmap {
        if (customWatermark.isBlank()) return source
        val copy = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(copy)
        imageFilterEngine.drawDiagonalWatermark(canvas, copy.width, copy.height, customWatermark.trim())
        return copy
    }
}
