package com.example.feature.staff

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.database.PayrollSettingEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Money
import com.example.core.model.PayrollEngine
import com.example.core.model.PtSlab
import com.example.core.model.Step6BConstants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private data class EditablePtSlabRow(
    val id: String = UUID.randomUUID().toString(),
    val minRupees: String,
    val maxRupees: String,
    val taxRupees: String
)

/**
 * Editable Payroll & Statutory Settings (Settings > Staff > Payroll settings).
 * All statutory rates, wage ceilings, and Professional Tax slabs are stored as editable data
 * with an Effective-From date. Never hardcoded.
 */
@Composable
fun PayrollSettingsEditorSubScreen(
    companyId: String,
    payrollSettings: List<PayrollSettingEntity>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSavePayrollSetting: (PayrollSettingEntity, (PayrollSettingEntity) -> Unit) -> Unit
) {
    BackHandler(enabled = showBackButton, onBack = onBack)

    val glass = LocalVanijyaGlass.current
    val fieldColors = vanijyaTextFieldColors()
    val snackbar = rememberVanijyaSnackbarController()
    val scope = rememberCoroutineScope()
    val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val displayFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val sortedHistory = remember(payrollSettings) {
        payrollSettings
            .filter { it.isActive }
            .sortedWith(compareByDescending<PayrollSettingEntity> { it.effectiveFromMs }.thenByDescending { it.updatedAt })
    }
    val active = remember(sortedHistory, companyId) {
        sortedHistory.firstOrNull() ?: Step6BConstants.buildDefaultPayrollSetting(companyId)
    }

    var effectiveFromInput by rememberSaveable(active.id) {
        mutableStateOf(dateFmt.format(Date(active.effectiveFromMs)))
    }
    var workingDaysMode by rememberSaveable(active.id) { mutableStateOf(active.workingDaysMode) }
    var payHolidays by rememberSaveable(active.id) { mutableStateOf(active.payHolidays) }
    var payWeeklyOffs by rememberSaveable(active.id) { mutableStateOf(active.payWeeklyOffs) }
    var paydayInput by rememberSaveable(active.id) { mutableStateOf(active.paydayOfMonth.toString()) }
    var workHoursInput by rememberSaveable(active.id) { mutableStateOf(active.workHoursPerDay.toString()) }
    var overtimeMultiplierInput by rememberSaveable(active.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", active.overtimeMultiplierBps / 10_000.0))
    }
    var lateDaysRuleInput by rememberSaveable(active.id) { mutableStateOf(active.lateDaysPerHalfDay.toString()) }

    // PF
    var pfEnabled by rememberSaveable(active.id) { mutableStateOf(active.pfEnabled) }
    var pfEmpPct by rememberSaveable(active.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", active.pfEmployeeBps / 100.0))
    }
    var pfEmployerPct by rememberSaveable(active.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", active.pfEmployerBps / 100.0))
    }
    var pfCeilingRupees by rememberSaveable(active.id) {
        mutableStateOf((active.pfWageCeilingPaise / 100L).toString())
    }

    // ESI
    var esiEnabled by rememberSaveable(active.id) { mutableStateOf(active.esiEnabled) }
    var esiEmpPct by rememberSaveable(active.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", active.esiEmployeeBps / 100.0))
    }
    var esiEmployerPct by rememberSaveable(active.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", active.esiEmployerBps / 100.0))
    }
    var esiCeilingRupees by rememberSaveable(active.id) {
        mutableStateOf((active.esiGrossCeilingPaise / 100L).toString())
    }

    // PT Slabs
    var ptEnabled by rememberSaveable(active.id) { mutableStateOf(active.ptEnabled) }
    val ptSlabs = remember(active.id) {
        mutableStateListOf<EditablePtSlabRow>().apply {
            PayrollEngine.parsePtSlabs(active.ptSlabsJson).forEach { slab ->
                val maxLabel = if (slab.maxGrossPaise >= 9_000_000_000L) "" else (slab.maxGrossPaise / 100L).toString()
                add(
                    EditablePtSlabRow(
                        minRupees = (slab.minGrossPaise / 100L).toString(),
                        maxRupees = maxLabel,
                        taxRupees = (slab.taxPaise / 100L).toString()
                    )
                )
            }
        }
    }

    var validationError by remember { mutableStateOf<String?>(null) }

    fun saveSettings() {
        val parsedDateMs = runCatching {
            dateFmt.parse(effectiveFromInput.trim())?.time
        }.getOrNull()
        if (parsedDateMs == null) {
            validationError = "Use Effective-From date format YYYY-MM-DD (e.g. 2026-04-01)"
            return
        }
        val payday = paydayInput.trim().toIntOrNull()?.coerceIn(1, 28)
        if (payday == null) {
            validationError = "Payday of month must be between 1 and 28"
            return
        }
        val workHours = workHoursInput.trim().toIntOrNull()?.coerceIn(1, 24) ?: 8
        val otMult = overtimeMultiplierInput.trim().toDoubleOrNull()?.coerceIn(0.5, 5.0) ?: 1.5
        val lateRule = lateDaysRuleInput.trim().toIntOrNull()?.coerceIn(0, 30) ?: 0

        val pfEmpBps = ((pfEmpPct.trim().toDoubleOrNull() ?: 12.0).coerceIn(0.0, 50.0) * 100.0).roundToInt()
        val pfEmployerBps = ((pfEmployerPct.trim().toDoubleOrNull() ?: 12.0).coerceIn(0.0, 50.0) * 100.0).roundToInt()
        val pfCeilingPaise = ((pfCeilingRupees.trim().toDoubleOrNull() ?: 15000.0).coerceAtLeast(0.0) * 100.0).roundToLong()

        val esiEmpBps = ((esiEmpPct.trim().toDoubleOrNull() ?: 0.75).coerceIn(0.0, 20.0) * 100.0).roundToInt()
        val esiEmployerBps = ((esiEmployerPct.trim().toDoubleOrNull() ?: 3.25).coerceIn(0.0, 20.0) * 100.0).roundToInt()
        val esiCeilingPaise = ((esiCeilingRupees.trim().toDoubleOrNull() ?: 21000.0).coerceAtLeast(0.0) * 100.0).roundToLong()

        val builtSlabs = ptSlabs.map { row ->
            val minP = ((row.minRupees.trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
            val maxRaw = row.maxRupees.trim().toDoubleOrNull()
            val maxP = if (maxRaw == null || maxRaw <= 0.0) 99_999_999_999L else (maxRaw * 100.0).roundToLong()
            val taxP = ((row.taxRupees.trim().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) * 100.0).roundToLong()
            PtSlab(minGrossPaise = minP, maxGrossPaise = maxP, taxPaise = taxP)
        }.sortedBy { it.minGrossPaise }

        validationError = null
        val isNewEffectiveDate = parsedDateMs != active.effectiveFromMs
        val entity = PayrollSettingEntity(
            id = if (isNewEffectiveDate) UUID.randomUUID().toString() else active.id,
            companyId = companyId,
            effectiveFromMs = parsedDateMs,
            workingDaysMode = workingDaysMode,
            payHolidays = payHolidays,
            payWeeklyOffs = payWeeklyOffs,
            workHoursPerDay = workHours,
            overtimeMultiplierBps = (otMult * 10_000.0).roundToInt(),
            lateDaysPerHalfDay = lateRule,
            paydayOfMonth = payday,
            pfEnabled = pfEnabled,
            pfEmployeeBps = pfEmpBps,
            pfEmployerBps = pfEmployerBps,
            pfWageCeilingPaise = pfCeilingPaise,
            esiEnabled = esiEnabled,
            esiEmployeeBps = esiEmpBps,
            esiEmployerBps = esiEmployerBps,
            esiGrossCeilingPaise = esiCeilingPaise,
            ptEnabled = ptEnabled,
            ptSlabsJson = PayrollEngine.serializePtSlabs(builtSlabs),
            notes = Step6BConstants.STATUTORY_DISCLAIMER,
            isActive = true,
            createdAt = if (isNewEffectiveDate) System.currentTimeMillis() else active.createdAt,
            updatedAt = System.currentTimeMillis()
        )
        onSavePayrollSetting(entity) {
            scope.launch {
                snackbar.show(
                    if (isNewEffectiveDate) {
                        "Saved new payroll rule version effective ${displayFmt.format(Date(parsedDateMs))}"
                    } else {
                        "Payroll settings updated"
                    },
                    type = VanijyaSnackbarType.SUCCESS
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_sub_payroll_settings")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("payroll_settings_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Payroll settings",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Working days, overtime & editable statutory rates",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mandatory Statutory Disclaimer Banner
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payroll_settings_disclaimer_card"),
                    cornerRadius = 18.dp,
                    accentTint = AmberSale,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Statutory notice",
                            tint = AmberSale,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Verify rates with a professional",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = AmberSale
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "PF, ESI, wage ceilings, and state Professional Tax slabs are editable data with an Effective-From date. Changing the date saves a new version for future runs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = CoralError
                    )
                }

                // Effective-From & Working Days Mode
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Text(
                        text = "Cycle & Working Days",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = effectiveFromInput,
                        onValueChange = { effectiveFromInput = it; validationError = null },
                        label = { Text("Effective From (YYYY-MM-DD)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payroll_setting_effective_from_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Working days per month",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Step6BConstants.workingDaysModeLabels.forEach { (code, label) ->
                        val selected = workingDaysMode == code
                        Surface(
                            color = if (selected) VioletPrimary.copy(alpha = 0.16f) else glass.pillFill,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (selected) VioletPrimary else glass.borderGradientStart,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { workingDaysMode = code }
                                .testTag("payroll_wd_mode_$code")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = VioletPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = paydayInput,
                            onValueChange = { paydayInput = it.filter(Char::isDigit).take(2) },
                            label = { Text("Payday (1–28)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("payroll_setting_payday_input")
                        )
                        OutlinedTextField(
                            value = workHoursInput,
                            onValueChange = { workHoursInput = it.filter(Char::isDigit).take(2) },
                            label = { Text("Hours / day") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = overtimeMultiplierInput,
                            onValueChange = { overtimeMultiplierInput = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("OT Multiplier", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f).testTag("payroll_setting_ot_mult_input")
                        )
                        OutlinedTextField(
                            value = lateDaysRuleInput,
                            onValueChange = { lateDaysRuleInput = it.filter(Char::isDigit).take(2) },
                            label = { Text("Lates / 0.5d", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingToggleRow("Pay public holidays", payHolidays) { payHolidays = it }
                    SettingToggleRow("Pay weekly-off days", payWeeklyOffs) { payWeeklyOffs = it }
                }

                // Provident Fund (PF)
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    SettingToggleRow("Provident Fund (EPF / PF)", pfEnabled) { pfEnabled = it }
                    if (pfEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = pfEmpPct,
                                onValueChange = { pfEmpPct = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Employee %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f).testTag("payroll_setting_pf_emp_input")
                            )
                            OutlinedTextField(
                                value = pfEmployerPct,
                                onValueChange = { pfEmployerPct = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Employer %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = pfCeilingRupees,
                            onValueChange = { pfCeilingRupees = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("PF Wage Ceiling (Rs / month)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("payroll_setting_pf_ceiling_input")
                        )
                    }
                }

                // ESI
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    SettingToggleRow("Employee State Insurance (ESI)", esiEnabled) { esiEnabled = it }
                    if (esiEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = esiEmpPct,
                                onValueChange = { esiEmpPct = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Employee %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = esiEmployerPct,
                                onValueChange = { esiEmployerPct = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text("Employer %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = fieldColors,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = esiCeilingRupees,
                            onValueChange = { esiCeilingRupees = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text("ESI Gross Eligibility Ceiling (Rs / month)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("payroll_setting_esi_ceiling_input")
                        )
                    }
                }

                // Professional Tax Slabs
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    SettingToggleRow("Professional Tax (State Slabs)", ptEnabled) { ptEnabled = it }
                    if (ptEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ptSlabs.forEachIndexed { idx, row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = row.minRupees,
                                    onValueChange = { v ->
                                        ptSlabs[idx] = row.copy(minRupees = v.filter(Char::isDigit))
                                    },
                                    label = { Text("Min Rs") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = row.maxRupees,
                                    onValueChange = { v ->
                                        ptSlabs[idx] = row.copy(maxRupees = v.filter(Char::isDigit))
                                    },
                                    label = { Text("Max (∞)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = row.taxRupees,
                                    onValueChange = { v ->
                                        ptSlabs[idx] = row.copy(taxRupees = v.filter(Char::isDigit))
                                    },
                                    label = { Text("Tax Rs") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = fieldColors,
                                    modifier = Modifier.weight(0.9f)
                                )
                                IconButton(
                                    onClick = { if (ptSlabs.size > 1) ptSlabs.removeAt(idx) }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete slab",
                                        tint = CoralError
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                ptSlabs.add(EditablePtSlabRow(minRupees = "0", maxRupees = "", taxRupees = "200"))
                            },
                            modifier = Modifier.fillMaxWidth().testTag("payroll_setting_add_pt_slab_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add PT Slab")
                        }
                    }
                }

                // Effective Versions History
                if (sortedHistory.isNotEmpty()) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Saved Effective-From Versions (${sortedHistory.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        sortedHistory.forEachIndexed { i, ver ->
                            if (i > 0) HorizontalDivider(color = glass.subtleDivider, modifier = Modifier.padding(vertical = 6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Effective ${displayFmt.format(Date(ver.effectiveFromMs))}",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${Step6BConstants.workingDaysModeLabel(ver.workingDaysMode)} • PF ${ver.pfEmployeeBps / 100.0}% (cap ${Money(ver.pfWageCeilingPaise).formatIndian(decimals = 0)}) • Payday ${ver.paydayOfMonth}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (i == 0) {
                                    StatusChip(text = "Current", color = EmeraldPrimary)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showBackButton) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                    Button(
                        onClick = { saveSettings() },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("payroll_settings_save_btn")
                    ) {
                        Text("Save Settings")
                    }
                }
            }
        }

        VanijyaSnackbarHost(
            hostState = snackbar.hostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
