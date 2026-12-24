package app.docscanner.idcard.ocr.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Transaction
    @Query(
        """
        SELECT * FROM documents
        WHERE (:category IS NULL OR category = :category)
          AND (
              :searchQuery = ''
              OR title LIKE '%' || :searchQuery || '%'
              OR ocrCombinedText LIKE '%' || :searchQuery || '%'
          )
        ORDER BY updatedAtMillis DESC
        """
    )
    fun observeDocuments(
        category: String?,
        searchQuery: String
    ): Flow<List<DocumentWithPages>>

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :documentId")
    fun observeDocumentById(documentId: Long): Flow<DocumentWithPages?>

    @Transaction
    @Query("SELECT * FROM documents WHERE id = :documentId")
    suspend fun getDocumentById(documentId: Long): DocumentWithPages?

    @Query("SELECT * FROM document_pages WHERE id = :pageId")
    suspend fun getPageById(pageId: Long): PageEntity?

    @Query("SELECT * FROM document_pages WHERE documentId = :documentId ORDER BY pageOrder ASC")
    suspend fun getPagesForDocument(documentId: Long): List<PageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<PageEntity>): List<Long>

    @Query("UPDATE documents SET title = :title, updatedAtMillis = :updatedAt WHERE id = :documentId")
    suspend fun updateTitle(documentId: Long, title: String, updatedAt: Long)

    @Query("UPDATE documents SET category = :category, updatedAtMillis = :updatedAt WHERE id = :documentId")
    suspend fun updateCategory(documentId: Long, category: String, updatedAt: Long)

    @Query("UPDATE documents SET expiryDateMillis = :expiryDateMillis, updatedAtMillis = :updatedAt WHERE id = :documentId")
    suspend fun updateExpiryDate(documentId: Long, expiryDateMillis: Long?, updatedAt: Long)

    @Query("UPDATE documents SET thumbnailPath = :thumbnailPath, updatedAtMillis = :updatedAt WHERE id = :documentId")
    suspend fun updateThumbnail(documentId: Long, thumbnailPath: String?, updatedAt: Long)

    @Query("UPDATE documents SET ocrCombinedText = :ocrText, updatedAtMillis = :updatedAt WHERE id = :documentId")
    suspend fun updateCombinedOcrText(documentId: Long, ocrText: String, updatedAt: Long)

    @Query(
        """
        UPDATE document_pages
        SET processedFilePath = :processedPath,
            filter = :filter,
            rotationDegrees = :rotationDegrees
        WHERE id = :pageId
        """
    )
    suspend fun updatePageProcessing(
        pageId: Long,
        processedPath: String,
        filter: String,
        rotationDegrees: Int
    )

    @Query("UPDATE document_pages SET originalFilePath = :path, processedFilePath = :path WHERE id = :pageId")
    suspend fun updatePageBothPaths(pageId: Long, path: String)

    @Query("UPDATE document_pages SET ocrText = :ocrText WHERE id = :pageId")
    suspend fun updatePageOcrText(pageId: Long, ocrText: String)

    @Query("UPDATE document_pages SET pageOrder = :order WHERE id = :pageId")
    suspend fun updatePageOrder(pageId: Long, order: Int)

    @Query("DELETE FROM document_pages WHERE id = :pageId")
    suspend fun deletePageById(pageId: Long)

    @Query("DELETE FROM documents WHERE id = :documentId")
    suspend fun deleteDocumentById(documentId: Long)
}
