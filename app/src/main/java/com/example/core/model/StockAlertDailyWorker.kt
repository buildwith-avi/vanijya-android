package com.example.core.model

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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.VanijyaApp
import java.util.concurrent.TimeUnit

object StockAlertNotificationHelper {
    const val CHANNEL_ID = "vanijya_stock_alerts"
    const val CHANNEL_NAME = "Stock & Expiry Alerts"
    const val NOTIFICATION_ID = 4102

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
                    description = "Daily offline alerts for low-stock SKUs and expiring batches"
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildAlertMessage(lowStockCount: Int, expiringCount: Int): Pair<String, String>? {
        if (lowStockCount <= 0 && expiringCount <= 0) return null
        val title = when {
            lowStockCount > 0 && expiringCount > 0 -> "Stock & Expiry Attention Needed"
            lowStockCount > 0 -> "$lowStockCount SKU(s) Below Reorder Level"
            else -> "$expiringCount Batch(es) Expiring Soon"
        }
        val parts = buildList {
            if (lowStockCount > 0) add("$lowStockCount low-stock item(s) need reorder")
            if (expiringCount > 0) add("$expiringCount batch(es) expire within 30 days")
        }
        return title to parts.joinToString(" • ")
    }

    fun postDailyStockAlert(
        context: Context,
        companyName: String,
        lowStockCount: Int,
        expiringCount: Int
    ): Boolean {
        val message = buildAlertMessage(lowStockCount, expiringCount) ?: return false
        val appPrefs = (context.applicationContext as? VanijyaApp)?.coreRepository?.appPrefs?.value?.notificationPreferences
            ?: com.example.core.notifications.NotificationPreferences()
        val route = if (lowStockCount > 0) {
            com.example.core.notifications.VanijyaDeepLinks.STOCK_LOW_STOCK
        } else {
            com.example.core.notifications.VanijyaDeepLinks.STOCK_EXPIRING
        }
        return com.example.core.notifications.VanijyaNotificationCenter.postNotification(
            context = context,
            channel = com.example.core.notifications.VanijyaNotificationChannel.STOCK_EXPIRY,
            notificationId = NOTIFICATION_ID,
            title = "${message.first} • $companyName",
            body = message.second,
            alertRoute = route,
            prefsOverride = appPrefs
        )
    }
}

class StockAlertDailyWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as? VanijyaApp ?: return Result.success()
            val metrics = app.coreRepository.getActiveCompanyStockMetricsSnapshot()
                ?: return Result.success()
            StockAlertNotificationHelper.postDailyStockAlert(
                context = applicationContext,
                companyName = "Vanijya",
                lowStockCount = metrics.lowStockItems.size,
                expiringCount = metrics.expiringBatches.size
            )
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

object StockAlertScheduler {
    const val UNIQUE_WORK_NAME = "vanijya_daily_stock_alerts"

    fun scheduleDailyCheck(context: Context) {
        StockAlertNotificationHelper.ensureChannel(context)
        val request = PeriodicWorkRequestBuilder<StockAlertDailyWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
