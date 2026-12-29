package com.example.data.io

import com.example.data.model.DocBlock
import com.example.data.model.WordDocument

object RtfEngine {
    fun fromRtf(raw: String, title: String): WordDocument {
        val cleaned = raw
            .replace(Regex("""\{\\(?:fonttbl|colortbl|stylesheet|info|pict|object)[^{}]*(?:\{[^{}]*}[^{}]*)*}"""), "")
            .replace(Regex("""\\par[d]?\b"""), "\n")
            .replace(Regex("""\\line\b"""), "\n")
            .replace(Regex("""\\tab\b"""), "\t")
            .replace(Regex("""\\'([0-9a-fA-F]{2})""")) { m ->
                m.groupValues[1].toInt(16).toChar().toString()
            }
            .replace(Regex("""\\[a-zA-Z]+-?\d* ?"""), "")
            .replace("{", "")
            .replace("}", "")
            .trim()

        val blocks = cleaned.split('\n').map { DocBlock.Paragraph(text = it.trimEnd()) }
        return WordDocument(
            title = title.substringBeforeLast('.').ifBlank { "RTF Document" },
            blocks = blocks.ifEmpty { listOf(DocBlock.Paragraph()) },
        )
    }
}
