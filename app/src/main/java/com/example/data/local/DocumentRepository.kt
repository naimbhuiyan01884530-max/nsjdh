package com.example.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.io.DocxEngine
import com.example.data.io.PdfExportEngine
import com.example.data.io.TextFormatsEngine
import com.example.data.model.PageSizePreset
import com.example.data.model.TemplateKind
import com.example.data.model.WordDocument
import com.example.data.util.DocumentTemplates
import com.example.data.util.ProofingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Word (.docx)"),
    PDF("pdf", "application/pdf", "PDF (.pdf)"),
    HTML("html", "text/html", "Web (.html)"),
    MARKDOWN("md", "text/markdown", "Markdown (.md)"),
    TXT("txt", "text/plain", "Text (.txt)"),
}

class DocumentRepository(
    private val context: Context,
    private val db: AppDatabase,
) {
    private val docDao = db.documentDao()
    private val folderDao = db.folderDao()
    private val revisionDao = db.revisionDao()

    private val docsDir: File get() = File(context.filesDir, "documents").apply { mkdirs() }
    private val revisionsDir: File get() = File(context.filesDir, "revisions").apply { mkdirs() }
    private val exportsDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }

    val documentsFlow: Flow<List<DocumentEntity>> = docDao.observeAll()
    val foldersFlow: Flow<List<FolderEntity>> = folderDao.observeAll()

    fun observeRevisions(docId: String): Flow<List<RevisionEntity>> = revisionDao.observeForDoc(docId)

    private fun docFile(id: String): File = File(docsDir, "$id.wdoc")

    suspend fun createFromTemplate(
        kind: TemplateKind,
        defaultFont: String,
        defaultPageSize: PageSizePreset,
        folderId: String? = null,
    ): WordDocument = withContext(Dispatchers.IO) {
        val doc = DocumentTemplates.create(kind, defaultFont, defaultPageSize)
        saveDocument(doc, folderId = folderId)
        doc
    }

    suspend fun loadDocument(id: String): WordDocument? = withContext(Dispatchers.IO) {
        val file = docFile(id)
        val loaded = DocumentSerializer.readFile(file) ?: return@withContext null
        docDao.markOpened(id)
        loaded
    }

    suspend fun saveDocument(doc: WordDocument, folderId: String? = null): DocumentEntity =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val existing = docDao.getById(doc.id)
            val updatedDoc = doc.copy(updatedAt = now)
            val file = docFile(doc.id)
            DocumentSerializer.writeAtomic(file, updatedDoc)

            val stats = ProofingEngine.computeStats(updatedDoc)
            val entity = DocumentEntity(
                id = updatedDoc.id,
                title = updatedDoc.title.ifBlank { "Untitled" },
                previewText = ProofingEngine.previewSnippet(updatedDoc),
                folderId = folderId ?: existing?.folderId,
                isPinned = existing?.isPinned ?: false,
                wordCount = stats.words,
                pageCount = stats.estimatedPages,
                fileSizeBytes = file.length(),
                createdAt = existing?.createdAt ?: updatedDoc.createdAt,
                updatedAt = now,
                lastOpenedAt = now,
            )
            docDao.upsert(entity)
            entity
        }

    suspend fun createRevisionSnapshot(doc: WordDocument, label: String) = withContext(Dispatchers.IO) {
        val revId = UUID.randomUUID().toString()
        val snapFile = File(revisionsDir, "$revId.wdoc")
        DocumentSerializer.writeAtomic(snapFile, doc)
        val stats = ProofingEngine.computeStats(doc)
        revisionDao.insert(
            RevisionEntity(
                id = revId,
                documentId = doc.id,
                label = label,
                wordCount = stats.words,
                snapshotFile = snapFile.name,
            )
        )
    }

    suspend fun restoreRevision(revision: RevisionEntity): WordDocument? = withContext(Dispatchers.IO) {
        val snap = File(revisionsDir, revision.snapshotFile)
        val doc = DocumentSerializer.readFile(snap) ?: return@withContext null
        saveDocument(doc)
        doc
    }

    suspend fun renameDocument(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val trimmed = newTitle.trim().ifBlank { "Untitled" }
        docDao.rename(id, trimmed)
        val file = docFile(id)
        DocumentSerializer.readFile(file)?.let {
            DocumentSerializer.writeAtomic(file, it.copy(title = trimmed, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun duplicateDocument(id: String): DocumentEntity? = withContext(Dispatchers.IO) {
        val original = DocumentSerializer.readFile(docFile(id)) ?: return@withContext null
        val meta = docDao.getById(id)
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            title = "${original.title} (Copy)",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
        )
        saveDocument(copy, folderId = meta?.folderId)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        docDao.setPinned(id, pinned)
    }

    suspend fun moveToFolder(id: String, folderId: String?) = withContext(Dispatchers.IO) {
        docDao.moveToFolder(id, folderId)
    }

    suspend fun deleteDocument(id: String) = withContext(Dispatchers.IO) {
        docFile(id).delete()
        val revs = revisionDao.getAllForDoc(id)
        revs.forEach { File(revisionsDir, it.snapshotFile).delete() }
        revisionDao.deleteAllForDoc(id)
        docDao.deleteById(id)
    }

    suspend fun createFolder(name: String) = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            folderDao.upsert(FolderEntity(id = UUID.randomUUID().toString(), name = trimmed))
        }
    }

    suspend fun deleteFolder(id: String) = withContext(Dispatchers.IO) {
        docDao.clearFolderReference(id)
        folderDao.deleteById(id)
    }

    suspend fun importFromUri(uri: Uri): WordDocument? = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "Imported"
        val lower = displayName.lowercase()
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        val doc = context.contentResolver.openInputStream(uri)?.use { stream ->
            when {
                lower.endsWith(".docx") || mime.contains("wordprocessingml") ->
                    DocxEngine.importDocx(context, stream, displayName)
                lower.endsWith(".html") || lower.endsWith(".htm") || mime.contains("html") ->
                    TextFormatsEngine.fromHtml(stream.bufferedReader(Charsets.UTF_8).readText(), displayName)
                lower.endsWith(".md") || mime.contains("markdown") ->
                    TextFormatsEngine.fromPlainOrMarkdown(
                        stream.bufferedReader(Charsets.UTF_8).readText(),
                        displayName,
                        isMarkdown = true,
                    )
                else -> TextFormatsEngine.fromPlainOrMarkdown(
                    stream.bufferedReader(Charsets.UTF_8).readText(),
                    displayName,
                    isMarkdown = false,
                )
            }
        } ?: return@withContext null

        saveDocument(doc)
        doc
    }

    suspend fun exportToUri(doc: WordDocument, format: ExportFormat, targetUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    when (format) {
                        ExportFormat.DOCX -> DocxEngine.exportDocx(context, doc, out)
                        ExportFormat.PDF -> PdfExportEngine.exportPdf(context, doc, out)
                        ExportFormat.HTML -> out.write(TextFormatsEngine.toHtml(doc).toByteArray(Charsets.UTF_8))
                        ExportFormat.MARKDOWN -> out.write(TextFormatsEngine.toMarkdown(doc).toByteArray(Charsets.UTF_8))
                        ExportFormat.TXT -> out.write(TextFormatsEngine.toPlainText(doc).toByteArray(Charsets.UTF_8))
                    }
                } != null
            }.getOrDefault(false)
        }

    suspend fun buildShareIntent(doc: WordDocument, format: ExportFormat): Intent =
        withContext(Dispatchers.IO) {
            val safeName = doc.title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "Document" }
            val outFile = File(exportsDir, "$safeName.${format.extension}")
            FileOutputStream(outFile).use { out ->
                when (format) {
                    ExportFormat.DOCX -> DocxEngine.exportDocx(context, doc, out)
                    ExportFormat.PDF -> PdfExportEngine.exportPdf(context, doc, out)
                    ExportFormat.HTML -> out.write(TextFormatsEngine.toHtml(doc).toByteArray(Charsets.UTF_8))
                    ExportFormat.MARKDOWN -> out.write(TextFormatsEngine.toMarkdown(doc).toByteArray(Charsets.UTF_8))
                    ExportFormat.TXT -> out.write(TextFormatsEngine.toPlainText(doc).toByteArray(Charsets.UTF_8))
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment
}
