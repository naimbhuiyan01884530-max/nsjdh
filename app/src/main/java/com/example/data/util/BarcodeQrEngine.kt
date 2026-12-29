package com.example.data.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/**
 * Pure-Kotlin offline QR Code (Versions 1..4, Byte Mode, Level M ECC) and Code 128B Barcode generator.
 * Zero external dependencies — produces scannable bitmaps for invoices, badges, links, and documents.
 */
object BarcodeQrEngine {

    // Code 128B patterns (indices 0..106)
    private val CODE128_PATTERNS = arrayOf(
        "11011001100", "11001101100", "11001100110", "10010011000", "10010001100", "10001001100",
        "10011001000", "10011000100", "10001100100", "11001001000", "11001000100", "11000100100",
        "10110011100", "10011011100", "10011001110", "10111001100", "10011101100", "10011100110",
        "11001110010", "11001011100", "11001001110", "11011100100", "11001110100", "11101101110",
        "11101001100", "11100101100", "11100100110", "11101100100", "11100110100", "11100110010",
        "11011011000", "11011000110", "11000110110", "10100011000", "10001011000", "10001000110",
        "10110001000", "10001101000", "10001100010", "11010001000", "11000101000", "11000100010",
        "10110111000", "10110001110", "10001101110", "10111011000", "10111000110", "10001110110",
        "11101110110", "11010001110", "11000101110", "11011101000", "11011100010", "11011101110",
        "11101011000", "11101000110", "11100010110", "11101101000", "11101100010", "11100011010",
        "11101111010", "11001000010", "11110001010", "10100110000", "10100001100", "10010110000",
        "10010000110", "10000101100", "10000100110", "10110010000", "10110000100", "10011010000",
        "10011000010", "10000110100", "10000110010", "11000010010", "11001010000", "11110111010",
        "11000010100", "10001111010", "10100111100", "10010111100", "10010011110", "10111100100",
        "10011110100", "10011110010", "11110100100", "11110010100", "11110010010", "11011011110",
        "11011110110", "11110110110", "10101111000", "10100011110", "10001011110", "10111101000",
        "10111100010", "11110101000", "11110100010", "10111011110", "10111101110", "11101011110",
        "11110101110", "11010000100", "11010010000", "11010011100", "1100011101011",
    )

    fun generateCode128Bitmap(data: String, heightPx: Int = 140, modulePx: Int = 3): Bitmap {
        val safe = data.filter { it.code in 32..126 }.ifEmpty { "0000" }.take(40)
        val startCode = 104 // Start B
        var checksum = startCode
        val bits = StringBuilder(CODE128_PATTERNS[startCode])
        safe.forEachIndexed { idx, ch ->
            val v = ch.code - 32
            checksum += v * (idx + 1)
            bits.append(CODE128_PATTERNS[v])
        }
        bits.append(CODE128_PATTERNS[checksum % 103])
        bits.append(CODE128_PATTERNS[106]) // Stop

        val quiet = 10
        val w = (bits.length + quiet * 2) * modulePx
        val bmp = Bitmap.createBitmap(w, heightPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val p = Paint().apply { color = Color.parseColor("#1F242D") }
        val textH = 26f
        for (i in bits.indices) {
            if (bits[i] == '1') {
                val x = (i + quiet) * modulePx.toFloat()
                c.drawRect(x, 8f, x + modulePx, heightPx - textH, p)
            }
        }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F242D")
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        c.drawText(safe, w / 2f, heightPx - 6f, tp)
        return bmp
    }

    // GF(256) tables for QR Reed-Solomon ECC (primitive poly 0x11D)
    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) gfExp[i] = gfExp[i - 255]
    }

    private fun gfMul(a: Int, b: Int): Int = if (a == 0 || b == 0) 0 else gfExp[gfLog[a] + gfLog[b]]

    private fun rsGenerator(ecLen: Int): IntArray {
        var g = intArrayOf(1)
        for (i in 0 until ecLen) {
            val next = IntArray(g.size + 1)
            val root = gfExp[i]
            for (j in g.indices) {
                next[j] = next[j] xor g[j]
                next[j + 1] = next[j + 1] xor gfMul(g[j], root)
            }
            g = next
        }
        return g
    }

    private fun rsCompute(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGenerator(ecLen)
        val buf = IntArray(data.size + ecLen)
        data.copyInto(buf)
        for (i in data.indices) {
            val factor = buf[i]
            if (factor != 0) {
                for (j in 1 until gen.size) buf[i + j] = buf[i + j] xor gfMul(gen[j], factor)
            }
        }
        return buf.copyOfRange(data.size, buf.size)
    }

    // Version specs for ECC Level M (single block up to v3; v4 uses 2 blocks of 32 data / 18 ec)
    private data class QrSpec(val ver: Int, val size: Int, val dataBytes: Int, val ecBytesPerBlock: Int, val blocks: Int, val align: Int?)

    private val QR_SPECS = listOf(
        QrSpec(1, 21, 16, 10, 1, null),
        QrSpec(2, 25, 28, 16, 1, 18),
        QrSpec(3, 29, 44, 26, 1, 22),
        QrSpec(4, 33, 64, 18, 2, 26),
    )

    fun generateQrBitmap(payload: String, modulePx: Int = 9): Bitmap {
        val raw = payload.ifBlank { "WordDoc" }.toByteArray(Charsets.UTF_8)
        val spec = QR_SPECS.firstOrNull { raw.size <= it.dataBytes - 2 } ?: QR_SPECS.last()
        val usable = raw.copyOf(minOf(raw.size, spec.dataBytes - 2))

        val bits = mutableListOf<Int>()
        fun pushBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        // Byte mode indicator (0100) + 8-bit length
        pushBits(0b0100, 4)
        pushBits(usable.size, 8)
        usable.forEach { pushBits(it.toInt() and 0xFF, 8) }
        // Terminator
        val maxBits = spec.dataBytes * 8
        repeat(minOf(4, maxBits - bits.size)) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val dataBytes = IntArray(spec.dataBytes)
        var byteIdx = 0
        var i = 0
        while (i < bits.size && byteIdx < dataBytes.size) {
            var b = 0
            for (k in 0 until 8) b = (b shl 1) or bits[i + k]
            dataBytes[byteIdx++] = b
            i += 8
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (byteIdx < dataBytes.size) {
            dataBytes[byteIdx++] = padBytes[padIdx % 2]
            padIdx++
        }

        // Split into RS blocks & interleave
        val blockSize = spec.dataBytes / spec.blocks
        val dBlocks = Array(spec.blocks) { bi -> dataBytes.copyOfRange(bi * blockSize, (bi + 1) * blockSize) }
        val eBlocks = Array(spec.blocks) { bi -> rsCompute(dBlocks[bi], spec.ecBytesPerBlock) }
        val finalBytes = mutableListOf<Int>()
        for (idx in 0 until blockSize) for (bi in 0 until spec.blocks) finalBytes.add(dBlocks[bi][idx])
        for (idx in 0 until spec.ecBytesPerBlock) for (bi in 0 until spec.blocks) finalBytes.add(eBlocks[bi][idx])

        val streamBits = mutableListOf<Boolean>()
        finalBytes.forEach { b -> for (k in 7 downTo 0) streamBits.add(((b ushr k) and 1) == 1) }

        val n = spec.size
        val modules = Array(n) { BooleanArray(n) }
        val reserved = Array(n) { BooleanArray(n) }

        fun setMod(r: Int, c: Int, dark: Boolean, lock: Boolean = true) {
            if (r in 0 until n && c in 0 until n) {
                modules[r][c] = dark
                if (lock) reserved[r][c] = true
            }
        }

        fun drawFinder(tr: Int, tc: Int) {
            for (r in -1..7) for (c in -1..7) {
                val dark = r in 0..6 && c in 0..6 && (
                    r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4)
                    )
                setMod(tr + r, tc + c, dark)
            }
        }
        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        spec.align?.let { ac ->
            for (r in -2..2) for (c in -2..2) {
                val dark = maxOf(kotlin.math.abs(r), kotlin.math.abs(c)) != 1
                setMod(ac + r, ac + c, dark)
            }
        }
        for (k in 8 until n - 8) {
            setMod(6, k, k % 2 == 0)
            setMod(k, 6, k % 2 == 0)
        }
        setMod(4 * spec.ver + 9, 8, true) // Dark module

        // Reserve format info cells
        for (k in 0..8) {
            reserved[8][k] = true; reserved[k][8] = true
            if (k < 8) { reserved[8][n - 1 - k] = true; reserved[n - 1 - k][8] = true }
        }

        // Place data bits (zigzag) + mask 0 ((r + c) % 2 == 0)
        var bitPtr = 0
        var col = n - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (n - 1 downTo 0) else (0 until n)
            for (r in rows) {
                for (dx in 0..1) {
                    val c = col - dx
                    if (!reserved[r][c]) {
                        val rawBit = if (bitPtr < streamBits.size) streamBits[bitPtr++] else false
                        val masked = if ((r + c) % 2 == 0) !rawBit else rawBit
                        modules[r][c] = masked
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Format info for ECC M (00) + Mask 0 (000) -> BCH masked value = 0x5412
        val fmt = 0x5412
        for (k in 0..5) setMod(8, k, ((fmt ushr (14 - k)) and 1) == 1)
        setMod(8, 7, ((fmt ushr 8) and 1) == 1)
        setMod(8, 8, ((fmt ushr 7) and 1) == 1)
        setMod(7, 8, ((fmt ushr 6) and 1) == 1)
        for (k in 0..5) setMod(5 - k, 8, ((fmt ushr (5 - k)) and 1) == 1)

        for (k in 0..7) setMod(n - 1 - k, 8, ((fmt ushr (14 - k)) and 1) == 1)
        for (k in 0..7) setMod(8, n - 8 + k, ((fmt ushr (7 - k)) and 1) == 1)

        val quiet = 4
        val px = (n + quiet * 2) * modulePx
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply { color = Color.parseColor("#1F242D") }
        for (r in 0 until n) for (c in 0 until n) {
            if (modules[r][c]) {
                val x = (c + quiet) * modulePx.toFloat()
                val y = (r + quiet) * modulePx.toFloat()
                canvas.drawRect(x, y, x + modulePx, y + modulePx, paint)
            }
        }
        return bmp
    }
}
