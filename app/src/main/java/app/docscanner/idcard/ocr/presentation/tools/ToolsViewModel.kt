package app.docscanner.idcard.ocr.presentation.tools

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.docscanner.idcard.ocr.domain.model.CompressionPreset
import app.docscanner.idcard.ocr.domain.model.PdfExportOptions
import app.docscanner.idcard.ocr.domain.model.ScannedDocument
import app.docscanner.idcard.ocr.domain.repository.DocumentRepository
import app.docscanner.idcard.ocr.domain.usecase.ExportPdfUseCase
import app.docscanner.idcard.ocr.domain.usecase.ObserveDocumentsUseCase
import app.docscanner.idcard.ocr.util.CrashReporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class ToolsUiState(
    val documents: List<ScannedDocument> = emptyList(),
    val selectedIdsForMerge: Set<Long> = emptySet(),
    val mergeCompression: CompressionPreset = CompressionPreset.HIGH,
    val storageUsageBytes: Long = 0L,
    val isBusy: Boolean = false
)

sealed interface ToolsEvent {
    data class MergedPdfReady(val pdfFile: File, val title: String) : ToolsEvent
    data class Message(val text: String) : ToolsEvent
}

@HiltViewModel
class ToolsViewModel @Inject constructor(
    observeDocumentsUseCase: ObserveDocumentsUseCase,
    private val exportPdfUseCase: ExportPdfUseCase,
    private val documentRepository: DocumentRepository,
    private val crashReporter: CrashReporter
) : ViewModel() {

    private val selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    private val compression = MutableStateFlow(CompressionPreset.HIGH)
    private val storageBytes = MutableStateFlow(0L)
    private val isBusy = MutableStateFlow(false)

    private val _events = MutableSharedFlow<ToolsEvent>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<ToolsUiState> = combine(
        observeDocumentsUseCase(),
        selectedIds,
        compression,
        storageBytes,
        isBusy
    ) { docs, selected, comp, bytes, busy ->
        ToolsUiState(
            documents = docs,
            selectedIdsForMerge = selected,
            mergeCompression = comp,
            storageUsageBytes = bytes,
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ToolsUiState()
    )

    init {
        refreshStorageUsage()
    }

    fun refreshStorageUsage() {
        viewModelScope.launch {
            storageBytes.value = documentRepository.calculateStorageUsageBytes()
        }
    }

    fun toggleSelectForMerge(docId: Long) {
        val current = selectedIds.value
        selectedIds.value = if (docId in current) current - docId else current + docId
    }

    fun setMergeCompression(preset: CompressionPreset) {
        compression.value = preset
    }

    fun mergeSelectedDocuments() {
        val ids = selectedIds.value.toList()
        if (ids.size < 2) return
        viewModelScope.launch {
            isBusy.value = true
            runCatching {
                val stamp = SimpleDateFormat("ddMMM_HHmm", Locale.getDefault()).format(Date())
                val fileName = "Merged_DocID_$stamp"
                val file = exportPdfUseCase.mergeMultiple(
                    documentIds = ids,
                    options = PdfExportOptions(
                        fileName = fileName,
                        compression = compression.value
                    )
                )
                file to fileName
            }.onSuccess { (file, name) ->
                crashReporter.logBreadcrumb("tools_pdf_merge_success")
                selectedIds.value = emptySet()
                refreshStorageUsage()
                _events.emit(ToolsEvent.MergedPdfReady(file, name))
            }.onFailure { err ->
                crashReporter.recordNonFatal("tools_pdf_merge", err)
                _events.emit(ToolsEvent.Message(err.localizedMessage ?: "Merge failed"))
            }
            isBusy.value = false
        }
    }

    fun saveMergedPdfToDevice(file: File, targetUri: Uri) {
        viewModelScope.launch {
            runCatching {
                exportPdfUseCase.saveToDeviceUri(file, targetUri)
            }.onSuccess {
                _events.emit(ToolsEvent.Message("Merged PDF saved to device"))
            }.onFailure { err ->
                crashReporter.recordNonFatal("tools_pdf_save_saf", err)
                _events.emit(ToolsEvent.Message("Unable to save PDF"))
            }
        }
    }

    fun clearExportCache() {
        viewModelScope.launch {
            val freed = documentRepository.clearExportCache()
            refreshStorageUsage()
            _events.emit(ToolsEvent.Message("Cleared ${freed / 1024} KB of temporary exports"))
        }
    }
}
