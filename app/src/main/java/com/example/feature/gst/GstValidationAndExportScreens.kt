package com.example.feature.gst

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSheet
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.model.Cmp08Report
import com.example.core.model.GstConstants
import com.example.core.model.GstExportSchemaConfig
import com.example.core.model.GstPeriod
import com.example.core.model.GstValidationIssue
import com.example.core.model.GstValidationSeverity
import com.example.core.model.GstValidationSummary
import com.example.core.model.Gstr1Report
import com.example.core.model.Gstr1TableId
import com.example.core.model.Gstr3bReport
import com.example.core.pdf.Step7A1GstExportEngine
import com.example.core.pdf.Step7A1GstReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import java.io.File

/**
 * Pre-Export Validation Screen:
 * - Single-line Error / Warning / Info chips + counts per level
 * - Compact FilterBar + FilterSheet + "Clear all"
 * - "Fix" button opening the exact transaction/expense/setting
 */
@Composable
fun GstValidationScreen(
    period: GstPeriod,
    validation: GstValidationSummary,
    onFixIssue: (GstValidationIssue) -> Unit,
    onProceedExport: () -> Unit,
    onBack: () -> Unit
) {
    var selectedSeverity by remember { mutableStateOf("ALL") }
    var selectedTable by remember { mutableStateOf("ALL") }
    var filterSheetOpen by remember { mutableStateOf(false) }

    val availableTables = remember(validation.issues) {
        validation.issues.map { it.tableTag }.distinct().sorted()
    }
    val filterSpecs = remember(selectedSeverity, selectedTable, availableTables, validation) {
        listOf(
            FilterSpec(
                key = "severity",
                label = "Level",
                options = listOf(
                    FilterOption("ALL", "All", validation.issues.size),
                    FilterOption("ERROR", "Error", validation.errorCount),
                    FilterOption("WARNING", "Warning", validation.warningCount),
                    FilterOption("INFO", "Info", validation.infoCount)
                ),
                selectedIds = setOf(selectedSeverity),
                defaultOptionId = "ALL",
                testTag = "gst_val_filter_level"
            ),
            FilterSpec(
                key = "table",
                label = "Table",
                options = listOf(FilterOption("ALL", "All")) + availableTables.map { FilterOption(it, "Table $it") },
                selectedIds = setOf(selectedTable),
                defaultOptionId = "ALL",
                testTag = "gst_val_filter_table"
            )
        )
    }

    val filteredIssues = remember(validation.issues, selectedSeverity, selectedTable) {
        validation.issues.filter { issue ->
            (selectedSeverity == "ALL" || issue.severity.name == selectedSeverity) &&
                (selectedTable == "ALL" || issue.tableTag == selectedTable)
        }
    }

    GlassSubScreen(
        title = "Pre-Export Validation",
        subtitle = "${period.label} • ${validation.summaryBadgeText()}",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gst_validation_screen")) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Counts row
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("Errors", "${validation.errorCount}", CoralError),
                            Triple("Warnings", "${validation.warningCount}", AmberSale),
                            Triple("Info", "${validation.infoCount}", PurchaseBlue)
                        ).forEach { (label, countText, accent) ->
                            GlassCard(
                                modifier = Modifier.weight(1f),
                                cornerRadius = 18.dp,
                                accentTint = accent,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = countText,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = accent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact FilterBar
                item {
                    FilterBar(
                        filters = filterSpecs,
                        onFilterChange = { key, ids ->
                            val picked = ids.firstOrNull() ?: "ALL"
                            if (key == "severity") selectedSeverity = picked else selectedTable = picked
                        },
                        onClearAll = {
                            selectedSeverity = "ALL"
                            selectedTable = "ALL"
                        },
                        resultSummary = "${filteredIssues.size} of ${validation.issues.size} checks shown",
                        testTagPrefix = "gst_val",
                        onOpenFilterSheet = { filterSheetOpen = true }
                    )
                }

                if (filteredIssues.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(18.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatusChip(text = "Ready", color = EmeraldPrimary)
                                Text(
                                    text = if (validation.issues.isEmpty()) "All GST pre-export checks passed for ${period.label}." else "No issues match the selected filters.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                } else {
                    items(filteredIssues, key = { it.id }) { issue ->
                        val chipColor = when (issue.severity) {
                            GstValidationSeverity.ERROR -> CoralError
                            GstValidationSeverity.WARNING -> AmberSale
                            GstValidationSeverity.INFO -> PurchaseBlue
                        }
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gst_val_issue_${issue.code}"),
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusChip(text = issue.severity.label, color = chipColor)
                                        StatusChip(text = "Tbl ${issue.tableTag}", color = MaterialTheme.colorScheme.primary)
                                    }
                                    if (issue.targetId.isNotBlank()) {
                                        TextButton(
                                            onClick = { onFixIssue(issue) },
                                            modifier = Modifier.testTag("gst_val_fix_${issue.code}")
                                        ) {
                                            Text("Fix", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Text(
                                    text = issue.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = issue.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            BottomActionBar {
                VanijyaButton(
                    text = if (validation.errorCount > 0) "Continue to Export (${validation.errorCount} errors)" else "Proceed to Export",
                    icon = Icons.Default.FileUpload,
                    onClick = onProceedExport,
                    modifier = Modifier.fillMaxWidth().testTag("gst_val_proceed_export_btn")
                )
            }
        }
    }

    if (filterSheetOpen) {
        FilterSheet(
            title = "Filter Validation Checks",
            filters = filterSpecs,
            onApply = { map ->
                selectedSeverity = map["severity"]?.firstOrNull() ?: "ALL"
                selectedTable = map["table"]?.firstOrNull() ?: "ALL"
            },
            onReset = {
                selectedSeverity = "ALL"
                selectedTable = "ALL"
            },
            onDismiss = { filterSheetOpen = false },
            testTagPrefix = "gst_val"
        )
    }
}

/**
 * GST Registers Screen: all 9 registers with compact dropdown filters, live summary, and PDF / Excel / CSV exports.
 */
@Composable
fun GstRegistersScreen(
    period: GstPeriod,
    gstr1: Gstr1Report,
    gstr3b: Gstr3bReport,
    cmp08: Cmp08Report,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedRegister by remember { mutableStateOf("sale_gst") }
    var itcFilter by remember { mutableStateOf("ALL") }
    var filterSheetOpen by remember { mutableStateOf(false) }

    val periodTxns = remember(data.transactions, period) {
        data.transactions.filter { !it.isDeleted && it.txnDate in period.startMs..period.endMs }
    }
    val periodExpenses = remember(data.expenses, period) {
        data.expenses.filter { !it.isDeleted && it.expenseDate in period.startMs..period.endMs }
    }

    val registerOptions = listOf(
        FilterOption("sale_gst", "Sale GST Register"),
        FilterOption("purchase_gst", "Purchase GST Register"),
        FilterOption("tax_rate", "Tax-Rate-Wise Summary"),
        FilterOption("head_ledger", "CGST/SGST/IGST/Cess Ledger"),
        FilterOption("itc_register", "ITC Register"),
        FilterOption("rcm_register", "Reverse Charge Register"),
        FilterOption("nil_exempt", "Nil / Exempt / Non-GST"),
        FilterOption("docs_issued", "Documents Issued Register"),
        FilterOption("cmp08", "CMP-08 Quarterly Summary")
    )

    val filterSpecs = remember(selectedRegister, itcFilter) {
        listOf(
            FilterSpec(
                key = "register",
                label = "Register",
                options = registerOptions,
                selectedIds = setOf(selectedRegister),
                defaultOptionId = null,
                testTag = "gst_reg_picker"
            ),
            FilterSpec(
                key = "itc",
                label = "ITC",
                options = listOf(
                    FilterOption("ALL", "All"),
                    FilterOption("ELIGIBLE", "Eligible"),
                    FilterOption("INELIGIBLE", "Ineligible")
                ),
                selectedIds = setOf(itcFilter),
                defaultOptionId = "ALL",
                testTag = "gst_reg_itc_filter"
            )
        )
    }

    val filteredTxns = remember(periodTxns, itcFilter) {
        when (itcFilter) {
            "ELIGIBLE" -> periodTxns.filter { it.itcEligible }
            "INELIGIBLE" -> periodTxns.filter { !it.itcEligible }
            else -> periodTxns
        }
    }
    val filteredExpenses = remember(periodExpenses, itcFilter) {
        when (itcFilter) {
            "ELIGIBLE" -> periodExpenses.filter { it.itcEligible }
            "INELIGIBLE" -> periodExpenses.filter { !it.itcEligible }
            else -> periodExpenses
        }
    }

    val activeSpec = remember(selectedRegister, filteredTxns, filteredExpenses, gstr1, gstr3b, cmp08, data.txnLines, period) {
        when (selectedRegister) {
            "sale_gst" -> Step7A1GstReportPdfGenerators.buildSaleGstRegisterSpec(filteredTxns, period.label)
            "purchase_gst" -> Step7A1GstReportPdfGenerators.buildPurchaseGstRegisterSpec(filteredTxns, filteredExpenses, period.label)
            "tax_rate" -> Step7A1GstReportPdfGenerators.buildTaxRateWiseFromLinesSpec(filteredTxns, data.txnLines, period.label)
            "head_ledger" -> Step7A1GstReportPdfGenerators.buildGstHeadLedgerSpec(gstr3b, period.label)
            "itc_register" -> Step7A1GstReportPdfGenerators.buildPurchaseGstRegisterSpec(filteredTxns, filteredExpenses, period.label, "ITC Register ($itcFilter)")
            "rcm_register" -> Step7A1GstReportPdfGenerators.buildReverseChargeRegisterSpec(filteredTxns, period.label)
            "nil_exempt" -> Step7A1GstReportPdfGenerators.buildNilExemptRegisterSpec(gstr1)
            "docs_issued" -> Step7A1GstReportPdfGenerators.buildDocumentsIssuedSpec(gstr1)
            else -> Step7A1GstReportPdfGenerators.buildCmp08SummarySpec(cmp08)
        }
    }

    GlassSubScreen(
        title = "GST Registers",
        subtitle = "${period.label} • PDF, Excel & CSV",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gst_registers_screen")) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    FilterBar(
                        filters = filterSpecs,
                        onFilterChange = { key, ids ->
                            val picked = ids.firstOrNull() ?: return@FilterBar
                            if (key == "register") selectedRegister = picked else itcFilter = picked
                        },
                        onClearAll = { itcFilter = "ALL" },
                        resultSummary = "${activeSpec.title} • ${activeSpec.rows.size} row(s)",
                        testTagPrefix = "gst_reg",
                        onOpenFilterSheet = { filterSheetOpen = true }
                    )
                }

                // KPI summary card from ReportPdfDocumentSpec
                if (activeSpec.kpiBoxes.isNotEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(activeSpec.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                activeSpec.kpiBoxes.forEach { box ->
                                    GstKeyValueLine(
                                        label = box.label,
                                        value = if (data.hideAmounts && box.value.contains("₹")) "₹ ••••" else box.value,
                                        boldValue = true
                                    )
                                }
                            }
                        }
                    }
                }

                // Preview rows
                if (activeSpec.rows.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(16.dp)) {
                            Text("No entries found in ${activeSpec.title} for ${period.label}.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(activeSpec.rows.take(40)) { row ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                val titleCell = row.cells.take(3).joinToString(" • ") { it.text }.trim(' ', '•')
                                Text(titleCell, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val tailPairs = activeSpec.columns.zip(row.cells).drop(3).takeLast(3)
                                tailPairs.forEach { (col, cell) ->
                                    GstKeyValueLine(
                                        label = col.header,
                                        value = if (data.hideAmounts && col.header.contains("₹")) "₹ ••••" else cell.text
                                    )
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

            BottomActionBar {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VanijyaButton(
                        text = "PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = {
                            val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, activeSpec, data.pdfPrintSettings)
                            VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share ${activeSpec.title} PDF")
                            callbacks.onRecordExportLog(
                                GstExportLogEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    periodKey = period.periodKey,
                                    periodLabel = period.label,
                                    returnType = activeSpec.reportId.uppercase(),
                                    exportFormat = "PDF",
                                    fileName = pdf.file.name,
                                    recordCount = activeSpec.rows.size
                                )
                            ) {}
                            snackbarController.show("Exported ${activeSpec.title} PDF", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    VanijyaButton(
                        text = "Excel",
                        icon = Icons.Default.TableChart,
                        isOutlined = true,
                        onClick = {
                            val file = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, data.activeCompany, activeSpec)
                            VanijyaReportSpreadsheetExporter.shareExcel(context, file, "Share ${activeSpec.title} Excel")
                            callbacks.onRecordExportLog(
                                GstExportLogEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    periodKey = period.periodKey,
                                    periodLabel = period.label,
                                    returnType = activeSpec.reportId.uppercase(),
                                    exportFormat = "XLSX",
                                    fileName = file.name,
                                    recordCount = activeSpec.rows.size
                                )
                            ) {}
                            snackbarController.show("Exported ${activeSpec.title} Excel", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    VanijyaButton(
                        text = "CSV",
                        icon = Icons.Default.Description,
                        isOutlined = true,
                        onClick = {
                            val file = VanijyaReportSpreadsheetExporter.exportReportCsv(context, activeSpec)
                            VanijyaReportSpreadsheetExporter.shareCsv(context, file, "Share ${activeSpec.title} CSV")
                            callbacks.onRecordExportLog(
                                GstExportLogEntity(
                                    id = "",
                                    companyId = data.activeCompany?.id.orEmpty(),
                                    periodKey = period.periodKey,
                                    periodLabel = period.label,
                                    returnType = activeSpec.reportId.uppercase(),
                                    exportFormat = "CSV",
                                    fileName = file.name,
                                    recordCount = activeSpec.rows.size
                                )
                            ) {}
                            snackbarController.show("Exported ${activeSpec.title} CSV", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (filterSheetOpen) {
        FilterSheet(
            title = "GST Register Filters",
            filters = filterSpecs,
            onApply = { map ->
                map["register"]?.firstOrNull()?.let { selectedRegister = it }
                map["itc"]?.firstOrNull()?.let { itcFilter = it }
            },
            onReset = { itcFilter = "ALL" },
            onDismiss = { filterSheetOpen = false },
            testTagPrefix = "gst_reg"
        )
    }
}

/**
 * Offline Portal Export & Export History Screen:
 * - GSTR-1 JSON, GSTR-3B JSON, Excel .xlsx, CSV (100% offline — never contacts GST portal)
 * - Blocks export when validation errors > 0 unless user explicitly confirms "Export anyway"
 * - Supports both Share Sheet (FileProvider) AND Save to Folder via SAF (CreateDocument)
 * - Logs every export in `gst_export_log` and displays history.
 */
@Composable
fun GstExportPortalScreen(
    period: GstPeriod,
    gstr1: Gstr1Report,
    gstr3b: Gstr3bReport,
    validation: GstValidationSummary,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onOpenValidation: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val schemaConfig = remember(gstr1.setting) { GstExportSchemaConfig.fromSetting(gstr1.setting) }

    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showErrorGateDialog by remember { mutableStateOf(false) }
    var pendingSafSourceFile by remember { mutableStateOf<File?>(null) }
    var pendingSafLogTemplate by remember { mutableStateOf<GstExportLogEntity?>(null) }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val src = pendingSafSourceFile
        val log = pendingSafLogTemplate
        if (uri != null && src != null) {
            val ok = Step7A1GstExportEngine.copyFileToSafUri(context, src, uri)
            if (ok && log != null) {
                callbacks.onRecordExportLog(log.copy(fileUri = uri.toString())) {}
                snackbarController.show("Saved ${src.name} to selected folder", VanijyaSnackbarType.SUCCESS)
            } else {
                snackbarController.show("Could not save file to folder", VanijyaSnackbarType.ERROR)
            }
        }
        pendingSafSourceFile = null
        pendingSafLogTemplate = null
    }

    fun guardAndRun(action: (exportedAnyway: Boolean) -> Unit) {
        if (validation.errorCount > 0) {
            pendingAction = { action(true) }
            showErrorGateDialog = true
        } else {
            action(false)
        }
    }

    fun runJsonExport(returnType: String, saveToFolder: Boolean, exportedAnyway: Boolean) {
        val (jsonObj, version, count) = if (returnType == GstConstants.RETURN_GSTR1) {
            Triple(
                Step7A1GstExportEngine.buildGstr1Json(gstr1, schemaConfig),
                schemaConfig.gstr1SchemaVersion,
                gstr1.table4B2bRows.size + gstr1.table5B2clRows.size + gstr1.table7B2csRows.size + gstr1.table9bCdnrRows.size
            )
        } else {
            Triple(
                Step7A1GstExportEngine.buildGstr3bJson(gstr3b, schemaConfig),
                schemaConfig.gstr3bSchemaVersion,
                gstr3b.table31Rows.size + gstr3b.table4ItcRows.size
            )
        }
        val fileName = "${returnType}_${gstr1.setting.gstin.ifBlank { "OFFLINE" }}_${period.fpCode}.json"
        val file = Step7A1GstExportEngine.writeJsonFile(context, fileName, jsonObj)
        val log = GstExportLogEntity(
            id = "",
            companyId = data.activeCompany?.id.orEmpty(),
            periodKey = period.periodKey,
            periodLabel = period.label,
            returnType = returnType,
            exportFormat = "JSON",
            schemaVersion = version,
            fileName = file.name,
            fileUri = file.absolutePath,
            recordCount = count,
            errorCount = validation.errorCount,
            warningCount = validation.warningCount,
            exportedAnyway = exportedAnyway
        )
        if (saveToFolder) {
            pendingSafSourceFile = file
            pendingSafLogTemplate = log
            safLauncher.launch(file.name)
        } else {
            Step7A1GstExportEngine.shareFile(context, file, "application/json", "Share $returnType JSON")
            callbacks.onRecordExportLog(log) {}
            snackbarController.show("$returnType JSON ready ($version)", VanijyaSnackbarType.SUCCESS)
        }
    }

    GlassSubScreen(
        title = "Export for GST Portal",
        subtitle = "100% Offline • Manual portal upload",
        onBack = onBack,
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("gst_export_portal_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GstDisclaimerBanner(
                    text = "Offline file preparation only — Vanijya never connects to the GST portal. ${GstConstants.DISCLAIMER_VERIFY_RULES}."
                )
            }

            // Readiness status card
            item {
                val accent = if (validation.errorCount > 0) CoralError else EmeraldPrimary
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pre-Export Check (${period.label})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(validation.summaryBadgeText(), style = MaterialTheme.typography.bodySmall, color = accent)
                        }
                        TextButton(onClick = onOpenValidation) {
                            Text("View checks", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // GSTR-1 Offline JSON Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("GSTR-1 Portal JSON", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            StatusChip(text = schemaConfig.gstr1SchemaVersion, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "Includes Tables 4, 5, 6, 7, 8, 9B, 11, split 12-B2B & 12-B2C HSN, and Table 13.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VanijyaButton(
                                text = "Share JSON",
                                icon = Icons.Default.Share,
                                onClick = { guardAndRun { runJsonExport(GstConstants.RETURN_GSTR1, false, it) } },
                                modifier = Modifier.weight(1f).testTag("gst_export_gstr1_json_share")
                            )
                            VanijyaButton(
                                text = "Save Folder",
                                icon = Icons.Default.FolderOpen,
                                isOutlined = true,
                                onClick = { guardAndRun { runJsonExport(GstConstants.RETURN_GSTR1, true, it) } },
                                modifier = Modifier.weight(1f).testTag("gst_export_gstr1_json_saf")
                            )
                        }
                    }
                }
            }

            // GSTR-3B Offline JSON Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("GSTR-3B Summary JSON", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            StatusChip(text = schemaConfig.gstr3bSchemaVersion, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "Tables 3.1, 3.2, 4 ITC, 5 Exempt Inward & legal ITC set-off summary.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VanijyaButton(
                                text = "Share JSON",
                                icon = Icons.Default.Code,
                                onClick = { guardAndRun { runJsonExport(GstConstants.RETURN_GSTR3B, false, it) } },
                                modifier = Modifier.weight(1f).testTag("gst_export_gstr3b_json_share")
                            )
                            VanijyaButton(
                                text = "Save Folder",
                                icon = Icons.Default.FolderOpen,
                                isOutlined = true,
                                onClick = { guardAndRun { runJsonExport(GstConstants.RETURN_GSTR3B, true, it) } },
                                modifier = Modifier.weight(1f).testTag("gst_export_gstr3b_json_saf")
                            )
                        }
                    }
                }
            }

            // Excel & CSV Pack Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Spreadsheets (Excel .xlsx & CSV)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VanijyaButton(
                                text = "HSN Excel",
                                icon = Icons.Default.TableChart,
                                isOutlined = true,
                                onClick = {
                                    guardAndRun { anyway ->
                                        val spec = Step7A1GstReportPdfGenerators.buildSplitHsnSummarySpec(gstr1)
                                        val file = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, data.activeCompany, spec)
                                        VanijyaReportSpreadsheetExporter.shareExcel(context, file, "Share HSN B2B & B2C Excel")
                                        callbacks.onRecordExportLog(
                                            GstExportLogEntity(
                                                id = "",
                                                companyId = data.activeCompany?.id.orEmpty(),
                                                periodKey = period.periodKey,
                                                periodLabel = period.label,
                                                returnType = "HSN_SUMMARY",
                                                exportFormat = "XLSX",
                                                schemaVersion = schemaConfig.gstr1SchemaVersion,
                                                fileName = file.name,
                                                recordCount = spec.rows.size,
                                                errorCount = validation.errorCount,
                                                warningCount = validation.warningCount,
                                                exportedAnyway = anyway
                                            )
                                        ) {}
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            VanijyaButton(
                                text = "B2B CSV",
                                icon = Icons.Default.Description,
                                isOutlined = true,
                                onClick = {
                                    guardAndRun { anyway ->
                                        val spec = Step7A1GstReportPdfGenerators.buildGstr1TableSpec(gstr1, Gstr1TableId.TABLE_4_B2B)
                                        val file = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
                                        VanijyaReportSpreadsheetExporter.shareCsv(context, file, "Share GSTR-1 B2B CSV")
                                        callbacks.onRecordExportLog(
                                            GstExportLogEntity(
                                                id = "",
                                                companyId = data.activeCompany?.id.orEmpty(),
                                                periodKey = period.periodKey,
                                                periodLabel = period.label,
                                                returnType = "GSTR1_B2B",
                                                exportFormat = "CSV",
                                                schemaVersion = schemaConfig.gstr1SchemaVersion,
                                                fileName = file.name,
                                                recordCount = spec.rows.size,
                                                errorCount = validation.errorCount,
                                                warningCount = validation.warningCount,
                                                exportedAnyway = anyway
                                            )
                                        ) {}
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Export History Section
            item {
                Text(
                    text = "Export History (${data.gstExportLogs.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (data.gstExportLogs.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(16.dp)) {
                        Text("No GST exports generated yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(data.gstExportLogs.take(25), key = { it.id }) { log ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(log.fileName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StatusChip(text = log.exportFormat, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = "${log.returnType} • ${log.periodLabel} • ${gstFormatDate(log.exportedAt)}${if (log.schemaVersion.isNotBlank()) " • ${log.schemaVersion}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (log.exportedAnyway && log.errorCount > 0) {
                                Text(
                                    text = "Exported with ${log.errorCount} validation error(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberSale
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showErrorGateDialog) {
        AlertDialog(
            onDismissRequest = { showErrorGateDialog = false },
            title = { Text("Validation errors found") },
            text = {
                Text(
                    "Found ${validation.errorCount} error(s) and ${validation.warningCount} warning(s) for ${period.label}. " +
                        "Fix errors before uploading to the GST portal, or confirm if you still want to export."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showErrorGateDialog = false
                        pendingAction?.invoke()
                        pendingAction = null
                    },
                    modifier = Modifier.testTag("gst_export_anyway_confirm_btn")
                ) {
                    Text("Export anyway", color = CoralError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showErrorGateDialog = false
                        pendingAction = null
                        onOpenValidation()
                    }
                ) {
                    Text("Review errors")
                }
            }
        )
    }
}
