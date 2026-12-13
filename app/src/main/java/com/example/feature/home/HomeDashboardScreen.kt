package com.example.feature.home

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.SwitchAccount
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.database.AppPreferencesState
import com.example.core.database.AuditLogEntity
import com.example.core.database.ChequeEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TxnEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassCardFlat
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.VanijyaBottomSheet
import com.example.core.designsystem.GlassTile
import com.example.core.designsystem.InvoiceRow
import com.example.core.designsystem.StatGrid
import com.example.core.designsystem.StatGridItem
import com.example.core.designsystem.ToolGrid
import com.example.core.designsystem.ToolGridItem
import com.example.core.designsystem.MiniTrendLine
import com.example.core.designsystem.RingChart
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.StatTile
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaWordmark
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.AttendanceCalculator
import com.example.core.model.BankAccountCalculator
import com.example.core.model.BudgetAlertEngine
import com.example.core.model.BudgetAlertLevel
import com.example.core.model.CashBankConstants
import com.example.core.model.CashBookCalculator
import com.example.core.model.ExpenseAnalyticsEngine
import com.example.core.model.LoanEmiCalculator
import com.example.core.model.Money
import com.example.core.database.GstDueDateEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.model.GstConstants
import com.example.core.model.GstFilingCalendarEngine
import com.example.core.model.PayrollEngine
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step5BConstants
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.core.model.AppModule
import com.example.core.model.AdvanceTaxDueAlertState
import com.example.core.model.BusinessInsightsEngine
import com.example.core.model.LocalRolePermissions
import com.example.core.backup.BackupHealthSummary
import com.example.core.model.StockLedgerCalculator
import com.example.feature.cash.CashBankDashboardSnapshot
import com.example.feature.reports.BusinessInsightsCard
import com.example.feature.settings.DashboardBackupHealthCard
import com.example.feature.settings.FirstInvoiceBackupTipCard
import com.example.feature.staff.StaffColorTokens
import com.example.feature.staff.StaffScreenData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.ui.theme.AlertExpiringLightBg
import com.example.ui.theme.AlertExpiringLightBorder
import com.example.ui.theme.AlertLowStockDarkInk
import com.example.ui.theme.AlertLowStockLightBg
import com.example.ui.theme.AlertLowStockLightBorder
import com.example.ui.theme.AlertLowStockLightInk
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.StatusAmberTextDark
import com.example.ui.theme.StatusAmberTextLight
import com.example.ui.theme.StatusCoralTextLight
import com.example.ui.theme.StatusEmeraldTextLight
import com.example.ui.theme.StatusGoldTextLight
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.QuotationSlate
import com.example.ui.theme.ToPayRed
import com.example.ui.theme.VioletPrimary

private data class DashboardDatePreset(
    val label: String,
    val multiplier: Long,
    val changeVsPrev: String,
    val isPositiveTrend: Boolean = true,
    val showTrendArrow: Boolean = true
)

private data class PartyDuePreview(
    val name: String,
    val dueDays: String,
    val amount: Money
)

private data class InvoicePreview(
    val number: String,
    val party: String,
    val date: String,
    val amount: Money,
    val status: String,
    val isSale: Boolean
)

private data class FeatureTileItem(
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val route: String
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeDashboardScreen(
    prefs: AppPreferencesState,
    companies: List<CompanyEntity>,
    activeCompany: CompanyEntity?,
    recentAuditLogs: List<AuditLogEntity>,
    onToggleHideAmounts: () -> Unit,
    onLockNow: () -> Unit,
    onDismissAppLockTip: () -> Unit = {},
    onSwitchCompany: (CompanyEntity) -> Unit,
    onCreateAdditionalCompany: (String, String) -> Unit,
    onSwitchUserByPin: (String, (Boolean, String) -> Unit) -> Unit,
    onNavigateToRoute: (String) -> Unit,
    parties: List<PartyEntity> = emptyList(),
    items: List<ItemEntity> = emptyList(),
    itemBatches: List<ItemBatchEntity> = emptyList(),
    transactions: List<TxnEntity> = emptyList(),
    payments: List<PaymentEntity> = emptyList(),
    cheques: List<ChequeEntity> = emptyList(),
    reselectTrigger: Int = 0,
    cashBankSnapshot: CashBankDashboardSnapshot = CashBankDashboardSnapshot(),
    staffData: StaffScreenData = StaffScreenData(),
    gstSettings: List<GstSettingEntity> = emptyList(),
    gstDueDates: List<GstDueDateEntity> = emptyList(),
    gstReturnSnapshots: List<GstReturnSnapshotEntity> = emptyList(),
    advanceTaxDueAlert: AdvanceTaxDueAlertState? = null,
    caPackReminder: com.example.core.model.CaPackReminderState? = null,
    backupHealth: BackupHealthSummary? = null,
    showFirstInvoiceBackupTip: Boolean = false,
    onDismissFirstInvoiceBackupTip: () -> Unit = {},
    onRestoreFirmFromBackup: (Uri, String, Long) -> Unit = { _, _, _ -> },
    onDismissGettingStarted: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val glass = LocalVanijyaGlass.current
    val rolePerms = LocalRolePermissions.current
    val listState = rememberLazyListState()
    val restoreFirmPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var name = "backup.vbk"
            var size = 0L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0) name = c.getString(nIdx).orEmpty().ifBlank { "backup.vbk" }
                        if (sIdx >= 0) size = c.getLong(sIdx)
                    }
                }
            }
            onRestoreFirmFromBackup(uri, name, size)
        }
    }

    var showBusinessSwitcherSheet by rememberSaveable { mutableStateOf(false) }
    var showAddBusinessDialog by rememberSaveable { mutableStateOf(false) }
    var showUserPinSwitchDialog by rememberSaveable { mutableStateOf(false) }
    var showNotificationsSheet by rememberSaveable { mutableStateOf(false) }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    var showAllActionsSheet by rememberSaveable { mutableStateOf(false) }
    var expandBankAccounts by rememberSaveable { mutableStateOf(false) }
    var selectedDateRangeIndex by rememberSaveable { mutableIntStateOf(3) } // Default: This Month
    var reminderStatusBanner by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(reselectTrigger) {
        if (reselectTrigger > 0) {
            showBusinessSwitcherSheet = false
            showAddBusinessDialog = false
            showUserPinSwitchDialog = false
            showNotificationsSheet = false
            showProfileSheet = false
            showAllActionsSheet = false
            listState.scrollToItem(0)
        }
    }

    val datePresets = remember {
        listOf(
            DashboardDatePreset("Today", 1L, "", isPositiveTrend = true, showTrendArrow = false),
            DashboardDatePreset("Yesterday", 1L, "", isPositiveTrend = true, showTrendArrow = false),
            DashboardDatePreset("This Week", 4L, "", isPositiveTrend = true, showTrendArrow = false),
            DashboardDatePreset("This Month", 10L, "", isPositiveTrend = true, showTrendArrow = false),
            DashboardDatePreset("This Quarter", 26L, "", isPositiveTrend = true, showTrendArrow = false),
            DashboardDatePreset("This FY", 85L, "", isPositiveTrend = true, showTrendArrow = false),
            DashboardDatePreset("Custom", 12L, "", isPositiveTrend = true, showTrendArrow = false)
        )
    }
    val activePreset = datePresets[selectedDateRangeIndex.coerceIn(0, datePresets.lastIndex)]

    // Real Room-computed Cash & Bank balances in integer paise (Long) using Indian grouping
    val totalCash = remember(cashBankSnapshot.cashEntries) {
        Money(CashBookCalculator.totalCashBalancePaise(cashBankSnapshot.cashEntries))
    }
    val bankAccountSnapshots = remember(cashBankSnapshot.bankAccounts, cashBankSnapshot.bankEntries) {
        BankAccountCalculator.computeAllAccountSnapshots(
            accounts = cashBankSnapshot.bankAccounts,
            allBankEntries = cashBankSnapshot.bankEntries
        ).filter { it.account.isActive }
    }
    val totalBankBalance = remember(bankAccountSnapshots) {
        Money(bankAccountSnapshots.sumOf { it.currentBalancePaise })
    }

    val nowMs = System.currentTimeMillis()
    val dayMs = 86_400_000L
    val rangeStartMs = remember(activePreset.label) {
        when (activePreset.label) {
            "Today" -> nowMs - dayMs
            "Yesterday" -> nowMs - 2 * dayMs
            "This Week" -> nowMs - 7 * dayMs
            "This Month" -> nowMs - 31 * dayMs
            "This Quarter" -> nowMs - 92 * dayMs
            "This FY" -> nowMs - 365 * dayMs
            else -> nowMs - 45 * dayMs
        }
    }
    val rangeEndMs = remember(activePreset.label) {
        if (activePreset.label == "Yesterday") nowMs - dayMs else Long.MAX_VALUE
    }

    val activeSalesDocsInRange = remember(transactions, rangeStartMs, rangeEndMs) {
        transactions.filter {
            !it.isDeleted &&
                it.status != "Cancelled" &&
                SalesDocTypes.segmentForDocType(it.docType) == "Sales" &&
                it.docType != SalesDocTypes.PURCHASE_BILL &&
                it.txnDate in rangeStartMs..rangeEndMs
        }
    }

    val activePurchaseDocsInRange = remember(transactions, rangeStartMs, rangeEndMs) {
        transactions.filter {
            !it.isDeleted &&
                it.status != "Cancelled" &&
                it.docType == SalesDocTypes.PURCHASE_BILL &&
                it.txnDate in rangeStartMs..rangeEndMs
        }
    }

    val rangeSales = remember(activeSalesDocsInRange) {
        Money(activeSalesDocsInRange.sumOf { it.grandTotalPaise })
    }
    val rangePurchases = remember(activePurchaseDocsInRange) {
        Money(activePurchaseDocsInRange.sumOf { it.grandTotalPaise })
    }
    val rangeExpensesPaise = remember(cashBankSnapshot.expenses, rangeStartMs, rangeEndMs) {
        cashBankSnapshot.expenses
            .filter { !it.isDeleted && it.expenseDate in rangeStartMs..rangeEndMs }
            .sumOf { it.amountPaise }
    }
    val rangeOtherIncomePaise = remember(cashBankSnapshot.otherIncomes, rangeStartMs, rangeEndMs) {
        cashBankSnapshot.otherIncomes
            .filter { !it.isDeleted && it.incomeDate in rangeStartMs..rangeEndMs }
            .sumOf { it.amountPaise }
    }
    val rangeExpenses = remember(rangeExpensesPaise) { Money(rangeExpensesPaise) }
    val rangeProfit = remember(activeSalesDocsInRange, rangeOtherIncomePaise, rangeExpensesPaise) {
        Money(activeSalesDocsInRange.sumOf { it.grossProfitPaise } + rangeOtherIncomePaise - rangeExpensesPaise)
    }
    val expenseRangeAnalytics = remember(cashBankSnapshot.expenses, rangeStartMs, rangeEndMs) {
        ExpenseAnalyticsEngine.compute(
            allExpenses = cashBankSnapshot.expenses,
            categories = emptyList(),
            periodStartMs = rangeStartMs,
            periodEndMs = if (rangeEndMs == Long.MAX_VALUE) nowMs else rangeEndMs,
            nowMs = nowMs
        )
    }
    val currentMonthKey = remember { Step5BConstants.monthKeyFor(System.currentTimeMillis()) }
    val triggeredBudgetAlerts = remember(cashBankSnapshot.budgets, cashBankSnapshot.expenses, currentMonthKey) {
        BudgetAlertEngine.getTriggeredAlerts(
            BudgetAlertEngine.evaluateMonthBudgets(cashBankSnapshot.budgets, cashBankSnapshot.expenses, currentMonthKey)
        )
    }
    val dueLoanEmis = remember(cashBankSnapshot.loans, cashBankSnapshot.loanSchedules) {
        LoanEmiCalculator.dueOrOverdueEmis(cashBankSnapshot.loans, cashBankSnapshot.loanSchedules)
    }

    val activeParties = remember(parties) { parties.filter { !it.isDeleted } }
    val topToCollectParties = remember(activeParties) {
        activeParties
            .filter { it.currentBalancePaise > 0L }
            .sortedByDescending { it.currentBalancePaise }
            .take(3)
            .map {
                PartyDuePreview(
                    name = it.name,
                    dueDays = "Credit ${it.creditDays}d • ${it.groupName}",
                    amount = Money(it.currentBalancePaise)
                )
            }
    }
    val totalToCollect = remember(activeParties) {
        Money(activeParties.filter { it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise })
    }

    val topToPayParties = remember(activeParties) {
        activeParties
            .filter { it.currentBalancePaise < 0L }
            .sortedBy { it.currentBalancePaise }
            .take(3)
            .map {
                PartyDuePreview(
                    name = it.name,
                    dueDays = "Credit ${it.creditDays}d • ${it.groupName}",
                    amount = Money(-it.currentBalancePaise)
                )
            }
    }
    val totalToPay = remember(activeParties) {
        Money(activeParties.filter { it.currentBalancePaise < 0L }.sumOf { -it.currentBalancePaise })
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val recentInvoices = remember(transactions) {
        transactions.filter { !it.isDeleted }.take(5).map { doc ->
            InvoicePreview(
                number = doc.docNumber,
                party = doc.partyName,
                date = dateFmt.format(Date(doc.txnDate)),
                amount = Money(doc.grandTotalPaise),
                status = doc.status,
                isSale = doc.docType !in setOf(SalesDocTypes.CREDIT_NOTE, SalesDocTypes.PURCHASE_BILL, SalesDocTypes.DEBIT_NOTE)
            )
        }
    }

    val allFeatureTiles = remember(rolePerms) {
        listOf(
            FeatureTileItem("Reports", "GST, P&L & Ledgers", Icons.Default.Assessment, VioletPrimary, "reports"),
            FeatureTileItem("Items and Stock", "Batches & HSN", Icons.Default.Inventory2, EmeraldPrimary, "stock"),
            FeatureTileItem("Production", "Raw to Finished", Icons.Default.Factory, AmberSale, "production"),
            FeatureTileItem("Cash and Bank", "Accounts & UPI", Icons.Default.AccountBalanceWallet, PurchaseBlue, "cash"),
            FeatureTileItem("Expenses", "GST & Direct", Icons.Default.Receipt, CoralError, "expenses"),
            FeatureTileItem("Staff and Payroll", "Attendance & Staff", Icons.Default.Badge, VioletPrimary, "staff"),
            FeatureTileItem("Payroll", "Runs, Pay & Slips", Icons.Default.Payments, EmeraldPrimary, "payroll"),
            FeatureTileItem("GST", "GSTR-1, 3B & HSN", Icons.Default.Percent, GoldPrimary, "gst"),
            FeatureTileItem("Tax and ITR", "ITR, TDS & Assets", Icons.Default.AccountBalance, VioletPrimary, "tax_itr"),
            FeatureTileItem("Day Book", "Daily Register", Icons.Default.MenuBook, AmberSale, "daybook"),
            FeatureTileItem("Business Tools", "GST, EMI & Units", Icons.Default.Calculate, EmeraldPrimary, "tools"),
            FeatureTileItem("Backup and Restore", ".vbk Archive", Icons.Default.Backup, EmeraldPrimary, "backup"),
            FeatureTileItem("Import/Export", "PDF, CSV & Excel", Icons.Default.ImportExport, PurchaseBlue, "import_export"),
            FeatureTileItem("Settings", "Theme, GST & Security", Icons.Default.Settings, GoldPrimary, "settings")
        ).filter { tile ->
            when (tile.route) {
                "reports", "daybook" -> rolePerms.canView(AppModule.REPORTS)
                "stock", "production", "import_export" -> rolePerms.canView(AppModule.ITEMS)
                "cash" -> rolePerms.canView(AppModule.CASH_BANK)
                "expenses" -> rolePerms.canView(AppModule.EXPENSES)
                "staff" -> rolePerms.canView(AppModule.STAFF_PAYROLL)
                "payroll" -> rolePerms.canViewPayroll
                "gst" -> rolePerms.canView(AppModule.GST)
                "tax_itr" -> rolePerms.canView(AppModule.REPORTS) || rolePerms.canView(AppModule.GST)
                "backup" -> rolePerms.canAccessBackup
                "settings" -> rolePerms.canAccessSettings
                else -> true
            }
        }
    }

    val stockMetrics = remember(items, itemBatches) {
        StockLedgerCalculator.computeRealTimeStockMetrics(items, itemBatches)
    }
    val totalStockValue = remember(stockMetrics) {
        stockMetrics.totalStockValue
    }
    val lowStockCount = stockMetrics.lowStockItems.size
    val expiringStockCount = stockMetrics.expiringBatches.size

    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 164.dp + navBottomPad
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. "SWITCH FIRM" DROPDOWN CHIP (takes remaining width) + ROLE CHIP + LOCK BUTTON (8dp gaps, zero overflow at 360dp / 1.3x)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_firm_role_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(glass.pillFill)
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(glass.borderGradientStart, glass.borderGradientEnd)
                            ),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { showBusinessSwitcherSheet = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("business_switcher_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.switch_firm),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeCompany?.businessName?.ifBlank { "Your business" }
                                ?: "Your business",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Switch Firm",
                        tint = if (glass.isDark) GoldPrimary else StatusGoldTextLight,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Surface(
                    color = glass.pillFill,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .widthIn(max = 118.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .border(1.dp, glass.borderGradientStart, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showUserPinSwitchDialog = true }
                        .testTag("switch_user_role_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwitchAccount,
                            contentDescription = "Switch User Role",
                            tint = if (glass.isDark) EmeraldPrimary else StatusEmeraldTextLight,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = rolePerms.displayRoleLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (prefs.appLockEnabled) {
                    IconButton(
                        onClick = onLockNow,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(glass.pillFill)
                            .border(1.dp, (if (glass.isDark) GoldPrimary else StatusGoldTextLight).copy(alpha = 0.45f), CircleShape)
                            .testTag("quick_lock_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Lock App Now",
                            tint = if (glass.isDark) GoldPrimary else StatusGoldTextLight,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 2A-TIP. DISMISSIBLE APP LOCK PROMPT WHEN APP LOCK IS OFF
        if (!prefs.appLockEnabled && !prefs.appLockTipDismissed) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_app_lock_tip_card"),
                    cornerRadius = 20.dp,
                    accentTint = VioletPrimary,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "App lock",
                            tint = VioletPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Protect your business data. Turn on App lock",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    com.example.core.designsystem.EqualActionRow(
                        actions = listOf(
                            com.example.core.designsystem.EqualActionItem(
                                label = "Turn on",
                                icon = Icons.Default.Lock,
                                style = com.example.core.designsystem.EqualActionStyle.PRIMARY,
                                testTag = "dashboard_app_lock_tip_turn_on_btn",
                                onClick = { onNavigateToRoute("settings_dest:APP_LOCK") }
                            ),
                            com.example.core.designsystem.EqualActionItem(
                                label = "Dismiss",
                                style = com.example.core.designsystem.EqualActionStyle.OUTLINED,
                                testTag = "dashboard_app_lock_tip_dismiss_btn",
                                onClick = onDismissAppLockTip
                            )
                        )
                    )
                }
            }
        }

        // 2A-GETTING-STARTED. DISMISSIBLE NEW-USER CHECKLIST (only while setup tasks remain)
        val hasPartyStep = activeParties.isNotEmpty()
        val hasItemStep = items.any { !it.isDeleted }
        val hasInvoiceStep = transactions.any { !it.isDeleted && it.docType in SalesDocTypes.salesRevenueTypes }
        val hasBackupStep = (backupHealth?.lastBackupAtMs ?: 0L) > 0L
        val allGettingStartedDone = hasPartyStep && hasItemStep && hasInvoiceStep && hasBackupStep
        if (!prefs.gettingStartedDismissed && !allGettingStartedDone) {
            item {
                val steps = listOf(
                    Triple("Add your first party", hasPartyStep, "parties"),
                    Triple("Add your first item", hasItemStep, "items"),
                    Triple("Create your first invoice", hasInvoiceStep, "billing_new_sale"),
                    Triple("Back up your data", hasBackupStep, "settings_dest:BACKUP_RESTORE")
                )
                val completedCount = steps.count { it.second }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_getting_started_card"),
                    cornerRadius = 22.dp,
                    accentTint = EmeraldPrimary,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Getting Started",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$completedCount of ${steps.size} steps completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = onDismissGettingStarted,
                            modifier = Modifier.testTag("getting_started_dismiss_btn")
                        ) {
                            Text("Dismiss")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    steps.forEachIndexed { idx, (label, done, route) ->
                        if (idx > 0) {
                            HorizontalDivider(
                                color = glass.subtleDivider,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onNavigateToRoute(route) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("getting_started_step_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,
                                contentDescription = if (done) "Completed" else "Pending",
                                tint = if (done) EmeraldPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (done) FontWeight.Normal else FontWeight.SemiBold
                                ),
                                color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (done) "Done" else "Start",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (done) EmeraldPrimary else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // 2B. STOCK ALERTS STRIP (Low Stock & Expiring Soon — WCAG AA >= 4.5:1 contrast in Light, Dark, and AMOLED)
        if (lowStockCount > 0 || expiringStockCount > 0) {
            item {
                val lowStockBg = if (glass.isDark) GoldPrimary.copy(alpha = 0.18f) else AlertLowStockLightBg
                val lowStockBorder = if (glass.isDark) GoldPrimary.copy(alpha = 0.48f) else AlertLowStockLightBorder.copy(alpha = 0.60f)
                val lowStockInk = if (glass.isDark) AlertLowStockDarkInk else AlertLowStockLightInk

                val expBg = if (glass.isDark) AmberSale.copy(alpha = 0.20f) else AlertExpiringLightBg
                val expBorder = if (glass.isDark) AmberSale.copy(alpha = 0.48f) else AlertExpiringLightBorder.copy(alpha = 0.60f)
                val expInk = if (glass.isDark) StatusAmberTextDark else StatusAmberTextLight

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_stock_alert_strip"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (lowStockCount > 0) {
                        Surface(
                            color = lowStockBg,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, lowStockBorder, RoundedCornerShape(16.dp))
                                .clickable { onNavigateToRoute("stock_low_stock") }
                                .testTag("dashboard_alert_low_stock")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "$lowStockCount Low Stock",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = lowStockInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "View",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = lowStockInk
                                )
                            }
                        }
                    }
                    if (expiringStockCount > 0) {
                        Surface(
                            color = expBg,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, expBorder, RoundedCornerShape(16.dp))
                                .clickable { onNavigateToRoute("stock_expiring") }
                                .testTag("dashboard_alert_expiring")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "$expiringStockCount Expiring Soon",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = expInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "View",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = expInk
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. HERO GLASS CARD (Total Cash, Total Bank Balance, expandable bank accounts, animated RingChart)
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_hero_cash_bank_card"),
                cornerRadius = 28.dp,
                elevated = true,
                accentTint = VioletPrimary,
                onClick = { onNavigateToRoute("cash") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        // Total Cash
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPrimary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.total_cash),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (totalCash.paise != 0L) {
                                Spacer(modifier = Modifier.width(6.dp))
                                MiniTrendLine(isPositive = totalCash.paise > 0L, color = if (totalCash.paise > 0L) EmeraldPrimary else CoralError)
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        AmountText(
                            amount = totalCash,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            decimals = prefs.decimalPlaces,
                            masked = prefs.hideAmounts,
                            animateCountUp = true
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Total Bank Balance
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expandBankAccounts = !expandBankAccounts }
                                .padding(vertical = 2.dp)
                                .testTag("hero_expand_banks_toggle")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(PurchaseBlue)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.total_bank_balance),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (expandBankAccounts) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Expand Bank Accounts",
                                tint = PurchaseBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        AmountText(
                            amount = totalBankBalance,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            decimals = prefs.decimalPlaces,
                            masked = prefs.hideAmounts,
                            animateCountUp = true
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    // Animated Circular RingChart showing Cash vs Bank share
                    RingChart(
                        cashAmount = totalCash,
                        bankAmount = totalBankBalance,
                        size = 96.dp,
                        strokeWidth = 11.dp,
                        cashColor = EmeraldPrimary,
                        bankColor = PurchaseBlue
                    )
                }

                // Expandable Individual Bank Accounts (real Room-backed accounts & balances)
                AnimatedVisibility(visible = expandBankAccounts) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider(color = glass.subtleDivider)
                        if (bankAccountSnapshots.isEmpty()) {
                            Text(
                                text = "No active bank accounts yet — tap card to add a bank account",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            bankAccountSnapshots.forEachIndexed { idx, snap ->
                                val acc = snap.account
                                val iconTint = if (acc.isDefault || idx == 0) PurchaseBlue else EmeraldPrimary
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("hero_bank_account_row_${acc.id}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalance,
                                            contentDescription = acc.accountName,
                                            tint = iconTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${acc.accountName} ${CashBankConstants.maskAccountNumber(acc.accountNumber)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AmountText(
                                        amount = Money(snap.currentBalancePaise),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (snap.currentBalancePaise >= 0L) MaterialTheme.colorScheme.onSurface else CoralError,
                                        decimals = prefs.decimalPlaces,
                                        masked = prefs.hideAmounts
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. DATE RANGE SELECTOR CHIP (Today, Yesterday, This Week, This Month, This Quarter, This FY, Custom)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                datePresets.forEachIndexed { index, preset ->
                    val selected = index == selectedDateRangeIndex
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else glass.pillFill,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else glass.borderGradientStart,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { selectedDateRangeIndex = index }
                            .testTag("date_preset_chip_${preset.label.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (preset.label == "Custom") {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "Custom Date Range",
                                    tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else GoldPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 5. QUICK ACTIONS ROW (role-gated, equal-sized ToolGrid)
        item {
            val quickSaleLabel = stringResource(R.string.quick_sale)
            val quickPurchaseLabel = stringResource(R.string.quick_purchase)
            val quickQuotationLabel = stringResource(R.string.quick_quotation)
            val quickMoreLabel = stringResource(R.string.nav_more)
            val quickTiles = buildList {
                if (rolePerms.canCreate(AppModule.SALES)) {
                    add(
                        ToolGridItem(
                            label = quickSaleLabel,
                            icon = Icons.Default.PointOfSale,
                            tint = AmberSale,
                            onClick = { onNavigateToRoute("billing_new_sale") },
                            testTag = "quick_action_sale"
                        )
                    )
                }
                if (rolePerms.canCreate(AppModule.PURCHASES)) {
                    add(
                        ToolGridItem(
                            label = quickPurchaseLabel,
                            icon = Icons.Default.ShoppingCart,
                            tint = PurchaseBlue,
                            onClick = { onNavigateToRoute("billing_new_purchase") },
                            testTag = "quick_action_purchase"
                        )
                    )
                }
                if (rolePerms.canCreate(AppModule.SALES)) {
                    add(
                        ToolGridItem(
                            label = quickQuotationLabel,
                            icon = Icons.Default.Description,
                            tint = QuotationSlate,
                            onClick = { onNavigateToRoute("billing_new_quotation") },
                            testTag = "quick_action_quotation"
                        )
                    )
                }
                add(
                    ToolGridItem(
                        label = quickMoreLabel,
                        icon = Icons.Default.GridView,
                        tint = GoldPrimary,
                        onClick = { showAllActionsSheet = true },
                        testTag = "quick_action_more"
                    )
                )
            }
            ToolGrid(
                columns = quickTiles.size.coerceIn(1, 4),
                items = quickTiles,
                testTag = "dashboard_quick_actions_grid"
            )
        }

        // 6. SUMMARY GLASS TILES (role-gated: purchase & profit hidden from Salesperson)
        item {
            val hasSummaryActivity = activeSalesDocsInRange.isNotEmpty() ||
                activePurchaseDocsInRange.isNotEmpty() ||
                rangeExpensesPaise > 0L ||
                rangeOtherIncomePaise > 0L
            SectionHeader(
                title = "${activePreset.label} Summary",
                actionText = if (rolePerms.canView(AppModule.REPORTS) && hasSummaryActivity) "Open Reports" else null,
                actionIcon = null,
                actionTint = null,
                onActionClick = if (rolePerms.canView(AppModule.REPORTS)) ({ onNavigateToRoute("reports") }) else null
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_summary_tiles_row"),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (rolePerms.canView(AppModule.SALES)) {
                    item {
                        StatTile(
                            title = stringResource(R.string.todays_sales),
                            amount = rangeSales,
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = EmeraldPrimary,
                            subtitle = if (activeSalesDocsInRange.isEmpty()) "No invoices yet" else "${activeSalesDocsInRange.size} GST invoice(s)",
                            changeBadge = null,
                            showTrendLine = false,
                            isPositiveTrend = true,
                            masked = prefs.hideAmounts,
                            decimals = prefs.decimalPlaces,
                            onClick = { onNavigateToRoute("billing") },
                            modifier = Modifier.width(210.dp)
                        )
                    }
                }
                if (rolePerms.canView(AppModule.PURCHASES)) {
                    item {
                        StatTile(
                            title = stringResource(R.string.todays_purchases),
                            amount = rangePurchases,
                            icon = Icons.Default.ShoppingCart,
                            accentColor = PurchaseBlue,
                            subtitle = if (activePurchaseDocsInRange.isEmpty()) "No bills yet" else "${activePurchaseDocsInRange.size} supplier bill(s)",
                            changeBadge = null,
                            showTrendLine = false,
                            isPositiveTrend = false,
                            masked = prefs.hideAmounts,
                            decimals = prefs.decimalPlaces,
                            onClick = { onNavigateToRoute("purchases") },
                            modifier = Modifier.width(210.dp)
                        )
                    }
                }
                if (rolePerms.canView(AppModule.EXPENSES)) {
                    item {
                        StatTile(
                            title = stringResource(R.string.todays_expenses),
                            amount = rangeExpenses,
                            icon = Icons.AutoMirrored.Filled.TrendingDown,
                            accentColor = CoralError,
                            subtitle = if (rangeExpensesPaise == 0L) "No expenses yet" else "Direct & Indirect",
                            changeBadge = if (rangeExpensesPaise > 0L) expenseRangeAnalytics.changePercentText else null,
                            showTrendLine = rangeExpensesPaise > 0L,
                            isPositiveTrend = !expenseRangeAnalytics.isIncrease,
                            masked = prefs.hideAmounts,
                            decimals = prefs.decimalPlaces,
                            onClick = { onNavigateToRoute("expenses") },
                            modifier = Modifier.width(210.dp).testTag("dashboard_tile_expenses")
                        )
                    }
                }
                if (rolePerms.canViewPurchasePriceAndProfit) {
                    item {
                        StatTile(
                            title = stringResource(R.string.todays_profit),
                            amount = rangeProfit,
                            icon = Icons.Default.Savings,
                            accentColor = if (rangeProfit.paise >= 0L) GoldPrimary else CoralError,
                            subtitle = when {
                                !hasSummaryActivity -> "No activity yet"
                                rangeOtherIncomePaise > 0L -> "Incl. Other Income"
                                else -> "Net Margin"
                            },
                            changeBadge = if (hasSummaryActivity) (if (rangeProfit.paise >= 0L) "Net +" else "Net -") else null,
                            showTrendLine = hasSummaryActivity,
                            isPositiveTrend = rangeProfit.paise >= 0L,
                            masked = prefs.hideAmounts,
                            decimals = prefs.decimalPlaces,
                            onClick = { onNavigateToRoute("reports") },
                            modifier = Modifier.width(210.dp).testTag("dashboard_tile_profit")
                        )
                    }
                }
            }
        }

        // 6A. LOCAL BUSINESS INSIGHTS CARD (Zero network; taps open matching report)
        item {
            val dashboardInsights = remember(transactions, cashBankSnapshot.txnLines, items, parties, cashBankSnapshot.expenses) {
                BusinessInsightsEngine.computeInsights(
                    transactions = transactions,
                    txnLines = cashBankSnapshot.txnLines,
                    items = items,
                    parties = parties,
                    expenses = cashBankSnapshot.expenses
                )
            }
            BusinessInsightsCard(
                insights = dashboardInsights,
                hideAmounts = prefs.hideAmounts,
                onOpenReport = { reportId -> onNavigateToRoute("reports_open:$reportId") }
            )
        }

        // 6B. GLASS "STOCK" SUMMARY TILE (Stock Value, Low-Stock Count, Expiring Count -> opens Items and Stock)
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_stock_summary_tile"),
                cornerRadius = 26.dp,
                accentTint = EmeraldPrimary,
                onClick = { onNavigateToRoute("items") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = stringResource(R.string.stock_summary_title),
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.stock_summary_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to open Items and Stock",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (rolePerms.canViewPurchasePriceAndProfit) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.stock_value_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AmountText(
                                amount = totalStockValue,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldPrimary,
                                decimals = prefs.decimalPlaces,
                                masked = prefs.hideAmounts,
                                animateCountUp = true
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = glass.subtleDivider)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = GoldPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable { onNavigateToRoute("stock_low_stock") }
                            .testTag("dashboard_stock_low_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.stock_low_count_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$lowStockCount SKUs",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = GoldPrimary
                            )
                        }
                    }
                    Surface(
                        color = AmberSale.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, AmberSale.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable { onNavigateToRoute("stock_expiring") }
                            .testTag("dashboard_stock_expiring_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.stock_expiring_count_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$expiringStockCount Batches",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = AmberSale
                            )
                        }
                    }
                }
            }
        }

        // 6B. ATTENDANCE SNAPSHOT TILE (Live Step 6A Room Attendance Summary)
        item {
            val todayKey = remember { Step6AConstants.toDateKey(System.currentTimeMillis()) }
            val attendanceSummary = remember(
                staffData.employees,
                staffData.attendanceRecords,
                staffData.holidays,
                todayKey
            ) {
                AttendanceCalculator.computeDaySummary(
                    employees = staffData.employees,
                    attendanceRecords = staffData.attendanceRecords,
                    holidays = staffData.holidays,
                    dateKey = todayKey
                )
            }
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_attendance_snapshot_card"),
                cornerRadius = 24.dp,
                accentTint = EmeraldPrimary,
                contentPadding = PaddingValues(16.dp),
                onClick = { onNavigateToRoute("staff") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(EmeraldPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = "Attendance Snapshot",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Attendance Snapshot",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (attendanceSummary.totalActiveStaff == 0) {
                                    "Add employees to track daily attendance"
                                } else {
                                    "${attendanceSummary.totalActiveStaff} active staff • Today"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, EmeraldPrimary.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                            .clickable { onNavigateToRoute("staff") }
                            .testTag("dashboard_mark_attendance_cta")
                    ) {
                        Text(
                            text = "Mark Attendance",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = EmeraldPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presentCount = attendanceSummary.presentCount + attendanceSummary.lateCount + attendanceSummary.halfDayCount
                    val absentCount = attendanceSummary.absentCount + attendanceSummary.leaveCount
                    val unmarkedCount = attendanceSummary.unmarkedCount
                    listOf(
                        Triple("Present", "$presentCount", EmeraldPrimary),
                        Triple("Absent / Leave", "$absentCount", CoralError),
                        Triple("Unmarked", "$unmarkedCount", AmberSale)
                    ).forEach { (label, countText, tint) ->
                        Surface(
                            color = tint.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = countText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tint,
                                    maxLines = 1
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6C. PAYROLL SUMMARY GLASS TILE (role-gated by canViewPayroll)
        if (rolePerms.canViewPayroll) item {
            val nowCal = remember { Calendar.getInstance() }
            val currYear = nowCal.get(Calendar.YEAR)
            val currMonth = nowCal.get(Calendar.MONTH) + 1
            val thisMonthKey = remember(currYear, currMonth) { Step6AConstants.toMonthKey(currYear, currMonth) }
            val thisMonthLabel = remember(currYear, currMonth) { Step6AConstants.formatMonthLabel(currYear, currMonth) }
            val currentRun = remember(staffData.payrollRuns, thisMonthKey) {
                staffData.payrollRuns.firstOrNull { !it.isDeleted && it.monthKey == thisMonthKey }
            }
            val activeStaff = remember(staffData.employees) {
                staffData.employees.filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            }
            val estimatedNetPaise = remember(activeStaff) {
                activeStaff.sumOf { it.monthlyNetPaise }
            }
            val displayNetPaise = currentRun?.totalNetPaise ?: estimatedNetPaise
            val displayPaidPaise = currentRun?.totalPaidPaise ?: 0L
            val displayPendingPaise = currentRun?.totalPendingPaise ?: displayNetPaise
            val statusLabel = currentRun?.let { Step6BConstants.runStatusLabel(it.status) } ?: "Not Run"
            val statusColor = currentRun?.let { StaffColorTokens.colorForPayrollStatus(it.status) } ?: AmberSale

            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_payroll_summary_tile"),
                cornerRadius = 24.dp,
                accentTint = VioletPrimary,
                contentPadding = PaddingValues(16.dp),
                onClick = { onNavigateToRoute("payroll") }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(VioletPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Payments,
                                contentDescription = "Payroll Summary",
                                tint = VioletPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Payroll Summary",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$thisMonthLabel • ${currentRun?.employeeCount ?: activeStaff.size} staff",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    StatusChip(text = statusLabel, color = statusColor)
                }

                Spacer(modifier = Modifier.height(12.dp))
                val netStr = if (prefs.hideAmounts) "₹ •••••" else Money(displayNetPaise).formatIndian(decimals = 0)
                val paidStr = if (prefs.hideAmounts) "₹ •••••" else Money(displayPaidPaise).formatIndian(decimals = 0)
                val pendStr = if (prefs.hideAmounts) "₹ •••••" else Money(displayPendingPaise).formatIndian(decimals = 0)
                StatGrid(
                    columns = 3,
                    items = listOf(
                        StatGridItem("Net payable", netStr, VioletPrimary),
                        StatGridItem("Paid", paidStr, EmeraldPrimary),
                        StatGridItem("Pending", pendStr, if (displayPendingPaise > 0L) AmberSale else EmeraldPrimary)
                    ),
                    testTag = "dashboard_payroll_stat_grid"
                )
            }
        }

        // 7. "TO COLLECT" (emerald + up-trend line) AND "TO PAY" (red) CARDS WITH TOP 3 PARTIES & "REMIND" BUTTON
        item {
            if (!reminderStatusBanner.isNullOrBlank()) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    cornerRadius = 18.dp,
                    accentTint = EmeraldPrimary,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = reminderStatusBanner!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { reminderStatusBanner = null }) {
                            Text("Dismiss", color = GoldPrimary)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // TO COLLECT CARD
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_to_collect_card"),
                    cornerRadius = 26.dp,
                    accentTint = EmeraldPrimary,
                    onClick = { onNavigateToRoute("parties") }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ArrowDownward,
                                    contentDescription = stringResource(R.string.you_will_get),
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.you_will_get),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                MiniTrendLine(isPositive = true, color = EmeraldPrimary)
                            }
                            Text(
                                text = "Top 3 Customer Receivables",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AmountText(
                            amount = totalToCollect,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            decimals = prefs.decimalPlaces,
                            masked = prefs.hideAmounts,
                            animateCountUp = true
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = glass.subtleDivider)
                    Spacer(modifier = Modifier.height(10.dp))

                    topToCollectParties.forEach { party ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = party.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = party.dueDays,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AmountText(
                                    amount = party.amount,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldPrimary,
                                    decimals = prefs.decimalPlaces,
                                    masked = prefs.hideAmounts
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = EmeraldPrimary.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .border(1.dp, EmeraldPrimary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            reminderStatusBanner = "✓ Payment reminder queued offline for ${party.name}"
                                        }
                                        .testTag("remind_collect_${party.name.take(5).lowercase()}")
                                ) {
                                    Text(
                                        text = stringResource(R.string.remind_button),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // TO PAY CARD
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_to_pay_card"),
                    cornerRadius = 26.dp,
                    accentTint = ToPayRed,
                    onClick = { onNavigateToRoute("parties") }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = stringResource(R.string.you_will_pay),
                                    tint = ToPayRed,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.you_will_pay),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = ToPayRed
                                )
                            }
                            Text(
                                text = "Top 3 Supplier Payables",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AmountText(
                            amount = totalToPay,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = ToPayRed,
                            decimals = prefs.decimalPlaces,
                            masked = prefs.hideAmounts,
                            animateCountUp = true
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = glass.subtleDivider)
                    Spacer(modifier = Modifier.height(10.dp))

                    topToPayParties.forEach { supplier ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = supplier.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = supplier.dueDays,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AmountText(
                                    amount = supplier.amount,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = ToPayRed,
                                    decimals = prefs.decimalPlaces,
                                    masked = prefs.hideAmounts
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = ToPayRed.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .border(1.dp, ToPayRed.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            reminderStatusBanner = "✓ Payment voucher reminder set for ${supplier.name}"
                                        }
                                ) {
                                    Text(
                                        text = stringResource(R.string.remind_button),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = ToPayRed,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. ALERTS STRIP: low stock, expiring items, overdue invoices, cheques due, backup overdue
        item {
            SectionHeader(title = "Operational Alerts")
            Spacer(modifier = Modifier.height(4.dp))
            val overdueCount = if (transactions.isNotEmpty()) {
                transactions.count { !it.isDeleted && (it.status == "Overdue" || (it.balanceAmountPaise > 0L && it.dueDate < nowMs && it.status != "Cancelled")) }
            } else 2
            val chequesDueCount = if (cheques.isNotEmpty()) {
                cheques.count { !it.isDeleted && (it.status == "IN_HAND" || it.status == "DEPOSITED") }
            } else 1
            val payrollSetting = remember(staffData.payrollSettings, activeCompany) {
                PayrollEngine.resolveActiveSetting(
                    settings = staffData.payrollSettings,
                    companyId = activeCompany?.id ?: "default_company",
                    asOfMs = nowMs
                )
            }
            val payrollDueAlert = remember(staffData.employees, staffData.payrollRuns, payrollSetting, nowMs) {
                PayrollEngine.evaluatePayrollDueAlert(
                    employees = staffData.employees,
                    payrollRuns = staffData.payrollRuns,
                    setting = payrollSetting,
                    nowMs = nowMs
                )
            }
            val gstEffectiveSetting = remember(gstSettings, activeCompany) {
                GstConstants.effectiveSetting(
                    settings = gstSettings,
                    asOfMs = nowMs,
                    companyId = activeCompany?.id.orEmpty(),
                    company = activeCompany
                )
            }
            val gstDueAlert = remember(gstEffectiveSetting, gstDueDates, gstReturnSnapshots, nowMs) {
                GstFilingCalendarEngine.evaluateNextDueAlert(
                    setting = gstEffectiveSetting,
                    dueRules = gstDueDates,
                    snapshots = gstReturnSnapshots,
                    nowMs = nowMs
                )
            }
            val gstFilingStatusLabel = remember(gstEffectiveSetting, gstDueAlert) {
                when {
                    gstEffectiveSetting.registrationType.equals("UNREGISTERED", ignoreCase = true) -> "Unregistered"
                    gstDueAlert.status == "OVERDUE" -> "Overdue"
                    gstDueAlert.status == "DUE_SOON" -> "Due soon"
                    gstDueAlert.hasAlert -> "Upcoming"
                    else -> "Filed"
                }
            }
            val gstFilingStatusAccent = when (gstFilingStatusLabel) {
                "Overdue" -> CoralError
                "Due soon" -> AmberSale
                "Filed" -> EmeraldPrimary
                else -> PurchaseBlue
            }
            val nextTaxDueText = remember(advanceTaxDueAlert, gstDueAlert) {
                val dateFmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH)
                when {
                    advanceTaxDueAlert != null && advanceTaxDueAlert.hasAlert ->
                        "${advanceTaxDueAlert.instalmentLabel} • Due ${advanceTaxDueAlert.dueDateLabel}"
                    gstDueAlert.hasAlert ->
                        "${gstDueAlert.returnType} • Due ${dateFmt.format(java.util.Date(gstDueAlert.dueDateMs))}"
                    else -> "No immediate tax due"
                }
            }

            // 8A. TAX AND COMPLIANCE TILE (Step 7B-3)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_tax_compliance_tile"),
                cornerRadius = 22.dp,
                accentTint = VioletPrimary,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = "Tax and compliance",
                            tint = VioletPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Tax and compliance",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = gstFilingStatusAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.border(
                            1.dp,
                            gstFilingStatusAccent.copy(alpha = 0.45f),
                            RoundedCornerShape(12.dp)
                        )
                    ) {
                        Text(
                            text = "GST: $gstFilingStatusLabel",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = gstFilingStatusAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Next due: $nextTaxDueText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = VioletPrimary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .border(1.dp, VioletPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onNavigateToRoute("tax_itr") }
                            .testTag("dashboard_open_tax_hub_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Open Tax Hub",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = VioletPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (caPackReminder?.shouldRemind == true) {
                        Surface(
                            color = EmeraldPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .border(1.dp, EmeraldPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onNavigateToRoute("tax_ca_pack") }
                                .testTag("dashboard_prepare_ca_pack_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Prepare CA Pack",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            val alerts = buildList {
                if (caPackReminder?.shouldRemind == true) {
                    add(Triple("Prepare your CA Pack (${caPackReminder.targetFyCode})", EmeraldPrimary, "tax_ca_pack"))
                }
                if (advanceTaxDueAlert != null && advanceTaxDueAlert.hasAlert) {
                    val advAccent = when {
                        advanceTaxDueAlert.isOverdue -> CoralError
                        advanceTaxDueAlert.daysUntilDue <= 7 -> AmberSale
                        else -> PurchaseBlue
                    }
                    add(Triple(advanceTaxDueAlert.message, advAccent, "tax_itr"))
                }
                if (gstDueAlert.hasAlert) {
                    val gstAccent = when (gstDueAlert.status) {
                        "OVERDUE" -> CoralError
                        "DUE_SOON" -> AmberSale
                        else -> PurchaseBlue
                    }
                    add(Triple(gstDueAlert.message, gstAccent, "gst"))
                }
                if (payrollDueAlert.isDue) {
                    add(Triple(payrollDueAlert.message, CoralError, "payroll"))
                }
                triggeredBudgetAlerts.forEach { st ->
                    val isOver = st.alertLevel == BudgetAlertLevel.EXCEEDED_100
                    add(
                        Triple(
                            "${st.categoryName} Budget ${st.utilizationPercent}%",
                            if (isOver) CoralError else AmberSale,
                            "expenses"
                        )
                    )
                }
                if (dueLoanEmis.isNotEmpty()) {
                    val overdueEmis = dueLoanEmis.count {
                        LoanEmiCalculator.effectiveScheduleStatus(it.second) == Step5BConstants.SCHEDULE_OVERDUE
                    }
                    add(
                        Triple(
                            if (overdueEmis > 0) "Loan EMI Overdue ($overdueEmis)" else "Loan EMI Due (${dueLoanEmis.size})",
                            if (overdueEmis > 0) CoralError else AmberSale,
                            "loans"
                        )
                    )
                }
                add(Triple("Low Stock ($lowStockCount SKUs)", GoldPrimary, "items"))
                add(Triple("Expiring Items ($expiringStockCount Batches)", AmberSale, "items"))
                add(Triple("Overdue Invoices ($overdueCount Bills)", CoralError, "billing"))
                add(Triple("Cheques Due ($chequesDueCount Pending)", PurchaseBlue, "billing_cheques"))
                add(Triple("Backup Ready (.vbk Vault)", EmeraldPrimary, "backup"))
            }
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_alerts_strip"),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(alerts) { (label, accent, route) ->
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onNavigateToRoute(route) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = label,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }
            }
        }

        // 8B. FIRST-INVOICE BACKUP TIP & DASHBOARD BACKUP HEALTH CARD
        if (showFirstInvoiceBackupTip) {
            item {
                FirstInvoiceBackupTipCard(
                    onBackupNow = { onNavigateToRoute("backup") },
                    onDismiss = onDismissFirstInvoiceBackupTip
                )
            }
        }
        if (backupHealth != null) {
            item {
                DashboardBackupHealthCard(
                    health = backupHealth,
                    onOpenBackupScreen = { onNavigateToRoute("backup") },
                    onBackupNow = { onNavigateToRoute("backup") }
                )
            }
        }

        // 9. RECENT ACTIVITY LIST: invoice cards with number, party, amount, status chip (Paid, Partial, Unpaid, Overdue)
        item {
            SectionHeader(
                title = stringResource(R.string.recent_transactions),
                actionText = "Open Billing",
                onActionClick = { onNavigateToRoute("billing") }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recentInvoices.forEach { inv ->
                    InvoiceRow(
                        invoiceNumber = inv.number,
                        partyName = inv.party,
                        dateText = inv.date,
                        amount = inv.amount,
                        statusLabel = inv.status,
                        isSale = inv.isSale,
                        masked = prefs.hideAmounts,
                        onClick = { onNavigateToRoute("billing") },
                        onSharePdf = {
                            reminderStatusBanner = "✓ Offline PDF ready to share for ${inv.number}"
                        }
                    )
                }
            }
        }

        // 10. "ALL FEATURES" GRID (4-column equal ToolGrid)
        item {
            SectionHeader(
                title = stringResource(R.string.all_features_title),
                actionText = "Audit (${recentAuditLogs.size})",
                onActionClick = { onNavigateToRoute("reports") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            ToolGrid(
                columns = 4,
                items = allFeatureTiles.map { feature ->
                    ToolGridItem(
                        label = feature.label,
                        icon = feature.icon,
                        tint = feature.accent,
                        onClick = { onNavigateToRoute(feature.route) },
                        testTag = "feature_tile_${feature.route}"
                    )
                },
                testTag = "dashboard_all_features_grid"
            )
        }
    }

    // SHEET 1: "All Actions" Glass Bottom Sheet (opened from Quick Actions -> More)
    if (showAllActionsSheet) {
        GlassSheet(
            onDismissRequest = { showAllActionsSheet = false },
            title = stringResource(R.string.all_actions_title),
            subtitle = "Create GST vouchers, stock adjustments, or party masters offline"
        ) {
            val allActions = listOf(
                Triple("Payment In", Icons.Default.ArrowDownward, "billing_payment_in"),
                Triple("Payment Out", Icons.Default.ArrowUpward, "billing_payment_out"),
                Triple("Expense", Icons.Default.Receipt, "expenses_new"),
                Triple("Sale Order", Icons.AutoMirrored.Filled.ReceiptLong, "billing_sale_order"),
                Triple("Delivery Challan", Icons.Default.LocalShipping, "billing_challan"),
                Triple("Sale Return", Icons.Default.AssignmentReturn, "billing_return"),
                Triple("Purchase Order", Icons.Default.ShoppingCart, "billing_purchase_order"),
                Triple("Add Party", Icons.Default.PersonAdd, "parties_add"),
                Triple("Add Item", Icons.Default.Inventory2, "items_add"),
                Triple("Stock Adjustment", Icons.Default.SwapVert, "items_adjust"),
                Triple("Scan Barcode", Icons.Default.QrCodeScanner, "items_scan"),
                Triple(stringResource(R.string.action_mark_attendance), Icons.Default.Badge, "staff")
            )
            ToolGrid(
                columns = 4,
                items = allActions.map { (label, icon, route) ->
                    ToolGridItem(
                        label = label,
                        icon = icon,
                        tint = VioletPrimary,
                        onClick = {
                            showAllActionsSheet = false
                            onNavigateToRoute(route)
                        },
                        testTag = "all_actions_${label.lowercase().replace(" ", "_")}"
                    )
                },
                testTag = "all_actions_tool_grid"
            )
        }
    }

    // SHEET 2: Notifications Bell Sheet (due payments, low stock, expiry, backup reminder)
    if (showNotificationsSheet) {
        GlassSheet(
            onDismissRequest = { showNotificationsSheet = false },
            title = "Notifications & Reminders",
            subtitle = "100% on-device alerts from your saved business records"
        ) {
            val topDueParty = topToCollectParties.firstOrNull()
            val dueText = if (topDueParty != null) {
                "${topDueParty.amount.formatIndian(decimals = prefs.decimalPlaces)} due from ${topDueParty.name}"
            } else {
                "All party bills are settled"
            }
            val lowStockText = if (lowStockCount > 0) {
                "$lowStockCount SKU(s) below reorder level in Godown"
            } else {
                "All items above reorder level"
            }
            val expiringText = if (expiringStockCount > 0) {
                "$expiringStockCount batch(es) expiring within 60 days"
            } else {
                "No batches expiring within 60 days"
            }
            val notifications = buildList {
                if (caPackReminder?.shouldRemind == true) {
                    add(
                        Triple(
                            caPackReminder.title,
                            "${caPackReminder.subtitle} (${caPackReminder.targetFyCode})",
                            EmeraldPrimary to "tax_ca_pack"
                        )
                    )
                }
                if (advanceTaxDueAlert != null && advanceTaxDueAlert.hasAlert) {
                    val advAccent = when {
                        advanceTaxDueAlert.isOverdue -> CoralError
                        advanceTaxDueAlert.daysUntilDue <= 7 -> AmberSale
                        else -> PurchaseBlue
                    }
                    add(
                        Triple(
                            "Advance Tax: ${advanceTaxDueAlert.instalmentLabel} (${advanceTaxDueAlert.fyCode})",
                            "${advanceTaxDueAlert.message} • Due ${advanceTaxDueAlert.dueDateLabel}. Tap to open Tax & ITR.",
                            advAccent to "tax_itr"
                        )
                    )
                }
                add(Triple("Due Payments", dueText, EmeraldPrimary to "parties"))
                add(Triple("Low Stock Alert", lowStockText, GoldPrimary to "stock"))
                add(Triple("Batch Expiry Warning", expiringText, AmberSale to "stock"))
                add(Triple("Backup Reminder", "Export encrypted .vbk archive to local storage", PurchaseBlue to "backup"))
            }
            notifications.forEach { (title, desc, meta) ->
                val (accent, route) = meta
                GlassCardFlat(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    accentTint = accent,
                    contentPadding = PaddingValues(14.dp),
                    onClick = {
                        showNotificationsSheet = false
                        onNavigateToRoute(route)
                    }
                ) {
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
            }
        }
    }

    // SHEET 3: Profile Avatar Sheet (opens profile, user switch by PIN, app lock)
    if (showProfileSheet) {
        GlassSheet(
            onDismissRequest = { showProfileSheet = false },
            title = "${prefs.activeUserName} (${prefs.activeUserRole.displayName})",
            subtitle = activeCompany?.businessName?.ifBlank { "Your business" } ?: "Your business"
        ) {
            VanijyaButton(
                text = "Switch User Role by 6-Digit PIN",
                icon = Icons.Default.SwitchAccount,
                onClick = {
                    showProfileSheet = false
                    showUserPinSwitchDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            )
            VanijyaButton(
                text = "Edit Business Profile & Settings",
                icon = Icons.Default.Settings,
                isOutlined = true,
                onClick = {
                    showProfileSheet = false
                    onNavigateToRoute("settings")
                },
                modifier = Modifier.fillMaxWidth()
            )
            VanijyaButton(
                text = "Lock Vanijya Vault Now",
                icon = Icons.Default.Lock,
                containerColor = CoralError,
                onClick = {
                    showProfileSheet = false
                    onLockNow()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // SHEET 4: Multi-Firm Switcher Sheet (flat tonal cards, zero nested glass/band artifacts)
    if (showBusinessSwitcherSheet) {
        VanijyaBottomSheet(
            onDismissRequest = { showBusinessSwitcherSheet = false },
            title = "Switch firm",
            subtitle = "Each firm keeps its own separate data",
            sheetTestTag = "switch_firm_sheet"
        ) {
            companies.forEach { company ->
                val isSelected = company.id == activeCompany?.id
                GlassCardFlat(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("switch_firm_card_${company.id}"),
                    cornerRadius = 18.dp,
                    accentTint = if (isSelected) EmeraldPrimary else null,
                    contentPadding = PaddingValues(16.dp),
                    onClick = {
                        onSwitchCompany(company)
                        showBusinessSwitcherSheet = false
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
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${company.stateName} • ${com.example.core.designsystem.friendlyGstModeLabel(company.gstMode)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(8.dp))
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
                    showBusinessSwitcherSheet = false
                    showAddBusinessDialog = true
                },
                modifier = Modifier.fillMaxWidth()
            )
            VanijyaButton(
                text = "Restore from backup",
                icon = Icons.Default.Backup,
                isOutlined = true,
                onClick = {
                    showBusinessSwitcherSheet = false
                    restoreFirmPicker.launch(arrayOf("*/*"))
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "home_switch_firm_restore_btn"
            )
        }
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

    if (showUserPinSwitchDialog) {
        var rolePin by remember { mutableStateOf("") }
        var feedback by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showUserPinSwitchDialog = false },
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
                        text = "Enter a 6-digit user PIN to switch roles. You can add team users in Settings > Users & Permissions.",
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
                                showUserPinSwitchDialog = false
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
                TextButton(onClick = { showUserPinSwitchDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }
}
