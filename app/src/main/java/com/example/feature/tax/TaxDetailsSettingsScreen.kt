package com.example.feature.tax

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.database.AssetBlockEntity
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.TaxInstalmentDateEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TaxSlabEntity
import com.example.core.database.TdsSectionEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.Money
import com.example.core.model.PanValidator
import com.example.core.model.Step7B2Constants
import com.example.core.model.TaxLawVersionResolver
import com.example.feature.settings.CollapsibleSection

/**
 * Tax Details Settings Screen (`Settings > Business > Tax details` and from Tax Hub).
 * Stores PAN, constitution, regime, nature of business, presumptive & depreciation toggles,
 * AND editable statutory tables (1961 vs 2025 section map, asset blocks, TDS sections, slabs,
 * and advance-tax instalment dates). Every rule is editable data, never hardcoded.
 */
@Composable
fun TaxDetailsSettingsScreen(
    props: Step7B2SettingsProps,
    initialFyCode: String = "",
    onBack: () -> Unit,
    externalSnackbar: VanijyaSnackbarController? = null
) {
    BackHandler(onBack = onBack)
    val snackbar = externalSnackbar ?: rememberVanijyaSnackbarController()
    val companyId = props.activeCompany?.id.orEmpty().ifBlank { "default" }
    val fyList = remember(props.fyStartMonth) {
        val yrs = FinancialYearRangeHelper.availableFinancialYears(fyStartMonth = props.fyStartMonth)
        (yrs + listOf("FY 2026-27", "FY 2025-26")).distinct().sortedDescending()
    }
    var selectedFy by rememberSaveable(initialFyCode) {
        mutableStateOf(
            initialFyCode.takeIf { it.isNotBlank() }
                ?: FinancialYearRangeHelper.fyCodeFor(FinancialYearRangeHelper.fyStartYearFor(System.currentTimeMillis(), props.fyStartMonth))
        )
    }
    val lawContext = remember(selectedFy) { TaxLawVersionResolver.resolveContext(selectedFy) }

    val hasSavedTaxSetting = remember(props.taxSettings) {
        props.taxSettings.any { !it.isDeleted }
    }
    val existingSetting = remember(props.taxSettings, selectedFy, props.activeCompany) {
        props.taxSettings.firstOrNull { !it.isDeleted && it.fyCode == selectedFy }
            ?: props.taxSettings.firstOrNull { !it.isDeleted }?.copy(
                id = "taxset_${companyId}_${selectedFy.replace(" ", "_")}",
                fyCode = selectedFy,
                lawVersion = lawContext.lawVersion
            )
            ?: Step7B2Constants.defaultTaxSetting(companyId, selectedFy, props.activeCompany?.pan.orEmpty())
    }

    var pan by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.pan) }
    var constitution by remember(existingSetting.id, existingSetting.updatedAt, hasSavedTaxSetting) {
        mutableStateOf(if (hasSavedTaxSetting) existingSetting.constitution else "")
    }
    var taxRegime by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.taxRegime) }
    var natureOfBusiness by remember(existingSetting.id, existingSetting.updatedAt, hasSavedTaxSetting) {
        mutableStateOf(if (hasSavedTaxSetting) existingSetting.natureOfBusiness else "")
    }
    var presumptiveEnabled by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.presumptiveEnabled) }
    var includeGstInTurnover by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.includeGstInTurnover) }
    var useTaxDeprInPnl by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.useTaxDepreciationInPnl) }
    var challanAsTaxExpense by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.challanAsTaxExpense) }

    // Editable statutory thresholds & rates
    var bizDigitalPct by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf((existingSetting.presumptiveBizDigitalBps / 100.0).toString()) }
    var bizOtherPct by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf((existingSetting.presumptiveBizOtherBps / 100.0).toString()) }
    var profPct by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf((existingSetting.presumptiveProfBps / 100.0).toString()) }
    var halfYearDaysText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.depreciationHalfYearDays.toString()) }
    var cessPctText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf((existingSetting.cessBps / 100.0).toString()) }
    var rebateNewText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(formatPaiseForInput(existingSetting.rebateLimitNewPaise)) }
    var auditStdText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(formatPaiseForInput(existingSetting.taxAuditTurnoverLimitPaise)) }
    var auditDigText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(formatPaiseForInput(existingSetting.taxAuditDigitalLimitPaise)) }
    var heavyCountText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.transportHeavyCount.toString()) }
    var heavyTonText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.transportHeavyTonnageTotal.toString()) }
    var otherVehText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.transportOtherCount.toString()) }
    var transMonthsText by remember(existingSetting.id, existingSetting.updatedAt) { mutableStateOf(existingSetting.transportMonthsOperated.toString()) }

    var editingSectionMap by remember { mutableStateOf<LawSectionMapEntity?>(null) }
    var editingBlock by remember { mutableStateOf<AssetBlockEntity?>(null) }
    var editingTdsSec by remember { mutableStateOf<TdsSectionEntity?>(null) }
    var editingSlab by remember { mutableStateOf<TaxSlabEntity?>(null) }
    var editingInstalment by remember { mutableStateOf<TaxInstalmentDateEntity?>(null) }

    val panValidation = remember(pan) { PanValidator.validate(pan) }
    val lawMaps = remember(props.lawSectionMaps, companyId) {
        props.lawSectionMaps.ifEmpty { Step7B2Constants.defaultLawSectionMaps(companyId) }
    }
    val assetBlocks = remember(props.assetBlocks, companyId) {
        props.assetBlocks.ifEmpty { Step7B2Constants.defaultAssetBlocks(companyId) }
    }
    val tdsSections = remember(props.tdsSections, companyId) {
        props.tdsSections.ifEmpty { Step7B2Constants.defaultTdsSections(companyId) }
    }
    val taxSlabs = remember(props.taxSlabs, companyId, constitution, taxRegime, lawContext.lawVersion) {
        if (constitution.isBlank()) {
            emptyList()
        } else {
            val source = props.taxSlabs.ifEmpty { Step7B2Constants.defaultTaxSlabs(companyId) }
            source.filter { !it.isDeleted && it.constitution == constitution && it.regime == taxRegime && it.lawVersion == lawContext.lawVersion }
                .sortedBy { it.slabOrder }
        }
    }
    val instalments = remember(props.taxInstalmentDates, companyId) {
        props.taxInstalmentDates.ifEmpty { Step7B2Constants.defaultTaxInstalmentDates(companyId) }
            .filter { !it.isDeleted }
            .sortedWith(compareBy({ it.schemeType }, { it.instalmentOrder }))
    }

    val expandedSections = remember { mutableStateMapOf<String, Boolean>() }

    Box(modifier = Modifier.fillMaxSize()) {
    GlassSubScreen(
        title = "Tax details",
        subtitle = "${lawContext.periodHeading} • ${lawContext.actDisplayName}",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("tax_details_settings_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterDropdownChip(
                        spec = FilterSpec(
                            key = "tax_settings_fy",
                            label = selectedFy,
                            options = fyList.map { FilterOption(it, it) },
                            selectedIds = setOf(selectedFy),
                            defaultOptionId = selectedFy,
                            testTag = "tax_settings_fy_picker"
                        ),
                        onSelectionChange = { ids -> ids.firstOrNull()?.let { selectedFy = it } }
                    )
                    StatusChip(
                        text = if (lawContext.lawVersion == Step7B2Constants.LAW_2025) "2025 Act" else "1961 Act",
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                TaxLawDisclaimerBanner(lawContext = lawContext)

                // Core Identity & Tax Elections
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "PAN, Constitution & Regime",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = pan,
                            onValueChange = { pan = it.uppercase().take(10) },
                            label = { Text("PAN (10 characters)") },
                            supportingText = {
                                Text(
                                    text = when {
                                        pan.isBlank() -> "Format: ABCDE1234F (synced to business profile)"
                                        panValidation.isValid -> "Valid PAN • ${panValidation.holderTypeHint}"
                                        else -> panValidation.errorMessage ?: "Invalid PAN"
                                    },
                                    color = if (pan.isNotBlank() && !panValidation.isValid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            isError = pan.isNotBlank() && !panValidation.isValid,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tax_pan_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterDropdownChip(
                                spec = FilterSpec(
                                    key = "tax_constitution",
                                    label = Step7B2Constants.constitutionOptions.firstOrNull { it.first == constitution }?.second
                                        ?: "Select constitution",
                                    options = Step7B2Constants.constitutionOptions.map { FilterOption(it.first, it.second) },
                                    selectedIds = if (constitution.isBlank()) emptySet() else setOf(constitution),
                                    defaultOptionId = "",
                                    testTag = "tax_constitution_picker"
                                ),
                                onSelectionChange = { ids ->
                                    ids.firstOrNull()?.let {
                                        constitution = it
                                        challanAsTaxExpense = (it == Step7B2Constants.CONST_COMPANY)
                                    }
                                }
                            )
                            FilterDropdownChip(
                                spec = FilterSpec(
                                    key = "tax_regime",
                                    label = if (taxRegime == Step7B2Constants.REGIME_NEW) "New Regime" else "Old Regime",
                                    options = listOf(
                                        FilterOption(Step7B2Constants.REGIME_NEW, "New Regime"),
                                        FilterOption(Step7B2Constants.REGIME_OLD, "Old Regime")
                                    ),
                                    selectedIds = setOf(taxRegime),
                                    defaultOptionId = taxRegime,
                                    testTag = "tax_regime_picker"
                                ),
                                onSelectionChange = { ids -> ids.firstOrNull()?.let { taxRegime = it } }
                            )
                        }

                        FilterDropdownChip(
                            spec = FilterSpec(
                                key = "tax_nature",
                                label = Step7B2Constants.natureOfBusinessOptions.firstOrNull { it.first == natureOfBusiness }?.second
                                    ?: "Select nature of business",
                                options = Step7B2Constants.natureOfBusinessOptions.map { FilterOption(it.first, it.second) },
                                selectedIds = if (natureOfBusiness.isBlank()) emptySet() else setOf(natureOfBusiness),
                                defaultOptionId = "",
                                testTag = "tax_nature_picker"
                            ),
                            onSelectionChange = { ids -> ids.firstOrNull()?.let { natureOfBusiness = it } }
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        TaxToggleRow(
                            title = "Presumptive taxation scheme",
                            subtitle = "Use ${TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_PRESUMPTIVE_BUSINESS, selectedFy, lawMaps)} for advance tax & profit estimates",
                            checked = presumptiveEnabled,
                            onCheckedChange = { presumptiveEnabled = it },
                            testTag = "tax_presumptive_toggle"
                        )
                        TaxToggleRow(
                            title = "Include GST in turnover for presumptive",
                            subtitle = "Default: Off (taxable turnover excl. GST). Verify with your CA before toggling.",
                            checked = includeGstInTurnover,
                            onCheckedChange = { includeGstInTurnover = it },
                            testTag = "tax_include_gst_toggle"
                        )
                        TaxToggleRow(
                            title = "Use Tax Depreciation in P&L",
                            subtitle = "Off = Book Depreciation (WDV/SLM); On = Income-tax Block WDV Depreciation",
                            checked = useTaxDeprInPnl,
                            onCheckedChange = { useTaxDeprInPnl = it },
                            testTag = "tax_use_tax_depr_toggle"
                        )
                        TaxToggleRow(
                            title = "Post Advance Tax challans as Tax Expense",
                            subtitle = "Off = Owner Drawings (Proprietor/Partner, keeps P&L profit unaffected). On = Tax Expense (Company).",
                            checked = challanAsTaxExpense,
                            onCheckedChange = { challanAsTaxExpense = it },
                            testTag = "tax_challan_expense_toggle"
                        )
                    }
                }

                // Transport vehicle inputs when Transport nature is selected
                if (natureOfBusiness == Step7B2Constants.NATURE_TRANSPORT) {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Goods Carriage Fleet (Editable)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = heavyCountText,
                                    onValueChange = { heavyCountText = it.filter(Char::isDigit) },
                                    label = { Text("Heavy Vehicles") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = heavyTonText,
                                    onValueChange = { heavyTonText = it.filter(Char::isDigit) },
                                    label = { Text("Total Tonnage") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = otherVehText,
                                    onValueChange = { otherVehText = it.filter(Char::isDigit) },
                                    label = { Text("Other Vehicles") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = transMonthsText,
                                    onValueChange = { transMonthsText = it.filter(Char::isDigit) },
                                    label = { Text("Months (1-12)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                        }
                    }
                }

                // Editable Rates & Thresholds
                CollapsibleSection(
                    sectionKey = "tax_rates_limits",
                    title = "Editable Rates, Limits & Thresholds",
                    subtitle = "Shipped defaults — tap to adjust for current law",
                    defaultExpanded = false,
                    expandedStateMap = expandedSections
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = bizDigitalPct,
                                onValueChange = { bizDigitalPct = it },
                                label = { Text("Biz Digital %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = bizOtherPct,
                                onValueChange = { bizOtherPct = it },
                                label = { Text("Biz Cash/Other %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = profPct,
                                onValueChange = { profPct = it },
                                label = { Text("Prof %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = halfYearDaysText,
                                onValueChange = { halfYearDaysText = it.filter(Char::isDigit) },
                                label = { Text("Half-rate Days") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = cessPctText,
                                onValueChange = { cessPctText = it },
                                label = { Text("Cess %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = rebateNewText,
                                onValueChange = { rebateNewText = it },
                                label = { Text("New Rebate ₹") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = auditStdText,
                                onValueChange = { auditStdText = it },
                                label = { Text("Audit Limit (Std ₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = auditDigText,
                                onValueChange = { auditDigText = it },
                                label = { Text("Audit Limit (Dig ₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                    }
                }

                // Editable Law Section Map (1961 vs 2025)
                CollapsibleSection(
                    sectionKey = "tax_law_section_map",
                    title = "Law Section Mapping (1961 vs 2025 Act)",
                    subtitle = "${lawMaps.size} mapped concepts • Auto-selected by FY",
                    defaultExpanded = false,
                    expandedStateMap = expandedSections
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        lawMaps.forEach { map ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingSectionMap = map }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(map.conceptTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = "1961: ${map.section1961}  •  2025: ${map.section2025}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.Edit, contentDescription = "Edit section map", tint = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }

                // Editable Asset Blocks
                CollapsibleSection(
                    sectionKey = "tax_asset_blocks",
                    title = "Asset Blocks & Depreciation Rates",
                    subtitle = "${assetBlocks.size} editable blocks (Tax & Book rates)",
                    defaultExpanded = false,
                    expandedStateMap = expandedSections
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        assetBlocks.forEach { blk ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingBlock = blk }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(blk.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = "Tax: ${taxFormatBps(blk.taxRateBps)} • Book: ${taxFormatBps(blk.bookRateBps)} (${blk.defaultMethod}) • <${blk.halfYearDays}d = 50%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.Edit, contentDescription = "Edit asset block", tint = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }

                // Editable TDS / TCS Sections
                CollapsibleSection(
                    sectionKey = "tax_tds_tcs_sections",
                    title = "TDS & TCS Sections (Editable)",
                    subtitle = "${tdsSections.size} sections with thresholds & rates",
                    defaultExpanded = false,
                    expandedStateMap = expandedSections
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tdsSections.forEach { sec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingTdsSec = sec }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${TaxLawVersionResolver.tdsSectionLabelFor(sec, selectedFy)} — ${sec.nature}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = "Ind ${taxFormatBps(sec.rateIndividualBps)} / Co ${taxFormatBps(sec.rateCompanyBps)} • Annual threshold ${Money(sec.annualThresholdPaise).formatIndian()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.Edit, contentDescription = "Edit TDS section", tint = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }

                // Editable Tax Slabs & Advance Tax Instalment Dates
                CollapsibleSection(
                    sectionKey = "tax_slabs_instalments",
                    title = "Tax Slabs & Advance Tax Due Dates",
                    subtitle = "${taxSlabs.size} active slabs • ${instalments.size} instalment dates",
                    defaultExpanded = false,
                    expandedStateMap = expandedSections
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        taxSlabs.forEach { slab ->
                            val label = if (slab.toPaise < 0L) "Above ${Money(slab.fromPaise).formatIndian()}" else "${Money(slab.fromPaise).formatIndian()} – ${Money(slab.toPaise).formatIndian()}"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingSlab = slab }
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(taxFormatBps(slab.rateBps), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        instalments.forEach { inst ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingInstalment = inst }
                                    .padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${inst.label} (${inst.schemeType})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text("Cum ${taxFormatBps(inst.cumulativePctBps)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            TaxBottomBar(
                primaryLabel = "Save Tax Details",
                primaryIcon = Icons.Default.Save,
                primaryTestTag = "save_tax_details_button",
                onPrimaryClick = {
                    if (pan.isNotBlank() && !PanValidator.validate(pan).isValid) {
                        snackbar.showError("Enter a valid 10-character PAN (e.g., ABCDE1234F)")
                        return@TaxBottomBar
                    }
                    if (constitution.isBlank()) {
                        snackbar.showError("Select entity constitution")
                        return@TaxBottomBar
                    }
                    if (natureOfBusiness.isBlank()) {
                        snackbar.showError("Select nature of business")
                        return@TaxBottomBar
                    }
                    val updated = existingSetting.copy(
                        fyCode = selectedFy,
                        lawVersion = lawContext.lawVersion,
                        pan = pan.trim().uppercase(),
                        constitution = constitution,
                        taxRegime = taxRegime,
                        natureOfBusiness = natureOfBusiness,
                        presumptiveEnabled = presumptiveEnabled,
                        includeGstInTurnover = includeGstInTurnover,
                        useTaxDepreciationInPnl = useTaxDeprInPnl,
                        challanAsTaxExpense = challanAsTaxExpense,
                        presumptiveBizDigitalBps = ((bizDigitalPct.toDoubleOrNull() ?: 6.0) * 100).toInt().coerceIn(0, 10000),
                        presumptiveBizOtherBps = ((bizOtherPct.toDoubleOrNull() ?: 8.0) * 100).toInt().coerceIn(0, 10000),
                        presumptiveProfBps = ((profPct.toDoubleOrNull() ?: 50.0) * 100).toInt().coerceIn(0, 10000),
                        depreciationHalfYearDays = halfYearDaysText.toIntOrNull()?.coerceIn(1, 365) ?: 180,
                        cessBps = ((cessPctText.toDoubleOrNull() ?: 4.0) * 100).toInt().coerceIn(0, 10000),
                        rebateLimitNewPaise = parseRupeesToPaise(rebateNewText).takeIf { it > 0L } ?: existingSetting.rebateLimitNewPaise,
                        taxAuditTurnoverLimitPaise = parseRupeesToPaise(auditStdText).takeIf { it > 0L } ?: existingSetting.taxAuditTurnoverLimitPaise,
                        taxAuditDigitalLimitPaise = parseRupeesToPaise(auditDigText).takeIf { it > 0L } ?: existingSetting.taxAuditDigitalLimitPaise,
                        transportHeavyCount = heavyCountText.toIntOrNull() ?: 0,
                        transportHeavyTonnageTotal = heavyTonText.toIntOrNull() ?: 0,
                        transportOtherCount = otherVehText.toIntOrNull() ?: 0,
                        transportMonthsOperated = (transMonthsText.toIntOrNull() ?: 12).coerceIn(1, 12)
                    )
                    props.onSaveTaxSetting(updated, true) {
                        snackbar.showSuccess("Tax details saved for $selectedFy")
                    }
                }
            )
        }
    }

    // Inline editors for editable statutory tables
    editingSectionMap?.let { current ->
        var s61 by remember(current.id) { mutableStateOf(current.section1961) }
        var s25 by remember(current.id) { mutableStateOf(current.section2025) }
        GlassSheet(
            onDismissRequest = { editingSectionMap = null },
            title = current.conceptTitle
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedTextField(value = s61, onValueChange = { s61 = it }, label = { Text("1961 Act Section") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = s25, onValueChange = { s25 = it }, label = { Text("2025 Act Section") }, modifier = Modifier.fillMaxWidth())
                VanijyaButton(
                    text = "Save Section Mapping",
                    onClick = {
                        props.onSaveLawSectionMap(current.copy(section1961 = s61.trim(), section2025 = s25.trim())) {
                            editingSectionMap = null
                            snackbar.showSuccess("Updated section mapping")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    editingBlock?.let { current ->
        var taxRate by remember(current.id) { mutableStateOf((current.taxRateBps / 100.0).toString()) }
        var bookRate by remember(current.id) { mutableStateOf((current.bookRateBps / 100.0).toString()) }
        var halfDays by remember(current.id) { mutableStateOf(current.halfYearDays.toString()) }
        GlassSheet(onDismissRequest = { editingBlock = null }, title = "Edit ${current.name}") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedTextField(value = taxRate, onValueChange = { taxRate = it }, label = { Text("Tax Rate (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bookRate, onValueChange = { bookRate = it }, label = { Text("Book Rate (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = halfDays, onValueChange = { halfDays = it.filter(Char::isDigit) }, label = { Text("Half-Rate Days Threshold") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                VanijyaButton(
                    text = "Save Asset Block",
                    onClick = {
                        props.onSaveAssetBlock(
                            current.copy(
                                taxRateBps = ((taxRate.toDoubleOrNull() ?: 15.0) * 100).toInt().coerceIn(0, 10000),
                                bookRateBps = ((bookRate.toDoubleOrNull() ?: 15.0) * 100).toInt().coerceIn(0, 10000),
                                halfYearDays = (halfDays.toIntOrNull() ?: 180).coerceIn(1, 365)
                            )
                        ) {
                            editingBlock = null
                            snackbar.showSuccess("Updated ${current.name}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    editingTdsSec?.let { current ->
        var rInd by remember(current.id) { mutableStateOf((current.rateIndividualBps / 100.0).toString()) }
        var rCo by remember(current.id) { mutableStateOf((current.rateCompanyBps / 100.0).toString()) }
        var annLimit by remember(current.id) { mutableStateOf(formatPaiseForInput(current.annualThresholdPaise)) }
        GlassSheet(onDismissRequest = { editingTdsSec = null }, title = "Edit ${current.code}") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedTextField(value = rInd, onValueChange = { rInd = it }, label = { Text("Rate Individual (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = rCo, onValueChange = { rCo = it }, label = { Text("Rate Company/Firm (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = annLimit, onValueChange = { annLimit = it }, label = { Text("Annual Threshold (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                VanijyaButton(
                    text = "Save TDS / TCS Rule",
                    onClick = {
                        props.onSaveTdsSection(
                            current.copy(
                                rateIndividualBps = ((rInd.toDoubleOrNull() ?: 1.0) * 100).toInt().coerceIn(0, 10000),
                                rateCompanyBps = ((rCo.toDoubleOrNull() ?: 2.0) * 100).toInt().coerceIn(0, 10000),
                                annualThresholdPaise = parseRupeesToPaise(annLimit)
                            )
                        ) {
                            editingTdsSec = null
                            snackbar.showSuccess("Updated ${current.code}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    editingSlab?.let { current ->
        var ratePct by remember(current.id) { mutableStateOf((current.rateBps / 100.0).toString()) }
        GlassSheet(onDismissRequest = { editingSlab = null }, title = "Edit Tax Slab Rate") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedTextField(value = ratePct, onValueChange = { ratePct = it }, label = { Text("Slab Tax Rate (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                VanijyaButton(
                    text = "Save Tax Slab",
                    onClick = {
                        props.onSaveTaxSlab(current.copy(rateBps = ((ratePct.toDoubleOrNull() ?: 0.0) * 100).toInt().coerceIn(0, 10000))) {
                            editingSlab = null
                            snackbar.showSuccess("Updated tax slab")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    editingInstalment?.let { current ->
        var cumPct by remember(current.id) { mutableStateOf((current.cumulativePctBps / 100.0).toString()) }
        var dayText by remember(current.id) { mutableStateOf(current.dueDay.toString()) }
        GlassSheet(onDismissRequest = { editingInstalment = null }, title = "Edit ${current.label}") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedTextField(value = dayText, onValueChange = { dayText = it.filter(Char::isDigit) }, label = { Text("Due Day of Month") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cumPct, onValueChange = { cumPct = it }, label = { Text("Cumulative % Required") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                VanijyaButton(
                    text = "Save Due Date",
                    onClick = {
                        props.onSaveTaxInstalmentDate(
                            current.copy(
                                dueDay = (dayText.toIntOrNull() ?: 15).coerceIn(1, 28),
                                cumulativePctBps = ((cumPct.toDoubleOrNull() ?: 100.0) * 100).toInt().coerceIn(0, 10000)
                            )
                        ) {
                            editingInstalment = null
                            snackbar.showSuccess("Updated instalment date")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (externalSnackbar == null) {
        VanijyaSnackbarHost(
            hostState = snackbar.hostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
    }
}

@Composable
private fun TaxToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
