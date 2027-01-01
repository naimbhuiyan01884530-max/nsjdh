package com.example.ui.editor

/**
 * Offline textbook-grade LaTeX AST & parser engine.
 * Supports:
 * - Fractions: \frac, \dfrac, \tfrac, \cfrac, \binom, \dbinom, \tbinom
 * - Delimiters: \left...\right ((), [], {}, ||, \|, \langle, \rangle, \lfloor, \rfloor, \lceil, \rceil, .)
 * - Styles: \mathbf, \boldsymbol, \bm, \mathrm, \text, \operatorname, \mathit, \mathbb, \mathcal, \color
 * - Accents & decorations: \vec, \hat, \widehat, \bar, \overline, \underline, \tilde, \widetilde,
 *   \dot, \ddot, \dddot, \acute, \grave, \check, \breve, \boxed, \cancel
 * - Big operators: \int, \iint, \iiint, \iiiint, \oint, \sum, \prod, \coprod, \bigcup, \bigcap,
 *   \bigoplus, \bigotimes, \lim, \limsup, \liminf, \sup, \inf, \max, \min (\limits/\nolimits)
 * - Roots: \sqrt{x}, \sqrt[n]{x}
 * - Environments: matrix, pmatrix, bmatrix, Bmatrix, vmatrix, Vmatrix, smallmatrix,
 *   cases, aligned, align, align*, gather, gather*, split, array (+ shorthand \mat{a,b;c,d})
 * - Full Greek alphabet, physics/calc operators, relations, arrows, set/logic symbols, spacing commands
 * - Mixed Bengali + English + math text without breaking conjuncts
 * - Resilient error-tolerant parsing (never throws or crashes on partial input)
 */
enum class MathFontStyle {
    MATH_DEFAULT, // italic single latin letters, upright digits/symbols/operators
    UPRIGHT,      // \mathrm, \text, \operatorname
    BOLD,         // \mathbf, \boldsymbol, \bm
    ITALIC,       // \mathit
    BLACKBOARD,   // \mathbb
    SCRIPT,       // \mathcal
}

enum class MathAccentKind {
    VEC, HAT, BAR, OVERLINE, UNDERLINE, TILDE, DOT, DDOT, DDDOT, CHECK, BREVE, BOXED, CANCEL
}

enum class MatrixBracket {
    NONE, PAREN, BRACKET, BRACE, VBAR, DOUBLE_VBAR
}

sealed class MathNode {
    data class Row(val items: List<MathNode>) : MathNode()
    data class TextRun(val text: String, val isOperator: Boolean = false, val isWrapCandidate: Boolean = false) : MathNode()
    data class Space(val emFactor: Float) : MathNode()
    data class Styled(val inner: MathNode, val fontStyle: MathFontStyle, val colorArgb: Int? = null) : MathNode()
    data class Fraction(val num: MathNode, val den: MathNode, val showRule: Boolean = true, val scaleFactor: Float = 0.84f) : MathNode()
    data class Script(val base: MathNode, val sub: MathNode?, val sup: MathNode?) : MathNode()
    data class BigOp(
        val symbol: String,
        val lower: MathNode?,
        val upper: MathNode?,
        val isIntegral: Boolean = false,
        val stackLimits: Boolean = !isIntegral,
    ) : MathNode()
    data class LimitOp(val text: String, val condition: MathNode?) : MathNode()
    data class Root(val radicand: MathNode, val index: MathNode?) : MathNode()
    data class Delimited(val leftDelim: String, val rightDelim: String, val inner: MathNode) : MathNode()
    data class Accent(val kind: MathAccentKind, val inner: MathNode) : MathNode()
    data class Matrix(
        val rows: List<List<MathNode>>,
        val bracket: MatrixBracket = MatrixBracket.BRACKET,
        val isCases: Boolean = false,
        val isAligned: Boolean = false,
        val isCompact: Boolean = false,
    ) : MathNode()
    data class XArrow(val isRight: Boolean, val over: MathNode?, val under: MathNode?) : MathNode()
}

private val LatexGreekAndSymbols: Map<String, String> = mapOf(
    // Lowercase Greek
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
    "epsilon" to "ϵ", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
    "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
    "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
    "omicron" to "ο", "pi" to "π", "varpi" to "ϖ", "rho" to "ρ",
    "varrho" to "ϱ", "sigma" to "σ", "varsigma" to "ς", "tau" to "τ",
    "upsilon" to "υ", "phi" to "ϕ", "varphi" to "φ", "chi" to "χ",
    "psi" to "ψ", "omega" to "ω",
    // Uppercase Greek
    "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
    "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
    "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
    // Arithmetic & Calculus
    "pm" to "±", "mp" to "∓", "times" to "×", "div" to "÷", "cdot" to "·",
    "ast" to "∗", "star" to "⋆", "circ" to "∘", "bullet" to "•",
    "oplus" to "⊕", "ominus" to "⊖", "otimes" to "⊗", "oslash" to "⊘", "odot" to "⊙",
    "partial" to "∂", "nabla" to "∇", "infty" to "∞", "hbar" to "ℏ", "ell" to "ℓ",
    "aleph" to "ℵ", "beth" to "ℶ", "wp" to "℘", "Re" to "ℜ", "Im" to "ℑ",
    "prime" to "′", "backslash" to "\\",
    // Relations
    "neq" to "≠", "ne" to "≠", "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
    "ll" to "≪", "gg" to "≫", "approx" to "≈", "simeq" to "≃", "cong" to "≅",
    "equiv" to "≡", "sim" to "∼", "propto" to "∝", "doteq" to "≐", "asymp" to "≍",
    "prec" to "≺", "succ" to "≻", "preceq" to "⪯", "succeq" to "⪰",
    "perp" to "⊥", "parallel" to "∥", "mid" to "∣", "nmid" to "∤",
    "vdash" to "⊢", "models" to "⊨", "vDash" to "⊨",
    // Sets & Logic
    "in" to "∈", "notin" to "∉", "ni" to "∋", "subset" to "⊂", "supset" to "⊃",
    "subseteq" to "⊆", "supseteq" to "⊇", "subsetneq" to "⊊", "supsetneq" to "⊋",
    "cup" to "∪", "cap" to "∩", "setminus" to "∖", "emptyset" to "∅", "varnothing" to "∅",
    "forall" to "∀", "exists" to "∃", "nexists" to "∄",
    "neg" to "¬", "lnot" to "¬", "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨",
    "therefore" to "∴", "because" to "∵",
    // Arrows
    "to" to "→", "rightarrow" to "→", "leftarrow" to "←", "gets" to "←",
    "leftrightarrow" to "↔", "Rightarrow" to "⇒", "implies" to "⇒",
    "Leftarrow" to "⇐", "Leftrightarrow" to "⇔", "iff" to "⇔",
    "mapsto" to "↦", "longmapsto" to "⟼", "longrightarrow" to "⟶", "longleftarrow" to "⟵",
    "uparrow" to "↑", "downarrow" to "↓", "updownarrow" to "↕",
    "Uparrow" to "⇑", "Downarrow" to "⇓", "nearrow" to "↗", "searrow" to "↘",
    "nwarrow" to "↖", "swarrow" to "↙", "rightharpoonup" to "⇀",
    // Geometry & Misc
    "angle" to "∠", "measuredangle" to "∡", "triangle" to "△", "square" to "□",
    "Diamond" to "◇", "deg" to "°", "degree" to "°", "checkmark" to "✓",
    "dots" to "…", "ldots" to "…", "cdots" to "⋯", "vdots" to "⋮", "ddots" to "⋱",
    "langle" to "⟨", "rangle" to "⟩", "lfloor" to "⌊", "rfloor" to "⌋",
    "lceil" to "⌈", "rceil" to "⌉", "vert" to "|", "Vert" to "‖",
    "lbrace" to "{", "rbrace" to "}", "pounds" to "£", "euro" to "€",
    "dag" to "†", "ddag" to "‡", "S" to "§", "P" to "¶",
)

private val LatexOperatorNames: Set<String> = setOf(
    "sin", "cos", "tan", "cot", "sec", "csc",
    "arcsin", "arccos", "arctan", "arccot",
    "sinh", "cosh", "tanh", "coth", "sech", "csch",
    "log", "ln", "lg", "exp", "det", "dim", "ker", "hom",
    "arg", "gcd", "lcm", "mod", "rank", "tr", "span", "diag",
    "curl", "grad", "sgn", "erf", "Pr", "cov", "var", "Var", "Cov",
)

private val WrapOperatorChars: Set<Char> = setOf('=', '+', '−', '-', '≈', '≠', '≤', '≥', '⇒', '⇔', '→', '≡', '∝')

private val BlackboardMap: Map<Char, String> = mapOf(
    'R' to "ℝ", 'N' to "ℕ", 'Z' to "ℤ", 'Q' to "ℚ", 'C' to "ℂ",
    'E' to "𝔼", 'P' to "ℙ", 'H' to "ℍ", 'F' to "𝔽", 'I' to "𝕀",
    'K' to "𝕂", 'S' to "𝕊", 'T' to "𝕋", '1' to "𝟙",
)

private val NamedColors: Map<String, Int> = mapOf(
    "red" to 0xFFC62828.toInt(),
    "blue" to 0xFF1565C0.toInt(),
    "green" to 0xFF2E7D32.toInt(),
    "orange" to 0xFFEF6C00.toInt(),
    "purple" to 0xFF6A1B9A.toInt(),
    "teal" to 0xFF00695C.toInt(),
    "gray" to 0xFF616161.toInt(),
    "grey" to 0xFF616161.toInt(),
    "black" to 0xFF1F242D.toInt(),
    "navy" to 0xFF1A3A6E.toInt(),
    "maroon" to 0xFF7B1F2E.toInt(),
    "brown" to 0xFF5D4037.toInt(),
    "cyan" to 0xFF00838F.toInt(),
    "magenta" to 0xFFAD1457.toInt(),
)

/**
 * Normalizes outer `$...$`, `$$...$$`, `\[...\]`, `\(...\)` wrappers before parsing.
 */
fun stripMathDelimiters(raw: String): String {
    var s = raw.trim()
    if (s.startsWith("$$") && s.endsWith("$$") && s.length >= 4) {
        s = s.substring(2, s.length - 2).trim()
    } else if (s.startsWith("\\[") && s.endsWith("\\]") && s.length >= 4) {
        s = s.substring(2, s.length - 2).trim()
    } else if (s.startsWith("\\(") && s.endsWith("\\)") && s.length >= 4) {
        s = s.substring(2, s.length - 2).trim()
    } else if (s.startsWith("$") && s.endsWith("$") && s.length >= 2 && s.count { it == '$' } == 2) {
        s = s.substring(1, s.length - 1).trim()
    }
    return s
}

/**
 * Lightweight syntax checker for the Math Studio dialog.
 * Returns a short human-readable hint if unbalanced braces, delimiters, or environments are detected.
 */
fun validateLatexSyntax(raw: String): String? {
    val s = stripMathDelimiters(raw)
    if (s.isBlank()) return null
    var braceDepth = 0
    var leftCount = 0
    var rightCount = 0
    val envStack = ArrayDeque<String>()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '\\') {
            if (i + 1 < s.length) {
                val next = s[i + 1]
                if (!next.isLetter()) {
                    i += 2
                    continue
                }
                val start = i + 1
                var end = start
                while (end < s.length && s[end].isLetter()) end++
                val cmd = s.substring(start, end)
                when (cmd) {
                    "left" -> leftCount++
                    "right" -> {
                        rightCount++
                        if (rightCount > leftCount) return "Extra \\right without matching \\left"
                    }
                    "begin" -> {
                        var j = end
                        while (j < s.length && s[j] == ' ') j++
                        if (j < s.length && s[j] == '{') {
                            val close = s.indexOf('}', j + 1)
                            if (close > j) {
                                envStack.addLast(s.substring(j + 1, close).trim())
                                end = close + 1
                            }
                        }
                    }
                    "end" -> {
                        var j = end
                        while (j < s.length && s[j] == ' ') j++
                        if (j < s.length && s[j] == '{') {
                            val close = s.indexOf('}', j + 1)
                            if (close > j) {
                                val name = s.substring(j + 1, close).trim()
                                if (envStack.isEmpty() || envStack.removeLast() != name) {
                                    return "Mismatched \\end{$name}"
                                }
                                end = close + 1
                            }
                        }
                    }
                }
                i = end
                continue
            }
        } else if (c == '{') {
            braceDepth++
        } else if (c == '}') {
            braceDepth--
            if (braceDepth < 0) return "Extra '}' closing brace"
        }
        i++
    }
    if (braceDepth > 0) return "Missing $braceDepth closing '}'"
    if (leftCount > rightCount) return "Missing \\right for \\left"
    if (envStack.isNotEmpty()) return "Missing \\end{${envStack.last()}}"
    return null
}

/**
 * Converts LaTeX math into readable Unicode plain text (for Copy Unicode / SMS / Notes).
 */
fun latexToUnicodePlain(raw: String): String {
    val ast = MathParser(stripMathDelimiters(raw)).parse()
    val sb = StringBuilder()
    fun emit(node: MathNode) {
        when (node) {
            is MathNode.Row -> node.items.forEach(::emit)
            is MathNode.TextRun -> sb.append(node.text)
            is MathNode.Space -> if (node.emFactor >= 0.15f) sb.append(' ')
            is MathNode.Styled -> {
                if (node.fontStyle == MathFontStyle.BLACKBOARD && node.inner is MathNode.TextRun) {
                    node.inner.text.forEach { ch -> sb.append(BlackboardMap[ch] ?: ch) }
                } else emit(node.inner)
            }
            is MathNode.Fraction -> {
                if (!node.showRule) {
                    sb.append("C("); emit(node.num); sb.append(", "); emit(node.den); sb.append(')')
                } else {
                    sb.append('('); emit(node.num); sb.append(")/("); emit(node.den); sb.append(')')
                }
            }
            is MathNode.Script -> {
                emit(node.base)
                node.sub?.let { sb.append('_'); val t = StringBuilder(); sb.append('{'); emit(it); sb.append('}'); t.clear() }
                node.sup?.let { sb.append('^'); emitWrappedSimple(it, sb, ::emit) }
            }
            is MathNode.BigOp -> {
                sb.append(node.symbol)
                node.lower?.let { sb.append('('); emit(it); sb.append(')') }
                node.upper?.let { sb.append("→("); emit(it); sb.append(')') }
                sb.append(' ')
            }
            is MathNode.LimitOp -> {
                sb.append(node.text)
                node.condition?.let { sb.append('['); emit(it); sb.append(']') }
                sb.append(' ')
            }
            is MathNode.Root -> {
                if (node.index != null) { sb.append('('); emit(node.index); sb.append(")√(") }
                else sb.append("√(")
                emit(node.radicand); sb.append(')')
            }
            is MathNode.Delimited -> {
                sb.append(node.leftDelim); emit(node.inner); sb.append(node.rightDelim)
            }
            is MathNode.Accent -> {
                emit(node.inner)
                when (node.kind) {
                    MathAccentKind.VEC -> sb.append('\u20D7')
                    MathAccentKind.HAT -> sb.append('\u0302')
                    MathAccentKind.BAR, MathAccentKind.OVERLINE -> sb.append('\u0304')
                    MathAccentKind.TILDE -> sb.append('\u0303')
                    MathAccentKind.DOT -> sb.append('\u0307')
                    MathAccentKind.DDOT -> sb.append('\u0308')
                    else -> Unit
                }
            }
            is MathNode.Matrix -> {
                sb.append(if (node.bracket == MatrixBracket.PAREN) "(" else "[")
                node.rows.forEachIndexed { rIdx, row ->
                    if (rIdx > 0) sb.append("; ")
                    row.forEachIndexed { cIdx, cell ->
                        if (cIdx > 0) sb.append(", ")
                        emit(cell)
                    }
                }
                sb.append(if (node.bracket == MatrixBracket.PAREN) ")" else "]")
            }
            is MathNode.XArrow -> sb.append(if (node.isRight) " → " else " ← ")
        }
    }
    emit(ast)
    return sb.toString().replace(Regex("\\s+"), " ").trim()
}

private fun emitWrappedSimple(node: MathNode, sb: StringBuilder, emit: (MathNode) -> Unit) {
    val isSingle = node is MathNode.TextRun && node.text.length == 1
    if (isSingle) emit(node) else { sb.append('('); emit(node); sb.append(')') }
}

private val mathAstCache = java.util.concurrent.ConcurrentHashMap<String, MathNode>()

fun clearMathAstCache() {
    mathAstCache.clear()
}

fun parseMathCached(raw: String): MathNode {
    val clean = if (raw.length > 2400) raw.take(2400) else raw
    mathAstCache[clean]?.let { return it }
    if (mathAstCache.size > 360) mathAstCache.clear()
    val parsed = runCatching { MathParser(clean).parse() }.getOrElse { MathNode.TextRun(clean) }
    mathAstCache[clean] = parsed
    return parsed
}

class MathParser(private val input: String, private val depth: Int = 0) {
    private var pos = 0

    fun parse(): MathNode {
        if (depth > 14 || input.length > 2400) return MathNode.TextRun(input.take(240))
        return parseRow(stopAtCloseBrace = false, stopAtRight = false)
    }

    private fun parseRow(
        stopAtCloseBrace: Boolean,
        stopAtRight: Boolean,
        stopAtDoubleBackslash: Boolean = false,
        stopAtAmpersand: Boolean = false,
    ): MathNode {
        val items = mutableListOf<MathNode>()
        var guard = 0
        val maxIter = (input.length * 2 + 64).coerceAtMost(6000)
        while (pos < input.length && guard++ < maxIter) {
            val ch = input[pos]
            if (stopAtCloseBrace && ch == '}') {
                pos++
                break
            }
            if (ch == '}') {
                if (stopAtRight || stopAtDoubleBackslash || stopAtAmpersand) break
                pos++
                continue
            }
            if (stopAtAmpersand && ch == '&') {
                break
            }
            if (stopAtDoubleBackslash && input.startsWith("\\\\", pos)) {
                break
            }
            if (stopAtRight && input.startsWith("\\right", pos)) {
                val after = pos + 6
                if (after >= input.length || !input[after].isLetter()) break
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
            if (ch == '\'') {
                // Prime notation f'(x) -> superscript ′
                var count = 0
                while (pos < input.length && input[pos] == '\'') { count++; pos++ }
                val base = if (items.isNotEmpty()) items.removeAt(items.lastIndex) else MathNode.TextRun("")
                val primes = "′".repeat(count.coerceAtMost(4))
                items.add(MathNode.Script(base, null, MathNode.TextRun(primes, isOperator = true)))
                continue
            }
            if (ch == '~') {
                pos++
                items.add(MathNode.Space(0.28f))
                continue
            }
            if (ch == ' ') {
                pos++
                // Collapse multiple spaces into one compact math space
                while (pos < input.length && input[pos] == ' ') pos++
                items.add(MathNode.Space(0.22f))
                continue
            }
            if (ch == '\\' && input.startsWith("\\\\", pos)) {
                // Inline newline break when encountered outside matrix/cases
                pos += 2
                items.add(MathNode.TextRun("\n"))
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
            return parseRow(stopAtCloseBrace = true, stopAtRight = false)
        }
        if (ch == '\\') return parseCommand()
        if (ch == '∑' || ch == '∏' || ch == '∫' || ch == '∬' || ch == '∭' || ch == '∮') {
            pos++
            val isInt = ch == '∫' || ch == '∬' || ch == '∭' || ch == '∮'
            return parseBigOpWithLimits(ch.toString(), isIntegral = isInt)
        }
        if (ch == '√') {
            pos++
            skipSpaces()
            val rad = if (pos < input.length && (input[pos] == '{' || input[pos] == '(')) {
                if (input[pos] == '{') parseBracedGroup() else parseParenGroup()
            } else parseSingleCharOrNumber()
            return MathNode.Root(rad, null)
        }
        if (ch in WrapOperatorChars) {
            pos++
            val disp = if (ch == '-') "−" else ch.toString()
            return MathNode.TextRun(disp, isOperator = true, isWrapCandidate = true)
        }
        if (ch == ',' || ch == ';' || ch == ':' || ch == '(' || ch == ')' || ch == '[' || ch == ']' || ch == '|') {
            pos++
            return MathNode.TextRun(ch.toString(), isOperator = true)
        }
        // Accumulate plain text run (letters/digits/Bengali) until a special token
        val start = pos
        while (pos < input.length) {
            val c = input[pos]
            if (c == '\\' || c == '{' || c == '}' || c == '^' || c == '_' || c == ' ' || c == '~' ||
                c == '\'' || c == '∑' || c == '∏' || c == '∫' || c == '∬' || c == '∭' || c == '∮' ||
                c == '√' || c == '&' || c in WrapOperatorChars || c == ',' || c == ';' ||
                c == ':' || c == '(' || c == ')' || c == '[' || c == ']' || c == '|'
            ) break
            pos++
        }
        return MathNode.TextRun(input.substring(start, pos))
    }

    private fun parseCommand(): MathNode {
        pos++ // skip '\'
        if (pos >= input.length) return MathNode.TextRun("")
        val first = input[pos]
        if (!first.isLetter()) {
            pos++
            return when (first) {
                ',' -> MathNode.Space(0.18f)
                ':' -> MathNode.Space(0.24f)
                ';' -> MathNode.Space(0.32f)
                '!' -> MathNode.Space(-0.08f)
                ' ' -> MathNode.Space(0.28f)
                '{' -> MathNode.TextRun("{", isOperator = true)
                '}' -> MathNode.TextRun("}", isOperator = true)
                '|' -> MathNode.TextRun("‖", isOperator = true)
                '\\' -> MathNode.TextRun("\n")
                else -> MathNode.TextRun(first.toString(), isOperator = true)
            }
        }
        val cmdStart = pos
        while (pos < input.length && input[pos].isLetter()) pos++
        val cmd = input.substring(cmdStart, pos)
        // Consume optional trailing '*' (e.g. \operatorname*, \begin{align*})
        if (pos < input.length && input[pos] == '*') pos++

        return when (cmd) {
            // Spacing
            "quad" -> MathNode.Space(0.9f)
            "qquad" -> MathNode.Space(1.8f)
            "enspace" -> MathNode.Space(0.5f)
            "thinspace" -> MathNode.Space(0.18f)

            // Sizing modifiers ignored (handled natively by stretchy \left/\right)
            "big", "Big", "bigg", "Bigg", "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr", "displaystyle", "textstyle", "scriptstyle" ->
                MathNode.Space(0f)

            // Stretchy delimiters
            "left" -> {
                val leftD = readDelimiterToken()
                val inner = parseRow(stopAtCloseBrace = false, stopAtRight = true)
                val rightD = if (input.startsWith("\\right", pos)) {
                    pos += 6
                    readDelimiterToken()
                } else ""
                MathNode.Delimited(leftD, rightD, inner)
            }
            "right" -> {
                readDelimiterToken()
                MathNode.Space(0f)
            }

            // Fractions & binomials
            "frac", "dfrac", "cfrac" -> {
                val num = parseBracedOrAtom()
                val den = parseBracedOrAtom()
                MathNode.Fraction(num, den, showRule = true, scaleFactor = 0.86f)
            }
            "tfrac" -> {
                val num = parseBracedOrAtom()
                val den = parseBracedOrAtom()
                MathNode.Fraction(num, den, showRule = true, scaleFactor = 0.72f)
            }
            "binom", "dbinom", "tbinom" -> {
                val num = parseBracedOrAtom()
                val den = parseBracedOrAtom()
                MathNode.Delimited("(", ")", MathNode.Fraction(num, den, showRule = false, scaleFactor = 0.84f))
            }

            // Font styles
            "mathbf", "boldsymbol", "bm" -> MathNode.Styled(parseBracedOrAtom(), MathFontStyle.BOLD)
            "mathrm", "text", "textrm", "operatorname", "mbox" -> parseRawTextStyled(MathFontStyle.UPRIGHT)
            "mathit" -> MathNode.Styled(parseBracedOrAtom(), MathFontStyle.ITALIC)
            "mathbb" -> MathNode.Styled(parseBracedOrAtom(), MathFontStyle.BLACKBOARD)
            "mathcal", "mathscr" -> MathNode.Styled(parseBracedOrAtom(), MathFontStyle.SCRIPT)
            "color", "textcolor" -> {
                val colorName = readRawBraced().trim()
                val argb = parseColorSpec(colorName)
                MathNode.Styled(parseBracedOrAtom(), MathFontStyle.MATH_DEFAULT, colorArgb = argb)
            }

            // Accents & decorations
            "vec" -> MathNode.Accent(MathAccentKind.VEC, parseBracedOrAtom())
            "hat", "widehat" -> MathNode.Accent(MathAccentKind.HAT, parseBracedOrAtom())
            "bar" -> MathNode.Accent(MathAccentKind.BAR, parseBracedOrAtom())
            "overline" -> MathNode.Accent(MathAccentKind.OVERLINE, parseBracedOrAtom())
            "underline" -> MathNode.Accent(MathAccentKind.UNDERLINE, parseBracedOrAtom())
            "tilde", "widetilde" -> MathNode.Accent(MathAccentKind.TILDE, parseBracedOrAtom())
            "dot" -> MathNode.Accent(MathAccentKind.DOT, parseBracedOrAtom())
            "ddot" -> MathNode.Accent(MathAccentKind.DDOT, parseBracedOrAtom())
            "dddot" -> MathNode.Accent(MathAccentKind.DDDOT, parseBracedOrAtom())
            "check" -> MathNode.Accent(MathAccentKind.CHECK, parseBracedOrAtom())
            "breve" -> MathNode.Accent(MathAccentKind.BREVE, parseBracedOrAtom())
            "boxed" -> MathNode.Accent(MathAccentKind.BOXED, parseBracedOrAtom())
            "cancel" -> MathNode.Accent(MathAccentKind.CANCEL, parseBracedOrAtom())

            // Extensible arrows
            "xrightarrow" -> {
                val under = parseOptionalBracket()
                val over = parseBracedOrAtom()
                MathNode.XArrow(isRight = true, over = over, under = under)
            }
            "xleftarrow" -> {
                val under = parseOptionalBracket()
                val over = parseBracedOrAtom()
                MathNode.XArrow(isRight = false, over = over, under = under)
            }

            // Big operators & integrals
            "sum" -> parseBigOpWithLimits("∑", isIntegral = false)
            "prod" -> parseBigOpWithLimits("∏", isIntegral = false)
            "coprod" -> parseBigOpWithLimits("∐", isIntegral = false)
            "bigcup" -> parseBigOpWithLimits("⋃", isIntegral = false)
            "bigcap" -> parseBigOpWithLimits("⋂", isIntegral = false)
            "bigoplus" -> parseBigOpWithLimits("⨁", isIntegral = false)
            "bigotimes" -> parseBigOpWithLimits("⨂", isIntegral = false)
            "int" -> parseBigOpWithLimits("∫", isIntegral = true)
            "iint" -> parseBigOpWithLimits("∬", isIntegral = true)
            "iiint" -> parseBigOpWithLimits("∭", isIntegral = true)
            "iiiint" -> parseBigOpWithLimits("⨌", isIntegral = true)
            "oint" -> parseBigOpWithLimits("∮", isIntegral = true)
            "oiint" -> parseBigOpWithLimits("∯", isIntegral = true)

            // Limits & named operators
            "lim" -> parseLimitOp("lim")
            "limsup" -> parseLimitOp("lim sup")
            "liminf" -> parseLimitOp("lim inf")
            "sup" -> parseLimitOp("sup")
            "inf" -> parseLimitOp("inf")
            "max" -> parseLimitOp("max")
            "min" -> parseLimitOp("min")
            "argmax" -> parseLimitOp("arg max")
            "argmin" -> parseLimitOp("arg min")

            // Roots
            "sqrt" -> {
                val idxNode = parseOptionalBracket()
                val rad = parseBracedOrAtom()
                MathNode.Root(rad, idxNode)
            }

            // Environments \begin{...}...\end{...}
            "begin" -> parseEnvironment()
            "end" -> {
                // Skip stray \end{...}
                readRawBraced()
                MathNode.Space(0f)
            }

            // Legacy shorthand matrix \mat{a,b;c,d}
            "mat" -> {
                val raw = readRawBraced()
                val rowStrings = raw.split(';').map { it.trim() }.filter { it.isNotEmpty() }
                val rows = rowStrings.map { r -> r.split(',').map { c -> MathParser(c.trim()).parse() } }
                if (rows.isEmpty()) MathNode.TextRun("[ ]") else MathNode.Matrix(rows, MatrixBracket.BRACKET)
            }

            else -> {
                if (cmd in LatexOperatorNames) {
                    MathNode.Styled(MathNode.TextRun(cmd, isOperator = true), MathFontStyle.UPRIGHT)
                } else {
                    val mapped = LatexGreekAndSymbols[cmd]
                    if (mapped != null) {
                        val isWrap = mapped.length == 1 && mapped[0] in WrapOperatorChars
                        MathNode.TextRun(mapped, isOperator = true, isWrapCandidate = isWrap)
                    } else {
                        MathNode.TextRun(cmd)
                    }
                }
            }
        }
    }

    private fun parseRawTextStyled(style: MathFontStyle): MathNode {
        skipSpaces()
        return if (pos < input.length && input[pos] == '{') {
            val raw = readRawBraced()
            MathNode.Styled(MathNode.TextRun(raw, isOperator = true), style)
        } else {
            MathNode.Styled(parseScriptArg(), style)
        }
    }

    private fun parseEnvironment(): MathNode {
        val envName = readRawBraced().trim()
        val endTag = "\\end{$envName}"
        val bodyStart = pos
        // Find matching \end{envName} respecting nested \begin{envName}
        var depth = 1
        var scan = pos
        var bodyEnd = input.length
        while (scan < input.length) {
            if (input.startsWith("\\begin{$envName}", scan)) {
                depth++
                scan += 8 + envName.length
                continue
            }
            if (input.startsWith(endTag, scan)) {
                depth--
                if (depth == 0) {
                    bodyEnd = scan
                    pos = scan + endTag.length
                    break
                }
                scan += endTag.length
                continue
            }
            scan++
        }
        if (depth > 0) pos = input.length
        var body = input.substring(bodyStart, bodyEnd).trim()
        // Drop optional column spec for \begin{array}{cc}
        if (envName == "array" && body.startsWith("{")) {
            val close = body.indexOf('}')
            if (close > 0) body = body.substring(close + 1).trim()
        }
        val rawRows = splitTopLevelRows(body)
        val parsedRows = rawRows.take(24).map { r ->
            splitTopLevelCols(r).take(16).map { c -> MathParser(c.trim(), depth + 1).parse() }
        }.filter { it.isNotEmpty() }

        if (parsedRows.isEmpty()) return MathNode.TextRun("")

        return when (envName) {
            "matrix" -> MathNode.Matrix(parsedRows, MatrixBracket.NONE)
            "smallmatrix" -> MathNode.Matrix(parsedRows, MatrixBracket.NONE, isCompact = true)
            "pmatrix" -> MathNode.Matrix(parsedRows, MatrixBracket.PAREN)
            "bmatrix" -> MathNode.Matrix(parsedRows, MatrixBracket.BRACKET)
            "Bmatrix" -> MathNode.Matrix(parsedRows, MatrixBracket.BRACE)
            "vmatrix" -> MathNode.Matrix(parsedRows, MatrixBracket.VBAR)
            "Vmatrix" -> MathNode.Matrix(parsedRows, MatrixBracket.DOUBLE_VBAR)
            "cases" -> MathNode.Matrix(parsedRows, MatrixBracket.BRACE, isCases = true)
            "aligned", "align", "align*", "split", "eqnarray", "gather", "gather*", "array" ->
                MathNode.Matrix(parsedRows, MatrixBracket.NONE, isAligned = envName != "gather" && envName != "gather*")
            else -> MathNode.Matrix(parsedRows, MatrixBracket.NONE, isAligned = true)
        }
    }

    private fun splitTopLevelRows(src: String): List<String> {
        val rows = mutableListOf<String>()
        var depthBrace = 0
        var envDepth = 0
        var start = 0
        var i = 0
        while (i < src.length) {
            when {
                src.startsWith("\\begin{", i) -> { envDepth++; i += 7; continue }
                src.startsWith("\\end{", i) -> { if (envDepth > 0) envDepth--; i += 5; continue }
                src[i] == '{' -> depthBrace++
                src[i] == '}' -> if (depthBrace > 0) depthBrace--
                depthBrace == 0 && envDepth == 0 && src.startsWith("\\\\", i) -> {
                    rows.add(src.substring(start, i))
                    i += 2
                    // Skip optional [4pt] spacing after \\
                    if (i < src.length && src[i] == '[') {
                        val close = src.indexOf(']', i + 1)
                        if (close > i) i = close + 1
                    }
                    start = i
                    continue
                }
            }
            i++
        }
        rows.add(src.substring(start))
        return rows.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun splitTopLevelCols(row: String): List<String> {
        val cols = mutableListOf<String>()
        var depthBrace = 0
        var envDepth = 0
        var start = 0
        var i = 0
        while (i < row.length) {
            when {
                row.startsWith("\\begin{", i) -> { envDepth++; i += 7; continue }
                row.startsWith("\\end{", i) -> { if (envDepth > 0) envDepth--; i += 5; continue }
                row[i] == '{' -> depthBrace++
                row[i] == '}' -> if (depthBrace > 0) depthBrace--
                depthBrace == 0 && envDepth == 0 && row[i] == '&' -> {
                    cols.add(row.substring(start, i))
                    start = i + 1
                }
            }
            i++
        }
        cols.add(row.substring(start))
        return cols
    }

    private fun readDelimiterToken(): String {
        skipSpaces()
        if (pos >= input.length) return ""
        val ch = input[pos]
        if (ch == '.') { pos++; return "" }
        if (ch == '\\') {
            pos++
            if (pos >= input.length) return ""
            val next = input[pos]
            if (!next.isLetter()) {
                pos++
                return when (next) {
                    '{' -> "{"
                    '}' -> "}"
                    '|' -> "‖"
                    else -> next.toString()
                }
            }
            val s = pos
            while (pos < input.length && input[pos].isLetter()) pos++
            val name = input.substring(s, pos)
            return when (name) {
                "langle" -> "⟨"
                "rangle" -> "⟩"
                "lfloor" -> "⌊"
                "rfloor" -> "⌋"
                "lceil" -> "⌈"
                "rceil" -> "⌉"
                "lbrace" -> "{"
                "rbrace" -> "}"
                "vert" -> "|"
                "Vert" -> "‖"
                "backslash" -> "\\"
                else -> LatexGreekAndSymbols[name] ?: ""
            }
        }
        pos++
        return ch.toString()
    }

    private fun parseLimitOp(label: String): MathNode {
        skipSpaces()
        var cond: MathNode? = null
        if (pos < input.length && input[pos] == '_') {
            pos++
            cond = parseScriptArg()
        }
        return MathNode.LimitOp(label, cond)
    }

    private fun parseBigOpWithLimits(symbol: String, isIntegral: Boolean): MathNode {
        var lower: MathNode? = null
        var upper: MathNode? = null
        var stackLimits = !isIntegral
        skipSpaces()
        while (pos < input.length) {
            when {
                input.startsWith("\\limits", pos) -> {
                    stackLimits = true; pos += 7; skipSpaces()
                }
                input.startsWith("\\nolimits", pos) -> {
                    stackLimits = false; pos += 9; skipSpaces()
                }
                input[pos] == '_' || input[pos] == '^' -> {
                    val isSup = input[pos] == '^'
                    pos++
                    val arg = parseScriptArg()
                    if (isSup) upper = arg else lower = arg
                    skipSpaces()
                }
                else -> break
            }
        }
        return MathNode.BigOp(symbol, lower, upper, isIntegral = isIntegral, stackLimits = stackLimits)
    }

    private fun parseOptionalBracket(): MathNode? {
        skipSpaces()
        if (pos < input.length && input[pos] == '[') {
            pos++
            val s = pos
            var depth = 1
            while (pos < input.length && depth > 0) {
                if (input[pos] == '[') depth++ else if (input[pos] == ']') depth--
                if (depth > 0) pos++
            }
            val inner = input.substring(s, pos)
            if (pos < input.length && input[pos] == ']') pos++
            return MathParser(inner, depth + 1).parse()
        }
        return null
    }

    private fun parseBracedOrAtom(): MathNode {
        skipSpaces()
        return if (pos < input.length && input[pos] == '{') parseBracedGroup() else parseScriptArg()
    }

    private fun parseBracedGroup(): MathNode {
        skipSpaces()
        if (pos < input.length && input[pos] == '{') {
            pos++
            return parseRow(stopAtCloseBrace = true, stopAtRight = false)
        }
        return MathNode.TextRun("")
    }

    private fun parseParenGroup(): MathNode {
        pos++
        val start = pos
        var depth = 1
        while (pos < input.length && depth > 0) {
            if (input[pos] == '(') depth++ else if (input[pos] == ')') depth--
            if (depth > 0) pos++
        }
        val inner = input.substring(start, pos)
        if (pos < input.length && input[pos] == ')') pos++
        return MathParser(inner, depth + 1).parse()
    }

    private fun readRawBraced(): String {
        skipSpaces()
        if (pos >= input.length || input[pos] != '{') return ""
        pos++
        val start = pos
        var depth = 1
        while (pos < input.length && depth > 0) {
            if (input[pos] == '{') depth++ else if (input[pos] == '}') depth--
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

    private fun parseColorSpec(raw: String): Int? {
        NamedColors[raw.lowercase()]?.let { return it }
        if (raw.startsWith("#")) {
            return runCatching { android.graphics.Color.parseColor(raw) }.getOrNull()
        }
        return null
    }

    private fun skipSpaces() {
        while (pos < input.length && input[pos] == ' ') pos++
    }
}

internal fun mapBlackboardText(text: String): String = buildString {
    text.forEach { append(BlackboardMap[it] ?: it) }
}
