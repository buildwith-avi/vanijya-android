package com.example.feature.staff

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceRecoveryEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.EmployeeEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.EmptyState
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatGrid
import com.example.core.designsystem.StatGridItem
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaExtendedFab
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaFabInsets
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTabListBottomPadding
import com.example.core.model.AdvanceScheduleItem
import com.example.core.model.Money
import com.example.core.model.PayrollEngine
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

private fun parseAdvRupeesToPaise(raw: String): Long {
    val d = raw.trim().replace(",", "").toDoubleOrNull() ?: return 0L
    return (d * 100.0).roundToLong().coerceAtLeast(0L)
}

/**
 * Step 6B Advances & Loans Segment (Staff -> Advances):
 * - Summary card (Total Given, Recovered, Outstanding)
 * - Search + compact FilterBar (Status, Employee)
 * - List of advances with employee, amount, date, remaining balance, single-line StatusChip
 * - Floating "Add Advance" button (icon + label, never "+")
 */
@Composable
fun AdvancesTabContent(
    data: StaffScreenData,
    hideAmounts: Boolean,
    decimals: Int,
    onOpenAddAdvance: () -> Unit,
    onOpenAdvanceLedger: (AdvanceLoanEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf("ALL") }
    var employeeFilter by rememberSaveable { mutableStateOf("ALL") }

    val activeLoans = remember(data.advanceLoans) {
        data.advanceLoans.filter { !it.isDeleted }
    }
    val empOptions = remember(data.employees) {
        listOf(FilterOption("ALL", "All Staff")) +
            data.employees.filter { !it.isDeleted }.sortedBy { it.fullName }.map {
                FilterOption(it.id, it.fullName)
            }
    }
    val filterSpecs = remember(statusFilter, employeeFilter, empOptions) {
        listOf(
            FilterSpec(
                key = "status",
                label = "Status",
                options = listOf(
                    FilterOption("ALL", "All"),
                    FilterOption(Step6BConstants.ADVANCE_ACTIVE, "Active"),
                    FilterOption(Step6BConstants.ADVANCE_RECOVERED, "Recovered")
                ),
                selectedIds = setOf(statusFilter),
                defaultOptionId = "ALL",
                testTag = "advances_filter_status"
            ),
            FilterSpec(
                key = "employee",
                label = "Employee",
                options = empOptions,
                selectedIds = setOf(employeeFilter),
                defaultOptionId = "ALL",
                testTag = "advances_filter_employee"
            )
        )
    }

    val filtered = remember(activeLoans, searchQuery, statusFilter, employeeFilter) {
        val q = searchQuery.trim().lowercase(Locale.US)
        activeLoans.filter { adv ->
            (statusFilter == "ALL" || adv.status == statusFilter) &&
                (employeeFilter == "ALL" || adv.employeeId == employeeFilter) &&
                (q.isEmpty() || adv.employeeName.lowercase(Locale.US).contains(q) || adv.note.lowercase(Locale.US).contains(q))
        }
    }

    val totalGiven = remember(activeLoans) { activeLoans.sumOf { it.amountPaise } }
    val totalRecovered = remember(activeLoans) { activeLoans.sumOf { it.recoveredPaise } }
    val totalRemaining = remember(activeLoans) { activeLoans.sumOf { it.remainingPaise } }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("advances_tab_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = vanijyaTabListBottomPadding(extraFabSpace = true)
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    accentTint = AmberSale,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    val fmtAmt: (Long) -> String = { paise ->
                        if (hideAmounts) "₹ ••••" else Money(paise).formatIndian(decimals = decimals)
                    }
                    StatGrid(
                        items = listOf(
                            StatGridItem(
                                value = fmtAmt(totalGiven),
                                label = "Total given",
                                testTag = "advances_stat_given"
                            ),
                            StatGridItem(
                                value = fmtAmt(totalRecovered),
                                label = "Recovered",
                                valueColor = EmeraldPrimary,
                                testTag = "advances_stat_recovered"
                            ),
                            StatGridItem(
                                value = fmtAmt(totalRemaining),
                                label = "Remaining",
                                valueColor = if (totalRemaining > 0L) CoralError else EmeraldPrimary,
                                testTag = "advances_stat_remaining"
                            )
                        ),
                        columns = 3,
                        testTag = "advances_summary_stat_grid"
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search employee or note") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advances_search_input")
                )
            }

            item {
                FilterBar(
                    filters = filterSpecs,
                    onFilterChange = { k, ids ->
                        val v = ids.firstOrNull() ?: return@FilterBar
                        when (k) {
                            "status" -> statusFilter = v
                            "employee" -> employeeFilter = v
                        }
                    },
                    onClearAll = {
                        statusFilter = "ALL"
                        employeeFilter = "ALL"
                        searchQuery = ""
                    },
                    resultSummary = "${filtered.size} advance(s)",
                    testTagPrefix = "advances"
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "No staff advances recorded",
                        description = "Give salary advances or staff loans with automatic payroll EMI deduction or manual cash/bank repayment."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { adv ->
                    val photo = remember(data.employees, adv.employeeId) {
                        data.employees.firstOrNull { it.id == adv.employeeId }?.photoUri.orEmpty()
                    }
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenAdvanceLedger(adv) }
                            .testTag("advance_card_${adv.id}"),
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmployeeAvatar(name = adv.employeeName, photoUri = photo, size = 42.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = adv.employeeName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${dateFmt.format(Date(adv.advanceDateMs))} • ${Step6BConstants.recoveryPlanLabel(adv.recoveryPlan)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                AmountText(
                                    amount = Money(adv.remainingPaise),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (adv.remainingPaise > 0L) CoralError else EmeraldPrimary,
                                    decimals = decimals,
                                    masked = hideAmounts
                                )
                                Text(
                                    text = "of ${if (hideAmounts) "₹••••" else Money(adv.amountPaise).formatIndian(decimals = decimals)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusChip(
                                    text = if (adv.status == Step6BConstants.ADVANCE_RECOVERED) "Recovered" else "Active",
                                    color = StaffColorTokens.colorForPayrollStatus(adv.status)
                                )
                            }
                        }
                    }
                }
            }
        }

        VanijyaExtendedFab(
            onClick = onOpenAddAdvance,
            icon = Icons.Default.Add,
            text = "Add Advance",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .vanijyaFabInsets()
                .testTag("add_advance_fab")
        )
    }
}

/**
 * Full-screen Advance / Staff Loan Form with pinned BottomActionBar Save.
 * Supports FULL_NEXT_SALARY, FIXED_EMI, and CUSTOM_SCHEDULE recovery plans.
 */
@Composable
fun AdvanceFormSubScreen(
    companyId: String,
    employees: List<EmployeeEntity>,
    bankAccounts: List<BankAccountEntity>,
    onBack: () -> Unit,
    onSave: (AdvanceLoanEntity) -> Unit
) {
    val activeEmployees = remember(employees) {
        employees.filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }.sortedBy { it.fullName }
    }
    val activeBanks = remember(bankAccounts) { bankAccounts.filter { !it.isDeleted && it.isActive } }

    var selectedEmpId by remember(activeEmployees) { mutableStateOf(activeEmployees.firstOrNull()?.id.orEmpty()) }
    var amountStr by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("CASH") }
    var selectedBankId by remember(activeBanks) {
        mutableStateOf(activeBanks.firstOrNull { it.isDefault }?.id ?: activeBanks.firstOrNull()?.id.orEmpty())
    }
    var recoveryPlan by remember { mutableStateOf(Step6BConstants.PLAN_FULL_NEXT_SALARY) }
    var emiAmountStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val customRows = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, 1)
        val nextMk = Step6AConstants.toMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        mutableStateListOf(nextMk to "")
    }

    val amountPaise = parseAdvRupeesToPaise(amountStr)
    val selectedEmp = activeEmployees.firstOrNull { it.id == selectedEmpId }
    val canSave = selectedEmp != null && amountPaise > 0L &&
        (recoveryPlan != Step6BConstants.PLAN_FIXED_EMI || parseAdvRupeesToPaise(emiAmountStr) > 0L)

    GlassSubScreen(
        onBack = onBack,
        title = "Give Staff Advance",
        subtitle = "Posts cash or bank outflow & sets salary recovery plan",
        screenTestTag = "advance_form_screen",
        scrollable = false
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
            Text("Employee", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(8.dp))
            if (activeEmployees.isEmpty()) {
                Text("Add an active employee first.", style = MaterialTheme.typography.bodySmall, color = CoralError)
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeEmployees.forEach { emp ->
                        FilterChip(
                            selected = selectedEmpId == emp.id,
                            onClick = { selectedEmpId = emp.id },
                            label = { Text(emp.fullName) },
                            colors = vanijyaFilterChipColors(),
                            modifier = Modifier.testTag("advance_emp_chip_${emp.employeeCode}")
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = { Text("Advance Amount (₹) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("advance_amount_input")
            )
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
            Text("Payment Outflow Account", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("CASH", "BANK", "UPI", "CHEQUE").forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
            if (mode != "CASH" && activeBanks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    activeBanks.forEach { bank ->
                        FilterChip(
                            selected = selectedBankId == bank.id,
                            onClick = { selectedBankId = bank.id },
                            label = { Text(bank.accountName) },
                            colors = vanijyaFilterChipColors()
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
            Text("Recovery Plan", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Step6BConstants.PLAN_FULL_NEXT_SALARY to "Full next salary",
                    Step6BConstants.PLAN_FIXED_EMI to "Fixed EMI",
                    Step6BConstants.PLAN_CUSTOM_SCHEDULE to "Custom schedule"
                ).forEach { (code, label) ->
                    FilterChip(
                        selected = recoveryPlan == code,
                        onClick = { recoveryPlan = code },
                        label = { Text(label) },
                        colors = vanijyaFilterChipColors(),
                        modifier = Modifier.testTag("advance_plan_$code")
                    )
                }
            }

            if (recoveryPlan == Step6BConstants.PLAN_FIXED_EMI) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = emiAmountStr,
                    onValueChange = { emiAmountStr = it },
                    label = { Text("Monthly EMI Deduction (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("advance_emi_input")
                )
            } else if (recoveryPlan == Step6BConstants.PLAN_CUSTOM_SCHEDULE) {
                Spacer(modifier = Modifier.height(10.dp))
                customRows.forEachIndexed { idx, (mk, amtS) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = mk,
                            onValueChange = { customRows[idx] = it to amtS },
                            label = { Text("YYYY-MM") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = amtS,
                            onValueChange = { customRows[idx] = mk to it },
                            label = { Text("Amount (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (customRows.size > 1) {
                            IconButton(onClick = { customRows.removeAt(idx) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove installment", tint = CoralError)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        val lastMk = customRows.lastOrNull()?.first ?: Step6BConstants.currentMonthKey()
                        val (y, m) = Step6AConstants.parseMonthKey(lastMk)
                        val ny = if (m == 12) y + 1 else y
                        val nm = if (m == 12) 1 else m + 1
                        customRows.add(Step6AConstants.toMonthKey(ny, nm) to "")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Month")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        }
        BottomActionBar {
            Button(
                onClick = {
                    val emp = selectedEmp ?: return@Button
                    val customSchedule = if (recoveryPlan == Step6BConstants.PLAN_CUSTOM_SCHEDULE) {
                        customRows.mapNotNull { (mk, amtS) ->
                            val p = parseAdvRupeesToPaise(amtS)
                            if (mk.isNotBlank() && p > 0L) AdvanceScheduleItem(mk.trim(), p) else null
                        }
                    } else emptyList()
                    val now = System.currentTimeMillis()
                    onSave(
                        AdvanceLoanEntity(
                            id = "",
                            companyId = companyId,
                            employeeId = emp.id,
                            employeeCode = emp.employeeCode,
                            employeeName = emp.fullName,
                            department = emp.department,
                            advanceDateMs = now,
                            amountPaise = amountPaise,
                            recoveredPaise = 0L,
                            remainingPaise = amountPaise,
                            paymentMode = mode,
                            bankAccountId = if (mode == "CASH") "" else selectedBankId,
                            bankAccountName = activeBanks.firstOrNull { it.id == selectedBankId }?.accountName.orEmpty(),
                            recoveryPlan = recoveryPlan,
                            emiAmountPaise = if (recoveryPlan == Step6BConstants.PLAN_FIXED_EMI) parseAdvRupeesToPaise(emiAmountStr) else 0L,
                            customScheduleJson = PayrollEngine.serializeCustomSchedule(customSchedule),
                            status = Step6BConstants.ADVANCE_ACTIVE,
                            note = note.trim(),
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_advance_btn")
            ) {
                Text("Save Advance")
            }
        }
    }
}

/**
 * Per-advance & employee recovery ledger sub-screen with manual Cash/Bank repayment sheet.
 */
@Composable
fun AdvanceLedgerSubScreen(
    advance: AdvanceLoanEntity,
    recoveries: List<AdvanceRecoveryEntity>,
    bankAccounts: List<BankAccountEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onBack: () -> Unit,
    onRecordManualRepayment: (
        advanceLoanId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        repaymentDateMs: Long,
        referenceNo: String,
        note: String
    ) -> Unit
) {
    val glass = LocalVanijyaGlass.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val loanRecoveries = remember(recoveries, advance.id) {
        recoveries.filter { !it.isDeleted && it.advanceLoanId == advance.id }.sortedByDescending { it.recoveryDateMs }
    }
    var showRepaySheet by remember { mutableStateOf(false) }

    GlassSubScreen(
        onBack = onBack,
        title = advance.employeeName,
        subtitle = "Advance Ledger • ${Step6BConstants.recoveryPlanLabel(advance.recoveryPlan)}",
        screenTestTag = "advance_ledger_screen",
        scrollable = false
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            accentTint = StaffColorTokens.colorForPayrollStatus(advance.status),
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Advance Summary", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                StatusChip(
                    text = if (advance.status == Step6BConstants.ADVANCE_RECOVERED) "Recovered" else "Active",
                    color = StaffColorTokens.colorForPayrollStatus(advance.status)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Given", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(Money(advance.amountPaise), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), decimals = decimals, masked = hideAmounts)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Recovered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(Money(advance.recoveredPaise), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary, decimals = decimals, masked = hideAmounts)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Remaining", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(Money(advance.remainingPaise), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = if (advance.remainingPaise > 0L) CoralError else EmeraldPrimary, decimals = decimals, masked = hideAmounts)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = glass.subtleDivider)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Given on ${dateFmt.format(Date(advance.advanceDateMs))} via ${advance.paymentMode}${if (advance.bankAccountName.isNotBlank()) " (${advance.bankAccountName})" else ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (advance.emiAmountPaise > 0L) {
                Text(
                    text = "EMI: ${if (hideAmounts) "₹••••" else Money(advance.emiAmountPaise).formatIndian(decimals = decimals)} / month",
                    style = MaterialTheme.typography.bodySmall,
                    color = PurchaseBlue
                )
            }
            if (advance.note.isNotBlank()) {
                Text(advance.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text(
            text = "Recovery & Repayment History (${loanRecoveries.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )

        if (loanRecoveries.isEmpty()) {
            EmptyState(
                icon = Icons.Default.AccountBalanceWallet,
                title = "No recoveries yet",
                description = "This advance will be deducted automatically in upcoming payroll runs or can be repaid manually."
            )
        } else {
            loanRecoveries.forEach { rec ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (rec.recoverySource == Step6BConstants.RECOVERY_PAYROLL_AUTO) "Auto Payroll Deduction" else "Manual Repayment (${rec.paymentMode})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${dateFmt.format(Date(rec.recoveryDateMs))}${if (rec.note.isNotBlank()) " • ${rec.note}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        AmountText(
                            amount = Money(rec.amountPaise),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            decimals = decimals,
                            masked = hideAmounts
                        )
                    }
                }
            }
        }
        }
        if (advance.remainingPaise > 0L) {
            BottomActionBar {
                Button(
                    onClick = { showRepaySheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("record_manual_repayment_btn")
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Record Repayment")
                }
            }
        }
    }

    if (showRepaySheet) {
        MarkSalaryPaidSheet(
            title = "Record Manual Repayment",
            subtitle = "${advance.employeeName} • Remaining ${Money(advance.remainingPaise).formatIndian()}",
            defaultAmountPaise = advance.remainingPaise,
            isBulkRun = false,
            bankAccounts = bankAccounts,
            defaultPaymentMode = "CASH",
            onDismiss = { showRepaySheet = false },
            onConfirmPay = { amt, mode, bankId, dateMs, ref, note ->
                showRepaySheet = false
                onRecordManualRepayment(advance.id, amt, mode, bankId, dateMs, ref, note)
            }
        )
    }
}
