package app.docscanner.idcard.ocr.domain.model

enum class DocumentCategory(val displayName: String) {
    ALL("All"),
    ID_CARDS("ID Cards"),
    DOCUMENTS("Documents"),
    RECEIPTS("Receipts"),
    PASSPORTS("Passports"),
    NOTES("Notes");

    companion object {
        val assignableCategories: List<DocumentCategory>
            get() = entries.filter { it != ALL }

        fun fromName(name: String): DocumentCategory =
            entries.firstOrNull { it.name == name } ?: DOCUMENTS
    }
}

enum class ImageFilter(val displayName: String) {
    ORIGINAL("Original"),
    MAGIC_ENHANCE("Magic"),
    CRISP_BW("Crisp B&W"),
    GRAYSCALE("Grayscale"),
    BRIGHTEN("Brighten");

    companion object {
        fun fromName(name: String): ImageFilter =
            entries.firstOrNull { it.name == name } ?: ORIGINAL
    }
}

enum class IdExpiryStatus {
    NONE,
    VALID,
    EXPIRING_SOON,
    EXPIRED
}

data class DocumentPage(
    val id: Long = 0L,
    val documentId: Long = 0L,
    val pageOrder: Int = 0,
    val originalFilePath: String,
    val processedFilePath: String = originalFilePath,
    val filter: ImageFilter = ImageFilter.ORIGINAL,
    val rotationDegrees: Int = 0,
    val ocrText: String = ""
)

data class ScannedDocument(
    val id: Long = 0L,
    val title: String,
    val category: DocumentCategory = DocumentCategory.DOCUMENTS,
    val isIdCard: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val expiryDateMillis: Long? = null,
    val thumbnailPath: String? = null,
    val ocrCombinedText: String = "",
    val pages: List<DocumentPage> = emptyList()
) {
    val pageCount: Int
        get() = pages.size

    fun expiryStatus(nowMillis: Long = System.currentTimeMillis()): IdExpiryStatus {
        val expiry = expiryDateMillis ?: return IdExpiryStatus.NONE
        val thirtyDaysMillis = 30L * 24L * 60L * 60L * 1000L
        return when {
            expiry < nowMillis -> IdExpiryStatus.EXPIRED
            expiry - nowMillis <= thirtyDaysMillis -> IdExpiryStatus.EXPIRING_SOON
            else -> IdExpiryStatus.VALID
        }
    }
}
