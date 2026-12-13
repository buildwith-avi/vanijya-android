package com.example.core.navigation

import android.Manifest
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.core.backup.BackupHealthLevel
import com.example.core.backup.VbkRestoreMode
import com.example.core.model.StockAlertNotificationHelper
import com.example.core.model.StockAlertScheduler
import com.example.feature.settings.HowBackupWorksHelpCard
import com.example.feature.settings.SharedRestoreFlowModalHost
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.core.pdf.LocalPdfPreviewHost
import com.example.core.pdf.PdfPreviewOverlayHost
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.ZoomablePdfPreviewScreen
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.AuditLogEntity
import com.example.core.database.AutoLockTimeout
import com.example.core.database.CompanyEntity
import com.example.core.database.HsnMasterEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemBundleEntity
import com.example.core.database.ItemCategoryEntity
import com.example.core.database.ItemEntity
import com.example.core.database.ItemSerialEntity
import com.example.core.database.ItemUnitEntity
import com.example.core.database.ItemVariantEntity
import com.example.core.database.PartyAddressEntity
import com.example.core.database.PartyCustomFieldEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyGroupEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.ChequeEntity
import com.example.core.database.NumberSeriesEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PriceListEntity
import com.example.core.database.ProductionEntryEntity
import com.example.core.database.ProductionMaterialEntity
import com.example.core.database.RecurringTemplateEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.StockAdjustmentEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.StockTransferEntity
import com.example.core.database.TaxRateEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.database.UnitConversionEntity
import com.example.core.database.WarehouseEntity
import com.example.core.designsystem.FloatingGlassNavBar
import com.example.core.designsystem.LocalHasBottomNavBar
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.rememberReduceMotionEnabled
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaEffectiveBottomPadding
import com.example.core.designsystem.vanijyaHorizontalBarInsets
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassCardFlat
import com.example.core.designsystem.GlassNavDestination
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaVectorLogoMark
import com.example.core.designsystem.friendlyGstModeLabel
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.database.GlobalDbSearchHits
import com.example.core.database.RecentSearchEntity
import com.example.core.model.AppModule
import com.example.core.model.AppRole
import com.example.core.model.BudgetAlertEngine
import com.example.core.model.BudgetAlertLevel
import com.example.core.model.ItemImportPreviewRow
import com.example.core.model.LoanEmiCalculator
import com.example.core.model.LocalRolePermissions
import com.example.core.model.Money
import com.example.core.model.PartyImportPreviewRow
import com.example.core.model.PayrollEngine
import com.example.core.model.RolePermissionEvaluator
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step5BConstants
import com.example.core.model.StockCostingMethod
import com.example.core.model.StockLedgerCalculator
import com.example.core.notifications.NotificationPreferences
import com.example.core.notifications.VanijyaDeepLinks
import com.example.feature.search.GlobalSearchScreen
import com.example.feature.tools.BusinessToolsScreen
import com.example.feature.cash.CashBankDashboardSnapshot
import com.example.feature.cash.CashBankFoundationScreen
import com.example.feature.cash.CashBankScreenCallbacks
import com.example.feature.cash.CashBankScreenData
import com.example.feature.cash.CashBankShellProps
import com.example.feature.cash.CashBankTab
import com.example.feature.gst.GstHubProps
import com.example.feature.gst.GstHubScreen
import com.example.feature.home.HomeDashboardScreen
import com.example.feature.items.ItemsFoundationScreen
import com.example.feature.items.ItemsLaunchAction
import com.example.feature.items.ItemsScreenCallbacks
import com.example.feature.items.ItemsScreenData
import com.example.feature.items.ProductionAssemblyScreen
import com.example.feature.items.StockFilterState
import com.example.feature.parties.PartiesFoundationScreen
import com.example.feature.reports.ReportsFoundationScreen
import com.example.feature.reports.ReportsScreenCallbacks
import com.example.feature.reports.ReportsScreenData
import com.example.feature.sales.BillingLaunchAction
import com.example.feature.sales.SalesFoundationScreen
import com.example.feature.sales.SalesScreenCallbacks
import com.example.feature.sales.SalesScreenConfig
import com.example.feature.sales.SalesScreenData
import com.example.feature.settings.SettingsDestination
import com.example.feature.settings.SettingsReconciliationProps
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.SettingsStep5BProps
import com.example.feature.settings.SettingsStep6AProps
import com.example.core.model.AdvanceTaxEstimator
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.Step7B2Constants
import com.example.core.model.TaxLawVersionResolver
import com.example.feature.staff.StaffFoundationScreen
import com.example.feature.staff.StaffShellProps
import com.example.feature.tax.TaxHubProps
import com.example.feature.tax.TaxItrHubScreen
import com.example.ui.theme.AmberSale
import com.example.ui.theme.BrandOnDarkSurface
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.StatusGoldTextLight
import com.example.ui.theme.VioletPrimary

data class MoreMenuItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

data class Step9BShellProps(
    val recentSearches: List<RecentSearchEntity> = emptyList(),
    val onSearchGlobalDatabase: suspend (String) -> GlobalDbSearchHits = { GlobalDbSearchHits() },
    val onRecordRecentSearch: (String) -> Unit = {},
    val onClearRecentSearches: () -> Unit = {},
    val onUpdateHideWidgetsOnLock: (Boolean) -> Unit = {},
    val onUpdateNotificationPreferences: (NotificationPreferences) -> Unit = {},
    val onAddCustomRoleWithUser: (String, String, String, List<RolePermissionEntity>, (Boolean, String) -> Unit) -> Unit = { _, _, _, _, cb -> cb(true, "Saved") },
    val partyNotes: List<com.example.core.database.PartyNoteEntity> = emptyList(),
    val onAddPartyNote: (String, String, String, Long?) -> Unit = { _, _, _, _ -> },
    val onTogglePartyNoteCompleted: (String, Boolean) -> Unit = { _, _ -> },
    val onDeletePartyNote: (String) -> Unit = {},
    val dataIntegrityReport: com.example.core.database.DataIntegrityReport? = null,
    val onRunDataIntegrityDiagnostics: () -> Unit = {},
    val onRepairBalancesAndOrphans: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Checked") },
    val onRebuildSearchIndexes: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Rebuilt") },
    val onOptimizeDatabase: ((Boolean, String) -> Unit) -> Unit = { cb -> cb(true, "Optimized") },
    val onDismissGettingStarted: () -> Unit = {}
)

private fun NavGraphBuilder.composableRoute(
    route: String,
    content: @Composable () -> Unit
) {
    composable(route = route) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VanijyaMainShell(
    prefs: AppPreferencesState,
    companies: List<CompanyEntity>,
    activeCompany: CompanyEntity?,
    users: List<AppUserEntity>,
    taxRates: List<TaxRateEntity>,
    rolePermissions: List<RolePermissionEntity>,
    hsnMasterList: List<HsnMasterEntity>,
    recentAuditLogs: List<AuditLogEntity>,
    onToggleHideAmounts: () -> Unit,
    onLockNow: () -> Unit,
    onSwitchCompany: (CompanyEntity) -> Unit,
    onCreateAdditionalCompany: (String, String) -> Unit,
    onSwitchUserByPin: (String, (Boolean, String) -> Unit) -> Unit,
    onSaveBusinessProfile: (CompanyEntity) -> Unit,
    onSaveInvoiceSettings: (String, Long, Int) -> Unit,
    onUpdateRoundingMode: (RoundingModeOption) -> Unit,
    onUpdateDecimals: (Int) -> Unit,
    onUpdateDateFormat: (String) -> Unit,
    onUpdateShowVanijyaPdfFooter: (Boolean) -> Unit = {},
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit = {},
    onUpdateStockCostingMethod: (StockCostingMethod) -> Unit = {},
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateReduceGlassEffects: (Boolean) -> Unit = {},
    onUpdateLanguage: (String) -> Unit,
    onUpdateAutoLock: (AutoLockTimeout) -> Unit,
    onSetAppLockEnabled: (Boolean) -> Unit = {},
    onCreatePinAndEnableAppLock: (String, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, cb -> cb(true, "App lock turned on") },
    onDismissAppLockTip: () -> Unit = {},
    onUpdateHideAmounts: (Boolean) -> Unit,
    onUpdateBlockScreenshots: (Boolean) -> Unit,
    onUpdateBiometricEnabled: (Boolean) -> Unit,
    onChangePin: (String, String, (Boolean, String) -> Unit) -> Unit,
    onAddLocalUser: (String, AppRole, String, (Boolean, String) -> Unit) -> Unit,
    onUpdateTaxRate: (TaxRateEntity) -> Unit,
    onUpdateRolePermission: (RolePermissionEntity) -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit = { pin, cb -> cb(pin.length == 6) },
    onVerifyPinAndResetApp: (String, (Boolean) -> Unit) -> Unit,
    onBiometricResetApp: () -> Unit,
    parties: List<PartyEntity> = emptyList(),
    partyAddresses: List<PartyAddressEntity> = emptyList(),
    partyGroups: List<PartyGroupEntity> = emptyList(),
    partyCustomFields: List<PartyCustomFieldEntity> = emptyList(),
    partyLedgerEntries: List<PartyLedgerEntryEntity> = emptyList(),
    items: List<ItemEntity> = emptyList(),
    itemCategories: List<ItemCategoryEntity> = emptyList(),
    itemUnits: List<ItemUnitEntity> = emptyList(),
    unitConversions: List<UnitConversionEntity> = emptyList(),
    itemBatches: List<ItemBatchEntity> = emptyList(),
    itemSerials: List<ItemSerialEntity> = emptyList(),
    itemVariants: List<ItemVariantEntity> = emptyList(),
    warehouses: List<WarehouseEntity> = emptyList(),
    stockLedger: List<StockLedgerEntity> = emptyList(),
    itemBundles: List<ItemBundleEntity> = emptyList(),
    priceLists: List<PriceListEntity> = emptyList(),
    onSaveParty: (PartyEntity, List<PartyAddressEntity>, List<PartyCustomFieldEntity>) -> Unit = { _, _, _ -> },
    onRecordPartyLedgerMovement: (PartyLedgerEntryEntity) -> Unit = {},
    onDeleteParties: (List<String>) -> Unit = {},
    onBulkImportParties: (List<PartyImportPreviewRow>, (Int) -> Unit) -> Unit = { _, cb -> cb(0) },
    onSaveItem: (ItemEntity, ItemBatchEntity?, List<ItemVariantEntity>, List<ItemSerialEntity>, List<ItemBundleEntity>) -> Unit = { _, _, _, _, _ -> },
    onRecordStockAdjustment: (StockAdjustmentEntity) -> Unit = {},
    onRecordStockTransfer: (StockTransferEntity) -> Unit = {},
    onBulkUpdateItemPricesAndTax: (List<String>, Int, Int?, (Int) -> Unit) -> Unit = { _, _, _, cb -> cb(0) },
    onBulkImportItems: (List<ItemImportPreviewRow>, (Int) -> Unit) -> Unit = { _, cb -> cb(0) },
    onSaveItemCategory: (String, String) -> Unit = { _, _ -> },
    onSaveWarehouse: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    numberSeries: List<NumberSeriesEntity> = emptyList(),
    transactions: List<TxnEntity> = emptyList(),
    txnLines: List<TxnLineEntity> = emptyList(),
    txnCharges: List<TxnChargeEntity> = emptyList(),
    txnTaxLines: List<TxnTaxLineEntity> = emptyList(),
    txnLinks: List<TxnLinkEntity> = emptyList(),
    payments: List<PaymentEntity> = emptyList(),
    paymentAllocations: List<PaymentAllocationEntity> = emptyList(),
    cheques: List<ChequeEntity> = emptyList(),
    recurringTemplates: List<RecurringTemplateEntity> = emptyList(),
    onSaveOrUpdateDocument: (
        TxnEntity,
        List<TxnLineEntity>,
        List<TxnChargeEntity>,
        List<TxnTaxLineEntity>,
        String?,
        String?,
        Long,
        String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onCancelDocument: (String, String) -> Unit = { _, _ -> },
    onConvertDocument: (String, String) -> Unit = { _, _ -> },
    onRecordPayment: (PaymentEntity, List<PaymentAllocationEntity>, ChequeEntity?) -> Unit = { _, _, _ -> },
    onUpdateChequeStatus: (String, String, Long, String) -> Unit = { _, _, _, _ -> },
    onSaveRecurringTemplate: (RecurringTemplateEntity) -> Unit = {},
    onRunRecurringNow: (String) -> Unit = {},
    stockCostLayers: List<StockCostLayerEntity> = emptyList(),
    productionEntries: List<ProductionEntryEntity> = emptyList(),
    productionMaterials: List<ProductionMaterialEntity> = emptyList(),
    onRecordProductionEntry: (ProductionEntryEntity, List<ProductionMaterialEntity>) -> Unit = { _, _ -> },
    reconciliationProps: SettingsReconciliationProps = SettingsReconciliationProps(),
    cashBankProps: CashBankShellProps = CashBankShellProps(),
    staffProps: StaffShellProps = StaffShellProps(),
    gstProps: GstHubProps = GstHubProps(),
    taxProps: TaxHubProps = TaxHubProps(),
    initialAlertRoute: String? = null,
    onConsumeInitialAlertRoute: () -> Unit = {},
    step9BProps: Step9BShellProps = Step9BShellProps()
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: "home"
    val view = LocalView.current
    val glass = LocalVanijyaGlass.current
    val activeRolePerms = remember(prefs.activeUserRoleName, prefs.activeUserName, rolePermissions) {
        RolePermissionEvaluator.evaluate(
            activeRoleName = prefs.activeUserRoleName,
            activeUserName = prefs.activeUserName,
            persistedPermissions = rolePermissions
        )
    }
    var dismissedAlertIds by rememberSaveable { mutableStateOf(emptyList<String>()) }

    // Shared Top-Bar Sheets & Dialogs across all 5 main tabs
    var showNotificationsSheet by rememberSaveable { mutableStateOf(false) }
    var showProfileAvatarSheet by rememberSaveable { mutableStateOf(false) }
    var showSwitchFirmSheet by rememberSaveable { mutableStateOf(false) }
    var showAddBusinessDialog by rememberSaveable { mutableStateOf(false) }
    var showSwitchUserPinDialog by rememberSaveable { mutableStateOf(false) }
    var showHelpSheet by rememberSaveable { mutableStateOf(false) }
    var showAboutSheet by rememberSaveable { mutableStateOf(false) }

    // Full-screen editor visibility flags (hide bottom bar & tablet rail when any of the 4 full-screen editors is open)
    var isBillingBuilderOpen by rememberSaveable { mutableStateOf(false) }
    var isPartyFormOpen by rememberSaveable { mutableStateOf(false) }
    var isItemFormOpen by rememberSaveable { mutableStateOf(false) }
    var isPayrollRunOpen by rememberSaveable { mutableStateOf(false) }
    val isAnyFullScreenEditorOpen = isBillingBuilderOpen || isPartyFormOpen || isItemFormOpen || isPayrollRunOpen

    // Per-tab reselect counters (tapping active tab scrolls to top & resets deep sub-screens)
    var homeReselectTrigger by rememberSaveable { mutableIntStateOf(0) }
    var billingReselectTrigger by rememberSaveable { mutableIntStateOf(0) }
    var partiesReselectTrigger by rememberSaveable { mutableIntStateOf(0) }
    var staffReselectTrigger by rememberSaveable { mutableIntStateOf(0) }
    var stockReselectTrigger by rememberSaveable { mutableIntStateOf(0) }

    // Pending launch actions when navigating via quick-action shortcuts
    var pendingBillingSegment by rememberSaveable { mutableIntStateOf(0) }
    var pendingBillingActionName by rememberSaveable { mutableStateOf(BillingLaunchAction.NONE.name) }
    var pendingAddParty by rememberSaveable { mutableStateOf(false) }
    var pendingStockActionName by rememberSaveable { mutableStateOf(ItemsLaunchAction.NONE.name) }
    var pendingStaffSegment by rememberSaveable { mutableIntStateOf(0) }
    var pendingSettingsDestinationName by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingReportId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingTaxSubViewName by rememberSaveable { mutableStateOf<String?>(null) }

    // Hoisted in-memory Stock filters (remembered across tab switches, reset on app restart)
    var stockFilterState by remember { mutableStateOf(StockFilterState()) }

    val billingRoutes = remember {
        setOf(
            "billing",
            "sales",
            "purchases",
            "billing_new_sale",
            "billing_new_purchase",
            "billing_new_quotation",
            "billing_sale_order",
            "billing_purchase_order",
            "billing_challan",
            "billing_return",
            "billing_payment_in",
            "billing_payment_out",
            "billing_cheques",
            "billing_recurring"
        )
    }

    val stockRoutes = remember {
        setOf(
            "stock",
            "items",
            "items_add",
            "items_adjust",
            "items_scan",
            "import_export",
            "stock_low_stock",
            "stock_expiring",
            "stock_transfer"
        )
    }

    val overlayRoutes = remember {
        setOf(
            "reports", "settings", "more", "cash", "expenses", "expenses_new",
            "loans", "gst", "tax_itr", "backup", "daybook", "global_search", "tools",
            "barcode_labels", "digital_catalogue"
        )
    }

    val mainTabRoutes = remember {
        billingRoutes + stockRoutes + setOf("home", "parties", "parties_add", "staff", "payroll")
    }

    val pdfPreviewHost = remember { PdfPreviewOverlayHost() }

    val closeAllTopBarOverlays: () -> Unit = {
        showNotificationsSheet = false
        showProfileAvatarSheet = false
        showSwitchFirmSheet = false
        showAddBusinessDialog = false
        showSwitchUserPinDialog = false
        showHelpSheet = false
        showAboutSheet = false
    }

    val navigateToTab: (String) -> Unit = { target ->
        closeAllTopBarOverlays()
        val activeCanonicalTab = when (currentRoute) {
            "home", "dashboard" -> "home"
            in billingRoutes -> "billing"
            "parties", "parties_add" -> "parties"
            "staff", "payroll" -> "staff"
            in stockRoutes -> "stock"
            else -> currentRoute
        }

        if (target == "home") {
            // Tapping Dashboard from ANY screen (including deep screens in Billing, Parties, Staff, Stock,
            // Cash & Bank, GST, Tax, Reports, Settings, Backup, or PDF preview) ALWAYS returns to Dashboard root.
            pdfPreviewHost.clearAll()
            isBillingBuilderOpen = false
            isPartyFormOpen = false
            isItemFormOpen = false
            isPayrollRunOpen = false
            homeReselectTrigger++
            if (currentRoute != "home") {
                val poppedToHome = navController.popBackStack("home", inclusive = false)
                if (!poppedToHome) {
                    navController.navigate("home") {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = false
                    }
                }
            }
        } else if (target == activeCanonicalTab) {
            // Tapping the active tab again scrolls that tab to the top and closes any open sub-screen
            when (target) {
                "billing" -> billingReselectTrigger++
                "parties" -> partiesReselectTrigger++
                "staff" -> staffReselectTrigger++
                "stock" -> stockReselectTrigger++
            }
        } else {
            // If currently on an overlay route (like reports or settings), pop it before switching tabs
            // so the overlay is not trapped inside the home tab's saved state.
            if (currentRoute in overlayRoutes) {
                navController.popBackStack("home", inclusive = false)
            }
            navController.navigate(target) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val navigateToRoute: (String) -> Unit = { rawTarget ->
        closeAllTopBarOverlays()
        when (rawTarget) {
            "home", "dashboard" -> navigateToTab("home")
            "billing", "sales" -> {
                pendingBillingSegment = 0
                pendingBillingActionName = BillingLaunchAction.NONE.name
                navigateToTab("billing")
            }
            "purchases" -> {
                pendingBillingSegment = 1
                pendingBillingActionName = BillingLaunchAction.NONE.name
                navigateToTab("billing")
            }
            "billing_new_purchase" -> {
                pendingBillingSegment = 1
                pendingBillingActionName = BillingLaunchAction.NEW_PURCHASE.name
                navigateToTab("billing")
            }
            "billing_new_sale" -> {
                pendingBillingSegment = 0
                pendingBillingActionName = BillingLaunchAction.NEW_SALE.name
                navigateToTab("billing")
            }
            "billing_new_quotation" -> {
                pendingBillingSegment = 2
                pendingBillingActionName = BillingLaunchAction.NEW_QUOTATION.name
                navigateToTab("billing")
            }
            "billing_sale_order" -> {
                pendingBillingSegment = 3
                pendingBillingActionName = BillingLaunchAction.NEW_SALE_ORDER.name
                navigateToTab("billing")
            }
            "billing_purchase_order" -> {
                pendingBillingSegment = 3
                pendingBillingActionName = BillingLaunchAction.NEW_PURCHASE_ORDER.name
                navigateToTab("billing")
            }
            "billing_challan" -> {
                pendingBillingSegment = 4
                pendingBillingActionName = BillingLaunchAction.NEW_CHALLAN.name
                navigateToTab("billing")
            }
            "billing_return" -> {
                pendingBillingSegment = 5
                pendingBillingActionName = BillingLaunchAction.NEW_RETURN.name
                navigateToTab("billing")
            }
            "billing_payment_in" -> {
                pendingBillingSegment = 6
                pendingBillingActionName = BillingLaunchAction.NEW_PAYMENT_IN.name
                navigateToTab("billing")
            }
            "billing_payment_out" -> {
                pendingBillingSegment = 6
                pendingBillingActionName = BillingLaunchAction.NEW_PAYMENT_OUT.name
                navigateToTab("billing")
            }
            "billing_cheques" -> {
                pendingBillingSegment = 6
                pendingBillingActionName = BillingLaunchAction.OPEN_CHEQUES.name
                navigateToTab("billing")
            }
            "billing_recurring" -> {
                pendingBillingSegment = 0
                pendingBillingActionName = BillingLaunchAction.OPEN_RECURRING.name
                navigateToTab("billing")
            }
            "parties" -> {
                pendingAddParty = false
                navigateToTab("parties")
            }
            "parties_add" -> {
                pendingAddParty = true
                navigateToTab("parties")
            }
            "staff" -> {
                pendingStaffSegment = 0
                navigateToTab("staff")
            }
            "payroll" -> {
                pendingStaffSegment = 2
                navigateToTab("staff")
            }
            "staff_advances" -> {
                pendingStaffSegment = 3
                navigateToTab("staff")
            }
            "stock", "items" -> {
                pendingStockActionName = ItemsLaunchAction.NONE.name
                navigateToTab("stock")
            }
            "items_add" -> {
                pendingStockActionName = ItemsLaunchAction.ADD_ITEM.name
                navigateToTab("stock")
            }
            "items_adjust" -> {
                pendingStockActionName = ItemsLaunchAction.STOCK_ADJUSTMENT.name
                navigateToTab("stock")
            }
            "stock_transfer" -> {
                pendingStockActionName = ItemsLaunchAction.STOCK_TRANSFER.name
                navigateToTab("stock")
            }
            "stock_low_stock" -> {
                pendingStockActionName = ItemsLaunchAction.LOW_STOCK.name
                navigateToTab("stock")
            }
            "stock_expiring" -> {
                pendingStockActionName = ItemsLaunchAction.EXPIRING.name
                navigateToTab("stock")
            }
            "items_scan" -> {
                pendingStockActionName = ItemsLaunchAction.SCAN_BARCODE.name
                navigateToTab("stock")
            }
            "import_export" -> {
                pendingStockActionName = ItemsLaunchAction.IMPORT_EXPORT.name
                navigateToTab("stock")
            }
            "reports" -> {
                pendingReportId = null
                if ("reports" != currentRoute) {
                    navController.navigate("reports") {
                        launchSingleTop = true
                    }
                }
            }
            "tax_itr" -> {
                pendingTaxSubViewName = null
                if ("tax_itr" != currentRoute) {
                    navController.navigate("tax_itr") {
                        launchSingleTop = true
                    }
                }
            }
            "tax_ca_pack" -> {
                pendingTaxSubViewName = com.example.feature.tax.TaxSubView.FY_CHECKLIST.name
                if ("tax_itr" != currentRoute) {
                    navController.navigate("tax_itr") {
                        launchSingleTop = true
                    }
                }
            }
            "tax_itr_datasheet" -> {
                pendingTaxSubViewName = com.example.feature.tax.TaxSubView.ITR_DATA_SHEET.name
                if ("tax_itr" != currentRoute) {
                    navController.navigate("tax_itr") {
                        launchSingleTop = true
                    }
                }
            }
            "cash_bank" -> {
                if ("cash" != currentRoute) {
                    navController.navigate("cash") {
                        launchSingleTop = true
                    }
                }
            }
            VanijyaDeepLinks.BILLING_RECURRING -> {
                pendingBillingSegment = 0
                pendingBillingActionName = BillingLaunchAction.NONE.name
                navigateToTab("billing")
            }
            VanijyaDeepLinks.CASH_ADD_EXPENSE -> {
                if ("expenses_new" != currentRoute) {
                    navController.navigate("expenses_new") {
                        launchSingleTop = true
                    }
                }
            }
            VanijyaDeepLinks.CASH_LOANS -> {
                if ("loans" != currentRoute) {
                    navController.navigate("loans") {
                        launchSingleTop = true
                    }
                }
            }
            VanijyaDeepLinks.STAFF_MARK_ATTENDANCE -> {
                pendingStaffSegment = 1
                navigateToTab("staff")
            }
            VanijyaDeepLinks.STAFF_PAYROLL -> {
                pendingStaffSegment = 2
                navigateToTab("staff")
            }
            VanijyaDeepLinks.GST_CALENDAR -> {
                if ("gst" != currentRoute) {
                    navController.navigate("gst") {
                        launchSingleTop = true
                    }
                }
            }
            VanijyaDeepLinks.TAX_ADVANCE -> {
                pendingTaxSubViewName = null
                if ("tax_itr" != currentRoute) {
                    navController.navigate("tax_itr") {
                        launchSingleTop = true
                    }
                }
            }
            VanijyaDeepLinks.BACKUP_RESTORE -> {
                if ("backup" != currentRoute) {
                    navController.navigate("backup") {
                        launchSingleTop = true
                    }
                }
            }
            VanijyaDeepLinks.STOCK_SCAN_BARCODE -> {
                pendingStockActionName = ItemsLaunchAction.SCAN_BARCODE.name
                navigateToTab("stock")
            }
            VanijyaDeepLinks.GLOBAL_SEARCH -> {
                if ("global_search" != currentRoute) {
                    navController.navigate("global_search") {
                        launchSingleTop = true
                    }
                }
            }
            VanijyaDeepLinks.TOOLS -> {
                if ("tools" != currentRoute) {
                    navController.navigate("tools") {
                        launchSingleTop = true
                    }
                }
            }
            "settings_opening_balances" -> {
                pendingSettingsDestinationName = SettingsDestination.OPENING_BALANCES.name
                if ("settings" != currentRoute) {
                    navController.navigate("settings") {
                        launchSingleTop = true
                    }
                }
            }
            "settings_backup" -> {
                pendingSettingsDestinationName = SettingsDestination.BACKUP_RESTORE.name
                if ("settings" != currentRoute) {
                    navController.navigate("settings") {
                        launchSingleTop = true
                    }
                }
            }
            "settings_notifications" -> {
                pendingSettingsDestinationName = SettingsDestination.NOTIFICATIONS.name
                if ("settings" != currentRoute) {
                    navController.navigate("settings") {
                        launchSingleTop = true
                    }
                }
            }
            "settings_help_centre", "help_centre" -> {
                pendingSettingsDestinationName = SettingsDestination.HELP_CENTRE.name
                if ("settings" != currentRoute) {
                    navController.navigate("settings") {
                        launchSingleTop = true
                    }
                }
            }
            "settings_data_integrity" -> {
                pendingSettingsDestinationName = SettingsDestination.DATA_INTEGRITY.name
                if ("settings" != currentRoute) {
                    navController.navigate("settings") {
                        launchSingleTop = true
                    }
                }
            }
            "barcode_labels" -> {
                if ("barcode_labels" != currentRoute) {
                    navController.navigate("barcode_labels") {
                        launchSingleTop = true
                    }
                }
            }
            "digital_catalogue" -> {
                if ("digital_catalogue" != currentRoute) {
                    navController.navigate("digital_catalogue") {
                        launchSingleTop = true
                    }
                }
            }
            else -> {
                when {
                    rawTarget.startsWith("reports_open:") -> {
                        pendingReportId = rawTarget.removePrefix("reports_open:")
                        if ("reports" != currentRoute) {
                            navController.navigate("reports") {
                                launchSingleTop = true
                            }
                        }
                    }
                    rawTarget.startsWith("settings_dest:") -> {
                        pendingSettingsDestinationName = rawTarget.removePrefix("settings_dest:")
                        if ("settings" != currentRoute) {
                            navController.navigate("settings") {
                                launchSingleTop = true
                            }
                        }
                    }
                    rawTarget.startsWith("billing_txn:") -> {
                        val txnId = rawTarget.removePrefix("billing_txn:")
                        val targetTxn = transactions.firstOrNull { it.id == txnId }
                        pendingBillingSegment = when (targetTxn?.docType) {
                            SalesDocTypes.PURCHASE_BILL, SalesDocTypes.PURCHASE_ORDER -> 1
                            SalesDocTypes.ESTIMATE -> 2
                            SalesDocTypes.SALE_ORDER -> 3
                            SalesDocTypes.DELIVERY_CHALLAN -> 4
                            SalesDocTypes.CREDIT_NOTE, SalesDocTypes.DEBIT_NOTE -> 5
                            else -> 0
                        }
                        pendingBillingActionName = BillingLaunchAction.NONE.name
                        navigateToTab("billing")
                    }
                    rawTarget != currentRoute -> {
                        navController.navigate(rawTarget) {
                            launchSingleTop = true
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(initialAlertRoute, navBackStackEntry) {
        val alertRoute = initialAlertRoute?.takeIf { it.isNotBlank() }
        if (alertRoute != null && navBackStackEntry != null) {
            navigateToRoute(alertRoute)
            onConsumeInitialAlertRoute()
        }
    }

    val navigateBack: () -> Unit = {
        if (!navController.popBackStack()) {
            navController.navigate("home") {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    if (currentRoute != "home") {
        BackHandler {
            navigateBack()
        }
    }

    val dashboardLabel = stringResource(R.string.nav_dashboard)
    val billingLabel = stringResource(R.string.nav_billing)
    val partiesLabel = stringResource(R.string.nav_parties)
    val staffLabel = stringResource(R.string.nav_staff)
    val stockLabel = stringResource(R.string.nav_stock)

    // 5 Bottom Navigation Tabs: 1. Dashboard, 2. Billing, 3. Parties, 4. Staff, 5. Stock
    val navDestinations = remember(dashboardLabel, billingLabel, partiesLabel, staffLabel, stockLabel) {
        listOf(
            GlassNavDestination(
                route = "home",
                label = dashboardLabel,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "bottom_nav_home",
                matchRoutes = setOf("home", "dashboard")
            ),
            GlassNavDestination(
                route = "billing",
                label = billingLabel,
                selectedIcon = Icons.AutoMirrored.Filled.ReceiptLong,
                unselectedIcon = Icons.AutoMirrored.Outlined.ReceiptLong,
                testTag = "bottom_nav_billing",
                matchRoutes = billingRoutes
            ),
            GlassNavDestination(
                route = "parties",
                label = partiesLabel,
                selectedIcon = Icons.Filled.People,
                unselectedIcon = Icons.Outlined.People,
                testTag = "bottom_nav_parties",
                matchRoutes = setOf("parties", "parties_add")
            ),
            GlassNavDestination(
                route = "staff",
                label = staffLabel,
                selectedIcon = Icons.Filled.Badge,
                unselectedIcon = Icons.Outlined.Badge,
                testTag = "bottom_nav_staff",
                matchRoutes = setOf("staff", "payroll")
            ),
            GlassNavDestination(
                route = "stock",
                label = stockLabel,
                selectedIcon = Icons.Filled.Inventory2,
                unselectedIcon = Icons.Outlined.Inventory2,
                testTag = "bottom_nav_stock",
                matchRoutes = stockRoutes
            )
        )
    }

    val currentTopBarTitle = when (currentRoute) {
        "home", "dashboard" -> stringResource(R.string.nav_dashboard)
        in billingRoutes -> stringResource(R.string.nav_billing)
        "parties", "parties_add" -> stringResource(R.string.nav_parties)
        "staff", "payroll" -> stringResource(R.string.staff_title)
        in stockRoutes -> stringResource(R.string.nav_stock)
        "reports" -> stringResource(R.string.nav_reports)
        else -> stringResource(R.string.app_name)
    }

    val globalSnackbar = rememberVanijyaSnackbarController()

    CompositionLocalProvider(
        LocalPdfPreviewHost provides pdfPreviewHost,
        LocalVanijyaSnackbar provides globalSnackbar,
        LocalRolePermissions provides activeRolePerms
    ) {
        GlassBackgroundBox(
            modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isTabletOrExpanded = maxWidth >= 600.dp
                val density = LocalDensity.current
                val isImeVisible = WindowInsets.ime.getBottom(density) > 0
                // Show floating bottom bar + centre Search button ONLY on the 5 main tab screens,
                // hidden on Reports/GST/Tax/Settings/Tools/Search, full-screen editors, PDF preview, and when keyboard is open.
                val showFloatingBottomBar = !isTabletOrExpanded &&
                    !isAnyFullScreenEditorOpen &&
                    !isImeVisible &&
                    pdfPreviewHost.activeRequest == null &&
                    currentRoute in mainTabRoutes

                CompositionLocalProvider(LocalHasBottomNavBar provides showFloatingBottomBar) {
                    val rootTopInsets = WindowInsets.statusBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(rootTopInsets)
                            .consumeWindowInsets(rootTopInsets)
                    ) {
                    if (isTabletOrExpanded && !isAnyFullScreenEditorOpen) {
                        NavigationRail(
                            containerColor = glass.cardFillElevated,
                            windowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
                            modifier = Modifier
                                .fillMaxHeight()
                                .border(
                                    width = 1.dp,
                                    color = glass.borderGradientStart,
                                    shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
                                )
                                .testTag("tablet_navigation_rail")
                        ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        navDestinations.forEach { dest ->
                            val selected = currentRoute in dest.matchRoutes
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                    navigateToTab(dest.route)
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                alwaysShowLabel = true,
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Clean compact top bar across all 5 main tabs: logo + "Vanijya" + firm/role subtitle on left;
                        // ONLY 4 round 40dp glass icons (eye, settings gear, notification bell, avatar) with 6dp gaps on right.
                        if (currentRoute in mainTabRoutes && !isAnyFullScreenEditorOpen) {
                            val topBarSubtitle = if (currentRoute == "home") {
                                activeCompany?.businessName?.takeIf { it.isNotBlank() }
                                    ?: activeRolePerms.displayRoleLabel
                            } else {
                                activeRolePerms.displayRoleLabel
                            }
                            VanijyaMainTopBar(
                                subtitle = topBarSubtitle,
                                hideAmounts = prefs.hideAmounts,
                                activeUserName = prefs.activeUserName,
                                onToggleHideAmounts = onToggleHideAmounts,
                                onOpenSettings = {
                                    pendingSettingsDestinationName = null
                                    navigateToRoute("settings")
                                },
                                onOpenNotifications = { showNotificationsSheet = true },
                                onOpenAvatarSheet = { showProfileAvatarSheet = true }
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = "home",
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composableRoute("home") {
                                    HomeDashboardScreen(
                                        prefs = prefs,
                                        companies = companies,
                                        activeCompany = activeCompany,
                                        recentAuditLogs = recentAuditLogs,
                                        onToggleHideAmounts = onToggleHideAmounts,
                                        onLockNow = onLockNow,
                                        onDismissAppLockTip = onDismissAppLockTip,
                                        onSwitchCompany = onSwitchCompany,
                                        onCreateAdditionalCompany = onCreateAdditionalCompany,
                                        onSwitchUserByPin = onSwitchUserByPin,
                                        onNavigateToRoute = { navigateToRoute(it) },
                                        parties = parties,
                                        items = items,
                                        itemBatches = itemBatches,
                                        transactions = transactions,
                                        payments = payments,
                                        cheques = cheques,
                                        reselectTrigger = homeReselectTrigger,
                                        cashBankSnapshot = CashBankDashboardSnapshot(
                                            bankAccounts = cashBankProps.bankAccounts,
                                            cashEntries = cashBankProps.cashEntries,
                                            bankEntries = cashBankProps.bankEntries,
                                            expenses = cashBankProps.expenses,
                                            otherIncomes = cashBankProps.otherIncomes,
                                            budgets = cashBankProps.budgets,
                                            loans = cashBankProps.loans,
                                            loanSchedules = cashBankProps.loanSchedules,
                                            txnLines = txnLines
                                        ),
                                        staffData = staffProps.data,
                                        gstSettings = gstProps.data.gstSettings,
                                        gstDueDates = gstProps.data.gstDueDates,
                                        gstReturnSnapshots = gstProps.data.gstReturnSnapshots,
                                        advanceTaxDueAlert = remember(
                                            activeCompany,
                                            taxProps.data.taxSettings,
                                            taxProps.data.taxSlabs,
                                            taxProps.data.taxInstalmentDates,
                                            taxProps.data.lawSectionMaps,
                                            taxProps.data.advanceTaxPayments,
                                            taxProps.data.tdsEntries,
                                            taxProps.data.tcsEntries,
                                            taxProps.data.fixedAssets,
                                            taxProps.data.assetBlocks,
                                            transactions,
                                            cashBankProps.expenses,
                                            cashBankProps.otherIncomes,
                                            staffProps.data.payrollLines,
                                            cashBankProps.loanSchedules,
                                            reconciliationProps.step7B1Props.openingBalances
                                        ) {
                                            val fyCode = TaxLawVersionResolver.fyCodeForDate(System.currentTimeMillis(), taxProps.data.fyStartMonth)
                                            val fyWindow = com.example.core.model.FinancialYearRangeHelper.resolveRange(
                                                "This FY",
                                                fyCode,
                                                taxProps.data.fyStartMonth
                                            )
                                            val activeSetting = Step7B2Constants.resolveTaxSetting(
                                                settings = taxProps.data.taxSettings,
                                                companyId = activeCompany?.id.orEmpty(),
                                                fyCode = fyCode,
                                                company = activeCompany
                                            )
                                            val pnl = FinancialStatementsEngine.computeProfitAndLoss(
                                                window = fyWindow,
                                                fyStartMonth = taxProps.data.fyStartMonth,
                                                costingMethod = prefs.stockCostingMethod,
                                                transactions = transactions,
                                                expenses = cashBankProps.expenses,
                                                otherIncomes = cashBankProps.otherIncomes,
                                                items = items,
                                                costLayers = stockCostLayers,
                                                payrollLines = staffProps.data.payrollLines,
                                                openingBalances = reconciliationProps.step7B1Props.openingBalances,
                                                accountMappings = reconciliationProps.step7B1Props.accountHeadMappings,
                                                fixedAssets = taxProps.data.fixedAssets,
                                                assetBlocks = taxProps.data.assetBlocks,
                                                taxSetting = activeSetting
                                            )
                                            val tdsRec = taxProps.data.tdsEntries
                                                .filter { !it.isDeleted && it.fyCode == fyCode && it.direction == Step7B2Constants.TDS_RECEIVABLE }
                                                .sumOf { it.tdsAmountPaise }
                                            val tcsPaid = taxProps.data.tcsEntries
                                                .filter { !it.isDeleted && it.fyCode == fyCode && it.direction == Step7B2Constants.TCS_PAID }
                                                .sumOf { it.tcsAmountPaise }
                                            val advReport = AdvanceTaxEstimator.calculate(
                                                fyCode = fyCode,
                                                setting = activeSetting,
                                                slabs = taxProps.data.taxSlabs,
                                                instalmentDates = taxProps.data.taxInstalmentDates,
                                                lawMaps = taxProps.data.lawSectionMaps,
                                                payments = taxProps.data.advanceTaxPayments,
                                                tdsReceivablePaise = tdsRec,
                                                tcsPaidCreditPaise = tcsPaid,
                                                businessIncomePaise = pnl.netProfitPaise.coerceAtLeast(0L)
                                            )
                                            AdvanceTaxEstimator.computeNextDueAlert(advReport)
                                        },
                                        caPackReminder = remember(taxProps.data.caPackLogs, taxProps.data.fyStartMonth) {
                                            com.example.core.model.CaPackReminderEngine.computeReminder(
                                                caPackLogs = taxProps.data.caPackLogs,
                                                fyStartMonth = taxProps.data.fyStartMonth
                                            )
                                        },
                                        backupHealth = reconciliationProps.step8AProps.step8BProps.backupHealth,
                                        showFirstInvoiceBackupTip = remember(
                                            transactions,
                                            reconciliationProps.step8AProps.step8BProps.backupHealth.lastBackupAtMs,
                                            reconciliationProps.step8AProps.step8BProps.autoBackupSettings.firstInvoiceTipDismissed
                                        ) {
                                            transactions.any { !it.isDeleted && it.docType in SalesDocTypes.salesRevenueTypes } &&
                                                reconciliationProps.step8AProps.step8BProps.backupHealth.lastBackupAtMs <= 0L &&
                                                !reconciliationProps.step8AProps.step8BProps.autoBackupSettings.firstInvoiceTipDismissed
                                        },
                                        onDismissFirstInvoiceBackupTip = reconciliationProps.step8AProps.onDismissFirstInvoiceBackupTip,
                                        onRestoreFirmFromBackup = reconciliationProps.step8AProps.onPickRestoreUriForNewBusiness,
                                        onDismissGettingStarted = step9BProps.onDismissGettingStarted
                                    )
                                }
                                val renderBillingScreen: @Composable (Int, BillingLaunchAction) -> Unit = { segIdx, action ->
                                    SalesFoundationScreen(
                                        config = SalesScreenConfig(
                                            invoicePrefix = prefs.invoicePrefix,
                                            hideAmounts = prefs.hideAmounts,
                                            decimals = prefs.decimalPlaces,
                                            showVanijyaPdfFooter = prefs.showVanijyaPdfFooter,
                                            pdfPrintSettings = prefs.pdfPrintSettings,
                                            initialSegmentIndex = segIdx,
                                            launchAction = action,
                                            roundingMode = prefs.roundingMode,
                                            reselectTrigger = billingReselectTrigger
                                        ),
                                        data = SalesScreenData(
                                            activeCompany = activeCompany,
                                            taxRates = taxRates,
                                            numberSeries = numberSeries,
                                            parties = parties,
                                            items = items,
                                            itemBatches = itemBatches,
                                            itemSerials = itemSerials,
                                            transactions = transactions,
                                            txnLines = txnLines,
                                            txnCharges = txnCharges,
                                            txnTaxLines = txnTaxLines,
                                            txnLinks = txnLinks,
                                            payments = payments,
                                            paymentAllocations = paymentAllocations,
                                            cheques = cheques,
                                            recurringTemplates = recurringTemplates,
                                            bankAccounts = cashBankProps.bankAccounts,
                                            gstSettings = gstProps.data.gstSettings,
                                            einvoiceInfos = gstProps.data.einvoiceInfos,
                                            ewayInfos = gstProps.data.ewayInfos,
                                            tdsSections = taxProps.data.tdsSections,
                                            tdsEntries = taxProps.data.tdsEntries
                                        ),
                                        callbacks = SalesScreenCallbacks(
                                            onUpdatePdfPrintSettings = onUpdatePdfPrintSettings,
                                            onBuilderOpenChange = { isBillingBuilderOpen = it },
                                            onSaveOrUpdateDocument = onSaveOrUpdateDocument,
                                            onSaveOrUpdateDocumentWithBank = cashBankProps.onSaveOrUpdateDocumentWithBank,
                                            onCancelDocument = onCancelDocument,
                                            onConvertDocument = onConvertDocument,
                                            onRecordPayment = onRecordPayment,
                                            onDeletePayment = cashBankProps.onDeletePayment,
                                            onUpdateChequeStatus = onUpdateChequeStatus,
                                            onSaveRecurringTemplate = onSaveRecurringTemplate,
                                            onRunRecurringNow = onRunRecurringNow,
                                            onQuickAddParty = onSaveParty,
                                            onConsumeLaunchAction = {
                                                pendingBillingActionName = BillingLaunchAction.NONE.name
                                            },
                                            onNavigateToStock = { navigateToTab("stock") },
                                            onOpenBusinessProfile = {
                                                pendingSettingsDestinationName = SettingsDestination.BUSINESS_PROFILE.name
                                                navigateToRoute("settings")
                                            },
                                            onSaveEinvoiceInfo = gstProps.callbacks.onSaveEinvoiceInfo,
                                            onSaveEwayInfo = gstProps.callbacks.onSaveEwayInfo,
                                            onSaveTdsEntry = { entry -> taxProps.callbacks.onSaveTdsEntry(entry) {} }
                                        )
                                    )
                                }
                                composableRoute("billing") {
                                    val launchAct = runCatching {
                                        BillingLaunchAction.valueOf(pendingBillingActionName)
                                    }.getOrDefault(BillingLaunchAction.NONE)
                                    renderBillingScreen(pendingBillingSegment, launchAct)
                                }
                                composableRoute("sales") { renderBillingScreen(0, BillingLaunchAction.NONE) }
                                composableRoute("purchases") { renderBillingScreen(1, BillingLaunchAction.NONE) }
                                composableRoute("billing_new_sale") { renderBillingScreen(0, BillingLaunchAction.NEW_SALE) }
                                composableRoute("billing_new_purchase") { renderBillingScreen(1, BillingLaunchAction.NEW_PURCHASE) }
                                composableRoute("billing_new_quotation") { renderBillingScreen(2, BillingLaunchAction.NEW_QUOTATION) }
                                composableRoute("billing_sale_order") { renderBillingScreen(3, BillingLaunchAction.NEW_SALE_ORDER) }
                                composableRoute("billing_purchase_order") { renderBillingScreen(3, BillingLaunchAction.NEW_PURCHASE_ORDER) }
                                composableRoute("billing_challan") { renderBillingScreen(4, BillingLaunchAction.NEW_CHALLAN) }
                                composableRoute("billing_return") { renderBillingScreen(5, BillingLaunchAction.NEW_RETURN) }
                                composableRoute("billing_payment_in") { renderBillingScreen(6, BillingLaunchAction.NEW_PAYMENT_IN) }
                                composableRoute("billing_payment_out") { renderBillingScreen(6, BillingLaunchAction.NEW_PAYMENT_OUT) }
                                composableRoute("billing_cheques") { renderBillingScreen(6, BillingLaunchAction.OPEN_CHEQUES) }
                                composableRoute("billing_recurring") { renderBillingScreen(0, BillingLaunchAction.OPEN_RECURRING) }
                                composableRoute("parties") {
                                    PartiesFoundationScreen(
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        activeCompany = activeCompany,
                                        partiesList = parties,
                                        partyAddresses = partyAddresses,
                                        partyGroups = partyGroups,
                                        partyCustomFields = partyCustomFields,
                                        partyLedgerEntries = partyLedgerEntries,
                                        priceLists = priceLists,
                                        openAddPartyOnLaunch = pendingAddParty,
                                        onConsumeOpenAddParty = { pendingAddParty = false },
                                        onFullScreenEditorOpenChange = { isPartyFormOpen = it },
                                        reselectTrigger = partiesReselectTrigger,
                                        onSaveParty = onSaveParty,
                                        onRecordLedgerEntry = onRecordPartyLedgerMovement,
                                        onDeleteParties = onDeleteParties,
                                        onBulkImportParties = onBulkImportParties,
                                        partyNotes = step9BProps.partyNotes,
                                        onAddPartyNote = step9BProps.onAddPartyNote,
                                        onTogglePartyNoteCompleted = step9BProps.onTogglePartyNoteCompleted,
                                        onDeletePartyNote = step9BProps.onDeletePartyNote
                                    )
                                }
                                composableRoute("parties_add") {
                                    PartiesFoundationScreen(
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        activeCompany = activeCompany,
                                        partiesList = parties,
                                        partyAddresses = partyAddresses,
                                        partyGroups = partyGroups,
                                        partyCustomFields = partyCustomFields,
                                        partyLedgerEntries = partyLedgerEntries,
                                        priceLists = priceLists,
                                        openAddPartyOnLaunch = true,
                                        onConsumeOpenAddParty = { pendingAddParty = false },
                                        onFullScreenEditorOpenChange = { isPartyFormOpen = it },
                                        reselectTrigger = partiesReselectTrigger,
                                        onSaveParty = onSaveParty,
                                        onRecordLedgerEntry = onRecordPartyLedgerMovement,
                                        onDeleteParties = onDeleteParties,
                                        onBulkImportParties = onBulkImportParties,
                                        partyNotes = step9BProps.partyNotes,
                                        onAddPartyNote = step9BProps.onAddPartyNote,
                                        onTogglePartyNoteCompleted = step9BProps.onTogglePartyNoteCompleted,
                                        onDeletePartyNote = step9BProps.onDeletePartyNote
                                    )
                                }
                                composableRoute("staff") {
                                    StaffFoundationScreen(
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        initialTabIndex = pendingStaffSegment,
                                        onFullScreenEditorOpenChange = { isPayrollRunOpen = it },
                                        reselectTrigger = staffReselectTrigger,
                                        staffProps = staffProps
                                    )
                                }
                                composableRoute("payroll") {
                                    StaffFoundationScreen(
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        initialTabIndex = 2,
                                        onFullScreenEditorOpenChange = { isPayrollRunOpen = it },
                                        reselectTrigger = staffReselectTrigger,
                                        staffProps = staffProps
                                    )
                                }
                                val renderStockScreen: @Composable (ItemsLaunchAction, (() -> Unit)?) -> Unit = { action, backCb ->
                                    ItemsFoundationScreen(
                                        data = ItemsScreenData(
                                            hsnMasterList = hsnMasterList,
                                            activeCompany = activeCompany,
                                            itemsList = items,
                                            categoriesList = itemCategories,
                                            unitsList = itemUnits,
                                            conversionsList = unitConversions,
                                            batchesList = itemBatches,
                                            serialsList = itemSerials,
                                            variantsList = itemVariants,
                                            warehousesList = warehouses,
                                            stockLedgerList = stockLedger,
                                            bundlesList = itemBundles,
                                            transactions = transactions,
                                            txnLines = txnLines,
                                            stockCostLayers = stockCostLayers,
                                            stockCostingMethod = prefs.stockCostingMethod
                                        ),
                                        callbacks = ItemsScreenCallbacks(
                                            onConsumeLaunchAction = {
                                                pendingStockActionName = ItemsLaunchAction.NONE.name
                                            },
                                            onBack = backCb,
                                            onFullScreenEditorOpenChange = { isItemFormOpen = it },
                                            onSaveItem = onSaveItem,
                                            onRecordStockAdjustment = onRecordStockAdjustment,
                                            onRecordStockTransfer = onRecordStockTransfer,
                                            onBulkUpdatePricesAndTax = onBulkUpdateItemPricesAndTax,
                                            onBulkImportItems = onBulkImportItems,
                                            onSaveCategory = onSaveItemCategory,
                                            onSaveWarehouse = onSaveWarehouse,
                                            onOpenProduction = { navigateToRoute("production") },
                                            onOpenBarcodeLabels = { navigateToRoute("barcode_labels") },
                                            onOpenDigitalCatalogue = { navigateToRoute("digital_catalogue") }
                                        ),
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        launchAction = action,
                                        reselectTrigger = stockReselectTrigger,
                                        filterState = stockFilterState,
                                        onFilterStateChange = { stockFilterState = it }
                                    )
                                }
                                composableRoute("stock") {
                                    val launchAct = runCatching {
                                        ItemsLaunchAction.valueOf(pendingStockActionName)
                                    }.getOrDefault(ItemsLaunchAction.NONE)
                                    renderStockScreen(launchAct, null)
                                }
                                composableRoute("production") {
                                    ProductionAssemblyScreen(
                                        activeCompany = activeCompany,
                                        items = items,
                                        productionEntries = productionEntries,
                                        productionMaterials = productionMaterials,
                                        costingMethod = prefs.stockCostingMethod,
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        onRecordProductionEntry = onRecordProductionEntry,
                                        onBack = navigateBack
                                    )
                                }
                                composableRoute("items") { renderStockScreen(ItemsLaunchAction.NONE, navigateBack) }
                                composableRoute("items_add") { renderStockScreen(ItemsLaunchAction.ADD_ITEM, navigateBack) }
                                composableRoute("items_adjust") { renderStockScreen(ItemsLaunchAction.STOCK_ADJUSTMENT, navigateBack) }
                                composableRoute("stock_transfer") { renderStockScreen(ItemsLaunchAction.STOCK_TRANSFER, navigateBack) }
                                composableRoute("stock_low_stock") { renderStockScreen(ItemsLaunchAction.LOW_STOCK, navigateBack) }
                                composableRoute("stock_expiring") { renderStockScreen(ItemsLaunchAction.EXPIRING, navigateBack) }
                                composableRoute("items_scan") { renderStockScreen(ItemsLaunchAction.SCAN_BARCODE, navigateBack) }
                                composableRoute("import_export") { renderStockScreen(ItemsLaunchAction.IMPORT_EXPORT, navigateBack) }
                                composableRoute("reports") {
                                    ReportsFoundationScreen(
                                        data = ReportsScreenData(
                                            auditLogs = recentAuditLogs,
                                            activeCompany = activeCompany,
                                            parties = parties,
                                            partyLedgerEntries = partyLedgerEntries,
                                            items = items,
                                            itemBatches = itemBatches,
                                            stockLedger = stockLedger,
                                            stockCostLayers = stockCostLayers,
                                            stockCostingMethod = prefs.stockCostingMethod,
                                            itemCategories = itemCategories,
                                            warehouses = warehouses,
                                            transactions = transactions,
                                            txnLines = txnLines,
                                            txnTaxLines = txnTaxLines,
                                            payments = payments,
                                            bankAccounts = cashBankProps.bankAccounts,
                                            cashEntries = cashBankProps.cashEntries,
                                            bankEntries = cashBankProps.bankEntries,
                                            expenseCategories = cashBankProps.expenseCategories,
                                            expenses = cashBankProps.expenses,
                                            otherIncomes = cashBankProps.otherIncomes,
                                            budgets = cashBankProps.budgets,
                                            loans = cashBankProps.loans,
                                            loanSchedules = cashBankProps.loanSchedules,
                                            employees = staffProps.data.employees,
                                            attendanceRecords = staffProps.data.attendanceRecords,
                                            leaveTypes = staffProps.data.leaveTypes,
                                            leaveBalances = staffProps.data.leaveBalances,
                                            holidays = staffProps.data.holidays,
                                            payrollRuns = staffProps.data.payrollRuns,
                                            payrollLines = staffProps.data.payrollLines,
                                            payrollPayments = staffProps.data.payrollPayments,
                                            advanceLoans = staffProps.data.advanceLoans,
                                            advanceRecoveries = staffProps.data.advanceRecoveries,
                                            payslips = staffProps.data.payslips,
                                            txnLinks = txnLinks,
                                            gstSettings = gstProps.data.gstSettings,
                                            gstDueDates = gstProps.data.gstDueDates,
                                            gstReturnSnapshots = gstProps.data.gstReturnSnapshots,
                                            einvoiceInfos = gstProps.data.einvoiceInfos,
                                            ewayInfos = gstProps.data.ewayInfos,
                                            gstr2bImports = gstProps.data.gstr2bImports,
                                            gstr2bRows = gstProps.data.gstr2bRows,
                                            openingBalances = reconciliationProps.step7B1Props.openingBalances,
                                            capitalEntries = cashBankProps.capitalEntries,
                                            accountHeadMappings = reconciliationProps.step7B1Props.accountHeadMappings,
                                            fyClosingSnapshots = reconciliationProps.step7B1Props.fyClosingSnapshots,
                                            reportFavourites = reconciliationProps.step7B1Props.reportFavourites,
                                            fyStartMonth = activeCompany?.fyStartMonth ?: prefs.fyStartMonth,
                                            taxSettings = taxProps.data.taxSettings,
                                            lawSectionMaps = taxProps.data.lawSectionMaps,
                                            assetBlocks = taxProps.data.assetBlocks,
                                            fixedAssets = taxProps.data.fixedAssets,
                                            depreciationEntries = taxProps.data.depreciationEntries,
                                            tdsSections = taxProps.data.tdsSections,
                                            tdsEntries = taxProps.data.tdsEntries,
                                            tcsEntries = taxProps.data.tcsEntries,
                                            advanceTaxPayments = taxProps.data.advanceTaxPayments,
                                            taxSlabs = taxProps.data.taxSlabs,
                                            taxInstalmentDates = taxProps.data.taxInstalmentDates,
                                            itrDatasheetNotes = taxProps.data.itrDatasheetNotes
                                        ),
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        pdfPrintSettings = prefs.pdfPrintSettings,
                                        onUpdatePdfPrintSettings = onUpdatePdfPrintSettings,
                                        onBack = {
                                            pendingReportId = null
                                            navigateBack()
                                        },
                                        initialReportId = pendingReportId,
                                        callbacks = ReportsScreenCallbacks(
                                            onToggleFavourite = reconciliationProps.step7B1Props.onToggleReportFavourite,
                                            onRecordReportOpened = reconciliationProps.step7B1Props.onRecordReportOpened,
                                            onOpenOpeningBalancesWizard = {
                                                pendingSettingsDestinationName = SettingsDestination.OPENING_BALANCES.name
                                                navigateToRoute("settings")
                                            },
                                            onOpenCloseFyScreen = {
                                                pendingSettingsDestinationName = SettingsDestination.CLOSE_FINANCIAL_YEAR.name
                                                navigateToRoute("settings")
                                            }
                                        )
                                    )
                                }
                                composableRoute("more") {
                                    MoreHubScreen(onNavigate = { route -> navigateToRoute(route) })
                                }
                                composableRoute("settings") {
                                    if (!activeRolePerms.canAccessSettings) {
                                        RoleRestrictedAccessScreen(
                                            moduleTitle = "Settings",
                                            roleLabel = activeRolePerms.displayRoleLabel,
                                            onBack = navigateBack
                                        )
                                    } else {
                                        SettingsScreen(
                                            prefs = prefs,
                                            companies = companies,
                                            activeCompany = activeCompany,
                                            users = users,
                                            taxRates = taxRates,
                                            rolePermissions = rolePermissions,
                                            onBack = {
                                                pendingSettingsDestinationName = null
                                                navigateBack()
                                            },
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
                                            onUpdateHideWidgetsOnLock = step9BProps.onUpdateHideWidgetsOnLock,
                                            onUpdateNotificationPreferences = step9BProps.onUpdateNotificationPreferences,
                                            onAddLocalUser = onAddLocalUser,
                                            onAddCustomRoleWithUser = step9BProps.onAddCustomRoleWithUser,
                                            onUpdateRolePermission = onUpdateRolePermission,
                                            onUpdateTaxRate = onUpdateTaxRate,
                                            onSwitchCompany = onSwitchCompany,
                                            onCreateAdditionalCompany = onCreateAdditionalCompany,
                                            onVerifyPin = onVerifyPin,
                                            onVerifyPinAndResetApp = onVerifyPinAndResetApp,
                                            onBiometricResetApp = onBiometricResetApp,
                                            reconciliationProps = reconciliationProps.copy(
                                                step5BProps = SettingsStep5BProps(
                                                    expenseCategories = cashBankProps.expenseCategories,
                                                    expenses = cashBankProps.expenses,
                                                    budgets = cashBankProps.budgets,
                                                    onSaveExpenseCategory = cashBankProps.onSaveExpenseCategory,
                                                    onSaveBudget = cashBankProps.onSaveBudget,
                                                    onDeleteBudget = cashBankProps.onDeleteBudget
                                                ),
                                                step6AProps = SettingsStep6AProps(
                                                    holidays = staffProps.data.holidays,
                                                    onSaveHoliday = { staffProps.callbacks.onSaveHoliday(it) {} },
                                                    onDeleteHoliday = { staffProps.callbacks.onDeleteHoliday(it) {} },
                                                    onImportIndianHolidays = { staffProps.callbacks.onImportIndianHolidays(it) {} }
                                                ),
                                                step8AProps = reconciliationProps.step8AProps.copy(
                                                    onOpenDashboardAfterRestore = {
                                                        navigateToTab("home")
                                                    }
                                                ),
                                                step9BProps = com.example.feature.settings.SettingsStep9BProps(
                                                    integrityReport = step9BProps.dataIntegrityReport,
                                                    onRunDiagnostics = step9BProps.onRunDataIntegrityDiagnostics,
                                                    onRepairBalancesAndOrphans = step9BProps.onRepairBalancesAndOrphans,
                                                    onRebuildSearchIndexes = step9BProps.onRebuildSearchIndexes,
                                                    onOptimizeDatabase = step9BProps.onOptimizeDatabase,
                                                    onNavigateToRoute = { target -> navigateToRoute(target) }
                                                )
                                            ),
                                            itemUnits = itemUnits,
                                            unitConversions = unitConversions,
                                            initialDestination = pendingSettingsDestinationName?.let {
                                                runCatching { SettingsDestination.valueOf(it) }.getOrNull()
                                            }
                                        )
                                    }
                                }
                                val renderCashBankHub: @Composable (CashBankTab, Boolean) -> Unit = { tab, openAddExp ->
                                    CashBankFoundationScreen(
                                        data = CashBankScreenData(
                                            activeCompany = activeCompany,
                                            bankAccounts = cashBankProps.bankAccounts,
                                            cashEntries = cashBankProps.cashEntries,
                                            bankEntries = cashBankProps.bankEntries,
                                            bankReconciliations = cashBankProps.bankReconciliations,
                                            cheques = cheques,
                                            parties = parties,
                                            transactions = transactions,
                                            cashDayClosingSettings = cashBankProps.cashDayClosingSettings,
                                            expenseCategories = cashBankProps.expenseCategories,
                                            expenses = cashBankProps.expenses,
                                            otherIncomes = cashBankProps.otherIncomes,
                                            budgets = cashBankProps.budgets,
                                            loans = cashBankProps.loans,
                                            loanSchedules = cashBankProps.loanSchedules,
                                            recurringExpenses = cashBankProps.recurringExpenses,
                                            capitalEntries = cashBankProps.capitalEntries,
                                            tdsSections = taxProps.data.tdsSections,
                                            tdsEntries = taxProps.data.tdsEntries,
                                            hideAmounts = prefs.hideAmounts,
                                            decimals = prefs.decimalPlaces,
                                            pdfPrintSettings = prefs.pdfPrintSettings
                                        ),
                                        callbacks = CashBankScreenCallbacks(
                                            onSaveBankAccount = cashBankProps.onSaveBankAccount,
                                            onSaveCashEntry = cashBankProps.onSaveCashEntry,
                                            onDeleteCashEntry = cashBankProps.onDeleteCashEntry,
                                            onSaveBankEntry = cashBankProps.onSaveBankEntry,
                                            onDeleteBankEntry = cashBankProps.onDeleteBankEntry,
                                            onRecordTransfer = cashBankProps.onRecordTransfer,
                                            onUpdateChequeStatus = onUpdateChequeStatus,
                                            onMarkBankEntryReconciled = cashBankProps.onMarkBankEntryReconciled,
                                            onApplyCsvReconciliationMatches = cashBankProps.onApplyCsvReconciliationMatches,
                                            onSaveCashDayClosing = cashBankProps.onSaveCashDayClosing,
                                            onSaveExpenseCategory = cashBankProps.onSaveExpenseCategory,
                                            onSaveExpense = cashBankProps.onSaveExpense,
                                            onDeleteExpense = cashBankProps.onDeleteExpense,
                                            onRestoreExpense = cashBankProps.onRestoreExpense,
                                            onSaveOtherIncome = cashBankProps.onSaveOtherIncome,
                                            onDeleteOtherIncome = cashBankProps.onDeleteOtherIncome,
                                            onSaveBudget = cashBankProps.onSaveBudget,
                                            onDeleteBudget = cashBankProps.onDeleteBudget,
                                            onSaveLoanWithSchedule = cashBankProps.onSaveLoanWithSchedule,
                                            onPayLoanEmi = cashBankProps.onPayLoanEmi,
                                            onRecordLoanPrepayment = cashBankProps.onRecordLoanPrepayment,
                                            onSaveRecurringExpense = cashBankProps.onSaveRecurringExpense,
                                            onDeleteRecurringExpense = cashBankProps.onDeleteRecurringExpense,
                                            onPostRecurringExpenseNow = cashBankProps.onPostRecurringExpenseNow,
                                            onRecordCapitalEntry = cashBankProps.onRecordCapitalEntry,
                                            onDeleteCapitalEntry = cashBankProps.onDeleteCapitalEntry,
                                            onSaveTdsEntry = { entry -> taxProps.callbacks.onSaveTdsEntry(entry) {} },
                                            onOpenSourceDocument = { srcType, _ ->
                                                when (srcType) {
                                                    "CHEQUE" -> navigateToRoute("billing_cheques")
                                                    "PAYMENT" -> {
                                                        pendingBillingSegment = 6
                                                        navigateToTab("billing")
                                                    }
                                                    else -> navigateToTab("billing")
                                                }
                                            },
                                            onUpdatePdfPrintSettings = onUpdatePdfPrintSettings,
                                            onBack = navigateBack
                                        ),
                                        initialTab = tab,
                                        openAddExpenseOnLaunch = openAddExp
                                    )
                                }
                                composableRoute("cash") { renderCashBankHub(CashBankTab.CASH_BOOK, false) }
                                composableRoute("expenses") { renderCashBankHub(CashBankTab.EXPENSES, false) }
                                composableRoute("expenses_new") { renderCashBankHub(CashBankTab.EXPENSES, true) }
                                composableRoute("loans") { renderCashBankHub(CashBankTab.LOANS, false) }
                                composableRoute("gst") {
                                    GstHubScreen(
                                        props = gstProps.copy(
                                            callbacks = gstProps.callbacks.copy(
                                                onOpenTransaction = { txnId ->
                                                    val targetTxn = transactions.firstOrNull { it.id == txnId }
                                                    pendingBillingSegment = when (targetTxn?.docType) {
                                                        SalesDocTypes.PURCHASE_BILL -> 1
                                                        SalesDocTypes.CREDIT_NOTE,
                                                        SalesDocTypes.DEBIT_NOTE -> 5
                                                        else -> 0
                                                    }
                                                    navigateToTab("billing")
                                                },
                                                onOpenExpense = { navigateToRoute("expenses") },
                                                onOpenSettingsGst = {
                                                    pendingSettingsDestinationName = SettingsDestination.GST_DETAILS.name
                                                    navigateToRoute("settings")
                                                },
                                                onBack = navigateBack
                                            )
                                        )
                                    )
                                }
                                composableRoute("tax_itr") {
                                    val launchSubView = remember(pendingTaxSubViewName) {
                                        pendingTaxSubViewName?.let { name ->
                                            runCatching { com.example.feature.tax.TaxSubView.valueOf(name) }.getOrNull()
                                        } ?: com.example.feature.tax.TaxSubView.HUB
                                    }
                                    TaxItrHubScreen(
                                        props = taxProps.copy(
                                            callbacks = taxProps.callbacks.copy(
                                                onOpenBackupSettings = {
                                                    pendingSettingsDestinationName = SettingsDestination.BACKUP_RESTORE.name
                                                    navigateToRoute("settings")
                                                },
                                                onOpenReports = { navigateToRoute("reports") },
                                                onNavigateExternalRoute = { route -> navigateToRoute(route) },
                                                onBack = {
                                                    pendingTaxSubViewName = null
                                                    navigateBack()
                                                }
                                            )
                                        ),
                                        initialSubView = launchSubView
                                    )
                                }
                                composableRoute("backup") {
                                    if (!activeRolePerms.canAccessBackup) {
                                        RoleRestrictedAccessScreen(
                                            moduleTitle = "Backup and Restore",
                                            roleLabel = activeRolePerms.displayRoleLabel,
                                            onBack = navigateBack
                                        )
                                    } else {
                                        val backupListState = androidx.compose.foundation.lazy.rememberLazyListState()
                                        val backupExpandedSections = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
                                        com.example.feature.settings.BackupRestoreSubScreen(
                                            prefs = prefs,
                                            activeCompany = activeCompany,
                                            reconciliationProps = reconciliationProps.copy(
                                                step8AProps = reconciliationProps.step8AProps.copy(
                                                    onOpenDashboardAfterRestore = {
                                                        navigateToTab("home")
                                                    }
                                                )
                                            ),
                                            showBackButton = true,
                                            listState = backupListState,
                                            highlightedKey = null,
                                            expandedSections = backupExpandedSections,
                                            onBack = navigateBack,
                                            onVerifyPin = onVerifyPin
                                        )
                                    }
                                }
                                composableRoute("global_search") {
                                    GlobalSearchScreen(
                                        recentSearches = step9BProps.recentSearches,
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        onExecuteSearch = step9BProps.onSearchGlobalDatabase,
                                        onRecordRecentSearch = step9BProps.onRecordRecentSearch,
                                        onClearRecentSearches = step9BProps.onClearRecentSearches,
                                        onBack = navigateBack,
                                        onOpenParty = { navigateToRoute("parties") },
                                        onOpenItem = { navigateToRoute("stock") },
                                        onOpenDocument = { txn -> navigateToRoute("billing_txn:${txn.id}") },
                                        onOpenEmployee = { navigateToRoute("staff") },
                                        onOpenExpense = { navigateToRoute("expenses") },
                                        onOpenReport = { rep ->
                                            when (rep.id) {
                                                "gstr1", "gstr3b", "hsn_summary" -> navigateToRoute("gst")
                                                "itr_datasheet" -> navigateToRoute("tax_itr_datasheet")
                                                else -> navigateToRoute("reports_open:${rep.id}")
                                            }
                                        },
                                        onOpenSetting = { setting ->
                                            navigateToRoute("settings_dest:${setting.destination.name}")
                                        },
                                        onOpenTools = { navigateToRoute(VanijyaDeepLinks.TOOLS) }
                                    )
                                }
                                composableRoute("tools") {
                                    BusinessToolsScreen(
                                        decimals = prefs.decimalPlaces,
                                        onBack = navigateBack
                                    )
                                }
                                composableRoute("barcode_labels") {
                                    com.example.feature.items.BarcodeLabelsScreen(
                                        company = activeCompany,
                                        items = items,
                                        decimals = prefs.decimalPlaces,
                                        onBack = navigateBack
                                    )
                                }
                                composableRoute("digital_catalogue") {
                                    com.example.feature.items.DigitalCatalogueScreen(
                                        company = activeCompany,
                                        items = items,
                                        decimals = prefs.decimalPlaces,
                                        showVanijyaFooter = prefs.showVanijyaPdfFooter,
                                        onBack = navigateBack
                                    )
                                }
                                composableRoute("daybook") {
                                    ReportsFoundationScreen(
                                        data = ReportsScreenData(
                                            auditLogs = recentAuditLogs,
                                            activeCompany = activeCompany,
                                            parties = parties,
                                            partyLedgerEntries = partyLedgerEntries,
                                            items = items,
                                            itemBatches = itemBatches,
                                            stockLedger = stockLedger,
                                            stockCostLayers = stockCostLayers,
                                            stockCostingMethod = prefs.stockCostingMethod,
                                            itemCategories = itemCategories,
                                            warehouses = warehouses,
                                            transactions = transactions,
                                            txnLines = txnLines,
                                            txnTaxLines = txnTaxLines,
                                            payments = payments,
                                            bankAccounts = cashBankProps.bankAccounts,
                                            cashEntries = cashBankProps.cashEntries,
                                            bankEntries = cashBankProps.bankEntries,
                                            expenseCategories = cashBankProps.expenseCategories,
                                            expenses = cashBankProps.expenses,
                                            otherIncomes = cashBankProps.otherIncomes,
                                            budgets = cashBankProps.budgets,
                                            loans = cashBankProps.loans,
                                            loanSchedules = cashBankProps.loanSchedules,
                                            employees = staffProps.data.employees,
                                            attendanceRecords = staffProps.data.attendanceRecords,
                                            leaveTypes = staffProps.data.leaveTypes,
                                            leaveBalances = staffProps.data.leaveBalances,
                                            holidays = staffProps.data.holidays,
                                            payrollRuns = staffProps.data.payrollRuns,
                                            payrollLines = staffProps.data.payrollLines,
                                            payrollPayments = staffProps.data.payrollPayments,
                                            advanceLoans = staffProps.data.advanceLoans,
                                            advanceRecoveries = staffProps.data.advanceRecoveries,
                                            payslips = staffProps.data.payslips,
                                            txnLinks = txnLinks,
                                            gstSettings = gstProps.data.gstSettings,
                                            gstDueDates = gstProps.data.gstDueDates,
                                            gstReturnSnapshots = gstProps.data.gstReturnSnapshots,
                                            einvoiceInfos = gstProps.data.einvoiceInfos,
                                            ewayInfos = gstProps.data.ewayInfos,
                                            gstr2bImports = gstProps.data.gstr2bImports,
                                            gstr2bRows = gstProps.data.gstr2bRows,
                                            openingBalances = reconciliationProps.step7B1Props.openingBalances,
                                            capitalEntries = cashBankProps.capitalEntries,
                                            accountHeadMappings = reconciliationProps.step7B1Props.accountHeadMappings,
                                            fyClosingSnapshots = reconciliationProps.step7B1Props.fyClosingSnapshots,
                                            reportFavourites = reconciliationProps.step7B1Props.reportFavourites,
                                            fyStartMonth = activeCompany?.fyStartMonth ?: prefs.fyStartMonth,
                                            taxSettings = taxProps.data.taxSettings,
                                            lawSectionMaps = taxProps.data.lawSectionMaps,
                                            assetBlocks = taxProps.data.assetBlocks,
                                            fixedAssets = taxProps.data.fixedAssets,
                                            depreciationEntries = taxProps.data.depreciationEntries,
                                            tdsSections = taxProps.data.tdsSections,
                                            tdsEntries = taxProps.data.tdsEntries,
                                            tcsEntries = taxProps.data.tcsEntries,
                                            advanceTaxPayments = taxProps.data.advanceTaxPayments,
                                            taxSlabs = taxProps.data.taxSlabs,
                                            taxInstalmentDates = taxProps.data.taxInstalmentDates,
                                            itrDatasheetNotes = taxProps.data.itrDatasheetNotes
                                        ),
                                        hideAmounts = prefs.hideAmounts,
                                        decimals = prefs.decimalPlaces,
                                        pdfPrintSettings = prefs.pdfPrintSettings,
                                        onUpdatePdfPrintSettings = onUpdatePdfPrintSettings,
                                        onBack = navigateBack,
                                        initialReportId = "daybook",
                                        callbacks = ReportsScreenCallbacks(
                                            onToggleFavourite = reconciliationProps.step7B1Props.onToggleReportFavourite,
                                            onRecordReportOpened = reconciliationProps.step7B1Props.onRecordReportOpened,
                                            onOpenOpeningBalancesWizard = {
                                                pendingSettingsDestinationName = SettingsDestination.OPENING_BALANCES.name
                                                navigateToRoute("settings")
                                            },
                                            onOpenCloseFyScreen = {
                                                pendingSettingsDestinationName = SettingsDestination.CLOSE_FINANCIAL_YEAR.name
                                                navigateToRoute("settings")
                                            }
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Floating Pill-Shaped Glass Bottom Navigation Bar + Raised 56dp Centre Search Button
                    val reduceMotion = rememberReduceMotionEnabled()
                    val navBarBottomPad = vanijyaEffectiveBottomPadding(
                        includeIme = false,
                        extraBottom = 10.dp,
                        minSystemInset = 16.dp
                    )
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showFloatingBottomBar,
                        enter = if (reduceMotion) fadeIn(tween(0)) else fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                        exit = if (reduceMotion) fadeOut(tween(0)) else fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        FloatingGlassNavBar(
                            destinations = navDestinations,
                            currentRoute = currentRoute,
                            onSelectRoute = { route -> navigateToTab(route) },
                            onOpenSearch = { navigateToRoute(VanijyaDeepLinks.GLOBAL_SEARCH) },
                            bottomPadding = navBarBottomPad
                        )
                    }

                    // Global unified neutral SnackbarHost (positioned above bottom bar / nav bar)
                    VanijyaSnackbarHost(
                        hostState = globalSnackbar.hostState,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
            }

            // Full-screen Activity-window PDF Preview destination (replaces separate Dialog window)
            pdfPreviewHost.activeRequest?.let { req ->
                val missingLogo = prefs.pdfPrintSettings.showLogo && activeCompany?.logoUri.isNullOrBlank()
                val missingSig = prefs.pdfPrintSettings.showSignature && activeCompany?.signatureUri.isNullOrBlank()
                val brandingPrompt = when {
                    missingLogo && missingSig -> "Add your logo and signature"
                    missingLogo -> "Add your logo"
                    missingSig -> "Add your signature"
                    else -> req.brandingPromptText
                }
                ZoomablePdfPreviewScreen(
                    pdfFile = req.pdfFile,
                    title = req.title,
                    subtitle = req.subtitle,
                    onDismiss = req.onDismiss,
                    onShare = req.onShare,
                    onPrint = req.onPrint,
                    onSavedToDownloads = req.onSavedToDownloads,
                    selectedTemplate = req.selectedTemplate,
                    onSelectTemplate = req.onSelectTemplate,
                    selectedAccentColor = req.selectedAccentColor,
                    onSelectAccentColor = req.onSelectAccentColor,
                    blackAndWhite = req.blackAndWhite,
                    onToggleBlackAndWhite = req.onToggleBlackAndWhite,
                    defaultShareMode = req.defaultShareMode,
                    onShareAsImage = req.onShareAsImage,
                    onThermalPrint = req.onThermalPrint,
                    renderVersion = req.renderVersion,
                    showAddBrandingPrompt = req.showAddBrandingPrompt || missingLogo || missingSig,
                    brandingPromptText = brandingPrompt,
                    onOpenBrandingSetup = req.onOpenBrandingSetup ?: {
                        pdfPreviewHost.clearAll()
                        pendingSettingsDestinationName = SettingsDestination.BUSINESS_PROFILE.name
                        navigateToRoute("settings")
                    }
                )
            }
        }
    }
    }

    // TOP-BAR SHEET 1: Notifications Bell Sheet
    if (showNotificationsSheet) {
        val stockMetrics = remember(items, itemBatches) {
            StockLedgerCalculator.computeRealTimeStockMetrics(items, itemBatches)
        }
        val lowStockCount = stockMetrics.lowStockItems.size
        val expiringCount = stockMetrics.expiringBatches.size
        val topDueParty = remember(parties) {
            parties.filter { !it.isDeleted && it.currentBalancePaise > 0L }
                .maxByOrNull { it.currentBalancePaise }
        }
        val topPayableParty = remember(parties) {
            parties.filter { !it.isDeleted && it.currentBalancePaise < 0L }
                .minByOrNull { it.currentBalancePaise }
        }
        val dueDescription = when {
            topDueParty != null ->
                "${Money(topDueParty.currentBalancePaise).formatIndian(decimals = prefs.decimalPlaces)} receivable from ${topDueParty.name}"
            topPayableParty != null ->
                "${Money(-topPayableParty.currentBalancePaise).formatIndian(decimals = prefs.decimalPlaces)} payable to ${topPayableParty.name}"
            else -> "All party bills are settled"
        }
        val lowStockNames = stockMetrics.lowStockItems.take(2).joinToString(", ") { it.name }
        val lowStockDescription = when {
            lowStockCount == 0 -> "All items above reorder level"
            lowStockNames.isNotBlank() -> "$lowStockCount SKU(s) below reorder level ($lowStockNames)"
            else -> "$lowStockCount SKU(s) below reorder level in Main Godown"
        }
        val expiringNames = stockMetrics.expiringBatches.take(2).joinToString(", ") { it.batchNumber }
        val expiringDescription = when {
            expiringCount == 0 -> "No batches expiring within 60 days"
            expiringNames.isNotBlank() -> "$expiringCount batch(es) expiring soon ($expiringNames)"
            else -> "$expiringCount batch(es) expiring within 60 days"
        }
        val notifContext = LocalContext.current
        var notifPermissionGranted by remember {
            mutableStateOf(StockAlertNotificationHelper.hasNotificationPermission(notifContext))
        }
        val notifPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            notifPermissionGranted = granted
            if (granted) {
                runCatching { StockAlertScheduler.scheduleDailyCheck(notifContext) }
            }
        }
        GlassSheet(
            onDismissRequest = { showNotificationsSheet = false },
            title = "Notifications & Reminders",
            subtitle = "100% on-device alerts from your saved business records"
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifPermissionGranted) {
                VanijyaButton(
                    text = "Enable Daily Stock Alert Notifications",
                    icon = Icons.Default.Notifications,
                    containerColor = EmeraldPrimary,
                    onClick = {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "notifications_enable_daily_alerts_btn"
                )
            }
            val currentMonthKey = Step5BConstants.monthKeyFor(System.currentTimeMillis())
            val triggeredBudgets = BudgetAlertEngine.getTriggeredAlerts(
                BudgetAlertEngine.evaluateMonthBudgets(cashBankProps.budgets, cashBankProps.expenses, currentMonthKey)
            )
            val dueEmis = LoanEmiCalculator.dueOrOverdueEmis(cashBankProps.loans, cashBankProps.loanSchedules)
            val activePayrollSetting = PayrollEngine.resolveActiveSetting(
                settings = staffProps.data.payrollSettings,
                companyId = activeCompany?.id ?: "default_company"
            )
            val payrollDueAlert = PayrollEngine.evaluatePayrollDueAlert(
                employees = staffProps.data.employees,
                payrollRuns = staffProps.data.payrollRuns,
                setting = activePayrollSetting
            )
            val effectiveGstSetting = com.example.core.model.GstConstants.effectiveSetting(
                settings = gstProps.data.gstSettings,
                asOfMs = System.currentTimeMillis(),
                companyId = activeCompany?.id.orEmpty(),
                company = activeCompany
            )
            val gstDueAlert = com.example.core.model.GstFilingCalendarEngine.evaluateNextDueAlert(
                setting = effectiveGstSetting,
                dueRules = gstProps.data.gstDueDates,
                snapshots = gstProps.data.gstReturnSnapshots
            )
            val advTaxFyCode = TaxLawVersionResolver.fyCodeForDate(System.currentTimeMillis(), taxProps.data.fyStartMonth)
            val advFyWindow = com.example.core.model.FinancialYearRangeHelper.resolveRange(
                "This FY",
                advTaxFyCode,
                taxProps.data.fyStartMonth
            )
            val activeTaxSettingForBell = Step7B2Constants.resolveTaxSetting(
                settings = taxProps.data.taxSettings,
                companyId = activeCompany?.id.orEmpty(),
                fyCode = advTaxFyCode,
                company = activeCompany
            )
            val pnlForBell = FinancialStatementsEngine.computeProfitAndLoss(
                window = advFyWindow,
                fyStartMonth = taxProps.data.fyStartMonth,
                costingMethod = prefs.stockCostingMethod,
                transactions = transactions,
                expenses = cashBankProps.expenses,
                otherIncomes = cashBankProps.otherIncomes,
                items = items,
                costLayers = stockCostLayers,
                payrollLines = staffProps.data.payrollLines,
                openingBalances = reconciliationProps.step7B1Props.openingBalances,
                accountMappings = reconciliationProps.step7B1Props.accountHeadMappings,
                fixedAssets = taxProps.data.fixedAssets,
                assetBlocks = taxProps.data.assetBlocks,
                taxSetting = activeTaxSettingForBell
            )
            val bellTdsRec = taxProps.data.tdsEntries
                .filter { !it.isDeleted && it.fyCode == advTaxFyCode && it.direction == Step7B2Constants.TDS_RECEIVABLE }
                .sumOf { it.tdsAmountPaise }
            val bellTcsPaid = taxProps.data.tcsEntries
                .filter { !it.isDeleted && it.fyCode == advTaxFyCode && it.direction == Step7B2Constants.TCS_PAID }
                .sumOf { it.tcsAmountPaise }
            val advanceTaxBellAlert = AdvanceTaxEstimator.computeNextDueAlert(
                AdvanceTaxEstimator.calculate(
                    fyCode = advTaxFyCode,
                    setting = activeTaxSettingForBell,
                    slabs = taxProps.data.taxSlabs,
                    instalmentDates = taxProps.data.taxInstalmentDates,
                    lawMaps = taxProps.data.lawSectionMaps,
                    payments = taxProps.data.advanceTaxPayments,
                    tdsReceivablePaise = bellTdsRec,
                    tcsPaidCreditPaise = bellTcsPaid,
                    businessIncomePaise = pnlForBell.netProfitPaise.coerceAtLeast(0L)
                )
            )
            val caPackBellReminder = com.example.core.model.CaPackReminderEngine.computeReminder(
                caPackLogs = taxProps.data.caPackLogs,
                fyStartMonth = taxProps.data.fyStartMonth
            )
            val notifications = buildList {
                if (caPackBellReminder.shouldRemind) {
                    add(
                        Triple(
                            caPackBellReminder.title,
                            "${caPackBellReminder.subtitle} (${caPackBellReminder.targetFyCode}). Tap to prepare CA Pack.",
                            EmeraldPrimary to "tax_ca_pack"
                        )
                    )
                }
                if (advanceTaxBellAlert.hasAlert) {
                    val advAccent = when {
                        advanceTaxBellAlert.isOverdue -> CoralError
                        advanceTaxBellAlert.daysUntilDue <= 7 -> AmberSale
                        else -> PurchaseBlue
                    }
                    add(
                        Triple(
                            "Advance Tax: ${advanceTaxBellAlert.instalmentLabel} (${advanceTaxBellAlert.fyCode})",
                            "${advanceTaxBellAlert.message} • Due ${advanceTaxBellAlert.dueDateLabel}. Tap to open Tax & ITR.",
                            advAccent to "tax_itr"
                        )
                    )
                }
                if (gstDueAlert.hasAlert) {
                    val gstAccent = when (gstDueAlert.status) {
                        "OVERDUE" -> CoralError
                        "DUE_SOON" -> AmberSale
                        else -> PurchaseBlue
                    }
                    val dueFmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH)
                        .format(java.util.Date(gstDueAlert.dueDateMs))
                    add(
                        Triple(
                            "GST Filing: ${gstDueAlert.returnType} (${gstDueAlert.periodLabel})",
                            "${gstDueAlert.message} • Due $dueFmt. Tap to open Filing Calendar.",
                            gstAccent to "gst"
                        )
                    )
                }
                if (payrollDueAlert.isDue) {
                    add(
                        Triple(
                            payrollDueAlert.message,
                            "Payday passed without a payroll run. Tap to open Staff > Payroll.",
                            CoralError to "payroll"
                        )
                    )
                }
                triggeredBudgets.forEach { st ->
                    val isOver = st.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    add(
                        Triple(
                            if (isOver) "Budget Exceeded: ${st.categoryName}" else "Budget Warning (80%+): ${st.categoryName}",
                            "Spent ${Money(st.spentPaise).formatIndian(decimals = prefs.decimalPlaces)} of ${Money(st.limitPaise).formatIndian(decimals = prefs.decimalPlaces)} (${st.utilizationPercent}%)",
                            (if (isOver) CoralError else AmberSale) to "expenses"
                        )
                    )
                }
                if (dueEmis.isNotEmpty()) {
                    val (firstLoan, firstEmi) = dueEmis.first()
                    val isOverdue = LoanEmiCalculator.effectiveScheduleStatus(firstEmi) == Step5BConstants.SCHEDULE_OVERDUE
                    add(
                        Triple(
                            if (isOverdue) "Overdue Loan EMI (${dueEmis.size})" else "Upcoming Loan EMI (${dueEmis.size})",
                            "${firstLoan.loanName} EMI #${firstEmi.installmentNo}: ${Money(firstEmi.emiAmountPaise).formatIndian(decimals = prefs.decimalPlaces)}",
                            (if (isOverdue) CoralError else AmberSale) to "loans"
                        )
                    )
                }
                val nowForAlerts = System.currentTimeMillis()
                val dueFollowUps = step9BProps.partyNotes.filter { note ->
                    !note.isDeleted && !note.isCompleted &&
                        note.followUpAtMs != null && note.followUpAtMs <= nowForAlerts + 86_400_000L
                }
                if (dueFollowUps.isNotEmpty()) {
                    val firstFu = dueFollowUps.first()
                    val isOverdueFu = (firstFu.followUpAtMs ?: Long.MAX_VALUE) < nowForAlerts
                    add(
                        Triple(
                            if (isOverdueFu) "Overdue Party Follow-up (${dueFollowUps.size})" else "Party Follow-up Due (${dueFollowUps.size})",
                            "${firstFu.partyName}: ${firstFu.noteText.take(70)}",
                            (if (isOverdueFu) CoralError else GoldPrimary) to "parties"
                        )
                    )
                }
                add(Triple("Due Payments", dueDescription, EmeraldPrimary to "parties"))
                add(Triple("Low Stock Alert", lowStockDescription, GoldPrimary to "stock_low_stock"))
                add(Triple("Batch Expiry Warning", expiringDescription, AmberSale to "stock_expiring"))
                val bHealth = reconciliationProps.step8AProps.step8BProps.backupHealth
                val backupAccent = when (bHealth.level) {
                    BackupHealthLevel.SAFE -> EmeraldPrimary
                    BackupHealthLevel.BACKUP_DUE -> AmberSale
                    BackupHealthLevel.CRITICAL_OVERDUE, BackupHealthLevel.NEVER_BACKED_UP -> CoralError
                }
                add(
                    Triple(
                        if (bHealth.shouldNotifyReminder) "Backup Due — ${bHealth.level.chipLabel}" else "Backup Health",
                        "${bHealth.relativeLabel} • Export encrypted .vbk archive to local storage",
                        backupAccent to "backup"
                    )
                )
            }
            val visibleNotifications = notifications.filterNot { (title, _, _) -> title in dismissedAlertIds }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${visibleNotifications.size} active • Quiet hours: ${prefs.notificationPreferences.quietHoursLabel()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (visibleNotifications.isNotEmpty()) {
                    TextButton(
                        onClick = { dismissedAlertIds = notifications.map { it.first } },
                        modifier = Modifier.testTag("notifications_mark_all_read_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = "Mark all read",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Mark all read")
                    }
                }
            }
            if (visibleNotifications.isEmpty()) {
                GlassCardFlat(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Text(
                        text = "All caught up",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldPrimary
                    )
                    Text(
                        text = "No unread reminders right now. Tap Notification Settings to configure channels or quiet hours.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                visibleNotifications.forEach { (title, desc, meta) ->
                    val (accent, route) = meta
                    GlassCardFlat(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        accentTint = accent,
                        contentPadding = PaddingValues(14.dp),
                        onClick = {
                            showNotificationsSheet = false
                            navigateToRoute(route)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = accent
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { dismissedAlertIds = dismissedAlertIds + title },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss notification",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (activeRolePerms.canAccessSettings) {
                VanijyaButton(
                    text = "Notification Settings & Quiet Hours",
                    icon = Icons.Default.Settings,
                    isOutlined = true,
                    onClick = {
                        showNotificationsSheet = false
                        navigateToRoute("settings_notifications")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "notifications_open_settings_btn"
                )
            }
        }
    }

    // TOP-BAR SHEET 2: Profile Avatar Glass Sheet
    // Includes: profile and business name, Switch Firm, Switch User, Business Tools, Settings, Backup and Restore, Lock app now, Help, About
    if (showProfileAvatarSheet) {
        val firmName = activeCompany?.businessName?.ifBlank { "Your business" } ?: "Your business"
        GlassSheet(
            onDismissRequest = { showProfileAvatarSheet = false },
            title = "${prefs.activeUserName} (${activeRolePerms.displayRoleLabel})",
            subtitle = if (!activeCompany?.stateName.isNullOrBlank()) "$firmName • ${activeCompany?.stateName}" else firmName
        ) {
            val avatarActions = buildList {
                if (activeRolePerms.canAccessSettings) {
                    add(Triple("Profile & Firm", Icons.Default.Badge, "profile_firm"))
                }
                add(Triple(stringResource(R.string.avatar_switch_firm), Icons.Default.Business, "switch_firm"))
                add(Triple(stringResource(R.string.avatar_switch_user), Icons.Default.SwitchAccount, "switch_user"))
                if (activeRolePerms.canView(AppModule.REPORTS)) {
                    add(Triple(stringResource(R.string.nav_reports), Icons.Default.Assessment, "reports"))
                }
                if (activeRolePerms.canAccessSettings) {
                    add(Triple(stringResource(R.string.avatar_settings), Icons.Default.Settings, "settings"))
                }
                if (activeRolePerms.canAccessBackup) {
                    add(Triple(stringResource(R.string.avatar_backup_restore), Icons.Default.Backup, "backup"))
                }
                add(Triple("Business Tools", Icons.Default.Calculate, "tools"))
                if (activeRolePerms.canView(AppModule.GST)) {
                    add(Triple(stringResource(R.string.more_gst), Icons.Default.Percent, "gst"))
                }
                if (activeRolePerms.canView(AppModule.REPORTS) || activeRolePerms.canView(AppModule.GST)) {
                    add(Triple("Tax and ITR", Icons.Default.AccountBalance, "tax_itr"))
                }
                if (prefs.appLockEnabled) {
                    add(Triple(stringResource(R.string.avatar_lock_now), Icons.Default.Lock, "lock"))
                }
                add(Triple(stringResource(R.string.avatar_help), Icons.AutoMirrored.Filled.HelpOutline, "help"))
                add(Triple(stringResource(R.string.avatar_about), Icons.Default.Info, "about"))
            }

            avatarActions.forEach { (label, icon, actionKey) ->
                val isLock = actionKey == "lock"
                val accent = if (isLock) CoralError else MaterialTheme.colorScheme.primary
                GlassCardFlat(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("avatar_menu_$actionKey"),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    onClick = {
                        showProfileAvatarSheet = false
                        when (actionKey) {
                            "profile_firm" -> {
                                pendingSettingsDestinationName = SettingsDestination.BUSINESS_PROFILE.name
                                navigateToRoute("settings")
                            }
                            "switch_firm" -> showSwitchFirmSheet = true
                            "switch_user" -> showSwitchUserPinDialog = true
                            "tools" -> navigateToRoute(VanijyaDeepLinks.TOOLS)
                            "reports" -> navigateToRoute("reports")
                            "gst" -> navigateToRoute("gst")
                            "tax_itr" -> navigateToRoute("tax_itr")
                            "settings" -> {
                                pendingSettingsDestinationName = null
                                navigateToRoute("settings")
                            }
                            "backup" -> navigateToRoute("backup")
                            "lock" -> onLockNow()
                            "help" -> showHelpSheet = true
                            "about" -> showAboutSheet = true
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isLock) CoralError else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                            contentDescription = label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }

    // TOP-BAR SHEET 3: Switch Firm Glass Sheet
    val shellContext = LocalContext.current
    val switchFirmRestorePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var name = "backup.vbk"
            var size = 0L
            runCatching {
                shellContext.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0) name = c.getString(nIdx).orEmpty().ifBlank { "backup.vbk" }
                        if (sIdx >= 0) size = c.getLong(sIdx)
                    }
                }
            }
            reconciliationProps.step8AProps.onPickRestoreUriForNewBusiness(uri, name, size)
        }
    }

    if (showSwitchFirmSheet) {
        GlassSheet(
            onDismissRequest = { showSwitchFirmSheet = false },
            title = "Switch firm",
            subtitle = "Each firm keeps its own separate data"
        ) {
            companies.forEach { company ->
                val isSelected = company.id == activeCompany?.id
                GlassCardFlat(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    accentTint = if (isSelected) EmeraldPrimary else null,
                    contentPadding = PaddingValues(16.dp),
                    onClick = {
                        onSwitchCompany(company)
                        showSwitchFirmSheet = false
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = company.businessName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${company.stateName} • ${friendlyGstModeLabel(company.gstMode)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Active Firm",
                                tint = EmeraldPrimary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            VanijyaButton(
                text = "Add another firm",
                icon = Icons.Default.AddBusiness,
                onClick = {
                    showSwitchFirmSheet = false
                    showAddBusinessDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            )
            VanijyaButton(
                text = "Restore from backup",
                icon = Icons.Default.Backup,
                isOutlined = true,
                onClick = {
                    showSwitchFirmSheet = false
                    switchFirmRestorePicker.launch(arrayOf("*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "switch_firm_restore_backup_btn"
            )
        }
    }

    // TOP-BAR SHEET 4: Help Sheet (Quick Guide + 4-Step "How backup works")
    if (showHelpSheet) {
        GlassSheet(
            onDismissRequest = { showHelpSheet = false },
            title = "Vanijya Offline Help & Guide",
            subtitle = "100% On-Device Business Management"
        ) {
            GlassCardFlat(cornerRadius = 20.dp) {
                Text(
                    text = "Quick Navigation Guide",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• Bottom Bar: Switch between Dashboard, Billing, Parties, Staff, and Stock.\n" +
                        "• Reports: Open from the Dashboard All Features tile or Avatar menu.\n" +
                        "• Top Bar Gear Icon: Open full Settings from any tab.\n" +
                        "• Role Switching: Add staff users in Settings > Security & Users, then switch roles using their 6-digit PINs.\n" +
                        "• Hide Amounts: Toggle the eye icon in the top bar or in Settings > Security to mask amounts across all tabs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            HowBackupWorksHelpCard()
            Spacer(modifier = Modifier.height(10.dp))
            VanijyaButton(
                text = "Open Searchable Offline Help Centre",
                icon = Icons.Default.Search,
                onClick = {
                    showHelpSheet = false
                    navigateToRoute("help_centre")
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "help_sheet_open_centre_btn"
            )
        }
    }

    // TOP-BAR SHEET 5: About Sheet
    if (showAboutSheet) {
        GlassSheet(
            onDismissRequest = { showAboutSheet = false },
            title = "About Vanijya v1.0.0",
            subtitle = stringResource(R.string.settings_works_offline)
        ) {
            GlassCardFlat(cornerRadius = 20.dp) {
                Text(
                    text = stringResource(R.string.badge_offline_encrypted),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.settings_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Backups are created only on your device and are never uploaded by Vanijya. You are responsible for keeping copies of your .vbk files safe and remembering your backup password.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            VanijyaButton(
                text = "Open Full Settings",
                icon = Icons.Default.Settings,
                onClick = {
                    showAboutSheet = false
                    navigateToRoute("settings")
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Shell-level Restore modal host for Switch Firm / Settings > Firms ("Restore as a new business")
    if (reconciliationProps.step8AProps.restoreState.lockedMode == VbkRestoreMode.NEW_BUSINESS) {
        SharedRestoreFlowModalHost(
            restoreState = reconciliationProps.step8AProps.restoreState,
            isFreshInstall = false,
            hasAppLockConfigured = reconciliationProps.step8AProps.hasAppLockConfigured,
            biometricEnabled = prefs.biometricEnabled,
            onVerifyPin = onVerifyPin,
            onSubmitPassword = reconciliationProps.step8AProps.onSubmitRestorePassword,
            onExecuteRestore = reconciliationProps.step8AProps.onExecuteRestore,
            onCompletePostRestorePinSetup = reconciliationProps.step8AProps.onCompletePostRestorePinSetup,
            onDismiss = reconciliationProps.step8AProps.onDismissRestoreFlow,
            onOpenDashboardAfterRestore = { navigateToTab("home") }
        )
    }

    if (showAddBusinessDialog) {
        var newBizName by remember { mutableStateOf("") }
        var newBizGstin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBusinessDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Add another firm",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newBizName,
                        onValueChange = { newBizName = it },
                        label = { Text("Firm / Business Name") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors()
                    )
                    OutlinedTextField(
                        value = newBizGstin,
                        onValueChange = { newBizGstin = it.uppercase().take(15) },
                        label = { Text("GSTIN (Optional)") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newBizName.isNotBlank()) {
                            onCreateAdditionalCompany(newBizName.trim(), newBizGstin.trim())
                            showAddBusinessDialog = false
                        }
                    }
                ) {
                    Text(
                        text = "Create Firm",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddBusinessDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    if (showSwitchUserPinDialog) {
        var rolePin by remember { mutableStateOf("") }
        var feedback by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showSwitchUserPinDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = "Switch User Role by PIN",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the 6-digit PIN for your Owner account or a user you added in Settings:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = rolePin,
                        onValueChange = {
                            rolePin = it.filter(Char::isDigit).take(6)
                            feedback = null
                        },
                        label = { Text("6-Digit Role PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = vanijyaTextFieldColors()
                    )
                    if (!feedback.isNullOrBlank()) {
                        Text(
                            text = feedback!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = CoralError
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSwitchUserByPin(rolePin) { ok, msg ->
                            if (ok) {
                                showSwitchUserPinDialog = false
                            } else {
                                feedback = msg
                            }
                        }
                    }
                ) {
                    Text(
                        text = "Switch User",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSwitchUserPinDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}

/**
 * Shared Top App Bar rendered across all 5 main tabs (Dashboard, Billing, Parties, Staff, Stock).
 * Single clean row: logo + "Vanijya" + compact firm/role subtitle on left (never cuts off "Vanijya");
 * ONLY four 40dp glass circle icon buttons with 6dp gaps on right: hide-amounts eye, Settings gear,
 * notification bell with badge, and profile avatar.
 */
@Composable
private fun VanijyaMainTopBar(
    subtitle: String,
    hideAmounts: Boolean,
    activeUserName: String,
    onToggleHideAmounts: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAvatarSheet: () -> Unit
) {
    val glass = LocalVanijyaGlass.current
    val bellTint = if (glass.isDark) GoldPrimary else StatusGoldTextLight
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("vanijya_main_top_bar")
    ) {
        val showSubtitle = maxWidth >= 300.dp && subtitle.isNotBlank()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .testTag("top_bar_brand_block")
            ) {
                VanijyaVectorLogoMark(size = 28.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.testTag("top_bar_brand_title")
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(GoldPrimary)
                        )
                    }
                    if (showSubtitle) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("top_bar_active_user_chip")
                        )
                    }
                }
            }

            // ONLY 4 round 40dp glass circle icon buttons with 6dp gaps: Eye, Settings Gear, Bell, Avatar
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("top_bar_actions_row")
            ) {
                // 1. Hide / Show Amounts quick button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(glass.pillFill)
                        .border(1.dp, glass.borderGradientStart, CircleShape)
                        .clickable(onClick = onToggleHideAmounts)
                        .testTag("toggle_hide_amounts_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hideAmounts) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (hideAmounts) "Show Amounts" else "Hide Amounts",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // 2. Settings Gear button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(glass.pillFill)
                        .border(1.dp, glass.borderGradientStart, CircleShape)
                        .clickable(onClick = onOpenSettings)
                        .testTag("top_bar_settings_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = stringResource(R.string.avatar_settings),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // 3. Notification Bell with badge
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(glass.pillFill)
                        .border(1.dp, glass.borderGradientStart, CircleShape)
                        .clickable(onClick = onOpenNotifications)
                        .testTag("dashboard_notification_bell"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notifications & Alerts",
                        tint = bellTint,
                        modifier = Modifier.size(19.dp)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 7.dp, end = 7.dp)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(CoralError)
                    )
                }

                // 4. Profile Avatar (opens menu including Reports, Switch Firm, Backup, Lock, Help, About)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(VioletPrimary, EmeraldPrimary)
                            )
                        )
                        .border(1.dp, glass.borderGradientStart, CircleShape)
                        .clickable(onClick = onOpenAvatarSheet)
                        .testTag("dashboard_profile_avatar"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeUserName.take(2).uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = BrandOnDarkSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleRestrictedAccessScreen(
    moduleTitle: String,
    roleLabel: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
            .testTag("role_restricted_screen"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 24.dp,
            accentTint = CoralError,
            contentPadding = PaddingValues(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Access Restricted",
                    tint = CoralError,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "$moduleTitle Restricted",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Your active role ($roleLabel) does not have permission to open $moduleTitle. Switch to an Owner PIN from the profile menu or ask the Owner to update role permissions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                VanijyaButton(
                    text = "Go Back",
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack,
                    testTag = "role_restricted_back_btn"
                )
            }
        }
    }
}

/**
 * Clean glassmorphic "Coming Soon" screen with module name, icon, details, and both a top-bar Back icon
 * and a primary Back button so unbuilt modules never crash and always navigate back cleanly.
 */
@Composable
fun ComingSoonModuleScreen(
    moduleName: String,
    moduleDetails: String,
    icon: ImageVector,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("coming_soon_screen_$moduleName")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("coming_soon_top_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = moduleName,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
            elevated = true,
            accentTint = VioletPrimary,
            contentPadding = PaddingValues(28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = moduleName,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = GoldPrimary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.coming_soon_badge),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = GoldPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = moduleName,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = moduleDetails,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                VanijyaButton(
                    text = stringResource(R.string.action_back),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    onClick = onBack,
                    testTag = "coming_soon_back_button"
                )
            }
        }
    }
}

@Composable
private fun MoreHubScreen(
    onNavigate: (String) -> Unit
) {
    val modules = listOf(
        MoreMenuItem("sales", stringResource(R.string.more_sales), "Tax Invoices, Estimates, Delivery Challans & Credit Notes", Icons.Default.PointOfSale),
        MoreMenuItem("purchases", stringResource(R.string.more_purchases), "Purchase Bills, Purchase Orders & Debit Notes", Icons.Default.ShoppingCart),
        MoreMenuItem("cash", stringResource(R.string.more_cash_bank), "Cash in Hand, Bank Accounts, UPI & Cheques", Icons.Default.AccountBalanceWallet),
        MoreMenuItem("expenses", stringResource(R.string.more_expenses), "Direct & Indirect Business Expense Vouchers", Icons.Default.Receipt),
        MoreMenuItem("staff", stringResource(R.string.more_staff_payroll), "Daily Attendance, Advances, Salary & PDF Payslips", Icons.Default.Badge),
        MoreMenuItem("gst", stringResource(R.string.more_gst), "Tax Slabs (0% to 40% + Cess), HSN Summary & GSTR", Icons.Default.Percent),
        MoreMenuItem("tax_itr", "Tax and ITR", "Presumptive Tax, Fixed Assets, TDS/TCS, Advance Tax & CA Data", Icons.Default.AccountBalance),
        MoreMenuItem("reports", stringResource(R.string.more_reports), "Daybook, P&L, Balance Sheet, Party Statements & Audit Log", Icons.Default.Assessment),
        MoreMenuItem("backup", stringResource(R.string.more_backup), "Single-file AES-256 Encrypted Archive (.vbk) & Restore", Icons.Default.Backup),
        MoreMenuItem("settings", stringResource(R.string.more_settings), "Appearance, Language, Business Profile, Invoicing, Security & Users", Icons.Default.Settings)
    )

    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("more_hub_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp + navBottomPad),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(title = stringResource(R.string.nav_more))
        }
        items(modules, key = { it.route }) { item ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("more_item_${item.route}"),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(16.dp),
                onClick = { onNavigate(item.route) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            IndigoDeep.copy(alpha = 0.25f),
                                            VioletPrimary.copy(alpha = 0.18f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                        contentDescription = "Open ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
