package com.example.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.example.data.model.DocBlock
import com.example.data.model.FindMatch
import com.example.data.model.InlineStyle
import com.example.data.model.TextSpanRange
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.bengaliFallbackFor
import com.example.ui.theme.isBengaliChar
import com.example.ui.theme.isMathSymbolChar
import com.example.ui.theme.resolveFontFamily
import com.example.ui.theme.resolveFontSpec

object RichTextHelper {

    fun buildAnnotatedString(
        block: DocBlock.Paragraph,
        matches: List<FindMatch>,
        activeMatch: FindMatch?,
        linkColor: Color,
    ): AnnotatedString {
        val text = block.text
        if (text.isEmpty()) return AnnotatedString("")
        val hasBlockMatch = matches.any { it.blockId == block.id }
        val needsFallbackScan = text.any { it.code >= 0x0370 }
        if (block.spans.isEmpty() && !hasBlockMatch && !needsFallbackScan) {
            return AnnotatedString(text)
        }
        return buildAnnotatedString {
            append(text)
            val baseSpec = resolveFontSpec(block.defaultFontFamily)
            // Apply automatic bundled Bengali & Math fallback only when non-ASCII glyphs are present
            if (!baseSpec.supportsBengali && needsFallbackScan) {
                var i = 0
                val bnFamily = bengaliFallbackFor(block.defaultFontFamily)
                val checkMathFallback = baseSpec.category == com.example.ui.theme.FontCategory.HANDWRITING
                while (i < text.length) {
                    val ch = text[i]
                    if (isBengaliChar(ch)) {
                        val s = i
                        while (i < text.length && (isBengaliChar(text[i]) || text[i] == '\u200C' || text[i] == '\u200D')) i++
                        addStyle(SpanStyle(fontFamily = bnFamily), s, i)
                    } else if (checkMathFallback && isMathSymbolChar(ch)) {
                        val s = i
                        while (i < text.length && isMathSymbolChar(text[i])) i++
                        addStyle(SpanStyle(fontFamily = InterFontFamily), s, i)
                    } else {
                        i++
                    }
                }
            }
            for (span in block.spans) {
                val start = span.start.coerceIn(0, text.length)
                val end = span.end.coerceIn(start, text.length)
                if (end <= start) continue
                val st = span.style
                val decorations = buildList {
                    if (st.underline || st.linkUrl != null) add(TextDecoration.Underline)
                    if (st.strikethrough || st.doubleStrike) add(TextDecoration.LineThrough)
                }
                val decoration = when (decorations.size) {
                    0 -> null
                    1 -> decorations[0]
                    else -> TextDecoration.combine(decorations)
                }
                val spanFont = st.fontFamily?.let { key ->
                    val spSpec = resolveFontSpec(key)
                    if (!spSpec.supportsBengali && text.substring(start, end).any(::isBengaliChar)) {
                        bengaliFallbackFor(key)
                    } else resolveFontFamily(key)
                }
                addStyle(
                    style = SpanStyle(
                        fontWeight = if (st.bold) FontWeight.Bold else null,
                        fontStyle = if (st.italic) FontStyle.Italic else null,
                        textDecoration = decoration,
                        baselineShift = when {
                            st.superscript -> BaselineShift.Superscript
                            st.subscript -> BaselineShift.Subscript
                            else -> null
                        },
                        color = when {
                            st.colorArgb != null -> Color(st.colorArgb)
                            st.linkUrl != null -> linkColor
                            else -> Color.Unspecified
                        },
                        background = if (st.highlightArgb != null && (st.highlightArgb ushr 24) > 0) {
                            Color(st.highlightArgb)
                        } else Color.Unspecified,
                        fontFamily = spanFont,
                        fontSize = when {
                            st.fontSizeSp != null -> st.fontSizeSp.sp
                            st.superscript || st.subscript -> (block.defaultFontSizeSp * 0.72f).sp
                            else -> androidx.compose.ui.unit.TextUnit.Unspecified
                        },
                        letterSpacing = st.letterSpacingSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                    ),
                    start = start,
                    end = end,
                )
            }
            for (m in matches) {
                if (m.blockId != block.id) continue
                val s = m.start.coerceIn(0, text.length)
                val e = m.end.coerceIn(s, text.length)
                if (e <= s) continue
                val isActive = activeMatch != null && activeMatch.blockId == m.blockId && activeMatch.start == m.start
                addStyle(
                    style = SpanStyle(
                        background = if (isActive) Color(0xFFFFB74D) else Color(0xFFFFF176),
                        color = Color(0xFF1F242D),
                    ),
                    start = s,
                    end = e,
                )
            }
        }
    }

    /**
     * Builds an AnnotatedString for a character slice [sliceStart..sliceEnd) of a paragraph,
     * remapping inline spans, Bengali/math fallbacks, and search highlights to local indices.
     */
    fun buildAnnotatedStringForSlice(
        block: DocBlock.Paragraph,
        sliceStart: Int,
        sliceEnd: Int,
        matches: List<FindMatch>,
        activeMatch: FindMatch?,
        linkColor: Color,
    ): AnnotatedString {
        val full = block.text
        val s = sliceStart.coerceIn(0, full.length)
        val e = sliceEnd.coerceIn(s, full.length)
        if (s == 0 && e == full.length) {
            return buildAnnotatedString(block, matches, activeMatch, linkColor)
        }
        val sliceText = full.substring(s, e)
        if (sliceText.isEmpty()) return AnnotatedString("")
        val sliceSpans = block.spans.mapNotNull { sp ->
            val ns = maxOf(sp.start, s) - s
            val ne = minOf(sp.end, e) - s
            if (ne > ns) sp.copy(start = ns, end = ne) else null
        }
        val sliceMatches = matches.mapNotNull { m ->
            if (m.blockId != block.id) null
            else {
                val ns = maxOf(m.start, s) - s
                val ne = minOf(m.end, e) - s
                if (ne > ns) m.copy(start = ns, end = ne) else null
            }
        }
        val sliceActive = activeMatch?.let { m ->
            if (m.blockId != block.id) null
            else {
                val ns = maxOf(m.start, s) - s
                val ne = minOf(m.end, e) - s
                if (ne > ns) m.copy(start = ns, end = ne) else null
            }
        }
        val temp = block.copy(text = sliceText, spans = sliceSpans)
        return buildAnnotatedString(temp, sliceMatches, sliceActive, linkColor)
    }


    /**
     * Adjusts span offsets after a single edit replacing oldText[prefix .. oldLen-suffix]
     * with newText[prefix .. newLen-suffix] so rich formatting tracks seamlessly while typing.
     */
    fun adjustSpansForTextEdit(
        oldText: String,
        newText: String,
        oldSpans: List<TextSpanRange>,
    ): List<TextSpanRange> {
        if (oldText == newText || oldSpans.isEmpty()) return oldSpans
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++

        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }

        val delta = newText.length - oldText.length
        val result = mutableListOf<TextSpanRange>()
        for (span in oldSpans) {
            val newStart = when {
                span.start <= prefix -> span.start
                span.start >= oldSuffix -> (span.start + delta).coerceIn(0, newText.length)
                else -> prefix.coerceIn(0, newText.length)
            }
            val newEnd = when {
                span.end < prefix -> span.end
                span.end >= oldSuffix -> (span.end + delta).coerceIn(0, newText.length)
                span.end == prefix -> span.end
                else -> (newSuffix).coerceIn(newStart, newText.length)
            }
            if (newEnd > newStart) {
                result.add(span.copy(start = newStart, end = newEnd))
            }
        }
        return result
    }

    fun applySpanStyle(
        textLength: Int,
        spans: List<TextSpanRange>,
        range: TextRange,
        transform: (InlineStyle) -> InlineStyle,
    ): List<TextSpanRange> {
        if (textLength <= 0) return emptyList()
        val start = minOf(range.start, range.end).coerceIn(0, textLength)
        val end = maxOf(range.start, range.end).coerceIn(0, textLength)
        // Strict MS Word behavior: collapsed selection never blasts style across the whole paragraph
        if (start == end) return spans
        val effStart = start
        val effEnd = end

        val points = sortedSetOf(0, textLength, effStart, effEnd)
        for (s in spans) {
            points.add(s.start.coerceIn(0, textLength))
            points.add(s.end.coerceIn(0, textLength))
        }
        val pts = points.toList()
        val out = mutableListOf<TextSpanRange>()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (b <= a) continue
            var merged = mergeStyles(spans.filter { it.start <= a && it.end >= b }.map { it.style })
            if (a >= effStart && b <= effEnd) {
                merged = transform(merged)
            }
            if (!merged.isEmpty()) {
                val prev = out.lastOrNull()
                if (prev != null && prev.end == a && prev.style == merged) {
                    out[out.lastIndex] = prev.copy(end = b)
                } else {
                    out.add(TextSpanRange(a, b, merged))
                }
            }
        }
        return out
    }

    fun effectiveStyleAt(spans: List<TextSpanRange>, range: TextRange): InlineStyle {
        val start = minOf(range.start, range.end)
        val end = maxOf(range.start, range.end)
        val covering = if (start == end) {
            spans.filter { start >= it.start && start <= it.end }
        } else {
            spans.filter { it.start <= start && it.end >= end }
        }
        return mergeStyles(covering.map { it.style })
    }

    fun toggleStyle(
        textLength: Int,
        spans: List<TextSpanRange>,
        range: TextRange,
        isOn: (InlineStyle) -> Boolean,
        set: (InlineStyle, Boolean) -> InlineStyle,
    ): List<TextSpanRange> {
        val current = effectiveStyleAt(spans, range)
        val target = !isOn(current)
        return applySpanStyle(textLength, spans, range) { set(it, target) }
    }

    fun splitSpans(spans: List<TextSpanRange>, splitAt: Int, totalLen: Int): Pair<List<TextSpanRange>, List<TextSpanRange>> {
        val left = mutableListOf<TextSpanRange>()
        val right = mutableListOf<TextSpanRange>()
        for (s in spans) {
            if (s.start < splitAt) {
                left.add(s.copy(start = s.start, end = minOf(s.end, splitAt)))
            }
            if (s.end > splitAt) {
                val ns = (s.start - splitAt).coerceAtLeast(0)
                val ne = (s.end - splitAt).coerceAtMost((totalLen - splitAt).coerceAtLeast(0))
                if (ne > ns) right.add(s.copy(start = ns, end = ne))
            }
        }
        return left to right
    }

    private fun mergeStyles(styles: List<InlineStyle>): InlineStyle {
        var r = InlineStyle()
        for (s in styles) {
            r = r.copy(
                bold = r.bold || s.bold,
                italic = r.italic || s.italic,
                underline = r.underline || s.underline,
                strikethrough = r.strikethrough || s.strikethrough,
                superscript = r.superscript || s.superscript,
                subscript = r.subscript || s.subscript,
                colorArgb = s.colorArgb ?: r.colorArgb,
                highlightArgb = s.highlightArgb ?: r.highlightArgb,
                fontFamily = s.fontFamily ?: r.fontFamily,
                fontSizeSp = s.fontSizeSp ?: r.fontSizeSp,
                linkUrl = s.linkUrl ?: r.linkUrl,
            )
        }
        return r
    }
}
