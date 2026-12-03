package com.fiha.docscan.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.fiha.docscan.data.local.DocumentDao
import com.fiha.docscan.data.local.ScannedDocumentEntity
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
        customTitle: String? = null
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
            isFavorite = false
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

    suspend fun deleteDocument(document: ScannedDocumentEntity) = withContext(Dispatchers.IO) {
        runCatching { File(document.pdfPath).delete() }
        document.thumbnailPath?.let { path ->
            runCatching { File(path).delete() }
        }
        documentDao.deleteDocument(document)
    }

    /**
     * Downscales and compresses the first scanned page into a lightweight JPEG thumbnail
     * (~20-40 KB) to keep scrolling smooth and storage usage minimal.
     */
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

            // Fallback: copy raw image if bitmap decoding was unavailable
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
