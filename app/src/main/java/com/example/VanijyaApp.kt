package com.example

import android.app.Application
import android.os.StrictMode
import com.example.core.backup.VbkRestoreEngine
import com.example.core.database.CoreRepository
import com.example.core.database.DatabaseModule
import com.example.core.database.VanijyaDatabase
import com.example.core.diagnostics.AppDiagnosticsStore
import com.example.core.diagnostics.DeviceResourceGuards
import com.example.core.model.Step5BFinanceAlertScheduler
import com.example.core.model.StockAlertScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Startup vault integrity state evaluated asynchronously on Dispatchers.IO so cold start
 * stays fast and never blocks the main thread.
 */
sealed class StartupVaultState {
    data object Checking : StartupVaultState()
    data object Healthy : StartupVaultState()
    data class Corrupted(val summary: String) : StartupVaultState()
}

class VanijyaApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var interruptedRestoreRecoveredOnStartup: Boolean = false
        private set

    private val _startupVaultState = MutableStateFlow<StartupVaultState>(StartupVaultState.Healthy)
    val startupVaultState: StateFlow<StartupVaultState> = _startupVaultState.asStateFlow()

    val databaseInstance: VanijyaDatabase by lazy {
        DatabaseModule.provideVanijyaDatabase(applicationContext)
    }

    val coreRepository: CoreRepository by lazy {
        val db = databaseInstance
        val coreDao = DatabaseModule.provideCoreDao(db)
        val step2Dao = DatabaseModule.provideStep2Dao(db)
        val step3ADao = DatabaseModule.provideStep3ADao(db)
        val step5ADao = DatabaseModule.provideStep5ADao(db)
        val step5BDao = DatabaseModule.provideStep5BDao(db)
        val step6ADao = DatabaseModule.provideStep6ADao(db)
        val step6BDao = DatabaseModule.provideStep6BDao(db)
        val step7A1Dao = DatabaseModule.provideStep7A1Dao(db)
        val step7A2Dao = DatabaseModule.provideStep7A2Dao(db)
        val step7B1Dao = DatabaseModule.provideStep7B1Dao(db)
        val step7B2Dao = DatabaseModule.provideStep7B2Dao(db)
        val step7B3Dao = DatabaseModule.provideStep7B3Dao(db)
        val step8ADao = DatabaseModule.provideStep8ADao(db)
        val step9BDao = DatabaseModule.provideStep9BDao(db)
        CoreRepository(
            coreDao = coreDao,
            context = applicationContext,
            step2Dao = step2Dao,
            step3ADao = step3ADao,
            step5ADao = step5ADao,
            step5BDao = step5BDao,
            step6ADao = step6ADao,
            step6BDao = step6BDao,
            step7A1Dao = step7A1Dao,
            step7A2Dao = step7A2Dao,
            step7B1Dao = step7B1Dao,
            step7B2Dao = step7B2Dao,
            step7B3Dao = step7B3Dao,
            step8ADao = step8ADao,
            step9BDao = step9BDao,
            database = db
        )
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectCustomSlowCalls()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedSqlLiteObjects()
                    .detectLeakedClosableObjects()
                    .detectActivityLeaks()
                    .penaltyLog()
                    .build()
            )
        }
        AppDiagnosticsStore.installUncaughtExceptionHandler(this)

        // Dispatch all disk, database, integrity-check, cache cleanup, and WorkManager work
        // off the main thread for sub-1.5s cold start and StrictMode cleanliness.
        appScope.launch {
            runCatching {
                com.example.core.notifications.VanijyaNotificationCenter.ensureAllChannels(this@VanijyaApp)
            }
            runCatching {
                interruptedRestoreRecoveredOnStartup =
                    VbkRestoreEngine.cleanupInterruptedRestoreOnStartup(this@VanijyaApp)
            }
            runCatching {
                val cleaned = DeviceResourceGuards.cleanupStaleTempCacheFiles(this@VanijyaApp)
                if (cleaned > 0) {
                    AppDiagnosticsStore.record(this@VanijyaApp, "INFO", "CacheCleanup", "Removed $cleaned stale temporary files")
                }
            }
            verifyStartupVaultIntegrity()
            runCatching {
                val purgeOutcome = com.example.core.database.FirmDeleteEngine.purgeExpiredDeletedFirms(
                    context = this@VanijyaApp,
                    database = databaseInstance
                )
                if (purgeOutcome.purgedCompanyIds.isNotEmpty()) {
                    AppDiagnosticsStore.record(
                        this@VanijyaApp,
                        "INFO",
                        "FirmAutoPurge",
                        "Auto-purged ${purgeOutcome.purgedCompanyIds.size} expired firm(s) after 30 days"
                    )
                }
            }
            runCatching {
                val storage = DeviceResourceGuards.checkStorageHealth(this@VanijyaApp)
                if (storage.isLow) {
                    AppDiagnosticsStore.record(
                        this@VanijyaApp,
                        "WARN",
                        "Storage",
                        "Low internal storage (${storage.availableMb} MB free)"
                    )
                }
                StockAlertScheduler.scheduleDailyCheck(this@VanijyaApp)
                Step5BFinanceAlertScheduler.scheduleDailyCheck(this@VanijyaApp)
                com.example.core.backup.AutoBackupScheduler.syncSchedule(
                    this@VanijyaApp,
                    coreRepository.appPrefs.value.autoBackupSettings
                )
            }
        }
    }

    fun verifyStartupVaultIntegrity() {
        appScope.launch {
            val result = runCatching {
                val db = databaseInstance.openHelper.readableDatabase
                db.query("PRAGMA quick_check").use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(0) ?: "ok"
                    } else {
                        "ok"
                    }
                }
            }
            result.onSuccess { msg ->
                if (msg.equals("ok", ignoreCase = true)) {
                    _startupVaultState.value = StartupVaultState.Healthy
                } else {
                    AppDiagnosticsStore.record(this@VanijyaApp, "ERROR", "DbIntegrity", "PRAGMA quick_check failed: $msg")
                    _startupVaultState.value = StartupVaultState.Corrupted("Database quick_check failed: $msg")
                }
            }.onFailure { err ->
                AppDiagnosticsStore.recordError(this@VanijyaApp, "DbStartup", err)
                _startupVaultState.value = StartupVaultState.Corrupted(
                    err.message ?: "Unable to open encrypted local database."
                )
            }
        }
    }

    fun resetCorruptedVaultFileAndRecover() {
        appScope.launch {
            runCatching {
                databaseInstance.close()
            }
            runCatching {
                deleteDatabase(VanijyaDatabase.DATABASE_NAME)
                getDatabasePath("${VanijyaDatabase.DATABASE_NAME}-wal").delete()
                getDatabasePath("${VanijyaDatabase.DATABASE_NAME}-shm").delete()
            }
            AppDiagnosticsStore.record(this@VanijyaApp, "WARN", "DbRecovery", "Corrupted vault reset by user")
            _startupVaultState.value = StartupVaultState.Healthy
        }
    }
}
