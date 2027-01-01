package com.example.data.util

import com.example.ui.editor.stripMathDelimiters

/**
 * Result of analyzing a paragraph or pasted text for mathematical content.
 */
data class DetectedMathMatch(
    val caption: String,
    val formula: String,
    val isStrongLatex: Boolean,
    val confidence: Float,
)

/**
 * Segment for inline `$...$` math rendering inside normal paragraphs.
 */
sealed class InlineMathSegment {
    data class Plain(val text: String) : InlineMathSegment()
    data class MathExpr(val latex: String) : InlineMathSegment()
}

/**
 * Segment produced when extracting embedded display/LaTeX equations out of a long
 * mixed Bengali/English prose paragraph.
 */
data class TextMathPart(
    val isMath: Boolean,
    val startIndex: Int,
    val endIndex: Int,
    val text: String,
    val caption: String = "",
    val isExplicitDisplay: Boolean = false,
    val isExplicitInline: Boolean = false,
)

/**
 * Lightweight, zero-allocation-friendly offline detector for LaTeX, fractions,
 * calculus/vector expressions, and mixed Bengali + math exam questions.
 * Carefully ignores URLs, file paths, and calendar dates (e.g. 12/31/2026).
 */
object MathAutoDetector {

    private val StrongLatexCmdRegex = Regex(
        """\\(frac|dfrac|tfrac|cfrac|binom|sqrt|sum|prod|int|iint|iiint|oint|lim|limsup|liminf|partial|nabla|left|right|begin|mathbf|boldsymbol|mathbb|mathcal|mathrm|text|textbf|textit|textrm|displaystyle|textstyle|vec|hat|bar|overline|underline|tilde|dot|ddot|boxed|cancel|mat|xrightarrow|xleftarrow|vert|Vert|mid|parallel|perp|hbar|ell|Re|Im|dag|dagger|prime|star|circ|bullet|oplus|otimes|langle|rangle|lfloor|rfloor|lceil|rceil|alpha|beta|gamma|delta|epsilon|varepsilon|zeta|eta|theta|vartheta|iota|kappa|lambda|mu|nu|xi|pi|rho|sigma|tau|phi|varphi|chi|psi|omega|Gamma|Delta|Theta|Lambda|Xi|Pi|Sigma|Phi|Psi|Omega|infty|pm|mp|times|cdot|div|neq|leq|geq|le|ge|ll|gg|sim|simeq|cong|approx|equiv|propto|forall|exists|subset|subseteq|cup|cap|in|notin|neg|land|lor|setminus|emptyset|varnothing|Rightarrow|Leftrightarrow|rightarrow|leftarrow|to|quad|qquad|sin|cos|tan|log|ln|exp|det)\b"""
    )

    private val DisplayBlockRegex = Regex(
        """\$\$[\s\S]+?\$\$|\\\[[\s\S]+?\\\]|\\begin\{([a-zA-Z*]+)\}[\s\S]+?\\end\{\1\}"""
    )
    private val DisplayDelimRegex = Regex("""^\s*(\$\$[\s\S]+\$\$|\\\[[\s\S]+\\\]|\\\([\s\S]+\\\))\s*$""")
    private val InlineDollarRegex = Regex("""\$(?!\s)([^$\n]{1,320}?)(?<!\s)\$""")
    private val InlineParenLatexRegex = Regex("""\\\(([^)\n]{1,320}?)\\\)""")
    private val UrlOrPathRegex = Regex("""(https?://|www\.|ftp://|[A-Za-z]:\\|/\w+/\w+/)""")
    private val DateLikeRegex = Regex("""^\s*\d{1,4}[/\-.]\d{1,2}[/\-.]\d{1,4}\s*$""")
    private val SimpleFractionRegex = Regex("""(^|[\s=(+\-−])([a-zA-Z0-9\u0980-\u09FF()]+)\s*/\s*([a-zA-Z0-9\u0980-\u09FF()]+)([\s=)+,\-−]|$)""")
    private val PowerSubRegex = Regex("""[a-zA-Z)\]}]\s*[\^_]\s*(\{[^}]+\}|[a-zA-Z0-9+\-]+)""")
    private val UnicodeMathRegex = Regex("""[∫∬∭∮∑∏√∂∇∞±∓≠≤≥≈≡∝∈∉⊂∪∩∀∃⇒⇔→←αβγδεζηθλμπρστφχψωΔΣΩ]""")
    private val BengaliCharRegex = Regex("""[\u0980-\u09FF]""")
    private val CommonDifferentials = setOf("dx", "dy", "dz", "dt", "dr", "ds", "du", "dv", "dV", "dS", "dA", "dL", "dl", "dp", "dq", "dm", "dE", "dF", "dW")

    fun convertSimpleFractionsToLatex(input: String): String {
        if (input.contains('\\') || UrlOrPathRegex.containsMatchIn(input) || DateLikeRegex.matches(input)) {
            return input
        }
        return SimpleFractionRegex.replace(input) { m ->
            val left = m.groupValues[1]
            val num = m.groupValues[2]
            val den = m.groupValues[3]
            val right = m.groupValues[4]
            val looksWordPair = num.length >= 2 && den.length >= 2 &&
                num.all { it.isLetter() } && den.all { it.isLetter() }
            if (looksWordPair) m.value else "$left\\frac{$num}{$den}$right"
        }
    }

    fun findChangedRange(oldText: String, newText: String): IntRange? {
        if (newText.length <= oldText.length) return null
        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var suffix = 0
        while (suffix < minLen - prefix &&
            oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]
        ) {
            suffix++
        }
        val endExclusive = newText.length - suffix
        return if (endExclusive > prefix) prefix until endExclusive else null
    }

    fun detectEquation(raw: String, strictForAutoEnter: Boolean = false): DetectedMathMatch? {
        val text = raw.trim()
        if (text.length < 2) return null
        if (UrlOrPathRegex.containsMatchIn(text)) return null
        if (DateLikeRegex.matches(text)) return null

        if (DisplayDelimRegex.matches(text)) {
            val inner = stripMathDelimiters(text)
            if (inner.isNotBlank()) return DetectedMathMatch("", inner, isStrongLatex = true, confidence = 1.0f)
        }

        val singleDollar = InlineDollarRegex.matchEntire(text)
        if (singleDollar != null) {
            return DetectedMathMatch("", singleDollar.groupValues[1].trim(), isStrongLatex = true, confidence = 0.98f)
        }

        val lines = text.lines()
        if (lines.size >= 2) {
            val firstMathIdx = lines.indexOfFirst { line ->
                val l = line.trim()
                l.isNotEmpty() && (StrongLatexCmdRegex.containsMatchIn(l) || UnicodeMathRegex.containsMatchIn(l))
            }
            if (firstMathIdx > 0) {
                val caption = lines.subList(0, firstMathIdx).joinToString(" ").trim()
                val rest = lines.subList(firstMathIdx, lines.size).joinToString("\n").trim()
                val restPlain = stripLatexForProseCheck(rest)
                val restLooksPureMath = restPlain.count { it in '\u0980'..'\u09FF' } < 8 &&
                    countConsecutiveProseWords(restPlain) < 4
                val formula = stripMathDelimiters(rest)
                if (restLooksPureMath && formula.isNotBlank() && caption.length <= 120) {
                    return DetectedMathMatch(caption, formula, isStrongLatex = true, confidence = 0.95f)
                }
            }
        }

        val latexHits = StrongLatexCmdRegex.findAll(text).count()
        val unicodeHits = UnicodeMathRegex.findAll(text).count()
        val hasPowSub = PowerSubRegex.containsMatchIn(text)
        val hasEquals = text.contains('=')
        val hasSimpleFrac = SimpleFractionRegex.findAll(text).any { m ->
            val n = m.groupValues[2]; val d = m.groupValues[3]
            !(n.length >= 2 && d.length >= 2 && n.all { it.isLetter() } && d.all { it.isLetter() })
        }

        if (latexHits >= 1) {
            val outside = stripLatexForProseCheck(text)
            val bengaliCount = BengaliCharRegex.findAll(outside).count()
            val proseRun = countConsecutiveProseWords(outside)
            val isMixedProse = bengaliCount >= 6 || proseRun >= 4 || (outside.length > 100 && proseRun >= 3)
            if (isMixedProse) return null
        }

        if (latexHits >= 2) {
            return DetectedMathMatch("", stripMathDelimiters(text), isStrongLatex = true, confidence = 0.98f)
        }
        if (latexHits == 1) {
            val wordCount = text.split(Regex("\\s+")).size
            val isMostlyMath = wordCount <= 18 || (text.contains('\\') && (hasEquals || text.contains('{')))
            if (isMostlyMath) {
                return DetectedMathMatch("", stripMathDelimiters(text), isStrongLatex = true, confidence = 0.9f)
            }
        }
        if (unicodeHits >= 2 && (hasEquals || hasPowSub || hasSimpleFrac)) {
            val proseRun = countConsecutiveProseWords(text)
            if (proseRun < 4) {
                return DetectedMathMatch("", text, isStrongLatex = false, confidence = 0.85f)
            }
        }

        if (!strictForAutoEnter) {
            if (hasPowSub && (hasEquals || unicodeHits >= 1 || hasSimpleFrac)) {
                return DetectedMathMatch("", text, isStrongLatex = false, confidence = 0.78f)
            }
            if (hasSimpleFrac && (hasEquals || text.any { it == '+' || it == '-' || it == '*' || it == '×' })) {
                return DetectedMathMatch("", convertSimpleFractionsToLatex(text), isStrongLatex = false, confidence = 0.74f)
            }
        } else {
            val isShortPureExpr = text.length <= 80 && !text.contains(". ")
            if (isShortPureExpr && hasEquals && (hasPowSub || hasSimpleFrac)) {
                return DetectedMathMatch("", convertSimpleFractionsToLatex(text), isStrongLatex = false, confidence = 0.84f)
            }
        }

        return null
    }

    fun isStrongLatexPaste(raw: String): DetectedMathMatch? {
        val t = raw.trim()
        if (t.length < 4 || t.length > 3000) return null
        if (UrlOrPathRegex.containsMatchIn(t)) return null
        val match = detectEquation(t, strictForAutoEnter = true) ?: return null
        return if (match.isStrongLatex && match.confidence >= 0.9f) match else null
    }

    fun hasEmbeddedLatex(text: String): Boolean {
        if (!text.contains('\\') && !text.contains("$$")) return false
        return splitEmbeddedLatexBlocks(text).any { it.isMath }
    }

    fun splitEmbeddedLatexBlocks(text: String): List<TextMathPart> {
        if (text.isEmpty() || text.length > 40_000 || (!text.contains('\\') && !text.contains('$'))) {
            return listOf(TextMathPart(false, 0, text.length, text))
        }
        if (UrlOrPathRegex.containsMatchIn(text)) {
            return listOf(TextMathPart(false, 0, text.length, text))
        }

        // Track classified ranges: (range, isExplicitDisplay, isExplicitInline)
        data class ClassifiedRange(val range: IntRange, val isDisplay: Boolean, val isInline: Boolean)
        val mathRanges = mutableListOf<ClassifiedRange>()

        // 1. Explicit display math ($$...$$, \[...\], \begin...\end)
        for (m in DisplayBlockRegex.findAll(text)) {
            val inner = stripMathDelimiters(m.value)
            if (inner.isNotBlank()) mathRanges.add(ClassifiedRange(m.range, isDisplay = true, isInline = false))
        }

        // 2. Explicit inline math ($...$ and \(...\)) — ALWAYS include delimiters in range so NO stray '$' leaks!
        val explicitInlineRegex = Regex("""(?<!\$)\$(?!\$)(?!\s)([^$\n]{1,320}?)(?<!\s)\$(?!\$)|\\\(([^)\n]{1,320}?)\\\)""")
        for (m in explicitInlineRegex.findAll(text)) {
            if (mathRanges.any { m.range.first <= it.range.last && m.range.last >= it.range.first }) continue
            val inner = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
            val looksCurrency = m.value.startsWith("$") && inner.matches(Regex("""^\d[\d,.]*(\s|$)"""))
            if (inner.isNotBlank() && !looksCurrency) {
                mathRanges.add(ClassifiedRange(m.range, isDisplay = false, isInline = true))
            }
        }

        // 3. Unwrapped LaTeX commands outside explicit delimiters (e.g. "E = h\nu", "\langle E \rangle", "u(\nu, T)")
        val occupied = mathRanges.map { it.range }
        val cmdMatches = StrongLatexCmdRegex.findAll(text).toList()
        var lastScannedEnd = -1
        for (cm in cmdMatches) {
            val rawStart = cm.range.first
            if (rawStart <= lastScannedEnd) continue
            if (mathRanges.any { rawStart in it.range }) continue
            val allBlocked = mathRanges.map { it.range }
            val start = expandStartForMathPrefix(text, rawStart, allBlocked, lastScannedEnd + 1)
            val endExclusive = scanUnwrappedLatexRun(text, rawStart, allBlocked)
            val rawRun = text.substring(start, endExclusive).trimEnd()
            val trimmedEnd = start + rawRun.length
            if (trimmedEnd > start && (isValidExtractedLatexRun(rawRun) || isCompactInlineSymbolRun(rawRun))) {
                val range = start until trimmedEnd
                if (mathRanges.none { range.first <= it.range.last && range.last >= it.range.first }) {
                    val onOwnLine = isStandaloneOnLine(text, range.first, range.last + 1)
                    mathRanges.add(ClassifiedRange(range, isDisplay = onOwnLine && AiMathNormalizer.isDisplayWorthyMath(rawRun, false), isInline = !onOwnLine))
                    lastScannedEnd = trimmedEnd - 1
                } else {
                    lastScannedEnd = cm.range.last
                }
            } else {
                lastScannedEnd = cm.range.last
            }
        }

        // Prevent unused warning on occupied
        if (occupied.isEmpty() && mathRanges.isEmpty()) {
            return listOf(TextMathPart(false, 0, text.length, text))
        }

        val sorted = mathRanges.sortedBy { it.range.first }
        val merged = mutableListOf<ClassifiedRange>()
        for (r in sorted) {
            if (merged.isEmpty() || r.range.first > merged.last().range.last + 1) {
                merged.add(r)
            } else {
                val prev = merged.removeAt(merged.lastIndex)
                merged.add(
                    ClassifiedRange(
                        prev.range.first..maxOf(prev.range.last, r.range.last),
                        isDisplay = prev.isDisplay || r.isDisplay,
                        isInline = prev.isInline && !r.isDisplay,
                    )
                )
            }
        }

        val result = mutableListOf<TextMathPart>()
        var cursor = 0
        for (mr in merged) {
            val r = mr.range
            if (r.first > cursor) {
                val plain = text.substring(cursor, r.first)
                if (plain.isNotEmpty()) result.add(TextMathPart(false, cursor, r.first, plain))
            }
            val rawSlice = text.substring(r.first, r.last + 1)
            val cleaned = stripMathDelimiters(rawSlice).trim()
            if (cleaned.isNotEmpty()) {
                result.add(
                    TextMathPart(
                        isMath = true,
                        startIndex = r.first,
                        endIndex = r.last + 1,
                        text = cleaned,
                        isExplicitDisplay = mr.isDisplay,
                        isExplicitInline = mr.isInline,
                    )
                )
            }
            cursor = r.last + 1
        }
        if (cursor < text.length) {
            val tail = text.substring(cursor)
            if (tail.isNotEmpty()) result.add(TextMathPart(false, cursor, text.length, tail))
        }
        return result
    }

    private fun isCompactInlineSymbolRun(raw: String): Boolean {
        val cleaned = stripMathDelimiters(raw).trim()
        if (cleaned.length < 2 || cleaned.length > 48) return false
        return StrongLatexCmdRegex.containsMatchIn(cleaned) && !cleaned.contains('\n')
    }

    private fun isStandaloneOnLine(text: String, start: Int, endExcl: Int): Boolean {
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', endExcl).let { if (it < 0) text.length else it }
        val before = text.substring(lineStart, start).trim()
        val after = text.substring(endExcl, lineEnd).trim()
        return before.isEmpty() && after.isEmpty()
    }

    private fun expandStartForMathPrefix(
        text: String,
        cmdStart: Int,
        blockedRanges: List<IntRange>,
        floor: Int,
    ): Int {
        val safeFloor = floor.coerceAtLeast(0)
        val windowStart = maxOf(safeFloor, cmdStart - 24)
        var i = cmdStart - 1
        while (i >= windowStart && (text[i] == ' ' || text[i] == '\t')) i--
        if (i < windowStart) return cmdStart
        val lastChar = text[i]
        if (lastChar !in "=+-*/(" && lastChar != '−') return cmdStart
        var best = i
        i--
        var sawIdent = false
        while (i >= windowStart) {
            if (blockedRanges.any { i in it }) break
            val ch = text[i]
            if (ch == '\n' || ch == '\r' || ch == '$' || ch in '\u0980'..'\u09FF') break
            if (ch.isLetterOrDigit() || ch in "_^'()") {
                sawIdent = sawIdent || ch.isLetterOrDigit()
                best = i
                i--
                continue
            }
            if (ch == ' ' || ch == '\t') {
                if (sawIdent) break
                i--
                continue
            }
            break
        }
        val compact = text.substring(best, cmdStart).filterNot { it == ' ' || it == '\t' }
        val looksLikeMathLhs = compact.isNotEmpty() && compact.length <= 12 &&
            (compact.contains('=') || compact.length <= 2) &&
            !Regex("""[a-zA-Z]{4,}""").containsMatchIn(compact.replace("sin", "").replace("cos", "").replace("tan", "").replace("log", ""))
        return if (looksLikeMathLhs) best else cmdStart
    }

    private fun scanUnwrappedLatexRun(text: String, start: Int, blockedRanges: List<IntRange>): Int {
        var i = start
        var braceDepth = 0
        var leftRightDepth = 0
        var lastGoodEnd = start
        var consecutivePlainWords = 0
        var sawThinSpaceBeforeDiff = false

        while (i < text.length) {
            if (blockedRanges.any { i in it }) break
            val ch = text[i]
            if (ch == '$' && braceDepth == 0) break
            if (ch in '\u0980'..'\u09FF' && braceDepth == 0) break

            if (ch == '\\') {
                sawThinSpaceBeforeDiff = false
                if (i + 1 < text.length) {
                    val next = text[i + 1]
                    if (next == ',' || next == ';' || next == ':' || next == '!' || next == ' ') {
                        sawThinSpaceBeforeDiff = (next == ',' || next == ';' || next == ':')
                        i += 2
                        lastGoodEnd = i
                        consecutivePlainWords = 0
                        continue
                    }
                    if (next.isLetter()) {
                        var j = i + 1
                        while (j < text.length && text[j].isLetter()) j++
                        val cmd = text.substring(i + 1, j)
                        if (cmd == "left") leftRightDepth++
                        else if (cmd == "right" && leftRightDepth > 0) leftRightDepth--
                        i = j
                        lastGoodEnd = i
                        consecutivePlainWords = 0
                        continue
                    }
                    if (next == '\\' || next == '{' || next == '}' || next == '|' || next == '[' || next == ']') {
                        i += 2
                        lastGoodEnd = i
                        consecutivePlainWords = 0
                        continue
                    }
                }
                break
            }

            if (ch == '{') {
                braceDepth++; i++; lastGoodEnd = i; consecutivePlainWords = 0; continue
            }
            if (ch == '}') {
                if (braceDepth > 0) {
                    braceDepth--; i++; lastGoodEnd = i; consecutivePlainWords = 0; continue
                } else break
            }

            if (ch == ' ' || ch == '\t') { i++; continue }
            if (ch == '\n' || ch == '\r') {
                if (braceDepth == 0 && leftRightDepth == 0) {
                    var peek = i + 1
                    while (peek < text.length && (text[peek] == ' ' || text[peek] == '\t')) peek++
                    val nextChar = text.getOrNull(peek)
                    val continuesMath = nextChar != null && (
                        nextChar == '\\' ||
                        nextChar in "=+-*/^_()[]{}|∫∑∏√∂∇" ||
                        (nextChar.isLetter() && peek + 1 < text.length && text[peek + 1] in "^_=+-*/")
                    )
                    if (!continuesMath) break
                    i = peek
                    continue
                }
                i++
                continue
            }

            if (ch.isDigit() || ch in "=+-*/^_()[]{}|.,:;'!<>~×÷±∓≠≤≥≈≡∝∈∉⊂∪∩∀∃⇒⇔→←∫∬∭∮∑∏√∂∇∞αβγδεζηθλμπρστφχψωΔΣΩ") {
                i++; lastGoodEnd = i; consecutivePlainWords = 0; sawThinSpaceBeforeDiff = false; continue
            }

            if (ch.isLetter()) {
                var j = i
                while (j < text.length && text[j].isLetter()) j++
                val word = text.substring(i, j)
                if (braceDepth > 0 || leftRightDepth > 0) {
                    if (braceDepth == 0 && AiMathNormalizer.isProseWord(word)) break
                    i = j; lastGoodEnd = i; consecutivePlainWords = 0; continue
                }
                if (AiMathNormalizer.isProseWord(word)) break
                if (word in CommonDifferentials || (sawThinSpaceBeforeDiff && word.length <= 3)) {
                    i = j; lastGoodEnd = i; consecutivePlainWords = 0; sawThinSpaceBeforeDiff = false
                    var peek = j
                    while (peek < text.length && (text[peek] == ' ' || text[peek] == '\t')) peek++
                    val nc = text.getOrNull(peek)
                    if (nc == null || (nc != '\\' && nc !in "=+-*/^_()[]{}|,;")) break
                    continue
                }
                val nextNonWs = run {
                    var p = j
                    while (p < text.length && (text[p] == ' ' || text[p] == '\t')) p++
                    text.getOrNull(p)
                }
                val followedByMathOp = nextNonWs != null && nextNonWs in "=+-*/^_()[]{}|\\,"
                if (word.length == 1 || (followedByMathOp && !AiMathNormalizer.isProseWord(word))) {
                    i = j; lastGoodEnd = i; consecutivePlainWords = 0; continue
                }
                consecutivePlainWords++
                if (consecutivePlainWords >= 1) break
            }

            if (braceDepth == 0) break
            i++
        }
        return lastGoodEnd
    }

    private fun isValidExtractedLatexRun(raw: String): Boolean {
        val cleaned = stripMathDelimiters(raw).trim()
        if (cleaned.length < 6) return false
        val hits = StrongLatexCmdRegex.findAll(cleaned).count()
        val hasStructuralMath = cleaned.contains('=') || cleaned.contains('{') ||
            cleaned.contains('^') || cleaned.contains('_') || UnicodeMathRegex.containsMatchIn(cleaned)
        return (hits >= 2) || (hits == 1 && hasStructuralMath)
    }

    private fun stripLatexForProseCheck(text: String): String {
        return text
            .replace(Regex("""\\[a-zA-Z]+"""), " ")
            .replace(Regex("""\\[,;:! ]"""), " ")
            .replace(Regex("""[{}\[\]()=+\-*/^_|∫∬∭∮∑∏√∂∇∞±∓≠≤≥≈≡∝∈∉⊂∪∩∀∃⇒⇔→←\d]"""), " ")
    }

    private fun countConsecutiveProseWords(text: String): Int {
        var maxRun = 0
        var cur = 0
        for (tok in text.split(Regex("""\s+"""))) {
            val clean = tok.trim(',', '.', ';', ':', '?', '!', '"', '\'')
            if (clean.length >= 2 && clean.all { it.isLetter() || it in '\u0980'..'\u09FF' }) {
                cur++
                if (cur > maxRun) maxRun = cur
            } else if (clean.isNotEmpty()) {
                cur = 0
            }
        }
        return maxRun
    }

    fun hasInlineMath(text: String): Boolean {
        if (!text.contains('$') && !text.contains("\\(")) return false
        return InlineDollarRegex.containsMatchIn(text) || InlineParenLatexRegex.containsMatchIn(text)
    }

    fun splitInlineMathSegments(text: String): List<InlineMathSegment> {
        if (!hasInlineMath(text)) return listOf(InlineMathSegment.Plain(text))
        val out = mutableListOf<InlineMathSegment>()
        var cursor = 0
        val combined = Regex("""\$(?!\s)([^$\n]{1,320}?)(?<!\s)\$|\\\(([^)\n]{1,320}?)\\\)""")
        for (m in combined.findAll(text)) {
            if (m.range.first > cursor) {
                out.add(InlineMathSegment.Plain(text.substring(cursor, m.range.first)))
            }
            val expr = m.groupValues[1].ifEmpty { m.groupValues[2] }.trim()
            if (expr.isNotEmpty()) out.add(InlineMathSegment.MathExpr(expr))
            cursor = m.range.last + 1
        }
        if (cursor < text.length) out.add(InlineMathSegment.Plain(text.substring(cursor)))
        return out
    }
}
