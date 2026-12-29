package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT * FROM documents")
    suspend fun getAllOnce(): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DocumentEntity)

    @Query("UPDATE documents SET title = :title, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: String, title: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE documents SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE documents SET isLocked = :locked WHERE id = :id")
    suspend fun setLocked(id: String, locked: Boolean)

    @Query("UPDATE documents SET folderId = :folderId WHERE id = :id")
    suspend fun moveToFolder(id: String, folderId: String?)

    @Query("UPDATE documents SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderReference(folderId: String)

    @Query("UPDATE documents SET lastOpenedAt = :now WHERE id = :id")
    suspend fun markOpened(id: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAllOnce(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface RevisionDao {
    @Query("SELECT * FROM revisions WHERE documentId = :docId ORDER BY createdAt DESC LIMIT 30")
    fun observeForDoc(docId: String): Flow<List<RevisionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(revision: RevisionEntity)

    @Query("SELECT * FROM revisions WHERE documentId = :docId ORDER BY createdAt DESC")
    suspend fun getAllForDoc(docId: String): List<RevisionEntity>

    @Query("DELETE FROM revisions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM revisions WHERE documentId = :docId")
    suspend fun deleteAllForDoc(docId: String)
}

@Dao
interface SignatureDao {
    @Query("SELECT * FROM signatures ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SignatureEntity>>

    @Query("SELECT * FROM signatures")
    suspend fun getAllOnce(): List<SignatureEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SignatureEntity)

    @Query("DELETE FROM signatures WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SnippetDao {
    @Query("SELECT * FROM snippets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SnippetEntity>>

    @Query("SELECT * FROM snippets")
    suspend fun getAllOnce(): List<SnippetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SnippetEntity)

    @Query("DELETE FROM snippets WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CitationDao {
    @Query("SELECT * FROM citations ORDER BY author COLLATE NOCASE ASC, year DESC")
    fun observeAll(): Flow<List<CitationEntity>>

    @Query("SELECT * FROM citations")
    suspend fun getAllOnce(): List<CitationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CitationEntity)

    @Query("DELETE FROM citations WHERE id = :id")
    suspend fun deleteById(id: String)
}
