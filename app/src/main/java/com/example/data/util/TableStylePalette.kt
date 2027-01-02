package com.example.data.util

import com.example.data.model.DocBlock
import com.example.data.model.TableBorderStyle
import com.example.data.model.TableStylePreset

data class TableVisualTheme(
    val headerBgArgb: Int?,
    val headerInkIsDark: Boolean,
    val bandRowBgArgb: Int,
    val bandColBgArgb: Int,
    val firstColBgArgb: Int,
    val totalRowBgArgb: Int,
    val borderArgb: Int,
    val headerBgHex: String?,
    val bandRowBgHex: String,
    val bandColBgHex: String,
    val firstColBgHex: String,
    val totalRowBgHex: String,
    val borderHex: String,
    val isDarkHeader: Boolean,
    val isBooktabsDefault: Boolean = false,
)

object TableStylePalette {
    fun of(preset: TableStylePreset): TableVisualTheme = when (preset) {
        TableStylePreset.CLASSIC -> TableVisualTheme(
            headerBgArgb = 0xFFE6ECF5.toInt(), headerInkIsDark = true,
            bandRowBgArgb = 0xFFF4F6FA.toInt(), bandColBgArgb = 0xFFF2F5FA.toInt(),
            firstColBgArgb = 0xFFEEF3FA.toInt(), totalRowBgArgb = 0xFFE6ECF5.toInt(),
            borderArgb = 0xFF9AA5B4.toInt(),
            headerBgHex = "E6ECF5", bandRowBgHex = "F4F6FA", bandColBgHex = "F2F5FA",
            firstColBgHex = "EEF3FA", totalRowBgHex = "E6ECF5", borderHex = "9AA5B4",
            isDarkHeader = false,
        )
        TableStylePreset.BLUE_HEADER -> TableVisualTheme(
            headerBgArgb = 0xFF2B579A.toInt(), headerInkIsDark = false,
            bandRowBgArgb = 0xFFEDF3FC.toInt(), bandColBgArgb = 0xFFF0F5FC.toInt(),
            firstColBgArgb = 0xFFE8F0FB.toInt(), totalRowBgArgb = 0xFFD9E5F5.toInt(),
            borderArgb = 0xFF8EA9D0.toInt(),
            headerBgHex = "2B579A", bandRowBgHex = "EDF3FC", bandColBgHex = "F0F5FC",
            firstColBgHex = "E8F0FB", totalRowBgHex = "D9E5F5", borderHex = "8EA9D0",
            isDarkHeader = true,
        )
        TableStylePreset.EMERALD_HEADER -> TableVisualTheme(
            headerBgArgb = 0xFF0F6B4E.toInt(), headerInkIsDark = false,
            bandRowBgArgb = 0xFFEBF6F2.toInt(), bandColBgArgb = 0xFFEFF8F5.toInt(),
            firstColBgArgb = 0xFFE3F3ED.toInt(), totalRowBgArgb = 0xFFD3ECE3.toInt(),
            borderArgb = 0xFF7BB8A2.toInt(),
            headerBgHex = "0F6B4E", bandRowBgHex = "EBF6F2", bandColBgHex = "EFF8F5",
            firstColBgHex = "E3F3ED", totalRowBgHex = "D3ECE3", borderHex = "7BB8A2",
            isDarkHeader = true,
        )
        TableStylePreset.CRIMSON_ACCENT -> TableVisualTheme(
            headerBgArgb = 0xFF8B1E3F.toInt(), headerInkIsDark = false,
            bandRowBgArgb = 0xFFFAF0F3.toInt(), bandColBgArgb = 0xFFFCF3F6.toInt(),
            firstColBgArgb = 0xFFF7E8ED.toInt(), totalRowBgArgb = 0xFFF1D8E0.toInt(),
            borderArgb = 0xFFC98EA0.toInt(),
            headerBgHex = "8B1E3F", bandRowBgHex = "FAF0F3", bandColBgHex = "FCF3F6",
            firstColBgHex = "F7E8ED", totalRowBgHex = "F1D8E0", borderHex = "C98EA0",
            isDarkHeader = true,
        )
        TableStylePreset.AMBER_LEDGER -> TableVisualTheme(
            headerBgArgb = 0xFFB45309.toInt(), headerInkIsDark = false,
            bandRowBgArgb = 0xFFFDF6EC.toInt(), bandColBgArgb = 0xFFFEF8F0.toInt(),
            firstColBgArgb = 0xFFFAEEE0.toInt(), totalRowBgArgb = 0xFFF8E3C6.toInt(),
            borderArgb = 0xFFD9A76A.toInt(),
            headerBgHex = "B45309", bandRowBgHex = "FDF6EC", bandColBgHex = "FEF8F0",
            firstColBgHex = "FAEEE0", totalRowBgHex = "F8E3C6", borderHex = "D9A76A",
            isDarkHeader = true,
        )
        TableStylePreset.DARK_SLATE -> TableVisualTheme(
            headerBgArgb = 0xFF253042.toInt(), headerInkIsDark = false,
            bandRowBgArgb = 0xFFEEF1F6.toInt(), bandColBgArgb = 0xFFF1F4F8.toInt(),
            firstColBgArgb = 0xFFE6EAF2.toInt(), totalRowBgArgb = 0xFFD9E0EB.toInt(),
            borderArgb = 0xFF7A8699.toInt(),
            headerBgHex = "253042", bandRowBgHex = "EEF1F6", bandColBgHex = "F1F4F8",
            firstColBgHex = "E6EAF2", totalRowBgHex = "D9E0EB", borderHex = "7A8699",
            isDarkHeader = true,
        )
        TableStylePreset.STRIPED -> TableVisualTheme(
            headerBgArgb = 0xFF3B5B8C.toInt(), headerInkIsDark = false,
            bandRowBgArgb = 0xFFEEF2F7.toInt(), bandColBgArgb = 0xFFF2F5FA.toInt(),
            firstColBgArgb = 0xFFE8EEF6.toInt(), totalRowBgArgb = 0xFFDDE5F1.toInt(),
            borderArgb = 0xFFA5B4C9.toInt(),
            headerBgHex = "3B5B8C", bandRowBgHex = "EEF2F7", bandColBgHex = "F2F5FA",
            firstColBgHex = "E8EEF6", totalRowBgHex = "DDE5F1", borderHex = "A5B4C9",
            isDarkHeader = true,
        )
        TableStylePreset.BOOKTABS -> TableVisualTheme(
            headerBgArgb = null, headerInkIsDark = true,
            bandRowBgArgb = 0xFFF5F6F8.toInt(), bandColBgArgb = 0xFFF5F6F8.toInt(),
            firstColBgArgb = 0xFFF2F4F7.toInt(), totalRowBgArgb = 0xFFF1F3F6.toInt(),
            borderArgb = 0xFF1F242D.toInt(),
            headerBgHex = null, bandRowBgHex = "F5F6F8", bandColBgHex = "F5F6F8",
            firstColBgHex = "F2F4F7", totalRowBgHex = "F1F3F6", borderHex = "1F242D",
            isDarkHeader = false, isBooktabsDefault = true,
        )
        TableStylePreset.PLAIN_GRID -> TableVisualTheme(
            headerBgArgb = null, headerInkIsDark = true,
            bandRowBgArgb = 0xFFF4F5F7.toInt(), bandColBgArgb = 0xFFF4F5F7.toInt(),
            firstColBgArgb = 0xFFF0F2F5.toInt(), totalRowBgArgb = 0xFFEBEEF2.toInt(),
            borderArgb = 0xFF9CA3AF.toInt(),
            headerBgHex = null, bandRowBgHex = "F4F5F7", bandColBgHex = "F4F5F7",
            firstColBgHex = "F0F2F5", totalRowBgHex = "EBEEF2", borderHex = "9CA3AF",
            isDarkHeader = false,
        )
        TableStylePreset.MINIMAL -> TableVisualTheme(
            headerBgArgb = null, headerInkIsDark = true,
            bandRowBgArgb = 0xFFF7F8FA.toInt(), bandColBgArgb = 0xFFF7F8FA.toInt(),
            firstColBgArgb = 0xFFF4F6F9.toInt(), totalRowBgArgb = 0xFFF0F2F5.toInt(),
            borderArgb = 0xFFD1D5DB.toInt(),
            headerBgHex = null, bandRowBgHex = "F7F8FA", bandColBgHex = "F7F8FA",
            firstColBgHex = "F4F6F9", totalRowBgHex = "F0F2F5", borderHex = "D1D5DB",
            isDarkHeader = false,
        )
    }

    fun effectiveBorderStyle(block: DocBlock.Table): TableBorderStyle =
        if (block.stylePreset == TableStylePreset.BOOKTABS && block.borderStyle == TableBorderStyle.FULL_GRID) {
            TableBorderStyle.BOOKTABS
        } else if (block.stylePreset == TableStylePreset.MINIMAL && block.borderStyle == TableBorderStyle.FULL_GRID) {
            TableBorderStyle.MINIMAL
        } else block.borderStyle

    fun cellBackgroundArgb(block: DocBlock.Table, rIdx: Int, cIdx: Int): Int? {
        val row = block.rows.getOrNull(rIdx) ?: return null
        row.getOrNull(cIdx)?.bgColorArgb?.let { return it }
        val theme = of(block.stylePreset)
        val isHdr = block.hasHeaderRow && rIdx == 0
        val isTotal = block.hasTotalRow && rIdx == block.rows.lastIndex && rIdx > 0
        val showBandedRows = block.bandedRows || block.stylePreset == TableStylePreset.STRIPED
        return when {
            isHdr -> theme.headerBgArgb
            isTotal -> theme.totalRowBgArgb
            block.highlightFirstCol && cIdx == 0 -> theme.firstColBgArgb
            showBandedRows && (if (block.hasHeaderRow) (rIdx - 1) else rIdx) % 2 == 1 -> theme.bandRowBgArgb
            block.bandedColumns && cIdx % 2 == 1 -> theme.bandColBgArgb
            else -> null
        }
    }

    fun cellBackgroundHex(block: DocBlock.Table, rIdx: Int, cIdx: Int): String? {
        val argb = cellBackgroundArgb(block, rIdx, cIdx) ?: return null
        return String.format("%06X", argb and 0xFFFFFF)
    }
}
