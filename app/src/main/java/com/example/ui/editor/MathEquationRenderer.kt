package com.example.ui.editor

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.ui.theme.isBengaliChar
import com.example.ui.theme.resolveBengaliTypeface
import kotlin.math.max

/**
 * AST nodes for lightweight offline textbook-grade math rendering.
 * Supports \frac{a}{b}, \sum_{l}^{u}, \prod_{l}^{u}, \int_{l}^{u}, \lim_{c},
 * \sqrt{x}, \sqrt[n]{x}, \mat{a,b;c,d}, superscripts ^{}, subscripts _{},
 * Greek/math symbols, and mixed Bengali/English text (including exam questions).
 */
sealed class MathNode {
    data class Row(val items: List<MathNode>) : MathNode()
    data class TextRun(val text: String) : MathNode()
    data class Fraction(val num: MathNode, val den: MathNode) : MathNode()
    data class Script(val base: MathNode, val sub: MathNode?, val sup: MathNode?) : MathNode()
    data class BigOp(val symbol: String, val lower: MathNode?, val upper: MathNode?, val isIntegral: Boolean = false) : MathNode()
    data class Limit(val condition: MathNode?) : MathNode()
    data class Root(val radicand: MathNode, val index: MathNode?) : MathNode()
    data class Matrix(val rows: List<List<MathNode>>) : MathNode()
}

private val LatexSymbolMap = mapOf(
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ", "epsilon" to "ε",
    "theta" to "θ", "lambda" to "λ", "mu" to "μ", "pi" to "π", "rho" to "ρ",
    "sigma" to "σ", "tau" to "τ", "phi" to "φ", "omega" to "ω",
    "Delta" to "Δ", "Gamma" to "Γ", "Theta" to "Θ", "Lambda" to "Λ", "Sigma" to "Σ", "Omega" to "Ω",
    "pm" to "±", "mp" to "∓", "times" to "×", "div" to "÷", "cdot" to "·",
    "neq" to "≠", "ne" to "≠", "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
    "approx" to "≈", "equiv" to "≡", "propto" to "∝", "infty" to "∞",
    "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "Rightarrow" to "⇒", "Leftrightarrow" to "⇔",
    "partial" to "∂", "nabla" to "∇", "in" to "∈", "notin" to "∉", "subset" to "⊂",
    "cup" to "∪", "cap" to "∩", "forall" to "∀", "exists" to "∃", "angle" to "∠", "deg" to "°",
    "therefore" to "∴", "because" to "∵", "dots" to "…", "cdots" to "⋯",
    "sin" to "sin", "cos" to "cos", "tan" to "tan", "cot" to "cot", "sec" to "sec", "csc" to "csc",
    "log" to "log", "ln" to "ln", "exp" to "exp",
)

class MathParser(private val input: String) {
    private var pos = 0

    fun parse(): MathNode = parseRow(stopAtCloseBrace = false)

    private fun parseRow(stopAtCloseBrace: Boolean): MathNode {
        val items = mutableListOf<MathNode>()
        while (pos < input.length) {
            val ch = input[pos]
            if (stopAtCloseBrace && ch == '}') {
                pos++
                break
            }
            if (ch == '}') {
                pos++
                continue
            }
            if (ch == '^' || ch == '_') {
                val base = if (items.isNotEmpty()) items.removeAt(items.lastIndex) else MathNode.TextRun("")
                var sub: MathNode? = null
                var sup: MathNode? = null
                while (pos < input.length && (input[pos] == '^' || input[pos] == '_')) {
                    val isSup = input[pos] == '^'
                    pos++
                    val arg = parseScriptArg()
                    if (isSup) sup = arg else sub = arg
                }
                items.add(MathNode.Script(base, sub, sup))
                continue
            }
            items.add(parseAtom())
        }
        return when (items.size) {
            0 -> MathNode.TextRun("")
            1 -> items[0]
            else -> MathNode.Row(items)
        }
    }

    private fun parseAtom(): MathNode {
        if (pos >= input.length) return MathNode.TextRun("")
        val ch = input[pos]
        if (ch == '{') {
            pos++
            return parseRow(stopAtCloseBrace = true)
        }
        if (ch == '\\') {
            return parseCommand()
        }
        // Unicode big operators typed directly by the user
        if (ch == '∑' || ch == '∏' || ch == '∫') {
            pos++
            return parseBigOpWithLimits(ch.toString(), isIntegral = ch == '∫')
        }
        if (ch == '√') {
            pos++
            skipSpaces()
            val rad = if (pos < input.length && (input[pos] == '{' || input[pos] == '(')) {
                if (input[pos] == '{') parseBracedGroup() else parseParenGroup()
            } else {
                parseSingleCharOrNumber()
            }
            return MathNode.Root(rad, null)
        }
        // Accumulate plain text run until a special char
        val start = pos
        while (pos < input.length) {
            val c = input[pos]
            if (c == '\\' || c == '{' || c == '}' || c == '^' || c == '_' || c == '∑' || c == '∏' || c == '∫' || c == '√') break
            pos++
        }
        return MathNode.TextRun(input.substring(start, pos))
    }

    private fun parseCommand(): MathNode {
        pos++ // skip '\'
        if (pos >= input.length) return MathNode.TextRun("")
        val cmdStart = pos
        while (pos < input.length && input[pos].isLetter()) pos++
        val cmd = input.substring(cmdStart, pos)
        return when (cmd) {
            "frac" -> {
                val num = parseBracedOrAtom()
                val den = parseBracedOrAtom()
                MathNode.Fraction(num, den)
            }
            "sum" -> parseBigOpWithLimits("∑", isIntegral = false)
            "prod" -> parseBigOpWithLimits("∏", isIntegral = false)
            "int" -> parseBigOpWithLimits("∫", isIntegral = true)
            "lim" -> {
                skipSpaces()
                val cond = if (pos < input.length && input[pos] == '_') {
                    pos++
                    parseScriptArg()
                } else null
                MathNode.Limit(cond)
            }
            "sqrt" -> {
                skipSpaces()
                var idxNode: MathNode? = null
                if (pos < input.length && input[pos] == '[') {
                    pos++
                    val s = pos
                    while (pos < input.length && input[pos] != ']') pos++
                    val idxText = input.substring(s, pos)
                    if (pos < input.length && input[pos] == ']') pos++
                    idxNode = MathParser(idxText).parse()
                }
                val rad = parseBracedOrAtom()
                MathNode.Root(rad, idxNode)
            }
            "mat", "pmatrix", "bmatrix" -> {
                val raw = readRawBraced()
                val rowStrings = raw.split(';').map { it.trim() }.filter { it.isNotEmpty() }
                val rows = rowStrings.map { r ->
                    r.split(',').map { c -> MathParser(c.trim()).parse() }
                }
                if (rows.isEmpty()) MathNode.TextRun("[ ]") else MathNode.Matrix(rows)
            }
            "" -> {
                val sym = input[pos].toString()
                pos++
                MathNode.TextRun(sym)
            }
            else -> {
                val mapped = LatexSymbolMap[cmd]
                if (mapped != null) MathNode.TextRun(mapped)
                else MathNode.TextRun(cmd)
            }
        }
    }

    private fun parseBigOpWithLimits(symbol: String, isIntegral: Boolean): MathNode {
        var lower: MathNode? = null
        var upper: MathNode? = null
        skipSpaces()
        while (pos < input.length && (input[pos] == '_' || input[pos] == '^')) {
            val isSup = input[pos] == '^'
            pos++
            val arg = parseScriptArg()
            if (isSup) upper = arg else lower = arg
            skipSpaces()
        }
        return MathNode.BigOp(symbol, lower, upper, isIntegral)
    }

    private fun parseBracedOrAtom(): MathNode {
        skipSpaces()
        return if (pos < input.length && input[pos] == '{') parseBracedGroup() else parseScriptArg()
    }

    private fun parseBracedGroup(): MathNode {
        skipSpaces()
        if (pos < input.length && input[pos] == '{') {
            pos++
            return parseRow(stopAtCloseBrace = true)
        }
        return MathNode.TextRun("")
    }

    private fun parseParenGroup(): MathNode {
        pos++ // '('
        val start = pos
        var depth = 1
        while (pos < input.length && depth > 0) {
            if (input[pos] == '(') depth++
            else if (input[pos] == ')') depth--
            if (depth > 0) pos++
        }
        val inner = input.substring(start, pos)
        if (pos < input.length && input[pos] == ')') pos++
        return MathParser(inner).parse()
    }

    private fun readRawBraced(): String {
        skipSpaces()
        if (pos >= input.length || input[pos] != '{') return ""
        pos++
        val start = pos
        var depth = 1
        while (pos < input.length && depth > 0) {
            if (input[pos] == '{') depth++
            else if (input[pos] == '}') depth--
            if (depth > 0) pos++
        }
        val inner = input.substring(start, pos)
        if (pos < input.length && input[pos] == '}') pos++
        return inner
    }

    private fun parseScriptArg(): MathNode {
        skipSpaces()
        if (pos >= input.length) return MathNode.TextRun("")
        return when (input[pos]) {
            '{' -> parseBracedGroup()
            '\\' -> parseCommand()
            else -> parseSingleCharOrNumber()
        }
    }

    private fun parseSingleCharOrNumber(): MathNode {
        val ch = input[pos]
        if (ch.isDigit()) {
            val s = pos
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
            return MathNode.TextRun(input.substring(s, pos))
        }
        pos++
        return MathNode.TextRun(ch.toString())
    }

    private fun skipSpaces() {
        while (pos < input.length && input[pos] == ' ') pos++
    }
}

private data class MeasuredMathBox(
    val width: Float,
    val ascent: Float, // distance above baseline (>0)
    val descent: Float, // distance below baseline (>0)
    val draw: (Canvas, Float, Float) -> Unit, // (canvas, leftX, baselineY)
) {
    val height: Float get() = ascent + descent
}

private class MathCanvasLayout(
    context: Context,
    private val inkColor: Int,
) {
    private val mathTypeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val bnTypeface = resolveBengaliTypeface(context, "Noto Serif Bengali", bold = false, italic = false)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun makeTextPaint(sizePx: Float, isBengali: Boolean): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkColor
        textSize = sizePx
        typeface = if (isBengali) bnTypeface else mathTypeface
    }

    private fun measureTextRun(text: String, sizePx: Float): MeasuredMathBox {
        if (text.isEmpty()) return MeasuredMathBox(0f, sizePx * 0.7f, sizePx * 0.2f) { _, _, _ -> }
        // Split mixed Bengali/Latin segments so conjuncts never break
        val segs = mutableListOf<Pair<String, Boolean>>()
        var i = 0
        while (i < text.length) {
            val isBn = isBengaliChar(text[i])
            val start = i
            while (i < text.length && (isBengaliChar(text[i]) == isBn || (isBn && (text[i] == '\u200C' || text[i] == '\u200D')))) i++
            segs.add(text.substring(start, i) to isBn)
        }
        var totalW = 0f
        var maxAsc = sizePx * 0.72f
        var maxDesc = sizePx * 0.22f
        val paints = segs.map { (str, isBn) ->
            val p = makeTextPaint(if (isBn) sizePx * 0.94f else sizePx, isBn)
            val fm = p.fontMetrics
            maxAsc = max(maxAsc, -fm.ascent)
            maxDesc = max(maxDesc, fm.descent)
            val w = p.measureText(str)
            Triple(str, p, w).also { totalW += w }
        }
        return MeasuredMathBox(totalW, maxAsc, maxDesc) { canvas, x, baseY ->
            var cx = x
            for ((str, p, w) in paints) {
                canvas.drawText(str, cx, baseY, p)
                cx += w
            }
        }
    }

    fun measure(node: MathNode, sizePx: Float): MeasuredMathBox = when (node) {
        is MathNode.TextRun -> measureTextRun(node.text, sizePx)

        is MathNode.Row -> {
            val boxes = node.items.map { measure(it, sizePx) }
            val totalW = boxes.sumOf { it.width.toDouble() }.toFloat()
            val maxAsc = boxes.maxOfOrNull { it.ascent } ?: (sizePx * 0.7f)
            val maxDesc = boxes.maxOfOrNull { it.descent } ?: (sizePx * 0.2f)
            MeasuredMathBox(totalW, maxAsc, maxDesc) { canvas, x, baseY ->
                var cx = x
                for (b in boxes) {
                    b.draw(canvas, cx, baseY)
                    cx += b.width
                }
            }
        }

        is MathNode.Fraction -> {
            val childSize = (sizePx * 0.84f).coerceAtLeast(8f)
            val numB = measure(node.num, childSize)
            val denB = measure(node.den, childSize)
            val padX = sizePx * 0.22f
            val barGap = sizePx * 0.18f
            val barThick = (sizePx * 0.068f).coerceAtLeast(1.2f)
            val axisOffset = sizePx * 0.26f // fraction bar sits at baseline - axisOffset
            val width = max(numB.width, denB.width) + padX * 2f
            val asc = axisOffset + barThick / 2f + barGap + numB.height
            val desc = max(0f, barThick / 2f + barGap + denB.height - axisOffset)
            MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                val barY = baseY - axisOffset
                linePaint.strokeWidth = barThick
                canvas.drawLine(x + padX * 0.4f, barY, x + width - padX * 0.4f, barY, linePaint)
                val numX = x + (width - numB.width) / 2f
                val numBaseY = barY - barGap - numB.descent
                numB.draw(canvas, numX, numBaseY)
                val denX = x + (width - denB.width) / 2f
                val denBaseY = barY + barGap + denB.ascent
                denB.draw(canvas, denX, denBaseY)
            }
        }

        is MathNode.Script -> {
            val baseB = measure(node.base, sizePx)
            val scriptSize = (sizePx * 0.66f).coerceAtLeast(7f)
            val subB = node.sub?.let { measure(it, scriptSize) }
            val supB = node.sup?.let { measure(it, scriptSize) }
            val scriptW = max(subB?.width ?: 0f, supB?.width ?: 0f)
            val gap = sizePx * 0.06f
            val supShift = baseB.ascent * 0.56f
            val subShift = sizePx * 0.26f
            val asc = max(baseB.ascent, if (supB != null) supShift + supB.ascent else 0f)
            val desc = max(baseB.descent, if (subB != null) subShift + subB.descent else 0f)
            val width = baseB.width + if (scriptW > 0f) gap + scriptW else 0f
            MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                baseB.draw(canvas, x, baseY)
                val sx = x + baseB.width + gap
                supB?.draw(canvas, sx, baseY - supShift)
                subB?.draw(canvas, sx, baseY + subShift)
            }
        }

        is MathNode.BigOp -> {
            val opSize = sizePx * if (node.isIntegral) 1.75f else 1.5f
            val opB = measureTextRun(node.symbol, opSize)
            val limSize = (sizePx * 0.62f).coerceAtLeast(7f)
            val loB = node.lower?.let { measure(it, limSize) }
            val upB = node.upper?.let { measure(it, limSize) }
            val opShift = sizePx * 0.14f
            val opAsc = opB.ascent * 0.78f + opShift
            val opDesc = max(sizePx * 0.35f, opB.height - opAsc)
            val pad = sizePx * 0.14f
            if (node.isIntegral) {
                val limW = max(loB?.width ?: 0f, upB?.width ?: 0f)
                val width = opB.width + limW + pad
                val asc = max(opAsc, if (upB != null) opAsc * 0.78f + upB.ascent * 0.7f else 0f)
                val desc = max(opDesc, if (loB != null) opDesc * 0.62f + loB.descent + loB.ascent * 0.3f else 0f)
                MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                    opB.draw(canvas, x, baseY + opShift)
                    val lx = x + opB.width + sizePx * 0.04f
                    upB?.draw(canvas, lx, baseY - opAsc * 0.68f)
                    loB?.draw(canvas, lx, baseY + opDesc * 0.78f)
                }
            } else {
                val width = maxOf(opB.width, loB?.width ?: 0f, upB?.width ?: 0f) + pad * 2f
                val vGap = sizePx * 0.1f
                val asc = opAsc + if (upB != null) vGap + upB.height else 0f
                val desc = opDesc + if (loB != null) vGap + loB.height else 0f
                MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                    opB.draw(canvas, x + (width - opB.width) / 2f, baseY + opShift)
                    upB?.draw(canvas, x + (width - upB.width) / 2f, baseY - opAsc - vGap - upB.descent)
                    loB?.draw(canvas, x + (width - loB.width) / 2f, baseY + opDesc + vGap + loB.ascent)
                }
            }
        }

        is MathNode.Limit -> {
            val limB = measureTextRun("lim", sizePx)
            val condSize = (sizePx * 0.64f).coerceAtLeast(7f)
            val condB = node.condition?.let { measure(it, condSize) }
            val pad = sizePx * 0.1f
            val width = max(limB.width, condB?.width ?: 0f) + pad * 2f
            val vGap = sizePx * 0.08f
            val desc = limB.descent + if (condB != null) vGap + condB.height else 0f
            MeasuredMathBox(width, limB.ascent, desc) { canvas, x, baseY ->
                limB.draw(canvas, x + (width - limB.width) / 2f, baseY)
                condB?.draw(canvas, x + (width - condB.width) / 2f, baseY + limB.descent + vGap + condB.ascent)
            }
        }

        is MathNode.Root -> {
            val radB = measure(node.radicand, sizePx)
            val idxSize = (sizePx * 0.56f).coerceAtLeast(6.5f)
            val idxB = node.index?.let { measure(it, idxSize) }
            val hookW = sizePx * 0.56f
            val topGap = sizePx * 0.16f
            val overStroke = (sizePx * 0.065f).coerceAtLeast(1.2f)
            val idxPad = if (idxB != null) max(0f, idxB.width - hookW * 0.45f) else 0f
            val width = idxPad + hookW + radB.width + sizePx * 0.18f
            val asc = radB.ascent + topGap + overStroke
            val desc = radB.descent + sizePx * 0.08f
            MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                val rx = x + idxPad
                val topY = baseY - radB.ascent - topGap
                val botY = baseY + radB.descent * 0.72f
                val midY = baseY - radB.ascent * 0.12f
                val path = Path().apply {
                    moveTo(rx + hookW * 0.05f, midY)
                    lineTo(rx + hookW * 0.28f, midY)
                    lineTo(rx + hookW * 0.55f, botY)
                    lineTo(rx + hookW * 0.92f, topY)
                    lineTo(x + width - sizePx * 0.06f, topY)
                }
                linePaint.strokeWidth = overStroke
                canvas.drawPath(path, linePaint)
                idxB?.draw(canvas, x, midY - idxB.descent - sizePx * 0.08f)
                radB.draw(canvas, rx + hookW, baseY)
            }
        }

        is MathNode.Matrix -> {
            val cols = node.rows.maxOfOrNull { it.size } ?: 1
            val cellSize = (sizePx * 0.86f).coerceAtLeast(8f)
            val cellBoxes = node.rows.map { r -> r.map { measure(it, cellSize) } }
            val colWidths = FloatArray(cols) { c ->
                cellBoxes.maxOfOrNull { it.getOrNull(c)?.width ?: 0f } ?: 0f
            }
            val rowHeights = cellBoxes.map { row ->
                val a = row.maxOfOrNull { it.ascent } ?: (cellSize * 0.7f)
                val d = row.maxOfOrNull { it.descent } ?: (cellSize * 0.2f)
                a to d
            }
            val hGap = sizePx * 0.55f
            val vGap = sizePx * 0.3f
            val brW = sizePx * 0.32f
            val brThick = (sizePx * 0.07f).coerceAtLeast(1.3f)
            val contentW = colWidths.sum() + hGap * (cols - 1).coerceAtLeast(0)
            val contentH = rowHeights.sumOf { (a, d) -> (a + d).toDouble() }.toFloat() + vGap * (cellBoxes.size - 1).coerceAtLeast(0)
            val width = contentW + brW * 2f + sizePx * 0.2f
            val halfH = contentH / 2f
            val axisOffset = sizePx * 0.24f
            val asc = halfH + axisOffset + sizePx * 0.14f
            val desc = max(sizePx * 0.2f, halfH - axisOffset + sizePx * 0.14f)
            MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                val topY = baseY - axisOffset - halfH - sizePx * 0.06f
                val botY = baseY - axisOffset + halfH + sizePx * 0.06f
                linePaint.strokeWidth = brThick
                // Left bracket '['
                val lPath = Path().apply {
                    moveTo(x + brW, topY); lineTo(x + brW * 0.3f, topY); lineTo(x + brW * 0.3f, botY); lineTo(x + brW, botY)
                }
                // Right bracket ']'
                val rx = x + width
                val rPath = Path().apply {
                    moveTo(rx - brW, topY); lineTo(rx - brW * 0.3f, topY); lineTo(rx - brW * 0.3f, botY); lineTo(rx - brW, botY)
                }
                canvas.drawPath(lPath, linePaint)
                canvas.drawPath(rPath, linePaint)

                var curTop = baseY - axisOffset - halfH
                cellBoxes.forEachIndexed { rIdx, row ->
                    val (rAsc, rDesc) = rowHeights[rIdx]
                    val rBaseY = curTop + rAsc
                    var curX = x + brW + sizePx * 0.1f
                    for (c in 0 until cols) {
                        val cb = row.getOrNull(c)
                        if (cb != null) cb.draw(canvas, curX + (colWidths[c] - cb.width) / 2f, rBaseY)
                        curX += colWidths[c] + hGap
                    }
                    curTop += rAsc + rDesc + vGap
                }
            }
        }
    }
}

fun measureMathEquationHeightPx(
    context: Context,
    formula: String,
    maxWidthPx: Float,
    baseFontPx: Float,
    inkColor: Int,
): Float {
    val lines = formula.ifBlank { "E = mc^2" }.split('\n')
    val layout = MathCanvasLayout(context, inkColor)
    var totalH = 0f
    val lineGap = baseFontPx * 0.42f
    lines.forEachIndexed { idx, line ->
        val raw = layout.measure(MathParser(line).parse(), baseFontPx)
        val scale = if (raw.width > maxWidthPx && maxWidthPx > 20f) (maxWidthPx / raw.width).coerceIn(0.45f, 1f) else 1f
        totalH += raw.height * scale + if (idx < lines.lastIndex) lineGap else 0f
    }
    return totalH.coerceAtLeast(baseFontPx * 1.4f)
}

/**
 * Draws a multi-line textbook math equation directly onto an Android Canvas (shared between PDF export & Compose!).
 * Returns total drawn height in pixels/points.
 */
fun drawMathEquationOnCanvas(
    context: Context,
    canvas: Canvas,
    formula: String,
    leftX: Float,
    topY: Float,
    maxWidthPx: Float,
    inkColor: Int,
    baseFontPx: Float,
    centerHorizontally: Boolean = true,
): Float {
    val lines = formula.ifBlank { "E = mc^2" }.split('\n')
    val layout = MathCanvasLayout(context, inkColor)
    val lineGap = baseFontPx * 0.42f
    var curY = topY
    lines.forEachIndexed { idx, line ->
        val raw = layout.measure(MathParser(line).parse(), baseFontPx)
        val scale = if (raw.width > maxWidthPx && maxWidthPx > 20f) (maxWidthPx / raw.width).coerceIn(0.45f, 1f) else 1f
        val drawW = raw.width * scale
        val drawX = if (centerHorizontally) leftX + (maxWidthPx - drawW) / 2f else leftX
        canvas.save()
        canvas.translate(drawX, curY + raw.ascent * scale)
        canvas.scale(scale, scale)
        raw.draw(canvas, 0f, 0f)
        canvas.restore()
        curY += raw.height * scale + if (idx < lines.lastIndex) lineGap else 0f
    }
    return (curY - topY).coerceAtLeast(baseFontPx * 1.4f)
}

/**
 * Jetpack Compose textbook equation preview & editor block renderer.
 * Uses the exact same Canvas math engine as PDF export for 1:1 visual parity.
 */
@Composable
fun MathEquationView(
    formula: String,
    color: Color,
    fontSizeSp: Float = 18f,
    centerHorizontally: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val baseFontPx = with(density) { fontSizeSp * density.fontScale * density.density }
    val argb = color.toArgb()
    val approxMaxW = with(density) { 300.dp.toPx() }
    val heightPx = remember(formula, baseFontPx, argb) {
        measureMathEquationHeightPx(context, formula, approxMaxW, baseFontPx, argb)
    }
    val heightDp = with(density) { (heightPx + 8f).toDp() }.coerceIn(32.dp, 260.dp)

    ComposeCanvas(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp),
    ) {
        drawIntoCanvas { c ->
            val drawnH = measureMathEquationHeightPx(context, formula, size.width.coerceAtLeast(40f), baseFontPx, argb)
            val topOffset = ((size.height - drawnH) / 2f).coerceAtLeast(0f)
            drawMathEquationOnCanvas(
                context = context,
                canvas = c.nativeCanvas,
                formula = formula,
                leftX = 0f,
                topY = topOffset,
                maxWidthPx = size.width.coerceAtLeast(40f),
                inkColor = argb,
                baseFontPx = baseFontPx,
                centerHorizontally = centerHorizontally,
            )
        }
    }
}
