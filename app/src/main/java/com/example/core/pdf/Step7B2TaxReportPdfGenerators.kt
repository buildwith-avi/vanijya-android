package com.example.core.pdf

import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.model.AdvanceTaxEstimateReport
import com.example.core.model.DepreciationScheduleReport
import com.example.core.model.GstTurnoverReconciliationReport
import com.example.core.model.Money
import com.example.core.model.OtherItrDataReport
import com.example.core.model.PresumptiveTaxReport
import com.example.core.model.ResolvedTaxLawContext
import com.example.core.model.Step7B2Constants
import com.example.core.model.TdsTcsCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Step 7B-2 Income-Tax Support Data PDF/Excel/CSV Spec Builders.
 * Reuses the single shared [VanijyaReportPdfEngine] and [VanijyaReportSpreadsheetExporter].
 * Every spec strictly uses ONLY the active Act for the selected FY ("FY 2025-26, AY 2026-27"
 * under Income-tax Act, 1961 OR "Tax Year 2026-27" under Income-tax Act, 2025 — never mixed)
 * and carries the visible note "Verify with the current law or your CA".
 */
object Step7B2TaxReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupees(paise: Long): Double = paise / 100.0
    private fun fmtBps(bps: Int): String {
        val w = bps / 100
        val f = bps % 100
        return if (f == 0) "$w%" else "$w.${f.toString().padStart(2, '0')}%"
    }

    private fun disclaimerFooter(ctx: ResolvedTaxLawContext, extra: String = ""): String = buildString {
        append("${ctx.actDisplayName} (${ctx.periodHeading}). ${Step7B2Constants.TAX_DISCLAIMER_NOTE}.")
        if (extra.isNotBlank()) append(" $extra")
    }

    // 1. Presumptive Tax Summary
    fun buildPresumptiveSummarySpec(report: PresumptiveTaxReport): ReportPdfDocumentSpec {
        val ctx = report.lawContext
        val columns = listOf(
            PdfTableColumn("Particulars", 52f, PdfCellAlign.LEFT),
            PdfTableColumn("Basis / Notes", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("Amount (₹)", 22f, PdfCellAlign.RIGHT)
        )
        val rows = listOf(
            ReportDataRow(
                cells = listOf(PdfTableCell("Net Turnover (Taxable, excl. GST)"), PdfTableCell("Sales less Credit Notes"), PdfTableCell(fmtAmt(report.turnoverTaxablePaise))),
                exportValues = listOf("Net Turnover (Taxable, excl. GST)", "Sales less Credit Notes", toRupees(report.turnoverTaxablePaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Gross Turnover (incl. GST)"), PdfTableCell(if (report.includeGstInTurnover) "Active basis" else "For reference"), PdfTableCell(fmtAmt(report.turnoverWithGstPaise))),
                exportValues = listOf("Gross Turnover (incl. GST)", if (report.includeGstInTurnover) "Active basis" else "For reference", toRupees(report.turnoverWithGstPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Digital / Banking Turnover"), PdfTableCell("Bank/UPI/Card/Cheque"), PdfTableCell(fmtAmt(report.digitalTurnoverPaise))),
                exportValues = listOf("Digital / Banking Turnover", "Bank/UPI/Card/Cheque", toRupees(report.digitalTurnoverPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Non-Digital / Cash / Other Turnover"), PdfTableCell("Cash share ${report.cashReceiptsPctBps / 100.0}%"), PdfTableCell(fmtAmt(report.otherTurnoverPaise))),
                exportValues = listOf("Non-Digital / Cash / Other Turnover", "Cash share", toRupees(report.otherTurnoverPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Applicable Presumptive Turnover Limit"), PdfTableCell(report.activeSectionRef), PdfTableCell(fmtAmt(report.applicableTurnoverLimitPaise))),
                exportValues = listOf("Applicable Presumptive Turnover Limit", report.activeSectionRef, toRupees(report.applicableTurnoverLimitPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Presumptive Profit (${report.activeSectionRef})", bold = true), PdfTableCell(report.presumptiveFormulaSummary.take(40)), PdfTableCell(fmtAmt(report.presumptiveProfitPaise), bold = true)),
                exportValues = listOf("Presumptive Profit (${report.activeSectionRef})", report.presumptiveFormulaSummary, toRupees(report.presumptiveProfitPaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Actual Books Net Profit (P&L)", bold = true), PdfTableCell(if (report.showLowProfitWarning) "Lower than presumptive" else "Meets presumptive"), PdfTableCell(fmtAmt(report.booksNetProfitPaise), bold = true)),
                exportValues = listOf("Actual Books Net Profit (P&L)", if (report.showLowProfitWarning) "Lower than presumptive" else "Meets presumptive", toRupees(report.booksNetProfitPaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Difference (Books minus Presumptive)"), PdfTableCell(if (report.taxAuditLikelyRequired) "Check ${report.booksAuditSectionRef}" else "Within threshold"), PdfTableCell(fmtAmt(report.profitDifferencePaise))),
                exportValues = listOf("Difference (Books minus Presumptive)", report.taxAuditNote, toRupees(report.profitDifferencePaise))
            )
        )
        val chart = ReportChartSpec.GroupedBarChart(
            title = "Presumptive Profit vs Actual Books Profit",
            categories = listOf("Turnover", "Presumptive", "Books Profit"),
            seriesAName = "Amount (₹)",
            seriesAPaise = listOf(report.effectiveTurnoverPaise, report.presumptiveProfitPaise, report.booksNetProfitPaise.coerceAtLeast(0L)),
            seriesBName = "Digital Share",
            seriesBPaise = listOf(report.digitalTurnoverPaise, 0L, 0L)
        )
        return ReportPdfDocumentSpec(
            reportId = "tax_presumptive_summary",
            title = "PRESUMPTIVE TAX COMPUTATION (${report.activeSectionRef})",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • ${report.natureOfBusiness} • GST in Turnover: ${if (report.includeGstInTurnover) "Included" else "Excluded"}",
            kpiBoxes = listOf(
                ReportKpiBox("Effective Turnover", fmtRupee(report.effectiveTurnoverPaise), report.eligibilityReason.take(28)),
                ReportKpiBox("Presumptive Profit", fmtRupee(report.presumptiveProfitPaise), report.activeSectionRef),
                ReportKpiBox("Books Profit", fmtRupee(report.booksNetProfitPaise), if (report.showLowProfitWarning) "Check ${report.booksAuditSectionRef}" else "Aligned"),
                ReportKpiBox("Cash Share", "${fmtBps(report.cashReceiptsPctBps.toInt())}", if (report.qualifiesHigherDigitalLimit) "Digital limit active" else "Standard limit")
            ),
            chart = chart,
            columns = columns,
            rows = rows,
            fileNameBase = "presumptive_tax_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx, report.lowProfitWarningText.ifBlank { report.taxAuditNote })
        )
    }

    // 2. Block-wise Depreciation Schedule (Tax + Book)
    fun buildDepreciationScheduleSpec(schedule: DepreciationScheduleReport): ReportPdfDocumentSpec {
        val ctx = schedule.lawContext
        val columns = listOf(
            PdfTableColumn("Asset Block", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Rate", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Opening WDV", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Add >=180d", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Add <180d", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Disposals", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Tax Depr", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Closing WDV", 10f, PdfCellAlign.RIGHT)
        )
        val rows = schedule.blockRows.map { b ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(b.blockName),
                    PdfTableCell(fmtBps(b.taxRateBps)),
                    PdfTableCell(fmtAmt(b.openingWdvPaise)),
                    PdfTableCell(fmtAmt(b.additionsGte180Paise)),
                    PdfTableCell(fmtAmt(b.additionsLt180Paise)),
                    PdfTableCell(fmtAmt(b.disposalsPaise)),
                    PdfTableCell(fmtAmt(b.taxDepreciationPaise), bold = true),
                    PdfTableCell(fmtAmt(b.closingTaxWdvPaise), bold = true)
                ),
                exportValues = listOf(
                    b.blockName, fmtBps(b.taxRateBps),
                    toRupees(b.openingWdvPaise), toRupees(b.additionsGte180Paise), toRupees(b.additionsLt180Paise),
                    toRupees(b.disposalsPaise), toRupees(b.taxDepreciationPaise), toRupees(b.closingTaxWdvPaise)
                )
            )
        } + ReportDataRow(
            cells = listOf(
                PdfTableCell("TOTAL (${schedule.blockRows.size} blocks)", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(schedule.totalOpeningWdvPaise), bold = true),
                PdfTableCell(fmtAmt(schedule.totalAdditionsGte180Paise), bold = true),
                PdfTableCell(fmtAmt(schedule.totalAdditionsLt180Paise), bold = true),
                PdfTableCell(fmtAmt(schedule.totalDisposalsPaise), bold = true),
                PdfTableCell(fmtAmt(schedule.totalTaxDepreciationPaise), bold = true),
                PdfTableCell(fmtAmt(schedule.totalClosingTaxWdvPaise), bold = true)
            ),
            exportValues = listOf(
                "TOTAL", "",
                toRupees(schedule.totalOpeningWdvPaise), toRupees(schedule.totalAdditionsGte180Paise),
                toRupees(schedule.totalAdditionsLt180Paise), toRupees(schedule.totalDisposalsPaise),
                toRupees(schedule.totalTaxDepreciationPaise), toRupees(schedule.totalClosingTaxWdvPaise)
            ),
            style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
        )
        return ReportPdfDocumentSpec(
            reportId = "tax_depreciation_schedule",
            title = "DEPRECIATION SCHEDULE (${schedule.depreciationSectionRef})",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • P&L uses: ${if (schedule.useTaxDepreciationInPnl) "Tax Depreciation" else "Book Depreciation"} • Book Depr: ${fmtRupee(schedule.totalBookDepreciationPaise)}",
            kpiBoxes = listOf(
                ReportKpiBox("Opening WDV", fmtRupee(schedule.totalOpeningWdvPaise)),
                ReportKpiBox("Additions", fmtRupee(schedule.totalAdditionsGte180Paise + schedule.totalAdditionsLt180Paise), "<180d: ${fmtRupee(schedule.totalAdditionsLt180Paise)}"),
                ReportKpiBox("Tax Depr", fmtRupee(schedule.totalTaxDepreciationPaise), "Book: ${fmtRupee(schedule.totalBookDepreciationPaise)}"),
                ReportKpiBox("Closing WDV", fmtRupee(schedule.totalClosingTaxWdvPaise))
            ),
            columns = columns,
            rows = rows,
            forceLandscape = true,
            fileNameBase = "depreciation_schedule_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx, "Additions put to use for less than 180 days receive half the prescribed block rate.")
        )
    }

    // 3. Fixed Asset Register
    fun buildFixedAssetRegisterSpec(
        ctx: ResolvedTaxLawContext,
        assets: List<FixedAssetEntity>,
        depreciationSectionRef: String
    ): ReportPdfDocumentSpec {
        val active = assets.filter { !it.isDeleted }.sortedByDescending { it.putToUseDateMs }
        val columns = listOf(
            PdfTableColumn("Asset Name", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Block", 18f, PdfCellAlign.LEFT),
            PdfTableColumn("Put to Use", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Method", 10f, PdfCellAlign.LEFT),
            PdfTableColumn("Cost (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status / Disposal", 22f, PdfCellAlign.LEFT)
        )
        val rows = active.map { a ->
            val st = if (a.isDisposed) "Disposed ${dateFmt.format(Date(a.disposalDateMs))} (${fmtRupee(a.disposalValuePaise)})" else "Active (${a.location.ifBlank { "Business" }})"
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(a.name),
                    PdfTableCell(a.blockName),
                    PdfTableCell(dateFmt.format(Date(a.putToUseDateMs))),
                    PdfTableCell("${a.depreciationMethod} ${fmtBps(a.bookRateBps)}"),
                    PdfTableCell(fmtAmt(a.costPaise)),
                    PdfTableCell(st)
                ),
                exportValues = listOf(
                    a.name, a.blockName, dateFmt.format(Date(a.putToUseDateMs)),
                    "${a.depreciationMethod} ${fmtBps(a.bookRateBps)}", toRupees(a.costPaise), st
                )
            )
        }
        val totalCost = active.sumOf { it.costPaise }
        return ReportPdfDocumentSpec(
            reportId = "tax_fixed_asset_register",
            title = "FIXED ASSET REGISTER ($depreciationSectionRef)",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • ${active.size} assets (${active.count { it.isDisposed }} disposed)",
            kpiBoxes = listOf(
                ReportKpiBox("Total Assets", "${active.size}"),
                ReportKpiBox("Total Cost", fmtRupee(totalCost)),
                ReportKpiBox("Active", "${active.count { !it.isDisposed }}"),
                ReportKpiBox("Disposed", "${active.count { it.isDisposed }}")
            ),
            columns = columns,
            rows = rows,
            fileNameBase = "fixed_asset_register_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx)
        )
    }

    // 4. TDS Register (Receivable or Payable, includes Books vs 26AS/AIS column for Receivable)
    fun buildTdsLedgerSpec(
        ctx: ResolvedTaxLawContext,
        direction: String,
        entries: List<TdsEntryEntity>,
        tdsSectionRef: String
    ): ReportPdfDocumentSpec {
        val filtered = entries.filter { !it.isDeleted && it.fyCode == ctx.fyCode && it.direction == direction }
            .sortedByDescending { it.entryDateMs }
        val isRecv = direction == Step7B2Constants.TDS_RECEIVABLE
        val columns = if (isRecv) {
            listOf(
                PdfTableColumn("Date", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Deductor / Party", 23f, PdfCellAlign.LEFT),
                PdfTableColumn("PAN", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Section", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Books TDS", 13f, PdfCellAlign.RIGHT),
                PdfTableColumn("26AS / AIS", 13f, PdfCellAlign.RIGHT),
                PdfTableColumn("Diff (₹)", 14f, PdfCellAlign.RIGHT)
            )
        } else {
            listOf(
                PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
                PdfTableColumn("Deductee / Vendor", 26f, PdfCellAlign.LEFT),
                PdfTableColumn("Section", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Gross (₹)", 15f, PdfCellAlign.RIGHT),
                PdfTableColumn("TDS (₹)", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("Challan / Status", 17f, PdfCellAlign.LEFT)
            )
        }
        val rows = filtered.map { e ->
            if (isRecv) {
                val has26 = e.form26asAisAmountPaise >= 0L
                val diff = if (has26) e.tdsAmountPaise - e.form26asAisAmountPaise else 0L
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dateFmt.format(Date(e.entryDateMs))),
                        PdfTableCell(e.partyName),
                        PdfTableCell(e.partyPan.ifBlank { "—" }),
                        PdfTableCell(e.sectionLabel.ifBlank { e.sectionCode }),
                        PdfTableCell(fmtAmt(e.tdsAmountPaise)),
                        PdfTableCell(if (has26) fmtAmt(e.form26asAisAmountPaise) else "Not entered"),
                        PdfTableCell(if (has26) fmtAmt(diff) else "—", bold = has26 && diff != 0L)
                    ),
                    exportValues = listOf(
                        dateFmt.format(Date(e.entryDateMs)), e.partyName, e.partyPan,
                        e.sectionLabel.ifBlank { e.sectionCode }, toRupees(e.tdsAmountPaise),
                        if (has26) toRupees(e.form26asAisAmountPaise) else 0.0, toRupees(diff)
                    )
                )
            } else {
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dateFmt.format(Date(e.entryDateMs))),
                        PdfTableCell(e.partyName),
                        PdfTableCell(e.sectionLabel.ifBlank { e.sectionCode }),
                        PdfTableCell(fmtAmt(e.grossAmountPaise)),
                        PdfTableCell(fmtAmt(e.tdsAmountPaise), bold = true),
                        PdfTableCell(e.certificateOrChallanNo.ifBlank { e.status })
                    ),
                    exportValues = listOf(
                        dateFmt.format(Date(e.entryDateMs)), e.partyName,
                        e.sectionLabel.ifBlank { e.sectionCode }, toRupees(e.grossAmountPaise),
                        toRupees(e.tdsAmountPaise), e.certificateOrChallanNo.ifBlank { e.status }
                    )
                )
            }
        }
        val totTds = filtered.sumOf { it.tdsAmountPaise }
        val tot26As = filtered.filter { it.form26asAisAmountPaise >= 0L }.sumOf { it.form26asAisAmountPaise }
        return ReportPdfDocumentSpec(
            reportId = if (isRecv) "tax_tds_receivable" else "tax_tds_payable",
            title = if (isRecv) "TDS RECEIVABLE & 26AS / AIS CHECK" else "TDS PAYABLE REGISTER",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • $tdsSectionRef • ${filtered.size} entry(s)",
            kpiBoxes = listOf(
                ReportKpiBox("Entries", "${filtered.size}"),
                ReportKpiBox("Books TDS", fmtRupee(totTds)),
                ReportKpiBox(if (isRecv) "26AS / AIS" else "Gross Value", fmtRupee(if (isRecv) tot26As else filtered.sumOf { it.grossAmountPaise })),
                ReportKpiBox(if (isRecv) "Difference" else "Deposited", if (isRecv) fmtRupee(totTds - tot26As) else "${filtered.count { it.status == "DEPOSITED" }}")
            ),
            columns = columns,
            rows = rows,
            forceLandscape = isRecv,
            fileNameBase = "${if (isRecv) "tds_receivable" else "tds_payable"}_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx)
        )
    }

    // 5. TCS Register
    fun buildTcsLedgerSpec(
        ctx: ResolvedTaxLawContext,
        entries: List<TcsEntryEntity>,
        tcsSectionRef: String
    ): ReportPdfDocumentSpec {
        val filtered = entries.filter { !it.isDeleted && it.fyCode == ctx.fyCode }.sortedByDescending { it.entryDateMs }
        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Type", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Party", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Section", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Gross (₹)", 17f, PdfCellAlign.RIGHT),
            PdfTableColumn("TCS (₹)", 18f, PdfCellAlign.RIGHT)
        )
        val rows = filtered.map { e ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dateFmt.format(Date(e.entryDateMs))),
                    PdfTableCell(e.direction),
                    PdfTableCell(e.partyName),
                    PdfTableCell(e.sectionLabel.ifBlank { e.sectionCode }),
                    PdfTableCell(fmtAmt(e.grossAmountPaise)),
                    PdfTableCell(fmtAmt(e.tcsAmountPaise), bold = true)
                ),
                exportValues = listOf(
                    dateFmt.format(Date(e.entryDateMs)), e.direction, e.partyName,
                    e.sectionLabel.ifBlank { e.sectionCode }, toRupees(e.grossAmountPaise), toRupees(e.tcsAmountPaise)
                )
            )
        }
        val collected = filtered.filter { it.direction == Step7B2Constants.TCS_COLLECTED }.sumOf { it.tcsAmountPaise }
        val paid = filtered.filter { it.direction == Step7B2Constants.TCS_PAID }.sumOf { it.tcsAmountPaise }
        return ReportPdfDocumentSpec(
            reportId = "tax_tcs_register",
            title = "TCS LEDGER ($tcsSectionRef)",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • ${filtered.size} entry(s)",
            kpiBoxes = listOf(
                ReportKpiBox("TCS Collected", fmtRupee(collected)),
                ReportKpiBox("TCS Credit (Paid)", fmtRupee(paid)),
                ReportKpiBox("Total Entries", "${filtered.size}")
            ),
            columns = columns,
            rows = rows,
            fileNameBase = "tcs_register_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx)
        )
    }

    // 6. Advance Tax Schedule & Challans
    fun buildAdvanceTaxSpec(
        report: AdvanceTaxEstimateReport,
        payments: List<AdvanceTaxPaymentEntity>
    ): ReportPdfDocumentSpec {
        val ctx = report.lawContext
        val columns = listOf(
            PdfTableColumn("Instalment", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("Due Date", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Cum %", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cum Required", 17f, PdfCellAlign.RIGHT),
            PdfTableColumn("Paid Till Due", 17f, PdfCellAlign.RIGHT),
            PdfTableColumn("Shortfall / Status", 16f, PdfCellAlign.RIGHT)
        )
        val rows = report.instalments.map { i ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(i.label),
                    PdfTableCell(i.dueDateLabel),
                    PdfTableCell(fmtBps(i.cumulativePctBps)),
                    PdfTableCell(fmtAmt(i.cumulativeRequiredPaise)),
                    PdfTableCell(fmtAmt(i.paidTillDueDatePaise)),
                    PdfTableCell(if (i.shortfallPaise > 0L) fmtAmt(i.shortfallPaise) else i.status, bold = i.shortfallPaise > 0L)
                ),
                exportValues = listOf(
                    i.label, i.dueDateLabel, fmtBps(i.cumulativePctBps),
                    toRupees(i.cumulativeRequiredPaise), toRupees(i.paidTillDueDatePaise), toRupees(i.shortfallPaise)
                )
            )
        }
        val fyChallans = payments.filter { !it.isDeleted && it.fyCode == ctx.fyCode }
        val challanSection = if (fyChallans.isNotEmpty()) {
            listOf(
                ReportSubTableSection(
                    sectionTitle = "Recorded Tax Challans (${fyChallans.size})",
                    columns = listOf(
                        PdfTableColumn("Date", 16f, PdfCellAlign.LEFT),
                        PdfTableColumn("Instalment", 22f, PdfCellAlign.LEFT),
                        PdfTableColumn("BSR / Challan No", 26f, PdfCellAlign.LEFT),
                        PdfTableColumn("Posting", 18f, PdfCellAlign.LEFT),
                        PdfTableColumn("Amount (₹)", 18f, PdfCellAlign.RIGHT)
                    ),
                    rows = fyChallans.map { c ->
                        ReportDataRow(
                            cells = listOf(
                                PdfTableCell(dateFmt.format(Date(c.paymentDateMs))),
                                PdfTableCell(c.instalmentLabel),
                                PdfTableCell("${c.bsrCode.ifBlank { "—" }} / ${c.challanSerialNo.ifBlank { "—" }}"),
                                PdfTableCell(if (c.postingType == Step7B2Constants.POSTING_DRAWINGS) "Drawings" else "Tax Expense"),
                                PdfTableCell(fmtAmt(c.amountPaise), bold = true)
                            ),
                            exportValues = listOf(
                                dateFmt.format(Date(c.paymentDateMs)), c.instalmentLabel,
                                "${c.bsrCode}/${c.challanSerialNo}", c.postingType, toRupees(c.amountPaise)
                            )
                        )
                    }
                )
            )
        } else emptyList()

        return ReportPdfDocumentSpec(
            reportId = "tax_advance_tax_schedule",
            title = "ADVANCE TAX ESTIMATE & SCHEDULE (${report.advanceTaxSectionRef})",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • ${report.constitution} • ${report.regime} Regime • ${report.schemeType}",
            kpiBoxes = listOf(
                ReportKpiBox("Taxable Income", fmtRupee(report.taxableIncomePaise)),
                ReportKpiBox("Net Est. Tax", fmtRupee(report.netTaxPayablePaise), "Cess ${fmtRupee(report.cessPaise)}"),
                ReportKpiBox("Paid Challans", fmtRupee(report.totalAdvanceTaxPaidPaise)),
                ReportKpiBox("Balance Est.", fmtRupee(report.balanceTaxPayablePaise))
            ),
            columns = columns,
            rows = rows,
            extraSections = challanSection,
            fileNameBase = "advance_tax_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx, report.interestRiskNote)
        )
    }

    // 7. Other Data for Return (Capital, Drawings, Loans, Bank Interest & Bank Accounts)
    fun buildOtherItrDataSpec(report: OtherItrDataReport): ReportPdfDocumentSpec {
        val ctx = report.lawContext
        val columns = listOf(
            PdfTableColumn("Particulars", 58f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 20f, PdfCellAlign.LEFT),
            PdfTableColumn("Amount (₹)", 22f, PdfCellAlign.RIGHT)
        )
        val rows = listOf(
            ReportDataRow(
                cells = listOf(PdfTableCell("Opening Owner's Capital"), PdfTableCell("Capital"), PdfTableCell(fmtAmt(report.openingCapitalPaise))),
                exportValues = listOf("Opening Owner's Capital", "Capital", toRupees(report.openingCapitalPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Capital Introduced during year"), PdfTableCell("Capital"), PdfTableCell(fmtAmt(report.capitalIntroducedPaise))),
                exportValues = listOf("Capital Introduced", "Capital", toRupees(report.capitalIntroducedPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Owner Drawings (incl. Income Tax ${fmtRupee(report.advanceTaxDrawingsPaise)})"), PdfTableCell("Drawings"), PdfTableCell(fmtAmt(report.drawingsTotalPaise))),
                exportValues = listOf("Owner Drawings", "Drawings", toRupees(report.drawingsTotalPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Estimated Closing Capital", bold = true), PdfTableCell("Capital"), PdfTableCell(fmtAmt(report.closingCapitalEstimatePaise), bold = true)),
                exportValues = listOf("Estimated Closing Capital", "Capital", toRupees(report.closingCapitalEstimatePaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Total Loan Interest Paid (${report.loansTaken.size} loan(s))"), PdfTableCell("Loans Taken"), PdfTableCell(fmtAmt(report.totalInterestPaidPaise))),
                exportValues = listOf("Total Loan Interest Paid", "Loans Taken", toRupees(report.totalInterestPaidPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Total Loan Interest Received (${report.loansGiven.size} loan(s))"), PdfTableCell("Loans Given"), PdfTableCell(fmtAmt(report.totalInterestReceivedPaise))),
                exportValues = listOf("Total Loan Interest Received", "Loans Given", toRupees(report.totalInterestReceivedPaise))
            ),
            ReportDataRow(
                cells = listOf(PdfTableCell("Total Bank Interest Earned (${report.bankAccountsOperated.size} account(s))"), PdfTableCell("Bank Interest"), PdfTableCell(fmtAmt(report.totalBankInterestEarnedPaise))),
                exportValues = listOf("Total Bank Interest Earned", "Bank Interest", toRupees(report.totalBankInterestEarnedPaise))
            )
        )
        val bankSubTable = if (report.bankAccountsOperated.isNotEmpty()) {
            listOf(
                ReportSubTableSection(
                    sectionTitle = "Bank Accounts Operated During Year (Required for Return)",
                    columns = listOf(
                        PdfTableColumn("Bank / Account", 26f, PdfCellAlign.LEFT),
                        PdfTableColumn("Account No", 18f, PdfCellAlign.LEFT),
                        PdfTableColumn("IFSC", 16f, PdfCellAlign.LEFT),
                        PdfTableColumn("Interest (₹)", 18f, PdfCellAlign.RIGHT),
                        PdfTableColumn("Closing Bal (₹)", 22f, PdfCellAlign.RIGHT)
                    ),
                    rows = report.bankAccountsOperated.map { b ->
                        ReportDataRow(
                            cells = listOf(
                                PdfTableCell("${b.bankName} (${b.accountType})"),
                                PdfTableCell(b.accountNumberMasked),
                                PdfTableCell(b.ifscCode),
                                PdfTableCell(fmtAmt(b.interestEarnedPaise)),
                                PdfTableCell(fmtAmt(b.closingBalancePaise))
                            ),
                            exportValues = listOf(b.bankName, b.accountNumberMasked, b.ifscCode, toRupees(b.interestEarnedPaise), toRupees(b.closingBalancePaise))
                        )
                    }
                )
            )
        } else emptyList()

        return ReportPdfDocumentSpec(
            reportId = "tax_other_itr_data",
            title = "OTHER DATA FOR INCOME-TAX RETURN",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • Capital, Drawings, Loans & Bank Accounts",
            kpiBoxes = listOf(
                ReportKpiBox("Closing Capital", fmtRupee(report.closingCapitalEstimatePaise)),
                ReportKpiBox("Bank Interest", fmtRupee(report.totalBankInterestEarnedPaise)),
                ReportKpiBox("Loan Int. Paid", fmtRupee(report.totalInterestPaidPaise)),
                ReportKpiBox("Bank Accounts", "${report.bankAccountsOperated.size}")
            ),
            columns = columns,
            rows = rows,
            extraSections = bankSubTable,
            fileNameBase = "other_itr_data_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx)
        )
    }

    // 8. Books vs GST Turnover Reconciliation
    fun buildGstTurnoverRecoSpec(report: GstTurnoverReconciliationReport): ReportPdfDocumentSpec {
        val ctx = report.lawContext
        val columns = listOf(
            PdfTableColumn("Period", 20f, PdfCellAlign.LEFT),
            PdfTableColumn("Return", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Books Turnover", 18f, PdfCellAlign.RIGHT),
            PdfTableColumn("GST Filed", 18f, PdfCellAlign.RIGHT),
            PdfTableColumn("Difference", 16f, PdfCellAlign.RIGHT),
            PdfTableColumn("ARN", 16f, PdfCellAlign.LEFT)
        )
        val rows = report.periodRows.map { r ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.periodLabel),
                    PdfTableCell(r.returnType),
                    PdfTableCell(fmtAmt(r.booksTaxableTurnoverPaise)),
                    PdfTableCell(fmtAmt(r.gstFiledTurnoverPaise)),
                    PdfTableCell(fmtAmt(r.differencePaise), bold = r.differencePaise != 0L),
                    PdfTableCell(r.arn.ifBlank { "—" })
                ),
                exportValues = listOf(
                    r.periodLabel, r.returnType, toRupees(r.booksTaxableTurnoverPaise),
                    toRupees(r.gstFiledTurnoverPaise), toRupees(r.differencePaise), r.arn
                )
            )
        } + ReportDataRow(
            cells = listOf(
                PdfTableCell("FY TOTAL", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(report.booksTaxableTurnoverPaise), bold = true),
                PdfTableCell(fmtAmt(report.gstFiledTurnoverTotalPaise), bold = true),
                PdfTableCell(fmtAmt(report.differencePaise), bold = true),
                PdfTableCell(if (report.isReconciled) "Matched" else "Check diff")
            ),
            exportValues = listOf(
                "FY TOTAL", "", toRupees(report.booksTaxableTurnoverPaise),
                toRupees(report.gstFiledTurnoverTotalPaise), toRupees(report.differencePaise),
                if (report.isReconciled) "Matched" else "Check diff"
            ),
            style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
        )

        return ReportPdfDocumentSpec(
            reportId = "tax_gst_turnover_reco",
            title = "BOOKS vs GST TURNOVER RECONCILIATION",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • ${report.periodRows.size} filed GST snapshot(s)",
            kpiBoxes = listOf(
                ReportKpiBox("Books Turnover", fmtRupee(report.booksTaxableTurnoverPaise), "Incl GST ${fmtRupee(report.booksGrossTurnoverWithGstPaise)}"),
                ReportKpiBox("GST Filed Total", fmtRupee(report.gstFiledTurnoverTotalPaise)),
                ReportKpiBox("Difference", fmtRupee(report.differencePaise), if (report.isReconciled) "Reconciled" else "Review"),
                ReportKpiBox("Periods", "${report.periodRows.size}")
            ),
            columns = columns,
            rows = rows,
            fileNameBase = "gst_turnover_reco_${ctx.fyCode.replace(" ", "_")}",
            notesFooter = disclaimerFooter(ctx, report.userNotes.takeIf { it.isNotBlank() }?.let { "CA Notes: $it" }.orEmpty())
        )
    }
}
