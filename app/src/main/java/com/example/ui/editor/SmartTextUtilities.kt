package com.example.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DocBlock
import com.example.data.model.WordDocument
import com.example.ui.theme.isBengaliChar
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

// ── Offline Smart Text Transformation Functions ──

fun toTitleCaseSmart(input: String): String =
    input.split(Regex("(\\s+)")).joinToString("") { token ->
        if (token.isBlank()) token
        else token.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

fun toSentenceCaseSmart(input: String): String {
    val sb = StringBuilder(input.length)
    var capNext = true
    for (ch in input) {
        if (capNext && ch.isLetter()) {
            sb.append(ch.uppercaseChar())
            capNext = false
        } else {
            sb.append(ch.lowercaseChar())
        }
        if (ch == '.' || ch == '!' || ch == '?' || ch == '।' || ch == '\n') capNext = true
    }
    return sb.toString()
}

private val BnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

fun convertEnglishToBengaliDigits(input: String): String = buildString(input.length) {
    for (ch in input) {
        if (ch in '0'..'9') append(BnDigits[ch - '0']) else append(ch)
    }
}

fun convertBengaliToEnglishDigits(input: String): String = buildString(input.length) {
    for (ch in input) {
        val idx = BnDigits.indexOf(ch)
        if (idx >= 0) append(('0'.code + idx).toChar()) else append(ch)
    }
}

fun sortLinesSmart(input: String, descending: Boolean = false): String {
    val lines = input.split('\n')
    val sorted = if (descending) lines.sortedByDescending { it.lowercase() } else lines.sortedBy { it.lowercase() }
    return sorted.joinToString("\n")
}

fun reverseLinesSmart(input: String): String = input.split('\n').reversed().joinToString("\n")

fun cleanExtraWhitespaceSmart(input: String): String =
    input.split('\n')
        .joinToString("\n") { line -> line.trim().replace(Regex("[ \\t]{2,}"), " ") }

fun removeBlankLinesSmart(input: String): String =
    input.split('\n').filter { it.isNotBlank() }.joinToString("\n")

fun deduplicateLinesSmart(input: String): String {
    val seen = LinkedHashSet<String>()
    input.split('\n').forEach { seen.add(it) }
    return seen.joinToString("\n")
}

fun fixSmartTypographyAndBengali(input: String): String {
    var out = input.replace(Regex("[ \\t]{2,}"), " ")
    // Remove space before Bengali danda, comma, period, semicolon, question/excl
    out = out.replace(Regex("\\s+([।,.;:!?])"), "$1")
    // Ensure a single space after Bengali danda when followed directly by letter/digit
    out = out.replace(Regex("।([^\\s\\n\"')\\]])"), "। $1")
    // Smart double quotes toggle
    var openQ = true
    out = buildString(out.length) {
        for (ch in out) {
            if (ch == '"') {
                append(if (openQ) '“' else '”')
                openQ = !openQ
            } else {
                append(ch)
            }
        }
    }
    return out
}

fun wrapLinesWithAffixSmart(input: String, prefix: String, suffix: String, autoNumber: Boolean): String =
    input.split('\n').mapIndexed { idx, line ->
        if (line.isBlank()) line
        else {
            val numPrefix = if (autoNumber) "${idx + 1}. " else ""
            "$numPrefix$prefix$line$suffix"
        }
    }.joinToString("\n")

data class ScriptAnalysis(
    val totalChars: Int,
    val totalWords: Int,
    val bengaliRatio: Float,
    val englishRatio: Float,
    val digitRatio: Float,
    val topWords: List<Pair<String, Int>>,
    val readingMinutes: Int,
)

fun analyzeDocumentScriptRatio(doc: WordDocument): ScriptAnalysis {
    var bn = 0
    var en = 0
    var dig = 0
    val counts = HashMap<String, Int>()
    var words = 0
    val stopWords = setOf(
        "the", "and", "for", "that", "this", "with", "from", "are", "was", "were", "have", "has", "not", "but", "you", "your", "can", "will",
        "এবং", "ও", "এর", "করে", "থেকে", "একটি", "এই", "হবে", "না", "যে", "সে", "তার", "কি", "কী", "জন্য", "হয়", "হয়ে",
    )
    for (b in doc.blocks) {
        if (b is DocBlock.Paragraph) {
            val t = b.text
            for (ch in t) {
                when {
                    isBengaliChar(ch) -> bn++
                    ch in 'a'..'z' || ch in 'A'..'Z' -> en++
                    ch in '0'..'9' || ch in BnDigits -> dig++
                }
            }
            val toks = t.split(Regex("[\\s,.;:!?।()\"'\\[\\]{}]+")).filter { it.isNotBlank() }
            words += toks.size
            for (w in toks) {
                val low = w.lowercase()
                if (low.length >= 2 && low !in stopWords) {
                    counts[low] = (counts[low] ?: 0) + 1
                }
            }
        }
    }
    val total = (bn + en + dig).coerceAtLeast(1)
    return ScriptAnalysis(
        totalChars = bn + en + dig,
        totalWords = words,
        bengaliRatio = bn.toFloat() / total,
        englishRatio = en.toFloat() / total,
        digitRatio = dig.toFloat() / total,
        topWords = counts.entries.sortedByDescending { it.value }.take(10).map { it.key to it.value },
        readingMinutes = ((words / 180f).coerceAtLeast(1f)).toInt(),
    )
}

/**
 * Clean safe recursive-descent offline math expression evaluator (+, -, *, /, ^, %, sqrt, π, parentheses).
 */
fun evaluateOfflineMathExpression(raw: String): Double? {
    val s = raw
        .replace("×", "*")
        .replace("÷", "/")
        .replace("−", "-")
        .replace("π", Math.PI.toString())
        .replace("√", "sqrt")
        .replace(" ", "")
        .lowercase()
    if (s.isEmpty()) return null

    class Parser {
        var i = 0
        fun ch(): Char = if (i < s.length) s[i] else '\u0000'
        fun match(c: Char): Boolean = if (ch() == c) { i++; true } else false

        fun expr(): Double {
            var x = term()
            while (true) {
                x = when {
                    match('+') -> x + term()
                    match('-') -> x - term()
                    else -> return x
                }
            }
        }

        fun term(): Double {
            var x = power()
            while (true) {
                x = when {
                    match('*') -> x * power()
                    match('/') -> {
                        val d = power()
                        if (d == 0.0) Double.NaN else x / d
                    }
                    else -> return x
                }
            }
        }

        fun power(): Double {
            val base = unary()
            return if (match('^')) base.pow(power()) else base
        }

        fun unary(): Double = when {
            match('+') -> unary()
            match('-') -> -unary()
            else -> primary()
        }

        fun primary(): Double {
            var v: Double
            if (match('(')) {
                v = expr()
                match(')')
            } else if (s.startsWith("sqrt", i)) {
                i += 4
                v = if (match('(')) { val inner = expr(); match(')'); sqrt(inner) } else sqrt(unary())
            } else {
                val start = i
                while (ch() in '0'..'9' || ch() == '.') i++
                if (start == i) return Double.NaN
                v = s.substring(start, i).toDoubleOrNull() ?: return Double.NaN
            }
            if (match('%')) v /= 100.0
            return v
        }
    }

    return runCatching {
        val p = Parser()
        val r = p.expr()
        if (p.i < s.length) null else r
    }.getOrNull()
}

// ── Quick Smart Tools Dialog (Case, Sort, Clean, Bengali Digits, Prefix/Suffix, Stats, Plain Paste) ──

@Composable
fun SmartQuickToolsDialog(
    doc: WordDocument,
    activeParagraphText: String?,
    onTransformActiveParagraph: (transform: (String) -> String, label: String) -> Unit,
    onConvertAllDocDigits: (toBengali: Boolean) -> Unit,
    onCleanEntireDocument: () -> Unit,
    onPastePlainText: () -> Unit,
    onOpenCalculator: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenScratchpad: () -> Unit,
    onOpenBackups: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Edit Tools, 1 = Script & Stats
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var autoNum by remember { mutableStateOf(false) }
    val analysis = remember(doc.blocks) { analyzeDocumentScriptRatio(doc) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.AutoFixHigh, null, tint = MaterialTheme.colorScheme.primary)
                Text("Quick Smart Tools", fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("Transform") })
                    FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("Stats & Ratio") })
                }

                if (selectedTab == 0) {
                    // Instant launch shortcuts
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onDismiss(); onOpenCalculator() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Calculate, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Calc", fontSize = 11.5.sp)
                        }
                        OutlinedButton(onClick = { onDismiss(); onPastePlainText() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.ContentPaste, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Plain Paste", fontSize = 11.5.sp)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { onDismiss(); onOpenTemplates() }, modifier = Modifier.weight(1f)) {
                            Text("Templates", fontSize = 11.5.sp)
                        }
                        OutlinedButton(onClick = { onDismiss(); onOpenScratchpad() }, modifier = Modifier.weight(1f)) {
                            Text("Notes", fontSize = 11.5.sp)
                        }
                        OutlinedButton(onClick = { onDismiss(); onOpenBackups() }, modifier = Modifier.weight(1f)) {
                            Text("Backups", fontSize = 11.5.sp)
                        }
                    }

                    HorizontalDivider(thickness = 0.6.dp)
                    Text("Case & Typography", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph({ it.uppercase() }, "UPPERCASE") }, label = { Text("UPPER", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph({ it.lowercase() }, "lowercase") }, label = { Text("lower", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::toTitleCaseSmart, "Title Case") }, label = { Text("Title", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::toSentenceCaseSmart, "Sentence case") }, label = { Text("Sentence", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::fixSmartTypographyAndBengali, "Smart Quotes & ।") }, label = { Text("Fix Quotes/।", fontSize = 11.sp) })
                    }

                    Text("Bengali ↔ English Numerals (১২৩ ↔ 123)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::convertEnglishToBengaliDigits, "123 → ১২৩") }, label = { Text("Para → ১২৩", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::convertBengaliToEnglishDigits, "১২৩ → 123") }, label = { Text("Para → 123", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onConvertAllDocDigits(true) }, label = { Text("All Doc → ১২৩", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onConvertAllDocDigits(false) }, label = { Text("All Doc → 123", fontSize = 11.sp) })
                    }

                    Text("Sort & Clean Lines", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph({ sortLinesSmart(it, false) }, "Sorted A→Z") }, label = { Text("Sort A→Z", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph({ sortLinesSmart(it, true) }, "Sorted Z→A") }, label = { Text("Sort Z→A", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::reverseLinesSmart, "Reversed") }, label = { Text("Reverse", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::cleanExtraWhitespaceSmart, "Trimmed spaces") }, label = { Text("Trim Spaces", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::removeBlankLinesSmart, "Blank lines removed") }, label = { Text("No Blanks", fontSize = 11.sp) })
                        FilterChip(selected = false, onClick = { onTransformActiveParagraph(::deduplicateLinesSmart, "Duplicates removed") }, label = { Text("Dedupe", fontSize = 11.sp) })
                    }
                    OutlinedButton(onClick = onCleanEntireDocument, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.CleaningServices, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clean Entire Document (Spaces & Quotes/।)", fontSize = 11.5.sp)
                    }

                    HorizontalDivider(thickness = 0.6.dp)
                    Text("Prefix / Suffix Line Wrapper", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("Prefix") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = suffix, onValueChange = { suffix = it }, label = { Text("Suffix") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        FilterChip(selected = autoNum, onClick = { autoNum = !autoNum }, label = { Text("1. 2. 3. Number", fontSize = 11.sp) })
                        Button(
                            enabled = !activeParagraphText.isNullOrEmpty() && (prefix.isNotEmpty() || suffix.isNotEmpty() || autoNum),
                            onClick = { onTransformActiveParagraph({ wrapLinesWithAffixSmart(it, prefix, suffix, autoNum) }, "Lines wrapped") },
                        ) { Text("Apply Wrap") }
                    }
                } else {
                    // Stats & Script Ratio Analyzer
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Words: ${analysis.totalWords}  •  Chars: ${analysis.totalChars}  •  ~${analysis.readingMinutes} min read", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            Text("বাংলা: ${(analysis.bengaliRatio * 100).toInt()}%", fontSize = 11.sp)
                            LinearProgressIndicator(progress = { analysis.bengaliRatio }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                            Text("English: ${(analysis.englishRatio * 100).toInt()}%", fontSize = 11.sp)
                            LinearProgressIndicator(progress = { analysis.englishRatio }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                            Text("Digits: ${(analysis.digitRatio * 100).toInt()}%", fontSize = 11.sp)
                            LinearProgressIndicator(progress = { analysis.digitRatio }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                        }
                    }
                    Text("Top Repeated Keywords", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (analysis.topWords.isEmpty()) {
                        Text("Write a few sentences to analyze keyword frequency.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        analysis.topWords.forEach { (word, cnt) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(word, fontSize = 12.5.sp)
                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text("$cnt×", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
