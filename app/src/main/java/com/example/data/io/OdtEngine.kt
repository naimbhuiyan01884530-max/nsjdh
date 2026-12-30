package com.example.data.io

import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.ParagraphKind
import com.example.data.model.WordDocument
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin offline OpenDocument Text (.odt) package writer.
 * Compatible with LibreOffice Writer, Microsoft Word, and Google Docs with zero extra dependencies.
 */
object OdtEngine {

    fun exportOdt(doc: WordDocument, out: OutputStream) {
        ZipOutputStream(out.buffered()).use { zip ->
            // ODF requires an uncompressed "mimetype" entry first.
            val mimeBytes = "application/vnd.oasis.opendocument.text".toByteArray(Charsets.US_ASCII)
            val crc = CRC32().apply { update(mimeBytes) }
            val mimeEntry = ZipEntry("mimetype").apply {
                method = ZipEntry.STORED
                size = mimeBytes.size.toLong()
                compressedSize = mimeBytes.size.toLong()
                this.crc = crc.value
            }
            zip.putNextEntry(mimeEntry)
            zip.write(mimeBytes)
            zip.closeEntry()

            writeTextEntry(zip, "META-INF/manifest.xml", buildManifest())
            writeTextEntry(zip, "meta.xml", buildMeta(doc))
            writeTextEntry(zip, "content.xml", buildContent(doc))
        }
    }

    private fun writeTextEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildManifest(): String = """<?xml version="1.0" encoding="UTF-8"?>
<manifest:manifest xmlns:manifest="urn:oasis:names:tc:opendocument:xmlns:manifest:1.0" manifest:version="1.2">
  <manifest:file-entry manifest:full-path="/" manifest:media-type="application/vnd.oasis.opendocument.text"/>
  <manifest:file-entry manifest:full-path="meta.xml" manifest:media-type="text/xml"/>
  <manifest:file-entry manifest:full-path="content.xml" manifest:media-type="text/xml"/>
</manifest:manifest>"""

    private fun buildMeta(doc: WordDocument): String {
        val m = doc.metadata
        return """<?xml version="1.0" encoding="UTF-8"?>
<office:document-meta xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:meta="urn:oasis:names:tc:opendocument:xmlns:meta:1.0" office:version="1.2">
  <office:meta>
    <dc:title>${xml(doc.title)}</dc:title>
    <dc:creator>${xml(m.author)}</dc:creator>
    <dc:subject>${xml(m.subject)}</dc:subject>
    <meta:keyword>${xml(m.keywords)}</meta:keyword>
  </office:meta>
</office:document-meta>"""
    }

    private fun buildContent(doc: WordDocument): String {
        val body = StringBuilder(4096)
        doc.blocks.forEach { block ->
            when (block) {
                is DocBlock.Paragraph -> {
                    val styleName = when {
                        block.pageBreakBefore -> "P_Break"
                        block.isRtl -> "P_Rtl"
                        block.align == DocAlign.CENTER -> "P_Center"
                        block.align == DocAlign.RIGHT -> "P_Right"
                        block.align == DocAlign.JUSTIFY -> "P_Justify"
                        else -> "P_Normal"
                    }
                    when (block.kind) {
                        ParagraphKind.TITLE, ParagraphKind.HEADING_1 ->
                            body.append("<text:h text:outline-level=\"1\" text:style-name=\"").append(styleName).append("\">")
                                .append(xml(block.text)).append("</text:h>\n")
                        ParagraphKind.HEADING_2 ->
                            body.append("<text:h text:outline-level=\"2\" text:style-name=\"").append(styleName).append("\">")
                                .append(xml(block.text)).append("</text:h>\n")
                        ParagraphKind.HEADING_3 ->
                            body.append("<text:h text:outline-level=\"3\" text:style-name=\"").append(styleName).append("\">")
                                .append(xml(block.text)).append("</text:h>\n")
                        else -> {
                            body.append("<text:p text:style-name=\"").append(styleName).append("\">")
                            appendParagraphRuns(body, block)
                            body.append("</text:p>\n")
                        }
                    }
                }

                is DocBlock.Table -> {
                    val cols = block.rows.maxOfOrNull { it.size } ?: 1
                    body.append("<table:table>\n")
                    repeat(cols) { body.append("<table:table-column/>\n") }
                    block.rows.forEachIndexed { rIdx, row ->
                        body.append("<table:table-row>\n")
                        for (c in 0 until cols) {
                            val cell = row.getOrNull(c)
                            val st = if (cell?.bold == true || (block.hasHeaderRow && rIdx == 0)) "T_Bold" else "T_Normal"
                            body.append("<table:table-cell><text:p text:style-name=\"").append(st).append("\">")
                                .append(xml(cell?.text.orEmpty())).append("</text:p></table:table-cell>\n")
                        }
                        body.append("</table:table-row>\n")
                    }
                    body.append("</table:table>\n")
                }

                is DocBlock.PageBreak, is DocBlock.SectionBreak ->
                    body.append("<text:p text:style-name=\"P_Break\"/>\n")

                is DocBlock.Divider ->
                    body.append("<text:p>────────────────────────────────</text:p>\n")

                is DocBlock.WordArt ->
                    body.append("<text:h text:outline-level=\"1\" text:style-name=\"P_Center\">").append(xml(block.text)).append("</text:h>\n")

                is DocBlock.Equation ->
                    body.append("<text:p text:style-name=\"P_Center\">").append(xml(block.formula))
                        .append(if (block.label.isNotBlank()) " (${xml(block.label)})" else "").append("</text:p>\n")

                is DocBlock.McqGroup -> {
                    body.append("<text:p><text:span text:style-name=\"T_Bold\">").append(xml(block.question)).append("</text:span></text:p>\n")
                    val labels = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ", "ঙ", "চ") else listOf("A", "B", "C", "D", "E", "F")
                    block.options.forEachIndexed { i, opt ->
                        body.append("<text:p>").append(labels.getOrElse(i) { "${i + 1}" }).append(") ").append(xml(opt)).append("</text:p>\n")
                    }
                }

                is DocBlock.FormField ->
                    body.append("<text:p>").append(xml(block.label)).append(": ").append(xml(block.value.ifBlank { "____________" })).append("</text:p>\n")

                is DocBlock.CoverPage -> {
                    body.append("<text:h text:outline-level=\"1\" text:style-name=\"P_Center\">").append(xml(block.title)).append("</text:h>\n")
                    if (block.subtitle.isNotBlank()) body.append("<text:p text:style-name=\"P_Center\">").append(xml(block.subtitle)).append("</text:p>\n")
                    if (block.author.isNotBlank()) body.append("<text:p text:style-name=\"P_Center\">").append(xml(block.author)).append("</text:p>\n")
                    body.append("<text:p text:style-name=\"P_Break\"/>\n")
                }

                is DocBlock.CrossRef ->
                    body.append("<text:p>").append(xml("${block.prefix} ${block.label}")).append("</text:p>\n")

                is DocBlock.Image ->
                    if (block.caption.isNotBlank()) body.append("<text:p text:style-name=\"P_Center\">").append(xml(block.caption)).append("</text:p>\n")

                is DocBlock.Chart -> body.append("<text:p>").append(xml("[Chart] ${block.title}")).append("</text:p>\n")
                is DocBlock.Diagram -> body.append("<text:p>").append(xml("[Diagram] ${block.title}")).append("</text:p>\n")
                is DocBlock.CodeBlockQr -> body.append("<text:p>").append(xml("[Code] ${block.payload}")).append("</text:p>\n")
                is DocBlock.TableOfContents -> body.append("<text:h text:outline-level=\"2\">").append(xml(block.title)).append("</text:h>\n")
                is DocBlock.ListOfFigures -> body.append("<text:h text:outline-level=\"2\">").append(xml(block.title)).append("</text:h>\n")
                is DocBlock.Bibliography -> body.append("<text:h text:outline-level=\"2\">").append(xml(block.title)).append("</text:h>\n")
                is DocBlock.IndexBlock -> body.append("<text:h text:outline-level=\"2\">").append(xml(block.title)).append("</text:h>\n")
            }
        }

        return """<?xml version="1.0" encoding="UTF-8"?>
<office:document-content
    xmlns:office="urn:oasis:names:tc:opendocument:xmlns:office:1.0"
    xmlns:style="urn:oasis:names:tc:opendocument:xmlns:style:1.0"
    xmlns:text="urn:oasis:names:tc:opendocument:xmlns:text:1.0"
    xmlns:table="urn:oasis:names:tc:opendocument:xmlns:table:1.0"
    xmlns:fo="urn:oasis:names:tc:opendocument:xmlns:xsl-fo-compatible:1.0"
    office:version="1.2">
  <office:automatic-styles>
    <style:style style:name="P_Normal" style:family="paragraph"/>
    <style:style style:name="P_Center" style:family="paragraph"><style:paragraph-properties fo:text-align="center"/></style:style>
    <style:style style:name="P_Right" style:family="paragraph"><style:paragraph-properties fo:text-align="end"/></style:style>
    <style:style style:name="P_Justify" style:family="paragraph"><style:paragraph-properties fo:text-align="justify"/></style:style>
    <style:style style:name="P_Rtl" style:family="paragraph"><style:paragraph-properties style:writing-mode="rl-tb" fo:text-align="end"/></style:style>
    <style:style style:name="P_Break" style:family="paragraph"><style:paragraph-properties fo:break-before="page"/></style:style>
    <style:style style:name="T_Normal" style:family="text"/>
    <style:style style:name="T_Bold" style:family="text"><style:text-properties fo:font-weight="bold"/></style:style>
    <style:style style:name="T_Italic" style:family="text"><style:text-properties fo:font-style="italic"/></style:style>
    <style:style style:name="T_Underline" style:family="text"><style:text-properties style:text-underline-style="solid"/></style:style>
    <style:style style:name="T_Strike" style:family="text"><style:text-properties style:text-line-through-style="solid"/></style:style>
    <style:style style:name="T_BI" style:family="text"><style:text-properties fo:font-weight="bold" fo:font-style="italic"/></style:style>
  </office:automatic-styles>
  <office:body>
    <office:text>
$body
    </office:text>
  </office:body>
</office:document-content>"""
    }

    private fun appendParagraphRuns(sb: StringBuilder, block: DocBlock.Paragraph) {
        val text = block.text
        if (text.isEmpty()) return
        if (block.spans.isEmpty()) {
            sb.append(xml(text))
            return
        }
        val pts = sortedSetOf(0, text.length).apply {
            block.spans.forEach { sp ->
                add(sp.start.coerceIn(0, text.length))
                add(sp.end.coerceIn(0, text.length))
            }
        }.toList()
        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            if (b <= a) continue
            val seg = xml(text.substring(a, b))
            val active = block.spans.filter { it.start <= a && it.end >= b }.map { it.style }
            val bold = active.any { it.bold }
            val italic = active.any { it.italic }
            val underline = active.any { it.underline }
            val strike = active.any { it.strikethrough || it.doubleStrike }
            val style = when {
                bold && italic -> "T_BI"
                bold -> "T_Bold"
                italic -> "T_Italic"
                underline -> "T_Underline"
                strike -> "T_Strike"
                else -> null
            }
            if (style != null) sb.append("<text:span text:style-name=\"").append(style).append("\">").append(seg).append("</text:span>")
            else sb.append(seg)
        }
    }

    private fun xml(s: String): String = buildString(s.length) {
        s.forEach { ch ->
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\t') append(ch)
            }
        }
    }
}
