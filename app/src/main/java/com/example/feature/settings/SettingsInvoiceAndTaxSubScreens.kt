package com.example.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.core.database.AppPreferencesState
import com.example.core.database.CompanyEntity
import com.example.core.database.TaxRateEntity
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaSwitchColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.SalesDocTypes
import androidx.compose.material.icons.filled.Bluetooth
import com.example.core.pdf.PdfCopyType
import com.example.core.pdf.PdfFontSize
import com.example.core.pdf.PdfLabelLanguage
import com.example.core.pdf.PdfLogoSize
import com.example.core.pdf.PdfPaperSize
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.PdfReportGroup
import com.example.core.pdf.PdfShareMode
import com.example.core.pdf.PdfTemplate
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private fun formatTaxRatePct(bps: Int): String =
    if (bps % 100 == 0) "${bps / 100}%" else "${bps / 100.0}%"

// ============================================================================
// HUB: SETTINGS > BILLING > INVOICE AND PRINT (SHORT 6-ROW LIST + TAX SUMMARY)
// ============================================================================

@Composable
fun InvoiceAndPrintHubSubScreen(
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?,
    taxRates: List<TaxRateEntity>,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onNavigate: (SettingsDestination) -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val context = LocalContext.current
    val printSettings = prefs.pdfPrintSettings.copy(showVanijyaFooter = prefs.showVanijyaPdfFooter)
    val invoiceTemplate = printSettings.templateFor(SalesDocTypes.TAX_INVOICE)
    val nextInvoiceNoPreview = "${prefs.invoicePrefix}${prefs.invoiceStartingNumber.toString().padStart(4, '0')}"
    val fyLabel = if (prefs.fyStartMonth == 1) "FY Jan" else "FY Apr"
    val activeColumnsCount = listOf(
        printSettings.showHsnColumn,
        printSettings.showDiscountColumn,
        printSettings.showUnitColumn,
        printSettings.showGstAmountColumn,
        printSettings.showSerialOrBatch,
        printSettings.showEinvoiceBlock
    ).count { it }
    val activeBrandItems = buildList {
        if (printSettings.showLogo) add("Logo")
        if (printSettings.showSignature) add("Signature")
        if (printSettings.showUpiQr) add("UPI QR")
        if (printSettings.showBankDetails) add("Bank")
    }.ifEmpty { listOf("None") }.joinToString(", ")
    val copiesSummary = printSettings.effectiveCopies().joinToString(", ") { it.displayName }
    val printerSummary = if (printSettings.thermalPrinterAddress.isNotBlank()) {
        "${printSettings.thermalPrinterName.ifBlank { printSettings.thermalPrinterAddress }} • ${printSettings.thermalPaperWidthMm} mm"
    } else {
        "Not paired • ${printSettings.thermalPaperWidthMm} mm"
    }
    val activeTaxCount = taxRates.count { it.isActive }

    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewRenderVersion by remember { mutableIntStateOf(0) }

    SettingsSubScreenScaffold(
        title = "Invoice and print",
        subtitle = "Short, focused print & invoice preferences",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        screenTestTag = "settings_sub_invoice_print",
        headerTrailing = {
            OutlinedButton(
                onClick = {
                    previewFile = generateSamplePreviewPdf(
                        context = context,
                        company = activeCompany,
                        docType = SalesDocTypes.TAX_INVOICE,
                        settings = printSettings,
                        template = invoiceTemplate
                    )
                    previewRenderVersion++
                },
                modifier = Modifier.testTag("settings_pdf_live_preview_btn")
            ) {
                Icon(Icons.Default.Visibility, contentDescription = "Preview Invoice PDF", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Preview")
            }
        }
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Invoice & Print Setup") {
                SettingsRow(
                    title = "Numbering",
                    summary = "Next: $nextInvoiceNoPreview • $fyLabel",
                    icon = Icons.Default.FormatListNumbered,
                    highlighted = highlightedKey == "invoice_prefix",
                    testTag = "settings_row_invoice_numbering",
                    onClick = { onNavigate(SettingsDestination.INVOICE_NUMBERING) }
                )
                SettingsRowDivider()
                SettingsColorRow(
                    title = "Templates and colours",
                    colorName = printSettings.accentColorFor(SalesDocTypes.TAX_INVOICE).displayName,
                    colorInt = printSettings.accentColorFor(SalesDocTypes.TAX_INVOICE).colorInt,
                    isBlackAndWhite = printSettings.blackAndWhitePrint,
                    helperText = invoiceTemplate.displayName,
                    highlighted = highlightedKey == "invoice_color",
                    testTag = "settings_row_invoice_templates_colors",
                    onClick = { onNavigate(SettingsDestination.INVOICE_TEMPLATES_COLORS) }
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Columns to show on invoice",
                    summary = "$activeColumnsCount of 6 columns & blocks shown",
                    icon = Icons.Default.ViewColumn,
                    highlighted = highlightedKey == "col_hsn",
                    testTag = "settings_row_invoice_columns",
                    onClick = { onNavigate(SettingsDestination.INVOICE_COLUMNS) }
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Terms, notes and footer",
                    summary = if (printSettings.showVanijyaFooter) "Per-doc terms • Vanijya footer On" else "Per-doc terms • Vanijya footer Off",
                    icon = Icons.Default.Description,
                    highlighted = highlightedKey == "terms_text",
                    testTag = "settings_row_invoice_terms",
                    onClick = { onNavigate(SettingsDestination.INVOICE_TERMS_FOOTER) }
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Signature, logo and QR",
                    summary = activeBrandItems,
                    icon = Icons.Default.Draw,
                    highlighted = highlightedKey == "toggle_logo",
                    testTag = "settings_row_invoice_sig_logo_qr",
                    onClick = { onNavigate(SettingsDestination.INVOICE_SIGNATURE_LOGO_QR) }
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Copies, paper size & sharing",
                    summary = "${printSettings.paperSize.displayName} • ${printSettings.defaultShareMode.displayName} • $copiesSummary",
                    icon = Icons.Default.Print,
                    highlighted = highlightedKey == "paper_size",
                    testTag = "settings_row_invoice_copies_paper",
                    onClick = { onNavigate(SettingsDestination.INVOICE_COPIES_PAPER) }
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Thermal Bluetooth printer",
                    summary = printerSummary,
                    icon = Icons.Default.Bluetooth,
                    highlighted = highlightedKey == "thermal_printer",
                    testTag = "settings_row_thermal_printer",
                    onClick = { onNavigate(SettingsDestination.INVOICE_THERMAL_PRINTER) }
                )
            }
        }

        // One-line Tax rates summary row (never expands slabs here)
        item {
            SettingsGroupCard(sectionTitle = "GST & Taxes") {
                SettingsRow(
                    title = "Tax rates",
                    summary = "$activeTaxCount active",
                    icon = Icons.Default.Percent,
                    testTag = "settings_invoice_tax_rates_summary_row",
                    onClick = { onNavigate(SettingsDestination.TAX_RATES) }
                )
            }
        }
    }

    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = "Preview: Tax Invoice",
            subtitle = activeCompany?.businessName ?: "Sample Preview",
            onDismiss = { previewFile = null },
            onShare = { f -> VanijyaPdfPrintAndShareHelper.sharePdf(context, f, "Share Sample PDF") },
            onPrint = { f -> VanijyaPdfPrintAndShareHelper.printPdf(context, f, "Vanijya Preview") },
            selectedTemplate = invoiceTemplate,
            onSelectTemplate = { nextTpl ->
                onUpdatePdfPrintSettings { cur ->
                    cur.copy(templateByDocType = cur.templateByDocType + (SalesDocTypes.TAX_INVOICE to nextTpl))
                }
                val updated = printSettings.copy(
                    templateByDocType = printSettings.templateByDocType + (SalesDocTypes.TAX_INVOICE to nextTpl)
                )
                previewFile = generateSamplePreviewPdf(context, activeCompany, SalesDocTypes.TAX_INVOICE, updated, nextTpl)
                previewRenderVersion++
            },
            blackAndWhite = printSettings.blackAndWhitePrint,
            onToggleBlackAndWhite = { nextBw ->
                val updated = printSettings.copy(blackAndWhitePrint = nextBw)
                onUpdatePdfPrintSettings { updated }
                previewFile = generateSamplePreviewPdf(context, activeCompany, SalesDocTypes.TAX_INVOICE, updated, invoiceTemplate)
                previewRenderVersion++
            },
            renderVersion = previewRenderVersion
        )
    }
}

// ============================================================================
// SUB-SCREEN 2.1: INVOICE NUMBERING
// ============================================================================

@Composable
fun InvoiceNumberingSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    expandedSections: MutableMap<String, Boolean>,
    onBack: () -> Unit,
    onSaveInvoiceSettings: (String, Long, Int) -> Unit
) {
    val fieldColors = vanijyaTextFieldColors()
    val snackbar = rememberVanijyaSnackbarController()

    var prefixDraft by remember(prefs.invoicePrefix) { mutableStateOf(prefs.invoicePrefix) }
    var startingNoDraft by remember(prefs.invoiceStartingNumber) {
        mutableStateOf(prefs.invoiceStartingNumber.toString())
    }
    var fyMonthDraft by remember(prefs.fyStartMonth) { mutableIntStateOf(prefs.fyStartMonth) }

    val parsedStart = startingNoDraft.toLongOrNull()?.coerceAtLeast(1L) ?: prefs.invoiceStartingNumber
    val hasUnsaved = prefixDraft != prefs.invoicePrefix ||
        startingNoDraft != prefs.invoiceStartingNumber.toString() ||
        fyMonthDraft != prefs.fyStartMonth

    val nextPreview = "${prefixDraft.trim()}${parsedStart.toString().padStart(4, '0')}"

    SettingsSubScreenScaffold(
        title = "Numbering",
        subtitle = "Next invoice: $nextPreview",
        showBackButton = showBackButton,
        onBack = onBack,
        hasUnsavedChanges = hasUnsaved,
        onSave = {
            onSaveInvoiceSettings(prefixDraft.trim(), parsedStart, fyMonthDraft)
            snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
        },
        onCancel = {
            prefixDraft = prefs.invoicePrefix
            startingNoDraft = prefs.invoiceStartingNumber.toString()
            fyMonthDraft = prefs.fyStartMonth
        },
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_invoice_numbering"
    ) {
        item {
            SettingsGroupCard(
                sectionTitle = "Tax Invoice Sequence",
                contentPadding = PaddingValues(16.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_next_invoice_preview")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Next Invoice Preview",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = nextPreview,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = prefixDraft,
                        onValueChange = { prefixDraft = it },
                        label = { Text("Invoice Prefix") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("settings_invoice_prefix_input")
                    )
                    OutlinedTextField(
                        value = startingNoDraft,
                        onValueChange = { startingNoDraft = it.filter(Char::isDigit).take(6) },
                        label = { Text("Next No.") },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(0.75f)
                            .testTag("settings_invoice_starting_no_input")
                    )
                }
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Financial Year") {
                SettingsSegmentedChoiceRow(
                    title = "Financial year starts in",
                    helperText = "Controls fiscal-year series rollover and reports",
                    options = listOf(4 to "April (Indian FY)", 1 to "January (Calendar)"),
                    selectedValue = fyMonthDraft,
                    onSelected = { fyMonthDraft = it },
                    highlighted = highlightedKey == "invoice_prefix",
                    testTagPrefix = "settings_fy_month"
                )
            }
        }

        item {
            CollapsibleSection(
                sectionKey = "numbering_other_docs",
                title = "Other Document Series Preview",
                subtitle = "Quotations, Purchase Bills, Challans, Notes & Receipts",
                defaultExpanded = false,
                expandedStateMap = expandedSections,
                testTag = "settings_numbering_other_docs_section"
            ) {
                val padded = parsedStart.toString().padStart(4, '0')
                CONFIGURABLE_DOC_TYPES.filter { it.first != SalesDocTypes.TAX_INVOICE }.forEach { (docType, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${SalesDocTypes.defaultPrefix(docType)}$padded",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// SUB-SCREEN 2.2: TEMPLATES AND COLOURS
// ============================================================================

@Composable
fun InvoiceTemplatesColorsSubScreen(
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val context = LocalContext.current
    val snackbar = rememberVanijyaSnackbarController()
    val printSettings = prefs.pdfPrintSettings.copy(showVanijyaFooter = prefs.showVanijyaPdfFooter)

    var selectedDocType by rememberSaveable { mutableStateOf(SalesDocTypes.TAX_INVOICE) }
    var showColorPickerSheet by remember { mutableStateOf(false) }
    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewRenderVersion by remember { mutableIntStateOf(0) }

    val selectedTemplate = printSettings.templateFor(selectedDocType)
    val selectedAccent = printSettings.accentColorFor(selectedDocType)

    SettingsSubScreenScaffold(
        title = "Templates and colours",
        subtitle = "${selectedTemplate.displayName} • ${if (printSettings.blackAndWhitePrint) "Black & White" else selectedAccent.displayName}",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_templates_colors"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Template per Document Type") {
                SettingsDropdownRow(
                    title = "Document type",
                    currentValueLabel = configurableDocTypeLabel(selectedDocType),
                    options = CONFIGURABLE_DOC_TYPES,
                    selectedValue = selectedDocType,
                    helperText = "${selectedTemplate.displayName} • ${if (printSettings.blackAndWhitePrint) "B&W" else selectedAccent.displayName}",
                    testTag = "settings_doctype_dropdown",
                    onSelect = { selectedDocType = it }
                )
                SettingsRowDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Choose template",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    InvoiceTemplateThumbnailStrip(
                        selectedTemplate = selectedTemplate,
                        accentColorInt = selectedAccent.colorInt,
                        blackAndWhite = printSettings.blackAndWhitePrint,
                        logoUri = activeCompany?.logoUri,
                        onSelectTemplate = { tpl ->
                            onUpdatePdfPrintSettings { cur ->
                                cur.copy(templateByDocType = cur.templateByDocType + (selectedDocType to tpl))
                            }
                            snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                        }
                    )
                }
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Accent Colour & Print Mode") {
                SettingsColorRow(
                    title = "Accent colour (${configurableDocTypeLabel(selectedDocType)})",
                    colorName = selectedAccent.displayName,
                    colorInt = selectedAccent.colorInt,
                    isBlackAndWhite = printSettings.blackAndWhitePrint,
                    helperText = "Tap to choose colour swatch & live mini preview",
                    highlighted = highlightedKey == "invoice_color",
                    testTag = "settings_invoice_color_row",
                    onClick = { showColorPickerSheet = true }
                )
            }
        }

        item {
            VanijyaButton(
                text = "Open Full Sample PDF Preview",
                icon = Icons.Default.PictureAsPdf,
                onClick = {
                    previewFile = generateSamplePreviewPdf(
                        context = context,
                        company = activeCompany,
                        docType = selectedDocType,
                        settings = printSettings,
                        template = selectedTemplate
                    )
                    previewRenderVersion++
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "settings_open_live_preview_btn"
            )
        }
    }

    if (showColorPickerSheet) {
        InvoiceAccentColorPickerSheet(
            businessName = activeCompany?.businessName?.ifBlank { "Your business" } ?: "Your business",
            selectedColor = selectedAccent,
            blackAndWhite = printSettings.blackAndWhitePrint,
            selectedTemplate = selectedTemplate,
            logoUri = activeCompany?.logoUri,
            onSelectColor = { swatch ->
                onUpdatePdfPrintSettings {
                    it.copy(
                        accentColor = if (selectedDocType == SalesDocTypes.TAX_INVOICE) swatch else it.accentColor,
                        accentColorByDocType = it.accentColorByDocType + (selectedDocType to swatch),
                        blackAndWhitePrint = false
                    )
                }
                showColorPickerSheet = false
                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
            },
            onToggleBlackAndWhite = { enabled ->
                onUpdatePdfPrintSettings { it.copy(blackAndWhitePrint = enabled) }
                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
            },
            onDismiss = { showColorPickerSheet = false }
        )
    }

    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = "Preview: ${configurableDocTypeLabel(selectedDocType)}",
            subtitle = activeCompany?.businessName ?: "Sample Preview",
            onDismiss = { previewFile = null },
            onShare = { f -> VanijyaPdfPrintAndShareHelper.sharePdf(context, f, "Share Sample PDF") },
            onShareAsImage = { f -> VanijyaPdfPrintAndShareHelper.sharePdfAsImage(context, f, "Share Sample Image") },
            defaultShareMode = printSettings.defaultShareMode,
            onPrint = { f -> VanijyaPdfPrintAndShareHelper.printPdf(context, f, "Vanijya Preview") },
            selectedTemplate = selectedTemplate,
            onSelectTemplate = { nextTpl ->
                onUpdatePdfPrintSettings { cur ->
                    cur.copy(templateByDocType = cur.templateByDocType + (selectedDocType to nextTpl))
                }
                val updated = printSettings.copy(
                    templateByDocType = printSettings.templateByDocType + (selectedDocType to nextTpl)
                )
                previewFile = generateSamplePreviewPdf(context, activeCompany, selectedDocType, updated, nextTpl)
                previewRenderVersion++
            },
            selectedAccentColor = selectedAccent,
            onSelectAccentColor = { nextColor ->
                val updated = printSettings.copy(
                    accentColor = if (selectedDocType == SalesDocTypes.TAX_INVOICE) nextColor else printSettings.accentColor,
                    accentColorByDocType = printSettings.accentColorByDocType + (selectedDocType to nextColor),
                    blackAndWhitePrint = false
                )
                onUpdatePdfPrintSettings { updated }
                previewFile = generateSamplePreviewPdf(context, activeCompany, selectedDocType, updated, selectedTemplate)
                previewRenderVersion++
            },
            blackAndWhite = printSettings.blackAndWhitePrint,
            onToggleBlackAndWhite = { nextBw ->
                val updated = printSettings.copy(blackAndWhitePrint = nextBw)
                onUpdatePdfPrintSettings { updated }
                previewFile = generateSamplePreviewPdf(context, activeCompany, selectedDocType, updated, selectedTemplate)
                previewRenderVersion++
            },
            renderVersion = previewRenderVersion
        )
    }
}

// ============================================================================
// SUB-SCREEN 2.3: COLUMNS TO SHOW ON INVOICE
// ============================================================================

@Composable
fun InvoiceColumnsSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    expandedSections: MutableMap<String, Boolean>,
    onBack: () -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val ps = prefs.pdfPrintSettings

    fun saveToggle(update: (PdfPrintSettings) -> PdfPrintSettings) {
        onUpdatePdfPrintSettings(update)
        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
    }

    SettingsSubScreenScaffold(
        title = "Columns to show on invoice",
        subtitle = "Instant save for item table columns",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_invoice_columns"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Item Table Columns") {
                SettingsSwitchRow(
                    title = "HSN / SAC column",
                    helperText = "Show HSN/SAC codes and HSN tax summary table",
                    checked = ps.showHsnColumn,
                    highlighted = highlightedKey == "col_hsn",
                    testTag = "settings_toggle_hsn",
                    onCheckedChange = { v -> saveToggle { it.copy(showHsnColumn = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Discount column",
                    helperText = "Show per-line discount values",
                    checked = ps.showDiscountColumn,
                    testTag = "settings_toggle_discount",
                    onCheckedChange = { v -> saveToggle { it.copy(showDiscountColumn = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Unit column",
                    helperText = "Show item unit (PCS, KG, BOX)",
                    checked = ps.showUnitColumn,
                    testTag = "settings_toggle_unit",
                    onCheckedChange = { v -> saveToggle { it.copy(showUnitColumn = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "GST amount column",
                    helperText = "Show tax amount per item line",
                    checked = ps.showGstAmountColumn,
                    testTag = "settings_toggle_gst_amt",
                    onCheckedChange = { v -> saveToggle { it.copy(showGstAmountColumn = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Serial / Batch details",
                    helperText = "Print batch numbers & serials under item names",
                    checked = ps.showSerialOrBatch,
                    testTag = "settings_toggle_batch_sn",
                    onCheckedChange = { v -> saveToggle { it.copy(showSerialOrBatch = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "e-Invoice block (IRN & QR)",
                    helperText = "Print IRN, Ack No, Ack Date and signed QR when saved on an invoice",
                    checked = ps.showEinvoiceBlock,
                    testTag = "settings_toggle_einvoice_block",
                    onCheckedChange = { v -> saveToggle { it.copy(showEinvoiceBlock = v) } }
                )
            }
        }

        item {
            CollapsibleSection(
                sectionKey = "columns_advanced",
                title = "Advanced",
                subtitle = "Delivery Challan price visibility",
                defaultExpanded = false,
                expandedStateMap = expandedSections,
                testTag = "settings_columns_advanced_section"
            ) {
                SettingsSwitchRow(
                    title = "Hide prices on Delivery Challan",
                    helperText = "Omit rates, taxes & totals on Challan PDFs",
                    checked = ps.hidePricesOnChallan,
                    testTag = "settings_toggle_challan_hide_prices",
                    onCheckedChange = { v -> saveToggle { it.copy(hidePricesOnChallan = v) } }
                )
            }
        }
    }
}

// ============================================================================
// SUB-SCREEN 2.4: TERMS, NOTES AND FOOTER
// ============================================================================

@Composable
fun InvoiceTermsFooterSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateShowVanijyaPdfFooter: (Boolean) -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val fieldColors = vanijyaTextFieldColors()
    val snackbar = rememberVanijyaSnackbarController()
    val ps = prefs.pdfPrintSettings

    val termsDocOptions = remember {
        listOf("DEFAULT" to "Default (All documents)") + CONFIGURABLE_DOC_TYPES
    }
    var selectedTermsKey by rememberSaveable { mutableStateOf("DEFAULT") }

    val savedTermsForKey = if (selectedTermsKey == "DEFAULT") {
        ps.defaultTermsText
    } else {
        ps.termsByDocType[selectedTermsKey] ?: ps.defaultTermsText
    }

    var termsDraft by remember(selectedTermsKey, savedTermsForKey) { mutableStateOf(savedTermsForKey) }
    var footerDraft by remember(ps.footerText) { mutableStateOf(ps.footerText) }
    var thankYouDraft by remember(ps.thankYouLine) { mutableStateOf(ps.thankYouLine) }
    val hasUnsaved = termsDraft != savedTermsForKey ||
        footerDraft != ps.footerText ||
        thankYouDraft != ps.thankYouLine

    SettingsSubScreenScaffold(
        title = "Terms, notes and footer",
        subtitle = "Per-document terms, thank-you line & footer attribution",
        showBackButton = showBackButton,
        onBack = onBack,
        hasUnsavedChanges = hasUnsaved,
        onSave = {
            onUpdatePdfPrintSettings { cur ->
                val cleanedTerms = termsDraft.trim()
                if (selectedTermsKey == "DEFAULT") {
                    cur.copy(
                        defaultTermsText = cleanedTerms,
                        footerText = footerDraft.trim(),
                        thankYouLine = thankYouDraft.trim()
                    )
                } else {
                    val nextMap = if (cleanedTerms.isBlank() || cleanedTerms == cur.defaultTermsText.trim()) {
                        cur.termsByDocType - selectedTermsKey
                    } else {
                        cur.termsByDocType + (selectedTermsKey to cleanedTerms)
                    }
                    cur.copy(
                        termsByDocType = nextMap,
                        footerText = footerDraft.trim(),
                        thankYouLine = thankYouDraft.trim()
                    )
                }
            }
            snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
        },
        onCancel = {
            termsDraft = savedTermsForKey
            footerDraft = ps.footerText
            thankYouDraft = ps.thankYouLine
        },
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_terms_footer"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Terms by Document Type") {
                SettingsDropdownRow(
                    title = "Applies to",
                    currentValueLabel = termsDocOptions.firstOrNull { it.first == selectedTermsKey }?.second ?: "Default",
                    options = termsDocOptions,
                    selectedValue = selectedTermsKey,
                    helperText = "Customise offer terms for Quotations or standard terms for Invoices",
                    testTag = "settings_terms_doctype_dropdown",
                    onSelect = { selectedTermsKey = it }
                )
            }
        }

        item {
            SettingsGroupCard(
                sectionTitle = "Invoice Text",
                contentPadding = PaddingValues(16.dp)
            ) {
                OutlinedTextField(
                    value = termsDraft,
                    onValueChange = { termsDraft = it },
                    label = {
                        Text(
                            if (selectedTermsKey == "DEFAULT") "Default Terms & Conditions"
                            else "Terms for ${configurableDocTypeLabel(selectedTermsKey)}"
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_pdf_terms_input")
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = thankYouDraft,
                    onValueChange = { thankYouDraft = it },
                    label = { Text("Thank-You Line (Receipts & Invoices)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_pdf_thank_you_input")
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = footerDraft,
                    onValueChange = { footerDraft = it },
                    label = { Text("PDF Footer Message") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_pdf_footer_input")
                )
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Attribution") {
                SettingsSwitchRow(
                    title = "Show \"Generated by Vanijya\" footer",
                    helperText = "Display subtle attribution on PDF pages & shared company cards",
                    checked = prefs.showVanijyaPdfFooter,
                    highlighted = highlightedKey == "terms_text",
                    testTag = "settings_toggle_vanijya_footer",
                    onCheckedChange = { enabled ->
                        onUpdateShowVanijyaPdfFooter(enabled)
                        onUpdatePdfPrintSettings { it.copy(showVanijyaFooter = enabled) }
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
    }
}

// ============================================================================
// SUB-SCREEN 2.5: SIGNATURE, LOGO AND QR
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoiceSignatureLogoQrSubScreen(
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onSaveBusinessProfile: (CompanyEntity) -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val chipColors = vanijyaFilterChipColors()
    val ps = prefs.pdfPrintSettings
    val allDocTypesForBranding = remember {
        CONFIGURABLE_DOC_TYPES + (PdfPrintSettings.DOC_TYPE_PAYSLIP to "Salary Payslip")
    }

    fun saveToggle(update: (PdfPrintSettings) -> PdfPrintSettings) {
        onUpdatePdfPrintSettings(update)
        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
    }

    SettingsSubScreenScaffold(
        title = "Signature, logo and QR",
        subtitle = "Branding, logo size & per-document visibility",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_sig_logo_qr"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Master Display Controls") {
                SettingsSwitchRow(
                    title = "Company logo",
                    helperText = "Print business logo in document & report headers",
                    checked = ps.showLogo,
                    highlighted = highlightedKey == "toggle_logo",
                    testTag = "settings_toggle_logo",
                    onCheckedChange = { v -> saveToggle { it.copy(showLogo = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Authorised signature",
                    helperText = "Print transparent signature above signatory block on final page",
                    checked = ps.showSignature,
                    testTag = "settings_toggle_signature",
                    onCheckedChange = { v -> saveToggle { it.copy(showSignature = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Logo on thermal receipts",
                    helperText = "Prints compact monochrome logo at top of 58mm/80mm receipts (no signature)",
                    checked = ps.showLogoOnThermalReceipt,
                    testTag = "settings_toggle_thermal_logo",
                    onCheckedChange = { v -> saveToggle { it.copy(showLogoOnThermalReceipt = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "UPI QR code",
                    helperText = "Print scannable offline UPI QR code",
                    checked = ps.showUpiQr,
                    testTag = "settings_toggle_upi_qr",
                    onCheckedChange = { v -> saveToggle { it.copy(showUpiQr = v) } }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Bank details",
                    helperText = "Show Bank Name, A/C No, IFSC & UPI ID",
                    checked = ps.showBankDetails,
                    testTag = "settings_toggle_bank",
                    onCheckedChange = { v -> saveToggle { it.copy(showBankDetails = v) } }
                )
            }
        }

        item {
            SettingsGroupCard(
                sectionTitle = "Logo Size on Documents",
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "Applies to invoices, vouchers, payslips & report headers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PdfLogoSize.entries.forEach { sizeOption ->
                        FilterChip(
                            selected = ps.logoSize == sizeOption,
                            onClick = { saveToggle { it.copy(logoSize = sizeOption) } },
                            label = { Text(sizeOption.displayName) },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_logo_size_${sizeOption.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (activeCompany != null) {
            item {
                SettingsGroupCard(
                    sectionTitle = "Business Logo & Signature",
                    contentPadding = PaddingValues(16.dp)
                ) {
                    BusinessLogoAndSignatureEditor(
                        companyId = activeCompany.id,
                        logoUri = activeCompany.logoUri,
                        signatureUri = activeCompany.signatureUri,
                        onLogoUpdated = { savedPath ->
                            onSaveBusinessProfile(activeCompany.copy(logoUri = savedPath))
                            snackbar.show(if (savedPath.isBlank()) "Logo removed" else "Logo saved", VanijyaSnackbarType.SUCCESS)
                        },
                        onSignatureUpdated = { savedPath ->
                            onSaveBusinessProfile(activeCompany.copy(signatureUri = savedPath))
                            snackbar.show(if (savedPath.isBlank()) "Signature removed" else "Signature saved", VanijyaSnackbarType.SUCCESS)
                        },
                        onStatusMessage = { msg -> snackbar.show(msg, VanijyaSnackbarType.INFO) }
                    )
                }
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Show Logo & Signature per Document Type") {
                allDocTypesForBranding.forEachIndexed { index, (docType, label) ->
                    val logoChecked = ps.showLogoByDocType[docType] ?: true
                    val sigChecked = ps.showSignatureByDocType[docType] ?: true
                    if (index > 0) SettingsRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = logoChecked,
                            onClick = {
                                saveToggle { cur ->
                                    cur.copy(showLogoByDocType = cur.showLogoByDocType + (docType to !logoChecked))
                                }
                            },
                            label = { Text("Logo") },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_doc_logo_${docType.lowercase()}")
                        )
                        FilterChip(
                            selected = sigChecked,
                            onClick = {
                                saveToggle { cur ->
                                    cur.copy(showSignatureByDocType = cur.showSignatureByDocType + (docType to !sigChecked))
                                }
                            },
                            label = { Text("Sign") },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_doc_sig_${docType.lowercase()}")
                        )
                    }
                }
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Signature on Reports, Statements & Ledgers") {
                Text(
                    text = "Logo prints automatically in report headers when Company logo is on. Enable authorised signature below per report group.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
                PdfReportGroup.entries.forEachIndexed { idx, group ->
                    if (idx > 0) SettingsRowDivider()
                    val enabled = ps.showSignatureByReportGroup[group.key] ?: false
                    SettingsSwitchRow(
                        title = group.displayName,
                        helperText = "Print authorised signatory block on final page",
                        checked = enabled,
                        testTag = "settings_report_sig_${group.key}",
                        onCheckedChange = { v ->
                            saveToggle { cur ->
                                cur.copy(showSignatureByReportGroup = cur.showSignatureByReportGroup + (group.key to v))
                            }
                        }
                    )
                }
            }
        }
    }
}

// ============================================================================
// SUB-SCREEN 2.6: COPIES AND PAPER SIZE
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoiceCopiesPaperSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val chipColors = vanijyaFilterChipColors()
    val ps = prefs.pdfPrintSettings

    fun saveChange(update: (PdfPrintSettings) -> PdfPrintSettings) {
        onUpdatePdfPrintSettings(update)
        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
    }

    SettingsSubScreenScaffold(
        title = "Copies and paper size",
        subtitle = "${ps.paperSize.displayName} • ${ps.fontSize.displayName} • ${ps.labelLanguage.displayName}",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_copies_paper"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Page & Typography") {
                SettingsSegmentedChoiceRow(
                    title = "Paper size",
                    options = PdfPaperSize.entries.map { it to it.displayName },
                    selectedValue = ps.paperSize,
                    highlighted = highlightedKey == "paper_size",
                    testTagPrefix = "settings_paper",
                    onSelected = { sz -> saveChange { it.copy(paperSize = sz) } }
                )
                SettingsRowDivider()
                SettingsSegmentedChoiceRow(
                    title = "Font size",
                    options = PdfFontSize.entries.map { it to it.displayName },
                    selectedValue = ps.fontSize,
                    testTagPrefix = "settings_font",
                    onSelected = { fs -> saveChange { it.copy(fontSize = fs) } }
                )
                SettingsRowDivider()
                SettingsSegmentedChoiceRow(
                    title = "Invoice label language",
                    options = PdfLabelLanguage.entries.map { it to it.displayName },
                    selectedValue = ps.labelLanguage,
                    testTagPrefix = "settings_pdf_lang",
                    onSelected = { lang -> saveChange { it.copy(labelLanguage = lang) } }
                )
            }
        }

        item {
            SettingsGroupCard(
                sectionTitle = "Copies to Include",
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "Select one or more copies generated per PDF",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PdfCopyType.entries.forEach { copy ->
                        val checked = copy in ps.copies
                        FilterChip(
                            selected = checked,
                            onClick = {
                                saveChange { cur ->
                                    val next = if (checked) (cur.copies - copy) else (cur.copies + copy)
                                    cur.copy(copies = next.ifEmpty { setOf(PdfCopyType.ORIGINAL) })
                                }
                            },
                            label = { Text(copy.displayName) },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_copy_${copy.name.lowercase()}")
                        )
                    }
                }
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Letterhead Margins (Pre-Printed Paper)") {
                SettingsSegmentedChoiceRow(
                    title = "Top blank space",
                    helperText = "Reserved header space on Letterhead template",
                    options = listOf(25f to "25 mm", 38f to "38 mm", 52f to "52 mm", 65f to "65 mm"),
                    selectedValue = listOf(25f, 38f, 52f, 65f).minByOrNull { kotlin.math.abs(it - ps.letterheadTopMarginMm) } ?: 38f,
                    testTagPrefix = "settings_lh_top",
                    onSelected = { mm -> saveChange { it.copy(letterheadTopMarginMm = mm) } }
                )
                SettingsRowDivider()
                SettingsSegmentedChoiceRow(
                    title = "Bottom blank space",
                    helperText = "Reserved footer space on Letterhead template",
                    options = listOf(12f to "12 mm", 20f to "20 mm", 30f to "30 mm", 42f to "42 mm"),
                    selectedValue = listOf(12f, 20f, 30f, 42f).minByOrNull { kotlin.math.abs(it - ps.letterheadBottomMarginMm) } ?: 20f,
                    testTagPrefix = "settings_lh_bottom",
                    onSelected = { mm -> saveChange { it.copy(letterheadBottomMarginMm = mm) } }
                )
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Default Share Behaviour") {
                SettingsSegmentedChoiceRow(
                    title = "Share invoices as",
                    helperText = "Choose PDF document or ready-to-send PNG image",
                    options = PdfShareMode.entries.map { it to it.displayName },
                    selectedValue = ps.defaultShareMode,
                    testTagPrefix = "settings_share_mode",
                    onSelected = { mode -> saveChange { it.copy(defaultShareMode = mode) } }
                )
            }
        }
    }
}

// ============================================================================
// SCREEN 3: TAX RATES (Settings > Billing > Tax rates)
// ============================================================================

@Composable
fun TaxRatesSubScreen(
    companyId: String,
    taxRates: List<TaxRateEntity>,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateTaxRate: (TaxRateEntity) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()

    var defaultRateId by rememberSaveable(taxRates.size) {
        val preferred = taxRates.firstOrNull { it.rateBps == 1800 && it.isActive }
            ?: taxRates.firstOrNull { it.isActive }
            ?: taxRates.firstOrNull()
        mutableStateOf(preferred?.id ?: "")
    }
    var sheetRate by remember { mutableStateOf<TaxRateEntity?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }

    val activeCount = taxRates.count { it.isActive }

    SettingsSubScreenScaffold(
        title = "Tax rates",
        subtitle = "$activeCount active of ${taxRates.size} slabs",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_tax_rates",
        headerTrailing = {
            VanijyaButton(
                text = "Add rate",
                icon = Icons.Default.Add,
                onClick = {
                    val now = System.currentTimeMillis()
                    isAddingNew = true
                    sheetRate = TaxRateEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = companyId,
                        label = "",
                        rateBps = 0,
                        cgstBps = 0,
                        sgstBps = 0,
                        igstBps = 0,
                        cessBps = 0,
                        isActive = true,
                        createdAt = now,
                        updatedAt = now
                    )
                },
                testTag = "settings_add_tax_rate_btn"
            )
        }
    ) {
        item {
            SettingsGroupCard(sectionTitle = "GST Slabs & Cess") {
                if (taxRates.isEmpty()) {
                    SettingsRow(
                        title = "No tax slabs yet",
                        summary = "Tap Add rate to configure GST slabs",
                        showChevron = false
                    )
                } else {
                    taxRates.forEachIndexed { idx, rate ->
                        val isDefault = rate.id == defaultRateId
                        val pctText = formatTaxRatePct(rate.rateBps)
                        val cessText = if (rate.cessBps > 0) " + ${formatTaxRatePct(rate.cessBps)} Cess" else ""
                        val detailLine = "IGST $pctText • CGST/SGST ${formatTaxRatePct(rate.cgstBps)}$cessText"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable {
                                    isAddingNew = false
                                    sheetRate = rate
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("settings_tax_rate_row_${rate.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = rate.label,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = if (rate.isActive) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isDefault) {
                                        StatusChip(status = "Default")
                                    }
                                }
                                Text(
                                    text = detailLine,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isDefault && rate.isActive) {
                                Text(
                                    text = "Set default",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            defaultRateId = rate.id
                                            snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                                        }
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Switch(
                                checked = rate.isActive,
                                onCheckedChange = { active ->
                                    onUpdateTaxRate(rate.copy(isActive = active))
                                    snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                                },
                                colors = vanijyaSwitchColors(),
                                modifier = Modifier.testTag("settings_tax_rate_switch_${rate.id}")
                            )
                        }
                        if (idx < taxRates.lastIndex) {
                            SettingsRowDivider()
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Tax Rate Bottom Sheet
    sheetRate?.let { editing ->
        val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
        var ratePctText by remember(editing.id) {
            val initial = if (isAddingNew) "" else {
                if (editing.rateBps % 100 == 0) "${editing.rateBps / 100}" else "${editing.rateBps / 100.0}"
            }
            mutableStateOf(initial)
        }
        var nameText by remember(editing.id) { mutableStateOf(editing.label) }
        var cessPctText by remember(editing.id) {
            val initial = if (editing.cessBps == 0) "0" else {
                if (editing.cessBps % 100 == 0) "${editing.cessBps / 100}" else "${editing.cessBps / 100.0}"
            }
            mutableStateOf(initial)
        }
        var effectiveFromText by remember(editing.id) {
            mutableStateOf(dateFmt.format(Date(editing.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis())))
        }
        var isActiveDraft by remember(editing.id) { mutableStateOf(editing.isActive) }
        var formError by remember(editing.id) { mutableStateOf<String?>(null) }

        GlassSheet(
            onDismissRequest = { sheetRate = null },
            title = if (isAddingNew) "Add tax rate" else "Edit tax rate",
            subtitle = "Stored in exact basis points (CGST + SGST = IGST)",
            bottomBar = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton(
                        text = "Cancel",
                        isOutlined = true,
                        onClick = { sheetRate = null },
                        modifier = Modifier.weight(1f),
                        testTag = "tax_sheet_cancel_btn"
                    )
                    VanijyaButton(
                        text = "Save",
                        onClick = {
                            val parsedPct = ratePctText.trim().toDoubleOrNull()
                            if (parsedPct == null || parsedPct < 0.0 || parsedPct > 100.0) {
                                formError = "Enter a valid rate between 0 and 100"
                            } else {
                                val bps = (parsedPct * 100.0).roundToInt()
                                val cessBps = ((cessPctText.trim().toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0) * 100.0).roundToInt()
                                val computedLabel = nameText.trim().ifBlank { "GST ${formatTaxRatePct(bps)}" }
                                onUpdateTaxRate(
                                    editing.copy(
                                        label = computedLabel,
                                        rateBps = bps,
                                        cgstBps = bps / 2,
                                        sgstBps = bps - (bps / 2),
                                        igstBps = bps,
                                        cessBps = cessBps,
                                        isActive = isActiveDraft,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                                sheetRate = null
                                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                            }
                        },
                        modifier = Modifier.weight(1.3f),
                        testTag = "tax_sheet_save_btn"
                    )
                }
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = ratePctText,
                    onValueChange = { raw ->
                        ratePctText = raw.filter { it.isDigit() || it == '.' }.take(6)
                        formError = null
                    },
                    label = { Text("Rate (%)") },
                    singleLine = true,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tax_sheet_rate_input")
                )
                OutlinedTextField(
                    value = cessPctText,
                    onValueChange = { raw ->
                        cessPctText = raw.filter { it.isDigit() || it == '.' }.take(6)
                    },
                    label = { Text("Cess (%)") },
                    singleLine = true,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tax_sheet_cess_input")
                )
            }
            OutlinedTextField(
                value = nameText,
                onValueChange = { nameText = it },
                label = { Text("Name (e.g. GST 18%)") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tax_sheet_name_input")
            )
            OutlinedTextField(
                value = effectiveFromText,
                onValueChange = { effectiveFromText = it },
                label = { Text("Effective-from date") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tax_sheet_effective_date_input")
            )
            SettingsSwitchRow(
                title = "Active",
                helperText = "Available for selection on items and invoices",
                checked = isActiveDraft,
                onCheckedChange = { isActiveDraft = it },
                testTag = "tax_sheet_active_switch"
            )
            if (formError != null) {
                Text(
                    text = formError!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
