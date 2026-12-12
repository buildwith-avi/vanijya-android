package com.example.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.AutoLockTimeout
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemUnitEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.TaxRateEntity
import com.example.core.database.ThemeMode
import com.example.core.database.UnitConversionEntity
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaEffectiveBottomPadding
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.AppRole
import com.example.core.model.ReconciliationReport
import com.example.core.model.SalesDocTypes
import com.example.core.model.StockCostingMethod
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Savings
import com.example.core.database.BudgetEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.HolidayEntity
import com.example.core.model.GstConstants
import com.example.core.model.Step7B2Constants
import com.example.core.model.TaxLawVersionResolver
import com.example.core.pdf.PdfPrintSettings
import com.example.feature.cash.BudgetsSubScreen
import com.example.feature.cash.ExpenseCategoriesSubScreen
import com.example.feature.gst.GstDetailsSubScreen
import com.example.feature.staff.HolidaysSubScreen
import com.example.feature.tax.Step7B2SettingsProps
import com.example.feature.tax.TaxDetailsSettingsScreen
import com.example.ui.theme.CoralError
import kotlinx.coroutines.delay

data class SettingsStep5BProps(
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val onSaveExpenseCategory: (ExpenseCategoryEntity) -> Unit = {},
    val onSaveBudget: (BudgetEntity) -> Unit = {},
    val onDeleteBudget: (String) -> Unit = {}
)

data class SettingsStep6AProps(
    val holidays: List<HolidayEntity> = emptyList(),
    val onSaveHoliday: (HolidayEntity) -> Unit = {},
    val onDeleteHoliday: (String) -> Unit = {},
    val onImportIndianHolidays: (Int) -> Unit = {}
)

data class SettingsStep6BProps(
    val payrollSettings: List<com.example.core.database.PayrollSettingEntity> = emptyList(),
    val onSavePayrollSetting: (com.example.core.database.PayrollSettingEntity, (com.example.core.database.PayrollSettingEntity) -> Unit) -> Unit = { s, cb -> cb(s) }
)

data class SettingsStep7A1Props(
    val gstSettings: List<GstSettingEntity> = emptyList(),
    val onSaveGstSetting: (GstSettingEntity, (GstSettingEntity) -> Unit) -> Unit = { s, cb -> cb(s) }
)

data class SettingsReconciliationProps(
    val report: ReconciliationReport? = null,
    val onRunCheck: () -> Unit = {},
    val onFixMismatches: (Set<String>?, Set<String>?, (Int, Int) -> Unit) -> Unit = { _, _, cb -> cb(0, 0) },
    val step5BProps: SettingsStep5BProps = SettingsStep5BProps(),
    val step6AProps: SettingsStep6AProps = SettingsStep6AProps(),
    val step6BProps: SettingsStep6BProps = SettingsStep6BProps(),
    val step7A1Props: SettingsStep7A1Props = SettingsStep7A1Props(),
    val step7B1Props: Step7B1SettingsProps = Step7B1SettingsProps(),
    val step7B2Props: Step7B2SettingsProps = Step7B2SettingsProps(),
    val step8AProps: SettingsBackupRestoreProps = SettingsBackupRestoreProps(),
    val step9BProps: SettingsStep9BProps = SettingsStep9BProps(),
    val firmManagementProps: FirmManagementProps = FirmManagementProps()
)

data class SettingsStep9BProps(
    val integrityReport: com.example.core.database.DataIntegrityReport? = null,
    val onRunDiagnostics: () -> Unit = {},
    val onRepairBalancesAndOrphans: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Checked") },
    val onRebuildSearchIndexes: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Rebuilt") },
    val onOptimizeDatabase: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Optimized") },
    val onLoadSampleBusiness: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Loaded") },
    val onDeleteSampleBusiness: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Removed") },
    val onNavigateToRoute: (String) -> Unit = {}
)

@Composable
fun SettingsScreen(
    prefs: AppPreferencesState,
    companies: List<CompanyEntity>,
    activeCompany: CompanyEntity?,
    users: List<AppUserEntity>,
    taxRates: List<TaxRateEntity>,
    rolePermissions: List<RolePermissionEntity>,
    onBack: () -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateReduceGlassEffects: (Boolean) -> Unit = {},
    onUpdateLanguage: (String) -> Unit,
    onSaveBusinessProfile: (CompanyEntity) -> Unit,
    onSaveInvoiceSettings: (String, Long, Int) -> Unit,
    onUpdateRoundingMode: (RoundingModeOption) -> Unit,
    onUpdateDecimals: (Int) -> Unit,
    onUpdateDateFormat: (String) -> Unit,
    onUpdateShowVanijyaPdfFooter: (Boolean) -> Unit = {},
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit = {},
    onUpdateStockCostingMethod: (StockCostingMethod) -> Unit = {},
    onChangePin: (String, String, (Boolean, String) -> Unit) -> Unit,
    onUpdateBiometricEnabled: (Boolean) -> Unit,
    onUpdateAutoLock: (AutoLockTimeout) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit = {},
    onCreatePinAndEnableAppLock: (String, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, cb -> cb(true, "App lock turned on") },
    onUpdateHideAmounts: (Boolean) -> Unit,
    onUpdateBlockScreenshots: (Boolean) -> Unit,
    onUpdateHideWidgetsOnLock: (Boolean) -> Unit = {},
    onUpdateNotificationPreferences: (com.example.core.notifications.NotificationPreferences) -> Unit = {},
    onAddLocalUser: (String, AppRole, String, (Boolean, String) -> Unit) -> Unit,
    onAddCustomRoleWithUser: (String, String, String, List<RolePermissionEntity>, (Boolean, String) -> Unit) -> Unit = { _, _, _, _, cb -> cb(false, "") },
    onUpdateRolePermission: (RolePermissionEntity) -> Unit,
    onUpdateTaxRate: (TaxRateEntity) -> Unit,
    onSwitchCompany: (CompanyEntity) -> Unit,
    onCreateAdditionalCompany: (String, String) -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit = { pin, cb -> cb(pin.length == 6) },
    onVerifyPinAndResetApp: (String, (Boolean) -> Unit) -> Unit,
    onBiometricResetApp: () -> Unit,
    reconciliationProps: SettingsReconciliationProps = SettingsReconciliationProps(),
    itemUnits: List<ItemUnitEntity> = emptyList(),
    unitConversions: List<UnitConversionEntity> = emptyList(),
    initialDestination: SettingsDestination? = null
) {
    var activeDestination by rememberSaveable { mutableStateOf(initialDestination) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var highlightedKey by remember { mutableStateOf<String?>(null) }

    // Remember scroll positions for every sub-screen and main list
    val mainListState = rememberLazyListState()
    val savedScrollPositions = remember { mutableMapOf<SettingsDestination, Pair<Int, Int>>() }
    val expandedSections = remember { mutableStateMapOf<String, Boolean>() }

    // Clear search highlight after ~3 seconds
    LaunchedEffect(highlightedKey) {
        if (highlightedKey != null) {
            delay(3000L)
            highlightedKey = null
        }
    }

    val navigateToDestination: (SettingsDestination, String?) -> Unit = { dest, highlight ->
        activeDestination = dest
        highlightedKey = highlight
    }

    val navigateBackFromSub: () -> Unit = {
        val parent = activeDestination?.parent
        activeDestination = parent
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 720.dp

        if (isTwoPane) {
            val detailDest = activeDestination ?: SettingsDestination.APPEARANCE
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                ) {
                    SettingsMainListPane(
                        prefs = prefs,
                        companies = companies,
                        activeCompany = activeCompany,
                        users = users,
                        taxRates = taxRates,
                        itemUnits = itemUnits,
                        reconciliationProps = reconciliationProps,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        selectedDestination = detailDest,
                        listState = mainListState,
                        onBack = onBack,
                        onOpenDestination = navigateToDestination
                    )
                }
                VerticalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                )
                Box(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                ) {
                    SettingsDetailRouter(
                        destination = detailDest,
                        showBackButton = detailDest.parent != null,
                        prefs = prefs,
                        companies = companies,
                        activeCompany = activeCompany,
                        users = users,
                        taxRates = taxRates,
                        rolePermissions = rolePermissions,
                        itemUnits = itemUnits,
                        unitConversions = unitConversions,
                        reconciliationProps = reconciliationProps,
                        highlightedKey = highlightedKey,
                        savedScrollPositions = savedScrollPositions,
                        expandedSections = expandedSections,
                        onBack = navigateBackFromSub,
                        onNavigate = { next -> navigateToDestination(next, null) },
                        onUpdateTheme = onUpdateTheme,
                        onUpdateReduceGlassEffects = onUpdateReduceGlassEffects,
                        onUpdateLanguage = onUpdateLanguage,
                        onSaveBusinessProfile = onSaveBusinessProfile,
                        onSaveInvoiceSettings = onSaveInvoiceSettings,
                        onUpdateRoundingMode = onUpdateRoundingMode,
                        onUpdateDecimals = onUpdateDecimals,
                        onUpdateDateFormat = onUpdateDateFormat,
                        onUpdateShowVanijyaPdfFooter = onUpdateShowVanijyaPdfFooter,
                        onUpdatePdfPrintSettings = onUpdatePdfPrintSettings,
                        onUpdateStockCostingMethod = onUpdateStockCostingMethod,
                        onChangePin = onChangePin,
                        onUpdateBiometricEnabled = onUpdateBiometricEnabled,
                        onUpdateAutoLock = onUpdateAutoLock,
                        onSetAppLockEnabled = onSetAppLockEnabled,
                        onCreatePinAndEnableAppLock = onCreatePinAndEnableAppLock,
                        onUpdateHideAmounts = onUpdateHideAmounts,
                        onUpdateBlockScreenshots = onUpdateBlockScreenshots,
                        onUpdateHideWidgetsOnLock = onUpdateHideWidgetsOnLock,
                        onUpdateNotificationPreferences = onUpdateNotificationPreferences,
                        onAddLocalUser = onAddLocalUser,
                        onAddCustomRoleWithUser = onAddCustomRoleWithUser,
                        onUpdateRolePermission = onUpdateRolePermission,
                        onUpdateTaxRate = onUpdateTaxRate,
                        onSwitchCompany = onSwitchCompany,
                        onCreateAdditionalCompany = onCreateAdditionalCompany,
                        onVerifyPin = onVerifyPin,
                        onVerifyPinAndResetApp = onVerifyPinAndResetApp,
                        onBiometricResetApp = onBiometricResetApp
                    )
                }
            }
        } else {
            val dest = activeDestination
            if (dest == null) {
                SettingsMainListPane(
                    prefs = prefs,
                    companies = companies,
                    activeCompany = activeCompany,
                    users = users,
                    taxRates = taxRates,
                    itemUnits = itemUnits,
                    reconciliationProps = reconciliationProps,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    selectedDestination = null,
                    listState = mainListState,
                    onBack = onBack,
                    onOpenDestination = navigateToDestination
                )
            } else {
                SettingsDetailRouter(
                    destination = dest,
                    showBackButton = true,
                    prefs = prefs,
                    companies = companies,
                    activeCompany = activeCompany,
                    users = users,
                    taxRates = taxRates,
                    rolePermissions = rolePermissions,
                    itemUnits = itemUnits,
                    unitConversions = unitConversions,
                    reconciliationProps = reconciliationProps,
                    highlightedKey = highlightedKey,
                    savedScrollPositions = savedScrollPositions,
                    expandedSections = expandedSections,
                    onBack = navigateBackFromSub,
                    onNavigate = { next -> navigateToDestination(next, null) },
                    onUpdateTheme = onUpdateTheme,
                    onUpdateReduceGlassEffects = onUpdateReduceGlassEffects,
                    onUpdateLanguage = onUpdateLanguage,
                    onSaveBusinessProfile = onSaveBusinessProfile,
                    onSaveInvoiceSettings = onSaveInvoiceSettings,
                    onUpdateRoundingMode = onUpdateRoundingMode,
                    onUpdateDecimals = onUpdateDecimals,
                    onUpdateDateFormat = onUpdateDateFormat,
                    onUpdateShowVanijyaPdfFooter = onUpdateShowVanijyaPdfFooter,
                    onUpdatePdfPrintSettings = onUpdatePdfPrintSettings,
                    onUpdateStockCostingMethod = onUpdateStockCostingMethod,
                    onChangePin = onChangePin,
                    onUpdateBiometricEnabled = onUpdateBiometricEnabled,
                    onUpdateAutoLock = onUpdateAutoLock,
                    onSetAppLockEnabled = onSetAppLockEnabled,
                    onCreatePinAndEnableAppLock = onCreatePinAndEnableAppLock,
                    onUpdateHideAmounts = onUpdateHideAmounts,
                    onUpdateBlockScreenshots = onUpdateBlockScreenshots,
                    onUpdateHideWidgetsOnLock = onUpdateHideWidgetsOnLock,
                    onUpdateNotificationPreferences = onUpdateNotificationPreferences,
                    onAddLocalUser = onAddLocalUser,
                    onAddCustomRoleWithUser = onAddCustomRoleWithUser,
                    onUpdateRolePermission = onUpdateRolePermission,
                    onUpdateTaxRate = onUpdateTaxRate,
                    onSwitchCompany = onSwitchCompany,
                    onCreateAdditionalCompany = onCreateAdditionalCompany,
                    onVerifyPin = onVerifyPin,
                    onVerifyPinAndResetApp = onVerifyPinAndResetApp,
                    onBiometricResetApp = onBiometricResetApp
                )
            }
        }
    }
}

@Composable
private fun SettingsMainListPane(
    prefs: AppPreferencesState,
    companies: List<CompanyEntity>,
    activeCompany: CompanyEntity?,
    users: List<AppUserEntity>,
    taxRates: List<TaxRateEntity>,
    itemUnits: List<ItemUnitEntity>,
    reconciliationProps: SettingsReconciliationProps,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedDestination: SettingsDestination?,
    listState: LazyListState,
    onBack: () -> Unit,
    onOpenDestination: (SettingsDestination, String?) -> Unit
) {
    val context = LocalContext.current
    val fieldColors = vanijyaTextFieldColors()
    val snackbar = rememberVanijyaSnackbarController()
    var showShareSheet by rememberSaveable { mutableStateOf(false) }

    val bottomClearance = vanijyaEffectiveBottomPadding(
        includeIme = false,
        extraBottom = 32.dp,
        minSystemInset = 16.dp
    )

    val printSettings = prefs.pdfPrintSettings.copy(showVanijyaFooter = prefs.showVanijyaPdfFooter)
    val invoiceTemplate = printSettings.templateFor(SalesDocTypes.TAX_INVOICE)
    val colorLabel = if (printSettings.blackAndWhitePrint) "B&W" else printSettings.accentColor.displayName
    val invoiceSummary = "Template: ${invoiceTemplate.displayName}, $colorLabel"
    val activeTaxCount = taxRates.count { it.isActive }
    val searchResults = remember(searchQuery) { SettingsSearchCatalog.search(searchQuery) }

    val reconciliationSummary = when (val rep = reconciliationProps.report) {
        null -> "Encrypted .vbk & self-check"
        else -> if (rep.isAllOk) "All ledgers OK • .vbk backup" else "${rep.totalMismatchCount} mismatch(es) found"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("settings_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 1. Shareable Company Card FIRST (above Search field)
            item {
                CompanyCard(
                    company = activeCompany,
                    compact = true,
                    showMadeWithVanijya = false,
                    onCardClick = { onOpenDestination(SettingsDestination.BUSINESS_PROFILE, null) },
                    onShareClick = { showShareSheet = true }
                )
            }

            // 2. Search Bar SECOND
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search settings (e.g. tax, colour, lock)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("settings_search_clear_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )
            }

            // 3. Search Results Mode vs Grouped Settings Rows
            if (searchQuery.isNotBlank()) {
                item {
                    SettingsGroupCard(sectionTitle = "Search Results (${searchResults.size})") {
                        if (searchResults.isEmpty()) {
                            SettingsRow(
                                title = "No matching settings",
                                summary = "Try keywords like tax, colour, prefix, backup or PIN",
                                showChevron = false
                            )
                        } else {
                            searchResults.forEachIndexed { idx, entry ->
                                SettingsRow(
                                    title = entry.title,
                                    summary = entry.breadcrumb,
                                    icon = entry.icon,
                                    testTag = "settings_search_result_${entry.id}",
                                    onClick = {
                                        onSearchQueryChange("")
                                        onOpenDestination(entry.destination, entry.highlightKey)
                                    }
                                )
                                if (idx < searchResults.lastIndex) SettingsRowDivider()
                            }
                        }
                    }
                }
            } else {

            // GROUP 1: GENERAL
            item {
                SettingsGroupCard(sectionTitle = "General") {
                    SettingsRow(
                        title = "Appearance",
                        summary = buildString {
                            append("Theme: ")
                            append(themeModeDisplayName(prefs.themeMode))
                            if (prefs.reduceGlassEffects) append(" • Reduced glass")
                        },
                        icon = Icons.Default.Palette,
                        highlighted = selectedDestination == SettingsDestination.APPEARANCE,
                        testTag = "settings_nav_appearance",
                        onClick = { onOpenDestination(SettingsDestination.APPEARANCE, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Language",
                        summary = appLanguageDisplayName(prefs.languageCode),
                        icon = Icons.Default.Language,
                        highlighted = selectedDestination == SettingsDestination.LANGUAGE,
                        testTag = "settings_nav_language",
                        onClick = { onOpenDestination(SettingsDestination.LANGUAGE, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Numbers and format",
                        summary = "${prefs.decimalPlaces} decimals • ${prefs.dateFormatPattern}",
                        icon = Icons.Default.Numbers,
                        highlighted = selectedDestination == SettingsDestination.NUMBERS_FORMAT,
                        testTag = "settings_nav_numbers_format",
                        onClick = { onOpenDestination(SettingsDestination.NUMBERS_FORMAT, null) }
                    )
                    SettingsRowDivider()
                    val notifPrefs = prefs.notificationPreferences
                    SettingsRow(
                        title = "Notifications",
                        summary = "${notifPrefs.enabledChannelCount()} of ${com.example.core.notifications.VanijyaNotificationChannel.entries.size} active" +
                            if (notifPrefs.quietHoursEnabled) " • Quiet ${notifPrefs.quietHoursLabel()}" else "",
                        icon = Icons.Default.Notifications,
                        highlighted = selectedDestination == SettingsDestination.NOTIFICATIONS,
                        testTag = "settings_nav_notifications",
                        onClick = { onOpenDestination(SettingsDestination.NOTIFICATIONS, null) }
                    )
                }
            }

            // GROUP 2: BUSINESS
            item {
                SettingsGroupCard(sectionTitle = "Business") {
                    SettingsRow(
                        title = "Business profile",
                        summary = activeCompany?.gstin?.takeIf { it.isNotBlank() }
                            ?: activeCompany?.stateName ?: "Trade name, GSTIN & address",
                        icon = Icons.Default.Business,
                        highlighted = selectedDestination == SettingsDestination.BUSINESS_PROFILE,
                        testTag = "settings_nav_business_profile",
                        onClick = { onOpenDestination(SettingsDestination.BUSINESS_PROFILE, null) }
                    )
                    SettingsRowDivider()
                    val activeGstSetting = remember(reconciliationProps.step7A1Props.gstSettings, activeCompany) {
                        GstConstants.effectiveSetting(
                            settings = reconciliationProps.step7A1Props.gstSettings,
                            asOfMs = System.currentTimeMillis(),
                            companyId = activeCompany?.id.orEmpty(),
                            company = activeCompany
                        )
                    }
                    SettingsRow(
                        title = "GST details",
                        summary = GstConstants.settingsSummaryLine(activeGstSetting),
                        icon = Icons.Default.Percent,
                        highlighted = selectedDestination == SettingsDestination.GST_DETAILS,
                        testTag = "settings_nav_gst_details",
                        onClick = { onOpenDestination(SettingsDestination.GST_DETAILS, null) }
                    )
                    SettingsRowDivider()
                    val activeTaxSummary = remember(reconciliationProps.step7B2Props.taxSettings, reconciliationProps.step7B2Props.fyStartMonth, activeCompany) {
                        val fyNow = TaxLawVersionResolver.fyCodeForDate(
                            System.currentTimeMillis(),
                            reconciliationProps.step7B2Props.fyStartMonth
                        )
                        val setting = reconciliationProps.step7B2Props.taxSettings.firstOrNull {
                            !it.isDeleted && it.fyCode == fyNow
                        } ?: reconciliationProps.step7B2Props.taxSettings.firstOrNull { !it.isDeleted }
                        val pan = setting?.pan?.takeIf { it.isNotBlank() }
                            ?: activeCompany?.pan?.takeIf { it.isNotBlank() }
                            ?: "Set PAN"
                        val regime = setting?.taxRegime ?: Step7B2Constants.REGIME_NEW
                        "$pan • $regime Regime • $fyNow"
                    }
                    SettingsRow(
                        title = "Tax details",
                        summary = activeTaxSummary,
                        icon = Icons.Default.FactCheck,
                        highlighted = selectedDestination == SettingsDestination.TAX_DETAILS,
                        testTag = "settings_nav_tax_details",
                        onClick = { onOpenDestination(SettingsDestination.TAX_DETAILS, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Firms",
                        summary = "${companies.size} firm${if (companies.size == 1) "" else "s"} • ${activeCompany?.businessName ?: "Default"}",
                        icon = Icons.Default.Storefront,
                        highlighted = selectedDestination == SettingsDestination.FIRMS,
                        testTag = "settings_nav_firms",
                        onClick = { onOpenDestination(SettingsDestination.FIRMS, null) }
                    )
                }
            }

            // GROUP 3: BILLING
            item {
                SettingsGroupCard(sectionTitle = "Billing") {
                    SettingsRow(
                        title = "Invoice and print",
                        summary = invoiceSummary,
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        highlighted = selectedDestination == SettingsDestination.INVOICE_PRINT_HUB ||
                            selectedDestination?.parent == SettingsDestination.INVOICE_PRINT_HUB,
                        testTag = "settings_nav_invoice_print",
                        onClick = { onOpenDestination(SettingsDestination.INVOICE_PRINT_HUB, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Tax rates",
                        summary = "$activeTaxCount active",
                        icon = Icons.Default.Percent,
                        highlighted = selectedDestination == SettingsDestination.TAX_RATES,
                        testTag = "settings_nav_tax_rates",
                        onClick = { onOpenDestination(SettingsDestination.TAX_RATES, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Payment modes and bank accounts",
                        summary = activeCompany?.upiId?.takeIf { it.isNotBlank() }
                            ?: activeCompany?.bankName?.takeIf { it.isNotBlank() }
                            ?: "UPI QR, Bank & Cash modes",
                        icon = Icons.Default.AccountBalance,
                        highlighted = selectedDestination == SettingsDestination.PAYMENT_MODES_BANK,
                        testTag = "settings_nav_payment_bank",
                        onClick = { onOpenDestination(SettingsDestination.PAYMENT_MODES_BANK, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Units",
                        summary = "${if (itemUnits.isNotEmpty()) itemUnits.size else 7} GST units",
                        icon = Icons.Default.Straighten,
                        highlighted = selectedDestination == SettingsDestination.UNITS,
                        testTag = "settings_nav_units",
                        onClick = { onOpenDestination(SettingsDestination.UNITS, null) }
                    )
                    SettingsRowDivider()
                    val catCount = reconciliationProps.step5BProps.expenseCategories.count { !it.isDeleted && it.isActive }
                    SettingsRow(
                        title = "Expense categories",
                        summary = "${if (catCount > 0) catCount else 16} active categories",
                        icon = Icons.Default.Category,
                        highlighted = selectedDestination == SettingsDestination.EXPENSE_CATEGORIES,
                        testTag = "settings_nav_expense_categories",
                        onClick = { onOpenDestination(SettingsDestination.EXPENSE_CATEGORIES, null) }
                    )
                    SettingsRowDivider()
                    val budgetCount = reconciliationProps.step5BProps.budgets.count { !it.isDeleted && it.isActive }
                    SettingsRow(
                        title = "Budgets",
                        summary = if (budgetCount > 0) "$budgetCount monthly limit${if (budgetCount == 1) "" else "s"}" else "Monthly spend alerts at 80% & 100%",
                        icon = Icons.Default.Savings,
                        highlighted = selectedDestination == SettingsDestination.BUDGETS,
                        testTag = "settings_nav_budgets",
                        onClick = { onOpenDestination(SettingsDestination.BUDGETS, null) }
                    )
                }
            }

            // GROUP 4: STOCK
            item {
                SettingsGroupCard(sectionTitle = "Stock") {
                    SettingsRow(
                        title = "Stock settings",
                        summary = "Alerts, batches & multi-godown ledger",
                        icon = Icons.Default.Inventory2,
                        highlighted = selectedDestination == SettingsDestination.STOCK_SETTINGS,
                        testTag = "settings_nav_stock_settings",
                        onClick = { onOpenDestination(SettingsDestination.STOCK_SETTINGS, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Costing method",
                        summary = prefs.stockCostingMethod.label,
                        icon = Icons.Default.Calculate,
                        highlighted = selectedDestination == SettingsDestination.COSTING_METHOD,
                        testTag = "settings_nav_costing_method",
                        onClick = { onOpenDestination(SettingsDestination.COSTING_METHOD, null) }
                    )
                }
            }

            // GROUP 5: STAFF
            item {
                SettingsGroupCard(sectionTitle = "Staff") {
                    SettingsRow(
                        title = "Roles and users",
                        summary = "${users.size} local user${if (users.size == 1) "" else "s"}",
                        icon = Icons.Default.AdminPanelSettings,
                        highlighted = selectedDestination == SettingsDestination.ROLES_USERS,
                        testTag = "settings_nav_roles_users",
                        onClick = { onOpenDestination(SettingsDestination.ROLES_USERS, null) }
                    )
                    SettingsRowDivider()
                    val activeHolidayCount = reconciliationProps.step6AProps.holidays.count { !it.isDeleted }
                    SettingsRow(
                        title = "Holidays",
                        summary = if (activeHolidayCount == 0) "Public & firm holiday calendar" else "$activeHolidayCount configured holiday${if (activeHolidayCount == 1) "" else "s"}",
                        icon = Icons.Default.CalendarMonth,
                        highlighted = selectedDestination == SettingsDestination.HOLIDAYS,
                        testTag = "settings_nav_holidays",
                        onClick = { onOpenDestination(SettingsDestination.HOLIDAYS, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Payroll settings",
                        summary = "Monthly cycle • PF, ESI & OT",
                        icon = Icons.Default.Badge,
                        highlighted = selectedDestination == SettingsDestination.PAYROLL_SETTINGS,
                        testTag = "settings_nav_payroll_settings",
                        onClick = { onOpenDestination(SettingsDestination.PAYROLL_SETTINGS, null) }
                    )
                }
            }

            // GROUP 6: SECURITY
            item {
                SettingsGroupCard(sectionTitle = "Security") {
                    SettingsRow(
                        title = "App lock",
                        summary = if (prefs.appLockEnabled) "On • Auto-lock: ${prefs.autoLockTimeout.label}" else "Off",
                        icon = Icons.Default.Lock,
                        highlighted = selectedDestination == SettingsDestination.APP_LOCK,
                        testTag = "settings_nav_app_lock",
                        onClick = { onOpenDestination(SettingsDestination.APP_LOCK, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Privacy",
                        summary = when {
                            prefs.hideAmounts && prefs.blockScreenshots -> "Amounts hidden • Screenshots blocked"
                            prefs.hideAmounts -> "Amounts hidden"
                            prefs.blockScreenshots -> "Screenshots blocked"
                            else -> "Standard display"
                        },
                        icon = Icons.Default.Security,
                        highlighted = selectedDestination == SettingsDestination.PRIVACY,
                        testTag = "settings_nav_privacy",
                        onClick = { onOpenDestination(SettingsDestination.PRIVACY, null) }
                    )
                }
            }

            // GROUP 7: DATA
            item {
                val obCount = reconciliationProps.step7B1Props.openingBalances.count { !it.isDeleted }
                val closedFyCount = reconciliationProps.step7B1Props.fyClosingSnapshots.count { !it.isDeleted }
                SettingsGroupCard(sectionTitle = "Data") {
                    SettingsRow(
                        title = "Opening balances",
                        summary = if (obCount > 0) "$obCount head${if (obCount == 1) "" else "s"} configured" else "Cash, bank, stock, parties, assets & capital",
                        icon = Icons.Default.AccountBalance,
                        highlighted = selectedDestination == SettingsDestination.OPENING_BALANCES,
                        testTag = "settings_nav_opening_balances",
                        onClick = { onOpenDestination(SettingsDestination.OPENING_BALANCES, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Close financial year",
                        summary = if (closedFyCount > 0) "$closedFyCount closed year${if (closedFyCount == 1) "" else "s"} • carry forward" else "Carry closing balances to next FY",
                        icon = Icons.Default.CalendarMonth,
                        highlighted = selectedDestination == SettingsDestination.CLOSE_FINANCIAL_YEAR,
                        testTag = "settings_nav_close_fy",
                        onClick = { onOpenDestination(SettingsDestination.CLOSE_FINANCIAL_YEAR, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Account head mappings",
                        summary = "Direct vs indirect expense & statement heads",
                        icon = Icons.Default.Category,
                        highlighted = selectedDestination == SettingsDestination.ACCOUNT_HEAD_MAPPINGS,
                        testTag = "settings_nav_account_heads",
                        onClick = { onOpenDestination(SettingsDestination.ACCOUNT_HEAD_MAPPINGS, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Backup and Restore",
                        summary = reconciliationProps.step8AProps.step8BProps.backupHealth.relativeLabel,
                        icon = Icons.Default.Backup,
                        highlighted = selectedDestination == SettingsDestination.BACKUP_RESTORE,
                        testTag = "settings_nav_backup_restore",
                        onClick = { onOpenDestination(SettingsDestination.BACKUP_RESTORE, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Data integrity and sample data",
                        summary = reconciliationProps.step9BProps.integrityReport?.let { rep ->
                            if (rep.isHealthy) "Healthy • SQLite & ledgers verified"
                            else "${rep.totalIssueCount} issue(s) detected • tap to inspect"
                        } ?: "Check database health, repair ledgers or try demo firm",
                        icon = Icons.Default.FactCheck,
                        highlighted = selectedDestination == SettingsDestination.DATA_INTEGRITY,
                        testTag = "settings_nav_data_integrity",
                        onClick = { onOpenDestination(SettingsDestination.DATA_INTEGRITY, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Reset app",
                        summary = "Factory wipe local data",
                        icon = Icons.Default.DeleteForever,
                        iconTint = CoralError,
                        highlighted = selectedDestination == SettingsDestination.RESET_APP,
                        testTag = "settings_nav_reset_app",
                        onClick = { onOpenDestination(SettingsDestination.RESET_APP, null) }
                    )
                }
            }

            // GROUP 8: ABOUT
            item {
                SettingsGroupCard(sectionTitle = "About") {
                    SettingsRow(
                        title = "Offline help centre",
                        summary = "${OfflineHelpCatalog.articles.size} searchable plain-language guides",
                        icon = Icons.Default.Info,
                        highlighted = selectedDestination == SettingsDestination.HELP_CENTRE,
                        testTag = "settings_nav_help_centre",
                        onClick = { onOpenDestination(SettingsDestination.HELP_CENTRE, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "Diagnostics",
                        summary = "On-device error log, storage & hardware status",
                        icon = Icons.Default.Info,
                        highlighted = selectedDestination == SettingsDestination.DIAGNOSTICS,
                        testTag = "settings_nav_diagnostics",
                        onClick = { onOpenDestination(SettingsDestination.DIAGNOSTICS, null) }
                    )
                    SettingsRowDivider()
                    SettingsRow(
                        title = "About Vanijya",
                        summary = "v${BuildConfig.VERSION_NAME} • Works fully offline",
                        icon = Icons.Default.Info,
                        highlighted = selectedDestination == SettingsDestination.ABOUT,
                        testTag = "settings_nav_about",
                        onClick = { onOpenDestination(SettingsDestination.ABOUT, null) }
                    )
                }
            }
        }
    }

        VanijyaSnackbarHost(
            hostState = snackbar.hostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showShareSheet) {
        val companyName = activeCompany?.businessName?.ifBlank { "Your Business" } ?: "Your Business"
        CompanyCardShareSheet(
            company = activeCompany,
            onDismiss = { showShareSheet = false },
            onShareAsImage = {
                runCatching {
                    val file = CompanyCardExporter.renderCompanyCardPng(
                        context = context,
                        company = activeCompany,
                        showMadeWithVanijya = prefs.showVanijyaPdfFooter
                    )
                    CompanyCardExporter.shareImage(context, file, companyName)
                }.onFailure {
                    snackbar.show("Could not share company card image", VanijyaSnackbarType.ERROR)
                }
            },
            onShareAsPdf = {
                runCatching {
                    val file = CompanyCardExporter.generateCompanyCardPdf(
                        context = context,
                        company = activeCompany,
                        showMadeWithVanijya = prefs.showVanijyaPdfFooter
                    )
                    CompanyCardExporter.sharePdf(context, file, companyName)
                }.onFailure {
                    snackbar.show("Could not share company card PDF", VanijyaSnackbarType.ERROR)
                }
            },
            onShareAsText = {
                val text = CompanyCardExporter.buildPlainText(activeCompany)
                runCatching {
                    CompanyCardExporter.shareText(context, text, companyName)
                }.onFailure {
                    snackbar.show("Could not open share menu", VanijyaSnackbarType.ERROR)
                }
            },
            onCopyDetails = {
                val text = CompanyCardExporter.buildPlainText(activeCompany)
                CompanyCardExporter.copyToClipboard(context, text)
                snackbar.show("Company details copied", VanijyaSnackbarType.SUCCESS)
            },
            onEditDetails = {
                onOpenDestination(SettingsDestination.BUSINESS_PROFILE, null)
            }
        )
    }
}

@Composable
private fun SettingsDetailRouter(
    destination: SettingsDestination,
    showBackButton: Boolean,
    prefs: AppPreferencesState,
    companies: List<CompanyEntity>,
    activeCompany: CompanyEntity?,
    users: List<AppUserEntity>,
    taxRates: List<TaxRateEntity>,
    rolePermissions: List<RolePermissionEntity>,
    itemUnits: List<ItemUnitEntity>,
    unitConversions: List<UnitConversionEntity>,
    reconciliationProps: SettingsReconciliationProps,
    highlightedKey: String?,
    savedScrollPositions: MutableMap<SettingsDestination, Pair<Int, Int>>,
    expandedSections: MutableMap<String, Boolean>,
    onBack: () -> Unit,
    onNavigate: (SettingsDestination) -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateReduceGlassEffects: (Boolean) -> Unit = {},
    onUpdateLanguage: (String) -> Unit,
    onSaveBusinessProfile: (CompanyEntity) -> Unit,
    onSaveInvoiceSettings: (String, Long, Int) -> Unit,
    onUpdateRoundingMode: (RoundingModeOption) -> Unit,
    onUpdateDecimals: (Int) -> Unit,
    onUpdateDateFormat: (String) -> Unit,
    onUpdateShowVanijyaPdfFooter: (Boolean) -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit,
    onUpdateStockCostingMethod: (StockCostingMethod) -> Unit,
    onChangePin: (String, String, (Boolean, String) -> Unit) -> Unit,
    onUpdateBiometricEnabled: (Boolean) -> Unit,
    onUpdateAutoLock: (AutoLockTimeout) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit = {},
    onCreatePinAndEnableAppLock: (String, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, cb -> cb(true, "App lock turned on") },
    onUpdateHideAmounts: (Boolean) -> Unit,
    onUpdateBlockScreenshots: (Boolean) -> Unit,
    onUpdateHideWidgetsOnLock: (Boolean) -> Unit = {},
    onUpdateNotificationPreferences: (com.example.core.notifications.NotificationPreferences) -> Unit = {},
    onAddLocalUser: (String, AppRole, String, (Boolean, String) -> Unit) -> Unit,
    onAddCustomRoleWithUser: (String, String, String, List<RolePermissionEntity>, (Boolean, String) -> Unit) -> Unit = { _, _, _, _, cb -> cb(false, "") },
    onUpdateRolePermission: (RolePermissionEntity) -> Unit,
    onUpdateTaxRate: (TaxRateEntity) -> Unit,
    onSwitchCompany: (CompanyEntity) -> Unit,
    onCreateAdditionalCompany: (String, String) -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onVerifyPinAndResetApp: (String, (Boolean) -> Unit) -> Unit,
    onBiometricResetApp: () -> Unit
) {
    key(destination) {
        val savedPos = savedScrollPositions[destination] ?: (0 to 0)
        val subListState = rememberLazyListState(
            initialFirstVisibleItemIndex = savedPos.first,
            initialFirstVisibleItemScrollOffset = savedPos.second
        )
        DisposableEffect(destination) {
            onDispose {
                savedScrollPositions[destination] =
                    subListState.firstVisibleItemIndex to subListState.firstVisibleItemScrollOffset
            }
        }

        when (destination) {
            SettingsDestination.APPEARANCE -> AppearanceSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateTheme = onUpdateTheme,
                onUpdateReduceGlassEffects = onUpdateReduceGlassEffects
            )

            SettingsDestination.LANGUAGE -> LanguageSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateLanguage = onUpdateLanguage
            )

            SettingsDestination.NUMBERS_FORMAT -> NumbersFormatSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateRoundingMode = onUpdateRoundingMode,
                onUpdateDecimals = onUpdateDecimals,
                onUpdateDateFormat = onUpdateDateFormat
            )

            SettingsDestination.NOTIFICATIONS -> NotificationsSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateNotificationPreferences = onUpdateNotificationPreferences
            )

            SettingsDestination.BUSINESS_PROFILE -> BusinessProfileSubScreen(
                activeCompany = activeCompany,
                showBackButton = showBackButton,
                listState = subListState,
                expandedSections = expandedSections,
                onBack = onBack,
                onSaveBusinessProfile = onSaveBusinessProfile
            )

            SettingsDestination.GST_DETAILS -> GstDetailsSubScreen(
                activeCompany = activeCompany,
                gstSettings = reconciliationProps.step7A1Props.gstSettings,
                onSaveSetting = reconciliationProps.step7A1Props.onSaveGstSetting,
                onBack = onBack,
                showBackButton = showBackButton,
                listState = subListState
            )

            SettingsDestination.TAX_DETAILS -> TaxDetailsSettingsScreen(
                props = reconciliationProps.step7B2Props.copy(
                    activeCompany = activeCompany ?: reconciliationProps.step7B2Props.activeCompany
                ),
                onBack = onBack
            )

            SettingsDestination.FIRMS -> FirmsSubScreen(
                companies = companies,
                activeCompany = activeCompany,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack,
                onSwitchCompany = onSwitchCompany,
                onCreateAdditionalCompany = onCreateAdditionalCompany,
                onRestoreNewBusinessFromBackup = reconciliationProps.step8AProps.onPickRestoreUriForNewBusiness,
                onEditFirm = { firm ->
                    if (firm.id != activeCompany?.id) onSwitchCompany(firm)
                    onNavigate(SettingsDestination.BUSINESS_PROFILE)
                },
                firmManagementProps = reconciliationProps.firmManagementProps.copy(
                    activeRole = prefs.activeUserRole,
                    biometricEnabled = prefs.biometricEnabled,
                    onVerifyPin = onVerifyPin
                )
            )

            SettingsDestination.INVOICE_PRINT_HUB -> InvoiceAndPrintHubSubScreen(
                prefs = prefs,
                activeCompany = activeCompany,
                taxRates = taxRates,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onNavigate = onNavigate,
                onUpdatePdfPrintSettings = onUpdatePdfPrintSettings
            )

            SettingsDestination.INVOICE_NUMBERING -> InvoiceNumberingSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                expandedSections = expandedSections,
                onBack = onBack,
                onSaveInvoiceSettings = onSaveInvoiceSettings
            )

            SettingsDestination.INVOICE_TEMPLATES_COLORS -> InvoiceTemplatesColorsSubScreen(
                prefs = prefs,
                activeCompany = activeCompany,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdatePdfPrintSettings = onUpdatePdfPrintSettings
            )

            SettingsDestination.INVOICE_COLUMNS -> InvoiceColumnsSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                expandedSections = expandedSections,
                onBack = onBack,
                onUpdatePdfPrintSettings = onUpdatePdfPrintSettings
            )

            SettingsDestination.INVOICE_TERMS_FOOTER -> InvoiceTermsFooterSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateShowVanijyaPdfFooter = onUpdateShowVanijyaPdfFooter,
                onUpdatePdfPrintSettings = onUpdatePdfPrintSettings
            )

            SettingsDestination.INVOICE_SIGNATURE_LOGO_QR -> InvoiceSignatureLogoQrSubScreen(
                prefs = prefs,
                activeCompany = activeCompany,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onSaveBusinessProfile = onSaveBusinessProfile,
                onUpdatePdfPrintSettings = onUpdatePdfPrintSettings
            )

            SettingsDestination.INVOICE_COPIES_PAPER -> InvoiceCopiesPaperSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdatePdfPrintSettings = onUpdatePdfPrintSettings
            )

            SettingsDestination.INVOICE_THERMAL_PRINTER -> ThermalPrinterSetupSubScreen(
                prefs = prefs,
                activeCompany = activeCompany,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack,
                onUpdatePdfPrintSettings = onUpdatePdfPrintSettings
            )

            SettingsDestination.TAX_RATES -> TaxRatesSubScreen(
                companyId = activeCompany?.id ?: "default_company",
                taxRates = taxRates,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateTaxRate = onUpdateTaxRate
            )

            SettingsDestination.PAYMENT_MODES_BANK -> PaymentModesBankSubScreen(
                activeCompany = activeCompany,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onSaveBusinessProfile = onSaveBusinessProfile
            )

            SettingsDestination.UNITS -> UnitsSubScreen(
                itemUnits = itemUnits,
                unitConversions = unitConversions,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack
            )

            SettingsDestination.EXPENSE_CATEGORIES -> ExpenseCategoriesSubScreen(
                companyId = activeCompany?.id ?: "default_company",
                categories = reconciliationProps.step5BProps.expenseCategories,
                onSaveCategory = reconciliationProps.step5BProps.onSaveExpenseCategory,
                onBack = onBack
            )

            SettingsDestination.BUDGETS -> BudgetsSubScreen(
                companyId = activeCompany?.id ?: "default_company",
                categories = reconciliationProps.step5BProps.expenseCategories,
                expenses = reconciliationProps.step5BProps.expenses,
                budgets = reconciliationProps.step5BProps.budgets,
                decimals = prefs.decimalPlaces,
                onSaveBudget = reconciliationProps.step5BProps.onSaveBudget,
                onDeleteBudget = reconciliationProps.step5BProps.onDeleteBudget,
                onBack = onBack
            )

            SettingsDestination.STOCK_SETTINGS -> StockSettingsSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack,
                onNavigateCosting = { onNavigate(SettingsDestination.COSTING_METHOD) }
            )

            SettingsDestination.COSTING_METHOD -> CostingMethodSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateStockCostingMethod = onUpdateStockCostingMethod
            )

            SettingsDestination.ROLES_USERS -> RolesUsersSubScreen(
                prefs = prefs,
                users = users,
                rolePermissions = rolePermissions,
                showBackButton = showBackButton,
                listState = subListState,
                expandedSections = expandedSections,
                onBack = onBack,
                onAddLocalUser = onAddLocalUser,
                onAddCustomRoleWithUser = onAddCustomRoleWithUser,
                onUpdateRolePermission = onUpdateRolePermission
            )

            SettingsDestination.HOLIDAYS -> HolidaysSubScreen(
                companyId = activeCompany?.id ?: "default_company",
                holidays = reconciliationProps.step6AProps.holidays,
                onBack = onBack,
                onSaveHoliday = reconciliationProps.step6AProps.onSaveHoliday,
                onDeleteHoliday = reconciliationProps.step6AProps.onDeleteHoliday,
                onImportIndianHolidays = reconciliationProps.step6AProps.onImportIndianHolidays
            )

            SettingsDestination.PAYROLL_SETTINGS -> com.example.feature.staff.PayrollSettingsEditorSubScreen(
                companyId = activeCompany?.id ?: "default_company",
                payrollSettings = reconciliationProps.step6BProps.payrollSettings,
                showBackButton = showBackButton,
                onBack = onBack,
                onSavePayrollSetting = reconciliationProps.step6BProps.onSavePayrollSetting
            )

            SettingsDestination.APP_LOCK -> AppLockSubScreen(
                prefs = prefs,
                hasStoredPin = users.any { !it.isDeleted && it.isActive && it.pinHash.isNotBlank() && it.pinSalt.isNotBlank() },
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onVerifyPin = onVerifyPin,
                onSetAppLockEnabled = onSetAppLockEnabled,
                onCreatePinAndEnableAppLock = onCreatePinAndEnableAppLock,
                onChangePin = onChangePin,
                onUpdateBiometricEnabled = onUpdateBiometricEnabled,
                onUpdateAutoLock = onUpdateAutoLock
            )

            SettingsDestination.PRIVACY -> PrivacySubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                onBack = onBack,
                onUpdateHideAmounts = onUpdateHideAmounts,
                onUpdateBlockScreenshots = onUpdateBlockScreenshots,
                onUpdateHideWidgetsOnLock = onUpdateHideWidgetsOnLock
            )

            SettingsDestination.OPENING_BALANCES -> OpeningBalancesWizardScreen(
                companyId = activeCompany?.id ?: "default_company",
                fyStartMonth = activeCompany?.fyStartMonth ?: prefs.fyStartMonth,
                decimals = prefs.decimalPlaces,
                hideAmounts = prefs.hideAmounts,
                props = reconciliationProps.step7B1Props,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack
            )

            SettingsDestination.CLOSE_FINANCIAL_YEAR -> CloseFinancialYearScreen(
                companyId = activeCompany?.id ?: "default_company",
                fyStartMonth = activeCompany?.fyStartMonth ?: prefs.fyStartMonth,
                stockCostingMethod = prefs.stockCostingMethod,
                decimals = prefs.decimalPlaces,
                hideAmounts = prefs.hideAmounts,
                props = reconciliationProps.step7B1Props,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack
            )

            SettingsDestination.ACCOUNT_HEAD_MAPPINGS -> AccountHeadMappingsScreen(
                companyId = activeCompany?.id ?: "default_company",
                props = reconciliationProps.step7B1Props,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack
            )

            SettingsDestination.BACKUP_RESTORE -> BackupRestoreSubScreen(
                prefs = prefs,
                activeCompany = activeCompany,
                reconciliationProps = reconciliationProps,
                showBackButton = showBackButton,
                listState = subListState,
                highlightedKey = highlightedKey,
                expandedSections = expandedSections,
                onBack = onBack,
                onVerifyPin = onVerifyPin
            )

            SettingsDestination.DATA_INTEGRITY -> DataIntegritySubScreen(
                companies = companies,
                activeCompanyId = activeCompany?.id ?: prefs.activeCompanyId,
                integrityReport = reconciliationProps.step9BProps.integrityReport,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack,
                onRunDiagnostics = reconciliationProps.step9BProps.onRunDiagnostics,
                onRepairBalancesAndOrphans = reconciliationProps.step9BProps.onRepairBalancesAndOrphans,
                onRebuildSearchIndexes = reconciliationProps.step9BProps.onRebuildSearchIndexes,
                onOptimizeDatabase = reconciliationProps.step9BProps.onOptimizeDatabase,
                onLoadSampleBusiness = reconciliationProps.step9BProps.onLoadSampleBusiness,
                onDeleteSampleBusiness = reconciliationProps.step9BProps.onDeleteSampleBusiness,
                onSwitchToSampleBusiness = {
                    companies.firstOrNull {
                        com.example.core.database.SampleBusinessSeeder.isSampleCompany(it.id)
                    }?.let { onSwitchCompany(it) }
                }
            )

            SettingsDestination.RESET_APP -> ResetAppSubScreen(
                prefs = prefs,
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack,
                onVerifyPinAndResetApp = onVerifyPinAndResetApp,
                onBiometricResetApp = onBiometricResetApp,
                onOpenBackupRestore = { onNavigate(SettingsDestination.BACKUP_RESTORE) }
            )

            SettingsDestination.HELP_CENTRE -> OfflineHelpCentreSubScreen(
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack,
                onNavigateToRoute = { route ->
                    when {
                        route == "settings_backup" -> onNavigate(SettingsDestination.BACKUP_RESTORE)
                        route.startsWith("settings_dest:") -> {
                            runCatching {
                                SettingsDestination.valueOf(route.removePrefix("settings_dest:"))
                            }.getOrNull()?.let { onNavigate(it) }
                        }
                        else -> reconciliationProps.step9BProps.onNavigateToRoute(route)
                    }
                }
            )

            SettingsDestination.DIAGNOSTICS -> DiagnosticsSubScreen(
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack
            )

            SettingsDestination.ABOUT -> AboutSubScreen(
                showBackButton = showBackButton,
                listState = subListState,
                onBack = onBack
            )
        }
    }
}
