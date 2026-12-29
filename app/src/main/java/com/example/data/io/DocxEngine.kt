package com.example.data.io

import android.content.Context
import android.util.Xml
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.PageMarginsPreset
import com.example.data.model.PageOrientation
import com.example.data.model.PageSetup
import com.example.data.model.PageSizePreset
import com.example.data.model.ParagraphKind
import com.example.data.model.TableCellData
import com.example.data.model.TableStylePreset
import com.example.data.model.TextSpanRange
import com.example.data.model.WordDocument
import com.example.data.util.ImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Lightweight, zero-dependency OpenXML (.docx) reader and writer built on java.util.zip and
 * Android XmlPullParser. Runs strictly on Dispatchers.IO for ANR-free heavy document processing.
 */
object DocxEngine {

    private data class MediaEntry(val relId: String, val zipName: String, val fileName: String, val ext: String)

    suspend fun exportDocx(context: Context, doc: WordDocument, out: OutputStream) =
        withContext(Dispatchers.IO) {
            val mediaEntries = mutableListOf<MediaEntry>()
            var mediaIdx = 1

            doc.blocks.filterIsInstance<DocBlock.Image>().forEach { img ->
                val f = ImageHelper.getMediaFile(context, img.fileName)
                if (f.exists()) {
                    val ext = f.extension.lowercase().takeIf { it in setOf("png", "jpg", "jpeg") } ?: "jpg"
                    mediaEntries.add(
                        MediaEntry(
                            relId = "rIdImg$mediaIdx",
                            zipName = "media/image$mediaIdx.$ext",
                            fileName = img.fileName,
                            ext = ext,
                        )
                    )
                    mediaIdx++
                }
            }
            val imageRelMap = mediaEntries.associate { it.fileName to it.relId }

            ZipOutputStream(out.buffered()).use { zip ->
                writeEntry(zip, "[Content_Types].xml", buildContentTypesXml(mediaEntries, doc.pageSetup))
                writeEntry(zip, "_rels/.rels", buildRootRelsXml())
                writeEntry(zip, "word/_rels/document.xml.rels", buildDocumentRelsXml(mediaEntries, doc.pageSetup))
                writeEntry(zip, "word/styles.xml", buildStylesXml())
                writeEntry(zip, "word/numbering.xml", buildNumberingXml())
                if (doc.pageSetup.headerText.isNotBlank()) {
                    writeEntry(zip, "word/header1.xml", buildHeaderFooterXml(doc.pageSetup.headerText))
                }
                if (doc.pageSetup.footerText.isNotBlank() || doc.pageSetup.showPageNumbers) {
                    val text = doc.pageSetup.footerText
                    writeEntry(zip, "word/footer1.xml", buildHeaderFooterXml(text, doc.pageSetup.showPageNumbers))
                }
                writeEntry(zip, "word/document.xml", buildDocumentXml(doc, imageRelMap))

                for (media in mediaEntries) {
                    val f = ImageHelper.getMediaFile(context, media.fileName)
                    if (f.exists()) {
                        zip.putNextEntry(ZipEntry("word/${media.zipName}"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }

    suspend fun importDocx(context: Context, input: InputStream, fallbackTitle: String): WordDocument =
        withContext(Dispatchers.IO) {
            var documentXmlBytes: ByteArray? = null
            val relsMap = mutableMapOf<String, String>()
            val mediaBytesMap = mutableMapOf<String, ByteArray>()

            ZipInputStream(input.buffered()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val name = entry.name.replace('\\', '/')
                        when {
                            name == "word/document.xml" -> documentXmlBytes = zip.readBytes()
                            name == "word/_rels/document.xml.rels" -> {
                                parseRels(zip.readBytes(), relsMap)
                            }
                            name.startsWith("word/media/") -> {
                                mediaBytesMap[name.removePrefix("word/")] = zip.readBytes()
                            }
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val savedMediaFiles = mutableMapOf<String, String>()
            for ((relTarget, bytes) in mediaBytesMap) {
                val ext = relTarget.substringAfterLast('.', "png")
                savedMediaFiles[relTarget] = ImageHelper.saveRawMediaBytes(context, bytes, ext)
            }

            val xmlBytes = documentXmlBytes
            val parsed = if (xmlBytes != null) {
                parseDocumentXml(xmlBytes, relsMap, savedMediaFiles)
            } else {
                listOf(DocBlock.Paragraph())
            }

            WordDocument(
                title = fallbackTitle.removeSuffix(".docx").ifBlank { "Imported" },
                blocks = parsed.ifEmpty { listOf(DocBlock.Paragraph()) },
            )
        }

    private fun writeEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildContentTypesXml(media: List<MediaEntry>, setup: PageSetup): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        if (media.any { it.ext == "png" }) append("""<Default Extension="png" ContentType="image/png"/>""")
        if (media.any { it.ext == "jpg" || it.ext == "jpeg" }) {
            append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
            append("""<Default Extension="jpeg" ContentType="image/jpeg"/>""")
        }
        append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
        append("""<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""")
        append("""<Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/>""")
        if (setup.headerText.isNotBlank()) {
            append("""<Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>""")
        }
        if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
            append("""<Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private fun buildDocumentRelsXml(media: List<MediaEntry>, setup: PageSetup): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""<Relationship Id="rIdNum" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/>""")
        if (setup.headerText.isNotBlank()) {
            append("""<Relationship Id="rIdHdr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>""")
        }
        if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
            append("""<Relationship Id="rIdFtr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>""")
        }
        for (m in media) {
            append("""<Relationship Id="${m.relId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="${m.zipName}"/>""")
        }
        append("""</Relationships>""")
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>
  <w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:rPr><w:b/><w:sz w:val="48"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Subtitle"><w:name w:val="Subtitle"/><w:rPr><w:color w:val="5A6472"/><w:sz w:val="32"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:rPr><w:b/><w:sz w:val="40"/><w:color w:val="2B579A"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:rPr><w:b/><w:sz w:val="34"/><w:color w:val="2B579A"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:rPr><w:b/><w:sz w:val="30"/></w:rPr></w:style>
  <w:style w:type="paragraph" w:styleId="Quote"><w:name w:val="Quote"/><w:rPr><w:i/><w:color w:val="4A5568"/></w:rPr></w:style>
</w:styles>"""

    private fun buildNumberingXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:abstractNum w:abstractNumId="1">
    <w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="bullet"/><w:lvlText w:val="•"/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="540" w:hanging="260"/></w:pPr></w:lvl>
  </w:abstractNum>
  <w:abstractNum w:abstractNumId="2">
    <w:lvl w:ilvl="0"><w:start w:val="1"/><w:numFmt w:val="decimal"/><w:lvlText w:val="%1."/><w:lvlJc w:val="left"/><w:pPr><w:ind w:left="540" w:hanging="260"/></w:pPr></w:lvl>
  </w:abstractNum>
  <w:num w:numId="1"><w:abstractNumId w:val="1"/></w:num>
  <w:num w:numId="2"><w:abstractNumId w:val="2"/></w:num>
</w:numbering>"""

    private fun buildHeaderFooterXml(text: String, addPageNum: Boolean = false): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:ftr xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""")
        append("""<w:p><w:pPr><w:jc w:val="center"/></w:pPr>""")
        if (text.isNotBlank()) {
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:t xml:space="preserve">${esc(text)}${if (addPageNum) "  —  " else ""}</w:t></w:r>""")
        }
        if (addPageNum) {
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:fldChar w:fldCharType="begin"/></w:r>""")
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:instrText xml:space="preserve"> PAGE </w:instrText></w:r>""")
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:fldChar w:fldCharType="end"/></w:r>""")
        }
        append("""</w:p></w:ftr>""")
    }

    private fun buildDocumentXml(doc: WordDocument, imageRelMap: Map<String, String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """)
        append("""xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """)
        append("""xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """)
        append("""xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """)
        append("""xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
        append("<w:body>")

        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> appendParagraphXml(this, block)
                is DocBlock.Table -> appendTableXml(this, block)
                is DocBlock.Image -> {
                    val relId = imageRelMap[block.fileName]
                    if (relId != null) appendImageXml(this, block, relId)
                }
                is DocBlock.Divider -> {
                    val borderVal = if (block.style == DividerStyle.DASHED) "dashed" else "single"
                    val sz = if (block.style == DividerStyle.THICK) "18" else "6"
                    append("""<w:p><w:pPr><w:pBdr><w:bottom w:val="$borderVal" w:sz="$sz" w:space="1" w:color="9AA5B4"/></w:pBdr></w:pPr></w:p>""")
                }
                is DocBlock.PageBreak -> {
                    append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                }
                is DocBlock.CoverPage -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.title, kind = ParagraphKind.TITLE, align = DocAlign.CENTER))
                    if (block.subtitle.isNotBlank()) appendParagraphXml(this, DocBlock.Paragraph(text = block.subtitle, kind = ParagraphKind.SUBTITLE, align = DocAlign.CENTER))
                    if (block.author.isNotBlank()) appendParagraphXml(this, DocBlock.Paragraph(text = block.author, align = DocAlign.CENTER))
                    if (block.dateText.isNotBlank()) appendParagraphXml(this, DocBlock.Paragraph(text = block.dateText, align = DocAlign.CENTER))
                }
                is DocBlock.Equation -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.formula + if (block.label.isNotBlank()) "   ${block.label}" else "", align = DocAlign.CENTER))
                }
                is DocBlock.Chart -> {
                    val vals = block.series.firstOrNull()?.values ?: emptyList()
                    val summary = block.labels.zip(vals).joinToString(", ") { "${it.first}: ${it.second}" }
                    appendParagraphXml(this, DocBlock.Paragraph(text = "[Chart: ${block.title}] $summary", kind = ParagraphKind.CALLOUT))
                }
                is DocBlock.Diagram -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = "[${block.diagramType.label}: ${block.title}] ${block.nodes.joinToString(" → ")}", kind = ParagraphKind.CALLOUT))
                }
                is DocBlock.CodeBlockQr -> {
                    val tag = if (block.isQr) "QR" else "Barcode"
                    appendParagraphXml(this, DocBlock.Paragraph(text = "[$tag] ${block.payload}" + if (block.caption.isNotBlank()) " — ${block.caption}" else ""))
                }
                is DocBlock.TableOfContents -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.title, kind = ParagraphKind.HEADING_2))
                    doc.blocks.filterIsInstance<DocBlock.Paragraph>()
                        .filter { it.text.isNotBlank() && it.kind in setOf(ParagraphKind.TITLE, ParagraphKind.HEADING_1, ParagraphKind.HEADING_2, ParagraphKind.HEADING_3) }
                        .forEach { appendParagraphXml(this, DocBlock.Paragraph(text = "• ${it.text}")) }
                }
                is DocBlock.ListOfFigures -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.title, kind = ParagraphKind.HEADING_2))
                }
                is DocBlock.Bibliography -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = "${block.title} (${block.style.label})", kind = ParagraphKind.HEADING_2))
                }
            }
        }

        // Section properties (page size, orientation, margins, header/footer refs)
        val setup = doc.pageSetup
        val wPt = if (setup.orientation == PageOrientation.LANDSCAPE) setup.pageSize.heightPt else setup.pageSize.widthPt
        val hPt = if (setup.orientation == PageOrientation.LANDSCAPE) setup.pageSize.widthPt else setup.pageSize.heightPt
        val mTwips = (setup.margins.pt * 20f).toInt()
        append("<w:sectPr>")
        if (setup.headerText.isNotBlank()) {
            append("""<w:headerReference w:type="default" r:id="rIdHdr1"/>""")
        }
        if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
            append("""<w:footerReference w:type="default" r:id="rIdFtr1"/>""")
        }
        val orientAttr = if (setup.orientation == PageOrientation.LANDSCAPE) """ w:orient="landscape"""" else ""
        append("""<w:pgSz w:w="${wPt * 20}" w:h="${hPt * 20}"$orientAttr/>""")
        append("""<w:pgMar w:top="$mTwips" w:right="$mTwips" w:bottom="$mTwips" w:left="$mTwips" w:header="560" w:footer="560" w:gutter="0"/>""")
        append("</w:sectPr>")

        append("</w:body></w:document>")
    }

    private fun appendParagraphXml(sb: StringBuilder, p: DocBlock.Paragraph) {
        sb.append("<w:p><w:pPr>")
        val styleId = when (p.kind) {
            ParagraphKind.TITLE -> "Title"
            ParagraphKind.SUBTITLE -> "Subtitle"
            ParagraphKind.HEADING_1 -> "Heading1"
            ParagraphKind.HEADING_2 -> "Heading2"
            ParagraphKind.HEADING_3 -> "Heading3"
            ParagraphKind.QUOTE -> "Quote"
            else -> null
        }
        if (styleId != null) sb.append("""<w:pStyle w:val="$styleId"/>""")

        when (p.listType) {
            ListType.BULLET -> sb.append("""<w:numPr><w:ilvl w:val="${p.indentLevel}"/><w:numId w:val="1"/></w:numPr>""")
            ListType.NUMBERED -> sb.append("""<w:numPr><w:ilvl w:val="${p.indentLevel}"/><w:numId w:val="2"/></w:numPr>""")
            else -> if (p.indentLevel > 0) {
                sb.append("""<w:ind w:left="${p.indentLevel * 480}"/>""")
            }
        }

        val jc = when (p.align) {
            DocAlign.CENTER -> "center"
            DocAlign.RIGHT -> "right"
            DocAlign.JUSTIFY -> "both"
            DocAlign.LEFT -> "left"
        }
        sb.append("""<w:jc w:val="$jc"/>""")
        val lineVal = (p.lineSpacingMultiplier * 240f).toInt()
        sb.append("""<w:spacing w:after="${(p.spaceAfterDp * 20).toInt()}" w:line="$lineVal" w:lineRule="auto"/>""")
        if (p.shadingColorArgb != null) {
            sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="${hexRgb(p.shadingColorArgb)}"/>""")
        }
        sb.append("</w:pPr>")

        if (p.listType == ListType.CHECKLIST) {
            val marker = if (p.isChecked) "☑ " else "☐ "
            sb.append("""<w:r><w:t xml:space="preserve">$marker</w:t></w:r>""")
        }

        val text = p.text
        if (text.isNotEmpty()) {
            val boundaries = sortedSetOf(0, text.length)
            for (s in p.spans) {
                boundaries.add(s.start.coerceIn(0, text.length))
                boundaries.add(s.end.coerceIn(0, text.length))
            }
            val pts = boundaries.toList()
            for (i in 0 until pts.size - 1) {
                val a = pts[i]
                val b = pts[i + 1]
                if (b <= a) continue
                val segment = text.substring(a, b)
                val merged = mergeStyles(p.spans.filter { it.start <= a && it.end >= b }.map { it.style })
                appendRunXml(sb, segment, merged, p.defaultFontFamily, p.defaultFontSizeSp)
            }
        }
        sb.append("</w:p>")
    }

    private fun appendRunXml(
        sb: StringBuilder,
        segment: String,
        style: InlineStyle,
        defaultFont: String,
        defaultSizeSp: Float,
    ) {
        val parts = segment.split('\n')
        parts.forEachIndexed { idx, line ->
            if (idx > 0) sb.append("<w:r><w:br/></w:r>")
            if (line.isNotEmpty()) {
                sb.append("<w:r><w:rPr>")
                val ff = style.fontFamily ?: defaultFont
                sb.append("""<w:rFonts w:ascii="${esc(ff)}" w:hAnsi="${esc(ff)}"/>""")
                if (style.bold) sb.append("<w:b/>")
                if (style.italic) sb.append("<w:i/>")
                if (style.underline) sb.append("""<w:u w:val="single"/>""")
                if (style.strikethrough) sb.append("<w:strike/>")
                if (style.superscript) sb.append("""<w:vertAlign w:val="superscript"/>""")
                else if (style.subscript) sb.append("""<w:vertAlign w:val="subscript"/>""")
                val sz = ((style.fontSizeSp ?: defaultSizeSp) * 2f).toInt().coerceIn(16, 144)
                sb.append("""<w:sz w:val="$sz"/><w:szCs w:val="$sz"/>""")
                if (style.colorArgb != null) sb.append("""<w:color w:val="${hexRgb(style.colorArgb)}"/>""")
                if (style.highlightArgb != null && (style.highlightArgb ushr 24) > 0) {
                    sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="${hexRgb(style.highlightArgb)}"/>""")
                }
                sb.append("</w:rPr>")
                sb.append("""<w:t xml:space="preserve">${esc(line)}</w:t></w:r>""")
            }
        }
    }

    private fun appendTableXml(sb: StringBuilder, tbl: DocBlock.Table) {
        sb.append("""<w:tbl><w:tblPr><w:tblW w:w="5000" w:type="pct"/><w:tblBorders>""")
        val color = if (tbl.stylePreset == TableStylePreset.MINIMAL) "D1D5DB" else "9AA5B4"
        for (edge in listOf("top", "left", "bottom", "right", "insideH", "insideV")) {
            val v = if (tbl.stylePreset == TableStylePreset.MINIMAL && (edge == "left" || edge == "right" || edge == "insideV")) "none" else "single"
            sb.append("""<w:$edge w:val="$v" w:sz="4" w:space="0" w:color="$color"/>""")
        }
        sb.append("</w:tblBorders></w:tblPr>")

        tbl.rows.forEachIndexed { rIdx, row ->
            sb.append("<w:tr>")
            val isHdr = tbl.hasHeaderRow && rIdx == 0
            for (cell in row) {
                sb.append("<w:tc><w:tcPr>")
                if (isHdr && tbl.stylePreset == TableStylePreset.BLUE_HEADER) {
                    sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="2B579A"/>""")
                } else if (tbl.stylePreset == TableStylePreset.STRIPED && rIdx % 2 == 1) {
                    sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="EEF2F7"/>""")
                }
                sb.append("</w:tcPr><w:p><w:pPr>")
                val jc = when (cell.align) {
                    DocAlign.CENTER -> "center"
                    DocAlign.RIGHT -> "right"
                    DocAlign.JUSTIFY -> "both"
                    DocAlign.LEFT -> "left"
                }
                sb.append("""<w:jc w:val="$jc"/></w:pPr>""")
                sb.append("<w:r><w:rPr>")
                if (cell.bold || isHdr) sb.append("<w:b/>")
                if (isHdr && tbl.stylePreset == TableStylePreset.BLUE_HEADER) {
                    sb.append("""<w:color w:val="FFFFFF"/>""")
                }
                sb.append("""</w:rPr><w:t xml:space="preserve">${esc(cell.text)}</w:t></w:r></w:p></w:tc>""")
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
    }

    private fun appendImageXml(sb: StringBuilder, img: DocBlock.Image, relId: String) {
        val cx = (img.widthFraction * 5200000f).toLong().coerceAtLeast(1500000L)
        val cy = (cx * 0.62f).toLong()
        val idNum = (img.id.hashCode() and 0x7FFF) + 1
        sb.append("""<w:p><w:pPr><w:jc w:val="${if (img.align == DocAlign.LEFT) "left" else if (img.align == DocAlign.RIGHT) "right" else "center"}"/></w:pPr>""")
        sb.append("""<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0">""")
        sb.append("""<wp:extent cx="$cx" cy="$cy"/><wp:docPr id="$idNum" name="Picture $idNum"/>""")
        sb.append("""<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
        sb.append("""<pic:pic><pic:nvPicPr><pic:cNvPr id="$idNum" name="Image $idNum"/><pic:cNvPicPr/></pic:nvPicPr>""")
        sb.append("""<pic:blipFill><a:blip r:embed="$relId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""")
        sb.append("""<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr>""")
        sb.append("""</pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>""")
        if (img.caption.isNotBlank()) {
            sb.append("""<w:p><w:pPr><w:jc w:val="center"/></w:pPr><w:r><w:rPr><w:i/><w:color w:val="5A6472"/><w:sz w:val="20"/></w:rPr><w:t>${esc(img.caption)}</w:t></w:r></w:p>""")
        }
    }

    private fun parseRels(bytes: ByteArray, out: MutableMap<String, String>) {
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(bytes.inputStream(), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.endsWith("Relationship")) {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")?.trimStart('/')
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        out[id] = target.removePrefix("word/")
                    }
                }
                event = parser.next()
            }
        }
    }

    private fun parseDocumentXml(
        bytes: ByteArray,
        relsMap: Map<String, String>,
        savedMediaFiles: Map<String, String>,
    ): List<DocBlock> {
        val blocks = mutableListOf<DocBlock>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(bytes.inputStream(), "UTF-8")

        var inParagraph = false
        var inTable = false
        var inCell = false
        var inRunProps = false
        var inText = false

        val pText = StringBuilder()
        val pSpans = mutableListOf<TextSpanRange>()
        var pKind = ParagraphKind.NORMAL
        var pAlign = DocAlign.LEFT
        var pList = ListType.NONE
        var pIndent = 0
        var runBold = false
        var runItalic = false
        var runUnderline = false
        var runStrike = false
        var runColor: Int? = null
        var runSizeSp: Float? = null

        val tableRows = mutableListOf<MutableList<TableCellData>>()
        var currentRow = mutableListOf<TableCellData>()
        val cellText = StringBuilder()
        var cellBold = false

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localName(parser.name)
                    when (tag) {
                        "tbl" -> {
                            inTable = true
                            tableRows.clear()
                        }
                        "tr" -> if (inTable) currentRow = mutableListOf()
                        "tc" -> if (inTable) {
                            inCell = true
                            cellText.clear()
                            cellBold = false
                        }
                        "p" -> if (!inTable) {
                            inParagraph = true
                            pText.clear()
                            pSpans.clear()
                            pKind = ParagraphKind.NORMAL
                            pAlign = DocAlign.LEFT
                            pList = ListType.NONE
                            pIndent = 0
                        } else if (inCell && cellText.isNotEmpty()) {
                            cellText.append('\n')
                        }
                        "pStyle" -> if (inParagraph) {
                            val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val") ?: ""
                            pKind = when {
                                v.equals("Title", true) -> ParagraphKind.TITLE
                                v.equals("Subtitle", true) -> ParagraphKind.SUBTITLE
                                v.contains("Heading1", true) || v.equals("heading 1", true) -> ParagraphKind.HEADING_1
                                v.contains("Heading2", true) || v.equals("heading 2", true) -> ParagraphKind.HEADING_2
                                v.contains("Heading3", true) || v.equals("heading 3", true) -> ParagraphKind.HEADING_3
                                v.contains("Quote", true) -> ParagraphKind.QUOTE
                                else -> ParagraphKind.NORMAL
                            }
                        }
                        "jc" -> if (inParagraph) {
                            val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val") ?: ""
                            pAlign = when (v.lowercase()) {
                                "center" -> DocAlign.CENTER
                                "right", "end" -> DocAlign.RIGHT
                                "both", "distribute" -> DocAlign.JUSTIFY
                                else -> DocAlign.LEFT
                            }
                        }
                        "numId" -> if (inParagraph) {
                            val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val") ?: "1"
                            pList = if (v == "2") ListType.NUMBERED else ListType.BULLET
                        }
                        "ilvl" -> if (inParagraph) {
                            pIndent = (parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val"))?.toIntOrNull()?.coerceIn(0, 5) ?: 0
                        }
                        "rPr" -> {
                            inRunProps = true
                            runBold = false
                            runItalic = false
                            runUnderline = false
                            runStrike = false
                            runColor = null
                            runSizeSp = null
                        }
                        "b" -> if (inRunProps) {
                            val v = parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val")
                            runBold = v != "0" && v != "false"
                            if (inCell && runBold) cellBold = true
                        }
                        "i" -> if (inRunProps) runItalic = true
                        "u" -> if (inRunProps) runUnderline = true
                        "strike" -> if (inRunProps) runStrike = true
                        "color" -> if (inRunProps) {
                            val hex = (parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val"))?.removePrefix("#")
                            if (hex != null && hex.length == 6 && !hex.equals("auto", true)) {
                                runColor = runCatching { (0xFF000000.toInt() or hex.toInt(16)) }.getOrNull()
                            }
                        }
                        "sz" -> if (inRunProps) {
                            val halfPts = (parser.getAttributeValue(null, "w:val") ?: parser.getAttributeValue(null, "val"))?.toFloatOrNull()
                            if (halfPts != null && halfPts > 0f) runSizeSp = (halfPts / 2f).coerceIn(8f, 72f)
                        }
                        "t" -> inText = true
                        "br" -> {
                            val brType = parser.getAttributeValue(null, "w:type") ?: parser.getAttributeValue(null, "type")
                            if (brType == "page" && !inTable) {
                                blocks.add(DocBlock.PageBreak())
                            } else if (inCell) {
                                cellText.append('\n')
                            } else if (inParagraph) {
                                pText.append('\n')
                            }
                        }
                        "blip" -> if (!inTable) {
                            val rId = parser.getAttributeValue(null, "r:embed") ?: parser.getAttributeValue(null, "embed")
                            val target = rId?.let { relsMap[it] }
                            val localFile = target?.let { savedMediaFiles[it] }
                            if (localFile != null) {
                                blocks.add(DocBlock.Image(fileName = localFile))
                            }
                        }
                    }
                }

                XmlPullParser.TEXT -> if (inText) {
                    val txt = parser.text ?: ""
                    if (txt.isNotEmpty()) {
                        if (inCell) {
                            cellText.append(txt)
                        } else if (inParagraph) {
                            val start = pText.length
                            pText.append(txt)
                            val st = InlineStyle(
                                bold = runBold,
                                italic = runItalic,
                                underline = runUnderline,
                                strikethrough = runStrike,
                                colorArgb = runColor,
                                fontSizeSp = runSizeSp,
                            )
                            if (!st.isEmpty()) {
                                pSpans.add(TextSpanRange(start, pText.length, st))
                            }
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    val tag = localName(parser.name)
                    when (tag) {
                        "t" -> inText = false
                        "rPr" -> inRunProps = false
                        "tc" -> if (inTable && inCell) {
                            inCell = false
                            currentRow.add(TableCellData(text = cellText.toString().trim(), bold = cellBold))
                        }
                        "tr" -> if (inTable) {
                            if (currentRow.isNotEmpty()) tableRows.add(currentRow)
                        }
                        "tbl" -> if (inTable) {
                            inTable = false
                            if (tableRows.isNotEmpty()) {
                                blocks.add(DocBlock.Table(rows = tableRows.map { it.toList() }))
                            }
                        }
                        "p" -> if (inParagraph) {
                            inParagraph = false
                            val str = pText.toString()
                            blocks.add(
                                DocBlock.Paragraph(
                                    id = UUID.randomUUID().toString(),
                                    text = str,
                                    spans = pSpans.toList(),
                                    kind = pKind,
                                    align = pAlign,
                                    listType = pList,
                                    indentLevel = pIndent,
                                    defaultFontSizeSp = pKind.defaultSizeSp,
                                )
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return blocks
    }

    private fun localName(raw: String): String = raw.substringAfter(':')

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

    private fun hexRgb(argb: Int): String = String.format("%06X", 0xFFFFFF and argb)

    private fun esc(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }
}
