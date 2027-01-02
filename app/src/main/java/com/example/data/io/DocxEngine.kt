package com.example.data.io

import android.content.Context
import android.util.Xml
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.DocumentMetadata
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.PageOrientation
import com.example.data.model.PageSetup
import com.example.data.model.PageSizePreset
import com.example.data.model.ParagraphKind
import com.example.data.model.TableBorderStyle
import com.example.data.model.TableCellData
import com.example.data.model.TableStylePreset
import com.example.data.model.TextSpanRange
import com.example.data.model.WordDocument
import com.example.data.util.ImageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Streaming, zero-dependency OpenXML (.docx) reader and writer.
 * Streams media straight to disk and parses XML from a temp file so even
 * 50–300 MB Word documents import/export cleanly without RAM spikes.
 */
object DocxEngine {

    private data class MediaEntry(val relId: String, val zipName: String, val fileName: String, val ext: String)
    private data class ParsedSectionSetup(
        val widthPt: Int? = null,
        val heightPt: Int? = null,
        val orientation: PageOrientation = PageOrientation.PORTRAIT,
        val mTop: Float? = null,
        val mBottom: Float? = null,
        val mLeft: Float? = null,
        val mRight: Float? = null,
        val mirrorMargins: Boolean = false,
    )

    private const val BUF_SIZE = 64 * 1024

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
            val setup = doc.pageSetup
            val hasEvenHdr = setup.differentOddEvenHeaders && setup.evenHeaderText.isNotBlank()
            val hasEvenFtr = setup.differentOddEvenHeaders && setup.evenFooterText.isNotBlank()

            ZipOutputStream(out.buffered(BUF_SIZE)).use { zip ->
                writeEntry(zip, "[Content_Types].xml", buildContentTypesXml(mediaEntries, setup, hasEvenHdr, hasEvenFtr))
                writeEntry(zip, "_rels/.rels", buildRootRelsXml())
                writeEntry(zip, "docProps/core.xml", buildCorePropsXml(doc))
                writeEntry(zip, "word/_rels/document.xml.rels", buildDocumentRelsXml(mediaEntries, setup, hasEvenHdr, hasEvenFtr))
                writeEntry(zip, "word/styles.xml", buildStylesXml())
                writeEntry(zip, "word/numbering.xml", buildNumberingXml())
                if (setup.headerText.isNotBlank()) {
                    writeEntry(zip, "word/header1.xml", buildHeaderFooterXml(isHeader = true, text = setup.headerText))
                }
                if (hasEvenHdr) {
                    writeEntry(zip, "word/header2.xml", buildHeaderFooterXml(isHeader = true, text = setup.evenHeaderText))
                }
                if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
                    writeEntry(zip, "word/footer1.xml", buildHeaderFooterXml(isHeader = false, text = setup.footerText, addPageNum = setup.showPageNumbers))
                }
                if (hasEvenFtr) {
                    writeEntry(zip, "word/footer2.xml", buildHeaderFooterXml(isHeader = false, text = setup.evenFooterText, addPageNum = setup.showPageNumbers))
                }
                writeEntry(zip, "word/document.xml", buildDocumentXml(doc, imageRelMap, hasEvenHdr, hasEvenFtr))

                val buf = ByteArray(BUF_SIZE)
                for (media in mediaEntries) {
                    val f = ImageHelper.getMediaFile(context, media.fileName)
                    if (f.exists()) {
                        zip.putNextEntry(ZipEntry("word/${media.zipName}"))
                        f.inputStream().buffered(BUF_SIZE).use { inp ->
                            while (true) {
                                val n = inp.read(buf); if (n <= 0) break; zip.write(buf, 0, n)
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }
        }

    suspend fun importDocx(
        context: Context,
        input: InputStream,
        fallbackTitle: String,
        onProgress: ((Float) -> Unit)? = null,
    ): WordDocument =
        withContext(Dispatchers.IO) {
            val tmpDocXml = File(context.cacheDir, "docx_doc_${UUID.randomUUID().toString().take(8)}.xml")
            val relsMap = mutableMapOf<String, String>()
            val savedMediaFiles = mutableMapOf<String, String>()
            var headerText = ""
            var footerText = ""
            var metadata = DocumentMetadata()
            var coreTitle: String? = null
            var hasDocXml = false
            val buf = ByteArray(BUF_SIZE)

            try {
                onProgress?.invoke(0.08f)
                ZipInputStream(input.buffered(BUF_SIZE)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        kotlinx.coroutines.yield()
                        if (!entry.isDirectory) {
                            val name = entry.name.replace('\\', '/')
                            when {
                                name == "word/document.xml" -> {
                                    tmpDocXml.outputStream().buffered(BUF_SIZE).use { out ->
                                        while (true) {
                                            val n = zip.read(buf); if (n <= 0) break; out.write(buf, 0, n)
                                        }
                                    }
                                    hasDocXml = true
                                }
                                name == "word/_rels/document.xml.rels" -> {
                                    parseRels(zip.readBytes(), relsMap)
                                }
                                name == "docProps/core.xml" -> {
                                    val (t, m) = parseCoreProps(zip.readBytes())
                                    coreTitle = t
                                    metadata = m
                                }
                                name == "word/header1.xml" -> headerText = extractPlainTextFromXml(zip.readBytes())
                                name == "word/footer1.xml" -> footerText = extractPlainTextFromXml(zip.readBytes())
                                name.startsWith("word/media/") -> {
                                    // Stream embedded image straight to disk — zero RAM spike!
                                    val relTarget = name.removePrefix("word/")
                                    val ext = relTarget.substringAfterLast('.', "png")
                                    savedMediaFiles[relTarget] = ImageHelper.saveMediaStream(context, zip, ext)
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
                onProgress?.invoke(0.35f)

                val (parsedBlocks, sect) = if (hasDocXml && tmpDocXml.exists()) {
                    parseDocumentXmlStream(tmpDocXml, relsMap, savedMediaFiles, onProgress)
                } else {
                    listOf<DocBlock>(DocBlock.Paragraph()) to ParsedSectionSetup()
                }
                onProgress?.invoke(1f)

                val setup = buildPageSetupFromSection(sect, headerText, footerText)
                val cleanFallback = fallbackTitle.removeSuffix(".docx").ifBlank { "Imported" }
                WordDocument(
                    title = coreTitle?.takeIf { it.isNotBlank() } ?: cleanFallback,
                    blocks = parsedBlocks.ifEmpty { listOf(DocBlock.Paragraph()) },
                    pageSetup = setup,
                    metadata = metadata,
                )
            } finally {
                tmpDocXml.delete()
            }
        }

    private fun buildPageSetupFromSection(sect: ParsedSectionSetup, header: String, footer: String): PageSetup {
        val base = PageSetup(headerText = header, footerText = footer, mirrorMargins = sect.mirrorMargins)
        val w = sect.widthPt ?: return base
        val h = sect.heightPt ?: return base
        val matched = PageSizePreset.entries.firstOrNull {
            (kotlin.math.abs(it.widthPt - w) < 12 && kotlin.math.abs(it.heightPt - h) < 12) ||
                (kotlin.math.abs(it.widthPt - h) < 12 && kotlin.math.abs(it.heightPt - w) < 12)
        }
        val useCustomM = sect.mTop != null || sect.mBottom != null || sect.mLeft != null || sect.mRight != null
        return base.copy(
            pageSize = matched ?: PageSizePreset.A4,
            useCustomSize = matched == null,
            customWidthPt = if (sect.orientation == PageOrientation.LANDSCAPE) h else w,
            customHeightPt = if (sect.orientation == PageOrientation.LANDSCAPE) w else h,
            orientation = sect.orientation,
            useCustomMargins = useCustomM,
            marginTopPt = sect.mTop?.coerceIn(14f, 144f) ?: 54f,
            marginBottomPt = sect.mBottom?.coerceIn(14f, 144f) ?: 54f,
            marginLeftPt = sect.mLeft?.coerceIn(14f, 144f) ?: 54f,
            marginRightPt = sect.mRight?.coerceIn(14f, 144f) ?: 54f,
        )
    }

    private fun writeEntry(zip: ZipOutputStream, path: String, content: String) {
        zip.putNextEntry(ZipEntry(path))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildCorePropsXml(doc: WordDocument): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/">
  <dc:title>${esc(doc.title)}</dc:title>
  <dc:creator>${esc(doc.metadata.author)}</dc:creator>
  <dc:subject>${esc(doc.metadata.subject)}</dc:subject>
  <cp:keywords>${esc(doc.metadata.keywords)}</cp:keywords>
  <cp:category>${esc(doc.metadata.category)}</cp:category>
</cp:coreProperties>"""

    private fun buildContentTypesXml(media: List<MediaEntry>, setup: PageSetup, hasEvenHdr: Boolean, hasEvenFtr: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        if (media.any { it.ext == "png" }) append("""<Default Extension="png" ContentType="image/png"/>""")
        if (media.any { it.ext == "jpg" || it.ext == "jpeg" }) {
            append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
            append("""<Default Extension="jpeg" ContentType="image/jpeg"/>""")
        }
        append("""<Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>""")
        append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
        append("""<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""")
        append("""<Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/>""")
        if (setup.headerText.isNotBlank()) {
            append("""<Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>""")
        }
        if (hasEvenHdr) {
            append("""<Override PartName="/word/header2.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>""")
        }
        if (setup.footerText.isNotBlank() || setup.showPageNumbers) {
            append("""<Override PartName="/word/footer1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""")
        }
        if (hasEvenFtr) {
            append("""<Override PartName="/word/footer2.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.footer+xml"/>""")
        }
        append("""</Types>""")
    }

    private fun buildRootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
  <Relationship Id="rIdCore" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
</Relationships>"""

    private fun buildDocumentRelsXml(media: List<MediaEntry>, setup: PageSetup, hasEvenHdr: Boolean, hasEvenFtr: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""<Relationship Id="rIdNum" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering" Target="numbering.xml"/>""")
        if (setup.headerText.isNotBlank()) append("""<Relationship Id="rIdHdr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>""")
        if (hasEvenHdr) append("""<Relationship Id="rIdHdr2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header2.xml"/>""")
        if (setup.footerText.isNotBlank() || setup.showPageNumbers) append("""<Relationship Id="rIdFtr1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer1.xml"/>""")
        if (hasEvenFtr) append("""<Relationship Id="rIdFtr2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/footer" Target="footer2.xml"/>""")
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

    private fun buildHeaderFooterXml(isHeader: Boolean, text: String, addPageNum: Boolean = false): String = buildString {
        val tag = if (isHeader) "w:hdr" else "w:ftr"
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<$tag xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""")
        append("""<w:p><w:pPr><w:jc w:val="center"/></w:pPr>""")
        if (text.isNotBlank()) {
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:t xml:space="preserve">${esc(text)}${if (addPageNum) "  —  " else ""}</w:t></w:r>""")
        }
        if (addPageNum) {
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:fldChar w:fldCharType="begin"/></w:r>""")
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:instrText xml:space="preserve"> PAGE </w:instrText></w:r>""")
            append("""<w:r><w:rPr><w:color w:val="6B7280"/><w:sz w:val="18"/></w:rPr><w:fldChar w:fldCharType="end"/></w:r>""")
        }
        append("""</w:p></$tag>""")
    }

    private fun buildDocumentXml(doc: WordDocument, imageRelMap: Map<String, String>, hasEvenHdr: Boolean, hasEvenFtr: Boolean): String = buildString {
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
                is DocBlock.PageBreak, is DocBlock.SectionBreak -> {
                    append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                }
                is DocBlock.CoverPage -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.title, kind = ParagraphKind.TITLE, align = DocAlign.CENTER))
                    if (block.subtitle.isNotBlank()) appendParagraphXml(this, DocBlock.Paragraph(text = block.subtitle, kind = ParagraphKind.SUBTITLE, align = DocAlign.CENTER))
                    if (block.author.isNotBlank()) appendParagraphXml(this, DocBlock.Paragraph(text = block.author, align = DocAlign.CENTER))
                    if (block.dateText.isNotBlank()) appendParagraphXml(this, DocBlock.Paragraph(text = block.dateText, align = DocAlign.CENTER))
                }
                is DocBlock.WordArt -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.text, kind = ParagraphKind.TITLE, align = DocAlign.CENTER, defaultFontSizeSp = block.fontSizeSp))
                }
                is DocBlock.FormField -> {
                    val line = when (block.fieldType) {
                        "CHECKBOX" -> "☐ ${block.label}" + if (block.options.isNotEmpty()) "  " + block.options.joinToString("   ") { "☐ $it" } else ""
                        "CHOICE" -> "${block.label}: [ ${block.options.joinToString(" / ")} ]"
                        "SIGNATURE_DATE" -> "${block.label}: _______________________     Date: ____________"
                        else -> "${block.label}: ${block.value.ifBlank { "____________________________" }}"
                    }
                    appendParagraphXml(this, DocBlock.Paragraph(text = line))
                }
                is DocBlock.McqGroup -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.question, kind = ParagraphKind.HEADING_3))
                    val labels = if (block.bengaliLabels) listOf("ক", "খ", "গ", "ঘ", "ঙ", "চ") else listOf("A", "B", "C", "D", "E", "F")
                    val optsLine = block.options.mapIndexed { i, opt -> "${labels.getOrElse(i) { "${i + 1}" }}) $opt" }.joinToString("     ")
                    appendParagraphXml(this, DocBlock.Paragraph(text = optsLine))
                }
                is DocBlock.CrossRef -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = "${block.prefix} ${block.label}", kind = ParagraphKind.CALLOUT))
                }
                is DocBlock.IndexBlock -> {
                    appendParagraphXml(this, DocBlock.Paragraph(text = block.title, kind = ParagraphKind.HEADING_2))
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

        val setup = doc.pageSetup
        val wPt = setup.effWidthPt()
        val hPt = setup.effHeightPt()
        append("<w:sectPr>")
        if (setup.headerText.isNotBlank()) append("""<w:headerReference w:type="default" r:id="rIdHdr1"/>""")
        if (hasEvenHdr) append("""<w:headerReference w:type="even" r:id="rIdHdr2"/>""")
        if (setup.footerText.isNotBlank() || setup.showPageNumbers) append("""<w:footerReference w:type="default" r:id="rIdFtr1"/>""")
        if (hasEvenFtr) append("""<w:footerReference w:type="even" r:id="rIdFtr2"/>""")
        val orientAttr = if (setup.orientation == PageOrientation.LANDSCAPE) """ w:orient="landscape"""" else ""
        append("""<w:pgSz w:w="${wPt * 20}" w:h="${hPt * 20}"$orientAttr/>""")
        append("""<w:pgMar w:top="${(setup.effTopPt() * 20).toInt()}" w:right="${(setup.effRightPt() * 20).toInt()}" w:bottom="${(setup.effBottomPt() * 20).toInt()}" w:left="${(setup.effLeftPt() * 20).toInt()}" w:header="560" w:footer="560" w:gutter="${(setup.gutterPt * 20).toInt()}"/>""")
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
            else -> if (p.indentLevel > 0) sb.append("""<w:ind w:left="${p.indentLevel * 480}"/>""")
        }

        val jc = when (p.align) {
            DocAlign.CENTER -> "center"
            DocAlign.RIGHT -> "right"
            DocAlign.JUSTIFY -> "both"
            DocAlign.LEFT -> "left"
        }
        sb.append("""<w:jc w:val="$jc"/>""")
        val lineVal = (p.lineSpacingMultiplier * 240f).toInt()
        sb.append("""<w:spacing w:before="${(p.spaceBeforeDp * 20).toInt()}" w:after="${(p.spaceAfterDp * 20).toInt()}" w:line="$lineVal" w:lineRule="auto"/>""")
        if (p.shadingColorArgb != null) sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="${hexRgb(p.shadingColorArgb)}"/>""")
        sb.append("</w:pPr>")

        if (p.listType == ListType.CHECKLIST) {
            sb.append("""<w:r><w:t xml:space="preserve">${if (p.isChecked) "☑ " else "☐ "}</w:t></w:r>""")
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
                val a = pts[i]; val b = pts[i + 1]
                if (b <= a) continue
                val merged = mergeStyles(p.spans.filter { it.start <= a && it.end >= b }.map { it.style })
                appendRunXml(sb, text.substring(a, b), merged, p.defaultFontFamily, p.defaultFontSizeSp)
            }
        }
        sb.append("</w:p>")
    }

    private fun appendRunXml(sb: StringBuilder, segment: String, style: InlineStyle, defaultFont: String, defaultSizeSp: Float) {
        segment.split('\n').forEachIndexed { idx, line ->
            if (idx > 0) sb.append("<w:r><w:br/></w:r>")
            if (line.isNotEmpty()) {
                sb.append("<w:r><w:rPr>")
                val ff = style.fontFamily ?: defaultFont
                sb.append("""<w:rFonts w:ascii="${esc(ff)}" w:hAnsi="${esc(ff)}" w:cs="${esc(ff)}"/>""")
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
        val tblTheme = com.example.data.util.TableStylePalette.of(tbl.stylePreset)
        val effBorder = com.example.data.util.TableStylePalette.effectiveBorderStyle(tbl)
        sb.append("""<w:tbl><w:tblPr><w:tblW w:w="5000" w:type="pct"/><w:tblBorders>""")
        val color = tblTheme.borderHex
        for (edge in listOf("top", "left", "bottom", "right", "insideH", "insideV")) {
            val v = when (effBorder) {
                TableBorderStyle.NONE -> "none"
                TableBorderStyle.OUTER_BOX -> if (edge.startsWith("inside")) "none" else "single"
                TableBorderStyle.HORIZONTAL, TableBorderStyle.MINIMAL -> if (edge == "left" || edge == "right" || edge == "insideV") "none" else "single"
                TableBorderStyle.BOOKTABS -> if (edge == "top" || edge == "bottom") "single" else "none"
                TableBorderStyle.FULL_GRID -> "single"
            }
            val sz = if (effBorder == TableBorderStyle.BOOKTABS && (edge == "top" || edge == "bottom")) "12" else "4"
            sb.append("""<w:$edge w:val="$v" w:sz="$sz" w:space="0" w:color="$color"/>""")
        }
        sb.append("</w:tblBorders></w:tblPr>")

        tbl.rows.forEachIndexed { rIdx, row ->
            sb.append("<w:tr>")
            if (tbl.hasHeaderRow && rIdx == 0 && tbl.repeatHeaderRow) {
                sb.append("<w:trPr><w:tblHeader/></w:trPr>")
            }
            val isHdr = tbl.hasHeaderRow && rIdx == 0
            val isTotal = tbl.hasTotalRow && rIdx == tbl.rows.lastIndex && rIdx > 0
            row.forEachIndexed { cIdx, cell ->
                sb.append("<w:tc><w:tcPr>")
                if (cell.colSpan > 1) sb.append("""<w:gridSpan w:val="${cell.colSpan}"/>""")
                val fill = com.example.data.util.TableStylePalette.cellBackgroundHex(tbl, rIdx, cIdx)
                if (fill != null) sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="$fill"/>""")
                if (effBorder == TableBorderStyle.BOOKTABS && isHdr) {
                    sb.append("""<w:tcBorders><w:bottom w:val="single" w:sz="6" w:space="0" w:color="$color"/></w:tcBorders>""")
                } else if (isTotal && effBorder != TableBorderStyle.NONE) {
                    sb.append("""<w:tcBorders><w:top w:val="single" w:sz="8" w:space="0" w:color="$color"/></w:tcBorders>""")
                }
                sb.append("</w:tcPr><w:p><w:pPr>")
                val jc = when (cell.align) {
                    DocAlign.CENTER -> "center"; DocAlign.RIGHT -> "right"; DocAlign.JUSTIFY -> "both"; DocAlign.LEFT -> "left"
                }
                sb.append("""<w:jc w:val="$jc"/></w:pPr>""")
                sb.append("<w:r><w:rPr>")
                if (cell.bold || isHdr || isTotal || (tbl.highlightFirstCol && cIdx == 0)) sb.append("<w:b/>")
                val tc = when {
                    cell.textColorArgb != null -> hexRgb(cell.textColorArgb)
                    isHdr && tblTheme.isDarkHeader -> "FFFFFF"
                    else -> null
                }
                if (tc != null) sb.append("""<w:color w:val="$tc"/>""")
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
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) out[id] = target.removePrefix("word/")
                }
                event = parser.next()
            }
        }
    }

    private fun parseCoreProps(bytes: ByteArray): Pair<String?, DocumentMetadata> {
        var title: String? = null
        var author = ""; var subject = ""; var keywords = ""; var category = ""
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(bytes.inputStream(), "UTF-8")
            var tag = ""
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> tag = localName(parser.name)
                    XmlPullParser.TEXT -> {
                        val txt = parser.text?.trim().orEmpty()
                        if (txt.isNotEmpty()) when (tag) {
                            "title" -> title = txt
                            "creator" -> author = txt
                            "subject" -> subject = txt
                            "keywords" -> keywords = txt
                            "category" -> category = txt
                        }
                    }
                    XmlPullParser.END_TAG -> tag = ""
                }
                event = parser.next()
            }
        }
        return title to DocumentMetadata(author = author, subject = subject, keywords = keywords, category = category)
    }

    private fun extractPlainTextFromXml(bytes: ByteArray): String = runCatching {
        val sb = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(bytes.inputStream(), "UTF-8")
        var inT = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> if (localName(parser.name) == "t") inT = true
                XmlPullParser.TEXT -> if (inT) sb.append(parser.text ?: "")
                XmlPullParser.END_TAG -> if (localName(parser.name) == "t") inT = false
            }
            event = parser.next()
        }
        sb.toString().trim()
    }.getOrDefault("")

    private suspend fun parseDocumentXmlStream(
        xmlFile: File,
        relsMap: Map<String, String>,
        savedMediaFiles: Map<String, String>,
        onProgress: ((Float) -> Unit)? = null,
    ): Pair<List<DocBlock>, ParsedSectionSetup> {
        val blocks = mutableListOf<DocBlock>()
        var section = ParsedSectionSetup()
        var blockCounter = 0
        FileInputStream(xmlFile).buffered(BUF_SIZE).use { fis ->
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(fis, "UTF-8")

            var inParagraph = false
            var inTable = false
            var inCell = false
            var inCellProps = false
            var inRunProps = false
            var inText = false
            var inDeleted = 0

            val pText = StringBuilder()
            val pSpans = mutableListOf<TextSpanRange>()
            var pKind = ParagraphKind.NORMAL
            var pAlign = DocAlign.LEFT
            var pList = ListType.NONE
            var pIndent = 0
            var pShade: Int? = null
            var pLineSpacing = 1.35f

            var runBold = false; var runItalic = false; var runUnderline = false; var runStrike = false
            var runSuper = false; var runSub = false
            var runColor: Int? = null; var runHighlight: Int? = null
            var runFont: String? = null; var runSizeSp: Float? = null

            val tableRows = mutableListOf<MutableList<TableCellData>>()
            var currentRow = mutableListOf<TableCellData>()
            val cellText = StringBuilder()
            var cellBold = false; var cellAlign = DocAlign.LEFT; var cellBg: Int? = null; var cellColSpan = 1
            val pendingTableImages = mutableListOf<String>()

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = localName(parser.name)
                        when (tag) {
                            "del" -> inDeleted++
                            "tbl" -> { inTable = true; tableRows.clear(); pendingTableImages.clear() }
                            "tr" -> if (inTable) currentRow = mutableListOf()
                            "tc" -> if (inTable) {
                                inCell = true; cellText.clear(); cellBold = false
                                cellAlign = DocAlign.LEFT; cellBg = null; cellColSpan = 1
                            }
                            "tcPr" -> if (inCell) inCellProps = true
                            "gridSpan" -> if (inCellProps) {
                                cellColSpan = (attr(parser, "val")?.toIntOrNull() ?: 1).coerceIn(1, 12)
                            }
                            "p" -> if (!inTable) {
                                inParagraph = true; pText.clear(); pSpans.clear()
                                pKind = ParagraphKind.NORMAL; pAlign = DocAlign.LEFT
                                pList = ListType.NONE; pIndent = 0; pShade = null; pLineSpacing = 1.35f
                            } else if (inCell && cellText.isNotEmpty()) {
                                cellText.append('\n')
                            }
                            "pStyle" -> if (inParagraph) {
                                val v = attr(parser, "val") ?: ""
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
                            "jc" -> {
                                val a = when ((attr(parser, "val") ?: "").lowercase()) {
                                    "center" -> DocAlign.CENTER
                                    "right", "end" -> DocAlign.RIGHT
                                    "both", "distribute" -> DocAlign.JUSTIFY
                                    else -> DocAlign.LEFT
                                }
                                if (inCell) cellAlign = a else if (inParagraph) pAlign = a
                            }
                            "spacing" -> if (inParagraph) {
                                attr(parser, "line")?.toFloatOrNull()?.let { l ->
                                    if (l in 180f..720f) pLineSpacing = (l / 240f).coerceIn(1.0f, 2.5f)
                                }
                            }
                            "numId" -> if (inParagraph) {
                                val v = attr(parser, "val") ?: "1"
                                pList = if (v == "2") ListType.NUMBERED else ListType.BULLET
                            }
                            "ilvl" -> if (inParagraph) {
                                pIndent = attr(parser, "val")?.toIntOrNull()?.coerceIn(0, 5) ?: 0
                            }
                            "rPr" -> {
                                inRunProps = true; runBold = false; runItalic = false; runUnderline = false
                                runStrike = false; runSuper = false; runSub = false
                                runColor = null; runHighlight = null; runFont = null; runSizeSp = null
                            }
                            "rFonts" -> if (inRunProps) {
                                runFont = attr(parser, "ascii") ?: attr(parser, "hAnsi") ?: attr(parser, "cs")
                            }
                            "b" -> if (inRunProps) {
                                val v = attr(parser, "val")
                                runBold = v != "0" && v != "false"
                                if (inCell && runBold) cellBold = true
                            }
                            "i" -> if (inRunProps) {
                                val v = attr(parser, "val")
                                runItalic = v != "0" && v != "false"
                            }
                            "u" -> if (inRunProps) runUnderline = true
                            "strike" -> if (inRunProps) runStrike = true
                            "vertAlign" -> if (inRunProps) {
                                when (attr(parser, "val")) {
                                    "superscript" -> runSuper = true
                                    "subscript" -> runSub = true
                                }
                            }
                            "color" -> if (inRunProps) {
                                val hex = attr(parser, "val")?.removePrefix("#")
                                if (hex != null && hex.length == 6 && !hex.equals("auto", true)) {
                                    runColor = runCatching { (0xFF000000.toInt() or hex.toInt(16)) }.getOrNull()
                                }
                            }
                            "highlight" -> if (inRunProps) {
                                runHighlight = highlightNameToArgb(attr(parser, "val"))
                            }
                            "shd" -> {
                                val hex = attr(parser, "fill")?.removePrefix("#")
                                val argb = if (hex != null && hex.length == 6 && !hex.equals("auto", true)) {
                                    runCatching { (0xFF000000.toInt() or hex.toInt(16)) }.getOrNull()
                                } else null
                                if (argb != null) {
                                    when {
                                        inRunProps -> runHighlight = argb
                                        inCellProps -> cellBg = argb
                                        inParagraph -> pShade = argb
                                    }
                                }
                            }
                            "sz" -> if (inRunProps) {
                                val halfPts = attr(parser, "val")?.toFloatOrNull()
                                if (halfPts != null && halfPts > 0f) runSizeSp = (halfPts / 2f).coerceIn(8f, 72f)
                            }
                            "pgSz" -> {
                                val wTwips = attr(parser, "w")?.toIntOrNull()
                                val hTwips = attr(parser, "h")?.toIntOrNull()
                                val ori = if (attr(parser, "orient").equals("landscape", true)) PageOrientation.LANDSCAPE else PageOrientation.PORTRAIT
                                if (wTwips != null && hTwips != null) {
                                    section = section.copy(widthPt = (wTwips / 20), heightPt = (hTwips / 20), orientation = ori)
                                }
                            }
                            "pgMar" -> {
                                section = section.copy(
                                    mTop = attr(parser, "top")?.toFloatOrNull()?.div(20f),
                                    mBottom = attr(parser, "bottom")?.toFloatOrNull()?.div(20f),
                                    mLeft = attr(parser, "left")?.toFloatOrNull()?.div(20f),
                                    mRight = attr(parser, "right")?.toFloatOrNull()?.div(20f),
                                )
                            }
                            "mirrorMargins" -> section = section.copy(mirrorMargins = true)
                            "t" -> if (inDeleted == 0) inText = true
                            "br" -> {
                                val brType = attr(parser, "type")
                                if (brType == "page" && !inTable) blocks.add(DocBlock.PageBreak())
                                else if (inCell) cellText.append('\n')
                                else if (inParagraph) pText.append('\n')
                            }
                            "blip" -> {
                                val rId = parser.getAttributeValue(null, "r:embed") ?: parser.getAttributeValue(null, "embed")
                                val target = rId?.let { relsMap[it] }
                                val localFile = target?.let { savedMediaFiles[it] }
                                if (localFile != null) {
                                    if (inTable) pendingTableImages.add(localFile)
                                    else blocks.add(DocBlock.Image(fileName = localFile))
                                }
                            }
                        }
                    }

                    XmlPullParser.TEXT -> if (inText && inDeleted == 0) {
                        val txt = parser.text ?: ""
                        if (txt.isNotEmpty()) {
                            if (inCell) {
                                cellText.append(txt)
                            } else if (inParagraph) {
                                val start = pText.length
                                pText.append(txt)
                                val st = InlineStyle(
                                    bold = runBold, italic = runItalic, underline = runUnderline,
                                    strikethrough = runStrike, superscript = runSuper, subscript = runSub,
                                    colorArgb = runColor, highlightArgb = runHighlight,
                                    fontFamily = runFont, fontSizeSp = runSizeSp,
                                )
                                if (!st.isEmpty()) {
                                    val prev = pSpans.lastOrNull()
                                    if (prev != null && prev.end == start && prev.style == st) {
                                        pSpans[pSpans.lastIndex] = prev.copy(end = pText.length)
                                    } else {
                                        pSpans.add(TextSpanRange(start, pText.length, st))
                                    }
                                }
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        when (localName(parser.name)) {
                            "del" -> inDeleted = (inDeleted - 1).coerceAtLeast(0)
                            "t" -> inText = false
                            "rPr" -> inRunProps = false
                            "tcPr" -> inCellProps = false
                            "tc" -> if (inTable && inCell) {
                                inCell = false
                                currentRow.add(
                                    TableCellData(
                                        text = cellText.toString().trim(),
                                        bold = cellBold,
                                        align = cellAlign,
                                        bgColorArgb = cellBg,
                                        colSpan = cellColSpan,
                                    )
                                )
                            }
                            "tr" -> if (inTable && currentRow.isNotEmpty()) tableRows.add(currentRow)
                            "tbl" -> if (inTable) {
                                inTable = false
                                if (tableRows.isNotEmpty()) blocks.add(DocBlock.Table(rows = tableRows.map { it.toList() }))
                                pendingTableImages.forEach { blocks.add(DocBlock.Image(fileName = it)) }
                                pendingTableImages.clear()
                            }
                            "p" -> if (inParagraph) {
                                inParagraph = false
                                val fullText = pText.toString()
                                val maxChunk = 4_500
                                if (fullText.length <= maxChunk) {
                                    blocks.add(
                                        DocBlock.Paragraph(
                                            id = UUID.randomUUID().toString(),
                                            text = fullText,
                                            spans = pSpans.toList(),
                                            kind = pKind,
                                            align = pAlign,
                                            listType = pList,
                                            indentLevel = pIndent,
                                            lineSpacingMultiplier = pLineSpacing,
                                            shadingColorArgb = pShade,
                                            defaultFontSizeSp = pKind.defaultSizeSp,
                                        )
                                    )
                                    blockCounter++
                                } else {
                                    // Safely split giant single paragraphs so Compose BasicTextField & StaticLayout never crash
                                    val allSpans = pSpans.toList()
                                    var pos = 0
                                    var first = true
                                    while (pos < fullText.length) {
                                        var end = (pos + maxChunk).coerceAtMost(fullText.length)
                                        if (end < fullText.length) {
                                            val nl = fullText.lastIndexOf('\n', end)
                                            val sp = if (nl > pos + 500) nl + 1 else fullText.lastIndexOf(' ', end)
                                            if (sp > pos + 500) end = sp
                                        }
                                        val chunkText = fullText.substring(pos, end)
                                        val chunkSpans = if (allSpans.isEmpty()) emptyList() else allSpans.mapNotNull { sp ->
                                            val ns = maxOf(sp.start, pos) - pos
                                            val ne = minOf(sp.end, end) - pos
                                            if (ne > ns) sp.copy(start = ns, end = ne) else null
                                        }
                                        blocks.add(
                                            DocBlock.Paragraph(
                                                id = UUID.randomUUID().toString(),
                                                text = chunkText,
                                                spans = chunkSpans,
                                                kind = if (first) pKind else ParagraphKind.NORMAL,
                                                align = pAlign,
                                                listType = if (first) pList else ListType.NONE,
                                                indentLevel = pIndent,
                                                lineSpacingMultiplier = pLineSpacing,
                                                shadingColorArgb = pShade,
                                                defaultFontSizeSp = pKind.defaultSizeSp,
                                            )
                                        )
                                        first = false
                                        pos = end
                                        blockCounter++
                                    }
                                }
                                if (blockCounter % 400 == 0) {
                                    kotlinx.coroutines.yield()
                                    onProgress?.invoke((0.35f + (blockCounter.toFloat() / (blockCounter + 2000f)) * 0.6f).coerceIn(0.35f, 0.96f))
                                }
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
        return blocks to section
    }

    private fun attr(p: XmlPullParser, local: String): String? =
        p.getAttributeValue(null, "w:$local") ?: p.getAttributeValue(null, local)

    private fun highlightNameToArgb(name: String?): Int? = when (name?.lowercase()) {
        "yellow" -> 0x99FFF176.toInt()
        "green" -> 0x88A5D6A7.toInt()
        "cyan" -> 0x8880DEEA.toInt()
        "magenta" -> 0x88F48FB1.toInt()
        "blue" -> 0x8890CAF9.toInt()
        "red" -> 0x88EF9A9A.toInt()
        "lightgray", "lightGray" -> 0x88E0E0E0.toInt()
        else -> null
    }

    private fun localName(raw: String): String = raw.substringAfter(':')

    private fun mergeStyles(styles: List<InlineStyle>): InlineStyle {
        var r = InlineStyle()
        for (s in styles) {
            r = r.copy(
                bold = r.bold || s.bold, italic = r.italic || s.italic,
                underline = r.underline || s.underline, strikethrough = r.strikethrough || s.strikethrough,
                superscript = r.superscript || s.superscript, subscript = r.subscript || s.subscript,
                colorArgb = s.colorArgb ?: r.colorArgb, highlightArgb = s.highlightArgb ?: r.highlightArgb,
                fontFamily = s.fontFamily ?: r.fontFamily, fontSizeSp = s.fontSizeSp ?: r.fontSizeSp,
                linkUrl = s.linkUrl ?: r.linkUrl,
            )
        }
        return r
    }

    private fun hexRgb(argb: Int): String = String.format("%06X", 0xFFFFFF and argb)

    private fun esc(s: String): String = buildString(s.length) {
        for (ch in s) {
            when (ch) {
                '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;")
                '"' -> append("&quot;"); '\'' -> append("&apos;"); else -> append(ch)
            }
        }
    }
}
