package app.docscanner.idcard.ocr.domain.model

enum class CompressionPreset(
    val label: String,
    val subtitle: String,
    val jpegQuality: Int,
    val maxDimensionPx: Int
) {
    ORIGINAL("Original HD", "Maximum sharpness for printing", 95, 2400),
    HIGH("High Quality", "Clear text, moderate size", 84, 1800),
    BALANCED("Balanced", "Great for email & WhatsApp", 70, 1400),
    SMALL_PORTAL("Compact (Web/Portal)", "Smallest PDF for upload limits", 50, 1050)
}

enum class PdfPageSize(val label: String) {
    A4("A4 (Standard)"),
    LETTER("US Letter"),
    FIT_IMAGE("Fit to Image")
}

data class PdfExportOptions(
    val fileName: String,
    val compression: CompressionPreset = CompressionPreset.HIGH,
    val pageSize: PdfPageSize = PdfPageSize.A4,
    /** Empty by default — zero forced watermarks. User can optionally set e.g. "FOR KYC ONLY". */
    val customWatermark: String = ""
)
