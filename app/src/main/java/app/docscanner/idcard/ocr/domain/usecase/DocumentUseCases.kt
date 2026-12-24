package app.docscanner.idcard.ocr.domain.usecase

import android.net.Uri
import app.docscanner.idcard.ocr.domain.model.DocumentCategory
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.PdfExportOptions
import app.docscanner.idcard.ocr.domain.model.ScannedDocument
import app.docscanner.idcard.ocr.domain.repository.DocumentRepository
import app.docscanner.idcard.ocr.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import java.io.File
import javax.inject.Inject

class ObserveDocumentsUseCase @Inject constructor(
    private val repository: DocumentRepository
) {
    operator fun invoke(
        query: String = "",
        category: DocumentCategory = DocumentCategory.ALL
    ): Flow<List<ScannedDocument>> = repository.observeDocuments(query, category)
}

class CreateDocumentUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val settingsRepository: SettingsRepository
) {
    suspend fun fromScannedUris(
        title: String,
        category: DocumentCategory,
        imageUris: List<Uri>,
        initialFilter: ImageFilter,
        isIdCard: Boolean = false,
        expiryDateMillis: Long? = null
    ): Long {
        val id = documentRepository.createDocumentFromImageUris(
            title = title,
            category = category,
            imageUris = imageUris,
            initialFilter = initialFilter,
            isIdCard = isIdCard,
            expiryDateMillis = expiryDateMillis
        )
        settingsRepository.incrementCompletedScanCount()
        return id
    }

    suspend fun fromIdCardSides(
        title: String,
        frontUri: Uri,
        backUri: Uri?,
        watermarkText: String,
        expiryDateMillis: Long?
    ): Long {
        val id = documentRepository.createIdCardSheetDocument(
            title = title,
            frontUri = frontUri,
            backUri = backUri,
            watermarkText = watermarkText,
            expiryDateMillis = expiryDateMillis
        )
        settingsRepository.incrementCompletedScanCount()
        return id
    }
}

class RunOcrUseCase @Inject constructor(
    private val repository: DocumentRepository
) {
    suspend fun extractForPage(pageId: Long): String = repository.runOcrOnPage(pageId)

    suspend fun saveEditedText(pageId: Long, text: String) =
        repository.updatePageOcrText(pageId, text)
}

class ExportPdfUseCase @Inject constructor(
    private val repository: DocumentRepository
) {
    suspend fun exportSingle(documentId: Long, options: PdfExportOptions): File =
        repository.exportDocumentToPdf(documentId, options)

    suspend fun mergeMultiple(documentIds: List<Long>, options: PdfExportOptions): File =
        repository.mergeDocumentsToPdf(documentIds, options)

    suspend fun saveToDeviceUri(sourceFile: File, targetUri: Uri) =
        repository.copyFileToUri(sourceFile, targetUri)
}
