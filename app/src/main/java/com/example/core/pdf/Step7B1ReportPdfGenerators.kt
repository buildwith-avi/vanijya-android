package com.example.core.pdf

import com.example.core.database.TxnEntity
import com.example.core.model.BalanceSheetReport
import com.example.core.model.CashFlowReport
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.GroupedBusinessMetricRow
import com.example.core.model.Money
import com.example.core.model.MonthComparisonRow
import com.example.core.model.ProfitAndLossReport
import com.example.core.model.SalesDocTypes
import com.example.core.model.StatementLineItem
import com.example.core.model.TrialBalanceReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Step 7B-1 Financial Statements & Business Reports PDF/Excel/CSV Spec Builders.
 * Reuses the single shared [VanijyaReportPdfEngine] and [VanijyaReportSpreadsheetExporter]
 * so column order, charts, totals, headers, and page numbers never diverge across formats.
 */
object Step7B1ReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupees(paise: Long): Double = paise / 100.0

    // ========================================================================
    // 1. FINANCIAL STATEMENTS (P&L, BALANCE SHEET, TRIAL BALANCE, CASH FLOW)
    // ========================================================================

    fun buildProfitAndLossSpec(pnl: ProfitAndLossReport): ReportPdfDocumentSpec {
        val compare = pnl.compareWithPrevious
        val columns = if (compare) {
            listOf(
                PdfTableColumn("Particulars", 40f, PdfCellAlign.LEFT),
                PdfTableColumn("Section", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Current (₹)", 16f, PdfCellAlign.RIGHT),
                PdfTableColumn("Previous (₹)", 15f, PdfCellAlign.RIGHT),
                PdfTableColumn("Change (₹)", 15f, PdfCellAlign.RIGHT)
            )
        } else {
            listOf(
                PdfTableColumn("Particulars", 56f, PdfCellAlign.LEFT),
                PdfTableColumn("Section", 20f, PdfCellAlign.LEFT),
                PdfTableColumn("Amount (₹)", 24f, PdfCellAlign.RIGHT)
            )
        }

        fun mapRow(item: StatementLineItem): ReportDataRow {
            val style = PdfTableRowStyle(
                kind = if (item.isSubtotal || item.isHighlight) PdfTableRowKind.SUBTOTAL else PdfTableRowKind.NORMAL,
                forceBold = item.isHighlight || item.isSubtotal
            )
            return if (compare) {
                val varSign = if (item.variancePaise > 0L) "+" else ""
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(item.label, bold = item.isSubtotal || item.isHighlight),
                        PdfTableCell(item.section),
                        PdfTableCell(fmtAmt(item.amountPaise), bold = item.isSubtotal || item.isHighlight),
                        PdfTableCell(fmtAmt(item.previousAmountPaise)),
                        PdfTableCell("$varSign${fmtAmt(item.variancePaise)}", bold = item.isHighlight)
                    ),
                    exportValues = listOf(
                        item.label, item.section,
                        toRupees(item.amountPaise),
                        toRupees(item.previousAmountPaise),
                        toRupees(item.variancePaise)
                    ),
                    style = style
                )
            } else {
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(item.label, bold = item.isSubtotal || item.isHighlight),
                        PdfTableCell(item.section),
                        PdfTableCell(fmtAmt(item.amountPaise), bold = item.isSubtotal || item.isHighlight)
                    ),
                    exportValues = listOf(item.label, item.section, toRupees(item.amountPaise)),
                    style = style
                )
            }
        }

        val allRows = (pnl.tradingRows + pnl.pnlRows).map(::mapRow)
        val totalExpenses = pnl.totalIndirectExpensesPaise + pnl.payrollCostPaise + pnl.depreciationPaise

        val chart = if (compare) {
            ReportChartSpec.GroupedBarChart(
                title = "Current vs Previous Period (${pnl.previousPeriodLabel})",
                categories = listOf("Net Sales", "Gross Profit", "Net Profit"),
                seriesAName = "Current",
                seriesAPaise = listOf(pnl.netSalesPaise.coerceAtLeast(0L), pnl.grossProfitPaise.coerceAtLeast(0L), pnl.netProfitPaise.coerceAtLeast(0L)),
                seriesBName = "Previous",
                seriesBPaise = listOf(pnl.prevNetSalesPaise.coerceAtLeast(0L), pnl.prevGrossProfitPaise.coerceAtLeast(0L), pnl.prevNetProfitPaise.coerceAtLeast(0L))
            )
        } else {
            ReportChartSpec.GroupedBarChart(
                title = "Revenue vs Cost & Profit Breakdown",
                categories = listOf("Sales", "COGS", "Expenses", "Net Profit"),
                seriesAName = "Income / Profit",
                seriesAPaise = listOf(pnl.netSalesPaise.coerceAtLeast(0L), 0L, pnl.otherIncomePaise.coerceAtLeast(0L), pnl.netProfitPaise.coerceAtLeast(0L)),
                seriesBName = "Costs / Expenses",
                seriesBPaise = listOf(0L, pnl.cogsPaise.coerceAtLeast(0L), totalExpenses.coerceAtLeast(0L), (-pnl.netProfitPaise).coerceAtLeast(0L))
            )
        }

        val filtersText = buildString {
            append("${pnl.fyCode} • Stock: ${pnl.costingMethod.label}")
            append(" • Depreciation: ${if (pnl.includeDepreciation) "Included" else "Excluded"}")
            if (compare) append(" • Compared vs ${pnl.previousPeriodLabel}")
        }

        return ReportPdfDocumentSpec(
            reportId = "pnl",
            title = "PROFIT & LOSS STATEMENT",
            periodLabel = pnl.periodLabel,
            filtersApplied = filtersText,
            kpiBoxes = listOf(
                ReportKpiBox("Net Sales", fmtRupee(pnl.netSalesPaise), "Less returns ${fmtRupee(pnl.saleReturnsPaise)}"),
                ReportKpiBox("Gross Profit", fmtRupee(pnl.grossProfitPaise), "Margin ${FinancialStatementsEngine.formatBpsPct(pnl.grossMarginBps)}"),
                ReportKpiBox("Operating Costs", fmtRupee(totalExpenses), "Indirect + Payroll + Depr"),
                ReportKpiBox("Net Profit", fmtRupee(pnl.netProfitPaise), "Margin ${FinancialStatementsEngine.formatBpsPct(pnl.netMarginBps)}")
            ),
            chart = chart,
            columns = columns,
            rows = allRows,
            fileNameBase = "profit_and_loss_${pnl.fyCode.replace(" ", "_")}",
            notesFooter = "Owner drawings are excluded from P&L and deducted directly from Owner's Capital on the Balance Sheet."
        )
    }

    fun buildBalanceSheetSpec(bs: BalanceSheetReport): ReportPdfDocumentSpec {
        val asOfStr = dateFmt.format(Date(bs.asOfDateMs))
        val columns = listOf(
            PdfTableColumn("Particulars", 62f, PdfCellAlign.LEFT),
            PdfTableColumn("Notes", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Amount (₹)", 22f, PdfCellAlign.RIGHT)
        )

        fun mapSectionRows(items: List<StatementLineItem>): List<ReportDataRow> = items.map { item ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(item.label, bold = item.isSubtotal || item.isHighlight),
                    PdfTableCell(item.drillDownNote.take(28)),
                    PdfTableCell(fmtAmt(item.amountPaise), bold = item.isSubtotal || item.isHighlight)
                ),
                exportValues = listOf(item.label, item.drillDownNote, toRupees(item.amountPaise)),
                style = PdfTableRowStyle(
                    kind = if (item.isSubtotal || item.isHighlight) PdfTableRowKind.SUBTOTAL else PdfTableRowKind.NORMAL,
                    forceBold = item.isHighlight || item.isSubtotal
                )
            )
        }

        val liabSection = ReportSubTableSection(
            sectionTitle = "Liabilities & Owner's Equity",
            columns = columns,
            rows = mapSectionRows(bs.liabilityRows)
        )
        val assetSection = ReportSubTableSection(
            sectionTitle = "Assets",
            columns = columns,
            rows = mapSectionRows(bs.assetRows)
        )

        val statusLabel = if (bs.isBalanced) "Balanced" else "Diff ${fmtRupee(abs(bs.differencePaise))}"
        val statusSub = if (bs.isBalanced) "Assets = Liab + Equity" else "Check Opening Balances"

        return ReportPdfDocumentSpec(
            reportId = "balancesheet",
            title = "BALANCE SHEET",
            periodLabel = "As at $asOfStr (${bs.fyCode})",
            filtersApplied = "Stock: ${bs.costingMethod.label} • Depreciation: ${if (bs.includeDepreciation) "Included" else "Excluded"}",
            kpiBoxes = listOf(
                ReportKpiBox("Total Assets", fmtRupee(bs.totalAssetsPaise), "Stock ${fmtRupee(bs.closingStockPaise)}"),
                ReportKpiBox("Closing Capital", fmtRupee(bs.closingCapitalPaise), "Drawings ${fmtRupee(bs.drawingsPaise)}"),
                ReportKpiBox("Cash & Bank", fmtRupee(bs.cashInHandPaise + bs.bankBalancesTotalPaise), "Debtors ${fmtRupee(bs.sundryDebtorsPaise)}"),
                ReportKpiBox("Balance Check", statusLabel, statusSub)
            ),
            chart = ReportChartSpec.HorizontalSplitChart(
                title = "Asset Composition",
                slices = listOf(
                    "Cash & Bank" to (bs.cashInHandPaise + bs.bankBalancesTotalPaise).coerceAtLeast(0L),
                    "Sundry Debtors" to bs.sundryDebtorsPaise.coerceAtLeast(0L),
                    "Closing Stock" to bs.closingStockPaise.coerceAtLeast(0L),
                    "Fixed Assets" to bs.fixedAssetsNetPaise.coerceAtLeast(0L),
                    "Other & ITC" to (bs.loansGivenPaise + bs.advancesPaidPaise + bs.gstInputCreditPaise + bs.otherAssetsPaise).coerceAtLeast(0L)
                ).filter { it.second > 0L }
            ),
            columns = columns,
            rows = mapSectionRows(bs.liabilityRows),
            extraSections = listOf(assetSection),
            fileNameBase = "balance_sheet_${bs.fyCode.replace(" ", "_")}",
            notesFooter = if (bs.isBalanced) {
                "Balance Sheet tallies cleanly: Total Assets equal Total Liabilities & Equity."
            } else {
                "Difference in opening balances of ${fmtRupee(abs(bs.differencePaise))}. Complete Settings > Data > Opening balances to reconcile."
            }
        )
    }

    fun buildTrialBalanceSpec(tb: TrialBalanceReport): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Account Head", 38f, PdfCellAlign.LEFT),
            PdfTableColumn("Group", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Debit (₹)", 20f, PdfCellAlign.RIGHT),
            PdfTableColumn("Credit (₹)", 20f, PdfCellAlign.RIGHT)
        )
        val rows = tb.rows.map { r ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.accountHead, bold = false),
                    PdfTableCell(r.group),
                    PdfTableCell(if (r.debitPaise > 0L) fmtAmt(r.debitPaise) else "—"),
                    PdfTableCell(if (r.creditPaise > 0L) fmtAmt(r.creditPaise) else "—")
                ),
                exportValues = listOf(
                    r.accountHead,
                    r.group,
                    if (r.debitPaise > 0L) toRupees(r.debitPaise) else 0.0,
                    if (r.creditPaise > 0L) toRupees(r.creditPaise) else 0.0
                )
            )
        }
        val footer = listOf(
            PdfTableCell("TOTAL (${tb.rows.size} heads)", bold = true),
            PdfTableCell(if (tb.isBalanced) "Balanced" else "Diff ${fmtAmt(abs(tb.differencePaise))}", bold = true),
            PdfTableCell(fmtAmt(tb.totalDebitPaise), bold = true),
            PdfTableCell(fmtAmt(tb.totalCreditPaise), bold = true)
        )
        return ReportPdfDocumentSpec(
            reportId = "trial_balance",
            title = "TRIAL BALANCE",
            periodLabel = tb.periodLabel,
            filtersApplied = "${tb.fyCode} • All Active Account Heads",
            kpiBoxes = listOf(
                ReportKpiBox("Total Debit", fmtRupee(tb.totalDebitPaise), "${tb.rows.count { it.debitPaise > 0L }} debit heads"),
                ReportKpiBox("Total Credit", fmtRupee(tb.totalCreditPaise), "${tb.rows.count { it.creditPaise > 0L }} credit heads"),
                ReportKpiBox("Difference", fmtRupee(abs(tb.differencePaise)), if (tb.isBalanced) "Equal sides verified" else "Check Opening Balances")
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = footer,
            footerExportValues = listOf("TOTAL", if (tb.isBalanced) "Balanced" else "Difference", toRupees(tb.totalDebitPaise), toRupees(tb.totalCreditPaise)),
            fileNameBase = "trial_balance_${tb.fyCode.replace(" ", "_")}"
        )
    }

    fun buildCashFlowStatementSpec(cf: CashFlowReport): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Activity & Particulars", 54f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Cash Flow (₹)", 24f, PdfCellAlign.RIGHT)
        )
        val rows = buildList {
            cf.operatingRows.forEach { r ->
                add(ReportDataRow(
                    cells = listOf(PdfTableCell(r.label), PdfTableCell("Operating"), PdfTableCell(fmtAmt(r.amountPaise))),
                    exportValues = listOf(r.label, "Operating", toRupees(r.amountPaise))
                ))
            }
            add(ReportDataRow(
                cells = listOf(PdfTableCell("Net Cash from Operating Activities", bold = true), PdfTableCell("Subtotal"), PdfTableCell(fmtAmt(cf.netOperatingPaise), bold = true)),
                exportValues = listOf("Net Cash from Operating Activities", "Subtotal", toRupees(cf.netOperatingPaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
            ))
            cf.investingRows.forEach { r ->
                add(ReportDataRow(
                    cells = listOf(PdfTableCell(r.label), PdfTableCell("Investing"), PdfTableCell(fmtAmt(r.amountPaise))),
                    exportValues = listOf(r.label, "Investing", toRupees(r.amountPaise))
                ))
            }
            add(ReportDataRow(
                cells = listOf(PdfTableCell("Net Cash from Investing Activities", bold = true), PdfTableCell("Subtotal"), PdfTableCell(fmtAmt(cf.netInvestingPaise), bold = true)),
                exportValues = listOf("Net Cash from Investing Activities", "Subtotal", toRupees(cf.netInvestingPaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
            ))
            cf.financingRows.forEach { r ->
                add(ReportDataRow(
                    cells = listOf(PdfTableCell(r.label), PdfTableCell("Financing"), PdfTableCell(fmtAmt(r.amountPaise))),
                    exportValues = listOf(r.label, "Financing", toRupees(r.amountPaise))
                ))
            }
            add(ReportDataRow(
                cells = listOf(PdfTableCell("Net Cash from Financing Activities", bold = true), PdfTableCell("Subtotal"), PdfTableCell(fmtAmt(cf.netFinancingPaise), bold = true)),
                exportValues = listOf("Net Cash from Financing Activities", "Subtotal", toRupees(cf.netFinancingPaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
            ))
            add(ReportDataRow(
                cells = listOf(PdfTableCell("Opening Cash & Bank Balance", bold = true), PdfTableCell("Opening"), PdfTableCell(fmtAmt(cf.openingCashAndBankPaise), bold = true)),
                exportValues = listOf("Opening Cash & Bank Balance", "Opening", toRupees(cf.openingCashAndBankPaise))
            ))
            add(ReportDataRow(
                cells = listOf(PdfTableCell("Closing Cash & Bank Balance", bold = true), PdfTableCell("Closing"), PdfTableCell(fmtAmt(cf.closingCashAndBankPaise), bold = true)),
                exportValues = listOf("Closing Cash & Bank Balance", "Closing", toRupees(cf.closingCashAndBankPaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
            ))
        }
        return ReportPdfDocumentSpec(
            reportId = "cash_flow",
            title = "CASH FLOW STATEMENT",
            periodLabel = cf.periodLabel,
            filtersApplied = "${cf.fyCode} • Operating, Investing & Financing",
            kpiBoxes = listOf(
                ReportKpiBox("Opening Cash & Bank", fmtRupee(cf.openingCashAndBankPaise)),
                ReportKpiBox("Operating Flow", fmtRupee(cf.netOperatingPaise)),
                ReportKpiBox("Financing Flow", fmtRupee(cf.netFinancingPaise)),
                ReportKpiBox("Closing Cash & Bank", fmtRupee(cf.closingCashAndBankPaise), "Net ${fmtRupee(cf.netCashChangePaise)}")
            ),
            chart = ReportChartSpec.GroupedBarChart(
                title = "Cash Flow by Activity",
                categories = listOf("Operating", "Investing", "Financing"),
                seriesAName = "Inflow (+)",
                seriesAPaise = listOf(cf.netOperatingPaise.coerceAtLeast(0L), cf.netInvestingPaise.coerceAtLeast(0L), cf.netFinancingPaise.coerceAtLeast(0L)),
                seriesBName = "Outflow (-)",
                seriesBPaise = listOf((-cf.netOperatingPaise).coerceAtLeast(0L), (-cf.netInvestingPaise).coerceAtLeast(0L), (-cf.netFinancingPaise).coerceAtLeast(0L))
            ),
            columns = columns,
            rows = rows,
            fileNameBase = "cash_flow_statement_${cf.fyCode.replace(" ", "_")}"
        )
    }

    // ========================================================================
    // 2. STEP 7B-1 BUSINESS REPORTS
    // ========================================================================

    fun buildSaleByCategorySpec(
        rows: List<GroupedBusinessMetricRow>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Category", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("SKUs", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Qty Sold", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Taxable (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Sales Total (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Margin %", 12f, PdfCellAlign.RIGHT)
        )
        val totalSales = rows.sumOf { it.totalPaise }
        val totalTaxable = rows.sumOf { it.taxablePaise }
        val totalProfit = rows.sumOf { it.profitPaise }
        val avgMargin = if (totalTaxable > 0L) (totalProfit * 10_000L) / totalTaxable else 0L
        return ReportPdfDocumentSpec(
            reportId = "sale_by_category",
            title = "SALE BY CATEGORY",
            periodLabel = periodLabel,
            filtersApplied = "All Active Categories",
            kpiBoxes = listOf(
                ReportKpiBox("Categories", "${rows.size}", "${rows.sumOf { it.qty }} units sold"),
                ReportKpiBox("Taxable Sales", fmtRupee(totalTaxable)),
                ReportKpiBox("Total Sales", fmtRupee(totalSales)),
                ReportKpiBox("Avg Margin", FinancialStatementsEngine.formatBpsPct(avgMargin), "Profit ${fmtRupee(totalProfit)}")
            ),
            chart = ReportChartSpec.HorizontalSplitChart(
                title = "Sales Share by Category",
                slices = rows.take(6).map { it.label to it.totalPaise }
            ),
            columns = columns,
            rows = rows.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.label, bold = true),
                        PdfTableCell(r.subtitle),
                        PdfTableCell(r.qty.toString()),
                        PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.taxPaise)),
                        PdfTableCell(fmtAmt(r.totalPaise), bold = true),
                        PdfTableCell(FinancialStatementsEngine.formatBpsPct(r.marginBps))
                    ),
                    exportValues = listOf(r.label, r.subtitle, r.qty, toRupees(r.taxablePaise), toRupees(r.taxPaise), toRupees(r.totalPaise), FinancialStatementsEngine.formatBpsPct(r.marginBps))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${rows.size} cats", bold = true),
                PdfTableCell(rows.sumOf { it.qty }.toString(), bold = true),
                PdfTableCell(fmtAmt(totalTaxable), bold = true),
                PdfTableCell(fmtAmt(rows.sumOf { it.taxPaise }), bold = true),
                PdfTableCell(fmtAmt(totalSales), bold = true),
                PdfTableCell(FinancialStatementsEngine.formatBpsPct(avgMargin), bold = true)
            )
        )
    }

    fun buildSaleBySalespersonSpec(
        rows: List<GroupedBusinessMetricRow>,
        periodLabel: String,
        salespersonFilter: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Salesperson", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("Bills", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Taxable (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Sales (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Gross Profit (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Margin", 8f, PdfCellAlign.RIGHT)
        )
        val totalSales = rows.sumOf { it.totalPaise }
        val totalBills = rows.sumOf { it.count }
        val totalProfit = rows.sumOf { it.profitPaise }
        return ReportPdfDocumentSpec(
            reportId = "sale_by_salesperson",
            title = "SALE BY SALESPERSON",
            periodLabel = periodLabel,
            filtersApplied = if (salespersonFilter == "All") "All Local Users / Salespersons" else "Salesperson: $salespersonFilter",
            kpiBoxes = listOf(
                ReportKpiBox("Salespersons", "${rows.size}"),
                ReportKpiBox("Invoices", "$totalBills"),
                ReportKpiBox("Total Sales", fmtRupee(totalSales)),
                ReportKpiBox("Gross Profit", fmtRupee(totalProfit))
            ),
            chart = ReportChartSpec.HorizontalSplitChart(
                title = "Sales Contribution by Salesperson",
                slices = rows.take(6).map { it.label to it.totalPaise }
            ),
            columns = columns,
            rows = rows.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.label, bold = true),
                        PdfTableCell(r.count.toString()),
                        PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.taxPaise)),
                        PdfTableCell(fmtAmt(r.totalPaise), bold = true),
                        PdfTableCell(fmtAmt(r.profitPaise)),
                        PdfTableCell(FinancialStatementsEngine.formatBpsPct(r.marginBps))
                    ),
                    exportValues = listOf(r.label, r.count, toRupees(r.taxablePaise), toRupees(r.taxPaise), toRupees(r.totalPaise), toRupees(r.profitPaise), FinancialStatementsEngine.formatBpsPct(r.marginBps))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell(totalBills.toString(), bold = true),
                PdfTableCell(fmtAmt(rows.sumOf { it.taxablePaise }), bold = true),
                PdfTableCell(fmtAmt(rows.sumOf { it.taxPaise }), bold = true),
                PdfTableCell(fmtAmt(totalSales), bold = true),
                PdfTableCell(fmtAmt(totalProfit), bold = true),
                PdfTableCell("", bold = true)
            )
        )
    }

    fun buildSaleReturnsSpec(
        transactions: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val returns = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) && it.docType == SalesDocTypes.CREDIT_NOTE
        }.sortedByDescending { it.txnDate }
        val columns = listOf(
            PdfTableColumn("Date", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Credit Note No", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Customer", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Reason / Notes", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 10f, PdfCellAlign.RIGHT)
        )
        return ReportPdfDocumentSpec(
            reportId = "sale_returns",
            title = "SALE RETURNS (CREDIT NOTES)",
            periodLabel = periodLabel,
            filtersApplied = "All Active Sale Returns / Credit Notes",
            kpiBoxes = listOf(
                ReportKpiBox("Return Docs", "${returns.size}"),
                ReportKpiBox("Taxable Value", fmtRupee(returns.sumOf { it.taxableSubtotalPaise })),
                ReportKpiBox("GST Reversed", fmtRupee(returns.sumOf { it.totalTaxPaise })),
                ReportKpiBox("Total Returns", fmtRupee(returns.sumOf { it.grandTotalPaise }))
            ),
            columns = columns,
            rows = returns.map { d ->
                val ds = dateFmt.format(Date(d.txnDate))
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(ds),
                        PdfTableCell(d.docNumber, bold = true),
                        PdfTableCell(d.partyName.ifBlank { "Walk-in" }),
                        PdfTableCell(d.notes.ifBlank { "Sale return" }.take(28)),
                        PdfTableCell(fmtAmt(d.taxableSubtotalPaise)),
                        PdfTableCell(fmtAmt(d.totalTaxPaise)),
                        PdfTableCell(fmtAmt(d.grandTotalPaise), bold = true)
                    ),
                    exportValues = listOf(ds, d.docNumber, d.partyName, d.notes, toRupees(d.taxableSubtotalPaise), toRupees(d.totalTaxPaise), toRupees(d.grandTotalPaise))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL (${returns.size})", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(returns.sumOf { it.taxableSubtotalPaise }), bold = true),
                PdfTableCell(fmtAmt(returns.sumOf { it.totalTaxPaise }), bold = true),
                PdfTableCell(fmtAmt(returns.sumOf { it.grandTotalPaise }), bold = true)
            )
        )
    }

    fun buildPartyWiseProfitAndLossSpec(
        rows: List<GroupedBusinessMetricRow>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Customer", 28f, PdfCellAlign.LEFT),
            PdfTableColumn("Activity", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Net Sales (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("COGS Cost (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("Profit / Loss (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Margin %", 12f, PdfCellAlign.RIGHT)
        )
        val totSales = rows.sumOf { it.taxablePaise }
        val totCost = rows.sumOf { it.costPaise }
        val totProfit = rows.sumOf { it.profitPaise }
        val overallMargin = if (totSales > 0L) (totProfit * 10_000L) / totSales else 0L
        return ReportPdfDocumentSpec(
            reportId = "party_wise_pnl",
            title = "PARTY-WISE PROFIT & LOSS",
            periodLabel = periodLabel,
            filtersApplied = "Net of Sale Returns • COGS Costed",
            kpiBoxes = listOf(
                ReportKpiBox("Customers", "${rows.size}"),
                ReportKpiBox("Net Taxable Sales", fmtRupee(totSales)),
                ReportKpiBox("Total Profit", fmtRupee(totProfit)),
                ReportKpiBox("Avg Margin", FinancialStatementsEngine.formatBpsPct(overallMargin))
            ),
            chart = ReportChartSpec.HorizontalSplitChart(
                title = "Top Profit-Contributing Customers",
                slices = rows.filter { it.profitPaise > 0L }.take(6).map { it.label to it.profitPaise }
            ),
            columns = columns,
            rows = rows.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.label, bold = true),
                        PdfTableCell(r.subtitle),
                        PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.costPaise)),
                        PdfTableCell(fmtAmt(r.profitPaise), bold = true),
                        PdfTableCell(FinancialStatementsEngine.formatBpsPct(r.marginBps))
                    ),
                    exportValues = listOf(r.label, r.subtitle, toRupees(r.taxablePaise), toRupees(r.costPaise), toRupees(r.profitPaise), FinancialStatementsEngine.formatBpsPct(r.marginBps))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${rows.size} parties", bold = true),
                PdfTableCell(fmtAmt(totSales), bold = true),
                PdfTableCell(fmtAmt(totCost), bold = true),
                PdfTableCell(fmtAmt(totProfit), bold = true),
                PdfTableCell(FinancialStatementsEngine.formatBpsPct(overallMargin), bold = true)
            )
        )
    }

    fun buildPendingOrdersSpec(
        transactions: List<TxnEntity>,
        orderTypeFilter: String,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val orders = transactions.filter {
            !it.isDeleted &&
                !it.status.equals("Cancelled", ignoreCase = true) &&
                !it.status.equals("Converted", ignoreCase = true) &&
                !it.status.equals("Completed", ignoreCase = true) &&
                !it.status.equals("Closed", ignoreCase = true) &&
                when (orderTypeFilter) {
                    "Sale Orders" -> it.docType == SalesDocTypes.SALE_ORDER
                    "Purchase Orders" -> it.docType == SalesDocTypes.PURCHASE_ORDER
                    else -> it.docType == SalesDocTypes.SALE_ORDER || it.docType == SalesDocTypes.PURCHASE_ORDER
                }
        }.sortedBy { it.txnDate }
        val columns = listOf(
            PdfTableColumn("Date", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Order No", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Type", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Party", 25f, PdfCellAlign.LEFT),
            PdfTableColumn("Status", 13f, PdfCellAlign.CENTER),
            PdfTableColumn("Order Value (₹)", 20f, PdfCellAlign.RIGHT)
        )
        val saleOrdersVal = orders.filter { it.docType == SalesDocTypes.SALE_ORDER }.sumOf { it.grandTotalPaise }
        val purOrdersVal = orders.filter { it.docType == SalesDocTypes.PURCHASE_ORDER }.sumOf { it.grandTotalPaise }
        return ReportPdfDocumentSpec(
            reportId = "pending_orders",
            title = "PENDING ORDERS (SALE & PURCHASE)",
            periodLabel = periodLabel,
            filtersApplied = "Order Type: $orderTypeFilter • Open / Unconverted",
            kpiBoxes = listOf(
                ReportKpiBox("Open Orders", "${orders.size}"),
                ReportKpiBox("Sale Orders", fmtRupee(saleOrdersVal)),
                ReportKpiBox("Purchase Orders", fmtRupee(purOrdersVal)),
                ReportKpiBox("Combined Value", fmtRupee(saleOrdersVal + purOrdersVal))
            ),
            columns = columns,
            rows = orders.map { d ->
                val ds = dateFmt.format(Date(d.txnDate))
                val typeLabel = if (d.docType == SalesDocTypes.SALE_ORDER) "Sale Order" else "Purchase Order"
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(ds),
                        PdfTableCell(d.docNumber, bold = true),
                        PdfTableCell(typeLabel),
                        PdfTableCell(d.partyName.ifBlank { "Party" }),
                        PdfTableCell(d.status.ifBlank { "Open" }),
                        PdfTableCell(fmtAmt(d.grandTotalPaise), bold = true)
                    ),
                    exportValues = listOf(ds, d.docNumber, typeLabel, d.partyName, d.status, toRupees(d.grandTotalPaise))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL (${orders.size})", bold = true),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(saleOrdersVal + purOrdersVal), bold = true)
            )
        )
    }

    fun buildDeliveryChallanStatusSpec(
        transactions: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val challans = transactions.filter {
            !it.isDeleted && it.docType == SalesDocTypes.DELIVERY_CHALLAN
        }.sortedByDescending { it.txnDate }
        val columns = listOf(
            PdfTableColumn("Date", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Challan No", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Customer", 28f, PdfCellAlign.LEFT),
            PdfTableColumn("Status", 15f, PdfCellAlign.CENTER),
            PdfTableColumn("Vehicle / Notes", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Value (₹)", 14f, PdfCellAlign.RIGHT)
        )
        val openCount = challans.count { !it.status.equals("Converted", ignoreCase = true) && !it.status.equals("Cancelled", ignoreCase = true) }
        val convertedCount = challans.count { it.status.equals("Converted", ignoreCase = true) }
        return ReportPdfDocumentSpec(
            reportId = "delivery_challan_status",
            title = "DELIVERY CHALLAN STATUS",
            periodLabel = periodLabel,
            filtersApplied = "All Delivery Challans (Open, Converted & Cancelled)",
            kpiBoxes = listOf(
                ReportKpiBox("Total Challans", "${challans.size}"),
                ReportKpiBox("Open / Unbilled", "$openCount"),
                ReportKpiBox("Converted to Bill", "$convertedCount"),
                ReportKpiBox("Total Value", fmtRupee(challans.sumOf { it.grandTotalPaise }))
            ),
            columns = columns,
            rows = challans.map { d ->
                val ds = dateFmt.format(Date(d.txnDate))
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(ds),
                        PdfTableCell(d.docNumber, bold = true),
                        PdfTableCell(d.partyName.ifBlank { "Customer" }),
                        PdfTableCell(d.status.ifBlank { "Open" }, bold = true),
                        PdfTableCell(d.notes.take(22)),
                        PdfTableCell(fmtAmt(d.grandTotalPaise), bold = true)
                    ),
                    exportValues = listOf(ds, d.docNumber, d.partyName, d.status, d.notes, toRupees(d.grandTotalPaise))
                )
            }
        )
    }

    fun buildTopCustomersSpec(
        transactions: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val grouped = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) && it.docType in SalesDocTypes.salesRevenueTypes
        }.groupBy { it.partyId.ifBlank { it.partyName } }.map { (_, list) ->
            val name = list.first().partyName.ifBlank { "Walk-in Customer" }
            val total = list.sumOf { it.grandTotalPaise }
            val paid = list.sumOf { it.paidAmountPaise }
            val due = list.sumOf { it.balanceAmountPaise }
            Triple(name, list.size, Triple(total, paid, due))
        }.sortedByDescending { it.third.first }

        val columns = listOf(
            PdfTableColumn("#", 6f, PdfCellAlign.CENTER),
            PdfTableColumn("Customer", 30f, PdfCellAlign.LEFT),
            PdfTableColumn("Bills", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Sales (₹)", 18f, PdfCellAlign.RIGHT),
            PdfTableColumn("Collected (₹)", 18f, PdfCellAlign.RIGHT),
            PdfTableColumn("Pending Due (₹)", 18f, PdfCellAlign.RIGHT)
        )
        return ReportPdfDocumentSpec(
            reportId = "top_customers",
            title = "TOP CUSTOMERS",
            periodLabel = periodLabel,
            filtersApplied = "Ranked by Gross Sales Value",
            kpiBoxes = listOf(
                ReportKpiBox("Active Buyers", "${grouped.size}"),
                ReportKpiBox("Top Customer", grouped.firstOrNull()?.first?.take(18) ?: "—"),
                ReportKpiBox("Total Sales", fmtRupee(grouped.sumOf { it.third.first })),
                ReportKpiBox("Pending Dues", fmtRupee(grouped.sumOf { it.third.third }))
            ),
            chart = ReportChartSpec.HorizontalSplitChart(
                title = "Top 6 Customers by Sales",
                slices = grouped.take(6).map { it.first to it.third.first }
            ),
            columns = columns,
            rows = grouped.mapIndexed { i, item ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell("${i + 1}"),
                        PdfTableCell(item.first, bold = true),
                        PdfTableCell(item.second.toString()),
                        PdfTableCell(fmtAmt(item.third.first), bold = true),
                        PdfTableCell(fmtAmt(item.third.second)),
                        PdfTableCell(fmtAmt(item.third.third))
                    ),
                    exportValues = listOf(i + 1, item.first, item.second, toRupees(item.third.first), toRupees(item.third.second), toRupees(item.third.third))
                )
            }
        )
    }

    fun buildTopItemsSpec(
        rows: List<GroupedBusinessMetricRow>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("#", 6f, PdfCellAlign.CENTER),
            PdfTableColumn("Item Name", 30f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Qty Sold", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Sales (₹)", 18f, PdfCellAlign.RIGHT),
            PdfTableColumn("Profit (₹)", 18f, PdfCellAlign.RIGHT)
        )
        return ReportPdfDocumentSpec(
            reportId = "top_items",
            title = "TOP SELLING ITEMS",
            periodLabel = periodLabel,
            filtersApplied = "Ranked by Sales Revenue",
            kpiBoxes = listOf(
                ReportKpiBox("SKUs Sold", "${rows.size}"),
                ReportKpiBox("Top SKU", rows.firstOrNull()?.label?.take(18) ?: "—"),
                ReportKpiBox("Total Qty", "${rows.sumOf { it.qty }}"),
                ReportKpiBox("Revenue", fmtRupee(rows.sumOf { it.totalPaise }))
            ),
            chart = ReportChartSpec.HorizontalSplitChart(
                title = "Top 6 Items by Revenue",
                slices = rows.take(6).map { it.label to it.totalPaise }
            ),
            columns = columns,
            rows = rows.mapIndexed { idx, r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell("${idx + 1}"),
                        PdfTableCell(r.label, bold = true),
                        PdfTableCell(r.subtitle),
                        PdfTableCell(r.qty.toString()),
                        PdfTableCell(fmtAmt(r.totalPaise), bold = true),
                        PdfTableCell(fmtAmt(r.profitPaise))
                    ),
                    exportValues = listOf(idx + 1, r.label, r.subtitle, r.qty, toRupees(r.totalPaise), toRupees(r.profitPaise))
                )
            }
        )
    }

    fun buildSlowMovingItemsSpec(
        rows: List<GroupedBusinessMetricRow>,
        thresholdDays: Int,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Item Name", 34f, PdfCellAlign.LEFT),
            PdfTableColumn("Idle Status", 20f, PdfCellAlign.LEFT),
            PdfTableColumn("Stock Qty", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Unit Cost (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Tied-up Value (₹)", 18f, PdfCellAlign.RIGHT)
        )
        val totalTiedUp = rows.sumOf { it.totalPaise }
        return ReportPdfDocumentSpec(
            reportId = "slow_moving_items",
            title = "SLOW-MOVING ITEMS",
            periodLabel = periodLabel,
            filtersApplied = "No outward sale in last $thresholdDays+ days",
            kpiBoxes = listOf(
                ReportKpiBox("Slow SKUs", "${rows.size}"),
                ReportKpiBox("Threshold", "$thresholdDays days"),
                ReportKpiBox("Units Idle", "${rows.sumOf { it.qty }}"),
                ReportKpiBox("Tied-up Capital", fmtRupee(totalTiedUp))
            ),
            columns = columns,
            rows = rows.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.label, bold = true),
                        PdfTableCell(r.subtitle),
                        PdfTableCell(r.qty.toString()),
                        PdfTableCell(fmtAmt(r.costPaise)),
                        PdfTableCell(fmtAmt(r.totalPaise), bold = true)
                    ),
                    exportValues = listOf(r.label, r.subtitle, r.qty, toRupees(r.costPaise), toRupees(r.totalPaise))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL (${rows.size} SKUs)", bold = true),
                PdfTableCell(""),
                PdfTableCell(rows.sumOf { it.qty }.toString(), bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(totalTiedUp), bold = true)
            )
        )
    }

    fun buildMarginAnalysisSpec(
        rows: List<GroupedBusinessMetricRow>,
        groupByLabel: String,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val sorted = rows.sortedByDescending { it.marginBps }
        val columns = listOf(
            PdfTableColumn(groupByLabel, 30f, PdfCellAlign.LEFT),
            PdfTableColumn("Qty", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Taxable Sales (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cost (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Gross Profit (₹)", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("Margin %", 12f, PdfCellAlign.RIGHT)
        )
        val totSales = sorted.sumOf { it.taxablePaise }
        val totCost = sorted.sumOf { it.costPaise }
        val totProfit = sorted.sumOf { it.profitPaise }
        val avgMargin = if (totSales > 0L) (totProfit * 10_000L) / totSales else 0L
        return ReportPdfDocumentSpec(
            reportId = "margin_analysis",
            title = "MARGIN ANALYSIS (BY ${groupByLabel.uppercase()})",
            periodLabel = periodLabel,
            filtersApplied = "Grouped by $groupByLabel • Sorted by Margin %",
            kpiBoxes = listOf(
                ReportKpiBox("Groups", "${sorted.size}"),
                ReportKpiBox("Taxable Sales", fmtRupee(totSales)),
                ReportKpiBox("Gross Profit", fmtRupee(totProfit)),
                ReportKpiBox("Overall Margin", FinancialStatementsEngine.formatBpsPct(avgMargin))
            ),
            chart = ReportChartSpec.GroupedBarChart(
                title = "Top 5 Revenue vs Profit",
                categories = sorted.take(5).map { it.label.take(12) },
                seriesAName = "Sales",
                seriesAPaise = sorted.take(5).map { it.taxablePaise.coerceAtLeast(0L) },
                seriesBName = "Profit",
                seriesBPaise = sorted.take(5).map { it.profitPaise.coerceAtLeast(0L) }
            ),
            columns = columns,
            rows = sorted.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.label, bold = true),
                        PdfTableCell(r.qty.toString()),
                        PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.costPaise)),
                        PdfTableCell(fmtAmt(r.profitPaise), bold = true),
                        PdfTableCell(FinancialStatementsEngine.formatBpsPct(r.marginBps), bold = true)
                    ),
                    exportValues = listOf(r.label, r.qty, toRupees(r.taxablePaise), toRupees(r.costPaise), toRupees(r.profitPaise), FinancialStatementsEngine.formatBpsPct(r.marginBps))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell(sorted.sumOf { it.qty }.toString(), bold = true),
                PdfTableCell(fmtAmt(totSales), bold = true),
                PdfTableCell(fmtAmt(totCost), bold = true),
                PdfTableCell(fmtAmt(totProfit), bold = true),
                PdfTableCell(FinancialStatementsEngine.formatBpsPct(avgMargin), bold = true)
            )
        )
    }

    fun buildMonthOnMonthComparisonSpec(
        rows: List<MonthComparisonRow>,
        fyCode: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Month", 20f, PdfCellAlign.LEFT),
            PdfTableColumn("Net Sales (₹)", 20f, PdfCellAlign.RIGHT),
            PdfTableColumn("Purchases (₹)", 20f, PdfCellAlign.RIGHT),
            PdfTableColumn("Expenses (₹)", 20f, PdfCellAlign.RIGHT),
            PdfTableColumn("Est. Profit (₹)", 20f, PdfCellAlign.RIGHT)
        )
        val totSales = rows.sumOf { it.salesPaise }
        val totPur = rows.sumOf { it.purchasesPaise }
        val totExp = rows.sumOf { it.expensesPaise }
        val totProf = rows.sumOf { it.estimatedProfitPaise }
        return ReportPdfDocumentSpec(
            reportId = "month_on_month",
            title = "MONTH-ON-MONTH COMPARISON",
            periodLabel = fyCode,
            filtersApplied = "12-Month Financial Year Trend",
            kpiBoxes = listOf(
                ReportKpiBox("FY Sales", fmtRupee(totSales)),
                ReportKpiBox("FY Purchases", fmtRupee(totPur)),
                ReportKpiBox("FY Expenses", fmtRupee(totExp)),
                ReportKpiBox("Est. Profit", fmtRupee(totProf))
            ),
            chart = ReportChartSpec.GroupedBarChart(
                title = "Monthly Sales vs Purchases & Expenses",
                categories = rows.map { it.monthLabel.take(3) },
                seriesAName = "Sales",
                seriesAPaise = rows.map { it.salesPaise.coerceAtLeast(0L) },
                seriesBName = "Pur + Exp",
                seriesBPaise = rows.map { (it.purchasesPaise + it.expensesPaise).coerceAtLeast(0L) }
            ),
            columns = columns,
            rows = rows.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.monthLabel, bold = true),
                        PdfTableCell(fmtAmt(r.salesPaise)),
                        PdfTableCell(fmtAmt(r.purchasesPaise)),
                        PdfTableCell(fmtAmt(r.expensesPaise)),
                        PdfTableCell(fmtAmt(r.estimatedProfitPaise), bold = true)
                    ),
                    exportValues = listOf(r.monthLabel, toRupees(r.salesPaise), toRupees(r.purchasesPaise), toRupees(r.expensesPaise), toRupees(r.estimatedProfitPaise))
                )
            },
            footerTotalsRow = listOf(
                PdfTableCell("FY TOTAL", bold = true),
                PdfTableCell(fmtAmt(totSales), bold = true),
                PdfTableCell(fmtAmt(totPur), bold = true),
                PdfTableCell(fmtAmt(totExp), bold = true),
                PdfTableCell(fmtAmt(totProf), bold = true)
            )
        )
    }
}
