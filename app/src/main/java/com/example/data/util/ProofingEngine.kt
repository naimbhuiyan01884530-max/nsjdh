package com.example.data.util

import com.example.data.model.DocBlock
import com.example.data.model.DocumentStats
import com.example.data.model.ProofIssue
import com.example.data.model.WordDocument
import kotlin.math.ceil

object ProofingEngine {
    private val wordRegex = Regex("[\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*")
    private val sentenceRegex = Regex("[.!?।]+")
    private val repeatedWordRegex = Regex("\\b([\\p{L}]{2,})\\s+\\1\\b", RegexOption.IGNORE_CASE)
    private val stopWords = setOf(
        "the", "and", "for", "that", "this", "with", "from", "have", "are", "was", "were",
        "not", "but", "you", "your", "our", "will", "can", "all", "one", "has", "been", "into",
        "এর", "এবং", "একটি", "হয়", "করে", "করা", "জন্য", "থেকে", "সাথে", "এই", "সেই", "ও",
    )

    fun computeStats(doc: WordDocument): DocumentStats {
        var roughChars = 0
        var isLarge = doc.blocks.size > 300
        if (!isLarge) {
            for (b in doc.blocks) {
                if (b is DocBlock.Paragraph) {
                    roughChars += b.text.length
                    if (roughChars > 40_000) { isLarge = true; break }
                }
            }
        }
        if (isLarge) return computeFastStats(doc)

        var words = 0
        var chars = 0
        var charsNoSpaces = 0
        var paragraphs = 0
        var sentences = 0
        var lines = 0
        var tables = 0
        var images = 0
        var charts = 0
        var pageBreaks = 0
        val freq = mutableMapOf<String, Int>()
        val unique = mutableSetOf<String>()

        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> {
                    val t = block.text
                    if (t.isNotBlank()) {
                        paragraphs++
                        chars += t.length
                        charsNoSpaces += t.count { !it.isWhitespace() }
                        lines += t.count { it == '\n' } + 1
                        val found = wordRegex.findAll(t).toList()
                        words += found.size
                        for (m in found) {
                            val w = m.value.lowercase()
                            unique.add(w)
                            if (w.length >= 3 && w !in stopWords) freq[w] = (freq[w] ?: 0) + 1
                        }
                        val sCount = sentenceRegex.findAll(t).count()
                        sentences += if (sCount > 0) sCount else 1
                    }
                }
                is DocBlock.Table -> {
                    tables++
                    for (row in block.rows) for (cell in row) {
                        val t = cell.text
                        if (t.isNotBlank() && !t.startsWith("=")) {
                            chars += t.length
                            charsNoSpaces += t.count { !it.isWhitespace() }
                            words += wordRegex.findAll(t).count()
                        }
                    }
                }
                is DocBlock.Image -> images++
                is DocBlock.Chart, is DocBlock.Diagram -> charts++
                is DocBlock.PageBreak -> pageBreaks++
                else -> Unit
            }
        }

        val estimatedPages = if (doc.sourcePdfFile != null && doc.pdfPageTransforms.isNotEmpty()) {
            doc.pdfPageTransforms.size
        } else {
            (ceil(words / 300.0).toInt() + pageBreaks).coerceAtLeast(1)
        }
        val avgSentence = if (sentences > 0) words.toFloat() / sentences else 0f
        val readability = (100f - (avgSentence * 2.1f)).toInt().coerceIn(10, 100)
        val topKw = freq.entries.sortedByDescending { it.value }.take(10).map { it.key to it.value }

        return DocumentStats(
            words = words,
            characters = chars,
            charactersNoSpaces = charsNoSpaces,
            paragraphs = paragraphs,
            sentences = sentences,
            lines = lines,
            uniqueWords = unique.size,
            avgSentenceLength = avgSentence,
            readabilityScore = readability,
            topKeywords = topKw,
            tables = tables,
            images = images,
            charts = charts,
            estimatedPages = estimatedPages,
            readingMinutes = ceil(words / 200.0).toInt().coerceAtLeast(if (words > 0) 1 else 0),
            speakingMinutes = ceil(words / 130.0).toInt().coerceAtLeast(if (words > 0) 1 else 0),
        )
    }

    private fun computeFastStats(doc: WordDocument): DocumentStats {
        var words = 0
        var chars = 0
        var charsNoSpaces = 0
        var paragraphs = 0
        var sentences = 0
        var lines = 0
        var tables = 0
        var images = 0
        var charts = 0
        var pageBreaks = 0

        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> {
                    val t = block.text
                    val len = t.length
                    if (len == 0) continue
                    var inWord = false
                    var hasNonSpace = false
                    var pSent = 0
                    var i = 0
                    while (i < len) {
                        val c = t[i]
                        if (c == '\n') lines++
                        val ws = c.isWhitespace()
                        if (!ws) {
                            charsNoSpaces++
                            hasNonSpace = true
                            if (!inWord && (c.isLetterOrDigit() || c.code in 0x0980..0x09FF)) {
                                words++
                                inWord = true
                            }
                            if (c == '.' || c == '!' || c == '?' || c == '।') pSent++
                        } else {
                            inWord = false
                        }
                        i++
                    }
                    if (hasNonSpace) {
                        paragraphs++
                        chars += len
                        lines++
                        sentences += if (pSent > 0) pSent else 1
                    }
                }
                is DocBlock.Table -> {
                    tables++
                    for (row in block.rows) for (cell in row) {
                        val t = cell.text
                        if (t.isNotEmpty() && !t.startsWith("=")) {
                            chars += t.length
                            var inWord = false
                            var i = 0
                            while (i < t.length) {
                                val c = t[i]
                                if (!c.isWhitespace()) {
                                    charsNoSpaces++
                                    if (!inWord && (c.isLetterOrDigit() || c.code in 0x0980..0x09FF)) {
                                        words++
                                        inWord = true
                                    }
                                } else inWord = false
                                i++
                            }
                        }
                    }
                }
                is DocBlock.Image -> images++
                is DocBlock.Chart, is DocBlock.Diagram -> charts++
                is DocBlock.PageBreak -> pageBreaks++
                else -> Unit
            }
        }

        val estimatedPages = if (doc.sourcePdfFile != null && doc.pdfPageTransforms.isNotEmpty()) {
            doc.pdfPageTransforms.size
        } else {
            (ceil(words / 300.0).toInt() + pageBreaks).coerceAtLeast(1)
        }
        val avgSentence = if (sentences > 0) words.toFloat() / sentences else 0f
        val readability = (100f - (avgSentence * 2.1f)).toInt().coerceIn(10, 100)
        return DocumentStats(
            words = words,
            characters = chars,
            charactersNoSpaces = charsNoSpaces,
            paragraphs = paragraphs,
            sentences = sentences,
            lines = lines,
            uniqueWords = 0,
            avgSentenceLength = avgSentence,
            readabilityScore = readability,
            topKeywords = emptyList(),
            tables = tables,
            images = images,
            charts = charts,
            estimatedPages = estimatedPages,
            readingMinutes = ceil(words / 200.0).toInt().coerceAtLeast(if (words > 0) 1 else 0),
            speakingMinutes = ceil(words / 130.0).toInt().coerceAtLeast(if (words > 0) 1 else 0),
        )
    }

    fun previewSnippet(doc: WordDocument): String {
        if (doc.sourcePdfFile != null) return "PDF"
        for (block in doc.blocks) {
            if (block is DocBlock.Paragraph && block.text.isNotBlank()) {
                return block.text.trim().replace('\n', ' ').take(120)
            }
        }
        return ""
    }

    fun extractPlainText(doc: WordDocument): String = buildString {
        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> if (block.text.isNotBlank()) appendLine(block.text)
                is DocBlock.Table -> block.rows.forEach { r -> appendLine(r.joinToString(" | ") { it.text }) }
                is DocBlock.Equation -> appendLine(block.formula)
                else -> Unit
            }
        }
    }.trim()

    fun findProofIssues(doc: WordDocument): List<ProofIssue> {
        val issues = mutableListOf<ProofIssue>()
        for (block in doc.blocks) {
            if (block !is DocBlock.Paragraph || block.text.isBlank()) continue
            val text = block.text
            repeatedWordRegex.findAll(text).take(5).forEach { issues.add(ProofIssue(block.id, it.value, "Repeated")) }
            if (text.contains("  ")) issues.add(ProofIssue(block.id, text.take(40).trim(), "Spacing"))
            val wc = wordRegex.findAll(text).count()
            if (wc > 42 && !text.contains('.') && !text.contains('।')) issues.add(ProofIssue(block.id, text.take(44).trim() + "…", "Long"))
            val first = text.firstOrNull { !it.isWhitespace() }
            if (first != null && first.isLowerCase() && wc >= 4) issues.add(ProofIssue(block.id, text.take(36).trim(), "Case"))
            if (issues.size >= 50) break
        }
        return issues
    }
}
