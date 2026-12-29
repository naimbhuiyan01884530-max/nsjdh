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

    fun computeStats(doc: WordDocument): DocumentStats {
        var words = 0
        var chars = 0
        var charsNoSpaces = 0
        var paragraphs = 0
        var sentences = 0
        var tables = 0
        var images = 0
        var pageBreaks = 0

        for (block in doc.blocks) {
            when (block) {
                is DocBlock.Paragraph -> {
                    val t = block.text
                    if (t.isNotBlank()) {
                        paragraphs++
                        chars += t.length
                        charsNoSpaces += t.count { !it.isWhitespace() }
                        words += wordRegex.findAll(t).count()
                        val sCount = sentenceRegex.findAll(t).count()
                        sentences += if (sCount > 0) sCount else 1
                    }
                }
                is DocBlock.Table -> {
                    tables++
                    for (row in block.rows) {
                        for (cell in row) {
                            val t = cell.text
                            if (t.isNotBlank()) {
                                chars += t.length
                                charsNoSpaces += t.count { !it.isWhitespace() }
                                words += wordRegex.findAll(t).count()
                            }
                        }
                    }
                }
                is DocBlock.Image -> images++
                is DocBlock.PageBreak -> pageBreaks++
                is DocBlock.Divider -> Unit
            }
        }

        val estimatedPages = (ceil(words / 320.0).toInt() + pageBreaks).coerceAtLeast(1)
        val readingMinutes = ceil(words / 200.0).toInt().coerceAtLeast(if (words > 0) 1 else 0)
        return DocumentStats(
            words = words,
            characters = chars,
            charactersNoSpaces = charsNoSpaces,
            paragraphs = paragraphs,
            sentences = sentences,
            tables = tables,
            images = images,
            estimatedPages = estimatedPages,
            readingMinutes = readingMinutes,
        )
    }

    fun previewSnippet(doc: WordDocument): String {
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
                is DocBlock.Table -> {
                    for (row in block.rows) {
                        appendLine(row.joinToString(" | ") { it.text })
                    }
                }
                else -> Unit
            }
        }
    }.trim()

    fun findProofIssues(doc: WordDocument): List<ProofIssue> {
        val issues = mutableListOf<ProofIssue>()
        for (block in doc.blocks) {
            if (block !is DocBlock.Paragraph || block.text.isBlank()) continue
            val text = block.text

            repeatedWordRegex.findAll(text).take(5).forEach { match ->
                issues.add(ProofIssue(block.id, match.value, "Repeated word"))
            }

            if (text.contains("  ")) {
                issues.add(ProofIssue(block.id, text.take(40).trim(), "Double space"))
            }

            val wordCount = wordRegex.findAll(text).count()
            if (wordCount > 45 && !text.contains('.')) {
                issues.add(ProofIssue(block.id, text.take(44).trim() + "…", "Long sentence"))
            }

            val firstChar = text.firstOrNull { !it.isWhitespace() }
            if (firstChar != null && firstChar.isLowerCase() && wordCount >= 4) {
                issues.add(ProofIssue(block.id, text.take(36).trim(), "Capitalization"))
            }
            if (issues.size >= 40) break
        }
        return issues
    }
}
