package com.example.feature.cash

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.CashEntryEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSheet
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.CashBankConstants
import com.example.core.model.CashBookCalculator
import com.example.core.model.CashDayClosingRecord
import com.example.core.model.Money
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.StockAndFinanceReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.util.UUID

private enum class CashEntryModalMode {
    CASH_IN,
    CASH_OUT,
    ADJUSTMENT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashBookTab(
    data: CashBankScreenData,
    callbacks: CashBankScreenCallbacks,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    val snackbar = LocalVanijyaSnackbar.current
    val dayMs = 86_400_000L

    var selectedDayStartMs by rememberSaveable {
        mutableLongStateOf(CashBankConstants.startOfDayMs(System.currentTimeMillis()))
    }
    var dateRangePreset by rememberSaveable { mutableStateOf("Today") }
    var customStartMs by rememberSaveable { mutableLongStateOf(selectedDayStartMs - 6 * dayMs) }
    var customEndMs by rememberSaveable { mutableLongStateOf(CashBankConstants.endOfDayMs(selectedDayStartMs)) }
    var selectedType by rememberSaveable { mutableStateOf("All") }
    var selectedPartyId by rememberSaveable { mutableStateOf("ALL") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showCalendarPicker by rememberSaveable { mutableStateOf(false) }
    var showCustomStartPicker by rememberSaveable { mutableStateOf(false) }
    var showCustomEndPicker by rememberSaveable { mutableStateOf(false) }

    var activeModalModeName by rememberSaveable { mutableStateOf<String?>(null) }
    var showCloseDaySheet by rememberSaveable { mutableStateOf(false) }
    var capitalSheetType by rememberSaveable { mutableStateOf<String?>(null) }

    // PDF preview state
    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewAccent by remember { mutableStateOf(data.pdfPrintSettings.accentColor) }
    var previewBw by remember { mutableStateOf(data.pdfPrintSettings.blackAndWhitePrint) }
    var previewVersion by remember { mutableIntStateOf(0) }

    val (periodStartMs, periodEndMs, periodLabel) = remember(
        dateRangePreset,
        selectedDayStartMs,
        customStartMs,
        customEndMs
    ) {
        CashBankUiUtils.resolveDateRange(
            preset = dateRangePreset,
            selectedDayStartMs = selectedDayStartMs,
            customStartMs = customStartMs,
            customEndMs = customEndMs
        )
    }

    val activeParties = remember(data.parties) { data.parties.filter { !it.isDeleted } }
    val allCategories = remember(data.cashEntries) {
        val set = linkedSetOf("All")
        CashBankConstants.defaultCashCategories.forEach { set.add(it) }
        data.cashEntries.filter { !it.isDeleted && it.category.isNotBlank() }.forEach { set.add(it.category) }
        set.toList()
    }

    val summary = remember(
        data.cashEntries,
        periodStartMs,
        periodEndMs,
        selectedType,
        selectedPartyId,
        selectedCategory,
        searchQuery
    ) {
        val q = searchQuery.trim()
        CashBookCalculator.computePeriodSummary(
            allEntries = data.cashEntries,
            periodStartMs = periodStartMs,
            periodEndMs = periodEndMs,
            displayPredicate = { entry ->
                val matchesType = CashBookCalculator.matchesTypeFilter(entry, selectedType)
                val matchesParty = selectedPartyId == "ALL" || entry.partyId == selectedPartyId
                val matchesCat = selectedCategory == "All" || entry.category.equals(selectedCategory, ignoreCase = true)
                val matchesQuery = q.isEmpty() ||
                    entry.note.contains(q, ignoreCase = true) ||
                    entry.referenceNo.contains(q, ignoreCase = true) ||
                    entry.sourceNumber.contains(q, ignoreCase = true) ||
                    entry.partyName.contains(q, ignoreCase = true) ||
                    entry.adjustmentReason.contains(q, ignoreCase = true) ||
                    entry.category.contains(q, ignoreCase = true)
                matchesType && matchesParty && matchesCat && matchesQuery
            }
        )
    }

    // Selected day exact closing balance (unfiltered) for Daily Closing card
    val selectedDayKey = remember(selectedDayStartMs) { CashBankConstants.dayKey(selectedDayStartMs) }
    val selectedDayExactSummary = remember(data.cashEntries, selectedDayStartMs) {
        CashBookCalculator.computePeriodSummary(
            allEntries = data.cashEntries,
            periodStartMs = CashBankConstants.startOfDayMs(selectedDayStartMs),
            periodEndMs = CashBankConstants.endOfDayMs(selectedDayStartMs)
        )
    }
    val existingClosingRecord = remember(data.cashDayClosingSettings, selectedDayKey) {
        data.cashDayClosingSettings
            .firstOrNull { it.settingKey == "cash_day_closing_$selectedDayKey" }
            ?.let { CashDayClosingRecord.fromStorageString(it.settingValue) }
    }

    val filterSpecs = remember(
        dateRangePreset,
        selectedType,
        selectedPartyId,
        selectedCategory,
        activeParties,
        allCategories
    ) {
        listOf(
            FilterSpec(
                key = "date_range",
                label = "Date range",
                options = listOf("Today", "Yesterday", "7 days", "This month", "This FY", "Custom")
                    .map { FilterOption(it, it) },
                selectedIds = setOf(dateRangePreset),
                defaultOptionId = "Today",
                testTag = "cash_filter_date"
            ),
            FilterSpec(
                key = "type",
                label = "Type",
                options = listOf("All", "Sales", "Purchases", "Payments", "Expenses", "Manual", "Adjustment")
                    .map { FilterOption(it, it) },
                selectedIds = setOf(selectedType),
                defaultOptionId = "All",
                testTag = "cash_filter_type"
            ),
            FilterSpec(
                key = "party",
                label = "Party",
                options = listOf(FilterOption("ALL", "All Parties")) +
                    activeParties.map { FilterOption(it.id, it.name) },
                selectedIds = setOf(selectedPartyId),
                searchable = activeParties.size > 6,
                defaultOptionId = "ALL",
                testTag = "cash_filter_party"
            ),
            FilterSpec(
                key = "category",
                label = "Category",
                options = allCategories.map { FilterOption(it, it) },
                selectedIds = setOf(selectedCategory),
                searchable = allCategories.size > 8,
                defaultOptionId = "All",
                testTag = "cash_filter_category"
            )
        )
    }

    val applyFilterSelection: (String, Set<String>) -> Unit = { key, ids ->
        val value = ids.firstOrNull()
        when (key) {
            "date_range" -> if (value != null) {
                dateRangePreset = value
                if (value == "Today") {
                    selectedDayStartMs = CashBankConstants.startOfDayMs(System.currentTimeMillis())
                } else if (value == "Yesterday") {
                    selectedDayStartMs = CashBankConstants.startOfDayMs(System.currentTimeMillis()) - dayMs
                } else if (value == "Custom") {
                    showCustomStartPicker = true
                }
            }
            "type" -> selectedType = value ?: "All"
            "party" -> selectedPartyId = value ?: "ALL"
            "category" -> selectedCategory = value ?: "All"
        }
    }

    val clearAllFilters: () -> Unit = {
        dateRangePreset = "Today"
        selectedDayStartMs = CashBankConstants.startOfDayMs(System.currentTimeMillis())
        selectedType = "All"
        selectedPartyId = "ALL"
        selectedCategory = "All"
        searchQuery = ""
    }

    val renderCashBookPdf: (PdfAccentColor, Boolean) -> Unit = { accent, bw ->
        val filtersDesc = buildList {
            if (selectedType != "All") add("Type: $selectedType")
            if (selectedPartyId != "ALL") {
                activeParties.firstOrNull { it.id == selectedPartyId }?.let { add("Party: ${it.name}") }
            }
            if (selectedCategory != "All") add("Category: $selectedCategory")
            if (searchQuery.isNotBlank()) add("Search: \"${searchQuery.trim()}\"")
        }.joinToString(" • ").ifBlank { "All Cash Entries" }

        val spec = StockAndFinanceReportPdfGenerators.buildRealCashBookSpec(
            summary = summary,
            periodLabel = periodLabel,
            filtersApplied = filtersDesc
        )
        val result = VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = data.activeCompany,
            spec = spec,
            printSettings = data.pdfPrintSettings.copy(accentColor = accent, blackAndWhitePrint = bw)
        )
        previewAccent = accent
        previewBw = bw
        previewFile = result.file
        previewVersion++
    }

    val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("cash_book_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp + navBottomPad),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Per-Day Date Strip + Month Calendar Picker
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                selectedDayStartMs -= dayMs
                                dateRangePreset = "Today"
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cash_prev_day_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous day",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column {
                            Text(
                                text = CashBankUiUtils.formatMonthYear(selectedDayStartMs),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = periodLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showCalendarPicker = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cash_calendar_picker_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Pick date from calendar",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                selectedDayStartMs += dayMs
                                dateRangePreset = "Today"
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("cash_next_day_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next day",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 7-day strip centered around selected day
                val stripDays = remember(selectedDayStartMs) {
                    (-3..3).map { offset -> selectedDayStartMs + offset * dayMs }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    stripDays.forEach { dayStart ->
                        val isSelected = dayStart == selectedDayStartMs && dateRangePreset == "Today"
                        val (dayName, dayNum) = CashBankUiUtils.formatDayPill(dayStart)
                        val isToday = dayStart == CashBankConstants.startOfDayMs(System.currentTimeMillis())
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else glass.pillFill,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isToday -> EmeraldPrimary.copy(alpha = 0.6f)
                                    else -> glass.borderGradientStart
                                }
                            ),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedDayStartMs = dayStart
                                    dateRangePreset = "Today"
                                }
                                .testTag("cash_day_pill_${CashBankConstants.dayKey(dayStart)}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = dayNum,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Period Summary Card (Opening, Cash In, Cash Out, Closing + PDF Button)
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cash_book_summary_card"),
                cornerRadius = 26.dp,
                elevated = true,
                accentTint = EmeraldPrimary
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Closing Cash Balance",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AmountText(
                            amount = Money(summary.closingBalancePaise),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (summary.closingBalancePaise >= 0L) EmeraldPrimary else CoralError,
                            decimals = data.decimals,
                            masked = data.hideAmounts
                        )
                    }
                    Surface(
                        color = CoralError.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CoralError.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                renderCashBookPdf(
                                    data.pdfPrintSettings.accentColor,
                                    data.pdfPrintSettings.blackAndWhitePrint
                                )
                            }
                            .testTag("cash_book_pdf_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "Export Cash Book PDF",
                                tint = CoralError,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = CoralError
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = glass.subtleDivider)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Opening",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AmountText(
                            amount = Money(summary.openingBalancePaise),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            decimals = data.decimals,
                            masked = data.hideAmounts
                        )
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Total In",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AmountText(
                            amount = Money(summary.totalInPaise),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            decimals = data.decimals,
                            masked = data.hideAmounts
                        )
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Total Out",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AmountText(
                            amount = Money(summary.totalOutPaise),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = CoralError,
                            decimals = data.decimals,
                            masked = data.hideAmounts
                        )
                    }
                }
            }
        }

        // 3. Primary Quick Action Buttons (Cash In, Cash Out, Adjustment — NO leading "+" with icons)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VanijyaButton(
                    text = "Cash In",
                    onClick = { activeModalModeName = CashEntryModalMode.CASH_IN.name },
                    icon = Icons.Default.ArrowDownward,
                    modifier = Modifier.weight(1f),
                    testTag = "cash_in_btn"
                )
                VanijyaButton(
                    text = "Cash Out",
                    onClick = { activeModalModeName = CashEntryModalMode.CASH_OUT.name },
                    icon = Icons.Default.ArrowUpward,
                    isOutlined = true,
                    modifier = Modifier.weight(1f),
                    testTag = "cash_out_btn"
                )
                Surface(
                    color = GoldPrimary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { activeModalModeName = CashEntryModalMode.ADJUSTMENT.name }
                        .testTag("cash_adjustment_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Cash Adjustment",
                            tint = GoldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Adjust",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // 4. Daily Closing Summary Card + Close Day button
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cash_daily_closing_card"),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (existingClosingRecord != null) Icons.Default.CheckCircle else Icons.Default.LockClock,
                                contentDescription = "Daily closing",
                                tint = if (existingClosingRecord != null) EmeraldPrimary else PurchaseBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Daily Closing • ${CashBankUiUtils.formatDateShort(selectedDayStartMs)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        if (existingClosingRecord != null) {
                            val diff = existingClosingRecord.differencePaise
                            val diffLabel = when {
                                diff == 0L -> "Matched"
                                diff > 0L -> "Surplus ${Money(diff).formatIndian()}"
                                else -> "Shortage ${Money(-diff).formatIndian()}"
                            }
                            Text(
                                text = "Counted: ${if (data.hideAmounts) "₹••••" else Money(existingClosingRecord.countedCashPaise).formatIndian()} • $diffLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (diff == 0L) EmeraldPrimary else AmberSale
                            )
                        } else {
                            Text(
                                text = "Expected in drawer: ${if (data.hideAmounts) "₹••••" else Money(selectedDayExactSummary.closingBalancePaise).formatIndian()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showCloseDaySheet = true }
                            .testTag("cash_close_day_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = if (existingClosingRecord != null) "Recount" else "Close day",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 4B. Owner Capital Introduced & Drawings Card (Step 7B-1)
        item {
            OwnerCapitalDrawingsCard(
                capitalEntries = data.capitalEntries,
                decimals = data.decimals,
                hideAmounts = data.hideAmounts,
                onAddCapital = { capitalSheetType = com.example.core.model.Step7B1Constants.CAPITAL_INTRODUCED },
                onAddDrawing = { capitalSheetType = com.example.core.model.Step7B1Constants.DRAWINGS },
                onDeleteEntry = { entryId ->
                    callbacks.onDeleteCapitalEntry(entryId)
                    snackbar?.show("Owner capital entry deleted", VanijyaSnackbarType.INFO)
                }
            )
        }

        // 5. Search & Compact FilterBar (Dropdown Chips + Filters Sheet + Clear All)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search note, voucher or reference") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search cash entries") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cash_search_input")
                )

                FilterBar(
                    filters = filterSpecs,
                    onFilterChange = applyFilterSelection,
                    onClearAll = clearAllFilters,
                    resultSummary = "${summary.rows.size} entr${if (summary.rows.size == 1) "y" else "ies"} • $periodLabel",
                    testTagPrefix = "cash",
                    onOpenFilterSheet = { showFilterSheet = true }
                )
            }
        }

        // 6. Entries List with Running Balance
        if (summary.rows.isEmpty()) {
            item {
                VanijyaEmptyState(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "No cash entries in $periodLabel",
                    description = "Cash sales, cash receipts, manual cash inflows/outflows, and adjustments appear here with live running balances."
                )
            }
        } else {
            items(summary.rows.asReversed(), key = { it.entry.id }) { row ->
                val entry = row.entry
                val isIn = entry.direction == CashBankConstants.DIR_IN
                val isAdjustment = entry.entryType == CashBankConstants.TYPE_ADJUSTMENT
                val canDelete = entry.sourceType in setOf(
                    CashBankConstants.SOURCE_MANUAL,
                    CashBankConstants.SOURCE_ADJUSTMENT,
                    CashBankConstants.SOURCE_TRANSFER
                )

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cash_entry_card_${entry.id}"),
                    cornerRadius = 20.dp,
                    accentTint = if (isAdjustment) GoldPrimary else null,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusChip(
                                    status = if (isAdjustment) "Adjustment" else CashBankUiUtils.readableCashEntryType(entry.entryType)
                                )
                                if (entry.sourceNumber.isNotBlank() && entry.sourceId.isNotBlank()) {
                                    Surface(
                                        color = VioletPrimary.copy(alpha = 0.14f),
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable {
                                                callbacks.onOpenSourceDocument(entry.sourceType, entry.sourceId)
                                            }
                                            .testTag("cash_source_link_${entry.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Link,
                                                contentDescription = "Open source document",
                                                tint = VioletPrimary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = entry.sourceNumber,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = VioletPrimary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = entry.note.ifBlank {
                                    entry.partyName.ifBlank { entry.category }
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (isAdjustment && entry.adjustmentReason.isNotBlank()) {
                                Text(
                                    text = "Reason: ${entry.adjustmentReason}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = GoldPrimary
                                )
                            }

                            val metaParts = buildList {
                                add(CashBankUiUtils.formatDateShort(entry.entryDate))
                                if (entry.category.isNotBlank()) add(entry.category)
                                if (entry.partyName.isNotBlank()) add(entry.partyName)
                                if (entry.referenceNo.isNotBlank() && entry.referenceNo != entry.sourceNumber) {
                                    add("Ref: ${entry.referenceNo}")
                                }
                            }.joinToString(" • ")

                            Text(
                                text = metaParts,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(horizontalAlignment = Alignment.End) {
                            AmountText(
                                amount = Money(entry.amountPaise),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isIn) EmeraldPrimary else CoralError,
                                prefix = if (isIn) "+ " else "− ",
                                decimals = data.decimals,
                                masked = data.hideAmounts
                            )
                            Text(
                                text = "Bal: ${if (data.hideAmounts) "₹••••" else Money(row.runningBalancePaise).formatIndian(decimals = data.decimals)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (canDelete) {
                                IconButton(
                                    onClick = {
                                        callbacks.onDeleteCashEntry(entry.id)
                                        snackbar?.show("Cash entry deleted", VanijyaSnackbarType.INFO)
                                    },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("cash_delete_btn_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete cash entry",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // All Filters GlassSheet
    if (showFilterSheet) {
        FilterSheet(
            title = "Cash Book Filters",
            filters = filterSpecs,
            onApply = { updated ->
                updated.forEach { (k, v) -> applyFilterSelection(k, v) }
            },
            onReset = clearAllFilters,
            onDismiss = { showFilterSheet = false },
            testTagPrefix = "cash"
        )
    }

    // Owner Capital & Drawings GlassSheet (Step 7B-1)
    capitalSheetType?.let { initialType ->
        OwnerCapitalEntrySheet(
            initialEntryType = initialType,
            bankAccounts = data.bankAccounts,
            onDismiss = { capitalSheetType = null },
            onSave = { type, amountPaise, dateMs, mode, bankId, bankName, category, note ->
                callbacks.onRecordCapitalEntry(type, amountPaise, dateMs, mode, bankId, bankName, category, note)
                val label = if (type == com.example.core.model.Step7B1Constants.CAPITAL_INTRODUCED) {
                    "Capital introduced recorded"
                } else {
                    "Owner drawing recorded"
                }
                snackbar?.show(label, VanijyaSnackbarType.SUCCESS)
            }
        )
    }

    // Month Calendar Picker
    if (showCalendarPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDayStartMs)
        DatePickerDialog(
            onDismissRequest = { showCalendarPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { chosen ->
                            selectedDayStartMs = CashBankConstants.startOfDayMs(chosen)
                            dateRangePreset = "Today"
                        }
                        showCalendarPicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    // Custom Date Range Pickers
    if (showCustomStartPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = customStartMs)
        DatePickerDialog(
            onDismissRequest = { showCustomStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { customStartMs = CashBankConstants.startOfDayMs(it) }
                    showCustomStartPicker = false
                    showCustomEndPicker = true
                }) { Text("Next: End Date") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomStartPicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }

    if (showCustomEndPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = customEndMs)
        DatePickerDialog(
            onDismissRequest = { showCustomEndPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { customEndMs = CashBankConstants.endOfDayMs(it) }
                    showCustomEndPicker = false
                }) { Text("Apply Range") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomEndPicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = pickerState) }
    }

    // Manual Cash In / Cash Out / Cash Adjustment Sheet
    val activeModalMode = activeModalModeName?.let { runCatching { CashEntryModalMode.valueOf(it) }.getOrNull() }
    if (activeModalMode != null) {
        CashEntryEditorSheet(
            mode = activeModalMode,
            companyId = data.activeCompany?.id ?: "local",
            initialDateMs = selectedDayStartMs,
            parties = activeParties,
            onDismiss = { activeModalModeName = null },
            onSave = { entry ->
                callbacks.onSaveCashEntry(entry)
                activeModalModeName = null
                val msg = when (activeModalMode) {
                    CashEntryModalMode.CASH_IN -> "Cash In recorded (${Money(entry.amountPaise).formatIndian()})"
                    CashEntryModalMode.CASH_OUT -> "Cash Out recorded (${Money(entry.amountPaise).formatIndian()})"
                    CashEntryModalMode.ADJUSTMENT -> "Cash Adjustment recorded"
                }
                snackbar?.show(msg, VanijyaSnackbarType.SUCCESS)
            }
        )
    }

    // Close Day Sheet
    if (showCloseDaySheet) {
        CloseCashDaySheet(
            companyId = data.activeCompany?.id ?: "local",
            dayStartMs = selectedDayStartMs,
            expectedClosingPaise = selectedDayExactSummary.closingBalancePaise,
            existingRecord = existingClosingRecord,
            onDismiss = { showCloseDaySheet = false },
            onSaveClosing = { record, postAdjustment ->
                callbacks.onSaveCashDayClosing(record.dayKey, record.toStorageString())
                if (postAdjustment && record.differencePaise != 0L) {
                    val now = System.currentTimeMillis()
                    val diff = record.differencePaise
                    callbacks.onSaveCashEntry(
                        CashEntryEntity(
                            id = UUID.randomUUID().toString(),
                            companyId = data.activeCompany?.id ?: "local",
                            entryNumber = "CADJ-${record.dayKey}",
                            entryDate = CashBankConstants.endOfDayMs(selectedDayStartMs),
                            direction = if (diff > 0L) CashBankConstants.DIR_IN else CashBankConstants.DIR_OUT,
                            entryType = CashBankConstants.TYPE_ADJUSTMENT,
                            amountPaise = kotlin.math.abs(diff),
                            category = "Cash Adjustment",
                            sourceType = CashBankConstants.SOURCE_ADJUSTMENT,
                            note = "Daily cash closing reconciliation (${CashBankUiUtils.formatDateShort(selectedDayStartMs)})",
                            adjustmentReason = record.note.ifBlank { "Physical cash count difference at day close" },
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                showCloseDaySheet = false
                snackbar?.show("Day closed for ${CashBankUiUtils.formatDateShort(selectedDayStartMs)}", VanijyaSnackbarType.SUCCESS)
            }
        )
    }

    // Cash Book PDF Preview
    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = "Cash Book",
            subtitle = periodLabel,
            onDismiss = { previewFile = null },
            onShare = { shared ->
                VanijyaPdfPrintAndShareHelper.sharePdf(
                    context = context,
                    file = shared,
                    chooserTitle = "Share Cash Book PDF"
                )
            },
            onPrint = { printed ->
                VanijyaPdfPrintAndShareHelper.printPdf(
                    context = context,
                    file = printed,
                    jobName = "Vanijya_Cash_Book"
                )
            },
            selectedAccentColor = previewAccent,
            onSelectAccentColor = { nextAccent ->
                callbacks.onUpdatePdfPrintSettings { it.copy(accentColor = nextAccent) }
                renderCashBookPdf(nextAccent, previewBw)
            },
            blackAndWhite = previewBw,
            onToggleBlackAndWhite = { nextBw ->
                callbacks.onUpdatePdfPrintSettings { it.copy(blackAndWhitePrint = nextBw) }
                renderCashBookPdf(previewAccent, nextBw)
            },
            renderVersion = previewVersion
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CashEntryEditorSheet(
    mode: CashEntryModalMode,
    companyId: String,
    initialDateMs: Long,
    parties: List<com.example.core.database.PartyEntity>,
    onDismiss: () -> Unit,
    onSave: (CashEntryEntity) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var direction by remember(mode) {
        mutableStateOf(
            if (mode == CashEntryModalMode.CASH_OUT) CashBankConstants.DIR_OUT else CashBankConstants.DIR_IN
        )
    }
    var category by remember(mode) {
        mutableStateOf(
            when (mode) {
                CashEntryModalMode.CASH_IN -> "Sales Cash"
                CashEntryModalMode.CASH_OUT -> "Shop Expenses"
                CashEntryModalMode.ADJUSTMENT -> "Cash Adjustment"
            }
        )
    }
    var selectedPartyId by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var referenceNo by remember { mutableStateOf("") }
    var entryDateMs by remember { mutableLongStateOf(initialDateMs) }
    var attachmentUri by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val attachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            attachmentUri = uri.toString()
        }
    }

    val title = when (mode) {
        CashEntryModalMode.CASH_IN -> "Record Cash In"
        CashEntryModalMode.CASH_OUT -> "Record Cash Out"
        CashEntryModalMode.ADJUSTMENT -> "Cash Adjustment"
    }
    val subtitle = when (mode) {
        CashEntryModalMode.ADJUSTMENT -> "Match book cash to physical drawer count (mandatory reason)"
        else -> "Posts directly to Cash Book with running balance & audit log"
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle,
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        isOutlined = true,
                        modifier = Modifier.weight(1f),
                        testTag = "cash_entry_cancel_btn"
                    )
                    VanijyaButton(
                        text = "Save Entry",
                        onClick = {
                            val paise = CashBankUiUtils.parseRupeesToPaise(amountText)
                            if (paise <= 0L) {
                                errorMessage = "Enter a valid positive amount."
                                return@VanijyaButton
                            }
                            if (mode == CashEntryModalMode.ADJUSTMENT && reason.isBlank()) {
                                errorMessage = "Reason is mandatory for a Cash Adjustment."
                                return@VanijyaButton
                            }
                            val now = System.currentTimeMillis()
                            val party = parties.firstOrNull { it.id == selectedPartyId }
                            val entryType = if (mode == CashEntryModalMode.ADJUSTMENT) {
                                CashBankConstants.TYPE_ADJUSTMENT
                            } else {
                                CashBankConstants.TYPE_MANUAL
                            }
                            val sourceType = if (mode == CashEntryModalMode.ADJUSTMENT) {
                                CashBankConstants.SOURCE_ADJUSTMENT
                            } else {
                                CashBankConstants.SOURCE_MANUAL
                            }
                            onSave(
                                CashEntryEntity(
                                    id = UUID.randomUUID().toString(),
                                    companyId = companyId,
                                    entryNumber = referenceNo.ifBlank {
                                        "${if (direction == CashBankConstants.DIR_IN) "CI" else "CO"}-${(now % 100000L).toString().padStart(5, '0')}"
                                    },
                                    entryDate = entryDateMs,
                                    direction = direction,
                                    entryType = entryType,
                                    amountPaise = paise,
                                    category = category,
                                    partyId = party?.id.orEmpty(),
                                    partyName = party?.name.orEmpty(),
                                    sourceType = sourceType,
                                    referenceNo = referenceNo.trim(),
                                    note = note.trim(),
                                    adjustmentReason = reason.trim(),
                                    attachmentUri = attachmentUri,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "cash_entry_save_btn"
                    )
                }
            }
        }
    ) {
        if (mode == CashEntryModalMode.ADJUSTMENT) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = direction == CashBankConstants.DIR_IN,
                    onClick = { direction = CashBankConstants.DIR_IN },
                    label = { Text("Add Cash (Surplus)") },
                    colors = vanijyaFilterChipColors(),
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = direction == CashBankConstants.DIR_OUT,
                    onClick = { direction = CashBankConstants.DIR_OUT },
                    label = { Text("Reduce Cash (Shortage)") },
                    colors = vanijyaFilterChipColors(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        OutlinedTextField(
            value = amountText,
            onValueChange = {
                amountText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12)
                errorMessage = null
            },
            label = { Text("Amount (₹)") },
            placeholder = { Text("0.00") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp),
            colors = vanijyaTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cash_entry_amount_input")
        )

        if (mode == CashEntryModalMode.ADJUSTMENT) {
            OutlinedTextField(
                value = reason,
                onValueChange = {
                    reason = it
                    errorMessage = null
                },
                label = { Text("Mandatory Adjustment Reason *") },
                placeholder = { Text("e.g., Physical cash drawer recount difference") },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = vanijyaTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cash_entry_reason_input")
            )
        }

        // Category selector
        Text(
            text = "Category",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CashBankConstants.defaultCashCategories.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat) },
                    colors = vanijyaFilterChipColors()
                )
            }
        }

        // Optional Party selector
        if (parties.isNotEmpty() && mode != CashEntryModalMode.ADJUSTMENT) {
            Text(
                text = "Party (Optional)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedPartyId.isEmpty(),
                    onClick = { selectedPartyId = "" },
                    label = { Text("None") },
                    colors = vanijyaFilterChipColors()
                )
                parties.take(12).forEach { party ->
                    FilterChip(
                        selected = selectedPartyId == party.id,
                        onClick = { selectedPartyId = party.id },
                        label = { Text(party.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note / Particulars") },
            placeholder = { Text("e.g., Counter cash collection or tea/courier bill") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = vanijyaTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cash_entry_note_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = referenceNo,
                onValueChange = { referenceNo = it },
                label = { Text("Voucher / Ref No") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { attachmentLauncher.launch(arrayOf("image/*", "application/pdf")) }
                    .testTag("cash_entry_attach_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = "Attach receipt",
                        tint = if (attachmentUri.isNotBlank()) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (attachmentUri.isNotBlank()) "Attached" else "Attach",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (attachmentUri.isNotBlank()) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = CoralError
            )
        }
    }
}

@Composable
private fun CloseCashDaySheet(
    companyId: String,
    dayStartMs: Long,
    expectedClosingPaise: Long,
    existingRecord: CashDayClosingRecord?,
    onDismiss: () -> Unit,
    onSaveClosing: (CashDayClosingRecord, Boolean) -> Unit
) {
    var countedText by remember(existingRecord, expectedClosingPaise) {
        val seedPaise = existingRecord?.countedCashPaise ?: expectedClosingPaise.coerceAtLeast(0L)
        mutableStateOf(
            if (seedPaise % 100L == 0L) (seedPaise / 100L).toString()
            else "${seedPaise / 100L}.${(seedPaise % 100L).toString().padStart(2, '0')}"
        )
    }
    var note by remember(existingRecord) { mutableStateOf(existingRecord?.note.orEmpty()) }
    var alsoPostAdjustment by remember { mutableStateOf(false) }

    val countedPaise = CashBankUiUtils.parseRupeesToPaise(countedText)
    val diffPaise = countedPaise - expectedClosingPaise

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Close Day • ${CashBankUiUtils.formatDateShort(dayStartMs)}",
        subtitle = "Record physical cash counted in drawer and verify variance",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        isOutlined = true,
                        modifier = Modifier.weight(1f)
                    )
                    VanijyaButton(
                        text = "Confirm Close Day",
                        onClick = {
                            val record = CashDayClosingRecord(
                                dayKey = CashBankConstants.dayKey(dayStartMs),
                                dayStartMs = dayStartMs,
                                expectedClosingPaise = expectedClosingPaise,
                                countedCashPaise = countedPaise,
                                differencePaise = diffPaise,
                                closedAtMs = System.currentTimeMillis(),
                                note = note.trim()
                            )
                            onSaveClosing(record, alsoPostAdjustment)
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "cash_close_day_confirm_btn"
                    )
                }
            }
        }
    ) {
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Expected Book Balance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = Money(expectedClosingPaise).formatIndian(),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Difference (Counted − Book)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val diffText = when {
                    diffPaise == 0L -> "₹0.00 (Matched)"
                    diffPaise > 0L -> "+${Money(diffPaise).formatIndian()} (Surplus)"
                    else -> "−${Money(-diffPaise).formatIndian()} (Shortage)"
                }
                Text(
                    text = diffText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = when {
                        diffPaise == 0L -> EmeraldPrimary
                        diffPaise > 0L -> PurchaseBlue
                        else -> CoralError
                    }
                )
            }
        }

        OutlinedTextField(
            value = countedText,
            onValueChange = { countedText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(12) },
            label = { Text("Physical Counted Cash (₹)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(14.dp),
            colors = vanijyaTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cash_counted_input")
        )

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Closing Note / Reason for Variance") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (diffPaise != 0L) {
            FilterChip(
                selected = alsoPostAdjustment,
                onClick = { alsoPostAdjustment = !alsoPostAdjustment },
                label = { Text("Also post Cash Adjustment for ${Money(kotlin.math.abs(diffPaise)).formatIndian()}") },
                colors = vanijyaFilterChipColors()
            )
        }
    }
}
