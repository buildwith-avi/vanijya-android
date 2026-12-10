package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CompanyEntity
import com.example.core.database.CoreRepository
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.ProductionEntryEntity
import com.example.core.database.ProductionMaterialEntity
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.LandedCostAllocationMode
import com.example.core.model.LandedCostLineInput
import com.example.core.model.SalesDocTypes
import com.example.core.model.StockCostingMethod
import com.example.core.model.StockValuationEngine
import com.example.core.pdf.ClassicGstInvoicePdfGenerator
import com.example.core.pdf.PdfPrintSettings
import com.example.feature.sales.BillingLaunchAction
import com.example.feature.sales.SalesFoundationScreen
import com.example.feature.sales.SalesScreenCallbacks
import com.example.feature.sales.SalesScreenConfig
import com.example.feature.sales.SalesScreenData
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowVanijyaPdfDocument::class])
class Step4APurchaseAndStockRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private lateinit var repository: CoreRepository

    private val companyId = "test_co_step4a"
    private val supplierId = "sup_annapurna"
    private val customerId = "cust_mehta"
    private val itemAId = "item_rice"
    private val itemBId = "item_oil"
    private val itemFinishedId = "item_combo"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CoreRepository(db.coreDao(), context, db.step2Dao(), db.step3ADao())

        runBlocking {
            val now = System.currentTimeMillis()
            db.coreDao().upsertCompany(
                CompanyEntity(
                    id = companyId,
                    companyId = companyId,
                    businessName = "Shree Ganesh Traders",
                    legalName = "Shree Ganesh Traders Pvt Ltd",
                    gstin = "27AABCS1429B1Z5",
                    stateCode = "27",
                    stateName = "Maharashtra",
                    gstMode = "REGULAR_GST",
                    createdAt = now,
                    updatedAt = now
                )
            )
            db.step2Dao().upsertParty(
                PartyEntity(
                    id = supplierId,
                    companyId = companyId,
                    partyType = "SUPPLIER",
                    name = "Annapurna Agro Mills",
                    gstin = "27AABCA1122K1Z5",
                    stateCode = "27",
                    stateName = "Maharashtra",
                    currentBalancePaise = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
            db.step2Dao().upsertParty(
                PartyEntity(
                    id = customerId,
                    companyId = companyId,
                    partyType = "CUSTOMER",
                    name = "Mehta Kirana Mart",
                    gstin = "27AAPFM3456D1Z9",
                    stateCode = "27",
                    stateName = "Maharashtra",
                    currentBalancePaise = 0L,
                    createdAt = now,
                    updatedAt = now
                )
            )
            db.step2Dao().upsertItem(
                ItemEntity(
                    id = itemAId,
                    companyId = companyId,
                    itemType = "PRODUCT",
                    name = "Basmati Rice 25kg",
                    itemCode = "SKU-RICE",
                    hsnSacCode = "1006",
                    primaryUnit = "BAG",
                    salePricePaise = 2_500_00L,
                    purchasePricePaise = 0L,
                    taxRateBps = 500,
                    openingStockQty = 0L,
                    currentStockQty = 0L,
                    minStockAlertQty = 5L,
                    createdAt = now,
                    updatedAt = now
                )
            )
            db.step2Dao().upsertItem(
                ItemEntity(
                    id = itemBId,
                    companyId = companyId,
                    itemType = "PRODUCT",
                    name = "Mustard Oil 1L",
                    itemCode = "SKU-OIL",
                    hsnSacCode = "1514",
                    primaryUnit = "BTL",
                    salePricePaise = 200_00L,
                    purchasePricePaise = 0L,
                    taxRateBps = 500,
                    openingStockQty = 0L,
                    currentStockQty = 0L,
                    minStockAlertQty = 5L,
                    createdAt = now,
                    updatedAt = now
                )
            )
            db.step2Dao().upsertItem(
                ItemEntity(
                    id = itemFinishedId,
                    companyId = companyId,
                    itemType = "PRODUCT",
                    name = "Festive Kitchen Combo",
                    itemCode = "SKU-COMBO",
                    hsnSacCode = "2106",
                    primaryUnit = "BOX",
                    salePricePaise = 3_200_00L,
                    purchasePricePaise = 0L,
                    taxRateBps = 1200,
                    openingStockQty = 0L,
                    currentStockQty = 0L,
                    minStockAlertQty = 2L,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun buildPurchaseBill(
        id: String,
        docNo: String,
        supplierBillNo: String,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity> = emptyList(),
        landedCostMode: LandedCostAllocationMode = LandedCostAllocationMode.BY_VALUE,
        itcEligible: Boolean = true,
        isReverseCharge: Boolean = false
    ): TxnEntity {
        val now = System.currentTimeMillis()
        val taxable = lines.sumOf { it.taxablePaise }
        val tax = lines.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise }
        val chargesSum = charges.sumOf { it.amountPaise }
        val grand = taxable + tax + chargesSum
        return TxnEntity(
            id = id,
            companyId = companyId,
            docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = docNo,
            txnDate = now,
            dueDate = now + 15 * 86_400_000L,
            partyId = supplierId,
            partyName = "Annapurna Agro Mills",
            partyGstin = "27AABCA1122K1Z5",
            placeOfSupplyStateCode = "27",
            placeOfSupplyStateName = "Maharashtra",
            isReverseCharge = isReverseCharge,
            grossSubtotalPaise = taxable,
            taxableSubtotalPaise = taxable,
            cgstTotalPaise = tax / 2L,
            sgstTotalPaise = tax - (tax / 2L),
            totalTaxPaise = tax,
            additionalChargesTotalPaise = chargesSum,
            grandTotalPaise = grand,
            paidAmountPaise = 0L,
            balanceAmountPaise = grand,
            status = "Unpaid",
            supplierBillNo = supplierBillNo,
            supplierBillDate = now,
            itcEligible = itcEligible,
            landedCostMode = landedCostMode.name,
            createdAt = now,
            updatedAt = now
        )
    }

    private fun buildLine(
        id: String,
        txnId: String,
        itemId: String,
        itemName: String,
        qty: Long,
        unitPricePaise: Long,
        unit: String = "BAG",
        batchNumber: String = "",
        serialsCsv: String = "",
        mfgDate: Long = 0L,
        expiryDate: Long = 0L,
        mrpPaise: Long = 0L,
        taxRateBps: Int = 500
    ): TxnLineEntity {
        val taxable = qty * unitPricePaise
        val tax = (taxable * taxRateBps) / 10_000L
        return TxnLineEntity(
            id = id,
            companyId = companyId,
            txnId = txnId,
            lineIndex = 0,
            itemId = itemId,
            itemName = itemName,
            hsnSacCode = "1006",
            batchNumber = batchNumber,
            serialNumbersCsv = serialsCsv,
            qty = qty,
            unit = unit,
            unitPricePaise = unitPricePaise,
            purchaseCostPaise = unitPricePaise,
            taxRateBps = taxRateBps,
            taxablePaise = taxable,
            cgstPaise = tax / 2L,
            sgstPaise = tax - (tax / 2L),
            lineTotalPaise = taxable + tax,
            mfgDate = mfgDate,
            expiryDate = expiryDate,
            mrpPaise = mrpPaise
        )
    }

    @Test
    fun purchaseBill_increasesStock_creditsSupplier_andImmediatePaymentCreatesPaymentOut() = runBlocking {
        repository.updatePreferences { it.copy(stockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE) }
        val line = buildLine("l1", "pb_1", itemAId, "Basmati Rice 25kg", qty = 10L, unitPricePaise = 1_000_00L)
        val header = buildPurchaseBill("pb_1", "PUR/26-27/0001", "SUP-9001", listOf(line))
        val taxLines = listOf(
            TxnTaxLineEntity(
                id = "tx1", companyId = companyId, txnId = "pb_1",
                hsnSacCode = "1006", totalQty = 10L, taxablePaise = 10_000_00L,
                taxRateBps = 500, cgstPaise = 250_00L, sgstPaise = 250_00L, totalTaxPaise = 500_00L
            )
        )

        repository.saveOrUpdateSalesDocument(
            header = header,
            lines = listOf(line),
            charges = emptyList(),
            taxLines = taxLines,
            immediatePaymentReceivedPaise = 4_000_00L,
            immediatePaymentModesJson = "UPI"
        )

        val item = db.step2Dao().getItemById(itemAId)!!
        assertEquals(10L, item.currentStockQty)
        assertEquals(1_000_00L, item.purchasePricePaise)

        // Supplier credited 10,500.00 (payable = -10,500.00), then debited 4,000.00 by immediate Payment-Out -> -6,500.00
        val supplier = db.step2Dao().getPartyById(supplierId)!!
        assertEquals(-6_500_00L, supplier.currentBalancePaise)

        val payments = db.step3ADao().observePayments(companyId).first()
        assertEquals(1, payments.size)
        assertEquals(SalesDocTypes.PAYMENT_OUT, payments.first().paymentType)
        assertEquals(4_000_00L, payments.first().totalAmountPaise)

        val ledger = db.step2Dao().getStockLedgerForItemNow(itemAId)
        assertTrue(ledger.any { it.movementType == "PURCHASE_IN" && it.qtyDelta == 10L })
    }

    @Test
    fun weightedAverageCost_andFifoValuation_computedAccuratelyAcrossTwoPurchasesAndSale() = runBlocking {
        repository.updatePreferences { it.copy(stockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE) }

        // Purchase 1: 10 units @ ₹100.00
        val p1Line = buildLine("l_p1", "pb_w1", itemAId, "Basmati Rice 25kg", qty = 10L, unitPricePaise = 100_00L)
        val p1 = buildPurchaseBill("pb_w1", "PUR/26-27/0001", "SB-1", listOf(p1Line))
        repository.saveOrUpdateSalesDocument(p1, listOf(p1Line), emptyList(), emptyList())

        // Purchase 2: 20 units @ ₹160.00
        // Weighted Avg = (10*100 + 20*160) / 30 = 4200 / 30 = ₹140.00 (14_000 paise)
        val p2Line = buildLine("l_p2", "pb_w2", itemAId, "Basmati Rice 25kg", qty = 20L, unitPricePaise = 160_00L)
        val p2 = buildPurchaseBill("pb_w2", "PUR/26-27/0002", "SB-2", listOf(p2Line))
        repository.saveOrUpdateSalesDocument(p2, listOf(p2Line), emptyList(), emptyList())

        val itemAfterTwoPurchases = db.step2Dao().getItemById(itemAId)!!
        assertEquals(30L, itemAfterTwoPurchases.currentStockQty)
        assertEquals(140_00L, itemAfterTwoPurchases.purchasePricePaise)

        // Switch costing method to FIFO and sell 15 units -> consumes 10 @ ₹100 + 5 @ ₹160 = ₹1,800.00 COGS!
        repository.updatePreferences { it.copy(stockCostingMethod = StockCostingMethod.FIFO) }
        val now = System.currentTimeMillis()
        val saleLine = buildLine("l_s1", "inv_fifo_1", itemAId, "Basmati Rice 25kg", qty = 15L, unitPricePaise = 220_00L)
        val saleHeader = TxnEntity(
            id = "inv_fifo_1",
            companyId = companyId,
            docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV/26-27/0001",
            txnDate = now,
            partyId = customerId,
            partyName = "Mehta Kirana Mart",
            taxableSubtotalPaise = 3_300_00L,
            totalTaxPaise = 165_00L,
            grandTotalPaise = 3_465_00L,
            balanceAmountPaise = 3_465_00L,
            status = "Unpaid",
            createdAt = now,
            updatedAt = now
        )
        repository.saveOrUpdateSalesDocument(saleHeader, listOf(saleLine), emptyList(), emptyList())

        val savedSale = db.step3ADao().getTxnByIdNow("inv_fifo_1")!!
        assertEquals(1_800_00L, savedSale.totalCostPaise)
        assertEquals(1_500_00L, savedSale.grossProfitPaise)

        val layers = db.step3ADao().getActiveCostLayersForItemNow(companyId, itemAId)
        assertEquals(1, layers.size)
        assertEquals(15L, layers.first().remainingQty)
        assertEquals(160_00L, layers.first().unitCostPaise)
    }

    @Test
    fun landedCostApportionment_byValueAndByQuantity_updatesItemCostAndLayers() = runBlocking {
        repository.updatePreferences { it.copy(stockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE) }

        // Pure engine test for BY_VALUE vs BY_QUANTITY
        val byVal = StockValuationEngine.allocateLandedCostPaise(
            lines = listOf(
                LandedCostLineInput(lineIndex = 0, qty = 10L, taxableValuePaise = 10_000_00L),
                LandedCostLineInput(lineIndex = 1, qty = 10L, taxableValuePaise = 30_000_00L)
            ),
            totalChargesPaise = 4_000_00L,
            mode = LandedCostAllocationMode.BY_VALUE
        )
        assertEquals(listOf(1_000_00L, 3_000_00L), byVal)

        val byQty = StockValuationEngine.allocateLandedCostPaise(
            lines = listOf(
                LandedCostLineInput(lineIndex = 0, qty = 10L, taxableValuePaise = 10_000_00L),
                LandedCostLineInput(lineIndex = 1, qty = 30L, taxableValuePaise = 30_000_00L)
            ),
            totalChargesPaise = 4_000_00L,
            mode = LandedCostAllocationMode.BY_QUANTITY
        )
        assertEquals(listOf(1_000_00L, 3_000_00L), byQty)

        // End-to-end DB test: 10 bags @ ₹100 + ₹200 freight -> effective unit cost = ₹120.00!
        val line = buildLine("l_lc1", "pb_lc1", itemAId, "Basmati Rice 25kg", qty = 10L, unitPricePaise = 100_00L)
        val freight = TxnChargeEntity(
            id = "chg_1", companyId = companyId, txnId = "pb_lc1",
            label = "Freight & Duty", amountPaise = 200_00L, totalChargePaise = 200_00L
        )
        val header = buildPurchaseBill("pb_lc1", "PUR/26-27/0010", "LC-1", listOf(line), charges = listOf(freight))
        repository.saveOrUpdateSalesDocument(header, listOf(line), listOf(freight), emptyList())

        val item = db.step2Dao().getItemById(itemAId)!!
        assertEquals(120_00L, item.purchasePricePaise)
        val savedLine = db.step3ADao().getTxnLinesForTxnNow("pb_lc1").first()
        assertEquals(200_00L, savedLine.landedCostPaise)
        val layers = db.step3ADao().getActiveCostLayersForItemNow(companyId, itemAId)
        assertEquals(120_00L, layers.first().unitCostPaise)
    }

    @Test
    fun purchaseBill_createsBatchAndSerials_andEditReversesOldEffectsCleanly() = runBlocking {
        repository.updatePreferences { it.copy(stockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE) }
        val now = System.currentTimeMillis()
        val exp = now + 180L * 86_400_000L
        val line1 = buildLine(
            id = "l_bs1", txnId = "pb_edit", itemId = itemAId, itemName = "Basmati Rice 25kg",
            qty = 3L, unitPricePaise = 500_00L,
            batchNumber = "B-2026-A", serialsCsv = "SR-001, SR-002, SR-003",
            mfgDate = now, expiryDate = exp, mrpPaise = 650_00L
        )
        val header1 = buildPurchaseBill("pb_edit", "PUR/26-27/0020", "SB-EDIT", listOf(line1))
        repository.saveOrUpdateSalesDocument(header1, listOf(line1), emptyList(), emptyList())

        assertEquals(3L, db.step2Dao().getItemById(itemAId)!!.currentStockQty)
        val batch = db.step3ADao().findBatchByItemAndNumberNow(companyId, itemAId, "B-2026-A")
        assertNotNull(batch)
        assertEquals(3L, batch!!.availableQty)
        assertEquals(650_00L, batch.mrpPaise)
        val serials1 = db.step2Dao().observeItemSerials(companyId).first().filter { !it.isDeleted && it.itemId == itemAId }
        assertEquals(3, serials1.size)

        // Edit the same purchase bill: qty 3 -> 5, rate ₹500 -> ₹600
        val line2 = buildLine(
            id = "l_bs2", txnId = "pb_edit", itemId = itemAId, itemName = "Basmati Rice 25kg",
            qty = 5L, unitPricePaise = 600_00L,
            batchNumber = "B-2026-A", serialsCsv = "SR-001, SR-002, SR-003, SR-004, SR-005",
            mfgDate = now, expiryDate = exp, mrpPaise = 700_00L
        )
        val header2 = buildPurchaseBill("pb_edit", "PUR/26-27/0020", "SB-EDIT", listOf(line2))
        repository.saveOrUpdateSalesDocument(header2, listOf(line2), emptyList(), emptyList())

        val itemAfterEdit = db.step2Dao().getItemById(itemAId)!!
        assertEquals(5L, itemAfterEdit.currentStockQty)
        assertEquals(600_00L, itemAfterEdit.purchasePricePaise)
        val supplierAfterEdit = db.step2Dao().getPartyById(supplierId)!!
        assertEquals(-3_150_00L, supplierAfterEdit.currentBalancePaise)
        val batchAfterEdit = db.step3ADao().findBatchByItemAndNumberNow(companyId, itemAId, "B-2026-A")!!
        assertEquals(5L, batchAfterEdit.availableQty)
    }

    @Test
    fun purchaseReturnDebitNote_decreasesStockAndDebitsSupplier_andPaymentOutSettlesPurchaseBill() = runBlocking {
        repository.updatePreferences { it.copy(stockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE) }
        // Buy 10 units @ ₹1,000 + 5% GST = ₹10,500
        val line = buildLine("l_pr1", "pb_ret", itemAId, "Basmati Rice 25kg", qty = 10L, unitPricePaise = 1_000_00L)
        val pb = buildPurchaseBill("pb_ret", "PUR/26-27/0030", "SB-30", listOf(line))
        repository.saveOrUpdateSalesDocument(pb, listOf(line), emptyList(), emptyList())
        assertEquals(10L, db.step2Dao().getItemById(itemAId)!!.currentStockQty)
        assertEquals(-10_500_00L, db.step2Dao().getPartyById(supplierId)!!.currentBalancePaise)

        // Purchase Return (DEBIT_NOTE) of 2 units @ ₹1,000 + 5% GST = ₹2,100
        val now = System.currentTimeMillis()
        val dnLine = buildLine("l_dn1", "dn_1", itemAId, "Basmati Rice 25kg", qty = 2L, unitPricePaise = 1_000_00L)
        val dn = TxnEntity(
            id = "dn_1", companyId = companyId, docType = SalesDocTypes.DEBIT_NOTE,
            docNumber = "DN/26-27/0001", txnDate = now, partyId = supplierId,
            partyName = "Annapurna Agro Mills", partyGstin = "27AABCA1122K1Z5",
            taxableSubtotalPaise = 2_000_00L, totalTaxPaise = 100_00L,
            grandTotalPaise = 2_100_00L, balanceAmountPaise = 0L, status = "Adjusted"
        )
        repository.saveOrUpdateSalesDocument(dn, listOf(dnLine), emptyList(), emptyList())

        assertEquals(8L, db.step2Dao().getItemById(itemAId)!!.currentStockQty)
        assertEquals(-8_400_00L, db.step2Dao().getPartyById(supplierId)!!.currentBalancePaise)

        // Payment-Out settling ₹8,400 against pb_ret -> supplier balance becomes 0!
        val payOut = PaymentEntity(
            id = "payout_1", companyId = companyId, paymentNumber = "",
            paymentType = SalesDocTypes.PAYMENT_OUT, paymentDate = now,
            partyId = supplierId, partyName = "Annapurna Agro Mills",
            totalAmountPaise = 8_400_00L, primaryMode = "BANK_NEFT", status = "Paid"
        )
        val alloc = PaymentAllocationEntity(
            id = "alloc_1", companyId = companyId, paymentId = "payout_1",
            txnId = "pb_ret", txnDocNumber = "PUR/26-27/0030", allocatedAmountPaise = 8_400_00L
        )
        repository.recordPaymentWithAllocations(payOut, listOf(alloc), null)
        assertEquals(0L, db.step2Dao().getPartyById(supplierId)!!.currentBalancePaise)
    }

    @Test
    fun saleOrderReservesStock_negativeStockWarningDetectsShortfall_andSaleReturnRestoresStock() = runBlocking {
        // Purchase 10 units
        val pLine = buildLine("l_so_p", "pb_so", itemAId, "Basmati Rice 25kg", qty = 10L, unitPricePaise = 1_000_00L)
        repository.saveOrUpdateSalesDocument(buildPurchaseBill("pb_so", "PUR/26-27/0040", "SB-40", listOf(pLine)), listOf(pLine), emptyList(), emptyList())

        // Create open Sale Order for 6 units (reserves 6, leaves 4 available)
        val now = System.currentTimeMillis()
        val soLine = buildLine("l_so_1", "so_1", itemAId, "Basmati Rice 25kg", qty = 6L, unitPricePaise = 1_500_00L)
        val so = TxnEntity(
            id = "so_1", companyId = companyId, docType = SalesDocTypes.SALE_ORDER,
            docNumber = "SO/26-27/0001", txnDate = now, partyId = customerId,
            partyName = "Mehta Kirana Mart", grandTotalPaise = 9_450_00L, status = "Pending"
        )
        repository.saveOrUpdateSalesDocument(so, listOf(soLine), emptyList(), emptyList())

        val allTxns = db.step3ADao().observeTransactions(companyId).first()
        val allLines = db.step3ADao().observeAllTxnLines(companyId).first()
        val reserved = StockValuationEngine.computeReservedQtyByItemId(allTxns, allLines)
        assertEquals(6L, reserved[itemAId])

        // Attempt to sell 5 units -> Available is 10 - 6 = 4 -> Negative stock warning with shortfall 1!
        val items = db.step2Dao().observeItems(companyId).first()
        val warnings = StockValuationEngine.evaluateNegativeStockWarnings(
            docType = SalesDocTypes.TAX_INVOICE,
            requestedQtyByItemId = mapOf(itemAId to 5L),
            items = items,
            reservedQtyByItemId = reserved
        )
        assertEquals(1, warnings.size)
        assertEquals(10L, warnings.first().onHandQty)
        assertEquals(6L, warnings.first().reservedQty)
        assertEquals(4L, warnings.first().availableQty)
        assertEquals(1L, warnings.first().shortfallQty)

        // Sale Return (CREDIT_NOTE) of 3 units adds stock back (10 -> 13)
        val cnLine = buildLine("l_cn_1", "cn_1", itemAId, "Basmati Rice 25kg", qty = 3L, unitPricePaise = 1_500_00L)
        val cn = TxnEntity(
            id = "cn_1", companyId = companyId, docType = SalesDocTypes.CREDIT_NOTE,
            docNumber = "CN/26-27/0001", txnDate = now, partyId = customerId,
            partyName = "Mehta Kirana Mart", grandTotalPaise = 4_725_00L, status = "Adjusted"
        )
        repository.saveOrUpdateSalesDocument(cn, listOf(cnLine), emptyList(), emptyList())
        assertEquals(13L, db.step2Dao().getItemById(itemAId)!!.currentStockQty)
    }

    @Test
    fun productionAssembly_consumesRawMaterials_producesFinishedGood_andComputesUnitCost() = runBlocking {
        repository.updatePreferences { it.copy(stockCostingMethod = StockCostingMethod.FIFO) }

        // Seed raw materials via Purchase Bill: 20 Rice @ ₹100, 20 Oil @ ₹50
        val l1 = buildLine("lp_a", "pb_raw", itemAId, "Basmati Rice 25kg", qty = 20L, unitPricePaise = 100_00L)
        val l2 = buildLine("lp_b", "pb_raw", itemBId, "Mustard Oil 1L", qty = 20L, unitPricePaise = 50_00L, unit = "BTL")
        repository.saveOrUpdateSalesDocument(buildPurchaseBill("pb_raw", "PUR/26-27/0050", "SB-50", listOf(l1, l2)), listOf(l1, l2), emptyList(), emptyList())

        val now = System.currentTimeMillis()
        // Produce 5 Combos using 5 Rice (₹500) + 10 Oil (₹500) + ₹250 overhead = ₹1,250 -> ₹250/combo
        val entry = ProductionEntryEntity(
            id = "prod_1", companyId = companyId, voucherNumber = "PRD/26-27/0001",
            productionDate = now, finishedItemId = itemFinishedId, finishedItemName = "Festive Kitchen Combo",
            outputQty = 5L, outputUnit = "BOX", overheadCostPaise = 250_00L,
            createdAt = now, updatedAt = now
        )
        val materials = listOf(
            ProductionMaterialEntity(
                id = "pm_1", companyId = companyId, productionEntryId = "prod_1",
                rawItemId = itemAId, rawItemName = "Basmati Rice 25kg", consumedQty = 5L, unit = "BAG"
            ),
            ProductionMaterialEntity(
                id = "pm_2", companyId = companyId, productionEntryId = "prod_1",
                rawItemId = itemBId, rawItemName = "Mustard Oil 1L", consumedQty = 10L, unit = "BTL"
            )
        )
        repository.recordProductionEntry(entry, materials)

        assertEquals(15L, db.step2Dao().getItemById(itemAId)!!.currentStockQty)
        assertEquals(10L, db.step2Dao().getItemById(itemBId)!!.currentStockQty)
        val fg = db.step2Dao().getItemById(itemFinishedId)!!
        assertEquals(5L, fg.currentStockQty)
        assertEquals(250_00L, fg.purchasePricePaise)

        val fgLedger = db.step2Dao().getStockLedgerForItemNow(itemFinishedId)
        assertTrue(fgLedger.any { it.movementType == "PRODUCTION_IN" && it.qtyDelta == 5L })
        val rawLedger = db.step2Dao().getStockLedgerForItemNow(itemAId)
        assertTrue(rawLedger.any { it.movementType == "PRODUCTION_OUT" && it.qtyDelta == -5L })
    }

    @Test
    fun purchaseBill_purchaseOrder_andDebitNote_pdfsRenderSupplierFromWithoutBillToBusiness() {
        val now = System.currentTimeMillis()
        val company = CompanyEntity(
            id = companyId, companyId = companyId,
            businessName = "Shree Ganesh Traders", legalName = "Shree Ganesh Traders",
            gstin = "27AABCS1429B1Z5", stateCode = "27", stateName = "Maharashtra",
            createdAt = now, updatedAt = now
        )
        val supplier = PartyEntity(
            id = supplierId, companyId = companyId, partyType = "SUPPLIER",
            name = "Annapurna Agro Mills", gstin = "27AABCA1122K1Z5", stateCode = "27", stateName = "Maharashtra",
            createdAt = now, updatedAt = now
        )
        val line = buildLine("l_pdf", "pb_pdf", itemAId, "Basmati Rice 25kg", qty = 4L, unitPricePaise = 1_200_00L)

        listOf(
            SalesDocTypes.PURCHASE_BILL to "PURCHASE BILL",
            SalesDocTypes.PURCHASE_ORDER to "PURCHASE ORDER",
            SalesDocTypes.DEBIT_NOTE to "DEBIT NOTE"
        ).forEach { (docType, expectedTitle) ->
            val doc = buildPurchaseBill("doc_$docType", "DOC-001", "SUP-INV-77", listOf(line)).copy(docType = docType)
            val result = ClassicGstInvoicePdfGenerator.generate(
                context = context,
                company = company,
                txn = doc,
                lines = listOf(line),
                charges = emptyList(),
                taxLines = emptyList(),
                party = supplier,
                printSettings = PdfPrintSettings()
            )
            assertTrue(result.file.exists() && result.file.length() > 0L)
            assertEquals(0, result.audit.overlapCount)
            val renderedText = result.audit.renderedTextChunks.joinToString("\n")
            assertTrue("Expected title $expectedTitle", renderedText.contains(expectedTitle))
            assertTrue("Expected SUPPLIER / BILL FROM", renderedText.contains("SUPPLIER / BILL FROM"))
            assertFalse("Purchase doc must not use BILL TO for business", renderedText.contains("BILL TO"))
            assertTrue("Expected Supplier Bill No", renderedText.contains("SUP-INV-77"))
        }
    }

    @Test
    fun uiTest_addPurchaseBillWith3Items_appearsInPurchasesList() {
        val now = System.currentTimeMillis()
        val company = CompanyEntity(
            id = companyId, companyId = companyId,
            businessName = "Shree Ganesh Traders", legalName = "Shree Ganesh Traders",
            gstin = "27AABCS1429B1Z5", stateCode = "27", stateName = "Maharashtra",
            createdAt = now, updatedAt = now
        )
        val supplier = PartyEntity(
            id = supplierId, companyId = companyId, partyType = "SUPPLIER",
            name = "Annapurna Agro Mills", gstin = "27AABCA1122K1Z5", stateCode = "27", stateName = "Maharashtra",
            createdAt = now, updatedAt = now
        )
        val itemsList = listOf(
            ItemEntity(
                id = "ui_i1", companyId = companyId, itemType = "PRODUCT", name = "Basmati Rice",
                itemCode = "R1", hsnSacCode = "1006", primaryUnit = "BAG",
                salePricePaise = 2_000_00L, purchasePricePaise = 1_500_00L, taxRateBps = 500, currentStockQty = 5L,
                createdAt = now, updatedAt = now
            ),
            ItemEntity(
                id = "ui_i2", companyId = companyId, itemType = "PRODUCT", name = "Mustard Oil",
                itemCode = "O1", hsnSacCode = "1514", primaryUnit = "BTL",
                salePricePaise = 220_00L, purchasePricePaise = 160_00L, taxRateBps = 500, currentStockQty = 10L,
                createdAt = now, updatedAt = now
            ),
            ItemEntity(
                id = "ui_i3", companyId = companyId, itemType = "PRODUCT", name = "Wheat Flour",
                itemCode = "W1", hsnSacCode = "1101", primaryUnit = "BAG",
                salePricePaise = 500_00L, purchasePricePaise = 400_00L, taxRateBps = 500, currentStockQty = 8L,
                createdAt = now, updatedAt = now
            )
        )
        val savedTxns = mutableStateListOf<TxnEntity>()
        val savedLineCounts = mutableListOf<Int>()

        composeTestRule.setContent {
            VanijyaTheme {
                SalesFoundationScreen(
                    config = SalesScreenConfig(
                        invoicePrefix = "INV/26-27/",
                        initialSegmentIndex = 1,
                        launchAction = BillingLaunchAction.NEW_PURCHASE
                    ),
                    data = SalesScreenData(
                        activeCompany = company,
                        parties = listOf(supplier),
                        items = itemsList,
                        transactions = savedTxns.toList()
                    ),
                    callbacks = SalesScreenCallbacks(
                        onSaveOrUpdateDocument = { header, lines, _, _, _, _, _, _ ->
                            savedLineCounts.add(lines.size)
                            savedTxns.add(0, header.copy(docNumber = header.docNumber.ifBlank { "PUR/26-27/0001" }, createdAt = now))
                        }
                    )
                )
            }
        }
        composeTestRule.waitForIdle()

        // First item is pre-populated in builder; scroll builder_lazy_column to Quick add chips and add 2 more items -> 3 items total!
        composeTestRule.onNodeWithTag("builder_lazy_column")
            .performScrollToNode(hasText("Quick add:", substring = true))
        composeTestRule.onNodeWithText("Mustard Oil", substring = true).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("builder_lazy_column")
            .performScrollToNode(hasText("Quick add:", substring = true))
        composeTestRule.onNodeWithText("Wheat Flour", substring = true).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Verify ITEMS (3) header is displayed
        composeTestRule.onNodeWithTag("builder_lazy_column")
            .performScrollToNode(hasText("ITEMS (3)"))
        composeTestRule.onNodeWithText("ITEMS (3)").assertIsDisplayed()

        // Save via Top Bar Save icon
        composeTestRule.onNodeWithTag("builder_topbar_save_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, savedTxns.size)
        assertEquals(SalesDocTypes.PURCHASE_BILL, savedTxns.first().docType)
        assertEquals(3, savedLineCounts.first())

        // Scroll the Purchases LazyColumn to verify the newly saved Purchase Bill card appears
        composeTestRule.onNodeWithTag("sales_billing_screen")
            .performScrollToNode(hasText("Annapurna Agro Mills", substring = true))
        composeTestRule.onNodeWithText("Annapurna Agro Mills", substring = true)
            .assertIsDisplayed()
    }
}
