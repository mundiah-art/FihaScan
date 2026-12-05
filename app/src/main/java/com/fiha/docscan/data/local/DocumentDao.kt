package com.fiha.docscan.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM scanned_documents ORDER BY createdAt DESC")
    fun getAllDocuments(): Flow<List<ScannedDocumentEntity>>

    @Query(
        "SELECT * FROM scanned_documents " +
            "WHERE title LIKE '%' || :query || '%' " +
            "OR extractedText LIKE '%' || :query || '%' " +
            "OR category LIKE '%' || :query || '%' " +
            "ORDER BY createdAt DESC"
    )
    fun searchDocuments(query: String): Flow<List<ScannedDocumentEntity>>

    @Query("SELECT * FROM scanned_documents WHERE id = :id")
    suspend fun getDocumentById(id: Long): ScannedDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: ScannedDocumentEntity): Long

    @Update
    suspend fun updateDocument(document: ScannedDocumentEntity)

    @Query("UPDATE scanned_documents SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("UPDATE scanned_documents SET category = :category WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String)

    @Query("UPDATE scanned_documents SET extractedText = :extractedText WHERE id = :id")
    suspend fun updateExtractedText(id: Long, extractedText: String)

    @Query(
        "UPDATE scanned_documents " +
            "SET pageCount = :pageCount, fileSizeBytes = :fileSizeBytes, isPasswordProtected = :isPasswordProtected " +
            "WHERE id = :id"
    )
    suspend fun updateFileMetadata(
        id: Long,
        pageCount: Int,
        fileSizeBytes: Long,
        isPasswordProtected: Boolean
    )

    @Delete
    suspend fun deleteDocument(document: ScannedDocumentEntity)
}
