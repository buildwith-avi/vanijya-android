package com.example.feature.cash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.content.FileProvider
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ExpenseCategoryUiHelper {

    val availableIconKeys: List<Pair<String, String>> = listOf(
        "HOME" to "Rent / Property",
        "BOLT" to "Electricity",
        "WATER" to "Water",
        "WIFI" to "Internet / Phone",
        "FUEL" to "Transport / Fuel",
        "BADGE" to "Salaries",
        "CAMPAIGN" to "Marketing",
        "BUILD" to "Repairs",
        "PRINT" to "Office Supplies",
        "GAVEL" to "Professional",
        "SHIELD" to "Insurance",
        "BANK" to "Bank Charges",
        "PERCENT" to "Taxes & Fees",
        "FLIGHT" to "Travel",
        "RESTAURANT" to "Food",
        "RECEIPT" to "General"
    )

    val paletteHexOptions: List<Pair<String, Color>> = listOf(
        "#5B3FD9" to VioletPrimary,
        "#0FB57F" to EmeraldPrimary,
        "#2563EB" to PurchaseBlue,
        "#F59E0B" to GoldPrimary,
        "#F97316" to AmberSale,
        "#EF4444" to CoralError,
        "#0EA5E9" to Color(0xFF0EA5E9),
        "#EC4899" to Color(0xFFEC4899),
        "#14B8A6" to Color(0xFF14B8A6),
        "#64748B" to Color(0xFF64748B)
    )

    fun iconForKey(iconKey: String): ImageVector = when (iconKey.uppercase()) {
        "HOME" -> Icons.Default.Home
        "BOLT" -> Icons.Default.Bolt
        "WATER" -> Icons.Default.WaterDrop
        "WIFI" -> Icons.Default.Wifi
        "FUEL" -> Icons.Default.LocalGasStation
        "BADGE" -> Icons.Default.Badge
        "CAMPAIGN" -> Icons.Default.Campaign
        "BUILD" -> Icons.Default.Build
        "PRINT" -> Icons.Default.Print
        "GAVEL" -> Icons.Default.Gavel
        "SHIELD" -> Icons.Default.Security
        "BANK" -> Icons.Default.AccountBalance
        "PERCENT" -> Icons.Default.Percent
        "FLIGHT" -> Icons.Default.Flight
        "RESTAURANT" -> Icons.Default.Restaurant
        else -> Icons.Default.Receipt
    }

    fun colorForHex(colorHex: String): Color {
        return runCatching {
            Color(android.graphics.Color.parseColor(colorHex.ifBlank { "#5B3FD9" }))
        }.getOrDefault(VioletPrimary)
    }

    /**
     * Compresses a user-selected receipt photo (from gallery or camera) into private app sandbox
     * storage (`filesDir/expense_receipts/`) at <= 1080px / 80% JPEG so it works 100% offline
     * and is included automatically in backups.
     */
    fun saveCompressedReceiptPhoto(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, "expense_receipts").apply { mkdirs() }
            val outFile = File(dir, "rcpt_${UUID.randomUUID().toString().take(12)}.jpg")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                val original = BitmapFactory.decodeStream(input) ?: return null
                val maxDim = 1080
                val scale = minOf(
                    1f,
                    maxDim.toFloat() / original.width.coerceAtLeast(1),
                    maxDim.toFloat() / original.height.coerceAtLeast(1)
                )
                val targetW = (original.width * scale).toInt().coerceAtLeast(1)
                val targetH = (original.height * scale).toInt().coerceAtLeast(1)
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(original, targetW, targetH, true).also {
                        if (it !== original) original.recycle()
                    }
                } else {
                    original
                }
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 80, fos)
                }
                scaled.recycle()
            }
            if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
        }.getOrNull()
    }

    fun createCameraReceiptTempUri(context: Context): Pair<File, Uri>? {
        return runCatching {
            val dir = File(context.cacheDir, "camera_receipts").apply { mkdirs() }
            val file = File(dir, "cam_rcpt_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            file to uri
        }.getOrNull()
    }

    fun decodeReceiptThumbnail(pathOrUri: String, maxSizePx: Int = 240): Bitmap? {
        if (pathOrUri.isBlank()) return null
        return runCatching {
            val f = File(pathOrUri)
            if (!f.exists()) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / sample > maxSizePx * 2 || opts.outHeight / sample > maxSizePx * 2) {
                sample *= 2
            }
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }
}
