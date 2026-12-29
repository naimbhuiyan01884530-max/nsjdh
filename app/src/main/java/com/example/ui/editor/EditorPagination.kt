package com.example.ui.editor

import com.example.data.model.DocBlock
import com.example.data.model.ListType
import com.example.data.model.PageSetup
import com.example.data.model.ParagraphBorderStyle
import com.example.data.model.ParagraphKind
import kotlin.math.ceil
import kotlin.math.max

data class PageSlice(
    val pageIndex: Int,
    val blockIndices: List<Int>,
    val isCoverPage: Boolean = false,
)

/**
 * Lightweight, allocation-free physical pagination engine in PDF points.
 * Automatically splits document blocks across pages as soon as a page reaches
 * its physical content capacity (matching PdfExportEngine margins/header/footer).
 */
fun paginateBlocks(
    blocks: List<DocBlock>,
    setup: PageSetup,
    footnoteCount: Int = 0,
): List<PageSlice> {
    if (blocks.isEmpty()) return listOf(PageSlice(0, emptyList()))

    val pageW = setup.effWidthPt().toFloat().coerceAtLeast(180f)
    val pageH = setup.effHeightPt().toFloat().coerceAtLeast(220f)
    val mLeft = setup.effLeftPt()
    val mRight = setup.effRightPt()
    val mTop = setup.effTopPt()
    val mBottom = setup.effBottomPt()
    val headerReserve = if (setup.headerText.isNotBlank()) 22f else 0f
    val footerReserve = if (setup.footerText.isNotBlank() || setup.showPageNumbers) 26f else 0f
    val colCount = setup.columns.coerceIn(1, 3)
    val contentW = ((pageW - mLeft - mRight) / colCount).coerceAtLeast(90f)
    val fullW = (pageW - mLeft - mRight).coerceAtLeast(90f)
    val pageCap = (pageH - mTop - mBottom - headerReserve - footerReserve).coerceAtLeast(140f)

    val pages = mutableListOf<PageSlice>()
    var cur = mutableListOf<Int>()
    var usedY = 0f

    fun flushPage(isCover: Boolean = false) {
        pages.add(PageSlice(pageIndex = pages.size, blockIndices = cur, isCoverPage = isCover))
        cur = mutableListOf()
        usedY = 0f
    }

    for (idx in blocks.indices) {
        val block = blocks[idx]
        when (block) {
            is DocBlock.PageBreak -> {
                // Keep page break marker on current page so user can select/delete it, then force new page
                cur.add(idx)
                flushPage()
            }
            is DocBlock.CoverPage -> {
                if (cur.isNotEmpty()) flushPage()
                cur.add(idx)
                flushPage(isCover = true)
            }
            else -> {
                val estH = estimateBlockHeightPt(block, contentW, fullW)
                if (cur.isNotEmpty() && usedY + estH > pageCap) {
                    flushPage()
                }
                cur.add(idx)
                usedY += estH
            }
        }
    }

    // Reserve minimal space for footnotes on the final page if needed
    val fnH = if (footnoteCount > 0) footnoteCount * 14f + 16f else 0f
    if (cur.isNotEmpty() && fnH > 0f && usedY + fnH > pageCap && pages.isEmpty()) {
        // Still keep footnotes with document gracefully
    }
    if (cur.isNotEmpty() || pages.isEmpty()) {
        flushPage()
    }

    return pages
}

private fun estimateBlockHeightPt(block: DocBlock, colW: Float, fullW: Float): Float = when (block) {
    is DocBlock.Paragraph -> {
        val indentPt = block.indentLevel * 18f + block.firstLineIndentDp +
            if (block.listType != ListType.NONE) 18f else 0f
        val availW = (colW - indentPt).coerceAtLeast(60f)
        val fontSize = block.defaultFontSizeSp.coerceIn(8f, 44f)
        val lineH = fontSize * block.lineSpacingMultiplier.coerceIn(1.0f, 2.5f)
        val text = block.text
        val lines = if (text.isEmpty()) {
            1
        } else {
            var count = 0
            val parts = text.split('\n')
            for (part in parts) {
                if (part.isEmpty()) {
                    count += 1
                } else {
                    // Bengali & wide glyphs occupy slightly more horizontal width on average
                    var visualUnits = 0f
                    for (ch in part) {
                        visualUnits += when {
                            ch == ' ' -> 0.3f
                            ch.code in 0x0980..0x09FF -> 0.56f
                            ch.isUpperCase() -> 0.64f
                            ch in "iljt.,!|:;'`()" -> 0.28f
                            ch in "mwMW@%" -> 0.86f
                            else -> 0.52f
                        }
                    }
                    val estTextW = visualUnits * fontSize
                    count += max(1, ceil((estTextW / availW).toDouble()).toInt())
                }
            }
            count
        }
        val extraPad = when {
            block.kind == ParagraphKind.CODE -> 18f
            block.kind == ParagraphKind.QUOTE || block.kind == ParagraphKind.CALLOUT -> 10f
            block.borderStyle == ParagraphBorderStyle.BOX -> 16f
            else -> 2f
        }
        (lines * lineH) + block.spaceBeforeDp + block.spaceAfterDp + extraPad + 4f
    }
    is DocBlock.Table -> {
        val rowCount = block.rows.size.coerceAtLeast(1)
        rowCount * 28f + 22f
    }
    is DocBlock.Image -> {
        val w = fullW * block.widthFraction.coerceIn(0.25f, 1f)
        val estH = (w * 0.62f).coerceIn(72f, 360f)
        estH + if (block.caption.isNotBlank()) 22f else 14f
    }
    is DocBlock.Divider -> 24f
    is DocBlock.PageBreak -> 26f
    is DocBlock.Chart -> 185f
    is DocBlock.Diagram -> 130f
    is DocBlock.Equation -> {
        val nl = block.formula.count { it == '\n' } + 1
        val hasTall = block.formula.contains("\\frac") || block.formula.contains("\\sum") ||
            block.formula.contains("\\int") || block.formula.contains("\\mat")
        max(52f, nl * 28f + if (hasTall) 26f else 18f)
    }
    is DocBlock.CodeBlockQr -> if (block.isQr) 118f else 84f
    is DocBlock.CoverPage -> 600f
    is DocBlock.TableOfContents -> 130f
    is DocBlock.ListOfFigures -> 95f
    is DocBlock.Bibliography -> 110f
}
