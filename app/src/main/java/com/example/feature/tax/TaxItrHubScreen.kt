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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.GlassTile
import com.example.core.designsystem.StatTile
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.model.AdvanceTaxEstimator
import com.example.core.model.DepreciationScheduleEngine
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.FyEndChecklistEngine
import com.example.core.model.GstConstants
import com.example.core.model.ItrDataSheetEngine
import com.example.core.model.Money
import com.example.core.model.OtherTaxDataAndGstRecoEngine
import com.example.core.model.PresumptiveTaxCalculator
import com.example.core.model.Step7B2Constants
import com.example.core.model.TaxLawVersionResolver
import com.example.core.model.TaxReadinessChecklistEngine
import com.example.ui.theme.AmberSale
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary

/**
 * Full-page Tax and ITR Hub (`route = "tax_itr"`).
 * Prepares offline support data for the business owner and CA — never files returns.
 * Automatically selects Income-tax Act, 1961 (up to FY 2025-26) or Income-tax Act, 2025
 * (Tax Year 2026-27 onwards) based on the chosen financial year.
 */
@Composable
fun TaxItrHubScreen(
    props: TaxHubProps,
    initialSubView: TaxSubView = TaxSubView.HUB,
    initialFyCode: String = ""
) {
    val data = props.data
    val callbacks = props.callbacks
    val snackbar = rememberVanijyaSnackbarController()
    val companyId = data.activeCompany?.id.orEmpty().ifBlank { "default" }

    val fyOptions = remember(data.fyStartMonth) {
        val base = FinancialYearRangeHelper.availableFinancialYears(fyStartMonth = data.fyStartMonth)
        (base + listOf("FY 2026-27", "FY 2025-26")).distinct().sortedDescending()
    }
    var selectedFy by rememberSaveable(initialFyCode) {
        mutableStateOf(
            initialFyCode.takeIf { it.isNotBlank() }
                ?: FinancialYearRangeHelper.fyCodeFor(
                    FinancialYearRangeHelper.fyStartYearFor(System.currentTimeMillis(), data.fyStartMonth)
                )
        )
    }
    var activeSubView by rememberSaveable(initialSubView) { mutableStateOf(initialSubView) }

    BackHandler(enabled = activeSubView != TaxSubView.HUB) {
        activeSubView = TaxSubView.HUB
    }

    val lawContext = remember(selectedFy) { TaxLawVersionResolver.resolveContext(selectedFy) }
    val activeSetting = remember(data.taxSettings, selectedFy, data.activeCompany) {
        data.taxSettings.firstOrNull { !it.isDeleted && it.fyCode == selectedFy }
            ?: data.taxSettings.firstOrNull { !it.isDeleted }?.copy(
                fyCode = selectedFy,
                lawVersion = lawContext.lawVersion
            )
            ?: Step7B2Constants.defaultTaxSetting(companyId, selectedFy, data.activeCompany?.pan.orEmpty())
    }
    val lawMaps = remember(data.lawSectionMaps, companyId) {
        data.lawSectionMaps.ifEmpty { Step7B2Constants.defaultLawSectionMaps(companyId) }
    }
    val assetBlocks = remember(data.assetBlocks, companyId) {
        data.assetBlocks.ifEmpty { Step7B2Constants.defaultAssetBlocks(companyId) }
    }
    val tdsSections = remember(data.tdsSections, companyId) {
        data.tdsSections.ifEmpty { Step7B2Constants.defaultTdsSections(companyId) }
    }

    val fyWindow = remember(selectedFy, data.fyStartMonth) {
        FinancialYearRangeHelper.resolveRange("This FY", selectedFy, data.fyStartMonth)
    }
    val pnlReport = remember(
        fyWindow, data.transactions, data.expenses, data.otherIncomes, data.items,
        data.stockCostLayers, data.payrollLines, data.openingBalances, data.accountHeadMappings,
        data.fixedAssets, assetBlocks, activeSetting
    ) {
        FinancialStatementsEngine.computeProfitAndLoss(
            window = fyWindow,
            fyStartMonth = data.fyStartMonth,
            costingMethod = data.stockCostingMethod,
            includeDepreciation = true,
            compareWithPrevious = false,
            transactions = data.transactions,
            expenses = data.expenses,
            otherIncomes = data.otherIncomes,
            items = data.items,
            costLayers = data.stockCostLayers,
            payrollLines = data.payrollLines,
            openingBalances = data.openingBalances,
            accountMappings = data.accountHeadMappings,
            fixedAssets = data.fixedAssets,
            assetBlocks = assetBlocks,
            taxSetting = activeSetting
        )
    }
    val balanceSheet = remember(
        selectedFy, fyWindow.endMs, data.openingBalances, data.capitalEntries, data.transactions,
        data.payments, data.expenses, data.otherIncomes, data.parties, data.items,
        data.stockCostLayers, data.bankAccounts, data.cashEntries, data.bankEntries, data.loans,
        data.payrollLines, data.advanceLoans, data.accountHeadMappings, data.fixedAssets, assetBlocks, activeSetting
    ) {
        FinancialStatementsEngine.computeBalanceSheet(
            fyCode = selectedFy,
            asOfDateMs = fyWindow.endMs,
            fyStartMonth = data.fyStartMonth,
            costingMethod = data.stockCostingMethod,
            includeDepreciation = true,
            openingBalances = data.openingBalances,
            capitalEntries = data.capitalEntries,
            transactions = data.transactions,
            payments = data.payments,
            expenses = data.expenses,
            otherIncomes = data.otherIncomes,
            parties = data.parties,
            items = data.items,
            costLayers = data.stockCostLayers,
            bankAccounts = data.bankAccounts,
            cashEntries = data.cashEntries,
            bankEntries = data.bankEntries,
            loans = data.loans,
            payrollLines = data.payrollLines,
            advanceLoans = data.advanceLoans,
            accountMappings = data.accountHeadMappings,
            fixedAssets = data.fixedAssets,
            assetBlocks = assetBlocks,
            taxSetting = activeSetting
        )
    }
    val presumptiveReport = remember(selectedFy, activeSetting, lawMaps, data.transactions, data.payments, pnlReport.netProfitPaise) {
        PresumptiveTaxCalculator.calculate(
            fyCode = selectedFy,
            setting = activeSetting,
            lawMaps = lawMaps,
            transactions = data.transactions,
            payments = data.payments,
            booksNetProfitPaise = pnlReport.netProfitPaise,
            fyStartMonth = data.fyStartMonth
        )
    }
    val depreciationReport = remember(selectedFy, assetBlocks, data.fixedAssets, data.depreciationEntries, lawMaps, activeSetting) {
        DepreciationScheduleEngine.computeSchedule(
            fyCode = selectedFy,
            blocks = assetBlocks,
            assets = data.fixedAssets,
            savedOverrides = data.depreciationEntries,
            lawMaps = lawMaps,
            halfYearDaysDefault = activeSetting.depreciationHalfYearDays,
            useTaxDepreciationInPnl = activeSetting.useTaxDepreciationInPnl,
            fyStartMonth = data.fyStartMonth
        )
    }
    val tdsRecvTotal = remember(data.tdsEntries, selectedFy) {
        data.tdsEntries.filter { !it.isDeleted && it.fyCode == selectedFy && it.direction == Step7B2Constants.TDS_RECEIVABLE }
            .sumOf { it.tdsAmountPaise }
    }
    val tcsPaidTotal = remember(data.tcsEntries, selectedFy) {
        data.tcsEntries.filter { !it.isDeleted && it.fyCode == selectedFy && it.direction == Step7B2Constants.TCS_PAID }
            .sumOf { it.tcsAmountPaise }
    }
    val estimatedBizIncome = if (activeSetting.presumptiveEnabled) {
        presumptiveReport.presumptiveProfitPaise
    } else {
        pnlReport.netProfitPaise.coerceAtLeast(0L)
    }
    val advanceTaxReport = remember(
        selectedFy, activeSetting, data.taxSlabs, data.taxInstalmentDates, lawMaps,
        data.advanceTaxPayments, tdsRecvTotal, tcsPaidTotal, estimatedBizIncome
    ) {
        AdvanceTaxEstimator.calculate(
            fyCode = selectedFy,
            setting = activeSetting,
            slabs = data.taxSlabs,
            instalmentDates = data.taxInstalmentDates,
            lawMaps = lawMaps,
            payments = data.advanceTaxPayments,
            tdsReceivablePaise = tdsRecvTotal,
            tcsPaidCreditPaise = tcsPaidTotal,
            businessIncomePaise = estimatedBizIncome
        )
    }
    val otherItrReport = remember(
        selectedFy, data.openingBalances, data.capitalEntries, data.advanceTaxPayments,
        data.loans, data.loanSchedules, data.bankAccounts, data.bankEntries, pnlReport.netProfitPaise
    ) {
        OtherTaxDataAndGstRecoEngine.computeOtherItrData(
            fyCode = selectedFy,
            openingBalances = data.openingBalances,
            capitalEntries = data.capitalEntries,
            advanceTaxPayments = data.advanceTaxPayments,
            loans = data.loans,
            loanSchedules = data.loanSchedules,
            bankAccounts = data.bankAccounts,
            bankEntries = data.bankEntries,
            booksNetProfitPaise = pnlReport.netProfitPaise,
            fyStartMonth = data.fyStartMonth
        )
    }
    val gstRecoReport = remember(selectedFy, data.transactions, data.gstReturnSnapshots, activeSetting.gstRecoNotes) {
        OtherTaxDataAndGstRecoEngine.computeGstTurnoverReconciliation(
            fyCode = selectedFy,
            transactions = data.transactions,
            gstSnapshots = data.gstReturnSnapshots,
            userNotes = activeSetting.gstRecoNotes,
            fyStartMonth = data.fyStartMonth
        )
    }
    val isGstRegistered = remember(data.gstSettings, data.activeCompany) {
        val g = GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), companyId, data.activeCompany)
        g.registrationType != GstConstants.REG_UNREGISTERED
    }
    val checklist = remember(
        balanceSheet, depreciationReport, data.fixedAssets, data.tdsEntries, data.tcsEntries,
        advanceTaxReport, gstRecoReport, isGstRegistered, data.lastBackupTimestampMs
    ) {
        TaxReadinessChecklistEngine.evaluate(
            balanceSheet = balanceSheet,
            depreciationReport = depreciationReport,
            fixedAssetCount = data.fixedAssets.count { !it.isDeleted },
            tdsEntries = data.tdsEntries,
            tcsEntries = data.tcsEntries,
            advanceTaxReport = advanceTaxReport,
            gstRecoReport = gstRecoReport,
            isGstRegistered = isGstRegistered,
            lastBackupTimestampMs = data.lastBackupTimestampMs
        )
    }

    val itrDataSheetReport = remember(
        selectedFy, data.activeCompany, activeSetting, lawMaps, assetBlocks, data.fixedAssets,
        data.depreciationEntries, data.tdsEntries, data.tcsEntries, data.advanceTaxPayments,
        data.taxSlabs, data.taxInstalmentDates, data.transactions, data.payments, data.expenses,
        data.otherIncomes, data.parties, data.items, data.stockCostLayers, data.bankAccounts,
        data.cashEntries, data.bankEntries, data.loans, data.loanSchedules, data.payrollLines,
        data.advanceLoans, data.openingBalances, data.capitalEntries, data.accountHeadMappings,
        data.gstReturnSnapshots, data.itrDatasheetNotes, data.stockCostingMethod, data.fyStartMonth
    ) {
        ItrDataSheetEngine.compute(
            fyCode = selectedFy,
            company = data.activeCompany,
            setting = activeSetting,
            lawMaps = lawMaps,
            assetBlocks = assetBlocks,
            fixedAssets = data.fixedAssets,
            depreciationEntries = data.depreciationEntries,
            tdsEntries = data.tdsEntries,
            tcsEntries = data.tcsEntries,
            advanceTaxPayments = data.advanceTaxPayments,
            taxSlabs = data.taxSlabs,
            taxInstalmentDates = data.taxInstalmentDates,
            transactions = data.transactions,
            payments = data.payments,
            expenses = data.expenses,
            otherIncomes = data.otherIncomes,
            parties = data.parties,
            items = data.items,
            stockCostLayers = data.stockCostLayers,
            bankAccounts = data.bankAccounts,
            cashEntries = data.cashEntries,
            bankEntries = data.bankEntries,
            loans = data.loans,
            loanSchedules = data.loanSchedules,
            payrollLines = data.payrollLines,
            advanceLoans = data.advanceLoans,
            openingBalances = data.openingBalances,
            capitalEntries = data.capitalEntries,
            accountHeadMappings = data.accountHeadMappings,
            gstReturnSnapshots = data.gstReturnSnapshots,
            datasheetNotes = data.itrDatasheetNotes,
            stockCostingMethod = data.stockCostingMethod,
            fyStartMonth = data.fyStartMonth
        )
    }

    val fyEndChecklistReport = remember(
        selectedFy, data.activeCompany, data.transactions, data.bankEntries, data.items,
        data.parties, data.partyLedgerEntries, data.gstSettings, data.gstReturnSnapshots,
        data.fixedAssets, data.tdsEntries, data.tcsEntries, balanceSheet,
        data.lastBackupTimestampMs, data.itrDatasheetNotes, data.fyStartMonth
    ) {
        FyEndChecklistEngine.compute(
            fyCode = selectedFy,
            company = data.activeCompany,
            transactions = data.transactions,
            bankEntries = data.bankEntries,
            items = data.items,
            parties = data.parties,
            partyLedgerEntries = data.partyLedgerEntries,
            gstSettings = data.gstSettings,
            gstReturnSnapshots = data.gstReturnSnapshots,
            fixedAssets = data.fixedAssets,
            tdsEntries = data.tdsEntries,
            tcsEntries = data.tcsEntries,
            balanceSheet = balanceSheet,
            lastBackupTimestampMs = data.lastBackupTimestampMs,
            datasheetNotes = data.itrDatasheetNotes,
            fyStartMonth = data.fyStartMonth
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (activeSubView) {
            TaxSubView.ITR_DATA_SHEET -> ItrDataSheetScreen(
                report = itrDataSheetReport,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onDrillDown = { target ->
                    when (target) {
                        "TAX_DETAILS" -> activeSubView = TaxSubView.TAX_DETAILS
                        "REPORT_BS", "REPORT_PNL" -> callbacks.onOpenReports()
                        "PRESUMPTIVE" -> activeSubView = TaxSubView.PRESUMPTIVE
                        "ASSETS" -> activeSubView = TaxSubView.ASSETS
                        "GST_RECO" -> activeSubView = TaxSubView.GST_RECO
                        "TDS_TCS" -> activeSubView = TaxSubView.TDS_TCS
                        "ADVANCE_TAX" -> activeSubView = TaxSubView.ADVANCE_TAX
                        else -> activeSubView = TaxSubView.OTHER_DATA
                    }
                },
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.FY_CHECKLIST -> FyEndChecklistScreen(
                report = fyEndChecklistReport,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onOpenTargetRoute = { route ->
                    when (route) {
                        "tax_assets" -> activeSubView = TaxSubView.ASSETS
                        "tax_tds" -> activeSubView = TaxSubView.TDS_TCS
                        "settings_backup" -> callbacks.onOpenBackupSettings()
                        else -> callbacks.onNavigateExternalRoute(route)
                    }
                },
                onContinueToBuilder = { activeSubView = TaxSubView.CA_PACK_BUILDER },
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.CA_PACK_BUILDER -> CaPackBuilderScreen(
                selectedFy = selectedFy,
                fyOptions = fyOptions,
                onFyChange = { selectedFy = it },
                checklist = fyEndChecklistReport,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onOpenChecklist = { activeSubView = TaxSubView.FY_CHECKLIST },
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.TAX_DETAILS -> TaxDetailsSettingsScreen(
                props = Step7B2SettingsProps(
                    activeCompany = data.activeCompany,
                    fyStartMonth = data.fyStartMonth,
                    taxSettings = data.taxSettings,
                    lawSectionMaps = lawMaps,
                    assetBlocks = assetBlocks,
                    tdsSections = tdsSections,
                    taxSlabs = data.taxSlabs,
                    taxInstalmentDates = data.taxInstalmentDates,
                    onSaveTaxSetting = callbacks.onSaveTaxSetting,
                    onSaveLawSectionMap = callbacks.onSaveLawSectionMap,
                    onSaveAssetBlock = callbacks.onSaveAssetBlock,
                    onSaveTdsSection = callbacks.onSaveTdsSection,
                    onSaveTaxSlab = callbacks.onSaveTaxSlab,
                    onSaveTaxInstalmentDate = callbacks.onSaveTaxInstalmentDate
                ),
                initialFyCode = selectedFy,
                onBack = { activeSubView = TaxSubView.HUB },
                externalSnackbar = snackbar
            )

            TaxSubView.PRESUMPTIVE -> PresumptiveTaxHelperScreen(
                report = presumptiveReport,
                setting = activeSetting,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.ASSETS -> FixedAssetsAndDepreciationScreen(
                schedule = depreciationReport,
                setting = activeSetting,
                blocks = assetBlocks,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.TDS_TCS -> TdsTcsLedgerScreen(
                fyCode = selectedFy,
                lawContext = lawContext,
                lawMaps = lawMaps,
                sections = tdsSections,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.ADVANCE_TAX -> AdvanceTaxTrackerScreen(
                fyCode = selectedFy,
                setting = activeSetting,
                lawMaps = lawMaps,
                initialBusinessIncomePaise = estimatedBizIncome,
                tdsCreditPaise = tdsRecvTotal,
                tcsCreditPaise = tcsPaidTotal,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.OTHER_DATA -> OtherItrDataScreen(
                report = otherItrReport,
                data = data,
                snackbar = snackbar,
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.GST_RECO -> GstTurnoverRecoScreen(
                report = gstRecoReport,
                setting = activeSetting,
                data = data,
                callbacks = callbacks,
                snackbar = snackbar,
                onBack = { activeSubView = TaxSubView.HUB }
            )

            TaxSubView.HUB -> {
                GlassSubScreen(
                    title = "Tax and ITR",
                    subtitle = "${lawContext.periodHeading} • ${if (activeSetting.taxRegime == Step7B2Constants.REGIME_NEW) "New Regime" else "Old Regime"}",
                    onBack = callbacks.onBack,
                    scrollable = false
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("tax_itr_hub_screen"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // FY switcher + settings gear
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterDropdownChip(
                                    spec = FilterSpec(
                                        key = "tax_hub_fy",
                                        label = selectedFy,
                                        options = fyOptions.map { FilterOption(it, it) },
                                        selectedIds = setOf(selectedFy),
                                        defaultOptionId = selectedFy,
                                        testTag = "tax_hub_fy_picker"
                                    ),
                                    onSelectionChange = { ids -> ids.firstOrNull()?.let { selectedFy = it } }
                                )
                                StatusChip(
                                    text = if (activeSetting.presumptiveEnabled) "Presumptive" else "Regular Books",
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { activeSubView = TaxSubView.TAX_DETAILS },
                                    modifier = Modifier.testTag("tax_hub_settings_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "Tax details settings",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            TaxLawDisclaimerBanner(
                                lawContext = lawContext,
                                sectionRef = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_ITR_FORMS, selectedFy, lawMaps)
                            )

                            // KPI Summary Tiles
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatTile(
                                    title = "Taxable Income",
                                    amount = Money(advanceTaxReport.taxableIncomePaise),
                                    icon = Icons.Default.Assessment,
                                    accentColor = EmeraldPrimary,
                                    masked = data.hideAmounts,
                                    decimals = data.decimals,
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    title = "Est. Net Tax",
                                    amount = Money(advanceTaxReport.netTaxPayablePaise),
                                    icon = Icons.Default.Description,
                                    accentColor = VioletPrimary,
                                    masked = data.hideAmounts,
                                    decimals = data.decimals,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatTile(
                                    title = "TDS / TCS Credit",
                                    amount = Money(tdsRecvTotal + tcsPaidTotal),
                                    icon = Icons.Default.CompareArrows,
                                    accentColor = PurchaseBlue,
                                    masked = data.hideAmounts,
                                    decimals = data.decimals,
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    title = "Advance Tax",
                                    amount = Money(advanceTaxReport.totalAdvanceTaxPaidPaise),
                                    icon = Icons.Default.CalendarMonth,
                                    accentColor = GoldPrimary,
                                    masked = data.hideAmounts,
                                    decimals = data.decimals,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // 6 Readiness Checklist Cards
                            Text(
                                text = "CA Filing Readiness Checklist",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            GlassCard(contentPadding = PaddingValues(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    checklist.forEach { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    when (item.targetSubViewKey) {
                                                        "ASSETS" -> activeSubView = TaxSubView.ASSETS
                                                        "TDS_TCS" -> activeSubView = TaxSubView.TDS_TCS
                                                        "ADVANCE_TAX" -> activeSubView = TaxSubView.ADVANCE_TAX
                                                        "GST_RECO" -> activeSubView = TaxSubView.GST_RECO
                                                        "BACKUP" -> callbacks.onOpenBackupSettings()
                                                        else -> activeSubView = TaxSubView.OTHER_DATA
                                                    }
                                                }
                                                .padding(vertical = 4.dp)
                                                .testTag("tax_checklist_${item.id}"),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            StatusChip(
                                                text = item.statusLabel,
                                                color = if (item.isReady) EmeraldPrimary else MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }

                            // Step 7B-3 Primary Actions: ITR Data Sheet & CA Pack
                            Text(
                                text = "Return Prep & CA Pack",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "ITR Data Sheet",
                                    subtitle = "10 sections • PDF/XLSX",
                                    icon = Icons.Default.Description,
                                    accentColor = VioletPrimary,
                                    onClick = { activeSubView = TaxSubView.ITR_DATA_SHEET },
                                    testTag = "tax_tile_itr_datasheet",
                                    modifier = Modifier.weight(1f)
                                )
                                GlassTile(
                                    label = "CA Pack",
                                    subtitle = "${fyEndChecklistReport.doneCount}/${fyEndChecklistReport.items.size} checks ready",
                                    icon = Icons.Default.Archive,
                                    accentColor = EmeraldPrimary,
                                    onClick = { activeSubView = TaxSubView.FY_CHECKLIST },
                                    testTag = "tax_tile_ca_pack",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Modules Grid (2x3 GlassTiles)
                            Text(
                                text = "Income-Tax Workpapers",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "Presumptive Tax",
                                    subtitle = presumptiveReport.activeSectionRef,
                                    icon = Icons.Default.Assessment,
                                    accentColor = EmeraldPrimary,
                                    onClick = { activeSubView = TaxSubView.PRESUMPTIVE },
                                    testTag = "tax_tile_presumptive",
                                    modifier = Modifier.weight(1f)
                                )
                                GlassTile(
                                    label = "Fixed Assets & Depr",
                                    subtitle = "${data.fixedAssets.count { !it.isDeleted }} assets",
                                    icon = Icons.Default.Inventory2,
                                    accentColor = GoldPrimary,
                                    onClick = { activeSubView = TaxSubView.ASSETS },
                                    testTag = "tax_tile_assets",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "TDS & TCS Ledger",
                                    subtitle = "Books vs 26AS / AIS",
                                    icon = Icons.Default.CompareArrows,
                                    accentColor = VioletPrimary,
                                    onClick = { activeSubView = TaxSubView.TDS_TCS },
                                    testTag = "tax_tile_tds_tcs",
                                    modifier = Modifier.weight(1f)
                                )
                                GlassTile(
                                    label = "Advance Tax",
                                    subtitle = advanceTaxReport.advanceTaxSectionRef,
                                    icon = Icons.Default.CalendarMonth,
                                    accentColor = PurchaseBlue,
                                    onClick = { activeSubView = TaxSubView.ADVANCE_TAX },
                                    testTag = "tax_tile_advance_tax",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "Other Return Data",
                                    subtitle = "Capital, Loans & Banks",
                                    icon = Icons.Default.AccountBalance,
                                    accentColor = AmberSale,
                                    onClick = { activeSubView = TaxSubView.OTHER_DATA },
                                    testTag = "tax_tile_other_data",
                                    modifier = Modifier.weight(1f)
                                )
                                GlassTile(
                                    label = "GST Turnover Reco",
                                    subtitle = if (gstRecoReport.isReconciled) "Matched" else "Review diff",
                                    icon = Icons.Default.FactCheck,
                                    accentColor = EmeraldPrimary,
                                    onClick = { activeSubView = TaxSubView.GST_RECO },
                                    testTag = "tax_tile_gst_reco",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                        }

                        TaxBottomBar(
                            secondaryLabel = "Tax Details",
                            secondaryIcon = Icons.Default.Settings,
                            secondaryTestTag = "tax_hub_bottom_details",
                            onSecondaryClick = { activeSubView = TaxSubView.TAX_DETAILS },
                            primaryLabel = "Tax Reports",
                            primaryIcon = Icons.Default.Description,
                            primaryTestTag = "tax_hub_bottom_reports",
                            onPrimaryClick = callbacks.onOpenReports
                        )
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
