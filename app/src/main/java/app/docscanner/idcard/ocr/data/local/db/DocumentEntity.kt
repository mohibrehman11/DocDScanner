package app.docscanner.idcard.ocr.data.local.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import app.docscanner.idcard.ocr.domain.model.DocumentCategory
import app.docscanner.idcard.ocr.domain.model.DocumentPage
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.ScannedDocument

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val category: String,
    val isIdCard: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val expiryDateMillis: Long?,
    val thumbnailPath: String?,
    val ocrCombinedText: String
)

@Entity(
    tableName = "document_pages",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["documentId"])]
)
data class PageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val documentId: Long,
    val pageOrder: Int,
    val originalFilePath: String,
    val processedFilePath: String,
    val filter: String,
    val rotationDegrees: Int,
    val ocrText: String
)

data class DocumentWithPages(
    @Embedded
    val document: DocumentEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "documentId"
    )
    val pages: List<PageEntity>
)

fun PageEntity.toDomain(): DocumentPage = DocumentPage(
    id = id,
    documentId = documentId,
    pageOrder = pageOrder,
    originalFilePath = originalFilePath,
    processedFilePath = processedFilePath,
    filter = ImageFilter.fromName(filter),
    rotationDegrees = rotationDegrees,
    ocrText = ocrText
)

fun DocumentWithPages.toDomain(): ScannedDocument = ScannedDocument(
    id = document.id,
    title = document.title,
    category = DocumentCategory.fromName(document.category),
    isIdCard = document.isIdCard,
    createdAtMillis = document.createdAtMillis,
    updatedAtMillis = document.updatedAtMillis,
    expiryDateMillis = document.expiryDateMillis,
    thumbnailPath = document.thumbnailPath,
    ocrCombinedText = document.ocrCombinedText,
    pages = pages.sortedBy { it.pageOrder }.map { it.toDomain() }
)
