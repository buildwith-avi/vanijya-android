package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.inspector.WindowInspector
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.PasswordStrength
import com.example.core.backup.PasswordStrengthEvaluator
import com.example.core.backup.VbkAreaCounts
import com.example.core.backup.VbkBackupEngine
import com.example.core.backup.VbkBackupOptions
import com.example.core.backup.VbkCancelledException
import com.example.core.backup.VbkCompanySummary
import com.example.core.backup.VbkConstants
import com.example.core.backup.VbkContainerCrypto
import com.example.core.backup.VbkDatabaseSnapshotHelper
import com.example.core.backup.VbkDestinationMode
import com.example.core.backup.VbkEncryptionInfo
import com.example.core.backup.VbkErrorCode
import com.example.core.backup.VbkException
import com.example.core.backup.VbkManifest
import com.example.core.backup.VbkPublicHeader
import com.example.core.backup.VbkRestoreComparison
import com.example.core.backup.VbkRestoreEngine
import com.example.core.backup.VbkRestoreMode
import com.example.core.backup.VbkRestoreSummary
import com.example.core.backup.VbkSerializedSettings
import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.AttachmentEntity
import com.example.core.database.AttendanceEntity
import com.example.core.database.BackupLogEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemEntity
import com.example.core.database.LoanEntity
import com.example.core.database.NumberSeriesEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.RestoreLogEntity
import com.example.core.database.SettingEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.DateRangeWindow
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.ReconciliationEngine
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step7B2Constants
import com.example.core.model.StockCostingMethod
import com.example.feature.settings.BackupNowSheet
import com.example.feature.settings.BackupRestoreSubScreen
import com.example.feature.settings.RestoreSummarySheet
import com.example.feature.settings.SettingsBackupRestoreProps
import com.example.feature.settings.SettingsReconciliationProps
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step8ABackupRestoreRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private val openDbs = mutableListOf<VanijyaDatabase>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cleanAppStorage()
    }

    @After
    fun tearDown() {
        openDbs.forEach { runCatching { it.close() } }
        openDbs.clear()
        cleanAppStorage()
    }

    private fun cleanAppStorage() {
        listOf(
            "item_images", "expense_receipts", "supplier_bills", "employee_photos",
            "employee_docs", "company_media", "party_attachments", "template_assets",
            "exports", "backups", "vbk_staging", "vbk_restore_stage"
        ).forEach { dirName ->
            File(context.filesDir, dirName).deleteRecursively()
        }
    }

    private fun openDiskDb(dbName: String): VanijyaDatabase {
        context.deleteDatabase(dbName)
        val db = Room.databaseBuilder(context, VanijyaDatabase::class.java, dbName)
            .addMigrations(*VanijyaDatabase.allMigrations())
            .allowMainThreadQueries()
            .build()
        openDbs += db
        return db
    }

    private fun epoch(year: Int, month1Based: Int, day: Int): Long = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1Based - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 10)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private data class RichFixture(
        val companyId: String,
        val logoBytes: ByteArray,
        val sigBytes: ByteArray,
        val itemImgBytes: ByteArray,
        val receiptBytes: ByteArray,
        val empPhotoBytes: ByteArray,
        val expectedPnlNetProfitPaise: Long,
        val expectedBsTotalAssetsPaise: Long,
        val tableCountsBefore: Map<String, Long>
    )

    private suspend fun seedRichDataset(
        db: VanijyaDatabase,
        companyId: String = "comp_rich_1",
        businessName: String = "Kaveri Hardware & Electricals",
        idPrefix: String = ""
    ): RichFixture {
        val jul = epoch(2025, 7, 15)
        val nov = epoch(2025, 11, 20)
        val jan = epoch(2026, 1, 10)

        // Create user media files on disk
        val logoBytes = "PNG_LOGO_${businessName}_12345".toByteArray()
        val sigBytes = "PNG_SIGN_${businessName}_67890".toByteArray()
        val itemImgBytes = ByteArray(4096) { ((it * 31) and 0xFF).toByte() }
        val receiptBytes = ByteArray(2048) { ((it * 17 + 7) and 0xFF).toByte() }
        val empPhotoBytes = ByteArray(1024) { ((it * 13 + 3) and 0xFF).toByte() }

        val logoFile = File(context.filesDir, "company_media/${idPrefix}logo.png").apply {
            parentFile?.mkdirs(); writeBytes(logoBytes)
        }
        val sigFile = File(context.filesDir, "company_media/${idPrefix}sign.png").apply {
            parentFile?.mkdirs(); writeBytes(sigBytes)
        }
        val itemFile = File(context.filesDir, "item_images/${idPrefix}led_panel.jpg").apply {
            parentFile?.mkdirs(); writeBytes(itemImgBytes)
        }
        val receiptFile = File(context.filesDir, "expense_receipts/${idPrefix}rent_jul.jpg").apply {
            parentFile?.mkdirs(); writeBytes(receiptBytes)
        }
        val empPhotoFile = File(context.filesDir, "employee_photos/${idPrefix}emp1.jpg").apply {
            parentFile?.mkdirs(); writeBytes(empPhotoBytes)
        }
        // Generated PDF in exports/ MUST be excluded from .vbk
        File(context.filesDir, "exports/generated_invoice_cache.pdf").apply {
            parentFile?.mkdirs(); writeBytes("%PDF-1.4 CACHE".toByteArray())
        }

        val company = CompanyEntity(
            id = companyId, companyId = companyId,
            businessName = businessName, legalName = "$businessName Pvt",
            gstin = "27AABCK1234F1Z5", pan = "AABCK1234F",
            stateCode = "27", stateName = "Maharashtra",
            address = "42 FC Road, Pune", phone = "9820012345", email = "books@kaveri.in",
            logoUri = logoFile.absolutePath, signatureUri = sigFile.absolutePath,
            fyStartMonth = 4, gstMode = "REGULAR_GST", createdAt = jul, updatedAt = nov
        )
        db.coreDao().upsertCompany(company)

        // Owner user WITH PIN hash — backup snapshot MUST scrub pin_hash & pin_salt!
        db.coreDao().upsertUser(
            AppUserEntity(
                id = "${idPrefix}u_owner", companyId = companyId,
                fullName = "Ramesh Joshi", role = "OWNER",
                pinHash = "SECRET_PIN_HASH_MUST_BE_SCRUBBED",
                pinSalt = "SECRET_PIN_SALT_MUST_BE_SCRUBBED",
                isActive = true, createdAt = jul, updatedAt = jul
            )
        )
        db.coreDao().upsertSetting(
            SettingEntity(id = "${idPrefix}set_1", companyId = companyId, settingKey = "invoice_terms", settingValue = "Payment within 15 days", createdAt = jul, updatedAt = jul)
        )
        db.coreDao().upsertSingleNumberSeries(
            NumberSeriesEntity(id = "${idPrefix}ns_1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE, fyCode = "FY 2025-26", prefix = "KHE/25-26/", nextNumber = 3L, createdAt = jul, updatedAt = nov)
        )

        // Parties + matching PartyLedger (so ReconciliationEngine passes 100%)
        val pCustId = "${idPrefix}p_cust1"
        val pSupId = "${idPrefix}p_sup1"
        db.step2Dao().upsertParty(
            PartyEntity(id = pCustId, companyId = companyId, name = "Deccan Traders", partyType = "CUSTOMER", currentBalancePaise = 154_000_00L, createdAt = jul, updatedAt = nov)
        )
        db.step2Dao().upsertParty(
            PartyEntity(id = pSupId, companyId = companyId, name = "Sahyadri Distributors", partyType = "SUPPLIER", currentBalancePaise = -45_000_00L, createdAt = jul, updatedAt = jul)
        )
        db.step2Dao().upsertPartyLedgerEntry(
            PartyLedgerEntryEntity(id = "${idPrefix}pl_1", companyId = companyId, partyId = pCustId, entryDate = nov, voucherType = "SALE_INVOICE", voucherNumber = "KHE/25-26/002", debitPaise = 154_000_00L, creditPaise = 0L, runningBalancePaise = 154_000_00L, createdAt = nov, updatedAt = nov)
        )
        db.step2Dao().upsertPartyLedgerEntry(
            PartyLedgerEntryEntity(id = "${idPrefix}pl_2", companyId = companyId, partyId = pSupId, entryDate = jul, voucherType = "PURCHASE_BILL", voucherNumber = "PB-001", debitPaise = 0L, creditPaise = 45_000_00L, runningBalancePaise = -45_000_00L, createdAt = jul, updatedAt = jul)
        )

        // Items + Batch + matching StockLedger (so ReconciliationEngine passes 100%)
        val itemId = "${idPrefix}item_1"
        db.step2Dao().upsertItem(
            ItemEntity(
                id = itemId, companyId = companyId, name = "Crompton LED 20W",
                itemType = "PRODUCT", hsnSacCode = "9405", currentStockQty = 50_000L,
                purchasePricePaise = 3_000_00L, salePricePaise = 5_000_00L,
                imageUri = itemFile.absolutePath, createdAt = jul, updatedAt = jul
            )
        )
        db.step2Dao().upsertItemBatch(
            ItemBatchEntity(id = "${idPrefix}bat_1", companyId = companyId, itemId = itemId, warehouseId = "wh_main", batchNumber = "B25-07", availableQty = 50_000L, purchasePricePaise = 3_000_00L, mrpPaise = 6_000_00L, createdAt = jul, updatedAt = jul)
        )
        db.step2Dao().upsertStockLedgerEntry(
            StockLedgerEntity(id = "${idPrefix}sl_1", companyId = companyId, itemId = itemId, warehouseId = "wh_main", movementType = "OPENING", voucherNumber = "OP-1", qtyDelta = 50_000L, closingQty = 50_000L, movementDate = jul, createdAt = jul, updatedAt = jul)
        )

        // Sales, Purchases, Lines, Tax Lines & Payments
        val sale1Id = "${idPrefix}txn_s1"
        val sale2Id = "${idPrefix}txn_s2"
        val purch1Id = "${idPrefix}txn_p1"
        db.step3ADao().upsertTxn(
            TxnEntity(
                id = sale1Id, companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "KHE/25-26/001", txnDate = jul, partyId = pCustId, partyName = "Deccan Traders",
                taxableSubtotalPaise = 500_000_00L, cgstTotalPaise = 45_000_00L, sgstTotalPaise = 45_000_00L,
                totalTaxPaise = 90_000_00L, grandTotalPaise = 590_000_00L, paidAmountPaise = 590_000_00L,
                balanceAmountPaise = 0L, status = "Paid", createdAt = jul, updatedAt = jul
            )
        )
        db.step3ADao().upsertTxn(
            TxnEntity(
                id = sale2Id, companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "KHE/25-26/002", txnDate = nov, partyId = pCustId, partyName = "Deccan Traders",
                taxableSubtotalPaise = 300_000_00L, cgstTotalPaise = 27_000_00L, sgstTotalPaise = 27_000_00L,
                totalTaxPaise = 54_000_00L, grandTotalPaise = 354_000_00L, paidAmountPaise = 200_000_00L,
                balanceAmountPaise = 154_000_00L, status = "Partial", createdAt = nov, updatedAt = nov
            )
        )
        db.step3ADao().upsertTxn(
            TxnEntity(
                id = purch1Id, companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
                docNumber = "PB-001", txnDate = jul, partyId = pSupId, partyName = "Sahyadri Distributors",
                taxableSubtotalPaise = 400_000_00L, cgstTotalPaise = 36_000_00L, sgstTotalPaise = 36_000_00L,
                totalTaxPaise = 72_000_00L, grandTotalPaise = 472_000_00L, paidAmountPaise = 427_000_00L,
                balanceAmountPaise = 45_000_00L, status = "Partial", createdAt = jul, updatedAt = jul
            )
        )
        db.step3ADao().upsertTxnLines(
            listOf(
                TxnLineEntity(
                    id = "${idPrefix}tl_1", companyId = companyId, txnId = sale1Id, itemId = itemId,
                    itemName = "Crompton LED 20W", hsnSacCode = "9405", qty = 100_000L,
                    unit = "PCS", unitPricePaise = 5_000_00L, taxablePaise = 500_000_00L,
                    taxRateBps = 1800, cgstPaise = 45_000_00L, sgstPaise = 45_000_00L,
                    lineTotalPaise = 590_000_00L, createdAt = jul, updatedAt = jul
                )
            )
        )
        db.step3ADao().upsertTxnTaxLines(
            listOf(
                TxnTaxLineEntity(
                    id = "${idPrefix}ttl_1", companyId = companyId, txnId = sale1Id,
                    hsnSacCode = "9405", taxRateBps = 1800, taxablePaise = 500_000_00L,
                    cgstPaise = 45_000_00L, sgstPaise = 45_000_00L, igstPaise = 0L,
                    createdAt = jul, updatedAt = jul
                )
            )
        )
        val payId = "${idPrefix}pay_1"
        db.step3ADao().upsertPayment(
            PaymentEntity(
                id = payId, companyId = companyId, paymentNumber = "RCP-001",
                paymentType = "PAYMENT_IN", paymentDate = jul, partyId = pCustId,
                partyName = "Deccan Traders", totalAmountPaise = 590_000_00L, primaryMode = "UPI",
                createdAt = jul, updatedAt = jul
            )
        )

        // Cash, Bank, Expenses, Other Income, Loans
        val bkId = "${idPrefix}bk_1"
        db.step5ADao().upsertBankAccount(
            BankAccountEntity(
                id = bkId, companyId = companyId, accountName = "Current A/c", bankName = "SBI",
                accountNumber = "XXXX7890", ifscCode = "SBIN0001234", openingBalancePaise = 120_000_00L,
                isActive = true, createdAt = jul, updatedAt = jul
            )
        )
        db.step5ADao().upsertBankEntry(
            BankEntryEntity(
                id = "${idPrefix}be_1", companyId = companyId, bankAccountId = bkId,
                entryDate = jan, entryType = "INTEREST", direction = "DEPOSIT",
                amountPaise = 5_000_00L, note = "Savings interest", reconciliationStatus = "CLEARED",
                createdAt = jan, updatedAt = jan
            )
        )
        db.step5ADao().upsertCashEntry(
            CashEntryEntity(
                id = "${idPrefix}ce_1", companyId = companyId, entryDate = jul,
                direction = "IN", entryType = "CASH_SALE", amountPaise = 25_000_00L,
                note = "Counter cash", createdAt = jul, updatedAt = jul
            )
        )
        val catId = "${idPrefix}cat_rent"
        db.step5BDao().upsertExpenseCategory(
            ExpenseCategoryEntity(id = catId, companyId = companyId, name = "Shop Rent", createdAt = jul, updatedAt = jul)
        )
        db.step5BDao().upsertExpense(
            ExpenseEntity(
                id = "${idPrefix}exp_1", companyId = companyId, categoryId = catId,
                categoryName = "Shop Rent", amountPaise = 60_000_00L, expenseDate = jul,
                paymentMode = "BANK", receiptPhotoUri = receiptFile.absolutePath,
                createdAt = jul, updatedAt = jul
            )
        )
        db.step5BDao().upsertOtherIncome(
            OtherIncomeEntity(
                id = "${idPrefix}oi_1", companyId = companyId, category = "Scrap Sales",
                amountPaise = 8_000_00L, incomeDate = nov, paymentMode = "CASH",
                createdAt = nov, updatedAt = nov
            )
        )
        db.step5BDao().upsertLoan(
            LoanEntity(
                id = "${idPrefix}loan_1", companyId = companyId, loanName = "SBI MSME Term Loan",
                loanType = "BORROWED", principalPaise = 300_000_00L, interestRateBps = 950,
                tenureMonths = 24, emiAmountPaise = 13_774_00L, startDate = jul,
                outstandingPrincipalPaise = 250_000_00L, createdAt = jul, updatedAt = jul
            )
        )

        // Staff, Attendance & Payroll
        val empId = "${idPrefix}emp_1"
        db.step6ADao().upsertEmployee(
            EmployeeEntity(
                id = empId, companyId = companyId, employeeCode = "EMP01", fullName = "Suresh Patil",
                role = "Store Manager", phone = "9822112233", joiningDateMs = jul,
                photoUri = empPhotoFile.absolutePath, createdAt = jul, updatedAt = jul
            )
        )
        db.step6ADao().upsertAttendance(
            AttendanceEntity(
                id = "${idPrefix}att_1", companyId = companyId, employeeId = empId,
                attendanceDateMs = jul, dateKey = 20250715, monthKey = "2025-07",
                status = "PRESENT", createdAt = jul, updatedAt = jul
            )
        )
        val prId = "${idPrefix}pr_1"
        db.step6BDao().upsertPayrollRun(
            PayrollRunEntity(
                id = prId, companyId = companyId, monthKey = "2025-07", yearNumber = 2025,
                monthNumber = 7, status = "APPROVED", employeeCount = 1,
                totalGrossPaise = 25_000_00L, totalDeductionsPaise = 3_000_00L,
                totalNetPaise = 22_000_00L, createdAt = jul, updatedAt = jul
            )
        )
        db.step6BDao().upsertPayrollLine(
            PayrollLineEntity(
                id = "${idPrefix}prl_1", companyId = companyId, payrollRunId = prId,
                monthKey = "2025-07", employeeId = empId, employeeCode = "EMP01",
                employeeName = "Suresh Patil", createdAt = jul, updatedAt = jul
            )
        )

        // GST, Fixed Assets, TDS, Advance Tax & Attachment
        db.step7A1Dao().upsertGstReturnSnapshot(
            GstReturnSnapshotEntity(
                id = "${idPrefix}gst_1", companyId = companyId, returnType = "GSTR3B",
                periodKey = "2025-07", periodLabel = "Jul 2025", status = "FILED",
                taxableTotalPaise = 500_000_00L, cgstTotalPaise = 45_000_00L, sgstTotalPaise = 45_000_00L,
                createdAt = jul, updatedAt = jul
            )
        )
        val blocks = Step7B2Constants.defaultAssetBlocks(companyId).map {
            it.copy(id = "${idPrefix}${it.id}")
        }
        blocks.forEach { db.step7B2Dao().upsertAssetBlock(it) }
        db.step7B2Dao().upsertFixedAsset(
            FixedAssetEntity(
                id = "${idPrefix}fa_1", companyId = companyId, blockId = blocks.first().id,
                blockName = blocks.first().name,
                name = "Billing Laptop", purchaseDateMs = jul, putToUseDateMs = jul, costPaise = 55_000_00L,
                createdAt = jul, updatedAt = jul
            )
        )
        db.step7B2Dao().upsertTdsEntry(
            TdsEntryEntity(
                id = "${idPrefix}tds_1", companyId = companyId, fyCode = "FY 2025-26",
                direction = "DEDUCTED_BY_US", sectionCode = "194I", partyId = pSupId,
                partyName = "Sahyadri Distributors", entryDateMs = jul,
                grossAmountPaise = 60_000_00L, rateBps = 1000, tdsAmountPaise = 6_000_00L,
                createdAt = jul, updatedAt = jul
            )
        )
        db.step7B2Dao().upsertAdvanceTaxPayment(
            AdvanceTaxPaymentEntity(
                id = "${idPrefix}atx_1", companyId = companyId, fyCode = "FY 2025-26",
                instalmentLabel = "Q2 (15 Sep)", paymentDateMs = nov, amountPaise = 15_000_00L,
                bsrCode = "0001234", challanSerialNo = "CH001", createdAt = nov, updatedAt = nov
            )
        )
        db.coreDao().insertAttachment(
            AttachmentEntity(
                id = "${idPrefix}att_doc_1", companyId = companyId, ownerRecordType = "expense",
                ownerRecordId = "${idPrefix}exp_1", fileName = "${idPrefix}rent_jul.jpg",
                mimeType = "image/jpeg", localPath = receiptFile.absolutePath,
                sizeBytes = receiptBytes.size.toLong(), createdAt = jul, updatedAt = jul
            )
        )

        // Compute financial statements & table counts BEFORE backup
        val (fyStart, fyEnd) = FinancialYearRangeHelper.fyBoundsMs(2025, 4)
        val pnl = computePnl(db, companyId, fyStart, fyEnd)
        val bs = computeBs(db, companyId, fyEnd)
        val countsBefore = VbkDatabaseSnapshotHelper.readTableCounts(db.openHelper.readableDatabase)
            .filterKeys { it != "backup_log" && it != "restore_log" }

        // Sanity-check ReconciliationEngine BEFORE backup
        val recBefore = runReconciliation(db, companyId)
        assertTrue("Fixture must start fully reconciled", recBefore.isAllOk)

        return RichFixture(
            companyId = companyId,
            logoBytes = logoBytes,
            sigBytes = sigBytes,
            itemImgBytes = itemImgBytes,
            receiptBytes = receiptBytes,
            empPhotoBytes = empPhotoBytes,
            expectedPnlNetProfitPaise = pnl.netProfitPaise,
            expectedBsTotalAssetsPaise = bs.totalAssetsPaise,
            tableCountsBefore = countsBefore
        )
    }

    private suspend fun computePnl(db: VanijyaDatabase, companyId: String, fromMs: Long, toMs: Long) =
        FinancialStatementsEngine.computeProfitAndLoss(
            window = DateRangeWindow(fromMs, toMs, "FY 2025-26", "FY 2025-26"),
            fyStartMonth = 4,
            costingMethod = StockCostingMethod.FIFO,
            includeDepreciation = true,
            compareWithPrevious = false,
            transactions = db.step3ADao().observeTransactions(companyId).first(),
            expenses = db.step5BDao().observeExpenses(companyId).first(),
            otherIncomes = db.step5BDao().observeOtherIncomes(companyId).first(),
            items = db.step2Dao().observeItems(companyId).first(),
            costLayers = db.step3ADao().observeStockCostLayers(companyId).first(),
            payrollLines = db.step6BDao().observePayrollLines(companyId).first(),
            openingBalances = emptyList(),
            accountMappings = emptyList()
        )

    private suspend fun computeBs(db: VanijyaDatabase, companyId: String, asOfMs: Long) =
        FinancialStatementsEngine.computeBalanceSheet(
            fyCode = "FY 2025-26",
            asOfDateMs = asOfMs,
            fyStartMonth = 4,
            costingMethod = StockCostingMethod.FIFO,
            includeDepreciation = true,
            openingBalances = emptyList(),
            capitalEntries = emptyList(),
            transactions = db.step3ADao().observeTransactions(companyId).first(),
            payments = db.step3ADao().observePayments(companyId).first(),
            expenses = db.step5BDao().observeExpenses(companyId).first(),
            otherIncomes = db.step5BDao().observeOtherIncomes(companyId).first(),
            parties = db.step2Dao().observeParties(companyId).first(),
            items = db.step2Dao().observeItems(companyId).first(),
            costLayers = db.step3ADao().observeStockCostLayers(companyId).first(),
            bankAccounts = db.step5ADao().observeBankAccounts(companyId).first(),
            cashEntries = db.step5ADao().observeCashEntries(companyId).first(),
            bankEntries = db.step5ADao().observeBankEntries(companyId).first(),
            loans = db.step5BDao().observeLoans(companyId).first(),
            payrollLines = db.step6BDao().observePayrollLines(companyId).first(),
            advanceLoans = db.step6BDao().observeAdvanceLoans(companyId).first(),
            accountMappings = emptyList()
        )

    private suspend fun runReconciliation(db: VanijyaDatabase, companyId: String) =
        ReconciliationEngine.evaluate(
            parties = db.step2Dao().observeParties(companyId).first(),
            partyLedgerEntries = db.step2Dao().observeAllPartyLedgerEntries(companyId).first(),
            items = db.step2Dao().observeItems(companyId).first(),
            stockLedger = db.step2Dao().observeStockLedger(companyId).first()
        )

    // ========================================================================
    // TEST 1: Rich Dataset Full Round-Trip (WITH Password AND WITHOUT Password)
    // ========================================================================
    @Test
    fun testRichDatasetFullRoundTripWithAndWithoutPassword() = runBlocking {
        for (encrypted in listOf(true, false)) {
            cleanAppStorage()
            val dbName = if (encrypted) "vbk_rt_enc.db" else "vbk_rt_plain.db"
            val db = openDiskDb(dbName)
            val fixture = seedRichDataset(db, companyId = "comp_rt_$encrypted")
            val prefs = AppPreferencesState(
                onboardingCompleted = true,
                languageCode = "hi",
                themeMode = ThemeMode.AMOLED,
                activeCompanyId = fixture.companyId,
                activeUserName = "Ramesh Joshi",
                invoicePrefix = "KHE/25-26/",
                fyStartMonth = 4
            )
            val password = if (encrypted) "Vanijya#2026!Secure".toCharArray() else null
            val outVbk = File(context.cacheDir, "roundtrip_${if (encrypted) "enc" else "plain"}.vbk")
            outVbk.delete()

            val backupRes = VbkBackupEngine.createBackup(
                context = context,
                database = db,
                prefs = prefs,
                options = VbkBackupOptions(
                    companyId = fixture.companyId,
                    businessName = "Kaveri Hardware & Electricals",
                    destinationMode = VbkDestinationMode.SHARE,
                    destinationLabel = "Unit Test File",
                    includeMedia = true,
                    encryptWithPassword = encrypted,
                    outputFileOverride = outVbk
                ),
                password = password?.copyOf()
            )

            assertTrue(outVbk.exists() && outVbk.length() > 1000L)
            assertEquals(encrypted, backupRes.isEncrypted)
            assertTrue(backupRes.verified)
            assertEquals(5, backupRes.manifest.mediaCount) // 5 user media files; generated PDF in exports/ MUST be excluded!
            assertTrue(backupRes.fileName.startsWith("Vanijya-Backup_Kaveri-Hardware-Electricals_"))
            assertTrue(backupRes.fileName.endsWith(".vbk"))

            // Verify public header alone
            val header = VbkRestoreEngine.inspectPublicHeader { FileInputStream(outVbk) }
            assertEquals(VbkConstants.MAGIC, header.magic)
            assertEquals(VbkConstants.CURRENT_FORMAT_VERSION, header.formatVersion)
            assertEquals(encrypted, header.encrypted)
            if (encrypted) {
                assertEquals(VbkConstants.PBKDF2_ITERATIONS, header.iterations)
                assertEquals(VbkConstants.NONCE_BYTES, header.nonceSize)
            }

            // WIPE EVERYTHING: fresh DB + wipe all media directories!
            val targetDb = openDiskDb("${dbName}_fresh_device")
            cleanAppStorage()
            assertFalse(File(context.filesDir, "company_media/logo.png").exists())

            // Prepare & execute restore on the wiped fresh DB
            val prepared = VbkRestoreEngine.prepareRestoreSession(
                context = context,
                sourceFileName = outVbk.name,
                sourceSizeBytes = outVbk.length(),
                inputProvider = { FileInputStream(outVbk) },
                password = password?.copyOf(),
                currentDatabase = targetDb
            )
            assertEquals("Kaveri Hardware & Electricals", prepared.summary.primaryBusinessName)
            assertEquals(5, prepared.summary.mediaCount)
            assertFalse(prepared.summary.comparison.hasExistingData)

            val restoreRes = VbkRestoreEngine.executeRestore(
                context = context,
                liveDatabase = targetDb,
                currentPrefs = AppPreferencesState(),
                session = prepared,
                mode = VbkRestoreMode.REPLACE_ALL,
                createSafetySnapshot = false,
                strictReconciliation = true
            )

            assertTrue(restoreRes.validationReport.integrityOk)
            assertTrue(restoreRes.validationReport.foreignKeysOk)
            assertTrue(restoreRes.validationReport.tableCountsMatched)
            assertEquals(0, restoreRes.validationReport.reconciliationPartyMismatches)
            assertEquals(0, restoreRes.validationReport.reconciliationStockMismatches)
            assertEquals(5, restoreRes.validationReport.mediaVerifiedCount)

            // Verify restored settings (theme & language)
            assertEquals("hi", restoreRes.restoredSettings.languageCode)
            assertEquals(ThemeMode.AMOLED.name, restoreRes.restoredSettings.themeMode)

            // Verify EVERY table row count matches 100%
            val countsAfter = VbkDatabaseSnapshotHelper.readTableCounts(targetDb.openHelper.readableDatabase)
                .filterKeys { it != "backup_log" && it != "restore_log" }
            assertEquals("All table row counts must match after restore (encrypted=$encrypted)", fixture.tableCountsBefore, countsAfter)

            // Verify PIN hash & salt were scrubbed and NOT carried over
            val restoredUsers = targetDb.coreDao().getUsersNow(fixture.companyId)
            assertEquals(1, restoredUsers.size)
            assertEquals("", restoredUsers.first().pinHash)
            assertEquals("", restoredUsers.first().pinSalt)

            // Verify EVERY media file is restored byte-for-byte & generated PDF was NOT restored
            assertArrayEquals(fixture.logoBytes, File(context.filesDir, "company_media/logo.png").readBytes())
            assertArrayEquals(fixture.sigBytes, File(context.filesDir, "company_media/sign.png").readBytes())
            assertArrayEquals(fixture.itemImgBytes, File(context.filesDir, "item_images/led_panel.jpg").readBytes())
            assertArrayEquals(fixture.receiptBytes, File(context.filesDir, "expense_receipts/rent_jul.jpg").readBytes())
            assertArrayEquals(fixture.empPhotoBytes, File(context.filesDir, "employee_photos/emp1.jpg").readBytes())
            assertFalse(File(context.filesDir, "exports/generated_invoice_cache.pdf").exists())

            // Verify P&L, Balance Sheet & ReconciliationEngine totals match identically
            val (fyStart, fyEnd) = FinancialYearRangeHelper.fyBoundsMs(2025, 4)
            assertEquals(fixture.expectedPnlNetProfitPaise, computePnl(targetDb, fixture.companyId, fyStart, fyEnd).netProfitPaise)
            assertEquals(fixture.expectedBsTotalAssetsPaise, computeBs(targetDb, fixture.companyId, fyEnd).totalAssetsPaise)
            assertTrue(runReconciliation(targetDb, fixture.companyId).isAllOk)

            // Verify restore_log was recorded
            val rLogs = targetDb.step8ADao().observeRestoreLogs().first()
            assertEquals(1, rLogs.size)
            assertEquals("COMPLETED", rLogs.first().status)
            outVbk.delete()
        }
    }

    // ========================================================================
    // TEST 2: Wrong Password, 1-Byte Flip Corruption, Truncated, Non-Vanijya, Newer App
    // ========================================================================
    @Test
    fun testCorruptedTruncatedWrongPasswordNonVanijyaAndNewerVersion() = runBlocking {
        val db = openDiskDb("vbk_errors.db")
        val fixture = seedRichDataset(db, companyId = "comp_err")
        val prefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixture.companyId)

        val encVbk = File(context.cacheDir, "err_enc.vbk")
        val plainVbk = File(context.cacheDir, "err_plain.vbk")
        VbkBackupEngine.createBackup(
            context = context, database = db, prefs = prefs,
            options = VbkBackupOptions(companyId = fixture.companyId, businessName = "ErrCo", encryptWithPassword = true, outputFileOverride = encVbk),
            password = "CorrectPassword#99".toCharArray()
        )
        VbkBackupEngine.createBackup(
            context = context, database = db, prefs = prefs,
            options = VbkBackupOptions(companyId = fixture.companyId, businessName = "ErrCo", encryptWithPassword = false, outputFileOverride = plainVbk)
        )

        // 2a. Wrong password -> WRONG_PASSWORD_OR_DAMAGED
        try {
            VbkRestoreEngine.prepareRestoreSession(
                context = context, sourceFileName = encVbk.name, sourceSizeBytes = encVbk.length(),
                inputProvider = { FileInputStream(encVbk) },
                password = "WrongPassword#00".toCharArray(), currentDatabase = db
            )
            fail("Expected WRONG_PASSWORD_OR_DAMAGED")
        } catch (e: VbkException) {
            assertEquals(VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED, e.code)
            assertEquals("Wrong password or damaged backup file.", e.message)
        }

        // 2b. Single-byte flip in ENCRYPTED payload -> GCM authentication fails
        val flippedEnc = File(context.cacheDir, "err_enc_flip.vbk")
        val encBytes = encVbk.readBytes()
        val flipPos = encBytes.size - 24
        encBytes[flipPos] = (encBytes[flipPos].toInt() xor 0x01).toByte()
        flippedEnc.writeBytes(encBytes)
        try {
            VbkRestoreEngine.prepareRestoreSession(
                context = context, sourceFileName = flippedEnc.name, sourceSizeBytes = flippedEnc.length(),
                inputProvider = { FileInputStream(flippedEnc) },
                password = "CorrectPassword#99".toCharArray(), currentDatabase = db
            )
            fail("Expected failure on 1-byte flip in encrypted backup")
        } catch (e: VbkException) {
            assertTrue(e.code == VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED || e.code == VbkErrorCode.CORRUPTED_OR_TRUNCATED)
        }

        // 2c. Single-byte flip in UNENCRYPTED payload -> SHA-256 / ZIP integrity check fails
        val flippedPlain = File(context.cacheDir, "err_plain_flip.vbk")
        val plainBytes = plainVbk.readBytes()
        val pPos = plainBytes.size / 2
        plainBytes[pPos] = (plainBytes[pPos].toInt() xor 0xFF).toByte()
        flippedPlain.writeBytes(plainBytes)
        try {
            VbkRestoreEngine.prepareRestoreSession(
                context = context, sourceFileName = flippedPlain.name, sourceSizeBytes = flippedPlain.length(),
                inputProvider = { FileInputStream(flippedPlain) },
                currentDatabase = db
            )
            fail("Expected CORRUPTED_OR_TRUNCATED on 1-byte flip in plain backup")
        } catch (e: VbkException) {
            assertEquals(VbkErrorCode.CORRUPTED_OR_TRUNCATED, e.code)
        }

        // 2d. Truncated file
        val truncFile = File(context.cacheDir, "err_trunc.vbk")
        truncFile.writeBytes(plainVbk.readBytes().copyOf(plainVbk.length().toInt() / 2))
        try {
            VbkRestoreEngine.prepareRestoreSession(
                context = context, sourceFileName = truncFile.name, sourceSizeBytes = truncFile.length(),
                inputProvider = { FileInputStream(truncFile) },
                currentDatabase = db
            )
            fail("Expected CORRUPTED_OR_TRUNCATED on truncated file")
        } catch (e: VbkException) {
            assertEquals(VbkErrorCode.CORRUPTED_OR_TRUNCATED, e.code)
        }

        // 2e. Non-Vanijya file
        val nonVbk = File(context.cacheDir, "not_vanijya.pdf").apply {
            writeText("%PDF-1.7 This is definitely not a Vanijya backup file")
        }
        try {
            VbkRestoreEngine.inspectPublicHeader { FileInputStream(nonVbk) }
            fail("Expected NOT_VANIJYA_FILE")
        } catch (e: VbkException) {
            assertEquals(VbkErrorCode.NOT_VANIJYA_FILE, e.code)
        }

        // 2f. Newer app version -> NEWER_APP_REQUIRED ("update the app first")
        try {
            VbkRestoreEngine.prepareRestoreSession(
                context = context, sourceFileName = plainVbk.name, sourceSizeBytes = plainVbk.length(),
                inputProvider = { FileInputStream(plainVbk) },
                currentDatabase = db,
                currentAppVersionCode = 0 // Simulate older app reading backup from versionCode >= 1
            )
            fail("Expected NEWER_APP_REQUIRED")
        } catch (e: VbkException) {
            assertEquals(VbkErrorCode.NEWER_APP_REQUIRED, e.code)
            assertTrue(e.message.orEmpty().contains("update the app first", ignoreCase = true))
        }

        listOf(encVbk, plainVbk, flippedEnc, flippedPlain, truncFile, nonVbk).forEach { it.delete() }
    }

    // ========================================================================
    // TEST 3: Older Schema Version (v14) Restored & Migrated Forward to v15
    // ========================================================================
    @Test
    fun testOlderSchemaV14MigratesForwardToV15OnRestore() = runBlocking {
        // Seed a DB, export plain snapshot, downgrade its schema to v14 (drop backup_log & restore_log, PRAGMA user_version = 14)
        val srcDb = openDiskDb("vbk_v14_src.db")
        val fixture = seedRichDataset(srcDb, companyId = "comp_v14", businessName = "Legacy V14 Firm")

        val v14PlainDb = File(context.cacheDir, "legacy_v14_snapshot.db").apply { delete() }
        VbkDatabaseSnapshotHelper.exportConsistentPlainSnapshot(srcDb, v14PlainDb)

        val rawV14 = SQLiteDatabase.openDatabase(v14PlainDb.absolutePath, null, SQLiteDatabase.OPEN_READWRITE)
        val v14TableCounts: Map<String, Long>
        rawV14.use { sql ->
            sql.execSQL("DROP TABLE IF EXISTS `backup_log`")
            sql.execSQL("DROP TABLE IF EXISTS `restore_log`")
            sql.execSQL("DROP TABLE IF EXISTS `recent_search`")
            sql.execSQL("DROP TABLE IF EXISTS `party_note`")
            sql.execSQL("DROP TABLE IF EXISTS `party_fts`")
            sql.execSQL("DROP TABLE IF EXISTS `item_fts`")
            sql.execSQL("DROP TABLE IF EXISTS `txn_fts`")
            sql.version = 14
            v14TableCounts = readRawTableCounts(sql)
        }

        // Package the v14 snapshot into a valid .vbk file
        val v14Zip = File(context.cacheDir, "legacy_v14_payload.zip").apply { delete() }
        val v14Vbk = File(context.cacheDir, "legacy_v14.vbk").apply { delete() }
        val settingsJson = VbkSerializedSettings.fromAppPreferences(
            AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixture.companyId)
        ).toJsonString().toByteArray(StandardCharsets.UTF_8)

        val checksums = linkedMapOf<String, String>()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(v14Zip))).use { zos ->
            zos.setLevel(Deflater.BEST_SPEED)
            checksums[VbkConstants.ENTRY_DATA_DB] = putFileZip(zos, VbkConstants.ENTRY_DATA_DB, v14PlainDb)
            checksums[VbkConstants.ENTRY_SETTINGS] = putBytesZip(zos, VbkConstants.ENTRY_SETTINGS, settingsJson)

            val manifest = VbkManifest(
                magic = VbkConstants.MAGIC,
                formatVersion = VbkConstants.CURRENT_FORMAT_VERSION,
                appVersionName = "1.0",
                appVersionCode = 1,
                dbSchemaVersion = 14, // OLDER SCHEMA VERSION!
                createdAtUtc = "2026-01-15T10:00:00Z",
                createdAtLocal = "15 Jan 2026, 03:30 PM",
                createdAtMs = epoch(2026, 1, 15),
                deviceModel = "LegacyPhone",
                companies = listOf(VbkCompanySummary(fixture.companyId, "Legacy V14 Firm", gstin = "27AABCK1234F1Z5")),
                financialYear = "FY 2025-26",
                tableCounts = v14TableCounts,
                areaCounts = VbkDatabaseSnapshotHelper.computeAreaCounts(v14TableCounts),
                mediaCount = 0,
                mediaTotalBytes = 0L,
                includeMedia = false,
                encryptionInfo = VbkEncryptionInfo(false, "NONE", "NONE", "", 0, 0, VbkConstants.CHUNK_SIZE_BYTES),
                entryChecksums = checksums
            )
            val mBytes = manifest.toJsonString().toByteArray(StandardCharsets.UTF_8)
            val mSha = putBytesZip(zos, VbkConstants.ENTRY_MANIFEST, mBytes)
            val allChecksums = linkedMapOf<String, String>().apply {
                putAll(checksums)
                put(VbkConstants.ENTRY_MANIFEST, mSha)
            }
            val checksumsJsonBytes = JSONObject().apply {
                put("algorithm", "SHA-256")
                put("entries", JSONObject().apply {
                    allChecksums.toSortedMap().forEach { (k, v) -> put(k, v) }
                })
            }.toString(2).toByteArray(StandardCharsets.UTF_8)
            putBytesZip(zos, VbkConstants.ENTRY_CHECKSUMS, checksumsJsonBytes)
        }
        val header = VbkPublicHeader(
            magic = VbkConstants.MAGIC, formatVersion = 1, encrypted = false,
            cipher = "NONE", kdf = "NONE", saltBase64 = "", iterations = 0, nonceSize = 0,
            chunkSize = VbkConstants.CHUNK_SIZE_BYTES
        )
        FileOutputStream(v14Vbk).use { fos ->
            VbkContainerCrypto.writeVbkContainer(v14Zip, fos, header, null)
        }

        // Restore into a fresh v15 Room DB
        val targetDb = openDiskDb("vbk_v14_target.db")
        val prepared = VbkRestoreEngine.prepareRestoreSession(
            context = context, sourceFileName = v14Vbk.name, sourceSizeBytes = v14Vbk.length(),
            inputProvider = { FileInputStream(v14Vbk) }, currentDatabase = targetDb
        )
        assertEquals(14, prepared.summary.dbSchemaVersion)
        assertTrue("Summary must flag schema migration v14 -> v15", prepared.summary.willMigrateSchema)

        val result = VbkRestoreEngine.executeRestore(
            context = context, liveDatabase = targetDb,
            currentPrefs = AppPreferencesState(), session = prepared,
            mode = VbkRestoreMode.REPLACE_ALL, createSafetySnapshot = false
        )
        assertEquals(14, result.validationReport.migratedFromVersion)
        assertEquals(VanijyaDatabase.CURRENT_SCHEMA_VERSION, result.validationReport.migratedToVersion)
        assertTrue(result.validationReport.integrityOk)
        assertTrue(result.validationReport.tableCountsMatched)

        // Confirm v14 company & invoice data survived and v15 tables work!
        val restoredCompanies = targetDb.coreDao().getCompaniesNow()
        assertEquals(1, restoredCompanies.size)
        assertEquals("Legacy V14 Firm", restoredCompanies.first().businessName)
        assertEquals(1, targetDb.step8ADao().observeRestoreLogs().first().size)

        listOf(v14PlainDb, v14Zip, v14Vbk).forEach { it.delete() }
    }

    // ========================================================================
    // TEST 4: Interrupted Restore Leaves Old Data Intact + Startup Cleanup
    // ========================================================================
    @Test
    fun testInterruptedRestoreLeavesOldDataIntactAndStartupCleansUp(): Unit = runBlocking {
        val dbA = openDiskDb("vbk_interrupt_a.db")
        val fixtureA = seedRichDataset(dbA, companyId = "comp_A", businessName = "Original Firm Alpha", idPrefix = "a_")

        // Build a valid backup for Firm B in a separate DB
        val dbB = openDiskDb("vbk_interrupt_b.db")
        val fixtureB = seedRichDataset(dbB, companyId = "comp_B", businessName = "Incoming Firm Beta", idPrefix = "b_")
        val bVbk = File(context.cacheDir, "firm_b.vbk")
        VbkBackupEngine.createBackup(
            context = context, database = dbB,
            prefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixtureB.companyId),
            options = VbkBackupOptions(companyId = fixtureB.companyId, businessName = "Incoming Firm Beta", encryptWithPassword = false, outputFileOverride = bVbk)
        )

        // Attempt restore into Firm A's DB with simulated crash mid-swap!
        val prepared = VbkRestoreEngine.prepareRestoreSession(
            context = context, sourceFileName = bVbk.name, sourceSizeBytes = bVbk.length(),
            inputProvider = { FileInputStream(bVbk) }, currentDatabase = dbA
        )
        try {
            VbkRestoreEngine.executeRestore(
                context = context, liveDatabase = dbA,
                currentPrefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixtureA.companyId),
                session = prepared, mode = VbkRestoreMode.REPLACE_ALL,
                createSafetySnapshot = true, injectFailureDuringSwapForTest = true
            )
            fail("Expected VbkException(INTERRUPTED)")
        } catch (e: VbkException) {
            assertEquals(VbkErrorCode.INTERRUPTED, e.code)
        }

        // Verify Firm A's DB & media are 100% intact!
        val companiesAfter = dbA.coreDao().getCompaniesNow()
        assertEquals(1, companiesAfter.size)
        assertEquals("Original Firm Alpha", companiesAfter.first().businessName)
        assertArrayEquals(fixtureA.logoBytes, File(context.filesDir, "company_media/a_logo.png").readBytes())
        assertTrue(runReconciliation(dbA, fixtureA.companyId).isAllOk)

        // Simulate leftover marker from an abrupt process kill and verify startup cleanup recovers cleanly
        val marker = File(context.filesDir, "vbk_restore_stage/RESTORE_IN_PROGRESS.marker").apply {
            parentFile?.mkdirs(); writeText("restore_id=crashed")
        }
        assertTrue(VbkRestoreEngine.cleanupInterruptedRestoreOnStartup(context))
        assertFalse(marker.exists())
        bVbk.delete()
    }

    // ========================================================================
    // TEST 5: "Restore as a New Business" — Zero ID Collisions, Original Untouched
    // ========================================================================
    @Test
    fun testRestoreAsNewBusinessZeroIdCollisionsOriginalUntouched(): Unit = runBlocking {
        // Seed Firm B FIRST with exact colliding IDs ("comp_same", "p_cust1", "item_1", "txn_s1", "company_media/logo.png")
        val dbB = openDiskDb("vbk_newbiz_b.db")
        val fixtureB = seedRichDataset(dbB, companyId = "comp_same", businessName = "Beta Enterprises", idPrefix = "")
        val bVbk = File(context.cacheDir, "beta_colliding.vbk")
        VbkBackupEngine.createBackup(
            context = context, database = dbB,
            prefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixtureB.companyId),
            options = VbkBackupOptions(companyId = fixtureB.companyId, businessName = "Beta Enterprises", encryptWithPassword = true, outputFileOverride = bVbk),
            password = "BetaSecret#2026".toCharArray()
        )

        // Now wipe and seed Firm A with the EXACT SAME colliding IDs & filenames!
        cleanAppStorage()
        val dbLive = openDiskDb("vbk_newbiz_live.db")
        val fixtureA = seedRichDataset(dbLive, companyId = "comp_same", businessName = "Alpha Corp", idPrefix = "")

        // Restore Firm B into dbLive as a NEW BUSINESS
        val prepared = VbkRestoreEngine.prepareRestoreSession(
            context = context, sourceFileName = bVbk.name, sourceSizeBytes = bVbk.length(),
            inputProvider = { FileInputStream(bVbk) },
            password = "BetaSecret#2026".toCharArray(), currentDatabase = dbLive
        )
        assertTrue(prepared.summary.comparison.hasExistingData)

        val res = VbkRestoreEngine.executeRestore(
            context = context, liveDatabase = dbLive,
            currentPrefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixtureA.companyId),
            session = prepared, mode = VbkRestoreMode.NEW_BUSINESS, createSafetySnapshot = true
        )

        // 1) Two distinct companies exist, with non-colliding IDs
        val companies = dbLive.coreDao().getCompaniesNow()
        assertEquals(2, companies.size)
        val alpha = companies.first { it.businessName == "Alpha Corp" }
        val beta = companies.first { it.businessName == "Beta Enterprises" }
        assertEquals("comp_same", alpha.id)
        assertNotEquals(alpha.id, beta.id)
        assertEquals(beta.id, res.restoredCompanyId)

        // 2) Original Firm A data & logo bytes are 100% UNTOUCHED
        assertArrayEquals(fixtureA.logoBytes, File(alpha.logoUri).readBytes())
        assertEquals(3, dbLive.step3ADao().observeTransactions(alpha.id).first().size)
        assertTrue(runReconciliation(dbLive, alpha.id).isAllOk)

        // 3) Imported Firm B data has fresh non-colliding IDs, intact FK links, own prefixed logo, and 0 reconciliation mismatches!
        assertNotEquals(alpha.logoUri, beta.logoUri)
        assertArrayEquals(fixtureB.logoBytes, File(beta.logoUri).readBytes())
        val betaTxns = dbLive.step3ADao().observeTransactions(beta.id).first()
        val betaParties = dbLive.step2Dao().observeParties(beta.id).first()
        val betaItems = dbLive.step2Dao().observeItems(beta.id).first()
        assertEquals(3, betaTxns.size)
        assertEquals(2, betaParties.size)
        assertEquals(1, betaItems.size)
        // Confirm all FK references in betaTxns point to betaParties' new remapped IDs
        val betaPartyIds = betaParties.map { it.id }.toSet()
        assertTrue(betaTxns.all { it.partyId in betaPartyIds })
        assertTrue("Imported new business must pass ReconciliationEngine with 0 mismatches", runReconciliation(dbLive, beta.id).isAllOk)

        bVbk.delete()
    }

    // ========================================================================
    // TEST 6: 500 MB Streaming Backup & Restore Verification Without OOM
    // ========================================================================
    @Test
    fun testLarge500MbStreamingBackupAndRestoreWithoutOom() = runBlocking {
        val db = openDiskDb("vbk_500mb.db")
        val fixture = seedRichDataset(db, companyId = "comp_500mb", businessName = "Mega Archive Co")

        // Create 5 x 100 MiB = 500 MiB (524,288,000 bytes) of user media files streamed on disk
        val mediaDir = File(context.filesDir, "supplier_bills").apply { mkdirs() }
        val oneMbChunk = ByteArray(1024 * 1024) { idx -> (idx % 127).toByte() }
        val largeFiles = (1..5).map { i ->
            val f = File(mediaDir, "bulk_scan_$i.bin")
            FileOutputStream(f).use { fos ->
                repeat(100) { fos.write(oneMbChunk) }
            }
            f
        }
        val totalLargeBytes = largeFiles.sumOf { it.length() }
        assertTrue("Dataset must be >= 500 MB", totalLargeBytes >= 500L * 1024L * 1024L)

        val outVbk = File(context.cacheDir, "mega_500mb.vbk").apply { delete() }
        try {
            val backupRes = VbkBackupEngine.createBackup(
                context = context, database = db,
                prefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixture.companyId),
                options = VbkBackupOptions(
                    companyId = fixture.companyId, businessName = "Mega Archive Co",
                    includeMedia = true, encryptWithPassword = true, outputFileOverride = outVbk
                ),
                password = "Stream500Mb#Key".toCharArray()
            )
            assertTrue(outVbk.exists() && outVbk.length() > 0L)
            assertTrue(backupRes.manifest.mediaCount >= 10) // 5 fixture files + 5 x 100 MiB files

            // Stream-decrypt & SHA-256 verify all 500 MiB during prepareRestoreSession without OOM
            val prepared = VbkRestoreEngine.prepareRestoreSession(
                context = context, sourceFileName = outVbk.name, sourceSizeBytes = outVbk.length(),
                inputProvider = { FileInputStream(outVbk) },
                password = "Stream500Mb#Key".toCharArray(), currentDatabase = db
            )
            assertTrue(prepared.summary.mediaTotalBytes >= 500L * 1024L * 1024L)
            val stagedBig = File(prepared.stagedMediaDir, "supplier_bills/bulk_scan_5.bin")
            assertEquals(100L * 1024L * 1024L, stagedBig.length())
            prepared.cleanup()
        } finally {
            largeFiles.forEach { it.delete() }
            outVbk.delete()
        }
    }

    // ========================================================================
    // TEST 7: Cancelling Backup Removes Partial File & Staging Artifacts
    // ========================================================================
    @Test
    fun testCancellingBackupDeletesPartialFiles() = runBlocking {
        val db = openDiskDb("vbk_cancel.db")
        val fixture = seedRichDataset(db, companyId = "comp_cancel")
        val outVbk = File(context.cacheDir, "cancelled_backup.vbk").apply { delete() }
        val cancelFlag = AtomicBoolean(false)

        try {
            VbkBackupEngine.createBackup(
                context = context, database = db,
                prefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = fixture.companyId),
                options = VbkBackupOptions(
                    companyId = fixture.companyId, businessName = "Cancel Co",
                    encryptWithPassword = false, outputFileOverride = outVbk
                ),
                isCancelled = { cancelFlag.get() },
                onProgress = { pct, _, _ ->
                    if (pct >= 25) cancelFlag.set(true)
                }
            )
            fail("Expected VbkCancelledException")
        } catch (_: VbkCancelledException) {
            // Expected!
        }

        assertFalse("Cancelled backup must delete partial .vbk file", outVbk.exists())
        val stagingLeftovers = File(context.filesDir, "vbk_staging").listFiles().orEmpty()
        assertEquals("Staging temp files must be securely deleted after cancel", 0, stagingLeftovers.size)
    }

    // ========================================================================
    // TEST 8: Compose UI Tests — BackupNowSheet & RestoreSummarySheet
    // ========================================================================
    @Test
    fun testBackupNowAndRestoreSummaryComposeUiInteractions() {
        assertEquals(PasswordStrength.WEAK, PasswordStrengthEvaluator.evaluate("12345"))
        assertEquals(PasswordStrength.STRONG, PasswordStrengthEvaluator.evaluate("Vanijya#2026!Vault"))

        // 8a. BackupNowSheet: password ON by default, risk confirmation required when OFF
        var capturedEncrypt: Boolean? = null
        var capturedMode: VbkDestinationMode? = null
        var showBackupSheet by mutableStateOf(true)
        var showRestoreSheet by mutableStateOf(false)
        var capturedRestoreMode: VbkRestoreMode? = null

        val sampleSummary = sampleRestoreSummary()

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    if (showBackupSheet) {
                        BackupNowSheet(
                            businessName = "Kaveri Hardware",
                            onDismiss = {},
                            onConfirmStart = { mode, enc, _, _ ->
                                capturedMode = mode
                                capturedEncrypt = enc
                            }
                        )
                    }
                    if (showRestoreSheet) {
                        RestoreSummarySheet(
                            summary = sampleSummary,
                            isFreshInstall = false,
                            hasAppLockConfigured = false,
                            biometricEnabled = false,
                            onVerifyPin = { _, cb -> cb(true) },
                            onConfirmRestore = { capturedRestoreMode = it },
                            onDismiss = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Encryption is ON by default -> CTA disabled until valid matching password entered
        composeTestRule.onNodeWithTag("backup_now_start_btn").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("backup_password_warning").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_password_input").performScrollTo().performTextInput("Strong#Pass2026")
        composeTestRule.onNodeWithTag("backup_confirm_password_input").performScrollTo().performTextInput("Strong#Pass2026")
        composeTestRule.onNodeWithTag("backup_now_start_btn").assertIsEnabled()

        // Toggle password OFF -> strong risk warning shown, CTA disabled until checkbox checked
        composeTestRule.onNodeWithTag("backup_encrypt_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("backup_unencrypted_warning").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_now_start_btn").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("backup_confirm_no_password_checkbox").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("backup_now_start_btn").assertIsEnabled()
        composeTestRule.onNodeWithTag("backup_now_start_btn").performClick()

        assertEquals(VbkDestinationMode.SAF_FILE, capturedMode)
        assertEquals(false, capturedEncrypt)

        // 8b. Switch to RestoreSummarySheet -> verify comparison & explicit Replace All confirmation
        showBackupSheet = false
        showRestoreSheet = true
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("restore_comparison_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("restore_summary_confirm_btn").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("restore_confirm_replace_checkbox").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("restore_summary_confirm_btn").assertIsEnabled()
        composeTestRule.onNodeWithTag("restore_mode_new_business").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("restore_summary_confirm_btn").performClick()
        assertEquals(VbkRestoreMode.NEW_BUSINESS, capturedRestoreMode)
    }

    // ========================================================================
    // TEST 9: 1.3x Font Scale Screenshots in Light, Dark & AMOLED Themes
    // ========================================================================
    @Test
    fun testStep8AScreenshotsAt130FontScaleLightDarkAmoled() {
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var screenMode by mutableStateOf("HUB")
        var hostViewRef: View? = null

        val sampleCompany = CompanyEntity(
            id = "c1", companyId = "c1", businessName = "Kaveri Hardware & Electricals",
            gstin = "27AABCK1234F1Z5", pan = "AABCK1234F", fyStartMonth = 4,
            createdAt = epoch(2025, 4, 1), updatedAt = epoch(2026, 3, 31)
        )
        val sampleBackupLogs = listOf(
            BackupLogEntity(
                id = "bl1", companyId = "c1", businessName = "Kaveri Hardware & Electricals",
                fileName = "Vanijya-Backup_Kaveri-Hardware_2026-03-31_1845.vbk",
                destinationLabel = "Downloads/Vanijya",
                sizeBytes = 14_820_412L, isEncrypted = true, includeMedia = true,
                totalRecords = 1_842L, mediaCount = 48,
                status = "COMPLETED", createdAtMs = epoch(2026, 3, 31)
            )
        )
        val sampleRestoreLogs = listOf(
            RestoreLogEntity(
                id = "rl1", companyId = "c1", sourceBusinessName = "Kaveri Hardware & Electricals",
                sourceFileName = "Vanijya-Backup_Kaveri-Hardware_2026-03-01_0930.vbk",
                restoreMode = "REPLACE_ALL", sourceSchemaVersion = 14, sourceAppVersion = "1.0",
                totalRecords = 1_620L, mediaCount = 41, status = "COMPLETED",
                restoredAtMs = epoch(2026, 3, 1)
            )
        )
        val summary = sampleRestoreSummary()

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    hostViewRef = LocalView.current
                    Surface(color = MaterialTheme.colorScheme.background) {
                        when (screenMode) {
                            "HUB" -> {
                                val listState = rememberLazyListState()
                                val expanded = remember { mutableStateMapOf<String, Boolean>() }
                                BackupRestoreSubScreen(
                                    prefs = AppPreferencesState(onboardingCompleted = true, activeCompanyId = "c1"),
                                    activeCompany = sampleCompany,
                                    reconciliationProps = SettingsReconciliationProps(
                                        step8AProps = SettingsBackupRestoreProps(
                                            backupLogs = sampleBackupLogs,
                                            restoreLogs = sampleRestoreLogs,
                                            lastBackupTimestampMs = epoch(2026, 3, 31),
                                            pendingSafetySnapshotPath = "/data/files/backups/safety_snapshot_2026-03-31.vbk"
                                        )
                                    ),
                                    showBackButton = true,
                                    listState = listState,
                                    highlightedKey = null,
                                    expandedSections = expanded,
                                    onBack = {},
                                    onVerifyPin = { _, cb -> cb(true) }
                                )
                            }
                            "BACKUP_NOW" -> BackupNowSheet(
                                businessName = "Kaveri Hardware & Electricals",
                                onDismiss = {},
                                onConfirmStart = { _, _, _, _ -> }
                            )
                            else -> RestoreSummarySheet(
                                summary = summary,
                                isFreshInstall = false,
                                hasAppLockConfigured = true,
                                biometricEnabled = true,
                                onVerifyPin = { _, cb -> cb(true) },
                                onConfirmRestore = {},
                                onDismiss = {}
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val outDir = File("build/outputs/step8a_screenshots").apply { mkdirs() }
        fun capturePng(fileName: String, isModalSheet: Boolean) {
            composeTestRule.waitForIdle()
            composeTestRule.runOnIdle {
                val target = if (isModalSheet) {
                    runCatching { WindowInspector.getGlobalWindowViews().lastOrNull() }.getOrNull()
                        ?: hostViewRef?.rootView ?: hostViewRef
                } else {
                    hostViewRef?.rootView ?: hostViewRef
                } ?: return@runOnIdle
                val w = target.width.coerceAtLeast(411)
                val h = target.height.coerceAtLeast(891)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                target.draw(Canvas(bmp))
                FileOutputStream(File(outDir, fileName)).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                bmp.recycle()
            }
        }

        val themes = listOf(
            ThemeMode.LIGHT to "light",
            ThemeMode.DARK to "dark",
            ThemeMode.AMOLED to "amoled"
        )
        val modes = listOf(
            Triple("HUB", "backup_restore_hub", false),
            Triple("BACKUP_NOW", "backup_now", true),
            Triple("RESTORE_SUMMARY", "restore_summary", true)
        )

        val generated = mutableListOf<String>()
        modes.forEach { (modeKey, prefix, isModal) ->
            screenMode = modeKey
            themes.forEach { (theme, suffix) ->
                activeTheme = theme
                composeTestRule.waitForIdle()
                val fname = "${prefix}_${suffix}_130.png"
                capturePng(fname, isModal)
                generated += fname
            }
        }

        assertEquals(9, generated.size)
        generated.forEach { fname ->
            val f = File(outDir, fname)
            assertTrue("Screenshot $fname must exist and be non-empty", f.exists() && f.length() > 1_000L)
        }
    }

    private fun sampleRestoreSummary(): VbkRestoreSummary = VbkRestoreSummary(
        sourceFileName = "Vanijya-Backup_Kaveri-Hardware_2026-03-31_1845.vbk",
        sourceSizeBytes = 14_820_412L,
        isEncrypted = true,
        primaryBusinessName = "Kaveri Hardware & Electricals",
        companies = listOf(VbkCompanySummary("c1", "Kaveri Hardware & Electricals", gstin = "27AABCK1234F1Z5")),
        createdAtLocal = "31 Mar 2026, 06:45 PM",
        createdAtUtc = "2026-03-31T13:15:00Z",
        createdAtMs = epoch(2026, 3, 31),
        appVersionName = "1.0",
        appVersionCode = 1,
        dbSchemaVersion = 14,
        financialYear = "FY 2025-26",
        deviceModel = "Pixel 8",
        totalRecords = 1_842L,
        areaCounts = VbkAreaCounts(
            companies = 1, parties = 84, items = 215, documents = 640,
            payments = 510, expenses = 140, employees = 18,
            payrollRuns = 12, fixedAssets = 8, gstSnapshots = 12, tdsTcsEntries = 15
        ),
        mediaCount = 48,
        mediaTotalBytes = 12_400_000L,
        willMigrateSchema = true,
        comparison = VbkRestoreComparison(
            hasExistingData = true,
            currentCounts = VbkAreaCounts(companies = 1, parties = 62, items = 190, documents = 512),
            backupCounts = VbkAreaCounts(companies = 1, parties = 84, items = 215, documents = 640)
        )
    )

    private fun readRawTableCounts(db: SQLiteDatabase): Map<String, Long> {
        val result = linkedMapOf<String, Long>()
        db.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT IN ('android_metadata', 'room_master_table') ORDER BY name",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val t = c.getString(0)
                db.rawQuery("SELECT COUNT(*) FROM `$t`", null).use { cnt ->
                    result[t] = if (cnt.moveToFirst()) cnt.getLong(0) else 0L
                }
            }
        }
        return result
    }

    private fun putFileZip(zos: ZipOutputStream, name: String, file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        zos.putNextEntry(ZipEntry(name))
        FileInputStream(file).use { fis ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
                zos.write(buf, 0, n)
            }
        }
        zos.closeEntry()
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun putBytesZip(zos: ZipOutputStream, name: String, data: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        zos.putNextEntry(ZipEntry(name))
        md.update(data)
        zos.write(data)
        zos.closeEntry()
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
