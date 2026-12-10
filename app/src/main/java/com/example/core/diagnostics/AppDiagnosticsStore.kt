package com.example.core.diagnostics

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.StatFs
import com.example.BuildConfig
import com.example.core.database.VanijyaDatabase
import com.example.core.security.BiometricAuthHelper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticLogEntry(
    val timestampMs: Long,
    val level: String, // INFO, WARN, ERROR
    val tag: String,
    val message: String
)

data class StorageHealth(
    val availableBytes: Long,
    val totalBytes: Long,
    val isLow: Boolean,
    val isSufficient: Boolean
) {
    val availableMb: Long get() = availableBytes / (1024L * 1024L)
    val totalMb: Long get() = (totalBytes / (1024L * 1024L)).coerceAtLeast(1L)
}

data class HardwareCapabilities(
    val biometricStatus: BiometricAuthHelper.BiometricStatus,
    val hasCamera: Boolean,
    val hasBluetooth: Boolean
)

/**
 * 100% on-device non-sensitive diagnostic ring buffer (last 100 entries).
 * Automatically redacts PII (phones, Aadhaar, PAN, GSTIN, currency amounts, passwords)
 * before persisting to private SharedPreferences. Nothing is ever transmitted anywhere.
 */
object AppDiagnosticsStore {

    private const val PREFS_NAME = "vanijya_diagnostics_log_v1"
    private const val KEY_ENTRIES = "entries_json"
    private const val MAX_ENTRIES = 100

    private val GSTIN_REGEX = Regex("\\b[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]\\b")
    private val PAN_REGEX = Regex("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b")
    private val AADHAAR_REGEX = Regex("\\b[0-9]{4}[- ]?[0-9]{4}[- ]?[0-9]{4}\\b")
    private val PHONE_REGEX = Regex("\\b[6-9][0-9]{9}\\b")
    private val RUPEE_REGEX = Regex("₹\\s?[0-9,]+(\\.[0-9]+)?")
    private val PASSWORD_REGEX = Regex("(?i)(password|passphrase|pin|secret|token)\\s*[:=]\\s*\\S+")

    fun sanitizeMessage(raw: String): String {
        return raw
            .replace(PASSWORD_REGEX, "$1=[REDACTED]")
            .replace(GSTIN_REGEX, "[GSTIN]")
            .replace(PAN_REGEX, "[PAN]")
            .replace(AADHAAR_REGEX, "[AADHAAR]")
            .replace(PHONE_REGEX, "[PHONE]")
            .replace(RUPEE_REGEX, "[AMOUNT]")
            .take(360)
    }

    @Synchronized
    fun record(context: Context, level: String, tag: String, message: String) {
        runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val current = readAllInternal(prefs).toMutableList()
            current.add(
                0,
                DiagnosticLogEntry(
                    timestampMs = System.currentTimeMillis(),
                    level = level.uppercase(Locale.US),
                    tag = tag.take(32),
                    message = sanitizeMessage(message)
                )
            )
            val trimmed = current.take(MAX_ENTRIES)
            val arr = JSONArray()
            trimmed.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("ts", entry.timestampMs)
                        put("lvl", entry.level)
                        put("tag", entry.tag)
                        put("msg", entry.message)
                    }
                )
            }
            prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
        }
    }

    fun recordError(context: Context, tag: String, throwable: Throwable) {
        val type = throwable.javaClass.simpleName
        val cleanMsg = throwable.message?.take(180).orEmpty()
        record(context, "ERROR", tag, "$type: $cleanMsg")
    }

    @Synchronized
    fun getEntries(context: Context): List<DiagnosticLogEntry> {
        return runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            readAllInternal(prefs)
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun clear(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_ENTRIES)
                .apply()
        }
    }

    fun formatForClipboard(context: Context): String {
        val storage = DeviceResourceGuards.checkStorageHealth(context)
        val batteryPct = DeviceResourceGuards.getBatteryPercent(context)
        val hw = DeviceResourceGuards.probeHardwareCapabilities(context)
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val entries = getEntries(context)
        return buildString {
            appendLine("Vanijya On-Device Diagnostics (No personal data included)")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Database Schema: v${VanijyaDatabase.CURRENT_SCHEMA_VERSION}")
            appendLine("Android API: ${Build.VERSION.SDK_INT}")
            appendLine("Free Storage: ${storage.availableMb} MB / ${storage.totalMb} MB")
            appendLine("Battery: ${if (batteryPct >= 0) "$batteryPct%" else "Unknown"}")
            appendLine("Hardware: Biometric=${hw.biometricStatus.name}, Camera=${hw.hasCamera}, Bluetooth=${hw.hasBluetooth}")
            appendLine("---")
            if (entries.isEmpty()) {
                appendLine("No recent diagnostic events recorded.")
            } else {
                entries.take(40).forEach { e ->
                    appendLine("[${sdf.format(Date(e.timestampMs))}] ${e.level}/${e.tag}: ${e.message}")
                }
            }
        }
    }

    fun installUncaughtExceptionHandler(context: Context) {
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                recordError(appContext, "Crash:${thread.name}", throwable)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun readAllInternal(prefs: android.content.SharedPreferences): List<DiagnosticLogEntry> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        val arr = JSONArray(raw)
        val out = ArrayList<DiagnosticLogEntry>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            out.add(
                DiagnosticLogEntry(
                    timestampMs = obj.optLong("ts", 0L),
                    level = obj.optString("lvl", "INFO"),
                    tag = obj.optString("tag", "App"),
                    message = obj.optString("msg", "")
                )
            )
        }
        return out
    }
}

/**
 * Process-death-safe draft persistence for unsaved Billing invoices and forms.
 * Persists lightweight draft snapshots to private SharedPreferences and clears immediately on save/discard.
 */
object DraftPersistenceStore {

    private const val PREFS_NAME = "vanijya_process_drafts_v1"
    private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L

    fun saveDraft(context: Context, key: String, payloadJson: String) {
        runCatching {
            val wrapper = JSONObject().apply {
                put("savedAtMs", System.currentTimeMillis())
                put("payload", payloadJson)
            }
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(key, wrapper.toString())
                .apply()
        }
    }

    fun loadDraft(context: Context, key: String): String? {
        return runCatching {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(key, null) ?: return null
            val obj = JSONObject(raw)
            val savedAt = obj.optLong("savedAtMs", 0L)
            if (System.currentTimeMillis() - savedAt > MAX_AGE_MS) {
                prefs.edit().remove(key).apply()
                return null
            }
            obj.optString("payload", "").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun hasDraft(context: Context, key: String): Boolean = loadDraft(context, key) != null

    fun clearDraft(context: Context, key: String) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(key)
                .apply()
        }
    }

    fun clearAllDrafts(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }
}

/**
 * Graceful runtime resource & hardware guards:
 * - Free storage checks (StatFs) before backups, CA Pack, or large PDF/Excel exports
 * - Battery level check before heavy streaming work
 * - Safe hardware capability probes (Biometric, Camera, Bluetooth)
 * - Secure deletion of orphaned plaintext staging files & expired cache previews
 */
object DeviceResourceGuards {

    private const val LOW_STORAGE_THRESHOLD_BYTES = 50L * 1024L * 1024L // 50 MB
    private const val STALE_CACHE_AGE_MS = 24L * 60L * 60L * 1000L // 24 hours

    fun checkStorageHealth(context: Context, requiredBytes: Long = 10L * 1024L * 1024L): StorageHealth {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            val avail = stat.availableBytes
            val total = stat.totalBytes
            StorageHealth(
                availableBytes = avail,
                totalBytes = total,
                isLow = avail < LOW_STORAGE_THRESHOLD_BYTES,
                isSufficient = avail >= requiredBytes
            )
        }.getOrElse {
            StorageHealth(
                availableBytes = 100L * 1024L * 1024L,
                totalBytes = 1024L * 1024L * 1024L,
                isLow = false,
                isSufficient = true
            )
        }
    }

    fun getBatteryPercent(context: Context): Int {
        return runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val cap = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            if (cap in 0..100) return cap
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) (level * 100) / scale else -1
        }.getOrDefault(-1)
    }

    fun isBatteryLow(context: Context): Boolean {
        val pct = getBatteryPercent(context)
        return pct in 0..15
    }

    fun probeHardwareCapabilities(context: Context): HardwareCapabilities {
        val pm = context.packageManager
        val bio = runCatching { BiometricAuthHelper.checkBiometricStatus(context) }
            .getOrDefault(BiometricAuthHelper.BiometricStatus.UNAVAILABLE)
        val hasCam = runCatching { pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }.getOrDefault(false)
        val hasBt = runCatching { pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH) }.getOrDefault(false)
        return HardwareCapabilities(
            biometricStatus = bio,
            hasCamera = hasCam,
            hasBluetooth = hasBt
        )
    }

    /**
     * Securely overwrites & removes any orphaned plaintext staging files and deletes
     * expired (>24h) cache preview/export files. Always call on Dispatchers.IO.
     */
    fun cleanupStaleTempCacheFiles(context: Context): Int {
        var deletedCount = 0
        val now = System.currentTimeMillis()
        // 1. Always securely wipe orphaned staging folders (plaintext DB / temp CA Pack)
        listOf("vbk_staging", "capack_staging", "camera_receipts").forEach { dirName ->
            val dir = File(context.cacheDir, dirName)
            if (dir.exists()) {
                dir.walkBottomUp().forEach { f ->
                    if (f.isFile) {
                        secureOverwriteAndDelete(f)
                        deletedCount++
                    } else if (f != dir) {
                        f.delete()
                    }
                }
            }
        }
        // 2. Delete expired (>24h) preview/export files in cache/exports & cache/backups
        listOf("exports", "backups").forEach { dirName ->
            val dir = File(context.cacheDir, dirName)
            if (dir.exists()) {
                dir.listFiles()?.forEach { f ->
                    if (f.isFile && (now - f.lastModified() > STALE_CACHE_AGE_MS)) {
                        if (f.delete()) deletedCount++
                    }
                }
            }
        }
        return deletedCount
    }

    fun secureOverwriteAndDelete(file: File) {
        if (!file.exists() || !file.isFile) return
        runCatching {
            val len = file.length()
            if (len > 0L && len <= 16L * 1024L * 1024L) {
                val buf = ByteArray(4096)
                SecureRandom().nextBytes(buf)
                RandomAccessFile(file, "rw").use { raf ->
                    raf.seek(0L)
                    var remaining = len
                    while (remaining > 0L) {
                        val chunk = minOf(remaining, buf.size.toLong()).toInt()
                        raf.write(buf, 0, chunk)
                        remaining -= chunk
                    }
                    raf.fd.sync()
                }
            }
        }
        file.delete()
    }
}
