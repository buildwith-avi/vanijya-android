package com.example.feature.gst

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.GstExportLogEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatTile
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Cmp08Report
import com.example.core.model.GstConstants
import com.example.core.model.GstFilingDueItem
import com.example.core.model.Gstr1Report
import com.example.core.model.Gstr3bReport
import com.example.core.model.Money
import com.example.core.model.Step7A1GstEngine
import com.example.core.pdf.Step7A1GstReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.feature.settings.CollapsibleSection
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary

/**
 * GSTR-3B Summary Screen (Tables 3.1, 3.2, 4 ITC, 5 Exempt Inward & Tax Payable Set-off).
 * Also displays CMP-08 Quarterly Summary for Composition taxpayers.
 * Every figure drills down to its source documents.
 */
@Composable
fun Gstr3bDetailScreen(
    gstr3b: Gstr3bReport,
    cmp08: Cmp08Report,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onOpenTaxPayable: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val txnById = remember(data.transactions) { data.transactions.associateBy { it.id } }
    val expById = remember(data.expenses) { data.expenses.associateBy { it.id } }
    var drillTitle by remember { mutableStateOf<String?>(null) }
    var drillTxnIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var drillExpIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val isComposition = gstr3b.setting.registrationType == GstConstants.REG_COMPOSITION

    GlassSubScreen(
        title = if (isComposition) "CMP-08 & GSTR-3B" else "GSTR-3B Summary",
        subtitle = "${gstr3b.period.label} • ${gstr3b.period.fyLabel}",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gstr3b_screen")) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isComposition) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth().testTag("cmp08_summary_card"),
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("CMP-08 Quarterly Summary", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    StatusChip(text = gstFormatRate(cmp08.compositionRateBps), color = VioletPrimary)
                                }
                                GstKeyValueLine("Outward Taxable Turnover", gstFormatMoney(cmp08.outwardTaxableTurnoverPaise, data.hideAmounts, data.decimals))
                                GstKeyValueLine("CGST Payable", gstFormatMoney(cmp08.cgstPayablePaise, data.hideAmounts, data.decimals))
                                GstKeyValueLine("SGST Payable", gstFormatMoney(cmp08.sgstPayablePaise, data.hideAmounts, data.decimals))
                                GstKeyValueLine("Inward RCM Tax", gstFormatMoney(cmp08.igstRcmPayablePaise, data.hideAmounts, data.decimals))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                GstKeyValueLine("Total CMP-08 Payable", gstFormatMoney(cmp08.totalTaxPayablePaise, data.hideAmounts, data.decimals), valueColor = CoralError, boldValue = true)
                            }
                        }
                    }
                }

                // Table 3.1
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Table 3.1 – Outward & Inward RCM Supplies", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            gstr3b.table31Rows.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = row.sourceTxnIds.isNotEmpty()) {
                                            drillTitle = "${row.code} Sources"
                                            drillTxnIds = row.sourceTxnIds
                                            drillExpIds = emptyList()
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${row.code} ${row.label}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                                        if (row.sourceTxnIds.isNotEmpty()) {
                                            StatusChip(text = "${row.sourceTxnIds.size} doc", color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    GstKeyValueLine("Taxable", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                    GstKeyValueLine(
                                        "IGST / CGST / SGST",
                                        "${gstFormatMoney(row.igstPaise, data.hideAmounts, data.decimals)} / ${gstFormatMoney(row.cgstPaise, data.hideAmounts, data.decimals)} / ${gstFormatMoney(row.sgstPaise, data.hideAmounts, data.decimals)}"
                                    )
                                }
                            }
                        }
                    }
                }

                // Table 3.2
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Table 3.2 – Inter-state Supplies (Unregistered / Composition)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            if (gstr3b.table32Rows.isEmpty()) {
                                Text("No inter-state supplies to unregistered/composition parties in this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                gstr3b.table32Rows.forEach { row ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                drillTitle = "Table 3.2 • ${row.posStateName}"
                                                drillTxnIds = row.sourceTxnIds
                                                drillExpIds = emptyList()
                                            }
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Text("${row.posStateCode} – ${row.posStateName} (${row.recipientCategory})", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                        GstKeyValueLine("Taxable", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                        GstKeyValueLine("IGST", gstFormatMoney(row.igstPaise, data.hideAmounts, data.decimals), boldValue = true)
                                    }
                                }
                            }
                        }
                    }
                }

                // Table 4 ITC
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Table 4 – Eligible Input Tax Credit (ITC)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            gstr3b.table4ItcRows.forEachIndexed { idx, row ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                val hasSources = row.sourceTxnIds.isNotEmpty() || row.sourceExpenseIds.isNotEmpty()
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = hasSources) {
                                            drillTitle = "Table ${row.code} Sources"
                                            drillTxnIds = row.sourceTxnIds
                                            drillExpIds = row.sourceExpenseIds
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text("${row.code} ${row.label}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (row.code == "4(C)") FontWeight.Bold else FontWeight.SemiBold))
                                    GstKeyValueLine(
                                        "IGST / CGST / SGST",
                                        "${gstFormatMoney(row.igstPaise, data.hideAmounts, data.decimals)} / ${gstFormatMoney(row.cgstPaise, data.hideAmounts, data.decimals)} / ${gstFormatMoney(row.sgstPaise, data.hideAmounts, data.decimals)}",
                                        valueColor = if (row.code == "4(C)") EmeraldPrimary else MaterialTheme.colorScheme.onSurface,
                                        boldValue = row.code == "4(C)"
                                    )
                                }
                            }
                        }
                    }
                }

                // Table 5 Exempt Inward
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Table 5 – Exempt, Nil & Non-GST Inward Supplies", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            gstr3b.table5ExemptInwardRows.forEach { row ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = row.sourceTxnIds.isNotEmpty()) {
                                            drillTitle = row.label
                                            drillTxnIds = row.sourceTxnIds
                                            drillExpIds = emptyList()
                                        }
                                ) {
                                    Text(row.label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium))
                                    GstKeyValueLine("Inter-state", gstFormatMoney(row.interStatePaise, data.hideAmounts, data.decimals))
                                    GstKeyValueLine("Intra-state", gstFormatMoney(row.intraStatePaise, data.hideAmounts, data.decimals))
                                }
                            }
                        }
                    }
                }

                // Tax Payable quick jump card
                item {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTaxPayable() },
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Tax Payable & ITC Set-off", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                StatusChip(text = "View Set-off", color = EmeraldPrimary)
                            }
                            GstKeyValueLine("Output Tax", gstFormatMoney(gstr3b.taxPayable.totalOutputTaxPaise, data.hideAmounts, data.decimals))
                            GstKeyValueLine("ITC Utilized", gstFormatMoney(gstr3b.taxPayable.totalItcUtilizedPaise, data.hideAmounts, data.decimals), valueColor = PurchaseBlue)
                            GstKeyValueLine("RCM Cash Tax", gstFormatMoney(gstr3b.taxPayable.totalRcmCashPaise, data.hideAmounts, data.decimals))
                            GstKeyValueLine("Net Cash Payable", gstFormatMoney(gstr3b.taxPayable.totalNetCashPayablePaise, data.hideAmounts, data.decimals), valueColor = CoralError, boldValue = true)
                        }
                    }
                }

                item {
                    GstDisclaimerBanner()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            BottomActionBar {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VanijyaButton(
                        text = "Export PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = {
                            val spec = if (isComposition) Step7A1GstReportPdfGenerators.buildCmp08SummarySpec(cmp08)
                            else Step7A1GstReportPdfGenerators.buildGstr3bFullSpec(gstr3b)
                            val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, spec, data.pdfPrintSettings)
                            VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share GSTR-3B PDF")
                            callbacks.onRecordExportLog(
                                GstExportLogEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    periodKey = gstr3b.period.periodKey,
                                    periodLabel = gstr3b.period.label,
                                    returnType = if (isComposition) GstConstants.RETURN_CMP08 else GstConstants.RETURN_GSTR3B,
                                    exportFormat = "PDF",
                                    schemaVersion = gstr3b.setting.gstr3bSchemaVersion,
                                    fileName = pdf.file.name,
                                    recordCount = spec.rows.size
                                )
                            ) {}
                            snackbarController.show("Exported ${spec.title} PDF", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    VanijyaButton(
                        text = "Excel",
                        icon = Icons.Default.TableChart,
                        isOutlined = true,
                        onClick = {
                            val spec = if (isComposition) Step7A1GstReportPdfGenerators.buildCmp08SummarySpec(cmp08)
                            else Step7A1GstReportPdfGenerators.buildGstr3bFullSpec(gstr3b)
                            val file = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, data.activeCompany, spec)
                            VanijyaReportSpreadsheetExporter.shareExcel(context, file, "Share GSTR-3B Excel")
                            snackbarController.show("Exported ${spec.title} Excel", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (drillTitle != null) {
        GstSourceDocumentsSheet(
            title = drillTitle.orEmpty(),
            subtitle = "Source transactions & GST expenses",
            transactions = drillTxnIds.mapNotNull { txnById[it] },
            expenses = drillExpIds.mapNotNull { expById[it] },
            hideAmounts = data.hideAmounts,
            decimals = data.decimals,
            onOpenTransaction = callbacks.onOpenTransaction,
            onOpenExpense = callbacks.onOpenExpense,
            onDismiss = { drillTitle = null }
        )
    }
}

/**
 * Tax Payable Calculator screen showing head-wise IGST / CGST / SGST / Cess set-off,
 * carry-forward credit, RCM cash tax, and collapsible "How this was calculated".
 */
@Composable
fun TaxPayableCalculatorScreen(
    gstr3b: Gstr3bReport,
    data: GstScreenData,
    snackbarController: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val payable = gstr3b.taxPayable
    val expandedMap = remember { mutableStateMapOf("how_calculated" to false) }

    GlassSubScreen(
        title = "Tax Payable Calculator",
        subtitle = "${gstr3b.period.label} • Set-off: ${payable.setOffOrderUsed}",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gst_tax_payable_screen")) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(
                            title = "Net Cash Payable",
                            amount = Money(payable.totalNetCashPayablePaise),
                            icon = Icons.Default.AccountBalance,
                            accentColor = if (payable.totalNetCashPayablePaise > 0L) CoralError else EmeraldPrimary,
                            masked = data.hideAmounts,
                            decimals = data.decimals,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "Carry-Forward ITC",
                            amount = Money(payable.totalCarryForwardItcPaise),
                            icon = Icons.Default.CheckCircle,
                            accentColor = PurchaseBlue,
                            masked = data.hideAmounts,
                            decimals = data.decimals,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                items(payable.rows, key = { it.head }) { row ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(row.head, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                StatusChip(
                                    text = if (row.netCashPayablePaise > 0L) "Pay Cash" else "Covered",
                                    color = if (row.netCashPayablePaise > 0L) CoralError else EmeraldPrimary
                                )
                            }
                            GstKeyValueLine("Output Tax Liability", gstFormatMoney(row.outputTaxPaise, data.hideAmounts, data.decimals))
                            GstKeyValueLine("ITC Available", gstFormatMoney(row.itcAvailablePaise, data.hideAmounts, data.decimals))
                            GstKeyValueLine("ITC Used (Own / Cross)", "${gstFormatMoney(row.itcUsedOwnHeadPaise, data.hideAmounts, data.decimals)} / ${gstFormatMoney(row.itcUsedCrossHeadPaise, data.hideAmounts, data.decimals)}")
                            if (row.rcmCashTaxPaise > 0L) {
                                GstKeyValueLine("Reverse Charge (Cash)", gstFormatMoney(row.rcmCashTaxPaise, data.hideAmounts, data.decimals), valueColor = AmberSale)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            GstKeyValueLine("Net Cash Payable", gstFormatMoney(row.netCashPayablePaise, data.hideAmounts, data.decimals), valueColor = if (row.netCashPayablePaise > 0L) CoralError else EmeraldPrimary, boldValue = true)
                            GstKeyValueLine("Carry-Forward ITC", gstFormatMoney(row.carryForwardItcPaise, data.hideAmounts, data.decimals), valueColor = PurchaseBlue)
                        }
                    }
                }

                item {
                    CollapsibleSection(
                        sectionKey = "how_calculated",
                        title = "How this was calculated",
                        subtitle = "Legal ITC set-off steps (${payable.setOffOrderUsed})",
                        defaultExpanded = false,
                        expandedStateMap = expandedMap,
                        testTag = "tax_payable_how_calculated"
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            payable.explanationSteps.forEach { step ->
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                item {
                    GstDisclaimerBanner()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            BottomActionBar {
                VanijyaButton(
                    text = "Share Tax Ledger PDF",
                    icon = Icons.Default.PictureAsPdf,
                    onClick = {
                        val spec = Step7A1GstReportPdfGenerators.buildGstHeadLedgerSpec(gstr3b, gstr3b.period.label)
                        val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, spec, data.pdfPrintSettings)
                        VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share Tax Ledger PDF")
                        snackbarController.show("Tax Ledger PDF ready", VanijyaSnackbarType.SUCCESS)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Filing Calendar screen showing FY due dates (editable in GST Details) and ARN filing log.
 */
@Composable
fun FilingCalendarScreen(
    fyStartYear: Int,
    setting: GstSettingEntity,
    gstr1: Gstr1Report,
    gstr3b: Gstr3bReport,
    cmp08: Cmp08Report,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    val calendarItems = remember(fyStartYear, setting, data.gstReturnSnapshots) {
        Step7A1GstEngine.buildFilingCalendar(fyStartYear, setting, data.gstReturnSnapshots)
    }
    var filingTarget by remember { mutableStateOf<GstFilingDueItem?>(null) }
    var arnInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    GlassSubScreen(
        title = "Filing Calendar",
        subtitle = "Due dates editable in GST details",
        onBack = onBack,
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("gst_filing_calendar_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { GstDisclaimerBanner() }

            items(calendarItems, key = { "${it.periodKey}_${it.returnType}" }) { item ->
                val chipColor = when (item.status) {
                    "FILED" -> EmeraldPrimary
                    "OVERDUE" -> CoralError
                    "DUE_SOON" -> AmberSale
                    "DRAFT" -> PurchaseBlue
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val chipLabel = when (item.status) {
                    "FILED" -> "Filed"
                    "OVERDUE" -> "Overdue"
                    "DUE_SOON" -> "Due soon"
                    "DRAFT" -> "Draft"
                    else -> "Upcoming"
                }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            arnInput = item.arn
                            notesInput = ""
                            filingTarget = item
                        },
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${item.returnType} • ${item.periodLabel}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Due: ${gstFormatDate(item.dueDateMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.arn.isNotBlank()) {
                                Text(
                                    text = "ARN: ${item.arn} (${gstFormatDate(item.filedDateMs)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary
                                )
                            }
                        }
                        StatusChip(text = chipLabel, color = chipColor)
                    }
                }
            }
        }
    }

    filingTarget?.let { target ->
        GlassSheet(
            onDismissRequest = { filingTarget = null },
            title = "Record Filing Status",
            subtitle = "${target.returnType} • ${target.periodLabel}",
            bottomBar = {
                BottomActionBar {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VanijyaButton(
                            text = "Save Draft",
                            isOutlined = true,
                            onClick = {
                                val snap = buildSnapshot(target, GstConstants.STATUS_DRAFT, arnInput.trim(), notesInput.trim(), gstr1, gstr3b, cmp08, data.activeCompany?.id.orEmpty())
                                callbacks.onSaveReturnSnapshot(snap) {
                                    snackbarController.show("Saved ${target.returnType} snapshot as Draft", VanijyaSnackbarType.INFO)
                                    filingTarget = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        VanijyaButton(
                            text = "Mark Filed",
                            icon = Icons.Default.CheckCircle,
                            onClick = {
                                val snap = buildSnapshot(target, GstConstants.STATUS_FILED, arnInput.trim(), notesInput.trim(), gstr1, gstr3b, cmp08, data.activeCompany?.id.orEmpty())
                                callbacks.onSaveReturnSnapshot(snap) {
                                    snackbarController.show("Marked ${target.returnType} (${target.periodLabel}) Filed", VanijyaSnackbarType.SUCCESS)
                                    filingTarget = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = arnInput,
                    onValueChange = { arnInput = it.uppercase() },
                    label = { Text("ARN (Acknowledgement Reference Number)") },
                    placeholder = { Text("AA2711260012345") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Filing Note (optional)") },
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

private fun buildSnapshot(
    target: GstFilingDueItem,
    status: String,
    arn: String,
    notes: String,
    gstr1: Gstr1Report,
    gstr3b: Gstr3bReport,
    cmp08: Cmp08Report,
    companyId: String
): GstReturnSnapshotEntity {
    val now = System.currentTimeMillis()
    return when (target.returnType) {
        GstConstants.RETURN_GSTR1 -> GstReturnSnapshotEntity(
            id = "",
            companyId = companyId,
            periodKey = target.periodKey,
            periodLabel = target.periodLabel,
            returnType = target.returnType,
            status = status,
            arn = arn,
            filedDateMs = if (status == GstConstants.STATUS_FILED) now else 0L,
            taxableTotalPaise = gstr1.netOutwardTaxablePaise,
            cgstTotalPaise = gstr1.netOutwardTax.cgstPaise,
            sgstTotalPaise = gstr1.netOutwardTax.sgstPaise,
            igstTotalPaise = gstr1.netOutwardTax.igstPaise,
            cessTotalPaise = gstr1.netOutwardTax.cessPaise,
            notes = notes
        )
        GstConstants.RETURN_CMP08 -> GstReturnSnapshotEntity(
            id = "",
            companyId = companyId,
            periodKey = target.periodKey,
            periodLabel = target.periodLabel,
            returnType = target.returnType,
            status = status,
            arn = arn,
            filedDateMs = if (status == GstConstants.STATUS_FILED) now else 0L,
            taxableTotalPaise = cmp08.outwardTaxableTurnoverPaise,
            cgstTotalPaise = cmp08.cgstPayablePaise,
            sgstTotalPaise = cmp08.sgstPayablePaise,
            igstTotalPaise = cmp08.igstRcmPayablePaise,
            netCashPayablePaise = cmp08.totalTaxPayablePaise,
            notes = notes
        )
        else -> GstReturnSnapshotEntity(
            id = "",
            companyId = companyId,
            periodKey = target.periodKey,
            periodLabel = target.periodLabel,
            returnType = target.returnType,
            status = status,
            arn = arn,
            filedDateMs = if (status == GstConstants.STATUS_FILED) now else 0L,
            taxableTotalPaise = gstr3b.table31Rows.sumOf { it.taxablePaise },
            cgstTotalPaise = gstr3b.outputTax.cgstPaise,
            sgstTotalPaise = gstr3b.outputTax.sgstPaise,
            igstTotalPaise = gstr3b.outputTax.igstPaise,
            cessTotalPaise = gstr3b.outputTax.cessPaise,
            itcTotalPaise = gstr3b.netItcAvailable.totalPaise,
            netCashPayablePaise = gstr3b.taxPayable.totalNetCashPayablePaise,
            notes = notes
        )
    }
}
