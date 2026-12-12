package com.example.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import com.example.core.database.CompanyEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.IndianNumberToWords
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class InvoicePdfExtraDetails(
    val vehicleNo: String = "",
    val driverName: String = "",
    val poNumber: String = "",
    val transport: String = "",
    val shipToName: String = "",
    val shipToAddress: String = "",
    val shipToPhone: String = "",
    val shipToGstin: String = "",
    val shipToState: String = "",
    val copyLabel: String = "Original for Recipient",
    val accentColor: Int = VanijyaPdfConstants.COLOR_ACCENT_DEFAULT,
    val originalInvoiceNo: String = "",
    val originalInvoiceDate: Long = 0L,
    val reason: String = "",
    val hidePrices: Boolean? = null,
    val showAcceptedBy: Boolean = true,
    val einvoiceIrn: String = "",
    val einvoiceAckNo: String = "",
    val einvoiceAckDateMs: Long = 0L,
    val einvoiceSignedQr: String = "",
    val ewayBillNo: String = "",
    val ewayValidUntilMs: Long = 0L
)

/**
 * Generates professional Indian GST Invoices & all page-based Business Document Variants
 * (Tax Invoice, Bill of Supply, Quotation, Proforma, Sale Order, Purchase Order, Purchase Bill,
 * Delivery Challan, Credit Note, Debit Note, Cash Sale) across Classic GST, Modern, Minimal,
 * Compact A5, Letterhead, and Quotation/Proforma templates using the unified [VanijyaPdfDocumentBuilder].
 *
 * Strictly read-only with respect to financial amounts: every subtotal, discount, tax, round-off,
 * grand total, paid, and balance value comes directly from saved Room entities — never recalculated.
 */
object ClassicGstInvoicePdfGenerator {

    private val dateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private data class TemplateStyle(
        val template: PdfTemplate,
        val minimal: Boolean,
        val modernHeader: Boolean,
        val roundedBoxes: Boolean,
        val letterhead: Boolean,
        val compact: Boolean,
        val isQuotationStyle: Boolean,
        val drawBoxBorder: Boolean,
        val drawBottomRuleOnly: Boolean
    ) {
        val boxCornerRadiusPt: Float get() = if (roundedBoxes) 6f else 0f
    }

    fun generate(
        context: Context,
        company: CompanyEntity?,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        party: PartyEntity? = null,
        extraDetails: InvoicePdfExtraDetails = InvoicePdfExtraDetails(),
        showVanijyaFooter: Boolean = true,
        outputFileOverride: File? = null,
        printSettings: PdfPrintSettings? = null,
        templateOverride: PdfTemplate? = null,
        linkedDocs: List<TxnLinkEntity> = emptyList()
    ): GeneratedPdfResult {
        val startAllNs = System.nanoTime()
        val settings = printSettings ?: PdfPrintSettings(
            showVanijyaFooter = showVanijyaFooter,
            accentColor = PdfAccentColor.entries.firstOrNull { it.colorInt == extraDetails.accentColor }
                ?: PdfAccentColor.INDIGO
        )
        val effectiveShowVanijyaFooter = printSettings?.showVanijyaFooter ?: showVanijyaFooter
        val resolvedTemplate = (templateOverride ?: settings.templateFor(txn.docType)).let { tpl ->
            // Thermal templates are handled by ThermalAndReceiptPdfGenerator via VanijyaDocumentPdfRouter
            if (tpl == PdfTemplate.THERMAL_80MM || tpl == PdfTemplate.THERMAL_58MM) PdfTemplate.COMPACT_A5 else tpl
        }

        val labels = PdfLabels(settings.labelLanguage)
        val style = TemplateStyle(
            template = resolvedTemplate,
            minimal = resolvedTemplate == PdfTemplate.MINIMAL,
            modernHeader = resolvedTemplate == PdfTemplate.MODERN,
            roundedBoxes = resolvedTemplate == PdfTemplate.MODERN,
            letterhead = resolvedTemplate == PdfTemplate.LETTERHEAD,
            compact = resolvedTemplate == PdfTemplate.COMPACT_A5 || settings.paperSize == PdfPaperSize.A5,
            isQuotationStyle = resolvedTemplate == PdfTemplate.QUOTATION_PROFORMA,
            drawBoxBorder = resolvedTemplate != PdfTemplate.MINIMAL,
            drawBottomRuleOnly = resolvedTemplate == PdfTemplate.MINIMAL
        )

        val effectivePaper = if (resolvedTemplate == PdfTemplate.COMPACT_A5) PdfPaperSize.A5 else settings.paperSize
        val baseFontScale = settings.fontSize.scale * if (effectivePaper == PdfPaperSize.A5) 0.86f else 1.0f
        val marginPt = when {
            effectivePaper == PdfPaperSize.A5 -> 18f
            style.minimal -> 36f
            else -> effectivePaper.defaultMarginPt
        }
        val firstPageTopMargin = if (style.letterhead) settings.letterheadTopMarginPt() else marginPt
        val bottomMargin = if (style.letterhead) settings.letterheadBottomMarginPt() else marginPt
        val blockGap = when {
            effectivePaper == PdfPaperSize.A5 -> 7.5f
            style.minimal -> 14f
            else -> VanijyaPdfConstants.BLOCK_GAP_PT
        }

        val effectiveAccent = if (printSettings != null) {
            settings.effectiveAccentColorFor(txn.docType)
        } else {
            extraDetails.accentColor
        }

        val isCancelled = txn.status.equals("Cancelled", ignoreCase = true)
        val isInterState = txn.igstTotalPaise > 0L ||
            txn.supplyType.equals("INTER_STATE", ignoreCase = true) ||
            txn.supplyType.equals("EXPORT", ignoreCase = true) ||
            txn.supplyType.equals("SEZ", ignoreCase = true) ||
            taxLines.any { it.igstPaise > 0L }

        val isBillOfSupplyOrNonGst = txn.docType == SalesDocTypes.BILL_OF_SUPPLY ||
            company?.gstMode.equals("COMPOSITION", ignoreCase = true) ||
            company?.gstMode.equals("NON_GST", ignoreCase = true) ||
            txn.classification.equals("COMPOSITION", ignoreCase = true)

        val isQuotation = txn.docType == SalesDocTypes.ESTIMATE
        val isProforma = txn.docType == SalesDocTypes.PROFORMA
        val isChallan = txn.docType == SalesDocTypes.DELIVERY_CHALLAN
        val isCreditOrDebitNote = txn.docType == SalesDocTypes.CREDIT_NOTE || txn.docType == SalesDocTypes.DEBIT_NOTE
        val isPurchaseDoc = txn.docType == SalesDocTypes.PURCHASE_BILL ||
            txn.docType == SalesDocTypes.PURCHASE_ORDER ||
            txn.docType == SalesDocTypes.DEBIT_NOTE
        val hidePrices = isChallan && (extraDetails.hidePrices ?: settings.hidePricesOnChallan)

        val builder = VanijyaPdfDocumentBuilder(
            context = context,
            accentColor = effectiveAccent,
            showVanijyaFooter = effectiveShowVanijyaFooter,
            footerLeftText = settings.effectiveFooterLeftText(),
            watermarkText = if (isCancelled) "CANCELLED" else null,
            pageWidthPt = effectivePaper.widthPt,
            pageHeightPt = effectivePaper.heightPt,
            marginPt = marginPt,
            firstPageTopMarginPt = firstPageTopMargin,
            bottomMarginPt = bottomMargin,
            blockGapPt = blockGap,
            fontScale = baseFontScale,
            blackAndWhite = settings.blackAndWhitePrint,
            showPageFooter = !style.letterhead || settings.showVanijyaFooter
        )

        val firmName = company?.businessName?.ifBlank { "Vanijya Business Vault" } ?: "Vanijya Business Vault"

        // Resolve optional transport/PO/vehicle/driver/original-invoice details
        val resolvedVehicle = extraDetails.vehicleNo.ifBlank { extractNoteTag(txn.notes, "Vehicle", "Vehicle No") }
        val resolvedDriver = extraDetails.driverName.ifBlank { extractNoteTag(txn.notes, "Driver", "Driver Name") }
        val resolvedPo = extraDetails.poNumber.ifBlank { extractNoteTag(txn.notes, "PO", "PO No", "PO Number") }
        val resolvedTransport = extraDetails.transport.ifBlank { extractNoteTag(txn.notes, "Transport", "Transporter") }
        val linkedOrig = linkedDocs.firstOrNull { it.targetTxnId == txn.id } ?: linkedDocs.firstOrNull()
        val resolvedOrigInvNo = extraDetails.originalInvoiceNo
            .ifBlank { extractNoteTag(txn.notes, "Original Invoice", "Original Invoice No", "Orig Inv") }
            .ifBlank { linkedOrig?.sourceDocNumber.orEmpty() }
        val resolvedOrigInvDate = extraDetails.originalInvoiceDate.takeIf { it > 0L }
            ?: linkedOrig?.createdAt?.takeIf { it > 0L }
            ?: 0L
        val resolvedReason = extraDetails.reason
            .ifBlank { extractNoteTag(txn.notes, "Reason", "Return Reason") }
            .ifBlank { if (isCreditOrDebitNote) stripTaggedNoteLines(txn.notes).lines().firstOrNull().orEmpty() else "" }
        val cleanNotes = stripTaggedNoteLines(txn.notes)

        // Load optional logo & signature bitmaps safely from local URIs/files
        val showLogoForDoc = settings.shouldShowLogoFor(txn.docType) && !style.letterhead
        val showSignatureForDoc = settings.shouldShowSignatureFor(txn.docType)
        val logoBitmap = if (showLogoForDoc) {
            loadLocalBitmapSafe(context, company?.logoUri.orEmpty(), maxDimPx = 384)
        } else null
        val signatureUri = txn.signatureUri.ifBlank { company?.signatureUri.orEmpty() }
        val signatureBitmap = if (showSignatureForDoc) {
            loadLocalBitmapSafe(context, signatureUri, maxDimPx = 480)
        } else null

        val copiesToPrint: List<String> = if (printSettings != null) {
            settings.effectiveCopies().map { it.headerFor(settings.labelLanguage) }
        } else {
            listOf(extraDetails.copyLabel)
        }

        copiesToPrint.forEachIndexed { copyIndex, copyLabel ->
            if (copyIndex > 0) {
                builder.startNewPage(customTopMarginPt = firstPageTopMargin)
            }

            // SECTION 1: HEADER
            drawHeaderSection(
                builder = builder,
                company = company,
                firmName = firmName,
                docTitle = labels.docTitle(txn.docType, isBillOfSupplyOrNonGst),
                copyLabel = copyLabel,
                logoBitmap = logoBitmap,
                logoSize = settings.logoSize,
                style = style
            )

            // SECTION 1B: E-INVOICE BLOCK (IRN, Ack No, Ack Date & Signed QR)
            if (settings.showEinvoiceBlock && (extraDetails.einvoiceIrn.isNotBlank() || extraDetails.einvoiceAckNo.isNotBlank())) {
                drawEinvoiceBlockSection(
                    builder = builder,
                    style = style,
                    irn = extraDetails.einvoiceIrn,
                    ackNo = extraDetails.einvoiceAckNo,
                    ackDateMs = extraDetails.einvoiceAckDateMs,
                    signedQrText = extraDetails.einvoiceSignedQr
                )
            }

            // SECTION 2: DOCUMENT DETAILS (+ Credit/Debit Note Original Invoice row, E-Way Bill & Dispatch details)
            drawInvoiceDetailsSection(
                builder = builder,
                txn = txn,
                labels = labels,
                style = style,
                vehicleNo = if (isChallan) "" else resolvedVehicle,
                poNumber = resolvedPo,
                transport = if (isChallan) "" else resolvedTransport,
                origInvoiceNo = if (isCreditOrDebitNote) resolvedOrigInvNo else "",
                origInvoiceDate = if (isCreditOrDebitNote) resolvedOrigInvDate else 0L,
                reason = if (isCreditOrDebitNote) resolvedReason else "",
                ewayBillNo = extraDetails.ewayBillNo,
                ewayValidUntilMs = extraDetails.ewayValidUntilMs
            )

            // SECTION 2B: DEDICATED DISPATCH DETAILS FOR DELIVERY CHALLAN
            if (isChallan) {
                drawChallanDispatchSection(
                    builder = builder,
                    labels = labels,
                    style = style,
                    vehicleNo = resolvedVehicle,
                    driverName = resolvedDriver,
                    transporter = resolvedTransport
                )
            }

            // SECTION 3: PARTIES (BILL TO / SUPPLIER | SHIP TO)
            drawPartiesSection(
                builder = builder,
                txn = txn,
                party = party,
                extra = extraDetails,
                labels = labels,
                style = style,
                isPurchaseDoc = isPurchaseDoc
            )

            // SECTION 4 & 5: ITEMS TABLE + KEEP-TOGETHER TOTALS AREA
            val totalsLayoutSpec = prepareTotalsSpec(
                builder = builder,
                txn = txn,
                lines = lines,
                charges = charges,
                taxLines = taxLines,
                labels = labels,
                style = style,
                isInterState = isInterState,
                isBillOfSupplyOrNonGst = isBillOfSupplyOrNonGst,
                isQuotation = isQuotation,
                isProforma = isProforma,
                hidePrices = hidePrices
            )

            drawItemsTableSection(
                builder = builder,
                lines = lines,
                labels = labels,
                settings = settings,
                style = style,
                isInterState = isInterState,
                isBillOfSupplyOrNonGst = isBillOfSupplyOrNonGst,
                hidePrices = hidePrices,
                keepWithTotalsHeightPt = totalsLayoutSpec.totalHeightPt
            )

            drawTotalsSection(
                builder = builder,
                spec = totalsLayoutSpec,
                labels = labels,
                style = style
            )

            // SECTION 6: HSN / SAC TAX SUMMARY TABLE
            if (!hidePrices && !isBillOfSupplyOrNonGst && taxLines.isNotEmpty() && settings.showHsnColumn) {
                drawHsnSummarySection(
                    builder = builder,
                    taxLines = taxLines,
                    isInterState = isInterState,
                    style = style
                )
            }

            // Pre-compute signature height so Bank & Terms + Signatures stay together
            // and the signature block is NEVER orphaned alone on a blank trailing page.
            val sigSectionHeight = computeSignaturesSectionHeight(
                company = company,
                style = style,
                isChallan = isChallan,
                showSignature = showSignatureForDoc
            )

            // SECTION 7: BANK & UPI QR + TERMS & NOTES (Quotation hides bank/payment or uses Terms of Offer)
            drawBankAndTermsSection(
                builder = builder,
                company = company,
                firmName = firmName,
                txn = txn,
                cleanNotes = cleanNotes,
                labels = labels,
                settings = settings,
                style = style,
                isQuotation = isQuotation,
                isChallan = isChallan,
                hidePrices = hidePrices,
                keepTogetherNextHeightPt = sigSectionHeight
            )

            // SECTION 8: SIGNATURES (Last page only; never overlaps totals/terms; keeps Received by on Challan)
            drawSignaturesSection(
                builder = builder,
                company = company,
                firmName = firmName,
                signatureBitmap = signatureBitmap,
                showSignature = showSignatureForDoc,
                labels = labels,
                style = style,
                isQuotation = isQuotation,
                isProforma = isProforma,
                isChallan = isChallan,
                showAcceptedBy = extraDetails.showAcceptedBy
            )
        }

        val fileName = VanijyaPdfPrintAndShareHelper.buildInvoicePdfFileName(
            docNumber = txn.docNumber,
            partyName = txn.partyName
        )
        val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, fileName)
        val writeResult = builder.writeToFile(outFile)
        val totalElapsedMs = ((System.nanoTime() - startAllNs) / 1_000_000L).coerceAtLeast(1L)

        logoBitmap?.recycle()
        signatureBitmap?.recycle()

        return writeResult.copy(generationTimeMs = totalElapsedMs)
    }

    // -------------------------------------------------------------------------
    // SECTION 1: HEADER
    // -------------------------------------------------------------------------
    private fun drawHeaderSection(
        builder: VanijyaPdfDocumentBuilder,
        company: CompanyEntity?,
        firmName: String,
        docTitle: String,
        copyLabel: String,
        logoBitmap: Bitmap?,
        logoSize: PdfLogoSize,
        style: TemplateStyle
    ) {
        val pad = if (style.compact) 5.5f else 8f

        // Letterhead template reserves blank top space for pre-printed stationery and renders only doc title strip
        if (style.letterhead) {
            val titleSize = if (style.compact) 12.5f else 14f
            val titleH = builder.measureTextHeight(docTitle, builder.contentWidth - pad * 2f, titleSize, true)
            val copyH = builder.measureTextHeight(copyLabel, builder.contentWidth - pad * 2f, 7.6f, false)
            val secH = titleH + copyH + pad * 2f + 2f
            builder.drawBorderedSection(
                heightPt = secH,
                drawBoxBorder = false,
                drawBottomRuleOnly = true
            ) { topY, leftX, widthPt, _ ->
                val drawnTitle = builder.drawTextInBox(
                    text = docTitle,
                    x = leftX + pad,
                    y = topY + pad,
                    width = widthPt - pad * 2f,
                    sizePt = titleSize,
                    color = builder.effectiveAccentColor,
                    bold = true,
                    align = PdfCellAlign.RIGHT
                )
                builder.drawTextInBox(
                    text = copyLabel,
                    x = leftX + pad,
                    y = topY + pad + drawnTitle + 2f,
                    width = widthPt - pad * 2f,
                    sizePt = 7.6f,
                    color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = false,
                    align = PdfCellAlign.RIGHT
                )
            }
            return
        }

        val leftColWidth = builder.contentWidth * 0.62f
        val rightColWidth = builder.contentWidth * 0.38f
        val logoBoxPt = if (logoBitmap != null) {
            if (style.compact) logoSize.compactPt else logoSize.standardPt
        } else 0f
        val logoGap = if (logoBitmap != null) 7f else 0f
        val firmTextWidth = (leftColWidth - pad * 2f - logoBoxPt - logoGap).coerceAtLeast(60f)

        val detailLines = buildList {
            if (!company?.address.isNullOrBlank()) add(company!!.address.trim())
            val contactParts = buildList {
                if (!company?.phone.isNullOrBlank()) add("Ph: ${company!!.phone.trim()}")
                if (!company?.email.isNullOrBlank()) add("Email: ${company!!.email.trim()}")
            }
            if (contactParts.isNotEmpty()) add(contactParts.joinToString("  |  "))
            val taxParts = buildList {
                if (!company?.gstin.isNullOrBlank()) add("GSTIN: ${company!!.gstin.trim()}")
                val panVal = company?.pan?.ifBlank { derivePanFromGstin(company.gstin) }.orEmpty()
                if (panVal.isNotBlank()) add("PAN: $panVal")
                val stateLabel = formatState(company?.stateName.orEmpty(), company?.stateCode.orEmpty())
                if (stateLabel.isNotBlank()) add("State: $stateLabel")
            }
            if (taxParts.isNotEmpty()) add(taxParts.joinToString("  |  "))
        }
        val detailsText = detailLines.joinToString("\n")

        val firmTitlePt = if (style.compact) 13.5f else 16.5f
        val docTitlePt = if (style.compact) 12.0f else 14.5f
        val detailsPt = if (style.compact) 7.0f else 7.6f

        val nameH = builder.measureTextHeight(firmName, firmTextWidth, sizePt = firmTitlePt, bold = true)
        val detailsH = if (detailsText.isNotBlank()) {
            builder.measureTextHeight(detailsText, firmTextWidth, sizePt = detailsPt, bold = false) + 3f
        } else 0f
        val leftH = maxOf(logoBoxPt, nameH + detailsH)

        val rightInnerW = (rightColWidth - pad * 2f).coerceAtLeast(50f)
        val titleH = builder.measureTextHeight(docTitle, rightInnerW, sizePt = docTitlePt, bold = true)
        val copyH = builder.measureTextHeight(copyLabel, rightInnerW, sizePt = detailsPt, bold = false)
        val rightH = titleH + copyH + 4f

        val sectionH = maxOf(leftH, rightH) + pad * 2f

        val useColoredBand = style.modernHeader && !builder.blackAndWhite
        val headerFill: Int? = when {
            useColoredBand -> builder.effectiveAccentColor
            style.isQuotationStyle && !builder.blackAndWhite -> VanijyaPdfConstants.COLOR_SOFT_HEADER_BG
            else -> null
        }
        val firmColor = if (useColoredBand) Color.WHITE else builder.effectiveAccentColor
        val subColor = if (useColoredBand) Color.argb(230, 255, 255, 255) else VanijyaPdfConstants.COLOR_TEXT_SECONDARY
        val titleColor = if (useColoredBand) Color.WHITE else builder.effectiveAccentColor

        builder.drawBorderedSection(
            heightPt = sectionH,
            fillColor = headerFill,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = style.drawBottomRuleOnly,
            cornerRadiusPt = style.boxCornerRadiusPt
        ) { topY, leftX, widthPt, _ ->
            var textX = leftX + pad
            if (logoBitmap != null) {
                val logoTop = topY + (sectionH - logoBoxPt) / 2f
                val logoBox = RectF(textX, logoTop, textX + logoBoxPt, logoTop + logoBoxPt)
                val fitted = CompanyMediaProcessor.fitBitmapRect(logoBitmap.width, logoBitmap.height, logoBox)
                builder.addDrawCommand { canvas ->
                    if (useColoredBand) {
                        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.WHITE
                            this.style = Paint.Style.FILL
                        }
                        canvas.drawRoundRect(
                            RectF(logoBox.left - 2f, logoBox.top - 2f, logoBox.right + 2f, logoBox.bottom + 2f),
                            4f,
                            4f,
                            bg
                        )
                    }
                    canvas.drawBitmap(logoBitmap, null, fitted, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                }
                textX += logoBoxPt + logoGap
            }

            var curY = topY + pad
            curY += builder.drawTextInBox(
                text = firmName,
                x = textX,
                y = curY,
                width = firmTextWidth,
                sizePt = firmTitlePt,
                color = firmColor,
                bold = true,
                align = PdfCellAlign.LEFT
            )
            if (detailsText.isNotBlank()) {
                curY += 3f
                builder.drawTextInBox(
                    text = detailsText,
                    x = textX,
                    y = curY,
                    width = firmTextWidth,
                    sizePt = detailsPt,
                    color = subColor,
                    bold = false,
                    align = PdfCellAlign.LEFT
                )
            }

            val rightX = leftX + leftColWidth + pad
            val actualRightW = (widthPt - leftColWidth - pad * 2f).coerceAtLeast(50f)
            val rightStartY = topY + (sectionH - rightH) / 2f
            val drawnTitleH = builder.drawTextInBox(
                text = docTitle,
                x = rightX,
                y = rightStartY,
                width = actualRightW,
                sizePt = docTitlePt,
                color = titleColor,
                bold = true,
                align = PdfCellAlign.RIGHT
            )
            builder.drawTextInBox(
                text = copyLabel,
                x = rightX,
                y = rightStartY + drawnTitleH + 3f,
                width = actualRightW,
                sizePt = detailsPt,
                color = subColor,
                bold = false,
                align = PdfCellAlign.RIGHT
            )
        }
    }

    // -------------------------------------------------------------------------
    // SECTION 1B: E-INVOICE BLOCK (IRN, ACK NO, ACK DATE & SIGNED QR)
    // -------------------------------------------------------------------------
    private fun drawEinvoiceBlockSection(
        builder: VanijyaPdfDocumentBuilder,
        style: TemplateStyle,
        irn: String,
        ackNo: String,
        ackDateMs: Long,
        signedQrText: String
    ) {
        val pad = if (style.compact) 5f else 7f
        val qrSize = if (style.compact) 46f else 56f
        val qrColW = qrSize + pad * 2f
        val textColW = (builder.contentWidth - qrColW - pad * 2f).coerceAtLeast(120f)

        val headerLine = "e-Invoice (IRP) Details"
        val irnLine = "IRN: ${irn.ifBlank { "-" }}"
        val ackLine = buildString {
            append("Ack No: ").append(ackNo.ifBlank { "-" })
            if (ackDateMs > 0L) {
                append("   |   Ack Date: ").append(formatDate(ackDateMs))
            }
        }
        val textH = builder.measureTextHeight(headerLine, textColW, 7.2f, true) + 2f +
            builder.measureTextHeight(irnLine, textColW, 7.4f, true) + 2f +
            builder.measureTextHeight(ackLine, textColW, 7.2f, false) + pad * 2f
        val qrBlockH = qrSize + 10f + pad * 2f
        val sectionH = maxOf(textH, qrBlockH)

        builder.drawBorderedSection(
            heightPt = sectionH,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = style.drawBottomRuleOnly,
            cornerRadiusPt = style.boxCornerRadiusPt
        ) { topY, leftX, widthPt, _ ->
            var curY = topY + pad
            curY += builder.drawTextInBox(
                text = headerLine,
                x = leftX + pad,
                y = curY,
                width = textColW,
                sizePt = 7.2f,
                color = builder.accentColor,
                bold = true
            ) + 2f
            curY += builder.drawTextInBox(
                text = irnLine,
                x = leftX + pad,
                y = curY,
                width = textColW,
                sizePt = 7.4f,
                color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                bold = true
            ) + 2f
            builder.drawTextInBox(
                text = ackLine,
                x = leftX + pad,
                y = curY,
                width = textColW,
                sizePt = 7.2f,
                color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                bold = false
            )

            val qrContent = signedQrText.ifBlank { irn }
            if (qrContent.isNotBlank()) {
                val qrLeft = leftX + widthPt - pad - qrSize
                val qrTop = topY + pad
                val qrRect = RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)
                builder.addDrawCommand { canvas ->
                    UpiQrCodeGenerator.drawQrOnCanvas(canvas, qrContent, qrRect)
                }
                builder.drawTextInBox(
                    text = "e-Invoice QR",
                    x = qrLeft - 4f,
                    y = qrTop + qrSize + 2f,
                    width = qrSize + 8f,
                    sizePt = 6.2f,
                    color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = false,
                    align = PdfCellAlign.CENTER
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // SECTION 2: INVOICE DETAILS (4 equal cells; optional 2nd row for PO/Transport/Orig Invoice/E-Way)
    // -------------------------------------------------------------------------
    private fun drawInvoiceDetailsSection(
        builder: VanijyaPdfDocumentBuilder,
        txn: TxnEntity,
        labels: PdfLabels,
        style: TemplateStyle,
        vehicleNo: String,
        poNumber: String,
        transport: String,
        origInvoiceNo: String,
        origInvoiceDate: Long,
        reason: String,
        ewayBillNo: String = "",
        ewayValidUntilMs: Long = 0L
    ) {
        val padH = if (style.compact) 4.5f else 6f
        val padV = if (style.compact) 4f else 5f
        val cellW = builder.contentWidth / 4f
        val innerW = (cellW - padH * 2f).coerceAtLeast(24f)

        val docNoLabel = when (txn.docType) {
            SalesDocTypes.PURCHASE_BILL -> labels.billNo
            SalesDocTypes.ESTIMATE, SalesDocTypes.PROFORMA -> labels.quotationNo
            SalesDocTypes.SALE_ORDER, SalesDocTypes.PURCHASE_ORDER -> labels.orderNo
            SalesDocTypes.DELIVERY_CHALLAN -> labels.challanNo
            SalesDocTypes.CREDIT_NOTE, SalesDocTypes.DEBIT_NOTE -> labels.noteNo
            else -> labels.invoiceNo
        }
        val dateLabel = when (txn.docType) {
            SalesDocTypes.ESTIMATE, SalesDocTypes.PROFORMA -> labels.quotationDate
            SalesDocTypes.PURCHASE_BILL -> labels.billDate
            SalesDocTypes.DELIVERY_CHALLAN -> labels.challanDate
            SalesDocTypes.SALE_ORDER, SalesDocTypes.PURCHASE_ORDER -> labels.orderDate
            else -> labels.invoiceDate
        }
        val dueLabel = when (txn.docType) {
            SalesDocTypes.ESTIMATE, SalesDocTypes.PROFORMA -> labels.validTill
            SalesDocTypes.SALE_ORDER, SalesDocTypes.PURCHASE_ORDER -> labels.deliveryDate
            else -> labels.dueDate
        }

        val invDateStr = formatDate(txn.txnDate)
        val dueDateStr = if (txn.dueDate > 0L) formatDate(txn.dueDate) else "-"
        val posStr = formatState(txn.placeOfSupplyStateName, txn.placeOfSupplyStateCode).ifBlank { "-" }

        val row1 = listOf(
            docNoLabel to txn.docNumber.ifBlank { "-" },
            dateLabel to invDateStr,
            dueLabel to dueDateStr,
            labels.placeOfSupply to posStr
        )

        val isReturnNote = txn.docType == SalesDocTypes.CREDIT_NOTE || txn.docType == SalesDocTypes.DEBIT_NOTE
        val refundAdjustLabel = if (isReturnNote) {
            when {
                txn.paidAmountPaise >= txn.grandTotalPaise && txn.grandTotalPaise > 0L ->
                    "Refunded (${Money(txn.paidAmountPaise).formatIndian()})"
                txn.paidAmountPaise > 0L ->
                    "Part Refund ${Money(txn.paidAmountPaise).formatIndian()} + Ledger Adjust"
                else -> "Adjusted in Party Ledger"
            }
        } else ""

        val row2Items = buildList {
            if (txn.supplierBillNo.isNotBlank()) add("Supplier Bill No" to txn.supplierBillNo)
            if (txn.supplierBillDate > 0L) add("Supplier Bill Date" to formatDate(txn.supplierBillDate))
            if (txn.docType == SalesDocTypes.PURCHASE_BILL || txn.docType == SalesDocTypes.DEBIT_NOTE) {
                add(labels.itcStatus to if (txn.itcEligible) labels.itcEligible else labels.itcIneligible)
                if (txn.isReverseCharge) add("Tax Mode" to "Reverse Charge (RCM)")
            }
            if (ewayBillNo.isNotBlank()) add("E-Way Bill No" to ewayBillNo)
            if (ewayValidUntilMs > 0L) add("EWB Valid Till" to formatDate(ewayValidUntilMs))
            if (origInvoiceNo.isNotBlank()) add(labels.origInvoiceNo to origInvoiceNo)
            if (origInvoiceDate > 0L) add(labels.origInvoiceDate to formatDate(origInvoiceDate))
            if (reason.isNotBlank()) add(labels.reason to reason)
            if (refundAdjustLabel.isNotBlank()) add(labels.refundOrAdjust to refundAdjustLabel)
            if (vehicleNo.isNotBlank()) add(labels.vehicleNo to vehicleNo)
            if (poNumber.isNotBlank()) add(labels.poNumber to poNumber)
            if (transport.isNotBlank()) add(labels.transport to transport)
        }

        val row1H = row1.maxOf { (lbl, value) ->
            builder.measureTextHeight(lbl, innerW, 6.8f, false) +
                builder.measureTextHeight(value, innerW, 8.1f, true) + 2f
        } + padV * 2f

        val row2CellW = if (row2Items.isNotEmpty()) builder.contentWidth / row2Items.size else 0f
        val row2InnerW = (row2CellW - padH * 2f).coerceAtLeast(24f)
        val row2H = if (row2Items.isNotEmpty()) {
            row2Items.maxOf { (lbl, value) ->
                builder.measureTextHeight(lbl, row2InnerW, 6.8f, false) +
                    builder.measureTextHeight(value, row2InnerW, 7.9f, true) + 2f
            } + padV * 2f
        } else 0f

        val totalH = row1H + row2H

        builder.drawBorderedSection(
            heightPt = totalH,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = style.drawBottomRuleOnly,
            cornerRadiusPt = style.boxCornerRadiusPt
        ) { topY, leftX, widthPt, _ ->
            row1.forEachIndexed { idx, (lbl, value) ->
                val cx = leftX + idx * cellW
                if (idx > 0 && !style.minimal) {
                    builder.addDrawCommand { canvas ->
                        canvas.drawLine(cx, topY, cx, topY + row1H, builder.borderPaint)
                    }
                }
                val lh = builder.drawTextInBox(
                    text = lbl,
                    x = cx + padH,
                    y = topY + padV,
                    width = innerW,
                    sizePt = 6.8f,
                    color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = false
                )
                builder.drawTextInBox(
                    text = value,
                    x = cx + padH,
                    y = topY + padV + lh + 2f,
                    width = innerW,
                    sizePt = 8.1f,
                    color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                    bold = true
                )
            }

            if (row2Items.isNotEmpty()) {
                val r2Top = topY + row1H
                builder.addDrawCommand { canvas ->
                    canvas.drawLine(leftX, r2Top, leftX + widthPt, r2Top, builder.borderPaint)
                }
                row2Items.forEachIndexed { idx, (lbl, value) ->
                    val cx = leftX + idx * row2CellW
                    if (idx > 0 && !style.minimal) {
                        builder.addDrawCommand { canvas ->
                            canvas.drawLine(cx, r2Top, cx, r2Top + row2H, builder.borderPaint)
                        }
                    }
                    val lh = builder.drawTextInBox(
                        text = lbl,
                        x = cx + padH,
                        y = r2Top + padV,
                        width = row2InnerW,
                        sizePt = 6.8f,
                        color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                        bold = false
                    )
                    builder.drawTextInBox(
                        text = value,
                        x = cx + padH,
                        y = r2Top + padV + lh + 2f,
                        width = row2InnerW,
                        sizePt = 7.9f,
                        color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                        bold = true
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // SECTION 2B: DISPATCH DETAILS FOR DELIVERY CHALLAN
    // -------------------------------------------------------------------------
    private fun drawChallanDispatchSection(
        builder: VanijyaPdfDocumentBuilder,
        labels: PdfLabels,
        style: TemplateStyle,
        vehicleNo: String,
        driverName: String,
        transporter: String
    ) {
        val padH = if (style.compact) 5f else 6f
        val padV = 4.5f
        val cells = listOf(
            labels.vehicleNo to vehicleNo.ifBlank { "____________________" },
            labels.driver to driverName.ifBlank { "____________________" },
            labels.transport to transporter.ifBlank { "____________________" }
        )
        val cellW = builder.contentWidth / 3f
        val innerW = (cellW - padH * 2f).coerceAtLeast(30f)

        val titleH = builder.measureTextHeight(labels.dispatchDetails, builder.contentWidth - padH * 2f, 7.0f, true)
        val rowH = cells.maxOf { (l, v) ->
            builder.measureTextHeight(l, innerW, 6.6f, false) +
                builder.measureTextHeight(v, innerW, 7.8f, true) + 2f
        }
        val totalH = padV + titleH + 4f + rowH + padV

        builder.drawBorderedSection(
            heightPt = totalH,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = style.drawBottomRuleOnly,
            cornerRadiusPt = style.boxCornerRadiusPt
        ) { topY, leftX, widthPt, _ ->
            var curY = topY + padV
            curY += builder.drawTextInBox(
                text = labels.dispatchDetails,
                x = leftX + padH,
                y = curY,
                width = widthPt - padH * 2f,
                sizePt = 7.0f,
                color = builder.effectiveAccentColor,
                bold = true
            ) + 3f
            val rowTop = curY
            cells.forEachIndexed { idx, (lbl, value) ->
                val cx = leftX + idx * cellW
                val lh = builder.drawTextInBox(lbl, cx + padH, rowTop, innerW, 6.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                builder.drawTextInBox(value, cx + padH, rowTop + lh + 1.5f, innerW, 7.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
            }
        }
    }

    // -------------------------------------------------------------------------
    // SECTION 3: PARTIES
    // -------------------------------------------------------------------------
    private fun drawPartiesSection(
        builder: VanijyaPdfDocumentBuilder,
        txn: TxnEntity,
        party: PartyEntity?,
        extra: InvoicePdfExtraDetails,
        labels: PdfLabels,
        style: TemplateStyle,
        isPurchaseDoc: Boolean
    ) {
        val pad = if (style.compact) 5.5f else 7f
        val billName = txn.partyName.ifBlank { "Cash / Walk-in Customer" }
        val billAddress = txn.billingAddress.ifBlank { "" }.trim()
        val billPhone = txn.partyPhone.ifBlank { party?.phone.orEmpty() }.trim()
        val billGstin = txn.partyGstin.ifBlank { party?.gstin.orEmpty() }.trim()
        val billState = formatState(
            txn.placeOfSupplyStateName.ifBlank { party?.stateName.orEmpty() },
            txn.placeOfSupplyStateCode.ifBlank { party?.stateCode.orEmpty() }
        )
        val billPan = party?.pan?.ifBlank { derivePanFromGstin(billGstin) } ?: derivePanFromGstin(billGstin)

        val shipAddrRaw = extra.shipToAddress.ifBlank { txn.shippingAddress }.trim()
        val shipNameRaw = extra.shipToName.trim()
        val showShipTo = (shipAddrRaw.isNotBlank() && !shipAddrRaw.equals(billAddress, ignoreCase = true)) ||
            (shipNameRaw.isNotBlank() && !shipNameRaw.equals(billName, ignoreCase = true))

        val billLines = buildList {
            if (billAddress.isNotBlank()) add(billAddress)
            if (billPhone.isNotBlank()) add("Phone: $billPhone")
            val taxLine = buildList {
                if (billGstin.isNotBlank()) add("GSTIN: $billGstin")
                if (billPan.isNotBlank()) add("PAN: $billPan")
            }.joinToString("  |  ")
            if (taxLine.isNotBlank()) add(taxLine)
            if (billState.isNotBlank()) add("State: $billState")
        }.joinToString("\n")

        val shipName = shipNameRaw.ifBlank { billName }
        val shipLines = if (showShipTo) {
            buildList {
                if (shipAddrRaw.isNotBlank()) add(shipAddrRaw)
                val sp = extra.shipToPhone.ifBlank { billPhone }
                if (sp.isNotBlank()) add("Phone: $sp")
                val sg = extra.shipToGstin.ifBlank { billGstin }
                if (sg.isNotBlank()) add("GSTIN: $sg")
                val ss = extra.shipToState.ifBlank { billState }
                if (ss.isNotBlank()) add("State: $ss")
            }.joinToString("\n")
        } else ""

        val leftHeader = when {
            isPurchaseDoc -> labels.billFrom
            style.isQuotationStyle || txn.docType == SalesDocTypes.ESTIMATE || txn.docType == SalesDocTypes.PROFORMA -> labels.preparedFor
            else -> labels.billTo
        }
        val colW = if (showShipTo) builder.contentWidth / 2f else builder.contentWidth
        val innerW = (colW - pad * 2f).coerceAtLeast(60f)

        val labelH = builder.measureTextHeight(leftHeader, innerW, 7.2f, true)
        val leftBodyH = labelH + 3f +
            builder.measureTextHeight(billName, innerW, 9.0f, true) +
            if (billLines.isNotBlank()) 2f + builder.measureTextHeight(billLines, innerW, 7.5f, false) else 0f

        val rightBodyH = if (showShipTo) {
            labelH + 3f +
                builder.measureTextHeight(shipName, innerW, 9.0f, true) +
                if (shipLines.isNotBlank()) 2f + builder.measureTextHeight(shipLines, innerW, 7.5f, false) else 0f
        } else 0f

        val sectionH = maxOf(leftBodyH, rightBodyH) + pad * 2f

        builder.drawBorderedSection(
            heightPt = sectionH,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = style.drawBottomRuleOnly,
            cornerRadiusPt = style.boxCornerRadiusPt
        ) { topY, leftX, _, _ ->
            var yL = topY + pad
            yL += builder.drawTextInBox(leftHeader, leftX + pad, yL, innerW, 7.2f, builder.effectiveAccentColor, bold = true) + 3f
            yL += builder.drawTextInBox(billName, leftX + pad, yL, innerW, 9.0f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
            if (billLines.isNotBlank()) {
                yL += 2f
                builder.drawTextInBox(billLines, leftX + pad, yL, innerW, 7.5f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = false)
            }

            if (showShipTo) {
                val midX = leftX + colW
                if (!style.minimal) {
                    builder.addDrawCommand { canvas ->
                        canvas.drawLine(midX, topY, midX, topY + sectionH, builder.borderPaint)
                    }
                }
                var yR = topY + pad
                yR += builder.drawTextInBox(labels.shipTo, midX + pad, yR, innerW, 7.2f, builder.effectiveAccentColor, bold = true) + 3f
                yR += builder.drawTextInBox(shipName, midX + pad, yR, innerW, 9.0f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                if (shipLines.isNotBlank()) {
                    yR += 2f
                    builder.drawTextInBox(shipLines, midX + pad, yR, innerW, 7.5f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = false)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // SECTION 4: DYNAMIC ITEMS TABLE (respects hidePrices & column toggles)
    // -------------------------------------------------------------------------
    private enum class ItemColKey {
        SR, ITEM, HSN, QTY, UNIT, RATE, DISCOUNT, TAXABLE, GST_PCT, GST_AMT, AMOUNT
    }

    private fun drawItemsTableSection(
        builder: VanijyaPdfDocumentBuilder,
        lines: List<TxnLineEntity>,
        labels: PdfLabels,
        settings: PdfPrintSettings,
        style: TemplateStyle,
        isInterState: Boolean,
        isBillOfSupplyOrNonGst: Boolean,
        hidePrices: Boolean,
        keepWithTotalsHeightPt: Float
    ) {
        val activeSpecs = ArrayList<Pair<ItemColKey, PdfTableColumn>>()

        if (hidePrices) {
            // Delivery Challan without prices: Sr, Item & Description, optional HSN, Qty, optional Unit
            var extraItemW = 0f
            val includeHsn = settings.showHsnColumn && !isBillOfSupplyOrNonGst
            val includeUnit = settings.showUnitColumn
            if (!includeHsn) extraItemW += 16f
            if (!includeUnit) extraItemW += 12f

            activeSpecs.add(ItemColKey.SR to PdfTableColumn(labels.colSr, 8f, PdfCellAlign.CENTER))
            activeSpecs.add(ItemColKey.ITEM to PdfTableColumn(labels.colItem, 50f + extraItemW, PdfCellAlign.LEFT))
            if (includeHsn) activeSpecs.add(ItemColKey.HSN to PdfTableColumn(labels.colHsn, 16f, PdfCellAlign.CENTER))
            activeSpecs.add(ItemColKey.QTY to PdfTableColumn(labels.colQty, 14f, PdfCellAlign.RIGHT))
            if (includeUnit) activeSpecs.add(ItemColKey.UNIT to PdfTableColumn(labels.colUnit, 12f, PdfCellAlign.CENTER))
        } else {
            val isCompactA5 = style.template == PdfTemplate.COMPACT_A5
            val includeHsn = !isBillOfSupplyOrNonGst && settings.showHsnColumn && !isCompactA5
            val includeUnit = settings.showUnitColumn && !isCompactA5
            val includeDiscount = settings.showDiscountColumn && !isCompactA5
            val includeGstPct = !isBillOfSupplyOrNonGst
            val includeGstAmt = !isBillOfSupplyOrNonGst && settings.showGstAmountColumn && !isCompactA5

            var itemPct = 26f
            if (!includeHsn) itemPct += 8f
            if (!includeUnit) itemPct += 5f
            if (!includeDiscount) itemPct += 7f
            if (!includeGstPct) itemPct += 6f
            if (!includeGstAmt) itemPct += 8f

            val gstPctHeader = if (isInterState) labels.colIgstPct else labels.colGstPct
            val gstAmtHeader = if (isInterState) labels.colIgstAmt else labels.colGstAmt

            activeSpecs.add(ItemColKey.SR to PdfTableColumn(labels.colSr, 4f, PdfCellAlign.CENTER))
            activeSpecs.add(ItemColKey.ITEM to PdfTableColumn(labels.colItem, itemPct, PdfCellAlign.LEFT))
            if (includeHsn) activeSpecs.add(ItemColKey.HSN to PdfTableColumn(labels.colHsn, 8f, PdfCellAlign.CENTER))
            activeSpecs.add(ItemColKey.QTY to PdfTableColumn(labels.colQty, 6f, PdfCellAlign.RIGHT))
            if (includeUnit) activeSpecs.add(ItemColKey.UNIT to PdfTableColumn(labels.colUnit, 5f, PdfCellAlign.CENTER))
            activeSpecs.add(ItemColKey.RATE to PdfTableColumn(labels.colRate, 9f, PdfCellAlign.RIGHT))
            if (includeDiscount) activeSpecs.add(ItemColKey.DISCOUNT to PdfTableColumn(labels.colDiscount, 7f, PdfCellAlign.RIGHT))
            activeSpecs.add(ItemColKey.TAXABLE to PdfTableColumn(labels.colTaxable, 10f, PdfCellAlign.RIGHT))
            if (includeGstPct) activeSpecs.add(ItemColKey.GST_PCT to PdfTableColumn(gstPctHeader, 6f, PdfCellAlign.RIGHT))
            if (includeGstAmt) activeSpecs.add(ItemColKey.GST_AMT to PdfTableColumn(gstAmtHeader, 8f, PdfCellAlign.RIGHT))
            activeSpecs.add(ItemColKey.AMOUNT to PdfTableColumn(labels.colAmount, 11f, PdfCellAlign.RIGHT))
        }

        val columns = activeSpecs.map { it.second }
        val tableRows = lines.mapIndexed { idx, line ->
            val metaParts = buildList {
                if (settings.showSerialOrBatch) {
                    if (line.batchNumber.isNotBlank()) add("Batch: ${line.batchNumber}")
                    if (line.serialNumbersCsv.isNotBlank()) add("S/N: ${line.serialNumbersCsv}")
                }
                if (line.freeQty > 0L) add("Free Qty: ${line.freeQty}")
            }
            val subText = metaParts.joinToString(" | ")
            val discText = if (line.discountPaise > 0L) formatMoneyNoSymbol(line.discountPaise) else "-"
            val gstAmount = line.cgstPaise + line.sgstPaise + line.igstPaise + line.cessPaise
            val gstRateLabel = formatRateBps(line.taxRateBps)

            activeSpecs.map { (key, _) ->
                when (key) {
                    ItemColKey.SR -> PdfTableCell("${idx + 1}")
                    ItemColKey.ITEM -> PdfTableCell(line.itemName.ifBlank { "Item ${idx + 1}" }, subText = subText, bold = true)
                    ItemColKey.HSN -> PdfTableCell(line.hsnSacCode.ifBlank { "-" })
                    ItemColKey.QTY -> PdfTableCell("${line.qty}")
                    ItemColKey.UNIT -> PdfTableCell(line.unit.ifBlank { "PCS" })
                    ItemColKey.RATE -> PdfTableCell(formatMoneyNoSymbol(line.unitPricePaise))
                    ItemColKey.DISCOUNT -> PdfTableCell(discText)
                    ItemColKey.TAXABLE -> PdfTableCell(formatMoneyNoSymbol(line.taxablePaise))
                    ItemColKey.GST_PCT -> PdfTableCell(gstRateLabel)
                    ItemColKey.GST_AMT -> PdfTableCell(formatMoneyNoSymbol(gstAmount))
                    ItemColKey.AMOUNT -> PdfTableCell(formatMoneyNoSymbol(line.lineTotalPaise), bold = true)
                }
            }
        }

        builder.drawTable(
            columns = columns,
            rows = tableRows,
            headerBgColor = builder.effectiveAccentColor,
            headerTextColor = Color.WHITE,
            fontSizePt = if (style.compact) 6.9f else 7.3f,
            subFontSizePt = if (style.compact) 5.9f else 6.2f,
            headerFontSizePt = if (style.compact) 6.6f else 7.0f,
            cellPadH = if (style.compact) 2.2f else 3.0f,
            cellPadV = if (style.compact) 2.8f else 3.6f,
            zebraStripe = !style.minimal,
            keepLastRowWithNextBlockHeightPt = keepWithTotalsHeightPt,
            trackAsPrimaryItemsTable = true,
            minimalStyle = style.minimal,
            addGapAfter = true
        )
    }

    // -------------------------------------------------------------------------
    // SECTION 5: TOTALS AREA
    // -------------------------------------------------------------------------
    private data class TotalsRowItem(
        val label: String,
        val value: String,
        val valueColor: Int = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
        val bold: Boolean = false
    )

    private data class TotalsLayoutSpec(
        val leftW: Float,
        val rightW: Float,
        val totalQtyText: String,
        val amountInWords: String,
        val statusBadgeText: String?,
        val statusBadgeColor: Int,
        val showReverseCharge: Boolean,
        val showPaymentSummary: Boolean,
        val hidePrices: Boolean,
        val summaryRows: List<TotalsRowItem>,
        val grandTotalFormatted: String,
        val receivedFormatted: String,
        val balanceFormatted: String,
        val balanceColor: Int,
        val totalHeightPt: Float
    )

    private fun prepareTotalsSpec(
        builder: VanijyaPdfDocumentBuilder,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        labels: PdfLabels,
        style: TemplateStyle,
        isInterState: Boolean,
        isBillOfSupplyOrNonGst: Boolean,
        isQuotation: Boolean,
        isProforma: Boolean,
        hidePrices: Boolean
    ): TotalsLayoutSpec {
        val leftW = builder.contentWidth * 0.54f
        val rightW = builder.contentWidth - leftW
        val pad = if (style.compact) 5.5f else 7f

        val totalQty = lines.sumOf { it.qty }
        val totalFreeQty = lines.sumOf { it.freeQty }
        val totalQtyText = if (totalFreeQty > 0L) {
            "${labels.totalQty}: $totalQty (+ $totalFreeQty Free)"
        } else {
            "${labels.totalQty}: $totalQty"
        }

        // Delivery Challan with hidden prices renders a clean compact quantity summary bar only
        if (hidePrices) {
            val qtyH = builder.measureTextHeight(totalQtyText, builder.contentWidth - pad * 2f, 8.5f, true)
            return TotalsLayoutSpec(
                leftW = builder.contentWidth,
                rightW = 0f,
                totalQtyText = totalQtyText,
                amountInWords = "",
                statusBadgeText = null,
                statusBadgeColor = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                showReverseCharge = false,
                showPaymentSummary = false,
                hidePrices = true,
                summaryRows = emptyList(),
                grandTotalFormatted = "",
                receivedFormatted = "",
                balanceFormatted = "",
                balanceColor = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                totalHeightPt = qtyH + pad * 2f + 4f
            )
        }

        val amountInWords = txn.amountInWords.ifBlank {
            IndianNumberToWords.toCurrencyWords(Money(txn.grandTotalPaise))
        }

        val hidePaymentAndBalance = isQuotation || isProforma ||
            txn.docType == SalesDocTypes.SALE_ORDER ||
            txn.docType == SalesDocTypes.PURCHASE_ORDER ||
            txn.docType == SalesDocTypes.DELIVERY_CHALLAN

        val (badgeText, badgeColor) = when {
            txn.status.equals("Cancelled", ignoreCase = true) ->
                "CANCELLED" to VanijyaPdfConstants.COLOR_TEXT_SECONDARY
            hidePaymentAndBalance -> null to VanijyaPdfConstants.COLOR_TEXT_SECONDARY
            txn.balanceAmountPaise <= 0L && txn.grandTotalPaise > 0L ->
                "PAID" to VanijyaPdfConstants.COLOR_SUCCESS_GREEN
            txn.paidAmountPaise > 0L && txn.balanceAmountPaise > 0L ->
                "PARTIAL" to VanijyaPdfConstants.COLOR_AMBER_PARTIAL
            else ->
                "UNPAID" to VanijyaPdfConstants.COLOR_ALERT_RED
        }

        val distinctRatesBps = (taxLines.map { it.taxRateBps } + lines.map { it.taxRateBps })
            .filter { it > 0 }
            .distinct()
        val singleRateBps = if (distinctRatesBps.size == 1) distinctRatesBps.first() else null

        val grossSub = txn.grossSubtotalPaise.takeIf { it > 0L } ?: txn.taxableSubtotalPaise
        val totalDiscount = txn.lineDiscountTotalPaise + txn.invoiceDiscountPaise
        val otherCharges = txn.additionalChargesTotalPaise.takeIf { it != 0L } ?: charges.sumOf { it.amountPaise }

        val rows = buildList {
            add(TotalsRowItem(labels.subtotal, formatMoneyNoSymbol(grossSub)))
            if (totalDiscount > 0L) {
                add(TotalsRowItem(labels.discount, "- ${formatMoneyNoSymbol(totalDiscount)}", VanijyaPdfConstants.COLOR_SUCCESS_GREEN))
            }
            add(TotalsRowItem(labels.taxableAmount, formatMoneyNoSymbol(txn.taxableSubtotalPaise), bold = true))

            if (!isBillOfSupplyOrNonGst) {
                if (isInterState) {
                    val igstLbl = if (singleRateBps != null) "IGST (${formatRateBps(singleRateBps)})" else "IGST"
                    add(TotalsRowItem(igstLbl, formatMoneyNoSymbol(txn.igstTotalPaise)))
                } else {
                    val halfLabel = if (singleRateBps != null) " (${formatRateBps(singleRateBps / 2)})" else ""
                    add(TotalsRowItem("CGST$halfLabel", formatMoneyNoSymbol(txn.cgstTotalPaise)))
                    add(TotalsRowItem("SGST$halfLabel", formatMoneyNoSymbol(txn.sgstTotalPaise)))
                }
                if (txn.cessTotalPaise > 0L) {
                    add(TotalsRowItem("Cess", formatMoneyNoSymbol(txn.cessTotalPaise)))
                }
            }
            if (otherCharges != 0L) {
                add(TotalsRowItem(labels.otherCharges, formatMoneyNoSymbol(otherCharges)))
            }
            if (txn.tcsPaise > 0L) {
                add(TotalsRowItem("TCS", formatMoneyNoSymbol(txn.tcsPaise)))
            }
            if (txn.tdsPaise > 0L) {
                add(TotalsRowItem("TDS", "- ${formatMoneyNoSymbol(txn.tdsPaise)}"))
            }
            if (txn.roundOffPaise != 0L) {
                val sign = if (txn.roundOffPaise > 0L) "+" else "-"
                add(TotalsRowItem(labels.roundOff, "$sign ${formatMoneyNoSymbol(abs(txn.roundOffPaise))}"))
            }
        }

        val leftInnerW = (leftW - pad * 2f).coerceAtLeast(60f)
        val wordsBoxInnerW = (leftInnerW - 10f).coerceAtLeast(50f)
        val qtyH = builder.measureTextHeight(totalQtyText, leftInnerW, 8.0f, true)
        val wordsLblH = builder.measureTextHeight(labels.amountInWords, wordsBoxInnerW, 6.8f, true)
        val wordsValH = builder.measureTextHeight(amountInWords, wordsBoxInnerW, 7.6f, true)
        val wordsBoxH = wordsLblH + wordsValH + 12f
        val badgeRowH = if (badgeText != null || txn.isReverseCharge) 20f else 0f
        val leftTotalH = pad + qtyH + 6f + wordsBoxH + (if (badgeRowH > 0f) 8f + badgeRowH else 0f) + pad

        val rowStep = (13.2f * builder.fontScale).coerceAtLeast(11.5f)
        val grandBoxH = (22f * builder.fontScale).coerceAtLeast(18f)
        val paidBalH = if (hidePaymentAndBalance) 0f else (28f * builder.fontScale).coerceAtLeast(24f)
        val rightTotalH = pad + rows.size * rowStep + 4f + grandBoxH + (if (paidBalH > 0f) 5f + paidBalH else 0f) + pad

        val balanceColor = if (txn.balanceAmountPaise > 0L) {
            VanijyaPdfConstants.COLOR_ALERT_RED
        } else {
            VanijyaPdfConstants.COLOR_SUCCESS_GREEN
        }

        return TotalsLayoutSpec(
            leftW = leftW,
            rightW = rightW,
            totalQtyText = totalQtyText,
            amountInWords = amountInWords,
            statusBadgeText = badgeText,
            statusBadgeColor = badgeColor,
            showReverseCharge = txn.isReverseCharge,
            showPaymentSummary = !hidePaymentAndBalance,
            hidePrices = false,
            summaryRows = rows,
            grandTotalFormatted = Money(txn.grandTotalPaise).formatIndian(includeSymbol = true, decimals = 2),
            receivedFormatted = Money(txn.paidAmountPaise).formatIndian(includeSymbol = true, decimals = 2),
            balanceFormatted = Money(txn.balanceAmountPaise.coerceAtLeast(0L)).formatIndian(includeSymbol = true, decimals = 2),
            balanceColor = balanceColor,
            totalHeightPt = maxOf(leftTotalH, rightTotalH)
        )
    }

    private fun drawTotalsSection(
        builder: VanijyaPdfDocumentBuilder,
        spec: TotalsLayoutSpec,
        labels: PdfLabels,
        style: TemplateStyle
    ) {
        val pad = if (style.compact) 5.5f else 7f
        builder.ensureSpace(spec.totalHeightPt)
        builder.markTotalsBlockStart()

        if (spec.hidePrices) {
            builder.drawBorderedSection(
                heightPt = spec.totalHeightPt,
                drawBoxBorder = style.drawBoxBorder,
                drawBottomRuleOnly = style.drawBottomRuleOnly,
                cornerRadiusPt = style.boxCornerRadiusPt
            ) { topY, leftX, widthPt, _ ->
                builder.drawTextInBox(
                    text = "${spec.totalQtyText}   (Prices hidden on Delivery Challan)",
                    x = leftX + pad,
                    y = topY + pad,
                    width = widthPt - pad * 2f,
                    sizePt = 8.4f,
                    color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                    bold = true
                )
            }
            return
        }

        builder.drawBorderedSection(
            heightPt = spec.totalHeightPt,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = style.drawBottomRuleOnly,
            cornerRadiusPt = style.boxCornerRadiusPt
        ) { topY, leftX, _, heightPt ->
            val midX = leftX + spec.leftW
            if (!style.minimal) {
                builder.addDrawCommand { canvas ->
                    canvas.drawLine(midX, topY, midX, topY + heightPt, builder.borderPaint)
                }
            }

            // LEFT COLUMN: Total Qty + Amount in Words + optional Status Badge & RCM
            val leftInnerW = (spec.leftW - pad * 2f).coerceAtLeast(60f)
            var yL = topY + pad
            yL += builder.drawTextInBox(
                text = spec.totalQtyText,
                x = leftX + pad,
                y = yL,
                width = leftInnerW,
                sizePt = 8.0f,
                color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                bold = true
            ) + 6f

            val wordsInnerW = (leftInnerW - 10f).coerceAtLeast(50f)
            val wordsLblH = builder.measureTextHeight(labels.amountInWords, wordsInnerW, 6.8f, true)
            val wordsValH = builder.measureTextHeight(spec.amountInWords, wordsInnerW, 7.6f, true)
            val wordsBoxH = wordsLblH + wordsValH + 12f
            val wordsBoxTop = yL
            builder.addDrawCommand { canvas ->
                val r = RectF(leftX + pad, wordsBoxTop, leftX + pad + leftInnerW, wordsBoxTop + wordsBoxH)
                if (!builder.blackAndWhite && !style.minimal) {
                    val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = VanijyaPdfConstants.COLOR_ZEBRA_ROW
                        this.style = Paint.Style.FILL
                    }
                    canvas.drawRect(r, bg)
                }
                canvas.drawRect(r, builder.borderPaint)
            }
            val drawnLblH = builder.drawTextInBox(
                text = labels.amountInWords,
                x = leftX + pad + 5f,
                y = wordsBoxTop + 4f,
                width = wordsInnerW,
                sizePt = 6.8f,
                color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                bold = true
            )
            builder.drawTextInBox(
                text = spec.amountInWords,
                x = leftX + pad + 5f,
                y = wordsBoxTop + 4f + drawnLblH + 2f,
                width = wordsInnerW,
                sizePt = 7.6f,
                color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                bold = true
            )
            yL = wordsBoxTop + wordsBoxH + 8f

            spec.statusBadgeText?.let { badge ->
                builder.recordTextForAudit("Status: $badge")
                val badgeW = 64f
                val badgeH = 16f
                val badgeRect = RectF(leftX + pad, yL, leftX + pad + badgeW, yL + badgeH)
                val badgeStrokeColor = if (builder.blackAndWhite) Color.rgb(20, 20, 20) else spec.statusBadgeColor
                builder.addDrawCommand { canvas ->
                    if (!builder.blackAndWhite) {
                        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(
                                26,
                                Color.red(spec.statusBadgeColor),
                                Color.green(spec.statusBadgeColor),
                                Color.blue(spec.statusBadgeColor)
                            )
                            this.style = Paint.Style.FILL
                        }
                        canvas.drawRoundRect(badgeRect, 3f, 3f, fill)
                    }
                    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = badgeStrokeColor
                        this.style = Paint.Style.STROKE
                        strokeWidth = 0.9f
                    }
                    canvas.drawRoundRect(badgeRect, 3f, 3f, stroke)
                }
                builder.drawTextInBox(
                    text = badge,
                    x = badgeRect.left,
                    y = badgeRect.top + 3.5f,
                    width = badgeW,
                    sizePt = 7.2f,
                    color = badgeStrokeColor,
                    bold = true,
                    align = PdfCellAlign.CENTER
                )
            }

            if (spec.showReverseCharge) {
                val rcmOffset = if (spec.statusBadgeText != null) 72f else 0f
                builder.drawTextInBox(
                    text = labels.reverseChargeYes,
                    x = leftX + pad + rcmOffset,
                    y = yL + 3f,
                    width = (leftInnerW - rcmOffset).coerceAtLeast(40f),
                    sizePt = 7.4f,
                    color = VanijyaPdfConstants.COLOR_ALERT_RED,
                    bold = true
                )
            }

            // RIGHT COLUMN: Summary rows + GRAND TOTAL + optional Paid & Balance
            val rightInnerW = (spec.rightW - pad * 2f).coerceAtLeast(60f)
            val lblW = rightInnerW * 0.54f
            val valW = rightInnerW * 0.46f
            val rowStep = (13.2f * builder.fontScale).coerceAtLeast(11.5f)
            var yR = topY + pad

            spec.summaryRows.forEach { row ->
                builder.drawTextInBox(
                    text = row.label,
                    x = midX + pad,
                    y = yR,
                    width = lblW,
                    sizePt = 7.5f,
                    color = if (row.bold) VanijyaPdfConstants.COLOR_TEXT_PRIMARY else VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = row.bold
                )
                builder.drawTextInBox(
                    text = row.value,
                    x = midX + pad + lblW,
                    y = yR,
                    width = valW,
                    sizePt = 7.5f,
                    color = row.valueColor,
                    bold = row.bold,
                    align = PdfCellAlign.RIGHT
                )
                yR += rowStep
            }

            yR += 2f
            val grandBoxH = (22f * builder.fontScale).coerceAtLeast(18f)
            val grandTop = yR
            val useFilledGrandBox = !builder.blackAndWhite && !style.minimal
            builder.addDrawCommand { canvas ->
                val rect = RectF(midX + pad, grandTop, midX + pad + rightInnerW, grandTop + grandBoxH)
                if (useFilledGrandBox) {
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = builder.effectiveAccentColor
                        this.style = Paint.Style.FILL
                    }
                    canvas.drawRect(rect, fill)
                } else {
                    canvas.drawRect(rect, builder.strongBorderPaint)
                }
            }
            val grandTextColor = if (useFilledGrandBox) Color.WHITE else builder.effectiveAccentColor
            builder.drawTextInBox(
                text = labels.grandTotal,
                x = midX + pad + 5f,
                y = grandTop + (grandBoxH - 10f) / 2f,
                width = rightInnerW * 0.46f,
                sizePt = 8.4f,
                color = grandTextColor,
                bold = true
            )
            builder.drawTextInBox(
                text = spec.grandTotalFormatted,
                x = midX + pad + rightInnerW * 0.46f,
                y = grandTop + (grandBoxH - 11f) / 2f,
                width = rightInnerW * 0.54f - 5f,
                sizePt = 9.0f,
                color = grandTextColor,
                bold = true,
                align = PdfCellAlign.RIGHT
            )

            if (spec.showPaymentSummary) {
                yR = grandTop + grandBoxH + 5f
                builder.drawTextInBox(
                    text = labels.amountReceived,
                    x = midX + pad,
                    y = yR,
                    width = lblW,
                    sizePt = 7.5f,
                    color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = false
                )
                builder.drawTextInBox(
                    text = spec.receivedFormatted,
                    x = midX + pad + lblW,
                    y = yR,
                    width = valW,
                    sizePt = 7.5f,
                    color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                    bold = true,
                    align = PdfCellAlign.RIGHT
                )

                yR += (12.8f * builder.fontScale).coerceAtLeast(11f)
                builder.drawTextInBox(
                    text = labels.balanceDue,
                    x = midX + pad,
                    y = yR,
                    width = lblW,
                    sizePt = 7.7f,
                    color = spec.balanceColor,
                    bold = true
                )
                builder.drawTextInBox(
                    text = spec.balanceFormatted,
                    x = midX + pad + lblW,
                    y = yR,
                    width = valW,
                    sizePt = 7.7f,
                    color = spec.balanceColor,
                    bold = true,
                    align = PdfCellAlign.RIGHT
                )
            }
        }
    }

    // -------------------------------------------------------------------------
    // SECTION 6: HSN / SAC TAX SUMMARY
    // -------------------------------------------------------------------------
    private fun drawHsnSummarySection(
        builder: VanijyaPdfDocumentBuilder,
        taxLines: List<TxnTaxLineEntity>,
        isInterState: Boolean,
        style: TemplateStyle
    ) {
        val columns = if (isInterState) {
            listOf(
                PdfTableColumn("HSN / SAC", 18f, PdfCellAlign.LEFT),
                PdfTableColumn("Taxable Value", 26f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST Rate", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST Amount", 20f, PdfCellAlign.RIGHT),
                PdfTableColumn("Total Tax", 22f, PdfCellAlign.RIGHT)
            )
        } else {
            listOf(
                PdfTableColumn("HSN / SAC", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Taxable Value", 20f, PdfCellAlign.RIGHT),
                PdfTableColumn("CGST Rate", 10f, PdfCellAlign.RIGHT),
                PdfTableColumn("CGST Amount", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("SGST Rate", 10f, PdfCellAlign.RIGHT),
                PdfTableColumn("SGST Amount", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("Total Tax", 18f, PdfCellAlign.RIGHT)
            )
        }

        val rows = taxLines.map { tl ->
            val hsn = tl.hsnSacCode.ifBlank { "-" }
            if (isInterState) {
                listOf(
                    PdfTableCell(hsn),
                    PdfTableCell(formatMoneyNoSymbol(tl.taxablePaise)),
                    PdfTableCell(formatRateBps(tl.taxRateBps)),
                    PdfTableCell(formatMoneyNoSymbol(tl.igstPaise)),
                    PdfTableCell(formatMoneyNoSymbol(tl.totalTaxPaise), bold = true)
                )
            } else {
                val halfRate = formatRateBps(tl.taxRateBps / 2)
                listOf(
                    PdfTableCell(hsn),
                    PdfTableCell(formatMoneyNoSymbol(tl.taxablePaise)),
                    PdfTableCell(halfRate),
                    PdfTableCell(formatMoneyNoSymbol(tl.cgstPaise)),
                    PdfTableCell(halfRate),
                    PdfTableCell(formatMoneyNoSymbol(tl.sgstPaise)),
                    PdfTableCell(formatMoneyNoSymbol(tl.totalTaxPaise), bold = true)
                )
            }
        }

        val sumTaxable = taxLines.sumOf { it.taxablePaise }
        val sumCgst = taxLines.sumOf { it.cgstPaise }
        val sumSgst = taxLines.sumOf { it.sgstPaise }
        val sumIgst = taxLines.sumOf { it.igstPaise }
        val sumTotalTax = taxLines.sumOf { it.totalTaxPaise }

        val footerRow = if (isInterState) {
            listOf(
                PdfTableCell("Total", bold = true),
                PdfTableCell(formatMoneyNoSymbol(sumTaxable), bold = true),
                PdfTableCell(""),
                PdfTableCell(formatMoneyNoSymbol(sumIgst), bold = true),
                PdfTableCell(formatMoneyNoSymbol(sumTotalTax), bold = true)
            )
        } else {
            listOf(
                PdfTableCell("Total", bold = true),
                PdfTableCell(formatMoneyNoSymbol(sumTaxable), bold = true),
                PdfTableCell(""),
                PdfTableCell(formatMoneyNoSymbol(sumCgst), bold = true),
                PdfTableCell(""),
                PdfTableCell(formatMoneyNoSymbol(sumSgst), bold = true),
                PdfTableCell(formatMoneyNoSymbol(sumTotalTax), bold = true)
            )
        }

        builder.drawTable(
            columns = columns,
            rows = rows,
            headerBgColor = VanijyaPdfConstants.COLOR_SOFT_HEADER_BG,
            headerTextColor = builder.effectiveAccentColor,
            fontSizePt = if (style.compact) 6.7f else 7.1f,
            headerFontSizePt = if (style.compact) 6.6f else 7.0f,
            cellPadH = if (style.compact) 2.5f else 4f,
            cellPadV = 3f,
            zebraStripe = false,
            footerRow = footerRow,
            footerBgColor = VanijyaPdfConstants.COLOR_ZEBRA_ROW,
            minimalStyle = style.minimal,
            addGapAfter = true
        )
    }

    // -------------------------------------------------------------------------
    // SECTION 7: BANK & UPI QR + TERMS & NOTES
    // -------------------------------------------------------------------------
    private fun drawBankAndTermsSection(
        builder: VanijyaPdfDocumentBuilder,
        company: CompanyEntity?,
        firmName: String,
        txn: TxnEntity,
        cleanNotes: String,
        labels: PdfLabels,
        settings: PdfPrintSettings,
        style: TemplateStyle,
        isQuotation: Boolean,
        isChallan: Boolean,
        hidePrices: Boolean,
        keepTogetherNextHeightPt: Float = 0f
    ) {
        val pad = if (style.compact) 5.5f else 7f
        val showBankColumn = settings.showBankDetails && !isQuotation && !isChallan && !hidePrices
        val upiId = company?.upiId.orEmpty().trim()
        val hasQr = showBankColumn && settings.showUpiQr && upiId.isNotBlank()

        val termsHeader = if (isQuotation || style.template == PdfTemplate.QUOTATION_PROFORMA) {
            labels.termsOfOffer
        } else {
            labels.termsAndConditions
        }

        val termsBody = buildList {
            val t = txn.termsText.trim().ifBlank {
                settings.termsFor(txn.docType).trim().ifBlank {
                    "1. Goods once sold will not be taken back or exchanged.\n2. Subject to local jurisdiction."
                }
            }
            add(t)
            if (cleanNotes.isNotBlank()) add("Notes: $cleanNotes")
        }.joinToString("\n")

        if (!showBankColumn) {
            val fullInnerW = (builder.contentWidth - pad * 2f).coerceAtLeast(80f)
            val titleH = builder.measureTextHeight(termsHeader, fullInnerW, 7.2f, true)
            val bodyH = builder.measureTextHeight(termsBody, fullInnerW, 7.4f, false)
            val sectionH = titleH + 3f + bodyH + pad * 2f
            val combinedH = sectionH + if (keepTogetherNextHeightPt > 0f) builder.blockGapPt + keepTogetherNextHeightPt else 0f
            if (combinedH > builder.remainingHeight && combinedH <= (builder.maxContentY - builder.marginTop)) {
                builder.ensureSpace(combinedH)
            }
            builder.drawBorderedSection(
                heightPt = sectionH,
                drawBoxBorder = style.drawBoxBorder,
                drawBottomRuleOnly = style.drawBottomRuleOnly,
                cornerRadiusPt = style.boxCornerRadiusPt
            ) { topY, leftX, _, _ ->
                var y = topY + pad
                y += builder.drawTextInBox(termsHeader, leftX + pad, y, fullInnerW, 7.2f, builder.effectiveAccentColor, bold = true) + 3f
                builder.drawTextInBox(termsBody, leftX + pad, y, fullInnerW, 7.4f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = false)
            }
            return
        }

        val halfW = builder.contentWidth / 2f
        val qrSize = if (hasQr) (if (style.compact) 46f else 58f) else 0f
        val qrGap = if (hasQr) 6f else 0f
        val bankTextW = (halfW - pad * 2f - qrSize - qrGap).coerceAtLeast(50f)
        val termsTextW = (halfW - pad * 2f).coerceAtLeast(60f)

        val bankLines = buildList {
            if (!company?.bankName.isNullOrBlank()) add("Bank: ${company!!.bankName.trim()}")
            if (!company?.bankAccountNo.isNullOrBlank()) add("A/C No: ${company!!.bankAccountNo.trim()}")
            if (!company?.bankIfsc.isNullOrBlank()) add("IFSC: ${company!!.bankIfsc.trim()}")
            if (upiId.isNotBlank()) add("UPI ID: $upiId")
        }.ifEmpty { listOf("Payment via Cash / UPI / Bank Transfer") }.joinToString("\n")

        val titleH = builder.measureTextHeight(labels.bankDetails, bankTextW, 7.2f, true)
        val bankH = titleH + 3f + builder.measureTextHeight(bankLines, bankTextW, 7.3f, false)
        val leftH = maxOf(bankH, if (hasQr) qrSize + 12f else 0f)
        val rightH = titleH + 3f + builder.measureTextHeight(termsBody, termsTextW, 7.3f, false)
        val sectionH = maxOf(leftH, rightH, 50f) + pad * 2f

        val qrPayableAmount = if (txn.balanceAmountPaise > 0L) txn.balanceAmountPaise else txn.grandTotalPaise
        val qrUri = if (hasQr) {
            UpiQrCodeGenerator.buildUpiPaymentUri(
                upiId = upiId,
                businessName = firmName,
                amountRupees = "%.2f".format(Locale.US, qrPayableAmount / 100.0),
                docNumber = txn.docNumber
            )
        } else ""

        val combinedH = sectionH + if (keepTogetherNextHeightPt > 0f) builder.blockGapPt + keepTogetherNextHeightPt else 0f
        if (combinedH > builder.remainingHeight && combinedH <= (builder.maxContentY - builder.marginTop)) {
            builder.ensureSpace(combinedH)
        }

        builder.drawBorderedSection(
            heightPt = sectionH,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = style.drawBottomRuleOnly,
            cornerRadiusPt = style.boxCornerRadiusPt
        ) { topY, leftX, _, _ ->
            val midX = leftX + halfW
            if (!style.minimal) {
                builder.addDrawCommand { canvas ->
                    canvas.drawLine(midX, topY, midX, topY + sectionH, builder.borderPaint)
                }
            }

            var yL = topY + pad
            yL += builder.drawTextInBox(labels.bankDetails, leftX + pad, yL, bankTextW, 7.2f, builder.effectiveAccentColor, bold = true) + 3f
            builder.drawTextInBox(bankLines, leftX + pad, yL, bankTextW, 7.3f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = false)

            if (hasQr) {
                val qrLeft = midX - pad - qrSize
                val qrTop = topY + pad
                val qrRect = RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize)
                builder.addDrawCommand { canvas ->
                    UpiQrCodeGenerator.drawQrOnCanvas(canvas, qrUri, qrRect)
                    canvas.drawRect(qrRect, builder.borderPaint)
                }
                builder.drawTextInBox(
                    text = labels.scanToPayUpi,
                    x = qrLeft - 2f,
                    y = qrTop + qrSize + 2f,
                    width = qrSize + 4f,
                    sizePt = 5.6f,
                    color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = true,
                    align = PdfCellAlign.CENTER
                )
            }

            var yR = topY + pad
            yR += builder.drawTextInBox(termsHeader, midX + pad, yR, termsTextW, 7.2f, builder.effectiveAccentColor, bold = true) + 3f
            builder.drawTextInBox(termsBody, midX + pad, yR, termsTextW, 7.3f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = false)
        }
    }

    // -------------------------------------------------------------------------
    // SECTION 8: SIGNATURES (Shared Helper + Invoice Block)
    // -------------------------------------------------------------------------
    internal fun computeAuthorisedSignatoryBlockHeight(
        company: CompanyEntity?,
        compact: Boolean = false,
        showSignature: Boolean = true
    ): Float {
        if (!showSignature) return if (compact) 46f else 54f
        val hasName = !company?.signatoryName.isNullOrBlank()
        val hasDesig = !company?.signatoryDesignation.isNullOrBlank()
        val extraLinesH = (if (hasName) 9.5f else 0f) + (if (hasDesig) 8.5f else 0f)
        val baseH = if (compact) 58f else 66f
        return baseH + extraLinesH
    }

    private fun computeSignaturesSectionHeight(
        company: CompanyEntity?,
        style: TemplateStyle,
        isChallan: Boolean,
        showSignature: Boolean
    ): Float {
        val rightH = computeAuthorisedSignatoryBlockHeight(company, style.compact, showSignature)
        val minLeftH = if (isChallan) 74f else 58f
        return maxOf(rightH, minLeftH)
    }

    /**
     * Reusable authorised signatory drawer shared by Tax Invoices, Vouchers, Payment Receipts,
     * Payslips, and Report PDFs.
     * Draws:
     * - "For <BUSINESS NAME>" at top
     * - Transparent signature PNG scaled cleanly above the signature line (or clean empty space if missing)
     * - "Authorised Signatory" label + optional Signatory Name & Designation underneath.
     */
    internal fun drawAuthorisedSignatoryColumn(
        builder: VanijyaPdfDocumentBuilder,
        company: CompanyEntity?,
        firmName: String,
        signatureBitmap: Bitmap?,
        showSignature: Boolean,
        authorisedLabel: String,
        x: Float,
        topY: Float,
        width: Float,
        height: Float,
        compact: Boolean = false
    ) {
        val pad = if (compact) 4.5f else 6f
        val innerW = (width - pad * 2f).coerceAtLeast(48f)
        val sigName = company?.signatoryName?.trim().orEmpty()
        val sigDesig = company?.signatoryDesignation?.trim().orEmpty()
        val labelPt = if (compact) 6.9f else 7.3f
        val subPt = if (compact) 6.3f else 6.7f

        // Top: For <BUSINESS NAME>
        val forText = "For ${firmName.uppercase(Locale.ENGLISH)}"
        val forH = builder.drawTextInBox(
            text = forText,
            x = x + pad,
            y = topY + pad,
            width = innerW,
            sizePt = labelPt,
            color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
            bold = true,
            align = PdfCellAlign.CENTER
        )

        // Compute bottom caption stack heights (Authorised Signatory + optional name + designation)
        val authH = builder.measureTextHeight(authorisedLabel, innerW, labelPt, bold = true)
        val nameH = if (sigName.isNotBlank()) builder.measureTextHeight(sigName, innerW, subPt, bold = true) + 1.5f else 0f
        val desigH = if (sigDesig.isNotBlank()) builder.measureTextHeight(sigDesig, innerW, subPt, bold = false) + 1f else 0f
        val bottomCaptionTotal = authH + nameH + desigH + pad

        val sigLineY = (topY + height - bottomCaptionTotal - 3f).coerceAtLeast(topY + pad + forH + 14f)

        // Signature PNG sits right above the subtle signature line; clean empty space if bitmap is missing
        if (showSignature && signatureBitmap != null && !signatureBitmap.isRecycled) {
            val sigAreaTop = topY + pad + forH + 2.5f
            val sigAreaBottom = (sigLineY - 2f).coerceAtLeast(sigAreaTop + 12f)
            val sigBox = RectF(
                x + pad + 8f,
                sigAreaTop,
                x + width - pad - 8f,
                sigAreaBottom
            )
            if (sigBox.width() > 8f && sigBox.height() > 8f) {
                val dst = CompanyMediaProcessor.fitBitmapRect(
                    bitmapWidth = signatureBitmap.width,
                    bitmapHeight = signatureBitmap.height,
                    box = sigBox,
                    alignBottom = true
                )
                builder.addDrawCommand { canvas ->
                    canvas.drawBitmap(signatureBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                }
            }
        }

        // Subtle signature baseline
        builder.addDrawCommand { canvas ->
            canvas.drawLine(x + pad + 14f, sigLineY, x + width - pad - 14f, sigLineY, builder.borderPaint)
        }

        var captionY = sigLineY + 2.5f
        captionY += builder.drawTextInBox(
            text = authorisedLabel,
            x = x + pad,
            y = captionY,
            width = innerW,
            sizePt = labelPt,
            color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
            bold = true,
            align = PdfCellAlign.CENTER
        )
        if (sigName.isNotBlank()) {
            captionY += 1.5f
            captionY += builder.drawTextInBox(
                text = sigName,
                x = x + pad,
                y = captionY,
                width = innerW,
                sizePt = subPt,
                color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                bold = true,
                align = PdfCellAlign.CENTER
            )
        }
        if (sigDesig.isNotBlank()) {
            captionY += 1f
            builder.drawTextInBox(
                text = sigDesig,
                x = x + pad,
                y = captionY,
                width = innerW,
                sizePt = subPt,
                color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                bold = false,
                align = PdfCellAlign.CENTER
            )
        }
    }

    private fun drawSignaturesSection(
        builder: VanijyaPdfDocumentBuilder,
        company: CompanyEntity?,
        firmName: String,
        signatureBitmap: Bitmap?,
        showSignature: Boolean,
        labels: PdfLabels,
        style: TemplateStyle,
        isQuotation: Boolean,
        isProforma: Boolean,
        isChallan: Boolean,
        showAcceptedBy: Boolean
    ) {
        val pad = if (style.compact) 5.5f else 7f
        val halfW = builder.contentWidth / 2f
        val innerW = (halfW - pad * 2f).coerceAtLeast(60f)
        val sectionH = computeSignaturesSectionHeight(company, style, isChallan, showSignature)

        builder.drawBorderedSection(
            heightPt = sectionH,
            drawBoxBorder = style.drawBoxBorder,
            drawBottomRuleOnly = false,
            addGapAfter = false
        ) { topY, leftX, _, _ ->
            val midX = leftX + halfW
            if (!style.minimal) {
                builder.addDrawCommand { canvas ->
                    canvas.drawLine(midX, topY, midX, topY + sectionH, builder.borderPaint)
                }
            }

            // LEFT BOX
            if (isChallan) {
                // Delivery Challan: keep Received by, Name, Date, Sign box
                var yL = topY + pad
                yL += builder.drawTextInBox(labels.receivedBy, leftX + pad, yL, innerW, 7.4f, builder.effectiveAccentColor, bold = true) + 8f
                yL += builder.drawTextInBox("${labels.receiverName}: ____________________________", leftX + pad, yL, innerW, 7.2f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY) + 8f
                builder.drawTextInBox("${labels.receiverDate}: _______________   Sign: ___________", leftX + pad, yL, innerW, 7.2f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY)
            } else if ((isQuotation || isProforma || style.template == PdfTemplate.QUOTATION_PROFORMA) && showAcceptedBy) {
                builder.drawTextInBox(
                    text = labels.acceptedBy,
                    x = leftX + pad,
                    y = topY + pad,
                    width = innerW,
                    sizePt = 7.4f,
                    color = builder.effectiveAccentColor,
                    bold = true,
                    align = PdfCellAlign.CENTER
                )
                builder.addDrawCommand { canvas ->
                    val lineY = topY + sectionH - 18f
                    canvas.drawLine(leftX + pad + 16f, lineY, midX - pad - 16f, lineY, builder.borderPaint)
                }
                builder.drawTextInBox(
                    text = "${labels.receiverName} & ${labels.receiverDate}",
                    x = leftX + pad,
                    y = topY + sectionH - 15f,
                    width = innerW,
                    sizePt = 7.2f,
                    color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = false,
                    align = PdfCellAlign.CENTER
                )
            } else {
                builder.addDrawCommand { canvas ->
                    val lineY = topY + sectionH - 18f
                    canvas.drawLine(leftX + pad + 16f, lineY, midX - pad - 16f, lineY, builder.borderPaint)
                }
                builder.drawTextInBox(
                    text = labels.customerSignature,
                    x = leftX + pad,
                    y = topY + sectionH - 15f,
                    width = innerW,
                    sizePt = 7.4f,
                    color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = true,
                    align = PdfCellAlign.CENTER
                )
            }

            // RIGHT BOX: For <BUSINESS NAME>, optional transparent signature PNG, Authorised Signatory + Name/Designation
            drawAuthorisedSignatoryColumn(
                builder = builder,
                company = company,
                firmName = firmName,
                signatureBitmap = signatureBitmap,
                showSignature = showSignature,
                authorisedLabel = labels.authorisedSignatory,
                x = midX,
                topY = topY,
                width = halfW,
                height = sectionH,
                compact = style.compact
            )
        }
    }

    // -------------------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------------------
    internal fun formatMoneyNoSymbol(paise: Long): String =
        Money(paise).formatIndian(includeSymbol = false, decimals = 2)

    internal fun formatRateBps(rateBps: Int): String {
        val pct = rateBps / 100.0
        return if (rateBps % 100 == 0) "${rateBps / 100}%" else "${"%.2f".format(Locale.US, pct).trimEnd('0').trimEnd('.')}%"
    }

    internal fun formatDate(epochMs: Long): String =
        if (epochMs > 0L) dateFormatter.format(Date(epochMs)) else "-"

    internal fun formatState(stateName: String, stateCode: String): String {
        val name = stateName.trim()
        val code = stateCode.trim()
        return when {
            name.isNotBlank() && code.isNotBlank() -> "$name ($code)"
            name.isNotBlank() -> name
            code.isNotBlank() -> code
            else -> ""
        }
    }

    private fun derivePanFromGstin(gstin: String?): String {
        val clean = gstin.orEmpty().trim().uppercase(Locale.ENGLISH)
        return if (clean.length == 15) clean.substring(2, 12) else ""
    }

    internal fun extractNoteTag(notes: String, vararg keys: String): String {
        if (notes.isBlank()) return ""
        val lines = notes.lines()
        for (line in lines) {
            val trimmed = line.trim()
            for (k in keys) {
                if (trimmed.startsWith("$k:", ignoreCase = true)) {
                    return trimmed.substringAfter(":").trim()
                }
            }
        }
        return ""
    }

    internal fun stripTaggedNoteLines(notes: String): String {
        if (notes.isBlank()) return ""
        val reserved = listOf(
            "Vehicle:", "Vehicle No:", "Driver:", "Driver Name:", "PO:", "PO No:", "PO Number:",
            "Transport:", "Transporter:", "Original Invoice:", "Original Invoice No:", "Orig Inv:",
            "Reason:", "Return Reason:"
        )
        return notes.lines()
            .filterNot { ln -> reserved.any { tag -> ln.trim().startsWith(tag, ignoreCase = true) } }
            .joinToString("\n")
            .trim()
    }

    internal fun loadLocalBitmapSafe(context: Context, uriString: String, maxDimPx: Int): Bitmap? =
        CompanyMediaProcessor.loadCompanyBitmapSafe(context, uriString, maxDimPx)
}
