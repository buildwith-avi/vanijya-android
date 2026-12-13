package com.example.feature.gst

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.database.CompanyEntity
import com.example.core.database.GstSettingEntity
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.GstConstants
import com.example.core.model.Validators
import com.example.feature.settings.CollapsibleSection
import com.example.feature.settings.SettingsDropdownRow
import com.example.feature.settings.SettingsGroupCard
import com.example.feature.settings.SettingsRowDivider
import com.example.feature.settings.SettingsSubScreenScaffold
import com.example.feature.settings.SettingsSwitchRow
import kotlinx.coroutines.launch

/**
 * Settings > Business > GST details (also reachable directly from GST Hub).
 * Stores all tax thresholds, HSN rules, composition rate, due dates, set-off order,
 * and portal export schema versions as editable data with an effective-from date.
 */
@Composable
fun GstDetailsSubScreen(
    activeCompany: CompanyEntity?,
    gstSettings: List<GstSettingEntity>,
    onSaveSetting: (GstSettingEntity, (GstSettingEntity) -> Unit) -> Unit,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    listState: LazyListState = rememberLazyListState()
) {
    val companyId = activeCompany?.id.orEmpty()
    val current = remember(gstSettings, activeCompany) {
        GstConstants.effectiveSetting(gstSettings, System.currentTimeMillis(), companyId, activeCompany)
    }

    var registrationType by remember(current.id, current.updatedAt) { mutableStateOf(current.registrationType) }
    var gstinText by remember(current.id, current.updatedAt) { mutableStateOf(current.gstin) }
    var stateCode by remember(current.id, current.updatedAt) { mutableStateOf(current.stateCode.ifBlank { activeCompany?.stateCode.orEmpty() }) }
    var stateName by remember(current.id, current.updatedAt) { mutableStateOf(current.stateName.ifBlank { activeCompany?.stateName.orEmpty() }) }
    var stateError by remember(current.id, current.updatedAt) { mutableStateOf<String?>(null) }
    var filingFrequency by remember(current.id, current.updatedAt) { mutableStateOf(current.filingFrequency) }
    var turnoverBracket by remember(current.id, current.updatedAt) { mutableStateOf(current.turnoverBracket) }
    var hsnUpTo5CrText by remember(current.id, current.updatedAt) { mutableStateOf(current.hsnDigitsUpTo5Cr.toString()) }
    var hsnAbove5CrText by remember(current.id, current.updatedAt) { mutableStateOf(current.hsnDigitsAbove5Cr.toString()) }
    var hsnMandatoryB2c by remember(current.id, current.updatedAt) { mutableStateOf(current.hsnMandatoryB2c) }
    var compRateText by remember(current.id, current.updatedAt) {
        mutableStateOf(String.format(java.util.Locale.ENGLISH, "%.2f", current.compositionRateBps / 100.0))
    }
    var b2clRupeesText by remember(current.id, current.updatedAt) {
        mutableStateOf((current.b2clThresholdPaise / 100L).toString())
    }
    var eInvoiceApplicable by remember(current.id, current.updatedAt) { mutableStateOf(current.eInvoiceApplicable) }
    var reverseChargeDefault by remember(current.id, current.updatedAt) { mutableStateOf(current.reverseChargeDefault) }
    var fyStartMonth by remember(current.id, current.updatedAt) { mutableStateOf(current.fyStartMonth) }
    var gstr1MonthlyDueText by remember(current.id, current.updatedAt) { mutableStateOf(current.gstr1MonthlyDueDay.toString()) }
    var gstr1QuarterlyDueText by remember(current.id, current.updatedAt) { mutableStateOf(current.gstr1QuarterlyDueDay.toString()) }
    var gstr3bMonthlyDueText by remember(current.id, current.updatedAt) { mutableStateOf(current.gstr3bMonthlyDueDay.toString()) }
    var gstr3bQuarterlyDueText by remember(current.id, current.updatedAt) { mutableStateOf(current.gstr3bQuarterlyDueDay.toString()) }
    var cmp08DueText by remember(current.id, current.updatedAt) { mutableStateOf(current.cmp08DueDay.toString()) }
    var setOffOrder by remember(current.id, current.updatedAt) { mutableStateOf(current.setOffOrder) }
    var gstr1SchemaVersion by remember(current.id, current.updatedAt) { mutableStateOf(current.gstr1SchemaVersion) }
    var gstr3bSchemaVersion by remember(current.id, current.updatedAt) { mutableStateOf(current.gstr3bSchemaVersion) }
    var ewayThresholdRupeesText by remember(current.id, current.updatedAt) {
        mutableStateOf((current.ewayThresholdPaise / 100L).toString())
    }
    var stateGroup by remember(current.id, current.updatedAt) { mutableStateOf(current.stateGroup) }
    var useIffForQrmp by remember(current.id, current.updatedAt) { mutableStateOf(current.useIffForQrmp) }
    var einvoiceSchemaVersion by remember(current.id, current.updatedAt) { mutableStateOf(current.einvoiceSchemaVersion) }
    var ewaySchemaVersion by remember(current.id, current.updatedAt) { mutableStateOf(current.ewaySchemaVersion) }
    var gstr2bDateWindowText by remember(current.id, current.updatedAt) { mutableStateOf(current.gstr2bDateWindowDays.toString()) }
    var gstr2bAmountTolRupeesText by remember(current.id, current.updatedAt) {
        mutableStateOf((current.gstr2bAmountTolerancePaise / 100L).toString())
    }

    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val cleanGstin = gstinText.trim().uppercase()
    val gstinValidation = remember(cleanGstin) {
        if (cleanGstin.isEmpty()) Validators.ValidationResult.Valid
        else Validators.validateGstin(cleanGstin, verifyChecksumStrictly = true)
    }
    val detectedState = remember(cleanGstin) { Validators.extractStateFromGstin(cleanGstin) }
    val detectedPan = remember(cleanGstin) { Validators.extractPanFromGstin(cleanGstin) }

    val hasUnsavedChanges = registrationType != current.registrationType ||
        cleanGstin != current.gstin ||
        stateCode != current.stateCode ||
        stateName != current.stateName ||
        filingFrequency != current.filingFrequency ||
        turnoverBracket != current.turnoverBracket ||
        hsnUpTo5CrText != current.hsnDigitsUpTo5Cr.toString() ||
        hsnAbove5CrText != current.hsnDigitsAbove5Cr.toString() ||
        hsnMandatoryB2c != current.hsnMandatoryB2c ||
        b2clRupeesText != (current.b2clThresholdPaise / 100L).toString() ||
        ewayThresholdRupeesText != (current.ewayThresholdPaise / 100L).toString() ||
        stateGroup != current.stateGroup ||
        useIffForQrmp != current.useIffForQrmp ||
        eInvoiceApplicable != current.eInvoiceApplicable ||
        reverseChargeDefault != current.reverseChargeDefault ||
        fyStartMonth != current.fyStartMonth ||
        setOffOrder != current.setOffOrder ||
        gstr1SchemaVersion != current.gstr1SchemaVersion ||
        gstr3bSchemaVersion != current.gstr3bSchemaVersion ||
        einvoiceSchemaVersion != current.einvoiceSchemaVersion ||
        ewaySchemaVersion != current.ewaySchemaVersion ||
        gstr2bDateWindowText != current.gstr2bDateWindowDays.toString() ||
        gstr2bAmountTolRupeesText != (current.gstr2bAmountTolerancePaise / 100L).toString() ||
        gstr1MonthlyDueText != current.gstr1MonthlyDueDay.toString() ||
        gstr3bMonthlyDueText != current.gstr3bMonthlyDueDay.toString() ||
        cmp08DueText != current.cmp08DueDay.toString()

    val monthOptions = listOf(
        4 to "April (Indian FY)",
        1 to "January (Calendar)",
        7 to "July",
        10 to "October"
    )

    SettingsSubScreenScaffold(
        title = "GST details",
        subtitle = "Effective from ${gstFormatDate(current.effectiveFromMs)}",
        showBackButton = showBackButton,
        onBack = onBack,
        hasUnsavedChanges = hasUnsavedChanges,
        onSave = {
            if (registrationType != GstConstants.REG_UNREGISTERED && cleanGstin.isNotEmpty() && gstinValidation is Validators.ValidationResult.Invalid) {
                scope.launch { snackbarHostState.showSnackbar(gstinValidation.reason) }
                return@SettingsSubScreenScaffold
            }
            if (registrationType != GstConstants.REG_UNREGISTERED && stateCode.isBlank()) {
                stateError = "Select your state"
                scope.launch { snackbarHostState.showSnackbar("Select your state to save GST details") }
                return@SettingsSubScreenScaffold
            }
            if (registrationType != GstConstants.REG_UNREGISTERED && Validators.hasGstinStateMismatch(cleanGstin, stateCode)) {
                stateError = "State does not match GSTIN"
                scope.launch { snackbarHostState.showSnackbar("State does not match GSTIN") }
                return@SettingsSubScreenScaffold
            }
            stateError = null
            val parsedCompBps = ((compRateText.toDoubleOrNull() ?: (current.compositionRateBps / 100.0)) * 100.0).toInt().coerceIn(0, 2800)
            val parsedB2clPaise = (b2clRupeesText.toLongOrNull() ?: (current.b2clThresholdPaise / 100L)).coerceAtLeast(0L) * 100L
            val parsedEwayPaise = (ewayThresholdRupeesText.toLongOrNull() ?: (current.ewayThresholdPaise / 100L)).coerceAtLeast(0L) * 100L
            val parsed2bDays = (gstr2bDateWindowText.toIntOrNull() ?: current.gstr2bDateWindowDays).coerceIn(0, 30)
            val parsed2bTolPaise = (gstr2bAmountTolRupeesText.toLongOrNull() ?: (current.gstr2bAmountTolerancePaise / 100L)).coerceAtLeast(0L) * 100L
            val updated = current.copy(
                registrationType = registrationType,
                gstin = cleanGstin,
                stateCode = stateCode,
                stateName = stateName.ifBlank { Validators.stateNameForCode(stateCode) },
                pan = detectedPan ?: current.pan,
                filingFrequency = filingFrequency,
                turnoverBracket = turnoverBracket,
                hsnDigitsUpTo5Cr = (hsnUpTo5CrText.toIntOrNull() ?: 4).coerceIn(4, 8),
                hsnDigitsAbove5Cr = (hsnAbove5CrText.toIntOrNull() ?: 6).coerceIn(4, 8),
                hsnMandatoryB2c = hsnMandatoryB2c,
                compositionRateBps = parsedCompBps,
                b2clThresholdPaise = parsedB2clPaise,
                ewayThresholdPaise = parsedEwayPaise,
                stateGroup = stateGroup,
                useIffForQrmp = useIffForQrmp,
                eInvoiceApplicable = eInvoiceApplicable,
                reverseChargeDefault = reverseChargeDefault,
                fyStartMonth = fyStartMonth,
                gstr1MonthlyDueDay = (gstr1MonthlyDueText.toIntOrNull() ?: 11).coerceIn(1, 28),
                gstr1QuarterlyDueDay = (gstr1QuarterlyDueText.toIntOrNull() ?: 13).coerceIn(1, 28),
                gstr3bMonthlyDueDay = (gstr3bMonthlyDueText.toIntOrNull() ?: 20).coerceIn(1, 28),
                gstr3bQuarterlyDueDay = (gstr3bQuarterlyDueText.toIntOrNull() ?: 22).coerceIn(1, 28),
                cmp08DueDay = (cmp08DueText.toIntOrNull() ?: 18).coerceIn(1, 28),
                setOffOrder = setOffOrder,
                gstr1SchemaVersion = gstr1SchemaVersion.trim().ifBlank { "GSTR1-v3.2" },
                gstr3bSchemaVersion = gstr3bSchemaVersion.trim().ifBlank { "GSTR3B-v1.1" },
                einvoiceSchemaVersion = einvoiceSchemaVersion.trim().ifBlank { "1.1" },
                ewaySchemaVersion = ewaySchemaVersion.trim().ifBlank { "1.0.0421" },
                gstr2bDateWindowDays = parsed2bDays,
                gstr2bAmountTolerancePaise = parsed2bTolPaise,
                notes = GstConstants.DISCLAIMER_VERIFY_RULES,
                isActive = true
            )
            onSaveSetting(updated) {
                scope.launch { snackbarHostState.showSnackbar("GST details saved") }
            }
        },
        onCancel = onBack,
        listState = listState,
        snackbarHostState = snackbarHostState,
        screenTestTag = "gst_details_screen"
    ) {
        item {
            GstDisclaimerBanner(text = "${GstConstants.DISCLAIMER_VERIFY_RULES}. All rates, thresholds, due dates & schema versions are editable below.")
        }

        // Registration & GSTIN
        item {
            SettingsGroupCard(sectionTitle = "Registration & GSTIN") {
                SettingsDropdownRow(
                    title = "Registration type",
                    currentValueLabel = GstConstants.registrationLabel(registrationType),
                    options = listOf(
                        GstConstants.REG_REGULAR to "Regular",
                        GstConstants.REG_COMPOSITION to "Composition (CMP-08)",
                        GstConstants.REG_UNREGISTERED to "Unregistered / Non-GST"
                    ),
                    selectedValue = registrationType,
                    onSelect = { registrationType = it },
                    icon = Icons.Default.Badge,
                    testTag = "gst_reg_type_dropdown"
                )
                SettingsRowDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = gstinText,
                        onValueChange = { raw ->
                            val upper = raw.uppercase().take(15)
                            gstinText = upper
                            if (upper.length == 15 && Validators.validateGstin(upper, verifyChecksumStrictly = false) is Validators.ValidationResult.Valid) {
                                Validators.extractStateFromGstin(upper)?.let { st ->
                                    stateCode = st.code
                                    stateName = st.name
                                    stateError = null
                                }
                            }
                        },
                        label = { Text("GSTIN (15 characters)") },
                        placeholder = { Text("Enter 15-character GSTIN") },
                        singleLine = true,
                        isError = cleanGstin.isNotEmpty() && gstinValidation is Validators.ValidationResult.Invalid,
                        supportingText = {
                            when {
                                cleanGstin.isEmpty() -> Text("Offline format + Mod-36 checksum validation")
                                gstinValidation is Validators.ValidationResult.Invalid -> Text(gstinValidation.reason)
                                else -> Text("Valid GSTIN • State: ${detectedState?.name.orEmpty()} (${detectedState?.code.orEmpty()}) • PAN: ${detectedPan.orEmpty()}")
                            }
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gst_gstin_input")
                    )
                    com.example.core.designsystem.StatePickerField(
                        stateCode = stateCode,
                        stateName = stateName,
                        onStateSelected = { code, name ->
                            stateCode = code
                            stateName = name
                            stateError = null
                        },
                        label = "State / Place of Supply",
                        placeholder = "Select state",
                        errorText = stateError,
                        gstinForMismatchCheck = cleanGstin,
                        includeOtherTerritory = true,
                        testTagPrefix = "gst_details_state"
                    )
                    if (detectedState != null || detectedPan != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            detectedState?.let {
                                StatusChip(text = "${it.code} ${it.name}", color = MaterialTheme.colorScheme.primary)
                            }
                            detectedPan?.let {
                                StatusChip(text = "PAN $it", color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                }
                SettingsRowDivider()
                SettingsDropdownRow(
                    title = "Filing frequency",
                    currentValueLabel = GstConstants.frequencyLabel(filingFrequency),
                    options = listOf(
                        GstConstants.FREQ_MONTHLY to "Monthly (GSTR-1 & 3B)",
                        GstConstants.FREQ_QUARTERLY_QRMP to "Quarterly (QRMP)"
                    ),
                    selectedValue = filingFrequency,
                    onSelect = { filingFrequency = it },
                    icon = Icons.Default.CalendarMonth,
                    testTag = "gst_filing_freq_dropdown"
                )
                SettingsRowDivider()
                SettingsDropdownRow(
                    title = "Financial year start month",
                    currentValueLabel = monthOptions.firstOrNull { it.first == fyStartMonth }?.second ?: "April",
                    options = monthOptions,
                    selectedValue = fyStartMonth,
                    onSelect = { fyStartMonth = it },
                    icon = Icons.Default.CalendarMonth,
                    testTag = "gst_fy_start_dropdown"
                )
                SettingsRowDivider()
                SettingsDropdownRow(
                    title = "QRMP state group (GSTR-3B due day)",
                    currentValueLabel = if (stateGroup == "GROUP_2") "Group 2 (24th of next month)" else "Group 1 (22nd of next month)",
                    options = listOf(
                        "GROUP_1" to "Group 1 (22nd — MH, KA, TN, GJ, etc.)",
                        "GROUP_2" to "Group 2 (24th — DL, UP, WB, RJ, etc.)"
                    ),
                    selectedValue = stateGroup,
                    onSelect = { stateGroup = it },
                    icon = Icons.Default.CalendarMonth,
                    testTag = "gst_state_group_dropdown"
                )
                if (filingFrequency == GstConstants.FREQ_QUARTERLY_QRMP) {
                    SettingsRowDivider()
                    SettingsSwitchRow(
                        title = "Use IFF for QRMP (M1 & M2)",
                        helperText = "Show optional monthly Invoice Furnishing Facility due dates on calendar",
                        checked = useIffForQrmp,
                        onCheckedChange = { useIffForQrmp = it },
                        testTag = "gst_use_iff_switch"
                    )
                }
            }
        }

        // HSN, Thresholds & Switches
        item {
            SettingsGroupCard(sectionTitle = "HSN, Thresholds & Defaults") {
                SettingsDropdownRow(
                    title = "Annual turnover bracket (HSN digits)",
                    currentValueLabel = if (turnoverBracket == GstConstants.TURNOVER_ABOVE_5CR) {
                        "Above ₹5 Cr (${hsnAbove5CrText}-digit HSN)"
                    } else {
                        "Up to ₹5 Cr (${hsnUpTo5CrText}-digit HSN)"
                    },
                    options = listOf(
                        GstConstants.TURNOVER_UP_TO_5CR to "Up to ₹5 Cr (4-digit HSN)",
                        GstConstants.TURNOVER_ABOVE_5CR to "Above ₹5 Cr (6-digit HSN)"
                    ),
                    selectedValue = turnoverBracket,
                    onSelect = { turnoverBracket = it },
                    icon = Icons.Default.Rule,
                    testTag = "gst_turnover_bracket_dropdown"
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "HSN mandatory for B2C",
                    helperText = "When off, missing B2C HSN shows as Warning instead of Error",
                    checked = hsnMandatoryB2c,
                    onCheckedChange = { hsnMandatoryB2c = it },
                    testTag = "gst_hsn_b2c_switch"
                )
                SettingsRowDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = b2clRupeesText,
                            onValueChange = { b2clRupeesText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("B2CL Threshold (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gst_b2cl_threshold_input")
                        )
                        OutlinedTextField(
                            value = compRateText,
                            onValueChange = { compRateText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                            label = { Text("Composition (%)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gst_comp_rate_input")
                        )
                    }
                    OutlinedTextField(
                        value = ewayThresholdRupeesText,
                        onValueChange = { ewayThresholdRupeesText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("E-Way Bill Threshold (₹)") },
                        supportingText = { Text("Warning chip shown on invoices & challans exceeding this value") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gst_eway_threshold_input")
                    )
                }
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "E-Invoice applicable",
                    helperText = "Enable IRN / e-invoice readiness checks on B2B invoices",
                    checked = eInvoiceApplicable,
                    onCheckedChange = { eInvoiceApplicable = it },
                    icon = Icons.Default.ReceiptLong,
                    testTag = "gst_einvoice_switch"
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Reverse charge default",
                    helperText = "Pre-select Reverse Charge (RCM) on eligible inward supplies",
                    checked = reverseChargeDefault,
                    onCheckedChange = { reverseChargeDefault = it },
                    icon = Icons.Default.Percent,
                    testTag = "gst_rcm_default_switch"
                )
            }
        }

        // Editable Due Dates, Set-off Order & Schema Versions
        item {
            CollapsibleSection(
                sectionKey = "gst_rules_advanced",
                title = "Due dates, set-off order & schema",
                subtitle = "Editable GST parameters (effective ${gstFormatDate(current.effectiveFromMs)})",
                defaultExpanded = false,
                expandedStateMap = expandedMap,
                testTag = "gst_advanced_rules_section"
            ) {
                SettingsDropdownRow(
                    title = "IGST excess set-off priority",
                    currentValueLabel = if (setOffOrder == GstConstants.SETOFF_IGST_SGST_CGST) {
                        "IGST → IGST, then SGST, then CGST"
                    } else {
                        "IGST → IGST, then CGST, then SGST"
                    },
                    options = listOf(
                        GstConstants.SETOFF_IGST_CGST_SGST to "IGST → IGST, then CGST, then SGST",
                        GstConstants.SETOFF_IGST_SGST_CGST to "IGST → IGST, then SGST, then CGST"
                    ),
                    selectedValue = setOffOrder,
                    onSelect = { setOffOrder = it },
                    icon = Icons.Default.Tune,
                    testTag = "gst_setoff_order_dropdown"
                )
                SettingsRowDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "HSN Digit Rules (Editable)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = hsnUpTo5CrText,
                            onValueChange = { hsnUpTo5CrText = it.filter { ch -> ch.isDigit() }.take(1) },
                            label = { Text("≤ ₹5Cr Digits") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = hsnAbove5CrText,
                            onValueChange = { hsnAbove5CrText = it.filter { ch -> ch.isDigit() }.take(1) },
                            label = { Text("> ₹5Cr Digits") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Due Days of Next Month (Editable)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = gstr1MonthlyDueText,
                            onValueChange = { gstr1MonthlyDueText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("GSTR-1 (M)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstr3bMonthlyDueText,
                            onValueChange = { gstr3bMonthlyDueText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("GSTR-3B (M)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cmp08DueText,
                            onValueChange = { cmp08DueText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("CMP-08") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = gstr1QuarterlyDueText,
                            onValueChange = { gstr1QuarterlyDueText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("GSTR-1 (Q)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstr3bQuarterlyDueText,
                            onValueChange = { gstr3bQuarterlyDueText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("GSTR-3B (Q)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Offline Portal JSON Schema Versions",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = gstr1SchemaVersion,
                            onValueChange = { gstr1SchemaVersion = it },
                            label = { Text("GSTR-1 Schema") },
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstr3bSchemaVersion,
                            onValueChange = { gstr3bSchemaVersion = it },
                            label = { Text("GSTR-3B Schema") },
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = einvoiceSchemaVersion,
                            onValueChange = { einvoiceSchemaVersion = it },
                            label = { Text("E-Invoice Schema") },
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ewaySchemaVersion,
                            onValueChange = { ewaySchemaVersion = it },
                            label = { Text("E-Way Schema") },
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "GSTR-2B Reconciliation Matching Tolerance (Editable)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = gstr2bDateWindowText,
                            onValueChange = { gstr2bDateWindowText = it.filter { ch -> ch.isDigit() }.take(2) },
                            label = { Text("Date Window (days)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = gstr2bAmountTolRupeesText,
                            onValueChange = { gstr2bAmountTolRupeesText = it.filter { ch -> ch.isDigit() }.take(4) },
                            label = { Text("Amount Tol. (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
