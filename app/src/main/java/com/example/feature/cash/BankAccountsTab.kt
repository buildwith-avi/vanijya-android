package com.example.feature.cash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.ChequeEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSheet
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.MiniTrendLine
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.BankAccountCalculator
import com.example.core.model.CashBankConstants
import com.example.core.model.Money
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.StockAndFinanceReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.util.UUID

private enum class BankManualActionType(val title: String, val entryType: String, val direction: String, val defaultCategory: String) {
    DEPOSIT("Bank Deposit", CashBankConstants.TYPE_DEPOSIT, CashBankConstants.DIR_DEPOSIT, "Bank Deposit"),
    WITHDRAWAL("Bank Withdrawal", CashBankConstants.TYPE_WITHDRAWAL, CashBankConstants.DIR_WITHDRAWAL, "Cash Withdrawal"),
    BANK_CHARGE("Bank Charges", CashBankConstants.TYPE_BANK_CHARGE, CashBankConstants.DIR_WITHDRAWAL, "Bank Charges"),
    INTEREST("Interest Credit", CashBankConstants.TYPE_INTEREST, CashBankConstants.DIR_DEPOSIT, "Interest Credit")
}

@Composable
fun BankAccountsTab(
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val glass = LocalVanijyaGlass.current
    val snackbar = LocalVanijyaSnackbar.current

    var editingAccount by remember { mutableStateOf<BankAccountEntity?>(null) }
    var showAddAccountSheet by rememberSaveable { mutableStateOf(false) }
    var activeManualActionName by rememberSaveable { mutableStateOf<String?>(null) }
    var showTransferSheet by rememberSaveable { mutableStateOf(false) }
    var statementAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var reconcileAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var showChequeRegister by rememberSaveable { mutableStateOf(false) }

    val snapshots = remember(data.bankAccounts, data.bankEntries) {
        BankAccountCalculator.computeAllAccountSnapshots(data.bankAccounts, data.bankEntries)
    }
    val totalActiveBankPaise = remember(data.bankAccounts, data.bankEntries) {
        BankAccountCalculator.totalActiveBankBalancePaise(data.bankAccounts, data.bankEntries)
    }
    val pendingChequesCount = remember(data.cheques) {
        data.cheques.count { !it.isDeleted && it.status in setOf("IN_HAND", "DEPOSITED", "PENDING") }
    }

    val statementAccount = remember(statementAccountId, data.bankAccounts) {
        data.bankAccounts.firstOrNull { it.id == statementAccountId }
    }
    val reconcileAccount = remember(reconcileAccountId, data.bankAccounts) {
        data.bankAccounts.firstOrNull { it.id == reconcileAccountId }
    }

    Box(modifier = modifier.fillMaxSize()) {
        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("bank_accounts_tab"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp + navBottomPad),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Total Bank Balance Summary Card
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bank_total_summary_card"),
                    cornerRadius = 26.dp,
                    elevated = true,
                    accentTint = PurchaseBlue
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total Active Bank Balance",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AmountText(
                                amount = Money(totalActiveBankPaise),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                decimals = data.decimals,
                                masked = data.hideAmounts
                            )
                            Text(
                                text = "${snapshots.count { it.account.isActive }} active account(s) • $pendingChequesCount pending cheque(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        VanijyaButton(
                            text = "Add Account",
                            onClick = {
                                editingAccount = null
                                showAddAccountSheet = true
                            },
                            icon = Icons.Default.Add,
                            testTag = "bank_add_account_btn"
                        )
                    }
                }
            }

            // 2. Quick Actions Row (Deposit, Withdraw, Transfer, Charges, Interest, Cheques)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BankQuickActionChip(
                        label = "Deposit",
                        icon = Icons.Default.ArrowDownward,
                        tint = EmeraldPrimary,
                        testTag = "bank_deposit_btn",
                        onClick = { activeManualActionName = BankManualActionType.DEPOSIT.name }
                    )
                    BankQuickActionChip(
                        label = "Withdraw",
                        icon = Icons.Default.ArrowUpward,
                        tint = CoralError,
                        testTag = "bank_withdraw_btn",
                        onClick = { activeManualActionName = BankManualActionType.WITHDRAWAL.name }
                    )
                    BankQuickActionChip(
                        label = "Transfer",
                        icon = Icons.Default.SwapHoriz,
                        tint = VioletPrimary,
                        testTag = "bank_transfer_btn",
                        onClick = { showTransferSheet = true }
                    )
                    BankQuickActionChip(
                        label = "Charges",
                        icon = Icons.Default.Percent,
                        tint = AmberSale,
                        testTag = "bank_charges_btn",
                        onClick = { activeManualActionName = BankManualActionType.BANK_CHARGE.name }
                    )
                    BankQuickActionChip(
                        label = "Interest",
                        icon = Icons.Default.AccountBalance,
                        tint = PurchaseBlue,
                        testTag = "bank_interest_btn",
                        onClick = { activeManualActionName = BankManualActionType.INTEREST.name }
                    )
                    BankQuickActionChip(
                        label = if (pendingChequesCount > 0) "Cheques ($pendingChequesCount)" else "Cheques",
                        icon = Icons.Default.ReceiptLong,
                        tint = GoldPrimary,
                        testTag = "bank_cheques_btn",
                        onClick = { showChequeRegister = true }
                    )
                }
            }

            // 3. Bank Account Cards
            if (snapshots.isEmpty()) {
                item {
                    VanijyaEmptyState(
                        icon = Icons.Default.AccountBalance,
                        title = "No bank accounts added yet",
                        description = "Add your current, savings, or UPI merchant settlement accounts to track balances, transfers, cheques, and statement reconciliation."
                    )
                }
            } else {
                items(snapshots, key = { it.account.id }) { snap ->
                    val acc = snap.account
                    val trendUp = (snap.miniTrendPoints.lastOrNull() ?: 0f) >= (snap.miniTrendPoints.firstOrNull() ?: 0f)
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bank_account_card_${acc.id}"),
                        cornerRadius = 22.dp,
                        accentTint = if (acc.isDefault) PurchaseBlue else null,
                        contentPadding = PaddingValues(16.dp),
                        onClick = { statementAccountId = acc.id }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = acc.accountName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (acc.isDefault) {
                                        StatusChip(status = "Default")
                                    }
                                    if (!acc.isActive) {
                                        StatusChip(status = "Inactive")
                                    }
                                }
                                Text(
                                    text = "${acc.bankName.ifBlank { "Bank" }} • ${CashBankConstants.maskAccountNumber(acc.accountNumber)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val detailLine = buildList {
                                    if (acc.ifscCode.isNotBlank()) add("IFSC: ${acc.ifscCode}")
                                    if (acc.upiId.isNotBlank()) add("UPI: ${acc.upiId}")
                                }.joinToString(" • ")
                                if (detailLine.isNotBlank()) {
                                    Text(
                                        text = detailLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AmountText(
                                    amount = Money(snap.currentBalancePaise),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (snap.currentBalancePaise >= 0L) MaterialTheme.colorScheme.onSurface else CoralError,
                                    decimals = data.decimals,
                                    masked = data.hideAmounts
                                )
                                MiniTrendLine(
                                    isPositive = trendUp,
                                    color = if (trendUp) EmeraldPrimary else CoralError
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = glass.subtleDivider)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = PurchaseBlue.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { statementAccountId = acc.id }
                                    .testTag("bank_statement_btn_${acc.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "Statement",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PurchaseBlue,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                color = EmeraldPrimary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { reconcileAccountId = acc.id }
                                    .testTag("bank_reconcile_btn_${acc.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FactCheck,
                                        contentDescription = "Reconcile",
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (snap.unclearedCount > 0) "Reconcile (${snap.unclearedCount})" else "Reconcile",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    editingAccount = acc
                                    showAddAccountSheet = true
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("bank_edit_btn_${acc.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit ${acc.accountName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sub-Screen 1: Per-Account Bank Statement
        if (statementAccount != null) {
            BankStatementSubScreen(
                account = statementAccount,
                data = data,
                callbacks = callbacks,
                onOpenReconcile = {
                    statementAccountId = null
                    reconcileAccountId = statementAccount.id
                },
                onBack = { statementAccountId = null }
            )
        }

        // Sub-Screen 2: Bank Reconciliation & Offline CSV Import
        if (reconcileAccount != null) {
            BankReconciliationSubScreen(
                account = reconcileAccount,
                data = data,
                callbacks = callbacks,
                onBack = { reconcileAccountId = null }
            )
        }

        // Sub-Screen 3: Cheque Register
        if (showChequeRegister) {
            ChequeRegisterSubScreen(
                data = data,
                callbacks = callbacks,
                onBack = { showChequeRegister = false }
            )
        }
    }

    // Sheet: Add / Edit Bank Account
    if (showAddAccountSheet) {
        BankAccountEditorSheet(
            companyId = data.activeCompany?.id ?: "local",
            existing = editingAccount,
            onDismiss = {
                showAddAccountSheet = false
                editingAccount = null
            },
            onSave = { account ->
                callbacks.onSaveBankAccount(account)
                showAddAccountSheet = false
                editingAccount = null
                snackbar?.show("Saved bank account '${account.accountName}'", VanijyaSnackbarType.SUCCESS)
            }
        )
    }

    // Sheet: Manual Deposit / Withdrawal / Charges / Interest
    val activeManualAction = activeManualActionName?.let { runCatching { BankManualActionType.valueOf(it) }.getOrNull() }
    if (activeManualAction != null) {
        BankManualEntrySheet(
            action = activeManualAction,
            companyId = data.activeCompany?.id ?: "local",
            accounts = data.bankAccounts.filter { !it.isDeleted && it.isActive },
            onDismiss = { activeManualActionName = null },
            onSave = { entry ->
                callbacks.onSaveBankEntry(entry)
                activeManualActionName = null
                snackbar?.show("${activeManualAction.title} recorded (${Money(entry.amountPaise).formatIndian()})", VanijyaSnackbarType.SUCCESS)
            }
        )
    }

    // Sheet: Atomic Transfer (Bank <-> Bank or Bank <-> Cash)
    if (showTransferSheet) {
        BankTransferSheet(
            accounts = data.bankAccounts.filter { !it.isDeleted && it.isActive },
            onDismiss = { showTransferSheet = false },
            onConfirmTransfer = { fromId, toId, amountPaise, dateMs, ref, note ->
                callbacks.onRecordTransfer(fromId, toId, amountPaise, dateMs, ref, note)
                showTransferSheet = false
                snackbar?.show("Transfer recorded (${Money(amountPaise).formatIndian()})", VanijyaSnackbarType.SUCCESS)
            }
        )
    }
}

@Composable
private fun BankQuickActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit
) {
    val glass = LocalVanijyaGlass.current
    Surface(
        color = glass.cardFillElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun BankStatementSubScreen(
    account: BankAccountEntity,
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    onOpenReconcile: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    val snackbar = LocalVanijyaSnackbar.current

    var datePreset by rememberSaveable { mutableStateOf("This FY") }
    var typeFilter by rememberSaveable { mutableStateOf("All") }
    var reconFilter by rememberSaveable { mutableStateOf("All") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewAccent by remember { mutableStateOf(data.pdfPrintSettings.accentColor) }
    var previewBw by remember { mutableStateOf(data.pdfPrintSettings.blackAndWhitePrint) }
    var previewVersion by remember { mutableIntStateOf(0) }

    val (periodStartMs, periodEndMs, periodLabel) = remember(datePreset) {
        CashBankUiUtils.resolveDateRange(
            preset = datePreset,
            selectedDayStartMs = CashBankConstants.startOfDayMs(System.currentTimeMillis())
        )
    }

    val summary = remember(account, data.bankEntries, periodStartMs, periodEndMs, typeFilter, reconFilter, searchQuery) {
        val q = searchQuery.trim()
        BankAccountCalculator.computeBankStatement(
            account = account,
            allBankEntries = data.bankEntries,
            periodStartMs = periodStartMs,
            periodEndMs = periodEndMs,
            displayPredicate = { entry ->
                val matchesType = BankAccountCalculator.matchesTypeFilter(entry, typeFilter)
                val matchesRecon = when (reconFilter) {
                    "Cleared" -> entry.reconciliationStatus == CashBankConstants.RECON_CLEARED
                    "Uncleared" -> entry.reconciliationStatus != CashBankConstants.RECON_CLEARED
                    else -> true
                }
                val matchesQuery = q.isEmpty() ||
                    entry.note.contains(q, ignoreCase = true) ||
                    entry.partyName.contains(q, ignoreCase = true) ||
                    entry.referenceNo.contains(q, ignoreCase = true) ||
                    entry.sourceNumber.contains(q, ignoreCase = true)
                matchesType && matchesRecon && matchesQuery
            }
        )
    }

    val filterSpecs = remember(datePreset, typeFilter, reconFilter) {
        listOf(
            FilterSpec(
                key = "date",
                label = "Date range",
                options = listOf("Today", "Yesterday", "7 days", "This month", "This FY", "All Time").map { FilterOption(it, it) },
                selectedIds = setOf(datePreset),
                defaultOptionId = "This FY",
                testTag = "bank_stmt_filter_date"
            ),
            FilterSpec(
                key = "type",
                label = "Type",
                options = listOf("All", "Sales", "Purchases", "Payments", "Cheques", "Transfers", "Charges & Interest", "Manual")
                    .map { FilterOption(it, it) },
                selectedIds = setOf(typeFilter),
                defaultOptionId = "All",
                testTag = "bank_stmt_filter_type"
            ),
            FilterSpec(
                key = "status",
                label = "Reconciliation",
                options = listOf("All", "Cleared", "Uncleared").map { FilterOption(it, it) },
                selectedIds = setOf(reconFilter),
                defaultOptionId = "All",
                testTag = "bank_stmt_filter_recon"
            )
        )
    }

    val renderStatementPdf: (PdfAccentColor, Boolean) -> Unit = { accent, bw ->
        val filterDesc = buildList {
            if (typeFilter != "All") add("Type: $typeFilter")
            if (reconFilter != "All") add("Status: $reconFilter")
            if (searchQuery.isNotBlank()) add("Search: \"${searchQuery.trim()}\"")
        }.joinToString(" • ")

        val spec = StockAndFinanceReportPdfGenerators.buildRealBankStatementSpec(
            summary = summary,
            periodLabel = periodLabel,
            filtersApplied = filterDesc
        )
        val result = VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = data.activeCompany,
            spec = spec,
            printSettings = data.pdfPrintSettings.copy(accentColor = accent, blackAndWhitePrint = bw)
        )
        previewAccent = accent
        previewBw = bw
        previewFile = result.file
        previewVersion++
    }

    GlassSubScreen(
        onBack = onBack,
        title = account.accountName,
        subtitle = "${account.bankName} ${CashBankConstants.maskAccountNumber(account.accountNumber)} • Statement",
        screenTestTag = "bank_statement_screen",
        backButtonTestTag = "bank_statement_back_btn",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Statement Summary Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    elevated = true,
                    accentTint = PurchaseBlue
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Closing Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(summary.closingBalancePaise),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                decimals = data.decimals,
                                masked = data.hideAmounts
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = EmeraldPrimary.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenReconcile)
                                    .testTag("bank_stmt_reconcile_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text("Reconcile", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary)
                                }
                            }
                            Surface(
                                color = CoralError.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        renderStatementPdf(
                                            data.pdfPrintSettings.accentColor,
                                            data.pdfPrintSettings.blackAndWhitePrint
                                        )
                                    }
                                    .testTag("bank_stmt_pdf_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = "Bank Statement PDF", tint = CoralError, modifier = Modifier.size(16.dp))
                                    Text("PDF", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = CoralError)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = glass.subtleDivider)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Opening", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(amount = Money(summary.openingBalancePaise), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface, decimals = data.decimals, masked = data.hideAmounts)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Deposits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(amount = Money(summary.totalDepositPaise), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary, decimals = data.decimals, masked = data.hideAmounts)
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Withdrawals", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(amount = Money(summary.totalWithdrawalPaise), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = CoralError, decimals = data.decimals, masked = data.hideAmounts)
                        }
                    }
                }
            }

            // Search & Compact FilterBar
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search narration, party or UTR") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search bank statement") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilterBar(
                        filters = filterSpecs,
                        onFilterChange = { key, ids ->
                            val v = ids.firstOrNull()
                            when (key) {
                                "date" -> datePreset = v ?: "This FY"
                                "type" -> typeFilter = v ?: "All"
                                "status" -> reconFilter = v ?: "All"
                            }
                        },
                        onClearAll = {
                            datePreset = "This FY"
                            typeFilter = "All"
                            reconFilter = "All"
                            searchQuery = ""
                        },
                        resultSummary = "${summary.rows.size} statement row(s) • $periodLabel",
                        testTagPrefix = "bank_stmt",
                        onOpenFilterSheet = { showFilterSheet = true }
                    )
                }
            }

            if (summary.rows.isEmpty()) {
                item {
                    VanijyaEmptyState(
                        icon = Icons.Default.AccountBalance,
                        title = "No bank entries in $periodLabel",
                        description = "UPI, Bank, Card, Net-banking, cleared cheques, deposits, withdrawals, and transfers appear here."
                    )
                }
            } else {
                items(summary.rows.asReversed(), key = { it.entry.id }) { row ->
                    val entry = row.entry
                    val isDep = entry.direction == CashBankConstants.DIR_DEPOSIT
                    val canDelete = entry.sourceType in setOf(CashBankConstants.SOURCE_MANUAL, CashBankConstants.SOURCE_TRANSFER)
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusChip(status = CashBankUiUtils.readableBankEntryType(entry.entryType))
                                    StatusChip(
                                        status = if (entry.reconciliationStatus == CashBankConstants.RECON_CLEARED) "Cleared" else "Pending"
                                    )
                                }
                                Text(
                                    text = entry.note.ifBlank { entry.partyName.ifBlank { entry.category } },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    add(CashBankUiUtils.formatDateShort(entry.entryDate))
                                    if (entry.paymentMode.isNotBlank()) add(entry.paymentMode)
                                    if (entry.referenceNo.isNotBlank()) add("Ref: ${entry.referenceNo}")
                                }.joinToString(" • ")
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                                if (entry.sourceNumber.isNotBlank() && entry.sourceId.isNotBlank()) {
                                    Surface(
                                        color = VioletPrimary.copy(alpha = 0.14f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable { callbacks.onOpenSourceDocument(entry.sourceType, entry.sourceId) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(Icons.Default.Link, contentDescription = "Source", tint = VioletPrimary, modifier = Modifier.size(12.dp))
                                            Text(entry.sourceNumber, style = MaterialTheme.typography.labelSmall, color = VioletPrimary)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End) {
                                AmountText(
                                    amount = Money(entry.amountPaise),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isDep) EmeraldPrimary else CoralError,
                                    prefix = if (isDep) "+ " else "− ",
                                    decimals = data.decimals,
                                    masked = data.hideAmounts
                                )
                                Text(
                                    text = "Bal: ${if (data.hideAmounts) "₹••••" else Money(row.runningBalancePaise).formatIndian(decimals = data.decimals)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (canDelete) {
                                    IconButton(
                                        onClick = {
                                            callbacks.onDeleteBankEntry(entry.id)
                                            snackbar?.show("Bank entry deleted", VanijyaSnackbarType.INFO)
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterSheet(
            title = "Bank Statement Filters",
            filters = filterSpecs,
            onApply = { updated ->
                updated["date"]?.firstOrNull()?.let { datePreset = it }
                updated["type"]?.firstOrNull()?.let { typeFilter = it }
                updated["status"]?.firstOrNull()?.let { reconFilter = it }
            },
            onReset = {
                datePreset = "This FY"
                typeFilter = "All"
                reconFilter = "All"
                searchQuery = ""
            },
            onDismiss = { showFilterSheet = false },
            testTagPrefix = "bank_stmt"
        )
    }

    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = "Bank Statement • ${account.accountName}",
            subtitle = periodLabel,
            onDismiss = { previewFile = null },
            onShare = { shared ->
                VanijyaPdfPrintAndShareHelper.sharePdf(context, shared, "Share Bank Statement PDF")
            },
            onPrint = { printed ->
                VanijyaPdfPrintAndShareHelper.printPdf(context, printed, "Vanijya_Bank_Statement")
            },
            selectedAccentColor = previewAccent,
            onSelectAccentColor = { nextAccent ->
                callbacks.onUpdatePdfPrintSettings { it.copy(accentColor = nextAccent) }
                renderStatementPdf(nextAccent, previewBw)
            },
            blackAndWhite = previewBw,
            onToggleBlackAndWhite = { nextBw ->
                callbacks.onUpdatePdfPrintSettings { it.copy(blackAndWhitePrint = nextBw) }
                renderStatementPdf(previewAccent, nextBw)
            },
            renderVersion = previewVersion
        )
    }
}

@Composable
private fun ChequeRegisterSubScreen(
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    onBack: () -> Unit
) {
    val snackbar = LocalVanijyaSnackbar.current
    var statusFilter by rememberSaveable { mutableStateOf("All") }
    var typeFilter by rememberSaveable { mutableStateOf("All") }
    var bouncingCheque by remember { mutableStateOf<ChequeEntity?>(null) }

    val activeCheques = remember(data.cheques) {
        data.cheques.filter { !it.isDeleted }.sortedByDescending { it.chequeDate }
    }
    val filtered = remember(activeCheques, statusFilter, typeFilter) {
        activeCheques.filter { chq ->
            val matchesStatus = when (statusFilter) {
                "Pending" -> chq.status in setOf("IN_HAND", "DEPOSITED", "PENDING")
                "Cleared" -> chq.status == "CLEARED"
                "Bounced" -> chq.status == "BOUNCED"
                else -> true
            }
            val matchesType = when (typeFilter) {
                "Received" -> chq.chequeType == "RECEIVABLE"
                "Issued" -> chq.chequeType == "PAYABLE"
                else -> true
            }
            matchesStatus && matchesType
        }
    }

    val filterSpecs = remember(statusFilter, typeFilter, activeCheques) {
        listOf(
            FilterSpec(
                key = "status",
                label = "Status",
                options = listOf(
                    FilterOption("All", "All", activeCheques.size),
                    FilterOption("Pending", "Pending", activeCheques.count { it.status in setOf("IN_HAND", "DEPOSITED", "PENDING") }, GoldPrimary),
                    FilterOption("Cleared", "Cleared", activeCheques.count { it.status == "CLEARED" }, EmeraldPrimary),
                    FilterOption("Bounced", "Bounced", activeCheques.count { it.status == "BOUNCED" }, CoralError)
                ),
                selectedIds = setOf(statusFilter),
                defaultOptionId = "All",
                testTag = "cheque_filter_status"
            ),
            FilterSpec(
                key = "type",
                label = "Type",
                options = listOf("All", "Received", "Issued").map { FilterOption(it, it) },
                selectedIds = setOf(typeFilter),
                defaultOptionId = "All",
                testTag = "cheque_filter_type"
            )
        )
    }

    GlassSubScreen(
        onBack = onBack,
        title = "Cheque Register",
        subtitle = "Clear cheques into Bank Accounts or bounce to reverse party ledger",
        screenTestTag = "cash_cheque_register_screen",
        backButtonTestTag = "cash_cheque_register_back_btn",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FilterBar(
                    filters = filterSpecs,
                    onFilterChange = { k, ids ->
                        val v = ids.firstOrNull()
                        if (k == "status") statusFilter = v ?: "All" else typeFilter = v ?: "All"
                    },
                    onClearAll = {
                        statusFilter = "All"
                        typeFilter = "All"
                    },
                    resultSummary = "${filtered.size} cheque(s)",
                    testTagPrefix = "cheque"
                )
            }

            if (filtered.isEmpty()) {
                item {
                    VanijyaEmptyState(
                        icon = Icons.Default.ReceiptLong,
                        title = "No cheques found",
                        description = "Cheques recorded via Payment-In or Payment-Out appear here for deposit, clearance, and bounce handling."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { chq ->
                    val targetBank = data.bankAccounts.firstOrNull { it.id == chq.bankAccountId }
                        ?: data.bankAccounts.firstOrNull { it.isDefault && it.isActive }
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cheque_card_${chq.id}"),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusChip(status = chq.status.replace("_", " "))
                                    Text(
                                        text = if (chq.chequeType == "PAYABLE") "Issued" else "Received",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${chq.partyName} • #${chq.chequeNumber}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${chq.bankName} • Due ${CashBankUiUtils.formatDateShort(chq.dueDate)}${targetBank?.let { " • A/C: ${it.accountName}" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AmountText(
                                amount = Money(chq.amountPaise),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                decimals = data.decimals,
                                masked = data.hideAmounts
                            )
                        }

                        if (chq.status in setOf("IN_HAND", "DEPOSITED", "PENDING")) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (chq.status == "IN_HAND") {
                                    VanijyaButton(
                                        text = "Deposit",
                                        onClick = {
                                            callbacks.onUpdateChequeStatus(chq.id, "DEPOSITED", 0L, "")
                                            snackbar?.show("Cheque #${chq.chequeNumber} marked Deposited", VanijyaSnackbarType.INFO)
                                        },
                                        isOutlined = true,
                                        modifier = Modifier.weight(1f),
                                        testTag = "cheque_deposit_btn_${chq.id}"
                                    )
                                }
                                VanijyaButton(
                                    text = "Clear",
                                    onClick = {
                                        callbacks.onUpdateChequeStatus(chq.id, "CLEARED", 0L, "")
                                        snackbar?.show("Cheque #${chq.chequeNumber} cleared & posted to Bank", VanijyaSnackbarType.SUCCESS)
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "cheque_clear_btn_${chq.id}"
                                )
                                VanijyaButton(
                                    text = "Bounce",
                                    onClick = { bouncingCheque = chq },
                                    isOutlined = true,
                                    modifier = Modifier.weight(1f),
                                    testTag = "cheque_bounce_btn_${chq.id}"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    bouncingCheque?.let { chq ->
        var penaltyText by remember { mutableStateOf("250") }
        var bounceReason by remember { mutableStateOf("Insufficient funds") }
        GlassSheet(
            onDismissRequest = { bouncingCheque = null },
            title = "Mark Cheque Bounced",
            subtitle = "Reverses invoice settlement & restores party ledger balance",
            bottomBar = {
                BottomActionBar {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VanijyaButton("Cancel", { bouncingCheque = null }, isOutlined = true, modifier = Modifier.weight(1f))
                        VanijyaButton(
                            text = "Confirm Bounce",
                            onClick = {
                                val penaltyPaise = CashBankUiUtils.parseRupeesToPaise(penaltyText)
                                callbacks.onUpdateChequeStatus(chq.id, "BOUNCED", penaltyPaise, bounceReason.trim())
                                bouncingCheque = null
                                snackbar?.show("Cheque #${chq.chequeNumber} marked Bounced & party ledger reversed", VanijyaSnackbarType.WARNING)
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "cheque_bounce_confirm_btn"
                        )
                    }
                }
            }
        ) {
            OutlinedTextField(
                value = penaltyText,
                onValueChange = { penaltyText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) },
                label = { Text("Bounce Charges (₹)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bounceReason,
                onValueChange = { bounceReason = it },
                label = { Text("Bounce Reason") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BankAccountEditorSheet(
    companyId: String,
    existing: BankAccountEntity?,
    onDismiss: () -> Unit,
    onSave: (BankAccountEntity) -> Unit
) {
    var accountName by remember(existing) { mutableStateOf(existing?.accountName.orEmpty()) }
    var bankName by remember(existing) { mutableStateOf(existing?.bankName.orEmpty()) }
    var accountNumber by remember(existing) { mutableStateOf(existing?.accountNumber.orEmpty()) }
    var ifscCode by remember(existing) { mutableStateOf(existing?.ifscCode.orEmpty()) }
    var upiId by remember(existing) { mutableStateOf(existing?.upiId.orEmpty()) }
    var openingText by remember(existing) {
        val paise = existing?.openingBalancePaise ?: 0L
        mutableStateOf(
            if (paise == 0L) ""
            else if (paise % 100L == 0L) (paise / 100L).toString()
            else "${paise / 100L}.${kotlin.math.abs(paise % 100L).toString().padStart(2, '0')}"
        )
    }
    var isDefault by remember(existing) { mutableStateOf(existing?.isDefault ?: false) }
    var isActive by remember(existing) { mutableStateOf(existing?.isActive ?: true) }
    var notes by remember(existing) { mutableStateOf(existing?.notes.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = if (existing == null) "Add Bank Account" else "Edit Bank Account",
        subtitle = "Masked account number in lists • Tracks live balance & statements",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton("Cancel", onDismiss, isOutlined = true, modifier = Modifier.weight(1f))
                    VanijyaButton(
                        text = "Save Account",
                        onClick = {
                            if (accountName.isBlank()) {
                                errorMsg = "Account name is required."
                                return@VanijyaButton
                            }
                            val now = System.currentTimeMillis()
                            onSave(
                                BankAccountEntity(
                                    id = existing?.id ?: UUID.randomUUID().toString(),
                                    companyId = companyId,
                                    accountName = accountName.trim(),
                                    bankName = bankName.trim().ifBlank { accountName.trim() },
                                    accountNumber = accountNumber.trim(),
                                    ifscCode = ifscCode.trim().uppercase(),
                                    openingBalancePaise = CashBankUiUtils.parseRupeesToPaise(openingText),
                                    openingDate = existing?.openingDate ?: now,
                                    upiId = upiId.trim(),
                                    isDefault = isDefault,
                                    isActive = isActive,
                                    notes = notes.trim(),
                                    createdAt = existing?.createdAt ?: now,
                                    updatedAt = now
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "bank_account_save_btn"
                    )
                }
            }
        }
    ) {
        OutlinedTextField(
            value = accountName,
            onValueChange = { accountName = it; errorMsg = null },
            label = { Text("Account Name *") },
            placeholder = { Text("e.g., HDFC Current A/C") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("bank_account_name_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = bankName,
                onValueChange = { bankName = it },
                label = { Text("Bank Name") },
                placeholder = { Text("HDFC Bank") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = accountNumber,
                onValueChange = { accountNumber = it.filter { ch -> ch.isDigit() || ch == '-' }.take(20) },
                label = { Text("Account Number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = ifscCode,
                onValueChange = { ifscCode = it.uppercase().take(11) },
                label = { Text("IFSC Code") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = openingText,
                onValueChange = { openingText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' }.take(12) },
                label = { Text("Opening Balance (₹)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = upiId,
            onValueChange = { upiId = it },
            label = { Text("UPI ID (VPA)") },
            placeholder = { Text("business@hdfcbank") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Default Bank Account", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isDefault, onCheckedChange = { isDefault = it })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Account Active", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isActive, onCheckedChange = { isActive = it })
        }
        if (errorMsg != null) {
            Text(errorMsg!!, color = CoralError, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BankManualEntrySheet(
    action: BankManualActionType,
    companyId: String,
    accounts: List<BankAccountEntity>,
    onDismiss: () -> Unit,
    onSave: (BankEntryEntity) -> Unit
) {
    var selectedAccountId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull { it.isDefault }?.id ?: accounts.firstOrNull()?.id.orEmpty())
    }
    var amountText by remember { mutableStateOf("") }
    var referenceNo by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = action.title,
        subtitle = "Posts directly to selected bank account statement",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton("Cancel", onDismiss, isOutlined = true, modifier = Modifier.weight(1f))
                    VanijyaButton(
                        text = "Save ${action.title}",
                        onClick = {
                            val acc = accounts.firstOrNull { it.id == selectedAccountId }
                            val paise = CashBankUiUtils.parseRupeesToPaise(amountText)
                            if (acc == null) {
                                errorMsg = "Add an active bank account first."
                                return@VanijyaButton
                            }
                            if (paise <= 0L) {
                                errorMsg = "Enter a positive amount."
                                return@VanijyaButton
                            }
                            val now = System.currentTimeMillis()
                            onSave(
                                BankEntryEntity(
                                    id = UUID.randomUUID().toString(),
                                    companyId = companyId,
                                    bankAccountId = acc.id,
                                    bankAccountName = acc.accountName,
                                    entryNumber = referenceNo.ifBlank { "BNK-${(now % 100000L).toString().padStart(5, '0')}" },
                                    entryDate = now,
                                    direction = action.direction,
                                    entryType = action.entryType,
                                    paymentMode = "BANK",
                                    amountPaise = paise,
                                    category = action.defaultCategory,
                                    sourceType = CashBankConstants.SOURCE_MANUAL,
                                    referenceNo = referenceNo.trim(),
                                    note = note.trim().ifBlank { action.title },
                                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "bank_manual_save_btn"
                    )
                }
            }
        }
    ) {
        Text("Bank Account", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            accounts.forEach { acc ->
                FilterChip(
                    selected = selectedAccountId == acc.id,
                    onClick = { selectedAccountId = acc.id },
                    label = { Text("${acc.accountName} ${CashBankConstants.maskAccountNumber(acc.accountNumber)}") },
                    colors = vanijyaFilterChipColors()
                )
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12); errorMsg = null },
            label = { Text("Amount (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("bank_manual_amount_input")
        )
        OutlinedTextField(
            value = referenceNo,
            onValueChange = { referenceNo = it },
            label = { Text("Reference / UTR No.") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Particulars / Note") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMsg != null) {
            Text(errorMsg!!, color = CoralError, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BankTransferSheet(
    accounts: List<BankAccountEntity>,
    onDismiss: () -> Unit,
    onConfirmTransfer: (String, String, Long, Long, String, String) -> Unit
) {
    val allTargets = remember(accounts) {
        listOf("CASH" to "Cash Book (Cash in Hand)") +
            accounts.map { it.id to "${it.accountName} (${CashBankConstants.maskAccountNumber(it.accountNumber)})" }
    }
    var fromId by remember(allTargets) { mutableStateOf(allTargets.firstOrNull()?.first ?: "CASH") }
    var toId by remember(allTargets) {
        mutableStateOf(allTargets.firstOrNull { it.first != fromId }?.first ?: "CASH")
    }
    var amountText by remember { mutableStateOf("") }
    var referenceNo by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Transfer Between Accounts",
        subtitle = "Bank ↔ Bank or Bank ↔ Cash • Posts both sides atomically in one transaction",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton("Cancel", onDismiss, isOutlined = true, modifier = Modifier.weight(1f))
                    VanijyaButton(
                        text = "Transfer Now",
                        onClick = {
                            val paise = CashBankUiUtils.parseRupeesToPaise(amountText)
                            when {
                                fromId == toId -> errorMsg = "Source and destination must be different."
                                paise <= 0L -> errorMsg = "Enter a positive transfer amount."
                                else -> onConfirmTransfer(
                                    fromId,
                                    toId,
                                    paise,
                                    System.currentTimeMillis(),
                                    referenceNo.trim(),
                                    note.trim()
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "bank_transfer_save_btn"
                    )
                }
            }
        }
    ) {
        Text("From Account", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allTargets.forEach { (id, label) ->
                FilterChip(
                    selected = fromId == id,
                    onClick = { fromId = id; errorMsg = null },
                    label = { Text(label) },
                    colors = vanijyaFilterChipColors()
                )
            }
        }
        Text("To Account", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allTargets.forEach { (id, label) ->
                FilterChip(
                    selected = toId == id,
                    onClick = { toId = id; errorMsg = null },
                    label = { Text(label) },
                    colors = vanijyaFilterChipColors()
                )
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12); errorMsg = null },
            label = { Text("Transfer Amount (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("bank_transfer_amount_input")
        )
        OutlinedTextField(
            value = referenceNo,
            onValueChange = { referenceNo = it },
            label = { Text("Reference / Contra No.") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        if (errorMsg != null) {
            Text(errorMsg!!, color = CoralError, style = MaterialTheme.typography.bodySmall)
        }
    }
}
