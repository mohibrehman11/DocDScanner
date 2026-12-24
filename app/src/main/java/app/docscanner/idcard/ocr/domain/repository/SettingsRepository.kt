package app.docscanner.idcard.ocr.domain.repository

import app.docscanner.idcard.ocr.domain.model.AccentPalette
import app.docscanner.idcard.ocr.domain.model.AppSettings
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setAccentPalette(palette: AccentPalette)
    suspend fun setBiometricLockEnabled(enabled: Boolean)
    suspend fun setPreventScreenshots(enabled: Boolean)
    suspend fun setDefaultFilter(filter: ImageFilter)
    suspend fun grantAdFreePass(durationMillis: Long)
    suspend fun incrementCompletedScanCount()
}
