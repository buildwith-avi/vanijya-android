package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import org.json.JSONObject
import java.util.Calendar

/**
 * Canonical in-app deep-link and launcher-shortcut route keys understood by MainActivity and
 * VanijyaMainShell. Every local notification and widget action attaches one of these routes via
 * `EXTRA_ALERT_ROUTE`.
 */
object VanijyaDeepLinks {
    const val EXTRA_ALERT_ROUTE = "vanijya_alert_route"

    const val STOCK_LOW_STOCK = "stock_low_stock"
    const val STOCK_EXPIRING = "stock_expiring"
    const val STOCK_SCAN_BARCODE = "stock_scan_barcode"
    const val BILLING_NEW_SALE = "billing_new_sale"
    const val BILLING_RECURRING = "billing_recurring"
    const val BILLING_TXN_PREFIX = "billing_txn:"
    const val CASH_ADD_EXPENSE = "cash_add_expense"
    const val CASH_LOANS = "cash_loans"
    const val STAFF_MARK_ATTENDANCE = "staff_mark_attendance"
    const val STAFF_PAYROLL = "staff_payroll"
    const val GST_CALENDAR = "gst_calendar"
    const val TAX_ADVANCE = "tax_advance"
    const val TAX_CA_PACK = "tax_ca_pack"
    const val BACKUP_RESTORE = "backup_restore"
    const val GLOBAL_SEARCH = "global_search"
    const val TOOLS = "tools"

    fun billingDocumentRoute(txnId: String): String = "$BILLING_TXN_PREFIX$txnId"
}

/**
 * Six dedicated offline notification channels — strictly operational, zero promotional channels,
 * zero INTERNET permission.
 */
enum class VanijyaNotificationChannel(
    val channelId: String,
    val displayTitle: String,
    val description: String,
    val importance: Int
) {
    DUE_PAYMENTS(
        channelId = "vanijya_due_payments",
        displayTitle = "Due Payments & Overdue Invoices",
        description = "Overdue invoices, payment follow-ups, cheques due, and loan EMIs",
        importance = NotificationManager.IMPORTANCE_DEFAULT
    ),
    STOCK_EXPIRY(
        channelId = "vanijya_stock_expiry",
        displayTitle = "Low Stock & Expiry Alerts",
        description = "Daily low-stock SKU thresholds and expiring batch reminders",
        importance = NotificationManager.IMPORTANCE_DEFAULT
    ),
    GST_TAX(
        channelId = "vanijya_gst_tax",
        displayTitle = "GST & Tax Due Dates",
        description = "GSTR-1/3B/CMP-08 due dates, advance tax instalments, and FY-end CA Pack reminders",
        importance = NotificationManager.IMPORTANCE_DEFAULT
    ),
    PAYROLL(
        channelId = "vanijya_payroll",
        displayTitle = "Staff & Payroll Reminders",
        description = "Monthly payroll processing reminders and attendance nudges",
        importance = NotificationManager.IMPORTANCE_DEFAULT
    ),
    BACKUP(
        channelId = "vanijya_backup",
        displayTitle = "Backup & Data Safety",
        description = "Backup reminders, auto-backup results, and storage folder permission alerts",
        importance = NotificationManager.IMPORTANCE_DEFAULT
    ),
    RECURRING(
        channelId = "vanijya_recurring",
        displayTitle = "Recurring Documents & Expenses",
        description = "Scheduled recurring invoices, bills, expenses, and budget threshold alerts",
        importance = NotificationManager.IMPORTANCE_DEFAULT
    )
}

/**
 * Per-channel toggle state and quiet hours persisted in AppPreferencesState / SharedPreferences.
 */
data class NotificationPreferences(
    val duePaymentsEnabled: Boolean = true,
    val stockExpiryEnabled: Boolean = true,
    val gstTaxEnabled: Boolean = true,
    val payrollEnabled: Boolean = true,
    val backupEnabled: Boolean = true,
    val recurringEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietStartMinute: Int = 0,
    val quietEndHour: Int = 7,
    val quietEndMinute: Int = 0
) {
    fun isChannelEnabled(channel: VanijyaNotificationChannel): Boolean = when (channel) {
        VanijyaNotificationChannel.DUE_PAYMENTS -> duePaymentsEnabled
        VanijyaNotificationChannel.STOCK_EXPIRY -> stockExpiryEnabled
        VanijyaNotificationChannel.GST_TAX -> gstTaxEnabled
        VanijyaNotificationChannel.PAYROLL -> payrollEnabled
        VanijyaNotificationChannel.BACKUP -> backupEnabled
        VanijyaNotificationChannel.RECURRING -> recurringEnabled
    }

    fun withChannelEnabled(channel: VanijyaNotificationChannel, enabled: Boolean): NotificationPreferences =
        when (channel) {
            VanijyaNotificationChannel.DUE_PAYMENTS -> copy(duePaymentsEnabled = enabled)
            VanijyaNotificationChannel.STOCK_EXPIRY -> copy(stockExpiryEnabled = enabled)
            VanijyaNotificationChannel.GST_TAX -> copy(gstTaxEnabled = enabled)
            VanijyaNotificationChannel.PAYROLL -> copy(payrollEnabled = enabled)
            VanijyaNotificationChannel.BACKUP -> copy(backupEnabled = enabled)
            VanijyaNotificationChannel.RECURRING -> copy(recurringEnabled = enabled)
        }

    fun enabledChannelCount(): Int = VanijyaNotificationChannel.entries.count { isChannelEnabled(it) }

    fun quietHoursLabel(): String {
        return "%02d:%02d – %02d:%02d".format(quietStartHour, quietStartMinute, quietEndHour, quietEndMinute)
    }

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("duePaymentsEnabled", duePaymentsEnabled)
        obj.put("stockExpiryEnabled", stockExpiryEnabled)
        obj.put("gstTaxEnabled", gstTaxEnabled)
        obj.put("payrollEnabled", payrollEnabled)
        obj.put("backupEnabled", backupEnabled)
        obj.put("recurringEnabled", recurringEnabled)
        obj.put("quietHoursEnabled", quietHoursEnabled)
        obj.put("quietStartHour", quietStartHour)
        obj.put("quietStartMinute", quietStartMinute)
        obj.put("quietEndHour", quietEndHour)
        obj.put("quietEndMinute", quietEndMinute)
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String?): NotificationPreferences {
            if (raw.isNullOrBlank()) return NotificationPreferences()
            return runCatching {
                val obj = JSONObject(raw)
                NotificationPreferences(
                    duePaymentsEnabled = obj.optBoolean("duePaymentsEnabled", true),
                    stockExpiryEnabled = obj.optBoolean("stockExpiryEnabled", true),
                    gstTaxEnabled = obj.optBoolean("gstTaxEnabled", true),
                    payrollEnabled = obj.optBoolean("payrollEnabled", true),
                    backupEnabled = obj.optBoolean("backupEnabled", true),
                    recurringEnabled = obj.optBoolean("recurringEnabled", true),
                    quietHoursEnabled = obj.optBoolean("quietHoursEnabled", false),
                    quietStartHour = obj.optInt("quietStartHour", 22).coerceIn(0, 23),
                    quietStartMinute = obj.optInt("quietStartMinute", 0).coerceIn(0, 59),
                    quietEndHour = obj.optInt("quietEndHour", 7).coerceIn(0, 23),
                    quietEndMinute = obj.optInt("quietEndMinute", 0).coerceIn(0, 59)
                )
            }.getOrDefault(NotificationPreferences())
        }
    }
}

object QuietHoursEvaluator {

    /**
     * Returns true when quiet hours are enabled and the local time [hourOfDay]:[minuteOfHour]
     * falls within [quietStart, quietEnd), cleanly supporting overnight spans such as 22:00–07:00.
     */
    fun isQuietAt(
        prefs: NotificationPreferences,
        hourOfDay: Int,
        minuteOfHour: Int
    ): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val nowMin = hourOfDay.coerceIn(0, 23) * 60 + minuteOfHour.coerceIn(0, 59)
        val startMin = prefs.quietStartHour.coerceIn(0, 23) * 60 + prefs.quietStartMinute.coerceIn(0, 59)
        val endMin = prefs.quietEndHour.coerceIn(0, 23) * 60 + prefs.quietEndMinute.coerceIn(0, 59)
        if (startMin == endMin) return false
        return if (startMin < endMin) {
            nowMin in startMin until endMin
        } else {
            // Overnight span (e.g., 22:00 -> 07:00)
            nowMin >= startMin || nowMin < endMin
        }
    }

    fun isQuietNow(prefs: NotificationPreferences, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return isQuietAt(prefs, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    }
}

object VanijyaNotificationCenter {

    private const val PREFS_FILE = "vanijya_notif_prefs"
    private const val KEY_JSON = "notification_preferences_json"

    fun loadPreferences(context: Context): NotificationPreferences {
        val sp = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        return NotificationPreferences.fromJson(sp.getString(KEY_JSON, null))
    }

    fun savePreferences(context: Context, prefs: NotificationPreferences) {
        val sp = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
        sp.edit().putString(KEY_JSON, prefs.toJson()).apply()
    }

    fun ensureAllChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        VanijyaNotificationChannel.entries.forEach { ch ->
            if (manager.getNotificationChannel(ch.channelId) == null) {
                val created = NotificationChannel(ch.channelId, ch.displayTitle, ch.importance).apply {
                    description = ch.description
                }
                manager.createNotificationChannel(created)
            }
        }
    }

    fun shouldDeliver(
        prefs: NotificationPreferences,
        channel: VanijyaNotificationChannel,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!prefs.isChannelEnabled(channel)) return false
        if (QuietHoursEvaluator.isQuietNow(prefs, nowMs)) return false
        return true
    }

    /**
     * Posts an offline local notification on [channel] with a typed deep-link [alertRoute]
     * if the user has enabled the channel, quiet hours are not active, and notification permission
     * is granted. Returns true if posted, false if suppressed.
     */
    fun postNotification(
        context: Context,
        channel: VanijyaNotificationChannel,
        notificationId: Int,
        title: String,
        body: String,
        alertRoute: String,
        nowMs: Long = System.currentTimeMillis(),
        prefsOverride: NotificationPreferences? = null
    ): Boolean {
        val prefs = prefsOverride ?: loadPreferences(context)
        if (!shouldDeliver(prefs, channel, nowMs)) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        ensureAllChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(VanijyaDeepLinks.EXTRA_ALERT_ROUTE, alertRoute)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channel.channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }
}
