package com.example.feature.settings

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.InvoicePdfExtraDetails
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.PdfCopyType
import com.example.core.pdf.PdfFontSize
import com.example.core.pdf.PdfLabelLanguage
import com.example.core.pdf.PdfPaperSize
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.PdfTemplate
import com.example.core.pdf.ThermalAndReceiptPdfGenerator
import com.example.core.pdf.VanijyaDocumentPdfRouter
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.ui.theme.BrandOnDarkSurface
import java.io.File

internal val CONFIGURABLE_DOC_TYPES = listOf(
    SalesDocTypes.TAX_INVOICE to "Tax Invoice",
    SalesDocTypes.BILL_OF_SUPPLY to "Bill of Supply",
    SalesDocTypes.CASH_SALE to "Cash / Retail Sale",
    SalesDocTypes.ESTIMATE to "Quotation",
    SalesDocTypes.PROFORMA to "Proforma Invoice",
    SalesDocTypes.SALE_ORDER to "Sale Order",
    SalesDocTypes.PURCHASE_BILL to "Purchase Bill",
    SalesDocTypes.PURCHASE_ORDER to "Purchase Order",
    SalesDocTypes.DELIVERY_CHALLAN to "Delivery Challan",
    SalesDocTypes.CREDIT_NOTE to "Credit Note (Sale Return)",
    SalesDocTypes.DEBIT_NOTE to "Debit Note (Purchase Return)",
    SalesDocTypes.PAYMENT_IN to "Payment In Receipt",
    SalesDocTypes.PAYMENT_OUT to "Payment Out Voucher",
    PdfPrintSettings.DOC_TYPE_EXPENSE to "Expense Voucher",
    PdfPrintSettings.DOC_TYPE_CASH_IN to "Cash In Voucher",
    PdfPrintSettings.DOC_TYPE_CASH_OUT to "Cash Out Voucher"
)

internal fun configurableDocTypeLabel(docType: String): String =
    CONFIGURABLE_DOC_TYPES.firstOrNull { it.first == docType }?.second ?: SalesDocTypes.displayLabel(docType)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoicePrintSettingsSection(
    activeCompany: CompanyEntity?,
    printSettings: PdfPrintSettings,
    onUpdatePrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val context = LocalContext.current
    val chipColors = vanijyaFilterChipColors()
    val fieldColors = vanijyaTextFieldColors()

    var selectedDocType by remember { mutableStateOf(SalesDocTypes.TAX_INVOICE) }
    var termsDraft by remember(printSettings.defaultTermsText) { mutableStateOf(printSettings.defaultTermsText) }
    var footerDraft by remember(printSettings.footerText) { mutableStateOf(printSettings.footerText) }
    var textSavedNotice by remember { mutableStateOf(false) }

    var previewFile by remember { mutableStateOf<File?>(null) }
    var previewTemplate by remember { mutableStateOf<PdfTemplate?>(null) }
    var previewRenderVersion by remember { mutableIntStateOf(0) }

    val selectedDocTemplate = printSettings.templateFor(selectedDocType)

    fun launchLivePreview(docType: String, settings: PdfPrintSettings, tplOverride: PdfTemplate? = null) {
        val tpl = tplOverride ?: settings.templateFor(docType)
        val generated = generateSamplePreviewPdf(context, activeCompany, docType, settings, tpl)
        previewTemplate = tpl
        previewFile = generated
        previewRenderVersion++
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_pdf_print_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PDF Templates & Print Settings",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose a template per document type with live preview",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = { launchLivePreview(selectedDocType, printSettings) },
                modifier = Modifier.testTag("settings_pdf_live_preview_btn")
            ) {
                Icon(Icons.Default.Visibility, contentDescription = "Live PDF Preview", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Preview")
            }
        }

        // 1. Document Type selector
        Text(
            text = "1. Document Type",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            CONFIGURABLE_DOC_TYPES.forEach { (docType, label) ->
                val active = selectedDocType == docType
                FilterChip(
                    selected = active,
                    onClick = { selectedDocType = docType },
                    label = { Text(label) },
                    colors = chipColors,
                    modifier = Modifier.testTag("settings_doctype_${docType.lowercase()}")
                )
            }
        }

        // 2. Template picker saved per selected document type
        Text(
            text = "2. Template for ${SalesDocTypes.displayLabel(selectedDocType)}",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PdfTemplate.entries.forEach { tpl ->
                val selected = selectedDocTemplate == tpl
                FilterChip(
                    selected = selected,
                    onClick = {
                        onUpdatePrintSettings { current ->
                            current.copy(
                                templateByDocType = current.templateByDocType + (selectedDocType to tpl)
                            )
                        }
                    },
                    label = { Text(tpl.displayName) },
                    colors = chipColors,
                    modifier = Modifier.testTag("settings_tpl_${tpl.name.lowercase()}")
                )
            }
        }

        // 3. Accent Colour (6 colours) + Black & White print toggle
        Text(
            text = "3. Accent Colour & Print Mode",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PdfAccentColor.entries.forEach { swatch ->
                val selected = printSettings.accentColor == swatch && !printSettings.blackAndWhitePrint
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            onUpdatePrintSettings {
                                it.copy(accentColor = swatch, blackAndWhitePrint = false)
                            }
                        }
                        .padding(4.dp)
                        .testTag("settings_accent_${swatch.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(swatch.colorInt))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "${swatch.displayName} selected",
                                tint = BrandOnDarkSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = swatch.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        PrintToggleRow(
            title = "Black and white print",
            subtitle = "Removes colour fills; uses crisp borders and bold text only",
            checked = printSettings.blackAndWhitePrint,
            testTag = "settings_toggle_bw_print",
            onCheckedChange = { enabled ->
                onUpdatePrintSettings { it.copy(blackAndWhitePrint = enabled) }
            }
        )

        // 4. Paper Size, Font Size, Label Language, Copies
        Text(
            text = "4. Paper Size, Font & Language",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PdfPaperSize.entries.forEach { size ->
                FilterChip(
                    selected = printSettings.paperSize == size,
                    onClick = { onUpdatePrintSettings { it.copy(paperSize = size) } },
                    label = { Text(size.displayName) },
                    colors = chipColors,
                    modifier = Modifier.testTag("settings_paper_${size.name.lowercase()}")
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PdfFontSize.entries.forEach { fs ->
                FilterChip(
                    selected = printSettings.fontSize == fs,
                    onClick = { onUpdatePrintSettings { it.copy(fontSize = fs) } },
                    label = { Text("Font: ${fs.displayName}") },
                    colors = chipColors,
                    modifier = Modifier.testTag("settings_font_${fs.name.lowercase()}")
                )
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PdfLabelLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = printSettings.labelLanguage == lang,
                    onClick = { onUpdatePrintSettings { it.copy(labelLanguage = lang) } },
                    label = { Text(lang.displayName) },
                    colors = chipColors,
                    modifier = Modifier.testTag("settings_pdf_lang_${lang.name.lowercase()}")
                )
            }
        }

        Text(
            text = "Copies to Include",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PdfCopyType.entries.forEach { copy ->
                val checked = copy in printSettings.copies
                FilterChip(
                    selected = checked,
                    onClick = {
                        onUpdatePrintSettings { cur ->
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

        // 5. Show / Hide Fields & Columns
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = "5. Columns & Invoice Elements",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )

        PrintToggleRow("HSN / SAC column", "Show HSN/SAC codes and HSN summary table", printSettings.showHsnColumn, "settings_toggle_hsn") { v ->
            onUpdatePrintSettings { it.copy(showHsnColumn = v) }
        }
        PrintToggleRow("Discount column", "Show per-line discount values", printSettings.showDiscountColumn, "settings_toggle_discount") { v ->
            onUpdatePrintSettings { it.copy(showDiscountColumn = v) }
        }
        PrintToggleRow("Unit column", "Show item unit (PCS, KG, BOX)", printSettings.showUnitColumn, "settings_toggle_unit") { v ->
            onUpdatePrintSettings { it.copy(showUnitColumn = v) }
        }
        PrintToggleRow("GST amount column", "Show tax amount per item line", printSettings.showGstAmountColumn, "settings_toggle_gst_amt") { v ->
            onUpdatePrintSettings { it.copy(showGstAmountColumn = v) }
        }
        PrintToggleRow("Serial / Batch details", "Print batch numbers & serials below item names", printSettings.showSerialOrBatch, "settings_toggle_batch_sn") { v ->
            onUpdatePrintSettings { it.copy(showSerialOrBatch = v) }
        }
        PrintToggleRow("Company logo", "Include business logo in the PDF header", printSettings.showLogo, "settings_toggle_logo") { v ->
            onUpdatePrintSettings { it.copy(showLogo = v) }
        }
        PrintToggleRow("Signature image", "Show saved authorised signature image", printSettings.showSignature, "settings_toggle_signature") { v ->
            onUpdatePrintSettings { it.copy(showSignature = v) }
        }
        PrintToggleRow("UPI QR code", "Print scannable offline UPI QR code", printSettings.showUpiQr, "settings_toggle_upi_qr") { v ->
            onUpdatePrintSettings { it.copy(showUpiQr = v) }
        }
        PrintToggleRow("Bank details", "Show Bank Name, A/C No, IFSC, and UPI ID", printSettings.showBankDetails, "settings_toggle_bank") { v ->
            onUpdatePrintSettings { it.copy(showBankDetails = v) }
        }
        PrintToggleRow("Hide prices on Delivery Challan", "Omit rates, taxes & totals on Challan PDFs", printSettings.hidePricesOnChallan, "settings_toggle_challan_hide_prices") { v ->
            onUpdatePrintSettings { it.copy(hidePricesOnChallan = v) }
        }
        PrintToggleRow("Show \"Generated by Vanijya\" footer", "Display attribution at bottom-right of pages", printSettings.showVanijyaFooter, "settings_toggle_vanijya_footer") { v ->
            onUpdatePrintSettings { it.copy(showVanijyaFooter = v) }
        }

        // 6. Editable Terms & Footer Text
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        OutlinedTextField(
            value = termsDraft,
            onValueChange = { termsDraft = it; textSavedNotice = false },
            label = { Text("Default Terms & Conditions") },
            minLines = 2,
            maxLines = 4,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_pdf_terms_input")
        )
        OutlinedTextField(
            value = footerDraft,
            onValueChange = { footerDraft = it; textSavedNotice = false },
            label = { Text("PDF Footer Message") },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_pdf_footer_input")
        )
        if (textSavedNotice) {
            Text(
                text = "✓ Terms & footer saved",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val updated = printSettings.copy(
                        defaultTermsText = termsDraft.trim(),
                        footerText = footerDraft.trim()
                    )
                    onUpdatePrintSettings { updated }
                    textSavedNotice = true
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_save_pdf_text_btn")
            ) {
                Text("Save Text")
            }
            Button(
                onClick = {
                    val updated = printSettings.copy(
                        defaultTermsText = termsDraft.trim(),
                        footerText = footerDraft.trim()
                    )
                    onUpdatePrintSettings { updated }
                    launchLivePreview(selectedDocType, updated)
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_open_live_preview_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Live Preview")
            }
        }
    }

    previewFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = "Preview: ${SalesDocTypes.displayLabel(selectedDocType)}",
            subtitle = activeCompany?.businessName ?: "Sample Preview",
            onDismiss = { previewFile = null },
            onShare = { f ->
                VanijyaPdfPrintAndShareHelper.sharePdf(context, f, "Share Sample PDF")
            },
            onPrint = { f ->
                VanijyaPdfPrintAndShareHelper.printPdf(context, f, "Vanijya Preview")
            },
            selectedTemplate = previewTemplate ?: selectedDocTemplate,
            onSelectTemplate = { nextTpl ->
                onUpdatePrintSettings { cur ->
                    cur.copy(templateByDocType = cur.templateByDocType + (selectedDocType to nextTpl))
                }
                val updated = printSettings.copy(
                    templateByDocType = printSettings.templateByDocType + (selectedDocType to nextTpl)
                )
                launchLivePreview(selectedDocType, updated, nextTpl)
            },
            blackAndWhite = printSettings.blackAndWhitePrint,
            onToggleBlackAndWhite = { nextBw ->
                val updated = printSettings.copy(blackAndWhitePrint = nextBw)
                onUpdatePrintSettings { updated }
                launchLivePreview(selectedDocType, updated, previewTemplate)
            },
            renderVersion = previewRenderVersion
        )
    }
}

@Composable
private fun PrintToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

internal fun generateSamplePreviewPdf(
    context: Context,
    company: CompanyEntity?,
    docType: String,
    settings: PdfPrintSettings,
    template: PdfTemplate
): File {
    val now = System.currentTimeMillis()
    val sampleOut = VanijyaPdfPrintAndShareHelper.resolveExportFile(context, "preview_${docType.lowercase()}_${template.name.lowercase()}.pdf")

    if (docType == SalesDocTypes.PAYMENT_IN || docType == SalesDocTypes.PAYMENT_OUT) {
        val isOut = docType == SalesDocTypes.PAYMENT_OUT
        val payment = PaymentEntity(
            id = "preview_rcpt",
            companyId = company?.id ?: "preview",
            paymentNumber = if (isOut) "PAY/0001" else "RCPT/0001",
            paymentType = docType,
            paymentDate = now,
            partyId = "preview_party",
            partyName = if (isOut) "Supplier Name" else "Customer Name",
            totalAmountPaise = 11_800_00L,
            primaryMode = if (isOut) "Bank Transfer" else "UPI",
            referenceNo = "REF-0001",
            notes = "Layout preview"
        )
        val allocations = listOf(
            PaymentAllocationEntity(
                id = "alloc_1",
                companyId = company?.id ?: "preview",
                paymentId = payment.id,
                txnId = "inv_1",
                txnDocNumber = if (isOut) "PUR/0001" else "INV/0001",
                allocatedAmountPaise = 11_800_00L
            )
        )
        return ThermalAndReceiptPdfGenerator.generatePaymentReceiptPdf(
            context = context,
            company = company,
            payment = payment,
            allocations = allocations,
            printSettings = settings,
            templateOverride = template,
            outputFileOverride = sampleOut
        ).file
    }

    if (docType == PdfPrintSettings.DOC_TYPE_EXPENSE) {
        val expense = ExpenseEntity(
            id = "preview_exp",
            companyId = company?.id ?: "preview",
            expenseNumber = "EXP/0001",
            expenseDate = now,
            categoryName = "Utilities",
            amountPaise = 1_180_00L,
            taxablePaise = 1_000_00L,
            isGstEnabled = true,
            gstRateBps = 1800,
            cgstPaise = 90_00L,
            sgstPaise = 90_00L,
            gstTotalPaise = 180_00L,
            itcEligible = true,
            vendorName = "Vendor Name",
            paymentMode = "UPI",
            billNumber = "BILL-0001",
            note = "Layout preview"
        )
        return ThermalAndReceiptPdfGenerator.generateExpenseVoucherPdf(
            context = context,
            company = company,
            expense = expense,
            printSettings = settings,
            templateOverride = template,
            outputFileOverride = sampleOut
        ).file
    }

    if (docType == PdfPrintSettings.DOC_TYPE_CASH_IN || docType == PdfPrintSettings.DOC_TYPE_CASH_OUT) {
        val isIn = docType == PdfPrintSettings.DOC_TYPE_CASH_IN
        val cashEntry = CashEntryEntity(
            id = "preview_cash",
            companyId = company?.id ?: "preview",
            entryNumber = if (isIn) "CI/0001" else "CO/0001",
            entryDate = now,
            direction = if (isIn) "IN" else "OUT",
            entryType = "MANUAL",
            amountPaise = 5_000_00L,
            category = if (isIn) "Cash Receipt" else "Cash Expense",
            partyName = if (isIn) "Customer Name" else "Supplier Name",
            referenceNo = "REF-0001",
            note = "Layout preview"
        )
        return ThermalAndReceiptPdfGenerator.generateCashVoucherPdf(
            context = context,
            company = company,
            cashEntry = cashEntry,
            printSettings = settings,
            templateOverride = template,
            outputFileOverride = sampleOut
        ).file
    }

    val stateCode = company?.stateCode.orEmpty()
    val stateName = company?.stateName.orEmpty()
    val txn = TxnEntity(
        id = "preview_txn",
        companyId = company?.id ?: "preview",
        docType = docType,
        docNumber = "${SalesDocTypes.defaultPrefix(docType)}0001",
        txnDate = now,
        dueDate = now + 15L * 86_400_000L,
        partyId = "preview_party",
        partyName = "Customer Name",
        partyPhone = "",
        partyGstin = "",
        billingAddress = "Billing Address",
        shippingAddress = "Shipping Address",
        placeOfSupplyStateCode = stateCode,
        placeOfSupplyStateName = stateName,
        supplyType = "INTRA_STATE",
        classification = "B2B",
        grossSubtotalPaise = 10_000_00L,
        lineDiscountTotalPaise = 0L,
        taxableSubtotalPaise = 10_000_00L,
        cgstTotalPaise = 900_00L,
        sgstTotalPaise = 900_00L,
        totalTaxPaise = 1_800_00L,
        grandTotalPaise = 11_800_00L,
        paidAmountPaise = 0L,
        balanceAmountPaise = 11_800_00L,
        status = "Unpaid",
        notes = "Invoice template preview",
        termsText = settings.defaultTermsText
    )
    val lines = listOf(
        TxnLineEntity(
            id = "ln1", companyId = txn.companyId, txnId = txn.id, lineIndex = 0,
            itemId = "it1", itemName = "Item 1",
            hsnSacCode = "9983", qty = 1L, unit = "PCS", unitPricePaise = 6_000_00L,
            discountPaise = 0L, taxablePaise = 6_000_00L, taxRateBps = 1800,
            cgstPaise = 540_00L, sgstPaise = 540_00L, lineTotalPaise = 7_080_00L
        ),
        TxnLineEntity(
            id = "ln2", companyId = txn.companyId, txnId = txn.id, lineIndex = 1,
            itemId = "it2", itemName = "Item 2",
            hsnSacCode = "9983", qty = 2L, unit = "PCS", unitPricePaise = 2_000_00L,
            discountPaise = 0L, taxablePaise = 4_000_00L, taxRateBps = 1800,
            cgstPaise = 360_00L, sgstPaise = 360_00L, lineTotalPaise = 4_720_00L
        )
    )
    val taxLines = listOf(
        TxnTaxLineEntity(
            id = "tx1", companyId = txn.companyId, txnId = txn.id,
            hsnSacCode = "9983", taxRateBps = 1800, taxablePaise = 10_000_00L,
            cgstPaise = 900_00L, sgstPaise = 900_00L, totalTaxPaise = 1_800_00L
        )
    )
    val extra = InvoicePdfExtraDetails(
        poNumber = "PO-0001",
        originalInvoiceNo = "INV/0001",
        originalInvoiceDate = now
    )
    return VanijyaDocumentPdfRouter.generateDocumentPdf(
        context = context,
        company = company,
        txn = txn,
        lines = lines,
        charges = emptyList(),
        taxLines = taxLines,
        extraDetails = extra,
        printSettings = settings,
        templateOverride = template,
        outputFileOverride = sampleOut
    ).file
}
