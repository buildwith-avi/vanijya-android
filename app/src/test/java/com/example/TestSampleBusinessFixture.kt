package com.example

import androidx.room.withTransaction
import com.example.core.backup.VbkDatabaseSnapshotHelper
import com.example.core.database.CompanyEntity
import com.example.core.database.DataIntegrityEngine
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PartyNoteEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.database.WarehouseEntity
import com.example.core.model.AppRole
import com.example.core.model.RolePermissionDefaults
import com.example.core.model.SalesDocTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Test-only multi-entity business fixture (moved strictly out of production `src/main`).
 * Used exclusively by Robolectric tests to verify data integrity checks, orphan repair,
 * and cross-company isolation.
 */
object TestSampleBusinessFixture {
    const val SAMPLE_COMPANY_ID = "test_fixture_isolated_firm"
    const val SAMPLE_COMPANY_NAME = "Test Fixture Traders"

    suspend fun seedSampleBusiness(
        db: VanijyaDatabase,
        nowMs: Long = System.currentTimeMillis()
    ): CompanyEntity = withContext(Dispatchers.IO) {
        val dayMs = 86_400_000L
        val company = CompanyEntity(
            id = SAMPLE_COMPANY_ID,
            companyId = SAMPLE_COMPANY_ID,
            businessName = SAMPLE_COMPANY_NAME,
            legalName = "Test Fixture Traders Pvt. Ltd.",
            ownerName = "Test Owner",
            address = "Unit 1, Test Industrial Estate",
            phone = "9000000001",
            email = "test@fixture.local",
            gstin = "27AABCV1234F1Z5",
            pan = "AABCV1234F",
            stateCode = "27",
            stateName = "Maharashtra",
            businessType = "Wholesale & Retail Trading",
            gstMode = "REGULAR_GST",
            fyStartMonth = 4,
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

        val inv1Id = "${SAMPLE_COMPANY_ID}_inv_1"
        val inv2Id = "${SAMPLE_COMPANY_ID}_inv_2"
        val pur1Id = "${SAMPLE_COMPANY_ID}_pur_1"

        val parties = listOf(
            PartyEntity(
                id = p1Id, companyId = SAMPLE_COMPANY_ID, name = "Fixture Customer A",
                partyType = "CUSTOMER", phone = "9000000011", gstin = "27AADCS1234K1Z2",
                stateCode = "27", stateName = "Maharashtra", groupName = "Retailers",
                openingBalancePaise = 0L, currentBalancePaise = 2_360_000L,
                creditLimitPaise = 10_000_000L, creditDays = 15,
                createdAt = nowMs - 12 * dayMs, updatedAt = nowMs
            ),
            PartyEntity(
                id = p2Id, companyId = SAMPLE_COMPANY_ID, name = "Fixture Customer B",
                partyType = "CUSTOMER", phone = "9000000012", gstin = "24AABCP9876M1Z8",
                stateCode = "24", stateName = "Gujarat", groupName = "Wholesale",
                openingBalancePaise = 0L, currentBalancePaise = 0L,
                creditLimitPaise = 15_000_000L, creditDays = 30,
                createdAt = nowMs - 11 * dayMs, updatedAt = nowMs
            ),
            PartyEntity(
                id = p3Id, companyId = SAMPLE_COMPANY_ID, name = "Fixture Supplier A",
                partyType = "SUPPLIER", phone = "9000000013", gstin = "27AABCB5544L1Z1",
                stateCode = "27", stateName = "Maharashtra", groupName = "Distributors",
                openingBalancePaise = 0L, currentBalancePaise = -1_416_000L,
                creditDays = 30, createdAt = nowMs - 14 * dayMs, updatedAt = nowMs
            ),
            PartyEntity(
                id = p4Id, companyId = SAMPLE_COMPANY_ID, name = "Fixture Supplier B",
                partyType = "SUPPLIER", phone = "9000000014", gstin = "27AABCK4321N1Z9",
                stateCode = "27", stateName = "Maharashtra", groupName = "Packaging",
                openingBalancePaise = 0L, currentBalancePaise = 0L,
                creditDays = 15, createdAt = nowMs - 10 * dayMs, updatedAt = nowMs
            )
        )

        val items = listOf(
            ItemEntity(
                id = i1Id, companyId = SAMPLE_COMPANY_ID, name = "Fixture Product A",
                itemCode = "FIX-001", barcode = "8901001001015", hsnSacCode = "4811",
                categoryName = "Supplies", primaryUnit = "PKT",
                salePricePaise = 100_000L, purchasePricePaise = 72_000L, mrpPaise = 120_000L,
                taxRateBps = 1800, openingStockQty = 50L, currentStockQty = 30L, minStockAlertQty = 15L,
                createdAt = nowMs - 14 * dayMs, updatedAt = nowMs
            ),
            ItemEntity(
                id = i2Id, companyId = SAMPLE_COMPANY_ID, name = "Fixture Product B",
                itemCode = "FIX-002", barcode = "8901001001022", hsnSacCode = "8471",
                categoryName = "Hardware", primaryUnit = "PCS",
                salePricePaise = 250_000L, purchasePricePaise = 185_000L, mrpPaise = 299_900L,
                taxRateBps = 1800, openingStockQty = 12L, currentStockQty = 16L, minStockAlertQty = 5L,
                createdAt = nowMs - 14 * dayMs, updatedAt = nowMs
            ),
            ItemEntity(
                id = i3Id, companyId = SAMPLE_COMPANY_ID, name = "Fixture Product C",
                itemCode = "FIX-003", barcode = "8901001001039", hsnSacCode = "1006",
                categoryName = "Groceries", primaryUnit = "BAG",
                salePricePaise = 200_000L, purchasePricePaise = 165_000L, mrpPaise = 230_000L,
                taxRateBps = 500, openingStockQty = 20L, currentStockQty = 15L, minStockAlertQty = 10L,
                createdAt = nowMs - 13 * dayMs, updatedAt = nowMs
            )
        )

        val stockLedger = listOf(
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_1", SAMPLE_COMPANY_ID, i1Id, items[0].name, whId, "Main Store", "", "OPENING", "OPEN", 50L, 50L, 72_000L, nowMs - 14 * dayMs, "Opening stock", nowMs - 14 * dayMs, nowMs - 14 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_2", SAMPLE_COMPANY_ID, i1Id, items[0].name, whId, "Main Store", "", "SALE_OUT", "FIX/26-27/001", -20L, 30L, 100_000L, nowMs - 5 * dayMs, "Sale", nowMs - 5 * dayMs, nowMs - 5 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_3", SAMPLE_COMPANY_ID, i2Id, items[1].name, whId, "Main Store", "", "OPENING", "OPEN", 12L, 12L, 185_000L, nowMs - 14 * dayMs, "Opening stock", nowMs - 14 * dayMs, nowMs - 14 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_4", SAMPLE_COMPANY_ID, i2Id, items[1].name, whId, "Main Store", "", "PURCHASE_IN", "PUR/FIX/001", 4L, 16L, 185_000L, nowMs - 7 * dayMs, "Purchase", nowMs - 7 * dayMs, nowMs - 7 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_5", SAMPLE_COMPANY_ID, i3Id, items[2].name, whId, "Main Store", "", "OPENING", "OPEN", 20L, 20L, 165_000L, nowMs - 13 * dayMs, "Opening stock", nowMs - 13 * dayMs, nowMs - 13 * dayMs),
            StockLedgerEntity("${SAMPLE_COMPANY_ID}_sl_6", SAMPLE_COMPANY_ID, i3Id, items[2].name, whId, "Main Store", "", "SALE_OUT", "FIX/26-27/002", -5L, 15L, 200_000L, nowMs - 2 * dayMs, "Sale", nowMs - 2 * dayMs, nowMs - 2 * dayMs)
        )

        val inv1 = TxnEntity(
            id = inv1Id, companyId = SAMPLE_COMPANY_ID, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "FIX/26-27/001", txnDate = nowMs - 5 * dayMs, dueDate = nowMs + 10 * dayMs,
            partyId = p1Id, partyName = parties[0].name, partyGstin = parties[0].gstin, partyPhone = parties[0].phone,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra", supplyType = "INTRA_STATE",
            taxableSubtotalPaise = 2_000_000L, cgstTotalPaise = 180_000L, sgstTotalPaise = 180_000L,
            totalTaxPaise = 360_000L, grandTotalPaise = 2_360_000L, paidAmountPaise = 0L, balanceAmountPaise = 2_360_000L,
            status = "Unpaid", soldBy = "Owner", createdAt = nowMs - 5 * dayMs, updatedAt = nowMs - 5 * dayMs
        )
        val inv2 = TxnEntity(
            id = inv2Id, companyId = SAMPLE_COMPANY_ID, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "FIX/26-27/002", txnDate = nowMs - 2 * dayMs, dueDate = nowMs + 28 * dayMs,
            partyId = p2Id, partyName = parties[1].name, partyGstin = parties[1].gstin, partyPhone = parties[1].phone,
            placeOfSupplyStateCode = "24", placeOfSupplyStateName = "Gujarat", supplyType = "INTER_STATE",
            taxableSubtotalPaise = 1_000_000L, igstTotalPaise = 50_000L,
            totalTaxPaise = 50_000L, grandTotalPaise = 1_050_000L, paidAmountPaise = 1_050_000L, balanceAmountPaise = 0L,
            status = "Paid", soldBy = "Owner", createdAt = nowMs - 2 * dayMs, updatedAt = nowMs - 2 * dayMs
        )
        val pur1 = TxnEntity(
            id = pur1Id, companyId = SAMPLE_COMPANY_ID, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PUR/FIX/001", txnDate = nowMs - 7 * dayMs, dueDate = nowMs + 23 * dayMs,
            partyId = p3Id, partyName = parties[2].name, partyGstin = parties[2].gstin, partyPhone = parties[2].phone,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra", supplyType = "INTRA_STATE",
            taxableSubtotalPaise = 1_200_000L, cgstTotalPaise = 108_000L, sgstTotalPaise = 108_000L,
            totalTaxPaise = 216_000L, grandTotalPaise = 1_416_000L, paidAmountPaise = 0L, balanceAmountPaise = 1_416_000L,
            status = "Unpaid", soldBy = "Owner", createdAt = nowMs - 7 * dayMs, updatedAt = nowMs - 7 * dayMs
        )

        val partyLedger = listOf(
            PartyLedgerEntryEntity("${SAMPLE_COMPANY_ID}_pl_1", SAMPLE_COMPANY_ID, p1Id, inv1.txnDate, "SALE_INVOICE", inv1.docNumber, debitPaise = 2_360_000L, creditPaise = 0L, runningBalancePaise = 2_360_000L, dueDate = inv1.dueDate, isSettled = false, createdAt = inv1.createdAt, updatedAt = inv1.updatedAt),
            PartyLedgerEntryEntity("${SAMPLE_COMPANY_ID}_pl_2", SAMPLE_COMPANY_ID, p2Id, inv2.txnDate, "SALE_INVOICE", inv2.docNumber, debitPaise = 1_050_000L, creditPaise = 0L, runningBalancePaise = 1_050_000L, dueDate = inv2.dueDate, isSettled = true, createdAt = inv2.createdAt, updatedAt = inv2.updatedAt),
            PartyLedgerEntryEntity("${SAMPLE_COMPANY_ID}_pl_3", SAMPLE_COMPANY_ID, p2Id, inv2.txnDate, "PAYMENT_IN", "RCP/FIX/001", debitPaise = 0L, creditPaise = 1_050_000L, runningBalancePaise = 0L, isSettled = true, createdAt = inv2.createdAt, updatedAt = inv2.updatedAt),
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
                expenseNumber = "EXP/FIX/001", expenseDate = nowMs - 4 * dayMs,
                categoryName = "Electricity & Utilities", amountPaise = 320_000L,
                taxablePaise = 320_000L, vendorName = "Utility Provider",
                paymentMode = "UPI", note = "Power bill",
                createdAt = nowMs - 4 * dayMs, updatedAt = nowMs - 4 * dayMs
            )
        )

        val employees = listOf(
            EmployeeEntity(
                id = "${SAMPLE_COMPANY_ID}_emp_1", companyId = SAMPLE_COMPANY_ID,
                employeeCode = "EMP-001", fullName = "Fixture Staff A",
                phone = "9000000021", department = "Sales", role = "Executive",
                basicPayPaise = 1_600_000L, monthlyGrossPaise = 2_200_000L, monthlyNetPaise = 2_200_000L,
                status = "ACTIVE", joiningDateMs = nowMs - 180 * dayMs,
                createdAt = nowMs - 10 * dayMs, updatedAt = nowMs
            )
        )

        val partyNotes = listOf(
            PartyNoteEntity(
                id = "${SAMPLE_COMPANY_ID}_pn_1", companyId = SAMPLE_COMPANY_ID,
                partyId = p1Id, partyName = parties[0].name,
                noteText = "Follow up on payment",
                followUpAtMs = nowMs - dayMs, isCompleted = false,
                createdBy = "Owner", createdAt = nowMs - 3 * dayMs, updatedAt = nowMs - 3 * dayMs
            ),
            PartyNoteEntity(
                id = "${SAMPLE_COMPANY_ID}_pn_2", companyId = SAMPLE_COMPANY_ID,
                partyId = p2Id, partyName = parties[1].name,
                noteText = "Send revised price list",
                followUpAtMs = nowMs + 2 * dayMs, isCompleted = false,
                createdBy = "Owner", createdAt = nowMs - dayMs, updatedAt = nowMs - dayMs
            ),
            PartyNoteEntity(
                id = "${SAMPLE_COMPANY_ID}_pn_3", companyId = SAMPLE_COMPANY_ID,
                partyId = p3Id, partyName = parties[2].name,
                noteText = "Confirmed credit terms",
                followUpAtMs = null, isCompleted = true,
                createdBy = "Owner", createdAt = nowMs - 7 * dayMs, updatedAt = nowMs - 6 * dayMs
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
                    id = whId, companyId = SAMPLE_COMPANY_ID, name = "Main Store",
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
