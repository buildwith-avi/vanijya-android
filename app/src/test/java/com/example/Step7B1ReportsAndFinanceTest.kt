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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.AuditLogEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FinancialYearEntity
import com.example.core.database.ItemEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.ReportFavouriteEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.BusinessInsightsEngine
import com.example.core.model.DateRangeWindow
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step7B1Constants
import com.example.core.model.StockCostingMethod
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.feature.reports.ReportFilterOptions
import com.example.feature.reports.ReportPdfCatalogHelper
import com.example.feature.reports.ReportsFoundationScreen
import com.example.feature.reports.ReportsScreenCallbacks
import com.example.feature.reports.ReportsScreenData
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step7B1ReportsAndFinanceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_7b1_fin"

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

    private fun dateMs(year: Int, month1Based: Int, day: Int, hour: Int = 11): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = companyId,
        companyId = companyId,
        businessName = "Narmada Hardware & Electricals",
        legalName = "Narmada Hardware & Electricals LLP",
        ownerName = "Vikram Mehta",
        gstin = "27AABCN1234F1Z5",
        pan = "AABCN1234F",
        stateCode = "27",
        stateName = "Maharashtra",
        address = "18 Industrial Estate, Nashik 422007",
        phone = "+91 98220 11223",
        email = "finance@narmadahardware.in",
        gstMode = "REGULAR_GST",
        createdAt = dateMs(2026, 4, 1),
        updatedAt = dateMs(2026, 4, 1)
    )

    private fun balancedOpeningBalances(fyCode: String, fyStartMs: Long): List<OpeningBalanceEntity> = listOf(
        // Assets: Cash ₹50,000 + Bank ₹2,00,000 + Stock ₹1,50,000 + Fixed Assets ₹1,00,000 (10% depr) = ₹5,00,000
        OpeningBalanceEntity("ob_cash", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_CASH, "", "Cash in Hand", 5_000_000L, Step7B1Constants.SIDE_ASSET),
        OpeningBalanceEntity("ob_bank", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_BANK, "bank_1", "HDFC Current", 20_000_000L, Step7B1Constants.SIDE_ASSET),
        OpeningBalanceEntity("ob_stock", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_STOCK, "", "Opening Stock", 15_000_000L, Step7B1Constants.SIDE_ASSET),
        OpeningBalanceEntity("ob_fixed", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_FIXED_ASSET, "", "Shop Furniture & Fixtures", 10_000_000L, Step7B1Constants.SIDE_ASSET, depreciationRateBps = 1000),
        // Liabilities + Capital: Loan Taken ₹1,00,000 + Owner's Opening Capital ₹4,00,000 = ₹5,00,000
        OpeningBalanceEntity("ob_loan", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_LOAN_TAKEN, "", "Term Loan", 10_000_000L, Step7B1Constants.SIDE_LIABILITY),
        OpeningBalanceEntity("ob_cap", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_CAPITAL, "", "Owner's Opening Capital", 40_000_000L, Step7B1Constants.SIDE_EQUITY)
    )

    // -------------------------------------------------------------------------
    // TEST 1: Opening Balances Wizard -> Balanced & Unbalanced Balance Sheet
    // -------------------------------------------------------------------------
    @Test
    fun openingBalances_andBalanceSheet_balancedAndUnbalancedDifference() {
        val fyCode = "FY 2026-27"
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(2026, 4)
        val openings = balancedOpeningBalances(fyCode, fyStartMs)

        // Opening Balance live check must balance exactly (0 difference)
        val check = FinancialStatementsEngine.computeOpeningBalanceDifference(openings)
        assertTrue("Balanced opening entries must have 0 difference", check.isBalanced)
        assertEquals(50_000_000L, check.totalAssetsPaise)
        assertEquals(50_000_000L, check.totalLiabilitiesAndCapitalPaise)
        assertEquals(0L, check.differencePaise)

        // Balance Sheet with zero transactions and depreciation OFF -> strictly balanced
        val balancedBs = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode,
            asOfDateMs = fyEndMs,
            fyStartMonth = 4,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            includeDepreciation = false,
            openingBalances = openings,
            capitalEntries = emptyList(),
            transactions = emptyList(),
            payments = emptyList(),
            expenses = emptyList(),
            otherIncomes = emptyList(),
            parties = emptyList(),
            items = emptyList(),
            costLayers = emptyList(),
            bankAccounts = emptyList(),
            cashEntries = emptyList(),
            bankEntries = emptyList(),
            loans = emptyList(),
            payrollLines = emptyList(),
            advanceLoans = emptyList(),
            accountMappings = Step7B1Constants.defaultAccountHeadMappings(companyId)
        )
        assertTrue("Balanced opening balances must produce balanced Balance Sheet", balancedBs.isBalanced)
        assertEquals(0L, balancedBs.differencePaise)
        assertEquals(50_000_000L, balancedBs.totalAssetsPaise)
        assertEquals(50_000_000L, balancedBs.totalLiabilitiesAndEquityPaise)

        // With Depreciation ON (10% of ₹1,00,000 = ₹10,000): Net Fixed Assets drops by ₹10,000 AND Net Profit drops by ₹10,000 -> STILL BALANCED!
        val deprBs = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode,
            asOfDateMs = fyEndMs,
            fyStartMonth = 4,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            includeDepreciation = true,
            openingBalances = openings,
            capitalEntries = emptyList(),
            transactions = emptyList(),
            payments = emptyList(),
            expenses = emptyList(),
            otherIncomes = emptyList(),
            parties = emptyList(),
            items = emptyList(),
            costLayers = emptyList(),
            bankAccounts = emptyList(),
            cashEntries = emptyList(),
            bankEntries = emptyList(),
            loans = emptyList(),
            payrollLines = emptyList(),
            advanceLoans = emptyList(),
            accountMappings = Step7B1Constants.defaultAccountHeadMappings(companyId)
        )
        assertTrue("Depreciation must reduce both Fixed Assets and Profit equally keeping BS balanced", deprBs.isBalanced)
        assertEquals(9_000_000L, deprBs.fixedAssetsNetPaise)
        assertEquals(-1_000_000L, deprBs.currentYearProfitPaise)

        // Unbalanced opening balances (Capital short by ₹25,000) -> explicit "Difference in opening balances" line MUST appear
        val unbalancedOpenings = openings.map {
            if (it.headType == Step7B1Constants.HEAD_CAPITAL) it.copy(amountPaise = 37_500_000L) else it
        }
        val unbalancedBs = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode,
            asOfDateMs = fyEndMs,
            fyStartMonth = 4,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            includeDepreciation = false,
            openingBalances = unbalancedOpenings,
            capitalEntries = emptyList(),
            transactions = emptyList(),
            payments = emptyList(),
            expenses = emptyList(),
            otherIncomes = emptyList(),
            parties = emptyList(),
            items = emptyList(),
            costLayers = emptyList(),
            bankAccounts = emptyList(),
            cashEntries = emptyList(),
            bankEntries = emptyList(),
            loans = emptyList(),
            payrollLines = emptyList(),
            advanceLoans = emptyList(),
            accountMappings = Step7B1Constants.defaultAccountHeadMappings(companyId)
        )
        assertFalse("Unbalanced openings must set isBalanced = false", unbalancedBs.isBalanced)
        assertEquals(2_500_000L, unbalancedBs.differencePaise)
        assertTrue(
            "Difference in opening balances row must be explicitly surfaced on Liabilities side",
            unbalancedBs.liabilityRows.any { it.label == "Difference in opening balances" && it.amountPaise == 2_500_000L }
        )
    }

    // -------------------------------------------------------------------------
    // TEST 2: Hand-Calculated Sample Month -> P&L Exact Paisa & Trial Balance Dr == Cr
    // -------------------------------------------------------------------------
    @Test
    fun handCalculatedSampleMonth_pnlExactPaisa_trialBalanceDrEqualsCr() {
        val fyCode = "FY 2026-27"
        val (fyStartMs, _) = FinancialYearRangeHelper.fyBoundsMs(2026, 4)
        val octStart = dateMs(2026, 10, 1, 0)
        val octEnd = dateMs(2026, 10, 31, 23)
        val octWindow = DateRangeWindow(octStart, octEnd, "October 2026", fyCode)
        val mappings = Step7B1Constants.defaultAccountHeadMappings(companyId)

        // Opening Balances: Cash ₹1,00,000 + Stock ₹50,000 + Fixed Asset ₹1,00,000 (10% = ₹10,000) = ₹2,50,000; Capital = ₹2,50,000
        val openings = listOf(
            OpeningBalanceEntity("ob_c", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_CASH, "", "Cash in Hand", 10_000_000L, Step7B1Constants.SIDE_ASSET),
            OpeningBalanceEntity("ob_s", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_STOCK, "", "Opening Stock", 5_000_000L, Step7B1Constants.SIDE_ASSET),
            OpeningBalanceEntity("ob_f", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_FIXED_ASSET, "", "Machinery", 10_000_000L, Step7B1Constants.SIDE_ASSET, depreciationRateBps = 1000),
            OpeningBalanceEntity("ob_k", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_CAPITAL, "", "Owner's Opening Capital", 25_000_000L, Step7B1Constants.SIDE_EQUITY)
        )

        // Closing Stock Item: 60 units @ ₹1,000 = ₹60,000 (6_000_000 paise)
        val items = listOf(
            ItemEntity(
                id = "it_1", companyId = companyId, name = "Copper Cable Coil",
                categoryName = "Electricals", primaryUnit = "COIL",
                salePricePaise = 200_000L, purchasePricePaise = 100_000L,
                openingStockQty = 50L, currentStockQty = 60L,
                createdAt = fyStartMs, updatedAt = fyStartMs
            )
        )

        // Transactions in October 2026 (all cash settled so double-entry is exact):
        // 1. Sales Taxable = ₹2,00,000 (20_000_000), GST = ₹36,000 (3_600_000), Total = ₹2,36,000 (Cash IN)
        // 2. Sale Return (Credit Note) Taxable = ₹20,000 (2_000_000), GST = ₹3,600 (360_000), Total = ₹23,600 (Cash OUT)
        //    -> Net Sales = ₹1,80,000 (18_000_000)
        // 3. Purchase Taxable = ₹1,00,000 (10_000_000), GST = ₹18,000 (1_800_000, ITC eligible), Total = ₹1,18,000 (Cash OUT)
        // 4. Purchase Return (Debit Note) Taxable = ₹10,000 (1_000_000), GST = ₹1,800 (180_000, ITC), Total = ₹11,800 (Cash IN)
        //    -> Net Purchases = ₹90,000 (9_000_000)
        // 5. Direct Expense (Freight & Logistics) = ₹5,000 (500_000) (Cash OUT)
        // 6. Indirect Expense (Shop & Office Rent) = ₹25,000 (2_500_000) (Cash OUT)
        // 7. Other Income (Scrap Sale) = ₹3,000 (300_000) (Cash IN)
        // 8. Depreciation (10% of ₹1,00,000) = ₹10,000 (1_000_000)
        //
        // Hand-Calculated P&L:
        //   COGS = Opening Stock (₹50,000) + Net Purchases (₹90,000) + Direct Exp (₹5,000) - Closing Stock (₹60,000) = ₹85,000 (8_500_000)
        //   Gross Profit = Net Sales (₹1,80,000) - COGS (₹85,000) = ₹95,000 (9_500_000)
        //   Gross Margin = 95,000 / 180,000 = 52.77% -> 5277 bps
        //   Net Profit = Gross Profit (₹95,000) + Other Income (₹3,000) - Rent (₹25,000) - Depr (₹10,000) = ₹63,000 (6_300_000)
        //   Net Margin = 63,000 / 180,000 = 35.00% -> 3500 bps
        val txns = listOf(
            TxnEntity(
                id = "t_sale", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-101", txnDate = dateMs(2026, 10, 5), partyId = "c1", partyName = "Kiran Builders",
                taxableSubtotalPaise = 20_000_000L, cgstTotalPaise = 1_800_000L, sgstTotalPaise = 1_800_000L,
                totalTaxPaise = 3_600_000L, grandTotalPaise = 23_600_000L, paidAmountPaise = 23_600_000L, status = "Paid"
            ),
            TxnEntity(
                id = "t_cn", companyId = companyId, docType = SalesDocTypes.CREDIT_NOTE,
                docNumber = "CN-01", txnDate = dateMs(2026, 10, 8), partyId = "c1", partyName = "Kiran Builders",
                taxableSubtotalPaise = 2_000_000L, cgstTotalPaise = 180_000L, sgstTotalPaise = 180_000L,
                totalTaxPaise = 360_000L, grandTotalPaise = 2_360_000L, paidAmountPaise = 2_360_000L, status = "Paid"
            ),
            TxnEntity(
                id = "t_pur", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
                docNumber = "PB-101", txnDate = dateMs(2026, 10, 3), partyId = "s1", partyName = "Polycab Wholesale",
                itcEligible = true, taxableSubtotalPaise = 10_000_000L, cgstTotalPaise = 900_000L, sgstTotalPaise = 900_000L,
                totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L, paidAmountPaise = 11_800_000L, status = "Paid"
            ),
            TxnEntity(
                id = "t_dn", companyId = companyId, docType = SalesDocTypes.DEBIT_NOTE,
                docNumber = "DN-01", txnDate = dateMs(2026, 10, 6), partyId = "s1", partyName = "Polycab Wholesale",
                itcEligible = true, taxableSubtotalPaise = 1_000_000L, cgstTotalPaise = 90_000L, sgstTotalPaise = 90_000L,
                totalTaxPaise = 180_000L, grandTotalPaise = 1_180_000L, paidAmountPaise = 1_180_000L, status = "Paid"
            )
        )
        val expenses = listOf(
            ExpenseEntity(id = "e_freight", companyId = companyId, expenseDate = dateMs(2026, 10, 4), categoryName = "Freight & Logistics", amountPaise = 500_000L, taxablePaise = 500_000L, paymentMode = "CASH"),
            ExpenseEntity(id = "e_rent", companyId = companyId, expenseDate = dateMs(2026, 10, 10), categoryName = "Shop & Office Rent", amountPaise = 2_500_000L, taxablePaise = 2_500_000L, paymentMode = "CASH")
        )
        val otherIncomes = listOf(
            OtherIncomeEntity(id = "oi_1", companyId = companyId, incomeDate = dateMs(2026, 10, 12), category = "Scrap Sale", amountPaise = 300_000L, taxablePaise = 300_000L, paymentMode = "CASH")
        )
        val cashEntries = listOf(
            CashEntryEntity("ce_1", companyId, "CE-1", dateMs(2026, 10, 5), "IN", "SALE", 23_600_000L),
            CashEntryEntity("ce_2", companyId, "CE-2", dateMs(2026, 10, 8), "OUT", "SALE", 2_360_000L),
            CashEntryEntity("ce_3", companyId, "CE-3", dateMs(2026, 10, 3), "OUT", "PURCHASE", 11_800_000L),
            CashEntryEntity("ce_4", companyId, "CE-4", dateMs(2026, 10, 6), "IN", "PURCHASE", 1_180_000L),
            CashEntryEntity("ce_5", companyId, "CE-5", dateMs(2026, 10, 4), "OUT", "EXPENSE", 500_000L),
            CashEntryEntity("ce_6", companyId, "CE-6", dateMs(2026, 10, 10), "OUT", "EXPENSE", 2_500_000L),
            CashEntryEntity("ce_7", companyId, "CE-7", dateMs(2026, 10, 12), "IN", "OTHER_INCOME", 300_000L)
        )

        val pnl = FinancialStatementsEngine.computeProfitAndLoss(
            window = octWindow,
            fyStartMonth = 4,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            includeDepreciation = true,
            compareWithPrevious = false,
            transactions = txns,
            expenses = expenses,
            otherIncomes = otherIncomes,
            items = items,
            costLayers = emptyList(),
            payrollLines = emptyList(),
            openingBalances = openings,
            accountMappings = mappings
        )

        assertEquals(18_000_000L, pnl.netSalesPaise)
        assertEquals(9_000_000L, pnl.netPurchasesPaise)
        assertEquals(500_000L, pnl.directExpensesPaise)
        assertEquals(5_000_000L, pnl.openingStockPaise)
        assertEquals(6_000_000L, pnl.closingStockPaise)
        assertEquals(8_500_000L, pnl.cogsPaise)
        assertEquals(9_500_000L, pnl.grossProfitPaise)
        assertEquals(5277L, pnl.grossMarginBps)
        assertEquals(2_500_000L, pnl.totalIndirectExpensesPaise)
        assertEquals(300_000L, pnl.otherIncomePaise)
        assertEquals(1_000_000L, pnl.depreciationPaise)
        assertEquals(6_300_000L, pnl.netProfitPaise)
        assertEquals(3500L, pnl.netMarginBps)

        // Verify Balance Sheet AND Trial Balance both balance to 0 paise!
        val bs = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode, asOfDateMs = octEnd, fyStartMonth = 4,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE, includeDepreciation = true,
            openingBalances = openings, capitalEntries = emptyList(), transactions = txns,
            payments = emptyList(), expenses = expenses, otherIncomes = otherIncomes,
            parties = emptyList(), items = items, costLayers = emptyList(),
            bankAccounts = emptyList(), cashEntries = cashEntries, bankEntries = emptyList(),
            loans = emptyList(), payrollLines = emptyList(), advanceLoans = emptyList(),
            accountMappings = mappings
        )
        assertTrue("Double-entry sample month Balance Sheet must balance exactly (diff=${bs.differencePaise})", bs.isBalanced)
        assertEquals(0L, bs.differencePaise)

        val tb = FinancialStatementsEngine.computeTrialBalance(
            window = octWindow, fyStartMonth = 4,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE, includeDepreciation = true,
            openingBalances = openings, capitalEntries = emptyList(), transactions = txns,
            payments = emptyList(), expenses = expenses, otherIncomes = otherIncomes,
            parties = emptyList(), items = items, costLayers = emptyList(),
            bankAccounts = emptyList(), cashEntries = cashEntries, bankEntries = emptyList(),
            loans = emptyList(), payrollLines = emptyList(), advanceLoans = emptyList(),
            accountMappings = mappings
        )
        assertTrue("Trial Balance must have Total Debits == Total Credits (diff=${tb.differencePaise})", tb.isBalanced)
        assertEquals(tb.totalDebitPaise, tb.totalCreditPaise)
        assertTrue(tb.totalDebitPaise > 0L)
    }

    // -------------------------------------------------------------------------
    // TEST 3: Stock Costing Switch (Weighted Average vs FIFO) Changes Stock & Profit
    // -------------------------------------------------------------------------
    @Test
    fun stockCostingMethodSwitch_changesClosingStockAndProfit() {
        val fyCode = "FY 2026-27"
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(2026, 4)
        val fyWindow = DateRangeWindow(fyStartMs, fyEndMs, fyCode, fyCode)

        // Item has 50 units on hand. Average cost = ₹100 (10_000p) -> Weighted Average Closing Stock = ₹5,000 (500_000p).
        // FIFO remaining layers: 20 units @ ₹120 + 30 units @ ₹150 = ₹2,400 + ₹4,500 = ₹6,900 (690_000p).
        val item = ItemEntity(
            id = "it_fifo", companyId = companyId, name = "LED Floodlight 50W",
            purchasePricePaise = 10_000L, salePricePaise = 20_000L,
            openingStockQty = 0L, currentStockQty = 50L,
            createdAt = fyStartMs, updatedAt = fyStartMs
        )
        val layers = listOf(
            StockCostLayerEntity("ly_1", companyId, "it_fifo", layerDate = dateMs(2026, 5, 1), originalQty = 20L, remainingQty = 20L, unitCostPaise = 12_000L),
            StockCostLayerEntity("ly_2", companyId, "it_fifo", layerDate = dateMs(2026, 6, 1), originalQty = 30L, remainingQty = 30L, unitCostPaise = 15_000L)
        )
        val saleTxn = TxnEntity(
            id = "t_s", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-1", txnDate = dateMs(2026, 7, 1), taxableSubtotalPaise = 2_000_000L, grandTotalPaise = 2_000_000L
        )
        val purTxn = TxnEntity(
            id = "t_p", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-1", txnDate = dateMs(2026, 5, 1), taxableSubtotalPaise = 1_000_000L, grandTotalPaise = 1_000_000L
        )

        val avgPnl = FinancialStatementsEngine.computeProfitAndLoss(
            window = fyWindow, costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            includeDepreciation = false, compareWithPrevious = false,
            transactions = listOf(saleTxn, purTxn), expenses = emptyList(), otherIncomes = emptyList(),
            items = listOf(item), costLayers = layers, payrollLines = emptyList(),
            openingBalances = emptyList(), accountMappings = emptyList()
        )
        val fifoPnl = FinancialStatementsEngine.computeProfitAndLoss(
            window = fyWindow, costingMethod = StockCostingMethod.FIFO,
            includeDepreciation = false, compareWithPrevious = false,
            transactions = listOf(saleTxn, purTxn), expenses = emptyList(), otherIncomes = emptyList(),
            items = listOf(item), costLayers = layers, payrollLines = emptyList(),
            openingBalances = emptyList(), accountMappings = emptyList()
        )

        assertEquals(500_000L, avgPnl.closingStockPaise)
        assertEquals(690_000L, fifoPnl.closingStockPaise)
        assertNotEquals(avgPnl.grossProfitPaise, fifoPnl.grossProfitPaise)
        assertEquals(190_000L, fifoPnl.grossProfitPaise - avgPnl.grossProfitPaise)
        assertEquals(190_000L, fifoPnl.netProfitPaise - avgPnl.netProfitPaise)
    }

    // -------------------------------------------------------------------------
    // TEST 4: Owner Drawings Reduce Capital on Balance Sheet, NEVER Reduce Profit on P&L
    // -------------------------------------------------------------------------
    @Test
    fun ownerDrawings_reduceCapital_neverProfit() {
        val fyCode = "FY 2026-27"
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(2026, 4)
        val fyWindow = DateRangeWindow(fyStartMs, fyEndMs, fyCode, fyCode)

        val openings = listOf(
            OpeningBalanceEntity("ob_c", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_CASH, "", "Cash in Hand", 10_000_000L, Step7B1Constants.SIDE_ASSET),
            OpeningBalanceEntity("ob_k", companyId, fyCode, fyStartMs, Step7B1Constants.HEAD_CAPITAL, "", "Owner's Opening Capital", 10_000_000L, Step7B1Constants.SIDE_EQUITY)
        )
        val saleTxn = TxnEntity(
            id = "t_s_draw", companyId = companyId, docType = SalesDocTypes.CASH_SALE,
            docNumber = "CS-01", txnDate = dateMs(2026, 6, 15), taxableSubtotalPaise = 5_000_000L, grandTotalPaise = 5_000_000L, status = "Paid"
        )
        val baseCash = listOf(
            CashEntryEntity("ce_sale", companyId, "CE-S", dateMs(2026, 6, 15), "IN", "SALE", 5_000_000L)
        )

        val capEntries = listOf(
            CapitalEntryEntity(
                id = "cap_draw_1", companyId = companyId, entryType = Step7B1Constants.DRAWINGS,
                entryDateMs = dateMs(2026, 6, 20), amountPaise = 2_500_000L,
                paymentMode = "CASH", category = "Personal Withdrawal", note = "Home expenses"
            ),
            CapitalEntryEntity(
                id = "cap_in_1", companyId = companyId, entryType = Step7B1Constants.CAPITAL_INTRODUCED,
                entryDateMs = dateMs(2026, 6, 22), amountPaise = 1_000_000L,
                paymentMode = "CASH", category = "Capital Introduced", note = "Top-up working capital"
            )
        )
        val cashWithCap = baseCash + listOf(
            CashEntryEntity("ce_draw", companyId, "CE-D", dateMs(2026, 6, 20), "OUT", "DRAWINGS", 2_500_000L),
            CashEntryEntity("ce_cap", companyId, "CE-C", dateMs(2026, 6, 22), "IN", "CAPITAL", 1_000_000L)
        )

        // P&L does NOT take capitalEntries; verify profit is strictly ₹50,000 regardless of drawings
        val pnl = FinancialStatementsEngine.computeProfitAndLoss(
            window = fyWindow, transactions = listOf(saleTxn), expenses = emptyList(),
            otherIncomes = emptyList(), items = emptyList(), costLayers = emptyList(),
            payrollLines = emptyList(), openingBalances = openings, accountMappings = emptyList()
        )
        assertEquals(5_000_000L, pnl.netProfitPaise)

        val bsBefore = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode, asOfDateMs = fyEndMs, openingBalances = openings,
            capitalEntries = emptyList(), transactions = listOf(saleTxn), payments = emptyList(),
            expenses = emptyList(), otherIncomes = emptyList(), parties = emptyList(),
            items = emptyList(), costLayers = emptyList(), bankAccounts = emptyList(),
            cashEntries = baseCash, bankEntries = emptyList(), loans = emptyList(),
            payrollLines = emptyList(), advanceLoans = emptyList(), accountMappings = emptyList()
        )
        val bsAfter = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode, asOfDateMs = fyEndMs, openingBalances = openings,
            capitalEntries = capEntries, transactions = listOf(saleTxn), payments = emptyList(),
            expenses = emptyList(), otherIncomes = emptyList(), parties = emptyList(),
            items = emptyList(), costLayers = emptyList(), bankAccounts = emptyList(),
            cashEntries = cashWithCap, bankEntries = emptyList(), loans = emptyList(),
            payrollLines = emptyList(), advanceLoans = emptyList(), accountMappings = emptyList()
        )

        // Profit unchanged; Closing Capital reduced by net ₹15,000 (₹25k drawings - ₹10k capital introduced); BS remains balanced!
        assertEquals(bsBefore.currentYearProfitPaise, bsAfter.currentYearProfitPaise)
        assertEquals(2_500_000L, bsAfter.drawingsPaise)
        assertEquals(1_000_000L, bsAfter.capitalIntroducedPaise)
        assertEquals(bsBefore.closingCapitalPaise - 1_500_000L, bsAfter.closingCapitalPaise)
        assertEquals(13_500_000L, bsAfter.cashInHandPaise)
        assertTrue("Balance Sheet must remain strictly balanced after drawings & capital entries", bsAfter.isBalanced)
    }

    // -------------------------------------------------------------------------
    // TEST 5: Close Financial Year + Lock/Unlock Audit Log + Report Favourites in Room v12
    // -------------------------------------------------------------------------
    @Test
    fun closeFinancialYear_roomV12_persistsSnapshotAndNextFyOpenings_andLockAuditLog() = runBlocking {
        val fyCode = "FY 2026-27"
        val nextFyCode = "FY 2027-28"
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(2026, 4)
        val (nextStartMs, nextEndMs) = FinancialYearRangeHelper.fyBoundsMs(2027, 4)
        val now = dateMs(2027, 3, 31)

        // Seed FY 2026-27 transaction & opening balances in Room v12
        val txn = TxnEntity(
            id = "txn_fy26_1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-26-001", txnDate = dateMs(2026, 9, 15), partyId = "p1", partyName = "Alpha Infra",
            soldBy = "Suresh Patil", taxableSubtotalPaise = 8_000_000L, grandTotalPaise = 8_000_000L, status = "Paid"
        )
        db.step3ADao().upsertTxn(txn)

        val openings = balancedOpeningBalances(fyCode, fyStartMs)
        db.step7B1Dao().saveOpeningBalancesBatchAtomic(companyId, fyCode, openings, null)

        val bankAcc = BankAccountEntity("bank_1", companyId, "HDFC Current", "HDFC Bank", "502000112233", "HDFC0001234", 20_000_000L)
        val cashEntries = listOf(CashEntryEntity("ce_fy1", companyId, "CE-1", dateMs(2026, 9, 15), "IN", "SALE", 8_000_000L))

        val bs = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode, asOfDateMs = fyEndMs, openingBalances = openings,
            capitalEntries = emptyList(), transactions = listOf(txn), payments = emptyList(),
            expenses = emptyList(), otherIncomes = emptyList(), parties = emptyList(),
            items = emptyList(), costLayers = emptyList(), bankAccounts = listOf(bankAcc),
            cashEntries = cashEntries, bankEntries = emptyList(), loans = emptyList(),
            payrollLines = emptyList(), advanceLoans = emptyList(), accountMappings = emptyList()
        )

        val (snapshot, nextOpenings) = FinancialStatementsEngine.buildFyClosingData(
            companyId = companyId, fyCode = fyCode, fyStartMonth = 4, bs = bs,
            bankAccounts = listOf(bankAcc), bankEntries = emptyList(), openingBalances = openings,
            checklistJson = """{"stockVerified":true,"gstFiled":true}""",
            notes = "Closed cleanly after CA review", nowMs = now
        )
        val nextFyEntity = FinancialYearEntity(
            id = "fy_${companyId}_2027", companyId = companyId, fyCode = nextFyCode,
            startEpochMs = nextStartMs, endEpochMs = nextEndMs, isCurrent = false, isLocked = false,
            createdAt = now, updatedAt = now
        )
        val closeAudit = AuditLogEntity(
            id = UUID.randomUUID().toString(), companyId = companyId, userId = "owner", userName = "Owner",
            action = "FY_CLOSED", entityType = "FY_CLOSING_SNAPSHOT", entityId = snapshot.id,
            summary = "Closed $fyCode and carried balances to $nextFyCode", createdAt = now, updatedAt = now
        )

        db.step7B1Dao().closeFinancialYearAtomic(
            snapshot = snapshot,
            nextFyCode = nextFyCode,
            nextFyOpeningBalances = nextOpenings,
            nextFinancialYear = nextFyEntity,
            lockClosedYear = true,
            auditLog = closeAudit
        )

        // Verify snapshot saved and locked
        val snaps = db.step7B1Dao().observeFyClosingSnapshots(companyId).first()
        assertEquals(1, snaps.size)
        assertEquals(fyCode, snaps.first().fyCode)
        assertTrue("Closed year snapshot must respect lockClosedYear=true", snaps.first().isLocked)
        assertEquals(bs.closingCapitalPaise, snaps.first().closingCapitalPaise)

        // Verify next FY opening balances saved & balanced
        val carriedOpenings = db.step7B1Dao().getOpeningBalancesForFyOnce(companyId, nextFyCode)
        assertTrue("Next FY must have carried-forward opening balances", carriedOpenings.isNotEmpty())
        assertTrue(carriedOpenings.any { it.headType == Step7B1Constants.HEAD_CAPITAL && it.amountPaise == bs.closingCapitalPaise })
        assertTrue(carriedOpenings.any { it.headType == Step7B1Constants.HEAD_CASH && it.amountPaise == bs.cashInHandPaise })

        // Verify historical transaction is untouched (never deleted or modified)
        val storedTxns = db.step3ADao().observeTransactions(companyId).first()
        assertEquals(1, storedTxns.size)
        assertEquals("Suresh Patil", storedTxns.first().soldBy)
        assertEquals(8_000_000L, storedTxns.first().grandTotalPaise)

        // Explicit Unlock writes FY_UNLOCKED to audit_log and clears lock flag
        val unlockAudit = AuditLogEntity(
            id = UUID.randomUUID().toString(), companyId = companyId, userId = "owner", userName = "Owner",
            action = "FY_UNLOCKED", entityType = "FY_CLOSING_SNAPSHOT", entityId = fyCode,
            summary = "Unlocked $fyCode: Re-opened for final audit entry", createdAt = now + 1_000L, updatedAt = now + 1_000L
        )
        db.step7B1Dao().toggleFyLockAtomic(companyId, fyCode, locked = false, now = now + 1_000L, auditLog = unlockAudit)
        val unlockedSnap = db.step7B1Dao().observeFyClosingSnapshots(companyId).first().first()
        assertFalse("Explicit unlock must set isLocked = false", unlockedSnap.isLocked)

        val logs = db.coreDao().observeRecentAuditLogs(companyId).first()
        assertTrue("Audit log must contain FY_CLOSED", logs.any { it.action == "FY_CLOSED" })
        assertTrue("Audit log must contain FY_UNLOCKED", logs.any { it.action == "FY_UNLOCKED" })

        // Verify Report Favourites & Recent persistence
        db.step7B1Dao().toggleReportFavouriteAtomic(companyId, "pnl", now)
        db.step7B1Dao().recordReportOpenedAtomic(companyId, "pnl", now + 500L)
        val favs = db.step7B1Dao().observeReportFavourites(companyId).first()
        val pnlFav = favs.firstOrNull { it.reportId == "pnl" }
        assertNotNull(pnlFav)
        assertTrue(pnlFav!!.isFavourite)
        assertEquals(1, pnlFav.openCount)
    }

    // -------------------------------------------------------------------------
    // TEST 6: Compare-with-Previous-Period + All 20 Business Reports + Excel/CSV + Insights
    // -------------------------------------------------------------------------
    @Test
    fun compareWithPreviousPeriod_allBusinessReports_excelCsvAndInsights() {
        val company = sampleCompany()
        val fy25 = "FY 2025-26"
        val fy26 = "FY 2026-27"
        val (fy26Start, fy26End) = FinancialYearRangeHelper.fyBoundsMs(2026, 4)

        val party1 = PartyEntity("p_c1", companyId, "CUSTOMER", "Apex Infra", currentBalancePaise = 2_500_000L, createdAt = fy26Start, updatedAt = fy26Start)
        val party2 = PartyEntity("p_s1", companyId, "SUPPLIER", "Polycab India", currentBalancePaise = -1_200_000L, createdAt = fy26Start, updatedAt = fy26Start)
        val item1 = ItemEntity("it_1", companyId, name = "MCB 32A", categoryName = "Switchgear", purchasePricePaise = 20_000L, salePricePaise = 35_000L, currentStockQty = 40L, createdAt = fy26Start, updatedAt = fy26Start)
        val item2 = ItemEntity("it_2", companyId, name = "PVC Conduit Pipe", categoryName = "Pipes", purchasePricePaise = 8_000L, salePricePaise = 12_000L, currentStockQty = 120L, createdAt = fy26Start, updatedAt = fy26Start)

        val txns = listOf(
            // Prior FY (FY 2025-26) Sale: ₹1,00,000
            TxnEntity("t_prev", companyId, docType = SalesDocTypes.TAX_INVOICE, docNumber = "INV-25-01", txnDate = dateMs(2025, 10, 10), partyId = party1.id, partyName = party1.name, soldBy = "Aarti", taxableSubtotalPaise = 10_000_000L, totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L, paidAmountPaise = 11_800_000L, status = "Paid"),
            // Current FY (FY 2026-27) Sale: ₹1,50,000
            TxnEntity("t_cur1", companyId, docType = SalesDocTypes.TAX_INVOICE, docNumber = "INV-26-01", txnDate = dateMs(2026, 10, 10), partyId = party1.id, partyName = party1.name, soldBy = "Aarti", taxableSubtotalPaise = 15_000_000L, totalTaxPaise = 2_700_000L, grandTotalPaise = 17_700_000L, lineDiscountTotalPaise = 500_000L, paidAmountPaise = 15_200_000L, balanceAmountPaise = 2_500_000L, status = "Partial"),
            // Sale Return
            TxnEntity("t_cn1", companyId, docType = SalesDocTypes.CREDIT_NOTE, docNumber = "CN-26-01", txnDate = dateMs(2026, 10, 15), partyId = party1.id, partyName = party1.name, taxableSubtotalPaise = 1_000_000L, totalTaxPaise = 180_000L, grandTotalPaise = 1_180_000L),
            // Purchase Bill
            TxnEntity("t_pur1", companyId, docType = SalesDocTypes.PURCHASE_BILL, docNumber = "PB-26-01", txnDate = dateMs(2026, 10, 2), partyId = party2.id, partyName = party2.name, taxableSubtotalPaise = 8_000_000L, totalTaxPaise = 1_440_000L, grandTotalPaise = 9_440_000L, balanceAmountPaise = 1_200_000L, status = "Partial"),
            // Pending Sale Order & Delivery Challan
            TxnEntity("t_so1", companyId, docType = SalesDocTypes.SALE_ORDER, docNumber = "SO-26-01", txnDate = dateMs(2026, 10, 18), partyId = party1.id, partyName = party1.name, taxableSubtotalPaise = 4_000_000L, grandTotalPaise = 4_720_000L, status = "Open"),
            TxnEntity("t_dc1", companyId, docType = SalesDocTypes.DELIVERY_CHALLAN, docNumber = "DC-26-01", txnDate = dateMs(2026, 10, 19), partyId = party1.id, partyName = party1.name, taxableSubtotalPaise = 2_000_000L, grandTotalPaise = 2_000_000L, status = "Open")
        )
        val lines = listOf(
            TxnLineEntity("ln_1", companyId, "t_cur1", 0, itemId = item1.id, itemName = item1.name, qty = 400L, unit = "PCS", unitPricePaise = 35_000L, discountPaise = 500_000L, taxablePaise = 15_000_000L, cgstPaise = 1_350_000L, sgstPaise = 1_350_000L, lineTotalPaise = 17_700_000L),
            TxnLineEntity("ln_2", companyId, "t_pur1", 0, itemId = item1.id, itemName = item1.name, qty = 400L, unit = "PCS", unitPricePaise = 20_000L, taxablePaise = 8_000_000L, cgstPaise = 720_000L, sgstPaise = 720_000L, lineTotalPaise = 9_440_000L)
        )
        val expenses = listOf(
            ExpenseEntity("ex_1", companyId, expenseDate = dateMs(2026, 10, 11), categoryName = "Shop & Office Rent", amountPaise = 1_500_000L, taxablePaise = 1_500_000L)
        )

        // Compare with previous period on P&L
        val pnlCompare = FinancialStatementsEngine.computeProfitAndLoss(
            window = DateRangeWindow(fy26Start, fy26End, fy26, fy26),
            fyStartMonth = 4,
            compareWithPrevious = true,
            transactions = txns,
            expenses = expenses,
            otherIncomes = emptyList(),
            items = listOf(item1, item2),
            costLayers = emptyList(),
            payrollLines = emptyList(),
            openingBalances = emptyList(),
            accountMappings = Step7B1Constants.defaultAccountHeadMappings(companyId)
        )
        assertTrue(pnlCompare.compareWithPrevious)
        assertEquals(fy25, pnlCompare.previousPeriodLabel)
        assertEquals(14_000_000L, pnlCompare.netSalesPaise)
        assertEquals(10_000_000L, pnlCompare.prevNetSalesPaise)
        val netSalesRow = pnlCompare.tradingRows.first { it.id == "pnl_net_sales" }
        assertEquals(4_000_000L, netSalesRow.variancePaise)

        // Verify ALL 24 Step 7B-1 Financial Statements & Business Reports build specs, XLSX, and CSV cleanly!
        val reportData = ReportsScreenData(
            activeCompany = company,
            parties = listOf(party1, party2),
            items = listOf(item1, item2),
            transactions = txns,
            txnLines = lines,
            expenses = expenses,
            openingBalances = balancedOpeningBalances(fy26, fy26Start),
            accountHeadMappings = Step7B1Constants.defaultAccountHeadMappings(companyId)
        )
        val filterOpts = ReportFilterOptions(selectedFyCode = fy26, compareWithPrevious = true)
        val allStep7B1ReportIds = listOf(
            // 4 Financial Statements
            "pnl", "balancesheet", "trial_balance", "cashflow",
            // 20 Business Reports
            "sale_summary", "sale_by_item", "sale_by_category", "sale_by_party",
            "sale_by_salesperson", "sale_returns",
            "purchase_summary", "purchase_by_item", "purchase_by_supplier",
            "bill_wise_profit", "item_wise_profit", "party_wise_pnl",
            "discount_report", "pending_orders", "delivery_challan_status",
            "top_customers", "top_items", "slow_moving_items",
            "margin_analysis", "mom_comparison"
        )
        allStep7B1ReportIds.forEach { reportId ->
            val spec = ReportPdfCatalogHelper.buildReportSpec(
                reportId = reportId,
                data = reportData,
                datePreset = "This FY",
                filters = filterOpts
            )
            assertTrue("Spec title for $reportId must be non-blank", spec.title.isNotBlank())
            val xlsx = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, company, spec)
            val csv = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
            assertTrue("$reportId XLSX must exist & be non-empty", xlsx.exists() && xlsx.length() > 200L)
            assertTrue("$reportId CSV must exist & be non-empty", csv.exists() && csv.length() > 20L)
            if (reportId == "pnl") {
                val csvText = csv.readText()
                assertTrue("Comparison P&L CSV must include Previous & Change columns", csvText.contains("Previous") && csvText.contains("Change"))
            }
        }

        // Verify Offline Business Insights Engine
        val insights = BusinessInsightsEngine.computeInsights(
            transactions = txns,
            txnLines = lines,
            items = listOf(item1, item2),
            parties = listOf(party1, party2),
            expenses = expenses,
            nowMs = dateMs(2026, 10, 25)
        )
        assertTrue("Offline insights engine must generate insights", insights.isNotEmpty())
        val validIds = ReportPdfCatalogHelper.allReports.map { it.id }.toSet()
        insights.forEach { ins ->
            assertTrue("Insight ${ins.id} targetReportId '${ins.targetReportId}' must exist in catalogue", ins.targetReportId in validIds)
        }
    }

    // -------------------------------------------------------------------------
    // TEST 7: PDF Stress Test (1, 40, and 300 Rows) -> Repeating Headers & Zero Overlap
    // -------------------------------------------------------------------------
    @Test
    fun pdfStressTest_1_40_300_rows_repeatingHeadersAndZeroOverlap() {
        val company = sampleCompany()
        val fy26 = "FY 2026-27"

        listOf(1, 40, 300).forEach { rowCount ->
            val txns = (1..rowCount).map { i ->
                TxnEntity(
                    id = "stress_t_$i",
                    companyId = companyId,
                    docType = SalesDocTypes.TAX_INVOICE,
                    docNumber = "INV-26-${i.toString().padStart(4, '0')}",
                    txnDate = dateMs(2026, 10, (i % 28) + 1),
                    partyId = "p_${i % 15}",
                    partyName = "Customer Enterprise #${i % 15} Traders Pvt Ltd",
                    soldBy = if (i % 2 == 0) "Aarti" else "Rohan",
                    taxableSubtotalPaise = 100_000L * (i % 9 + 1),
                    cgstTotalPaise = 9_000L * (i % 9 + 1),
                    sgstTotalPaise = 9_000L * (i % 9 + 1),
                    totalTaxPaise = 18_000L * (i % 9 + 1),
                    grandTotalPaise = 118_000L * (i % 9 + 1),
                    status = "Paid"
                )
            }
            val data = ReportsScreenData(activeCompany = company, transactions = txns)
            val spec = ReportPdfCatalogHelper.buildReportSpec(
                reportId = "sale_summary",
                data = data,
                datePreset = "This FY",
                filters = ReportFilterOptions(selectedFyCode = fy26)
            )
            val outFile = File(context.cacheDir, "step7b1_stress_${rowCount}_rows.pdf")
            val result = VanijyaReportPdfEngine.renderReportPdf(
                context = context,
                company = company,
                spec = spec,
                printSettings = PdfPrintSettings(),
                outputFileOverride = outFile
            )
            assertTrue("PDF for $rowCount rows must exist", result.file.exists())
            assertTrue("PDF for $rowCount rows must start with %PDF-", result.file.readText(StandardCharsets.ISO_8859_1).startsWith("%PDF-"))
            assertEquals("PDF for $rowCount rows must have ZERO overlapping text", 0, result.audit.overlapCount)
            if (rowCount >= 40) {
                assertTrue("PDF for $rowCount rows must paginate cleanly across multiple pages (got ${result.pageCount})", result.pageCount >= 2)
                assertTrue("Repeated table header must appear on page 2+ for $rowCount rows", result.audit.tableHeaderPages.size >= 2)
            }
        }
    }

    // -------------------------------------------------------------------------
    // TEST 8: Compose UI Test (Open P&L -> Export PDF) + Light/Dark/AMOLED 1.3x Screenshots
    // -------------------------------------------------------------------------
    @Test
    fun composeUi_openPnlExportPdf_andCaptureLightDarkAmoled13xScreenshots() {
        val company = sampleCompany()
        val nowCal = Calendar.getInstance()
        val curFyStartYr = FinancialYearRangeHelper.fyStartYearFor(nowCal.timeInMillis, 4)
        val curFyCode = FinancialYearRangeHelper.fyCodeFor(curFyStartYr)
        val (fyStartMs, _) = FinancialYearRangeHelper.fyBoundsMs(curFyStartYr, 4)
        val midFyMs = fyStartMs + 30L * 24L * 60L * 60L * 1000L

        val party1 = PartyEntity("ui_c1", companyId, "CUSTOMER", "Sahyadri Builders", currentBalancePaise = 4_500_000L, createdAt = fyStartMs, updatedAt = fyStartMs)
        val party2 = PartyEntity("ui_s1", companyId, "SUPPLIER", "Havells Distributors", currentBalancePaise = -2_000_000L, createdAt = fyStartMs, updatedAt = fyStartMs)
        val item1 = ItemEntity("ui_it1", companyId, name = "Copper Wire 2.5mm", categoryName = "Electricals", purchasePricePaise = 120_000L, salePricePaise = 185_000L, openingStockQty = 50L, currentStockQty = 80L, createdAt = fyStartMs, updatedAt = fyStartMs)
        val txns = listOf(
            TxnEntity("ui_t1", companyId, docType = SalesDocTypes.TAX_INVOICE, docNumber = "INV-UI-01", txnDate = midFyMs, partyId = party1.id, partyName = party1.name, soldBy = "Vikram", taxableSubtotalPaise = 28_000_000L, cgstTotalPaise = 2_520_000L, sgstTotalPaise = 2_520_000L, totalTaxPaise = 5_040_000L, grandTotalPaise = 33_040_000L, paidAmountPaise = 28_540_000L, balanceAmountPaise = 4_500_000L, status = "Partial"),
            TxnEntity("ui_t2", companyId, docType = SalesDocTypes.PURCHASE_BILL, docNumber = "PB-UI-01", txnDate = midFyMs - 86_400_000L, partyId = party2.id, partyName = party2.name, itcEligible = true, taxableSubtotalPaise = 15_000_000L, cgstTotalPaise = 1_350_000L, sgstTotalPaise = 1_350_000L, totalTaxPaise = 2_700_000L, grandTotalPaise = 17_700_000L, paidAmountPaise = 15_700_000L, balanceAmountPaise = 2_000_000L, status = "Partial")
        )
        val lines = listOf(
            TxnLineEntity("ui_ln1", companyId, "ui_t1", 0, itemId = item1.id, itemName = item1.name, qty = 150L, unit = "COIL", unitPricePaise = 185_000L, taxablePaise = 28_000_000L, cgstPaise = 2_520_000L, sgstPaise = 2_520_000L, lineTotalPaise = 33_040_000L)
        )
        val expenses = listOf(
            ExpenseEntity("ui_ex1", companyId, expenseDate = midFyMs, categoryName = "Freight & Logistics", amountPaise = 850_000L, taxablePaise = 850_000L),
            ExpenseEntity("ui_ex2", companyId, expenseDate = midFyMs, categoryName = "Shop & Office Rent", amountPaise = 3_200_000L, taxablePaise = 3_200_000L)
        )
        val capitalEntries = listOf(
            CapitalEntryEntity("ui_cap1", companyId, Step7B1Constants.DRAWINGS, midFyMs, 1_500_000L, "CASH", category = "Personal Withdrawal")
        )
        val recentFavs = listOf(
            ReportFavouriteEntity("rf1", companyId, "pnl", isFavourite = true, lastOpenedAtMs = midFyMs, openCount = 4),
            ReportFavouriteEntity("rf2", companyId, "balancesheet", isFavourite = true, lastOpenedAtMs = midFyMs - 10_000L, openCount = 3),
            ReportFavouriteEntity("rf3", companyId, "sale_summary", isFavourite = true, lastOpenedAtMs = midFyMs - 20_000L, openCount = 5)
        )

        val reportData = ReportsScreenData(
            activeCompany = company,
            parties = listOf(party1, party2),
            items = listOf(item1),
            transactions = txns,
            txnLines = lines,
            expenses = expenses,
            openingBalances = balancedOpeningBalances(curFyCode, fyStartMs),
            capitalEntries = capitalEntries,
            accountHeadMappings = Step7B1Constants.defaultAccountHeadMappings(companyId),
            reportFavourites = recentFavs
        )

        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var openedReportId by mutableStateOf<String?>(null)
        var rootViewRef: View? = null
        val recordedOpens = mutableListOf<String>()

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    Surface(color = MaterialTheme.colorScheme.background) {
                        androidx.compose.runtime.key(openedReportId) {
                            ReportsFoundationScreen(
                                data = reportData,
                                initialReportId = openedReportId,
                                callbacks = ReportsScreenCallbacks(
                                    onRecordReportOpened = { recordedOpens += it }
                                )
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val outDir = File("build/outputs/step7b1_screenshots").apply { mkdirs() }
        fun capturePng(fileName: String) {
            composeTestRule.waitForIdle()
            composeTestRule.runOnIdle {
                val target = rootViewRef?.rootView ?: rootViewRef ?: return@runOnIdle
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

        // 1. Capture Reports Catalogue in Light, Dark, AMOLED @ 1.3x
        composeTestRule.onNodeWithTag("reports_hub_screen").assertIsDisplayed()
        themes.forEach { (mode, suffix) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            capturePng("reports_catalogue_${suffix}_130.png")
        }

        // 2. Interactive UI Flow: Open Profit & Loss -> verify P&L UI -> Export/Preview PDF
        activeTheme = ThemeMode.LIGHT
        openedReportId = "pnl"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_detail_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pnl_trading_card").performScrollTo().assertIsDisplayed()
        assertTrue("Opening P&L must record recent history", "pnl" in recordedOpens)

        // Capture Profit & Loss Report screen in Light, Dark, AMOLED @ 1.3x
        themes.forEach { (mode, suffix) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            capturePng("report_pnl_${suffix}_130.png")
        }

        // Click Preview PDF button -> verify ZoomablePdfPreviewDialog opens cleanly!
        activeTheme = ThemeMode.LIGHT
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_detail_pdf_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("zoomable_pdf_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_close_btn").performClick()
        composeTestRule.waitForIdle()

        // 3. Open Balance Sheet -> verify status card -> capture Light, Dark, AMOLED @ 1.3x
        openedReportId = "balancesheet"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_detail_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bs_balance_status_card").performScrollTo().assertIsDisplayed()
        themes.forEach { (mode, suffix) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            capturePng("report_balance_sheet_${suffix}_130.png")
        }

        // Verify all 9 PNG screenshots exist and are non-empty
        listOf(
            "reports_catalogue_light_130.png",
            "reports_catalogue_dark_130.png",
            "reports_catalogue_amoled_130.png",
            "report_pnl_light_130.png",
            "report_pnl_dark_130.png",
            "report_pnl_amoled_130.png",
            "report_balance_sheet_light_130.png",
            "report_balance_sheet_dark_130.png",
            "report_balance_sheet_amoled_130.png"
        ).forEach { name ->
            val f = File(outDir, name)
            assertTrue("Screenshot $name must exist and be non-empty", f.exists() && f.length() > 1_000L)
        }
    }
}
