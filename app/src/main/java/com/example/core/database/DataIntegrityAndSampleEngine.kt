package com.example.core.database

import android.content.Context
import androidx.room.withTransaction
import com.example.core.backup.VbkDatabaseSnapshotHelper
import com.example.core.model.AppRole
import com.example.core.model.ReconciliationEngine
import com.example.core.model.ReconciliationReport
import com.example.core.model.RolePermissionDefaults
import com.example.core.model.SalesDocTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Complete offline health & integrity report for the active business database.
 */
data class DataIntegrityReport(
    val sqliteIntegrityOk: Boolean,
    val sqliteIntegrityMessage: String,
    val foreignKeyViolationCount: Int,
    val reconciliationReport: ReconciliationReport,
    val orphanTxnLineCount: Int,
    val negativeStockItemCount: Int,
    val missingDocNumberCount: Int,
    val databaseSizeBytes: Long,
    val schemaVersion: Int,
    val checkedAtMs: Long = System.currentTimeMillis()
) {
    val partyBalanceMismatches: Int get() = reconciliationReport.partyMismatchCount
    val stockQtyMismatches: Int get() = reconciliationReport.stockMismatchCount

    val totalIssueCount: Int
        get() = (if (sqliteIntegrityOk) 0 else 1) +
            foreignKeyViolationCount +
            partyBalanceMismatches +
            stockQtyMismatches +
            orphanTxnLineCount +
            negativeStockItemCount +
            missingDocNumberCount

    val isHealthy: Boolean get() = totalIssueCount == 0
}

/**
 * Offline Data Integrity & Repair tools (Step 9B Part e):
 * - SQLite PRAGMA integrity_check & foreign_key_check
 * - Party & Stock ledger balance verification (reusing [ReconciliationEngine])
 * - Orphan line item detection & safe soft-delete repair
 * - FTS4 global search index rebuild (`party_fts`, `item_fts`, `txn_fts`)
 * - Safe SQLite query planner optimization (`PRAGMA optimize` + `ANALYZE`)
 */
object DataIntegrityEngine {

    suspend fun runFullDiagnostics(
        context: Context,
        db: VanijyaDatabase,
        companyId: String
    ): DataIntegrityReport = withContext(Dispatchers.IO) {
        val sqlDb = db.openHelper.readableDatabase

        val integrityMsg = sqlDb.query("PRAGMA integrity_check").use { c ->
            if (c.moveToFirst()) c.getString(0).orEmpty() else "unknown"
        }
        val integrityOk = integrityMsg.equals("ok", ignoreCase = true)

        val fkViolations = sqlDb.query("PRAGMA foreign_key_check").use { c -> c.count }

        val s2 = db.step2Dao()
        val s9 = db.step9BDao()
        val reco = if (companyId.isBlank()) {
            ReconciliationReport(System.currentTimeMillis(), emptyList(), emptyList())
        } else {
            ReconciliationEngine.evaluate(
                parties = s2.getPartiesNow(companyId),
                partyLedgerEntries = s2.getAllPartyLedgerEntriesNow(companyId),
                items = s2.getItemsNow(companyId),
                stockLedger = s2.getAllStockLedgerNow(companyId)
            )
        }

        val orphans = if (companyId.isBlank()) 0 else runCatching { s9.countOrphanTxnLines(companyId) }.getOrDefault(0)
        val negStock = if (companyId.isBlank()) 0 else runCatching { s9.countNegativeStockItems(companyId) }.getOrDefault(0)
        val missingDocNo = if (companyId.isBlank()) 0 else runCatching { s9.countMissingDocNumberTxns(companyId) }.getOrDefault(0)

        val dbFile = context.getDatabasePath(VanijyaDatabase.DATABASE_NAME)
        val dbSize = if (dbFile != null && dbFile.exists()) dbFile.length() else 0L

        DataIntegrityReport(
            sqliteIntegrityOk = integrityOk,
            sqliteIntegrityMessage = integrityMsg,
            foreignKeyViolationCount = fkViolations,
            reconciliationReport = reco,
            orphanTxnLineCount = orphans,
            negativeStockItemCount = negStock,
            missingDocNumberCount = missingDocNo,
            databaseSizeBytes = dbSize,
            schemaVersion = VanijyaDatabase.CURRENT_SCHEMA_VERSION
        )
    }

    suspend fun rebuildSearchIndexes(db: VanijyaDatabase): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val sqlDb = db.openHelper.writableDatabase
            sqlDb.execSQL("INSERT INTO `party_fts`(`party_fts`) VALUES('rebuild')")
            sqlDb.execSQL("INSERT INTO `item_fts`(`item_fts`) VALUES('rebuild')")
            sqlDb.execSQL("INSERT INTO `txn_fts`(`txn_fts`) VALUES('rebuild')")
            true
        }.getOrDefault(false)
    }

    suspend fun optimizeDatabase(db: VanijyaDatabase): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val sqlDb = db.openHelper.writableDatabase
            sqlDb.execSQL("ANALYZE")
            sqlDb.query("PRAGMA optimize").use { /* consume */ }
            true
        }.getOrDefault(false)
    }

    suspend fun repairOrphanTxnLines(db: VanijyaDatabase, companyId: String): Int = withContext(Dispatchers.IO) {
        if (companyId.isBlank()) return@withContext 0
        val count = runCatching { db.step9BDao().countOrphanTxnLines(companyId) }.getOrDefault(0)
        if (count <= 0) return@withContext 0
        val now = System.currentTimeMillis()
        db.openHelper.writableDatabase.execSQL(
            """
            UPDATE txn_line
            SET is_deleted = 1, updated_at = ?
            WHERE company_id = ? AND is_deleted = 0
              AND txn_id NOT IN (SELECT id FROM txn WHERE company_id = ?)
            """.trimIndent(),
            arrayOf<Any>(now, companyId, companyId)
        )
        count
    }
}

/**
 * Isolated Sample Business Seeder (Step 9B Part e).
 *
 * Creates a clearly labeled demo company (`vanijya_sample_demo_firm` — "Vanijya Demo Traders (Sample)")
 * with 100% reconciled Indian GST parties, items, invoices, purchase bill, expenses, employees,
 * and party follow-ups — completely isolated from real user companies, with 1-tap clean deletion.
 */
object SampleBusinessSeeder {
    const val SAMPLE_COMPANY_ID = "vanijya_sample_demo_firm"
    const val SAMPLE_COMPANY_NAME = "Vanijya Demo Traders (Sample)"

    fun isSampleCompany(companyId: String?): Boolean = companyId == SAMPLE_COMPANY_ID

    suspend fun seedSampleBusiness(
        db: VanijyaDatabase,
        nowMs: Long = System.currentTimeMillis()
    ): CompanyEntity = withContext(Dispatchers.IO) {
        val dayMs = 86_400_000L
        val company = CompanyEntity(
            id = SAMPLE_COMPANY_ID,
            companyId = SAMPLE_COMPANY_ID,
            businessName = SAMPLE_COMPANY_NAME,
            legalName = "Vanijya Demo Traders Pvt. Ltd.",
            ownerName = "Demo Owner",
            address = "Plot 14, MIDC Industrial Area, Andheri East, Mumbai 400093",
            phone = "9820011223",
            email = "demo@vanijya.local",
            gstin = "27AABCV1234F1Z5",
            pan = "AABCV1234F",
            stateCode = "27",
            stateName = "Maharashtra",
            businessType = "Wholesale & Retail Trading",
            gstMode = "REGULAR_GST",
            fyStartMonth = 4,
            upiId = "demo.vanijya@upi",
            bankName = "State Bank of India",
            bankAccountNo = "30124567890",
            bankIfsc = "SBIN0001234",
            createdAt = nowMs - 15 * dayMs,
            updatedAt = nowMs
        )

        val whId = "${SAMPLE_COMPANY_ID}_wh_main"
        val p1Id = "${SAMPLE_COMPANY_ID}_party_1"
        val p2Id = "${SAMPLE_COMPANY_ID}_party_2"
        val p3Id = "${SAMPLE_COMPANY_ID}_party_3"
        val p4Id = "${SAMPLE_COMPANY_ID}_party_4"

        val i1Id = "${SAMPLE_COMPANY_ID}_item_1"
        val i2Id = "${SAMPLE_COMPANY_ID}_item_2"
        val i3Id = "${SAMPLE_COMPANY_ID}_item_3"
        val i4Id = "${SAMPLE_COMPANY_ID}_item_4"
        val i5Id = "${SAMPLE_COMPANY_ID}_item_5"
        val i6Id = "${SAMPLE_COMPANY_ID}_item_6"

        val inv1Id = "${SAMPLE_COMPANY_ID}_inv_1"
        val inv2Id = "${SAMPLE_COMPANY_ID}_inv_2"
        val pur1Id = "${SAMPLE_COMPANY_ID}_pur_1"

        // Reconciled party balances:
        // p1 (Customer): Inv1 ₹23,600 debit -> unpaid ₹23,600 (2,360,000 paise)
        // p2 (Customer): Inv2 ₹10,500 debit - ₹10,500 paid -> ₹0
        // p3 (Supplier): Pur1 ₹14,160 credit -> payable -₹14,160 (-1,416,000 paise)
        // p4 (Supplier): Opening ₹0 -> ₹0
        val parties = listOf(
            PartyEntity(
                id = p1Id, companyId = SAMPLE_COMPANY_ID, name = "Sharma Supermart",
                partyType = "CUSTOMER", phone = "9820456789", gstin = "27AADCS1234K1Z2",
                stateCode = "27", stateName = "Maharashtra", groupName = "Retailers",
                notes = "Shop 5, Linking Road, Bandra, Mumbai",
                openingBalancePaise = 0L, currentBalancePaise = 2_360_000L,
                creditLimitPaise = 10_000_000L, creditDays = 15,
                createdAt = nowMs - 12 * dayMs, updatedAt = nowMs
            ),
            PartyEntity(
                id = p2Id, companyId = SAMPLE_COMPANY_ID, name = "Patel Electronics",
                partyType = "CUSTOMER", phone = "9898123456", gstin = "24AABCP9876M1Z8",
                stateCode = "24", stateName = "Gujarat", groupName = "Wholesale",
                notes = "CG Road, Navrangpura, Ahmedabad",
                openingBalancePaise = 0L, currentBalancePaise = 0L,
                creditLimitPaise = 15_000_000L, creditDays = 30,
                createdAt = nowMs - 11 * dayMs, updatedAt = nowMs
            ),
            PartyEntity(
                id = p3Id, companyId = SAMPLE_COMPANY_ID, name = "Bharat Wholesale Distributors",
                partyType = "SUPPLIER", phone = "9811223344", gstin = "27AABCB5544L1Z1",
                stateCode = "27", stateName = "Maharashtra", groupName = "Distributors",
                notes = "APMC Market, Vashi, Navi Mumbai",
                openingBalancePaise = 0L, currentBalancePaise = -1_416_000L,
                creditDays = 30, createdAt = nowMs - 14 * dayMs, updatedAt = nowMs
            ),
            PartyEntity(
                id = p4Id, companyId = SAMPLE_COMPANY_ID, name = "Kalyani Packaging Co.",
                partyType = "SUPPLIER", phone = "9765432100", gstin = "27AABCK4321N1Z9",
                stateCode = "27", stateName = "Maharashtra", groupName = "Packaging",
                notes = "Bhiwandi Logistics Park, Thane",
                openingBalancePaise = 0L, currentBalancePaise = 0L,
                creditDays = 15, createdAt = nowMs - 10 * dayMs, updatedAt = nowMs
            )
        )

        // Items with reconciled opening/inward/outward stock
        val items = listOf(
            ItemEntity(
                id = i1Id, companyId = SAMPLE_COMPANY_ID, name = "Thermal Receipt Roll 80mm (Pack of 10)",
                itemCode = "TR-8010", barcode = "8901001001015", hsnSacCode = "4811",
                categoryName = "POS Supplies", primaryUnit = "PKT",
                salePricePaise = 100_000L, purchasePricePaise = 72_000L, mrpPaise = 120_000L,
                taxRateBps = 1800, openingStockQty = 50L, currentStockQty = 30L, minStockAlertQty = 15L,
                createdAt = nowMs - 14 * dayMs, updatedAt = nowMs
            ),
            ItemEntity(
                id = i2Id, companyId = SAMPLE_COMPANY_ID, name = "Wireless 2D Barcode Scanner",
                itemCode = "BS-2D01", barcode = "8901001001022", hsnSacCode = "8471",
                categoryName = "Hardware", primaryUnit = "PCS",
                salePricePaise = 250_000L, purchasePricePaise = 185_000L, mrpPaise = 299_900L,
                taxRateBps = 1800, openingStockQty = 12L, currentStockQty = 16L, minStockAlertQty = 5L,
                createdAt = nowMs - 14 * dayMs, updatedAt = nowMs
            ),
            ItemEntity(
                id = i3Id, companyId = SAMPLE_COMPANY_ID, name = "Premium Basmati Rice 25kg Bag",
                itemCode = "BR-25KG", barcode = "8901001001039", hsnSacCode = "1006",
                categoryName = "Groceries", primaryUnit = "BAG",
                salePricePaise = 200_000L, purchasePricePaise = 165_000L, mrpPaise = 230_000L,
                taxRateBps = 500, openingStockQty = 20L, currentStockQty = 15L, minStockAlertQty = 10L,
                createdAt = nowMs - 13 * dayMs, updatedAt = nowMs
            ),
            ItemEntity(
                id = i4Id, companyId = SAMPLE_COMPANY_ID, name = "Corrugated Shipping Box 12×10×8",
                itemCode = "CB-1210", barcode = "8901001001046", hsnSacCode = "4819",
                categoryName = "Packaging", primaryUnit = "PCS",
                salePricePaise = 4_500L, purchasePricePaise = 2_800L, mrpPaise = 6_000L,
                taxRateBps = 1200, openingStockQty = 100L, currentStockQty = 100L, minStockAlertQty = 40L,
                createdAt = nowMs - 13 * dayMs, updatedAt = nowMs
            ),
            ItemEntity(
                id = i5Id, companyId = SAMPLE_COMPANY_ID, name = "Bluetooth 58mm Thermal Printer",
                itemCode = "TP-58BT", barcode = "8901001001053", hsnSacCode = "8443",
                categoryName = "Hardware", primaryUnit = "PCS",
                salePricePaise = 320_000L, purchasePricePaise = 240_000L, mrpPaise = 380_000L,
                taxRateBps = 1800, openingStockQty = 4L, currentStockQty = 4L, minStockAlertQty = 5L, // Low stock!
                createdAt = nowMs - 12 * dayMs, updatedAt = nowMs
            ),
            ItemEntity(
                id = i6Id, companyId = SAMPLE_COMPANY_ID, name = "Annual Billing Setup & Support",
                itemCode = "SRV-AMC", barcode = "", hsnSacCode = "9983",
                categoryName = "Services", primaryUnit = "NOS", itemType = "SERVICE",
                salePricePaise = 150_000L, purchasePricePaise = 0L, mrpPaise = 150_000L,
                taxRateBps = 1800, openingStockQty = 0L, currentStockQty = 0L, minStockAlertQty = 0L,
                createdAt = nowMs - 12 * dayMs, updatedAt = nowMs
            )
        )

        val stockLedger = listOf(
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_1", SAMPLE_COMPANY_ID, i1Id, items[0].name, whId, "Main Godown", "", "OPENING", "OPEN", 50L, 50L, 72_000L, nowMs - 14 * dayMs, "Opening stock", nowMs - 14 * dayMs, nowMs - 14 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_2", SAMPLE_COMPANY_ID, i1Id, items[0].name, whId, "Main Godown", "", "SALE_OUT", "DEMO/26-27/001", -20L, 30L, 100_000L, nowMs - 5 * dayMs, "Sale to Sharma Supermart", nowMs - 5 * dayMs, nowMs - 5 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_3", SAMPLE_COMPANY_ID, i2Id, items[1].name, whId, "Main Godown", "", "OPENING", "OPEN", 12L, 12L, 185_000L, nowMs - 14 * dayMs, "Opening stock", nowMs - 14 * dayMs, nowMs - 14 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_4", SAMPLE_COMPANY_ID, i2Id, items[1].name, whId, "Main Godown", "", "PURCHASE_IN", "PUR/DEMO/001", 4L, 16L, 185_000L, nowMs - 7 * dayMs, "Purchase from Bharat Wholesale", nowMs - 7 * dayMs, nowMs - 7 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_5", SAMPLE_COMPANY_ID, i3Id, items[2].name, whId, "Main Godown", "", "OPENING", "OPEN", 20L, 20L, 165_000L, nowMs - 13 * dayMs, "Opening stock", nowMs - 13 * dayMs, nowMs - 13 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_6", SAMPLE_COMPANY_ID, i3Id, items[2].name, whId, "Main Godown", "", "SALE_OUT", "DEMO/26-27/002", -5L, 15L, 200_000L, nowMs - 2 * dayMs, "Sale to Patel Electronics", nowMs - 2 * dayMs, nowMs - 2 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_7", SAMPLE_COMPANY_ID, i4Id, items[3].name, whId, "Main Godown", "", "OPENING", "OPEN", 100L, 100L, 2_800L, nowMs - 13 * dayMs, "Opening stock", nowMs - 13 * dayMs, nowMs - 13 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_8", SAMPLE_COMPANY_ID, i5Id, items[4].name, whId, "Main Godown", "", "OPENING", "OPEN", 4L, 4L, 240_000L, nowMs - 12 * dayMs, "Opening stock", nowMs - 12 * dayMs, nowMs - 12 * dayMs)
        )

        // Transactions
        val inv1 = TxnEntity(
            id = inv1Id, companyId = SAMPLE_COMPANY_ID, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "DEMO/26-27/001", txnDate = nowMs - 5 * dayMs, dueDate = nowMs + 10 * dayMs,
            partyId = p1Id, partyName = parties[0].name, partyGstin = parties[0].gstin, partyPhone = parties[0].phone,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra", supplyType = "INTRA_STATE",
            taxableSubtotalPaise = 2_000_000L, cgstTotalPaise = 180_000L, sgstTotalPaise = 180_000L,
            totalTaxPaise = 360_000L, grandTotalPaise = 2_360_000L, paidAmountPaise = 0L, balanceAmountPaise = 2_360_000L,
            status = "Unpaid", soldBy = "Demo Owner", createdAt = nowMs - 5 * dayMs, updatedAt = nowMs - 5 * dayMs
        )
        val inv2 = TxnEntity(
            id = inv2Id, companyId = SAMPLE_COMPANY_ID, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "DEMO/26-27/002", txnDate = nowMs - 2 * dayMs, dueDate = nowMs + 28 * dayMs,
            partyId = p2Id, partyName = parties[1].name, partyGstin = parties[1].gstin, partyPhone = parties[1].phone,
            placeOfSupplyStateCode = "24", placeOfSupplyStateName = "Gujarat", supplyType = "INTER_STATE",
            taxableSubtotalPaise = 1_000_000L, igstTotalPaise = 50_000L,
            totalTaxPaise = 50_000L, grandTotalPaise = 1_050_000L, paidAmountPaise = 1_050_000L, balanceAmountPaise = 0L,
            status = "Paid", soldBy = "Demo Owner", createdAt = nowMs - 2 * dayMs, updatedAt = nowMs - 2 * dayMs
        )
        val pur1 = TxnEntity(
            id = pur1Id, companyId = SAMPLE_COMPANY_ID, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PUR/DEMO/001", txnDate = nowMs - 7 * dayMs, dueDate = nowMs + 23 * dayMs,
            partyId = p3Id, partyName = parties[2].name, partyGstin = parties[2].gstin, partyPhone = parties[2].phone,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra", supplyType = "INTRA_STATE",
            taxableSubtotalPaise = 1_200_000L, cgstTotalPaise = 108_000L, sgstTotalPaise = 108_000L,
            totalTaxPaise = 216_000L, grandTotalPaise = 1_416_000L, paidAmountPaise = 0L, balanceAmountPaise = 1_416_000L,
            status = "Unpaid", soldBy = "Demo Owner", createdAt = nowMs - 7 * dayMs, updatedAt = nowMs - 7 * dayMs
        )

        val partyLedger = listOf(
            PartyLedgerEntryEntity("${SAMPLE_COMPANY_ID}_pl_1", SAMPLE_COMPANY_ID, p1Id, inv1.txnDate, "SALE_INVOICE", inv1.docNumber, debitPaise = 2_360_000L, creditPaise = 0L, runningBalancePaise = 2_360_000L, dueDate = inv1.dueDate, isSettled = false, createdAt = inv1.createdAt, updatedAt = inv1.updatedAt),
            PartyLedgerEntryEntity("${SAMPLE_COMPANY_ID}_pl_2", SAMPLE_COMPANY_ID, p2Id, inv2.txnDate, "SALE_INVOICE", inv2.docNumber, debitPaise = 1_050_000L, creditPaise = 0L, runningBalancePaise = 1_050_000L, dueDate = inv2.dueDate, isSettled = true, createdAt = inv2.createdAt, updatedAt = inv2.updatedAt),
            PartyLedgerEntryEntity("${SAMPLE_COMPANY_ID}_pl_3", SAMPLE_COMPANY_ID, p2Id, inv2.txnDate, "PAYMENT_IN", "RCP/DEMO/001", debitPaise = 0L, creditPaise = 1_050_000L, runningBalancePaise = 0L, isSettled = true, createdAt = inv2.createdAt, updatedAt = inv2.updatedAt),
            PartyLedgerEntryEntity("${SAMPLE_COMPANY_ID}_pl_4", SAMPLE_COMPANY_ID, p3Id, pur1.txnDate, "PURCHASE_BILL", pur1.docNumber, debitPaise = 0L, creditPaise = 1_416_000L, runningBalancePaise = -1_416_000L, dueDate = pur1.dueDate, isSettled = false, createdAt = pur1.createdAt, updatedAt = pur1.updatedAt)
        )

        val txnLines = listOf(
            TxnLineEntity(
                id = "${inv1Id}_l1", companyId = SAMPLE_COMPANY_ID, txnId = inv1Id, lineIndex = 0,
                itemId = i1Id, itemName = items[0].name, itemCode = items[0].itemCode, hsnSacCode = items[0].hsnSacCode,
                qty = 20L, unit = "PKT", unitPricePaise = 100_000L,
                taxablePaise = 2_000_000L, taxRateBps = 1800, cgstPaise = 180_000L, sgstPaise = 180_000L,
                lineTotalPaise = 2_360_000L, createdAt = inv1.createdAt, updatedAt = inv1.updatedAt
            ),
            TxnLineEntity(
                id = "${inv2Id}_l1", companyId = SAMPLE_COMPANY_ID, txnId = inv2Id, lineIndex = 0,
                itemId = i3Id, itemName = items[2].name, itemCode = items[2].itemCode, hsnSacCode = items[2].hsnSacCode,
                qty = 5L, unit = "BAG", unitPricePaise = 200_000L,
                taxablePaise = 1_000_000L, taxRateBps = 500, igstPaise = 50_000L,
                lineTotalPaise = 1_050_000L, createdAt = inv2.createdAt, updatedAt = inv2.updatedAt
            ),
            TxnLineEntity(
                id = "${pur1Id}_l1", companyId = SAMPLE_COMPANY_ID, txnId = pur1Id, lineIndex = 0,
                itemId = i2Id, itemName = items[1].name, itemCode = items[1].itemCode, hsnSacCode = items[1].hsnSacCode,
                qty = 4L, unit = "PCS", unitPricePaise = 300_000L,
                taxablePaise = 1_200_000L, taxRateBps = 1800, cgstPaise = 108_000L, sgstPaise = 108_000L,
                lineTotalPaise = 1_416_000L, createdAt = pur1.createdAt, updatedAt = pur1.updatedAt
            )
        )

        val expenses = listOf(
            ExpenseEntity(
                id = "${SAMPLE_COMPANY_ID}_exp_1", companyId = SAMPLE_COMPANY_ID,
                expenseNumber = "EXP/DEMO/001", expenseDate = nowMs - 4 * dayMs,
                categoryName = "Electricity & Utilities", amountPaise = 320_000L,
                taxablePaise = 320_000L, vendorName = "Adani Electricity Mumbai",
                paymentMode = "UPI", note = "Monthly warehouse power bill",
                createdAt = nowMs - 4 * dayMs, updatedAt = nowMs - 4 * dayMs
            ),
            ExpenseEntity(
                id = "${SAMPLE_COMPANY_ID}_exp_2", companyId = SAMPLE_COMPANY_ID,
                expenseNumber = "EXP/DEMO/002", expenseDate = nowMs - 1 * dayMs,
                categoryName = "Transport & Freight", amountPaise = 145_000L,
                taxablePaise = 145_000L, vendorName = "SafeExpress Logistics",
                paymentMode = "CASH", note = "Local delivery tempo charges",
                createdAt = nowMs - 1 * dayMs, updatedAt = nowMs - 1 * dayMs
            )
        )

        val employees = listOf(
            EmployeeEntity(
                id = "${SAMPLE_COMPANY_ID}_emp_1", companyId = SAMPLE_COMPANY_ID,
                employeeCode = "EMP-001", fullName = "Aarav Kulkarni",
                phone = "9820778899", department = "Sales", role = "Store Executive",
                basicPayPaise = 1_600_000L, monthlyGrossPaise = 2_200_000L, monthlyNetPaise = 2_200_000L,
                status = "ACTIVE", joiningDateMs = nowMs - 180 * dayMs,
                createdAt = nowMs - 10 * dayMs, updatedAt = nowMs
            ),
            EmployeeEntity(
                id = "${SAMPLE_COMPANY_ID}_emp_2", companyId = SAMPLE_COMPANY_ID,
                employeeCode = "EMP-002", fullName = "Meera Deshmukh",
                phone = "9820665544", department = "Accounts", role = "Billing Operator",
                basicPayPaise = 1_800_000L, monthlyGrossPaise = 2_500_000L, monthlyNetPaise = 2_500_000L,
                status = "ACTIVE", joiningDateMs = nowMs - 120 * dayMs,
                createdAt = nowMs - 10 * dayMs, updatedAt = nowMs
            )
        )

        val partyNotes = listOf(
            PartyNoteEntity(
                id = "${SAMPLE_COMPANY_ID}_pn_1", companyId = SAMPLE_COMPANY_ID,
                partyId = p1Id, partyName = parties[0].name,
                noteText = "Follow up on DEMO/26-27/001 payment (₹23,600) — owner promised NEFT transfer.",
                followUpAtMs = nowMs - dayMs, isCompleted = false,
                createdBy = "Demo Owner", createdAt = nowMs - 3 * dayMs, updatedAt = nowMs - 3 * dayMs
            ),
            PartyNoteEntity(
                id = "${SAMPLE_COMPANY_ID}_pn_2", companyId = SAMPLE_COMPANY_ID,
                partyId = p2Id, partyName = parties[1].name,
                noteText = "Send revised wholesale price catalogue for Q2 order of Barcode Scanners.",
                followUpAtMs = nowMs + 2 * dayMs, isCompleted = false,
                createdBy = "Demo Owner", createdAt = nowMs - dayMs, updatedAt = nowMs - dayMs
            ),
            PartyNoteEntity(
                id = "${SAMPLE_COMPANY_ID}_pn_3", companyId = SAMPLE_COMPANY_ID,
                partyId = p3Id, partyName = parties[2].name,
                noteText = "Confirmed 30-day credit terms on hardware restock.",
                followUpAtMs = null, isCompleted = true,
                createdBy = "Demo Owner", createdAt = nowMs - 7 * dayMs, updatedAt = nowMs - 6 * dayMs
            )
        )

        val defaultPerms = AppRole.entries.flatMap { role ->
            RolePermissionDefaults.defaultPermissionsForRole(role).map { mp ->
                RolePermissionEntity(
                    id = "${SAMPLE_COMPANY_ID}_${role.name}_${mp.module.name}",
                    companyId = SAMPLE_COMPANY_ID,
                    role = role.name,
                    module = mp.module.name,
                    canView = mp.canView,
                    canCreate = mp.canCreate,
                    canEdit = mp.canEdit,
                    canDelete = mp.canDelete,
                    canExport = mp.canExport,
                    createdAt = nowMs,
                    updatedAt = nowMs
                )
            }
        }

        db.withTransaction {
            db.coreDao().upsertCompany(company)
            db.coreDao().upsertRolePermissions(defaultPerms)
            db.step2Dao().upsertWarehouse(
                WarehouseEntity(
                    id = whId, companyId = SAMPLE_COMPANY_ID, name = "Main Godown",
                    address = company.address, isPrimary = true,
                    createdAt = nowMs - 15 * dayMs, updatedAt = nowMs
                )
            )
            db.step2Dao().upsertParties(parties)
            db.step2Dao().upsertPartyLedgerEntries(partyLedger)
            db.step2Dao().upsertItems(items)
            db.step2Dao().upsertStockLedgerEntries(stockLedger)
            db.step3ADao().upsertTxn(inv1)
            db.step3ADao().upsertTxn(inv2)
            db.step3ADao().upsertTxn(pur1)
            db.step3ADao().upsertTxnLines(txnLines)
            expenses.forEach { db.step5BDao().upsertExpense(it) }
            employees.forEach { db.step6ADao().upsertEmployee(it) }
            partyNotes.forEach { db.step9BDao().upsertPartyNote(it) }
        }

        DataIntegrityEngine.rebuildSearchIndexes(db)
        company
    }

    /**
     * Removes ONLY records belonging to [SAMPLE_COMPANY_ID] across every table in the database.
     * Never modifies or touches any real business data.
     */
    suspend fun deleteSampleBusiness(db: VanijyaDatabase): Boolean = withContext(Dispatchers.IO) {
        db.withTransaction {
            val sqlDb = db.openHelper.writableDatabase
            val tablesWithCompanyId = mutableListOf<String>()
            sqlDb.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { c ->
                while (c.moveToNext()) {
                    val table = c.getString(0) ?: continue
                    if (VbkDatabaseSnapshotHelper.isExcludedFtsOrInternalTable(table)) continue
                    var hasCompanyId = false
                    sqlDb.query("PRAGMA table_info(`$table`)").use { cols ->
                        while (cols.moveToNext()) {
                            if (cols.getString(1) == "company_id") {
                                hasCompanyId = true
                                break
                            }
                        }
                    }
                    if (hasCompanyId) tablesWithCompanyId.add(table)
                }
            }
            tablesWithCompanyId.forEach { table ->
                sqlDb.execSQL("DELETE FROM `$table` WHERE company_id = ?", arrayOf(SAMPLE_COMPANY_ID))
            }
            sqlDb.execSQL("DELETE FROM `company` WHERE id = ?", arrayOf(SAMPLE_COMPANY_ID))
        }
        DataIntegrityEngine.rebuildSearchIndexes(db)
        true
    }
}
