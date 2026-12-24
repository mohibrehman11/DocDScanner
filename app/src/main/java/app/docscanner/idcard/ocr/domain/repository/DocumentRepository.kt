package app.docscanner.idcard.ocr.domain.repository

import android.graphics.Bitmap
import android.net.Uri
import app.docscanner.idcard.ocr.domain.model.DocumentCategory
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.PdfExportOptions
import app.docscanner.idcard.ocr.domain.model.ScannedDocument
import kotlinx.coroutines.flow.Flow
import java.io.File

interface DocumentRepository {
    fun observeDocuments(
        query: String = "",
        category: DocumentCategory = DocumentCategory.ALL
    ): Flow<List<ScannedDocument>>

    fun observeDocumentById(documentId: Long): Flow<ScannedDocument?>

    suspend fun getDocumentById(documentId: Long): ScannedDocument?

    suspend fun createDocumentFromImageUris(
        title: String,
        category: DocumentCategory,
        imageUris: List<Uri>,
        initialFilter: ImageFilter,
        isIdCard: Boolean = false,
        expiryDateMillis: Long? = null
    ): Long

    suspend fun createIdCardSheetDocument(
        title: String,
        frontUri: Uri,
        backUri: Uri?,
        watermarkText: String,
        expiryDateMillis: Long?
    ): Long

    suspend fun addPagesToDocument(
        documentId: Long,
        imageUris: List<Uri>,
        initialFilter: ImageFilter
    )

    suspend fun renameDocument(documentId: Long, newTitle: String)

    suspend fun updateCategory(documentId: Long, category: DocumentCategory)

    suspend fun updateExpiryDate(documentId: Long, expiryDateMillis: Long?)

    suspend fun deleteDocument(documentId: Long)

    suspend fun applyFilterToPage(pageId: Long, filter: ImageFilter)

    suspend fun rotatePage(pageId: Long, deltaDegrees: Int = 90)

    suspend fun applySignatureToPage(pageId: Long, signatureBitmap: Bitmap)

    suspend fun deletePage(pageId: Long)

    suspend fun reorderPages(documentId: Long, orderedPageIds: List<Long>)

    suspend fun runOcrOnPage(pageId: Long): String

    suspend fun updatePageOcrText(pageId: Long, editedText: String)

    suspend fun exportDocumentToPdf(
        documentId: Long,
        options: PdfExportOptions
    ): File

    suspend fun mergeDocumentsToPdf(
        documentIds: List<Long>,
        options: PdfExportOptions
    ): File

    suspend fun copyFileToUri(sourceFile: File, targetUri: Uri)

    suspend fun calculateStorageUsageBytes(): Long

    suspend fun clearExportCache(): Long
}
