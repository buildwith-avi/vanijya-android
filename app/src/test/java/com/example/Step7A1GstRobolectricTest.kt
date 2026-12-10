package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GstExportLogEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.GstConstants
import com.example.core.model.GstHeadAmounts
import com.example.core.model.GstPeriod
import com.example.core.model.GstPeriodHelper
import com.example.core.model.GstSupplyType
import com.example.core.model.GstTaxCategory
import com.example.core.model.GstTaxPayableCalculator
import com.example.core.model.GstValidationSeverity
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step7A1GstEngine
import com.example.core.model.Validators
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.Step7A1GstExportEngine
import com.example.core.pdf.Step7A1GstReportPdfGenerators
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.feature.gst.GstHubProps
import com.example.feature.gst.GstHubScreen
import com.example.feature.gst.GstScreenData
import com.example.feature.gst.GstSubView
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step7A1GstRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_gst_7a1"

    private fun dateMs(year: Int, month1Based: Int, day: Int): Long = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1Based - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 11)
        set(Calendar.MINUTE, 30)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = companyId,
        companyId = companyId,
        businessName = "Shree Ganesh Traders",
        legalName = "Shree Ganesh Traders Pvt. Ltd.",
        ownerName = "Ramesh Sharma",
        gstin = "27AABCS1429B1Z5",
        pan = "AABCS1429B",
        stateCode = "27",
        stateName = "Maharashtra",
        address = "Plot 42, Market Yard, Pune 411037",
        phone = "+91 98765 43210",
        email = "accounts@shreeganesh.in",
        gstMode = "REGULAR_GST",
        createdAt = dateMs(2026, 4, 1),
        updatedAt = dateMs(2026, 4, 1)
    )

    private fun validGstinWithChecksum(first14: String): String {
        val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        var sum = 0
        for (i in 0 until 14) {
            val codePoint = alphabet.indexOf(first14[i])
            val factor = if (i % 2 == 0) 1 else 2
            val product = codePoint * factor
            sum += (product / 36) + (product % 36)
        }
        val checkCode = (36 - (sum % 36)) % 36
        return first14 + alphabet[checkCode]
    }

    private fun sampleSetting(company: CompanyEntity = sampleCompany()): GstSettingEntity =
        GstConstants.defaultSetting(companyId, company).copy(
            gstin = validGstinWithChecksum("27AABCS1429B1Z"),
            stateCode = "27",
            stateName = "Maharashtra",
            registrationType = GstConstants.REG_REGULAR,
            filingFrequency = GstConstants.FREQ_MONTHLY,
            turnoverBracket = GstConstants.TURNOVER_UP_TO_5CR,
            hsnDigitsUpTo5Cr = 4,
            hsnDigitsAbove5Cr = 6,
            b2clThresholdPaise = 25_000_000L // ₹2,50,000
        )

    private data class SampleMonthBundle(
        val period: GstPeriod,
        val setting: GstSettingEntity,
        val company: CompanyEntity,
        val txns: List<TxnEntity>,
        val lines: List<TxnLineEntity>,
        val links: List<TxnLinkEntity>,
        val payments: List<PaymentEntity>,
        val expenses: List<ExpenseEntity>
    )

    /**
     * Hand-calculated sample month: October 2026
     * 1. INV-001 (B2B Intra-state MH, valid MH GSTIN): ₹1,00,000 taxable @ 18% -> CGST ₹9,000, SGST ₹9,000, Grand ₹1,18,000, HSN 8471
     * 2. INV-002 (B2B Inter-state GJ, valid GJ GSTIN): ₹50,000 taxable @ 12% -> IGST ₹6,000, Grand ₹56,000, HSN 8517
     * 3. INV-003 (B2CL Inter-state KA, Unregistered, > ₹2.5L): ₹3,00,000 taxable @ 18% -> IGST ₹54,000, Grand ₹3,54,000, HSN 8471
     * 4. INV-004 (B2CS Intra-state MH, Unregistered): ₹20,000 taxable @ 5% -> CGST ₹500, SGST ₹500, Grand ₹21,000, HSN 6109
     * 5. INV-005 (Export WPAY): ₹80,000 taxable @ 18% -> IGST ₹14,400, Grand ₹94,400, HSN 8471
     * 6. INV-006 (Bill of Supply / Nil-Exempt Intra-state Unreg): ₹10,000 exempt @ 0%, Grand ₹10,000, HSN 1006
     * 7. CN-001 (Credit Note linked to INV-001, Registered MH): ₹10,000 taxable @ 18% -> CGST ₹900, SGST ₹900, Grand ₹11,800, HSN 8471
     * 8. PUR-001 (Purchase Intra-state, Eligible ITC): ₹60,000 taxable @ 18% -> CGST ₹5,400, SGST ₹5,400, Grand ₹70,800
     * 9. PUR-002 (Purchase Inter-state, Ineligible ITC): ₹20,000 taxable @ 18% -> IGST ₹3,600, Grand ₹23,600
     * 10. PUR-003 (Purchase Inter-state RCM): ₹10,000 taxable @ 5% -> IGST ₹500, Grand ₹10,500
     * 11. EXP-001 (GST Expense Intra-state, Eligible ITC): ₹10,000 taxable @ 18% -> CGST ₹900, SGST ₹900, Total ₹11,800
     * 12. PAY-ADV-1 (Advance Receipt): ₹15,000 unallocated advance
     */
    private fun buildHandCalculatedSampleMonth(): SampleMonthBundle {
        val period = GstPeriodHelper.monthlyPeriod(2026, 10)
        val supplierGstin = validGstinWithChecksum("27AABCS1429B1Z")
        val custMhGstin = validGstinWithChecksum("27AACCM9988K1Z")
        val custGjGstin = validGstinWithChecksum("24AADCG1234F1Z")
        val supMhGstin = validGstinWithChecksum("27AAECS7766L1Z")
        val supDlGstin = validGstinWithChecksum("07AAECD4455M1Z")

        val company = sampleCompany().copy(gstin = supplierGstin)
        val setting = sampleSetting(company)

        val inv1 = TxnEntity(
            id = "txn_inv_1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-001", txnDate = dateMs(2026, 10, 2), partyId = "p_mh",
            partyName = "Apex Pune Distributors", partyGstin = custMhGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTRA_STATE.name, classification = "B2B",
            taxableSubtotalPaise = 10_000_000L, cgstTotalPaise = 900_000L, sgstTotalPaise = 900_000L,
            totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L
        )
        val inv1Line = TxnLineEntity(
            id = "l_inv_1", companyId = companyId, txnId = inv1.id, lineIndex = 0,
            itemName = "Industrial Barcode Scanner", hsnSacCode = "8471", qty = 10L, unit = "PCS",
            unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 10_000_000L,
            cgstPaise = 900_000L, sgstPaise = 900_000L, lineTotalPaise = 11_800_000L
        )

        val inv2 = TxnEntity(
            id = "txn_inv_2", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-002", txnDate = dateMs(2026, 10, 5), partyId = "p_gj",
            partyName = "Surat Retail Mart", partyGstin = custGjGstin,
            placeOfSupplyStateCode = "24", placeOfSupplyStateName = "Gujarat",
            supplyType = GstSupplyType.INTER_STATE.name, classification = "B2B",
            taxableSubtotalPaise = 5_000_000L, igstTotalPaise = 600_000L,
            totalTaxPaise = 600_000L, grandTotalPaise = 5_600_000L
        )
        val inv2Line = TxnLineEntity(
            id = "l_inv_2", companyId = companyId, txnId = inv2.id, lineIndex = 0,
            itemName = "Thermal Receipt Printer", hsnSacCode = "8517", qty = 5L, unit = "PCS",
            unitPricePaise = 1_000_000L, taxRateBps = 1200, taxablePaise = 5_000_000L,
            igstPaise = 600_000L, lineTotalPaise = 5_600_000L
        )

        val inv3 = TxnEntity(
            id = "txn_inv_3", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-003", txnDate = dateMs(2026, 10, 8), partyId = "p_ka_unreg",
            partyName = "Bengaluru Walk-in Bulk Buyer", partyGstin = "",
            placeOfSupplyStateCode = "29", placeOfSupplyStateName = "Karnataka",
            supplyType = GstSupplyType.INTER_STATE.name, classification = "B2CL",
            taxableSubtotalPaise = 30_000_000L, igstTotalPaise = 5_400_000L,
            totalTaxPaise = 5_400_000L, grandTotalPaise = 35_400_000L
        )
        val inv3Line = TxnLineEntity(
            id = "l_inv_3", companyId = companyId, txnId = inv3.id, lineIndex = 0,
            itemName = "Industrial Barcode Scanner", hsnSacCode = "8471", qty = 30L, unit = "PCS",
            unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 30_000_000L,
            igstPaise = 5_400_000L, lineTotalPaise = 35_400_000L
        )

        val inv4 = TxnEntity(
            id = "txn_inv_4", companyId = companyId, docType = SalesDocTypes.CASH_SALE,
            docNumber = "INV-004", txnDate = dateMs(2026, 10, 10), partyId = "p_walkin",
            partyName = "Cash Counter", partyGstin = "",
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTRA_STATE.name, classification = "B2CS",
            taxableSubtotalPaise = 2_000_000L, cgstTotalPaise = 50_000L, sgstTotalPaise = 50_000L,
            totalTaxPaise = 100_000L, grandTotalPaise = 2_100_000L
        )
        val inv4Line = TxnLineEntity(
            id = "l_inv_4", companyId = companyId, txnId = inv4.id, lineIndex = 0,
            itemName = "Cotton Work Apron", hsnSacCode = "6109", qty = 20L, unit = "PCS",
            unitPricePaise = 100_000L, taxRateBps = 500, taxablePaise = 2_000_000L,
            cgstPaise = 50_000L, sgstPaise = 50_000L, lineTotalPaise = 2_100_000L
        )

        val inv5 = TxnEntity(
            id = "txn_inv_5", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-005", txnDate = dateMs(2026, 10, 12), partyId = "p_exp",
            partyName = "Dubai Logistics LLC", partyGstin = "",
            placeOfSupplyStateCode = "97", placeOfSupplyStateName = "Other Territory",
            supplyType = GstSupplyType.EXPORT_WITH_TAX.name, classification = "EXPORT",
            supplierBillNo = "SB-9921", supplierBillDate = dateMs(2026, 10, 12),
            taxableSubtotalPaise = 8_000_000L, igstTotalPaise = 1_440_000L,
            totalTaxPaise = 1_440_000L, grandTotalPaise = 9_440_000L
        )
        val inv5Line = TxnLineEntity(
            id = "l_inv_5", companyId = companyId, txnId = inv5.id, lineIndex = 0,
            itemName = "Industrial Barcode Scanner", hsnSacCode = "8471", qty = 8L, unit = "PCS",
            unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 8_000_000L,
            igstPaise = 1_440_000L, lineTotalPaise = 9_440_000L
        )

        val inv6 = TxnEntity(
            id = "txn_inv_6", companyId = companyId, docType = SalesDocTypes.BILL_OF_SUPPLY,
            docNumber = "INV-006", txnDate = dateMs(2026, 10, 14), partyId = "p_nil",
            partyName = "Local Grocery", partyGstin = "",
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTRA_STATE.name, classification = "NIL_EXEMPT",
            taxableSubtotalPaise = 1_000_000L, totalTaxPaise = 0L, grandTotalPaise = 1_000_000L
        )
        val inv6Line = TxnLineEntity(
            id = "l_inv_6", companyId = companyId, txnId = inv6.id, lineIndex = 0,
            itemName = "Unbranded Basmati Rice", hsnSacCode = "1006", qty = 100L, unit = "KGS",
            unitPricePaise = 10_000L, taxCategory = GstTaxCategory.EXEMPT.name, taxRateBps = 0,
            taxablePaise = 1_000_000L, lineTotalPaise = 1_000_000L
        )

        val cn1 = TxnEntity(
            id = "txn_cn_1", companyId = companyId, docType = SalesDocTypes.CREDIT_NOTE,
            docNumber = "CN-001", txnDate = dateMs(2026, 10, 15), partyId = "p_mh",
            partyName = "Apex Pune Distributors", partyGstin = custMhGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTRA_STATE.name, classification = "B2B",
            taxableSubtotalPaise = 1_000_000L, cgstTotalPaise = 90_000L, sgstTotalPaise = 90_000L,
            totalTaxPaise = 180_000L, grandTotalPaise = 1_180_000L
        )
        val cn1Line = TxnLineEntity(
            id = "l_cn_1", companyId = companyId, txnId = cn1.id, lineIndex = 0,
            itemName = "Industrial Barcode Scanner", hsnSacCode = "8471", qty = 1L, unit = "PCS",
            unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 1_000_000L,
            cgstPaise = 90_000L, sgstPaise = 90_000L, lineTotalPaise = 1_180_000L
        )
        val cn1Link = TxnLinkEntity(
            id = "lnk_cn_1", companyId = companyId,
            sourceTxnId = cn1.id, sourceDocType = SalesDocTypes.CREDIT_NOTE, sourceDocNumber = cn1.docNumber,
            targetTxnId = inv1.id, targetDocType = SalesDocTypes.TAX_INVOICE, targetDocNumber = inv1.docNumber,
            relationship = "RETURN_OF"
        )

        val pur1 = TxnEntity(
            id = "txn_pur_1", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PUR-001", txnDate = dateMs(2026, 10, 6), partyId = "s_mh",
            partyName = "Western Hardware Wholesale", partyGstin = supMhGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTRA_STATE.name, itcEligible = true,
            taxableSubtotalPaise = 6_000_000L, cgstTotalPaise = 540_000L, sgstTotalPaise = 540_000L,
            totalTaxPaise = 1_080_000L, grandTotalPaise = 7_080_000L
        )
        val pur1Line = TxnLineEntity(
            id = "l_pur_1", companyId = companyId, txnId = pur1.id, lineIndex = 0,
            itemName = "Scanner Modules", hsnSacCode = "8471", qty = 10L, unit = "PCS",
            unitPricePaise = 600_000L, taxRateBps = 1800, taxablePaise = 6_000_000L,
            cgstPaise = 540_000L, sgstPaise = 540_000L, lineTotalPaise = 7_080_000L, itcEligible = true
        )

        val pur2 = TxnEntity(
            id = "txn_pur_2", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PUR-002", txnDate = dateMs(2026, 10, 9), partyId = "s_dl",
            partyName = "Delhi Office Decor", partyGstin = supDlGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTER_STATE.name, itcEligible = false,
            taxableSubtotalPaise = 2_000_000L, igstTotalPaise = 360_000L,
            totalTaxPaise = 360_000L, grandTotalPaise = 2_360_000L
        )
        val pur2Line = TxnLineEntity(
            id = "l_pur_2", companyId = companyId, txnId = pur2.id, lineIndex = 0,
            itemName = "Blocked Sec 17(5) Catering", hsnSacCode = "9963", qty = 1L, unit = "NOS",
            unitPricePaise = 2_000_000L, taxRateBps = 1800, taxablePaise = 2_000_000L,
            igstPaise = 360_000L, lineTotalPaise = 2_360_000L, itcEligible = false
        )

        val pur3 = TxnEntity(
            id = "txn_pur_3", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PUR-003", txnDate = dateMs(2026, 10, 11), partyId = "s_gta",
            partyName = "National Road Freight GTA", partyGstin = "",
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTER_STATE.name, isReverseCharge = true, itcEligible = true,
            taxableSubtotalPaise = 1_000_000L, igstTotalPaise = 50_000L,
            totalTaxPaise = 50_000L, grandTotalPaise = 1_050_000L
        )
        val pur3Line = TxnLineEntity(
            id = "l_pur_3", companyId = companyId, txnId = pur3.id, lineIndex = 0,
            itemName = "GTA Transport Freight", hsnSacCode = "9965", qty = 1L, unit = "NOS",
            unitPricePaise = 1_000_000L, taxRateBps = 500, taxablePaise = 1_000_000L,
            igstPaise = 50_000L, lineTotalPaise = 1_050_000L, itcEligible = true
        )

        val exp1 = ExpenseEntity(
            id = "exp_1", companyId = companyId, expenseNumber = "EXP-001",
            categoryId = "cat_rent", categoryName = "Office Rent",
            expenseDate = dateMs(2026, 10, 7), amountPaise = 1_180_000L,
            paymentMode = "BANK", vendorName = "Pune Business Park",
            isGstEnabled = true, vendorGstin = supMhGstin, billNumber = "RENT-OCT-26",
            gstRateBps = 1800, taxablePaise = 1_000_000L,
            cgstPaise = 90_000L, sgstPaise = 90_000L, igstPaise = 0L, gstTotalPaise = 180_000L,
            itcEligible = true
        )

        val advPay = PaymentEntity(
            id = "pay_adv_1", companyId = companyId, paymentNumber = "RCP-001",
            paymentType = SalesDocTypes.PAYMENT_IN, paymentDate = dateMs(2026, 10, 18),
            partyId = "p_mh", partyName = "Apex Pune Distributors",
            totalAmountPaise = 1_500_000L, unallocatedAdvancePaise = 1_500_000L,
            primaryMode = "UPI", notes = "Advance for Nov order"
        )

        return SampleMonthBundle(
            period = period,
            setting = setting,
            company = company,
            txns = listOf(inv1, inv2, inv3, inv4, inv5, inv6, cn1, pur1, pur2, pur3),
            lines = listOf(inv1Line, inv2Line, inv3Line, inv4Line, inv5Line, inv6Line, cn1Line, pur1Line, pur2Line, pur3Line),
            links = listOf(cn1Link),
            payments = listOf(advPay),
            expenses = listOf(exp1)
        )
    }

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // TEST 1: Hand-Calculated Sample Month — GSTR-1, Split HSN 12-B2B & 12-B2C, GSTR-3B & CMP-08
    // -------------------------------------------------------------------------
    @Test
    fun handCalculatedMonth_gstr1Tables_splitHsnReconciliation_gstr3b_andCmp08() {
        val b = buildHandCalculatedSampleMonth()
        val g1 = Step7A1GstEngine.computeGstr1(
            period = b.period,
            setting = b.setting,
            allTransactions = b.txns,
            allTxnLines = b.lines,
            allTxnTaxLines = emptyList(),
            allTxnLinks = b.links,
            allPayments = b.payments
        )

        // Table 4 B2B: 2 parties (MH ₹1,00,000 + GJ ₹50,000 = ₹1,50,000 taxable)
        assertEquals(2, g1.table4B2bGroups.size)
        assertEquals(15_000_000L, g1.table4B2bGroups.sumOf { it.totalTaxablePaise })
        assertEquals(900_000L, g1.table4B2bGroups.sumOf { it.totalCgstPaise })
        assertEquals(900_000L, g1.table4B2bGroups.sumOf { it.totalSgstPaise })
        assertEquals(600_000L, g1.table4B2bGroups.sumOf { it.totalIgstPaise })

        // Table 5 B2CL: 1 invoice ₹3,00,000 taxable, IGST ₹54,000
        assertEquals(1, g1.table5B2clRows.size)
        assertEquals(30_000_000L, g1.table5B2clRows.sumOf { it.taxablePaise })
        assertEquals(5_400_000L, g1.table5B2clRows.sumOf { it.igstPaise })

        // Table 6 Exports: 1 invoice ₹80,000 taxable, IGST ₹14,400
        assertEquals(1, g1.table6ExportRows.size)
        assertEquals("WPAY", g1.table6ExportRows.first().exportType)
        assertEquals(8_000_000L, g1.table6ExportRows.sumOf { it.taxablePaise })
        assertEquals(1_440_000L, g1.table6ExportRows.sumOf { it.igstPaise })

        // Table 7 B2CS: ₹20,000 taxable, CGST ₹500, SGST ₹500
        assertEquals(1, g1.table7B2csRows.size)
        assertEquals(2_000_000L, g1.table7B2csRows.sumOf { it.taxablePaise })
        assertEquals(50_000L, g1.table7B2csRows.sumOf { it.cgstPaise })

        // Table 8 Nil/Exempt: ₹10,000 exempt intra-state unregistered
        val intraUnreg = g1.table8NilExemptRows.first { it.bucketCode == "INTRA_UNREG" }
        assertEquals(1_000_000L, intraUnreg.exemptPaise)

        // Table 9B CDNR: 1 credit note linked to INV-001 (₹10,000 taxable, ₹1,800 tax)
        assertEquals(1, g1.table9bCdnrRows.size)
        assertEquals("INV-001", g1.table9bCdnrRows.first().originalInvoiceNo)
        assertEquals(1_000_000L, g1.table9bCdnrRows.first().taxablePaise)

        // Table 11 Advances: ₹15,000 received
        assertEquals(1, g1.table11AdvanceRows.size)
        assertEquals(1_500_000L, g1.table11AdvanceRows.first().grossAdvancePaise)

        // Table 12 HSN Summary MUST BE SPLIT into B2B and B2C and RECONCILED with outward tables!
        // B2B HSN: INV-001 (+1L) - CN-001 (-10k) + INV-005 (+80k) = 1.70L (HSN 8471) + INV-002 (50k, HSN 8517) = ₹2,20,000
        // B2C HSN: INV-003 (3L, HSN 8471) + INV-004 (20k, HSN 6109) + INV-006 (10k, HSN 1006) = ₹3,30,000
        assertTrue("Table 12-B2B must not be empty", g1.table12HsnB2bRows.isNotEmpty())
        assertTrue("Table 12-B2C must not be empty", g1.table12HsnB2cRows.isNotEmpty())
        assertEquals(22_000_000L, g1.table12HsnB2bRows.sumOf { it.taxablePaise })
        assertEquals(33_000_000L, g1.table12HsnB2cRows.sumOf { it.taxablePaise })
        assertTrue("Table 12 HSN must reconcile with outward tables", g1.table12Reconciliation.isReconciled)
        assertEquals(55_000_000L, g1.table12Reconciliation.tablesNetTaxablePaise)

        // Table 13 Documents Issued: series captured cleanly
        assertTrue(g1.table13DocSeriesRows.any { it.natureOfDocument.contains("Invoice", ignoreCase = true) && it.totalIssued >= 5 })
        assertTrue(g1.table13DocSeriesRows.any { it.natureOfDocument.contains("Credit", ignoreCase = true) && it.totalIssued == 1 })

        // GSTR-3B verification
        val g3b = Step7A1GstEngine.computeGstr3b(
            period = b.period,
            setting = b.setting,
            allTransactions = b.txns,
            allTxnLines = b.lines,
            allTxnTaxLines = emptyList(),
            allTxnLinks = b.links,
            allExpenses = b.expenses
        )
        // 3.1(a) Outward taxable (excl zero-rated export): 1L + 50k + 3L + 20k - 10k CN = ₹4,60,000
        val row31a = g3b.table31Rows.first { it.code == "3.1(a)" }
        assertEquals(46_000_000L, row31a.taxablePaise)
        assertEquals(860_000L, row31a.cgstPaise) // 900k + 50k - 90k
        assertEquals(860_000L, row31a.sgstPaise)
        assertEquals(6_000_000L, row31a.igstPaise) // 600k + 5400k

        // 3.1(b) Zero-rated export: ₹80,000, IGST ₹14,400
        val row31b = g3b.table31Rows.first { it.code == "3.1(b)" }
        assertEquals(8_000_000L, row31b.taxablePaise)
        assertEquals(1_440_000L, row31b.igstPaise)

        // 3.1(c) Nil/Exempt: ₹10,000
        val row31c = g3b.table31Rows.first { it.code == "3.1(c)" }
        assertEquals(1_000_000L, row31c.taxablePaise)

        // 3.1(d) Inward RCM: ₹10,000, IGST ₹500
        val row31d = g3b.table31Rows.first { it.code == "3.1(d)" }
        assertEquals(1_000_000L, row31d.taxablePaise)
        assertEquals(50_000L, row31d.igstPaise)

        // Table 4 ITC: Eligible from PUR-001 (CGST 540k, SGST 540k) + EXP-001 (CGST 90k, SGST 90k) + RCM (IGST 50k)
        // Ineligible from PUR-002 (IGST 360k) must NOT reduce net ITC!
        val netItcRow = g3b.table4ItcRows.first { it.code == "4(C)" }
        assertEquals(630_000L, netItcRow.cgstPaise)
        assertEquals(630_000L, netItcRow.sgstPaise)
        assertEquals(50_000L, netItcRow.igstPaise)

        // Validation on clean sample month must have 0 errors!
        val validation = Step7A1GstEngine.validateForExport(
            period = b.period,
            setting = b.setting,
            gstr1 = g1,
            periodTransactions = b.txns,
            allTransactions = b.txns,
            allTxnLines = b.lines,
            allTxnLinks = b.links
        )
        assertEquals("Clean hand-calculated sample month must have 0 errors: ${validation.issues}", 0, validation.errorCount)

        // CMP-08 for Composition taxpayer (1% composition rate on outward turnover + RCM)
        val q3 = GstPeriodHelper.quarterlyPeriod(2026, 3)
        val compSetting = b.setting.copy(
            registrationType = GstConstants.REG_COMPOSITION,
            compositionRateBps = 100 // 1.00%
        )
        val cmp08 = Step7A1GstEngine.computeCmp08(q3, compSetting, b.txns)
        assertTrue("CMP-08 outward turnover must be positive", cmp08.outwardTaxableTurnoverPaise > 0L)
        assertEquals(cmp08.outwardTaxableTurnoverPaise / 100L, cmp08.cgstPayablePaise + cmp08.sgstPayablePaise)
        assertEquals(50_000L, cmp08.igstRcmPayablePaise)
        assertEquals(cmp08.cgstPayablePaise + cmp08.sgstPayablePaise + cmp08.igstRcmPayablePaise, cmp08.totalTaxPayablePaise)
    }

    // -------------------------------------------------------------------------
    // TEST 2: Pre-Export Validation Engine Catches Every Broken Record
    // -------------------------------------------------------------------------
    @Test
    fun preExportValidation_catchesAllBrokenRecords() {
        val period = GstPeriodHelper.monthlyPeriod(2026, 10)
        // Broken business GSTIN + >5Cr bracket requiring 6-digit HSN
        val brokenSetting = sampleSetting().copy(
            gstin = "27BADGSTIN00000",
            turnoverBracket = GstConstants.TURNOVER_ABOVE_5CR,
            hsnDigitsAbove5Cr = 6
        )

        val validGjGstin = validGstinWithChecksum("24AADCG1234F1Z")

        val txns = listOf(
            // 1. Missing B2B GSTIN + missing HSN + missing UQC + tax mismatch
            TxnEntity(
                id = "bad_1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-001", txnDate = dateMs(2026, 10, 2),
                partyName = "No GSTIN Corp", partyGstin = "",
                placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                classification = "B2B", taxableSubtotalPaise = 1_000_000L,
                cgstTotalPaise = 50_000L, sgstTotalPaise = 50_000L,
                totalTaxPaise = 100_000L, grandTotalPaise = 1_100_000L
            ),
            // 2. Duplicate invoice number INV-001 + invalid customer GSTIN checksum
            TxnEntity(
                id = "bad_2", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-001", txnDate = dateMs(2026, 10, 3),
                partyName = "Bad Checksum Ltd", partyGstin = "27AACCM9988K1Z0",
                placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                classification = "B2B", taxableSubtotalPaise = 1_000_000L,
                cgstTotalPaise = 90_000L, sgstTotalPaise = 90_000L,
                totalTaxPaise = 180_000L, grandTotalPaise = 1_180_000L
            ),
            // 3. GSTIN state prefix (24) != POS (27) + short HSN (4 digits when 6 required) + numbering gap (jumps to INV-005)
            TxnEntity(
                id = "bad_3", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-005", txnDate = dateMs(2026, 10, 5),
                partyName = "Gujarat Mismatch", partyGstin = validGjGstin,
                placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                classification = "B2B", taxableSubtotalPaise = 1_000_000L,
                cgstTotalPaise = 90_000L, sgstTotalPaise = 90_000L,
                totalTaxPaise = 180_000L, grandTotalPaise = 1_180_000L
            ),
            // 4. B2CL classification mismatch (inter-state unregistered > ₹2.5L marked B2CS)
            TxnEntity(
                id = "bad_4", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-006", txnDate = dateMs(2026, 10, 6),
                partyName = "Big Unreg Inter", partyGstin = "",
                placeOfSupplyStateCode = "29", placeOfSupplyStateName = "Karnataka",
                supplyType = GstSupplyType.INTER_STATE.name, classification = "B2CS",
                taxableSubtotalPaise = 30_000_000L, igstTotalPaise = 5_400_000L,
                totalTaxPaise = 5_400_000L, grandTotalPaise = 35_400_000L
            ),
            // 5. Negative / zero invoice value
            TxnEntity(
                id = "bad_5", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-007", txnDate = dateMs(2026, 10, 7),
                partyName = "Zero Buyer", partyGstin = "",
                placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                taxableSubtotalPaise = 0L, grandTotalPaise = -100L
            ),
            // 6. Cancelled invoice
            TxnEntity(
                id = "bad_6", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-008", txnDate = dateMs(2026, 10, 8),
                partyName = "Cancelled Buyer", status = "Cancelled",
                placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                taxableSubtotalPaise = 500_000L, cgstTotalPaise = 45_000L, sgstTotalPaise = 45_000L,
                totalTaxPaise = 90_000L, grandTotalPaise = 590_000L
            ),
            // 7. Unlinked Credit Note (missing original invoice link)
            TxnEntity(
                id = "bad_7", companyId = companyId, docType = SalesDocTypes.CREDIT_NOTE,
                docNumber = "CN-099", txnDate = dateMs(2026, 10, 9),
                partyName = "Orphan Return", partyGstin = validGjGstin,
                placeOfSupplyStateCode = "24", placeOfSupplyStateName = "Gujarat",
                taxableSubtotalPaise = 500_000L, igstTotalPaise = 90_000L,
                totalTaxPaise = 90_000L, grandTotalPaise = 590_000L
            ),
            // 8. Out-of-period invoice passed into period list
            TxnEntity(
                id = "bad_8", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-009", txnDate = dateMs(2026, 9, 15),
                partyName = "Prior Month", partyGstin = "",
                placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                taxableSubtotalPaise = 100_000L, cgstTotalPaise = 9_000L, sgstTotalPaise = 9_000L,
                totalTaxPaise = 18_000L, grandTotalPaise = 118_000L
            )
        )

        val lines = listOf(
            TxnLineEntity(
                id = "bl_1", companyId = companyId, txnId = "bad_1",
                itemName = "Missing HSN & UQC", hsnSacCode = "", unit = "",
                qty = 1L, unitPricePaise = 1_000_000L, taxRateBps = 1800,
                taxablePaise = 1_000_000L, cgstPaise = 50_000L, sgstPaise = 50_000L, // Expected 90k+90k
                lineTotalPaise = 1_100_000L
            ),
            TxnLineEntity(
                id = "bl_3", companyId = companyId, txnId = "bad_3",
                itemName = "Short HSN", hsnSacCode = "8471", unit = "PCS",
                qty = 1L, unitPricePaise = 1_000_000L, taxRateBps = 1800,
                taxablePaise = 1_000_000L, cgstPaise = 90_000L, sgstPaise = 90_000L,
                lineTotalPaise = 1_180_000L
            )
        )

        val g1 = Step7A1GstEngine.computeGstr1(period, brokenSetting, txns, lines, emptyList(), emptyList(), emptyList())
        val summary = Step7A1GstEngine.validateForExport(
            period = period,
            setting = brokenSetting,
            gstr1 = g1,
            periodTransactions = txns,
            allTransactions = txns,
            allTxnLines = lines,
            allTxnLinks = emptyList()
        )

        val codes = summary.issues.map { it.code }.toSet()
        assertTrue("Must flag invalid business GSTIN ($codes)", codes.contains("SUPPLIER_GSTIN_INVALID"))
        assertTrue("Must flag missing B2B GSTIN ($codes)", codes.contains("B2B_MISSING_GSTIN"))
        assertTrue("Must flag invalid party GSTIN checksum ($codes)", codes.contains("INVALID_GSTIN"))
        assertTrue("Must flag GSTIN vs POS state mismatch ($codes)", codes.contains("GSTIN_POS_MISMATCH"))
        assertTrue("Must flag missing HSN ($codes)", codes.contains("MISSING_HSN"))
        assertTrue("Must flag short HSN digits ($codes)", codes.contains("HSN_DIGIT_COUNT"))
        assertTrue("Must flag missing UQC ($codes)", codes.contains("MISSING_UQC"))
        assertTrue("Must flag duplicate invoice number ($codes)", codes.contains("DUPLICATE_INVOICE_NO"))
        assertTrue("Must flag invoice numbering gap ($codes)", codes.contains("INVOICE_NUMBER_GAP"))
        assertTrue("Must flag tax math mismatch ($codes)", codes.contains("TAX_MATH_MISMATCH"))
        assertTrue("Must flag B2CL classification mismatch ($codes)", codes.contains("B2CL_CLASSIFICATION_MISMATCH"))
        assertTrue("Must flag zero/negative value ($codes)", codes.contains("NEGATIVE_VALUE"))
        assertTrue("Must flag cancelled doc ($codes)", codes.contains("CANCELLED_DOC_IN_PERIOD"))
        assertTrue("Must flag out-of-period date ($codes)", codes.contains("DATE_OUTSIDE_PERIOD"))
        assertTrue("Must flag unlinked Credit/Debit Note ($codes)", codes.contains("CDN_MISSING_ORIG_INVOICE"))
        assertTrue("Summary must report blocking errors", summary.errorCount >= 6)
        assertTrue("Summary must contain warnings", summary.warningCount >= 1)
    }

    // -------------------------------------------------------------------------
    // TEST 3: Tax Payable Set-Off Order Rules, Carry-Forward ITC & RCM Cash Rule
    // -------------------------------------------------------------------------
    @Test
    fun taxPayableCalculator_setOffOrder_carryForward_andRcmCash() {
        // Output: IGST ₹10,000, CGST ₹10,000, SGST ₹10,000
        // ITC:    IGST ₹25,000, CGST ₹2,000,  SGST ₹6,000
        // RCM:    IGST ₹1,000 (must ALWAYS be paid in cash!)
        val output = GstHeadAmounts(igstPaise = 1_000_000L, cgstPaise = 1_000_000L, sgstPaise = 1_000_000L)
        val itc = GstHeadAmounts(igstPaise = 2_500_000L, cgstPaise = 200_000L, sgstPaise = 600_000L)
        val rcm = GstHeadAmounts(igstPaise = 100_000L)

        // Order A: IGST -> IGST (10k), then CGST (10k -> 0), then SGST (5k -> rem 5k), then SGST ITC (5k used, 1k CF), CGST ITC (2k CF)
        val resA = GstTaxPayableCalculator.compute(output, itc, rcm, GstConstants.SETOFF_IGST_CGST_SGST)
        assertEquals(100_000L, resA.totalNetCashPayablePaise) // Only RCM ₹1,000 in cash
        assertEquals(300_000L, resA.totalCarryForwardItcPaise) // CGST ₹2,000 + SGST ₹1,000 carry-forward
        assertEquals(200_000L, resA.rows.first { it.head == "CGST" }.carryForwardItcPaise)
        assertEquals(100_000L, resA.rows.first { it.head == "SGST" }.carryForwardItcPaise)
        assertTrue("Explanation steps must be human-readable", resA.explanationSteps.isNotEmpty())

        // Order B: IGST -> IGST (10k), then SGST (10k -> 0), then CGST (5k -> rem 5k), CGST ITC (2k -> rem ₹3,000 cash!), SGST ITC (6k CF — CANNOT offset CGST!)
        val resB = GstTaxPayableCalculator.compute(output, itc, rcm, GstConstants.SETOFF_IGST_SGST_CGST)
        assertEquals(300_000L, resB.rows.first { it.head == "CGST" }.netCashPayablePaise) // ₹3,000 cash
        assertEquals(600_000L, resB.rows.first { it.head == "SGST" }.carryForwardItcPaise) // SGST ITC never offsets CGST!
        assertEquals(400_000L, resB.totalNetCashPayablePaise) // ₹3,000 CGST + ₹1,000 RCM
    }

    // -------------------------------------------------------------------------
    // TEST 4: Offline JSON, Excel (.xlsx), CSV Exports & Room v10 DAO Atomicity
    // -------------------------------------------------------------------------
    @Test
    fun offlineExports_jsonExcelCsv_andRoomV10Persistence() = runBlocking {
        val b = buildHandCalculatedSampleMonth()
        val g1 = Step7A1GstEngine.computeGstr1(b.period, b.setting, b.txns, b.lines, emptyList(), b.links, b.payments)
        val g3b = Step7A1GstEngine.computeGstr3b(b.period, b.setting, b.txns, b.lines, emptyList(), b.links, b.expenses)

        // 1. GSTR-1 Offline JSON with schema version stamp & split hsn_b2b / hsn_b2c
        val g1Json = Step7A1GstExportEngine.buildGstr1Json(g1)
        val g1File = File(context.cacheDir, "test_gstr1_oct2026.json")
        Step7A1GstExportEngine.writeJsonFile(context, g1File.name, g1Json, g1File)
        val parsedG1 = JSONObject(g1File.readText(StandardCharsets.UTF_8))
        assertEquals(b.setting.gstin, parsedG1.getString("gstin"))
        assertEquals("102026", parsedG1.getString("fp"))
        assertEquals(b.setting.gstr1SchemaVersion, parsedG1.getString("version"))
        assertEquals(2, parsedG1.getJSONArray("b2b").length())
        assertEquals(1, parsedG1.getJSONArray("b2cl").length())
        assertEquals(1, parsedG1.getJSONArray("exp").length())
        assertEquals(1, parsedG1.getJSONArray("b2cs").length())
        val hsnObj = parsedG1.getJSONObject("hsn")
        assertTrue("GSTR-1 JSON must have separate hsn_b2b array", hsnObj.getJSONArray("hsn_b2b").length() >= 2)
        assertTrue("GSTR-1 JSON must have separate hsn_b2c array", hsnObj.getJSONArray("hsn_b2c").length() >= 2)

        // 2. GSTR-3B Offline JSON
        val g3bJson = Step7A1GstExportEngine.buildGstr3bJson(g3b)
        val g3bFile = File(context.cacheDir, "test_gstr3b_oct2026.json")
        Step7A1GstExportEngine.writeJsonFile(context, g3bFile.name, g3bJson, g3bFile)
        val parsed3b = JSONObject(g3bFile.readText(StandardCharsets.UTF_8))
        assertEquals("102026", parsed3b.getString("ret_period"))
        assertEquals(b.setting.gstr3bSchemaVersion, parsed3b.getString("version"))
        assertEquals(460000.0, parsed3b.getJSONObject("sup_details").getJSONObject("osup_det").getDouble("txval"), 0.01)

        // 3. Excel (.xlsx) & CSV export via shared VanijyaReportSpreadsheetExporter
        val spec = Step7A1GstReportPdfGenerators.buildSplitHsnSummarySpec(g1)
        val xlsxFile = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, b.company, spec)
        val csvFile = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
        assertTrue("Excel file must exist", xlsxFile.exists() && xlsxFile.length() > 300L)
        assertTrue("CSV file must exist and contain HSN", csvFile.exists() && csvFile.readText().contains("8471"))
        val zipEntries = mutableSetOf<String>()
        ZipInputStream(FileInputStream(xlsxFile)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                zipEntries += e.name
                e = zis.nextEntry
            }
        }
        assertTrue("XLSX must contain workbook.xml", zipEntries.contains("xl/workbook.xml"))
        assertTrue("XLSX must contain sheet1.xml", zipEntries.contains("xl/worksheets/sheet1.xml"))

        // 4. Room v10 DAO persistence (atomic company sync, snapshot, export log)
        db.coreDao().upsertCompany(b.company)
        val dao = db.step7A1Dao()
        val updatedGstin = validGstinWithChecksum("27AABCS1429B2Z")
        val savedSetting = b.setting.copy(id = "gst_s_1", gstin = updatedGstin)
        val syncedCompany = b.company.copy(gstin = updatedGstin, stateCode = "27", stateName = "Maharashtra")
        dao.saveGstSettingWithCompanySyncAtomic(savedSetting, syncedCompany, null)

        val storedSettings = dao.observeGstSettings(companyId).first()
        assertEquals(1, storedSettings.size)
        assertEquals(updatedGstin, storedSettings.first().gstin)
        assertEquals(updatedGstin, db.coreDao().getCompaniesNow().first { it.id == companyId }.gstin)

        val snap = GstReturnSnapshotEntity(
            id = "snap_oct26", companyId = companyId, returnType = GstConstants.RETURN_GSTR1,
            periodKey = "2026-10", periodLabel = "October 2026",
            status = GstConstants.STATUS_FILED, arn = "AA2710261234567",
            filedDateMs = dateMs(2026, 11, 10),
            cgstTotalPaise = 860_000L, sgstTotalPaise = 860_000L, igstTotalPaise = 7_440_000L,
            itcTotalPaise = 1_310_000L, netCashPayablePaise = 7_900_000L
        )
        dao.saveGstReturnSnapshotAtomic(snap, null)
        assertEquals("AA2710261234567", dao.observeGstReturnSnapshots(companyId).first().first().arn)

        val log = GstExportLogEntity(
            id = "exp_log_1", companyId = companyId, returnType = GstConstants.RETURN_GSTR1,
            periodKey = "2026-10", periodLabel = "October 2026",
            exportFormat = "JSON", schemaVersion = b.setting.gstr1SchemaVersion,
            fileName = g1File.name, fileUri = g1File.absolutePath, recordCount = 6,
            errorCount = 0, warningCount = 0
        )
        dao.recordGstExportAtomic(log, null)
        assertEquals(1, dao.observeGstExportLogs(companyId).first().size)
    }

    // -------------------------------------------------------------------------
    // TEST 5: Shared PDF Engine Stress Test (1, 40, and 300 Rows)
    // -------------------------------------------------------------------------
    @Test
    fun gstRegistersPdfEngine_1_40_and_300_rows_zeroOverlapAndValidPdf() {
        val company = sampleCompany()
        val settings = PdfPrintSettings()
        listOf(1, 40, 300).forEach { rowCount ->
            val txns = (1..rowCount).map { idx ->
                TxnEntity(
                    id = "pdf_t_$idx", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                    docNumber = "INV-${idx.toString().padStart(4, '0')}",
                    txnDate = dateMs(2026, 10, (idx % 28) + 1),
                    partyName = "Customer Enterprise $idx",
                    partyGstin = if (idx % 2 == 0) "27AACCM9988K1Z5" else "",
                    placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                    taxableSubtotalPaise = 1_000_000L, cgstTotalPaise = 90_000L, sgstTotalPaise = 90_000L,
                    totalTaxPaise = 180_000L, grandTotalPaise = 1_180_000L
                )
            }
            val spec = Step7A1GstReportPdfGenerators.buildSaleGstRegisterSpec(txns, "October 2026")
            val outFile = File(context.cacheDir, "gst_sale_register_$rowCount.pdf")
            val result = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = spec,
                printSettings = settings,
                outputFileOverride = outFile
            )
            assertValidPdfFile(result.file)
            assertEquals("Zero overlap required at $rowCount rows", 0, result.audit.overlapCount)
            if (rowCount == 300) {
                assertTrue("300 rows must paginate cleanly across >= 5 pages", result.audit.pageCount >= 5)
            }
        }
    }

    // -------------------------------------------------------------------------
    // TEST 6: Compose UI Flow + Visual Audit Screenshots (Light / Dark / AMOLED at 1.3x)
    // -------------------------------------------------------------------------
    @Test
    fun gstHub_navigationFlow_and_visualAuditScreenshots_lightDarkAmoled_130() {
        val b = buildHandCalculatedSampleMonth()
        val gstData = GstScreenData(
            activeCompany = b.company,
            gstSettings = listOf(b.setting),
            transactions = b.txns,
            txnLines = b.lines,
            txnLinks = b.links,
            payments = b.payments,
            expenses = b.expenses,
            hideAmounts = false,
            decimals = 2
        )

        val outDir = File("build/outputs/step7a1_screenshots").apply { mkdirs() }
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var initialSubView by mutableStateOf(GstSubView.HUB)
        var renderKey by mutableStateOf(0)
        var rootViewRef: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    Surface(color = MaterialTheme.colorScheme.background) {
                        androidx.compose.runtime.key(renderKey) {
                            GstHubScreen(
                                props = GstHubProps(data = gstData),
                                initialSubView = initialSubView,
                                initialPeriodKey = "2026-10"
                            )
                        }
                    }
                }
            }
        }

        // Interactive navigation check: Hub -> Validation -> Hub -> GSTR-1 Tables
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gst_hub_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gst_hub_summary_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gst_hub_readiness_card").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gst_validation_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("glass_sub_screen_back_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gst_hub_screen").assertIsDisplayed()

        // Capture screenshots at 1.3x font scale across Light, Dark, and AMOLED
        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            activeTheme = mode

            initialSubView = GstSubView.HUB
            renderKey++
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gst_hub_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "gst_hub_${mode.name.lowercase()}_130.png"))

            initialSubView = GstSubView.GSTR1
            renderKey++
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gstr1_tables_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "gstr1_tables_${mode.name.lowercase()}_130.png"))

            initialSubView = GstSubView.VALIDATION
            renderKey++
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gst_validation_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "gst_validation_${mode.name.lowercase()}_130.png"))
        }
    }

    private fun assertValidPdfFile(file: File) {
        assertTrue("PDF file must exist: ${file.name}", file.exists())
        assertTrue("PDF file must be non-empty", file.length() > 150L)
        val hdr = ByteArray(5)
        FileInputStream(file).use { it.read(hdr) }
        assertEquals("%PDF-", String(hdr, StandardCharsets.US_ASCII))
    }

    private fun captureAndAssertScreenshot(view: View?, outFile: File) {
        assertNotNull("Root view must be attached for screenshot capture", view)
        val target = view!!.rootView
        val w = target.width.coerceAtLeast(411)
        val h = target.height.coerceAtLeast(891)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        target.draw(Canvas(bmp))
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
        assertTrue("Screenshot PNG must be non-empty: ${outFile.name}", outFile.exists() && outFile.length() > 500L)
        bmp.recycle()
    }
}
