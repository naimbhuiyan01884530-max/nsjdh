package com.example.data.io

import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.ParagraphKind
import com.example.data.model.WordDocument

object RtfEngine {
    fun fromRtf(raw: String, title: String): WordDocument {
        val cleaned = raw
            .replace(Regex("""\{\\(?:fonttbl|colortbl|stylesheet|info|pict|object)[^{}]*(?:\{[^{}]*}[^{}]*)*}"""), "")
            .replace(Regex("""\\par[d]?\b"""), "\n")
            .replace(Regex("""\\line\b"""), "\n")
            .replace(Regex("""\\tab\b"""), "\t")
            .replace(Regex("""\\'([0-9a-fA-F]{2})""")) { m ->
                m.groupValues[1].toInt(16).toChar().toString()
            }
            .replace(Regex("""\\u(-?\d+)\??""")) { m ->
                val code = m.groupValues[1].toIntOrNull() ?: 63
                val u = if (code < 0) code + 65536 else code
                u.toChar().toString()
            }
            .replace(Regex("""\\[a-zA-Z]+-?\d* ?"""), "")
            .replace("{", "")
            .replace("}", "")
            .trim()

        val blocks = cleaned.split('\n').map { DocBlock.Paragraph(text = it.trimEnd()) }
        return WordDocument(
            title = title.substringBeforeLast('.').ifBlank { "RTF Document" },
            blocks = blocks.ifEmpty { listOf(DocBlock.Paragraph()) },
        )
    }

    /**
     * Lightweight offline RTF writer preserving Unicode (including Bengali), headings,
     * inline bold/italic/underline/strike/double-strike, alignment, RTL, page breaks, and tables.
     */
    fun toRtf(doc: WordDocument): String {
        val sb = StringBuilder(4096)
        sb.append("{\\rtf1\\ansi\\ansicpg1252\\uc1\\deff0")
        sb.append("{\\fonttbl{\\f0\\fnil\\fcharset0 Segoe UI;}{\\f1\\fmodern\\fcharset0 Courier New;}}")
        sb.append("{\\info{\\title ").append(escapeRtf(doc.title)).append("}")
        if (doc.metadata.author.isNotBlank()) {
            sb.append("{\\author ").append(escapeRtf(doc.metadata.author)).append("}")
        }
        if (doc.metadata.subject.isNotBlank()) {
            sb.append("{\\subject ").append(escapeRtf(doc.metadata.subject)).append("}")
        }
        sb.append("}")

        val s = doc.pageSetup
        val paperW = (s.effWidthPt() * 20)
        val paperH = (s.effHeightPt() * 20)
        sb.append("\\paperw").append(paperW).append("\\paperh").append(paperH)
        sb.append("\\margt").append((s.effTopPt() * 20).toInt())
        sb.append("\\margb").append((s.effBottomPt() * 20).toInt())
        sb.append("\\margl").append((s.effLeftPt() * 20).toInt())
        sb.append("\\margr").append((s.effRightPt() * 20).toInt())

        doc.blocks.forEach { block ->
            when (block) {
                is DocBlock.Paragraph -> {
                    sb.append("\\pard")
                    if (block.pageBreakBefore) sb.append("\\pagebb")
                    if (block.isRtl) sb.append("\\rtlpar")
                    when (block.align) {
                        DocAlign.CENTER -> sb.append("\\qc")
                        DocAlign.RIGHT -> sb.append("\\qr")
                        DocAlign.JUSTIFY -> sb.append("\\qj")
                        DocAlign.LEFT -> sb.append("\\ql")
                    }
                    sb.append("\\sb").append((block.spaceBeforeDp * 20).toInt())
                    sb.append("\\sa").append((block.spaceAfterDp * 20).toInt())
                    val fontIdx = if (block.kind == ParagraphKind.CODE) 1 else 0
                    val fsHalfPt = (block.defaultFontSizeSp * 2f).toInt().coerceIn(14, 144)
                    sb.append("\\f").append(fontIdx).append("\\fs").append(fsHalfPt)
                    if (block.kind.isBoldDefault) sb.append("\\b")
                    if (block.kind == ParagraphKind.QUOTE) sb.append("\\i")
                    if (block.letterSpacingSp != 0f) {
                        sb.append("\\expndtw").append((block.letterSpacingSp * 20f).toInt())
                    }
                    sb.append(" ")
                    appendStyledText(sb, block.text, block.spans)
                    sb.append("\\par\n")
                }

                is DocBlock.Table -> {
                    val colCount = block.rows.maxOfOrNull { it.size } ?: 1
                    val availTwips = ((s.effWidthPt() - s.effLeftPt() - s.effRightPt()).coerceAtLeast(180f) * 20).toInt()
                    val cellW = (availTwips / colCount).coerceAtLeast(600)
                    block.rows.forEachIndexed { rIdx, row ->
                        sb.append("\\trowd\\trgaph108")
                        for (c in 0 until colCount) {
                            sb.append("\\cellx").append((c + 1) * cellW)
                        }
                        for (c in 0 until colCount) {
                            val cell = row.getOrNull(c)
                            val txt = cell?.text.orEmpty()
                            sb.append("\\intbl")
                            if (cell?.bold == true || (block.hasHeaderRow && rIdx == 0)) sb.append("\\b ") else sb.append("\\b0 ")
                            sb.append(escapeRtf(txt)).append("\\cell")
                        }
                        sb.append("\\row\n")
                    }
                }

                is DocBlock.Divider -> sb.append("\\pard\\brdrb\\brdrs\\brdrw10\\brsp20\\par\n")
                is DocBlock.PageBreak, is DocBlock.SectionBreak -> sb.append("\\page\n")
                is DocBlock.WordArt -> {
                    sb.append("\\pard\\qc\\b\\fs52 ").append(escapeRtf(block.text)).append("\\b0\\par\n")
                }
                is DocBlock.Equation -> {
                    sb.append("\\pard\\qc\\i\\fs26 ").append(escapeRtf(block.formula))
                    if (block.label.isNotBlank()) sb.append("  (").append(escapeRtf(block.label)).append(")")
                    sb.append("\\i0\\par\n")
                }
                is DocBlock.McqGroup -> {
                    sb.append("\\pard\\b ").append(escapeRtf(block.question)).append("\\b0\\par\n")
                    val labels = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ", "ঙ", "চ") else listOf("A", "B", "C", "D", "E", "F")
                    block.options.forEachIndexed { i, opt ->
                        sb.append("\\pard\\li360 ").append(labels.getOrElse(i) { "${i + 1}" }).append(") ").append(escapeRtf(opt)).append("\\par\n")
                    }
                }
                is DocBlock.FormField -> {
                    sb.append("\\pard ").append(escapeRtf(block.label)).append(": ")
                        .append(escapeRtf(block.value.ifBlank { "__________________" })).append("\\par\n")
                }
                is DocBlock.CoverPage -> {
                    sb.append("\\pard\\qc\\b\\fs60 ").append(escapeRtf(block.title)).append("\\b0\\par\n")
                    if (block.subtitle.isNotBlank()) sb.append("\\pard\\qc\\fs32 ").append(escapeRtf(block.subtitle)).append("\\par\n")
                    if (block.author.isNotBlank()) sb.append("\\pard\\qc\\fs24 ").append(escapeRtf(block.author)).append("\\par\n")
                    sb.append("\\page\n")
                }
                is DocBlock.CrossRef -> {
                    sb.append("\\pard ").append(escapeRtf("${block.prefix} ${block.label}")).append("\\par\n")
                }
                is DocBlock.Image -> {
                    if (block.caption.isNotBlank()) sb.append("\\pard\\qc\\i ").append(escapeRtf(block.caption)).append("\\i0\\par\n")
                }
                is DocBlock.Chart -> sb.append("\\pard\\b ").append(escapeRtf("[Chart] ${block.title}")).append("\\b0\\par\n")
                is DocBlock.Diagram -> sb.append("\\pard\\b ").append(escapeRtf("[Diagram] ${block.title}")).append("\\b0\\par\n")
                is DocBlock.CodeBlockQr -> sb.append("\\pard ").append(escapeRtf("[Code] ${block.payload}")).append("\\par\n")
                is DocBlock.TableOfContents -> sb.append("\\pard\\b ").append(escapeRtf(block.title)).append("\\b0\\par\n")
                is DocBlock.ListOfFigures -> sb.append("\\pard\\b ").append(escapeRtf(block.title)).append("\\b0\\par\n")
                is DocBlock.Bibliography -> sb.append("\\pard\\b ").append(escapeRtf(block.title)).append("\\b0\\par\n")
                is DocBlock.IndexBlock -> sb.append("\\pard\\b ").append(escapeRtf(block.title)).append("\\b0\\par\n")
            }
        }
        sb.append("}")
        return sb.toString()
    }

    private fun appendStyledText(
        sb: StringBuilder,
        text: String,
        spans: List<com.example.data.model.TextSpanRange>,
    ) {
        if (text.isEmpty()) return
        if (spans.isEmpty()) {
            sb.append(escapeRtf(text))
            return
        }
        val boundaries = sortedSetOf(0, text.length)
        spans.forEach { sp ->
            boundaries.add(sp.start.coerceIn(0, text.length))
            boundaries.add(sp.end.coerceIn(0, text.length))
        }
        val pts = boundaries.toList()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (b <= a) continue
            val seg = text.substring(a, b)
            val active = spans.filter { it.start <= a && it.end >= b }.map { it.style }
            val bold = active.any { it.bold }
            val italic = active.any { it.italic }
            val underline = active.any { it.underline }
            val strike = active.any { it.strikethrough }
            val dstrike = active.any { it.doubleStrike }
            val sup = active.any { it.superscript }
            val sub = active.any { it.subscript }
            if (bold) sb.append("\\b ")
            if (italic) sb.append("\\i ")
            if (underline) sb.append("\\ul ")
            if (dstrike) sb.append("\\striked1 ") else if (strike) sb.append("\\strike ")
            if (sup) sb.append("\\super ")
            if (sub) sb.append("\\sub ")
            sb.append(escapeRtf(seg))
            if (sub || sup) sb.append("\\nosupersub ")
            if (dstrike) sb.append("\\striked0 ") else if (strike) sb.append("\\strike0 ")
            if (underline) sb.append("\\ul0 ")
            if (italic) sb.append("\\i0 ")
            if (bold) sb.append("\\b0 ")
        }
    }

    private fun escapeRtf(input: String): String {
        val out = StringBuilder(input.length + 16)
        input.forEach { ch ->
            when (ch) {
                '\\' -> out.append("\\\\")
                '{' -> out.append("\\{")
                '}' -> out.append("\\}")
                '\n' -> out.append("\\line ")
                '\t' -> out.append("\\tab ")
                '\r' -> Unit
                else -> {
                    if (ch.code < 128) {
                        out.append(ch)
                    } else {
                        val signed = ch.code.toShort().toInt()
                        out.append("\\u").append(signed).append("?")
                    }
                }
            }
        }
        return out.toString()
    }
}
