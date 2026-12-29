package com.example.data.util

import com.example.data.model.DiffKind
import com.example.data.model.DiffLine
import com.example.data.model.WordDocument

object DiffAndReadability {

    fun diffDocuments(oldDoc: WordDocument, newDoc: WordDocument): List<DiffLine> {
        val a = ProofingEngine.extractPlainText(oldDoc).split('\n').filter { it.isNotBlank() }.take(180)
        val b = ProofingEngine.extractPlainText(newDoc).split('\n').filter { it.isNotBlank() }.take(180)
        val m = a.size
        val n = b.size
        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) 1 + dp[i + 1][j + 1] else maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
        val out = mutableListOf<DiffLine>()
        var i = 0; var j = 0
        while (i < m && j < n) {
            when {
                a[i] == b[j] -> { out.add(DiffLine(DiffKind.SAME, a[i])); i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> { out.add(DiffLine(DiffKind.REMOVED, a[i])); i++ }
                else -> { out.add(DiffLine(DiffKind.ADDED, b[j])); j++ }
            }
        }
        while (i < m) { out.add(DiffLine(DiffKind.REMOVED, a[i++])) }
        while (j < n) { out.add(DiffLine(DiffKind.ADDED, b[j++])) }
        return out
    }
}
