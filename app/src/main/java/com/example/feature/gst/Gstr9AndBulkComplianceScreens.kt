package com.example.feature.gst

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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.database.GstSettingEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.SegmentedTabs
import com.example.core.designsystem.StatTile
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.model.EinvoiceEwayEngine
import com.example.core.model.Gstr9HelperEngine
import com.example.core.model.Money
import com.example.core.model.Step7A2Constants
import com.example.core.pdf.Step7A2GstExportEngine
import com.example.core.pdf.Step7A2GstReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue

/**
 * Step 7A-2 GSTR-9 Annual Data Helper screen (CA Helper — NOT a filing).
 * Arranged by GSTR-9 table numbers (4, 5, 6, 7, 9, 17, 18) with difference check
 * against saved monthly/quarterly snapshots, plus PDF & Excel exports.
 */
@Composable
fun Gstr9HelperScreen(
    fyStartYear: Int,
    setting: GstSettingEntity,
    data: GstScreenData,
    snackbarController: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val report = remember(
        fyStartYear,
        setting,
        data.transactions,
        data.txnLines,
        data.txnTaxLines,
        data.txnLinks,
        data.payments,
        data.expenses,
        data.gstReturnSnapshots
    ) {
        Gstr9HelperEngine.computeGstr9Helper(
            fyStartYear = fyStartYear,
            setting = setting,
            allTransactions = data.transactions,
            allTxnLines = data.txnLines,
            allTxnTaxLines = data.txnTaxLines,
            allTxnLinks = data.txnLinks,
            allPayments = data.payments,
            allExpenses = data.expenses,
            allSnapshots = data.gstReturnSnapshots
        )
    }

    var sectionFilter by remember { mutableStateOf("ALL") }

    GlassSubScreen(
        title = "GSTR-9 Data Helper",
        subtitle = "${report.fyLabel} • CA Working (Not a Filing)",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gst_gstr9_screen")) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "g9_sec",
                        label = when (sectionFilter) {
                            "OUTWARD" -> "Tables 4–5"
                            "ITC" -> "Tables 6–7"
                            "TAX" -> "Table 9"
                            "HSN_OUT" -> "Table 17 HSN"
                            "HSN_IN" -> "Table 18 HSN"
                            else -> "All Tables"
                        },
                        options = listOf(
                            FilterOption("ALL", "All GSTR-9 Tables"),
                            FilterOption("OUTWARD", "Tables 4–5 (Outward)"),
                            FilterOption("ITC", "Tables 6–7 (ITC)"),
                            FilterOption("TAX", "Table 9 (Tax Paid)"),
                            FilterOption("HSN_OUT", "Table 17 (HSN Outward)"),
                            FilterOption("HSN_IN", "Table 18 (HSN Inward)")
                        ),
                        selectedIds = setOf(sectionFilter),
                        defaultOptionId = "ALL",
                        testTag = "gstr9_section_filter"
                    ),
                    onSelectionChange = { ids -> sectionFilter = ids.firstOrNull() ?: "ALL" }
                )
                Spacer(modifier = Modifier.weight(1f))
                StatusChip(
                    text = if (report.isReconciledWithSnapshots) "Matches Snapshots" else "Diff vs Snapshots",
                    color = if (report.isReconciledWithSnapshots) EmeraldPrimary else AmberSale
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    GstDisclaimerBanner(text = Step7A2Constants.DISCLAIMER_GSTR9)
                }

                // KPI Summary
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile(
                            title = "Outward Taxable",
                            amount = Money(report.totalOutwardTaxablePaise),
                            icon = Icons.Default.Percent,
                            accentColor = AmberSale,
                            masked = data.hideAmounts,
                            decimals = data.decimals,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            title = "ITC Availed",
                            amount = Money(report.totalItcAvailedPaise),
                            icon = Icons.Default.CheckCircle,
                            accentColor = PurchaseBlue,
                            masked = data.hideAmounts,
                            decimals = data.decimals,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Snapshot Difference Check Card
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("gstr9_snapshot_diff_card"),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Books vs Filed Snapshots Check",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "1:${report.gstr1SnapshotsCount} • 3B:${report.gstr3bSnapshotsCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            report.snapshotComparisonRows.forEach { d ->
                                GstKeyValueLine(
                                    label = d.metricLabel,
                                    value = if (d.isMatched) "Matched" else "Diff ${gstFormatMoney(d.diffPaise, data.hideAmounts, data.decimals)}",
                                    valueColor = if (d.isMatched) EmeraldPrimary else CoralError,
                                    boldValue = !d.isMatched
                                )
                            }
                        }
                    }
                }

                if (sectionFilter == "ALL" || sectionFilter == "OUTWARD") {
                    item {
                        Gstr9TableCard("Part II — Tables 4 & 5 (Outward Supplies)", report.table4OutwardTaxable + report.table5OutwardExempt, data.hideAmounts, data.decimals)
                    }
                }
                if (sectionFilter == "ALL" || sectionFilter == "ITC") {
                    item {
                        Gstr9TableCard("Part III — Tables 6 & 7 (ITC Availed & Reversed)", report.table6ItcAvailed + report.table7ItcReversed, data.hideAmounts, data.decimals)
                    }
                }
                if (sectionFilter == "ALL" || sectionFilter == "TAX") {
                    item {
                        Gstr9TableCard("Part IV — Table 9 (Tax Payable & Paid)", report.table9TaxPaid, data.hideAmounts, data.decimals)
                    }
                }
                if (sectionFilter == "ALL" || sectionFilter == "HSN_OUT") {
                    item {
                        Gstr9HsnCard("Part VI — Table 17 (HSN Outward Summary)", report.table17HsnOutward, data.hideAmounts, data.decimals)
                    }
                }
                if (sectionFilter == "ALL" || sectionFilter == "HSN_IN") {
                    item {
                        Gstr9HsnCard("Part VI — Table 18 (HSN Inward Summary)", report.table18HsnInward, data.hideAmounts, data.decimals)
                    }
                }
            }

            BottomActionBar {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VanijyaButton(
                        text = "Export PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = {
                            val spec = Step7A2GstReportPdfGenerators.buildGstr9HelperSpec(report)
                            val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, spec, data.pdfPrintSettings)
                            VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share GSTR-9 Helper PDF")
                            snackbarController.show("GSTR-9 Helper PDF ready", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "gstr9_export_pdf_btn"
                    )
                    VanijyaButton(
                        text = "Export Excel",
                        icon = Icons.Default.TableChart,
                        isOutlined = true,
                        onClick = {
                            val spec = Step7A2GstReportPdfGenerators.buildGstr9HelperSpec(report)
                            val xlsx = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, data.activeCompany, spec)
                            VanijyaPdfPrintAndShareHelper.shareFile(context, xlsx, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Share GSTR-9 Helper Excel")
                            snackbarController.show("GSTR-9 Helper Excel ready", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "gstr9_export_excel_btn"
                    )
                }
            }
        }
    }
}

@Composable
private fun Gstr9TableCard(
    title: String,
    rows: List<com.example.core.model.Gstr9TableRow>,
    hideAmounts: Boolean,
    decimals: Int
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            rows.forEachIndexed { idx, r ->
                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${r.tableNo} • ${r.description}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (r.taxablePaise != 0L) {
                        GstKeyValueLine("Taxable", gstFormatMoney(r.taxablePaise, hideAmounts, decimals))
                    }
                    GstKeyValueLine(
                        "Tax (I / C / S)",
                        "${gstFormatMoney(r.igstPaise, hideAmounts, decimals)} / ${gstFormatMoney(r.cgstPaise, hideAmounts, decimals)} / ${gstFormatMoney(r.sgstPaise, hideAmounts, decimals)}"
                    )
                }
            }
        }
    }
}

@Composable
private fun Gstr9HsnCard(
    title: String,
    rows: List<com.example.core.model.Gstr9HsnRow>,
    hideAmounts: Boolean,
    decimals: Int
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            if (rows.isEmpty()) {
                Text(
                    text = "No HSN lines recorded in this financial year.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                rows.forEachIndexed { idx, r ->
                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    GstKeyValueLine(
                        label = "HSN ${r.hsnCode} (${r.totalQty} ${r.uqc} @ ${gstFormatRate(r.rateBps)})",
                        value = "${gstFormatMoney(r.taxablePaise, hideAmounts, decimals)} | Tax ${gstFormatMoney(r.totalTaxPaise, hideAmounts, decimals)}"
                    )
                }
            }
        }
    }
}

/**
 * Step 7A-2 Bulk E-Invoice & E-Way Bill Export Hub inside GST Hub.
 */
@Composable
fun EinvoiceEwayHubScreen(
    periodLabel: String,
    periodStartMs: Long,
    periodEndMs: Long,
    setting: GstSettingEntity,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val einvoiceMap = remember(data.einvoiceInfos) { data.einvoiceInfos.associateBy { it.txnId } }
    val ewayMap = remember(data.ewayInfos) { data.ewayInfos.associateBy { it.txnId } }
    val linesByTxn = remember(data.txnLines) { data.txnLines.filter { !it.isDeleted }.groupBy { it.txnId } }
    val partiesById = remember(data.parties) { data.parties.associateBy { it.id } }

    val periodTxns = remember(data.transactions, periodStartMs, periodEndMs) {
        data.transactions.filter { !it.isDeleted && !it.status.equals("Cancelled", true) && it.txnDate in periodStartMs..periodEndMs }
    }
    val einvoiceTxns = remember(periodTxns, setting) {
        periodTxns.filter { EinvoiceEwayEngine.isEinvoiceEligible(setting, it) }
    }
    val ewayTxns = remember(periodTxns) {
        periodTxns.filter { EinvoiceEwayEngine.supportsEwayBill(it) }
    }

    GlassSubScreen(
        title = "E-Invoice & E-Way Bill",
        subtitle = "$periodLabel • Offline Bulk JSON / ZIP",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gst_einvoice_eway_hub_screen")) {
            SegmentedTabs(
                tabs = listOf("E-Invoice (${einvoiceTxns.size})", "E-Way Bill (${ewayTxns.size})"),
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedTab == 0) {
                    if (!setting.eInvoiceApplicable) {
                        item {
                            VanijyaEmptyState(
                                icon = Icons.Default.QrCode2,
                                title = "E-invoice switch is off",
                                description = "Enable \"E-invoice applicable\" in GST Details to generate IRP JSON files and track IRN & Signed QR codes."
                            )
                        }
                    } else if (einvoiceTxns.isEmpty()) {
                        item {
                            VanijyaEmptyState(
                                icon = Icons.Default.QrCode2,
                                title = "No eligible B2B / Export invoices",
                                description = "B2B tax invoices, exports, and credit/debit notes in $periodLabel appear here."
                            )
                        }
                    } else {
                        items(einvoiceTxns, key = { it.id }) { txn ->
                            val info = einvoiceMap[txn.id]
                            val status = EinvoiceEwayEngine.resolveEinvoiceStatus(info)
                            val color = when (status) {
                                Step7A2Constants.EINVOICE_IRN_ADDED -> EmeraldPrimary
                                Step7A2Constants.EINVOICE_JSON_EXPORTED -> PurchaseBlue
                                else -> AmberSale
                            }
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${txn.docNumber} • ${txn.partyName}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${gstFormatDate(txn.txnDate)} • ${gstFormatMoney(txn.grandTotalPaise, data.hideAmounts, data.decimals)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusChip(text = Step7A2Constants.einvoiceStatusLabel(status), color = color)
                                }
                            }
                        }
                    }
                } else {
                    if (ewayTxns.isEmpty()) {
                        item {
                            VanijyaEmptyState(
                                icon = Icons.Default.LocalShipping,
                                title = "No invoices or challans in period",
                                description = "Invoices and Delivery Challans in $periodLabel appear here for bulk E-Way JSON export."
                            )
                        }
                    } else {
                        items(ewayTxns, key = { it.id }) { txn ->
                            val ew = ewayMap[txn.id]
                            val warn = EinvoiceEwayEngine.isEwayRequiredWarning(setting, txn, ew)
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 16.dp,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${txn.docNumber} • ${txn.partyName}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ew?.ewayBillNo?.takeIf { it.isNotBlank() }?.let { "EWB: $it • Valid ${gstFormatDate(ew.validUntilMs)}" }
                                                ?: "${gstFormatDate(txn.txnDate)} • ${gstFormatMoney(txn.grandTotalPaise, data.hideAmounts, data.decimals)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusChip(
                                        text = when {
                                            ew?.ewayBillNo?.isNotBlank() == true -> "EWB Added"
                                            warn -> "E-way required"
                                            else -> "Optional"
                                        },
                                        color = when {
                                            ew?.ewayBillNo?.isNotBlank() == true -> EmeraldPrimary
                                            warn -> CoralError
                                            else -> PurchaseBlue
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            BottomActionBar {
                if (selectedTab == 0) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VanijyaButton(
                            text = "Bulk JSON",
                            icon = Icons.Default.FileUpload,
                            enabled = einvoiceTxns.isNotEmpty(),
                            onClick = {
                                val res = Step7A2GstExportEngine.exportBulkEinvoice(
                                    context, data.activeCompany, setting, einvoiceTxns, linesByTxn, partiesById, false, periodLabel
                                )
                                callbacks.onRecordExportLog(
                                    GstExportLogEntity(
                                        id = "",
                                        companyId = data.activeCompany?.id.orEmpty(),
                                        periodKey = periodLabel,
                                        periodLabel = periodLabel,
                                        returnType = "EINVOICE_BULK",
                                        exportFormat = "JSON",
                                        schemaVersion = res.schemaVersion,
                                        fileName = res.fileName,
                                        recordCount = res.recordCount
                                    )
                                ) {}
                                VanijyaPdfPrintAndShareHelper.shareFile(context, res.file, "application/json", "Share Bulk E-Invoice JSON")
                                snackbarController.show("Exported ${res.recordCount} e-invoices to JSON", VanijyaSnackbarType.SUCCESS)
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "bulk_einvoice_json_btn"
                        )
                        VanijyaButton(
                            text = "Bulk ZIP",
                            icon = Icons.Default.Archive,
                            isOutlined = true,
                            enabled = einvoiceTxns.isNotEmpty(),
                            onClick = {
                                val res = Step7A2GstExportEngine.exportBulkEinvoice(
                                    context, data.activeCompany, setting, einvoiceTxns, linesByTxn, partiesById, true, periodLabel
                                )
                                VanijyaPdfPrintAndShareHelper.shareFile(context, res.file, "application/zip", "Share Bulk E-Invoice ZIP")
                                snackbarController.show("Exported ${res.recordCount} e-invoices to ZIP", VanijyaSnackbarType.SUCCESS)
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "bulk_einvoice_zip_btn"
                        )
                    }
                } else {
                    VanijyaButton(
                        text = "Export Bulk E-Way JSON",
                        icon = Icons.Default.FileUpload,
                        enabled = ewayTxns.isNotEmpty(),
                        onClick = {
                            val entries = ewayTxns.map { t ->
                                val ew = ewayMap[t.id] ?: com.example.core.database.EwayInfoEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    txnId = t.id,
                                    docNumber = t.docNumber,
                                    fromPlace = setting.stateName,
                                    fromStateCode = setting.stateCode,
                                    toPlace = t.placeOfSupplyStateName,
                                    toStateCode = t.placeOfSupplyStateCode,
                                    distanceKm = 50
                                )
                                Triple(t, ew, linesByTxn[t.id].orEmpty())
                            }
                            val res = Step7A2GstExportEngine.exportEwayBulkJson(
                                context, data.activeCompany, setting, entries, partiesById, periodLabel
                            )
                            VanijyaPdfPrintAndShareHelper.shareFile(context, res.file, "application/json", "Share Bulk E-Way JSON")
                            snackbarController.show("Exported ${res.recordCount} E-Way bills to JSON", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "bulk_eway_json_btn"
                    )
                }
            }
        }
    }
}
