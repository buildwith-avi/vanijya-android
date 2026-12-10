package com.example.feature.items

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Money
import com.example.core.pdf.BarcodeLabelPrintConfig
import com.example.core.pdf.BarcodeLabelsAndCataloguePdfGenerator
import com.example.core.pdf.CatalogueLayoutMode
import com.example.core.pdf.DigitalCatalogueConfig
import com.example.core.pdf.LabelPrintItem
import com.example.core.pdf.LabelSheetLayout
import com.example.core.pdf.PdfShareMode
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.feature.settings.CollapsibleSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BarcodeLabelsScreen(
    company: CompanyEntity?,
    items: List<ItemEntity>,
    decimals: Int = 2,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = rememberVanijyaSnackbarController()

    var selectedLayout by remember { mutableStateOf(LabelSheetLayout.A4_24_UP) }
    var showBusinessName by remember { mutableStateOf(true) }
    var showMrp by remember { mutableStateOf(true) }
    var showHsnGst by remember { mutableStateOf(false) }
    var showCutGuides by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var previewFile by remember { mutableStateOf<File?>(null) }

    val copyCounts = remember(items) {
        mutableStateMapOf<String, Int>().apply {
            items.take(3).forEach { put(it.id, 1) }
        }
    }

    val filteredItems = remember(items, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) items else items.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.itemCode.contains(q, ignoreCase = true) ||
                it.barcode.contains(q, ignoreCase = true)
        }
    }

    val totalLabels = copyCounts.values.sum()

    GlassBackgroundBox(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            snackbarHost = { VanijyaSnackbarHost(snackbar.hostState) },
            bottomBar = {
                BottomActionBar(includeImeInsets = true) {
                    VanijyaButton(
                        text = if (isGenerating) "Generating…" else "Preview Labels PDF ($totalLabels)",
                        icon = Icons.Default.Print,
                        enabled = totalLabels > 0 && !isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("labels_generate_pdf_btn"),
                        onClick = {
                            val requests = items.mapNotNull { item ->
                                val c = copyCounts[item.id] ?: 0
                                if (c > 0) LabelPrintItem(item, c) else null
                            }
                            if (requests.isEmpty()) {
                                snackbar.show("Select at least one item", VanijyaSnackbarType.WARNING)
                                return@VanijyaButton
                            }
                            isGenerating = true
                            scope.launch {
                                val res = runCatching {
                                    withContext(Dispatchers.IO) {
                                        BarcodeLabelsAndCataloguePdfGenerator.generateBarcodeLabelsPdf(
                                            context = context,
                                            company = company,
                                            items = requests,
                                            config = BarcodeLabelPrintConfig(
                                                layout = selectedLayout,
                                                showBusinessName = showBusinessName,
                                                showMrp = showMrp,
                                                showHsnGst = showHsnGst,
                                                showCutGuides = showCutGuides,
                                                decimals = decimals
                                            )
                                        )
                                    }
                                }
                                isGenerating = false
                                res.onSuccess { generated ->
                                    previewFile = generated.file
                                }.onFailure { err ->
                                    snackbar.show(err.message ?: "Failed to generate labels PDF", VanijyaSnackbarType.ERROR)
                                }
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("labels_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Barcode & Price Labels",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Print A4 sticker sheets or 50×25 mm thermal labels offline",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "label_sheet_layout") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Sticker Sheet Layout",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    LabelSheetLayout.entries.forEach { layout ->
                                        FilterChip(
                                            selected = selectedLayout == layout,
                                            onClick = { selectedLayout = layout },
                                            label = { Text(layout.title) },
                                            colors = vanijyaFilterChipColors(),
                                            modifier = Modifier.testTag("label_layout_${layout.name.lowercase()}")
                                        )
                                    }
                                }
                                Text(
                                    text = selectedLayout.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item(key = "label_fields") {
                        val fieldsExpandedMap = remember { mutableStateMapOf<String, Boolean>() }
                        CollapsibleSection(
                            sectionKey = "labels_fields",
                            title = "Fields on Label",
                            subtitle = listOfNotNull(
                                if (showBusinessName) "Business" else null,
                                "Name & Barcode",
                                if (showMrp) "MRP" else null,
                                if (showHsnGst) "HSN/GST" else null
                            ).joinToString(" • "),
                            defaultExpanded = false,
                            expandedStateMap = fieldsExpandedMap,
                            testTag = "labels_fields_section"
                        ) {
                            LabelToggleRow("Business name", showBusinessName) { showBusinessName = it }
                            LabelToggleRow("Show MRP", showMrp) { showMrp = it }
                            LabelToggleRow("Show HSN & GST %", showHsnGst) { showHsnGst = it }
                            LabelToggleRow("Dashed cut guides (A4)", showCutGuides) { showCutGuides = it }
                        }
                    }

                    item(key = "label_search_controls") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search items by name, SKU, or barcode") },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("labels_search_input")
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        filteredItems.forEach { copyCounts[it.id] = 1 }
                                        snackbar.show("Added 1 label per item", VanijyaSnackbarType.INFO)
                                    },
                                    label = { Text("All × 1") },
                                    colors = vanijyaFilterChipColors(),
                                    modifier = Modifier.testTag("labels_select_all_btn")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        filteredItems.forEach {
                                            val stock = it.currentStockQty.toInt().coerceIn(1, 50)
                                            copyCounts[it.id] = stock
                                        }
                                        snackbar.show("Matched copies to stock qty (max 50)", VanijyaSnackbarType.INFO)
                                    },
                                    label = { Text("Match Stock Qty") },
                                    colors = vanijyaFilterChipColors()
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { copyCounts.clear() },
                                    label = { Text("Clear") },
                                    colors = vanijyaFilterChipColors()
                                )
                            }
                        }
                    }

                    if (filteredItems.isEmpty()) {
                        item(key = "labels_empty") {
                            VanijyaEmptyState(
                                icon = Icons.Default.QrCode2,
                                title = "No items available",
                                description = "Add items in Stock first to print barcode and price labels."
                            )
                        }
                    } else {
                        items(filteredItems, key = { it.id }) { item ->
                            val copies = copyCounts[item.id] ?: 0
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Money(item.salePricePaise).formatIndian(decimals = decimals)} • ${item.barcode.ifBlank { item.itemCode.ifBlank { "Auto SKU" } }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                val next = (copies - 1).coerceAtLeast(0)
                                                if (next == 0) copyCounts.remove(item.id) else copyCounts[item.id] = next
                                            },
                                            modifier = Modifier.testTag("label_dec_${item.id}")
                                        ) {
                                            Icon(Icons.Default.Remove, contentDescription = "Decrease copies")
                                        }
                                        Text(
                                            text = copies.toString(),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        IconButton(
                                            onClick = { copyCounts[item.id] = (copies + 1).coerceAtMost(500) },
                                            modifier = Modifier.testTag("label_inc_${item.id}")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Increase copies")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = "Barcode & Price Labels",
            subtitle = "${selectedLayout.title} • $totalLabels label(s)",
            onDismiss = { previewFile = null },
            onShare = { f -> VanijyaPdfPrintAndShareHelper.sharePdf(context, f, "Share Barcode Labels") },
            onShareAsImage = { f -> VanijyaPdfPrintAndShareHelper.sharePdfAsImage(context, f, "Share Labels as Image") },
            onPrint = { f -> VanijyaPdfPrintAndShareHelper.printPdf(context, f, "Vanijya Labels") },
            onSavedToDownloads = { name -> snackbar.show("Saved $name to Downloads", VanijyaSnackbarType.SUCCESS) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DigitalCatalogueScreen(
    company: CompanyEntity?,
    items: List<ItemEntity>,
    decimals: Int = 2,
    showVanijyaFooter: Boolean = true,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = rememberVanijyaSnackbarController()

    var catalogueTitle by remember { mutableStateOf("Product Catalogue") }
    var layoutMode by remember { mutableStateOf(CatalogueLayoutMode.PHOTO_GRID) }
    var selectedCategory by remember { mutableStateOf("All") }
    var inStockOnly by remember { mutableStateOf(false) }
    var showSalePrice by remember { mutableStateOf(true) }
    var showMrp by remember { mutableStateOf(true) }
    var showHsnGst by remember { mutableStateOf(true) }
    var showStockStatus by remember { mutableStateOf(true) }
    var showUpiQr by remember { mutableStateOf(!company?.upiId.isNullOrBlank()) }
    var isGenerating by remember { mutableStateOf(false) }
    var previewFile by remember { mutableStateOf<File?>(null) }

    val categories = remember(items) {
        listOf("All") + items.mapNotNull { it.categoryName.trim().takeIf(String::isNotBlank) }.distinct().sorted()
    }

    val filteredItems = remember(items, selectedCategory, inStockOnly) {
        items.filter { item ->
            val catOk = selectedCategory == "All" || item.categoryName.equals(selectedCategory, ignoreCase = true)
            val stockOk = !inStockOnly || item.itemType.equals("SERVICE", ignoreCase = true) || item.currentStockQty > 0L
            catOk && stockOk
        }
    }

    val selectedIds = remember(items) {
        mutableStateMapOf<String, Boolean>().apply {
            items.forEach { put(it.id, true) }
        }
    }

    val activeSelectedItems = filteredItems.filter { selectedIds[it.id] == true }

    GlassBackgroundBox(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            snackbarHost = { VanijyaSnackbarHost(snackbar.hostState) },
            bottomBar = {
                BottomActionBar(includeImeInsets = true) {
                    VanijyaButton(
                        text = if (isGenerating) "Building Catalogue…" else "Preview Catalogue (${activeSelectedItems.size})",
                        icon = Icons.Default.AutoStories,
                        enabled = activeSelectedItems.isNotEmpty() && !isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("catalogue_generate_btn"),
                        onClick = {
                            isGenerating = true
                            scope.launch {
                                val res = runCatching {
                                    withContext(Dispatchers.IO) {
                                        BarcodeLabelsAndCataloguePdfGenerator.generateProductCataloguePdf(
                                            context = context,
                                            company = company,
                                            items = activeSelectedItems,
                                            config = DigitalCatalogueConfig(
                                                title = catalogueTitle.ifBlank { "Product Catalogue" },
                                                subtitle = if (selectedCategory == "All") "" else selectedCategory,
                                                layoutMode = layoutMode,
                                                showSalePrice = showSalePrice,
                                                showMrp = showMrp,
                                                showHsnGst = showHsnGst,
                                                showStockStatus = showStockStatus,
                                                showUpiQr = showUpiQr,
                                                showVanijyaFooter = showVanijyaFooter,
                                                decimals = decimals
                                            )
                                        )
                                    }
                                }
                                isGenerating = false
                                res.onSuccess { generated ->
                                    previewFile = generated.file
                                }.onFailure { err ->
                                    snackbar.show(err.message ?: "Failed to build catalogue", VanijyaSnackbarType.ERROR)
                                }
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("catalogue_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Digital Product Catalogue",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Share offline as PDF or WhatsApp-ready PNG images",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "cat_header_options") {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = catalogueTitle,
                                    onValueChange = { catalogueTitle = it },
                                    label = { Text("Catalogue Title") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = vanijyaTextFieldColors(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("catalogue_title_input")
                                )
                                Text(
                                    text = "Layout",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CatalogueLayoutMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = layoutMode == mode,
                                            onClick = { layoutMode = mode },
                                            label = { Text(mode.label) },
                                            colors = vanijyaFilterChipColors(),
                                            modifier = Modifier.testTag("catalogue_mode_${mode.name.lowercase()}")
                                        )
                                    }
                                    FilterChip(
                                        selected = inStockOnly,
                                        onClick = { inStockOnly = !inStockOnly },
                                        label = { Text("In-stock only") },
                                        colors = vanijyaFilterChipColors()
                                    )
                                }
                                if (categories.size > 1) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        categories.forEach { cat ->
                                            FilterChip(
                                                selected = selectedCategory == cat,
                                                onClick = { selectedCategory = cat },
                                                label = { Text(cat) },
                                                colors = vanijyaFilterChipColors()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "cat_display_toggles") {
                        val optionsExpandedMap = remember { mutableStateMapOf<String, Boolean>() }
                        CollapsibleSection(
                            sectionKey = "catalogue_options",
                            title = "Display Options",
                            subtitle = listOfNotNull(
                                if (showSalePrice) "Price" else null,
                                if (showMrp) "MRP" else null,
                                if (showHsnGst) "HSN/GST" else null,
                                if (showStockStatus) "Stock" else null,
                                if (showUpiQr) "UPI QR" else null
                            ).joinToString(" • "),
                            defaultExpanded = false,
                            expandedStateMap = optionsExpandedMap,
                            testTag = "catalogue_options_section"
                        ) {
                            LabelToggleRow("Show Sale Price", showSalePrice) { showSalePrice = it }
                            LabelToggleRow("Show MRP", showMrp) { showMrp = it }
                            LabelToggleRow("Show HSN & GST %", showHsnGst) { showHsnGst = it }
                            LabelToggleRow("Show Stock Availability", showStockStatus) { showStockStatus = it }
                            LabelToggleRow("Include UPI Payment QR", showUpiQr) { showUpiQr = it }
                        }
                    }

                    item(key = "cat_select_bar") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Items (${activeSelectedItems.size} of ${filteredItems.size} selected)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = false,
                                    onClick = { filteredItems.forEach { selectedIds[it.id] = true } },
                                    label = { Text("All") },
                                    colors = vanijyaFilterChipColors()
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { filteredItems.forEach { selectedIds[it.id] = false } },
                                    label = { Text("None") },
                                    colors = vanijyaFilterChipColors()
                                )
                            }
                        }
                    }

                    if (filteredItems.isEmpty()) {
                        item(key = "cat_empty") {
                            VanijyaEmptyState(
                                icon = Icons.Default.AutoStories,
                                title = "No items match this filter",
                                description = "Try switching category or turning off In-stock only."
                            )
                        }
                    } else {
                        items(filteredItems, key = { it.id }) { item ->
                            val checked = selectedIds[item.id] == true
                            GlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedIds[item.id] = !checked }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { selectedIds[item.id] = it },
                                        modifier = Modifier.testTag("catalogue_item_chk_${item.id}")
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Money(item.salePricePaise).formatIndian(decimals = decimals)} • ${item.categoryName.ifBlank { item.primaryUnit }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val isReady = item.currentStockQty > 0L || item.itemType.equals("SERVICE", ignoreCase = true)
                                    StatusChip(
                                        text = if (isReady) "Ready" else "Out",
                                        color = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(start = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = catalogueTitle.ifBlank { "Product Catalogue" },
            subtitle = "${layoutMode.label} • ${activeSelectedItems.size} item(s)",
            defaultShareMode = PdfShareMode.PDF,
            onDismiss = { previewFile = null },
            onShare = { f -> VanijyaPdfPrintAndShareHelper.sharePdf(context, f, "Share Product Catalogue PDF") },
            onShareAsImage = { f -> VanijyaPdfPrintAndShareHelper.sharePdfAsImage(context, f, "Share Catalogue Images") },
            onPrint = { f -> VanijyaPdfPrintAndShareHelper.printPdf(context, f, catalogueTitle) },
            onSavedToDownloads = { name -> snackbar.show("Saved $name to Downloads", VanijyaSnackbarType.SUCCESS) }
        )
    }
}

@Composable
private fun LabelToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
