package com.example.data.local

import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.DocComment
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
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object DocumentSerializer {

    fun writeAtomic(file: File, doc: WordDocument) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        val json = toJson(doc).toString()
        tmp.writeText(json, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(json, Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun readFile(file: File): WordDocument? {
        if (!file.exists()) return null
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            fromJson(JSONObject(raw))
        }.getOrNull()
    }

    fun toJson(doc: WordDocument): JSONObject {
        val root = JSONObject()
        root.put("v", 1)
        root.put("id", doc.id)
        root.put("title", doc.title)
        root.put("createdAt", doc.createdAt)
        root.put("updatedAt", doc.updatedAt)
        root.put("trackChanges", doc.trackChangesEnabled)

        val setup = doc.pageSetup
        val setupObj = JSONObject().apply {
            put("pageSize", setup.pageSize.name)
            put("orientation", setup.orientation.name)
            put("margins", setup.margins.name)
            if (setup.pageColorArgb != null) put("pageColor", setup.pageColorArgb)
            put("header", setup.headerText)
            put("footer", setup.footerText)
            put("pageNumbers", setup.showPageNumbers)
            put("watermark", setup.watermarkText)
            put("ruler", setup.showRuler)
            put("twoCol", setup.twoColumnHint)
        }
        root.put("pageSetup", setupObj)

        val blocksArr = JSONArray()
        for (block in doc.blocks) {
            blocksArr.put(blockToJson(block))
        }
        root.put("blocks", blocksArr)

        val commentsArr = JSONArray()
        for (c in doc.comments) {
            commentsArr.put(JSONObject().apply {
                put("id", c.id)
                put("blockId", c.blockId)
                put("author", c.author)
                put("text", c.text)
                put("ts", c.timestamp)
                put("resolved", c.resolved)
            })
        }
        root.put("comments", commentsArr)
        return root
    }

    private fun blockToJson(block: DocBlock): JSONObject = when (block) {
        is DocBlock.Paragraph -> JSONObject().apply {
            put("type", "p")
            put("id", block.id)
            put("text", block.text)
            put("kind", block.kind.name)
            put("align", block.align.name)
            put("list", block.listType.name)
            put("checked", block.isChecked)
            put("indent", block.indentLevel)
            put("ls", block.lineSpacingMultiplier.toDouble())
            put("sa", block.spaceAfterDp.toDouble())
            put("ff", block.defaultFontFamily)
            put("fs", block.defaultFontSizeSp.toDouble())
            if (block.shadingColorArgb != null) put("shade", block.shadingColorArgb)
            if (block.spans.isNotEmpty()) {
                val arr = JSONArray()
                for (span in block.spans) {
                    val s = span.style
                    if (s.isEmpty() || span.end <= span.start) continue
                    arr.put(JSONObject().apply {
                        put("s", span.start)
                        put("e", span.end)
                        if (s.bold) put("b", true)
                        if (s.italic) put("i", true)
                        if (s.underline) put("u", true)
                        if (s.strikethrough) put("st", true)
                        if (s.superscript) put("sup", true)
                        if (s.subscript) put("sub", true)
                        if (s.colorArgb != null) put("c", s.colorArgb)
                        if (s.highlightArgb != null) put("bg", s.highlightArgb)
                        if (s.fontFamily != null) put("ff", s.fontFamily)
                        if (s.fontSizeSp != null) put("fs", s.fontSizeSp.toDouble())
                        if (s.linkUrl != null) put("url", s.linkUrl)
                    })
                }
                put("spans", arr)
            }
        }

        is DocBlock.Table -> JSONObject().apply {
            put("type", "tbl")
            put("id", block.id)
            put("hdr", block.hasHeaderRow)
            put("preset", block.stylePreset.name)
            val rowsArr = JSONArray()
            for (row in block.rows) {
                val colsArr = JSONArray()
                for (cell in row) {
                    colsArr.put(JSONObject().apply {
                        put("t", cell.text)
                        if (cell.bold) put("b", true)
                        put("a", cell.align.name)
                    })
                }
                rowsArr.put(colsArr)
            }
            put("rows", rowsArr)
        }

        is DocBlock.Image -> JSONObject().apply {
            put("type", "img")
            put("id", block.id)
            put("file", block.fileName)
            put("cap", block.caption)
            put("wf", block.widthFraction.toDouble())
            put("align", block.align.name)
            put("draw", block.isDrawing)
        }

        is DocBlock.Divider -> JSONObject().apply {
            put("type", "div")
            put("id", block.id)
            put("style", block.style.name)
        }

        is DocBlock.PageBreak -> JSONObject().apply {
            put("type", "pb")
            put("id", block.id)
        }
    }

    fun fromJson(root: JSONObject): WordDocument {
        val setupObj = root.optJSONObject("pageSetup")
        val setup = if (setupObj != null) {
            PageSetup(
                pageSize = enumOrDefault(setupObj.optString("pageSize"), PageSizePreset.A4),
                orientation = enumOrDefault(setupObj.optString("orientation"), PageOrientation.PORTRAIT),
                margins = enumOrDefault(setupObj.optString("margins"), PageMarginsPreset.NORMAL),
                pageColorArgb = if (setupObj.has("pageColor")) setupObj.optInt("pageColor") else null,
                headerText = setupObj.optString("header", ""),
                footerText = setupObj.optString("footer", ""),
                showPageNumbers = setupObj.optBoolean("pageNumbers", true),
                watermarkText = setupObj.optString("watermark", ""),
                showRuler = setupObj.optBoolean("ruler", false),
                twoColumnHint = setupObj.optBoolean("twoCol", false),
            )
        } else PageSetup()

        val blocks = mutableListOf<DocBlock>()
        val blocksArr = root.optJSONArray("blocks")
        if (blocksArr != null) {
            for (idx in 0 until blocksArr.length()) {
                val obj = blocksArr.optJSONObject(idx) ?: continue
                blockFromJson(obj)?.let { blocks.add(it) }
            }
        }
        if (blocks.isEmpty()) blocks.add(DocBlock.Paragraph())

        val comments = mutableListOf<DocComment>()
        val commentsArr = root.optJSONArray("comments")
        if (commentsArr != null) {
            for (idx in 0 until commentsArr.length()) {
                val obj = commentsArr.optJSONObject(idx) ?: continue
                comments.add(
                    DocComment(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        blockId = obj.optString("blockId", ""),
                        author = obj.optString("author", "You"),
                        text = obj.optString("text", ""),
                        timestamp = obj.optLong("ts", System.currentTimeMillis()),
                        resolved = obj.optBoolean("resolved", false),
                    )
                )
            }
        }

        return WordDocument(
            id = root.optString("id", UUID.randomUUID().toString()),
            title = root.optString("title", "Untitled"),
            blocks = blocks,
            pageSetup = setup,
            comments = comments,
            trackChangesEnabled = root.optBoolean("trackChanges", false),
            createdAt = root.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = root.optLong("updatedAt", System.currentTimeMillis()),
        )
    }

    private fun blockFromJson(obj: JSONObject): DocBlock? = when (obj.optString("type")) {
        "p" -> {
            val text = obj.optString("text", "")
            val spans = mutableListOf<TextSpanRange>()
            val arr = obj.optJSONArray("spans")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    val start = s.optInt("s").coerceIn(0, text.length)
                    val end = s.optInt("e").coerceIn(start, text.length)
                    if (end <= start) continue
                    spans.add(
                        TextSpanRange(
                            start = start,
                            end = end,
                            style = InlineStyle(
                                bold = s.optBoolean("b", false),
                                italic = s.optBoolean("i", false),
                                underline = s.optBoolean("u", false),
                                strikethrough = s.optBoolean("st", false),
                                superscript = s.optBoolean("sup", false),
                                subscript = s.optBoolean("sub", false),
                                colorArgb = if (s.has("c")) s.optInt("c") else null,
                                highlightArgb = if (s.has("bg")) s.optInt("bg") else null,
                                fontFamily = if (s.has("ff")) s.optString("ff") else null,
                                fontSizeSp = if (s.has("fs")) s.optDouble("fs").toFloat() else null,
                                linkUrl = if (s.has("url")) s.optString("url") else null,
                            ),
                        )
                    )
                }
            }
            DocBlock.Paragraph(
                id = obj.optString("id", UUID.randomUUID().toString()),
                text = text,
                spans = spans,
                kind = enumOrDefault(obj.optString("kind"), ParagraphKind.NORMAL),
                align = enumOrDefault(obj.optString("align"), DocAlign.LEFT),
                listType = enumOrDefault(obj.optString("list"), ListType.NONE),
                isChecked = obj.optBoolean("checked", false),
                indentLevel = obj.optInt("indent", 0).coerceIn(0, 6),
                lineSpacingMultiplier = obj.optDouble("ls", 1.35).toFloat().coerceIn(1.0f, 2.5f),
                spaceAfterDp = obj.optDouble("sa", 6.0).toFloat().coerceIn(0f, 28f),
                defaultFontFamily = obj.optString("ff", "Inter"),
                defaultFontSizeSp = obj.optDouble("fs", 14.0).toFloat().coerceIn(8f, 72f),
                shadingColorArgb = if (obj.has("shade")) obj.optInt("shade") else null,
            )
        }

        "tbl" -> {
            val rows = mutableListOf<List<TableCellData>>()
            val rowsArr = obj.optJSONArray("rows")
            if (rowsArr != null) {
                for (r in 0 until rowsArr.length()) {
                    val colsArr = rowsArr.optJSONArray(r) ?: continue
                    val row = mutableListOf<TableCellData>()
                    for (c in 0 until colsArr.length()) {
                        val cell = colsArr.optJSONObject(c)
                        row.add(
                            if (cell != null) {
                                TableCellData(
                                    text = cell.optString("t", ""),
                                    bold = cell.optBoolean("b", false),
                                    align = enumOrDefault(cell.optString("a"), DocAlign.LEFT),
                                )
                            } else TableCellData()
                        )
                    }
                    if (row.isNotEmpty()) rows.add(row)
                }
            }
            if (rows.isEmpty()) return null
            DocBlock.Table(
                id = obj.optString("id", UUID.randomUUID().toString()),
                rows = rows,
                hasHeaderRow = obj.optBoolean("hdr", true),
                stylePreset = enumOrDefault(obj.optString("preset"), TableStylePreset.BLUE_HEADER),
            )
        }

        "img" -> {
            val file = obj.optString("file", "")
            if (file.isBlank()) return null
            DocBlock.Image(
                id = obj.optString("id", UUID.randomUUID().toString()),
                fileName = file,
                caption = obj.optString("cap", ""),
                widthFraction = obj.optDouble("wf", 0.9).toFloat().coerceIn(0.25f, 1.0f),
                align = enumOrDefault(obj.optString("align"), DocAlign.CENTER),
                isDrawing = obj.optBoolean("draw", false),
            )
        }

        "div" -> DocBlock.Divider(
            id = obj.optString("id", UUID.randomUUID().toString()),
            style = enumOrDefault(obj.optString("style"), DividerStyle.SOLID),
        )

        "pb" -> DocBlock.PageBreak(
            id = obj.optString("id", UUID.randomUUID().toString()),
        )

        else -> null
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T {
        if (name.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }
}
