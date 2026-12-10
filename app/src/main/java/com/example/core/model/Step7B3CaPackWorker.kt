package com.example.core.model

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.VanijyaApp
import com.example.core.database.CaPackLogEntity
import com.example.core.pdf.CaPackCancelledException
import com.example.core.pdf.Step7B3CaPackBuilder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * In-process live progress & cancellation bus for the foreground CA Pack WorkManager job.
 * Also keeps any optional ZIP password strictly in volatile memory (never written to WorkManager DB).
 */
object CaPackProgressBus {
    private val _progress = MutableStateFlow(CaPackBuildProgress())
    val progress: StateFlow<CaPackBuildProgress> = _progress.asStateFlow()

    private val cancelRequested = AtomicBoolean(false)
    private val volatilePasswordRef = AtomicReference<String>("")

    fun beginBuild(fyCode: String, password: String) {
        cancelRequested.set(false)
        volatilePasswordRef.set(password)
        _progress.value = CaPackBuildProgress(
            buildId = UUID.randomUUID().toString(),
            fyCode = fyCode,
            phase = CaPackBuildPhase.RUNNING,
            percent = 1,
            currentMessage = "Starting CA Pack job...",
            isPasswordProtected = password.isNotBlank()
        )
    }

    fun consumePassword(): String = volatilePasswordRef.getAndSet("")

    fun update(state: CaPackBuildProgress) {
        _progress.value = state
    }

    fun requestCancel() {
        cancelRequested.set(true)
        val cur = _progress.value
        if (cur.phase == CaPackBuildPhase.RUNNING) {
            _progress.value = cur.copy(currentMessage = "Cancelling & cleaning up partial archive...")
        }
    }

    fun isCancelRequested(): Boolean = cancelRequested.get()

    fun reset() {
        cancelRequested.set(false)
        volatilePasswordRef.set("")
        _progress.value = CaPackBuildProgress()
    }
}

/**
 * Foreground WorkManager job (`foregroundServiceType="dataSync"`) that streams the CA Pack ZIP
 * directly to app-private `files/exports/ca_packs/` without exhausting memory on large datasets.
 */
class Step7B3CaPackWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo =
        createForegroundInfo("Preparing CA Pack...", 5)

    override suspend fun doWork(): Result {
        val companyId = inputData.getString(KEY_COMPANY_ID).orEmpty()
        val fyCode = inputData.getString(KEY_FY_CODE).orEmpty().ifBlank { "FY 2025-26" }
        val sectionsArr = inputData.getStringArray(KEY_SECTIONS)?.toSet()
            ?: Step7B3Constants.DEFAULT_SELECTED_PACK_SECTIONS
        val includePdf = inputData.getBoolean(KEY_INCLUDE_PDF, true)
        val includeExcel = inputData.getBoolean(KEY_INCLUDE_EXCEL, true)
        val includeCsv = inputData.getBoolean(KEY_INCLUDE_CSV, true)
        val includeGst = inputData.getBoolean(KEY_INCLUDE_GST_JSON_XLSX, true)
        val includeInvoices = inputData.getBoolean(KEY_INCLUDE_INVOICE_PDFS, false)
        val includeAttachments = inputData.getBoolean(KEY_INCLUDE_ATTACHMENTS, false)
        val password = CaPackProgressBus.consumePassword()

        val options = CaPackBuildOptions(
            companyId = companyId,
            fyCode = fyCode,
            selectedSections = sectionsArr,
            includePdf = includePdf,
            includeExcel = includeExcel,
            includeCsv = includeCsv,
            includeGstJsonAndExcel = includeGst,
            includeInvoicePdfs = includeInvoices,
            includeAttachments = includeAttachments,
            zipPassword = password
        )

        runCatching { setForeground(createForegroundInfo("Building CA Pack ($fyCode)...", 2)) }

        val app = applicationContext as? VanijyaApp
            ?: return Result.failure(workDataOf("error" to "Application context unavailable"))

        return try {
            val input = app.coreRepository.loadCaPackInputData(companyId, fyCode)
            val result = Step7B3CaPackBuilder.buildPack(
                context = applicationContext,
                options = options,
                input = input,
                onProgress = { state ->
                    CaPackProgressBus.update(state)
                    setProgressAsync(
                        workDataOf(
                            "percent" to state.percent,
                            "message" to state.currentMessage
                        )
                    )
                    if (state.phase == CaPackBuildPhase.RUNNING) {
                        runCatching {
                            setForegroundAsync(createForegroundInfo(state.currentMessage, state.percent))
                        }
                    }
                },
                isCancelled = { isStopped || CaPackProgressBus.isCancelRequested() }
            )

            val now = System.currentTimeMillis()
            app.coreRepository.recordCaPackLog(
                CaPackLogEntity(
                    id = result.buildId,
                    companyId = companyId,
                    fyCode = result.fyCode,
                    lawVersion = result.lawVersion,
                    fileName = result.fileName,
                    localPath = result.outputFile.absolutePath,
                    sizeBytes = result.fileSizeBytes,
                    fileCount = result.totalFilesCount,
                    sectionsCsv = options.selectedSections.joinToString(","),
                    formatsCsv = buildList {
                        if (options.includePdf) add("PDF")
                        if (options.includeExcel) add("XLSX")
                        if (options.includeCsv) add("CSV")
                        if (options.includeGstJsonAndExcel) add("GST_JSON")
                    }.joinToString(","),
                    isPasswordProtected = result.isPasswordProtected,
                    checklistSummary = result.checklist.summaryLine,
                    status = "COMPLETED",
                    createdAt = now,
                    updatedAt = now
                )
            )
            Result.success(
                workDataOf(
                    "file_path" to result.outputFile.absolutePath,
                    "file_name" to result.fileName,
                    "file_size" to result.fileSizeBytes
                )
            )
        } catch (_: CaPackCancelledException) {
            Result.success(workDataOf("cancelled" to true))
        } catch (t: Throwable) {
            Result.failure(workDataOf("error" to (t.message ?: "Failed to build CA Pack")))
        }
    }

    private fun createForegroundInfo(message: String, percent: Int): ForegroundInfo {
        ensureChannel(applicationContext)
        val notif = NotificationCompat.Builder(applicationContext, CA_PACK_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Building Vanijya CA Pack")
            .setContentText(message)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, percent.coerceIn(0, 100), false)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIF_CA_PACK_PROGRESS_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIF_CA_PACK_PROGRESS_ID, notif)
        }
    }

    companion object {
        const val CA_PACK_CHANNEL_ID = "vanijya_ca_pack_export"
        const val NOTIF_CA_PACK_PROGRESS_ID = 5273
        const val UNIQUE_WORK_NAME = "vanijya_ca_pack_builder_job"

        const val KEY_COMPANY_ID = "company_id"
        const val KEY_FY_CODE = "fy_code"
        const val KEY_SECTIONS = "sections"
        const val KEY_INCLUDE_PDF = "include_pdf"
        const val KEY_INCLUDE_EXCEL = "include_excel"
        const val KEY_INCLUDE_CSV = "include_csv"
        const val KEY_INCLUDE_GST_JSON_XLSX = "include_gst"
        const val KEY_INCLUDE_INVOICE_PDFS = "include_invoices"
        const val KEY_INCLUDE_ATTACHMENTS = "include_attachments"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                if (mgr.getNotificationChannel(CA_PACK_CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CA_PACK_CHANNEL_ID,
                        "CA Pack Export Progress",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "Live progress while compiling offline CA Pack ZIP archives"
                    }
                    mgr.createNotificationChannel(ch)
                }
            }
        }
    }
}

object CaPackWorkScheduler {
    fun enqueueBuild(context: Context, options: CaPackBuildOptions) {
        Step7B3CaPackWorker.ensureChannel(context)
        CaPackProgressBus.beginBuild(options.fyCode, options.zipPassword)
        val req = OneTimeWorkRequestBuilder<Step7B3CaPackWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(
                workDataOf(
                    Step7B3CaPackWorker.KEY_COMPANY_ID to options.companyId,
                    Step7B3CaPackWorker.KEY_FY_CODE to options.fyCode,
                    Step7B3CaPackWorker.KEY_SECTIONS to options.selectedSections.toTypedArray(),
                    Step7B3CaPackWorker.KEY_INCLUDE_PDF to options.includePdf,
                    Step7B3CaPackWorker.KEY_INCLUDE_EXCEL to options.includeExcel,
                    Step7B3CaPackWorker.KEY_INCLUDE_CSV to options.includeCsv,
                    Step7B3CaPackWorker.KEY_INCLUDE_GST_JSON_XLSX to options.includeGstJsonAndExcel,
                    Step7B3CaPackWorker.KEY_INCLUDE_INVOICE_PDFS to options.includeInvoicePdfs,
                    Step7B3CaPackWorker.KEY_INCLUDE_ATTACHMENTS to options.includeAttachments
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            Step7B3CaPackWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            req
        )
    }

    fun cancelActiveBuild(context: Context) {
        CaPackProgressBus.requestCancel()
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork(Step7B3CaPackWorker.UNIQUE_WORK_NAME)
        }
    }
}
