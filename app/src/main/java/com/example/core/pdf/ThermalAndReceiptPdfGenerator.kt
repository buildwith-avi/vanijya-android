package com.example.core.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.IndianNumberToWords
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import java.io.File
import java.util.Locale
import kotlin.math.abs

/**
 * Unified router that generates any Vanijya billing document PDF across all 8 templates
 * (Classic GST, Modern, Minimal, Compact A5, Letterhead, Thermal 80 mm, Thermal 58 mm,
 * and Quotation/Proforma) using the single [VanijyaPdfDocumentBuilder] engine.
 */
object VanijyaDocumentPdfRouter {

    fun generateDocumentPdf(
        context: Context,
        company: CompanyEntity?,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        party: PartyEntity? = null,
        extraDetails: InvoicePdfExtraDetails = InvoicePdfExtraDetails(),
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        templateOverride: PdfTemplate? = null,
        linkedDocs: List<TxnLinkEntity> = emptyList(),
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val effectiveTemplate = templateOverride ?: printSettings.templateFor(txn.docType)
        return when (effectiveTemplate) {
            PdfTemplate.THERMAL_80MM -> ThermalAndReceiptPdfGenerator.generateThermalReceipt(
                context = context,
                company = company,
                txn = txn,
                lines = lines,
                charges = charges,
                taxLines = taxLines,
                party = party,
                extraDetails = extraDetails,
                printSettings = printSettings,
                paperWidthMm = 80,
                linkedDocs = linkedDocs,
                outputFileOverride = outputFileOverride
            )
            PdfTemplate.THERMAL_58MM -> ThermalAndReceiptPdfGenerator.generateThermalReceipt(
                context = context,
                company = company,
                txn = txn,
                lines = lines,
                charges = charges,
                taxLines = taxLines,
                party = party,
                extraDetails = extraDetails,
                printSettings = printSettings,
                paperWidthMm = 58,
                linkedDocs = linkedDocs,
                outputFileOverride = outputFileOverride
            )
            else -> ClassicGstInvoicePdfGenerator.generate(
                context = context,
                company = company,
                txn = txn,
                lines = lines,
                charges = charges,
                taxLines = taxLines,
                party = party,
                extraDetails = extraDetails,
                showVanijyaFooter = printSettings.showVanijyaFooter,
                outputFileOverride = outputFileOverride,
                printSettings = printSettings,
                templateOverride = effectiveTemplate,
                linkedDocs = linkedDocs
            )
        }
    }
}

/**
 * Generates:
 * 1. Thermal 80 mm (226 pt) and Thermal 58 mm (164 pt) receipt PDFs with wrapped item names,
 *    dashed dividers, compact totals block, and optional UPI QR.
 * 2. Compact Payment Receipt PDFs ([PaymentEntity] + settled [PaymentAllocationEntity] rows).
 *
 * Strictly read-only on saved monetary amounts — never recalculates financial values.
 */
object ThermalAndReceiptPdfGenerator {

    fun generateThermalReceipt(
        context: Context,
        company: CompanyEntity?,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        party: PartyEntity? = null,
        extraDetails: InvoicePdfExtraDetails = InvoicePdfExtraDetails(),
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        paperWidthMm: Int = 80,
        linkedDocs: List<TxnLinkEntity> = emptyList(),
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val startNs = System.nanoTime()
        val is58 = paperWidthMm <= 58
        val widthPt = if (is58) 164 else 226
        val pageHeightPt = 580
        val marginPt = if (is58) 6f else 8f
        val fontScale = printSettings.fontSize.scale * if (is58) 0.84f else 0.94f

        val labels = PdfLabels(printSettings.labelLanguage)
        val isCancelled = txn.status.equals("Cancelled", ignoreCase = true)
        val isBillOfSupply = txn.docType == SalesDocTypes.BILL_OF_SUPPLY ||
            company?.gstMode.equals("COMPOSITION", ignoreCase = true) ||
            company?.gstMode.equals("NON_GST", ignoreCase = true)
        val isQuotation = txn.docType == SalesDocTypes.ESTIMATE
        val isChallan = txn.docType == SalesDocTypes.DELIVERY_CHALLAN
        val isNote = txn.docType == SalesDocTypes.CREDIT_NOTE || txn.docType == SalesDocTypes.DEBIT_NOTE
        val hidePrices = isChallan && (extraDetails.hidePrices ?: printSettings.hidePricesOnChallan)

        val builder = VanijyaPdfDocumentBuilder(
            context = context,
            accentColor = printSettings.effectiveAccentColor(),
            showVanijyaFooter = printSettings.showVanijyaFooter,
            footerLeftText = printSettings.footerText,
            watermarkText = if (isCancelled) "CANCELLED" else null,
            pageWidthPt = widthPt,
            pageHeightPt = pageHeightPt,
            marginPt = marginPt,
            firstPageTopMarginPt = marginPt,
            blockGapPt = 4f,
            fontScale = fontScale,
            blackAndWhite = printSettings.blackAndWhitePrint,
            showPageFooter = false
        )

        val firmName = company?.businessName?.ifBlank { "Vanijya Business Vault" } ?: "Vanijya Business Vault"
        val docTitle = labels.docTitle(txn.docType, isBillOfSupply)
        val copies = printSettings.effectiveCopies().map { it.headerFor(printSettings.labelLanguage) }
        val innerW = builder.contentWidth

        // Optional monochrome bitmap logo at top of thermal receipt (never prints signature on receipts)
        val thermalLogoBitmap = if (printSettings.showLogoOnThermalReceipt && printSettings.shouldShowLogoFor(txn.docType)) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.logoUri.orEmpty(), maxDimPx = 240)?.let { raw ->
                try {
                    CompanyMediaProcessor.toMonochromeThermalBitmap(
                        source = raw,
                        maxWidthPx = if (is58) 128 else 168,
                        maxHeightPx = if (is58) 54 else 70
                    )
                } finally {
                    if (!raw.isRecycled) raw.recycle()
                }
            }
        } else null

        try {
        copies.forEachIndexed { copyIdx, copyHeader ->
            if (copyIdx > 0) builder.startNewPage()

            // Header Block (Optional Monochrome Logo + Centered Firm Info + Title)
            val headerLines = buildList {
                if (!company?.address.isNullOrBlank()) add(company!!.address.trim())
                if (!company?.phone.isNullOrBlank()) add("Ph: ${company!!.phone.trim()}")
                if (!company?.gstin.isNullOrBlank()) add("GSTIN: ${company!!.gstin.trim()}")
            }.joinToString("\n")

            val logoBoxH = if (thermalLogoBitmap != null) (if (is58) 28f else 36f) else 0f
            val logoGap = if (thermalLogoBitmap != null) 4f else 0f
            val nameH = builder.measureTextHeight(firmName, innerW, 10.5f, true)
            val subH = if (headerLines.isNotBlank()) builder.measureTextHeight(headerLines, innerW, 6.6f, false) + 2f else 0f
            val titleH = builder.measureTextHeight(docTitle, innerW, 8.6f, true) + 3f
            val copyH = builder.measureTextHeight(copyHeader, innerW, 6.0f, false) + 1f
            val headerBoxH = logoBoxH + logoGap + nameH + subH + titleH + copyH + 8f

            builder.drawBorderedSection(heightPt = headerBoxH, drawBoxBorder = false, drawBottomRuleOnly = false, addGapAfter = false) { topY, leftX, w, _ ->
                var y = topY + 2f
                if (thermalLogoBitmap != null && !thermalLogoBitmap.isRecycled) {
                    val logoMaxW = w * 0.55f
                    val box = RectF(leftX + (w - logoMaxW) / 2f, y, leftX + (w + logoMaxW) / 2f, y + logoBoxH)
                    val dst = CompanyMediaProcessor.fitBitmapRect(thermalLogoBitmap.width, thermalLogoBitmap.height, box)
                    builder.addDrawCommand { canvas ->
                        canvas.drawBitmap(thermalLogoBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                    }
                    y += logoBoxH + logoGap
                }
                y += builder.drawTextInBox(firmName, leftX, y, w, 10.5f, builder.effectiveAccentColor, bold = true, align = PdfCellAlign.CENTER)
                if (headerLines.isNotBlank()) {
                    y += 2f
                    y += builder.drawTextInBox(headerLines, leftX, y, w, 6.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, align = PdfCellAlign.CENTER)
                }
                y += 3f
                y += builder.drawTextInBox(docTitle, leftX, y, w, 8.6f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true, align = PdfCellAlign.CENTER)
                y += 1f
                builder.drawTextInBox(copyHeader, leftX, y, w, 6.0f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, align = PdfCellAlign.CENTER)
            }
            builder.drawHorizontalLine(dashed = true)
            builder.advanceY(4f)

            // Meta Block (Bill No, Date, Valid Till / Orig Invoice, Party)
            val linkedOrig = linkedDocs.firstOrNull { it.targetTxnId == txn.id } ?: linkedDocs.firstOrNull()
            val origNo = extraDetails.originalInvoiceNo
                .ifBlank { ClassicGstInvoicePdfGenerator.extractNoteTag(txn.notes, "Original Invoice", "Original Invoice No") }
                .ifBlank { linkedOrig?.sourceDocNumber.orEmpty() }
            val reason = extraDetails.reason
                .ifBlank { ClassicGstInvoicePdfGenerator.extractNoteTag(txn.notes, "Reason", "Return Reason") }
            val metaText = buildList {
                add("No: ${txn.docNumber}   Date: ${ClassicGstInvoicePdfGenerator.formatDate(txn.txnDate)}")
                if ((isQuotation || txn.docType == SalesDocTypes.PROFORMA) && txn.dueDate > 0L) {
                    add("${labels.validTill}: ${ClassicGstInvoicePdfGenerator.formatDate(txn.dueDate)}")
                }
                if (isNote && origNo.isNotBlank()) add("${labels.origInvoiceNo}: $origNo")
                if (isNote && reason.isNotBlank()) add("${labels.reason}: $reason")
                val pName = txn.partyName.ifBlank { "Cash / Walk-in" }
                add("Party: $pName")
                val pPhone = txn.partyPhone.ifBlank { party?.phone.orEmpty() }
                if (pPhone.isNotBlank()) add("Ph: $pPhone")
                val pGstin = txn.partyGstin.ifBlank { party?.gstin.orEmpty() }
                if (pGstin.isNotBlank()) add("GSTIN: $pGstin")
                if (isChallan) {
                    val vNo = extraDetails.vehicleNo.ifBlank { ClassicGstInvoicePdfGenerator.extractNoteTag(txn.notes, "Vehicle", "Vehicle No") }
                    val drv = extraDetails.driverName.ifBlank { ClassicGstInvoicePdfGenerator.extractNoteTag(txn.notes, "Driver") }
                    val tr = extraDetails.transport.ifBlank { ClassicGstInvoicePdfGenerator.extractNoteTag(txn.notes, "Transport", "Transporter") }
                    if (vNo.isNotBlank()) add("${labels.vehicleNo}: $vNo")
                    if (drv.isNotBlank()) add("${labels.driver}: $drv")
                    if (tr.isNotBlank()) add("${labels.transport}: $tr")
                }
            }.joinToString("\n")

            val metaH = builder.measureTextHeight(metaText, innerW, 6.8f, false) + 6f
            builder.drawBorderedSection(heightPt = metaH, drawBoxBorder = false, addGapAfter = false) { topY, leftX, w, _ ->
                builder.drawTextInBox(metaText, leftX, topY + 2f, w, 6.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY)
            }
            builder.drawHorizontalLine(dashed = true)
            builder.advanceY(3f)

            // Items List (compact thermal columns via unified drawTable so headers repeat on overflow!)
            val itemCols = if (hidePrices) {
                listOf(
                    PdfTableColumn(labels.colItem, 74f, PdfCellAlign.LEFT),
                    PdfTableColumn(labels.colQty, 26f, PdfCellAlign.RIGHT)
                )
            } else {
                listOf(
                    PdfTableColumn(labels.colItem, 56f, PdfCellAlign.LEFT),
                    PdfTableColumn(labels.colQty, 14f, PdfCellAlign.RIGHT),
                    PdfTableColumn(labels.colAmount, 30f, PdfCellAlign.RIGHT)
                )
            }

            val itemRows = lines.mapIndexed { idx, ln ->
                val detailSub = buildList {
                    if (!hidePrices) {
                        val unitPart = if (printSettings.showUnitColumn) " ${ln.unit.ifBlank { "PCS" }}" else ""
                        add("${ln.qty}$unitPart x ${ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(ln.unitPricePaise)}")
                        if (!isBillOfSupply && ln.taxRateBps > 0) {
                            add("GST ${ClassicGstInvoicePdfGenerator.formatRateBps(ln.taxRateBps)}")
                        }
                    } else if (printSettings.showUnitColumn) {
                        add(ln.unit.ifBlank { "PCS" })
                    }
                    if (printSettings.showHsnColumn && ln.hsnSacCode.isNotBlank()) add("HSN:${ln.hsnSacCode}")
                    if (printSettings.showSerialOrBatch && ln.batchNumber.isNotBlank()) add("B:${ln.batchNumber}")
                }.joinToString(" | ")

                if (hidePrices) {
                    listOf(
                        PdfTableCell("${idx + 1}. ${ln.itemName}", subText = detailSub, bold = true),
                        PdfTableCell("${ln.qty}", bold = true)
                    )
                } else {
                    listOf(
                        PdfTableCell("${idx + 1}. ${ln.itemName}", subText = detailSub, bold = true),
                        PdfTableCell("${ln.qty}"),
                        PdfTableCell(ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(ln.lineTotalPaise), bold = true)
                    )
                }
            }

            val totalsEstHeight = if (hidePrices) 46f else 118f
            builder.drawTable(
                columns = itemCols,
                rows = itemRows,
                headerBgColor = VanijyaPdfConstants.COLOR_SOFT_HEADER_BG,
                headerTextColor = builder.effectiveAccentColor,
                fontSizePt = 6.8f,
                subFontSizePt = 5.8f,
                headerFontSizePt = 6.6f,
                cellPadH = 2f,
                cellPadV = 2.4f,
                zebraStripe = false,
                keepLastRowWithNextBlockHeightPt = totalsEstHeight,
                trackAsPrimaryItemsTable = true,
                minimalStyle = true,
                addGapAfter = false
            )

            // Totals Block
            builder.advanceY(3f)
            builder.ensureSpace(totalsEstHeight)
            builder.markTotalsBlockStart()

            val totalQty = lines.sumOf { it.qty }
            if (hidePrices) {
                val qtyH = builder.measureTextHeight("${labels.totalQty}: $totalQty", innerW, 7.6f, true) + 16f
                builder.drawBorderedSection(heightPt = qtyH, drawBoxBorder = false, addGapAfter = false) { topY, leftX, w, _ ->
                    builder.drawTextInBox("${labels.totalQty}: $totalQty", leftX, topY + 2f, w, 7.6f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                    builder.drawTextInBox("${labels.receivedBy}: _______________", leftX, topY + 14f, w, 6.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                }
            } else {
                val summaryPairs = buildList {
                    add("${labels.totalQty}" to "$totalQty")
                    add(labels.taxableAmount to ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(txn.taxableSubtotalPaise))
                    val disc = txn.lineDiscountTotalPaise + txn.invoiceDiscountPaise
                    if (disc > 0L) add(labels.discount to "-${ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(disc)}")
                    if (!isBillOfSupply) {
                        if (txn.igstTotalPaise > 0L) {
                            add("IGST" to ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(txn.igstTotalPaise))
                        } else {
                            if (txn.cgstTotalPaise > 0L) add("CGST" to ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(txn.cgstTotalPaise))
                            if (txn.sgstTotalPaise > 0L) add("SGST" to ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(txn.sgstTotalPaise))
                        }
                        if (txn.cessTotalPaise > 0L) add("Cess" to ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(txn.cessTotalPaise))
                    }
                    val otherChg = txn.additionalChargesTotalPaise.takeIf { it != 0L } ?: charges.sumOf { it.amountPaise }
                    if (otherChg != 0L) add(labels.otherCharges to ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(otherChg))
                    if (txn.roundOffPaise != 0L) {
                        val s = if (txn.roundOffPaise > 0L) "+" else "-"
                        add(labels.roundOff to "$s${ClassicGstInvoicePdfGenerator.formatMoneyNoSymbol(abs(txn.roundOffPaise))}")
                    }
                }
                val rowH = 10.5f * fontScale
                val showPay = !isQuotation && txn.docType != SalesDocTypes.PROFORMA && !isChallan
                val totalBlockH = summaryPairs.size * rowH + 22f + (if (showPay) 24f else 0f) + 8f

                builder.drawBorderedSection(heightPt = totalBlockH, drawBoxBorder = false, addGapAfter = false) { topY, leftX, w, _ ->
                    var y = topY + 2f
                    summaryPairs.forEach { (k, v) ->
                        builder.drawTextInBox(k, leftX, y, w * 0.56f, 6.8f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                        builder.drawTextInBox(v, leftX + w * 0.56f, y, w * 0.44f, 6.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, align = PdfCellAlign.RIGHT)
                        y += rowH
                    }
                    y += 2f
                    val gtLineY = y
                    builder.addDrawCommand { canvas ->
                        canvas.drawLine(leftX, gtLineY, leftX + w, gtLineY, builder.strongBorderPaint)
                    }
                    y += 3f
                    val gtFormatted = Money(txn.grandTotalPaise).formatIndian(includeSymbol = true, decimals = 2)
                    builder.drawTextInBox(labels.grandTotal, leftX, y, w * 0.48f, 8.4f, builder.effectiveAccentColor, bold = true)
                    builder.drawTextInBox(gtFormatted, leftX + w * 0.48f, y, w * 0.52f, 8.6f, builder.effectiveAccentColor, bold = true, align = PdfCellAlign.RIGHT)
                    y += 14f
                    val gtBottomY = y
                    builder.addDrawCommand { canvas ->
                        canvas.drawLine(leftX, gtBottomY, leftX + w, gtBottomY, builder.strongBorderPaint)
                    }
                    if (showPay) {
                        y += 4f
                        builder.drawTextInBox(labels.amountReceived, leftX, y, w * 0.52f, 6.8f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                        builder.drawTextInBox(Money(txn.paidAmountPaise).formatIndian(), leftX + w * 0.52f, y, w * 0.48f, 6.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true, align = PdfCellAlign.RIGHT)
                        y += 10.5f
                        builder.drawTextInBox(labels.balanceDue, leftX, y, w * 0.52f, 7.0f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                        builder.drawTextInBox(Money(txn.balanceAmountPaise.coerceAtLeast(0L)).formatIndian(), leftX + w * 0.52f, y, w * 0.48f, 7.0f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true, align = PdfCellAlign.RIGHT)
                    }
                }
            }

            // Optional UPI QR on thermal receipt
            val upiId = company?.upiId.orEmpty().trim()
            if (printSettings.showUpiQr && !isQuotation && !isChallan && upiId.isNotBlank()) {
                val qrSize = if (is58) 54f else 66f
                val qrBlockH = qrSize + 18f
                val qrPayable = if (txn.balanceAmountPaise > 0L) txn.balanceAmountPaise else txn.grandTotalPaise
                val qrUri = UpiQrCodeGenerator.buildUpiPaymentUri(
                    upiId = upiId,
                    businessName = firmName,
                    amountRupees = "%.2f".format(Locale.US, qrPayable / 100.0),
                    docNumber = txn.docNumber
                )
                builder.drawBorderedSection(heightPt = qrBlockH, drawBoxBorder = false, addGapAfter = false) { topY, leftX, w, _ ->
                    val qrLeft = leftX + (w - qrSize) / 2f
                    val qrRect = RectF(qrLeft, topY + 2f, qrLeft + qrSize, topY + 2f + qrSize)
                    builder.addDrawCommand { canvas ->
                        UpiQrCodeGenerator.drawQrOnCanvas(canvas, qrUri, qrRect)
                    }
                    builder.drawTextInBox(labels.scanToPayUpi, leftX, topY + qrSize + 5f, w, 6.2f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = true, align = PdfCellAlign.CENTER)
                }
            }

            // Thermal Footer
            builder.drawHorizontalLine(dashed = true)
            val footerLines = buildList {
                val ty = printSettings.thankYouLine.trim()
                val ft = printSettings.footerText.trim()
                if (ty.isNotBlank()) add(ty)
                if (ft.isNotBlank() && !ft.equals(ty, ignoreCase = true)) add(ft)
                if (printSettings.showVanijyaFooter) add("Generated by Vanijya")
            }.joinToString("\n")
            if (footerLines.isNotBlank()) {
                val fh = builder.measureTextHeight(footerLines, innerW, 6.2f, false) + 8f
                builder.drawBorderedSection(heightPt = fh, drawBoxBorder = false, addGapAfter = false) { topY, leftX, w, _ ->
                    builder.drawTextInBox(footerLines, leftX, topY + 3f, w, 6.2f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, align = PdfCellAlign.CENTER)
                }
            }
        }

        val fileName = VanijyaPdfPrintAndShareHelper.buildInvoicePdfFileName(
            docNumber = "${txn.docNumber}_${paperWidthMm}mm",
            partyName = txn.partyName
        )
        val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, fileName)
        val result = builder.writeToFile(outFile)
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return result.copy(generationTimeMs = elapsedMs)
        } finally {
            thermalLogoBitmap?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    /**
     * Generates a compact Payment Receipt (PAYMENT_IN) or Payment Voucher (PAYMENT_OUT) PDF
     * with party/payee, amount in figures and words, mode, date, reference number, settled invoices/bills,
     * and Receiver/Payee + Authorised Signatory boxes.
     */
    fun generatePaymentReceiptPdf(
        context: Context,
        company: CompanyEntity?,
        payment: PaymentEntity,
        allocations: List<PaymentAllocationEntity>,
        party: PartyEntity? = null,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        templateOverride: PdfTemplate? = null,
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val startNs = System.nanoTime()
        val isPaymentOut = payment.paymentType.equals(SalesDocTypes.PAYMENT_OUT, ignoreCase = true)
        val docType = if (isPaymentOut) SalesDocTypes.PAYMENT_OUT else SalesDocTypes.PAYMENT_IN
        val template = templateOverride ?: printSettings.templateFor(docType)
        val isThermal = template == PdfTemplate.THERMAL_80MM || template == PdfTemplate.THERMAL_58MM
        val is58 = template == PdfTemplate.THERMAL_58MM
        val isMinimal = template == PdfTemplate.MINIMAL
        val isModern = template == PdfTemplate.MODERN

        val pageWidthPt = when {
            is58 -> 164
            isThermal -> 226
            template == PdfTemplate.COMPACT_A5 -> PdfPaperSize.A5.widthPt
            else -> printSettings.paperSize.widthPt
        }
        val pageHeightPt = when {
            isThermal -> 480
            template == PdfTemplate.COMPACT_A5 -> PdfPaperSize.A5.heightPt
            else -> printSettings.paperSize.heightPt
        }
        val marginPt = when {
            is58 -> 6f
            isThermal -> 8f
            pageWidthPt <= 420 -> 20f
            else -> 32f
        }
        val labels = PdfLabels(printSettings.labelLanguage)
        val firmName = company?.businessName?.ifBlank { "Vanijya Business Vault" } ?: "Vanijya Business Vault"
        val docTitle = labels.docTitle(docType, isBillOfSupply = true)
        val boxCorner = if (isModern) 6f else 0f

        val builder = VanijyaPdfDocumentBuilder(
            context = context,
            accentColor = printSettings.effectiveAccentColorFor(docType),
            showVanijyaFooter = printSettings.showVanijyaFooter,
            footerLeftText = printSettings.effectiveFooterLeftText(),
            watermarkText = if (payment.status.equals("Cancelled", ignoreCase = true)) "CANCELLED" else null,
            pageWidthPt = pageWidthPt,
            pageHeightPt = pageHeightPt,
            marginPt = marginPt,
            firstPageTopMarginPt = if (template == PdfTemplate.LETTERHEAD) printSettings.letterheadTopMarginPt() else marginPt,
            bottomMarginPt = if (template == PdfTemplate.LETTERHEAD) printSettings.letterheadBottomMarginPt() else marginPt,
            blockGapPt = if (isThermal) 5f else 9f,
            fontScale = printSettings.fontSize.scale * if (is58) 0.85f else if (pageWidthPt <= 420) 0.92f else 1.0f,
            blackAndWhite = printSettings.blackAndWhitePrint,
            showPageFooter = !isThermal
        )

        val pad = if (isThermal) 4f else 7f
        val innerW = builder.contentWidth - pad * 2f
        val isCompact = pageWidthPt <= 420
        val showLogoForDoc = if (isThermal) {
            printSettings.showLogoOnThermalReceipt && printSettings.shouldShowLogoFor(docType)
        } else {
            template != PdfTemplate.LETTERHEAD && printSettings.shouldShowLogoFor(docType)
        }
        val showSigForDoc = !isThermal && printSettings.shouldShowSignatureFor(docType)

        val logoBitmap = if (showLogoForDoc) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.logoUri.orEmpty(), maxDimPx = 320)?.let { raw ->
                if (isThermal) {
                    try {
                        CompanyMediaProcessor.toMonochromeThermalBitmap(raw, if (is58) 120 else 160, if (is58) 50 else 64)
                    } finally {
                        if (!raw.isRecycled) raw.recycle()
                    }
                } else raw
            }
        } else null
        val signatureBitmap = if (showSigForDoc) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.signatureUri.orEmpty(), maxDimPx = 440)
        } else null

        try {
        // 1. Header
        val useBand = isModern && !builder.blackAndWhite
        val headerSub = buildList {
            if (!company?.address.isNullOrBlank()) add(company!!.address.trim())
            if (!company?.phone.isNullOrBlank()) add("Ph: ${company!!.phone.trim()}")
            if (!company?.gstin.isNullOrBlank()) add("GSTIN: ${company!!.gstin.trim()}")
        }.joinToString(if (isThermal) "\n" else "  |  ")

        val titleSize = if (isThermal) 9.5f else 13.5f
        val firmSize = if (isThermal) 10.5f else 14.5f
        val logoBoxPt = if (logoBitmap != null) {
            when {
                isThermal -> if (is58) 26f else 32f
                isCompact -> printSettings.logoSize.compactPt
                else -> printSettings.logoSize.standardPt
            }
        } else 0f
        val logoGap = if (logoBitmap != null && !isThermal) 7f else 0f
        val textColW = if (isThermal) innerW else (innerW - logoBoxPt - logoGap).coerceAtLeast(60f)

        val textStackH = builder.measureTextHeight(firmName, textColW, firmSize, true) +
            (if (headerSub.isNotBlank()) builder.measureTextHeight(headerSub, textColW, 7.0f, false) + 3f else 0f) +
            builder.measureTextHeight(docTitle, textColW, titleSize, true) + 6f
        val headerH = if (isThermal) {
            (if (logoBitmap != null) logoBoxPt + 4f else 0f) + textStackH + pad * 2f
        } else {
            maxOf(logoBoxPt, textStackH) + pad * 2f
        }

        builder.drawBorderedSection(
            heightPt = headerH,
            fillColor = if (useBand) builder.effectiveAccentColor else null,
            drawBoxBorder = !isMinimal && !isThermal,
            drawBottomRuleOnly = isMinimal || isThermal,
            cornerRadiusPt = boxCorner
        ) { topY, leftX, _, _ ->
            var y = topY + pad
            var textX = leftX + pad
            val align = if (isThermal) PdfCellAlign.CENTER else PdfCellAlign.LEFT
            if (logoBitmap != null && !logoBitmap.isRecycled) {
                if (isThermal) {
                    val box = RectF(leftX + pad + (innerW - innerW * 0.55f) / 2f, y, leftX + pad + (innerW + innerW * 0.55f) / 2f, y + logoBoxPt)
                    val dst = CompanyMediaProcessor.fitBitmapRect(logoBitmap.width, logoBitmap.height, box)
                    builder.addDrawCommand { canvas ->
                        canvas.drawBitmap(logoBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                    }
                    y += logoBoxPt + 4f
                } else {
                    val logoTop = topY + (headerH - logoBoxPt) / 2f
                    val box = RectF(textX, logoTop, textX + logoBoxPt, logoTop + logoBoxPt)
                    val dst = CompanyMediaProcessor.fitBitmapRect(logoBitmap.width, logoBitmap.height, box)
                    builder.addDrawCommand { canvas ->
                        if (useBand) {
                            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
                            canvas.drawRoundRect(RectF(box.left - 2f, box.top - 2f, box.right + 2f, box.bottom + 2f), 4f, 4f, bg)
                        }
                        canvas.drawBitmap(logoBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    }
                    textX += logoBoxPt + logoGap
                }
            }
            y += builder.drawTextInBox(
                firmName, textX, y, textColW, firmSize,
                if (useBand) Color.WHITE else builder.effectiveAccentColor, bold = true, align = align
            ) + 2f
            if (headerSub.isNotBlank()) {
                y += builder.drawTextInBox(
                    headerSub, textX, y, textColW, 7.0f,
                    if (useBand) Color.argb(230, 255, 255, 255) else VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    align = align
                ) + 4f
            }
            builder.drawTextInBox(
                docTitle, textX, y, textColW, titleSize,
                if (useBand) Color.WHITE else builder.effectiveAccentColor, bold = true, align = align
            )
        }

        // 2. Receipt / Voucher Details & Party Summary
        val amountFormatted = Money(payment.totalAmountPaise).formatIndian(includeSymbol = true, decimals = 2)
        val amountWords = IndianNumberToWords.toCurrencyWords(Money(payment.totalAmountPaise))
        val detailPairs = buildList {
            add((if (isPaymentOut) labels.voucherNo else labels.receiptNo) to payment.paymentNumber.ifBlank { payment.id.take(8) })
            add(labels.receiverDate to ClassicGstInvoicePdfGenerator.formatDate(payment.paymentDate))
            add((if (isPaymentOut) labels.paidTo else labels.receivedFrom) to payment.partyName.ifBlank { if (isPaymentOut) "Supplier / Payee" else "Customer" })
            val pPhone = party?.phone.orEmpty()
            if (pPhone.isNotBlank()) add("Phone" to pPhone)
            val pGstin = party?.gstin.orEmpty()
            if (pGstin.isNotBlank()) add("GSTIN" to pGstin)
            add(labels.paymentMode to payment.primaryMode.ifBlank { "Cash" })
            if (payment.referenceNo.isNotBlank()) add(labels.referenceNo to payment.referenceNo)
            if (payment.discountPaise > 0L) add(labels.discount to Money(payment.discountPaise).formatIndian())
            if (payment.unallocatedAdvancePaise > 0L) add("Advance Credit" to Money(payment.unallocatedAdvancePaise).formatIndian())
        }

        val lineH = (12.5f * builder.fontScale).coerceAtLeast(10.5f)
        val amountBoxH = builder.measureTextHeight(amountWords, innerW - 10f, 7.2f, true) + 32f
        val detailsH = detailPairs.size * lineH + amountBoxH + pad * 2f + 6f

        builder.drawBorderedSection(
            heightPt = detailsH,
            drawBoxBorder = !isMinimal && !isThermal,
            drawBottomRuleOnly = isMinimal || isThermal,
            cornerRadiusPt = boxCorner
        ) { topY, leftX, _, _ ->
            var y = topY + pad
            val kW = innerW * 0.42f
            val vW = innerW - kW
            detailPairs.forEach { (k, v) ->
                builder.drawTextInBox(k, leftX + pad, y, kW, 7.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                builder.drawTextInBox(v, leftX + pad + kW, y, vW, 7.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true, align = PdfCellAlign.RIGHT)
                y += lineH
            }
            y += 4f
            val boxTop = y
            builder.addDrawCommand { canvas ->
                val rect = RectF(leftX + pad, boxTop, leftX + pad + innerW, boxTop + amountBoxH)
                if (!builder.blackAndWhite && !isMinimal && !isThermal) {
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = VanijyaPdfConstants.COLOR_SOFT_HEADER_BG
                        style = Paint.Style.FILL
                    }
                    canvas.drawRect(rect, fill)
                }
                canvas.drawRect(rect, builder.strongBorderPaint)
            }
            val amountLabel = if (isPaymentOut) labels.amountPaid else labels.amountReceived
            builder.drawTextInBox(
                text = "$amountLabel: $amountFormatted",
                x = leftX + pad + 5f,
                y = boxTop + 5f,
                width = innerW - 10f,
                sizePt = if (isThermal) 8.4f else 10.2f,
                color = builder.effectiveAccentColor,
                bold = true,
                align = PdfCellAlign.CENTER
            )
            builder.drawTextInBox(
                text = amountWords,
                x = leftX + pad + 5f,
                y = boxTop + 21f,
                width = innerW - 10f,
                sizePt = 7.1f,
                color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                bold = false,
                align = PdfCellAlign.CENTER
            )
        }

        // 3. Settled Invoices / Bills Table
        if (allocations.isNotEmpty()) {
            val cols = listOf(
                PdfTableColumn(labels.colSr, 12f, PdfCellAlign.CENTER),
                PdfTableColumn(if (isPaymentOut) "Settled Bills" else labels.settledInvoices, 54f, PdfCellAlign.LEFT),
                PdfTableColumn(labels.colAmount, 34f, PdfCellAlign.RIGHT)
            )
            val rows = allocations.mapIndexed { idx, alloc ->
                val sub = if (alloc.discountAllowedPaise > 0L) {
                    "Disc: ${Money(alloc.discountAllowedPaise).formatIndian()}"
                } else ""
                listOf(
                    PdfTableCell("${idx + 1}"),
                    PdfTableCell(alloc.txnDocNumber.ifBlank { alloc.txnId }, subText = sub, bold = true),
                    PdfTableCell(Money(alloc.allocatedAmountPaise).formatIndian(), bold = true)
                )
            }
            val totalAlloc = allocations.sumOf { it.allocatedAmountPaise }
            val footer = listOf(
                PdfTableCell(""),
                PdfTableCell("Total Settled", bold = true),
                PdfTableCell(Money(totalAlloc).formatIndian(), bold = true)
            )
            builder.drawTable(
                columns = cols,
                rows = rows,
                headerBgColor = builder.effectiveAccentColor,
                headerTextColor = Color.WHITE,
                fontSizePt = if (isThermal) 6.8f else 7.6f,
                headerFontSizePt = if (isThermal) 6.6f else 7.4f,
                cellPadH = if (isThermal) 2f else 4f,
                cellPadV = 3f,
                zebraStripe = !isMinimal && !isThermal,
                footerRow = footer,
                minimalStyle = isMinimal || isThermal,
                trackAsPrimaryItemsTable = true,
                addGapAfter = true
            )
        }

        // 4. Notes + Dual Signature Boxes (Receiver/Payee Signature & Authorised Signatory)
        if (payment.notes.isNotBlank()) {
            val notesH = builder.measureTextHeight("Notes: ${payment.notes}", innerW, 7.2f, false) + pad * 2f
            builder.drawBorderedSection(
                heightPt = notesH,
                drawBoxBorder = !isMinimal && !isThermal,
                drawBottomRuleOnly = isMinimal || isThermal,
                cornerRadiusPt = boxCorner
            ) { topY, leftX, _, _ ->
                builder.drawTextInBox("Notes: ${payment.notes}", leftX + pad, topY + pad, innerW, 7.2f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
            }
        }

        // No signature on thermal receipts; non-thermal receipts show Receiver/Payee left & Authorised Signatory right
        if (!isThermal) {
            val sigH = ClassicGstInvoicePdfGenerator.computeAuthorisedSignatoryBlockHeight(
                company = company,
                compact = isCompact,
                showSignature = showSigForDoc
            )
            builder.drawBorderedSection(
                heightPt = sigH,
                drawBoxBorder = !isMinimal,
                cornerRadiusPt = boxCorner,
                addGapAfter = false
            ) { topY, leftX, _, _ ->
                val halfW = builder.contentWidth / 2f
                val leftSigLabel = if (isPaymentOut) labels.payeeSignature else labels.receiverSignature
                if (!isMinimal) {
                    builder.addDrawCommand { canvas ->
                        canvas.drawLine(leftX + halfW, topY, leftX + halfW, topY + sigH, builder.borderPaint)
                    }
                }
                builder.addDrawCommand { canvas ->
                    val lineY = topY + sigH - 18f
                    canvas.drawLine(leftX + pad + 12f, lineY, leftX + halfW - pad - 12f, lineY, builder.borderPaint)
                }
                builder.drawTextInBox(leftSigLabel, leftX + pad, topY + sigH - 15f, halfW - pad * 2f, 7.2f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = true, align = PdfCellAlign.CENTER)
                ClassicGstInvoicePdfGenerator.drawAuthorisedSignatoryColumn(
                    builder = builder,
                    company = company,
                    firmName = firmName,
                    signatureBitmap = signatureBitmap,
                    showSignature = showSigForDoc,
                    authorisedLabel = labels.authorisedSignatory,
                    x = leftX + halfW,
                    topY = topY,
                    width = halfW,
                    height = sigH,
                    compact = isCompact
                )
            }
        }

        val fileName = VanijyaPdfPrintAndShareHelper.buildInvoicePdfFileName(
            docNumber = payment.paymentNumber.ifBlank { if (isPaymentOut) "PAY" else "RCPT" },
            partyName = payment.partyName
        )
        val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, fileName)
        val result = builder.writeToFile(outFile)
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return result.copy(generationTimeMs = elapsedMs)
        } finally {
            logoBitmap?.takeIf { !it.isRecycled }?.recycle()
            signatureBitmap?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    /**
     * Generates a compact Expense Voucher PDF (A5 default or user template) with payee/vendor,
     * category, amount in figures & words, payment mode, date, reference/bill no, optional GST/ITC,
     * and Payee Signature + Authorised Signatory boxes.
     */
    fun generateExpenseVoucherPdf(
        context: Context,
        company: CompanyEntity?,
        expense: ExpenseEntity,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        templateOverride: PdfTemplate? = null,
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val docType = PdfPrintSettings.DOC_TYPE_EXPENSE
        val detailRows = buildList {
            add("Voucher No" to expense.expenseNumber.ifBlank { "EXP-${expense.id.take(6).uppercase()}" })
            add("Date" to ClassicGstInvoicePdfGenerator.formatDate(expense.expenseDate))
            add("Category" to expense.categoryName.ifBlank { "General Expense" })
            add("Payee / Vendor" to expense.vendorName.ifBlank { expense.categoryName.ifBlank { "Cash Expense" } })
            if (expense.vendorGstin.isNotBlank()) add("Vendor GSTIN" to expense.vendorGstin)
            add("Payment Mode" to buildString {
                append(expense.paymentMode.ifBlank { "CASH" })
                if (expense.bankAccountName.isNotBlank()) append(" (${expense.bankAccountName})")
            })
            if (expense.billNumber.isNotBlank()) add("Bill / Ref No" to expense.billNumber)
            if (expense.isGstEnabled && expense.gstTotalPaise > 0L) {
                add("Taxable Value" to Money(expense.taxablePaise).formatIndian())
                add("GST (${expense.gstRateBps / 100}%)" to Money(expense.gstTotalPaise).formatIndian())
                add("ITC Eligibility" to if (expense.itcEligible) "ITC Eligible" else "Ineligible")
            }
        }
        return generateCompactVoucherPdf(
            context = context,
            company = company,
            docType = docType,
            voucherNo = expense.expenseNumber.ifBlank { "EXP-${expense.id.take(6).uppercase()}" },
            partyOrPayee = expense.vendorName.ifBlank { expense.categoryName },
            amountPaise = expense.amountPaise,
            amountHeading = "Expense Amount",
            detailRows = detailRows,
            notes = expense.note,
            leftSignatureLabel = PdfLabels(printSettings.labelLanguage).payeeSignature,
            isCancelled = expense.isDeleted,
            printSettings = printSettings,
            templateOverride = templateOverride,
            outputFileOverride = outputFileOverride
        )
    }

    /**
     * Generates a compact Cash In or Cash Out Voucher PDF with party/payee, category, amount in figures
     * and Indian words, mode ("CASH"), date, reference/source number, note, and dual signature boxes.
     */
    fun generateCashVoucherPdf(
        context: Context,
        company: CompanyEntity?,
        cashEntry: CashEntryEntity,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        templateOverride: PdfTemplate? = null,
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val isCashIn = cashEntry.direction.equals("IN", ignoreCase = true)
        val docType = if (isCashIn) PdfPrintSettings.DOC_TYPE_CASH_IN else PdfPrintSettings.DOC_TYPE_CASH_OUT
        val labels = PdfLabels(printSettings.labelLanguage)
        val voucherNo = cashEntry.entryNumber.ifBlank {
            if (isCashIn) "CI-${cashEntry.id.take(6).uppercase()}" else "CO-${cashEntry.id.take(6).uppercase()}"
        }
        val detailRows = buildList {
            add(labels.voucherNo to voucherNo)
            add(labels.receiverDate to ClassicGstInvoicePdfGenerator.formatDate(cashEntry.entryDate))
            add((if (isCashIn) labels.receivedFrom else labels.paidTo) to cashEntry.partyName.ifBlank { cashEntry.category.ifBlank { "Cash Counter" } })
            add("Category" to cashEntry.category.ifBlank { "General" })
            add(labels.paymentMode to "Cash")
            if (cashEntry.referenceNo.isNotBlank()) add(labels.referenceNo to cashEntry.referenceNo)
            if (cashEntry.sourceNumber.isNotBlank()) add("Linked Document" to cashEntry.sourceNumber)
            if (cashEntry.adjustmentReason.isNotBlank()) add(labels.reason to cashEntry.adjustmentReason)
        }
        return generateCompactVoucherPdf(
            context = context,
            company = company,
            docType = docType,
            voucherNo = voucherNo,
            partyOrPayee = cashEntry.partyName.ifBlank { cashEntry.category },
            amountPaise = cashEntry.amountPaise,
            amountHeading = if (isCashIn) labels.amountReceived else labels.amountPaid,
            detailRows = detailRows,
            notes = cashEntry.note,
            leftSignatureLabel = if (isCashIn) labels.receiverSignature else labels.payeeSignature,
            isCancelled = cashEntry.isDeleted,
            printSettings = printSettings,
            templateOverride = templateOverride,
            outputFileOverride = outputFileOverride
        )
    }

    private fun generateCompactVoucherPdf(
        context: Context,
        company: CompanyEntity?,
        docType: String,
        voucherNo: String,
        partyOrPayee: String,
        amountPaise: Long,
        amountHeading: String,
        detailRows: List<Pair<String, String>>,
        notes: String,
        leftSignatureLabel: String,
        isCancelled: Boolean,
        printSettings: PdfPrintSettings,
        templateOverride: PdfTemplate?,
        outputFileOverride: File?
    ): GeneratedPdfResult {
        val startNs = System.nanoTime()
        val template = templateOverride ?: printSettings.templateFor(docType)
        val isThermal = template == PdfTemplate.THERMAL_80MM || template == PdfTemplate.THERMAL_58MM
        val is58 = template == PdfTemplate.THERMAL_58MM
        val isMinimal = template == PdfTemplate.MINIMAL
        val isModern = template == PdfTemplate.MODERN

        val pageWidthPt = when {
            is58 -> 164
            isThermal -> 226
            template == PdfTemplate.COMPACT_A5 -> PdfPaperSize.A5.widthPt
            else -> printSettings.paperSize.widthPt
        }
        val pageHeightPt = when {
            isThermal -> 440
            template == PdfTemplate.COMPACT_A5 -> PdfPaperSize.A5.heightPt
            else -> printSettings.paperSize.heightPt
        }
        val marginPt = when {
            is58 -> 6f
            isThermal -> 8f
            pageWidthPt <= 420 -> 20f
            else -> 32f
        }
        val labels = PdfLabels(printSettings.labelLanguage)
        val firmName = company?.businessName?.ifBlank { "Vanijya Business Vault" } ?: "Vanijya Business Vault"
        val docTitle = labels.docTitle(docType, isBillOfSupply = true)
        val boxCorner = if (isModern) 6f else 0f

        val builder = VanijyaPdfDocumentBuilder(
            context = context,
            accentColor = printSettings.effectiveAccentColorFor(docType),
            showVanijyaFooter = printSettings.showVanijyaFooter,
            footerLeftText = printSettings.effectiveFooterLeftText(),
            watermarkText = if (isCancelled) "CANCELLED" else null,
            pageWidthPt = pageWidthPt,
            pageHeightPt = pageHeightPt,
            marginPt = marginPt,
            firstPageTopMarginPt = if (template == PdfTemplate.LETTERHEAD) printSettings.letterheadTopMarginPt() else marginPt,
            bottomMarginPt = if (template == PdfTemplate.LETTERHEAD) printSettings.letterheadBottomMarginPt() else marginPt,
            blockGapPt = if (isThermal) 5f else 9f,
            fontScale = printSettings.fontSize.scale * if (is58) 0.85f else if (pageWidthPt <= 420) 0.92f else 1.0f,
            blackAndWhite = printSettings.blackAndWhitePrint,
            showPageFooter = !isThermal
        )

        val pad = if (isThermal) 4f else 7f
        val innerW = builder.contentWidth - pad * 2f
        val isCompact = pageWidthPt <= 420
        val showLogoForDoc = if (isThermal) {
            printSettings.showLogoOnThermalReceipt && printSettings.shouldShowLogoFor(docType)
        } else {
            template != PdfTemplate.LETTERHEAD && printSettings.shouldShowLogoFor(docType)
        }
        val showSigForDoc = !isThermal && printSettings.shouldShowSignatureFor(docType)
        val logoBitmap = if (showLogoForDoc) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.logoUri.orEmpty(), maxDimPx = 320)?.let { raw ->
                if (isThermal) {
                    try {
                        CompanyMediaProcessor.toMonochromeThermalBitmap(raw, if (is58) 120 else 160, if (is58) 50 else 64)
                    } finally {
                        if (!raw.isRecycled) raw.recycle()
                    }
                } else raw
            }
        } else null
        val signatureBitmap = if (showSigForDoc) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.signatureUri.orEmpty(), maxDimPx = 440)
        } else null

        try {
        val useBand = isModern && !builder.blackAndWhite
        val headerSub = buildList {
            if (!company?.address.isNullOrBlank()) add(company!!.address.trim())
            if (!company?.phone.isNullOrBlank()) add("Ph: ${company!!.phone.trim()}")
            if (!company?.gstin.isNullOrBlank()) add("GSTIN: ${company!!.gstin.trim()}")
        }.joinToString(if (isThermal) "\n" else "  |  ")

        val titleSize = if (isThermal) 9.5f else 13.0f
        val firmSize = if (isThermal) 10.5f else 14.0f
        val logoBoxPt = if (logoBitmap != null) {
            when {
                isThermal -> if (is58) 26f else 32f
                isCompact -> printSettings.logoSize.compactPt
                else -> printSettings.logoSize.standardPt
            }
        } else 0f
        val logoGap = if (logoBitmap != null && !isThermal) 7f else 0f
        val textColW = if (isThermal) innerW else (innerW - logoBoxPt - logoGap).coerceAtLeast(60f)

        val textStackH = builder.measureTextHeight(firmName, textColW, firmSize, true) +
            (if (headerSub.isNotBlank()) builder.measureTextHeight(headerSub, textColW, 7.0f, false) + 3f else 0f) +
            builder.measureTextHeight(docTitle, textColW, titleSize, true) + 6f
        val headerH = if (isThermal) {
            (if (logoBitmap != null) logoBoxPt + 4f else 0f) + textStackH + pad * 2f
        } else {
            maxOf(logoBoxPt, textStackH) + pad * 2f
        }

        builder.drawBorderedSection(
            heightPt = headerH,
            fillColor = if (useBand) builder.effectiveAccentColor else null,
            drawBoxBorder = !isMinimal && !isThermal,
            drawBottomRuleOnly = isMinimal || isThermal,
            cornerRadiusPt = boxCorner
        ) { topY, leftX, _, _ ->
            var y = topY + pad
            var textX = leftX + pad
            val align = if (isThermal) PdfCellAlign.CENTER else PdfCellAlign.LEFT
            if (logoBitmap != null && !logoBitmap.isRecycled) {
                if (isThermal) {
                    val box = RectF(leftX + pad + (innerW - innerW * 0.55f) / 2f, y, leftX + pad + (innerW + innerW * 0.55f) / 2f, y + logoBoxPt)
                    val dst = CompanyMediaProcessor.fitBitmapRect(logoBitmap.width, logoBitmap.height, box)
                    builder.addDrawCommand { canvas ->
                        canvas.drawBitmap(logoBitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
                    }
                    y += logoBoxPt + 4f
                } else {
                    val logoTop = topY + (headerH - logoBoxPt) / 2f
                    val box = RectF(textX, logoTop, textX + logoBoxPt, logoTop + logoBoxPt)
                    val dst = CompanyMediaProcessor.fitBitmapRect(logoBitmap.width, logoBitmap.height, box)
                    builder.addDrawCommand { canvas ->
                        if (useBand) {
                            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
                            canvas.drawRoundRect(RectF(box.left - 2f, box.top - 2f, box.right + 2f, box.bottom + 2f), 4f, 4f, bg)
                        }
                        canvas.drawBitmap(logoBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    }
                    textX += logoBoxPt + logoGap
                }
            }
            y += builder.drawTextInBox(
                firmName, textX, y, textColW, firmSize,
                if (useBand) Color.WHITE else builder.effectiveAccentColor, bold = true, align = align
            ) + 2f
            if (headerSub.isNotBlank()) {
                y += builder.drawTextInBox(
                    headerSub, textX, y, textColW, 7.0f,
                    if (useBand) Color.argb(230, 255, 255, 255) else VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    align = align
                ) + 4f
            }
            builder.drawTextInBox(
                docTitle, textX, y, textColW, titleSize,
                if (useBand) Color.WHITE else builder.effectiveAccentColor, bold = true, align = align
            )
        }

        val amountFormatted = Money(amountPaise).formatIndian(includeSymbol = true, decimals = 2)
        val amountWords = IndianNumberToWords.toCurrencyWords(Money(amountPaise))
        val lineH = (12.5f * builder.fontScale).coerceAtLeast(10.5f)
        val amountBoxH = builder.measureTextHeight(amountWords, innerW - 10f, 7.2f, true) + 32f
        val detailsH = detailRows.size * lineH + amountBoxH + pad * 2f + 6f

        builder.drawBorderedSection(
            heightPt = detailsH,
            drawBoxBorder = !isMinimal && !isThermal,
            drawBottomRuleOnly = isMinimal || isThermal,
            cornerRadiusPt = boxCorner
        ) { topY, leftX, _, _ ->
            var y = topY + pad
            val kW = innerW * 0.42f
            val vW = innerW - kW
            detailRows.forEach { (k, v) ->
                builder.drawTextInBox(k, leftX + pad, y, kW, 7.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                builder.drawTextInBox(v, leftX + pad + kW, y, vW, 7.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true, align = PdfCellAlign.RIGHT)
                y += lineH
            }
            y += 4f
            val boxTop = y
            builder.addDrawCommand { canvas ->
                val rect = RectF(leftX + pad, boxTop, leftX + pad + innerW, boxTop + amountBoxH)
                if (!builder.blackAndWhite && !isMinimal && !isThermal) {
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = VanijyaPdfConstants.COLOR_SOFT_HEADER_BG
                        style = Paint.Style.FILL
                    }
                    canvas.drawRect(rect, fill)
                }
                canvas.drawRect(rect, builder.strongBorderPaint)
            }
            builder.drawTextInBox(
                text = "$amountHeading: $amountFormatted",
                x = leftX + pad + 5f,
                y = boxTop + 5f,
                width = innerW - 10f,
                sizePt = if (isThermal) 8.4f else 10.2f,
                color = builder.effectiveAccentColor,
                bold = true,
                align = PdfCellAlign.CENTER
            )
            builder.drawTextInBox(
                text = amountWords,
                x = leftX + pad + 5f,
                y = boxTop + 21f,
                width = innerW - 10f,
                sizePt = 7.1f,
                color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                bold = false,
                align = PdfCellAlign.CENTER
            )
        }

        if (notes.isNotBlank()) {
            val notesH = builder.measureTextHeight("Narration / Notes: $notes", innerW, 7.2f, false) + pad * 2f
            builder.drawBorderedSection(
                heightPt = notesH,
                drawBoxBorder = !isMinimal && !isThermal,
                drawBottomRuleOnly = isMinimal || isThermal,
                cornerRadiusPt = boxCorner
            ) { topY, leftX, _, _ ->
                builder.drawTextInBox("Narration / Notes: $notes", leftX + pad, topY + pad, innerW, 7.2f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
            }
        }

        if (!isThermal) {
            val sigH = ClassicGstInvoicePdfGenerator.computeAuthorisedSignatoryBlockHeight(
                company = company,
                compact = isCompact,
                showSignature = showSigForDoc
            )
            builder.drawBorderedSection(
                heightPt = sigH,
                drawBoxBorder = !isMinimal,
                cornerRadiusPt = boxCorner,
                addGapAfter = false
            ) { topY, leftX, _, _ ->
                val halfW = builder.contentWidth / 2f
                if (!isMinimal) {
                    builder.addDrawCommand { canvas ->
                        canvas.drawLine(leftX + halfW, topY, leftX + halfW, topY + sigH, builder.borderPaint)
                    }
                }
                builder.addDrawCommand { canvas ->
                    val lineY = topY + sigH - 18f
                    canvas.drawLine(leftX + pad + 12f, lineY, leftX + halfW - pad - 12f, lineY, builder.borderPaint)
                }
                builder.drawTextInBox(leftSignatureLabel, leftX + pad, topY + sigH - 15f, halfW - pad * 2f, 7.2f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = true, align = PdfCellAlign.CENTER)
                ClassicGstInvoicePdfGenerator.drawAuthorisedSignatoryColumn(
                    builder = builder,
                    company = company,
                    firmName = firmName,
                    signatureBitmap = signatureBitmap,
                    showSignature = showSigForDoc,
                    authorisedLabel = labels.authorisedSignatory,
                    x = leftX + halfW,
                    topY = topY,
                    width = halfW,
                    height = sigH,
                    compact = isCompact
                )
            }
        }

        val fileName = VanijyaPdfPrintAndShareHelper.buildInvoicePdfFileName(
            docNumber = voucherNo,
            partyName = partyOrPayee
        )
        val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, fileName)
        val result = builder.writeToFile(outFile)
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        return result.copy(generationTimeMs = elapsedMs)
        } finally {
            logoBitmap?.takeIf { !it.isRecycled }?.recycle()
            signatureBitmap?.takeIf { !it.isRecycled }?.recycle()
        }
    }
}
