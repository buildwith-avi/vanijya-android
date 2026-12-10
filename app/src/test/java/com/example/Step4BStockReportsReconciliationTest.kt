package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CompanyEntity
import com.example.core.database.CoreRepository
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.StockAdjustmentEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.StockTransferEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import com.example.core.model.StockAlertNotificationHelper
import com.example.core.model.StockCostingMethod
import com.example.core.model.StockLedgerCalculator
import com.example.core.model.StockValuationEngine
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.StockAndFinanceReportPdfGenerators
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.feature.items.ItemsFoundationScreen
import com.example.feature.items.ItemsScreenData
import com.example.feature.reports.ReportFilterOptions
import com.example.feature.reports.ReportPdfCatalogHelper
import com.example.feature.reports.ReportsScreenData
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.FileInputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowVanijyaPdfDocument::class])
class Step4BStockReportsReconciliationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private lateinit var repository: CoreRepository
    private lateinit var company: CompanyEntity

    private val companyId = "test_co_step4b"
    private val baseEpochMs = 1775001600000L // 01 Apr 2026

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CoreRepository(db.coreDao(), context, db.step2Dao(), db.step3ADao())
        company = CompanyEntity(
            id = companyId,
            companyId = companyId,
            businessName = "Shree Ganesh Traders",
            legalName = "Shree Ganesh Traders Pvt. Ltd.",
            gstin = "27AABCS1429B1Z5",
            stateCode = "27",
            stateName = "Maharashtra",
            address = "Plot 18, MIDC, Pune 411026",
            phone = "9820123456",
            email = "accounts@shreeganesh.in",
            createdAt = baseEpochMs,
            updatedAt = baseEpochMs
        )
        runBlocking {
            db.coreDao().upsertCompany(company)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // 1. VALUATION REPORT TOTALS EQUAL EXACT SUM OF ITEM VALUES (AVG & FIFO)
    // -------------------------------------------------------------------------

    @Test
    fun valuationReportTotals_equalExactSumOfItemValues_forWeightedAvgAndFifo() {
        val item1 = ItemEntity(
            id = "item_v1", companyId = companyId, itemType = "PRODUCT",
            name = "Basmati Rice 25kg", itemCode = "SKU-V1", hsnSacCode = "1006",
            categoryName = "Staples", primaryUnit = "BAG",
            salePricePaise = 2_400_00L, purchasePricePaise = 1_900_00L,
            openingStockQty = 10L, currentStockQty = 15L, minStockAlertQty = 5L,
            warehouseName = "Main Godown", createdAt = baseEpochMs, updatedAt = baseEpochMs
        )
        val item2 = ItemEntity(
            id = "item_v2", companyId = companyId, itemType = "PRODUCT",
            name = "Mustard Oil 1L", itemCode = "SKU-V2", hsnSacCode = "1514",
            categoryName = "Oils", primaryUnit = "PCS",
            salePricePaise = 210_00L, purchasePricePaise = 150_00L,
            openingStockQty = 20L, currentStockQty = 20L, minStockAlertQty = 5L,
            warehouseName = "Main Godown", createdAt = baseEpochMs, updatedAt = baseEpochMs
        )
        val serviceItem = ItemEntity(
            id = "srv_1", companyId = companyId, itemType = "SERVICE",
            name = "Delivery Service", itemCode = "SRV-01", hsnSacCode = "9965",
            categoryName = "Services", primaryUnit = "NOS",
            salePricePaise = 500_00L, purchasePricePaise = 0L,
            openingStockQty = 0L, currentStockQty = 0L,
            warehouseName = "Main Godown", createdAt = baseEpochMs, updatedAt = baseEpochMs
        )

        // Two distinct FIFO lots for item_v1: 5 bags @ ₹1,800 + 10 bags @ ₹2,100 = ₹30,000 FIFO
        // Weighted Avg for item_v1: 15 * ₹1,900 = ₹28,500
        // Single FIFO lot for item_v2: 20 pcs @ ₹165 = ₹3,300 FIFO; Weighted Avg: 20 * ₹150 = ₹3,000
        val layers = listOf(
            StockCostLayerEntity(
                id = "l1", companyId = companyId, itemId = "item_v1",
                sourceType = "PURCHASE", layerDate = baseEpochMs,
                originalQty = 5L, remainingQty = 5L, unitCostPaise = 1_800_00L,
                createdAt = baseEpochMs, updatedAt = baseEpochMs
            ),
            StockCostLayerEntity(
                id = "l2", companyId = companyId, itemId = "item_v1",
                sourceType = "PURCHASE", layerDate = baseEpochMs + 86_400_000L,
                originalQty = 10L, remainingQty = 10L, unitCostPaise = 2_100_00L,
                createdAt = baseEpochMs, updatedAt = baseEpochMs
            ),
            StockCostLayerEntity(
                id = "l3", companyId = companyId, itemId = "item_v2",
                sourceType = "PURCHASE", layerDate = baseEpochMs,
                originalQty = 20L, remainingQty = 20L, unitCostPaise = 165_00L,
                createdAt = baseEpochMs, updatedAt = baseEpochMs
            )
        )

        val allItems = listOf(item1, item2, serviceItem)
        val products = listOf(item1, item2)
        val metrics = StockLedgerCalculator.computeRealTimeStockMetrics(allItems, emptyList())

        val expectedAvgSum = products.sumOf { item ->
            StockValuationEngine.computeItemValuationPaise(
                item = item,
                activeLayers = layers,
                method = StockCostingMethod.WEIGHTED_AVERAGE
            )
        }
        val expectedFifoSum = products.sumOf { item ->
            StockValuationEngine.computeItemValuationPaise(
                item = item,
                activeLayers = layers,
                method = StockCostingMethod.FIFO
            )
        }

        assertEquals(28_500_00L + 3_000_00L, expectedAvgSum)
        assertEquals(30_000_00L + 3_300_00L, expectedFifoSum)

        val avgSpec = StockAndFinanceReportPdfGenerators.buildStockValuationSpec(
            items = allItems,
            metrics = metrics,
            periodLabel = "As of 01 Apr 2026",
            stockCostLayers = layers,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE
        )
        assertEquals(2, avgSpec.rows.size) // service excluded
        val avgTotals = avgSpec.footerTotalsRow!!
        assertEquals(Money(expectedAvgSum).formatIndian(includeSymbol = false), avgTotals[4].text)
        assertEquals(Money(expectedFifoSum).formatIndian(includeSymbol = false), avgTotals[5].text)
        assertEquals(Money(expectedAvgSum).formatIndian(), avgSpec.kpiBoxes[1].value)
        assertEquals(Money(expectedFifoSum).formatIndian(), avgSpec.kpiBoxes[2].value)

        val fifoSpec = StockAndFinanceReportPdfGenerators.buildStockValuationSpec(
            items = allItems,
            metrics = metrics,
            periodLabel = "As of 01 Apr 2026",
            stockCostLayers = layers,
            costingMethod = StockCostingMethod.FIFO
        )
        assertEquals(Money(expectedAvgSum).formatIndian(includeSymbol = false), fifoSpec.footerTotalsRow!![4].text)
        assertEquals(Money(expectedFifoSum).formatIndian(includeSymbol = false), fifoSpec.footerTotalsRow!![5].text)
        val expectedSaleTotal = (15L * 2_400_00L) + (20L * 210_00L)
        assertEquals(Money(expectedSaleTotal - expectedFifoSum).formatIndian(), fifoSpec.kpiBoxes[3].value)
    }

    // -------------------------------------------------------------------------
    // 2. DEAD-STOCK LOGIC (NO MOVEMENT IN N DAYS)
    // -------------------------------------------------------------------------

    @Test
    fun deadStockLogic_identifiesInactivePositiveStockAndExcludesActiveZeroAndServices() {
        val dayMs = 86_400_000L
        val nowMs = baseEpochMs + 120L * dayMs

        val deadItem = ItemEntity(
            id = "dead_1", companyId = companyId, itemType = "PRODUCT",
            name = "Old Season Fan", itemCode = "SKU-DEAD", hsnSacCode = "8414",
            categoryName = "Appliances", primaryUnit = "PCS",
            purchasePricePaise = 1_200_00L, salePricePaise = 1_650_00L,
            currentStockQty = 8L, warehouseName = "Main Godown",
            createdAt = baseEpochMs, updatedAt = baseEpochMs
        )
        val activeItem = ItemEntity(
            id = "active_1", companyId = companyId, itemType = "PRODUCT",
            name = "Fast Moving Sugar", itemCode = "SKU-FAST", hsnSacCode = "1701",
            categoryName = "Staples", primaryUnit = "KG",
            purchasePricePaise = 42_00L, salePricePaise = 48_00L,
            currentStockQty = 50L, warehouseName = "Main Godown",
            createdAt = baseEpochMs, updatedAt = baseEpochMs
        )
        val zeroStockItem = ItemEntity(
            id = "zero_1", companyId = companyId, itemType = "PRODUCT",
            name = "Out of Stock Item", itemCode = "SKU-ZERO", hsnSacCode = "1006",
            categoryName = "Staples", primaryUnit = "PCS",
            purchasePricePaise = 100_00L, salePricePaise = 120_00L,
            currentStockQty = 0L, warehouseName = "Main Godown",
            createdAt = baseEpochMs, updatedAt = baseEpochMs
        )
        val serviceItem = ItemEntity(
            id = "srv_dead", companyId = companyId, itemType = "SERVICE",
            name = "Consulting", itemCode = "SRV-99", hsnSacCode = "9983",
            categoryName = "Services", primaryUnit = "NOS",
            purchasePricePaise = 0L, salePricePaise = 1_000_00L,
            currentStockQty = 10L, warehouseName = "Main Godown",
            createdAt = baseEpochMs, updatedAt = baseEpochMs
        )

        val ledger = listOf(
            StockLedgerEntity(
                id = "sl_dead", companyId = companyId, itemId = "dead_1", itemName = deadItem.name,
                warehouseId = "", warehouseName = "Main Godown",
                movementType = "PURCHASE_IN", voucherNumber = "PB-1001", qtyDelta = 8L, closingQty = 8L,
                unitRatePaise = 1_200_00L, movementDate = nowMs - 95L * dayMs,
                createdAt = nowMs - 95L * dayMs, updatedAt = nowMs - 95L * dayMs
            ),
            StockLedgerEntity(
                id = "sl_active", companyId = companyId, itemId = "active_1", itemName = activeItem.name,
                warehouseId = "", warehouseName = "Main Godown",
                movementType = "SALE_OUT", voucherNumber = "INV-1001", qtyDelta = -5L, closingQty = 50L,
                unitRatePaise = 42_00L, movementDate = nowMs - 10L * dayMs,
                createdAt = nowMs - 10L * dayMs, updatedAt = nowMs - 10L * dayMs
            )
        )

        val deadRows = StockValuationEngine.computeDeadStockItems(
            items = listOf(deadItem, activeItem, zeroStockItem, serviceItem),
            stockLedger = ledger,
            noMovementDays = 60,
            stockCostLayers = emptyList(),
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            nowMs = nowMs
        )

        assertEquals(1, deadRows.size)
        assertEquals("dead_1", deadRows[0].item.id)
        assertEquals(95, deadRows[0].daysWithoutMovement)
        assertEquals(8L * 1_200_00L, deadRows[0].stockValuePaise)

        val deadSpec = StockAndFinanceReportPdfGenerators.buildDeadStockSpec(
            items = listOf(deadItem, activeItem, zeroStockItem, serviceItem),
            stockLedger = ledger,
            noMovementDays = 60,
            stockCostLayers = emptyList(),
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            nowMs = nowMs
        )
        assertEquals(1, deadSpec.rows.size)
        assertEquals(Money(8L * 1_200_00L).formatIndian(), deadSpec.kpiBoxes[2].value)
    }

    // -------------------------------------------------------------------------
    // 3. RECONCILIATION DETECTS & ATOMICALLY FIXES CORRUPTED PARTY & STOCK + AUDIT LOG
    // -------------------------------------------------------------------------

    @Test
    fun reconciliation_detectsCorruptedPartyBalanceAndStock_fixesAtomicallyAndLogsAudit() = runBlocking {
        val partyId = "party_broken"
        val itemId = "item_broken"

        // Insert party with CORRUPTED balance (₹9,999 stored vs ₹2,500 ledger sum)
        db.step2Dao().upsertParty(
            PartyEntity(
                id = partyId, companyId = companyId, name = "Mehta Traders",
                partyType = "CUSTOMER", openingBalancePaise = 0L,
                currentBalancePaise = 9_999_00L, // CORRUPTED!
                createdAt = baseEpochMs, updatedAt = baseEpochMs
            )
        )
        db.step2Dao().upsertPartyLedgerEntry(
            PartyLedgerEntryEntity(
                id = "ple_1", companyId = companyId, partyId = partyId,
                entryDate = baseEpochMs, voucherType = "SALE_INVOICE", voucherNumber = "INV-1001",
                debitPaise = 4_000_00L, creditPaise = 0L,
                runningBalancePaise = 4_000_00L, createdAt = baseEpochMs, updatedAt = baseEpochMs
            )
        )
        db.step2Dao().upsertPartyLedgerEntry(
            PartyLedgerEntryEntity(
                id = "ple_2", companyId = companyId, partyId = partyId,
                entryDate = baseEpochMs + 1000L, voucherType = "PAYMENT_IN", voucherNumber = "RCPT-1001",
                debitPaise = 0L, creditPaise = 1_500_00L,
                runningBalancePaise = 1_000_00L, // Also intentionally wrong running balance
                createdAt = baseEpochMs + 1000L, updatedAt = baseEpochMs + 1000L
            )
        )

        // Insert item with CORRUPTED currentStockQty (99 stored vs 17 ledger sum: +25 - 8)
        db.step2Dao().upsertItem(
            ItemEntity(
                id = itemId, companyId = companyId, itemType = "PRODUCT",
                name = "Refined Oil Tin", itemCode = "SKU-BROKEN", hsnSacCode = "1514",
                categoryName = "Oils", primaryUnit = "TIN",
                salePricePaise = 2_200_00L, purchasePricePaise = 1_900_00L,
                openingStockQty = 25L, currentStockQty = 99L, // CORRUPTED!
                warehouseName = "Main Godown", createdAt = baseEpochMs, updatedAt = baseEpochMs
            )
        )
        db.step2Dao().upsertStockLedgerEntry(
            StockLedgerEntity(
                id = "sl_1", companyId = companyId, itemId = itemId, itemName = "Refined Oil Tin",
                warehouseId = "", warehouseName = "Main Godown",
                movementType = "OPENING", voucherNumber = "OPEN-STK", qtyDelta = 25L, closingQty = 25L,
                unitRatePaise = 1_900_00L, movementDate = baseEpochMs,
                createdAt = baseEpochMs, updatedAt = baseEpochMs
            )
        )
        db.step2Dao().upsertStockLedgerEntry(
            StockLedgerEntity(
                id = "sl_2", companyId = companyId, itemId = itemId, itemName = "Refined Oil Tin",
                warehouseId = "", warehouseName = "Main Godown",
                movementType = "SALE_OUT", voucherNumber = "INV-1001", qtyDelta = -8L, closingQty = 50L, // wrong closing qty too
                unitRatePaise = 1_900_00L, movementDate = baseEpochMs + 2000L,
                createdAt = baseEpochMs + 2000L, updatedAt = baseEpochMs + 2000L
            )
        )

        // Step A: Run reconciliation self-check -> MUST detect both mismatches
        val beforeReport = repository.runReconciliationCheck(companyId)
        assertFalse("Before fix, report must flag mismatches", beforeReport.isAllOk)
        assertEquals(1, beforeReport.partyMismatchCount)
        assertEquals(1, beforeReport.stockMismatchCount)
        assertEquals(2, beforeReport.totalMismatchCount)

        val brokenPartyRow = beforeReport.partyRows.first { it.partyId == partyId }
        assertEquals(9_999_00L, brokenPartyRow.storedBalancePaise)
        assertEquals(2_500_00L, brokenPartyRow.ledgerSumPaise)
        assertFalse(brokenPartyRow.isOk)

        val brokenStockRow = beforeReport.stockRows.first { it.itemId == itemId }
        assertEquals(99L, brokenStockRow.storedQty)
        assertEquals(17L, brokenStockRow.ledgerSumQty)
        assertFalse(brokenStockRow.isOk)

        // Step B: Fix atomically in one transaction
        val (fixedParties, fixedItems) = repository.fixReconciliationMismatches(companyId)
        assertEquals(1, fixedParties)
        assertEquals(1, fixedItems)

        // Step C: Verify repaired database values & clean second check
        val afterReport = repository.runReconciliationCheck(companyId)
        assertTrue("After fix, reconciliation must be clean", afterReport.isAllOk)
        assertEquals(0, afterReport.totalMismatchCount)

        val repairedParty = db.step3ADao().getAllPartiesNow(companyId).first { it.id == partyId }
        assertEquals(2_500_00L, repairedParty.currentBalancePaise)

        val repairedItem = db.step3ADao().getAllItemsNow(companyId).first { it.id == itemId }
        assertEquals(17L, repairedItem.currentStockQty)

        val repairedStockLedger = db.step3ADao().getStockLedgerForItemChronologicalNow(itemId)
        assertEquals(17L, repairedStockLedger.last().closingQty)

        // Step D: Verify immutable audit_log entry was written in the same transaction
        val auditLogs = db.coreDao().observeRecentAuditLogs(companyId).first()
        val recAudit = auditLogs.firstOrNull { it.action == "RECONCILIATION_FIX" }
        assertNotNull("RECONCILIATION_FIX must be recorded in audit_log", recAudit)
        assertTrue(recAudit!!.summary.contains("1 party"))
        assertTrue(recAudit.summary.contains("1 item stock"))
    }

    // -------------------------------------------------------------------------
    // 4. PDF RENDERING WITH 1, 40, AND 300 ROWS — ZERO OVERLAP & REPEATING HEADERS
    // -------------------------------------------------------------------------

    @Test
    fun stockValuationAndSummaryPdfs_render1_40_and300Rows_withZeroOverlapAndRepeatingHeaders() {
        val counts = listOf(1, 40, 300)
        for (count in counts) {
            val items = (1..count).map { idx ->
                ItemEntity(
                    id = "item_pdf_$idx",
                    companyId = companyId,
                    itemType = "PRODUCT",
                    name = "Product SKU-$idx Premium Grade Inventory Item",
                    itemCode = "SKU-%04d".format(idx),
                    hsnSacCode = "1006",
                    categoryName = if (idx % 2 == 0) "Staples" else "Oils",
                    primaryUnit = "PCS",
                    salePricePaise = (250L + idx * 5L) * 100L,
                    purchasePricePaise = (180L + idx * 4L) * 100L,
                    openingStockQty = 10L + (idx % 25),
                    currentStockQty = 10L + (idx % 25),
                    minStockAlertQty = 5L,
                    warehouseName = "Main Godown",
                    createdAt = baseEpochMs,
                    updatedAt = baseEpochMs
                )
            }
            val metrics = StockLedgerCalculator.computeRealTimeStockMetrics(items, emptyList())

            val valSpec = StockAndFinanceReportPdfGenerators.buildStockValuationSpec(
                items = items,
                metrics = metrics,
                periodLabel = "As of 01 Apr 2026",
                stockCostLayers = emptyList(),
                costingMethod = StockCostingMethod.WEIGHTED_AVERAGE
            )
            val valResult = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = valSpec,
                printSettings = PdfPrintSettings()
            )

            assertTrue("PDF file exists for $count rows", valResult.file.exists())
            assertEquals("Zero vertical overlap for $count rows", 0, valResult.audit.overlapCount)
            assertEquals("Zero horizontal overflow for $count rows", 0, valResult.audit.overflowCount)

            val header = ByteArray(5)
            FileInputStream(valResult.file).use { it.read(header) }
            assertEquals("%PDF-", String(header, StandardCharsets.US_ASCII))

            if (count >= 40) {
                assertTrue("Expected multi-page PDF for $count rows", valResult.pageCount >= 2)
                assertTrue(
                    "Table header must repeat on page 2 for $count rows (headers on ${valResult.audit.tableHeaderPages})",
                    2 in valResult.audit.tableHeaderPages && valResult.audit.tableHeaderPages.size >= 2
                )
            }

            val sumSpec = StockAndFinanceReportPdfGenerators.buildStockSummarySpec(
                items = items,
                metrics = metrics,
                periodLabel = "As of 01 Apr 2026",
                stockCostLayers = emptyList(),
                costingMethod = StockCostingMethod.FIFO
            )
            val sumResult = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = sumSpec,
                printSettings = PdfPrintSettings()
            )
            assertEquals("Zero overlap in Stock Summary ($count rows)", 0, sumResult.audit.overlapCount)
            assertEquals("Zero overflow in Stock Summary ($count rows)", 0, sumResult.audit.overflowCount)
            if (count >= 40) {
                assertTrue("Stock Summary repeats header on page 2 ($count rows)", 2 in sumResult.audit.tableHeaderPages)
            }
        }
    }

    @Test
    fun step4BNewReports_pdfExcelCsv_exportCleanlyWithZeroOverlap() {
        val nowMs = baseEpochMs + 100L * 86_400_000L
        val items = listOf(
            ItemEntity(
                id = "i1", companyId = companyId, itemType = "PRODUCT",
                name = "Ghee 1L Tin", itemCode = "SKU-G1", hsnSacCode = "0405",
                categoryName = "Dairy", primaryUnit = "TIN",
                salePricePaise = 650_00L, purchasePricePaise = 520_00L,
                currentStockQty = 12L, minStockAlertQty = 5L,
                warehouseName = "Main Godown", createdAt = baseEpochMs, updatedAt = baseEpochMs
            )
        )
        val batches = listOf(
            ItemBatchEntity(
                id = "b1", companyId = companyId, itemId = "i1", itemName = "Ghee 1L Tin",
                warehouseId = "", warehouseName = "Main Godown",
                batchNumber = "B-2026-A", mfgDate = baseEpochMs,
                expiryDate = nowMs + 15L * 86_400_000L, availableQty = 12L,
                purchasePricePaise = 520_00L, salePricePaise = 650_00L,
                createdAt = baseEpochMs, updatedAt = baseEpochMs
            )
        )
        val txns = listOf(
            TxnEntity(
                id = "t_sale", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-001", txnDate = nowMs,
                partyId = "c1", partyName = "Sharma Kirana", grandTotalPaise = 3_250_00L,
                taxableSubtotalPaise = 3_095_24L, totalTaxPaise = 154_76L,
                status = "Paid", createdAt = nowMs, updatedAt = nowMs
            ),
            TxnEntity(
                id = "t_pur", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
                docNumber = "PB-001", txnDate = nowMs,
                partyId = "s1", partyName = "Amul Distributors", grandTotalPaise = 5_200_00L,
                taxableSubtotalPaise = 4_952_38L, totalTaxPaise = 247_62L,
                status = "Paid", createdAt = nowMs, updatedAt = nowMs
            )
        )
        val lines = listOf(
            TxnLineEntity(
                id = "tl_1", companyId = companyId, txnId = "t_sale",
                itemId = "i1", itemName = "Ghee 1L Tin", qty = 5L, unit = "TIN",
                unitPricePaise = 650_00L, purchaseCostPaise = 520_00L,
                taxablePaise = 3_095_24L, lineTotalPaise = 3_250_00L,
                createdAt = nowMs, updatedAt = nowMs
            )
        )

        val data = ReportsScreenData(
            activeCompany = company,
            items = items,
            itemBatches = batches,
            transactions = txns,
            txnLines = lines,
            stockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE
        )

        val reportIds = listOf(
            "stock_summary",
            "stock_valuation",
            "low_stock",
            "dead_stock",
            "expiry_report",
            "item_movement_ledger",
            "item_wise_profit",
            "purchase_report",
            "party_wise_purchase"
        )

        for (id in reportIds) {
            val spec = ReportPdfCatalogHelper.buildReportSpec(
                reportId = id,
                data = data,
                datePreset = "All",
                filters = ReportFilterOptions(expiryHorizonDays = 365)
            )
            val pdfRes = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = spec,
                printSettings = PdfPrintSettings()
            )
            assertEquals("Zero overlap for $id", 0, pdfRes.audit.overlapCount)
            assertEquals("Zero overflow for $id", 0, pdfRes.audit.overflowCount)

            val xlsxFile = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, company, spec)
            assertTrue("XLSX must exist for $id", xlsxFile.exists() && xlsxFile.length() > 100L)

            val csvFile = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
            assertTrue("CSV must exist for $id", csvFile.exists() && csvFile.length() > 10L)
        }
    }

    // -------------------------------------------------------------------------
    // 5. STOCK ADJUSTMENT & GODOWN TRANSFER ATOMIC LEDGER + DAILY ALERT HELPER + UI
    // -------------------------------------------------------------------------

    @Test
    fun stockAdjustmentAndGodownTransfer_keepReconciliationClean_andAlertHelperFormatsCorrectly() = runBlocking {
        val itemId = "item_adj_1"
        val item = ItemEntity(
            id = itemId, companyId = companyId, itemType = "PRODUCT",
            name = "Sunflower Oil 5L", itemCode = "SKU-SO5", hsnSacCode = "1512",
            categoryName = "Oils", primaryUnit = "CAN",
            salePricePaise = 780_00L, purchasePricePaise = 690_00L,
            openingStockQty = 20L, currentStockQty = 20L, minStockAlertQty = 5L,
            warehouseName = "Main Godown", createdAt = baseEpochMs, updatedAt = baseEpochMs
        )
        db.step2Dao().saveItemWithDetailsInTransaction(item, null, emptyList(), emptyList(), emptyList())

        // Stock Adjustment: reduce 3 units due to DAMAGE
        db.step2Dao().recordStockAdjustmentInTransaction(
            StockAdjustmentEntity(
                id = "adj_1", companyId = companyId, itemId = itemId, itemName = item.name,
                warehouseId = "", warehouseName = "Main Godown",
                adjustmentType = "REDUCE", qty = 3L, reason = "DAMAGE",
                unitCostPaise = 690_00L, adjustmentDate = baseEpochMs + 10_000L,
                notes = "Damaged in transit", createdAt = baseEpochMs + 10_000L, updatedAt = baseEpochMs + 10_000L
            )
        )

        // Stock Transfer: move 5 units from Main Godown to Retail Counter (net stock delta = 0)
        db.step2Dao().recordStockTransferInTransaction(
            StockTransferEntity(
                id = "tr_1", companyId = companyId, transferNumber = "TRF-001",
                itemId = itemId, itemName = item.name,
                fromWarehouseId = "", fromWarehouseName = "Main Godown",
                toWarehouseId = "", toWarehouseName = "Retail Counter",
                qty = 5L, transferDate = baseEpochMs + 20_000L,
                notes = "Replenish retail counter", createdAt = baseEpochMs + 20_000L, updatedAt = baseEpochMs + 20_000L
            )
        )

        val report = repository.runReconciliationCheck(companyId)
        assertTrue("Reconciliation must remain 100% clean after Adjustment + Transfer", report.isAllOk)
        val itemRow = report.stockRows.first { it.itemId == itemId }
        assertEquals(17L, itemRow.storedQty)
        assertEquals(17L, itemRow.ledgerSumQty)

        // Verify Daily WorkManager notification helper formatting
        assertNull(StockAlertNotificationHelper.buildAlertMessage(0, 0))
        val msg = StockAlertNotificationHelper.buildAlertMessage(3, 2)
        assertNotNull(msg)
        assertTrue(msg!!.second.contains("3 low-stock"))
        assertTrue(msg.second.contains("2 batch"))
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun itemsScreen_rendersAll5SegmentsIncludingMovements_withoutCrash() {
        composeTestRule.setContent {
            VanijyaTheme {
                ItemsFoundationScreen(
                    data = ItemsScreenData(
                        activeCompany = company,
                        stockCostingMethod = StockCostingMethod.FIFO
                    )
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("items_stock_hub_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stock_filter_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("items_segment_2").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("movements_open_adjustment_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("movements_open_transfer_btn").assertIsDisplayed()
    }
}
