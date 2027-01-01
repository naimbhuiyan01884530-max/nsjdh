package com.example.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocBlock
import com.example.data.model.EquationAlign
import com.example.data.model.EquationBoxStyle
import kotlin.math.roundToInt

private val StudioTabs = listOf("Basic", "Calc", "Greek", "Matrix", "Vec/Acc", "Sets", "Templates")

private val BasicKeys = listOf(
    "a/b" to "\\frac{a}{b}",
    "√x" to "\\sqrt{x}",
    "ⁿ√x" to "\\sqrt[n]{x}",
    "xⁿ" to "^{2}",
    "xᵢ" to "_{i}",
    "( )" to "\\left(  \\right)",
    "[ ]" to "\\left[  \\right]",
    "| |" to "\\left|  \\right|",
    "‖ ‖" to "\\left\\|  \\right\\|",
    "⟨ ⟩" to "\\left\\langle  \\right\\rangle",
    "C(n,k)" to "\\binom{n}{k}",
    "boxed" to "\\boxed{x}",
    "=" to " = ",
    "±" to " \\pm ",
    "×" to " \\times ",
    "÷" to " \\div ",
    "·" to " \\cdot ",
    "↵" to "\n",
)

private val CalcKeys = listOf(
    "∫" to "\\int_{a}^{b} f(x) \\, dx",
    "∬" to "\\iint_{\\Omega} f(x,y) \\, dA",
    "∭" to "\\iiint_{V} f \\, dV",
    "∮" to "\\oint_{C} \\mathbf{F} \\cdot d\\mathbf{r}",
    "∑" to "\\sum_{i=1}^{n} ",
    "∏" to "\\prod_{k=1}^{n} ",
    "lim" to "\\lim_{x \\to 0} ",
    "d/dx" to "\\frac{d}{dx}",
    "∂/∂x" to "\\frac{\\partial}{\\partial x}",
    "∂²/∂x²" to "\\frac{\\partial^2}{\\partial x^2}",
    "∇" to "\\nabla ",
    "∇²" to "\\nabla^2 ",
    "sin" to "\\sin ",
    "cos" to "\\cos ",
    "tan" to "\\tan ",
    "log" to "\\log ",
    "ln" to "\\ln ",
    "eˣ" to "e^{x}",
    "dx" to "\\, dx",
)

private val GreekKeys = listOf(
    "α" to "\\alpha", "β" to "\\beta", "γ" to "\\gamma", "δ" to "\\delta",
    "ε" to "\\varepsilon", "ζ" to "\\zeta", "η" to "\\eta", "θ" to "\\theta",
    "κ" to "\\kappa", "λ" to "\\lambda", "μ" to "\\mu", "ν" to "\\nu",
    "ξ" to "\\xi", "π" to "\\pi", "ρ" to "\\rho", "σ" to "\\sigma",
    "τ" to "\\tau", "φ" to "\\varphi", "χ" to "\\chi", "ψ" to "\\psi", "ω" to "\\omega",
    "Γ" to "\\Gamma", "Δ" to "\\Delta", "Θ" to "\\Theta", "Λ" to "\\Lambda",
    "Ξ" to "\\Xi", "Π" to "\\Pi", "Σ" to "\\Sigma", "Φ" to "\\Phi", "Ψ" to "\\Psi", "Ω" to "\\Omega",
    "ℏ" to "\\hbar", "ℓ" to "\\ell",
)

private val MatrixKeys = listOf(
    "(2×2)" to "\\begin{pmatrix} a & b \\\\ c & d \\end{pmatrix}",
    "[2×2]" to "\\begin{bmatrix} a & b \\\\ c & d \\end{bmatrix}",
    "[3×3]" to "\\begin{bmatrix} 1 & 0 & 0 \\\\ 0 & 1 & 0 \\\\ 0 & 0 & 1 \\end{bmatrix}",
    "|det|" to "\\begin{vmatrix} a & b \\\\ c & d \\end{vmatrix}",
    "cases" to "f(x) = \\begin{cases} x^2 & x \\ge 0 \\\\ -x & x < 0 \\end{cases}",
    "aligned" to "\\begin{aligned} y &= ax + b \\\\ &= 2x + 3 \\end{aligned}",
    "gather" to "\\begin{gather} a + b = c \\\\ x^2 + y^2 = r^2 \\end{gather}",
    "+ Step" to " \\\\ &= ",
    "\\\\" to " \\\\ ",
)

private val VecAccentKeys = listOf(
    "v⃗" to "\\vec{v}",
    "û" to "\\hat{u}",
    "x̄" to "\\bar{x}",
    "x̃" to "\\tilde{x}",
    "ẋ" to "\\dot{x}",
    "ẍ" to "\\ddot{x}",
    "AB‾" to "\\overline{AB}",
    "AB̲" to "\\underline{AB}",
    "bold" to "\\mathbf{u}",
    "text" to "\\text{word}",
    "cancel" to "\\cancel{x}",
    "ℝ" to "\\mathbb{R}",
    "ℕ" to "\\mathbb{N}",
    "ℤ" to "\\mathbb{Z}",
    "ℂ" to "\\mathbb{C}",
    "ℚ" to "\\mathbb{Q}",
    "𝔼" to "\\mathbb{E}",
    "ℙ" to "\\mathbb{P}",
    "ℒ" to "\\mathcal{L}",
    "ℱ" to "\\mathcal{F}",
    "xrightarrow" to "\\xrightarrow{n \\to \\infty}",
)

private val SetsLogicKeys = listOf(
    "∈" to " \\in ", "∉" to " \\notin ", "⊂" to " \\subset ", "⊆" to " \\subseteq ",
    "∪" to " \\cup ", "∩" to " \\cap ", "∅" to "\\emptyset", "∀" to "\\forall ",
    "∃" to "\\exists ", "¬" to "\\neg ", "∧" to " \\wedge ", "∨" to " \\vee ",
    "⇒" to " \\Rightarrow ", "⇔" to " \\Leftrightarrow ", "→" to " \\to ", "↦" to " \\mapsto ",
    "≈" to " \\approx ", "≡" to " \\equiv ", "≠" to " \\neq ", "≤" to " \\leq ",
    "≥" to " \\geq ", "∝" to " \\propto ", "∞" to "\\infty", "⊥" to " \\perp ",
    "∥" to " \\parallel ", "∴" to "\\therefore ", "∵" to "\\because ", "°" to "^{\\circ}",
    "⋯" to "\\cdots ",
)

private data class MathTemplate(val category: String, val name: String, val caption: String, val formula: String)

private val RichMathTemplates = listOf(
    MathTemplate("Physics", "Navier–Stokes", "", "\\rho \\left( \\frac{\\partial \\mathbf{u}}{\\partial t} + \\mathbf{u} \\cdot \\nabla \\mathbf{u} \\right) = -\\nabla p + \\mu \\nabla^2 \\mathbf{u} + \\mathbf{f}"),
    MathTemplate("Physics", "Schrödinger", "", "i\\hbar \\frac{\\partial \\psi}{\\partial t} = -\\frac{\\hbar^2}{2m} \\nabla^2 \\psi + V \\psi"),
    MathTemplate("Physics", "Maxwell (Faraday)", "", "\\nabla \\times \\mathbf{E} = -\\frac{\\partial \\mathbf{B}}{\\partial t}"),
    MathTemplate("Physics", "Mass–Energy", "", "E = \\gamma m c^2 = \\frac{mc^2}{\\sqrt{1 - v^2/c^2}}"),
    MathTemplate("Calculus", "Quadratic", "", "x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}"),
    MathTemplate("Calculus", "Gaussian Int", "", "\\int_{-\\infty}^{\\infty} e^{-x^2} \\, dx = \\sqrt{\\pi}"),
    MathTemplate("Calculus", "Taylor Series", "", "f(x) = \\sum_{n=0}^{\\infty} \\frac{f^{(n)}(a)}{n!} (x - a)^n"),
    MathTemplate("Calculus", "Divergence Thm", "", "\\iiint_{V} (\\nabla \\cdot \\mathbf{F}) \\, dV = \\iint_{\\partial V} \\mathbf{F} \\cdot d\\mathbf{S}"),
    MathTemplate("Calculus", "Laplace Vol", "", "\\int_{\\Omega} \\left( \\frac{\\partial^2 \\psi}{\\partial x^2} + \\frac{\\partial^2 \\psi}{\\partial y^2} + \\frac{\\partial^2 \\psi}{\\partial z^2} \\right) e^{-i\\omega t} \\, dV"),
    MathTemplate("Calculus", "Euler Identity", "", "e^{i\\pi} + 1 = 0"),
    MathTemplate("Algebra", "Piecewise", "", "f(x) = \\begin{cases} x^2 & \\text{if } x \\ge 0 \\\\ -x & \\text{if } x < 0 \\end{cases}"),
    MathTemplate("Algebra", "Eigenvalue", "", "A\\mathbf{v} = \\lambda\\mathbf{v}, \\quad \\det(A - \\lambda I) = 0"),
    MathTemplate("Algebra", "3×3 Matrix", "", "M = \\begin{bmatrix} 1 & 0 & 0 \\\\ 0 & \\cos\\theta & -\\sin\\theta \\\\ 0 & \\sin\\theta & \\cos\\theta \\end{bmatrix}"),
    MathTemplate("Stats", "Normal PDF", "", "f(x) = \\frac{1}{\\sigma\\sqrt{2\\pi}} e^{-\\frac{1}{2}\\left(\\frac{x - \\mu}{\\sigma}\\right)^2}"),
    MathTemplate("Stats", "Bayes Thm", "", "P(A|B) = \\frac{P(B|A) P(A)}{P(B)}"),
    MathTemplate("Stats", "Variance", "", "\\sigma^2 = \\frac{1}{N} \\sum_{i=1}^{N} (x_i - \\mu)^2"),
    MathTemplate("বাংলা", "সমাধান কর", "প্রশ্ন ১: সমাধান কর:", "\\int_{0}^{\\pi} \\sin x \\, dx = 2"),
    MathTemplate("বাংলা", "মান নির্ণয়", "প্রশ্ন ২: মান নির্ণয় কর:", "\\lim_{x \\to 0} \\frac{\\sin x}{x} = 1"),
    MathTemplate("বাংলা", "ধারা যোগফল", "প্রমাণ কর:", "\\sum_{k=1}^{n} k = \\frac{n(n+1)}{2}"),
)

/**
 * Full-featured offline Math Studio Dialog for creating & editing textbook-grade equations.
 * Clean borderless default, zero auto-numbering, live preview, syntax hint, 7 keypad tabs,
 * phone-friendly লব/হর helper, and direct Save-to-Flow or Float-on-Page.
 */
@Composable
fun EquationStudioDialog(
    initial: DocBlock.Equation? = null,
    initialFormulaOverride: String? = null,
    onDismiss: () -> Unit,
    onSave: (DocBlock.Equation) -> Unit,
    onSaveAsFloating: ((formula: String, inkArgb: Int?, boxStyle: EquationBoxStyle) -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    var tfv by remember {
        val initText = initialFormulaOverride ?: initial?.formula ?: "x = \\frac{-b \\pm \\sqrt{b^2 - 4ac}}{2a}"
        mutableStateOf(TextFieldValue(text = initText, selection = TextRange(initText.length)))
    }
    var caption by remember { mutableStateOf(initial?.label ?: "") }
    var boxStyle by remember { mutableStateOf(initial?.boxStyle ?: EquationBoxStyle.NONE) }
    var variant by remember { mutableStateOf(initial?.variant ?: com.example.data.model.EquationVariant.TEXTBOOK_LATEX) }
    var align by remember { mutableStateOf(initial?.align ?: EquationAlign.CENTER) }
    var scale by remember { mutableFloatStateOf(initial?.scale ?: 1.0f) }
    var isCompact by remember { mutableStateOf(initial?.isCompact ?: false) }
    var autoWrap by remember { mutableStateOf(initial?.autoWrap ?: true) }
    var inkArgb by remember { mutableStateOf(initial?.inkColorArgb) }
    var activeTab by remember { mutableIntStateOf(0) }
    var showFracHelper by remember { mutableStateOf(false) }
    var fracNum by remember { mutableStateOf("") }
    var fracDen by remember { mutableStateOf("") }

    val syntaxHint = remember(tfv.text) { validateLatexSyntax(tfv.text) }

    fun insertAtCursor(snippet: String) {
        val t = tfv.text
        val start = minOf(tfv.selection.start, tfv.selection.end).coerceIn(0, t.length)
        val end = maxOf(tfv.selection.start, tfv.selection.end).coerceIn(start, t.length)
        val updated = t.substring(0, start) + snippet + t.substring(end)
        tfv = TextFieldValue(text = updated, selection = TextRange(start + snippet.length))
    }

    fun buildResult(): DocBlock.Equation {
        val base = initial ?: DocBlock.Equation()
        return base.copy(
            formula = tfv.text.ifBlank { "E = mc^2" },
            label = caption.trim(),
            boxStyle = boxStyle,
            align = align,
            scale = scale,
            inkColorArgb = inkArgb,
            isCompact = isCompact,
            autoWrap = autoWrap,
            variant = variant,
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Equation Studio", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                FilterChip(
                    selected = showFracHelper,
                    onClick = { showFracHelper = !showFracHelper },
                    label = { Text("লব/হর", fontSize = 11.sp) },
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Live white-paper textbook preview (shows exact boxStyle: NONE = pure borderless!)
                val previewPrimary = MaterialTheme.colorScheme.primary
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.6.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                ) {
                    val pInk = Color(resolveEquationInkColor(boxStyle, variant, inkArgb))
                    val innerMod = when (boxStyle) {
                        EquationBoxStyle.NONE -> if (variant.isDarkDefault) Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF101319)).border(0.9.dp, Color(0xFF2B3240), RoundedCornerShape(10.dp)) else Modifier
                        EquationBoxStyle.DARK_NOTE -> Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF101319)).border(1.dp, Color(0xFF2B3240), RoundedCornerShape(10.dp))
                        EquationBoxStyle.SEPIA_BOOK -> Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF8F1E1)).border(1.dp, Color(0xFFD9C7A8), RoundedCornerShape(8.dp))
                        EquationBoxStyle.SOFT_CARD -> Modifier.clip(RoundedCornerShape(8.dp)).background(previewPrimary.copy(alpha = 0.06f))
                        EquationBoxStyle.THIN_BORDER -> Modifier.clip(RoundedCornerShape(8.dp)).border(0.9.dp, previewPrimary.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        EquationBoxStyle.HIGHLIGHT_TINT -> Modifier.clip(RoundedCornerShape(8.dp)).background(previewPrimary.copy(alpha = 0.11f)).border(0.8.dp, previewPrimary.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        EquationBoxStyle.LEFT_ACCENT -> Modifier.clip(RoundedCornerShape(4.dp)).background(previewPrimary.copy(alpha = 0.05f))
                    }
                    val pAlign = when (align) {
                        EquationAlign.LEFT -> Arrangement.Start
                        EquationAlign.CENTER -> Arrangement.Center
                        EquationAlign.RIGHT -> Arrangement.End
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = pAlign,
                    ) {
                        Column(
                            modifier = innerMod.padding(horizontal = if (boxStyle == EquationBoxStyle.NONE && !variant.isDarkDefault) 2.dp else 12.dp, vertical = if (boxStyle == EquationBoxStyle.NONE && !variant.isDarkDefault) 2.dp else 10.dp),
                            horizontalAlignment = when (align) {
                                EquationAlign.LEFT -> Alignment.Start
                                EquationAlign.CENTER -> Alignment.CenterHorizontally
                                EquationAlign.RIGHT -> Alignment.End
                            },
                        ) {
                            if (caption.isNotBlank()) {
                                Text(caption, fontSize = 11.5.sp, color = if (boxStyle == EquationBoxStyle.DARK_NOTE || variant.isDarkDefault) Color(0xFFB4C0D2) else Color(0xFF5A6472), modifier = Modifier.padding(bottom = 2.dp))
                            }
                            MathEquationView(
                                formula = tfv.text.ifBlank { "E = mc^2" },
                                color = pInk,
                                fontSizeSp = (if (isCompact) 14f else 16.5f) * scale,
                                align = align,
                                autoWrap = autoWrap,
                                maxWidthDp = 240f,
                                wrapContentWidth = true,
                                variant = variant,
                            )
                        }
                    }
                }

                // Syntax validator warning (gentle, never blocks saving!)
                if (syntaxHint != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0x18E67E22))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = Color(0xFFC25E00), modifier = Modifier.size(15.dp))
                        Text(syntaxHint, fontSize = 11.sp, color = Color(0xFF8C4300))
                    }
                }

                // Optional quick লব/হর fill-in helper
                if (showFracHelper) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = fracNum,
                            onValueChange = { fracNum = it },
                            label = { Text("লব (Top)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = fracDen,
                            onValueChange = { fracDen = it },
                            label = { Text("হর (Bottom)", fontSize = 11.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    TextButton(
                        onClick = {
                            insertAtCursor("\\frac{${fracNum.ifBlank { "a" }}}{${fracDen.ifBlank { "b" }}}")
                            fracNum = ""; fracDen = ""; showFracHelper = false
                        },
                        modifier = Modifier.align(Alignment.End),
                    ) { Text("Insert লব/হর") }
                }

                // LaTeX input
                OutlinedTextField(
                    value = tfv,
                    onValueChange = { tfv = it },
                    label = { Text("LaTeX / Math Formula", fontSize = 11.5.sp) },
                    placeholder = { Text("e.g. \\frac{\\partial u}{\\partial t} = \\mu \\nabla^2 u", fontSize = 11.sp) },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )

                // Copy / Clear / + Step utility strip
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(tfv.text)) }) {
                        Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Copy LaTeX", fontSize = 11.sp)
                    }
                    TextButton(onClick = { clipboard.setText(AnnotatedString(latexToUnicodePlain(tfv.text))) }) {
                        Text("Copy Text", fontSize = 11.sp)
                    }
                    TextButton(onClick = { insertAtCursor("\n") }) {
                        Text("+ Line", fontSize = 11.sp)
                    }
                    TextButton(onClick = { tfv = TextFieldValue("") }) {
                        Text("Clear", fontSize = 11.sp)
                    }
                }

                // Visual Keypad Tabs
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StudioTabs.forEachIndexed { idx, title ->
                        FilterChip(
                            selected = activeTab == idx,
                            onClick = { activeTab = idx },
                            label = { Text(title, fontSize = 11.sp, maxLines = 1) },
                        )
                    }
                }

                // Keypad content
                when (activeTab) {
                    0 -> KeypadWrapRow(BasicKeys, ::insertAtCursor)
                    1 -> KeypadWrapRow(CalcKeys, ::insertAtCursor)
                    2 -> KeypadWrapRow(GreekKeys, ::insertAtCursor)
                    3 -> KeypadWrapRow(MatrixKeys, ::insertAtCursor)
                    4 -> KeypadWrapRow(VecAccentKeys, ::insertAtCursor)
                    5 -> KeypadWrapRow(SetsLogicKeys, ::insertAtCursor)
                    6 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            RichMathTemplates.forEach { tpl ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            tfv = TextFieldValue(tpl.formula, TextRange(tpl.formula.length))
                                            if (tpl.caption.isNotBlank()) caption = tpl.caption
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text("${tpl.category} • ${tpl.name}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                        Text("Use", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)

                // Style Controls: 6 Premium Variants + Surface Presets + Align
                Text("Typography Variant (6 Premium Styles)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    com.example.data.model.EquationVariant.entries.forEach { v ->
                        FilterChip(
                            selected = variant == v,
                            onClick = {
                                variant = v
                                if (v == com.example.data.model.EquationVariant.DARK_NOTE) boxStyle = EquationBoxStyle.DARK_NOTE
                            },
                            label = { Text(v.label, fontSize = 11.sp, maxLines = 1) },
                        )
                    }
                }
                Text("Card Preset", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    EquationBoxStyle.entries.forEach { st ->
                        FilterChip(
                            selected = boxStyle == st,
                            onClick = { boxStyle = st },
                            label = { Text(st.label, fontSize = 11.sp, maxLines = 1) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EquationAlign.entries.forEach { al ->
                        FilterChip(
                            selected = align == al,
                            onClick = { align = al },
                            label = { Text(al.label, fontSize = 11.sp, maxLines = 1) },
                        )
                    }
                    FilterChip(
                        selected = isCompact,
                        onClick = { isCompact = !isCompact },
                        label = { Text("Compact", fontSize = 11.sp) },
                    )
                    FilterChip(
                        selected = autoWrap,
                        onClick = { autoWrap = !autoWrap },
                        label = { Text("Wrap", fontSize = 11.sp) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Size: ${(scale * 100).roundToInt()}%", fontSize = 12.sp)
                    Row {
                        IconButton(onClick = { scale = (scale - 0.1f).coerceIn(0.6f, 2.0f) }) {
                            Icon(Icons.Outlined.Remove, "Decrease size", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { scale = (scale + 0.1f).coerceIn(0.6f, 2.0f) }) {
                            Icon(Icons.Outlined.Add, "Increase size", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Optional caption (e.g. প্রশ্ন ১: সমাধান কর:)", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onSaveAsFloating != null && initial == null) {
                    TextButton(onClick = { onSaveAsFloating(tfv.text.ifBlank { "E = mc^2" }, inkArgb, boxStyle); onDismiss() }) {
                        Icon(Icons.Outlined.OpenInFull, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Float")
                    }
                }
                Button(onClick = { onSave(buildResult()); onDismiss() }) {
                    Text(if (initial == null) "Insert" else "Save")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun KeypadWrapRow(
    keys: List<Pair<String, String>>,
    onInsert: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.forEach { (label, snippet) ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .height(40.dp)
                    .clickable { onInsert(snippet) },
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            }
        }
    }
}
