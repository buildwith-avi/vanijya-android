package com.example.core.model

import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AssetBlockEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CaPackLogEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.DepreciationEntryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.ItemEntity
import com.example.core.database.ItrDatasheetNoteEntity
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.TaxInstalmentDateEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TaxSlabEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TxnEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// STEP 7B-3: ITR DATA SHEET, FY-END CHECKLIST & CA PACK PURE-KOTLIN ENGINES
// - Strictly integer paise (Long) via Money; zero UI math; zero network calls.
// - Reuses Step 7B-1 & Step 7B-2 engines so ITR Data Sheet figures ALWAYS equal
//   underlying financial statements, presumptive, depreciation, TDS & GST reports.
// - Never mixes Income-tax Act, 1961 (up to FY 2025-26) and Income-tax Act, 2025
//   (Tax Year 2026-27 onward) in any single data sheet or CA Pack.
// ============================================================================

object Step7B3Constants {
    const val SEC_GENERAL_INFO = "GENERAL_INFO"
    const val SEC_BALANCE_SHEET = "BALANCE_SHEET"
    const val SEC_PROFIT_AND_LOSS = "PROFIT_AND_LOSS"
    const val SEC_PRESUMPTIVE_INCOME = "PRESUMPTIVE_INCOME"
    const val SEC_DEPRECIATION_SUMMARY = "DEPRECIATION_SUMMARY"
    const val SEC_GST_TURNOVER = "GST_TURNOVER"
    const val SEC_TDS_TCS_CREDITS = "TDS_TCS_CREDITS"
    const val SEC_ADVANCE_TAX_CHALLANS = "ADVANCE_TAX_CHALLANS"
    const val SEC_OTHER_INCOME = "OTHER_INCOME"
    const val SEC_BANK_ACCOUNTS = "BANK_ACCOUNTS"
    const val SEC_CHECKLIST_SKIP = "CHECKLIST_SKIP"

    const val SOURCE_BOOKS = "BOOKS"
    const val SOURCE_MANUAL = "MANUAL"

    // CA Pack ZIP Folder IDs (ordered 01..11; 00_Index.pdf always included)
    const val PACK_SEC_01_FINANCIAL = "01_Financial_Statements"
    const val PACK_SEC_02_SALES_PURCHASE = "02_Sales_and_Purchases"
    const val PACK_SEC_03_GST = "03_GST"
    const val PACK_SEC_04_PARTIES = "04_Parties"
    const val PACK_SEC_05_STOCK = "05_Stock"
    const val PACK_SEC_06_CASH_BANK = "06_Cash_and_Bank"
    const val PACK_SEC_07_EXPENSES_INCOME = "07_Expenses_and_Income"
    const val PACK_SEC_08_PAYROLL = "08_Payroll"
    const val PACK_SEC_09_INCOME_TAX = "09_Income_Tax"
    const val PACK_SEC_10_INVOICES = "10_Invoices"
    const val PACK_SEC_11_ATTACHMENTS = "11_Attachments"

    val DEFAULT_SELECTED_PACK_SECTIONS: Set<String> = linkedSetOf(
        PACK_SEC_01_FINANCIAL,
        PACK_SEC_02_SALES_PURCHASE,
        PACK_SEC_03_GST,
        PACK_SEC_04_PARTIES,
        PACK_SEC_05_STOCK,
        PACK_SEC_06_CASH_BANK,
        PACK_SEC_07_EXPENSES_INCOME,
        PACK_SEC_08_PAYROLL,
        PACK_SEC_09_INCOME_TAX
    )

    val ALL_PACK_SECTION_META: List<CaPackSectionMeta> = listOf(
        CaPackSectionMeta(PACK_SEC_01_FINANCIAL, "01. Financial Statements", "Profit & Loss, Balance Sheet, Trial Balance, Cash Flow", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_02_SALES_PURCHASE, "02. Sales and Purchases", "Sale & Purchase Registers, Summaries, Sale Returns", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_03_GST, "03. GST Compliance", "GSTR-1, GSTR-3B, HSN Summary, GST Registers, 2B Reco, Filing Status & JSON", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_04_PARTIES, "04. Parties", "Year-End Sundry Debtors & Creditors Lists, Party Ledger Summary", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_05_STOCK, "05. Stock & Valuation", "Year-End Stock Valuation Summary & Movement Ledger", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_06_CASH_BANK, "06. Cash and Bank", "Cash Book, Bank Statements, Bank Reconciliation, Loans Summary", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_07_EXPENSES_INCOME, "07. Expenses and Income", "Expense Register, Category Breakdown & Other Income", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_08_PAYROLL, "08. Payroll", "Salary Register, Advance Ledger, PF/ESI/PT & Employee Annual Summary", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_09_INCOME_TAX, "09. Income Tax", "ITR Data Sheet, Presumptive, Depreciation, TDS/TCS, Advance Tax, GST Reco & Capital", defaultOn = true),
        CaPackSectionMeta(PACK_SEC_10_INVOICES, "10. Invoice & Bill PDFs (Optional)", "Month-wise sub-folders of Sales & Purchase PDFs for the FY", defaultOn = false),
        CaPackSectionMeta(PACK_SEC_11_ATTACHMENTS, "11. Attachments (Optional)", "Expense receipts, bills & local document attachments", defaultOn = false)
    )

    fun buildCaPackFileName(fyCode: String, businessName: String): String {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val fyToken = if (ctx.lawVersion == Step7B2Constants.LAW_2025) {
            // Tax Year 2026-27 -> TaxYear2026-27
            val years = fyCode.replace("FY", "", ignoreCase = true).trim().replace(" ", "")
            "TaxYear$years"
        } else {
            // FY 2025-26 -> FY2025-26
            fyCode.replace(" ", "")
        }
        val cleanBiz = businessName.trim()
            .replace(Regex("[^A-Za-z0-9]+"), "-")
            .trim('-')
            .take(32)
            .ifBlank { "Business" }
        return "Vanijya_CA-Pack_${fyToken}_${cleanBiz}.zip"
    }
}

data class CaPackSectionMeta(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultOn: Boolean
)

// ============================================================================
// 1. ITR DATA SHEET MODELS & ENGINE
// ============================================================================

data class ItrFieldRow(
    val sectionKey: String,
    val fieldKey: String,
    val label: String,
    val booksAmountPaise: Long? = null,
    val effectiveAmountPaise: Long? = null,
    val displayValue: String,
    val sourceType: String = Step7B3Constants.SOURCE_BOOKS, // BOOKS | MANUAL
    val sourceDetail: String = "",
    val note: String = "",
    val isAmountField: Boolean = booksAmountPaise != null
)

data class ItrSectionCard(
    val sectionKey: String,
    val order: Int,
    val title: String,
    val headlineLabel: String,
    val headlineValue: String,
    val sourceSummary: String,
    val hasManualOverride: Boolean,
    val drillDownTarget: String, // "TAX_DETAILS" | "REPORT_BS" | "REPORT_PNL" | "PRESUMPTIVE" | "ASSETS" | "GST_RECO" | "TDS_TCS" | "ADVANCE_TAX" | "OTHER_DATA"
    val fields: List<ItrFieldRow>
)

data class ItrFormHint(
    val suggestedFormTitle: String,
    val formCategory: String, // PRESUMPTIVE_SIMPLE | FULL_BUSINESS | PARTNERSHIP_LLP | CORPORATE
    val rationale: String,
    val lawActName: String,
    val disclaimer: String = "Hint only — not tax advice. ${Step7B2Constants.TAX_DISCLAIMER_NOTE}."
)

data class ItrDataSheetReport(
    val lawContext: ResolvedTaxLawContext,
    val formHint: ItrFormHint,
    val sections: List<ItrSectionCard>,
    // Exact underlying parity values for verification & CA Pack index
    val pnlReport: ProfitAndLossReport,
    val balanceSheet: BalanceSheetReport,
    val presumptiveReport: PresumptiveTaxReport,
    val depreciationReport: DepreciationScheduleReport,
    val advanceTaxReport: AdvanceTaxEstimateReport,
    val otherItrReport: OtherItrDataReport,
    val gstRecoReport: GstTurnoverReconciliationReport
)

object ItrDataSheetEngine {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)

    fun computeFormHint(
        ctx: ResolvedTaxLawContext,
        setting: TaxSettingEntity,
        presumptiveReport: PresumptiveTaxReport
    ): ItrFormHint {
        val is2025Act = ctx.lawVersion == Step7B2Constants.LAW_2025
        return when (setting.constitution) {
            Step7B2Constants.CONST_COMPANY -> ItrFormHint(
                suggestedFormTitle = if (is2025Act) "Corporate Return Form (verify notified Tax Year form)" else "ITR-6 (Company Return)",
                formCategory = "CORPORATE",
                rationale = "Entity constitution is set to Company (${ctx.periodHeading}). Full audited Balance Sheet, P&L and depreciation schedules generally apply.",
                lawActName = ctx.actDisplayName
            )
            Step7B2Constants.CONST_LLP -> ItrFormHint(
                suggestedFormTitle = if (is2025Act) "Firm / LLP Business Return Form (verify notified Tax Year form)" else "ITR-5 (LLP / Partnership Return)",
                formCategory = "PARTNERSHIP_LLP",
                rationale = "LLPs are generally excluded from presumptive schemes and file the full partnership/LLP return with books of account.",
                lawActName = ctx.actDisplayName
            )
            Step7B2Constants.CONST_PARTNERSHIP -> {
                if (setting.presumptiveEnabled && presumptiveReport.isEligibleByTurnover && !presumptiveReport.showLowProfitWarning) {
                    ItrFormHint(
                        suggestedFormTitle = if (is2025Act) "Simpler Presumptive Firm Form (${presumptiveReport.activeSectionRef} — verify notified form)" else "ITR-4 (Sugam) — Presumptive Firm (${presumptiveReport.activeSectionRef})",
                        formCategory = "PRESUMPTIVE_SIMPLE",
                        rationale = "Partnership firm has opted for ${presumptiveReport.activeSectionRef} and is within turnover limits without low-profit audit triggers.",
                        lawActName = ctx.actDisplayName
                    )
                } else {
                    ItrFormHint(
                        suggestedFormTitle = if (is2025Act) "Full Partnership Firm Return Form (verify notified Tax Year form)" else "ITR-5 (Partnership Firm — Full Books)",
                        formCategory = "PARTNERSHIP_LLP",
                        rationale = if (setting.presumptiveEnabled) "Presumptive limit exceeded or books profit is lower than presumptive; full books return typically applies." else "Regular books of account chosen for Partnership Firm.",
                        lawActName = ctx.actDisplayName
                    )
                }
            }
            else -> {
                // Individual / Proprietor
                if (setting.presumptiveEnabled && presumptiveReport.isEligibleByTurnover && !presumptiveReport.showLowProfitWarning) {
                    ItrFormHint(
                        suggestedFormTitle = if (is2025Act) "Simpler Presumptive Individual Form (${presumptiveReport.activeSectionRef} — verify notified form)" else "ITR-4 (Sugam) — Presumptive Business/Profession (${presumptiveReport.activeSectionRef})",
                        formCategory = "PRESUMPTIVE_SIMPLE",
                        rationale = "Proprietor opted for ${presumptiveReport.activeSectionRef}, turnover is within applicable limit (${fmtRupee(presumptiveReport.applicableTurnoverLimitPaise)}), and declared profit meets presumptive rate.",
                        lawActName = ctx.actDisplayName
                    )
                } else {
                    ItrFormHint(
                        suggestedFormTitle = if (is2025Act) "Full Business Income Individual Form (verify notified Tax Year form)" else "ITR-3 (Full Business & Profession Return)",
                        formCategory = "FULL_BUSINESS",
                        rationale = when {
                            setting.presumptiveEnabled && !presumptiveReport.isEligibleByTurnover -> "Turnover exceeds the applicable presumptive limit; full Balance Sheet and P&L return generally applies."
                            setting.presumptiveEnabled && presumptiveReport.showLowProfitWarning -> "Books profit is below presumptive profit; full books return and possible ${presumptiveReport.booksAuditSectionRef} check apply."
                            else -> "Regular books of account (Balance Sheet + Profit & Loss) selected for Individual / Proprietor."
                        },
                        lawActName = ctx.actDisplayName
                    )
                }
            }
        }
    }

    fun compute(
        fyCode: String,
        company: CompanyEntity?,
        setting: TaxSettingEntity,
        lawMaps: List<LawSectionMapEntity>,
        assetBlocks: List<AssetBlockEntity>,
        fixedAssets: List<FixedAssetEntity>,
        depreciationEntries: List<DepreciationEntryEntity>,
        tdsEntries: List<TdsEntryEntity>,
        tcsEntries: List<TcsEntryEntity>,
        advanceTaxPayments: List<AdvanceTaxPaymentEntity>,
        taxSlabs: List<TaxSlabEntity>,
        taxInstalmentDates: List<TaxInstalmentDateEntity>,
        transactions: List<TxnEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        otherIncomes: List<OtherIncomeEntity>,
        parties: List<PartyEntity>,
        items: List<ItemEntity>,
        stockCostLayers: List<StockCostLayerEntity>,
        bankAccounts: List<BankAccountEntity>,
        cashEntries: List<CashEntryEntity>,
        bankEntries: List<BankEntryEntity>,
        loans: List<LoanEntity>,
        loanSchedules: List<LoanScheduleEntity>,
        payrollLines: List<PayrollLineEntity>,
        advanceLoans: List<AdvanceLoanEntity>,
        openingBalances: List<OpeningBalanceEntity>,
        capitalEntries: List<CapitalEntryEntity>,
        accountHeadMappings: List<AccountHeadMappingEntity>,
        gstReturnSnapshots: List<GstReturnSnapshotEntity>,
        datasheetNotes: List<ItrDatasheetNoteEntity> = emptyList(),
        stockCostingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
        fyStartMonth: Int = 4
    ): ItrDataSheetReport {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val fyWindow = FinancialYearRangeHelper.resolveRange("This FY", fyCode, fyStartMonth)
        val resolvedBlocks = assetBlocks.ifEmpty { Step7B2Constants.defaultAssetBlocks(company?.id.orEmpty().ifBlank { "default" }) }
        val resolvedMaps = lawMaps.ifEmpty { Step7B2Constants.defaultLawSectionMaps(company?.id.orEmpty().ifBlank { "default" }) }

        // 1. Underlying authoritative reports (guaranteed 1:1 parity!)
        val pnl = FinancialStatementsEngine.computeProfitAndLoss(
            window = fyWindow,
            fyStartMonth = fyStartMonth,
            costingMethod = stockCostingMethod,
            includeDepreciation = true,
            compareWithPrevious = false,
            transactions = transactions,
            expenses = expenses,
            otherIncomes = otherIncomes,
            items = items,
            costLayers = stockCostLayers,
            payrollLines = payrollLines,
            openingBalances = openingBalances,
            accountMappings = accountHeadMappings,
            fixedAssets = fixedAssets,
            assetBlocks = resolvedBlocks,
            taxSetting = setting
        )
        val bs = FinancialStatementsEngine.computeBalanceSheet(
            fyCode = fyCode,
            asOfDateMs = fyWindow.endMs,
            fyStartMonth = fyStartMonth,
            costingMethod = stockCostingMethod,
            includeDepreciation = true,
            openingBalances = openingBalances,
            capitalEntries = capitalEntries,
            transactions = transactions,
            payments = payments,
            expenses = expenses,
            otherIncomes = otherIncomes,
            parties = parties,
            items = items,
            costLayers = stockCostLayers,
            bankAccounts = bankAccounts,
            cashEntries = cashEntries,
            bankEntries = bankEntries,
            loans = loans,
            payrollLines = payrollLines,
            advanceLoans = advanceLoans,
            accountMappings = accountHeadMappings,
            fixedAssets = fixedAssets,
            assetBlocks = resolvedBlocks,
            taxSetting = setting
        )
        val presumptive = PresumptiveTaxCalculator.calculate(
            fyCode = fyCode,
            setting = setting,
            lawMaps = resolvedMaps,
            transactions = transactions,
            payments = payments,
            booksNetProfitPaise = pnl.netProfitPaise,
            fyStartMonth = fyStartMonth
        )
        val depreciation = DepreciationScheduleEngine.computeSchedule(
            fyCode = fyCode,
            blocks = resolvedBlocks,
            assets = fixedAssets,
            savedOverrides = depreciationEntries,
            lawMaps = resolvedMaps,
            halfYearDaysDefault = setting.depreciationHalfYearDays,
            useTaxDepreciationInPnl = setting.useTaxDepreciationInPnl,
            fyStartMonth = fyStartMonth
        )
        val fyTds = tdsEntries.filter { !it.isDeleted && it.fyCode == fyCode }
        val fyTcs = tcsEntries.filter { !it.isDeleted && it.fyCode == fyCode }
        val tdsRecvPaise = fyTds.filter { it.direction == Step7B2Constants.TDS_RECEIVABLE }.sumOf { it.tdsAmountPaise }
        val tdsRecv26AsPaise = fyTds.filter { it.direction == Step7B2Constants.TDS_RECEIVABLE && it.form26asAisAmountPaise >= 0L }.sumOf { it.form26asAisAmountPaise }
        val tdsPayablePaise = fyTds.filter { it.direction == Step7B2Constants.TDS_PAYABLE }.sumOf { it.tdsAmountPaise }
        val tdsDepositedPaise = fyTds.filter { it.direction == Step7B2Constants.TDS_PAYABLE && it.status.equals("DEPOSITED", ignoreCase = true) }.sumOf { it.tdsAmountPaise }
        val tcsCollectedPaise = fyTcs.filter { it.direction == Step7B2Constants.TCS_COLLECTED }.sumOf { it.tcsAmountPaise }
        val tcsPaidCreditPaise = fyTcs.filter { it.direction == Step7B2Constants.TCS_PAID }.sumOf { it.tcsAmountPaise }

        val estimatedBizIncome = if (setting.presumptiveEnabled) {
            presumptive.presumptiveProfitPaise
        } else {
            pnl.netProfitPaise.coerceAtLeast(0L)
        }
        val advanceTax = AdvanceTaxEstimator.calculate(
            fyCode = fyCode,
            setting = setting,
            slabs = taxSlabs,
            instalmentDates = taxInstalmentDates,
            lawMaps = resolvedMaps,
            payments = advanceTaxPayments,
            tdsReceivablePaise = tdsRecvPaise,
            tcsPaidCreditPaise = tcsPaidCreditPaise,
            businessIncomePaise = estimatedBizIncome
        )
        val otherItr = OtherTaxDataAndGstRecoEngine.computeOtherItrData(
            fyCode = fyCode,
            openingBalances = openingBalances,
            capitalEntries = capitalEntries,
            advanceTaxPayments = advanceTaxPayments,
            loans = loans,
            loanSchedules = loanSchedules,
            bankAccounts = bankAccounts,
            bankEntries = bankEntries,
            booksNetProfitPaise = pnl.netProfitPaise,
            fyStartMonth = fyStartMonth
        )
        val gstReco = OtherTaxDataAndGstRecoEngine.computeGstTurnoverReconciliation(
            fyCode = fyCode,
            transactions = transactions,
            gstSnapshots = gstReturnSnapshots,
            userNotes = setting.gstRecoNotes,
            fyStartMonth = fyStartMonth
        )

        val notesByKey = datasheetNotes
            .filter { !it.isDeleted && it.fyCode == fyCode }
            .associateBy { "${it.sectionKey}:${it.fieldKey}" }

        fun amountField(
            secKey: String,
            fieldKey: String,
            label: String,
            booksPaise: Long,
            booksSource: String
        ): ItrFieldRow {
            val saved = notesByKey["$secKey:$fieldKey"]
            return if (saved != null && saved.hasOverrideAmount) {
                ItrFieldRow(
                    sectionKey = secKey,
                    fieldKey = fieldKey,
                    label = label,
                    booksAmountPaise = booksPaise,
                    effectiveAmountPaise = saved.overrideAmountPaise,
                    displayValue = fmtRupee(saved.overrideAmountPaise),
                    sourceType = Step7B3Constants.SOURCE_MANUAL,
                    sourceDetail = "Manual override (Books: ${fmtRupee(booksPaise)})",
                    note = saved.note,
                    isAmountField = true
                )
            } else {
                ItrFieldRow(
                    sectionKey = secKey,
                    fieldKey = fieldKey,
                    label = label,
                    booksAmountPaise = booksPaise,
                    effectiveAmountPaise = booksPaise,
                    displayValue = fmtRupee(booksPaise),
                    sourceType = Step7B3Constants.SOURCE_BOOKS,
                    sourceDetail = booksSource,
                    note = saved?.note.orEmpty(),
                    isAmountField = true
                )
            }
        }

        fun textField(
            secKey: String,
            fieldKey: String,
            label: String,
            booksText: String,
            booksSource: String
        ): ItrFieldRow {
            val saved = notesByKey["$secKey:$fieldKey"]
            return if (saved != null && saved.overrideText.isNotBlank()) {
                ItrFieldRow(
                    sectionKey = secKey,
                    fieldKey = fieldKey,
                    label = label,
                    booksAmountPaise = null,
                    effectiveAmountPaise = null,
                    displayValue = saved.overrideText,
                    sourceType = Step7B3Constants.SOURCE_MANUAL,
                    sourceDetail = "Manual override (Books: $booksText)",
                    note = saved.note,
                    isAmountField = false
                )
            } else {
                ItrFieldRow(
                    sectionKey = secKey,
                    fieldKey = fieldKey,
                    label = label,
                    booksAmountPaise = null,
                    effectiveAmountPaise = null,
                    displayValue = booksText.ifBlank { "Not entered" },
                    sourceType = Step7B3Constants.SOURCE_BOOKS,
                    sourceDetail = booksSource,
                    note = saved?.note.orEmpty(),
                    isAmountField = false
                )
            }
        }

        val panCheck = PanValidator.validate(setting.pan.ifBlank { company?.pan.orEmpty() })
        val panDisplay = if (panCheck.isValid) "${panCheck.normalizedPan} (${panCheck.holderTypeHint})" else setting.pan.ifBlank { company?.pan.orEmpty() }.ifBlank { "Not entered" }
        val constitutionLabel = when (setting.constitution) {
            Step7B2Constants.CONST_PARTNERSHIP -> "Partnership Firm"
            Step7B2Constants.CONST_LLP -> "LLP"
            Step7B2Constants.CONST_COMPANY -> "Company"
            else -> "Individual / Proprietor"
        }

        // Section 1: General Information
        val sec1Fields = listOf(
            textField(Step7B3Constants.SEC_GENERAL_INFO, "legal_name", "Legal / Assessee Name", company?.legalName?.ifBlank { company.businessName } ?: "Business", "Company Profile"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "owner_name", "Proprietor / Authorised Signatory", company?.ownerName.orEmpty(), "Company Profile"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "pan", "PAN", panDisplay, "Tax Details / Company Profile"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "constitution", "Constitution & Regime", "$constitutionLabel • ${setting.taxRegime} Regime", "Tax Details (${ctx.periodHeading})"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "business_name", "Business Trade Name & Nature", "${company?.businessName.orEmpty()} (${setting.natureOfBusiness})", "Company Profile & Tax Details"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "gstin", "GSTIN", company?.gstin.orEmpty().ifBlank { "Unregistered / Non-GST" }, "Company / GST Details"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "address", "Business Address", company?.address.orEmpty(), "Company Profile"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "contact", "Phone & Email", listOfNotNull(company?.phone?.takeIf { it.isNotBlank() }, company?.email?.takeIf { it.isNotBlank() }).joinToString(" • "), "Company Profile"),
            textField(Step7B3Constants.SEC_GENERAL_INFO, "law_period", "Applicable Law & Period", "${ctx.actDisplayName} • ${ctx.periodHeading}", "Law Version Resolver")
        )

        // Section 2: Balance Sheet Summary
        val sec2Fields = listOf(
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "opening_capital", "Opening Capital", bs.openingCapitalPaise, "Opening Balances (${fyCode})"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "closing_capital", "Closing Capital (incl. Profit less Drawings)", bs.closingCapitalPaise, "Balance Sheet — Equity"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "loans_taken", "Loans Taken (Secured & Unsecured)", bs.loansTakenPaise, "Loans Module & Opening Balances"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "sundry_creditors", "Sundry Creditors", bs.sundryCreditorsPaise, "Parties — Payables"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "other_liabilities", "Other Liabilities (GST Payable, Advances, Salaries)", bs.gstPayablePaise + bs.customerAdvancesPaise + bs.outstandingSalariesPaise + bs.otherLiabilitiesPaise, "Balance Sheet — Liabilities"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "fixed_assets_net", "Fixed Assets (Net Block / Closing WDV)", bs.fixedAssetsNetPaise, "Fixed Asset Register (${if (setting.useTaxDepreciationInPnl) "Tax WDV" else "Book WDV"})"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "closing_stock", "Closing Stock (${stockCostingMethod.name})", bs.closingStockPaise, "Stock Valuation Engine"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "sundry_debtors", "Sundry Debtors", bs.sundryDebtorsPaise, "Parties — Receivables"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "cash_and_bank", "Cash in Hand & Bank Balances", bs.cashInHandPaise + bs.bankBalancesTotalPaise, "Cash Book + Bank Accounts"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "other_assets", "Other Assets (Loans Given, Advances, GST ITC)", bs.loansGivenPaise + bs.advancesPaidPaise + bs.gstInputCreditPaise + bs.otherAssetsPaise, "Balance Sheet — Assets"),
            amountField(Step7B3Constants.SEC_BALANCE_SHEET, "bs_difference", "Balance Sheet Check Difference", bs.differencePaise, if (bs.isBalanced) "Balanced (Assets == Liabilities + Equity)" else "Opening Balance Difference — Review")
        )

        // Section 3: Profit and Loss Summary (with top expense heads)
        val expenseByHeadFields = pnl.indirectExpenseLines
            .filter { !it.isSubtotal }
            .sortedByDescending { it.amountPaise }
            .take(8)
            .mapIndexed { idx, row ->
                amountField(
                    Step7B3Constants.SEC_PROFIT_AND_LOSS,
                    "exp_head_$idx",
                    "Expense — ${row.label}",
                    row.amountPaise,
                    "Profit & Loss (Indirect Expenses)"
                )
            }
        val sec3Fields = buildList {
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "net_turnover", "Net Turnover / Sales (less Returns)", pnl.netSalesPaise, "Profit & Loss — Trading"))
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "cogs", "Cost of Goods Sold (COGS)", pnl.cogsPaise, "Opening Stock + Purchases − Closing Stock"))
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "gross_profit", "Gross Profit", pnl.grossProfitPaise, "Profit & Loss — Trading"))
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "direct_expenses", "Direct Expenses", pnl.directExpensesPaise, "Expenses mapped to Direct Expense"))
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "indirect_expenses", "Total Indirect Expenses (incl. Payroll)", pnl.totalIndirectExpensesPaise, "Expenses + Payroll Runs"))
            addAll(expenseByHeadFields)
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "depreciation", "Depreciation (${if (setting.useTaxDepreciationInPnl) "Tax WDV" else "Book"})", pnl.depreciationPaise, "Fixed Assets & Depreciation"))
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "other_income_pnl", "Other Operating / Misc Income", pnl.otherIncomePaise, "Other Income Ledger"))
            add(amountField(Step7B3Constants.SEC_PROFIT_AND_LOSS, "net_profit", "Net Profit as per Books", pnl.netProfitPaise, "Profit & Loss Statement"))
        }

        // Section 4: Presumptive Income
        val sec4Fields = listOf(
            textField(Step7B3Constants.SEC_PRESUMPTIVE_INCOME, "pres_opted", "Presumptive Election", if (setting.presumptiveEnabled) "Opted (${presumptive.activeSectionRef})" else "Not opted (Regular Books)", "Tax Details"),
            amountField(Step7B3Constants.SEC_PRESUMPTIVE_INCOME, "pres_turnover", "Turnover Considered (GST ${if (setting.includeGstInTurnover) "Included" else "Excluded"})", presumptive.effectiveTurnoverPaise, "Presumptive Helper — Sales"),
            amountField(Step7B3Constants.SEC_PRESUMPTIVE_INCOME, "pres_digital", "Digital / Banking Turnover", presumptive.digitalTurnoverPaise, "Payment Modes (Bank/UPI/Card/Cheque)"),
            amountField(Step7B3Constants.SEC_PRESUMPTIVE_INCOME, "pres_cash_other", "Cash / Non-Digital Turnover", presumptive.otherTurnoverPaise, "Cash Share ${presumptive.cashReceiptsPctBps / 100.0}%"),
            amountField(Step7B3Constants.SEC_PRESUMPTIVE_INCOME, "pres_profit", "Computed Presumptive Income (${presumptive.activeSectionRef})", presumptive.presumptiveProfitPaise, presumptive.presumptiveFormulaSummary),
            textField(Step7B3Constants.SEC_PRESUMPTIVE_INCOME, "pres_eligibility", "Eligibility & Audit Check", if (presumptive.isEligibleByTurnover) "Eligible — ${presumptive.eligibilityReason}" else "Ineligible — ${presumptive.eligibilityReason}", "Presumptive Helper")
        )

        // Section 5: Depreciation Schedule Summary
        val sec5Fields = listOf(
            textField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_section", "Applicable Section & Basis", "${depreciation.depreciationSectionRef} • P&L uses ${if (setting.useTaxDepreciationInPnl) "Tax" else "Book"} Depr.", "Fixed Assets & Depreciation"),
            amountField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_open_wdv", "Opening WDV (Tax)", depreciation.totalOpeningWdvPaise, "Block Opening WDV"),
            amountField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_add_full", "Additions >= ${setting.depreciationHalfYearDays} days", depreciation.totalAdditionsGte180Paise, "Fixed Asset Register (Full Rate)"),
            amountField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_add_half", "Additions < ${setting.depreciationHalfYearDays} days", depreciation.totalAdditionsLt180Paise, "Fixed Asset Register (Half Rate)"),
            amountField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_disposals", "Disposals / Deductions", depreciation.totalDisposalsPaise, "Fixed Asset Disposals"),
            amountField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_tax_yr", "Tax Depreciation for Year", depreciation.totalTaxDepreciationPaise, "${depreciation.depreciationSectionRef} Block WDV"),
            amountField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_book_yr", "Book Depreciation for Year", depreciation.totalBookDepreciationPaise, "Asset Register (WDV / SLM)"),
            amountField(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, "depr_close_wdv", "Closing Tax WDV", depreciation.totalClosingTaxWdvPaise, "Depreciation Schedule")
        )

        // Section 6: GST Turnover
        val filedPeriodsCount = gstReco.periodRows.count { it.gstFiledTurnoverPaise > 0L || it.arn.isNotBlank() }
        val sec6Fields = listOf(
            textField(Step7B3Constants.SEC_GST_TURNOVER, "gst_gstin", "Registered GSTIN", company?.gstin.orEmpty().ifBlank { "Not registered" }, "Company / GST Details"),
            amountField(Step7B3Constants.SEC_GST_TURNOVER, "gst_books_to", "Taxable Turnover as per Books", gstReco.booksTaxableTurnoverPaise, "Sales less Credit Notes (FY)"),
            amountField(Step7B3Constants.SEC_GST_TURNOVER, "gst_filed_to", "Turnover as per Filed GST Returns", gstReco.gstFiledTurnoverTotalPaise, "GST Filing Snapshots ($filedPeriodsCount filed)"),
            amountField(Step7B3Constants.SEC_GST_TURNOVER, "gst_diff", "Turnover Variance (Books − GST)", gstReco.differencePaise, if (gstReco.isReconciled) "Reconciled" else "Review variance with CA"),
            textField(Step7B3Constants.SEC_GST_TURNOVER, "gst_reco_note", "Reconciliation Notes", gstReco.userNotes.ifBlank { "No notes recorded" }, "GST Turnover Reco")
        )

        // Section 7: TDS and TCS Credits
        val tdsSecRef = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TDS_GENERAL, fyCode, resolvedMaps)
        val tcsSecRef = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TCS_GENERAL, fyCode, resolvedMaps)
        val sec7Fields = listOf(
            amountField(Step7B3Constants.SEC_TDS_TCS_CREDITS, "tds_recv_books", "TDS Receivable as per Books ($tdsSecRef)", tdsRecvPaise, "TDS Receivable Ledger"),
            amountField(Step7B3Constants.SEC_TDS_TCS_CREDITS, "tds_recv_26as", "TDS Credit as per Form 26AS / AIS Entered", tdsRecv26AsPaise, "Manual 26AS / AIS Entry"),
            amountField(Step7B3Constants.SEC_TDS_TCS_CREDITS, "tds_recv_diff", "26AS / AIS Difference", tdsRecvPaise - tdsRecv26AsPaise, "Books vs 26AS / AIS Check"),
            amountField(Step7B3Constants.SEC_TDS_TCS_CREDITS, "tds_payable", "TDS Deducted by Business (Payable)", tdsPayablePaise, "TDS Payable Ledger"),
            amountField(Step7B3Constants.SEC_TDS_TCS_CREDITS, "tds_deposited", "TDS Deposited via Challan", tdsDepositedPaise, "TDS Payable (Deposited)"),
            amountField(Step7B3Constants.SEC_TDS_TCS_CREDITS, "tcs_paid", "TCS Credit Paid ($tcsSecRef)", tcsPaidCreditPaise, "TCS Ledger (Credit)"),
            amountField(Step7B3Constants.SEC_TDS_TCS_CREDITS, "tcs_collected", "TCS Collected Payable ($tcsSecRef)", tcsCollectedPaise, "TCS Ledger (Payable)")
        )

        // Section 8: Advance Tax & Self-Assessment Tax Paid
        val fyChallans = advanceTaxPayments.filter { !it.isDeleted && it.fyCode == fyCode }.sortedBy { it.paymentDateMs }
        val sec8Fields = buildList {
            add(amountField(Step7B3Constants.SEC_ADVANCE_TAX_CHALLANS, "adv_est_tax", "Estimated Net Tax Liability (${advanceTax.advanceTaxSectionRef})", advanceTax.netTaxPayablePaise, "Slab Tax + Surcharge + Cess − TDS/TCS"))
            add(amountField(Step7B3Constants.SEC_ADVANCE_TAX_CHALLANS, "adv_paid_total", "Total Advance / Self-Assessment Tax Paid", advanceTax.totalAdvanceTaxPaidPaise, "${fyChallans.size} Challan(s) Recorded"))
            add(amountField(Step7B3Constants.SEC_ADVANCE_TAX_CHALLANS, "adv_balance", "Balance Estimated Tax Payable", advanceTax.balanceTaxPayablePaise, "Advance Tax Tracker"))
            fyChallans.forEachIndexed { idx, ch ->
                add(
                    amountField(
                        Step7B3Constants.SEC_ADVANCE_TAX_CHALLANS,
                        "challan_$idx",
                        "Challan ${ch.challanSerialNo.ifBlank { "#${idx + 1}" }} (BSR ${ch.bsrCode.ifBlank { "—" }} • ${dateFmt.format(Date(ch.paymentDateMs))})",
                        ch.amountPaise,
                        "${ch.instalmentLabel} • Posted as ${if (ch.postingType == Step7B2Constants.POSTING_DRAWINGS) "Drawings" else "Tax Expense"}"
                    )
                )
            }
        }

        // Section 9: Other Income
        val fyOtherIncomes = otherIncomes.filter { !it.isDeleted && it.incomeDate in fyWindow.startMs..fyWindow.endMs }
        val otherIncomeLedgerTotal = fyOtherIncomes.sumOf { it.amountPaise }
        val sec9Fields = buildList {
            add(amountField(Step7B3Constants.SEC_OTHER_INCOME, "bank_interest_total", "Bank Interest Earned (Savings / FD)", otherItr.totalBankInterestEarnedPaise, "Bank Entries (Type: INTEREST)"))
            otherItr.bankAccountsOperated
                .filter { it.interestEarnedPaise > 0L }
                .forEachIndexed { idx, row ->
                    add(amountField(Step7B3Constants.SEC_OTHER_INCOME, "bank_int_$idx", "Interest — ${row.accountName} (${row.bankName})", row.interestEarnedPaise, "Bank Account Interest"))
                }
            add(amountField(Step7B3Constants.SEC_OTHER_INCOME, "loan_interest_recv", "Loan Interest Received", otherItr.totalInterestReceivedPaise, "Loans Given Schedule"))
            add(amountField(Step7B3Constants.SEC_OTHER_INCOME, "other_income_ledger", "Other Income Ledger Entries", otherIncomeLedgerTotal, "${fyOtherIncomes.size} Other Income entry(s)"))
        }

        // Section 10: Bank Accounts Operated During FY
        val sec10Fields = if (otherItr.bankAccountsOperated.isEmpty()) {
            listOf(
                textField(Step7B3Constants.SEC_BANK_ACCOUNTS, "bank_empty", "Bank Accounts Operated", "No active bank accounts recorded", "Cash & Bank Module")
            )
        } else {
            otherItr.bankAccountsOperated.mapIndexed { idx, bk ->
                amountField(
                    Step7B3Constants.SEC_BANK_ACCOUNTS,
                    "bank_acc_$idx",
                    "${bk.bankName} — ${bk.accountName} (${bk.accountNumberMasked} • IFSC ${bk.ifscCode.ifBlank { "—" }})",
                    bk.closingBalancePaise,
                    "${bk.accountType} Account • Closing Balance"
                )
            }
        }

        fun makeCard(
            key: String,
            order: Int,
            title: String,
            headlineLabel: String,
            headlineValue: String,
            drillDown: String,
            fields: List<ItrFieldRow>
        ): ItrSectionCard {
            val hasManual = fields.any { it.sourceType == Step7B3Constants.SOURCE_MANUAL || it.note.isNotBlank() }
            val sourceSummary = if (hasManual) "Books + Manual notes/overrides" else "Auto-filled from Books"
            return ItrSectionCard(
                sectionKey = key,
                order = order,
                title = title,
                headlineLabel = headlineLabel,
                headlineValue = headlineValue,
                sourceSummary = sourceSummary,
                hasManualOverride = hasManual,
                drillDownTarget = drillDown,
                fields = fields
            )
        }

        val sections = listOf(
            makeCard(Step7B3Constants.SEC_GENERAL_INFO, 1, "1. General Information", "PAN & Constitution", "${panCheck.normalizedPan.ifBlank { "PAN Missing" }} • $constitutionLabel", "TAX_DETAILS", sec1Fields),
            makeCard(Step7B3Constants.SEC_BALANCE_SHEET, 2, "2. Balance Sheet Summary", "Total Assets", fmtRupee(bs.totalAssetsPaise), "REPORT_BS", sec2Fields),
            makeCard(Step7B3Constants.SEC_PROFIT_AND_LOSS, 3, "3. Profit and Loss Summary", "Net Profit (Books)", fmtRupee(pnl.netProfitPaise), "REPORT_PNL", sec3Fields),
            makeCard(Step7B3Constants.SEC_PRESUMPTIVE_INCOME, 4, "4. Presumptive Income", if (setting.presumptiveEnabled) presumptive.activeSectionRef else "Not Opted", if (setting.presumptiveEnabled) fmtRupee(presumptive.presumptiveProfitPaise) else "Regular Books", "PRESUMPTIVE", sec4Fields),
            makeCard(Step7B3Constants.SEC_DEPRECIATION_SUMMARY, 5, "5. Depreciation Schedule Summary", "Tax Depr. (${depreciation.depreciationSectionRef})", fmtRupee(depreciation.totalTaxDepreciationPaise), "ASSETS", sec5Fields),
            makeCard(Step7B3Constants.SEC_GST_TURNOVER, 6, "6. GST Turnover", "Books vs GST Variance", fmtRupee(gstReco.differencePaise), "GST_RECO", sec6Fields),
            makeCard(Step7B3Constants.SEC_TDS_TCS_CREDITS, 7, "7. TDS and TCS Credits", "TDS + TCS Credit", fmtRupee(tdsRecvPaise + tcsPaidCreditPaise), "TDS_TCS", sec7Fields),
            makeCard(Step7B3Constants.SEC_ADVANCE_TAX_CHALLANS, 8, "8. Advance & Self-Assessment Tax", "Total Challans Paid", fmtRupee(advanceTax.totalAdvanceTaxPaidPaise), "ADVANCE_TAX", sec8Fields),
            makeCard(Step7B3Constants.SEC_OTHER_INCOME, 9, "9. Other Income", "Bank Interest + Other", fmtRupee(otherItr.totalBankInterestEarnedPaise + otherIncomeLedgerTotal), "OTHER_DATA", sec9Fields),
            makeCard(Step7B3Constants.SEC_BANK_ACCOUNTS, 10, "10. Bank Accounts Operated", "Active Accounts", "${otherItr.bankAccountsOperated.size} account(s)", "OTHER_DATA", sec10Fields)
        )

        val formHint = computeFormHint(ctx, setting, presumptive)

        return ItrDataSheetReport(
            lawContext = ctx,
            formHint = formHint,
            sections = sections,
            pnlReport = pnl,
            balanceSheet = bs,
            presumptiveReport = presumptive,
            depreciationReport = depreciation,
            advanceTaxReport = advanceTax,
            otherItrReport = otherItr,
            gstRecoReport = gstReco
        )
    }
}

// ============================================================================
// 2. FY-END CHECKLIST ENGINE (9 CHECKS — DONE / NEEDS ATTENTION / SKIPPED)
// ============================================================================

enum class FyChecklistStatus(val label: String) {
    DONE("Done"),
    NEEDS_ATTENTION("Needs attention"),
    SKIPPED("Skipped")
}

data class FyEndChecklistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val status: FyChecklistStatus,
    val issueCount: Int,
    val targetRoute: String // "sales" | "cash_bank" | "items" | "parties" | "gst" | "tax_assets" | "tax_tds" | "settings_opening_balances" | "settings_backup"
)

data class FyEndChecklistReport(
    val fyCode: String,
    val lawContext: ResolvedTaxLawContext,
    val items: List<FyEndChecklistItem>,
    val doneCount: Int,
    val attentionCount: Int,
    val skippedCount: Int
) {
    val summaryLine: String
        get() = "$doneCount Done • $attentionCount Needs attention • $skippedCount Skipped"
}

object FyEndChecklistEngine {

    private val trailingDigitsRegex = Regex("^(.*?)(\\d+)$")

    fun compute(
        fyCode: String,
        company: CompanyEntity?,
        transactions: List<TxnEntity>,
        bankEntries: List<BankEntryEntity>,
        items: List<ItemEntity>,
        parties: List<PartyEntity>,
        partyLedgerEntries: List<PartyLedgerEntryEntity>,
        gstSettings: List<GstSettingEntity>,
        gstReturnSnapshots: List<GstReturnSnapshotEntity>,
        fixedAssets: List<FixedAssetEntity>,
        tdsEntries: List<TdsEntryEntity>,
        tcsEntries: List<TcsEntryEntity>,
        balanceSheet: BalanceSheetReport,
        lastBackupTimestampMs: Long,
        datasheetNotes: List<ItrDatasheetNoteEntity> = emptyList(),
        fyStartMonth: Int = 4,
        nowMs: Long = System.currentTimeMillis()
    ): FyEndChecklistReport {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val fyWindow = FinancialYearRangeHelper.resolveRange("This FY", fyCode, fyStartMonth)
        val skippedIds = datasheetNotes
            .filter { !it.isDeleted && it.fyCode == fyCode && it.sectionKey == Step7B3Constants.SEC_CHECKLIST_SKIP && it.sourceLabel == "SKIPPED" }
            .map { it.fieldKey }
            .toSet()

        fun resolveStatus(id: String, isDone: Boolean): FyChecklistStatus = when {
            isDone -> FyChecklistStatus.DONE
            id in skippedIds -> FyChecklistStatus.SKIPPED
            else -> FyChecklistStatus.NEEDS_ATTENTION
        }

        // 1. Invoice-number gaps
        val fyInvoices = transactions.filter {
            !it.isDeleted && it.status != "Cancelled" &&
                it.txnDate in fyWindow.startMs..fyWindow.endMs &&
                it.docType in setOf(SalesDocTypes.TAX_INVOICE, SalesDocTypes.BILL_OF_SUPPLY, SalesDocTypes.CASH_SALE)
        }
        val gapsCount = detectInvoiceSequenceGaps(fyInvoices)
        val item1 = FyEndChecklistItem(
            id = "invoice_gaps",
            title = "Invoice-number gaps",
            subtitle = if (gapsCount == 0) "No numbering gaps across ${fyInvoices.size} FY sales invoice(s)" else "$gapsCount missing invoice number(s) detected in FY sequence",
            status = resolveStatus("invoice_gaps", gapsCount == 0),
            issueCount = gapsCount,
            targetRoute = "sales"
        )

        // 2. Unreconciled bank entries
        val fyBankEntries = bankEntries.filter { !it.isDeleted && it.entryDate in fyWindow.startMs..fyWindow.endMs }
        val unreconciledCount = fyBankEntries.count { !it.reconciliationStatus.equals("CLEARED", ignoreCase = true) }
        val item2 = FyEndChecklistItem(
            id = "unreconciled_bank",
            title = "Unreconciled bank entries",
            subtitle = if (unreconciledCount == 0) "All ${fyBankEntries.size} FY bank entries cleared" else "$unreconciledCount bank entry(s) pending reconciliation",
            status = resolveStatus("unreconciled_bank", unreconciledCount == 0),
            issueCount = unreconciledCount,
            targetRoute = "cash_bank"
        )

        // 3. Negative stock
        val negStockItems = items.filter { !it.isDeleted && !it.itemType.equals("SERVICE", ignoreCase = true) && it.currentStockQty < 0L }
        val item3 = FyEndChecklistItem(
            id = "negative_stock",
            title = "Negative stock",
            subtitle = if (negStockItems.isEmpty()) "Zero items with negative stock" else "${negStockItems.size} item(s) have negative stock quantity",
            status = resolveStatus("negative_stock", negStockItems.isEmpty()),
            issueCount = negStockItems.size,
            targetRoute = "items"
        )

        // 4. Party balance mismatches (compare party.currentBalancePaise vs latest ledger running balance when ledger exists)
        val ledgerByParty = partyLedgerEntries.filter { !it.isDeleted }.groupBy { it.partyId }
        val partyMismatches = parties.filter { !it.isDeleted }.count { party ->
            val ledger = ledgerByParty[party.id].orEmpty()
            if (ledger.isEmpty()) {
                false
            } else {
                val expectedSigned = ledger.maxByOrNull { it.entryDate }?.runningBalancePaise ?: party.currentBalancePaise
                abs(party.currentBalancePaise - expectedSigned) > 100L // > ₹1 mismatch
            }
        }
        val item4 = FyEndChecklistItem(
            id = "party_mismatch",
            title = "Party balance mismatches",
            subtitle = if (partyMismatches == 0) "All ${parties.count { !it.isDeleted }} party balances match ledger" else "$partyMismatches party balance(s) differ from ledger",
            status = resolveStatus("party_mismatch", partyMismatches == 0),
            issueCount = partyMismatches,
            targetRoute = "parties"
        )

        // 5. GST filings marked filed
        val isNonGst = company?.gstMode.equals("NON_GST", ignoreCase = true) ||
            gstSettings.firstOrNull { !it.isDeleted }?.registrationType.equals("UNREGISTERED", ignoreCase = true)
        val fyGstFiledCount = gstReturnSnapshots.count { snap ->
            !snap.isDeleted && snap.status.equals("FILED", ignoreCase = true) && isPeriodInFy(snap.periodKey, fyCode)
        }
        val gstDone = isNonGst || fyGstFiledCount > 0
        val item5 = FyEndChecklistItem(
            id = "gst_filings",
            title = "GST filings marked filed",
            subtitle = when {
                isNonGst -> "Business marked Non-GST"
                fyGstFiledCount > 0 -> "$fyGstFiledCount GST return(s) marked Filed in $fyCode"
                else -> "No GST returns marked Filed for $fyCode yet"
            },
            status = resolveStatus("gst_filings", gstDone),
            issueCount = if (gstDone) 0 else 1,
            targetRoute = "gst"
        )

        // 6. Depreciation entered
        val activeAssetsCount = fixedAssets.count { !it.isDeleted }
        val item6 = FyEndChecklistItem(
            id = "depreciation_entered",
            title = "Depreciation entered",
            subtitle = if (activeAssetsCount > 0) "$activeAssetsCount fixed asset(s) tracked in register" else "No fixed assets recorded for $fyCode",
            status = resolveStatus("depreciation_entered", activeAssetsCount > 0),
            issueCount = if (activeAssetsCount > 0) 0 else 1,
            targetRoute = "tax_assets"
        )

        // 7. TDS entered
        val fyTdsCount = tdsEntries.count { !it.isDeleted && it.fyCode == fyCode } +
            tcsEntries.count { !it.isDeleted && it.fyCode == fyCode }
        val tdsMismatches = tdsEntries.count {
            !it.isDeleted && it.fyCode == fyCode && it.direction == Step7B2Constants.TDS_RECEIVABLE &&
                it.form26asAisAmountPaise >= 0L && it.form26asAisAmountPaise != it.tdsAmountPaise
        }
        val tdsDone = fyTdsCount > 0 && tdsMismatches == 0
        val item7 = FyEndChecklistItem(
            id = "tds_entered",
            title = "TDS entered",
            subtitle = when {
                tdsMismatches > 0 -> "$tdsMismatches Form 26AS / AIS mismatch(es) to review"
                fyTdsCount > 0 -> "$fyTdsCount TDS / TCS entry(s) entered for $fyCode"
                else -> "No TDS or TCS entries recorded for $fyCode"
            },
            status = resolveStatus("tds_entered", tdsDone),
            issueCount = if (tdsDone) 0 else tdsMismatches.coerceAtLeast(1),
            targetRoute = "tax_tds"
        )

        // 8. Opening balances balanced
        val bsBalanced = balanceSheet.isBalanced
        val item8 = FyEndChecklistItem(
            id = "opening_balanced",
            title = "Opening balances balanced",
            subtitle = if (bsBalanced) "Balance Sheet tallies cleanly (₹0 difference)" else "Difference of ${Money(abs(balanceSheet.differencePaise)).formatIndian()} in opening balances",
            status = resolveStatus("opening_balanced", bsBalanced),
            issueCount = if (bsBalanced) 0 else 1,
            targetRoute = "settings_opening_balances"
        )

        // 9. Last backup date
        val daysSinceBackup = if (lastBackupTimestampMs > 0L) ((nowMs - lastBackupTimestampMs) / 86_400_000L).coerceAtLeast(0L) else -1L
        val backupOk = lastBackupTimestampMs > 0L && daysSinceBackup <= 30L
        val item9 = FyEndChecklistItem(
            id = "last_backup",
            title = "Last backup date",
            subtitle = when {
                lastBackupTimestampMs <= 0L -> "No local backup taken yet"
                backupOk -> "Last backup taken ${if (daysSinceBackup == 0L) "today" else "$daysSinceBackup day(s) ago"}"
                else -> "Last backup was $daysSinceBackup days ago — take a fresh backup"
            },
            status = resolveStatus("last_backup", backupOk),
            issueCount = if (backupOk) 0 else 1,
            targetRoute = "settings_backup"
        )

        val all = listOf(item1, item2, item3, item4, item5, item6, item7, item8, item9)
        return FyEndChecklistReport(
            fyCode = fyCode,
            lawContext = ctx,
            items = all,
            doneCount = all.count { it.status == FyChecklistStatus.DONE },
            attentionCount = all.count { it.status == FyChecklistStatus.NEEDS_ATTENTION },
            skippedCount = all.count { it.status == FyChecklistStatus.SKIPPED }
        )
    }

    internal fun detectInvoiceSequenceGaps(invoices: List<TxnEntity>): Int {
        val byPrefix = mutableMapOf<String, MutableList<Long>>()
        invoices.forEach { txn ->
            val m = trailingDigitsRegex.matchEntire(txn.docNumber.trim()) ?: return@forEach
            val prefix = m.groupValues[1].uppercase(Locale.ENGLISH)
            val seq = m.groupValues[2].toLongOrNull() ?: return@forEach
            byPrefix.getOrPut(prefix) { mutableListOf() }.add(seq)
        }
        var missing = 0
        byPrefix.values.forEach { nums ->
            val sorted = nums.distinct().sorted()
            if (sorted.size >= 2) {
                for (i in 1 until sorted.size) {
                    val diff = sorted[i] - sorted[i - 1]
                    if (diff > 1L) missing += (diff - 1L).toInt().coerceAtMost(500)
                }
            }
        }
        return missing
    }

    private fun isPeriodInFy(periodKey: String, fyCode: String): Boolean {
        val startYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, System.currentTimeMillis())
        val parts = periodKey.split("-")
        if (parts.size != 2) return periodKey.contains(startYr.toString())
        val yr = parts[0].toIntOrNull() ?: return false
        val mo = parts[1].toIntOrNull() ?: return false
        return (yr == startYr && mo >= 4) || (yr == startYr + 1 && mo <= 3)
    }
}

// ============================================================================
// 3. FY-END CA PACK REMINDER ENGINE (BELL + WORKMANAGER)
// ============================================================================

data class CaPackReminderState(
    val shouldRemind: Boolean = false,
    val targetFyCode: String = "",
    val title: String = "Prepare your CA Pack",
    val subtitle: String = ""
)

object CaPackReminderEngine {
    /**
     * Triggers "Prepare your CA Pack" around financial year end:
     * - Final 15 days of March (Mar 17–31) for the ending FY, OR
     * - April 1 to July 31 for the just-ended FY,
     * provided no COMPLETED CA Pack log exists yet for that FY.
     */
    fun computeReminder(
        caPackLogs: List<CaPackLogEntity>,
        fyStartMonth: Int = 4,
        nowMs: Long = System.currentTimeMillis()
    ): CaPackReminderState {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val month1 = cal.get(Calendar.MONTH) + 1 // 1..12
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val targetFyStartYear = when {
            month1 == 3 && day >= 17 -> year - 1 // Ending FY (e.g. Mar 2026 -> FY 2025-26)
            month1 in 4..7 -> year - 1 // Just-ended FY (Apr–Jul 2026 -> FY 2025-26)
            else -> return CaPackReminderState(shouldRemind = false)
        }
        val targetFy = FinancialYearRangeHelper.fyCodeFor(targetFyStartYear)
        val alreadyBuilt = caPackLogs.any { !it.isDeleted && it.fyCode == targetFy && it.status == "COMPLETED" }
        if (alreadyBuilt) return CaPackReminderState(shouldRemind = false, targetFyCode = targetFy)

        val ctx = TaxLawVersionResolver.resolveContext(targetFy)
        return CaPackReminderState(
            shouldRemind = true,
            targetFyCode = targetFy,
            title = "Prepare your CA Pack",
            subtitle = "FY-end bundle for ${ctx.periodHeading} is ready to compile for your CA."
        )
    }
}

// ============================================================================
// 4. CA PACK REQUEST, MANIFEST & LIVE PROGRESS MODELS
// ============================================================================

data class CaPackBuildOptions(
    val companyId: String,
    val fyCode: String,
    val selectedSections: Set<String> = Step7B3Constants.DEFAULT_SELECTED_PACK_SECTIONS,
    val includePdf: Boolean = true,
    val includeExcel: Boolean = true,
    val includeCsv: Boolean = true,
    val includeGstJsonAndExcel: Boolean = true,
    val includeInvoicePdfs: Boolean = false,
    val includeAttachments: Boolean = false,
    val zipPassword: String = ""
) {
    val isPasswordProtected: Boolean get() = zipPassword.isNotBlank()
}

data class CaPackManifestEntry(
    val zipPath: String,
    val folderLabel: String,
    val description: String,
    val format: String, // PDF | XLSX | CSV | JSON | FILE
    val pageCount: Int = 0, // >0 for PDFs
    val sizeBytes: Long = 0L
)

enum class CaPackStepStatus { PENDING, RUNNING, DONE, SKIPPED }

data class CaPackProgressStep(
    val key: String,
    val label: String,
    val status: CaPackStepStatus = CaPackStepStatus.PENDING,
    val detail: String = ""
)

enum class CaPackBuildPhase { IDLE, RUNNING, COMPLETED, CANCELLED, FAILED }

data class CaPackBuildProgress(
    val buildId: String = "",
    val fyCode: String = "",
    val phase: CaPackBuildPhase = CaPackBuildPhase.IDLE,
    val percent: Int = 0,
    val currentMessage: String = "",
    val steps: List<CaPackProgressStep> = emptyList(),
    val outputFilePath: String = "",
    val outputFileName: String = "",
    val outputSizeBytes: Long = 0L,
    val totalFilesCount: Int = 0,
    val isPasswordProtected: Boolean = false,
    val errorMessage: String = ""
)
