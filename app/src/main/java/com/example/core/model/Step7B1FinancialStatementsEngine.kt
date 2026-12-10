package com.example.core.model

import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AssetBlockEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.FyClosingSnapshotEntity
import com.example.core.database.ItemEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollPaymentEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TxnEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// STEP 7B-1: FINANCIAL YEAR HELPER, ACCOUNTING HEAD MAPPER & FINANCIAL STATEMENTS
// Pure-Kotlin engines — strictly integer paise (Long), zero floating-point money,
// zero UI calculation, 100% offline.
// ============================================================================

object Step7B1Constants {
    // Opening Balance Head Types
    const val HEAD_CASH = "CASH"
    const val HEAD_BANK = "BANK"
    const val HEAD_STOCK = "STOCK"
    const val HEAD_DEBTORS = "DEBTORS"
    const val HEAD_CREDITORS = "CREDITORS"
    const val HEAD_LOAN_TAKEN = "LOAN_TAKEN"
    const val HEAD_LOAN_GIVEN = "LOAN_GIVEN"
    const val HEAD_FIXED_ASSET = "FIXED_ASSET"
    const val HEAD_CAPITAL = "CAPITAL"
    const val HEAD_GST_ITC = "GST_ITC"
    const val HEAD_GST_PAYABLE = "GST_PAYABLE"
    const val HEAD_OTHER_ASSET = "OTHER_ASSET"
    const val HEAD_OTHER_LIABILITY = "OTHER_LIABILITY"

    const val SIDE_ASSET = "ASSET"
    const val SIDE_LIABILITY = "LIABILITY"
    const val SIDE_EQUITY = "EQUITY"

    // Capital & Drawings Entry Types
    const val CAPITAL_INTRODUCED = "CAPITAL_INTRODUCED"
    const val DRAWINGS = "DRAWINGS"

    val drawingCategories = listOf(
        "Personal Withdrawal",
        "Income Tax Paid",
        "Life Insurance / Household",
        "Other Drawing"
    )

    // Account Head Mapping Source Types & Sections
    const val SRC_EXPENSE_CATEGORY = "EXPENSE_CATEGORY"
    const val SRC_PAYMENT_MODE = "PAYMENT_MODE"
    const val SRC_PARTY_TYPE = "PARTY_TYPE"
    const val SRC_INCOME_TYPE = "INCOME_TYPE"

    const val HEAD_DIRECT_EXPENSE = "DIRECT_EXPENSE"
    const val HEAD_INDIRECT_EXPENSE = "INDIRECT_EXPENSE"
    const val HEAD_CASH_ACCOUNT = "CASH_ACCOUNT"
    const val HEAD_BANK_ACCOUNT = "BANK_ACCOUNT"
    const val HEAD_SUNDRY_DEBTORS = "SUNDRY_DEBTORS"
    const val HEAD_SUNDRY_CREDITORS = "SUNDRY_CREDITORS"
    const val HEAD_OTHER_INCOME = "OTHER_INCOME"

    const val SEC_TRADING_DIRECT = "TRADING_DIRECT"
    const val SEC_PNL_INDIRECT = "PNL_INDIRECT"
    const val SEC_BS_ASSET = "BS_ASSET"
    const val SEC_BS_LIABILITY = "BS_LIABILITY"

    val reportDatePresets = listOf(
        "Today",
        "Yesterday",
        "This Week",
        "This Month",
        "This Quarter",
        "This FY",
        "Last FY",
        "Custom",
        "All Time"
    )

    fun defaultAccountHeadMappings(
        companyId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<AccountHeadMappingEntity> = listOf(
        // Direct Expenses (Trading Account)
        AccountHeadMappingEntity("ahm_${companyId}_freight", companyId, SRC_EXPENSE_CATEGORY, "Freight & Logistics", HEAD_DIRECT_EXPENSE, SEC_TRADING_DIRECT, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_transport", companyId, SRC_EXPENSE_CATEGORY, "Transport & Delivery", HEAD_DIRECT_EXPENSE, SEC_TRADING_DIRECT, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_packing", companyId, SRC_EXPENSE_CATEGORY, "Packaging & Consumables", HEAD_DIRECT_EXPENSE, SEC_TRADING_DIRECT, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_direct_labour", companyId, SRC_EXPENSE_CATEGORY, "Direct Labour & Wages", HEAD_DIRECT_EXPENSE, SEC_TRADING_DIRECT, true, nowMs, nowMs),
        // Indirect Expenses (P&L Account)
        AccountHeadMappingEntity("ahm_${companyId}_rent", companyId, SRC_EXPENSE_CATEGORY, "Shop & Office Rent", HEAD_INDIRECT_EXPENSE, SEC_PNL_INDIRECT, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_electricity", companyId, SRC_EXPENSE_CATEGORY, "Electricity & Utilities", HEAD_INDIRECT_EXPENSE, SEC_PNL_INDIRECT, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_marketing", companyId, SRC_EXPENSE_CATEGORY, "Marketing & Advertising", HEAD_INDIRECT_EXPENSE, SEC_PNL_INDIRECT, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_repairs", companyId, SRC_EXPENSE_CATEGORY, "Repairs & Maintenance", HEAD_INDIRECT_EXPENSE, SEC_PNL_INDIRECT, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_office", companyId, SRC_EXPENSE_CATEGORY, "Office Supplies & Misc", HEAD_INDIRECT_EXPENSE, SEC_PNL_INDIRECT, true, nowMs, nowMs),
        // Payment Mode mappings
        AccountHeadMappingEntity("ahm_${companyId}_pm_cash", companyId, SRC_PAYMENT_MODE, "CASH", HEAD_CASH_ACCOUNT, SEC_BS_ASSET, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_pm_upi", companyId, SRC_PAYMENT_MODE, "UPI", HEAD_BANK_ACCOUNT, SEC_BS_ASSET, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_pm_bank", companyId, SRC_PAYMENT_MODE, "BANK", HEAD_BANK_ACCOUNT, SEC_BS_ASSET, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_pm_cheque", companyId, SRC_PAYMENT_MODE, "CHEQUE", HEAD_BANK_ACCOUNT, SEC_BS_ASSET, true, nowMs, nowMs),
        // Party Type mappings
        AccountHeadMappingEntity("ahm_${companyId}_party_cust", companyId, SRC_PARTY_TYPE, "CUSTOMER", HEAD_SUNDRY_DEBTORS, SEC_BS_ASSET, true, nowMs, nowMs),
        AccountHeadMappingEntity("ahm_${companyId}_party_sup", companyId, SRC_PARTY_TYPE, "SUPPLIER", HEAD_SUNDRY_CREDITORS, SEC_BS_LIABILITY, true, nowMs, nowMs)
    )
}

// ============================================================================
// 1. FINANCIAL YEAR & DATE-RANGE / PREVIOUS-PERIOD HELPER
// ============================================================================

data class DateRangeWindow(
    val startMs: Long,
    val endMs: Long,
    val label: String,
    val fyCode: String
)

object FinancialYearRangeHelper {
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private val shortFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    fun fyStartYearFor(timestampMs: Long, fyStartMonth: Int = 4): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val yr = cal.get(Calendar.YEAR)
        val mo = cal.get(Calendar.MONTH) + 1
        return if (mo >= fyStartMonth) yr else yr - 1
    }

    fun fyCodeFor(fyStartYear: Int): String = "FY $fyStartYear-${((fyStartYear + 1) % 100).toString().padStart(2, '0')}"

    fun nextFyCode(fyCode: String): String {
        val startYr = parseFyStartYear(fyCode)
        return fyCodeFor(startYr + 1)
    }

    fun parseFyStartYear(fyCode: String, fallbackMs: Long = System.currentTimeMillis(), fyStartMonth: Int = 4): Int {
        val match = Regex("(\\d{4})").find(fyCode)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: fyStartYearFor(fallbackMs, fyStartMonth)
    }

    fun fyBoundsMs(fyStartYear: Int, fyStartMonth: Int = 4): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, fyStartYear)
            set(Calendar.MONTH, (fyStartMonth - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.YEAR, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun availableFinancialYears(
        nowMs: Long = System.currentTimeMillis(),
        fyStartMonth: Int = 4
    ): List<String> {
        val cur = fyStartYearFor(nowMs, fyStartMonth)
        return listOf(cur + 1, cur, cur - 1, cur - 2).map { fyCodeFor(it) }
    }

    fun resolveRange(
        datePreset: String,
        selectedFyCode: String = "",
        fyStartMonth: Int = 4,
        customStartMs: Long = 0L,
        customEndMs: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ): DateRangeWindow {
        val activeFyStartYr = if (selectedFyCode.isNotBlank()) {
            parseFyStartYear(selectedFyCode, nowMs, fyStartMonth)
        } else {
            fyStartYearFor(nowMs, fyStartMonth)
        }
        val activeFyCode = fyCodeFor(activeFyStartYr)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }

        fun startOfDay(c: Calendar): Long = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        fun endOfDay(c: Calendar): Long = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }.timeInMillis

        return when (datePreset) {
            "Today" -> DateRangeWindow(startOfDay(cal), endOfDay(cal), "Today (${shortFmt.format(Date(nowMs))})", activeFyCode)
            "Yesterday" -> {
                val y = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                DateRangeWindow(startOfDay(y), endOfDay(y), "Yesterday (${shortFmt.format(Date(y.timeInMillis))})", activeFyCode)
            }
            "This Week" -> {
                val w = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_WEEK, firstDayOfWeek) }
                DateRangeWindow(startOfDay(w), endOfDay(cal), "This Week", activeFyCode)
            }
            "This Month" -> {
                val m = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
                DateRangeWindow(startOfDay(m), endOfDay(cal), SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(Date(nowMs)), activeFyCode)
            }
            "This Quarter" -> {
                val month0 = cal.get(Calendar.MONTH)
                val qStart = (month0 / 3) * 3
                val q = (cal.clone() as Calendar).apply { set(Calendar.MONTH, qStart); set(Calendar.DAY_OF_MONTH, 1) }
                DateRangeWindow(startOfDay(q), endOfDay(cal), "This Quarter", activeFyCode)
            }
            "Last FY" -> {
                val prevYr = activeFyStartYr - 1
                val (s, e) = fyBoundsMs(prevYr, fyStartMonth)
                DateRangeWindow(s, e, fyCodeFor(prevYr), fyCodeFor(prevYr))
            }
            "Custom" -> {
                val s = if (customStartMs > 0L) customStartMs else fyBoundsMs(activeFyStartYr, fyStartMonth).first
                val e = if (customEndMs >= s && customEndMs > 0L) customEndMs else endOfDay(cal)
                DateRangeWindow(s, e, "${shortFmt.format(Date(s))} – ${shortFmt.format(Date(e))}", fyCodeFor(fyStartYearFor(s, fyStartMonth)))
            }
            "All Time" -> DateRangeWindow(0L, Long.MAX_VALUE / 2L, "All Time", activeFyCode)
            else -> { // "This FY"
                val (s, e) = fyBoundsMs(activeFyStartYr, fyStartMonth)
                DateRangeWindow(s, e, activeFyCode, activeFyCode)
            }
        }
    }

    /**
     * Computes the exact immediately-preceding period of equal length for "Compare with previous period".
     */
    fun previousPeriodWindow(current: DateRangeWindow, fyStartMonth: Int = 4): DateRangeWindow {
        if (current.startMs <= 0L) return current
        val fyYr = parseFyStartYear(current.fyCode, current.startMs, fyStartMonth)
        val (fyS, fyE) = fyBoundsMs(fyYr, fyStartMonth)
        // If current range is a full FY, compare against the prior FY cleanly
        if (abs(current.startMs - fyS) <= DAY_MS && abs(current.endMs - fyE) <= DAY_MS) {
            val (ps, pe) = fyBoundsMs(fyYr - 1, fyStartMonth)
            val prevCode = fyCodeFor(fyYr - 1)
            return DateRangeWindow(ps, pe, prevCode, prevCode)
        }
        val spanMs = (current.endMs - current.startMs).coerceAtLeast(DAY_MS)
        val prevEnd = current.startMs - 1L
        val prevStart = (prevEnd - spanMs).coerceAtLeast(0L)
        return DateRangeWindow(
            startMs = prevStart,
            endMs = prevEnd,
            label = "${shortFmt.format(Date(prevStart))} – ${shortFmt.format(Date(prevEnd))}",
            fyCode = fyCodeFor(fyStartYearFor(prevStart, fyStartMonth))
        )
    }
}

// ============================================================================
// 2. ACCOUNTING HEAD MAPPER (EDITABLE RULES -> NO SEPARATE BOOKKEEPING)
// ============================================================================

object AccountingHeadMapper {

    private val defaultDirectKeywords = listOf(
        "freight", "cartage", "transport", "packing", "packaging", "labour", "labor",
        "wages", "raw material", "manufacturing", "carriage inward", "customs", "duty", "direct"
    )

    fun isDirectExpense(
        categoryName: String,
        mappings: List<AccountHeadMappingEntity>
    ): Boolean {
        val key = categoryName.trim().lowercase(Locale.ENGLISH)
        val explicit = mappings.firstOrNull {
            !it.isDeleted && it.isActive &&
                it.sourceType == Step7B1Constants.SRC_EXPENSE_CATEGORY &&
                it.sourceKey.trim().equals(categoryName.trim(), ignoreCase = true)
        }
        if (explicit != null) {
            return explicit.accountHead == Step7B1Constants.HEAD_DIRECT_EXPENSE ||
                explicit.statementSection == Step7B1Constants.SEC_TRADING_DIRECT
        }
        return defaultDirectKeywords.any { key.contains(it) }
    }

    fun mapPaymentModeToHead(
        paymentMode: String,
        mappings: List<AccountHeadMappingEntity>
    ): String {
        val explicit = mappings.firstOrNull {
            !it.isDeleted && it.isActive &&
                it.sourceType == Step7B1Constants.SRC_PAYMENT_MODE &&
                it.sourceKey.equals(paymentMode.trim(), ignoreCase = true)
        }
        if (explicit != null) return explicit.accountHead
        return if (paymentMode.equals("CASH", ignoreCase = true)) {
            Step7B1Constants.HEAD_CASH_ACCOUNT
        } else {
            Step7B1Constants.HEAD_BANK_ACCOUNT
        }
    }
}

// ============================================================================
// 3. FINANCIAL STATEMENT MODELS (WITH DRILL-DOWN & COMPARISON)
// ============================================================================

data class StatementLineItem(
    val id: String,
    val label: String,
    val section: String,
    val amountPaise: Long,
    val previousAmountPaise: Long = 0L,
    val isSubtotal: Boolean = false,
    val isHighlight: Boolean = false,
    val drillDownTxnIds: List<String> = emptyList(),
    val drillDownExpenseIds: List<String> = emptyList(),
    val drillDownNote: String = ""
) {
    val variancePaise: Long get() = amountPaise - previousAmountPaise
    val varianceBps: Long
        get() = if (previousAmountPaise != 0L) (variancePaise * 10_000L) / abs(previousAmountPaise) else 0L
    val hasDrillDown: Boolean get() = drillDownTxnIds.isNotEmpty() || drillDownExpenseIds.isNotEmpty() || drillDownNote.isNotBlank()
}

data class ProfitAndLossReport(
    val periodLabel: String,
    val previousPeriodLabel: String,
    val fyCode: String,
    val costingMethod: StockCostingMethod,
    val includeDepreciation: Boolean,
    val compareWithPrevious: Boolean,
    // Trading Account
    val grossSalesPaise: Long,
    val saleReturnsPaise: Long,
    val netSalesPaise: Long,
    val openingStockPaise: Long,
    val grossPurchasesPaise: Long,
    val purchaseReturnsPaise: Long,
    val netPurchasesPaise: Long,
    val directExpensesPaise: Long,
    val closingStockPaise: Long,
    val cogsPaise: Long,
    val grossProfitPaise: Long,
    val grossMarginBps: Long,
    // P&L Account
    val indirectExpenseLines: List<StatementLineItem>,
    val totalIndirectExpensesPaise: Long,
    val payrollCostPaise: Long,
    val depreciationPaise: Long,
    val otherIncomePaise: Long,
    val netProfitPaise: Long,
    val netMarginBps: Long,
    // Previous Period Comparisons
    val prevNetSalesPaise: Long = 0L,
    val prevGrossProfitPaise: Long = 0L,
    val prevNetProfitPaise: Long = 0L,
    // Ordered full statement rows for UI & PDF/Excel/CSV
    val tradingRows: List<StatementLineItem>,
    val pnlRows: List<StatementLineItem>
)

data class BalanceSheetReport(
    val asOfDateMs: Long,
    val fyCode: String,
    val costingMethod: StockCostingMethod,
    val includeDepreciation: Boolean,
    // Liabilities & Equity
    val openingCapitalPaise: Long,
    val capitalIntroducedPaise: Long,
    val currentYearProfitPaise: Long,
    val drawingsPaise: Long,
    val closingCapitalPaise: Long,
    val loansTakenPaise: Long,
    val sundryCreditorsPaise: Long,
    val gstPayablePaise: Long,
    val customerAdvancesPaise: Long,
    val outstandingSalariesPaise: Long,
    val otherLiabilitiesPaise: Long,
    val totalLiabilitiesAndEquityPaise: Long,
    // Assets
    val cashInHandPaise: Long,
    val bankBalancesTotalPaise: Long,
    val sundryDebtorsPaise: Long,
    val closingStockPaise: Long,
    val fixedAssetsGrossPaise: Long,
    val accumulatedDepreciationPaise: Long,
    val fixedAssetsNetPaise: Long,
    val loansGivenPaise: Long,
    val advancesPaidPaise: Long,
    val gstInputCreditPaise: Long,
    val otherAssetsPaise: Long,
    val totalAssetsPaise: Long,
    // Explicit Balance Check (never hidden!)
    val differencePaise: Long, // totalAssetsPaise - totalLiabilitiesAndEquityPaise
    val liabilityRows: List<StatementLineItem>,
    val assetRows: List<StatementLineItem>
) {
    val isBalanced: Boolean get() = differencePaise == 0L
}

data class TrialBalanceRow(
    val id: String,
    val accountHead: String,
    val group: String,
    val debitPaise: Long,
    val creditPaise: Long,
    val drillDownTxnIds: List<String> = emptyList(),
    val drillDownExpenseIds: List<String> = emptyList(),
    val drillDownNote: String = ""
)

data class TrialBalanceReport(
    val periodLabel: String,
    val fyCode: String,
    val rows: List<TrialBalanceRow>,
    val totalDebitPaise: Long,
    val totalCreditPaise: Long,
    val differencePaise: Long
) {
    val isBalanced: Boolean get() = differencePaise == 0L
}

data class CashFlowReport(
    val periodLabel: String,
    val fyCode: String,
    val openingCashAndBankPaise: Long,
    val operatingRows: List<StatementLineItem>,
    val netOperatingPaise: Long,
    val investingRows: List<StatementLineItem>,
    val netInvestingPaise: Long,
    val financingRows: List<StatementLineItem>,
    val netFinancingPaise: Long,
    val netCashChangePaise: Long,
    val closingCashAndBankPaise: Long
)

data class OpeningBalanceCheckResult(
    val totalAssetsPaise: Long,
    val totalLiabilitiesAndCapitalPaise: Long,
    val differencePaise: Long
) {
    val isBalanced: Boolean get() = differencePaise == 0L
}

// ============================================================================
// 4. FINANCIAL STATEMENTS ENGINE (PURE KOTLIN, EXACT INTEGER PAISE)
// ============================================================================

object FinancialStatementsEngine {

    /**
     * Computes stock valuation under the chosen StockCostingMethod (Weighted Average vs FIFO).
     * Switching method changes Closing Stock & Profit when item FIFO layers differ from average cost.
     */
    fun computeClosingStockValuePaise(
        items: List<ItemEntity>,
        costLayers: List<StockCostLayerEntity>,
        method: StockCostingMethod
    ): Long {
        val activeProducts = items.filter { !it.isDeleted && it.itemType != "SERVICE" }
        val activeLayersByItem = costLayers
            .filter { !it.isDeleted && it.remainingQty > 0L }
            .groupBy { it.itemId }

        return activeProducts.sumOf { item ->
            val qty = item.currentStockQty.coerceAtLeast(0L)
            if (qty <= 0L) {
                0L
            } else {
                when (method) {
                    StockCostingMethod.WEIGHTED_AVERAGE -> qty * item.purchasePricePaise
                    StockCostingMethod.FIFO -> {
                        val layers = activeLayersByItem[item.id].orEmpty()
                        if (layers.isNotEmpty()) {
                            var remainingToValue = qty
                            var fifoValue = 0L
                            // Active FIFO layers sorted oldest first (remaining stock sits in newest layers,
                            // or remainingQty already reflects consumed oldest layers -> sum remainingQty * unitCost)
                            for (layer in layers.sortedBy { it.layerDate }) {
                                if (remainingToValue <= 0L) break
                                val take = minOf(remainingToValue, layer.remainingQty)
                                fifoValue += take * layer.unitCostPaise
                                remainingToValue -= take
                            }
                            if (remainingToValue > 0L) {
                                fifoValue += remainingToValue * item.purchasePricePaise
                            }
                            fifoValue
                        } else {
                            qty * item.purchasePricePaise
                        }
                    }
                }
            }
        }
    }

    fun computeOpeningBalanceDifference(entries: List<OpeningBalanceEntity>): OpeningBalanceCheckResult {
        val active = entries.filter { !it.isDeleted }
        val assets = active.filter { it.side == Step7B1Constants.SIDE_ASSET }.sumOf { it.amountPaise }
        val liabCap = active.filter { it.side != Step7B1Constants.SIDE_ASSET }.sumOf { it.amountPaise }
        return OpeningBalanceCheckResult(
            totalAssetsPaise = assets,
            totalLiabilitiesAndCapitalPaise = liabCap,
            differencePaise = assets - liabCap
        )
    }

    /**
     * Computes Trading + Profit & Loss statement for [window].
     * Drawings are strictly excluded (they belong to Balance Sheet equity, never P&L).
     */
    fun computeProfitAndLoss(
        window: DateRangeWindow,
        fyStartMonth: Int = 4,
        costingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
        includeDepreciation: Boolean = true,
        compareWithPrevious: Boolean = false,
        transactions: List<TxnEntity>,
        expenses: List<ExpenseEntity>,
        otherIncomes: List<OtherIncomeEntity>,
        items: List<ItemEntity>,
        costLayers: List<StockCostLayerEntity>,
        payrollLines: List<PayrollLineEntity>,
        openingBalances: List<OpeningBalanceEntity>,
        accountMappings: List<AccountHeadMappingEntity>,
        fixedAssets: List<FixedAssetEntity> = emptyList(),
        assetBlocks: List<AssetBlockEntity> = emptyList(),
        taxSetting: TaxSettingEntity? = null
    ): ProfitAndLossReport {
        val prevWindow = FinancialYearRangeHelper.previousPeriodWindow(window, fyStartMonth)
        val prevReport = if (compareWithPrevious && prevWindow.startMs != window.startMs) {
            computeProfitAndLossSingle(
                window = prevWindow,
                fyStartMonth = fyStartMonth,
                costingMethod = costingMethod,
                includeDepreciation = includeDepreciation,
                transactions = transactions,
                expenses = expenses,
                otherIncomes = otherIncomes,
                items = items,
                costLayers = costLayers,
                payrollLines = payrollLines,
                openingBalances = openingBalances,
                accountMappings = accountMappings,
                fixedAssets = fixedAssets,
                assetBlocks = assetBlocks,
                taxSetting = taxSetting,
                isPreviousPeriod = true
            )
        } else null

        val cur = computeProfitAndLossSingle(
            window = window,
            fyStartMonth = fyStartMonth,
            costingMethod = costingMethod,
            includeDepreciation = includeDepreciation,
            transactions = transactions,
            expenses = expenses,
            otherIncomes = otherIncomes,
            items = items,
            costLayers = costLayers,
            payrollLines = payrollLines,
            openingBalances = openingBalances,
            accountMappings = accountMappings,
            fixedAssets = fixedAssets,
            assetBlocks = assetBlocks,
            taxSetting = taxSetting,
            isPreviousPeriod = false
        )

        val prevIndirectByLabel = prevReport?.indirectExpenseLines?.associateBy { it.label }.orEmpty()
        val mergedIndirect = cur.indirectExpenseLines.map { line ->
            line.copy(previousAmountPaise = prevIndirectByLabel[line.label]?.amountPaise ?: 0L)
        }
        val prevTradingById = prevReport?.tradingRows?.associateBy { it.id }.orEmpty()
        val mergedTrading = cur.tradingRows.map { line ->
            line.copy(previousAmountPaise = prevTradingById[line.id]?.amountPaise ?: 0L)
        }
        val prevPnlById = prevReport?.pnlRows?.associateBy { it.id }.orEmpty()
        val mergedPnl = cur.pnlRows.map { line ->
            line.copy(previousAmountPaise = prevPnlById[line.id]?.amountPaise ?: 0L)
        }

        return cur.copy(
            previousPeriodLabel = prevWindow.label,
            compareWithPrevious = compareWithPrevious,
            prevNetSalesPaise = prevReport?.netSalesPaise ?: 0L,
            prevGrossProfitPaise = prevReport?.grossProfitPaise ?: 0L,
            prevNetProfitPaise = prevReport?.netProfitPaise ?: 0L,
            indirectExpenseLines = mergedIndirect,
            tradingRows = mergedTrading,
            pnlRows = mergedPnl
        )
    }

    private fun computeProfitAndLossSingle(
        window: DateRangeWindow,
        fyStartMonth: Int = 4,
        costingMethod: StockCostingMethod,
        includeDepreciation: Boolean,
        transactions: List<TxnEntity>,
        expenses: List<ExpenseEntity>,
        otherIncomes: List<OtherIncomeEntity>,
        items: List<ItemEntity>,
        costLayers: List<StockCostLayerEntity>,
        payrollLines: List<PayrollLineEntity>,
        openingBalances: List<OpeningBalanceEntity>,
        accountMappings: List<AccountHeadMappingEntity>,
        fixedAssets: List<FixedAssetEntity> = emptyList(),
        assetBlocks: List<AssetBlockEntity> = emptyList(),
        taxSetting: TaxSettingEntity? = null,
        isPreviousPeriod: Boolean
    ): ProfitAndLossReport {
        val activeTxns = transactions.filter {
            !it.isDeleted &&
                !it.status.equals("Cancelled", ignoreCase = true) &&
                !it.status.equals("Draft", ignoreCase = true) &&
                it.txnDate in window.startMs..window.endMs
        }

        val salesTxns = activeTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes }
        val saleReturnTxns = activeTxns.filter { it.docType == SalesDocTypes.CREDIT_NOTE }
        val purchaseTxns = activeTxns.filter { it.docType == SalesDocTypes.PURCHASE_BILL }
        val purchaseReturnTxns = activeTxns.filter { it.docType == SalesDocTypes.DEBIT_NOTE }

        val grossSales = salesTxns.sumOf { it.taxableSubtotalPaise }
        val saleReturns = saleReturnTxns.sumOf { it.taxableSubtotalPaise }
        val netSales = grossSales - saleReturns

        val grossPurchases = purchaseTxns.sumOf { it.taxableSubtotalPaise }
        val purchaseReturns = purchaseReturnTxns.sumOf { it.taxableSubtotalPaise }
        val netPurchases = grossPurchases - purchaseReturns

        val fyOpenings = openingBalances.filter { !it.isDeleted && it.fyCode == window.fyCode }
        val explicitOpeningStock = fyOpenings
            .filter { it.headType == Step7B1Constants.HEAD_STOCK }
            .sumOf { it.amountPaise }
        val openingStock = if (explicitOpeningStock > 0L) {
            explicitOpeningStock
        } else {
            items.filter { !it.isDeleted && it.itemType != "SERVICE" }
                .sumOf { it.openingStockQty.coerceAtLeast(0L) * it.purchasePricePaise }
        }

        val closingStock = if (!isPreviousPeriod) {
            val computed = computeClosingStockValuePaise(items, costLayers, costingMethod)
            // If no items exist in catalog yet but user entered Opening Stock in wizard, preserve Opening Stock as Closing Stock
            if (computed == 0L && items.none { !it.isDeleted && it.itemType != "SERVICE" } && explicitOpeningStock > 0L) {
                explicitOpeningStock
            } else {
                computed
            }
        } else {
            openingStock
        }

        // Expenses in window (excluding payroll-linked expenses which are accounted under Payroll Cost)
        val periodExpenses = expenses.filter {
            !it.isDeleted && it.expenseDate in window.startMs..window.endMs
        }
        val nonPayrollExpenses = periodExpenses.filter { !it.sourceType.equals("PAYROLL", ignoreCase = true) }
        val directExpList = nonPayrollExpenses.filter { AccountingHeadMapper.isDirectExpense(it.categoryName, accountMappings) }
        val indirectExpList = nonPayrollExpenses.filter { !AccountingHeadMapper.isDirectExpense(it.categoryName, accountMappings) }

        val directExpenses = directExpList.sumOf { if (it.isGstEnabled && it.taxablePaise > 0L) it.taxablePaise else it.amountPaise }

        val cogs = openingStock + netPurchases + directExpenses - closingStock
        val grossProfit = netSales - cogs
        val grossMarginBps = if (netSales > 0L) (grossProfit * 10_000L) / netSales else 0L

        // Indirect Expenses grouped by category
        val indirectLines = indirectExpList
            .groupBy { it.categoryName.ifBlank { "General Expenses" } }
            .map { (cat, list) ->
                StatementLineItem(
                    id = "ind_${cat.lowercase(Locale.ENGLISH).replace(Regex("[^a-z0-9]"), "_")}",
                    label = cat,
                    section = "Indirect Expenses",
                    amountPaise = list.sumOf { if (it.isGstEnabled && it.taxablePaise > 0L) it.taxablePaise else it.amountPaise },
                    drillDownExpenseIds = list.map { it.id }
                )
            }
            .sortedByDescending { it.amountPaise }
        val totalIndirectExpenses = indirectLines.sumOf { it.amountPaise }

        // Payroll Cost (approved/paid payroll lines in period, or payroll-linked expenses fallback)
        val periodPayrollLines = payrollLines.filter {
            !it.isDeleted &&
                it.lineStatus != "EXCLUDED" &&
                monthKeyInRange(it.monthKey, window.startMs, window.endMs)
        }
        val payrollExpensesFallback = periodExpenses.filter { it.sourceType.equals("PAYROLL", ignoreCase = true) }
        val payrollCost = if (periodPayrollLines.isNotEmpty()) {
            periodPayrollLines.sumOf { it.grossEarningsPaise }
        } else {
            payrollExpensesFallback.sumOf { it.amountPaise }
        }

        // Depreciation on Fixed Assets: prefer Step 7B-2 Fixed Asset Register when assets exist, else opening_balance fallback
        val activeRegisterAssets = fixedAssets.filter { !it.isDeleted && it.putToUseDateMs <= window.endMs }
        val useTaxDepr = taxSetting?.useTaxDepreciationInPnl == true
        val depreciation = if (includeDepreciation) {
            if (activeRegisterAssets.isNotEmpty()) {
                val sched = DepreciationScheduleEngine.computeSchedule(
                    fyCode = window.fyCode,
                    blocks = assetBlocks,
                    assets = activeRegisterAssets,
                    halfYearDaysDefault = taxSetting?.depreciationHalfYearDays ?: 180,
                    useTaxDepreciationInPnl = useTaxDepr,
                    fyStartMonth = fyStartMonth
                )
                sched.activePnlDepreciationPaise
            } else {
                fyOpenings.filter { it.headType == Step7B1Constants.HEAD_FIXED_ASSET && it.depreciationRateBps > 0 }
                    .sumOf { asset ->
                        (asset.amountPaise * asset.depreciationRateBps.toLong()) / 10_000L
                    }
            }
        } else 0L

        // Other Income
        val periodOtherIncome = otherIncomes.filter {
            !it.isDeleted && it.incomeDate in window.startMs..window.endMs
        }
        val otherIncomeTotal = periodOtherIncome.sumOf {
            if (it.isGstEnabled && it.taxablePaise > 0L) it.taxablePaise else it.amountPaise
        }

        val netProfit = grossProfit + otherIncomeTotal - totalIndirectExpenses - payrollCost - depreciation
        val netMarginBps = if (netSales > 0L) (netProfit * 10_000L) / netSales else 0L

        val tradingRows = listOf(
            StatementLineItem("pnl_sales", "Sales (Taxable)", "Trading", grossSales, drillDownTxnIds = salesTxns.map { it.id }),
            StatementLineItem("pnl_sale_ret", "Less: Sale Returns (Credit Notes)", "Trading", -saleReturns, drillDownTxnIds = saleReturnTxns.map { it.id }),
            StatementLineItem("pnl_net_sales", "Net Sales", "Trading", netSales, isSubtotal = true, drillDownTxnIds = (salesTxns + saleReturnTxns).map { it.id }),
            StatementLineItem("pnl_open_stock", "Opening Stock", "Trading", openingStock, drillDownNote = "Opening inventory for ${window.fyCode}"),
            StatementLineItem("pnl_purchases", "Purchases (Taxable)", "Trading", grossPurchases, drillDownTxnIds = purchaseTxns.map { it.id }),
            StatementLineItem("pnl_pur_ret", "Less: Purchase Returns (Debit Notes)", "Trading", -purchaseReturns, drillDownTxnIds = purchaseReturnTxns.map { it.id }),
            StatementLineItem("pnl_direct_exp", "Direct Expenses", "Trading", directExpenses, drillDownExpenseIds = directExpList.map { it.id }),
            StatementLineItem("pnl_close_stock", "Less: Closing Stock (${costingMethod.label})", "Trading", -closingStock, drillDownNote = "Valued using ${costingMethod.label}"),
            StatementLineItem("pnl_gross_profit", "Gross Profit (${formatBpsPct(grossMarginBps)})", "Trading", grossProfit, isSubtotal = true, isHighlight = true)
        )

        val pnlRows = buildList {
            add(StatementLineItem("pnl_gp_bf", "Gross Profit b/f", "P&L", grossProfit, isSubtotal = true))
            if (otherIncomeTotal > 0L) {
                add(StatementLineItem("pnl_other_inc", "Add: Other Income", "P&L", otherIncomeTotal, drillDownNote = "${periodOtherIncome.size} other income entries"))
            }
            addAll(indirectLines.map { it.copy(label = "Less: ${it.label}", amountPaise = -it.amountPaise) })
            if (payrollCost > 0L) {
                add(StatementLineItem("pnl_payroll", "Less: Staff Salaries & Payroll Cost", "P&L", -payrollCost, drillDownExpenseIds = payrollExpensesFallback.map { it.id }, drillDownNote = "${periodPayrollLines.size} payroll line(s)"))
            }
            if (includeDepreciation && depreciation > 0L) {
                add(StatementLineItem("pnl_depr", "Less: Depreciation on Fixed Assets", "P&L", -depreciation, drillDownNote = "Computed from Fixed Assets opening schedule"))
            }
            add(StatementLineItem("pnl_net_profit", "Net Profit (${formatBpsPct(netMarginBps)})", "P&L", netProfit, isSubtotal = true, isHighlight = true))
        }

        return ProfitAndLossReport(
            periodLabel = window.label,
            previousPeriodLabel = "",
            fyCode = window.fyCode,
            costingMethod = costingMethod,
            includeDepreciation = includeDepreciation,
            compareWithPrevious = false,
            grossSalesPaise = grossSales,
            saleReturnsPaise = saleReturns,
            netSalesPaise = netSales,
            openingStockPaise = openingStock,
            grossPurchasesPaise = grossPurchases,
            purchaseReturnsPaise = purchaseReturns,
            netPurchasesPaise = netPurchases,
            directExpensesPaise = directExpenses,
            closingStockPaise = closingStock,
            cogsPaise = cogs,
            grossProfitPaise = grossProfit,
            grossMarginBps = grossMarginBps,
            indirectExpenseLines = indirectLines,
            totalIndirectExpensesPaise = totalIndirectExpenses,
            payrollCostPaise = payrollCost,
            depreciationPaise = depreciation,
            otherIncomePaise = otherIncomeTotal,
            netProfitPaise = netProfit,
            netMarginBps = netMarginBps,
            tradingRows = tradingRows,
            pnlRows = pnlRows
        )
    }

    /**
     * Computes Balance Sheet as at [asOfDateMs] for [fyCode].
     * Always exposes "Difference in opening balances" if Assets != Liabilities + Equity (never hidden).
     */
    fun computeBalanceSheet(
        fyCode: String,
        asOfDateMs: Long,
        fyStartMonth: Int = 4,
        costingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
        includeDepreciation: Boolean = true,
        openingBalances: List<OpeningBalanceEntity>,
        capitalEntries: List<CapitalEntryEntity>,
        transactions: List<TxnEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        otherIncomes: List<OtherIncomeEntity>,
        parties: List<PartyEntity>,
        items: List<ItemEntity>,
        costLayers: List<StockCostLayerEntity>,
        bankAccounts: List<BankAccountEntity>,
        cashEntries: List<CashEntryEntity>,
        bankEntries: List<BankEntryEntity>,
        loans: List<LoanEntity>,
        payrollLines: List<PayrollLineEntity>,
        advanceLoans: List<AdvanceLoanEntity>,
        accountMappings: List<AccountHeadMappingEntity>,
        fixedAssets: List<FixedAssetEntity> = emptyList(),
        assetBlocks: List<AssetBlockEntity> = emptyList(),
        taxSetting: TaxSettingEntity? = null
    ): BalanceSheetReport {
        val fyYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, asOfDateMs, fyStartMonth)
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(fyYr, fyStartMonth)
        val effectiveEnd = minOf(asOfDateMs, fyEndMs)
        val pnlWindow = DateRangeWindow(fyStartMs, effectiveEnd, fyCode, fyCode)

        val pnl = computeProfitAndLoss(
            window = pnlWindow,
            fyStartMonth = fyStartMonth,
            costingMethod = costingMethod,
            includeDepreciation = includeDepreciation,
            compareWithPrevious = false,
            transactions = transactions,
            expenses = expenses,
            otherIncomes = otherIncomes,
            items = items,
            costLayers = costLayers,
            payrollLines = payrollLines,
            openingBalances = openingBalances,
            accountMappings = accountMappings,
            fixedAssets = fixedAssets,
            assetBlocks = assetBlocks,
            taxSetting = taxSetting
        )

        val fyOpenings = openingBalances.filter { !it.isDeleted && it.fyCode == fyCode }

        // --- Owner's Equity ---
        val openingCapital = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_CAPITAL }.sumOf { it.amountPaise }
        val periodCapEntries = capitalEntries.filter { !it.isDeleted && it.entryDateMs in fyStartMs..effectiveEnd }
        val capitalIntroduced = periodCapEntries.filter { it.entryType == Step7B1Constants.CAPITAL_INTRODUCED }.sumOf { it.amountPaise }
        val drawings = periodCapEntries.filter { it.entryType == Step7B1Constants.DRAWINGS }.sumOf { it.amountPaise }
        val closingCapital = openingCapital + capitalIntroduced + pnl.netProfitPaise - drawings

        // --- Cash & Bank ---
        val openCash = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_CASH }.sumOf { it.amountPaise }
        val periodCashFlow = cashEntries.filter { !it.isDeleted && it.entryDate in fyStartMs..effectiveEnd }
            .sumOf { if (it.direction == "IN") it.amountPaise else -it.amountPaise }
        val cashInHand = openCash + periodCashFlow

        val bankRows = mutableListOf<StatementLineItem>()
        val openBankEntries = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_BANK }
        val activeBanks = bankAccounts.filter { !it.isDeleted }
        if (activeBanks.isNotEmpty()) {
            activeBanks.forEach { bank ->
                val explicitOpen = openBankEntries.firstOrNull { it.accountRefId == bank.id }?.amountPaise ?: bank.openingBalancePaise
                val bankMov = bankEntries.filter { !it.isDeleted && it.bankAccountId == bank.id && it.entryDate in fyStartMs..effectiveEnd }
                    .sumOf { if (it.direction == "DEPOSIT") it.amountPaise else -it.amountPaise }
                val bal = explicitOpen + bankMov
                bankRows += StatementLineItem(
                    id = "bs_bank_${bank.id}",
                    label = "Bank: ${bank.accountName}",
                    section = "Assets",
                    amountPaise = bal,
                    drillDownNote = "Opening ${Money(explicitOpen).formatIndian()} + Net movement ${Money(bankMov).formatIndian()}"
                )
            }
            // Include any generic opening bank rows not mapped to an existing bankAccountId
            val unmappedOpenBanks = openBankEntries.filter { ob -> ob.accountRefId.isBlank() || activeBanks.none { it.id == ob.accountRefId } }
            unmappedOpenBanks.forEach { ob ->
                bankRows += StatementLineItem("bs_bank_${ob.id}", "Bank: ${ob.accountName}", "Assets", ob.amountPaise)
            }
        } else {
            openBankEntries.forEach { ob ->
                val bankMov = bankEntries.filter { !it.isDeleted && it.bankAccountId == ob.accountRefId && it.entryDate in fyStartMs..effectiveEnd }
                    .sumOf { if (it.direction == "DEPOSIT") it.amountPaise else -it.amountPaise }
                bankRows += StatementLineItem("bs_bank_${ob.id}", "Bank: ${ob.accountName}", "Assets", ob.amountPaise + bankMov)
            }
        }
        val totalBankBalances = bankRows.sumOf { it.amountPaise }

        // --- Sundry Debtors & Creditors ---
        val activeParties = parties.filter { !it.isDeleted }
        val openingDebtorsManual = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_DEBTORS }.sumOf { it.amountPaise }
        val openingCreditorsManual = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_CREDITORS }.sumOf { it.amountPaise }
        val partyDebtors = activeParties.filter { it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise }
        val partyCreditors = activeParties.filter { it.currentBalancePaise < 0L }.sumOf { abs(it.currentBalancePaise) }
        val sundryDebtors = if (activeParties.isNotEmpty()) partyDebtors else openingDebtorsManual
        val sundryCreditors = if (activeParties.isNotEmpty()) partyCreditors else openingCreditorsManual

        // --- Loans Taken & Loans Given ---
        val activeLoans = loans.filter { !it.isDeleted && it.status != "CLOSED" }
        val openLoansTaken = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_LOAN_TAKEN }.sumOf { it.amountPaise }
        val openLoansGiven = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_LOAN_GIVEN }.sumOf { it.amountPaise }
        val loansTaken = openLoansTaken + activeLoans.filter { it.loanType == "BORROWED" }.sumOf { it.outstandingPrincipalPaise }
        val loansGiven = openLoansGiven + activeLoans.filter { it.loanType == "LENT" }.sumOf { it.outstandingPrincipalPaise }

        // --- Fixed Assets (Net of Depreciation — Register feeds Balance Sheet when present) ---
        val activeRegisterAssets = fixedAssets.filter { !it.isDeleted && it.putToUseDateMs <= effectiveEnd }
        val fixedAssetsGross: Long
        val accumDepr: Long
        val fixedAssetsNet: Long
        if (activeRegisterAssets.isNotEmpty()) {
            val sched = DepreciationScheduleEngine.computeSchedule(
                fyCode = fyCode,
                blocks = assetBlocks,
                assets = activeRegisterAssets,
                halfYearDaysDefault = taxSetting?.depreciationHalfYearDays ?: 180,
                useTaxDepreciationInPnl = taxSetting?.useTaxDepreciationInPnl == true,
                fyStartMonth = fyStartMonth
            )
            fixedAssetsGross = sched.activeBalanceSheetGrossPaise
            accumDepr = if (includeDepreciation) sched.activePnlDepreciationPaise else 0L
            fixedAssetsNet = if (includeDepreciation) sched.activeBalanceSheetNetPaise else fixedAssetsGross
        } else {
            fixedAssetsGross = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_FIXED_ASSET }.sumOf { it.amountPaise }
            accumDepr = if (includeDepreciation) pnl.depreciationPaise else 0L
            fixedAssetsNet = (fixedAssetsGross - accumDepr).coerceAtLeast(0L)
        }

        // --- GST Payable vs GST Input Credit Balance ---
        val periodTxns = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) && !it.status.equals("Draft", ignoreCase = true) &&
                it.txnDate in fyStartMs..effectiveEnd
        }
        val outputGst = periodTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes }.sumOf { it.totalTaxPaise } -
            periodTxns.filter { it.docType == SalesDocTypes.CREDIT_NOTE }.sumOf { it.totalTaxPaise }
        val inputGst = periodTxns.filter { it.docType == SalesDocTypes.PURCHASE_BILL && it.itcEligible }.sumOf { it.totalTaxPaise } -
            periodTxns.filter { it.docType == SalesDocTypes.DEBIT_NOTE && it.itcEligible }.sumOf { it.totalTaxPaise } +
            expenses.filter { !it.isDeleted && it.isGstEnabled && it.itcEligible && it.expenseDate in fyStartMs..effectiveEnd }.sumOf { it.gstTotalPaise }
        val openGstPayable = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_GST_PAYABLE }.sumOf { it.amountPaise }
        val openGstItc = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_GST_ITC }.sumOf { it.amountPaise }
        val netGstLiability = (openGstPayable + outputGst) - (openGstItc + inputGst)
        val gstPayable = netGstLiability.coerceAtLeast(0L)
        val gstItcBalance = (-netGstLiability).coerceAtLeast(0L)

        // --- Advances & Outstanding Salaries ---
        val periodPayments = payments.filter { !it.isDeleted && it.paymentDate in fyStartMs..effectiveEnd }
        val customerAdvances = periodPayments.filter { it.paymentType == SalesDocTypes.PAYMENT_IN }.sumOf { it.unallocatedAdvancePaise }
        val supplierAdvances = periodPayments.filter { it.paymentType == SalesDocTypes.PAYMENT_OUT }.sumOf { it.unallocatedAdvancePaise }
        val staffAdvances = advanceLoans.filter { !it.isDeleted && it.status != "CLOSED" }.sumOf { it.remainingPaise }
        val advancesPaid = supplierAdvances + staffAdvances

        val outstandingSalaries = payrollLines.filter {
            !it.isDeleted && it.pendingPaise > 0L && monthKeyInRange(it.monthKey, fyStartMs, effectiveEnd)
        }.sumOf { it.pendingPaise }

        val otherAssets = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_OTHER_ASSET }.sumOf { it.amountPaise }
        val otherLiabilities = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_OTHER_LIABILITY }.sumOf { it.amountPaise }

        val totalLiabEq = closingCapital + loansTaken + sundryCreditors + gstPayable + customerAdvances + outstandingSalaries + otherLiabilities
        val totalAssets = cashInHand + totalBankBalances + sundryDebtors + pnl.closingStockPaise + fixedAssetsNet + loansGiven + advancesPaid + gstItcBalance + otherAssets
        val diff = totalAssets - totalLiabEq

        val liabilityRows = buildList {
            add(StatementLineItem("bs_open_cap", "Owner's Opening Capital", "Liabilities & Equity", openingCapital))
            if (capitalIntroduced > 0L) add(StatementLineItem("bs_cap_add", "Add: Capital Introduced", "Liabilities & Equity", capitalIntroduced, drillDownNote = "${periodCapEntries.count { it.entryType == Step7B1Constants.CAPITAL_INTRODUCED }} capital entries"))
            add(StatementLineItem("bs_profit", "Add: Current Period Net Profit", "Liabilities & Equity", pnl.netProfitPaise))
            if (drawings > 0L) add(StatementLineItem("bs_drawings", "Less: Owner Drawings", "Liabilities & Equity", -drawings, drillDownNote = "${periodCapEntries.count { it.entryType == Step7B1Constants.DRAWINGS }} drawing entries (excluded from P&L)"))
            add(StatementLineItem("bs_close_cap", "Closing Owner's Capital", "Liabilities & Equity", closingCapital, isSubtotal = true))
            if (loansTaken > 0L) add(StatementLineItem("bs_loans_taken", "Loans Taken (Borrowed)", "Liabilities & Equity", loansTaken))
            add(StatementLineItem("bs_creditors", "Sundry Creditors (Payables)", "Liabilities & Equity", sundryCreditors, drillDownNote = "${activeParties.count { it.currentBalancePaise < 0L }} suppliers"))
            if (gstPayable > 0L) add(StatementLineItem("bs_gst_pay", "GST Payable (Net)", "Liabilities & Equity", gstPayable))
            if (customerAdvances > 0L) add(StatementLineItem("bs_cust_adv", "Advances from Customers", "Liabilities & Equity", customerAdvances))
            if (outstandingSalaries > 0L) add(StatementLineItem("bs_out_sal", "Outstanding Salaries", "Liabilities & Equity", outstandingSalaries))
            if (otherLiabilities > 0L) add(StatementLineItem("bs_other_liab", "Other Liabilities", "Liabilities & Equity", otherLiabilities))
            if (diff > 0L) {
                add(StatementLineItem("bs_diff_liab", "Difference in opening balances", "Liabilities & Equity", diff, isHighlight = true, drillDownNote = "Open Settings > Data > Opening balances wizard to reconcile"))
            }
            add(StatementLineItem("bs_total_liab", "Total Liabilities & Equity", "Liabilities & Equity", totalLiabEq + diff.coerceAtLeast(0L), isSubtotal = true, isHighlight = true))
        }

        val assetRows = buildList {
            add(StatementLineItem("bs_cash", "Cash in Hand", "Assets", cashInHand, drillDownNote = "Opening ${Money(openCash).formatIndian()} + Net cash flow"))
            if (bankRows.isNotEmpty()) {
                addAll(bankRows)
            } else {
                add(StatementLineItem("bs_bank_zero", "Bank Accounts", "Assets", 0L))
            }
            add(StatementLineItem("bs_debtors", "Sundry Debtors (Receivables)", "Assets", sundryDebtors, drillDownNote = "${activeParties.count { it.currentBalancePaise > 0L }} customers"))
            add(StatementLineItem("bs_stock", "Closing Stock (${costingMethod.label})", "Assets", pnl.closingStockPaise, drillDownNote = "Valued via ${costingMethod.label}"))
            if (fixedAssetsGross > 0L) {
                add(StatementLineItem("bs_fixed_net", "Fixed Assets (Net of Depreciation)", "Assets", fixedAssetsNet, drillDownNote = "Gross ${Money(fixedAssetsGross).formatIndian()} less Depr ${Money(accumDepr).formatIndian()}"))
            }
            if (loansGiven > 0L) add(StatementLineItem("bs_loans_given", "Loans Given", "Assets", loansGiven))
            if (advancesPaid > 0L) add(StatementLineItem("bs_adv_paid", "Advances Paid (Suppliers & Staff)", "Assets", advancesPaid))
            if (gstItcBalance > 0L) add(StatementLineItem("bs_gst_itc", "GST Input Credit Balance", "Assets", gstItcBalance))
            if (otherAssets > 0L) add(StatementLineItem("bs_other_asset", "Other Assets", "Assets", otherAssets))
            if (diff < 0L) {
                add(StatementLineItem("bs_diff_asset", "Difference in opening balances", "Assets", abs(diff), isHighlight = true, drillDownNote = "Open Settings > Data > Opening balances wizard to reconcile"))
            }
            add(StatementLineItem("bs_total_assets", "Total Assets", "Assets", totalAssets + (-diff).coerceAtLeast(0L), isSubtotal = true, isHighlight = true))
        }

        return BalanceSheetReport(
            asOfDateMs = effectiveEnd,
            fyCode = fyCode,
            costingMethod = costingMethod,
            includeDepreciation = includeDepreciation,
            openingCapitalPaise = openingCapital,
            capitalIntroducedPaise = capitalIntroduced,
            currentYearProfitPaise = pnl.netProfitPaise,
            drawingsPaise = drawings,
            closingCapitalPaise = closingCapital,
            loansTakenPaise = loansTaken,
            sundryCreditorsPaise = sundryCreditors,
            gstPayablePaise = gstPayable,
            customerAdvancesPaise = customerAdvances,
            outstandingSalariesPaise = outstandingSalaries,
            otherLiabilitiesPaise = otherLiabilities,
            totalLiabilitiesAndEquityPaise = totalLiabEq,
            cashInHandPaise = cashInHand,
            bankBalancesTotalPaise = totalBankBalances,
            sundryDebtorsPaise = sundryDebtors,
            closingStockPaise = pnl.closingStockPaise,
            fixedAssetsGrossPaise = fixedAssetsGross,
            accumulatedDepreciationPaise = accumDepr,
            fixedAssetsNetPaise = fixedAssetsNet,
            loansGivenPaise = loansGiven,
            advancesPaidPaise = advancesPaid,
            gstInputCreditPaise = gstItcBalance,
            otherAssetsPaise = otherAssets,
            totalAssetsPaise = totalAssets,
            differencePaise = diff,
            liabilityRows = liabilityRows,
            assetRows = assetRows
        )
    }

    /**
     * Computes Trial Balance (Debit vs Credit account heads) strictly consistent with P&L and Balance Sheet.
     * Note: Because Inventory adjustment (Closing Stock - Opening Stock) flows into P&L & Balance Sheet,
     * the Trial Balance lists Opening Stock on Debit (standard pre-closing TB) OR Stock Adjustment
     * so Total Debits == Total Credits whenever opening balances and transactions balance!
     */
    fun computeTrialBalance(
        window: DateRangeWindow,
        fyStartMonth: Int = 4,
        costingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
        includeDepreciation: Boolean = true,
        openingBalances: List<OpeningBalanceEntity>,
        capitalEntries: List<CapitalEntryEntity>,
        transactions: List<TxnEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        otherIncomes: List<OtherIncomeEntity>,
        parties: List<PartyEntity>,
        items: List<ItemEntity>,
        costLayers: List<StockCostLayerEntity>,
        bankAccounts: List<BankAccountEntity>,
        cashEntries: List<CashEntryEntity>,
        bankEntries: List<BankEntryEntity>,
        loans: List<LoanEntity>,
        payrollLines: List<PayrollLineEntity>,
        advanceLoans: List<AdvanceLoanEntity>,
        accountMappings: List<AccountHeadMappingEntity>,
        fixedAssets: List<FixedAssetEntity> = emptyList(),
        assetBlocks: List<AssetBlockEntity> = emptyList(),
        taxSetting: TaxSettingEntity? = null
    ): TrialBalanceReport {
        val pnl = computeProfitAndLoss(
            window, fyStartMonth, costingMethod, includeDepreciation, false,
            transactions, expenses, otherIncomes, items, costLayers, payrollLines, openingBalances, accountMappings,
            fixedAssets, assetBlocks, taxSetting
        )
        val bs = computeBalanceSheet(
            window.fyCode, window.endMs, fyStartMonth, costingMethod, includeDepreciation,
            openingBalances, capitalEntries, transactions, payments, expenses, otherIncomes,
            parties, items, costLayers, bankAccounts, cashEntries, bankEntries, loans, payrollLines, advanceLoans, accountMappings,
            fixedAssets, assetBlocks, taxSetting
        )

        val rows = mutableListOf<TrialBalanceRow>()
        fun addHead(id: String, head: String, group: String, signedDebit: Long, note: String = "") {
            if (signedDebit == 0L) return
            if (signedDebit > 0L) {
                rows += TrialBalanceRow(id, head, group, debitPaise = signedDebit, creditPaise = 0L, drillDownNote = note)
            } else {
                rows += TrialBalanceRow(id, head, group, debitPaise = 0L, creditPaise = abs(signedDebit), drillDownNote = note)
            }
        }

        // Assets (normally Debit)
        addHead("tb_cash", "Cash in Hand", "Current Assets", bs.cashInHandPaise)
        addHead("tb_bank", "Bank Accounts", "Current Assets", bs.bankBalancesTotalPaise)
        addHead("tb_debtors", "Sundry Debtors", "Current Assets", bs.sundryDebtorsPaise)
        addHead("tb_open_stock", "Opening Stock", "Inventory", pnl.openingStockPaise)
        val stockChange = pnl.closingStockPaise - pnl.openingStockPaise
        if (stockChange != 0L) {
            // Double-entry inventory adjustment: Dr Closing Stock Change / Cr Trading Stock Reserve
            addHead("tb_stock_adj_asset", "Inventory Change (Closing vs Opening)", "Inventory", stockChange)
            addHead("tb_stock_adj_pnl", "Closing Stock Credit (Trading)", "Trading", -stockChange)
        }
        addHead("tb_fixed_gross", "Fixed Assets (Gross)", "Fixed Assets", bs.fixedAssetsGrossPaise)
        if (bs.accumulatedDepreciationPaise > 0L) {
            addHead("tb_accum_depr", "Accumulated Depreciation", "Fixed Assets", -bs.accumulatedDepreciationPaise)
        }
        addHead("tb_loans_given", "Loans Given", "Assets", bs.loansGivenPaise)
        addHead("tb_adv_paid", "Advances Paid", "Current Assets", bs.advancesPaidPaise)
        addHead("tb_gst_itc", "GST Input Credit Balance", "Current Assets", bs.gstInputCreditPaise)
        addHead("tb_other_assets", "Other Assets", "Assets", bs.otherAssetsPaise)

        // Liabilities & Capital (normally Credit -> negative signedDebit)
        addHead("tb_open_cap", "Owner's Opening Capital", "Capital", -bs.openingCapitalPaise)
        addHead("tb_cap_intro", "Capital Introduced", "Capital", -bs.capitalIntroducedPaise)
        addHead("tb_drawings", "Owner Drawings", "Capital", bs.drawingsPaise)
        addHead("tb_loans_taken", "Loans Taken", "Liabilities", -bs.loansTakenPaise)
        addHead("tb_creditors", "Sundry Creditors", "Current Liabilities", -bs.sundryCreditorsPaise)
        addHead("tb_gst_pay", "GST Payable", "Current Liabilities", -bs.gstPayablePaise)
        addHead("tb_cust_adv", "Advances from Customers", "Current Liabilities", -bs.customerAdvancesPaise)
        addHead("tb_out_sal", "Outstanding Salaries", "Current Liabilities", -bs.outstandingSalariesPaise)
        addHead("tb_other_liab", "Other Liabilities", "Liabilities", -bs.otherLiabilitiesPaise)

        // Trading & P&L Heads
        addHead("tb_sales", "Sales (Net of Returns)", "Revenue", -pnl.netSalesPaise)
        addHead("tb_other_inc", "Other Income", "Revenue", -pnl.otherIncomePaise)
        addHead("tb_purchases", "Purchases (Net of Returns)", "Direct Costs", pnl.netPurchasesPaise)
        addHead("tb_direct_exp", "Direct Expenses", "Direct Costs", pnl.directExpensesPaise)
        pnl.indirectExpenseLines.forEach { ind ->
            addHead("tb_${ind.id}", ind.label, "Indirect Expenses", ind.amountPaise)
        }
        addHead("tb_payroll", "Staff Salaries & Payroll", "Indirect Expenses", pnl.payrollCostPaise)
        addHead("tb_depr_exp", "Depreciation Expense", "Indirect Expenses", pnl.depreciationPaise)

        val totalDr = rows.sumOf { it.debitPaise }
        val totalCr = rows.sumOf { it.creditPaise }
        val diff = totalDr - totalCr

        return TrialBalanceReport(
            periodLabel = window.label,
            fyCode = window.fyCode,
            rows = rows,
            totalDebitPaise = totalDr,
            totalCreditPaise = totalCr,
            differencePaise = diff
        )
    }

    /**
     * Computes Cash Flow Statement grouped by Operating, Investing, and Financing activities.
     */
    fun computeCashFlowStatement(
        window: DateRangeWindow,
        openingBalances: List<OpeningBalanceEntity>,
        capitalEntries: List<CapitalEntryEntity>,
        cashEntries: List<CashEntryEntity>,
        bankEntries: List<BankEntryEntity>,
        bankAccounts: List<BankAccountEntity>,
        loans: List<LoanEntity>,
        loanSchedules: List<LoanScheduleEntity>
    ): CashFlowReport {
        val fyOpenings = openingBalances.filter { !it.isDeleted && it.fyCode == window.fyCode }
        val openCash = fyOpenings.filter { it.headType == Step7B1Constants.HEAD_CASH }.sumOf { it.amountPaise }
        val openBank = if (fyOpenings.any { it.headType == Step7B1Constants.HEAD_BANK }) {
            fyOpenings.filter { it.headType == Step7B1Constants.HEAD_BANK }.sumOf { it.amountPaise }
        } else {
            bankAccounts.filter { !it.isDeleted }.sumOf { it.openingBalancePaise }
        }

        // Prior cash/bank movements before window.startMs inside same FY
        val priorCash = cashEntries.filter { !it.isDeleted && it.entryDate < window.startMs }
            .sumOf { if (it.direction == "IN") it.amountPaise else -it.amountPaise }
        val priorBank = bankEntries.filter { !it.isDeleted && it.entryDate < window.startMs }
            .sumOf { if (it.direction == "DEPOSIT") it.amountPaise else -it.amountPaise }
        val openingTotal = openCash + openBank + priorCash + priorBank

        val pCash = cashEntries.filter { !it.isDeleted && it.entryDate in window.startMs..window.endMs }
        val pBank = bankEntries.filter { !it.isDeleted && it.entryDate in window.startMs..window.endMs }

        // Exclude inter-account transfers (TRANSFER_IN / TRANSFER_OUT) because they net to 0 across cash+bank
        val nonTransferCash = pCash.filter { it.entryType !in setOf("TRANSFER_IN", "TRANSFER_OUT") }
        val nonTransferBank = pBank.filter { it.entryType !in setOf("TRANSFER_IN", "TRANSFER_OUT") }

        val customerReceipts = nonTransferCash.filter { it.direction == "IN" && it.entryType in setOf("SALE", "PAYMENT_IN") }.sumOf { it.amountPaise } +
            nonTransferBank.filter { it.direction == "DEPOSIT" && it.entryType in setOf("SALE", "PAYMENT_IN", "CHEQUE_CLEAR") }.sumOf { it.amountPaise }

        val supplierPayments = nonTransferCash.filter { it.direction == "OUT" && it.entryType in setOf("PURCHASE", "PAYMENT_OUT") }.sumOf { it.amountPaise } +
            nonTransferBank.filter { it.direction == "WITHDRAWAL" && it.entryType in setOf("PURCHASE", "PAYMENT_OUT") }.sumOf { it.amountPaise }

        val operatingExpensesPaid = nonTransferCash.filter { it.direction == "OUT" && it.entryType in setOf("EXPENSE", "PAYROLL") }.sumOf { it.amountPaise } +
            nonTransferBank.filter { it.direction == "WITHDRAWAL" && it.entryType in setOf("EXPENSE", "PAYROLL", "BANK_CHARGE") }.sumOf { it.amountPaise }

        val otherOperatingIn = nonTransferCash.filter { it.direction == "IN" && it.entryType in setOf("OTHER_INCOME", "MANUAL", "ADJUSTMENT") }.sumOf { it.amountPaise } +
            nonTransferBank.filter { it.direction == "DEPOSIT" && it.entryType in setOf("OTHER_INCOME", "INTEREST", "DEPOSIT") }.sumOf { it.amountPaise }

        val otherOperatingOut = nonTransferCash.filter { it.direction == "OUT" && it.entryType in setOf("MANUAL", "ADJUSTMENT") }.sumOf { it.amountPaise } +
            nonTransferBank.filter { it.direction == "WITHDRAWAL" && it.entryType in setOf("WITHDRAWAL") }.sumOf { it.amountPaise }

        val operatingRows = listOf(
            StatementLineItem("cf_cust_in", "Cash Received from Customers", "Operating", customerReceipts),
            StatementLineItem("cf_sup_out", "Cash Paid to Suppliers", "Operating", -supplierPayments),
            StatementLineItem("cf_exp_out", "Operating Expenses & Salaries Paid", "Operating", -operatingExpensesPaid),
            StatementLineItem("cf_other_in", "Other Operating Receipts", "Operating", otherOperatingIn - otherOperatingOut)
        )
        val netOperating = operatingRows.sumOf { it.amountPaise }

        // Investing Activities: Loans Given / Fixed Asset flows
        val loansGivenOut = loans.filter { !it.isDeleted && it.loanType == "LENT" && it.startDate in window.startMs..window.endMs }.sumOf { it.principalPaise }
        val investingRows = listOf(
            StatementLineItem("cf_loans_given", "Loans Given / Investments", "Investing", -loansGivenOut)
        )
        val netInvesting = investingRows.sumOf { it.amountPaise }

        // Financing Activities: Owner Capital Introduced, Drawings, Loans Taken & Principal Repaid
        val periodCap = capitalEntries.filter { !it.isDeleted && it.entryDateMs in window.startMs..window.endMs }
        val capIn = periodCap.filter { it.entryType == Step7B1Constants.CAPITAL_INTRODUCED }.sumOf { it.amountPaise }
        val drawOut = periodCap.filter { it.entryType == Step7B1Constants.DRAWINGS }.sumOf { it.amountPaise }
        val loansBorrowedIn = loans.filter { !it.isDeleted && it.loanType == "BORROWED" && it.startDate in window.startMs..window.endMs }.sumOf { it.principalPaise }
        val loanPrincipalRepaid = loanSchedules.filter { !it.isDeleted && it.status == "PAID" && it.paidDate in window.startMs..window.endMs }.sumOf { it.principalComponentPaise }

        val financingRows = listOf(
            StatementLineItem("cf_cap_in", "Owner Capital Introduced", "Financing", capIn),
            StatementLineItem("cf_draw_out", "Owner Drawings", "Financing", -drawOut),
            StatementLineItem("cf_loan_in", "Loans Borrowed", "Financing", loansBorrowedIn),
            StatementLineItem("cf_loan_repay", "Loan Principal Repaid", "Financing", -loanPrincipalRepaid)
        )
        val netFinancing = financingRows.sumOf { it.amountPaise }
        val netChange = netOperating + netInvesting + netFinancing

        return CashFlowReport(
            periodLabel = window.label,
            fyCode = window.fyCode,
            openingCashAndBankPaise = openingTotal,
            operatingRows = operatingRows,
            netOperatingPaise = netOperating,
            investingRows = investingRows,
            netInvestingPaise = netInvesting,
            financingRows = financingRows,
            netFinancingPaise = netFinancing,
            netCashChangePaise = netChange,
            closingCashAndBankPaise = openingTotal + netChange
        )
    }

    /**
     * Builds the FY Closing Snapshot and the next Financial Year's OpeningBalanceEntity list
     * without mutating or deleting any historical transactions.
     */
    fun buildFyClosingData(
        companyId: String,
        fyCode: String,
        fyStartMonth: Int,
        bs: BalanceSheetReport,
        bankAccounts: List<BankAccountEntity>,
        bankEntries: List<BankEntryEntity>,
        openingBalances: List<OpeningBalanceEntity>,
        checklistJson: String,
        notes: String,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<FyClosingSnapshotEntity, List<OpeningBalanceEntity>> {
        val fyYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, nowMs, fyStartMonth)
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(fyYr, fyStartMonth)
        val nextFyCode = FinancialYearRangeHelper.fyCodeFor(fyYr + 1)
        val (nextFyStartMs, _) = FinancialYearRangeHelper.fyBoundsMs(fyYr + 1, fyStartMonth)

        val snapshot = FyClosingSnapshotEntity(
            id = "fycls_${companyId}_${fyCode.replace(" ", "_")}",
            companyId = companyId,
            fyCode = fyCode,
            fyStartMs = fyStartMs,
            fyEndMs = fyEndMs,
            closedAtMs = nowMs,
            isLocked = false,
            closingCashPaise = bs.cashInHandPaise,
            closingBankTotalPaise = bs.bankBalancesTotalPaise,
            closingStockPaise = bs.closingStockPaise,
            closingDebtorsPaise = bs.sundryDebtorsPaise,
            closingCreditorsPaise = bs.sundryCreditorsPaise,
            closingLoansTakenPaise = bs.loansTakenPaise,
            closingLoansGivenPaise = bs.loansGivenPaise,
            closingFixedAssetsPaise = bs.fixedAssetsNetPaise,
            closingGstPayablePaise = bs.gstPayablePaise,
            closingGstItcPaise = bs.gstInputCreditPaise,
            netProfitPaise = bs.currentYearProfitPaise,
            drawingsPaise = bs.drawingsPaise,
            capitalIntroducedPaise = bs.capitalIntroducedPaise,
            closingCapitalPaise = bs.closingCapitalPaise,
            checklistJson = checklistJson,
            notes = notes,
            createdAt = nowMs,
            updatedAt = nowMs
        )

        val nextOpenings = mutableListOf<OpeningBalanceEntity>()
        fun addNext(key: String, headType: String, name: String, amount: Long, side: String, refId: String = "", depBps: Int = 0) {
            if (amount == 0L) return
            nextOpenings += OpeningBalanceEntity(
                id = "ob_${companyId}_${nextFyCode.replace(" ", "_")}_$key",
                companyId = companyId,
                fyCode = nextFyCode,
                asOfDateMs = nextFyStartMs,
                headType = headType,
                accountRefId = refId,
                accountName = name,
                amountPaise = amount,
                side = side,
                depreciationRateBps = depBps,
                notes = "Carried forward from $fyCode closing",
                createdAt = nowMs,
                updatedAt = nowMs
            )
        }

        addNext("cash", Step7B1Constants.HEAD_CASH, "Cash in Hand", bs.cashInHandPaise, Step7B1Constants.SIDE_ASSET)
        val activeBanks = bankAccounts.filter { !it.isDeleted }
        if (activeBanks.isNotEmpty()) {
            val prevOpenBanks = openingBalances.filter { !it.isDeleted && it.fyCode == fyCode && it.headType == Step7B1Constants.HEAD_BANK }
            activeBanks.forEach { bank ->
                val openB = prevOpenBanks.firstOrNull { it.accountRefId == bank.id }?.amountPaise ?: bank.openingBalancePaise
                val mov = bankEntries.filter { !it.isDeleted && it.bankAccountId == bank.id && it.entryDate in fyStartMs..fyEndMs }
                    .sumOf { if (it.direction == "DEPOSIT") it.amountPaise else -it.amountPaise }
                addNext("bank_${bank.id}", Step7B1Constants.HEAD_BANK, bank.accountName, openB + mov, Step7B1Constants.SIDE_ASSET, bank.id)
            }
        } else {
            addNext("bank_total", Step7B1Constants.HEAD_BANK, "Bank Accounts", bs.bankBalancesTotalPaise, Step7B1Constants.SIDE_ASSET)
        }
        addNext("stock", Step7B1Constants.HEAD_STOCK, "Opening Stock", bs.closingStockPaise, Step7B1Constants.SIDE_ASSET)
        addNext("debtors", Step7B1Constants.HEAD_DEBTORS, "Sundry Debtors", bs.sundryDebtorsPaise, Step7B1Constants.SIDE_ASSET)
        addNext("fixed", Step7B1Constants.HEAD_FIXED_ASSET, "Fixed Assets", bs.fixedAssetsNetPaise, Step7B1Constants.SIDE_ASSET, depBps = 1000)
        addNext("loans_given", Step7B1Constants.HEAD_LOAN_GIVEN, "Loans Given", bs.loansGivenPaise, Step7B1Constants.SIDE_ASSET)
        addNext("gst_itc", Step7B1Constants.HEAD_GST_ITC, "GST Input Credit", bs.gstInputCreditPaise, Step7B1Constants.SIDE_ASSET)
        addNext("other_assets", Step7B1Constants.HEAD_OTHER_ASSET, "Other Assets & Advances", bs.otherAssetsPaise + bs.advancesPaidPaise, Step7B1Constants.SIDE_ASSET)

        addNext("capital", Step7B1Constants.HEAD_CAPITAL, "Owner's Opening Capital", bs.closingCapitalPaise, Step7B1Constants.SIDE_EQUITY)
        addNext("loans_taken", Step7B1Constants.HEAD_LOAN_TAKEN, "Loans Taken", bs.loansTakenPaise, Step7B1Constants.SIDE_LIABILITY)
        addNext("creditors", Step7B1Constants.HEAD_CREDITORS, "Sundry Creditors", bs.sundryCreditorsPaise, Step7B1Constants.SIDE_LIABILITY)
        addNext("gst_payable", Step7B1Constants.HEAD_GST_PAYABLE, "GST Payable", bs.gstPayablePaise, Step7B1Constants.SIDE_LIABILITY)
        addNext("other_liab", Step7B1Constants.HEAD_OTHER_LIABILITY, "Other Liabilities & Advances", bs.otherLiabilitiesPaise + bs.customerAdvancesPaise + bs.outstandingSalariesPaise, Step7B1Constants.SIDE_LIABILITY)

        return snapshot to nextOpenings
    }

    private fun monthKeyInRange(monthKey: String, startMs: Long, endMs: Long): Boolean {
        val parts = monthKey.split("-")
        val yr = parts.getOrNull(0)?.toIntOrNull() ?: return false
        val mo = parts.getOrNull(1)?.toIntOrNull() ?: return false
        val midMonth = Calendar.getInstance().apply {
            set(Calendar.YEAR, yr)
            set(Calendar.MONTH, (mo - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 15)
        }.timeInMillis
        return midMonth in startMs..endMs
    }

    fun formatBpsPct(bps: Long): String {
        val sign = if (bps < 0L) "-" else ""
        val absVal = abs(bps)
        val whole = absVal / 100L
        val frac = (absVal % 100L).toString().padStart(2, '0')
        return "$sign$whole.$frac%"
    }
}
