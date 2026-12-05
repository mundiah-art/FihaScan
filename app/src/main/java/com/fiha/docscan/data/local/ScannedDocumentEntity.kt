package com.fiha.docscan.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object DocumentCategories {
    const val GENERAL = "Umum"
    const val WORK = "Kerja"
    const val RECEIPT = "Struk"
    const val IDENTITY = "Identitas"
    const val STUDY = "Kuliah"

    val ALL: List<String> = listOf(GENERAL, WORK, RECEIPT, IDENTITY, STUDY)
}

@Entity(tableName = "scanned_documents")
data class ScannedDocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val pdfPath: String,
    val thumbnailPath: String?,
    val pageCount: Int,
    val createdAt: Long = System.currentTimeMillis(),
    val fileSizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val category: String = DocumentCategories.GENERAL,
    val extractedText: String = "",
    val isPasswordProtected: Boolean = false
)
