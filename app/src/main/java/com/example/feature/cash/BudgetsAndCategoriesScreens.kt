package com.example.feature.cash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BankAccountEntity
import com.example.core.database.BudgetEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.RecurringTemplateEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaAddButton
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.BudgetAlertEngine
import com.example.core.model.BudgetAlertLevel
import com.example.core.model.ExpenseGstCalculator
import com.example.core.model.Money
import com.example.core.model.RecurringExpenseEngine
import com.example.core.model.Step5BConstants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.BrandOnDarkSurface
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.util.Calendar
import java.util.UUID

// ============================================================================
// 1. SHARED EXPENSE CATEGORY EDITOR SHEET & MANAGEMENT SUB-SCREEN
// ============================================================================

@Composable
fun ExpenseCategoryEditorSheet(
    companyId: String,
    existing: ExpenseCategoryEntity?,
    nextSortOrder: Int,
    onSave: (ExpenseCategoryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val glass = LocalVanijyaGlass.current
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var iconKey by rememberSaveable { mutableStateOf(existing?.iconKey ?: "RECEIPT") }
    var colorHex by rememberSaveable { mutableStateOf(existing?.colorHex ?: "#5B3FD9") }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = if (existing == null) "Add Expense Category" else "Edit Category",
        subtitle = "Customize icon and color for expense reports & budgets",
        bottomBar = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VanijyaButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    isOutlined = true,
                    modifier = Modifier.weight(1f)
                )
                VanijyaButton(
                    text = "Save Category",
                    onClick = {
                        val trimmed = name.trim()
                        if (trimmed.isNotEmpty()) {
                            val now = System.currentTimeMillis()
                            onSave(
                                ExpenseCategoryEntity(
                                    id = existing?.id ?: "expcat_${UUID.randomUUID().toString().take(10)}",
                                    companyId = companyId,
                                    name = trimmed,
                                    iconKey = iconKey,
                                    colorHex = colorHex,
                                    isSystemDefault = existing?.isSystemDefault ?: false,
                                    isPayrollLinked = existing?.isPayrollLinked
                                        ?: trimmed.equals(Step5BConstants.SALARIES_CATEGORY_NAME, ignoreCase = true),
                                    sortOrder = existing?.sortOrder ?: nextSortOrder,
                                    isActive = existing?.isActive ?: true,
                                    createdAt = existing?.createdAt ?: now,
                                    updatedAt = now,
                                    isDeleted = false
                                )
                            )
                        }
                    },
                    enabled = name.trim().isNotEmpty(),
                    containerColor = EmeraldPrimary,
                    modifier = Modifier.weight(1.4f),
                    testTag = "category_save_btn"
                )
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Category Name") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("category_name_input")
        )

        Text(
            text = "Color",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ExpenseCategoryUiHelper.paletteHexOptions.forEach { (hex, color) ->
                val selected = hex.equals(colorHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected) 3.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.onSurface else glass.borderGradientStart,
                            shape = CircleShape
                        )
                        .clickable { colorHex = hex },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected color",
                            tint = BrandOnDarkSurface,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = "Icon",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val activeTint = ExpenseCategoryUiHelper.colorForHex(colorHex)
            ExpenseCategoryUiHelper.availableIconKeys.forEach { (key, label) ->
                val selected = key == iconKey
                Surface(
                    onClick = { iconKey = key },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) activeTint.copy(alpha = 0.16f) else glass.pillFill,
                    border = BorderStroke(1.dp, if (selected) activeTint else glass.borderGradientStart),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = ExpenseCategoryUiHelper.iconForKey(key),
                            contentDescription = label,
                            tint = if (selected) activeTint else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseCategoriesSubScreen(
    companyId: String,
    categories: List<ExpenseCategoryEntity>,
    onSaveCategory: (ExpenseCategoryEntity) -> Unit,
    onBack: () -> Unit
) {
    val snackbar = LocalVanijyaSnackbar.current
    var editingCategory by remember { mutableStateOf<ExpenseCategoryEntity?>(null) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    val sorted = remember(categories) {
        categories.filter { !it.isDeleted }.sortedBy { it.sortOrder }
    }

    GlassSubScreen(
        onBack = onBack,
        title = "Expense Categories",
        subtitle = "${sorted.count { it.isActive }} active • Editable icons & colors",
        screenTestTag = "expense_categories_screen",
        scrollable = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End
        ) {
            VanijyaAddButton(
                text = "Add Category",
                onClick = { showAddSheet = true },
                isOutlined = false,
                containerColor = EmeraldPrimary,
                testTag = "add_expense_category_btn"
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(sorted, key = { it.id }) { cat ->
                val color = ExpenseCategoryUiHelper.colorForHex(cat.colorHex)
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ExpenseCategoryUiHelper.iconForKey(cat.iconKey),
                                contentDescription = cat.name,
                                tint = color,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cat.isPayrollLinked) {
                                Spacer(modifier = Modifier.height(2.dp))
                                StatusChip(text = "Payroll Linked", color = EmeraldPrimary)
                            }
                        }
                        IconButton(
                            onClick = { editingCategory = cat },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit ${cat.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = cat.isActive,
                            onCheckedChange = { active ->
                                onSaveCategory(cat.copy(isActive = active, updatedAt = System.currentTimeMillis()))
                            }
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showAddSheet || editingCategory != null) {
        ExpenseCategoryEditorSheet(
            companyId = companyId,
            existing = editingCategory,
            nextSortOrder = sorted.size,
            onSave = { updated ->
                onSaveCategory(updated)
                snackbar?.show("Category saved", VanijyaSnackbarType.SUCCESS)
                showAddSheet = false
                editingCategory = null
            },
            onDismiss = {
                showAddSheet = false
                editingCategory = null
            }
        )
    }
}

// ============================================================================
// 2. MONTHLY EXPENSE BUDGETS SUB-SCREEN (GREEN <80%, AMBER 80-100%, CORAL >100%)
// ============================================================================

@Composable
fun BudgetsSubScreen(
    companyId: String,
    categories: List<ExpenseCategoryEntity>,
    expenses: List<ExpenseEntity>,
    budgets: List<BudgetEntity>,
    decimals: Int = 2,
    onSaveBudget: (BudgetEntity) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onBack: () -> Unit
) {
    val snackbar = LocalVanijyaSnackbar.current
    val glass = LocalVanijyaGlass.current

    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val selectedMonthKey = remember(monthOffset) {
        val cal = Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset) }
        Step5BConstants.monthKeyFor(cal.timeInMillis)
    }
    val selectedMonthLabel = remember(selectedMonthKey) {
        Step5BConstants.formatMonthLabel(selectedMonthKey)
    }

    val statuses = remember(budgets, expenses, selectedMonthKey) {
        BudgetAlertEngine.evaluateMonthBudgets(budgets, expenses, selectedMonthKey)
    }
    val activeCategories = remember(categories) {
        val list = categories.filter { !it.isDeleted && it.isActive }.sortedBy { it.sortOrder }
        list.ifEmpty { Step5BConstants.buildDefaultCategoryEntities(companyId.ifBlank { "default" }) }
    }

    var showBudgetSheet by rememberSaveable { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetEntity?>(null) }

    val totalBudgetPaise = remember(statuses) { statuses.sumOf { it.limitPaise } }
    val totalSpentPaise = remember(statuses) { statuses.sumOf { it.spentPaise } }

    GlassSubScreen(
        onBack = onBack,
        title = "Monthly Budgets",
        subtitle = "Alerts at 80% & 100% spend per category",
        screenTestTag = "budgets_screen",
        scrollable = false
    ) {
        // Month switcher + Set Budget action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { monthOffset -= 1 },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                }
                Text(
                    text = selectedMonthLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = { monthOffset += 1 },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                }
            }
            VanijyaAddButton(
                text = "Set Budget",
                onClick = {
                    editingBudget = null
                    showBudgetSheet = true
                },
                isOutlined = false,
                containerColor = EmeraldPrimary,
                testTag = "set_budget_btn"
            )
        }

        if (statuses.isNotEmpty()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Budget", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(amount = Money(totalBudgetPaise), decimals = decimals, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Actual Spend", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val over = totalSpentPaise > totalBudgetPaise
                        AmountText(
                            amount = Money(totalSpentPaise),
                            decimals = decimals,
                            color = if (over) CoralError else EmeraldPrimary,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (statuses.isEmpty()) {
                item {
                    VanijyaEmptyState(
                        icon = Icons.Default.Savings,
                        title = "No monthly budgets set",
                        description = "Set monthly limits per expense category to track progress and get alerts at 80% and 100%."
                    )
                }
            } else {
                items(statuses, key = { it.budget.id }) { st ->
                    val barColor = when (st.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> CoralError
                        BudgetAlertLevel.WARNING_80 -> AmberSale
                        BudgetAlertLevel.SAFE -> EmeraldPrimary
                    }
                    val chipText = when (st.alertLevel) {
                        BudgetAlertLevel.EXCEEDED_100 -> "Over 100%"
                        BudgetAlertLevel.WARNING_80 -> "Near Limit"
                        BudgetAlertLevel.SAFE -> "On Track"
                    }
                    val fraction = if (st.limitPaise > 0L) {
                        (st.spentPaise.toFloat() / st.limitPaise.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingBudget = st.budget
                                showBudgetSheet = true
                            }
                            .testTag("budget_card_${st.categoryName.lowercase().replace(" ", "_")}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = st.categoryName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusChip(text = "$chipText • ${st.utilizationPercent}%", color = barColor)
                            }
                            LinearProgressIndicator(
                                progress = { fraction },
                                color = barColor,
                                trackColor = glass.pillFill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Spent ${Money(st.spentPaise).formatIndian(decimals = decimals)} of ${Money(st.limitPaise).formatIndian(decimals = decimals)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val remLabel = if (st.remainingPaise >= 0L) {
                                    "${Money(st.remainingPaise).formatIndian(decimals = decimals)} left"
                                } else {
                                    "Over by ${Money(-st.remainingPaise).formatIndian(decimals = decimals)}"
                                }
                                Text(
                                    text = remLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = barColor
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showBudgetSheet) {
        var chosenCatId by rememberSaveable(editingBudget) {
            mutableStateOf(editingBudget?.categoryId ?: activeCategories.firstOrNull()?.id.orEmpty())
        }
        var limitText by rememberSaveable(editingBudget) {
            mutableStateOf(
                editingBudget?.monthlyLimitPaise?.takeIf { it > 0L }?.let { (it / 100L).toString() } ?: ""
            )
        }
        var applyAllMonths by rememberSaveable(editingBudget) {
            mutableStateOf(editingBudget?.monthKey.isNullOrBlank())
        }

        val chosenCat = activeCategories.firstOrNull { it.id == chosenCatId } ?: activeCategories.firstOrNull()
        val parsedLimit = CashBankUiUtils.parseRupeesToPaise(limitText)

        GlassSheet(
            onDismissRequest = {
                showBudgetSheet = false
                editingBudget = null
            },
            title = if (editingBudget == null) "Set Category Budget" else "Edit Category Budget",
            subtitle = "Get notified at 80% warning and 100% limit",
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (editingBudget != null) {
                        VanijyaButton(
                            text = "Delete",
                            onClick = {
                                onDeleteBudget(editingBudget!!.id)
                                snackbar?.show("Budget removed", VanijyaSnackbarType.INFO)
                                showBudgetSheet = false
                                editingBudget = null
                            },
                            isOutlined = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    VanijyaButton(
                        text = "Save Budget",
                        onClick = {
                            if (chosenCat != null && parsedLimit > 0L) {
                                val now = System.currentTimeMillis()
                                onSaveBudget(
                                    BudgetEntity(
                                        id = editingBudget?.id ?: "bdg_${UUID.randomUUID().toString().take(10)}",
                                        companyId = companyId,
                                        categoryId = chosenCat.id,
                                        categoryName = chosenCat.name,
                                        monthKey = if (applyAllMonths) "" else selectedMonthKey,
                                        monthlyLimitPaise = parsedLimit,
                                        isActive = true,
                                        createdAt = editingBudget?.createdAt ?: now,
                                        updatedAt = now,
                                        isDeleted = false
                                    )
                                )
                                snackbar?.show("Budget saved for ${chosenCat.name}", VanijyaSnackbarType.SUCCESS)
                                showBudgetSheet = false
                                editingBudget = null
                            }
                        },
                        enabled = chosenCat != null && parsedLimit > 0L,
                        containerColor = EmeraldPrimary,
                        modifier = Modifier.weight(1.5f),
                        testTag = "budget_save_btn"
                    )
                }
            }
        ) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeCategories.forEach { cat ->
                    FilterChip(
                        selected = cat.id == chosenCat?.id,
                        onClick = { chosenCatId = cat.id },
                        label = { Text(cat.name, maxLines = 1) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }

            OutlinedTextField(
                value = limitText,
                onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) limitText = it },
                label = { Text("Monthly Limit (₹)") },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Apply every month", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                    Text(
                        text = if (applyAllMonths) "Default monthly limit for all months" else "Applies only to $selectedMonthLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = applyAllMonths, onCheckedChange = { applyAllMonths = it })
            }
        }
    }
}

// ============================================================================
// 3. OTHER INCOME SUB-SCREEN (INTEREST, COMMISSION, RENT RECEIVED, SCRAP SALE)
// ============================================================================

@Composable
fun OtherIncomeSubScreen(
    companyId: String,
    companyStateCode: String,
    otherIncomes: List<OtherIncomeEntity>,
    bankAccounts: List<BankAccountEntity>,
    parties: List<PartyEntity>,
    decimals: Int = 2,
    onSaveOtherIncome: (OtherIncomeEntity) -> Unit,
    onDeleteOtherIncome: (String) -> Unit,
    onBack: () -> Unit
) {
    val snackbar = LocalVanijyaSnackbar.current
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    val activeList = remember(otherIncomes) {
        otherIncomes.filter { !it.isDeleted }.sortedByDescending { it.incomeDate }
    }
    val totalIncomePaise = remember(activeList) { activeList.sumOf { it.amountPaise } }
    val activeBanks = remember(bankAccounts) { bankAccounts.filter { !it.isDeleted && it.isActive } }

    GlassSubScreen(
        onBack = onBack,
        title = "Other Income",
        subtitle = "Interest, commission, rent received & scrap sale",
        screenTestTag = "other_income_screen",
        scrollable = false
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Other Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(
                        amount = Money(totalIncomePaise),
                        decimals = decimals,
                        color = EmeraldPrimary,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "${activeList.size} entries • Included in Day Book, Cash Flow & P&L",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                VanijyaAddButton(
                    text = "Add Income",
                    onClick = { showAddSheet = true },
                    isOutlined = false,
                    containerColor = EmeraldPrimary,
                    testTag = "add_other_income_btn"
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeList.isEmpty()) {
                item {
                    VanijyaEmptyState(
                        icon = Icons.Default.TrendingUp,
                        title = "No other income recorded",
                        description = "Record non-sale receipts like bank interest, commission, rent received, or scrap sales."
                    )
                }
            } else {
                items(activeList, key = { it.id }) { item ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.category,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StatusChip(text = item.paymentMode, color = PurchaseBlue)
                                    if (item.isGstEnabled && item.gstTotalPaise > 0L) {
                                        StatusChip(text = "GST", color = VioletPrimary)
                                    }
                                }
                                val sub = listOfNotNull(
                                    CashBankUiUtils.formatDateShort(item.incomeDate),
                                    item.partyName.takeIf { it.isNotBlank() },
                                    item.note.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                AmountText(
                                    amount = Money(item.amountPaise),
                                    decimals = decimals,
                                    color = EmeraldPrimary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                IconButton(
                                    onClick = {
                                        onDeleteOtherIncome(item.id)
                                        snackbar?.show("Other income deleted and reversed", VanijyaSnackbarType.INFO)
                                    },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete other income",
                                        tint = CoralError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showAddSheet) {
        var category by rememberSaveable { mutableStateOf(Step5BConstants.otherIncomeCategories.first()) }
        var amountText by rememberSaveable { mutableStateOf("") }
        var paymentMode by rememberSaveable { mutableStateOf("BANK") }
        var bankId by rememberSaveable {
            mutableStateOf(activeBanks.firstOrNull { it.isDefault }?.id ?: activeBanks.firstOrNull()?.id.orEmpty())
        }
        var partyName by rememberSaveable { mutableStateOf("") }
        var refNo by rememberSaveable { mutableStateOf("") }
        var note by rememberSaveable { mutableStateOf("") }
        var isGst by rememberSaveable { mutableStateOf(false) }
        var gstRateBps by rememberSaveable { mutableIntStateOf(1800) }

        val amountPaise = CashBankUiUtils.parseRupeesToPaise(amountText)
        val split = ExpenseGstCalculator.computeFromTotalInclusive(
            totalAmountPaise = amountPaise,
            isGstEnabled = isGst,
            gstRateBps = gstRateBps,
            companyStateCode = companyStateCode
        )
        val chosenBank = activeBanks.firstOrNull { it.id == bankId } ?: activeBanks.firstOrNull()

        GlassSheet(
            onDismissRequest = { showAddSheet = false },
            title = "Record Other Income",
            subtitle = "Posts to Cash/Bank ledger & Financial Reports",
            bottomBar = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VanijyaButton(text = "Cancel", onClick = { showAddSheet = false }, isOutlined = true, modifier = Modifier.weight(1f))
                    VanijyaButton(
                        text = "Save Income",
                        onClick = {
                            if (amountPaise > 0L) {
                                val now = System.currentTimeMillis()
                                val isCash = paymentMode == "CASH"
                                val matchedParty = parties.firstOrNull { !it.isDeleted && it.name.equals(partyName.trim(), ignoreCase = true) }
                                onSaveOtherIncome(
                                    OtherIncomeEntity(
                                        id = "inc_${UUID.randomUUID().toString().take(12)}",
                                        companyId = companyId,
                                        incomeNumber = "INC-${(now % 100000L).toString().padStart(5, '0')}",
                                        incomeDate = now,
                                        category = category,
                                        amountPaise = amountPaise,
                                        taxablePaise = split.taxablePaise,
                                        isGstEnabled = isGst,
                                        gstRateBps = if (isGst) gstRateBps else 0,
                                        cgstPaise = split.cgstPaise,
                                        sgstPaise = split.sgstPaise,
                                        igstPaise = split.igstPaise,
                                        gstTotalPaise = split.gstTotalPaise,
                                        partyId = matchedParty?.id.orEmpty(),
                                        partyName = partyName.trim(),
                                        paymentMode = paymentMode,
                                        bankAccountId = if (isCash) "" else chosenBank?.id.orEmpty(),
                                        bankAccountName = if (isCash) "" else chosenBank?.accountName.orEmpty(),
                                        referenceNo = refNo.trim(),
                                        note = note.trim(),
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                )
                                snackbar?.show("Other income saved", VanijyaSnackbarType.SUCCESS)
                                showAddSheet = false
                            }
                        },
                        enabled = amountPaise > 0L,
                        containerColor = EmeraldPrimary,
                        modifier = Modifier.weight(1.5f),
                        testTag = "other_income_save_btn"
                    )
                }
            }
        ) {
            Text("Income Category", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Step5BConstants.otherIncomeCategories.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat, maxLines = 1) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) amountText = it },
                label = { Text("Amount Received (₹)") },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("other_income_amount_input")
            )

            Text("Received In", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("BANK", "UPI", "CASH", "CHEQUE").forEach { mode ->
                    FilterChip(
                        selected = paymentMode == mode,
                        onClick = { paymentMode = mode },
                        label = { Text(mode, maxLines = 1) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }

            if (paymentMode != "CASH" && activeBanks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeBanks.forEach { bank ->
                        FilterChip(
                            selected = bank.id == chosenBank?.id,
                            onClick = { bankId = bank.id },
                            label = { Text(bank.accountName, maxLines = 1) },
                            colors = vanijyaFilterChipColors()
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Include GST", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                Switch(checked = isGst, onCheckedChange = { isGst = it })
            }
            if (isGst) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(500 to "5%", 1200 to "12%", 1800 to "18%").forEach { (bps, lbl) ->
                        FilterChip(
                            selected = gstRateBps == bps,
                            onClick = { gstRateBps = bps },
                            label = { Text(lbl) },
                            colors = vanijyaFilterChipColors()
                        )
                    }
                }
            }

            OutlinedTextField(
                value = partyName,
                onValueChange = { partyName = it },
                label = { Text("Received From (Optional)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = refNo,
                onValueChange = { refNo = it },
                label = { Text("Reference / UTR No. (Optional)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// ============================================================================
// 4. RECURRING EXPENSES SUB-SCREEN (DAILY, WEEKLY, MONTHLY, YEARLY + AUTO/ASK)
// ============================================================================

@Composable
fun RecurringExpensesSubScreen(
    companyId: String,
    categories: List<ExpenseCategoryEntity>,
    bankAccounts: List<BankAccountEntity>,
    recurringExpenses: List<RecurringTemplateEntity>,
    decimals: Int = 2,
    onSaveRecurring: (RecurringTemplateEntity) -> Unit,
    onDeleteRecurring: (String) -> Unit,
    onPostNow: (String) -> Unit,
    onBack: () -> Unit
) {
    val snackbar = LocalVanijyaSnackbar.current
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    val activeList = remember(recurringExpenses) {
        recurringExpenses.filter { !it.isDeleted }.sortedBy { it.nextRunDate }
    }
    val activeCategories = remember(categories) {
        val list = categories.filter { !it.isDeleted && it.isActive }.sortedBy { it.sortOrder }
        list.ifEmpty { Step5BConstants.buildDefaultCategoryEntities(companyId.ifBlank { "default" }) }
    }
    val activeBanks = remember(bankAccounts) { bankAccounts.filter { !it.isDeleted && it.isActive } }

    GlassSubScreen(
        onBack = onBack,
        title = "Recurring Expenses",
        subtitle = "Daily, weekly, monthly or yearly • Auto-post or Ask me",
        screenTestTag = "recurring_expenses_screen",
        scrollable = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.End
        ) {
            VanijyaAddButton(
                text = "Add Recurring",
                onClick = { showAddSheet = true },
                isOutlined = false,
                containerColor = EmeraldPrimary,
                testTag = "add_recurring_expense_btn"
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (activeList.isEmpty()) {
                item {
                    VanijyaEmptyState(
                        icon = Icons.Default.Autorenew,
                        title = "No recurring expenses scheduled",
                        description = "Automate rent, electricity, internet, or subscriptions with Auto-post or Ask me reminders."
                    )
                }
            } else {
                items(activeList, key = { it.id }) { tpl ->
                    val isAuto = tpl.postingMode == Step5BConstants.POSTING_AUTO
                    val isDue = tpl.isActive && tpl.nextRunDate <= System.currentTimeMillis()
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tpl.templateTitle.ifBlank { tpl.categoryName },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tpl.categoryName} • ${tpl.frequency.lowercase().replaceFirstChar { it.uppercase() }} • ${tpl.paymentMode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AmountText(
                                    amount = Money(tpl.estimatedGrandTotalPaise),
                                    decimals = decimals,
                                    color = CoralError,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusChip(
                                        text = if (isAuto) "Auto-post" else "Ask me",
                                        color = if (isAuto) EmeraldPrimary else AmberSale
                                    )
                                    StatusChip(
                                        text = "Next: ${CashBankUiUtils.formatDateShort(tpl.nextRunDate)}",
                                        color = if (isDue) CoralError else PurchaseBlue
                                    )
                                }
                                Switch(
                                    checked = tpl.isActive,
                                    onCheckedChange = { active ->
                                        onSaveRecurring(tpl.copy(isActive = active, updatedAt = System.currentTimeMillis()))
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        onDeleteRecurring(tpl.id)
                                        snackbar?.show("Recurring rule deleted", VanijyaSnackbarType.INFO)
                                    }
                                ) {
                                    Text("Delete", color = CoralError)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                VanijyaButton(
                                    text = "Post Now",
                                    onClick = {
                                        onPostNow(tpl.id)
                                        snackbar?.show("Recurring expense posted to ledger", VanijyaSnackbarType.SUCCESS)
                                    },
                                    icon = Icons.Default.PlayArrow,
                                    containerColor = EmeraldPrimary,
                                    testTag = "post_recurring_now_${tpl.id}"
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showAddSheet) {
        var title by rememberSaveable { mutableStateOf("") }
        var catId by rememberSaveable { mutableStateOf(activeCategories.firstOrNull()?.id.orEmpty()) }
        var amountText by rememberSaveable { mutableStateOf("") }
        var frequency by rememberSaveable { mutableStateOf("MONTHLY") }
        var postingMode by rememberSaveable { mutableStateOf(Step5BConstants.POSTING_AUTO) }
        var paymentMode by rememberSaveable { mutableStateOf("BANK") }
        var bankId by rememberSaveable {
            mutableStateOf(activeBanks.firstOrNull { it.isDefault }?.id ?: activeBanks.firstOrNull()?.id.orEmpty())
        }
        var vendorName by rememberSaveable { mutableStateOf("") }

        val chosenCat = activeCategories.firstOrNull { it.id == catId } ?: activeCategories.firstOrNull()
        val chosenBank = activeBanks.firstOrNull { it.id == bankId } ?: activeBanks.firstOrNull()
        val amountPaise = CashBankUiUtils.parseRupeesToPaise(amountText)

        GlassSheet(
            onDismissRequest = { showAddSheet = false },
            title = "New Recurring Expense",
            subtitle = "Runs via offline WorkManager with local notifications",
            bottomBar = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VanijyaButton(text = "Cancel", onClick = { showAddSheet = false }, isOutlined = true, modifier = Modifier.weight(1f))
                    VanijyaButton(
                        text = "Save Schedule",
                        onClick = {
                            if (chosenCat != null && amountPaise > 0L) {
                                val now = System.currentTimeMillis()
                                val isCash = paymentMode == "CASH"
                                onSaveRecurring(
                                    RecurringTemplateEntity(
                                        id = "recexp_${UUID.randomUUID().toString().take(10)}",
                                        companyId = companyId,
                                        templateTitle = title.trim().ifBlank { "${chosenCat.name} ($frequency)" },
                                        docType = Step5BConstants.RECURRING_DOC_TYPE_EXPENSE,
                                        partyId = "",
                                        partyName = vendorName.trim(),
                                        frequency = frequency,
                                        nextRunDate = RecurringExpenseEngine.computeNextRunDateMs(now, frequency),
                                        defaultRatePaise = amountPaise,
                                        estimatedGrandTotalPaise = amountPaise,
                                        categoryId = chosenCat.id,
                                        categoryName = chosenCat.name,
                                        paymentMode = paymentMode,
                                        bankAccountId = if (isCash) "" else chosenBank?.id.orEmpty(),
                                        bankAccountName = if (isCash) "" else chosenBank?.accountName.orEmpty(),
                                        postingMode = postingMode,
                                        isActive = true,
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                )
                                snackbar?.show("Recurring expense scheduled", VanijyaSnackbarType.SUCCESS)
                                showAddSheet = false
                            }
                        },
                        enabled = chosenCat != null && amountPaise > 0L,
                        containerColor = EmeraldPrimary,
                        modifier = Modifier.weight(1.5f),
                        testTag = "recurring_save_btn"
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title (e.g., Shop Rent)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) amountText = it },
                label = { Text("Amount (₹)") },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Category", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeCategories.forEach { cat ->
                    FilterChip(
                        selected = cat.id == chosenCat?.id,
                        onClick = { catId = cat.id },
                        label = { Text(cat.name, maxLines = 1) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
            Text("Frequency", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly", "YEARLY" to "Yearly").forEach { (id, lbl) ->
                    FilterChip(
                        selected = frequency == id,
                        onClick = { frequency = id },
                        label = { Text(lbl) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
            Text("When Due", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = postingMode == Step5BConstants.POSTING_AUTO,
                    onClick = { postingMode = Step5BConstants.POSTING_AUTO },
                    label = { Text("Auto-post") },
                    colors = vanijyaFilterChipColors()
                )
                FilterChip(
                    selected = postingMode == Step5BConstants.POSTING_ASK,
                    onClick = { postingMode = Step5BConstants.POSTING_ASK },
                    label = { Text("Ask me") },
                    colors = vanijyaFilterChipColors()
                )
            }
            Text("Payment Mode", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Step5BConstants.expensePaymentModes.forEach { mode ->
                    FilterChip(
                        selected = paymentMode == mode,
                        onClick = { paymentMode = mode },
                        label = { Text(mode) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
            OutlinedTextField(
                value = vendorName,
                onValueChange = { vendorName = it },
                label = { Text("Vendor / Payee (Optional)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
