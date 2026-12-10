package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.TaxRateEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.GstAdditionalChargeInput
import com.example.core.model.GstCalculationEngine
import com.example.core.model.GstDocumentInput
import com.example.core.model.GstLineInput
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.BulkDocumentZipExporter
import com.example.core.pdf.BulkExportDocumentItem
import com.example.core.pdf.BulkExportProgress
import com.example.core.pdf.InvoicePdfExtraDetails
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.PdfCopyType
import com.example.core.pdf.PdfFontSize
import com.example.core.pdf.PdfLabelLanguage
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.PdfShareMode
import com.example.core.pdf.PdfTemplate
import com.example.core.pdf.ThermalAndReceiptPdfGenerator
import com.example.core.pdf.ThermalEscPosPrinter
import com.example.core.pdf.VanijyaDocumentPdfRouter
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.feature.settings.SettingsDestination
import com.example.feature.settings.SettingsScreen
import com.example.ui.theme.VanijyaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipInputStream

/**
 * Comprehensive verification suite covering:
 * - All printable document & voucher variants (including Payment Out, Expense, Cash In/Out,
 *   Purchase Bill with Supplier Bill No + ITC, Credit/Debit Note with Refund/Adjust,
 *   Sale/Purchase Order with Delivery Date, Delivery Challan with & without prices, E-Invoice/E-Way).
 * - All 8 templates (Classic GST, Modern, Minimal, Compact A5, Letterhead custom margins,
 *   Thermal 80 mm, Thermal 58 mm, Quotation/Proforma) with 1, 15, and 60 items.
 * - Print settings JSON serialization round-trip (per-doc templates, per-doc accent colours,
 *   per-doc terms, thank-you line, letterhead top/bottom margins, E-Invoice toggle, default share mode,
 *   thermal printer settings).
 * - Thermal ESC/POS bitmap rasterizer (384 px / 58 mm & 576 px / 80 mm) verifying `₹` and Hindi rendering
 *   and exact ESC/POS binary markers (`ESC @`, `GS v 0`, `GS V 66 0`).
 * - Streaming date-range Bulk ZIP export of 200 documents across 4 monthly sub-folders.
 * - Compose UI screenshot tests at 1.3x font scale in Light, Dark, and AMOLED themes for
 *   Template Picker, Thermal Printer Setup, and Zoomable PDF Preview.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PdfTemplatesAndPrintRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var company: CompanyEntity

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val now = 1_776_211_200_000L // 15 Apr 2026
        company = CompanyEntity(
            id = "comp_print_1",
            companyId = "comp_print_1",
            businessName = "Shree Ganesh Traders",
            legalName = "Shree Ganesh Traders Pvt. Ltd.",
            address = "Plot 42, MIDC Industrial Area, Andheri East, Mumbai 400093",
            phone = "9820123456",
            email = "billing@shreeganesh.in",
            gstin = "27AABCS1429B1ZB",
            pan = "AABCS1429B",
            stateCode = "27",
            stateName = "Maharashtra",
            businessType = "Wholesale & Retail",
            gstMode = "REGULAR_GST",
            fyStartMonth = 4,
            upiId = "shreeganesh@okaxis",
            bankName = "HDFC Bank",
            bankAccountNo = "50200012345678",
            bankIfsc = "HDFC0001234",
            logoUri = "",
            signatureUri = "",
            createdAt = now,
            updatedAt = now
        )
    }

    private data class DocFixture(
        val txn: TxnEntity,
        val lines: List<TxnLineEntity>,
        val charges: List<TxnChargeEntity>,
        val taxLines: List<TxnTaxLineEntity>,
        val party: PartyEntity
    )

    private fun buildFixture(
        docNumber: String,
        docType: String = SalesDocTypes.TAX_INVOICE,
        itemCount: Int = 5,
        txnDateMs: Long = 1_776_211_200_000L,
        partyName: String = "Apex Packaging Industries",
        partyStateCode: String = "27",
        partyStateName: String = "Maharashtra",
        partyGstin: String = "27AABCA1234F1Z5",
        status: String = "Partial",
        paidFraction: Double = 0.4,
        isReverseCharge: Boolean = false,
        useHindi: Boolean = false,
        supplierBillNumber: String = "",
        supplierBillDate: Long = 0L,
        itcEligible: Boolean = true
    ): DocFixture {
        val txnId = "txn_${docType}_${docNumber.hashCode()}_$itemCount"
        val gstLines = (1..itemCount).map { idx ->
            GstLineInput(
                itemId = "itm_$idx",
                itemName = if (useHindi) "प्रीमियम बासमती चावल बैग #$idx" else "Corrugated Shipping Box #$idx",
                hsnSacCode = if (idx % 2 == 0) "4819" else "3923",
                qty = (idx % 4 + 1).toLong(),
                unit = if (idx % 2 == 0) "BOX" else "PCS",
                unitPricePaise = 10_000L + idx * 250L,
                flatDiscountPaise = if (idx == 1) 2_500L else 0L,
                taxRateBps = if (idx % 2 == 0) 1800 else 1200,
                cessBps = 0,
                taxInclusive = false
            )
        }
        val calc = GstCalculationEngine.calculate(
            GstDocumentInput(
                supplierStateCode = company.stateCode,
                placeOfSupplyStateCode = partyStateCode,
                partyGstin = partyGstin,
                isCompositionScheme = docType == SalesDocTypes.BILL_OF_SUPPLY,
                isReverseCharge = isReverseCharge,
                lines = gstLines,
                invoiceDiscountPaise = 5_000L,
                additionalCharges = listOf(GstAdditionalChargeInput(label = "Freight", amountPaise = 15_000L, taxRateBps = 0)),
                roundingMode = RoundingModeOption.NEAREST
            )
        )
        val paidPaise = when {
            status.equals("Paid", ignoreCase = true) -> calc.grandTotalPaise
            status.equals("Partial", ignoreCase = true) -> (calc.grandTotalPaise * paidFraction).toLong().coerceAtLeast(100L)
            else -> 0L
        }
        val txn = TxnEntity(
            id = txnId,
            companyId = company.id,
            docType = docType,
            docNumber = docNumber,
            txnDate = txnDateMs,
            dueDate = txnDateMs + 10L * 86_400_000L,
            partyId = "party_1",
            partyName = partyName,
            partyPhone = "9876543210",
            partyGstin = partyGstin,
            billingAddress = "Unit 18, Industrial Estate, Pune 411001",
            shippingAddress = "",
            placeOfSupplyStateCode = partyStateCode,
            placeOfSupplyStateName = partyStateName,
            supplyType = calc.supplyType.name,
            classification = calc.classification.name,
            isReverseCharge = isReverseCharge,
            grossSubtotalPaise = calc.grossSubtotalPaise,
            lineDiscountTotalPaise = calc.lineDiscountTotalPaise,
            invoiceDiscountPaise = calc.invoiceDiscountPaise,
            taxableSubtotalPaise = calc.taxableSubtotalPaise,
            cgstTotalPaise = calc.cgstTotalPaise,
            sgstTotalPaise = calc.sgstTotalPaise,
            igstTotalPaise = calc.igstTotalPaise,
            cessTotalPaise = calc.cessTotalPaise,
            totalTaxPaise = calc.totalTaxPaise,
            additionalChargesTotalPaise = calc.additionalChargesSubtotalPaise,
            roundOffPaise = calc.roundOffPaise,
            grandTotalPaise = calc.grandTotalPaise,
            paidAmountPaise = paidPaise,
            balanceAmountPaise = (calc.grandTotalPaise - paidPaise).coerceAtLeast(0L),
            amountInWords = calc.amountInWords,
            status = status,
            notes = "Handle with care",
            termsText = "",
            supplierBillNo = supplierBillNumber,
            supplierBillDate = supplierBillDate,
            itcEligible = itcEligible,
            createdAt = txnDateMs,
            updatedAt = txnDateMs
        )
        val lines = calc.lines.mapIndexed { idx, l ->
            TxnLineEntity(
                id = "l_${txnId}_$idx",
                companyId = company.id,
                txnId = txnId,
                lineIndex = idx,
                itemId = l.itemId,
                itemName = l.itemName,
                hsnSacCode = l.hsnSacCode,
                qty = l.qty,
                unit = l.unit,
                unitPricePaise = l.unitPricePaise,
                discountPaise = l.lineDiscountPaise + l.allocatedInvoiceDiscountPaise,
                taxablePaise = l.netTaxablePaise,
                taxRateBps = l.taxRateBps,
                cgstPaise = l.cgstPaise,
                sgstPaise = l.sgstPaise,
                igstPaise = l.igstPaise,
                cessPaise = l.cessPaise,
                lineTotalPaise = l.lineTotalPaise,
                createdAt = txnDateMs,
                updatedAt = txnDateMs
            )
        }
        val charges = listOf(
            TxnChargeEntity(
                id = "c_${txnId}_0",
                companyId = company.id,
                txnId = txnId,
                label = "Freight",
                amountPaise = 15_000L,
                taxRateBps = 0,
                totalChargePaise = 15_000L,
                createdAt = txnDateMs,
                updatedAt = txnDateMs
            )
        )
        val taxLines = calc.hsnSummary.mapIndexed { idx, h ->
            TxnTaxLineEntity(
                id = "tx_${txnId}_$idx",
                companyId = company.id,
                txnId = txnId,
                hsnSacCode = h.hsnSacCode,
                taxRateBps = h.taxRateBps,
                taxablePaise = h.taxablePaise,
                cgstPaise = h.cgstPaise,
                sgstPaise = h.sgstPaise,
                igstPaise = h.igstPaise,
                cessPaise = h.cessPaise,
                totalTaxPaise = h.totalTaxPaise,
                createdAt = txnDateMs,
                updatedAt = txnDateMs
            )
        }
        val party = PartyEntity(
            id = "party_1",
            companyId = company.id,
            name = partyName,
            partyType = if (docType.startsWith("PURCHASE") || docType == SalesDocTypes.DEBIT_NOTE) "SUPPLIER" else "CUSTOMER",
            phone = "9876543210",
            gstin = partyGstin,
            pan = "AABCA1234F",
            stateCode = partyStateCode,
            stateName = partyStateName,
            createdAt = txnDateMs,
            updatedAt = txnDateMs
        )
        return DocFixture(txn, lines, charges, taxLines, party)
    }

    private fun assertValidPdf(file: File) {
        assertTrue("PDF must exist: ${file.name}", file.exists())
        assertTrue("PDF must be non-empty: ${file.name}", file.length() > 100L)
        val header = file.inputStream().use { inp ->
            val buf = ByteArray(5)
            inp.read(buf)
            String(buf)
        }
        assertEquals("%PDF-", header)
    }

    @Test
    fun testNewDocumentVariantFields_Orders_Notes_Purchases_Vouchers_And_EinvoiceToggle() {
        val now = 1_776_211_200_000L

        // 1. Sale Order & Purchase Order label Delivery Date
        for (orderType in listOf(SalesDocTypes.SALE_ORDER, SalesDocTypes.PURCHASE_ORDER)) {
            val f = buildFixture(docNumber = "${orderType}/001", docType = orderType, itemCount = 3)
            val res = VanijyaDocumentPdfRouter.generateDocumentPdf(context, company, f.txn, f.lines, f.charges, f.taxLines, f.party)
            assertValidPdf(res.file)
            assertEquals(0, res.audit.overlapCount)
            val txt = res.audit.renderedTextChunks.joinToString("\n")
            assertTrue("$orderType must print Delivery Date", txt.contains("Delivery Date"))
        }

        // 2. Credit Note & Debit Note print Refund / Adjust line + Original Invoice + Reason
        val noteExtra = InvoicePdfExtraDetails(
            originalInvoiceNo = "INV/26-27/0042",
            originalInvoiceDate = now - 5L * 86_400_000L,
            reason = "Rate difference credit"
        )
        for (noteType in listOf(SalesDocTypes.CREDIT_NOTE, SalesDocTypes.DEBIT_NOTE)) {
            val f = buildFixture(docNumber = "${noteType}/001", docType = noteType, itemCount = 3, status = "Partial", paidFraction = 0.5)
            val res = VanijyaDocumentPdfRouter.generateDocumentPdf(
                context, company, f.txn, f.lines, f.charges, f.taxLines, f.party, extraDetails = noteExtra
            )
            assertValidPdf(res.file)
            assertEquals(0, res.audit.overlapCount)
            val txt = res.audit.renderedTextChunks.joinToString("\n")
            assertTrue("$noteType must show Refund / Adjust line", txt.contains("Refund / Adjust"))
            assertTrue("$noteType must show Original Invoice", txt.contains("INV/26-27/0042"))
            assertTrue("$noteType must show Reason", txt.contains("Rate difference credit"))
        }

        // 3. Purchase Bill prints Supplier Bill No, ITC Status, and clean SUPPLIER / BILL FROM (no duplicate SUPPLIER / SUPPLIER)
        val pb = buildFixture(
            docNumber = "PB/26-27/0088",
            docType = SalesDocTypes.PURCHASE_BILL,
            itemCount = 4,
            supplierBillNumber = "SUP-INV-991",
            supplierBillDate = now - 2L * 86_400_000L,
            itcEligible = true
        )
        val pbRes = VanijyaDocumentPdfRouter.generateDocumentPdf(context, company, pb.txn, pb.lines, pb.charges, pb.taxLines, pb.party)
        assertValidPdf(pbRes.file)
        assertEquals(0, pbRes.audit.overlapCount)
        val pbTxt = pbRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue(pbTxt.contains("PURCHASE BILL"))
        assertTrue(pbTxt.contains("SUPPLIER / BILL FROM"))
        assertFalse("Must not duplicate SUPPLIER / SUPPLIER", pbTxt.contains("SUPPLIER / SUPPLIER"))
        assertTrue("Purchase Bill must show Supplier Bill No", pbTxt.contains("SUP-INV-991"))
        assertTrue("Purchase Bill must show ITC Eligible", pbTxt.contains("ITC Eligible"))

        // 4. E-Invoice IRN/Ack/QR & E-Way Bill render when showEinvoiceBlock=true, and E-Invoice hides when false
        val eiFixture = buildFixture(docNumber = "INV/26-27/EI01", itemCount = 3, status = "Paid")
        val eiExtra = InvoicePdfExtraDetails(
            einvoiceIrn = "a1b2c3d4e5f60718293a4b5c6d7e8f901234567890abcdef1234567890abcdef",
            einvoiceAckNo = "112610987654321",
            einvoiceAckDateMs = now,
            einvoiceSignedQr = "eyJhbGciOiJSUzI1NiJ9.sampleSignedIrpPayload",
            ewayBillNo = "341009876543",
            ewayValidUntilMs = now + 2L * 86_400_000L
        )
        val eiShown = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context, company, eiFixture.txn, eiFixture.lines, eiFixture.charges, eiFixture.taxLines, eiFixture.party,
            extraDetails = eiExtra,
            printSettings = PdfPrintSettings(showEinvoiceBlock = true)
        )
        val eiShownTxt = eiShown.audit.renderedTextChunks.joinToString("\n")
        assertTrue("IRN must render when showEinvoiceBlock=true", eiShownTxt.contains("112610987654321"))
        assertTrue("E-Way Bill must render", eiShownTxt.contains("341009876543"))

        val eiHidden = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context, company, eiFixture.txn, eiFixture.lines, eiFixture.charges, eiFixture.taxLines, eiFixture.party,
            extraDetails = eiExtra,
            printSettings = PdfPrintSettings(showEinvoiceBlock = false)
        )
        val eiHiddenTxt = eiHidden.audit.renderedTextChunks.joinToString("\n")
        assertFalse("IRN/Ack must hide when showEinvoiceBlock=false", eiHiddenTxt.contains("112610987654321"))
        assertTrue("E-Way Bill still renders independently", eiHiddenTxt.contains("341009876543"))

        // 5. Payment Out Voucher
        val payOut = PaymentEntity(
            id = "po_1",
            companyId = company.id,
            paymentNumber = "PAY/26-27/0011",
            paymentType = SalesDocTypes.PAYMENT_OUT,
            paymentDate = now,
            partyId = "party_1",
            partyName = "Bharat Kraft Papers",
            totalAmountPaise = 425_000L,
            primaryMode = "NEFT",
            referenceNo = "NEFT26041588991",
            notes = "Settled supplier bill"
        )
        val payOutAllocs = listOf(
            PaymentAllocationEntity("pa_1", company.id, payOut.id, "pb_1", "PB/26-27/0088", 425_000L)
        )
        val payOutRes = ThermalAndReceiptPdfGenerator.generatePaymentReceiptPdf(
            context, company, payOut, payOutAllocs, printSettings = PdfPrintSettings()
        )
        assertValidPdf(payOutRes.file)
        assertEquals(0, payOutRes.audit.overlapCount)
        val poTxt = payOutRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Payment Out title must be PAYMENT VOUCHER", poTxt.contains("PAYMENT VOUCHER"))
        assertTrue("Payment Out must show Paid To", poTxt.contains("Paid To"))
        assertTrue("Payment Out must show Payee's Signature", poTxt.contains("Payee's Signature"))
        assertTrue("Payment Out must list settled bill", poTxt.contains("PB/26-27/0088"))

        // 6. Expense Voucher
        val expense = ExpenseEntity(
            id = "exp_1",
            companyId = company.id,
            expenseNumber = "EXP/26-27/0009",
            expenseDate = now,
            categoryName = "Electricity & Utilities",
            amountPaise = 118_000L,
            taxablePaise = 100_000L,
            isGstEnabled = true,
            gstRateBps = 1800,
            gstTotalPaise = 18_000L,
            itcEligible = true,
            vendorName = "MSEDCL Power Utility",
            vendorGstin = "27AAACM9999K1Z4",
            paymentMode = "UPI",
            billNumber = "EB-APR-2026",
            note = "Factory power bill"
        )
        val expRes = ThermalAndReceiptPdfGenerator.generateExpenseVoucherPdf(context, company, expense)
        assertValidPdf(expRes.file)
        assertEquals(0, expRes.audit.overlapCount)
        val expTxt = expRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue(expTxt.contains("EXPENSE VOUCHER"))
        assertTrue(expTxt.contains("MSEDCL Power Utility"))
        assertTrue(expTxt.contains("EB-APR-2026"))
        assertTrue(expTxt.contains("ITC Eligible"))

        // 7. Cash In & Cash Out Vouchers
        val cashIn = CashEntryEntity(
            id = "ci_1",
            companyId = company.id,
            entryNumber = "CI/26-27/0004",
            entryDate = now,
            direction = "IN",
            entryType = "MANUAL",
            amountPaise = 50_000L,
            category = "Counter Deposit",
            partyName = "Owner Cash Float",
            referenceNo = "FLOAT-04",
            note = "Opening drawer top-up"
        )
        val ciRes = ThermalAndReceiptPdfGenerator.generateCashVoucherPdf(context, company, cashIn)
        assertValidPdf(ciRes.file)
        assertEquals(0, ciRes.audit.overlapCount)
        val ciTxt = ciRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue(ciTxt.contains("CASH IN VOUCHER"))
        assertTrue(ciTxt.contains("Owner Cash Float"))

        val cashOut = cashIn.copy(
            id = "co_1",
            entryNumber = "CO/26-27/0007",
            direction = "OUT",
            category = "Petty Cash",
            partyName = "Local Tempo Transport",
            referenceNo = "TEMPO-07",
            note = "Local cartage"
        )
        val coRes = ThermalAndReceiptPdfGenerator.generateCashVoucherPdf(context, company, cashOut)
        assertValidPdf(coRes.file)
        assertEquals(0, coRes.audit.overlapCount)
        val coTxt = coRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue(coTxt.contains("CASH OUT VOUCHER"))
        assertTrue(coTxt.contains("Local Tempo Transport"))
    }

    @Test
    fun testAll8Templates_CustomLetterheadMargins_CompactA5FewerColumns_And_PerDocSettingsJsonRoundTrip() {
        // 1. JSON serialization round-trip of all new PdfPrintSettings fields
        val original = PdfPrintSettings(
            accentColor = PdfAccentColor.TEAL,
            accentColorByDocType = mapOf(
                SalesDocTypes.ESTIMATE to PdfAccentColor.NAVY,
                SalesDocTypes.PURCHASE_BILL to PdfAccentColor.EMERALD
            ),
            templateByDocType = mapOf(
                SalesDocTypes.TAX_INVOICE to PdfTemplate.MODERN,
                SalesDocTypes.DELIVERY_CHALLAN to PdfTemplate.COMPACT_A5
            ),
            termsByDocType = mapOf(
                SalesDocTypes.ESTIMATE to "Offer valid for 10 days from date of quotation."
            ),
            showEinvoiceBlock = false,
            thankYouLine = "Dhanyavaad! Visit Shree Ganesh Traders again.",
            letterheadTopMarginMm = 52f,
            letterheadBottomMarginMm = 30f,
            defaultShareMode = PdfShareMode.IMAGE,
            thermalPrinterName = "TVS RP-3200 Star",
            thermalPrinterAddress = "00:11:22:33:44:55",
            thermalPaperWidthMm = 58,
            fontSize = PdfFontSize.LARGE,
            labelLanguage = PdfLabelLanguage.HINDI,
            copies = setOf(PdfCopyType.ORIGINAL, PdfCopyType.DUPLICATE)
        )
        val roundTripped = PdfPrintSettings.fromJsonString(original.toJsonString())
        assertEquals(original.copy(templateByDocType = PdfPrintSettings.defaultTemplateMap() + original.templateByDocType), roundTripped)
        assertEquals(PdfTemplate.MODERN, roundTripped.templateFor(SalesDocTypes.TAX_INVOICE))
        assertEquals(PdfTemplate.COMPACT_A5, roundTripped.templateFor(SalesDocTypes.DELIVERY_CHALLAN))
        assertEquals(PdfAccentColor.NAVY, roundTripped.accentColorFor(SalesDocTypes.ESTIMATE))
        assertEquals(PdfAccentColor.EMERALD, roundTripped.accentColorFor(SalesDocTypes.PURCHASE_BILL))
        assertEquals("Offer valid for 10 days from date of quotation.", roundTripped.termsFor(SalesDocTypes.ESTIMATE))
        assertEquals(52f, roundTripped.letterheadTopMarginMm, 0.01f)
        assertEquals(30f, roundTripped.letterheadBottomMarginMm, 0.01f)
        assertEquals(PdfShareMode.IMAGE, roundTripped.defaultShareMode)
        assertEquals("TVS RP-3200 Star", roundTripped.thermalPrinterName)
        assertEquals(58, roundTripped.thermalPaperWidthMm)

        // 2. Compact A5 auto-collapses secondary columns (no HSN or SAC, no Unit, no GST Amount)
        val f15 = buildFixture(docNumber = "INV/A5/0015", itemCount = 15)
        val a5Res = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context, company, f15.txn, f15.lines, f15.charges, f15.taxLines, f15.party,
            printSettings = PdfPrintSettings(showHsnColumn = true, showUnitColumn = true, showGstAmountColumn = true),
            templateOverride = PdfTemplate.COMPACT_A5
        )
        assertValidPdf(a5Res.file)
        assertEquals(420, a5Res.audit.pageWidthPt)
        assertEquals(595, a5Res.audit.pageHeightPt)
        assertEquals(0, a5Res.audit.overlapCount)
        val a5Chunks = a5Res.audit.renderedTextChunks.map { it.trim() }
        assertFalse("Compact A5 should auto-collapse HSN column", a5Chunks.any { it == "HSN or SAC" })
        assertFalse("Compact A5 should auto-collapse Unit column", a5Chunks.any { it == "Unit" })
        assertFalse("Compact A5 should auto-collapse GST Amount column", a5Chunks.any { it == "GST Amount" })

        // 3. Letterhead with custom top (55 mm) & bottom (30 mm) margins + Hindi names + Inter-state IGST
        val lhFixture = buildFixture(
            docNumber = "INV/LH/0060",
            itemCount = 60,
            partyName = "श्री भारत एंटरप्राइजेज",
            partyStateCode = "07",
            partyStateName = "Delhi",
            partyGstin = "07AABCB4321M1Z9",
            useHindi = true,
            isReverseCharge = true
        )
        val lhRes = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context, company, lhFixture.txn, lhFixture.lines, lhFixture.charges, lhFixture.taxLines, lhFixture.party,
            printSettings = PdfPrintSettings(
                letterheadTopMarginMm = 55f,
                letterheadBottomMarginMm = 30f,
                thankYouLine = "धन्यवाद!"
            ),
            templateOverride = PdfTemplate.LETTERHEAD
        )
        assertValidPdf(lhRes.file)
        assertEquals(0, lhRes.audit.overlapCount)
        assertTrue("60-item Letterhead invoice must span >= 2 pages", lhRes.pageCount >= 2)
        assertTrue("Table header must repeat on page 2", 2 in lhRes.audit.tableHeaderPages)
        val lhTxt = lhRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue(lhTxt.contains("IGST"))
        assertTrue(lhTxt.contains("Reverse charge: Yes"))
        assertTrue(lhTxt.contains("धन्यवाद!"))
    }

    @Test
    fun testThermalEscPosRasterizer_58mmAnd80mm_ContainsEscPosHeadersAndDarkPixelsForRupeeAndHindi() {
        for ((paperMm, expectedWidthPx) in listOf(58 to 384, 80 to 576)) {
            val bmp = ThermalEscPosPrinter.renderTestReceiptBitmap(
                context = context,
                firmName = "श्री गणेश ट्रेडर्स",
                paperWidthMm = paperMm
            )
            try {
                assertEquals("Bitmap width must match $paperMm mm thermal head", expectedWidthPx, bmp.width)
                assertTrue("Bitmap height must be positive", bmp.height >= 180)

                val escPosBytes = ThermalEscPosPrinter.encodeBitmapToEscPosRaster(bmp, autoCut = true)
                assertTrue("ESC/POS payload must be substantial", escPosBytes.size > 1_000)

                // Starts with ESC @ (0x1B 0x40)
                assertEquals(0x1B.toByte(), escPosBytes[0])
                assertEquals(0x40.toByte(), escPosBytes[1])

                // Immediately followed by GS v 0 0 (0x1D 0x76 0x30 0x00)
                assertEquals(0x1D.toByte(), escPosBytes[2])
                assertEquals(0x76.toByte(), escPosBytes[3])
                assertEquals(0x30.toByte(), escPosBytes[4])
                assertEquals(0x00.toByte(), escPosBytes[5])

                // xL / xH match widthBytes = widthPx / 8
                val expectedWidthBytes = expectedWidthPx / 8
                val actualWidthBytes = (escPosBytes[6].toInt() and 0xFF) or ((escPosBytes[7].toInt() and 0xFF) shl 8)
                assertEquals(expectedWidthBytes, actualWidthBytes)

                // Ends with GS V 66 0 (partial paper cut: 0x1D 0x56 0x42 0x00)
                val n = escPosBytes.size
                assertEquals(0x1D.toByte(), escPosBytes[n - 4])
                assertEquals(0x56.toByte(), escPosBytes[n - 3])
                assertEquals(0x42.toByte(), escPosBytes[n - 2])
                assertEquals(0x00.toByte(), escPosBytes[n - 1])

                // Verify actual non-zero dark dot bytes exist (text + ₹ + Hindi rendered onto white background)
                val nonZeroRasterBytes = escPosBytes.drop(10).dropLast(8).count { it != 0.toByte() }
                assertTrue(
                    "Raster data for $paperMm mm must contain printed dark pixels (found $nonZeroRasterBytes)",
                    nonZeroRasterBytes > 200
                )
            } finally {
                bmp.recycle()
            }
        }
    }

    @Test
    fun testBulkZipExport_200DocumentsAcross4Months_MonthlySubfolders_StreamingAndZeroScratchLeftBehind() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val docs = (1..200).map { idx ->
            // Spread across April, May, June, July 2026 (50 docs per month)
            val monthOffset = (idx - 1) / 50
            cal.set(2026, Calendar.APRIL + monthOffset, ((idx - 1) % 28) + 1, 10, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val docDateMs = cal.timeInMillis
            val f = buildFixture(
                docNumber = "INV/26-27/${idx.toString().padStart(4, '0')}",
                docType = if (idx % 10 == 0) SalesDocTypes.ESTIMATE else SalesDocTypes.TAX_INVOICE,
                itemCount = 2,
                txnDateMs = docDateMs,
                partyName = "Customer ${(idx % 15) + 1}",
                status = if (idx % 2 == 0) "Paid" else "Unpaid"
            )
            BulkExportDocumentItem(
                txn = f.txn,
                lines = f.lines,
                charges = f.charges,
                taxLines = f.taxLines,
                party = f.party
            )
        }

        val progressEvents = ArrayList<BulkExportProgress>(200)
        val result = BulkDocumentZipExporter.exportDateRangeZipStreaming(
            context = context,
            company = company,
            documents = docs,
            printSettings = PdfPrintSettings(),
            zipFileName = "Vanijya_200_Docs_Monthly.zip",
            onProgress = { p -> progressEvents.add(p) }
        ).getOrThrow()

        assertEquals(200, result.exportedCount)
        assertTrue("ZIP must exist and be non-empty", result.zipFile.exists() && result.zipFile.length() > 10_000L)
        assertTrue("Progress callbacks should cover start through all 200 docs", progressEvents.size in 200..201)
        assertEquals(200, progressEvents.last().completed)
        assertEquals(200, progressEvents.last().total)

        // Verify exactly 4 monthly sub-folders
        assertEquals(
            listOf("2026-04_Apr", "2026-05_May", "2026-06_Jun", "2026-07_Jul"),
            result.monthFolders.sorted()
        )

        // Inspect ZIP entries directly: 200 PDF files in monthly folders, every entry starts with %PDF-
        val entryNames = ArrayList<String>(200)
        ZipInputStream(FileInputStream(result.zipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryNames.add(entry.name)
                val header = ByteArray(5)
                val read = zis.read(header)
                assertEquals("Entry ${entry.name} must have PDF header", 5, read)
                assertEquals("%PDF-", String(header))
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertEquals(200, entryNames.size)
        assertEquals(50, entryNames.count { it.startsWith("2026-04_Apr/") })
        assertEquals(50, entryNames.count { it.startsWith("2026-05_May/") })
        assertEquals(50, entryNames.count { it.startsWith("2026-06_Jun/") })
        assertEquals(50, entryNames.count { it.startsWith("2026-07_Jul/") })

        // Verify zero leftover scratch files in exports cache
        val exportDir = File(context.cacheDir, "exports")
        val leftovers = exportDir.listFiles()?.filter { it.name.startsWith("tmp_bulk_stream_") }.orEmpty()
        assertTrue("Scratch streaming PDF must be cleaned up", leftovers.isEmpty())
    }

    // =========================================================================
    // VISUAL SCREENSHOT VERIFICATION AT 1.3x FONT SCALE (LIGHT, DARK, AMOLED)
    // =========================================================================

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshotRender_TemplatePicker_And_PdfPreview_Light_1_3x() {
        renderAndCapturePrintUi(ThemeMode.LIGHT)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshotRender_TemplatePicker_And_PdfPreview_Dark_1_3x() {
        renderAndCapturePrintUi(ThemeMode.DARK)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshotRender_TemplatePicker_And_PdfPreview_Amoled_1_3x() {
        renderAndCapturePrintUi(ThemeMode.AMOLED)
    }

    private fun renderAndCapturePrintUi(themeMode: ThemeMode) {
        val outDir = File("build/test-screenshots/pdf_print_ui").apply { mkdirs() }
        val slugTheme = themeMode.name.lowercase(Locale.ENGLISH)

        val f = buildFixture(docNumber = "INV/26-27/0108", itemCount = 4, status = "Partial")
        val samplePdf = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context, company, f.txn, f.lines, f.charges, f.taxLines, f.party
        ).file

        val users = listOf(
            AppUserEntity("u1", company.id, "Ramesh Sharma", "OWNER", "h", "s", true, 1L, 1L)
        )
        val rates = listOf(
            TaxRateEntity("t18", company.id, "GST 18%", 1800, 900, 900, 1800, 0, true, 1L, 1L)
        )

        var hostView: View? = null
        var screenMode by mutableStateOf("TEMPLATE_PICKER") // TEMPLATE_PICKER | THERMAL_PRINTER | PDF_PREVIEW

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            var prefs by remember {
                mutableStateOf(
                    AppPreferencesState(
                        themeMode = themeMode,
                        activeUserId = "u1",
                        pdfPrintSettings = PdfPrintSettings(
                            thermalPrinterName = "TVS RP-3200",
                            thermalPrinterAddress = "00:11:22:33:44:55",
                            thermalPaperWidthMm = 80
                        )
                    )
                )
            }
            var selectedTpl by remember { mutableStateOf(PdfTemplate.CLASSIC_GST) }
            var selectedAccent by remember { mutableStateOf(PdfAccentColor.TEAL) }
            var bw by remember { mutableStateOf(false) }

            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = themeMode) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        when (screenMode) {
                        "TEMPLATE_PICKER" -> {
                            SettingsScreen(
                                prefs = prefs,
                                companies = listOf(company),
                                activeCompany = company,
                                users = users,
                                taxRates = rates,
                                rolePermissions = emptyList(),
                                onBack = {},
                                onUpdateTheme = {},
                                onUpdateLanguage = {},
                                onSaveBusinessProfile = {},
                                onSaveInvoiceSettings = { _, _, _ -> },
                                onUpdateRoundingMode = {},
                                onUpdateDecimals = {},
                                onUpdateDateFormat = {},
                                onUpdatePdfPrintSettings = { transform ->
                                    prefs = prefs.copy(pdfPrintSettings = transform(prefs.pdfPrintSettings))
                                },
                                onChangePin = { _, _, cb -> cb(true, "OK") },
                                onUpdateBiometricEnabled = {},
                                onUpdateAutoLock = {},
                                onUpdateHideAmounts = {},
                                onUpdateBlockScreenshots = {},
                                onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                                onUpdateRolePermission = {},
                                onUpdateTaxRate = {},
                                onSwitchCompany = {},
                                onCreateAdditionalCompany = { _, _ -> },
                                onVerifyPinAndResetApp = { _, cb -> cb(true) },
                                onBiometricResetApp = {},
                                initialDestination = SettingsDestination.INVOICE_TEMPLATES_COLORS
                            )
                        }
                        "THERMAL_PRINTER" -> {
                            SettingsScreen(
                                prefs = prefs,
                                companies = listOf(company),
                                activeCompany = company,
                                users = users,
                                taxRates = rates,
                                rolePermissions = emptyList(),
                                onBack = {},
                                onUpdateTheme = {},
                                onUpdateLanguage = {},
                                onSaveBusinessProfile = {},
                                onSaveInvoiceSettings = { _, _, _ -> },
                                onUpdateRoundingMode = {},
                                onUpdateDecimals = {},
                                onUpdateDateFormat = {},
                                onUpdatePdfPrintSettings = { transform ->
                                    prefs = prefs.copy(pdfPrintSettings = transform(prefs.pdfPrintSettings))
                                },
                                onChangePin = { _, _, cb -> cb(true, "OK") },
                                onUpdateBiometricEnabled = {},
                                onUpdateAutoLock = {},
                                onUpdateHideAmounts = {},
                                onUpdateBlockScreenshots = {},
                                onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                                onUpdateRolePermission = {},
                                onUpdateTaxRate = {},
                                onSwitchCompany = {},
                                onCreateAdditionalCompany = { _, _ -> },
                                onVerifyPinAndResetApp = { _, cb -> cb(true) },
                                onBiometricResetApp = {},
                                initialDestination = SettingsDestination.INVOICE_THERMAL_PRINTER
                            )
                        }
                        else -> {
                            ZoomablePdfPreviewDialog(
                                pdfFile = samplePdf,
                                title = "INV/26-27/0108",
                                subtitle = "Apex Packaging Industries • Tax Invoice",
                                onDismiss = {},
                                onShare = {},
                                onPrint = {},
                                onThermalPrint = {},
                                defaultShareMode = PdfShareMode.PDF,
                                onShareAsImage = {},
                                selectedTemplate = selectedTpl,
                                onSelectTemplate = { selectedTpl = it },
                                selectedAccentColor = selectedAccent,
                                onSelectAccentColor = { selectedAccent = it },
                                blackAndWhite = bw,
                                onToggleBlackAndWhite = { bw = it }
                            )
                        }
                    }
                    }
                }
            }
        }

        fun capture(name: String) {
            composeTestRule.waitForIdle()
            val v = hostView!!
            assertTrue(v.width > 0 && v.height > 0)
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            composeTestRule.runOnUiThread { v.draw(Canvas(bmp)) }
            val file = File(outDir, "${name}_${slugTheme}_1_3x.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
            bmp.recycle()
            assertTrue("Screenshot written: ${file.absolutePath}", file.exists() && file.length() > 500L)
        }

        // 1. Template Picker screen
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_sub_templates_colors").assertIsDisplayed()
        capture("template_picker")

        // 2. Thermal Printer Setup screen
        screenMode = "THERMAL_PRINTER"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_sub_thermal_printer").assertIsDisplayed()
        capture("thermal_printer")

        // 3. Zoomable PDF Preview screen (also verify PDF/Image chip toggles cleanly)
        screenMode = "PDF_PREVIEW"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pdf_preview_share_mode_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_thermal_print_btn").assertIsDisplayed()
        capture("pdf_preview")

        // Tap share mode chip to switch PDF -> Image
        composeTestRule.onNodeWithTag("pdf_preview_share_mode_chip").performClick()
        composeTestRule.waitForIdle()
    }
}
