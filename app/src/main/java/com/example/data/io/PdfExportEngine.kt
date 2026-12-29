package com.example.data.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.UnderlineSpan
import com.example.data.model.ChartType
import com.example.data.model.CoverStyle
import com.example.data.model.DiagramType
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.ListType
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageNumberFormat
import com.example.data.model.ParagraphKind
import com.example.data.model.StationeryStyle
import com.example.data.model.TableStylePreset
import com.example.data.model.WordDocument
import com.example.data.util.BarcodeQrEngine
import com.example.data.util.ImageHelper
import com.example.data.util.ScanFilterHelper
import com.example.data.util.TableFormulaEngine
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

        val topLimit = mTop + if (setup.headerText.isNotBlank()) 18f else 0f
        val bottomLimit = pageH - mBottom - if (setup.footerText.isNotBlank() || setup.showPageNumbers) 22f else 0f

        val pdf = PdfDocument()
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
        var canvas = page.canvas
        var y = topLimit
        var curCol = 0
        var lineNumberCounter = 1

        val pageBg = setup.pageColorArgb ?: Color.WHITE
        val defaultInk = if (isDark(pageBg)) Color.parseColor("#E3E7EE") else Color.parseColor("#1F242D")
        val mutedInk = if (isDark(pageBg)) Color.parseColor("#9AA4B4") else Color.parseColor("#5A6472")

        fun decoratePage(c: Canvas, pNum: Int) {
            val pSetup = setup.effectiveForPage(pNum - 1)
            val pBg = pSetup.pageColorArgb ?: Color.WHITE
            val pDark = isDark(pBg)
            val pMuted = if (pDark) Color.parseColor("#9AA4B4") else Color.parseColor("#5A6472")

            c.drawColor(pBg)
            drawStationery(c, pageW.toFloat(), pageH.toFloat(), mLeft, mRight, mTop, mBottom, pSetup.stationery, pDark)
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

            if (pSetup.watermarkText.isNotBlank()) {
                val alpha = (pSetup.watermarkOpacity.coerceIn(0.03f, 0.45f) * 255).toInt()
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (pDark) Color.argb(alpha, 255, 255, 255) else Color.argb(alpha, 43, 87, 154)
                    textSize = (pageW * 0.1f).coerceIn(32f, 68f)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.save()
                c.rotate(pSetup.watermarkAngleDeg, pageW / 2f, pageH / 2f)
                c.drawText(pSetup.watermarkText.uppercase(), pageW / 2f, pageH / 2f, wmPaint)
                c.restore()
            }

            val hideHf = pSetup.differentFirstPage && pNum == 1
            if (!hideHf && pSetup.headerText.isNotBlank()) {
                val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pMuted; textSize = 9.5f }
                c.drawText(pSetup.headerText, mLeft, mTop - 6f, hp)
            }
            if (!hideHf && (pSetup.footerText.isNotBlank() || pSetup.showPageNumbers)) {
                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pMuted; textSize = 9.5f }
                val fy = pageH - mBottom + 14f
                if (pSetup.footerText.isNotBlank()) c.drawText(pSetup.footerText, mLeft, fy, fp)
                if (pSetup.showPageNumbers) {
                    val label = when (pSetup.pageNumberFormat) {
                        PageNumberFormat.SIMPLE -> "$pNum"
                        PageNumberFormat.PAGE_OF_N -> "Page $pNum"
                        PageNumberFormat.ROMAN -> toRoman(pNum).lowercase()
                    }
                    c.drawText(label, pageW - mRight - fp.measureText(label), fy, fp)
                }
            }
        }

        fun finishCurrentPageOverlays() {
            PdfStudioEngine.drawInkAndOverlaysOnCanvas(
                context = context,
                canvas = canvas,
                pageW = pageW.toFloat(),
                pageH = pageH.toFloat(),
                ink = doc.inkStrokes.filter { it.pageIndex == pageNumber - 1 },
                overlays = doc.overlays.filter { it.pageIndex == pageNumber - 1 }.sortedBy { it.zIndex },
            )
        }

        fun newPage() {
            finishCurrentPageOverlays()
            pdf.finishPage(page)
            pageNumber++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create())
            canvas = page.canvas
            decoratePage(canvas, pageNumber)
            y = topLimit
            curCol = 0
        }

        fun advanceColumnOrPage() {
            if (curCol + 1 < colCount) {
                curCol++
                y = topLimit
            } else newPage()
        }

        decoratePage(canvas, pageNumber)
        var numberedCounter = 0

        for (block in doc.blocks) {
            if (block is DocBlock.Paragraph && block.listType == ListType.NUMBERED) numberedCounter++ else numberedCounter = 0
            val colX = mLeft + curCol * (colW + colGap)

            when (block) {
                is DocBlock.PageBreak -> newPage()

                is DocBlock.CoverPage -> {
                    if (y > topLimit + 4f) newPage()
                    drawCoverPage(canvas, pageW.toFloat(), pageH.toFloat(), block, pageBg)
                    y = bottomLimit
                }

                is DocBlock.Divider -> {
                    if (y + 18f > bottomLimit) advanceColumnOrPage()
                    val x0 = mLeft + curCol * (colW + colGap)
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = mutedInk
                        strokeWidth = if (block.style == DividerStyle.THICK) 2.5f else 0.9f
                        if (block.style == DividerStyle.DASHED) pathEffect = DashPathEffect(floatArrayOf(8f, 5f), 0f)
                    }
                    canvas.drawLine(x0, y + 8f, x0 + colW, y + 8f, p)
                    y += 18f
                }

                is DocBlock.Paragraph -> {
                    val indentPx = block.indentLevel * 16f + if (block.listType != ListType.NONE) 14f else 0f
                    val drawW = (colW - indentPx).toInt().coerceAtLeast(48)
                    val baseSize = block.defaultFontSizeSp.coerceIn(8f, 42f)
                    val isBoldDef = block.kind.isBoldDefault
                    val isItalicDef = block.kind == ParagraphKind.QUOTE
                    val baseTf = com.example.ui.theme.resolveAndroidTypeface(
                        context = context,
                        key = if (block.kind == ParagraphKind.CODE) "JetBrains Mono" else block.defaultFontFamily,
                        bold = isBoldDef,
                        italic = isItalicDef,
                    )
                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (block.kind == ParagraphKind.SUBTITLE) mutedInk else defaultInk
                        textSize = baseSize
                        typeface = baseTf
                    }

                    val txt = block.text.ifEmpty { " " }
                    val sp = SpannableString(txt)
                    // Inject bundled Bengali TypefaceSpan for crisp Bengali conjunct rendering in PDF
                    val spec = com.example.ui.theme.resolveFontSpec(block.defaultFontFamily)
                    if (!spec.supportsBengali) {
                        var bi = 0
                        val bnTf = com.example.ui.theme.resolveBengaliTypeface(context, block.defaultFontFamily, isBoldDef, isItalicDef)
                        while (bi < txt.length) {
                            if (com.example.ui.theme.isBengaliChar(txt[bi])) {
                                val bs = bi
                                while (bi < txt.length && (com.example.ui.theme.isBengaliChar(txt[bi]) || txt[bi] == '\u200C' || txt[bi] == '\u200D')) bi++
                                sp.setSpan(CustomTypefaceSpan(bnTf), bs, bi, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            } else bi++
                        }
                    }
                    block.spans.forEach { span ->
                        val s = span.start.coerceIn(0, txt.length)
                        val e = span.end.coerceIn(s, txt.length)
                        if (e > s) {
                            val st = span.style
                            if (st.fontFamily != null) {
                                val runText = txt.substring(s, e)
                                val tf = if (!com.example.ui.theme.resolveFontSpec(st.fontFamily).supportsBengali && runText.any { ch -> com.example.ui.theme.isBengaliChar(ch) }) {
                                    com.example.ui.theme.resolveBengaliTypeface(context, st.fontFamily, st.bold, st.italic)
                                } else {
                                    com.example.ui.theme.resolveAndroidTypeface(context, st.fontFamily, st.bold, st.italic)
                                }
                                sp.setSpan(CustomTypefaceSpan(tf), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            } else if (st.bold && st.italic) sp.setSpan(StyleSpan(Typeface.BOLD_ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            else if (st.bold) sp.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            else if (st.italic) sp.setSpan(StyleSpan(Typeface.ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (st.underline) sp.setSpan(UnderlineSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (st.strikethrough) sp.setSpan(StrikethroughSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (st.superscript) sp.setSpan(SuperscriptSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (st.subscript) sp.setSpan(SubscriptSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (st.colorArgb != null) sp.setSpan(ForegroundColorSpan(st.colorArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (st.highlightArgb != null && (st.highlightArgb ushr 24) > 0) sp.setSpan(BackgroundColorSpan(st.highlightArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            if (st.fontSizeSp != null) sp.setSpan(android.text.style.AbsoluteSizeSpan(st.fontSizeSp.toInt(), false), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }
                    val layout = StaticLayout.Builder.obtain(sp, 0, sp.length, tp, drawW)
                        .setAlignment(when (block.align) {
                            DocAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                            DocAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                            else -> Layout.Alignment.ALIGN_NORMAL
                        })
                        .setLineSpacing(0f, block.lineSpacingMultiplier)
                        .setIncludePad(false)
                        .build()
                    val bh = layout.height.toFloat()
                    if (y + bh > bottomLimit && y > topLimit + 4f) advanceColumnOrPage()
                    val drawX = mLeft + curCol * (colW + colGap)

                    if (setup.showLineNumbers && block.text.isNotBlank()) {
                        val lnp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk.let { Color.argb(140, Color.red(it), Color.green(it), Color.blue(it)) }; textSize = 8f }
                        canvas.drawText("$lineNumberCounter", (drawX - 18f).coerceAtLeast(6f), y + baseSize, lnp)
                        lineNumberCounter++
                    }

                    if (block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT) {
                        if (block.kind == ParagraphKind.CALLOUT) canvas.drawRoundRect(RectF(drawX, y - 3f, drawX + colW, y + bh + 4f), 6f, 6f, Paint().apply { color = Color.argb(24, 43, 87, 154) })
                        canvas.drawRect(drawX, y, drawX + 3f, y + bh, Paint().apply { color = Color.parseColor("#2B579A") })
                    } else if (block.shadingColorArgb != null && (block.shadingColorArgb ushr 24) > 0) {
                        canvas.drawRect(drawX, y - 2f, drawX + colW, y + bh + 2f, Paint().apply { color = block.shadingColorArgb })
                    }

                    val prefix = when (block.listType) {
                        ListType.BULLET -> block.bulletGlyph.glyph
                        ListType.NUMBERED -> "$numberedCounter."
                        ListType.CHECKLIST -> if (block.isChecked) "☑" else "☐"
                        ListType.NONE -> null
                    }
                    if (prefix != null) canvas.drawText(prefix, drawX + block.indentLevel * 16f, y + baseSize, tp)

                    canvas.save()
                    canvas.translate(drawX + indentPx + if (block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT) 10f else 0f, y)
                    layout.draw(canvas)
                    canvas.restore()
                    y += bh + block.spaceAfterDp.coerceAtLeast(3f)
                }

                is DocBlock.Table -> {
                    val cols = block.rows.maxOfOrNull { it.size } ?: 1
                    val cw = colW / cols
                    val pad = 5f
                    val border = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#B0B9C6"); style = Paint.Style.STROKE; strokeWidth = 0.7f }
                    block.rows.forEachIndexed { rIdx, row ->
                        val isHdr = block.hasHeaderRow && rIdx == 0
                        val layouts = row.mapIndexed { cIdx, cell ->
                            val disp = TableFormulaEngine.evaluateCell(block, rIdx, cIdx)
                            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                textSize = 10f
                                color = if (isHdr && (block.stylePreset == TableStylePreset.BLUE_HEADER || block.stylePreset == TableStylePreset.DARK_SLATE)) Color.WHITE else defaultInk
                                typeface = if (cell.bold || isHdr) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
                            }
                            StaticLayout.Builder.obtain(disp, 0, disp.length, tp, (cw - pad * 2f).toInt().coerceAtLeast(18)).build()
                        }
                        val rh = (layouts.maxOfOrNull { it.height } ?: 14) + pad * 2f
                        if (y + rh > bottomLimit && y > topLimit + 4f) newPage()
                        layouts.forEachIndexed { cIdx, sl ->
                            val left = mLeft + cIdx * cw
                            val rect = RectF(left, y, left + cw, y + rh)
                            val bg = when {
                                isHdr && block.stylePreset == TableStylePreset.BLUE_HEADER -> Color.parseColor("#2B579A")
                                isHdr && block.stylePreset == TableStylePreset.DARK_SLATE -> Color.parseColor("#253042")
                                block.stylePreset == TableStylePreset.STRIPED && rIdx % 2 == 1 -> Color.parseColor("#EEF2F7")
                                else -> null
                            }
                            if (bg != null) canvas.drawRect(rect, Paint().apply { color = bg })
                            canvas.drawRect(rect, border)
                            canvas.save(); canvas.translate(left + pad, y + pad); sl.draw(canvas); canvas.restore()
                        }
                        y += rh
                    }
                    y += 10f
                }

                is DocBlock.Image -> {
                    val raw = ImageHelper.loadBitmapSyncForPdf(context, block.fileName, 1100)
                    if (raw != null) {
                        val bmp = ScanFilterHelper.applyFilterAndRotation(raw, block.filterMode, block.rotationDeg)
                        val dw = fullContentW * block.widthFraction.coerceIn(0.25f, 1.0f)
                        val dh = (dw * (bmp.height.toFloat() / bmp.width.coerceAtLeast(1))).coerceAtMost(pageH * 0.52f)
                        if (y + dh > bottomLimit && y > topLimit + 4f) newPage()
                        val lx = when (block.align) {
                            DocAlign.LEFT -> mLeft
                            DocAlign.RIGHT -> pageW - mRight - dw
                            else -> mLeft + (fullContentW - dw) / 2f
                        }
                        canvas.drawBitmap(bmp, null, RectF(lx, y, lx + dw, y + dh), Paint(Paint.FILTER_BITMAP_FLAG))
                        if (block.hasBorder) canvas.drawRect(RectF(lx, y, lx + dw, y + dh), Paint().apply { color = mutedInk; style = Paint.Style.STROKE; strokeWidth = 1f })
                        y += dh + 6f
                        if (block.caption.isNotBlank()) {
                            val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 9.5f; textAlign = Paint.Align.CENTER; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC) }
                            canvas.drawText(block.caption, pageW / 2f, y + 8f, cp)
                            y += 16f
                        }
                    }
                }

                is DocBlock.Chart -> {
                    val ch = 175f
                    if (y + ch > bottomLimit) newPage()
                    drawChartOnPdf(canvas, RectF(mLeft, y, mLeft + fullContentW, y + ch), block, defaultInk, mutedInk)
                    y += ch + 12f
                }

                is DocBlock.Diagram -> {
                    val dh = 120f
                    if (y + dh > bottomLimit) newPage()
                    drawDiagramOnPdf(canvas, RectF(mLeft, y, mLeft + fullContentW, y + dh), block, defaultInk)
                    y += dh + 12f
                }

                is DocBlock.Equation -> {
                    val labelReserve = if (block.label.isNotBlank()) 42f else 16f
                    val innerMaxW = (fullContentW - 24f - labelReserve).coerceAtLeast(80f)
                    val eqContentH = com.example.ui.editor.measureMathEquationHeightPx(context, block.formula, innerMaxW, 13.5f, defaultInk)
                    val eh = (eqContentH + 22f).coerceAtLeast(46f)
                    if (y + eh > bottomLimit) newPage()
                    val r = RectF(mLeft, y, mLeft + fullContentW, y + eh)
                    canvas.drawRoundRect(r, 8f, 8f, Paint().apply { color = Color.argb(18, 43, 87, 154) })
                    com.example.ui.editor.drawMathEquationOnCanvas(
                        context = context,
                        canvas = canvas,
                        formula = block.formula,
                        leftX = r.left + 12f,
                        topY = r.top + (eh - eqContentH) / 2f,
                        maxWidthPx = innerMaxW,
                        inkColor = defaultInk,
                        baseFontPx = 13.5f,
                        centerHorizontally = !block.formula.contains('\n'),
                    )
                    if (block.label.isNotBlank()) {
                        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 10f; textAlign = Paint.Align.RIGHT }
                        canvas.drawText(block.label, r.right - 10f, r.centerY() + 4f, lp)
                    }
                    y += eh + 10f
                }

                is DocBlock.CodeBlockQr -> {
                    val bmp = if (block.isQr) BarcodeQrEngine.generateQrBitmap(block.payload, 7) else BarcodeQrEngine.generateCode128Bitmap(block.payload, 110, 2)
                    val dw = if (block.isQr) 96f else 190f
                    val dh = if (block.isQr) 96f else 62f
                    if (y + dh + 16f > bottomLimit) newPage()
                    val lx = mLeft + (fullContentW - dw) / 2f
                    canvas.drawBitmap(bmp, null, RectF(lx, y, lx + dw, y + dh), Paint(Paint.FILTER_BITMAP_FLAG))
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
                        if (y + 16f > bottomLimit) newPage()
                        val ind = if (h.kind == ParagraphKind.HEADING_2) 12f else if (h.kind == ParagraphKind.HEADING_3) 24f else 0f
                        canvas.drawText(h.text, mLeft + ind, y + 10f, rp); y += 16f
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
                    canvas.drawText(block.title, mLeft, y + 12f, tp); y += 22f
                    val rp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = defaultInk; textSize = 10.5f }
                    figs.forEach { f ->
                        if (y + 16f > bottomLimit) newPage()
                        canvas.drawText("• $f", mLeft, y + 10f, rp); y += 15f
                    }
                    y += 8f
                }

                is DocBlock.Bibliography -> {
                    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A"); textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
                    canvas.drawText(block.title, mLeft, y + 12f, tp); y += 22f
                }
            }
        }

        // Render footnotes / endnotes
        if (doc.footnotes.isNotEmpty()) {
            if (y + 30f > bottomLimit) newPage()
            canvas.drawLine(mLeft, y + 6f, mLeft + 110f, y + 6f, Paint().apply { color = mutedInk; strokeWidth = 0.7f })
            y += 14f
            val fnp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mutedInk; textSize = 9f }
            doc.footnotes.forEach { fn ->
                if (y + 13f > bottomLimit) newPage()
                canvas.drawText("[${fn.index}] ${fn.text}", mLeft, y + 8f, fnp)
                y += 13f
            }
        }

        finishCurrentPageOverlays()
        pdf.finishPage(page)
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

private class CustomTypefaceSpan(private val newType: Typeface) : android.text.style.MetricAffectingSpan() {
    override fun updateDrawState(tp: TextPaint) { apply(tp, newType) }
    override fun updateMeasureState(tp: TextPaint) { apply(tp, newType) }
    private fun apply(paint: Paint, tf: Typeface) {
        val old = paint.typeface
        val oldStyle = old?.style ?: 0
        val fake = oldStyle and tf.style.inv()
        if ((fake and Typeface.BOLD) != 0) paint.isFakeBoldText = true
        if ((fake and Typeface.ITALIC) != 0) paint.textSkewX = -0.25f
        paint.typeface = tf
    }
}
