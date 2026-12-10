package com.example.core.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.core.model.Money
import com.example.core.notifications.VanijyaDeepLinks

/**
 * Snapshot state rendered by the Home-Screen Summary Widget.
 * Respects BOTH `hideAmounts` (masks figures with `₹ ••••`) AND `hideWidgetsOnLock` (hides all
 * business figures whenever `isVaultLocked == true`).
 */
data class WidgetSummarySnapshot(
    val businessName: String = "Vanijya",
    val todaySalesPaise: Long = 0L,
    val cashBalancePaise: Long = 0L,
    val decimals: Int = 2,
    val hideAmounts: Boolean = false,
    val hideWidgetsOnLock: Boolean = true,
    val isVaultLocked: Boolean = false
)

data class WidgetDisplayModel(
    val headerTitle: String,
    val salesDisplay: String,
    val cashDisplay: String,
    val statusNote: String,
    val isRedacted: Boolean
)

object WidgetDisplayFormatter {
    fun format(snapshot: WidgetSummarySnapshot): WidgetDisplayModel {
        if (snapshot.hideWidgetsOnLock && snapshot.isVaultLocked) {
            return WidgetDisplayModel(
                headerTitle = "Vanijya",
                salesDisplay = "Locked",
                cashDisplay = "Locked",
                statusNote = "App locked • Tap to unlock",
                isRedacted = true
            )
        }
        if (snapshot.hideAmounts) {
            return WidgetDisplayModel(
                headerTitle = snapshot.businessName.ifBlank { "Vanijya" },
                salesDisplay = "₹ ••••",
                cashDisplay = "₹ ••••",
                statusNote = "Amounts hidden",
                isRedacted = true
            )
        }
        return WidgetDisplayModel(
            headerTitle = snapshot.businessName.ifBlank { "Vanijya" },
            salesDisplay = Money(snapshot.todaySalesPaise).formatIndian(decimals = snapshot.decimals),
            cashDisplay = Money(snapshot.cashBalancePaise).formatIndian(decimals = snapshot.decimals),
            statusNote = "Today's snapshot • Offline",
            isRedacted = false
        )
    }
}

object WidgetSnapshotStore {
    private const val PREFS_NAME = "vanijya_widget_snapshot"
    private const val KEY_BIZ_NAME = "biz_name"
    private const val KEY_TODAY_SALES = "today_sales_paise"
    private const val KEY_CASH_BAL = "cash_balance_paise"
    private const val KEY_DECIMALS = "decimals"
    private const val KEY_HIDE_AMOUNTS = "hide_amounts"
    private const val KEY_HIDE_ON_LOCK = "hide_widgets_on_lock"
    private const val KEY_IS_LOCKED = "is_vault_locked"

    fun saveAndRefresh(context: Context, snapshot: WidgetSummarySnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_BIZ_NAME, snapshot.businessName)
            .putLong(KEY_TODAY_SALES, snapshot.todaySalesPaise)
            .putLong(KEY_CASH_BAL, snapshot.cashBalancePaise)
            .putInt(KEY_DECIMALS, snapshot.decimals)
            .putBoolean(KEY_HIDE_AMOUNTS, snapshot.hideAmounts)
            .putBoolean(KEY_HIDE_ON_LOCK, snapshot.hideWidgetsOnLock)
            .putBoolean(KEY_IS_LOCKED, snapshot.isVaultLocked)
            .apply()
        refreshAllWidgets(context)
    }

    fun updateLockState(context: Context, isLocked: Boolean, hideWidgetsOnLock: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_IS_LOCKED, isLocked)
            .putBoolean(KEY_HIDE_ON_LOCK, hideWidgetsOnLock)
            .apply()
        refreshAllWidgets(context)
    }

    fun load(context: Context): WidgetSummarySnapshot {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSummarySnapshot(
            businessName = sp.getString(KEY_BIZ_NAME, "Vanijya") ?: "Vanijya",
            todaySalesPaise = sp.getLong(KEY_TODAY_SALES, 0L),
            cashBalancePaise = sp.getLong(KEY_CASH_BAL, 0L),
            decimals = sp.getInt(KEY_DECIMALS, 2),
            hideAmounts = sp.getBoolean(KEY_HIDE_AMOUNTS, false),
            hideWidgetsOnLock = sp.getBoolean(KEY_HIDE_ON_LOCK, true),
            isVaultLocked = sp.getBoolean(KEY_IS_LOCKED, false)
        )
    }

    fun refreshAllWidgets(context: Context) {
        runCatching {
            val mgr = AppWidgetManager.getInstance(context)
            val summaryIds = mgr.getAppWidgetIds(ComponentName(context, VanijyaSummaryWidgetProvider::class.java))
            if (summaryIds.isNotEmpty()) {
                VanijyaSummaryWidgetProvider.updateWidgets(context, mgr, summaryIds)
            }
            val quickIds = mgr.getAppWidgetIds(ComponentName(context, VanijyaQuickAddWidgetProvider::class.java))
            if (quickIds.isNotEmpty()) {
                VanijyaQuickAddWidgetProvider.updateWidgets(context, mgr, quickIds)
            }
        }
    }
}

/**
 * Home-screen Widget 1: Today's Sales and Cash Balance (honouring Hide amounts & Hide on lock).
 */
class VanijyaSummaryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val model = WidgetDisplayFormatter.format(WidgetSnapshotStore.load(context))
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                9101,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            ids.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_vanijya_summary).apply {
                    setTextViewText(R.id.widget_summary_title, model.headerTitle)
                    setTextViewText(R.id.widget_summary_sales_value, model.salesDisplay)
                    setTextViewText(R.id.widget_summary_cash_value, model.cashDisplay)
                    setTextViewText(R.id.widget_summary_footer, model.statusNote)
                    setOnClickPendingIntent(R.id.widget_summary_root, openPending)
                }
                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}

/**
 * Home-screen Widget 2: Quick Add (New Sale, Add Expense, Mark Attendance).
 */
class VanijyaQuickAddWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        private fun routeIntent(context: Context, route: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(VanijyaDeepLinks.EXTRA_ALERT_ROUTE, route)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val salePi = routeIntent(context, VanijyaDeepLinks.BILLING_NEW_SALE, 9201)
            val expPi = routeIntent(context, VanijyaDeepLinks.CASH_ADD_EXPENSE, 9202)
            val attPi = routeIntent(context, VanijyaDeepLinks.STAFF_MARK_ATTENDANCE, 9203)

            ids.forEach { widgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_vanijya_quick_add).apply {
                    setOnClickPendingIntent(R.id.widget_quick_new_sale, salePi)
                    setOnClickPendingIntent(R.id.widget_quick_add_expense, expPi)
                    setOnClickPendingIntent(R.id.widget_quick_mark_attendance, attPi)
                }
                manager.updateAppWidget(widgetId, views)
            }
        }
    }
}
