package com.example.feature.cash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.ExpenseEntity
import com.example.core.designsystem.SegmentedTabs
import com.example.core.model.BankAccountCalculator
import com.example.core.model.CashBookCalculator
import com.example.core.model.Money
import com.example.ui.theme.LocalVanijyaGlass

private enum class ExpensesOverlayScreen {
    NONE,
    EXPENSE_FORM,
    OTHER_INCOME,
    BUDGETS,
    RECURRING,
    CATEGORIES
}

/**
 * Full-screen Cash & Bank Hub (NOT a bottom tab — launched from Dashboard Hero Card,
 * Dashboard Expenses/All Features grid, More quick-action sheet, and avatar menu).
 * Top bar + scrollable SegmentedTabs: Cash Book, Bank, Expenses, Loans.
 */
@Composable
fun CashBankFoundationScreen(
    data: CashBankScreenData = CashBankScreenData(),
    callbacks: CashBankScreenCallbacks = CashBankScreenCallbacks(),
    initialTab: CashBankTab = CashBankTab.CASH_BOOK,
    openAddExpenseOnLaunch: Boolean = false,
    onConsumeOpenAddExpense: () -> Unit = {}
) {
    val glass = LocalVanijyaGlass.current
    var selectedTabIndex by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.ordinal) }
    val tabs = remember { CashBankTab.entries }

    var activeOverlayName by rememberSaveable { mutableStateOf(ExpensesOverlayScreen.NONE.name) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    val activeOverlay = remember(activeOverlayName) {
        runCatching { ExpensesOverlayScreen.valueOf(activeOverlayName) }.getOrDefault(ExpensesOverlayScreen.NONE)
    }

    LaunchedEffect(openAddExpenseOnLaunch) {
        if (openAddExpenseOnLaunch) {
            selectedTabIndex = CashBankTab.EXPENSES.ordinal
            editingExpense = null
            activeOverlayName = ExpensesOverlayScreen.EXPENSE_FORM.name
            onConsumeOpenAddExpense()
        }
    }

    val companyId = data.activeCompany?.id ?: "default"
    val companyStateCode = data.activeCompany?.stateCode.orEmpty()

    when (activeOverlay) {
        ExpensesOverlayScreen.EXPENSE_FORM -> {
            ExpenseFormScreen(
                companyId = companyId,
                companyStateCode = companyStateCode,
                existingExpense = editingExpense,
                categories = data.expenseCategories,
                bankAccounts = data.bankAccounts,
                parties = data.parties,
                decimals = data.decimals,
                onSaveExpense = callbacks.onSaveExpense,
                onSaveCategory = callbacks.onSaveExpenseCategory,
                onDismiss = {
                    editingExpense = null
                    activeOverlayName = ExpensesOverlayScreen.NONE.name
                },
                tdsSections = data.tdsSections,
                existingTdsEntries = data.tdsEntries,
                onRecordSuggestedTds = callbacks.onSaveTdsEntry
            )
            return
        }

        ExpensesOverlayScreen.OTHER_INCOME -> {
            OtherIncomeSubScreen(
                companyId = companyId,
                companyStateCode = companyStateCode,
                otherIncomes = data.otherIncomes,
                bankAccounts = data.bankAccounts,
                parties = data.parties,
                decimals = data.decimals,
                onSaveOtherIncome = callbacks.onSaveOtherIncome,
                onDeleteOtherIncome = callbacks.onDeleteOtherIncome,
                onBack = { activeOverlayName = ExpensesOverlayScreen.NONE.name }
            )
            return
        }

        ExpensesOverlayScreen.BUDGETS -> {
            BudgetsSubScreen(
                companyId = companyId,
                categories = data.expenseCategories,
                expenses = data.expenses,
                budgets = data.budgets,
                decimals = data.decimals,
                onSaveBudget = callbacks.onSaveBudget,
                onDeleteBudget = callbacks.onDeleteBudget,
                onBack = { activeOverlayName = ExpensesOverlayScreen.NONE.name }
            )
            return
        }

        ExpensesOverlayScreen.RECURRING -> {
            RecurringExpensesSubScreen(
                companyId = companyId,
                categories = data.expenseCategories,
                bankAccounts = data.bankAccounts,
                recurringExpenses = data.recurringExpenses,
                decimals = data.decimals,
                onSaveRecurring = callbacks.onSaveRecurringExpense,
                onDeleteRecurring = callbacks.onDeleteRecurringExpense,
                onPostNow = callbacks.onPostRecurringExpenseNow,
                onBack = { activeOverlayName = ExpensesOverlayScreen.NONE.name }
            )
            return
        }

        ExpensesOverlayScreen.CATEGORIES -> {
            ExpenseCategoriesSubScreen(
                companyId = companyId,
                categories = data.expenseCategories,
                onSaveCategory = callbacks.onSaveExpenseCategory,
                onBack = { activeOverlayName = ExpensesOverlayScreen.NONE.name }
            )
            return
        }

        ExpensesOverlayScreen.NONE -> Unit
    }

    BackHandler(onBack = callbacks.onBack)

    val totalCashPaise = remember(data.cashEntries) {
        CashBookCalculator.totalCashBalancePaise(data.cashEntries)
    }
    val totalBankPaise = remember(data.bankAccounts, data.bankEntries) {
        BankAccountCalculator.totalActiveBankBalancePaise(data.bankAccounts, data.bankEntries)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cash_bank_hub_screen")
    ) {
        // Full-Screen Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = callbacks.onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(glass.pillFill)
                    .border(1.dp, glass.borderGradientStart, CircleShape)
                    .testTag("cash_bank_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Cash & Bank",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitleText = if (data.hideAmounts) {
                    "Cash ₹•••• • Bank ₹••••"
                } else {
                    "Cash ${Money(totalCashPaise).formatIndian(decimals = data.decimals)} • Bank ${Money(totalBankPaise).formatIndian(decimals = data.decimals)}"
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Scrollable SegmentedTabs: Cash Book, Bank, Expenses, Loans
        SegmentedTabs(
            tabs = tabs.map { it.label },
            selectedIndex = selectedTabIndex,
            onTabSelected = { selectedTabIndex = it },
            scrollable = true,
            testTagPrefix = "cash_bank_tab",
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (tabs[selectedTabIndex.coerceIn(0, tabs.lastIndex)]) {
                CashBankTab.CASH_BOOK -> CashBookTab(
                    data = data,
                    callbacks = callbacks
                )

                CashBankTab.BANK -> BankAccountsTab(
                    data = data,
                    callbacks = callbacks
                )

                CashBankTab.EXPENSES -> ExpensesTab(
                    data = data,
                    callbacks = callbacks,
                    onOpenExpenseForm = { target ->
                        editingExpense = target
                        activeOverlayName = ExpensesOverlayScreen.EXPENSE_FORM.name
                    },
                    onOpenOtherIncome = { activeOverlayName = ExpensesOverlayScreen.OTHER_INCOME.name },
                    onOpenBudgets = { activeOverlayName = ExpensesOverlayScreen.BUDGETS.name },
                    onOpenRecurring = { activeOverlayName = ExpensesOverlayScreen.RECURRING.name },
                    onOpenCategories = { activeOverlayName = ExpensesOverlayScreen.CATEGORIES.name }
                )

                CashBankTab.LOANS -> LoansTab(
                    data = data,
                    callbacks = callbacks
                )
            }
        }
    }
}
