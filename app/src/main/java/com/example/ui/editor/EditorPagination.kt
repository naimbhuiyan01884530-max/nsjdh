package com.example.ui.editor

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.LineHeightSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.SubscriptSpan
import android.text.style.SuperscriptSpan
import android.text.style.UnderlineSpan
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.ImageFrameStyle
import com.example.data.model.ListType
import com.example.data.model.PageSetup
import com.example.data.model.ParagraphBorderStyle
import com.example.data.model.ParagraphKind
import com.example.data.util.ImageHelper
import com.example.ui.theme.isBengaliChar
import com.example.ui.theme.resolveAndroidTypeface
import com.example.ui.theme.resolveBengaliTypeface
import com.example.ui.theme.resolveFontSpec
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Single source of truth for page geometry, margins, headers/footers, indents,
 * and line metrics shared identically by:
 *  - EditorPagination.kt (page slicing)
 *  - EditorScreen.kt / EditorBlockViews.kt (Compose WYSIWYG canvas)
 *  - PdfExportEngine.kt (Preview & exported PDF)
 */
object PageLayoutSpec {
    const val HEADER_RESERVE_PT = 22f
    const val FOOTER_RESERVE_PT = 32f
    const val CONTENT_BOTTOM_GUARD_PT = 12f
    const val INDENT_STEP_PT = 16f
    const val LIST_MARKER_RESERVE_PT = 16f
    const val QUOTE_BAR_RESERVE_PT = 10f
    const val CONTINUATION_SLICE_TOP_PAD_PT = 0f

    fun headerReservePt(setup: PageSetup): Float =
        if (setup.headerText.isNotBlank() || (setup.showPageNumbers && setup.pageNumberInHeader)) HEADER_RESERVE_PT else 0f

    fun footerReservePt(setup: PageSetup): Float =
        if (setup.footerText.isNotBlank() || (setup.showPageNumbers && !setup.pageNumberInHeader)) FOOTER_RESERVE_PT else 0f

    fun contentTopLimitPt(setup: PageSetup): Float =
        setup.effTopPt() + headerReservePt(setup)

    fun contentBottomLimitPt(setup: PageSetup): Float =
        setup.effHeightPt().toFloat().coerceAtLeast(220f) - setup.effBottomPt() - footerReservePt(setup)

    fun pageCapPt(setup: PageSetup): Float =
        (contentBottomLimitPt(setup) - contentTopLimitPt(setup) - CONTENT_BOTTOM_GUARD_PT).coerceAtLeast(110f)

    fun paragraphLineHeightPt(block: DocBlock.Paragraph): Float {
        val baseSize = block.defaultFontSizeSp.coerceIn(8f, 44f)
        val mult = block.lineSpacingMultiplier.coerceIn(1.0f, 2.5f)
        val hasBengali = block.text.any(::isBengaliChar)
        val scriptFactor = if (hasBengali) 1.24f else 1.12f
        return baseSize * mult * scriptFactor
    }

    fun paragraphSpaceAfterPt(block: DocBlock.Paragraph): Float =
        block.spaceAfterDp.coerceAtLeast(3f)

    fun paragraphExtraTopPt(block: DocBlock.Paragraph): Float = when {
        block.kind == ParagraphKind.CODE -> 8f
        block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT -> 4f
        block.borderStyle == ParagraphBorderStyle.BOX -> 8f
        block.borderStyle == ParagraphBorderStyle.TOP_BOTTOM -> 6f
        else -> 0f
    }

    fun paragraphExtraBottomPt(block: DocBlock.Paragraph): Float = paragraphExtraTopPt(block)

    fun paragraphExtraHorizPt(block: DocBlock.Paragraph): Float = when {
        block.kind == ParagraphKind.CODE -> 20f
        block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT -> 8f
        block.borderStyle == ParagraphBorderStyle.BOX -> 16f
        block.borderStyle == ParagraphBorderStyle.TOP_BOTTOM -> 8f
        else -> 0f
    }

    fun paragraphIndentPt(block: DocBlock.Paragraph, includeFirstLine: Boolean = true): Float {
        val isQuoteOrCallout = block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT
        return block.indentLevel * INDENT_STEP_PT +
            (if (includeFirstLine) block.firstLineIndentDp else 0f) +
            (if (block.listType != ListType.NONE) LIST_MARKER_RESERVE_PT else 0f) +
            (if (isQuoteOrCallout || block.borderStyle == ParagraphBorderStyle.LEFT_ACCENT) QUOTE_BAR_RESERVE_PT else 0f)
    }

    fun paragraphDrawWidthPt(block: DocBlock.Paragraph, colW: Float, includeFirstLine: Boolean = true): Int {
        return (colW - paragraphIndentPt(block, includeFirstLine) - paragraphExtraHorizPt(block))
            .toInt()
            .coerceAtLeast(48)
    }

    fun equationBaseFontPt(block: DocBlock.Equation): Float =
        (if (block.isCompact) 14.5f else 17.5f) * block.scale.coerceIn(0.6f, 2.0f)
}

/**
 * Forces every line in Android StaticLayout to occupy the EXACT same height (in points)
 * as Compose TextStyle(lineHeight = ...) with LineHeightStyle.Alignment.Center and
 * includeFontPadding = false. Eliminates the huge premature page-break gap for Bengali fonts!
 */
private class ExactLineHeightSpan(private val targetHeightPx: Int) : LineHeightSpan {
    override fun chooseHeight(
        text: CharSequence,
        start: Int,
        end: Int,
        spanstartv: Int,
        lineHeight: Int,
        fm: Paint.FontMetricsInt,
    ) {
        val h = targetHeightPx.coerceAtLeast(8)
        val desc = (h * 0.26f).roundToInt()
        val asc = -(h - desc)
        fm.ascent = asc
        fm.descent = desc
        fm.top = asc
        fm.bottom = desc
        fm.leading = 0
    }
}

/**
 * Shared custom typeface span used by both the StaticLayout pagination engine
 * and PdfExportEngine so Bengali conjuncts and bundled fonts wrap identically.
 */
class PdfCustomTypefaceSpan(private val newType: Typeface) : MetricAffectingSpan() {
    override fun updateDrawState(tp: TextPaint) = apply(tp, newType)
    override fun updateMeasureState(tp: TextPaint) = apply(tp, newType)
    private fun apply(paint: Paint, tf: Typeface) {
        val old = paint.typeface
        val oldStyle = old?.style ?: 0
        val fake = oldStyle and tf.style.inv()
        if ((fake and Typeface.BOLD) != 0) paint.isFakeBoldText = true
        if ((fake and Typeface.ITALIC) != 0) paint.textSkewX = -0.25f
        paint.typeface = tf
    }
}

sealed class PageFragment {
    data class WholeBlock(val blockIndex: Int) : PageFragment()
    data class ParagraphSlice(
        val blockIndex: Int,
        val blockId: String,
        val startChar: Int,
        val endChar: Int,
        val isFirstSlice: Boolean,
        val isLastSlice: Boolean,
    ) : PageFragment()
}

data class PageSlice(
    val pageIndex: Int,
    val fragments: List<PageFragment>,
    val isCoverPage: Boolean = false,
) {
    val blockIndices: List<Int>
        get() = fragments.map {
            when (it) {
                is PageFragment.WholeBlock -> it.blockIndex
                is PageFragment.ParagraphSlice -> it.blockIndex
            }
        }.distinct()

    val isBlank: Boolean
        get() = fragments.isEmpty()
}

data class CachedParagraphMetrics(
    val lineStarts: IntArray,
    val lineEnds: IntArray,
    val lineHeights: FloatArray,
    val totalHeight: Float,
)

private data class LayoutCacheKey(
    val blockId: String,
    val textHash: Int,
    val textLen: Int,
    val spansHash: Int,
    val drawW: Int,
    val fontFamily: String,
    val fontSizeSp: Float,
    val lineSpacing: Float,
    val kind: ParagraphKind,
    val align: DocAlign,
    val letterSpacingSp: Float,
    val isRtl: Boolean,
)

/**
 * Shared StaticLayout builder + bounded LRU line-metrics cache.
 * Guarantees 1:1 line wrapping and exact line height between Editor Print canvas,
 * pagination slicer, and PDF Export with zero per-keystroke recomputation.
 */
object ParagraphLayoutHelper {
    private val cacheLock = Any()
    private val metricsCache = object : LinkedHashMap<LayoutCacheKey, CachedParagraphMetrics>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<LayoutCacheKey, CachedParagraphMetrics>?): Boolean {
            return size > 4000
        }
    }

    fun buildStaticLayout(
        context: Context,
        block: DocBlock.Paragraph,
        drawW: Int,
        defaultInk: Int = Color.parseColor("#1F242D"),
        mutedInk: Int = Color.parseColor("#5A6472"),
    ): StaticLayout {
        val safeW = drawW.coerceAtLeast(48)
        val baseSize = block.defaultFontSizeSp.coerceIn(8f, 44f)
        val isBoldDef = block.kind.isBoldDefault
        val isItalicDef = block.kind == ParagraphKind.QUOTE
        val fontKey = if (block.kind == ParagraphKind.CODE) "JetBrains Mono" else block.defaultFontFamily
        val baseTf = resolveAndroidTypeface(
            context = context,
            key = fontKey,
            bold = isBoldDef,
            italic = isItalicDef,
        )
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (block.kind == ParagraphKind.SUBTITLE) mutedInk else defaultInk
            textSize = baseSize
            typeface = baseTf
            if (block.letterSpacingSp != 0f) {
                letterSpacing = (block.letterSpacingSp / baseSize).coerceIn(-0.15f, 0.8f)
            }
        }

        val txt = block.text.ifEmpty { " " }
        val sp = SpannableString(txt)
        val targetLineH = PageLayoutSpec.paragraphLineHeightPt(block).roundToInt().coerceAtLeast(10)
        sp.setSpan(ExactLineHeightSpan(targetLineH), 0, sp.length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)

        val spec = resolveFontSpec(fontKey)
        if (!spec.supportsBengali && txt.any(::isBengaliChar)) {
            val bnTf = resolveBengaliTypeface(context, fontKey, isBoldDef, isItalicDef)
            var bi = 0
            while (bi < txt.length) {
                if (isBengaliChar(txt[bi])) {
                    val bs = bi
                    while (bi < txt.length && (isBengaliChar(txt[bi]) || txt[bi] == '\u200C' || txt[bi] == '\u200D')) bi++
                    sp.setSpan(PdfCustomTypefaceSpan(bnTf), bs, bi, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
                    val tf = if (!resolveFontSpec(st.fontFamily).supportsBengali && runText.any(::isBengaliChar)) {
                        resolveBengaliTypeface(context, st.fontFamily, st.bold, st.italic)
                    } else {
                        resolveAndroidTypeface(context, st.fontFamily, st.bold, st.italic)
                    }
                    sp.setSpan(PdfCustomTypefaceSpan(tf), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                } else if (st.bold && st.italic) {
                    sp.setSpan(StyleSpan(Typeface.BOLD_ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                } else if (st.bold) {
                    sp.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                } else if (st.italic) {
                    sp.setSpan(StyleSpan(Typeface.ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (st.underline) sp.setSpan(UnderlineSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (st.strikethrough) sp.setSpan(StrikethroughSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (st.superscript) sp.setSpan(SuperscriptSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (st.subscript) sp.setSpan(SubscriptSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (st.colorArgb != null) sp.setSpan(ForegroundColorSpan(st.colorArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (st.highlightArgb != null && (st.highlightArgb ushr 24) > 0) {
                    sp.setSpan(BackgroundColorSpan(st.highlightArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (st.fontSizeSp != null) {
                    sp.setSpan(AbsoluteSizeSpan(st.fontSizeSp.toInt().coerceAtLeast(6), false), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        return StaticLayout.Builder.obtain(sp, 0, sp.length, tp, safeW)
            .setAlignment(
                when (block.align) {
                    DocAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                    DocAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                    else -> Layout.Alignment.ALIGN_NORMAL
                }
            )
            .setLineSpacing(0f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    fun getCachedMetrics(
        context: Context,
        block: DocBlock.Paragraph,
        drawW: Int,
    ): CachedParagraphMetrics {
        val safeW = drawW.coerceAtLeast(48)
        val key = LayoutCacheKey(
            blockId = block.id,
            textHash = block.text.hashCode(),
            textLen = block.text.length,
            spansHash = block.spans.hashCode(),
            drawW = safeW,
            fontFamily = block.defaultFontFamily,
            fontSizeSp = block.defaultFontSizeSp,
            lineSpacing = block.lineSpacingMultiplier,
            kind = block.kind,
            align = block.align,
            letterSpacingSp = block.letterSpacingSp,
            isRtl = block.isRtl,
        )
        synchronized(cacheLock) {
            metricsCache[key]?.let { return it }
        }
        val layout = buildStaticLayout(context, block, safeW)
        val n = layout.lineCount.coerceAtLeast(1)
        val starts = IntArray(n)
        val ends = IntArray(n)
        val heights = FloatArray(n)
        val textLen = block.text.length
        for (i in 0 until n) {
            starts[i] = layout.getLineStart(i).coerceIn(0, textLen)
            ends[i] = layout.getLineEnd(i).coerceIn(starts[i], textLen)
            heights[i] = (layout.getLineBottom(i) - layout.getLineTop(i)).toFloat().coerceAtLeast(1f)
        }
        val computed = CachedParagraphMetrics(
            lineStarts = starts,
            lineEnds = ends,
            lineHeights = heights,
            totalHeight = layout.height.toFloat().coerceAtLeast(heights[0]),
        )
        synchronized(cacheLock) {
            metricsCache[key] = computed
        }
        return computed
    }
}

/**
 * True line-level auto-pagination engine in PDF points.
 * Long paragraphs are sliced non-destructively at exact StaticLayout visual line
 * boundaries using PageLayoutSpec so Editor Canvas and PdfExportEngine match 1:1.
 */
fun paginateBlocks(
    blocks: List<DocBlock>,
    setup: PageSetup,
    footnoteCount: Int = 0,
    context: Context? = null,
    forceFastEstimate: Boolean = false,
): List<PageSlice> {
    if (blocks.isEmpty()) return listOf(PageSlice(0, emptyList()))

    val useFastEstimate = forceFastEstimate || context == null || blocks.size > 400 || run {
        var totalChars = 0
        for (b in blocks) {
            if (b is DocBlock.Paragraph) {
                totalChars += b.text.length
                if (totalChars > 60_000) return@run true
            }
        }
        false
    }

    val pageW = setup.effWidthPt().toFloat().coerceAtLeast(180f)
    val mLeft = setup.effLeftPt()
    val mRight = setup.effRightPt()
    val colCount = setup.columns.coerceIn(1, 3)
    val colGap = 16f
    val fullW = (pageW - mLeft - mRight).coerceAtLeast(100f)
    val colW = (fullW - colGap * (colCount - 1)) / colCount
    val pageCap = PageLayoutSpec.pageCapPt(setup)

    val pages = mutableListOf<PageSlice>()
    var cur = mutableListOf<PageFragment>()
    var usedY = 0f

    fun flushPage(isCover: Boolean = false) {
        pages.add(PageSlice(pageIndex = pages.size, fragments = cur, isCoverPage = isCover))
        cur = mutableListOf()
        usedY = 0f
    }

    for (idx in blocks.indices) {
        val block = blocks[idx]
        when (block) {
            is DocBlock.PageBreak -> {
                cur.add(PageFragment.WholeBlock(idx))
                flushPage()
            }

            is DocBlock.SectionBreak -> {
                if (cur.isNotEmpty()) flushPage()
                cur.add(PageFragment.WholeBlock(idx))
                flushPage()
            }

            is DocBlock.CoverPage -> {
                if (cur.isNotEmpty()) flushPage()
                cur.add(PageFragment.WholeBlock(idx))
                flushPage(isCover = true)
            }

            is DocBlock.Paragraph -> {
                if (block.pageBreakBefore && cur.isNotEmpty()) {
                    flushPage()
                }
                val drawW = PageLayoutSpec.paragraphDrawWidthPt(block, colW, includeFirstLine = true)
                val metrics = if (!useFastEstimate && context != null) {
                    ParagraphLayoutHelper.getCachedMetrics(context, block, drawW)
                } else {
                    estimateParagraphMetricsFallback(block, drawW.toFloat())
                }

                val extraTop = PageLayoutSpec.paragraphExtraTopPt(block)
                val extraBottom = PageLayoutSpec.paragraphExtraBottomPt(block)
                val lineCount = metrics.lineStarts.size.coerceAtLeast(1)
                val spaceBefore = block.spaceBeforeDp + extraTop
                val spaceAfter = PageLayoutSpec.paragraphSpaceAfterPt(block) + extraBottom

                // Keep-with-next: if next block exists and wouldn't fit together, push this paragraph to next page
                if (block.keepWithNext && cur.isNotEmpty() && idx + 1 < blocks.size) {
                    val nextBlock = blocks[idx + 1]
                    val nextMinH = when (nextBlock) {
                        is DocBlock.Paragraph -> PageLayoutSpec.paragraphLineHeightPt(nextBlock) + 8f
                        else -> estimateBlockHeightPt(nextBlock, colW, fullW, pageCap, context).coerceAtMost(96f)
                    }
                    if (usedY + spaceBefore + metrics.totalHeight + spaceAfter + nextMinH > pageCap) {
                        flushPage()
                    }
                }

                // Fast path: entire paragraph fits on current page
                if (usedY + spaceBefore + metrics.totalHeight + spaceAfter <= pageCap) {
                    cur.add(PageFragment.WholeBlock(idx))
                    usedY += spaceBefore + metrics.totalHeight + spaceAfter
                    continue
                }

                // Multi-page line-by-line intra-paragraph slicing!
                var lineCursor = 0
                while (lineCursor < lineCount) {
                    val isFirst = lineCursor == 0
                    val topPad = if (isFirst) spaceBefore else PageLayoutSpec.CONTINUATION_SLICE_TOP_PAD_PT
                    val firstLineH = metrics.lineHeights[lineCursor]

                    // If even one line doesn't fit on a non-empty page, start a fresh page
                    if (cur.isNotEmpty() && usedY + topPad + firstLineH > pageCap) {
                        flushPage()
                        continue
                    }

                    var endLine = lineCursor
                    var sliceH = topPad
                    while (endLine < lineCount) {
                        val lh = metrics.lineHeights[endLine]
                        if (endLine > lineCursor && usedY + sliceH + lh > pageCap) {
                            break
                        }
                        sliceH += lh
                        endLine++
                    }

                    val isLast = endLine >= lineCount
                    val startChar = if (block.text.isEmpty()) 0 else metrics.lineStarts[lineCursor].coerceIn(0, block.text.length)
                    val endChar = if (block.text.isEmpty()) 0 else metrics.lineEnds[endLine - 1].coerceIn(startChar, block.text.length)

                    if (isFirst && isLast) {
                        cur.add(PageFragment.WholeBlock(idx))
                    } else {
                        cur.add(
                            PageFragment.ParagraphSlice(
                                blockIndex = idx,
                                blockId = block.id,
                                startChar = startChar,
                                endChar = endChar,
                                isFirstSlice = isFirst,
                                isLastSlice = isLast,
                            )
                        )
                    }
                    usedY += sliceH + if (isLast) spaceAfter else 0f
                    lineCursor = endLine

                    if (!isLast) {
                        flushPage()
                    }
                }
            }

            else -> {
                val estH = estimateBlockHeightPt(block, colW, fullW, pageCap, context)
                if (cur.isNotEmpty() && usedY + estH > pageCap) {
                    flushPage()
                }
                cur.add(PageFragment.WholeBlock(idx))
                usedY += estH
            }
        }
    }

    // Reserve minimal space for footnotes on the final page
    if (footnoteCount > 0 && cur.isNotEmpty()) {
        val fnH = footnoteCount * 14f + 16f
        if (usedY + fnH > pageCap && pages.isNotEmpty()) {
            flushPage()
        }
    }

    if (cur.isNotEmpty() || pages.isEmpty()) {
        flushPage()
    }

    return pages
}

/**
 * Finds which 0-based page index and slice holds a global cursor offset inside a paragraph.
 */
fun findPageForParagraphCursor(
    slices: List<PageSlice>,
    blockId: String,
    blockIndex: Int,
    cursorOffset: Int,
): Int? {
    for (page in slices) {
        for (frag in page.fragments) {
            when (frag) {
                is PageFragment.WholeBlock -> {
                    if (frag.blockIndex == blockIndex) return page.pageIndex
                }
                is PageFragment.ParagraphSlice -> {
                    if (frag.blockId == blockId &&
                        cursorOffset >= frag.startChar &&
                        (cursorOffset < frag.endChar || frag.isLastSlice)
                    ) {
                        return page.pageIndex
                    }
                }
            }
        }
    }
    return null
}

private fun estimateParagraphMetricsFallback(block: DocBlock.Paragraph, availW: Float): CachedParagraphMetrics {
    val fontSize = block.defaultFontSizeSp.coerceIn(8f, 44f)
    val lineH = PageLayoutSpec.paragraphLineHeightPt(block)
    val text = block.text
    if (text.isEmpty()) {
        return CachedParagraphMetrics(intArrayOf(0), intArrayOf(0), floatArrayOf(lineH), lineH)
    }
    val starts = mutableListOf<Int>()
    val ends = mutableListOf<Int>()
    val heights = mutableListOf<Float>()
    var pos = 0
    while (pos < text.length) {
        val lineStart = pos
        var units = 0f
        var lastSpace = -1
        while (pos < text.length) {
            val ch = text[pos]
            if (ch == '\n') {
                pos++
                break
            }
            if (ch == ' ') lastSpace = pos
            val w = when {
                ch == ' ' -> 0.30f
                ch.code in 0x0980..0x09FF -> 0.56f
                ch.isUpperCase() -> 0.64f
                ch in "iljt.,!|:;'`()" -> 0.28f
                ch in "mwMW@%" -> 0.86f
                else -> 0.52f
            } * fontSize
            if (units + w > availW && pos > lineStart) {
                if (lastSpace > lineStart) pos = lastSpace + 1
                break
            }
            units += w
            pos++
        }
        starts.add(lineStart)
        ends.add(pos.coerceIn(lineStart, text.length))
        heights.add(lineH)
    }
    if (starts.isEmpty()) {
        starts.add(0); ends.add(0); heights.add(lineH)
    }
    return CachedParagraphMetrics(
        lineStarts = starts.toIntArray(),
        lineEnds = ends.toIntArray(),
        lineHeights = heights.toFloatArray(),
        totalHeight = heights.sum(),
    )
}

private fun estimateBlockHeightPt(block: DocBlock, colW: Float, fullW: Float, pageCap: Float, context: Context? = null): Float = when (block) {
    is DocBlock.Paragraph -> 24f // handled above
    is DocBlock.Table -> {
        val rowCount = block.rows.size.coerceAtLeast(1)
        (rowCount * 28f + 22f).coerceAtMost(pageCap)
    }
    is DocBlock.Image -> {
        val rawAspect = context?.let { ImageHelper.getImageAspectRatio(it, block.fileName) } ?: 1.4f
        val rot = ((block.rotationDeg % 360) + 360) % 360
        val aspect = (if (rot == 90 || rot == 270) 1f / rawAspect.coerceAtLeast(0.1f) else rawAspect).coerceIn(0.2f, 5f)
        val maxImgW = fullW * block.widthFraction.coerceIn(0.25f, 1f)
        val maxImgH = (pageCap * 0.62f).coerceAtLeast(120f)
        val estH = (maxImgW / aspect).coerceAtMost(maxImgH)
        val extraFrameBot = if (block.frameStyle == ImageFrameStyle.POLAROID) 20f else 0f
        val hasCaption = block.autoFigureNumber || block.caption.isNotBlank()
        estH + extraFrameBot + if (hasCaption) 26f else 18f
    }
    is DocBlock.Divider -> 24f
    is DocBlock.PageBreak -> 26f
    is DocBlock.Chart -> 185f
    is DocBlock.Diagram -> 130f
    is DocBlock.Equation -> {
        val basePt = PageLayoutSpec.equationBaseFontPt(block)
        val hasBox = block.boxStyle != com.example.data.model.EquationBoxStyle.NONE
        val boxPadX = if (hasBox) 24f else 4f
        val boxPadY = if (hasBox) (if (block.isCompact) 14f else 22f) else (if (block.isCompact) 6f else 12f)
        val captionH = if (block.label.isNotBlank()) 18f else 0f
        val availW = (fullW - boxPadX).coerceAtLeast(80f)
        val measuredH = if (context != null) {
            measureMathEquationHeightPx(context, block.formula, availW, basePt, 0xFF1F242D.toInt(), block.autoWrap, block.variant)
        } else {
            val nl = block.formula.count { it == '\n' } + 1
            val hasTall = block.formula.contains("\\frac") || block.formula.contains("\\sum") ||
                block.formula.contains("\\int") || block.formula.contains("\\begin") || block.formula.contains("\\mat")
            max(28f, nl * (basePt * 1.65f) + if (hasTall) 18f else 8f)
        }
        (measuredH + boxPadY + captionH + 6f).coerceAtLeast(30f)
    }
    is DocBlock.CodeBlockQr -> if (block.isQr) 118f else 84f
    is DocBlock.CoverPage -> pageCap
    is DocBlock.TableOfContents -> 130f
    is DocBlock.ListOfFigures -> 95f
    is DocBlock.Bibliography -> 110f
    is DocBlock.SectionBreak -> 26f
    is DocBlock.WordArt -> 56f
    is DocBlock.FormField -> 40f
    is DocBlock.McqGroup -> if (block.twoColumns) 74f else 112f
    is DocBlock.IndexBlock -> 115f
    is DocBlock.CrossRef -> 28f
}
