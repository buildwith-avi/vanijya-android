package com.example.core.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin 100% offline QR Code encoder (ISO/IEC 18004, Byte Mode, ECC Level M, Versions 1..8)
 * tailored for Indian UPI Payment URIs embedded directly into Vanijya PDF invoices.
 *
 * Zero network calls, zero external libraries, deterministic output for unit/Robolectric tests.
 */
object UpiQrCodeGenerator {

    fun buildUpiPaymentUri(
        upiId: String,
        businessName: String,
        amountRupees: String,
        docNumber: String
    ): String {
        val cleanPa = upiId.trim()
        val cleanPn = encodeUriParam(businessName.trim().ifBlank { "Vanijya" }.take(36))
        val cleanAm = amountRupees.trim()
        val cleanTn = encodeUriParam("Inv ${docNumber.trim()}".take(32))
        return buildString {
            append("upi://pay?pa=").append(cleanPa)
            append("&pn=").append(cleanPn)
            if (cleanAm.isNotBlank() && cleanAm != "0.00" && cleanAm != "0") {
                append("&am=").append(cleanAm)
            }
            append("&cu=INR")
            if (cleanTn.isNotBlank()) {
                append("&tn=").append(cleanTn)
            }
        }
    }

    private fun encodeUriParam(value: String): String =
        runCatching { URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20") }
            .getOrDefault(value.replace(" ", "%20"))

    /**
     * Generates a crisp monochrome QR bitmap (black modules on white background with 2-module quiet zone).
     */
    fun generateQrBitmap(content: String, sizePx: Int = 220): Bitmap {
        val matrix = encodeByteModeQr(content)
        val dim = matrix.size
        val quiet = 2
        val totalModules = dim + quiet * 2
        val safeSize = sizePx.coerceAtLeast(totalModules)
        val pixels = IntArray(safeSize * safeSize) { Color.WHITE }
        val moduleSize = safeSize.toFloat() / totalModules.toFloat()
        for (r in 0 until dim) {
            for (c in 0 until dim) {
                if (matrix[r][c]) {
                    val x0 = ((c + quiet) * moduleSize).toInt().coerceIn(0, safeSize)
                    val x1 = (((c + quiet + 1) * moduleSize).toInt()).coerceIn(x0, safeSize)
                    val y0 = ((r + quiet) * moduleSize).toInt().coerceIn(0, safeSize)
                    val y1 = (((r + quiet + 1) * moduleSize).toInt()).coerceIn(y0, safeSize)
                    for (py in y0 until y1) {
                        val rowOffset = py * safeSize
                        for (px in x0 until x1) {
                            pixels[rowOffset + px] = Color.BLACK
                        }
                    }
                }
            }
        }
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, safeSize, 0, 0, safeSize, safeSize)
        return bitmap
    }

    /**
     * Draws a crisp vector QR code directly onto a PDF Canvas inside [targetRect] (zero bitmap blur!).
     */
    fun drawQrOnCanvas(canvas: Canvas, content: String, targetRect: RectF) {
        val matrix = encodeByteModeQr(content)
        drawMatrixToCanvas(canvas, matrix, targetRect)
    }

    private fun drawMatrixToCanvas(canvas: Canvas, matrix: Array<BooleanArray>, rect: RectF) {
        val dim = matrix.size
        val quiet = 2
        val total = dim + quiet * 2
        val bgPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val fgPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        canvas.drawRect(rect, bgPaint)
        val moduleSize = minOf(rect.width(), rect.height()) / total.toFloat()
        val offsetX = rect.left + (rect.width() - moduleSize * total) / 2f
        val offsetY = rect.top + (rect.height() - moduleSize * total) / 2f
        for (r in 0 until dim) {
            for (c in 0 until dim) {
                if (matrix[r][c]) {
                    val left = offsetX + (c + quiet) * moduleSize
                    val top = offsetY + (r + quiet) * moduleSize
                    canvas.drawRect(left, top, left + moduleSize + 0.12f, top + moduleSize + 0.12f, fgPaint)
                }
            }
        }
    }

    // Version table for ECC Level M: (version, totalDataCodewords, ecCodewordsPerBlock, numBlocksGroup1, dataPerBlockG1, numBlocksGroup2, dataPerBlockG2)
    private data class QrVersionSpec(
        val version: Int,
        val totalDataCodewords: Int,
        val ecPerBlock: Int,
        val blocksG1: Int,
        val dataG1: Int,
        val blocksG2: Int = 0,
        val dataG2: Int = 0
    )

    private val versionSpecsM = listOf(
        QrVersionSpec(1, 16, 10, 1, 16),
        QrVersionSpec(2, 28, 16, 1, 28),
        QrVersionSpec(3, 44, 26, 1, 44),
        QrVersionSpec(4, 64, 18, 2, 32),
        QrVersionSpec(5, 86, 24, 2, 43),
        QrVersionSpec(6, 108, 16, 4, 27),
        QrVersionSpec(7, 124, 18, 4, 31),
        QrVersionSpec(8, 154, 22, 2, 38, 2, 39),
        QrVersionSpec(9, 182, 22, 3, 36, 2, 37)
    )

    private val alignmentCenters = mapOf(
        1 to intArrayOf(),
        2 to intArrayOf(6, 18),
        3 to intArrayOf(6, 22),
        4 to intArrayOf(6, 26),
        5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34),
        7 to intArrayOf(6, 22, 38),
        8 to intArrayOf(6, 24, 42),
        9 to intArrayOf(6, 26, 46)
    )

    internal fun encodeByteModeQr(text: String): Array<BooleanArray> {
        val rawBytes = text.toByteArray(StandardCharsets.UTF_8)
        val bytes = if (rawBytes.size > 179) rawBytes.copyOf(179) else rawBytes
        // Byte mode header = 4 bits (0100) + 8 bits (length for v1..9) + data bytes + 4-bit terminator
        val spec = versionSpecsM.firstOrNull { bytes.size + 2 <= it.totalDataCodewords }
            ?: versionSpecsM.last()

        val dataCodewords = buildDataCodewords(bytes, spec.totalDataCodewords)
        val finalCodewords = interleaveAndAddEcc(dataCodewords, spec)

        val size = spec.version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        placeFunctionPatterns(spec.version, modules, isFunction)
        placeDataBits(finalCodewords, modules, isFunction)

        // Apply Mask Pattern 0: (row + col) % 2 == 0 (clean, balanced)
        val maskPattern = 0
        for (r in 0 until size) {
            for (c in 0 until size) {
                if (!isFunction[r][c] && ((r + c) % 2 == 0)) {
                    modules[r][c] = !modules[r][c]
                }
            }
        }
        placeFormatInfo(maskPattern, modules)
        if (spec.version >= 7) {
            placeVersionInfo(spec.version, modules)
        }
        return modules
    }

    private fun buildDataCodewords(data: ByteArray, capacity: Int): ByteArray {
        val bits = ArrayList<Int>(capacity * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in (count - 1) downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }
        appendBits(0b0100, 4) // Byte mode indicator
        appendBits(data.size, 8) // Character count indicator (v1..9)
        for (b in data) {
            appendBits(b.toInt() and 0xFF, 8)
        }
        val capBits = capacity * 8
        val terminator = minOf(4, capBits - bits.size)
        repeat(terminator) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val out = ByteArray(capacity)
        var byteIdx = 0
        var bitIdx = 0
        while (bitIdx < bits.size && byteIdx < capacity) {
            var v = 0
            for (k in 0 until 8) {
                v = (v shl 1) or bits[bitIdx + k]
            }
            out[byteIdx++] = v.toByte()
            bitIdx += 8
        }
        val padBytes = intArrayOf(0xEC, 0x11)
        var padTurn = 0
        while (byteIdx < capacity) {
            out[byteIdx++] = padBytes[padTurn % 2].toByte()
            padTurn++
        }
        return out
    }

    private fun interleaveAndAddEcc(data: ByteArray, spec: QrVersionSpec): ByteArray {
        val dataBlocks = ArrayList<ByteArray>()
        val ecBlocks = ArrayList<ByteArray>()
        var offset = 0
        repeat(spec.blocksG1) {
            val block = data.copyOfRange(offset, offset + spec.dataG1)
            offset += spec.dataG1
            dataBlocks.add(block)
            ecBlocks.add(computeReedSolomon(block, spec.ecPerBlock))
        }
        repeat(spec.blocksG2) {
            val block = data.copyOfRange(offset, offset + spec.dataG2)
            offset += spec.dataG2
            dataBlocks.add(block)
            ecBlocks.add(computeReedSolomon(block, spec.ecPerBlock))
        }
        val maxDataLen = maxOf(spec.dataG1, spec.dataG2)
        val result = ArrayList<Byte>(data.size + spec.ecPerBlock * (spec.blocksG1 + spec.blocksG2))
        for (i in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (i < block.size) result.add(block[i])
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                if (i < ec.size) result.add(ec[i])
            }
        }
        return result.toByteArray()
    }

    // GF(256) arithmetic with primitive polynomial x^8 + x^4 + x^3 + x^2 + 1 (0x11D)
    private fun gfMultiply(a: Int, b: Int): Int {
        var x = a
        var y = b
        var res = 0
        repeat(8) {
            if ((y and 1) != 0) res = res xor x
            val hi = x and 0x80
            x = (x shl 1) and 0xFF
            if (hi != 0) x = x xor 0x1D
            y = y ushr 1
        }
        return res
    }

    private fun rsGeneratorPoly(degree: Int): IntArray {
        var poly = intArrayOf(1)
        var root = 1
        for (i in 0 until degree) {
            val next = IntArray(poly.size + 1)
            for (j in poly.indices) {
                next[j] = next[j] xor poly[j]
                next[j + 1] = next[j + 1] xor gfMultiply(poly[j], root)
            }
            poly = next
            root = gfMultiply(root, 2)
        }
        return poly
    }

    private fun computeReedSolomon(data: ByteArray, ecCount: Int): ByteArray {
        val gen = rsGeneratorPoly(ecCount)
        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            for (j in 0 until ecCount - 1) {
                rem[j] = rem[j + 1] xor gfMultiply(gen[j + 1], factor)
            }
            rem[ecCount - 1] = gfMultiply(gen[ecCount], factor)
        }
        return ByteArray(ecCount) { rem[it].toByte() }
    }

    private fun placeFunctionPatterns(
        version: Int,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        val size = modules.size
        fun setFunc(r: Int, c: Int, dark: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = dark
                isFunction[r][c] = true
            }
        }

        // 3 Finder patterns + separators
        val finders = listOf(0 to 0, 0 to (size - 7), (size - 7) to 0)
        for ((fr, fc) in finders) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = fr + dr
                    val c = fc + dc
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dark = (dr in 0..6 && dc in 0..6) && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 || (dr in 2..4 && dc in 2..4)
                        )
                    setFunc(r, c, dark)
                }
            }
        }

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            if (!isFunction[6][i]) setFunc(6, i, dark)
            if (!isFunction[i][6]) setFunc(i, 6, dark)
        }

        // Alignment patterns
        val centers = alignmentCenters[version] ?: intArrayOf()
        for (cr in centers) {
            for (cc in centers) {
                if (isFunction[cr][cc]) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dist = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc))
                        setFunc(cr + dr, cc + dc, dist != 1)
                    }
                }
            }
        }

        // Reserve format info areas & dark module
        for (i in 0..8) {
            if (!isFunction[8][i]) isFunction[8][i] = true
            if (!isFunction[i][8]) isFunction[i][8] = true
        }
        for (i in 0..7) {
            isFunction[8][size - 1 - i] = true
            isFunction[size - 1 - i][8] = true
        }
        setFunc(size - 8, 8, true)

        // Reserve version info areas for v >= 7
        if (version >= 7) {
            for (r in 0..5) {
                for (c in (size - 11)..(size - 9)) {
                    isFunction[r][c] = true
                    isFunction[c][r] = true
                }
            }
        }
    }

    private fun placeDataBits(
        codewords: ByteArray,
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>
    ) {
        val size = modules.size
        var bitIndex = 0
        val totalBits = codewords.size * 8
        var upward = true
        var col = size - 1
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until size) {
                val row = if (upward) size - 1 - step else step
                for (dx in 0..1) {
                    val c = col - dx
                    if (!isFunction[row][c]) {
                        val dark = if (bitIndex < totalBits) {
                            val byteVal = codewords[bitIndex ushr 3].toInt() and 0xFF
                            ((byteVal ushr (7 - (bitIndex and 7))) and 1) != 0
                        } else {
                            false
                        }
                        modules[row][c] = dark
                        bitIndex++
                    }
                }
            }
            upward = !upward
            col -= 2
        }
    }

    private fun placeFormatInfo(maskPattern: Int, modules: Array<BooleanArray>) {
        val size = modules.size
        // ECC Level M = 00 (2 bits), maskPattern = 3 bits
        val data = (0b00 shl 3) or (maskPattern and 0x7)
        var rem = data
        repeat(10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412

        fun bit(i: Int): Boolean = ((bits ushr i) and 1) != 0

        for (i in 0..5) modules[i][8] = bit(i)
        modules[7][8] = bit(6)
        modules[8][8] = bit(7)
        modules[8][7] = bit(8)
        for (i in 9..14) modules[8][14 - i] = bit(i)

        for (i in 0..7) modules[8][size - 1 - i] = bit(i)
        for (i in 8..14) modules[size - 15 + i][8] = bit(i)
        modules[size - 8][8] = true
    }

    private fun placeVersionInfo(version: Int, modules: Array<BooleanArray>) {
        val size = modules.size
        var rem = version
        repeat(12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + (i % 3)
            val b = i / 3
            modules[a][b] = dark
            modules[b][a] = dark
        }
    }
}
