package com.example.core.model

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Copies a user-picked supplier bill photo (via zero-permission Android Photo Picker)
 * into the app's private sandbox directory (`filesDir/supplier_bills/`) as a compressed JPEG.
 */
object SupplierBillPhotoHelper {
    private const val SUBDIR = "supplier_bills"
    private const val MAX_DIM_PX = 1600

    fun savePhotoToSandbox(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, SUBDIR).apply { if (!exists()) mkdirs() }
            val destFile = File(dir, "bill_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val raw = BitmapFactory.decodeStream(input) ?: return null
                val maxSide = maxOf(raw.width, raw.height)
                val scaled = if (maxSide > MAX_DIM_PX) {
                    val ratio = MAX_DIM_PX.toFloat() / maxSide.toFloat()
                    Bitmap.createScaledBitmap(
                        raw,
                        (raw.width * ratio).toInt().coerceAtLeast(1),
                        (raw.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    raw
                }
                FileOutputStream(destFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
                }
                if (scaled !== raw) raw.recycle()
                raw.recycle()
            }
            if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
        }.getOrNull()
    }

    fun deletePhoto(path: String) {
        if (path.isBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == SUBDIR) {
                file.delete()
            }
        }
    }
}
