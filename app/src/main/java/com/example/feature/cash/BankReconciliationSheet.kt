package com.example.feature.cash

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.BankReconciliationEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.BankAccountCalculator
import com.example.core.model.BankCsvReconciliationEngine
import com.example.core.model.BankReconciliationMatchResult
import com.example.core.model.CashBankConstants
import com.example.core.model.CsvColumnMapping
import com.example.core.model.Money
import com.example.core.model.ParsedBankStatementCsvRow
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

/**
 * Full-screen Bank Reconciliation & Offline CSV Statement Importer for one Bank Account.
 * Uses Android SAF (`OpenDocument`) for zero-permission local CSV reading.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankReconciliationSubScreen(
    account: BankAccountEntity,
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    val snackbar = LocalVanijyaSnackbar.current

    var statusFilter by rememberSaveable { mutableStateOf("All") }
    var editingDateEntry by remember { mutableStateOf<BankEntryEntity?>(null) }

    // Offline CSV Import state
    var showCsvImportSheet by remember { mutableStateOf(false) }
    var rawCsvText by remember { mutableStateOf("") }
    var csvGrid by remember { mutableStateOf<List<List<String>>>(emptyList()) }
    var csvMapping by remember { mutableStateOf(CsvColumnMapping()) }
    var dateWindowDays by remember { mutableIntStateOf(3) }
    var matchResult by remember { mutableStateOf<BankReconciliationMatchResult?>(null) }
    var manualMatchTargetRow by remember { mutableStateOf<ParsedBankStatementCsvRow?>(null) }

    val accountEntries = remember(data.bankEntries, account.id) {
        data.bankEntries
            .filter { !it.isDeleted && it.bankAccountId == account.id }
            .sortedWith(compareByDescending<BankEntryEntity> { it.entryDate }.thenByDescending { it.createdAt })
    }

    val snapshot = remember(account, data.bankEntries) {
        BankAccountCalculator.computeAllAccountSnapshots(listOf(account), data.bankEntries).firstOrNull()
    }

    val filteredEntries = remember(accountEntries, statusFilter) {
        accountEntries.filter { e ->
            when (statusFilter) {
                "Cleared" -> e.reconciliationStatus == CashBankConstants.RECON_CLEARED
                "Uncleared" -> e.reconciliationStatus != CashBankConstants.RECON_CLEARED
                else -> true
            }
        }
    }

    val csvFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream)).readText()
                }
            }.onSuccess { text ->
                if (!text.isNullOrBlank()) {
                    rawCsvText = text
                    val grid = BankCsvReconciliationEngine.parseCsvGrid(text)
                    csvGrid = grid
                    csvMapping = BankCsvReconciliationEngine.autoDetectMapping(grid)
                    matchResult = null
                    showCsvImportSheet = true
                } else {
                    snackbar?.show("Selected CSV file is empty", VanijyaSnackbarType.WARNING)
                }
            }.onFailure {
                snackbar?.show("Could not read CSV file", VanijyaSnackbarType.ERROR)
            }
        }
    }

    val filterSpecs = remember(statusFilter, accountEntries) {
        val clearedCnt = accountEntries.count { it.reconciliationStatus == CashBankConstants.RECON_CLEARED }
        val unclearedCnt = accountEntries.size - clearedCnt
        listOf(
            FilterSpec(
                key = "status",
                label = "Status",
                options = listOf(
                    FilterOption("All", "All", accountEntries.size),
                    FilterOption("Uncleared", "Uncleared", unclearedCnt, GoldPrimary),
                    FilterOption("Cleared", "Cleared", clearedCnt, EmeraldPrimary)
                ),
                selectedIds = setOf(statusFilter),
                defaultOptionId = "All",
                testTag = "recon_filter_status"
            )
        )
    }

    GlassSubScreen(
        onBack = onBack,
        title = "Reconcile • ${account.accountName}",
        subtitle = "${account.bankName} ${CashBankConstants.maskAccountNumber(account.accountNumber)}",
        screenTestTag = "bank_reconciliation_screen",
        backButtonTestTag = "bank_reconciliation_back_btn",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    elevated = true,
                    accentTint = PurchaseBlue
                ) {
                    val bookBal = snapshot?.currentBalancePaise ?: account.openingBalancePaise
                    val clearedBal = snapshot?.clearedBalancePaise ?: account.openingBalancePaise
                    val diffBal = bookBal - clearedBal

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Book Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(bookBal),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                decimals = data.decimals,
                                masked = data.hideAmounts
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Cleared Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(clearedBal),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldPrimary,
                                decimals = data.decimals,
                                masked = data.hideAmounts
                            )
                        }
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text("Uncleared", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            AmountText(
                                amount = Money(diffBal),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (diffBal == 0L) EmeraldPrimary else AmberSale,
                                decimals = data.decimals,
                                masked = data.hideAmounts
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = glass.subtleDivider)
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VanijyaButton(
                            text = "Import Statement CSV",
                            onClick = {
                                csvFilePicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                            },
                            icon = Icons.Default.FileUpload,
                            modifier = Modifier.weight(1f),
                            testTag = "recon_import_csv_btn"
                        )
                        VanijyaButton(
                            text = "Paste CSV",
                            onClick = { showCsvImportSheet = true },
                            isOutlined = true,
                            testTag = "recon_paste_csv_btn"
                        )
                    }
                }
            }

            // Compact FilterBar
            item {
                FilterBar(
                    filters = filterSpecs,
                    onFilterChange = { _, ids -> statusFilter = ids.firstOrNull() ?: "All" },
                    onClearAll = { statusFilter = "All" },
                    resultSummary = "${filteredEntries.size} bank entr${if (filteredEntries.size == 1) "y" else "ies"} (${snapshot?.unclearedCount ?: 0} uncleared)",
                    testTagPrefix = "recon"
                )
            }

            if (filteredEntries.isEmpty()) {
                item {
                    VanijyaEmptyState(
                        icon = Icons.Default.PendingActions,
                        title = "No entries to reconcile",
                        description = "Bank entries for ${account.accountName} will appear here for one-tap Cleared/Uncleared reconciliation."
                    )
                }
            } else {
                items(filteredEntries, key = { it.id }) { entry ->
                    val isCleared = entry.reconciliationStatus == CashBankConstants.RECON_CLEARED
                    val isDeposit = entry.direction == CashBankConstants.DIR_DEPOSIT
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recon_entry_row_${entry.id}"),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusChip(status = if (isCleared) "Cleared" else "Pending")
                                    Text(
                                        text = CashBankUiUtils.formatDateShort(entry.entryDate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = entry.note.ifBlank { entry.partyName.ifBlank { entry.category } },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isCleared && entry.statementDate > 0L) {
                                    Text(
                                        text = "Bank stmt date: ${CashBankUiUtils.formatDateShort(entry.statementDate)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AmountText(
                                    amount = Money(entry.amountPaise),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isDeposit) EmeraldPrimary else CoralError,
                                    prefix = if (isDeposit) "+ " else "− ",
                                    decimals = data.decimals,
                                    masked = data.hideAmounts
                                )
                                Surface(
                                    color = if (isCleared) EmeraldPrimary.copy(alpha = 0.16f) else glass.pillFill,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isCleared) EmeraldPrimary.copy(alpha = 0.45f) else glass.borderGradientStart
                                    ),
                                    modifier = Modifier
                                        .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            if (isCleared) {
                                                callbacks.onMarkBankEntryReconciled(entry.id, false, 0L, "", "")
                                                snackbar?.show("Marked uncleared", VanijyaSnackbarType.INFO)
                                            } else {
                                                editingDateEntry = entry
                                            }
                                        }
                                        .testTag("recon_toggle_btn_${entry.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isCleared) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = if (isCleared) "Mark uncleared" else "Mark cleared",
                                            tint = if (isCleared) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isCleared) "Cleared" else "Clear",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (isCleared) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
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

    // Statement Date Picker when marking an entry Cleared
    editingDateEntry?.let { target ->
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = target.statementDate.takeIf { it > 0L } ?: target.entryDate
        )
        DatePickerDialog(
            onDismissRequest = { editingDateEntry = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val stmtDate = pickerState.selectedDateMillis ?: target.entryDate
                        callbacks.onMarkBankEntryReconciled(
                            target.id,
                            true,
                            stmtDate,
                            target.note.ifBlank { target.partyName },
                            target.referenceNo
                        )
                        editingDateEntry = null
                        snackbar?.show("Marked cleared (${CashBankUiUtils.formatDateShort(stmtDate)})", VanijyaSnackbarType.SUCCESS)
                    }
                ) { Text("Mark Cleared") }
            },
            dismissButton = {
                TextButton(onClick = { editingDateEntry = null }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }

    // Offline CSV Import Mapping, Preview & Auto-Match Sheet
    if (showCsvImportSheet) {
        BankCsvImportSheet(
            account = account,
            companyId = data.activeCompany?.id ?: "local",
            rawCsvText = rawCsvText,
            onRawCsvChange = { text ->
                rawCsvText = text
                val grid = BankCsvReconciliationEngine.parseCsvGrid(text)
                csvGrid = grid
                csvMapping = BankCsvReconciliationEngine.autoDetectMapping(grid)
                matchResult = null
            },
            csvGrid = csvGrid,
            mapping = csvMapping,
            onMappingChange = {
                csvMapping = it
                matchResult = null
            },
            dateWindowDays = dateWindowDays,
            onDateWindowDaysChange = {
                dateWindowDays = it
                matchResult = null
            },
            matchResult = matchResult,
            unclearedEntries = accountEntries.filter { it.reconciliationStatus != CashBankConstants.RECON_CLEARED },
            onRunAutoMatch = {
                val (parsedRows, skipped) = BankCsvReconciliationEngine.extractStatementRows(csvGrid, csvMapping)
                val uncleared = accountEntries.filter { it.reconciliationStatus != CashBankConstants.RECON_CLEARED }
                val res = BankCsvReconciliationEngine.autoMatchRows(parsedRows, uncleared, dateWindowDays)
                matchResult = res.copy(skippedRowCount = skipped)
            },
            onConfirmMatches = { res ->
                val batchId = "csv_${UUID.randomUUID().toString().take(8)}"
                val matchTriples = res.matchedPairs.map { pair ->
                    Triple(
                        pair.matchedEntry.id,
                        pair.csvRow.statementDateMs,
                        pair.csvRow.particulars to pair.csvRow.reference
                    )
                }
                val unmatchedEntities = res.unmatchedCsvRows.map { row ->
                    val now = System.currentTimeMillis()
                    BankReconciliationEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = data.activeCompany?.id ?: "local",
                        bankAccountId = account.id,
                        statementDate = row.statementDateMs,
                        statementParticulars = row.particulars,
                        statementReference = row.reference,
                        statementAmountPaise = row.amountPaise,
                        direction = row.direction,
                        status = "UNMATCHED",
                        importBatchId = batchId,
                        createdAt = now,
                        updatedAt = now
                    )
                }
                callbacks.onApplyCsvReconciliationMatches(
                    account.id,
                    matchTriples,
                    unmatchedEntities
                ) { clearedCount ->
                    snackbar?.show("Auto-cleared $clearedCount bank entry(ies)", VanijyaSnackbarType.SUCCESS)
                }
                if (res.unmatchedCsvRows.isEmpty()) {
                    showCsvImportSheet = false
                } else {
                    // Keep unmatched rows visible for one-tap entry creation or manual match
                    matchResult = res.copy(matchedPairs = emptyList())
                }
            },
            onCreateEntryFromCsvRow = { row ->
                val now = System.currentTimeMillis()
                val newEntry = BankEntryEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = data.activeCompany?.id ?: "local",
                    bankAccountId = account.id,
                    bankAccountName = account.accountName,
                    entryNumber = row.reference.ifBlank { "CSV-${row.rowIndex}" },
                    entryDate = row.statementDateMs,
                    direction = row.direction,
                    entryType = if (row.direction == CashBankConstants.DIR_DEPOSIT) CashBankConstants.TYPE_DEPOSIT else CashBankConstants.TYPE_WITHDRAWAL,
                    paymentMode = "BANK",
                    amountPaise = row.amountPaise,
                    category = if (row.direction == CashBankConstants.DIR_DEPOSIT) "Bank Deposit" else "Bank Charges",
                    sourceType = CashBankConstants.SOURCE_MANUAL,
                    referenceNo = row.reference,
                    note = row.particulars,
                    reconciliationStatus = CashBankConstants.RECON_CLEARED,
                    statementDate = row.statementDateMs,
                    createdAt = now,
                    updatedAt = now
                )
                callbacks.onSaveBankEntry(newEntry)
                matchResult = matchResult?.let { current ->
                    current.copy(unmatchedCsvRows = current.unmatchedCsvRows.filterNot { it.rowIndex == row.rowIndex })
                }
                snackbar?.show("Created & cleared entry (${Money(row.amountPaise).formatIndian()})", VanijyaSnackbarType.SUCCESS)
            },
            onManualMatchRow = { row -> manualMatchTargetRow = row },
            onDismiss = { showCsvImportSheet = false }
        )
    }

    // Manual Match Picker for an unmatched CSV row
    manualMatchTargetRow?.let { csvRow ->
        val candidates = accountEntries.filter { it.reconciliationStatus != CashBankConstants.RECON_CLEARED }
        GlassSheet(
            onDismissRequest = { manualMatchTargetRow = null },
            title = "Match Statement Row",
            subtitle = "${csvRow.rawDate} • ${Money(csvRow.amountPaise).formatIndian()} (${csvRow.direction})"
        ) {
            if (candidates.isEmpty()) {
                Text("No uncleared book entries left to match.", style = MaterialTheme.typography.bodyMedium)
            } else {
                candidates.forEach { entry ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(12.dp),
                        onClick = {
                            callbacks.onMarkBankEntryReconciled(
                                entry.id,
                                true,
                                csvRow.statementDateMs,
                                csvRow.particulars,
                                csvRow.reference
                            )
                            matchResult = matchResult?.let { current ->
                                current.copy(unmatchedCsvRows = current.unmatchedCsvRows.filterNot { it.rowIndex == csvRow.rowIndex })
                            }
                            manualMatchTargetRow = null
                            snackbar?.show("Matched & cleared manually", VanijyaSnackbarType.SUCCESS)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.note.ifBlank { entry.partyName.ifBlank { entry.category } }, fontWeight = FontWeight.SemiBold)
                                Text(CashBankUiUtils.formatDateShort(entry.entryDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Money(entry.amountPaise).formatIndian(), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BankCsvImportSheet(
    account: BankAccountEntity,
    companyId: String,
    rawCsvText: String,
    onRawCsvChange: (String) -> Unit,
    csvGrid: List<List<String>>,
    mapping: CsvColumnMapping,
    onMappingChange: (CsvColumnMapping) -> Unit,
    dateWindowDays: Int,
    onDateWindowDaysChange: (Int) -> Unit,
    matchResult: BankReconciliationMatchResult?,
    unclearedEntries: List<BankEntryEntity>,
    onRunAutoMatch: () -> Unit,
    onConfirmMatches: (BankReconciliationMatchResult) -> Unit,
    onCreateEntryFromCsvRow: (ParsedBankStatementCsvRow) -> Unit,
    onManualMatchRow: (ParsedBankStatementCsvRow) -> Unit,
    onDismiss: () -> Unit
) {
    val columns = remember(csvGrid) {
        val maxCols = csvGrid.maxOfOrNull { it.size } ?: 0
        val header = csvGrid.firstOrNull().orEmpty()
        (0 until maxCols).map { idx ->
            val h = header.getOrNull(idx).orEmpty().ifBlank { "Column ${idx + 1}" }
            idx to "Col ${idx + 1}: $h"
        }
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Offline CSV Reconciliation",
        subtitle = "100% local matching for ${account.accountName}",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton(
                        text = "Close",
                        onClick = onDismiss,
                        isOutlined = true,
                        modifier = Modifier.weight(1f)
                    )
                    if (matchResult == null) {
                        VanijyaButton(
                            text = "Auto-Match Rows",
                            onClick = onRunAutoMatch,
                            enabled = csvGrid.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            testTag = "csv_run_automatch_btn"
                        )
                    } else if (matchResult.matchedPairs.isNotEmpty()) {
                        VanijyaButton(
                            text = "Clear ${matchResult.matchedPairs.size} Matched",
                            onClick = { onConfirmMatches(matchResult) },
                            modifier = Modifier.weight(1f),
                            testTag = "csv_confirm_matches_btn"
                        )
                    }
                }
            }
        }
    ) {
        OutlinedTextField(
            value = rawCsvText,
            onValueChange = onRawCsvChange,
            label = { Text("Bank Statement CSV (Date, Particulars, Debit, Credit)") },
            placeholder = { Text("Date,Particulars,Ref,Debit,Credit\n18/04/2026,UPI Receipt,UTR123,,15000.00") },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(14.dp),
            colors = vanijyaTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("csv_paste_input")
        )

        if (csvGrid.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("First row is header", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = mapping.hasHeaderRow,
                    onCheckedChange = { onMappingChange(mapping.copy(hasHeaderRow = it)) }
                )
            }

            // Column Mapping Selectors
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CsvColumnDropdown("Date", mapping.dateColumnIndex, columns, false) {
                    onMappingChange(mapping.copy(dateColumnIndex = it))
                }
                CsvColumnDropdown("Particulars", mapping.particularsColumnIndex, columns, false) {
                    onMappingChange(mapping.copy(particularsColumnIndex = it))
                }
                CsvColumnDropdown("Reference", mapping.referenceColumnIndex, columns, true) {
                    onMappingChange(mapping.copy(referenceColumnIndex = it))
                }
                CsvColumnDropdown("Debit", mapping.debitColumnIndex, columns, true) {
                    onMappingChange(mapping.copy(debitColumnIndex = it, signedAmountColumnIndex = -1))
                }
                CsvColumnDropdown("Credit", mapping.creditColumnIndex, columns, true) {
                    onMappingChange(mapping.copy(creditColumnIndex = it, signedAmountColumnIndex = -1))
                }
                CsvColumnDropdown("Signed Amt", mapping.signedAmountColumnIndex, columns, true) {
                    onMappingChange(mapping.copy(signedAmountColumnIndex = it))
                }
            }

            // Date Window Selector
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Date window:", style = MaterialTheme.typography.labelMedium)
                listOf(1, 3, 7).forEach { w ->
                    FilterChip(
                        selected = dateWindowDays == w,
                        onClick = { onDateWindowDaysChange(w) },
                        label = { Text("±$w d") },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }

            // Preview First 3 Rows
            val previewRows = csvGrid.drop(if (mapping.hasHeaderRow) 1 else 0).take(3)
            if (previewRows.isNotEmpty()) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Text(
                        text = "Preview (${csvGrid.size - if (mapping.hasHeaderRow) 1 else 0} data rows)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    previewRows.forEach { row ->
                        Text(
                            text = row.joinToString(" | "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Match Results
        if (matchResult != null) {
            Text(
                text = "Matched: ${matchResult.matchedPairs.size} • Unmatched: ${matchResult.unmatchedCsvRows.size} • Skipped: ${matchResult.skippedRowCount}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )

            matchResult.matchedPairs.forEach { pair ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    accentTint = EmeraldPrimary,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pair.csvRow.particulars, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Matches book: ${pair.matchedEntry.note.ifBlank { pair.matchedEntry.category }} (Δ${pair.dateDiffDays}d)",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                        Text(
                            text = Money(pair.csvRow.amountPaise).formatIndian(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary
                        )
                    }
                }
            }

            if (matchResult.unmatchedCsvRows.isNotEmpty()) {
                Text(
                    text = "Unmatched Statement Rows (${matchResult.unmatchedCsvRows.size})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = AmberSale
                )
                matchResult.unmatchedCsvRows.forEach { row ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.particulars, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${row.rawDate} • ${row.direction}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Money(row.amountPaise).formatIndian(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (row.direction == CashBankConstants.DIR_DEPOSIT) EmeraldPrimary else CoralError
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (unclearedEntries.isNotEmpty()) {
                                TextButton(onClick = { onManualMatchRow(row) }) {
                                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Match Manually")
                                }
                            }
                            TextButton(onClick = { onCreateEntryFromCsvRow(row) }) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Create Entry")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CsvColumnDropdown(
    label: String,
    selectedIndex: Int,
    columns: List<Pair<Int, String>>,
    allowNone: Boolean,
    onSelected: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val display = if (selectedIndex < 0) "None" else columns.firstOrNull { it.first == selectedIndex }?.second ?: "Col ${selectedIndex + 1}"

    Box {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = true }
        ) {
            Text(
                text = "$label: $display",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                maxLines = 1
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (allowNone) {
                DropdownMenuItem(
                    text = { Text("None") },
                    onClick = {
                        expanded = false
                        onSelected(-1)
                    }
                )
            }
            columns.forEach { (idx, name) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        expanded = false
                        onSelected(idx)
                    }
                )
            }
        }
    }
}
