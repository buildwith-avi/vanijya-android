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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BankAccountEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaExtendedFab
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.LoanEmiCalculator
import com.example.core.model.Money
import com.example.core.model.Step5BConstants
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.Step5BReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.util.UUID

@Composable
fun LoansTab(
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val snackbar = LocalVanijyaSnackbar.current
    val glass = LocalVanijyaGlass.current

    var selectedLoanId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddLoanSheet by rememberSaveable { mutableStateOf(false) }

    val activeLoans = remember(data.loans) {
        data.loans.filter { !it.isDeleted }.sortedByDescending { it.createdAt }
    }
    val borrowedOutstanding = remember(activeLoans) {
        activeLoans.filter { it.loanType == Step5BConstants.LOAN_BORROWED }.sumOf { it.outstandingPrincipalPaise }
    }
    val lentOutstanding = remember(activeLoans) {
        activeLoans.filter { it.loanType == Step5BConstants.LOAN_LENT }.sumOf { it.outstandingPrincipalPaise }
    }
    val dueOrOverdueEmis = remember(activeLoans, data.loanSchedules) {
        LoanEmiCalculator.dueOrOverdueEmis(activeLoans, data.loanSchedules)
    }

    val selectedLoan = remember(activeLoans, selectedLoanId) {
        selectedLoanId?.let { id -> activeLoans.firstOrNull { it.id == id } }
    }

    if (selectedLoan != null) {
        val loanRows = remember(data.loanSchedules, selectedLoan.id) {
            data.loanSchedules
                .filter { !it.isDeleted && it.loanId == selectedLoan.id }
                .sortedWith(compareBy<LoanScheduleEntity> { it.dueDate }.thenBy { it.installmentNo })
        }
        LoanDetailSubScreen(
            loan = selectedLoan,
            allLoans = activeLoans,
            scheduleRows = loanRows,
            data = data,
            callbacks = callbacks,
            onBack = { selectedLoanId = null }
        )
        return
    }

    Box(modifier = modifier.fillMaxSize().testTag("loans_tab_root")) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary Header Card
            item(key = "loans_summary") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Borrowed Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (data.hideAmounts) {
                                    Text("₹••••", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = CoralError)
                                } else {
                                    AmountText(
                                        amount = Money(borrowedOutstanding),
                                        decimals = data.decimals,
                                        color = CoralError,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Text("Lent Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (data.hideAmounts) {
                                    Text("₹••••", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary)
                                } else {
                                    AmountText(
                                        amount = Money(lentOutstanding),
                                        decimals = data.decimals,
                                        color = EmeraldPrimary,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }

                        if (dueOrOverdueEmis.isNotEmpty()) {
                            val overdueCount = dueOrOverdueEmis.count {
                                LoanEmiCalculator.effectiveScheduleStatus(it.second) == Step5BConstants.SCHEDULE_OVERDUE
                            }
                            StatusChip(
                                text = if (overdueCount > 0) "$overdueCount EMI overdue • ${dueOrOverdueEmis.size} due soon"
                                else "${dueOrOverdueEmis.size} EMI due within 3 days",
                                color = if (overdueCount > 0) CoralError else AmberSale
                            )
                        }
                    }
                }
            }

            if (activeLoans.isEmpty()) {
                item(key = "loans_empty") {
                    VanijyaEmptyState(
                        icon = Icons.Default.AccountBalance,
                        title = "No loan accounts added",
                        description = "Track borrowed or lent loans with reducing-balance or simple-interest EMI schedules, one-tap Pay EMI, prepayments, and PDF statements."
                    )
                }
            } else {
                items(activeLoans, key = { it.id }) { loan ->
                    val isBorrowed = loan.loanType == Step5BConstants.LOAN_BORROWED
                    val paidRatio = if (loan.principalPaise > 0L) {
                        ((loan.principalPaise - loan.outstandingPrincipalPaise).toFloat() / loan.principalPaise.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val rateText = "${loan.interestRateBps / 100}.${(loan.interestRateBps % 100).toString().padStart(2, '0')}%"

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedLoanId = loan.id }
                            .testTag("loan_card_${loan.id}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = loan.loanName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${loan.partyName.ifBlank { if (isBorrowed) "Lender" else "Borrower" }} • $rateText ${if (loan.interestType == Step5BConstants.INTEREST_SIMPLE) "Simple" else "Reducing"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusChip(
                                    text = if (loan.status == Step5BConstants.LOAN_CLOSED) "Closed" else if (isBorrowed) "Borrowed" else "Lent",
                                    color = when {
                                        loan.status == Step5BConstants.LOAN_CLOSED -> EmeraldPrimary
                                        isBorrowed -> CoralError
                                        else -> PurchaseBlue
                                    }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (data.hideAmounts) "₹••••" else Money(loan.outstandingPrincipalPaise).formatIndian(decimals = data.decimals),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isBorrowed) CoralError else EmeraldPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Monthly EMI (Day ${loan.paymentDay})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (data.hideAmounts) "₹••••" else Money(loan.emiAmountPaise).formatIndian(decimals = data.decimals),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { paidRatio },
                                color = EmeraldPrimary,
                                trackColor = glass.pillFill,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = "Principal ${Money(loan.principalPaise).formatIndian(decimals = 0)} • ${(paidRatio * 100).toInt()}% repaid • ${loan.tenureMonths} months",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        VanijyaExtendedFab(
            text = "Add Loan",
            icon = Icons.Default.Add,
            onClick = { showAddLoanSheet = true },
            containerColor = EmeraldPrimary,
            testTag = "add_loan_btn",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        )
    }

    if (showAddLoanSheet) {
        AddLoanGlassSheet(
            companyId = data.activeCompany?.id ?: "default",
            bankAccounts = data.bankAccounts,
            decimals = data.decimals,
            onSave = { loan ->
                callbacks.onSaveLoanWithSchedule(loan)
                snackbar?.show("Loan account & EMI schedule created", VanijyaSnackbarType.SUCCESS)
                showAddLoanSheet = false
            },
            onDismiss = { showAddLoanSheet = false }
        )
    }
}

@Composable
private fun AddLoanGlassSheet(
    companyId: String,
    bankAccounts: List<BankAccountEntity>,
    decimals: Int,
    onSave: (LoanEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val activeBanks = remember(bankAccounts) { bankAccounts.filter { !it.isDeleted && it.isActive } }
    var loanName by rememberSaveable { mutableStateOf("") }
    var loanType by rememberSaveable { mutableStateOf(Step5BConstants.LOAN_BORROWED) }
    var partyName by rememberSaveable { mutableStateOf("") }
    var principalText by rememberSaveable { mutableStateOf("") }
    var interestRateText by rememberSaveable { mutableStateOf("12") }
    var interestType by rememberSaveable { mutableStateOf(Step5BConstants.INTEREST_REDUCING) }
    var tenureText by rememberSaveable { mutableStateOf("12") }
    var paymentDayText by rememberSaveable { mutableStateOf("5") }
    var selectedBankId by rememberSaveable {
        mutableStateOf(activeBanks.firstOrNull { it.isDefault }?.id ?: activeBanks.firstOrNull()?.id.orEmpty())
    }

    val principalPaise = CashBankUiUtils.parseRupeesToPaise(principalText)
    val rateBps = remember(interestRateText) {
        val pct = interestRateText.toDoubleOrNull() ?: 0.0
        (pct * 100.0).toInt().coerceIn(0, 10000)
    }
    val tenureMonths = (tenureText.toIntOrNull() ?: 12).coerceIn(1, 360)
    val paymentDay = (paymentDayText.toIntOrNull() ?: 5).coerceIn(1, 28)

    val preview = remember(principalPaise, rateBps, interestType, tenureMonths, paymentDay) {
        LoanEmiCalculator.generateSchedule(
            companyId = companyId,
            loanId = "preview",
            principalPaise = principalPaise,
            annualInterestRateBps = rateBps,
            interestType = interestType,
            startDateMs = System.currentTimeMillis(),
            tenureMonths = tenureMonths,
            paymentDay = paymentDay
        )
    }
    val chosenBank = activeBanks.firstOrNull { it.id == selectedBankId } ?: activeBanks.firstOrNull()

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Add Loan Account",
        subtitle = "Auto-generates complete principal & interest EMI schedule",
        bottomBar = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VanijyaButton(text = "Cancel", onClick = onDismiss, isOutlined = true, modifier = Modifier.weight(1f))
                VanijyaButton(
                    text = "Create Loan",
                    onClick = {
                        if (loanName.trim().isNotEmpty() && principalPaise > 0L) {
                            val now = System.currentTimeMillis()
                            onSave(
                                LoanEntity(
                                    id = "loan_${UUID.randomUUID().toString().take(10)}",
                                    companyId = companyId,
                                    loanName = loanName.trim(),
                                    loanType = loanType,
                                    partyName = partyName.trim(),
                                    principalPaise = principalPaise,
                                    interestRateBps = rateBps,
                                    interestType = interestType,
                                    startDate = now,
                                    tenureMonths = tenureMonths,
                                    emiAmountPaise = preview.emiAmountPaise,
                                    paymentDay = paymentDay,
                                    bankAccountId = chosenBank?.id.orEmpty(),
                                    bankAccountName = chosenBank?.accountName.orEmpty(),
                                    outstandingPrincipalPaise = principalPaise,
                                    totalInterestPaise = preview.totalInterestPaise,
                                    status = Step5BConstants.LOAN_ACTIVE,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                        }
                    },
                    enabled = loanName.trim().isNotEmpty() && principalPaise > 0L,
                    containerColor = EmeraldPrimary,
                    modifier = Modifier.weight(1.5f),
                    testTag = "loan_save_btn"
                )
            }
        }
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = loanType == Step5BConstants.LOAN_BORROWED,
                onClick = { loanType = Step5BConstants.LOAN_BORROWED },
                label = { Text("Money Borrowed") },
                colors = vanijyaFilterChipColors()
            )
            FilterChip(
                selected = loanType == Step5BConstants.LOAN_LENT,
                onClick = { loanType = Step5BConstants.LOAN_LENT },
                label = { Text("Money Lent") },
                colors = vanijyaFilterChipColors()
            )
        }

        OutlinedTextField(
            value = loanName,
            onValueChange = { loanName = it },
            label = { Text("Loan Name (e.g., HDFC Business Loan)") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("loan_name_input")
        )
        OutlinedTextField(
            value = partyName,
            onValueChange = { partyName = it },
            label = { Text(if (loanType == Step5BConstants.LOAN_BORROWED) "Lender / Bank Name" else "Borrower Name") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("loan_party_input")
        )
        OutlinedTextField(
            value = principalText,
            onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) principalText = it },
            label = { Text("Principal Amount (₹)") },
            prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = vanijyaTextFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("loan_principal_input")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = interestRateText,
                onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) interestRateText = it },
                label = { Text("Interest % p.a.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = tenureText,
                onValueChange = { if (it.all { ch -> ch.isDigit() }) tenureText = it.take(3) },
                label = { Text("Tenure (Months)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = paymentDayText,
                onValueChange = { if (it.all { ch -> ch.isDigit() }) paymentDayText = it.take(2) },
                label = { Text("EMI Day") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(0.8f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = interestType == Step5BConstants.INTEREST_REDUCING,
                onClick = { interestType = Step5BConstants.INTEREST_REDUCING },
                label = { Text("Reducing Balance") },
                colors = vanijyaFilterChipColors()
            )
            FilterChip(
                selected = interestType == Step5BConstants.INTEREST_SIMPLE,
                onClick = { interestType = Step5BConstants.INTEREST_SIMPLE },
                label = { Text("Simple Interest") },
                colors = vanijyaFilterChipColors()
            )
        }

        if (activeBanks.isNotEmpty()) {
            Text("Default Bank Account", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                activeBanks.forEach { bank ->
                    FilterChip(
                        selected = bank.id == chosenBank?.id,
                        onClick = { selectedBankId = bank.id },
                        label = { Text(bank.accountName, maxLines = 1) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
        }

        if (principalPaise > 0L) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Estimated EMI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Money(preview.emiAmountPaise).formatIndian(decimals = decimals),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Total Interest", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            Money(preview.totalInterestPaise).formatIndian(decimals = decimals),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = CoralError
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanDetailSubScreen(
    loan: LoanEntity,
    allLoans: List<LoanEntity>,
    scheduleRows: List<LoanScheduleEntity>,
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbar = LocalVanijyaSnackbar.current
    val activeBanks = remember(data.bankAccounts) { data.bankAccounts.filter { !it.isDeleted && it.isActive } }

    var payTargetRow by remember { mutableStateOf<LoanScheduleEntity?>(null) }
    var showPrepaymentSheet by rememberSaveable { mutableStateOf(false) }

    // PDF preview state
    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewAccent by remember { mutableStateOf(data.pdfPrintSettings.accentColor) }
    var previewBw by remember { mutableStateOf(data.pdfPrintSettings.blackAndWhitePrint) }
    var previewVersion by remember { mutableIntStateOf(0) }

    val renderStatementPdf: (PdfAccentColor, Boolean) -> Unit = { accent, bw ->
        val spec = Step5BReportPdfGenerators.buildLoanStatementSpec(
            loan = loan,
            allLoans = allLoans,
            schedules = scheduleRows
        )
        val res = VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = data.activeCompany,
            spec = spec,
            printSettings = data.pdfPrintSettings.copy(accentColor = accent, blackAndWhitePrint = bw)
        )
        previewAccent = accent
        previewBw = bw
        previewFile = res.file
        previewVersion++
    }

    GlassSubScreen(
        onBack = onBack,
        title = loan.loanName,
        subtitle = "${loan.partyName.ifBlank { loan.loanType }} • ${loan.interestRateBps / 100}.${(loan.interestRateBps % 100).toString().padStart(2, '0')}% (${loan.interestType.replace('_', ' ')})",
        screenTestTag = "loan_detail_screen",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "loan_kpis") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Outstanding Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(
                                    amount = Money(loan.outstandingPrincipalPaise),
                                    decimals = data.decimals,
                                    color = CoralError,
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Monthly EMI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(
                                    amount = Money(loan.emiAmountPaise),
                                    decimals = data.decimals,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Paid Principal: ${Money(loan.totalPaidPrincipalPaise).formatIndian(decimals = 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                            Text(
                                "Paid Interest: ${Money(loan.totalPaidInterestPaise).formatIndian(decimals = 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            VanijyaButton(
                                text = "Prepayment",
                                onClick = { showPrepaymentSheet = true },
                                icon = Icons.Default.TrendingDown,
                                isOutlined = true,
                                enabled = loan.outstandingPrincipalPaise > 0L,
                                modifier = Modifier.weight(1f),
                                testTag = "loan_prepayment_btn"
                            )
                            VanijyaButton(
                                text = "Statement PDF",
                                onClick = { renderStatementPdf(previewAccent, previewBw) },
                                icon = Icons.Default.PictureAsPdf,
                                containerColor = PurchaseBlue,
                                modifier = Modifier.weight(1f),
                                testTag = "loan_statement_pdf_btn"
                            )
                        }
                    }
                }
            }

            item(key = "schedule_header") {
                Text(
                    text = "EMI Schedule (${scheduleRows.size} entries)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            items(scheduleRows, key = { it.id }) { row ->
                val effStatus = LoanEmiCalculator.effectiveScheduleStatus(row)
                val statusColor = when (effStatus) {
                    Step5BConstants.SCHEDULE_PAID -> EmeraldPrimary
                    Step5BConstants.SCHEDULE_OVERDUE -> CoralError
                    else -> AmberSale
                }
                val statusLabel = when (effStatus) {
                    Step5BConstants.SCHEDULE_PAID -> "Paid"
                    Step5BConstants.SCHEDULE_OVERDUE -> "Overdue"
                    else -> "Due"
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (row.entryType == Step5BConstants.SCHEDULE_PREPAYMENT) {
                                        "Prepayment"
                                    } else {
                                        "EMI #${row.installmentNo}"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                StatusChip(text = statusLabel, color = statusColor)
                            }
                            Text(
                                text = "Due ${CashBankUiUtils.formatDateShort(row.dueDate)} • Prin ${Money(row.principalComponentPaise).formatIndian(decimals = 0)} + Int ${Money(row.interestComponentPaise).formatIndian(decimals = 0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Closing Balance: ${Money(row.closingPrincipalPaise).formatIndian(decimals = data.decimals)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AmountText(
                                amount = Money(row.emiAmountPaise),
                                decimals = data.decimals,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            if (effStatus != Step5BConstants.SCHEDULE_PAID) {
                                VanijyaButton(
                                    text = "Pay EMI",
                                    onClick = { payTargetRow = row },
                                    icon = Icons.Default.Payments,
                                    containerColor = EmeraldPrimary,
                                    testTag = "pay_emi_btn_${row.installmentNo}"
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Paid", tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        CashBankUiUtils.formatDateShort(row.paidDate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EmeraldPrimary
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

    // One-Tap Pay EMI Sheet
    payTargetRow?.let { row ->
        var mode by rememberSaveable(row.id) { mutableStateOf(if (activeBanks.isNotEmpty()) "BANK" else "CASH") }
        var bankId by rememberSaveable(row.id) {
            mutableStateOf(
                loan.bankAccountId.takeIf { it.isNotBlank() }
                    ?: activeBanks.firstOrNull { it.isDefault }?.id
                    ?: activeBanks.firstOrNull()?.id.orEmpty()
            )
        }
        var note by rememberSaveable(row.id) { mutableStateOf("") }
        val chosenBank = activeBanks.firstOrNull { it.id == bankId } ?: activeBanks.firstOrNull()

        GlassSheet(
            onDismissRequest = { payTargetRow = null },
            title = "Pay EMI #${row.installmentNo}",
            subtitle = "Posts ${Money(row.emiAmountPaise).formatIndian(decimals = data.decimals)} to bank/cash & loan ledger",
            bottomBar = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VanijyaButton(text = "Cancel", onClick = { payTargetRow = null }, isOutlined = true, modifier = Modifier.weight(1f))
                    VanijyaButton(
                        text = "Confirm Pay EMI",
                        onClick = {
                            callbacks.onPayLoanEmi(
                                loan.id,
                                row.id,
                                System.currentTimeMillis(),
                                mode,
                                if (mode == "CASH") "" else chosenBank?.id.orEmpty(),
                                note.trim()
                            )
                            snackbar?.show("EMI #${row.installmentNo} paid & posted", VanijyaSnackbarType.SUCCESS)
                            payTargetRow = null
                        },
                        containerColor = EmeraldPrimary,
                        modifier = Modifier.weight(1.5f),
                        testTag = "confirm_pay_emi_btn"
                    )
                }
            }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BANK", "UPI", "CASH", "CHEQUE").forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
            if (mode != "CASH" && activeBanks.isNotEmpty()) {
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
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Reference / Note (Optional)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Prepayment Sheet
    if (showPrepaymentSheet) {
        var amountText by rememberSaveable { mutableStateOf("") }
        var mode by rememberSaveable { mutableStateOf(if (activeBanks.isNotEmpty()) "BANK" else "CASH") }
        var bankId by rememberSaveable {
            mutableStateOf(
                loan.bankAccountId.takeIf { it.isNotBlank() }
                    ?: activeBanks.firstOrNull { it.isDefault }?.id
                    ?: activeBanks.firstOrNull()?.id.orEmpty()
            )
        }
        var note by rememberSaveable { mutableStateOf("") }
        val prepayPaise = CashBankUiUtils.parseRupeesToPaise(amountText)
        val chosenBank = activeBanks.firstOrNull { it.id == bankId } ?: activeBanks.firstOrNull()

        GlassSheet(
            onDismissRequest = { showPrepaymentSheet = false },
            title = "Record Prepayment",
            subtitle = "Reduces principal directly & recalculates future EMIs",
            bottomBar = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VanijyaButton(text = "Cancel", onClick = { showPrepaymentSheet = false }, isOutlined = true, modifier = Modifier.weight(1f))
                    VanijyaButton(
                        text = "Apply Prepayment",
                        onClick = {
                            if (prepayPaise > 0L) {
                                callbacks.onRecordLoanPrepayment(
                                    loan.id,
                                    prepayPaise,
                                    System.currentTimeMillis(),
                                    mode,
                                    if (mode == "CASH") "" else chosenBank?.id.orEmpty(),
                                    note.trim()
                                )
                                snackbar?.show("Prepayment recorded & schedule recalculated", VanijyaSnackbarType.SUCCESS)
                                showPrepaymentSheet = false
                            }
                        },
                        enabled = prepayPaise > 0L,
                        containerColor = EmeraldPrimary,
                        modifier = Modifier.weight(1.5f),
                        testTag = "confirm_prepayment_btn"
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { if (it.all { ch -> ch.isDigit() || ch == '.' }) amountText = it },
                label = { Text("Prepayment Amount (₹)") },
                prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                supportingText = { Text("Max outstanding: ${Money(loan.outstandingPrincipalPaise).formatIndian(decimals = data.decimals)}") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("BANK", "UPI", "CASH").forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
            if (mode != "CASH" && activeBanks.isNotEmpty()) {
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
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (Optional)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = "Loan Statement — ${loan.loanName}",
            subtitle = "Version $previewVersion",
            onDismiss = { previewFile = null },
            onShare = { shared ->
                VanijyaPdfPrintAndShareHelper.sharePdf(
                    context = context,
                    file = shared,
                    chooserTitle = "Share Loan Statement PDF"
                )
            },
            onPrint = { printed ->
                VanijyaPdfPrintAndShareHelper.printPdf(
                    context = context,
                    file = printed,
                    jobName = "Vanijya_Loan_Statement"
                )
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
            }
        )
    }
}
