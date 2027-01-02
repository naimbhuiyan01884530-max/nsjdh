package com.example.data.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.ChartType
import com.example.data.model.CoverStyle
import com.example.data.model.DiagramType
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.ImageFrameStyle
import com.example.data.model.ListType
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageNumberFormat
import com.example.data.model.ParagraphKind
import com.example.data.model.StationeryStyle
import com.example.data.model.TableBorderStyle
import com.example.data.model.TableStylePreset
import com.example.data.model.WordDocument
import com.example.data.util.BarcodeQrEngine
import com.example.data.util.ImageHelper
import com.example.data.util.ScanFilterHelper
import com.example.data.util.TableFormulaEngine
import com.example.ui.editor.PageFragment
import com.example.ui.editor.PageLayoutSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.cos
import kotlin.math.sin

object PdfExportEngine {

    suspend fun exportPdf(context: Context, doc: WordDocument, out: OutputStream) =
        withContext(Dispatchers.IO) {
            if (doc.sourcePdfFile != null) {
                PdfStudioEngine.exportAnnotatedPdf(context, doc, out)
                return@withContext
            }
            val pdf = renderPdfDocument(context, doc)
            try { pdf.writeTo(out) } finally { pdf.close() }
        }

    suspend fun exportFirstPagePng(context: Context, doc: WordDocument, out: OutputStream) =
        withContext(Dispatchers.IO) {
            val tmpFile = java.io.File(context.cacheDir, "snap_${System.currentTimeMillis()}.pdf")
            try {
                tmpFile.outputStream().use { exportPdf(context, doc, it) }
                val bmp = PdfStudioEngine.renderPdfPageBitmap(tmpFile, 0, maxWidthPx = 1240)
                if (bmp != null) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                    bmp.recycle()
                }
            } finally {
                tmpFile.delete()
            }
        }

    suspend fun exportFirstPageJpg(context: Context, doc: WordDocument, out: OutputStream) =
        withContext(Dispatchers.IO) {
            val tmpFile = java.io.File(context.cacheDir, "snap_${System.currentTimeMillis()}.pdf")
            try {
                tmpFile.outputStream().use { exportPdf(context, doc, it) }
                val bmp = PdfStudioEngine.renderPdfPageBitmap(tmpFile, 0, maxWidthPx = 1240)
                if (bmp != null) {
                    bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    bmp.recycle()
                }
            } finally {
                tmpFile.delete()
            }
        }

    /**
     * Streams multiple cloned WordDocuments (used by Mail Merge Lite) into a single multi-page PDF.
     */
    suspend fun exportMergedPdf(context: Context, docs: List<WordDocument>, out: OutputStream) =
        withContext(Dispatchers.IO) {
            if (docs.isEmpty()) return@withContext
            val combinedBlocks = mutableListOf<com.example.data.model.DocBlock>()
            docs.forEachIndexed { idx, d ->
                if (idx > 0) combinedBlocks.add(com.example.data.model.DocBlock.PageBreak())
                combinedBlocks.addAll(d.blocks)
            }
            val merged = docs.first().copy(blocks = combinedBlocks)
            val pdf = renderPdfDocument(context, merged)
            try { pdf.writeTo(out) } finally { pdf.close() }
        }

    fun printDocument(context: Context, doc: WordDocument) {
        val printManager = context.getSystemService(PrintManager::class.java) ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?,
            ) {
                val info = PrintDocumentInfo.Builder("${doc.title}.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out android.print.PageRange>?,
                destination: android.os.ParcelFileDescriptor?,
                cancellationSignal: android.os.CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                if (destination == null) { callback?.onWriteFailed("No destination"); return }
                val pdf = renderPdfDocument(context, doc)
                try {
                    FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
                    callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                } finally {
                    pdf.close()
                }
            }
        }
        printManager.print(doc.title.ifBlank { "WordDoc" }, adapter, PrintAttributes.Builder().build())
    }

    private fun renderPdfDocument(context: Context, doc: WordDocument): PdfDocument {
        val setup = doc.pageSetup
        val pageW = setup.effWidthPt()
        val pageH = setup.effHeightPt()
        val mTop = setup.effTopPt()
        val mBottom = setup.effBottomPt()
        val mLeft = setup.effLeftPt()
        val mRight = setup.effRightPt()
        val colCount = setup.columns.coerceIn(1, 3)
        val colGap = 16f
        val fullContentW = (pageW - mLeft - mRight).coerceAtLeast(100f)
        val colW = (fullContentW - colGap * (colCount - 1)) / colCount

        val topLimit = PageLayoutSpec.contentTopLimitPt(setup)
        val bottomLimit = PageLayoutSpec.contentBottomLimitPt(setup)
        val pageCap = PageLayoutSpec.pageCapPt(setup)

        // Single source of truth: render the exact PageSlices shown on the Editor Canvas
        val pageSlices = com.example.ui.editor.paginateBlocks(
            blocks = doc.blocks,
            setup = setup,
            footnoteCount = doc.footnotes.size,
            context = context,
        )
        val totalPages = pageSlices.size.coerceAtLeast(1)

        // Precompute list & figure counters across doc.blocks so sliced blocks keep exact numbering
        val numberedByIndex = HashMap<Int, Int>()
        val figureByIndex = HashMap<Int, Int>()
        var runningNumber = 0
        var runningFigure = 0
        doc.blocks.forEachIndexed { idx, b ->
            if (b is DocBlock.Paragraph && b.listType == ListType.NUMBERED) {
                runningNumber++
                numberedByIndex[idx] = runningNumber
            } else {
                runningNumber = 0
            }
            if (b is DocBlock.Image) {
                runningFigure++
                figureByIndex[idx] = runningFigure
            }
        }

        val pdf = PdfDocument()
        var pageNumber = 0
        var currentPageObj: PdfDocument.Page? = null
        var canvas = Canvas()
        var y = topLimit
        var curCol = 0
        var lineNumberCounter = 1
        var currentPageLeft = mLeft
        var currentPageRight = mRight
        var currentFullContentW = fullContentW
        var currentColW = colW

        fun decoratePage(c: Canvas, pNum: Int) {
            val pSetup = setup.effectiveForPage(pNum - 1)
            val pBg = pSetup.pageColorArgb ?: Color.WHITE
            val pDark = isDark(pBg)
            val pMuted = if (pDark) Color.parseColor("#9AA4B4") else Color.parseColor("#5A6472")
            val effLeft = pSetup.effLeftPtForPage(pNum - 1)
            val effRight = pSetup.effRightPtForPage(pNum - 1)

            c.drawColor(pBg)
            drawStationery(c, pageW.toFloat(), pageH.toFloat(), effLeft, effRight, mTop, mBottom, pSetup.stationery, pDark)
            if (pSetup.showGridlines && pSetup.stationery != StationeryStyle.GRID) {
                val gp = Paint().apply {
                    color = if (pDark) Color.argb(30, 255, 255, 255) else Color.argb(26, 43, 87, 154)
                    strokeWidth = 0.5f
                }
                val step = 22f
                var gx = step
                while (gx < pageW) { c.drawLine(gx, 0f, gx, pageH.toFloat(), gp); gx += step }
                var gy = step
                while (gy < pageH) { c.drawLine(0f, gy, pageW.toFloat(), gy, gp); gy += step }
            }
            drawPageBorder(c, pageW.toFloat(), pageH.toFloat(), pSetup.pageBorderStyle, pSetup.pageBorderColorArgb, pSetup.pageBorderWidthPt)

            val wmImg = pSetup.watermarkImageFileName
            if (wmImg != null) {
                val bmp = ImageHelper.loadBitmapSyncForPdf(context, wmImg, reqMaxPx = 900)
                if (bmp != null) {
                    val targetW = (pageW * 0.55f * pSetup.watermarkScale).coerceIn(pageW * 0.2f, pageW * 0.92f)
                    val targetH = targetW * (bmp.height.toFloat() / bmp.width.toFloat().coerceAtLeast(1f))
                    val dst = RectF(
                        (pageW - targetW) / 2f,
                        (pageH - targetH) / 2f,
                        (pageW + targetW) / 2f,
                        (pageH + targetH) / 2f,
                    )
                    val ip = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = ((if (pSetup.watermarkWashout) 0.18f else 0.55f) * 255).toInt()
                    }
                    c.save()
                    c.rotate(pSetup.watermarkAngleDeg, pageW / 2f, pageH / 2f)
                    c.drawBitmap(bmp, null, dst, ip)
                    c.restore()
                }
            } else if (pSetup.watermarkText.isNotBlank()) {
                val alpha = (pSetup.watermarkOpacity.coerceIn(0.03f, 0.55f) * 255).toInt()
                val baseCol = pSetup.watermarkColorArgb
                val wmCol = if (pDark && baseCol == 0xFF2B579A.toInt()) Color.argb(alpha, 255, 255, 255)
                    else Color.argb(alpha, Color.red(baseCol), Color.green(baseCol), Color.blue(baseCol))
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = wmCol
                    textSize = (pageW * 0.1f * pSetup.watermarkScale.coerceIn(0.5f, 2.0f)).coerceIn(22f, 110f)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.save()
                c.rotate(pSetup.watermarkAngleDeg, pageW / 2f, pageH / 2f)
                c.drawText(pSetup.watermarkText.uppercase(), pageW / 2f, pageH / 2f, wmPaint)
                c.restore()
            }

            val hideHf = pSetup.differentFirstPage && pNum == 1
            val hdrText = pSetup.headerForPage(pNum - 1)
            val ftrText = pSetup.footerForPage(pNum - 1)
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(72, Color.red(pMuted), Color.green(pMuted), Color.blue(pMuted))
                strokeWidth = 0.5f
            }
            if (!hideHf && hdrText.isNotBlank()) {
                val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(204, Color.red(pMuted), Color.green(pMuted), Color.blue(pMuted))
                    textSize = 9.5f
                }
                val divY = mTop + PageLayoutSpec.HEADER_RESERVE_PT - 4f
                c.drawText(hdrText, effLeft, mTop + PageLayoutSpec.HEADER_RESERVE_PT - 9f, hp)
                c.drawLine(effLeft, divY, pageW - effRight, divY, dividerPaint)
            }
            if (!hideHf && (ftrText.isNotBlank() || pSetup.showPageNumbers)) {
                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(204, Color.red(pMuted), Color.green(pMuted), Color.blue(pMuted))
                    textSize = 9.5f
                }
                val fy = bottomLimit + PageLayoutSpec.FOOTER_RESERVE_PT - 6f
                if (ftrText.isNotBlank()) {
                    val ftrX = if (pSetup.pageNumberAlign == com.example.data.model.PageNumberAlign.LEFT) pageW - effRight - fp.measureText(ftrText) else effLeft
                    c.drawText(ftrText, ftrX, fy, fp)
                }
                if (pSetup.showPageNumbers) {
                    val label = com.example.data.model.formatPageNumberLabel(
                        pageNum1Based = pNum,
                        totalPages = maxOf(totalPages, pNum),
                        format = pSetup.pageNumberFormat,
                        startAt = pSetup.pageNumberStartAt,
                    )
                    val pgX = when (pSetup.pageNumberAlign) {
                        com.example.data.model.PageNumberAlign.LEFT -> effLeft
                        com.example.data.model.PageNumberAlign.CENTER -> (pageW - fp.measureText(label)) / 2f
                        com.example.data.model.PageNumberAlign.RIGHT -> pageW - effRight - fp.measureText(label)
                    }
                    val py = if (pSetup.pageNumberInHeader) (mTop + PageLayoutSpec.HEADER_RESERVE_PT - 9f).coerceAtLeast(14f) else fy
                    c.drawText(label, pgX, py, fp)
                }
            }
        }

        fun finishCurrentPage() {
            val active = currentPageObj ?: return
            PdfStudioEngine.drawInkAndOverlaysOnCanvas(
                context = context,
                canvas = canvas,
                pageW = pageW.toFloat(),
                pageH = pageH.toFloat(),
                ink = doc.inkStrokes.filter { it.pageIndex == pageNumber - 1 },
                overlays = doc.overlays.filter { it.pageIndex == pageNumber - 1 }.sortedBy { it.zIndex },
            )
            pdf.finishPage(active)
            currentPageObj = null
        }

        fun startPdfPage() {
            finishCurrentPage()
            pageNumber++
            val pSetup = setup.effectiveForPage(pageNumber - 1)
            currentPageLeft = pSetup.effLeftPtForPage(pageNumber - 1)
            currentPageRight = pSetup.effRightPtForPage(pageNumber - 1)
            currentFullContentW = (pageW - currentPageLeft - currentPageRight).coerceAtLeast(100f)
            currentColW = (currentFullContentW - colGap * (colCount - 1)) / colCount
            val started = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
            currentPageObj = started
            canvas = started.canvas
            decoratePage(canvas, pageNumber)
            y = topLimit
            curCol = 0
        }

        fun drawParagraphFragment(
            blockIdx: Int,
            block: DocBlock.Paragraph,
            startChar: Int?,
            endChar: Int?,
            isFirstSlice: Boolean,
            isLastSlice: Boolean,
        ) {
            val pSetup = setup.effectiveForPage(pageNumber - 1)
            val pBg = pSetup.pageColorArgb ?: Color.WHITE
            val pInk = if (isDark(pBg)) Color.parseColor("#E3E7EE") else Color.parseColor("#1F242D")
            val pMuted = if (isDark(pBg)) Color.parseColor("#9AA4B4") else Color.parseColor("#5A6472")

            val isQuoteOrCallout = block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT
            val extraTop = if (isFirstSlice) PageLayoutSpec.paragraphExtraTopPt(block) else 0f
            val extraBottom = if (isLastSlice) PageLayoutSpec.paragraphExtraBottomPt(block) else 0f
            val indentPx = PageLayoutSpec.paragraphIndentPt(block, includeFirstLine = true)
            val drawW = PageLayoutSpec.paragraphDrawWidthPt(block, currentColW, includeFirstLine = true)
            val baseSize = block.defaultFontSizeSp.coerceIn(8f, 44f)
            val isBox = block.borderStyle == com.example.data.model.ParagraphBorderStyle.BOX
            val isTopBot = block.borderStyle == com.example.data.model.ParagraphBorderStyle.TOP_BOTTOM
            val isLeftAccent = block.borderStyle == com.example.data.model.ParagraphBorderStyle.LEFT_ACCENT
            val padLeftInside = when {
                block.kind == ParagraphKind.CODE -> 10f
                isBox -> 8f
                isTopBot -> 4f
                else -> 0f
            }

            val layout = if (com.example.data.util.MathAutoDetector.hasInlineMath(block.text) && startChar == null) {
                val baseLayout = com.example.ui.editor.ParagraphLayoutHelper.buildStaticLayout(
                    context = context,
                    block = block,
                    drawW = drawW,
                    defaultInk = pInk,
                    mutedInk = pMuted,
                )
                val segs = com.example.data.util.MathAutoDetector.splitInlineMathSegments(block.text)
                val ssb = android.text.SpannableStringBuilder()
                val inlineFontPx = baseSize.coerceIn(9f, 24f)
                segs.forEach { seg ->
                    when (seg) {
                        is com.example.data.util.InlineMathSegment.Plain -> ssb.append(seg.text)
                        is com.example.data.util.InlineMathSegment.MathExpr -> {
                            val bmpTriple = com.example.ui.editor.renderInlineMathBitmap(
                                context = context,
                                latex = seg.latex,
                                fontPx = inlineFontPx * 1.04f,
                                inkColor = pInk,
                                variant = doc.defaultEquationVariant,
                            )
                            val startIdx = ssb.length
                            ssb.append("□")
                            if (bmpTriple != null) {
                                val (bmp, asc, desc) = bmpTriple
                                val span = object : android.text.style.ReplacementSpan() {
                                    override fun getSize(
                                        paint: Paint, text: CharSequence, start: Int, end: Int, fm: Paint.FontMetricsInt?,
                                    ): Int {
                                        if (fm != null) {
                                            val ai = (-asc).toInt()
                                            val di = desc.toInt()
                                            if (ai < fm.ascent) fm.ascent = ai
                                            if (di > fm.descent) fm.descent = di
                                            if (ai < fm.top) fm.top = ai
                                            if (di > fm.bottom) fm.bottom = di
                                        }
                                        return bmp.width
                                    }
                                    override fun draw(
                                        canvas: Canvas, text: CharSequence, start: Int, end: Int,
                                        x: Float, top: Int, y: Int, bottom: Int, paint: Paint,
                                    ) {
                                        canvas.drawBitmap(bmp, x, y - asc, null)
                                    }
                                }
                                ssb.setSpan(span, startIdx, startIdx + 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            } else {
                                ssb.replace(startIdx, startIdx + 1, seg.latex)
                            }
                        }
                    }
                }
                StaticLayout.Builder.obtain(ssb, 0, ssb.length, baseLayout.paint, drawW.toInt().coerceAtLeast(32))
                    .setAlignment(baseLayout.alignment)
                    .setLineSpacing(0f, 1.18f)
                    .build()
            } else {
                com.example.ui.editor.ParagraphLayoutHelper.buildStaticLayout(
                    context = context,
                    block = block,
                    drawW = drawW,
                    defaultInk = pInk,
                    mutedInk = pMuted,
                )
            }
            val lineCount = layout.lineCount.coerceAtLeast(1)

            // Resolve visual line indices [firstLine, lastLineExclusive)
            val firstLine: Int
            val lastLineExcl: Int
            if (startChar == null || endChar == null || block.text.isEmpty()) {
                firstLine = 0
                lastLineExcl = lineCount
            } else {
                val safeStart = startChar.coerceIn(0, block.text.length)
                val safeEnd = endChar.coerceIn(safeStart, block.text.length)
                var sLine = 0
                while (sLine < lineCount - 1 && layout.getLineEnd(sLine) <= safeStart) sLine++
                var eLine = sLine + 1
                while (eLine < lineCount && layout.getLineStart(eLine) < safeEnd) eLine++
                firstLine = sLine
                lastLineExcl = eLine.coerceIn(firstLine + 1, lineCount)
            }

            val bandTopInLayout = layout.getLineTop(firstLine).toFloat()
            val bandBotInLayout = layout.getLineBottom(lastLineExcl - 1).toFloat()
            val bandH = (bandBotInLayout - bandTopInLayout).coerceAtLeast(1f)

            val topPad = if (isFirstSlice) block.spaceBeforeDp else PageLayoutSpec.CONTINUATION_SLICE_TOP_PAD_PT
            val botPad = if (isLastSlice) PageLayoutSpec.paragraphSpaceAfterPt(block) else 0f

            val drawX = currentPageLeft + curCol * (currentColW + colGap)
            val boxTop = y + topPad
            val bandY = boxTop + extraTop
            val boxBot = bandY + bandH + extraBottom

            if (setup.showLineNumbers && block.text.isNotBlank() && isFirstSlice) {
                val lnp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(140, Color.red(pMuted), Color.green(pMuted), Color.blue(pMuted))
                    textSize = 8f
                }
                canvas.drawText("$lineNumberCounter", (drawX - 18f).coerceAtLeast(6f), bandY + baseSize, lnp)
                lineNumberCounter++
            }

            // Paragraph background / border decorations matching EditorBlockViews.kt
            val boxLeft = drawX + block.indentLevel * PageLayoutSpec.INDENT_STEP_PT + block.firstLineIndentDp
            val boxRight = drawX + currentColW
            if (block.shadingColorArgb != null && (block.shadingColorArgb ushr 24) > 0) {
                canvas.drawRect(boxLeft, boxTop, boxRight, boxBot, Paint().apply { color = block.shadingColorArgb })
            } else if (block.kind == ParagraphKind.CALLOUT) {
                canvas.drawRoundRect(
                    RectF(boxLeft, boxTop, boxRight, boxBot),
                    6f, 6f, Paint().apply { color = Color.argb(22, 43, 87, 154) },
                )
            } else if (block.kind == ParagraphKind.CODE) {
                canvas.drawRoundRect(
                    RectF(boxLeft, boxTop, boxRight, boxBot),
                    6f, 6f, Paint().apply { color = Color.argb(16, 128, 138, 155) },
                )
            }

            if (isQuoteOrCallout || isLeftAccent) {
                canvas.drawRect(boxLeft, boxTop, boxLeft + 3f, boxBot, Paint().apply { color = Color.parseColor("#2B579A") })
            } else if (isBox) {
                canvas.drawRoundRect(
                    RectF(boxLeft, boxTop, boxRight, boxBot),
                    6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(115, 43, 87, 154)
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    },
                )
            } else if (isTopBot) {
                val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(102, Color.red(pMuted), Color.green(pMuted), Color.blue(pMuted))
                    strokeWidth = 0.8f
                }
                canvas.drawLine(boxLeft, boxTop, boxRight, boxTop, bp)
                canvas.drawLine(boxLeft, boxBot, boxRight, boxBot, bp)
            }

            // List marker only on the first slice
            if (isFirstSlice && block.listType != ListType.NONE) {
                val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = pInk
                    textSize = baseSize
                    typeface = com.example.ui.theme.resolveAndroidTypeface(
                        context = context,
                        key = if (block.kind == ParagraphKind.CODE) "JetBrains Mono" else block.defaultFontFamily,
                        bold = block.kind.isBoldDefault,
                        italic = block.kind == ParagraphKind.QUOTE,
                    )
                }
                val prefix = when (block.listType) {
                    ListType.BULLET -> block.bulletGlyph.glyph
                    ListType.NUMBERED -> "${numberedByIndex[blockIdx] ?: 1}."
                    ListType.CHECKLIST -> if (block.isChecked) "☑" else "☐"
                    ListType.NONE -> null
                }
                if (prefix != null) {
                    val mx = boxLeft + (if (isQuoteOrCallout || isLeftAccent) PageLayoutSpec.QUOTE_BAR_RESERVE_PT else 0f) + padLeftInside
                    canvas.drawText(prefix, mx, bandY + baseSize * 0.92f, markerPaint)
                }
            }

            val textX = drawX + indentPx + padLeftInside
            canvas.save()
            canvas.translate(textX, bandY - bandTopInLayout)
            canvas.clipRect(-4f, bandTopInLayout, drawW + 6f, bandBotInLayout)
            layout.draw(canvas)
            canvas.restore()

            y = boxBot + botPad
        }

        fun drawWholeBlock(blockIdx: Int, block: DocBlock) {
            val pSetup = setup.effectiveForPage(pageNumber - 1)
            val pageBg = pSetup.pageColorArgb ?: Color.WHITE
            val defaultInk = if (isDark(pageBg)) Color.parseColor("#E3E7EE") else Color.parseColor("#1F242D")
            val mutedInk = if (isDark(pageBg)) Color.parseColor("#9AA4B4") else Color.parseColor("#5A6472")
            val colX = currentPageLeft + curCol * (currentColW + colGap)

            when (block) {
                is DocBlock.PageBreak, is DocBlock.SectionBreak -> Unit // PageSlice already enforces the page boundary

                is DocBlock.CoverPage -> {
                    drawCoverPage(canvas, pageW.toFloat(), pageH.toFloat(), block, pageBg)
                    y = bottomLimit
                }

                is DocBlock.Divider -> {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = mutedInk
                        strokeWidth = if (block.style == DividerStyle.THICK) 2.5f else 0.9f
                        if (block.style == DividerStyle.DASHED) pathEffect = DashPathEffect(floatArrayOf(8f, 5f), 0f)
                    }
                    canvas.drawLine(colX, y + 8f, colX + currentColW, y + 8f, p)
                    y += 18f
                }

                is DocBlock.Paragraph -> {
                    drawParagraphFragment(blockIdx, block, null, null, isFirstSlice = true, isLastSlice = true)
                }

                is DocBlock.Table -> {
                    val cols = block.rows.maxOfOrNull { it.size } ?: 1
                    val cw = currentColW / cols
                    val pad = 5f
                    val tblTheme = com.example.data.util.TableStylePalette.of(block.stylePreset)
                    val effBorder = com.example.data.util.TableStylePalette.effectiveBorderStyle(block)
                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (effBorder == TableBorderStyle.OUTER_BOX) Color.parseColor("#374151") else tblTheme.borderArgb
                        style = Paint.Style.STROKE
                        strokeWidth = block.borderWidthPt.coerceIn(0.3f, 5f)
                    }
                    val heavyRule = Paint(border).apply {
                        strokeWidth = (block.borderWidthPt * 1.8f).coerceIn(1.2f, 3.2f)
                    }
                    block.rows.forEachIndexed { rIdx, row ->
                        val isHdr = block.hasHeaderRow && rIdx == 0
                        val isTotal = block.hasTotalRow && rIdx == block.rows.lastIndex && rIdx > 0
                        val isFirstColBold = block.highlightFirstCol
                        val layouts = row.mapIndexed { cIdx, cell ->
                            val disp = TableFormulaEngine.evaluateCell(block, rIdx, cIdx)
                            val useBold = cell.bold || isHdr || isTotal || (isFirstColBold && cIdx == 0)
                            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                textSize = 10f
                                color = cell.textColorArgb ?: if (isHdr && tblTheme.isDarkHeader) Color.WHITE else defaultInk
                                typeface = if (useBold) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
                            }
                            val align = when (cell.align) {
                                DocAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                                DocAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                                else -> Layout.Alignment.ALIGN_NORMAL
                            }
                            StaticLayout.Builder.obtain(disp, 0, disp.length, tp, (cw - pad * 2f).toInt().coerceAtLeast(18))
                                .setAlignment(align)
                                .build()
                        }
                        val rh = maxOf((layouts.maxOfOrNull { it.height } ?: 14) + pad * 2f, block.rowHeightDp)
                        if (y + rh > bottomLimit && y > topLimit + 4f) startPdfPage()
                        layouts.forEachIndexed { cIdx, sl ->
                            val left = currentPageLeft + cIdx * cw
                            val rect = RectF(left, y, left + cw, y + rh)
                            val bg = com.example.data.util.TableStylePalette.cellBackgroundArgb(block, rIdx, cIdx)
                            if (bg != null) canvas.drawRect(rect, Paint().apply { color = bg })
                            when (effBorder) {
                                TableBorderStyle.NONE -> Unit
                                TableBorderStyle.HORIZONTAL -> {
                                    canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, border)
                                }
                                TableBorderStyle.MINIMAL -> {
                                    if (isHdr) canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, border)
                                }
                                TableBorderStyle.BOOKTABS -> {
                                    if (rIdx == 0) canvas.drawLine(rect.left, rect.top, rect.right, rect.top, heavyRule)
                                    if (isHdr) canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, border)
                                    if (isTotal) canvas.drawLine(rect.left, rect.top, rect.right, rect.top, border)
                                    if (rIdx == block.rows.lastIndex) canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, heavyRule)
                                }
                                TableBorderStyle.OUTER_BOX -> {
                                    if (rIdx == 0) canvas.drawLine(rect.left, rect.top, rect.right, rect.top, border)
                                    if (rIdx == block.rows.lastIndex) canvas.drawLine(rect.left, rect.bottom, rect.right, rect.bottom, border)
                                    if (cIdx == 0) canvas.drawLine(rect.left, rect.top, rect.left, rect.bottom, border)
                                    if (cIdx == row.lastIndex) canvas.drawLine(rect.right, rect.top, rect.right, rect.bottom, border)
                                }
                                TableBorderStyle.FULL_GRID -> canvas.drawRect(rect, border)
                            }
                            if (isTotal && effBorder != TableBorderStyle.NONE && effBorder != TableBorderStyle.BOOKTABS) {
                                canvas.drawLine(rect.left, rect.top, rect.right, rect.top, heavyRule)
                            }
                            canvas.save(); canvas.translate(left + pad, y + pad); sl.draw(canvas); canvas.restore()
                        }
                        y += rh
                    }
                    y += 10f
                }

                is DocBlock.Image -> {
                    val raw = ImageHelper.loadBitmapSyncForPdf(context, block.fileName, 1100)
                    if (raw != null) {
                        val figNum = figureByIndex[blockIdx] ?: 1
                        val bmp = ScanFilterHelper.applyFilterAndRotation(raw, block.filterMode, block.rotationDeg)
                        val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.2f, 5f)
                        val maxW = currentFullContentW * block.widthFraction.coerceIn(0.18f, 1.0f)
                        val maxH = (pageCap * 0.62f).coerceAtLeast(120f)
                        val dh = (maxW / aspect).coerceAtMost(maxH)
                        val dw = dh * aspect
                        val extraFrameBot = if (block.frameStyle == ImageFrameStyle.POLAROID) 20f else 0f
                        val lx = when (block.align) {
                            DocAlign.LEFT -> currentPageLeft
                            DocAlign.RIGHT -> pageW - currentPageRight - dw
                            else -> currentPageLeft + (currentFullContentW - dw) / 2f
                        } + block.offsetXDp
                        val ly = y + block.offsetYDp
                        val imgRect = RectF(lx, ly, lx + dw, ly + dh)
                        when (block.frameStyle) {
                            ImageFrameStyle.POLAROID -> {
                                canvas.drawRoundRect(RectF(lx - 6f, ly - 6f, lx + dw + 6f, ly + dh + 22f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; setShadowLayer(5f, 0f, 2f, Color.argb(45, 0, 0, 0)) })
                                canvas.drawRoundRect(RectF(lx - 6f, ly - 6f, lx + dw + 6f, ly + dh + 22f), 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0"); style = Paint.Style.STROKE; strokeWidth = 0.8f })
                            }
                            ImageFrameStyle.SHADOW -> {
                                canvas.drawRoundRect(RectF(lx + 2f, ly + 3f, lx + dw + 3f, ly + dh + 4f), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 0, 0, 0) })
                            }
                            ImageFrameStyle.DOUBLE_FRAME -> {
                                canvas.drawRect(RectF(lx - 4f, ly - 4f, lx + dw + 4f, ly + dh + 4f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); style = Paint.Style.STROKE; strokeWidth = 1.4f })
                                canvas.drawRect(RectF(lx - 1.5f, ly - 1.5f, lx + dw + 1.5f, ly + dh + 1.5f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); style = Paint.Style.STROKE; strokeWidth = 0.6f })
                            }
                            ImageFrameStyle.NEWSPAPER -> {
                                canvas.drawRect(RectF(lx - 3f, ly - 3f, lx + dw + 3f, ly + dh + 3f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1F2937"); style = Paint.Style.STROKE; strokeWidth = 2f })
                            }
                            ImageFrameStyle.ROUNDED, ImageFrameStyle.NONE -> Unit
                        }
                        canvas.save()
                        val maskPath = when (block.maskShape) {
                            com.example.data.model.OverlayMaskShape.CIRCLE -> Path().apply { addOval(imgRect, Path.Direction.CW) }
                            com.example.data.model.OverlayMaskShape.PILL -> Path().apply { val r = minOf(imgRect.width(), imgRect.height()) / 2f; addRoundRect(imgRect, r, r, Path.Direction.CW) }
                            com.example.data.model.OverlayMaskShape.DIAMOND -> Path().apply {
                                moveTo(imgRect.centerX(), imgRect.top); lineTo(imgRect.right, imgRect.centerY())
                                lineTo(imgRect.centerX(), imgRect.bottom); lineTo(imgRect.left, imgRect.centerY()); close()
                            }
                            com.example.data.model.OverlayMaskShape.ROUNDED -> Path().apply { addRoundRect(imgRect, 14f, 14f, Path.Direction.CW) }
                            com.example.data.model.OverlayMaskShape.NONE -> if (block.frameStyle == ImageFrameStyle.ROUNDED) Path().apply { addRoundRect(imgRect, 12f, 12f, Path.Direction.CW) } else null
                        }
                        if (maskPath != null) canvas.clipPath(maskPath)
                        canvas.drawBitmap(bmp, null, imgRect, Paint(Paint.FILTER_BITMAP_FLAG))
                        canvas.restore()
                        if (block.hasBorder && block.frameStyle == ImageFrameStyle.NONE) {
                            canvas.drawRect(imgRect, Paint().apply { color = mutedInk; style = Paint.Style.STROKE; strokeWidth = 1f })
                        }
                        y += dh + extraFrameBot + 6f
                        val capText = buildString {
                            if (block.autoFigureNumber) append("Figure $figNum")
                            if (block.autoFigureNumber && block.caption.isNotBlank()) append(": ")
                            append(block.caption)
                        }
                        if (capText.isNotBlank()) {
                            val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 9.5f; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC) }
                            canvas.drawText(capText, pageW / 2f, y + 8f, cp)
                            y += 16f
                        }
                    }
                }

                is DocBlock.Chart -> {
                    val ch = 175f * block.blockScale.coerceIn(0.45f, 1.5f)
                    val cw = currentFullContentW * block.blockScale.coerceIn(0.45f, 1.0f)
                    val lx = currentPageLeft + (currentFullContentW - cw) / 2f + block.offsetXDp
                    val ly = y + block.offsetYDp
                    drawChartOnPdf(canvas, RectF(lx, ly, lx + cw, ly + ch), block, defaultInk, mutedInk)
                    y += ch + 10f
                }

                is DocBlock.Diagram -> {
                    val dh = 120f * block.blockScale.coerceIn(0.45f, 1.5f)
                    val dw = currentFullContentW * block.blockScale.coerceIn(0.45f, 1.0f)
                    val lx = currentPageLeft + (currentFullContentW - dw) / 2f + block.offsetXDp
                    val ly = y + block.offsetYDp
                    drawDiagramOnPdf(canvas, RectF(lx, ly, lx + dw, ly + dh), block, defaultInk)
                    y += dh + 10f
                }

                is DocBlock.Equation -> {
                    val eqInk = com.example.ui.editor.resolveEquationInkColor(block.boxStyle, block.variant, block.inkColorArgb)
                    val eqFontPt = PageLayoutSpec.equationBaseFontPt(block)
                    val hasBox = block.boxStyle != com.example.data.model.EquationBoxStyle.NONE
                    val padX = when { block.tightPadding -> 2f; hasBox -> 14f; else -> 2f }
                    val padY = when { block.tightPadding -> 1f; hasBox -> if (block.isCompact) 8f else 12f; else -> if (block.isCompact) 3f else 6f }
                    val captionH = if (block.label.isNotBlank()) 18f else 0f
                    val innerMaxW = (currentFullContentW - padX * 2f).coerceAtLeast(80f)
                    val (eqW, eqContentH) = com.example.ui.editor.measureMathEquationSizePx(
                        context = context,
                        formula = block.formula,
                        maxWidthPx = innerMaxW,
                        baseFontPx = eqFontPt,
                        inkColor = eqInk,
                        autoWrap = block.autoWrap,
                        variant = block.variant,
                    )
                    val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (block.boxStyle == com.example.data.model.EquationBoxStyle.DARK_NOTE) Color.parseColor("#B4C0D2") else mutedInk
                        textSize = (eqFontPt * 0.72f).coerceIn(8.5f, 13f)
                        typeface = com.example.ui.theme.resolveBengaliTypeface(context, "Noto Serif Bengali", bold = false, italic = false)
                    }
                    val captionW = if (block.label.isNotBlank()) captionPaint.measureText(block.label) else 0f
                    val tightW = (maxOf(eqW, captionW) + padX * 2f).coerceAtMost(currentFullContentW)
                    val eh = (eqContentH + captionH + padY * 2f).coerceAtLeast(18f)

                    val boxLeft = when (block.align) {
                        com.example.data.model.EquationAlign.LEFT -> currentPageLeft
                        com.example.data.model.EquationAlign.CENTER -> currentPageLeft + (currentFullContentW - tightW) / 2f
                        com.example.data.model.EquationAlign.RIGHT -> currentPageLeft + currentFullContentW - tightW
                    } + block.offsetXDp
                    val r = RectF(boxLeft, y + block.offsetYDp, boxLeft + tightW, y + block.offsetYDp + eh)
                    if (hasBox) {
                        if (block.boxStyle == com.example.data.model.EquationBoxStyle.THIN_BORDER) {
                            canvas.drawRoundRect(r, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = Color.parseColor("#6B2B579A")
                                style = Paint.Style.STROKE
                                strokeWidth = block.borderWidthDp.coerceIn(0.3f, 8f)
                            })
                        } else {
                            com.example.ui.editor.drawEquationBoxDecoration(canvas, r, block.boxStyle)
                        }
                    }
                    val leftAccentShift = if (block.boxStyle == com.example.data.model.EquationBoxStyle.LEFT_ACCENT) 6f else 0f
                    var drawY = r.top + padY
                    if (block.label.isNotBlank()) {
                        val capX = when (block.align) {
                            com.example.data.model.EquationAlign.LEFT -> r.left + padX + leftAccentShift
                            com.example.data.model.EquationAlign.CENTER -> r.centerX() - captionW / 2f
                            com.example.data.model.EquationAlign.RIGHT -> r.right - padX - captionW
                        }
                        canvas.drawText(block.label, capX, drawY + captionPaint.textSize * 0.85f, captionPaint)
                        drawY += captionH
                    }
                    com.example.ui.editor.drawMathEquationOnCanvas(
                        context = context,
                        canvas = canvas,
                        formula = block.formula,
                        leftX = r.left + padX + leftAccentShift,
                        topY = drawY,
                        maxWidthPx = (tightW - padX * 2f - leftAccentShift).coerceAtLeast(40f),
                        inkColor = eqInk,
                        baseFontPx = eqFontPt,
                        align = block.align,
                        autoWrap = block.autoWrap,
                        variant = block.variant,
                    )
                    y += eh + if (block.isCompact) 4f else 8f
                }

                is DocBlock.CodeBlockQr -> {
                    val sc = block.blockScale.coerceIn(0.45f, 1.8f)
                    val bmp = if (block.isQr) BarcodeQrEngine.generateQrBitmap(block.payload, 7) else BarcodeQrEngine.generateCode128Bitmap(block.payload, 110, 2)
                    val dw = (if (block.isQr) 96f else 190f) * sc
                    val dh = (if (block.isQr) 96f else 62f) * sc
                    val lx = currentPageLeft + (currentFullContentW - dw) / 2f + block.offsetXDp
                    val ly = y + block.offsetYDp
                    canvas.drawBitmap(bmp, null, RectF(lx, ly, lx + dw, ly + dh), Paint(Paint.FILTER_BITMAP_FLAG))
                    bmp.recycle()
                    y += dh + 8f
                    if (block.caption.isNotBlank()) {
                        val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 9f; textAlign = Paint.Align.CENTER }
                        canvas.drawText(block.caption, pageW / 2f, y + 6f, cp)
                        y += 14f
                    }
                }

                is DocBlock.TableOfContents -> {
                    val headings = doc.blocks.filterIsInstance<DocBlock.Paragraph>().filter {
                        it.text.isNotBlank() && it.kind in setOf(ParagraphKind.TITLE, ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3)
                    }
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    canvas.drawText(block.title, colX, y + 12f, tp); y += 22f
                    val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = defaultInk; textSize = 10.5f }
                    headings.forEach { h ->
                        if (y + 16f > bottomLimit) startPdfPage()
                        val ind = if (h.kind == ParagraphKind.HEADING_2) 12f else if (h.kind == ParagraphKind.HEADING_3) 24f else 0f
                        canvas.drawText(h.text, currentPageLeft + ind, y + 10f, rp); y += 16f
                    }
                    y += 8f
                }

                is DocBlock.ListOfFigures -> {
                    val figs = doc.blocks.mapNotNull { b ->
                        when (b) {
                            is DocBlock.Chart -> "Chart: ${b.title}"
                            is DocBlock.Diagram -> "Diagram: ${b.title}"
                            is DocBlock.Image -> if (b.caption.isNotBlank()) "Figure: ${b.caption}" else null
                            is DocBlock.Table -> "Table (${b.rows.size}×${b.rows.firstOrNull()?.size ?: 0})"
                            else -> null
                        }
                    }
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    canvas.drawText(block.title, currentPageLeft, y + 12f, tp); y += 22f
                    val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = defaultInk; textSize = 10.5f }
                    figs.forEach { f ->
                        if (y + 16f > bottomLimit) startPdfPage()
                        canvas.drawText("• $f", currentPageLeft, y + 10f, rp); y += 15f
                    }
                    y += 8f
                }

                is DocBlock.Bibliography -> {
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    canvas.drawText(block.title, currentPageLeft, y + 12f, tp); y += 22f
                }

                is DocBlock.WordArt -> {
                    val sc = block.blockScale.coerceIn(0.45f, 2.2f)
                    val wh = 48f * sc
                    val ww = currentFullContentW * sc.coerceAtMost(1f)
                    val lx = currentPageLeft + (currentFullContentW - ww) / 2f + block.offsetXDp
                    val ly = y + block.offsetYDp
                    val r = RectF(lx, ly, lx + ww, ly + wh)
                    val (c1, c2) = when (block.style) {
                        com.example.data.model.WordArtStyle.GRADIENT_BLUE -> 0xFF1E3A8A.toInt() to 0xFF0EA5E9.toInt()
                        com.example.data.model.WordArtStyle.SUNSET -> 0xFFDC2626.toInt() to 0xFFF97316.toInt()
                        com.example.data.model.WordArtStyle.EMERALD -> 0xFF065F46.toInt() to 0xFF10B981.toInt()
                        com.example.data.model.WordArtStyle.SHADOW_DARK -> 0xFF0F172A.toInt() to 0xFF334155.toInt()
                        com.example.data.model.WordArtStyle.RIBBON -> 0xFF6B21A8.toInt() to 0xFFEC4899.toInt()
                        com.example.data.model.WordArtStyle.OUTLINE -> Color.WHITE to Color.WHITE
                    }
                    if (block.style == com.example.data.model.WordArtStyle.OUTLINE) {
                        canvas.drawRoundRect(r, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.parseColor("#2B579A"); style = Paint.Style.STROKE; strokeWidth = 2f
                        })
                    } else {
                        canvas.drawRoundRect(r, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = LinearGradient(r.left, r.top, r.right, r.bottom, c1, c2, Shader.TileMode.CLAMP)
                        })
                    }
                    val wp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (block.style == com.example.data.model.WordArtStyle.OUTLINE) Color.parseColor("#2B579A") else Color.WHITE
                        textSize = 20f
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        if (block.style != com.example.data.model.WordArtStyle.OUTLINE) {
                            setShadowLayer(4f, 1.5f, 2f, Color.argb(90, 0, 0, 0))
                        }
                    }
                    canvas.drawText(block.text.ifBlank { "WordArt" }, r.centerX(), r.centerY() + 7f, wp)
                    y += wh + 8f
                }

                is DocBlock.FormField -> {
                    val fh = 32f
                    val r = RectF(currentPageLeft, y, currentPageLeft + currentFullContentW, y + fh)
                    canvas.drawRoundRect(r, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(14, 43, 87, 154) })
                    canvas.drawRoundRect(r, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); style = Paint.Style.STROKE; strokeWidth = 0.8f })
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = defaultInk; textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 10f }
                    val labelStr = "${block.label}: "
                    canvas.drawText(labelStr, r.left + 10f, r.centerY() + 3.5f, lp)
                    val valStr = block.value.ifBlank { "________________________" }
                    canvas.drawText(valStr, r.left + 10f + lp.measureText(labelStr), r.centerY() + 3.5f, vp)
                    y += fh + 8f
                }

                is DocBlock.McqGroup -> {
                    val qp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = defaultInk; textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    canvas.drawText(block.question, currentPageLeft, y + 12f, qp)
                    y += 20f
                    val op = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = defaultInk; textSize = 10f }
                    val labels = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ", "ঙ") else listOf("A", "B", "C", "D", "E")
                    block.options.forEachIndexed { i, opt ->
                        val lbl = labels.getOrElse(i) { "${i + 1}" }
                        val text = "($lbl) $opt"
                        if (block.twoColumns) {
                            val col = i % 2
                            val ox = currentPageLeft + col * (currentFullContentW / 2f) + 8f
                            canvas.drawText(text, ox, y + 10f, op)
                            if (col == 1 || i == block.options.lastIndex) y += 16f
                        } else {
                            canvas.drawText(text, currentPageLeft + 10f, y + 10f, op)
                            y += 16f
                        }
                    }
                    y += 8f
                }

                is DocBlock.IndexBlock -> {
                    val entries = com.example.ui.editor.buildAzIndexEntries(doc.blocks)
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    canvas.drawText(block.title, currentPageLeft, y + 12f, tp); y += 20f
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); textSize = 10.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    val ep = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = defaultInk; textSize = 9.5f }
                    entries.take(12).forEach { (letter, terms) ->
                        if (y + 15f > bottomLimit) startPdfPage()
                        canvas.drawText("$letter — ", currentPageLeft, y + 10f, lp)
                        canvas.drawText(terms.joinToString(", ").take(72), currentPageLeft + 24f, y + 10f, ep)
                        y += 15f
                    }
                    y += 8f
                }

                is DocBlock.CrossRef -> {
                    val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); textSize = 10f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC) }
                    canvas.drawText("${block.prefix} ${block.label}".trim(), currentPageLeft, y + 12f, rp)
                    y += 20f
                }
            }
        }

        // Render every PageSlice identically 1:1 with Editor Canvas
        for (slice in pageSlices) {
            startPdfPage()
            for (frag in slice.fragments) {
                when (frag) {
                    is PageFragment.ParagraphSlice -> {
                        val block = doc.blocks.getOrNull(frag.blockIndex) as? DocBlock.Paragraph ?: continue
                        drawParagraphFragment(
                            blockIdx = frag.blockIndex,
                            block = block,
                            startChar = frag.startChar,
                            endChar = frag.endChar,
                            isFirstSlice = frag.isFirstSlice,
                            isLastSlice = frag.isLastSlice,
                        )
                    }
                    is PageFragment.WholeBlock -> {
                        val block = doc.blocks.getOrNull(frag.blockIndex) ?: continue
                        drawWholeBlock(frag.blockIndex, block)
                    }
                }
            }
        }

        if (currentPageObj == null) {
            startPdfPage()
        }

        // Render footnotes / endnotes on the final page
        if (doc.footnotes.isNotEmpty()) {
            val pSetup = setup.effectiveForPage(pageNumber - 1)
            val pBg = pSetup.pageColorArgb ?: Color.WHITE
            val pMuted = if (isDark(pBg)) Color.parseColor("#9AA4B4") else Color.parseColor("#5A6472")
            if (y + 30f > bottomLimit && y > topLimit + 4f) startPdfPage()
            canvas.drawLine(currentPageLeft, y + 6f, currentPageLeft + 110f, y + 6f, Paint().apply { color = pMuted; strokeWidth = 0.7f })
            y += 14f
            val fnp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pMuted; textSize = 9.5f }
            doc.footnotes.forEach { fn ->
                if (y + 13f > bottomLimit && y > topLimit + 4f) startPdfPage()
                val label = if (fn.isEndnote) "[e${fn.index}]" else "[${fn.index}]"
                canvas.drawText("$label ${fn.text}", currentPageLeft, y + 8f, fnp)
                y += 13f
            }
        }

        finishCurrentPage()
        return pdf
    }

    private fun drawStationery(c: Canvas, w: Float, h: Float, mL: Float, mR: Float, mT: Float, mB: Float, style: StationeryStyle, dark: Boolean) {
        if (style == StationeryStyle.BLANK) return
        val lc = if (dark) Color.argb(40, 180, 195, 220) else Color.argb(60, 100, 130, 170)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lc; strokeWidth = 0.6f }
        when (style) {
            StationeryStyle.RULED -> { var yy = mT; while (yy < h - mB) { c.drawLine(mL, yy, w - mR, yy, p); yy += 24f } }
            StationeryStyle.COLLEGE_RULED -> { var yy = mT; while (yy < h - mB) { c.drawLine(mL, yy, w - mR, yy, p); yy += 18f }; c.drawLine(mL + 36f, mT, mL + 36f, h - mB, Paint().apply { color = Color.argb(70, 190, 90, 90); strokeWidth = 0.9f }) }
            StationeryStyle.GRID -> { var yy = mT; while (yy < h - mB) { c.drawLine(mL, yy, w - mR, yy, p); yy += 20f }; var xx = mL; while (xx < w - mR) { c.drawLine(xx, mT, xx, h - mB, p); xx += 20f } }
            StationeryStyle.DOT_GRID -> { var yy = mT; while (yy < h - mB) { var xx = mL; while (xx < w - mR) { c.drawCircle(xx, yy, 1.1f, p); xx += 20f }; yy += 20f } }
            StationeryStyle.CORNELL -> {
                c.drawLine(mL + (w - mL - mR) * 0.28f, mT, mL + (w - mL - mR) * 0.28f, h - mB - 70f, p)
                c.drawLine(mL, h - mB - 70f, w - mR, h - mB - 70f, p)
                var yy = mT; while (yy < h - mB - 70f) { c.drawLine(mL, yy, w - mR, yy, Paint(p).apply { alpha = 35 }); yy += 22f }
            }
            StationeryStyle.MUSIC_STAFF -> {
                var yy = mT + 20f
                while (yy < h - mB - 40f) {
                    repeat(5) { k -> c.drawLine(mL, yy + k * 6f, w - mR, yy + k * 6f, p) }
                    yy += 62f
                }
            }
            StationeryStyle.BLANK -> Unit
        }
    }

    private fun drawPageBorder(c: Canvas, w: Float, h: Float, style: PageBorderStyle, color: Int, widthPt: Float) {
        if (style == PageBorderStyle.NONE) return
        val inset = 22f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.style = Paint.Style.STROKE
            strokeWidth = if (style == PageBorderStyle.THICK) widthPt * 2.2f else widthPt
            if (style == PageBorderStyle.DASHED) pathEffect = DashPathEffect(floatArrayOf(10f, 6f), 0f)
        }
        c.drawRect(inset, inset, w - inset, h - inset, p)
        if (style == PageBorderStyle.DOUBLE) {
            c.drawRect(inset + 5f, inset + 5f, w - inset - 5f, h - inset - 5f, Paint(p).apply { strokeWidth = widthPt * 0.7f })
        } else if (style == PageBorderStyle.ACCENT) {
            c.drawRect(inset - 3f, inset - 3f, w - inset + 3f, h - inset + 3f, Paint(p).apply { strokeWidth = 0.6f; alpha = 120 })
        }
    }

    private fun drawCoverPage(c: Canvas, w: Float, h: Float, cover: DocBlock.CoverPage, pageBg: Int) {
        val accent = cover.accentArgb
        when (cover.style) {
            CoverStyle.MODERN_SLATE, CoverStyle.CORPORATE -> {
                c.drawRect(0f, 0f, w * 0.22f, h, Paint().apply { color = accent })
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark(pageBg)) Color.WHITE else Color.parseColor("#1F242D"); textSize = 30f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                c.drawText(cover.title, w * 0.28f, h * 0.36f, tp)
                tp.textSize = 15f; tp.color = Color.parseColor("#5A6472"); tp.typeface = Typeface.DEFAULT
                c.drawText(cover.subtitle, w * 0.28f, h * 0.42f, tp)
                c.drawText(cover.author, w * 0.28f, h * 0.78f, tp)
            }
            CoverStyle.ACADEMIC, CoverStyle.MINIMAL_EDITORIAL, CoverStyle.CREATIVE, CoverStyle.RESUME -> {
                c.drawRect(0f, 0f, w, 12f, Paint().apply { color = accent })
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark(pageBg)) Color.WHITE else Color.parseColor("#1F242D"); textSize = 30f; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
                c.drawText(cover.title, w / 2f, h * 0.38f, tp)
                tp.textSize = 15f; tp.color = accent; tp.typeface = Typeface.SERIF
                c.drawText(cover.subtitle, w / 2f, h * 0.44f, tp)
                tp.color = Color.parseColor("#5A6472"); tp.textSize = 13f
                c.drawText(cover.author, w / 2f, h * 0.72f, tp)
            }
        }
    }

    private fun drawChartOnPdf(c: Canvas, rect: RectF, chart: DocBlock.Chart, ink: Int, muted: Int) {
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 12f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER }
        c.drawText(chart.title, rect.centerX(), rect.top + 14f, tp)
        val plot = RectF(rect.left + 24f, rect.top + 26f, rect.right - 16f, rect.bottom - 24f)
        val firstVals = chart.series.firstOrNull()?.values ?: return
        val maxVal = firstVals.maxOrNull()?.coerceAtLeast(1f) ?: 1f

        when (chart.chartType) {
            ChartType.PIE, ChartType.DONUT -> {
                val sum = firstVals.sum().coerceAtLeast(1f)
                val size = minOf(plot.width(), plot.height())
                val pieRect = RectF(plot.centerX() - size / 2f, plot.centerY() - size / 2f, plot.centerX() + size / 2f, plot.centerY() + size / 2f)
                val palette = intArrayOf(0xFF2B579A.toInt(), 0xFF3D687D.toInt(), 0xFF2E6B47.toInt(), 0xFFB36B2A.toInt(), 0xFF8C3B4E.toInt(), 0xFF5E4E8C.toInt())
                var start = -90f
                firstVals.forEachIndexed { idx, v ->
                    val sweep = (v / sum) * 360f
                    c.drawArc(pieRect, start, sweep, true, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette[idx % palette.size] })
                    start += sweep
                }
                if (chart.chartType == ChartType.DONUT) c.drawCircle(pieRect.centerX(), pieRect.centerY(), size * 0.25f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            }
            ChartType.LINE, ChartType.AREA -> {
                val path = Path()
                val step = if (firstVals.size > 1) plot.width() / (firstVals.size - 1) else 0f
                firstVals.forEachIndexed { idx, v ->
                    val x = plot.left + idx * step
                    val yy = plot.bottom - (v / maxVal) * plot.height()
                    if (idx == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
                    c.drawCircle(x, yy, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chart.series.first().colorArgb })
                }
                c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chart.series.first().colorArgb; style = Paint.Style.STROKE; strokeWidth = 2f })
            }
            else -> {
                val barSlot = plot.width() / firstVals.size.coerceAtLeast(1)
                val barW = barSlot * 0.58f
                val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 9f; textAlign = Paint.Align.CENTER }
                firstVals.forEachIndexed { idx, v ->
                    val bx = plot.left + idx * barSlot + (barSlot - barW) / 2f
                    val bh = (v / maxVal) * plot.height()
                    c.drawRoundRect(RectF(bx, plot.bottom - bh, bx + barW, plot.bottom), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = chart.series.first().colorArgb })
                    c.drawText(chart.labels.getOrNull(idx).orEmpty(), bx + barW / 2f, rect.bottom - 6f, lp)
                }
            }
        }
    }

    private fun drawDiagramOnPdf(c: Canvas, rect: RectF, diag: DocBlock.Diagram, ink: Int) {
        val nodes = diag.nodes.ifEmpty { listOf("Step") }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = 11f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER }
        c.drawText(diag.title, rect.centerX(), rect.top + 14f, tp)
        val n = nodes.size
        val boxW = ((rect.width() - (n - 1) * 14f) / n).coerceAtLeast(48f)
        val cy = rect.centerY() + 8f
        val bh = 38f
        val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 9.5f; textAlign = Paint.Align.CENTER }
        nodes.forEachIndexed { idx, label ->
            val lx = rect.left + idx * (boxW + 14f)
            val r = RectF(lx, cy - bh / 2f, lx + boxW, cy + bh / 2f)
            c.drawRoundRect(r, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = diag.accentArgb })
            c.drawText(label.take(12), r.centerX(), r.centerY() + 3f, fp)
            if (idx < n - 1) {
                c.drawLine(r.right + 2f, cy, r.right + 12f, cy, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = diag.accentArgb; strokeWidth = 1.6f })
            }
        }
    }

    private fun toRoman(num: Int): String {
        val vals = intArrayOf(100, 90, 50, 40, 10, 9, 5, 4, 1)
        val syms = arrayOf("C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        var n = num.coerceIn(1, 399)
        return buildString {
            for (i in vals.indices) while (n >= vals[i]) { append(syms[i]); n -= vals[i] }
        }
    }

    private fun isDark(argb: Int): Boolean {
        return (0.299 * Color.red(argb) + 0.587 * Color.green(argb) + 0.114 * Color.blue(argb)) < 120.0
    }
}
