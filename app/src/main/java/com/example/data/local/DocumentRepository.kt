package com.example.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.io.DocxEngine
import com.example.data.io.OdtEngine
import com.example.data.io.PdfExportEngine
import com.example.data.io.PdfStudioEngine
import com.example.data.io.RtfEngine
import com.example.data.io.TextFormatsEngine
import com.example.data.model.PageSizePreset
import com.example.data.model.PdfPageTransform
import com.example.data.model.TemplateKind
import com.example.data.model.WordDocument
import com.example.data.util.DocumentTemplates
import com.example.data.util.ImageHelper
import com.example.data.util.ProofingEngine
import com.example.data.util.TableFormulaEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Word (.docx)"),
    PDF("pdf", "application/pdf", "PDF (.pdf)"),
    RTF("rtf", "application/rtf", "Rich Text (.rtf)"),
    ODT("odt", "application/vnd.oasis.opendocument.text", "OpenDoc (.odt)"),
    HTML("html", "text/html", "Web (.html)"),
    MARKDOWN("md", "text/markdown", "Markdown (.md)"),
    TXT("txt", "text/plain", "Text (.txt)"),
    PNG("png", "image/png", "Page Image (.png)"),
    JPG("jpg", "image/jpeg", "Page Image (.jpg)"),
    CSV("csv", "text/csv", "Tables (.csv)");

    fun buildFileName(rawTitle: String, suffix: String = ""): String {
        val cleaned = rawTitle
            .trim()
            .replace(Regex("""[\\/:*?"<>|]+"""), "_")
            .trim('.')
            .removeSuffix(".$extension")
            .trim()
            .ifBlank { "Document" }
        return "$cleaned$suffix.$extension"
    }
}

class DocumentRepository(
    private val context: Context,
    private val db: AppDatabase,
) {
    private val docDao = db.documentDao()
    private val folderDao = db.folderDao()
    private val revisionDao = db.revisionDao()
    private val signatureDao = db.signatureDao()
    private val snippetDao = db.snippetDao()
    private val citationDao = db.citationDao()

    private val docsDir: File get() = File(context.filesDir, "documents").apply { mkdirs() }
    private val revisionsDir: File get() = File(context.filesDir, "revisions").apply { mkdirs() }
    private val exportsDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }

    val documentsFlow: Flow<List<DocumentEntity>> = docDao.observeAll()
    val foldersFlow: Flow<List<FolderEntity>> = folderDao.observeAll()
    val signaturesFlow: Flow<List<SignatureEntity>> = signatureDao.observeAll()
    val snippetsFlow: Flow<List<SnippetEntity>> = snippetDao.observeAll()
    val citationsFlow: Flow<List<CitationEntity>> = citationDao.observeAll()

    fun observeRevisions(docId: String): Flow<List<RevisionEntity>> = revisionDao.observeForDoc(docId)

    private fun docFile(id: String): File = File(docsDir, "$id.wdoc")

    suspend fun createFromTemplate(
        kind: TemplateKind,
        defaultFont: String,
        defaultPageSize: PageSizePreset,
        folderId: String? = null,
        customPageSetup: com.example.data.model.PageSetup? = null,
    ): WordDocument = withContext(Dispatchers.IO) {
        val doc = DocumentTemplates.create(kind, defaultFont, defaultPageSize, customPageSetup)
        saveDocument(doc, folderId = folderId)
        doc
    }

    suspend fun loadDocument(id: String): WordDocument? = withContext(Dispatchers.IO) {
        val loaded = DocumentSerializer.readFile(docFile(id)) ?: return@withContext null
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
                isPdfMode = updatedDoc.sourcePdfFile != null,
                isLocked = !updatedDoc.pinHash.isNullOrBlank(),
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
        revisionDao.insert(RevisionEntity(revId, doc.id, label, stats.words, snapFile.name))
    }

    suspend fun loadRevisionDoc(revision: RevisionEntity): WordDocument? = withContext(Dispatchers.IO) {
        DocumentSerializer.readFile(File(revisionsDir, revision.snapshotFile))
    }

    suspend fun restoreRevision(revision: RevisionEntity): WordDocument? = withContext(Dispatchers.IO) {
        val doc = DocumentSerializer.readFile(File(revisionsDir, revision.snapshotFile)) ?: return@withContext null
        saveDocument(doc)
        doc
    }

    suspend fun renameDocument(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val trimmed = newTitle.trim().ifBlank { "Untitled" }
        docDao.rename(id, trimmed)
        val file = docFile(id)
        DocumentSerializer.readFile(file)?.let { DocumentSerializer.writeAtomic(file, it.copy(title = trimmed, updatedAt = System.currentTimeMillis())) }
    }

    suspend fun duplicateDocument(id: String): DocumentEntity? = withContext(Dispatchers.IO) {
        val original = DocumentSerializer.readFile(docFile(id)) ?: return@withContext null
        val meta = docDao.getById(id)
        saveDocument(original.copy(id = UUID.randomUUID().toString(), title = "${original.title} (Copy)", createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()), folderId = meta?.folderId)
    }

    suspend fun setPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) { docDao.setPinned(id, pinned) }
    suspend fun moveToFolder(id: String, folderId: String?) = withContext(Dispatchers.IO) { docDao.moveToFolder(id, folderId) }

    suspend fun setDocumentPinHash(id: String, pinHash: String?) = withContext(Dispatchers.IO) {
        val file = docFile(id)
        DocumentSerializer.readFile(file)?.let {
            val updated = it.copy(pinHash = pinHash)
            DocumentSerializer.writeAtomic(file, updated)
            docDao.setLocked(id, !pinHash.isNullOrBlank())
        }
    }

    suspend fun deleteDocument(id: String) = withContext(Dispatchers.IO) {
        docFile(id).delete()
        revisionDao.getAllForDoc(id).forEach { File(revisionsDir, it.snapshotFile).delete() }
        revisionDao.deleteAllForDoc(id)
        docDao.deleteById(id)
    }

    suspend fun createFolder(name: String) = withContext(Dispatchers.IO) {
        if (name.trim().isNotEmpty()) folderDao.upsert(FolderEntity(UUID.randomUUID().toString(), name.trim()))
    }
    suspend fun deleteFolder(id: String) = withContext(Dispatchers.IO) { docDao.clearFolderReference(id); folderDao.deleteById(id) }

    // Signatures, Snippets, Citations
    suspend fun saveSignature(label: String, fileName: String) = withContext(Dispatchers.IO) {
        signatureDao.upsert(SignatureEntity(UUID.randomUUID().toString(), label.ifBlank { "Signature" }, fileName))
    }
    suspend fun deleteSignature(id: String) = withContext(Dispatchers.IO) { signatureDao.deleteById(id) }

    suspend fun saveSnippet(title: String, content: String) = withContext(Dispatchers.IO) {
        if (content.isNotBlank()) snippetDao.upsert(SnippetEntity(UUID.randomUUID().toString(), title.ifBlank { content.take(18) }, content))
    }
    suspend fun deleteSnippet(id: String) = withContext(Dispatchers.IO) { snippetDao.deleteById(id) }

    suspend fun saveCitation(entity: CitationEntity) = withContext(Dispatchers.IO) { citationDao.upsert(entity) }
    suspend fun deleteCitation(id: String) = withContext(Dispatchers.IO) { citationDao.deleteById(id) }

    // PDF Import Modes
    suspend fun importPdfAsAnnotatable(
        uri: Uri,
        displayName: String,
        onProgress: ((Float, String) -> Unit)? = null,
    ): WordDocument? = withContext(Dispatchers.IO) {
        onProgress?.invoke(0.05f, "Loading PDF…")
        val (fileName, pageCount) = PdfStudioEngine.copyPdfToInternal(context, uri) { p ->
            onProgress?.invoke(p, "Copying PDF (${(p * 100).toInt()}%)…")
        } ?: return@withContext null
        val doc = WordDocument(
            title = displayName.removeSuffix(".pdf").ifBlank { "PDF Document" },
            sourcePdfFile = fileName,
            pdfPageTransforms = List(pageCount) { PdfPageTransform(it) },
        )
        saveDocument(doc)
        doc
    }

    suspend fun importPdfExtractText(
        uri: Uri,
        displayName: String,
        onProgress: ((Float, String) -> Unit)? = null,
    ): WordDocument? = withContext(Dispatchers.IO) {
        onProgress?.invoke(0.02f, "Copying PDF…")
        val (fileName, _) = PdfStudioEngine.copyPdfToInternal(context, uri) { p ->
            onProgress?.invoke(p * 0.35f, "Copying PDF (${(p * 100).toInt()}%)…")
        } ?: return@withContext null
        val extracted = PdfStudioEngine.extractEditableText(PdfStudioEngine.getPdfFile(context, fileName), displayName) { p ->
            onProgress?.invoke(0.35f + p * 0.6f, "Extracting text (${(p * 100).toInt()}%)…")
        }
        onProgress?.invoke(0.97f, "Saving document…")
        saveDocument(extracted)
        onProgress?.invoke(1f, "Done")
        extracted
    }

    suspend fun mergePdfsAsDocument(uris: List<Uri>, title: String = "Merged PDF"): WordDocument? = withContext(Dispatchers.IO) {
        val (fileName, count) = PdfStudioEngine.mergePdfs(context, uris) ?: return@withContext null
        val doc = WordDocument(
            title = title,
            sourcePdfFile = fileName,
            pdfPageTransforms = List(count) { PdfPageTransform(it) },
        )
        saveDocument(doc)
        doc
    }

    suspend fun importFromUri(
        uri: Uri,
        onProgress: ((Float, String) -> Unit)? = null,
    ): WordDocument? = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "Imported"
        val lower = displayName.lowercase()
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        if (lower.endsWith(".pdf") || mime == "application/pdf") {
            return@withContext importPdfAsAnnotatable(uri, displayName, onProgress)
        }
        val doc = context.contentResolver.openInputStream(uri)?.use { stream ->
            when {
                lower.endsWith(".docx") || mime.contains("wordprocessingml") ->
                    DocxEngine.importDocx(context, stream, displayName) { p ->
                        onProgress?.invoke(p, "Reading Word document (${(p * 100).toInt()}%)…")
                    }
                lower.endsWith(".rtf") || mime.contains("rtf") ->
                    RtfEngine.fromRtf(stream.bufferedReader(Charsets.UTF_8).readText(), displayName)
                lower.endsWith(".csv") || mime.contains("csv") ->
                    WordDocument(
                        title = displayName.substringBeforeLast('.').ifBlank { "Table" },
                        blocks = listOf(TableFormulaEngine.fromCsv(stream.bufferedReader(Charsets.UTF_8).readText())),
                    )
                lower.endsWith(".html") || lower.endsWith(".htm") || mime.contains("html") ->
                    TextFormatsEngine.fromHtml(stream.bufferedReader(Charsets.UTF_8).readText(), displayName)
                lower.endsWith(".md") || mime.contains("markdown") ->
                    TextFormatsEngine.fromPlainOrMarkdown(stream.bufferedReader(Charsets.UTF_8).readText(), displayName, isMarkdown = true)
                else -> TextFormatsEngine.fromPlainOrMarkdown(stream.bufferedReader(Charsets.UTF_8).readText(), displayName, isMarkdown = false)
            }
        } ?: return@withContext null
        onProgress?.invoke(0.97f, "Saving document…")
        saveDocument(doc)
        onProgress?.invoke(1f, "Done")
        doc
    }

    suspend fun exportToUri(doc: WordDocument, format: ExportFormat, targetUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { out -> writeFormat(doc, format, out) } != null
            }.getOrDefault(false)
        }

    suspend fun exportPdfSubset(doc: WordDocument, pageIndices: List<Int>, targetUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    PdfStudioEngine.exportAnnotatedPdf(context, doc, out, onlyIndices = pageIndices)
                } != null
            }.getOrDefault(false)
        }

    suspend fun buildShareIntent(doc: WordDocument, format: ExportFormat): Intent =
        withContext(Dispatchers.IO) {
            val safe = doc.title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").ifBlank { "Document" }
            val outFile = File(exportsDir, "$safe.${format.extension}")
            FileOutputStream(outFile).use { writeFormat(doc, format, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

    private suspend fun writeFormat(doc: WordDocument, format: ExportFormat, out: OutputStream) {
        when (format) {
            ExportFormat.DOCX -> DocxEngine.exportDocx(context, doc, out)
            ExportFormat.PDF -> PdfExportEngine.exportPdf(context, doc, out)
            ExportFormat.RTF -> out.write(RtfEngine.toRtf(doc).toByteArray(Charsets.UTF_8))
            ExportFormat.ODT -> OdtEngine.exportOdt(doc, out)
            ExportFormat.HTML -> out.write(TextFormatsEngine.toHtml(doc).toByteArray(Charsets.UTF_8))
            ExportFormat.MARKDOWN -> out.write(TextFormatsEngine.toMarkdown(doc).toByteArray(Charsets.UTF_8))
            ExportFormat.TXT -> out.write(TextFormatsEngine.toPlainText(doc).toByteArray(Charsets.UTF_8))
            ExportFormat.PNG -> PdfExportEngine.exportFirstPagePng(context, doc, out)
            ExportFormat.JPG -> PdfExportEngine.exportFirstPageJpg(context, doc, out)
            ExportFormat.CSV -> {
                val tables = doc.blocks.filterIsInstance<com.example.data.model.DocBlock.Table>()
                val csv = tables.joinToString("\n\n") { TableFormulaEngine.toCsv(it) }
                out.write(csv.toByteArray(Charsets.UTF_8))
            }
        }
    }

    // Full offline library ZIP backup & restore (.wdocbak)
    suspend fun exportFullBackup(out: OutputStream): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            ZipOutputStream(out.buffered()).use { zip ->
                val meta = JSONObject().apply {
                    put("folders", JSONArray().apply {
                        folderDao.getAllOnce().forEach { f -> put(JSONObject().apply { put("id", f.id); put("name", f.name); put("ts", f.createdAt) }) }
                    })
                    put("snippets", JSONArray().apply {
                        snippetDao.getAllOnce().forEach { s -> put(JSONObject().apply { put("id", s.id); put("t", s.title); put("c", s.content) }) }
                    })
                    put("signatures", JSONArray().apply {
                        signatureDao.getAllOnce().forEach { s -> put(JSONObject().apply { put("id", s.id); put("l", s.label); put("f", s.fileName) }) }
                    })
                    put("citations", JSONArray().apply {
                        citationDao.getAllOnce().forEach { c -> put(JSONObject().apply { put("id", c.id); put("a", c.author); put("y", c.year); put("t", c.title); put("s", c.source); put("u", c.url) }) }
                    })
                }
                zip.putNextEntry(ZipEntry("meta.json"))
                zip.write(meta.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                listOf(docsDir to "docs/", ImageHelper.mediaDir(context) to "media/", PdfStudioEngine.pdfsDir(context) to "pdfs/").forEach { (dir, prefix) ->
                    dir.listFiles()?.forEach { f ->
                        if (f.isFile) {
                            zip.putNextEntry(ZipEntry(prefix + f.name))
                            f.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    suspend fun importFullBackup(inp: InputStream): Int = withContext(Dispatchers.IO) {
        var restoredDocs = 0
        runCatching {
            ZipInputStream(inp.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name
                        when {
                            name == "meta.json" -> {
                                val root = JSONObject(String(zip.readBytes(), Charsets.UTF_8))
                                root.optJSONArray("folders")?.let { arr -> for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { folderDao.upsert(FolderEntity(it.getString("id"), it.getString("name"), it.optLong("ts"))) } }
                                root.optJSONArray("snippets")?.let { arr -> for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { snippetDao.upsert(SnippetEntity(it.getString("id"), it.getString("t"), it.getString("c"))) } }
                                root.optJSONArray("signatures")?.let { arr -> for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { signatureDao.upsert(SignatureEntity(it.getString("id"), it.getString("l"), it.getString("f"))) } }
                                root.optJSONArray("citations")?.let { arr -> for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { citationDao.upsert(CitationEntity(it.getString("id"), it.getString("a"), it.getString("y"), it.getString("t"), it.optString("s"), it.optString("u"))) } }
                            }
                            name.startsWith("docs/") -> {
                                val target = File(docsDir, File(name).name)
                                target.writeBytes(zip.readBytes())
                                DocumentSerializer.readFile(target)?.let { saveDocument(it); restoredDocs++ }
                            }
                            name.startsWith("media/") -> {
                                File(ImageHelper.mediaDir(context), File(name).name).writeBytes(zip.readBytes())
                            }
                            name.startsWith("pdfs/") -> {
                                File(PdfStudioEngine.pdfsDir(context), File(name).name).writeBytes(zip.readBytes())
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        restoredDocs
    }

    fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment
}
