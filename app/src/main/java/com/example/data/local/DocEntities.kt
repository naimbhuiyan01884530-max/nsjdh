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
    val isPdfMode: Boolean = false,
    val isLocked: Boolean = false,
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

@Entity(tableName = "signatures")
data class SignatureEntity(
    @PrimaryKey val id: String,
    val label: String,
    val fileName: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey val id: String,
    val title: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "citations")
data class CitationEntity(
    @PrimaryKey val id: String,
    val author: String,
    val year: String,
    val title: String,
    val source: String = "",
    val url: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
