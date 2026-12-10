package com.example.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FinancialYearEntity
import com.example.core.database.FyClosingSnapshotEntity
import com.example.core.database.ItemEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollPaymentEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.TxnEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaCheckboxColors
import com.example.core.designsystem.vanijyaSwitchColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.Money
import com.example.core.model.Step7B1Constants
import com.example.core.model.StockCostingMethod
import com.example.feature.cash.CashBankUiUtils
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Bundled Step 7B-1 finance settings properties passed through [SettingsReconciliationProps]
 * to keep composable parameter counts well under ART limits.
 */
data class Step7B1SettingsProps(
    val openingBalances: List<OpeningBalanceEntity> = emptyList(),
    val capitalEntries: List<CapitalEntryEntity> = emptyList(),
    val accountHeadMappings: List<AccountHeadMappingEntity> = emptyList(),
    val fyClosingSnapshots: List<FyClosingSnapshotEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val bankEntries: List<BankEntryEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val stockCostLayers: List<StockCostLayerEntity> = emptyList(),
    val transactions: List<TxnEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val otherIncomes: List<OtherIncomeEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanSchedules: List<LoanScheduleEntity> = emptyList(),
    val payrollLines: List<PayrollLineEntity> = emptyList(),
    val payrollPayments: List<PayrollPaymentEntity> = emptyList(),
    val advanceLoans: List<AdvanceLoanEntity> = emptyList(),
    val onSaveOpeningBalances: (String, List<OpeningBalanceEntity>, () -> Unit) -> Unit = { _, _, cb -> cb() },
    val onSaveAccountHeadMapping: (AccountHeadMappingEntity, (AccountHeadMappingEntity) -> Unit) -> Unit = { m, cb -> cb(m) },
    val onCloseFinancialYear: (
        FyClosingSnapshotEntity,
        String,
        List<OpeningBalanceEntity>,
        FinancialYearEntity?,
        Boolean,
        () -> Unit
    ) -> Unit = { _, _, _, _, _, cb -> cb() },
    val onToggleFyLock: (String, Boolean, String, () -> Unit) -> Unit = { _, _, _, cb -> cb() },
    val reportFavourites: List<com.example.core.database.ReportFavouriteEntity> = emptyList(),
    val onToggleReportFavourite: (String) -> Unit = {},
    val onRecordReportOpened: (String) -> Unit = {}
)

private fun paiseToRupeeInput(paise: Long): String {
    if (paise == 0L) return ""
    val whole = paise / 100L
    val frac = abs(paise % 100L)
    return if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
}

private fun formatDateShort(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(ms))
}

// ============================================================================
// 1. OPENING BALANCES WIZARD (Settings > Data > Opening balances)
// ============================================================================

@Composable
fun OpeningBalancesWizardScreen(
    companyId: String,
    fyStartMonth: Int,
    decimals: Int,
    hideAmounts: Boolean,
    props: Step7B1SettingsProps,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()
    val availableFys = remember(fyStartMonth) {
        FinancialYearRangeHelper.availableFinancialYears(fyStartMonth = fyStartMonth)
    }
    val defaultFy = remember(fyStartMonth) {
        FinancialYearRangeHelper.fyCodeFor(
            FinancialYearRangeHelper.fyStartYearFor(System.currentTimeMillis(), fyStartMonth)
        )
    }
    var selectedFy by rememberSaveable { mutableStateOf(defaultFy) }

    val fyStartYear = remember(selectedFy, fyStartMonth) {
        FinancialYearRangeHelper.parseFyStartYear(selectedFy, fyStartMonth = fyStartMonth)
    }
    val (fyStartMs, _) = remember(fyStartYear, fyStartMonth) {
        FinancialYearRangeHelper.fyBoundsMs(fyStartYear, fyStartMonth)
    }
    val fyOpenings = remember(props.openingBalances, selectedFy) {
        props.openingBalances.filter { !it.isDeleted && it.fyCode == selectedFy }
    }
    val activeBanks = remember(props.bankAccounts) {
        props.bankAccounts.filter { !it.isDeleted && it.isActive }
    }

    // Default debtors/creditors summary from party openings if not yet stored in opening_balance
    val defaultDebtorsPaise = remember(props.parties) {
        props.parties.filter { !it.isDeleted && it.openingBalancePaise > 0L }.sumOf { it.openingBalancePaise }
    }
    val defaultCreditorsPaise = remember(props.parties) {
        props.parties.filter { !it.isDeleted && it.openingBalancePaise < 0L }.sumOf { -it.openingBalancePaise }
    }

    var cashText by remember(selectedFy, fyOpenings) {
        mutableStateOf(
            paiseToRupeeInput(fyOpenings.filter { it.headType == Step7B1Constants.HEAD_CASH }.sumOf { it.amountPaise })
        )
    }
    val bankTexts = remember(selectedFy, fyOpenings, activeBanks) {
        mutableStateMapOf<String, String>().apply {
            if (activeBanks.isEmpty()) {
                val amt = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_BANK }.sumOf { it.amountPaise }
                put("bank_generic", paiseToRupeeInput(amt))
            } else {
                activeBanks.forEach { bank ->
                    val existing = fyOpenings.firstOrNull {
                        it.headType == Step7B1Constants.HEAD_BANK && it.accountRefId == bank.id
                    }?.amountPaise ?: bank.openingBalancePaise
                    put(bank.id, paiseToRupeeInput(existing))
                }
            }
        }
    }
    var stockText by remember(selectedFy, fyOpenings) {
        mutableStateOf(
            paiseToRupeeInput(fyOpenings.filter { it.headType == Step7B1Constants.HEAD_STOCK }.sumOf { it.amountPaise })
        )
    }
    var debtorsText by remember(selectedFy, fyOpenings, defaultDebtorsPaise) {
        val stored = fyOpenings.firstOrNull { it.headType == Step7B1Constants.HEAD_DEBTORS }?.amountPaise
        mutableStateOf(paiseToRupeeInput(stored ?: defaultDebtorsPaise))
    }
    var creditorsText by remember(selectedFy, fyOpenings, defaultCreditorsPaise) {
        val stored = fyOpenings.firstOrNull { it.headType == Step7B1Constants.HEAD_CREDITORS }?.amountPaise
        mutableStateOf(paiseToRupeeInput(stored ?: defaultCreditorsPaise))
    }
    var loansTakenText by remember(selectedFy, fyOpenings) {
        mutableStateOf(
            paiseToRupeeInput(fyOpenings.filter { it.headType == Step7B1Constants.HEAD_LOAN_TAKEN }.sumOf { it.amountPaise })
        )
    }
    var loansGivenText by remember(selectedFy, fyOpenings) {
        mutableStateOf(
            paiseToRupeeInput(fyOpenings.filter { it.headType == Step7B1Constants.HEAD_LOAN_GIVEN }.sumOf { it.amountPaise })
        )
    }
    var fixedAssetsText by remember(selectedFy, fyOpenings) {
        mutableStateOf(
            paiseToRupeeInput(fyOpenings.filter { it.headType == Step7B1Constants.HEAD_FIXED_ASSET }.sumOf { it.amountPaise })
        )
    }
    var depRatePctText by remember(selectedFy, fyOpenings) {
        val existingBps = fyOpenings.firstOrNull { it.headType == Step7B1Constants.HEAD_FIXED_ASSET }?.depreciationRateBps ?: 1000
        mutableStateOf((existingBps / 100).toString())
    }
    var capitalText by remember(selectedFy, fyOpenings) {
        mutableStateOf(
            paiseToRupeeInput(fyOpenings.filter { it.headType == Step7B1Constants.HEAD_CAPITAL }.sumOf { it.amountPaise })
        )
    }

    val draftEntries = remember(
        selectedFy,
        fyStartMs,
        companyId,
        cashText,
        bankTexts.toMap(),
        stockText,
        debtorsText,
        creditorsText,
        loansTakenText,
        loansGivenText,
        fixedAssetsText,
        depRatePctText,
        capitalText,
        activeBanks
    ) {
        val now = System.currentTimeMillis()
        val fyKey = selectedFy.replace(" ", "_")
        val list = mutableListOf<OpeningBalanceEntity>()
        fun addRow(
            suffix: String,
            headType: String,
            name: String,
            amountPaise: Long,
            side: String,
            refId: String = "",
            depBps: Int = 0
        ) {
            if (amountPaise <= 0L) return
            list += OpeningBalanceEntity(
                id = "ob_${companyId}_${fyKey}_$suffix",
                companyId = companyId,
                fyCode = selectedFy,
                asOfDateMs = fyStartMs,
                headType = headType,
                accountRefId = refId,
                accountName = name,
                amountPaise = amountPaise,
                side = side,
                depreciationRateBps = depBps,
                createdAt = now,
                updatedAt = now
            )
        }

        addRow("cash", Step7B1Constants.HEAD_CASH, "Opening Cash in Hand", CashBankUiUtils.parseRupeesToPaise(cashText), Step7B1Constants.SIDE_ASSET)
        if (activeBanks.isEmpty()) {
            addRow("bank_generic", Step7B1Constants.HEAD_BANK, "Bank Accounts", CashBankUiUtils.parseRupeesToPaise(bankTexts["bank_generic"].orEmpty()), Step7B1Constants.SIDE_ASSET)
        } else {
            activeBanks.forEach { bank ->
                addRow(
                    suffix = "bank_${bank.id}",
                    headType = Step7B1Constants.HEAD_BANK,
                    name = bank.accountName,
                    amountPaise = CashBankUiUtils.parseRupeesToPaise(bankTexts[bank.id].orEmpty()),
                    side = Step7B1Constants.SIDE_ASSET,
                    refId = bank.id
                )
            }
        }
        addRow("stock", Step7B1Constants.HEAD_STOCK, "Opening Stock", CashBankUiUtils.parseRupeesToPaise(stockText), Step7B1Constants.SIDE_ASSET)
        addRow("debtors", Step7B1Constants.HEAD_DEBTORS, "Sundry Debtors (Receivables)", CashBankUiUtils.parseRupeesToPaise(debtorsText), Step7B1Constants.SIDE_ASSET)
        addRow("loans_given", Step7B1Constants.HEAD_LOAN_GIVEN, "Loans Given", CashBankUiUtils.parseRupeesToPaise(loansGivenText), Step7B1Constants.SIDE_ASSET)
        val depBps = ((depRatePctText.trim().toIntOrNull() ?: 10).coerceIn(0, 100)) * 100
        addRow("fixed_assets", Step7B1Constants.HEAD_FIXED_ASSET, "Fixed Assets", CashBankUiUtils.parseRupeesToPaise(fixedAssetsText), Step7B1Constants.SIDE_ASSET, depBps = depBps)

        addRow("creditors", Step7B1Constants.HEAD_CREDITORS, "Sundry Creditors (Payables)", CashBankUiUtils.parseRupeesToPaise(creditorsText), Step7B1Constants.SIDE_LIABILITY)
        addRow("loans_taken", Step7B1Constants.HEAD_LOAN_TAKEN, "Loans Taken", CashBankUiUtils.parseRupeesToPaise(loansTakenText), Step7B1Constants.SIDE_LIABILITY)
        addRow("capital", Step7B1Constants.HEAD_CAPITAL, "Owner's Opening Capital", CashBankUiUtils.parseRupeesToPaise(capitalText), Step7B1Constants.SIDE_EQUITY)
        list
    }

    val diffCheck = remember(draftEntries) {
        FinancialStatementsEngine.computeOpeningBalanceDifference(draftEntries)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsSubScreenScaffold(
            title = "Opening balances",
            subtitle = "As of ${formatDateShort(fyStartMs)} ($selectedFy)",
            showBackButton = showBackButton,
            onBack = onBack,
            listState = listState,
            snackbarHostState = snackbar.hostState,
            screenTestTag = "settings_sub_opening_balances"
        ) {
            // FY Selector + Live Difference Card
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("opening_balances_diff_card"),
                    cornerRadius = 22.dp,
                    accentTint = if (diffCheck.isBalanced) EmeraldPrimary else AmberSale,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterDropdownChip(
                            spec = FilterSpec(
                                key = "ob_fy",
                                label = "FY",
                                options = availableFys.map { FilterOption(it, it) },
                                selectedIds = setOf(selectedFy),
                                defaultOptionId = defaultFy,
                                testTag = "opening_balances_fy_dropdown"
                            ),
                            onSelectionChange = { ids -> ids.firstOrNull()?.let { selectedFy = it } }
                        )
                        StatusChip(status = if (diffCheck.isBalanced) "Balanced" else "Unbalanced")
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total Assets", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(diffCheck.totalAssetsPaise),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                decimals = decimals,
                                masked = hideAmounts
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Liabilities + Capital", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(diffCheck.totalLiabilitiesAndCapitalPaise),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                decimals = decimals,
                                masked = hideAmounts
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (diffCheck.isBalanced) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                                contentDescription = "Difference status",
                                tint = if (diffCheck.isBalanced) EmeraldPrimary else AmberSale,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Difference",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        AmountText(
                            amount = Money(abs(diffCheck.differencePaise)),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (diffCheck.isBalanced) EmeraldPrimary else CoralError,
                            decimals = decimals,
                            masked = hideAmounts
                        )
                    }
                    if (!diffCheck.isBalanced) {
                        Spacer(Modifier.height(8.dp))
                        val impliedCapital = (diffCheck.totalAssetsPaise - (
                            CashBankUiUtils.parseRupeesToPaise(creditorsText) +
                                CashBankUiUtils.parseRupeesToPaise(loansTakenText)
                            )).coerceAtLeast(0L)
                        VanijyaButton(
                            text = "Set Owner Capital to Balance",
                            icon = Icons.Default.AutoFixHigh,
                            isOutlined = true,
                            onClick = {
                                capitalText = paiseToRupeeInput(impliedCapital)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "opening_balances_autobalance_btn"
                        )
                    }
                }
            }

            // Assets Section
            item {
                SettingsGroupCard(
                    sectionTitle = "Assets (as of ${formatDateShort(fyStartMs)})",
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = cashText,
                            onValueChange = { cashText = it },
                            label = { Text("Opening Cash in Hand (₹)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ob_input_cash")
                        )
                        if (activeBanks.isEmpty()) {
                            OutlinedTextField(
                                value = bankTexts["bank_generic"].orEmpty(),
                                onValueChange = { bankTexts["bank_generic"] = it },
                                label = { Text("Opening Bank Balance (₹)") },
                                singleLine = true,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ob_input_bank_generic")
                            )
                        } else {
                            activeBanks.forEach { bank ->
                                OutlinedTextField(
                                    value = bankTexts[bank.id].orEmpty(),
                                    onValueChange = { bankTexts[bank.id] = it },
                                    label = { Text("Bank: ${bank.accountName} (₹)") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ob_input_bank_${bank.id}")
                                )
                            }
                        }
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = { stockText = it },
                            label = { Text("Opening Stock Value (₹)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ob_input_stock")
                        )
                        OutlinedTextField(
                            value = debtorsText,
                            onValueChange = { debtorsText = it },
                            label = { Text("Opening Sundry Debtors / Party Receivables (₹)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ob_input_debtors")
                        )
                        OutlinedTextField(
                            value = loansGivenText,
                            onValueChange = { loansGivenText = it },
                            label = { Text("Loans Given (₹)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ob_input_loans_given")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = fixedAssetsText,
                                onValueChange = { fixedAssetsText = it },
                                label = { Text("Fixed Assets (₹)") },
                                singleLine = true,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("ob_input_fixed_assets")
                            )
                            OutlinedTextField(
                                value = depRatePctText,
                                onValueChange = { depRatePctText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Dep. % p.a.") },
                                singleLine = true,
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("ob_input_dep_rate")
                            )
                        }
                    }
                }
            }

            // Liabilities & Owner Capital Section
            item {
                SettingsGroupCard(
                    sectionTitle = "Liabilities & Owner's Opening Capital",
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = creditorsText,
                            onValueChange = { creditorsText = it },
                            label = { Text("Opening Sundry Creditors / Party Payables (₹)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ob_input_creditors")
                        )
                        OutlinedTextField(
                            value = loansTakenText,
                            onValueChange = { loansTakenText = it },
                            label = { Text("Loans Taken (₹)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ob_input_loans_taken")
                        )
                        OutlinedTextField(
                            value = capitalText,
                            onValueChange = { capitalText = it },
                            label = { Text("Owner's Opening Capital (₹)") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ob_input_capital")
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(84.dp)) }
        }

        BottomActionBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            testTag = "opening_balances_bottom_bar"
        ) {
            VanijyaButton(
                text = "Save Opening Balances",
                onClick = {
                    props.onSaveOpeningBalances(selectedFy, draftEntries) {
                        snackbar.show("Opening balances saved for $selectedFy", VanijyaSnackbarType.SUCCESS)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "opening_balances_save_btn"
            )
        }
    }
}

// ============================================================================
// 2. CLOSE FINANCIAL YEAR HELPER (Settings > Data > Close financial year)
// ============================================================================

@Composable
fun CloseFinancialYearScreen(
    companyId: String,
    fyStartMonth: Int,
    stockCostingMethod: StockCostingMethod,
    decimals: Int,
    hideAmounts: Boolean,
    props: Step7B1SettingsProps,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()
    val availableFys = remember(fyStartMonth) {
        FinancialYearRangeHelper.availableFinancialYears(fyStartMonth = fyStartMonth)
    }
    val defaultFy = remember(fyStartMonth) {
        FinancialYearRangeHelper.fyCodeFor(
            FinancialYearRangeHelper.fyStartYearFor(System.currentTimeMillis(), fyStartMonth)
        )
    }
    var selectedFy by rememberSaveable { mutableStateOf(defaultFy) }
    var checkReconciled by rememberSaveable { mutableStateOf(false) }
    var checkBackup by rememberSaveable { mutableStateOf(false) }
    var checkGst by rememberSaveable { mutableStateOf(false) }
    var lockClosedYear by rememberSaveable { mutableStateOf(false) }
    var closingNotes by rememberSaveable { mutableStateOf("") }
    var unlockDialogFyCode by rememberSaveable { mutableStateOf<String?>(null) }
    var unlockReason by rememberSaveable { mutableStateOf("") }

    val window = remember(selectedFy, fyStartMonth) {
        FinancialYearRangeHelper.resolveRange(
            datePreset = "This FY",
            selectedFyCode = selectedFy,
            fyStartMonth = fyStartMonth
        )
    }
    val pnl = remember(window, props, stockCostingMethod, fyStartMonth) {
        FinancialStatementsEngine.computeProfitAndLoss(
            window = window,
            fyStartMonth = fyStartMonth,
            costingMethod = stockCostingMethod,
            includeDepreciation = true,
            compareWithPrevious = false,
            transactions = props.transactions,
            expenses = props.expenses,
            otherIncomes = props.otherIncomes,
            items = props.items,
            costLayers = props.stockCostLayers,
            payrollLines = props.payrollLines,
            openingBalances = props.openingBalances,
            accountMappings = props.accountHeadMappings
        )
    }
    val bs = remember(window, props, stockCostingMethod, fyStartMonth) {
        FinancialStatementsEngine.computeBalanceSheet(
            fyCode = selectedFy,
            asOfDateMs = window.endMs,
            fyStartMonth = fyStartMonth,
            costingMethod = stockCostingMethod,
            includeDepreciation = true,
            openingBalances = props.openingBalances,
            capitalEntries = props.capitalEntries,
            transactions = props.transactions,
            payments = props.payments,
            expenses = props.expenses,
            otherIncomes = props.otherIncomes,
            parties = props.parties,
            items = props.items,
            costLayers = props.stockCostLayers,
            bankAccounts = props.bankAccounts,
            cashEntries = props.cashEntries,
            bankEntries = props.bankEntries,
            loans = props.loans,
            payrollLines = props.payrollLines,
            advanceLoans = props.advanceLoans,
            accountMappings = props.accountHeadMappings
        )
    }

    val nextFyCode = remember(selectedFy) { FinancialYearRangeHelper.nextFyCode(selectedFy) }
    val allChecked = checkReconciled && checkBackup && checkGst

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsSubScreenScaffold(
            title = "Close financial year",
            subtitle = "Carry closing balances to $nextFyCode without deleting history",
            showBackButton = showBackButton,
            onBack = onBack,
            listState = listState,
            snackbarHostState = snackbar.hostState,
            screenTestTag = "settings_sub_close_fy"
        ) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Year to close",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Opens $nextFyCode with carried-forward balances",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilterDropdownChip(
                            spec = FilterSpec(
                                key = "close_fy",
                                label = "FY",
                                options = availableFys.map { FilterOption(it, it) },
                                selectedIds = setOf(selectedFy),
                                defaultOptionId = defaultFy,
                                testTag = "close_fy_selector"
                            ),
                            onSelectionChange = { ids -> ids.firstOrNull()?.let { selectedFy = it } }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Net Profit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(bs.currentYearProfitPaise),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (bs.currentYearProfitPaise >= 0L) EmeraldPrimary else CoralError,
                                decimals = decimals,
                                masked = hideAmounts
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Closing Stock", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(bs.closingStockPaise),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                decimals = decimals,
                                masked = hideAmounts
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Closing Capital", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(bs.closingCapitalPaise),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                decimals = decimals,
                                masked = hideAmounts
                            )
                        }
                    }
                }
            }

            // Year-end Checklist
            item {
                SettingsGroupCard(
                    sectionTitle = "Year-End Checklist",
                    contentPadding = PaddingValues(12.dp)
                ) {
                    val checks = listOf(
                        Triple("Reconciled cash, bank & party balances", checkReconciled) { v: Boolean -> checkReconciled = v },
                        Triple("Exported an encrypted .vbk backup", checkBackup) { v: Boolean -> checkBackup = v },
                        Triple("Verified GST returns & filing snapshots", checkGst) { v: Boolean -> checkGst = v }
                    )
                    checks.forEachIndexed { idx, (label, checked, onChange) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onChange(!checked) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("close_fy_check_$idx"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = onChange,
                                colors = vanijyaCheckboxColors()
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lock closed year",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Optional — prevents accidental edits; can be unlocked later with audit log",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = lockClosedYear,
                            onCheckedChange = { lockClosedYear = it },
                            colors = vanijyaSwitchColors(),
                            modifier = Modifier.testTag("close_fy_lock_switch")
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = closingNotes,
                        onValueChange = { closingNotes = it },
                        label = { Text("Closing Notes (optional)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("close_fy_notes_input")
                    )
                }
            }

            // Closed Years History
            if (props.fyClosingSnapshots.isNotEmpty()) {
                item {
                    SettingsGroupCard(sectionTitle = "Closed Financial Years") {
                        props.fyClosingSnapshots.forEachIndexed { idx, snap ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("closed_fy_row_${snap.fyCode}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = snap.fyCode,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        StatusChip(status = if (snap.isLocked) "Locked" else "Closed")
                                    }
                                    Text(
                                        text = "Closed ${formatDateShort(snap.closedAtMs)} • Capital ${if (hideAmounts) "₹••••" else Money(snap.closingCapitalPaise).formatIndian(decimals = 0)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (snap.isLocked) {
                                            unlockReason = ""
                                            unlockDialogFyCode = snap.fyCode
                                        } else {
                                            props.onToggleFyLock(snap.fyCode, true, "Locked by owner") {
                                                snackbar.show("${snap.fyCode} locked", VanijyaSnackbarType.INFO)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("fy_lock_toggle_${snap.fyCode}")
                                ) {
                                    Icon(
                                        imageVector = if (snap.isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = if (snap.isLocked) "Unlock" else "Lock",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (snap.isLocked) "Unlock" else "Lock")
                                }
                            }
                            if (idx < props.fyClosingSnapshots.lastIndex) SettingsRowDivider()
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(84.dp)) }
        }

        BottomActionBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            testTag = "close_fy_bottom_bar"
        ) {
            VanijyaButton(
                text = "Close $selectedFy & Carry Forward",
                icon = Icons.Default.EventAvailable,
                onClick = {
                    val checklistJson = """{"reconciled":$checkReconciled,"backup":$checkBackup,"gst":$checkGst}"""
                    val (snapshot, nextOpenings) = FinancialStatementsEngine.buildFyClosingData(
                        companyId = companyId,
                        fyCode = selectedFy,
                        fyStartMonth = fyStartMonth,
                        bs = bs,
                        bankAccounts = props.bankAccounts,
                        bankEntries = props.bankEntries,
                        openingBalances = props.openingBalances,
                        checklistJson = checklistJson,
                        notes = closingNotes.trim()
                    )
                    val nextYr = FinancialYearRangeHelper.parseFyStartYear(nextFyCode, fyStartMonth = fyStartMonth)
                    val (nextStartMs, nextEndMs) = FinancialYearRangeHelper.fyBoundsMs(nextYr, fyStartMonth)
                    val nowTs = System.currentTimeMillis()
                    val nextFyEntity = FinancialYearEntity(
                        id = "fy_${companyId}_${nextFyCode.replace(" ", "_")}",
                        companyId = companyId,
                        fyCode = nextFyCode,
                        startEpochMs = nextStartMs,
                        endEpochMs = nextEndMs,
                        isCurrent = true,
                        isLocked = false,
                        createdAt = nowTs,
                        updatedAt = nowTs
                    )
                    props.onCloseFinancialYear(
                        snapshot,
                        nextFyCode,
                        nextOpenings,
                        nextFyEntity,
                        lockClosedYear
                    ) {
                        val suffix = if (allChecked) "" else " (checklist incomplete)"
                        snackbar.show(
                            "$selectedFy closed — opening balances carried into $nextFyCode$suffix",
                            VanijyaSnackbarType.SUCCESS
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "close_fy_submit_btn"
            )
        }
    }

    // Explicit Unlock Dialog (writes audit_log entry via repository.toggleFyLock)
    unlockDialogFyCode?.let { fyToUnlock ->
        AlertDialog(
            onDismissRequest = { unlockDialogFyCode = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Unlock $fyToUnlock?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Unlocking a closed financial year is recorded in the local Audit Log.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = unlockReason,
                        onValueChange = { unlockReason = it },
                        label = { Text("Reason for unlocking") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unlock_fy_reason_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val reason = unlockReason.trim().ifBlank { "Manual correction by owner" }
                        props.onToggleFyLock(fyToUnlock, false, reason) {
                            snackbar.show("$fyToUnlock unlocked (logged to audit trail)", VanijyaSnackbarType.INFO)
                        }
                        unlockDialogFyCode = null
                    },
                    modifier = Modifier.testTag("unlock_fy_confirm_btn")
                ) {
                    Text("Unlock", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { unlockDialogFyCode = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

// ============================================================================
// 3. ACCOUNT HEAD MAPPINGS (Settings > Data > Account head mappings)
// ============================================================================

@Composable
fun AccountHeadMappingsScreen(
    companyId: String,
    props: Step7B1SettingsProps,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    val activeMappings = remember(props.accountHeadMappings) {
        props.accountHeadMappings.filter { !it.isDeleted && it.isActive }
    }
    val expenseMappings = remember(activeMappings) {
        activeMappings.filter { it.sourceType == Step7B1Constants.SRC_EXPENSE_CATEGORY }
            .sortedBy { it.sourceKey }
    }
    val systemMappings = remember(activeMappings) {
        activeMappings.filter { it.sourceType != Step7B1Constants.SRC_EXPENSE_CATEGORY }
            .sortedBy { it.sourceType + it.sourceKey }
    }

    SettingsSubScreenScaffold(
        title = "Account head mappings",
        subtitle = "Controls how categories appear in Trading, P&L & Balance Sheet",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_account_heads",
        headerTrailing = {
            VanijyaButton(
                text = "Add",
                icon = Icons.Default.Add,
                onClick = { showAddSheet = true },
                testTag = "account_head_add_btn"
            )
        }
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Expense Categories (Tap to toggle Direct / Indirect)") {
                if (expenseMappings.isEmpty()) {
                    SettingsRow(
                        title = "No custom expense mappings yet",
                        summary = "Freight, Transport, Packaging & Direct Labour default to Direct Expense; others to Indirect.",
                        showChevron = false
                    )
                } else {
                    expenseMappings.forEachIndexed { idx, mapping ->
                        val isDirect = mapping.accountHead == Step7B1Constants.HEAD_DIRECT_EXPENSE
                        SettingsRow(
                            title = mapping.sourceKey,
                            summary = if (isDirect) "Trading Account › Direct Expense" else "P&L Account › Indirect Expense",
                            icon = Icons.Default.SwapHoriz,
                            showChevron = false,
                            trailingContent = {
                                StatusChip(status = if (isDirect) "Direct" else "Indirect")
                            },
                            testTag = "account_head_row_${mapping.id}",
                            onClick = {
                                val toggled = mapping.copy(
                                    accountHead = if (isDirect) Step7B1Constants.HEAD_INDIRECT_EXPENSE else Step7B1Constants.HEAD_DIRECT_EXPENSE,
                                    statementSection = if (isDirect) Step7B1Constants.SEC_PNL_INDIRECT else Step7B1Constants.SEC_TRADING_DIRECT,
                                    updatedAt = System.currentTimeMillis()
                                )
                                props.onSaveAccountHeadMapping(toggled) {
                                    snackbar.show(
                                        "${mapping.sourceKey} moved to ${if (isDirect) "Indirect Expense" else "Direct Expense"}",
                                        VanijyaSnackbarType.SUCCESS
                                    )
                                }
                            }
                        )
                        if (idx < expenseMappings.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }

        if (systemMappings.isNotEmpty()) {
            item {
                SettingsGroupCard(sectionTitle = "Payment Modes & Party Accounts") {
                    systemMappings.forEachIndexed { idx, mapping ->
                        val headLabel = when (mapping.accountHead) {
                            Step7B1Constants.HEAD_CASH_ACCOUNT -> "Cash Account (Asset)"
                            Step7B1Constants.HEAD_BANK_ACCOUNT -> "Bank Account (Asset)"
                            Step7B1Constants.HEAD_SUNDRY_DEBTORS -> "Sundry Debtors (Asset)"
                            Step7B1Constants.HEAD_SUNDRY_CREDITORS -> "Sundry Creditors (Liability)"
                            else -> mapping.accountHead
                        }
                        SettingsRow(
                            title = mapping.sourceKey,
                            summary = "${mapping.sourceType.replace("_", " ")} › $headLabel",
                            icon = Icons.Default.AccountBalance,
                            showChevron = false
                        )
                        if (idx < systemMappings.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        var categoryName by remember { mutableStateOf("") }
        var isDirect by remember { mutableStateOf(true) }
        GlassSheet(
            onDismissRequest = { showAddSheet = false },
            title = "Add Expense Head Mapping",
            subtitle = "Classify an expense category as Direct (Trading) or Indirect (P&L)"
        ) {
            OutlinedTextField(
                value = categoryName,
                onValueChange = { categoryName = it },
                label = { Text("Expense Category Name") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_head_new_name")
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(true to "Direct (Trading)", false to "Indirect (P&L)").forEach { (directOpt, label) ->
                    val selected = isDirect == directOpt
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else LocalVanijyaGlass.current.pillFill,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else LocalVanijyaGlass.current.borderGradientStart,
                                RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { isDirect = directOpt }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            VanijyaButton(
                text = "Save Mapping",
                onClick = {
                    val trimmed = categoryName.trim()
                    if (trimmed.isNotBlank()) {
                        val now = System.currentTimeMillis()
                        val keySlug = trimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                        val entity = AccountHeadMappingEntity(
                            id = "ahm_${companyId}_$keySlug",
                            companyId = companyId,
                            sourceType = Step7B1Constants.SRC_EXPENSE_CATEGORY,
                            sourceKey = trimmed,
                            accountHead = if (isDirect) Step7B1Constants.HEAD_DIRECT_EXPENSE else Step7B1Constants.HEAD_INDIRECT_EXPENSE,
                            statementSection = if (isDirect) Step7B1Constants.SEC_TRADING_DIRECT else Step7B1Constants.SEC_PNL_INDIRECT,
                            isActive = true,
                            createdAt = now,
                            updatedAt = now
                        )
                        props.onSaveAccountHeadMapping(entity) {
                            snackbar.show("Mapping saved", VanijyaSnackbarType.SUCCESS)
                            showAddSheet = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "account_head_save_btn"
            )
        }
    }
}
