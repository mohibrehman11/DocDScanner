package app.docscanner.idcard.ocr.presentation.detail

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.PdfExportOptions
import app.docscanner.idcard.ocr.domain.model.ScannedDocument
import app.docscanner.idcard.ocr.domain.repository.DocumentRepository
import app.docscanner.idcard.ocr.domain.repository.SettingsRepository
import app.docscanner.idcard.ocr.domain.usecase.ExportPdfUseCase
import app.docscanner.idcard.ocr.domain.usecase.RunOcrUseCase
import app.docscanner.idcard.ocr.util.CrashReporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class DocumentDetailUiState(
    val document: ScannedDocument? = null,
    val isProcessing: Boolean = false,
    val ocrPageId: Long? = null,
    val ocrText: String = "",
    val isRunningOcr: Boolean = false,
    val showOcrSheet: Boolean = false
)

sealed interface DocumentDetailEvent {
    data class PdfExportReady(val file: File, val title: String, val saveToDevice: Boolean) : DocumentDetailEvent
    data class ShowMessage(val message: String) : DocumentDetailEvent
    data object DocumentDeleted : DocumentDetailEvent
}

@HiltViewModel
class DocumentDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val documentRepository: DocumentRepository,
    private val settingsRepository: SettingsRepository,
    private val runOcrUseCase: RunOcrUseCase,
    private val exportPdfUseCase: ExportPdfUseCase,
    private val crashReporter: CrashReporter
) : ViewModel() {

    private val documentId: Long = checkNotNull(savedStateHandle.get<Long>("documentId"))

    private val isProcessing = MutableStateFlow(false)
    private val ocrPageId = MutableStateFlow<Long?>(null)
    private val ocrText = MutableStateFlow("")
    private val isRunningOcr = MutableStateFlow(false)
    private val showOcrSheet = MutableStateFlow(false)

    private val _events = MutableSharedFlow<DocumentDetailEvent>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<DocumentDetailUiState> = combine(
        documentRepository.observeDocumentById(documentId),
        isProcessing,
        ocrPageId,
        ocrText,
        combine(isRunningOcr, showOcrSheet) { r, s -> r to s }
    ) { doc, busy, pageId, text, (runningOcr, showSheet) ->
        DocumentDetailUiState(
            document = doc,
            isProcessing = busy,
            ocrPageId = pageId,
            ocrText = text,
            isRunningOcr = runningOcr,
            showOcrSheet = showSheet
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DocumentDetailUiState()
    )

    fun renameDocument(newTitle: String) {
        viewModelScope.launch {
            documentRepository.renameDocument(documentId, newTitle)
            _events.emit(DocumentDetailEvent.ShowMessage("Renamed"))
        }
    }

    fun appendScannedPages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            isProcessing.value = true
            runCatching {
                val filter = settingsRepository.settings.first().defaultFilter
                documentRepository.addPagesToDocument(documentId, uris, filter)
            }.onSuccess {
                _events.emit(DocumentDetailEvent.ShowMessage("Added ${uris.size} page(s)"))
            }.onFailure { err ->
                crashReporter.recordNonFatal("detail_append_pages", err)
                _events.emit(DocumentDetailEvent.ShowMessage("Failed to add pages"))
            }
            isProcessing.value = false
        }
    }

    fun applyFilter(pageId: Long, filter: ImageFilter) {
        viewModelScope.launch {
            isProcessing.value = true
            runCatching {
                documentRepository.applyFilterToPage(pageId, filter)
            }.onFailure { err ->
                crashReporter.recordNonFatal("detail_apply_filter", err)
                _events.emit(DocumentDetailEvent.ShowMessage("Filter failed"))
            }
            isProcessing.value = false
        }
    }

    fun rotatePage(pageId: Long) {
        viewModelScope.launch {
            isProcessing.value = true
            runCatching {
                documentRepository.rotatePage(pageId, 90)
            }.onFailure { err ->
                crashReporter.recordNonFatal("detail_rotate_page", err)
                _events.emit(DocumentDetailEvent.ShowMessage("Rotation failed"))
            }
            isProcessing.value = false
        }
    }

    fun applySignature(pageId: Long, signatureBitmap: Bitmap) {
        viewModelScope.launch {
            isProcessing.value = true
            runCatching {
                documentRepository.applySignatureToPage(pageId, signatureBitmap)
            }.onSuccess {
                _events.emit(DocumentDetailEvent.ShowMessage("Signature applied"))
            }.onFailure { err ->
                crashReporter.recordNonFatal("detail_apply_signature", err)
                _events.emit(DocumentDetailEvent.ShowMessage("Could not apply signature"))
            }
            signatureBitmap.recycle()
            isProcessing.value = false
        }
    }

    fun movePage(currentIndex: Int, delta: Int) {
        val pages = uiState.value.document?.pages ?: return
        val targetIndex = currentIndex + delta
        if (targetIndex !in pages.indices) return
        val mutable = pages.map { it.id }.toMutableList()
        val moved = mutable.removeAt(currentIndex)
        mutable.add(targetIndex, moved)
        viewModelScope.launch {
            documentRepository.reorderPages(documentId, mutable)
        }
    }

    fun deletePage(pageId: Long) {
        val pageCount = uiState.value.document?.pageCount ?: 0
        viewModelScope.launch {
            isProcessing.value = true
            documentRepository.deletePage(pageId)
            isProcessing.value = false
            if (pageCount <= 1) {
                _events.emit(DocumentDetailEvent.DocumentDeleted)
            } else {
                _events.emit(DocumentDetailEvent.ShowMessage("Page deleted"))
            }
        }
    }

    fun openOcrForPage(pageId: Long, existingText: String) {
        ocrPageId.value = pageId
        ocrText.value = existingText
        showOcrSheet.value = true
        if (existingText.isBlank()) {
            runOcr(pageId)
        }
    }

    fun runOcr(pageId: Long) {
        viewModelScope.launch {
            isRunningOcr.value = true
            runCatching {
                runOcrUseCase.extractForPage(pageId)
            }.onSuccess { extracted ->
                ocrText.value = extracted
                if (extracted.isBlank()) {
                    _events.emit(DocumentDetailEvent.ShowMessage("No readable text found on this page"))
                }
            }.onFailure { err ->
                crashReporter.recordNonFatal("detail_ocr_extract", err)
                _events.emit(DocumentDetailEvent.ShowMessage("Offline OCR failed"))
            }
            isRunningOcr.value = false
        }
    }

    fun onOcrTextChanged(newText: String) {
        ocrText.value = newText
    }

    fun saveEditedOcrText() {
        val pageId = ocrPageId.value ?: return
        viewModelScope.launch {
            runOcrUseCase.saveEditedText(pageId, ocrText.value)
            showOcrSheet.value = false
            _events.emit(DocumentDetailEvent.ShowMessage("OCR text saved & indexed for search"))
        }
    }

    fun dismissOcrSheet() {
        showOcrSheet.value = false
    }

    fun exportPdf(options: PdfExportOptions, saveToDevice: Boolean) {
        viewModelScope.launch {
            isProcessing.value = true
            runCatching {
                exportPdfUseCase.exportSingle(documentId, options)
            }.onSuccess { file ->
                crashReporter.logBreadcrumb("pdf_export_success")
                _events.emit(
                    DocumentDetailEvent.PdfExportReady(
                        file = file,
                        title = options.fileName,
                        saveToDevice = saveToDevice
                    )
                )
            }.onFailure { err ->
                crashReporter.recordNonFatal("detail_pdf_export", err)
                _events.emit(
                    DocumentDetailEvent.ShowMessage(err.localizedMessage ?: "PDF export failed")
                )
            }
            isProcessing.value = false
        }
    }

    fun saveExportedFileToUri(file: File, targetUri: Uri) {
        viewModelScope.launch {
            runCatching {
                exportPdfUseCase.saveToDeviceUri(file, targetUri)
            }.onSuccess {
                _events.emit(DocumentDetailEvent.ShowMessage("PDF saved to device storage"))
            }.onFailure { err ->
                crashReporter.recordNonFatal("detail_pdf_save_saf", err)
                _events.emit(DocumentDetailEvent.ShowMessage("Failed to save PDF"))
            }
        }
    }
}
