package com.example.data.local

import android.content.Context
import com.example.data.model.WordDocument
import java.io.File

/**
 * Lightweight atomic cache storage for crash-recovery drafts (no Room migration needed).
 * Written lazily while editing unsaved changes and cleared on clean explicit save.
 */
object AutoRecoverStore {
    private fun dir(context: Context): File =
        File(context.cacheDir, "autorecover").apply { mkdirs() }

    private fun draftFile(context: Context, docId: String): File =
        File(dir(context), "$docId.draft.wdoc")

    fun writeDraft(context: Context, doc: WordDocument) {
        runCatching { DocumentSerializer.writeAtomic(draftFile(context, doc.id), doc) }
    }

    fun readNewerDraft(context: Context, docId: String, savedUpdatedAt: Long): WordDocument? {
        val f = draftFile(context, docId)
        if (!f.exists()) return null
        val draft = DocumentSerializer.readFile(f) ?: return null
        return if (draft.updatedAt > savedUpdatedAt + 1_000L) draft else null
    }

    fun clearDraft(context: Context, docId: String) {
        runCatching { draftFile(context, docId).delete() }
    }
}
