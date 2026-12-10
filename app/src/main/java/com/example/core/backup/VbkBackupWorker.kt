package com.example.core.backup

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.VanijyaApp
import com.example.core.database.BackupLogEntity
import com.example.core.database.DatabaseModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

// ============================================================================
// STEP 8A: FOREGROUND WORKMANAGER BACKUP JOB + LIVE PROGRESS BUS
// Survives user leaving the screen; keeps password strictly in volatile memory
// (never persisted to WorkManager Data or disk); deletes partial file on cancel.
// ============================================================================

enum class VbkOperationPhase {
    IDLE,
    RUNNING,
    COMPLETED,
    CANCELLED,
    FAILED
}

data class VbkBackupUiProgress(
    val buildId: String = "",
    val phase: VbkOperationPhase = VbkOperationPhase.IDLE,
    val percent: Int = 0,
    val message: String = "",
    val steps: List<VbkBackupProgressStep> = emptyList(),
    val fileName: String = "",
    val destinationLabel: String = "",
    val destinationUriString: String = "",
    val localFilePath: String = "",
    val sizeBytes: Long = 0L,
    val isEncrypted: Boolean = true,
    val totalRecords: Long = 0L,
    val areaCounts: VbkAreaCounts = VbkAreaCounts(),
    val mediaCount: Int = 0,
    val errorCode: VbkErrorCode? = null,
    val errorMessage: String = ""
)

object VbkBackupProgressBus {
    private val _progress = MutableStateFlow(VbkBackupUiProgress())
    val progress: StateFlow<VbkBackupUiProgress> = _progress.asStateFlow()

    // Volatile in-memory password handoff cleared immediately when worker reads it
    private val volatilePasswords = ConcurrentHashMap<String, CharArray>()
    private val cancelFlags = ConcurrentHashMap<String, Boolean>()

    fun putPassword(buildId: String, password: CharArray?) {
        if (password != null && password.isNotEmpty()) {
            volatilePasswords[buildId] = password.copyOf()
        }
    }

    fun consumePassword(buildId: String): CharArray? = volatilePasswords.remove(buildId)

    fun requestCancel(buildId: String) {
        if (buildId.isNotBlank()) cancelFlags[buildId] = true
    }

    fun isCancelRequested(buildId: String): Boolean = cancelFlags[buildId] == true

    fun clearCancel(buildId: String) {
        cancelFlags.remove(buildId)
    }

    fun emit(state: VbkBackupUiProgress) {
        _progress.value = state
    }

    fun reset() {
        _progress.value = VbkBackupUiProgress()
    }
}

class VbkBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val buildId = inputData.getString(KEY_BUILD_ID).orEmpty()
        val companyId = inputData.getString(KEY_COMPANY_ID).orEmpty()
        val businessName = inputData.getString(KEY_BUSINESS_NAME).orEmpty().ifBlank { "Business" }
        val destinationMode = runCatching {
            VbkDestinationMode.valueOf(inputData.getString(KEY_DEST_MODE) ?: VbkDestinationMode.SAF_FILE.name)
        }.getOrDefault(VbkDestinationMode.SAF_FILE)
        val destinationUri = inputData.getString(KEY_DEST_URI)
        val destinationLabel = inputData.getString(KEY_DEST_LABEL).orEmpty().ifBlank { "Local Storage" }
        val includeMedia = inputData.getBoolean(KEY_INCLUDE_MEDIA, true)
        val encrypt = inputData.getBoolean(KEY_ENCRYPT, true)

        val passwordChars = VbkBackupProgressBus.consumePassword(buildId)
        val options = VbkBackupOptions(
            buildId = buildId,
            companyId = companyId,
            businessName = businessName,
            destinationMode = destinationMode,
            destinationUriString = destinationUri,
            destinationLabel = destinationLabel,
            includeMedia = includeMedia,
            encryptWithPassword = encrypt
        )

        runCatching { setForeground(createForegroundInfo(0, "Starting Vanijya backup…")) }
        VbkBackupProgressBus.emit(
            VbkBackupUiProgress(
                buildId = buildId,
                phase = VbkOperationPhase.RUNNING,
                percent = 2,
                message = "Preparing consistent database snapshot…",
                destinationLabel = destinationLabel,
                isEncrypted = encrypt
            )
        )

        val app = applicationContext as? VanijyaApp
        val repo = app?.coreRepository
        val db = app?.databaseInstance ?: DatabaseModule.provideVanijyaDatabase(applicationContext)
        val prefs = repo?.appPrefs?.value ?: com.example.core.database.AppPreferencesState()

        return try {
            val result = VbkBackupEngine.createBackup(
                context = applicationContext,
                database = db,
                prefs = prefs,
                options = options,
                password = passwordChars,
                isCancelled = { isStopped || VbkBackupProgressBus.isCancelRequested(buildId) },
                onProgress = { pct, msg, steps ->
                    VbkBackupProgressBus.emit(
                        VbkBackupUiProgress(
                            buildId = buildId,
                            phase = VbkOperationPhase.RUNNING,
                            percent = pct,
                            message = msg,
                            steps = steps,
                            destinationLabel = destinationLabel,
                            isEncrypted = encrypt
                        )
                    )
                    runCatching { setForegroundAsync(createForegroundInfo(pct, msg)) }
                }
            )

            // Record completed backup in backup_log & last backup timestamp
            val nowMs = System.currentTimeMillis()
            val logEntry = BackupLogEntity(
                id = result.buildId,
                companyId = companyId.ifBlank { prefs.activeCompanyId },
                businessName = result.manifest.companies.firstOrNull()?.businessName ?: businessName,
                fileName = result.fileName,
                destinationLabel = result.destinationLabel,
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
            runCatching {
                db.step8ADao().upsertBackupLog(logEntry)
                repo?.recordBackupTimestamp(nowMs)
            }

            VbkBackupProgressBus.emit(
                VbkBackupUiProgress(
                    buildId = result.buildId,
                    phase = VbkOperationPhase.COMPLETED,
                    percent = 100,
                    message = "Backup verified and saved",
                    fileName = result.fileName,
                    destinationLabel = result.destinationLabel,
                    destinationUriString = result.destinationUriString,
                    localFilePath = result.localFile?.absolutePath.orEmpty(),
                    sizeBytes = result.sizeBytes,
                    isEncrypted = result.isEncrypted,
                    totalRecords = result.manifest.totalRecords,
                    areaCounts = result.manifest.areaCounts,
                    mediaCount = result.manifest.mediaCount
                )
            )
            Result.success()
        } catch (_: VbkCancelledException) {
            VbkBackupProgressBus.emit(
                VbkBackupUiProgress(
                    buildId = buildId,
                    phase = VbkOperationPhase.CANCELLED,
                    percent = 0,
                    message = "Backup cancelled and partial file removed."
                )
            )
            Result.failure()
        } catch (e: VbkException) {
            VbkBackupProgressBus.emit(
                VbkBackupUiProgress(
                    buildId = buildId,
                    phase = VbkOperationPhase.FAILED,
                    percent = 0,
                    message = e.message ?: e.code.defaultUserMessage,
                    errorCode = e.code,
                    errorMessage = e.message ?: e.code.defaultUserMessage
                )
            )
            Result.failure()
        } catch (e: Exception) {
            VbkBackupProgressBus.emit(
                VbkBackupUiProgress(
                    buildId = buildId,
                    phase = VbkOperationPhase.FAILED,
                    percent = 0,
                    message = e.message ?: VbkErrorCode.UNKNOWN.defaultUserMessage,
                    errorCode = VbkErrorCode.UNKNOWN,
                    errorMessage = e.message ?: VbkErrorCode.UNKNOWN.defaultUserMessage
                )
            )
            Result.failure()
        } finally {
            passwordChars?.fill('\u0000')
            VbkBackupProgressBus.clearCancel(buildId)
        }
    }

    private fun createForegroundInfo(percent: Int, message: String): ForegroundInfo {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Backup & Restore",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows offline .vbk backup progress"
            }
            nm.createNotificationChannel(channel)
        }
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Backing up Vanijya")
            .setContentText(message)
            .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIF_ID, notif)
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "vanijya_vbk_backup_work"
        const val CHANNEL_ID = "vanijya_vbk_backup_channel"
        const val NOTIF_ID = 8101

        const val KEY_BUILD_ID = "build_id"
        const val KEY_COMPANY_ID = "company_id"
        const val KEY_BUSINESS_NAME = "business_name"
        const val KEY_DEST_MODE = "dest_mode"
        const val KEY_DEST_URI = "dest_uri"
        const val KEY_DEST_LABEL = "dest_label"
        const val KEY_INCLUDE_MEDIA = "include_media"
        const val KEY_ENCRYPT = "encrypt"
    }
}

object VbkBackupWorkScheduler {
    fun enqueueBackup(
        context: Context,
        options: VbkBackupOptions,
        password: CharArray?
    ): String {
        VbkBackupProgressBus.clearCancel(options.buildId)
        VbkBackupProgressBus.putPassword(options.buildId, password)
        val data = Data.Builder()
            .putString(VbkBackupWorker.KEY_BUILD_ID, options.buildId)
            .putString(VbkBackupWorker.KEY_COMPANY_ID, options.companyId)
            .putString(VbkBackupWorker.KEY_BUSINESS_NAME, options.businessName)
            .putString(VbkBackupWorker.KEY_DEST_MODE, options.destinationMode.name)
            .putString(VbkBackupWorker.KEY_DEST_URI, options.destinationUriString)
            .putString(VbkBackupWorker.KEY_DEST_LABEL, options.destinationLabel)
            .putBoolean(VbkBackupWorker.KEY_INCLUDE_MEDIA, options.includeMedia)
            .putBoolean(VbkBackupWorker.KEY_ENCRYPT, options.encryptWithPassword)
            .build()

        val request = OneTimeWorkRequestBuilder<VbkBackupWorker>()
            .setInputData(data)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            VbkBackupWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
        return options.buildId
    }

    fun cancelActiveBackup(context: Context) {
        val currentId = VbkBackupProgressBus.progress.value.buildId
        if (currentId.isNotBlank()) {
            VbkBackupProgressBus.requestCancel(currentId)
        }
        WorkManager.getInstance(context).cancelUniqueWork(VbkBackupWorker.UNIQUE_WORK_NAME)
    }
}
