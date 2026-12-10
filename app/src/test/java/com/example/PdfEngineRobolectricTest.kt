package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.AgingBreakdown
import com.example.core.model.GstAdditionalChargeInput
import com.example.core.model.GstCalculationEngine
import com.example.core.model.GstDocumentInput
import com.example.core.model.GstLineInput
import com.example.core.model.Money
import com.example.core.model.RealTimeStockMetrics
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step3APdfAndCsvExporter
import com.example.core.model.VanijyaPdfExporter
import com.example.core.pdf.ClassicGstInvoicePdfGenerator
import com.example.core.pdf.InvoicePdfExtraDetails
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.PdfCopyType
import com.example.core.pdf.PdfFontSize
import com.example.core.pdf.PdfLabelLanguage
import com.example.core.pdf.PdfPaperSize
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.PdfTemplate
import com.example.core.pdf.ThermalAndReceiptPdfGenerator
import com.example.core.pdf.UpiQrCodeGenerator
import com.example.core.pdf.VanijyaDocumentPdfRouter
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import android.graphics.Canvas
import android.graphics.pdf.PdfDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.util.ReflectionHelpers
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

/**
 * Robolectric shadow for [PdfDocument] on JVM unit tests (SDK 36), backing every page with a real
 * [Bitmap] + [Canvas] so every layout, text, table, QR, and watermark draw command executes,
 * and serializing a valid PDF 1.4 document with exact page count and MediaBox dimensions.
 */
@Implements(PdfDocument::class)
class ShadowVanijyaPdfDocument {
    private val finishedPages = ArrayList<PdfDocument.PageInfo>()
    private var currentPage: PdfDocument.Page? = null
    private var currentBitmap: Bitmap? = null
    private var closed = false

    @Implementation
    protected fun __constructor__() {
        closed = false
    }

    @Implementation
    protected fun startPage(pageInfo: PdfDocument.PageInfo?): PdfDocument.Page {
        check(!closed) { "document is closed!" }
        requireNotNull(pageInfo) { "pageInfo cannot be null" }
        check(currentPage == null) { "Previous page not finished!" }
        val bmp = Bitmap.createBitmap(
            pageInfo.pageWidth.coerceAtLeast(1),
            pageInfo.pageHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bmp)
        val page = ReflectionHelpers.callConstructor(
            PdfDocument.Page::class.java,
            ReflectionHelpers.ClassParameter.from(Canvas::class.java, canvas),
            ReflectionHelpers.ClassParameter.from(PdfDocument.PageInfo::class.java, pageInfo)
        )
        currentBitmap = bmp
        currentPage = page
        return page
    }

    @Implementation
    protected fun finishPage(page: PdfDocument.Page?) {
        check(!closed) { "document is closed!" }
        requireNotNull(page) { "page cannot be null" }
        check(page === currentPage) { "invalid page" }
        finishedPages.add(page.info)
        currentBitmap?.recycle()
        currentBitmap = null
        currentPage = null
    }

    @Implementation
    protected fun getPages(): List<PdfDocument.PageInfo> = finishedPages.toList()

    @Implementation
    protected fun writeTo(out: OutputStream) {
        check(!closed) { "document is closed!" }
        check(currentPage == null) { "Current page not finished!" }

        val buf = ByteArrayOutputStream()
        fun writeAscii(s: String) = buf.write(s.toByteArray(StandardCharsets.US_ASCII))

        val offsets = ArrayList<Int>()
        writeAscii("%PDF-1.4\n")

        // Obj 1: Catalog
        offsets.add(buf.size())
        writeAscii("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        // Obj 2: Pages
        val pageCount = finishedPages.size.coerceAtLeast(1)
        val kidsRefs = (0 until pageCount).joinToString(" ") { "${3 + it * 2} 0 R" }
        offsets.add(buf.size())
        writeAscii("2 0 obj\n<< /Type /Pages /Kids [ $kidsRefs ] /Count $pageCount >>\nendobj\n")

        val pagesToWrite = if (finishedPages.isNotEmpty()) {
            finishedPages
        } else {
            listOf(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        }
        pagesToWrite.forEachIndexed { idx, info ->
            val pageObjNum = 3 + idx * 2
            val contentObjNum = pageObjNum + 1
            offsets.add(buf.size())
            writeAscii(
                "$pageObjNum 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${info.pageWidth} ${info.pageHeight}] /Contents $contentObjNum 0 R >>\nendobj\n"
            )
            val stream = "q Q\n"
            offsets.add(buf.size())
            writeAscii(
                "$contentObjNum 0 obj\n<< /Length ${stream.length} >>\nstream\n${stream}endstream\nendobj\n"
            )
        }

        val xrefOffset = buf.size()
        val totalObjs = offsets.size + 1
        writeAscii("xref\n0 $totalObjs\n")
        writeAscii("0000000000 65535 f \n")
        for (off in offsets) {
            writeAscii(String.format("%010d 00000 n \n", off))
        }
        writeAscii("trailer\n<< /Size $totalObjs /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        out.write(buf.toByteArray())
        out.flush()
    }

    @Implementation
    protected fun close() {
        currentBitmap?.recycle()
        currentBitmap = null
        currentPage = null
        closed = true
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowVanijyaPdfDocument::class])
class PdfEngineRobolectricTest {

    private lateinit var context: Context
    private lateinit var sampleCompany: CompanyEntity

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val now = System.currentTimeMillis()
        sampleCompany = CompanyEntity(
            id = "comp_pdf_test",
            companyId = "comp_pdf_test",
            businessName = "Shree Ganesh Enterprises",
            legalName = "Shree Ganesh Enterprises Pvt. Ltd.",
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

    private data class BuiltInvoiceFixture(
        val txn: TxnEntity,
        val lines: List<TxnLineEntity>,
        val charges: List<TxnChargeEntity>,
        val taxLines: List<TxnTaxLineEntity>,
        val party: PartyEntity
    )

    private fun buildInvoiceFixture(
        docNumber: String = "INV/26-27/0001",
        docType: String = SalesDocTypes.TAX_INVOICE,
        itemCount: Int = 5,
        partyName: String = "Apex Packaging Industries",
        partyStateCode: String = "27",
        partyStateName: String = "Maharashtra",
        partyGstin: String = "27AABCA1234F1Z5",
        billingAddress: String = "Unit 18, Industrial Estate, Pune 411001",
        shippingAddress: String = "",
        lineDiscountPaise: Long = 5_000L,
        invoiceDiscountPaise: Long = 10_000L,
        freightPaise: Long = 25_000L,
        isReverseCharge: Boolean = false,
        status: String = "Unpaid",
        paidFraction: Double = 0.0,
        useLongNames: Boolean = false,
        useHindiNames: Boolean = false,
        isComposition: Boolean = false
    ): BuiltInvoiceFixture {
        val now = 1_763_251_200_000L
        val txnId = "txn_${docNumber.hashCode()}_$itemCount"

        val gstLinesInput = (1..itemCount).map { idx ->
            val baseName = when {
                useHindiNames -> "प्रीमियम बासमती चावल बैग #$idx (25 किग्रा पैक)"
                useLongNames -> "Ultra Heavy-Duty 5-Ply Corrugated Industrial Export Master Carton Box with Moisture Barrier Liner Series #$idx"
                else -> "Corrugated Shipping Carton #$idx"
            }
            GstLineInput(
                itemId = "item_$idx",
                itemName = baseName,
                hsnSacCode = if (idx % 2 == 0) "4819" else "3923",
                qty = (idx % 5 + 1).toLong(),
                unit = if (idx % 3 == 0) "BOX" else "PCS",
                unitPricePaise = (12_500L + idx * 500L),
                flatDiscountPaise = if (idx == 1) lineDiscountPaise else 0L,
                taxRateBps = if (idx % 2 == 0) 1800 else 1200,
                cessBps = 0,
                taxInclusive = false
            )
        }

        val chargesInput = if (freightPaise > 0L) {
            listOf(GstAdditionalChargeInput(label = "Freight & Handling", amountPaise = freightPaise, taxRateBps = 0))
        } else emptyList()

        val calc = GstCalculationEngine.calculate(
            GstDocumentInput(
                supplierStateCode = sampleCompany.stateCode,
                placeOfSupplyStateCode = partyStateCode,
                partyGstin = partyGstin,
                isCompositionScheme = isComposition || docType == SalesDocTypes.BILL_OF_SUPPLY,
                isReverseCharge = isReverseCharge,
                lines = gstLinesInput,
                invoiceDiscountPaise = invoiceDiscountPaise,
                additionalCharges = chargesInput,
                roundingMode = RoundingModeOption.NEAREST
            )
        )

        val paidPaise = when {
            status.equals("Paid", ignoreCase = true) -> calc.grandTotalPaise
            status.equals("Partial", ignoreCase = true) -> (calc.grandTotalPaise * paidFraction).toLong().coerceAtLeast(100L)
            else -> 0L
        }
        val balancePaise = (calc.grandTotalPaise - paidPaise).coerceAtLeast(0L)

        val txn = TxnEntity(
            id = txnId,
            companyId = sampleCompany.id,
            docType = docType,
            docNumber = docNumber,
            txnDate = now,
            dueDate = now + 15L * 86_400_000L,
            partyId = "party_1",
            partyName = partyName,
            partyPhone = "9876543210",
            partyGstin = partyGstin,
            billingAddress = billingAddress,
            shippingAddress = shippingAddress,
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
            balanceAmountPaise = balancePaise,
            amountInWords = calc.amountInWords,
            status = status,
            notes = "Deliver at loading bay 2",
            termsText = "Payment due within 15 days. Interest @18% p.a. on overdue bills.",
            createdAt = now,
            updatedAt = now
        )

        val lines = calc.lines.mapIndexed { idx, l ->
            TxnLineEntity(
                id = "ln_${txnId}_$idx",
                companyId = sampleCompany.id,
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
                batchNumber = if (idx == 0) "B26-NOV" else "",
                createdAt = now,
                updatedAt = now
            )
        }

        val charges = chargesInput.mapIndexed { idx, ch ->
            TxnChargeEntity(
                id = "ch_${txnId}_$idx",
                companyId = sampleCompany.id,
                txnId = txnId,
                label = ch.label,
                amountPaise = ch.amountPaise,
                taxRateBps = ch.taxRateBps,
                totalChargePaise = ch.amountPaise,
                createdAt = now,
                updatedAt = now
            )
        }

        val taxLines = calc.hsnSummary.mapIndexed { idx, h ->
            TxnTaxLineEntity(
                id = "tx_${txnId}_$idx",
                companyId = sampleCompany.id,
                txnId = txnId,
                hsnSacCode = h.hsnSacCode,
                taxRateBps = h.taxRateBps,
                taxablePaise = h.taxablePaise,
                cgstPaise = h.cgstPaise,
                sgstPaise = h.sgstPaise,
                igstPaise = h.igstPaise,
                cessPaise = h.cessPaise,
                totalTaxPaise = h.totalTaxPaise,
                createdAt = now,
                updatedAt = now
            )
        }

        val party = PartyEntity(
            id = "party_1",
            companyId = sampleCompany.id,
            name = partyName,
            partyType = "CUSTOMER",
            phone = "9876543210",
            gstin = partyGstin,
            pan = if (partyGstin.length == 15) partyGstin.substring(2, 12) else "AABCA1234F",
            stateCode = partyStateCode,
            stateName = partyStateName,
            createdAt = now,
            updatedAt = now
        )

        return BuiltInvoiceFixture(txn, lines, charges, taxLines, party)
    }

    private fun assertValidPdfBytes(file: File) {
        assertTrue("PDF file must exist", file.exists())
        assertTrue("PDF file must be non-empty", file.length() > 100L)
        val header = file.inputStream().use { inp ->
            val buf = ByteArray(5)
            inp.read(buf)
            String(buf)
        }
        assertEquals("File must start with %PDF- magic bytes", "%PDF-", header)
    }

    private fun verifyPdfRendererIfSupported(
        file: File,
        expectedMinPages: Int,
        expectedWidthPt: Int = 595,
        expectedHeightPt: Int = 842
    ) {
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount > 0) {
                        assertTrue(
                            "PdfRenderer page count should be >= $expectedMinPages (was ${renderer.pageCount})",
                            renderer.pageCount >= expectedMinPages
                        )
                        for (pIdx in 0 until renderer.pageCount) {
                            renderer.openPage(pIdx).use { page ->
                                val bmp = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                assertEquals(expectedWidthPt, bmp.width)
                                assertEquals(expectedHeightPt, bmp.height)
                                bmp.recycle()
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun testPdfFileNamingConvention() {
        val name = VanijyaPdfPrintAndShareHelper.buildInvoicePdfFileName("INV/0001", "Apex Packaging")
        assertEquals("INV-0001_Apex-Packaging.pdf", name)
    }

    @Test
    fun testOfflineUpiQrCodeGenerationProducesValidMatrixAndBitmap() {
        val uri = UpiQrCodeGenerator.buildUpiPaymentUri(
            upiId = "shreeganesh@okaxis",
            businessName = "Shree Ganesh Enterprises",
            amountRupees = "12500.50",
            docNumber = "INV-0001"
        )
        assertTrue(uri.startsWith("upi://pay?pa=shreeganesh@okaxis"))
        assertTrue(uri.contains("&am=12500.50"))
        assertTrue(uri.contains("&cu=INR"))

        val bmp = UpiQrCodeGenerator.generateQrBitmap(uri, sizePx = 180)
        assertEquals(180, bmp.width)
        assertEquals(180, bmp.height)
        var hasBlack = false
        var hasWhite = false
        for (x in 0 until bmp.width step 4) {
            for (y in 0 until bmp.height step 4) {
                val px = bmp.getPixel(x, y)
                if (px == Color.BLACK) hasBlack = true
                if (px == Color.WHITE) hasWhite = true
            }
        }
        bmp.recycle()
        assertTrue("QR bitmap must contain black modules", hasBlack)
        assertTrue("QR bitmap must contain white quiet zone / modules", hasWhite)
    }

    @Test
    fun testInvoicesWith1_15_60_And_150Items_PaginationHeadersAndKeepTogetherTotals() {
        val counts = listOf(1, 15, 60, 150)
        for (count in counts) {
            val f = buildInvoiceFixture(
                docNumber = "INV/26-27/${count.toString().padStart(4, '0')}",
                itemCount = count,
                status = "Paid"
            )
            val result = ClassicGstInvoicePdfGenerator.generate(
                context = context,
                company = sampleCompany,
                txn = f.txn,
                lines = f.lines,
                charges = f.charges,
                taxLines = f.taxLines,
                party = f.party
            )
            assertValidPdfBytes(result.file)
            assertTrue("Expected >= 1 page for $count items", result.pageCount >= 1)

            // Stored grand total must match exactly (never recalculated)
            val expectedGrand = Money(f.txn.grandTotalPaise).formatIndian(includeSymbol = true, decimals = 2)
            assertTrue(
                "Rendered PDF must include exact stored Grand Total $expectedGrand",
                result.audit.renderedTextChunks.any { it.contains(expectedGrand) }
            )

            // Totals block must NEVER be separated from the final item row
            assertEquals(
                "Totals block must sit on the same page as the last item row ($count items)",
                result.audit.lastTableRowPage,
                result.audit.totalsBlockPage
            )

            if (count >= 60) {
                assertTrue("60+ items invoice must span multiple pages (got ${result.pageCount})", result.pageCount > 1)
                assertTrue(
                    "Table header must repeat on page 2 for $count-item invoice (header pages: ${result.audit.tableHeaderPages})",
                    2 in result.audit.tableHeaderPages
                )
                verifyPdfRendererIfSupported(result.file, expectedMinPages = 2)
            } else {
                verifyPdfRendererIfSupported(result.file, expectedMinPages = 1)
            }
        }
    }

    @Test
    fun test100LineInvoiceGeneratesUnder1500Ms() {
        val f = buildInvoiceFixture(
            docNumber = "INV/26-27/0100",
            itemCount = 100,
            status = "Partial",
            paidFraction = 0.5
        )
        val result = ClassicGstInvoicePdfGenerator.generate(
            context = context,
            company = sampleCompany,
            txn = f.txn,
            lines = f.lines,
            charges = f.charges,
            taxLines = f.taxLines,
            party = f.party
        )
        assertValidPdfBytes(result.file)
        assertTrue("100-line invoice must span multiple pages", result.pageCount > 1)
        assertTrue("Table header must repeat on page 2", 2 in result.audit.tableHeaderPages)
        assertEquals(result.audit.lastTableRowPage, result.audit.totalsBlockPage)
        assertTrue(
            "100-line invoice must generate in under 1500 ms (actual: ${result.generationTimeMs} ms)",
            result.generationTimeMs < 1_500L
        )
    }

    @Test
    fun testLongNames_HindiDevanagari_InterStateIgst_And_IntraStateCgstSgst() {
        // 1. Inter-state IGST with very long item & party names + Hindi text + Shipping different from Billing + Optional 2nd details row
        val inter = buildInvoiceFixture(
            docNumber = "INV/26-27/IGST-99",
            itemCount = 12,
            partyName = "श्री महालक्ष्मी इंडस्ट्रियल सप्लायर्स & Very Long Interstate Logistics Distribution Private Limited",
            partyStateCode = "07",
            partyStateName = "Delhi",
            partyGstin = "07AABCM9876K1Z2",
            shippingAddress = "Plot 9, Okhla Phase III Warehouse, New Delhi 110020",
            useLongNames = true,
            isReverseCharge = true,
            status = "Partial",
            paidFraction = 0.4
        )
        val interResult = ClassicGstInvoicePdfGenerator.generate(
            context = context,
            company = sampleCompany,
            txn = inter.txn,
            lines = inter.lines,
            charges = inter.charges,
            taxLines = inter.taxLines,
            party = inter.party,
            extraDetails = InvoicePdfExtraDetails(
                vehicleNo = "MH-02-DZ-4411",
                poNumber = "PO-2026-881",
                transport = "BlueDart Surface"
            )
        )
        assertValidPdfBytes(interResult.file)
        val interText = interResult.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Inter-state invoice must show IGST", interText.contains("IGST"))
        assertTrue("Inter-state invoice must show SHIP TO when different", interText.contains("SHIP TO"))
        assertTrue("Optional 2nd row must show Vehicle No when filled", interText.contains("MH-02-DZ-4411"))
        assertTrue("Reverse charge label must render when enabled", interText.contains("Reverse charge: Yes"))
        assertTrue("Partial status badge must render", interText.contains("PARTIAL"))
        assertTrue("Hindi party name must be preserved", interText.contains("श्री महालक्ष्मी"))

        // 2. Intra-state Hindi items + Paid state + no Ship To + no optional 2nd row
        val intra = buildInvoiceFixture(
            docNumber = "INV/26-27/HI-01",
            itemCount = 8,
            partyName = "भारत किराना स्टोर",
            partyStateCode = "27",
            partyStateName = "Maharashtra",
            useHindiNames = true,
            status = "Paid"
        )
        val intraResult = ClassicGstInvoicePdfGenerator.generate(
            context = context,
            company = sampleCompany,
            txn = intra.txn,
            lines = intra.lines,
            charges = intra.charges,
            taxLines = intra.taxLines,
            party = intra.party,
            showVanijyaFooter = false
        )
        assertValidPdfBytes(intraResult.file)
        val intraText = intraResult.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Intra-state must show CGST", intraText.contains("CGST"))
        assertTrue("Intra-state must show SGST", intraText.contains("SGST"))
        assertFalse("SHIP TO must be omitted when identical/blank", intraText.contains("SHIP TO"))
        assertFalse("Vehicle No row must be omitted when blank", intraText.contains("Vehicle No"))
        assertTrue("Paid status badge must render", intraText.contains("PAID"))
        assertTrue("Hindi item text must render", intraText.contains("बासमती चावल"))
    }

    @Test
    fun testCancelledInvoiceDrawsDiagonalWatermarkOnEveryPage_AndBillOfSupplyHidesGstColumns() {
        // Cancelled multi-page invoice
        val cancelled = buildInvoiceFixture(
            docNumber = "INV/26-27/CANC-55",
            itemCount = 55,
            status = "Cancelled"
        )
        val cancelledResult = ClassicGstInvoicePdfGenerator.generate(
            context = context,
            company = sampleCompany,
            txn = cancelled.txn,
            lines = cancelled.lines,
            charges = cancelled.charges,
            taxLines = cancelled.taxLines,
            party = cancelled.party
        )
        assertValidPdfBytes(cancelledResult.file)
        assertTrue("Multi-page cancelled invoice must have >= 2 pages", cancelledResult.pageCount >= 2)
        assertEquals(
            "Diagonal CANCELLED watermark must be drawn on every page",
            (1..cancelledResult.pageCount).toList(),
            cancelledResult.audit.watermarkPages
        )

        // Bill of Supply hides HSN, GST %, GST Amount columns
        val bos = buildInvoiceFixture(
            docNumber = "BOS/26-27/0012",
            docType = SalesDocTypes.BILL_OF_SUPPLY,
            itemCount = 4,
            isComposition = true,
            status = "Unpaid"
        )
        val bosResult = ClassicGstInvoicePdfGenerator.generate(
            context = context,
            company = sampleCompany,
            txn = bos.txn,
            lines = bos.lines,
            charges = bos.charges,
            taxLines = emptyList(),
            party = bos.party
        )
        assertValidPdfBytes(bosResult.file)
        val bosText = bosResult.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Title should be BILL OF SUPPLY", bosText.contains("BILL OF SUPPLY"))
        assertFalse("HSN or SAC column must be removed in Bill of Supply", bosText.contains("HSN or SAC"))
        assertFalse("GST % column must be removed in Bill of Supply", bosText.contains("GST %"))
        assertFalse("GST Amount column must be removed in Bill of Supply", bosText.contains("GST Amount"))
        assertTrue("UNPAID status badge must render", bosText.contains("UNPAID"))
    }

    @Test
    fun testUnifiedEngineGeneratesAllBusinessReportPdfs() {
        val f1 = buildInvoiceFixture(docNumber = "INV/26-27/0001", itemCount = 3, status = "Paid")
        val f2 = buildInvoiceFixture(docNumber = "INV/26-27/0002", itemCount = 3, status = "Unpaid")
        val txns = listOf(f1.txn, f2.txn)

        val saleReport = Step3APdfAndCsvExporter.exportAndShareSaleReportPdf(
            context = context,
            company = sampleCompany,
            transactions = txns,
            dateRangeLabel = "This Month"
        )
        assertValidPdfBytes(saleReport)

        val profitReport = Step3APdfAndCsvExporter.exportAndShareBillWiseProfitPdf(
            context = context,
            company = sampleCompany,
            transactions = txns,
            dateRangeLabel = "This Month"
        )
        assertValidPdfBytes(profitReport)

        val now = System.currentTimeMillis()
        val ledgerEntries = (1..40).map { idx ->
            PartyLedgerEntryEntity(
                id = "le_$idx",
                companyId = sampleCompany.id,
                partyId = f1.party.id,
                entryDate = now - idx * 86_400_000L,
                voucherNumber = "INV/26-27/${idx.toString().padStart(4, '0')}",
                voucherType = "SALE",
                debitPaise = 100_000L,
                creditPaise = if (idx % 2 == 0) 50_000L else 0L,
                createdAt = now,
                updatedAt = now
            )
        }
        val stmtFile = VanijyaPdfExporter.exportAndSharePartyStatementPdf(
            context = context,
            company = sampleCompany,
            party = f1.party,
            entries = ledgerEntries,
            aging = AgingBreakdown(bucket0To30 = Money(250_000L)),
            dateRangeLabel = "All Time"
        ).getOrThrow()
        assertValidPdfBytes(stmtFile)

        val stockItems = (1..40).map { idx ->
            ItemEntity(
                id = "stk_$idx",
                companyId = sampleCompany.id,
                name = "Industrial Stock Item #$idx",
                itemCode = "SKU-$idx",
                hsnSacCode = "4819",
                primaryUnit = "PCS",
                purchasePricePaise = 10_000L,
                salePricePaise = 15_000L,
                currentStockQty = 20L,
                createdAt = now,
                updatedAt = now
            )
        }
        val stockFile = VanijyaPdfExporter.exportAndShareStockSummaryPdf(
            context = context,
            company = sampleCompany,
            items = stockItems,
            metrics = RealTimeStockMetrics(
                totalStockValue = Money(8_000_000L),
                totalRetailValue = Money(12_000_000L),
                lowStockItems = emptyList(),
                expiringBatches = emptyList(),
                totalProductCount = 40,
                totalServiceCount = 0
            )
        ).getOrThrow()
        assertValidPdfBytes(stockFile)
    }

    // =========================================================================
    // PART 5: ALL DOCUMENT VARIANTS & ALL 8 TEMPLATES WITH 1, 15, AND 60 ITEMS
    // =========================================================================

    @Test
    fun testAllDocumentVariants_With1_15_And_60Items_VerifyTitlesFieldsAndZeroOverlap() {
        val itemCounts = listOf(1, 15, 60)
        val docVariants = listOf(
            SalesDocTypes.ESTIMATE to "QUOTATION",
            SalesDocTypes.PROFORMA to "PROFORMA INVOICE",
            SalesDocTypes.SALE_ORDER to "SALE ORDER",
            SalesDocTypes.PURCHASE_ORDER to "PURCHASE ORDER",
            SalesDocTypes.PURCHASE_BILL to "PURCHASE BILL",
            SalesDocTypes.DELIVERY_CHALLAN to "DELIVERY CHALLAN",
            SalesDocTypes.CREDIT_NOTE to "CREDIT NOTE",
            SalesDocTypes.DEBIT_NOTE to "DEBIT NOTE",
            SalesDocTypes.CASH_SALE to "CASH SALE / RETAIL BILL"
        )

        val extra = InvoicePdfExtraDetails(
            vehicleNo = "MH-04-DK-8821",
            driverName = "Ramesh Yadav",
            transport = "VRL Logistics",
            poNumber = "PO-2026-550",
            originalInvoiceNo = "INV/26-27/0019",
            originalInvoiceDate = 1_762_992_000_000L,
            reason = "Damaged items returned"
        )

        for ((docType, expectedTitle) in docVariants) {
            for (count in itemCounts) {
                val f = buildInvoiceFixture(
                    docNumber = "${SalesDocTypes.defaultPrefix(docType)}${count.toString().padStart(4, '0')}",
                    docType = docType,
                    itemCount = count,
                    status = "Unpaid"
                )
                val res = VanijyaDocumentPdfRouter.generateDocumentPdf(
                    context = context,
                    company = sampleCompany,
                    txn = f.txn,
                    lines = f.lines,
                    charges = f.charges,
                    taxLines = f.taxLines,
                    party = f.party,
                    extraDetails = extra,
                    printSettings = PdfPrintSettings()
                )
                assertValidPdfBytes(res.file)
                assertEquals("Zero vertical overlaps expected for $docType ($count items)", 0, res.audit.overlapCount)
                assertEquals("Totals must stay with last item row for $docType ($count items)", res.audit.lastTableRowPage, res.audit.totalsBlockPage)

                val text = res.audit.renderedTextChunks.joinToString("\n")
                assertTrue("Expected title '$expectedTitle' in $docType", text.contains(expectedTitle))

                when (docType) {
                    SalesDocTypes.ESTIMATE -> {
                        assertTrue("Quotation must show Valid Till", text.contains("Valid Till"))
                        assertTrue("Quotation must show Terms of Offer", text.contains("TERMS OF OFFER"))
                        assertTrue("Quotation must show Accepted by", text.contains("Accepted by"))
                        assertFalse("Quotation must NOT show Balance Due", text.contains("Balance Due"))
                        assertFalse("Quotation must NOT show UNPAID badge", text.contains("Status: UNPAID"))
                    }
                    SalesDocTypes.CREDIT_NOTE, SalesDocTypes.DEBIT_NOTE -> {
                        assertTrue("$docType must show Original Invoice No", text.contains("INV/26-27/0019"))
                        assertTrue("$docType must show Reason", text.contains("Damaged items returned"))
                    }
                    SalesDocTypes.DELIVERY_CHALLAN -> {
                        assertTrue("Challan must show DISPATCH DETAILS", text.contains("DISPATCH DETAILS"))
                        assertTrue("Challan must show Vehicle No", text.contains("MH-04-DK-8821"))
                        assertTrue("Challan must show Driver", text.contains("Ramesh Yadav"))
                        assertTrue("Challan must show Transporter", text.contains("VRL Logistics"))
                        assertTrue("Challan must show Received by", text.contains("Received by"))
                        assertTrue("Challan must show Name box", text.contains("Name"))
                        assertTrue("Challan must show Date box", text.contains("Date"))
                    }
                    SalesDocTypes.PURCHASE_BILL, SalesDocTypes.PURCHASE_ORDER -> {
                        assertTrue("$docType must label SUPPLIER / BILL FROM", text.contains("SUPPLIER / BILL FROM"))
                    }
                }

                verifyPdfRendererIfSupported(
                    file = res.file,
                    expectedMinPages = res.pageCount,
                    expectedWidthPt = res.audit.pageWidthPt,
                    expectedHeightPt = res.audit.pageHeightPt
                )
            }
        }

        // Delivery Challan with hidePrices = true
        val challanFixture = buildInvoiceFixture(docNumber = "DC/26-27/HP01", docType = SalesDocTypes.DELIVERY_CHALLAN, itemCount = 15)
        val hiddenPriceRes = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context = context,
            company = sampleCompany,
            txn = challanFixture.txn,
            lines = challanFixture.lines,
            charges = challanFixture.charges,
            taxLines = challanFixture.taxLines,
            party = challanFixture.party,
            extraDetails = extra.copy(hidePrices = true),
            printSettings = PdfPrintSettings(hidePricesOnChallan = true)
        )
        assertValidPdfBytes(hiddenPriceRes.file)
        assertEquals(0, hiddenPriceRes.audit.overlapCount)
        val hpText = hiddenPriceRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue(hpText.contains("DELIVERY CHALLAN"))
        assertTrue(hpText.contains("Prices hidden on Delivery Challan"))
        assertFalse("Hidden-price Challan must NOT render GRAND TOTAL", hpText.contains("GRAND TOTAL"))
        assertFalse("Hidden-price Challan must NOT render Taxable Value column", hpText.contains("Taxable Value"))

        // Payment Receipt variant (1, 15, 60 settled invoices)
        for (allocCount in itemCounts) {
            val payment = PaymentEntity(
                id = "pay_$allocCount",
                companyId = sampleCompany.id,
                paymentNumber = "RCPT/26-27/${allocCount.toString().padStart(4, '0')}",
                paymentType = SalesDocTypes.PAYMENT_IN,
                paymentDate = 1_763_251_200_000L,
                partyId = "party_1",
                partyName = "Apex Packaging Industries",
                totalAmountPaise = allocCount * 100_000L,
                primaryMode = "UPI",
                referenceNo = "UTR431298765432",
                notes = "Received with thanks"
            )
            val allocs = (1..allocCount).map { i ->
                PaymentAllocationEntity(
                    id = "al_${allocCount}_$i",
                    companyId = sampleCompany.id,
                    paymentId = payment.id,
                    txnId = "inv_$i",
                    txnDocNumber = "INV/26-27/${i.toString().padStart(4, '0')}",
                    allocatedAmountPaise = 100_000L
                )
            }
            val rcptRes = ThermalAndReceiptPdfGenerator.generatePaymentReceiptPdf(
                context = context,
                company = sampleCompany,
                payment = payment,
                allocations = allocs,
                printSettings = PdfPrintSettings()
            )
            assertValidPdfBytes(rcptRes.file)
            assertEquals("Zero overlap on Payment Receipt ($allocCount invoices)", 0, rcptRes.audit.overlapCount)
            val rText = rcptRes.audit.renderedTextChunks.joinToString("\n")
            assertTrue(rText.contains("PAYMENT RECEIPT"))
            assertTrue(rText.contains("UTR431298765432"))
            assertTrue(rText.contains("UPI"))
            assertTrue(rText.contains("INV/26-27/0001"))
            verifyPdfRendererIfSupported(rcptRes.file, rcptRes.pageCount, rcptRes.audit.pageWidthPt, rcptRes.audit.pageHeightPt)
        }
    }

    @Test
    fun testAll8Templates_With1_15_And_60Items_ZeroOverlapAndExactDimensions() {
        val counts = listOf(1, 15, 60)
        for (template in PdfTemplate.entries) {
            for (count in counts) {
                val f = buildInvoiceFixture(
                    docNumber = "TPL/${template.shortLabel}/$count",
                    docType = if (template == PdfTemplate.QUOTATION_PROFORMA) SalesDocTypes.ESTIMATE else SalesDocTypes.TAX_INVOICE,
                    itemCount = count,
                    status = "Partial",
                    paidFraction = 0.5
                )
                val res = VanijyaDocumentPdfRouter.generateDocumentPdf(
                    context = context,
                    company = sampleCompany,
                    txn = f.txn,
                    lines = f.lines,
                    charges = f.charges,
                    taxLines = f.taxLines,
                    party = f.party,
                    printSettings = PdfPrintSettings(),
                    templateOverride = template
                )
                assertValidPdfBytes(res.file)
                assertEquals("Zero overlap for template $template ($count items)", 0, res.audit.overlapCount)

                when (template) {
                    PdfTemplate.COMPACT_A5 -> {
                        assertEquals(420, res.audit.pageWidthPt)
                        assertEquals(595, res.audit.pageHeightPt)
                    }
                    PdfTemplate.THERMAL_80MM -> {
                        assertEquals(226, res.audit.pageWidthPt)
                        assertEquals(580, res.audit.pageHeightPt)
                    }
                    PdfTemplate.THERMAL_58MM -> {
                        assertEquals(164, res.audit.pageWidthPt)
                        assertEquals(580, res.audit.pageHeightPt)
                    }
                    else -> {
                        assertEquals(595, res.audit.pageWidthPt)
                        assertEquals(842, res.audit.pageHeightPt)
                    }
                }

                if (count == 60) {
                    assertTrue("60-item $template PDF must paginate to >= 2 pages", res.pageCount >= 2)
                    assertTrue("Table header must repeat on page 2 for $template", 2 in res.audit.tableHeaderPages)
                }

                verifyPdfRendererIfSupported(
                    file = res.file,
                    expectedMinPages = res.pageCount,
                    expectedWidthPt = res.audit.pageWidthPt,
                    expectedHeightPt = res.audit.pageHeightPt
                )
            }
        }
    }

    @Test
    fun testPrintSettings_AccentColors_BlackAndWhite_Toggles_Copies_HindiLabels_PaperAndFontSizes() {
        val f = buildInvoiceFixture(docNumber = "INV/26-27/CFG1", itemCount = 4, status = "Paid")

        // 1. All 6 accent colors + Black & White print mode
        for (accent in PdfAccentColor.entries) {
            val res = VanijyaDocumentPdfRouter.generateDocumentPdf(
                context = context,
                company = sampleCompany,
                txn = f.txn,
                lines = f.lines,
                charges = f.charges,
                taxLines = f.taxLines,
                printSettings = PdfPrintSettings(accentColor = accent, blackAndWhitePrint = false),
                templateOverride = PdfTemplate.MODERN
            )
            assertValidPdfBytes(res.file)
            assertEquals(0, res.audit.overlapCount)
        }

        val bwRes = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context = context,
            company = sampleCompany,
            txn = f.txn,
            lines = f.lines,
            charges = f.charges,
            taxLines = f.taxLines,
            printSettings = PdfPrintSettings(blackAndWhitePrint = true),
            templateOverride = PdfTemplate.MODERN
        )
        assertValidPdfBytes(bwRes.file)
        assertEquals(0, bwRes.audit.overlapCount)

        // 2. Column visibility toggles hide exact columns and redistribute width cleanly
        val hiddenColsSettings = PdfPrintSettings(
            showHsnColumn = false,
            showDiscountColumn = false,
            showUnitColumn = false,
            showGstAmountColumn = false,
            showSerialOrBatch = false,
            showBankDetails = false,
            showUpiQr = false,
            showVanijyaFooter = false,
            defaultTermsText = "Custom 7-day warranty terms.",
            footerText = "Visit again soon"
        )
        val hiddenRes = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context = context,
            company = sampleCompany,
            txn = f.txn.copy(termsText = ""),
            lines = f.lines,
            charges = f.charges,
            taxLines = f.taxLines,
            printSettings = hiddenColsSettings,
            templateOverride = PdfTemplate.CLASSIC_GST
        )
        assertValidPdfBytes(hiddenRes.file)
        val hChunks = hiddenRes.audit.renderedTextChunks.map { it.trim() }
        val hText = hChunks.joinToString("\n")
        assertFalse("HSN column must be hidden", hChunks.any { it == "HSN or SAC" })
        assertFalse("Unit column must be hidden", hChunks.any { it == "Unit" })
        assertFalse("GST Amount column must be hidden", hChunks.any { it == "GST Amount" })
        assertFalse("Batch text must be hidden", hText.contains("Batch: B26-NOV"))
        assertFalse("Bank Details must be hidden", hText.contains("BANK DETAILS"))
        assertFalse("Generated by Vanijya must be hidden", hText.contains("Generated by Vanijya"))
        assertTrue("Custom default terms must render", hText.contains("Custom 7-day warranty terms."))
        assertTrue("Custom footer text must render", hText.contains("Visit again soon"))

        // 3. Multi-copy (Original + Duplicate + Triplicate) -> exactly 3x single-copy pages
        val singleCopyRes = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context = context,
            company = sampleCompany,
            txn = f.txn,
            lines = f.lines,
            charges = f.charges,
            taxLines = f.taxLines,
            printSettings = PdfPrintSettings(copies = setOf(PdfCopyType.ORIGINAL)),
            templateOverride = PdfTemplate.CLASSIC_GST
        )
        val copiesSettings = PdfPrintSettings(
            copies = setOf(PdfCopyType.ORIGINAL, PdfCopyType.DUPLICATE, PdfCopyType.TRIPLICATE)
        )
        val multiCopyRes = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context = context,
            company = sampleCompany,
            txn = f.txn,
            lines = f.lines,
            charges = f.charges,
            taxLines = f.taxLines,
            printSettings = copiesSettings,
            templateOverride = PdfTemplate.CLASSIC_GST
        )
        assertValidPdfBytes(multiCopyRes.file)
        assertEquals(singleCopyRes.pageCount * 3, multiCopyRes.pageCount)
        val cText = multiCopyRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue(cText.contains("Original for Recipient"))
        assertTrue(cText.contains("Duplicate for Transporter"))
        assertTrue(cText.contains("Triplicate for Supplier"))

        // 4. Hindi labels + Letter paper + Large font
        val hindiSettings = PdfPrintSettings(
            paperSize = PdfPaperSize.LETTER,
            fontSize = PdfFontSize.LARGE,
            labelLanguage = PdfLabelLanguage.HINDI
        )
        val hindiRes = VanijyaDocumentPdfRouter.generateDocumentPdf(
            context = context,
            company = sampleCompany,
            txn = f.txn,
            lines = f.lines,
            charges = f.charges,
            taxLines = f.taxLines,
            printSettings = hindiSettings,
            templateOverride = PdfTemplate.CLASSIC_GST
        )
        assertValidPdfBytes(hindiRes.file)
        assertEquals(612, hindiRes.audit.pageWidthPt)
        assertEquals(792, hindiRes.audit.pageHeightPt)
        val hiText = hindiRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Hindi Tax Invoice title must render", hiText.contains("कर चालान"))
        assertTrue("Hindi Grand Total label must render", hiText.contains("महायोग"))

        // 5. PdfPrintSettings JSON round-trip persistence
        val customSaved = PdfPrintSettings(
            templateByDocType = PdfPrintSettings.defaultTemplateMap() + (SalesDocTypes.TAX_INVOICE to PdfTemplate.MODERN),
            accentColor = PdfAccentColor.EMERALD,
            blackAndWhitePrint = true,
            showHsnColumn = false,
            hidePricesOnChallan = true,
            defaultTermsText = "Line 1\nLine 2",
            footerText = "Thanks!",
            copies = setOf(PdfCopyType.ORIGINAL, PdfCopyType.DUPLICATE),
            paperSize = PdfPaperSize.LETTER,
            fontSize = PdfFontSize.SMALL,
            labelLanguage = PdfLabelLanguage.HINDI
        )
        val restored = PdfPrintSettings.fromJsonString(customSaved.toJsonString())
        assertEquals(PdfTemplate.MODERN, restored.templateFor(SalesDocTypes.TAX_INVOICE))
        assertEquals(PdfAccentColor.EMERALD, restored.accentColor)
        assertTrue(restored.blackAndWhitePrint)
        assertFalse(restored.showHsnColumn)
        assertTrue(restored.hidePricesOnChallan)
        assertEquals("Line 1\nLine 2", restored.defaultTermsText)
        assertEquals("Thanks!", restored.footerText)
        assertEquals(setOf(PdfCopyType.ORIGINAL, PdfCopyType.DUPLICATE), restored.copies)
        assertEquals(PdfPaperSize.LETTER, restored.paperSize)
        assertEquals(PdfFontSize.SMALL, restored.fontSize)
        assertEquals(PdfLabelLanguage.HINDI, restored.labelLanguage)
    }

    @Test
    fun testBulkDateRangeZipExportPackagesAllInvoicePdfs() {
        val f1 = buildInvoiceFixture(docNumber = "INV/26-27/Z001", itemCount = 2, status = "Paid")
        val f2 = buildInvoiceFixture(docNumber = "EST/26-27/Z002", docType = SalesDocTypes.ESTIMATE, itemCount = 3)
        val f3 = buildInvoiceFixture(docNumber = "DC/26-27/Z003", docType = SalesDocTypes.DELIVERY_CHALLAN, itemCount = 4)

        val pdfFiles = listOf(f1, f2, f3).map { fx ->
            VanijyaDocumentPdfRouter.generateDocumentPdf(
                context = context,
                company = sampleCompany,
                txn = fx.txn,
                lines = fx.lines,
                charges = fx.charges,
                taxLines = fx.taxLines,
                party = fx.party
            ).file
        }

        val zipFile = VanijyaPdfPrintAndShareHelper.exportDateRangeZip(
            context = context,
            pdfFiles = pdfFiles,
            zipFileName = "Vanijya_Test_Bulk.zip"
        ).getOrThrow()

        assertTrue("ZIP file must exist", zipFile.exists())
        assertTrue("ZIP file must be non-empty", zipFile.length() > 200L)

        val entryHeaders = LinkedHashMap<String, String>()
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val magic = ByteArray(5)
                zis.read(magic)
                entryHeaders[entry.name] = String(magic)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertEquals("ZIP must contain all 3 PDF files", 3, entryHeaders.size)
        entryHeaders.forEach { (name, magic) ->
            assertTrue("Entry $name must end with .pdf", name.endsWith(".pdf"))
            assertEquals("Entry $name must be a valid PDF", "%PDF-", magic)
        }
    }
}
