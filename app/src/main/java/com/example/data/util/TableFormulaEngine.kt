package com.example.data.util

import com.example.data.model.DocBlock
import com.example.data.model.TableCellData
import java.util.Locale
import kotlin.math.abs

object TableFormulaEngine {

    /**
     * Evaluates simple live table formulas for display:
     * =SUM, =AVG, =MIN, =MAX, =COUNT (computed across numeric values above the current row in the same column).
     */
    fun evaluateCell(table: DocBlock.Table, rowIdx: Int, colIdx: Int): String {
        val raw = table.rows.getOrNull(rowIdx)?.getOrNull(colIdx)?.text ?: return ""
        val trimmed = raw.trim()
        if (!trimmed.startsWith("=")) return raw
        val fn = trimmed.removePrefix("=").substringBefore('(').trim().uppercase(Locale.US)
        val nums = mutableListOf<Double>()
        for (r in 0 until rowIdx) {
            val txt = table.rows.getOrNull(r)?.getOrNull(colIdx)?.text?.trim()?.replace(",", "") ?: continue
            txt.toDoubleOrNull()?.let { nums.add(it) }
        }
        if (nums.isEmpty()) return if (fn == "COUNT") "0" else "—"
        val value = when (fn) {
            "SUM" -> nums.sum()
            "AVG", "AVERAGE" -> nums.average()
            "MIN" -> nums.minOrNull() ?: 0.0
            "MAX" -> nums.maxOrNull() ?: 0.0
            "COUNT" -> nums.size.toDouble()
            else -> return raw
        }
        return if (abs(value - value.toLong()) < 1e-6) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
    }

    fun sortRows(table: DocBlock.Table, colIdx: Int, ascending: Boolean): DocBlock.Table {
        val header = if (table.hasHeaderRow && table.rows.isNotEmpty()) listOf(table.rows.first()) else emptyList()
        val body = if (table.hasHeaderRow && table.rows.isNotEmpty()) table.rows.drop(1) else table.rows
        val allNumeric = body.all { row ->
            val v = row.getOrNull(colIdx)?.text?.trim()?.replace(",", "").orEmpty()
            v.isEmpty() || v.toDoubleOrNull() != null
        }
        val sorted = if (allNumeric) {
            if (ascending) body.sortedBy { it.getOrNull(colIdx)?.text?.trim()?.replace(",", "")?.toDoubleOrNull() ?: Double.MAX_VALUE }
            else body.sortedByDescending { it.getOrNull(colIdx)?.text?.trim()?.replace(",", "")?.toDoubleOrNull() ?: -Double.MAX_VALUE }
        } else {
            if (ascending) body.sortedBy { it.getOrNull(colIdx)?.text?.lowercase(Locale.getDefault()).orEmpty() }
            else body.sortedByDescending { it.getOrNull(colIdx)?.text?.lowercase(Locale.getDefault()).orEmpty() }
        }
        return table.copy(rows = header + sorted)
    }

    fun addAutoSumRow(table: DocBlock.Table): DocBlock.Table {
        val colCount = table.rows.maxOfOrNull { it.size } ?: 1
        val sumRow = List(colCount) { ci ->
            if (ci == 0) TableCellData("Total", bold = true)
            else {
                val hasNum = table.rows.drop(if (table.hasHeaderRow) 1 else 0).any {
                    it.getOrNull(ci)?.text?.trim()?.replace(",", "")?.toDoubleOrNull() != null
                }
                TableCellData(if (hasNum) "=SUM()" else "", bold = true)
            }
        }
        return table.copy(rows = table.rows + listOf(sumRow))
    }

    fun toCsv(table: DocBlock.Table): String = table.rows.joinToString("\n") { row ->
        row.joinToString(",") { cell ->
            val t = cell.text
            if (t.contains(',') || t.contains('"') || t.contains('\n')) {
                "\"" + t.replace("\"", "\"\"") + "\""
            } else t
        }
    }

    fun fromCsv(csv: String): DocBlock.Table {
        val rows = mutableListOf<List<TableCellData>>()
        val lines = csv.replace("\r\n", "\n").split('\n').filter { it.isNotBlank() }
        lines.take(80).forEachIndexed { rIdx, line ->
            val cols = parseCsvLine(line)
            if (cols.isNotEmpty()) {
                rows.add(cols.take(12).map { TableCellData(it.trim(), bold = rIdx == 0) })
            }
        }
        if (rows.isEmpty()) return DocBlock.Table(rows = listOf(listOf(TableCellData("Col 1", true), TableCellData("Col 2", true))))
        val maxCols = rows.maxOf { it.size }
        val normalized = rows.map { r -> if (r.size < maxCols) r + List(maxCols - r.size) { TableCellData() } else r }
        return DocBlock.Table(rows = normalized, hasHeaderRow = true)
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> { cur.append('"'); i++ }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> { out.add(cur.toString()); cur.clear() }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}
