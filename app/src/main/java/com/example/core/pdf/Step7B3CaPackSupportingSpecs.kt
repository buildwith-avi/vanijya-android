package com.example.core.pdf

import android.content.Context
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.ItemEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.TxnEntity
import com.example.core.model.CaPackBuildOptions
import com.example.core.model.CaPackManifestEntry
import com.example.core.model.Money
import com.example.core.model.StockCostingMethod
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Supporting CA Pack report spec builders (Sections 02, 04, 05, 06, 07) and
 * O(1)-memory streaming register exporter for large datasets (50,000+ documents).
 */
internal object Step7B3CaPackSupportingSpecs {

    const val LARGE_TABLE_STREAM_THRESHOLD = 1500
    const val LARGE_PDF_PREVIEW_LIMIT = 200

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupees(paise: Long): Double = paise / 100.0

    fun writeStreamingTxnRegister(
        context: Context,
        company: CompanyEntity?,
        printSettings: PdfPrintSettings,
        scratchDir: File,
        zip: VanijyaStreamingZipWriter,
        manifest: MutableList<CaPackManifestEntry>,
        folder: String,
        baseName: String,
        title: String,
        periodLabel: String,
        docs: List<TxnEntity>,
        options: CaPackBuildOptions,
        isCancelled: () -> Boolean
    ) {
        val headers = listOf("Date", "Doc No", "Type", "Party", "GSTIN", "Taxable (₹)", "GST (₹)", "Total (₹)", "Status")
        var totalTaxable = 0L
        var totalTax = 0L
        var totalGrand = 0L
        docs.forEach { d ->
            totalTaxable += d.taxableSubtotalPaise
            totalTax += (d.cgstTotalPaise + d.sgstTotalPaise + d.igstTotalPaise + d.cessTotalPaise)
            totalGrand += d.grandTotalPaise
        }

        if (options.includePdf) {
            val previewDocs = if (docs.size > LARGE_TABLE_STREAM_THRESHOLD) docs.take(LARGE_PDF_PREVIEW_LIMIT) else docs
            val pdfCols = listOf(
                PdfTableColumn("Date", 10f, PdfCellAlign.LEFT),
                PdfTableColumn("Doc No", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Type", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Party", 20f, PdfCellAlign.LEFT),
                PdfTableColumn("GSTIN", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Taxable (₹)", 11f, PdfCellAlign.RIGHT),
                PdfTableColumn("GST (₹)", 10f, PdfCellAlign.RIGHT),
                PdfTableColumn("Total (₹)", 12f, PdfCellAlign.RIGHT)
            )
            val rows = previewDocs.map { d ->
                val taxP = d.cgstTotalPaise + d.sgstTotalPaise + d.igstTotalPaise + d.cessTotalPaise
                val dt = dateFmt.format(Date(d.txnDate))
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dt),
                        PdfTableCell(d.docNumber, bold = true),
                        PdfTableCell(d.docType),
                        PdfTableCell(d.partyName.ifBlank { "Cash / Walk-in" }),
                        PdfTableCell(d.partyGstin.ifBlank { "URD" }),
                        PdfTableCell(fmtAmt(d.taxableSubtotalPaise)),
                        PdfTableCell(fmtAmt(taxP)),
                        PdfTableCell(fmtAmt(d.grandTotalPaise), bold = true)
                    )
                )
            }
            val note = if (docs.size > LARGE_TABLE_STREAM_THRESHOLD) {
                "Showing first $LARGE_PDF_PREVIEW_LIMIT of ${docs.size} documents in PDF preview; all ${docs.size} rows are streamed in $baseName.xlsx and $baseName.csv in this folder."
            } else {
                ""
            }
            val spec = ReportPdfDocumentSpec(
                reportId = baseName.lowercase(Locale.ENGLISH),
                title = title,
                periodLabel = periodLabel,
                filtersApplied = "${docs.size} document(s)",
                kpiBoxes = listOf(
                    ReportKpiBox("Documents", "${docs.size}"),
                    ReportKpiBox("Taxable", fmtRupee(totalTaxable)),
                    ReportKpiBox("Total GST", fmtRupee(totalTax)),
                    ReportKpiBox("Grand Total", fmtRupee(totalGrand))
                ),
                columns = pdfCols,
                rows = rows,
                footerTotalsRow = listOf(
                    PdfTableCell("TOTAL", bold = true), PdfTableCell("${docs.size} docs", bold = true),
                    PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                    PdfTableCell(fmtAmt(totalTaxable), bold = true),
                    PdfTableCell(fmtAmt(totalTax), bold = true),
                    PdfTableCell(fmtAmt(totalGrand), bold = true)
                ),
                forceLandscape = true,
                fileNameBase = baseName,
                notesFooter = note
            )
            val tmpPdf = File(scratchDir, "$baseName.pdf")
            try {
                val res = VanijyaReportPdfEngine.renderReportPdf(context, company, spec, printSettings, tmpPdf)
                val zipPath = "$folder/$baseName.pdf"
                zip.addFileEntry(zipPath, res.file, isCancelled)
                manifest += CaPackManifestEntry(zipPath, folder, "$title (PDF)", "PDF", res.pageCount, res.file.length())
            } finally {
                tmpPdf.delete()
            }
        }

        if (options.includeExcel) {
            val tmpXlsx = File(scratchDir, "$baseName.xlsx")
            try {
                StreamingTabularFileWriter.writeXlsxStreaming(
                    outFile = tmpXlsx,
                    sheetTitle = baseName,
                    headers = headers,
                    rowCount = docs.size,
                    rowProvider = { idx ->
                        val d = docs[idx]
                        val taxP = d.cgstTotalPaise + d.sgstTotalPaise + d.igstTotalPaise + d.cessTotalPaise
                        listOf(
                            dateFmt.format(Date(d.txnDate)),
                            d.docNumber,
                            d.docType,
                            d.partyName.ifBlank { "Cash / Walk-in" },
                            d.partyGstin.ifBlank { "URD" },
                            toRupees(d.taxableSubtotalPaise),
                            toRupees(taxP),
                            toRupees(d.grandTotalPaise),
                            d.status
                        )
                    },
                    isCancelled = isCancelled
                )
                val zipPath = "$folder/$baseName.xlsx"
                zip.addFileEntry(zipPath, tmpXlsx, isCancelled)
                manifest += CaPackManifestEntry(zipPath, folder, "$title (Excel — ${docs.size} rows)", "XLSX", 0, tmpXlsx.length())
            } finally {
                tmpXlsx.delete()
            }
        }

        if (options.includeCsv) {
            val tmpCsv = File(scratchDir, "$baseName.csv")
            try {
                StreamingTabularFileWriter.writeCsvStreaming(
                    outFile = tmpCsv,
                    headers = headers,
                    rowCount = docs.size,
                    rowProvider = { idx ->
                        val d = docs[idx]
                        val taxP = d.cgstTotalPaise + d.sgstTotalPaise + d.igstTotalPaise + d.cessTotalPaise
                        listOf(
                            dateFmt.format(Date(d.txnDate)),
                            d.docNumber,
                            d.docType,
                            d.partyName.ifBlank { "Cash / Walk-in" },
                            d.partyGstin.ifBlank { "URD" },
                            String.format(Locale.US, "%.2f", toRupees(d.taxableSubtotalPaise)),
                            String.format(Locale.US, "%.2f", toRupees(taxP)),
                            String.format(Locale.US, "%.2f", toRupees(d.grandTotalPaise)),
                            d.status
                        )
                    },
                    isCancelled = isCancelled
                )
                val zipPath = "$folder/$baseName.csv"
                zip.addFileEntry(zipPath, tmpCsv, isCancelled)
                manifest += CaPackManifestEntry(zipPath, folder, "$title (CSV — ${docs.size} rows)", "CSV", 0, tmpCsv.length())
            } finally {
                tmpCsv.delete()
            }
        }
    }

    fun buildSalesPurchaseSummarySpec(
        sales: List<TxnEntity>,
        purchases: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val monthMap = linkedMapOf<String, Pair<Long, Long>>()
        val cal = Calendar.getInstance()
        val mFmt = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)
        sales.forEach { d ->
            cal.timeInMillis = d.txnDate
            val k = mFmt.format(cal.time)
            val prev = monthMap[k] ?: (0L to 0L)
            monthMap[k] = (prev.first + d.grandTotalPaise) to prev.second
        }
        purchases.forEach { d ->
            cal.timeInMillis = d.txnDate
            val k = mFmt.format(cal.time)
            val prev = monthMap[k] ?: (0L to 0L)
            monthMap[k] = prev.first to (prev.second + d.grandTotalPaise)
        }
        val totSales = sales.sumOf { it.grandTotalPaise }
        val totPurch = purchases.sumOf { it.grandTotalPaise }
        return ReportPdfDocumentSpec(
            reportId = "sales_purchase_summary",
            title = "Sales & Purchases Monthly Summary",
            periodLabel = periodLabel,
            kpiBoxes = listOf(
                ReportKpiBox("Sales Count", "${sales.size}"),
                ReportKpiBox("Total Sales", fmtRupee(totSales)),
                ReportKpiBox("Purchase Count", "${purchases.size}"),
                ReportKpiBox("Total Purchases", fmtRupee(totPurch))
            ),
            columns = listOf(
                PdfTableColumn("Month", 34f, PdfCellAlign.LEFT),
                PdfTableColumn("Sales (₹)", 33f, PdfCellAlign.RIGHT),
                PdfTableColumn("Purchases (₹)", 33f, PdfCellAlign.RIGHT)
            ),
            rows = monthMap.map { (m, pair) ->
                ReportDataRow(
                    cells = listOf(PdfTableCell(m, bold = true), PdfTableCell(fmtAmt(pair.first)), PdfTableCell(fmtAmt(pair.second))),
                    exportValues = listOf(m, toRupees(pair.first), toRupees(pair.second))
                )
            },
            footerTotalsRow = listOf(PdfTableCell("TOTAL", bold = true), PdfTableCell(fmtAmt(totSales), bold = true), PdfTableCell(fmtAmt(totPurch), bold = true)),
            footerExportValues = listOf("TOTAL", toRupees(totSales), toRupees(totPurch)),
            fileNameBase = "Sales_and_Purchases_Summary"
        )
    }

    fun buildPartyBalancesSpec(title: String, parties: List<PartyEntity>, isDebtor: Boolean, periodLabel: String): ReportPdfDocumentSpec {
        val total = parties.sumOf { abs(it.currentBalancePaise) }
        return ReportPdfDocumentSpec(
            reportId = if (isDebtor) "sundry_debtors" else "sundry_creditors",
            title = title,
            periodLabel = periodLabel,
            kpiBoxes = listOf(ReportKpiBox("Parties", "${parties.size}"), ReportKpiBox("Closing Balance", fmtRupee(total))),
            columns = listOf(
                PdfTableColumn("Party Name", 34f, PdfCellAlign.LEFT),
                PdfTableColumn("GSTIN", 22f, PdfCellAlign.LEFT),
                PdfTableColumn("Phone", 18f, PdfCellAlign.LEFT),
                PdfTableColumn("Balance (₹)", 26f, PdfCellAlign.RIGHT)
            ),
            rows = parties.map { p ->
                val bal = abs(p.currentBalancePaise)
                ReportDataRow(
                    cells = listOf(PdfTableCell(p.name, bold = true), PdfTableCell(p.gstin.ifBlank { "—" }), PdfTableCell(p.phone.ifBlank { "—" }), PdfTableCell(fmtAmt(bal), bold = true)),
                    exportValues = listOf(p.name, p.gstin, p.phone, toRupees(bal))
                )
            },
            footerTotalsRow = listOf(PdfTableCell("TOTAL (${parties.size})", bold = true), PdfTableCell(""), PdfTableCell(""), PdfTableCell(fmtAmt(total), bold = true)),
            footerExportValues = listOf("TOTAL", "", "", toRupees(total)),
            fileNameBase = title.replace(" ", "_")
        )
    }

    fun buildPartyLedgerSummarySpec(
        parties: List<PartyEntity>,
        ledgerEntries: List<PartyLedgerEntryEntity>,
        startMs: Long,
        endMs: Long,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val byParty = ledgerEntries.filter { !it.isDeleted && it.entryDate in startMs..endMs }.groupBy { it.partyId }
        val rows = parties.map { p ->
            val list = byParty[p.id].orEmpty()
            val dr = list.sumOf { it.debitPaise }
            val cr = list.sumOf { it.creditPaise }
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(p.name, bold = true),
                    PdfTableCell("${list.size}"),
                    PdfTableCell(fmtAmt(p.openingBalancePaise)),
                    PdfTableCell(fmtAmt(dr)),
                    PdfTableCell(fmtAmt(cr)),
                    PdfTableCell(fmtAmt(p.currentBalancePaise), bold = true)
                ),
                exportValues = listOf(p.name, list.size, toRupees(p.openingBalancePaise), toRupees(dr), toRupees(cr), toRupees(p.currentBalancePaise))
            )
        }
        return ReportPdfDocumentSpec(
            reportId = "party_ledgers_summary",
            title = "Party Ledgers Summary",
            periodLabel = periodLabel,
            columns = listOf(
                PdfTableColumn("Party", 30f, PdfCellAlign.LEFT),
                PdfTableColumn("Entries", 10f, PdfCellAlign.RIGHT),
                PdfTableColumn("Opening (₹)", 15f, PdfCellAlign.RIGHT),
                PdfTableColumn("Debit (₹)", 15f, PdfCellAlign.RIGHT),
                PdfTableColumn("Credit (₹)", 15f, PdfCellAlign.RIGHT),
                PdfTableColumn("Closing (₹)", 15f, PdfCellAlign.RIGHT)
            ),
            rows = rows,
            fileNameBase = "Party_Ledgers_Summary"
        )
    }

    fun buildStockSummarySpec(items: List<ItemEntity>, method: StockCostingMethod, periodLabel: String): ReportPdfDocumentSpec {
        val goods = items.filter { !it.isDeleted && !it.itemType.equals("SERVICE", ignoreCase = true) }
        var totalVal = 0L
        val rows = goods.map { it ->
            val valPaise = (it.currentStockQty * it.purchasePricePaise) / 1000L
            totalVal += valPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(it.name, bold = true),
                    PdfTableCell(it.hsnSacCode.ifBlank { "—" }),
                    PdfTableCell(String.format(Locale.US, "%.2f", it.currentStockQty / 1000.0)),
                    PdfTableCell(fmtAmt(it.purchasePricePaise)),
                    PdfTableCell(fmtAmt(valPaise), bold = true)
                ),
                exportValues = listOf(it.name, it.hsnSacCode, it.currentStockQty / 1000.0, toRupees(it.purchasePricePaise), toRupees(valPaise))
            )
        }
        return ReportPdfDocumentSpec(
            reportId = "stock_summary",
            title = "Stock Summary & Year-End Valuation",
            periodLabel = periodLabel,
            filtersApplied = "Method: ${method.name}",
            kpiBoxes = listOf(ReportKpiBox("Active Items", "${goods.size}"), ReportKpiBox("Closing Stock Value", fmtRupee(totalVal))),
            columns = listOf(
                PdfTableColumn("Item Name", 36f, PdfCellAlign.LEFT),
                PdfTableColumn("HSN", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Qty", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("Unit Cost (₹)", 16f, PdfCellAlign.RIGHT),
                PdfTableColumn("Value (₹)", 20f, PdfCellAlign.RIGHT)
            ),
            rows = rows,
            footerTotalsRow = listOf(PdfTableCell("TOTAL", bold = true), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(fmtAmt(totalVal), bold = true)),
            footerExportValues = listOf("TOTAL", "", "", "", toRupees(totalVal)),
            fileNameBase = "Stock_Summary_and_Valuation"
        )
    }

    fun buildStockMovementSpec(items: List<ItemEntity>, layers: List<StockCostLayerEntity>, periodLabel: String): ReportPdfDocumentSpec {
        val nameById = items.associate { it.id to it.name }
        val active = layers.filter { !it.isDeleted }.sortedBy { it.layerDate }
        return ReportPdfDocumentSpec(
            reportId = "stock_movement",
            title = "Stock Movement & Cost Layers",
            periodLabel = periodLabel,
            columns = listOf(
                PdfTableColumn("Date", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Item", 34f, PdfCellAlign.LEFT),
                PdfTableColumn("Source", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Qty In", 12f, PdfCellAlign.RIGHT),
                PdfTableColumn("Remaining", 10f, PdfCellAlign.RIGHT),
                PdfTableColumn("Unit Cost (₹)", 12f, PdfCellAlign.RIGHT)
            ),
            rows = active.take(500).map { l ->
                val dt = dateFmt.format(Date(l.layerDate))
                val nm = nameById[l.itemId] ?: l.itemId
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dt), PdfTableCell(nm, bold = true), PdfTableCell(l.sourceType),
                        PdfTableCell(String.format(Locale.US, "%.2f", l.originalQty / 1000.0)),
                        PdfTableCell(String.format(Locale.US, "%.2f", l.remainingQty / 1000.0)),
                        PdfTableCell(fmtAmt(l.unitCostPaise))
                    ),
                    exportValues = listOf(dt, nm, l.sourceType, l.originalQty / 1000.0, l.remainingQty / 1000.0, toRupees(l.unitCostPaise))
                )
            },
            fileNameBase = "Stock_Movement_Ledger"
        )
    }

    fun buildCashBookSpec(entries: List<CashEntryEntity>, periodLabel: String): ReportPdfDocumentSpec {
        val totIn = entries.filter { it.direction == "IN" }.sumOf { it.amountPaise }
        val totOut = entries.filter { it.direction == "OUT" }.sumOf { it.amountPaise }
        return ReportPdfDocumentSpec(
            reportId = "cash_book",
            title = "Cash Book Register",
            periodLabel = periodLabel,
            kpiBoxes = listOf(ReportKpiBox("Cash In", fmtRupee(totIn)), ReportKpiBox("Cash Out", fmtRupee(totOut)), ReportKpiBox("Net Cash Flow", fmtRupee(totIn - totOut))),
            columns = listOf(
                PdfTableColumn("Date", 15f, PdfCellAlign.LEFT),
                PdfTableColumn("Entry No", 15f, PdfCellAlign.LEFT),
                PdfTableColumn("Type / Party", 34f, PdfCellAlign.LEFT),
                PdfTableColumn("Cash In (₹)", 18f, PdfCellAlign.RIGHT),
                PdfTableColumn("Cash Out (₹)", 18f, PdfCellAlign.RIGHT)
            ),
            rows = entries.take(500).map { e ->
                val dt = dateFmt.format(Date(e.entryDate))
                val desc = listOfNotNull(e.entryType, e.partyName.takeIf { it.isNotBlank() }).joinToString(" — ")
                val inP = if (e.direction == "IN") e.amountPaise else 0L
                val outP = if (e.direction == "OUT") e.amountPaise else 0L
                ReportDataRow(
                    cells = listOf(PdfTableCell(dt), PdfTableCell(e.entryNumber.ifBlank { "—" }), PdfTableCell(desc), PdfTableCell(if (inP > 0L) fmtAmt(inP) else "—"), PdfTableCell(if (outP > 0L) fmtAmt(outP) else "—")),
                    exportValues = listOf(dt, e.entryNumber, desc, toRupees(inP), toRupees(outP))
                )
            },
            footerTotalsRow = listOf(PdfTableCell("TOTAL", bold = true), PdfTableCell("${entries.size}"), PdfTableCell(""), PdfTableCell(fmtAmt(totIn), bold = true), PdfTableCell(fmtAmt(totOut), bold = true)),
            footerExportValues = listOf("TOTAL", entries.size, "", toRupees(totIn), toRupees(totOut)),
            fileNameBase = "Cash_Book"
        )
    }

    fun buildBankStatementsSpec(accounts: List<BankAccountEntity>, entries: List<BankEntryEntity>, periodLabel: String): ReportPdfDocumentSpec {
        val totDep = entries.filter { it.direction == "DEPOSIT" }.sumOf { it.amountPaise }
        val totWdr = entries.filter { it.direction == "WITHDRAWAL" }.sumOf { it.amountPaise }
        return ReportPdfDocumentSpec(
            reportId = "bank_statements",
            title = "Bank Statements",
            periodLabel = periodLabel,
            kpiBoxes = listOf(ReportKpiBox("Accounts", "${accounts.count { !it.isDeleted }}"), ReportKpiBox("Deposits", fmtRupee(totDep)), ReportKpiBox("Withdrawals", fmtRupee(totWdr))),
            columns = listOf(
                PdfTableColumn("Date", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Bank Account", 22f, PdfCellAlign.LEFT),
                PdfTableColumn("Type / Party", 27f, PdfCellAlign.LEFT),
                PdfTableColumn("Mode", 10f, PdfCellAlign.CENTER),
                PdfTableColumn("Deposit (₹)", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("Withdrawal (₹)", 14f, PdfCellAlign.RIGHT)
            ),
            rows = entries.take(500).map { e ->
                val dt = dateFmt.format(Date(e.entryDate))
                val desc = listOfNotNull(e.entryType, e.partyName.takeIf { it.isNotBlank() }).joinToString(" — ")
                val dep = if (e.direction == "DEPOSIT") e.amountPaise else 0L
                val wdr = if (e.direction == "WITHDRAWAL") e.amountPaise else 0L
                ReportDataRow(
                    cells = listOf(PdfTableCell(dt), PdfTableCell(e.bankAccountName.ifBlank { "Bank" }), PdfTableCell(desc), PdfTableCell(e.paymentMode), PdfTableCell(if (dep > 0L) fmtAmt(dep) else "—"), PdfTableCell(if (wdr > 0L) fmtAmt(wdr) else "—")),
                    exportValues = listOf(dt, e.bankAccountName, desc, e.paymentMode, toRupees(dep), toRupees(wdr))
                )
            },
            fileNameBase = "Bank_Statements"
        )
    }

    fun buildBankRecoSpec(entries: List<BankEntryEntity>, periodLabel: String): ReportPdfDocumentSpec {
        val cleared = entries.filter { it.reconciliationStatus.equals("CLEARED", ignoreCase = true) }
        val pending = entries.filter { !it.reconciliationStatus.equals("CLEARED", ignoreCase = true) }
        return ReportPdfDocumentSpec(
            reportId = "bank_reconciliation",
            title = "Bank Reconciliation Summary",
            periodLabel = periodLabel,
            kpiBoxes = listOf(ReportKpiBox("Cleared Entries", "${cleared.size}"), ReportKpiBox("Unreconciled", "${pending.size}")),
            columns = listOf(
                PdfTableColumn("Date", 15f, PdfCellAlign.LEFT),
                PdfTableColumn("Account", 24f, PdfCellAlign.LEFT),
                PdfTableColumn("Particulars", 31f, PdfCellAlign.LEFT),
                PdfTableColumn("Status", 12f, PdfCellAlign.CENTER),
                PdfTableColumn("Amount (₹)", 18f, PdfCellAlign.RIGHT)
            ),
            rows = pending.take(300).map { e ->
                val dt = dateFmt.format(Date(e.entryDate))
                ReportDataRow(
                    cells = listOf(PdfTableCell(dt), PdfTableCell(e.bankAccountName), PdfTableCell("${e.entryType} ${e.partyName}".trim()), PdfTableCell(e.reconciliationStatus), PdfTableCell(fmtAmt(e.amountPaise))),
                    exportValues = listOf(dt, e.bankAccountName, "${e.entryType} ${e.partyName}".trim(), e.reconciliationStatus, toRupees(e.amountPaise))
                )
            },
            emptyMessage = "All FY bank entries are reconciled (zero unreconciled items).",
            fileNameBase = "Bank_Reconciliation"
        )
    }

    fun buildLoansSummarySpec(loans: List<LoanEntity>, schedules: List<LoanScheduleEntity>, periodLabel: String): ReportPdfDocumentSpec {
        val active = loans.filter { !it.isDeleted }
        val schByLoan = schedules.filter { !it.isDeleted }.groupBy { it.loanId }
        return ReportPdfDocumentSpec(
            reportId = "loans_summary",
            title = "Loans Borrowed & Lent Summary",
            periodLabel = periodLabel,
            columns = listOf(
                PdfTableColumn("Loan Name", 28f, PdfCellAlign.LEFT),
                PdfTableColumn("Type", 14f, PdfCellAlign.CENTER),
                PdfTableColumn("Party / Lender", 22f, PdfCellAlign.LEFT),
                PdfTableColumn("Principal (₹)", 18f, PdfCellAlign.RIGHT),
                PdfTableColumn("Interest Paid (₹)", 18f, PdfCellAlign.RIGHT)
            ),
            rows = active.map { l ->
                val intPaid = schByLoan[l.id].orEmpty().filter { it.paidAmountPaise > 0L }.sumOf { it.interestComponentPaise }
                ReportDataRow(
                    cells = listOf(PdfTableCell(l.loanName, bold = true), PdfTableCell(l.loanType), PdfTableCell(l.partyName.ifBlank { "—" }), PdfTableCell(fmtAmt(l.principalPaise)), PdfTableCell(fmtAmt(intPaid))),
                    exportValues = listOf(l.loanName, l.loanType, l.partyName, toRupees(l.principalPaise), toRupees(intPaid))
                )
            },
            fileNameBase = "Loans_Summary"
        )
    }

    fun buildExpenseRegisterSpec(expenses: List<ExpenseEntity>, periodLabel: String): ReportPdfDocumentSpec {
        val tot = expenses.sumOf { it.amountPaise }
        return ReportPdfDocumentSpec(
            reportId = "expense_register",
            title = "Expense Register",
            periodLabel = periodLabel,
            kpiBoxes = listOf(ReportKpiBox("Entries", "${expenses.size}"), ReportKpiBox("Total Expenses", fmtRupee(tot))),
            columns = listOf(
                PdfTableColumn("Date", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Voucher No", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Category", 28f, PdfCellAlign.LEFT),
                PdfTableColumn("Taxable (₹)", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("GST (₹)", 12f, PdfCellAlign.RIGHT),
                PdfTableColumn("Total (₹)", 16f, PdfCellAlign.RIGHT)
            ),
            rows = expenses.take(500).map { e ->
                val dt = dateFmt.format(Date(e.expenseDate))
                val gst = e.cgstPaise + e.sgstPaise + e.igstPaise
                ReportDataRow(
                    cells = listOf(PdfTableCell(dt), PdfTableCell(e.expenseNumber.ifBlank { "—" }), PdfTableCell(e.categoryName, bold = true), PdfTableCell(fmtAmt(e.taxablePaise)), PdfTableCell(fmtAmt(gst)), PdfTableCell(fmtAmt(e.amountPaise), bold = true)),
                    exportValues = listOf(dt, e.expenseNumber, e.categoryName, toRupees(e.taxablePaise), toRupees(gst), toRupees(e.amountPaise))
                )
            },
            footerTotalsRow = listOf(PdfTableCell("TOTAL", bold = true), PdfTableCell("${expenses.size}"), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(fmtAmt(tot), bold = true)),
            footerExportValues = listOf("TOTAL", expenses.size, "", "", "", toRupees(tot)),
            fileNameBase = "Expense_Register"
        )
    }

    fun buildOtherIncomeRegisterSpec(incomes: List<OtherIncomeEntity>, periodLabel: String): ReportPdfDocumentSpec {
        val tot = incomes.sumOf { it.amountPaise }
        return ReportPdfDocumentSpec(
            reportId = "other_income_register",
            title = "Other Income Register",
            periodLabel = periodLabel,
            kpiBoxes = listOf(ReportKpiBox("Entries", "${incomes.size}"), ReportKpiBox("Total Other Income", fmtRupee(tot))),
            columns = listOf(
                PdfTableColumn("Date", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Voucher No", 18f, PdfCellAlign.LEFT),
                PdfTableColumn("Category", 38f, PdfCellAlign.LEFT),
                PdfTableColumn("Amount (₹)", 28f, PdfCellAlign.RIGHT)
            ),
            rows = incomes.map { inc ->
                val dt = dateFmt.format(Date(inc.incomeDate))
                ReportDataRow(
                    cells = listOf(PdfTableCell(dt), PdfTableCell(inc.incomeNumber.ifBlank { "—" }), PdfTableCell(inc.category, bold = true), PdfTableCell(fmtAmt(inc.amountPaise), bold = true)),
                    exportValues = listOf(dt, inc.incomeNumber, inc.category, toRupees(inc.amountPaise))
                )
            },
            footerTotalsRow = listOf(PdfTableCell("TOTAL", bold = true), PdfTableCell("${incomes.size}"), PdfTableCell(""), PdfTableCell(fmtAmt(tot), bold = true)),
            footerExportValues = listOf("TOTAL", incomes.size, "", toRupees(tot)),
            fileNameBase = "Other_Income_Register"
        )
    }
}
