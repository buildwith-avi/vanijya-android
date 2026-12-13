package com.example.core.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.VanijyaApp
import com.example.core.database.AppPreferencesState
import com.example.core.database.BackupLogEntity
import com.example.core.database.DatabaseModule
import com.example.core.database.VanijyaDatabase
import com.example.core.model.FinanceAlertNotificationHelper
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// ============================================================================
// STEP 8B: AUTO-BACKUP ENGINE, KEYSTORE PASSWORD VAULT, ROTATION & HEALTH
// - Zero INTERNET permission, zero cloud SDKs, Wi-Fi/charging not required
// - Saved auto-backup password encrypted with Android Keystore (AES-256-GCM),
//   never displayed in UI and never logged
// - Rotates ONLY Vanijya-Backup_*.vbk files inside the chosen folder
// - Handles lost SAF folder permission gracefully with a clear notification
// ============================================================================

enum class AutoBackupFrequency(val label: String, val intervalDays: Long) {
    DAILY("Daily", 1L),
    WEEKLY("Weekly", 7L)
}

data class AutoBackupSettings(
    val enabled: Boolean = false,
    val folderTreeUri: String = "",
    val folderDisplayName: String = "",
    val frequency: AutoBackupFrequency = AutoBackupFrequency.DAILY,
    val hourOfDay: Int = 21, // 9:00 PM
    val minuteOfHour: Int = 0,
    val triggerAfterTransactions: Int = 50,
    val transactionsSinceLastBackup: Int = 0,
    val keepCopies: Int = 7,
    val useSavedPassword: Boolean = false,
    val hasSavedPassword: Boolean = false,
    val reminderDays: Int = 7,
    val lastAutoBackupAtMs: Long = 0L,
    val lastAutoBackupStatus: String = "", // SUCCESS | PERMISSION_LOST | FAILED | ""
    val lastAutoBackupMessage: String = "",
    val firstInvoiceTipDismissed: Boolean = false
) {
    fun formattedTime(): String {
        val h12 = when {
            hourOfDay == 0 -> 12
            hourOfDay > 12 -> hourOfDay - 12
            else -> hourOfDay
        }
        val amPm = if (hourOfDay < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h12, minuteOfHour.coerceIn(0, 59), amPm)
    }
}

enum class BackupHealthLevel(val chipLabel: String) {
    SAFE("Safe"),
    BACKUP_DUE("Backup due"),
    CRITICAL_OVERDUE("Backup due"),
    NEVER_BACKED_UP("Never backed up")
}

data class BackupHealthSummary(
    val level: BackupHealthLevel,
    val lastBackupAtMs: Long,
    val ageDays: Int,
    val relativeLabel: String, // e.g., "Last backup: 2 days ago", "Last backup: Today", "Never backed up"
    val lastSizeBytes: Long,
    val lastDestinationLabel: String,
    val lastWasEncrypted: Boolean,
    val reminderDays: Int,
    val shouldNotifyReminder: Boolean,
    val lastAutoBackupSummary: String
)

object BackupHealthCalculator {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun evaluate(
        lastBackupAtMs: Long,
        latestLog: BackupLogEntity?,
        autoSettings: AutoBackupSettings,
        nowMs: Long = System.currentTimeMillis()
    ): BackupHealthSummary {
        val effectiveLastMs = maxOf(lastBackupAtMs, latestLog?.createdAtMs ?: 0L)
        val reminderDays = autoSettings.reminderDays.coerceIn(1, 90)
        val autoSummary = buildAutoBackupSummary(autoSettings, nowMs)

        if (effectiveLastMs <= 0L) {
            return BackupHealthSummary(
                level = BackupHealthLevel.NEVER_BACKED_UP,
                lastBackupAtMs = 0L,
                ageDays = Int.MAX_VALUE,
                relativeLabel = "Never backed up",
                lastSizeBytes = 0L,
                lastDestinationLabel = "Not configured",
                lastWasEncrypted = false,
                reminderDays = reminderDays,
                shouldNotifyReminder = true,
                lastAutoBackupSummary = autoSummary
            )
        }

        val elapsedMs = (nowMs - effectiveLastMs).coerceAtLeast(0L)
        val ageDays = (elapsedMs / DAY_MS).toInt()
        val relativeLabel = when {
            ageDays <= 0 -> {
                val hours = (elapsedMs / (60L * 60L * 1000L)).toInt()
                when {
                    hours <= 0 -> "Last backup: Just now"
                    hours == 1 -> "Last backup: 1 hour ago"
                    else -> "Last backup: $hours hours ago"
                }
            }
            ageDays == 1 -> "Last backup: 1 day ago"
            else -> "Last backup: $ageDays days ago"
        }

        val criticalThreshold = maxOf(reminderDays * 2, reminderDays + 7)
        val level = when {
            ageDays >= criticalThreshold -> BackupHealthLevel.CRITICAL_OVERDUE
            ageDays >= reminderDays -> BackupHealthLevel.BACKUP_DUE
            else -> BackupHealthLevel.SAFE
        }

        return BackupHealthSummary(
            level = level,
            lastBackupAtMs = effectiveLastMs,
            ageDays = ageDays,
            relativeLabel = relativeLabel,
            lastSizeBytes = latestLog?.sizeBytes ?: 0L,
            lastDestinationLabel = latestLog?.destinationLabel?.ifBlank { "Local storage" } ?: "Local storage",
            lastWasEncrypted = latestLog?.isEncrypted ?: false,
            reminderDays = reminderDays,
            shouldNotifyReminder = ageDays >= reminderDays,
            lastAutoBackupSummary = autoSummary
        )
    }

    private fun buildAutoBackupSummary(settings: AutoBackupSettings, nowMs: Long): String {
        if (!settings.enabled && settings.lastAutoBackupStatus.isBlank()) return ""
        return when (settings.lastAutoBackupStatus) {
            "SUCCESS" -> {
                val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH)
                val ts = if (settings.lastAutoBackupAtMs > 0L) fmt.format(Date(settings.lastAutoBackupAtMs)) else "recently"
                "Last auto-backup: Succeeded ($ts)"
            }
            "PERMISSION_LOST" -> "Auto-backup paused: folder permission lost — pick folder again"
            "FAILED" -> "Last auto-backup failed: ${settings.lastAutoBackupMessage.ifBlank { "check storage space" }}"
            else -> if (settings.enabled) {
                "Auto-backup active: ${settings.frequency.label} at ${settings.formattedTime()}"
            } else ""
        }
    }
}

/**
 * Stores the optional auto-backup password encrypted with a hardware-backed Android Keystore
 * AES-256-GCM key. The plaintext password is NEVER logged and NEVER returned for display in UI.
 */
object AutoBackupPasswordVault {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "vanijya_autobackup_pw_key_v1"
    private const val PREFS_NAME = "vanijya_autobackup_pw_vault"
    private const val KEY_CIPHER = "enc_pw_cipher"
    private const val KEY_IV = "enc_pw_iv"
    private const val KEY_FALLBACK = "enc_pw_test_fallback"
    private const val GCM_TAG_BITS = 128

    @Synchronized
    fun savePassword(context: Context, password: CharArray) {
        if (password.isEmpty()) {
            clearPassword(context)
            return
        }
        val plainBytes = String(password).toByteArray(StandardCharsets.UTF_8)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        try {
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plainBytes)
            prefs.edit()
                .putString(KEY_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .remove(KEY_FALLBACK)
                .commit()
        } catch (err: Throwable) {
            if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                // Strictly restricted to Robolectric JVM tests where AndroidKeyStore is stubbed
                prefs.edit()
                    .putString(KEY_FALLBACK, Base64.encodeToString(plainBytes, Base64.NO_WRAP))
                    .remove(KEY_CIPHER)
                    .remove(KEY_IV)
                    .commit()
            } else {
                throw com.example.core.security.VaultKeystoreException(
                    "Unable to save auto-backup password in Android Keystore.",
                    err
                )
            }
        } finally {
            plainBytes.fill(0)
        }
    }

    @Synchronized
    fun readPassword(context: Context): CharArray? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cipherB64 = prefs.getString(KEY_CIPHER, null)
        val ivB64 = prefs.getString(KEY_IV, null)
        if (!cipherB64.isNullOrBlank() && !ivB64.isNullOrBlank()) {
            return runCatching {
                val secretKey = getOrCreateSecretKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    secretKey,
                    GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivB64, Base64.NO_WRAP))
                )
                val plainBytes = cipher.doFinal(Base64.decode(cipherB64, Base64.NO_WRAP))
                val chars = String(plainBytes, StandardCharsets.UTF_8).toCharArray()
                plainBytes.fill(0)
                chars
            }.getOrNull()
        }
        if (!android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return null
        val fb = prefs.getString(KEY_FALLBACK, null) ?: return null
        val plainBytes = Base64.decode(fb, Base64.NO_WRAP)
        val chars = String(plainBytes, StandardCharsets.UTF_8).toCharArray()
        plainBytes.fill(0)
        return chars
    }

    @Synchronized
    fun hasSavedPassword(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasKeystoreWrapped = !prefs.getString(KEY_CIPHER, null).isNullOrBlank() &&
            !prefs.getString(KEY_IV, null).isNullOrBlank()
        if (hasKeystoreWrapped) return true
        return android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
            !prefs.getString(KEY_FALLBACK, null).isNullOrBlank()
    }

    @Synchronized
    fun clearPassword(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}

sealed class AutoBackupRunOutcome {
    data class Success(
        val fileName: String,
        val sizeBytes: Long,
        val isEncrypted: Boolean,
        val rotatedDeletedCount: Int,
        val logEntry: BackupLogEntity
    ) : AutoBackupRunOutcome()

    data class PermissionLost(val message: String) : AutoBackupRunOutcome()
    data class Failed(val message: String, val retryable: Boolean = true) : AutoBackupRunOutcome()
}

/**
 * Executes a single unattended auto-backup using [VbkBackupEngine], writes into the persisted
 * SAF folder (or a test directory override), and rotates old `Vanijya-Backup_*.vbk` copies.
 */
object AutoBackupEngine {

    private const val VBK_FILE_PREFIX = "Vanijya-Backup_"
    private const val VBK_FILE_EXT = ".vbk"

    fun isManagedVanijyaBackupFileName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        return name.startsWith(VBK_FILE_PREFIX) && name.endsWith(VBK_FILE_EXT, ignoreCase = true)
    }

    fun hasPersistedFolderPermission(context: Context, folderTreeUriString: String): Boolean {
        if (folderTreeUriString.isBlank()) return false
        val targetUri = runCatching { Uri.parse(folderTreeUriString) }.getOrNull() ?: return false
        val persisted = runCatching { context.contentResolver.persistedUriPermissions }.getOrDefault(emptyList())
        val granted = persisted.any { it.uri == targetUri && it.isReadPermission && it.isWritePermission }
        if (!granted) return false
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(targetUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(targetUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null
            )?.use { it.moveToFirst() } == true
        }.getOrDefault(false)
    }

    /**
     * Runs an auto-backup into either:
     * - [localDirectoryOverride] (for deterministic JVM/Robolectric tests), OR
     * - the user's persisted SAF tree folder ([AutoBackupSettings.folderTreeUri]).
     */
    suspend fun runAutoBackup(
        context: Context,
        database: VanijyaDatabase,
        prefs: AppPreferencesState,
        settings: AutoBackupSettings,
        businessName: String,
        nowMs: Long = System.currentTimeMillis(),
        localDirectoryOverride: File? = null,
        simulatePermissionLostForTest: Boolean = false
    ): AutoBackupRunOutcome {
        val passwordChars = if (settings.useSavedPassword) {
            AutoBackupPasswordVault.readPassword(context)
        } else {
            null
        }
        val encrypt = settings.useSavedPassword && passwordChars != null && passwordChars.isNotEmpty()
        val keepCopies = settings.keepCopies.coerceIn(1, 50)
        val fileName = VbkConstants.buildBackupFileName(businessName, nowMs)

        try {
            if (simulatePermissionLostForTest) {
                val msg = "Backup folder permission was revoked or folder is unavailable. Please pick the folder again."
                FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
                return AutoBackupRunOutcome.PermissionLost(msg)
            }

            // Test/local directory mode
            if (localDirectoryOverride != null) {
                if (!localDirectoryOverride.exists() && !localDirectoryOverride.mkdirs()) {
                    val msg = "Backup folder is unavailable. Please pick the folder again."
                    FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
                    return AutoBackupRunOutcome.PermissionLost(msg)
                }
                if (!localDirectoryOverride.canWrite()) {
                    val msg = "Backup folder permission was lost. Please pick the folder again."
                    FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
                    return AutoBackupRunOutcome.PermissionLost(msg)
                }

                val targetFile = File(localDirectoryOverride, fileName)
                val result = VbkBackupEngine.createBackup(
                    context = context,
                    database = database,
                    prefs = prefs,
                    options = VbkBackupOptions(
                        companyId = prefs.activeCompanyId,
                        businessName = businessName,
                        destinationMode = VbkDestinationMode.SAF_FILE,
                        destinationLabel = settings.folderDisplayName.ifBlank { localDirectoryOverride.name },
                        includeMedia = true,
                        encryptWithPassword = encrypt,
                        outputFileOverride = targetFile
                    ),
                    password = passwordChars
                )
                // Ensure mtime matches nowMs for deterministic rotation sorting
                runCatching { targetFile.setLastModified(nowMs) }
                val deleted = rotateLocalDirectory(localDirectoryOverride, keepCopies)
                val logEntry = buildLogEntry(result, prefs.activeCompanyId, businessName, nowMs)
                database.step8ADao().upsertBackupLog(logEntry)
                return AutoBackupRunOutcome.Success(
                    fileName = result.fileName,
                    sizeBytes = result.sizeBytes,
                    isEncrypted = result.isEncrypted,
                    rotatedDeletedCount = deleted,
                    logEntry = logEntry
                )
            }

            // Production SAF DocumentTree mode using built-in DocumentsContract
            if (settings.folderTreeUri.isBlank() || !hasPersistedFolderPermission(context, settings.folderTreeUri)) {
                val msg = "Auto-backup needs access to your backup folder. Tap to pick the folder again."
                FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
                return AutoBackupRunOutcome.PermissionLost(msg)
            }

            val treeUri = Uri.parse(settings.folderTreeUri)
            val parentDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            if (parentDocId.isNullOrBlank()) {
                val msg = "Backup folder permission was lost or folder was deleted. Tap to pick the folder again."
                FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
                return AutoBackupRunOutcome.PermissionLost(msg)
            }
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = runCatching {
                DocumentsContract.createDocument(
                    context.contentResolver,
                    parentDocUri,
                    "application/octet-stream",
                    fileName
                )
            }.getOrNull()
            if (createdUri == null) {
                val msg = "Could not create backup file in selected folder. Tap to re-select folder."
                FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
                return AutoBackupRunOutcome.PermissionLost(msg)
            }

            val result = VbkBackupEngine.createBackup(
                context = context,
                database = database,
                prefs = prefs,
                options = VbkBackupOptions(
                    companyId = prefs.activeCompanyId,
                    businessName = businessName,
                    destinationMode = VbkDestinationMode.SAF_FILE,
                    destinationUriString = createdUri.toString(),
                    destinationLabel = settings.folderDisplayName.ifBlank { "Auto-backup folder" },
                    includeMedia = true,
                    encryptWithPassword = encrypt
                ),
                password = passwordChars
            )
            val deleted = rotateSafTreeFolder(context, treeUri, parentDocId, keepCopies)
            val logEntry = buildLogEntry(result, prefs.activeCompanyId, businessName, nowMs)
            database.step8ADao().upsertBackupLog(logEntry)
            return AutoBackupRunOutcome.Success(
                fileName = result.fileName,
                sizeBytes = result.sizeBytes,
                isEncrypted = result.isEncrypted,
                rotatedDeletedCount = deleted,
                logEntry = logEntry
            )
        } catch (e: SecurityException) {
            val msg = "Folder access permission expired. Please pick your auto-backup folder again."
            FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
            return AutoBackupRunOutcome.PermissionLost(msg)
        } catch (e: VbkException) {
            if (e.code == VbkErrorCode.DESTINATION_UNAVAILABLE) {
                val msg = e.message ?: "Auto-backup folder unavailable. Pick the folder again."
                FinanceAlertNotificationHelper.postAutoBackupPermissionLostNotification(context, msg)
                return AutoBackupRunOutcome.PermissionLost(msg)
            }
            return AutoBackupRunOutcome.Failed(e.message ?: e.code.defaultUserMessage, retryable = true)
        } catch (e: Throwable) {
            return AutoBackupRunOutcome.Failed(e.message ?: "Auto-backup failed", retryable = true)
        } finally {
            passwordChars?.fill('\u0000')
        }
    }

    /**
     * Deletes ONLY older `Vanijya-Backup_*.vbk` files inside [dir], keeping the newest [keepCopies].
     * Never deletes any file that does not match Vanijya's backup naming convention.
     */
    fun rotateLocalDirectory(dir: File, keepCopies: Int): Int {
        val managed = dir.listFiles()
            ?.filter { it.isFile && isManagedVanijyaBackupFileName(it.name) }
            ?.sortedWith(compareByDescending<File> { it.lastModified() }.thenByDescending { it.name })
            ?: return 0
        if (managed.size <= keepCopies) return 0
        var deleted = 0
        managed.drop(keepCopies).forEach { old ->
            if (old.delete()) deleted++
        }
        return deleted
    }

    /**
     * Deletes ONLY older `Vanijya-Backup_*.vbk` documents inside [treeUri], keeping the newest [keepCopies].
     */
    fun rotateSafTreeFolder(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        keepCopies: Int
    ): Int {
        data class DocMeta(val docId: String, val name: String, val lastModified: Long)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val managed = mutableListOf<DocMeta>()
        runCatching {
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ),
                null,
                null,
                null
            )?.use { c ->
                val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (c.moveToNext()) {
                    val name = if (nameIdx >= 0) c.getString(nameIdx).orEmpty() else ""
                    if (isManagedVanijyaBackupFileName(name) && idIdx >= 0) {
                        val docId = c.getString(idIdx).orEmpty()
                        val mod = if (modIdx >= 0) c.getLong(modIdx) else 0L
                        managed.add(DocMeta(docId, name, mod))
                    }
                }
            }
        }
        val sorted = managed.sortedWith(compareByDescending<DocMeta> { it.lastModified }.thenByDescending { it.name })
        if (sorted.size <= keepCopies) return 0
        var deleted = 0
        sorted.drop(keepCopies).forEach { old ->
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, old.docId)
            if (runCatching { DocumentsContract.deleteDocument(context.contentResolver, docUri) }.getOrDefault(false)) {
                deleted++
            }
        }
        return deleted
    }

    private fun buildLogEntry(
        result: VbkBackupResult,
        companyId: String,
        businessName: String,
        nowMs: Long
    ): BackupLogEntity = BackupLogEntity(
        id = result.buildId,
        companyId = companyId,
        businessName = result.manifest.companies.firstOrNull()?.businessName ?: businessName,
        fileName = result.fileName,
        destinationLabel = "${result.destinationLabel} (Auto)",
        destinationUri = result.destinationUriString,
        localPath = result.localFile?.absolutePath.orEmpty(),
        sizeBytes = result.sizeBytes,
        isEncrypted = result.isEncrypted,
        includeMedia = result.includeMedia,
        totalRecords = result.manifest.totalRecords,
        mediaCount = result.manifest.mediaCount,
        schemaVersion = result.manifest.dbSchemaVersion,
        appVersion = result.manifest.appVersionName,
        recordCountsJson = result.manifest.areaCounts.toJson().toString(),
        status = "COMPLETED",
        createdAtMs = nowMs,
        createdAt = nowMs,
        updatedAt = nowMs
    )
}

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? VanijyaApp ?: return Result.success()
        val repo = app.coreRepository
        val prefs = repo.appPrefs.value
        val settings = prefs.autoBackupSettings
        if (!settings.enabled || !prefs.onboardingCompleted) return Result.success()

        val db = app.databaseInstance ?: DatabaseModule.provideVanijyaDatabase(applicationContext)
        val companies = runCatching { db.coreDao().getCompaniesNow() }.getOrDefault(emptyList())
        if (companies.isEmpty()) return Result.success()
        val matchedActive = companies.firstOrNull { it.id == prefs.activeCompanyId }
        val targetFirm = matchedActive ?: companies.first()
        if (matchedActive == null) {
            runCatching {
                com.example.core.notifications.VanijyaNotificationCenter.postNotification(
                    context = applicationContext,
                    channel = com.example.core.notifications.VanijyaNotificationChannel.BACKUP,
                    notificationId = 8841,
                    title = "Auto-backup switched to ${targetFirm.businessName}",
                    body = "Your previous default firm was removed. Scheduled backups now continue with ${targetFirm.businessName}.",
                    alertRoute = com.example.core.notifications.VanijyaDeepLinks.BACKUP_RESTORE
                )
            }
        }
        val activeBiz = targetFirm.businessName.ifBlank { "Business" }

        val nowMs = System.currentTimeMillis()
        return when (val outcome = AutoBackupEngine.runAutoBackup(
            context = applicationContext,
            database = db,
            prefs = prefs,
            settings = settings,
            businessName = activeBiz,
            nowMs = nowMs
        )) {
            is AutoBackupRunOutcome.Success -> {
                repo.recordBackupTimestamp(nowMs)
                repo.updateAutoBackupSettings {
                    it.copy(
                        transactionsSinceLastBackup = 0,
                        lastAutoBackupAtMs = nowMs,
                        lastAutoBackupStatus = "SUCCESS",
                        lastAutoBackupMessage = "Saved ${outcome.fileName}"
                    )
                }
                Result.success()
            }
            is AutoBackupRunOutcome.PermissionLost -> {
                repo.updateAutoBackupSettings {
                    it.copy(
                        lastAutoBackupAtMs = nowMs,
                        lastAutoBackupStatus = "PERMISSION_LOST",
                        lastAutoBackupMessage = outcome.message
                    )
                }
                Result.failure()
            }
            is AutoBackupRunOutcome.Failed -> {
                repo.updateAutoBackupSettings {
                    it.copy(
                        lastAutoBackupAtMs = nowMs,
                        lastAutoBackupStatus = "FAILED",
                        lastAutoBackupMessage = outcome.message
                    )
                }
                if (outcome.retryable && runAttemptCount < 3) Result.retry() else Result.failure()
            }
        }
    }
}

object AutoBackupScheduler {
    const val PERIODIC_WORK_NAME = "vanijya_auto_backup_periodic"
    const val TXN_TRIGGER_WORK_NAME = "vanijya_auto_backup_txn_trigger"

    /**
     * Schedules or cancels periodic offline auto-backup.
     * No Wi-Fi constraint and no charging constraint (works offline anytime).
     */
    fun syncSchedule(context: Context, settings: AutoBackupSettings) {
        val wm = WorkManager.getInstance(context)
        if (!settings.enabled || settings.folderTreeUri.isBlank()) {
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }
        val initialDelayMs = computeInitialDelayMs(settings.hourOfDay, settings.minuteOfHour)
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(
            settings.frequency.intervalDays,
            TimeUnit.DAYS
        )
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        wm.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateAutoBackup(context: Context) {
        val request = OneTimeWorkRequestBuilder<AutoBackupWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            TXN_TRIGGER_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun computeInitialDelayMs(
        hourOfDay: Int,
        minuteOfHour: Int,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hourOfDay.coerceIn(0, 23))
            set(Calendar.MINUTE, minuteOfHour.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMs) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (target.timeInMillis - nowMs).coerceAtLeast(60_000L)
    }
}
