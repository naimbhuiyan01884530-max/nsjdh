package com.example.data.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.DocBlock
import com.example.data.model.InkStroke
import com.example.data.model.InkTool
import com.example.data.model.OverlayKind
import com.example.data.model.PageOverlayItem
import com.example.data.model.PdfPageTransform
import com.example.data.model.WordDocument
import com.example.data.util.ImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.Inflater

object PdfStudioEngine {

    fun pdfsDir(context: Context): File = File(context.filesDir, "pdfs").apply { mkdirs() }

    fun getPdfFile(context: Context, fileName: String): File = File(pdfsDir(context), File(fileName).name)

    suspend fun copyPdfToInternal(context: Context, uri: Uri): Pair<String, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "pdf_${UUID.randomUUID().toString().take(10)}.pdf"
            val dest = File(pdfsDir(context), fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { out -> input.copyTo(out) }
            } ?: return@withContext null
            val pageCount = getPageCount(dest)
            if (pageCount <= 0) {
                dest.delete()
                return@withContext null
            }
            fileName to pageCount
        }.getOrNull()
    }

    fun getPageCount(file: File): Int {
        if (!file.exists()) return 0
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { it.pageCount }
            }
        }.getOrDefault(0)
    }

    suspend fun renderPdfPageBitmap(
        file: File,
        pageIndex: Int,
        maxWidthPx: Int = 1080,
        rotationDeg: Int = 0,
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    if (pageIndex !in 0 until renderer.pageCount) return@withContext null
                    renderer.openPage(pageIndex).use { page ->
                        val scale = (maxWidthPx.toFloat() / page.width.coerceAtLeast(1)).coerceIn(0.4f, 3.0f)
                        val w = (page.width * scale).toInt().coerceAtLeast(1)
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        if (rotationDeg % 360 != 0) {
                            val m = Matrix().apply { postRotate(rotationDeg.toFloat()) }
                            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                        } else bmp
                    }
                }
            }
        }.getOrNull()
    }

    /**
     * Merges multiple PDFs from SAF Uris into one local PDF file stored inside app storage.
     */
    suspend fun mergePdfs(context: Context, uris: List<Uri>): Pair<String, Int>? = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext null
        runCatching {
            val outPdf = PdfDocument()
            var totalPages = 0
            val tempFiles = mutableListOf<File>()
            try {
                for (uri in uris) {
                    val tmp = File(context.cacheDir, "m_${UUID.randomUUID().toString().take(8)}.pdf")
                    tempFiles.add(tmp)
                    context.contentResolver.openInputStream(uri)?.use { inp ->
                        tmp.outputStream().use { out -> inp.copyTo(out) }
                    } ?: continue
                    ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            for (i in 0 until renderer.pageCount) {
                                renderer.openPage(i).use { p ->
                                    val w = p.width.coerceAtLeast(100)
                                    val h = p.height.coerceAtLeast(100)
                                    val bmp = Bitmap.createBitmap((w * 1.5f).toInt(), (h * 1.5f).toInt(), Bitmap.Config.ARGB_8888)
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
                dest.outputStream().use { outPdf.writeTo(it) }
                fileName to totalPages
            } finally {
                outPdf.close()
                tempFiles.forEach { it.delete() }
            }
        }.getOrNull()
    }

    /**
     * Renders an external annotated PDF (including reordered/rotated/blank pages, ink strokes,
     * draggable shapes, text boxes, stamps, signatures, sticky notes, and permanent redactions).
     */
    suspend fun exportAnnotatedPdf(
        context: Context,
        doc: WordDocument,
        out: OutputStream,
        onlyIndices: List<Int>? = null,
    ) = withContext(Dispatchers.IO) {
        val pdfFile = doc.sourcePdfFile?.let { getPdfFile(context, it) }
        val outPdf = PdfDocument()
        try {
            val transforms = doc.pdfPageTransforms.ifEmpty {
                val cnt = pdfFile?.let { getPageCount(it) } ?: 1
                List(cnt) { PdfPageTransform(it) }
            }
            val selectedPositions = onlyIndices?.filter { it in transforms.indices } ?: transforms.indices.toList()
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
                            val bmp = Bitmap.createBitmap((rawW * 1.8f).toInt(), (rawH * 1.8f).toInt(), Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                            baseBmp = if (tx.rotationDeg % 360 != 0) {
                                val m = Matrix().apply { postRotate(tx.rotationDeg.toFloat()) }
                                val rot = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                                bmp.recycle()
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
                }
            } finally {
                renderer?.close()
                fd?.close()
            }
            outPdf.writeTo(out)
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
        // Draw floating overlays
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
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = o.strokeArgb
                this.alpha = alpha
                strokeWidth = o.strokeWidthDp
                style = Paint.Style.STROKE
            }
            when (o.kind) {
                OverlayKind.REDACTION -> {
                    canvas.drawRect(rect, Paint().apply { color = Color.BLACK; style = Paint.Style.FILL })
                }
                OverlayKind.RECT -> {
                    if (fillPaint.alpha > 0) canvas.drawRect(rect, fillPaint)
                    canvas.drawRect(rect, strokePaint)
                }
                OverlayKind.ROUNDED_RECT -> {
                    if (fillPaint.alpha > 0) canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
                    canvas.drawRoundRect(rect, 10f, 10f, strokePaint)
                }
                OverlayKind.CIRCLE -> {
                    if (fillPaint.alpha > 0) canvas.drawOval(rect, fillPaint)
                    canvas.drawOval(rect, strokePaint)
                }
                OverlayKind.TRIANGLE -> {
                    val p = Path().apply {
                        moveTo(rect.centerX(), rect.top); lineTo(rect.right, rect.bottom); lineTo(rect.left, rect.bottom); close()
                    }
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    canvas.drawPath(p, strokePaint)
                }
                OverlayKind.DIAMOND -> {
                    val p = Path().apply {
                        moveTo(rect.centerX(), rect.top); lineTo(rect.right, rect.centerY())
                        lineTo(rect.centerX(), rect.bottom); lineTo(rect.left, rect.centerY()); close()
                    }
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    canvas.drawPath(p, strokePaint)
                }
                OverlayKind.STAR -> {
                    val p = starPath(rect)
                    if (fillPaint.alpha > 0) canvas.drawPath(p, fillPaint)
                    canvas.drawPath(p, strokePaint)
                }
                OverlayKind.ARROW -> {
                    canvas.drawLine(rect.left, rect.centerY(), rect.right, rect.centerY(), strokePaint)
                    val head = 12f
                    canvas.drawLine(rect.right, rect.centerY(), rect.right - head, rect.centerY() - head * 0.6f, strokePaint)
                    canvas.drawLine(rect.right, rect.centerY(), rect.right - head, rect.centerY() + head * 0.6f, strokePaint)
                }
                OverlayKind.LINE -> {
                    canvas.drawLine(rect.left, rect.bottom, rect.right, rect.top, strokePaint)
                }
                OverlayKind.CALLOUT, OverlayKind.TEXT_BOX, OverlayKind.STICKY_NOTE -> {
                    val bg = if (o.kind == OverlayKind.STICKY_NOTE && fillPaint.alpha == 0) {
                        Paint().apply { color = Color.parseColor("#FFF4B8"); this.alpha = alpha }
                    } else fillPaint
                    if (bg.alpha > 0) canvas.drawRoundRect(rect, 8f, 8f, bg)
                    canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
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
                OverlayKind.STAMP -> {
                    val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = o.strokeArgb; this.alpha = alpha; style = Paint.Style.STROKE; strokeWidth = 2.4f
                    }
                    canvas.drawRoundRect(rect, 6f, 6f, sp)
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = o.strokeArgb; this.alpha = alpha
                        textSize = (rect.height() * 0.44f).coerceIn(10f, 26f)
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
                        val scale = minOf(rect.width() / bmpW, rect.height() / bmpH)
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

        // Draw direct ink strokes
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
     * Lightweight pure-Kotlin PDF text extractor supporting uncompressed and FlateDecode content streams.
     */
    suspend fun extractEditableText(file: File, fallbackTitle: String): WordDocument = withContext(Dispatchers.IO) {
        val raw = runCatching { file.readBytes() }.getOrNull() ?: return@withContext WordDocument(title = fallbackTitle)
        val extractedLines = mutableListOf<String>()
        val rawStr = String(raw, Charsets.ISO_8859_1)

        var searchPos = 0
        var streamCount = 0
        while (streamCount < 150) {
            val sStart = rawStr.indexOf("stream", searchPos)
            if (sStart == -1) break
            var dataStart = sStart + 6
            if (dataStart < raw.size && raw[dataStart] == '\r'.code.toByte()) dataStart++
            if (dataStart < raw.size && raw[dataStart] == '\n'.code.toByte()) dataStart++
            val sEnd = rawStr.indexOf("endstream", dataStart)
            if (sEnd == -1) break
            searchPos = sEnd + 9
            streamCount++

            val slice = raw.copyOfRange(dataStart, sEnd)
            val headerWindow = rawStr.substring((sStart - 240).coerceAtLeast(0), sStart)
            val decoded = if (headerWindow.contains("FlateDecode")) {
                inflateQuietly(slice) ?: continue
            } else slice

            val content = String(decoded, Charsets.ISO_8859_1)
            if (!content.contains("BT") || !content.contains("ET")) continue
            parseTextOperators(content, extractedLines)
            if (extractedLines.size > 1500) break
        }

        val blocks = extractedLines
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { DocBlock.Paragraph(text = it) }

        WordDocument(
            title = fallbackTitle.removeSuffix(".pdf").ifBlank { "PDF Document" },
            blocks = blocks.ifEmpty { listOf(DocBlock.Paragraph(text = "")) },
        )
    }

    private fun inflateQuietly(bytes: ByteArray): ByteArray? = runCatching {
        val inflater = Inflater()
        inflater.setInput(bytes)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (!inflater.finished() && total < 2_000_000) {
            val n = inflater.inflate(buf)
            if (n <= 0) break
            out.write(buf, 0, n)
            total += n
        }
        inflater.end()
        out.toByteArray()
    }.getOrNull()

    private fun parseTextOperators(content: String, out: MutableList<String>) {
        val tjRegex = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)\s*Tj""")
        val arrRegex = Regex("""\[(.*?)]\s*TJ""", RegexOption.DOT_MATCHES_ALL)
        val parenRegex = Regex("""\(([^()\\]*(?:\\.[^()\\]*)*)\)""")

        val btBlocks = Regex("""BT(.*?)ET""", RegexOption.DOT_MATCHES_ALL).findAll(content)
        for (bt in btBlocks) {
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
            val line = sb.toString().replace(Regex("\\s+"), " ").trim()
            if (line.length >= 2) out.add(line)
        }
    }

    private fun unescapePdfString(s: String): String = s
        .replace("\\n", " ").replace("\\r", " ").replace("\\t", " ")
        .replace("\\(", "(").replace("\\)", ")").replace("\\\\", "\\")
}
