package app.docscanner.idcard.ocr.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.docscanner.idcard.ocr.ads.AdConfig
import app.docscanner.idcard.ocr.domain.model.AccentPalette
import app.docscanner.idcard.ocr.domain.model.AppSettings
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.ThemeMode
import app.docscanner.idcard.ocr.domain.repository.DocumentRepository
import app.docscanner.idcard.ocr.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val storageUsageBytes: Long = 0L
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val documentRepository: DocumentRepository
) : ViewModel() {

    private val storageBytes = MutableStateFlow(0L)

    private val _messages = MutableSharedFlow<String>()
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        storageBytes
    ) { settings, bytes ->
        SettingsUiState(settings = settings, storageUsageBytes = bytes)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    init {
        refreshStorage()
    }

    fun refreshStorage() {
        viewModelScope.launch {
            storageBytes.value = documentRepository.calculateStorageUsageBytes()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { settingsRepository.setAccentPalette(palette) }
    }

    fun setDefaultFilter(filter: ImageFilter) {
        viewModelScope.launch { settingsRepository.setDefaultFilter(filter) }
    }

    fun setBiometricLock(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBiometricLockEnabled(enabled) }
    }

    fun setPreventScreenshots(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setPreventScreenshots(enabled) }
    }

    fun onAdFreeRewardEarned() {
        viewModelScope.launch {
            settingsRepository.grantAdFreePass(AdConfig.REWARDED_AD_FREE_DURATION_MS)
            _messages.emit("24-hour Ad-Free Pass activated! Thank you for supporting DocID Scanner.")
        }
    }

    fun clearExportCache() {
        viewModelScope.launch {
            val freed = documentRepository.clearExportCache()
            refreshStorage()
            _messages.emit("Cleared ${freed / 1024} KB of temporary export cache")
        }
    }
}
