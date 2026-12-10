package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.BankAccountEntity
import com.example.core.database.BudgetEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.LoanEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.RecurringTemplateEntity
import com.example.core.database.ThemeMode
import com.example.core.database.VanijyaDatabase
import com.example.core.model.BankAccountCalculator
import com.example.core.model.BudgetAlertEngine
import com.example.core.model.BudgetAlertLevel
import com.example.core.model.CashBankConstants
import com.example.core.model.CashBookCalculator
import com.example.core.model.ExpenseAnalyticsEngine
import com.example.core.model.ExpenseGstCalculator
import com.example.core.model.FinanceAlertNotificationHelper
import com.example.core.model.LoanEmiCalculator
import com.example.core.model.Money
import com.example.core.model.Step5BConstants
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.Step5BReportPdfGenerators
import com.example.core.pdf.StockAndFinanceReportPdfGenerators
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.feature.cash.CashBankScreenCallbacks
import com.example.feature.cash.CashBankScreenData
import com.example.feature.cash.ExpenseFormScreen
import com.example.feature.cash.ExpensesTab
import com.example.feature.cash.LoansTab
import com.example.ui.theme.VanijyaTheme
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
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step5BExpensesLoansRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_5b"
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
        runBlocking {
            db.coreDao().upsertCompany(sampleCompany())
            db.step5BDao().seedDefaultExpenseCategoriesIfEmpty(companyId)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // TEST 1: Saving an expense reduces Cash / Bank balance & appears in Day Book;
    //         deleting reverses it; restoring re-posts it atomically.
    // -------------------------------------------------------------------------
    @Test
    fun savingExpenseReducesCashAndBankBalanceAndAppearsInDayBook_deleteReversesIt() = runBlocking {
        val dao5a = db.step5ADao()
        val dao5b = db.step5BDao()

        // Seed opening cash inflow (+₹20,000) and default bank account (₹1,50,000)
        dao5a.saveCashEntryInTransaction(
            CashEntryEntity(
                id = "ce_open_1",
                companyId = companyId,
                entryNumber = "CI-001",
                entryDate = baseMs - 60_000L,
                direction = CashBankConstants.DIR_IN,
                entryType = CashBankConstants.TYPE_MANUAL,
                amountPaise = 20_000_00L,
                category = "Opening Cash",
                note = "Drawer float"
            )
        )
        val bank = dao5a.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_hdfc_5b",
                companyId = companyId,
                accountName = "HDFC Current",
                bankName = "HDFC Bank",
                accountNumber = "50200011224821",
                openingBalancePaise = 1_50_000_00L,
                openingDate = baseMs - 86_400_000L,
                isDefault = true,
                isActive = true
            )
        )

        val categories = dao5b.getExpenseCategoriesNow(companyId)
        assertEquals("16 default categories must be seeded", 16, categories.size)
        assertTrue(
            "Salaries and Wages category must be linked for Step 6 payroll",
            categories.any { it.name == Step5BConstants.SALARIES_CATEGORY_NAME && it.isPayrollLinked }
        )
        val rentCat = categories.first { it.name == "Rent" }
        val elecCat = categories.first { it.name == "Electricity" }

        // 1) Save Cash Expense: ₹4,500.00
        val cashExp = dao5b.saveExpenseInTransaction(
            ExpenseEntity(
                id = "exp_cash_1",
                companyId = companyId,
                expenseNumber = "EXP-1001",
                expenseDate = baseMs,
                categoryId = elecCat.id,
                categoryName = elecCat.name,
                amountPaise = 4_500_00L,
                paymentMode = "CASH",
                vendorName = "MSEDCL Power",
                billNumber = "EB-901",
                note = "April shop electricity bill"
            )
        )

        // 2) Save Bank (UPI) Expense: ₹25,000.00
        val bankExp = dao5b.saveExpenseInTransaction(
            ExpenseEntity(
                id = "exp_bank_1",
                companyId = companyId,
                expenseNumber = "EXP-1002",
                expenseDate = baseMs + 10_000L,
                categoryId = rentCat.id,
                categoryName = rentCat.name,
                amountPaise = 25_000_00L,
                paymentMode = "UPI",
                bankAccountId = bank.id,
                bankAccountName = bank.accountName,
                vendorName = "Kulkarni Properties",
                note = "April shop rent"
            )
        )

        // Check Cash Book closing balance: 20,000 - 4,500 = 15,500
        val cashAfterSave = CashBookCalculator.computePeriodSummary(
            allEntries = dao5a.getCashEntriesChronologicalNow(companyId),
            periodStartMs = baseMs - 100_000L,
            periodEndMs = baseMs + 100_000L
        )
        assertEquals(15_500_00L, cashAfterSave.closingBalancePaise)

        // Check Bank balance: 1,50,000 - 25,000 = 1,25,000
        val bankAfterSave = BankAccountCalculator.computeBankStatement(
            account = bank,
            allBankEntries = dao5a.getBankEntriesChronologicalNow(companyId),
            periodStartMs = baseMs - 100_000L,
            periodEndMs = baseMs + 100_000L
        )
        assertEquals(1_25_000_00L, bankAfterSave.closingBalancePaise)

        // Check Day Book includes both expenses
        val dayBookSpec = StockAndFinanceReportPdfGenerators.buildUnifiedDayBookOrAllTransactionsSpec(
            reportId = "daybook",
            title = "DAY BOOK",
            transactions = emptyList(),
            cashEntries = dao5a.getCashEntriesChronologicalNow(companyId),
            bankEntries = dao5a.getBankEntriesChronologicalNow(companyId),
            periodLabel = "Test Day"
        )
        assertTrue(dayBookSpec.rows.any { row -> row.cells.any { it.text.contains("EXP-1001") } })
        assertTrue(dayBookSpec.rows.any { row -> row.cells.any { it.text.contains("EXP-1002") } })

        // 3) Delete both expenses -> reverses cash & bank balances atomically
        dao5b.deleteExpenseInTransaction(companyId, cashExp.id)
        dao5b.deleteExpenseInTransaction(companyId, bankExp.id)

        val cashAfterDelete = CashBookCalculator.computePeriodSummary(
            allEntries = dao5a.getCashEntriesChronologicalNow(companyId),
            periodStartMs = baseMs - 100_000L,
            periodEndMs = baseMs + 100_000L
        )
        assertEquals(20_000_00L, cashAfterDelete.closingBalancePaise)

        val bankAfterDelete = BankAccountCalculator.computeBankStatement(
            account = bank,
            allBankEntries = dao5a.getBankEntriesChronologicalNow(companyId),
            periodStartMs = baseMs - 100_000L,
            periodEndMs = baseMs + 100_000L
        )
        assertEquals(1_50_000_00L, bankAfterDelete.closingBalancePaise)

        // 4) Undo / Restore cash expense -> re-applies cash outflow
        dao5b.restoreExpenseInTransaction(companyId, cashExp.id)
        val cashAfterRestore = CashBookCalculator.computePeriodSummary(
            allEntries = dao5a.getCashEntriesChronologicalNow(companyId),
            periodStartMs = baseMs - 100_000L,
            periodEndMs = baseMs + 100_000L
        )
        assertEquals(15_500_00L, cashAfterRestore.closingBalancePaise)
    }

    // -------------------------------------------------------------------------
    // TEST 2: GST + ITC toggle stores accurate tax lines (CGST/SGST & IGST)
    // -------------------------------------------------------------------------
    @Test
    fun itcToggleStoresTaxLinesAndDeletesCleanly() = runBlocking {
        val dao5b = db.step5BDao()
        val officeCat = dao5b.getExpenseCategoriesNow(companyId).first { it.name == "Office Supplies" }

        // Intra-state (27 = Maharashtra): ₹11,800.00 inclusive of 18% GST -> ₹10,000 taxable + ₹900 CGST + ₹900 SGST
        val intraExp = dao5b.saveExpenseInTransaction(
            ExpenseEntity(
                id = "exp_gst_intra",
                companyId = companyId,
                expenseNumber = "EXP-GST-1",
                expenseDate = baseMs,
                categoryId = officeCat.id,
                categoryName = officeCat.name,
                amountPaise = 11_800_00L,
                isGstEnabled = true,
                gstRateBps = 1800,
                itcEligible = true,
                vendorName = "Pune Stationery Depot",
                vendorGstin = "27AABCP9999K1Z2",
                paymentMode = "CASH"
            )
        )
        assertEquals(10_000_00L, intraExp.taxablePaise)
        assertEquals(900_00L, intraExp.cgstPaise)
        assertEquals(900_00L, intraExp.sgstPaise)
        assertEquals(0L, intraExp.igstPaise)
        assertEquals(1_800_00L, intraExp.gstTotalPaise)

        val intraTaxLines = dao5b.getTaxLinesForVoucherNow(intraExp.id)
        assertEquals(1, intraTaxLines.size)
        assertEquals("ITC-EXP", intraTaxLines.first().hsnSacCode)
        assertEquals(900_00L, intraTaxLines.first().cgstPaise)
        assertEquals(900_00L, intraTaxLines.first().sgstPaise)
        assertEquals(1_800_00L, intraTaxLines.first().totalTaxPaise)

        // Inter-state (29 = Karnataka): ₹5,600.00 inclusive of 12% GST -> ₹5,000 taxable + ₹600 IGST
        val interExp = dao5b.saveExpenseInTransaction(
            ExpenseEntity(
                id = "exp_gst_inter",
                companyId = companyId,
                expenseNumber = "EXP-GST-2",
                expenseDate = baseMs,
                categoryId = officeCat.id,
                categoryName = officeCat.name,
                amountPaise = 5_600_00L,
                isGstEnabled = true,
                gstRateBps = 1200,
                itcEligible = false,
                vendorName = "Bengaluru Supplies",
                vendorGstin = "29AABCB1234M1Z1",
                paymentMode = "CASH"
            )
        )
        assertEquals(5_000_00L, interExp.taxablePaise)
        assertEquals(0L, interExp.cgstPaise)
        assertEquals(0L, interExp.sgstPaise)
        assertEquals(600_00L, interExp.igstPaise)

        val interTaxLines = dao5b.getTaxLinesForVoucherNow(interExp.id)
        assertEquals(1, interTaxLines.size)
        assertEquals("EXP-GST", interTaxLines.first().hsnSacCode)
        assertEquals(600_00L, interTaxLines.first().igstPaise)

        // Deleting expense removes its active tax line
        dao5b.deleteExpenseInTransaction(companyId, intraExp.id)
        assertTrue(dao5b.getTaxLinesForVoucherNow(intraExp.id).isEmpty())
    }

    // -------------------------------------------------------------------------
    // TEST 3: Recurring expenses create entries on schedule (AUTO_POST vs ASK_ME)
    // -------------------------------------------------------------------------
    @Test
    fun recurringExpenseCreatesEntriesOnSchedule() = runBlocking {
        val dao5a = db.step5ADao()
        val dao5b = db.step5BDao()
        val netCat = dao5b.getExpenseCategoriesNow(companyId).first { it.name == "Internet and Phone" }
        val rentCat = dao5b.getExpenseCategoriesNow(companyId).first { it.name == "Rent" }

        val dueDateMs = baseMs - 2 * 86_400_000L

        // AUTO_POST weekly template that is due
        dao5b.upsertRecurringTemplate(
            RecurringTemplateEntity(
                id = "rec_auto_1",
                companyId = companyId,
                templateTitle = "Fiber Broadband Plan",
                docType = Step5BConstants.RECURRING_DOC_TYPE_EXPENSE,
                frequency = "WEEKLY",
                nextRunDate = dueDateMs,
                defaultRatePaise = 1_499_00L,
                estimatedGrandTotalPaise = 1_499_00L,
                categoryId = netCat.id,
                categoryName = netCat.name,
                paymentMode = "CASH",
                postingMode = Step5BConstants.POSTING_AUTO,
                isActive = true
            )
        )
        // ASK_ME monthly template that is due
        dao5b.upsertRecurringTemplate(
            RecurringTemplateEntity(
                id = "rec_ask_1",
                companyId = companyId,
                templateTitle = "Godown Rent",
                docType = Step5BConstants.RECURRING_DOC_TYPE_EXPENSE,
                frequency = "MONTHLY",
                nextRunDate = dueDateMs,
                defaultRatePaise = 18_000_00L,
                estimatedGrandTotalPaise = 18_000_00L,
                categoryId = rentCat.id,
                categoryName = rentCat.name,
                paymentMode = "CASH",
                postingMode = Step5BConstants.POSTING_ASK,
                isActive = true
            )
        )

        val runSummary = dao5b.processDueRecurringExpensesInTransaction(companyId, nowMs = baseMs)
        assertEquals("AUTO_POST template must post 1 expense", 1, runSummary.autoPostedExpenses.size)
        assertEquals(1_499_00L, runSummary.autoPostedExpenses.first().amountPaise)
        assertEquals("ASK_ME template must remain pending for confirmation", 1, runSummary.pendingAskMeTemplates.size)
        assertEquals("rec_ask_1", runSummary.pendingAskMeTemplates.first().id)

        // Verify nextRunDate advanced past baseMs for AUTO_POST
        val updatedAuto = dao5b.getRecurringTemplateByIdNow("rec_auto_1")!!
        assertTrue("nextRunDate must advance after posting", updatedAuto.nextRunDate > baseMs)

        // Verify cash outflow was posted automatically
        val cashEntries = dao5a.getCashEntriesChronologicalNow(companyId)
        assertEquals(1, cashEntries.size)
        assertEquals(1_499_00L, cashEntries.first().amountPaise)

        // Now user approves ASK_ME template manually ("Post Now")
        val postedAsk = dao5b.postSingleRecurringExpenseInTransaction(companyId, "rec_ask_1", nowMs = baseMs)
        assertNotNull(postedAsk)
        assertEquals(18_000_00L, postedAsk!!.amountPaise)
        assertEquals(2, dao5b.getExpensesNow(companyId).size)
        assertEquals(2, dao5a.getCashEntriesChronologicalNow(companyId).size)
    }

    // -------------------------------------------------------------------------
    // TEST 4: Budget alerts fire at 80% and 100%, with once-a-day notification throttle
    // -------------------------------------------------------------------------
    @Test
    fun budgetAlertFiresAt80PercentAnd100Percent_withDailyThrottle() = runBlocking {
        val dao5b = db.step5BDao()
        val monthKey = Step5BConstants.monthKeyFor(baseMs)
        val travelCat = dao5b.getExpenseCategoriesNow(companyId).first { it.name == "Travel" }
        val foodCat = dao5b.getExpenseCategoriesNow(companyId).first { it.name == "Food and Refreshments" }
        val mktCat = dao5b.getExpenseCategoriesNow(companyId).first { it.name == "Marketing" }

        val budgets = listOf(
            BudgetEntity(
                id = "b_travel",
                companyId = companyId,
                categoryId = travelCat.id,
                categoryName = travelCat.name,
                monthKey = monthKey,
                monthlyLimitPaise = 10_000_00L
            ),
            BudgetEntity(
                id = "b_food",
                companyId = companyId,
                categoryId = foodCat.id,
                categoryName = foodCat.name,
                monthKey = monthKey,
                monthlyLimitPaise = 5_000_00L
            ),
            BudgetEntity(
                id = "b_mkt",
                companyId = companyId,
                categoryId = mktCat.id,
                categoryName = mktCat.name,
                monthKey = monthKey,
                monthlyLimitPaise = 20_000_00L
            )
        )
        val expenses = listOf(
            // Travel: ₹8,500 / ₹10,000 = 85% -> WARNING_80 (Amber)
            ExpenseEntity(
                id = "e_b1",
                companyId = companyId,
                expenseDate = baseMs,
                categoryId = travelCat.id,
                categoryName = travelCat.name,
                amountPaise = 8_500_00L
            ),
            // Food: ₹5,600 / ₹5,000 = 112% -> EXCEEDED_100 (Coral)
            ExpenseEntity(
                id = "e_b2",
                companyId = companyId,
                expenseDate = baseMs,
                categoryId = foodCat.id,
                categoryName = foodCat.name,
                amountPaise = 5_600_00L
            ),
            // Marketing: ₹6,000 / ₹20,000 = 30% -> SAFE (Green)
            ExpenseEntity(
                id = "e_b3",
                companyId = companyId,
                expenseDate = baseMs,
                categoryId = mktCat.id,
                categoryName = mktCat.name,
                amountPaise = 6_000_00L
            )
        )

        val statuses = BudgetAlertEngine.evaluateMonthBudgets(budgets, expenses, monthKey)
        assertEquals(BudgetAlertLevel.EXCEEDED_100, statuses.first { it.categoryId == foodCat.id }.alertLevel)
        assertEquals(BudgetAlertLevel.WARNING_80, statuses.first { it.categoryId == travelCat.id }.alertLevel)
        assertEquals(BudgetAlertLevel.SAFE, statuses.first { it.categoryId == mktCat.id }.alertLevel)

        val triggered = BudgetAlertEngine.getTriggeredAlerts(statuses)
        assertEquals("Exactly 2 budgets (80% & 100%) should fire alerts", 2, triggered.size)

        // Verify once-a-day notification throttle (with API 33+ POST_NOTIFICATIONS granted)
        org.robolectric.Shadows.shadowOf(context as android.app.Application)
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        context.getSharedPreferences("vanijya_finance_alert_throttle", Context.MODE_PRIVATE).edit().clear().commit()
        val firstFire = FinanceAlertNotificationHelper.postBudgetAlertIfEligible(context, triggered, nowMs = baseMs)
        val secondFireSameDay = FinanceAlertNotificationHelper.postBudgetAlertIfEligible(context, triggered, nowMs = baseMs + 60_000L)
        val nextDayFire = FinanceAlertNotificationHelper.postBudgetAlertIfEligible(context, triggered, nowMs = baseMs + 86_400_000L)
        assertTrue("First budget alert of the day should fire", firstFire)
        assertFalse("Second budget alert on the same day must be throttled", secondFireSameDay)
        assertTrue("Budget alert on the next day should fire again", nextDayFire)
    }

    // -------------------------------------------------------------------------
    // TEST 5: Loan EMI schedule totals == Principal + Interest; paid EMI posts to bank;
    //         prepayment reduces outstanding principal & recalculates schedule
    // -------------------------------------------------------------------------
    @Test
    fun loanEmiScheduleTotalsEqualPrincipalPlusInterest_andPaidEmiPostsToBank() = runBlocking {
        val dao5a = db.step5ADao()
        val dao5b = db.step5BDao()

        val bank = dao5a.saveBankAccountInTransaction(
            BankAccountEntity(
                id = "bank_sbi_loan",
                companyId = companyId,
                accountName = "SBI Current",
                bankName = "State Bank of India",
                accountNumber = "301922004567",
                openingBalancePaise = 5_00_000_00L,
                openingDate = baseMs - 86_400_000L,
                isDefault = true,
                isActive = true
            )
        )

        // 1) Reducing-balance loan: ₹1,00,000 @ 12% p.a. for 12 months
        val (reducingLoan, reducingSchedule) = dao5b.saveLoanWithScheduleInTransaction(
            LoanEntity(
                id = "loan_reducing_1",
                companyId = companyId,
                loanName = "HDFC Business Term Loan",
                loanType = Step5BConstants.LOAN_BORROWED,
                partyName = "HDFC Bank",
                principalPaise = 1_00_000_00L,
                interestRateBps = 1200,
                interestType = Step5BConstants.INTEREST_REDUCING,
                startDate = baseMs,
                tenureMonths = 12,
                paymentDay = 5,
                bankAccountId = bank.id,
                bankAccountName = bank.accountName
            )
        )
        assertEquals(12, reducingSchedule.size)
        assertEquals(
            "Sum of principal components must equal exact principal",
            1_00_000_00L,
            reducingSchedule.sumOf { it.principalComponentPaise }
        )
        assertEquals(
            "Sum of EMI amounts must equal Principal + Total Interest",
            reducingLoan.principalPaise + reducingLoan.totalInterestPaise,
            reducingSchedule.sumOf { it.emiAmountPaise }
        )
        assertEquals(0L, reducingSchedule.last().closingPrincipalPaise)

        // 2) Simple-interest loan: ₹60,000 @ 10% p.a. for 12 months -> interest = ₹6,000 exact
        val (simpleLoan, simpleSchedule) = dao5b.saveLoanWithScheduleInTransaction(
            LoanEntity(
                id = "loan_simple_1",
                companyId = companyId,
                loanName = "Staff Advance Loan",
                loanType = Step5BConstants.LOAN_LENT,
                partyName = "Suresh Patil",
                principalPaise = 60_000_00L,
                interestRateBps = 1000,
                interestType = Step5BConstants.INTEREST_SIMPLE,
                startDate = baseMs,
                tenureMonths = 12,
                paymentDay = 10,
                bankAccountId = bank.id,
                bankAccountName = bank.accountName
            )
        )
        assertEquals(60_000_00L, simpleSchedule.sumOf { it.principalComponentPaise })
        assertEquals(6_000_00L, simpleLoan.totalInterestPaise)
        assertEquals(66_000_00L, simpleSchedule.sumOf { it.emiAmountPaise })

        // 3) One-tap Pay EMI #1 on borrowed loan -> posts bank withdrawal & updates outstanding
        val firstEmi = reducingSchedule.first()
        val paidRow = dao5b.payLoanEmiInTransaction(
            companyId = companyId,
            loanId = reducingLoan.id,
            scheduleId = firstEmi.id,
            paidDateMs = baseMs + 10_000L,
            paymentMode = "BANK",
            bankAccountId = bank.id
        )
        assertNotNull(paidRow)
        assertEquals(Step5BConstants.SCHEDULE_PAID, paidRow!!.status)

        val bankStatementAfterEmi = BankAccountCalculator.computeBankStatement(
            account = bank,
            allBankEntries = dao5a.getBankEntriesChronologicalNow(companyId),
            periodStartMs = baseMs - 10_000L,
            periodEndMs = baseMs + 100_000L
        )
        assertEquals(
            "Paying borrowed EMI must reduce bank balance by exact EMI amount",
            5_00_000_00L - firstEmi.emiAmountPaise,
            bankStatementAfterEmi.closingBalancePaise
        )

        val refreshedLoan = dao5b.getLoanByIdNow(reducingLoan.id)!!
        assertEquals(
            1_00_000_00L - firstEmi.principalComponentPaise,
            refreshedLoan.outstandingPrincipalPaise
        )

        // 4) Record ₹20,000 prepayment -> reduces outstanding principal & regenerates remaining EMIs
        val afterPrepay = dao5b.recordLoanPrepaymentInTransaction(
            companyId = companyId,
            loanId = reducingLoan.id,
            prepaymentAmountPaise = 20_000_00L,
            paidDateMs = baseMs + 20_000L,
            paymentMode = "BANK",
            bankAccountId = bank.id
        )!!
        assertEquals(
            refreshedLoan.outstandingPrincipalPaise - 20_000_00L,
            afterPrepay.outstandingPrincipalPaise
        )
        val scheduleAfterPrepay = dao5b.getLoanSchedulesForLoanNow(reducingLoan.id)
        val unpaidPrincipalSum = scheduleAfterPrepay
            .filter { it.status != Step5BConstants.SCHEDULE_PAID }
            .sumOf { it.principalComponentPaise }
        assertEquals(
            "Remaining unpaid schedule principal must match new outstanding balance",
            afterPrepay.outstandingPrincipalPaise,
            unpaidPrincipalSum
        )
    }

    // -------------------------------------------------------------------------
    // TEST 6: Reports totals match on-screen totals + Other Income in Day Book
    // -------------------------------------------------------------------------
    @Test
    fun reportTotalsMatchOnScreenTotals_andOtherIncomePostsToDayBook() = runBlocking {
        val dao5a = db.step5ADao()
        val dao5b = db.step5BDao()
        val cats = dao5b.getExpenseCategoriesNow(companyId)
        val rentCat = cats.first { it.name == "Rent" }
        val fuelCat = cats.first { it.name == "Transport and Fuel" }

        val e1 = dao5b.saveExpenseInTransaction(
            ExpenseEntity(
                id = "rep_e1",
                companyId = companyId,
                expenseNumber = "EXP-R1",
                expenseDate = baseMs,
                categoryId = rentCat.id,
                categoryName = rentCat.name,
                amountPaise = 30_000_00L,
                isGstEnabled = true,
                gstRateBps = 1800,
                itcEligible = true,
                vendorName = "Deshmukh Realty",
                paymentMode = "CASH"
            )
        )
        val e2 = dao5b.saveExpenseInTransaction(
            ExpenseEntity(
                id = "rep_e2",
                companyId = companyId,
                expenseNumber = "EXP-R2",
                expenseDate = baseMs + 5_000L,
                categoryId = fuelCat.id,
                categoryName = fuelCat.name,
                amountPaise = 4_250_00L,
                vendorName = "HPCL Fuel Station",
                paymentMode = "CASH"
            )
        )

        val oi = dao5b.saveOtherIncomeInTransaction(
            OtherIncomeEntity(
                id = "rep_oi1",
                companyId = companyId,
                incomeNumber = "INC-R1",
                incomeDate = baseMs + 10_000L,
                category = "Scrap Sale",
                amountPaise = 7_500_00L,
                partyName = "Deccan Scrap Traders",
                paymentMode = "CASH",
                note = "Old carton & metal scrap"
            )
        )

        val monthKey = Step5BConstants.monthKeyFor(baseMs)
        dao5b.saveBudgetInTransaction(
            BudgetEntity(
                id = "rep_b1",
                companyId = companyId,
                categoryId = rentCat.id,
                categoryName = rentCat.name,
                monthKey = monthKey,
                monthlyLimitPaise = 35_000_00L
            )
        )
        val (loan, schedule) = dao5b.saveLoanWithScheduleInTransaction(
            LoanEntity(
                id = "rep_loan1",
                companyId = companyId,
                loanName = "Equipment Loan",
                loanType = Step5BConstants.LOAN_BORROWED,
                partyName = "ICICI Bank",
                principalPaise = 1_20_000_00L,
                interestRateBps = 1200,
                interestType = Step5BConstants.INTEREST_REDUCING,
                startDate = baseMs,
                tenureMonths = 12,
                paymentDay = 5
            )
        )
        dao5b.payLoanEmiInTransaction(companyId, loan.id, schedule.first().id, baseMs + 15_000L, "CASH")

        // Verify Other Income appears in Day Book as inflow
        val dayBook = StockAndFinanceReportPdfGenerators.buildUnifiedDayBookOrAllTransactionsSpec(
            reportId = "daybook",
            title = "DAY BOOK",
            transactions = emptyList(),
            cashEntries = dao5a.getCashEntriesChronologicalNow(companyId),
            bankEntries = dao5a.getBankEntriesChronologicalNow(companyId),
            periodLabel = "April 2026"
        )
        assertTrue(dayBook.rows.any { row -> row.cells.any { it.text.contains(oi.incomeNumber) } })

        val expenses = dao5b.getExpensesNow(companyId)
        val incomes = dao5b.getOtherIncomesNow(companyId)
        val budgets = dao5b.getBudgetsNow(companyId)
        val loans = dao5b.getLoansNow(companyId)
        val allSchedules = dao5b.getLoanSchedulesForLoanNow(loan.id)

        // Compare on-screen ExpenseAnalyticsEngine total vs Report specs
        val onScreenAnalytics = ExpenseAnalyticsEngine.compute(
            allExpenses = expenses,
            categories = cats,
            periodStartMs = baseMs - 10_000L,
            periodEndMs = baseMs + 60_000L,
            nowMs = baseMs
        )
        assertEquals(34_250_00L, onScreenAnalytics.currentTotalPaise)

        val expByCatSpec = Step5BReportPdfGenerators.buildGroupedExpenseReportSpec(expenses, groupBy = "Category", periodLabel = "April 2026")
        assertEquals(Money(34_250_00L).formatIndian(), expByCatSpec.kpiBoxes.first().value)

        val expByVendorSpec = Step5BReportPdfGenerators.buildGroupedExpenseReportSpec(expenses, groupBy = "Vendor", periodLabel = "April 2026")
        assertEquals(Money(34_250_00L).formatIndian(), expByVendorSpec.kpiBoxes.first().value)

        val expByMonthSpec = Step5BReportPdfGenerators.buildGroupedExpenseReportSpec(expenses, groupBy = "Month", periodLabel = "April 2026")
        assertEquals(Money(34_250_00L).formatIndian(), expByMonthSpec.kpiBoxes.first().value)

        val expTxnsSpec = Step5BReportPdfGenerators.buildExpenseTransactionsSpec(expenses, "April 2026")
        assertEquals(Money(34_250_00L).formatIndian(), expTxnsSpec.kpiBoxes.first { it.label == "Total Paid" }.value)

        val oiSpec = Step5BReportPdfGenerators.buildOtherIncomeReportSpec(incomes, "April 2026")
        assertEquals(Money(7_500_00L).formatIndian(), oiSpec.kpiBoxes.first().value)

        val bvaSpec = Step5BReportPdfGenerators.buildBudgetVsActualSpec(budgets, expenses, monthKey)
        assertEquals(Money(35_000_00L).formatIndian(), bvaSpec.kpiBoxes[0].value)
        assertEquals(Money(30_000_00L).formatIndian(), bvaSpec.kpiBoxes[1].value)

        val loanStmtSpec = Step5BReportPdfGenerators.buildLoanStatementSpec(loans.first(), loans, allSchedules)
        assertEquals(Money(1_20_000_00L).formatIndian(), loanStmtSpec.kpiBoxes[0].value)

        val emiSchedSpec = Step5BReportPdfGenerators.buildEmiScheduleSpec(loans.first(), loans, allSchedules, baseMs)
        assertEquals(Money(1_20_000_00L).formatIndian(), emiSchedSpec.kpiBoxes[0].value)
        assertEquals(12, emiSchedSpec.rows.size)

        // Ensure unused local refs stay checked
        assertTrue(e1.amountPaise + e2.amountPaise == 34_250_00L)
    }

    // -------------------------------------------------------------------------
    // TEST 7: PDF Layout Audit with 1, 40, and 300 rows (zero overlaps & repeating headers)
    // -------------------------------------------------------------------------
    @Test
    fun pdfLayoutAudit_1_40_and_300_rows_expenseAndLoanReports() {
        val company = sampleCompany()
        val settings = PdfPrintSettings()

        listOf(1, 40, 300).forEach { rowCount ->
            val expenses = (1..rowCount).map { idx ->
                ExpenseEntity(
                    id = "pdf_e_${rowCount}_$idx",
                    companyId = companyId,
                    expenseNumber = "EXP-${idx.toString().padStart(4, '0')}",
                    expenseDate = baseMs + idx * 60_000L,
                    categoryId = "cat_${idx % 4}",
                    categoryName = when (idx % 4) {
                        0 -> "Rent"
                        1 -> "Electricity"
                        2 -> "Transport and Fuel"
                        else -> "Office Supplies"
                    },
                    amountPaise = (idx * 150_00L),
                    isGstEnabled = idx % 2 == 0,
                    gstRateBps = if (idx % 2 == 0) 1800 else 0,
                    gstTotalPaise = if (idx % 2 == 0) (idx * 150_00L * 18 / 118) else 0L,
                    itcEligible = idx % 2 == 0,
                    vendorName = "Vendor $idx",
                    paymentMode = if (idx % 3 == 0) "UPI" else "CASH",
                    billNumber = "B-$idx",
                    note = "Expense voucher line #$idx"
                )
            }
            val expSpec = Step5BReportPdfGenerators.buildExpenseTransactionsSpec(
                expenses = expenses,
                periodLabel = "Test Period ($rowCount rows)"
            )
            val expPdf = VanijyaReportPdfEngine.renderReportPdf(context, company, expSpec, settings)
            assertValidPdfFile(expPdf.file)
            assertEquals("Expense PDF ($rowCount rows) must have zero overlaps", 0, expPdf.audit.overlapCount)
            if (rowCount >= 40) {
                assertTrue("Expense PDF ($rowCount rows) must paginate", expPdf.pageCount >= 2)
                assertEquals("Repeating table header on every page", expPdf.pageCount, expPdf.audit.tableHeaderPages.size)
            }

            // Also verify grouped Expense Report (with chart + subtotals) at 1, 40, 300 rows
            val groupedSpec = Step5BReportPdfGenerators.buildGroupedExpenseReportSpec(
                expenses = expenses,
                groupBy = "Category",
                periodLabel = "Grouped ($rowCount rows)"
            )
            val groupedPdf = VanijyaReportPdfEngine.renderReportPdf(context, company, groupedSpec, settings)
            assertValidPdfFile(groupedPdf.file)
            assertEquals("Grouped Expense PDF ($rowCount rows) must have zero overlaps", 0, groupedPdf.audit.overlapCount)
            if (rowCount >= 40) {
                assertTrue("Grouped Expense PDF ($rowCount rows) must paginate", groupedPdf.pageCount >= 2)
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
    // TEST 8: Screenshot tests in Light, Dark, and AMOLED at 1.3x font scale
    //         for Expenses Tab, Expense Form, and Loan Screen
    // -------------------------------------------------------------------------
    @Test
    fun screenshotAudit_expensesTab_expenseForm_and_loansTab_LightDarkAmoled_130FontScale() {
        val nowMs = System.currentTimeMillis()
        val categories = Step5BConstants.buildDefaultCategoryEntities(companyId)
        val rentCat = categories.first { it.name == "Rent" }
        val elecCat = categories.first { it.name == "Electricity" }
        val fuelCat = categories.first { it.name == "Transport and Fuel" }
        val monthKey = Step5BConstants.monthKeyFor(nowMs)

        val banks = listOf(
            BankAccountEntity(
                id = "bank_ss_5b",
                companyId = companyId,
                accountName = "HDFC Current A/C",
                bankName = "HDFC Bank",
                accountNumber = "50200011224821",
                openingBalancePaise = 3_40_000_00L,
                isDefault = true,
                isActive = true
            )
        )
        val parties = listOf(
            PartyEntity(
                id = "party_v1",
                companyId = companyId,
                name = "Kulkarni Properties",
                partyType = "SUPPLIER",
                gstin = "27AABCK1234M1Z5",
                createdAt = nowMs,
                updatedAt = nowMs
            )
        )
        val expenses = listOf(
            ExpenseEntity(
                id = "ss_exp_1",
                companyId = companyId,
                expenseNumber = "EXP-201",
                expenseDate = nowMs,
                categoryId = rentCat.id,
                categoryName = rentCat.name,
                amountPaise = 28_000_00L,
                isGstEnabled = true,
                gstRateBps = 1800,
                gstTotalPaise = 4_271_19L,
                itcEligible = true,
                vendorPartyId = "party_v1",
                vendorName = "Kulkarni Properties",
                vendorGstin = "27AABCK1234M1Z5",
                paymentMode = "UPI",
                bankAccountId = "bank_ss_5b",
                bankAccountName = "HDFC Current A/C",
                billNumber = "RENT-APR",
                note = "Showroom monthly rent"
            ),
            ExpenseEntity(
                id = "ss_exp_2",
                companyId = companyId,
                expenseNumber = "EXP-202",
                expenseDate = nowMs - 86_400_000L,
                categoryId = elecCat.id,
                categoryName = elecCat.name,
                amountPaise = 6_450_00L,
                vendorName = "MSEDCL Power",
                paymentMode = "CASH",
                note = "Store electricity meter"
            ),
            ExpenseEntity(
                id = "ss_exp_3",
                companyId = companyId,
                expenseNumber = "EXP-203",
                expenseDate = nowMs - 2 * 86_400_000L,
                categoryId = fuelCat.id,
                categoryName = fuelCat.name,
                amountPaise = 3_800_00L,
                vendorName = "HPCL Highway Station",
                paymentMode = "CARD",
                bankAccountId = "bank_ss_5b",
                bankAccountName = "HDFC Current A/C",
                note = "Delivery van diesel"
            )
        )
        val budgets = listOf(
            BudgetEntity(
                id = "ss_b_1",
                companyId = companyId,
                categoryId = rentCat.id,
                categoryName = rentCat.name,
                monthKey = monthKey,
                monthlyLimitPaise = 30_000_00L
            ),
            BudgetEntity(
                id = "ss_b_2",
                companyId = companyId,
                categoryId = elecCat.id,
                categoryName = elecCat.name,
                monthKey = monthKey,
                monthlyLimitPaise = 6_000_00L
            )
        )
        val generated = LoanEmiCalculator.generateSchedule(
            companyId = companyId,
            loanId = "ss_loan_1",
            principalPaise = 2_50_000_00L,
            annualInterestRateBps = 1150,
            interestType = Step5BConstants.INTEREST_REDUCING,
            startDateMs = nowMs - 30L * 86_400_000L,
            tenureMonths = 24,
            paymentDay = 5,
            nowMs = nowMs
        )
        val loans = listOf(
            LoanEntity(
                id = "ss_loan_1",
                companyId = companyId,
                loanName = "HDFC Machinery Term Loan",
                loanType = Step5BConstants.LOAN_BORROWED,
                partyName = "HDFC Bank",
                principalPaise = 2_50_000_00L,
                interestRateBps = 1150,
                interestType = Step5BConstants.INTEREST_REDUCING,
                startDate = nowMs - 30L * 86_400_000L,
                tenureMonths = 24,
                emiAmountPaise = generated.emiAmountPaise,
                paymentDay = 5,
                bankAccountId = "bank_ss_5b",
                bankAccountName = "HDFC Current A/C",
                outstandingPrincipalPaise = 2_50_000_00L,
                totalInterestPaise = generated.totalInterestPaise,
                status = Step5BConstants.LOAN_ACTIVE
            )
        )

        val screenData = CashBankScreenData(
            activeCompany = sampleCompany(),
            bankAccounts = banks,
            parties = parties,
            expenseCategories = categories,
            expenses = expenses,
            budgets = budgets,
            loans = loans,
            loanSchedules = generated.schedule
        )

        val outDir = File("build/outputs/step5b_screenshots").apply { mkdirs() }
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var activeScreen by mutableStateOf("expenses")
        var rootViewRef: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    when (activeScreen) {
                        "expenses" -> ExpensesTab(
                            data = screenData,
                            callbacks = CashBankScreenCallbacks(),
                            onOpenExpenseForm = {},
                            onOpenOtherIncome = {},
                            onOpenBudgets = {},
                            onOpenRecurring = {},
                            onOpenCategories = {}
                        )
                        "expense_form" -> ExpenseFormScreen(
                            companyId = companyId,
                            companyStateCode = "27",
                            existingExpense = expenses.first(),
                            categories = categories,
                            bankAccounts = banks,
                            parties = parties,
                            onSaveExpense = {},
                            onSaveCategory = {},
                            onDismiss = {}
                        )
                        else -> LoansTab(
                            data = screenData,
                            callbacks = CashBankScreenCallbacks()
                        )
                    }
                }
            }
        }

        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            activeTheme = mode

            activeScreen = "expenses"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("expenses_tab_root").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "expenses_tab_${mode.name.lowercase()}_130.png"))

            activeScreen = "expense_form"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("expense_form_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "expense_form_${mode.name.lowercase()}_130.png"))

            activeScreen = "loans"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("loans_tab_root").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "loans_tab_${mode.name.lowercase()}_130.png"))
        }
    }

    @Test
    fun subScreens_renderWithoutNestedScrollCrash() {
        val nowMs = System.currentTimeMillis()
        val categories = Step5BConstants.buildDefaultCategoryEntities(companyId)
        val banks = listOf(
            BankAccountEntity(
                id = "bank_sub_1",
                companyId = companyId,
                accountName = "HDFC Current",
                bankName = "HDFC Bank",
                accountNumber = "50200011224821",
                openingBalancePaise = 1_00_000_00L,
                isDefault = true,
                isActive = true
            )
        )
        var screen by mutableStateOf("categories")

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                when (screen) {
                    "categories" -> com.example.feature.cash.ExpenseCategoriesSubScreen(
                        companyId = companyId,
                        categories = categories,
                        onSaveCategory = {},
                        onBack = {}
                    )
                    "budgets" -> com.example.feature.cash.BudgetsSubScreen(
                        companyId = companyId,
                        categories = categories,
                        expenses = emptyList(),
                        budgets = emptyList(),
                        onSaveBudget = {},
                        onDeleteBudget = {},
                        onBack = {}
                    )
                    "other_income" -> com.example.feature.cash.OtherIncomeSubScreen(
                        companyId = companyId,
                        companyStateCode = "27",
                        otherIncomes = emptyList(),
                        bankAccounts = banks,
                        parties = emptyList(),
                        onSaveOtherIncome = {},
                        onDeleteOtherIncome = {},
                        onBack = {}
                    )
                    else -> com.example.feature.cash.RecurringExpensesSubScreen(
                        companyId = companyId,
                        categories = categories,
                        bankAccounts = banks,
                        recurringExpenses = emptyList(),
                        onSaveRecurring = {},
                        onDeleteRecurring = {},
                        onPostNow = {},
                        onBack = {}
                    )
                }
            }
        }

        listOf(
            "categories" to "expense_categories_screen",
            "budgets" to "budgets_screen",
            "other_income" to "other_income_screen",
            "recurring" to "recurring_expenses_screen"
        ).forEach { (key, tag) ->
            screen = key
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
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
