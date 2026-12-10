package com.example.feature.gst

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.GstSettingEntity
import com.example.core.database.Gstr2bRowEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.SegmentedTabs
import com.example.core.designsystem.StatTile
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.GstPeriod
import com.example.core.model.Gstr2bReconciliationEngine
import com.example.core.model.Money
import com.example.core.model.Step7A2Constants
import com.example.core.pdf.Step7A2GstReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary

/**
 * Step 7A-2 Offline GSTR-2B Reconciliation screen.
 * Imports user-downloaded JSON / Excel (.xlsx) / CSV via zero-permission SAF picker,
 * matches against Purchase Bills using normalized invoice numbers, date window & amount tolerance,
 * displays 4 tabs (Matched, Mismatch, Portal only, Books only) with per-row actions,
 * and exports PDF & Excel reports.
 */
@Composable
fun Gstr2bReconciliationScreen(
    period: GstPeriod,
    setting: GstSettingEntity,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val companyId = data.activeCompany?.id.orEmpty().ifBlank { setting.companyId }

    val latestImport = remember(data.gstr2bImports, period.periodKey) {
        data.gstr2bImports.firstOrNull { !it.isDeleted && it.periodKey == period.periodKey }
    }
    val periodRows = remember(data.gstr2bRows, latestImport, period.periodKey) {
        if (latestImport != null) {
            data.gstr2bRows.filter { !it.isDeleted && it.importId == latestImport.id }
        } else {
            data.gstr2bRows.filter { !it.isDeleted && it.periodKey == period.periodKey }
        }
    }

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var noteTargetRow by remember { mutableStateOf<Gstr2bRowEntity?>(null) }
    var noteInput by remember { mutableStateOf("") }
    var showToleranceSheet by remember { mutableStateOf(false) }

    val matchedRows = remember(periodRows) { periodRows.filter { it.matchStatus == Step7A2Constants.MATCH_MATCHED } }
    val mismatchRows = remember(periodRows) { periodRows.filter { it.matchStatus == Step7A2Constants.MATCH_MISMATCH } }
    val portalOnlyRows = remember(periodRows) { periodRows.filter { it.matchStatus == Step7A2Constants.MATCH_PORTAL_ONLY } }
    val booksOnlyRows = remember(periodRows) { periodRows.filter { it.matchStatus == Step7A2Constants.MATCH_BOOKS_ONLY } }

    val activeRows = when (selectedTabIndex) {
        0 -> matchedRows
        1 -> mismatchRows
        2 -> portalOnlyRows
        else -> booksOnlyRows
    }

    val portalItcPaise = remember(periodRows) {
        periodRows.filter { it.matchStatus != Step7A2Constants.MATCH_BOOKS_ONLY && it.itcAvailableFlag != "N" }
            .sumOf { it.portalTaxTotalPaise }
    }
    val booksItcPaise = remember(periodRows) {
        periodRows.filter { it.matchStatus != Step7A2Constants.MATCH_PORTAL_ONLY && it.itcEligible }
            .sumOf { it.booksTaxTotalPaise }
    }
    val itcDiffPaise = portalItcPaise - booksItcPaise

    // Zero-permission SAF Document Picker for JSON / XLSX / CSV
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                var displayName = "gstr2b_import.json"
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) displayName = c.getString(0) ?: displayName
                }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read selected file")
                val (fmt, parsed) = Gstr2bReconciliationEngine.parseGstr2bFileBytes(displayName, bytes)
                if (parsed.isEmpty()) {
                    snackbarController.show("No GSTR-2B invoice rows found in $displayName", VanijyaSnackbarType.ERROR)
                } else {
                    val result = Gstr2bReconciliationEngine.reconcile(
                        companyId = companyId,
                        period = period,
                        fileName = displayName,
                        fileFormat = fmt,
                        portalRows = parsed,
                        allTransactions = data.transactions,
                        setting = setting
                    )
                    callbacks.onSaveGstr2bReconciliation(result.importEntity, result.rows) {
                        snackbarController.show(
                            "Imported ${parsed.size} rows: ${result.importEntity.matchedCount} matched, ${result.importEntity.mismatchCount} mismatch",
                            VanijyaSnackbarType.SUCCESS
                        )
                    }
                }
            }.onFailure { err ->
                snackbarController.show("Failed to parse file: ${err.message}", VanijyaSnackbarType.ERROR)
            }
        }
    }

    GlassSubScreen(
        title = "GSTR-2B Reconciliation",
        subtitle = "${period.label} • Offline Books vs Portal ITC",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gst_gstr2b_screen")) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Summary GlassCard: ITC as per Books vs Portal
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("gstr2b_summary_card"),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ITC Summary (2B vs Books)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = latestImport?.let { "File: ${it.fileName} (${it.fileFormat})" }
                                            ?: "Window: ±${setting.gstr2bDateWindowDays}d • Tol: ${gstFormatMoney(setting.gstr2bAmountTolerancePaise, false, 0)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { showToleranceSheet = true },
                                    modifier = Modifier.testTag("gstr2b_tolerance_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = "Edit matching tolerances",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatTile(
                                    title = "ITC per Portal",
                                    amount = Money(portalItcPaise),
                                    icon = Icons.Default.CompareArrows,
                                    accentColor = PurchaseBlue,
                                    masked = data.hideAmounts,
                                    decimals = data.decimals,
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    title = "ITC per Books",
                                    amount = Money(booksItcPaise),
                                    icon = Icons.Default.CheckCircle,
                                    accentColor = EmeraldPrimary,
                                    masked = data.hideAmounts,
                                    decimals = data.decimals,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            GstKeyValueLine(
                                label = "Variance (Portal − Books)",
                                value = gstFormatMoney(itcDiffPaise, data.hideAmounts, data.decimals),
                                valueColor = if (itcDiffPaise == 0L) EmeraldPrimary else CoralError,
                                boldValue = true
                            )
                        }
                    }
                }

                // 4 Result Tabs
                item {
                    SegmentedTabs(
                        tabs = listOf(
                            "Matched (${matchedRows.size})",
                            "Mismatch (${mismatchRows.size})",
                            "Portal (${portalOnlyRows.size})",
                            "Books (${booksOnlyRows.size})"
                        ),
                        selectedIndex = selectedTabIndex,
                        onTabSelected = { selectedTabIndex = it },
                        scrollable = true,
                        modifier = Modifier.testTag("gstr2b_tabs")
                    )
                }

                if (periodRows.isEmpty()) {
                    item {
                        VanijyaEmptyState(
                            icon = Icons.Default.FileUpload,
                            title = "No GSTR-2B file imported yet",
                            description = "Download GSTR-2B JSON or Excel from the GST portal and tap \"Import 2B\" below to match against your purchase bills offline."
                        )
                    }
                } else if (activeRows.isEmpty()) {
                    item {
                        VanijyaEmptyState(
                            icon = Icons.Default.CheckCircle,
                            title = "No rows in this tab",
                            description = "Switch tabs above to inspect Matched, Mismatch, Portal-only, or Books-only invoices."
                        )
                    }
                } else {
                    items(activeRows, key = { it.id }) { row ->
                        Gstr2bRowCard(
                            row = row,
                            hideAmounts = data.hideAmounts,
                            decimals = data.decimals,
                            onAcceptPortal = {
                                callbacks.onUpdateGstr2bRowAction(row, false, true) {
                                    snackbarController.show("Accepted portal values for ${row.invoiceNumber}", VanijyaSnackbarType.SUCCESS)
                                }
                            },
                            onOpenBill = {
                                if (row.matchedTxnId.isNotBlank()) callbacks.onOpenTransaction(row.matchedTxnId)
                            },
                            onToggleItc = {
                                val nextEligible = !row.itcEligible
                                val updated = row.copy(
                                    itcEligible = nextEligible,
                                    actionTaken = if (nextEligible) Step7A2Constants.ACTION_MARKED_ELIGIBLE else Step7A2Constants.ACTION_MARKED_INELIGIBLE
                                )
                                callbacks.onUpdateGstr2bRowAction(updated, true, false) {
                                    snackbarController.show(
                                        "${row.invoiceNumber} marked ITC ${if (nextEligible) "Eligible" else "Ineligible"}",
                                        VanijyaSnackbarType.INFO
                                    )
                                }
                            },
                            onAddNote = {
                                noteTargetRow = row
                                noteInput = row.note
                            }
                        )
                    }
                }
            }

            BottomActionBar {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VanijyaButton(
                        text = "Import 2B",
                        icon = Icons.Default.FileUpload,
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier.weight(1.3f),
                        testTag = "gstr2b_import_btn"
                    )
                    VanijyaButton(
                        text = "PDF",
                        icon = Icons.Default.PictureAsPdf,
                        isOutlined = true,
                        onClick = {
                            val spec = Step7A2GstReportPdfGenerators.buildGstr2bReconciliationSpec(latestImport, periodRows, period.label)
                            val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, spec, data.pdfPrintSettings)
                            VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share GSTR-2B Reconciliation PDF")
                            snackbarController.show("Reconciliation PDF ready", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(0.85f),
                        testTag = "gstr2b_export_pdf_btn"
                    )
                    VanijyaButton(
                        text = "Excel",
                        icon = Icons.Default.TableChart,
                        isOutlined = true,
                        onClick = {
                            val spec = Step7A2GstReportPdfGenerators.buildGstr2bReconciliationSpec(latestImport, periodRows, period.label)
                            val xlsx = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, data.activeCompany, spec)
                            VanijyaPdfPrintAndShareHelper.shareFile(context, xlsx, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Share GSTR-2B Excel")
                            snackbarController.show("Reconciliation Excel ready", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(0.85f),
                        testTag = "gstr2b_export_excel_btn"
                    )
                }
            }
        }
    }

    // Add Note Sheet
    noteTargetRow?.let { row ->
        GlassSheet(
            onDismissRequest = { noteTargetRow = null },
            title = "Reconciliation Note",
            subtitle = "${row.supplierName} • ${row.invoiceNumber}",
            bottomBar = {
                BottomActionBar {
                    VanijyaButton(
                        text = "Save Note",
                        onClick = {
                            callbacks.onUpdateGstr2bRowAction(row.copy(note = noteInput.trim()), false, false) {
                                snackbarController.show("Note saved", VanijyaSnackbarType.SUCCESS)
                                noteTargetRow = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = { Text("Audit / CA Follow-up Note") },
                placeholder = { Text("e.g., Asked supplier to amend invoice in next GSTR-1") },
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    // Editable Matching Tolerances Sheet
    if (showToleranceSheet) {
        var daysText by remember(setting) { mutableStateOf(setting.gstr2bDateWindowDays.toString()) }
        var tolRupeesText by remember(setting) { mutableStateOf((setting.gstr2bAmountTolerancePaise / 100L).toString()) }

        GlassSheet(
            onDismissRequest = { showToleranceSheet = false },
            title = "Matching Rules (Editable)",
            subtitle = "Applied when importing GSTR-2B files",
            bottomBar = {
                BottomActionBar {
                    VanijyaButton(
                        text = "Save Rules",
                        onClick = {
                            val days = (daysText.toIntOrNull() ?: 7).coerceIn(0, 90)
                            val tolPaise = ((tolRupeesText.toLongOrNull() ?: 5L).coerceAtLeast(0L)) * 100L
                            callbacks.onSaveGstSetting(
                                setting.copy(gstr2bDateWindowDays = days, gstr2bAmountTolerancePaise = tolPaise)
                            ) {
                                snackbarController.show("Matching rules saved", VanijyaSnackbarType.SUCCESS)
                                showToleranceSheet = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = daysText,
                    onValueChange = { daysText = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Date Window (± Days)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tolRupeesText,
                    onValueChange = { tolRupeesText = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Amount Tolerance (± ₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun Gstr2bRowCard(
    row: Gstr2bRowEntity,
    hideAmounts: Boolean,
    decimals: Int,
    onAcceptPortal: () -> Unit,
    onOpenBill: () -> Unit,
    onToggleItc: () -> Unit,
    onAddNote: () -> Unit
) {
    val badgeColor = when (row.matchStatus) {
        Step7A2Constants.MATCH_MATCHED -> EmeraldPrimary
        Step7A2Constants.MATCH_MISMATCH -> CoralError
        Step7A2Constants.MATCH_PORTAL_ONLY -> AmberSale
        else -> VioletPrimary
    }
    val badgeText = when (row.matchStatus) {
        Step7A2Constants.MATCH_MATCHED -> "Matched"
        Step7A2Constants.MATCH_MISMATCH -> "Mismatch"
        Step7A2Constants.MATCH_PORTAL_ONLY -> "Portal only"
        else -> "Books only"
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("gstr2b_row_${row.invoiceNumber}"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.supplierName.ifBlank { row.supplierGstin.ifBlank { "Supplier" } },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${row.invoiceNumber} • ${gstFormatDate(row.invoiceDateMs)} • ${row.supplierGstin}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusChip(text = badgeText, color = badgeColor)
            }

            if (row.matchStatus != Step7A2Constants.MATCH_BOOKS_ONLY) {
                GstKeyValueLine(
                    "Portal (Taxable / Tax)",
                    "${gstFormatMoney(row.taxablePaise, hideAmounts, decimals)} / ${gstFormatMoney(row.portalTaxTotalPaise, hideAmounts, decimals)}"
                )
            }
            if (row.matchStatus != Step7A2Constants.MATCH_PORTAL_ONLY) {
                GstKeyValueLine(
                    "Books (Taxable / Tax)",
                    "${gstFormatMoney(row.booksTaxablePaise, hideAmounts, decimals)} / ${gstFormatMoney(row.booksTaxTotalPaise, hideAmounts, decimals)}"
                )
            }
            if (row.matchStatus == Step7A2Constants.MATCH_MISMATCH) {
                GstKeyValueLine(
                    "Difference (Taxable / Tax)",
                    "${gstFormatMoney(row.taxableDiffPaise, hideAmounts, decimals)} / ${gstFormatMoney(row.taxDiffPaise, hideAmounts, decimals)}",
                    valueColor = CoralError,
                    boldValue = true
                )
            }
            if (row.note.isNotBlank()) {
                Text(
                    text = "Note: ${row.note}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PurchaseBlue
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (row.matchStatus == Step7A2Constants.MATCH_MISMATCH && row.matchedTxnId.isNotBlank()) {
                    VanijyaButton(
                        text = "Accept portal",
                        onClick = onAcceptPortal,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.matchedTxnId.isNotBlank()) {
                    VanijyaButton(
                        text = "Open bill",
                        icon = Icons.Default.OpenInNew,
                        isOutlined = true,
                        onClick = onOpenBill,
                        modifier = Modifier.weight(1f)
                    )
                }
                VanijyaButton(
                    text = if (row.itcEligible) "ITC Eligible" else "Ineligible",
                    isOutlined = true,
                    onClick = onToggleItc,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onAddNote) {
                    Icon(
                        imageVector = Icons.Default.NoteAdd,
                        contentDescription = "Add reconciliation note",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
