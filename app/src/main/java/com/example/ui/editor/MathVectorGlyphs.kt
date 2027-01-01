package com.example.ui.editor

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.max
import kotlin.math.min

/**
 * High-precision filled calligraphic vector glyphs for textbook LaTeX/KaTeX rendering.
 * Replaces thin constant-stroke paths and scaled font glyphs with authentic thick-to-thin
 * Computer Modern / STIX optical shapes across Compose Canvas, PDF export, and PNG export.
 */
internal object MathVectorGlyphs {

    private fun fillPaint(ink: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        style = Paint.Style.FILL
    }

    private fun strokePaint(ink: Int, width: Float): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun isSupportedBigOp(symbol: String): Boolean =
        symbol == "∑" || symbol == "∏" || symbol == "∫" || symbol == "∬" ||
            symbol == "∭" || symbol == "∮" || symbol == "∯"

    /**
     * Draws an optical textbook delimiter (`(`, `)`, `[`, `]`, `{`, `}`, `|`, `‖`, `⟨`, `⟩`, `⌊`, `⌋`, `⌈`, `⌉`).
     */
    fun drawDelimiter(
        canvas: Canvas,
        delim: String,
        x: Float,
        w: Float,
        topY: Float,
        botY: Float,
        sizePx: Float,
        ink: Int,
        weightMult: Float,
        isLeft: Boolean,
    ): Boolean {
        val h = (botY - topY).coerceAtLeast(sizePx * 0.9f)
        val midY = (topY + botY) / 2f
        val baseStroke = (sizePx * 0.064f * weightMult).coerceIn(1.05f, 4.2f)
        val fill = fillPaint(ink)

        return when (delim) {
            "(" -> {
                val belly = (min(w * 0.34f, baseStroke * 1.95f)).coerceAtLeast(baseStroke * 1.15f)
                val tip = (baseStroke * 0.34f).coerceAtLeast(0.75f)
                val rightX = x + w - w * 0.10f
                val leftOuter = x + w * 0.08f
                val p = Path().apply {
                    moveTo(rightX, topY)
                    cubicTo(leftOuter, topY + h * 0.22f, leftOuter, botY - h * 0.22f, rightX, botY)
                    lineTo(rightX - tip, botY)
                    cubicTo(leftOuter + belly, botY - h * 0.22f, leftOuter + belly, topY + h * 0.22f, rightX - tip, topY)
                    close()
                }
                canvas.drawPath(p, fill)
                true
            }
            ")" -> {
                val belly = (min(w * 0.34f, baseStroke * 1.95f)).coerceAtLeast(baseStroke * 1.15f)
                val tip = (baseStroke * 0.34f).coerceAtLeast(0.75f)
                val leftX = x + w * 0.10f
                val rightOuter = x + w - w * 0.08f
                val p = Path().apply {
                    moveTo(leftX, topY)
                    cubicTo(rightOuter, topY + h * 0.22f, rightOuter, botY - h * 0.22f, leftX, botY)
                    lineTo(leftX + tip, botY)
                    cubicTo(rightOuter - belly, botY - h * 0.22f, rightOuter - belly, topY + h * 0.22f, leftX + tip, topY)
                    close()
                }
                canvas.drawPath(p, fill)
                true
            }
            "[" -> {
                val stem = (baseStroke * 1.18f).coerceAtMost(w * 0.38f)
                val bar = (baseStroke * 0.85f).coerceAtLeast(0.95f)
                val lx = x + w * 0.18f
                val rx = x + w - w * 0.12f
                canvas.drawRect(lx, topY, lx + stem, botY, fill)
                canvas.drawRect(lx, topY, rx, topY + bar, fill)
                canvas.drawRect(lx, botY - bar, rx, botY, fill)
                true
            }
            "]" -> {
                val stem = (baseStroke * 1.18f).coerceAtMost(w * 0.38f)
                val bar = (baseStroke * 0.85f).coerceAtLeast(0.95f)
                val lx = x + w * 0.12f
                val rx = x + w - w * 0.18f
                canvas.drawRect(rx - stem, topY, rx, botY, fill)
                canvas.drawRect(lx, topY, rx, topY + bar, fill)
                canvas.drawRect(lx, botY - bar, rx, botY, fill)
                true
            }
            "{" -> {
                drawCurlyBrace(canvas, x, w, topY, midY, botY, baseStroke, fill, isLeft = true)
                true
            }
            "}" -> {
                drawCurlyBrace(canvas, x, w, topY, midY, botY, baseStroke, fill, isLeft = false)
                true
            }
            "|" -> {
                val cx = x + w / 2f
                val hw = (baseStroke * 0.56f).coerceAtLeast(0.8f)
                canvas.drawRect(cx - hw, topY, cx + hw, botY, fill)
                true
            }
            "‖" -> {
                val gap = max(baseStroke * 2.1f, w * 0.30f)
                val cx = x + w / 2f
                val hw = (baseStroke * 0.48f).coerceAtLeast(0.75f)
                canvas.drawRect(cx - gap / 2f - hw, topY, cx - gap / 2f + hw, botY, fill)
                canvas.drawRect(cx + gap / 2f - hw, topY, cx + gap / 2f + hw, botY, fill)
                true
            }
            "⟨" -> {
                val inset = w * 0.14f
                val st = strokePaint(ink, baseStroke * 1.05f)
                val p = Path().apply {
                    moveTo(x + w - inset, topY)
                    lineTo(x + inset, midY)
                    lineTo(x + w - inset, botY)
                }
                canvas.drawPath(p, st)
                true
            }
            "⟩" -> {
                val inset = w * 0.14f
                val st = strokePaint(ink, baseStroke * 1.05f)
                val p = Path().apply {
                    moveTo(x + inset, topY)
                    lineTo(x + w - inset, midY)
                    lineTo(x + inset, botY)
                }
                canvas.drawPath(p, st)
                true
            }
            "⌊" -> {
                val stem = (baseStroke * 1.15f).coerceAtMost(w * 0.38f)
                val bar = (baseStroke * 0.85f).coerceAtLeast(0.95f)
                val lx = x + w * 0.18f
                val rx = x + w - w * 0.12f
                canvas.drawRect(lx, topY, lx + stem, botY, fill)
                canvas.drawRect(lx, botY - bar, rx, botY, fill)
                true
            }
            "⌋" -> {
                val stem = (baseStroke * 1.15f).coerceAtMost(w * 0.38f)
                val bar = (baseStroke * 0.85f).coerceAtLeast(0.95f)
                val lx = x + w * 0.12f
                val rx = x + w - w * 0.18f
                canvas.drawRect(rx - stem, topY, rx, botY, fill)
                canvas.drawRect(lx, botY - bar, rx, botY, fill)
                true
            }
            "⌈" -> {
                val stem = (baseStroke * 1.15f).coerceAtMost(w * 0.38f)
                val bar = (baseStroke * 0.85f).coerceAtLeast(0.95f)
                val lx = x + w * 0.18f
                val rx = x + w - w * 0.12f
                canvas.drawRect(lx, topY, lx + stem, botY, fill)
                canvas.drawRect(lx, topY, rx, topY + bar, fill)
                true
            }
            "⌉" -> {
                val stem = (baseStroke * 1.15f).coerceAtMost(w * 0.38f)
                val bar = (baseStroke * 0.85f).coerceAtLeast(0.95f)
                val lx = x + w * 0.12f
                val rx = x + w - w * 0.18f
                canvas.drawRect(rx - stem, topY, rx, botY, fill)
                canvas.drawRect(lx, topY, rx, topY + bar, fill)
                true
            }
            else -> false
        }
    }

    private fun drawCurlyBrace(
        canvas: Canvas,
        x: Float,
        w: Float,
        topY: Float,
        midY: Float,
        botY: Float,
        baseStroke: Float,
        fill: Paint,
        isLeft: Boolean,
    ) {
        val h = botY - topY
        val stem = (min(w * 0.28f, baseStroke * 1.65f)).coerceAtLeast(baseStroke)
        val cuspR = (h * 0.10f).coerceIn(sizeBound(w, 0.35f), h * 0.18f)
        val dir = if (isLeft) 1f else -1f
        val mx = x + w * if (isLeft) 0.56f else 0.44f
        val tipX = x + if (isLeft) w * 0.08f else w * 0.92f
        val endX = x + if (isLeft) w * 0.92f else w * 0.08f

        val p = Path().apply {
            // Outer contour from top terminal to bottom terminal
            moveTo(endX, topY)
            quadTo(mx - dir * stem * 0.55f, topY, mx - dir * stem * 0.55f, topY + cuspR)
            lineTo(mx - dir * stem * 0.55f, midY - cuspR)
            quadTo(mx - dir * stem * 0.55f, midY, tipX, midY)
            quadTo(mx - dir * stem * 0.55f, midY, mx - dir * stem * 0.55f, midY + cuspR)
            lineTo(mx - dir * stem * 0.55f, botY - cuspR)
            quadTo(mx - dir * stem * 0.55f, botY, endX, botY)
            // Inner contour back up (slightly thinner at tips, fuller in vertical stems)
            lineTo(endX, botY - baseStroke * 0.42f)
            quadTo(mx + dir * stem * 0.55f, botY - baseStroke * 0.32f, mx + dir * stem * 0.55f, botY - cuspR)
            lineTo(mx + dir * stem * 0.55f, midY + cuspR * 0.95f)
            quadTo(mx + dir * stem * 0.55f, midY + baseStroke * 0.16f, tipX + dir * baseStroke * 0.55f, midY)
            quadTo(mx + dir * stem * 0.55f, midY - baseStroke * 0.16f, mx + dir * stem * 0.55f, midY - cuspR * 0.95f)
            lineTo(mx + dir * stem * 0.55f, topY + cuspR)
            quadTo(mx + dir * stem * 0.55f, topY + baseStroke * 0.32f, endX, topY + baseStroke * 0.42f)
            close()
        }
        canvas.drawPath(p, fill)
    }

    private fun sizeBound(w: Float, frac: Float): Float = (w * frac).coerceAtLeast(2.5f)

    /**
     * Draws authentic vector textbook Big Operators (`∑`, `∏`, `∫`, `∬`, `∭`, `∮`, `∯`).
     */
    fun drawBigOp(
        canvas: Canvas,
        symbol: String,
        x: Float,
        topY: Float,
        width: Float,
        height: Float,
        ink: Int,
        weightMult: Float,
    ) {
        val fill = fillPaint(ink)
        when (symbol) {
            "∑" -> drawSigma(canvas, x, topY, width, height, fill, weightMult)
            "∏" -> drawProd(canvas, x, topY, width, height, fill, weightMult)
            "∫" -> drawIntegral(canvas, x, topY, width, height, fill, weightMult, count = 1, closedLoop = false)
            "∬" -> drawIntegral(canvas, x, topY, width, height, fill, weightMult, count = 2, closedLoop = false)
            "∭" -> drawIntegral(canvas, x, topY, width, height, fill, weightMult, count = 3, closedLoop = false)
            "∮" -> drawIntegral(canvas, x, topY, width, height, fill, weightMult, count = 1, closedLoop = true)
            "∯" -> drawIntegral(canvas, x, topY, width, height, fill, weightMult, count = 2, closedLoop = true)
        }
    }

    private fun drawSigma(
        canvas: Canvas,
        x: Float,
        topY: Float,
        w: Float,
        h: Float,
        fill: Paint,
        weightMult: Float,
    ) {
        val l = x + w * 0.08f
        val r = x + w * 0.92f
        val t = topY
        val b = topY + h
        val bar = (h * 0.068f * weightMult).coerceIn(1.2f, h * 0.11f)
        val diagThick = (w * 0.145f * weightMult).coerceIn(1.5f, w * 0.22f)
        val serifDrop = h * 0.17f
        val serifThick = (w * 0.055f).coerceAtLeast(1.0f)
        val apexX = x + w * 0.50f
        val midY = topY + h * 0.50f

        val p = Path().apply {
            // Outer boundary clockwise from top-left
            moveTo(l, t)
            lineTo(r, t)
            lineTo(r, t + serifDrop)
            lineTo(r - serifThick * 1.15f, t + serifDrop)
            // Tapered top serif back to top bar
            quadTo(r - w * 0.10f, t + bar * 1.05f, r - w * 0.24f, t + bar)
            // Upper inner diagonal to waist
            lineTo(l + diagThick * 1.05f, t + bar)
            lineTo(apexX, midY - bar * 0.18f)
            // Lower inner diagonal down to bottom bar
            lineTo(l + w * 0.14f, b - bar * 1.25f)
            lineTo(r - w * 0.22f, b - bar * 1.25f)
            quadTo(r - w * 0.07f, b - bar * 1.35f, r - serifThick * 1.0f, b - serifDrop * 1.12f)
            lineTo(r, b - serifDrop * 1.12f)
            lineTo(r - w * 0.03f, b)
            lineTo(l, b)
            // Return up lower-left slender-to-firm diagonal
            lineTo(l, b - bar * 0.45f)
            lineTo(apexX - diagThick * 0.72f, midY + bar * 0.25f)
            // Bold upper-left diagonal back to top-left
            lineTo(l, t + bar * 0.35f)
            close()
        }
        canvas.drawPath(p, fill)
    }

    private fun drawProd(
        canvas: Canvas,
        x: Float,
        topY: Float,
        w: Float,
        h: Float,
        fill: Paint,
        weightMult: Float,
    ) {
        val bar = (h * 0.068f * weightMult).coerceIn(1.2f, h * 0.11f)
        val stem = (w * 0.125f * weightMult).coerceIn(1.5f, w * 0.20f)
        val pad = w * 0.08f
        val serif = w * 0.08f
        val lx = x + pad + serif
        val rx = x + w - pad - serif
        val b = topY + h
        // Top crossbar
        canvas.drawRect(x + pad, topY, x + w - pad, topY + bar, fill)
        // Left & right pillars
        canvas.drawRect(lx, topY, lx + stem, b, fill)
        canvas.drawRect(rx - stem, topY, rx, b, fill)
        // Subtle bottom serifs
        canvas.drawRect(lx - serif * 0.65f, b - bar * 0.68f, lx + stem + serif * 0.65f, b, fill)
        canvas.drawRect(rx - stem - serif * 0.65f, b - bar * 0.68f, rx + serif * 0.65f, b, fill)
    }

    private fun drawIntegral(
        canvas: Canvas,
        x: Float,
        topY: Float,
        w: Float,
        h: Float,
        fill: Paint,
        weightMult: Float,
        count: Int,
        closedLoop: Boolean,
    ) {
        val slotW = if (count == 1) w else w / (count * 0.78f + 0.22f)
        val stepX = if (count == 1) 0f else (w - slotW) / (count - 1).coerceAtLeast(1)
        val stem = (min(slotW * 0.24f, h * 0.056f) * weightMult).coerceIn(1.3f, 4.4f)
        val bulbR = (stem * 1.18f).coerceAtLeast(1.7f)

        for (i in 0 until count) {
            val sx = x + i * stepX
            val cx = sx + slotW * 0.50f
            val topRightX = sx + slotW * 0.80f
            val botLeftX = sx + slotW * 0.20f
            val p = Path().apply {
                // Sleek tapered S-curve integral
                moveTo(topRightX - bulbR * 0.4f, topY + bulbR * 0.6f)
                cubicTo(
                    cx + slotW * 0.08f, topY - h * 0.02f,
                    cx + slotW * 0.02f, topY + h * 0.30f,
                    cx + stem * 0.56f, topY + h * 0.50f
                )
                cubicTo(
                    cx - slotW * 0.02f, topY + h * 0.70f,
                    cx - slotW * 0.02f, topY + h * 1.02f,
                    botLeftX + bulbR * 0.5f, topY + h - bulbR * 0.75f
                )
                lineTo(botLeftX + bulbR * 0.1f, topY + h - bulbR * 1.15f)
                cubicTo(
                    cx - slotW * 0.16f, topY + h * 0.96f,
                    cx - slotW * 0.14f, topY + h * 0.68f,
                    cx - stem * 0.56f, topY + h * 0.50f
                )
                cubicTo(
                    cx - slotW * 0.08f, topY + h * 0.28f,
                    cx - slotW * 0.02f, topY + h * 0.02f,
                    topRightX - bulbR * 0.7f, topY + bulbR * 1.25f
                )
                close()
            }
            canvas.drawPath(p, fill)
            canvas.drawCircle(topRightX - bulbR * 0.3f, topY + bulbR * 0.95f, bulbR * 0.92f, fill)
            canvas.drawCircle(botLeftX + bulbR * 0.3f, topY + h - bulbR * 0.95f, bulbR * 0.92f, fill)
        }

        if (closedLoop) {
            val loopR = (min(w * 0.24f, h * 0.135f)).coerceAtLeast(3.2f)
            val st = strokePaint(fill.color, (stem * 0.68f).coerceAtLeast(1.0f))
            canvas.drawCircle(x + w * 0.50f, topY + h * 0.50f, loopR, st)
        }
    }

    /**
     * Draws a crisp calligraphic radical hook (`√`) connecting seamlessly to the vinculum bar.
     */
    fun drawRadicalHook(
        canvas: Canvas,
        rx: Float,
        rightX: Float,
        hookW: Float,
        topY: Float,
        midY: Float,
        botY: Float,
        strokeW: Float,
        ink: Int,
    ) {
        val thickLeg = strokeW * 1.55f
        val fill = fillPaint(ink)
        val p = Path().apply {
            moveTo(rx + hookW * 0.05f, midY + strokeW * 0.2f)
            lineTo(rx + hookW * 0.30f, midY - strokeW * 0.9f)
            lineTo(rx + hookW * 0.56f, botY - strokeW * 0.8f)
            lineTo(rx + hookW * 0.93f, topY)
            lineTo(rightX, topY)
            lineTo(rightX, topY + strokeW)
            lineTo(rx + hookW * 0.95f, topY + strokeW)
            lineTo(rx + hookW * 0.54f, botY + strokeW * 0.5f)
            lineTo(rx + hookW * 0.20f, midY + strokeW * 0.6f)
            lineTo(rx + hookW * 0.05f, midY + thickLeg * 0.45f)
            close()
        }
        canvas.drawPath(p, fill)
    }
}
