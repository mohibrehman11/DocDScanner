package app.docscanner.idcard.ocr.domain.model

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String): ThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class AccentPalette(val label: String, val previewHex: Long) {
    OCEAN_BLUE("Ocean Blue", 0xFF1A56DB),
    EMERALD_TEAL("Emerald Teal", 0xFF0D9488),
    ROYAL_INDIGO("Royal Indigo", 0xFF4F46E5),
    SUNSET_AMBER("Sunset Amber", 0xFFD97706),
    CRIMSON_ROSE("Crimson Rose", 0xFFE11D48);

    companion object {
        fun fromName(name: String): AccentPalette =
            entries.firstOrNull { it.name == name } ?: OCEAN_BLUE
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.OCEAN_BLUE,
    val biometricLockEnabled: Boolean = false,
    val preventScreenshots: Boolean = false,
    val defaultFilter: ImageFilter = ImageFilter.MAGIC_ENHANCE,
    val adFreeUntilMillis: Long = 0L,
    val completedScanCount: Int = 0
) {
    fun isAdFreeActive(nowMillis: Long = System.currentTimeMillis()): Boolean =
        adFreeUntilMillis > nowMillis
}
