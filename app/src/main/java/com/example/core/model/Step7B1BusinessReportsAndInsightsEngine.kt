package com.example.core.model

import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// STEP 7B-1: BUSINESS REPORTS ENGINE & OFFLINE BUSINESS INSIGHTS ENGINE
// Strictly pure Kotlin, integer paise (Long), zero network, zero UI math.
// ============================================================================

data class GroupedBusinessMetricRow(
    val key: String,
    val label: String,
    val subtitle: String = "",
    val count: Int = 0,
    val qty: Long = 0L,
    val taxablePaise: Long = 0L,
    val taxPaise: Long = 0L,
    val totalPaise: Long = 0L,
    val costPaise: Long = 0L,
    val profitPaise: Long = 0L,
    val marginBps: Long = 0L,
    val discountPaise: Long = 0L,
    val previousTotalPaise: Long = 0L
) {
    val variancePaise: Long get() = totalPaise - previousTotalPaise
}

data class MonthComparisonRow(
    val monthKey: String,
    val monthLabel: String,
    val salesPaise: Long,
    val purchasesPaise: Long,
    val expensesPaise: Long,
    val estimatedProfitPaise: Long
)

enum class InsightSeverity { POSITIVE, WARNING, NEUTRAL }

data class BusinessInsight(
    val id: String,
    val title: String,
    val subtitle: String,
    val metricBadge: String,
    val severity: InsightSeverity,
    val targetReportId: String
)

object BusinessReportsEngine {

    private val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.ENGLISH)
    private val monthLabelFmt = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)

    private fun validTxnsIn(txns: List<TxnEntity>, window: DateRangeWindow): List<TxnEntity> =
        txns.filter {
            !it.isDeleted &&
                !it.status.equals("Cancelled", ignoreCase = true) &&
                !it.status.equals("Draft", ignoreCase = true) &&
                it.txnDate in window.startMs..window.endMs
        }

    fun saleByItem(
        txns: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        items: List<ItemEntity>,
        window: DateRangeWindow,
        categoryFilter: String = "All"
    ): List<GroupedBusinessMetricRow> {
        val itemMap = items.associateBy { it.id }
        val salesMap = validTxnsIn(txns, window)
            .filter { it.docType in SalesDocTypes.salesRevenueTypes }
            .associateBy { it.id }
        val lines = txnLines.filter { !it.isDeleted && it.txnId in salesMap }
            .filter { ln ->
                categoryFilter == "All" ||
                    (itemMap[ln.itemId]?.categoryName.orEmpty().ifBlank { "Uncategorised" }).equals(categoryFilter, ignoreCase = true)
            }
        return lines.groupBy { ln -> ln.itemId.ifBlank { ln.itemName } }.map { (k, grp) ->
            val first = grp.first()
            val item = itemMap[first.itemId]
            val qty = grp.sumOf { it.qty }
            val taxable = grp.sumOf { it.taxablePaise }
            val tax = grp.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise }
            val total = grp.sumOf { it.lineTotalPaise }
            val cost = grp.sumOf { ln -> ln.qty * (item?.purchasePricePaise ?: 0L) }
            val profit = taxable - cost
            val margin = if (taxable > 0L) (profit * 10_000L) / taxable else 0L
            GroupedBusinessMetricRow(
                key = k,
                label = first.itemName.ifBlank { item?.name ?: "Item" },
                subtitle = item?.categoryName.orEmpty().ifBlank { "General" },
                count = grp.map { it.txnId }.distinct().size,
                qty = qty,
                taxablePaise = taxable,
                taxPaise = tax,
                totalPaise = total,
                costPaise = cost,
                profitPaise = profit,
                marginBps = margin,
                discountPaise = grp.sumOf { it.discountPaise }
            )
        }.sortedByDescending { it.totalPaise }
    }

    fun saleByCategory(
        txns: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        items: List<ItemEntity>,
        window: DateRangeWindow
    ): List<GroupedBusinessMetricRow> {
        val byItem = saleByItem(txns, txnLines, items, window)
        return byItem.groupBy { it.subtitle.ifBlank { "Uncategorised" } }.map { (cat, rows) ->
            val taxable = rows.sumOf { it.taxablePaise }
            val cost = rows.sumOf { it.costPaise }
            val profit = taxable - cost
            val margin = if (taxable > 0L) (profit * 10_000L) / taxable else 0L
            GroupedBusinessMetricRow(
                key = cat,
                label = cat,
                subtitle = "${rows.size} item(s)",
                count = rows.sumOf { it.count },
                qty = rows.sumOf { it.qty },
                taxablePaise = taxable,
                taxPaise = rows.sumOf { it.taxPaise },
                totalPaise = rows.sumOf { it.totalPaise },
                costPaise = cost,
                profitPaise = profit,
                marginBps = margin,
                discountPaise = rows.sumOf { it.discountPaise }
            )
        }.sortedByDescending { it.totalPaise }
    }

    fun saleBySalesperson(
        txns: List<TxnEntity>,
        window: DateRangeWindow,
        salespersonFilter: String = "All"
    ): List<GroupedBusinessMetricRow> {
        val sales = validTxnsIn(txns, window)
            .filter { it.docType in SalesDocTypes.salesRevenueTypes }
            .filter { salespersonFilter == "All" || it.soldBy.ifBlank { "Owner / Unassigned" }.equals(salespersonFilter, ignoreCase = true) }
        return sales.groupBy { it.soldBy.ifBlank { "Owner / Unassigned" } }.map { (person, list) ->
            val taxable = list.sumOf { it.taxableSubtotalPaise }
            val profit = list.sumOf { it.grossProfitPaise }
            val margin = if (taxable > 0L) (profit * 10_000L) / taxable else 0L
            GroupedBusinessMetricRow(
                key = person,
                label = person,
                count = list.size,
                taxablePaise = taxable,
                taxPaise = list.sumOf { it.totalTaxPaise },
                totalPaise = list.sumOf { it.grandTotalPaise },
                costPaise = list.sumOf { it.totalCostPaise },
                profitPaise = profit,
                marginBps = margin,
                discountPaise = list.sumOf { it.lineDiscountTotalPaise + it.invoiceDiscountPaise }
            )
        }.sortedByDescending { it.totalPaise }
    }

    fun partyWiseProfitAndLoss(
        txns: List<TxnEntity>,
        window: DateRangeWindow
    ): List<GroupedBusinessMetricRow> {
        val valid = validTxnsIn(txns, window)
        val sales = valid.filter { it.docType in SalesDocTypes.salesRevenueTypes }
        val returns = valid.filter { it.docType == SalesDocTypes.CREDIT_NOTE }
        val allParties = (sales + returns).map { it.partyId.ifBlank { it.partyName } }.distinct()
        return allParties.map { key ->
            val pSales = sales.filter { it.partyId.ifBlank { it.partyName } == key }
            val pRet = returns.filter { it.partyId.ifBlank { it.partyName } == key }
            val name = (pSales.firstOrNull() ?: pRet.firstOrNull())?.partyName.orEmpty().ifBlank { "Walk-in Customer" }
            val netTaxable = pSales.sumOf { it.taxableSubtotalPaise } - pRet.sumOf { it.taxableSubtotalPaise }
            val netTotal = pSales.sumOf { it.grandTotalPaise } - pRet.sumOf { it.grandTotalPaise }
            val netCost = pSales.sumOf { it.totalCostPaise } - pRet.sumOf { it.totalCostPaise }
            val profit = netTaxable - netCost
            val margin = if (netTaxable > 0L) (profit * 10_000L) / netTaxable else 0L
            GroupedBusinessMetricRow(
                key = key,
                label = name,
                subtitle = "${pSales.size} inv / ${pRet.size} ret",
                count = pSales.size,
                taxablePaise = netTaxable,
                taxPaise = pSales.sumOf { it.totalTaxPaise } - pRet.sumOf { it.totalTaxPaise },
                totalPaise = netTotal,
                costPaise = netCost,
                profitPaise = profit,
                marginBps = margin
            )
        }.sortedByDescending { it.profitPaise }
    }

    fun slowMovingItems(
        items: List<ItemEntity>,
        stockLedger: List<StockLedgerEntity>,
        thresholdDays: Int = 60,
        nowMs: Long = System.currentTimeMillis()
    ): List<GroupedBusinessMetricRow> {
        val cutoffMs = nowMs - thresholdDays.coerceAtLeast(1).toLong() * 24L * 60L * 60L * 1000L
        val lastOutByItem = stockLedger
            .filter { !it.isDeleted && it.qtyDelta < 0L }
            .groupBy { it.itemId }
            .mapValues { (_, list) -> list.maxOf { it.movementDate } }

        return items.filter { !it.isDeleted && it.itemType != "SERVICE" && it.currentStockQty > 0L }
            .mapNotNull { item ->
                val lastOut = lastOutByItem[item.id] ?: 0L
                val isSlow = lastOut == 0L || lastOut < cutoffMs
                if (!isSlow) return@mapNotNull null
                val daysIdle = if (lastOut > 0L) ((nowMs - lastOut) / (24L * 60L * 60L * 1000L)).toInt() else thresholdDays
                val stockVal = item.currentStockQty * item.purchasePricePaise
                GroupedBusinessMetricRow(
                    key = item.id,
                    label = item.name,
                    subtitle = if (lastOut == 0L) "No sale recorded" else "Idle $daysIdle days",
                    count = daysIdle,
                    qty = item.currentStockQty,
                    totalPaise = stockVal,
                    costPaise = item.purchasePricePaise
                )
            }
            .sortedByDescending { it.totalPaise }
    }

    fun monthOnMonthComparison(
        txns: List<TxnEntity>,
        expenses: List<ExpenseEntity>,
        fyCode: String,
        fyStartMonth: Int = 4
    ): List<MonthComparisonRow> {
        val fyYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, System.currentTimeMillis(), fyStartMonth)
        val (fyStart, fyEnd) = FinancialYearRangeHelper.fyBoundsMs(fyYr, fyStartMonth)
        val validTxns = txns.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) && !it.status.equals("Draft", ignoreCase = true) &&
                it.txnDate in fyStart..fyEnd
        }
        val validExp = expenses.filter { !it.isDeleted && it.expenseDate in fyStart..fyEnd }

        val cal = Calendar.getInstance().apply { timeInMillis = fyStart }
        return (0 until 12).map { idx ->
            val mCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, idx) }
            val mKey = monthKeyFmt.format(Date(mCal.timeInMillis))
            val mLabel = monthLabelFmt.format(Date(mCal.timeInMillis))
            val mTxns = validTxns.filter { monthKeyFmt.format(Date(it.txnDate)) == mKey }
            val mExp = validExp.filter { monthKeyFmt.format(Date(it.expenseDate)) == mKey }
            val sales = mTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes }.sumOf { it.taxableSubtotalPaise } -
                mTxns.filter { it.docType == SalesDocTypes.CREDIT_NOTE }.sumOf { it.taxableSubtotalPaise }
            val purchases = mTxns.filter { it.docType == SalesDocTypes.PURCHASE_BILL }.sumOf { it.taxableSubtotalPaise } -
                mTxns.filter { it.docType == SalesDocTypes.DEBIT_NOTE }.sumOf { it.taxableSubtotalPaise }
            val expTotal = mExp.sumOf { it.amountPaise }
            val cogsEst = mTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes }.sumOf { it.totalCostPaise }
            val estProfit = if (cogsEst > 0L) sales - cogsEst - expTotal else sales - purchases - expTotal
            MonthComparisonRow(mKey, mLabel, sales, purchases, expTotal, estProfit)
        }
    }
}

// ============================================================================
// 5. LOCAL BUSINESS INSIGHTS ENGINE (ZERO NETWORK, 3-5 ACTIONABLE INSIGHTS)
// ============================================================================

object BusinessInsightsEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun computeInsights(
        transactions: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        items: List<ItemEntity>,
        parties: List<PartyEntity>,
        expenses: List<ExpenseEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<BusinessInsight> {
        val insights = mutableListOf<BusinessInsight>()
        val thisMonth = FinancialYearRangeHelper.resolveRange("This Month", nowMs = nowMs)
        val lastMonth = FinancialYearRangeHelper.previousPeriodWindow(thisMonth)

        // 1. Best-selling item this month
        val topItems = BusinessReportsEngine.saleByItem(transactions, txnLines, items, thisMonth)
        val bestItem = topItems.firstOrNull()
        if (bestItem != null && bestItem.totalPaise > 0L) {
            insights += BusinessInsight(
                id = "insight_best_item",
                title = "Top seller: ${bestItem.label}",
                subtitle = "${bestItem.qty} units sold this month across ${bestItem.count} bill(s)",
                metricBadge = Money(bestItem.totalPaise).formatIndian(decimals = 0),
                severity = InsightSeverity.POSITIVE,
                targetReportId = "top_items"
            )
        }

        // 2. Customers overdue by > 30 days
        val activeTxns = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) && !it.status.equals("Draft", ignoreCase = true)
        }
        val overdue30Txns = activeTxns.filter { txn ->
            txn.docType in SalesDocTypes.salesRevenueTypes &&
                txn.balanceAmountPaise > 0L &&
                ((txn.dueDate > 0L && nowMs - txn.dueDate > 30L * DAY_MS) ||
                    (txn.dueDate <= 0L && nowMs - txn.txnDate > 30L * DAY_MS))
        }
        val overdueCustomers = overdue30Txns.map { it.partyId.ifBlank { it.partyName } }.distinct().size
        val overdueAmt = overdue30Txns.sumOf { it.balanceAmountPaise }
        if (overdueCustomers > 0) {
            insights += BusinessInsight(
                id = "insight_overdue_30",
                title = "$overdueCustomers customer${if (overdueCustomers == 1) "" else "s"} overdue 30+ days",
                subtitle = "Follow up on ${overdue30Txns.size} unpaid invoice(s) to improve cash flow",
                metricBadge = Money(overdueAmt).formatIndian(decimals = 0),
                severity = InsightSeverity.WARNING,
                targetReportId = "receivable_aging"
            )
        }

        // 3. Items below minimum stock
        val lowStockItems = items.filter {
            !it.isDeleted && it.itemType != "SERVICE" && it.minStockAlertQty > 0L && it.currentStockQty <= it.minStockAlertQty
        }
        if (lowStockItems.isNotEmpty()) {
            val sampleName = lowStockItems.first().name
            insights += BusinessInsight(
                id = "insight_low_stock",
                title = "${lowStockItems.size} item${if (lowStockItems.size == 1) "" else "s"} below minimum stock",
                subtitle = "Includes $sampleName — reorder before stockouts",
                metricBadge = "${lowStockItems.size} SKUs",
                severity = InsightSeverity.WARNING,
                targetReportId = "low_stock"
            )
        }

        // 4. Expense category that grew most vs last month
        val activeExp = expenses.filter { !it.isDeleted }
        val curExpByCat = activeExp.filter { it.expenseDate in thisMonth.startMs..thisMonth.endMs }
            .groupBy { it.categoryName.ifBlank { "General" } }
            .mapValues { (_, l) -> l.sumOf { it.amountPaise } }
        val prevExpByCat = activeExp.filter { it.expenseDate in lastMonth.startMs..lastMonth.endMs }
            .groupBy { it.categoryName.ifBlank { "General" } }
            .mapValues { (_, l) -> l.sumOf { it.amountPaise } }
        val fastestGrowing = curExpByCat.map { (cat, curAmt) ->
            Triple(cat, curAmt, curAmt - (prevExpByCat[cat] ?: 0L))
        }.filter { it.third > 0L }.maxByOrNull { it.third }
        if (fastestGrowing != null) {
            insights += BusinessInsight(
                id = "insight_expense_growth",
                title = "${fastestGrowing.first} spend rose most",
                subtitle = "Up ${Money(fastestGrowing.third).formatIndian(decimals = 0)} vs last month (${Money(fastestGrowing.second).formatIndian(decimals = 0)} total)",
                metricBadge = "+${Money(fastestGrowing.third).formatIndian(decimals = 0)}",
                severity = InsightSeverity.WARNING,
                targetReportId = "expense_report"
            )
        }

        // 5. Gross margin change vs last month
        val curSales = activeTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes && it.txnDate in thisMonth.startMs..thisMonth.endMs }
        val prevSales = activeTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes && it.txnDate in lastMonth.startMs..lastMonth.endMs }
        val curTaxable = curSales.sumOf { it.taxableSubtotalPaise }
        val curProfit = curSales.sumOf { it.grossProfitPaise }
        val prevTaxable = prevSales.sumOf { it.taxableSubtotalPaise }
        val prevProfit = prevSales.sumOf { it.grossProfitPaise }
        if (curTaxable > 0L) {
            val curMarginBps = (curProfit * 10_000L) / curTaxable
            val prevMarginBps = if (prevTaxable > 0L) (prevProfit * 10_000L) / prevTaxable else 0L
            val deltaBps = curMarginBps - prevMarginBps
            insights += BusinessInsight(
                id = "insight_margin_change",
                title = "Gross margin ${FinancialStatementsEngine.formatBpsPct(curMarginBps)} this month",
                subtitle = if (prevTaxable > 0L) {
                    val dir = if (deltaBps >= 0L) "up" else "down"
                    "Margin $dir ${FinancialStatementsEngine.formatBpsPct(abs(deltaBps))} vs last month"
                } else {
                    "Tap to inspect item & category margin breakdown"
                },
                metricBadge = FinancialStatementsEngine.formatBpsPct(curMarginBps),
                severity = if (deltaBps >= 0L) InsightSeverity.POSITIVE else InsightSeverity.WARNING,
                targetReportId = "margin_analysis"
            )
        }

        // Guarantee at least 3 clean insights even on a fresh/light company database
        if (insights.size < 3) {
            val totalRec = parties.filter { !it.isDeleted && it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise }
            if (insights.none { it.id == "insight_receivables_fallback" }) {
                insights += BusinessInsight(
                    id = "insight_receivables_fallback",
                    title = "Receivables & ageing overview",
                    subtitle = "Track pending customer dues by 0–30, 31–60 & 90+ days",
                    metricBadge = Money(totalRec).formatIndian(decimals = 0),
                    severity = InsightSeverity.NEUTRAL,
                    targetReportId = "receivable_aging"
                )
            }
        }
        if (insights.size < 3) {
            insights += BusinessInsight(
                id = "insight_pnl_fallback",
                title = "Review Profit & Loss statement",
                subtitle = "Compare trading margin, indirect expenses & net profit",
                metricBadge = "P&L",
                severity = InsightSeverity.NEUTRAL,
                targetReportId = "pnl"
            )
        }
        if (insights.size < 3) {
            insights += BusinessInsight(
                id = "insight_bs_fallback",
                title = "Check Balance Sheet & opening balances",
                subtitle = "Verify assets, liabilities, stock valuation & owner capital",
                metricBadge = "B/S",
                severity = InsightSeverity.NEUTRAL,
                targetReportId = "balancesheet"
            )
        }

        return insights.take(5)
    }
}
