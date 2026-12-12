package com.example.feature.reports

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.SectionHeader
import com.example.core.designsystem.ToolGrid
import com.example.core.designsystem.ToolGridItem
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.BusinessInsightsEngine
import com.example.core.model.CashBankConstants
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.Money
import com.example.core.model.Step5BConstants
import com.example.core.model.Step6AConstants
import com.example.core.model.Step7B1Constants
import com.example.core.model.StockCostingMethod
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.feature.settings.CollapsibleSection
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.ToPayRed
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class DrillDownState(
    val title: String,
    val note: String,
    val txnIds: List<String> = emptyList(),
    val expenseIds: List<String> = emptyList()
)

@Composable
fun ReportsFoundationScreen(
    data: ReportsScreenData,
    hideAmounts: Boolean = false,
    decimals: Int = 2,
    pdfPrintSettings: PdfPrintSettings = PdfPrintSettings(),
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit = {},
    onBack: (() -> Unit)? = null,
    initialReportId: String? = null,
    callbacks: ReportsScreenCallbacks = ReportsScreenCallbacks()
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val appSnackbar = LocalVanijyaSnackbar.current
    val fallbackHostState = remember { SnackbarHostState() }
    val fallbackSnackbar = rememberVanijyaSnackbarController(fallbackHostState)
    val showMessage: (String, VanijyaSnackbarType) -> Unit = { msg, type ->
        (appSnackbar ?: fallbackSnackbar).show(msg, type = type)
    }

    val availableFys = remember(data.fyStartMonth) {
        FinancialYearRangeHelper.availableFinancialYears(fyStartMonth = data.fyStartMonth)
    }
    val defaultFyCode = remember(data.fyStartMonth) {
        FinancialYearRangeHelper.fyCodeFor(
            FinancialYearRangeHelper.fyStartYearFor(System.currentTimeMillis(), data.fyStartMonth)
        )
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }
    var selectedFyCode by rememberSaveable { mutableStateOf(defaultFyCode) }
    var activeReportId by rememberSaveable(initialReportId) { mutableStateOf<String?>(initialReportId) }
    var activeDatePreset by rememberSaveable { mutableStateOf("This FY") }
    var compareWithPrevious by rememberSaveable { mutableStateOf(false) }
    var includeDepreciation by rememberSaveable { mutableStateOf(true) }
    var customStartMs by rememberSaveable { mutableLongStateOf(0L) }
    var customEndMs by rememberSaveable { mutableLongStateOf(0L) }
    var showCustomDateDialog by remember { mutableStateOf(false) }

    var selectedPartyId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterItemCategory by rememberSaveable { mutableStateOf("All") }
    var filterWarehouse by rememberSaveable { mutableStateOf("All") }
    var filterSupplierId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterBankAccountId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterValuationMethodName by rememberSaveable { mutableStateOf(data.stockCostingMethod.name) }
    var filterDeadStockDays by rememberSaveable { mutableIntStateOf(60) }
    var filterExpiryHorizonDays by rememberSaveable { mutableIntStateOf(90) }
    var filterMovementType by rememberSaveable { mutableStateOf("All") }
    var filterExpenseGroupBy by rememberSaveable { mutableStateOf("Category") }
    var filterExpenseCategory by rememberSaveable { mutableStateOf("All") }
    var filterExpenseMode by rememberSaveable { mutableStateOf("All") }
    var filterLoanId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterStaffDepartment by rememberSaveable { mutableStateOf("All") }
    var filterStaffStatus by rememberSaveable { mutableStateOf("All") }
    var filterPayrollMonthKey by rememberSaveable { mutableStateOf("") }
    var filterPayrollEmployeeId by rememberSaveable { mutableStateOf<String?>(null) }
    var filterGstStatus by rememberSaveable { mutableStateOf("All") }
    var filterGstReturnType by rememberSaveable { mutableStateOf("All") }
    var filterSalesperson by rememberSaveable { mutableStateOf("All") }
    var filterOrderType by rememberSaveable { mutableStateOf("All") }
    var filterMarginGroupBy by rememberSaveable { mutableStateOf("Item") }

    val expandedSections = remember {
        mutableStateMapOf(
            "Financial Statements" to true,
            "Sales" to true,
            "Purchases" to false,
            "Parties" to false,
            "Stock" to false,
            "Cash and Bank" to false,
            "Expenses and Income" to false,
            "GST" to false,
            "Staff and Payroll" to false,
            "Tax and ITR" to false
        )
    }

    // Track report opens into Room recent history
    LaunchedEffect(activeReportId) {
        val opened = activeReportId
        if (!opened.isNullOrBlank()) {
            callbacks.onRecordReportOpened(opened)
        }
    }

    val activeFilters = remember(
        filterItemCategory, filterWarehouse, filterSupplierId, filterBankAccountId,
        filterValuationMethodName, filterDeadStockDays, filterExpiryHorizonDays,
        filterMovementType, filterExpenseGroupBy, filterExpenseCategory, filterExpenseMode,
        filterLoanId, filterStaffDepartment, filterStaffStatus, filterPayrollMonthKey,
        filterPayrollEmployeeId, filterGstStatus, filterGstReturnType, selectedFyCode,
        compareWithPrevious, includeDepreciation, customStartMs, customEndMs,
        filterSalesperson, filterOrderType, filterMarginGroupBy, data.stockCostingMethod
    ) {
        ReportFilterOptions(
            categoryName = filterItemCategory,
            warehouseName = filterWarehouse,
            supplierId = filterSupplierId,
            bankAccountId = filterBankAccountId,
            valuationMethod = runCatching { StockCostingMethod.valueOf(filterValuationMethodName) }
                .getOrDefault(data.stockCostingMethod),
            deadStockDays = filterDeadStockDays,
            expiryHorizonDays = filterExpiryHorizonDays,
            movementType = filterMovementType,
            expenseGroupBy = filterExpenseGroupBy,
            expenseCategory = filterExpenseCategory,
            expensePaymentMode = filterExpenseMode,
            loanId = filterLoanId,
            staffDepartment = filterStaffDepartment,
            staffStatus = filterStaffStatus,
            payrollMonthKey = filterPayrollMonthKey,
            payrollEmployeeId = filterPayrollEmployeeId,
            gstComplianceStatus = filterGstStatus,
            gstReturnType = filterGstReturnType,
            selectedFyCode = selectedFyCode,
            compareWithPrevious = compareWithPrevious,
            includeDepreciation = includeDepreciation,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            salesperson = filterSalesperson,
            orderType = filterOrderType,
            marginGroupBy = filterMarginGroupBy
        )
    }

    // Live PDF Preview State
    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewReport by remember { mutableStateOf<ReportCatalogEntry?>(null) }
    var previewPeriodPreset by remember { mutableStateOf("This FY") }
    var previewAccent by remember { mutableStateOf(pdfPrintSettings.accentColor) }
    var previewBw by remember { mutableStateOf(pdfPrintSettings.blackAndWhitePrint) }
    var previewRenderVersion by remember { mutableIntStateOf(0) }
    var drillDownState by remember { mutableStateOf<DrillDownState?>(null) }

    val openReportPdfPreview: (ReportCatalogEntry, String, PdfAccentColor, Boolean) -> Unit =
        { report, periodPreset, accent, bw ->
            val effectiveSettings = pdfPrintSettings.copy(accentColor = accent, blackAndWhitePrint = bw)
            val result = ReportPdfCatalogHelper.renderReportToPdf(
                context = context,
                reportId = report.id,
                data = data,
                datePreset = periodPreset,
                printSettings = effectiveSettings,
                selectedPartyId = selectedPartyId,
                filters = activeFilters
            )
            previewReport = report
            previewPeriodPreset = periodPreset
            previewAccent = accent
            previewBw = bw
            previewFile = result.file
            previewRenderVersion++
        }

    val handlePrintPdf: (ReportCatalogEntry, String) -> Unit = { report, periodPreset ->
        val result = ReportPdfCatalogHelper.renderReportToPdf(
            context = context,
            reportId = report.id,
            data = data,
            datePreset = periodPreset,
            printSettings = pdfPrintSettings,
            selectedPartyId = selectedPartyId,
            filters = activeFilters
        )
        val started = VanijyaPdfPrintAndShareHelper.printPdf(
            context = context,
            file = result.file,
            jobName = result.file.nameWithoutExtension
        )
        showMessage(
            if (started) "Sent ${report.title} to Print" else "PDF ready to print (${result.file.name})",
            VanijyaSnackbarType.SUCCESS
        )
    }

    val handleSharePdf: (ReportCatalogEntry, String) -> Unit = { report, periodPreset ->
        val result = ReportPdfCatalogHelper.renderReportToPdf(
            context = context,
            reportId = report.id,
            data = data,
            datePreset = periodPreset,
            printSettings = pdfPrintSettings,
            selectedPartyId = selectedPartyId,
            filters = activeFilters
        )
        VanijyaPdfPrintAndShareHelper.sharePdf(
            context = context,
            file = result.file,
            chooserTitle = "Share ${report.title} PDF",
            subject = "${report.title} - ${data.activeCompany?.businessName.orEmpty()}"
        )
        showMessage("Sharing ${report.title} PDF", VanijyaSnackbarType.INFO)
    }

    val handleExcelExport: (ReportCatalogEntry, String) -> Unit = { report, periodPreset ->
        val spec = ReportPdfCatalogHelper.buildReportSpec(
            reportId = report.id,
            data = data,
            datePreset = periodPreset,
            selectedPartyId = selectedPartyId,
            filters = activeFilters
        )
        val file = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(
            context = context,
            company = data.activeCompany,
            spec = spec
        )
        VanijyaReportSpreadsheetExporter.shareExcel(
            context = context,
            file = file,
            chooserTitle = "Share ${report.title} (Excel .xlsx)"
        )
        showMessage("Exported ${report.title} as Excel (.xlsx)", VanijyaSnackbarType.SUCCESS)
    }

    val handleCsvExport: (ReportCatalogEntry, String) -> Unit = { report, periodPreset ->
        val spec = ReportPdfCatalogHelper.buildReportSpec(
            reportId = report.id,
            data = data,
            datePreset = periodPreset,
            selectedPartyId = selectedPartyId,
            filters = activeFilters
        )
        val file = VanijyaReportSpreadsheetExporter.exportReportCsv(
            context = context,
            spec = spec
        )
        VanijyaReportSpreadsheetExporter.shareCsv(
            context = context,
            file = file,
            chooserTitle = "Share ${report.title} (CSV)"
        )
        showMessage("Exported ${report.title} as CSV", VanijyaSnackbarType.SUCCESS)
    }

    val allReports = ReportPdfCatalogHelper.allReports
    val favMap = remember(data.reportFavourites) { data.reportFavourites.associateBy { it.reportId } }
    val isReportStarred: (ReportCatalogEntry) -> Boolean = { entry ->
        favMap[entry.id]?.isFavourite ?: entry.isFavourite
    }
    val favourites = remember(allReports, favMap) {
        allReports.filter { isReportStarred(it) }
    }
    val recentReports = remember(allReports, data.reportFavourites) {
        val byId = allReports.associateBy { it.id }
        data.reportFavourites
            .filter { it.lastOpenedAtMs > 0L }
            .sortedByDescending { it.lastOpenedAtMs }
            .mapNotNull { byId[it.reportId] }
            .take(8)
    }
    val businessInsights = remember(data.transactions, data.txnLines, data.items, data.parties, data.expenses) {
        BusinessInsightsEngine.computeInsights(
            transactions = data.transactions,
            txnLines = data.txnLines,
            items = data.items,
            parties = data.parties,
            expenses = data.expenses
        )
    }
    val filteredReports = remember(allReports, selectedCategory, searchQuery) {
        allReports.filter { r ->
            (selectedCategory == "All" || r.category == selectedCategory) &&
                (searchQuery.isBlank() ||
                    r.title.contains(searchQuery, ignoreCase = true) ||
                    r.category.contains(searchQuery, ignoreCase = true) ||
                    r.subtitle.contains(searchQuery, ignoreCase = true))
        }
    }
    val grouped = remember(filteredReports) { filteredReports.groupBy { it.category } }
    val activeReport = remember(allReports, activeReportId) {
        allReports.firstOrNull { it.id == activeReportId }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Column(modifier = Modifier.fillMaxSize()) {
            // Pinned Header + Financial Year Switcher (stays visible even after scrolling down the catalogue)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(glass.pillFill)
                            .border(1.dp, glass.borderGradientStart, CircleShape)
                            .testTag("reports_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reports",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${allReports.size} offline reports • $selectedFyCode",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "fy_switcher",
                        label = "FY",
                        options = availableFys.map { FilterOption(it, it) },
                        selectedIds = setOf(selectedFyCode),
                        defaultOptionId = defaultFyCode,
                        testTag = "reports_fy_switcher"
                    ),
                    onSelectionChange = { ids -> ids.firstOrNull()?.let { selectedFyCode = it } }
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("reports_hub_screen"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 40.dp + navBottomPad),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

            // Search + Compact Category Dropdown Filter
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search P&L, Balance Sheet, GSTR-1, Margin...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "Search Reports")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilterBar(
                    filters = listOf(
                        FilterSpec(
                            key = "category",
                            label = "Group",
                            options = ReportPdfCatalogHelper.categories.map { FilterOption(it, it) },
                            selectedIds = setOf(selectedCategory),
                            defaultOptionId = "All",
                            testTag = "reports_group_dropdown"
                        )
                    ),
                    onFilterChange = { _, ids -> ids.firstOrNull()?.let { selectedCategory = it } },
                    onClearAll = {
                        selectedCategory = "All"
                        searchQuery = ""
                    },
                    resultSummary = "${filteredReports.size} report(s)",
                    testTagPrefix = "reports_catalog"
                )
            }

            // Report Group Tiles (4-column equal ToolGrid)
            if (searchQuery.isBlank() && selectedCategory == "All") {
                item(key = "reports_group_tiles") {
                    val groupTiles = remember(allReports) {
                        ReportPdfCatalogHelper.categories
                            .filter { it != "All" }
                            .mapNotNull { cat ->
                                val rep = allReports.firstOrNull { it.category == cat } ?: return@mapNotNull null
                                ToolGridItem(
                                    label = cat,
                                    icon = rep.icon,
                                    tint = rep.accent,
                                    onClick = { selectedCategory = cat },
                                    testTag = "reports_group_tile_${cat.lowercase().replace(" ", "_")}"
                                )
                            }
                    }
                    ToolGrid(
                        columns = 4,
                        items = groupTiles,
                        testTag = "reports_groups_tool_grid"
                    )
                }

                // Local Business Insights Card (zero network)
                item(key = "business_insights_top") {
                    BusinessInsightsCard(
                        insights = businessInsights,
                        hideAmounts = hideAmounts,
                        onOpenReport = { targetId -> activeReportId = targetId }
                    )
                }
            }

            // Favourites Horizontal Strip
            if (searchQuery.isBlank() && selectedCategory == "All" && favourites.isNotEmpty()) {
                item(key = "favourites_strip") {
                    SectionHeader(title = "Favourites (${favourites.size})")
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_favourites_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(favourites, key = { "fav_${it.id}" }) { rep ->
                            GlassCard(
                                modifier = Modifier
                                    .width(206.dp)
                                    .testTag("fav_card_${rep.id}"),
                                cornerRadius = 20.dp,
                                accentTint = rep.accent,
                                contentPadding = PaddingValues(14.dp),
                                onClick = { activeReportId = rep.id }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = rep.icon,
                                        contentDescription = rep.title,
                                        tint = rep.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Favourite",
                                        tint = GoldPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = rep.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = rep.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Recent Horizontal Strip
            if (searchQuery.isBlank() && selectedCategory == "All" && recentReports.isNotEmpty()) {
                item(key = "recent_strip") {
                    SectionHeader(title = "Recent")
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_recent_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(recentReports, key = { "recent_${it.id}" }) { rep ->
                            GlassCard(
                                modifier = Modifier.width(196.dp),
                                cornerRadius = 18.dp,
                                contentPadding = PaddingValues(12.dp),
                                onClick = { activeReportId = rep.id }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "Recent",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = rep.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = rep.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Category Sections (all 10 groups)
            grouped.forEach { (categoryName, reportsInGroup) ->
                item(key = "group_$categoryName") {
                    val forceExpand = searchQuery.isNotBlank() || selectedCategory != "All"
                    val stateMap = if (forceExpand) {
                        remember(categoryName, forceExpand) { mutableStateMapOf(categoryName to true) }
                    } else {
                        expandedSections
                    }
                    CollapsibleSection(
                        sectionKey = categoryName,
                        title = categoryName,
                        subtitle = "${reportsInGroup.size} report${if (reportsInGroup.size == 1) "" else "s"}",
                        defaultExpanded = categoryName == "Financial Statements" || categoryName == "Sales",
                        expandedStateMap = stateMap,
                        testTag = "reports_group_${categoryName.lowercase().replace(" ", "_")}"
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            reportsInGroup.forEachIndexed { idx, report ->
                                if (idx > 0) {
                                    HorizontalDivider(color = glass.subtleDivider)
                                }
                                val starred = isReportStarred(report)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 56.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { activeReportId = report.id }
                                        .padding(vertical = 6.dp, horizontal = 4.dp)
                                        .testTag("report_card_${report.id}"),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(report.accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = report.icon,
                                            contentDescription = report.title,
                                            tint = report.accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = report.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = report.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { callbacks.onToggleFavourite(report.id) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("report_star_btn_${report.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (starred) Icons.Default.Star else Icons.Outlined.StarBorder,
                                            contentDescription = if (starred) "Remove from favourites" else "Add to favourites",
                                            tint = if (starred) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Immutable Local Audit Trail Section
            if (data.auditLogs.isNotEmpty()) {
                item(key = "audit_header") {
                    SectionHeader(title = "Immutable Local Audit Trail (${data.auditLogs.size})")
                }
                items(data.auditLogs.take(15), key = { it.id }) { log ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text(
                            text = "${log.action} • by ${log.userName}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = log.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatter.format(Date(log.createdAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        }

        // ====================================================================
        // COMMON REPORT DETAIL SCREEN (Filters + Summary + Chart + Table + Overflow Export Menu + BottomActionBar)
        // ====================================================================
        if (activeReport != null) {
            val rep = activeReport
            BackHandler { activeReportId = null }
            val liveSpec = remember(rep.id, activeDatePreset, selectedPartyId, activeFilters, data) {
                ReportPdfCatalogHelper.buildReportSpec(rep.id, data, activeDatePreset, selectedPartyId, activeFilters)
            }
            var showOverflowMenu by remember { mutableStateOf(false) }
            val starred = isReportStarred(rep)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                glass.backgroundGradientStart,
                                glass.backgroundGradientMid,
                                glass.backgroundGradientEnd
                            )
                        )
                    )
                    .testTag("report_detail_screen")
            ) {
                // Top Bar with Back, Title/Period, Star, and Overflow Export Menu (PDF, Excel, CSV, Print, Share)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { activeReportId = null },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag("report_detail_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Reports",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                                Text(
                                    text = rep.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rep.category} • ${liveSpec.periodLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { callbacks.onToggleFavourite(rep.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("report_detail_star_btn")
                            ) {
                                Icon(
                                    imageVector = if (starred) Icons.Default.Star else Icons.Outlined.StarBorder,
                                    contentDescription = if (starred) "Unstar report" else "Star report",
                                    tint = if (starred) GoldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("report_detail_overflow_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Export and Share Options",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Export PDF") },
                                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            openReportPdfPreview(rep, activeDatePreset, pdfPrintSettings.accentColor, pdfPrintSettings.blackAndWhitePrint)
                                        }
                                    )
                                    if (rep.id != "payslip_sheet") {
                                        DropdownMenuItem(
                                            text = { Text("Export Excel (.xlsx)") },
                                            leadingIcon = { Icon(Icons.Default.TableView, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                handleExcelExport(rep, activeDatePreset)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Export CSV") },
                                            leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                handleCsvExport(rep, activeDatePreset)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Print") },
                                        leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            handlePrintPdf(rep, activeDatePreset)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Share PDF") },
                                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            handleSharePdf(rep, activeDatePreset)
                                        }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Unified Compact Dropdown FilterBar (Period + FY + Report-Specific Dropdowns + Clear all)
                    val detailFilterSpecs = remember(
                        rep.id, rep.category, activeDatePreset, selectedFyCode, availableFys,
                        filterItemCategory, filterWarehouse, filterSupplierId, filterBankAccountId,
                        filterValuationMethodName, filterDeadStockDays, filterExpiryHorizonDays,
                        filterMovementType, filterExpenseGroupBy, filterExpenseCategory,
                        filterExpenseMode, filterLoanId, filterStaffDepartment, filterStaffStatus,
                        filterPayrollMonthKey, filterPayrollEmployeeId, filterGstStatus,
                        filterGstReturnType, filterSalesperson, filterOrderType, filterMarginGroupBy,
                        selectedPartyId, data
                    ) {
                        buildDetailFilterSpecs(
                            rep = rep,
                            data = data,
                            activeDatePreset = activeDatePreset,
                            selectedFyCode = selectedFyCode,
                            defaultFyCode = defaultFyCode,
                            availableFys = availableFys,
                            selectedPartyId = selectedPartyId,
                            filters = activeFilters
                        )
                    }

                    FilterBar(
                        filters = detailFilterSpecs,
                        onFilterChange = { k, ids ->
                            val v = ids.firstOrNull() ?: return@FilterBar
                            when (k) {
                                "date" -> {
                                    activeDatePreset = v
                                    if (v == "Custom") showCustomDateDialog = true
                                }
                                "fy" -> selectedFyCode = v
                                "party" -> selectedPartyId = v
                                "cat" -> filterItemCategory = v
                                "wh" -> filterWarehouse = v
                                "sup" -> filterSupplierId = if (v == "ALL") null else v
                                "val_method" -> filterValuationMethodName = v
                                "dead_days" -> filterDeadStockDays = v.toIntOrNull() ?: 60
                                "exp_days" -> filterExpiryHorizonDays = v.toIntOrNull() ?: 90
                                "mv_type" -> filterMovementType = v
                                "bank" -> filterBankAccountId = if (v == "DEFAULT") null else v
                                "group_by" -> filterExpenseGroupBy = v
                                "exp_cat" -> filterExpenseCategory = v
                                "exp_mode" -> filterExpenseMode = v
                                "loan" -> filterLoanId = if (v == "ALL") null else v
                                "dept" -> filterStaffDepartment = v
                                "staff_status" -> filterStaffStatus = v
                                "month" -> filterPayrollMonthKey = if (v == "LATEST") "" else v
                                "employee" -> filterPayrollEmployeeId = if (v == "ALL") null else v
                                "gst_status" -> filterGstStatus = v
                                "gst_type" -> filterGstReturnType = v
                                "salesperson" -> filterSalesperson = v
                                "order_type" -> filterOrderType = v
                                "margin_group" -> filterMarginGroupBy = v
                            }
                        },
                        onClearAll = {
                            activeDatePreset = "This FY"
                            selectedFyCode = defaultFyCode
                            compareWithPrevious = false
                            includeDepreciation = true
                            filterItemCategory = "All"
                            filterWarehouse = "All"
                            filterSupplierId = null
                            filterBankAccountId = null
                            filterValuationMethodName = data.stockCostingMethod.name
                            filterDeadStockDays = 60
                            filterExpiryHorizonDays = 90
                            filterMovementType = "All"
                            filterExpenseGroupBy = "Category"
                            filterExpenseCategory = "All"
                            filterExpenseMode = "All"
                            filterLoanId = null
                            filterStaffDepartment = "All"
                            filterStaffStatus = "All"
                            filterPayrollMonthKey = ""
                            filterPayrollEmployeeId = null
                            filterGstStatus = "All"
                            filterGstReturnType = "All"
                            filterSalesperson = "All"
                            filterOrderType = "All"
                            filterMarginGroupBy = "Item"
                        },
                        resultSummary = "${liveSpec.rows.size} row(s) • ${liveSpec.periodLabel}",
                        testTagPrefix = "report_detail"
                    )

                    // KPI Summary Strip Card
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_summary_card"),
                        cornerRadius = 20.dp,
                        accentTint = rep.accent,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text(
                            text = "${liveSpec.title} Summary",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = liveSpec.filtersApplied,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        liveSpec.kpiBoxes.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEachIndexed { idx, kpi ->
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = kpi.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (hideAmounts && kpi.value.contains("₹")) "₹••••" else kpi.value,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (kpi.subtitle.isNotBlank()) {
                                            Text(
                                                text = kpi.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    // Inline Vector Chart Preview (when report defines a chart)
                    liveSpec.chart?.let { chartSpec ->
                        ReportChartPreviewCard(chart = chartSpec, hideAmounts = hideAmounts)
                    }

                    // Interactive Financial Statement Views with Drill-Down OR Generic Data Table
                    when (rep.id) {
                        "pnl" -> {
                            val pnl = remember(data, activeDatePreset, activeFilters) {
                                ReportPdfCatalogHelper.computeProfitAndLossFor(data, activeDatePreset, activeFilters)
                            }
                            ProfitAndLossStatementView(
                                pnl = pnl,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                onToggleDepreciation = { includeDepreciation = it },
                                onToggleCompare = { compareWithPrevious = it },
                                onDrillDown = { line ->
                                    drillDownState = DrillDownState(
                                        title = line.label,
                                        note = line.drillDownNote,
                                        txnIds = line.drillDownTxnIds,
                                        expenseIds = line.drillDownExpenseIds
                                    )
                                }
                            )
                        }
                        "balancesheet" -> {
                            val bs = remember(data, activeDatePreset, activeFilters) {
                                ReportPdfCatalogHelper.computeBalanceSheetFor(data, activeDatePreset, activeFilters)
                            }
                            BalanceSheetStatementView(
                                bs = bs,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                onToggleDepreciation = { includeDepreciation = it },
                                onOpenOpeningBalancesWizard = callbacks.onOpenOpeningBalancesWizard,
                                onDrillDown = { line ->
                                    drillDownState = DrillDownState(
                                        title = line.label,
                                        note = line.drillDownNote,
                                        txnIds = line.drillDownTxnIds,
                                        expenseIds = line.drillDownExpenseIds
                                    )
                                }
                            )
                        }
                        "trial_balance" -> {
                            val tb = remember(data, activeDatePreset, activeFilters) {
                                ReportPdfCatalogHelper.computeTrialBalanceFor(data, activeDatePreset, activeFilters)
                            }
                            TrialBalanceStatementView(
                                tb = tb,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                onDrillDown = { row ->
                                    drillDownState = DrillDownState(
                                        title = row.accountHead,
                                        note = row.drillDownNote.ifBlank { "${row.group} ledger head" },
                                        txnIds = row.drillDownTxnIds,
                                        expenseIds = row.drillDownExpenseIds
                                    )
                                }
                            )
                        }
                        "cash_flow" -> {
                            val cf = remember(data, activeDatePreset, activeFilters) {
                                ReportPdfCatalogHelper.computeCashFlowFor(data, activeDatePreset, activeFilters)
                            }
                            CashFlowStatementView(
                                cf = cf,
                                hideAmounts = hideAmounts,
                                decimals = decimals
                            )
                        }
                        else -> {
                            // Unified Data Table Preview Card
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Text(
                                    text = "Data Table (${liveSpec.rows.size} row${if (liveSpec.rows.size == 1) "" else "s"})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                if (liveSpec.rows.isEmpty()) {
                                    Text(
                                        text = liveSpec.emptyMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    liveSpec.rows.take(25).forEachIndexed { idx, r ->
                                        if (idx > 0) HorizontalDivider(color = glass.subtleDivider.copy(alpha = 0.6f))
                                        val leftText = r.cells.take(2).joinToString(" • ") { it.text }.trim(' ', '•')
                                        val rightText = r.cells.lastOrNull { it.text.isNotBlank() }?.text.orEmpty()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = leftText.ifBlank { r.cells.firstOrNull()?.text.orEmpty() },
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = if (r.style.forceBold || r.style.kind != com.example.core.pdf.PdfTableRowKind.NORMAL) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (hideAmounts) "•••" else rightText,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    if (liveSpec.rows.size > 25) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "Showing 25 of ${liveSpec.rows.size} rows. Export PDF, Excel, or CSV for the full table.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Pinned BottomActionBar (standard app-wide pattern)
                BottomActionBar(testTag = "report_detail_bottom_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VanijyaButton(
                            text = "Preview PDF",
                            icon = Icons.Default.PictureAsPdf,
                            onClick = {
                                openReportPdfPreview(
                                    rep,
                                    activeDatePreset,
                                    pdfPrintSettings.accentColor,
                                    pdfPrintSettings.blackAndWhitePrint
                                )
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("report_detail_pdf_btn")
                        )
                        if (rep.id != "payslip_sheet") {
                            VanijyaButton(
                                text = "Excel",
                                icon = Icons.Default.TableView,
                                isOutlined = true,
                                onClick = { handleExcelExport(rep, activeDatePreset) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("report_detail_excel_btn")
                            )
                        }
                    }
                }
            }
        }

        // Custom Date Range Dialog
        if (showCustomDateDialog) {
            CustomDateRangeQuickDialog(
                fyCode = selectedFyCode,
                fyStartMonth = data.fyStartMonth,
                onDismiss = { showCustomDateDialog = false },
                onApply = { start, end ->
                    customStartMs = start
                    customEndMs = end
                    activeDatePreset = "Custom"
                    showCustomDateDialog = false
                }
            )
        }

        // Drill-down GlassSheet for Financial Statements
        val currentDrill = drillDownState
        if (currentDrill != null) {
            StatementDrillDownSheet(
                title = currentDrill.title,
                note = currentDrill.note,
                txnIds = currentDrill.txnIds,
                expenseIds = currentDrill.expenseIds,
                allTransactions = data.transactions,
                allExpenses = data.expenses,
                hideAmounts = hideAmounts,
                decimals = decimals,
                onDismiss = { drillDownState = null }
            )
        }

        // Full-Screen PDF Preview Dialog
        val currentPreviewFile = previewFile
        val currentPreviewRep = previewReport
        if (currentPreviewFile != null && currentPreviewRep != null) {
            ZoomablePdfPreviewDialog(
                pdfFile = currentPreviewFile,
                title = currentPreviewRep.title,
                subtitle = "${currentPreviewRep.category} • ${ReportPdfCatalogHelper.resolvePeriodLabel(previewPeriodPreset, activeFilters, data.fyStartMonth)}",
                onDismiss = {
                    previewFile = null
                    previewReport = null
                },
                onShare = { file ->
                    VanijyaPdfPrintAndShareHelper.sharePdf(
                        context = context,
                        file = file,
                        chooserTitle = "Share ${currentPreviewRep.title} PDF",
                        subject = "${currentPreviewRep.title} - ${data.activeCompany?.businessName.orEmpty()}"
                    )
                    showMessage("Shared ${file.name}", VanijyaSnackbarType.INFO)
                },
                onPrint = { file ->
                    val started = VanijyaPdfPrintAndShareHelper.printPdf(
                        context = context,
                        file = file,
                        jobName = file.nameWithoutExtension
                    )
                    showMessage(
                        if (started) "Sent ${currentPreviewRep.title} to Print" else "Ready to print ${file.name}",
                        VanijyaSnackbarType.SUCCESS
                    )
                },
                onSavedToDownloads = { path ->
                    showMessage("Saved PDF to $path", VanijyaSnackbarType.SUCCESS)
                },
                selectedAccentColor = previewAccent,
                onSelectAccentColor = { nextAccent ->
                    onUpdatePdfPrintSettings { cur -> cur.copy(accentColor = nextAccent) }
                    openReportPdfPreview(currentPreviewRep, previewPeriodPreset, nextAccent, previewBw)
                },
                blackAndWhite = previewBw,
                onToggleBlackAndWhite = { nextBw ->
                    onUpdatePdfPrintSettings { cur -> cur.copy(blackAndWhitePrint = nextBw) }
                    openReportPdfPreview(currentPreviewRep, previewPeriodPreset, previewAccent, nextBw)
                },
                renderVersion = previewRenderVersion
            )
        }

        if (appSnackbar == null) {
            VanijyaSnackbarHost(
                hostState = fallbackHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

private fun buildDetailFilterSpecs(
    rep: ReportCatalogEntry,
    data: ReportsScreenData,
    activeDatePreset: String,
    selectedFyCode: String,
    defaultFyCode: String,
    availableFys: List<String>,
    selectedPartyId: String?,
    filters: ReportFilterOptions
): List<FilterSpec> = buildList {
    // 1. Date Range Preset (all 9 presets including Yesterday, Last FY, Custom)
    add(
        FilterSpec(
            key = "date",
            label = "Period",
            options = Step7B1Constants.reportDatePresets.map { FilterOption(it, it) },
            selectedIds = setOf(activeDatePreset),
            defaultOptionId = "This FY",
            testTag = "report_filter_date"
        )
    )
    // 2. Financial Year Switcher
    add(
        FilterSpec(
            key = "fy",
            label = "FY",
            options = availableFys.map { FilterOption(it, it) },
            selectedIds = setOf(selectedFyCode),
            defaultOptionId = defaultFyCode,
            testTag = "report_filter_fy"
        )
    )

    // 3. Report-specific dropdowns
    if (rep.id in setOf("pnl", "balancesheet", "trial_balance", "stock_valuation", "stock_summary", "dead_stock")) {
        add(
            FilterSpec(
                key = "val_method",
                label = "Stock Method",
                options = StockCostingMethod.entries.map { FilterOption(it.name, it.label) },
                selectedIds = setOf((filters.valuationMethod ?: data.stockCostingMethod).name),
                defaultOptionId = data.stockCostingMethod.name,
                testTag = "report_filter_valuation"
            )
        )
    }
    if (rep.id == "sale_by_salesperson") {
        val persons = (listOf("All") + data.transactions.map { it.soldBy.ifBlank { "Owner / Unassigned" } }.distinct().sorted()).distinct()
        add(
            FilterSpec(
                key = "salesperson",
                label = "Salesperson",
                options = persons.map { FilterOption(it, it) },
                selectedIds = setOf(filters.salesperson),
                defaultOptionId = "All",
                testTag = "report_filter_salesperson"
            )
        )
    }
    if (rep.id == "pending_orders") {
        add(
            FilterSpec(
                key = "order_type",
                label = "Order Type",
                options = listOf("All", "Sale Orders", "Purchase Orders").map { FilterOption(it, it) },
                selectedIds = setOf(filters.orderType),
                defaultOptionId = "All",
                testTag = "report_filter_order_type"
            )
        )
    }
    if (rep.id == "margin_analysis") {
        add(
            FilterSpec(
                key = "margin_group",
                label = "Group By",
                options = listOf("Item", "Category").map { FilterOption(it, it) },
                selectedIds = setOf(filters.marginGroupBy),
                defaultOptionId = "Item",
                testTag = "report_filter_margin_group"
            )
        )
    }
    if (rep.id in setOf("dead_stock", "slow_moving_items")) {
        add(
            FilterSpec(
                key = "dead_days",
                label = "Idle Days",
                options = listOf(30, 60, 90, 180).map { FilterOption(it.toString(), "$it+ days") },
                selectedIds = setOf(filters.deadStockDays.toString()),
                defaultOptionId = "60",
                testTag = "report_filter_dead_days"
            )
        )
    }
    if (rep.id == "expiry_report") {
        add(
            FilterSpec(
                key = "exp_days",
                label = "Horizon",
                options = listOf("30" to "30 days", "60" to "60 days", "90" to "90 days", "0" to "All Batches").map { FilterOption(it.first, it.second) },
                selectedIds = setOf(filters.expiryHorizonDays.toString()),
                defaultOptionId = "90",
                testTag = "report_filter_expiry_days"
            )
        )
    }
    if (rep.id == "item_movement_ledger") {
        add(
            FilterSpec(
                key = "mv_type",
                label = "Movement",
                options = listOf("All", "Purchase", "Sale", "Adjustment", "Transfer", "Production", "Return").map { FilterOption(it, it) },
                selectedIds = setOf(filters.movementType),
                defaultOptionId = "All",
                testTag = "report_filter_movement"
            )
        )
    }
    if (rep.category == "Stock" && rep.id != "item_movement_ledger") {
        val cats = (listOf("All") + data.itemCategories.filter { !it.isDeleted }.map { it.name } + data.items.filter { !it.isDeleted }.map { it.categoryName })
            .filter { it.isNotBlank() }.distinct()
        if (cats.size > 1) {
            add(
                FilterSpec(
                    key = "cat",
                    label = "Category",
                    options = cats.map { FilterOption(it, if (it == "All") "All Categories" else it) },
                    selectedIds = setOf(filters.categoryName),
                    defaultOptionId = "All",
                    testTag = "report_filter_category"
                )
            )
        }
        val whs = (listOf("All") + data.warehouses.filter { !it.isDeleted }.map { it.name } + data.items.filter { !it.isDeleted }.map { it.warehouseName })
            .filter { it.isNotBlank() }.distinct()
        if (whs.size > 1) {
            add(
                FilterSpec(
                    key = "wh",
                    label = "Godown",
                    options = whs.map { FilterOption(it, if (it == "All") "All Godowns" else it) },
                    selectedIds = setOf(filters.warehouseName),
                    defaultOptionId = "All",
                    testTag = "report_filter_warehouse"
                )
            )
        }
    }
    if (rep.category == "Purchases") {
        val sups = data.parties.filter { !it.isDeleted && (it.partyType == "SUPPLIER" || it.partyType == "BOTH") }
        if (sups.isNotEmpty()) {
            add(
                FilterSpec(
                    key = "sup",
                    label = "Supplier",
                    options = listOf(FilterOption("ALL", "All Suppliers")) + sups.map { FilterOption(it.id, it.name) },
                    selectedIds = setOf(filters.supplierId ?: "ALL"),
                    defaultOptionId = "ALL",
                    testTag = "report_filter_supplier"
                )
            )
        }
    }
    if (rep.id == "party_statement") {
        val activeParties = data.parties.filter { !it.isDeleted }
        if (activeParties.isNotEmpty()) {
            add(
                FilterSpec(
                    key = "party",
                    label = "Party",
                    options = activeParties.map { FilterOption(it.id, it.name) },
                    selectedIds = setOf(selectedPartyId ?: activeParties.first().id),
                    defaultOptionId = activeParties.first().id,
                    testTag = "report_filter_party"
                )
            )
        }
    }
    if (rep.id == "bank_statement") {
        val activeBanks = data.bankAccounts.filter { !it.isDeleted }
        if (activeBanks.isNotEmpty()) {
            add(
                FilterSpec(
                    key = "bank",
                    label = "Bank",
                    options = listOf(FilterOption("DEFAULT", "Default Account")) +
                        activeBanks.map { FilterOption(it.id, "${it.accountName} ${CashBankConstants.maskAccountNumber(it.accountNumber)}") },
                    selectedIds = setOf(filters.bankAccountId ?: "DEFAULT"),
                    defaultOptionId = "DEFAULT",
                    testTag = "report_filter_bank"
                )
            )
        }
    }
    if (rep.category == "Expenses and Income") {
        if (rep.id == "expense_report") {
            add(
                FilterSpec(
                    key = "group_by",
                    label = "Group by",
                    options = listOf("Category", "Vendor", "Month").map { FilterOption(it, it) },
                    selectedIds = setOf(filters.expenseGroupBy),
                    defaultOptionId = "Category",
                    testTag = "report_filter_exp_group"
                )
            )
        }
        if (rep.id in setOf("expense_report", "expense_transactions")) {
            val expCats = (listOf("All") + data.expenseCategories.filter { !it.isDeleted }.map { it.name } + data.expenses.filter { !it.isDeleted }.map { it.categoryName })
                .filter { it.isNotBlank() }.distinct()
            add(
                FilterSpec(
                    key = "exp_cat",
                    label = "Category",
                    options = expCats.map { FilterOption(it, it) },
                    selectedIds = setOf(filters.expenseCategory),
                    defaultOptionId = "All",
                    testTag = "report_filter_exp_cat"
                )
            )
        }
        if (rep.id in setOf("expense_report", "expense_transactions", "other_income_report")) {
            add(
                FilterSpec(
                    key = "exp_mode",
                    label = "Mode",
                    options = (listOf("All") + Step5BConstants.expensePaymentModes).map { FilterOption(it, it) },
                    selectedIds = setOf(filters.expensePaymentMode),
                    defaultOptionId = "All",
                    testTag = "report_filter_exp_mode"
                )
            )
        }
        if (rep.id in setOf("loan_statement", "emi_schedule")) {
            val activeLoans = data.loans.filter { !it.isDeleted }
            if (activeLoans.isNotEmpty()) {
                add(
                    FilterSpec(
                        key = "loan",
                        label = "Loan",
                        options = listOf(FilterOption("ALL", "All Loans")) + activeLoans.map { FilterOption(it.id, it.loanName) },
                        selectedIds = setOf(filters.loanId ?: "ALL"),
                        defaultOptionId = "ALL",
                        testTag = "report_filter_loan"
                    )
                )
            }
        }
    }
    if (rep.category == "Staff and Payroll") {
        val depts = listOf("All") + (Step6AConstants.defaultDepartments + data.employees.map { it.department }.filter { it.isNotBlank() }).distinct().sorted()
        add(
            FilterSpec(
                key = "dept",
                label = "Department",
                options = depts.map { FilterOption(it, it) },
                selectedIds = setOf(filters.staffDepartment),
                defaultOptionId = "All",
                testTag = "report_filter_dept"
            )
        )
        val runMonths = data.payrollRuns.filter { !it.isDeleted }.map { it.monthKey }.distinct().sortedDescending()
        if (rep.id in setOf("salary_register", "pf_esi_pt_summary", "salary_payments_report", "payslip_sheet") && runMonths.isNotEmpty()) {
            add(
                FilterSpec(
                    key = "month",
                    label = "Month",
                    options = listOf(FilterOption("LATEST", "Latest")) + runMonths.map { mk ->
                        val (y, m) = Step6AConstants.parseMonthKey(mk)
                        FilterOption(mk, Step6AConstants.formatMonthLabel(y, m))
                    },
                    selectedIds = setOf(filters.payrollMonthKey.ifBlank { "LATEST" }),
                    defaultOptionId = "LATEST",
                    testTag = "report_filter_month"
                )
            )
        }
    }
    if (rep.id in setOf("gst_filing_status", "gst_changes_after_filing")) {
        add(
            FilterSpec(
                key = "gst_type",
                label = "Return",
                options = listOf("All", "GSTR-1", "GSTR-3B", "IFF", "CMP-08", "GSTR-9").map { FilterOption(it, it) },
                selectedIds = setOf(filters.gstReturnType),
                defaultOptionId = "All",
                testTag = "report_filter_gst_type"
            )
        )
    }
    if (rep.id == "gst_filing_status") {
        add(
            FilterSpec(
                key = "gst_status",
                label = "Status",
                options = listOf("All" to "All", "UPCOMING" to "Upcoming", "DUE_SOON" to "Due soon", "OVERDUE" to "Overdue", "FILED" to "Filed").map { FilterOption(it.first, it.second) },
                selectedIds = setOf(filters.gstComplianceStatus),
                defaultOptionId = "All",
                testTag = "report_filter_gst_status"
            )
        )
    }
}

@Composable
private fun CustomDateRangeQuickDialog(
    fyCode: String,
    fyStartMonth: Int,
    onDismiss: () -> Unit,
    onApply: (Long, Long) -> Unit
) {
    val now = System.currentTimeMillis()
    val dayMs = 24L * 60L * 60L * 1000L
    val fmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val fyStartYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, now, fyStartMonth)
    val (fyStart, fyEnd) = FinancialYearRangeHelper.fyBoundsMs(fyStartYr, fyStartMonth)

    val quickSpans = listOf(
        Triple("Last 7 Days", now - 6L * dayMs, now),
        Triple("Last 30 Days", now - 29L * dayMs, now),
        Triple("Last 90 Days", now - 89L * dayMs, now),
        Triple("First Half of $fyCode", fyStart, fyStart + 182L * dayMs),
        Triple("Second Half of $fyCode", fyStart + 183L * dayMs, fyEnd)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
        title = { Text("Select Custom Date Range") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quickSpans.forEach { (label, s, e) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onApply(s, e) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${fmt.format(Date(s))} – ${fmt.format(Date(e))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
