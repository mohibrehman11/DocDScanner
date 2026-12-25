package app.docscanner.idcard.ocr.presentation.idcard

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.docscanner.idcard.ocr.domain.usecase.CreateDocumentUseCase
import app.docscanner.idcard.ocr.util.CrashReporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class IdCardWizardUiState(
    val title: String = "ID Card",
    val frontUri: Uri? = null,
    val backUri: Uri? = null,
    val watermarkText: String = "",
    val expiryDateMillis: Long? = null,
    val isSaving: Boolean = false
)

sealed interface IdCardWizardEvent {
    data class Created(val documentId: Long) : IdCardWizardEvent
    data class Error(val message: String) : IdCardWizardEvent
}

@HiltViewModel
class IdCardViewModel @Inject constructor(
    private val createDocumentUseCase: CreateDocumentUseCase,
    private val crashReporter: CrashReporter
) : ViewModel() {

    private val _uiState = MutableStateFlow(IdCardWizardUiState())
    val uiState: StateFlow<IdCardWizardUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<IdCardWizardEvent>()
    val events = _events.asSharedFlow()

    fun updateTitle(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun setFrontUri(uri: Uri?) {
        _uiState.update { it.copy(frontUri = uri) }
    }

    fun setBackUri(uri: Uri?) {
        _uiState.update { it.copy(backUri = uri) }
    }

    fun updateWatermark(text: String) {
        _uiState.update { it.copy(watermarkText = text) }
    }

    fun setExpiryDate(millis: Long?) {
        _uiState.update { it.copy(expiryDateMillis = millis) }
    }

    fun saveIdCardSheet() {
        val state = _uiState.value
        val front = state.frontUri ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            runCatching {
                createDocumentUseCase.fromIdCardSides(
                    title = state.title.ifBlank { "ID Card" },
                    frontUri = front,
                    backUri = state.backUri,
                    watermarkText = state.watermarkText,
                    expiryDateMillis = state.expiryDateMillis
                )
            }.onSuccess { docId ->
                crashReporter.logBreadcrumb("id_card_sheet_created")
                _events.emit(IdCardWizardEvent.Created(docId))
            }.onFailure { err ->
                crashReporter.recordNonFatal("id_card_sheet_create", err)
                _events.emit(
                    IdCardWizardEvent.Error(err.localizedMessage ?: "Failed to create ID Card sheet")
                )
            }
            _uiState.update { it.copy(isSaving = false) }
        }
    }
}
