package app.docscanner.idcard.ocr.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import app.docscanner.idcard.ocr.domain.model.AccentPalette
import app.docscanner.idcard.ocr.domain.model.ThemeMode

@Composable
fun DocScannerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.OCEAN_BLUE,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = colorSchemeFor(accentPalette, darkTheme),
        typography = DocScannerTypography,
        content = content
    )
}
