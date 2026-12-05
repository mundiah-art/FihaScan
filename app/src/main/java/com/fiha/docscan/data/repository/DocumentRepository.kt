package com.fiha.docscan.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.fiha.docscan.data.local.DocumentCategories
import com.fiha.docscan.data.local.DocumentDao
import com.fiha.docscan.data.local.ScannedDocumentEntity
import com.fiha.docscan.util.GalleryExporter
import com.fiha.docscan.util.OcrProcessor
import com.fiha.docscan.util.PdfCompressionLevel
import com.fiha.docscan.util.PdfTools
import com.fiha.docscan.util.SignaturePlacement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DocumentRepository(
    private val context: Context,
    private val documentDao: DocumentDao
) {
    private val docsDir: File
        get() = File(context.filesDir, "documents").apply { if (!exists()) mkdirs() }

    fun getAllDocuments(): Flow<List<ScannedDocumentEntity>> = documentDao.getAllDocuments()

    fun searchDocuments(query: String): Flow<List<ScannedDocumentEntity>> =
        documentDao.searchDocuments(query)

    suspend fun saveScannedDocument(
        pdfUri: Uri,
        firstPageUri: Uri?,
        pageCount: Int,
        customTitle: String? = null,
        category: String = DocumentCategories.GENERAL
    ): Long = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val displayDate = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(now))
        val title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: "Scan $displayDate"
        val fileBaseName = "doc_$now"

        val pdfFile = File(docsDir, "$fileBaseName.pdf")
        context.contentResolver.openInputStream(pdfUri)?.use { input ->
            pdfFile.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Tidak dapat membaca file PDF hasil scan")

        val thumbFile = firstPageUri?.let { uri ->
            saveOptimizedThumbnail(uri, File(docsDir, "${fileBaseName}_thumb.jpg"))
        }

        val entity = ScannedDocumentEntity(
            title = title,
            pdfPath = pdfFile.absolutePath,
            thumbnailPath = thumbFile?.absolutePath,
            pageCount = pageCount.coerceAtLeast(1),
            createdAt = now,
            fileSizeBytes = pdfFile.length(),
            isFavorite = false,
            category = category
        )
        documentDao.insertDocument(entity)
    }

    suspend fun renameDocument(document: ScannedDocumentEntity, newTitle: String) =
        withContext(Dispatchers.IO) {
            val trimmed = newTitle.trim()
            if (trimmed.isNotEmpty()) {
                documentDao.updateDocument(document.copy(title = trimmed))
            }
        }

    suspend fun toggleFavorite(document: ScannedDocumentEntity) =
        withContext(Dispatchers.IO) {
            documentDao.updateFavorite(document.id, !document.isFavorite)
        }

    suspend fun updateCategory(document: ScannedDocumentEntity, category: String) =
        withContext(Dispatchers.IO) {
            documentDao.updateCategory(document.id, category)
        }

    suspend fun deleteDocument(document: ScannedDocumentEntity) = withContext(Dispatchers.IO) {
        runCatching { File(document.pdfPath).delete() }
        document.thumbnailPath?.let { path ->
            runCatching { File(path).delete() }
        }
        documentDao.deleteDocument(document)
    }

    suspend fun exportPageToGallery(
        document: ScannedDocumentEntity,
        pageIndex: Int
    ): Result<String> {
        return GalleryExporter.savePageToGallery(
            context = context,
            pdfFile = File(document.pdfPath),
            documentTitle = document.title,
            pageIndex = pageIndex
        )
    }

    suspend fun exportAllPagesToGallery(
        document: ScannedDocumentEntity
    ): Result<Int> {
        return GalleryExporter.saveAllPagesToGallery(
            context = context,
            pdfFile = File(document.pdfPath),
            documentTitle = document.title
        )
    }

    suspend fun extractOcrText(
        document: ScannedDocumentEntity,
        pageIndex: Int?
    ): Result<String> = withContext(Dispatchers.IO) {
        val result = OcrProcessor.extractTextFromPdf(File(document.pdfPath), pageIndex)
        result.onSuccess { text ->
            if (pageIndex == null && text.isNotBlank()) {
                documentDao.updateExtractedText(document.id, text)
            }
        }
        result
    }

    suspend fun applySignature(
        document: ScannedDocumentEntity,
        pageIndex: Int,
        signatureBitmap: Bitmap,
        placement: SignaturePlacement
    ): Result<Long> = withContext(Dispatchers.IO) {
        val thumbFile = document.thumbnailPath?.let { File(it) }
        val result = PdfTools.applySignatureToPage(
            pdfFile = File(document.pdfPath),
            pageIndex = pageIndex,
            signatureBitmap = signatureBitmap,
            placement = placement,
            thumbFile = thumbFile
        )
        result.onSuccess { newSize ->
            documentDao.updateFileMetadata(
                id = document.id,
                pageCount = document.pageCount,
                fileSizeBytes = newSize,
                isPasswordProtected = document.isPasswordProtected
            )
        }
        result
    }

    suspend fun reorderOrDeletePages(
        document: ScannedDocumentEntity,
        newPageOrder: List<Int>
    ): Result<Int> = withContext(Dispatchers.IO) {
        val pdfFile = File(document.pdfPath)
        val thumbFile = document.thumbnailPath?.let { File(it) }
        val result = PdfTools.rebuildPdfWithPageOrder(
            pdfFile = pdfFile,
            pageIndices = newPageOrder,
            thumbFile = thumbFile
        )
        result.onSuccess { newCount ->
            documentDao.updateFileMetadata(
                id = document.id,
                pageCount = newCount,
                fileSizeBytes = pdfFile.length(),
                isPasswordProtected = document.isPasswordProtected
            )
        }
        result
    }

    suspend fun compressDocument(
        document: ScannedDocumentEntity,
        level: PdfCompressionLevel
    ): Result<Long> = withContext(Dispatchers.IO) {
        val result = PdfTools.compressPdf(File(document.pdfPath), level)
        result.onSuccess { newSize ->
            documentDao.updateFileMetadata(
                id = document.id,
                pageCount = document.pageCount,
                fileSizeBytes = newSize,
                isPasswordProtected = document.isPasswordProtected
            )
        }
        result
    }

    suspend fun protectDocumentWithPassword(
        document: ScannedDocumentEntity,
        password: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        val result = PdfTools.protectPdfWithPassword(context, File(document.pdfPath), password)
        result.onSuccess { newSize ->
            documentDao.updateFileMetadata(
                id = document.id,
                pageCount = document.pageCount,
                fileSizeBytes = newSize,
                isPasswordProtected = true
            )
        }
        result
    }

    suspend fun mergeDocuments(documents: List<ScannedDocumentEntity>): Result<Int> =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val displayDate = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(now))
            val baseName = "merged_$now"
            val targetPdf = File(docsDir, "$baseName.pdf")
            val targetThumb = File(docsDir, "${baseName}_thumb.jpg")

            val result = PdfTools.mergePdfs(
                sourceFiles = documents.map { File(it.pdfPath) },
                targetPdfFile = targetPdf,
                targetThumbFile = targetThumb
            )
            result.onSuccess { totalPages ->
                val mergedEntity = ScannedDocumentEntity(
                    title = "Gabungan (${documents.size} dok) $displayDate",
                    pdfPath = targetPdf.absolutePath,
                    thumbnailPath = targetThumb.takeIf { it.exists() }?.absolutePath,
                    pageCount = totalPages,
                    createdAt = now,
                    fileSizeBytes = targetPdf.length(),
                    category = DocumentCategories.GENERAL
                )
                documentDao.insertDocument(mergedEntity)
            }
            result
        }

    suspend fun createIdCardDocument(
        frontUri: Uri,
        backUri: Uri,
        title: String
    ): Result<Long> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val baseName = "idcard_$now"
        val targetPdf = File(docsDir, "$baseName.pdf")
        val targetThumb = File(docsDir, "${baseName}_thumb.jpg")

        val result = PdfTools.createIdCardPdf(
            context = context,
            frontUri = frontUri,
            backUri = backUri,
            targetPdfFile = targetPdf,
            targetThumbFile = targetThumb
        )
        result.onSuccess { sizeBytes ->
            val entity = ScannedDocumentEntity(
                title = title.trim().ifBlank { "KTP / Identitas" },
                pdfPath = targetPdf.absolutePath,
                thumbnailPath = targetThumb.takeIf { it.exists() }?.absolutePath,
                pageCount = 1,
                createdAt = now,
                fileSizeBytes = sizeBytes,
                category = DocumentCategories.IDENTITY
            )
            documentDao.insertDocument(entity)
        }
        result
    }

    private fun saveOptimizedThumbnail(sourceUri: Uri, targetFile: File): File? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }

            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                val sampleSize = calculateInSampleSize(
                    width = bounds.outWidth,
                    height = bounds.outHeight,
                    maxDimension = THUMBNAIL_MAX_DIMENSION
                )
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOptions)
                }
                if (bitmap != null) {
                    try {
                        targetFile.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.JPEG, THUMBNAIL_JPEG_QUALITY, out)
                        }
                        return targetFile
                    } finally {
                        bitmap.recycle()
                    }
                }
            }

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output -> input.copyTo(output) }
            }
            targetFile.takeIf { it.exists() && it.length() > 0 }
        }.getOrNull()
    }

    companion object {
        private const val THUMBNAIL_MAX_DIMENSION = 480
        private const val THUMBNAIL_JPEG_QUALITY = 82

        internal fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
            var inSampleSize = 1
            var halfWidth = width / 2
            var halfHeight = height / 2
            while (halfWidth / inSampleSize >= maxDimension || halfHeight / inSampleSize >= maxDimension) {
                inSampleSize *= 2
            }
            return inSampleSize.coerceAtLeast(1)
        }
    }
}
