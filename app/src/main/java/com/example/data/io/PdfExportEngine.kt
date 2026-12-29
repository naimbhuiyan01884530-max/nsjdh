package com.example.data.io

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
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
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.ListType
import com.example.data.model.PageOrientation
import com.example.data.model.ParagraphKind
import com.example.data.model.TableStylePreset
import com.example.data.model.WordDocument
import com.example.data.util.ImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.OutputStream

object PdfExportEngine {

    suspend fun exportPdf(context: Context, doc: WordDocument, out: OutputStream) =
        withContext(Dispatchers.IO) {
            val pdf = renderPdfDocument(context, doc)
            try {
                pdf.writeTo(out)
            } finally {
                pdf.close()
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
                if (destination == null) {
                    callback?.onWriteFailed("No destination")
                    return
                }
                val pdf = renderPdfDocument(context, doc)
                try {
                    FileOutputStream(destination.fileDescriptor).use { fos ->
                        pdf.writeTo(fos)
                    }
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
        val pageW = if (setup.orientation == PageOrientation.LANDSCAPE) setup.pageSize.heightPt else setup.pageSize.widthPt
        val pageH = if (setup.orientation == PageOrientation.LANDSCAPE) setup.pageSize.widthPt else setup.pageSize.heightPt
        val margin = setup.margins.pt.coerceAtLeast(28f)
        val contentW = (pageW - margin * 2f).toInt().coerceAtLeast(100)
        val topLimit = margin + if (setup.headerText.isNotBlank()) 18f else 0f
        val bottomLimit = pageH - margin - if (setup.footerText.isNotBlank() || setup.showPageNumbers) 20f else 0f

        val pdf = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = topLimit

        val pageBg = setup.pageColorArgb ?: Color.WHITE
        val defaultInk = if (isDarkColor(pageBg)) Color.parseColor("#E3E7EE") else Color.parseColor("#1F242D")
        val mutedInk = if (isDarkColor(pageBg)) Color.parseColor("#9AA4B4") else Color.parseColor("#5A6472")

        fun decoratePage(c: Canvas, pNum: Int) {
            c.drawColor(pageBg)
            if (setup.watermarkText.isNotBlank()) {
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isDarkColor(pageBg)) Color.argb(26, 255, 255, 255) else Color.argb(24, 43, 87, 154)
                    textSize = (pageW * 0.11f).coerceIn(36f, 72f)
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                c.save()
                c.rotate(-35f, pageW / 2f, pageH / 2f)
                c.drawText(setup.watermarkText.uppercase(), pageW / 2f, pageH / 2f, wmPaint)
                c.restore()
            }
            if (setup.headerText.isNotBlank()) {
                val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = mutedInk
                    textSize = 9.5f
                }
                c.drawText(setup.headerText, margin, margin - 6f, hp)
            }
            if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = mutedInk
                    textSize = 9.5f
                }
                val fY = pageH - margin + 14f
                if (setup.footerText.isNotBlank()) c.drawText(setup.footerText, margin, fY, fp)
                if (setup.showPageNumbers) {
                    val label = "$pNum"
                    val w = fp.measureText(label)
                    c.drawText(label, pageW - margin - w, fY, fp)
                }
            }
        }

        fun newPage() {
            pdf.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create()
            page = pdf.startPage(pageInfo)
            canvas = page.canvas
            decoratePage(canvas, pageNumber)
            y = topLimit
        }

        decoratePage(canvas, pageNumber)
        var numberedCounter = 0

        for (block in doc.blocks) {
            if (block is DocBlock.Paragraph && block.listType == ListType.NUMBERED) numberedCounter++
            else numberedCounter = 0

            when (block) {
                is DocBlock.PageBreak -> newPage()

                is DocBlock.Divider -> {
                    if (y + 18f > bottomLimit) newPage()
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = mutedInk
                        strokeWidth = if (block.style == DividerStyle.THICK) 2.5f else 0.9f
                        if (block.style == DividerStyle.DASHED) {
                            pathEffect = DashPathEffect(floatArrayOf(8f, 5f), 0f)
                        }
                    }
                    canvas.drawLine(margin, y + 8f, pageW - margin, y + 8f, paint)
                    y += 18f
                }

                is DocBlock.Paragraph -> {
                    val indentPx = block.indentLevel * 18f + if (block.listType != ListType.NONE) 16f else 0f
                    val drawW = (contentW - indentPx).toInt().coerceAtLeast(60)
                    val baseSize = block.defaultFontSizeSp.coerceIn(8f, 44f)
                    val baseTypeface = when {
                        block.kind == ParagraphKind.CODE || block.defaultFontFamily == "JetBrains Mono" -> Typeface.MONOSPACE
                        block.defaultFontFamily == "Lora" || block.defaultFontFamily == "Merriweather" -> Typeface.SERIF
                        else -> Typeface.SANS_SERIF
                    }

                    val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (block.kind == ParagraphKind.SUBTITLE) mutedInk else defaultInk
                        textSize = baseSize
                        typeface = if (block.kind.isBoldDefault) Typeface.create(baseTypeface, Typeface.BOLD)
                        else if (block.kind == ParagraphKind.QUOTE) Typeface.create(baseTypeface, Typeface.ITALIC)
                        else baseTypeface
                    }

                    val displayText = block.text.ifEmpty { " " }
                    val spannable = SpannableString(displayText)
                    for (span in block.spans) {
                        val s = span.start.coerceIn(0, displayText.length)
                        val e = span.end.coerceIn(s, displayText.length)
                        if (e <= s) continue
                        val st = span.style
                        if (st.bold && st.italic) spannable.setSpan(StyleSpan(Typeface.BOLD_ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        else if (st.bold) spannable.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        else if (st.italic) spannable.setSpan(StyleSpan(Typeface.ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        if (st.underline) spannable.setSpan(UnderlineSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        if (st.strikethrough) spannable.setSpan(StrikethroughSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        if (st.superscript) spannable.setSpan(SuperscriptSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        if (st.subscript) spannable.setSpan(SubscriptSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        if (st.colorArgb != null) spannable.setSpan(ForegroundColorSpan(st.colorArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        if (st.highlightArgb != null && (st.highlightArgb ushr 24) > 0) {
                            spannable.setSpan(BackgroundColorSpan(st.highlightArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                    }

                    val layoutAlign = when (block.align) {
                        DocAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                        DocAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                        else -> Layout.Alignment.ALIGN_NORMAL
                    }
                    val layout = StaticLayout.Builder.obtain(spannable, 0, spannable.length, tp, drawW)
                        .setAlignment(layoutAlign)
                        .setLineSpacing(0f, block.lineSpacingMultiplier)
                        .setIncludePad(false)
                        .build()

                    val blockH = layout.height.toFloat()
                    if (y + blockH > bottomLimit && y > topLimit + 4f) newPage()

                    if (block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT) {
                        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2B579A") }
                        if (block.kind == ParagraphKind.CALLOUT) {
                            val bgPaint = Paint().apply { color = Color.argb(24, 43, 87, 154) }
                            canvas.drawRoundRect(
                                RectF(margin, y - 3f, pageW - margin, y + blockH + 5f),
                                6f, 6f, bgPaint
                            )
                        }
                        canvas.drawRect(margin, y, margin + 3f, y + blockH, barPaint)
                    } else if (block.shadingColorArgb != null && (block.shadingColorArgb ushr 24) > 0) {
                        val bgPaint = Paint().apply { color = block.shadingColorArgb }
                        canvas.drawRect(margin, y - 2f, pageW - margin, y + blockH + 2f, bgPaint)
                    }

                    val prefix = when (block.listType) {
                        ListType.BULLET -> "•"
                        ListType.NUMBERED -> "$numberedCounter."
                        ListType.CHECKLIST -> if (block.isChecked) "☑" else "☐"
                        ListType.NONE -> null
                    }
                    if (prefix != null) {
                        canvas.drawText(prefix, margin + block.indentLevel * 18f, y + baseSize, tp)
                    }

                    canvas.save()
                    val extraOffset = if (block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT) 10f else 0f
                    canvas.translate(margin + indentPx + extraOffset, y)
                    layout.draw(canvas)
                    canvas.restore()

                    y += blockH + block.spaceAfterDp.coerceAtLeast(3f)
                }

                is DocBlock.Table -> {
                    val colCount = block.rows.maxOfOrNull { it.size } ?: 1
                    val colW = contentW.toFloat() / colCount
                    val cellPad = 5f
                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#B0B9C6")
                        style = Paint.Style.STROKE
                        strokeWidth = 0.7f
                    }
                    val hdrFill = Paint().apply { color = Color.parseColor("#2B579A") }
                    val stripeFill = Paint().apply { color = Color.parseColor("#EEF2F7") }

                    block.rows.forEachIndexed { rIdx, row ->
                        val isHdr = block.hasHeaderRow && rIdx == 0
                        val cellLayouts = row.map { cell ->
                            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                textSize = 10.5f
                                color = if (isHdr && block.stylePreset == TableStylePreset.BLUE_HEADER) Color.WHITE else defaultInk
                                typeface = if (cell.bold || isHdr) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.SANS_SERIF
                            }
                            StaticLayout.Builder.obtain(
                                cell.text,
                                0,
                                cell.text.length,
                                tp,
                                (colW - cellPad * 2f).toInt().coerceAtLeast(24),
                            ).build()
                        }
                        val rowH = (cellLayouts.maxOfOrNull { it.height } ?: 14) + cellPad * 2f
                        if (y + rowH > bottomLimit && y > topLimit + 4f) newPage()

                        cellLayouts.forEachIndexed { cIdx, cl ->
                            val left = margin + cIdx * colW
                            val rect = RectF(left, y, left + colW, y + rowH)
                            if (isHdr && block.stylePreset == TableStylePreset.BLUE_HEADER) {
                                canvas.drawRect(rect, hdrFill)
                            } else if (block.stylePreset == TableStylePreset.STRIPED && rIdx % 2 == 1) {
                                canvas.drawRect(rect, stripeFill)
                            }
                            canvas.drawRect(rect, borderPaint)
                            canvas.save()
                            canvas.translate(left + cellPad, y + cellPad)
                            cl.draw(canvas)
                            canvas.restore()
                        }
                        y += rowH
                    }
                    y += 10f
                }

                is DocBlock.Image -> {
                    val bmp = ImageHelper.loadBitmapSyncForPdf(context, block.fileName, 1100)
                    if (bmp != null) {
                        val drawW = contentW * block.widthFraction.coerceIn(0.25f, 1.0f)
                        val ratio = bmp.height.toFloat() / bmp.width.coerceAtLeast(1)
                        val drawH = (drawW * ratio).coerceAtMost(pageH * 0.55f)
                        if (y + drawH > bottomLimit && y > topLimit + 4f) newPage()
                        val left = when (block.align) {
                            DocAlign.LEFT -> margin
                            DocAlign.RIGHT -> pageW - margin - drawW
                            else -> margin + (contentW - drawW) / 2f
                        }
                        canvas.drawBitmap(bmp, null, RectF(left, y, left + drawW, y + drawH), Paint(Paint.FILTER_BITMAP_FLAG))
                        y += drawH + 6f
                        if (block.caption.isNotBlank()) {
                            val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = mutedInk
                                textSize = 9.5f
                                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
                                textAlign = Paint.Align.CENTER
                            }
                            canvas.drawText(block.caption, pageW / 2f, y + 8f, cp)
                            y += 16f
                        }
                    }
                }
            }
        }

        pdf.finishPage(page)
        return pdf
    }

    private fun isDarkColor(argb: Int): Boolean {
        val r = Color.red(argb)
        val g = Color.green(argb)
        val b = Color.blue(argb)
        return (0.299 * r + 0.587 * g + 0.114 * b) < 120.0
    }
}
