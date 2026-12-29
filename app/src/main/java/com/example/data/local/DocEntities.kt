package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val previewText: String,
    val folderId: String? = null,
    val isPinned: Boolean = false,
    val wordCount: Int = 0,
    val pageCount: Int = 1,
    val fileSizeBytes: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "revisions")
data class RevisionEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val label: String,
    val wordCount: Int,
    val snapshotFile: String,
    val createdAt: Long = System.currentTimeMillis(),
)
