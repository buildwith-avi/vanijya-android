package com.example.core.pdf

import com.example.core.database.ExpenseEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.model.Cmp08Report
import com.example.core.model.GstConstants
import com.example.core.model.GstTaxCategory
import com.example.core.model.Gstr1Report
import com.example.core.model.Gstr1TableId
import com.example.core.model.Gstr3bReport
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Step 7A-1 GST Register, Return & HSN PDF/Excel/CSV Document Spec Builders.
 * Reuses the shared [ReportPdfDocumentSpec], [VanijyaReportPdfEngine], and
 * [VanijyaReportSpreadsheetExporter] — zero duplicate PDF classes.
 */
object Step7A1GstReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupees(paise: Long): Double = paise / 100.0
    private fun fmtRate(bps: Int): String = if (bps % 100 == 0) "${bps / 100}%" else String.format(Locale.ENGLISH, "%.2f%%", bps / 100.0)

    // ------------------------------------------------------------------------
    // 1. SALE GST REGISTER (Auto-Landscape, >8 columns)
    // ------------------------------------------------------------------------
    fun buildSaleGstRegisterSpec(
        transactions: List<TxnEntity>,
        periodLabel: String,
        filterSummary: String = "All Outward Sales & Credit Notes"
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                (SalesDocTypes.segmentForDocType(it.docType) == "Sales" || it.docType == SalesDocTypes.CREDIT_NOTE)
        }.sortedBy { it.txnDate }

        val columns = listOf(
            PdfTableColumn("Date", 9f, PdfCellAlign.LEFT),
            PdfTableColumn("Invoice No", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Customer", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("GSTIN", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("POS", 6f, PdfCellAlign.CENTER),
            PdfTableColumn("Type", 7f, PdfCellAlign.CENTER),
            PdfTableColumn("Taxable (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cess (₹)", 6f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 10f, PdfCellAlign.RIGHT)
        )

        var totTaxable = 0L; var totCgst = 0L; var totSgst = 0L; var totIgst = 0L; var totCess = 0L; var totGrand = 0L
        val rows = docs.map { d ->
            val sign = if (d.docType == SalesDocTypes.CREDIT_NOTE) -1L else 1L
            val dStr = dateFmt.format(Date(d.txnDate))
            val pos = d.placeOfSupplyStateCode.ifBlank { "27" }
            val cls = if (d.docType == SalesDocTypes.CREDIT_NOTE) "CN" else d.classification.ifBlank { "B2CS" }
            totTaxable += sign * d.taxableSubtotalPaise
            totCgst += sign * d.cgstTotalPaise
            totSgst += sign * d.sgstTotalPaise
            totIgst += sign * d.igstTotalPaise
            totCess += sign * d.cessTotalPaise
            totGrand += sign * d.grandTotalPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(d.docNumber, bold = true),
                    PdfTableCell(d.partyName.ifBlank { "Walk-in" }),
                    PdfTableCell(d.partyGstin.ifBlank { "URD" }),
                    PdfTableCell(pos),
                    PdfTableCell(cls, bold = true),
                    PdfTableCell(fmtAmt(sign * d.taxableSubtotalPaise)),
                    PdfTableCell(fmtAmt(sign * d.cgstTotalPaise)),
                    PdfTableCell(fmtAmt(sign * d.sgstTotalPaise)),
                    PdfTableCell(fmtAmt(sign * d.igstTotalPaise)),
                    PdfTableCell(fmtAmt(sign * d.cessTotalPaise)),
                    PdfTableCell(fmtAmt(sign * d.grandTotalPaise), bold = true)
                ),
                exportValues = listOf(
                    dStr, d.docNumber, d.partyName.ifBlank { "Walk-in" }, d.partyGstin.ifBlank { "URD" }, pos, cls,
                    toRupees(sign * d.taxableSubtotalPaise), toRupees(sign * d.cgstTotalPaise),
                    toRupees(sign * d.sgstTotalPaise), toRupees(sign * d.igstTotalPaise),
                    toRupees(sign * d.cessTotalPaise), toRupees(sign * d.grandTotalPaise)
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "sale_gst_register",
            title = "Sale GST Register",
            periodLabel = periodLabel,
            filtersApplied = "$filterSummary • ${GstConstants.DISCLAIMER_VERIFY_RULES}",
            kpiBoxes = listOf(
                ReportKpiBox("Documents", "${docs.size}"),
                ReportKpiBox("Net Taxable", fmtRupee(totTaxable)),
                ReportKpiBox("Output Tax", fmtRupee(totCgst + totSgst + totIgst + totCess)),
                ReportKpiBox("Net Value", fmtRupee(totGrand))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"), PdfTableCell("${docs.size} docs"), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable)), PdfTableCell(fmtAmt(totCgst)), PdfTableCell(fmtAmt(totSgst)),
                PdfTableCell(fmtAmt(totIgst)), PdfTableCell(fmtAmt(totCess)), PdfTableCell(fmtAmt(totGrand))
            ),
            footerExportValues = listOf(
                "TOTAL", "${docs.size} docs", "", "", "", "",
                toRupees(totTaxable), toRupees(totCgst), toRupees(totSgst),
                toRupees(totIgst), toRupees(totCess), toRupees(totGrand)
            ),
            forceLandscape = true
        )
    }

    // ------------------------------------------------------------------------
    // 2. PURCHASE GST REGISTER (WITH ITC ELIGIBILITY)
    // ------------------------------------------------------------------------
    fun buildPurchaseGstRegisterSpec(
        transactions: List<TxnEntity>,
        expenses: List<ExpenseEntity>,
        periodLabel: String,
        filterSummary: String = "Purchase Bills & GST Expenses"
    ): ReportPdfDocumentSpec {
        val bills = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                it.docType == SalesDocTypes.PURCHASE_BILL
        }.sortedBy { it.txnDate }
        val gstExpenses = expenses.filter { !it.isDeleted && it.isGstEnabled }.sortedBy { it.expenseDate }

        val columns = listOf(
            PdfTableColumn("Date", 9f, PdfCellAlign.LEFT),
            PdfTableColumn("Bill No", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Supplier / Vendor", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("GSTIN", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("ITC", 7f, PdfCellAlign.CENTER),
            PdfTableColumn("RCM", 5f, PdfCellAlign.CENTER),
            PdfTableColumn("Taxable (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 10f, PdfCellAlign.RIGHT)
        )

        val rows = mutableListOf<ReportDataRow>()
        var totTaxable = 0L; var totCgst = 0L; var totSgst = 0L; var totIgst = 0L; var totGrand = 0L; var eligibleItc = 0L

        bills.forEach { b ->
            val dStr = dateFmt.format(Date(b.txnDate))
            val itcLabel = if (b.itcEligible) "Eligible" else "Ineligible"
            val rcmLabel = if (b.isReverseCharge) "Yes" else "No"
            totTaxable += b.taxableSubtotalPaise
            totCgst += b.cgstTotalPaise
            totSgst += b.sgstTotalPaise
            totIgst += b.igstTotalPaise
            totGrand += b.grandTotalPaise
            if (b.itcEligible) eligibleItc += b.cgstTotalPaise + b.sgstTotalPaise + b.igstTotalPaise + b.cessTotalPaise
            rows += ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(b.supplierBillNo.ifBlank { b.docNumber }, bold = true),
                    PdfTableCell(b.partyName.ifBlank { "Supplier" }),
                    PdfTableCell(b.partyGstin.ifBlank { "URD" }),
                    PdfTableCell(itcLabel, bold = b.itcEligible),
                    PdfTableCell(rcmLabel),
                    PdfTableCell(fmtAmt(b.taxableSubtotalPaise)),
                    PdfTableCell(fmtAmt(b.cgstTotalPaise)),
                    PdfTableCell(fmtAmt(b.sgstTotalPaise)),
                    PdfTableCell(fmtAmt(b.igstTotalPaise)),
                    PdfTableCell(fmtAmt(b.grandTotalPaise), bold = true)
                ),
                exportValues = listOf(
                    dStr, b.supplierBillNo.ifBlank { b.docNumber }, b.partyName.ifBlank { "Supplier" },
                    b.partyGstin.ifBlank { "URD" }, itcLabel, rcmLabel,
                    toRupees(b.taxableSubtotalPaise), toRupees(b.cgstTotalPaise),
                    toRupees(b.sgstTotalPaise), toRupees(b.igstTotalPaise), toRupees(b.grandTotalPaise)
                )
            )
        }

        gstExpenses.forEach { e ->
            val dStr = dateFmt.format(Date(e.expenseDate))
            val itcLabel = if (e.itcEligible) "Eligible" else "Ineligible"
            totTaxable += e.taxablePaise
            totCgst += e.cgstPaise
            totSgst += e.sgstPaise
            totIgst += e.igstPaise
            totGrand += e.amountPaise
            if (e.itcEligible) eligibleItc += e.cgstPaise + e.sgstPaise + e.igstPaise
            rows += ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(e.billNumber.ifBlank { e.expenseNumber.ifBlank { "EXP" } }, bold = true),
                    PdfTableCell(e.vendorName.ifBlank { e.categoryName }),
                    PdfTableCell(e.vendorGstin.ifBlank { "URD" }),
                    PdfTableCell(itcLabel, bold = e.itcEligible),
                    PdfTableCell("No"),
                    PdfTableCell(fmtAmt(e.taxablePaise)),
                    PdfTableCell(fmtAmt(e.cgstPaise)),
                    PdfTableCell(fmtAmt(e.sgstPaise)),
                    PdfTableCell(fmtAmt(e.igstPaise)),
                    PdfTableCell(fmtAmt(e.amountPaise), bold = true)
                ),
                exportValues = listOf(
                    dStr, e.billNumber.ifBlank { e.expenseNumber }, e.vendorName.ifBlank { e.categoryName },
                    e.vendorGstin.ifBlank { "URD" }, itcLabel, "No",
                    toRupees(e.taxablePaise), toRupees(e.cgstPaise),
                    toRupees(e.sgstPaise), toRupees(e.igstPaise), toRupees(e.amountPaise)
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "purchase_gst_register",
            title = "Purchase GST & ITC Register",
            periodLabel = periodLabel,
            filtersApplied = filterSummary,
            kpiBoxes = listOf(
                ReportKpiBox("Bills + Exp", "${rows.size}"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("Eligible ITC", fmtRupee(eligibleItc)),
                ReportKpiBox("Gross Total", fmtRupee(totGrand))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"), PdfTableCell("${rows.size}"), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable)), PdfTableCell(fmtAmt(totCgst)), PdfTableCell(fmtAmt(totSgst)),
                PdfTableCell(fmtAmt(totIgst)), PdfTableCell(fmtAmt(totGrand))
            ),
            footerExportValues = listOf(
                "TOTAL", "${rows.size}", "", "", "", "",
                toRupees(totTaxable), toRupees(totCgst), toRupees(totSgst), toRupees(totIgst), toRupees(totGrand)
            ),
            forceLandscape = true
        )
    }

    // ------------------------------------------------------------------------
    // 3. CGST / SGST / IGST / CESS LEDGER
    // ------------------------------------------------------------------------
    fun buildGstHeadLedgerSpec(
        report3b: Gstr3bReport,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Tax Head", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Output Tax (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("ITC Avail (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("ITC Own (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("ITC Cross (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("RCM Cash (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Net Cash (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("C/F ITC (₹)", 12f, PdfCellAlign.RIGHT)
        )
        val rows = report3b.taxPayable.rows.map { r ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.head, bold = true),
                    PdfTableCell(fmtAmt(r.outputTaxPaise)),
                    PdfTableCell(fmtAmt(r.itcAvailablePaise)),
                    PdfTableCell(fmtAmt(r.itcUsedOwnHeadPaise)),
                    PdfTableCell(fmtAmt(r.itcUsedCrossHeadPaise)),
                    PdfTableCell(fmtAmt(r.rcmCashTaxPaise)),
                    PdfTableCell(fmtAmt(r.netCashPayablePaise), bold = true),
                    PdfTableCell(fmtAmt(r.carryForwardItcPaise))
                ),
                exportValues = listOf(
                    r.head, toRupees(r.outputTaxPaise), toRupees(r.itcAvailablePaise),
                    toRupees(r.itcUsedOwnHeadPaise), toRupees(r.itcUsedCrossHeadPaise),
                    toRupees(r.rcmCashTaxPaise), toRupees(r.netCashPayablePaise), toRupees(r.carryForwardItcPaise)
                )
            )
        }
        val p = report3b.taxPayable
        return ReportPdfDocumentSpec(
            reportId = "gst_head_ledger",
            title = "CGST / SGST / IGST / Cess Tax Ledger",
            periodLabel = periodLabel,
            filtersApplied = "Set-off rule: ${p.setOffOrderUsed} • ${GstConstants.DISCLAIMER_VERIFY_RULES}",
            kpiBoxes = listOf(
                ReportKpiBox("Output Tax", fmtRupee(p.totalOutputTaxPaise)),
                ReportKpiBox("ITC Utilized", fmtRupee(p.totalItcUtilizedPaise)),
                ReportKpiBox("Net Cash Payable", fmtRupee(p.totalNetCashPayablePaise)),
                ReportKpiBox("Carry-Forward ITC", fmtRupee(p.totalCarryForwardItcPaise))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"),
                PdfTableCell(fmtAmt(p.totalOutputTaxPaise)),
                PdfTableCell(fmtAmt(p.totalItcAvailablePaise)),
                PdfTableCell(fmtAmt(p.rows.sumOf { it.itcUsedOwnHeadPaise })),
                PdfTableCell(fmtAmt(p.rows.sumOf { it.itcUsedCrossHeadPaise })),
                PdfTableCell(fmtAmt(p.totalRcmCashPaise)),
                PdfTableCell(fmtAmt(p.totalNetCashPayablePaise)),
                PdfTableCell(fmtAmt(p.totalCarryForwardItcPaise))
            ),
            footerExportValues = listOf(
                "TOTAL", toRupees(p.totalOutputTaxPaise), toRupees(p.totalItcAvailablePaise),
                toRupees(p.rows.sumOf { it.itcUsedOwnHeadPaise }),
                toRupees(p.rows.sumOf { it.itcUsedCrossHeadPaise }),
                toRupees(p.totalRcmCashPaise), toRupees(p.totalNetCashPayablePaise),
                toRupees(p.totalCarryForwardItcPaise)
            ),
            forceLandscape = true
        )
    }

    // ------------------------------------------------------------------------
    // 4. REVERSE CHARGE REGISTER
    // ------------------------------------------------------------------------
    fun buildReverseChargeRegisterSpec(
        transactions: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val docs = transactions.filter { !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) && it.isReverseCharge }
            .sortedBy { it.txnDate }

        val columns = listOf(
            PdfTableColumn("Date", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Doc Type", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Doc No", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Party", 18f, PdfCellAlign.LEFT),
            PdfTableColumn("GSTIN", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST+SGST (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 10f, PdfCellAlign.RIGHT)
        )
        val rows = docs.map { d ->
            val dStr = dateFmt.format(Date(d.txnDate))
            val cs = d.cgstTotalPaise + d.sgstTotalPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(SalesDocTypes.displayLabel(d.docType)),
                    PdfTableCell(d.docNumber, bold = true),
                    PdfTableCell(d.partyName.ifBlank { "Party" }),
                    PdfTableCell(d.partyGstin.ifBlank { "URD" }),
                    PdfTableCell(fmtAmt(d.taxableSubtotalPaise)),
                    PdfTableCell(fmtAmt(cs)),
                    PdfTableCell(fmtAmt(d.igstTotalPaise))
                ),
                exportValues = listOf(dStr, SalesDocTypes.displayLabel(d.docType), d.docNumber, d.partyName, d.partyGstin, toRupees(d.taxableSubtotalPaise), toRupees(cs), toRupees(d.igstTotalPaise))
            )
        }
        val totTaxable = docs.sumOf { it.taxableSubtotalPaise }
        val totCs = docs.sumOf { it.cgstTotalPaise + it.sgstTotalPaise }
        val totIgst = docs.sumOf { it.igstTotalPaise }

        return ReportPdfDocumentSpec(
            reportId = "rcm_register",
            title = "Reverse Charge (RCM) Register",
            periodLabel = periodLabel,
            filtersApplied = "Transactions flagged Reverse Charge • Cash Payable",
            kpiBoxes = listOf(
                ReportKpiBox("RCM Docs", "${docs.size}"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("Total RCM Tax", fmtRupee(totCs + totIgst))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"), PdfTableCell(""), PdfTableCell("${docs.size}"), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable)), PdfTableCell(fmtAmt(totCs)), PdfTableCell(fmtAmt(totIgst))
            ),
            footerExportValues = listOf("TOTAL", "", "${docs.size}", "", "", toRupees(totTaxable), toRupees(totCs), toRupees(totIgst))
        )
    }

    // ------------------------------------------------------------------------
    // 5. NIL / EXEMPT / NON-GST REGISTER
    // ------------------------------------------------------------------------
    fun buildNilExemptRegisterSpec(
        gstr1: Gstr1Report
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Supply Category", 42f, PdfCellAlign.LEFT),
            PdfTableColumn("Nil Rated (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Exempted (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Non-GST (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 16f, PdfCellAlign.RIGHT)
        )
        val rows = gstr1.table8NilExemptRows.map { r ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.description, bold = true),
                    PdfTableCell(fmtAmt(r.nilRatedPaise)),
                    PdfTableCell(fmtAmt(r.exemptPaise)),
                    PdfTableCell(fmtAmt(r.nonGstPaise)),
                    PdfTableCell(fmtAmt(r.totalPaise), bold = true)
                ),
                exportValues = listOf(r.description, toRupees(r.nilRatedPaise), toRupees(r.exemptPaise), toRupees(r.nonGstPaise), toRupees(r.totalPaise))
            )
        }
        val tNil = gstr1.table8NilExemptRows.sumOf { it.nilRatedPaise }
        val tEx = gstr1.table8NilExemptRows.sumOf { it.exemptPaise }
        val tNg = gstr1.table8NilExemptRows.sumOf { it.nonGstPaise }
        val tAll = tNil + tEx + tNg

        return ReportPdfDocumentSpec(
            reportId = "nil_exempt_register",
            title = "Nil Rated, Exempt & Non-GST Register",
            periodLabel = gstr1.period.label,
            filtersApplied = "GSTR-1 Table 8 Breakdown",
            kpiBoxes = listOf(
                ReportKpiBox("Nil Rated", fmtRupee(tNil)),
                ReportKpiBox("Exempted", fmtRupee(tEx)),
                ReportKpiBox("Non-GST", fmtRupee(tNg)),
                ReportKpiBox("Total", fmtRupee(tAll))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"), PdfTableCell(fmtAmt(tNil)), PdfTableCell(fmtAmt(tEx)),
                PdfTableCell(fmtAmt(tNg)), PdfTableCell(fmtAmt(tAll))
            ),
            footerExportValues = listOf("TOTAL", toRupees(tNil), toRupees(tEx), toRupees(tNg), toRupees(tAll))
        )
    }

    // ------------------------------------------------------------------------
    // 6. DOCUMENTS ISSUED REGISTER (TABLE 13)
    // ------------------------------------------------------------------------
    fun buildDocumentsIssuedSpec(gstr1: Gstr1Report): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Nature of Document", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("Series", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Sr. No. From", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Sr. No. To", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Total", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cancelled", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Net Issued", 10f, PdfCellAlign.RIGHT)
        )
        val rows = gstr1.table13DocSeriesRows.map { r ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.natureOfDocument, bold = true),
                    PdfTableCell(r.seriesPrefix.ifBlank { "-" }),
                    PdfTableCell(r.firstDocNo),
                    PdfTableCell(r.lastDocNo),
                    PdfTableCell("${r.totalIssued}"),
                    PdfTableCell("${r.cancelledCount}"),
                    PdfTableCell("${r.netIssued}", bold = true)
                ),
                exportValues = listOf(r.natureOfDocument, r.seriesPrefix, r.firstDocNo, r.lastDocNo, r.totalIssued, r.cancelledCount, r.netIssued)
            )
        }
        val totIssued = gstr1.table13DocSeriesRows.sumOf { it.totalIssued }
        val totCancel = gstr1.table13DocSeriesRows.sumOf { it.cancelledCount }
        val totNet = gstr1.table13DocSeriesRows.sumOf { it.netIssued }

        return ReportPdfDocumentSpec(
            reportId = "documents_issued_register",
            title = "Documents Issued Register (Table 13)",
            periodLabel = gstr1.period.label,
            filtersApplied = "Series-wise Invoices, Credit Notes, Debit Notes & Challans",
            kpiBoxes = listOf(
                ReportKpiBox("Total Issued", "$totIssued"),
                ReportKpiBox("Cancelled", "$totCancel"),
                ReportKpiBox("Net Issued", "$totNet")
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell("$totIssued"), PdfTableCell("$totCancel"), PdfTableCell("$totNet")
            ),
            footerExportValues = listOf("TOTAL", "", "", "", totIssued, totCancel, totNet)
        )
    }

    // ------------------------------------------------------------------------
    // 7. SPLIT TABLE 12 HSN SUMMARY (B2B & B2C + RECONCILIATION)
    // ------------------------------------------------------------------------
    fun buildSplitHsnSummarySpec(gstr1: Gstr1Report): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Segment", 8f, PdfCellAlign.CENTER),
            PdfTableColumn("HSN/SAC", 10f, PdfCellAlign.LEFT),
            PdfTableColumn("Description", 19f, PdfCellAlign.LEFT),
            PdfTableColumn("UQC", 6f, PdfCellAlign.CENTER),
            PdfTableColumn("Qty", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Rate", 7f, PdfCellAlign.CENTER),
            PdfTableColumn("Taxable (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cess (₹)", 8f, PdfCellAlign.RIGHT)
        )
        val combined = gstr1.table12HsnB2bRows + gstr1.table12HsnB2cRows
        val rows = mutableListOf<ReportDataRow>()

        fun appendGroup(label: String, list: List<com.example.core.model.Gstr1HsnRow>) {
            list.forEach { r ->
                rows += ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.segment, bold = true),
                        PdfTableCell(r.hsnCode, bold = true),
                        PdfTableCell(r.description),
                        PdfTableCell(r.uqc),
                        PdfTableCell("${r.totalQty}"),
                        PdfTableCell(fmtRate(r.taxRateBps)),
                        PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.cgstPaise)),
                        PdfTableCell(fmtAmt(r.sgstPaise)),
                        PdfTableCell(fmtAmt(r.igstPaise)),
                        PdfTableCell(fmtAmt(r.cessPaise))
                    ),
                    exportValues = listOf(
                        r.segment, r.hsnCode, r.description, r.uqc, r.totalQty, fmtRate(r.taxRateBps),
                        toRupees(r.taxablePaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise),
                        toRupees(r.igstPaise), toRupees(r.cessPaise)
                    )
                )
            }
            if (list.isNotEmpty()) {
                rows += ReportDataRow(
                    cells = listOf(
                        PdfTableCell("Subtotal"), PdfTableCell(label), PdfTableCell("${list.size} HSN rows"),
                        PdfTableCell(""), PdfTableCell("${list.sumOf { it.totalQty }}"), PdfTableCell(""),
                        PdfTableCell(fmtAmt(list.sumOf { it.taxablePaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.cgstPaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.sgstPaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.igstPaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.cessPaise }))
                    ),
                    exportValues = listOf(
                        "Subtotal", label, "${list.size} rows", "", list.sumOf { it.totalQty }, "",
                        toRupees(list.sumOf { it.taxablePaise }), toRupees(list.sumOf { it.cgstPaise }),
                        toRupees(list.sumOf { it.sgstPaise }), toRupees(list.sumOf { it.igstPaise }),
                        toRupees(list.sumOf { it.cessPaise })
                    ),
                    style = PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true)
                )
            }
        }

        appendGroup("12-B2B", gstr1.table12HsnB2bRows)
        appendGroup("12-B2C", gstr1.table12HsnB2cRows)

        val recon = gstr1.table12Reconciliation
        return ReportPdfDocumentSpec(
            reportId = "hsn_summary",
            title = "HSN Summary – Table 12 (B2B & B2C)",
            periodLabel = gstr1.period.label,
            filtersApplied = "HSN ${GstConstants.requiredHsnDigits(gstr1.setting)} digits • Reconciled: ${if (recon.isReconciled) "Yes" else "Mismatch"}",
            kpiBoxes = listOf(
                ReportKpiBox("12-B2B Taxable", fmtRupee(recon.hsnB2bTaxablePaise)),
                ReportKpiBox("12-B2C Taxable", fmtRupee(recon.hsnB2cTaxablePaise)),
                ReportKpiBox("Total HSN Tax", fmtRupee(recon.hsnTotalTaxPaise)),
                ReportKpiBox("Reconciliation", if (recon.isReconciled) "Matched" else "Diff ${fmtRupee(recon.taxableDiffPaise)}")
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"), PdfTableCell(""), PdfTableCell("${combined.size} rows"), PdfTableCell(""),
                PdfTableCell("${combined.sumOf { it.totalQty }}"), PdfTableCell(""),
                PdfTableCell(fmtAmt(combined.sumOf { it.taxablePaise })),
                PdfTableCell(fmtAmt(combined.sumOf { it.cgstPaise })),
                PdfTableCell(fmtAmt(combined.sumOf { it.sgstPaise })),
                PdfTableCell(fmtAmt(combined.sumOf { it.igstPaise })),
                PdfTableCell(fmtAmt(combined.sumOf { it.cessPaise }))
            ),
            footerExportValues = listOf(
                "TOTAL", "", "${combined.size} rows", "", combined.sumOf { it.totalQty }, "",
                toRupees(combined.sumOf { it.taxablePaise }), toRupees(combined.sumOf { it.cgstPaise }),
                toRupees(combined.sumOf { it.sgstPaise }), toRupees(combined.sumOf { it.igstPaise }),
                toRupees(combined.sumOf { it.cessPaise })
            ),
            forceLandscape = true
        )
    }

    // ------------------------------------------------------------------------
    // 8. PER-TABLE GSTR-1 SPEC BUILDER (FOR EXCEL / CSV / PDF OF ANY TABLE)
    // ------------------------------------------------------------------------
    fun buildGstr1TableSpec(gstr1: Gstr1Report, tableId: Gstr1TableId): ReportPdfDocumentSpec = when (tableId) {
        Gstr1TableId.TABLE_4_B2B -> {
            val cols = listOf(
                PdfTableColumn("GSTIN", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Customer", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Invoice No", 12f, PdfCellAlign.LEFT),
                PdfTableColumn("Date", 9f, PdfCellAlign.LEFT),
                PdfTableColumn("POS", 5f, PdfCellAlign.CENTER),
                PdfTableColumn("RCM", 4f, PdfCellAlign.CENTER),
                PdfTableColumn("Rate", 6f, PdfCellAlign.CENTER),
                PdfTableColumn("Taxable (₹)", 10f, PdfCellAlign.RIGHT),
                PdfTableColumn("CGST (₹)", 7f, PdfCellAlign.RIGHT),
                PdfTableColumn("SGST (₹)", 7f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST (₹)", 7f, PdfCellAlign.RIGHT),
                PdfTableColumn("Value (₹)", 10f, PdfCellAlign.RIGHT)
            )
            val rows = gstr1.table4B2bRows.map { r ->
                val d = dateFmt.format(Date(r.invoiceDateMs))
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.customerGstin), PdfTableCell(r.customerName), PdfTableCell(r.invoiceNo, bold = true),
                        PdfTableCell(d), PdfTableCell(r.posStateCode), PdfTableCell(if (r.isReverseCharge) "Y" else "N"),
                        PdfTableCell(fmtRate(r.taxRateBps)), PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.cgstPaise)), PdfTableCell(fmtAmt(r.sgstPaise)),
                        PdfTableCell(fmtAmt(r.igstPaise)), PdfTableCell(fmtAmt(r.invoiceValuePaise), bold = true)
                    ),
                    exportValues = listOf(
                        r.customerGstin, r.customerName, r.invoiceNo, d, r.posStateCode,
                        if (r.isReverseCharge) "Y" else "N", fmtRate(r.taxRateBps),
                        toRupees(r.taxablePaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise),
                        toRupees(r.igstPaise), toRupees(r.invoiceValuePaise)
                    )
                )
            }
            ReportPdfDocumentSpec(
                reportId = "gstr1_table4_b2b",
                title = "GSTR-1 Table 4 – B2B Supplies",
                periodLabel = gstr1.period.label,
                filtersApplied = "Grouped by Customer GSTIN",
                columns = cols,
                rows = rows,
                footerTotalsRow = listOf(
                    PdfTableCell("TOTAL"), PdfTableCell("${gstr1.table4B2bGroups.size} parties"), PdfTableCell("${rows.size}"),
                    PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                    PdfTableCell(fmtAmt(gstr1.table4B2bRows.sumOf { it.taxablePaise })),
                    PdfTableCell(fmtAmt(gstr1.table4B2bRows.sumOf { it.cgstPaise })),
                    PdfTableCell(fmtAmt(gstr1.table4B2bRows.sumOf { it.sgstPaise })),
                    PdfTableCell(fmtAmt(gstr1.table4B2bRows.sumOf { it.igstPaise })),
                    PdfTableCell(fmtAmt(gstr1.table4B2bGroups.sumOf { it.totalInvoiceValuePaise }))
                ),
                forceLandscape = true
            )
        }
        Gstr1TableId.TABLE_5_B2CL -> {
            val cols = listOf(
                PdfTableColumn("Invoice No", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
                PdfTableColumn("POS", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Rate", 10f, PdfCellAlign.CENTER),
                PdfTableColumn("Taxable (₹)", 16f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST (₹)", 16f, PdfCellAlign.RIGHT),
                PdfTableColumn("Value (₹)", 16f, PdfCellAlign.RIGHT)
            )
            val rows = gstr1.table5B2clRows.map { r ->
                val d = dateFmt.format(Date(r.invoiceDateMs))
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.invoiceNo, bold = true), PdfTableCell(d),
                        PdfTableCell("${r.posStateCode}-${r.posStateName}"), PdfTableCell(fmtRate(r.taxRateBps)),
                        PdfTableCell(fmtAmt(r.taxablePaise)), PdfTableCell(fmtAmt(r.igstPaise)), PdfTableCell(fmtAmt(r.invoiceValuePaise), bold = true)
                    ),
                    exportValues = listOf(r.invoiceNo, d, "${r.posStateCode}-${r.posStateName}", fmtRate(r.taxRateBps), toRupees(r.taxablePaise), toRupees(r.igstPaise), toRupees(r.invoiceValuePaise))
                )
            }
            ReportPdfDocumentSpec("gstr1_table5_b2cl", "GSTR-1 Table 5 – B2C Large", gstr1.period.label, columns = cols, rows = rows)
        }
        Gstr1TableId.TABLE_6_EXPORTS -> {
            val cols = listOf(
                PdfTableColumn("Type", 10f, PdfCellAlign.CENTER),
                PdfTableColumn("Invoice No", 15f, PdfCellAlign.LEFT),
                PdfTableColumn("Date", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Shipping Bill", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Rate", 8f, PdfCellAlign.CENTER),
                PdfTableColumn("Taxable (₹)", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST (₹)", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("Value (₹)", 14f, PdfCellAlign.RIGHT)
            )
            val rows = gstr1.table6ExportRows.map { r ->
                val d = dateFmt.format(Date(r.invoiceDateMs))
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.exportType, bold = true), PdfTableCell(r.invoiceNo), PdfTableCell(d),
                        PdfTableCell(r.shippingBillNo.ifBlank { "-" }), PdfTableCell(fmtRate(r.taxRateBps)),
                        PdfTableCell(fmtAmt(r.taxablePaise)), PdfTableCell(fmtAmt(r.igstPaise)), PdfTableCell(fmtAmt(r.invoiceValuePaise))
                    ),
                    exportValues = listOf(r.exportType, r.invoiceNo, d, r.shippingBillNo, fmtRate(r.taxRateBps), toRupees(r.taxablePaise), toRupees(r.igstPaise), toRupees(r.invoiceValuePaise))
                )
            }
            ReportPdfDocumentSpec("gstr1_table6_exports", "GSTR-1 Table 6 – Exports & SEZ", gstr1.period.label, columns = cols, rows = rows)
        }
        Gstr1TableId.TABLE_7_B2CS -> {
            val cols = listOf(
                PdfTableColumn("Supply", 10f, PdfCellAlign.CENTER),
                PdfTableColumn("Place of Supply", 22f, PdfCellAlign.LEFT),
                PdfTableColumn("Rate", 10f, PdfCellAlign.CENTER),
                PdfTableColumn("Taxable (₹)", 16f, PdfCellAlign.RIGHT),
                PdfTableColumn("CGST (₹)", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("SGST (₹)", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST (₹)", 14f, PdfCellAlign.RIGHT)
            )
            val rows = gstr1.table7B2csRows.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.supplyType, bold = true), PdfTableCell("${r.posStateCode} - ${r.posStateName}"),
                        PdfTableCell(fmtRate(r.taxRateBps)), PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.cgstPaise)), PdfTableCell(fmtAmt(r.sgstPaise)), PdfTableCell(fmtAmt(r.igstPaise))
                    ),
                    exportValues = listOf(r.supplyType, "${r.posStateCode}-${r.posStateName}", fmtRate(r.taxRateBps), toRupees(r.taxablePaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise), toRupees(r.igstPaise))
                )
            }
            ReportPdfDocumentSpec(
                reportId = "gstr1_table7_b2cs",
                title = "GSTR-1 Table 7 – B2C Small Summary",
                periodLabel = gstr1.period.label,
                columns = cols,
                rows = rows,
                footerTotalsRow = listOf(
                    PdfTableCell("TOTAL"), PdfTableCell(""), PdfTableCell(""),
                    PdfTableCell(fmtAmt(gstr1.table7B2csRows.sumOf { it.taxablePaise })),
                    PdfTableCell(fmtAmt(gstr1.table7B2csRows.sumOf { it.cgstPaise })),
                    PdfTableCell(fmtAmt(gstr1.table7B2csRows.sumOf { it.sgstPaise })),
                    PdfTableCell(fmtAmt(gstr1.table7B2csRows.sumOf { it.igstPaise }))
                )
            )
        }
        Gstr1TableId.TABLE_8_NIL -> buildNilExemptRegisterSpec(gstr1)
        Gstr1TableId.TABLE_9B_CDN, Gstr1TableId.TABLE_9_AMEND -> {
            val allCdn = gstr1.table9bCdnrRows + gstr1.table9bCdnurRows
            val cols = listOf(
                PdfTableColumn("Reg", 8f, PdfCellAlign.CENTER),
                PdfTableColumn("Note No", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Type", 6f, PdfCellAlign.CENTER),
                PdfTableColumn("Orig Inv", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("GSTIN", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Rate", 8f, PdfCellAlign.CENTER),
                PdfTableColumn("Taxable (₹)", 12f, PdfCellAlign.RIGHT),
                PdfTableColumn("CGST+SGST", 12f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST (₹)", 12f, PdfCellAlign.RIGHT)
            )
            val rows = allCdn.map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(if (r.isRegistered) "CDNR" else "CDNUR", bold = true),
                        PdfTableCell(r.noteNumber, bold = true),
                        PdfTableCell(r.noteType),
                        PdfTableCell(r.originalInvoiceNo.ifBlank { "MISSING" }),
                        PdfTableCell(r.partyGstin.ifBlank { "URD" }),
                        PdfTableCell(fmtRate(r.taxRateBps)),
                        PdfTableCell(fmtAmt(r.taxablePaise)),
                        PdfTableCell(fmtAmt(r.cgstPaise + r.sgstPaise)),
                        PdfTableCell(fmtAmt(r.igstPaise))
                    ),
                    exportValues = listOf(
                        if (r.isRegistered) "CDNR" else "CDNUR", r.noteNumber, r.noteType, r.originalInvoiceNo,
                        r.partyGstin.ifBlank { "URD" }, fmtRate(r.taxRateBps),
                        toRupees(r.taxablePaise), toRupees(r.cgstPaise + r.sgstPaise), toRupees(r.igstPaise)
                    )
                )
            }
            ReportPdfDocumentSpec("gstr1_table9b_cdn", "GSTR-1 Table 9B – Credit / Debit Notes", gstr1.period.label, columns = cols, rows = rows, forceLandscape = true)
        }
        Gstr1TableId.TABLE_11_ADVANCES -> {
            val cols = listOf(
                PdfTableColumn("Kind", 18f, PdfCellAlign.LEFT),
                PdfTableColumn("Place of Supply", 24f, PdfCellAlign.LEFT),
                PdfTableColumn("Rate", 12f, PdfCellAlign.CENTER),
                PdfTableColumn("Gross Advance (₹)", 22f, PdfCellAlign.RIGHT),
                PdfTableColumn("Tax (₹)", 24f, PdfCellAlign.RIGHT)
            )
            val rows = gstr1.table11AdvanceRows.map { r ->
                val tax = r.cgstPaise + r.sgstPaise + r.igstPaise + r.cessPaise
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(r.kind, bold = true), PdfTableCell("${r.posStateCode} - ${r.posStateName}"),
                        PdfTableCell(fmtRate(r.taxRateBps)), PdfTableCell(fmtAmt(r.grossAdvancePaise)), PdfTableCell(fmtAmt(tax))
                    ),
                    exportValues = listOf(r.kind, "${r.posStateCode}-${r.posStateName}", fmtRate(r.taxRateBps), toRupees(r.grossAdvancePaise), toRupees(tax))
                )
            }
            ReportPdfDocumentSpec("gstr1_table11_adv", "GSTR-1 Table 11 – Advances", gstr1.period.label, columns = cols, rows = rows)
        }
        Gstr1TableId.TABLE_12_HSN_B2B, Gstr1TableId.TABLE_12_HSN_B2C -> buildSplitHsnSummarySpec(gstr1)
        Gstr1TableId.TABLE_13_DOCS -> buildDocumentsIssuedSpec(gstr1)
    }

    // ------------------------------------------------------------------------
    // 9. CMP-08 QUARTERLY COMPOSITION SUMMARY
    // ------------------------------------------------------------------------
    fun buildCmp08SummarySpec(cmp08: Cmp08Report): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Section", 46f, PdfCellAlign.LEFT),
            PdfTableColumn("Value / Base (₹)", 18f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 12f, PdfCellAlign.RIGHT)
        )
        val rows = listOf(
            ReportDataRow(
                cells = listOf(
                    PdfTableCell("1. Outward supplies (Composition @ ${fmtRate(cmp08.compositionRateBps)})", bold = true),
                    PdfTableCell(fmtAmt(cmp08.outwardTaxableTurnoverPaise)),
                    PdfTableCell(fmtAmt(cmp08.cgstPayablePaise)),
                    PdfTableCell(fmtAmt(cmp08.sgstPayablePaise)),
                    PdfTableCell("0.00")
                ),
                exportValues = listOf("Outward supplies", toRupees(cmp08.outwardTaxableTurnoverPaise), toRupees(cmp08.cgstPayablePaise), toRupees(cmp08.sgstPayablePaise), 0.0)
            ),
            ReportDataRow(
                cells = listOf(
                    PdfTableCell("2. Inward supplies attracting Reverse Charge (RCM)", bold = true),
                    PdfTableCell(fmtAmt(cmp08.inwardRcmSuppliesPaise)),
                    PdfTableCell("0.00"),
                    PdfTableCell("0.00"),
                    PdfTableCell(fmtAmt(cmp08.igstRcmPayablePaise))
                ),
                exportValues = listOf("Inward RCM supplies", toRupees(cmp08.inwardRcmSuppliesPaise), 0.0, 0.0, toRupees(cmp08.igstRcmPayablePaise))
            )
        )
        return ReportPdfDocumentSpec(
            reportId = "cmp08_summary",
            title = "CMP-08 Quarterly Composition Summary",
            periodLabel = cmp08.period.label,
            filtersApplied = "Composition Rate ${fmtRate(cmp08.compositionRateBps)} • ${GstConstants.DISCLAIMER_VERIFY_RULES}",
            kpiBoxes = listOf(
                ReportKpiBox("Quarterly Turnover", fmtRupee(cmp08.outwardTaxableTurnoverPaise)),
                ReportKpiBox("CGST + SGST", fmtRupee(cmp08.cgstPayablePaise + cmp08.sgstPayablePaise)),
                ReportKpiBox("RCM Tax", fmtRupee(cmp08.igstRcmPayablePaise)),
                ReportKpiBox("Total Payable", fmtRupee(cmp08.totalTaxPayablePaise))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL PAYABLE"),
                PdfTableCell(fmtAmt(cmp08.outwardTaxableTurnoverPaise + cmp08.inwardRcmSuppliesPaise)),
                PdfTableCell(fmtAmt(cmp08.cgstPayablePaise)),
                PdfTableCell(fmtAmt(cmp08.sgstPayablePaise)),
                PdfTableCell(fmtAmt(cmp08.igstRcmPayablePaise))
            ),
            footerExportValues = listOf(
                "TOTAL PAYABLE",
                toRupees(cmp08.outwardTaxableTurnoverPaise + cmp08.inwardRcmSuppliesPaise),
                toRupees(cmp08.cgstPayablePaise), toRupees(cmp08.sgstPayablePaise), toRupees(cmp08.igstRcmPayablePaise)
            )
        )
    }

    // ------------------------------------------------------------------------
    // 10. UPGRADED GSTR-3B FULL SPEC (TABLES 3.1, 3.2, 4, 5 & TAX PAYABLE)
    // ------------------------------------------------------------------------
    fun buildGstr3bFullSpec(gstr3b: Gstr3bReport): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Section", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Nature of Supply / ITC", 36f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cess (₹)", 10f, PdfCellAlign.RIGHT)
        )
        val rows = mutableListOf<ReportDataRow>()
        rows += ReportDataRow(
            cells = listOf(PdfTableCell("Table 3.1"), PdfTableCell("Outward & Inward Reverse Charge Supplies"), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell("")),
            exportValues = listOf("Table 3.1", "Outward & Inward Reverse Charge Supplies", "", "", "", "", ""),
            style = PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)
        )
        gstr3b.table31Rows.forEach { r ->
            rows += ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.code, bold = true), PdfTableCell(r.label),
                    PdfTableCell(fmtAmt(r.taxablePaise)), PdfTableCell(fmtAmt(r.igstPaise)),
                    PdfTableCell(fmtAmt(r.cgstPaise)), PdfTableCell(fmtAmt(r.sgstPaise)), PdfTableCell(fmtAmt(r.cessPaise))
                ),
                exportValues = listOf(r.code, r.label, toRupees(r.taxablePaise), toRupees(r.igstPaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise), toRupees(r.cessPaise))
            )
        }
        rows += ReportDataRow(
            cells = listOf(PdfTableCell("Table 4"), PdfTableCell("Eligible Input Tax Credit (ITC)"), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell("")),
            exportValues = listOf("Table 4", "Eligible Input Tax Credit (ITC)", "", "", "", "", ""),
            style = PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)
        )
        gstr3b.table4ItcRows.forEach { r ->
            val isNet = r.code == "4(C)"
            rows += ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.code, bold = true), PdfTableCell(r.label, bold = isNet),
                    PdfTableCell("-"), PdfTableCell(fmtAmt(r.igstPaise)),
                    PdfTableCell(fmtAmt(r.cgstPaise)), PdfTableCell(fmtAmt(r.sgstPaise)), PdfTableCell(fmtAmt(r.cessPaise))
                ),
                exportValues = listOf(r.code, r.label, 0.0, toRupees(r.igstPaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise), toRupees(r.cessPaise)),
                style = if (isNet) PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true) else PdfTableRowStyle()
            )
        }

        val p = gstr3b.taxPayable
        return ReportPdfDocumentSpec(
            reportId = "gstr3b",
            title = "GSTR-3B Summary & Tax Payable",
            periodLabel = gstr3b.period.label,
            filtersApplied = "Set-off: ${p.setOffOrderUsed} • ${GstConstants.DISCLAIMER_VERIFY_RULES}",
            kpiBoxes = listOf(
                ReportKpiBox("Output Tax", fmtRupee(p.totalOutputTaxPaise)),
                ReportKpiBox("Net ITC", fmtRupee(p.totalItcAvailablePaise)),
                ReportKpiBox("RCM Cash", fmtRupee(p.totalRcmCashPaise)),
                ReportKpiBox("Net Cash Payable", fmtRupee(p.totalNetCashPayablePaise))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("NET CASH"),
                PdfTableCell("After legal ITC set-off (${p.setOffOrderUsed})"),
                PdfTableCell("-"),
                PdfTableCell(fmtAmt(p.rows.firstOrNull { it.head == "IGST" }?.netCashPayablePaise ?: 0L)),
                PdfTableCell(fmtAmt(p.rows.firstOrNull { it.head == "CGST" }?.netCashPayablePaise ?: 0L)),
                PdfTableCell(fmtAmt(p.rows.firstOrNull { it.head == "SGST" }?.netCashPayablePaise ?: 0L)),
                PdfTableCell(fmtAmt(p.rows.firstOrNull { it.head == "Cess" }?.netCashPayablePaise ?: 0L))
            ),
            footerExportValues = listOf(
                "NET CASH", "After legal ITC set-off", 0.0,
                toRupees(p.rows.firstOrNull { it.head == "IGST" }?.netCashPayablePaise ?: 0L),
                toRupees(p.rows.firstOrNull { it.head == "CGST" }?.netCashPayablePaise ?: 0L),
                toRupees(p.rows.firstOrNull { it.head == "SGST" }?.netCashPayablePaise ?: 0L),
                toRupees(p.rows.firstOrNull { it.head == "Cess" }?.netCashPayablePaise ?: 0L)
            ),
            forceLandscape = true
        )
    }

    // ------------------------------------------------------------------------
    // 11. TAX-RATE-WISE SUMMARY FROM TXN LINES (OUTWARD + INWARD)
    // ------------------------------------------------------------------------
    fun buildTaxRateWiseFromLinesSpec(
        transactions: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val activeIds = transactions
            .filter { !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) && SalesDocTypes.segmentForDocType(it.docType) == "Sales" }
            .map { it.id }.toSet()
        val lines = txnLines.filter { !it.isDeleted && it.txnId in activeIds }
        val grouped = lines.groupBy {
            if (it.taxCategory.equals(GstTaxCategory.TAXABLE.name, ignoreCase = true)) it.taxRateBps else 0
        }.toSortedMap()

        val columns = listOf(
            PdfTableColumn("GST Rate", 14f, PdfCellAlign.CENTER),
            PdfTableColumn("Lines", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Taxable (₹)", 18f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Tax (₹)", 16f, PdfCellAlign.RIGHT)
        )
        val rows = grouped.map { (rateBps, rLines) ->
            val taxable = rLines.sumOf { it.taxablePaise }
            val cgst = rLines.sumOf { it.cgstPaise }
            val sgst = rLines.sumOf { it.sgstPaise }
            val igst = rLines.sumOf { it.igstPaise }
            val cess = rLines.sumOf { it.cessPaise }
            val totTax = cgst + sgst + igst + cess
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(fmtRate(rateBps), bold = true),
                    PdfTableCell("${rLines.size}"),
                    PdfTableCell(fmtAmt(taxable)),
                    PdfTableCell(fmtAmt(cgst)),
                    PdfTableCell(fmtAmt(sgst)),
                    PdfTableCell(fmtAmt(igst)),
                    PdfTableCell(fmtAmt(totTax), bold = true)
                ),
                exportValues = listOf(fmtRate(rateBps), rLines.size, toRupees(taxable), toRupees(cgst), toRupees(sgst), toRupees(igst), toRupees(totTax))
            )
        }
        val totTaxable = lines.sumOf { it.taxablePaise }
        val totCgst = lines.sumOf { it.cgstPaise }
        val totSgst = lines.sumOf { it.sgstPaise }
        val totIgst = lines.sumOf { it.igstPaise }
        val totTax = totCgst + totSgst + totIgst + lines.sumOf { it.cessPaise }

        return ReportPdfDocumentSpec(
            reportId = "tax_rate_summary",
            title = "Tax-Rate-Wise GST Summary",
            periodLabel = periodLabel,
            filtersApplied = "Grouped by GST Slab • ${GstConstants.DISCLAIMER_VERIFY_RULES}",
            kpiBoxes = listOf(
                ReportKpiBox("Slabs Used", "${grouped.size}"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("Total GST", fmtRupee(totTax))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL"), PdfTableCell("${lines.size}"), PdfTableCell(fmtAmt(totTaxable)),
                PdfTableCell(fmtAmt(totCgst)), PdfTableCell(fmtAmt(totSgst)), PdfTableCell(fmtAmt(totIgst)), PdfTableCell(fmtAmt(totTax))
            ),
            footerExportValues = listOf("TOTAL", lines.size, toRupees(totTaxable), toRupees(totCgst), toRupees(totSgst), toRupees(totIgst), toRupees(totTax))
        )
    }
}
