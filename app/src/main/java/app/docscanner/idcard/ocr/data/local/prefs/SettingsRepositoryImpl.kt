package app.docscanner.idcard.ocr.data.local.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.docscanner.idcard.ocr.domain.model.AccentPalette
import app.docscanner.idcard.ocr.domain.model.AppSettings
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.ThemeMode
import app.docscanner.idcard.ocr.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : SettingsRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val PREVENT_SCREENSHOTS = booleanPreferencesKey("prevent_screenshots")
        val DEFAULT_FILTER = stringPreferencesKey("default_filter")
        val AD_FREE_UNTIL = longPreferencesKey("ad_free_until")
        val COMPLETED_SCAN_COUNT = intPreferencesKey("completed_scan_count")
    }

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs ->
            AppSettings(
                themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name),
                accentPalette = AccentPalette.fromName(
                    prefs[Keys.ACCENT_PALETTE] ?: AccentPalette.OCEAN_BLUE.name
                ),
                biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
                preventScreenshots = prefs[Keys.PREVENT_SCREENSHOTS] ?: false,
                defaultFilter = ImageFilter.fromName(
                    prefs[Keys.DEFAULT_FILTER] ?: ImageFilter.MAGIC_ENHANCE.name
                ),
                adFreeUntilMillis = prefs[Keys.AD_FREE_UNTIL] ?: 0L,
                completedScanCount = prefs[Keys.COMPLETED_SCAN_COUNT] ?: 0
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setAccentPalette(palette: AccentPalette) {
        dataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }

    override suspend fun setPreventScreenshots(enabled: Boolean) {
        dataStore.edit { it[Keys.PREVENT_SCREENSHOTS] = enabled }
    }

    override suspend fun setDefaultFilter(filter: ImageFilter) {
        dataStore.edit { it[Keys.DEFAULT_FILTER] = filter.name }
    }

    override suspend fun grantAdFreePass(durationMillis: Long) {
        val now = System.currentTimeMillis()
        dataStore.edit { prefs ->
            val current = prefs[Keys.AD_FREE_UNTIL] ?: 0L
            val base = maxOf(current, now)
            prefs[Keys.AD_FREE_UNTIL] = base + durationMillis
        }
    }

    override suspend fun incrementCompletedScanCount() {
        dataStore.edit { prefs ->
            prefs[Keys.COMPLETED_SCAN_COUNT] = (prefs[Keys.COMPLETED_SCAN_COUNT] ?: 0) + 1
        }
    }
}
