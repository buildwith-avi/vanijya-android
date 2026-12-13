package com.example.core.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.AppRole
import com.example.core.model.BundledHsnDirectoryLoader
import com.example.core.model.GstAdditionalChargeInput
import com.example.core.model.GstCalculationEngine
import com.example.core.model.GstDocumentInput
import com.example.core.model.GstLineInput
import com.example.core.model.GstTaxCategory
import com.example.core.model.IndianNumberToWords
import com.example.core.model.ItemImportPreviewRow
import com.example.core.model.Money
import com.example.core.model.PartyImportPreviewRow
import com.example.core.model.RecurringInvoiceNotificationHelper
import com.example.core.model.RolePermissionDefaults
import com.example.core.model.SalesDocTypes
import com.example.core.model.StockCostingMethod
import com.example.core.pdf.PdfPrintSettings
import com.example.core.security.PinHasher
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.room.withTransaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private val Context.vanijyaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vanijya_settings_datastore"
)

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED Black")
}

enum class AutoLockTimeout(val label: String, val timeoutMs: Long) {
    IMMEDIATELY("Immediately", 0L),
    ONE_MINUTE("1 min", 60_000L),
    FIVE_MINUTES("5 min", 300_000L)
}

enum class RoundingModeOption(val label: String) {
    NEAREST("Nearest"),
    UP("Up"),
    DOWN("Down")
}

data class AppPreferencesState(
    val activeCompanyId: String = "",
    val activeUserId: String = "",
    val activeUserName: String = "Owner",
    val activeUserRole: AppRole = AppRole.OWNER,
    val activeUserRoleName: String = AppRole.OWNER.name,
    val languageCode: String = "en",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val reduceGlassEffects: Boolean = false,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.ONE_MINUTE,
    val appLockEnabled: Boolean = true,
    val appLockTipDismissed: Boolean = false,
    val hideAmounts: Boolean = false,
    val blockScreenshots: Boolean = false,
    val hideWidgetsOnLock: Boolean = true,
    val biometricEnabled: Boolean = true,
    val notificationPreferences: com.example.core.notifications.NotificationPreferences = com.example.core.notifications.NotificationPreferences(),
    val invoicePrefix: String = "INV/26-27/",
    val invoiceStartingNumber: Long = 1L,
    val fyStartMonth: Int = 4,
    val roundingMode: RoundingModeOption = RoundingModeOption.NEAREST,
    val roundingNearestRupee: Boolean = true,
    val decimalPlaces: Int = 2,
    val dateFormatPattern: String = "dd MMM yyyy",
    val showVanijyaPdfFooter: Boolean = true,
    val pdfPrintSettings: PdfPrintSettings = PdfPrintSettings(),
    val stockCostingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
    val onboardingCompleted: Boolean = false,
    val gettingStartedDismissed: Boolean = false,
    val autoBackupSettings: com.example.core.backup.AutoBackupSettings = com.example.core.backup.AutoBackupSettings()
)

@Singleton
class CoreRepository @Inject constructor(
    private val coreDao: CoreDao,
    @param:ApplicationContext private val context: Context,
    private val step2Dao: Step2Dao? = null,
    private val step3ADao: Step3ADao? = null,
    private val step5ADao: Step5ADao? = null,
    private val step5BDao: Step5BDao? = null,
    private val step6ADao: Step6ADao? = null,
    private val step6BDao: Step6BDao? = null,
    private val step7A1Dao: Step7A1Dao? = null,
    private val step7A2Dao: Step7A2Dao? = null,
    private val step7B1Dao: Step7B1Dao? = null,
    private val step7B2Dao: Step7B2Dao? = null,
    private val step7B3Dao: Step7B3Dao? = null,
    private val step8ADao: Step8ADao? = null,
    private val step9BDao: Step9BDao? = null,
    private val database: VanijyaDatabase? = null
) {
    private val prefs = context.getSharedPreferences("vanijya_app_prefs", Context.MODE_PRIVATE)
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun applicationContext(): Context = context.applicationContext

    private object Keys {
        val ACTIVE_COMPANY_ID = stringPreferencesKey("active_company_id")
        val ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        val ACTIVE_USER_NAME = stringPreferencesKey("active_user_name")
        val ACTIVE_USER_ROLE = stringPreferencesKey("active_user_role")
        val ACTIVE_USER_ROLE_NAME = stringPreferencesKey("active_user_role_name")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REDUCE_GLASS_EFFECTS = booleanPreferencesKey("reduce_glass_effects")
        val AUTO_LOCK_TIMEOUT = stringPreferencesKey("auto_lock_timeout")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_TIP_DISMISSED = booleanPreferencesKey("app_lock_tip_dismissed")
        val HIDE_AMOUNTS = booleanPreferencesKey("hide_amounts")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val HIDE_WIDGETS_ON_LOCK = booleanPreferencesKey("hide_widgets_on_lock")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val NOTIFICATION_PREFS_JSON = stringPreferencesKey("notification_prefs_json")
        val INVOICE_PREFIX = stringPreferencesKey("invoice_prefix")
        val INVOICE_STARTING_NO = longPreferencesKey("invoice_starting_no")
        val FY_START_MONTH = intPreferencesKey("fy_start_month")
        val ROUNDING_MODE = stringPreferencesKey("rounding_mode")
        val DECIMAL_PLACES = intPreferencesKey("decimal_places")
        val DATE_FORMAT = stringPreferencesKey("date_format_pattern")
        val SHOW_VANIJYA_PDF_FOOTER = booleanPreferencesKey("show_vanijya_pdf_footer")
        val PDF_PRINT_SETTINGS_JSON = stringPreferencesKey("pdf_print_settings_json")
        val STOCK_COSTING_METHOD = stringPreferencesKey("stock_costing_method")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val GETTING_STARTED_DISMISSED = booleanPreferencesKey("getting_started_dismissed")
        val AUTO_BACKUP_SETTINGS_JSON = stringPreferencesKey("auto_backup_settings_json")
    }

    private val setupMutex = Mutex()
    private val completedSetupOps = mutableMapOf<String, CompanyEntity>()

    private val _appPrefs = MutableStateFlow(loadPrefsFromDisk())
    val appPrefs: StateFlow<AppPreferencesState> = _appPrefs.asStateFlow()

    init {
        repoScope.launch {
            val activeId = _appPrefs.value.activeCompanyId
            if (activeId.isNotBlank()) {
                val exists = runCatching {
                    coreDao.getCompaniesNow().any { it.id == activeId && !it.isDeleted }
                }.getOrDefault(false)
                if (exists) {
                    ensureCompanyReferenceDefaults(activeId)
                }
            }
            runCatching {
                context.vanijyaDataStore.data.collectLatest { ds ->
                    if (ds.asMap().isNotEmpty()) {
                        val current = _appPrefs.value
                        val roleStr = ds[Keys.ACTIVE_USER_ROLE] ?: current.activeUserRole.name
                        val themeStr = ds[Keys.THEME_MODE] ?: current.themeMode.name
                        val lockStr = ds[Keys.AUTO_LOCK_TIMEOUT] ?: current.autoLockTimeout.name
                        val roundStr = ds[Keys.ROUNDING_MODE] ?: current.roundingMode.name
                        val roundingMode = runCatching { RoundingModeOption.valueOf(roundStr) }
                            .getOrDefault(current.roundingMode)
                        val nextCompanyId = ds[Keys.ACTIVE_COMPANY_ID] ?: current.activeCompanyId
                        _appPrefs.value = current.copy(
                            activeCompanyId = nextCompanyId,
                            activeUserId = ds[Keys.ACTIVE_USER_ID] ?: current.activeUserId,
                            activeUserName = ds[Keys.ACTIVE_USER_NAME] ?: current.activeUserName,
                            activeUserRole = runCatching { AppRole.valueOf(roleStr) }.getOrDefault(current.activeUserRole),
                            activeUserRoleName = ds[Keys.ACTIVE_USER_ROLE_NAME] ?: roleStr,
                            languageCode = ds[Keys.LANGUAGE_CODE] ?: current.languageCode,
                            themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(current.themeMode),
                            reduceGlassEffects = ds[Keys.REDUCE_GLASS_EFFECTS] ?: current.reduceGlassEffects,
                            autoLockTimeout = runCatching { AutoLockTimeout.valueOf(lockStr) }.getOrDefault(current.autoLockTimeout),
                            appLockEnabled = ds[Keys.APP_LOCK_ENABLED] ?: current.appLockEnabled,
                            appLockTipDismissed = ds[Keys.APP_LOCK_TIP_DISMISSED] ?: current.appLockTipDismissed,
                            hideAmounts = ds[Keys.HIDE_AMOUNTS] ?: current.hideAmounts,
                            blockScreenshots = ds[Keys.BLOCK_SCREENSHOTS] ?: current.blockScreenshots,
                            hideWidgetsOnLock = ds[Keys.HIDE_WIDGETS_ON_LOCK] ?: current.hideWidgetsOnLock,
                            biometricEnabled = ds[Keys.BIOMETRIC_ENABLED] ?: current.biometricEnabled,
                            notificationPreferences = ds[Keys.NOTIFICATION_PREFS_JSON]?.let {
                                com.example.core.notifications.NotificationPreferences.fromJson(it)
                            } ?: current.notificationPreferences,
                            invoicePrefix = ds[Keys.INVOICE_PREFIX] ?: current.invoicePrefix,
                            invoiceStartingNumber = ds[Keys.INVOICE_STARTING_NO] ?: current.invoiceStartingNumber,
                            fyStartMonth = ds[Keys.FY_START_MONTH] ?: current.fyStartMonth,
                            roundingMode = roundingMode,
                            roundingNearestRupee = roundingMode == RoundingModeOption.NEAREST,
                            decimalPlaces = ds[Keys.DECIMAL_PLACES] ?: current.decimalPlaces,
                            dateFormatPattern = ds[Keys.DATE_FORMAT] ?: current.dateFormatPattern,
                            showVanijyaPdfFooter = ds[Keys.SHOW_VANIJYA_PDF_FOOTER] ?: current.showVanijyaPdfFooter,
                            pdfPrintSettings = ds[Keys.PDF_PRINT_SETTINGS_JSON]?.let {
                                PdfPrintSettings.fromJsonString(it, ds[Keys.SHOW_VANIJYA_PDF_FOOTER] ?: current.showVanijyaPdfFooter)
                            } ?: current.pdfPrintSettings.copy(showVanijyaFooter = ds[Keys.SHOW_VANIJYA_PDF_FOOTER] ?: current.showVanijyaPdfFooter),
                            stockCostingMethod = ds[Keys.STOCK_COSTING_METHOD]?.let {
                                runCatching { StockCostingMethod.valueOf(it) }.getOrDefault(current.stockCostingMethod)
                            } ?: current.stockCostingMethod,
                            onboardingCompleted = ds[Keys.ONBOARDING_COMPLETED] ?: current.onboardingCompleted,
                            gettingStartedDismissed = ds[Keys.GETTING_STARTED_DISMISSED] ?: current.gettingStartedDismissed,
                            autoBackupSettings = ds[Keys.AUTO_BACKUP_SETTINGS_JSON]?.let {
                                deserializeAutoBackupSettings(it)
                            } ?: current.autoBackupSettings
                        )
                        if (nextCompanyId.isNotBlank()) {
                            val exists = runCatching {
                                coreDao.getCompaniesNow().any { it.id == nextCompanyId && !it.isDeleted }
                            }.getOrDefault(false)
                            if (exists) {
                                ensureCompanyReferenceDefaults(nextCompanyId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadPrefsFromDisk(): AppPreferencesState {
        val roleStr = prefs.getString("active_user_role", AppRole.OWNER.name) ?: AppRole.OWNER.name
        val roleNameStr = prefs.getString("active_user_role_name", roleStr) ?: roleStr
        val themeStr = prefs.getString("theme_mode", ThemeMode.LIGHT.name) ?: ThemeMode.LIGHT.name
        val lockStr = prefs.getString("auto_lock_timeout", AutoLockTimeout.ONE_MINUTE.name) ?: AutoLockTimeout.ONE_MINUTE.name
        val roundStr = prefs.getString("rounding_mode", RoundingModeOption.NEAREST.name) ?: RoundingModeOption.NEAREST.name
        val roundingMode = runCatching { RoundingModeOption.valueOf(roundStr) }.getOrDefault(RoundingModeOption.NEAREST)
        return AppPreferencesState(
            activeCompanyId = prefs.getString("active_company_id", "") ?: "",
            activeUserId = prefs.getString("active_user_id", "") ?: "",
            activeUserName = prefs.getString("active_user_name", "Owner") ?: "Owner",
            activeUserRole = runCatching { AppRole.valueOf(roleStr) }.getOrDefault(AppRole.OWNER),
            activeUserRoleName = roleNameStr,
            languageCode = prefs.getString("language_code", "en") ?: "en",
            themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.LIGHT),
            reduceGlassEffects = prefs.getBoolean("reduce_glass_effects", false),
            autoLockTimeout = runCatching { AutoLockTimeout.valueOf(lockStr) }.getOrDefault(AutoLockTimeout.ONE_MINUTE),
            appLockEnabled = prefs.getBoolean("app_lock_enabled", true),
            appLockTipDismissed = prefs.getBoolean("app_lock_tip_dismissed", false),
            hideAmounts = prefs.getBoolean("hide_amounts", false),
            blockScreenshots = prefs.getBoolean("block_screenshots", false),
            hideWidgetsOnLock = prefs.getBoolean("hide_widgets_on_lock", true),
            biometricEnabled = prefs.getBoolean("biometric_enabled", true),
            notificationPreferences = com.example.core.notifications.NotificationPreferences.fromJson(
                prefs.getString("notification_prefs_json", null)
            ),
            invoicePrefix = prefs.getString("invoice_prefix", "INV/26-27/") ?: "INV/26-27/",
            invoiceStartingNumber = prefs.getLong("invoice_starting_no", 1L),
            fyStartMonth = prefs.getInt("fy_start_month", 4),
            roundingMode = roundingMode,
            roundingNearestRupee = roundingMode == RoundingModeOption.NEAREST,
            decimalPlaces = prefs.getInt("decimal_places", 2),
            dateFormatPattern = prefs.getString("date_format_pattern", "dd MMM yyyy") ?: "dd MMM yyyy",
            showVanijyaPdfFooter = prefs.getBoolean("show_vanijya_pdf_footer", true),
            pdfPrintSettings = PdfPrintSettings.fromJsonString(
                prefs.getString("pdf_print_settings_json", null),
                prefs.getBoolean("show_vanijya_pdf_footer", true)
            ),
            stockCostingMethod = runCatching {
                StockCostingMethod.valueOf(
                    prefs.getString("stock_costing_method", StockCostingMethod.WEIGHTED_AVERAGE.name)
                        ?: StockCostingMethod.WEIGHTED_AVERAGE.name
                )
            }.getOrDefault(StockCostingMethod.WEIGHTED_AVERAGE),
            onboardingCompleted = prefs.getBoolean("onboarding_completed", false),
            gettingStartedDismissed = prefs.getBoolean("getting_started_dismissed", false),
            autoBackupSettings = deserializeAutoBackupSettings(
                prefs.getString("auto_backup_settings_json", null)
            )
        )
    }

    private fun serializeAutoBackupSettings(s: com.example.core.backup.AutoBackupSettings): String {
        val obj = org.json.JSONObject()
        obj.put("enabled", s.enabled)
        obj.put("folderTreeUri", s.folderTreeUri)
        obj.put("folderDisplayName", s.folderDisplayName)
        obj.put("frequency", s.frequency.name)
        obj.put("hourOfDay", s.hourOfDay)
        obj.put("minuteOfHour", s.minuteOfHour)
        obj.put("triggerAfterTransactions", s.triggerAfterTransactions)
        obj.put("transactionsSinceLastBackup", s.transactionsSinceLastBackup)
        obj.put("keepCopies", s.keepCopies)
        obj.put("useSavedPassword", s.useSavedPassword)
        obj.put("hasSavedPassword", s.hasSavedPassword)
        obj.put("reminderDays", s.reminderDays)
        obj.put("lastAutoBackupAtMs", s.lastAutoBackupAtMs)
        obj.put("lastAutoBackupStatus", s.lastAutoBackupStatus)
        obj.put("lastAutoBackupMessage", s.lastAutoBackupMessage)
        obj.put("firstInvoiceTipDismissed", s.firstInvoiceTipDismissed)
        return obj.toString()
    }

    private fun deserializeAutoBackupSettings(raw: String?): com.example.core.backup.AutoBackupSettings {
        val hasVaultPw = runCatching {
            com.example.core.backup.AutoBackupPasswordVault.hasSavedPassword(context)
        }.getOrDefault(false)
        if (raw.isNullOrBlank()) {
            return com.example.core.backup.AutoBackupSettings(hasSavedPassword = hasVaultPw)
        }
        return runCatching {
            val obj = org.json.JSONObject(raw)
            val freq = runCatching {
                com.example.core.backup.AutoBackupFrequency.valueOf(
                    obj.optString("frequency", com.example.core.backup.AutoBackupFrequency.DAILY.name)
                )
            }.getOrDefault(com.example.core.backup.AutoBackupFrequency.DAILY)
            com.example.core.backup.AutoBackupSettings(
                enabled = obj.optBoolean("enabled", false),
                folderTreeUri = obj.optString("folderTreeUri", ""),
                folderDisplayName = obj.optString("folderDisplayName", ""),
                frequency = freq,
                hourOfDay = obj.optInt("hourOfDay", 21).coerceIn(0, 23),
                minuteOfHour = obj.optInt("minuteOfHour", 0).coerceIn(0, 59),
                triggerAfterTransactions = obj.optInt("triggerAfterTransactions", 50).coerceIn(0, 5000),
                transactionsSinceLastBackup = obj.optInt("transactionsSinceLastBackup", 0).coerceAtLeast(0),
                keepCopies = obj.optInt("keepCopies", 7).coerceIn(1, 50),
                useSavedPassword = obj.optBoolean("useSavedPassword", false),
                hasSavedPassword = hasVaultPw || obj.optBoolean("hasSavedPassword", false),
                reminderDays = obj.optInt("reminderDays", 7).coerceIn(1, 90),
                lastAutoBackupAtMs = obj.optLong("lastAutoBackupAtMs", 0L),
                lastAutoBackupStatus = obj.optString("lastAutoBackupStatus", ""),
                lastAutoBackupMessage = obj.optString("lastAutoBackupMessage", ""),
                firstInvoiceTipDismissed = obj.optBoolean("firstInvoiceTipDismissed", false)
            )
        }.getOrDefault(com.example.core.backup.AutoBackupSettings(hasSavedPassword = hasVaultPw))
    }

    // Step 1 Flows
    fun observeCompanies(): Flow<List<CompanyEntity>> = coreDao.observeCompanies()
    fun observeRecentlyDeletedCompanies(): Flow<List<CompanyEntity>> = coreDao.observeRecentlyDeletedCompanies()
    fun observeFirmActivityLogs(): Flow<List<FirmActivityLogEntity>> = coreDao.observeFirmActivityLogs()

    fun inspectFirmData(companyId: String): FirmDataSummary {
        val db = database ?: return FirmDataSummary(companyId = companyId, businessName = "")
        return FirmDeleteEngine.inspectFirmData(context, db, companyId)
    }

    fun softDeleteFirm(companyId: String, actorRole: AppRole): Result<FirmDataSummary> {
        val db = database ?: return Result.failure(IllegalStateException("Database unavailable"))
        return FirmDeleteEngine.softDeleteFirm(
            context = context,
            database = db,
            companyId = companyId,
            activeCompanyId = appPrefs.value.activeCompanyId,
            actorRole = actorRole
        )
    }

    fun restoreFirm(companyId: String, actorRole: AppRole): Result<String> {
        val db = database ?: return Result.failure(IllegalStateException("Database unavailable"))
        return FirmDeleteEngine.restoreFirm(
            database = db,
            companyId = companyId,
            actorRole = actorRole
        )
    }

    fun permanentlyDeleteFirm(companyId: String, actorRole: AppRole): Result<Int> {
        val db = database ?: return Result.failure(IllegalStateException("Database unavailable"))
        return FirmDeleteEngine.permanentlyDeleteFirm(
            context = context,
            database = db,
            companyId = companyId,
            actorRole = actorRole,
            activeCompanyId = appPrefs.value.activeCompanyId
        )
    }

    fun backupSingleFirm(
        company: CompanyEntity,
        destinationUri: android.net.Uri?,
        password: CharArray?
    ): Result<com.example.core.backup.VbkBackupResult> {
        val db = database ?: return Result.failure(IllegalStateException("Database unavailable"))
        return runCatching {
            val fallbackDir = java.io.File(context.filesDir, "backups").apply { mkdirs() }
            val fallbackFile = if (destinationUri == null) {
                java.io.File(fallbackDir, com.example.core.backup.VbkConstants.buildBackupFileName(company.businessName))
            } else null
            val options = com.example.core.backup.VbkBackupOptions(
                companyId = company.id,
                businessName = company.businessName,
                destinationMode = com.example.core.backup.VbkDestinationMode.SAF_FILE,
                destinationUriString = destinationUri?.toString(),
                destinationLabel = if (destinationUri != null) "Selected folder" else "App backups folder",
                includeMedia = true,
                encryptWithPassword = password != null && password.isNotEmpty(),
                outputFileOverride = fallbackFile,
                singleCompanyOnlyId = company.id
            )
            com.example.core.backup.VbkBackupEngine.createBackup(
                context = context,
                database = db,
                prefs = appPrefs.value,
                options = options,
                password = password
            )
        }
    }

    fun observeUsers(companyId: String): Flow<List<AppUserEntity>> = coreDao.observeUsers(companyId)
    fun observeRolePermissions(companyId: String): Flow<List<RolePermissionEntity>> = coreDao.observeRolePermissions(companyId)
    fun observeTaxRates(companyId: String): Flow<List<TaxRateEntity>> = coreDao.observeTaxRates(companyId)
    fun observeNumberSeries(companyId: String): Flow<List<NumberSeriesEntity>> = coreDao.observeNumberSeries(companyId)
    fun observeHsnMaster(companyId: String): Flow<List<HsnMasterEntity>> = coreDao.observeHsnMaster(companyId)
    fun observeRecentAuditLogs(companyId: String): Flow<List<AuditLogEntity>> = coreDao.observeRecentAuditLogs(companyId)
    fun observeFinancialYears(companyId: String): Flow<List<FinancialYearEntity>> = coreDao.observeFinancialYears(companyId)

    // Step 2 Flows — Parties
    fun observeParties(companyId: String): Flow<List<PartyEntity>> =
        step2Dao?.observeParties(companyId) ?: emptyFlow()

    fun observePartyAddresses(companyId: String): Flow<List<PartyAddressEntity>> =
        step2Dao?.observePartyAddresses(companyId) ?: emptyFlow()

    fun observePartyGroups(companyId: String): Flow<List<PartyGroupEntity>> =
        step2Dao?.observePartyGroups(companyId) ?: emptyFlow()

    fun observePartyCustomFields(companyId: String): Flow<List<PartyCustomFieldEntity>> =
        step2Dao?.observePartyCustomFields(companyId) ?: emptyFlow()

    fun observeAllPartyLedgerEntries(companyId: String): Flow<List<PartyLedgerEntryEntity>> =
        step2Dao?.observeAllPartyLedgerEntries(companyId) ?: emptyFlow()

    // Step 2 Flows — Items & Stock
    fun observeItems(companyId: String): Flow<List<ItemEntity>> =
        step2Dao?.observeItems(companyId) ?: emptyFlow()

    fun observeItemCategories(companyId: String): Flow<List<ItemCategoryEntity>> =
        step2Dao?.observeItemCategories(companyId) ?: emptyFlow()

    fun observeItemUnits(companyId: String): Flow<List<ItemUnitEntity>> =
        step2Dao?.observeItemUnits(companyId) ?: emptyFlow()

    fun observeUnitConversions(companyId: String): Flow<List<UnitConversionEntity>> =
        step2Dao?.observeUnitConversions(companyId) ?: emptyFlow()

    fun observeItemBatches(companyId: String): Flow<List<ItemBatchEntity>> =
        step2Dao?.observeItemBatches(companyId) ?: emptyFlow()

    fun observeItemSerials(companyId: String): Flow<List<ItemSerialEntity>> =
        step2Dao?.observeItemSerials(companyId) ?: emptyFlow()

    fun observeItemVariants(companyId: String): Flow<List<ItemVariantEntity>> =
        step2Dao?.observeItemVariants(companyId) ?: emptyFlow()

    fun observeWarehouses(companyId: String): Flow<List<WarehouseEntity>> =
        step2Dao?.observeWarehouses(companyId) ?: emptyFlow()

    fun observeStockLedger(companyId: String): Flow<List<StockLedgerEntity>> =
        step2Dao?.observeStockLedger(companyId) ?: emptyFlow()

    fun observeStockAdjustments(companyId: String): Flow<List<StockAdjustmentEntity>> =
        step2Dao?.observeStockAdjustments(companyId) ?: emptyFlow()

    fun observeStockTransfers(companyId: String): Flow<List<StockTransferEntity>> =
        step2Dao?.observeStockTransfers(companyId) ?: emptyFlow()

    fun observeItemBundles(companyId: String): Flow<List<ItemBundleEntity>> =
        step2Dao?.observeItemBundles(companyId) ?: emptyFlow()

    fun observePriceLists(companyId: String): Flow<List<PriceListEntity>> =
        step2Dao?.observePriceLists(companyId) ?: emptyFlow()

    fun observePriceListItems(companyId: String): Flow<List<PriceListItemEntity>> =
        step2Dao?.observePriceListItems(companyId) ?: emptyFlow()

    // Step 3A Flows — GST Sales Documents, Links, Payments, Allocations, Cheques & Recurring Templates
    fun observeTransactions(companyId: String): Flow<List<TxnEntity>> =
        step3ADao?.observeTransactions(companyId) ?: emptyFlow()

    fun observeTxnLines(companyId: String): Flow<List<TxnLineEntity>> =
        step3ADao?.observeAllTxnLines(companyId) ?: emptyFlow()

    fun observeTxnCharges(companyId: String): Flow<List<TxnChargeEntity>> =
        step3ADao?.observeAllTxnCharges(companyId) ?: emptyFlow()

    fun observeTxnTaxLines(companyId: String): Flow<List<TxnTaxLineEntity>> =
        step3ADao?.observeAllTxnTaxLines(companyId) ?: emptyFlow()

    fun observeTxnLinks(companyId: String): Flow<List<TxnLinkEntity>> =
        step3ADao?.observeTxnLinks(companyId) ?: emptyFlow()

    fun observePayments(companyId: String): Flow<List<PaymentEntity>> =
        step3ADao?.observePayments(companyId) ?: emptyFlow()

    fun observePaymentAllocations(companyId: String): Flow<List<PaymentAllocationEntity>> =
        step3ADao?.observeAllPaymentAllocations(companyId) ?: emptyFlow()

    fun observeCheques(companyId: String): Flow<List<ChequeEntity>> =
        step3ADao?.observeCheques(companyId) ?: emptyFlow()

    fun observeRecurringTemplates(companyId: String): Flow<List<RecurringTemplateEntity>> =
        step3ADao?.observeRecurringTemplates(companyId) ?: emptyFlow()

    // Step 4A Flows — FIFO Stock Cost Layers & Production Entries
    fun observeStockCostLayers(companyId: String): Flow<List<StockCostLayerEntity>> =
        step3ADao?.observeStockCostLayers(companyId) ?: emptyFlow()

    fun observeProductionEntries(companyId: String): Flow<List<ProductionEntryEntity>> =
        step3ADao?.observeProductionEntries(companyId) ?: emptyFlow()

    fun observeProductionMaterials(companyId: String): Flow<List<ProductionMaterialEntity>> =
        step3ADao?.observeProductionMaterials(companyId) ?: emptyFlow()

    // Step 5A Flows — Cash Book, Bank Accounts, Bank Entries, Reconciliation & Day Closings
    fun observeBankAccounts(companyId: String): Flow<List<BankAccountEntity>> =
        step5ADao?.observeBankAccounts(companyId) ?: emptyFlow()

    fun observeCashEntries(companyId: String): Flow<List<CashEntryEntity>> =
        step5ADao?.observeCashEntries(companyId) ?: emptyFlow()

    fun observeBankEntries(companyId: String): Flow<List<BankEntryEntity>> =
        step5ADao?.observeBankEntries(companyId) ?: emptyFlow()

    fun observeBankReconciliations(companyId: String): Flow<List<BankReconciliationEntity>> =
        step5ADao?.observeBankReconciliations(companyId) ?: emptyFlow()

    fun observeCashDayClosingSettings(companyId: String): Flow<List<SettingEntity>> =
        step5ADao?.observeCashDayClosingSettings(companyId) ?: emptyFlow()

    // Step 5B Flows — Expenses, Categories, Other Income, Budgets, Loans, Loan Schedules & Recurring Expenses
    fun observeExpenseCategories(companyId: String): Flow<List<ExpenseCategoryEntity>> =
        step5BDao?.observeExpenseCategories(companyId) ?: emptyFlow()

    fun observeExpenses(companyId: String): Flow<List<ExpenseEntity>> =
        step5BDao?.observeExpenses(companyId) ?: emptyFlow()

    fun observeOtherIncomes(companyId: String): Flow<List<OtherIncomeEntity>> =
        step5BDao?.observeOtherIncomes(companyId) ?: emptyFlow()

    fun observeBudgets(companyId: String): Flow<List<BudgetEntity>> =
        step5BDao?.observeBudgets(companyId) ?: emptyFlow()

    fun observeLoans(companyId: String): Flow<List<LoanEntity>> =
        step5BDao?.observeLoans(companyId) ?: emptyFlow()

    fun observeLoanSchedules(companyId: String): Flow<List<LoanScheduleEntity>> =
        step5BDao?.observeLoanSchedules(companyId) ?: emptyFlow()

    fun observeRecurringExpenses(companyId: String): Flow<List<RecurringTemplateEntity>> =
        step5BDao?.observeRecurringExpenses(companyId) ?: emptyFlow()

    // Step 6A Flows — Employees, Documents, Salary Structures, Attendance, Leave & Holidays
    fun observeEmployees(companyId: String): Flow<List<EmployeeEntity>> =
        step6ADao?.observeEmployees(companyId) ?: emptyFlow()

    fun observeEmployeeDocuments(companyId: String): Flow<List<EmployeeDocumentEntity>> =
        step6ADao?.observeEmployeeDocuments(companyId) ?: emptyFlow()

    fun observeSalaryStructures(companyId: String): Flow<List<SalaryStructureEntity>> =
        step6ADao?.observeSalaryStructures(companyId) ?: emptyFlow()

    fun observeAttendance(companyId: String): Flow<List<AttendanceEntity>> =
        step6ADao?.observeAttendance(companyId) ?: emptyFlow()

    fun observeLeaveTypes(companyId: String): Flow<List<LeaveTypeEntity>> =
        step6ADao?.observeLeaveTypes(companyId) ?: emptyFlow()

    fun observeLeaveBalances(companyId: String): Flow<List<LeaveBalanceEntity>> =
        step6ADao?.observeLeaveBalances(companyId) ?: emptyFlow()

    fun observeLeaveRequests(companyId: String): Flow<List<LeaveRequestEntity>> =
        step6ADao?.observeLeaveRequests(companyId) ?: emptyFlow()

    fun observeHolidays(companyId: String): Flow<List<HolidayEntity>> =
        step6ADao?.observeHolidays(companyId) ?: emptyFlow()

    // Step 6B Flows — Payroll Settings, Payroll Runs, Lines, Payments, Advances, Recoveries & Payslips
    fun observePayrollSettings(companyId: String): Flow<List<PayrollSettingEntity>> =
        step6BDao?.observePayrollSettings(companyId) ?: emptyFlow()

    fun observePayrollRuns(companyId: String): Flow<List<PayrollRunEntity>> =
        step6BDao?.observePayrollRuns(companyId) ?: emptyFlow()

    fun observePayrollLines(companyId: String): Flow<List<PayrollLineEntity>> =
        step6BDao?.observePayrollLines(companyId) ?: emptyFlow()

    fun observePayrollPayments(companyId: String): Flow<List<PayrollPaymentEntity>> =
        step6BDao?.observePayrollPayments(companyId) ?: emptyFlow()

    fun observeAdvanceLoans(companyId: String): Flow<List<AdvanceLoanEntity>> =
        step6BDao?.observeAdvanceLoans(companyId) ?: emptyFlow()

    fun observeAdvanceRecoveries(companyId: String): Flow<List<AdvanceRecoveryEntity>> =
        step6BDao?.observeAdvanceRecoveries(companyId) ?: emptyFlow()

    fun observePayslips(companyId: String): Flow<List<PayslipEntity>> =
        step6BDao?.observePayslips(companyId) ?: emptyFlow()

    // Step 7A-1 Flows — GST Settings, Return Snapshots & Export History
    fun observeGstSettings(companyId: String): Flow<List<GstSettingEntity>> =
        step7A1Dao?.observeGstSettings(companyId) ?: emptyFlow()

    fun observeGstReturnSnapshots(companyId: String): Flow<List<GstReturnSnapshotEntity>> =
        step7A1Dao?.observeGstReturnSnapshots(companyId) ?: emptyFlow()

    fun observeGstExportLogs(companyId: String): Flow<List<GstExportLogEntity>> =
        step7A1Dao?.observeGstExportLogs(companyId) ?: emptyFlow()

    // Step 7A-2 Flows — Due Dates, E-Invoice, E-Way Bill & GSTR-2B Reconciliation
    fun observeGstDueDates(companyId: String): Flow<List<GstDueDateEntity>> =
        step7A2Dao?.observeGstDueDates(companyId) ?: emptyFlow()

    fun observeEinvoiceInfos(companyId: String): Flow<List<EinvoiceInfoEntity>> =
        step7A2Dao?.observeEinvoiceInfos(companyId) ?: emptyFlow()

    fun observeEwayInfos(companyId: String): Flow<List<EwayInfoEntity>> =
        step7A2Dao?.observeEwayInfos(companyId) ?: emptyFlow()

    fun observeGstr2bImports(companyId: String): Flow<List<Gstr2bImportEntity>> =
        step7A2Dao?.observeGstr2bImports(companyId) ?: emptyFlow()

    fun observeGstr2bRows(companyId: String): Flow<List<Gstr2bRowEntity>> =
        step7A2Dao?.observeGstr2bRows(companyId) ?: emptyFlow()

    // Step 7B-1 Flows — Opening Balances, Capital/Drawings, Account Head Mappings, FY Closing & Report Favourites
    fun observeOpeningBalances(companyId: String): Flow<List<OpeningBalanceEntity>> =
        step7B1Dao?.observeOpeningBalances(companyId) ?: emptyFlow()

    fun observeCapitalEntries(companyId: String): Flow<List<CapitalEntryEntity>> =
        step7B1Dao?.observeCapitalEntries(companyId) ?: emptyFlow()

    fun observeAccountHeadMappings(companyId: String): Flow<List<AccountHeadMappingEntity>> =
        step7B1Dao?.observeAccountHeadMappings(companyId) ?: emptyFlow()

    fun observeFyClosingSnapshots(companyId: String): Flow<List<FyClosingSnapshotEntity>> =
        step7B1Dao?.observeFyClosingSnapshots(companyId) ?: emptyFlow()

    fun observeReportFavourites(companyId: String): Flow<List<ReportFavouriteEntity>> =
        step7B1Dao?.observeReportFavourites(companyId) ?: emptyFlow()

    // Step 7B-2 Flows — Income-Tax Support Data (11 tables)
    fun observeTaxSettings(companyId: String): Flow<List<TaxSettingEntity>> =
        step7B2Dao?.observeTaxSettings(companyId) ?: emptyFlow()

    fun observeLawSectionMaps(companyId: String): Flow<List<LawSectionMapEntity>> =
        step7B2Dao?.observeLawSectionMaps(companyId) ?: emptyFlow()

    fun observeAssetBlocks(companyId: String): Flow<List<AssetBlockEntity>> =
        step7B2Dao?.observeAssetBlocks(companyId) ?: emptyFlow()

    fun observeFixedAssets(companyId: String): Flow<List<FixedAssetEntity>> =
        step7B2Dao?.observeFixedAssets(companyId) ?: emptyFlow()

    fun observeDepreciationEntries(companyId: String): Flow<List<DepreciationEntryEntity>> =
        step7B2Dao?.observeDepreciationEntries(companyId) ?: emptyFlow()

    fun observeTdsSections(companyId: String): Flow<List<TdsSectionEntity>> =
        step7B2Dao?.observeTdsSections(companyId) ?: emptyFlow()

    fun observeTdsEntries(companyId: String): Flow<List<TdsEntryEntity>> =
        step7B2Dao?.observeTdsEntries(companyId) ?: emptyFlow()

    fun observeTcsEntries(companyId: String): Flow<List<TcsEntryEntity>> =
        step7B2Dao?.observeTcsEntries(companyId) ?: emptyFlow()

    fun observeAdvanceTaxPayments(companyId: String): Flow<List<AdvanceTaxPaymentEntity>> =
        step7B2Dao?.observeAdvanceTaxPayments(companyId) ?: emptyFlow()

    fun observeTaxSlabs(companyId: String): Flow<List<TaxSlabEntity>> =
        step7B2Dao?.observeTaxSlabs(companyId) ?: emptyFlow()

    fun observeTaxInstalmentDates(companyId: String): Flow<List<TaxInstalmentDateEntity>> =
        step7B2Dao?.observeTaxInstalmentDates(companyId) ?: emptyFlow()

    // Step 7B-3 Flows — ITR Data Sheet Notes, CA Pack Logs & Attachments
    fun observeCaPackLogs(companyId: String): Flow<List<CaPackLogEntity>> =
        step7B3Dao?.observeCaPackLogs(companyId) ?: emptyFlow()

    fun observeItrDatasheetNotes(companyId: String): Flow<List<ItrDatasheetNoteEntity>> =
        step7B3Dao?.observeItrDatasheetNotes(companyId) ?: emptyFlow()

    fun observeAttachments(companyId: String): Flow<List<AttachmentEntity>> =
        coreDao.observeAttachments(companyId)

    fun getLastBackupTimestampMs(): Long = prefs.getLong("last_backup_timestamp_ms", 0L)

    fun recordBackupTimestamp(ts: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("last_backup_timestamp_ms", ts).apply()
        updatePreferences {
            it.copy(
                autoBackupSettings = it.autoBackupSettings.copy(
                    transactionsSinceLastBackup = 0
                )
            )
        }
    }

    fun updateAutoBackupSettings(
        transform: (com.example.core.backup.AutoBackupSettings) -> com.example.core.backup.AutoBackupSettings
    ) {
        updatePreferences { state ->
            state.copy(autoBackupSettings = transform(state.autoBackupSettings))
        }
        runCatching {
            com.example.core.backup.AutoBackupScheduler.syncSchedule(
                context,
                _appPrefs.value.autoBackupSettings
            )
        }
    }

    fun dismissFirstInvoiceBackupTip() {
        updateAutoBackupSettings { it.copy(firstInvoiceTipDismissed = true) }
    }

    suspend fun evaluateBackupHealthSnapshot(
        nowMs: Long = System.currentTimeMillis()
    ): com.example.core.backup.BackupHealthSummary {
        val latestLog = runCatching { step8ADao?.getBackupLogsOnce()?.firstOrNull() }.getOrNull()
        return com.example.core.backup.BackupHealthCalculator.evaluate(
            lastBackupAtMs = getLastBackupTimestampMs(),
            latestLog = latestLog,
            autoSettings = _appPrefs.value.autoBackupSettings,
            nowMs = nowMs
        )
    }

    private fun incrementTransactionsSinceLastBackup() {
        val current = _appPrefs.value.autoBackupSettings
        val nextCount = current.transactionsSinceLastBackup + 1
        updatePreferences { state ->
            state.copy(
                autoBackupSettings = state.autoBackupSettings.copy(
                    transactionsSinceLastBackup = nextCount
                )
            )
        }
        if (current.enabled &&
            current.folderTreeUri.isNotBlank() &&
            current.triggerAfterTransactions > 0 &&
            nextCount >= current.triggerAfterTransactions
        ) {
            runCatching {
                com.example.core.backup.AutoBackupScheduler.triggerImmediateAutoBackup(context)
            }
        }
    }

    fun getPendingSafetySnapshotPath(): String = prefs.getString("pending_safety_snapshot_path", "").orEmpty()

    fun setPendingSafetySnapshotPath(path: String) {
        prefs.edit().putString("pending_safety_snapshot_path", path).apply()
    }

    fun observeBackupLogs(): Flow<List<BackupLogEntity>> =
        step8ADao?.observeBackupLogs() ?: emptyFlow()

    fun observeRestoreLogs(): Flow<List<RestoreLogEntity>> =
        step8ADao?.observeRestoreLogs() ?: emptyFlow()

    fun getLiveDatabase(): VanijyaDatabase? = database

    suspend fun hasStoredPin(): Boolean {
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { return false }
        val users = coreDao.getUsersNow(companyId)
        return users.any { !it.isDeleted && it.isActive && it.pinHash.isNotBlank() && it.pinSalt.isNotBlank() }
    }

    suspend fun hasAppLockConfigured(): Boolean {
        if (!_appPrefs.value.appLockEnabled) return false
        return hasStoredPin()
    }

    suspend fun applyRestoredSettingsAndCompany(
        restoredSettings: com.example.core.backup.VbkSerializedSettings,
        restoredCompanyId: String,
        safetySnapshotPath: String,
        markOnboardingComplete: Boolean = true
    ) {
        val targetState = restoredSettings.toAppPreferencesState().copy(
            activeCompanyId = restoredCompanyId,
            onboardingCompleted = markOnboardingComplete,
            autoBackupSettings = _appPrefs.value.autoBackupSettings
        )
        val users = if (restoredCompanyId.isNotBlank()) coreDao.getUsersNow(restoredCompanyId) else emptyList()
        val owner = users.firstOrNull { it.role == "OWNER" && !it.isDeleted } ?: users.firstOrNull()
        updatePreferences {
            targetState.copy(
                activeUserId = owner?.id.orEmpty(),
                activeUserName = owner?.fullName?.ifBlank { targetState.activeUserName } ?: targetState.activeUserName
            )
        }
        if (safetySnapshotPath.isNotBlank()) {
            setPendingSafetySnapshotPath(safetySnapshotPath)
        }
    }

    suspend fun configurePostRestorePinAndBiometric(
        newPin: String?,
        enableBiometric: Boolean
    ) {
        val companyId = _appPrefs.value.activeCompanyId
        val now = System.currentTimeMillis()
        if (companyId.isNotBlank()) {
            val users = coreDao.getUsersNow(companyId)
            val owner = users.firstOrNull { it.role == "OWNER" && !it.isDeleted } ?: users.firstOrNull()
            if (owner != null) {
                if (!newPin.isNullOrBlank() && newPin.length == 6) {
                    val salted = PinHasher.hashPin(newPin)
                    coreDao.upsertUser(
                        owner.copy(
                            pinHash = salted.hashHex,
                            pinSalt = salted.saltHex,
                            updatedAt = now
                        )
                    )
                } else {
                    coreDao.upsertUser(
                        owner.copy(
                            pinHash = "",
                            pinSalt = "",
                            updatedAt = now
                        )
                    )
                }
            }
        }
        val lockEnabled = !newPin.isNullOrBlank() && newPin.length == 6
        updatePreferences {
            it.copy(
                appLockEnabled = lockEnabled,
                appLockTipDismissed = if (lockEnabled) true else false,
                biometricEnabled = lockEnabled && enableBiometric,
                onboardingCompleted = true
            )
        }
    }

    suspend fun deleteSafetySnapshot(logId: String, path: String) {
        com.example.core.backup.VbkRestoreEngine.deleteSafetySnapshot(path)
        if (logId.isNotBlank()) {
            step8ADao?.markSafetySnapshotDeleted(logId)
        }
        if (getPendingSafetySnapshotPath() == path) {
            setPendingSafetySnapshotPath("")
        }
    }

    fun updatePreferences(transform: (AppPreferencesState) -> AppPreferencesState) {
        val updated = transform(_appPrefs.value)
        val notifJson = updated.notificationPreferences.toJson()
        prefs.edit()
            .putString("active_company_id", updated.activeCompanyId)
            .putString("active_user_id", updated.activeUserId)
            .putString("active_user_name", updated.activeUserName)
            .putString("active_user_role", updated.activeUserRole.name)
            .putString("active_user_role_name", updated.activeUserRoleName)
            .putString("language_code", updated.languageCode)
            .putString("theme_mode", updated.themeMode.name)
            .putBoolean("reduce_glass_effects", updated.reduceGlassEffects)
            .putString("auto_lock_timeout", updated.autoLockTimeout.name)
            .putBoolean("app_lock_enabled", updated.appLockEnabled)
            .putBoolean("app_lock_tip_dismissed", updated.appLockTipDismissed)
            .putBoolean("hide_amounts", updated.hideAmounts)
            .putBoolean("block_screenshots", updated.blockScreenshots)
            .putBoolean("hide_widgets_on_lock", updated.hideWidgetsOnLock)
            .putBoolean("biometric_enabled", updated.biometricEnabled)
            .putString("notification_prefs_json", notifJson)
            .putString("invoice_prefix", updated.invoicePrefix)
            .putLong("invoice_starting_no", updated.invoiceStartingNumber)
            .putInt("fy_start_month", updated.fyStartMonth)
            .putString("rounding_mode", updated.roundingMode.name)
            .putBoolean("rounding_nearest_rupee", updated.roundingNearestRupee)
            .putInt("decimal_places", updated.decimalPlaces)
            .putString("date_format_pattern", updated.dateFormatPattern)
            .putBoolean("show_vanijya_pdf_footer", updated.showVanijyaPdfFooter)
            .putString("pdf_print_settings_json", updated.pdfPrintSettings.toJsonString())
            .putString("stock_costing_method", updated.stockCostingMethod.name)
            .putBoolean("onboarding_completed", updated.onboardingCompleted)
            .putBoolean("getting_started_dismissed", updated.gettingStartedDismissed)
            .putString("auto_backup_settings_json", serializeAutoBackupSettings(updated.autoBackupSettings))
            .apply()
        com.example.core.notifications.VanijyaNotificationCenter.savePreferences(context, updated.notificationPreferences)
        com.example.ui.theme.ThemePreferenceMirror.writeAndApply(context, updated.themeMode)
        _appPrefs.value = updated

        repoScope.launch {
            runCatching {
                context.vanijyaDataStore.edit { ds ->
                    ds[Keys.ACTIVE_COMPANY_ID] = updated.activeCompanyId
                    ds[Keys.ACTIVE_USER_ID] = updated.activeUserId
                    ds[Keys.ACTIVE_USER_NAME] = updated.activeUserName
                    ds[Keys.ACTIVE_USER_ROLE] = updated.activeUserRole.name
                    ds[Keys.ACTIVE_USER_ROLE_NAME] = updated.activeUserRoleName
                    ds[Keys.LANGUAGE_CODE] = updated.languageCode
                    ds[Keys.THEME_MODE] = updated.themeMode.name
                    ds[Keys.REDUCE_GLASS_EFFECTS] = updated.reduceGlassEffects
                    ds[Keys.AUTO_LOCK_TIMEOUT] = updated.autoLockTimeout.name
                    ds[Keys.APP_LOCK_ENABLED] = updated.appLockEnabled
                    ds[Keys.APP_LOCK_TIP_DISMISSED] = updated.appLockTipDismissed
                    ds[Keys.HIDE_AMOUNTS] = updated.hideAmounts
                    ds[Keys.BLOCK_SCREENSHOTS] = updated.blockScreenshots
                    ds[Keys.HIDE_WIDGETS_ON_LOCK] = updated.hideWidgetsOnLock
                    ds[Keys.BIOMETRIC_ENABLED] = updated.biometricEnabled
                    ds[Keys.NOTIFICATION_PREFS_JSON] = notifJson
                    ds[Keys.INVOICE_PREFIX] = updated.invoicePrefix
                    ds[Keys.INVOICE_STARTING_NO] = updated.invoiceStartingNumber
                    ds[Keys.FY_START_MONTH] = updated.fyStartMonth
                    ds[Keys.ROUNDING_MODE] = updated.roundingMode.name
                    ds[Keys.DECIMAL_PLACES] = updated.decimalPlaces
                    ds[Keys.DATE_FORMAT] = updated.dateFormatPattern
                    ds[Keys.SHOW_VANIJYA_PDF_FOOTER] = updated.showVanijyaPdfFooter
                    ds[Keys.PDF_PRINT_SETTINGS_JSON] = updated.pdfPrintSettings.toJsonString()
                    ds[Keys.STOCK_COSTING_METHOD] = updated.stockCostingMethod.name
                    ds[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
                    ds[Keys.GETTING_STARTED_DISMISSED] = updated.gettingStartedDismissed
                    ds[Keys.AUTO_BACKUP_SETTINGS_JSON] = serializeAutoBackupSettings(updated.autoBackupSettings)
                }
            }
        }
    }

    suspend fun createBusinessWithDefaults(
        businessName: String,
        legalName: String,
        address: String,
        phone: String,
        email: String,
        gstin: String,
        pan: String,
        stateCode: String,
        stateName: String,
        businessType: String,
        gstMode: String,
        fyStartMonth: Int,
        upiId: String,
        bankName: String,
        bankAccountNo: String,
        bankIfsc: String,
        logoUri: String,
        signatureUri: String,
        ownerPin: String,
        biometricEnabled: Boolean,
        languageCode: String,
        appLockEnabled: Boolean = true,
        ownerName: String = "Owner",
        existingPinHash: String = "",
        existingPinSalt: String = "",
        setupOperationId: String? = null
    ): CompanyEntity = setupMutex.withLock {
        val trimmedName = businessName.trim()
        require(trimmedName.isNotEmpty()) { "Business name is required." }

        if (!setupOperationId.isNullOrBlank()) {
            completedSetupOps[setupOperationId]?.let { existing ->
                return@withLock existing
            }
        }

        val now = System.currentTimeMillis()
        // Rapid double-tap guard across recompositions
        val recentDuplicate = runCatching {
            coreDao.getCompaniesNow().firstOrNull {
                !it.isDeleted &&
                    it.businessName.equals(trimmedName, ignoreCase = true) &&
                    (now - it.createdAt) in 0L..10_000L
            }
        }.getOrNull()
        if (recentDuplicate != null) {
            if (!setupOperationId.isNullOrBlank()) {
                completedSetupOps[setupOperationId] = recentDuplicate
            }
            return@withLock recentDuplicate
        }

        val effectiveLockEnabled = appLockEnabled && (
            ownerPin.length == 6 || (existingPinHash.isNotBlank() && existingPinSalt.isNotBlank())
        )
        if (appLockEnabled && !effectiveLockEnabled) {
            throw IllegalArgumentException("Please enter a valid 6-digit PIN to enable App Lock.")
        }

        val resolvedPinHash: String
        val resolvedPinSalt: String
        if (effectiveLockEnabled) {
            if (ownerPin.length == 6) {
                val salted = PinHasher.hashPin(ownerPin)
                resolvedPinHash = salted.hashHex
                resolvedPinSalt = salted.saltHex
            } else {
                resolvedPinHash = existingPinHash
                resolvedPinSalt = existingPinSalt
            }
        } else {
            resolvedPinHash = ""
            resolvedPinSalt = ""
        }

        val companyId = UUID.randomUUID().toString()
        val resolvedOwnerName = ownerName.trim().ifBlank { "Owner" }
        val company = CompanyEntity(
            id = companyId,
            companyId = companyId,
            businessName = trimmedName,
            legalName = legalName.trim().ifBlank { trimmedName },
            logoUri = logoUri,
            address = address.trim(),
            phone = phone.trim(),
            email = email.trim(),
            gstin = gstin.trim().uppercase(),
            pan = pan.trim().uppercase(),
            stateCode = stateCode,
            stateName = stateName,
            businessType = businessType,
            gstMode = gstMode,
            fyStartMonth = fyStartMonth,
            signatureUri = signatureUri,
            upiId = upiId.trim(),
            bankName = bankName.trim(),
            bankAccountNo = bankAccountNo.trim(),
            bankIfsc = bankIfsc.trim().uppercase(),
            createdAt = now,
            updatedAt = now,
            isDeleted = false
        )

        val ownerUser = AppUserEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            fullName = resolvedOwnerName,
            role = AppRole.OWNER.name,
            pinHash = resolvedPinHash,
            pinSalt = resolvedPinSalt,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )

        // Pre-load bundled HSN directory off DB lock before opening write transaction
        val bundledHsn = BundledHsnDirectoryLoader.loadFromAssets(context, companyId)
        val hsnItems = if (bundledHsn.isNotEmpty()) {
            bundledHsn
        } else {
            listOf(
                Triple("1006", "Basmati & Non-Basmati Rice", 500),
                Triple("1701", "Refined Sugar & Jaggery", 500),
                Triple("3004", "Medicaments & Pharmacy Supplies", 1200),
                Triple("6203", "Readymade Garments & Apparel", 1200),
                Triple("7113", "Gold & Silver Jewellery", 300),
                Triple("8471", "Computers, Laptops & Peripherals", 1800),
                Triple("8517", "Smartphones & Telecom Equipment", 1800),
                Triple("9983", "IT, Accounting & Professional Services (SAC)", 1800)
            ).map { (code, desc, bps) ->
                HsnMasterEntity(
                    id = "${companyId}_hsn_$code",
                    companyId = companyId,
                    hsnCode = code,
                    description = desc,
                    defaultTaxRateBps = bps,
                    isService = code.startsWith("99"),
                    createdAt = now,
                    updatedAt = now
                )
            }
        }

        val writeBlock: suspend () -> Unit = {
            coreDao.upsertCompany(company)
            coreDao.upsertUser(ownerUser)

            // Default role permission matrix (reference configuration only — no dummy users created)
            val permissionEntities = AppRole.entries.flatMap { role ->
                RolePermissionDefaults.defaultPermissionsForRole(role).map { perm ->
                    RolePermissionEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = companyId,
                        role = perm.role.name,
                        module = perm.module.name,
                        canView = perm.canView,
                        canCreate = perm.canCreate,
                        canEdit = perm.canEdit,
                        canDelete = perm.canDelete,
                        canExport = perm.canExport,
                        createdAt = now,
                        updatedAt = now
                    )
                }
            }
            coreDao.upsertRolePermissions(permissionEntities)

            // Indian GST statutory tax slabs
            val slabs = listOf(
                Triple("GST 0% (Exempt / Nil)", 0, 0),
                Triple("GST 0.25% (Rough Diamonds)", 25, 0),
                Triple("GST 3% (Gold / Bullion)", 300, 0),
                Triple("GST 5% (Essential Goods)", 500, 0),
                Triple("GST 12% (Standard I)", 1200, 0),
                Triple("GST 18% (Standard II)", 1800, 0),
                Triple("GST 28% (Luxury Goods)", 2800, 1200),
                Triple("GST 40% (Peak Slab)", 4000, 0)
            ).map { (label, rateBps, cessBps) ->
                TaxRateEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    label = label,
                    rateBps = rateBps,
                    cgstBps = rateBps / 2,
                    sgstBps = rateBps / 2,
                    igstBps = rateBps,
                    cessBps = cessBps,
                    isActive = true,
                    createdAt = now,
                    updatedAt = now
                )
            }
            coreDao.upsertTaxRates(slabs)

            val fyCode = if (fyStartMonth == 4) "FY 2026-27" else "CY 2026"
            coreDao.upsertFinancialYear(
                FinancialYearEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    fyCode = fyCode,
                    startEpochMs = now,
                    endEpochMs = now + 365L * 24L * 3600L * 1000L,
                    isCurrent = true,
                    isLocked = false,
                    createdAt = now,
                    updatedAt = now
                )
            )

            // Gap-free number series all starting cleanly at 1
            val seriesList = listOf(
                "SALE_INVOICE" to "INV/26-27/",
                "BILL_OF_SUPPLY" to "BOS/26-27/",
                "CASH_SALE" to "CSH/26-27/",
                "PURCHASE_BILL" to "PUR/26-27/",
                "ESTIMATE" to "EST/26-27/",
                "PROFORMA" to "PRF/26-27/",
                "SALE_ORDER" to "SO/26-27/",
                "DELIVERY_CHALLAN" to "DC/26-27/",
                "CREDIT_NOTE" to "CN/26-27/",
                "DEBIT_NOTE" to "DN/26-27/",
                "PAYMENT_IN" to "RCPT/26-27/",
                "PAYMENT_OUT" to "PYMT/26-27/",
                "PAYSLIP" to "PAY/26-27/"
            ).map { (docType, prefix) ->
                NumberSeriesEntity(
                    id = "${companyId}_$docType",
                    companyId = companyId,
                    docType = docType,
                    prefix = prefix,
                    fyCode = fyCode,
                    nextNumber = 1L,
                    paddingDigits = 4,
                    createdAt = now,
                    updatedAt = now
                )
            }
            coreDao.upsertNumberSeries(seriesList)
            coreDao.upsertHsnList(hsnItems)

            val defaultSettings = listOf(
                "invoice_prefix" to "INV/26-27/",
                "invoice_starting_no" to "1",
                "fy_start_month" to fyStartMonth.toString(),
                "rounding_mode" to RoundingModeOption.NEAREST.name,
                "decimal_places" to "2",
                "date_format_pattern" to "dd MMM yyyy",
                "gst_mode" to gstMode
            ).map { (k, v) ->
                SettingEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    settingKey = k,
                    settingValue = v,
                    createdAt = now,
                    updatedAt = now
                )
            }
            coreDao.upsertSettings(defaultSettings)

            if (logoUri.isNotBlank()) {
                coreDao.insertAttachment(
                    AttachmentEntity(
                        id = "${companyId}_logo",
                        companyId = companyId,
                        ownerRecordType = "company_logo",
                        ownerRecordId = companyId,
                        fileName = "company_logo.png",
                        mimeType = "image/*",
                        localPath = logoUri,
                        sizeBytes = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            if (signatureUri.isNotBlank()) {
                coreDao.insertAttachment(
                    AttachmentEntity(
                        id = "${companyId}_signature",
                        companyId = companyId,
                        ownerRecordType = "company_signature",
                        ownerRecordId = companyId,
                        fileName = "company_signature.png",
                        mimeType = "image/*",
                        localPath = signatureUri,
                        sizeBytes = 0L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }

            // Per-company statutory & reference defaults ONLY (zero dummy business records)
            ensureCompanyReferenceDefaults(companyId, skipHsnReload = true)

            coreDao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    userId = ownerUser.id,
                    userName = ownerUser.fullName,
                    action = "COMPANY_CREATED",
                    entityType = "company",
                    entityId = companyId,
                    summary = "Created business profile for ${company.businessName} ($gstMode)",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        if (database != null) {
            database.withTransaction { writeBlock() }
        } else {
            writeBlock()
        }

        val isFirstBusiness = !_appPrefs.value.onboardingCompleted
        updatePreferences {
            it.copy(
                activeCompanyId = companyId,
                activeUserId = ownerUser.id,
                activeUserName = ownerUser.fullName,
                activeUserRole = AppRole.OWNER,
                activeUserRoleName = AppRole.OWNER.name,
                languageCode = languageCode,
                fyStartMonth = fyStartMonth,
                appLockEnabled = effectiveLockEnabled,
                appLockTipDismissed = effectiveLockEnabled,
                biometricEnabled = effectiveLockEnabled && biometricEnabled,
                onboardingCompleted = true,
                gettingStartedDismissed = if (isFirstBusiness) false else it.gettingStartedDismissed
            )
        }

        if (!setupOperationId.isNullOrBlank()) {
            completedSetupOps[setupOperationId] = company
        }
        return@withLock company
    }

    /**
     * Ensures ONLY legitimate Indian business reference defaults exist for [companyId]:
     * bundled HSN/SAC directory, standard measurement units & conversions, default expense
     * categories, default leave types, default payroll settings (PF/ESI/PT off), GST settings
     * & due dates, account-head mappings, and Income-Tax statutory reference tables.
     * NEVER creates any sample parties, items, warehouses, invoices, bank accounts, or balances.
     */
    suspend fun ensureCompanyReferenceDefaults(
        companyId: String,
        skipHsnReload: Boolean = false
    ) {
        if (companyId.isBlank()) return
        val now = System.currentTimeMillis()

        if (!skipHsnReload) {
            val existingHsn = runCatching { coreDao.observeHsnMaster(companyId).first() }.getOrDefault(emptyList())
            if (existingHsn.isEmpty()) {
                val bundledHsn = BundledHsnDirectoryLoader.loadFromAssets(context, companyId)
                if (bundledHsn.isNotEmpty()) {
                    coreDao.upsertHsnList(bundledHsn)
                }
            }
        }

        step2Dao?.let { dao ->
            val existingUnits = runCatching { dao.observeItemUnits(companyId).first() }.getOrDefault(emptyList())
            if (existingUnits.isEmpty()) {
                val units = listOf(
                    ItemUnitEntity("${companyId}_u_pcs", companyId, "PCS", "Pieces", "PCS-PIECES", now, now),
                    ItemUnitEntity("${companyId}_u_box", companyId, "BOX", "Box", "BOX-BOX", now, now),
                    ItemUnitEntity("${companyId}_u_kg", companyId, "KG", "Kilograms", "KGS-KILOGRAMS", now, now),
                    ItemUnitEntity("${companyId}_u_gm", companyId, "GM", "Grams", "GMS-GRAMMES", now, now),
                    ItemUnitEntity("${companyId}_u_ltr", companyId, "LTR", "Litres", "LTR-LITRES", now, now),
                    ItemUnitEntity("${companyId}_u_bag", companyId, "BAG", "Bag", "BAG-BAGS", now, now),
                    ItemUnitEntity("${companyId}_u_doz", companyId, "DOZ", "Dozen (12 Pcs)", "DOZ-DOZENS", now, now)
                )
                dao.upsertItemUnits(units)
            }
            val existingConv = runCatching { dao.observeUnitConversions(companyId).first() }.getOrDefault(emptyList())
            if (existingConv.isEmpty()) {
                val conversions = listOf(
                    UnitConversionEntity("${companyId}_conv_box_pcs", companyId, "BOX", "PCS", 12, now, now),
                    UnitConversionEntity("${companyId}_conv_bag_kg", companyId, "BAG", "KG", 25, now, now),
                    UnitConversionEntity("${companyId}_conv_doz_pcs", companyId, "DOZ", "PCS", 12, now, now)
                )
                dao.upsertUnitConversions(conversions)
            }
        }

        ensureStep5BSeeded(companyId)
        ensureStep6ASeeded(companyId)
        ensureStep6BSeeded(companyId)
        ensureStep7A1Seeded(companyId)
        ensureStep7A2Seeded(companyId)
        ensureStep7B1Seeded(companyId)
        ensureStep7B2Seeded(companyId)
    }

    suspend fun getExistingOwnerCredentials(): Pair<String, String> {
        val currentCompanyId = _appPrefs.value.activeCompanyId
        val users = if (currentCompanyId.isNotBlank()) coreDao.getUsersNow(currentCompanyId) else emptyList()
        val owner = users.firstOrNull { it.role == AppRole.OWNER.name && it.pinHash.isNotBlank() }
            ?: users.firstOrNull { it.pinHash.isNotBlank() }
        return (owner?.pinHash.orEmpty()) to (owner?.pinSalt.orEmpty())
    }

    // ========================================================================
    // STEP 2 REPOSITORY MUTATION METHODS (PARTIES & ITEMS/STOCK)
    // ========================================================================

    suspend fun savePartyWithDetails(
        party: PartyEntity,
        addresses: List<PartyAddressEntity>,
        customFields: List<PartyCustomFieldEntity>
    ) {
        val dao = step2Dao ?: return
        val now = System.currentTimeMillis()
        dao.savePartyWithDetailsInTransaction(
            party = party.copy(updatedAt = now),
            addresses = addresses,
            customFields = customFields
        )
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = party.companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "PARTY_SAVED",
                entityType = "party",
                entityId = party.id,
                summary = "Saved ${party.partyType} master '${party.name}' (GSTIN: ${party.gstin.ifBlank { "URD" }})",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun recordPartyLedgerMovement(entry: PartyLedgerEntryEntity): Long {
        val dao = step2Dao ?: return 0L
        val newBalance = dao.recordPartyLedgerMovementInTransaction(entry)
        val now = System.currentTimeMillis()
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = entry.companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "PARTY_LEDGER_ENTRY",
                entityType = "party_ledger_entry",
                entityId = entry.id,
                summary = "Recorded ${entry.voucherType} (${entry.voucherNumber}) • Running Balance: ${Money(newBalance).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return newBalance
    }

    suspend fun deleteParties(companyId: String, partyIds: List<String>) {
        val dao = step2Dao ?: return
        val now = System.currentTimeMillis()
        dao.softDeletePartiesInTransaction(partyIds, now)
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "PARTIES_ARCHIVED",
                entityType = "party",
                entityId = partyIds.firstOrNull() ?: "",
                summary = "Archived ${partyIds.size} party record(s)",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun bulkImportParties(
        companyId: String,
        rows: List<PartyImportPreviewRow>,
        skipDuplicates: Boolean = true
    ): Int {
        val dao = step2Dao ?: return 0
        val now = System.currentTimeMillis()
        var imported = 0
        rows.forEach { row ->
            if (skipDuplicates && row.isDuplicate) return@forEach
            val partyId = UUID.randomUUID().toString()
            val signedPaise = if (row.isToCollect) row.openingBalance.paise else -row.openingBalance.paise
            val party = PartyEntity(
                id = partyId,
                companyId = companyId,
                name = row.name.trim(),
                partyType = row.partyType,
                phone = row.phone,
                gstin = row.gstin,
                pan = com.example.core.model.Validators.extractPanFromGstin(row.gstin) ?: "",
                stateCode = row.stateCode,
                stateName = row.stateName,
                groupId = "${companyId}_grp_wholesale",
                groupName = "Wholesale Buyers",
                openingBalancePaise = row.openingBalance.paise,
                isToCollect = row.isToCollect,
                currentBalancePaise = signedPaise,
                creditLimitPaise = row.creditLimit.paise,
                creditDays = row.creditDays,
                priceListId = "${companyId}_pl_retail",
                priceListName = "Standard Retail",
                createdAt = now,
                updatedAt = now
            )
            dao.savePartyWithDetailsInTransaction(party, emptyList(), emptyList())
            imported++
        }
        return imported
    }

    suspend fun saveItemWithDetails(
        item: ItemEntity,
        initialBatch: ItemBatchEntity? = null,
        variants: List<ItemVariantEntity> = emptyList(),
        serials: List<ItemSerialEntity> = emptyList(),
        bundles: List<ItemBundleEntity> = emptyList()
    ) {
        val dao = step2Dao ?: return
        val now = System.currentTimeMillis()
        dao.saveItemWithDetailsInTransaction(
            item = item.copy(updatedAt = now),
            initialBatch = initialBatch,
            variants = variants,
            serials = serials,
            bundles = bundles
        )
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = item.companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "ITEM_SAVED",
                entityType = "item",
                entityId = item.id,
                summary = "Saved ${item.itemType} '${item.name}' (HSN: ${item.hsnSacCode.ifBlank { "-" }}, Stock: ${item.currentStockQty} ${item.primaryUnit})",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun recordStockAdjustment(adjustment: StockAdjustmentEntity): Long {
        val dao = step2Dao ?: return 0L
        val newClosing = dao.recordStockAdjustmentInTransaction(adjustment)
        val now = System.currentTimeMillis()
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = adjustment.companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "STOCK_ADJUSTED",
                entityType = "stock_adjustment",
                entityId = adjustment.id,
                summary = "${adjustment.adjustmentType} ${adjustment.qty} units on '${adjustment.itemName}' (${adjustment.reason}) → Closing: $newClosing",
                createdAt = now,
                updatedAt = now
            )
        )
        return newClosing
    }

    suspend fun recordStockTransfer(transfer: StockTransferEntity) {
        val dao = step2Dao ?: return
        dao.recordStockTransferInTransaction(transfer)
        val now = System.currentTimeMillis()
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = transfer.companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "GODOWN_TRANSFER",
                entityType = "stock_transfer",
                entityId = transfer.id,
                summary = "Transferred ${transfer.qty} units of '${transfer.itemName}' from ${transfer.fromWarehouseName} to ${transfer.toWarehouseName}",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun bulkUpdateItemPricesAndTax(
        companyId: String,
        itemIds: List<String>,
        priceChangeBps: Int,
        newTaxRateBps: Int?
    ): Int {
        val dao = step2Dao ?: return 0
        val now = System.currentTimeMillis()
        val updatedCount = dao.bulkUpdateItemPricesAndTaxInTransaction(
            companyId = companyId,
            itemIds = itemIds,
            priceChangeBps = priceChangeBps,
            newTaxRateBps = newTaxRateBps,
            now = now
        )
        if (updatedCount > 0) {
            coreDao.insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    userId = _appPrefs.value.activeUserId,
                    userName = _appPrefs.value.activeUserName,
                    action = "BULK_ITEM_UPDATE",
                    entityType = "item",
                    entityId = itemIds.firstOrNull() ?: "",
                    summary = "Bulk updated $updatedCount item(s) (Price Δ ${priceChangeBps / 100}%)",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        return updatedCount
    }

    suspend fun bulkImportItems(
        companyId: String,
        rows: List<ItemImportPreviewRow>,
        skipDuplicates: Boolean = true
    ): Int {
        val dao = step2Dao ?: return 0
        val now = System.currentTimeMillis()
        val defaultWh = dao.getWarehousesNow(companyId).firstOrNull()
        var imported = 0
        rows.forEach { row ->
            if (skipDuplicates && row.duplicateReason != null) return@forEach
            val itemId = UUID.randomUUID().toString()
            val item = ItemEntity(
                id = itemId,
                companyId = companyId,
                itemType = "PRODUCT",
                name = row.name.trim(),
                itemCode = row.itemCode.ifBlank { "SKU-${(1000..9999).random()}" },
                hsnSacCode = row.hsnSacCode,
                categoryId = "${companyId}_cat_kirana",
                categoryName = row.categoryName,
                primaryUnit = row.primaryUnit,
                secondaryUnit = row.secondaryUnit,
                conversionRate = row.conversionRate,
                salePricePaise = row.salePrice.paise,
                purchasePricePaise = row.purchasePrice.paise,
                wholesalePricePaise = row.wholesalePrice.paise,
                mrpPaise = row.mrp.paise,
                taxRateBps = row.taxRateBps,
                openingStockQty = row.openingStockQty,
                openingStockDate = now,
                currentStockQty = row.openingStockQty,
                minStockAlertQty = row.minStockAlertQty,
                barcode = row.barcode,
                warehouseId = defaultWh?.id ?: "${companyId}_wh_main",
                warehouseName = defaultWh?.name ?: "Main Godown",
                createdAt = now,
                updatedAt = now
            )
            dao.saveItemWithDetailsInTransaction(item = item)
            imported++
        }
        return imported
    }

    suspend fun saveItemCategory(companyId: String, name: String, description: String) {
        val dao = step2Dao ?: return
        val now = System.currentTimeMillis()
        dao.upsertItemCategory(
            ItemCategoryEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                name = name.trim(),
                description = description.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun saveWarehouse(
        companyId: String,
        name: String,
        code: String,
        address: String,
        inchargeName: String,
        phone: String
    ) {
        val dao = step2Dao ?: return
        val now = System.currentTimeMillis()
        dao.upsertWarehouse(
            WarehouseEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                name = name.trim(),
                code = code.trim().uppercase().ifBlank { "GDN-NEW" },
                address = address.trim(),
                inchargeName = inchargeName.trim(),
                phone = phone.trim(),
                isPrimary = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun savePartyGroup(companyId: String, name: String, description: String, discountBps: Int) {
        val dao = step2Dao ?: return
        val now = System.currentTimeMillis()
        dao.upsertPartyGroup(
            PartyGroupEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                name = name.trim(),
                description = description.trim(),
                discountBps = discountBps,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateCompanyProfile(updatedCompany: CompanyEntity) {
        val now = System.currentTimeMillis()
        val entity = updatedCompany.copy(updatedAt = now)
        coreDao.upsertCompany(entity)
        if (entity.logoUri.isNotBlank()) {
            coreDao.insertAttachment(
                AttachmentEntity(
                    id = "${entity.id}_logo",
                    companyId = entity.id,
                    ownerRecordType = "company_logo",
                    ownerRecordId = entity.id,
                    fileName = "company_logo.png",
                    mimeType = "image/*",
                    localPath = entity.logoUri,
                    sizeBytes = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (entity.signatureUri.isNotBlank()) {
            coreDao.insertAttachment(
                AttachmentEntity(
                    id = "${entity.id}_signature",
                    companyId = entity.id,
                    ownerRecordType = "company_signature",
                    ownerRecordId = entity.id,
                    fileName = "company_signature.png",
                    mimeType = "image/*",
                    localPath = entity.signatureUri,
                    sizeBytes = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        updatePreferences { it.copy(fyStartMonth = entity.fyStartMonth) }
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = entity.id,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "COMPANY_PROFILE_UPDATED",
                entityType = "company",
                entityId = entity.id,
                summary = "Updated business profile for ${entity.businessName}",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateInvoiceSettings(prefix: String, startingNumber: Long, fyStartMonth: Int) {
        val now = System.currentTimeMillis()
        val companyId = _appPrefs.value.activeCompanyId
        updatePreferences {
            it.copy(
                invoicePrefix = prefix,
                invoiceStartingNumber = startingNumber.coerceAtLeast(1L),
                fyStartMonth = fyStartMonth
            )
        }
        if (companyId.isNotBlank()) {
            val fyCode = if (fyStartMonth == 4) "FY 2026-27" else "CY 2026"
            coreDao.upsertSingleNumberSeries(
                NumberSeriesEntity(
                    id = "${companyId}_SALE_INVOICE",
                    companyId = companyId,
                    docType = "SALE_INVOICE",
                    prefix = prefix,
                    fyCode = fyCode,
                    nextNumber = startingNumber.coerceAtLeast(1L),
                    paddingDigits = 4,
                    createdAt = now,
                    updatedAt = now
                )
            )
            coreDao.upsertSettings(
                listOf(
                    SettingEntity("${companyId}_invoice_prefix", companyId, "invoice_prefix", prefix, now, now),
                    SettingEntity("${companyId}_invoice_start", companyId, "invoice_starting_no", startingNumber.toString(), now, now),
                    SettingEntity("${companyId}_fy_start", companyId, "fy_start_month", fyStartMonth.toString(), now, now)
                )
            )
            val companies = coreDao.getCompaniesNow()
            val active = companies.firstOrNull { it.id == companyId }
            if (active != null && active.fyStartMonth != fyStartMonth) {
                coreDao.upsertCompany(active.copy(fyStartMonth = fyStartMonth, updatedAt = now))
            }
        }
    }

    suspend fun changeActiveUserPin(currentPin: String, newPin: String): Boolean {
        if (newPin.length != 6) return false
        val matched = verifyPinForActiveCompany(currentPin) ?: return false
        val salted = PinHasher.hashPin(newPin)
        val now = System.currentTimeMillis()
        coreDao.upsertUser(
            matched.copy(
                pinHash = salted.hashHex,
                pinSalt = salted.saltHex,
                updatedAt = now
            )
        )
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = matched.companyId,
                userId = matched.id,
                userName = matched.fullName,
                action = "PIN_CHANGED",
                entityType = "app_user",
                entityId = matched.id,
                summary = "Updated 6-digit PIN for ${matched.fullName}",
                createdAt = now,
                updatedAt = now
            )
        )
        return true
    }

    suspend fun createOwnerPinAndEnableLock(
        newPin: String,
        enableBiometric: Boolean
    ): Pair<Boolean, String> {
        if (newPin.length != 6 || !newPin.all(Char::isDigit)) {
            return false to "PIN must be 6 digits"
        }
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id.orEmpty()
        }
        if (companyId.isBlank()) return false to "No active firm found"
        val now = System.currentTimeMillis()
        val users = coreDao.getUsersNow(companyId)
        val owner = users.firstOrNull { !it.isDeleted && it.id == _appPrefs.value.activeUserId }
            ?: users.firstOrNull { !it.isDeleted && it.role == AppRole.OWNER.name }
            ?: users.firstOrNull { !it.isDeleted }
            ?: return false to "No owner user found"
        val salted = PinHasher.hashPin(newPin)
        coreDao.upsertUser(
            owner.copy(
                pinHash = salted.hashHex,
                pinSalt = salted.saltHex,
                updatedAt = now
            )
        )
        updatePreferences {
            it.copy(
                appLockEnabled = true,
                appLockTipDismissed = true,
                biometricEnabled = enableBiometric
            )
        }
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = owner.id,
                userName = owner.fullName,
                action = "APP_LOCK_ENABLED",
                entityType = "app_user",
                entityId = owner.id,
                summary = "Enabled App lock with 6-digit PIN",
                createdAt = now,
                updatedAt = now
            )
        )
        return true to "App lock turned on"
    }

    suspend fun addLocalUser(fullName: String, role: AppRole, pin: String): AppUserEntity? {
        if (fullName.isBlank() || pin.length != 6) return null
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id ?: return null
        }
        val now = System.currentTimeMillis()
        val salted = PinHasher.hashPin(pin)
        val newUser = AppUserEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            fullName = fullName.trim(),
            role = role.name,
            pinHash = salted.hashHex,
            pinSalt = salted.saltHex,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )
        coreDao.upsertUser(newUser)
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "USER_ADDED",
                entityType = "app_user",
                entityId = newUser.id,
                summary = "Added local user ${newUser.fullName} with role ${role.displayName}",
                createdAt = now,
                updatedAt = now
            )
        )
        return newUser
    }

    suspend fun verifyPinForActiveCompany(pin: String): AppUserEntity? {
        val companyId = _appPrefs.value.activeCompanyId
        val users = if (companyId.isNotBlank()) {
            coreDao.getUsersNow(companyId)
        } else {
            val firstCompany = coreDao.getCompaniesNow().firstOrNull() ?: return null
            coreDao.getUsersNow(firstCompany.id)
        }
        return users.firstOrNull { user ->
            PinHasher.verifyPin(pin, user.pinHash, user.pinSalt)
        }
    }

    suspend fun switchUserByPin(pin: String): AppUserEntity? {
        val matched = verifyPinForActiveCompany(pin) ?: return null
        val role = runCatching { AppRole.valueOf(matched.role) }.getOrDefault(AppRole.VIEWER)
        updatePreferences {
            it.copy(
                activeUserId = matched.id,
                activeUserName = matched.fullName,
                activeUserRole = role,
                activeUserRoleName = matched.role
            )
        }
        val now = System.currentTimeMillis()
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = matched.companyId,
                userId = matched.id,
                userName = matched.fullName,
                action = "USER_SWITCH",
                entityType = "app_user",
                entityId = matched.id,
                summary = "Switched active session to ${matched.fullName} (${matched.role})",
                createdAt = now,
                updatedAt = now
            )
        )
        return matched
    }

    suspend fun switchCompany(company: CompanyEntity) {
        ensureCompanyReferenceDefaults(company.id)
        val users = coreDao.getUsersNow(company.id)
        val owner = users.firstOrNull { it.role == AppRole.OWNER.name } ?: users.firstOrNull()
        updatePreferences {
            it.copy(
                activeCompanyId = company.id,
                activeUserId = owner?.id ?: "",
                activeUserName = owner?.fullName ?: "Owner",
                activeUserRole = AppRole.OWNER,
                activeUserRoleName = AppRole.OWNER.name,
                fyStartMonth = company.fyStartMonth
            )
        }
    }

    // ========================================================================
    // STEP 3A MUTATION METHODS (GST ENGINE, SALES DOCS & PAYMENTS)
    // ========================================================================

    suspend fun allocateGapFreeDocNumber(
        companyId: String,
        docType: String,
        fallbackPrefix: String? = null
    ): String {
        val dao = step3ADao ?: return "${fallbackPrefix ?: "INV/26-27/"}0001"
        val seriesKey = SalesDocTypes.seriesDocTypeKey(docType)
        val fyCode = if (_appPrefs.value.fyStartMonth == 4) "FY 2026-27" else "CY 2026"
        val prefix = fallbackPrefix ?: if (seriesKey == "SALE_INVOICE") {
            _appPrefs.value.invoicePrefix
        } else {
            SalesDocTypes.defaultPrefix(docType)
        }
        return dao.allocateGapFreeDocNumberInTransaction(
            companyId = companyId,
            docType = seriesKey,
            fyCode = fyCode,
            fallbackPrefix = prefix,
            now = System.currentTimeMillis()
        )
    }

    suspend fun saveOrUpdateSalesDocument(
        header: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        sourceTxnIdForConversion: String? = null,
        conversionRelationship: String? = null,
        immediatePaymentReceivedPaise: Long = 0L,
        immediatePaymentModesJson: String = "CASH",
        immediateBankAccountId: String = ""
    ): TxnEntity {
        val dao = step3ADao ?: return header
        val fyCode = if (_appPrefs.value.fyStartMonth == 4) "FY 2026-27" else "CY 2026"
        val finalDocNumber = if (header.docNumber.isBlank()) {
            allocateGapFreeDocNumber(header.companyId, header.docType)
        } else {
            header.docNumber
        }
        val immediatePayType = if (header.docType == SalesDocTypes.PURCHASE_BILL) {
            SalesDocTypes.PAYMENT_OUT
        } else {
            SalesDocTypes.PAYMENT_IN
        }
        val paymentNumber = if (immediatePaymentReceivedPaise > 0L) {
            dao.allocateGapFreeDocNumberInTransaction(
                companyId = header.companyId,
                docType = immediatePayType,
                fyCode = fyCode,
                fallbackPrefix = SalesDocTypes.defaultPrefix(immediatePayType)
            )
        } else {
            null
        }
        val resolvedSoldBy = header.soldBy.ifBlank { _appPrefs.value.activeUserName.ifBlank { "Owner" } }
        val saved = dao.saveOrUpdateSalesDocumentInTransaction(
            header = header.copy(docNumber = finalDocNumber, soldBy = resolvedSoldBy),
            lines = lines,
            charges = charges,
            taxLines = taxLines,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName,
            sourceTxnIdForConversion = sourceTxnIdForConversion,
            conversionRelationship = conversionRelationship,
            immediatePaymentReceivedPaise = immediatePaymentReceivedPaise,
            immediatePaymentModesJson = immediatePaymentModesJson,
            immediatePaymentNumber = paymentNumber,
            costingMethod = _appPrefs.value.stockCostingMethod.name,
            immediateBankAccountId = immediateBankAccountId
        )
        incrementTransactionsSinceLastBackup()
        return saved
    }

    suspend fun cancelSalesDocument(
        companyId: String,
        txnId: String,
        cancelReason: String
    ): TxnEntity? {
        val dao = step3ADao ?: return null
        return dao.cancelDocumentInTransaction(
            companyId = companyId,
            txnId = txnId,
            cancelReason = cancelReason,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    /**
     * One-tap document conversion (Quotation -> Sale Order -> Delivery Challan -> Tax Invoice -> Sale Return,
     * Purchase Order -> Purchase Bill -> Purchase Return) with gap-free numbering and txn_link trace.
     */
    suspend fun convertSalesDocument(
        companyId: String,
        sourceTxnId: String,
        targetDocType: String
    ): TxnEntity? {
        val dao = step3ADao ?: return null
        val source = dao.getTxnByIdNow(sourceTxnId) ?: return null
        val sourceLines = dao.getTxnLinesForTxnNow(sourceTxnId)
        val sourceCharges = dao.getTxnChargesForTxnNow(sourceTxnId)
        val sourceTaxLines = dao.getTxnTaxLinesForTxnNow(sourceTxnId)

        val now = System.currentTimeMillis()
        val newTxnId = UUID.randomUUID().toString()
        val newDocNumber = allocateGapFreeDocNumber(companyId, targetDocType)
        val relationship = when {
            source.docType == SalesDocTypes.ESTIMATE && targetDocType == SalesDocTypes.SALE_ORDER -> "QUOTATION_TO_ORDER"
            source.docType == SalesDocTypes.ESTIMATE && targetDocType == SalesDocTypes.TAX_INVOICE -> "QUOTATION_TO_INVOICE"
            source.docType == SalesDocTypes.SALE_ORDER && targetDocType == SalesDocTypes.DELIVERY_CHALLAN -> "ORDER_TO_CHALLAN"
            source.docType == SalesDocTypes.SALE_ORDER && targetDocType == SalesDocTypes.TAX_INVOICE -> "ORDER_TO_INVOICE"
            source.docType == SalesDocTypes.PURCHASE_ORDER && targetDocType == SalesDocTypes.PURCHASE_BILL -> "PO_TO_PURCHASE_BILL"
            source.docType == SalesDocTypes.DELIVERY_CHALLAN && targetDocType == SalesDocTypes.TAX_INVOICE -> "CHALLAN_TO_INVOICE"
            targetDocType == SalesDocTypes.CREDIT_NOTE -> "INVOICE_TO_RETURN"
            targetDocType == SalesDocTypes.DEBIT_NOTE -> "PURCHASE_TO_RETURN"
            else -> "${source.docType}_TO_$targetDocType"
        }

        val isReturn = targetDocType == SalesDocTypes.CREDIT_NOTE || targetDocType == SalesDocTypes.DEBIT_NOTE
        val newHeader = source.copy(
            id = newTxnId,
            docType = targetDocType,
            docNumber = newDocNumber,
            txnDate = now,
            dueDate = now + 15L * 86_400_000L,
            paidAmountPaise = if (isReturn) source.grandTotalPaise else 0L,
            balanceAmountPaise = if (isReturn) 0L else source.grandTotalPaise,
            grossProfitPaise = if (isReturn) -source.grossProfitPaise else source.grossProfitPaise,
            status = if (isReturn) "Adjusted" else "Unpaid",
            notes = "Converted from ${source.docNumber}",
            createdAt = now,
            updatedAt = now
        )
        val newLines = sourceLines.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                txnId = newTxnId,
                createdAt = now,
                updatedAt = now
            )
        }
        val newCharges = sourceCharges.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                txnId = newTxnId,
                createdAt = now,
                updatedAt = now
            )
        }
        val newTaxLines = sourceTaxLines.map {
            it.copy(
                id = UUID.randomUUID().toString(),
                txnId = newTxnId,
                createdAt = now,
                updatedAt = now
            )
        }

        return dao.saveOrUpdateSalesDocumentInTransaction(
            header = newHeader,
            lines = newLines,
            charges = newCharges,
            taxLines = newTaxLines,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName,
            sourceTxnIdForConversion = source.id,
            conversionRelationship = relationship,
            costingMethod = _appPrefs.value.stockCostingMethod.name
        )
    }

    suspend fun recordPaymentWithAllocations(
        payment: PaymentEntity,
        allocations: List<PaymentAllocationEntity>,
        cheque: ChequeEntity? = null
    ): PaymentEntity {
        val dao = step3ADao ?: return payment
        val resolvedType = if (payment.paymentType == SalesDocTypes.PAYMENT_OUT) {
            SalesDocTypes.PAYMENT_OUT
        } else {
            SalesDocTypes.PAYMENT_IN
        }
        val finalPaymentNo = if (payment.paymentNumber.isBlank()) {
            allocateGapFreeDocNumber(
                companyId = payment.companyId,
                docType = resolvedType,
                fallbackPrefix = SalesDocTypes.defaultPrefix(resolvedType)
            )
        } else {
            payment.paymentNumber
        }
        val savedPayment = dao.recordPaymentWithAllocationsInTransaction(
            payment = payment.copy(paymentNumber = finalPaymentNo, paymentType = resolvedType),
            allocations = allocations,
            cheque = cheque,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
        incrementTransactionsSinceLastBackup()
        return savedPayment
    }

    suspend fun deletePayment(
        companyId: String,
        paymentId: String,
        reason: String = ""
    ): Boolean {
        val dao = step3ADao ?: return false
        return dao.deletePaymentInTransaction(
            companyId = companyId,
            paymentId = paymentId,
            reason = reason,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    // ========================================================================
    // STEP 5A: CASH BOOK, BANK ACCOUNTS, TRANSFERS & RECONCILIATION
    // ========================================================================

    suspend fun saveBankAccount(account: BankAccountEntity): BankAccountEntity {
        val dao = step5ADao ?: return account
        return dao.saveBankAccountInTransaction(
            account = account,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveCashEntry(entry: CashEntryEntity): CashEntryEntity {
        val dao = step5ADao ?: return entry
        return dao.saveCashEntryInTransaction(
            entry = entry,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun deleteCashEntry(companyId: String, entryId: String) {
        step5ADao?.deleteCashEntryInTransaction(
            companyId = companyId,
            entryId = entryId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveBankEntry(entry: BankEntryEntity): BankEntryEntity {
        val dao = step5ADao ?: return entry
        return dao.saveBankEntryInTransaction(
            entry = entry,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun deleteBankEntry(companyId: String, entryId: String) {
        step5ADao?.deleteBankEntryInTransaction(
            companyId = companyId,
            entryId = entryId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun recordTransfer(
        companyId: String,
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        transferDate: Long,
        referenceNo: String = "",
        note: String = ""
    ): String {
        val dao = step5ADao ?: return ""
        return dao.recordTransferInTransaction(
            companyId = companyId,
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amountPaise = amountPaise,
            transferDate = transferDate,
            referenceNo = referenceNo,
            note = note,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun markBankEntryReconciled(
        companyId: String,
        bankEntryId: String,
        cleared: Boolean,
        statementDate: Long,
        statementParticulars: String = "",
        statementReference: String = ""
    ): BankEntryEntity? {
        val dao = step5ADao ?: return null
        return dao.markBankEntryReconciledInTransaction(
            companyId = companyId,
            bankEntryId = bankEntryId,
            cleared = cleared,
            statementDate = statementDate,
            statementParticulars = statementParticulars,
            statementReference = statementReference,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun applyCsvReconciliationMatches(
        companyId: String,
        bankAccountId: String,
        matches: List<Triple<String, Long, Pair<String, String>>>,
        unmatchedRecords: List<BankReconciliationEntity>
    ): Int {
        val dao = step5ADao ?: return 0
        return dao.applyCsvReconciliationMatchesInTransaction(
            companyId = companyId,
            bankAccountId = bankAccountId,
            matches = matches,
            unmatchedRecords = unmatchedRecords,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveCashDayClosing(
        companyId: String,
        record: com.example.core.model.CashDayClosingRecord
    ) {
        step5ADao?.saveCashDayClosingInTransaction(
            companyId = companyId,
            dayKey = record.dayKey,
            serializedRecord = record.toStorageString(),
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    // ========================================================================
    // STEP 5B: EXPENSES, CATEGORIES, OTHER INCOME, BUDGETS, LOANS & RECURRING
    // ========================================================================

    suspend fun ensureStep5BSeeded(companyId: String) {
        val dao = step5BDao ?: return
        if (companyId.isBlank()) return
        dao.seedDefaultExpenseCategoriesIfEmpty(companyId)
        dao.processDueRecurringExpensesInTransaction(
            companyId = companyId,
            nowMs = System.currentTimeMillis(),
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveExpenseCategory(category: ExpenseCategoryEntity): ExpenseCategoryEntity {
        val dao = step5BDao ?: return category
        return dao.saveExpenseCategoryInTransaction(
            category = category,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveExpense(expense: ExpenseEntity): ExpenseEntity {
        val dao = step5BDao ?: return expense
        val saved = dao.saveExpenseInTransaction(
            expense = expense,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
        // Trigger once-a-day local notification if a category budget crosses 80% or 100%
        runCatching {
            val monthKey = com.example.core.model.Step5BConstants.monthKeyFor(saved.expenseDate)
            val budgets = dao.getBudgetsNow(saved.companyId)
            val allExpenses = dao.getExpensesNow(saved.companyId)
            val alerts = com.example.core.model.BudgetAlertEngine.getTriggeredAlerts(
                com.example.core.model.BudgetAlertEngine.evaluateMonthBudgets(budgets, allExpenses, monthKey)
            )
            if (alerts.isNotEmpty()) {
                com.example.core.model.FinanceAlertNotificationHelper.postBudgetAlertIfEligible(context, alerts)
            }
        }
        incrementTransactionsSinceLastBackup()
        return saved
    }

    suspend fun deleteExpense(companyId: String, expenseId: String) {
        step5BDao?.deleteExpenseInTransaction(
            companyId = companyId,
            expenseId = expenseId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun restoreExpense(companyId: String, expenseId: String) {
        step5BDao?.restoreExpenseInTransaction(
            companyId = companyId,
            expenseId = expenseId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveOtherIncome(income: OtherIncomeEntity): OtherIncomeEntity {
        val dao = step5BDao ?: return income
        return dao.saveOtherIncomeInTransaction(
            income = income,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun deleteOtherIncome(companyId: String, incomeId: String) {
        step5BDao?.deleteOtherIncomeInTransaction(
            companyId = companyId,
            incomeId = incomeId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveBudget(budget: BudgetEntity): BudgetEntity {
        val dao = step5BDao ?: return budget
        return dao.saveBudgetInTransaction(
            budget = budget,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun deleteBudget(companyId: String, budgetId: String) {
        step5BDao?.deleteBudgetInTransaction(
            companyId = companyId,
            budgetId = budgetId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveLoanWithSchedule(loan: LoanEntity): Pair<LoanEntity, List<LoanScheduleEntity>> {
        val dao = step5BDao ?: return loan to emptyList()
        return dao.saveLoanWithScheduleInTransaction(
            loan = loan,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun payLoanEmi(
        companyId: String,
        loanId: String,
        scheduleId: String,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        note: String = ""
    ): LoanScheduleEntity? {
        val dao = step5BDao ?: return null
        return dao.payLoanEmiInTransaction(
            companyId = companyId,
            loanId = loanId,
            scheduleId = scheduleId,
            paidDateMs = paidDateMs,
            paymentMode = paymentMode,
            bankAccountId = bankAccountId,
            note = note,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun recordLoanPrepayment(
        companyId: String,
        loanId: String,
        prepaymentAmountPaise: Long,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        note: String = ""
    ): LoanEntity? {
        val dao = step5BDao ?: return null
        return dao.recordLoanPrepaymentInTransaction(
            companyId = companyId,
            loanId = loanId,
            prepaymentAmountPaise = prepaymentAmountPaise,
            paidDateMs = paidDateMs,
            paymentMode = paymentMode,
            bankAccountId = bankAccountId,
            note = note,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveRecurringExpenseTemplate(template: RecurringTemplateEntity) {
        val dao = step5BDao ?: return
        val now = System.currentTimeMillis()
        val finalTmpl = template.copy(
            docType = com.example.core.model.Step5BConstants.RECURRING_DOC_TYPE_EXPENSE,
            updatedAt = now,
            isDeleted = false
        )
        dao.upsertRecurringTemplate(finalTmpl)
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalTmpl.companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "SAVE_RECURRING_EXPENSE",
                entityType = "recurring_template",
                entityId = finalTmpl.id,
                summary = "Saved recurring expense '${finalTmpl.templateTitle}' (${finalTmpl.frequency}, ${finalTmpl.postingMode})",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteRecurringExpenseTemplate(templateId: String) {
        step5BDao?.markRecurringTemplateDeleted(templateId, System.currentTimeMillis())
    }

    suspend fun postRecurringExpenseNow(companyId: String, templateId: String): ExpenseEntity? {
        val dao = step5BDao ?: return null
        return dao.postSingleRecurringExpenseInTransaction(
            companyId = companyId,
            templateId = templateId,
            nowMs = System.currentTimeMillis(),
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun processDueRecurringExpenses(companyId: String, nowMs: Long = System.currentTimeMillis()): RecurringExpenseRunSummary {
        val dao = step5BDao ?: return RecurringExpenseRunSummary()
        return dao.processDueRecurringExpensesInTransaction(
            companyId = companyId,
            nowMs = nowMs,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    data class DailyFinanceChecksSnapshot(
        val autoPostedCount: Int,
        val pendingAskCount: Int,
        val sampleRecurringTitle: String,
        val budgetAlerts: List<com.example.core.model.CategoryBudgetStatus>,
        val dueEmis: List<Pair<LoanEntity, LoanScheduleEntity>>,
        val payrollDueAlert: com.example.core.model.PayrollDueAlertState? = null,
        val gstDueAlert: com.example.core.model.GstNextDueAlertState? = null,
        val advanceTaxDueAlert: com.example.core.model.AdvanceTaxDueAlertState? = null,
        val caPackReminder: com.example.core.model.CaPackReminderState? = null
    )

    suspend fun runDailyFinanceChecksSnapshot(nowMs: Long = System.currentTimeMillis()): DailyFinanceChecksSnapshot? {
        val dao = step5BDao ?: return null
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id.orEmpty()
        }
        if (companyId.isBlank()) return null

        val recSummary = dao.processDueRecurringExpensesInTransaction(companyId, nowMs)
        val budgets = dao.getBudgetsNow(companyId)
        val expenses = dao.getExpensesNow(companyId)
        val monthKey = com.example.core.model.Step5BConstants.monthKeyFor(nowMs)
        val budgetAlerts = com.example.core.model.BudgetAlertEngine.getTriggeredAlerts(
            com.example.core.model.BudgetAlertEngine.evaluateMonthBudgets(budgets, expenses, monthKey)
        )
        val loans = dao.getLoansNow(companyId)
        val schedules = loans.flatMap { dao.getLoanSchedulesForLoanNow(it.id) }
        val dueEmis = com.example.core.model.LoanEmiCalculator.dueOrOverdueEmis(loans, schedules, nowMs)
        val sampleTitle = recSummary.pendingAskMeTemplates.firstOrNull()?.templateTitle
            ?: recSummary.autoPostedExpenses.firstOrNull()?.categoryName
            ?: "Recurring expense"

        val payrollDueAlert = step6BDao?.let { pDao ->
            val employees = pDao.getEmployeesNow(companyId)
            val runs = pDao.getPayrollRunsNow(companyId)
            val settings = pDao.getPayrollSettingsNow(companyId)
            val activeSetting = com.example.core.model.PayrollEngine.activeSettingForDate(
                settings = settings,
                companyId = companyId,
                asOfEpochMs = nowMs
            )
            com.example.core.model.PayrollEngine.evaluatePayrollDueAlert(
                employees = employees,
                payrollRuns = runs,
                setting = activeSetting,
                nowMs = nowMs
            )
        }

        val gstDueAlert = step7A1Dao?.let { g1Dao ->
            val settings = g1Dao.getGstSettingsOnce(companyId)
            val company = coreDao.getCompaniesNow().firstOrNull { it.id == companyId }
            val activeGst = com.example.core.model.GstConstants.effectiveSetting(settings, nowMs, companyId, company)
            val dueRules = step7A2Dao?.getGstDueDatesOnce(companyId).orEmpty()
            val snaps = step7A2Dao?.getReturnSnapshotsOnce(companyId).orEmpty()
            com.example.core.model.GstFilingCalendarEngine.evaluateNextDueAlert(
                setting = activeGst,
                dueRules = dueRules,
                snapshots = snaps,
                nowMs = nowMs
            )
        }

        val advanceTaxDueAlert = step7B2Dao?.let { tDao ->
            val fyStartMonth = _appPrefs.value.fyStartMonth
            val curFyCode = com.example.core.model.FinancialYearRangeHelper.fyCodeFor(
                com.example.core.model.FinancialYearRangeHelper.fyStartYearFor(nowMs, fyStartMonth)
            )
            val company = coreDao.getCompaniesNow().firstOrNull { it.id == companyId }
            val taxSetting = tDao.getTaxSettingsOnce(companyId).firstOrNull { it.fyCode == curFyCode }
                ?: com.example.core.model.Step7B2Constants.defaultTaxSetting(companyId, curFyCode, company?.pan.orEmpty(), nowMs)
            val slabs = tDao.getTaxSlabsOnce(companyId)
            val instDates = tDao.getTaxInstalmentDatesOnce(companyId)
            val lawMaps = tDao.getLawSectionMapsOnce(companyId)
            val advPayments = tDao.getAdvanceTaxPaymentsOnce(companyId)
            val tdsEntries = tDao.getTdsEntriesOnce(companyId)
            val tcsEntries = tDao.getTcsEntriesOnce(companyId)
            val txns = step3ADao?.getTransactionsNow(companyId).orEmpty()
            val payments = step3ADao?.observePayments(companyId)?.first().orEmpty()
            val otherIncomes = dao.getOtherIncomesNow(companyId)
            val items = step2Dao?.getItemsNow(companyId).orEmpty()
            val layers = step3ADao?.observeStockCostLayers(companyId)?.first().orEmpty()
            val pLines = step6BDao?.observePayrollLines(companyId)?.first().orEmpty()
            val openings = step7B1Dao?.getOpeningBalancesForFyOnce(companyId, curFyCode).orEmpty()
            val mappings = step7B1Dao?.getAccountHeadMappingsOnce(companyId).orEmpty()
            val assets = tDao.getFixedAssetsOnce(companyId)
            val blocks = tDao.getAssetBlocksOnce(companyId)
            val window = com.example.core.model.FinancialYearRangeHelper.resolveRange("This FY", curFyCode, fyStartMonth, nowMs = nowMs)
            val pnl = com.example.core.model.FinancialStatementsEngine.computeProfitAndLoss(
                window = window,
                fyStartMonth = fyStartMonth,
                costingMethod = _appPrefs.value.stockCostingMethod,
                includeDepreciation = true,
                compareWithPrevious = false,
                transactions = txns,
                expenses = expenses,
                otherIncomes = otherIncomes,
                items = items,
                costLayers = layers,
                payrollLines = pLines,
                openingBalances = openings,
                accountMappings = mappings,
                fixedAssets = assets,
                assetBlocks = blocks,
                taxSetting = taxSetting
            )
            val bizIncome = if (taxSetting.presumptiveEnabled) {
                com.example.core.model.PresumptiveTaxCalculator.calculate(
                    curFyCode, taxSetting, lawMaps, txns, payments, pnl.netProfitPaise, fyStartMonth
                ).presumptiveProfitPaise
            } else {
                pnl.netProfitPaise.coerceAtLeast(0L)
            }
            val tdsRecv = tdsEntries.filter { !it.isDeleted && it.fyCode == curFyCode && it.direction == com.example.core.model.Step7B2Constants.TDS_RECEIVABLE }.sumOf { it.tdsAmountPaise }
            val tcsPaid = tcsEntries.filter { !it.isDeleted && it.fyCode == curFyCode && it.direction == com.example.core.model.Step7B2Constants.TCS_PAID }.sumOf { it.tcsAmountPaise }
            val est = com.example.core.model.AdvanceTaxEstimator.calculate(
                fyCode = curFyCode,
                setting = taxSetting,
                slabs = slabs,
                instalmentDates = instDates,
                lawMaps = lawMaps,
                payments = advPayments,
                tdsReceivablePaise = tdsRecv,
                tcsPaidCreditPaise = tcsPaid,
                businessIncomePaise = bizIncome,
                nowMs = nowMs
            )
            com.example.core.model.AdvanceTaxEstimator.computeNextDueAlert(est, nowMs)
        }

        val caPackReminder = com.example.core.model.CaPackReminderEngine.computeReminder(
            caPackLogs = step7B3Dao?.getCaPackLogsOnce(companyId).orEmpty(),
            fyStartMonth = _appPrefs.value.fyStartMonth,
            nowMs = nowMs
        )

        return DailyFinanceChecksSnapshot(
            autoPostedCount = recSummary.autoPostedExpenses.size,
            pendingAskCount = recSummary.pendingAskMeTemplates.size,
            sampleRecurringTitle = sampleTitle,
            budgetAlerts = budgetAlerts,
            dueEmis = dueEmis,
            payrollDueAlert = payrollDueAlert,
            gstDueAlert = gstDueAlert,
            advanceTaxDueAlert = advanceTaxDueAlert,
            caPackReminder = caPackReminder
        )
    }

    suspend fun recordProductionEntry(
        entry: ProductionEntryEntity,
        materials: List<ProductionMaterialEntity>
    ): ProductionEntryEntity {
        val dao = step3ADao ?: return entry
        return dao.recordProductionEntryInTransaction(
            entry = entry,
            materials = materials,
            costingMethod = _appPrefs.value.stockCostingMethod.name,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun updateChequeStatus(
        companyId: String,
        chequeId: String,
        newStatus: String,
        bounceChargesPaise: Long = 0L,
        bounceReason: String = ""
    ): ChequeEntity? {
        val dao = step3ADao ?: return null
        return dao.updateChequeStatusInTransaction(
            companyId = companyId,
            chequeId = chequeId,
            newStatus = newStatus,
            bounceChargesPaise = bounceChargesPaise,
            bounceReason = bounceReason,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )
    }

    suspend fun saveRecurringTemplate(template: RecurringTemplateEntity) {
        val dao = step3ADao ?: return
        val now = System.currentTimeMillis()
        dao.upsertRecurringTemplate(template.copy(updatedAt = now))
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = template.companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "RECURRING_TEMPLATE_SAVED",
                entityType = "recurring_template",
                entityId = template.id,
                summary = "Saved recurring template '${template.templateTitle}' (${template.frequency}) for ${template.partyName}",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun runRecurringTemplateNow(companyId: String, templateId: String): TxnEntity? {
        val dao = step3ADao ?: return null
        val template = dao.getRecurringTemplatesNow(companyId).firstOrNull { it.id == templateId } ?: return null
        val activeCompany = coreDao.getCompaniesNow().firstOrNull { it.id == companyId }
        val supplierState = activeCompany?.stateCode.orEmpty()
        val isComposition = activeCompany?.gstMode == "COMPOSITION"

        val gstResult = GstCalculationEngine.calculate(
            GstDocumentInput(
                supplierStateCode = supplierState,
                placeOfSupplyStateCode = template.placeOfSupplyStateCode.ifBlank { supplierState },
                partyGstin = template.partyGstin,
                isCompositionScheme = isComposition,
                roundingMode = _appPrefs.value.roundingMode,
                lines = listOf(
                    GstLineInput(
                        lineId = "rec_line_1",
                        itemId = template.defaultItemId,
                        itemName = template.defaultItemName.ifBlank { template.templateTitle },
                        hsnSacCode = template.defaultHsnCode.ifBlank { "9983" },
                        unit = template.defaultUnit.ifBlank { "PCS" },
                        qty = template.defaultQty.coerceAtLeast(1L),
                        unitPricePaise = template.defaultRatePaise,
                        taxRateBps = template.defaultTaxRateBps
                    )
                )
            )
        )

        val now = System.currentTimeMillis()
        val txnId = UUID.randomUUID().toString()
        val docNo = allocateGapFreeDocNumber(companyId, template.docType)
        val calcLine = gstResult.lines.first()

        val header = TxnEntity(
            id = txnId,
            companyId = companyId,
            docType = template.docType,
            docNumber = docNo,
            txnDate = now,
            dueDate = now + 15L * 86_400_000L,
            partyId = template.partyId,
            partyName = template.partyName,
            partyGstin = template.partyGstin,
            placeOfSupplyStateCode = template.placeOfSupplyStateCode,
            placeOfSupplyStateName = template.placeOfSupplyStateName,
            supplyType = gstResult.supplyType.name,
            classification = gstResult.classification.name,
            isComposition = isComposition,
            grossSubtotalPaise = gstResult.grossSubtotalPaise,
            taxableSubtotalPaise = gstResult.taxableSubtotalPaise,
            cgstTotalPaise = gstResult.cgstTotalPaise,
            sgstTotalPaise = gstResult.sgstTotalPaise,
            igstTotalPaise = gstResult.igstTotalPaise,
            cessTotalPaise = gstResult.cessTotalPaise,
            totalTaxPaise = gstResult.totalTaxPaise,
            roundOffPaise = gstResult.roundOffPaise,
            roundingMode = _appPrefs.value.roundingMode.name,
            grandTotalPaise = gstResult.grandTotalPaise,
            paidAmountPaise = 0L,
            balanceAmountPaise = gstResult.grandTotalPaise,
            totalCostPaise = gstResult.totalCostPaise,
            grossProfitPaise = gstResult.grossProfitPaise,
            status = "Unpaid",
            notes = "Auto-generated from recurring template: ${template.templateTitle}",
            amountInWords = gstResult.amountInWords,
            recurringTemplateId = template.id,
            createdAt = now,
            updatedAt = now
        )

        val lineEntity = TxnLineEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            txnId = txnId,
            lineIndex = 0,
            itemId = calcLine.itemId,
            itemName = calcLine.itemName,
            hsnSacCode = calcLine.hsnSacCode,
            qty = calcLine.qty,
            unit = calcLine.unit,
            unitPricePaise = calcLine.unitPricePaise,
            taxRateBps = calcLine.taxRateBps,
            taxablePaise = calcLine.netTaxablePaise,
            cgstPaise = calcLine.cgstPaise,
            sgstPaise = calcLine.sgstPaise,
            igstPaise = calcLine.igstPaise,
            cessPaise = calcLine.cessPaise,
            lineTotalPaise = calcLine.lineTotalPaise,
            createdAt = now,
            updatedAt = now
        )

        val taxEntities = gstResult.hsnSummary.map { hsn ->
            TxnTaxLineEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                txnId = txnId,
                hsnSacCode = hsn.hsnSacCode,
                description = hsn.description,
                uqc = hsn.uqc,
                totalQty = hsn.totalQty,
                taxablePaise = hsn.taxablePaise,
                taxRateBps = hsn.taxRateBps,
                cgstPaise = hsn.cgstPaise,
                sgstPaise = hsn.sgstPaise,
                igstPaise = hsn.igstPaise,
                cessPaise = hsn.cessPaise,
                totalTaxPaise = hsn.totalTaxPaise,
                createdAt = now,
                updatedAt = now
            )
        }

        val saved = dao.saveOrUpdateSalesDocumentInTransaction(
            header = header,
            lines = listOf(lineEntity),
            charges = emptyList(),
            taxLines = taxEntities,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName
        )

        val nextDate = now + template.intervalDays.coerceAtLeast(1) * 86_400_000L
        dao.upsertRecurringTemplate(
            template.copy(
                lastGeneratedTxnId = saved.id,
                nextRunDate = nextDate,
                updatedAt = now
            )
        )

        if (template.autoNotify) {
            RecurringInvoiceNotificationHelper.postRecurringGeneratedNotification(
                context = context,
                templateTitle = template.templateTitle,
                docNumber = saved.docNumber,
                partyName = saved.partyName,
                amount = Money(saved.grandTotalPaise)
            )
        }
        return saved
    }

    suspend fun updateTaxRate(taxRate: TaxRateEntity) {
        coreDao.upsertSingleTaxRate(taxRate.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateRolePermission(permission: RolePermissionEntity) {
        coreDao.updateRolePermission(permission.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateInvoicePrefix(prefix: String) {
        updateInvoiceSettings(
            prefix = prefix,
            startingNumber = _appPrefs.value.invoiceStartingNumber,
            fyStartMonth = _appPrefs.value.fyStartMonth
        )
    }

    /**
     * Evaluates party balances vs party_ledger_entry sums and product stock vs stock_ledger sums.
     */
    suspend fun runReconciliationCheck(
        companyId: String = _appPrefs.value.activeCompanyId
    ): com.example.core.model.ReconciliationReport {
        val s2 = step2Dao
        if (s2 == null || companyId.isBlank()) {
            return com.example.core.model.ReconciliationReport(
                checkedAtMs = System.currentTimeMillis(),
                partyRows = emptyList(),
                stockRows = emptyList()
            )
        }
        val parties = s2.getPartiesNow(companyId)
        val partyLedger = s2.getAllPartyLedgerEntriesNow(companyId)
        val items = s2.getItemsNow(companyId)
        val stockLedger = s2.getAllStockLedgerNow(companyId)
        return com.example.core.model.ReconciliationEngine.evaluate(
            parties = parties,
            partyLedgerEntries = partyLedger,
            items = items,
            stockLedger = stockLedger
        )
    }

    /**
     * Atomically fixes mismatched party balances and/or item stock quantities in Room and logs to audit_log.
     */
    suspend fun fixReconciliationMismatches(
        companyId: String = _appPrefs.value.activeCompanyId,
        partyIdsFilter: Set<String>? = null,
        itemIdsFilter: Set<String>? = null
    ): Pair<Int, Int> {
        val s3 = step3ADao ?: return 0 to 0
        if (companyId.isBlank()) return 0 to 0
        return s3.fixReconciliationMismatchesInTransaction(
            companyId = companyId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName,
            partyIdsFilter = partyIdsFilter,
            itemIdsFilter = itemIdsFilter
        )
    }

    /**
     * Snapshot helper for background daily stock & expiry alert worker.
     */
    suspend fun getActiveCompanyStockMetricsSnapshot(): com.example.core.model.RealTimeStockMetrics? {
        val s2 = step2Dao ?: return null
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id.orEmpty()
        }
        if (companyId.isBlank()) return null
        val items = s2.getItemsNow(companyId)
        val batches = s2.getItemBatchesNow(companyId)
        return com.example.core.model.StockLedgerCalculator.computeRealTimeStockMetrics(items, batches)
    }

    // =========================================================================
    // STEP 6A: EMPLOYEES, SALARY STRUCTURE, ATTENDANCE, LEAVE & HOLIDAYS
    // =========================================================================

    suspend fun ensureStep6ASeeded(companyId: String) {
        val dao = step6ADao ?: return
        if (companyId.isBlank()) return
        dao.seedDefaultLeaveTypesIfEmpty(companyId)
    }

    suspend fun saveEmployeeWithSalaryAndDocs(
        employee: EmployeeEntity,
        salaryStructure: SalaryStructureEntity,
        documents: List<EmployeeDocumentEntity>
    ): EmployeeEntity {
        val dao = step6ADao ?: return employee
        val cid = employee.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val prefs = _appPrefs.value
        return dao.saveEmployeeWithSalaryAndDocsInTransaction(
            employee = employee.copy(companyId = cid),
            salaryStructure = salaryStructure.copy(companyId = cid),
            documents = documents.map { it.copy(companyId = cid) },
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun toggleEmployeeStatus(employeeId: String, newStatus: String) {
        val dao = step6ADao ?: return
        val prefs = _appPrefs.value
        dao.toggleEmployeeStatusInTransaction(
            employeeId = employeeId,
            newStatus = newStatus,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun deleteEmployee(employeeId: String) {
        val dao = step6ADao ?: return
        val prefs = _appPrefs.value
        dao.deleteEmployeeInTransaction(
            employeeId = employeeId,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun saveEmployeeDocument(doc: EmployeeDocumentEntity) {
        val dao = step6ADao ?: return
        val cid = doc.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        dao.upsertEmployeeDocument(doc.copy(companyId = cid, updatedAt = System.currentTimeMillis(), isDeleted = false))
    }

    suspend fun deleteEmployeeDocument(docId: String) {
        step6ADao?.softDeleteEmployeeDocument(docId, System.currentTimeMillis())
    }

    suspend fun markAttendance(
        employeeId: String,
        dateKey: Int,
        status: String,
        leaveTypeId: String = "",
        checkInTime: String = "",
        checkOutTime: String = "",
        overtimeMinutes: Int = 0,
        note: String = ""
    ): AttendanceMutationUndoSnapshot? {
        val dao = step6ADao ?: return null
        val prefs = _appPrefs.value
        if (prefs.activeCompanyId.isBlank()) return null
        return dao.markAttendanceInTransaction(
            companyId = prefs.activeCompanyId,
            employeeId = employeeId,
            dateKey = dateKey,
            status = status,
            leaveTypeId = leaveTypeId,
            checkInTime = checkInTime,
            checkOutTime = checkOutTime,
            overtimeMinutes = overtimeMinutes,
            note = note,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun undoAttendanceMutation(snapshot: AttendanceMutationUndoSnapshot) {
        val dao = step6ADao ?: return
        val cid = _appPrefs.value.activeCompanyId
        if (cid.isBlank()) return
        dao.undoAttendanceMutationInTransaction(cid, snapshot)
    }

    suspend fun markAllPresent(dateKey: Int, overwriteExisting: Boolean = false): Int {
        val dao = step6ADao ?: return 0
        val prefs = _appPrefs.value
        if (prefs.activeCompanyId.isBlank()) return 0
        return dao.markAllPresentInTransaction(
            companyId = prefs.activeCompanyId,
            dateKey = dateKey,
            overwriteExisting = overwriteExisting,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun saveLeaveType(leaveType: LeaveTypeEntity) {
        val dao = step6ADao ?: return
        val cid = leaveType.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        if (cid.isBlank()) return
        dao.saveLeaveTypeInTransaction(leaveType.copy(companyId = cid))
    }

    suspend fun saveLeaveRequest(request: LeaveRequestEntity) {
        val dao = step6ADao ?: return
        val prefs = _appPrefs.value
        val cid = request.companyId.ifBlank { prefs.activeCompanyId }
        if (cid.isBlank()) return
        dao.saveLeaveRequestInTransaction(
            request = request.copy(companyId = cid),
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun saveHoliday(holiday: HolidayEntity) {
        val dao = step6ADao ?: return
        val cid = holiday.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        if (cid.isBlank()) return
        dao.saveHolidayInTransaction(holiday.copy(companyId = cid))
    }

    suspend fun deleteHoliday(holidayId: String) {
        step6ADao?.softDeleteHoliday(holidayId, System.currentTimeMillis())
    }

    suspend fun importIndianHolidays(year: Int): Int {
        val dao = step6ADao ?: return 0
        val cid = _appPrefs.value.activeCompanyId
        if (cid.isBlank()) return 0
        return dao.importIndianHolidaysInTransaction(cid, year)
    }

    // =========================================================================
    // STEP 6B: PAYROLL, SALARY PAYMENTS, ADVANCES, RECOVERIES & PAYSLIPS
    // =========================================================================

    suspend fun ensureStep6BSeeded(companyId: String) {
        val dao = step6BDao ?: return
        if (companyId.isBlank()) return
        dao.seedDefaultPayrollSettingIfEmpty(companyId)
    }

    suspend fun savePayrollSetting(setting: PayrollSettingEntity): PayrollSettingEntity {
        val dao = step6BDao ?: return setting
        val prefs = _appPrefs.value
        val cid = setting.companyId.ifBlank { prefs.activeCompanyId }
        if (cid.isBlank()) return setting
        return dao.savePayrollSettingInTransaction(
            setting = setting.copy(companyId = cid),
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun createOrRefreshDraftPayrollRun(year: Int, month1Based: Int): PayrollRunEntity? {
        val dao = step6BDao ?: return null
        val prefs = _appPrefs.value
        if (prefs.activeCompanyId.isBlank()) return null
        return dao.createOrRefreshDraftPayrollRunInTransaction(
            companyId = prefs.activeCompanyId,
            year = year,
            month1Based = month1Based,
            roundingMode = prefs.roundingMode,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun updatePayrollLine(updatedLine: PayrollLineEntity): PayrollRunEntity? {
        val dao = step6BDao ?: return null
        val prefs = _appPrefs.value
        return dao.updatePayrollLineInTransaction(
            updatedLine = updatedLine,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun approvePayrollRun(runId: String): PayrollRunEntity? {
        val dao = step6BDao ?: return null
        val prefs = _appPrefs.value
        return dao.approvePayrollRunInTransaction(
            runId = runId,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun unlockPayrollRun(runId: String, reason: String): PayrollRunEntity? {
        val dao = step6BDao ?: return null
        val prefs = _appPrefs.value
        return dao.unlockPayrollRunInTransaction(
            runId = runId,
            reason = reason,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun recordSalaryPayment(
        lineId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String
    ): PayrollPaymentEntity? {
        val dao = step6BDao ?: return null
        val prefs = _appPrefs.value
        return dao.recordSalaryPaymentInTransaction(
            lineId = lineId,
            amountPaise = amountPaise,
            paymentMode = paymentMode,
            bankAccountId = bankAccountId,
            paymentDateMs = paymentDateMs,
            referenceNo = referenceNo,
            note = note,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun payWholePayrollRun(
        runId: String,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String
    ): Int {
        val dao = step6BDao ?: return 0
        val prefs = _appPrefs.value
        return dao.payWholePayrollRunInTransaction(
            runId = runId,
            paymentMode = paymentMode,
            bankAccountId = bankAccountId,
            paymentDateMs = paymentDateMs,
            referenceNo = referenceNo,
            note = note,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun reverseSalaryPayment(paymentId: String, reason: String): Boolean {
        val dao = step6BDao ?: return false
        val prefs = _appPrefs.value
        return dao.reverseSalaryPaymentInTransaction(
            paymentId = paymentId,
            reason = reason,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun saveAdvanceLoan(advance: AdvanceLoanEntity): AdvanceLoanEntity {
        val dao = step6BDao ?: return advance
        val prefs = _appPrefs.value
        val cid = advance.companyId.ifBlank { prefs.activeCompanyId }
        if (cid.isBlank()) return advance
        return dao.saveAdvanceLoanInTransaction(
            advance = advance.copy(companyId = cid),
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun recordManualAdvanceRepayment(
        advanceLoanId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        repaymentDateMs: Long,
        referenceNo: String,
        note: String
    ): AdvanceRecoveryEntity? {
        val dao = step6BDao ?: return null
        val prefs = _appPrefs.value
        return dao.recordManualAdvanceRepaymentInTransaction(
            advanceLoanId = advanceLoanId,
            amountPaise = amountPaise,
            paymentMode = paymentMode,
            bankAccountId = bankAccountId,
            repaymentDateMs = repaymentDateMs,
            referenceNo = referenceNo,
            note = note,
            userId = prefs.activeUserId,
            userName = prefs.activeUserName
        )
    }

    suspend fun updatePayslipPdfPath(payslipId: String, pdfPath: String) {
        step6BDao?.updatePayslipPdfPath(payslipId, pdfPath, System.currentTimeMillis())
    }

    // ========================================================================
    // STEP 7A-1: GST SETTINGS, RETURN SNAPSHOTS & EXPORT HISTORY
    // ========================================================================

    suspend fun ensureStep7A1Seeded(companyId: String) {
        val dao = step7A1Dao ?: return
        val existing = dao.getGstSettingsOnce(companyId)
        if (existing.isEmpty()) {
            val company = coreDao.getCompaniesNow().firstOrNull { it.id == companyId }
            val defaultSetting = com.example.core.model.GstConstants.defaultSetting(companyId, company)
            dao.upsertGstSetting(defaultSetting)
        }
    }

    suspend fun saveGstSetting(setting: GstSettingEntity): GstSettingEntity {
        val dao = step7A1Dao ?: return setting
        val now = System.currentTimeMillis()
        val companyId = setting.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val cleanGstin = setting.gstin.trim().uppercase()
        val detectedState = com.example.core.model.Validators.extractStateFromGstin(cleanGstin)
        val detectedPan = com.example.core.model.Validators.extractPanFromGstin(cleanGstin)
            ?: setting.pan.trim().uppercase()
        val resolvedStateCode = setting.stateCode.trim().ifBlank { detectedState?.code.orEmpty() }
        val resolvedStateName = setting.stateName.trim().ifBlank {
            com.example.core.model.Validators.stateNameForCode(resolvedStateCode)
        }

        val toSave = setting.copy(
            id = setting.id.ifBlank { "gst_set_${UUID.randomUUID()}" },
            companyId = companyId,
            gstin = cleanGstin,
            stateCode = resolvedStateCode,
            stateName = resolvedStateName,
            pan = detectedPan,
            updatedAt = now
        )

        val currentCompany = coreDao.getCompaniesNow().firstOrNull { it.id == companyId }
        val mappedGstMode = when (toSave.registrationType) {
            com.example.core.model.GstConstants.REG_COMPOSITION -> "COMPOSITION"
            com.example.core.model.GstConstants.REG_UNREGISTERED -> "NON_GST"
            else -> "REGULAR_GST"
        }
        val updatedCompany = currentCompany?.copy(
            gstin = cleanGstin,
            pan = detectedPan,
            stateCode = resolvedStateCode,
            stateName = resolvedStateName,
            gstMode = mappedGstMode,
            fyStartMonth = toSave.fyStartMonth,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "GST_SETTING_SAVED",
            entityType = "gst_setting",
            entityId = toSave.id,
            summary = "Saved GST settings (${toSave.registrationType}, ${toSave.filingFrequency}, GSTIN: ${cleanGstin.ifBlank { "None" }})",
            createdAt = now,
            updatedAt = now
        )
        dao.saveGstSettingWithCompanySyncAtomic(toSave, updatedCompany, audit)
        return toSave
    }

    suspend fun saveGstReturnSnapshot(snapshot: GstReturnSnapshotEntity): GstReturnSnapshotEntity {
        val dao = step7A1Dao ?: return snapshot
        val now = System.currentTimeMillis()
        val companyId = snapshot.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val existing = dao.findReturnSnapshot(companyId, snapshot.periodKey, snapshot.returnType)
        val toSave = snapshot.copy(
            id = snapshot.id.ifBlank { existing?.id ?: "gst_snap_${UUID.randomUUID()}" },
            companyId = companyId,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = if (toSave.status == com.example.core.model.GstConstants.STATUS_FILED) "GST_RETURN_FILED" else "GST_RETURN_SNAPSHOT_SAVED",
            entityType = "gst_return_snapshot",
            entityId = toSave.id,
            summary = "${toSave.returnType} (${toSave.periodLabel}) marked ${toSave.status}${if (toSave.arn.isNotBlank()) " • ARN ${toSave.arn}" else ""}",
            createdAt = now,
            updatedAt = now
        )
        dao.saveGstReturnSnapshotAtomic(toSave, audit)
        return toSave
    }

    suspend fun recordGstExportLog(log: GstExportLogEntity): GstExportLogEntity {
        val dao = step7A1Dao ?: return log
        val now = System.currentTimeMillis()
        val companyId = log.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val toSave = log.copy(
            id = log.id.ifBlank { "gst_exp_${UUID.randomUUID()}" },
            companyId = companyId,
            exportedAt = if (log.exportedAt > 0L) log.exportedAt else now,
            createdAt = now,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "GST_EXPORT_CREATED",
            entityType = "gst_export_log",
            entityId = toSave.id,
            summary = "Exported ${toSave.returnType} ${toSave.exportFormat} (${toSave.periodLabel}) -> ${toSave.fileName}",
            createdAt = now,
            updatedAt = now
        )
        dao.recordGstExportAtomic(toSave, audit)
        return toSave
    }

    // ========================================================================
    // STEP 7A-2: DUE DATES, E-INVOICE, E-WAY BILL & GSTR-2B RECONCILIATION
    // ========================================================================

    suspend fun ensureStep7A2Seeded(companyId: String) {
        val dao = step7A2Dao ?: return
        if (dao.getGstDueDatesOnce(companyId).isEmpty()) {
            dao.upsertGstDueDates(com.example.core.model.Step7A2Constants.defaultDueDates(companyId))
        }
    }

    suspend fun saveGstDueDate(rule: GstDueDateEntity): GstDueDateEntity {
        val dao = step7A2Dao ?: return rule
        val now = System.currentTimeMillis()
        val companyId = rule.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val toSave = rule.copy(
            id = rule.id.ifBlank { "due_${companyId}_${rule.returnType}_${rule.filingFrequency}_${rule.stateGroup}" },
            companyId = companyId,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "GST_DUE_DATE_SAVED",
            entityType = "gst_due_date",
            entityId = toSave.id,
            summary = "Updated due date rule: ${toSave.returnType} (${toSave.filingFrequency}, ${toSave.stateGroup}) -> day ${toSave.dueDay}",
            createdAt = now,
            updatedAt = now
        )
        dao.saveGstDueDateAtomic(toSave, audit)
        return toSave
    }

    suspend fun saveEinvoiceInfo(info: EinvoiceInfoEntity): EinvoiceInfoEntity {
        val dao = step7A2Dao ?: return info
        val now = System.currentTimeMillis()
        val companyId = info.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val existing = dao.findEinvoiceByTxnId(companyId, info.txnId)
        val resolvedStatus = when {
            info.irn.isNotBlank() -> com.example.core.model.Step7A2Constants.EINVOICE_IRN_ADDED
            info.jsonExportedAtMs > 0L || info.status == com.example.core.model.Step7A2Constants.EINVOICE_JSON_EXPORTED ->
                com.example.core.model.Step7A2Constants.EINVOICE_JSON_EXPORTED
            else -> com.example.core.model.Step7A2Constants.EINVOICE_NOT_GENERATED
        }
        val toSave = info.copy(
            id = info.id.ifBlank { existing?.id ?: "einv_${UUID.randomUUID()}" },
            companyId = companyId,
            status = resolvedStatus,
            irn = info.irn.trim(),
            ackNo = info.ackNo.trim(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "EINVOICE_UPDATED",
            entityType = "einvoice_info",
            entityId = toSave.id,
            summary = "E-Invoice ${toSave.docNumber} -> ${toSave.status}${if (toSave.ackNo.isNotBlank()) " (Ack ${toSave.ackNo})" else ""}",
            createdAt = now,
            updatedAt = now
        )
        dao.saveEinvoiceInfoAtomic(toSave, audit)
        return toSave
    }

    suspend fun saveEwayInfo(info: EwayInfoEntity): EwayInfoEntity {
        val dao = step7A2Dao ?: return info
        val now = System.currentTimeMillis()
        val companyId = info.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val existing = dao.findEwayByTxnId(companyId, info.txnId)
        val toSave = info.copy(
            id = info.id.ifBlank { existing?.id ?: "eway_${UUID.randomUUID()}" },
            companyId = companyId,
            ewayBillNo = info.ewayBillNo.trim(),
            vehicleNo = info.vehicleNo.trim().uppercase(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "EWAY_BILL_UPDATED",
            entityType = "eway_info",
            entityId = toSave.id,
            summary = "E-Way Bill ${toSave.docNumber}${if (toSave.ewayBillNo.isNotBlank()) " -> EWB ${toSave.ewayBillNo}" else " transport saved"}",
            createdAt = now,
            updatedAt = now
        )
        dao.saveEwayInfoAtomic(toSave, audit)
        return toSave
    }

    suspend fun saveGstr2bReconciliation(
        importEntity: Gstr2bImportEntity,
        rows: List<Gstr2bRowEntity>,
        replaceExistingForPeriod: Boolean = true
    ): Gstr2bImportEntity {
        val dao = step7A2Dao ?: return importEntity
        val now = System.currentTimeMillis()
        val companyId = importEntity.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val toSaveImport = importEntity.copy(companyId = companyId, updatedAt = now)
        val toSaveRows = rows.map { it.copy(companyId = companyId, importId = toSaveImport.id, updatedAt = now) }
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "GSTR2B_IMPORTED",
            entityType = "gstr2b_import",
            entityId = toSaveImport.id,
            summary = "Imported GSTR-2B (${toSaveImport.fileName}): ${toSaveImport.matchedCount} matched, ${toSaveImport.mismatchCount} mismatch, ${toSaveImport.portalOnlyCount} portal-only, ${toSaveImport.booksOnlyCount} books-only",
            createdAt = now,
            updatedAt = now
        )
        dao.saveGstr2bImportWithRowsAtomic(toSaveImport, toSaveRows, replaceExistingForPeriod, audit)
        return toSaveImport
    }

    suspend fun updateGstr2bRowAction(
        row: Gstr2bRowEntity,
        updateTxnItc: Boolean = false,
        acceptPortalAmountsOnTxn: Boolean = false
    ): Gstr2bRowEntity {
        val dao = step7A2Dao ?: return row
        val now = System.currentTimeMillis()
        val companyId = row.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val updatedRow = if (acceptPortalAmountsOnTxn) {
            row.copy(
                companyId = companyId,
                booksTaxablePaise = row.taxablePaise,
                booksIgstPaise = row.igstPaise,
                booksCgstPaise = row.cgstPaise,
                booksSgstPaise = row.sgstPaise,
                booksCessPaise = row.cessPaise,
                taxableDiffPaise = 0L,
                taxDiffPaise = 0L,
                matchStatus = com.example.core.model.Step7A2Constants.MATCH_MATCHED,
                actionTaken = com.example.core.model.Step7A2Constants.ACTION_ACCEPTED_PORTAL,
                updatedAt = now
            )
        } else {
            row.copy(companyId = companyId, updatedAt = now)
        }
        val newGrandTotal = updatedRow.taxablePaise + updatedRow.portalTaxTotalPaise
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "GSTR2B_ROW_ACTION",
            entityType = "gstr2b_row",
            entityId = updatedRow.id,
            summary = "GSTR-2B ${updatedRow.invoiceNumber}: ${updatedRow.actionTaken} (ITC eligible=${updatedRow.itcEligible})",
            createdAt = now,
            updatedAt = now
        )
        dao.updateGstr2bRowAndTxnAtomic(
            row = updatedRow,
            updateTxnItc = updateTxnItc,
            acceptPortalAmountsOnTxn = acceptPortalAmountsOnTxn,
            newGrandTotalPaise = newGrandTotal,
            auditLog = audit
        )
        return updatedRow
    }

    // ========================================================================
    // STEP 7B-1: OPENING BALANCES, CAPITAL/DRAWINGS, ACCOUNT MAPPINGS,
    //            FINANCIAL YEAR CLOSING & REPORT FAVOURITES
    // ========================================================================

    suspend fun ensureStep7B1Seeded(companyId: String) {
        val dao = step7B1Dao ?: return
        if (companyId.isBlank()) return
        val existingMappings = dao.getAccountHeadMappingsOnce(companyId)
        if (existingMappings.isEmpty()) {
            dao.upsertAccountHeadMappings(
                com.example.core.model.Step7B1Constants.defaultAccountHeadMappings(companyId)
            )
        }
    }

    suspend fun saveOpeningBalancesForFy(
        fyCode: String,
        entries: List<OpeningBalanceEntity>
    ) {
        val dao = step7B1Dao ?: return
        val companyId = entries.firstOrNull()?.companyId?.ifBlank { _appPrefs.value.activeCompanyId }
            ?: _appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        val now = System.currentTimeMillis()
        val normalized = entries.map { e ->
            e.copy(
                id = e.id.ifBlank { "ob_${companyId}_${fyCode}_${e.headType}_${e.accountRefId.ifBlank { UUID.randomUUID().toString().take(8) }}" },
                companyId = companyId,
                fyCode = fyCode,
                updatedAt = now,
                isDeleted = false
            )
        }
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "OPENING_BALANCES_SAVED",
            entityType = "opening_balance",
            entityId = fyCode,
            summary = "Saved ${normalized.size} opening balance rows for $fyCode",
            createdAt = now,
            updatedAt = now
        )
        dao.saveOpeningBalancesBatchAtomic(companyId, fyCode, normalized, audit)
    }

    suspend fun recordCapitalEntry(
        entryType: String,
        amountPaise: Long,
        entryDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        bankAccountName: String = "",
        category: String = "",
        note: String = ""
    ): CapitalEntryEntity? {
        val dao = step7B1Dao ?: return null
        val companyId = _appPrefs.value.activeCompanyId
        if (companyId.isBlank() || amountPaise <= 0L) return null
        val now = System.currentTimeMillis()
        val capitalId = "cap_${UUID.randomUUID()}"
        val isCapitalIn = entryType == com.example.core.model.Step7B1Constants.CAPITAL_INTRODUCED
        val resolvedCategory = category.ifBlank {
            if (isCapitalIn) "Capital Introduced" else "Personal Withdrawal"
        }
        val modeUpper = paymentMode.uppercase()
        val isBank = modeUpper != "CASH" && bankAccountId.isNotBlank()
        val cashEntryId = if (!isBank) "ce_cap_${UUID.randomUUID()}" else ""
        val bankEntryId = if (isBank) "be_cap_${UUID.randomUUID()}" else ""

        val entry = CapitalEntryEntity(
            id = capitalId,
            companyId = companyId,
            entryType = entryType,
            entryDateMs = entryDateMs,
            amountPaise = amountPaise,
            paymentMode = if (isBank) "BANK" else "CASH",
            bankAccountId = if (isBank) bankAccountId else "",
            bankAccountName = if (isBank) bankAccountName else "",
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            category = resolvedCategory,
            note = note.trim(),
            createdAt = now,
            updatedAt = now
        )
        val cashEntry = if (!isBank) {
            CashEntryEntity(
                id = cashEntryId,
                companyId = companyId,
                entryNumber = if (isCapitalIn) "CAP-${now % 10000}" else "DRW-${now % 10000}",
                entryDate = entryDateMs,
                direction = if (isCapitalIn) "IN" else "OUT",
                entryType = if (isCapitalIn) "CAPITAL_INTRODUCED" else "DRAWINGS",
                amountPaise = amountPaise,
                category = resolvedCategory,
                sourceType = "CAPITAL",
                sourceId = capitalId,
                note = note.trim().ifBlank { resolvedCategory },
                createdAt = now,
                updatedAt = now
            )
        } else null
        val bankEntry = if (isBank) {
            BankEntryEntity(
                id = bankEntryId,
                companyId = companyId,
                bankAccountId = bankAccountId,
                bankAccountName = bankAccountName,
                entryNumber = if (isCapitalIn) "CAP-${now % 10000}" else "DRW-${now % 10000}",
                entryDate = entryDateMs,
                direction = if (isCapitalIn) "DEPOSIT" else "WITHDRAWAL",
                entryType = if (isCapitalIn) "CAPITAL_INTRODUCED" else "DRAWINGS",
                paymentMode = "BANK",
                amountPaise = amountPaise,
                category = resolvedCategory,
                sourceType = "CAPITAL",
                sourceId = capitalId,
                note = note.trim().ifBlank { resolvedCategory },
                createdAt = now,
                updatedAt = now
            )
        } else null
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = if (isCapitalIn) "CAPITAL_INTRODUCED" else "OWNER_DRAWINGS",
            entityType = "capital_entry",
            entityId = capitalId,
            summary = "${if (isCapitalIn) "Capital introduced" else "Owner drawing"}: ${Money(amountPaise).formatIndian()} via ${if (isBank) bankAccountName.ifBlank { "Bank" } else "Cash"}",
            createdAt = now,
            updatedAt = now
        )
        dao.recordCapitalEntryWithCashBankAtomic(entry, cashEntry, bankEntry, audit)
        return entry
    }

    suspend fun deleteCapitalEntry(entryId: String) {
        val dao = step7B1Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId
        val now = System.currentTimeMillis()
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "CAPITAL_ENTRY_DELETED",
            entityType = "capital_entry",
            entityId = entryId,
            summary = "Deleted owner capital/drawing entry $entryId and linked cash/bank entry",
            createdAt = now,
            updatedAt = now
        )
        dao.deleteCapitalEntryAtomic(entryId, now, audit)
    }

    suspend fun saveAccountHeadMapping(mapping: AccountHeadMappingEntity): AccountHeadMappingEntity {
        val dao = step7B1Dao ?: return mapping
        val companyId = mapping.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val now = System.currentTimeMillis()
        val toSave = mapping.copy(
            id = mapping.id.ifBlank { "ahm_${companyId}_${mapping.sourceType}_${mapping.sourceKey.lowercase().replace(Regex("[^a-z0-9]"), "_")}" },
            companyId = companyId,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "ACCOUNT_HEAD_MAPPING_SAVED",
            entityType = "account_head_mapping",
            entityId = toSave.id,
            summary = "Mapped ${toSave.sourceKey} -> ${toSave.accountHead} (${toSave.statementSection})",
            createdAt = now,
            updatedAt = now
        )
        dao.saveAccountHeadMappingAtomic(toSave, audit)
        return toSave
    }

    suspend fun closeFinancialYear(
        snapshot: FyClosingSnapshotEntity,
        nextFyCode: String,
        nextFyOpeningBalances: List<OpeningBalanceEntity>,
        nextFinancialYear: FinancialYearEntity?,
        lockClosedYear: Boolean
    ) {
        val dao = step7B1Dao ?: return
        val companyId = snapshot.companyId.ifBlank { _appPrefs.value.activeCompanyId }
        val now = System.currentTimeMillis()
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "FY_CLOSED",
            entityType = "fy_closing_snapshot",
            entityId = snapshot.fyCode,
            summary = "Closed ${snapshot.fyCode} (locked=$lockClosedYear); carried ${nextFyOpeningBalances.size} closing balances into $nextFyCode opening balances",
            createdAt = now,
            updatedAt = now
        )
        dao.closeFinancialYearAtomic(
            snapshot = snapshot.copy(companyId = companyId, updatedAt = now),
            nextFyCode = nextFyCode,
            nextFyOpeningBalances = nextFyOpeningBalances.map { it.copy(companyId = companyId, updatedAt = now) },
            nextFinancialYear = nextFinancialYear?.copy(companyId = companyId, updatedAt = now),
            lockClosedYear = lockClosedYear,
            auditLog = audit
        )
    }

    suspend fun toggleFyLock(fyCode: String, locked: Boolean, reason: String = "") {
        val dao = step7B1Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        val now = System.currentTimeMillis()
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = if (locked) "FY_LOCKED" else "FY_UNLOCKED",
            entityType = "fy_closing_snapshot",
            entityId = fyCode,
            summary = if (locked) "Locked closed financial year $fyCode" else "Unlocked $fyCode${if (reason.isNotBlank()) " — Reason: $reason" else ""}",
            createdAt = now,
            updatedAt = now
        )
        dao.toggleFyLockAtomic(companyId, fyCode, locked, now, audit)
    }

    suspend fun toggleReportFavourite(reportId: String) {
        val dao = step7B1Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        dao.toggleReportFavouriteAtomic(companyId, reportId, System.currentTimeMillis())
    }

    suspend fun recordReportOpened(reportId: String) {
        val dao = step7B1Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        dao.recordReportOpenedAtomic(companyId, reportId, System.currentTimeMillis())
    }

    // ========================================================================
    // STEP 7B-2: INCOME-TAX SUPPORT DATA REPOSITORY OPERATIONS
    // ========================================================================

    suspend fun ensureStep7B2Seeded(companyId: String) {
        val dao = step7B2Dao ?: return
        if (companyId.isBlank()) return
        val now = System.currentTimeMillis()
        val fyStartMonth = _appPrefs.value.fyStartMonth
        val curFyYr = com.example.core.model.FinancialYearRangeHelper.fyStartYearFor(now, fyStartMonth)
        val curFyCode = com.example.core.model.FinancialYearRangeHelper.fyCodeFor(curFyYr)
        val company = coreDao.getCompaniesNow().firstOrNull { it.id == companyId }

        if (dao.getTaxSettingsOnce(companyId).isEmpty()) {
            dao.upsertTaxSetting(
                com.example.core.model.Step7B2Constants.defaultTaxSetting(
                    companyId = companyId,
                    fyCode = curFyCode,
                    pan = company?.pan.orEmpty(),
                    nowMs = now
                )
            )
        }
        if (dao.getLawSectionMapsOnce(companyId).isEmpty()) {
            dao.upsertLawSectionMaps(com.example.core.model.Step7B2Constants.defaultLawSectionMaps(companyId, now))
        }
        if (dao.getAssetBlocksOnce(companyId).isEmpty()) {
            dao.upsertAssetBlocks(com.example.core.model.Step7B2Constants.defaultAssetBlocks(companyId, now))
        }
        if (dao.getTdsSectionsOnce(companyId).isEmpty()) {
            dao.upsertTdsSections(com.example.core.model.Step7B2Constants.defaultTdsSections(companyId, now))
        }
        if (dao.getTaxSlabsOnce(companyId).isEmpty()) {
            dao.upsertTaxSlabs(com.example.core.model.Step7B2Constants.defaultTaxSlabs(companyId, now))
        }
        if (dao.getTaxInstalmentDatesOnce(companyId).isEmpty()) {
            dao.upsertTaxInstalmentDates(com.example.core.model.Step7B2Constants.defaultTaxInstalmentDates(companyId, now))
        }
    }

    suspend fun saveTaxSetting(setting: TaxSettingEntity, syncPanToCompany: Boolean = true) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { setting.companyId }
        if (companyId.isBlank()) return
        val now = System.currentTimeMillis()
        val resolvedLaw = com.example.core.model.TaxLawVersionResolver.resolveLawVersion(setting.fyCode)
        val normalized = setting.copy(
            id = setting.id.ifBlank { "taxset_${companyId}_${setting.fyCode.replace(" ", "_")}" },
            companyId = companyId,
            lawVersion = resolvedLaw,
            pan = setting.pan.trim().uppercase(),
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "TAX_SETTING_SAVED",
            entityType = "tax_setting",
            entityId = normalized.id,
            summary = "Updated Tax details for ${normalized.fyCode} (${normalized.constitution}, ${normalized.taxRegime} regime, presumptive=${normalized.presumptiveEnabled})",
            createdAt = now,
            updatedAt = now
        )
        dao.saveTaxSettingWithCompanySyncAtomic(normalized, syncPanToCompany, audit)
    }

    suspend fun saveLawSectionMap(map: LawSectionMapEntity) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { map.companyId }
        if (companyId.isBlank()) return
        val now = System.currentTimeMillis()
        dao.upsertLawSectionMap(map.copy(companyId = companyId, updatedAt = now))
    }

    suspend fun saveAssetBlock(block: AssetBlockEntity) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { block.companyId }
        if (companyId.isBlank()) return
        val now = System.currentTimeMillis()
        dao.upsertAssetBlock(block.copy(companyId = companyId, updatedAt = now))
    }

    suspend fun saveFixedAsset(asset: FixedAssetEntity): FixedAssetEntity {
        val dao = step7B2Dao ?: return asset
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { asset.companyId }
        if (companyId.isBlank()) return asset
        val now = System.currentTimeMillis()
        val normalized = asset.copy(
            id = asset.id.ifBlank { "fa_${UUID.randomUUID()}" },
            companyId = companyId,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = if (normalized.isDisposed) "FIXED_ASSET_DISPOSED" else "FIXED_ASSET_SAVED",
            entityType = "fixed_asset",
            entityId = normalized.id,
            summary = if (normalized.isDisposed) {
                "Disposed fixed asset '${normalized.name}' for ${Money(normalized.disposalValuePaise).formatIndian()}"
            } else {
                "Saved fixed asset '${normalized.name}' (${normalized.blockName}, ${Money(normalized.costPaise).formatIndian()})"
            },
            createdAt = now,
            updatedAt = now
        )
        dao.saveFixedAssetAtomic(normalized, audit)
        return normalized
    }

    suspend fun deleteFixedAsset(assetId: String) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId
        val now = System.currentTimeMillis()
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "FIXED_ASSET_DELETED",
            entityType = "fixed_asset",
            entityId = assetId,
            summary = "Deleted fixed asset $assetId",
            createdAt = now,
            updatedAt = now
        )
        dao.deleteFixedAssetAtomic(assetId, now, audit)
    }

    suspend fun saveTdsSection(section: TdsSectionEntity) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { section.companyId }
        if (companyId.isBlank()) return
        dao.upsertTdsSection(section.copy(companyId = companyId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveTdsEntry(entry: TdsEntryEntity): TdsEntryEntity {
        val dao = step7B2Dao ?: return entry
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { entry.companyId }
        if (companyId.isBlank()) return entry
        val now = System.currentTimeMillis()
        val normalized = entry.copy(
            id = entry.id.ifBlank { "tdse_${UUID.randomUUID()}" },
            companyId = companyId,
            partyPan = entry.partyPan.trim().uppercase(),
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "TDS_ENTRY_SAVED",
            entityType = "tds_entry",
            entityId = normalized.id,
            summary = "Recorded TDS ${normalized.direction} (${normalized.sectionLabel.ifBlank { normalized.sectionCode }}): ${Money(normalized.tdsAmountPaise).formatIndian()} for ${normalized.partyName}",
            createdAt = now,
            updatedAt = now
        )
        dao.saveTdsEntryAtomic(normalized, audit)
        return normalized
    }

    suspend fun deleteTdsEntry(entryId: String) {
        step7B2Dao?.softDeleteTdsEntry(entryId, System.currentTimeMillis())
    }

    suspend fun updateTdsForm26AsAmount(entryId: String, amountPaise: Long) {
        step7B2Dao?.updateTdsForm26AsAmount(entryId, amountPaise, System.currentTimeMillis())
    }

    suspend fun saveTcsEntry(entry: TcsEntryEntity): TcsEntryEntity {
        val dao = step7B2Dao ?: return entry
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { entry.companyId }
        if (companyId.isBlank()) return entry
        val now = System.currentTimeMillis()
        val normalized = entry.copy(
            id = entry.id.ifBlank { "tcse_${UUID.randomUUID()}" },
            companyId = companyId,
            partyPan = entry.partyPan.trim().uppercase(),
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "TCS_ENTRY_SAVED",
            entityType = "tcs_entry",
            entityId = normalized.id,
            summary = "Recorded TCS ${normalized.direction} (${normalized.sectionLabel.ifBlank { normalized.sectionCode }}): ${Money(normalized.tcsAmountPaise).formatIndian()} for ${normalized.partyName}",
            createdAt = now,
            updatedAt = now
        )
        dao.saveTcsEntryAtomic(normalized, audit)
        return normalized
    }

    suspend fun deleteTcsEntry(entryId: String) {
        step7B2Dao?.softDeleteTcsEntry(entryId, System.currentTimeMillis())
    }

    suspend fun updateTcsForm26AsAmount(entryId: String, amountPaise: Long) {
        step7B2Dao?.updateTcsForm26AsAmount(entryId, amountPaise, System.currentTimeMillis())
    }

    /**
     * Records an Advance Tax Challan atomically in ONE Room transaction:
     * - Proprietors / Partners (postAsTaxExpense == false): posts to capital_entry (DRAWINGS) + Cash/Bank
     *   so Owner's Capital decreases while P&L Net Profit stays completely unaffected.
     * - Companies / LLPs (postAsTaxExpense == true): posts to expense ("Income Tax / Advance Tax") + Cash/Bank.
     */
    suspend fun recordAdvanceTaxChallan(
        fyCode: String,
        instalmentLabel: String,
        paymentDateMs: Long,
        amountPaise: Long,
        bsrCode: String,
        challanSerialNo: String,
        paymentMode: String,
        bankAccountId: String = "",
        bankAccountName: String = "",
        postAsTaxExpense: Boolean = false,
        note: String = ""
    ): AdvanceTaxPaymentEntity? {
        val dao = step7B2Dao ?: return null
        val companyId = _appPrefs.value.activeCompanyId
        if (companyId.isBlank() || amountPaise <= 0L) return null
        val now = System.currentTimeMillis()
        val paymentId = "advtax_${UUID.randomUUID()}"
        val isBank = !paymentMode.equals("CASH", ignoreCase = true) && bankAccountId.isNotBlank()
        val cashEntryId = if (!isBank) "ce_adv_${UUID.randomUUID()}" else ""
        val bankEntryId = if (isBank) "be_adv_${UUID.randomUUID()}" else ""
        val postingType = if (postAsTaxExpense) {
            com.example.core.model.Step7B2Constants.POSTING_TAX_EXPENSE
        } else {
            com.example.core.model.Step7B2Constants.POSTING_DRAWINGS
        }
        val capitalId = if (!postAsTaxExpense) "cap_adv_${UUID.randomUUID()}" else ""
        val expenseId = if (postAsTaxExpense) "exp_adv_${UUID.randomUUID()}" else ""
        val refDesc = buildString {
            append("Advance Tax ($fyCode • $instalmentLabel)")
            if (challanSerialNo.isNotBlank()) append(" • Challan #$challanSerialNo")
            if (bsrCode.isNotBlank()) append(" • BSR $bsrCode")
            if (note.isNotBlank()) append(" • ${note.trim()}")
        }

        val payment = AdvanceTaxPaymentEntity(
            id = paymentId,
            companyId = companyId,
            fyCode = fyCode,
            instalmentLabel = instalmentLabel.ifBlank { "Advance Tax" },
            paymentDateMs = paymentDateMs,
            amountPaise = amountPaise,
            bsrCode = bsrCode.trim(),
            challanSerialNo = challanSerialNo.trim(),
            paymentMode = if (isBank) "BANK" else "CASH",
            bankAccountId = if (isBank) bankAccountId else "",
            bankAccountName = if (isBank) bankAccountName else "",
            postingType = postingType,
            capitalEntryId = capitalId,
            expenseId = expenseId,
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            note = note.trim(),
            createdAt = now,
            updatedAt = now
        )

        val capitalEntry = if (!postAsTaxExpense) {
            CapitalEntryEntity(
                id = capitalId,
                companyId = companyId,
                entryType = com.example.core.model.Step7B1Constants.DRAWINGS,
                entryDateMs = paymentDateMs,
                amountPaise = amountPaise,
                paymentMode = if (isBank) "BANK" else "CASH",
                bankAccountId = if (isBank) bankAccountId else "",
                bankAccountName = if (isBank) bankAccountName else "",
                cashEntryId = cashEntryId,
                bankEntryId = bankEntryId,
                category = "Income Tax Paid",
                note = refDesc,
                createdAt = now,
                updatedAt = now
            )
        } else null

        val expenseEntry = if (postAsTaxExpense) {
            ExpenseEntity(
                id = expenseId,
                companyId = companyId,
                expenseNumber = "ADV-${now % 10000}",
                expenseDate = paymentDateMs,
                categoryId = "cat_income_tax",
                categoryName = "Income Tax / Advance Tax",
                amountPaise = amountPaise,
                taxablePaise = amountPaise,
                paymentMode = if (isBank) "BANK" else "CASH",
                bankAccountId = if (isBank) bankAccountId else "",
                bankAccountName = if (isBank) bankAccountName else "",
                billNumber = challanSerialNo.trim(),
                note = refDesc,
                createdAt = now,
                updatedAt = now
            )
        } else null

        val cashEntry = if (!isBank) {
            CashEntryEntity(
                id = cashEntryId,
                companyId = companyId,
                entryNumber = "TAX-${now % 10000}",
                entryDate = paymentDateMs,
                direction = "OUT",
                entryType = if (postAsTaxExpense) "EXPENSE" else "DRAWINGS",
                amountPaise = amountPaise,
                category = "Income Tax Paid",
                sourceType = "ADVANCE_TAX",
                sourceId = paymentId,
                note = refDesc,
                createdAt = now,
                updatedAt = now
            )
        } else null

        val bankEntry = if (isBank) {
            BankEntryEntity(
                id = bankEntryId,
                companyId = companyId,
                bankAccountId = bankAccountId,
                bankAccountName = bankAccountName,
                entryNumber = "TAX-${now % 10000}",
                entryDate = paymentDateMs,
                direction = "WITHDRAWAL",
                entryType = if (postAsTaxExpense) "EXPENSE" else "DRAWINGS",
                paymentMode = "BANK",
                amountPaise = amountPaise,
                category = "Income Tax Paid",
                sourceType = "ADVANCE_TAX",
                sourceId = paymentId,
                note = refDesc,
                createdAt = now,
                updatedAt = now
            )
        } else null

        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "ADVANCE_TAX_CHALLAN_RECORDED",
            entityType = "advance_tax_payment",
            entityId = paymentId,
            summary = "Recorded Advance Tax challan ${Money(amountPaise).formatIndian()} ($fyCode, $postingType)",
            createdAt = now,
            updatedAt = now
        )

        dao.recordAdvanceTaxChallanAtomic(payment, capitalEntry, expenseEntry, cashEntry, bankEntry, audit)
        return payment
    }

    suspend fun deleteAdvanceTaxChallan(paymentId: String) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId
        val now = System.currentTimeMillis()
        val audit = AuditLogEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId.ifBlank { "owner" },
            userName = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            action = "ADVANCE_TAX_CHALLAN_DELETED",
            entityType = "advance_tax_payment",
            entityId = paymentId,
            summary = "Deleted Advance Tax challan $paymentId",
            createdAt = now,
            updatedAt = now
        )
        dao.deleteAdvanceTaxChallanAtomic(paymentId, now, audit)
    }

    suspend fun saveTaxSlab(slab: TaxSlabEntity) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { slab.companyId }
        if (companyId.isBlank()) return
        dao.upsertTaxSlab(slab.copy(companyId = companyId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveTaxInstalmentDate(instalment: TaxInstalmentDateEntity) {
        val dao = step7B2Dao ?: return
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { instalment.companyId }
        if (companyId.isBlank()) return
        dao.upsertTaxInstalmentDate(instalment.copy(companyId = companyId, updatedAt = System.currentTimeMillis()))
    }

    // ========================================================================
    // STEP 7B-3 ACTIONS: ITR DATA SHEET NOTES, CA PACK LOGS & INPUT LOADER
    // ========================================================================

    suspend fun saveItrDatasheetNote(note: ItrDatasheetNoteEntity): ItrDatasheetNoteEntity {
        val dao = step7B3Dao ?: return note
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { note.companyId }
        if (companyId.isBlank()) return note
        val now = System.currentTimeMillis()
        val saved = note.copy(
            id = note.id.ifBlank { java.util.UUID.randomUUID().toString() },
            companyId = companyId,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = java.util.UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName,
            action = "ITR_DATASHEET_NOTE_SAVED",
            entityType = "itr_datasheet_note",
            entityId = saved.id,
            summary = "${saved.fyCode} • ${saved.sectionKey}.${saved.fieldKey} (${saved.sourceLabel})",
            createdAt = now,
            updatedAt = now
        )
        dao.saveItrDatasheetNoteAtomic(saved, audit)
        return saved
    }

    suspend fun deleteItrDatasheetNote(noteId: String) {
        step7B3Dao?.softDeleteItrDatasheetNote(noteId, System.currentTimeMillis())
    }

    suspend fun recordCaPackLog(log: CaPackLogEntity): CaPackLogEntity {
        val dao = step7B3Dao ?: return log
        val companyId = _appPrefs.value.activeCompanyId.ifBlank { log.companyId }
        if (companyId.isBlank()) return log
        val now = System.currentTimeMillis()
        val saved = log.copy(
            id = log.id.ifBlank { java.util.UUID.randomUUID().toString() },
            companyId = companyId,
            updatedAt = now
        )
        val audit = AuditLogEntity(
            id = java.util.UUID.randomUUID().toString(),
            companyId = companyId,
            userId = _appPrefs.value.activeUserId,
            userName = _appPrefs.value.activeUserName,
            action = "CA_PACK_GENERATED",
            entityType = "ca_pack_log",
            entityId = saved.id,
            summary = "CA Pack ${saved.fyCode}: ${saved.fileName} (${saved.fileCount} files, ${if (saved.isPasswordProtected) "Encrypted" else "Standard"})",
            createdAt = now,
            updatedAt = now
        )
        dao.recordCaPackLogAtomic(saved, audit)
        return saved
    }

    suspend fun deleteCaPackLog(logId: String) {
        step7B3Dao?.softDeleteCaPackLog(logId, System.currentTimeMillis())
    }

    suspend fun loadCaPackInputData(
        companyId: String,
        fyCode: String
    ): com.example.core.pdf.CaPackInputData {
        val resolvedCompanyId = companyId.ifBlank {
            _appPrefs.value.activeCompanyId.ifBlank {
                coreDao.getCompaniesNow().firstOrNull()?.id.orEmpty()
            }
        }
        val company = coreDao.getCompaniesNow().firstOrNull { it.id == resolvedCompanyId }
        val fyStartMonth = company?.fyStartMonth ?: _appPrefs.value.fyStartMonth
        val taxSettings = step7B2Dao?.getTaxSettingsOnce(resolvedCompanyId).orEmpty()
        val lawCtx = com.example.core.model.TaxLawVersionResolver.resolveContext(fyCode)
        val activeSetting = taxSettings.firstOrNull { !it.isDeleted && it.fyCode == fyCode }
            ?: taxSettings.firstOrNull { !it.isDeleted }?.copy(fyCode = fyCode, lawVersion = lawCtx.lawVersion)
            ?: com.example.core.model.Step7B2Constants.defaultTaxSetting(
                companyId = resolvedCompanyId,
                fyCode = fyCode,
                pan = company?.pan.orEmpty()
            )
        val loans = step5BDao?.getLoansNow(resolvedCompanyId).orEmpty()
        val loanSchedules = loans.flatMap { step5BDao?.getLoanSchedulesForLoanNow(it.id).orEmpty() }
        return com.example.core.pdf.CaPackInputData(
            company = company,
            taxSetting = activeSetting,
            lawMaps = step7B2Dao?.getLawSectionMapsOnce(resolvedCompanyId).orEmpty(),
            assetBlocks = step7B2Dao?.getAssetBlocksOnce(resolvedCompanyId).orEmpty(),
            fixedAssets = step7B2Dao?.getFixedAssetsOnce(resolvedCompanyId).orEmpty(),
            depreciationEntries = step7B2Dao?.observeDepreciationEntries(resolvedCompanyId)?.first().orEmpty(),
            tdsEntries = step7B2Dao?.getTdsEntriesOnce(resolvedCompanyId).orEmpty(),
            tcsEntries = step7B2Dao?.getTcsEntriesOnce(resolvedCompanyId).orEmpty(),
            advanceTaxPayments = step7B2Dao?.getAdvanceTaxPaymentsOnce(resolvedCompanyId).orEmpty(),
            taxSlabs = step7B2Dao?.getTaxSlabsOnce(resolvedCompanyId).orEmpty(),
            taxInstalmentDates = step7B2Dao?.getTaxInstalmentDatesOnce(resolvedCompanyId).orEmpty(),
            transactions = step3ADao?.getTransactionsNow(resolvedCompanyId).orEmpty(),
            txnLines = step3ADao?.observeAllTxnLines(resolvedCompanyId)?.first().orEmpty(),
            txnTaxLines = step3ADao?.observeAllTxnTaxLines(resolvedCompanyId)?.first().orEmpty(),
            txnLinks = step3ADao?.observeTxnLinks(resolvedCompanyId)?.first().orEmpty(),
            payments = step3ADao?.observePayments(resolvedCompanyId)?.first().orEmpty(),
            expenses = step5BDao?.getExpensesNow(resolvedCompanyId).orEmpty(),
            otherIncomes = step5BDao?.getOtherIncomesNow(resolvedCompanyId).orEmpty(),
            parties = step3ADao?.getAllPartiesNow(resolvedCompanyId).orEmpty(),
            partyLedgerEntries = step7B3Dao?.getAllPartyLedgerEntriesNow(resolvedCompanyId).orEmpty(),
            items = step3ADao?.getAllItemsNow(resolvedCompanyId).orEmpty(),
            stockCostLayers = step3ADao?.observeStockCostLayers(resolvedCompanyId)?.first().orEmpty(),
            bankAccounts = step5ADao?.getBankAccountsNow(resolvedCompanyId).orEmpty(),
            cashEntries = step5ADao?.getCashEntriesChronologicalNow(resolvedCompanyId).orEmpty(),
            bankEntries = step5ADao?.getBankEntriesChronologicalNow(resolvedCompanyId).orEmpty(),
            loans = loans,
            loanSchedules = loanSchedules,
            employees = step6BDao?.getEmployeesNow(resolvedCompanyId).orEmpty(),
            payrollRuns = step6BDao?.getPayrollRunsNow(resolvedCompanyId).orEmpty(),
            payrollLines = step6BDao?.observePayrollLines(resolvedCompanyId)?.first().orEmpty(),
            advanceLoans = step6BDao?.getAdvanceLoansNow(resolvedCompanyId).orEmpty(),
            advanceRecoveries = step6BDao?.observeAdvanceRecoveries(resolvedCompanyId)?.first().orEmpty(),
            openingBalances = step7B1Dao?.getOpeningBalancesForFyOnce(resolvedCompanyId, fyCode).orEmpty(),
            capitalEntries = step7B1Dao?.getCapitalEntriesOnce(resolvedCompanyId).orEmpty(),
            accountHeadMappings = step7B1Dao?.getAccountHeadMappingsOnce(resolvedCompanyId).orEmpty(),
            gstSettings = step7A1Dao?.getGstSettingsOnce(resolvedCompanyId).orEmpty(),
            gstReturnSnapshots = step7A2Dao?.getReturnSnapshotsOnce(resolvedCompanyId).orEmpty(),
            attachments = coreDao.observeAttachments(resolvedCompanyId).first(),
            datasheetNotes = step7B3Dao?.getItrDatasheetNotesForFyOnce(resolvedCompanyId, fyCode).orEmpty(),
            stockCostingMethod = _appPrefs.value.stockCostingMethod,
            lastBackupTimestampMs = getLastBackupTimestampMs(),
            fyStartMonth = fyStartMonth,
            printSettings = _appPrefs.value.pdfPrintSettings
        )
    }

    suspend fun resetEntireApp() {
        step9BDao?.let { dao ->
            dao.clearPartyNotes()
            dao.clearAllRecentSearches()
        }
        step7B3Dao?.let { dao ->
            dao.clearItrDatasheetNotes()
            dao.clearCaPackLogs()
        }
        step7B2Dao?.let { dao ->
            dao.clearTaxInstalmentDates()
            dao.clearTaxSlabs()
            dao.clearAdvanceTaxPayments()
            dao.clearTcsEntries()
            dao.clearTdsEntries()
            dao.clearTdsSections()
            dao.clearDepreciationEntries()
            dao.clearFixedAssets()
            dao.clearAssetBlocks()
            dao.clearLawSectionMaps()
            dao.clearTaxSettings()
        }
        step7B1Dao?.let { dao ->
            dao.clearReportFavourites()
            dao.clearFyClosingSnapshots()
            dao.clearAccountHeadMappings()
            dao.clearCapitalEntries()
            dao.clearOpeningBalances()
        }
        step7A2Dao?.let { dao ->
            dao.clearGstr2bRows()
            dao.clearGstr2bImports()
            dao.clearEwayInfos()
            dao.clearEinvoiceInfos()
            dao.clearGstDueDates()
        }
        step7A1Dao?.let { dao ->
            dao.clearGstExportLogs()
            dao.clearGstReturnSnapshots()
            dao.clearGstSettings()
        }
        step6BDao?.let { dao ->
            dao.clearPayslips()
            dao.clearAdvanceRecoveries()
            dao.clearAdvanceLoans()
            dao.clearPayrollPayments()
            dao.clearPayrollLines()
            dao.clearPayrollRuns()
            dao.clearPayrollSettings()
        }
        step6ADao?.let { dao ->
            dao.clearEmployeeDocuments()
            dao.clearSalaryStructures()
            dao.clearAttendance()
            dao.clearLeaveRequests()
            dao.clearLeaveBalances()
            dao.clearLeaveTypes()
            dao.clearHolidays()
            dao.clearEmployees()
        }
        step8ADao?.let { dao ->
            dao.clearBackupLogs()
            dao.clearRestoreLogs()
        }
        step5BDao?.let { dao ->
            dao.clearLoanSchedules()
            dao.clearLoans()
            dao.clearBudgets()
            dao.clearOtherIncomes()
            dao.clearExpenses()
            dao.clearExpenseCategories()
        }
        step5ADao?.let { dao ->
            dao.clearBankReconciliations()
            dao.clearBankEntries()
            dao.clearCashEntries()
            dao.clearBankAccounts()
        }
        step3ADao?.let { dao ->
            dao.clearProductionMaterials()
            dao.clearProductionEntries()
            dao.clearStockCostLayers()
            dao.clearRecurringTemplates()
            dao.clearCheques()
            dao.clearPaymentAllocations()
            dao.clearPayments()
            dao.clearTxnLinks()
            dao.clearTxnTaxLines()
            dao.clearTxnCharges()
            dao.clearTxnLines()
            dao.clearTransactions()
        }
        step2Dao?.let { dao ->
            dao.clearPriceListItems()
            dao.clearPriceLists()
            dao.clearItemBundles()
            dao.clearStockTransfers()
            dao.clearStockAdjustments()
            dao.clearStockLedger()
            dao.clearWarehouses()
            dao.clearItemVariants()
            dao.clearItemSerials()
            dao.clearItemBatches()
            dao.clearUnitConversions()
            dao.clearItemUnits()
            dao.clearItemCategories()
            dao.clearItems()
            dao.clearPartyCustomFields()
            dao.clearPartyLedgerEntries()
            dao.clearPartyGroups()
            dao.clearPartyAddresses()
            dao.clearParties()
        }
        coreDao.clearAuditLogs()
        coreDao.clearAttachments()
        coreDao.clearHsnMaster()
        coreDao.clearTaxRates()
        coreDao.clearNumberSeries()
        coreDao.clearFinancialYears()
        coreDao.clearSettings()
        coreDao.clearRolePermissions()
        coreDao.clearUsers()
        coreDao.clearCompanies()
        runCatching { database?.openHelper?.writableDatabase?.execSQL("DELETE FROM `firm_activity_log`") }

        // 1. Cancel background WorkManager jobs & active notifications
        runCatching {
            androidx.work.WorkManager.getInstance(context).cancelAllWork()
        }
        runCatching {
            androidx.core.app.NotificationManagerCompat.from(context).cancelAll()
        }

        // 2. Remove dynamic app shortcuts & release persisted SAF URI permissions
        runCatching {
            androidx.core.content.pm.ShortcutManagerCompat.removeAllDynamicShortcuts(context)
        }
        runCatching {
            val resolver = context.contentResolver
            resolver.persistedUriPermissions.forEach { perm ->
                val flags = (if (perm.isReadPermission) android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION else 0) or
                    (if (perm.isWritePermission) android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION else 0)
                runCatching { resolver.releasePersistableUriPermission(perm.uri, flags) }
            }
        }

        // 3. Delete all app files in filesDir & cacheDir (except active DataStore dir wiped separately)
        runCatching {
            context.filesDir.listFiles()?.forEach { child ->
                if (child.name != "datastore") {
                    child.deleteRecursively()
                }
            }
        }
        runCatching {
            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        }

        // 4. Clear DataStore and ALL SharedPreferences files
        prefs.edit().clear().commit()
        runCatching { context.vanijyaDataStore.edit { it.clear() } }
        val knownPrefNames = listOf(
            "vanijya_app_prefs",
            com.example.ui.theme.ThemePreferenceMirror.PREFS_NAME,
            "vanijya_vault_keystore_prefs",
            "vanijya_autobackup_pw_vault",
            "vanijya_pin_rate_limit",
            "vanijya_widget_snapshot",
            "vanijya_diagnostics_log_v1",
            "vanijya_process_drafts_v1",
            "vanijya_notif_prefs",
            "vanijya_finance_alert_throttle"
        )
        knownPrefNames.forEach { prefName ->
            runCatching {
                context.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit().clear().commit()
            }
        }
        runCatching {
            val sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
            sharedPrefsDir.listFiles()?.forEach { file ->
                val baseName = file.name.removeSuffix(".xml")
                runCatching {
                    context.getSharedPreferences(baseName, Context.MODE_PRIVATE).edit().clear().commit()
                }
                file.delete()
            }
        }
        com.example.ui.theme.ThemePreferenceMirror.resetToLight(context)

        // 5. Reset widget snapshot to clean zero state
        runCatching {
            com.example.core.widget.WidgetSnapshotStore.saveAndRefresh(
                context,
                com.example.core.widget.WidgetSummarySnapshot()
            )
        }

        // 6. Delete all Android Keystore aliases created by Vanijya
        runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val aliases = ks.aliases().toList()
            aliases.filter { it.startsWith("vanijya_") }.forEach { alias ->
                runCatching { ks.deleteEntry(alias) }
            }
        }

        completedSetupOps.clear()
        _appPrefs.value = AppPreferencesState()
    }

    // =========================================================================
    // STEP 9B: GLOBAL SEARCH (ROOM FTS4), RECENT SEARCHES & SECURITY AUDIT
    // =========================================================================

    fun observeRecentSearches(companyId: String): Flow<List<RecentSearchEntity>> =
        step9BDao?.observeRecentSearches(companyId) ?: emptyFlow()

    suspend fun recordRecentSearch(query: String) {
        val cleaned = query.trim()
        val companyId = _appPrefs.value.activeCompanyId
        if (cleaned.length < 2 || companyId.isBlank()) return
        val dao = step9BDao ?: return
        val now = System.currentTimeMillis()
        dao.deleteRecentSearchByQuery(companyId, cleaned)
        dao.upsertRecentSearch(
            RecentSearchEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                query = cleaned,
                searchedAtMs = now,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun clearRecentSearches() {
        val companyId = _appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        step9BDao?.clearRecentSearches(companyId)
    }

    suspend fun searchGlobalDatabase(
        companyId: String,
        rawQuery: String,
        limitPerGroup: Int = 15
    ): GlobalDbSearchHits = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank() || companyId.isBlank()) return@withContext GlobalDbSearchHits()
        val dao = step9BDao ?: return@withContext GlobalDbSearchHits()

        val tokens = trimmed
            .split(Regex("""\s+"""))
            .map { it.replace(Regex("""[^A-Za-z0-9\u0900-\u09FF]"""), "") }
            .filter { it.isNotBlank() }
        val ftsQuery = tokens.joinToString(" ") { "$it*" }
        val likeQuery = "%$trimmed%"

        val parties = if (ftsQuery.isNotBlank()) {
            runCatching { dao.searchPartiesFts(companyId, ftsQuery, limitPerGroup) }
                .getOrDefault(emptyList())
                .ifEmpty { dao.searchPartiesLike(companyId, likeQuery, limitPerGroup) }
        } else {
            dao.searchPartiesLike(companyId, likeQuery, limitPerGroup)
        }

        val items = if (ftsQuery.isNotBlank()) {
            runCatching { dao.searchItemsFts(companyId, ftsQuery, limitPerGroup) }
                .getOrDefault(emptyList())
                .ifEmpty { dao.searchItemsLike(companyId, likeQuery, limitPerGroup) }
        } else {
            dao.searchItemsLike(companyId, likeQuery, limitPerGroup)
        }

        val txns = if (ftsQuery.isNotBlank()) {
            runCatching { dao.searchTxnsFts(companyId, ftsQuery, limitPerGroup) }
                .getOrDefault(emptyList())
                .ifEmpty { dao.searchTxnsLike(companyId, likeQuery, limitPerGroup) }
        } else {
            dao.searchTxnsLike(companyId, likeQuery, limitPerGroup)
        }

        val employees = dao.searchEmployees(companyId, likeQuery, limitPerGroup)
        val expenses = dao.searchExpenses(companyId, likeQuery, limitPerGroup)

        GlobalDbSearchHits(
            parties = parties,
            items = items,
            transactions = txns,
            employees = employees,
            expenses = expenses
        )
    }

    suspend fun addCustomRoleWithUser(
        fullName: String,
        customRoleName: String,
        pin: String,
        modulePermissions: List<RolePermissionEntity>
    ): AppUserEntity? {
        val cleanRole = customRoleName.trim().uppercase().replace(' ', '_')
        if (fullName.isBlank() || cleanRole.isBlank() || pin.length != 6) return null
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id ?: return null
        }
        val now = System.currentTimeMillis()
        val salted = PinHasher.hashPin(pin)
        val user = AppUserEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            fullName = fullName.trim(),
            role = cleanRole,
            pinHash = salted.hashHex,
            pinSalt = salted.saltHex,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )
        coreDao.upsertUser(user)
        val rows = modulePermissions.map {
            it.copy(
                id = "${companyId}_${cleanRole}_${it.module}",
                companyId = companyId,
                role = cleanRole,
                updatedAt = now
            )
        }
        if (rows.isNotEmpty()) {
            coreDao.upsertRolePermissions(rows)
        }
        recordSecurityAuditEvent(
            action = "CUSTOM_ROLE_USER_ADDED",
            summary = "Added ${user.fullName} with custom role $cleanRole"
        )
        return user
    }

    suspend fun recordSecurityAuditEvent(action: String, summary: String) {
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id ?: return
        }
        val now = System.currentTimeMillis()
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = action,
                entityType = "security",
                entityId = _appPrefs.value.activeUserId,
                summary = summary,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    // =========================================================================
    // STEP 9B PART (e): PARTY NOTES & FOLLOW-UPS, DATA INTEGRITY & SAMPLE DATA
    // =========================================================================

    fun observePartyNotes(companyId: String): Flow<List<PartyNoteEntity>> =
        step9BDao?.observePartyNotesForCompany(companyId) ?: emptyFlow()

    suspend fun addPartyNote(
        partyId: String,
        partyName: String,
        noteText: String,
        followUpAtMs: Long?
    ): PartyNoteEntity? {
        val cleaned = noteText.trim()
        if (partyId.isBlank() || cleaned.isBlank()) return null
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id ?: return null
        }
        val dao = step9BDao ?: return null
        val now = System.currentTimeMillis()
        val note = PartyNoteEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            partyId = partyId,
            partyName = partyName.trim(),
            noteText = cleaned,
            followUpAtMs = followUpAtMs,
            isCompleted = false,
            createdBy = _appPrefs.value.activeUserName.ifBlank { "Owner" },
            createdAt = now,
            updatedAt = now
        )
        dao.upsertPartyNote(note)
        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = _appPrefs.value.activeUserId,
                userName = _appPrefs.value.activeUserName,
                action = "PARTY_NOTE_ADDED",
                entityType = "party_note",
                entityId = note.id,
                summary = "Note for ${note.partyName}: ${cleaned.take(60)}",
                createdAt = now,
                updatedAt = now
            )
        )
        return note
    }

    suspend fun togglePartyNoteCompleted(noteId: String, completed: Boolean) {
        if (noteId.isBlank()) return
        step9BDao?.setPartyNoteCompleted(noteId, completed, System.currentTimeMillis())
    }

    suspend fun deletePartyNote(noteId: String) {
        if (noteId.isBlank()) return
        step9BDao?.softDeletePartyNote(noteId, System.currentTimeMillis())
    }

    suspend fun runDataIntegrityDiagnostics(): DataIntegrityReport? {
        val db = database ?: return null
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id.orEmpty()
        }
        if (companyId.isBlank()) return null
        return DataIntegrityEngine.runFullDiagnostics(context, db, companyId)
    }

    suspend fun repairBalancesAndOrphans(): Pair<Boolean, String> {
        val db = database ?: return false to "Database handle unavailable."
        val companyId = _appPrefs.value.activeCompanyId.ifBlank {
            coreDao.getCompaniesNow().firstOrNull()?.id.orEmpty()
        }
        if (companyId.isBlank()) return false to "No active company selected."
        val (fixedParties, fixedItems) = runCatching { fixReconciliationMismatches() }.getOrDefault(0 to 0)
        val reconFixed = fixedParties + fixedItems
        val orphansFixed = runCatching {
            DataIntegrityEngine.repairOrphanTxnLines(db, companyId)
        }.getOrDefault(0)
        val total = reconFixed + orphansFixed
        recordSecurityAuditEvent(
            action = "DATA_INTEGRITY_REPAIR",
            summary = "Repaired $reconFixed ledger/stock mismatches and $orphansFixed orphan line items"
        )
        return if (total > 0) {
            true to "Repaired $reconFixed balance/stock mismatch(es) and $orphansFixed orphan line(s)."
        } else {
            true to "All party balances, stock totals, and line items are already consistent."
        }
    }

    suspend fun rebuildSearchIndexes(): Pair<Boolean, String> {
        val db = database ?: return false to "Database handle unavailable."
        val ok = DataIntegrityEngine.rebuildSearchIndexes(db)
        return if (ok) {
            recordSecurityAuditEvent(
                action = "FTS_REBUILD",
                summary = "Rebuilt SQLite FTS4 search indexes for parties, items, and documents"
            )
            true to "Search indexes rebuilt cleanly."
        } else {
            false to "Could not rebuild search indexes."
        }
    }

    suspend fun optimizeDatabase(): Pair<Boolean, String> {
        val db = database ?: return false to "Database handle unavailable."
        val ok = DataIntegrityEngine.optimizeDatabase(db)
        return if (ok) {
            true to "Database query planner optimized (ANALYZE + PRAGMA optimize)."
        } else {
            false to "Database optimization could not complete."
        }
    }
}

data class GlobalDbSearchHits(
    val parties: List<PartyEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val transactions: List<TxnEntity> = emptyList(),
    val employees: List<EmployeeEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList()
)

