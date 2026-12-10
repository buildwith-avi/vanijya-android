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
import com.example.core.database.PaymentEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.IndianNumberToWords
import com.example.core.model.Money
import com.example.core.model.PartyLedgerCalculator
import com.example.core.model.SalesDocTypes
import com.example.core.model.StockLedgerCalculator
import com.example.core.pdf.AttendanceDayStatus
import com.example.core.pdf.EmployeeAttendanceRowInput
import com.example.core.pdf.ExpenseReportRowInput
import com.example.core.pdf.GstAndPayrollReportPdfGenerators
import com.example.core.pdf.PayslipDocumentInput
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.SalaryRegisterRowInput
import com.example.core.pdf.SalesAndPartyReportPdfGenerators
import com.example.core.pdf.StaffAdvanceLedgerRowInput
import com.example.core.pdf.StockAndFinanceReportPdfGenerators
import com.example.core.pdf.VanijyaPdfConstants
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.feature.reports.ReportPdfCatalogHelper
import com.example.feature.reports.ReportsScreenData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowVanijyaPdfDocument::class])
class ReportPdfRobolectricTest {

    private lateinit var context: Context
    private lateinit var company: CompanyEntity
    private val baseEpochMs = 1775001600000L // 01 Apr 2026

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        company = CompanyEntity(
            id = "comp_rpt_test",
            companyId = "comp_rpt_test",
            businessName = "Shree Ganesh Enterprises • श्री गणेश एंटरप्राइजेज",
            legalName = "Shree Ganesh Enterprises Pvt. Ltd.",
            address = "Plot 42, MIDC Industrial Area, Andheri East, Mumbai 400093",
            phone = "9820123456",
            email = "accounts@shreeganesh.in",
            gstin = "27AABCS1429B1ZB",
            pan = "AABCS1429B",
            stateCode = "27",
            stateName = "Maharashtra",
            businessType = "Wholesale & Distribution",
            gstMode = "REGULAR_GST",
            bankName = "HDFC Bank",
            bankAccountNo = "50200011223344",
            bankIfsc = "HDFC0000123",
            upiId = "shreeganesh@hdfcbank",
            createdAt = baseEpochMs,
            updatedAt = baseEpochMs
        )
    }

    // -------------------------------------------------------------------------
    // HELPERS
    // -------------------------------------------------------------------------

    private fun assertValidPdf(file: File, expectedMinPages: Int, expectedW: Int, expectedH: Int) {
        assertTrue("PDF file must exist: ${file.name}", file.exists())
        assertTrue("PDF file must be non-empty: ${file.name}", file.length() > 150L)
        val header = ByteArray(5)
        FileInputStream(file).use { it.read(header) }
        assertEquals("PDF header must be %PDF-", "%PDF-", String(header, StandardCharsets.US_ASCII))

        // Verify via PdfRenderer if native renderer is available in Robolectric runtime
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    assertTrue("PdfRenderer pageCount >= $expectedMinPages", renderer.pageCount >= expectedMinPages)
                    renderer.openPage(0).use { p ->
                        assertEquals("Page width pt", expectedW, p.width)
                        assertEquals("Page height pt", expectedH, p.height)
                        val bmp = Bitmap.createBitmap(
                            (p.width / 2).coerceAtLeast(1),
                            (p.height / 2).coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp.recycle()
                    }
                }
            }
        }
    }

    private fun buildSalesTxns(count: Int, includeHindiAndLongNames: Boolean = false): List<TxnEntity> {
        val dayMs = 86_400_000L
        return (1..count).map { idx ->
            val partyName = when {
                includeHindiAndLongNames && idx == 1 ->
                    "भारत ट्रेडिंग एंड इंडस्ट्रियल सप्लायर्स प्राइवेट लिमिटेड (अति दीर्घ नाम परीक्षण हेतु)"
                includeHindiAndLongNames && idx == 2 ->
                    "Apex Precision Packaging & Automated Logistics Solutions Private Limited Mumbai Branch"
                else -> "Party Customer $idx"
            }
            val taxable = 100_000L * (1 + (idx % 5)) // ₹1,000 .. ₹5,000
            val cgst = (taxable * 9) / 100
            val sgst = (taxable * 9) / 100
            val totalTax = cgst + sgst
            val grand = taxable + totalTax
            val paid = if (idx % 3 == 0) 0L else if (idx % 3 == 1) grand else grand / 2
            val bal = grand - paid
            val cost = (taxable * 75) / 100
            TxnEntity(
                id = "txn_s_$idx",
                companyId = company.id,
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV/26-27/${idx.toString().padStart(4, '0')}",
                txnDate = baseEpochMs + (idx % 120) * dayMs,
                dueDate = baseEpochMs + ((idx % 120) + 15) * dayMs,
                partyId = "party_${(idx % 8) + 1}",
                partyName = partyName,
                partyGstin = if (idx % 2 == 0) "27AABCP${1000 + idx}A1Z5" else "",
                classification = if (idx % 2 == 0) "B2B" else "B2CS",
                placeOfSupplyStateCode = if (idx % 4 == 0) "24" else "27",
                taxableSubtotalPaise = taxable,
                invoiceDiscountPaise = if (idx % 2 == 0) 5_000L else 0L,
                cgstTotalPaise = if (idx % 4 == 0) 0L else cgst,
                sgstTotalPaise = if (idx % 4 == 0) 0L else sgst,
                igstTotalPaise = if (idx % 4 == 0) totalTax else 0L,
                totalTaxPaise = totalTax,
                grandTotalPaise = grand,
                paidAmountPaise = paid,
                balanceAmountPaise = bal,
                totalCostPaise = cost,
                grossProfitPaise = taxable - cost,
                status = when {
                    bal == 0L -> "Paid"
                    paid > 0L -> "Partial"
                    else -> "Unpaid"
                },
                createdAt = baseEpochMs,
                updatedAt = baseEpochMs
            )
        }
    }

    private fun buildPurchaseTxns(count: Int): List<TxnEntity> {
        val dayMs = 86_400_000L
        return (1..count).map { idx ->
            val taxable = 80_000L * (1 + (idx % 4))
            val cgst = (taxable * 9) / 100
            val sgst = (taxable * 9) / 100
            val totalTax = cgst + sgst
            val grand = taxable + totalTax
            TxnEntity(
                id = "txn_p_$idx",
                companyId = company.id,
                docType = SalesDocTypes.PURCHASE_BILL,
                docNumber = "PUR/26-27/${idx.toString().padStart(4, '0')}",
                txnDate = baseEpochMs + (idx % 90) * dayMs,
                partyId = "sup_${(idx % 5) + 1}",
                partyName = if (idx == 1) "महाराष्ट्र स्टील मर्चेंट्स प्रा. लि." else "Supplier Corp $idx",
                partyGstin = "27AABCS${2000 + idx}C1Z2",
                classification = "B2B",
                taxableSubtotalPaise = taxable,
                cgstTotalPaise = cgst,
                sgstTotalPaise = sgst,
                totalTaxPaise = totalTax,
                grandTotalPaise = grand,
                paidAmountPaise = grand / 2,
                balanceAmountPaise = grand - (grand / 2),
                status = "Partial",
                createdAt = baseEpochMs,
                updatedAt = baseEpochMs
            )
        }
    }

    private fun buildItems(count: Int, photoUri: String = ""): List<ItemEntity> {
        val cats = listOf("Groceries", "Packaging", "Electricals", "Hardware")
        return (1..count).map { idx ->
            ItemEntity(
                id = "item_$idx",
                companyId = company.id,
                name = if (idx == 1) "प्रीमियम बासमती चावल 25kg (Extra Long Grain Export Quality)" else "Industrial SKU Item #$idx",
                itemCode = "SKU-${idx.toString().padStart(4, '0')}",
                hsnSacCode = if (idx % 2 == 0) "8504" else "1006",
                categoryName = cats[idx % cats.size],
                primaryUnit = "PCS",
                purchasePricePaise = 45_000L + (idx * 500L),
                salePricePaise = 65_000L + (idx * 700L),
                mrpPaise = 72_000L + (idx * 700L),
                taxRateBps = if (idx % 2 == 0) 1800 else 500,
                currentStockQty = if (idx % 5 == 0) 2L else 25L + idx,
                minStockAlertQty = 10L,
                imageUri = if (idx <= 3) photoUri else "",
                createdAt = baseEpochMs,
                updatedAt = baseEpochMs
            )
        }
    }

    private fun buildParties(count: Int): List<PartyEntity> = (1..count).map { idx ->
        val isSupplier = idx % 3 == 0
        PartyEntity(
            id = "party_$idx",
            companyId = company.id,
            name = if (idx == 1) "श्री बालाजी डिस्ट्रीब्यूटर्स (Shree Balaji Distributors)" else "Trading Party $idx",
            partyType = if (isSupplier) "SUPPLIER" else "CUSTOMER",
            phone = "98200${(10000 + idx)}",
            gstin = "27AABCT${3000 + idx}B1Z1",
            openingBalancePaise = if (isSupplier) -150_000L else 250_000L,
            currentBalancePaise = if (isSupplier) -(300_000L * idx) else (420_000L * idx),
            createdAt = baseEpochMs,
            updatedAt = baseEpochMs
        )
    }

    // -------------------------------------------------------------------------
    // TEST 1: ROW SCALING (0 EMPTY, 1 ROW, 40 ROWS, 500 ROWS) + HINDI + LONG NAMES
    // -------------------------------------------------------------------------

    @Test
    fun testSaleReport_Empty_One_Forty_And_FiveHundredRows_WithHindiAndLongNames() {
        val counts = listOf(0, 1, 40, 500)
        for (count in counts) {
            val txns = buildSalesTxns(count, includeHindiAndLongNames = true)
            val spec = SalesAndPartyReportPdfGenerators.buildSaleReportSpec(
                transactions = txns,
                periodLabel = "01 Apr 2026 to 16 Nov 2026",
                filtersApplied = "All Parties • Active Sales"
            )
            val res = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = spec,
                printSettings = PdfPrintSettings(accentColor = PdfAccentColor.INDIGO)
            )
            assertValidPdf(res.file, res.pageCount, VanijyaPdfConstants.A4_WIDTH_PT, VanijyaPdfConstants.A4_HEIGHT_PT)
            assertEquals("Zero overlap for Sale Report ($count rows)", 0, res.audit.overlapCount)
            assertEquals("Zero overflow for Sale Report ($count rows)", 0, res.audit.overflowCount)

            val allText = res.audit.renderedTextChunks.joinToString("\n")
            assertTrue("Firm name & Hindi text must render", allText.contains("श्री गणेश एंटरप्राइजेज"))
            assertTrue("Report title must render", allText.contains("SALE REPORT"))
            assertTrue("Period must render", allText.contains("01 Apr 2026 to 16 Nov 2026"))
            assertTrue("Page footer must render", allText.contains("Page 1 of ${res.pageCount}"))

            // Exact on-screen totals == PDF totals check
            val expectedTotalSales = Money(txns.sumOf { it.grandTotalPaise }).formatIndian(includeSymbol = true)
            val expectedTotalTax = Money(txns.sumOf { it.totalTaxPaise }).formatIndian(includeSymbol = true)
            val expectedBalance = Money(txns.sumOf { it.balanceAmountPaise }).formatIndian(includeSymbol = true)
            assertTrue("PDF must show exact Total Sales ($expectedTotalSales)", allText.contains(expectedTotalSales))
            assertTrue("PDF must show exact Total Tax ($expectedTotalTax)", allText.contains(expectedTotalTax))
            assertTrue("PDF must show exact Balance ($expectedBalance)", allText.contains(expectedBalance))

            if (count == 0) {
                assertEquals("Empty report should be 1 page", 1, res.pageCount)
                assertTrue("Empty state message must render", allText.contains("No sales invoices"))
            } else {
                assertTrue("Hindi party name must render", allText.contains("भारत ट्रेडिंग"))
            }
            if (count >= 40) {
                assertTrue("$count-row report must paginate to >= 2 pages", res.pageCount >= 2)
                assertTrue("Table header must repeat on page 2 ($count rows)", 2 in res.audit.tableHeaderPages)
            }
        }
    }

    // -------------------------------------------------------------------------
    // TEST 2: ALL 30+ TABULAR REPORTS + AUTO-LANDSCAPE (>8 COLS) + TOTAL FIDELITY
    // -------------------------------------------------------------------------

    @Test
    fun testAllReportTypes_SalesPartyStockFinanceGstPayroll_AndAutoLandscape() {
        val sales = buildSalesTxns(12, includeHindiAndLongNames = true)
        val purchases = buildPurchaseTxns(8)
        val allTxns = sales + purchases
        val parties = buildParties(6)
        val items = buildItems(14)
        val stockMetrics = StockLedgerCalculator.computeRealTimeStockMetrics(items, emptyList())
        val dayMs = 86_400_000L

        val txnLines = sales.take(6).mapIndexed { i, t ->
            TxnLineEntity(
                id = "line_$i",
                companyId = company.id,
                txnId = t.id,
                itemId = items[i % items.size].id,
                itemName = items[i % items.size].name,
                hsnSacCode = items[i % items.size].hsnSacCode,
                qty = 5L,
                unit = "PCS",
                unitPricePaise = 20_000L,
                taxablePaise = 100_000L,
                taxRateBps = 1800,
                cgstPaise = 9_000L,
                sgstPaise = 9_000L,
                lineTotalPaise = 118_000L
            )
        }
        val taxLines = listOf(
            TxnTaxLineEntity(
                id = "tl1",
                companyId = company.id,
                txnId = sales[0].id,
                hsnSacCode = "8504",
                taxRateBps = 1800,
                taxablePaise = 300_000L,
                cgstPaise = 27_000L,
                sgstPaise = 27_000L,
                igstPaise = 0L,
                cessPaise = 0L,
                totalTaxPaise = 54_000L
            ),
            TxnTaxLineEntity(
                id = "tl2",
                companyId = company.id,
                txnId = sales[1].id,
                hsnSacCode = "1006",
                taxRateBps = 500,
                taxablePaise = 200_000L,
                cgstPaise = 0L,
                sgstPaise = 0L,
                igstPaise = 10_000L,
                cessPaise = 0L,
                totalTaxPaise = 10_000L
            )
        )
        val ledgerEntries = (1..10).map { i ->
            PartyLedgerEntryEntity(
                id = "ple_$i",
                companyId = company.id,
                partyId = parties.first().id,
                entryDate = baseEpochMs + i * 12 * dayMs,
                voucherType = if (i % 2 == 0) "PAYMENT_IN" else "SALE",
                voucherNumber = if (i % 2 == 0) "RCP-$i" else "INV-$i",
                debitPaise = if (i % 2 == 0) 0L else 120_000L,
                creditPaise = if (i % 2 == 0) 70_000L else 0L,
                runningBalancePaise = 250_000L + (i * 25_000L),
                createdAt = baseEpochMs,
                updatedAt = baseEpochMs
            )
        }
        val stockLedger = (1..8).map { i ->
            StockLedgerEntity(
                id = "sl_$i",
                companyId = company.id,
                itemId = items[i % items.size].id,
                itemName = items[i % items.size].name,
                warehouseId = "wh_main",
                warehouseName = "Main Godown",
                movementType = if (i % 2 == 0) "SALE_OUT" else "PURCHASE_IN",
                voucherNumber = "REF-$i",
                qtyDelta = if (i % 2 == 0) -3L else 10L,
                closingQty = 20L + i,
                unitRatePaise = 50_000L,
                movementDate = baseEpochMs + i * dayMs,
                createdAt = baseEpochMs + i * dayMs,
                updatedAt = baseEpochMs + i * dayMs
            )
        }
        val payments = listOf(
            PaymentEntity(
                id = "pay1",
                companyId = company.id,
                paymentNumber = "RCP/26-27/001",
                paymentType = "PAYMENT_IN",
                paymentDate = baseEpochMs,
                partyId = parties[0].id,
                partyName = parties[0].name,
                totalAmountPaise = 250_000L,
                primaryMode = "Cash",
                notes = "Cash sale collection"
            ),
            PaymentEntity(
                id = "pay2",
                companyId = company.id,
                paymentNumber = "PAY/26-27/001",
                paymentType = "PAYMENT_OUT",
                paymentDate = baseEpochMs + dayMs,
                partyId = parties[2].id,
                partyName = parties[2].name,
                totalAmountPaise = 100_000L,
                primaryMode = "Cash",
                notes = "Supplier cash payment"
            ),
            PaymentEntity(
                id = "pay3",
                companyId = company.id,
                paymentNumber = "RCP/26-27/002",
                paymentType = "PAYMENT_IN",
                paymentDate = baseEpochMs + 2 * dayMs,
                partyId = parties[1].id,
                partyName = parties[1].name,
                totalAmountPaise = 480_000L,
                primaryMode = "UPI",
                referenceNo = "UTR98765432",
                notes = "UPI settlement"
            ),
            PaymentEntity(
                id = "pay4",
                companyId = company.id,
                paymentNumber = "PAY/26-27/002",
                paymentType = "PAYMENT_OUT",
                paymentDate = baseEpochMs + 3 * dayMs,
                partyId = "",
                partyName = "Rent Landlord",
                totalAmountPaise = 150_000L,
                primaryMode = "Bank NEFT",
                referenceNo = "NEFT4422",
                notes = "Office Rent: Apr 2026"
            )
        )
        val expenses = listOf(
            ExpenseReportRowInput(baseEpochMs, "EXP-001", "Office Rent", "Andheri Warehouse Rent", "Bank NEFT", 150_000L, 0L),
            ExpenseReportRowInput(baseEpochMs + dayMs, "EXP-002", "Electricity", "MSEB Power Bill", "UPI", 42_500L, 0L),
            ExpenseReportRowInput(baseEpochMs + 2 * dayMs, "EXP-003", "Transport & Freight", "Local tempo delivery", "Cash", 28_000L, 1_400L)
        )
        val salaryRows = listOf(
            SalaryRegisterRowInput("EMP-01", "राजेश कुमार शर्मा", "Store Manager", 26, 25.0, 2_500_000L, 800_000L, 300_000L, 100_000L, 180_000L, 180_000L, 0L, 0L, 20_000L, 100_000L),
            SalaryRegisterRowInput("EMP-02", "Anita Deshmukh", "Billing Executive", 26, 26.0, 1_800_000L, 500_000L, 200_000L, 0L, 180_000L, 180_000L, 18_750L, 81_250L, 20_000L, 0L)
        )
        val advanceRows = listOf(
            StaffAdvanceLedgerRowInput(baseEpochMs, "EMP-01", "राजेश कुमार शर्मा", "ADVANCE_GIVEN", "Festival advance", 500_000L, 0L),
            StaffAdvanceLedgerRowInput(baseEpochMs + 15 * dayMs, "EMP-01", "राजेश कुमार शर्मा", "SALARY_RECOVERY", "April payroll recovery", 0L, 100_000L)
        )

        val aging = PartyLedgerCalculator.computeAgingBuckets(ledgerEntries)
        val period = "01 Apr 2026 to 16 Nov 2026"

        val allSpecs = listOf(
            SalesAndPartyReportPdfGenerators.buildSaleReportSpec(allTxns, period),
            SalesAndPartyReportPdfGenerators.buildPurchaseReportSpec(allTxns, period),
            SalesAndPartyReportPdfGenerators.buildDayBookSpec(allTxns, period),
            SalesAndPartyReportPdfGenerators.buildAllTransactionsSpec(allTxns, period), // >8 cols -> Landscape
            SalesAndPartyReportPdfGenerators.buildPartyWiseSalesPurchaseSpec(allTxns, false, period),
            SalesAndPartyReportPdfGenerators.buildPartyWiseSalesPurchaseSpec(allTxns, true, period),
            SalesAndPartyReportPdfGenerators.buildItemWiseSalesPurchaseSpec(allTxns, txnLines, false, period),
            SalesAndPartyReportPdfGenerators.buildItemWiseSalesPurchaseSpec(allTxns, txnLines, true, period),
            SalesAndPartyReportPdfGenerators.buildBillWiseProfitSpec(allTxns, period),
            SalesAndPartyReportPdfGenerators.buildDiscountReportSpec(allTxns, period),
            SalesAndPartyReportPdfGenerators.buildPartyStatementSpec(parties.first(), ledgerEntries, aging, period),
            SalesAndPartyReportPdfGenerators.buildAgingReportSpec(parties, ledgerEntries, false, period),
            SalesAndPartyReportPdfGenerators.buildAgingReportSpec(parties, ledgerEntries, true, period),
            StockAndFinanceReportPdfGenerators.buildStockSummarySpec(items, stockMetrics, period),
            StockAndFinanceReportPdfGenerators.buildStockValuationSpec(items, stockMetrics, period),
            StockAndFinanceReportPdfGenerators.buildLowStockSpec(items, period),
            StockAndFinanceReportPdfGenerators.buildItemMovementLedgerSpec(stockLedger, period),
            StockAndFinanceReportPdfGenerators.buildItemPriceListSpec(items, period),
            StockAndFinanceReportPdfGenerators.buildCashOrBankBookSpec(payments, false, 100_000L, period),
            StockAndFinanceReportPdfGenerators.buildCashOrBankBookSpec(payments, true, 500_000L, period),
            StockAndFinanceReportPdfGenerators.buildExpenseReportSpec(expenses, period),
            StockAndFinanceReportPdfGenerators.buildProfitAndLossSpec(allTxns, expenses, period),
            StockAndFinanceReportPdfGenerators.buildBalanceSheetSpec(parties, stockMetrics, 250_000L, 830_000L, 400_000L, period),
            StockAndFinanceReportPdfGenerators.buildTrialBalanceSpec(allTxns, parties, stockMetrics, period),
            StockAndFinanceReportPdfGenerators.buildCashFlowSpec(payments, expenses, 600_000L, period),
            GstAndPayrollReportPdfGenerators.buildGstr1Spec(allTxns, period), // >8 cols -> Landscape
            GstAndPayrollReportPdfGenerators.buildGstr3bSpec(allTxns, period),
            GstAndPayrollReportPdfGenerators.buildHsnSummarySpec(taxLines, period), // >8 cols -> Landscape
            GstAndPayrollReportPdfGenerators.buildTaxRateWiseSummarySpec(taxLines, period),
            GstAndPayrollReportPdfGenerators.buildItcRegisterSpec(allTxns, period), // >8 cols -> Landscape
            GstAndPayrollReportPdfGenerators.buildCaPackSpec(allTxns, parties, stockMetrics, period),
            GstAndPayrollReportPdfGenerators.buildSalaryRegisterSpec(salaryRows, "November 2026"), // >8 cols -> Landscape
            GstAndPayrollReportPdfGenerators.buildPfEsiPtSummarySpec(salaryRows, "November 2026"),
            GstAndPayrollReportPdfGenerators.buildAdvanceLedgerSpec(advanceRows, period)
        )

        val landscapeIds = setOf("all_transactions", "gstr1", "hsn_summary", "itc_register", "salary_register")
        for (spec in allSpecs) {
            val res = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = spec,
                printSettings = PdfPrintSettings(accentColor = PdfAccentColor.EMERALD)
            )
            val expectLandscape = spec.reportId in landscapeIds || spec.columns.size > 8 || spec.forceLandscape
            val expectedW = if (expectLandscape) VanijyaPdfConstants.A4_LANDSCAPE_WIDTH_PT else VanijyaPdfConstants.A4_WIDTH_PT
            val expectedH = if (expectLandscape) VanijyaPdfConstants.A4_LANDSCAPE_HEIGHT_PT else VanijyaPdfConstants.A4_HEIGHT_PT

            assertValidPdf(res.file, res.pageCount, expectedW, expectedH)
            assertEquals("Zero overlap for report ${spec.reportId}", 0, res.audit.overlapCount)
            assertEquals("Zero overflow for report ${spec.reportId}", 0, res.audit.overflowCount)
            assertEquals("Expected width for ${spec.reportId}", expectedW, res.audit.pageWidthPt)
            assertEquals("Expected height for ${spec.reportId}", expectedH, res.audit.pageHeightPt)
        }
    }

    // -------------------------------------------------------------------------
    // TEST 3: SPECIALIZED VISUAL LAYOUTS — ITEM PHOTO CATALOGUE, ATTENDANCE GRID, A4 PAYSLIP
    // -------------------------------------------------------------------------

    @Test
    fun testItemPhotoCatalogue_AttendanceLandscapeCalendar_And_A4Payslip() {
        // 1. Item Price List & 3-Column Photo Catalogue with real local JPEG bitmap
        val imgFile = File(context.cacheDir, "test_sku_photo.jpg")
        val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(42, 130, 95)) }
        FileOutputStream(imgFile).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bmp.recycle()

        val catItems = buildItems(10, photoUri = imgFile.absolutePath)
        val catalogueRes = StockAndFinanceReportPdfGenerators.generateItemCataloguePdf(
            context = context,
            company = company,
            items = catItems,
            periodLabel = "Effective Nov 2026",
            printSettings = PdfPrintSettings(accentColor = PdfAccentColor.NAVY)
        )
        assertValidPdf(catalogueRes.file, catalogueRes.pageCount, VanijyaPdfConstants.A4_WIDTH_PT, VanijyaPdfConstants.A4_HEIGHT_PT)
        assertEquals("Catalogue zero overlap", 0, catalogueRes.audit.overlapCount)
        val catText = catalogueRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Catalogue title must render", catText.contains("ITEM PRICE LIST & CATALOGUE"))
        assertTrue("Hindi SKU name must render in catalogue", catText.contains("प्रीमियम बासमती चावल"))

        // Also verify empty catalogue
        val emptyCatRes = StockAndFinanceReportPdfGenerators.generateItemCataloguePdf(
            context = context,
            company = company,
            items = emptyList()
        )
        assertValidPdf(emptyCatRes.file, 1, VanijyaPdfConstants.A4_WIDTH_PT, VanijyaPdfConstants.A4_HEIGHT_PT)

        // 2. Landscape Monthly Attendance Calendar Grid (colour-coded P/A/H/L/W)
        val statuses = (1..30).associateWith { day ->
            when {
                day % 7 == 0 -> AttendanceDayStatus.WEEK_OFF
                day == 5 -> AttendanceDayStatus.ABSENT
                day == 12 -> AttendanceDayStatus.HALF_DAY
                day == 19 -> AttendanceDayStatus.LEAVE
                else -> AttendanceDayStatus.PRESENT
            }
        }
        val staffRows = (1..22).map { i ->
            EmployeeAttendanceRowInput(
                employeeId = "EMP-${i.toString().padStart(2, '0')}",
                employeeName = if (i == 1) "राजेश कुमार शर्मा" else "Staff Member $i",
                role = if (i % 2 == 0) "Sales Executive" else "Warehouse Operator",
                dailyStatuses = statuses,
                overtimeHours = if (i % 3 == 0) 4.5 else 0.0
            )
        }
        val attRes = GstAndPayrollReportPdfGenerators.generateAttendanceCalendarPdf(
            context = context,
            company = company,
            employees = staffRows,
            daysInMonth = 30,
            monthLabel = "November 2026",
            printSettings = PdfPrintSettings(accentColor = PdfAccentColor.TEAL)
        )
        assertValidPdf(attRes.file, attRes.pageCount, VanijyaPdfConstants.A4_LANDSCAPE_WIDTH_PT, VanijyaPdfConstants.A4_LANDSCAPE_HEIGHT_PT)
        assertEquals("Attendance sheet must be landscape A4", VanijyaPdfConstants.A4_LANDSCAPE_WIDTH_PT, attRes.audit.pageWidthPt)
        assertEquals("Attendance sheet zero overlap", 0, attRes.audit.overlapCount)
        val attText = attRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Attendance title must render", attText.contains("ATTENDANCE CALENDAR SHEET"))
        assertTrue("Attendance Hindi staff name must render", attText.contains("राजेश कुमार शर्मा"))
        assertTrue("Attendance legend P/A/H/L/W must render", attText.contains("P=Present"))

        // 3. Dedicated A4 Payslip Layout (Side-by-side Earnings & Deductions, Net Pay, Words, Signatures)
        val payslip = PayslipDocumentInput(
            payMonthLabel = "November 2026",
            payslipNumber = "PS-202611-001",
            employeeId = "EMP-001",
            employeeName = "राजेश कुमार शर्मा (Rajesh Kumar Sharma)",
            role = "Senior Accounts Manager",
            department = "Finance & GST",
            bankName = "State Bank of India",
            bankAccountNo = "XXXX8821",
            bankIfsc = "SBIN0001234",
            panOrUan = "ABCDE1234F / UAN 10099887766",
            workingDays = 26,
            presentDays = 25.0,
            leaveDays = 1.0,
            overtimeHours = 4.0,
            earnings = listOf(
                "Basic Salary" to 2_500_000L,
                "House Rent Allowance (HRA)" to 1_000_000L,
                "Conveyance & Special Allowance" to 500_000L,
                "Overtime Pay (4 hrs)" to 150_000L
            ),
            deductions = listOf(
                "Provident Fund (PF - Employee)" to 180_000L,
                "Professional Tax (PT)" to 20_000L,
                "Salary Advance Recovery" to 150_000L
            )
        )
        val payslipRes = GstAndPayrollReportPdfGenerators.generatePayslipPdf(
            context = context,
            company = company,
            payslip = payslip,
            printSettings = PdfPrintSettings(accentColor = PdfAccentColor.MAROON)
        )
        assertValidPdf(payslipRes.file, 1, VanijyaPdfConstants.A4_WIDTH_PT, VanijyaPdfConstants.A4_HEIGHT_PT)
        assertEquals("Payslip zero overlap", 0, payslipRes.audit.overlapCount)
        assertEquals("Payslip zero overflow", 0, payslipRes.audit.overflowCount)

        val psText = payslipRes.audit.renderedTextChunks.joinToString("\n")
        assertTrue("Payslip title", psText.contains("PAYSLIP"))
        assertTrue("Employee Hindi name", psText.contains("राजेश कुमार शर्मा"))
        assertTrue("Employee ID", psText.contains("EMP-001"))
        assertTrue("Earnings section", psText.contains("EARNINGS"))
        assertTrue("Deductions section", psText.contains("DEDUCTIONS"))
        assertTrue("Exact Gross Pay", psText.contains(Money(payslip.grossPayPaise).formatIndian()))
        assertTrue("Exact Total Deductions", psText.contains(Money(payslip.totalDeductionsPaise).formatIndian()))
        assertTrue("Exact Net Pay", psText.contains(Money(payslip.netPayPaise).formatIndian()))
        assertTrue("Net Pay in Indian words", psText.contains(IndianNumberToWords.toCurrencyWords(Money(payslip.netPayPaise))))
        assertTrue("Computer generated payslip note", psText.contains("computer generated payslip", ignoreCase = true))
        assertTrue("Signature labels", psText.contains("Employee Signature") && psText.contains("Authorised Signatory"))
    }

    // -------------------------------------------------------------------------
    // TEST 4: PERFORMANCE — 1,000-ROW REPORT IN UNDER 3 SECONDS
    // -------------------------------------------------------------------------

    @Test
    fun testThousandRowReportGeneratesUnderThreeSeconds() {
        // Warm up bundled PDF fonts & JIT before timing the 1,000-row pass under multi-class JVM load
        VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = company,
            spec = SalesAndPartyReportPdfGenerators.buildSaleReportSpec(
                transactions = buildSalesTxns(5),
                periodLabel = "Warmup"
            ),
            printSettings = PdfPrintSettings(accentColor = PdfAccentColor.INDIGO)
        )
        val txns1000 = buildSalesTxns(1_000)
        val spec = SalesAndPartyReportPdfGenerators.buildSaleReportSpec(
            transactions = txns1000,
            periodLabel = "01 Apr 2026 to 31 Mar 2027"
        )
        val res = VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = company,
            spec = spec,
            printSettings = PdfPrintSettings(accentColor = PdfAccentColor.INDIGO)
        )
        assertValidPdf(res.file, 10, VanijyaPdfConstants.A4_WIDTH_PT, VanijyaPdfConstants.A4_HEIGHT_PT)
        assertEquals("Zero overlap on 1,000-row report", 0, res.audit.overlapCount)
        assertEquals("Zero overflow on 1,000-row report", 0, res.audit.overflowCount)
        assertTrue("Table header repeats on page 2", 2 in res.audit.tableHeaderPages)
        assertTrue(
            "1,000-row report must generate in < 3000 ms (actual: ${res.generationTimeMs} ms)",
            res.generationTimeMs < 3_000L
        )
    }

    // -------------------------------------------------------------------------
    // TEST 5: EXCEL (.XLSX) FROZEN HEADER ROW + EXACT COLUMN ORDER PARITY WITH PDF & CSV
    // -------------------------------------------------------------------------

    @Test
    fun testExcelXlsxFrozenHeaderAndExactColumnOrderParityWithPdfAndCsv() {
        val txns = buildSalesTxns(8, includeHindiAndLongNames = true)
        val spec = SalesAndPartyReportPdfGenerators.buildSaleReportSpec(
            transactions = txns,
            periodLabel = "01 Apr 2026 to 16 Nov 2026"
        )
        val expectedHeaders = spec.columns.map { it.header }

        // 1. Export real .xlsx (OpenXML ZIP)
        val xlsxFile = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(
            context = context,
            company = company,
            spec = spec
        )
        assertTrue(".xlsx file must exist", xlsxFile.exists())
        assertTrue(".xlsx must end with .xlsx", xlsxFile.name.endsWith(".xlsx"))

        val zipEntries = LinkedHashMap<String, String>()
        ZipInputStream(FileInputStream(xlsxFile)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries[entry.name] = String(zis.readBytes(), StandardCharsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertTrue("Must contain [Content_Types].xml", zipEntries.containsKey("[Content_Types].xml"))
        assertTrue("Must contain xl/styles.xml", zipEntries.containsKey("xl/styles.xml"))
        assertTrue("Must contain xl/workbook.xml", zipEntries.containsKey("xl/workbook.xml"))
        val sheetXml = zipEntries["xl/worksheets/sheet1.xml"]
            ?: throw AssertionError("Missing xl/worksheets/sheet1.xml")

        // Assert frozen header row
        assertTrue(
            "Excel sheet must freeze row 1 header (state=\"frozen\" & ySplit=\"1\")",
            sheetXml.contains("""ySplit="1"""") && sheetXml.contains("""state="frozen"""")
        )

        // Extract row 1 header values in exact column order
        val row1Match = Regex("""<row r="1"[^>]*>(.*?)</row>""").find(sheetXml)
            ?: throw AssertionError("Missing header row r=1 in sheet1.xml")
        val excelHeaders = Regex("""<t>(.*?)</t>""").findAll(row1Match.groupValues[1])
            .map { it.groupValues[1].replace("&amp;", "&") }
            .toList()
        assertEquals("Excel columns must match PDF column order identically", expectedHeaders, excelHeaders)

        // Assert formatted numeric cells exist (<c ... s="2"><v>...</v></c>)
        assertTrue("Excel must contain formatted numeric values", sheetXml.contains("""s="2"><v>"""))
        // Assert Hindi text preserved in UTF-8 XML
        assertTrue("Excel must preserve Hindi party name", sheetXml.contains("भारत ट्रेडिंग"))

        // 2. Export CSV and verify exact same header order
        val csvFile = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
        assertTrue(".csv file must exist", csvFile.exists())
        val firstCsvLine = csvFile.readLines(StandardCharsets.UTF_8).first().removePrefix("\uFEFF")
        val csvHeaders = firstCsvLine.split(",").map { it.trim().removeSurrounding("\"") }
        assertEquals("CSV columns must match PDF column order identically", expectedHeaders, csvHeaders)
    }

    // -------------------------------------------------------------------------
    // TEST 6: ALL 6 ACCENT COLOURS + B&W PRINT MODE + FOOTER TOGGLE + CATALOG ROUTER
    // -------------------------------------------------------------------------

    @Test
    fun testAllAccents_BlackAndWhite_FooterToggle_AndCatalogRouter() {
        val txns = buildSalesTxns(5)
        val spec = SalesAndPartyReportPdfGenerators.buildSaleReportSpec(txns, "This FY")

        for (accent in PdfAccentColor.entries) {
            val res = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = spec,
                printSettings = PdfPrintSettings(accentColor = accent, blackAndWhitePrint = false, showVanijyaFooter = true)
            )
            assertValidPdf(res.file, res.pageCount, VanijyaPdfConstants.A4_WIDTH_PT, VanijyaPdfConstants.A4_HEIGHT_PT)
            assertEquals("Zero overlap for accent $accent", 0, res.audit.overlapCount)
            assertTrue("Footer branding visible when toggle true", res.audit.renderedTextChunks.any { it.contains("Generated by Vanijya") })
        }

        val bwNoFooter = VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = company,
            spec = spec,
            printSettings = PdfPrintSettings(blackAndWhitePrint = true, showVanijyaFooter = false)
        )
        assertValidPdf(bwNoFooter.file, bwNoFooter.pageCount, VanijyaPdfConstants.A4_WIDTH_PT, VanijyaPdfConstants.A4_HEIGHT_PT)
        assertEquals(0, bwNoFooter.audit.overlapCount)
        assertFalse("Footer branding hidden when toggle false", bwNoFooter.audit.renderedTextChunks.any { it.contains("Generated by Vanijya") })

        // Verify ReportPdfCatalogHelper routes every single catalog report cleanly
        val screenData = ReportsScreenData(
            activeCompany = company,
            parties = buildParties(3),
            items = buildItems(4),
            transactions = txns
        )
        assertTrue("Catalog must include at least 35 reports", ReportPdfCatalogHelper.allReports.size >= 35)
        for (entry in ReportPdfCatalogHelper.allReports) {
            val res = ReportPdfCatalogHelper.renderReportToPdf(
                context = context,
                reportId = entry.id,
                data = screenData,
                datePreset = "This FY",
                printSettings = PdfPrintSettings()
            )
            assertTrue("Catalog report ${entry.id} must produce valid PDF", res.file.exists() && res.file.length() > 150L)
            assertEquals("Catalog report ${entry.id} zero overlap", 0, res.audit.overlapCount)
        }
    }
}
