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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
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
        val AUTO_BACKUP_SETTINGS_JSON = stringPreferencesKey("auto_backup_settings_json")
    }

    private val _appPrefs = MutableStateFlow(loadPrefsFromDisk())
    val appPrefs: StateFlow<AppPreferencesState> = _appPrefs.asStateFlow()

    init {
        repoScope.launch {
            val activeId = _appPrefs.value.activeCompanyId
            if (activeId.isNotBlank()) {
                ensureStep2MasterDataSeeded(activeId)
                ensureStep3ADataSeeded(activeId)
                ensureStep5ACashBankSeeded(activeId)
                ensureStep5BSeeded(activeId)
                ensureStep6ASeeded(activeId)
                ensureStep6BSeeded(activeId)
                ensureStep7A1Seeded(activeId)
                ensureStep7A2Seeded(activeId)
                ensureStep7B1Seeded(activeId)
                ensureStep7B2Seeded(activeId)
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
                            autoBackupSettings = ds[Keys.AUTO_BACKUP_SETTINGS_JSON]?.let {
                                deserializeAutoBackupSettings(it)
                            } ?: current.autoBackupSettings
                        )
                        if (nextCompanyId.isNotBlank()) {
                            ensureStep2MasterDataSeeded(nextCompanyId)
                            ensureStep3ADataSeeded(nextCompanyId)
                            ensureStep5ACashBankSeeded(nextCompanyId)
                            ensureStep5BSeeded(nextCompanyId)
                            ensureStep6ASeeded(nextCompanyId)
                            ensureStep6BSeeded(nextCompanyId)
                            ensureStep7A1Seeded(nextCompanyId)
                            ensureStep7A2Seeded(nextCompanyId)
                            ensureStep7B1Seeded(nextCompanyId)
                            ensureStep7B2Seeded(nextCompanyId)
                        }
                    }
                }
            }
        }
    }

    private fun loadPrefsFromDisk(): AppPreferencesState {
        val roleStr = prefs.getString("active_user_role", AppRole.OWNER.name) ?: AppRole.OWNER.name
        val roleNameStr = prefs.getString("active_user_role_name", roleStr) ?: roleStr
        val themeStr = prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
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
            themeMode = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.SYSTEM),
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
            .putString("auto_backup_settings_json", serializeAutoBackupSettings(updated.autoBackupSettings))
            .apply()
        com.example.core.notifications.VanijyaNotificationCenter.savePreferences(context, updated.notificationPreferences)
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
        appLockEnabled: Boolean = true
    ): CompanyEntity {
        val now = System.currentTimeMillis()
        val companyId = UUID.randomUUID().toString()

        val company = CompanyEntity(
            id = companyId,
            companyId = companyId,
            businessName = businessName.ifBlank { "Shree Ganesh Traders" },
            legalName = legalName.ifBlank { businessName.ifBlank { "Shree Ganesh Traders" } },
            logoUri = logoUri,
            address = address,
            phone = phone,
            email = email,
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
        coreDao.upsertCompany(company)

        val ownerHasPin = appLockEnabled && ownerPin.length == 6
        val ownerSalted = if (ownerHasPin) PinHasher.hashPin(ownerPin) else if (appLockEnabled) PinHasher.hashPin("123456") else null
        val ownerUser = AppUserEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            fullName = "Business Owner",
            role = AppRole.OWNER.name,
            pinHash = ownerSalted?.hashHex.orEmpty(),
            pinSalt = ownerSalted?.saltHex.orEmpty(),
            isActive = true,
            createdAt = now,
            updatedAt = now
        )
        coreDao.upsertUser(ownerUser)

        val defaultRolePins = listOf(
            Triple("Store Manager", AppRole.MANAGER, "222222"),
            Triple("Sales Counter", AppRole.SALESPERSON, "333333"),
            Triple("Senior Accountant", AppRole.ACCOUNTANT, "444444"),
            Triple("Audit Viewer", AppRole.VIEWER, "555555")
        )
        defaultRolePins.forEach { (name, role, pin) ->
            val salted = PinHasher.hashPin(pin)
            coreDao.upsertUser(
                AppUserEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    fullName = name,
                    role = role.name,
                    pinHash = salted.hashHex,
                    pinSalt = salted.saltHex,
                    isActive = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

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

        // Load bundled offline HSN/SAC directory asset (fallback to core list if in unit test without asset stream)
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

        // Seed Step 2 Parties, Groups, Price Lists, Godowns, Units, Categories, Items, Batches & Ledgers
        ensureStep2MasterDataSeeded(companyId)
        // Seed Step 3A Sales Invoices, Quotations, Orders, Challans, Credit Notes, Payments, Cheques & Recurring Templates
        ensureStep3ADataSeeded(companyId)
        // Seed Step 5A Bank Accounts & initial Cash/Bank entries matching seeded company profile
        ensureStep5ACashBankSeeded(companyId)
        // Seed Step 5B Default 16 Expense Categories & process any due recurring expenses
        ensureStep5BSeeded(companyId)
        // Seed Step 6A Default Leave Types (Casual, Sick, Earned)
        ensureStep6ASeeded(companyId)
        // Seed Step 6B Default Statutory Payroll Settings
        ensureStep6BSeeded(companyId)
        // Seed Step 7A-1 Default GST Settings from Company Profile
        ensureStep7A1Seeded(companyId)
        // Seed Step 7A-2 Default Editable GST Due Dates
        ensureStep7A2Seeded(companyId)
        // Seed Step 7B-1 Default Account Head Mappings
        ensureStep7B1Seeded(companyId)
        // Seed Step 7B-2 Default Income-Tax Rules, Section Maps, Asset Blocks, TDS Sections, Slabs & Instalments
        ensureStep7B2Seeded(companyId)

        coreDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = ownerUser.id,
                userName = ownerUser.fullName,
                action = "COMPANY_CREATED",
                entityType = "company",
                entityId = companyId,
                summary = "Initialized encrypted company vault for ${company.businessName} ($gstMode)",
                createdAt = now,
                updatedAt = now
            )
        )

        updatePreferences {
            it.copy(
                activeCompanyId = companyId,
                activeUserId = ownerUser.id,
                activeUserName = ownerUser.fullName,
                activeUserRole = AppRole.OWNER,
                languageCode = languageCode,
                fyStartMonth = fyStartMonth,
                appLockEnabled = appLockEnabled,
                appLockTipDismissed = appLockEnabled,
                biometricEnabled = appLockEnabled && biometricEnabled,
                onboardingCompleted = true
            )
        }

        return company
    }

    /**
     * Seeds default Step 2 master data (Party Groups, Price Lists, Warehouses/Godowns,
     * Units, Unit Conversions, Item Categories, Parties + Ledgers, Items + Batches + Stock Ledgers)
     * if the company does not yet have any parties or items.
     */
    suspend fun ensureStep2MasterDataSeeded(companyId: String) {
        val dao = step2Dao ?: return
        if (companyId.isBlank()) return

        // Ensure bundled HSN directory is loaded
        val bundledHsn = BundledHsnDirectoryLoader.loadFromAssets(context, companyId)
        if (bundledHsn.isNotEmpty()) {
            coreDao.upsertHsnList(bundledHsn)
        }

        val existingParties = dao.getPartiesNow(companyId)
        val existingItems = dao.getItemsNow(companyId)
        if (existingParties.isNotEmpty() || existingItems.isNotEmpty()) return

        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L

        // 1. Party Groups
        val groups = listOf(
            PartyGroupEntity("${companyId}_grp_retail", companyId, "Retail Customers", "Regular store & walk-in retail buyers", 0, now, now),
            PartyGroupEntity("${companyId}_grp_wholesale", companyId, "Wholesale Buyers", "Bulk B2B dealers & sub-distributors", 300, now, now),
            PartyGroupEntity("${companyId}_grp_supplier", companyId, "FMCG & Raw Suppliers", "Primary factory & super-stockist suppliers", 0, now, now),
            PartyGroupEntity("${companyId}_grp_logistics", companyId, "Transport & Logistics", "GTA freight & local courier partners", 0, now, now)
        )
        dao.upsertPartyGroups(groups)

        // 2. Price Lists
        val priceLists = listOf(
            PriceListEntity("${companyId}_pl_retail", companyId, "Standard Retail", "Default MRP / Retail selling price", 0, true, now, now),
            PriceListEntity("${companyId}_pl_wholesale", companyId, "Wholesale Tier-1", "Bulk wholesale rate for registered B2B buyers", 500, false, now, now),
            PriceListEntity("${companyId}_pl_distributor", companyId, "Distributor VIP", "Special net rate for district stockists", 800, false, now, now)
        )
        dao.upsertPriceLists(priceLists)

        // 3. Warehouses (Godowns)
        val mainGodownId = "${companyId}_wh_main"
        val shopFloorId = "${companyId}_wh_shop"
        val coldStorageId = "${companyId}_wh_cold"
        val warehouses = listOf(
            WarehouseEntity(mainGodownId, companyId, "Main Godown", "GDN-01", "Plot 14, MIDC Industrial Area, Pune", "Ramesh Kulkarni", "9823011223", true, now, now),
            WarehouseEntity(shopFloorId, companyId, "Retail Counter", "SHP-01", "MG Road Ground Floor Showroom, Pune", "Suresh Patil", "9823044556", false, now, now),
            WarehouseEntity(coldStorageId, companyId, "Cold Storage Annex", "CLD-02", "Market Yard Phase 2, Pune", "Mahesh Deshmukh", "9823077889", false, now, now)
        )
        dao.upsertWarehouses(warehouses)

        // 4. Units & Conversions (1 BOX = 12 PCS, 1 BAG = 25 KG, 1 CASE = 24 LTR)
        val units = listOf(
            ItemUnitEntity("${companyId}_u_pcs", companyId, "PCS", "Pieces", "PCS-PIECES", now, now),
            ItemUnitEntity("${companyId}_u_box", companyId, "BOX", "Corrugated Box", "BOX-BOX", now, now),
            ItemUnitEntity("${companyId}_u_kg", companyId, "KG", "Kilograms", "KGS-KILOGRAMS", now, now),
            ItemUnitEntity("${companyId}_u_gm", companyId, "GM", "Grams", "GMS-GRAMMES", now, now),
            ItemUnitEntity("${companyId}_u_ltr", companyId, "LTR", "Litres", "LTR-LITRES", now, now),
            ItemUnitEntity("${companyId}_u_bag", companyId, "BAG", "Jute / PP Bag", "BAG-BAGS", now, now),
            ItemUnitEntity("${companyId}_u_doz", companyId, "DOZ", "Dozen (12 Pcs)", "DOZ-DOZENS", now, now)
        )
        dao.upsertItemUnits(units)

        val conversions = listOf(
            UnitConversionEntity("${companyId}_conv_box_pcs", companyId, "BOX", "PCS", 12, now, now),
            UnitConversionEntity("${companyId}_conv_bag_kg", companyId, "BAG", "KG", 25, now, now),
            UnitConversionEntity("${companyId}_conv_doz_pcs", companyId, "DOZ", "PCS", 12, now, now)
        )
        dao.upsertUnitConversions(conversions)

        // 5. Item Categories
        val catKiranaId = "${companyId}_cat_kirana"
        val catElecId = "${companyId}_cat_elec"
        val catFmcgId = "${companyId}_cat_fmcg"
        val catHardwareId = "${companyId}_cat_hw"
        val catServicesId = "${companyId}_cat_srv"
        val categories = listOf(
            ItemCategoryEntity(catKiranaId, companyId, "Kirana & Staples", "Rice, Atta, Edible Oil, Sugar & Spices", now, now),
            ItemCategoryEntity(catElecId, companyId, "Electricals & Appliances", "LED Bulbs, Fans, Wires, Inverters & POS Hardware", now, now),
            ItemCategoryEntity(catFmcgId, companyId, "FMCG & Dairy", "Packaged Snacks, Ghee, Beverages & Personal Care", now, now),
            ItemCategoryEntity(catHardwareId, companyId, "Hardware & Packaging", "Adhesives, Fasteners, Cartons & Tools", now, now),
            ItemCategoryEntity(catServicesId, companyId, "Services & AMC", "Installation, Delivery & Maintenance Services", now, now)
        )
        dao.upsertItemCategories(categories)

        // 6. Seed Parties with valid 15-char GSTINs, Addresses, Custom Fields, and Multi-Bucket Aging Ledger Entries
        data class SeedPartySpec(
            val idSuffix: String,
            val name: String,
            val type: String,
            val phone: String,
            val email: String,
            val gstin: String,
            val pan: String,
            val stateCode: String,
            val stateName: String,
            val groupId: String,
            val groupName: String,
            val openingPaise: Long,
            val isToCollect: Boolean,
            val creditLimitPaise: Long,
            val creditDays: Int,
            val city: String,
            val addressLine: String,
            val ageDaysAgo: Int
        )

        val partySpecs = listOf(
            SeedPartySpec(
                "mehta", "Mehta Kirana & Traders", "CUSTOMER", "9876501234", "mehtakirana@gmail.com",
                "27AAPFM3456D1Z9", "AAPFM3456D", "27", "Maharashtra",
                "${companyId}_grp_wholesale", "Wholesale Buyers",
                64_500_00L, true, 75_000_00L, 15, "Pune", "Shop 12, Market Yard Wholesale Mandi", 18
            ),
            SeedPartySpec(
                "balaji", "Shree Balaji Distributors", "CUSTOMER", "9823098765", "accounts@balajidist.in",
                "27AABCS9876G1Z3", "AABCS9876G", "27", "Maharashtra",
                "${companyId}_grp_wholesale", "Wholesale Buyers",
                42_800_00L, true, 40_000_00L, 30, "Mumbai", "Gala 4, Bhiwandi Logistics Park", 45
            ),
            SeedPartySpec(
                "patel", "Patel Hardware Mart", "BOTH", "9765432109", "patelhardware@yahoo.in",
                "27AAJFP4321F1Z8", "AAJFP4321F", "27", "Maharashtra",
                "${companyId}_grp_retail", "Retail Customers",
                28_200_00L, true, 50_000_00L, 30, "Nashik", "44 Panchavati Main Road", 72
            ),
            SeedPartySpec(
                "kaveri", "Kaveri Supermart", "CUSTOMER", "9811223344", "Purchase@kaverimart.in",
                "27AADCK9012C1Z9", "AADCK9012C", "27", "Maharashtra",
                "${companyId}_grp_retail", "Retail Customers",
                18_900_00L, true, 50_000_00L, 15, "Nagpur", "Plot 9, Sitabuldi Commercial Complex", 98
            ),
            SeedPartySpec(
                "hindustan", "Hindustan Agro Supply Co.", "SUPPLIER", "9820445566", "billing@hindustanagro.co.in",
                "27AABCH5678B1Z2", "AABCH5678B", "27", "Maharashtra",
                "${companyId}_grp_supplier", "FMCG & Raw Suppliers",
                51_000_00L, false, 2_00_000_00L, 45, "Kolhapur", "APMC Grain Hub Sector 3", 22
            ),
            SeedPartySpec(
                "apex", "Apex Packaging Industries", "SUPPLIER", "9820112233", "sales@apexpack.in",
                "27AAACA1234A1Z5", "AAACA1234A", "27", "Maharashtra",
                "${companyId}_grp_supplier", "FMCG & Raw Suppliers",
                24_600_00L, false, 1_50_000_00L, 30, "Chakan", "Phase II MIDC Chakan", 52
            ),
            SeedPartySpec(
                "narmada", "Narmada Logistics", "SUPPLIER", "9898776655", "ops@narmadalogistics.in",
                "24AABCN7890E1Z4", "AABCN7890E", "24", "Gujarat",
                "${companyId}_grp_logistics", "Transport & Logistics",
                11_900_00L, false, 1_00_000_00L, 15, "Surat", "Ring Road Transport Nagar", 12
            )
        )

        partySpecs.forEach { spec ->
            val partyId = "${companyId}_party_${spec.idSuffix}"
            val entryTimestamp = now - spec.ageDaysAgo * dayMs
            val signedBalance = if (spec.isToCollect) spec.openingPaise else -spec.openingPaise
            val party = PartyEntity(
                id = partyId,
                companyId = companyId,
                name = spec.name,
                partyType = spec.type,
                phone = spec.phone,
                altPhone = "",
                email = spec.email,
                gstin = spec.gstin,
                pan = spec.pan,
                stateCode = spec.stateCode,
                stateName = spec.stateName,
                groupId = spec.groupId,
                groupName = spec.groupName,
                openingBalancePaise = spec.openingPaise,
                isToCollect = spec.isToCollect,
                currentBalancePaise = signedBalance,
                creditLimitPaise = spec.creditLimitPaise,
                creditDays = spec.creditDays,
                priceListId = "${companyId}_pl_wholesale",
                priceListName = "Wholesale Tier-1",
                notes = "Verified B2B partner in ${spec.city}",
                birthday = "15 Aug",
                anniversary = "26 Jan",
                createdAt = entryTimestamp,
                updatedAt = now
            )
            val addresses = listOf(
                PartyAddressEntity(
                    id = "${partyId}_addr_bill",
                    companyId = companyId,
                    partyId = partyId,
                    addressType = "BILLING",
                    label = "Registered Billing Office",
                    line1 = spec.addressLine,
                    city = spec.city,
                    stateCode = spec.stateCode,
                    stateName = spec.stateName,
                    pincode = "411001",
                    isDefault = true,
                    createdAt = entryTimestamp,
                    updatedAt = now
                ),
                PartyAddressEntity(
                    id = "${partyId}_addr_ship",
                    companyId = companyId,
                    partyId = partyId,
                    addressType = "SHIPPING",
                    label = "Warehouse Delivery Gate",
                    line1 = "${spec.addressLine} (Godown Gate 2)",
                    city = spec.city,
                    stateCode = spec.stateCode,
                    stateName = spec.stateName,
                    pincode = "411001",
                    isDefault = false,
                    createdAt = entryTimestamp,
                    updatedAt = now
                )
            )
            val customFields = listOf(
                PartyCustomFieldEntity(
                    id = "${partyId}_cf_fssai",
                    companyId = companyId,
                    partyId = partyId,
                    fieldKey = "FSSAI / Trade License",
                    fieldValue = "115240${spec.phone.takeLast(6)}",
                    createdAt = entryTimestamp,
                    updatedAt = now
                ),
                PartyCustomFieldEntity(
                    id = "${partyId}_cf_transport",
                    companyId = companyId,
                    partyId = partyId,
                    fieldKey = "Preferred Transport",
                    fieldValue = "Narmada Roadlines",
                    createdAt = entryTimestamp,
                    updatedAt = now
                )
            )
            dao.savePartyWithDetailsInTransaction(party, addresses, customFields)
        }

        // 7. Seed Items, Batches (including expiring within 30 days), Variants, Serials, Bundles & Stock Ledger
        val item1Id = "${companyId}_item_basmati"
        val item2Id = "${companyId}_item_ghee"
        val item3Id = "${companyId}_item_oil"
        val item4Id = "${companyId}_item_bulb"
        val item5Id = "${companyId}_item_scanner"
        val item6Id = "${companyId}_item_carton"
        val item7Id = "${companyId}_item_amc"

        val items = listOf(
            // Normal high-value stock
            ItemEntity(
                id = item1Id,
                companyId = companyId,
                itemType = "PRODUCT",
                name = "India Gate Classic Basmati Rice (25kg Bag)",
                itemCode = "SKU-RICE-25",
                hsnSacCode = "1006",
                categoryId = catKiranaId,
                categoryName = "Kirana & Staples",
                brand = "India Gate",
                primaryUnit = "BAG",
                secondaryUnit = "KG",
                conversionRate = 25,
                salePricePaise = 2_850_00L,
                purchasePricePaise = 2_400_00L,
                wholesalePricePaise = 2_680_00L,
                wholesaleMinQty = 5L,
                mrpPaise = 3_100_00L,
                taxRateBps = 500,
                taxInclusive = false,
                cessBps = 0,
                openingStockQty = 110L,
                openingStockDate = now - 30 * dayMs,
                currentStockQty = 110L, // ₹2,64,000 cost
                minStockAlertQty = 20L,
                rackLocation = "Aisle A • Rack 01",
                barcode = "8901491101844",
                trackBatch = true,
                trackSerial = false,
                warehouseId = mainGodownId,
                warehouseName = "Main Godown",
                description = "Aged extra-long grain basmati rice in moisture-proof 25kg PP bag",
                createdAt = now - 30 * dayMs,
                updatedAt = now
            ),
            // Expiring batch item + normal stock
            ItemEntity(
                id = item2Id,
                companyId = companyId,
                itemType = "PRODUCT",
                name = "Amul Pure Cow Ghee 1L Tin",
                itemCode = "SKU-GHEE-1L",
                hsnSacCode = "0405",
                categoryId = catFmcgId,
                categoryName = "FMCG & Dairy",
                brand = "Amul",
                primaryUnit = "PCS",
                secondaryUnit = "BOX",
                conversionRate = 12,
                salePricePaise = 640_00L,
                purchasePricePaise = 560_00L,
                wholesalePricePaise = 610_00L,
                wholesaleMinQty = 12L,
                mrpPaise = 665_00L,
                taxRateBps = 1200,
                taxInclusive = true,
                cessBps = 0,
                openingStockQty = 180L,
                openingStockDate = now - 25 * dayMs,
                currentStockQty = 180L, // ₹1,00,800 cost
                minStockAlertQty = 24L,
                rackLocation = "Cold Annex • Shelf B2",
                barcode = "8901262010023",
                trackBatch = true,
                trackSerial = false,
                warehouseId = coldStorageId,
                warehouseName = "Cold Storage Annex",
                description = "Agmark Special Grade pure cow ghee 1 Litre tin pack",
                createdAt = now - 25 * dayMs,
                updatedAt = now
            ),
            // LOW STOCK #1 + EXPIRING BATCH #2
            ItemEntity(
                id = item3Id,
                companyId = companyId,
                itemType = "PRODUCT",
                name = "Fortune Sunlite Refined Sunflower Oil 15L Jar",
                itemCode = "SKU-OIL-15L",
                hsnSacCode = "1512",
                categoryId = catKiranaId,
                categoryName = "Kirana & Staples",
                brand = "Fortune",
                primaryUnit = "PCS",
                secondaryUnit = "BOX",
                conversionRate = 4,
                salePricePaise = 2_180_00L,
                purchasePricePaise = 1_950_00L,
                wholesalePricePaise = 2_090_00L,
                wholesaleMinQty = 4L,
                mrpPaise = 2_350_00L,
                taxRateBps = 500,
                taxInclusive = false,
                cessBps = 0,
                openingStockQty = 8L,
                openingStockDate = now - 20 * dayMs,
                currentStockQty = 8L, // <= minStockAlertQty (15) -> LOW STOCK! (₹15,600 cost)
                minStockAlertQty = 15L,
                rackLocation = "Aisle B • Rack 04",
                barcode = "8906007280194",
                trackBatch = true,
                trackSerial = false,
                warehouseId = mainGodownId,
                warehouseName = "Main Godown",
                description = "15 Litre commercial tin jar with Vitamin A & D",
                createdAt = now - 20 * dayMs,
                updatedAt = now
            ),
            // LOW STOCK #2 with Unit Conversion (1 BOX = 12 PCS)
            ItemEntity(
                id = item4Id,
                companyId = companyId,
                itemType = "PRODUCT",
                name = "Philips 9W AceBright LED Bulb (Cool Day Light)",
                itemCode = "SKU-LED-9W",
                hsnSacCode = "8539",
                categoryId = catElecId,
                categoryName = "Electricals & Appliances",
                brand = "Philips",
                primaryUnit = "PCS",
                secondaryUnit = "BOX",
                conversionRate = 12,
                salePricePaise = 95_00L,
                purchasePricePaise = 65_00L,
                wholesalePricePaise = 82_00L,
                wholesaleMinQty = 12L,
                mrpPaise = 130_00L,
                taxRateBps = 1200,
                taxInclusive = false,
                cessBps = 0,
                openingStockQty = 16L,
                openingStockDate = now - 15 * dayMs,
                currentStockQty = 16L, // <= minStockAlertQty (24) -> LOW STOCK! (₹1,040 cost)
                minStockAlertQty = 24L,
                rackLocation = "Counter • Bay 02",
                barcode = "8718696574119",
                trackBatch = false,
                trackSerial = false,
                warehouseId = shopFloorId,
                warehouseName = "Retail Counter",
                description = "B22 base 9W 6500K energy saver LED bulb (1 Box = 12 Pcs)",
                createdAt = now - 15 * dayMs,
                updatedAt = now
            ),
            // Serial / IMEI Tracked Item
            ItemEntity(
                id = item5Id,
                companyId = companyId,
                itemType = "PRODUCT",
                name = "TVS-E BS-i302G Wireless 2D Barcode Scanner",
                itemCode = "SKU-POS-2D",
                hsnSacCode = "8471",
                categoryId = catElecId,
                categoryName = "Electricals & Appliances",
                brand = "TVS Electronics",
                primaryUnit = "PCS",
                secondaryUnit = "BOX",
                conversionRate = 10,
                salePricePaise = 4_250_00L,
                purchasePricePaise = 3_400_00L,
                wholesalePricePaise = 3_950_00L,
                wholesaleMinQty = 3L,
                mrpPaise = 4_999_00L,
                taxRateBps = 1800,
                taxInclusive = false,
                cessBps = 0,
                openingStockQty = 30L,
                openingStockDate = now - 12 * dayMs,
                currentStockQty = 30L, // ₹1,02,000 cost
                minStockAlertQty = 5L,
                rackLocation = "Locked Cabinet • C1",
                barcode = "8901122334455",
                trackBatch = false,
                trackSerial = true,
                warehouseId = shopFloorId,
                warehouseName = "Retail Counter",
                description = "High-speed 1D/2D QR & GST e-Invoice barcode scanner with USB dongle",
                createdAt = now - 12 * dayMs,
                updatedAt = now
            ),
            // LOW STOCK #3
            ItemEntity(
                id = item6Id,
                companyId = companyId,
                itemType = "PRODUCT",
                name = "5-Ply Heavy Duty Corrugated Master Carton",
                itemCode = "SKU-BOX-5PLY",
                hsnSacCode = "4819",
                categoryId = catHardwareId,
                categoryName = "Hardware & Packaging",
                brand = "Apex Pack",
                primaryUnit = "PCS",
                secondaryUnit = "DOZ",
                conversionRate = 12,
                salePricePaise = 65_00L,
                purchasePricePaise = 46_00L,
                wholesalePricePaise = 56_00L,
                wholesaleMinQty = 50L,
                mrpPaise = 80_00L,
                taxRateBps = 1800,
                taxInclusive = false,
                cessBps = 0,
                openingStockQty = 55L,
                openingStockDate = now - 10 * dayMs,
                currentStockQty = 55L, // <= minStockAlertQty (100) -> LOW STOCK! (₹2,530 cost)
                minStockAlertQty = 100L,
                rackLocation = "Mezzanine Loft • M3",
                barcode = "8909988776655",
                trackBatch = false,
                trackSerial = false,
                warehouseId = mainGodownId,
                warehouseName = "Main Godown",
                description = "24x18x18 inch 5-ply kraft shipping box",
                createdAt = now - 10 * dayMs,
                updatedAt = now
            ),
            // Service Item (SAC 9987)
            ItemEntity(
                id = item7Id,
                companyId = companyId,
                itemType = "SERVICE",
                name = "Annual POS & Weighing Scale Calibration AMC",
                itemCode = "SRV-AMC-POS",
                hsnSacCode = "9987",
                categoryId = catServicesId,
                categoryName = "Services & AMC",
                brand = "Vanijya Care",
                primaryUnit = "PCS",
                secondaryUnit = "",
                conversionRate = 1,
                salePricePaise = 3_500_00L,
                purchasePricePaise = 0L,
                wholesalePricePaise = 3_000_00L,
                wholesaleMinQty = 1L,
                mrpPaise = 3_500_00L,
                taxRateBps = 1800,
                taxInclusive = false,
                cessBps = 0,
                openingStockQty = 0L,
                openingStockDate = now,
                currentStockQty = 0L,
                minStockAlertQty = 0L,
                rackLocation = "On-Site Service",
                barcode = "9987001122",
                trackBatch = false,
                trackSerial = false,
                warehouseId = shopFloorId,
                warehouseName = "Retail Counter",
                description = "On-site preventive maintenance & stamping service (SAC 9987)",
                createdAt = now - 5 * dayMs,
                updatedAt = now
            )
        )
        // Total seeded Stock Value = 2,64,000 + 1,00,800 + 15,600 + 1,040 + 1,02,000 + 2,530 = ₹4,85,970.00
        // Low Stock SKUs = 3 (item3, item4, item6)
        // Expiring Batches = 2 (below)

        val batches = listOf(
            // Expiring in 11 days!
            ItemBatchEntity(
                id = "${item2Id}_batch_exp1",
                companyId = companyId,
                itemId = item2Id,
                itemName = "Amul Pure Cow Ghee 1L Tin",
                warehouseId = coldStorageId,
                warehouseName = "Cold Storage Annex",
                batchNumber = "B-AMUL-0926A",
                mfgDate = now - 170 * dayMs,
                expiryDate = now + 11 * dayMs, // Expiring within 30 days
                openingQty = 40L,
                availableQty = 40L,
                purchasePricePaise = 560_00L,
                salePricePaise = 640_00L,
                mrpPaise = 665_00L,
                createdAt = now - 25 * dayMs,
                updatedAt = now
            ),
            // Fresh batch (180 days left)
            ItemBatchEntity(
                id = "${item2Id}_batch_fresh",
                companyId = companyId,
                itemId = item2Id,
                itemName = "Amul Pure Cow Ghee 1L Tin",
                warehouseId = coldStorageId,
                warehouseName = "Cold Storage Annex",
                batchNumber = "B-AMUL-1126B",
                mfgDate = now - 15 * dayMs,
                expiryDate = now + 180 * dayMs,
                openingQty = 140L,
                availableQty = 140L,
                purchasePricePaise = 560_00L,
                salePricePaise = 640_00L,
                mrpPaise = 665_00L,
                createdAt = now - 15 * dayMs,
                updatedAt = now
            ),
            // Expiring in 19 days!
            ItemBatchEntity(
                id = "${item3Id}_batch_exp2",
                companyId = companyId,
                itemId = item3Id,
                itemName = "Fortune Sunlite Refined Sunflower Oil 15L Jar",
                warehouseId = mainGodownId,
                warehouseName = "Main Godown",
                batchNumber = "B-FORT-0826X",
                mfgDate = now - 160 * dayMs,
                expiryDate = now + 19 * dayMs, // Expiring within 30 days
                openingQty = 8L,
                availableQty = 8L,
                purchasePricePaise = 1_950_00L,
                salePricePaise = 2_180_00L,
                mrpPaise = 2_350_00L,
                createdAt = now - 20 * dayMs,
                updatedAt = now
            ),
            // Long shelf-life Basmati batch
            ItemBatchEntity(
                id = "${item1Id}_batch_main",
                companyId = companyId,
                itemId = item1Id,
                itemName = "India Gate Classic Basmati Rice (25kg Bag)",
                warehouseId = mainGodownId,
                warehouseName = "Main Godown",
                batchNumber = "B-IGR-2026-Q4",
                mfgDate = now - 30 * dayMs,
                expiryDate = now + 330 * dayMs,
                openingQty = 110L,
                availableQty = 110L,
                purchasePricePaise = 2_400_00L,
                salePricePaise = 2_850_00L,
                mrpPaise = 3_100_00L,
                createdAt = now - 30 * dayMs,
                updatedAt = now
            )
        )

        val variants = listOf(
            ItemVariantEntity(
                id = "${item1Id}_var_25kg",
                companyId = companyId,
                itemId = item1Id,
                variantName = "Pack Size: 25kg Commercial Bag",
                skuCode = "SKU-RICE-25",
                barcode = "8901491101844",
                salePricePaise = 2_850_00L,
                purchasePricePaise = 2_400_00L,
                stockQty = 80L,
                createdAt = now,
                updatedAt = now
            ),
            ItemVariantEntity(
                id = "${item1Id}_var_5kg",
                companyId = companyId,
                itemId = item1Id,
                variantName = "Pack Size: 5kg Family Pouch (x5)",
                skuCode = "SKU-RICE-5X5",
                barcode = "8901491101851",
                salePricePaise = 2_950_00L,
                purchasePricePaise = 2_450_00L,
                stockQty = 30L,
                createdAt = now,
                updatedAt = now
            )
        )

        val serials = listOf(
            ItemSerialEntity("${item5Id}_sn1", companyId, item5Id, "", shopFloorId, "TVSE-2D-2026-00981", "IN_STOCK", 24, now, now),
            ItemSerialEntity("${item5Id}_sn2", companyId, item5Id, "", shopFloorId, "TVSE-2D-2026-00982", "IN_STOCK", 24, now, now),
            ItemSerialEntity("${item5Id}_sn3", companyId, item5Id, "", shopFloorId, "TVSE-2D-2026-00983", "SOLD", 24, now, now)
        )

        val bundles = listOf(
            ItemBundleEntity(
                id = "${companyId}_bundle_festive_kirana",
                companyId = companyId,
                parentItemId = item1Id,
                bundleName = "Festive Ration Combo (25kg Basmati + 2L Cow Ghee)",
                componentItemId = item2Id,
                componentItemName = "Amul Pure Cow Ghee 1L Tin",
                componentQty = 2L,
                bundleSalePricePaise = 3_990_00L,
                createdAt = now,
                updatedAt = now
            )
        )

        items.forEach { item ->
            dao.saveItemWithDetailsInTransaction(item = item)
        }
        dao.upsertItemBatches(batches)
        dao.upsertItemVariants(variants)
        dao.upsertItemSerials(serials)
        dao.upsertItemBundles(bundles)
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
        ensureStep2MasterDataSeeded(company.id)
        ensureStep3ADataSeeded(company.id)
        ensureStep7B1Seeded(company.id)
        ensureStep7B2Seeded(company.id)
        val users = coreDao.getUsersNow(company.id)
        val owner = users.firstOrNull { it.role == AppRole.OWNER.name } ?: users.firstOrNull()
        updatePreferences {
            it.copy(
                activeCompanyId = company.id,
                activeUserId = owner?.id ?: "",
                activeUserName = owner?.fullName ?: "Owner",
                activeUserRole = AppRole.OWNER,
                fyStartMonth = company.fyStartMonth
            )
        }
    }

    // ========================================================================
    // STEP 3A SEEDING & MUTATION METHODS (GST ENGINE, SALES DOCS & PAYMENTS)
    // ========================================================================

    suspend fun ensureStep3ADataSeeded(companyId: String) {
        val dao = step3ADao ?: return
        if (companyId.isBlank()) return
        val existingTxns = dao.getTransactionsNow(companyId)
        if (existingTxns.isNotEmpty()) return

        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val invPrefix = _appPrefs.value.invoicePrefix.ifBlank { "INV/26-27/" }

        val mehtaId = "${companyId}_party_mehta"
        val balajiId = "${companyId}_party_balaji"
        val patelId = "${companyId}_party_patel"
        val kaveriId = "${companyId}_party_kaveri"

        val itemRiceId = "${companyId}_item_basmati"
        val itemGheeId = "${companyId}_item_ghee"
        val itemOilId = "${companyId}_item_oil"
        val itemBulbId = "${companyId}_item_bulb"
        val itemScannerId = "${companyId}_item_scanner"
        val itemAmcId = "${companyId}_item_amc"
        val mainWhId = "${companyId}_wh_main"

        // 1. Quotation EST/26-27/0001 -> Converted to SO/26-27/0001 -> DC/26-27/0001 -> INV/26-27/0001
        val est1Id = "${companyId}_txn_est_1"
        val so1Id = "${companyId}_txn_so_1"
        val dc1Id = "${companyId}_txn_dc_1"
        val inv1Id = "${companyId}_txn_inv_1"
        val inv2Id = "${companyId}_txn_inv_2"
        val inv3Id = "${companyId}_txn_inv_3"
        val inv4Id = "${companyId}_txn_inv_4"
        val est2Id = "${companyId}_txn_est_2"
        val cn1Id = "${companyId}_txn_cn_1"

        val inv1Total = 29_925_00L // 10 bags Basmati @ ₹2,850 = ₹28,500 + 5% GST (₹1,425) = ₹29,925
        val inv1Cost = 24_000_00L  // 10 bags @ ₹2,400 = ₹24,000 -> Gross Profit = ₹4,500

        val inv2Total = 42_800_00L // Partial paid (₹20,000 paid, ₹22,800 balance)
        val inv2Cost = 34_200_00L

        val inv3Total = 28_200_00L // Unpaid
        val inv3Cost = 22_100_00L

        val inv4Total = 18_900_00L // Overdue
        val inv4Cost = 14_800_00L

        val seededTxns = listOf(
            // Paid Tax Invoice #1 (Mehta Kirana - Today)
            TxnEntity(
                id = inv1Id,
                companyId = companyId,
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "${invPrefix}0001",
                txnDate = now - 2 * 3600_000L,
                dueDate = now + 15 * dayMs,
                partyId = mehtaId,
                partyName = "Mehta Kirana & Traders",
                partyGstin = "27AAPFM3456D1Z9",
                partyPhone = "9876501234",
                billingAddress = "Shop 12, Market Yard Wholesale Mandi, Pune",
                shippingAddress = "Shop 12, Market Yard Wholesale Mandi (Godown Gate 2), Pune",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 28_500_00L,
                lineDiscountTotalPaise = 0L,
                invoiceDiscountPaise = 0L,
                taxableSubtotalPaise = 28_500_00L,
                cgstTotalPaise = 712_50L,
                sgstTotalPaise = 712_50L,
                igstTotalPaise = 0L,
                cessTotalPaise = 0L,
                totalTaxPaise = 1_425_00L,
                grandTotalPaise = inv1Total,
                paidAmountPaise = inv1Total,
                balanceAmountPaise = 0L,
                totalCostPaise = inv1Cost,
                grossProfitPaise = 4_500_00L,
                status = "Paid",
                paymentTerms = "15 Days Credit",
                notes = "Delivered via Narmada Roadlines",
                termsText = "Goods once sold will not be taken back. Subject to Pune jurisdiction.",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(inv1Total)),
                warehouseId = mainWhId,
                warehouseName = "Main Godown",
                createdAt = now - 2 * 3600_000L,
                updatedAt = now
            ),
            // Partial Tax Invoice #2 (Shree Balaji Distributors - 2 days ago)
            TxnEntity(
                id = inv2Id,
                companyId = companyId,
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "${invPrefix}0002",
                txnDate = now - 2 * dayMs,
                dueDate = now + 12 * dayMs,
                partyId = balajiId,
                partyName = "Shree Balaji Distributors",
                partyGstin = "27AABCS9876G1Z3",
                partyPhone = "9823098765",
                billingAddress = "Gala 4, Bhiwandi Logistics Park, Mumbai",
                shippingAddress = "Gala 4, Bhiwandi Logistics Park, Mumbai",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 38_214_28L,
                taxableSubtotalPaise = 38_214_28L,
                cgstTotalPaise = 2_292_86L,
                sgstTotalPaise = 2_292_86L,
                totalTaxPaise = 4_585_72L,
                grandTotalPaise = inv2Total,
                paidAmountPaise = 20_000_00L,
                balanceAmountPaise = 22_800_00L,
                totalCostPaise = inv2Cost,
                grossProfitPaise = 4_014_28L,
                status = "Partial",
                paymentTerms = "30 Days Credit",
                notes = "Part payment received via UPI",
                termsText = "Interest @18% p.a. applicable after due date.",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(inv2Total)),
                warehouseId = mainWhId,
                warehouseName = "Main Godown",
                createdAt = now - 2 * dayMs,
                updatedAt = now
            ),
            // Unpaid Tax Invoice #3 (Patel Hardware Mart - 5 days ago)
            TxnEntity(
                id = inv3Id,
                companyId = companyId,
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "${invPrefix}0003",
                txnDate = now - 5 * dayMs,
                dueDate = now + 10 * dayMs,
                partyId = patelId,
                partyName = "Patel Hardware Mart",
                partyGstin = "27AAJFP4321F1Z8",
                partyPhone = "9765432109",
                billingAddress = "44 Panchavati Main Road, Nashik",
                shippingAddress = "44 Panchavati Main Road, Nashik",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 23_898_30L,
                taxableSubtotalPaise = 23_898_30L,
                cgstTotalPaise = 2_150_85L,
                sgstTotalPaise = 2_150_85L,
                totalTaxPaise = 4_301_70L,
                grandTotalPaise = inv3Total,
                paidAmountPaise = 0L,
                balanceAmountPaise = inv3Total,
                totalCostPaise = inv3Cost,
                grossProfitPaise = 1_798_30L,
                status = "Unpaid",
                paymentTerms = "15 Days Credit",
                notes = "LED & Scanner wholesale lot",
                termsText = "Standard B2B warranty applies.",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(inv3Total)),
                warehouseId = mainWhId,
                warehouseName = "Main Godown",
                createdAt = now - 5 * dayMs,
                updatedAt = now
            ),
            // Overdue Tax Invoice #4 (Kaveri Supermart - 22 days ago, due 7 days ago)
            TxnEntity(
                id = inv4Id,
                companyId = companyId,
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "${invPrefix}0004",
                txnDate = now - 22 * dayMs,
                dueDate = now - 7 * dayMs,
                partyId = kaveriId,
                partyName = "Kaveri Supermart",
                partyGstin = "27AADCK9012C1Z9",
                partyPhone = "9811223344",
                billingAddress = "Plot 9, Sitabuldi Commercial Complex, Nagpur",
                shippingAddress = "Plot 9, Sitabuldi Commercial Complex, Nagpur",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 18_000_00L,
                taxableSubtotalPaise = 18_000_00L,
                cgstTotalPaise = 450_00L,
                sgstTotalPaise = 450_00L,
                totalTaxPaise = 900_00L,
                grandTotalPaise = inv4Total,
                paidAmountPaise = 0L,
                balanceAmountPaise = inv4Total,
                totalCostPaise = inv4Cost,
                grossProfitPaise = 3_200_00L,
                status = "Overdue",
                paymentTerms = "15 Days Credit",
                notes = "Follow up for NEFT settlement",
                termsText = "Subject to Pune jurisdiction.",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(inv4Total)),
                warehouseId = mainWhId,
                warehouseName = "Main Godown",
                createdAt = now - 22 * dayMs,
                updatedAt = now
            ),
            // Quotation #1 (Converted to Order)
            TxnEntity(
                id = est1Id,
                companyId = companyId,
                docType = SalesDocTypes.ESTIMATE,
                docNumber = "EST/26-27/0001",
                txnDate = now - 6 * dayMs,
                dueDate = now + 7 * dayMs,
                partyId = mehtaId,
                partyName = "Mehta Kirana & Traders",
                partyGstin = "27AAPFM3456D1Z9",
                partyPhone = "9876501234",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 28_500_00L,
                taxableSubtotalPaise = 28_500_00L,
                cgstTotalPaise = 712_50L,
                sgstTotalPaise = 712_50L,
                totalTaxPaise = 1_425_00L,
                grandTotalPaise = inv1Total,
                paidAmountPaise = 0L,
                balanceAmountPaise = inv1Total,
                totalCostPaise = inv1Cost,
                grossProfitPaise = 4_500_00L,
                status = "Converted",
                notes = "Converted to SO/26-27/0001",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(inv1Total)),
                createdAt = now - 6 * dayMs,
                updatedAt = now
            ),
            // Quotation #2 (Open Estimate for Kaveri Supermart)
            TxnEntity(
                id = est2Id,
                companyId = companyId,
                docType = SalesDocTypes.ESTIMATE,
                docNumber = "EST/26-27/0002",
                txnDate = now - 1 * dayMs,
                dueDate = now + 14 * dayMs,
                partyId = kaveriId,
                partyName = "Kaveri Supermart",
                partyGstin = "27AADCK9012C1Z9",
                partyPhone = "9811223344",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 32_000_00L,
                taxableSubtotalPaise = 32_000_00L,
                cgstTotalPaise = 1_920_00L,
                sgstTotalPaise = 1_920_00L,
                totalTaxPaise = 3_840_00L,
                grandTotalPaise = 35_840_00L,
                paidAmountPaise = 0L,
                balanceAmountPaise = 35_840_00L,
                totalCostPaise = 28_000_00L,
                grossProfitPaise = 4_000_00L,
                status = "Unpaid",
                notes = "Diwali festive ghee bulk quotation",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(35_840_00L)),
                createdAt = now - 1 * dayMs,
                updatedAt = now
            ),
            // Sale Order #1
            TxnEntity(
                id = so1Id,
                companyId = companyId,
                docType = SalesDocTypes.SALE_ORDER,
                docNumber = "SO/26-27/0001",
                txnDate = now - 4 * dayMs,
                dueDate = now + 7 * dayMs,
                partyId = mehtaId,
                partyName = "Mehta Kirana & Traders",
                partyGstin = "27AAPFM3456D1Z9",
                partyPhone = "9876501234",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 28_500_00L,
                taxableSubtotalPaise = 28_500_00L,
                cgstTotalPaise = 712_50L,
                sgstTotalPaise = 712_50L,
                totalTaxPaise = 1_425_00L,
                grandTotalPaise = inv1Total,
                paidAmountPaise = 0L,
                balanceAmountPaise = inv1Total,
                totalCostPaise = inv1Cost,
                grossProfitPaise = 4_500_00L,
                status = "Converted",
                notes = "Converted from EST/26-27/0001",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(inv1Total)),
                createdAt = now - 4 * dayMs,
                updatedAt = now
            ),
            // Delivery Challan #1
            TxnEntity(
                id = dc1Id,
                companyId = companyId,
                docType = SalesDocTypes.DELIVERY_CHALLAN,
                docNumber = "DC/26-27/0001",
                txnDate = now - 3 * dayMs,
                dueDate = now - 3 * dayMs,
                partyId = mehtaId,
                partyName = "Mehta Kirana & Traders",
                partyGstin = "27AAPFM3456D1Z9",
                partyPhone = "9876501234",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 28_500_00L,
                taxableSubtotalPaise = 28_500_00L,
                cgstTotalPaise = 712_50L,
                sgstTotalPaise = 712_50L,
                totalTaxPaise = 1_425_00L,
                grandTotalPaise = inv1Total,
                paidAmountPaise = 0L,
                balanceAmountPaise = inv1Total,
                totalCostPaise = inv1Cost,
                grossProfitPaise = 4_500_00L,
                status = "Paid",
                notes = "Dispatched from Main Godown",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(inv1Total)),
                createdAt = now - 3 * dayMs,
                updatedAt = now
            ),
            // Sale Return / Credit Note #1
            TxnEntity(
                id = cn1Id,
                companyId = companyId,
                docType = SalesDocTypes.CREDIT_NOTE,
                docNumber = "CN/26-27/0001",
                txnDate = now - 1 * dayMs,
                dueDate = now - 1 * dayMs,
                partyId = patelId,
                partyName = "Patel Hardware Mart",
                partyGstin = "27AAJFP4321F1Z8",
                partyPhone = "9765432109",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE",
                classification = "B2B",
                grossSubtotalPaise = 2_033_90L,
                taxableSubtotalPaise = 2_033_90L,
                cgstTotalPaise = 183_05L,
                sgstTotalPaise = 183_05L,
                totalTaxPaise = 366_10L,
                grandTotalPaise = 2_400_00L,
                paidAmountPaise = 2_400_00L,
                balanceAmountPaise = 0L,
                totalCostPaise = 1_500_00L,
                grossProfitPaise = -533_90L,
                status = "Paid",
                notes = "Return of 2 transit-damaged LED units",
                amountInWords = IndianNumberToWords.toCurrencyWords(Money(2_400_00L)),
                createdAt = now - 1 * dayMs,
                updatedAt = now
            )
        )
        seededTxns.forEach { dao.upsertTxn(it) }

        // Seed TxnLines
        val seededLines = listOf(
            TxnLineEntity(
                id = "${inv1Id}_line_1",
                companyId = companyId,
                txnId = inv1Id,
                lineIndex = 0,
                itemId = itemRiceId,
                itemName = "India Gate Classic Basmati Rice (25kg Bag)",
                itemCode = "SKU-RICE-25",
                hsnSacCode = "1006",
                batchId = "${companyId}_batch_rice_1",
                batchNumber = "IG-26A",
                qty = 10L,
                freeQty = 1L,
                unit = "BAG",
                unitPricePaise = 2_850_00L,
                purchaseCostPaise = 2_400_00L,
                taxRateBps = 500,
                taxablePaise = 28_500_00L,
                cgstPaise = 712_50L,
                sgstPaise = 712_50L,
                igstPaise = 0L,
                cessPaise = 0L,
                lineTotalPaise = 29_925_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${inv2Id}_line_1",
                companyId = companyId,
                txnId = inv2Id,
                lineIndex = 0,
                itemId = itemGheeId,
                itemName = "Amul Pure Cow Ghee 1L Tin",
                itemCode = "SKU-GHEE-1L",
                hsnSacCode = "0405",
                batchId = "${companyId}_batch_ghee_exp",
                batchNumber = "AML-EXP01",
                qty = 66L,
                freeQty = 2L,
                unit = "PCS",
                unitPricePaise = 648_48L,
                purchaseCostPaise = 560_00L,
                taxInclusive = true,
                taxRateBps = 1200,
                taxablePaise = 38_214_28L,
                cgstPaise = 2_292_86L,
                sgstPaise = 2_292_86L,
                lineTotalPaise = 42_800_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${inv3Id}_line_1",
                companyId = companyId,
                txnId = inv3Id,
                lineIndex = 0,
                itemId = itemScannerId,
                itemName = "TVS Posiflex 2D Wireless Barcode Scanner",
                itemCode = "SKU-SCAN-2D",
                hsnSacCode = "8471",
                qty = 6L,
                freeQty = 0L,
                unit = "PCS",
                unitPricePaise = 3_983_05L,
                purchaseCostPaise = 3_150_00L,
                taxRateBps = 1800,
                taxablePaise = 23_898_30L,
                cgstPaise = 2_150_85L,
                sgstPaise = 2_150_85L,
                lineTotalPaise = 28_200_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${inv4Id}_line_1",
                companyId = companyId,
                txnId = inv4Id,
                lineIndex = 0,
                itemId = itemOilId,
                itemName = "Fortune Sunlite Refined Sunflower Oil 15L Jar",
                itemCode = "SKU-OIL-15L",
                hsnSacCode = "1512",
                qty = 8L,
                freeQty = 0L,
                unit = "PCS",
                unitPricePaise = 2_250_00L,
                purchaseCostPaise = 1_850_00L,
                taxRateBps = 500,
                taxablePaise = 18_000_00L,
                cgstPaise = 450_00L,
                sgstPaise = 450_00L,
                lineTotalPaise = 18_900_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${est1Id}_line_1",
                companyId = companyId,
                txnId = est1Id,
                lineIndex = 0,
                itemId = itemRiceId,
                itemName = "India Gate Classic Basmati Rice (25kg Bag)",
                itemCode = "SKU-RICE-25",
                hsnSacCode = "1006",
                qty = 10L,
                unit = "BAG",
                unitPricePaise = 2_850_00L,
                purchaseCostPaise = 2_400_00L,
                taxRateBps = 500,
                taxablePaise = 28_500_00L,
                cgstPaise = 712_50L,
                sgstPaise = 712_50L,
                lineTotalPaise = 29_925_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${est2Id}_line_1",
                companyId = companyId,
                txnId = est2Id,
                lineIndex = 0,
                itemId = itemGheeId,
                itemName = "Amul Pure Cow Ghee 1L Tin",
                itemCode = "SKU-GHEE-1L",
                hsnSacCode = "0405",
                qty = 50L,
                unit = "PCS",
                unitPricePaise = 640_00L,
                purchaseCostPaise = 560_00L,
                taxRateBps = 1200,
                taxablePaise = 32_000_00L,
                cgstPaise = 1_920_00L,
                sgstPaise = 1_920_00L,
                lineTotalPaise = 35_840_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${so1Id}_line_1",
                companyId = companyId,
                txnId = so1Id,
                lineIndex = 0,
                itemId = itemRiceId,
                itemName = "India Gate Classic Basmati Rice (25kg Bag)",
                itemCode = "SKU-RICE-25",
                hsnSacCode = "1006",
                qty = 10L,
                unit = "BAG",
                unitPricePaise = 2_850_00L,
                purchaseCostPaise = 2_400_00L,
                taxRateBps = 500,
                taxablePaise = 28_500_00L,
                cgstPaise = 712_50L,
                sgstPaise = 712_50L,
                lineTotalPaise = 29_925_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${dc1Id}_line_1",
                companyId = companyId,
                txnId = dc1Id,
                lineIndex = 0,
                itemId = itemRiceId,
                itemName = "India Gate Classic Basmati Rice (25kg Bag)",
                itemCode = "SKU-RICE-25",
                hsnSacCode = "1006",
                qty = 10L,
                unit = "BAG",
                unitPricePaise = 2_850_00L,
                purchaseCostPaise = 2_400_00L,
                taxRateBps = 500,
                taxablePaise = 28_500_00L,
                cgstPaise = 712_50L,
                sgstPaise = 712_50L,
                lineTotalPaise = 29_925_00L,
                createdAt = now,
                updatedAt = now
            ),
            TxnLineEntity(
                id = "${cn1Id}_line_1",
                companyId = companyId,
                txnId = cn1Id,
                lineIndex = 0,
                itemId = itemBulbId,
                itemName = "Philips 9W B22 Cool Day Light LED Bulb",
                itemCode = "SKU-LED-9W",
                hsnSacCode = "8539",
                qty = 24L,
                unit = "PCS",
                unitPricePaise = 84_75L,
                purchaseCostPaise = 62_50L,
                taxRateBps = 1800,
                taxablePaise = 2_033_90L,
                cgstPaise = 183_05L,
                sgstPaise = 183_05L,
                lineTotalPaise = 2_400_00L,
                createdAt = now,
                updatedAt = now
            )
        )
        dao.upsertTxnLines(seededLines)

        // Seed HSN Tax Summary Lines
        val seededTaxLines = listOf(
            TxnTaxLineEntity("${inv1Id}_tax_1", companyId, inv1Id, "1006", "Basmati Rice", "BAG", 10L, 28_500_00L, 500, 712_50L, 712_50L, 0L, 0L, 1_425_00L, now, now),
            TxnTaxLineEntity("${inv2Id}_tax_1", companyId, inv2Id, "0405", "Cow Ghee", "PCS", 66L, 38_214_28L, 1200, 2_292_86L, 2_292_86L, 0L, 0L, 4_585_72L, now, now),
            TxnTaxLineEntity("${inv3Id}_tax_1", companyId, inv3Id, "8471", "Barcode Scanners", "PCS", 6L, 23_898_30L, 1800, 2_150_85L, 2_150_85L, 0L, 0L, 4_301_70L, now, now),
            TxnTaxLineEntity("${inv4Id}_tax_1", companyId, inv4Id, "1512", "Refined Sunflower Oil", "PCS", 8L, 18_000_00L, 500, 450_00L, 450_00L, 0L, 0L, 900_00L, now, now),
            TxnTaxLineEntity("${cn1Id}_tax_1", companyId, cn1Id, "8539", "LED Bulbs (Credit Note)", "PCS", 24L, 2_033_90L, 1800, 183_05L, 183_05L, 0L, 0L, 366_10L, now, now)
        )
        dao.upsertTxnTaxLines(seededTaxLines)

        // Seed Conversion Links (Quotation -> Order -> Challan -> Invoice, and Invoice -> Credit Note)
        val seededLinks = listOf(
            TxnLinkEntity("${companyId}_link_1", companyId, est1Id, "ESTIMATE", "EST/26-27/0001", so1Id, "SALE_ORDER", "SO/26-27/0001", "QUOTATION_TO_ORDER", now - 4 * dayMs),
            TxnLinkEntity("${companyId}_link_2", companyId, so1Id, "SALE_ORDER", "SO/26-27/0001", dc1Id, "DELIVERY_CHALLAN", "DC/26-27/0001", "ORDER_TO_CHALLAN", now - 3 * dayMs),
            TxnLinkEntity("${companyId}_link_3", companyId, dc1Id, "DELIVERY_CHALLAN", "DC/26-27/0001", inv1Id, "TAX_INVOICE", "${invPrefix}0001", "CHALLAN_TO_INVOICE", now - 2 * 3600_000L),
            TxnLinkEntity("${companyId}_link_4", companyId, inv3Id, "TAX_INVOICE", "${invPrefix}0003", cn1Id, "CREDIT_NOTE", "CN/26-27/0001", "INVOICE_TO_RETURN", now - 1 * dayMs)
        )
        seededLinks.forEach { dao.insertTxnLink(it) }

        // Seed Payments & Bill-to-Bill Allocations
        val pay1Id = "${companyId}_pay_1"
        val pay2Id = "${companyId}_pay_2"
        val seededPayments = listOf(
            PaymentEntity(
                id = pay1Id,
                companyId = companyId,
                paymentNumber = "RCPT/26-27/0001",
                paymentType = "PAYMENT_IN",
                paymentDate = now - 2 * 3600_000L,
                partyId = mehtaId,
                partyName = "Mehta Kirana & Traders",
                totalAmountPaise = inv1Total,
                discountPaise = 0L,
                unallocatedAdvancePaise = 0L,
                primaryMode = "UPI",
                modesSplitJson = "UPI:${inv1Total / 2}|CASH:${inv1Total - inv1Total / 2}",
                referenceNo = "UPI-6328910421",
                status = "Paid",
                notes = "Split UPI + Cash settlement against ${invPrefix}0001",
                createdAt = now - 2 * 3600_000L,
                updatedAt = now
            ),
            PaymentEntity(
                id = pay2Id,
                companyId = companyId,
                paymentNumber = "RCPT/26-27/0002",
                paymentType = "PAYMENT_IN",
                paymentDate = now - 1 * dayMs,
                partyId = balajiId,
                partyName = "Shree Balaji Distributors",
                totalAmountPaise = 20_000_00L,
                discountPaise = 0L,
                unallocatedAdvancePaise = 0L,
                primaryMode = "CHEQUE",
                modesSplitJson = "CHEQUE:2000000",
                referenceNo = "CHQ-448912",
                chequeId = "${companyId}_chq_1",
                status = "Paid",
                notes = "Part payment cheque against ${invPrefix}0002",
                createdAt = now - 1 * dayMs,
                updatedAt = now
            )
        )
        seededPayments.forEach { dao.upsertPayment(it) }

        val seededAllocations = listOf(
            PaymentAllocationEntity("${pay1Id}_alloc_1", companyId, pay1Id, inv1Id, "${invPrefix}0001", inv1Total, 0L, now, now),
            PaymentAllocationEntity("${pay2Id}_alloc_1", companyId, pay2Id, inv2Id, "${invPrefix}0002", 20_000_00L, 0L, now, now)
        )
        dao.insertPaymentAllocations(seededAllocations)

        // Seed Cheques (including 1 due tomorrow for Dashboard "Cheques Due" alert)
        val seededCheques = listOf(
            ChequeEntity(
                id = "${companyId}_chq_1",
                companyId = companyId,
                paymentId = pay2Id,
                partyId = balajiId,
                partyName = "Shree Balaji Distributors",
                chequeType = "RECEIVABLE",
                chequeNumber = "448912",
                bankName = "HDFC Bank, Bhiwandi Branch",
                ifscCode = "HDFC0001204",
                chequeDate = now - 1 * dayMs,
                dueDate = now + 1 * dayMs, // Due Tomorrow
                amountPaise = 20_000_00L,
                status = "IN_HAND",
                createdAt = now - 1 * dayMs,
                updatedAt = now
            ),
            ChequeEntity(
                id = "${companyId}_chq_2",
                companyId = companyId,
                paymentId = "",
                partyId = patelId,
                partyName = "Patel Hardware Mart",
                chequeType = "RECEIVABLE",
                chequeNumber = "781029",
                bankName = "State Bank of India, Nashik",
                ifscCode = "SBIN0000438",
                chequeDate = now - 4 * dayMs,
                dueDate = now,
                amountPaise = 15_000_00L,
                status = "DEPOSITED",
                depositedDate = now - 1 * dayMs,
                createdAt = now - 4 * dayMs,
                updatedAt = now
            )
        )
        seededCheques.forEach { dao.upsertCheque(it) }

        // Seed Recurring Invoice Templates
        val seededRecurring = listOf(
            RecurringTemplateEntity(
                id = "${companyId}_rec_1",
                companyId = companyId,
                templateTitle = "Monthly POS & Weighing Scale AMC",
                docType = SalesDocTypes.TAX_INVOICE,
                partyId = kaveriId,
                partyName = "Kaveri Supermart",
                partyGstin = "27AADCK9012C1Z9",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                frequency = "MONTHLY",
                intervalDays = 30,
                nextRunDate = now + 3 * dayMs,
                lastGeneratedTxnId = inv4Id,
                defaultItemId = itemAmcId,
                defaultItemName = "Annual POS & Weighing Scale Calibration AMC",
                defaultHsnCode = "9987",
                defaultQty = 1L,
                defaultUnit = "PCS",
                defaultRatePaise = 3_500_00L,
                defaultTaxRateBps = 1800,
                estimatedGrandTotalPaise = 4_130_00L,
                autoNotify = true,
                isActive = true,
                notes = "Auto-generates on 1st of every month",
                createdAt = now - 15 * dayMs,
                updatedAt = now
            ),
            RecurringTemplateEntity(
                id = "${companyId}_rec_2",
                companyId = companyId,
                templateTitle = "Fortnightly Basmati Wholesale Lot",
                docType = SalesDocTypes.TAX_INVOICE,
                partyId = mehtaId,
                partyName = "Mehta Kirana & Traders",
                partyGstin = "27AAPFM3456D1Z9",
                placeOfSupplyStateCode = "27",
                placeOfSupplyStateName = "Maharashtra",
                frequency = "WEEKLY",
                intervalDays = 14,
                nextRunDate = now + 5 * dayMs,
                lastGeneratedTxnId = inv1Id,
                defaultItemId = itemRiceId,
                defaultItemName = "India Gate Classic Basmati Rice (25kg Bag)",
                defaultHsnCode = "1006",
                defaultQty = 10L,
                defaultUnit = "BAG",
                defaultRatePaise = 2_850_00L,
                defaultTaxRateBps = 500,
                estimatedGrandTotalPaise = 29_925_00L,
                autoNotify = true,
                isActive = true,
                notes = "Standing wholesale standing order",
                createdAt = now - 10 * dayMs,
                updatedAt = now
            )
        )
        seededRecurring.forEach { dao.upsertRecurringTemplate(it) }

        // Ensure SALE_INVOICE number series is advanced past the 4 seeded invoices
        val fyCode = if (_appPrefs.value.fyStartMonth == 4) "FY 2026-27" else "CY 2026"
        coreDao.upsertSingleNumberSeries(
            NumberSeriesEntity(
                id = "${companyId}_SALE_INVOICE",
                companyId = companyId,
                docType = "SALE_INVOICE",
                prefix = invPrefix,
                fyCode = fyCode,
                nextNumber = 5L,
                paddingDigits = 4,
                createdAt = now,
                updatedAt = now
            )
        )
    }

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

    suspend fun ensureStep5ACashBankSeeded(companyId: String) {
        val dao = step5ADao ?: return
        if (companyId.isBlank()) return
        val existingBanks = dao.getBankAccountsNow(companyId)
        if (existingBanks.isNotEmpty()) return

        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val company = coreDao.getCompaniesNow().firstOrNull { it.id == companyId }

        val primaryBankId = "${companyId}_bank_hdfc"
        val secondaryBankId = "${companyId}_bank_icici"

        val primaryAccount = BankAccountEntity(
            id = primaryBankId,
            companyId = companyId,
            accountName = company?.bankName?.ifBlank { "HDFC Current A/C" } ?: "HDFC Current A/C",
            bankName = company?.bankName?.ifBlank { "HDFC Bank" } ?: "HDFC Bank",
            accountNumber = company?.bankAccountNo?.ifBlank { "50200044104821" } ?: "50200044104821",
            ifscCode = company?.bankIfsc?.ifBlank { "HDFC0001204" } ?: "HDFC0001204",
            openingBalancePaise = 1_45_000_00L,
            openingDate = now - 15 * dayMs,
            upiId = company?.upiId?.ifBlank { "vanijya.traders@hdfcbank" } ?: "vanijya.traders@hdfcbank",
            isDefault = true,
            isActive = true,
            notes = "Primary business operating account",
            createdAt = now - 15 * dayMs,
            updatedAt = now
        )
        val secondaryAccount = BankAccountEntity(
            id = secondaryBankId,
            companyId = companyId,
            accountName = "ICICI UPI Collections",
            bankName = "ICICI Bank",
            accountNumber = "00040511889104",
            ifscCode = "ICIC0000004",
            openingBalancePaise = 65_000_00L,
            openingDate = now - 15 * dayMs,
            upiId = "vanijya.upi@icici",
            isDefault = false,
            isActive = true,
            notes = "QR & UPI merchant settlements",
            createdAt = now - 15 * dayMs,
            updatedAt = now
        )
        dao.upsertBankAccount(primaryAccount)
        dao.upsertBankAccount(secondaryAccount)

        val existingCash = dao.getCashEntriesChronologicalNow(companyId)
        if (existingCash.isEmpty()) {
            dao.upsertCashEntry(
                CashEntryEntity(
                    id = "${companyId}_cash_open",
                    companyId = companyId,
                    entryNumber = "CSH-OPEN",
                    entryDate = now - 7 * dayMs,
                    direction = com.example.core.model.CashBankConstants.DIR_IN,
                    entryType = com.example.core.model.CashBankConstants.TYPE_MANUAL,
                    amountPaise = 85_000_00L,
                    category = "Capital Introduced",
                    sourceType = com.example.core.model.CashBankConstants.SOURCE_MANUAL,
                    referenceNo = "OPEN-BAL",
                    note = "Opening Cash-in-Hand float",
                    createdAt = now - 7 * dayMs,
                    updatedAt = now
                )
            )
            dao.upsertCashEntry(
                CashEntryEntity(
                    id = "${companyId}_cash_sale_seed_1",
                    companyId = companyId,
                    entryNumber = "RCPT/26-27/0001",
                    entryDate = now - 2 * 3600_000L,
                    direction = com.example.core.model.CashBankConstants.DIR_IN,
                    entryType = com.example.core.model.CashBankConstants.TYPE_PAYMENT_IN,
                    amountPaise = 14_962_50L,
                    category = "Customer Receipt",
                    partyId = "${companyId}_party_mehta",
                    partyName = "Mehta Kirana & Traders",
                    sourceType = com.example.core.model.CashBankConstants.SOURCE_PAYMENT,
                    sourceId = "${companyId}_pay_1",
                    sourceNumber = "RCPT/26-27/0001",
                    referenceNo = "RCPT/26-27/0001",
                    note = "Cash portion of split receipt against INV/26-27/0001",
                    createdAt = now - 2 * 3600_000L,
                    updatedAt = now
                )
            )
            dao.upsertCashEntry(
                CashEntryEntity(
                    id = "${companyId}_cash_out_seed_1",
                    companyId = companyId,
                    entryNumber = "CSH-0002",
                    entryDate = now - 1 * 3600_000L,
                    direction = com.example.core.model.CashBankConstants.DIR_OUT,
                    entryType = com.example.core.model.CashBankConstants.TYPE_MANUAL,
                    amountPaise = 1_850_00L,
                    category = "Shop Expenses",
                    sourceType = com.example.core.model.CashBankConstants.SOURCE_MANUAL,
                    referenceNo = "PETTY-01",
                    note = "Local tempo loading & tea expenses",
                    createdAt = now - 1 * 3600_000L,
                    updatedAt = now
                )
            )
        }

        val existingBankEntries = dao.getBankEntriesChronologicalNow(companyId)
        if (existingBankEntries.isEmpty()) {
            dao.upsertBankEntry(
                BankEntryEntity(
                    id = "${companyId}_bank_seed_1",
                    companyId = companyId,
                    bankAccountId = primaryBankId,
                    bankAccountName = primaryAccount.accountName,
                    entryNumber = "RCPT/26-27/0001",
                    entryDate = now - 2 * 3600_000L,
                    direction = com.example.core.model.CashBankConstants.DIR_DEPOSIT,
                    entryType = com.example.core.model.CashBankConstants.TYPE_PAYMENT_IN,
                    paymentMode = "UPI",
                    amountPaise = 14_962_50L,
                    category = "Customer Receipt",
                    partyId = "${companyId}_party_mehta",
                    partyName = "Mehta Kirana & Traders",
                    sourceType = com.example.core.model.CashBankConstants.SOURCE_PAYMENT,
                    sourceId = "${companyId}_pay_1",
                    sourceNumber = "RCPT/26-27/0001",
                    referenceNo = "UPI-6328910421",
                    note = "UPI portion of split receipt against INV/26-27/0001",
                    reconciliationStatus = com.example.core.model.CashBankConstants.RECON_CLEARED,
                    statementDate = now - 2 * 3600_000L,
                    createdAt = now - 2 * 3600_000L,
                    updatedAt = now
                )
            )
            dao.upsertBankEntry(
                BankEntryEntity(
                    id = "${companyId}_bank_seed_2",
                    companyId = companyId,
                    bankAccountId = secondaryBankId,
                    bankAccountName = secondaryAccount.accountName,
                    entryNumber = "BNK-0002",
                    entryDate = now - 1 * dayMs,
                    direction = com.example.core.model.CashBankConstants.DIR_DEPOSIT,
                    entryType = com.example.core.model.CashBankConstants.TYPE_DEPOSIT,
                    paymentMode = "UPI",
                    amountPaise = 24_500_00L,
                    category = "Sales Settlement",
                    partyName = "Counter UPI Batch",
                    sourceType = com.example.core.model.CashBankConstants.SOURCE_MANUAL,
                    referenceNo = "UTR99812031",
                    note = "Daily QR merchant settlement batch",
                    reconciliationStatus = com.example.core.model.CashBankConstants.RECON_UNCLEARED,
                    createdAt = now - 1 * dayMs,
                    updatedAt = now
                )
            )
        }
    }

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
        val supplierState = activeCompany?.stateCode?.ifBlank { "27" } ?: "27"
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
        val resolvedStateCode = detectedState?.code ?: setting.stateCode.ifBlank { "27" }
        val resolvedStateName = detectedState?.name
            ?: com.example.core.model.Validators.indianStateMap[resolvedStateCode]
            ?: setting.stateName.ifBlank { "Maharashtra" }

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
        prefs.edit().clear().commit()
        runCatching { context.vanijyaDataStore.edit { it.clear() } }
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

    suspend fun loadSampleBusiness(): Pair<Boolean, String> {
        val db = database ?: return false to "Database handle unavailable."
        val seeded = runCatching { SampleBusinessSeeder.seedSampleBusiness(db) }.getOrNull()
            ?: return false to "Failed to load sample business."
        switchCompany(seeded)
        return true to "Loaded and switched to ${seeded.businessName}."
    }

    suspend fun deleteSampleBusiness(): Pair<Boolean, String> {
        val db = database ?: return false to "Database handle unavailable."
        val wasActive = _appPrefs.value.activeCompanyId == SampleBusinessSeeder.SAMPLE_COMPANY_ID
        val ok = runCatching { SampleBusinessSeeder.deleteSampleBusiness(db) }.getOrDefault(false)
        if (!ok) return false to "Could not remove sample business."
        if (wasActive) {
            val fallback = coreDao.getCompaniesNow().firstOrNull {
                !it.isDeleted && it.id != SampleBusinessSeeder.SAMPLE_COMPANY_ID
            }
            if (fallback != null) {
                switchCompany(fallback)
            }
        }
        return true to "Sample business removed. Your real businesses are untouched."
    }
}

data class GlobalDbSearchHits(
    val parties: List<PartyEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val transactions: List<TxnEntity> = emptyList(),
    val employees: List<EmployeeEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList()
)

