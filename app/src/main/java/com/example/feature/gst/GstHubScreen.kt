package com.example.feature.gst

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.GlassTile
import com.example.core.designsystem.StatTile
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.model.GstConstants
import com.example.core.model.GstPeriodHelper
import com.example.core.model.Gstr1TableId
import com.example.core.model.Money
import com.example.core.model.Step7A1GstEngine
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.util.Calendar

/**
 * Full-page GST Hub screen (`route = "gst"`).
 * Accessible from Dashboard All Features grid, Avatar menu, and Reports catalogue.
 * Never a bottom tab. 100% offline — prepares files for manual upload on GST portal.
 */
@Composable
fun GstHubScreen(
    props: GstHubProps,
    initialSubView: GstSubView = GstSubView.HUB,
    initialPeriodKey: String? = null
) {
    val data = props.data
    val callbacks = props.callbacks
    val snackbarController = rememberVanijyaSnackbarController()

    val companyId = data.activeCompany?.id.orEmpty()
    val effectiveSetting = remember(data.gstSettings, data.activeCompany) {
        GstConstants.effectiveSetting(data.gstSettings, System.currentTimeMillis(), companyId, data.activeCompany)
    }

    val nowCal = remember { Calendar.getInstance() }
    val defaultFyYear = remember(effectiveSetting.fyStartMonth) {
        GstPeriodHelper.fyStartYearFor(
            nowCal.get(Calendar.YEAR),
            nowCal.get(Calendar.MONTH) + 1,
            effectiveSetting.fyStartMonth
        )
    }
    var selectedFyStartYear by rememberSaveable { mutableIntStateOf(defaultFyYear) }

    val activeFrequency = if (effectiveSetting.registrationType == GstConstants.REG_COMPOSITION) {
        GstConstants.FREQ_QUARTERLY_QRMP
    } else effectiveSetting.filingFrequency

    val fyPeriods = remember(selectedFyStartYear, activeFrequency, effectiveSetting.fyStartMonth) {
        GstPeriodHelper.periodsForFy(selectedFyStartYear, activeFrequency, effectiveSetting.fyStartMonth)
    }
    val currentDefaultPeriod = remember(activeFrequency, effectiveSetting.fyStartMonth) {
        GstPeriodHelper.currentPeriod(activeFrequency, effectiveSetting.fyStartMonth)
    }
    var selectedPeriodKey by rememberSaveable {
        mutableStateOf(initialPeriodKey?.takeIf { it.isNotBlank() } ?: currentDefaultPeriod.periodKey)
    }
    val selectedPeriod = remember(fyPeriods, selectedPeriodKey) {
        fyPeriods.firstOrNull { it.periodKey == selectedPeriodKey } ?: fyPeriods.first()
    }

    val gstr1Report = remember(selectedPeriod, effectiveSetting, data.transactions, data.txnLines, data.txnTaxLines, data.txnLinks, data.payments) {
        Step7A1GstEngine.computeGstr1(
            period = selectedPeriod,
            setting = effectiveSetting,
            allTransactions = data.transactions,
            allTxnLines = data.txnLines,
            allTxnTaxLines = data.txnTaxLines,
            allTxnLinks = data.txnLinks,
            allPayments = data.payments
        )
    }
    val gstr3bReport = remember(selectedPeriod, effectiveSetting, data.transactions, data.txnLines, data.txnTaxLines, data.txnLinks, data.expenses) {
        Step7A1GstEngine.computeGstr3b(
            period = selectedPeriod,
            setting = effectiveSetting,
            allTransactions = data.transactions,
            allTxnLines = data.txnLines,
            allTxnTaxLines = data.txnTaxLines,
            allTxnLinks = data.txnLinks,
            allExpenses = data.expenses
        )
    }
    val cmp08Report = remember(selectedPeriod, effectiveSetting, data.transactions) {
        Step7A1GstEngine.computeCmp08(selectedPeriod, effectiveSetting, data.transactions)
    }
    val periodTransactions = remember(selectedPeriod, data.transactions) {
        data.transactions.filter { !it.isDeleted && it.txnDate in selectedPeriod.startMs..selectedPeriod.endMs }
    }
    val validationSummary = remember(selectedPeriod, effectiveSetting, gstr1Report, periodTransactions, data.transactions, data.txnLines, data.txnLinks, data.parties) {
        Step7A1GstEngine.validateForExport(
            period = selectedPeriod,
            setting = effectiveSetting,
            gstr1 = gstr1Report,
            periodTransactions = periodTransactions,
            allTransactions = data.transactions,
            allTxnLines = data.txnLines,
            allTxnLinks = data.txnLinks,
            parties = data.parties
        )
    }

    var activeSubView by rememberSaveable { mutableStateOf(initialSubView) }
    var activeGstr1Table by rememberSaveable { mutableStateOf(Gstr1TableId.TABLE_4_B2B) }

    BackHandler(enabled = activeSubView != GstSubView.HUB) {
        activeSubView = GstSubView.HUB
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (activeSubView) {
            GstSubView.GST_DETAILS -> GstDetailsSubScreen(
                activeCompany = data.activeCompany,
                gstSettings = data.gstSettings,
                onSaveSetting = callbacks.onSaveGstSetting,
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.GSTR1, GstSubView.HSN -> Gstr1TablesScreen(
                gstr1 = gstr1Report,
                validation = validationSummary,
                selectedTable = if (activeSubView == GstSubView.HSN && activeGstr1Table != Gstr1TableId.TABLE_12_HSN_B2B && activeGstr1Table != Gstr1TableId.TABLE_12_HSN_B2C) {
                    Gstr1TableId.TABLE_12_HSN_B2B
                } else activeGstr1Table,
                onSelectTable = { activeGstr1Table = it },
                data = data,
                callbacks = callbacks,
                snackbarController = snackbarController,
                onOpenValidation = { activeSubView = GstSubView.VALIDATION },
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.GSTR3B -> Gstr3bDetailScreen(
                gstr3b = gstr3bReport,
                cmp08 = cmp08Report,
                data = data,
                callbacks = callbacks,
                snackbarController = snackbarController,
                onOpenTaxPayable = { activeSubView = GstSubView.TAX_PAYABLE },
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.TAX_PAYABLE -> TaxPayableCalculatorScreen(
                gstr3b = gstr3bReport,
                data = data,
                snackbarController = snackbarController,
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.CALENDAR -> FilingCalendarEnhancedScreen(
                fyStartYear = selectedFyStartYear,
                setting = effectiveSetting,
                data = data,
                callbacks = callbacks,
                snackbarController = snackbarController,
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.GSTR2B -> Gstr2bReconciliationScreen(
                period = selectedPeriod,
                setting = effectiveSetting,
                data = data,
                callbacks = callbacks,
                snackbarController = snackbarController,
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.GSTR9 -> Gstr9HelperScreen(
                fyStartYear = selectedFyStartYear,
                setting = effectiveSetting,
                data = data,
                snackbarController = snackbarController,
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.EINVOICE_EWAY -> EinvoiceEwayHubScreen(
                periodLabel = selectedPeriod.label,
                periodStartMs = selectedPeriod.startMs,
                periodEndMs = selectedPeriod.endMs,
                setting = effectiveSetting,
                data = data,
                callbacks = callbacks,
                snackbarController = snackbarController,
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.VALIDATION -> GstValidationScreen(
                period = selectedPeriod,
                validation = validationSummary,
                onFixIssue = { issue ->
                    when (issue.targetType) {
                        com.example.core.model.GstValidationTargetType.GST_SETTING -> activeSubView = GstSubView.GST_DETAILS
                        com.example.core.model.GstValidationTargetType.EXPENSE -> callbacks.onOpenExpense(issue.targetId)
                        else -> if (issue.targetId.isNotBlank()) callbacks.onOpenTransaction(issue.targetId)
                    }
                },
                onProceedExport = { activeSubView = GstSubView.EXPORT },
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.REGISTERS -> GstRegistersScreen(
                period = selectedPeriod,
                gstr1 = gstr1Report,
                gstr3b = gstr3bReport,
                cmp08 = cmp08Report,
                data = data,
                callbacks = callbacks,
                snackbarController = snackbarController,
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.EXPORT -> GstExportPortalScreen(
                period = selectedPeriod,
                gstr1 = gstr1Report,
                gstr3b = gstr3bReport,
                validation = validationSummary,
                data = data,
                callbacks = callbacks,
                snackbarController = snackbarController,
                onOpenValidation = { activeSubView = GstSubView.VALIDATION },
                onBack = { activeSubView = GstSubView.HUB }
            )

            GstSubView.HUB -> {
                val fyOptions = listOf(defaultFyYear - 1, defaultFyYear, defaultFyYear + 1).map { yr ->
                    FilterOption(yr.toString(), GstPeriodHelper.fyLabelFor(yr))
                }
                val periodOptions = fyPeriods.map { p -> FilterOption(p.periodKey, p.label) }
                val isComposition = effectiveSetting.registrationType == GstConstants.REG_COMPOSITION
                val outputTaxDisplay = if (isComposition) cmp08Report.totalTaxPayablePaise else gstr3bReport.taxPayable.totalOutputTaxPaise
                val itcDisplay = if (isComposition) 0L else gstr3bReport.taxPayable.totalItcAvailablePaise
                val netPayableDisplay = if (isComposition) cmp08Report.totalTaxPayablePaise else gstr3bReport.taxPayable.totalNetCashPayablePaise

                GlassSubScreen(
                    title = "GST & Returns",
                    subtitle = GstConstants.settingsSummaryLine(effectiveSetting),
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
                                .testTag("gst_hub_screen"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Period selector (FY + Month/Quarter) + GST details settings button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterDropdownChip(
                                    spec = FilterSpec(
                                        key = "gst_fy",
                                        label = "FY ${selectedFyStartYear}-${((selectedFyStartYear + 1) % 100).toString().padStart(2, '0')}",
                                        options = fyOptions,
                                        selectedIds = setOf(selectedFyStartYear.toString()),
                                        defaultOptionId = selectedFyStartYear.toString(),
                                        testTag = "gst_fy_picker"
                                    ),
                                    onSelectionChange = { ids ->
                                        ids.firstOrNull()?.toIntOrNull()?.let { yr ->
                                            selectedFyStartYear = yr
                                            val newPeriods = GstPeriodHelper.periodsForFy(yr, activeFrequency, effectiveSetting.fyStartMonth)
                                            selectedPeriodKey = newPeriods.first().periodKey
                                        }
                                    }
                                )
                                FilterDropdownChip(
                                    spec = FilterSpec(
                                        key = "gst_period",
                                        label = selectedPeriod.label,
                                        options = periodOptions,
                                        selectedIds = setOf(selectedPeriod.periodKey),
                                        defaultOptionId = selectedPeriod.periodKey,
                                        testTag = "gst_period_picker"
                                    ),
                                    onSelectionChange = { ids ->
                                        ids.firstOrNull()?.let { selectedPeriodKey = it }
                                    }
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                IconButton(
                                    onClick = { activeSubView = GstSubView.GST_DETAILS },
                                    modifier = Modifier.testTag("gst_hub_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "GST details settings",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            // Hero Summary GlassCard: Output Tax, Input Tax Credit, Net Tax Payable
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gst_hub_summary_card"),
                                cornerRadius = 24.dp,
                                contentPadding = PaddingValues(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isComposition) "CMP-08 Summary" else "GST Tax Position",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${selectedPeriod.label} • ${selectedPeriod.fyLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusChip(
                                            text = GstConstants.registrationLabel(effectiveSetting.registrationType),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StatTile(
                                            title = "Output Tax",
                                            amount = Money(outputTaxDisplay),
                                            icon = Icons.Default.Percent,
                                            accentColor = AmberSale,
                                            masked = data.hideAmounts,
                                            decimals = data.decimals,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatTile(
                                            title = "Input ITC",
                                            amount = Money(itcDisplay),
                                            icon = Icons.Default.ReceiptLong,
                                            accentColor = PurchaseBlue,
                                            masked = data.hideAmounts,
                                            decimals = data.decimals,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    StatTile(
                                        title = "Net Tax Payable (Cash)",
                                        amount = Money(netPayableDisplay),
                                        icon = Icons.Default.AccountBalance,
                                        accentColor = if (netPayableDisplay > 0L) CoralError else EmeraldPrimary,
                                        masked = data.hideAmounts,
                                        decimals = data.decimals,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // Pre-Export Validation Readiness Card
                            val readinessAccent = when {
                                validationSummary.errorCount > 0 -> CoralError
                                validationSummary.warningCount > 0 -> AmberSale
                                else -> EmeraldPrimary
                            }
                            val readinessIcon = when {
                                validationSummary.errorCount > 0 -> Icons.Default.ErrorOutline
                                validationSummary.warningCount > 0 -> Icons.Default.WarningAmber
                                else -> Icons.Default.CheckCircle
                            }
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { activeSubView = GstSubView.VALIDATION }
                                    .testTag("gst_hub_readiness_card"),
                                cornerRadius = 20.dp,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = readinessIcon,
                                        contentDescription = "Return readiness status",
                                        tint = readinessAccent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "Filing Readiness",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = validationSummary.summaryBadgeText(),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = readinessAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    StatusChip(
                                        text = if (validationSummary.errorCount == 0) "Ready" else "Review",
                                        color = readinessAccent
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Open validation",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // 6 Feature Tiles (2x3 Grid)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "GSTR-1",
                                    subtitle = "${gstr1Report.table4B2bRows.size + gstr1Report.table5B2clRows.size + gstr1Report.table7B2csRows.size} entries",
                                    icon = Icons.Default.ReceiptLong,
                                    accentColor = GoldPrimary,
                                    onClick = {
                                        activeGstr1Table = Gstr1TableId.TABLE_4_B2B
                                        activeSubView = GstSubView.GSTR1
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_gstr1"
                                )
                                GlassTile(
                                    label = if (isComposition) "CMP-08 / 3B" else "GSTR-3B",
                                    subtitle = "Tables 3.1 to 5",
                                    icon = Icons.Default.Assessment,
                                    accentColor = VioletPrimary,
                                    onClick = { activeSubView = GstSubView.GSTR3B },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_gstr3b"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "HSN Summary",
                                    subtitle = "B2B (${gstr1Report.table12HsnB2bRows.size}) & B2C (${gstr1Report.table12HsnB2cRows.size})",
                                    icon = Icons.Default.TableChart,
                                    accentColor = AmberSale,
                                    onClick = {
                                        activeGstr1Table = Gstr1TableId.TABLE_12_HSN_B2B
                                        activeSubView = GstSubView.HSN
                                    },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_hsn"
                                )
                                GlassTile(
                                    label = "Registers",
                                    subtitle = "9 GST ledgers",
                                    icon = Icons.Default.Description,
                                    accentColor = PurchaseBlue,
                                    onClick = { activeSubView = GstSubView.REGISTERS },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_registers"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "Tax Payable",
                                    subtitle = "ITC set-off calc",
                                    icon = Icons.Default.AccountBalance,
                                    accentColor = EmeraldPrimary,
                                    onClick = { activeSubView = GstSubView.TAX_PAYABLE },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_tax_payable"
                                )
                                GlassTile(
                                    label = "Filing Calendar",
                                    subtitle = "Due dates & ARN",
                                    icon = Icons.Default.CalendarMonth,
                                    accentColor = CoralError,
                                    onClick = { activeSubView = GstSubView.CALENDAR },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_calendar"
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassTile(
                                    label = "GSTR-2B Match",
                                    subtitle = "Offline ITC reco",
                                    icon = Icons.Default.CompareArrows,
                                    accentColor = PurchaseBlue,
                                    onClick = { activeSubView = GstSubView.GSTR2B },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_gstr2b"
                                )
                                GlassTile(
                                    label = "GSTR-9 Helper",
                                    subtitle = "Annual CA tables",
                                    icon = Icons.Default.Summarize,
                                    accentColor = VioletPrimary,
                                    onClick = { activeSubView = GstSubView.GSTR9 },
                                    modifier = Modifier.weight(1f),
                                    testTag = "gst_tile_gstr9"
                                )
                            }

                            GlassTile(
                                label = "E-Invoice & E-Way Bulk Export",
                                subtitle = "Offline JSON/ZIP for portal & NIC upload",
                                icon = Icons.Default.LocalShipping,
                                accentColor = GoldPrimary,
                                onClick = { activeSubView = GstSubView.EINVOICE_EWAY },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "gst_tile_einvoice_eway"
                            )

                            GstDisclaimerBanner()
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        BottomActionBar {
                            VanijyaButton(
                                text = "Export for portal",
                                icon = Icons.Default.FileUpload,
                                onClick = { activeSubView = GstSubView.EXPORT },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("gst_hub_export_portal_button")
                            )
                        }
                    }
                }
            }
        }

        VanijyaSnackbarHost(
            hostState = snackbarController.hostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
