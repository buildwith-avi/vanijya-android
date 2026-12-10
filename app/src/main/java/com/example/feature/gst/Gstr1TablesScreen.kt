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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.model.GstConstants
import com.example.core.model.GstValidationSummary
import com.example.core.model.Gstr1Report
import com.example.core.model.Gstr1TableId
import com.example.core.pdf.Step7A1GstReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary

/**
 * GSTR-1 Table Explorer covering Tables 4, 5, 6, 7, 8, 9, 9B, 11, 12-B2B, 12-B2C & 13.
 * Compact dropdown table switcher, single-line Ready / Has issues StatusChip,
 * source document drill-down, HSN B2B+B2C reconciliation, and PDF/Excel/CSV export.
 */
@Composable
fun Gstr1TablesScreen(
    gstr1: Gstr1Report,
    validation: GstValidationSummary,
    selectedTable: Gstr1TableId,
    onSelectTable: (Gstr1TableId) -> Unit,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onOpenValidation: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var drilldownTitle by remember { mutableStateOf<String?>(null) }
    var drilldownTxnIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val txnById = remember(data.transactions) { data.transactions.associateBy { it.id } }
    val tableHasIssues = remember(validation, selectedTable) {
        validation.hasIssuesForTable(selectedTable.code)
    }

    val tableOptions = remember(gstr1) {
        Gstr1TableId.entries.map { tbl ->
            val cnt = when (tbl) {
                Gstr1TableId.TABLE_4_B2B -> gstr1.table4B2bRows.size
                Gstr1TableId.TABLE_5_B2CL -> gstr1.table5B2clRows.size
                Gstr1TableId.TABLE_6_EXPORTS -> gstr1.table6ExportRows.size
                Gstr1TableId.TABLE_7_B2CS -> gstr1.table7B2csRows.size
                Gstr1TableId.TABLE_8_NIL -> gstr1.table8NilExemptRows.count { it.totalPaise > 0L }
                Gstr1TableId.TABLE_9_AMEND -> gstr1.table9AmendmentRows.size
                Gstr1TableId.TABLE_9B_CDN -> gstr1.table9bCdnrRows.size + gstr1.table9bCdnurRows.size
                Gstr1TableId.TABLE_11_ADVANCES -> gstr1.table11AdvanceRows.size
                Gstr1TableId.TABLE_12_HSN_B2B -> gstr1.table12HsnB2bRows.size
                Gstr1TableId.TABLE_12_HSN_B2C -> gstr1.table12HsnB2cRows.size
                Gstr1TableId.TABLE_13_DOCS -> gstr1.table13DocSeriesRows.size
            }
            FilterOption(id = tbl.name, label = tbl.shortTitle, count = cnt)
        }
    }

    GlassSubScreen(
        title = "GSTR-1 Tables",
        subtitle = "${gstr1.period.label} • ${gstr1.period.fyLabel}",
        onBack = onBack,
        scrollable = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .testTag("gstr1_tables_screen")
        ) {
            // Compact Table Dropdown Picker + Ready / Has issues chip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "gstr1_table",
                        label = selectedTable.shortTitle,
                        options = tableOptions,
                        selectedIds = setOf(selectedTable.name),
                        defaultOptionId = selectedTable.name,
                        testTag = "gstr1_table_dropdown"
                    ),
                    onSelectionChange = { ids ->
                        ids.firstOrNull()?.let { name ->
                            runCatching { Gstr1TableId.valueOf(name) }.getOrNull()?.let(onSelectTable)
                        }
                    }
                )
                if (selectedTable == Gstr1TableId.TABLE_12_HSN_B2B || selectedTable == Gstr1TableId.TABLE_12_HSN_B2C) {
                    val other = if (selectedTable == Gstr1TableId.TABLE_12_HSN_B2B) Gstr1TableId.TABLE_12_HSN_B2C else Gstr1TableId.TABLE_12_HSN_B2B
                    StatusChip(
                        text = if (selectedTable == Gstr1TableId.TABLE_12_HSN_B2B) "B2C" else "B2B",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { onSelectTable(other) }
                            .testTag("gstr1_hsn_segment_toggle")
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                StatusChip(
                    text = if (tableHasIssues) "Has issues" else "Ready",
                    color = if (tableHasIssues) CoralError else EmeraldPrimary,
                    modifier = Modifier
                        .clickable { onOpenValidation() }
                        .testTag("gstr1_table_status_chip")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Active Table Header & Totals Card
                item {
                    Gstr1TableHeaderSummaryCard(
                        gstr1 = gstr1,
                        table = selectedTable,
                        hideAmounts = data.hideAmounts,
                        decimals = data.decimals
                    )
                }

                // HSN Reconciliation Banner for Table 12-B2B / 12-B2C
                if (selectedTable == Gstr1TableId.TABLE_12_HSN_B2B || selectedTable == Gstr1TableId.TABLE_12_HSN_B2C) {
                    item {
                        val recon = gstr1.table12Reconciliation
                        val accent = if (recon.isReconciled) EmeraldPrimary else CoralError
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gstr1_hsn_reconciliation_card"),
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (recon.isReconciled) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                            contentDescription = "HSN reconciliation",
                                            tint = accent
                                        )
                                        Text(
                                            text = "HSN Reconciliation (12-B2B + 12-B2C)",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    StatusChip(
                                        text = if (recon.isReconciled) "Matched" else "Mismatch",
                                        color = accent
                                    )
                                }
                                GstKeyValueLine("12-B2B Taxable", gstFormatMoney(recon.hsnB2bTaxablePaise, data.hideAmounts, data.decimals))
                                GstKeyValueLine("12-B2C Taxable", gstFormatMoney(recon.hsnB2cTaxablePaise, data.hideAmounts, data.decimals))
                                GstKeyValueLine("Combined HSN Taxable", gstFormatMoney(recon.hsnTotalTaxablePaise, data.hideAmounts, data.decimals), boldValue = true)
                                GstKeyValueLine("Net Outward Tables (4–9B)", gstFormatMoney(recon.tablesNetTaxablePaise, data.hideAmounts, data.decimals))
                                if (!recon.isReconciled) {
                                    GstKeyValueLine(
                                        "Difference",
                                        gstFormatMoney(recon.taxableDiffPaise, data.hideAmounts, data.decimals),
                                        valueColor = CoralError,
                                        boldValue = true
                                    )
                                }
                            }
                        }
                    }
                }

                // Table Body Items
                when (selectedTable) {
                    Gstr1TableId.TABLE_4_B2B -> {
                        if (gstr1.table4B2bGroups.isEmpty()) {
                            item { Gstr1EmptyTableCard("No B2B invoices in ${gstr1.period.label}.") }
                        } else {
                            items(gstr1.table4B2bGroups, key = { it.customerGstin }) { grp ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("gstr1_b2b_group_${grp.customerGstin}"),
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = grp.customerName,
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "GSTIN: ${grp.customerGstin}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusChip(
                                                text = "${grp.invoices.distinctBy { it.txnId }.size} inv",
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        grp.invoices.forEachIndexed { idx, inv ->
                                            if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { callbacks.onOpenTransaction(inv.txnId) }
                                                    .padding(vertical = 4.dp),
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "${inv.invoiceNo} • ${gstFormatDate(inv.invoiceDateMs)}",
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "POS ${inv.posStateCode} • ${gstFormatRate(inv.taxRateBps)}${if (inv.isReverseCharge) " • RCM" else ""}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                GstKeyValueLine(
                                                    "Taxable ${gstFormatMoney(inv.taxablePaise, data.hideAmounts, data.decimals)}",
                                                    "Tax ${gstFormatMoney(inv.cgstPaise + inv.sgstPaise + inv.igstPaise + inv.cessPaise, data.hideAmounts, data.decimals)}"
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        GstKeyValueLine(
                                            "Party Total (Invoice Value)",
                                            gstFormatMoney(grp.totalInvoiceValuePaise, data.hideAmounts, data.decimals),
                                            valueColor = MaterialTheme.colorScheme.primary,
                                            boldValue = true
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_5_B2CL -> {
                        if (gstr1.table5B2clRows.isEmpty()) {
                            item { Gstr1EmptyTableCard("No Inter-state B2C Large invoices above ${gstFormatMoney(gstr1.setting.b2clThresholdPaise, data.hideAmounts, 0)}.") }
                        } else {
                            items(gstr1.table5B2clRows, key = { "${it.txnId}_${it.taxRateBps}" }) { row ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { callbacks.onOpenTransaction(row.txnId) },
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(row.invoiceNo, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            StatusChip(text = "POS ${row.posStateCode}", color = AmberSale)
                                        }
                                        Text("${gstFormatDate(row.invoiceDateMs)} • ${row.posStateName} • ${gstFormatRate(row.taxRateBps)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        GstKeyValueLine("Taxable", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                        GstKeyValueLine("IGST", gstFormatMoney(row.igstPaise, data.hideAmounts, data.decimals))
                                        GstKeyValueLine("Invoice Value", gstFormatMoney(row.invoiceValuePaise, data.hideAmounts, data.decimals), boldValue = true)
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_6_EXPORTS -> {
                        if (gstr1.table6ExportRows.isEmpty()) {
                            item { Gstr1EmptyTableCard("No Export or SEZ invoices in ${gstr1.period.label}.") }
                        } else {
                            items(gstr1.table6ExportRows, key = { "${it.txnId}_${it.taxRateBps}" }) { row ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { callbacks.onOpenTransaction(row.txnId) },
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(row.invoiceNo, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            StatusChip(text = row.exportType, color = MaterialTheme.colorScheme.primary)
                                        }
                                        Text(
                                            text = "Shipping Bill: ${row.shippingBillNo.ifBlank { "Optional / Not entered" }} • ${gstFormatDate(row.invoiceDateMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        GstKeyValueLine("Taxable", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                        GstKeyValueLine("IGST", gstFormatMoney(row.igstPaise, data.hideAmounts, data.decimals), boldValue = true)
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_7_B2CS -> {
                        if (gstr1.table7B2csRows.isEmpty()) {
                            item { Gstr1EmptyTableCard("No B2C Small supplies in ${gstr1.period.label}.") }
                        } else {
                            items(gstr1.table7B2csRows, key = { "${it.supplyType}_${it.posStateCode}_${it.taxRateBps}" }) { row ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            drilldownTitle = "B2CS • ${row.posStateCode} ${row.posStateName} (${gstFormatRate(row.taxRateBps)})"
                                            drilldownTxnIds = row.sourceTxnIds
                                        },
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${row.posStateCode} – ${row.posStateName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            StatusChip(text = "${row.supplyType} • ${gstFormatRate(row.taxRateBps)}", color = MaterialTheme.colorScheme.primary)
                                        }
                                        GstKeyValueLine("Taxable", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                        if (row.supplyType == "INTER") {
                                            GstKeyValueLine("IGST", gstFormatMoney(row.igstPaise, data.hideAmounts, data.decimals), boldValue = true)
                                        } else {
                                            GstKeyValueLine("CGST + SGST", "${gstFormatMoney(row.cgstPaise, data.hideAmounts, data.decimals)} + ${gstFormatMoney(row.sgstPaise, data.hideAmounts, data.decimals)}", boldValue = true)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_8_NIL -> {
                        items(gstr1.table8NilExemptRows, key = { it.bucketCode }) { row ->
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = row.sourceTxnIds.isNotEmpty()) {
                                        drilldownTitle = row.description
                                        drilldownTxnIds = row.sourceTxnIds
                                    },
                                cornerRadius = 18.dp,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(row.description, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    GstKeyValueLine("Nil Rated", gstFormatMoney(row.nilRatedPaise, data.hideAmounts, data.decimals))
                                    GstKeyValueLine("Exempted", gstFormatMoney(row.exemptPaise, data.hideAmounts, data.decimals))
                                    GstKeyValueLine("Non-GST", gstFormatMoney(row.nonGstPaise, data.hideAmounts, data.decimals))
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_9_AMEND -> {
                        if (gstr1.table9AmendmentRows.isEmpty()) {
                            item { Gstr1EmptyTableCard("No amended invoices recorded in ${gstr1.period.label}.") }
                        } else {
                            items(gstr1.table9AmendmentRows, key = { it.txnId }) { row ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { callbacks.onOpenTransaction(row.txnId) },
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("${row.originalDocNo} → ${row.revisedDocNo}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text("${row.partyName} • ${row.partyGstin.ifBlank { "URD" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        GstKeyValueLine("Revised Taxable", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                        GstKeyValueLine("Revised Tax", gstFormatMoney(row.totalTaxPaise, data.hideAmounts, data.decimals), boldValue = true)
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_9B_CDN -> {
                        val allCdn = gstr1.table9bCdnrRows + gstr1.table9bCdnurRows
                        if (allCdn.isEmpty()) {
                            item { Gstr1EmptyTableCard("No Credit or Debit Notes in ${gstr1.period.label}.") }
                        } else {
                            items(allCdn, key = { "${it.txnId}_${it.taxRateBps}" }) { row ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { callbacks.onOpenTransaction(row.txnId) },
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("${row.noteNumber} • ${row.partyName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            StatusChip(
                                                text = if (row.isRegistered) "CDNR (${row.noteType})" else "CDNUR (${row.noteType})",
                                                color = if (row.noteType == "C") CoralError else EmeraldPrimary
                                            )
                                        }
                                        Text(
                                            text = "Orig Inv: ${row.originalInvoiceNo.ifBlank { "Missing link!" }} • ${gstFormatDate(row.noteDateMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (row.originalInvoiceNo.isBlank()) CoralError else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        GstKeyValueLine("Taxable (${gstFormatRate(row.taxRateBps)})", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                        GstKeyValueLine("Total Tax", gstFormatMoney(row.cgstPaise + row.sgstPaise + row.igstPaise + row.cessPaise, data.hideAmounts, data.decimals), boldValue = true)
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_11_ADVANCES -> {
                        if (gstr1.table11AdvanceRows.isEmpty()) {
                            item { Gstr1EmptyTableCard("No unallocated advances received or adjusted in ${gstr1.period.label}.") }
                        } else {
                            items(gstr1.table11AdvanceRows, key = { "${it.paymentId}_${it.kind}" }) { row ->
                                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("POS ${row.posStateCode} – ${row.posStateName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            StatusChip(text = row.kind, color = MaterialTheme.colorScheme.primary)
                                        }
                                        GstKeyValueLine("Gross Advance", gstFormatMoney(row.grossAdvancePaise, data.hideAmounts, data.decimals), boldValue = true)
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_12_HSN_B2B, Gstr1TableId.TABLE_12_HSN_B2C -> {
                        val hsnList = if (selectedTable == Gstr1TableId.TABLE_12_HSN_B2B) gstr1.table12HsnB2bRows else gstr1.table12HsnB2cRows
                        if (hsnList.isEmpty()) {
                            item { Gstr1EmptyTableCard("No ${if (selectedTable == Gstr1TableId.TABLE_12_HSN_B2B) "B2B" else "B2C"} HSN rows in ${gstr1.period.label}.") }
                        } else {
                            items(hsnList, key = { "${it.segment}_${it.hsnCode}_${it.uqc}_${it.taxRateBps}" }) { row ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            drilldownTitle = "HSN ${row.hsnCode} (${row.segment})"
                                            drilldownTxnIds = row.sourceTxnIds
                                        },
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("HSN ${row.hsnCode}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                            StatusChip(text = "${row.segment} • ${gstFormatRate(row.taxRateBps)}", color = MaterialTheme.colorScheme.primary)
                                        }
                                        Text("${row.description} • Qty ${row.totalQty} ${row.uqc}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        GstKeyValueLine("Taxable", gstFormatMoney(row.taxablePaise, data.hideAmounts, data.decimals))
                                        GstKeyValueLine("CGST / SGST / IGST", "${gstFormatMoney(row.cgstPaise, data.hideAmounts, data.decimals)} / ${gstFormatMoney(row.sgstPaise, data.hideAmounts, data.decimals)} / ${gstFormatMoney(row.igstPaise, data.hideAmounts, data.decimals)}")
                                    }
                                }
                            }
                        }
                    }

                    Gstr1TableId.TABLE_13_DOCS -> {
                        if (gstr1.table13DocSeriesRows.isEmpty()) {
                            item { Gstr1EmptyTableCard("No documents issued in ${gstr1.period.label}.") }
                        } else {
                            items(gstr1.table13DocSeriesRows, key = { "${it.docTypeKey}_${it.seriesPrefix}_${it.firstDocNo}" }) { row ->
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            drilldownTitle = "${row.natureOfDocument} (${row.seriesPrefix.ifBlank { "Series" }})"
                                            drilldownTxnIds = row.sourceTxnIds
                                        },
                                    cornerRadius = 18.dp,
                                    contentPadding = PaddingValues(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(row.natureOfDocument, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        GstKeyValueLine("Range", "${row.firstDocNo} → ${row.lastDocNo}")
                                        GstKeyValueLine("Issued / Cancelled / Net", "${row.totalIssued} / ${row.cancelledCount} / ${row.netIssued}", boldValue = true)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    GstDisclaimerBanner()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // Pinned BottomActionBar for Per-Table PDF / Excel / CSV Export
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VanijyaButton(
                        text = "PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = {
                            val spec = Step7A1GstReportPdfGenerators.buildGstr1TableSpec(gstr1, selectedTable)
                            val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, spec, data.pdfPrintSettings)
                            VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share ${selectedTable.shortTitle} PDF")
                            callbacks.onRecordExportLog(
                                GstExportLogEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    periodKey = gstr1.period.periodKey,
                                    periodLabel = gstr1.period.label,
                                    returnType = "GSTR1_${selectedTable.code}",
                                    exportFormat = "PDF",
                                    schemaVersion = gstr1.setting.gstr1SchemaVersion,
                                    fileName = pdf.file.name,
                                    recordCount = spec.rows.size,
                                    errorCount = validation.errorCount,
                                    warningCount = validation.warningCount
                                )
                            ) {}
                            snackbarController.show("Exported ${selectedTable.shortTitle} PDF", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f).testTag("gstr1_export_pdf_btn")
                    )
                    VanijyaButton(
                        text = "Excel",
                        icon = Icons.Default.TableChart,
                        isOutlined = true,
                        onClick = {
                            val spec = Step7A1GstReportPdfGenerators.buildGstr1TableSpec(gstr1, selectedTable)
                            val file = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, data.activeCompany, spec)
                            VanijyaReportSpreadsheetExporter.shareExcel(context, file, "Share ${selectedTable.shortTitle} Excel")
                            callbacks.onRecordExportLog(
                                GstExportLogEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    periodKey = gstr1.period.periodKey,
                                    periodLabel = gstr1.period.label,
                                    returnType = "GSTR1_${selectedTable.code}",
                                    exportFormat = "XLSX",
                                    schemaVersion = gstr1.setting.gstr1SchemaVersion,
                                    fileName = file.name,
                                    recordCount = spec.rows.size,
                                    errorCount = validation.errorCount,
                                    warningCount = validation.warningCount
                                )
                            ) {}
                            snackbarController.show("Exported ${selectedTable.shortTitle} Excel", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f).testTag("gstr1_export_xlsx_btn")
                    )
                    VanijyaButton(
                        text = "CSV",
                        icon = Icons.Default.Description,
                        isOutlined = true,
                        onClick = {
                            val spec = Step7A1GstReportPdfGenerators.buildGstr1TableSpec(gstr1, selectedTable)
                            val file = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
                            VanijyaReportSpreadsheetExporter.shareCsv(context, file, "Share ${selectedTable.shortTitle} CSV")
                            callbacks.onRecordExportLog(
                                GstExportLogEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    periodKey = gstr1.period.periodKey,
                                    periodLabel = gstr1.period.label,
                                    returnType = "GSTR1_${selectedTable.code}",
                                    exportFormat = "CSV",
                                    schemaVersion = gstr1.setting.gstr1SchemaVersion,
                                    fileName = file.name,
                                    recordCount = spec.rows.size,
                                    errorCount = validation.errorCount,
                                    warningCount = validation.warningCount
                                )
                            ) {}
                            snackbarController.show("Exported ${selectedTable.shortTitle} CSV", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f).testTag("gstr1_export_csv_btn")
                    )
                }
            }
        }
    }

    if (drilldownTitle != null) {
        val docs = drilldownTxnIds.mapNotNull { txnById[it] }
        GstSourceDocumentsSheet(
            title = drilldownTitle.orEmpty(),
            subtitle = "${docs.size} source document(s)",
            transactions = docs,
            expenses = emptyList(),
            hideAmounts = data.hideAmounts,
            decimals = data.decimals,
            onOpenTransaction = callbacks.onOpenTransaction,
            onOpenExpense = callbacks.onOpenExpense,
            onDismiss = { drilldownTitle = null }
        )
    }
}

@Composable
private fun Gstr1TableHeaderSummaryCard(
    gstr1: Gstr1Report,
    table: Gstr1TableId,
    hideAmounts: Boolean,
    decimals: Int
) {
    val (taxable, tax, countLabel) = when (table) {
        Gstr1TableId.TABLE_4_B2B -> Triple(
            gstr1.table4B2bRows.sumOf { it.taxablePaise },
            gstr1.table4B2bRows.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise },
            "${gstr1.table4B2bGroups.size} parties • ${gstr1.table4B2bRows.size} rate rows"
        )
        Gstr1TableId.TABLE_5_B2CL -> Triple(
            gstr1.table5B2clRows.sumOf { it.taxablePaise },
            gstr1.table5B2clRows.sumOf { it.igstPaise + it.cessPaise },
            "${gstr1.table5B2clRows.size} large B2C rows"
        )
        Gstr1TableId.TABLE_6_EXPORTS -> Triple(
            gstr1.table6ExportRows.sumOf { it.taxablePaise },
            gstr1.table6ExportRows.sumOf { it.igstPaise + it.cessPaise },
            "${gstr1.table6ExportRows.size} export / SEZ rows"
        )
        Gstr1TableId.TABLE_7_B2CS -> Triple(
            gstr1.table7B2csRows.sumOf { it.taxablePaise },
            gstr1.table7B2csRows.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise },
            "${gstr1.table7B2csRows.size} state/rate groups"
        )
        Gstr1TableId.TABLE_8_NIL -> Triple(
            gstr1.table8NilExemptRows.sumOf { it.totalPaise },
            0L,
            "Nil, Exempt & Non-GST"
        )
        Gstr1TableId.TABLE_9_AMEND -> Triple(
            gstr1.table9AmendmentRows.sumOf { it.taxablePaise },
            gstr1.table9AmendmentRows.sumOf { it.totalTaxPaise },
            "${gstr1.table9AmendmentRows.size} amendments"
        )
        Gstr1TableId.TABLE_9B_CDN -> {
            val all = gstr1.table9bCdnrRows + gstr1.table9bCdnurRows
            Triple(
                all.sumOf { it.taxablePaise },
                all.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise },
                "CDNR: ${gstr1.table9bCdnrRows.size} • CDNUR: ${gstr1.table9bCdnurRows.size}"
            )
        }
        Gstr1TableId.TABLE_11_ADVANCES -> Triple(
            gstr1.table11AdvanceRows.sumOf { it.grossAdvancePaise },
            gstr1.table11AdvanceRows.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise },
            "${gstr1.table11AdvanceRows.size} advance rows"
        )
        Gstr1TableId.TABLE_12_HSN_B2B -> Triple(
            gstr1.table12HsnB2bRows.sumOf { it.taxablePaise },
            gstr1.table12HsnB2bRows.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise },
            "${gstr1.table12HsnB2bRows.size} B2B HSN codes (${GstConstants.requiredHsnDigits(gstr1.setting)} digits)"
        )
        Gstr1TableId.TABLE_12_HSN_B2C -> Triple(
            gstr1.table12HsnB2cRows.sumOf { it.taxablePaise },
            gstr1.table12HsnB2cRows.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise },
            "${gstr1.table12HsnB2cRows.size} B2C HSN codes (${GstConstants.requiredHsnDigits(gstr1.setting)} digits)"
        )
        Gstr1TableId.TABLE_13_DOCS -> Triple(
            0L,
            0L,
            "${gstr1.table13DocSeriesRows.sumOf { it.netIssued }} net issued (${gstr1.table13DocSeriesRows.sumOf { it.cancelledCount }} cancelled)"
        )
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = table.fullTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = countLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (table != Gstr1TableId.TABLE_13_DOCS) {
                GstKeyValueLine("Taxable / Base Total", gstFormatMoney(taxable, hideAmounts, decimals), boldValue = true)
                GstKeyValueLine("Tax Total", gstFormatMoney(tax, hideAmounts, decimals), valueColor = MaterialTheme.colorScheme.primary, boldValue = true)
            }
        }
    }
}

@Composable
private fun Gstr1EmptyTableCard(message: String) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
