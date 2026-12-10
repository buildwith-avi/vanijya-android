package com.example.core.pdf

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Paired Bluetooth Classic device metadata shown in Printer Setup.
 */
data class PairedBluetoothPrinter(
    val name: String,
    val address: String,
    val isLikelyThermalPrinter: Boolean = false
)

/**
 * Result of a thermal Bluetooth print operation so callers can show clear messages
 * or gracefully fall back to the Android Print Framework / Share Sheet.
 */
sealed class ThermalPrintResult {
    data class Success(val bytesSent: Int, val printerName: String, val pagesPrinted: Int = 1) : ThermalPrintResult()
    data object BluetoothUnavailable : ThermalPrintResult()
    data object BluetoothDisabled : ThermalPrintResult()
    data object PermissionDenied : ThermalPrintResult()
    data object NoPrinterSelected : ThermalPrintResult()
    data class ConnectionFailed(val reason: String) : ThermalPrintResult()
}

/**
 * Offline Thermal ESC/POS Bitmap Raster & Bluetooth Classic SPP printing engine.
 *
 * Key design decision:
 * Rather than relying on printer-specific text code pages (which frequently garble the Indian
 * Rupee symbol `₹` and Hindi Devanagari script), every thermal receipt and test page is rendered
 * as a crisp high-contrast monochrome [Bitmap] using our bundled Noto Sans & Noto Sans Devanagari
 * fonts at exact thermal dot width (**384 px** for 58 mm, **576 px** for 80 mm) and sent using
 * standard ESC/POS raster bit-image commands (`GS v 0`).
 */
object ThermalEscPosPrinter {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    const val WIDTH_PX_58MM: Int = 384
    const val WIDTH_PX_80MM: Int = 576

    private const val RASTER_BAND_MAX_HEIGHT_PX = 240
    private const val BT_CHUNK_SIZE = 1024

    fun targetDotWidthPx(paperWidthMm: Int): Int =
        if (paperWidthMm <= 58) WIDTH_PX_58MM else WIDTH_PX_80MM

    fun requiredBluetoothPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }

    fun hasBluetoothPermissions(context: Context): Boolean {
        val perms = requiredBluetoothPermissions()
        return perms.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun getBluetoothAdapter(context: Context): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        @Suppress("DEPRECATION")
        return mgr?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    fun isBluetoothEnabled(context: Context): Boolean =
        runCatching { getBluetoothAdapter(context)?.isEnabled == true }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    fun listPairedPrinters(context: Context): List<PairedBluetoothPrinter> {
        if (!hasBluetoothPermissions(context)) return emptyList()
        val adapter = getBluetoothAdapter(context) ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val keywords = listOf("print", "pos", "thermal", "mpt", "rpp", "xp-", "epson", "tvs", "bluprints", "ngX", "sunmi", "58", "80")
        return bonded.map { dev ->
            val rawName = runCatching { dev.name }.getOrNull().orEmpty().ifBlank { "Bluetooth Device" }
            val addr = runCatching { dev.address }.getOrNull().orEmpty()
            val likely = keywords.any { kw -> rawName.contains(kw, ignoreCase = true) }
            PairedBluetoothPrinter(name = rawName, address = addr, isLikelyThermalPrinter = likely)
        }
            .filter { it.address.isNotBlank() }
            .sortedWith(compareByDescending<PairedBluetoothPrinter> { it.isLikelyThermalPrinter }.thenBy { it.name.lowercase(Locale.ENGLISH) })
    }

    /**
     * Renders every page of [pdfFile] into monochrome-ready white-backed [Bitmap]s at exact
     * thermal dot width (`384 px` for 58 mm, `576 px` for 80 mm).
     */
    fun renderPdfToThermalBitmaps(
        pdfFile: File,
        paperWidthMm: Int = 80,
        maxPages: Int = 12
    ): List<Bitmap> {
        val bitmaps = ArrayList<Bitmap>()
        if (!pdfFile.exists()) return bitmaps
        val targetW = targetDotWidthPx(paperWidthMm)
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount.coerceAtMost(maxPages)
            for (i in 0 until pageCount) {
                val page = renderer.openPage(i)
                try {
                    val scale = targetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                    val targetH = (page.height * scale).roundToInt().coerceIn(64, 4096)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    bitmaps.add(trimBottomWhitespace(bmp))
                } finally {
                    page.close()
                }
            }
        } catch (_: Throwable) {
            // Return rendered pages so far
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
        return bitmaps
    }

    /**
     * Trims excess blank white paper at the bottom of a rendered thermal page while retaining a clean 20px footer margin.
     */
    internal fun trimBottomWhitespace(source: Bitmap, threshold: Int = 245, padBottomPx: Int = 20): Bitmap {
        val w = source.width
        val h = source.height
        val row = IntArray(w)
        var lastDarkRow = -1
        for (y in h - 1 downTo 0) {
            source.getPixels(row, 0, w, 0, y, w, 1)
            var foundDark = false
            for (x in 0 until w) {
                val c = row[x]
                val lum = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
                if (lum < threshold) {
                    foundDark = true
                    break
                }
            }
            if (foundDark) {
                lastDarkRow = y
                break
            }
        }
        if (lastDarkRow < 0) return source
        val croppedH = (lastDarkRow + 1 + padBottomPx).coerceIn(48, h)
        if (croppedH >= h - 8) return source
        val trimmed = Bitmap.createBitmap(source, 0, 0, w, croppedH)
        source.recycle()
        return trimmed
    }

    /**
     * Builds a crisp self-test thermal receipt bitmap using bundled Noto Sans & Noto Sans Devanagari
     * so both `₹` (Rupee) and Hindi text render cleanly without depending on printer code pages.
     */
    fun renderTestReceiptBitmap(
        context: Context,
        firmName: String,
        paperWidthMm: Int = 80
    ): Bitmap {
        val widthPx = targetDotWidthPx(paperWidthMm)
        val is58 = paperWidthMm <= 58
        val fonts = VanijyaPdfFonts(context)
        val pad = if (is58) 12f else 18f
        val innerW = (widthPx - pad * 2f).toInt().coerceAtLeast(120)

        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        val lines = listOf(
            Triple(firmName.ifBlank { "Vanijya Business Vault" }, if (is58) 26f else 32f, true),
            Triple("THERMAL PRINTER TEST (${if (is58) "58 mm" else "80 mm"})", if (is58) 18f else 22f, true),
            Triple(dateStr, if (is58) 16f else 20f, false),
            Triple("--------------------------------", if (is58) 16f else 20f, false),
            Triple("Sample Item x 2          ₹1,234.50", if (is58) 18f else 22f, true),
            Triple("GST 18% Included           ₹188.31", if (is58) 16f else 20f, false),
            Triple("GRAND TOTAL              ₹1,234.50", if (is58) 20f else 25f, true),
            Triple("--------------------------------", if (is58) 16f else 20f, false),
            Triple("धन्यवाद • Vanijya Offline Billing", if (is58) 18f else 22f, true),
            Triple("Printer Raster Test OK", if (is58) 16f else 20f, false)
        )

        val layouts = lines.map { (text, size, bold) ->
            val paint = fonts.createTextPaint(size, Color.BLACK, bold, text)
            StaticLayout.Builder.obtain(text, 0, text.length, paint, innerW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.15f)
                .setIncludePad(false)
                .build()
        }

        val totalH = (pad * 2f + layouts.sumOf { it.height + 8 } + 24f).roundToInt().coerceAtLeast(180)
        val bmp = Bitmap.createBitmap(widthPx, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(8f, 5f), 0f)
        }
        canvas.drawLine(pad, 6f, widthPx - pad, 6f, borderPaint)

        var y = pad + 4f
        layouts.forEach { layout ->
            canvas.save()
            canvas.translate(pad, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 8f
        }
        canvas.drawLine(pad, totalH - 10f, widthPx - pad, totalH - 10f, borderPaint)
        return bmp
    }

    /**
     * Converts a [Bitmap] into standard **ESC/POS `GS v 0`** raster bit-image command bytes:
     * - `ESC @` (printer initialize)
     * - One or more `GS v 0` (`1D 76 30 00 xL xH yL yH [packed 1-bit monochrome pixels]`) bands
     * - Line feed (`ESC d 4`) + optional partial paper cut (`GS V 66 0`)
     *
     * Uses luminance thresholding + crisp monochrome packing (MSB-first, 1 = black dot, 0 = white).
     */
    fun encodeBitmapToEscPosRaster(
        bitmap: Bitmap,
        threshold: Int = 180,
        feedLines: Int = 4,
        autoCut: Boolean = true
    ): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val widthBytes = (width + 7) / 8
        val out = ByteArrayOutputStream(widthBytes * height + 128)

        // ESC @ : Initialize printer
        out.write(0x1B)
        out.write(0x40)

        val rowPixels = IntArray(width)
        var bandTop = 0
        while (bandTop < height) {
            val bandHeight = minOf(RASTER_BAND_MAX_HEIGHT_PX, height - bandTop)

            // GS v 0 m xL xH yL yH  (m = 0 -> normal 1x1 dot density)
            out.write(0x1D)
            out.write(0x76)
            out.write(0x30)
            out.write(0x00)
            out.write(widthBytes and 0xFF)
            out.write((widthBytes ushr 8) and 0xFF)
            out.write(bandHeight and 0xFF)
            out.write((bandHeight ushr 8) and 0xFF)

            val rowBytes = ByteArray(widthBytes)
            for (dy in 0 until bandHeight) {
                bitmap.getPixels(rowPixels, 0, width, 0, bandTop + dy, width, 1)
                rowBytes.fill(0)
                for (x in 0 until width) {
                    val c = rowPixels[x]
                    val alpha = Color.alpha(c)
                    val lum = if (alpha < 64) {
                        255
                    } else {
                        (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
                    }
                    if (lum < threshold) {
                        val byteIdx = x ushr 3
                        val bitMask = 0x80 ushr (x and 7)
                        rowBytes[byteIdx] = (rowBytes[byteIdx].toInt() or bitMask).toByte()
                    }
                }
                out.write(rowBytes)
            }
            bandTop += bandHeight
        }

        // ESC d n : Print and feed n lines
        if (feedLines > 0) {
            out.write(0x1B)
            out.write(0x64)
            out.write(feedLines.coerceIn(1, 10))
        }

        // GS V 66 0 : Partial paper cut (supported by 80mm/58mm auto-cutter printers, ignored safely by tear-bar printers)
        if (autoCut) {
            out.write(0x1D)
            out.write(0x56)
            out.write(0x42)
            out.write(0x00)
        }

        return out.toByteArray()
    }

    /**
     * Streams ESC/POS bytes to a paired Bluetooth Classic SPP printer at [deviceAddress].
     * Must be called on a background/IO dispatcher.
     */
    @SuppressLint("MissingPermission")
    fun sendEscPosOverBluetooth(
        context: Context,
        deviceAddress: String,
        printerName: String,
        escPosBytes: ByteArray,
        pagesCount: Int = 1
    ): ThermalPrintResult {
        if (deviceAddress.isBlank()) return ThermalPrintResult.NoPrinterSelected
        if (!hasBluetoothPermissions(context)) return ThermalPrintResult.PermissionDenied
        val adapter = getBluetoothAdapter(context) ?: return ThermalPrintResult.BluetoothUnavailable
        if (!adapter.isEnabled) return ThermalPrintResult.BluetoothDisabled

        return try {
            val device = adapter.getRemoteDevice(deviceAddress)
            runCatching { adapter.cancelDiscovery() }
            val socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.use { rfcomm ->
                rfcomm.connect()
                val os = rfcomm.outputStream
                var offset = 0
                while (offset < escPosBytes.size) {
                    val len = minOf(BT_CHUNK_SIZE, escPosBytes.size - offset)
                    os.write(escPosBytes, offset, len)
                    os.flush()
                    offset += len
                    if (offset < escPosBytes.size) {
                        runCatching { Thread.sleep(15L) }
                    }
                }
                runCatching { Thread.sleep(180L) }
            }
            ThermalPrintResult.Success(
                bytesSent = escPosBytes.size,
                printerName = printerName.ifBlank { deviceAddress },
                pagesPrinted = pagesCount
            )
        } catch (t: Throwable) {
            ThermalPrintResult.ConnectionFailed(t.message?.take(120) ?: "Unable to connect to printer")
        }
    }

    /**
     * Renders [pdfFile] to monochrome thermal bitmaps, converts to ESC/POS raster bytes, and prints
     * over Bluetooth Classic SPP. Recycles all bitmaps immediately after encoding.
     */
    fun printPdfToBluetoothThermal(
        context: Context,
        pdfFile: File,
        deviceAddress: String,
        printerName: String,
        paperWidthMm: Int = 80
    ): ThermalPrintResult {
        if (deviceAddress.isBlank()) return ThermalPrintResult.NoPrinterSelected
        if (!hasBluetoothPermissions(context)) return ThermalPrintResult.PermissionDenied
        val adapter = getBluetoothAdapter(context) ?: return ThermalPrintResult.BluetoothUnavailable
        if (!adapter.isEnabled) return ThermalPrintResult.BluetoothDisabled

        val bitmaps = renderPdfToThermalBitmaps(pdfFile, paperWidthMm)
        if (bitmaps.isEmpty()) {
            return ThermalPrintResult.ConnectionFailed("Could not render PDF pages for thermal printing")
        }
        val combined = ByteArrayOutputStream()
        try {
            bitmaps.forEachIndexed { idx, bmp ->
                val isLast = idx == bitmaps.lastIndex
                val bytes = encodeBitmapToEscPosRaster(
                    bitmap = bmp,
                    feedLines = if (isLast) 4 else 1,
                    autoCut = isLast
                )
                combined.write(bytes)
                bmp.recycle()
            }
        } catch (t: Throwable) {
            bitmaps.forEach { if (!it.isRecycled) it.recycle() }
            return ThermalPrintResult.ConnectionFailed(t.message ?: "Raster encoding failed")
        }

        return sendEscPosOverBluetooth(
            context = context,
            deviceAddress = deviceAddress,
            printerName = printerName,
            escPosBytes = combined.toByteArray(),
            pagesCount = bitmaps.size
        )
    }

    /**
     * Sends a monochrome test receipt (verifying `₹` and Hindi rendering) to the selected Bluetooth thermal printer.
     */
    fun printTestReceipt(
        context: Context,
        firmName: String,
        deviceAddress: String,
        printerName: String,
        paperWidthMm: Int = 80
    ): ThermalPrintResult {
        val bmp = renderTestReceiptBitmap(context, firmName, paperWidthMm)
        val bytes = try {
            encodeBitmapToEscPosRaster(bmp, feedLines = 4, autoCut = true)
        } finally {
            bmp.recycle()
        }
        return sendEscPosOverBluetooth(
            context = context,
            deviceAddress = deviceAddress,
            printerName = printerName,
            escPosBytes = bytes,
            pagesCount = 1
        )
    }
}
