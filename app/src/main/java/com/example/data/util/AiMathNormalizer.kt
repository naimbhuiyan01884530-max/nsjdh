package com.example.data.util

import com.example.data.model.DocBlock
import com.example.data.model.EquationAlign
import com.example.data.model.EquationBoxStyle
import com.example.data.model.EquationVariant
import com.example.ui.editor.stripMathDelimiters

/**
 * Result of normalizing raw AI-copied text (Gemini / ChatGPT / Claude).
 */
data class NormalizedAiText(
    val text: String,
    val healedBreaks: Int,
    val healedSpaces: Int,
)

/**
 * Result of running the manual AI Text Cleaner over a list of blocks.
 */
data class AiRepairResult(
    val blocks: List<DocBlock>,
    val joinedSplits: Int,
    val healedSpaces: Int,
    val proseLeaksFixed: Int,
    val inlineWrapped: Int,
    val displayExtracted: Int,
) {
    val totalFixes: Int get() = joinedSplits + healedSpaces + proseLeaksFixed + inlineWrapped + displayExtracted
}

/**
 * Offline deterministic normalizer & repair engine for AI-generated math notes.
 * Prevents broken spaces/newlines from splitting formulas across lines, trims prose leaks
 * (e.g. "Using", "and", "At low frequencies"), and separates inline vs display math.
 */
object AiMathNormalizer {

    private val ProseStopWords = setOf(
        "using", "and", "where", "with", "for", "then", "from", "at", "in", "of", "on", "to",
        "is", "are", "was", "were", "be", "let", "by", "or", "so", "as", "the", "a", "an",
        "we", "get", "gives", "give", "since", "because", "therefore", "thus", "hence",
        "terms", "term", "wavelength", "frequency", "frequencies", "low", "high", "energy",
        "which", "that", "this", "here", "when", "if", "now", "note", "step", "example",
    )

    private val DisplayOnlyCmdRegex = Regex(
        """\\(sum|prod|coprod|int|iint|iiint|iiiint|oint|oiint|bigcup|bigcap|lim|limsup|liminf|begin|pmatrix|bmatrix|vmatrix|cases|aligned|align|gather)\b"""
    )

    private val AnyLatexCmdRegex = Regex("""\\[a-zA-Z]+""")

    private val SafeInvisibleRegex = Regex("""[\u200B\u200E\u200F\u2060\uFEFF\u00AD]""")
    private val WeirdSpaceRegex = Regex("""[\u00A0\u202F\u2009\u200A\u2002\u2003\u2007\u2008]""")
    private val CmdSpaceBraceRegex = Regex("""\\(frac|dfrac|tfrac|cfrac|sqrt|binom|mathbf|mathrm|text|vec|hat|bar|overline|underline|tilde|dot|ddot|boxed|mathbb|mathcal)\s+\{""")
    private val CloseBraceSpaceOpenRegex = Regex("""\}\s+\{""")
    private val ScriptSpaceRegex = Regex("""\s*([_^])\s+""")
    private val LeftRightSpaceRegex = Regex("""\\(left|right)\s+([(\[{|⟨⌊⌈.)\]}⟩⌋⌉])""")

    /**
     * Cleans invisible clipboard artifacts, weird Unicode spaces, broken spaces around
     * LaTeX commands/subscripts/superscripts, and unintended newlines inside math expressions.
     */
    fun normalizeAiMathText(raw: String): NormalizedAiText {
        if (raw.isEmpty()) return NormalizedAiText("", 0, 0)
        // Guard against extreme clipboard payloads causing UI stalls
        var text = if (raw.length > 60_000) raw.take(60_000) else raw
        var healedSpaces = 0
        var healedBreaks = 0

        text = text.replace("\r\n", "\n").replace('\r', '\n')

        val noInv = SafeInvisibleRegex.replace(text, "")
        if (noInv.length != text.length) {
            healedSpaces += (text.length - noInv.length)
            text = noInv
        }

        val normWs = WeirdSpaceRegex.replace(text, " ")
        if (normWs != text) {
            healedSpaces++
            text = normWs
        }

        // Convert \[...\] / \(...\) spaces & heal command braces
        val s1 = CmdSpaceBraceRegex.replace(text) { m ->
            healedSpaces++
            "\\${m.groupValues[1]}{"
        }
        text = s1

        val s2 = LeftRightSpaceRegex.replace(text) { m ->
            healedSpaces++
            "\\${m.groupValues[1]}${m.groupValues[2]}"
        }
        text = s2

        // Tighten `_ {n}` or `^ {2}` only near math tokens
        if (text.contains('^') || text.contains('_')) {
            val s3 = ScriptSpaceRegex.replace(text) { m ->
                healedSpaces++
                m.groupValues[1]
            }
            text = s3
        }

        // Rejoin `} {` inside \frac{a} {b} / \binom{n} {k}
        if (text.contains("\\frac") || text.contains("\\dfrac") || text.contains("\\binom")) {
            val s4 = CloseBraceSpaceOpenRegex.replace(text) {
                healedSpaces++
                "}{"
            }
            text = s4
        }

        // Heal stray hard newlines inside unbalanced (), {}, [], \left..\right, or right before math continuation
        val lines = text.split('\n')
        if (lines.size >= 2) {
            val joined = StringBuilder(text.length)
            var parenDepth = 0
            var braceDepth = 0
            var bracketDepth = 0
            var dollarOpen = false
            for (idx in lines.indices) {
                val cur = lines[idx]
                if (idx == 0) {
                    joined.append(cur)
                } else {
                    val prev = joined.toString().trimEnd()
                    val nextTrim = cur.trimStart()
                    val shouldJoin = shouldJoinMathBreak(
                        prev = prev,
                        next = nextTrim,
                        parenDepth = parenDepth,
                        braceDepth = braceDepth,
                        bracketDepth = bracketDepth,
                        dollarOpen = dollarOpen,
                    )
                    if (shouldJoin) {
                        val needsNoSpace = prev.endsWith("(") || prev.endsWith("{") ||
                            prev.endsWith("[") || prev.endsWith("^") || prev.endsWith("_") ||
                            prev.endsWith("\\") ||
                            (prev.length >= 1 && prev.last().isLetter() && nextTrim.startsWith("\\") &&
                                prev.takeLastWhile { it.isLetter() }.length <= 2)
                        if (needsNoSpace && prev.isNotEmpty() && !prev.last().isWhitespace()) {
                            // e.g. "(h" + "\nu \ll k_B T)" -> "(h\nu \ll k_B T)"
                            joined.append(nextTrim)
                        } else {
                            if (joined.isNotEmpty() && !joined.last().isWhitespace()) joined.append(' ')
                            joined.append(nextTrim)
                        }
                        healedBreaks++
                    } else {
                        joined.append('\n').append(cur)
                    }
                }
                // Update delimiter balances for current segment
                var i = 0
                while (i < cur.length) {
                    val ch = cur[i]
                    if (ch == '\\' && i + 1 < cur.length) {
                        i += 2
                        continue
                    }
                    when (ch) {
                        '(' -> parenDepth++
                        ')' -> if (parenDepth > 0) parenDepth--
                        '{' -> braceDepth++
                        '}' -> if (braceDepth > 0) braceDepth--
                        '[' -> bracketDepth++
                        ']' -> if (bracketDepth > 0) bracketDepth--
                        '$' -> dollarOpen = !dollarOpen
                    }
                    i++
                }
            }
            text = joined.toString()
        }

        // Collapse triple+ spaces inside a line while keeping newlines intact
        val collapsed = text.replace(Regex("""[ \t]{2,}"""), " ")
        if (collapsed != text) {
            healedSpaces++
            text = collapsed
        }

        return NormalizedAiText(text, healedBreaks, healedSpaces)
    }

    private fun shouldJoinMathBreak(
        prev: String,
        next: String,
        parenDepth: Int,
        braceDepth: Int,
        bracketDepth: Int,
        dollarOpen: Boolean,
    ): Boolean {
        if (prev.isEmpty() || next.isEmpty()) return false
        if (braceDepth > 0 || dollarOpen) return true
        // Unclosed paren where either side looks mathematical
        if (parenDepth > 0 && (next.contains('\\') || next.contains('^') || next.contains('_') ||
                next.startsWith(")") || prev.contains('\\') || prev.last() in "hckmnxyzab+-*/=")) {
            return true
        }
        if (bracketDepth > 0 && (next.contains('\\') || prev.contains('\\'))) return true

        val prevLast = prev.last()
        val prevWord = prev.takeLastWhile { it.isLetter() }.lowercase()
        val nextStartsMath = next.startsWith("\\") || next.first() in "=+-*/^_,;)]" ||
            next.startsWith("approx") || next.startsWith("ll") || next.startsWith("gg")
        // Broken mid-term like "At low frequencies (h" + "\nu \ll k_B T)"
        if (prevLast in "+-*/=^_(" || (prevWord.length == 1 && next.startsWith("\\"))) return true
        // Trailing colon/word should NOT pull a standalone display equation up
        if (prevLast == ':' || prevWord in ProseStopWords) return false
        if (nextStartsMath && (prev.contains('\\') || prev.contains('=') || prev.contains('^') || prev.contains('_'))) {
            // Avoid merging two separate display equations
            if (next.startsWith("$$") || next.startsWith("\\[")) return false
            return true
        }
        return false
    }

    /**
     * Decides whether an extracted formula deserves its own centered textbook display block
     * (`true`) or should stay flowing smoothly inline inside the paragraph (`false`).
     */
    fun isDisplayWorthyMath(rawFormula: String, wasExplicitDisplayDelim: Boolean = false): Boolean {
        if (wasExplicitDisplayDelim) return true
        val cleaned = stripMathDelimiters(rawFormula).trim()
        if (cleaned.isEmpty()) return false
        if (cleaned.contains('\n') || cleaned.contains("\\\\")) return true
        if (DisplayOnlyCmdRegex.containsMatchIn(cleaned)) return true
        val fracCount = Regex("""\\(frac|dfrac|cfrac)\b""").findAll(cleaned).count()
        if (fracCount >= 2) return true
        val visibleLen = cleaned
            .replace(AnyLatexCmdRegex, "x")
            .replace(Regex("""[{}\s]"""), "")
            .length
        return visibleLen >= 34 && cleaned.contains('=')
    }

    /**
     * Trims accidentally captured English prose words from the front/back of a raw equation
     * (e.g. "Using \nu = c/\lambda and" -> ("Using ", "\nu = c/\lambda", " and")).
     */
    fun trimProseFromFormula(rawFormula: String): Triple<String, String, String> {
        var body = stripMathDelimiters(rawFormula).trim()
        var lead = ""
        var trail = ""

        // Strip leading plain English words like "Using ", "where ", "and "
        val leadRegex = Regex("""^([A-Za-z][A-Za-z,;:]*\s+)+""")
        var m = leadRegex.find(body)
        if (m != null) {
            val prefix = m.value
            val words = prefix.trim().split(Regex("""\s+"""))
                .map { it.trim(',', ';', ':').lowercase() }
            if (words.all { it in ProseStopWords || (it.length >= 4 && !it.startsWith("\\")) }) {
                lead = prefix
                body = body.substring(prefix.length).trimStart()
            }
        }

        // Strip trailing prose words like " and", " where", ":"
        val trailRegex = Regex("""(\s+[A-Za-z]{2,})+:?\s*$""")
        m = trailRegex.find(body)
        if (m != null && !body.substring(0, m.range.first).endsWith("\\")) {
            val suffix = m.value
            val words = suffix.trim().trimEnd(':').split(Regex("""\s+""")).map { it.lowercase() }
            if (words.all { it in ProseStopWords }) {
                trail = suffix
                body = body.substring(0, m.range.first).trimEnd()
            }
        }

        return Triple(lead, body, trail)
    }

    /**
     * Repairs an existing list of document blocks:
     * 1. Normalizes invisible chars / broken spaces / split math lines in Paragraphs & Equations.
     * 2. Rejoins accidentally split `Paragraph("... (h")` + `Equation("\nu ...")` fragments.
     * 3. Strips prose leaks ("Using", "and") out of Equation blocks back into prose.
     * 4. Wraps short inline math as `$...$` and extracts true display formulas as centered blocks.
     */
    fun repairDocumentAiMath(
        blocks: List<DocBlock>,
        defaultVariant: EquationVariant = EquationVariant.TEXTBOOK_LATEX,
        validateLatex: (String) -> String? = { null },
    ): AiRepairResult {
        var joinedSplits = 0
        var healedSpaces = 0
        var proseLeaksFixed = 0
        var inlineWrapped = 0
        var displayExtracted = 0

        val pass1 = mutableListOf<DocBlock>()
        var i = 0
        while (i < blocks.size) {
            val cur = blocks[i]
            // Case A: Paragraph ending in unclosed `(h` / `(` followed immediately by Equation starting with math continuation
            if (cur is DocBlock.Paragraph && !cur.locked && i + 1 < blocks.size && blocks[i + 1] is DocBlock.Equation) {
                val nextEq = blocks[i + 1] as DocBlock.Equation
                val trimmedEnd = cur.text.trimEnd()
                val tailIsCut = trimmedEnd.endsWith("(h") || trimmedEnd.endsWith("(") ||
                    trimmedEnd.endsWith("\\") ||
                    (trimmedEnd.contains('(') && trimmedEnd.count { it == '(' } > trimmedEnd.count { it == ')' })
                if (tailIsCut && !isDisplayWorthyMath(nextEq.formula)) {
                    val (lead, cleanF, trail) = trimProseFromFormula(nextEq.formula)
                    val joinedFormula = if (trimmedEnd.endsWith("(h") && cleanF.startsWith("\\nu")) {
                        val base = trimmedEnd.dropLast(1)
                        "$base\$h$cleanF\$$trail"
                    } else {
                        "$trimmedEnd\$${lead}${cleanF}\$$trail"
                    }
                    // Also merge trailing Paragraph if it starts with `)` or `,`
                    var mergedText = joinedFormula
                    var skipExtra = 0
                    if (i + 2 < blocks.size && blocks[i + 2] is DocBlock.Paragraph) {
                        val after = blocks[i + 2] as DocBlock.Paragraph
                        if (after.text.trimStart().startsWith(")") || after.text.trimStart().startsWith(",")) {
                            mergedText += after.text.trimStart()
                            skipExtra = 1
                        }
                    }
                    val norm = normalizeAiMathText(mergedText)
                    healedSpaces += norm.healedSpaces
                    joinedSplits++
                    pass1.add(cur.copy(text = norm.text))
                    i += 2 + skipExtra
                    continue
                }

                // Case B: Already-broken AI import: Paragraph("... satisfy $") + Equation("k_i = ...") + Paragraph("$ for ...")
                val nextTail = if (i + 2 < blocks.size) blocks[i + 2] as? DocBlock.Paragraph else null
                val leftHasStrayDollar = trimmedEnd.endsWith("$")
                val rightHasStrayDollar = nextTail?.text?.trimStart()?.startsWith("$") == true
                if (leftHasStrayDollar && rightHasStrayDollar && nextTail != null) {
                    val leftClean = trimmedEnd.dropLast(1).trimEnd('$')
                    val rightClean = nextTail.text.trimStart().drop(1).trimStart('$')
                    val (_, cleanF, _) = trimProseFromFormula(nextEq.formula)
                    val innerF = cleanF.ifBlank { nextEq.formula.trim() }
                    val merged = "$leftClean \$$innerF\$ $rightClean".replace(Regex("""[ \t]{2,}"""), " ").trim()
                    joinedSplits++
                    pass1.add(cur.copy(text = merged, spans = emptyList()))
                    i += 3
                    continue
                }
                if (leftHasStrayDollar && !isDisplayWorthyMath(nextEq.formula)) {
                    val leftClean = trimmedEnd.dropLast(1).trimEnd('$')
                    val (_, cleanF, _) = trimProseFromFormula(nextEq.formula)
                    val merged = "$leftClean \$${cleanF.ifBlank { nextEq.formula.trim() }}\$"
                    joinedSplits++
                    pass1.add(cur.copy(text = merged, spans = emptyList()))
                    i += 2
                    continue
                }
            }

            if (cur is DocBlock.Equation) {
                val normF = normalizeAiMathText(cur.formula)
                healedSpaces += normF.healedSpaces
                joinedSplits += normF.healedBreaks
                val (lead, cleanF, trail) = trimProseFromFormula(normF.text)
                if (lead.isNotBlank() || trail.isNotBlank()) {
                    proseLeaksFixed++
                    if (lead.isNotBlank()) pass1.add(DocBlock.Paragraph(text = lead.trim()))
                    if (cleanF.isNotBlank()) pass1.add(cur.copy(formula = cleanF))
                    if (trail.isNotBlank()) pass1.add(DocBlock.Paragraph(text = trail.trim()))
                } else {
                    pass1.add(cur.copy(formula = cleanF.ifBlank { normF.text }))
                }
                i++
                continue
            }

            if (cur is DocBlock.Paragraph && !cur.locked && (cur.text.contains('\\') || cur.text.contains('$') || cur.text.contains('\u00A0'))) {
                val cleanedStray = cur.text.replace(Regex("""(\d)\$\$(\\?[a-zA-Z])"""), "$1$2")
                val norm = normalizeAiMathText(cleanedStray)
                healedSpaces += norm.healedSpaces
                joinedSplits += norm.healedBreaks
                val split = MathAutoDetector.splitEmbeddedLatexBlocks(norm.text)
                if (split.any { it.isMath }) {
                    val buf = StringBuilder()
                    fun flushBuf() {
                        val txt = buf.toString().trim('\n', '\r')
                        if (txt.isNotBlank()) pass1.add(cur.copy(text = txt, spans = emptyList()))
                        buf.clear()
                    }
                    for (part in split) {
                        if (!part.isMath) {
                            buf.append(part.text)
                        } else {
                            val wasExplicit = part.isExplicitDisplay || part.text.contains("\\begin{")
                            val keepInline = part.isExplicitInline && !wasExplicit
                            val (lead, cleanF, trail) = trimProseFromFormula(part.text)
                            if (lead.isNotBlank()) proseLeaksFixed++
                            if (trail.isNotBlank()) proseLeaksFixed++
                            val valid = validateLatex(cleanF) == null && cleanF.isNotBlank()
                            if (!valid) {
                                buf.append(part.text)
                            } else if (!keepInline && isDisplayWorthyMath(cleanF, wasExplicit)) {
                                if (lead.isNotBlank()) buf.append(lead)
                                flushBuf()
                                pass1.add(
                                    DocBlock.Equation(
                                        formula = cleanF,
                                        label = part.caption,
                                        boxStyle = EquationBoxStyle.NONE,
                                        align = EquationAlign.CENTER,
                                        variant = defaultVariant,
                                        autoWrap = true,
                                    )
                                )
                                displayExtracted++
                                if (trail.isNotBlank()) buf.append(trail)
                            } else {
                                buf.append(lead).append('$').append(cleanF).append('$').append(trail)
                                inlineWrapped++
                            }
                        }
                    }
                    flushBuf()
                } else {
                    pass1.add(cur.copy(text = norm.text))
                }
                i++
                continue
            }

            pass1.add(cur)
            i++
        }

        return AiRepairResult(
            blocks = pass1,
            joinedSplits = joinedSplits,
            healedSpaces = healedSpaces,
            proseLeaksFixed = proseLeaksFixed,
            inlineWrapped = inlineWrapped,
            displayExtracted = displayExtracted,
        )
    }

    /**
     * Checks whether a prose word should terminate an unwrapped LaTeX run.
     */
    fun isProseWord(word: String): Boolean = word.lowercase() in ProseStopWords
}
