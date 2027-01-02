package com.example.data.local

import com.example.data.model.BookmarkItem
import com.example.data.model.BulletGlyph
import com.example.data.model.ChartSeries
import com.example.data.model.ChartType
import com.example.data.model.CitationStyle
import com.example.data.model.CoverStyle
import com.example.data.model.DiagramType
import com.example.data.model.DividerStyle
import com.example.data.model.DocAlign
import com.example.data.model.DocBlock
import com.example.data.model.DocComment
import com.example.data.model.DocumentMetadata
import com.example.data.model.EquationAlign
import com.example.data.model.EquationBoxStyle
import com.example.data.model.EquationVariant
import com.example.data.model.FootnoteItem
import com.example.data.model.ImageFilterMode
import com.example.data.model.ImageFrameStyle
import com.example.data.model.InkStroke
import com.example.data.model.InkTool
import com.example.data.model.InlineStyle
import com.example.data.model.ListType
import com.example.data.model.NormalizedPoint
import com.example.data.model.NumberingStyle
import com.example.data.model.OverlayKind
import com.example.data.model.PageBorderStyle
import com.example.data.model.PageDesignOverride
import com.example.data.model.PageMarginsPreset
import com.example.data.model.PageNumberFormat
import com.example.data.model.PageOrientation
import com.example.data.model.PageOverlayItem
import com.example.data.model.PageSetup
import com.example.data.model.PageSizePreset
import com.example.data.model.ParagraphBorderStyle
import com.example.data.model.ParagraphKind
import com.example.data.model.PdfPageTransform
import com.example.data.model.StationeryStyle
import com.example.data.model.TableBorderStyle
import com.example.data.model.TableCellData
import com.example.data.model.TableStylePreset
import com.example.data.model.TextEffectStyle
import com.example.data.model.TextSpanRange
import com.example.data.model.ArrowHeadStyle
import com.example.data.model.OverlayMaskShape
import com.example.data.model.PageNumberAlign
import com.example.data.model.StrokeDashStyle
import com.example.data.model.WordArtStyle
import com.example.data.model.WordDocument
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object DocumentSerializer {

    fun writeAtomic(file: File, doc: WordDocument) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.bufferedWriter(Charsets.UTF_8, 64 * 1024).use { writer ->
            writeJsonStream(writer, doc)
        }
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }

    private fun writeJsonStream(writer: java.io.Writer, doc: WordDocument) {
        // Stream blocks one at a time so huge 500–2,000 page documents never hold a full JSON tree + giant String in RAM
        val root = toJson(doc.copy(blocks = emptyList()))
        val header = root.toString()
        val marker = "\"blocks\":[]"
        val idx = header.indexOf(marker)
        if (idx == -1) {
            writer.write(toJson(doc).toString())
            return
        }
        writer.write(header, 0, idx + "\"blocks\":[".length)
        val blocks = doc.blocks
        for (i in blocks.indices) {
            if (i > 0) writer.write(','.code)
            writer.write(blockToJson(blocks[i]).toString())
        }
        writer.write(header, idx + "\"blocks\":[".length, header.length - (idx + "\"blocks\":[".length))
    }

    fun readFile(file: File): WordDocument? {
        if (!file.exists()) return null
        return try {
            val text = file.bufferedReader(Charsets.UTF_8, 64 * 1024).use { it.readText() }
            fromJson(JSONObject(text))
        } catch (_: Throwable) {
            null
        }
    }

    fun toJson(doc: WordDocument): JSONObject {
        val root = JSONObject()
        root.put("v", 2)
        root.put("id", doc.id)
        root.put("title", doc.title)
        root.put("createdAt", doc.createdAt)
        root.put("updatedAt", doc.updatedAt)
        root.put("trackChanges", doc.trackChangesEnabled)
        if (doc.markedAsFinal) root.put("final", true)
        root.put("wordGoal", doc.wordGoal)
        if (doc.pinHash != null) root.put("pinHash", doc.pinHash)
        if (doc.sourcePdfFile != null) root.put("sourcePdfFile", doc.sourcePdfFile)
        if (doc.scratchpadNotes.isNotEmpty()) root.put("notes", doc.scratchpadNotes)
        if (doc.defaultEquationVariant != EquationVariant.TEXTBOOK_LATEX) root.put("dev", doc.defaultEquationVariant.name)
        val meta = doc.metadata
        if (meta.author.isNotBlank() || meta.subject.isNotBlank() || meta.keywords.isNotBlank() || meta.category.isNotBlank() || meta.company.isNotBlank()) {
            root.put("meta", JSONObject().apply {
                put("a", meta.author); put("s", meta.subject); put("k", meta.keywords)
                put("cat", meta.category); put("co", meta.company)
            })
        }

        val setup = doc.pageSetup
        root.put("pageSetup", JSONObject().apply {
            put("pageSize", setup.pageSize.name)
            put("customW", setup.customWidthPt)
            put("customH", setup.customHeightPt)
            put("useCustomSz", setup.useCustomSize)
            put("orientation", setup.orientation.name)
            put("margins", setup.margins.name)
            put("useCustomM", setup.useCustomMargins)
            put("mT", setup.marginTopPt.toDouble())
            put("mB", setup.marginBottomPt.toDouble())
            put("mL", setup.marginLeftPt.toDouble())
            put("mR", setup.marginRightPt.toDouble())
            if (setup.pageColorArgb != null) put("pageColor", setup.pageColorArgb)
            put("borderStyle", setup.pageBorderStyle.name)
            put("borderColor", setup.pageBorderColorArgb)
            put("borderW", setup.pageBorderWidthPt.toDouble())
            put("cols", setup.columns)
            put("stationery", setup.stationery.name)
            put("header", setup.headerText)
            put("footer", setup.footerText)
            put("diffFirst", setup.differentFirstPage)
            put("pageNumbers", setup.showPageNumbers)
            put("pnFmt", setup.pageNumberFormat.name)
            put("pnAlign", setup.pageNumberAlign.name)
            if (setup.pageNumberStartAt != 1) put("pnStart", setup.pageNumberStartAt)
            if (setup.pageNumberInHeader) put("pnInHdr", true)
            put("watermark", setup.watermarkText)
            put("wmOp", setup.watermarkOpacity.toDouble())
            put("wmAng", setup.watermarkAngleDeg.toDouble())
            put("wmCol", setup.watermarkColorArgb)
            put("wmSc", setup.watermarkScale.toDouble())
            if (setup.watermarkFontFamily != "Inter") put("wmFont", setup.watermarkFontFamily)
            if (setup.watermarkImageFileName != null) put("wmImg", setup.watermarkImageFileName)
            if (!setup.watermarkWashout) put("wmWash", false)
            put("diffOE", setup.differentOddEvenHeaders)
            if (setup.evenHeaderText.isNotEmpty()) put("evenHdr", setup.evenHeaderText)
            if (setup.evenFooterText.isNotEmpty()) put("evenFtr", setup.evenFooterText)
            put("mirrorM", setup.mirrorMargins)
            put("themeId", setup.themeId)
            put("ruler", setup.showRuler)
            put("grid", setup.showGridlines)
            put("lineNums", setup.showLineNumbers)
            if (setup.showFormattingMarks) put("fmtMarks", true)
            put("snap", setup.snapEnabled)
            if (setup.gutterPt > 0f) put("gutterPt", setup.gutterPt.toDouble())
            if (setup.gutterPosition != "LEFT") put("gutterPos", setup.gutterPosition)
            if (setup.hyphenationEnabled) put("hyph", true)
            if (setup.pageDesignOverrides.isNotEmpty()) {
                put("pageOverrides", JSONObject().apply {
                    setup.pageDesignOverrides.forEach { (idx, ov) ->
                        put(idx.toString(), JSONObject().apply {
                            if (ov.pageColorArgb != null) put("c", ov.pageColorArgb)
                            if (ov.stationery != null) put("st", ov.stationery.name)
                            if (ov.pageBorderStyle != null) put("bs", ov.pageBorderStyle.name)
                            if (ov.pageBorderColorArgb != null) put("bc", ov.pageBorderColorArgb)
                            if (ov.pageBorderWidthPt != null) put("bw", ov.pageBorderWidthPt.toDouble())
                            if (ov.watermarkText != null) put("wm", ov.watermarkText)
                            if (ov.showGridlines != null) put("gr", ov.showGridlines)
                        })
                    }
                })
            }
        })

        root.put("blocks", JSONArray().apply { doc.blocks.forEach { put(blockToJson(it)) } })

        root.put("comments", JSONArray().apply {
            doc.comments.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("blockId", c.blockId); put("author", c.author)
                    put("text", c.text); put("ts", c.timestamp); put("resolved", c.resolved)
                })
            }
        })

        root.put("footnotes", JSONArray().apply {
            doc.footnotes.forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("idx", f.index); put("text", f.text); put("end", f.isEndnote)
                })
            }
        })

        root.put("bookmarks", JSONArray().apply {
            doc.bookmarks.forEach { b ->
                put(JSONObject().apply { put("id", b.id); put("label", b.label); put("blockId", b.blockId) })
            }
        })

        root.put("overlays", JSONArray().apply {
            doc.overlays.forEach { o ->
                put(JSONObject().apply {
                    put("id", o.id); put("pg", o.pageIndex); put("kind", o.kind.name)
                    put("x", o.xFrac.toDouble()); put("y", o.yFrac.toDouble())
                    put("w", o.wFrac.toDouble()); put("h", o.hFrac.toDouble())
                    put("rot", o.rotationDeg.toDouble()); put("text", o.text)
                    put("fill", o.fillArgb); put("stroke", o.strokeArgb); put("tc", o.textColorArgb)
                    put("sw", o.strokeWidthDp.toDouble()); put("op", o.opacity.toDouble())
                    if (o.fileName != null) put("file", o.fileName)
                    put("z", o.zIndex); put("lock", o.locked)
                    if (o.flipH) put("fh", true); if (o.flipV) put("fv", true)
                    if (o.aspectLocked) put("al", true)
                    if (o.dashStyle != StrokeDashStyle.SOLID) put("ds", o.dashStyle.name)
                    if (o.cornerRadiusDp != 8f) put("cr", o.cornerRadiusDp.toDouble())
                    if (o.hasShadow) put("sh", true)
                    if (o.arrowStyle != ArrowHeadStyle.SINGLE) put("as", o.arrowStyle.name)
                    if (o.maskShape != OverlayMaskShape.NONE) put("ms", o.maskShape.name)
                    if (o.tightFit) put("tf", true)
                    if (o.equationVariant != EquationVariant.TEXTBOOK_LATEX) put("ev", o.equationVariant.name)
                })
            }
        })

        root.put("ink", JSONArray().apply {
            doc.inkStrokes.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id); put("pg", s.pageIndex); put("c", s.colorArgb)
                    put("w", s.widthPx.toDouble()); put("op", s.opacity.toDouble()); put("t", s.tool.name)
                    val pts = JSONArray()
                    s.points.forEach { pt -> pts.put(pt.x.toDouble()); pts.put(pt.y.toDouble()) }
                    put("pts", pts)
                })
            }
        })

        root.put("pdfTx", JSONArray().apply {
            doc.pdfPageTransforms.forEach { t ->
                put(JSONObject().apply {
                    put("src", t.sourcePageIndex); put("rot", t.rotationDeg); put("blank", t.isBlank)
                })
            }
        })
        return root
    }

    private fun blockToJson(block: DocBlock): JSONObject = when (block) {
        is DocBlock.Paragraph -> JSONObject().apply {
            put("type", "p"); put("id", block.id); put("text", block.text)
            put("kind", block.kind.name); put("align", block.align.name)
            put("list", block.listType.name); put("bglyph", block.bulletGlyph.name)
            put("nstyle", block.numberingStyle.name); put("checked", block.isChecked)
            put("indent", block.indentLevel); put("fli", block.firstLineIndentDp.toDouble())
            put("ls", block.lineSpacingMultiplier.toDouble())
            put("sb", block.spaceBeforeDp.toDouble()); put("sa", block.spaceAfterDp.toDouble())
            put("ff", block.defaultFontFamily); put("fs", block.defaultFontSizeSp.toDouble())
            if (block.shadingColorArgb != null) put("shade", block.shadingColorArgb)
            put("pbdr", block.borderStyle.name); put("dcap", block.dropCap)
            if (block.locked) put("lock", true)
            if (block.isRtl) put("rtl", true)
            if (block.keepWithNext) put("kwn", true)
            if (block.pageBreakBefore) put("pbb", true)
            if (block.letterSpacingSp != 0f) put("plsp", block.letterSpacingSp.toDouble())
            if (block.textEffect != TextEffectStyle.NONE) put("tfx", block.textEffect.name)
            if (block.spans.isNotEmpty()) {
                put("spans", JSONArray().apply {
                    block.spans.forEach { span ->
                        val s = span.style
                        if (!s.isEmpty() && span.end > span.start) {
                            put(JSONObject().apply {
                                put("s", span.start); put("e", span.end)
                                if (s.bold) put("b", true); if (s.italic) put("i", true)
                                if (s.underline) put("u", true); if (s.strikethrough) put("st", true)
                                if (s.doubleStrike) put("dst", true)
                                if (s.superscript) put("sup", true); if (s.subscript) put("sub", true)
                                if (s.colorArgb != null) put("c", s.colorArgb)
                                if (s.highlightArgb != null) put("bg", s.highlightArgb)
                                if (s.fontFamily != null) put("ff", s.fontFamily)
                                if (s.fontSizeSp != null) put("fs", s.fontSizeSp.toDouble())
                                if (s.letterSpacingSp != null) put("lsp", s.letterSpacingSp.toDouble())
                                if (s.linkUrl != null) put("url", s.linkUrl)
                            })
                        }
                    }
                })
            }
        }
        is DocBlock.Table -> JSONObject().apply {
            put("type", "tbl"); put("id", block.id); put("hdr", block.hasHeaderRow)
            put("preset", block.stylePreset.name)
            put("bdrStyle", block.borderStyle.name)
            put("repHdr", block.repeatHeaderRow)
            if (block.rowHeightDp > 0f) put("rh", block.rowHeightDp.toDouble())
            if (block.borderWidthPt != 0.8f) put("bw", block.borderWidthPt.toDouble())
            if (block.bandedRows) put("br", true)
            if (block.bandedColumns) put("bc", true)
            if (block.highlightFirstCol) put("fc", true)
            if (block.hasTotalRow) put("tr", true)
            put("rows", JSONArray().apply {
                block.rows.forEach { row ->
                    put(JSONArray().apply {
                        row.forEach { cell ->
                            put(JSONObject().apply {
                                put("t", cell.text)
                                if (cell.bold) put("b", true)
                                put("a", cell.align.name)
                                if (cell.bgColorArgb != null) put("bg", cell.bgColorArgb)
                                if (cell.textColorArgb != null) put("tc", cell.textColorArgb)
                                if (cell.colSpan > 1) put("cs", cell.colSpan)
                            })
                        }
                    })
                }
            })
        }
        is DocBlock.Image -> JSONObject().apply {
            put("type", "img"); put("id", block.id); put("file", block.fileName)
            put("cap", block.caption); put("wf", block.widthFraction.toDouble())
            put("align", block.align.name); put("draw", block.isDrawing)
            put("bdr", block.hasBorder); put("flt", block.filterMode.name); put("rot", block.rotationDeg)
            put("frame", block.frameStyle.name)
            if (block.autoFigureNumber) put("afn", true)
            if (block.maskShape != OverlayMaskShape.NONE) put("ms", block.maskShape.name)
            if (block.offsetXDp != 0f) put("ox", block.offsetXDp.toDouble())
            if (block.offsetYDp != 0f) put("oy", block.offsetYDp.toDouble())
        }
        is DocBlock.Divider -> JSONObject().apply { put("type", "div"); put("id", block.id); put("style", block.style.name) }
        is DocBlock.PageBreak -> JSONObject().apply { put("type", "pb"); put("id", block.id) }
        is DocBlock.Chart -> JSONObject().apply {
            put("type", "chart"); put("id", block.id); put("ct", block.chartType.name)
            put("title", block.title); put("leg", block.showLegend); put("vals", block.showValues)
            if (block.offsetXDp != 0f) put("ox", block.offsetXDp.toDouble())
            if (block.offsetYDp != 0f) put("oy", block.offsetYDp.toDouble())
            if (block.blockScale != 1.0f) put("bs", block.blockScale.toDouble())
            put("labels", JSONArray().apply { block.labels.forEach { put(it) } })
            put("series", JSONArray().apply {
                block.series.forEach { s ->
                    put(JSONObject().apply {
                        put("n", s.name); put("c", s.colorArgb)
                        put("v", JSONArray().apply { s.values.forEach { put(it.toDouble()) } })
                    })
                }
            })
        }
        is DocBlock.Diagram -> JSONObject().apply {
            put("type", "diag"); put("id", block.id); put("dt", block.diagramType.name)
            put("title", block.title); put("c", block.accentArgb)
            if (block.offsetXDp != 0f) put("ox", block.offsetXDp.toDouble())
            if (block.offsetYDp != 0f) put("oy", block.offsetYDp.toDouble())
            if (block.blockScale != 1.0f) put("bs", block.blockScale.toDouble())
            put("nodes", JSONArray().apply { block.nodes.forEach { put(it) } })
        }
        is DocBlock.Equation -> JSONObject().apply {
            put("type", "eq"); put("id", block.id); put("f", block.formula); put("lbl", block.label)
            if (block.boxStyle != EquationBoxStyle.NONE) put("bx", block.boxStyle.name)
            if (block.align != EquationAlign.CENTER) put("al", block.align.name)
            if (block.scale != 1.0f) put("sc", block.scale.toDouble())
            if (block.inkColorArgb != null) put("ic", block.inkColorArgb)
            if (block.isCompact) put("cmp", true)
            if (!block.autoWrap) put("aw", false)
            if (block.borderWidthDp != 1.0f) put("bw", block.borderWidthDp.toDouble())
            if (block.tightPadding) put("tp", true)
            if (block.offsetXDp != 0f) put("ox", block.offsetXDp.toDouble())
            if (block.offsetYDp != 0f) put("oy", block.offsetYDp.toDouble())
            if (block.variant != EquationVariant.TEXTBOOK_LATEX) put("ev", block.variant.name)
        }
        is DocBlock.CodeBlockQr -> JSONObject().apply {
            put("type", "qr"); put("id", block.id); put("p", block.payload)
            put("isQr", block.isQr); put("cap", block.caption)
            if (block.offsetXDp != 0f) put("ox", block.offsetXDp.toDouble())
            if (block.offsetYDp != 0f) put("oy", block.offsetYDp.toDouble())
            if (block.blockScale != 1.0f) put("bs", block.blockScale.toDouble())
        }
        is DocBlock.CoverPage -> JSONObject().apply {
            put("type", "cover"); put("id", block.id); put("st", block.style.name)
            put("title", block.title); put("sub", block.subtitle)
            put("auth", block.author); put("dt", block.dateText); put("c", block.accentArgb)
        }
        is DocBlock.TableOfContents -> JSONObject().apply { put("type", "toc"); put("id", block.id); put("title", block.title) }
        is DocBlock.ListOfFigures -> JSONObject().apply { put("type", "lof"); put("id", block.id); put("title", block.title) }
        is DocBlock.Bibliography -> JSONObject().apply {
            put("type", "bib"); put("id", block.id); put("title", block.title); put("st", block.style.name)
        }
        is DocBlock.SectionBreak -> JSONObject().apply {
            put("type", "secb"); put("id", block.id); put("lbl", block.label)
            if (block.orientationOverride != null) put("ori", block.orientationOverride.name)
            if (block.columnsOverride != null) put("cols", block.columnsOverride)
        }
        is DocBlock.WordArt -> JSONObject().apply {
            put("type", "wa"); put("id", block.id); put("t", block.text)
            put("st", block.style.name); put("ff", block.fontFamily); put("fs", block.fontSizeSp.toDouble())
            if (block.offsetXDp != 0f) put("ox", block.offsetXDp.toDouble())
            if (block.offsetYDp != 0f) put("oy", block.offsetYDp.toDouble())
            if (block.blockScale != 1.0f) put("bs", block.blockScale.toDouble())
        }
        is DocBlock.FormField -> JSONObject().apply {
            put("type", "form"); put("id", block.id); put("lbl", block.label)
            put("ft", block.fieldType); put("val", block.value)
            if (block.options.isNotEmpty()) put("opts", JSONArray().apply { block.options.forEach { put(it) } })
        }
        is DocBlock.McqGroup -> JSONObject().apply {
            put("type", "mcq"); put("id", block.id); put("q", block.question)
            put("bn", block.bengaliLabels); put("tc", block.twoColumns)
            if (block.answerIndex != null) put("ans", block.answerIndex)
            put("opts", JSONArray().apply { block.options.forEach { put(it) } })
        }
        is DocBlock.IndexBlock -> JSONObject().apply {
            put("type", "idx"); put("id", block.id); put("title", block.title)
        }
        is DocBlock.CrossRef -> JSONObject().apply {
            put("type", "xref"); put("id", block.id); put("tid", block.targetBlockId)
            put("lbl", block.label); put("pfx", block.prefix)
        }
    }

    fun fromJson(root: JSONObject): WordDocument {
        val so = root.optJSONObject("pageSetup")
        val setup = if (so != null) PageSetup(
            pageSize = enumOrDefault(so.optString("pageSize"), PageSizePreset.A4),
            customWidthPt = so.optInt("customW", 595),
            customHeightPt = so.optInt("customH", 842),
            useCustomSize = so.optBoolean("useCustomSz", false),
            orientation = enumOrDefault(so.optString("orientation"), PageOrientation.PORTRAIT),
            margins = enumOrDefault(so.optString("margins"), PageMarginsPreset.NORMAL),
            useCustomMargins = so.optBoolean("useCustomM", false),
            marginTopPt = so.optDouble("mT", 54.0).toFloat(),
            marginBottomPt = so.optDouble("mB", 54.0).toFloat(),
            marginLeftPt = so.optDouble("mL", 54.0).toFloat(),
            marginRightPt = so.optDouble("mR", 54.0).toFloat(),
            pageColorArgb = if (so.has("pageColor")) so.optInt("pageColor") else null,
            pageBorderStyle = enumOrDefault(so.optString("borderStyle"), PageBorderStyle.NONE),
            pageBorderColorArgb = so.optInt("borderColor", 0xFF2B579A.toInt()),
            pageBorderWidthPt = so.optDouble("borderW", 1.5).toFloat(),
            columns = so.optInt("cols", 1).coerceIn(1, 3),
            stationery = enumOrDefault(so.optString("stationery"), StationeryStyle.BLANK),
            headerText = so.optString("header", ""),
            footerText = so.optString("footer", ""),
            differentFirstPage = so.optBoolean("diffFirst", false),
            showPageNumbers = so.optBoolean("pageNumbers", true),
            pageNumberFormat = enumOrDefault(so.optString("pnFmt"), PageNumberFormat.SIMPLE),
            pageNumberAlign = enumOrDefault(so.optString("pnAlign"), PageNumberAlign.RIGHT),
            pageNumberStartAt = so.optInt("pnStart", 1).coerceAtLeast(1),
            pageNumberInHeader = so.optBoolean("pnInHdr", false),
            watermarkText = so.optString("watermark", ""),
            watermarkOpacity = so.optDouble("wmOp", 0.08).toFloat(),
            watermarkAngleDeg = so.optDouble("wmAng", -35.0).toFloat(),
            watermarkColorArgb = so.optInt("wmCol", 0xFF2B579A.toInt()),
            watermarkScale = so.optDouble("wmSc", 1.0).toFloat().coerceIn(0.4f, 2.2f),
            watermarkFontFamily = so.optString("wmFont", "Inter"),
            watermarkImageFileName = if (so.has("wmImg")) so.optString("wmImg").ifBlank { null } else null,
            watermarkWashout = so.optBoolean("wmWash", true),
            differentOddEvenHeaders = so.optBoolean("diffOE", false),
            evenHeaderText = so.optString("evenHdr", ""),
            evenFooterText = so.optString("evenFtr", ""),
            mirrorMargins = so.optBoolean("mirrorM", false),
            themeId = so.optString("themeId", "classic"),
            showRuler = so.optBoolean("ruler", false),
            showGridlines = so.optBoolean("grid", false),
            showLineNumbers = so.optBoolean("lineNums", false),
            showFormattingMarks = so.optBoolean("fmtMarks", false),
            snapEnabled = so.optBoolean("snap", true),
            gutterPt = so.optDouble("gutterPt", 0.0).toFloat().coerceIn(0f, 72f),
            gutterPosition = so.optString("gutterPos", "LEFT"),
            hyphenationEnabled = so.optBoolean("hyph", false),
            pageDesignOverrides = buildMap {
                so.optJSONObject("pageOverrides")?.let { mapObj ->
                    val keys = mapObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val idx = k.toIntOrNull() ?: continue
                        val ovObj = mapObj.optJSONObject(k) ?: continue
                        put(
                            idx,
                            PageDesignOverride(
                                pageColorArgb = if (ovObj.has("c")) ovObj.optInt("c") else null,
                                stationery = if (ovObj.has("st")) enumOrDefault(ovObj.optString("st"), StationeryStyle.BLANK) else null,
                                pageBorderStyle = if (ovObj.has("bs")) enumOrDefault(ovObj.optString("bs"), PageBorderStyle.NONE) else null,
                                pageBorderColorArgb = if (ovObj.has("bc")) ovObj.optInt("bc") else null,
                                pageBorderWidthPt = if (ovObj.has("bw")) ovObj.optDouble("bw").toFloat() else null,
                                watermarkText = if (ovObj.has("wm")) ovObj.optString("wm") else null,
                                showGridlines = if (ovObj.has("gr")) ovObj.optBoolean("gr") else null,
                            ),
                        )
                    }
                }
            },
        ) else PageSetup()

        val blocks = mutableListOf<DocBlock>()
        root.optJSONArray("blocks")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { blockFromJson(it)?.let(blocks::add) }
        }
        if (blocks.isEmpty()) blocks.add(DocBlock.Paragraph())

        val comments = mutableListOf<DocComment>()
        root.optJSONArray("comments")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                comments.add(DocComment(o.optString("id", UUID.randomUUID().toString()), o.optString("blockId"), o.optString("author", "You"), o.optString("text"), o.optLong("ts"), o.optBoolean("resolved")))
            }
        }

        val footnotes = mutableListOf<FootnoteItem>()
        root.optJSONArray("footnotes")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                footnotes.add(FootnoteItem(o.optString("id", UUID.randomUUID().toString()), o.optInt("idx", i + 1), o.optString("text"), o.optBoolean("end")))
            }
        }

        val bookmarks = mutableListOf<BookmarkItem>()
        root.optJSONArray("bookmarks")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                bookmarks.add(BookmarkItem(o.optString("id", UUID.randomUUID().toString()), o.optString("label"), o.optString("blockId")))
            }
        }

        val overlays = mutableListOf<PageOverlayItem>()
        root.optJSONArray("overlays")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                overlays.add(
                    PageOverlayItem(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        pageIndex = o.optInt("pg", 0),
                        kind = enumOrDefault(o.optString("kind"), OverlayKind.RECT),
                        xFrac = o.optDouble("x", 0.2).toFloat(),
                        yFrac = o.optDouble("y", 0.2).toFloat(),
                        wFrac = o.optDouble("w", 0.35).toFloat(),
                        hFrac = o.optDouble("h", 0.14).toFloat(),
                        rotationDeg = o.optDouble("rot", 0.0).toFloat(),
                        text = o.optString("text", ""),
                        fillArgb = o.optInt("fill", 0),
                        strokeArgb = o.optInt("stroke", 0xFF2B579A.toInt()),
                        textColorArgb = o.optInt("tc", 0xFF1F242D.toInt()),
                        strokeWidthDp = o.optDouble("sw", 2.0).toFloat(),
                        opacity = o.optDouble("op", 1.0).toFloat(),
                        fileName = if (o.has("file")) o.optString("file") else null,
                        zIndex = o.optInt("z", i),
                        locked = o.optBoolean("lock", false),
                        flipH = o.optBoolean("fh", false),
                        flipV = o.optBoolean("fv", false),
                        aspectLocked = o.optBoolean("al", false),
                        dashStyle = enumOrDefault(o.optString("ds"), StrokeDashStyle.SOLID),
                        cornerRadiusDp = o.optDouble("cr", 8.0).toFloat().coerceIn(0f, 32f),
                        hasShadow = o.optBoolean("sh", false),
                        arrowStyle = enumOrDefault(o.optString("as"), ArrowHeadStyle.SINGLE),
                        maskShape = enumOrDefault(o.optString("ms"), OverlayMaskShape.NONE),
                        tightFit = o.optBoolean("tf", false),
                        equationVariant = enumOrDefault(o.optString("ev"), EquationVariant.TEXTBOOK_LATEX),
                    )
                )
            }
        }

        val ink = mutableListOf<InkStroke>()
        root.optJSONArray("ink")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                val ptsArr = o.optJSONArray("pts")
                val pts = mutableListOf<NormalizedPoint>()
                if (ptsArr != null) {
                    var idx = 0
                    while (idx + 1 < ptsArr.length()) {
                        pts.add(NormalizedPoint(ptsArr.optDouble(idx).toFloat(), ptsArr.optDouble(idx + 1).toFloat()))
                        idx += 2
                    }
                }
                if (pts.size >= 2) {
                    ink.add(InkStroke(o.optString("id", UUID.randomUUID().toString()), o.optInt("pg", 0), pts, o.optInt("c", 0xFF1F242D.toInt()), o.optDouble("w", 4.0).toFloat(), o.optDouble("op", 1.0).toFloat(), enumOrDefault(o.optString("t"), InkTool.PEN)))
                }
            }
        }

        val pdfTx = mutableListOf<PdfPageTransform>()
        root.optJSONArray("pdfTx")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                pdfTx.add(PdfPageTransform(o.optInt("src", i), o.optInt("rot", 0), o.optBoolean("blank", false)))
            }
        }

        return WordDocument(
            id = root.optString("id", UUID.randomUUID().toString()),
            title = root.optString("title", "Untitled"),
            blocks = blocks,
            pageSetup = setup,
            comments = comments,
            footnotes = footnotes,
            bookmarks = bookmarks,
            overlays = overlays,
            inkStrokes = ink,
            sourcePdfFile = if (root.has("sourcePdfFile")) root.optString("sourcePdfFile") else null,
            pdfPageTransforms = pdfTx,
            trackChangesEnabled = root.optBoolean("trackChanges", false),
            markedAsFinal = root.optBoolean("final", false),
            wordGoal = root.optInt("wordGoal", 0),
            pinHash = if (root.has("pinHash")) root.optString("pinHash") else null,
            metadata = root.optJSONObject("meta")?.let { m ->
                DocumentMetadata(
                    author = m.optString("a", ""),
                    subject = m.optString("s", ""),
                    keywords = m.optString("k", ""),
                    category = m.optString("cat", ""),
                    company = m.optString("co", ""),
                )
            } ?: DocumentMetadata(),
            scratchpadNotes = root.optString("notes", ""),
            defaultEquationVariant = enumOrDefault(root.optString("dev"), EquationVariant.TEXTBOOK_LATEX),
            createdAt = root.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = root.optLong("updatedAt", System.currentTimeMillis()),
        )
    }

    private fun blockFromJson(obj: JSONObject): DocBlock? = when (obj.optString("type")) {
        "p" -> {
            val text = obj.optString("text", "")
            val spans = mutableListOf<TextSpanRange>()
            obj.optJSONArray("spans")?.let { arr ->
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { s ->
                    val start = s.optInt("s").coerceIn(0, text.length)
                    val end = s.optInt("e").coerceIn(start, text.length)
                    if (end > start) {
                        spans.add(TextSpanRange(start, end, InlineStyle(
                            bold = s.optBoolean("b"), italic = s.optBoolean("i"),
                            underline = s.optBoolean("u"), strikethrough = s.optBoolean("st"),
                            doubleStrike = s.optBoolean("dst"),
                            superscript = s.optBoolean("sup"), subscript = s.optBoolean("sub"),
                            colorArgb = if (s.has("c")) s.optInt("c") else null,
                            highlightArgb = if (s.has("bg")) s.optInt("bg") else null,
                            fontFamily = if (s.has("ff")) s.optString("ff") else null,
                            fontSizeSp = if (s.has("fs")) s.optDouble("fs").toFloat() else null,
                            letterSpacingSp = if (s.has("lsp")) s.optDouble("lsp").toFloat() else null,
                            linkUrl = if (s.has("url")) s.optString("url") else null,
                        )))
                    }
                }
            }
            DocBlock.Paragraph(
                id = obj.optString("id", UUID.randomUUID().toString()),
                text = text, spans = spans,
                kind = enumOrDefault(obj.optString("kind"), ParagraphKind.NORMAL),
                align = enumOrDefault(obj.optString("align"), DocAlign.LEFT),
                listType = enumOrDefault(obj.optString("list"), ListType.NONE),
                bulletGlyph = enumOrDefault(obj.optString("bglyph"), BulletGlyph.DOT),
                numberingStyle = enumOrDefault(obj.optString("nstyle"), NumberingStyle.DECIMAL),
                isChecked = obj.optBoolean("checked", false),
                indentLevel = obj.optInt("indent", 0).coerceIn(0, 6),
                firstLineIndentDp = obj.optDouble("fli", 0.0).toFloat(),
                lineSpacingMultiplier = obj.optDouble("ls", 1.35).toFloat().coerceIn(1.0f, 2.5f),
                spaceBeforeDp = obj.optDouble("sb", 0.0).toFloat(),
                spaceAfterDp = obj.optDouble("sa", 6.0).toFloat(),
                defaultFontFamily = obj.optString("ff", "Inter"),
                defaultFontSizeSp = obj.optDouble("fs", 14.0).toFloat().coerceIn(8f, 72f),
                shadingColorArgb = if (obj.has("shade")) obj.optInt("shade") else null,
                borderStyle = enumOrDefault(obj.optString("pbdr"), ParagraphBorderStyle.NONE),
                dropCap = obj.optBoolean("dcap", false),
                locked = obj.optBoolean("lock", false),
                isRtl = obj.optBoolean("rtl", false),
                keepWithNext = obj.optBoolean("kwn", false),
                pageBreakBefore = obj.optBoolean("pbb", false),
                letterSpacingSp = obj.optDouble("plsp", 0.0).toFloat().coerceIn(-1.5f, 8f),
                textEffect = enumOrDefault(obj.optString("tfx"), TextEffectStyle.NONE),
            )
        }
        "tbl" -> {
            val rows = mutableListOf<List<TableCellData>>()
            obj.optJSONArray("rows")?.let { ra ->
                for (r in 0 until ra.length()) ra.optJSONArray(r)?.let { ca ->
                    val row = mutableListOf<TableCellData>()
                    for (c in 0 until ca.length()) {
                        val cell = ca.optJSONObject(c)
                        row.add(
                            if (cell != null) TableCellData(
                                text = cell.optString("t"),
                                bold = cell.optBoolean("b"),
                                align = enumOrDefault(cell.optString("a"), DocAlign.LEFT),
                                bgColorArgb = if (cell.has("bg")) cell.optInt("bg") else null,
                                textColorArgb = if (cell.has("tc")) cell.optInt("tc") else null,
                                colSpan = cell.optInt("cs", 1).coerceAtLeast(1),
                            ) else TableCellData()
                        )
                    }
                    if (row.isNotEmpty()) rows.add(row)
                }
            }
            if (rows.isEmpty()) null else DocBlock.Table(
                id = obj.optString("id", UUID.randomUUID().toString()),
                rows = rows,
                hasHeaderRow = obj.optBoolean("hdr", true),
                stylePreset = enumOrDefault(obj.optString("preset"), TableStylePreset.BLUE_HEADER),
                borderStyle = enumOrDefault(obj.optString("bdrStyle"), TableBorderStyle.FULL_GRID),
                repeatHeaderRow = obj.optBoolean("repHdr", true),
                rowHeightDp = obj.optDouble("rh", 0.0).toFloat().coerceIn(0f, 120f),
                borderWidthPt = obj.optDouble("bw", 0.8).toFloat().coerceIn(0.25f, 6f),
                bandedRows = obj.optBoolean("br", false),
                bandedColumns = obj.optBoolean("bc", false),
                highlightFirstCol = obj.optBoolean("fc", false),
                hasTotalRow = obj.optBoolean("tr", false),
            )
        }
        "img" -> {
            val f = obj.optString("file")
            if (f.isBlank()) null else DocBlock.Image(
                id = obj.optString("id", UUID.randomUUID().toString()),
                fileName = f,
                caption = obj.optString("cap"),
                widthFraction = obj.optDouble("wf", 0.9).toFloat().coerceIn(0.25f, 1.0f),
                align = enumOrDefault(obj.optString("align"), DocAlign.CENTER),
                isDrawing = obj.optBoolean("draw"),
                hasBorder = obj.optBoolean("bdr"),
                filterMode = enumOrDefault(obj.optString("flt"), ImageFilterMode.ORIGINAL),
                rotationDeg = obj.optInt("rot", 0),
                frameStyle = enumOrDefault(obj.optString("frame"), ImageFrameStyle.NONE),
                autoFigureNumber = obj.optBoolean("afn", false),
                maskShape = enumOrDefault(obj.optString("ms"), OverlayMaskShape.NONE),
                offsetXDp = obj.optDouble("ox", 0.0).toFloat().coerceIn(-300f, 300f),
                offsetYDp = obj.optDouble("oy", 0.0).toFloat().coerceIn(-300f, 300f),
            )
        }
        "div" -> DocBlock.Divider(obj.optString("id", UUID.randomUUID().toString()), enumOrDefault(obj.optString("style"), DividerStyle.SOLID))
        "pb" -> DocBlock.PageBreak(obj.optString("id", UUID.randomUUID().toString()))
        "chart" -> {
            val labels = mutableListOf<String>()
            obj.optJSONArray("labels")?.let { for (i in 0 until it.length()) labels.add(it.optString(i)) }
            val series = mutableListOf<ChartSeries>()
            obj.optJSONArray("series")?.let { sa ->
                for (i in 0 until sa.length()) sa.optJSONObject(i)?.let { so ->
                    val vals = mutableListOf<Float>()
                    so.optJSONArray("v")?.let { va -> for (j in 0 until va.length()) vals.add(va.optDouble(j).toFloat()) }
                    series.add(ChartSeries(so.optString("n", "Series"), vals, so.optInt("c", 0xFF2B579A.toInt())))
                }
            }
            DocBlock.Chart(
                obj.optString("id", UUID.randomUUID().toString()),
                enumOrDefault(obj.optString("ct"), ChartType.BAR),
                obj.optString("title", "Chart"),
                labels.ifEmpty { listOf("A", "B") },
                series,
                obj.optBoolean("leg", true),
                obj.optBoolean("vals", true),
                offsetXDp = obj.optDouble("ox", 0.0).toFloat().coerceIn(-300f, 300f),
                offsetYDp = obj.optDouble("oy", 0.0).toFloat().coerceIn(-300f, 300f),
                blockScale = obj.optDouble("bs", 1.0).toFloat().coerceIn(0.4f, 2.2f),
            )
        }
        "diag" -> {
            val nodes = mutableListOf<String>()
            obj.optJSONArray("nodes")?.let { for (i in 0 until it.length()) nodes.add(it.optString(i)) }
            DocBlock.Diagram(
                obj.optString("id", UUID.randomUUID().toString()),
                enumOrDefault(obj.optString("dt"), DiagramType.PROCESS),
                obj.optString("title", "Diagram"),
                nodes.ifEmpty { listOf("Step 1", "Step 2") },
                obj.optInt("c", 0xFF2B579A.toInt()),
                offsetXDp = obj.optDouble("ox", 0.0).toFloat().coerceIn(-300f, 300f),
                offsetYDp = obj.optDouble("oy", 0.0).toFloat().coerceIn(-300f, 300f),
                blockScale = obj.optDouble("bs", 1.0).toFloat().coerceIn(0.4f, 2.2f),
            )
        }
        "eq" -> DocBlock.Equation(
            id = obj.optString("id", UUID.randomUUID().toString()),
            formula = obj.optString("f"),
            label = obj.optString("lbl"),
            boxStyle = enumOrDefault(obj.optString("bx"), EquationBoxStyle.NONE),
            align = enumOrDefault(obj.optString("al"), EquationAlign.CENTER),
            scale = obj.optDouble("sc", 1.0).toFloat().coerceIn(0.35f, 3.5f),
            inkColorArgb = if (obj.has("ic")) obj.optInt("ic") else null,
            isCompact = obj.optBoolean("cmp", false),
            autoWrap = obj.optBoolean("aw", true),
            borderWidthDp = obj.optDouble("bw", 1.0).toFloat().coerceIn(0.25f, 8f),
            tightPadding = obj.optBoolean("tp", false),
            offsetXDp = obj.optDouble("ox", 0.0).toFloat().coerceIn(-300f, 300f),
            offsetYDp = obj.optDouble("oy", 0.0).toFloat().coerceIn(-300f, 300f),
            variant = enumOrDefault(obj.optString("ev"), EquationVariant.TEXTBOOK_LATEX),
        )
        "qr" -> DocBlock.CodeBlockQr(
            obj.optString("id", UUID.randomUUID().toString()),
            obj.optString("p"),
            obj.optBoolean("isQr", true),
            obj.optString("cap"),
            offsetXDp = obj.optDouble("ox", 0.0).toFloat().coerceIn(-300f, 300f),
            offsetYDp = obj.optDouble("oy", 0.0).toFloat().coerceIn(-300f, 300f),
            blockScale = obj.optDouble("bs", 1.0).toFloat().coerceIn(0.4f, 2.2f),
        )
        "cover" -> DocBlock.CoverPage(obj.optString("id", UUID.randomUUID().toString()), enumOrDefault(obj.optString("st"), CoverStyle.MODERN_SLATE), obj.optString("title", "Title"), obj.optString("sub"), obj.optString("auth"), obj.optString("dt"), obj.optInt("c", 0xFF2B579A.toInt()))
        "toc" -> DocBlock.TableOfContents(obj.optString("id", UUID.randomUUID().toString()), obj.optString("title", "Table of Contents"))
        "lof" -> DocBlock.ListOfFigures(obj.optString("id", UUID.randomUUID().toString()), obj.optString("title", "Tables & Figures"))
        "bib" -> DocBlock.Bibliography(obj.optString("id", UUID.randomUUID().toString()), obj.optString("title", "References"), enumOrDefault(obj.optString("st"), CitationStyle.APA))
        "secb" -> DocBlock.SectionBreak(
            id = obj.optString("id", UUID.randomUUID().toString()),
            label = obj.optString("lbl", "Section Break (Next Page)"),
            orientationOverride = if (obj.has("ori")) enumOrDefault(obj.optString("ori"), PageOrientation.PORTRAIT) else null,
            columnsOverride = if (obj.has("cols")) obj.optInt("cols").coerceIn(1, 3) else null,
        )
        "wa" -> DocBlock.WordArt(
            id = obj.optString("id", UUID.randomUUID().toString()),
            text = obj.optString("t", "WordArt Heading"),
            style = enumOrDefault(obj.optString("st"), WordArtStyle.GRADIENT_BLUE),
            fontFamily = obj.optString("ff", "Inter"),
            fontSizeSp = obj.optDouble("fs", 26.0).toFloat().coerceIn(14f, 64f),
            offsetXDp = obj.optDouble("ox", 0.0).toFloat().coerceIn(-300f, 300f),
            offsetYDp = obj.optDouble("oy", 0.0).toFloat().coerceIn(-300f, 300f),
            blockScale = obj.optDouble("bs", 1.0).toFloat().coerceIn(0.4f, 2.2f),
        )
        "form" -> {
            val opts = mutableListOf<String>()
            obj.optJSONArray("opts")?.let { for (i in 0 until it.length()) opts.add(it.optString(i)) }
            DocBlock.FormField(
                id = obj.optString("id", UUID.randomUUID().toString()),
                label = obj.optString("lbl", "Field"),
                fieldType = obj.optString("ft", "LINE"),
                options = opts,
                value = obj.optString("val", ""),
            )
        }
        "mcq" -> {
            val opts = mutableListOf<String>()
            obj.optJSONArray("opts")?.let { for (i in 0 until it.length()) opts.add(it.optString(i)) }
            DocBlock.McqGroup(
                id = obj.optString("id", UUID.randomUUID().toString()),
                question = obj.optString("q", "Question?"),
                options = opts.ifEmpty { listOf("Option 1", "Option 2", "Option 3", "Option 4") },
                bengaliLabels = obj.optBoolean("bn", false),
                twoColumns = obj.optBoolean("tc", true),
                answerIndex = if (obj.has("ans")) obj.optInt("ans") else null,
            )
        }
        "idx" -> DocBlock.IndexBlock(obj.optString("id", UUID.randomUUID().toString()), obj.optString("title", "Index (A–Z)"))
        "xref" -> DocBlock.CrossRef(
            id = obj.optString("id", UUID.randomUUID().toString()),
            targetBlockId = obj.optString("tid", ""),
            label = obj.optString("lbl", "Reference"),
            prefix = obj.optString("pfx", "See"),
        )
        else -> null
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, fallback: T): T {
        if (name.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
    }
}
