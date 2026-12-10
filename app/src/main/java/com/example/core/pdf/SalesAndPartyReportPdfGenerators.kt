package com.example.core.pdf

import android.content.Context
import com.example.core.database.CompanyEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.model.AgingBreakdown
import com.example.core.model.Money
import com.example.core.model.PartyLedgerCalculator
import com.example.core.model.SalesDocTypes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Unified Report PDF & Spreadsheet Specifications for all Sales, Purchase, Transaction,
 * Party Statement, and Receivable/Payable Aging reports.
 *
 * Strictly read-only: reads persisted `TxnEntity`, `TxnLineEntity`, `PartyEntity`, and
 * `PartyLedgerEntryEntity` integer-paise values directly — never recalculates GST or document totals.
 */
object SalesAndPartyReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    private val monthFmt = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupeesDouble(paise: Long): Double = paise / 100.0

    // -------------------------------------------------------------------------
    // 1. SALE REPORT (with Sales Trend chart & Monthly Subtotals)
    // -------------------------------------------------------------------------
    fun buildSaleReportSpec(
        transactions: List<TxnEntity>,
        periodLabel: String,
        filtersApplied: String = "All Parties • Active Sales"
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                SalesDocTypes.segmentForDocType(it.docType) == "Sales"
        }.sortedBy { it.txnDate }

        val totalSales = docs.sumOf { it.grandTotalPaise }
        val totalTaxable = docs.sumOf { it.taxableSubtotalPaise }
        val totalTax = docs.sumOf { it.totalTaxPaise }
        val totalReceived = docs.sumOf { it.paidAmountPaise }
        val totalBalance = docs.sumOf { it.balanceAmountPaise }

        val byMonth = docs.groupBy { monthFmt.format(Date(it.txnDate)) }
        val chart = if (byMonth.isNotEmpty()) {
            ReportChartSpec.TrendLineChart(
                title = "Sales Trend by Month",
                labels = byMonth.keys.toList(),
                valuesPaise = byMonth.values.map { list -> list.sumOf { it.grandTotalPaise } }
            )
        } else null

        val columns = listOf(
            PdfTableColumn("Date", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Invoice No", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Party Name", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 7f, PdfCellAlign.CENTER)
        )

        val rows = ArrayList<ReportDataRow>()
        val includeSubtotals = byMonth.size > 1
        byMonth.forEach { (monthLabel, mDocs) ->
            mDocs.forEach { doc ->
                val dStr = dateFmt.format(Date(doc.txnDate))
                val pName = doc.partyName.ifBlank { "Cash Customer" }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(dStr),
                            PdfTableCell(doc.docNumber, bold = true),
                            PdfTableCell(pName, subText = doc.partyGstin.takeIf { it.isNotBlank() } ?: ""),
                            PdfTableCell(fmtAmt(doc.taxableSubtotalPaise)),
                            PdfTableCell(fmtAmt(doc.totalTaxPaise)),
                            PdfTableCell(fmtAmt(doc.grandTotalPaise), bold = true),
                            PdfTableCell(fmtAmt(doc.balanceAmountPaise)),
                            PdfTableCell(doc.status)
                        ),
                        exportValues = listOf(
                            dStr,
                            doc.docNumber,
                            pName,
                            toRupeesDouble(doc.taxableSubtotalPaise),
                            toRupeesDouble(doc.totalTaxPaise),
                            toRupeesDouble(doc.grandTotalPaise),
                            toRupeesDouble(doc.balanceAmountPaise),
                            doc.status
                        )
                    )
                )
            }
            if (includeSubtotals) {
                val mTaxable = mDocs.sumOf { it.taxableSubtotalPaise }
                val mTax = mDocs.sumOf { it.totalTaxPaise }
                val mTotal = mDocs.sumOf { it.grandTotalPaise }
                val mBal = mDocs.sumOf { it.balanceAmountPaise }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell("Subtotal"),
                            PdfTableCell(monthLabel),
                            PdfTableCell("${mDocs.size} invoice(s)"),
                            PdfTableCell(fmtAmt(mTaxable)),
                            PdfTableCell(fmtAmt(mTax)),
                            PdfTableCell(fmtAmt(mTotal)),
                            PdfTableCell(fmtAmt(mBal)),
                            PdfTableCell("")
                        ),
                        exportValues = listOf(
                            "Subtotal", monthLabel, "${mDocs.size} invoice(s)",
                            toRupeesDouble(mTaxable), toRupeesDouble(mTax), toRupeesDouble(mTotal), toRupeesDouble(mBal), ""
                        ),
                        style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                    )
                )
            }
        }

        val footer = listOf(
            PdfTableCell("TOTAL", bold = true),
            PdfTableCell("${docs.size} Bills", bold = true),
            PdfTableCell(""),
            PdfTableCell(fmtAmt(totalTaxable), bold = true),
            PdfTableCell(fmtAmt(totalTax), bold = true),
            PdfTableCell(fmtAmt(totalSales), bold = true),
            PdfTableCell(fmtAmt(totalBalance), bold = true),
            PdfTableCell("")
        )

        return ReportPdfDocumentSpec(
            reportId = "sale_report",
            title = "Sale Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Total Sales", fmtRupee(totalSales), "${docs.size} active invoices"),
                ReportKpiBox("Total Tax (GST)", fmtRupee(totalTax), "Taxable: ${fmtRupee(totalTaxable)}"),
                ReportKpiBox("Received", fmtRupee(totalReceived), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Balance Due", fmtRupee(totalBalance), valueColor = if (totalBalance > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            chart = chart,
            columns = columns,
            rows = rows,
            footerTotalsRow = footer,
            footerExportValues = listOf("TOTAL", "${docs.size} Bills", "", toRupeesDouble(totalTaxable), toRupeesDouble(totalTax), toRupeesDouble(totalSales), toRupeesDouble(totalBalance), ""),
            emptyMessage = "No sales invoices recorded for $periodLabel.",
            fileNameBase = "Sale-Report"
        )
    }

    // -------------------------------------------------------------------------
    // 2. PURCHASE REPORT (with Purchase Trend & Monthly Subtotals)
    // -------------------------------------------------------------------------
    fun buildPurchaseReportSpec(
        transactions: List<TxnEntity>,
        periodLabel: String,
        filtersApplied: String = "All Suppliers • Active Purchases"
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                SalesDocTypes.segmentForDocType(it.docType) == "Purchases"
        }.sortedBy { it.txnDate }

        val totalPurchases = docs.sumOf { it.grandTotalPaise }
        val totalTaxable = docs.sumOf { it.taxableSubtotalPaise }
        val totalItc = docs.sumOf { it.totalTaxPaise }
        val totalPaid = docs.sumOf { it.paidAmountPaise }
        val totalPayable = docs.sumOf { it.balanceAmountPaise }

        val byMonth = docs.groupBy { monthFmt.format(Date(it.txnDate)) }
        val chart = if (byMonth.isNotEmpty()) {
            ReportChartSpec.TrendLineChart(
                title = "Purchase Trend by Month",
                labels = byMonth.keys.toList(),
                valuesPaise = byMonth.values.map { list -> list.sumOf { it.grandTotalPaise } }
            )
        } else null

        val columns = listOf(
            PdfTableColumn("Date", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Bill No", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Supplier Name", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("ITC GST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Payable (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 7f, PdfCellAlign.CENTER)
        )

        val rows = ArrayList<ReportDataRow>()
        val includeSubtotals = byMonth.size > 1
        byMonth.forEach { (monthLabel, mDocs) ->
            mDocs.forEach { doc ->
                val dStr = dateFmt.format(Date(doc.txnDate))
                val sName = doc.partyName.ifBlank { "Cash Supplier" }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(dStr),
                            PdfTableCell(doc.docNumber, bold = true),
                            PdfTableCell(sName, subText = doc.partyGstin),
                            PdfTableCell(fmtAmt(doc.taxableSubtotalPaise)),
                            PdfTableCell(fmtAmt(doc.totalTaxPaise)),
                            PdfTableCell(fmtAmt(doc.grandTotalPaise), bold = true),
                            PdfTableCell(fmtAmt(doc.balanceAmountPaise)),
                            PdfTableCell(doc.status)
                        ),
                        exportValues = listOf(
                            dStr, doc.docNumber, sName,
                            toRupeesDouble(doc.taxableSubtotalPaise), toRupeesDouble(doc.totalTaxPaise),
                            toRupeesDouble(doc.grandTotalPaise), toRupeesDouble(doc.balanceAmountPaise), doc.status
                        )
                    )
                )
            }
            if (includeSubtotals) {
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell("Subtotal"),
                            PdfTableCell(monthLabel),
                            PdfTableCell("${mDocs.size} bill(s)"),
                            PdfTableCell(fmtAmt(mDocs.sumOf { it.taxableSubtotalPaise })),
                            PdfTableCell(fmtAmt(mDocs.sumOf { it.totalTaxPaise })),
                            PdfTableCell(fmtAmt(mDocs.sumOf { it.grandTotalPaise })),
                            PdfTableCell(fmtAmt(mDocs.sumOf { it.balanceAmountPaise })),
                            PdfTableCell("")
                        ),
                        exportValues = listOf(
                            "Subtotal", monthLabel, "${mDocs.size} bill(s)",
                            toRupeesDouble(mDocs.sumOf { it.taxableSubtotalPaise }),
                            toRupeesDouble(mDocs.sumOf { it.totalTaxPaise }),
                            toRupeesDouble(mDocs.sumOf { it.grandTotalPaise }),
                            toRupeesDouble(mDocs.sumOf { it.balanceAmountPaise }), ""
                        ),
                        style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                    )
                )
            }
        }

        val footer = listOf(
            PdfTableCell("TOTAL", bold = true),
            PdfTableCell("${docs.size} Bills", bold = true),
            PdfTableCell(""),
            PdfTableCell(fmtAmt(totalTaxable), bold = true),
            PdfTableCell(fmtAmt(totalItc), bold = true),
            PdfTableCell(fmtAmt(totalPurchases), bold = true),
            PdfTableCell(fmtAmt(totalPayable), bold = true),
            PdfTableCell("")
        )

        return ReportPdfDocumentSpec(
            reportId = "purchase_report",
            title = "Purchase Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Total Purchases", fmtRupee(totalPurchases), "${docs.size} bills"),
                ReportKpiBox("Input GST (ITC)", fmtRupee(totalItc), "Taxable: ${fmtRupee(totalTaxable)}"),
                ReportKpiBox("Amount Paid", fmtRupee(totalPaid), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Balance Payable", fmtRupee(totalPayable), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            chart = chart,
            columns = columns,
            rows = rows,
            footerTotalsRow = footer,
            footerExportValues = listOf("TOTAL", "${docs.size} Bills", "", toRupeesDouble(totalTaxable), toRupeesDouble(totalItc), toRupeesDouble(totalPurchases), toRupeesDouble(totalPayable), ""),
            emptyMessage = "No purchase bills recorded for $periodLabel.",
            fileNameBase = "Purchase-Report"
        )
    }

    // -------------------------------------------------------------------------
    // 3. DAY BOOK (Chronological daily register with daily subtotals)
    // -------------------------------------------------------------------------
    fun buildDayBookSpec(
        transactions: List<TxnEntity>,
        periodLabel: String,
        filtersApplied: String = "All Vouchers"
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter { !it.isDeleted }.sortedBy { it.txnDate }
        val totalInflow = docs.filter { SalesDocTypes.segmentForDocType(it.docType) == "Sales" }.sumOf { it.grandTotalPaise }
        val totalOutflow = docs.filter { SalesDocTypes.segmentForDocType(it.docType) == "Purchases" }.sumOf { it.grandTotalPaise }
        val totalReceived = docs.sumOf { it.paidAmountPaise }

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher No", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Type", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Party Name", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Amount (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Paid/Recd (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 10f, PdfCellAlign.CENTER)
        )

        val byDay = docs.groupBy { dateFmt.format(Date(it.txnDate)) }
        val rows = ArrayList<ReportDataRow>()
        val includeDaySub = byDay.size > 1
        byDay.forEach { (dayLabel, dayDocs) ->
            dayDocs.forEach { d ->
                val typeLbl = SalesDocTypes.displayLabel(d.docType)
                val pName = d.partyName.ifBlank { "Cash" }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(dayLabel),
                            PdfTableCell(d.docNumber, bold = true),
                            PdfTableCell(typeLbl),
                            PdfTableCell(pName),
                            PdfTableCell(fmtAmt(d.grandTotalPaise), bold = true),
                            PdfTableCell(fmtAmt(d.paidAmountPaise)),
                            PdfTableCell(d.status)
                        ),
                        exportValues = listOf(dayLabel, d.docNumber, typeLbl, pName, toRupeesDouble(d.grandTotalPaise), toRupeesDouble(d.paidAmountPaise), d.status)
                    )
                )
            }
            if (includeDaySub) {
                val dayTot = dayDocs.sumOf { it.grandTotalPaise }
                val dayPaid = dayDocs.sumOf { it.paidAmountPaise }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell("Day Subtotal"),
                            PdfTableCell(dayLabel),
                            PdfTableCell("${dayDocs.size} vouchers"),
                            PdfTableCell(""),
                            PdfTableCell(fmtAmt(dayTot)),
                            PdfTableCell(fmtAmt(dayPaid)),
                            PdfTableCell("")
                        ),
                        exportValues = listOf("Day Subtotal", dayLabel, "${dayDocs.size} vouchers", "", toRupeesDouble(dayTot), toRupeesDouble(dayPaid), ""),
                        style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                    )
                )
            }
        }

        val grandTotal = docs.sumOf { it.grandTotalPaise }
        val footer = listOf(
            PdfTableCell("TOTAL", bold = true),
            PdfTableCell("${docs.size} Vouchers", bold = true),
            PdfTableCell(""),
            PdfTableCell(""),
            PdfTableCell(fmtAmt(grandTotal), bold = true),
            PdfTableCell(fmtAmt(totalReceived), bold = true),
            PdfTableCell("")
        )

        return ReportPdfDocumentSpec(
            reportId = "daybook",
            title = "Day Book Register",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Total Vouchers", "${docs.size}", "Chronological log"),
                ReportKpiBox("Sales Value", fmtRupee(totalInflow), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Purchase Value", fmtRupee(totalOutflow)),
                ReportKpiBox("Total Settled", fmtRupee(totalReceived))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = footer,
            footerExportValues = listOf("TOTAL", "${docs.size} Vouchers", "", "", toRupeesDouble(grandTotal), toRupeesDouble(totalReceived), ""),
            emptyMessage = "No vouchers recorded in Day Book for $periodLabel.",
            fileNameBase = "Day-Book"
        )
    }

    // -------------------------------------------------------------------------
    // 4. ALL TRANSACTIONS (> 8 columns => Automatic Landscape A4!)
    // -------------------------------------------------------------------------
    fun buildAllTransactionsSpec(
        transactions: List<TxnEntity>,
        periodLabel: String,
        filtersApplied: String = "All Document Types"
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter { !it.isDeleted }.sortedBy { it.txnDate }
        val columns = listOf(
            PdfTableColumn("Date", 8f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher No", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Type", 10f, PdfCellAlign.LEFT),
            PdfTableColumn("Party Name", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("GSTIN", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST+SGST", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 5f, PdfCellAlign.CENTER)
        )

        val rows = docs.map { d ->
            val dStr = dateFmt.format(Date(d.txnDate))
            val typeLbl = SalesDocTypes.displayLabel(d.docType)
            val cgstSgst = d.cgstTotalPaise + d.sgstTotalPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(d.docNumber, bold = true),
                    PdfTableCell(typeLbl),
                    PdfTableCell(d.partyName.ifBlank { "Cash" }),
                    PdfTableCell(d.partyGstin.ifBlank { "URD" }),
                    PdfTableCell(fmtAmt(d.taxableSubtotalPaise)),
                    PdfTableCell(fmtAmt(cgstSgst)),
                    PdfTableCell(fmtAmt(d.igstTotalPaise)),
                    PdfTableCell(fmtAmt(d.grandTotalPaise), bold = true),
                    PdfTableCell(fmtAmt(d.balanceAmountPaise)),
                    PdfTableCell(d.status)
                ),
                exportValues = listOf(
                    dStr, d.docNumber, typeLbl, d.partyName.ifBlank { "Cash" }, d.partyGstin.ifBlank { "URD" },
                    toRupeesDouble(d.taxableSubtotalPaise), toRupeesDouble(cgstSgst),
                    toRupeesDouble(d.igstTotalPaise), toRupeesDouble(d.grandTotalPaise),
                    toRupeesDouble(d.balanceAmountPaise), d.status
                )
            )
        }

        val totTaxable = docs.sumOf { it.taxableSubtotalPaise }
        val totCs = docs.sumOf { it.cgstTotalPaise + it.sgstTotalPaise }
        val totIgst = docs.sumOf { it.igstTotalPaise }
        val totGrand = docs.sumOf { it.grandTotalPaise }
        val totBal = docs.sumOf { it.balanceAmountPaise }

        return ReportPdfDocumentSpec(
            reportId = "all_transactions",
            title = "All Transactions Register",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Transactions", "${docs.size}"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("Total GST", fmtRupee(totCs + totIgst)),
                ReportKpiBox("Gross Value", fmtRupee(totGrand))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${docs.size}", bold = true),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable), bold = true),
                PdfTableCell(fmtAmt(totCs), bold = true),
                PdfTableCell(fmtAmt(totIgst), bold = true),
                PdfTableCell(fmtAmt(totGrand), bold = true),
                PdfTableCell(fmtAmt(totBal), bold = true),
                PdfTableCell("")
            ),
            footerExportValues = listOf("TOTAL", docs.size, "", "", "", toRupeesDouble(totTaxable), toRupeesDouble(totCs), toRupeesDouble(totIgst), toRupeesDouble(totGrand), toRupeesDouble(totBal), ""),
            emptyMessage = "No transactions found for $periodLabel.",
            fileNameBase = "All-Transactions"
        )
    }

    // -------------------------------------------------------------------------
    // 5. PARTY-WISE SALES / PURCHASE
    // -------------------------------------------------------------------------
    fun buildPartyWiseSalesPurchaseSpec(
        transactions: List<TxnEntity>,
        isPurchase: Boolean,
        periodLabel: String,
        filtersApplied: String = "Grouped by Party"
    ): ReportPdfDocumentSpec {
        val seg = if (isPurchase) "Purchases" else "Sales"
        val docs = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                SalesDocTypes.segmentForDocType(it.docType) == seg
        }
        val grouped = docs.groupBy { it.partyName.ifBlank { if (isPurchase) "Cash Supplier" else "Cash Customer" } }
            .entries.sortedByDescending { entry -> entry.value.sumOf { it.grandTotalPaise } }

        val columns = listOf(
            PdfTableColumn("Party Name", 28f, PdfCellAlign.LEFT),
            PdfTableColumn("GSTIN", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Bills", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Taxable (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance (₹)", 11f, PdfCellAlign.RIGHT)
        )

        val rows = grouped.map { (pName, list) ->
            val gstin = list.firstOrNull { it.partyGstin.isNotBlank() }?.partyGstin ?: "URD"
            val taxable = list.sumOf { it.taxableSubtotalPaise }
            val tax = list.sumOf { it.totalTaxPaise }
            val total = list.sumOf { it.grandTotalPaise }
            val bal = list.sumOf { it.balanceAmountPaise }
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(pName, bold = true),
                    PdfTableCell(gstin),
                    PdfTableCell("${list.size}"),
                    PdfTableCell(fmtAmt(taxable)),
                    PdfTableCell(fmtAmt(tax)),
                    PdfTableCell(fmtAmt(total), bold = true),
                    PdfTableCell(fmtAmt(bal))
                ),
                exportValues = listOf(pName, gstin, list.size, toRupeesDouble(taxable), toRupeesDouble(tax), toRupeesDouble(total), toRupeesDouble(bal))
            )
        }

        val totTaxable = docs.sumOf { it.taxableSubtotalPaise }
        val totTax = docs.sumOf { it.totalTaxPaise }
        val totGrand = docs.sumOf { it.grandTotalPaise }
        val totBal = docs.sumOf { it.balanceAmountPaise }

        return ReportPdfDocumentSpec(
            reportId = if (isPurchase) "party_wise_purchase" else "party_wise_sales",
            title = if (isPurchase) "Party-wise Purchase Report" else "Party-wise Sales Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Active Parties", "${grouped.size}"),
                ReportKpiBox("Total Bills", "${docs.size}"),
                ReportKpiBox(if (isPurchase) "Total Purchases" else "Total Sales", fmtRupee(totGrand)),
                ReportKpiBox("Outstanding", fmtRupee(totBal), valueColor = if (totBal > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            chart = if (grouped.isNotEmpty()) {
                ReportChartSpec.HorizontalSplitChart(
                    title = if (isPurchase) "Top Suppliers Share" else "Top Customers Share",
                    slices = grouped.take(6).map { it.key to it.value.sumOf { d -> d.grandTotalPaise } }
                )
            } else null,
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${grouped.size} Parties", bold = true),
                PdfTableCell("${docs.size}", bold = true),
                PdfTableCell(fmtAmt(totTaxable), bold = true),
                PdfTableCell(fmtAmt(totTax), bold = true),
                PdfTableCell(fmtAmt(totGrand), bold = true),
                PdfTableCell(fmtAmt(totBal), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${grouped.size} Parties", docs.size, toRupeesDouble(totTaxable), toRupeesDouble(totTax), toRupeesDouble(totGrand), toRupeesDouble(totBal)),
            emptyMessage = "No party-wise ${seg.lowercase()} records for $periodLabel.",
            fileNameBase = if (isPurchase) "Party-Wise-Purchase" else "Party-Wise-Sales"
        )
    }

    // -------------------------------------------------------------------------
    // 6. ITEM-WISE SALES / PURCHASE
    // -------------------------------------------------------------------------
    fun buildItemWiseSalesPurchaseSpec(
        transactions: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        isPurchase: Boolean,
        periodLabel: String,
        filtersApplied: String = "Grouped by Item"
    ): ReportPdfDocumentSpec {
        val seg = if (isPurchase) "Purchases" else "Sales"
        val validTxnIds = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                SalesDocTypes.segmentForDocType(it.docType) == seg
        }.map { it.id }.toSet()

        val lines = txnLines.filter { !it.isDeleted && it.txnId in validTxnIds }
        val grouped = lines.groupBy { it.itemName.ifBlank { "Unnamed Item" } }
            .entries.sortedByDescending { e -> e.value.sumOf { it.lineTotalPaise } }

        val columns = listOf(
            PdfTableColumn("Item Name", 28f, PdfCellAlign.LEFT),
            PdfTableColumn("HSN / SAC", 11f, PdfCellAlign.CENTER),
            PdfTableColumn("Qty Sold", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Avg Rate (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Taxable (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 14f, PdfCellAlign.RIGHT)
        )

        val rows = grouped.map { (name, list) ->
            val hsn = list.firstOrNull { it.hsnSacCode.isNotBlank() }?.hsnSacCode ?: "-"
            val unit = list.firstOrNull()?.unit ?: "PCS"
            val qty = list.sumOf { it.qty }
            val taxable = list.sumOf { it.taxablePaise }
            val tax = list.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise }
            val total = list.sumOf { it.lineTotalPaise }
            val avgRate = if (qty > 0L) taxable / qty else 0L
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(name, bold = true),
                    PdfTableCell(hsn),
                    PdfTableCell("$qty $unit"),
                    PdfTableCell(fmtAmt(avgRate)),
                    PdfTableCell(fmtAmt(taxable)),
                    PdfTableCell(fmtAmt(tax)),
                    PdfTableCell(fmtAmt(total), bold = true)
                ),
                exportValues = listOf(name, hsn, qty, toRupeesDouble(avgRate), toRupeesDouble(taxable), toRupeesDouble(tax), toRupeesDouble(total))
            )
        }

        val totQty = lines.sumOf { it.qty }
        val totTaxable = lines.sumOf { it.taxablePaise }
        val totTax = lines.sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise }
        val totGrand = lines.sumOf { it.lineTotalPaise }

        return ReportPdfDocumentSpec(
            reportId = if (isPurchase) "item_wise_purchase" else "item_wise_sales",
            title = if (isPurchase) "Item-wise Purchase Report" else "Item-wise Sales Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Unique Items", "${grouped.size}"),
                ReportKpiBox("Total Qty", "$totQty"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("Total Value", fmtRupee(totGrand))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell(""),
                PdfTableCell("$totQty", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable), bold = true),
                PdfTableCell(fmtAmt(totTax), bold = true),
                PdfTableCell(fmtAmt(totGrand), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "", totQty, "", toRupeesDouble(totTaxable), toRupeesDouble(totTax), toRupeesDouble(totGrand)),
            emptyMessage = "No item-wise ${seg.lowercase()} lines recorded for $periodLabel.",
            fileNameBase = if (isPurchase) "Item-Wise-Purchase" else "Item-Wise-Sales"
        )
    }

    // -------------------------------------------------------------------------
    // 7. BILL-WISE PROFIT
    // -------------------------------------------------------------------------
    fun buildBillWiseProfitSpec(
        transactions: List<TxnEntity>,
        periodLabel: String,
        filtersApplied: String = "Active Sales Invoices"
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                SalesDocTypes.segmentForDocType(it.docType) == "Sales"
        }.sortedBy { it.txnDate }

        val totalRevenue = docs.sumOf { it.taxableSubtotalPaise }
        val totalCost = docs.sumOf { it.totalCostPaise }
        val totalProfit = docs.sumOf { it.grossProfitPaise }
        val marginPct = if (totalRevenue > 0L) (totalProfit * 100.0 / totalRevenue) else 0.0

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Invoice No", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Party Name", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Net Revenue (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("COGS Cost (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Gross Profit (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Margin %", 9f, PdfCellAlign.RIGHT)
        )

        val rows = docs.map { d ->
            val dStr = dateFmt.format(Date(d.txnDate))
            val pName = d.partyName.ifBlank { "Cash Customer" }
            val mPct = if (d.taxableSubtotalPaise > 0L) (d.grossProfitPaise * 100.0 / d.taxableSubtotalPaise) else 0.0
            val pColor = if (d.grossProfitPaise >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(d.docNumber, bold = true),
                    PdfTableCell(pName),
                    PdfTableCell(fmtAmt(d.taxableSubtotalPaise)),
                    PdfTableCell(fmtAmt(d.totalCostPaise)),
                    PdfTableCell(fmtAmt(d.grossProfitPaise), bold = true, textColor = pColor),
                    PdfTableCell("%.1f%%".format(Locale.US, mPct))
                ),
                exportValues = listOf(
                    dStr, d.docNumber, pName,
                    toRupeesDouble(d.taxableSubtotalPaise), toRupeesDouble(d.totalCostPaise),
                    toRupeesDouble(d.grossProfitPaise), mPct
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "bill_wise_profit",
            title = "Bill-wise Profit Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Net Revenue", fmtRupee(totalRevenue), "${docs.size} bills"),
                ReportKpiBox("COGS Cost", fmtRupee(totalCost)),
                ReportKpiBox("Gross Profit", fmtRupee(totalProfit), valueColor = if (totalProfit >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Avg Margin", "%.1f%%".format(Locale.US, marginPct))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${docs.size} Bills", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(totalRevenue), bold = true),
                PdfTableCell(fmtAmt(totalCost), bold = true),
                PdfTableCell(fmtAmt(totalProfit), bold = true, textColor = if (totalProfit >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED),
                PdfTableCell("%.1f%%".format(Locale.US, marginPct), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${docs.size} Bills", "", toRupeesDouble(totalRevenue), toRupeesDouble(totalCost), toRupeesDouble(totalProfit), marginPct),
            emptyMessage = "No sales bills available for profit calculation in $periodLabel.",
            fileNameBase = "Bill-Wise-Profit"
        )
    }

    // -------------------------------------------------------------------------
    // 8. DISCOUNT REPORT
    // -------------------------------------------------------------------------
    fun buildDiscountReportSpec(
        transactions: List<TxnEntity>,
        periodLabel: String,
        filtersApplied: String = "All Discounted Bills"
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                (it.lineDiscountTotalPaise > 0L || it.invoiceDiscountPaise > 0L)
        }.sortedBy { it.txnDate }

        val totLineDisc = docs.sumOf { it.lineDiscountTotalPaise }
        val totInvDisc = docs.sumOf { it.invoiceDiscountPaise }
        val totDisc = totLineDisc + totInvDisc
        val totGross = docs.sumOf { it.grossSubtotalPaise }

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher No", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Party Name", 23f, PdfCellAlign.LEFT),
            PdfTableColumn("Gross (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Line Disc (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Bill Disc (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Disc (₹)", 13f, PdfCellAlign.RIGHT)
        )

        val rows = docs.map { d ->
            val dStr = dateFmt.format(Date(d.txnDate))
            val combined = d.lineDiscountTotalPaise + d.invoiceDiscountPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(d.docNumber, bold = true),
                    PdfTableCell(d.partyName.ifBlank { "Cash Customer" }),
                    PdfTableCell(fmtAmt(d.grossSubtotalPaise)),
                    PdfTableCell(fmtAmt(d.lineDiscountTotalPaise)),
                    PdfTableCell(fmtAmt(d.invoiceDiscountPaise)),
                    PdfTableCell(fmtAmt(combined), bold = true)
                ),
                exportValues = listOf(dStr, d.docNumber, d.partyName.ifBlank { "Cash Customer" }, toRupeesDouble(d.grossSubtotalPaise), toRupeesDouble(d.lineDiscountTotalPaise), toRupeesDouble(d.invoiceDiscountPaise), toRupeesDouble(combined))
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "discount_report",
            title = "Discount Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Discounted Bills", "${docs.size}"),
                ReportKpiBox("Line Discounts", fmtRupee(totLineDisc)),
                ReportKpiBox("Invoice Discounts", fmtRupee(totInvDisc)),
                ReportKpiBox("Total Discount", fmtRupee(totDisc))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${docs.size} Bills", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(totGross), bold = true),
                PdfTableCell(fmtAmt(totLineDisc), bold = true),
                PdfTableCell(fmtAmt(totInvDisc), bold = true),
                PdfTableCell(fmtAmt(totDisc), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${docs.size} Bills", "", toRupeesDouble(totGross), toRupeesDouble(totLineDisc), toRupeesDouble(totInvDisc), toRupeesDouble(totDisc)),
            emptyMessage = "No discounts granted during $periodLabel.",
            fileNameBase = "Discount-Report"
        )
    }

    // -------------------------------------------------------------------------
    // 9. PARTY STATEMENT (Opening Balance, Running Balance, Closing Balance)
    // -------------------------------------------------------------------------
    fun buildPartyStatementSpec(
        party: PartyEntity,
        entries: List<PartyLedgerEntryEntity>,
        aging: AgingBreakdown,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val computed = PartyLedgerCalculator.computeRunningBalances(entries)
        val openingEntry = computed.firstOrNull { it.voucherType.equals("OPENING_BALANCE", ignoreCase = true) }
        val openingSignedPaise = when {
            openingEntry != null -> openingEntry.debitPaise - openingEntry.creditPaise
            party.openingBalancePaise > 0L -> if (party.isToCollect) party.openingBalancePaise else -party.openingBalancePaise
            else -> 0L
        }
        val totalDebit = computed.sumOf { it.debitPaise }
        val totalCredit = computed.sumOf { it.creditPaise }
        val closingSignedPaise = computed.lastOrNull()?.runningBalancePaise ?: party.currentBalancePaise
        val closingLabel = "${fmtRupee(abs(closingSignedPaise))} ${if (closingSignedPaise >= 0L) "Dr" else "Cr"}"
        val openingLabel = "${fmtRupee(abs(openingSignedPaise))} ${if (openingSignedPaise >= 0L) "Dr" else "Cr"}"

        val columns = listOf(
            PdfTableColumn("Date", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher No", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("Particulars / Type", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Debit (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("Credit (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("Running Balance", 18f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        if (openingEntry == null && openingSignedPaise != 0L) {
            rows.add(
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell("-"),
                        PdfTableCell("OPENING"),
                        PdfTableCell("Opening Balance B/F", bold = true),
                        PdfTableCell(if (openingSignedPaise > 0L) fmtAmt(openingSignedPaise) else "-"),
                        PdfTableCell(if (openingSignedPaise < 0L) fmtAmt(abs(openingSignedPaise)) else "-"),
                        PdfTableCell(openingLabel, bold = true)
                    ),
                    exportValues = listOf("-", "OPENING", "Opening Balance B/F", if (openingSignedPaise > 0L) toRupeesDouble(openingSignedPaise) else 0.0, if (openingSignedPaise < 0L) toRupeesDouble(abs(openingSignedPaise)) else 0.0, openingLabel),
                    style = PdfTableRowStyle(kind = PdfTableRowKind.GROUP_HEADER, forceBold = true)
                )
            )
        }

        computed.forEach { e ->
            val dStr = dateFmt.format(Date(e.entryDate))
            val drStr = if (e.debitPaise > 0L) fmtAmt(e.debitPaise) else "-"
            val crStr = if (e.creditPaise > 0L) fmtAmt(e.creditPaise) else "-"
            val suffix = if (e.runningBalancePaise >= 0L) "Dr" else "Cr"
            val runStr = "${fmtAmt(abs(e.runningBalancePaise))} $suffix"
            rows.add(
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dStr),
                        PdfTableCell(e.voucherNumber.ifBlank { "-" }, bold = true),
                        PdfTableCell(e.voucherType.replace('_', ' '), subText = e.notes),
                        PdfTableCell(drStr),
                        PdfTableCell(crStr),
                        PdfTableCell(runStr, bold = true)
                    ),
                    exportValues = listOf(dStr, e.voucherNumber.ifBlank { "-" }, e.voucherType, toRupeesDouble(e.debitPaise), toRupeesDouble(e.creditPaise), runStr)
                )
            )
        }

        val partyFilterInfo = "${party.name} (${party.partyType}) • GSTIN: ${party.gstin.ifBlank { "URD" }} • Ph: ${party.phone.ifBlank { "-" }}"
        return ReportPdfDocumentSpec(
            reportId = "party_statement",
            title = "Party Statement",
            periodLabel = periodLabel,
            filtersApplied = partyFilterInfo,
            kpiBoxes = listOf(
                ReportKpiBox("Opening Balance", openingLabel),
                ReportKpiBox("Total Debits (+)", fmtRupee(totalDebit)),
                ReportKpiBox("Total Credits (-)", fmtRupee(totalCredit)),
                ReportKpiBox(
                    "Closing Balance",
                    closingLabel,
                    subtitle = if (closingSignedPaise > 0L) "To Collect" else if (closingSignedPaise < 0L) "To Pay" else "Settled",
                    valueColor = if (closingSignedPaise >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED
                )
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("CLOSING", bold = true),
                PdfTableCell("${computed.size} entries", bold = true),
                PdfTableCell("Aging 90+d: ${aging.bucket90Plus.formatIndian(decimals = 0)}", bold = true),
                PdfTableCell(fmtAmt(totalDebit), bold = true),
                PdfTableCell(fmtAmt(totalCredit), bold = true),
                PdfTableCell(closingLabel, bold = true)
            ),
            footerExportValues = listOf("CLOSING", "${computed.size} entries", "", toRupeesDouble(totalDebit), toRupeesDouble(totalCredit), closingLabel),
            emptyMessage = "No ledger movements found for ${party.name} in $periodLabel.",
            fileNameBase = "Party-Statement_${party.name.take(24)}"
        )
    }

    // -------------------------------------------------------------------------
    // 10 & 11. RECEIVABLE AGING & PAYABLE AGING (with Aging Bucket Chart)
    // -------------------------------------------------------------------------
    fun buildAgingReportSpec(
        parties: List<PartyEntity>,
        ledgerEntries: List<PartyLedgerEntryEntity>,
        isPayable: Boolean,
        periodLabel: String,
        asOfEpochMs: Long = System.currentTimeMillis()
    ): ReportPdfDocumentSpec {
        val activeParties = parties.filter {
            !it.isDeleted && if (isPayable) it.currentBalancePaise < 0L else it.currentBalancePaise > 0L
        }.sortedByDescending { abs(it.currentBalancePaise) }

        val entriesByParty = ledgerEntries.filter { !it.isDeleted }.groupBy { it.partyId }
        val columns = listOf(
            PdfTableColumn("Party Name", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("0–30 Days (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("31–60 Days (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("61–90 Days (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("90+ Days (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Due (₹)", 17f, PdfCellAlign.RIGHT)
        )

        var sum0 = 0L
        var sum31 = 0L
        var sum61 = 0L
        var sum90 = 0L
        var sumTotal = 0L

        val rows = activeParties.map { party ->
            val pEntries = entriesByParty[party.id].orEmpty()
            val aging = if (pEntries.isNotEmpty()) {
                PartyLedgerCalculator.computeAgingBuckets(pEntries, asOfEpochMs)
            } else {
                AgingBreakdown(bucket0To30 = Money(abs(party.currentBalancePaise)))
            }
            val b0 = aging.bucket0To30.paise
            val b31 = aging.bucket31To60.paise
            val b61 = aging.bucket61To90.paise
            val b90 = aging.bucket90Plus.paise
            val tot = aging.total.paise.takeIf { it > 0L } ?: abs(party.currentBalancePaise)
            sum0 += b0; sum31 += b31; sum61 += b61; sum90 += b90; sumTotal += tot

            ReportDataRow(
                cells = listOf(
                    PdfTableCell(party.name, subText = party.phone, bold = true),
                    PdfTableCell(fmtAmt(b0)),
                    PdfTableCell(fmtAmt(b31)),
                    PdfTableCell(fmtAmt(b61)),
                    PdfTableCell(fmtAmt(b90), textColor = if (b90 > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else null),
                    PdfTableCell(fmtAmt(tot), bold = true)
                ),
                exportValues = listOf(party.name, toRupeesDouble(b0), toRupeesDouble(b31), toRupeesDouble(b61), toRupeesDouble(b90), toRupeesDouble(tot))
            )
        }

        val title = if (isPayable) "Payable Aging Report" else "Receivable Aging Report"
        return ReportPdfDocumentSpec(
            reportId = if (isPayable) "payable_aging" else "receivable_aging",
            title = title,
            periodLabel = periodLabel,
            filtersApplied = if (isPayable) "Suppliers with Credit Balance" else "Customers with Debit Balance",
            kpiBoxes = listOf(
                ReportKpiBox("0–30 Days", fmtRupee(sum0), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("31–60 Days", fmtRupee(sum31)),
                ReportKpiBox("61–90 Days", fmtRupee(sum61), valueColor = VanijyaPdfConstants.COLOR_AMBER_PARTIAL),
                ReportKpiBox("90+ Days Overdue", fmtRupee(sum90), "Total: ${fmtRupee(sumTotal)}", valueColor = VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            chart = ReportChartSpec.AgingBucketChart(
                title = "$title — Bucket Breakdown",
                buckets = listOf(
                    "0–30 Days" to sum0,
                    "31–60 Days" to sum31,
                    "61–90 Days" to sum61,
                    "90+ Days" to sum90
                )
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL (${activeParties.size} Parties)", bold = true),
                PdfTableCell(fmtAmt(sum0), bold = true),
                PdfTableCell(fmtAmt(sum31), bold = true),
                PdfTableCell(fmtAmt(sum61), bold = true),
                PdfTableCell(fmtAmt(sum90), bold = true, textColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                PdfTableCell(fmtAmt(sumTotal), bold = true)
            ),
            footerExportValues = listOf("TOTAL", toRupeesDouble(sum0), toRupeesDouble(sum31), toRupeesDouble(sum61), toRupeesDouble(sum90), toRupeesDouble(sumTotal)),
            emptyMessage = "No ${if (isPayable) "payables" else "receivables"} outstanding.",
            fileNameBase = if (isPayable) "Payable-Aging" else "Receivable-Aging"
        )
    }

    // Convenience PDF renderers
    fun generateReportPdf(
        context: Context,
        company: CompanyEntity?,
        spec: ReportPdfDocumentSpec,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        outputFileOverride: File? = null
    ): GeneratedPdfResult = VanijyaReportPdfEngine.renderReportPdf(
        context = context,
        company = company,
        spec = spec,
        printSettings = printSettings,
        outputFileOverride = outputFileOverride
    )
}
