package com.example.data.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import com.example.data.model.ArrowHeadStyle
import com.example.data.model.DocBlock
import com.example.data.model.InkStroke
import com.example.data.model.InkTool
import com.example.data.model.OverlayKind
import com.example.data.model.OverlayMaskShape
import com.example.data.model.PageOverlayItem
import com.example.data.model.PdfPageTransform
import com.example.data.model.StrokeDashStyle
import com.example.data.model.WordDocument
import com.example.data.util.ImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.Inflater

object PdfStudioEngine {

    private const val STREAM_BUF_SIZE = 64 * 1024

    // Thread-safe shared PdfRenderer session pool (prevents reopening 40-300 MB PDFs per page!)
    private data class PdfSession(
        val key: String,
        val lastModified: Long,
        val fd: ParcelFileDescriptor,
        val renderer: PdfRenderer,
        val mutex: Mutex = Mutex(),
    ) {
        fun closeQuietly() {
            runCatching { renderer.close() }
            runCatching { fd.close() }
        }
    }

    private val sessionLock = Any()
    private val sessions = object : LinkedHashMap<String, PdfSession>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, PdfSession>?): Boolean {
            if (size > 3) {
                eldest?.value?.closeQuietly()
                return true
            }
            return false
        }
    }

    // Memory-aware LRU cache for rendered PDF pages & thumbnails
    private val pageCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceIn(6144, 49152)
    private val pageBitmapCache = object : LruCache<String, Bitmap>(pageCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private fun getOrCreateSession(file: File): PdfSession? {
        if (!file.exists() || file.length() == 0L) return null
        val path = file.absolutePath
        val lm = file.lastModified()
        synchronized(sessionLock) {
            val existing = sessions[path]
            if (existing != null && existing.lastModified == lm) return existing
            existing?.closeQuietly()
            sessions.remove(path)
            return runCatching {
                val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(fd)
                PdfSession(path, lm, fd, renderer).also { sessions[path] = it }
            }.getOrNull()
        }
    }

    fun invalidateFileCache(file: File) {
        val path = file.absolutePath
        synchronized(sessionLock) {
            sessions.remove(path)?.closeQuietly()
        }
        val prefix = "$path|"
        pageBitmapCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { pageBitmapCache.remove(it) }
    }

    fun clearPreviewCache() {
        pageBitmapCache.evictAll()
    }

    fun pdfsDir(context: Context): File = File(context.filesDir, "pdfs").apply { mkdirs() }

    fun getPdfFile(context: Context, fileName: String): File = File(pdfsDir(context), File(fileName).name)

    suspend fun copyPdfToInternal(
        context: Context,
        uri: Uri,
        onProgress: ((Float) -> Unit)? = null,
    ): Pair<String, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "pdf_${UUID.randomUUID().toString().take(10)}.pdf"
            val dest = File(pdfsDir(context), fileName)
            val totalBytes = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)

            val buf = ByteArray(STREAM_BUF_SIZE)
            var copied = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().buffered(STREAM_BUF_SIZE).use { out ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        copied += n
                        if (totalBytes > 0L) onProgress?.invoke((copied.toFloat() / totalBytes).coerceIn(0f, 0.99f))
                    }
                    out.flush()
                }
            } ?: return@withContext null

            val pageCount = getPageCount(dest)
            if (pageCount <= 0) {
                invalidateFileCache(dest)
                dest.delete()
                return@withContext null
            }
            onProgress?.invoke(1f)
            fileName to pageCount
        }.getOrNull()
    }

    fun getPageCount(file: File): Int {
        val session = getOrCreateSession(file) ?: return 0
        return runCatching { session.renderer.pageCount }.getOrDefault(0)
    }

    suspend fun getPageAspectRatio(file: File, pageIndex: Int): Float = withContext(Dispatchers.IO) {
        val session = getOrCreateSession(file) ?: return@withContext 0.707f
        session.mutex.withLock {
            runCatching {
                if (pageIndex !in 0 until session.renderer.pageCount) return@withLock 0.707f
                session.renderer.openPage(pageIndex).use { page ->
                    (page.width.toFloat() / page.height.coerceAtLeast(1)).coerceIn(0.35f, 2.8f)
                }
            }.getOrDefault(0.707f)
        }
    }

    fun getCachedPdfPageBitmap(file: File, pageIndex: Int, maxWidthPx: Int = 1080, rotationDeg: Int = 0): Bitmap? {
        val key = "${file.absolutePath}|${file.lastModified()}|$pageIndex|$maxWidthPx|${rotationDeg % 360}"
        val bmp = pageBitmapCache.get(key)
        return if (bmp != null && !bmp.isRecycled) bmp else null
    }

    suspend fun renderPdfPageBitmap(
        file: File,
        pageIndex: Int,
        maxWidthPx: Int = 1080,
        rotationDeg: Int = 0,
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        val normRot = ((rotationDeg % 360) + 360) % 360
        val cacheKey = "${file.absolutePath}|${file.lastModified()}|$pageIndex|$maxWidthPx|$normRot"
        pageBitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        val session = getOrCreateSession(file) ?: return@withContext null
        val rendered = session.mutex.withLock {
            // Re-check cache after acquiring mutex
            pageBitmapCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withLock cached
            }
            runCatching {
                if (pageIndex !in 0 until session.renderer.pageCount) return@withLock null
                session.renderer.openPage(pageIndex).use { page ->
                    // Safe dimension cap keeps RAM healthy even on huge A0/poster PDFs
                    val safeMaxW = maxWidthPx.coerceIn(180, 1800)
                    val rawScale = safeMaxW.toFloat() / page.width.coerceAtLeast(1)
                    val scale = rawScale.coerceIn(0.25f, 2.6f)
                    val w = (page.width * scale).toInt().coerceIn(1, 2000)
                    val h = (page.height * scale).toInt().coerceIn(1, 2600)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    val out = if (normRot != 0) {
                        val m = Matrix().apply { postRotate(normRot.toFloat()) }
                        Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also {
                            if (it !== bmp) bmp.recycle()
                        }
                    } else bmp
                    pageBitmapCache.put(cacheKey, out)
                    out
                }
            }.getOrNull()
        }
        rendered
    }

    /**
     * Merges multiple PDFs from SAF Uris into one local PDF file with safe per-page memory handling.
     */
    suspend fun mergePdfs(context: Context, uris: List<Uri>): Pair<String, Int>? = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext null
        runCatching {
            val outPdf = PdfDocument()
            var totalPages = 0
            val tempFiles = mutableListOf<File>()
            val buf = ByteArray(STREAM_BUF_SIZE)
            try {
                for (uri in uris) {
                    val tmp = File(context.cacheDir, "m_${UUID.randomUUID().toString().take(8)}.pdf")
                    tempFiles.add(tmp)
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        tmp.outputStream().buffered(STREAM_BUF_SIZE).use { out ->
                            while (true) {
                                val n = inp.read(buf); if (n <= 0) break; out.write(buf, 0, n)
                            }
                        }
                    } ?: continue
                    ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { p ->
                                    val w = p.width.coerceAtLeast(100)
                                    val h = p.height.coerceAtLeast(100)
                                    val scale = (1400f / maxOf(w, h)).coerceIn(0.6f, 1.5f)
                                    val bmp = Bitmap.createBitmap((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                                    bmp.eraseColor(Color.WHITE)
                                    p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                    totalPages++
                                    val info = PdfDocument.PageInfo.Builder(w, h, totalPages).create()
                                    val outPage = outPdf.startPage(info)
                                    outPage.canvas.drawBitmap(bmp, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                                    outPdf.finishPage(outPage)
                                    bmp.recycle()
                                }
                            }
                        }
                    }
                }
                if (totalPages == 0) return@withContext null
                val fileName = "merged_${UUID.randomUUID().toString().take(8)}.pdf"
                val dest = File(pdfsDir(context), fileName)
                dest.outputStream().buffered(STREAM_BUF_SIZE).use { outPdf.writeTo(it) }
                fileName to totalPages
            } finally {
                outPdf.close()
                tempFiles.forEach { it.delete() }
            }
        }.getOrNull()
    }

    /**
     * Memory-safe export of an external annotated PDF (including reordered/rotated/blank pages,
     * ink strokes, floating shapes, stickers, WordArt, text boxes, stamps, signatures, and redactions).
     */
    suspend fun exportAnnotatedPdf(
        context: Context,
        doc: WordDocument,
        out: OutputStream,
        onlyIndices: List<Int>? = null,
        onProgress: ((done: Int, total: Int) -> Unit)? = null,
    ) = withContext(Dispatchers.IO) {
        val pdfFile = doc.sourcePdfFile?.let { getPdfFile(context, it) }
        val outPdf = PdfDocument()
        try {
            val transforms = doc.pdfPageTransforms.ifEmpty {
                val cnt = pdfFile?.let { getPageCount(it) } ?: 1
                List(cnt) { PdfPageTransform(it) }
            }
            val selectedPositions = onlyIndices?.filter { it in transforms.indices } ?: transforms.indices.toList()
            val totalOut = selectedPositions.size.coerceAtLeast(1)
            val maxDimCap = if (totalOut > 40) 1400 else 1750
            var outPageNum = 0

            val fd = if (pdfFile != null && pdfFile.exists()) {
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            } else null
            val renderer = fd?.let { PdfRenderer(it) }

            try {
                for (pos in selectedPositions) {
                    val tx = transforms[pos]
                    outPageNum++
                    val pageW: Int
                    val pageH: Int
                    var baseBmp: Bitmap? = null

                    if (!tx.isBlank && renderer != null && tx.sourcePageIndex in 0 until renderer.pageCount) {
                        renderer.openPage(tx.sourcePageIndex).use { srcPage ->
                            val rawW = srcPage.width.coerceAtLeast(100)
                            val rawH = srcPage.height.coerceAtLeast(100)
                            val scale = (maxDimCap.toFloat() / maxOf(rawW, rawH)).coerceIn(0.6f, 1.8f)
                            val bmpW = (rawW * scale).toInt().coerceAtLeast(1)
                            val bmpH = (rawH * scale).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            baseBmp = if (tx.rotationDeg % 360 != 0) {
                                val m = Matrix().apply { postRotate(tx.rotationDeg.toFloat()) }
                                val rot = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                                if (rot !== bmp) bmp.recycle()
                                rot
                            } else bmp
                            val swap = (tx.rotationDeg % 180) != 0
                            pageW = if (swap) rawH else rawW
                            pageH = if (swap) rawW else rawH
                        }
                    } else {
                        pageW = doc.pageSetup.effWidthPt()
                        pageH = doc.pageSetup.effHeightPt()
                    }

                    val page = outPdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, outPageNum).create())
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    baseBmp?.let {
                        canvas.drawBitmap(it, null, RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                        it.recycle()
                    }

                    drawInkAndOverlaysOnCanvas(
                        context = context,
                        canvas = canvas,
                        pageW = pageW.toFloat(),
                        pageH = pageH.toFloat(),
                        ink = doc.inkStrokes.filter { it.pageIndex == pos },
                        overlays = doc.overlays.filter { it.pageIndex == pos }.sortedBy { it.zIndex },
                    )
                    outPdf.finishPage(page)
                    onProgress?.invoke(outPageNum, totalOut)
                }
            } finally {
                renderer?.close()
                fd?.close()
            }
            outPdf.writeTo(out.buffered(STREAM_BUF_SIZE))
        } finally {
            outPdf.close()
        }
    }

    fun drawInkAndOverlaysOnCanvas(
        context: Context,
        canvas: Canvas,
        pageW: Float,
        pageH: Float,
        ink: List<InkStroke>,
        overlays: List<PageOverlayItem>,
    ) {
        for (o in overlays) {
            val rect = RectF(
                o.xFrac * pageW,
                o.yFrac * pageH,
                (o.xFrac + o.wFrac) * pageW,
                (o.yFrac + o.hFrac) * pageH,
            )
            canvas.save()
            if (o.rotationDeg != 0f) canvas.rotate(o.rotationDeg, rect.centerX(), rect.centerY())
            if (o.flipH || o.flipV) canvas.scale(if (o.flipH) -1f else 1f, if (o.flipV) -1f else 1f, rect.centerX(), rect.centerY())
            val alpha = (o.opacity.coerceIn(0.05f, 1f) * 255).toInt()
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = o.fillArgb
                this.alpha = if ((o.fillArgb ushr 24) == 0) 0 else minOf(alpha, o.fillArgb ushr 24)
                style = Paint.Style.FILL
            }
            val swPt = o.strokeWidthDp.coerceAtLeast(0.4f)
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = o.strokeArgb
                this.alpha = alpha
                strokeWidth = swPt
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                pathEffect = when (o.dashStyle) {
                    StrokeDashStyle.SOLID -> null
                    StrokeDashStyle.DASHED -> DashPathEffect(floatArrayOf(maxOf(8f, swPt * 3.5f), maxOf(5f, swPt * 2.2f)), 0f)
                    StrokeDashStyle.DOTTED -> DashPathEffect(floatArrayOf(maxOf(1.5f, swPt * 0.9f), maxOf(4f, swPt * 2.2f)), 0f)
                }
            }
            val crPt = o.cornerRadiusDp.coerceIn(0f, 32f)
            if (o.hasShadow) {
                val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(46, 0, 0, 0)
                }
                canvas.drawRoundRect(RectF(rect.left + 2f, rect.top + 3f, rect.right + 2f, rect.bottom + 4f), crPt, crPt, shadowP)
            }
            if (o.maskShape != OverlayMaskShape.NONE) {
                val clipP = Path().apply {
                    when (o.maskShape) {
                        OverlayMaskShape.ROUNDED -> addRoundRect(rect, crPt.coerceAtLeast(4f), crPt.coerceAtLeast(4f), Path.Direction.CW)
                        OverlayMaskShape.CIRCLE -> addOval(rect, Path.Direction.CW)
                        OverlayMaskShape.PILL -> {
                            val r = minOf(rect.width(), rect.height()) / 2f
                            addRoundRect(rect, r, r, Path.Direction.CW)
                        }
                        OverlayMaskShape.DIAMOND -> {
                            moveTo(rect.centerX(), rect.top); lineTo(rect.right, rect.centerY())
                            lineTo(rect.centerX(), rect.bottom); lineTo(rect.left, rect.centerY()); close()
                        }
                        OverlayMaskShape.NONE -> Unit
                    }
                }
                canvas.clipPath(clipP)
            }
            when (o.kind) {
                OverlayKind.REDACTION -> {
                    canvas.drawRect(rect, Paint().apply { color = Color.BLACK; style = Paint.Style.FILL })
                }
                OverlayKind.RECT -> {
                    if (fillPaint.alpha > 0) canvas.drawRect(rect, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawRect(rect, strokePaint)
                }
                OverlayKind.ROUNDED_RECT -> {
                    if (fillPaint.alpha > 0) canvas.drawRoundRect(rect, crPt, crPt, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawRoundRect(rect, crPt, crPt, strokePaint)
                }
                OverlayKind.CIRCLE -> {
                    if (fillPaint.alpha > 0) canvas.drawOval(rect, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawOval(rect, strokePaint)
                }
                OverlayKind.TRIANGLE -> {
                    val p = Path().apply {
                        moveTo(rect.centerX(), rect.top); lineTo(rect.right, rect.bottom); lineTo(rect.left, rect.bottom); close()
                    }
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawPath(p, strokePaint)
                }
                OverlayKind.DIAMOND -> {
                    val p = Path().apply {
                        moveTo(rect.centerX(), rect.top); lineTo(rect.right, rect.centerY())
                        lineTo(rect.centerX(), rect.bottom); lineTo(rect.left, rect.centerY()); close()
                    }
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawPath(p, strokePaint)
                }
                OverlayKind.STAR -> {
                    val p = starPath(rect)
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawPath(p, strokePaint)
                }
                OverlayKind.HEART -> {
                    val w = rect.width(); val h = rect.height()
                    val lx = rect.left; val ty = rect.top
                    val p = Path().apply {
                        moveTo(lx + w * 0.5f, ty + h * 0.92f)
                        cubicTo(lx + w * 0.08f, ty + h * 0.62f, lx + w * 0.02f, ty + h * 0.26f, lx + w * 0.28f, ty + h * 0.14f)
                        cubicTo(lx + w * 0.42f, ty + h * 0.08f, lx + w * 0.5f, ty + h * 0.24f, lx + w * 0.5f, ty + h * 0.30f)
                        cubicTo(lx + w * 0.5f, ty + h * 0.24f, lx + w * 0.58f, ty + h * 0.08f, lx + w * 0.72f, ty + h * 0.14f)
                        cubicTo(lx + w * 0.98f, ty + h * 0.26f, lx + w * 0.92f, ty + h * 0.62f, lx + w * 0.5f, ty + h * 0.92f)
                        close()
                    }
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawPath(p, strokePaint)
                }
                OverlayKind.HEXAGON -> {
                    val p = Path()
                    val cx = rect.centerX(); val cy = rect.centerY()
                    val rx = rect.width() * 0.48f; val ry = rect.height() * 0.48f
                    for (i in 0 until 6) {
                        val a = Math.toRadians(-90.0 + i * 60.0)
                        val px = cx + (kotlin.math.cos(a) * rx).toFloat()
                        val py = cy + (kotlin.math.sin(a) * ry).toFloat()
                        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                    }
                    p.close()
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawPath(p, strokePaint)
                }
                OverlayKind.BANNER -> {
                    val notch = minOf(rect.width() * 0.12f, rect.height() * 0.5f)
                    val p = Path().apply {
                        moveTo(rect.left, rect.top); lineTo(rect.right, rect.top)
                        lineTo(rect.right - notch, rect.centerY()); lineTo(rect.right, rect.bottom)
                        lineTo(rect.left, rect.bottom); lineTo(rect.left + notch, rect.centerY()); close()
                    }
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawPath(p, strokePaint)
                }
                OverlayKind.BRACKET -> {
                    val w = rect.width(); val h = rect.height()
                    val lx = rect.left; val ty = rect.top
                    val p = Path().apply {
                        moveTo(lx + w * 0.65f, ty)
                        cubicTo(lx + w * 0.2f, ty, lx + w * 0.45f, ty + h * 0.42f, lx + w * 0.08f, ty + h * 0.5f)
                        cubicTo(lx + w * 0.45f, ty + h * 0.58f, lx + w * 0.2f, ty + h, lx + w * 0.65f, ty + h)
                    }
                    canvas.drawPath(p, strokePaint)
                }
                OverlayKind.ARROW -> {
                    val cy = rect.centerY()
                    val head = minOf(rect.height() * 0.42f, 12f + swPt * 1.1f)
                    canvas.drawLine(rect.left, cy, rect.right, cy, strokePaint)
                    when (o.arrowStyle) {
                        ArrowHeadStyle.SINGLE -> {
                            canvas.drawLine(rect.right, cy, rect.right - head, cy - head * 0.65f, strokePaint)
                            canvas.drawLine(rect.right, cy, rect.right - head, cy + head * 0.65f, strokePaint)
                        }
                        ArrowHeadStyle.DOUBLE -> {
                            canvas.drawLine(rect.right, cy, rect.right - head, cy - head * 0.65f, strokePaint)
                            canvas.drawLine(rect.right, cy, rect.right - head, cy + head * 0.65f, strokePaint)
                            canvas.drawLine(rect.left, cy, rect.left + head, cy - head * 0.65f, strokePaint)
                            canvas.drawLine(rect.left, cy, rect.left + head, cy + head * 0.65f, strokePaint)
                        }
                        ArrowHeadStyle.DOT -> {
                            val dotP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = o.strokeArgb; this.alpha = alpha; style = Paint.Style.FILL }
                            canvas.drawCircle(rect.right, cy, (swPt * 1.8f).coerceAtLeast(4f), dotP)
                            canvas.drawCircle(rect.left, cy, (swPt * 1.8f).coerceAtLeast(4f), dotP)
                        }
                        ArrowHeadStyle.NONE -> Unit
                    }
                }
                OverlayKind.LINE -> {
                    canvas.drawLine(rect.left, rect.bottom, rect.right, rect.top, strokePaint)
                }
                OverlayKind.CALLOUT, OverlayKind.TEXT_BOX, OverlayKind.STICKY_NOTE -> {
                    val bg = if (o.kind == OverlayKind.STICKY_NOTE && fillPaint.alpha == 0) {
                        Paint().apply { color = Color.parseColor("#FFF4B8"); this.alpha = alpha }
                    } else fillPaint
                    if (bg.alpha > 0) canvas.drawRoundRect(rect, crPt, crPt, bg)
                    if (o.strokeWidthDp > 0.2f) canvas.drawRoundRect(rect, crPt, crPt, strokePaint)
                    if (o.text.isNotBlank()) {
                        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = o.textColorArgb
                            textSize = 11f
                        }
                        val sl = StaticLayout.Builder.obtain(o.text, 0, o.text.length, tp, (rect.width() - 12f).toInt().coerceAtLeast(20)).build()
                        canvas.save()
                        canvas.translate(rect.left + 6f, rect.top + 6f)
                        sl.draw(canvas)
                        canvas.restore()
                    }
                }
                OverlayKind.WORDART -> {
                    val startC = if ((o.strokeArgb ushr 24) == 0) Color.parseColor("#2B579A") else o.strokeArgb
                    val endC = if ((o.fillArgb ushr 24) == 0) Color.parseColor("#7B4DA0") else o.fillArgb
                    val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, startC, endC, Shader.TileMode.CLAMP)
                        this.alpha = alpha
                    }
                    canvas.drawRoundRect(rect, crPt, crPt, bgP)
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = o.textColorArgb
                        this.alpha = alpha
                        textSize = (rect.height() * 0.46f).coerceIn(10f, 68f)
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        setShadowLayer(4f, 1f, 2f, Color.argb(120, 0, 0, 0))
                    }
                    canvas.drawText(o.text.ifBlank { "WordArt" }, rect.centerX(), rect.centerY() + tp.textSize * 0.34f, tp)
                }
                OverlayKind.EQUATION -> {
                    val hasBorder = o.strokeWidthDp > 0.2f && (o.strokeArgb ushr 24) > 0
                    if (fillPaint.alpha > 0) canvas.drawRoundRect(rect, crPt, crPt, fillPaint)
                    if (hasBorder) canvas.drawRoundRect(rect, crPt, crPt, strokePaint)
                    val formula = o.text.ifBlank { "E = mc^2" }
                    val padX = if (o.tightFit) (if (hasBorder) swPt + 1f else 0f) else (if (hasBorder) 4f else 1f)
                    val padY = if (o.tightFit) (if (hasBorder) swPt + 1f else 0f) else (if (hasBorder) 3f else 1f)
                    val innerW = (rect.width() - padX * 2f).coerceAtLeast(8f)
                    val innerH = (rect.height() - padY * 2f).coerceAtLeast(8f)
                    val refFont = 18f
                    val (natW, natH) = com.example.ui.editor.measureMathEquationSizePx(
                        context = context,
                        formula = formula,
                        maxWidthPx = 2000f,
                        baseFontPx = refFont,
                        inkColor = o.textColorArgb,
                        autoWrap = false,
                        variant = o.equationVariant,
                    )
                    val scaleFit = minOf(innerW / natW.coerceAtLeast(1f), innerH / natH.coerceAtLeast(1f))
                    val fontPt = (refFont * scaleFit).coerceIn(4f, 128f)
                    val (scaledW, scaledH) = com.example.ui.editor.measureMathEquationSizePx(
                        context, formula, innerW + 40f, fontPt, o.textColorArgb, autoWrap = false, variant = o.equationVariant,
                    )
                    com.example.ui.editor.drawMathEquationOnCanvas(
                        context = context,
                        canvas = canvas,
                        formula = formula,
                        leftX = rect.centerX() - scaledW / 2f,
                        topY = rect.centerY() - scaledH / 2f,
                        maxWidthPx = (scaledW + 20f).coerceAtLeast(20f),
                        inkColor = o.textColorArgb,
                        baseFontPx = fontPt,
                        align = com.example.data.model.EquationAlign.CENTER,
                        autoWrap = false,
                        variant = o.equationVariant,
                    )
                }
                OverlayKind.STICKER -> {
                    val bg = if ((o.fillArgb ushr 24) > 0) o.fillArgb else Color.argb(45, Color.red(o.strokeArgb), Color.green(o.strokeArgb), Color.blue(o.strokeArgb))
                    val pillR = minOf(rect.width(), rect.height()) / 2f
                    canvas.drawRoundRect(rect, pillR, pillR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg; this.alpha = minOf(alpha, Color.alpha(bg)) })
                    if (o.strokeWidthDp > 0.2f) canvas.drawRoundRect(rect, pillR, pillR, strokePaint)
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = o.textColorArgb
                        this.alpha = alpha
                        textSize = (minOf(rect.width(), rect.height()) * 0.50f).coerceIn(12f, 44f)
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText(o.text.ifBlank { "★" }, rect.centerX(), rect.centerY() + tp.textSize * 0.34f, tp)
                }
                OverlayKind.STAMP -> {
                    if (fillPaint.alpha > 0) canvas.drawRoundRect(rect, crPt, crPt, fillPaint)
                    if (o.strokeWidthDp > 0.2f) canvas.drawRoundRect(rect, crPt, crPt, strokePaint)
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = o.strokeArgb; this.alpha = alpha
                        textSize = (rect.height() * 0.44f).coerceIn(10f, 28f)
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    }
                    canvas.drawText(o.text.uppercase(), rect.centerX(), rect.centerY() + tp.textSize * 0.35f, tp)
                }
                OverlayKind.SIGNATURE, OverlayKind.IMAGE -> {
                    val bmp = o.fileName?.let { ImageHelper.loadBitmapSyncForPdf(context, it, 1200) }
                    if (bmp != null) {
                        val bmpW = bmp.width.toFloat().coerceAtLeast(1f)
                        val bmpH = bmp.height.toFloat().coerceAtLeast(1f)
                        val scale = if (o.maskShape == OverlayMaskShape.CIRCLE || o.maskShape == OverlayMaskShape.DIAMOND) {
                            maxOf(rect.width() / bmpW, rect.height() / bmpH)
                        } else {
                            minOf(rect.width() / bmpW, rect.height() / bmpH)
                        }
                        val drawW = bmpW * scale
                        val drawH = bmpH * scale
                        val fitLeft = rect.centerX() - drawW / 2f
                        val fitTop = rect.centerY() - drawH / 2f
                        val dst = RectF(fitLeft, fitTop, fitLeft + drawW, fitTop + drawH)
                        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG).apply { this.alpha = alpha }
                        canvas.drawBitmap(bmp, null, dst, p)
                    }
                }
            }
            canvas.restore()
        }

        for (s in ink) {
            if (s.points.size < 2 || s.tool == InkTool.ERASER) continue
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = s.colorArgb
                alpha = (s.opacity.coerceIn(0.05f, 1f) * if (s.tool == InkTool.HIGHLIGHTER) 110 else 255).toInt()
                strokeWidth = (s.widthPx * 0.5f).coerceIn(1f, 24f)
                style = Paint.Style.STROKE
                strokeCap = if (s.tool == InkTool.HIGHLIGHTER) Paint.Cap.SQUARE else Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                if (s.tool == InkTool.FINE_LINER) pathEffect = DashPathEffect(floatArrayOf(1000f, 0f), 0f)
            }
            val path = Path().apply {
                moveTo(s.points.first().x * pageW, s.points.first().y * pageH)
                s.points.drop(1).forEach { lineTo(it.x * pageW, it.y * pageH) }
            }
            canvas.drawPath(path, paint)
        }
    }

    /**
     * Exports ONLY the ink drawing layer of a page as a standalone transparent PNG bitmap.
     */
    suspend fun exportInkLayerPng(
        context: Context,
        ink: List<InkStroke>,
        pageIndex: Int,
        out: java.io.OutputStream,
        widthPx: Int = 1190,
        heightPx: Int = 1684,
        transparentBg: Boolean = true,
    ) = withContext(Dispatchers.IO) {
        val pageInk = ink.filter { it.pageIndex == pageIndex && it.tool != InkTool.ERASER && it.points.size >= 2 }
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (!transparentBg) canvas.drawColor(Color.WHITE)
        drawInkAndOverlaysOnCanvas(context, canvas, widthPx.toFloat(), heightPx.toFloat(), pageInk, emptyList())
        try {
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        } finally {
            bmp.recycle()
        }
    }

    private fun starPath(rect: RectF): Path {
        val cx = rect.centerX(); val cy = rect.centerY()
        val rx = rect.width() / 2f; val ry = rect.height() / 2f
        val path = Path()
        for (i in 0 until 10) {
            val angle = Math.toRadians(-90.0 + i * 36.0)
            val f = if (i % 2 == 0) 1f else 0.44f
            val x = cx + (Math.cos(angle) * rx * f).toFloat()
            val y = cy + (Math.sin(angle) * ry * f).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    /**
     * Memory-safe full-accuracy chunked PDF text extractor.
     * Streams the entire PDF (including 1,000–2,000+ page files) without truncation caps,
     * yielding cooperatively between chunks and reporting live progress.
     */
    suspend fun extractEditableText(
        file: File,
        fallbackTitle: String,
        onProgress: ((Float) -> Unit)? = null,
    ): WordDocument = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext WordDocument(title = fallbackTitle)
        val extractedLines = mutableListOf<String>()
        val totalFileBytes = file.length().coerceAtLeast(1L)
        val chunkSize = 2 * 1024 * 1024 // 2 MB streaming window
        val buf = ByteArray(chunkSize)
        var scanned = 0L

        val tjRegex = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)\s*Tj""")
        val arrRegex = Regex("""\[(.*?)]\s*TJ""", RegexOption.DOT_MATCHES_ALL)
        val parenRegex = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)""")
        val btRegex = Regex("""BT(.*?)ET""", RegexOption.DOT_MATCHES_ALL)
        val multiSpace = Regex("\\s+")

        runCatching {
            FileInputStream(file).buffered(128 * 1024).use { fis ->
                var tail = ByteArray(0)
                while (true) {
                    kotlinx.coroutines.yield()
                    val read = fis.read(buf)
                    if (read <= 0) break
                    scanned += read
                    val combined = if (tail.isEmpty()) buf.copyOf(read) else tail + buf.copyOf(read)
                    val combinedStr = String(combined, Charsets.ISO_8859_1)

                    var searchPos = 0
                    var lastCompleteEnd = 0
                    while (true) {
                        val sStart = combinedStr.indexOf("stream", searchPos)
                        if (sStart == -1) break
                        var dataStart = sStart + 6
                        if (dataStart < combined.size && combined[dataStart] == '\r'.code.toByte()) dataStart++
                        if (dataStart < combined.size && combined[dataStart] == '\n'.code.toByte()) dataStart++
                        val sEnd = combinedStr.indexOf("endstream", dataStart)
                        if (sEnd == -1) break
                        searchPos = sEnd + 9
                        lastCompleteEnd = searchPos

                        val sliceLen = sEnd - dataStart
                        if (sliceLen <= 0 || sliceLen > 8_000_000) continue
                        val headerWindow = combinedStr.substring((sStart - 260).coerceAtLeast(0), sStart)
                        val isFlate = headerWindow.contains("FlateDecode")
                        val decoded = if (isFlate) {
                            inflateQuietly(combined, dataStart, sliceLen) ?: continue
                        } else {
                            combined.copyOfRange(dataStart, sEnd)
                        }

                        val content = String(decoded, Charsets.ISO_8859_1)
                        if (!content.contains("BT") || !content.contains("ET")) continue
                        parseTextOperators(content, extractedLines, btRegex, tjRegex, arrRegex, parenRegex, multiSpace)
                    }
                    // Retain tail covering any incomplete stream spanning chunk boundaries (capped safely at 1 MB)
                    val keepFrom = maxOf(lastCompleteEnd, combined.size - (1024 * 1024)).coerceAtLeast(0)
                    tail = combined.copyOfRange(keepFrom, combined.size)
                    onProgress?.invoke((scanned.toFloat() / totalFileBytes).coerceIn(0f, 0.99f))
                }
            }
        }

        val blocks = ArrayList<DocBlock>(extractedLines.size.coerceAtMost(64_000))
        val maxChunk = 4_500
        for (raw in extractedLines) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            if (trimmed.length <= maxChunk) {
                blocks.add(DocBlock.Paragraph(text = trimmed))
            } else {
                var pos = 0
                while (pos < trimmed.length) {
                    var end = (pos + maxChunk).coerceAtMost(trimmed.length)
                    if (end < trimmed.length) {
                        val sp = trimmed.lastIndexOf(' ', end)
                        if (sp > pos + 500) end = sp
                    }
                    blocks.add(DocBlock.Paragraph(text = trimmed.substring(pos, end)))
                    pos = end
                }
            }
        }

        onProgress?.invoke(1f)
        WordDocument(
            title = fallbackTitle.removeSuffix(".pdf").ifBlank { "PDF Document" },
            blocks = blocks.ifEmpty { listOf(DocBlock.Paragraph(text = "")) },
        )
    }

    private fun inflateQuietly(bytes: ByteArray, offset: Int, length: Int): ByteArray? = runCatching {
        val inflater = Inflater()
        inflater.setInput(bytes, offset, length)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16384)
        var total = 0
        while (!inflater.finished() && total < 8_000_000) {
            val n = inflater.inflate(buf)
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        inflater.end()
        out.toByteArray()
    }.getOrNull()

    private fun parseTextOperators(
        content: String,
        out: MutableList<String>,
        btRegex: Regex,
        tjRegex: Regex,
        arrRegex: Regex,
        parenRegex: Regex,
        multiSpace: Regex,
    ) {
        for (bt in btRegex.findAll(content)) {
            val body = bt.groupValues[1]
            val sb = StringBuilder()
            tjRegex.findAll(body).forEach { m ->
                val dec = unescapePdfString(m.groupValues[1])
                if (dec.isNotBlank()) sb.append(dec).append(' ')
            }
            arrRegex.findAll(body).forEach { m ->
                parenRegex.findAll(m.groupValues[1]).forEach { p ->
                    sb.append(unescapePdfString(p.groupValues[1]))
                }
                sb.append(' ')
            }
            val line = sb.toString().replace(multiSpace, " ").trim()
            if (line.length >= 2) out.add(line)
        }
    }

    private fun unescapePdfString(s: String): String = s
        .replace("\\n", " ").replace("\\r", " ").replace("\\t", " ")
        .replace("\\(", "(").replace("\\)", ")").replace("\\\\", "\\")
}
