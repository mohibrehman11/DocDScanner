package app.docscanner.idcard.ocr.data.repository

import android.graphics.Bitmap
import android.net.Uri
import app.docscanner.idcard.ocr.data.engine.ImageFilterEngine
import app.docscanner.idcard.ocr.data.engine.OcrEngine
import app.docscanner.idcard.ocr.data.engine.PdfEngine
import app.docscanner.idcard.ocr.data.local.db.DocumentDao
import app.docscanner.idcard.ocr.data.local.db.DocumentEntity
import app.docscanner.idcard.ocr.data.local.db.PageEntity
import app.docscanner.idcard.ocr.data.local.db.toDomain
import app.docscanner.idcard.ocr.data.local.storage.DocumentFileManager
import app.docscanner.idcard.ocr.domain.model.DocumentCategory
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.PdfExportOptions
import app.docscanner.idcard.ocr.domain.model.ScannedDocument
import app.docscanner.idcard.ocr.domain.repository.DocumentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DocumentRepositoryImpl @Inject constructor(
    private val documentDao: DocumentDao,
    private val fileManager: DocumentFileManager,
    private val imageFilterEngine: ImageFilterEngine,
    private val ocrEngine: OcrEngine,
    private val pdfEngine: PdfEngine
) : DocumentRepository {

    override fun observeDocuments(
        query: String,
        category: DocumentCategory
    ): Flow<List<ScannedDocument>> {
        val dbCategory = if (category == DocumentCategory.ALL) null else category.name
        return documentDao.observeDocuments(dbCategory, query.trim())
            .map { list -> list.map { it.toDomain() } }
    }

    override fun observeDocumentById(documentId: Long): Flow<ScannedDocument?> =
        documentDao.observeDocumentById(documentId).map { it?.toDomain() }

    override suspend fun getDocumentById(documentId: Long): ScannedDocument? =
        withContext(Dispatchers.IO) {
            documentDao.getDocumentById(documentId)?.toDomain()
        }

    override suspend fun createDocumentFromImageUris(
        title: String,
        category: DocumentCategory,
        imageUris: List<Uri>,
        initialFilter: ImageFilter,
        isIdCard: Boolean,
        expiryDateMillis: Long?
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val savedPages = mutableListOf<Pair<String, String>>() // originalPath to processedPath

        for (uri in imageUris) {
            val bitmap = fileManager.decodeSampledBitmapFromUri(uri) ?: continue
            try {
                val origFile = fileManager.createPageFile("orig")
                fileManager.saveBitmapAsJpeg(bitmap, origFile, quality = 94)

                val processedPath = if (initialFilter != ImageFilter.ORIGINAL) {
                    val filtered = imageFilterEngine.applyFilterAndRotation(bitmap, initialFilter, 0)
                    try {
                        val procFile = fileManager.createPageFile("proc")
                        fileManager.saveBitmapAsJpeg(filtered, procFile, quality = 92)
                        procFile.absolutePath
                    } finally {
                        filtered.recycle()
                    }
                } else {
                    origFile.absolutePath
                }

                savedPages.add(origFile.absolutePath to processedPath)
            } finally {
                bitmap.recycle()
            }
        }

        require(savedPages.isNotEmpty()) { "Unable to load selected scan images." }

        val thumbnailPath = fileManager.generateThumbnail(savedPages.first().second)
        val docId = documentDao.insertDocument(
            DocumentEntity(
                title = title.ifBlank { "Scan ${now % 10000}" },
                category = category.name,
                isIdCard = isIdCard,
                createdAtMillis = now,
                updatedAtMillis = now,
                expiryDateMillis = expiryDateMillis,
                thumbnailPath = thumbnailPath,
                ocrCombinedText = ""
            )
        )

        val pageEntities = savedPages.mapIndexed { index, (orig, proc) ->
            PageEntity(
                documentId = docId,
                pageOrder = index,
                originalFilePath = orig,
                processedFilePath = proc,
                filter = initialFilter.name,
                rotationDegrees = 0,
                ocrText = ""
            )
        }
        documentDao.insertPages(pageEntities)
        docId
    }

    override suspend fun createIdCardSheetDocument(
        title: String,
        frontUri: Uri,
        backUri: Uri?,
        watermarkText: String,
        expiryDateMillis: Long?
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val frontBitmap = fileManager.decodeSampledBitmapFromUri(frontUri, maxDimensionPx = 1800)
            ?: throw IllegalStateException("Unable to read front side of ID card.")
        val backBitmap = backUri?.let {
            fileManager.decodeSampledBitmapFromUri(it, maxDimensionPx = 1800)
        }

        val sheetBitmap = try {
            imageFilterEngine.composeIdCardA4Sheet(
                frontBitmap = frontBitmap,
                backBitmap = backBitmap,
                watermarkText = watermarkText
            )
        } finally {
            frontBitmap.recycle()
            backBitmap?.recycle()
        }

        val sheetFile = try {
            val file = fileManager.createPageFile("idcard")
            fileManager.saveBitmapAsJpeg(sheetBitmap, file, quality = 94)
            file
        } finally {
            sheetBitmap.recycle()
        }

        val thumbnailPath = fileManager.generateThumbnail(sheetFile.absolutePath)
        val docId = documentDao.insertDocument(
            DocumentEntity(
                title = title.ifBlank { "ID Card ${now % 10000}" },
                category = DocumentCategory.ID_CARDS.name,
                isIdCard = true,
                createdAtMillis = now,
                updatedAtMillis = now,
                expiryDateMillis = expiryDateMillis,
                thumbnailPath = thumbnailPath,
                ocrCombinedText = ""
            )
        )

        documentDao.insertPages(
            listOf(
                PageEntity(
                    documentId = docId,
                    pageOrder = 0,
                    originalFilePath = sheetFile.absolutePath,
                    processedFilePath = sheetFile.absolutePath,
                    filter = ImageFilter.ORIGINAL.name,
                    rotationDegrees = 0,
                    ocrText = ""
                )
            )
        )
        docId
    }

    override suspend fun addPagesToDocument(
        documentId: Long,
        imageUris: List<Uri>,
        initialFilter: ImageFilter
    ) = withContext(Dispatchers.IO) {
        val existingPages = documentDao.getPagesForDocument(documentId)
        var nextOrder = (existingPages.maxOfOrNull { it.pageOrder } ?: -1) + 1
        val toInsert = mutableListOf<PageEntity>()

        for (uri in imageUris) {
            val bitmap = fileManager.decodeSampledBitmapFromUri(uri) ?: continue
            try {
                val origFile = fileManager.createPageFile("orig")
                fileManager.saveBitmapAsJpeg(bitmap, origFile, quality = 94)

                val procPath = if (initialFilter != ImageFilter.ORIGINAL) {
                    val filtered = imageFilterEngine.applyFilterAndRotation(bitmap, initialFilter, 0)
                    try {
                        val procFile = fileManager.createPageFile("proc")
                        fileManager.saveBitmapAsJpeg(filtered, procFile, quality = 92)
                        procFile.absolutePath
                    } finally {
                        filtered.recycle()
                    }
                } else {
                    origFile.absolutePath
                }

                toInsert.add(
                    PageEntity(
                        documentId = documentId,
                        pageOrder = nextOrder++,
                        originalFilePath = origFile.absolutePath,
                        processedFilePath = procPath,
                        filter = initialFilter.name,
                        rotationDegrees = 0,
                        ocrText = ""
                    )
                )
            } finally {
                bitmap.recycle()
            }
        }

        if (toInsert.isNotEmpty()) {
            documentDao.insertPages(toInsert)
            documentDao.updateTitle(
                documentId = documentId,
                title = documentDao.getDocumentById(documentId)?.document?.title ?: "Document",
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    override suspend fun renameDocument(documentId: Long, newTitle: String) =
        withContext(Dispatchers.IO) {
            if (newTitle.isNotBlank()) {
                documentDao.updateTitle(documentId, newTitle.trim(), System.currentTimeMillis())
            }
        }

    override suspend fun updateCategory(documentId: Long, category: DocumentCategory) =
        withContext(Dispatchers.IO) {
            documentDao.updateCategory(documentId, category.name, System.currentTimeMillis())
        }

    override suspend fun updateExpiryDate(documentId: Long, expiryDateMillis: Long?) =
        withContext(Dispatchers.IO) {
            documentDao.updateExpiryDate(documentId, expiryDateMillis, System.currentTimeMillis())
        }

    override suspend fun deleteDocument(documentId: Long) = withContext(Dispatchers.IO) {
        val docWithPages = documentDao.getDocumentById(documentId) ?: return@withContext
        fileManager.deleteFileQuietly(docWithPages.document.thumbnailPath)
        docWithPages.pages.forEach { page ->
            fileManager.deleteFileQuietly(page.originalFilePath)
            if (page.processedFilePath != page.originalFilePath) {
                fileManager.deleteFileQuietly(page.processedFilePath)
            }
        }
        documentDao.deleteDocumentById(documentId)
    }

    override suspend fun applyFilterToPage(pageId: Long, filter: ImageFilter) =
        withContext(Dispatchers.IO) {
            val page = documentDao.getPageById(pageId) ?: return@withContext
            reprocessPage(page, filter, page.rotationDegrees)
        }

    override suspend fun rotatePage(pageId: Long, deltaDegrees: Int) =
        withContext(Dispatchers.IO) {
            val page = documentDao.getPageById(pageId) ?: return@withContext
            val nextRotation = (page.rotationDegrees + deltaDegrees) % 360
            reprocessPage(page, ImageFilter.fromName(page.filter), nextRotation)
        }

    private suspend fun reprocessPage(page: PageEntity, filter: ImageFilter, rotationDegrees: Int) {
        val source = fileManager.decodeSampledBitmapFromFile(page.originalFilePath) ?: return
        val newProcessedPath = try {
            if (filter == ImageFilter.ORIGINAL && rotationDegrees == 0) {
                page.originalFilePath
            } else {
                val processed = imageFilterEngine.applyFilterAndRotation(source, filter, rotationDegrees)
                try {
                    val file = fileManager.createPageFile("proc")
                    fileManager.saveBitmapAsJpeg(processed, file, quality = 92)
                    file.absolutePath
                } finally {
                    processed.recycle()
                }
            }
        } finally {
            source.recycle()
        }

        if (page.processedFilePath != page.originalFilePath && page.processedFilePath != newProcessedPath) {
            fileManager.deleteFileQuietly(page.processedFilePath)
        }

        documentDao.updatePageProcessing(
            pageId = page.id,
            processedPath = newProcessedPath,
            filter = filter.name,
            rotationDegrees = rotationDegrees
        )

        if (page.pageOrder == 0) {
            val doc = documentDao.getDocumentById(page.documentId)
            val newThumb = fileManager.generateThumbnail(newProcessedPath)
            fileManager.deleteFileQuietly(doc?.document?.thumbnailPath)
            documentDao.updateThumbnail(page.documentId, newThumb, System.currentTimeMillis())
        }
    }

    override suspend fun applySignatureToPage(pageId: Long, signatureBitmap: Bitmap) =
        withContext(Dispatchers.IO) {
            val page = documentDao.getPageById(pageId) ?: return@withContext
            val base = fileManager.decodeSampledBitmapFromFile(page.processedFilePath) ?: return@withContext
            val signedFile = try {
                val signedBitmap = imageFilterEngine.overlaySignature(base, signatureBitmap)
                try {
                    val file = fileManager.createPageFile("signed")
                    fileManager.saveBitmapAsJpeg(signedBitmap, file, quality = 93)
                    file
                } finally {
                    signedBitmap.recycle()
                }
            } finally {
                base.recycle()
            }

            documentDao.updatePageBothPaths(pageId, signedFile.absolutePath)
            if (page.pageOrder == 0) {
                val newThumb = fileManager.generateThumbnail(signedFile.absolutePath)
                documentDao.updateThumbnail(page.documentId, newThumb, System.currentTimeMillis())
            }
        }

    override suspend fun deletePage(pageId: Long) = withContext(Dispatchers.IO) {
        val page = documentDao.getPageById(pageId) ?: return@withContext
        val allPages = documentDao.getPagesForDocument(page.documentId)
        if (allPages.size <= 1) {
            deleteDocument(page.documentId)
            return@withContext
        }

        fileManager.deleteFileQuietly(page.originalFilePath)
        if (page.processedFilePath != page.originalFilePath) {
            fileManager.deleteFileQuietly(page.processedFilePath)
        }
        documentDao.deletePageById(pageId)

        val remaining = documentDao.getPagesForDocument(page.documentId)
        remaining.forEachIndexed { idx, p ->
            documentDao.updatePageOrder(p.id, idx)
        }
        refreshCombinedOcr(page.documentId)
        val firstPage = remaining.firstOrNull()
        if (firstPage != null) {
            val newThumb = fileManager.generateThumbnail(firstPage.processedFilePath)
            documentDao.updateThumbnail(page.documentId, newThumb, System.currentTimeMillis())
        }
    }

    override suspend fun reorderPages(documentId: Long, orderedPageIds: List<Long>) =
        withContext(Dispatchers.IO) {
            orderedPageIds.forEachIndexed { index, pageId ->
                documentDao.updatePageOrder(pageId, index)
            }
            val pages = documentDao.getPagesForDocument(documentId)
            val firstPage = pages.firstOrNull()
            if (firstPage != null) {
                val newThumb = fileManager.generateThumbnail(firstPage.processedFilePath)
                documentDao.updateThumbnail(documentId, newThumb, System.currentTimeMillis())
            }
        }

    override suspend fun runOcrOnPage(pageId: Long): String = withContext(Dispatchers.IO) {
        val page = documentDao.getPageById(pageId) ?: return@withContext ""
        val extracted = ocrEngine.extractTextFromFile(page.processedFilePath)
        documentDao.updatePageOcrText(pageId, extracted)
        refreshCombinedOcr(page.documentId)
        extracted
    }

    override suspend fun updatePageOcrText(pageId: Long, editedText: String) =
        withContext(Dispatchers.IO) {
            val page = documentDao.getPageById(pageId) ?: return@withContext
            documentDao.updatePageOcrText(pageId, editedText)
            refreshCombinedOcr(page.documentId)
        }

    private suspend fun refreshCombinedOcr(documentId: Long) {
        val pages = documentDao.getPagesForDocument(documentId)
        val combined = pages.mapNotNull { it.ocrText.takeIf(String::isNotBlank) }.joinToString("\n\n")
        documentDao.updateCombinedOcrText(documentId, combined, System.currentTimeMillis())
    }

    override suspend fun exportDocumentToPdf(
        documentId: Long,
        options: PdfExportOptions
    ): File = withContext(Dispatchers.IO) {
        val doc = documentDao.getDocumentById(documentId)
            ?: throw IllegalStateException("Document not found.")
        val pagePaths = doc.pages.sortedBy { it.pageOrder }.map { it.processedFilePath }
        pdfEngine.createPdfFromImagePaths(pagePaths, options)
    }

    override suspend fun mergeDocumentsToPdf(
        documentIds: List<Long>,
        options: PdfExportOptions
    ): File = withContext(Dispatchers.IO) {
        val allPaths = mutableListOf<String>()
        for (id in documentIds) {
            val doc = documentDao.getDocumentById(id) ?: continue
            allPaths.addAll(doc.pages.sortedBy { it.pageOrder }.map { it.processedFilePath })
        }
        pdfEngine.createPdfFromImagePaths(allPaths, options)
    }

    override suspend fun copyFileToUri(sourceFile: File, targetUri: Uri) =
        withContext(Dispatchers.IO) {
            fileManager.copyFileToUri(sourceFile, targetUri)
        }

    override suspend fun calculateStorageUsageBytes(): Long = withContext(Dispatchers.IO) {
        fileManager.calculateTotalStorageBytes()
    }

    override suspend fun clearExportCache(): Long = withContext(Dispatchers.IO) {
        fileManager.clearExportAndShareCache()
    }
}
