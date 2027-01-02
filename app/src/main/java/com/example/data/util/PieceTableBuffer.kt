package com.example.data.util

/**
 * Lightweight Piece Table text buffer for lag-free editing on large documents.
 * Maintains an immutable [original] snapshot and an append-only [addBuffer],
 * describing the active text as a compact list of [Piece] descriptors.
 *
 * Also tracks the latest dirty character range ([lastDirtyStart]..[lastDirtyEnd])
 * so callers can perform incremental layout / dirty-region invalidation.
 */
class PieceTableBuffer(initialText: String = "") {

    enum class Source { ORIGINAL, ADD }

    data class Piece(
        val source: Source,
        val start: Int,
        val length: Int,
    )

    private val original: String = initialText
    private val addBuffer = StringBuilder()
    private val pieces = mutableListOf<Piece>().apply {
        if (initialText.isNotEmpty()) {
            add(Piece(Source.ORIGINAL, 0, initialText.length))
        }
    }

    var length: Int = initialText.length
        private set

    var lastDirtyStart: Int = 0
        private set

    var lastDirtyEnd: Int = initialText.length
        private set

    @Volatile
    private var cachedText: String? = initialText

    fun insert(offset: Int, text: String) {
        if (text.isEmpty()) return
        val pos = offset.coerceIn(0, length)
        val addStart = addBuffer.length
        addBuffer.append(text)
        val newPiece = Piece(Source.ADD, addStart, text.length)

        if (pieces.isEmpty()) {
            pieces.add(newPiece)
        } else {
            val (pieceIdx, localOffset) = locate(pos)
            if (pieceIdx == pieces.size) {
                // Append at end — coalesce if adjacent in add buffer
                val prev = pieces.last()
                if (prev.source == Source.ADD && prev.start + prev.length == addStart) {
                    pieces[pieces.lastIndex] = prev.copy(length = prev.length + text.length)
                } else {
                    pieces.add(newPiece)
                }
            } else {
                val target = pieces[pieceIdx]
                if (localOffset == 0) {
                    // Coalesce with preceding piece if contiguous
                    if (pieceIdx > 0) {
                        val prev = pieces[pieceIdx - 1]
                        if (prev.source == Source.ADD && prev.start + prev.length == addStart) {
                            pieces[pieceIdx - 1] = prev.copy(length = prev.length + text.length)
                        } else {
                            pieces.add(pieceIdx, newPiece)
                        }
                    } else {
                        pieces.add(0, newPiece)
                    }
                } else {
                    val left = target.copy(length = localOffset)
                    val right = target.copy(
                        start = target.start + localOffset,
                        length = target.length - localOffset,
                    )
                    pieces[pieceIdx] = left
                    pieces.add(pieceIdx + 1, newPiece)
                    pieces.add(pieceIdx + 2, right)
                }
            }
        }
        length += text.length
        lastDirtyStart = pos
        lastDirtyEnd = pos + text.length
        cachedText = null
    }

    fun delete(startOffset: Int, endOffset: Int) {
        val s = startOffset.coerceIn(0, length)
        val e = endOffset.coerceIn(s, length)
        if (e <= s) return

        var remainingStart = s
        var remainingLen = e - s
        var cursor = 0
        var idx = 0

        while (idx < pieces.size && remainingLen > 0) {
            val p = pieces[idx]
            val pEnd = cursor + p.length
            if (pEnd <= remainingStart) {
                cursor = pEnd
                idx++
                continue
            }
            val cutStart = (remainingStart - cursor).coerceAtLeast(0)
            val cutLen = minOf(p.length - cutStart, remainingLen)

            when {
                cutStart == 0 && cutLen == p.length -> {
                    pieces.removeAt(idx)
                }
                cutStart == 0 -> {
                    pieces[idx] = p.copy(start = p.start + cutLen, length = p.length - cutLen)
                    idx++
                }
                cutStart + cutLen == p.length -> {
                    pieces[idx] = p.copy(length = cutStart)
                    cursor += cutStart
                    idx++
                }
                else -> {
                    val left = p.copy(length = cutStart)
                    val right = p.copy(
                        start = p.start + cutStart + cutLen,
                        length = p.length - cutStart - cutLen,
                    )
                    pieces[idx] = left
                    pieces.add(idx + 1, right)
                    cursor += cutStart
                    idx += 2
                }
            }
            remainingStart = cursor
            remainingLen -= cutLen
        }

        length -= (e - s)
        lastDirtyStart = s
        lastDirtyEnd = s
        cachedText = null
    }

    fun replaceDiff(newText: String) {
        val old = toText()
        if (old == newText) return
        var prefix = 0
        val minLen = minOf(old.length, newText.length)
        while (prefix < minLen && old[prefix] == newText[prefix]) prefix++

        var oldSuffix = old.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && old[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }

        if (oldSuffix > prefix) {
            delete(prefix, oldSuffix)
        }
        if (newSuffix > prefix) {
            insert(prefix, newText.substring(prefix, newSuffix))
        }
        cachedText = newText
    }

    fun slice(startOffset: Int, endOffset: Int): String {
        val s = startOffset.coerceIn(0, length)
        val e = endOffset.coerceIn(s, length)
        if (e <= s) return ""
        val sb = StringBuilder(e - s)
        var cursor = 0
        for (p in pieces) {
            val pEnd = cursor + p.length
            if (pEnd <= s) {
                cursor = pEnd
                continue
            }
            if (cursor >= e) break
            val localS = (s - cursor).coerceAtLeast(0)
            val localE = (e - cursor).coerceAtMost(p.length)
            val src = if (p.source == Source.ORIGINAL) original else addBuffer
            sb.append(src, p.start + localS, p.start + localE)
            cursor = pEnd
        }
        return sb.toString()
    }

    fun toText(): String {
        cachedText?.let { return it }
        val sb = StringBuilder(length)
        for (p in pieces) {
            val src = if (p.source == Source.ORIGINAL) original else addBuffer
            sb.append(src, p.start, p.start + p.length)
        }
        return sb.toString().also { cachedText = it }
    }

    private fun locate(offset: Int): Pair<Int, Int> {
        var cursor = 0
        for (i in pieces.indices) {
            val p = pieces[i]
            if (offset < cursor + p.length) {
                return i to (offset - cursor)
            }
            cursor += p.length
        }
        return pieces.size to 0
    }
}
