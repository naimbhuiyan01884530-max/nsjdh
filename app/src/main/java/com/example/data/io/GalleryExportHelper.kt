package com.example.data.io

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.WordDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Zero-permission scoped MediaStore batch exporter for saving document pages
 * as PNG or JPG images into Pictures/WordDoc.
 */
object GalleryExportHelper {

    data class BatchResult(val savedCount: Int, val totalPages: Int, val error: String? = null)

    suspend fun exportPagesToGallery(
        context: Context,
        doc: WordDocument,
        asJpg: Boolean,
        onlyPageIndex: Int? = null,
        maxWidthPx: Int = 1440,
    ): BatchResult = withContext(Dispatchers.IO) {
        val tmpPdf = File(context.cacheDir, "gallery_export_${System.currentTimeMillis()}.pdf")
        try {
            val sourcePdf = if (doc.sourcePdfFile != null) {
                tmpPdf.outputStream().use { PdfStudioEngine.exportAnnotatedPdf(context, doc, it) }
                tmpPdf
            } else {
                tmpPdf.outputStream().use { PdfExportEngine.exportPdf(context, doc, it) }
                tmpPdf
            }
            val total = PdfStudioEngine.getPageCount(sourcePdf).coerceAtLeast(0)
            if (total == 0) return@withContext BatchResult(0, 0, "No pages to export")

            val indices = if (onlyPageIndex != null && onlyPageIndex in 0 until total) {
                listOf(onlyPageIndex)
            } else {
                (0 until total).toList()
            }

            val ext = if (asJpg) "jpg" else "png"
            val mime = if (asJpg) "image/jpeg" else "image/png"
            val fmt = if (asJpg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
            val quality = if (asJpg) 92 else 96
            val baseName = doc.title.trim().replace(Regex("""[\\/:*?"<>|]+"""), "_").ifBlank { "WordDoc" }

            var saved = 0
            val resolver = context.contentResolver
            for (pgIdx in indices) {
                val bmp = PdfStudioEngine.renderPdfPageBitmap(sourcePdf, pgIdx, maxWidthPx = maxWidthPx) ?: continue
                val fileName = "${baseName}_p${pgIdx + 1}.$ext"
                val ok = runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, mime)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WordDoc")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@runCatching false
                    resolver.openOutputStream(uri)?.use { out -> bmp.compress(fmt, quality, out) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    }
                    true
                }.getOrDefault(false)
                bmp.recycle()
                if (ok) saved++
            }
            BatchResult(savedCount = saved, totalPages = indices.size)
        } catch (e: Exception) {
            BatchResult(0, 0, e.message ?: "Export failed")
        } finally {
            tmpPdf.delete()
        }
    }
}
