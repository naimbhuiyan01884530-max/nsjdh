package com.example.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import com.example.data.model.EquationAlign
import com.example.data.model.EquationBoxStyle
import com.example.data.model.EquationVariant
import com.example.ui.theme.isBengaliChar
import com.example.ui.theme.resolveAndroidTypeface
import com.example.ui.theme.resolveBengaliTypeface
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private data class MeasuredMathBox(
    val width: Float,
    val ascent: Float, // distance above baseline (>0)
    val descent: Float, // distance below baseline (>0)
    val isWrapCandidate: Boolean = false,
    val draw: (Canvas, Float, Float) -> Unit, // (canvas, leftX, baselineY)
) {
    val height: Float get() = ascent + descent
}

private data class WrappedMathLine(
    val boxes: List<MeasuredMathBox>,
    val width: Float,
    val ascent: Float,
    val descent: Float,
    val indentPx: Float,
    val scale: Float,
) {
    val totalWidth: Float get() = indentPx + width * scale
    val scaledHeight: Float get() = (ascent + descent) * scale
}

/**
 * Resolves the optical default ink color for an equation given its box preset and variant.
 */
fun resolveEquationInkColor(
    boxStyle: EquationBoxStyle,
    variant: EquationVariant,
    customInk: Int?,
): Int = when {
    customInk != null -> customInk
    boxStyle == EquationBoxStyle.DARK_NOTE || variant.isDarkDefault -> 0xFFF3F6FB.toInt()
    boxStyle == EquationBoxStyle.SEPIA_BOOK -> 0xFF2E2216.toInt()
    else -> 0xFF141820.toInt()
}

private class MathCanvasLayout(
    context: Context,
    private val defaultInk: Int,
    private val variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
) {
    private val weightMult: Float = variant.strokeMult
    private val serifNormal = resolveAndroidTypeface(context, variant.fontKey, bold = false, italic = false)
    private val serifItalic = resolveAndroidTypeface(context, variant.fontKey, bold = false, italic = true)
    private val serifBold = resolveAndroidTypeface(context, variant.fontKey, bold = true, italic = false)
    private val bnNormal = resolveBengaliTypeface(context, "Noto Serif Bengali", bold = false, italic = false)
    private val bnBold = resolveBengaliTypeface(context, "Noto Serif Bengali", bold = true, italic = false)

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private fun typefaceFor(style: MathFontStyle, isBengali: Boolean, isSingleLatinLetter: Boolean): Typeface {
        if (isBengali) return if (style == MathFontStyle.BOLD) bnBold else bnNormal
        return when (style) {
            MathFontStyle.BOLD -> serifBold
            MathFontStyle.UPRIGHT, MathFontStyle.BLACKBOARD -> serifNormal
            MathFontStyle.ITALIC, MathFontStyle.SCRIPT -> serifItalic
            MathFontStyle.MATH_DEFAULT -> if (isSingleLatinLetter) serifItalic else serifNormal
        }
    }

    private fun makeTextPaint(sizePx: Float, tf: Typeface, color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = sizePx
        typeface = tf
    }

    private fun isSingleAsciiLetter(s: String): Boolean {
        return s.length == 1 && s[0] in 'a'..'z' || s.length == 1 && s[0] in 'A'..'Z'
    }

    private fun splitMathTextSegments(text: String): List<Triple<String, Boolean, Boolean>> {
        // Returns (segment, isBengali, isSingleLatinLetter)
        val out = mutableListOf<Triple<String, Boolean, Boolean>>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                isBengaliChar(c) -> {
                    val start = i
                    while (i < text.length && (isBengaliChar(text[i]) || text[i] == '\u200C' || text[i] == '\u200D')) i++
                    out.add(Triple(text.substring(start, i), true, false))
                }
                c in 'a'..'z' || c in 'A'..'Z' -> {
                    out.add(Triple(c.toString(), false, true))
                    i++
                }
                else -> {
                    val start = i
                    while (i < text.length && !isBengaliChar(text[i]) && text[i] !in 'a'..'z' && text[i] !in 'A'..'Z') i++
                    out.add(Triple(text.substring(start, i), false, false))
                }
            }
        }
        return out
    }

    private fun measureTextRun(
        rawText: String,
        sizePx: Float,
        fontStyle: MathFontStyle,
        ink: Int,
        isOperator: Boolean,
        isWrapCandidate: Boolean,
    ): MeasuredMathBox {
        val text = if (fontStyle == MathFontStyle.BLACKBOARD) mapBlackboardText(rawText) else rawText
        if (text.isEmpty()) return MeasuredMathBox(0f, sizePx * 0.72f, sizePx * 0.2f) { _, _, _ -> }

        val segments = if (fontStyle == MathFontStyle.UPRIGHT || isOperator) {
            // Keep operator names & upright words grouped cleanly while separating Bengali
            val grouped = mutableListOf<Triple<String, Boolean, Boolean>>()
            var i = 0
            while (i < text.length) {
                val bn = isBengaliChar(text[i])
                val s = i
                while (i < text.length && (isBengaliChar(text[i]) == bn || (bn && (text[i] == '\u200C' || text[i] == '\u200D')))) i++
                grouped.add(Triple(text.substring(s, i), bn, false))
            }
            grouped
        } else {
            splitMathTextSegments(text)
        }

        // Extra light breathing room around binary operators like =, +, −
        val extraOpPad = if (isOperator && text.length == 1 && text[0] in setOf('=', '+', '−', '±', '∓', '×', '÷', '·', '≈', '≠', '≤', '≥', '≡', '∝', '⇒', '⇔', '→', '←', '∈', '∉', '⊂', '∪', '∩')) {
            if (text[0] == '·') sizePx * 0.14f else sizePx * 0.22f
        } else 0f

        var totalW = extraOpPad
        var maxAsc = sizePx * 0.72f
        var maxDesc = sizePx * 0.22f
        val drawList = segments.map { (str, isBn, isLat) ->
            val tf = typefaceFor(fontStyle, isBn, isLat && !isOperator)
            val p = makeTextPaint(if (isBn) sizePx * 0.94f else sizePx, tf, ink)
            val fm = p.fontMetrics
            maxAsc = max(maxAsc, -fm.ascent)
            maxDesc = max(maxDesc, fm.descent)
            val w = p.measureText(str)
            val italicPad = if (tf == serifItalic && isLat && str.isNotEmpty() && str[0] in setOf('f', 'd', 'y', 'j', 'g', 'p', 'q')) sizePx * 0.04f else 0f
            Triple(str, p, w + italicPad).also { totalW += w + italicPad }
        }
        totalW += extraOpPad
        return MeasuredMathBox(totalW, maxAsc, maxDesc, isWrapCandidate = isWrapCandidate) { canvas, x, baseY ->
            var cx = x + extraOpPad
            for ((str, p, w) in drawList) {
                canvas.drawText(str, cx, baseY, p)
                cx += w
            }
        }
    }

    fun measure(
        node: MathNode,
        sizePx: Float,
        fontStyle: MathFontStyle = MathFontStyle.MATH_DEFAULT,
        ink: Int = defaultInk,
    ): MeasuredMathBox = when (node) {
        is MathNode.TextRun -> measureTextRun(node.text, sizePx, fontStyle, ink, node.isOperator, node.isWrapCandidate)

        is MathNode.Space -> {
            val w = sizePx * node.emFactor
            MeasuredMathBox(w, sizePx * 0.1f, sizePx * 0.05f) { _, _, _ -> }
        }

        is MathNode.Styled -> {
            val nextStyle = if (node.fontStyle == MathFontStyle.MATH_DEFAULT) fontStyle else node.fontStyle
            val nextInk = node.colorArgb ?: ink
            measure(node.inner, sizePx, nextStyle, nextInk)
        }

        is MathNode.Row -> {
            val boxes = node.items.map { measure(it, sizePx, fontStyle, ink) }
            packHorizontalRow(boxes, sizePx)
        }

        is MathNode.Fraction -> {
            val childSize = (sizePx * node.scaleFactor).coerceAtLeast(7.5f)
            val numB = measure(node.num, childSize, fontStyle, ink)
            val denB = measure(node.den, childSize, fontStyle, ink)
            val padX = sizePx * 0.22f
            val barGap = sizePx * 0.16f
            val barThick = (sizePx * 0.064f * weightMult).coerceAtLeast(1.1f)
            val axisOffset = sizePx * 0.26f
            val width = max(numB.width, denB.width) + padX * 2f
            val asc = axisOffset + (if (node.showRule) barThick / 2f else 0f) + barGap + numB.height
            val desc = max(sizePx * 0.2f, (if (node.showRule) barThick / 2f else 0f) + barGap + denB.height - axisOffset)
            MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                val barY = baseY - axisOffset
                if (node.showRule) {
                    val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.FILL }
                    canvas.drawRect(x + padX * 0.28f, barY - barThick / 2f, x + width - padX * 0.28f, barY + barThick / 2f, rulePaint)
                }
                numB.draw(canvas, x + (width - numB.width) / 2f, barY - barGap - numB.descent)
                denB.draw(canvas, x + (width - denB.width) / 2f, barY + barGap + denB.ascent)
            }
        }

        is MathNode.Script -> {
            val baseB = measure(node.base, sizePx, fontStyle, ink)
            val scriptSize = (sizePx * 0.66f).coerceAtLeast(6.8f)
            val subB = node.sub?.let { measure(it, scriptSize, fontStyle, ink) }
            val supB = node.sup?.let { measure(it, scriptSize, fontStyle, ink) }
            val scriptW = max(subB?.width ?: 0f, supB?.width ?: 0f)
            val gap = sizePx * 0.05f
            val supShift = max(sizePx * 0.42f, baseB.ascent * 0.60f)
            val subShift = max(sizePx * 0.22f, baseB.descent * 0.55f + sizePx * 0.14f)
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
            val useVector = MathVectorGlyphs.isSupportedBigOp(node.symbol)
            val limSize = (sizePx * 0.62f).coerceAtLeast(6.8f)
            val loB = node.lower?.let { measure(it, limSize, fontStyle, ink) }
            val upB = node.upper?.let { measure(it, limSize, fontStyle, ink) }
            val axisOffset = sizePx * 0.26f
            if (useVector) {
                val opH = sizePx * when {
                    node.isIntegral -> 2.15f
                    node.symbol == "∏" -> 1.48f
                    else -> 1.56f
                }
                val opW = sizePx * when (node.symbol) {
                    "∭" -> 1.55f
                    "∬", "∯" -> 1.18f
                    "∫", "∮" -> 0.72f
                    "∏" -> 1.12f
                    else -> 1.18f
                }
                val opTopRel = -axisOffset - opH / 2f
                val opBotRel = -axisOffset + opH / 2f
                val opAsc = max(sizePx * 0.72f, -opTopRel)
                val opDesc = max(sizePx * 0.32f, opBotRel)
                val pad = sizePx * 0.14f
                if (!node.stackLimits) {
                    val limW = max(loB?.width ?: 0f, upB?.width ?: 0f)
                    val width = opW + limW + pad
                    val asc = max(opAsc, if (upB != null) -opTopRel + upB.ascent * 0.38f else 0f)
                    val desc = max(opDesc, if (loB != null) opBotRel + loB.descent * 0.55f else 0f)
                    MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                        MathVectorGlyphs.drawBigOp(canvas, node.symbol, x, baseY + opTopRel, opW, opH, ink, weightMult)
                        val lx = x + opW + sizePx * 0.04f
                        upB?.draw(canvas, lx + sizePx * 0.04f, baseY + opTopRel + upB.ascent * 0.42f)
                        loB?.draw(canvas, lx - sizePx * 0.06f, baseY + opBotRel - loB.descent * 0.18f)
                    }
                } else {
                    val width = maxOf(opW, loB?.width ?: 0f, upB?.width ?: 0f) + pad * 1.4f
                    val vGap = sizePx * 0.10f
                    val asc = opAsc + if (upB != null) vGap + upB.height else 0f
                    val desc = opDesc + if (loB != null) vGap + loB.height else 0f
                    MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                        MathVectorGlyphs.drawBigOp(canvas, node.symbol, x + (width - opW) / 2f, baseY + opTopRel, opW, opH, ink, weightMult)
                        upB?.draw(canvas, x + (width - upB.width) / 2f, baseY + opTopRel - vGap - upB.descent)
                        loB?.draw(canvas, x + (width - loB.width) / 2f, baseY + opBotRel + vGap + loB.ascent)
                    }
                }
            } else {
                val opSize = sizePx * if (node.isIntegral) 1.72f else 1.48f
                val opB = measureTextRun(node.symbol, opSize, MathFontStyle.UPRIGHT, ink, isOperator = true, isWrapCandidate = false)
                val opShift = sizePx * 0.14f
                val opAsc = opB.ascent * 0.78f + opShift
                val opDesc = max(sizePx * 0.34f, opB.height - opAsc)
                val pad = sizePx * 0.12f
                if (!node.stackLimits) {
                    val limW = max(loB?.width ?: 0f, upB?.width ?: 0f)
                    val width = opB.width + limW + pad
                    val asc = max(opAsc, if (upB != null) opAsc * 0.78f + upB.ascent * 0.72f else 0f)
                    val desc = max(opDesc, if (loB != null) opDesc * 0.64f + loB.descent + loB.ascent * 0.28f else 0f)
                    MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                        opB.draw(canvas, x, baseY + opShift)
                        val lx = x + opB.width + sizePx * 0.03f
                        upB?.draw(canvas, lx, baseY - opAsc * 0.68f)
                        loB?.draw(canvas, lx - sizePx * 0.06f, baseY + opDesc * 0.78f)
                    }
                } else {
                    val width = maxOf(opB.width, loB?.width ?: 0f, upB?.width ?: 0f) + pad * 2f
                    val vGap = sizePx * 0.09f
                    val asc = opAsc + if (upB != null) vGap + upB.height else 0f
                    val desc = opDesc + if (loB != null) vGap + loB.height else 0f
                    MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                        opB.draw(canvas, x + (width - opB.width) / 2f, baseY + opShift)
                        upB?.draw(canvas, x + (width - upB.width) / 2f, baseY - opAsc - vGap - upB.descent)
                        loB?.draw(canvas, x + (width - loB.width) / 2f, baseY + opDesc + vGap + loB.ascent)
                    }
                }
            }
        }

        is MathNode.LimitOp -> {
            val limB = measureTextRun(node.text, sizePx, MathFontStyle.UPRIGHT, ink, isOperator = true, isWrapCandidate = false)
            val condSize = (sizePx * 0.62f).coerceAtLeast(6.8f)
            val condB = node.condition?.let { measure(it, condSize, fontStyle, ink) }
            val pad = sizePx * 0.1f
            val width = max(limB.width, condB?.width ?: 0f) + pad * 2f
            val vGap = sizePx * 0.07f
            val desc = limB.descent + if (condB != null) vGap + condB.height else 0f
            MeasuredMathBox(width, limB.ascent, desc) { canvas, x, baseY ->
                limB.draw(canvas, x + (width - limB.width) / 2f, baseY)
                condB?.draw(canvas, x + (width - condB.width) / 2f, baseY + limB.descent + vGap + condB.ascent)
            }
        }

        is MathNode.Root -> {
            val radB = measure(node.radicand, sizePx, fontStyle, ink)
            val idxSize = (sizePx * 0.54f).coerceAtLeast(6.4f)
            val idxB = node.index?.let { measure(it, idxSize, fontStyle, ink) }
            val hookW = sizePx * 0.56f
            val topGap = sizePx * 0.16f
            val overStroke = (sizePx * 0.062f * weightMult).coerceAtLeast(1.1f)
            val idxPad = if (idxB != null) max(0f, idxB.width - hookW * 0.42f) else 0f
            val width = idxPad + hookW + radB.width + sizePx * 0.16f
            val asc = radB.ascent + topGap + overStroke
            val desc = radB.descent + sizePx * 0.08f
            MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                val rx = x + idxPad
                val topY = baseY - radB.ascent - topGap
                val botY = baseY + radB.descent * 0.72f
                val midY = baseY - radB.ascent * 0.12f
                MathVectorGlyphs.drawRadicalHook(
                    canvas = canvas,
                    rx = rx,
                    rightX = x + width - sizePx * 0.05f,
                    hookW = hookW,
                    topY = topY,
                    midY = midY,
                    botY = botY,
                    strokeW = overStroke,
                    ink = ink,
                )
                idxB?.draw(canvas, x, midY - idxB.descent - sizePx * 0.07f)
                radB.draw(canvas, rx + hookW, baseY)
            }
        }

        is MathNode.Delimited -> {
            val innerB = measure(node.inner, sizePx, fontStyle, ink)
            val padY = sizePx * 0.1f
            val topRel = -innerB.ascent - padY
            val botRel = innerB.descent + padY
            val totalH = botRel - topRel
            val lw = if (node.leftDelim.isEmpty()) 0f else delimiterWidth(node.leftDelim, totalH, sizePx)
            val rw = if (node.rightDelim.isEmpty()) 0f else delimiterWidth(node.rightDelim, totalH, sizePx)
            val gap = sizePx * 0.05f
            val width = lw + (if (lw > 0f) gap else 0f) + innerB.width + (if (rw > 0f) gap else 0f) + rw
            MeasuredMathBox(width, innerB.ascent + padY, innerB.descent + padY) { canvas, x, baseY ->
                val topY = baseY + topRel
                val botY = baseY + botRel
                if (lw > 0f) drawStretchyDelimiter(canvas, node.leftDelim, x, lw, topY, botY, sizePx, ink, isLeft = true)
                val ix = x + lw + if (lw > 0f) gap else 0f
                innerB.draw(canvas, ix, baseY)
                if (rw > 0f) drawStretchyDelimiter(canvas, node.rightDelim, ix + innerB.width + gap, rw, topY, botY, sizePx, ink, isLeft = false)
            }
        }

        is MathNode.Accent -> {
            val innerB = measure(node.inner, sizePx, fontStyle, ink)
            val strokeW = (sizePx * 0.06f).coerceAtLeast(1.1f)
            return when (node.kind) {
                MathAccentKind.BOXED -> {
                    val padX = sizePx * 0.28f
                    val padY = sizePx * 0.2f
                    MeasuredMathBox(innerB.width + padX * 2f, innerB.ascent + padY, innerB.descent + padY) { canvas, x, baseY ->
                        strokePaint.color = ink
                        strokePaint.strokeWidth = strokeW
                        canvas.drawRect(x + strokeW / 2f, baseY - innerB.ascent - padY + strokeW / 2f, x + innerB.width + padX * 2f - strokeW / 2f, baseY + innerB.descent + padY - strokeW / 2f, strokePaint)
                        innerB.draw(canvas, x + padX, baseY)
                    }
                }
                MathAccentKind.CANCEL -> {
                    MeasuredMathBox(innerB.width, innerB.ascent + sizePx * 0.06f, innerB.descent + sizePx * 0.06f) { canvas, x, baseY ->
                        innerB.draw(canvas, x, baseY)
                        strokePaint.color = ink
                        strokePaint.strokeWidth = strokeW
                        canvas.drawLine(x, baseY + innerB.descent, x + innerB.width, baseY - innerB.ascent, strokePaint)
                    }
                }
                MathAccentKind.UNDERLINE -> {
                    val gap = sizePx * 0.14f
                    MeasuredMathBox(innerB.width, innerB.ascent, innerB.descent + gap + strokeW) { canvas, x, baseY ->
                        innerB.draw(canvas, x, baseY)
                        strokePaint.color = ink
                        strokePaint.strokeWidth = strokeW
                        val uy = baseY + innerB.descent + gap * 0.6f
                        canvas.drawLine(x, uy, x + innerB.width, uy, strokePaint)
                    }
                }
                else -> {
                    val extraH = sizePx * when (node.kind) {
                        MathAccentKind.DOT, MathAccentKind.DDOT, MathAccentKind.DDDOT -> 0.28f
                        MathAccentKind.VEC -> 0.34f
                        else -> 0.30f
                    }
                    MeasuredMathBox(innerB.width, innerB.ascent + extraH, innerB.descent) { canvas, x, baseY ->
                        innerB.draw(canvas, x, baseY)
                        val ay = baseY - innerB.ascent - sizePx * 0.12f
                        val ax1 = x + sizePx * 0.04f
                        val ax2 = x + innerB.width - sizePx * 0.04f
                        val mid = x + innerB.width / 2f
                        strokePaint.color = ink
                        strokePaint.strokeWidth = strokeW
                        when (node.kind) {
                            MathAccentKind.VEC -> {
                                val vy = ay - sizePx * 0.06f
                                canvas.drawLine(ax1, vy, ax2, vy, strokePaint)
                                val head = min(sizePx * 0.16f, (ax2 - ax1) * 0.4f).coerceAtLeast(2.5f)
                                canvas.drawLine(ax2 - head, vy - head * 0.6f, ax2, vy, strokePaint)
                                canvas.drawLine(ax2 - head, vy + head * 0.6f, ax2, vy, strokePaint)
                            }
                            MathAccentKind.HAT -> {
                                val p = Path().apply {
                                    moveTo(ax1, ay + sizePx * 0.04f)
                                    lineTo(mid, ay - sizePx * 0.16f)
                                    lineTo(ax2, ay + sizePx * 0.04f)
                                }
                                canvas.drawPath(p, strokePaint)
                            }
                            MathAccentKind.CHECK -> {
                                val p = Path().apply {
                                    moveTo(ax1, ay - sizePx * 0.14f)
                                    lineTo(mid, ay + sizePx * 0.04f)
                                    lineTo(ax2, ay - sizePx * 0.14f)
                                }
                                canvas.drawPath(p, strokePaint)
                            }
                            MathAccentKind.BREVE -> {
                                val rect = RectF(ax1, ay - sizePx * 0.2f, ax2, ay + sizePx * 0.06f)
                                canvas.drawArc(rect, 0f, 180f, false, strokePaint)
                            }
                            MathAccentKind.BAR, MathAccentKind.OVERLINE -> {
                                canvas.drawLine(ax1, ay - sizePx * 0.03f, ax2, ay - sizePx * 0.03f, strokePaint)
                            }
                            MathAccentKind.TILDE -> {
                                val p = Path()
                                val w = (ax2 - ax1).coerceAtLeast(4f)
                                val amp = sizePx * 0.08f
                                for (k in 0..12) {
                                    val t = k / 12f
                                    val px = ax1 + w * t
                                    val py = ay - sizePx * 0.04f - sin(t * 2.0 * Math.PI).toFloat() * amp
                                    if (k == 0) p.moveTo(px, py) else p.lineTo(px, py)
                                }
                                canvas.drawPath(p, strokePaint)
                            }
                            MathAccentKind.DOT, MathAccentKind.DDOT, MathAccentKind.DDDOT -> {
                                val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.FILL }
                                val r = (sizePx * 0.055f).coerceAtLeast(1.1f)
                                val nDots = when (node.kind) {
                                    MathAccentKind.DOT -> 1
                                    MathAccentKind.DDOT -> 2
                                    else -> 3
                                }
                                val sp = r * 3.2f
                                val startX = mid - sp * (nDots - 1) / 2f
                                for (k in 0 until nDots) {
                                    canvas.drawCircle(startX + k * sp, ay - sizePx * 0.04f, r, fillP)
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }

        is MathNode.XArrow -> {
            val subSize = (sizePx * 0.65f).coerceAtLeast(7f)
            val overB = node.over?.let { measure(it, subSize, fontStyle, ink) }
            val underB = node.under?.let { measure(it, subSize, fontStyle, ink) }
            val w = maxOf(sizePx * 1.6f, overB?.width ?: 0f, underB?.width ?: 0f) + sizePx * 0.5f
            val axisOffset = sizePx * 0.25f
            val asc = axisOffset + sizePx * 0.22f + (overB?.height ?: 0f)
            val desc = max(sizePx * 0.22f, (underB?.height ?: 0f) + sizePx * 0.16f)
            MeasuredMathBox(w, asc, desc) { canvas, x, baseY ->
                val ay = baseY - axisOffset
                strokePaint.color = ink
                strokePaint.strokeWidth = (sizePx * 0.06f).coerceAtLeast(1.1f)
                canvas.drawLine(x + sizePx * 0.1f, ay, x + w - sizePx * 0.1f, ay, strokePaint)
                val head = sizePx * 0.22f
                if (node.isRight) {
                    val rx = x + w - sizePx * 0.1f
                    canvas.drawLine(rx - head, ay - head * 0.55f, rx, ay, strokePaint)
                    canvas.drawLine(rx - head, ay + head * 0.55f, rx, ay, strokePaint)
                } else {
                    val lx = x + sizePx * 0.1f
                    canvas.drawLine(lx + head, ay - head * 0.55f, lx, ay, strokePaint)
                    canvas.drawLine(lx + head, ay + head * 0.55f, lx, ay, strokePaint)
                }
                overB?.draw(canvas, x + (w - overB.width) / 2f, ay - sizePx * 0.12f - overB.descent)
                underB?.draw(canvas, x + (w - underB.width) / 2f, ay + sizePx * 0.12f + underB.ascent)
            }
        }

        is MathNode.Matrix -> {
            val cols = node.rows.maxOfOrNull { it.size } ?: 1
            val cellSize = (sizePx * if (node.isCompact) 0.72f else 0.90f).coerceAtLeast(7.5f)
            val cellBoxes = node.rows.map { r -> r.map { measure(it, cellSize, fontStyle, ink) } }
            val colWidths = FloatArray(cols) { c ->
                cellBoxes.maxOfOrNull { it.getOrNull(c)?.width ?: 0f } ?: 0f
            }
            val rowHeights = cellBoxes.map { row ->
                val a = row.maxOfOrNull { it.ascent } ?: (cellSize * 0.72f)
                val d = row.maxOfOrNull { it.descent } ?: (cellSize * 0.22f)
                a to d
            }
            val hGap = sizePx * when {
                node.isAligned -> 0.18f
                node.isCases -> 0.65f
                node.isCompact -> 0.35f
                else -> 0.58f
            }
            val vGap = sizePx * if (node.isCompact) 0.18f else 0.34f
            val contentW = colWidths.sum() + hGap * (cols - 1).coerceAtLeast(0)
            val contentH = rowHeights.sumOf { (a, d) -> (a + d).toDouble() }.toFloat() + vGap * (cellBoxes.size - 1).coerceAtLeast(0)

            val lDelim = when {
                node.isCases -> "{"
                node.bracket == MatrixBracket.PAREN -> "("
                node.bracket == MatrixBracket.BRACKET -> "["
                node.bracket == MatrixBracket.BRACE -> "{"
                node.bracket == MatrixBracket.VBAR -> "|"
                node.bracket == MatrixBracket.DOUBLE_VBAR -> "‖"
                else -> ""
            }
            val rDelim = when {
                node.isCases -> ""
                node.bracket == MatrixBracket.PAREN -> ")"
                node.bracket == MatrixBracket.BRACKET -> "]"
                node.bracket == MatrixBracket.BRACE -> "}"
                node.bracket == MatrixBracket.VBAR -> "|"
                node.bracket == MatrixBracket.DOUBLE_VBAR -> "‖"
                else -> ""
            }
            val lw = if (lDelim.isEmpty()) 0f else delimiterWidth(lDelim, contentH + sizePx * 0.24f, sizePx)
            val rw = if (rDelim.isEmpty()) 0f else delimiterWidth(rDelim, contentH + sizePx * 0.24f, sizePx)
            val sideGap = if (lDelim.isEmpty() && rDelim.isEmpty()) 0f else sizePx * 0.12f
            val width = lw + sideGap + contentW + sideGap + rw
            val halfH = contentH / 2f
            val axisOffset = sizePx * 0.24f
            val asc = halfH + axisOffset + sizePx * 0.14f
            val desc = max(sizePx * 0.22f, halfH - axisOffset + sizePx * 0.14f)

            MeasuredMathBox(width, asc, desc) { canvas, x, baseY ->
                val topY = baseY - axisOffset - halfH - sizePx * 0.08f
                val botY = baseY - axisOffset + halfH + sizePx * 0.08f
                if (lw > 0f) drawStretchyDelimiter(canvas, lDelim, x, lw, topY, botY, sizePx, ink, isLeft = true)
                if (rw > 0f) drawStretchyDelimiter(canvas, rDelim, x + width - rw, rw, topY, botY, sizePx, ink, isLeft = false)

                var curTop = baseY - axisOffset - halfH
                cellBoxes.forEachIndexed { rIdx, row ->
                    val (rAsc, rDesc) = rowHeights[rIdx]
                    val rBaseY = curTop + rAsc
                    var curX = x + lw + sideGap
                    for (c in 0 until cols) {
                        val cb = row.getOrNull(c)
                        if (cb != null) {
                            val drawX = when {
                                node.isCases -> curX
                                node.isAligned -> if (c % 2 == 0) curX + (colWidths[c] - cb.width) else curX
                                else -> curX + (colWidths[c] - cb.width) / 2f
                            }
                            cb.draw(canvas, drawX, rBaseY)
                        }
                        curX += colWidths[c] + hGap
                    }
                    curTop += rAsc + rDesc + vGap
                }
            }
        }
    }

    private fun packHorizontalRow(boxes: List<MeasuredMathBox>, sizePx: Float): MeasuredMathBox {
        val totalW = boxes.sumOf { it.width.toDouble() }.toFloat()
        val maxAsc = boxes.maxOfOrNull { it.ascent } ?: (sizePx * 0.72f)
        val maxDesc = boxes.maxOfOrNull { it.descent } ?: (sizePx * 0.22f)
        return MeasuredMathBox(totalW, maxAsc, maxDesc) { canvas, x, baseY ->
            var cx = x
            for (b in boxes) {
                b.draw(canvas, cx, baseY)
                cx += b.width
            }
        }
    }

    /**
     * Measures a top-level line and wraps cleanly at top-level binary operators (=, +, −, ⇒, etc.)
     * if it exceeds [maxWidthPx]. Never clips off the right edge!
     */
    fun measureWrappedLines(
        lineText: String,
        sizePx: Float,
        maxWidthPx: Float,
        autoWrap: Boolean,
    ): List<WrappedMathLine> {
        val ast = parseMathCached(stripMathDelimiters(lineText))
        val rawItems: List<MathNode> = if (ast is MathNode.Row) ast.items else listOf(ast)

        // Split on explicit inline newline tokens (e.g. from \\)
        val explicitGroups = mutableListOf<MutableList<MathNode>>()
        explicitGroups.add(mutableListOf())
        for (item in rawItems) {
            if (item is MathNode.TextRun && item.text == "\n") {
                explicitGroups.add(mutableListOf())
            } else {
                explicitGroups.last().add(item)
            }
        }

        val allWrapped = mutableListOf<WrappedMathLine>()
        val contIndent = sizePx * 1.15f
        val safeMaxW = maxWidthPx.coerceAtLeast(48f)

        for (group in explicitGroups) {
            val boxes = group.map { measure(it, sizePx) }
            val fullW = boxes.sumOf { it.width.toDouble() }.toFloat()
            if (!autoWrap || fullW <= safeMaxW || boxes.size < 3) {
                val asc = boxes.maxOfOrNull { it.ascent } ?: (sizePx * 0.72f)
                val desc = boxes.maxOfOrNull { it.descent } ?: (sizePx * 0.22f)
                val sc = if (fullW > safeMaxW) (safeMaxW / fullW).coerceIn(0.32f, 1f) else 1f
                allWrapped.add(WrappedMathLine(boxes, fullW, asc, desc, 0f, sc))
                continue
            }

            // Greedy top-level operator break
            val chunks = mutableListOf<List<MeasuredMathBox>>()
            var cur = mutableListOf<MeasuredMathBox>()
            var curW = 0f
            var lastBreakIdx = -1
            var isFirstLine = true

            var idx = 0
            while (idx < boxes.size) {
                val b = boxes[idx]
                val avail = if (isFirstLine) safeMaxW else (safeMaxW - contIndent).coerceAtLeast(48f)
                if (b.isWrapCandidate && cur.isNotEmpty()) {
                    lastBreakIdx = idx
                }
                if (curW + b.width > avail && cur.isNotEmpty()) {
                    if (lastBreakIdx > 0 && lastBreakIdx >= idx - cur.size + 1) {
                        val splitOffset = cur.size - (idx - lastBreakIdx)
                        if (splitOffset in 1 until cur.size) {
                            val left = cur.subList(0, splitOffset).toList()
                            val carry = cur.subList(splitOffset, cur.size).toMutableList()
                            chunks.add(left)
                            cur = carry
                            curW = cur.sumOf { it.width.toDouble() }.toFloat()
                            lastBreakIdx = -1
                            isFirstLine = false
                            continue
                        }
                    }
                    // Fallback: break before current candidate if right at it
                    chunks.add(cur.toList())
                    cur = mutableListOf()
                    curW = 0f
                    lastBreakIdx = -1
                    isFirstLine = false
                }
                cur.add(b)
                curW += b.width
                idx++
            }
            if (cur.isNotEmpty()) chunks.add(cur.toList())

            chunks.forEachIndexed { cIdx, chunk ->
                val indent = if (cIdx == 0) 0f else contIndent
                val w = chunk.sumOf { it.width.toDouble() }.toFloat()
                val asc = chunk.maxOfOrNull { it.ascent } ?: (sizePx * 0.72f)
                val desc = chunk.maxOfOrNull { it.descent } ?: (sizePx * 0.22f)
                val avail = (safeMaxW - indent).coerceAtLeast(48f)
                val sc = if (w > avail) (avail / w).coerceIn(0.32f, 1f) else 1f
                allWrapped.add(WrappedMathLine(chunk, w, asc, desc, indent, sc))
            }
        }
        return allWrapped
    }

    private fun delimiterWidth(delim: String, heightPx: Float, sizePx: Float): Float {
        val factor = (heightPx / (sizePx * 1.4f)).coerceIn(1f, 2.2f)
        return when (delim) {
            "|", "‖" -> if (delim == "‖") sizePx * 0.34f else sizePx * 0.22f
            "{", "}" -> sizePx * (0.36f + 0.08f * factor)
            "(", ")" -> sizePx * (0.28f + 0.08f * factor)
            "[", "]", "⌊", "⌋", "⌈", "⌉" -> sizePx * 0.32f
            "⟨", "⟩" -> sizePx * (0.30f + 0.06f * factor)
            else -> sizePx * 0.32f
        }
    }

    private fun drawStretchyDelimiter(
        canvas: Canvas,
        delim: String,
        x: Float,
        w: Float,
        topY: Float,
        botY: Float,
        sizePx: Float,
        ink: Int,
        isLeft: Boolean,
    ) {
        val handled = MathVectorGlyphs.drawDelimiter(canvas, delim, x, w, topY, botY, sizePx, ink, weightMult, isLeft)
        if (handled) return
        val thick = (sizePx * 0.064f * weightMult).coerceIn(1.1f, 3.6f)
        strokePaint.color = ink
        strokePaint.strokeWidth = thick
        val midY = (topY + botY) / 2f
        val h = (botY - topY).coerceAtLeast(sizePx)
        val inset = w * 0.22f
        when (delim) {
            "(" -> {
                val p = Path().apply {
                    moveTo(x + w - inset, topY)
                    cubicTo(x + inset * 0.4f, topY + h * 0.24f, x + inset * 0.4f, botY - h * 0.24f, x + w - inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            ")" -> {
                val p = Path().apply {
                    moveTo(x + inset, topY)
                    cubicTo(x + w - inset * 0.4f, topY + h * 0.24f, x + w - inset * 0.4f, botY - h * 0.24f, x + inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "[" -> {
                val p = Path().apply {
                    moveTo(x + w - inset, topY); lineTo(x + inset, topY); lineTo(x + inset, botY); lineTo(x + w - inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "]" -> {
                val p = Path().apply {
                    moveTo(x + inset, topY); lineTo(x + w - inset, topY); lineTo(x + w - inset, botY); lineTo(x + inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "{" -> {
                val mx = x + w * 0.55f
                val p = Path().apply {
                    moveTo(x + w - inset * 0.6f, topY)
                    quadTo(mx, topY, mx, topY + h * 0.14f)
                    lineTo(mx, midY - h * 0.08f)
                    quadTo(mx, midY, x + inset * 0.4f, midY)
                    quadTo(mx, midY, mx, midY + h * 0.08f)
                    lineTo(mx, botY - h * 0.14f)
                    quadTo(mx, botY, x + w - inset * 0.6f, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "}" -> {
                val mx = x + w * 0.45f
                val p = Path().apply {
                    moveTo(x + inset * 0.6f, topY)
                    quadTo(mx, topY, mx, topY + h * 0.14f)
                    lineTo(mx, midY - h * 0.08f)
                    quadTo(mx, midY, x + w - inset * 0.4f, midY)
                    quadTo(mx, midY, mx, midY + h * 0.08f)
                    lineTo(mx, botY - h * 0.14f)
                    quadTo(mx, botY, x + inset * 0.6f, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "|" -> {
                val cx = x + w / 2f
                canvas.drawLine(cx, topY, cx, botY, strokePaint)
            }
            "‖" -> {
                val gap = max(thick * 1.9f, w * 0.28f)
                val cx = x + w / 2f
                canvas.drawLine(cx - gap / 2f, topY, cx - gap / 2f, botY, strokePaint)
                canvas.drawLine(cx + gap / 2f, topY, cx + gap / 2f, botY, strokePaint)
            }
            "⟨" -> {
                val p = Path().apply {
                    moveTo(x + w - inset, topY); lineTo(x + inset, midY); lineTo(x + w - inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "⟩" -> {
                val p = Path().apply {
                    moveTo(x + inset, topY); lineTo(x + w - inset, midY); lineTo(x + inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "⌊" -> {
                val p = Path().apply {
                    moveTo(x + inset, topY); lineTo(x + inset, botY); lineTo(x + w - inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "⌋" -> {
                val p = Path().apply {
                    moveTo(x + w - inset, topY); lineTo(x + w - inset, botY); lineTo(x + inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "⌈" -> {
                val p = Path().apply {
                    moveTo(x + w - inset, topY); lineTo(x + inset, topY); lineTo(x + inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            "⌉" -> {
                val p = Path().apply {
                    moveTo(x + inset, topY); lineTo(x + w - inset, topY); lineTo(x + w - inset, botY)
                }
                canvas.drawPath(p, strokePaint)
            }
            else -> {
                val p = makeTextPaint(sizePx, serifNormal, ink)
                canvas.drawText(delim, if (isLeft) x else x + w - p.measureText(delim), midY + sizePx * 0.35f, p)
            }
        }
    }
}

private val equationSizeCache = ConcurrentHashMap<String, Pair<Float, Float>>()

fun clearEquationSizeCache() {
    equationSizeCache.clear()
}

/**
 * Measures exact (widthPx, heightPx) of a multi-line or wrapped equation.
 */
fun measureMathEquationSizePx(
    context: Context,
    formula: String,
    maxWidthPx: Float,
    baseFontPx: Float,
    inkColor: Int,
    autoWrap: Boolean = true,
    variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
): Pair<Float, Float> {
    val cleanFormula = formula.ifBlank { "E = mc^2" }
    val effFontPx = baseFontPx * variant.sizeScale
    val key = "${cleanFormula.hashCode()}|${cleanFormula.length}|${maxWidthPx.toInt()}|${effFontPx.toInt()}|$autoWrap|${variant.name}"
    equationSizeCache[key]?.let { return it }
    if (equationSizeCache.size > 400) equationSizeCache.clear()

    val layout = MathCanvasLayout(context, inkColor, variant)
    val lines = cleanFormula.split('\n')
    val lineGap = effFontPx * 0.44f
    var maxW = 0f
    var totalH = 0f
    val wrappedAll = mutableListOf<WrappedMathLine>()
    for (line in lines) {
        wrappedAll.addAll(layout.measureWrappedLines(line, effFontPx, maxWidthPx, autoWrap))
    }
    wrappedAll.forEachIndexed { idx, wl ->
        maxW = max(maxW, wl.totalWidth)
        totalH += wl.scaledHeight + if (idx < wrappedAll.lastIndex) lineGap else 0f
    }
    val result = maxW.coerceAtLeast(effFontPx * 1.2f) to totalH.coerceAtLeast(effFontPx * 1.35f)
    equationSizeCache[key] = result
    return result
}

fun measureMathEquationHeightPx(
    context: Context,
    formula: String,
    maxWidthPx: Float,
    baseFontPx: Float,
    inkColor: Int,
    autoWrap: Boolean = true,
    variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
): Float = measureMathEquationSizePx(context, formula, maxWidthPx, baseFontPx, inkColor, autoWrap, variant).second

/**
 * Shared optional box decoration drawer (used by PDF export & PNG export; NONE draws nothing!).
 */
fun drawEquationBoxDecoration(
    canvas: Canvas,
    rect: RectF,
    boxStyle: EquationBoxStyle,
    accentColor: Int = 0xFF2B579A.toInt(),
) {
    val r = 8f
    val aR = android.graphics.Color.red(accentColor)
    val aG = android.graphics.Color.green(accentColor)
    val aB = android.graphics.Color.blue(accentColor)
    when (boxStyle) {
        EquationBoxStyle.NONE -> Unit
        EquationBoxStyle.DARK_NOTE -> {
            canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF101319.toInt() })
            canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF2B3240.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1.1f
            })
        }
        EquationBoxStyle.SEPIA_BOOK -> {
            canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8F1E1.toInt() })
            canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFD9C7A8.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1.0f
            })
        }
        EquationBoxStyle.SOFT_CARD -> {
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(18, aR, aG, aB) })
        }
        EquationBoxStyle.THIN_BORDER -> {
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(115, aR, aG, aB)
                style = Paint.Style.STROKE
                strokeWidth = 1.0f
            })
        }
        EquationBoxStyle.HIGHLIGHT_TINT -> {
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(30, aR, aG, aB) })
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(85, aR, aG, aB)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            })
        }
        EquationBoxStyle.LEFT_ACCENT -> {
            canvas.drawRoundRect(rect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(14, aR, aG, aB) })
            val bar = RectF(rect.left, rect.top, rect.left + 3.2f, rect.bottom)
            canvas.drawRoundRect(bar, 2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor })
        }
    }
}

/**
 * Draws a multi-line / auto-wrapped textbook equation onto an Android Canvas.
 * Shared 1:1 between Compose editor, floating overlays, PDF export, and transparent PNG export.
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
    align: EquationAlign = if (centerHorizontally) EquationAlign.CENTER else EquationAlign.LEFT,
    autoWrap: Boolean = true,
    variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
): Float {
    val cleanFormula = formula.ifBlank { "E = mc^2" }
    val effFontPx = baseFontPx * variant.sizeScale
    val layout = MathCanvasLayout(context, inkColor, variant)
    val lines = cleanFormula.split('\n')
    val lineGap = effFontPx * 0.44f
    val wrappedAll = mutableListOf<WrappedMathLine>()
    for (line in lines) {
        wrappedAll.addAll(layout.measureWrappedLines(line, effFontPx, maxWidthPx, autoWrap))
    }
    var curY = topY
    val blockMaxW = wrappedAll.maxOfOrNull { it.totalWidth } ?: 0f
    wrappedAll.forEachIndexed { idx, wl ->
        val rowDrawW = wl.totalWidth
        val drawX = when (align) {
            EquationAlign.CENTER -> {
                if (wrappedAll.size > 1) leftX + (maxWidthPx - blockMaxW) / 2f + wl.indentPx
                else leftX + (maxWidthPx - rowDrawW) / 2f
            }
            EquationAlign.RIGHT -> leftX + maxWidthPx - rowDrawW + wl.indentPx
            EquationAlign.LEFT -> leftX + wl.indentPx
        }.coerceAtLeast(leftX)

        canvas.save()
        canvas.translate(drawX, curY + wl.ascent * wl.scale)
        canvas.scale(wl.scale, wl.scale)
        var cx = 0f
        for (b in wl.boxes) {
            b.draw(canvas, cx, 0f)
            cx += b.width
        }
        canvas.restore()
        curY += wl.scaledHeight + if (idx < wrappedAll.lastIndex) lineGap else 0f
    }
    return (curY - topY).coerceAtLeast(effFontPx * 1.35f)
}

/**
 * Renders an equation to a high-DPI PNG (transparent background by default) in app cache dir.
 */
fun renderEquationToPngFile(
    context: Context,
    formula: String,
    label: String = "",
    inkColor: Int = 0xFF1F242D.toInt(),
    boxStyle: EquationBoxStyle = EquationBoxStyle.NONE,
    align: EquationAlign = EquationAlign.CENTER,
    scale: Float = 1.0f,
    transparentBackground: Boolean = true,
    variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
): File? = runCatching {
    val maxW = 1200f
    val fontPx = (44f * scale.coerceIn(0.6f, 2.0f))
    val effInk = resolveEquationInkColor(boxStyle, variant, if (boxStyle == EquationBoxStyle.DARK_NOTE || boxStyle == EquationBoxStyle.SEPIA_BOOK) null else inkColor)
    val (eqW, eqH) = measureMathEquationSizePx(context, formula, maxW, fontPx, effInk, autoWrap = true, variant = variant)
    val labelH = if (label.isNotBlank()) fontPx * 0.85f else 0f
    val padX = if (boxStyle == EquationBoxStyle.NONE) 24f else 42f
    val padY = if (boxStyle == EquationBoxStyle.NONE) 20f else 36f
    val w = ceil(eqW + padX * 2f).toInt().coerceIn(120, 1800)
    val h = ceil(eqH + labelH + padY * 2f).toInt().coerceIn(80, 1800)

    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    if (!transparentBackground) {
        canvas.drawColor(android.graphics.Color.WHITE)
    }
    val rect = RectF(4f, 4f, w - 4f, h - 4f)
    if (boxStyle != EquationBoxStyle.NONE) {
        drawEquationBoxDecoration(canvas, rect, boxStyle)
    }
    var startY = padY
    if (label.isNotBlank()) {
        val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = effInk
            textSize = fontPx * 0.58f
            typeface = resolveBengaliTypeface(context, "Noto Serif Bengali", bold = false, italic = false)
        }
        canvas.drawText(label, padX, startY + fontPx * 0.48f, lp)
        startY += labelH
    }
    drawMathEquationOnCanvas(
        context = context,
        canvas = canvas,
        formula = formula,
        leftX = padX,
        topY = startY,
        maxWidthPx = w - padX * 2f,
        inkColor = effInk,
        baseFontPx = fontPx,
        align = align,
        autoWrap = true,
        variant = variant,
    )
    val dir = File(context.cacheDir, "equations").apply { mkdirs() }
    val out = File(dir, "equation_${System.currentTimeMillis()}.png")
    FileOutputStream(out).use { fos -> bmp.compress(Bitmap.CompressFormat.PNG, 100, fos) }
    bmp.recycle()
    out
}.getOrNull()

/**
 * Jetpack Compose textbook equation renderer (matches PDF & PNG export 1:1).
 * Set [wrapContentWidth] = true for compact borderless equations that don't waste horizontal space.
 */
@Composable
fun MathEquationView(
    formula: String,
    color: Color,
    fontSizeSp: Float = 17.5f,
    centerHorizontally: Boolean = true,
    align: EquationAlign = if (centerHorizontally) EquationAlign.CENTER else EquationAlign.LEFT,
    autoWrap: Boolean = true,
    maxWidthDp: Float = 440f,
    wrapContentWidth: Boolean = false,
    variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val baseFontPx = with(density) { fontSizeSp * density.fontScale * density.density }
    val argb = color.toArgb()
    val maxWPx = with(density) { maxWidthDp.dp.toPx() }.coerceAtLeast(80f)
    val (measuredW, measuredH) = remember(formula, baseFontPx, argb, maxWPx, autoWrap, variant) {
        measureMathEquationSizePx(context, formula, maxWPx, baseFontPx, argb, autoWrap, variant)
    }
    val heightDp = with(density) { (measuredH + 6f).toDp() }.coerceIn(26.dp, 520.dp)
    val widthMod = if (wrapContentWidth) {
        val wDp = with(density) { (measuredW + 8f).toDp() }.coerceIn(28.dp, maxWidthDp.dp)
        Modifier.width(wDp)
    } else {
        Modifier.fillMaxWidth()
    }

    ComposeCanvas(
        modifier = modifier
            .then(widthMod)
            .height(heightDp),
    ) {
        drawIntoCanvas { c ->
            val availW = size.width.coerceAtLeast(36f)
            val topOffset = ((size.height - measuredH) / 2f).coerceAtLeast(0f)
            drawMathEquationOnCanvas(
                context = context,
                canvas = c.nativeCanvas,
                formula = formula,
                leftX = 0f,
                topY = topOffset,
                maxWidthPx = availW,
                inkColor = argb,
                baseFontPx = baseFontPx,
                align = align,
                autoWrap = autoWrap,
                variant = variant,
            )
        }
    }
}

/**
 * Renders an inline math expression into a crisp baseline-aware Bitmap for smooth
 * inline PDF/Canvas flow alongside regular prose sentences.
 */
fun renderInlineMathBitmap(
    context: Context,
    latex: String,
    fontPx: Float,
    inkColor: Int,
    variant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
): Triple<Bitmap, Float, Float>? = runCatching {
    val effFontPx = fontPx * variant.sizeScale
    val layout = MathCanvasLayout(context, inkColor, variant)
    val box = layout.measure(parseMathCached(stripMathDelimiters(latex)), effFontPx)
    val padX = (effFontPx * 0.14f).coerceAtLeast(1.5f)
    val w = ceil(box.width + padX * 2f).toInt().coerceIn(4, 960)
    val h = ceil(box.ascent + box.descent + 4f).toInt().coerceIn(4, 320)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val baselineY = box.ascent + 2f
    box.draw(c, padX, baselineY)
    Triple(bmp, box.ascent + 2f, box.descent + 2f)
}.getOrNull()
