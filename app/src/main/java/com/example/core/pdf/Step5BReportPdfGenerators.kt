package com.example.core.pdf

import com.example.core.database.BudgetEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.model.BudgetAlertEngine
import com.example.core.model.BudgetAlertLevel
import com.example.core.model.LoanEmiCalculator
import com.example.core.model.Money
import com.example.core.model.Step5BConstants
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Declarative PDF & Spreadsheet report specs for Step 5B (Expenses, Other Income, Budgets, Loans & EMIs).
 * All specs render through the single shared [VanijyaReportPdfEngine] and [VanijyaReportSpreadsheetExporter].
 */
object Step5BReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupees(paise: Long): Double = paise / 100.0

    // -------------------------------------------------------------------------
    // 1. EXPENSE REPORT (Groupable by Category, Vendor, or Month + Chart + Subtotals)
    // -------------------------------------------------------------------------
    fun buildGroupedExpenseReportSpec(
        expenses: List<ExpenseEntity>,
        groupBy: String = "Category", // "Category", "Vendor", "Month"
        periodLabel: String,
        filtersApplied: String = "All Categories • All Payment Modes"
    ): ReportPdfDocumentSpec {
        val active = expenses.filter { !it.isDeleted }.sortedBy { it.expenseDate }
        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Vendor / Note", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Mode", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("GST (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Amount (₹)", 15f, PdfCellAlign.RIGHT)
        )

        val grouped: Map<String, List<ExpenseEntity>> = when (groupBy) {
            "Vendor" -> active.groupBy { it.vendorName.ifBlank { "Unassigned Vendor" } }.toSortedMap()
            "Month" -> active.groupBy { Step5BConstants.formatMonthLabel(Step5BConstants.monthKeyFor(it.expenseDate)) }
            else -> active.groupBy { it.categoryName.ifBlank { "Miscellaneous" } }.toSortedMap()
        }

        val rows = ArrayList<ReportDataRow>()
        val chartSlices = ArrayList<Pair<String, Long>>()
        var grandTotal = 0L
        var grandGst = 0L
        var grandItc = 0L

        grouped.forEach { (groupLabel, groupItems) ->
            var groupTotal = 0L
            var groupGst = 0L
            groupItems.forEach { exp ->
                groupTotal += exp.amountPaise
                groupGst += exp.gstTotalPaise
                grandTotal += exp.amountPaise
                grandGst += exp.gstTotalPaise
                if (exp.itcEligible) grandItc += exp.gstTotalPaise
                val particulars = buildString {
                    if (exp.vendorName.isNotBlank()) append(exp.vendorName)
                    if (exp.note.isNotBlank()) {
                        if (isNotEmpty()) append(" — ")
                        append(exp.note)
                    }
                    if (isEmpty()) append(exp.categoryName)
                }
                val subMeta = buildString {
                    if (exp.billNumber.isNotBlank()) append("Bill: ${exp.billNumber}")
                    if (exp.itcEligible) {
                        if (isNotEmpty()) append(" • ")
                        append("ITC Eligible")
                    }
                    if (exp.sourceType == Step5BConstants.SOURCE_PAYROLL) {
                        if (isNotEmpty()) append(" • ")
                        append("Payroll")
                    }
                }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(dateFmt.format(Date(exp.expenseDate))),
                            PdfTableCell(exp.expenseNumber.ifBlank { "-" }),
                            PdfTableCell(exp.categoryName.ifBlank { "Miscellaneous" }, bold = true),
                            PdfTableCell(particulars, subText = subMeta),
                            PdfTableCell(exp.paymentMode),
                            PdfTableCell(if (exp.gstTotalPaise > 0L) fmtAmt(exp.gstTotalPaise) else "-"),
                            PdfTableCell(fmtAmt(exp.amountPaise), bold = true)
                        ),
                        exportValues = listOf(
                            dateFmt.format(Date(exp.expenseDate)),
                            exp.expenseNumber.ifBlank { "-" },
                            exp.categoryName.ifBlank { "Miscellaneous" },
                            particulars,
                            exp.paymentMode,
                            toRupees(exp.gstTotalPaise),
                            toRupees(exp.amountPaise)
                        )
                    )
                )
            }
            chartSlices.add(groupLabel.take(16) to groupTotal)
            rows.add(
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(""),
                        PdfTableCell(""),
                        PdfTableCell("Subtotal: $groupLabel", bold = true),
                        PdfTableCell("${groupItems.size} voucher(s)"),
                        PdfTableCell(""),
                        PdfTableCell(fmtAmt(groupGst), bold = true),
                        PdfTableCell(fmtAmt(groupTotal), bold = true)
                    ),
                    exportValues = listOf("", "", "Subtotal: $groupLabel", "${groupItems.size} voucher(s)", "", toRupees(groupGst), toRupees(groupTotal)),
                    style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                )
            )
        }

        val sortedSlices = chartSlices.sortedByDescending { it.second }.take(8)
        val chart: ReportChartSpec? = if (sortedSlices.isNotEmpty()) {
            if (groupBy == "Month") {
                ReportChartSpec.TrendLineChart(
                    title = "Monthly Expense Trend",
                    labels = chartSlices.map { it.first },
                    valuesPaise = chartSlices.map { it.second },
                    subtitle = "Total spend per month"
                )
            } else {
                ReportChartSpec.HorizontalSplitChart(
                    title = "Expenses by $groupBy",
                    slices = sortedSlices
                )
            }
        } else null

        return ReportPdfDocumentSpec(
            reportId = "expense_report",
            title = "Expense Report (By $groupBy)",
            periodLabel = periodLabel,
            filtersApplied = "$filtersApplied • Grouped by $groupBy",
            kpiBoxes = listOf(
                ReportKpiBox("Total Expenses", fmtRupee(grandTotal), "${active.size} vouchers", valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Total GST Paid", fmtRupee(grandGst), "Input tax"),
                ReportKpiBox("ITC Eligible", fmtRupee(grandItc), "Claimable credit", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Groups", "${grouped.size}", "By $groupBy")
            ),
            chart = chart,
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell("GRAND TOTAL", bold = true),
                PdfTableCell("${active.size} vouchers", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(grandGst), bold = true),
                PdfTableCell(fmtAmt(grandTotal), bold = true)
            ),
            footerExportValues = listOf("", "", "GRAND TOTAL", "${active.size} vouchers", "", toRupees(grandGst), toRupees(grandTotal)),
            emptyMessage = "No business expenses recorded for the selected period.",
            fileNameBase = "Expense-Report-$groupBy"
        )
    }

    // -------------------------------------------------------------------------
    // 2. EXPENSE TRANSACTIONS REGISTER (Full Voucher Detail with Taxable, GST, ITC)
    // -------------------------------------------------------------------------
    fun buildExpenseTransactionsSpec(
        expenses: List<ExpenseEntity>,
        periodLabel: String,
        filtersApplied: String = "All Categories • All Vendors"
    ): ReportPdfDocumentSpec {
        val active = expenses.filter { !it.isDeleted }.sortedByDescending { it.expenseDate }
        val columns = listOf(
            PdfTableColumn("Date", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher / Bill", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Vendor", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Mode", 9f, PdfCellAlign.CENTER),
            PdfTableColumn("Taxable (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("ITC", 5f, PdfCellAlign.CENTER),
            PdfTableColumn("Total (₹)", 10f, PdfCellAlign.RIGHT)
        )

        var sumTaxable = 0L
        var sumGst = 0L
        var sumTotal = 0L
        var sumItc = 0L

        val rows = active.map { exp ->
            val taxable = if (exp.taxablePaise > 0L) exp.taxablePaise else (exp.amountPaise - exp.gstTotalPaise).coerceAtLeast(0L)
            sumTaxable += taxable
            sumGst += exp.gstTotalPaise
            sumTotal += exp.amountPaise
            if (exp.itcEligible) sumItc += exp.gstTotalPaise

            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dateFmt.format(Date(exp.expenseDate))),
                    PdfTableCell(exp.expenseNumber.ifBlank { "-" }, subText = exp.billNumber.takeIf { it.isNotBlank() }?.let { "Bill: $it" } ?: ""),
                    PdfTableCell(exp.categoryName.ifBlank { "Miscellaneous" }, bold = true),
                    PdfTableCell(exp.vendorName.ifBlank { exp.note.ifBlank { "-" } }, subText = exp.vendorGstin),
                    PdfTableCell(exp.paymentMode),
                    PdfTableCell(fmtAmt(taxable)),
                    PdfTableCell(fmtAmt(exp.gstTotalPaise)),
                    PdfTableCell(if (exp.itcEligible) "Yes" else "No"),
                    PdfTableCell(fmtAmt(exp.amountPaise), bold = true)
                ),
                exportValues = listOf(
                    dateFmt.format(Date(exp.expenseDate)),
                    exp.expenseNumber.ifBlank { "-" },
                    exp.categoryName.ifBlank { "Miscellaneous" },
                    exp.vendorName.ifBlank { "-" },
                    exp.paymentMode,
                    toRupees(taxable),
                    toRupees(exp.gstTotalPaise),
                    if (exp.itcEligible) "Yes" else "No",
                    toRupees(exp.amountPaise)
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "expense_transactions",
            title = "Expense Transactions Register",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Transactions", "${active.size}", "Active vouchers"),
                ReportKpiBox("Taxable Value", fmtRupee(sumTaxable)),
                ReportKpiBox("GST / ITC", fmtRupee(sumGst), "ITC: ${fmtRupee(sumItc)}"),
                ReportKpiBox("Total Paid", fmtRupee(sumTotal), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell(""),
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${active.size} entries", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(sumTaxable), bold = true),
                PdfTableCell(fmtAmt(sumGst), bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(sumTotal), bold = true)
            ),
            footerExportValues = listOf("", "TOTAL", "${active.size} entries", "", "", toRupees(sumTaxable), toRupees(sumGst), "", toRupees(sumTotal)),
            emptyMessage = "No expense transactions found.",
            fileNameBase = "Expense-Transactions"
        )
    }

    // -------------------------------------------------------------------------
    // 3. OTHER INCOME REPORT
    // -------------------------------------------------------------------------
    fun buildOtherIncomeReportSpec(
        incomes: List<OtherIncomeEntity>,
        periodLabel: String,
        filtersApplied: String = "All Non-Sale Income Categories"
    ): ReportPdfDocumentSpec {
        val active = incomes.filter { !it.isDeleted }.sortedBy { it.incomeDate }
        val grouped = active.groupBy { it.category.ifBlank { "Other" } }.toSortedMap()

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Party / Particulars", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Mode", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("GST (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Amount (₹)", 15f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        val chartSlices = ArrayList<Pair<String, Long>>()
        var grandTotal = 0L
        var grandGst = 0L

        grouped.forEach { (cat, list) ->
            var catSum = 0L
            var catGst = 0L
            list.forEach { inc ->
                catSum += inc.amountPaise
                catGst += inc.gstTotalPaise
                grandTotal += inc.amountPaise
                grandGst += inc.gstTotalPaise
                val desc = listOf(inc.partyName, inc.note).filter { it.isNotBlank() }.joinToString(" — ").ifBlank { inc.category }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(dateFmt.format(Date(inc.incomeDate))),
                            PdfTableCell(inc.incomeNumber.ifBlank { "-" }),
                            PdfTableCell(cat, bold = true),
                            PdfTableCell(desc, subText = inc.referenceNo.takeIf { it.isNotBlank() }?.let { "Ref: $it" } ?: ""),
                            PdfTableCell(inc.paymentMode),
                            PdfTableCell(if (inc.gstTotalPaise > 0L) fmtAmt(inc.gstTotalPaise) else "-"),
                            PdfTableCell(fmtAmt(inc.amountPaise), bold = true, textColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
                        ),
                        exportValues = listOf(
                            dateFmt.format(Date(inc.incomeDate)),
                            inc.incomeNumber.ifBlank { "-" },
                            cat,
                            desc,
                            inc.paymentMode,
                            toRupees(inc.gstTotalPaise),
                            toRupees(inc.amountPaise)
                        )
                    )
                )
            }
            chartSlices.add(cat.take(16) to catSum)
            if (grouped.size > 1) {
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(""),
                            PdfTableCell(""),
                            PdfTableCell("Subtotal: $cat", bold = true),
                            PdfTableCell("${list.size} entry(ies)"),
                            PdfTableCell(""),
                            PdfTableCell(fmtAmt(catGst), bold = true),
                            PdfTableCell(fmtAmt(catSum), bold = true)
                        ),
                        exportValues = listOf("", "", "Subtotal: $cat", "${list.size} entry(ies)", "", toRupees(catGst), toRupees(catSum)),
                        style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                    )
                )
            }
        }

        val chart: ReportChartSpec? = if (chartSlices.isNotEmpty()) {
            ReportChartSpec.HorizontalSplitChart(
                title = "Other Income by Category",
                slices = chartSlices.sortedByDescending { it.second }.take(8)
            )
        } else null

        return ReportPdfDocumentSpec(
            reportId = "other_income_report",
            title = "Other Income Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Total Other Income", fmtRupee(grandTotal), "${active.size} receipts", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Taxable Income", fmtRupee((grandTotal - grandGst).coerceAtLeast(0L))),
                ReportKpiBox("Output GST", fmtRupee(grandGst)),
                ReportKpiBox("Categories", "${grouped.size}", "Active heads")
            ),
            chart = chart,
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell("TOTAL OTHER INCOME", bold = true),
                PdfTableCell("${active.size} receipts", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(grandGst), bold = true),
                PdfTableCell(fmtAmt(grandTotal), bold = true)
            ),
            footerExportValues = listOf("", "", "TOTAL OTHER INCOME", "${active.size} receipts", "", toRupees(grandGst), toRupees(grandTotal)),
            emptyMessage = "No non-sale other income entries found for this period.",
            fileNameBase = "Other-Income-Report"
        )
    }

    // -------------------------------------------------------------------------
    // 4. BUDGET VERSUS ACTUAL REPORT
    // -------------------------------------------------------------------------
    fun buildBudgetVsActualSpec(
        budgets: List<BudgetEntity>,
        expenses: List<ExpenseEntity>,
        monthKey: String = Step5BConstants.monthKeyFor(System.currentTimeMillis())
    ): ReportPdfDocumentSpec {
        val statuses = BudgetAlertEngine.evaluateMonthBudgets(budgets, expenses, monthKey)
        val monthLabel = Step5BConstants.formatMonthLabel(monthKey)

        val columns = listOf(
            PdfTableColumn("Category", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Budget (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Actual (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Variance (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Used %", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 16f, PdfCellAlign.CENTER)
        )

        var totBudget = 0L
        var totActual = 0L
        val chartCats = ArrayList<String>()
        val chartBudgets = ArrayList<Long>()
        val chartActuals = ArrayList<Long>()

        val rows = statuses.map { st ->
            totBudget += st.limitPaise
            totActual += st.spentPaise
            val statusLabel = when (st.alertLevel) {
                BudgetAlertLevel.EXCEEDED_100 -> "Over Budget"
                BudgetAlertLevel.WARNING_80 -> "Near Limit"
                BudgetAlertLevel.SAFE -> "On Track"
            }
            val color = when (st.alertLevel) {
                BudgetAlertLevel.EXCEEDED_100 -> VanijyaPdfConstants.COLOR_ALERT_RED
                BudgetAlertLevel.WARNING_80 -> VanijyaPdfConstants.COLOR_AMBER_PARTIAL
                BudgetAlertLevel.SAFE -> VanijyaPdfConstants.COLOR_SUCCESS_GREEN
            }
            if (chartCats.size < 8) {
                chartCats.add(st.categoryName.take(10))
                chartBudgets.add(st.limitPaise)
                chartActuals.add(st.spentPaise)
            }
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(st.categoryName, bold = true),
                    PdfTableCell(fmtAmt(st.limitPaise)),
                    PdfTableCell(fmtAmt(st.spentPaise), bold = true),
                    PdfTableCell(fmtAmt(st.remainingPaise), textColor = color),
                    PdfTableCell("${st.utilizationPercent}%", bold = true, textColor = color),
                    PdfTableCell(statusLabel, bold = true, textColor = color)
                ),
                exportValues = listOf(
                    st.categoryName,
                    toRupees(st.limitPaise),
                    toRupees(st.spentPaise),
                    toRupees(st.remainingPaise),
                    "${st.utilizationPercent}%",
                    statusLabel
                )
            )
        }

        val totVariance = totBudget - totActual
        val overallPct = if (totBudget > 0L) ((totActual * 100L) / totBudget).toInt() else 0
        val chart: ReportChartSpec? = if (chartCats.isNotEmpty()) {
            ReportChartSpec.GroupedBarChart(
                title = "Monthly Budget vs Actual Spend ($monthLabel)",
                categories = chartCats,
                seriesAName = "Budget",
                seriesAPaise = chartBudgets,
                seriesBName = "Actual",
                seriesBPaise = chartActuals
            )
        } else null

        return ReportPdfDocumentSpec(
            reportId = "budget_vs_actual",
            title = "Budget versus Actual Report",
            periodLabel = monthLabel,
            filtersApplied = "Month: $monthLabel • ${statuses.size} Budgeted Categories",
            kpiBoxes = listOf(
                ReportKpiBox("Total Budget", fmtRupee(totBudget)),
                ReportKpiBox("Actual Spend", fmtRupee(totActual), "$overallPct% utilized"),
                ReportKpiBox(
                    if (totVariance >= 0L) "Remaining" else "Overspent",
                    fmtRupee(kotlin.math.abs(totVariance)),
                    valueColor = if (totVariance >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED
                ),
                ReportKpiBox(
                    "Alerts",
                    "${statuses.count { it.alertLevel != BudgetAlertLevel.SAFE }}",
                    "${statuses.count { it.alertLevel == BudgetAlertLevel.EXCEEDED_100 }} over 100%",
                    valueColor = VanijyaPdfConstants.COLOR_ALERT_RED
                )
            ),
            chart = chart,
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL BUDGET", bold = true),
                PdfTableCell(fmtAmt(totBudget), bold = true),
                PdfTableCell(fmtAmt(totActual), bold = true),
                PdfTableCell(fmtAmt(totVariance), bold = true),
                PdfTableCell("$overallPct%", bold = true),
                PdfTableCell(if (totActual > totBudget) "Over" else "Within", bold = true)
            ),
            footerExportValues = listOf("TOTAL BUDGET", toRupees(totBudget), toRupees(totActual), toRupees(totVariance), "$overallPct%", ""),
            emptyMessage = "No monthly expense budgets configured yet.",
            fileNameBase = "Budget-vs-Actual-$monthKey"
        )
    }

    // -------------------------------------------------------------------------
    // 5. LOAN STATEMENT REPORT
    // -------------------------------------------------------------------------
    fun buildLoanStatementSpec(
        loan: LoanEntity?,
        allLoans: List<LoanEntity>,
        schedules: List<LoanScheduleEntity>,
        periodLabel: String = "As on ${dateFmt.format(Date())}"
    ): ReportPdfDocumentSpec {
        val targetLoans = if (loan != null) listOf(loan) else allLoans.filter { !it.isDeleted }
        val targetIds = targetLoans.map { it.id }.toSet()
        val targetMap = targetLoans.associateBy { it.id }
        val relevantRows = schedules
            .filter { !it.isDeleted && it.loanId in targetIds }
            .sortedWith(compareBy<LoanScheduleEntity> { it.loanId }.thenBy { it.dueDate }.thenBy { it.installmentNo })

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Loan / Particulars", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Type", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Principal (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Interest (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Paid (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance (₹)", 15f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        var totPrincipalPaid = 0L
        var totInterestPaid = 0L
        var totPaid = 0L

        targetLoans.forEach { ln ->
            val lnRows = relevantRows.filter { it.loanId == ln.id && it.status == Step5BConstants.SCHEDULE_PAID }
            var lnPrin = 0L
            var lnInt = 0L
            var lnTot = 0L
            lnRows.forEach { r ->
                lnPrin += r.principalComponentPaise
                lnInt += r.interestComponentPaise
                lnTot += r.paidAmountPaise
                totPrincipalPaid += r.principalComponentPaise
                totInterestPaid += r.interestComponentPaise
                totPaid += r.paidAmountPaise
                val label = if (r.entryType == Step5BConstants.SCHEDULE_PREPAYMENT) {
                    "${ln.loanName} — Prepayment"
                } else {
                    "${ln.loanName} — EMI #${r.installmentNo}"
                }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(dateFmt.format(Date(if (r.paidDate > 0L) r.paidDate else r.dueDate))),
                            PdfTableCell(label, subText = r.paymentMode.takeIf { it.isNotBlank() }?.let { "Mode: $it" } ?: "", bold = true),
                            PdfTableCell(if (r.entryType == Step5BConstants.SCHEDULE_PREPAYMENT) "Prepay" else "EMI"),
                            PdfTableCell(fmtAmt(r.principalComponentPaise)),
                            PdfTableCell(fmtAmt(r.interestComponentPaise)),
                            PdfTableCell(fmtAmt(r.paidAmountPaise), bold = true),
                            PdfTableCell(fmtAmt(r.closingPrincipalPaise), bold = true)
                        ),
                        exportValues = listOf(
                            dateFmt.format(Date(if (r.paidDate > 0L) r.paidDate else r.dueDate)),
                            label,
                            r.entryType,
                            toRupees(r.principalComponentPaise),
                            toRupees(r.interestComponentPaise),
                            toRupees(r.paidAmountPaise),
                            toRupees(r.closingPrincipalPaise)
                        )
                    )
                )
            }
            if (targetLoans.size > 1 && lnRows.isNotEmpty()) {
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(""),
                            PdfTableCell("Subtotal: ${ln.loanName}", bold = true),
                            PdfTableCell("${lnRows.size} paid"),
                            PdfTableCell(fmtAmt(lnPrin), bold = true),
                            PdfTableCell(fmtAmt(lnInt), bold = true),
                            PdfTableCell(fmtAmt(lnTot), bold = true),
                            PdfTableCell(fmtAmt(ln.outstandingPrincipalPaise), bold = true)
                        ),
                        exportValues = listOf("", "Subtotal: ${ln.loanName}", "${lnRows.size} paid", toRupees(lnPrin), toRupees(lnInt), toRupees(lnTot), toRupees(ln.outstandingPrincipalPaise)),
                        style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                    )
                )
            }
        }

        val totalPrincipal = targetLoans.sumOf { it.principalPaise }
        val totalOutstanding = targetLoans.sumOf { it.outstandingPrincipalPaise }
        val title = if (loan != null) "Loan Statement — ${loan.loanName}" else "Loan Statement (All Accounts)"
        val filterDesc = if (loan != null) {
            val rateStr = "${loan.interestRateBps / 100}.${(loan.interestRateBps % 100).toString().padStart(2, '0')}%"
            "${loan.loanType} • ${loan.partyName.ifBlank { "Lender/Borrower" }} • $rateStr (${loan.interestType.replace('_', ' ')})"
        } else {
            "${targetLoans.size} Loan Account(s)"
        }

        return ReportPdfDocumentSpec(
            reportId = "loan_statement",
            title = title,
            periodLabel = periodLabel,
            filtersApplied = filterDesc,
            kpiBoxes = listOf(
                ReportKpiBox("Principal", fmtRupee(totalPrincipal)),
                ReportKpiBox("Principal Paid", fmtRupee(totPrincipalPaid), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Interest Paid", fmtRupee(totInterestPaid)),
                ReportKpiBox("Outstanding", fmtRupee(totalOutstanding), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell(""),
                PdfTableCell("TOTAL PAID", bold = true),
                PdfTableCell("${rows.size} rows", bold = true),
                PdfTableCell(fmtAmt(totPrincipalPaid), bold = true),
                PdfTableCell(fmtAmt(totInterestPaid), bold = true),
                PdfTableCell(fmtAmt(totPaid), bold = true),
                PdfTableCell(fmtAmt(totalOutstanding), bold = true)
            ),
            footerExportValues = listOf("", "TOTAL PAID", "", toRupees(totPrincipalPaid), toRupees(totInterestPaid), toRupees(totPaid), toRupees(totalOutstanding)),
            emptyMessage = "No EMI payments or prepayments recorded yet.",
            fileNameBase = if (loan != null) "Loan-Statement-${loan.loanName.replace(" ", "-")}" else "Loan-Statement"
        )
    }

    // -------------------------------------------------------------------------
    // 6. EMI SCHEDULE REPORT
    // -------------------------------------------------------------------------
    fun buildEmiScheduleSpec(
        loan: LoanEntity?,
        allLoans: List<LoanEntity>,
        schedules: List<LoanScheduleEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): ReportPdfDocumentSpec {
        val targetLoans = if (loan != null) listOf(loan) else allLoans.filter { !it.isDeleted }
        val targetMap = targetLoans.associateBy { it.id }
        val rowsSource = schedules
            .filter { !it.isDeleted && it.loanId in targetMap }
            .sortedWith(compareBy<LoanScheduleEntity> { it.dueDate }.thenBy { it.installmentNo })

        val columns = listOf(
            PdfTableColumn("#", 6f, PdfCellAlign.CENTER, isNumeric = true),
            PdfTableColumn("Due Date", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Loan Account", 19f, PdfCellAlign.LEFT),
            PdfTableColumn("Principal (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Interest (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("EMI (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Closing (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 9f, PdfCellAlign.CENTER)
        )

        var sumPrin = 0L
        var sumInt = 0L
        var sumEmi = 0L

        val rows = rowsSource.map { r ->
            sumPrin += r.principalComponentPaise
            sumInt += r.interestComponentPaise
            sumEmi += r.emiAmountPaise
            val effStatus = LoanEmiCalculator.effectiveScheduleStatus(r, nowMs)
            val statusColor = when (effStatus) {
                Step5BConstants.SCHEDULE_PAID -> VanijyaPdfConstants.COLOR_SUCCESS_GREEN
                Step5BConstants.SCHEDULE_OVERDUE -> VanijyaPdfConstants.COLOR_ALERT_RED
                else -> VanijyaPdfConstants.COLOR_AMBER_PARTIAL
            }
            val loanName = targetMap[r.loanId]?.loanName ?: "Loan"
            ReportDataRow(
                cells = listOf(
                    PdfTableCell("${r.installmentNo}"),
                    PdfTableCell(dateFmt.format(Date(r.dueDate))),
                    PdfTableCell(loanName, subText = if (r.entryType == Step5BConstants.SCHEDULE_PREPAYMENT) "Prepayment" else "EMI", bold = true),
                    PdfTableCell(fmtAmt(r.principalComponentPaise)),
                    PdfTableCell(fmtAmt(r.interestComponentPaise)),
                    PdfTableCell(fmtAmt(r.emiAmountPaise), bold = true),
                    PdfTableCell(fmtAmt(r.closingPrincipalPaise)),
                    PdfTableCell(effStatus.lowercase().replaceFirstChar { it.uppercase() }, bold = true, textColor = statusColor)
                ),
                exportValues = listOf(
                    r.installmentNo,
                    dateFmt.format(Date(r.dueDate)),
                    loanName,
                    toRupees(r.principalComponentPaise),
                    toRupees(r.interestComponentPaise),
                    toRupees(r.emiAmountPaise),
                    toRupees(r.closingPrincipalPaise),
                    effStatus
                )
            )
        }

        val paidCount = rowsSource.count { it.status == Step5BConstants.SCHEDULE_PAID }
        val overdueCount = rowsSource.count { LoanEmiCalculator.effectiveScheduleStatus(it, nowMs) == Step5BConstants.SCHEDULE_OVERDUE }

        return ReportPdfDocumentSpec(
            reportId = "emi_schedule",
            title = if (loan != null) "EMI Schedule — ${loan.loanName}" else "Loan EMI Schedule",
            periodLabel = "Full Amortization Schedule",
            filtersApplied = if (loan != null) "${loan.loanName} (${loan.tenureMonths} months)" else "${targetLoans.size} Loan Account(s)",
            kpiBoxes = listOf(
                ReportKpiBox("Total Principal", fmtRupee(sumPrin)),
                ReportKpiBox("Total Interest", fmtRupee(sumInt)),
                ReportKpiBox("Total Payable", fmtRupee(sumEmi), "${rowsSource.size} installments"),
                ReportKpiBox("Status", "$paidCount Paid", "$overdueCount Overdue", valueColor = if (overdueCount > 0) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell(""),
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${rowsSource.size} rows", bold = true),
                PdfTableCell(fmtAmt(sumPrin), bold = true),
                PdfTableCell(fmtAmt(sumInt), bold = true),
                PdfTableCell(fmtAmt(sumEmi), bold = true),
                PdfTableCell(fmtAmt(0L), bold = true),
                PdfTableCell("", bold = true)
            ),
            footerExportValues = listOf("", "TOTAL", "${rowsSource.size} rows", toRupees(sumPrin), toRupees(sumInt), toRupees(sumEmi), 0.0, ""),
            emptyMessage = "No loan EMI schedules found.",
            fileNameBase = if (loan != null) "EMI-Schedule-${loan.loanName.replace(" ", "-")}" else "EMI-Schedule"
        )
    }
}
