package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.ChequeEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.BankAccountCalculator
import com.example.core.model.BankCsvReconciliationEngine
import com.example.core.model.CashBankConstants
import com.example.core.model.CashBookCalculator
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.StockAndFinanceReportPdfGenerators
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.feature.cash.CashBankDashboardSnapshot
import com.example.feature.cash.CashBankFoundationScreen
import com.example.feature.cash.CashBankScreenCallbacks
import com.example.feature.cash.CashBankScreenData
import com.example.feature.home.HomeDashboardScreen
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step5ACashBankRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_5a"
    private val baseMs = 1_776_500_000_000L // Mid-April 2026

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
        bankName = "HDFC Bank",
        bankAccountNo = "50200011224821",
        bankIfsc = "HDFC0000123",
        upiId = "shreeganesh@hdfcbank",
        createdAt = baseMs,
        updatedAt = baseMs
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // TEST 1: Cash book closing balance == exact sum of all cash sources
    // -------------------------------------------------------------------------
    @Test
    fun cashBookClosingBalanceMatchesExactSumOfAllCashSources() = runBlocking {
        val dao3 = db.step3ADao()
        val dao5 = db.step5ADao()
        val dao2 = db.step2Dao()

        dao2.upsertParty(
            PartyEntity(
                id = "party_cust_1",
                companyId = companyId,
                name = "Bharat Retail Mart",
                partyType = "CUSTOMER",
                openingBalancePaise = 0L,
                currentBalancePaise = 0L,
                createdAt = baseMs,
                updatedAt = baseMs
            )
        )
        dao2.upsertParty(
            PartyEntity(
                id = "party_sup_1",
                companyId = companyId,
                name = "Deccan Wholesale",
                partyType = "SUPPLIER",
                openingBalancePaise = 0L,
                currentBalancePaise = 0L,
                createdAt = baseMs,
                updatedAt = baseMs
            )
        )
        val bankA = dao5.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_hdfc",
                companyId = companyId,
                accountName = "HDFC Current",
                bankName = "HDFC Bank",
                accountNumber = "50200011224821",
                openingBalancePaise = 2_00_000_00L,
                openingDate = baseMs - 86_400_000L,
                isDefault = true,
                isActive = true
            )
        )

        // 1. Cash Sale: +₹15,000.00
        dao3.saveOrUpdateSalesDocumentInTransaction(
            header = TxnEntity(
                id = "txn_cash_sale",
                companyId = companyId,
                docType = SalesDocTypes.CASH_SALE,
                docNumber = "CS-001",
                txnDate = baseMs,
                partyId = "party_cust_1",
                partyName = "Bharat Retail Mart",
                grandTotalPaise = 15_000_00L,
                paidAmountPaise = 15_000_00L,
                balanceAmountPaise = 0L,
                status = "Paid",
                createdAt = baseMs,
                updatedAt = baseMs
            ),
            lines = listOf(
                TxnLineEntity(
                    id = "line_cs_1",
                    companyId = companyId,
                    txnId = "txn_cash_sale",
                    lineIndex = 1,
                    itemName = "Basmati Rice",
                    qty = 10L,
                    unitPricePaise = 1_500_00L,
                    taxablePaise = 15_000_00L,
                    lineTotalPaise = 15_000_00L
                )
            ),
            charges = emptyList(),
            taxLines = emptyList(),
            immediatePaymentReceivedPaise = 15_000_00L,
            immediatePaymentModesJson = "CASH"
        )

        // 2. Purchase Bill with immediate cash paid: -₹4,200.50
        dao3.saveOrUpdateSalesDocumentInTransaction(
            header = TxnEntity(
                id = "txn_cash_pur",
                companyId = companyId,
                docType = SalesDocTypes.PURCHASE_BILL,
                docNumber = "PB-001",
                txnDate = baseMs + 1_000L,
                partyId = "party_sup_1",
                partyName = "Deccan Wholesale",
                grandTotalPaise = 4_200_50L,
                paidAmountPaise = 4_200_50L,
                balanceAmountPaise = 0L,
                status = "Paid",
                createdAt = baseMs + 1_000L,
                updatedAt = baseMs + 1_000L
            ),
            lines = emptyList(),
            charges = emptyList(),
            taxLines = emptyList(),
            immediatePaymentReceivedPaise = 4_200_50L,
            immediatePaymentModesJson = "CASH"
        )

        // 3. Payment-In Cash: +₹8,500.00
        dao3.recordPaymentWithAllocationsInTransaction(
            payment = PaymentEntity(
                id = "pay_in_cash",
                companyId = companyId,
                paymentNumber = "RCP-101",
                paymentType = "PAYMENT_IN",
                paymentDate = baseMs + 2_000L,
                partyId = "party_cust_1",
                partyName = "Bharat Retail Mart",
                totalAmountPaise = 8_500_00L,
                primaryMode = "CASH",
                modesSplitJson = "CASH:850000",
                status = "Paid",
                createdAt = baseMs + 2_000L,
                updatedAt = baseMs + 2_000L
            ),
            allocations = emptyList(),
            cheque = null
        )

        // 4. Payment-Out Cash: -₹2,100.00
        dao3.recordPaymentWithAllocationsInTransaction(
            payment = PaymentEntity(
                id = "pay_out_cash",
                companyId = companyId,
                paymentNumber = "PAY-101",
                paymentType = "PAYMENT_OUT",
                paymentDate = baseMs + 3_000L,
                partyId = "party_sup_1",
                partyName = "Deccan Wholesale",
                totalAmountPaise = 2_100_00L,
                primaryMode = "CASH",
                modesSplitJson = "CASH:210000",
                status = "Paid",
                createdAt = baseMs + 3_000L,
                updatedAt = baseMs + 3_000L
            ),
            allocations = emptyList(),
            cheque = null
        )

        // 5. Manual Cash In (+₹3,000.00) & Manual Cash Out (-₹750.25)
        dao5.saveCashEntryInTransaction(
            CashEntryEntity(
                id = "man_in_1",
                companyId = companyId,
                entryDate = baseMs + 4_000L,
                direction = CashBankConstants.DIR_IN,
                entryType = CashBankConstants.TYPE_MANUAL,
                amountPaise = 3_000_00L,
                category = "Capital Introduced",
                note = "Owner petty cash top-up"
            )
        )
        dao5.saveCashEntryInTransaction(
            CashEntryEntity(
                id = "man_out_1",
                companyId = companyId,
                entryDate = baseMs + 5_000L,
                direction = CashBankConstants.DIR_OUT,
                entryType = CashBankConstants.TYPE_MANUAL,
                amountPaise = 750_25L,
                category = "Shop Expenses",
                note = "Courier & tea"
            )
        )

        // 6. Cash Adjustment (shortage -₹125.00 with mandatory reason)
        dao5.saveCashEntryInTransaction(
            CashEntryEntity(
                id = "adj_1",
                companyId = companyId,
                entryDate = baseMs + 6_000L,
                direction = CashBankConstants.DIR_OUT,
                entryType = CashBankConstants.TYPE_ADJUSTMENT,
                amountPaise = 125_00L,
                category = "Cash Adjustment",
                sourceType = CashBankConstants.SOURCE_ADJUSTMENT,
                adjustmentReason = "Evening cash box recount shortage"
            )
        )

        // 7. Transfer Cash -> Bank (-₹5,000.00 from cash)
        dao5.recordTransferInTransaction(
            companyId = companyId,
            fromAccountId = "CASH",
            toAccountId = bankA.id,
            amountPaise = 5_000_00L,
            transferDate = baseMs + 7_000L,
            note = "Evening bank deposit"
        )

        val expectedExactPaise =
            15_000_00L - 4_200_50L + 8_500_00L - 2_100_00L + 3_000_00L - 750_25L - 125_00L - 5_000_00L
        val entries = dao5.getCashEntriesChronologicalNow(companyId)
        val totalBalance = CashBookCalculator.totalCashBalancePaise(entries)
        val daySummary = CashBookCalculator.computePeriodSummary(
            allEntries = entries,
            periodStartMs = CashBankConstants.startOfDayMs(baseMs),
            periodEndMs = CashBankConstants.endOfDayMs(baseMs)
        )

        assertEquals(expectedExactPaise, totalBalance)
        assertEquals(expectedExactPaise, daySummary.closingBalancePaise)
        assertEquals(expectedExactPaise, daySummary.rows.last().runningBalancePaise)
    }

    // -------------------------------------------------------------------------
    // TEST 2: Transfer between two bank accounts (and bank<->cash) changes BOTH and nothing else
    // -------------------------------------------------------------------------
    @Test
    fun transferChangesBothAccountsAndLeavesOthersUntouched() = runBlocking {
        val dao5 = db.step5ADao()
        val bankA = dao5.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_a",
                companyId = companyId,
                accountName = "HDFC Current",
                bankName = "HDFC",
                accountNumber = "111122223333",
                openingBalancePaise = 1_00_000_00L,
                isDefault = true
            )
        )
        val bankB = dao5.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_b",
                companyId = companyId,
                accountName = "ICICI Merchant",
                bankName = "ICICI",
                accountNumber = "444455556666",
                openingBalancePaise = 50_000_00L
            )
        )
        val bankC = dao5.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_c",
                companyId = companyId,
                accountName = "SBI Reserve",
                bankName = "SBI",
                accountNumber = "777788889999",
                openingBalancePaise = 75_000_00L
            )
        )

        // Bank A -> Bank B: ₹25,000.00
        dao5.recordTransferInTransaction(
            companyId = companyId,
            fromAccountId = bankA.id,
            toAccountId = bankB.id,
            amountPaise = 25_000_00L,
            transferDate = baseMs,
            referenceNo = "TRF-AB-01"
        )

        // Bank B -> CASH: ₹10,000.00
        dao5.recordTransferInTransaction(
            companyId = companyId,
            fromAccountId = bankB.id,
            toAccountId = "CASH",
            amountPaise = 10_000_00L,
            transferDate = baseMs + 1_000L,
            referenceNo = "TRF-BC-02"
        )

        val bankEntries = dao5.getBankEntriesChronologicalNow(companyId)
        val cashEntries = dao5.getCashEntriesChronologicalNow(companyId)

        assertEquals(75_000_00L, BankAccountCalculator.computeAccountBalancePaise(bankA, bankEntries))
        assertEquals(65_000_00L, BankAccountCalculator.computeAccountBalancePaise(bankB, bankEntries))
        assertEquals(75_000_00L, BankAccountCalculator.computeAccountBalancePaise(bankC, bankEntries)) // Untouched!
        assertEquals(10_000_00L, CashBookCalculator.totalCashBalancePaise(cashEntries))
    }

    // -------------------------------------------------------------------------
    // TEST 3: Bounced cheque reverses party ledger & Cleared cheque posts to bank
    // -------------------------------------------------------------------------
    @Test
    fun chequeClearPostsToBankAndChequeBounceReversesPartyLedger() = runBlocking {
        val dao2 = db.step2Dao()
        val dao3 = db.step3ADao()
        val dao5 = db.step5ADao()

        val bank = dao5.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_chq",
                companyId = companyId,
                accountName = "HDFC Main",
                bankName = "HDFC",
                accountNumber = "90001234",
                openingBalancePaise = 50_000_00L,
                isDefault = true
            )
        )
        dao2.upsertParty(
            PartyEntity(
                id = "cust_chq",
                companyId = companyId,
                name = "Kalyani Distributors",
                partyType = "CUSTOMER",
                openingBalancePaise = 0L,
                currentBalancePaise = 0L,
                createdAt = baseMs,
                updatedAt = baseMs
            )
        )

        // Create credit invoice of ₹20,000.00
        val inv = dao3.saveOrUpdateSalesDocumentInTransaction(
            header = TxnEntity(
                id = "inv_chq_1",
                companyId = companyId,
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-CHQ-1",
                txnDate = baseMs,
                partyId = "cust_chq",
                partyName = "Kalyani Distributors",
                grandTotalPaise = 20_000_00L,
                paidAmountPaise = 0L,
                balanceAmountPaise = 20_000_00L,
                status = "Unpaid",
                createdAt = baseMs,
                updatedAt = baseMs
            ),
            lines = emptyList(),
            charges = emptyList(),
            taxLines = emptyList()
        )

        // Receive Cheque #1 (₹12,000) -> will be CLEARED
        dao3.recordPaymentWithAllocationsInTransaction(
            payment = PaymentEntity(
                id = "pay_chq_clear",
                companyId = companyId,
                paymentNumber = "RCP-CHQ-1",
                paymentType = "PAYMENT_IN",
                paymentDate = baseMs + 100L,
                partyId = "cust_chq",
                partyName = "Kalyani Distributors",
                totalAmountPaise = 12_000_00L,
                primaryMode = "CHEQUE",
                modesSplitJson = "CHEQUE:1200000",
                chequeId = "chq_clear_1",
                bankAccountId = bank.id,
                bankAccountName = bank.accountName
            ),
            allocations = listOf(
                PaymentAllocationEntity(
                    id = "alloc_c1",
                    companyId = companyId,
                    paymentId = "pay_chq_clear",
                    txnId = inv.id,
                    txnDocNumber = inv.docNumber,
                    allocatedAmountPaise = 12_000_00L
                )
            ),
            cheque = ChequeEntity(
                id = "chq_clear_1",
                companyId = companyId,
                paymentId = "pay_chq_clear",
                partyId = "cust_chq",
                partyName = "Kalyani Distributors",
                chequeType = "RECEIVABLE",
                chequeNumber = "600111",
                bankName = "HDFC Bank",
                bankAccountId = bank.id,
                chequeDate = baseMs + 100L,
                dueDate = baseMs + 200L,
                amountPaise = 12_000_00L,
                status = "IN_HAND"
            )
        )

        // Before clearing, bank balance is still opening ₹50,000
        assertEquals(50_000_00L, BankAccountCalculator.computeAccountBalancePaise(bank, dao5.getBankEntriesChronologicalNow(companyId)))

        // Mark Cheque #1 CLEARED -> bank balance rises to ₹62,000
        dao3.updateChequeStatusInTransaction(companyId, "chq_clear_1", "CLEARED")
        assertEquals(62_000_00L, BankAccountCalculator.computeAccountBalancePaise(bank, dao5.getBankEntriesChronologicalNow(companyId)))

        // Receive Cheque #2 (₹8,000) -> will BOUNCE with ₹250 penalty
        dao3.recordPaymentWithAllocationsInTransaction(
            payment = PaymentEntity(
                id = "pay_chq_bounce",
                companyId = companyId,
                paymentNumber = "RCP-CHQ-2",
                paymentType = "PAYMENT_IN",
                paymentDate = baseMs + 300L,
                partyId = "cust_chq",
                partyName = "Kalyani Distributors",
                totalAmountPaise = 8_000_00L,
                primaryMode = "CHEQUE",
                modesSplitJson = "CHEQUE:800000",
                chequeId = "chq_bounce_2",
                bankAccountId = bank.id,
                bankAccountName = bank.accountName
            ),
            allocations = listOf(
                PaymentAllocationEntity(
                    id = "alloc_b2",
                    companyId = companyId,
                    paymentId = "pay_chq_bounce",
                    txnId = inv.id,
                    txnDocNumber = inv.docNumber,
                    allocatedAmountPaise = 8_000_00L
                )
            ),
            cheque = ChequeEntity(
                id = "chq_bounce_2",
                companyId = companyId,
                paymentId = "pay_chq_bounce",
                partyId = "cust_chq",
                partyName = "Kalyani Distributors",
                chequeType = "RECEIVABLE",
                chequeNumber = "600222",
                bankName = "HDFC Bank",
                bankAccountId = bank.id,
                chequeDate = baseMs + 300L,
                dueDate = baseMs + 400L,
                amountPaise = 8_000_00L,
                status = "DEPOSITED"
            )
        )

        // Invoice is temporarily Paid (0 balance)
        assertEquals(0L, dao3.getTxnByIdNow(inv.id)!!.balanceAmountPaise)

        // Bounce Cheque #2 with ₹250 charges
        dao3.updateChequeStatusInTransaction(
            companyId = companyId,
            chequeId = "chq_bounce_2",
            newStatus = "BOUNCED",
            bounceChargesPaise = 250_00L,
            bounceReason = "Insufficient funds"
        )

        // Invoice balance restored to ₹8,000, Party balance reversed to ₹8,250 receivable, bank unchanged at ₹62,000
        assertEquals(8_000_00L, dao3.getTxnByIdNow(inv.id)!!.balanceAmountPaise)
        assertEquals(8_250_00L, dao3.getPartyById("cust_chq")!!.currentBalancePaise)
        assertEquals(62_000_00L, BankAccountCalculator.computeAccountBalancePaise(bank, dao5.getBankEntriesChronologicalNow(companyId)))
    }

    // -------------------------------------------------------------------------
    // TEST 4: Editing or deleting a payment reverses the old cash/bank entry
    // -------------------------------------------------------------------------
    @Test
    fun editAndDeletePaymentReversesOldCashAndBankEntries() = runBlocking {
        val dao2 = db.step2Dao()
        val dao3 = db.step3ADao()
        val dao5 = db.step5ADao()

        val bank = dao5.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_pay_edit",
                companyId = companyId,
                accountName = "Axis Current",
                bankName = "Axis Bank",
                accountNumber = "88881234",
                openingBalancePaise = 10_000_00L,
                isDefault = true
            )
        )
        dao2.upsertParty(
            PartyEntity(
                id = "cust_edit",
                companyId = companyId,
                name = "Omkar Enterprises",
                partyType = "CUSTOMER",
                openingBalancePaise = 0L,
                currentBalancePaise = 0L,
                createdAt = baseMs,
                updatedAt = baseMs
            )
        )

        // 1. Record Payment-In in CASH for ₹9,000.00
        val pay = PaymentEntity(
            id = "pay_edit_1",
            companyId = companyId,
            paymentNumber = "RCP-ED-1",
            paymentType = "PAYMENT_IN",
            paymentDate = baseMs,
            partyId = "cust_edit",
            partyName = "Omkar Enterprises",
            totalAmountPaise = 9_000_00L,
            primaryMode = "CASH",
            modesSplitJson = "CASH:900000"
        )
        dao3.recordPaymentWithAllocationsInTransaction(pay, emptyList(), null)
        assertEquals(9_000_00L, CashBookCalculator.totalCashBalancePaise(dao5.getCashEntriesChronologicalNow(companyId)))
        assertEquals(10_000_00L, BankAccountCalculator.computeAccountBalancePaise(bank, dao5.getBankEntriesChronologicalNow(companyId)))

        // 2. Edit the SAME payment -> switch to UPI on Axis Bank with ₹11,500.00
        dao3.recordPaymentWithAllocationsInTransaction(
            payment = pay.copy(
                totalAmountPaise = 11_500_00L,
                primaryMode = "UPI",
                modesSplitJson = "UPI:1150000",
                bankAccountId = bank.id,
                bankAccountName = bank.accountName
            ),
            allocations = emptyList(),
            cheque = null
        )
        // Old cash entry reversed -> Cash is ₹0; Bank is ₹10,000 + ₹11,500 = ₹21,500
        assertEquals(0L, CashBookCalculator.totalCashBalancePaise(dao5.getCashEntriesChronologicalNow(companyId)))
        assertEquals(21_500_00L, BankAccountCalculator.computeAccountBalancePaise(bank, dao5.getBankEntriesChronologicalNow(companyId)))

        // 3. Delete the payment -> Bank entry reversed back to ₹10,000
        dao3.deletePaymentInTransaction(companyId, pay.id, "Duplicate receipt")
        assertEquals(0L, CashBookCalculator.totalCashBalancePaise(dao5.getCashEntriesChronologicalNow(companyId)))
        assertEquals(10_000_00L, BankAccountCalculator.computeAccountBalancePaise(bank, dao5.getBankEntriesChronologicalNow(companyId)))
    }

    // -------------------------------------------------------------------------
    // TEST 5: Bank Reconciliation CSV parsing & local auto-matching
    // -------------------------------------------------------------------------
    @Test
    fun bankReconciliationCsvParserAndAutoMatcherWorksOffline() {
        val sampleCsv = """
            Txn Date,Narration,Chq/Ref No.,Debit,Credit
            18/04/2026,"UPI/CR/410982, Bharat Retail",UTR410982,,"₹15,250.50"
            19/04/2026,"NEFT/DR/Deccan Wholesale",NEFT8821,"₹8,400.00",
            20/04/2026,"SMS Alert Charges Q1",CHG001,"₹118.00",
        """.trimIndent()

        val grid = BankCsvReconciliationEngine.parseCsvGrid(sampleCsv)
        assertEquals(4, grid.size)
        val mapping = BankCsvReconciliationEngine.autoDetectMapping(grid)
        val (rows, skipped) = BankCsvReconciliationEngine.extractStatementRows(grid, mapping)
        assertEquals(0, skipped)
        assertEquals(3, rows.size)
        assertEquals(15_250_50L, rows[0].amountPaise)
        assertEquals(CashBankConstants.DIR_DEPOSIT, rows[0].direction)
        assertEquals(8_400_00L, rows[1].amountPaise)
        assertEquals(CashBankConstants.DIR_WITHDRAWAL, rows[1].direction)

        val day18Ms = BankCsvReconciliationEngine.parseDateMs("18/04/2026")!!
        val day19Ms = BankCsvReconciliationEngine.parseDateMs("19/04/2026")!!
        val bookEntries = listOf(
            BankEntryEntity(
                id = "be_1",
                companyId = companyId,
                bankAccountId = "bank_1",
                entryDate = day18Ms,
                direction = CashBankConstants.DIR_DEPOSIT,
                entryType = CashBankConstants.TYPE_PAYMENT_IN,
                amountPaise = 15_250_50L,
                referenceNo = "UTR410982",
                reconciliationStatus = CashBankConstants.RECON_UNCLEARED
            ),
            BankEntryEntity(
                id = "be_2",
                companyId = companyId,
                bankAccountId = "bank_1",
                entryDate = day19Ms - 86_400_000L, // 1 day earlier -> within ±3 days window
                direction = CashBankConstants.DIR_WITHDRAWAL,
                entryType = CashBankConstants.TYPE_PAYMENT_OUT,
                amountPaise = 8_400_00L,
                referenceNo = "NEFT8821",
                reconciliationStatus = CashBankConstants.RECON_UNCLEARED
            )
        )

        val matchResult = BankCsvReconciliationEngine.autoMatchRows(rows, bookEntries, dateWindowDays = 3)
        assertEquals(2, matchResult.matchedPairs.size)
        assertEquals(1, matchResult.unmatchedCsvRows.size)
        assertEquals(118_00L, matchResult.unmatchedCsvRows.first().amountPaise)
        assertEquals("be_1", matchResult.matchedPairs[0].matchedEntry.id)
        assertEquals("be_2", matchResult.matchedPairs[1].matchedEntry.id)
    }

    // -------------------------------------------------------------------------
    // TEST 6: Cash Book & Bank Statement PDFs with 1, 40, and 300 rows (repeating headers, overlap == 0)
    // -------------------------------------------------------------------------
    @Test
    fun cashBookAndBankStatementPdfsRender1And40And300RowsWithZeroOverlap() {
        val company = sampleCompany()
        val settings = PdfPrintSettings()
        val bankAccount = BankAccountEntity(
            id = "bank_pdf",
            companyId = companyId,
            accountName = "HDFC Current A/C",
            bankName = "HDFC Bank",
            accountNumber = "50200011224821",
            openingBalancePaise = 1_00_000_00L
        )

        listOf(1, 40, 300).forEach { rowCount ->
            val cashEntries = (1..rowCount).map { idx ->
                CashEntryEntity(
                    id = "ce_$rowCount-$idx",
                    companyId = companyId,
                    entryNumber = "CV-${idx.toString().padStart(4, '0')}",
                    entryDate = baseMs + idx * 60_000L,
                    direction = if (idx % 3 == 0) CashBankConstants.DIR_OUT else CashBankConstants.DIR_IN,
                    entryType = if (idx % 10 == 0) CashBankConstants.TYPE_ADJUSTMENT else CashBankConstants.TYPE_MANUAL,
                    amountPaise = (idx * 125_50L),
                    category = if (idx % 3 == 0) "Shop Expenses" else "Sales Cash",
                    partyName = "Party $idx",
                    note = "Cash voucher entry #$idx for verification",
                    adjustmentReason = if (idx % 10 == 0) "Drawer tally" else ""
                )
            }
            val cashSummary = CashBookCalculator.computePeriodSummary(
                allEntries = cashEntries,
                periodStartMs = baseMs,
                periodEndMs = baseMs + (rowCount + 10) * 60_000L
            )
            val cashSpec = StockAndFinanceReportPdfGenerators.buildRealCashBookSpec(
                summary = cashSummary,
                periodLabel = "Test Period ($rowCount rows)"
            )
            val cashPdf = VanijyaReportPdfEngine.renderReportPdf(context, company, cashSpec, settings)
            assertValidPdfFile(cashPdf.file)
            assertEquals("Cash Book ($rowCount rows) must have zero overlaps", 0, cashPdf.audit.overlapCount)
            if (rowCount >= 40) {
                assertTrue("Cash Book ($rowCount rows) must paginate with repeating headers", cashPdf.pageCount >= 2)
                assertEquals("Repeating table header on every page", cashPdf.pageCount, cashPdf.audit.tableHeaderPages.size)
            }

            val bankEntries = (1..rowCount).map { idx ->
                BankEntryEntity(
                    id = "be_$rowCount-$idx",
                    companyId = companyId,
                    bankAccountId = bankAccount.id,
                    bankAccountName = bankAccount.accountName,
                    entryNumber = "BV-${idx.toString().padStart(4, '0')}",
                    entryDate = baseMs + idx * 60_000L,
                    direction = if (idx % 2 == 0) CashBankConstants.DIR_WITHDRAWAL else CashBankConstants.DIR_DEPOSIT,
                    entryType = if (idx % 2 == 0) CashBankConstants.TYPE_PAYMENT_OUT else CashBankConstants.TYPE_PAYMENT_IN,
                    paymentMode = "UPI",
                    amountPaise = (idx * 250_00L),
                    partyName = "Counterparty $idx",
                    referenceNo = "UTR$idx",
                    note = "Bank statement line #$idx"
                )
            }
            val bankSummary = BankAccountCalculator.computeBankStatement(
                account = bankAccount,
                allBankEntries = bankEntries,
                periodStartMs = baseMs,
                periodEndMs = baseMs + (rowCount + 10) * 60_000L
            )
            val bankSpec = StockAndFinanceReportPdfGenerators.buildRealBankStatementSpec(
                summary = bankSummary,
                periodLabel = "Test Period ($rowCount rows)"
            )
            val bankPdf = VanijyaReportPdfEngine.renderReportPdf(context, company, bankSpec, settings)
            assertValidPdfFile(bankPdf.file)
            assertEquals("Bank Statement ($rowCount rows) must have zero overlaps", 0, bankPdf.audit.overlapCount)
            if (rowCount >= 40) {
                assertTrue("Bank Statement ($rowCount rows) must paginate", bankPdf.pageCount >= 2)
                assertEquals("Repeating table header on every page", bankPdf.pageCount, bankPdf.audit.tableHeaderPages.size)
            }
        }
    }

    private fun assertValidPdfFile(file: File) {
        assertTrue("PDF file must exist: ${file.name}", file.exists())
        assertTrue("PDF file must be non-empty", file.length() > 150L)
        val hdr = ByteArray(5)
        FileInputStream(file).use { it.read(hdr) }
        assertEquals("%PDF-", String(hdr, StandardCharsets.US_ASCII))
    }

    // -------------------------------------------------------------------------
    // TEST 7: Compose UI Test — Record a Cash In entry and verify it appears in the day view
    // -------------------------------------------------------------------------
    @Test
    fun composeUi_recordCashInEntryAppearsInDayView() {
        composeTestRule.setContent {
            var cashEntries by remember { mutableStateOf<List<CashEntryEntity>>(emptyList()) }
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                CashBankFoundationScreen(
                    data = CashBankScreenData(
                        activeCompany = sampleCompany(),
                        cashEntries = cashEntries
                    ),
                    callbacks = CashBankScreenCallbacks(
                        onSaveCashEntry = { newEntry ->
                            cashEntries = cashEntries + newEntry
                        }
                    )
                )
            }
        }

        // Tap "Cash In" button
        composeTestRule.onNodeWithTag("cash_in_btn").assertIsDisplayed().performClick()
        // Fill amount & note
        composeTestRule.onNodeWithTag("cash_entry_amount_input").performTextInput("2450")
        composeTestRule.onNodeWithTag("cash_entry_note_input").performTextInput("Morning counter cash receipt")
        // Save
        composeTestRule.onNodeWithTag("cash_entry_save_btn").performClick()

        // Verify entry appears in the day view (scroll past summary & owner capital card)
        composeTestRule.onNodeWithTag("cash_book_tab")
            .performScrollToNode(androidx.compose.ui.test.hasText("Morning counter cash receipt", substring = true))
        composeTestRule.onNodeWithText("Morning counter cash receipt").assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // TEST 8: Screenshot tests in Light, Dark, and AMOLED at 1.3x font scale
    // -------------------------------------------------------------------------
    @Test
    fun screenshotAudit_cashBankHubAndHeroCard_LightDarkAmoled_130FontScale() {
        val todayMs = System.currentTimeMillis()
        val accounts = listOf(
            BankAccountEntity(
                id = "bank_ss_1",
                companyId = companyId,
                accountName = "HDFC Current A/C",
                bankName = "HDFC Bank",
                accountNumber = "50200011224821",
                ifscCode = "HDFC0000123",
                openingBalancePaise = 2_48_000_00L,
                upiId = "shreeganesh@hdfcbank",
                isDefault = true,
                isActive = true
            ),
            BankAccountEntity(
                id = "bank_ss_2",
                companyId = companyId,
                accountName = "ICICI UPI Settlement",
                bankName = "ICICI Bank",
                accountNumber = "000905009014",
                ifscCode = "ICIC0000009",
                openingBalancePaise = 1_05_000_00L,
                upiId = "ganesh.pos@icici",
                isDefault = false,
                isActive = true
            )
        )
        val cashEntries = listOf(
            CashEntryEntity(
                id = "ce_ss_1",
                companyId = companyId,
                entryNumber = "CS-101",
                entryDate = todayMs,
                direction = CashBankConstants.DIR_IN,
                entryType = CashBankConstants.TYPE_SALE,
                amountPaise = 42_500_00L,
                category = "Sales Cash",
                partyName = "Walk-in Cash Customer",
                sourceType = CashBankConstants.SOURCE_TXN,
                sourceId = "txn_1",
                sourceNumber = "CS-101",
                note = "Counter cash sales"
            ),
            CashEntryEntity(
                id = "ce_ss_2",
                companyId = companyId,
                entryNumber = "CADJ-01",
                entryDate = todayMs,
                direction = CashBankConstants.DIR_OUT,
                entryType = CashBankConstants.TYPE_ADJUSTMENT,
                amountPaise = 250_00L,
                category = "Cash Adjustment",
                sourceType = CashBankConstants.SOURCE_ADJUSTMENT,
                note = "Petty cash tally",
                adjustmentReason = "Drawer coin rounding"
            )
        )
        val bankEntries = listOf(
            BankEntryEntity(
                id = "be_ss_1",
                companyId = companyId,
                bankAccountId = "bank_ss_1",
                bankAccountName = "HDFC Current A/C",
                entryNumber = "RCP-901",
                entryDate = todayMs,
                direction = CashBankConstants.DIR_DEPOSIT,
                entryType = CashBankConstants.TYPE_PAYMENT_IN,
                paymentMode = "UPI",
                amountPaise = 18_000_00L,
                partyName = "Bharat Retail Mart",
                note = "UPI settlement"
            )
        )

        val outDir = File("build/outputs/step5a_screenshots").apply { mkdirs() }
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var showHero by mutableStateOf(false)
        var rootViewRef: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    if (!showHero) {
                        CashBankFoundationScreen(
                            data = CashBankScreenData(
                                activeCompany = sampleCompany(),
                                bankAccounts = accounts,
                                cashEntries = cashEntries,
                                bankEntries = bankEntries
                            )
                        )
                    } else {
                        HomeDashboardScreen(
                            prefs = AppPreferencesState(themeMode = activeTheme),
                            companies = listOf(sampleCompany()),
                            activeCompany = sampleCompany(),
                            recentAuditLogs = emptyList(),
                            onToggleHideAmounts = {},
                            onLockNow = {},
                            onSwitchCompany = {},
                            onCreateAdditionalCompany = { _, _ -> },
                            onSwitchUserByPin = { _, _ -> },
                            onNavigateToRoute = {},
                            cashBankSnapshot = CashBankDashboardSnapshot(
                                bankAccounts = accounts,
                                cashEntries = cashEntries,
                                bankEntries = bankEntries
                            )
                        )
                    }
                }
            }
        }

        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            activeTheme = mode
            showHero = false
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("cash_bank_hub_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "cash_bank_hub_${mode.name.lowercase()}_130.png"))

            showHero = true
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("dashboard_hero_cash_bank_card").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "dashboard_hero_${mode.name.lowercase()}_130.png"))
        }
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
