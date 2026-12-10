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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TdsSectionEntity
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
import com.example.core.model.AdvanceTaxEstimator
import com.example.core.model.GstTurnoverReconciliationReport
import com.example.core.model.Money
import com.example.core.model.OtherItrDataReport
import com.example.core.model.ResolvedTaxLawContext
import com.example.core.model.Step7B2Constants
import com.example.core.model.TaxLawVersionResolver
import com.example.core.model.TdsTcsCalculator
import com.example.core.pdf.Step7B2TaxReportPdfGenerators
import com.example.ui.theme.AmberSale
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// 1. TDS & TCS LEDGER + BOOKS vs FORM 26AS / AIS CHECK SCREEN
// ============================================================================

@Composable
fun TdsTcsLedgerScreen(
    fyCode: String,
    lawContext: ResolvedTaxLawContext,
    lawMaps: List<LawSectionMapEntity>,
    sections: List<TdsSectionEntity>,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Receivable, 1 = Payable, 2 = TCS
    var showAddSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var editing26AsTds by remember { mutableStateOf<TdsEntryEntity?>(null) }
    var editing26AsTcs by remember { mutableStateOf<TcsEntryEntity?>(null) }

    val tdsReceivable = remember(data.tdsEntries, fyCode) {
        data.tdsEntries.filter { !it.isDeleted && it.fyCode == fyCode && it.direction == Step7B2Constants.TDS_RECEIVABLE }
    }
    val tdsPayable = remember(data.tdsEntries, fyCode) {
        data.tdsEntries.filter { !it.isDeleted && it.fyCode == fyCode && it.direction == Step7B2Constants.TDS_PAYABLE }
    }
    val tcsList = remember(data.tcsEntries, fyCode) {
        data.tcsEntries.filter { !it.isDeleted && it.fyCode == fyCode }
    }
    val reco26As = remember(fyCode, data.tdsEntries, data.tcsEntries) {
        TdsTcsCalculator.compute26AsReconciliation(fyCode, data.tdsEntries, data.tcsEntries)
    }

    val tdsSecRef = remember(fyCode, lawMaps) {
        TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TDS_GENERAL, fyCode, lawMaps)
    }
    val tcsSecRef = remember(fyCode, lawMaps) {
        TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TCS_GENERAL, fyCode, lawMaps)
    }

    GlassSubScreen(
        title = "TDS & TCS Ledger",
        subtitle = "${lawContext.periodHeading} • $tdsSecRef",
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
                    .testTag("tax_tds_tcs_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TaxLawDisclaimerBanner(
                    lawContext = lawContext,
                    sectionRef = if (selectedTab == 2) tcsSecRef else tdsSecRef
                )

                SegmentedTabs(
                    tabs = listOf("Receivable", "Payable", "TCS"),
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it }
                )

                // KPI Row
                when (selectedTab) {
                    0 -> {
                        val booksSum = tdsReceivable.sumOf { it.tdsAmountPaise }
                        val form26Sum = tdsReceivable.filter { it.form26asAisAmountPaise >= 0L }.sumOf { it.form26asAisAmountPaise }
                        val mismatches = reco26As.count { it.sourceType == "TDS_RECEIVABLE" && it.status == "MISMATCH" }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("Books TDS", Money(booksSum), Icons.Default.ReceiptLong, EmeraldPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                            StatTile("26AS / AIS", Money(form26Sum), Icons.Default.CompareArrows, if (mismatches > 0) AmberSale else VioletPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                        }
                    }
                    1 -> {
                        val paySum = tdsPayable.sumOf { it.tdsAmountPaise }
                        val depSum = tdsPayable.filter { it.status == "DEPOSITED" }.sumOf { it.tdsAmountPaise }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("Deducted", Money(paySum), Icons.Default.ReceiptLong, AmberSale, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                            StatTile("Deposited", Money(depSum), Icons.Default.AccountBalance, EmeraldPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                        }
                    }
                    else -> {
                        val col = tcsList.filter { it.direction == Step7B2Constants.TCS_COLLECTED }.sumOf { it.tcsAmountPaise }
                        val paid = tcsList.filter { it.direction == Step7B2Constants.TCS_PAID }.sumOf { it.tcsAmountPaise }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("Collected", Money(col), Icons.Default.ReceiptLong, GoldPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                            StatTile("TCS Credit", Money(paid), Icons.Default.CompareArrows, PurchaseBlue, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                        }
                    }
                }

                // Entries List
                when (selectedTab) {
                    0 -> {
                        if (tdsReceivable.isEmpty()) {
                            GlassCard(contentPadding = PaddingValues(16.dp)) {
                                Text("No TDS Receivable entries for $fyCode. Add TDS deducted by customers or banks and compare with Form 26AS / AIS.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            tdsReceivable.forEach { entry ->
                                val has26 = entry.form26asAisAmountPaise >= 0L
                                val diff = if (has26) entry.tdsAmountPaise - entry.form26asAisAmountPaise else 0L
                                val statusChipLabel = when {
                                    !has26 -> "Enter 26AS"
                                    diff == 0L -> "Matched"
                                    else -> "Diff"
                                }
                                GlassCard(contentPadding = PaddingValues(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(entry.partyName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${entry.sectionLabel.ifBlank { entry.sectionCode }} • ${taxFormatDate(entry.entryDateMs)} • ${entry.partyPan.ifBlank { "No PAN" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusChip(
                                                text = statusChipLabel,
                                                color = when {
                                                    !has26 -> MaterialTheme.colorScheme.secondary
                                                    diff == 0L -> EmeraldPrimary
                                                    else -> MaterialTheme.colorScheme.error
                                                }
                                            )
                                        }
                                        MetricLine("Credit as per Books", taxFormatMoney(entry.tdsAmountPaise, data.hideAmounts, data.decimals), bold = true)
                                        MetricLine("Credit as per 26AS / AIS", if (has26) taxFormatMoney(entry.form26asAisAmountPaise, data.hideAmounts, data.decimals) else "Tap below to enter")
                                        if (has26 && diff != 0L) {
                                            MetricLine("Difference (Books - 26AS)", taxFormatMoney(diff, data.hideAmounts, data.decimals), bold = true)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { editing26AsTds = entry },
                                                modifier = Modifier.testTag("edit_26as_tds_${entry.id}")
                                            ) {
                                                Text("Match 26AS / AIS")
                                            }
                                            IconButton(onClick = {
                                                callbacks.onDeleteTdsEntry(entry.id) { snackbar.showInfo("Removed TDS entry") }
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete TDS entry", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (tdsPayable.isEmpty()) {
                            GlassCard(contentPadding = PaddingValues(16.dp)) {
                                Text("No TDS Payable entries for $fyCode. Record vendor TDS deductions here or via the optional banner on Expenses & Purchase Bills.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            tdsPayable.forEach { entry ->
                                GlassCard(contentPadding = PaddingValues(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(entry.partyName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${entry.sectionLabel.ifBlank { entry.sectionCode }} • ${taxFormatDate(entry.entryDateMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusChip(
                                                text = entry.status,
                                                color = if (entry.status == "DEPOSITED") EmeraldPrimary else MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                        MetricLine("Gross Payment", taxFormatMoney(entry.grossAmountPaise, data.hideAmounts, data.decimals))
                                        MetricLine("TDS Deducted (${taxFormatBps(entry.rateBps)})", taxFormatMoney(entry.tdsAmountPaise, data.hideAmounts, data.decimals), bold = true)
                                        if (entry.certificateOrChallanNo.isNotBlank()) {
                                            MetricLine("Challan No", entry.certificateOrChallanNo)
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            if (entry.status != "DEPOSITED") {
                                                TextButton(onClick = {
                                                    callbacks.onSaveTdsEntry(entry.copy(status = "DEPOSITED", depositDateMs = System.currentTimeMillis())) {
                                                        snackbar.showSuccess("Marked TDS as deposited")
                                                    }
                                                }) { Text("Mark Deposited") }
                                            }
                                            IconButton(onClick = {
                                                callbacks.onDeleteTdsEntry(entry.id) { snackbar.showInfo("Removed TDS entry") }
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete TDS entry", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (tcsList.isEmpty()) {
                            GlassCard(contentPadding = PaddingValues(16.dp)) {
                                Text("No TCS entries logged for $fyCode.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            tcsList.forEach { entry ->
                                val has26 = entry.form26asAisAmountPaise >= 0L
                                val diff = if (has26) entry.tcsAmountPaise - entry.form26asAisAmountPaise else 0L
                                GlassCard(contentPadding = PaddingValues(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(entry.partyName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("${entry.sectionLabel.ifBlank { entry.sectionCode }} • ${taxFormatDate(entry.entryDateMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            StatusChip(
                                                text = if (entry.direction == Step7B2Constants.TCS_COLLECTED) "Collected" else "Paid Credit",
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        MetricLine("Gross Value", taxFormatMoney(entry.grossAmountPaise, data.hideAmounts, data.decimals))
                                        MetricLine("TCS Amount", taxFormatMoney(entry.tcsAmountPaise, data.hideAmounts, data.decimals), bold = true)
                                        if (entry.direction == Step7B2Constants.TCS_PAID && has26) {
                                            MetricLine("26AS / AIS Credit", "${taxFormatMoney(entry.form26asAisAmountPaise, data.hideAmounts, data.decimals)} (Diff ${taxFormatMoney(diff, data.hideAmounts, data.decimals)})")
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            if (entry.direction == Step7B2Constants.TCS_PAID) {
                                                TextButton(onClick = { editing26AsTcs = entry }) { Text("Match 26AS / AIS") }
                                            }
                                            IconButton(onClick = {
                                                callbacks.onDeleteTcsEntry(entry.id) { snackbar.showInfo("Removed TCS entry") }
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Delete TCS entry", tint = MaterialTheme.colorScheme.error)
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
                secondaryTestTag = "tds_export_btn",
                onSecondaryClick = { showExportSheet = true },
                primaryLabel = if (selectedTab == 2) "Add TCS Entry" else "Add TDS Entry",
                primaryIcon = Icons.Default.Add,
                primaryTestTag = "add_tds_tcs_btn",
                onPrimaryClick = { showAddSheet = true }
            )
        }
    }

    if (showAddSheet) {
        AddTdsOrTcsSheet(
            isTcs = selectedTab == 2,
            defaultDirection = when (selectedTab) {
                0 -> Step7B2Constants.TDS_RECEIVABLE
                1 -> Step7B2Constants.TDS_PAYABLE
                else -> Step7B2Constants.TCS_PAID
            },
            fyCode = fyCode,
            sections = sections,
            companyId = data.activeCompany?.id.orEmpty().ifBlank { "default" },
            onDismiss = { showAddSheet = false },
            onSaveTds = { entry ->
                callbacks.onSaveTdsEntry(entry) {
                    showAddSheet = false
                    snackbar.showSuccess("Saved TDS entry for ${entry.partyName}")
                }
            },
            onSaveTcs = { entry ->
                callbacks.onSaveTcsEntry(entry) {
                    showAddSheet = false
                    snackbar.showSuccess("Saved TCS entry for ${entry.partyName}")
                }
            }
        )
    }

    editing26AsTds?.let { entry ->
        var amtText by remember(entry.id) {
            mutableStateOf(if (entry.form26asAisAmountPaise >= 0L) formatPaiseForInput(entry.form26asAisAmountPaise) else formatPaiseForInput(entry.tdsAmountPaise))
        }
        GlassSheet(onDismissRequest = { editing26AsTds = null }, title = "Form 26AS / AIS Check — ${entry.partyName}") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                Text("Books TDS Credit: ${Money(entry.tdsAmountPaise).formatIndian()}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = amtText,
                    onValueChange = { amtText = it },
                    label = { Text("Credit as per Form 26AS / AIS (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("form26as_amount_input")
                )
                VanijyaButton(
                    text = "Save 26AS / AIS Figure",
                    onClick = {
                        callbacks.onUpdateTdsForm26As(entry.id, parseRupeesToPaise(amtText)) {
                            editing26AsTds = null
                            snackbar.showSuccess("Updated Form 26AS / AIS comparison")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("save_26as_amount_btn")
                )
            }
        }
    }

    editing26AsTcs?.let { entry ->
        var amtText by remember(entry.id) {
            mutableStateOf(if (entry.form26asAisAmountPaise >= 0L) formatPaiseForInput(entry.form26asAisAmountPaise) else formatPaiseForInput(entry.tcsAmountPaise))
        }
        GlassSheet(onDismissRequest = { editing26AsTcs = null }, title = "Form 26AS / AIS Check — ${entry.partyName}") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 16.dp)) {
                OutlinedTextField(
                    value = amtText,
                    onValueChange = { amtText = it },
                    label = { Text("TCS Credit as per Form 26AS / AIS (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                VanijyaButton(
                    text = "Save 26AS / AIS Figure",
                    onClick = {
                        callbacks.onUpdateTcsForm26As(entry.id, parseRupeesToPaise(amtText)) {
                            editing26AsTcs = null
                            snackbar.showSuccess("Updated TCS 26AS / AIS comparison")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showExportSheet) {
        TaxExportFormatSheet(
            title = "Export TDS / TCS Ledger",
            onDismiss = { showExportSheet = false },
            onExport = { fmt ->
                val spec = when (selectedTab) {
                    0 -> Step7B2TaxReportPdfGenerators.buildTdsLedgerSpec(lawContext, Step7B2Constants.TDS_RECEIVABLE, data.tdsEntries, tdsSecRef)
                    1 -> Step7B2TaxReportPdfGenerators.buildTdsLedgerSpec(lawContext, Step7B2Constants.TDS_PAYABLE, data.tdsEntries, tdsSecRef)
                    else -> Step7B2TaxReportPdfGenerators.buildTcsLedgerSpec(lawContext, data.tcsEntries, tcsSecRef)
                }
                val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, fmt)
                showExportSheet = false
                snackbar.showSuccess("Saved $fmt: ${file.name}")
            }
        )
    }
}

@Composable
private fun AddTdsOrTcsSheet(
    isTcs: Boolean,
    defaultDirection: String,
    fyCode: String,
    sections: List<TdsSectionEntity>,
    companyId: String,
    onDismiss: () -> Unit,
    onSaveTds: (TdsEntryEntity) -> Unit,
    onSaveTcs: (TcsEntryEntity) -> Unit
) {
    val matchingSections = remember(sections, isTcs) {
        sections.filter { !it.isDeleted && it.isActive && it.isTcs == isTcs }.ifEmpty { sections }
    }
    var selectedSection by remember { mutableStateOf(matchingSections.first()) }
    var direction by remember { mutableStateOf(defaultDirection) }
    var partyName by remember { mutableStateOf("") }
    var partyPan by remember { mutableStateOf("") }
    var grossText by remember { mutableStateOf("") }
    var taxText by remember { mutableStateOf("") }
    var certOrChallan by remember { mutableStateOf("") }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = if (isTcs) "Add TCS Entry ($fyCode)" else "Add TDS Entry ($fyCode)"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isTcs) {
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "tcs_dir",
                        label = if (direction == Step7B2Constants.TCS_COLLECTED) "TCS Collected (Payable)" else "TCS Paid (Credit)",
                        options = listOf(
                            FilterOption(Step7B2Constants.TCS_PAID, "TCS Paid (Credit Receivable)"),
                            FilterOption(Step7B2Constants.TCS_COLLECTED, "TCS Collected (Payable)")
                        ),
                        selectedIds = setOf(direction),
                        defaultOptionId = direction,
                        testTag = "tcs_dir_picker"
                    ),
                    onSelectionChange = { ids -> ids.firstOrNull()?.let { direction = it } }
                )
            }
            FilterDropdownChip(
                spec = FilterSpec(
                    key = "tds_sec_pick",
                    label = TaxLawVersionResolver.tdsSectionLabelFor(selectedSection, fyCode),
                    options = matchingSections.map { s ->
                        FilterOption(s.id, "${TaxLawVersionResolver.tdsSectionLabelFor(s, fyCode)} — ${s.nature}")
                    },
                    selectedIds = setOf(selectedSection.id),
                    defaultOptionId = selectedSection.id,
                    testTag = "tds_section_picker"
                ),
                onSelectionChange = { ids ->
                    ids.firstOrNull()?.let { id ->
                        matchingSections.firstOrNull { it.id == id }?.let { sec ->
                            selectedSection = sec
                            val g = parseRupeesToPaise(grossText)
                            if (g > 0L) {
                                taxText = formatPaiseForInput((g * sec.rateIndividualBps.toLong()) / 10_000L)
                            }
                        }
                    }
                }
            )
            OutlinedTextField(value = partyName, onValueChange = { partyName = it }, label = { Text("Party / Deductor Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("tds_party_input"))
            OutlinedTextField(
                value = partyPan,
                onValueChange = { partyPan = it.uppercase().take(10) },
                label = { Text("Party PAN (Optional)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = grossText,
                    onValueChange = {
                        grossText = it
                        val g = parseRupeesToPaise(it)
                        if (g > 0L && selectedSection.rateIndividualBps > 0) {
                            taxText = formatPaiseForInput((g * selectedSection.rateIndividualBps.toLong()) / 10_000L)
                        }
                    },
                    label = { Text("Gross Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("tds_gross_input")
                )
                OutlinedTextField(
                    value = taxText,
                    onValueChange = { taxText = it },
                    label = { Text(if (isTcs) "TCS (₹)" else "TDS (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("tds_amount_input")
                )
            }
            OutlinedTextField(value = certOrChallan, onValueChange = { certOrChallan = it }, label = { Text("Challan / Certificate No (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            VanijyaButton(
                text = if (isTcs) "Save TCS Entry" else "Save TDS Entry",
                enabled = partyName.isNotBlank() && parseRupeesToPaise(taxText) > 0L,
                onClick = {
                    val secLabel = TaxLawVersionResolver.tdsSectionLabelFor(selectedSection, fyCode)
                    val gross = parseRupeesToPaise(grossText)
                    val tax = parseRupeesToPaise(taxText)
                    if (isTcs) {
                        onSaveTcs(
                            TcsEntryEntity(
                                id = "",
                                companyId = companyId,
                                fyCode = fyCode,
                                direction = direction,
                                partyName = partyName.trim(),
                                partyPan = partyPan.trim().uppercase(),
                                sectionCode = selectedSection.code,
                                sectionLabel = secLabel,
                                entryDateMs = System.currentTimeMillis(),
                                grossAmountPaise = gross,
                                rateBps = selectedSection.rateIndividualBps,
                                tcsAmountPaise = tax,
                                challanOrCertNo = certOrChallan.trim()
                            )
                        )
                    } else {
                        onSaveTds(
                            TdsEntryEntity(
                                id = "",
                                companyId = companyId,
                                fyCode = fyCode,
                                direction = direction,
                                partyName = partyName.trim(),
                                partyPan = partyPan.trim().uppercase(),
                                sectionCode = selectedSection.code,
                                sectionLabel = secLabel,
                                entryDateMs = System.currentTimeMillis(),
                                grossAmountPaise = gross,
                                rateBps = selectedSection.rateIndividualBps,
                                tdsAmountPaise = tax,
                                certificateOrChallanNo = certOrChallan.trim()
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("save_tds_tcs_btn")
            )
        }
    }
}

// ============================================================================
// 2. ADVANCE TAX TRACKER & CHALLANS SCREEN
// ============================================================================

@Composable
fun AdvanceTaxTrackerScreen(
    fyCode: String,
    setting: TaxSettingEntity,
    lawMaps: List<LawSectionMapEntity>,
    initialBusinessIncomePaise: Long,
    tdsCreditPaise: Long,
    tcsCreditPaise: Long,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var otherIncomeText by rememberSaveable { mutableStateOf("") }
    var deductionsText by rememberSaveable { mutableStateOf("") }
    var showChallanSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    val otherIncomePaise = parseRupeesToPaise(otherIncomeText)
    val deductionsPaise = parseRupeesToPaise(deductionsText)

    val report = remember(
        fyCode, setting, data.taxSlabs, data.taxInstalmentDates, lawMaps,
        data.advanceTaxPayments, tdsCreditPaise, tcsCreditPaise, initialBusinessIncomePaise, otherIncomePaise, deductionsPaise
    ) {
        AdvanceTaxEstimator.calculate(
            fyCode = fyCode,
            setting = setting,
            slabs = data.taxSlabs,
            instalmentDates = data.taxInstalmentDates,
            lawMaps = lawMaps,
            payments = data.advanceTaxPayments,
            tdsReceivablePaise = tdsCreditPaise,
            tcsPaidCreditPaise = tcsCreditPaise,
            businessIncomePaise = initialBusinessIncomePaise,
            otherIncomePaise = otherIncomePaise,
            deductionsPaise = deductionsPaise
        )
    }
    val fyChallans = remember(data.advanceTaxPayments, fyCode) {
        data.advanceTaxPayments.filter { !it.isDeleted && it.fyCode == fyCode }
    }

    GlassSubScreen(
        title = "Advance Tax & Challans",
        subtitle = "${report.lawContext.periodHeading} • ${report.advanceTaxSectionRef}",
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
                    .testTag("tax_advance_tax_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TaxLawDisclaimerBanner(lawContext = report.lawContext, sectionRef = report.advanceTaxSectionRef)

                // Estimator Inputs Card
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Taxable Income Estimator (${report.regime} Regime)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        MetricLine(
                            if (setting.presumptiveEnabled) "Business Income (Presumptive)" else "Business Income (Books P&L)",
                            taxFormatMoney(report.businessIncomePaise, data.hideAmounts, data.decimals),
                            bold = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = otherIncomeText,
                                onValueChange = { otherIncomeText = it },
                                label = { Text("Other Income (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = deductionsText,
                                onValueChange = { deductionsText = it },
                                label = { Text("Deductions (₹)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MetricLine("Estimated Taxable Income", taxFormatMoney(report.taxableIncomePaise, data.hideAmounts, data.decimals), bold = true)
                        MetricLine("Slab Tax", taxFormatMoney(report.grossSlabTaxPaise, data.hideAmounts, data.decimals))
                        if (report.rebatePaise > 0L) MetricLine("Less: Rebate (${report.rebateSectionRef})", "-${taxFormatMoney(report.rebatePaise, data.hideAmounts, data.decimals)}")
                        if (report.surchargePaise > 0L) MetricLine("Add: Surcharge", taxFormatMoney(report.surchargePaise, data.hideAmounts, data.decimals))
                        MetricLine("Add: Health & Edu Cess (${taxFormatBps(setting.cessBps)})", taxFormatMoney(report.cessPaise, data.hideAmounts, data.decimals))
                        MetricLine("Less: TDS / TCS Credits", "-${taxFormatMoney(report.tdsCreditPaise + report.tcsCreditPaise, data.hideAmounts, data.decimals)}")
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MetricLine("Net Estimated Tax Payable", taxFormatMoney(report.netTaxPayablePaise, data.hideAmounts, data.decimals), bold = true)
                    }
                }

                // KPI Summary
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Paid Challans", Money(report.totalAdvanceTaxPaidPaise), Icons.Default.CalendarMonth, EmeraldPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                    StatTile("Est. Balance", Money(report.balanceTaxPayablePaise), Icons.Default.Assessment, if (report.balanceTaxPayablePaise > 0L) AmberSale else EmeraldPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                }

                // Instalment Schedule
                Text("Instalment Schedule (${report.schemeType})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                report.instalments.forEach { inst ->
                    GlassCard(contentPadding = PaddingValues(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(inst.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("Due ${inst.dueDateLabel} • Cumulative ${taxFormatBps(inst.cumulativePctBps)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusChip(
                                    text = inst.status.replace("_", " "),
                                    color = when (inst.status) {
                                        "PAID", "NOT_APPLICABLE" -> EmeraldPrimary
                                        "OVERDUE" -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.secondary
                                    }
                                )
                            }
                            MetricLine("Cumulative Required", taxFormatMoney(inst.cumulativeRequiredPaise, data.hideAmounts, data.decimals))
                            MetricLine("Paid Till Due Date", taxFormatMoney(inst.paidTillDueDatePaise, data.hideAmounts, data.decimals))
                            if (inst.shortfallPaise > 0L) {
                                MetricLine("Shortfall", taxFormatMoney(inst.shortfallPaise, data.hideAmounts, data.decimals), bold = true)
                            }
                        }
                    }
                }

                // Interest-Risk Advisory Note (strictly advisory)
                GlassCard(contentPadding = PaddingValues(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Info, contentDescription = "Interest advisory note", tint = MaterialTheme.colorScheme.primary)
                        Text(report.interestRiskNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                // Recorded Challans
                Text("Recorded Challans (${fyChallans.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (fyChallans.isEmpty()) {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Text(
                            text = if (setting.challanAsTaxExpense) "No challans recorded yet. Challans will post as Tax Expense."
                            else "No challans recorded yet. For Proprietors & Partners, challans post automatically as Owner Drawings (reducing Capital, never P&L profit).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    fyChallans.forEach { c ->
                        GlassCard(contentPadding = PaddingValues(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${c.instalmentLabel} • ${taxFormatMoney(c.amountPaise, data.hideAmounts, data.decimals)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${taxFormatDate(c.paymentDateMs)} • BSR ${c.bsrCode.ifBlank { "—" }} • Challan ${c.challanSerialNo.ifBlank { "—" }} • ${if (c.postingType == Step7B2Constants.POSTING_DRAWINGS) "Drawings" else "Tax Expense"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    callbacks.onDeleteAdvanceTaxChallan(c.id) { snackbar.showInfo("Removed challan & reversed entry") }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete challan", tint = MaterialTheme.colorScheme.error)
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
                secondaryTestTag = "adv_tax_export_btn",
                onSecondaryClick = { showExportSheet = true },
                primaryLabel = "Record Challan",
                primaryIcon = Icons.Default.Add,
                primaryTestTag = "record_challan_btn",
                onPrimaryClick = { showChallanSheet = true }
            )
        }
    }

    if (showChallanSheet) {
        RecordChallanSheet(
            fyCode = fyCode,
            instalmentLabels = report.instalments.map { it.label }.ifEmpty { listOf("Advance Tax") },
            bankAccounts = data.bankAccounts.filter { !it.isDeleted },
            postAsTaxExpense = setting.challanAsTaxExpense,
            onDismiss = { showChallanSheet = false },
            onSave = { label, dateMs, amtPaise, bsr, serial, mode, bankId, bankName, note ->
                callbacks.onRecordAdvanceTaxChallan(
                    fyCode, label, dateMs, amtPaise, bsr, serial, mode, bankId, bankName, setting.challanAsTaxExpense, note
                ) {
                    showChallanSheet = false
                    snackbar.showSuccess("Recorded Advance Tax challan (${if (setting.challanAsTaxExpense) "Tax Expense" else "Owner Drawings"})")
                }
            }
        )
    }

    if (showExportSheet) {
        TaxExportFormatSheet(
            title = "Export Advance Tax Schedule",
            onDismiss = { showExportSheet = false },
            onExport = { fmt ->
                val spec = Step7B2TaxReportPdfGenerators.buildAdvanceTaxSpec(report, data.advanceTaxPayments)
                val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, fmt)
                showExportSheet = false
                snackbar.showSuccess("Saved $fmt: ${file.name}")
            }
        )
    }
}

@Composable
private fun RecordChallanSheet(
    fyCode: String,
    instalmentLabels: List<String>,
    bankAccounts: List<com.example.core.database.BankAccountEntity>,
    postAsTaxExpense: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, String, String, String, String, String, String) -> Unit
) {
    var selectedLabel by remember { mutableStateOf(instalmentLabels.first()) }
    var dateText by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)) }
    var amountText by remember { mutableStateOf("") }
    var bsrCode by remember { mutableStateOf("") }
    var challanNo by remember { mutableStateOf("") }
    var payMode by remember { mutableStateOf(if (bankAccounts.isNotEmpty()) "BANK" else "CASH") }
    var selectedBank by remember { mutableStateOf(bankAccounts.firstOrNull()) }
    var note by remember { mutableStateOf("") }

    GlassSheet(onDismissRequest = onDismiss, title = "Record Advance Tax Challan ($fyCode)") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (postAsTaxExpense) "Posts as Tax Expense + Cash/Bank." else "Posts as Owner Drawings + Cash/Bank (reduces Capital, never P&L profit).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilterDropdownChip(
                spec = FilterSpec(
                    key = "challan_inst",
                    label = selectedLabel,
                    options = instalmentLabels.map { FilterOption(it, it) },
                    selectedIds = setOf(selectedLabel),
                    defaultOptionId = selectedLabel,
                    testTag = "challan_instalment_picker"
                ),
                onSelectionChange = { ids -> ids.firstOrNull()?.let { selectedLabel = it } }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = dateText, onValueChange = { dateText = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("challan_amount_input")
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = bsrCode, onValueChange = { bsrCode = it.take(7) }, label = { Text("BSR Code (7 digits)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = challanNo, onValueChange = { challanNo = it }, label = { Text("Challan Serial No") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "challan_mode",
                        label = if (payMode == "BANK") "Bank" else "Cash",
                        options = listOf(FilterOption("BANK", "Bank"), FilterOption("CASH", "Cash")),
                        selectedIds = setOf(payMode),
                        defaultOptionId = payMode,
                        testTag = "challan_mode_picker"
                    ),
                    onSelectionChange = { ids -> ids.firstOrNull()?.let { payMode = it } }
                )
                if (payMode == "BANK" && bankAccounts.isNotEmpty()) {
                    FilterDropdownChip(
                        spec = FilterSpec(
                            key = "challan_bank",
                            label = selectedBank?.accountName ?: "Select Bank",
                            options = bankAccounts.map { FilterOption(it.id, it.accountName) },
                            selectedIds = setOfNotNull(selectedBank?.id),
                            defaultOptionId = selectedBank?.id,
                            testTag = "challan_bank_picker"
                        ),
                        onSelectionChange = { ids -> ids.firstOrNull()?.let { id -> selectedBank = bankAccounts.firstOrNull { it.id == id } } }
                    )
                }
            }
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Notes (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            VanijyaButton(
                text = "Save Challan",
                enabled = parseRupeesToPaise(amountText) > 0L,
                onClick = {
                    onSave(
                        selectedLabel,
                        parseIsoDateMs(dateText),
                        parseRupeesToPaise(amountText),
                        bsrCode,
                        challanNo,
                        payMode,
                        selectedBank?.id.orEmpty(),
                        selectedBank?.accountName.orEmpty(),
                        note
                    )
                },
                modifier = Modifier.fillMaxWidth().testTag("save_challan_btn")
            )
        }
    }
}

// ============================================================================
// 3. OTHER DATA FOR RETURN SCREEN
// ============================================================================

@Composable
fun OtherItrDataScreen(
    report: OtherItrDataReport,
    data: TaxScreenData,
    snackbar: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showExportSheet by remember { mutableStateOf(false) }

    GlassSubScreen(
        title = "Other Data for Return",
        subtitle = "${report.lawContext.periodHeading} • Capital, Loans & Banks",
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
                    .testTag("tax_other_itr_data_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TaxLawDisclaimerBanner(lawContext = report.lawContext)

                // Capital & Drawings Summary
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Owner's Capital & Drawings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        MetricLine("Opening Capital", taxFormatMoney(report.openingCapitalPaise, data.hideAmounts, data.decimals))
                        MetricLine("Capital Introduced", taxFormatMoney(report.capitalIntroducedPaise, data.hideAmounts, data.decimals))
                        MetricLine("Total Drawings", taxFormatMoney(report.drawingsTotalPaise, data.hideAmounts, data.decimals))
                        MetricLine("  of which Advance Tax Challans", taxFormatMoney(report.advanceTaxDrawingsPaise, data.hideAmounts, data.decimals))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MetricLine("Estimated Closing Capital", taxFormatMoney(report.closingCapitalEstimatePaise, data.hideAmounts, data.decimals), bold = true)
                    }
                }

                // Loans Taken & Given
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Loans & Interest Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        MetricLine("Loans Taken (${report.loansTaken.size}) — Interest Paid", taxFormatMoney(report.totalInterestPaidPaise, data.hideAmounts, data.decimals))
                        report.loansTaken.forEach { l ->
                            MetricLine("  • ${l.loanName}", "O/S ${taxFormatMoney(l.outstandingPaise, data.hideAmounts, data.decimals)}")
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MetricLine("Loans Given (${report.loansGiven.size}) — Interest Received", taxFormatMoney(report.totalInterestReceivedPaise, data.hideAmounts, data.decimals))
                        report.loansGiven.forEach { l ->
                            MetricLine("  • ${l.loanName}", "O/S ${taxFormatMoney(l.outstandingPaise, data.hideAmounts, data.decimals)}")
                        }
                    }
                }

                // Bank Accounts Operated & Bank Interest Income
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bank Accounts Operated (${report.bankAccountsOperated.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Int: ${taxFormatMoney(report.totalBankInterestEarnedPaise, data.hideAmounts, data.decimals)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = EmeraldPrimary)
                        }
                        if (report.bankAccountsOperated.isEmpty()) {
                            Text("No bank accounts configured yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            report.bankAccountsOperated.forEach { b ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${b.bankName} • ${b.accountNumberMasked} (${b.accountType})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("IFSC: ${b.ifscCode} • Interest: ${taxFormatMoney(b.interestEarnedPaise, data.hideAmounts, data.decimals)} • Closing: ${taxFormatMoney(b.closingBalancePaise, data.hideAmounts, data.decimals)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            TaxBottomBar(
                primaryLabel = "Export PDF / Excel",
                primaryIcon = Icons.Default.PictureAsPdf,
                primaryTestTag = "other_itr_export_btn",
                onPrimaryClick = { showExportSheet = true }
            )
        }
    }

    if (showExportSheet) {
        TaxExportFormatSheet(
            title = "Export Other Return Data",
            onDismiss = { showExportSheet = false },
            onExport = { fmt ->
                val spec = Step7B2TaxReportPdfGenerators.buildOtherItrDataSpec(report)
                val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, fmt)
                showExportSheet = false
                snackbar.showSuccess("Saved $fmt: ${file.name}")
            }
        )
    }
}

// ============================================================================
// 4. BOOKS vs GST TURNOVER RECONCILIATION SCREEN
// ============================================================================

@Composable
fun GstTurnoverRecoScreen(
    report: GstTurnoverReconciliationReport,
    setting: TaxSettingEntity,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var notesText by remember(setting.id, setting.gstRecoNotes) { mutableStateOf(setting.gstRecoNotes) }
    var showExportSheet by remember { mutableStateOf(false) }

    GlassSubScreen(
        title = "Books vs GST Turnover Reco",
        subtitle = "${report.lawContext.periodHeading} • Turnover Match",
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
                    .testTag("tax_gst_turnover_reco_screen"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TaxLawDisclaimerBanner(lawContext = report.lawContext)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Books Sales", Money(report.booksTaxableTurnoverPaise), Icons.Default.Assessment, EmeraldPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                    StatTile("GST Filed", Money(report.gstFiledTurnoverTotalPaise), Icons.Default.FactCheck, VioletPrimary, Modifier.weight(1f), masked = data.hideAmounts, decimals = data.decimals)
                }

                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Reconciliation Difference", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            StatusChip(
                                text = if (report.isReconciled) "Reconciled" else "Check Diff",
                                color = if (report.isReconciled) EmeraldPrimary else MaterialTheme.colorScheme.error
                            )
                        }
                        MetricLine("Books Taxable Sales (excl. GST)", taxFormatMoney(report.booksTaxableTurnoverPaise, data.hideAmounts, data.decimals))
                        MetricLine("Books Gross Sales (incl. GST)", taxFormatMoney(report.booksGrossTurnoverWithGstPaise, data.hideAmounts, data.decimals))
                        MetricLine("Filed GST Return Snapshots", taxFormatMoney(report.gstFiledTurnoverTotalPaise, data.hideAmounts, data.decimals))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MetricLine("Difference (Books minus GST)", taxFormatMoney(report.differencePaise, data.hideAmounts, data.decimals), bold = true)
                    }
                }

                if (report.periodRows.isNotEmpty()) {
                    Text("Filed Return Periods (${report.periodRows.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    report.periodRows.forEach { row ->
                        GlassCard(contentPadding = PaddingValues(12.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${row.periodLabel} (${row.returnType})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("Diff: ${taxFormatMoney(row.differencePaise, data.hideAmounts, data.decimals)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (abs(row.differencePaise) <= 100L) EmeraldPrimary else MaterialTheme.colorScheme.error)
                                }
                                MetricLine("Books", taxFormatMoney(row.booksTaxableTurnoverPaise, data.hideAmounts, data.decimals))
                                MetricLine("GST Filed (ARN ${row.arn.ifBlank { "—" }})", taxFormatMoney(row.gstFiledTurnoverPaise, data.hideAmounts, data.decimals))
                            }
                        }
                    }
                } else {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Text("No filed GST snapshots recorded for ${report.lawContext.fyCode} yet. Mark returns as filed in GST > Filing Calendar to populate period-wise matching.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Editable CA Reconciliation Notes
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("CA Reconciliation Notes", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = notesText,
                            onValueChange = { notesText = it },
                            label = { Text("Explain timing differences, exempt/export supplies, etc.") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth().testTag("gst_reco_notes_input")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            TaxBottomBar(
                secondaryLabel = "Export",
                secondaryIcon = Icons.Default.PictureAsPdf,
                secondaryTestTag = "gst_reco_export_btn",
                onSecondaryClick = { showExportSheet = true },
                primaryLabel = "Save Notes",
                primaryIcon = Icons.Default.Save,
                primaryTestTag = "save_gst_reco_notes_btn",
                onPrimaryClick = {
                    callbacks.onSaveTaxSetting(setting.copy(gstRecoNotes = notesText.trim()), false) {
                        snackbar.showSuccess("Saved GST turnover reconciliation notes")
                    }
                }
            )
        }
    }

    if (showExportSheet) {
        TaxExportFormatSheet(
            title = "Export GST Turnover Reconciliation",
            onDismiss = { showExportSheet = false },
            onExport = { fmt ->
                val spec = Step7B2TaxReportPdfGenerators.buildGstTurnoverRecoSpec(report.copy(userNotes = notesText.trim()))
                val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, fmt)
                showExportSheet = false
                snackbar.showSuccess("Saved $fmt: ${file.name}")
            }
        )
    }
}
