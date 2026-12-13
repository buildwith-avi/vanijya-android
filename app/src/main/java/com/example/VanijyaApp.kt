package com.example

import android.app.Application
import android.os.StrictMode
import com.example.core.backup.AutoBackupPasswordVault
import com.example.core.backup.VbkRestoreEngine
import com.example.core.database.CoreRepository
import com.example.core.database.DatabaseModule
import com.example.core.database.VanijyaDatabase
import com.example.core.diagnostics.AppDiagnosticsStore
import com.example.core.diagnostics.DeviceResourceGuards
import com.example.core.model.Step5BFinanceAlertScheduler
import com.example.core.model.StockAlertScheduler
import com.example.core.security.KeystoreSqlCipherManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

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
    private val vaultLock = Any()

    @Volatile
    var interruptedRestoreRecoveredOnStartup: Boolean = false
        private set

    private val _startupVaultState = MutableStateFlow<StartupVaultState>(StartupVaultState.Checking)
    val startupVaultState: StateFlow<StartupVaultState> = _startupVaultState.asStateFlow()

    /**
     * Incremented whenever the vault is wiped & recreated (Reset App or Corrupted Vault Reset),
     * forcing MainActivity to bind a fresh VanijyaViewModel instance against the new DB handle.
     */
    private val _vaultSessionVersion = MutableStateFlow(1)
    val vaultSessionVersion: StateFlow<Int> = _vaultSessionVersion.asStateFlow()

    @Volatile
    private var _databaseInstance: VanijyaDatabase? = null

    @Volatile
    private var _coreRepository: CoreRepository? = null

    val databaseInstance: VanijyaDatabase
        get() = synchronized(vaultLock) {
            _databaseInstance ?: DatabaseModule.provideVanijyaDatabase(applicationContext).also {
                _databaseInstance = it
            }
        }

    val coreRepository: CoreRepository
        get() = synchronized(vaultLock) {
            _coreRepository ?: buildCoreRepository(databaseInstance).also {
                _coreRepository = it
            }
        }

    private fun buildCoreRepository(db: VanijyaDatabase): CoreRepository {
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
        return CoreRepository(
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
        // Apply mirrored theme synchronously before any Activity or Compose frame draws
        // so fresh installs launch in Light even on phones set to system Dark Mode.
        val initialTheme = com.example.ui.theme.ThemePreferenceMirror.read(this)
        com.example.ui.theme.ThemePreferenceMirror.applyAppCompatNightMode(initialTheme)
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

        // Dispatch all disk, Keystore, SQLCipher, integrity-check, cache cleanup, and WorkManager
        // setup off the main thread so cold start never blocks the UI thread.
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
            val healthy = verifyStartupVaultIntegritySync()
            if (healthy) {
                runPostVaultStartupTasks()
            }
        }
    }

    private suspend fun runPostVaultStartupTasks() {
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

    private fun verifyStartupVaultIntegritySync(): Boolean {
        val result = runCatching {
            val db = databaseInstance
            val repo = coreRepository
            val sqlDb = db.openHelper.readableDatabase
            val checkMsg = sqlDb.query("PRAGMA quick_check").use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0) ?: "ok"
                } else {
                    "ok"
                }
            }
            // Touch repo reference so prefs are hydrated on IO before UI binds
            repo.appPrefs.value
            checkMsg
        }
        return result.fold(
            onSuccess = { msg ->
                if (msg.equals("ok", ignoreCase = true)) {
                    _startupVaultState.value = StartupVaultState.Healthy
                    true
                } else {
                    AppDiagnosticsStore.record(this@VanijyaApp, "ERROR", "DbIntegrity", "PRAGMA quick_check failed: $msg")
                    _startupVaultState.value = StartupVaultState.Corrupted("Database quick_check failed: $msg")
                    false
                }
            },
            onFailure = { err ->
                AppDiagnosticsStore.recordError(this@VanijyaApp, "DbStartup", err)
                synchronized(vaultLock) {
                    runCatching { _databaseInstance?.close() }
                    _databaseInstance = null
                    _coreRepository = null
                }
                _startupVaultState.value = StartupVaultState.Corrupted(
                    err.message ?: "Unable to open encrypted local database."
                )
                false
            }
        )
    }

    fun verifyStartupVaultIntegrity() {
        _startupVaultState.value = StartupVaultState.Checking
        appScope.launch {
            val healthy = verifyStartupVaultIntegritySync()
            if (healthy) {
                runPostVaultStartupTasks()
            }
        }
    }

    /**
     * Finalizes a confirmed "Reset app" wipe by closing the active Room/SQLCipher database,
     * deleting all database files (.db, -wal, -shm), clearing Keystore keys, discarding cached
     * handles, bumping [vaultSessionVersion], and opening a fresh empty vault so the app
     * returns cleanly to First-Run Setup just like a brand-new install.
     */
    fun finalizeHardResetAsync() {
        _startupVaultState.value = StartupVaultState.Checking
        com.example.ui.theme.ThemePreferenceMirror.resetToLight(this)
        appScope.launch {
            closeAndDeleteVaultFilesLocked()
            com.example.ui.theme.ThemePreferenceMirror.resetToLight(this@VanijyaApp)
            _vaultSessionVersion.value = _vaultSessionVersion.value + 1
            verifyStartupVaultIntegritySync()
        }
    }

    fun resetCorruptedVaultFileAndRecover() {
        _startupVaultState.value = StartupVaultState.Checking
        com.example.ui.theme.ThemePreferenceMirror.resetToLight(this)
        appScope.launch {
            closeAndDeleteVaultFilesLocked()
            // Also wipe onboarding/app prefs so user lands cleanly on Welcome / Restore
            runCatching {
                getSharedPreferences("vanijya_app_prefs", MODE_PRIVATE).edit().clear().commit()
            }
            com.example.ui.theme.ThemePreferenceMirror.resetToLight(this@VanijyaApp)
            AppDiagnosticsStore.record(this@VanijyaApp, "WARN", "DbRecovery", "Corrupted vault reset by user")
            _vaultSessionVersion.value = _vaultSessionVersion.value + 1
            verifyStartupVaultIntegritySync()
        }
    }

    private fun closeAndDeleteVaultFilesLocked() {
        synchronized(vaultLock) {
            runCatching { _databaseInstance?.close() }
            _databaseInstance = null
            _coreRepository = null
        }
        runCatching {
            deleteDatabase(VanijyaDatabase.DATABASE_NAME)
            getDatabasePath("${VanijyaDatabase.DATABASE_NAME}-wal").delete()
            getDatabasePath("${VanijyaDatabase.DATABASE_NAME}-shm").delete()
            getDatabasePath("${VanijyaDatabase.DATABASE_NAME}-journal").delete()
            val dbDir = getDatabasePath(VanijyaDatabase.DATABASE_NAME).parentFile
            if (dbDir != null && dbDir.exists()) {
                dbDir.listFiles()?.forEach { f: File ->
                    if (f.name.startsWith(VanijyaDatabase.DATABASE_NAME)) {
                        f.delete()
                    }
                }
            }
        }
        KeystoreSqlCipherManager.clearVaultKey(this)
        AutoBackupPasswordVault.clearPassword(this)
    }
}
