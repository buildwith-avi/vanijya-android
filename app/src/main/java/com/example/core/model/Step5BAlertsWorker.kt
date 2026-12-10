package com.example.core.model

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.VanijyaApp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object FinanceAlertNotificationHelper {
    const val CHANNEL_ID = "vanijya_finance_alerts"
    const val CHANNEL_NAME = "Budgets, Recurring Expenses & Loan EMIs"
    const val NOTIF_BUDGET_ID = 5201
    const val NOTIF_RECURRING_ID = 5202
    const val NOTIF_LOAN_EMI_ID = 5203
    const val NOTIF_PAYROLL_DUE_ID = 5204
    const val NOTIF_GST_DUE_ID = 5205
    const val NOTIF_ADVANCE_TAX_DUE_ID = 5206
    const val NOTIF_CA_PACK_REMINDER_ID = 5207
    const val NOTIF_BACKUP_REMINDER_ID = 5208
    const val NOTIF_AUTO_BACKUP_PERMISSION_ID = 5209

    private const val PREFS_NAME = "vanijya_finance_alert_throttle"
    private const val KEY_LAST_BUDGET_DAY = "last_budget_alert_day"
    private const val KEY_LAST_EMI_DAY = "last_emi_alert_day"
    private const val KEY_LAST_PAYROLL_DAY = "last_payroll_due_alert_day"
    private const val KEY_LAST_GST_DUE_DAY = "last_gst_due_alert_day"
    private const val KEY_LAST_ADVANCE_TAX_DUE_DAY = "last_advance_tax_due_alert_day"
    private const val KEY_LAST_CA_PACK_REMINDER_DAY = "last_ca_pack_reminder_day"
    private const val KEY_LAST_BACKUP_REMINDER_DAY = "last_backup_reminder_day"

    fun ensureChannel(context: Context) {
        com.example.core.notifications.VanijyaNotificationCenter.ensureAllChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Offline alerts for category budget thresholds, due recurring expenses, and loan EMI reminders"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    private fun todayKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    /**
     * Posts a budget threshold alert (80% / 100%) at most once per calendar day.
     */
    fun postBudgetAlertIfEligible(
        context: Context,
        alerts: List<CategoryBudgetStatus>,
        nowMs: Long = System.currentTimeMillis(),
        forceIgnoreThrottle: Boolean = false
    ): Boolean {
        if (alerts.isEmpty()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayKey = todayKey(nowMs)
        if (!forceIgnoreThrottle && prefs.getString(KEY_LAST_BUDGET_DAY, "") == dayKey) {
            return false
        }
        val exceeded = alerts.filter { it.alertLevel == BudgetAlertLevel.EXCEEDED_100 }
        val warning = alerts.filter { it.alertLevel == BudgetAlertLevel.WARNING_80 }
        val title = when {
            exceeded.isNotEmpty() -> "${exceeded.size} Budget(s) Exceeded 100%"
            else -> "${warning.size} Budget(s) Passed 80%"
        }
        val summary = alerts.take(3).joinToString(" • ") {
            "${it.categoryName}: ${it.utilizationPercent}% (${Money(it.spentPaise).formatIndian()} / ${Money(it.limitPaise).formatIndian()})"
        }
        val sent = dispatchNotification(context, NOTIF_BUDGET_ID, title, summary, "expenses")
        if (sent) {
            prefs.edit().putString(KEY_LAST_BUDGET_DAY, dayKey).apply()
        }
        return sent
    }

    fun postRecurringExpenseReminder(
        context: Context,
        autoPostedCount: Int,
        pendingAskCount: Int,
        sampleTitle: String
    ): Boolean {
        if (autoPostedCount <= 0 && pendingAskCount <= 0) return false
        val title = when {
            pendingAskCount > 0 -> "$pendingAskCount Recurring Expense(s) Awaiting Approval"
            else -> "$autoPostedCount Recurring Expense(s) Auto-Posted"
        }
        val body = when {
            pendingAskCount > 0 -> "Review and post $sampleTitle from Expenses > Recurring."
            else -> "Posted $sampleTitle to Expenses and Cash/Bank automatically."
        }
        return dispatchNotification(context, NOTIF_RECURRING_ID, title, body, "expenses")
    }

    fun postDueEmiAlertIfEligible(
        context: Context,
        dueEmis: List<Pair<com.example.core.database.LoanEntity, com.example.core.database.LoanScheduleEntity>>,
        nowMs: Long = System.currentTimeMillis(),
        forceIgnoreThrottle: Boolean = false
    ): Boolean {
        if (dueEmis.isEmpty()) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayKey = todayKey(nowMs)
        if (!forceIgnoreThrottle && prefs.getString(KEY_LAST_EMI_DAY, "") == dayKey) {
            return false
        }
        val first = dueEmis.first()
        val title = if (dueEmis.size == 1) {
            "Loan EMI Due: ${first.first.loanName}"
        } else {
            "${dueEmis.size} Loan EMIs Due / Overdue"
        }
        val body = "${first.first.loanName} EMI #${first.second.installmentNo} (${Money(first.second.emiAmountPaise).formatIndian()}) is due."
        val sent = dispatchNotification(context, NOTIF_LOAN_EMI_ID, title, body, "loans")
        if (sent) {
            prefs.edit().putString(KEY_LAST_EMI_DAY, dayKey).apply()
        }
        return sent
    }

    /**
     * Posts a once-a-day local notification when payday has passed and payroll for the target month
     * has not yet been run.
     */
    fun postPayrollDueAlertIfEligible(
        context: Context,
        alert: PayrollDueAlertState,
        nowMs: Long = System.currentTimeMillis(),
        forceIgnoreThrottle: Boolean = false
    ): Boolean {
        if (!alert.isDue) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayKey = todayKey(nowMs)
        if (!forceIgnoreThrottle && prefs.getString(KEY_LAST_PAYROLL_DAY, "") == dayKey) {
            return false
        }
        val title = alert.message.ifBlank { "Payroll for ${alert.targetMonthLabel} not run yet" }
        val body = "Open Staff > Payroll to review attendance and run monthly salaries."
        val sent = dispatchNotification(context, NOTIF_PAYROLL_DUE_ID, title, body, "payroll")
        if (sent) {
            prefs.edit().putString(KEY_LAST_PAYROLL_DAY, dayKey).apply()
        }
        return sent
    }

    /**
     * Posts a local GST filing due-date notification at most once per calendar day,
     * strictly 3 days before and on the due date (alert.shouldNotifyToday == true).
     */
    fun postGstDueAlertIfEligible(
        context: Context,
        alert: GstNextDueAlertState,
        nowMs: Long = System.currentTimeMillis(),
        forceIgnoreThrottle: Boolean = false
    ): Boolean {
        if (!alert.hasAlert || !alert.shouldNotifyToday) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayKey = todayKey(nowMs)
        if (!forceIgnoreThrottle && prefs.getString(KEY_LAST_GST_DUE_DAY, "") == dayKey) {
            return false
        }
        val title = alert.message.ifBlank { "GST Return Due: ${alert.returnType} (${alert.periodLabel})" }
        val body = "Open GST > Filing Calendar to prepare export files or record your ARN. Verify due dates on the portal."
        val sent = dispatchNotification(context, NOTIF_GST_DUE_ID, title, body, "gst")
        if (sent) {
            prefs.edit().putString(KEY_LAST_GST_DUE_DAY, dayKey).apply()
        }
        return sent
    }

    /**
     * Posts a local Advance Tax due-date notification at most once per calendar day,
     * strictly 3 days before and on the due date (alert.shouldNotifyToday == true).
     */
    fun postAdvanceTaxDueAlertIfEligible(
        context: Context,
        alert: AdvanceTaxDueAlertState,
        nowMs: Long = System.currentTimeMillis(),
        forceIgnoreThrottle: Boolean = false
    ): Boolean {
        if (!alert.hasAlert || !alert.shouldNotifyToday) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayKey = todayKey(nowMs)
        if (!forceIgnoreThrottle && prefs.getString(KEY_LAST_ADVANCE_TAX_DUE_DAY, "") == dayKey) {
            return false
        }
        val title = alert.message.ifBlank { "Advance Tax Due: ${alert.instalmentLabel} (${alert.dueDateLabel})" }
        val body = "Open Tax and ITR > Advance Tax to review estimated tax and record challans. ${Step7B2Constants.TAX_DISCLAIMER_NOTE}."
        val sent = dispatchNotification(context, NOTIF_ADVANCE_TAX_DUE_ID, title, body, "tax_itr")
        if (sent) {
            prefs.edit().putString(KEY_LAST_ADVANCE_TAX_DUE_DAY, dayKey).apply()
        }
        return sent
    }

    /**
     * Step 7B-3: Posts the FY-end "Prepare your CA Pack" reminder at most once per calendar day.
     */
    fun postCaPackReminderIfEligible(
        context: Context,
        reminder: CaPackReminderState,
        nowMs: Long = System.currentTimeMillis(),
        forceIgnoreThrottle: Boolean = false
    ): Boolean {
        if (!reminder.shouldRemind) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayKey = todayKey(nowMs)
        if (!forceIgnoreThrottle && prefs.getString(KEY_LAST_CA_PACK_REMINDER_DAY, "") == dayKey) {
            return false
        }
        val title = reminder.title.ifBlank { "Prepare your CA Pack" }
        val body = reminder.subtitle.ifBlank { "Open Tax and ITR > CA Pack to prepare your FY-end bundle for your CA." }
        val sent = dispatchNotification(context, NOTIF_CA_PACK_REMINDER_ID, title, body, "tax_ca_pack")
        if (sent) {
            prefs.edit().putString(KEY_LAST_CA_PACK_REMINDER_DAY, dayKey).apply()
        }
        return sent
    }

    /**
     * Step 8B: Posts at most one local backup reminder per calendar day when the last backup
     * is older than the user's configured reminderDays (default 7) or has never been created.
     */
    fun postBackupReminderIfEligible(
        context: Context,
        health: com.example.core.backup.BackupHealthSummary,
        nowMs: Long = System.currentTimeMillis(),
        forceIgnoreThrottle: Boolean = false
    ): Boolean {
        if (!health.shouldNotifyReminder) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayKey = todayKey(nowMs)
        if (!forceIgnoreThrottle && prefs.getString(KEY_LAST_BACKUP_REMINDER_DAY, "") == dayKey) {
            return false
        }
        val title = if (health.lastBackupAtMs <= 0L) {
            "Create your first Vanijya backup"
        } else {
            "Backup overdue (${health.ageDays} days)"
        }
        val body = if (health.lastBackupAtMs <= 0L) {
            "Your business data is stored only on this phone. Export an encrypted .vbk backup now."
        } else {
            "${health.relativeLabel}. Open Backup and Restore to save a fresh encrypted .vbk copy."
        }
        val sent = dispatchNotification(context, NOTIF_BACKUP_REMINDER_ID, title, body, "backup")
        if (sent) {
            prefs.edit().putString(KEY_LAST_BACKUP_REMINDER_DAY, dayKey).apply()
        }
        return sent
    }

    /**
     * Step 8B: Posts an immediate local notification when auto-backup loses its SAF folder permission.
     */
    fun postAutoBackupPermissionLostNotification(
        context: Context,
        message: String
    ): Boolean {
        return dispatchNotification(
            context = context,
            notificationId = NOTIF_AUTO_BACKUP_PERMISSION_ID,
            title = "Auto-backup folder permission needed",
            body = message.ifBlank { "Vanijya lost access to your auto-backup folder. Tap to pick the folder again." },
            alertRoute = "backup"
        )
    }

    private fun dispatchNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        alertRoute: String
    ): Boolean {
        val channel = when (notificationId) {
            NOTIF_PAYROLL_DUE_ID -> com.example.core.notifications.VanijyaNotificationChannel.PAYROLL
            NOTIF_GST_DUE_ID, NOTIF_ADVANCE_TAX_DUE_ID, NOTIF_CA_PACK_REMINDER_ID ->
                com.example.core.notifications.VanijyaNotificationChannel.GST_TAX
            NOTIF_BACKUP_REMINDER_ID, NOTIF_AUTO_BACKUP_PERMISSION_ID ->
                com.example.core.notifications.VanijyaNotificationChannel.BACKUP
            NOTIF_RECURRING_ID -> com.example.core.notifications.VanijyaNotificationChannel.RECURRING
            else -> com.example.core.notifications.VanijyaNotificationChannel.DUE_PAYMENTS
        }
        val appPrefs = (context.applicationContext as? VanijyaApp)?.coreRepository?.appPrefs?.value?.notificationPreferences
            ?: com.example.core.notifications.NotificationPreferences()
        return com.example.core.notifications.VanijyaNotificationCenter.postNotification(
            context = context,
            channel = channel,
            notificationId = notificationId,
            title = title,
            body = body,
            alertRoute = alertRoute,
            prefsOverride = appPrefs
        )
    }
}

class Step5BFinanceAlertWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as? VanijyaApp ?: return Result.success()
            val snapshot = app.coreRepository.runDailyFinanceChecksSnapshot()
                ?: return Result.success()

            if (snapshot.autoPostedCount > 0 || snapshot.pendingAskCount > 0) {
                FinanceAlertNotificationHelper.postRecurringExpenseReminder(
                    context = applicationContext,
                    autoPostedCount = snapshot.autoPostedCount,
                    pendingAskCount = snapshot.pendingAskCount,
                    sampleTitle = snapshot.sampleRecurringTitle
                )
            }
            if (snapshot.budgetAlerts.isNotEmpty()) {
                FinanceAlertNotificationHelper.postBudgetAlertIfEligible(
                    context = applicationContext,
                    alerts = snapshot.budgetAlerts
                )
            }
            if (snapshot.dueEmis.isNotEmpty()) {
                FinanceAlertNotificationHelper.postDueEmiAlertIfEligible(
                    context = applicationContext,
                    dueEmis = snapshot.dueEmis
                )
            }
            snapshot.payrollDueAlert?.takeIf { it.isDue }?.let { alert ->
                FinanceAlertNotificationHelper.postPayrollDueAlertIfEligible(
                    context = applicationContext,
                    alert = alert
                )
            }
            snapshot.gstDueAlert?.takeIf { it.hasAlert && it.shouldNotifyToday }?.let { gstAlert ->
                FinanceAlertNotificationHelper.postGstDueAlertIfEligible(
                    context = applicationContext,
                    alert = gstAlert
                )
            }
            snapshot.advanceTaxDueAlert?.takeIf { it.hasAlert && it.shouldNotifyToday }?.let { taxAlert ->
                FinanceAlertNotificationHelper.postAdvanceTaxDueAlertIfEligible(
                    context = applicationContext,
                    alert = taxAlert
                )
            }
            snapshot.caPackReminder?.takeIf { it.shouldRemind }?.let { caRem ->
                FinanceAlertNotificationHelper.postCaPackReminderIfEligible(
                    context = applicationContext,
                    reminder = caRem
                )
            }
            val backupHealth = app.coreRepository.evaluateBackupHealthSnapshot()
            if (backupHealth.shouldNotifyReminder) {
                FinanceAlertNotificationHelper.postBackupReminderIfEligible(
                    context = applicationContext,
                    health = backupHealth
                )
            }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

object Step5BFinanceAlertScheduler {
    const val UNIQUE_WORK_NAME = "vanijya_daily_finance_alerts"

    fun scheduleDailyCheck(context: Context) {
        FinanceAlertNotificationHelper.ensureChannel(context)
        val request = PeriodicWorkRequestBuilder<Step5BFinanceAlertWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
