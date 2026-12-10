package com.example.feature.staff

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayslipEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.EmptyState
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.model.Money
import com.example.core.model.PayrollEngine
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.core.pdf.Step6BReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.util.Calendar

/**
 * Step 6B Payroll Segment (Staff -> Payroll):
 * - Month selector (< November 2026 >)
 * - Glass Summary Card (employees, gross, deductions, net, paid, pending + single-line StatusChip)
 * - Run Payroll / Refresh Draft / Approve / Unlock (with audit reason) / Pay All / Share All ZIP
 * - Employee lines with paid & pending amounts, tap to edit (Draft) or pay/view payslip (Approved)
 * - Payslip PDF preview via [ZoomablePdfPreviewDialog] (`LocalPdfPreviewHost`)
 * - Zero biometric or PIN prompts inside Staff.
 */
@Composable
fun PayrollTabContent(
    data: StaffScreenData,
    callbacks: StaffScreenCallbacks,
    hideAmounts: Boolean,
    decimals: Int,
    onShowMessage: (String, VanijyaSnackbarType) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    val nowCal = remember { Calendar.getInstance() }
    var selectedYear by rememberSaveable { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(nowCal.get(Calendar.MONTH) + 1) }

    val monthKey = remember(selectedYear, selectedMonth) {
        Step6AConstants.toMonthKey(selectedYear, selectedMonth)
    }
    val monthLabel = remember(selectedYear, selectedMonth) {
        Step6AConstants.formatMonthLabel(selectedYear, selectedMonth)
    }
    val companyId = data.activeCompany?.id.orEmpty()
    val activeEmployees = remember(data.employees) {
        data.employees.filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
    }
    val currentRun = remember(data.payrollRuns, monthKey) {
        data.payrollRuns.firstOrNull { !it.isDeleted && it.monthKey == monthKey }
    }
    val runLines = remember(data.payrollLines, currentRun?.id) {
        if (currentRun == null) emptyList()
        else data.payrollLines
            .filter { !it.isDeleted && it.payrollRunId == currentRun.id }
            .sortedBy { it.employeeName }
    }
    val runPayslips = remember(data.payslips, currentRun?.id) {
        if (currentRun == null) emptyList()
        else data.payslips.filter { !it.isDeleted && it.payrollRunId == currentRun.id }
    }
    val runPayments = remember(data.payrollPayments, currentRun?.id) {
        if (currentRun == null) emptyList()
        else data.payrollPayments.filter { !it.isDeleted && it.payrollRunId == currentRun.id }
    }
    val activeSetting = remember(data.payrollSettings, companyId, selectedYear, selectedMonth) {
        PayrollEngine.activeSettingForDate(
            settings = data.payrollSettings,
            companyId = companyId,
            asOfEpochMs = Step6BConstants.monthEndEpochMs(selectedYear, selectedMonth)
        )
    }

    var editingLineId by remember { mutableStateOf<String?>(null) }
    var payingLineId by remember { mutableStateOf<String?>(null) }
    var showPayAllSheet by remember { mutableStateOf(false) }
    var showUnlockDialog by remember { mutableStateOf(false) }

    // Payslip preview state
    var previewPdfFile by remember { mutableStateOf<File?>(null) }
    var previewTitle by remember { mutableStateOf("") }
    var previewSubtitle by remember { mutableStateOf("") }

    val editingLine: PayrollLineEntity? = remember(editingLineId, runLines) {
        editingLineId?.let { id -> runLines.firstOrNull { it.id == id } }
    }
    val payingLine: PayrollLineEntity? = remember(payingLineId, runLines) {
        payingLineId?.let { id -> runLines.firstOrNull { it.id == id } }
    }

    fun openPayslipPreview(slip: PayslipEntity) {
        val generated = Step6BReportPdfGenerators.generatePayslipPdfFromEntity(
            context = context,
            company = data.activeCompany,
            payslip = slip,
            printSettings = data.pdfPrintSettings
        )
        callbacks.onUpdatePayslipPdfPath(slip.id, generated.file.absolutePath)
        previewTitle = "Payslip — ${slip.employeeName}"
        previewSubtitle = "$monthLabel • ${slip.payslipNumber}"
        previewPdfFile = generated.file
    }

    val isRunLocked = currentRun != null && currentRun.status != Step6BConstants.RUN_DRAFT

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("payroll_tab_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Month Selector Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (selectedMonth == 1) { selectedMonth = 12; selectedYear-- } else selectedMonth--
                            },
                            modifier = Modifier.testTag("payroll_prev_month_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = monthLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = Step6BConstants.workingDaysModeLabel(
                                    currentRun?.workingDaysMode ?: activeSetting.workingDaysMode
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                if (selectedMonth == 12) { selectedMonth = 1; selectedYear++ } else selectedMonth++
                            },
                            modifier = Modifier.testTag("payroll_next_month_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                }
            }

            // 2. Payroll Summary Card + Actions
            item {
                if (currentRun == null) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        accentTint = VioletPrimary,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Payroll not run for $monthLabel",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${activeEmployees.size} active employee(s) ready for calculation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusChip(text = "Pending", color = AmberSale)
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (activeEmployees.isEmpty()) {
                                    onShowMessage("Add at least one active employee first", VanijyaSnackbarType.INFO)
                                } else {
                                    callbacks.onRunDraftPayroll(selectedYear, selectedMonth) { run ->
                                        if (run != null) {
                                            onShowMessage("Draft payroll prepared for ${run.employeeCount} staff", VanijyaSnackbarType.SUCCESS)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_payroll_btn")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Run Payroll")
                        }
                    }
                } else {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        accentTint = StaffColorTokens.colorForPayrollStatus(currentRun.status),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$monthLabel Payroll",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${currentRun.employeeCount} employee(s) • ${currentRun.workingDaysInMonth} working days",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusChip(
                                text = Step6BConstants.runStatusLabel(currentRun.status),
                                color = StaffColorTokens.colorForPayrollStatus(currentRun.status)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // 2x2 Summary Grid (Gross, Deductions, Net, Paid/Pending)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PayrollMetricCell(
                                label = "Gross Pay",
                                paise = currentRun.totalGrossPaise,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                valueColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            PayrollMetricCell(
                                label = "Deductions",
                                paise = currentRun.totalDeductionsPaise,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                valueColor = CoralError,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PayrollMetricCell(
                                label = "Total Net",
                                paise = currentRun.totalNetPaise,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                valueColor = EmeraldPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            PayrollMetricCell(
                                label = "Paid / Pending",
                                paise = currentRun.totalPaidPaise,
                                secondaryLabel = "Pend: ${if (hideAmounts) "₹••••" else Money(currentRun.totalPendingPaise).formatIndian(decimals = decimals)}",
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                valueColor = PurchaseBlue,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = glass.subtleDivider)
                        Spacer(modifier = Modifier.height(12.dp))

                        if (!isRunLocked) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        callbacks.onRunDraftPayroll(selectedYear, selectedMonth) {
                                            onShowMessage("Recalculated from latest attendance", VanijyaSnackbarType.INFO)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("recalculate_payroll_btn")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Recalculate", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = {
                                        callbacks.onApprovePayrollRun(currentRun.id) { approved ->
                                            if (approved != null) {
                                                onShowMessage("Payroll approved & payslips generated", VanijyaSnackbarType.SUCCESS)
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("approve_payroll_btn")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Approve Run", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (currentRun.totalPendingPaise > 0L) {
                                    Button(
                                        onClick = { showPayAllSheet = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("pay_all_payroll_btn")
                                    ) {
                                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Pay All", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { showUnlockDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("unlock_payroll_btn")
                                ) {
                                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Unlock", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            if (runPayslips.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        val zip = Step6BReportPdfGenerators.exportAllPayslipsZip(
                                            context = context,
                                            company = data.activeCompany,
                                            payslips = runPayslips,
                                            year = selectedYear,
                                            month1Based = selectedMonth,
                                            printSettings = data.pdfPrintSettings
                                        )
                                        Step6BReportPdfGenerators.shareZipFile(context, zip, "$monthLabel Payslips")
                                        onShowMessage("Exported ${runPayslips.size} payslips as ZIP", VanijyaSnackbarType.SUCCESS)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("share_all_payslips_zip_btn")
                                ) {
                                    Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share All Payslips (${runPayslips.size} PDFs ZIP)")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Employee Lines List
            if (currentRun != null && runLines.isNotEmpty()) {
                item {
                    Text(
                        text = "Employee Payroll Lines (${runLines.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                items(runLines, key = { it.id }) { line ->
                    val empPhoto = remember(data.employees, line.employeeId) {
                        data.employees.firstOrNull { it.id == line.employeeId }?.photoUri.orEmpty()
                    }
                    val slip = remember(runPayslips, line.id) {
                        runPayslips.firstOrNull { it.payrollLineId == line.id }
                    }
                    val statusLabel = when {
                        line.lineStatus != Step6BConstants.LINE_ACTIVE -> Step6BConstants.lineStatusLabel(line.lineStatus)
                        isRunLocked -> Step6BConstants.paymentStatusLabel(line.paymentStatus)
                        else -> "Draft"
                    }
                    val statusColor = StaffColorTokens.colorForPayrollStatus(
                        if (line.lineStatus != Step6BConstants.LINE_ACTIVE) line.lineStatus
                        else if (isRunLocked) line.paymentStatus else Step6BConstants.RUN_DRAFT
                    )

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingLineId = line.id }
                            .testTag("payroll_line_card_${line.employeeCode}"),
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmployeeAvatar(name = line.employeeName, photoUri = empPhoto, size = 42.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = line.employeeName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${line.department} • ${Step6AConstants.formatDaysX10(line.payableDaysX10)}/${line.workingDays}d${if (line.overtimeMinutes > 0) " • OT ${Step6AConstants.formatOvertimeMinutes(line.overtimeMinutes)}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                AmountText(
                                    amount = Money(line.netPayPaise),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldPrimary,
                                    decimals = decimals,
                                    masked = hideAmounts
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                StatusChip(text = statusLabel, color = statusColor)
                            }
                        }

                        if (isRunLocked && line.lineStatus == Step6BConstants.LINE_ACTIVE) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = glass.subtleDivider)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Paid: ${if (hideAmounts) "₹••••" else Money(line.paidPaise).formatIndian(decimals = decimals)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Pend: ${if (hideAmounts) "₹••••" else Money(line.pendingPaise).formatIndian(decimals = decimals)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (slip != null) {
                                        OutlinedButton(
                                            onClick = { openPayslipPreview(slip) },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .height(36.dp)
                                                .testTag("payslip_btn_${line.employeeCode}")
                                        ) {
                                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Payslip", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    if (line.pendingPaise > 0L) {
                                        Button(
                                            onClick = { payingLineId = line.id },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier
                                                .height(36.dp)
                                                .testTag("mark_paid_btn_${line.employeeCode}")
                                        ) {
                                            Text("Mark Paid", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (currentRun == null && activeEmployees.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.Payments,
                        title = "No active employees yet",
                        description = "Add staff in the Employees tab to run monthly payroll, track salary payouts, and issue branded A4 payslips."
                    )
                }
            }
        }
    }

    // Line Edit / Detail Sheet
    editingLine?.let { line ->
        val slip = runPayslips.firstOrNull { it.payrollLineId == line.id }
        val linePayments = runPayments.filter { it.payrollLineId == line.id }
        PayrollLineEditSheet(
            line = line,
            isRunLocked = isRunLocked,
            setting = activeSetting,
            roundingMode = data.roundingMode,
            paymentsForLine = linePayments,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDismiss = { editingLineId = null },
            onSaveLine = { updated ->
                callbacks.onUpdatePayrollLine(updated) {
                    editingLineId = null
                    onShowMessage("Updated ${updated.employeeName}'s payroll line", VanijyaSnackbarType.SUCCESS)
                }
            },
            onOpenPaySheet = {
                editingLineId = null
                payingLineId = line.id
            },
            onReversePayment = { payId, reason ->
                callbacks.onReverseSalaryPayment(payId, reason) { ok ->
                    if (ok) {
                        onShowMessage("Reversed payment, Cash/Bank entry & Expense", VanijyaSnackbarType.INFO)
                    }
                }
            },
            onViewPayslip = slip?.let { s ->
                {
                    editingLineId = null
                    openPayslipPreview(s)
                }
            }
        )
    }

    // Mark Single Employee Paid Sheet
    payingLine?.let { line ->
        val empMode = data.employees.firstOrNull { it.id == line.employeeId }?.defaultPaymentMode ?: "BANK"
        MarkSalaryPaidSheet(
            title = "Pay ${line.employeeName}",
            subtitle = "$monthLabel salary • Net ${Money(line.netPayPaise).formatIndian()}",
            defaultAmountPaise = line.pendingPaise,
            isBulkRun = false,
            bankAccounts = data.bankAccounts,
            defaultPaymentMode = empMode,
            onDismiss = { payingLineId = null },
            onConfirmPay = { amt, mode, bankId, dateMs, ref, note ->
                callbacks.onRecordSalaryPayment(line.id, amt, mode, bankId, dateMs, ref, note) { paid ->
                    payingLineId = null
                    if (paid != null) {
                        onShowMessage("Paid ${Money(paid.amountPaise).formatIndian()} & posted expense", VanijyaSnackbarType.SUCCESS)
                    }
                }
            }
        )
    }

    // Pay Whole Run Sheet
    if (showPayAllSheet && currentRun != null) {
        MarkSalaryPaidSheet(
            title = "Pay Whole Payroll Run",
            subtitle = "$monthLabel • All pending active staff",
            defaultAmountPaise = currentRun.totalPendingPaise,
            isBulkRun = true,
            bankAccounts = data.bankAccounts,
            defaultPaymentMode = "BANK",
            onDismiss = { showPayAllSheet = false },
            onConfirmPay = { _, mode, bankId, dateMs, ref, note ->
                callbacks.onPayWholePayrollRun(currentRun.id, mode, bankId, dateMs, ref, note) { count ->
                    showPayAllSheet = false
                    onShowMessage("Paid salary for $count employee(s)", VanijyaSnackbarType.SUCCESS)
                }
            }
        )
    }

    // Unlock Run Dialog (mandatory reason -> audit_log)
    if (showUnlockDialog && currentRun != null) {
        UnlockPayrollRunDialog(
            monthLabel = monthLabel,
            onDismiss = { showUnlockDialog = false },
            onConfirmUnlock = { reason ->
                callbacks.onUnlockPayrollRun(currentRun.id, reason) {
                    showUnlockDialog = false
                    onShowMessage("Payroll unlocked & logged to Audit Log", VanijyaSnackbarType.INFO)
                }
            }
        )
    }

    // Zoomable Payslip PDF Preview (mounts into LocalPdfPreviewHost with Zoom, Save, Print, Share)
    previewPdfFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = previewTitle,
            subtitle = previewSubtitle,
            onDismiss = { previewPdfFile = null },
            onShare = { f ->
                VanijyaPdfPrintAndShareHelper.sharePdf(context, f, previewTitle)
            },
            onPrint = { f ->
                VanijyaPdfPrintAndShareHelper.printPdf(context, f, previewTitle)
            },
            onSavedToDownloads = { path ->
                onShowMessage("Saved payslip to $path", VanijyaSnackbarType.SUCCESS)
            }
        )
    }
}

@Composable
private fun PayrollMetricCell(
    label: String,
    paise: Long,
    hideAmounts: Boolean,
    decimals: Int,
    valueColor: androidx.compose.ui.graphics.Color,
    secondaryLabel: String = "",
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AmountText(
            amount = Money(paise),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = valueColor,
            decimals = decimals,
            masked = hideAmounts
        )
        if (secondaryLabel.isNotBlank()) {
            Text(
                text = secondaryLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
