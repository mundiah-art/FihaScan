package com.fiha.docscan.data.repository

import android.content.Context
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
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val title = customTitle?.takeIf { it.isNotBlank() } ?: "Scan_$timestamp"

        val pdfFile = File(docsDir, "$title.pdf")
        context.contentResolver.openInputStream(pdfUri)?.use { input ->
            pdfFile.outputStream().use { output -> input.copyTo(output) }
        }

        val thumbFile = firstPageUri?.let { uri ->
            File(docsDir, "${title}_thumb.jpg").also { file ->
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }

        val entity = ScannedDocumentEntity(
            title = title,
            pdfPath = pdfFile.absolutePath,
            thumbnailPath = thumbFile?.absolutePath,
            pageCount = pageCount
        )
        documentDao.insertDocument(entity)
    }

    suspend fun renameDocument(document: ScannedDocumentEntity, newTitle: String) {
        documentDao.updateDocument(document.copy(title = newTitle.trim()))
    }

    suspend fun deleteDocument(document: ScannedDocumentEntity) = withContext(Dispatchers.IO) {
        File(document.pdfPath).delete()
        document.thumbnailPath?.let { File(it).delete() }
        documentDao.deleteDocument(document)
    }
}
