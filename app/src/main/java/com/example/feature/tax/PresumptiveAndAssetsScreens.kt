package com.example.feature.tax

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.AssetBlockEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.SegmentedTabs
import com.example.core.designsystem.StatTile
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.model.DepreciationScheduleEngine
import com.example.core.model.DepreciationScheduleReport
import com.example.core.model.Money
import com.example.core.model.PresumptiveTaxReport
import com.example.core.model.Step7B2Constants
import com.example.core.pdf.Step7B2TaxReportPdfGenerators
import com.example.ui.theme.AmberSale
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ============================================================================
// 1. PRESUMPTIVE TAX HELPER SCREEN
// ============================================================================

@Composable
fun PresumptiveTaxHelperScreen(
    report: PresumptiveTaxReport,
    setting: TaxSettingEntity,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showExportSheet by remember { mutableStateOf(false) }

    GlassSubScreen(
        title = "Presumptive Tax Helper",
        subtitle = "${report.lawContext.periodHeading} • ${report.activeSectionRef}",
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
                    .testTag("tax_presumptive_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TaxLawDisclaimerBanner(
                    lawContext = report.lawContext,
                    sectionRef = report.activeSectionRef
                )

                // Eligibility & GST-in-Turnover Toggle
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Eligibility (${report.activeSectionRef})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusChip(
                                text = if (report.isEligibleByTurnover) "Eligible" else "Check Limit",
                                color = if (report.isEligibleByTurnover) EmeraldPrimary else MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            text = report.eligibilityReason,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Include GST in turnover", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = if (setting.includeGstInTurnover) "Using Gross Sales incl. GST (${taxFormatMoney(report.turnoverWithGstPaise, data.hideAmounts, data.decimals)})"
                                    else "Using Taxable Sales excl. GST (${taxFormatMoney(report.turnoverTaxablePaise, data.hideAmounts, data.decimals)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = setting.includeGstInTurnover,
                                onCheckedChange = { checked ->
                                    callbacks.onSaveTaxSetting(setting.copy(includeGstInTurnover = checked), false) {
                                        snackbar.showInfo(if (checked) "Turnover includes GST" else "Turnover excludes GST")
                                    }
                                },
                                modifier = Modifier.testTag("presumptive_include_gst_switch")
                            )
                        }
                    }
                }

                // KPI Summary
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Presumptive",
                        amount = Money(report.presumptiveProfitPaise),
                        icon = Icons.Default.Assessment,
                        accentColor = EmeraldPrimary,
                        masked = data.hideAmounts,
                        decimals = data.decimals,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "Books Profit",
                        amount = Money(report.booksNetProfitPaise),
                        icon = Icons.Default.AccountBalance,
                        accentColor = VioletPrimary,
                        masked = data.hideAmounts,
                        decimals = data.decimals,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Digital vs Cash Split & Computation Breakdown
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Digital vs Cash Split (From Books)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        MetricLine("Effective Turnover", taxFormatMoney(report.effectiveTurnoverPaise, data.hideAmounts, data.decimals))
                        MetricLine("Digital / Banking Receipts", taxFormatMoney(report.digitalReceiptsPaise, data.hideAmounts, data.decimals))
                        MetricLine("Cash Receipts (${taxFormatBps(report.cashReceiptsPctBps.toInt())})", taxFormatMoney(report.cashReceiptsPaise, data.hideAmounts, data.decimals))
                        MetricLine("Digital Turnover (Lower Rate)", taxFormatMoney(report.digitalTurnoverPaise, data.hideAmounts, data.decimals))
                        MetricLine("Non-Digital / Other Turnover", taxFormatMoney(report.otherTurnoverPaise, data.hideAmounts, data.decimals))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = report.presumptiveFormulaSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Low-Profit Warning & Audit / Books Thresholds
                if (report.showLowProfitWarning) {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Low profit warning",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Books Profit Below Presumptive Threshold",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = report.lowProfitWarningText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Audit & Books of Account Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Tax Audit (${report.booksAuditSectionRef})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            StatusChip(
                                text = if (report.taxAuditLikelyRequired) "Check CA" else "Within Limit",
                                color = if (report.taxAuditLikelyRequired) MaterialTheme.colorScheme.error else EmeraldPrimary
                            )
                        }
                        Text(report.taxAuditNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Books of Account (${report.booksMaintenanceSectionRef})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            StatusChip(
                                text = if (report.booksMaintenanceLikelyRequired) "Maintain" else "Standard",
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Text(report.booksMaintenanceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            TaxBottomBar(
                primaryLabel = "Export PDF / Excel",
                primaryIcon = Icons.Default.PictureAsPdf,
                primaryTestTag = "presumptive_export_btn",
                onPrimaryClick = { showExportSheet = true }
            )
        }
    }

    if (showExportSheet) {
        TaxExportFormatSheet(
            title = "Export Presumptive Tax Summary",
            onDismiss = { showExportSheet = false },
            onExport = { fmt ->
                val spec = Step7B2TaxReportPdfGenerators.buildPresumptiveSummarySpec(report)
                val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, fmt)
                showExportSheet = false
                snackbar.showSuccess("Saved $fmt: ${file.name}")
            }
        )
    }
}

// ============================================================================
// 2. FIXED ASSETS REGISTER & BLOCK-WISE DEPRECIATION SCHEDULE SCREEN
// ============================================================================

@Composable
fun FixedAssetsAndDepreciationScreen(
    schedule: DepreciationScheduleReport,
    setting: TaxSettingEntity,
    blocks: List<AssetBlockEntity>,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddAssetSheet by remember { mutableStateOf(false) }
    var editingAsset by remember { mutableStateOf<FixedAssetEntity?>(null) }
    var disposingAsset by remember { mutableStateOf<FixedAssetEntity?>(null) }
    var showExportSheet by remember { mutableStateOf(false) }

    val activeAssets = remember(data.fixedAssets) {
        data.fixedAssets.filter { !it.isDeleted }.sortedByDescending { it.putToUseDateMs }
    }

    GlassSubScreen(
        title = "Fixed Assets & Depreciation",
        subtitle = "${schedule.lawContext.periodHeading} • ${schedule.depreciationSectionRef}",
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
                    .testTag("tax_depreciation_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TaxLawDisclaimerBanner(
                    lawContext = schedule.lawContext,
                    sectionRef = schedule.depreciationSectionRef
                )

                SegmentedTabs(
                    tabs = listOf("Schedule", "Assets (${activeAssets.size})"),
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it }
                )

                // Book vs Tax P&L Switch Card
                GlassCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("P&L Depreciation Basis", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                text = if (setting.useTaxDepreciationInPnl) "P&L uses Tax Depreciation (${taxFormatMoney(schedule.totalTaxDepreciationPaise, data.hideAmounts, data.decimals)})"
                                else "P&L uses Book Depreciation (${taxFormatMoney(schedule.totalBookDepreciationPaise, data.hideAmounts, data.decimals)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = setting.useTaxDepreciationInPnl,
                            onCheckedChange = { useTax ->
                                callbacks.onSaveTaxSetting(setting.copy(useTaxDepreciationInPnl = useTax), false) {
                                    snackbar.showInfo(if (useTax) "P&L switched to Tax Depreciation" else "P&L switched to Book Depreciation")
                                }
                            },
                            modifier = Modifier.testTag("depr_use_tax_in_pnl_switch")
                        )
                    }
                }

                // KPI Summary
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Tax Depr.",
                        amount = Money(schedule.totalTaxDepreciationPaise),
                        icon = Icons.Default.Assessment,
                        accentColor = GoldPrimary,
                        masked = data.hideAmounts,
                        decimals = data.decimals,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "Book Depr.",
                        amount = Money(schedule.totalBookDepreciationPaise),
                        icon = Icons.Default.Description,
                        accentColor = PurchaseBlue,
                        masked = data.hideAmounts,
                        decimals = data.decimals,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        title = "Tax WDV",
                        amount = Money(schedule.totalClosingTaxWdvPaise),
                        icon = Icons.Default.Inventory2,
                        accentColor = EmeraldPrimary,
                        masked = data.hideAmounts,
                        decimals = data.decimals,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        title = "Book WDV",
                        amount = Money(schedule.totalClosingBookWdvPaise),
                        icon = Icons.Default.AccountBalance,
                        accentColor = VioletPrimary,
                        masked = data.hideAmounts,
                        decimals = data.decimals,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (selectedTab == 0) {
                    if (schedule.blockRows.isEmpty()) {
                        GlassCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "No fixed assets added yet. Tap Add Asset below to build your block-wise depreciation schedule (${schedule.depreciationSectionRef}).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        schedule.blockRows.forEach { b ->
                            GlassCard(contentPadding = PaddingValues(14.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = b.blockName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        StatusChip(
                                            text = "Tax ${taxFormatBps(b.taxRateBps)}",
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    MetricLine("Opening WDV", taxFormatMoney(b.openingWdvPaise, data.hideAmounts, data.decimals))
                                    MetricLine("Additions (>= ${b.halfYearDays} days, full rate)", taxFormatMoney(b.additionsGte180Paise, data.hideAmounts, data.decimals))
                                    MetricLine("Additions (< ${b.halfYearDays} days, half rate)", taxFormatMoney(b.additionsLt180Paise, data.hideAmounts, data.decimals))
                                    if (b.disposalsPaise > 0L) {
                                        MetricLine("Less: Disposals", taxFormatMoney(b.disposalsPaise, data.hideAmounts, data.decimals))
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    MetricLine("Tax Depreciation", taxFormatMoney(b.taxDepreciationPaise, data.hideAmounts, data.decimals), bold = true)
                                    MetricLine("Book Depreciation", taxFormatMoney(b.bookDepreciationPaise, data.hideAmounts, data.decimals))
                                    MetricLine("Closing Tax WDV", taxFormatMoney(b.closingTaxWdvPaise, data.hideAmounts, data.decimals), bold = true)
                                }
                            }
                        }
                    }
                } else {
                    if (activeAssets.isEmpty()) {
                        GlassCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = "Fixed Asset Register is empty. Add laptops, machinery, furniture, vehicles, or buildings with their put-to-use dates.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        activeAssets.forEach { asset ->
                            val rowInfo = schedule.assetRows.firstOrNull { it.asset.id == asset.id }
                            GlassCard(
                                modifier = Modifier.clickable { editingAsset = asset },
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(asset.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${asset.blockName} • Put to use ${taxFormatDate(asset.putToUseDateMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusChip(
                                            text = when {
                                                asset.isDisposed -> "Disposed"
                                                rowInfo?.isHalfRate == true -> "Half-rate"
                                                else -> "Active"
                                            },
                                            color = if (asset.isDisposed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    MetricLine("Purchase Cost", taxFormatMoney(asset.costPaise, data.hideAmounts, data.decimals))
                                    MetricLine("Method & Rate", "${asset.depreciationMethod} • Book ${taxFormatBps(asset.bookRateBps)} / Tax ${taxFormatBps(asset.taxRateBps)}")
                                    if (asset.isDisposed) {
                                        val glLabel = if (asset.disposalGainLossPaise >= 0L) "Gain" else "Loss"
                                        MetricLine("Sold on ${taxFormatDate(asset.disposalDateMs)}", "${taxFormatMoney(asset.disposalValuePaise, data.hideAmounts, data.decimals)} ($glLabel ${taxFormatMoney(kotlin.math.abs(asset.disposalGainLossPaise), data.hideAmounts, data.decimals)})")
                                    } else {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { disposingAsset = asset },
                                                modifier = Modifier.testTag("dispose_asset_${asset.id}")
                                            ) {
                                                Icon(Icons.Default.Sell, contentDescription = "Dispose asset")
                                                Text(" Dispose")
                                            }
                                            IconButton(
                                                onClick = {
                                                    callbacks.onDeleteFixedAsset(asset.id) {
                                                        snackbar.showInfo("Removed ${asset.name}")
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete asset", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            TaxBottomBar(
                secondaryLabel = "Export",
                secondaryIcon = Icons.Default.PictureAsPdf,
                secondaryTestTag = "depr_export_btn",
                onSecondaryClick = { showExportSheet = true },
                primaryLabel = "Add Asset",
                primaryIcon = Icons.Default.Add,
                primaryTestTag = "add_fixed_asset_btn",
                onPrimaryClick = { showAddAssetSheet = true }
            )
        }
    }

    if (showAddAssetSheet || editingAsset != null) {
        FixedAssetFormSheet(
            initial = editingAsset,
            blocks = blocks,
            companyId = data.activeCompany?.id.orEmpty().ifBlank { "default" },
            onDismiss = {
                showAddAssetSheet = false
                editingAsset = null
            },
            onSave = { asset ->
                callbacks.onSaveFixedAsset(asset) {
                    showAddAssetSheet = false
                    editingAsset = null
                    snackbar.showSuccess("Saved fixed asset: ${asset.name}")
                }
            }
        )
    }

    disposingAsset?.let { asset ->
        var salePriceText by remember(asset.id) { mutableStateOf("") }
        var dispDateText by remember(asset.id) {
            mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time))
        }
        GlassSheet(
            onDismissRequest = { disposingAsset = null },
            title = "Dispose ${asset.name}"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedTextField(
                    value = dispDateText,
                    onValueChange = { dispDateText = it },
                    label = { Text("Disposal Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = salePriceText,
                    onValueChange = { salePriceText = it },
                    label = { Text("Sale / Scrap Value (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dispose_asset_value_input")
                )
                val parsedDispDate = parseIsoDateMs(dispDateText)
                val salePaise = parseRupeesToPaise(salePriceText)
                val gainLoss = DepreciationScheduleEngine.computeDisposalGainLoss(asset, parsedDispDate, salePaise, data.fyStartMonth)
                Text(
                    text = "Estimated Book ${if (gainLoss >= 0L) "Gain" else "Loss"}: ${Money(kotlin.math.abs(gainLoss)).formatIndian()}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (gainLoss >= 0L) EmeraldPrimary else MaterialTheme.colorScheme.error
                )
                VanijyaButton(
                    text = "Confirm Disposal",
                    onClick = {
                        callbacks.onSaveFixedAsset(
                            asset.copy(
                                isDisposed = true,
                                disposalDateMs = parsedDispDate,
                                disposalValuePaise = salePaise,
                                disposalGainLossPaise = gainLoss
                            )
                        ) {
                            disposingAsset = null
                            snackbar.showSuccess("Recorded disposal of ${asset.name}")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("confirm_dispose_asset_btn")
                )
            }
        }
    }

    if (showExportSheet) {
        TaxExportFormatSheet(
            title = if (selectedTab == 0) "Export Depreciation Schedule" else "Export Fixed Asset Register",
            onDismiss = { showExportSheet = false },
            onExport = { fmt ->
                val spec = if (selectedTab == 0) {
                    Step7B2TaxReportPdfGenerators.buildDepreciationScheduleSpec(schedule)
                } else {
                    Step7B2TaxReportPdfGenerators.buildFixedAssetRegisterSpec(
                        schedule.lawContext, data.fixedAssets, schedule.depreciationSectionRef
                    )
                }
                val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, fmt)
                showExportSheet = false
                snackbar.showSuccess("Saved $fmt: ${file.name}")
            }
        )
    }
}

@Composable
private fun FixedAssetFormSheet(
    initial: FixedAssetEntity?,
    blocks: List<AssetBlockEntity>,
    companyId: String,
    onDismiss: () -> Unit,
    onSave: (FixedAssetEntity) -> Unit
) {
    val defaultBlock = blocks.firstOrNull { it.id == initial?.blockId } ?: blocks.first()
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var selectedBlock by remember { mutableStateOf(defaultBlock) }
    var putToUseDate by remember {
        mutableStateOf(
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(
                if ((initial?.putToUseDateMs ?: 0L) > 0L) initial!!.putToUseDateMs else System.currentTimeMillis()
            )
        )
    }
    var costText by remember { mutableStateOf(initial?.costPaise?.let(::formatPaiseForInput).orEmpty()) }
    var method by remember { mutableStateOf(initial?.depreciationMethod ?: defaultBlock.defaultMethod) }
    var bookRatePct by remember { mutableStateOf(((initial?.bookRateBps ?: defaultBlock.bookRateBps) / 100.0).toString()) }
    var residualText by remember { mutableStateOf(initial?.residualValuePaise?.let(::formatPaiseForInput).orEmpty()) }
    var vendorName by remember { mutableStateOf(initial?.vendorName.orEmpty()) }
    var location by remember { mutableStateOf(initial?.location.orEmpty()) }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = if (initial == null) "Add Fixed Asset" else "Edit Fixed Asset"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Asset Name (e.g., Office Laptop, CNC Machine)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("asset_name_input")
            )
            FilterDropdownChip(
                spec = FilterSpec(
                    key = "asset_block",
                    label = "${selectedBlock.name} (${taxFormatBps(selectedBlock.taxRateBps)})",
                    options = blocks.map { FilterOption(it.id, "${it.name} (${taxFormatBps(it.taxRateBps)})") },
                    selectedIds = setOf(selectedBlock.id),
                    defaultOptionId = selectedBlock.id,
                    testTag = "asset_block_picker"
                ),
                onSelectionChange = { ids ->
                    ids.firstOrNull()?.let { id ->
                        blocks.firstOrNull { it.id == id }?.let { blk ->
                            selectedBlock = blk
                            bookRatePct = (blk.bookRateBps / 100.0).toString()
                            method = blk.defaultMethod
                        }
                    }
                }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = putToUseDate,
                    onValueChange = { putToUseDate = it },
                    label = { Text("Put-to-Use (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("asset_date_input")
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Cost (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("asset_cost_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "asset_method",
                        label = "Method: $method",
                        options = listOf(FilterOption("WDV", "WDV (Written Down Value)"), FilterOption("SLM", "SLM (Straight Line)")),
                        selectedIds = setOf(method),
                        defaultOptionId = method,
                        testTag = "asset_method_picker"
                    ),
                    onSelectionChange = { ids -> ids.firstOrNull()?.let { method = it } }
                )
                OutlinedTextField(
                    value = bookRatePct,
                    onValueChange = { bookRatePct = it },
                    label = { Text("Book Rate %") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = residualText,
                    onValueChange = { residualText = it },
                    label = { Text("Residual ₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = vendorName, onValueChange = { vendorName = it }, label = { Text("Vendor (Optional)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            VanijyaButton(
                text = "Save Asset",
                enabled = name.isNotBlank() && parseRupeesToPaise(costText) > 0L,
                onClick = {
                    val dateMs = parseIsoDateMs(putToUseDate)
                    onSave(
                        FixedAssetEntity(
                            id = initial?.id.orEmpty(),
                            companyId = companyId,
                            name = name.trim(),
                            blockId = selectedBlock.id,
                            blockName = selectedBlock.name,
                            purchaseDateMs = initial?.purchaseDateMs ?: dateMs,
                            putToUseDateMs = dateMs,
                            costPaise = parseRupeesToPaise(costText),
                            vendorName = vendorName.trim(),
                            depreciationMethod = method,
                            bookRateBps = ((bookRatePct.toDoubleOrNull() ?: 15.0) * 100).toInt().coerceIn(0, 10000),
                            taxRateBps = selectedBlock.taxRateBps,
                            residualValuePaise = parseRupeesToPaise(residualText),
                            location = location.trim(),
                            isDisposed = initial?.isDisposed ?: false,
                            disposalDateMs = initial?.disposalDateMs ?: 0L,
                            disposalValuePaise = initial?.disposalValuePaise ?: 0L,
                            disposalGainLossPaise = initial?.disposalGainLossPaise ?: 0L
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("save_fixed_asset_btn")
            )
        }
    }
}

@Composable
internal fun MetricLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
internal fun TaxExportFormatSheet(
    title: String,
    onDismiss: () -> Unit,
    onExport: (String) -> Unit
) {
    GlassSheet(onDismissRequest = onDismiss, title = title) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
            VanijyaButton(
                text = "Export PDF Report",
                icon = Icons.Default.PictureAsPdf,
                onClick = { onExport("PDF") },
                modifier = Modifier.fillMaxWidth().testTag("tax_export_pdf_btn")
            )
            VanijyaButton(
                text = "Export Excel (.xlsx)",
                icon = Icons.Default.TableChart,
                onClick = { onExport("XLSX") },
                modifier = Modifier.fillMaxWidth().testTag("tax_export_xlsx_btn")
            )
            VanijyaButton(
                text = "Export CSV",
                icon = Icons.Default.Description,
                onClick = { onExport("CSV") },
                modifier = Modifier.fillMaxWidth().testTag("tax_export_csv_btn")
            )
        }
    }
}

internal fun parseIsoDateMs(input: String): Long {
    val clean = input.trim()
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean)?.time ?: System.currentTimeMillis()
    }.getOrDefault(System.currentTimeMillis())
}
