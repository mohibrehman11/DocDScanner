package app.docscanner.idcard.ocr.presentation.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.docscanner.idcard.ocr.domain.model.DocumentCategory
import app.docscanner.idcard.ocr.domain.model.ScannedDocument
import app.docscanner.idcard.ocr.domain.repository.DocumentRepository
import app.docscanner.idcard.ocr.domain.repository.SettingsRepository
import app.docscanner.idcard.ocr.domain.usecase.CreateDocumentUseCase
import app.docscanner.idcard.ocr.domain.usecase.ObserveDocumentsUseCase
import app.docscanner.idcard.ocr.util.CrashReporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

data class HomeUiState(
    val documents: List<ScannedDocument> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: DocumentCategory = DocumentCategory.ALL,
    val isImporting: Boolean = false
)

sealed interface HomeEvent {
    data class OpenDocument(val documentId: Long) : HomeEvent
    data class ShowMessage(val message: String) : HomeEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val observeDocumentsUseCase: ObserveDocumentsUseCase,
    private val createDocumentUseCase: CreateDocumentUseCase,
    private val documentRepository: DocumentRepository,
    private val settingsRepository: SettingsRepository,
    private val crashReporter: CrashReporter
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow(DocumentCategory.ALL)
    private val isImporting = MutableStateFlow(false)

    private val _events = MutableSharedFlow<HomeEvent>()
    val events = _events.asSharedFlow()

    private val documentsFlow = combine(searchQuery, selectedCategory) { q, cat -> q to cat }
        .flatMapLatest { (q, cat) -> observeDocumentsUseCase(q, cat) }

    val uiState: StateFlow<HomeUiState> = combine(
        documentsFlow,
        searchQuery,
        selectedCategory,
        isImporting
    ) { docs, q, cat, importing ->
        HomeUiState(
            documents = docs,
            searchQuery = q,
            selectedCategory = cat,
            isImporting = importing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onCategorySelected(category: DocumentCategory) {
        selectedCategory.value = category
    }

    fun onScannedPagesReceived(uris: List<Uri>, prefix: String = "Doc") {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            isImporting.value = true
            runCatching {
                val defaultFilter = settingsRepository.settings.first().defaultFilter
                val stamp = SimpleDateFormat("ddMMM_HHmm", Locale.getDefault()).format(Date())
                val category = selectedCategory.value.takeIf { it != DocumentCategory.ALL }
                    ?: DocumentCategory.DOCUMENTS
                createDocumentUseCase.fromScannedUris(
                    title = "${prefix}_$stamp",
                    category = category,
                    imageUris = uris,
                    initialFilter = defaultFilter
                )
            }.onSuccess { docId ->
                crashReporter.logBreadcrumb("home_scan_saved")
                _events.emit(HomeEvent.OpenDocument(docId))
            }.onFailure { err ->
                crashReporter.recordNonFatal("home_scan_import", err)
                _events.emit(HomeEvent.ShowMessage(err.localizedMessage ?: "Failed to save scan"))
            }
            isImporting.value = false
        }
    }

    fun renameDocument(documentId: Long, newTitle: String) {
        viewModelScope.launch {
            documentRepository.renameDocument(documentId, newTitle)
            _events.emit(HomeEvent.ShowMessage("Document renamed"))
        }
    }

    fun updateCategory(documentId: Long, category: DocumentCategory) {
        viewModelScope.launch {
            documentRepository.updateCategory(documentId, category)
            _events.emit(HomeEvent.ShowMessage("Moved to ${category.displayName}"))
        }
    }

    fun deleteDocument(documentId: Long) {
        viewModelScope.launch {
            documentRepository.deleteDocument(documentId)
            _events.emit(HomeEvent.ShowMessage("Document deleted"))
        }
    }
}
