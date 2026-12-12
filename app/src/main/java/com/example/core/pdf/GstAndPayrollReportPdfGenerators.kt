package com.example.core.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.core.database.CompanyEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.IndianNumberToWords
import com.example.core.model.Money
import com.example.core.model.RealTimeStockMetrics
import com.example.core.model.SalesDocTypes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

// ============================================================================
// STAFF, ATTENDANCE & PAYSLIP DATA MODELS (Pure UI/Report DTOs — Integer Paise)
// ============================================================================

enum class AttendanceDayStatus(val code: String, val label: String) {
    PRESENT("P", "Present"),
    ABSENT("A", "Absent"),
    HALF_DAY("H", "Half Day"),
    LEAVE("L", "Leave"),
    WEEK_OFF("W", "Week Off"),
    UNMARKED("-", "Unmarked")
}

data class EmployeeAttendanceRowInput(
    val employeeId: String,
    val employeeName: String,
    val role: String,
    val dailyStatuses: Map<Int, AttendanceDayStatus>, // dayOfMonth (1..31) -> status
    val overtimeHours: Double = 0.0
)

data class SalaryRegisterRowInput(
    val employeeId: String,
    val employeeName: String,
    val role: String,
    val workingDays: Int,
    val presentDays: Double,
    val basicPaise: Long,
    val hraPaise: Long,
    val allowancesPaise: Long,
    val overtimePaise: Long = 0L,
    val pfEmployeePaise: Long = 0L,
    val pfEmployerPaise: Long = 0L,
    val esiEmployeePaise: Long = 0L,
    val esiEmployerPaise: Long = 0L,
    val ptPaise: Long = 0L,
    val advanceDeductionPaise: Long = 0L
) {
    val grossPayPaise: Long get() = basicPaise + hraPaise + allowancesPaise + overtimePaise
    val totalDeductionsPaise: Long get() = pfEmployeePaise + esiEmployeePaise + ptPaise + advanceDeductionPaise
    val netPayPaise: Long get() = (grossPayPaise - totalDeductionsPaise).coerceAtLeast(0L)
}

data class StaffAdvanceLedgerRowInput(
    val dateMs: Long,
    val employeeId: String,
    val employeeName: String,
    val entryType: String, // ADVANCE_GIVEN, SALARY_RECOVERY, CASH_RETURN
    val remarks: String,
    val givenPaise: Long,
    val recoveredPaise: Long
)

data class PayslipDocumentInput(
    val payMonthLabel: String, // e.g. "November 2026"
    val payslipNumber: String,
    val employeeId: String,
    val employeeName: String,
    val role: String,
    val department: String = "Operations",
    val bankName: String = "",
    val bankAccountNo: String = "",
    val bankIfsc: String = "",
    val panOrUan: String = "",
    val workingDays: Int = 26,
    val presentDays: Double = 26.0,
    val leaveDays: Double = 0.0,
    val overtimeHours: Double = 0.0,
    val earnings: List<Pair<String, Long>>, // e.g. ("Basic Salary" to 2500000L)
    val deductions: List<Pair<String, Long>>, // e.g. ("PF (Employee)" to 180000L)
    val paidLeaveDays: Double = leaveDays,
    val unpaidLeaveDays: Double = 0.0,
    val paymentStatus: String = "",
    val paymentMode: String = "",
    val paymentDateStr: String = "",
    val paymentReference: String = "",
    val grossOverridePaise: Long? = null,
    val deductionsOverridePaise: Long? = null,
    val netOverridePaise: Long? = null,
    val fileNameOverride: String = ""
) {
    val grossPayPaise: Long get() = grossOverridePaise ?: earnings.sumOf { it.second }
    val totalDeductionsPaise: Long get() = deductionsOverridePaise ?: deductions.sumOf { it.second }
    val netPayPaise: Long get() = netOverridePaise ?: (grossPayPaise - totalDeductionsPaise).coerceAtLeast(0L)
}

/**
 * Unified Report PDF & Spreadsheet Generators for:
 * - GST & CA Pack (GSTR-1, GSTR-3B, HSN Summary, Tax-Rate Summary, ITC Register, CA Pack Index)
 * - Staff & Payroll (Landscape Attendance Calendar Grid, Salary Register, PF/ESI/PT Summary, Advance Ledger)
 * - Dedicated A4 Payslip Layout (`generatePayslipPdf`)
 */
object GstAndPayrollReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupeesDouble(paise: Long): Double = paise / 100.0

    // =========================================================================
    // GST & CA PACK REPORTS
    // =========================================================================

    // 1. GSTR-1 SECTIONS (Auto-Landscape > 8 cols, grouped B2B / B2CL / B2CS / CDNR)
    fun buildGstr1Spec(
        transactions: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val outward = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                (SalesDocTypes.segmentForDocType(it.docType) == "Sales" || it.docType == SalesDocTypes.CREDIT_NOTE || it.docType == SalesDocTypes.DEBIT_NOTE)
        }.sortedBy { it.txnDate }

        val columns = listOf(
            PdfTableColumn("Section", 8f, PdfCellAlign.CENTER),
            PdfTableColumn("Date", 9f, PdfCellAlign.LEFT),
            PdfTableColumn("Invoice No", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Recipient Name", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("GSTIN", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("POS", 6f, PdfCellAlign.CENTER),
            PdfTableColumn("Taxable (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total (₹)", 10f, PdfCellAlign.RIGHT)
        )

        fun sectionFor(t: TxnEntity): String = when {
            t.docType == SalesDocTypes.CREDIT_NOTE || t.docType == SalesDocTypes.DEBIT_NOTE -> "CDNR"
            t.partyGstin.isNotBlank() || t.classification.equals("B2B", ignoreCase = true) -> "B2B"
            t.classification.equals("B2CL", ignoreCase = true) -> "B2CL"
            else -> "B2CS"
        }

        val order = listOf("B2B", "B2CL", "B2CS", "CDNR")
        val grouped = outward.groupBy { sectionFor(it) }
        val rows = ArrayList<ReportDataRow>()

        order.forEach { sec ->
            val list = grouped[sec].orEmpty()
            if (list.isEmpty()) return@forEach
            list.forEach { d ->
                val dStr = dateFmt.format(Date(d.txnDate))
                val pos = d.placeOfSupplyStateCode.ifBlank { "27" }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(sec, bold = true),
                            PdfTableCell(dStr),
                            PdfTableCell(d.docNumber, bold = true),
                            PdfTableCell(d.partyName.ifBlank { "Cash Customer" }),
                            PdfTableCell(d.partyGstin.ifBlank { "URD" }),
                            PdfTableCell(pos),
                            PdfTableCell(fmtAmt(d.taxableSubtotalPaise)),
                            PdfTableCell(fmtAmt(d.cgstTotalPaise)),
                            PdfTableCell(fmtAmt(d.sgstTotalPaise)),
                            PdfTableCell(fmtAmt(d.igstTotalPaise)),
                            PdfTableCell(fmtAmt(d.grandTotalPaise), bold = true)
                        ),
                        exportValues = listOf(sec, dStr, d.docNumber, d.partyName, d.partyGstin.ifBlank { "URD" }, pos, toRupeesDouble(d.taxableSubtotalPaise), toRupeesDouble(d.cgstTotalPaise), toRupeesDouble(d.sgstTotalPaise), toRupeesDouble(d.igstTotalPaise), toRupeesDouble(d.grandTotalPaise))
                    )
                )
            }
            rows.add(
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell("Subtotal"), PdfTableCell(sec), PdfTableCell("${list.size} docs"),
                        PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                        PdfTableCell(fmtAmt(list.sumOf { it.taxableSubtotalPaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.cgstTotalPaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.sgstTotalPaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.igstTotalPaise })),
                        PdfTableCell(fmtAmt(list.sumOf { it.grandTotalPaise }))
                    ),
                    exportValues = listOf("Subtotal", sec, "${list.size} docs", "", "", "", toRupeesDouble(list.sumOf { it.taxableSubtotalPaise }), toRupeesDouble(list.sumOf { it.cgstTotalPaise }), toRupeesDouble(list.sumOf { it.sgstTotalPaise }), toRupeesDouble(list.sumOf { it.igstTotalPaise }), toRupeesDouble(list.sumOf { it.grandTotalPaise })),
                    style = PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true)
                )
            )
        }

        val totTaxable = outward.sumOf { it.taxableSubtotalPaise }
        val totCgst = outward.sumOf { it.cgstTotalPaise }
        val totSgst = outward.sumOf { it.sgstTotalPaise }
        val totIgst = outward.sumOf { it.igstTotalPaise }
        val totGrand = outward.sumOf { it.grandTotalPaise }

        return ReportPdfDocumentSpec(
            reportId = "gstr1",
            title = "GSTR-1 Outward Supplies",
            periodLabel = periodLabel,
            filtersApplied = "B2B • B2CL • B2CS • Credit/Debit Notes",
            kpiBoxes = listOf(
                ReportKpiBox("Total Invoices", "${outward.size}"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("CGST + SGST", fmtRupee(totCgst + totSgst)),
                ReportKpiBox("IGST", fmtRupee(totIgst))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true), PdfTableCell("${outward.size}", bold = true),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable), bold = true),
                PdfTableCell(fmtAmt(totCgst), bold = true),
                PdfTableCell(fmtAmt(totSgst), bold = true),
                PdfTableCell(fmtAmt(totIgst), bold = true),
                PdfTableCell(fmtAmt(totGrand), bold = true)
            ),
            footerExportValues = listOf("TOTAL", outward.size, "", "", "", "", toRupeesDouble(totTaxable), toRupeesDouble(totCgst), toRupeesDouble(totSgst), toRupeesDouble(totIgst), toRupeesDouble(totGrand)),
            emptyMessage = "No outward taxable supplies for GSTR-1 in $periodLabel.",
            fileNameBase = "GSTR-1-Report"
        )
    }

    // 2. GSTR-3B SUMMARY
    fun buildGstr3bSpec(
        transactions: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val active = transactions.filter { !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) }
        val sales = active.filter { SalesDocTypes.segmentForDocType(it.docType) == "Sales" }
        val purchases = active.filter { SalesDocTypes.segmentForDocType(it.docType) == "Purchases" }

        val outTaxable = sales.sumOf { it.taxableSubtotalPaise }
        val outCgst = sales.sumOf { it.cgstTotalPaise }
        val outSgst = sales.sumOf { it.sgstTotalPaise }
        val outIgst = sales.sumOf { it.igstTotalPaise }
        val outCess = sales.sumOf { it.cessTotalPaise }

        val itcCgst = purchases.sumOf { it.cgstTotalPaise }
        val itcSgst = purchases.sumOf { it.sgstTotalPaise }
        val itcIgst = purchases.sumOf { it.igstTotalPaise }
        val itcCess = purchases.sumOf { it.cessTotalPaise }

        val netCgst = (outCgst - itcCgst).coerceAtLeast(0L)
        val netSgst = (outSgst - itcSgst).coerceAtLeast(0L)
        val netIgst = (outIgst - itcIgst).coerceAtLeast(0L)
        val netCess = (outCess - itcCess).coerceAtLeast(0L)
        val netPayable = netCgst + netSgst + netIgst + netCess

        val columns = listOf(
            PdfTableColumn("Table / Nature of Supplies", 36f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cess (₹)", 11f, PdfCellAlign.RIGHT)
        )
        val rows = listOf(
            ReportDataRow(listOf(PdfTableCell("3.1(a) Outward Taxable Supplies"), PdfTableCell(fmtAmt(outTaxable)), PdfTableCell(fmtAmt(outIgst)), PdfTableCell(fmtAmt(outCgst)), PdfTableCell(fmtAmt(outSgst)), PdfTableCell(fmtAmt(outCess))), listOf("3.1(a) Outward Taxable Supplies", toRupeesDouble(outTaxable), toRupeesDouble(outIgst), toRupeesDouble(outCgst), toRupeesDouble(outSgst), toRupeesDouble(outCess))),
            ReportDataRow(listOf(PdfTableCell("4(A) Eligible Input Tax Credit (ITC)"), PdfTableCell(fmtAmt(purchases.sumOf { it.taxableSubtotalPaise })), PdfTableCell(fmtAmt(itcIgst)), PdfTableCell(fmtAmt(itcCgst)), PdfTableCell(fmtAmt(itcSgst)), PdfTableCell(fmtAmt(itcCess))), listOf("4(A) Eligible Input Tax Credit (ITC)", toRupeesDouble(purchases.sumOf { it.taxableSubtotalPaise }), toRupeesDouble(itcIgst), toRupeesDouble(itcCgst), toRupeesDouble(itcSgst), toRupeesDouble(itcCess))),
            ReportDataRow(listOf(PdfTableCell("6.1 Net Tax Payable in Cash"), PdfTableCell("-"), PdfTableCell(fmtAmt(netIgst)), PdfTableCell(fmtAmt(netCgst)), PdfTableCell(fmtAmt(netSgst)), PdfTableCell(fmtAmt(netCess))), listOf("6.1 Net Tax Payable in Cash", 0.0, toRupeesDouble(netIgst), toRupeesDouble(netCgst), toRupeesDouble(netSgst), toRupeesDouble(netCess)), PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true))
        )

        return ReportPdfDocumentSpec(
            reportId = "gstr3b",
            title = "GSTR-3B Monthly Summary",
            periodLabel = periodLabel,
            filtersApplied = "Outward Liability vs Eligible ITC",
            kpiBoxes = listOf(
                ReportKpiBox("Outward Tax", fmtRupee(outCgst + outSgst + outIgst + outCess)),
                ReportKpiBox("Eligible ITC", fmtRupee(itcCgst + itcSgst + itcIgst + itcCess), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Net Cash Payable", fmtRupee(netPayable), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("NET GST LIABILITY", bold = true),
                PdfTableCell(fmtAmt(outTaxable), bold = true),
                PdfTableCell(fmtAmt(netIgst), bold = true),
                PdfTableCell(fmtAmt(netCgst), bold = true),
                PdfTableCell(fmtAmt(netSgst), bold = true),
                PdfTableCell(fmtAmt(netCess), bold = true)
            ),
            footerExportValues = listOf("NET GST LIABILITY", toRupeesDouble(outTaxable), toRupeesDouble(netIgst), toRupeesDouble(netCgst), toRupeesDouble(netSgst), toRupeesDouble(netCess)),
            fileNameBase = "GSTR-3B-Summary"
        )
    }

    // 3. HSN / SAC SUMMARY (>8 cols => Auto-Landscape!)
    fun buildHsnSummarySpec(
        taxLines: List<TxnTaxLineEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val active = taxLines.filter { !it.isDeleted }
        val grouped = active.groupBy { (it.hsnSacCode.ifBlank { "NA" }) to it.taxRateBps }
            .entries.sortedBy { it.key.first }

        val columns = listOf(
            PdfTableColumn("HSN / SAC", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Description", 19f, PdfCellAlign.LEFT),
            PdfTableColumn("UQC", 7f, PdfCellAlign.CENTER),
            PdfTableColumn("Qty", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Rate %", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Taxable (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Tax (₹)", 11f, PdfCellAlign.RIGHT)
        )

        val rows = grouped.map { (key, list) ->
            val (hsn, rateBps) = key
            val desc = list.firstOrNull { it.description.isNotBlank() }?.description ?: "Goods / Services"
            val uqc = list.firstOrNull { it.uqc.isNotBlank() }?.uqc ?: "PCS"
            val qty = list.sumOf { it.totalQty }
            val taxable = list.sumOf { it.taxablePaise }
            val cgst = list.sumOf { it.cgstPaise }
            val sgst = list.sumOf { it.sgstPaise }
            val igst = list.sumOf { it.igstPaise }
            val totTax = list.sumOf { it.totalTaxPaise }
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(hsn, bold = true), PdfTableCell(desc), PdfTableCell(uqc),
                    PdfTableCell("$qty"), PdfTableCell("%.1f%%".format(Locale.US, rateBps / 100.0)),
                    PdfTableCell(fmtAmt(taxable)), PdfTableCell(fmtAmt(cgst)), PdfTableCell(fmtAmt(sgst)),
                    PdfTableCell(fmtAmt(igst)), PdfTableCell(fmtAmt(totTax), bold = true)
                ),
                exportValues = listOf(hsn, desc, uqc, qty, rateBps / 100.0, toRupeesDouble(taxable), toRupeesDouble(cgst), toRupeesDouble(sgst), toRupeesDouble(igst), toRupeesDouble(totTax))
            )
        }

        val totTaxable = active.sumOf { it.taxablePaise }
        val totCgst = active.sumOf { it.cgstPaise }
        val totSgst = active.sumOf { it.sgstPaise }
        val totIgst = active.sumOf { it.igstPaise }
        val totTax = active.sumOf { it.totalTaxPaise }

        return ReportPdfDocumentSpec(
            reportId = "hsn_summary",
            title = "HSN / SAC Wise Summary",
            periodLabel = periodLabel,
            filtersApplied = "${grouped.size} HSN/Rate Buckets",
            kpiBoxes = listOf(
                ReportKpiBox("Unique HSNs", "${grouped.map { it.key.first }.distinct().size}"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("CGST + SGST", fmtRupee(totCgst + totSgst)),
                ReportKpiBox("Total Tax", fmtRupee(totTax))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true), PdfTableCell("${grouped.size} Rows", bold = true),
                PdfTableCell(""), PdfTableCell("${active.sumOf { it.totalQty }}", bold = true), PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable), bold = true), PdfTableCell(fmtAmt(totCgst), bold = true),
                PdfTableCell(fmtAmt(totSgst), bold = true), PdfTableCell(fmtAmt(totIgst), bold = true),
                PdfTableCell(fmtAmt(totTax), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${grouped.size} Rows", "", active.sumOf { it.totalQty }, "", toRupeesDouble(totTaxable), toRupeesDouble(totCgst), toRupeesDouble(totSgst), toRupeesDouble(totIgst), toRupeesDouble(totTax)),
            emptyMessage = "No HSN/SAC tax lines recorded for $periodLabel.",
            fileNameBase = "HSN-Summary"
        )
    }

    // 4. TAX-RATE-WISE SUMMARY
    fun buildTaxRateWiseSummarySpec(
        taxLines: List<TxnTaxLineEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val active = taxLines.filter { !it.isDeleted }
        val grouped = active.groupBy { it.taxRateBps }.toSortedMap()

        val columns = listOf(
            PdfTableColumn("GST Slab", 18f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable Value (₹)", 20f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST (₹)", 15f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total GST (₹)", 17f, PdfCellAlign.RIGHT)
        )

        val rows = grouped.map { (bps, list) ->
            val slabName = "GST ${"%.2f".format(Locale.US, bps / 100.0).removeSuffix(".00")}%"
            val taxable = list.sumOf { it.taxablePaise }
            val cgst = list.sumOf { it.cgstPaise }
            val sgst = list.sumOf { it.sgstPaise }
            val igst = list.sumOf { it.igstPaise }
            val tot = list.sumOf { it.totalTaxPaise }
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(slabName, bold = true),
                    PdfTableCell(fmtAmt(taxable)), PdfTableCell(fmtAmt(cgst)),
                    PdfTableCell(fmtAmt(sgst)), PdfTableCell(fmtAmt(igst)),
                    PdfTableCell(fmtAmt(tot), bold = true)
                ),
                exportValues = listOf(slabName, toRupeesDouble(taxable), toRupeesDouble(cgst), toRupeesDouble(sgst), toRupeesDouble(igst), toRupeesDouble(tot))
            )
        }

        val totTaxable = active.sumOf { it.taxablePaise }
        val totCgst = active.sumOf { it.cgstPaise }
        val totSgst = active.sumOf { it.sgstPaise }
        val totIgst = active.sumOf { it.igstPaise }
        val totTax = active.sumOf { it.totalTaxPaise }

        return ReportPdfDocumentSpec(
            reportId = "tax_rate_summary",
            title = "Tax-Rate-Wise Summary",
            periodLabel = periodLabel,
            filtersApplied = "Grouped by GST Slab (0% to 40%)",
            kpiBoxes = listOf(
                ReportKpiBox("Active Slabs", "${grouped.size}"),
                ReportKpiBox("Taxable Value", fmtRupee(totTaxable)),
                ReportKpiBox("Total GST", fmtRupee(totTax))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell(fmtAmt(totTaxable), bold = true),
                PdfTableCell(fmtAmt(totCgst), bold = true),
                PdfTableCell(fmtAmt(totSgst), bold = true),
                PdfTableCell(fmtAmt(totIgst), bold = true),
                PdfTableCell(fmtAmt(totTax), bold = true)
            ),
            footerExportValues = listOf("TOTAL", toRupeesDouble(totTaxable), toRupeesDouble(totCgst), toRupeesDouble(totSgst), toRupeesDouble(totIgst), toRupeesDouble(totTax)),
            emptyMessage = "No GST tax-rate entries found for $periodLabel.",
            fileNameBase = "Tax-Rate-Summary"
        )
    }

    // 5. ITC REGISTER (Auto-Landscape > 8 cols)
    fun buildItcRegisterSpec(
        transactions: List<TxnEntity>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val purchases = transactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                SalesDocTypes.segmentForDocType(it.docType) == "Purchases"
        }.sortedBy { it.txnDate }

        val columns = listOf(
            PdfTableColumn("Date", 10f, PdfCellAlign.LEFT),
            PdfTableColumn("Bill No", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Supplier Name", 19f, PdfCellAlign.LEFT),
            PdfTableColumn("Supplier GSTIN", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Taxable (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("CGST ITC", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("SGST ITC", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("IGST ITC", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total ITC (₹)", 9f, PdfCellAlign.RIGHT)
        )

        val rows = purchases.map { d ->
            val dStr = dateFmt.format(Date(d.txnDate))
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr), PdfTableCell(d.docNumber, bold = true),
                    PdfTableCell(d.partyName.ifBlank { "Supplier" }), PdfTableCell(d.partyGstin.ifBlank { "URD" }),
                    PdfTableCell(fmtAmt(d.taxableSubtotalPaise)), PdfTableCell(fmtAmt(d.cgstTotalPaise)),
                    PdfTableCell(fmtAmt(d.sgstTotalPaise)), PdfTableCell(fmtAmt(d.igstTotalPaise)),
                    PdfTableCell(fmtAmt(d.totalTaxPaise), bold = true)
                ),
                exportValues = listOf(dStr, d.docNumber, d.partyName, d.partyGstin.ifBlank { "URD" }, toRupeesDouble(d.taxableSubtotalPaise), toRupeesDouble(d.cgstTotalPaise), toRupeesDouble(d.sgstTotalPaise), toRupeesDouble(d.igstTotalPaise), toRupeesDouble(d.totalTaxPaise))
            )
        }

        val totTaxable = purchases.sumOf { it.taxableSubtotalPaise }
        val totCgst = purchases.sumOf { it.cgstTotalPaise }
        val totSgst = purchases.sumOf { it.sgstTotalPaise }
        val totIgst = purchases.sumOf { it.igstTotalPaise }
        val totItc = purchases.sumOf { it.totalTaxPaise }

        return ReportPdfDocumentSpec(
            reportId = "itc_register",
            title = "Input Tax Credit (ITC) Register",
            periodLabel = periodLabel,
            filtersApplied = "Purchase Bills Eligible for GST Credit",
            kpiBoxes = listOf(
                ReportKpiBox("Purchase Bills", "${purchases.size}"),
                ReportKpiBox("Taxable Purchases", fmtRupee(totTaxable)),
                ReportKpiBox("CGST + SGST ITC", fmtRupee(totCgst + totSgst)),
                ReportKpiBox("Total Eligible ITC", fmtRupee(totItc), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL ITC", bold = true), PdfTableCell("${purchases.size}", bold = true),
                PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totTaxable), bold = true), PdfTableCell(fmtAmt(totCgst), bold = true),
                PdfTableCell(fmtAmt(totSgst), bold = true), PdfTableCell(fmtAmt(totIgst), bold = true),
                PdfTableCell(fmtAmt(totItc), bold = true)
            ),
            footerExportValues = listOf("TOTAL ITC", purchases.size, "", "", toRupeesDouble(totTaxable), toRupeesDouble(totCgst), toRupeesDouble(totSgst), toRupeesDouble(totIgst), toRupeesDouble(totItc)),
            emptyMessage = "No eligible ITC purchase bills for $periodLabel.",
            fileNameBase = "ITC-Register"
        )
    }

    // 6. CA PACK INDEX & EXECUTIVE SUMMARIES
    fun buildCaPackSpec(
        transactions: List<TxnEntity>,
        parties: List<PartyEntity>,
        stockMetrics: RealTimeStockMetrics,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val active = transactions.filter { !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) }
        val sales = active.filter { SalesDocTypes.segmentForDocType(it.docType) == "Sales" }
        val purchases = active.filter { SalesDocTypes.segmentForDocType(it.docType) == "Purchases" }
        val totalSales = sales.sumOf { it.grandTotalPaise }
        val totalPurchases = purchases.sumOf { it.grandTotalPaise }
        val outGst = sales.sumOf { it.totalTaxPaise }
        val inGst = purchases.sumOf { it.totalTaxPaise }
        val netGst = (outGst - inGst).coerceAtLeast(0L)
        val receivables = parties.filter { !it.isDeleted && it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise }
        val payables = parties.filter { !it.isDeleted && it.currentBalancePaise < 0L }.sumOf { abs(it.currentBalancePaise) }

        val columns = listOf(
            PdfTableColumn("Sec", 8f, PdfCellAlign.CENTER),
            PdfTableColumn("CA Pack Schedule / Report", 36f, PdfCellAlign.LEFT),
            PdfTableColumn("Records", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Key Figure (₹)", 22f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 20f, PdfCellAlign.CENTER)
        )
        val rows = listOf(
            ReportDataRow(listOf(PdfTableCell("01"), PdfTableCell("GSTR-1 Outward Supplies Register", bold = true), PdfTableCell("${sales.size} bills"), PdfTableCell(fmtAmt(totalSales)), PdfTableCell("Ready for Filing")), listOf("01", "GSTR-1 Outward Supplies", sales.size, toRupeesDouble(totalSales), "Ready")),
            ReportDataRow(listOf(PdfTableCell("02"), PdfTableCell("GSTR-3B Monthly Tax & ITC Summary", bold = true), PdfTableCell("${active.size} txns"), PdfTableCell(fmtAmt(netGst)), PdfTableCell("Net Payable")), listOf("02", "GSTR-3B Summary", active.size, toRupeesDouble(netGst), "Net Payable")),
            ReportDataRow(listOf(PdfTableCell("03"), PdfTableCell("Purchase & Input Tax Credit (ITC) Register", bold = true), PdfTableCell("${purchases.size} bills"), PdfTableCell(fmtAmt(inGst)), PdfTableCell("ITC Available")), listOf("03", "ITC Register", purchases.size, toRupeesDouble(inGst), "ITC Available")),
            ReportDataRow(listOf(PdfTableCell("04"), PdfTableCell("Closing Stock Valuation at Cost", bold = true), PdfTableCell("${stockMetrics.totalProductCount} SKUs"), PdfTableCell(fmtAmt(stockMetrics.totalStockValue.paise)), PdfTableCell("Verified")), listOf("04", "Closing Stock Valuation", stockMetrics.totalProductCount, toRupeesDouble(stockMetrics.totalStockValue.paise), "Verified")),
            ReportDataRow(listOf(PdfTableCell("05"), PdfTableCell("Sundry Debtors (Receivables Aging)", bold = true), PdfTableCell("${parties.count { !it.isDeleted && it.currentBalancePaise > 0L }} parties"), PdfTableCell(fmtAmt(receivables)), PdfTableCell("To Collect")), listOf("05", "Sundry Debtors", parties.count { !it.isDeleted && it.currentBalancePaise > 0L }, toRupeesDouble(receivables), "To Collect")),
            ReportDataRow(listOf(PdfTableCell("06"), PdfTableCell("Sundry Creditors (Payables Aging)", bold = true), PdfTableCell("${parties.count { !it.isDeleted && it.currentBalancePaise < 0L }} parties"), PdfTableCell(fmtAmt(payables)), PdfTableCell("To Pay")), listOf("06", "Sundry Creditors", parties.count { !it.isDeleted && it.currentBalancePaise < 0L }, toRupeesDouble(payables), "To Pay"))
        )

        return ReportPdfDocumentSpec(
            reportId = "itr_summary",
            title = "CA Pack Index & Tax Summary",
            periodLabel = periodLabel,
            filtersApplied = "Complete Offline Audit & ITR Turnover Pack",
            kpiBoxes = listOf(
                ReportKpiBox("Gross Turnover", fmtRupee(totalSales), "${sales.size} sales bills"),
                ReportKpiBox("Total Purchases", fmtRupee(totalPurchases), "${purchases.size} bills"),
                ReportKpiBox("Net GST Liability", fmtRupee(netGst), "ITC: ${fmtRupee(inGst)}"),
                ReportKpiBox("Closing Stock", fmtRupee(stockMetrics.totalStockValue.paise))
            ),
            columns = columns,
            rows = rows,
            notesFooter = "Presumptive Tax u/s 44AD Reference: Digital/Bank Turnover is eligible for 6% presumptive rate and Cash Turnover for 8%. Verify final computation with your Chartered Accountant.",
            fileNameBase = "CA-Pack-Summary"
        )
    }

    // =========================================================================
    // STAFF & PAYROLL REPORTS
    // =========================================================================

    // 7. ATTENDANCE SHEET — LANDSCAPE CALENDAR GRID (Colour-coded P/A/H/L/W)
    fun buildAttendanceSheetSpec(
        rowsInput: List<EmployeeAttendanceRowInput>,
        daysInMonth: Int,
        monthLabel: String
    ): ReportPdfDocumentSpec {
        val safeDays = daysInMonth.coerceIn(28, 31)
        val cols = ArrayList<PdfTableColumn>()
        cols.add(PdfTableColumn("Employee", 18f, PdfCellAlign.LEFT))
        for (d in 1..safeDays) {
            cols.add(PdfTableColumn("$d", 2.1f, PdfCellAlign.CENTER))
        }
        cols.add(PdfTableColumn("P", 4.5f, PdfCellAlign.RIGHT))
        cols.add(PdfTableColumn("A", 4.5f, PdfCellAlign.RIGHT))
        cols.add(PdfTableColumn("H", 4.5f, PdfCellAlign.RIGHT))
        cols.add(PdfTableColumn("L", 4.5f, PdfCellAlign.RIGHT))
        cols.add(PdfTableColumn("OT(h)", 5f, PdfCellAlign.RIGHT))

        val dataRows = rowsInput.map { emp ->
            val pCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.PRESENT }
            val aCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.ABSENT }
            val hCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.HALF_DAY }
            val lCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.LEAVE }
            val cells = ArrayList<PdfTableCell>()
            val exports = ArrayList<Any?>()
            cells.add(PdfTableCell(emp.employeeName, subText = emp.role, bold = true))
            exports.add(emp.employeeName)
            for (d in 1..safeDays) {
                val st = emp.dailyStatuses[d] ?: AttendanceDayStatus.UNMARKED
                cells.add(PdfTableCell(st.code))
                exports.add(st.code)
            }
            cells.add(PdfTableCell("$pCount", bold = true))
            cells.add(PdfTableCell("$aCount"))
            cells.add(PdfTableCell("$hCount"))
            cells.add(PdfTableCell("$lCount"))
            cells.add(PdfTableCell("%.1f".format(Locale.US, emp.overtimeHours)))
            exports.addAll(listOf(pCount, aCount, hCount, lCount, emp.overtimeHours))
            ReportDataRow(cells, exports)
        }

        return ReportPdfDocumentSpec(
            reportId = "attendance_sheet",
            title = "Monthly Attendance Sheet",
            periodLabel = monthLabel,
            filtersApplied = "${rowsInput.size} Staff • Calendar Grid (1–$safeDays)",
            columns = cols,
            rows = dataRows,
            forceLandscape = true,
            fileNameBase = "Attendance-Sheet_$monthLabel"
        )
    }

    /**
     * Renders the dedicated **Landscape A4 Colour-Coded Attendance Calendar Grid** PDF with crisp
     * colour pills for P (Present), A (Absent), H (Half Day), L (Leave), W (Week Off) and totals.
     */
    fun generateAttendanceCalendarPdf(
        context: Context,
        company: CompanyEntity?,
        employees: List<EmployeeAttendanceRowInput>,
        daysInMonth: Int = 30,
        monthLabel: String = "Nov 2026",
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val startNs = System.nanoTime()
        val safeDays = daysInMonth.coerceIn(28, 31)
        val firmName = company?.businessName?.ifBlank { "Vanijya Business" } ?: "Vanijya Business"
        val builder = VanijyaPdfDocumentBuilder(
            context = context,
            accentColor = printSettings.effectiveAccentColor(),
            showVanijyaFooter = printSettings.showVanijyaFooter,
            footerLeftText = firmName,
            pageWidthPt = VanijyaPdfConstants.A4_LANDSCAPE_WIDTH_PT,
            pageHeightPt = VanijyaPdfConstants.A4_LANDSCAPE_HEIGHT_PT,
            marginPt = 24f,
            fontScale = printSettings.fontSize.scale,
            blackAndWhite = printSettings.blackAndWhitePrint
        )
        val logoBitmap = if (printSettings.showLogo) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.logoUri.orEmpty(), 160)
        } else null

        try {
            VanijyaReportPdfEngine.drawReportHeaderAndMeta(
                builder = builder,
                company = company,
                logoBitmap = logoBitmap,
                reportTitle = "Attendance Calendar Sheet",
                periodLabel = monthLabel,
                filtersApplied = "${employees.size} Staff • Legend: P=Present, A=Absent, H=Half-Day, L=Leave, W=Week-Off",
                generatedAtMs = System.currentTimeMillis()
            )

            val totalP = employees.sumOf { e -> e.dailyStatuses.values.count { it == AttendanceDayStatus.PRESENT } }
            val totalA = employees.sumOf { e -> e.dailyStatuses.values.count { it == AttendanceDayStatus.ABSENT } }
            val totalH = employees.sumOf { e -> e.dailyStatuses.values.count { it == AttendanceDayStatus.HALF_DAY } }
            val totalOt = employees.sumOf { it.overtimeHours }
            VanijyaReportPdfEngine.drawSummaryStrip(
                builder,
                listOf(
                    ReportKpiBox("Total Staff", "${employees.size}"),
                    ReportKpiBox("Total Present Days", "$totalP", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                    ReportKpiBox("Absents / Half-Days", "$totalA A  •  $totalH H", valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                    ReportKpiBox("Total Overtime", "%.1f hrs".format(Locale.US, totalOt))
                )
            )

            if (employees.isEmpty()) {
                builder.drawBorderedSection(heightPt = 38f, fillColor = VanijyaPdfConstants.COLOR_ZEBRA_ROW) { topY, leftX, widthPt, _ ->
                    builder.drawTextInBox("No staff attendance records for $monthLabel.", leftX + 10f, topY + 12f, widthPt - 20f, 8.2f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, align = PdfCellAlign.CENTER)
                }
            } else {
                val nameColW = 122f
                val summaryColW = 24f // P, A, H, L, OT => 5 * 24 = 120f
                val dayColW = (builder.contentWidth - nameColW - summaryColW * 5f) / safeDays
                val headerH = 20f
                val rowH = 22f

                fun statusBg(st: AttendanceDayStatus): Int? = if (builder.blackAndWhite) null else when (st) {
                    AttendanceDayStatus.PRESENT -> Color.rgb(220, 248, 232)
                    AttendanceDayStatus.ABSENT -> Color.rgb(253, 226, 226)
                    AttendanceDayStatus.HALF_DAY -> Color.rgb(254, 243, 212)
                    AttendanceDayStatus.LEAVE -> Color.rgb(222, 236, 255)
                    AttendanceDayStatus.WEEK_OFF -> Color.rgb(238, 241, 246)
                    AttendanceDayStatus.UNMARKED -> null
                }

                fun statusFg(st: AttendanceDayStatus): Int = if (builder.blackAndWhite) Color.rgb(20, 20, 20) else when (st) {
                    AttendanceDayStatus.PRESENT -> VanijyaPdfConstants.COLOR_SUCCESS_GREEN
                    AttendanceDayStatus.ABSENT -> VanijyaPdfConstants.COLOR_ALERT_RED
                    AttendanceDayStatus.HALF_DAY -> VanijyaPdfConstants.COLOR_AMBER_PARTIAL
                    AttendanceDayStatus.LEAVE -> Color.rgb(26, 86, 180)
                    AttendanceDayStatus.WEEK_OFF -> VanijyaPdfConstants.COLOR_TEXT_SECONDARY
                    AttendanceDayStatus.UNMARKED -> VanijyaPdfConstants.COLOR_BORDER_LIGHT
                }

                fun drawGridHeader() {
                    val topY = builder.cursorY
                    val leftX = builder.marginLeft
                    builder.recordTextForAudit("Employee")
                    builder.addDrawCommand { canvas ->
                        if (!builder.blackAndWhite) {
                            val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = builder.effectiveAccentColor; style = Paint.Style.FILL }
                            canvas.drawRect(leftX, topY, leftX + builder.contentWidth, topY + headerH, bgP)
                        }
                        val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (builder.blackAndWhite) Color.rgb(20, 20, 20) else Color.WHITE
                            textSize = 6.6f
                            typeface = builder.fonts.latinBold
                            textAlign = Paint.Align.CENTER
                        }
                        val leftTxtP = Paint(txtP).apply { textAlign = Paint.Align.LEFT }
                        canvas.drawText("Employee / Role", leftX + 4f, topY + 13f, leftTxtP)
                        var x = leftX + nameColW
                        for (d in 1..safeDays) {
                            canvas.drawText("$d", x + dayColW / 2f, topY + 13f, txtP)
                            x += dayColW
                        }
                        listOf("P", "A", "H", "L", "OT").forEach { lbl ->
                            canvas.drawText(lbl, x + summaryColW / 2f, topY + 13f, txtP)
                            x += summaryColW
                        }
                        canvas.drawRect(leftX, topY, leftX + builder.contentWidth, topY + headerH, if (builder.blackAndWhite) builder.strongBorderPaint else builder.borderPaint)
                    }
                    builder.advanceY(headerH)
                }

                drawGridHeader()
                employees.forEach { emp ->
                    if (builder.remainingHeight < rowH) {
                        builder.startNewPage()
                        drawGridHeader()
                    }
                    val topY = builder.cursorY
                    val leftX = builder.marginLeft
                    val pCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.PRESENT }
                    val aCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.ABSENT }
                    val hCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.HALF_DAY }
                    val lCount = emp.dailyStatuses.values.count { it == AttendanceDayStatus.LEAVE }

                    builder.recordTextForAudit(emp.employeeName)
                    builder.drawTextInBox(emp.employeeName.take(22), leftX + 4f, topY + 3f, nameColW - 6f, 6.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                    builder.drawTextInBox(emp.role.take(22), leftX + 4f, topY + 12f, nameColW - 6f, 5.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)

                    builder.addDrawCommand { canvas ->
                        var x = leftX + nameColW
                        val cellP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = 6.4f
                            typeface = builder.fonts.latinBold
                            textAlign = Paint.Align.CENTER
                        }
                        for (d in 1..safeDays) {
                            val st = emp.dailyStatuses[d] ?: AttendanceDayStatus.UNMARKED
                            statusBg(st)?.let { bg ->
                                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg; style = Paint.Style.FILL }
                                canvas.drawRect(x + 0.5f, topY + 0.5f, x + dayColW - 0.5f, topY + rowH - 0.5f, fp)
                            }
                            cellP.color = statusFg(st)
                            canvas.drawText(st.code, x + dayColW / 2f, topY + 13.5f, cellP)
                            canvas.drawLine(x, topY, x, topY + rowH, builder.borderPaint)
                            x += dayColW
                        }
                        val sumVals = listOf("$pCount", "$aCount", "$hCount", "$lCount", "%.0f".format(Locale.US, emp.overtimeHours))
                        cellP.color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY
                        sumVals.forEach { v ->
                            canvas.drawLine(x, topY, x, topY + rowH, builder.borderPaint)
                            canvas.drawText(v, x + summaryColW / 2f, topY + 13.5f, cellP)
                            x += summaryColW
                        }
                        canvas.drawRect(leftX, topY, leftX + builder.contentWidth, topY + rowH, builder.borderPaint)
                    }
                    builder.advanceY(rowH)
                }
            }

            val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, "Attendance-Sheet.pdf")
            val result = builder.writeToFile(outFile)
            return result.copy(generationTimeMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L))
        } finally {
            logoBitmap?.takeIf { !it.isRecycled }?.recycle()
        }
    }

    // 8. SALARY REGISTER (11 columns => Auto-Landscape A4!)
    fun buildSalaryRegisterSpec(
        rowsInput: List<SalaryRegisterRowInput>,
        monthLabel: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Emp ID", 7f, PdfCellAlign.LEFT),
            PdfTableColumn("Employee Name", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Days", 6f, PdfCellAlign.RIGHT),
            PdfTableColumn("Basic (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("HRA (₹)", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Allow+OT", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Gross (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("PF (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("ESI+PT", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Advance", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Net Pay (₹)", 12f, PdfCellAlign.RIGHT)
        )

        val rows = rowsInput.map { r ->
            val allowOt = r.allowancesPaise + r.overtimePaise
            val esiPt = r.esiEmployeePaise + r.ptPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.employeeId),
                    PdfTableCell(r.employeeName, subText = r.role, bold = true),
                    PdfTableCell("%.1f/%d".format(Locale.US, r.presentDays, r.workingDays)),
                    PdfTableCell(fmtAmt(r.basicPaise)),
                    PdfTableCell(fmtAmt(r.hraPaise)),
                    PdfTableCell(fmtAmt(allowOt)),
                    PdfTableCell(fmtAmt(r.grossPayPaise), bold = true),
                    PdfTableCell(fmtAmt(r.pfEmployeePaise)),
                    PdfTableCell(fmtAmt(esiPt)),
                    PdfTableCell(fmtAmt(r.advanceDeductionPaise)),
                    PdfTableCell(fmtAmt(r.netPayPaise), bold = true, textColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
                ),
                exportValues = listOf(r.employeeId, r.employeeName, r.presentDays, toRupeesDouble(r.basicPaise), toRupeesDouble(r.hraPaise), toRupeesDouble(allowOt), toRupeesDouble(r.grossPayPaise), toRupeesDouble(r.pfEmployeePaise), toRupeesDouble(esiPt), toRupeesDouble(r.advanceDeductionPaise), toRupeesDouble(r.netPayPaise))
            )
        }

        val totBasic = rowsInput.sumOf { it.basicPaise }
        val totHra = rowsInput.sumOf { it.hraPaise }
        val totAllow = rowsInput.sumOf { it.allowancesPaise + it.overtimePaise }
        val totGross = rowsInput.sumOf { it.grossPayPaise }
        val totPf = rowsInput.sumOf { it.pfEmployeePaise }
        val totEsiPt = rowsInput.sumOf { it.esiEmployeePaise + it.ptPaise }
        val totAdv = rowsInput.sumOf { it.advanceDeductionPaise }
        val totNet = rowsInput.sumOf { it.netPayPaise }

        return ReportPdfDocumentSpec(
            reportId = "salary_register",
            title = "Monthly Salary Register",
            periodLabel = monthLabel,
            filtersApplied = "${rowsInput.size} Active Employees",
            kpiBoxes = listOf(
                ReportKpiBox("Employees Paid", "${rowsInput.size}"),
                ReportKpiBox("Gross Payroll", fmtRupee(totGross)),
                ReportKpiBox("Total Deductions", fmtRupee(totPf + totEsiPt + totAdv)),
                ReportKpiBox("Net Payout", fmtRupee(totNet), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true), PdfTableCell("${rowsInput.size} Staff", bold = true), PdfTableCell(""),
                PdfTableCell(fmtAmt(totBasic), bold = true), PdfTableCell(fmtAmt(totHra), bold = true),
                PdfTableCell(fmtAmt(totAllow), bold = true), PdfTableCell(fmtAmt(totGross), bold = true),
                PdfTableCell(fmtAmt(totPf), bold = true), PdfTableCell(fmtAmt(totEsiPt), bold = true),
                PdfTableCell(fmtAmt(totAdv), bold = true), PdfTableCell(fmtAmt(totNet), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${rowsInput.size} Staff", "", toRupeesDouble(totBasic), toRupeesDouble(totHra), toRupeesDouble(totAllow), toRupeesDouble(totGross), toRupeesDouble(totPf), toRupeesDouble(totEsiPt), toRupeesDouble(totAdv), toRupeesDouble(totNet)),
            emptyMessage = "No payroll entries processed for $monthLabel.",
            fileNameBase = "Salary-Register"
        )
    }

    // 9. PF / ESI / PT STATUTORY SUMMARY
    fun buildPfEsiPtSummarySpec(
        rowsInput: List<SalaryRegisterRowInput>,
        monthLabel: String
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Employee Name", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("PF Emp (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("PF Emplr (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("ESI Emp (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("ESI Emplr (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Prof. Tax (₹)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total Challan", 14f, PdfCellAlign.RIGHT)
        )
        val rows = rowsInput.map { r ->
            val tot = r.pfEmployeePaise + r.pfEmployerPaise + r.esiEmployeePaise + r.esiEmployerPaise + r.ptPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.employeeName, subText = r.employeeId, bold = true),
                    PdfTableCell(fmtAmt(r.pfEmployeePaise)), PdfTableCell(fmtAmt(r.pfEmployerPaise)),
                    PdfTableCell(fmtAmt(r.esiEmployeePaise)), PdfTableCell(fmtAmt(r.esiEmployerPaise)),
                    PdfTableCell(fmtAmt(r.ptPaise)), PdfTableCell(fmtAmt(tot), bold = true)
                ),
                exportValues = listOf(r.employeeName, toRupeesDouble(r.pfEmployeePaise), toRupeesDouble(r.pfEmployerPaise), toRupeesDouble(r.esiEmployeePaise), toRupeesDouble(r.esiEmployerPaise), toRupeesDouble(r.ptPaise), toRupeesDouble(tot))
            )
        }
        val pfEmp = rowsInput.sumOf { it.pfEmployeePaise }
        val pfEmplr = rowsInput.sumOf { it.pfEmployerPaise }
        val esiEmp = rowsInput.sumOf { it.esiEmployeePaise }
        val esiEmplr = rowsInput.sumOf { it.esiEmployerPaise }
        val pt = rowsInput.sumOf { it.ptPaise }
        val grand = pfEmp + pfEmplr + esiEmp + esiEmplr + pt

        return ReportPdfDocumentSpec(
            reportId = "pf_esi_pt_summary",
            title = "PF / ESI / PT Statutory Summary",
            periodLabel = monthLabel,
            filtersApplied = "Statutory Compliance Contributions",
            kpiBoxes = listOf(
                ReportKpiBox("Total PF", fmtRupee(pfEmp + pfEmplr)),
                ReportKpiBox("Total ESI", fmtRupee(esiEmp + esiEmplr)),
                ReportKpiBox("Professional Tax", fmtRupee(pt)),
                ReportKpiBox("Total Statutory", fmtRupee(grand))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell(fmtAmt(pfEmp), bold = true), PdfTableCell(fmtAmt(pfEmplr), bold = true),
                PdfTableCell(fmtAmt(esiEmp), bold = true), PdfTableCell(fmtAmt(esiEmplr), bold = true),
                PdfTableCell(fmtAmt(pt), bold = true), PdfTableCell(fmtAmt(grand), bold = true)
            ),
            footerExportValues = listOf("TOTAL", toRupeesDouble(pfEmp), toRupeesDouble(pfEmplr), toRupeesDouble(esiEmp), toRupeesDouble(esiEmplr), toRupeesDouble(pt), toRupeesDouble(grand)),
            emptyMessage = "No statutory PF/ESI/PT contributions for $monthLabel.",
            fileNameBase = "PF-ESI-PT-Summary"
        )
    }

    // 10. ADVANCE LEDGER
    fun buildAdvanceLedgerSpec(
        entries: List<StaffAdvanceLedgerRowInput>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val sorted = entries.sortedBy { it.dateMs }
        var running = 0L
        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Employee Name", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Entry Type", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Remarks", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Given (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Recovered (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance (₹)", 12f, PdfCellAlign.RIGHT)
        )
        val rows = sorted.map { e ->
            running += (e.givenPaise - e.recoveredPaise)
            val dStr = dateFmt.format(Date(e.dateMs))
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(e.employeeName, subText = e.employeeId, bold = true),
                    PdfTableCell(e.entryType.replace('_', ' ')),
                    PdfTableCell(e.remarks.ifBlank { "-" }),
                    PdfTableCell(if (e.givenPaise > 0L) fmtAmt(e.givenPaise) else "-"),
                    PdfTableCell(if (e.recoveredPaise > 0L) fmtAmt(e.recoveredPaise) else "-"),
                    PdfTableCell(fmtAmt(running), bold = true)
                ),
                exportValues = listOf(dStr, e.employeeName, e.entryType, e.remarks, toRupeesDouble(e.givenPaise), toRupeesDouble(e.recoveredPaise), toRupeesDouble(running))
            )
        }
        val totGiven = sorted.sumOf { it.givenPaise }
        val totRec = sorted.sumOf { it.recoveredPaise }
        return ReportPdfDocumentSpec(
            reportId = "advance_ledger",
            title = "Staff Advance Ledger",
            periodLabel = periodLabel,
            filtersApplied = "All Staff Loans & Salary Advances",
            kpiBoxes = listOf(
                ReportKpiBox("Total Given", fmtRupee(totGiven)),
                ReportKpiBox("Total Recovered", fmtRupee(totRec), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Pending Balance", fmtRupee(totGiven - totRec), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true), PdfTableCell("${sorted.size} entries", bold = true),
                PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totGiven), bold = true), PdfTableCell(fmtAmt(totRec), bold = true),
                PdfTableCell(fmtAmt(totGiven - totRec), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${sorted.size} entries", "", "", toRupeesDouble(totGiven), toRupeesDouble(totRec), toRupeesDouble(totGiven - totRec)),
            emptyMessage = "No staff advance transactions for $periodLabel.",
            fileNameBase = "Staff-Advance-Ledger"
        )
    }

    // =========================================================================
    // PART 3: DEDICATED A4 PAYSLIP PDF LAYOUT
    // =========================================================================
    /**
     * Generates a professional A4 Payslip PDF featuring:
     * 1. Branded header (logo, business name, GSTIN/address left; PAYSLIP + Pay Month right)
     * 2. Employee details box (Name, ID, Role, Department, Bank A/c & IFSC, Pay Month)
     * 3. **Earnings table and Deductions table side by side**
     * 4. Highlighted Net Pay summary box (Gross Pay, Total Deductions, Net Pay)
     * 5. Amount in words (`IndianNumberToWords`)
     * 6. Attendance summary bar (Working Days, Present, Leave, Overtime)
     * 7. Employer & Employee signature lines
     * 8. "This is a computer generated payslip." note + standard Vanijya footer
     */
    fun generatePayslipPdf(
        context: Context,
        company: CompanyEntity?,
        payslip: PayslipDocumentInput,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val startNs = System.nanoTime()
        val firmName = company?.businessName?.ifBlank { "Vanijya Business" } ?: "Vanijya Business"
        val builder = VanijyaPdfDocumentBuilder(
            context = context,
            accentColor = printSettings.effectiveAccentColor(),
            showVanijyaFooter = printSettings.showVanijyaFooter,
            footerLeftText = firmName,
            fontScale = printSettings.fontSize.scale,
            blackAndWhite = printSettings.blackAndWhitePrint
        )
        val showLogoForPayslip = printSettings.shouldShowLogoFor(PdfPrintSettings.DOC_TYPE_PAYSLIP)
        val showSigForPayslip = printSettings.shouldShowSignatureFor(PdfPrintSettings.DOC_TYPE_PAYSLIP)
        val logoBitmap = if (showLogoForPayslip) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.logoUri.orEmpty(), 320)
        } else null
        val signatureBitmap = if (showSigForPayslip) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.signatureUri.orEmpty(), 440)
        } else null

        try {
            // 1. Branded Header
            VanijyaReportPdfEngine.drawReportHeaderAndMeta(
                builder = builder,
                company = company,
                logoBitmap = logoBitmap,
                reportTitle = "SALARY PAYSLIP",
                periodLabel = payslip.payMonthLabel,
                filtersApplied = "Payslip No: ${payslip.payslipNumber} • Employee ID: ${payslip.employeeId}",
                generatedAtMs = System.currentTimeMillis(),
                logoSize = printSettings.logoSize
            )

            // 2. Employee Details Box (2-column structured grid)
            val empBoxH = 74f
            builder.drawBorderedSection(heightPt = empBoxH, fillColor = VanijyaPdfConstants.COLOR_ZEBRA_ROW) { topY, leftX, widthPt, _ ->
                val colW = (widthPt - 24f) / 2f
                val leftColX = leftX + 8f
                val rightColX = leftX + 16f + colW
                val bankDisplay = buildString {
                    if (payslip.bankName.isNotBlank()) append(payslip.bankName)
                    if (payslip.bankAccountNo.isNotBlank()) {
                        if (isNotEmpty()) append(" • A/c: ")
                        append(payslip.bankAccountNo)
                    }
                    if (payslip.bankIfsc.isNotBlank()) append(" (${payslip.bankIfsc})")
                }.ifBlank { "Cash / Direct Bank Transfer" }

                builder.drawTextInBox("EMPLOYEE DETAILS", leftColX, topY + 6f, widthPt - 16f, 7.6f, builder.effectiveAccentColor, bold = true)
                builder.drawTextInBox("Employee Name: ${payslip.employeeName}", leftColX, topY + 20f, colW, 8.2f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                builder.drawTextInBox("Employee ID: ${payslip.employeeId}", leftColX, topY + 34f, colW, 7.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                builder.drawTextInBox("Designation / Role: ${payslip.role}", leftColX, topY + 46f, colW, 7.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                builder.drawTextInBox("Department: ${payslip.department}", leftColX, topY + 58f, colW, 7.6f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)

                builder.drawTextInBox("Pay Month: ${payslip.payMonthLabel}", rightColX, topY + 20f, colW, 8.2f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                builder.drawTextInBox("Bank: $bankDisplay", rightColX, topY + 34f, colW, 7.4f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                if (payslip.panOrUan.isNotBlank()) {
                    builder.drawTextInBox("PAN / UAN: ${payslip.panOrUan}", rightColX, topY + 54f, colW, 7.4f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                }
            }

            // 3. Attendance Summary Bar (Working Days | Present | Paid Leave | Unpaid Leave | Overtime)
            VanijyaReportPdfEngine.drawSummaryStrip(
                builder,
                listOf(
                    ReportKpiBox("Working Days", "${payslip.workingDays}"),
                    ReportKpiBox("Present Days", "%.1f".format(Locale.US, payslip.presentDays), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                    ReportKpiBox(
                        "Paid / Unpaid Leave",
                        "%.1f / %.1f".format(Locale.US, payslip.paidLeaveDays, payslip.unpaidLeaveDays),
                        valueColor = if (payslip.unpaidLeaveDays > 0.0) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_TEXT_PRIMARY
                    ),
                    ReportKpiBox("Overtime Hours", "%.1f hrs".format(Locale.US, payslip.overtimeHours))
                )
            )

            // 4. Earnings & Deductions Tables (hide empty Deductions table when employee has no deductions)
            val nonEmptyEarnings = payslip.earnings.filter { it.second > 0L }.ifEmpty { payslip.earnings }
            val nonEmptyDeductions = payslip.deductions.filter { it.second > 0L }
            val hasDeductions = nonEmptyDeductions.isNotEmpty() || payslip.totalDeductionsPaise > 0L
            val maxRows = if (hasDeductions) {
                max(nonEmptyEarnings.size, nonEmptyDeductions.size).coerceAtLeast(1)
            } else {
                nonEmptyEarnings.size.coerceAtLeast(1)
            }
            val tableHeaderH = 22f
            val rowH = 20f
            val totalRowH = 23f
            val sideTableH = tableHeaderH + maxRows * rowH + totalRowH

            builder.ensureSpace(sideTableH + 8f)
            val tableTop = builder.cursorY
            val gap = 10f
            val halfW = (builder.contentWidth - gap) / 2f
            val leftTableX = builder.marginLeft
            val rightTableX = builder.marginLeft + halfW + gap
            val accentBg = if (builder.blackAndWhite) null else builder.effectiveAccentColor
            val hdrTxtColor = if (builder.blackAndWhite) Color.rgb(20, 20, 20) else Color.WHITE
            val softTint = if (builder.blackAndWhite) null else VanijyaPdfConstants.COLOR_SOFT_HEADER_BG

            fun drawPayTable(
                x: Float,
                tableW: Float,
                title: String,
                items: List<Pair<String, Long>>,
                totalLabel: String,
                totalPaise: Long
            ) {
                // Header fill & borders
                builder.addDrawCommand { canvas ->
                    if (accentBg != null) {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentBg; style = Paint.Style.FILL }
                        canvas.drawRect(x, tableTop, x + tableW, tableTop + tableHeaderH, p)
                    }
                    if (softTint != null) {
                        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softTint; style = Paint.Style.FILL }
                        canvas.drawRect(x, tableTop + tableHeaderH + maxRows * rowH, x + tableW, tableTop + sideTableH, tp)
                    }
                    canvas.drawRect(x, tableTop, x + tableW, tableTop + sideTableH, if (builder.blackAndWhite) builder.strongBorderPaint else builder.borderPaint)
                    canvas.drawLine(x, tableTop + tableHeaderH, x + tableW, tableTop + tableHeaderH, builder.borderPaint)
                    canvas.drawLine(x, tableTop + tableHeaderH + maxRows * rowH, x + tableW, tableTop + tableHeaderH + maxRows * rowH, builder.borderPaint)
                    val dividerX = x + tableW * 0.64f
                    canvas.drawLine(dividerX, tableTop, dividerX, tableTop + sideTableH, builder.borderPaint)
                }

                val nameW = tableW * 0.64f - 10f
                val amtX = x + tableW * 0.64f + 4f
                val amtW = tableW * 0.36f - 8f

                builder.drawTextInBox(title, x + 6f, tableTop + 6f, nameW, 8.0f, hdrTxtColor, bold = true)
                builder.drawTextInBox("Amount (₹)", amtX, tableTop + 6f, amtW, 8.0f, hdrTxtColor, bold = true, align = PdfCellAlign.RIGHT)

                for (i in 0 until maxRows) {
                    val ry = tableTop + tableHeaderH + i * rowH
                    if (i > 0) {
                        builder.addDrawCommand { canvas ->
                            canvas.drawLine(x, ry, x + tableW, ry, builder.borderPaint)
                        }
                    }
                    val entry = items.getOrNull(i)
                    if (entry != null) {
                        builder.drawTextInBox(entry.first, x + 6f, ry + 5f, nameW, 7.6f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY)
                        builder.drawTextInBox(fmtAmt(entry.second), amtX, ry + 5f, amtW, 7.6f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, align = PdfCellAlign.RIGHT)
                    }
                }

                val totY = tableTop + tableHeaderH + maxRows * rowH
                builder.drawTextInBox(totalLabel, x + 6f, totY + 6.5f, nameW, 8.0f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                builder.drawTextInBox(fmtAmt(totalPaise), amtX, totY + 6.5f, amtW, 8.0f, builder.effectiveAccentColor, bold = true, align = PdfCellAlign.RIGHT)
            }

            if (hasDeductions) {
                drawPayTable(leftTableX, halfW, "EARNINGS", nonEmptyEarnings, "Gross Pay", payslip.grossPayPaise)
                drawPayTable(rightTableX, halfW, "DEDUCTIONS", nonEmptyDeductions, "Total Deductions", payslip.totalDeductionsPaise)
            } else {
                drawPayTable(leftTableX, builder.contentWidth, "EARNINGS", nonEmptyEarnings, "Gross Pay", payslip.grossPayPaise)
            }

            builder.advanceY(sideTableH)
            builder.addBlockGap()

            // 5. Highlighted Summary Box + Amount in Words
            val netWords = IndianNumberToWords.toCurrencyWords(Money(payslip.netPayPaise))
            val summaryBoxH = 74f
            val highlightFill = if (builder.blackAndWhite) null else VanijyaReportPdfEngine.tintColor(builder.effectiveAccentColor, 0.08f)

            builder.drawBorderedSection(heightPt = summaryBoxH, fillColor = highlightFill) { topY, leftX, widthPt, _ ->
                if (hasDeductions) {
                    val third = widthPt / 3f
                    builder.drawTextInBox("GROSS PAY", leftX + 10f, topY + 8f, third - 16f, 7.0f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = true)
                    builder.drawTextInBox(fmtRupee(payslip.grossPayPaise), leftX + 10f, topY + 20f, third - 16f, 11.5f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)

                    builder.drawTextInBox("TOTAL DEDUCTIONS", leftX + third + 8f, topY + 8f, third - 16f, 7.0f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = true)
                    builder.drawTextInBox(fmtRupee(payslip.totalDeductionsPaise), leftX + third + 8f, topY + 20f, third - 16f, 11.5f, VanijyaPdfConstants.COLOR_ALERT_RED, bold = true)

                    builder.drawTextInBox("NET PAYABLE", leftX + third * 2f + 8f, topY + 8f, third - 18f, 7.2f, builder.effectiveAccentColor, bold = true, align = PdfCellAlign.RIGHT)
                    builder.drawTextInBox(fmtRupee(payslip.netPayPaise), leftX + third * 2f + 8f, topY + 19f, third - 18f, 13.5f, builder.effectiveAccentColor, bold = true, align = PdfCellAlign.RIGHT)
                } else {
                    val half = widthPt / 2f
                    builder.drawTextInBox("GROSS PAY", leftX + 10f, topY + 8f, half - 16f, 7.0f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, bold = true)
                    builder.drawTextInBox(fmtRupee(payslip.grossPayPaise), leftX + 10f, topY + 20f, half - 16f, 11.5f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)

                    builder.drawTextInBox("NET PAYABLE", leftX + half + 8f, topY + 8f, half - 18f, 7.2f, builder.effectiveAccentColor, bold = true, align = PdfCellAlign.RIGHT)
                    builder.drawTextInBox(fmtRupee(payslip.netPayPaise), leftX + half + 8f, topY + 19f, half - 18f, 13.5f, builder.effectiveAccentColor, bold = true, align = PdfCellAlign.RIGHT)
                }

                builder.addDrawCommand { canvas ->
                    canvas.drawLine(leftX + 8f, topY + 42f, leftX + widthPt - 8f, topY + 42f, builder.borderPaint)
                }
                builder.drawTextInBox(
                    "Net Pay in Words: $netWords",
                    leftX + 10f,
                    topY + 48f,
                    widthPt - 20f,
                    7.8f,
                    VanijyaPdfConstants.COLOR_TEXT_PRIMARY,
                    bold = true
                )
            }

            // 5b. Payment Details Strip (when payment metadata is present)
            if (payslip.paymentStatus.isNotBlank() || payslip.paymentMode.isNotBlank()) {
                val payBoxH = 38f
                builder.drawBorderedSection(heightPt = payBoxH, fillColor = VanijyaPdfConstants.COLOR_ZEBRA_ROW) { topY, leftX, widthPt, _ ->
                    val statusDisplay = payslip.paymentStatus.replace('_', ' ').ifBlank { "APPROVED" }
                    val modeDisplay = payslip.paymentMode.ifBlank { "Pending Disbursement" }
                    val dateDisplay = payslip.paymentDateStr.ifBlank { "—" }
                    val refDisplay = payslip.paymentReference.ifBlank { "—" }
                    builder.drawTextInBox("PAYMENT DETAILS", leftX + 8f, topY + 5f, widthPt - 16f, 7.2f, builder.effectiveAccentColor, bold = true)
                    builder.drawTextInBox(
                        "Status: $statusDisplay   •   Mode: $modeDisplay   •   Paid On: $dateDisplay   •   Ref: $refDisplay",
                        leftX + 8f,
                        topY + 19f,
                        widthPt - 16f,
                        7.6f,
                        VanijyaPdfConstants.COLOR_TEXT_PRIMARY
                    )
                }
            }

            // 6. Signature Block (Employee left; Employer / Authorised Signatory + transparent signature PNG bottom-right)
            val labels = PdfLabels(printSettings.labelLanguage)
            val sigBodyH = ClassicGstInvoicePdfGenerator.computeAuthorisedSignatoryBlockHeight(
                company = company,
                compact = false,
                showSignature = showSigForPayslip
            )
            val sigH = sigBodyH + 16f
            builder.drawBorderedSection(heightPt = sigH, drawBoxBorder = false, drawBottomRuleOnly = false, addGapAfter = false) { topY, leftX, widthPt, _ ->
                val halfW = widthPt / 2f
                val leftLineY = topY + sigBodyH - 22f
                builder.addDrawCommand { canvas ->
                    canvas.drawLine(leftX + 12f, leftLineY, leftX + halfW - 24f, leftLineY, builder.borderPaint)
                }
                builder.drawTextInBox(
                    "Employee Signature (${payslip.employeeName.take(22)})",
                    leftX + 12f,
                    leftLineY + 4f,
                    halfW - 36f,
                    7.4f,
                    VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    bold = true,
                    align = PdfCellAlign.CENTER
                )
                ClassicGstInvoicePdfGenerator.drawAuthorisedSignatoryColumn(
                    builder = builder,
                    company = company,
                    firmName = firmName,
                    signatureBitmap = signatureBitmap,
                    showSignature = showSigForPayslip,
                    authorisedLabel = labels.authorisedSignatory,
                    x = leftX + halfW,
                    topY = topY,
                    width = halfW,
                    height = sigBodyH,
                    compact = false
                )
                builder.drawTextInBox(
                    "Computer generated payslip — verified via Vanijya.",
                    leftX,
                    topY + sigBodyH + 4f,
                    widthPt,
                    6.8f,
                    VanijyaPdfConstants.COLOR_TEXT_SECONDARY,
                    align = PdfCellAlign.CENTER
                )
            }

            val cleanName = payslip.fileNameOverride.ifBlank {
                VanijyaPdfPrintAndShareHelper.buildInvoicePdfFileName("Payslip-${payslip.payMonthLabel}", payslip.employeeName)
            }
            val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, cleanName)
            val result = builder.writeToFile(outFile)
            return result.copy(generationTimeMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L))
        } finally {
            logoBitmap?.takeIf { !it.isRecycled }?.recycle()
            signatureBitmap?.takeIf { !it.isRecycled }?.recycle()
        }
    }
}
