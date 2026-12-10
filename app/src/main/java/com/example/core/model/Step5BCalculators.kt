package com.example.core.model

import com.example.core.database.BudgetEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.RecurringTemplateEntity
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Step5BConstants {
    const val SOURCE_MANUAL = "MANUAL"
    const val SOURCE_RECURRING = "RECURRING"
    const val SOURCE_PAYROLL = "PAYROLL"
    const val SOURCE_EXPENSE = "EXPENSE"
    const val SOURCE_OTHER_INCOME = "OTHER_INCOME"
    const val SOURCE_LOAN_EMI = "LOAN_EMI"
    const val SOURCE_LOAN_PREPAYMENT = "LOAN_PREPAYMENT"

    const val TYPE_OTHER_INCOME = "OTHER_INCOME"
    const val TYPE_LOAN_EMI = "LOAN_EMI"
    const val TYPE_LOAN_PREPAYMENT = "LOAN_PREPAYMENT"

    const val LOAN_BORROWED = "BORROWED"
    const val LOAN_LENT = "LENT"

    const val INTEREST_REDUCING = "REDUCING_BALANCE"
    const val INTEREST_SIMPLE = "SIMPLE"

    const val LOAN_ACTIVE = "ACTIVE"
    const val LOAN_CLOSED = "CLOSED"

    const val SCHEDULE_EMI = "EMI"
    const val SCHEDULE_PREPAYMENT = "PREPAYMENT"

    const val SCHEDULE_DUE = "DUE"
    const val SCHEDULE_PAID = "PAID"
    const val SCHEDULE_OVERDUE = "OVERDUE"

    const val POSTING_AUTO = "AUTO_POST"
    const val POSTING_ASK = "ASK_ME"

    const val RECURRING_DOC_TYPE_EXPENSE = "EXPENSE"

    const val SALARIES_CATEGORY_NAME = "Salaries and Wages"

    val otherIncomeCategories: List<String> = listOf(
        "Interest",
        "Commission",
        "Rent Received",
        "Scrap Sale",
        "Discount Received",
        "Other"
    )

    val expensePaymentModes: List<String> = listOf(
        "CASH",
        "UPI",
        "BANK",
        "CARD",
        "CHEQUE"
    )

    data class DefaultExpenseCategoryDef(
        val slug: String,
        val name: String,
        val iconKey: String,
        val colorHex: String,
        val isPayrollLinked: Boolean = false
    )

    val defaultExpenseCategories: List<DefaultExpenseCategoryDef> = listOf(
        DefaultExpenseCategoryDef("rent", "Rent", "HOME", "#5B3FD9"),
        DefaultExpenseCategoryDef("electricity", "Electricity", "BOLT", "#F59E0B"),
        DefaultExpenseCategoryDef("water", "Water", "WATER", "#0EA5E9"),
        DefaultExpenseCategoryDef("internet_phone", "Internet and Phone", "WIFI", "#6366F1"),
        DefaultExpenseCategoryDef("transport_fuel", "Transport and Fuel", "FUEL", "#EF4444"),
        DefaultExpenseCategoryDef("salaries_wages", SALARIES_CATEGORY_NAME, "BADGE", "#0FB57F", isPayrollLinked = true),
        DefaultExpenseCategoryDef("marketing", "Marketing", "CAMPAIGN", "#EC4899"),
        DefaultExpenseCategoryDef("repairs_maintenance", "Repairs and Maintenance", "BUILD", "#F97316"),
        DefaultExpenseCategoryDef("office_supplies", "Office Supplies", "PRINT", "#8B5CF6"),
        DefaultExpenseCategoryDef("professional_fees", "Professional Fees", "GAVEL", "#14B8A6"),
        DefaultExpenseCategoryDef("insurance", "Insurance", "SHIELD", "#2563EB"),
        DefaultExpenseCategoryDef("bank_charges", "Bank Charges", "BANK", "#64748B"),
        DefaultExpenseCategoryDef("taxes_fees", "Taxes and Fees", "PERCENT", "#D97706"),
        DefaultExpenseCategoryDef("travel", "Travel", "FLIGHT", "#06B6D4"),
        DefaultExpenseCategoryDef("food_refreshments", "Food and Refreshments", "RESTAURANT", "#E11D48"),
        DefaultExpenseCategoryDef("miscellaneous", "Miscellaneous", "RECEIPT", "#7C3AED")
    )

    fun buildDefaultCategoryEntities(companyId: String, nowMs: Long = System.currentTimeMillis()): List<ExpenseCategoryEntity> {
        return defaultExpenseCategories.mapIndexed { idx, def ->
            ExpenseCategoryEntity(
                id = "expcat_${companyId}_${def.slug}",
                companyId = companyId,
                name = def.name,
                iconKey = def.iconKey,
                colorHex = def.colorHex,
                isSystemDefault = true,
                isPayrollLinked = def.isPayrollLinked,
                sortOrder = idx,
                isActive = true,
                createdAt = nowMs,
                updatedAt = nowMs
            )
        }
    }

    fun monthKeyFor(epochMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return "${y}-${m.toString().padStart(2, '0')}"
    }

    fun startOfMonthMs(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfMonthMs(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    fun formatMonthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val y = parts[0].toIntOrNull() ?: return monthKey
        val m = parts[1].toIntOrNull() ?: return monthKey
        val cal = Calendar.getInstance().apply { set(y, (m - 1).coerceIn(0, 11), 1) }
        return SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date(cal.timeInMillis))
    }
}

// ============================================================================
// 1. EXPENSE & OTHER INCOME GST BREAKDOWN (PURE INTEGER PAISE)
// ============================================================================

data class VoucherGstSplit(
    val totalAmountPaise: Long,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val gstTotalPaise: Long,
    val isInterState: Boolean
)

object ExpenseGstCalculator {
    /**
     * Computes GST breakdown purely in integer paise from a tax-inclusive total amount
     * (matching how Indian business expenses & receipts are recorded from bills).
     */
    fun computeFromTotalInclusive(
        totalAmountPaise: Long,
        isGstEnabled: Boolean,
        gstRateBps: Int,
        companyStateCode: String = "",
        vendorGstin: String = ""
    ): VoucherGstSplit {
        val safeTotal = totalAmountPaise.coerceAtLeast(0L)
        if (!isGstEnabled || gstRateBps <= 0 || safeTotal == 0L) {
            return VoucherGstSplit(
                totalAmountPaise = safeTotal,
                taxablePaise = safeTotal,
                cgstPaise = 0L,
                sgstPaise = 0L,
                igstPaise = 0L,
                gstTotalPaise = 0L,
                isInterState = false
            )
        }
        val denom = 10_000L + gstRateBps.toLong()
        val taxable = (safeTotal * 10_000L + denom / 2L) / denom
        val totalGst = (safeTotal - taxable).coerceAtLeast(0L)
        val vendorState = vendorGstin.trim().take(2).takeIf { it.all { ch -> ch.isDigit() } && it.length == 2 }.orEmpty()
        val isInterState = companyStateCode.isNotBlank() && vendorState.isNotBlank() && companyStateCode != vendorState
        val cgst = if (isInterState) 0L else totalGst / 2L
        val sgst = if (isInterState) 0L else totalGst - cgst
        val igst = if (isInterState) totalGst else 0L
        return VoucherGstSplit(
            totalAmountPaise = safeTotal,
            taxablePaise = taxable,
            cgstPaise = cgst,
            sgstPaise = sgst,
            igstPaise = igst,
            gstTotalPaise = totalGst,
            isInterState = isInterState
        )
    }
}

// ============================================================================
// 2. BUDGET STATUS & ALERTS ENGINE (GREEN <80%, AMBER 80-100%, CORAL >100%)
// ============================================================================

enum class BudgetAlertLevel {
    SAFE,        // < 80%
    WARNING_80,  // 80% .. 100%
    EXCEEDED_100 // > 100%
}

data class CategoryBudgetStatus(
    val budget: BudgetEntity,
    val categoryId: String,
    val categoryName: String,
    val limitPaise: Long,
    val spentPaise: Long,
    val remainingPaise: Long,
    val utilizationPercent: Int, // e.g., 85 = 85%, 124 = 124%
    val alertLevel: BudgetAlertLevel
)

object BudgetAlertEngine {
    /**
     * Evaluates monthly budget progress for every active budget in [monthKey] (e.g. "2026-04").
     * Prefers month-specific budget rows over default (`monthKey == ""`) rows for the same category.
     */
    fun evaluateMonthBudgets(
        budgets: List<BudgetEntity>,
        expenses: List<ExpenseEntity>,
        monthKey: String
    ): List<CategoryBudgetStatus> {
        val activeBudgets = budgets.filter { !it.isDeleted && it.isActive && it.monthlyLimitPaise > 0L }
        if (activeBudgets.isEmpty()) return emptyList()

        // Deduplicate by categoryId: prefer exact monthKey match, else fallback to ""
        val effectiveByCategory = LinkedHashMap<String, BudgetEntity>()
        activeBudgets.filter { it.monthKey.isBlank() }.forEach { b ->
            effectiveByCategory[b.categoryId.ifBlank { b.categoryName.lowercase() }] = b
        }
        activeBudgets.filter { it.monthKey == monthKey }.forEach { b ->
            effectiveByCategory[b.categoryId.ifBlank { b.categoryName.lowercase() }] = b
        }

        val monthExpenses = expenses.filter { !it.isDeleted && Step5BConstants.monthKeyFor(it.expenseDate) == monthKey }

        return effectiveByCategory.values.map { budget ->
            val spent = monthExpenses.filter { exp ->
                (budget.categoryId.isNotBlank() && exp.categoryId == budget.categoryId) ||
                    exp.categoryName.equals(budget.categoryName, ignoreCase = true)
            }.sumOf { it.amountPaise }
            val limit = budget.monthlyLimitPaise
            val pct = if (limit > 0L) ((spent * 100L) / limit).toInt() else 0
            val level = when {
                spent > limit -> BudgetAlertLevel.EXCEEDED_100
                spent * 100L >= limit * 80L -> BudgetAlertLevel.WARNING_80
                else -> BudgetAlertLevel.SAFE
            }
            CategoryBudgetStatus(
                budget = budget,
                categoryId = budget.categoryId,
                categoryName = budget.categoryName,
                limitPaise = limit,
                spentPaise = spent,
                remainingPaise = limit - spent,
                utilizationPercent = pct,
                alertLevel = level
            )
        }.sortedWith(
            compareByDescending<CategoryBudgetStatus> { it.alertLevel.ordinal }
                .thenByDescending { it.utilizationPercent }
                .thenBy { it.categoryName }
        )
    }

    fun getTriggeredAlerts(statuses: List<CategoryBudgetStatus>): List<CategoryBudgetStatus> {
        return statuses.filter { it.alertLevel == BudgetAlertLevel.WARNING_80 || it.alertLevel == BudgetAlertLevel.EXCEEDED_100 }
    }
}

// ============================================================================
// 3. LOAN EMI & AMORTIZATION ENGINE (EXACT PAISE TOTALS, REDUCING & SIMPLE)
// ============================================================================

data class GeneratedLoanScheduleResult(
    val emiAmountPaise: Long,
    val totalInterestPaise: Long,
    val totalPayablePaise: Long,
    val schedule: List<LoanScheduleEntity>
)

object LoanEmiCalculator {
    private val MC = MathContext(16, RoundingMode.HALF_UP)

    /**
     * Generates a complete EMI amortization schedule in exact integer paise where:
     * - sum(principalComponentPaise) == principalPaise (exact)
     * - sum(emiAmountPaise) == principalPaise + totalInterestPaise (exact)
     */
    fun generateSchedule(
        companyId: String,
        loanId: String,
        principalPaise: Long,
        annualInterestRateBps: Int,
        interestType: String,
        startDateMs: Long,
        tenureMonths: Int,
        paymentDay: Int,
        startInstallmentNo: Int = 1,
        nowMs: Long = System.currentTimeMillis()
    ): GeneratedLoanScheduleResult {
        val safePrincipal = principalPaise.coerceAtLeast(0L)
        val n = tenureMonths.coerceAtLeast(1)
        val safeRateBps = annualInterestRateBps.coerceAtLeast(0)
        val clampedDay = paymentDay.coerceIn(1, 28)

        if (safePrincipal == 0L) {
            return GeneratedLoanScheduleResult(0L, 0L, 0L, emptyList())
        }

        val rows = ArrayList<LoanScheduleEntity>(n)
        var remainingPrincipal = safePrincipal
        var totalInterest = 0L

        val baseEmiPaise: Long = if (interestType == Step5BConstants.INTEREST_SIMPLE) {
            // Simple interest: Total Interest = P * (rateBps / 10000) * (n / 12)
            val totalSimpleInt = BigDecimal.valueOf(safePrincipal)
                .multiply(BigDecimal.valueOf(safeRateBps.toLong()), MC)
                .multiply(BigDecimal.valueOf(n.toLong()), MC)
                .divide(BigDecimal.valueOf(120_000L), 0, RoundingMode.HALF_UP)
                .toLong()
            val monthlyPrincipal = safePrincipal / n
            val monthlyInterest = totalSimpleInt / n
            for (i in 0 until n) {
                val instNo = startInstallmentNo + i
                val isLast = i == n - 1
                val opening = remainingPrincipal
                val prinComp = if (isLast) remainingPrincipal else monthlyPrincipal
                val intComp = if (isLast) (totalSimpleInt - totalInterest).coerceAtLeast(0L) else monthlyInterest
                val emi = prinComp + intComp
                val closing = (opening - prinComp).coerceAtLeast(0L)
                totalInterest += intComp
                remainingPrincipal = closing
                val dueMs = computeInstallmentDueDateMs(startDateMs, i + 1, clampedDay)
                rows.add(
                    LoanScheduleEntity(
                        id = "${loanId}_emi_$instNo",
                        companyId = companyId,
                        loanId = loanId,
                        installmentNo = instNo,
                        dueDate = dueMs,
                        openingPrincipalPaise = opening,
                        principalComponentPaise = prinComp,
                        interestComponentPaise = intComp,
                        emiAmountPaise = emi,
                        closingPrincipalPaise = closing,
                        entryType = Step5BConstants.SCHEDULE_EMI,
                        status = if (dueMs < CashBankConstants.startOfDayMs(nowMs)) Step5BConstants.SCHEDULE_OVERDUE else Step5BConstants.SCHEDULE_DUE,
                        createdAt = nowMs,
                        updatedAt = nowMs
                    )
                )
            }
            rows.firstOrNull()?.emiAmountPaise ?: 0L
        } else {
            // Reducing balance formula: EMI = P * r * (1+r)^n / ((1+r)^n - 1)
            val monthlyRate = BigDecimal.valueOf(safeRateBps.toLong())
                .divide(BigDecimal.valueOf(120_000L), MC)
            val emiCalcPaise: Long = if (safeRateBps == 0) {
                (safePrincipal + n / 2L) / n
            } else {
                val onePlusR = BigDecimal.ONE.add(monthlyRate, MC)
                val pow = onePlusR.pow(n, MC)
                val num = BigDecimal.valueOf(safePrincipal).multiply(monthlyRate, MC).multiply(pow, MC)
                val den = pow.subtract(BigDecimal.ONE, MC)
                num.divide(den, 0, RoundingMode.HALF_UP).toLong().coerceAtLeast(1L)
            }

            for (i in 0 until n) {
                val instNo = startInstallmentNo + i
                val isLast = i == n - 1
                val opening = remainingPrincipal
                val intComp = if (safeRateBps == 0) {
                    0L
                } else {
                    BigDecimal.valueOf(opening)
                        .multiply(monthlyRate, MC)
                        .setScale(0, RoundingMode.HALF_UP)
                        .toLong()
                        .coerceAtLeast(0L)
                }
                val prinComp = if (isLast) {
                    opening
                } else {
                    (emiCalcPaise - intComp).coerceIn(0L, opening)
                }
                val emi = prinComp + intComp
                val closing = (opening - prinComp).coerceAtLeast(0L)
                totalInterest += intComp
                remainingPrincipal = closing
                val dueMs = computeInstallmentDueDateMs(startDateMs, i + 1, clampedDay)
                rows.add(
                    LoanScheduleEntity(
                        id = "${loanId}_emi_$instNo",
                        companyId = companyId,
                        loanId = loanId,
                        installmentNo = instNo,
                        dueDate = dueMs,
                        openingPrincipalPaise = opening,
                        principalComponentPaise = prinComp,
                        interestComponentPaise = intComp,
                        emiAmountPaise = emi,
                        closingPrincipalPaise = closing,
                        entryType = Step5BConstants.SCHEDULE_EMI,
                        status = if (dueMs < CashBankConstants.startOfDayMs(nowMs)) Step5BConstants.SCHEDULE_OVERDUE else Step5BConstants.SCHEDULE_DUE,
                        createdAt = nowMs,
                        updatedAt = nowMs
                    )
                )
            }
            emiCalcPaise
        }

        val totalPayable = safePrincipal + totalInterest
        return GeneratedLoanScheduleResult(
            emiAmountPaise = baseEmiPaise,
            totalInterestPaise = totalInterest,
            totalPayablePaise = totalPayable,
            schedule = rows
        )
    }

    fun computeInstallmentDueDateMs(startDateMs: Long, monthOffset: Int, paymentDay: Int): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startDateMs
            add(Calendar.MONTH, monthOffset)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, paymentDay.coerceIn(1, maxDay))
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun effectiveScheduleStatus(row: LoanScheduleEntity, nowMs: Long = System.currentTimeMillis()): String {
        if (row.status == Step5BConstants.SCHEDULE_PAID) return Step5BConstants.SCHEDULE_PAID
        return if (row.dueDate < CashBankConstants.startOfDayMs(nowMs)) {
            Step5BConstants.SCHEDULE_OVERDUE
        } else {
            Step5BConstants.SCHEDULE_DUE
        }
    }

    fun dueOrOverdueEmis(
        loans: List<LoanEntity>,
        schedules: List<LoanScheduleEntity>,
        nowMs: Long = System.currentTimeMillis(),
        horizonDays: Int = 3
    ): List<Pair<LoanEntity, LoanScheduleEntity>> {
        val activeLoanMap = loans.filter { !it.isDeleted && it.status == Step5BConstants.LOAN_ACTIVE }.associateBy { it.id }
        val cutoffMs = CashBankConstants.endOfDayMs(nowMs + horizonDays * 86_400_000L)
        return schedules
            .filter { !it.isDeleted && it.status != Step5BConstants.SCHEDULE_PAID && it.entryType == Step5BConstants.SCHEDULE_EMI && it.dueDate <= cutoffMs }
            .mapNotNull { row -> activeLoanMap[row.loanId]?.let { it to row } }
            .sortedBy { it.second.dueDate }
    }
}

// ============================================================================
// 4. EXPENSE ANALYTICS ENGINE (PERIOD DELTA, DONUT, 6M TREND, TOP 5 VENDORS)
// ============================================================================

data class CategorySpendSlice(
    val categoryId: String,
    val categoryName: String,
    val colorHex: String,
    val totalPaise: Long,
    val sharePercent: Int,
    val count: Int
)

data class MonthlyExpenseBar(
    val monthKey: String,
    val shortLabel: String,
    val totalPaise: Long
)

data class TopVendorSpend(
    val vendorName: String,
    val totalPaise: Long,
    val count: Int
)

data class ExpenseAnalyticsSnapshot(
    val currentTotalPaise: Long,
    val previousTotalPaise: Long,
    val changePercentText: String,
    val isIncrease: Boolean,
    val totalGstPaise: Long,
    val totalItcPaise: Long,
    val categorySlices: List<CategorySpendSlice>,
    val monthlyTrend: List<MonthlyExpenseBar>,
    val topVendors: List<TopVendorSpend>
)

object ExpenseAnalyticsEngine {
    fun compute(
        allExpenses: List<ExpenseEntity>,
        categories: List<ExpenseCategoryEntity>,
        periodStartMs: Long,
        periodEndMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): ExpenseAnalyticsSnapshot {
        val active = allExpenses.filter { !it.isDeleted }
        val colorById = categories.associate { it.id to it.colorHex }
        val colorByName = categories.associate { it.name.lowercase() to it.colorHex }

        val currentExpenses = active.filter { it.expenseDate in periodStartMs..periodEndMs }
        val currentTotal = currentExpenses.sumOf { it.amountPaise }
        val totalGst = currentExpenses.sumOf { it.gstTotalPaise }
        val totalItc = currentExpenses.filter { it.itcEligible }.sumOf { it.gstTotalPaise }

        val spanMs = if (periodStartMs > 0L && periodEndMs < Long.MAX_VALUE) {
            (periodEndMs - periodStartMs + 1L).coerceAtLeast(86_400_000L)
        } else {
            30L * 86_400_000L
        }
        val prevEnd = (periodStartMs - 1L).coerceAtLeast(0L)
        val prevStart = (prevEnd - spanMs + 1L).coerceAtLeast(0L)
        val previousTotal = if (periodStartMs <= 0L) 0L else {
            active.filter { it.expenseDate in prevStart..prevEnd }.sumOf { it.amountPaise }
        }

        val changePctText = when {
            previousTotal == 0L && currentTotal == 0L -> "0%"
            previousTotal == 0L -> "+100%"
            else -> {
                val deltaPct10 = ((currentTotal - previousTotal) * 1000L) / previousTotal
                val whole = deltaPct10 / 10L
                val frac = kotlin.math.abs(deltaPct10 % 10L)
                val sign = if (deltaPct10 >= 0L) "+" else ""
                "$sign$whole.$frac%"
            }
        }

        val slices = currentExpenses
            .groupBy { it.categoryName.ifBlank { "Miscellaneous" } }
            .map { (catName, list) ->
                val sum = list.sumOf { it.amountPaise }
                val firstId = list.first().categoryId
                val hex = colorById[firstId] ?: colorByName[catName.lowercase()] ?: "#5B3FD9"
                CategorySpendSlice(
                    categoryId = firstId,
                    categoryName = catName,
                    colorHex = hex,
                    totalPaise = sum,
                    sharePercent = if (currentTotal > 0L) ((sum * 100L) / currentTotal).toInt() else 0,
                    count = list.size
                )
            }
            .sortedByDescending { it.totalPaise }

        // Last 6 months trend bars (oldest -> newest)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val monthKeys = (5 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            val key = "${c.get(Calendar.YEAR)}-${(c.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}"
            val shortLbl = SimpleDateFormat("MMM", Locale.ENGLISH).format(Date(c.timeInMillis))
            key to shortLbl
        }
        val byMonth = active.groupBy { Step5BConstants.monthKeyFor(it.expenseDate) }
        val monthlyTrend = monthKeys.map { (key, lbl) ->
            MonthlyExpenseBar(
                monthKey = key,
                shortLabel = lbl,
                totalPaise = byMonth[key].orEmpty().sumOf { it.amountPaise }
            )
        }

        val topVendors = currentExpenses
            .filter { it.vendorName.isNotBlank() }
            .groupBy { it.vendorName.trim() }
            .map { (vName, list) ->
                TopVendorSpend(
                    vendorName = vName,
                    totalPaise = list.sumOf { it.amountPaise },
                    count = list.size
                )
            }
            .sortedByDescending { it.totalPaise }
            .take(5)

        return ExpenseAnalyticsSnapshot(
            currentTotalPaise = currentTotal,
            previousTotalPaise = previousTotal,
            changePercentText = changePctText,
            isIncrease = currentTotal >= previousTotal,
            totalGstPaise = totalGst,
            totalItcPaise = totalItc,
            categorySlices = slices,
            monthlyTrend = monthlyTrend,
            topVendors = topVendors
        )
    }
}

// ============================================================================
// 5. RECURRING EXPENSE SCHEDULE ENGINE
// ============================================================================

object RecurringExpenseEngine {
    fun computeNextRunDateMs(currentRunMs: Long, frequency: String): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = currentRunMs }
        when (frequency.uppercase()) {
            "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, 1)
            "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            "QUARTERLY" -> cal.add(Calendar.MONTH, 3)
            "YEARLY" -> cal.add(Calendar.YEAR, 1)
            else -> cal.add(Calendar.MONTH, 1) // MONTHLY default
        }
        return cal.timeInMillis
    }

    fun getDueExpenseTemplates(
        templates: List<RecurringTemplateEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<RecurringTemplateEntity> {
        return templates.filter {
            !it.isDeleted &&
                it.isActive &&
                it.docType == Step5BConstants.RECURRING_DOC_TYPE_EXPENSE &&
                it.nextRunDate <= nowMs
        }.sortedBy { it.nextRunDate }
    }
}
