package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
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
import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AttachmentEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CaPackLogEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.ItemEntity
import com.example.core.database.ItrDatasheetNoteEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.CaPackBuildOptions
import com.example.core.model.CaPackBuildPhase
import com.example.core.model.CaPackBuildProgress
import com.example.core.model.CaPackProgressStep
import com.example.core.model.CaPackReminderEngine
import com.example.core.model.CaPackStepStatus
import com.example.core.model.DepreciationScheduleEngine
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.FyChecklistStatus
import com.example.core.model.FyEndChecklistEngine
import com.example.core.model.ItrDataSheetEngine
import com.example.core.model.OtherTaxDataAndGstRecoEngine
import com.example.core.model.PresumptiveTaxCalculator
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step7B1Constants
import com.example.core.model.Step7B2Constants
import com.example.core.model.Step7B3Constants
import com.example.core.model.StockCostingMethod
import com.example.core.pdf.CaPackCancelledException
import com.example.core.pdf.CaPackInputData
import com.example.core.pdf.PdfTableRowKind
import com.example.core.pdf.Step7B3CaPackBuilder
import com.example.core.pdf.Step7B3ItrAndCaPackPdfGenerators
import com.example.core.pdf.VanijyaAesZipReader
import com.example.feature.tax.CaPackBuilderScreen
import com.example.feature.tax.CaPackProgressScreen
import com.example.feature.tax.FyEndChecklistScreen
import com.example.feature.tax.TaxScreenCallbacks
import com.example.feature.tax.TaxScreenData
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step7B3ItrAndCaPackRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_7b3_test"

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

    private fun epoch(year: Int, month1Based: Int, day: Int): Long = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1Based - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, 10)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = companyId,
        companyId = companyId,
        businessName = "A.K. Traders",
        legalName = "Arun Kumar Enterprises",
        gstin = "27ABCDE1234F1Z5",
        pan = "ABCDE1234F",
        stateCode = "27",
        stateName = "Maharashtra",
        address = "14 MG Road, Pune",
        phone = "9876543210",
        email = "accounts@aktraders.in",
        fyStartMonth = 4,
        gstMode = "REGULAR_GST",
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L
    )

    private fun buildSampleInput(
        fyCode: String = "FY 2025-26",
        presumptiveEnabled: Boolean = true,
        attachmentFile: File? = null
    ): CaPackInputData {
        val fyStartYear = if (fyCode.contains("2026-27")) 2026 else 2025
        val julDate = epoch(fyStartYear, 7, 15)
        val novDate = epoch(fyStartYear, 11, 20)
        val janDate = epoch(fyStartYear + 1, 1, 10)
        val company = sampleCompany()
        val setting = Step7B2Constants.defaultTaxSetting(companyId, fyCode, company.pan).copy(
            presumptiveEnabled = presumptiveEnabled,
            constitution = Step7B2Constants.CONST_INDIVIDUAL,
            natureOfBusiness = Step7B2Constants.NATURE_TRADING,
            useTaxDepreciationInPnl = true
        )
        val blocks = Step7B2Constants.defaultAssetBlocks(companyId)
        val lawMaps = Step7B2Constants.defaultLawSectionMaps(companyId)
        val slabs = Step7B2Constants.defaultTaxSlabs(companyId)
        val instDates = Step7B2Constants.defaultTaxInstalmentDates(companyId)

        val sale1 = TxnEntity(
            id = "txn_s1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-001", txnDate = julDate, partyId = "p_cust1", partyName = "Bharat Retail",
            taxableSubtotalPaise = 500_000_00L, cgstTotalPaise = 45_000_00L, sgstTotalPaise = 45_000_00L,
            totalTaxPaise = 90_000_00L, grandTotalPaise = 590_000_00L,
            paidAmountPaise = 590_000_00L, balanceAmountPaise = 0L, status = "Paid"
        )
        val sale2 = TxnEntity(
            id = "txn_s2", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-002", txnDate = novDate, partyId = "p_cust1", partyName = "Bharat Retail",
            taxableSubtotalPaise = 300_000_00L, cgstTotalPaise = 27_000_00L, sgstTotalPaise = 27_000_00L,
            totalTaxPaise = 54_000_00L, grandTotalPaise = 354_000_00L,
            paidAmountPaise = 200_000_00L, balanceAmountPaise = 154_000_00L, status = "Partial"
        )
        val purch1 = TxnEntity(
            id = "txn_p1", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-001", txnDate = julDate, partyId = "p_sup1", partyName = "Zenith Wholesale",
            taxableSubtotalPaise = 400_000_00L, cgstTotalPaise = 36_000_00L, sgstTotalPaise = 36_000_00L,
            totalTaxPaise = 72_000_00L, grandTotalPaise = 472_000_00L,
            paidAmountPaise = 472_000_00L, balanceAmountPaise = 0L, status = "Paid"
        )
        val lines = listOf(
            TxnLineEntity(
                id = "tl_1", companyId = companyId, txnId = "txn_s1", itemId = "item_1",
                itemName = "LED Panel 18W", hsnSacCode = "9405", qty = 100_000L,
                unit = "PCS", unitPricePaise = 5_000_00L, taxablePaise = 500_000_00L,
                taxRateBps = 1800, cgstPaise = 45_000_00L, sgstPaise = 45_000_00L,
                lineTotalPaise = 590_000_00L
            )
        )
        val taxLines = listOf(
            TxnTaxLineEntity(
                id = "ttl_1", companyId = companyId, txnId = "txn_s1",
                hsnSacCode = "9405", taxRateBps = 1800, taxablePaise = 500_000_00L,
                cgstPaise = 45_000_00L, sgstPaise = 45_000_00L, igstPaise = 0L
            )
        )
        val payments = listOf(
            PaymentEntity(
                id = "pay_1", companyId = companyId, paymentNumber = "RCP-001",
                paymentType = "PAYMENT_IN", paymentDate = julDate,
                partyId = "p_cust1", partyName = "Bharat Retail",
                totalAmountPaise = 590_000_00L, primaryMode = "UPI"
            )
        )
        val expenses = listOf(
            ExpenseEntity(
                id = "exp_1", companyId = companyId, categoryId = "cat_rent", categoryName = "Shop Rent",
                amountPaise = 60_000_00L, expenseDate = julDate, paymentMode = "BANK"
            )
        )
        val otherIncomes = listOf(
            OtherIncomeEntity(
                id = "oi_1", companyId = companyId, category = "Commission",
                amountPaise = 12_000_00L, incomeDate = novDate, paymentMode = "BANK"
            )
        )
        val parties = listOf(
            PartyEntity(id = "p_cust1", companyId = companyId, name = "Bharat Retail", partyType = "CUSTOMER", currentBalancePaise = 154_000_00L, createdAt = julDate, updatedAt = novDate),
            PartyEntity(id = "p_sup1", companyId = companyId, name = "Zenith Wholesale", partyType = "SUPPLIER", currentBalancePaise = -45_000_00L, createdAt = julDate, updatedAt = julDate)
        )
        val partyLedger = listOf(
            PartyLedgerEntryEntity(id = "pl_1", companyId = companyId, partyId = "p_cust1", entryDate = novDate, voucherType = "SALE_INVOICE", voucherNumber = "INV-002", debitPaise = 154_000_00L, creditPaise = 0L, runningBalancePaise = 154_000_00L, createdAt = novDate, updatedAt = novDate),
            PartyLedgerEntryEntity(id = "pl_2", companyId = companyId, partyId = "p_sup1", entryDate = julDate, voucherType = "PURCHASE_BILL", voucherNumber = "PB-001", debitPaise = 0L, creditPaise = 45_000_00L, runningBalancePaise = -45_000_00L, createdAt = julDate, updatedAt = julDate)
        )
        val items = listOf(
            ItemEntity(id = "item_1", companyId = companyId, name = "LED Panel 18W", hsnSacCode = "9405", currentStockQty = 50_000L, purchasePricePaise = 3_000_00L, salePricePaise = 5_000_00L, createdAt = julDate, updatedAt = julDate)
        )
        val bankAcc = BankAccountEntity(
            id = "bk_1", companyId = companyId, accountName = "Current Account", bankName = "HDFC Bank",
            accountNumber = "XXXX4521", ifscCode = "HDFC0000123",
            openingBalancePaise = 100_000_00L, isActive = true
        )
        val bankEntries = listOf(
            BankEntryEntity(
                id = "be_1", companyId = companyId, bankAccountId = "bk_1", entryDate = janDate,
                entryType = "INTEREST", direction = "DEPOSIT", amountPaise = 4_500_00L,
                note = "Quarterly FD interest", reconciliationStatus = "CLEARED"
            )
        )
        val cashEntries = listOf(
            CashEntryEntity(
                id = "ce_1", companyId = companyId, entryDate = julDate, entryType = "SALE",
                direction = "IN", amountPaise = 25_000_00L, note = "Cash sales receipt"
            )
        )
        val asset = FixedAssetEntity(
            id = "fa_1", companyId = companyId, name = "Laptop Pro",
            blockId = blocks.first().id, blockName = blocks.first().name,
            purchaseDateMs = julDate, putToUseDateMs = julDate, costPaise = 100_000_00L,
            depreciationMethod = "WDV", bookRateBps = 4000
        )
        val tds = listOf(
            TdsEntryEntity(
                id = "tds_1", companyId = companyId, fyCode = fyCode, direction = Step7B2Constants.TDS_RECEIVABLE,
                partyId = "p_cust1", partyName = "Bharat Retail", partyPan = "BBBBB1111B",
                sectionCode = "194C", entryDateMs = julDate, grossAmountPaise = 500_000_00L,
                rateBps = 200, tdsAmountPaise = 10_000_00L, form26asAisAmountPaise = 10_000_00L
            )
        )
        val tcs = listOf(
            TcsEntryEntity(
                id = "tcs_1", companyId = companyId, fyCode = fyCode, direction = Step7B2Constants.TCS_PAID,
                partyId = "p_sup1", partyName = "Zenith Wholesale", sectionCode = "206C(1H)",
                entryDateMs = julDate, grossAmountPaise = 400_000_00L, rateBps = 10, tcsAmountPaise = 400_00L
            )
        )
        val advTax = listOf(
            AdvanceTaxPaymentEntity(
                id = "adv_1", companyId = companyId, fyCode = fyCode, instalmentLabel = "15 Sep (45%)",
                paymentDateMs = epoch(fyStartYear, 9, 14), amountPaise = 15_000_00L,
                bsrCode = "0200123", challanSerialNo = "45678", paymentMode = "BANK"
            )
        )
        val gstSnap = GstReturnSnapshotEntity(
            id = "gs_1", companyId = companyId, returnType = "GSTR1",
            periodKey = "${fyStartYear}-07", periodLabel = "Jul $fyStartYear",
            status = "FILED", taxableTotalPaise = 800_000_00L,
            cgstTotalPaise = 72_000_00L, sgstTotalPaise = 72_000_00L,
            arn = "AA2707250001234"
        )
        val openings = listOf(
            OpeningBalanceEntity(id = "ob_c", companyId = companyId, fyCode = fyCode, asOfDateMs = epoch(fyStartYear, 4, 1), headType = Step7B1Constants.HEAD_CAPITAL, accountName = "Owner Capital", amountPaise = 100_000_00L, side = "EQUITY"),
            OpeningBalanceEntity(id = "ob_b", companyId = companyId, fyCode = fyCode, asOfDateMs = epoch(fyStartYear, 4, 1), headType = Step7B1Constants.HEAD_BANK, accountName = "HDFC Bank", amountPaise = 100_000_00L, side = "ASSET")
        )
        val capital = listOf(
            CapitalEntryEntity(id = "cap_1", companyId = companyId, entryType = Step7B1Constants.CAPITAL_INTRODUCED, amountPaise = 50_000_00L, entryDateMs = julDate, paymentMode = "BANK")
        )
        val gstSetting = GstSettingEntity(
            id = "gstset_1", companyId = companyId, effectiveFromMs = epoch(fyStartYear, 4, 1),
            registrationType = "REGULAR", gstin = company.gstin, stateCode = "27", stateName = "Maharashtra"
        )
        val attachments = if (attachmentFile != null) {
            listOf(
                AttachmentEntity(
                    id = "att_1", companyId = companyId, ownerRecordType = "EXPENSE", ownerRecordId = "exp_1",
                    fileName = attachmentFile.name, mimeType = "text/plain",
                    localPath = attachmentFile.absolutePath, sizeBytes = attachmentFile.length(),
                    createdAt = julDate, updatedAt = julDate
                )
            )
        } else emptyList()

        return CaPackInputData(
            company = company,
            taxSetting = setting,
            lawMaps = lawMaps,
            assetBlocks = blocks,
            fixedAssets = listOf(asset),
            tdsEntries = tds,
            tcsEntries = tcs,
            advanceTaxPayments = advTax,
            taxSlabs = slabs,
            taxInstalmentDates = instDates,
            transactions = listOf(sale1, sale2, purch1),
            txnLines = lines,
            txnTaxLines = taxLines,
            payments = payments,
            expenses = expenses,
            otherIncomes = otherIncomes,
            parties = parties,
            partyLedgerEntries = partyLedger,
            items = items,
            bankAccounts = listOf(bankAcc),
            cashEntries = cashEntries,
            bankEntries = bankEntries,
            openingBalances = openings,
            capitalEntries = capital,
            accountHeadMappings = Step7B1Constants.defaultAccountHeadMappings(companyId),
            gstSettings = listOf(gstSetting),
            gstReturnSnapshots = listOf(gstSnap),
            attachments = attachments,
            lastBackupTimestampMs = System.currentTimeMillis() - 86_400_000L
        )
    }

    private fun computeChecklist(
        input: CaPackInputData,
        fyCode: String = "FY 2025-26",
        extraTxns: List<TxnEntity> = emptyList(),
        extraBankEntries: List<BankEntryEntity> = emptyList(),
        extraItems: List<ItemEntity> = emptyList(),
        notes: List<ItrDatasheetNoteEntity> = emptyList()
    ) = FyEndChecklistEngine.compute(
        fyCode = fyCode,
        company = input.company,
        transactions = input.transactions + extraTxns,
        bankEntries = input.bankEntries + extraBankEntries,
        items = input.items + extraItems,
        parties = input.parties,
        partyLedgerEntries = input.partyLedgerEntries,
        gstSettings = input.gstSettings,
        gstReturnSnapshots = input.gstReturnSnapshots,
        fixedAssets = input.fixedAssets,
        tdsEntries = input.tdsEntries,
        tcsEntries = input.tcsEntries,
        balanceSheet = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode,
            asOfDateMs = FinancialYearRangeHelper.resolveRange("This FY", fyCode, 4).endMs,
            openingBalances = input.openingBalances,
            capitalEntries = input.capitalEntries,
            transactions = input.transactions,
            payments = input.payments,
            expenses = input.expenses,
            otherIncomes = input.otherIncomes,
            parties = input.parties,
            items = input.items,
            costLayers = input.stockCostLayers,
            bankAccounts = input.bankAccounts,
            cashEntries = input.cashEntries,
            bankEntries = input.bankEntries,
            loans = input.loans,
            payrollLines = input.payrollLines,
            advanceLoans = input.advanceLoans,
            accountMappings = input.accountHeadMappings,
            fixedAssets = input.fixedAssets,
            assetBlocks = input.assetBlocks,
            taxSetting = input.taxSetting
        ),
        lastBackupTimestampMs = input.lastBackupTimestampMs,
        datasheetNotes = notes
    )

    // ------------------------------------------------------------------------
    // TEST 1: ITR Data Sheet figures equal underlying reports + manual override + Form hint
    // ------------------------------------------------------------------------
    @Test
    fun testItrDataSheetFiguresEqualUnderlyingReportsAndManualOverride() {
        val input = buildSampleInput("FY 2025-26", presumptiveEnabled = true)
        val fyWindow = FinancialYearRangeHelper.resolveRange("This FY", "FY 2025-26", 4)

        val pnlDirect = FinancialStatementsEngine.computeProfitAndLoss(
            window = fyWindow, fyStartMonth = 4, costingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
            includeDepreciation = true, compareWithPrevious = false,
            transactions = input.transactions, expenses = input.expenses, otherIncomes = input.otherIncomes,
            items = input.items, costLayers = input.stockCostLayers, payrollLines = input.payrollLines,
            openingBalances = input.openingBalances, accountMappings = input.accountHeadMappings,
            fixedAssets = input.fixedAssets, assetBlocks = input.assetBlocks, taxSetting = input.taxSetting
        )
        val bsDirect = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = "FY 2025-26", asOfDateMs = fyWindow.endMs, fyStartMonth = 4,
            costingMethod = StockCostingMethod.WEIGHTED_AVERAGE, includeDepreciation = true,
            openingBalances = input.openingBalances, capitalEntries = input.capitalEntries,
            transactions = input.transactions, payments = input.payments, expenses = input.expenses,
            otherIncomes = input.otherIncomes, parties = input.parties, items = input.items,
            costLayers = input.stockCostLayers, bankAccounts = input.bankAccounts,
            cashEntries = input.cashEntries, bankEntries = input.bankEntries, loans = input.loans,
            payrollLines = input.payrollLines, advanceLoans = input.advanceLoans,
            accountMappings = input.accountHeadMappings, fixedAssets = input.fixedAssets,
            assetBlocks = input.assetBlocks, taxSetting = input.taxSetting
        )
        val presumptiveDirect = PresumptiveTaxCalculator.calculate(
            "FY 2025-26", input.taxSetting, input.lawMaps, input.transactions, input.payments, pnlDirect.netProfitPaise, 4
        )
        val depDirect = DepreciationScheduleEngine.computeSchedule(
            "FY 2025-26", input.assetBlocks, input.fixedAssets, emptyList(), input.lawMaps, 180, true, 4
        )
        val gstRecoDirect = OtherTaxDataAndGstRecoEngine.computeGstTurnoverReconciliation(
            "FY 2025-26", input.transactions, input.gstReturnSnapshots, "", 4
        )

        val manualNote = ItrDatasheetNoteEntity(
            id = "note_1", companyId = companyId, fyCode = "FY 2025-26",
            sectionKey = Step7B3Constants.SEC_OTHER_INCOME, fieldKey = "bank_interest_total",
            hasOverrideAmount = true, overrideAmountPaise = 6_200_00L,
            note = "Adjusted per Form 26AS interest certificate", sourceLabel = Step7B3Constants.SOURCE_MANUAL
        )

        val sheet = ItrDataSheetEngine.compute(
            fyCode = "FY 2025-26", company = input.company, setting = input.taxSetting,
            lawMaps = input.lawMaps, assetBlocks = input.assetBlocks, fixedAssets = input.fixedAssets,
            depreciationEntries = input.depreciationEntries, tdsEntries = input.tdsEntries,
            tcsEntries = input.tcsEntries, advanceTaxPayments = input.advanceTaxPayments,
            taxSlabs = input.taxSlabs, taxInstalmentDates = input.taxInstalmentDates,
            transactions = input.transactions, payments = input.payments, expenses = input.expenses,
            otherIncomes = input.otherIncomes, parties = input.parties, items = input.items,
            stockCostLayers = input.stockCostLayers, bankAccounts = input.bankAccounts,
            cashEntries = input.cashEntries, bankEntries = input.bankEntries, loans = input.loans,
            loanSchedules = input.loanSchedules, payrollLines = input.payrollLines,
            advanceLoans = input.advanceLoans, openingBalances = input.openingBalances,
            capitalEntries = input.capitalEntries, accountHeadMappings = input.accountHeadMappings,
            gstReturnSnapshots = input.gstReturnSnapshots, datasheetNotes = listOf(manualNote)
        )

        assertEquals(10, sheet.sections.size)
        assertEquals(Step7B3Constants.SEC_GENERAL_INFO, sheet.sections[0].sectionKey)
        assertEquals(Step7B3Constants.SEC_BANK_ACCOUNTS, sheet.sections[9].sectionKey)

        val pnlFields = sheet.sections.first { it.sectionKey == Step7B3Constants.SEC_PROFIT_AND_LOSS }.fields.associateBy { it.fieldKey }
        assertEquals(pnlDirect.netSalesPaise, pnlFields["net_turnover"]?.effectiveAmountPaise)
        assertEquals(pnlDirect.grossProfitPaise, pnlFields["gross_profit"]?.effectiveAmountPaise)
        assertEquals(pnlDirect.depreciationPaise, pnlFields["depreciation"]?.effectiveAmountPaise)
        assertEquals(pnlDirect.netProfitPaise, pnlFields["net_profit"]?.effectiveAmountPaise)
        assertEquals(Step7B3Constants.SOURCE_BOOKS, pnlFields["net_profit"]?.sourceType)

        val bsFields = sheet.sections.first { it.sectionKey == Step7B3Constants.SEC_BALANCE_SHEET }.fields.associateBy { it.fieldKey }
        assertEquals(bsDirect.closingCapitalPaise, bsFields["closing_capital"]?.effectiveAmountPaise)
        assertEquals(bsDirect.sundryDebtorsPaise, bsFields["sundry_debtors"]?.effectiveAmountPaise)
        assertEquals(bsDirect.closingStockPaise, bsFields["closing_stock"]?.effectiveAmountPaise)

        val presFields = sheet.sections.first { it.sectionKey == Step7B3Constants.SEC_PRESUMPTIVE_INCOME }.fields.associateBy { it.fieldKey }
        assertEquals(presumptiveDirect.presumptiveProfitPaise, presFields["pres_profit"]?.effectiveAmountPaise)

        val depFields = sheet.sections.first { it.sectionKey == Step7B3Constants.SEC_DEPRECIATION_SUMMARY }.fields.associateBy { it.fieldKey }
        assertEquals(depDirect.totalTaxDepreciationPaise, depFields["depr_tax_yr"]?.effectiveAmountPaise)
        assertEquals(depDirect.totalClosingTaxWdvPaise, depFields["depr_close_wdv"]?.effectiveAmountPaise)

        val gstFields = sheet.sections.first { it.sectionKey == Step7B3Constants.SEC_GST_TURNOVER }.fields.associateBy { it.fieldKey }
        assertEquals(gstRecoDirect.booksTaxableTurnoverPaise, gstFields["gst_books_to"]?.effectiveAmountPaise)
        assertEquals(gstRecoDirect.gstFiledTurnoverTotalPaise, gstFields["gst_filed_to"]?.effectiveAmountPaise)

        val otherFields = sheet.sections.first { it.sectionKey == Step7B3Constants.SEC_OTHER_INCOME }.fields.associateBy { it.fieldKey }
        val interestRow = otherFields["bank_interest_total"]!!
        assertEquals(4_500_00L, interestRow.booksAmountPaise)
        assertEquals(6_200_00L, interestRow.effectiveAmountPaise)
        assertEquals(Step7B3Constants.SOURCE_MANUAL, interestRow.sourceType)

        assertEquals("PRESUMPTIVE_SIMPLE", sheet.formHint.formCategory)
        assertTrue(sheet.formHint.suggestedFormTitle.contains("ITR-4", ignoreCase = true))
        assertTrue(sheet.formHint.disclaimer.contains("Hint only", ignoreCase = true))
    }

    // ------------------------------------------------------------------------
    // TEST 2: FY-End Checklist (9 items) + Room v14 tables + FY-End Bell Reminder
    // ------------------------------------------------------------------------
    @Test
    fun testFyEndChecklistAllNineItemsRoomV14PersistenceAndReminder() = runBlocking {
        val base = buildSampleInput("FY 2025-26")
        val gappedTxn = base.transactions.first().copy(id = "txn_s4", docNumber = "INV-004")
        val unreconciled = base.bankEntries.first().copy(id = "be_unrec", reconciliationStatus = "PENDING")
        val negItem = base.items.first().copy(id = "item_neg", name = "Short Stock Wire", currentStockQty = -5_000L)
        val skipNote = ItrDatasheetNoteEntity(
            id = "skip_neg", companyId = companyId, fyCode = "FY 2025-26",
            sectionKey = Step7B3Constants.SEC_CHECKLIST_SKIP, fieldKey = "negative_stock",
            sourceLabel = "SKIPPED", note = "Owner verified physical count"
        )

        val dao = db.step7B3Dao()
        dao.upsertItrDatasheetNote(skipNote)
        val persistedNotes = dao.getItrDatasheetNotesForFyOnce(companyId, "FY 2025-26")
        assertEquals(1, persistedNotes.size)
        assertEquals("negative_stock", persistedNotes.first().fieldKey)

        val checklist = computeChecklist(
            input = base,
            extraTxns = listOf(gappedTxn),
            extraBankEntries = listOf(unreconciled),
            extraItems = listOf(negItem),
            notes = persistedNotes
        )

        assertEquals(9, checklist.items.size)
        val byId = checklist.items.associateBy { it.id }
        assertEquals(FyChecklistStatus.NEEDS_ATTENTION, byId["invoice_gaps"]?.status)
        assertEquals(FyChecklistStatus.NEEDS_ATTENTION, byId["unreconciled_bank"]?.status)
        assertEquals(FyChecklistStatus.SKIPPED, byId["negative_stock"]?.status)
        assertEquals(FyChecklistStatus.DONE, byId["party_mismatch"]?.status)
        assertEquals(FyChecklistStatus.DONE, byId["gst_filings"]?.status)
        assertEquals(FyChecklistStatus.DONE, byId["tds_entered"]?.status)
        assertEquals(FyChecklistStatus.DONE, byId["last_backup"]?.status)

        val mar25 = epoch(2026, 3, 25)
        val beforePack = CaPackReminderEngine.computeReminder(emptyList(), 4, mar25)
        assertTrue(beforePack.shouldRemind)
        assertEquals("Prepare your CA Pack", beforePack.title)
        assertEquals("FY 2025-26", beforePack.targetFyCode)

        val log = CaPackLogEntity(
            id = "pack_log_1", companyId = companyId, fyCode = "FY 2025-26",
            lawVersion = Step7B2Constants.LAW_1961,
            fileName = "Vanijya_CA-Pack_FY2025-26_A-K-Traders.zip",
            localPath = "/tmp/test.zip", sizeBytes = 2048L, fileCount = 12, status = "COMPLETED"
        )
        dao.upsertCaPackLog(log)
        val logs = dao.observeCaPackLogs(companyId).first()
        assertEquals(1, logs.size)
        val afterPack = CaPackReminderEngine.computeReminder(logs, 4, mar25)
        assertFalse(afterPack.shouldRemind)
    }

    // ------------------------------------------------------------------------
    // TEST 3: CA Pack ZIP contains every selected file & 00_Index.pdf manifest matches 1:1
    // ------------------------------------------------------------------------
    @Test
    fun testCaPackCompletenessAndIndexMatchesZipExactly() {
        val tempReceipt = File(context.cacheDir, "test_receipt_7b3.txt").apply {
            writeText("Shop Rent Receipt - Rs 60,000")
        }
        val input = buildSampleInput("FY 2025-26", attachmentFile = tempReceipt)
        val outDir = File(context.cacheDir, "ca_pack_test_complete_${System.nanoTime()}").apply { mkdirs() }
        val allSectionIds = Step7B3Constants.ALL_PACK_SECTION_META.map { it.id }.toSet()

        val options = CaPackBuildOptions(
            companyId = companyId,
            fyCode = "FY 2025-26",
            selectedSections = allSectionIds,
            includePdf = true,
            includeExcel = true,
            includeCsv = true,
            includeGstJsonAndExcel = true,
            includeInvoicePdfs = true,
            includeAttachments = true,
            zipPassword = ""
        )

        val result = Step7B3CaPackBuilder.buildPack(
            context = context,
            options = options,
            input = input,
            outputDirOverride = outDir
        )

        assertTrue(result.outputFile.exists())
        assertTrue(result.fileName.startsWith("Vanijya_CA-Pack_FY2025-26_"))
        assertTrue(result.fileName.endsWith(".zip"))

        val zipEntryNames = ZipFile(result.outputFile).use { zf ->
            zf.entries().asSequence().map { it.name }.toSet()
        }

        assertTrue("00_Index.pdf must exist in ZIP", "00_Index.pdf" in zipEntryNames)
        val expectedFromManifest = result.manifest.map { it.zipPath }.toSet() + "00_Index.pdf"
        assertEquals("Index manifest must match ZIP entries 1:1", expectedFromManifest, zipEntryNames)

        allSectionIds.forEach { folder ->
            assertTrue("Expected entries inside $folder", zipEntryNames.any { it.startsWith("$folder/") })
        }
        val indexSpec = Step7B3ItrAndCaPackPdfGenerators.buildCaPackIndexPdfSpec(
            company = input.company,
            setting = input.taxSetting,
            itrReport = result.itrReport,
            checklist = result.checklist,
            manifest = result.manifest,
            stockCostingMethod = input.stockCostingMethod,
            isPasswordProtected = false
        )
        val tocFileRows = indexSpec.rows.filter { it.style.kind != PdfTableRowKind.GROUP_HEADER }
        assertEquals(result.manifest.size, tocFileRows.size)
        assertEquals(
            result.manifest.map { it.zipPath }.toSet(),
            tocFileRows.map { it.exportValues.first() }.toSet()
        )
        tempReceipt.delete()
        outDir.deleteRecursively()
    }

    // ------------------------------------------------------------------------
    // TEST 4: 50,000-document streaming stress test without OOM
    // ------------------------------------------------------------------------
    @Test
    fun testLargeDataset50000DocumentsStreamsWithoutOom() {
        val base = buildSampleInput("FY 2025-26")
        val julDate = epoch(2025, 7, 15)
        val bulkTxns = ArrayList<TxnEntity>(50_000)
        for (i in 1..40_000) {
            bulkTxns.add(
                TxnEntity(
                    id = "s_$i", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
                    docNumber = "INV-$i", txnDate = julDate + (i * 100L),
                    partyId = "p_cust1", partyName = "Customer $i",
                    taxableSubtotalPaise = 10_000_00L, totalTaxPaise = 1_800_00L, grandTotalPaise = 11_800_00L,
                    paidAmountPaise = 11_800_00L, balanceAmountPaise = 0L, status = "Paid"
                )
            )
        }
        for (i in 1..10_000) {
            bulkTxns.add(
                TxnEntity(
                    id = "p_$i", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
                    docNumber = "PB-$i", txnDate = julDate + (i * 100L),
                    partyId = "p_sup1", partyName = "Supplier $i",
                    taxableSubtotalPaise = 5_000_00L, totalTaxPaise = 900_00L, grandTotalPaise = 5_900_00L,
                    paidAmountPaise = 5_900_00L, balanceAmountPaise = 0L, status = "Paid"
                )
            )
        }
        assertEquals(50_000, bulkTxns.size)

        val largeInput = base.copy(transactions = bulkTxns)
        val outDir = File(context.cacheDir, "ca_pack_50k_${System.nanoTime()}").apply { mkdirs() }
        val options = CaPackBuildOptions(
            companyId = companyId,
            fyCode = "FY 2025-26",
            selectedSections = setOf(Step7B3Constants.PACK_SEC_02_SALES_PURCHASE),
            includePdf = true,
            includeExcel = true,
            includeCsv = true,
            includeGstJsonAndExcel = false,
            includeInvoicePdfs = false,
            includeAttachments = false
        )

        val result = Step7B3CaPackBuilder.buildPack(
            context = context,
            options = options,
            input = largeInput,
            outputDirOverride = outDir
        )

        assertTrue(result.outputFile.exists() && result.fileSizeBytes > 50_000L)
        ZipFile(result.outputFile).use { zf ->
            assertNotNull(zf.getEntry("00_Index.pdf"))
            val saleCsvEntry = zf.getEntry("02_Sales_and_Purchases/Sale_Register.csv")
            val purchCsvEntry = zf.getEntry("02_Sales_and_Purchases/Purchase_Register.csv")
            val saleXlsxEntry = zf.getEntry("02_Sales_and_Purchases/Sale_Register.xlsx")
            assertNotNull(saleCsvEntry)
            assertNotNull(purchCsvEntry)
            assertNotNull(saleXlsxEntry)

            val saleLinesCount = zf.getInputStream(saleCsvEntry).bufferedReader().useLines { it.count() }
            val purchLinesCount = zf.getInputStream(purchCsvEntry).bufferedReader().useLines { it.count() }
            assertEquals("Sale_Register.csv must stream header + 40,000 rows", 40_001, saleLinesCount)
            assertEquals("Purchase_Register.csv must stream header + 10,000 rows", 10_001, purchLinesCount)
        }
        outDir.deleteRecursively()
    }

    // ------------------------------------------------------------------------
    // TEST 5: Cancelling mid-build deletes partial ZIP and leaves zero artifacts
    // ------------------------------------------------------------------------
    @Test
    fun testCancellingCaPackRemovesPartialZip() {
        val input = buildSampleInput("FY 2025-26")
        val outDir = File(context.cacheDir, "ca_pack_cancel_${System.nanoTime()}").apply { mkdirs() }
        val cancelFlag = AtomicBoolean(false)
        val callbacks = AtomicInteger(0)

        val options = CaPackBuildOptions(
            companyId = companyId,
            fyCode = "FY 2025-26",
            selectedSections = Step7B3Constants.DEFAULT_SELECTED_PACK_SECTIONS,
            includePdf = true,
            includeExcel = true,
            includeCsv = true
        )

        try {
            Step7B3CaPackBuilder.buildPack(
                context = context,
                options = options,
                input = input,
                outputDirOverride = outDir,
                isCancelled = { cancelFlag.get() },
                onProgress = {
                    if (callbacks.incrementAndGet() >= 3) {
                        cancelFlag.set(true)
                    }
                }
            )
            fail("Expected CaPackCancelledException when build is cancelled mid-way")
        } catch (_: CaPackCancelledException) {
            // Expected!
        }

        val remainingFiles = outDir.listFiles()?.toList().orEmpty()
        assertTrue(
            "Cancelling must delete all partial .part and .zip files; found: ${remainingFiles.map { it.name }}",
            remainingFiles.isEmpty()
        )
        outDir.deleteRecursively()
    }

    // ------------------------------------------------------------------------
    // TEST 6: Password option encrypts ZIP with WinZip AES-256
    // ------------------------------------------------------------------------
    @Test
    fun testPasswordProtectedZipEncryptsContentsAndDecryptsWithCorrectPassword() {
        val input = buildSampleInput("FY 2025-26")
        val outDir = File(context.cacheDir, "ca_pack_aes_${System.nanoTime()}").apply { mkdirs() }
        val password = "VanijyaCA#2026"

        val options = CaPackBuildOptions(
            companyId = companyId,
            fyCode = "FY 2025-26",
            selectedSections = setOf(Step7B3Constants.PACK_SEC_09_INCOME_TAX),
            includePdf = true,
            includeExcel = false,
            includeCsv = true,
            includeGstJsonAndExcel = false,
            zipPassword = password
        )

        val result = Step7B3CaPackBuilder.buildPack(
            context = context,
            options = options,
            input = input,
            outputDirOverride = outDir
        )

        assertTrue(result.isPasswordProtected)
        assertTrue(result.outputFile.exists())

        val rawAscii = String(result.outputFile.readBytes(), StandardCharsets.ISO_8859_1)
        assertFalse("Plaintext ITR content must not appear in encrypted ZIP bytes", rawAscii.contains("ITR DATA SHEET"))
        assertFalse("Plaintext PAN must not appear in encrypted ZIP bytes", rawAscii.contains("ABCDE1234F"))

        var wrongPasswordRejected = false
        try {
            VanijyaAesZipReader.decryptEntry(result.outputFile, "09_Income_Tax/ITR_Data_Sheet.csv", "WrongPassword!")
        } catch (_: SecurityException) {
            wrongPasswordRejected = true
        }
        assertTrue("Wrong password must throw SecurityException", wrongPasswordRejected)

        val decryptedIndex = VanijyaAesZipReader.decryptEntry(result.outputFile, "00_Index.pdf", password)
        assertTrue(String(decryptedIndex, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"))

        val decryptedCsv = VanijyaAesZipReader.decryptEntry(result.outputFile, "09_Income_Tax/ITR_Data_Sheet.csv", password)
        val csvText = String(decryptedCsv, StandardCharsets.UTF_8)
        assertTrue("Decrypted CSV must contain business PAN", csvText.contains("ABCDE1234F"))
        assertTrue("Decrypted CSV must contain 1961 Act heading", csvText.contains("Income-tax Act, 1961"))
        outDir.deleteRecursively()
    }

    // ------------------------------------------------------------------------
    // TEST 7: FY 2025-26 (1961 Act) vs FY 2026-27 (2025 Act) headings & sections
    // ------------------------------------------------------------------------
    @Test
    fun testDualLawFy2025_26VsFy2026_27PackHeadingsAndSections() {
        val outDir = File(context.cacheDir, "ca_pack_dual_law_${System.nanoTime()}").apply { mkdirs() }

        val input2526 = buildSampleInput("FY 2025-26", presumptiveEnabled = true)
        val res2526 = Step7B3CaPackBuilder.buildPack(
            context = context,
            options = CaPackBuildOptions(
                companyId = companyId, fyCode = "FY 2025-26",
                selectedSections = setOf(Step7B3Constants.PACK_SEC_09_INCOME_TAX),
                includePdf = true, includeExcel = false, includeCsv = true, includeGstJsonAndExcel = false
            ),
            input = input2526,
            outputDirOverride = outDir
        )

        val input2627 = buildSampleInput("FY 2026-27", presumptiveEnabled = true)
        val res2627 = Step7B3CaPackBuilder.buildPack(
            context = context,
            options = CaPackBuildOptions(
                companyId = companyId, fyCode = "FY 2026-27",
                selectedSections = setOf(Step7B3Constants.PACK_SEC_09_INCOME_TAX),
                includePdf = true, includeExcel = false, includeCsv = true, includeGstJsonAndExcel = false
            ),
            input = input2627,
            outputDirOverride = outDir
        )

        assertTrue(res2526.fileName.startsWith("Vanijya_CA-Pack_FY2025-26_"))
        assertTrue(res2627.fileName.startsWith("Vanijya_CA-Pack_TaxYear2026-27_"))

        val csv2526 = ZipFile(res2526.outputFile).use { zf ->
            zf.getInputStream(zf.getEntry("09_Income_Tax/ITR_Data_Sheet.csv")).bufferedReader().readText()
        }
        assertTrue("FY 2025-26 must cite Income-tax Act, 1961", csv2526.contains("Income-tax Act, 1961"))
        assertTrue("FY 2025-26 must show AY 2026-27", csv2526.contains("FY 2025-26, AY 2026-27"))
        assertTrue("FY 2025-26 must cite Section 44AD", csv2526.contains("44AD"))
        assertTrue("FY 2025-26 must cite Section 32", csv2526.contains("Section 32"))
        assertFalse("FY 2025-26 must NEVER mention Income-tax Act, 2025", csv2526.contains("Income-tax Act, 2025"))

        val csv2627 = ZipFile(res2627.outputFile).use { zf ->
            zf.getInputStream(zf.getEntry("09_Income_Tax/ITR_Data_Sheet.csv")).bufferedReader().readText()
        }
        assertTrue("FY 2026-27 must cite Income-tax Act, 2025", csv2627.contains("Income-tax Act, 2025"))
        assertTrue("FY 2026-27 must show Tax Year 2026-27", csv2627.contains("Tax Year 2026-27"))
        assertTrue("FY 2026-27 must cite Section 58", csv2627.contains("Section 58"))
        assertTrue("FY 2026-27 must cite Section 33", csv2627.contains("Section 33"))
        assertFalse("FY 2026-27 must NEVER mention Income-tax Act, 1961", csv2627.contains("Income-tax Act, 1961"))

        outDir.deleteRecursively()
    }

    // ------------------------------------------------------------------------
    // TEST 8: Compose UI E2E — Build a small pack and share it
    // ------------------------------------------------------------------------
    @Test
    fun testComposeUiBuildsSmallPackShowsSuccessSheetAndShares() {
        // Clear FileProvider's static sCache so Robolectric's per-test filesDir is resolved freshly in multi-class JVM runs
        runCatching {
            val cacheField = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            cacheField.isAccessible = true
            (cacheField.get(null) as? MutableMap<*, *>)?.clear()
        }
        val input = buildSampleInput("FY 2025-26")
        val checklist = computeChecklist(input)
        val outDir = File(context.filesDir, "exports/ca_packs").apply { mkdirs() }

        var progressState by mutableStateOf(CaPackBuildProgress())
        var historyLogs by mutableStateOf<List<CaPackLogEntity>>(emptyList())

        composeTestRule.setContent {
            val snackbar = rememberVanijyaSnackbarController()
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                Surface(color = MaterialTheme.colorScheme.background) {
                    CaPackBuilderScreen(
                        selectedFy = "FY 2025-26",
                        fyOptions = listOf("FY 2026-27", "FY 2025-26"),
                        onFyChange = {},
                        checklist = checklist,
                        data = TaxScreenData(
                            activeCompany = input.company,
                            caPackLogs = historyLogs,
                            caPackProgress = progressState
                        ),
                        callbacks = TaxScreenCallbacks(
                            onStartCaPackBuild = { opts ->
                                val built = Step7B3CaPackBuilder.buildPack(
                                    context = context,
                                    options = opts.copy(
                                        selectedSections = setOf(Step7B3Constants.PACK_SEC_09_INCOME_TAX),
                                        includePdf = true,
                                        includeExcel = false,
                                        includeCsv = true,
                                        includeGstJsonAndExcel = false
                                    ),
                                    input = input,
                                    outputDirOverride = outDir
                                )
                                historyLogs = listOf(
                                    CaPackLogEntity(
                                        id = built.buildId, companyId = companyId, fyCode = built.fyCode,
                                        lawVersion = built.lawVersion, fileName = built.fileName,
                                        localPath = built.outputFile.absolutePath,
                                        sizeBytes = built.fileSizeBytes, fileCount = built.totalFilesCount,
                                        isPasswordProtected = built.isPasswordProtected
                                    )
                                )
                                progressState = CaPackBuildProgress(
                                    phase = CaPackBuildPhase.COMPLETED,
                                    fyCode = built.fyCode,
                                    percent = 100,
                                    outputFilePath = built.outputFile.absolutePath,
                                    outputFileName = built.fileName,
                                    outputSizeBytes = built.fileSizeBytes,
                                    isPasswordProtected = built.isPasswordProtected
                                )
                            },
                            onResetCaPackProgress = {
                                progressState = CaPackBuildProgress()
                            }
                        ),
                        snackbar = snackbar,
                        onOpenChecklist = {},
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ca_pack_builder_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ca_pack_build_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("ca_pack_success_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ca_pack_share_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        val shadowApp = shadowOf(context as Application)
        val startedIntent: Intent? = shadowApp.nextStartedActivity
        assertNotNull("Clicking Share ZIP must launch a share intent", startedIntent)
        assertEquals(Intent.ACTION_CHOOSER, startedIntent?.action)

        composeTestRule.onNodeWithTag("ca_pack_success_done_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, historyLogs.size)
        File(historyLogs.first().localPath).delete()
    }

    // ------------------------------------------------------------------------
    // TEST 9: 9 Screenshot Captures — Checklist, Builder & Progress in Light/Dark/AMOLED @ 1.3x
    // ------------------------------------------------------------------------
    @Test
    fun testStep7B3ScreenshotsLightDarkAmoledAt130FontScale() {
        val input = buildSampleInput("FY 2025-26")
        val unreconciled = input.bankEntries.first().copy(id = "be_unrec_ss", reconciliationStatus = "PENDING")
        val checklist = computeChecklist(input, extraBankEntries = listOf(unreconciled))
        val sampleHistory = listOf(
            CaPackLogEntity(
                id = "hist_ss_1", companyId = companyId, fyCode = "FY 2025-26",
                lawVersion = Step7B2Constants.LAW_1961,
                fileName = "Vanijya_CA-Pack_FY2025-26_A-K-Traders.zip",
                localPath = "/tmp/sample.zip", sizeBytes = 4_850_000L,
                fileCount = 38, isPasswordProtected = true
            )
        )
        val runningProgress = CaPackBuildProgress(
            phase = CaPackBuildPhase.RUNNING,
            fyCode = "FY 2025-26",
            currentMessage = "Streaming 04_Parties (Debtors & Creditors)...",
            percent = 48,
            steps = listOf(
                CaPackProgressStep("01_Financial_Statements", "01 Financial Statements", CaPackStepStatus.DONE, "P&L, BS, TB & Cash Flow"),
                CaPackProgressStep("02_Sales_and_Purchases", "02 Sales & Purchases", CaPackStepStatus.DONE, "1,240 invoices streamed"),
                CaPackProgressStep("03_GST", "03 GST Returns & HSN", CaPackStepStatus.DONE, "GSTR-1, 3B, JSON & Excel"),
                CaPackProgressStep("04_Parties", "04 Parties & Ledgers", CaPackStepStatus.RUNNING, "Writing Debtors & Creditors"),
                CaPackProgressStep("05_Stock", "05 Stock Valuation", CaPackStepStatus.PENDING),
                CaPackProgressStep("09_Income_Tax", "09 Income Tax & ITR", CaPackStepStatus.PENDING),
                CaPackProgressStep("00_Index.pdf", "00 Master Index PDF", CaPackStepStatus.PENDING)
            )
        )

        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var screenMode by mutableStateOf("CHECKLIST")
        var rootViewRef: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            val snackbar = rememberVanijyaSnackbarController()
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    Surface(color = MaterialTheme.colorScheme.background) {
                        when (screenMode) {
                            "CHECKLIST" -> FyEndChecklistScreen(
                                report = checklist,
                                data = TaxScreenData(activeCompany = input.company),
                                callbacks = TaxScreenCallbacks(),
                                snackbar = snackbar,
                                onOpenTargetRoute = {},
                                onContinueToBuilder = {},
                                onBack = {}
                            )
                            "BUILDER" -> CaPackBuilderScreen(
                                selectedFy = "FY 2025-26",
                                fyOptions = listOf("FY 2026-27", "FY 2025-26"),
                                onFyChange = {},
                                checklist = checklist,
                                data = TaxScreenData(
                                    activeCompany = input.company,
                                    caPackLogs = sampleHistory,
                                    caPackProgress = CaPackBuildProgress()
                                ),
                                callbacks = TaxScreenCallbacks(),
                                snackbar = snackbar,
                                onOpenChecklist = {},
                                onBack = {}
                            )
                            else -> CaPackProgressScreen(
                                progress = runningProgress,
                                onCancel = {},
                                onBack = {}
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val outDir = File("build/outputs/step7b3_screenshots").apply { mkdirs() }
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
        val screens = listOf(
            "CHECKLIST" to "fy_checklist",
            "BUILDER" to "ca_pack_builder",
            "PROGRESS" to "ca_pack_progress"
        )

        val expectedFiles = mutableListOf<String>()
        screens.forEach { (modeKey, filePrefix) ->
            screenMode = modeKey
            themes.forEach { (theme, suffix) ->
                activeTheme = theme
                composeTestRule.waitForIdle()
                val fname = "${filePrefix}_${suffix}_130.png"
                capturePng(fname)
                expectedFiles += fname
            }
        }

        assertEquals(9, expectedFiles.size)
        expectedFiles.forEach { name ->
            val f = File(outDir, name)
            assertTrue("Screenshot $name must exist and be non-empty", f.exists() && f.length() > 1_000L)
        }
    }
}
