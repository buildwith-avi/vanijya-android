package com.example.feature.cash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSheet
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.ToolGrid
import com.example.core.designsystem.ToolGridItem
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaExtendedFab
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.BudgetAlertEngine
import com.example.core.model.BudgetAlertLevel
import com.example.core.model.CashBankConstants
import com.example.core.model.CategorySpendSlice
import com.example.core.model.ExpenseAnalyticsEngine
import com.example.core.model.Money
import com.example.core.model.MonthlyExpenseBar
import com.example.core.model.RecurringExpenseEngine
import com.example.core.model.Step5BConstants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesTab(
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    onOpenExpenseForm: (ExpenseEntity?) -> Unit,
    onOpenOtherIncome: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenCategories: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalVanijyaGlass.current
    val snackbar = LocalVanijyaSnackbar.current

    var dateRangePreset by rememberSaveable { mutableStateOf("This month") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var selectedMode by rememberSaveable { mutableStateOf("All") }
    var selectedVendor by rememberSaveable { mutableStateOf("All") }
    var selectedGstType by rememberSaveable { mutableStateOf("All") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val todayStart = remember { CashBankConstants.startOfDayMs(System.currentTimeMillis()) }
    val (periodStartMs, periodEndMs, periodLabel) = remember(dateRangePreset, todayStart) {
        CashBankUiUtils.resolveDateRange(preset = dateRangePreset, selectedDayStartMs = todayStart)
    }

    val activeExpenses = remember(data.expenses) {
        data.expenses.filter { !it.isDeleted }.sortedByDescending { it.expenseDate }
    }
    val categoryMapById = remember(data.expenseCategories) {
        data.expenseCategories.associateBy { it.id }
    }
    val categoryMapByName = remember(data.expenseCategories) {
        data.expenseCategories.associateBy { it.name.lowercase() }
    }

    val categoryOptions = remember(data.expenseCategories, activeExpenses) {
        val set = linkedSetOf("All")
        data.expenseCategories.filter { !it.isDeleted }.sortedBy { it.sortOrder }.forEach { set.add(it.name) }
        activeExpenses.forEach { if (it.categoryName.isNotBlank()) set.add(it.categoryName) }
        set.toList()
    }
    val vendorOptions = remember(activeExpenses) {
        val set = linkedSetOf("All")
        activeExpenses.forEach { if (it.vendorName.isNotBlank()) set.add(it.vendorName) }
        set.toList()
    }

    val filteredExpenses = remember(
        activeExpenses,
        periodStartMs,
        periodEndMs,
        selectedCategory,
        selectedMode,
        selectedVendor,
        selectedGstType,
        searchQuery
    ) {
        val q = searchQuery.trim()
        activeExpenses.filter { exp ->
            val inPeriod = exp.expenseDate in periodStartMs..periodEndMs
            val matchesCat = selectedCategory == "All" || exp.categoryName.equals(selectedCategory, ignoreCase = true)
            val matchesMode = selectedMode == "All" || exp.paymentMode.equals(selectedMode, ignoreCase = true)
            val matchesVendor = selectedVendor == "All" || exp.vendorName.equals(selectedVendor, ignoreCase = true)
            val matchesGst = when (selectedGstType) {
                "With GST" -> exp.isGstEnabled && exp.gstTotalPaise > 0L
                "ITC Eligible" -> exp.isGstEnabled && exp.itcEligible
                "Non-GST" -> !exp.isGstEnabled || exp.gstTotalPaise == 0L
                else -> true
            }
            val matchesSearch = q.isEmpty() ||
                exp.categoryName.contains(q, ignoreCase = true) ||
                exp.vendorName.contains(q, ignoreCase = true) ||
                exp.note.contains(q, ignoreCase = true) ||
                exp.billNumber.contains(q, ignoreCase = true) ||
                exp.expenseNumber.contains(q, ignoreCase = true)
            inPeriod && matchesCat && matchesMode && matchesVendor && matchesGst && matchesSearch
        }
    }

    val analytics = remember(activeExpenses, data.expenseCategories, periodStartMs, periodEndMs) {
        ExpenseAnalyticsEngine.compute(
            allExpenses = activeExpenses,
            categories = data.expenseCategories,
            periodStartMs = periodStartMs,
            periodEndMs = periodEndMs
        )
    }

    val currentMonthKey = remember { Step5BConstants.monthKeyFor(System.currentTimeMillis()) }
    val monthBudgets = remember(data.budgets, activeExpenses, currentMonthKey) {
        BudgetAlertEngine.evaluateMonthBudgets(data.budgets, activeExpenses, currentMonthKey)
    }
    val dueAskRecurring = remember(data.recurringExpenses) {
        RecurringExpenseEngine.getDueExpenseTemplates(data.recurringExpenses)
            .filter { it.postingMode == Step5BConstants.POSTING_ASK }
    }

    val filterSpecs = remember(
        dateRangePreset,
        selectedCategory,
        selectedMode,
        selectedVendor,
        selectedGstType,
        categoryOptions,
        vendorOptions
    ) {
        listOf(
            FilterSpec(
                key = "date_range",
                label = "Date range",
                options = listOf("Today", "7 days", "This month", "This FY", "All Time").map { FilterOption(it, it) },
                selectedIds = setOf(dateRangePreset),
                defaultOptionId = "This month",
                testTag = "exp_filter_date"
            ),
            FilterSpec(
                key = "category",
                label = "Category",
                options = categoryOptions.map { FilterOption(it, it) },
                selectedIds = setOf(selectedCategory),
                defaultOptionId = "All",
                testTag = "exp_filter_category"
            ),
            FilterSpec(
                key = "payment_mode",
                label = "Payment mode",
                options = (listOf("All") + Step5BConstants.expensePaymentModes).map { FilterOption(it, it) },
                selectedIds = setOf(selectedMode),
                defaultOptionId = "All",
                testTag = "exp_filter_mode"
            ),
            FilterSpec(
                key = "vendor",
                label = "Vendor",
                options = vendorOptions.map { FilterOption(it, it) },
                selectedIds = setOf(selectedVendor),
                defaultOptionId = "All",
                testTag = "exp_filter_vendor"
            ),
            FilterSpec(
                key = "gst_type",
                label = "GST type",
                options = listOf("All", "With GST", "ITC Eligible", "Non-GST").map { FilterOption(it, it) },
                selectedIds = setOf(selectedGstType),
                defaultOptionId = "All",
                testTag = "exp_filter_gst"
            )
        )
    }

    val filteredTotalPaise = remember(filteredExpenses) { filteredExpenses.sumOf { it.amountPaise } }
    val filteredGstPaise = remember(filteredExpenses) { filteredExpenses.sumOf { it.gstTotalPaise } }

    Box(modifier = modifier.fillMaxSize().testTag("expenses_tab_root")) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Quick Action Tools (Other Income, Budgets, Recurring, Categories) in equal 4-col ToolGrid
            item(key = "quick_pills") {
                ToolGrid(
                    columns = 4,
                    items = listOf(
                        ToolGridItem(
                            label = "Other Income",
                            icon = Icons.Default.TrendingUp,
                            tint = EmeraldPrimary,
                            onClick = onOpenOtherIncome,
                            testTag = "expenses_open_other_income_pill"
                        ),
                        ToolGridItem(
                            label = "Budgets",
                            icon = Icons.Default.Savings,
                            tint = AmberSale,
                            onClick = onOpenBudgets,
                            testTag = "expenses_open_budgets_pill"
                        ),
                        ToolGridItem(
                            label = "Recurring",
                            icon = Icons.Default.Autorenew,
                            tint = PurchaseBlue,
                            onClick = onOpenRecurring,
                            testTag = "expenses_open_recurring_pill"
                        ),
                        ToolGridItem(
                            label = "Categories",
                            icon = Icons.Default.Category,
                            tint = VioletPrimary,
                            onClick = onOpenCategories,
                            testTag = "expenses_open_categories_pill"
                        )
                    ),
                    testTag = "expenses_tools_grid"
                )
            }

            // 2. Pending "Ask me" Recurring Expense Banner
            if (dueAskRecurring.isNotEmpty()) {
                item(key = "due_ask_recurring") {
                    val firstDue = dueAskRecurring.first()
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Recurring expense due",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = AmberSale
                                )
                                Text(
                                    text = "${firstDue.templateTitle} (${Money(firstDue.estimatedGrandTotalPaise).formatIndian(decimals = data.decimals)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            VanijyaButton(
                                text = "Post Now",
                                onClick = {
                                    callbacks.onPostRecurringExpenseNow(firstDue.id)
                                    snackbar?.show("Posted ${firstDue.templateTitle}", VanijyaSnackbarType.SUCCESS)
                                },
                                containerColor = EmeraldPrimary
                            )
                        }
                    }
                }
            }

            // 3. Expense Analytics Overview Card (Period Total, Delta, Donut Chart, 6M Trend Bar Chart, Top 5 Vendors)
            item(key = "expense_analytics") {
                ExpenseAnalyticsOverviewCard(
                    periodLabel = periodLabel,
                    analytics = analytics,
                    hideAmounts = data.hideAmounts,
                    decimals = data.decimals
                )
            }

            // 4. Compact Monthly Budget Progress Strip (if configured)
            if (monthBudgets.isNotEmpty()) {
                item(key = "budget_strip") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenBudgets)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Monthly Budgets",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Manage",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            monthBudgets.take(3).forEach { st ->
                                val color = when (st.alertLevel) {
                                    BudgetAlertLevel.EXCEEDED_100 -> CoralError
                                    BudgetAlertLevel.WARNING_80 -> AmberSale
                                    BudgetAlertLevel.SAFE -> EmeraldPrimary
                                }
                                val progress = if (st.limitPaise > 0L) {
                                    (st.spentPaise.toFloat() / st.limitPaise.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = st.categoryName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${st.utilizationPercent}% (${Money(st.spentPaise).formatIndian(decimals = 0)} / ${Money(st.limitPaise).formatIndian(decimals = 0)})",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = color
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        color = color,
                                        trackColor = glass.pillFill,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Search + Dropdown FilterBar
            item(key = "search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search category, vendor, bill no, note...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search expenses") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expenses_search_input")
                    )

                    FilterBar(
                        filters = filterSpecs,
                        onFilterChange = { key, selected ->
                            val value = selected.firstOrNull() ?: return@FilterBar
                            when (key) {
                                "date_range" -> dateRangePreset = value
                                "category" -> selectedCategory = value
                                "payment_mode" -> selectedMode = value
                                "vendor" -> selectedVendor = value
                                "gst_type" -> selectedGstType = value
                            }
                        },
                        onClearAll = {
                            dateRangePreset = "This month"
                            selectedCategory = "All"
                            selectedMode = "All"
                            selectedVendor = "All"
                            selectedGstType = "All"
                            searchQuery = ""
                        },
                        resultSummary = "${filteredExpenses.size} expense(s) • $periodLabel",
                        testTagPrefix = "expenses",
                        onOpenFilterSheet = { showFilterSheet = true }
                    )
                }
            }

            // 6. Totals Header Bar
            item(key = "totals_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${filteredExpenses.size} expense${if (filteredExpenses.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val totalsText = if (data.hideAmounts) {
                        "Total ₹••••"
                    } else {
                        val gstPart = if (filteredGstPaise > 0L) " • GST ${Money(filteredGstPaise).formatIndian(decimals = data.decimals)}" else ""
                        "Total ${Money(filteredTotalPaise).formatIndian(decimals = data.decimals)}$gstPart"
                    }
                    Text(
                        text = totalsText,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = CoralError,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 7. Expense Cards List (Swipe to Delete with Undo)
            if (filteredExpenses.isEmpty()) {
                item(key = "empty_expenses") {
                    VanijyaEmptyState(
                        icon = Icons.Default.Receipt,
                        title = "No expenses for this period",
                        description = "Tap Add Expense to record rent, utilities, fuel, or vendor bills with optional GST & receipt photo."
                    )
                }
            } else {
                items(filteredExpenses, key = { it.id }) { expense ->
                    val catObj = categoryMapById[expense.categoryId] ?: categoryMapByName[expense.categoryName.lowercase()]
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart) {
                                callbacks.onDeleteExpense(expense.id)
                                snackbar?.show(
                                    message = "Deleted ${expense.categoryName} expense",
                                    type = VanijyaSnackbarType.INFO,
                                    actionLabel = "Undo",
                                    onAction = { callbacks.onRestoreExpense(expense.id) }
                                )
                                true
                            } else {
                                false
                            }
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart ||
                                dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                            if (isSwiping) {
                                val dragAlpha = dismissState.progress.coerceIn(0.15f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(CoralError.copy(alpha = 0.22f * dragAlpha))
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete expense",
                                        tint = CoralError.copy(alpha = dragAlpha)
                                    )
                                }
                            }
                        }
                    ) {
                        ExpenseListRowCard(
                            expense = expense,
                            category = catObj,
                            hideAmounts = data.hideAmounts,
                            decimals = data.decimals,
                            onClick = { onOpenExpenseForm(expense) }
                        )
                    }
                }
            }
        }

        // Floating Add Expense FAB (no "+" prefix in label)
        VanijyaExtendedFab(
            text = "Add Expense",
            icon = Icons.Default.Add,
            onClick = { onOpenExpenseForm(null) },
            containerColor = EmeraldPrimary,
            testTag = "add_expense_fab",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showFilterSheet) {
        FilterSheet(
            title = "Filter Expenses",
            filters = filterSpecs,
            onApply = { draftMap ->
                draftMap["date_range"]?.firstOrNull()?.let { dateRangePreset = it }
                draftMap["category"]?.firstOrNull()?.let { selectedCategory = it }
                draftMap["payment_mode"]?.firstOrNull()?.let { selectedMode = it }
                draftMap["vendor"]?.firstOrNull()?.let { selectedVendor = it }
                draftMap["gst_type"]?.firstOrNull()?.let { selectedGstType = it }
            },
            onReset = {
                dateRangePreset = "This month"
                selectedCategory = "All"
                selectedMode = "All"
                selectedVendor = "All"
                selectedGstType = "All"
                searchQuery = ""
            },
            onDismiss = { showFilterSheet = false },
            testTagPrefix = "expenses"
        )
    }
}

@Composable
private fun ExpenseHubPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val glass = LocalVanijyaGlass.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = glass.pillFill,
        border = BorderStroke(1.dp, glass.borderGradientStart),
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ExpenseAnalyticsOverviewCard(
    periodLabel: String,
    analytics: com.example.core.model.ExpenseAnalyticsSnapshot,
    hideAmounts: Boolean,
    decimals: Int
) {
    val glass = LocalVanijyaGlass.current
    val deltaColor = if (analytics.isIncrease && analytics.currentTotalPaise > analytics.previousTotalPaise) CoralError else EmeraldPrimary

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_analytics_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header: Total + Delta vs Previous Period
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Expenses Overview • $periodLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hideAmounts) {
                        Text(
                            text = "₹••••",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        AmountText(
                            amount = Money(analytics.currentTotalPaise),
                            decimals = decimals,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                StatusChip(
                    text = "${analytics.changePercentText} vs prev",
                    color = deltaColor
                )
            }

            // Donut Chart by Category + Top Categories Legend
            if (analytics.categorySlices.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ExpenseCategoryDonutChart(
                        slices = analytics.categorySlices,
                        trackColor = glass.pillFill,
                        modifier = Modifier.size(104.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        analytics.categorySlices.take(4).forEach { slice ->
                            val dotColor = ExpenseCategoryUiHelper.colorForHex(slice.colorHex)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = slice.categoryName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${slice.sharePercent}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 6-Month Monthly Trend Bar Chart
            if (analytics.monthlyTrend.any { it.totalPaise > 0L }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Monthly Spend Trend (6 Months)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExpenseMonthlyTrendChart(
                        bars = analytics.monthlyTrend,
                        barColor = MaterialTheme.colorScheme.primary,
                        trackColor = glass.pillFill,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                    )
                }
            }

            // Top 5 Vendors
            if (analytics.topVendors.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Top Vendors",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    analytics.topVendors.take(5).forEachIndexed { idx, v ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${idx + 1}. ${v.vendorName} (${v.count})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (hideAmounts) "₹••••" else Money(v.totalPaise).formatIndian(decimals = decimals),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseCategoryDonutChart(
    slices: List<CategorySpendSlice>,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.totalPaise }.coerceAtLeast(1L)
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(diameter, diameter)

        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth)
        )

        var startAngle = -90f
        slices.forEach { slice ->
            val sweep = (slice.totalPaise.toFloat() / total.toFloat()) * 360f
            if (sweep > 0.5f) {
                drawArc(
                    color = ExpenseCategoryUiHelper.colorForHex(slice.colorHex),
                    startAngle = startAngle,
                    sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                )
                startAngle += sweep
            }
        }
    }
}

@Composable
private fun ExpenseMonthlyTrendChart(
    bars: List<MonthlyExpenseBar>,
    barColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    val maxVal = (bars.maxOfOrNull { it.totalPaise } ?: 1L).coerceAtLeast(1L)
    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val count = bars.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.52f).coerceIn(8f, 36f)
            bars.forEachIndexed { idx, bar ->
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(8f, 8f)
                )
                val h = ((bar.totalPaise.toFloat() / maxVal.toFloat()) * size.height)
                    .coerceIn(if (bar.totalPaise > 0L) 6f else 0f, size.height)
                if (h > 0f) {
                    drawRoundRect(
                        color = if (idx == bars.lastIndex) barColor else barColor.copy(alpha = 0.65f),
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ExpenseListRowCard(
    expense: ExpenseEntity,
    category: ExpenseCategoryEntity?,
    hideAmounts: Boolean,
    decimals: Int,
    onClick: () -> Unit
) {
    val catColor = ExpenseCategoryUiHelper.colorForHex(category?.colorHex ?: "#5B3FD9")
    val thumbBitmap = remember(expense.receiptPhotoUri) {
        ExpenseCategoryUiHelper.decodeReceiptThumbnail(expense.receiptPhotoUri, maxSizePx = 120)
    }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("expense_row_${expense.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = ExpenseCategoryUiHelper.iconForKey(category?.iconKey ?: "RECEIPT"),
                    contentDescription = expense.categoryName,
                    tint = catColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = expense.categoryName.ifBlank { "Miscellaneous" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = listOfNotNull(
                    expense.vendorName.takeIf { it.isNotBlank() },
                    expense.note.takeIf { it.isNotBlank() },
                    CashBankUiUtils.formatDateShort(expense.expenseDate)
                ).joinToString(" • ")
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChip(text = expense.paymentMode, color = PurchaseBlue)
                    if (expense.isGstEnabled && expense.gstTotalPaise > 0L) {
                        StatusChip(
                            text = if (expense.itcEligible) "ITC" else "GST",
                            color = if (expense.itcEligible) EmeraldPrimary else VioletPrimary
                        )
                    }
                    if (expense.sourceType == Step5BConstants.SOURCE_RECURRING) {
                        StatusChip(text = "Auto", color = AmberSale)
                    }
                }
            }

            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = "Receipt thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                if (hideAmounts) {
                    Text(
                        text = "₹••••",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = CoralError
                    )
                } else {
                    AmountText(
                        amount = Money(expense.amountPaise),
                        decimals = decimals,
                        color = CoralError,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                if (expense.billNumber.isNotBlank()) {
                    Text(
                        text = "#${expense.billNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
