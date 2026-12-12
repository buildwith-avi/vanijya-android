package com.example.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Shared offline media processor for Business Logo and Authorised Signature assets.
 *
 * Guarantees:
 * - Processed assets are stored exclusively inside the app sandbox under
 *   `filesDir/company_media/<companyId>/` so `.vbk` backups and restores automatically carry them.
 * - Logos are centre-cropped to a square (or rounded square with transparent corners) and compressed.
 * - Signatures (drawn on pad or picked from an image) are converted to crisp transparent PNGs
 *   with white/near-white backgrounds removed, empty margins trimmed, and scaled to a standard size.
 * - Thermal receipt logos are converted to high-contrast 1-bit monochrome bitmaps via dithering.
 */
object CompanyMediaProcessor {

    const val LOGO_MAX_DIM_PX = 384
    const val SIGNATURE_TARGET_MAX_WIDTH_PX = 600
    const val SIGNATURE_TARGET_MAX_HEIGHT_PX = 240
    private const val SIGNATURE_TRIM_PAD_PX = 8

    fun companyMediaDir(context: Context, companyId: String): File {
        val safeId = companyId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }
        return File(File(context.filesDir, "company_media"), safeId).apply { mkdirs() }
    }

    /**
     * Creates a temporary camera capture file inside the already-allowlisted
     * `cacheDir/camera_receipts/` FileProvider directory and returns `(File, contentUri)`.
     * Callers MUST delete the temp file immediately after decoding.
     */
    fun createTempCameraCaptureTarget(context: Context): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera_receipts").apply { mkdirs() }
        val file = File(dir, "tmp_logo_capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    /**
     * Safely decodes a bitmap from a local file path, `file://`, or `content://` URI with
     * memory-safe subsampling so large camera photos never trigger OOM.
     */
    fun loadCompanyBitmapSafe(context: Context, uriOrPath: String?, maxDimPx: Int = 512): Bitmap? {
        val raw = uriOrPath?.trim().orEmpty()
        if (raw.isBlank()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = openStream(context, raw) ?: return null
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val maxSide = max(bounds.outWidth, bounds.outHeight)
            while (maxSide / (sampleSize * 2) >= maxDimPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = openStream(context, raw)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
                ?: return null
            scaleDownIfNeeded(decoded, maxDimPx)
        }.getOrNull()
    }

    fun decodeBitmapFromUri(context: Context, uri: Uri, maxDimPx: Int = 1024): Bitmap? =
        loadCompanyBitmapSafe(context, uri.toString(), maxDimPx)

    private fun openStream(context: Context, uriOrPath: String) =
        if (uriOrPath.startsWith("content://") || uriOrPath.startsWith("file://")) {
            context.contentResolver.openInputStream(Uri.parse(uriOrPath))
        } else {
            val file = File(uriOrPath)
            if (file.exists() && file.isFile) file.inputStream() else null
        }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimPx: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimPx) return bitmap
        val scale = maxDimPx.toFloat() / maxSide.toFloat()
        val w = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    /**
     * Centre-crops [source] into a square (optionally masked to a rounded square with transparent corners)
     * and scales it down to at most [maxDimPx] x [maxDimPx].
     */
    fun cropAndResizeLogo(
        source: Bitmap,
        roundedSquare: Boolean,
        maxDimPx: Int = LOGO_MAX_DIM_PX
    ): Bitmap {
        val side = min(source.width, source.height).coerceAtLeast(1)
        val srcLeft = (source.width - side) / 2
        val srcTop = (source.height - side) / 2
        val targetSize = min(side, maxDimPx).coerceAtLeast(64)

        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        out.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(out)
        val dstRect = RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat())
        val srcRect = Rect(srcLeft, srcTop, srcLeft + side, srcTop + side)
        if (roundedSquare) {
            val radius = targetSize * 0.20f
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(dstRect, radius, radius, maskPaint)
            val srcInPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            }
            canvas.drawBitmap(source, srcRect, dstRect, srcInPaint)
        } else {
            canvas.drawBitmap(source, srcRect, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        return out
    }

    /**
     * Crops, compresses, and persists the company logo into `filesDir/company_media/<companyId>/`.
     * Deletes previous logo files for that company so backup archives stay compact.
     */
    fun saveProcessedLogo(
        context: Context,
        companyId: String,
        source: Bitmap,
        roundedSquare: Boolean
    ): File {
        val processed = cropAndResizeLogo(source, roundedSquare = roundedSquare, maxDimPx = LOGO_MAX_DIM_PX)
        val dir = companyMediaDir(context, companyId)
        dir.listFiles()?.filter { it.name.startsWith("logo_") && it.name.endsWith(".png") }?.forEach {
            runCatching { it.delete() }
        }
        val outFile = File(dir, "logo_${System.currentTimeMillis()}.png")
        try {
            FileOutputStream(outFile).use { fos ->
                processed.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
        } finally {
            if (!processed.isRecycled) processed.recycle()
        }
        return outFile
    }

    /**
     * Removes white / near-white paper backgrounds from a signature image, applies smooth alpha
     * edge feathering, trims empty transparent margins, and scales to a standard crisp PNG size.
     */
    fun convertSignatureToTransparentPng(
        source: Bitmap,
        targetMaxWidthPx: Int = SIGNATURE_TARGET_MAX_WIDTH_PX,
        targetMaxHeightPx: Int = SIGNATURE_TARGET_MAX_HEIGHT_PX
    ): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1

        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                val c = pixels[rowOffset + x]
                val a = Color.alpha(c)
                if (a < 18) {
                    pixels[rowOffset + x] = Color.TRANSPARENT
                    continue
                }
                val r = Color.red(c)
                val g = Color.green(c)
                val b = Color.blue(c)
                val lum = (r * 299 + g * 587 + b * 114) / 1000
                val chroma = max(r, max(g, b)) - min(r, min(g, b))

                val newAlpha = when {
                    lum >= 232 && chroma <= 32 -> 0
                    lum >= 196 && chroma <= 28 -> {
                        val factor = ((232 - lum).toFloat() / 36f).coerceIn(0f, 1f)
                        (a * factor).roundToInt().coerceIn(0, 255)
                    }
                    else -> a
                }

                if (newAlpha <= 12) {
                    pixels[rowOffset + x] = Color.TRANSPARENT
                } else {
                    pixels[rowOffset + x] = Color.argb(newAlpha, r, g, b)
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val cleaned = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        cleaned.setPixels(pixels, 0, w, 0, 0, w, h)
        return trimAndScaleSignatureBitmap(
            cleaned = cleaned,
            minX = minX,
            minY = minY,
            maxX = maxX,
            maxY = maxY,
            targetMaxWidthPx = targetMaxWidthPx,
            targetMaxHeightPx = targetMaxHeightPx
        )
    }

    /**
     * Renders finger-drawn signature strokes (normalized or pixel coordinates on a canvas of
     * `[canvasWidthPx] x [canvasHeightPx]`) using smooth quadratic Bezier curves onto a transparent
     * PNG bitmap, trims empty margins, and scales to standard signature dimensions.
     */
    fun renderSignatureStrokesToBitmap(
        strokes: List<List<Pair<Float, Float>>>,
        canvasWidthPx: Int,
        canvasHeightPx: Int,
        strokeWidthPx: Float = 6.5f,
        inkColor: Int = Color.rgb(18, 36, 84)
    ): Bitmap {
        val w = canvasWidthPx.coerceIn(120, 1400)
        val h = canvasHeightPx.coerceIn(80, 800)
        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        raw.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(raw)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeWidth = strokeWidthPx
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.FILL
        }

        strokes.forEach { pts ->
            when {
                pts.isEmpty() -> Unit
                pts.size == 1 -> {
                    canvas.drawCircle(pts[0].first, pts[0].second, strokeWidthPx * 0.55f, dotPaint)
                }
                else -> {
                    val path = Path()
                    path.moveTo(pts[0].first, pts[0].second)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val cur = pts[i]
                        val midX = (prev.first + cur.first) / 2f
                        val midY = (prev.second + cur.second) / 2f
                        path.quadTo(prev.first, prev.second, midX, midY)
                    }
                    val last = pts.last()
                    path.lineTo(last.first, last.second)
                    canvas.drawPath(path, paint)
                }
            }
        }

        return trimTransparentMarginsAndScale(raw)
    }

    fun trimTransparentMarginsAndScale(
        source: Bitmap,
        targetMaxWidthPx: Int = SIGNATURE_TARGET_MAX_WIDTH_PX,
        targetMaxHeightPx: Int = SIGNATURE_TARGET_MAX_HEIGHT_PX
    ): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOffset = y * w
            for (x in 0 until w) {
                if (Color.alpha(pixels[rowOffset + x]) > 12) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return trimAndScaleSignatureBitmap(
            cleaned = source,
            minX = minX,
            minY = minY,
            maxX = maxX,
            maxY = maxY,
            targetMaxWidthPx = targetMaxWidthPx,
            targetMaxHeightPx = targetMaxHeightPx
        )
    }

    private fun trimAndScaleSignatureBitmap(
        cleaned: Bitmap,
        minX: Int,
        minY: Int,
        maxX: Int,
        maxY: Int,
        targetMaxWidthPx: Int,
        targetMaxHeightPx: Int
    ): Bitmap {
        val w = cleaned.width
        val h = cleaned.height
        val trimmed = if (maxX >= minX && maxY >= minY) {
            val cropLeft = (minX - SIGNATURE_TRIM_PAD_PX).coerceAtLeast(0)
            val cropTop = (minY - SIGNATURE_TRIM_PAD_PX).coerceAtLeast(0)
            val cropRight = (maxX + SIGNATURE_TRIM_PAD_PX + 1).coerceAtMost(w)
            val cropBottom = (maxY + SIGNATURE_TRIM_PAD_PX + 1).coerceAtMost(h)
            val cropW = (cropRight - cropLeft).coerceAtLeast(1)
            val cropH = (cropBottom - cropTop).coerceAtLeast(1)
            val sub = Bitmap.createBitmap(cleaned, cropLeft, cropTop, cropW, cropH)
            if (sub !== cleaned) cleaned.recycle()
            sub
        } else {
            cleaned
        }

        val scale = min(
            targetMaxWidthPx.toFloat() / trimmed.width.coerceAtLeast(1).toFloat(),
            targetMaxHeightPx.toFloat() / trimmed.height.coerceAtLeast(1).toFloat()
        ).coerceAtMost(1.0f)

        val outW = (trimmed.width * scale).roundToInt().coerceAtLeast(1)
        val outH = (trimmed.height * scale).roundToInt().coerceAtLeast(1)
        if (outW == trimmed.width && outH == trimmed.height) return trimmed
        val scaled = Bitmap.createScaledBitmap(trimmed, outW, outH, true)
        if (scaled !== trimmed) trimmed.recycle()
        return scaled
    }

    /**
     * Converts [source] into a transparent trimmed signature PNG (or saves an already-transparent
     * signature pad bitmap) inside `filesDir/company_media/<companyId>/`.
     */
    fun saveProcessedSignature(
        context: Context,
        companyId: String,
        source: Bitmap,
        alreadyTransparentPad: Boolean = false
    ): File {
        val processed = if (alreadyTransparentPad) {
            trimTransparentMarginsAndScale(source)
        } else {
            convertSignatureToTransparentPng(source)
        }
        val dir = companyMediaDir(context, companyId)
        dir.listFiles()?.filter { it.name.startsWith("signature_") && it.name.endsWith(".png") }?.forEach {
            runCatching { it.delete() }
        }
        val outFile = File(dir, "signature_${System.currentTimeMillis()}.png")
        try {
            FileOutputStream(outFile).use { fos ->
                processed.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
        } finally {
            if (!processed.isRecycled) processed.recycle()
        }
        return outFile
    }

    /**
     * Deletes any existing logo or signature file saved in the company sandbox when removed by user.
     */
    fun deleteSandboxFileIfOwned(context: Context, path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            val mediaRoot = File(context.filesDir, "company_media").canonicalFile
            if (file.exists() && file.canonicalPath.startsWith(mediaRoot.canonicalPath)) {
                file.delete()
            }
        }
    }

    /**
     * Converts any colour/transparent company logo into a crisp 1-bit monochrome bitmap
     * (pure black and white pixels only) via Floyd-Steinberg dithering for thermal receipt printing.
     */
    fun toMonochromeThermalBitmap(
        source: Bitmap,
        maxWidthPx: Int = 180,
        maxHeightPx: Int = 90
    ): Bitmap {
        val scale = min(
            maxWidthPx.toFloat() / source.width.coerceAtLeast(1).toFloat(),
            maxHeightPx.toFloat() / source.height.coerceAtLeast(1).toFloat()
        ).coerceAtMost(1.0f)
        val w = (source.width * scale).roundToInt().coerceAtLeast(16)
        val h = (source.height * scale).roundToInt().coerceAtLeast(16)

        val flattened = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(flattened)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(source, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))

        val pixels = IntArray(w * h)
        flattened.getPixels(pixels, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h) { idx ->
            val c = pixels[idx]
            (Color.red(c) * 0.299f + Color.green(c) * 0.587f + Color.blue(c) * 0.114f)
        }

        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val i = row + x
                val oldVal = lum[i]
                val newVal = if (oldVal < 156f) 0f else 255f
                val err = oldVal - newVal
                pixels[i] = if (newVal == 0f) Color.BLACK else Color.WHITE
                if (x + 1 < w) lum[i + 1] += err * (7f / 16f)
                if (y + 1 < h) {
                    if (x - 1 >= 0) lum[i + w - 1] += err * (3f / 16f)
                    lum[i + w] += err * (5f / 16f)
                    if (x + 1 < w) lum[i + w + 1] += err * (1f / 16f)
                }
            }
        }
        flattened.setPixels(pixels, 0, w, 0, 0, w, h)
        return flattened
    }

    /**
     * Computes an aspect-ratio-preserving [RectF] inside [box] (centered horizontally & vertically,
     * or bottom-aligned for signatures above the signatory line).
     */
    fun fitBitmapRect(
        bitmapWidth: Int,
        bitmapHeight: Int,
        box: RectF,
        alignBottom: Boolean = false
    ): RectF {
        val bw = bitmapWidth.coerceAtLeast(1).toFloat()
        val bh = bitmapHeight.coerceAtLeast(1).toFloat()
        val scale = min(box.width() / bw, box.height() / bh)
        val drawW = bw * scale
        val drawH = bh * scale
        val left = box.left + (box.width() - drawW) / 2f
        val top = if (alignBottom) {
            box.bottom - drawH
        } else {
            box.top + (box.height() - drawH) / 2f
        }
        return RectF(left, top, left + drawW, top + drawH)
    }
}
