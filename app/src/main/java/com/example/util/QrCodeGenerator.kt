package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.abs

object QrCodeGenerator {
    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11d
        }
        for (i in 255 until 512) {
            gfExp[i] = gfExp[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return gfExp[gfLog[a] + gfLog[b]]
    }

    private fun rsGenerator(ecLen: Int): IntArray {
        var poly = intArrayOf(1)
        for (i in 0 until ecLen) {
            val next = IntArray(poly.size + 1)
            val factor = gfExp[i]
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMul(poly[j], factor)
            }
            poly = next
        }
        return poly
    }

    private fun rsCompute(data: IntArray, ecLen: Int): IntArray {
        val gen = rsGenerator(ecLen)
        val res = IntArray(data.size + ecLen)
        System.arraycopy(data, 0, res, 0, data.size)
        for (i in data.indices) {
            val coef = res[i]
            if (coef != 0) {
                for (j in gen.indices) {
                    res[i + j] = res[i + j] xor gfMul(gen[j], coef)
                }
            }
        }
        return res.copyOfRange(data.size, res.size)
    }

    private data class Spec(val ver: Int, val size: Int, val dataBytes: Int, val ecBytes: Int, val align: IntArray)

    private val specs = listOf(
        Spec(1, 21, 16, 10, intArrayOf()),
        Spec(2, 25, 28, 16, intArrayOf(18)),
        Spec(3, 29, 44, 26, intArrayOf(22))
    )

    private fun encodeBits(text: String, dataBytes: Int): IntArray {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val bits = ArrayList<Int>(dataBytes * 8)
        fun pushBits(valInt: Int, len: Int) {
            for (i in (len - 1) downTo 0) {
                bits.add((valInt shr i) and 1)
            }
        }
        pushBits(0b0100, 4)
        pushBits(bytes.size, 8)
        for (b in bytes) pushBits(b.toInt() and 0xFF, 8)
        val maxBits = dataBytes * 8
        var k = 0
        while (k < 4 && bits.size < maxBits) {
            bits.add(0)
            k++
        }
        while (bits.size % 8 != 0) bits.add(0)
        val pads = intArrayOf(0xEC, 0x11)
        var p = 0
        while (bits.size < maxBits) {
            pushBits(pads[p % 2], 8)
            p++
        }
        val out = IntArray(dataBytes)
        for (i in 0 until dataBytes) {
            var byteVal = 0
            for (b in 0 until 8) {
                byteVal = (byteVal shl 1) or bits[i * 8 + b]
            }
            out[i] = byteVal
        }
        return out
    }

    private fun formatBits(mask: Int): Int {
        val data = (0b00 shl 3) or mask
        var rem = data shl 10
        for (i in 4 downTo 0) {
            if (((rem shr (i + 10)) and 1) != 0) {
                rem = rem xor (0x537 shl i)
            }
        }
        return ((data shl 10) or rem) xor 0x5412
    }

    fun buildMatrix(text: String): Array<BooleanArray> {
        val rawBytes = text.toByteArray(Charsets.UTF_8)
        val spec = specs.firstOrNull { rawBytes.size + 2 <= it.dataBytes } ?: specs.last()
        val safeText = if (rawBytes.size + 2 > spec.dataBytes) text.take(spec.dataBytes - 2) else text
        val data = encodeBits(safeText, spec.dataBytes)
        val ec = rsCompute(data, spec.ecBytes)
        val allBytes = IntArray(data.size + ec.size)
        System.arraycopy(data, 0, allBytes, 0, data.size)
        System.arraycopy(ec, 0, allBytes, data.size, ec.size)

        val n = spec.size
        val mod = Array(n) { IntArray(n) { -1 } }
        val res = Array(n) { BooleanArray(n) }

        fun setMod(r: Int, c: Int, v: Boolean, isRes: Boolean = true) {
            if (r in 0 until n && c in 0 until n) {
                mod[r][c] = if (v) 1 else 0
                if (isRes) res[r][c] = true
            }
        }

        fun drawFinder(r0: Int, c0: Int) {
            for (r in -1..7) {
                for (c in -1..7) {
                    val inB = r in 0..6 && c in 0..6
                    val dark = inB && (r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4))
                    setMod(r0 + r, c0 + c, dark)
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, n - 7)
        drawFinder(n - 7, 0)

        for (a in spec.align) {
            for (r in -2..2) {
                for (c in -2..2) {
                    val dark = abs(r) == 2 || abs(c) == 2 || (r == 0 && c == 0)
                    setMod(a + r, a + c, dark)
                }
            }
        }

        for (i in 8 until (n - 8)) {
            setMod(6, i, i % 2 == 0)
            setMod(i, 6, i % 2 == 0)
        }
        setMod(n - 8, 8, true)

        for (i in 0 until 9) {
            if (i != 6) {
                res[8][i] = true
                res[i][8] = true
            }
        }
        for (i in 0 until 8) {
            res[8][n - 1 - i] = true
            res[n - 1 - i][8] = true
        }

        val mask = 2
        var bitIdx = 0
        val totalBits = allBytes.size * 8
        var up = true
        var col = n - 1
        while (col >= 1) {
            if (col == 6) col--
            for (step in 0 until n) {
                val r = if (up) n - 1 - step else step
                for (dc in 0 until 2) {
                    val c = col - dc
                    if (!res[r][c]) {
                        var bit = 0
                        if (bitIdx < totalBits) {
                            bit = (allBytes[bitIdx shr 3] shr (7 - (bitIdx and 7))) and 1
                            bitIdx++
                        }
                        if (c % 3 == 0) bit = bit xor 1
                        mod[r][c] = bit
                    }
                }
            }
            up = !up
            col -= 2
        }

        val fmt = formatBits(mask)
        for (i in 0 until 15) {
            val bit = ((fmt shr (14 - i)) and 1) == 1
            // Copy 1: around top-left finder
            when {
                i < 6 -> setMod(8, i, bit)
                i == 6 -> setMod(8, 7, bit)
                i == 7 -> setMod(8, 8, bit)
                i == 8 -> setMod(7, 8, bit)
                else -> setMod(14 - i, 8, bit)
            }
            // Copy 2: bottom-left vertical & top-right horizontal
            if (i < 7) {
                setMod(n - 1 - i, 8, bit)
            } else {
                setMod(8, n - 15 + i, bit)
            }
        }

        return Array(n) { r -> BooleanArray(n) { c -> mod[r][c] == 1 } }
    }

    fun toBitmap(text: String, pixelSize: Int = 360): Bitmap {
        val matrix = buildMatrix(text)
        val n = matrix.size
        val pad = 4
        val dim = n + pad * 2
        val bmp = Bitmap.createBitmap(pixelSize, pixelSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val cell = pixelSize.toFloat() / dim
        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c]) {
                    val left = (c + pad) * cell
                    val top = (r + pad) * cell
                    canvas.drawRect(left, top, left + cell, top + cell, paint)
                }
            }
        }
        return bmp
    }
}
