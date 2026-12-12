package com.example.feature.staff

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.database.BankAccountEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollPaymentEntity
import com.example.core.database.PayrollSettingEntity
import com.example.core.database.RoundingModeOption
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassCardFlat
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.model.Money
import com.example.core.model.PayrollEngine
import com.example.core.model.PayrollLineOverrideInput
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private fun parseRupeesToPaise(raw: String): Long {
    val clean = raw.trim().replace(",", "")
    val d = clean.toDoubleOrNull() ?: return 0L
    return (d * 100.0).roundToLong().coerceAtLeast(0L)
}

private fun paiseToEditString(paise: Long): String {
    if (paise == 0L) return ""
    return if (paise % 100L == 0L) "${paise / 100L}" else "%.2f".format(Locale.US, paise / 100.0)
}

/**
 * Editable line bottom sheet for a DRAFT payroll line (also renders read-only breakdown
 * + payment history when the run is locked/approved).
 * Recomputes live net pay strictly via [PayrollEngine.recalculateEditedLine] — zero calculation in UI.
 */
@Composable
fun PayrollLineEditSheet(
    line: PayrollLineEntity,
    isRunLocked: Boolean,
    setting: PayrollSettingEntity,
    roundingMode: RoundingModeOption,
    paymentsForLine: List<PayrollPaymentEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onDismiss: () -> Unit,
    onSaveLine: (PayrollLineEntity) -> Unit,
    onOpenPaySheet: () -> Unit,
    onReversePayment: (paymentId: String, reason: String) -> Unit,
    onViewPayslip: (() -> Unit)?
) {
    val glass = LocalVanijyaGlass.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    var lineStatus by remember(line.id) { mutableStateOf(line.lineStatus) }
    var daysOrUnitsStr by remember(line.id) {
        val raw = if (line.salaryType == Step6AConstants.SALARY_MONTHLY) line.payableDaysX10 else line.unitsWorkedX10
        mutableStateOf("%.1f".format(Locale.US, raw / 10.0).removeSuffix(".0"))
    }
    var otHoursStr by remember(line.id) {
        mutableStateOf(if (line.overtimeMinutes == 0) "" else "%.1f".format(Locale.US, line.overtimeMinutes / 60.0).removeSuffix(".0"))
    }
    var bonusStr by remember(line.id) { mutableStateOf(paiseToEditString(line.bonusPaise)) }
    var incentiveStr by remember(line.id) { mutableStateOf(paiseToEditString(line.incentivePaise)) }
    var arrearsStr by remember(line.id) { mutableStateOf(paiseToEditString(line.arrearsPaise)) }
    var otherDedStr by remember(line.id) { mutableStateOf(paiseToEditString(line.otherDeductionsPaise)) }
    var tdsStr by remember(line.id) { mutableStateOf(paiseToEditString(line.tdsPaise)) }
    var advanceRecStr by remember(line.id) { mutableStateOf(paiseToEditString(line.advanceRecoveryPaise)) }
    var noteStr by remember(line.id) { mutableStateOf(line.note) }

    var reversingPayment by remember { mutableStateOf<PayrollPaymentEntity?>(null) }

    val previewLine = remember(
        line,
        lineStatus,
        daysOrUnitsStr,
        otHoursStr,
        bonusStr,
        incentiveStr,
        arrearsStr,
        otherDedStr,
        tdsStr,
        advanceRecStr,
        noteStr,
        setting,
        roundingMode
    ) {
        if (isRunLocked) {
            line
        } else {
            val unitsX10 = ((daysOrUnitsStr.toDoubleOrNull() ?: (line.payableDaysX10 / 10.0)) * 10.0)
                .roundToInt().coerceAtLeast(0)
            val otMin = ((otHoursStr.toDoubleOrNull() ?: 0.0) * 60.0).roundToInt().coerceAtLeast(0)
            PayrollEngine.recalculateEditedLine(
                original = line,
                override = PayrollLineOverrideInput(
                    payableDaysX10 = if (line.salaryType == Step6AConstants.SALARY_MONTHLY) unitsX10 else null,
                    unitsWorkedX10 = if (line.salaryType != Step6AConstants.SALARY_MONTHLY) unitsX10 else null,
                    overtimeMinutes = otMin,
                    bonusPaise = parseRupeesToPaise(bonusStr),
                    incentivePaise = parseRupeesToPaise(incentiveStr),
                    arrearsPaise = parseRupeesToPaise(arrearsStr),
                    tdsOverridePaise = parseRupeesToPaise(tdsStr),
                    otherDeductionsOverridePaise = parseRupeesToPaise(otherDedStr),
                    advanceRecoveryOverridePaise = parseRupeesToPaise(advanceRecStr),
                    lineStatus = lineStatus,
                    note = noteStr
                ),
                setting = setting,
                roundingMode = roundingMode
            )
        }
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = line.employeeName,
        subtitle = "${line.employeeCode} • ${line.role.ifBlank { line.department }} • ${Step6AConstants.salaryTypeLabel(line.salaryType)}",
        bottomBar = {
            if (!isRunLocked) {
                Button(
                    onClick = { onSaveLine(previewLine) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("payroll_line_save_btn")
                ) {
                    Text("Save Changes")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onViewPayslip != null) {
                        OutlinedButton(
                            onClick = onViewPayslip,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("payroll_line_view_payslip_btn")
                        ) {
                            Text("Payslip PDF")
                        }
                    }
                    if (line.lineStatus == Step6BConstants.LINE_ACTIVE && line.pendingPaise > 0L) {
                        Button(
                            onClick = onOpenPaySheet,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("payroll_line_mark_paid_btn")
                        ) {
                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mark Paid")
                        }
                    }
                }
            }
        }
    ) {
        // Live Net Pay Preview Card
        GlassCardFlat(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            accentTint = EmeraldPrimary,
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isRunLocked) "Approved Net Pay" else "Live Net Pay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AmountText(
                        amount = Money(previewLine.netPayPaise),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldPrimary,
                        decimals = decimals,
                        masked = hideAmounts
                    )
                }
                StatusChip(
                    text = if (previewLine.lineStatus != Step6BConstants.LINE_ACTIVE) {
                        Step6BConstants.lineStatusLabel(previewLine.lineStatus)
                    } else if (isRunLocked) {
                        Step6BConstants.paymentStatusLabel(previewLine.paymentStatus)
                    } else {
                        "Draft"
                    },
                    color = StaffColorTokens.colorForPayrollStatus(
                        if (previewLine.lineStatus != Step6BConstants.LINE_ACTIVE) previewLine.lineStatus
                        else if (isRunLocked) previewLine.paymentStatus else Step6BConstants.RUN_DRAFT
                    )
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Gross: ${if (hideAmounts) "₹••••" else Money(previewLine.grossEarningsPaise).formatIndian(decimals = decimals)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Deductions: ${if (hideAmounts) "₹••••" else Money(previewLine.totalDeductionsPaise).formatIndian(decimals = decimals)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CoralError
                )
            }
            if (isRunLocked) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Paid: ${if (hideAmounts) "₹••••" else Money(previewLine.paidPaise).formatIndian(decimals = decimals)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = EmeraldPrimary
                    )
                    Text(
                        text = "Pending: ${if (hideAmounts) "₹••••" else Money(previewLine.pendingPaise).formatIndian(decimals = decimals)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (previewLine.pendingPaise > 0L) AmberSale else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!isRunLocked) {
            // Line status chips: Active / On hold / Skipped
            Text("Line Status", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Step6BConstants.LINE_ACTIVE to "Active",
                    Step6BConstants.LINE_ON_HOLD to "On hold",
                    Step6BConstants.LINE_SKIPPED to "Skipped"
                ).forEach { (code, label) ->
                    FilterChip(
                        selected = lineStatus == code,
                        onClick = { lineStatus = code },
                        label = { Text(label) },
                        colors = vanijyaFilterChipColors(),
                        modifier = Modifier.testTag("payroll_line_status_$code")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = daysOrUnitsStr,
                    onValueChange = { daysOrUnitsStr = it },
                    label = {
                        Text(
                            if (line.salaryType == Step6AConstants.SALARY_MONTHLY) "Payable Days" else "Units Worked"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("payroll_line_days_input")
                )
                OutlinedTextField(
                    value = otHoursStr,
                    onValueChange = { otHoursStr = it },
                    label = { Text("Overtime (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("payroll_line_ot_input")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = bonusStr,
                    onValueChange = { bonusStr = it },
                    label = { Text("Bonus (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("payroll_line_bonus_input")
                )
                OutlinedTextField(
                    value = incentiveStr,
                    onValueChange = { incentiveStr = it },
                    label = { Text("Incentive (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = arrearsStr,
                    onValueChange = { arrearsStr = it },
                    label = { Text("Arrears (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = advanceRecStr,
                    onValueChange = { advanceRecStr = it },
                    label = { Text("Advance Recovery (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("payroll_line_advance_input")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = tdsStr,
                    onValueChange = { tdsStr = it },
                    label = { Text("TDS (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = otherDedStr,
                    onValueChange = { otherDedStr = it },
                    label = { Text("Other Deduction (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedTextField(
                value = noteStr,
                onValueChange = { noteStr = it },
                label = { Text("Note") },
                singleLine = false,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Breakdown summary
        val earnings = remember(previewLine.earningsBreakdownJson) {
            PayrollEngine.parseBreakdownJson(previewLine.earningsBreakdownJson)
        }
        val deductions = remember(previewLine.deductionsBreakdownJson) {
            PayrollEngine.parseBreakdownJson(previewLine.deductionsBreakdownJson)
        }
        GlassCardFlat(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(12.dp)
        ) {
            Text("Earnings", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            earnings.forEach { (k, v) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (hideAmounts) "₹••••" else Money(v).formatIndian(decimals = decimals),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                    )
                }
            }
            if (deductions.isNotEmpty()) {
                HorizontalDivider(color = glass.subtleDivider, modifier = Modifier.padding(vertical = 8.dp))
                Text("Deductions", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = CoralError)
                Spacer(modifier = Modifier.height(4.dp))
                deductions.forEach { (k, v) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(k, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (hideAmounts) "₹••••" else "-${Money(v).formatIndian(decimals = decimals)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = CoralError
                        )
                    }
                }
            }
        }

        // Recorded Salary Payments & Reversal
        if (paymentsForLine.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text("Salary Payments", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
            Spacer(modifier = Modifier.height(6.dp))
            paymentsForLine.forEach { pay ->
                GlassCardFlat(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${pay.paymentMode}${if (pay.bankAccountName.isNotBlank()) " • ${pay.bankAccountName}" else ""}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                text = "${dateFmt.format(Date(pay.paymentDateMs))}${if (pay.referenceNo.isNotBlank()) " • Ref ${pay.referenceNo}" else ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (hideAmounts) "₹••••" else Money(pay.amountPaise).formatIndian(decimals = decimals),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (pay.isReversed) CoralError else EmeraldPrimary
                            )
                            if (pay.isReversed) {
                                StatusChip(text = "Reversed", color = CoralError)
                            } else {
                                TextButton(
                                    onClick = { reversingPayment = pay },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("reverse_salary_payment_btn_${pay.id}")
                                ) {
                                    Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(14.dp), tint = CoralError)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reverse", color = CoralError, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reversingPayment?.let { pay ->
        var reason by remember(pay.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reversingPayment = null },
            title = { Text("Reverse salary payment?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Reversing ${Money(pay.amountPaise).formatIndian()} will also reverse the linked Cash/Bank entry and Salaries & Wages expense.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val r = reason.ifBlank { "Payment reversed" }
                        reversingPayment = null
                        onReversePayment(pay.id, r)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralError)
                ) { Text("Reverse Payment") }
            },
            dismissButton = {
                TextButton(onClick = { reversingPayment = null }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Mark Paid sheet for either a single employee line (supports partial payments)
 * OR the entire payroll run (`isBulkRun = true`).
 */
@Composable
fun MarkSalaryPaidSheet(
    title: String,
    subtitle: String,
    defaultAmountPaise: Long,
    isBulkRun: Boolean,
    bankAccounts: List<BankAccountEntity>,
    defaultPaymentMode: String = "BANK",
    onDismiss: () -> Unit,
    onConfirmPay: (
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String
    ) -> Unit
) {
    val activeBanks = remember(bankAccounts) { bankAccounts.filter { !it.isDeleted && it.isActive } }
    var amountStr by remember(defaultAmountPaise) { mutableStateOf(paiseToEditString(defaultAmountPaise)) }
    var mode by remember(defaultPaymentMode) {
        mutableStateOf(
            if (defaultPaymentMode.equals("CASH", ignoreCase = true) || activeBanks.isEmpty()) "CASH"
            else defaultPaymentMode.uppercase(Locale.US)
        )
    }
    var selectedBankId by remember(activeBanks) {
        mutableStateOf(activeBanks.firstOrNull { it.isDefault }?.id ?: activeBanks.firstOrNull()?.id.orEmpty())
    }
    var referenceNo by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val amountPaise = if (isBulkRun) defaultAmountPaise else parseRupeesToPaise(amountStr)
    val canConfirm = amountPaise > 0L && (isBulkRun || amountPaise <= defaultAmountPaise)

    GlassSheet(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle,
        bottomBar = {
            Button(
                onClick = {
                    onConfirmPay(
                        amountPaise,
                        mode,
                        if (mode == "CASH") "" else selectedBankId,
                        System.currentTimeMillis(),
                        referenceNo.trim(),
                        note.trim()
                    )
                },
                enabled = canConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_mark_salary_paid_btn")
            ) {
                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pay ${Money(amountPaise).formatIndian()}")
            }
        }
    ) {
        if (!isBulkRun) {
            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = { Text("Amount to Pay (₹)") },
                supportingText = {
                    Text("Pending: ${Money(defaultAmountPaise).formatIndian()} (partial payments allowed)")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("salary_pay_amount_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            GlassCardFlat(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                accentTint = EmeraldPrimary,
                contentPadding = PaddingValues(12.dp)
            ) {
                Text(
                    text = "Total Pending Payout: ${Money(defaultAmountPaise).formatIndian()}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldPrimary
                )
                Text(
                    text = "Posts salary payment, Cash/Bank entry, and Salaries & Wages expense in one transaction.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text("Payment Mode", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
        Spacer(modifier = Modifier.height(6.dp))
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
                    colors = vanijyaFilterChipColors(),
                    modifier = Modifier.testTag("salary_pay_mode_$m")
                )
            }
        }

        if (mode != "CASH") {
            Spacer(modifier = Modifier.height(10.dp))
            Text("Bank Account", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
            Spacer(modifier = Modifier.height(6.dp))
            if (activeBanks.isEmpty()) {
                Text(
                    text = "No bank account configured — entry will post to Cash Book.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberSale
                )
            } else {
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

        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = referenceNo,
            onValueChange = { referenceNo = it },
            label = { Text("Reference / UTR / Cheque No.") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Unlock payroll run confirmation dialog requiring a mandatory reason written to audit_log.
 */
@Composable
fun UnlockPayrollRunDialog(
    monthLabel: String,
    onDismiss: () -> Unit,
    onConfirmUnlock: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.LockOpen, contentDescription = null, tint = AmberSale) },
        title = { Text("Unlock $monthLabel payroll?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Unlocking moves this run back to Draft for edits and logs your reason in the Audit Log.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason for unlocking *") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unlock_payroll_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmUnlock(reason.trim()) },
                enabled = reason.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = AmberSale),
                modifier = Modifier.testTag("confirm_unlock_payroll_btn")
            ) { Text("Unlock") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
