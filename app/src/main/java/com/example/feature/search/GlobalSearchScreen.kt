package com.example.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GlobalDbSearchHits
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.RecentSearchEntity
import com.example.core.database.TxnEntity
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.dismissKeyboardOnTapOutside
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.AppModule
import com.example.core.model.EffectiveRolePermissions
import com.example.core.model.LocalRolePermissions
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import com.example.feature.settings.SettingsDestination
import com.example.feature.settings.SettingsSearchCatalog
import com.example.feature.settings.SettingsSearchEntry
import kotlinx.coroutines.delay

enum class GlobalSearchGroup(val label: String) {
    PARTIES("Parties"),
    ITEMS("Items"),
    DOCUMENTS("Documents"),
    EMPLOYEES("Employees"),
    EXPENSES("Expenses"),
    REPORTS("Reports"),
    SETTINGS("Settings")
}

data class ReportSearchItem(
    val id: String,
    val title: String,
    val category: String,
    val keywords: String
)

object GlobalSearchReportCatalog {
    val entries: List<ReportSearchItem> = listOf(
        ReportSearchItem("sale_report", "Sale Report", "Sales", "sales invoice register turnover"),
        ReportSearchItem("purchase_report", "Purchase Report", "Purchases", "purchase bills supplier itc"),
        ReportSearchItem("day_book", "Day Book", "Sales", "daily register transactions vouchers"),
        ReportSearchItem("party_statement", "Party Statement", "Parties", "customer supplier ledger balance"),
        ReportSearchItem("receivable_aging", "Receivable Aging", "Parties", "overdue pending collect debtors"),
        ReportSearchItem("payable_aging", "Payable Aging", "Parties", "creditors supplier payable due"),
        ReportSearchItem("stock_summary", "Stock Summary", "Stock", "inventory qty quantity items"),
        ReportSearchItem("stock_valuation", "Stock Valuation", "Stock", "fifo weighted average value cost"),
        ReportSearchItem("low_stock", "Low Stock & Reorder", "Stock", "shortage reorder alert"),
        ReportSearchItem("expiry_report", "Expiry Report", "Stock", "expiring batches mfg"),
        ReportSearchItem("cash_book", "Cash Book", "Cash & Bank", "cash in out closing"),
        ReportSearchItem("bank_statement", "Bank Statement", "Cash & Bank", "bank reconciliation ledger"),
        ReportSearchItem("expense_report", "Expense Report", "Expenses", "overhead spend category"),
        ReportSearchItem("profit_loss", "Profit & Loss", "Financial Statements", "pnl trading gross net profit"),
        ReportSearchItem("balance_sheet", "Balance Sheet", "Financial Statements", "assets liabilities capital"),
        ReportSearchItem("trial_balance", "Trial Balance", "Financial Statements", "debit credit dr cr"),
        ReportSearchItem("cash_flow", "Cash Flow Statement", "Financial Statements", "operating investing financing"),
        ReportSearchItem("gstr1", "GSTR-1 Summary", "GST", "b2b b2c hsn outward gst return"),
        ReportSearchItem("gstr3b", "GSTR-3B Summary", "GST", "itc tax payable gst return"),
        ReportSearchItem("hsn_summary", "HSN Summary (B2B & B2C)", "GST", "hsn sac table 12"),
        ReportSearchItem("salary_register", "Salary Register", "Staff & Payroll", "payroll wages net pay"),
        ReportSearchItem("monthly_attendance", "Monthly Attendance Sheet", "Staff & Payroll", "present absent leave"),
        ReportSearchItem("itr_datasheet", "ITR Data Sheet", "Tax & ITR", "income tax ca pack presumptive depreciation")
    )

    fun search(query: String, perms: EffectiveRolePermissions): List<ReportSearchItem> {
        if (!perms.canView(AppModule.REPORTS)) return emptyList()
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        return entries.filter { item ->
            val allowed = when (item.category) {
                "Purchases" -> perms.canView(AppModule.PURCHASES)
                "Expenses" -> perms.canView(AppModule.EXPENSES)
                "GST" -> perms.canView(AppModule.GST)
                "Staff & Payroll" -> perms.canViewPayroll
                "Financial Statements" -> perms.canViewPurchasePriceAndProfit
                else -> true
            }
            allowed && (
                item.title.lowercase().contains(q) ||
                    item.category.lowercase().contains(q) ||
                    item.keywords.lowercase().contains(q)
                )
        }
    }
}

data class GlobalSearchResultBundle(
    val parties: List<PartyEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val documents: List<TxnEntity> = emptyList(),
    val employees: List<EmployeeEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val reports: List<ReportSearchItem> = emptyList(),
    val settings: List<SettingsSearchEntry> = emptyList()
) {
    val totalCount: Int
        get() = parties.size + items.size + documents.size + employees.size +
            expenses.size + reports.size + settings.size
}

object GlobalSearchEngine {
    /**
     * Filters Room FTS4 + SQL hits and augments with Reports & Settings entries while strictly
     * enforcing [EffectiveRolePermissions].
     */
    fun filterAndAssemble(
        query: String,
        dbHits: GlobalDbSearchHits,
        perms: EffectiveRolePermissions
    ): GlobalSearchResultBundle {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return GlobalSearchResultBundle()

        val parties = if (perms.canView(AppModule.PARTIES)) dbHits.parties else emptyList()
        val items = if (perms.canView(AppModule.ITEMS)) dbHits.items else emptyList()
        val documents = dbHits.transactions.filter { txn ->
            val isPurchase = txn.docType.startsWith("PURCHASE", ignoreCase = true) ||
                txn.docType.equals(SalesDocTypes.DEBIT_NOTE, ignoreCase = true)
            if (isPurchase) perms.canView(AppModule.PURCHASES) else perms.canView(AppModule.SALES)
        }
        val employees = if (perms.canView(AppModule.STAFF_PAYROLL)) dbHits.employees else emptyList()
        val expenses = if (perms.canView(AppModule.EXPENSES)) dbHits.expenses else emptyList()
        val reports = GlobalSearchReportCatalog.search(trimmed, perms)
        val settings = if (perms.canAccessSettings) {
            SettingsSearchCatalog.search(trimmed).filter { entry ->
                if (entry.destination == SettingsDestination.BACKUP_RESTORE) perms.canAccessBackup else true
            }
        } else {
            emptyList()
        }

        return GlobalSearchResultBundle(
            parties = parties,
            items = items,
            documents = documents,
            employees = employees,
            expenses = expenses,
            reports = reports,
            settings = settings
        )
    }

    /**
     * Pure in-memory fallback search (used in previews / unit tests without a live Room DAO).
     */
    fun searchInMemory(
        query: String,
        parties: List<PartyEntity>,
        items: List<ItemEntity>,
        transactions: List<TxnEntity>,
        employees: List<EmployeeEntity>,
        expenses: List<ExpenseEntity>,
        perms: EffectiveRolePermissions
    ): GlobalSearchResultBundle {
        val q = query.trim().lowercase()
        if (q.isBlank()) return GlobalSearchResultBundle()
        val hits = GlobalDbSearchHits(
            parties = parties.filter {
                !it.isDeleted && (
                    it.name.lowercase().contains(q) ||
                        it.phone.lowercase().contains(q) ||
                        it.gstin.lowercase().contains(q)
                    )
            }.take(15),
            items = items.filter {
                !it.isDeleted && (
                    it.name.lowercase().contains(q) ||
                        it.itemCode.lowercase().contains(q) ||
                        it.hsnSacCode.lowercase().contains(q) ||
                        it.brand.lowercase().contains(q)
                    )
            }.take(15),
            transactions = transactions.filter {
                !it.isDeleted && (
                    it.docNumber.lowercase().contains(q) ||
                        it.partyName.lowercase().contains(q) ||
                        it.partyGstin.lowercase().contains(q)
                    )
            }.take(20),
            employees = employees.filter {
                !it.isDeleted && (
                    it.fullName.lowercase().contains(q) ||
                        it.employeeCode.lowercase().contains(q) ||
                        it.department.lowercase().contains(q)
                    )
            }.take(15),
            expenses = expenses.filter {
                !it.isDeleted && (
                    it.categoryName.lowercase().contains(q) ||
                        it.vendorName.lowercase().contains(q) ||
                        it.expenseNumber.lowercase().contains(q)
                    )
            }.take(15)
        )
        return filterAndAssemble(query, hits, perms)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalSearchScreen(
    recentSearches: List<RecentSearchEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onExecuteSearch: suspend (String) -> GlobalDbSearchHits,
    onRecordRecentSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onBack: () -> Unit,
    onOpenParty: (PartyEntity) -> Unit,
    onOpenItem: (ItemEntity) -> Unit,
    onOpenDocument: (TxnEntity) -> Unit,
    onOpenEmployee: (EmployeeEntity) -> Unit,
    onOpenExpense: (ExpenseEntity) -> Unit,
    onOpenReport: (ReportSearchItem) -> Unit,
    onOpenSetting: (SettingsSearchEntry) -> Unit,
    onOpenTools: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val perms = LocalRolePermissions.current
    var query by remember { mutableStateOf("") }
    var bundle by remember { mutableStateOf(GlobalSearchResultBundle()) }
    var isSearching by remember { mutableStateOf(false) }

    LaunchedEffect(query, perms) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            bundle = GlobalSearchResultBundle()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(120L)
        val dbHits = onExecuteSearch(trimmed)
        bundle = GlobalSearchEngine.filterAndAssemble(trimmed, dbHits, perms)
        isSearching = false
    }

    val recordAndRun: (() -> Unit) -> Unit = { action ->
        if (query.trim().length >= 2) onRecordRecentSearch(query.trim())
        action()
    }

    val topInsets = WindowInsets.statusBars.only(WindowInsetsSides.Top)
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime).only(WindowInsetsSides.Bottom)

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxSize()
            .testTag("global_search_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Opaque Top Search Bar with pinned input and bottom divider
            Surface(
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(topInsets)
                        .consumeWindowInsets(topInsets)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("global_search_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                text = "Search parties, items, invoices, reports, settings…",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = { query = "" },
                                    modifier = Modifier.testTag("global_search_clear_input_btn")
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
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("global_search_input")
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(bottomInsets)
                    .consumeWindowInsets(bottomInsets),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (query.isBlank()) {
                    // Recent searches card
                    if (recentSearches.isNotEmpty()) {
                        item(key = "recent_searches") {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Recent searches",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        TextButton(
                                            onClick = onClearRecentSearches,
                                            modifier = Modifier.testTag("global_search_clear_history_btn")
                                        ) {
                                            Text("Clear")
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        recentSearches.forEach { recent ->
                                            AssistChip(
                                                onClick = { query = recent.query },
                                                label = { Text(recent.query, maxLines = 1) },
                                                modifier = Modifier.testTag("recent_search_${recent.query}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Quick shortcuts card
                    item(key = "quick_jump") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Quick jump",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Search across Parties, Items (HSN/SKU), Documents (Invoice #, Party), Employees, Expenses, Reports, and Settings — indexed locally with SQLite FTS4.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(role = Role.Button, onClick = onOpenTools)
                                        .padding(vertical = 8.dp)
                                        .testTag("global_search_open_tools_row"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Calculate,
                                        contentDescription = "Business Tools",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Business Tools",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "GST calculator, Unit converter, EMI, Profit margin",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (!isSearching && bundle.totalCount == 0) {
                    item(key = "no_results") {
                        VanijyaEmptyState(
                            icon = Icons.Default.Search,
                            title = "No matches for \"$query\"",
                            description = "Try a party name, invoice number, HSN code, report, or setting name.",
                            modifier = Modifier.testTag("global_search_empty_state")
                        )
                    }
                } else {
                    // 1. Parties
                    if (bundle.parties.isNotEmpty()) {
                        item(key = "group_parties") {
                            SearchResultGroupCard(
                                title = GlobalSearchGroup.PARTIES.label,
                                count = bundle.parties.size,
                                icon = Icons.Default.People,
                                groupTag = "search_group_parties"
                            ) {
                                bundle.parties.forEachIndexed { index, party ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    SearchResultRow(
                                        title = party.name,
                                        subtitle = listOfNotNull(
                                            party.phone.takeIf { it.isNotBlank() },
                                            party.gstin.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ").ifBlank { party.partyType },
                                        trailingText = if (hideAmounts) "₹ ••••" else Money(party.currentBalancePaise).formatIndian(decimals = decimals),
                                        statusLabel = if (party.currentBalancePaise >= 0L) "To Collect" else "To Pay",
                                        testTag = "search_hit_party_${party.id}",
                                        onClick = { recordAndRun { onOpenParty(party) } }
                                    )
                                }
                            }
                        }
                    }

                    // 2. Items
                    if (bundle.items.isNotEmpty()) {
                        item(key = "group_items") {
                            SearchResultGroupCard(
                                title = GlobalSearchGroup.ITEMS.label,
                                count = bundle.items.size,
                                icon = Icons.Default.Inventory2,
                                groupTag = "search_group_items"
                            ) {
                                bundle.items.forEachIndexed { index, item ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    val pricePart = if (hideAmounts) "₹ ••••" else Money(item.salePricePaise).formatIndian(decimals = decimals)
                                    val stockLabel = if (item.currentStockQty <= 0L) "Out of stock"
                                    else if (item.currentStockQty <= item.minStockAlertQty) "Low stock"
                                    else "${item.currentStockQty} ${item.primaryUnit}"
                                    SearchResultRow(
                                        title = item.name,
                                        subtitle = listOfNotNull(
                                            item.itemCode.takeIf { it.isNotBlank() },
                                            item.hsnSacCode.takeIf { it.isNotBlank() }?.let { "HSN $it" }
                                        ).joinToString(" • ").ifBlank { item.categoryName },
                                        trailingText = pricePart,
                                        statusLabel = stockLabel,
                                        testTag = "search_hit_item_${item.id}",
                                        onClick = { recordAndRun { onOpenItem(item) } }
                                    )
                                }
                            }
                        }
                    }

                    // 3. Documents
                    if (bundle.documents.isNotEmpty()) {
                        item(key = "group_documents") {
                            SearchResultGroupCard(
                                title = GlobalSearchGroup.DOCUMENTS.label,
                                count = bundle.documents.size,
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                groupTag = "search_group_documents"
                            ) {
                                bundle.documents.forEachIndexed { index, txn ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    SearchResultRow(
                                        title = "${txn.docNumber} • ${txn.partyName.ifBlank { "Cash Sale" }}",
                                        subtitle = txn.docType.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() } +
                                            if (txn.soldBy.isNotBlank()) " • By ${txn.soldBy}" else "",
                                        trailingText = if (hideAmounts) "₹ ••••" else Money(txn.grandTotalPaise).formatIndian(decimals = decimals),
                                        statusLabel = txn.status,
                                        testTag = "search_hit_doc_${txn.id}",
                                        onClick = { recordAndRun { onOpenDocument(txn) } }
                                    )
                                }
                            }
                        }
                    }

                    // 4. Employees
                    if (bundle.employees.isNotEmpty()) {
                        item(key = "group_employees") {
                            SearchResultGroupCard(
                                title = GlobalSearchGroup.EMPLOYEES.label,
                                count = bundle.employees.size,
                                icon = Icons.Default.Badge,
                                groupTag = "search_group_employees"
                            ) {
                                bundle.employees.forEachIndexed { index, emp ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    SearchResultRow(
                                        title = emp.fullName,
                                        subtitle = "${emp.employeeCode} • ${emp.department}",
                                        trailingText = null,
                                        statusLabel = emp.status,
                                        testTag = "search_hit_emp_${emp.id}",
                                        onClick = { recordAndRun { onOpenEmployee(emp) } }
                                    )
                                }
                            }
                        }
                    }

                    // 5. Expenses
                    if (bundle.expenses.isNotEmpty()) {
                        item(key = "group_expenses") {
                            SearchResultGroupCard(
                                title = GlobalSearchGroup.EXPENSES.label,
                                count = bundle.expenses.size,
                                icon = Icons.Default.AccountBalanceWallet,
                                groupTag = "search_group_expenses"
                            ) {
                                bundle.expenses.forEachIndexed { index, exp ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    SearchResultRow(
                                        title = exp.categoryName,
                                        subtitle = listOfNotNull(
                                            exp.vendorName.takeIf { it.isNotBlank() },
                                            exp.expenseNumber.takeIf { it.isNotBlank() }
                                        ).joinToString(" • ").ifBlank { exp.paymentMode },
                                        trailingText = if (hideAmounts) "₹ ••••" else Money(exp.amountPaise).formatIndian(decimals = decimals),
                                        statusLabel = if (exp.itcEligible) "ITC" else null,
                                        testTag = "search_hit_exp_${exp.id}",
                                        onClick = { recordAndRun { onOpenExpense(exp) } }
                                    )
                                }
                            }
                        }
                    }

                    // 6. Reports
                    if (bundle.reports.isNotEmpty()) {
                        item(key = "group_reports") {
                            SearchResultGroupCard(
                                title = GlobalSearchGroup.REPORTS.label,
                                count = bundle.reports.size,
                                icon = Icons.Default.Assessment,
                                groupTag = "search_group_reports"
                            ) {
                                bundle.reports.forEachIndexed { index, report ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    SearchResultRow(
                                        title = report.title,
                                        subtitle = report.category,
                                        trailingText = null,
                                        statusLabel = null,
                                        testTag = "search_hit_report_${report.id}",
                                        onClick = { recordAndRun { onOpenReport(report) } }
                                    )
                                }
                            }
                        }
                    }

                    // 7. Settings
                    if (bundle.settings.isNotEmpty()) {
                        item(key = "group_settings") {
                            SearchResultGroupCard(
                                title = GlobalSearchGroup.SETTINGS.label,
                                count = bundle.settings.size,
                                icon = Icons.Default.Settings,
                                groupTag = "search_group_settings"
                            ) {
                                bundle.settings.forEachIndexed { index, setting ->
                                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    SearchResultRow(
                                        title = setting.title,
                                        subtitle = setting.breadcrumb,
                                        trailingText = null,
                                        statusLabel = null,
                                        testTag = "search_hit_setting_${setting.id}",
                                        onClick = { recordAndRun { onOpenSetting(setting) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultGroupCard(
    title: String,
    count: Int,
    icon: ImageVector,
    groupTag: String,
    content: @Composable () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(groupTag)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}

@Composable
private fun SearchResultRow(
    title: String,
    subtitle: String,
    trailingText: String?,
    statusLabel: String?,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!trailingText.isNullOrBlank()) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            if (!statusLabel.isNullOrBlank()) {
                StatusChip(status = statusLabel)
            }
        }
    }
}
