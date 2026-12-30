package com.example.data.io

import com.example.data.model.DividerStyle
import com.example.data.model.DocBlock
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.ParagraphKind
import com.example.data.model.TableCellData
import com.example.data.model.TextSpanRange
import com.example.data.model.WordDocument

object TextFormatsEngine {

    fun toPlainText(doc: WordDocument): String = buildString {
        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> {
                    val prefix = when (block.listType) {
                        ListType.BULLET -> "• "
                        ListType.NUMBERED -> "- "
                        ListType.CHECKLIST -> if (block.isChecked) "[x] " else "[ ] "
                        ListType.NONE -> ""
                    }
                    appendLine(prefix + block.text)
                }
                is DocBlock.Table -> {
                    block.rows.forEach { row ->
                        appendLine(row.joinToString("\t") { it.text })
                    }
                    appendLine()
                }
                is DocBlock.Divider -> appendLine("────────────────────────────────")
                is DocBlock.PageBreak -> appendLine("\n--- PAGE BREAK ---\n")
                is DocBlock.Image -> if (block.caption.isNotBlank()) appendLine("[Image: ${block.caption}]")
                is DocBlock.CoverPage -> appendLine("${block.title}\n${block.subtitle}\n${block.author} ${block.dateText}\n")
                is DocBlock.Equation -> appendLine("${block.formula} ${block.label}".trim())
                is DocBlock.Chart -> appendLine("[Chart: ${block.title}] ${block.labels.joinToString(", ")}")
                is DocBlock.Diagram -> appendLine("[Diagram: ${block.title}] ${block.nodes.joinToString(" -> ")}")
                is DocBlock.CodeBlockQr -> appendLine("[${if (block.isQr) "QR" else "Barcode"}: ${block.payload}]")
                is DocBlock.TableOfContents -> appendLine(block.title)
                is DocBlock.ListOfFigures -> appendLine(block.title)
                is DocBlock.Bibliography -> appendLine(block.title)
                is DocBlock.SectionBreak -> appendLine("\n=== ${block.label} ===\n")
                is DocBlock.WordArt -> appendLine(block.text)
                is DocBlock.FormField -> appendLine("${block.label}: ${block.value.ifBlank { "_____" }}")
                is DocBlock.McqGroup -> {
                    appendLine(block.question)
                    block.options.forEachIndexed { i, opt ->
                        val lbl = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ").getOrElse(i) { "${i + 1}" } else "${'A' + i}"
                        appendLine("  ($lbl) $opt")
                    }
                }
                is DocBlock.IndexBlock -> appendLine(block.title)
                is DocBlock.CrossRef -> appendLine("${block.prefix} ${block.label}".trim())
            }
        }
    }.trimEnd()

    fun toMarkdown(doc: WordDocument): String = buildString {
        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> {
                    val prefix = when {
                        block.listType == ListType.BULLET -> "- "
                        block.listType == ListType.NUMBERED -> "1. "
                        block.listType == ListType.CHECKLIST -> if (block.isChecked) "- [x] " else "- [ ] "
                        block.kind == ParagraphKind.TITLE || block.kind == ParagraphKind.HEADING_1 -> "# "
                        block.kind == ParagraphKind.HEADING_2 -> "## "
                        block.kind == ParagraphKind.HEADING_3 -> "### "
                        block.kind == ParagraphKind.QUOTE -> "> "
                        else -> ""
                    }
                    appendLine(prefix + block.text)
                    if (block.listType == ListType.NONE) appendLine()
                }
                is DocBlock.Table -> {
                    block.rows.forEachIndexed { idx, row ->
                        appendLine("| " + row.joinToString(" | ") { it.text.replace('\n', ' ') } + " |")
                        if (idx == 0) appendLine("| " + row.joinToString(" | ") { "---" } + " |")
                    }
                    appendLine()
                }
                is DocBlock.Divider -> appendLine("---\n")
                is DocBlock.PageBreak -> appendLine("<div style=\"page-break-after:always\"></div>\n")
                is DocBlock.Image -> appendLine("![${block.caption}](${block.fileName})\n")
                is DocBlock.CoverPage -> appendLine("# ${block.title}\n\n*${block.subtitle}*\n\n${block.author} — ${block.dateText}\n")
                is DocBlock.Equation -> appendLine("$$\n${block.formula}\n$$\n")
                is DocBlock.Chart -> appendLine("> **Chart: ${block.title}** — ${block.labels.joinToString(", ")}\n")
                is DocBlock.Diagram -> appendLine("> **${block.diagramType.label}: ${block.title}** — ${block.nodes.joinToString(" → ")}\n")
                is DocBlock.CodeBlockQr -> appendLine("`${block.payload}`\n")
                is DocBlock.TableOfContents -> appendLine("## ${block.title}\n")
                is DocBlock.ListOfFigures -> appendLine("## ${block.title}\n")
                is DocBlock.Bibliography -> appendLine("## ${block.title} (${block.style.label})\n")
                is DocBlock.SectionBreak -> appendLine("\n---\n**${block.label}**\n")
                is DocBlock.WordArt -> appendLine("# ${block.text}\n")
                is DocBlock.FormField -> appendLine("- **${block.label}:** ${block.value.ifBlank { "_____" }}")
                is DocBlock.McqGroup -> {
                    appendLine("**${block.question}**")
                    block.options.forEachIndexed { i, opt ->
                        val lbl = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ").getOrElse(i) { "${i + 1}" } else "${'A' + i}"
                        appendLine("- ($lbl) $opt")
                    }
                    appendLine()
                }
                is DocBlock.IndexBlock -> appendLine("## ${block.title}\n")
                is DocBlock.CrossRef -> appendLine("*${block.prefix} ${block.label}*".trim() + "\n")
            }
        }
    }.trimEnd()

    fun toHtml(doc: WordDocument): String = buildString {
        appendLine("""<!DOCTYPE html><html><head><meta charset="UTF-8"><title>${esc(doc.title)}</title>""")
        appendLine("""<style>body{font-family:Inter,Arial,sans-serif;max-width:760px;margin:32px auto;line-height:1.55;color:#1f242d;padding:0 20px}h1,h2,h3{color:#2b579a}blockquote{border-left:3px solid #2b579a;padding-left:12px;color:#4a5568;margin:10px 0}table{border-collapse:collapse;width:100%;margin:12px 0}td,th{border:1px solid #b0b9c6;padding:6px 10px}th{background:#2b579a;color:#fff}.pb{page-break-after:always;border-top:1px dashed #cbd5e1;margin:24px 0}</style></head><body>""")
        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> {
                    val tag = when (block.kind) {
                        ParagraphKind.TITLE, ParagraphKind.HEADING_1 -> "h1"
                        ParagraphKind.HEADING_2 -> "h2"
                        ParagraphKind.HEADING_3 -> "h3"
                        ParagraphKind.QUOTE -> "blockquote"
                        ParagraphKind.CODE -> "pre"
                        else -> "p"
                    }
                    val body = esc(block.text).replace("\n", "<br/>")
                    val alignCss = when (block.align.name) {
                        "CENTER" -> "center"
                        "RIGHT" -> "right"
                        "JUSTIFY" -> "justify"
                        else -> "left"
                    }
                    val prefix = when (block.listType) {
                        ListType.BULLET -> "• "
                        ListType.CHECKLIST -> if (block.isChecked) "☑ " else "☐ "
                        else -> ""
                    }
                    appendLine("""<$tag style="text-align:$alignCss">$prefix$body</$tag>""")
                }
                is DocBlock.Table -> {
                    appendLine("<table>")
                    block.rows.forEachIndexed { rIdx, row ->
                        append("<tr>")
                        val cellTag = if (block.hasHeaderRow && rIdx == 0) "th" else "td"
                        row.forEach { cell -> append("<$cellTag>${esc(cell.text)}</$cellTag>") }
                        appendLine("</tr>")
                    }
                    appendLine("</table>")
                }
                is DocBlock.Divider -> appendLine("<hr/>")
                is DocBlock.PageBreak -> appendLine("""<div class="pb"></div>""")
                is DocBlock.Image -> if (block.caption.isNotBlank()) appendLine("<p><em>${esc(block.caption)}</em></p>")
                is DocBlock.CoverPage -> appendLine("""<section style="text-align:center;padding:48px 16px"><h1>${esc(block.title)}</h1><p>${esc(block.subtitle)}</p><p><strong>${esc(block.author)}</strong><br/>${esc(block.dateText)}</p></section>""")
                is DocBlock.Equation -> appendLine("""<p style="text-align:center;font-family:serif;font-size:1.2em">${esc(block.formula)} ${esc(block.label)}</p>""")
                is DocBlock.Chart -> appendLine("""<blockquote><strong>Chart: ${esc(block.title)}</strong> (${esc(block.labels.joinToString(", "))})</blockquote>""")
                is DocBlock.Diagram -> appendLine("""<blockquote><strong>${esc(block.title)}:</strong> ${esc(block.nodes.joinToString(" → "))}</blockquote>""")
                is DocBlock.CodeBlockQr -> appendLine("""<p><code>${esc(block.payload)}</code></p>""")
                is DocBlock.TableOfContents -> appendLine("<h2>${esc(block.title)}</h2>")
                is DocBlock.ListOfFigures -> appendLine("<h2>${esc(block.title)}</h2>")
                is DocBlock.Bibliography -> appendLine("<h2>${esc(block.title)} (${block.style.label})</h2>")
                is DocBlock.SectionBreak -> appendLine("""<div class="pb"><strong>${esc(block.label)}</strong></div>""")
                is DocBlock.WordArt -> appendLine("""<h1 style="text-align:center;color:#2b579a">${esc(block.text)}</h1>""")
                is DocBlock.FormField -> appendLine("""<p><strong>${esc(block.label)}:</strong> ${esc(block.value.ifBlank { "__________" })}</p>""")
                is DocBlock.McqGroup -> {
                    appendLine("""<p><strong>${esc(block.question)}</strong><br/>""")
                    block.options.forEachIndexed { i, opt ->
                        val lbl = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ").getOrElse(i) { "${i + 1}" } else "${'A' + i}"
                        appendLine("($lbl) ${esc(opt)}<br/>")
                    }
                    appendLine("</p>")
                }
                is DocBlock.IndexBlock -> appendLine("<h2>${esc(block.title)}</h2>")
                is DocBlock.CrossRef -> appendLine("""<p><em>${esc(block.prefix)} ${esc(block.label)}</em></p>""")
            }
        }
        appendLine("</body></html>")
    }

    fun fromPlainOrMarkdown(raw: String, title: String, isMarkdown: Boolean): WordDocument {
        val lines = raw.replace("\r\n", "\n").split('\n')
        val blocks = mutableListOf<DocBlock>()
        for (line in lines) {
            val trimmed = line.trimEnd()
            if (isMarkdown) {
                when {
                    trimmed == "---" || trimmed == "***" -> blocks.add(DocBlock.Divider(style = DividerStyle.SOLID))
                    trimmed.startsWith("### ") -> blocks.add(DocBlock.Paragraph(text = trimmed.removePrefix("### "), kind = ParagraphKind.HEADING_3, defaultFontSizeSp = 15f))
                    trimmed.startsWith("## ") -> blocks.add(DocBlock.Paragraph(text = trimmed.removePrefix("## "), kind = ParagraphKind.HEADING_2, defaultFontSizeSp = 17f))
                    trimmed.startsWith("# ") -> blocks.add(DocBlock.Paragraph(text = trimmed.removePrefix("# "), kind = ParagraphKind.HEADING_1, defaultFontSizeSp = 20f))
                    trimmed.startsWith("> ") -> blocks.add(DocBlock.Paragraph(text = trimmed.removePrefix("> "), kind = ParagraphKind.QUOTE))
                    trimmed.startsWith("- [x] ") -> blocks.add(DocBlock.Paragraph(text = trimmed.removePrefix("- [x] "), listType = ListType.CHECKLIST, isChecked = true))
                    trimmed.startsWith("- [ ] ") -> blocks.add(DocBlock.Paragraph(text = trimmed.removePrefix("- [ ] "), listType = ListType.CHECKLIST, isChecked = false))
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> blocks.add(DocBlock.Paragraph(text = trimmed.drop(2), listType = ListType.BULLET))
                    Regex("^\\d+\\.\\s+").containsMatchIn(trimmed) -> blocks.add(DocBlock.Paragraph(text = trimmed.replaceFirst(Regex("^\\d+\\.\\s+"), ""), listType = ListType.NUMBERED))
                    trimmed.startsWith("|") && trimmed.endsWith("|") -> {
                        if (!trimmed.contains("---")) {
                            val cells = trimmed.trim('|').split('|').map { TableCellData(it.trim()) }
                            val prev = blocks.lastOrNull()
                            if (prev is DocBlock.Table) {
                                blocks[blocks.lastIndex] = prev.copy(rows = prev.rows + listOf(cells))
                            } else {
                                blocks.add(DocBlock.Table(rows = listOf(cells)))
                            }
                        }
                    }
                    else -> {
                        val cleaned = stripInlineMarkdown(trimmed)
                        appendChunkedParagraph(blocks, cleaned.first, cleaned.second)
                    }
                }
            } else {
                appendChunkedParagraph(blocks, trimmed, emptyList())
            }
        }
        return WordDocument(
            title = title.substringBeforeLast('.').ifBlank { "Imported" },
            blocks = blocks.ifEmpty { listOf(DocBlock.Paragraph()) },
        )
    }

    private fun appendChunkedParagraph(blocks: MutableList<DocBlock>, text: String, spans: List<TextSpanRange>) {
        val maxChunk = 4_500
        if (text.length <= maxChunk) {
            blocks.add(DocBlock.Paragraph(text = text, spans = spans))
            return
        }
        var pos = 0
        while (pos < text.length) {
            var end = (pos + maxChunk).coerceAtMost(text.length)
            if (end < text.length) {
                val sp = text.lastIndexOf(' ', end)
                if (sp > pos + 500) end = sp
            }
            val sub = text.substring(pos, end)
            val subSpans = if (spans.isEmpty()) emptyList() else spans.mapNotNull { sp ->
                val ns = maxOf(sp.start, pos) - pos
                val ne = minOf(sp.end, end) - pos
                if (ne > ns) sp.copy(start = ns, end = ne) else null
            }
            blocks.add(DocBlock.Paragraph(text = sub, spans = subSpans))
            pos = end
        }
    }

    fun fromHtml(html: String, title: String): WordDocument {
        val text = html
            .replace(Regex("(?is)<style.*?</style>"), "")
            .replace(Regex("(?is)<script.*?</script>"), "")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|h1|h2|h3|h4|li|tr|blockquote)>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&nbsp;", " ")
        return fromPlainOrMarkdown(text.trim(), title, isMarkdown = false)
    }

    private fun stripInlineMarkdown(text: String): Pair<String, List<TextSpanRange>> {
        val sb = StringBuilder()
        val spans = mutableListOf<TextSpanRange>()
        var i = 0
        while (i < text.length) {
            if (text.startsWith("**", i)) {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    val start = sb.length
                    sb.append(text.substring(i + 2, end))
                    spans.add(TextSpanRange(start, sb.length, InlineStyle(bold = true)))
                    i = end + 2
                    continue
                }
            }
            sb.append(text[i])
            i++
        }
        return sb.toString() to spans
    }

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
