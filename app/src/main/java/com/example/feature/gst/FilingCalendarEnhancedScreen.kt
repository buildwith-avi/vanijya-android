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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.GstDueDateEntity
import com.example.core.database.GstSettingEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.EnhancedGstFilingItem
import com.example.core.model.GstConstants
import com.example.core.model.GstFilingCalendarEngine
import com.example.core.model.GstPeriod
import com.example.core.model.GstPeriodHelper
import com.example.core.model.PostFilingDiffReport
import com.example.core.model.Step7A2Constants
import com.example.core.pdf.Step7A2GstReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Step 7A-2 Filing Calendar & Tracker screen inside GST Hub.
 * - Lists GSTR-1, GSTR-3B, IFF (QRMP), CMP-08 (Composition), and GSTR-9 (Annual)
 * - Editable due dates by return type, filing frequency & state group
 * - Mark as Filed (ARN + Filing Date) freezes gst_return_snapshot
 * - Flags "Changed after filing" with full Snapshot vs Now difference report
 */
@Composable
fun FilingCalendarEnhancedScreen(
    fyStartYear: Int,
    setting: GstSettingEntity,
    data: GstScreenData,
    callbacks: GstScreenCallbacks,
    snackbarController: VanijyaSnackbarController,
    onBack: () -> Unit,
    nowMs: Long = System.currentTimeMillis()
) {
    val context = LocalContext.current
    val companyId = data.activeCompany?.id.orEmpty().ifBlank { setting.companyId }

    val calendarItems = remember(
        fyStartYear,
        setting,
        data.gstDueDates,
        data.gstReturnSnapshots,
        data.transactions,
        data.txnLines,
        data.txnTaxLines,
        data.txnLinks,
        data.payments,
        data.expenses,
        nowMs
    ) {
        GstFilingCalendarEngine.buildEnhancedCalendar(
            fyStartYear = fyStartYear,
            setting = setting,
            dueRules = data.gstDueDates,
            snapshots = data.gstReturnSnapshots,
            allTransactions = data.transactions,
            allTxnLines = data.txnLines,
            allTxnTaxLines = data.txnTaxLines,
            allTxnLinks = data.txnLinks,
            allPayments = data.payments,
            allExpenses = data.expenses,
            nowMs = nowMs
        )
    }

    var selectedReturnFilter by remember { mutableStateOf("ALL") }
    var selectedStatusFilter by remember { mutableStateOf("ALL") }
    var filingTarget by remember { mutableStateOf<EnhancedGstFilingItem?>(null) }
    var diffTarget by remember { mutableStateOf<PostFilingDiffReport?>(null) }
    var showDueDateEditor by remember { mutableStateOf(false) }

    val filteredItems = remember(calendarItems, selectedReturnFilter, selectedStatusFilter) {
        calendarItems.filter { item ->
            val rMatch = selectedReturnFilter == "ALL" || item.returnType == selectedReturnFilter
            val sMatch = when (selectedStatusFilter) {
                "ALL" -> true
                "CHANGED" -> item.changedAfterFiling
                else -> item.status == selectedStatusFilter
            }
            rMatch && sMatch
        }
    }

    val returnTypesPresent = remember(calendarItems) {
        listOf("ALL") + calendarItems.map { it.returnType }.distinct()
    }
    val fyLabel = remember(fyStartYear) { GstPeriodHelper.fyLabelFor(fyStartYear) }

    GlassSubScreen(
        title = "Filing Calendar",
        subtitle = "$fyLabel • ${GstConstants.frequencyLabel(setting.filingFrequency)}",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize().testTag("gst_filing_calendar_screen")) {
            // Compact dropdown filters + Edit Due Dates trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "cal_ret",
                        label = if (selectedReturnFilter == "ALL") "Return" else selectedReturnFilter,
                        options = returnTypesPresent.map { FilterOption(it, if (it == "ALL") "All returns" else it) },
                        selectedIds = setOf(selectedReturnFilter),
                        defaultOptionId = "ALL",
                        testTag = "calendar_return_filter"
                    ),
                    onSelectionChange = { ids -> selectedReturnFilter = ids.firstOrNull() ?: "ALL" }
                )
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "cal_status",
                        label = when (selectedStatusFilter) {
                            "ALL" -> "Status"
                            "OVERDUE" -> "Overdue"
                            "DUE_SOON" -> "Due soon"
                            "UPCOMING" -> "Upcoming"
                            "FILED" -> "Filed"
                            "CHANGED" -> "Changed"
                            else -> "Status"
                        },
                        options = listOf(
                            FilterOption("ALL", "All statuses"),
                            FilterOption("OVERDUE", "Overdue"),
                            FilterOption("DUE_SOON", "Due soon"),
                            FilterOption("UPCOMING", "Upcoming"),
                            FilterOption("FILED", "Filed"),
                            FilterOption("CHANGED", "Changed after filing")
                        ),
                        selectedIds = setOf(selectedStatusFilter),
                        defaultOptionId = "ALL",
                        testTag = "calendar_status_filter"
                    ),
                    onSelectionChange = { ids -> selectedStatusFilter = ids.firstOrNull() ?: "ALL" }
                )
                Spacer(modifier = Modifier.weight(1f))
                VanijyaButton(
                    text = "Due dates",
                    icon = Icons.Default.EditCalendar,
                    isOutlined = true,
                    onClick = { showDueDateEditor = true },
                    testTag = "calendar_edit_due_dates_btn"
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    GstDisclaimerBanner(text = Step7A2Constants.DISCLAIMER_DUE_DATES)
                }

                // Summary Strip
                item {
                    val filedCount = calendarItems.count { it.status == "FILED" }
                    val overdueCount = calendarItems.count { it.status == "OVERDUE" }
                    val dueSoonCount = calendarItems.count { it.status == "DUE_SOON" }
                    val changedCount = calendarItems.count { it.changedAfterFiling }
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("calendar_summary_card"),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            CalendarCounterPill("Filed", filedCount, EmeraldPrimary)
                            CalendarCounterPill("Due soon", dueSoonCount, AmberSale)
                            CalendarCounterPill("Overdue", overdueCount, CoralError)
                            CalendarCounterPill("Changed", changedCount, MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                if (filteredItems.isEmpty()) {
                    item {
                        VanijyaEmptyState(
                            icon = Icons.Default.CalendarMonth,
                            title = "No returns match filters",
                            description = "Clear filters to view all GST filing periods for $fyLabel."
                        )
                    }
                } else {
                    items(filteredItems, key = { "${it.periodKey}_${it.returnType}" }) { item ->
                        val chipColor = when (item.status) {
                            "FILED" -> EmeraldPrimary
                            "OVERDUE" -> CoralError
                            "DUE_SOON" -> AmberSale
                            else -> PurchaseBlue
                        }
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { filingTarget = item }
                                .testTag("calendar_item_${item.periodKey}_${item.returnType}"),
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${item.returnType} • ${item.periodLabel}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Due: ${gstFormatDate(item.dueDateMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusChip(text = item.statusLabel, color = chipColor)
                                }

                                if (item.arn.isNotBlank() || item.filedDateMs > 0L) {
                                    Text(
                                        text = "ARN: ${item.arn.ifBlank { "—" }} • Filed ${gstFormatDate(item.filedDateMs)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = EmeraldPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (item.changedAfterFiling && item.postFilingDiff != null) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusChip(
                                            text = "Changed after filing",
                                            color = CoralError
                                        )
                                        VanijyaButton(
                                            text = "View diff",
                                            isOutlined = true,
                                            onClick = { diffTarget = item.postFilingDiff },
                                            testTag = "calendar_view_diff_${item.periodKey}_${item.returnType}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            BottomActionBar {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VanijyaButton(
                        text = "Filing Status PDF",
                        icon = Icons.Default.PictureAsPdf,
                        onClick = {
                            val spec = Step7A2GstReportPdfGenerators.buildFilingStatusReportSpec(calendarItems, fyLabel)
                            val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, spec, data.pdfPrintSettings)
                            VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share Filing Status Report")
                            snackbarController.show("Filing Status PDF ready", VanijyaSnackbarType.SUCCESS)
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "calendar_export_pdf_btn"
                    )
                    val changedDiffs = calendarItems.mapNotNull { it.postFilingDiff }.filter { it.hasChanges }
                    if (changedDiffs.isNotEmpty()) {
                        VanijyaButton(
                            text = "Diff Report",
                            icon = Icons.Default.WarningAmber,
                            isOutlined = true,
                            onClick = {
                                val spec = Step7A2GstReportPdfGenerators.buildChangesAfterFilingSpec(changedDiffs, fyLabel)
                                val pdf = VanijyaReportPdfEngine.renderReportPdf(context, data.activeCompany, spec, data.pdfPrintSettings)
                                VanijyaPdfPrintAndShareHelper.sharePdf(context, pdf.file, "Share Changes After Filing")
                                snackbarController.show("Changes After Filing PDF ready", VanijyaSnackbarType.INFO)
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "calendar_export_diff_pdf_btn"
                        )
                    }
                }
            }
        }
    }

    // Sheet 1: Mark as Filed (asks for ARN + Filing Date and freezes snapshot)
    filingTarget?.let { target ->
        val dateFmt = remember { SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH) }
        var arnInput by remember(target) { mutableStateOf(target.arn) }
        var filedDateText by remember(target) {
            mutableStateOf(dateFmt.format(Date(if (target.filedDateMs > 0L) target.filedDateMs else nowMs)))
        }
        var notesInput by remember(target) { mutableStateOf(target.snapshot?.notes.orEmpty()) }

        GlassSheet(
            onDismissRequest = { filingTarget = null },
            title = "Mark Return as Filed",
            subtitle = "${target.returnType} • ${target.periodLabel}",
            bottomBar = {
                BottomActionBar {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        VanijyaButton(
                            text = "Save Draft",
                            isOutlined = true,
                            onClick = {
                                val endCal = java.util.Calendar.getInstance().apply { timeInMillis = target.periodEndMs }
                                val endYr = endCal.get(java.util.Calendar.YEAR)
                                val endMo = endCal.get(java.util.Calendar.MONTH) + 1
                                val period = GstPeriod(
                                    periodKey = target.periodKey,
                                    label = target.periodLabel,
                                    fyLabel = fyLabel,
                                    fpCode = "%02d%04d".format(endMo, endYr),
                                    startMs = target.periodStartMs,
                                    endMs = target.periodEndMs,
                                    isQuarterly = target.periodKey.contains("-Q"),
                                    endYear = endYr,
                                    endMonth1Based = endMo
                                )
                                val snap = GstFilingCalendarEngine.buildFrozenSnapshot(
                                    companyId = companyId,
                                    period = period,
                                    returnType = target.returnType,
                                    status = GstConstants.STATUS_DRAFT,
                                    arn = arnInput.trim(),
                                    filedDateMs = 0L,
                                    notes = notesInput.trim(),
                                    setting = setting,
                                    allTransactions = data.transactions,
                                    allTxnLines = data.txnLines,
                                    allTxnTaxLines = data.txnTaxLines,
                                    allTxnLinks = data.txnLinks,
                                    allPayments = data.payments,
                                    allExpenses = data.expenses
                                )
                                callbacks.onSaveReturnSnapshot(snap) {
                                    snackbarController.show("Saved ${target.returnType} draft snapshot", VanijyaSnackbarType.INFO)
                                    filingTarget = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "calendar_save_draft_btn"
                        )
                        VanijyaButton(
                            text = "Mark as Filed",
                            icon = Icons.Default.CheckCircle,
                            onClick = {
                                val parsedFiledMs = runCatching { dateFmt.parse(filedDateText.trim())?.time }.getOrNull() ?: nowMs
                                val endCal = java.util.Calendar.getInstance().apply { timeInMillis = target.periodEndMs }
                                val endYr = endCal.get(java.util.Calendar.YEAR)
                                val endMo = endCal.get(java.util.Calendar.MONTH) + 1
                                val period = GstPeriod(
                                    periodKey = target.periodKey,
                                    label = target.periodLabel,
                                    fyLabel = fyLabel,
                                    fpCode = "%02d%04d".format(endMo, endYr),
                                    startMs = target.periodStartMs,
                                    endMs = target.periodEndMs,
                                    isQuarterly = target.periodKey.contains("-Q"),
                                    endYear = endYr,
                                    endMonth1Based = endMo
                                )
                                val snap = GstFilingCalendarEngine.buildFrozenSnapshot(
                                    companyId = companyId,
                                    period = period,
                                    returnType = target.returnType,
                                    status = GstConstants.STATUS_FILED,
                                    arn = arnInput.trim(),
                                    filedDateMs = parsedFiledMs,
                                    notes = notesInput.trim(),
                                    setting = setting,
                                    allTransactions = data.transactions,
                                    allTxnLines = data.txnLines,
                                    allTxnTaxLines = data.txnTaxLines,
                                    allTxnLinks = data.txnLinks,
                                    allPayments = data.payments,
                                    allExpenses = data.expenses
                                )
                                callbacks.onSaveReturnSnapshot(snap) {
                                    snackbarController.show("Marked ${target.returnType} (${target.periodLabel}) Filed", VanijyaSnackbarType.SUCCESS)
                                    filingTarget = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "calendar_mark_filed_confirm_btn"
                        )
                    }
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Marking as filed freezes a snapshot of totals and documents for ${target.periodLabel}. Later edits will trigger a \"Changed after filing\" warning.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = arnInput,
                    onValueChange = { arnInput = it.uppercase() },
                    label = { Text("ARN (Acknowledgement Reference No.)") },
                    placeholder = { Text("AA2711260012345") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("calendar_arn_input")
                )
                OutlinedTextField(
                    value = filedDateText,
                    onValueChange = { filedDateText = it },
                    label = { Text("Filing Date (DD-MM-YYYY)") },
                    placeholder = { Text("11-11-2026") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("calendar_filed_date_input")
                )
                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Notes (optional)") },
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    // Sheet 2: Difference Report (Snapshot vs Now)
    diffTarget?.let { diff ->
        GlassSheet(
            onDismissRequest = { diffTarget = null },
            title = "Changed After Filing",
            subtitle = "${diff.snapshot.returnType} • ${diff.snapshot.periodLabel} (ARN: ${diff.snapshot.arn.ifBlank { "—" }})"
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().testTag("post_filing_diff_sheet"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        GstKeyValueLine(
                            "Taxable (Filed → Now)",
                            "${gstFormatMoney(diff.snapshotTaxablePaise, data.hideAmounts, data.decimals)} → ${gstFormatMoney(diff.currentTaxablePaise, data.hideAmounts, data.decimals)}"
                        )
                        GstKeyValueLine(
                            "Taxable Variance",
                            gstFormatMoney(diff.taxableDiffPaise, data.hideAmounts, data.decimals),
                            valueColor = if (diff.taxableDiffPaise != 0L) CoralError else EmeraldPrimary,
                            boldValue = true
                        )
                        GstKeyValueLine(
                            "Output Tax Variance",
                            gstFormatMoney(diff.outputTaxDiffPaise, data.hideAmounts, data.decimals),
                            valueColor = if (diff.outputTaxDiffPaise != 0L) CoralError else EmeraldPrimary,
                            boldValue = true
                        )
                        if (diff.snapshot.returnType == GstConstants.RETURN_GSTR3B) {
                            GstKeyValueLine(
                                "ITC Variance",
                                gstFormatMoney(diff.itcDiffPaise, data.hideAmounts, data.decimals),
                                valueColor = if (diff.itcDiffPaise != 0L) AmberSale else EmeraldPrimary
                            )
                            GstKeyValueLine(
                                "Net Cash Variance",
                                gstFormatMoney(diff.netCashDiffPaise, data.hideAmounts, data.decimals),
                                valueColor = if (diff.netCashDiffPaise != 0L) CoralError else EmeraldPrimary,
                                boldValue = true
                            )
                        }
                        GstKeyValueLine("Documents (Filed → Now)", "${diff.snapshotDocCount} → ${diff.currentDocCount}")
                    }
                }

                if (diff.changedDocs.isNotEmpty()) {
                    Text(
                        text = "Modified / Added / Cancelled Documents (${diff.changedDocs.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    diff.changedDocs.forEach { ch ->
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    diffTarget = null
                                    callbacks.onOpenTransaction(ch.txnId)
                                },
                            cornerRadius = 14.dp,
                            contentPadding = PaddingValues(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = ch.docNumber,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = ch.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusChip(text = ch.changeType.name, color = CoralError)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // Sheet 3: Editable Due Date Rules
    if (showDueDateEditor) {
        val rules = remember(companyId, data.gstDueDates) {
            GstFilingCalendarEngine.effectiveDueRules(companyId, data.gstDueDates)
        }
        var editingRule by remember { mutableStateOf<GstDueDateEntity?>(null) }
        var dayInput by remember { mutableStateOf("") }

        GlassSheet(
            onDismissRequest = { showDueDateEditor = false },
            title = "Editable GST Due Dates",
            subtitle = Step7A2Constants.DISCLAIMER_DUE_DATES
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rules.forEach { rule ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingRule = rule
                                dayInput = if (rule.returnType == Step7A2Constants.RETURN_GSTR9) {
                                    rule.annualDueDay.toString()
                                } else rule.dueDay.toString()
                            },
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${rule.returnType} (${rule.filingFrequency})",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "State Group: ${rule.stateGroup}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusChip(
                                text = if (rule.returnType == Step7A2Constants.RETURN_GSTR9) {
                                    "Day ${rule.annualDueDay}/${rule.annualDueMonth}"
                                } else "Day ${rule.dueDay}",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                editingRule?.let { r ->
                    HorizontalDivider()
                    Text(
                        text = "Edit ${r.returnType} (${r.filingFrequency} / ${r.stateGroup})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    OutlinedTextField(
                        value = dayInput,
                        onValueChange = { dayInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Due Day of Month (1–31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    VanijyaButton(
                        text = "Save Due Day",
                        onClick = {
                            val d = (dayInput.toIntOrNull() ?: r.dueDay).coerceIn(1, 31)
                            val updated = if (r.returnType == Step7A2Constants.RETURN_GSTR9) {
                                r.copy(annualDueDay = d)
                            } else r.copy(dueDay = d)
                            callbacks.onSaveGstDueDate(updated) {
                                snackbarController.show("Updated ${r.returnType} due day to $d", VanijyaSnackbarType.SUCCESS)
                                editingRule = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CalendarCounterPill(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
