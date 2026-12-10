package com.example.core.pdf

import com.example.core.database.CompanyEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.model.CaPackManifestEntry
import com.example.core.model.FyEndChecklistReport
import com.example.core.model.ItrDataSheetReport
import com.example.core.model.Money
import com.example.core.model.Step7B2Constants
import com.example.core.model.Step7B3Constants
import com.example.core.model.StockCostingMethod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Step 7B-3 PDF / Excel / CSV Spec Builders for:
 *  1. ITR Data Sheet (all 10 ordered sections + Form Hint + source & manual-override tags)
 *  2. 00_Index.pdf (CA Pack cover metadata, exact ZIP table of contents with page counts,
 *     FY-End Checklist results, and accounting/tax assumptions & rate notes)
 *
 * Reuses [VanijyaReportPdfEngine] and [VanijyaReportSpreadsheetExporter].
 * Strictly enforces single-Act isolation (1961 Act up to FY 2025-26 OR 2025 Act from Tax Year 2026-27).
 */
object Step7B3ItrAndCaPackPdfGenerators {

    private val dateTimeFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)

    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupees(paise: Long): Double = paise / 100.0

    private fun disclaimerFooter(report: ItrDataSheetReport, extra: String = ""): String = buildString {
        val ctx = report.lawContext
        append("${ctx.actDisplayName} (${ctx.periodHeading}). ${Step7B2Constants.TAX_DISCLAIMER_NOTE}.")
        if (extra.isNotBlank()) append(" $extra")
    }

    /**
     * Builds the complete 10-section ITR Data Sheet spec for PDF, Excel (.xlsx), and CSV export.
     */
    fun buildItrDataSheetSpec(report: ItrDataSheetReport): ReportPdfDocumentSpec {
        val ctx = report.lawContext
        val columns = listOf(
            PdfTableColumn("Section / Field", 36f, PdfCellAlign.LEFT),
            PdfTableColumn("Value", 24f, PdfCellAlign.RIGHT),
            PdfTableColumn("Source", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Details / Notes", 24f, PdfCellAlign.LEFT)
        )

        val rows = mutableListOf<ReportDataRow>()

        // Form Hint Header Row
        rows += ReportDataRow(
            cells = listOf(
                PdfTableCell("RETURN FORM HINT (NOT ADVICE)", bold = true),
                PdfTableCell(report.formHint.suggestedFormTitle, bold = true),
                PdfTableCell("Rule Hint"),
                PdfTableCell(report.formHint.rationale)
            ),
            exportValues = listOf("RETURN FORM HINT (NOT ADVICE)", report.formHint.suggestedFormTitle, "Rule Hint", report.formHint.rationale),
            style = PdfTableRowStyle(kind = PdfTableRowKind.GROUP_HEADER, forceBold = true)
        )

        report.sections.forEach { sec ->
            rows += ReportDataRow(
                cells = listOf(
                    PdfTableCell(sec.title.uppercase(Locale.ENGLISH), bold = true),
                    PdfTableCell(sec.headlineValue, bold = true),
                    PdfTableCell(if (sec.hasManualOverride) "Books + Manual" else "Books"),
                    PdfTableCell(sec.headlineLabel)
                ),
                exportValues = listOf(sec.title, sec.headlineValue, sec.sourceSummary, sec.headlineLabel),
                style = PdfTableRowStyle(kind = PdfTableRowKind.GROUP_HEADER, forceBold = true)
            )
            sec.fields.forEach { f ->
                val detailText = buildString {
                    append(f.sourceDetail)
                    if (f.note.isNotBlank()) append(" | Note: ${f.note}")
                }
                val exportVal: Any = f.effectiveAmountPaise?.let { toRupees(it) } ?: f.displayValue
                rows += ReportDataRow(
                    cells = listOf(
                        PdfTableCell(f.label),
                        PdfTableCell(f.displayValue, bold = f.fieldKey in setOf("net_profit", "closing_capital", "pres_profit", "adv_paid_total")),
                        PdfTableCell(if (f.sourceType == Step7B3Constants.SOURCE_MANUAL) "Manual" else "Books"),
                        PdfTableCell(detailText)
                    ),
                    exportValues = listOf("${sec.title} — ${f.label}", exportVal, f.sourceType, detailText)
                )
            }
        }

        return ReportPdfDocumentSpec(
            reportId = "tax_itr_data_sheet",
            title = "ITR DATA SHEET (${ctx.periodHeading.uppercase(Locale.ENGLISH)})",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • Form Hint: ${report.formHint.suggestedFormTitle}",
            kpiBoxes = listOf(
                ReportKpiBox("Net Turnover", fmtRupee(report.pnlReport.netSalesPaise), "Profit & Loss"),
                ReportKpiBox("Books Net Profit", fmtRupee(report.pnlReport.netProfitPaise), "P&L Statement"),
                ReportKpiBox("Total Assets", fmtRupee(report.balanceSheet.totalAssetsPaise), if (report.balanceSheet.isBalanced) "Balanced" else "Check diff"),
                ReportKpiBox("Tax Paid + TDS", fmtRupee(report.advanceTaxReport.totalAdvanceTaxPaidPaise + report.advanceTaxReport.tdsCreditPaise), "Credits & Challans")
            ),
            columns = columns,
            rows = rows,
            fileNameBase = "ITR_Data_Sheet_${ctx.fyCode.replace(" ", "_")}",
            forceLandscape = true,
            notesFooter = disclaimerFooter(report, "Prepared offline by Vanijya as CA/owner support data. Vanijya does not file income-tax returns.")
        )
    }

    /**
     * Builds the `00_Index.pdf` cover & master table of contents for the CA Pack ZIP.
     * Every row matches an actual file written into the ZIP, including rendered PDF page counts.
     */
    fun buildCaPackIndexPdfSpec(
        company: CompanyEntity?,
        setting: TaxSettingEntity,
        itrReport: ItrDataSheetReport,
        checklist: FyEndChecklistReport,
        manifest: List<CaPackManifestEntry>,
        stockCostingMethod: StockCostingMethod,
        isPasswordProtected: Boolean,
        generatedAtMs: Long = System.currentTimeMillis()
    ): ReportPdfDocumentSpec {
        val ctx = itrReport.lawContext
        val pan = setting.pan.ifBlank { company?.pan.orEmpty() }.ifBlank { "Not entered" }
        val gstin = company?.gstin.orEmpty().ifBlank { "Unregistered / Non-GST" }
        val genDateStr = dateTimeFmt.format(Date(generatedAtMs))

        val tocColumns = listOf(
            PdfTableColumn("ZIP Path / File Name", 40f, PdfCellAlign.LEFT),
            PdfTableColumn("Description", 36f, PdfCellAlign.LEFT),
            PdfTableColumn("Format", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Pages / Size", 14f, PdfCellAlign.RIGHT)
        )

        val tocRows = mutableListOf<ReportDataRow>()
        val grouped = manifest.groupBy { it.folderLabel }
        grouped.forEach { (folder, entries) ->
            tocRows += ReportDataRow(
                cells = listOf(
                    PdfTableCell(folder, bold = true),
                    PdfTableCell("${entries.size} file(s) in section", bold = true),
                    PdfTableCell("—"),
                    PdfTableCell("${entries.sumOf { it.pageCount }.takeIf { it > 0 }?.let { "$it pg" } ?: "—"}")
                ),
                exportValues = listOf(folder, "${entries.size} file(s)", "", ""),
                style = PdfTableRowStyle(kind = PdfTableRowKind.GROUP_HEADER, forceBold = true)
            )
            entries.forEach { e ->
                val pageOrSize = buildString {
                    if (e.pageCount > 0) append("${e.pageCount} pg")
                    if (e.sizeBytes > 0L) {
                        if (isNotEmpty()) append(" • ")
                        append(formatBytesCompact(e.sizeBytes))
                    }
                    if (isEmpty()) append("—")
                }
                tocRows += ReportDataRow(
                    cells = listOf(
                        PdfTableCell(e.zipPath),
                        PdfTableCell(e.description),
                        PdfTableCell(e.format),
                        PdfTableCell(pageOrSize)
                    ),
                    exportValues = listOf(e.zipPath, e.description, e.format, pageOrSize)
                )
            }
        }

        // Extra Section 1: FY-End Readiness Checklist Summary
        val checklistSection = ReportSubTableSection(
            sectionTitle = "FY-END CHECKLIST SUMMARY (${checklist.summaryLine})",
            columns = listOf(
                PdfTableColumn("Check Item", 30f, PdfCellAlign.LEFT),
                PdfTableColumn("Status", 18f, PdfCellAlign.CENTER),
                PdfTableColumn("Observation / Details", 52f, PdfCellAlign.LEFT)
            ),
            rows = checklist.items.map { item ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(item.title, bold = true),
                        PdfTableCell(item.status.label),
                        PdfTableCell(item.subtitle)
                    ),
                    exportValues = listOf(item.title, item.status.label, item.subtitle)
                )
            }
        )

        // Extra Section 2: Accounting & Tax Assumptions, Settings & Rate Tables Used
        val assumptionsRows = listOf(
            Triple("Business Name / PAN / GSTIN", "${company?.businessName ?: "Business"} | PAN: $pan | GSTIN: $gstin", "Company Profile"),
            Triple("Applicable Law & Period", "${ctx.actDisplayName} — ${ctx.periodHeading}", "Law Version Resolver"),
            Triple("Constitution & Tax Regime", "${setting.constitution} | ${setting.taxRegime} Regime", "Tax Details"),
            Triple("Return Form Hint (Not Advice)", itrReport.formHint.suggestedFormTitle, "Hint Only"),
            Triple("Stock Valuation Method", stockCostingMethod.name, "Inventory Settings"),
            Triple("P&L Depreciation Basis", if (setting.useTaxDepreciationInPnl) "Tax Block WDV (${itrReport.depreciationReport.depreciationSectionRef})" else "Book Depreciation (WDV/SLM)", "Half-rate < ${setting.depreciationHalfYearDays} days"),
            Triple("Presumptive Scheme & GST Switch", "${if (setting.presumptiveEnabled) "Enabled (${itrReport.presumptiveReport.activeSectionRef})" else "Disabled"} | GST in Turnover: ${if (setting.includeGstInTurnover) "Included" else "Excluded"}", "Editable Data"),
            Triple("Challan Posting Rule", if (setting.challanAsTaxExpense) "Posted as Tax Expense" else "Posted as Owner Drawings (excluded from P&L)", "Advance Tax Settings"),
            Triple("Health & Education Cess / Rebate", "${setting.cessBps / 100.0}% Cess | Rebate Limit: ${fmtRupee(if (setting.taxRegime == Step7B2Constants.REGIME_NEW) setting.rebateLimitNewPaise else setting.rebateLimitOldPaise)}", "Editable Rate Tables"),
            Triple("ZIP Archive Security & Generated", "${if (isPasswordProtected) "Password-Protected (WinZip AES-256)" else "Standard Unencrypted ZIP"} • Generated $genDateStr", "Offline Export")
        )
        val assumptionsSection = ReportSubTableSection(
            sectionTitle = "ACCOUNTING & TAX ASSUMPTIONS, METHODS AND NOTES",
            columns = listOf(
                PdfTableColumn("Parameter / Assumption", 32f, PdfCellAlign.LEFT),
                PdfTableColumn("Applied Value", 48f, PdfCellAlign.LEFT),
                PdfTableColumn("Basis", 20f, PdfCellAlign.LEFT)
            ),
            rows = assumptionsRows.map { (k, v, b) ->
                ReportDataRow(
                    cells = listOf(PdfTableCell(k, bold = true), PdfTableCell(v), PdfTableCell(b)),
                    exportValues = listOf(k, v, b)
                )
            }
        )

        val totalPdfPages = manifest.sumOf { it.pageCount }
        return ReportPdfDocumentSpec(
            reportId = "ca_pack_index",
            title = "VANIJYA CA PACK — MASTER INDEX",
            periodLabel = ctx.periodHeading,
            filtersApplied = "${ctx.actDisplayName} • PAN: $pan • GSTIN: $gstin • Generated: $genDateStr",
            kpiBoxes = listOf(
                ReportKpiBox("Total Files", "${manifest.size + 1}", "Incl. 00_Index.pdf"),
                ReportKpiBox("PDF Pages", "$totalPdfPages+", "Across workpapers"),
                ReportKpiBox("Checklist", "${checklist.doneCount}/${checklist.items.size} Done", "${checklist.attentionCount} attention"),
                ReportKpiBox("Net Profit", fmtRupee(itrReport.pnlReport.netProfitPaise), "Books P&L")
            ),
            columns = tocColumns,
            rows = tocRows,
            extraSections = listOf(checklistSection, assumptionsSection),
            fileNameBase = "00_Index",
            forceLandscape = true,
            notesFooter = "${ctx.actDisplayName} (${ctx.periodHeading}). ${Step7B2Constants.TAX_DISCLAIMER_NOTE}. Vanijya prepares organised offline workpapers and does not file returns."
        )
    }

    fun formatBytesCompact(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.ENGLISH, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.ENGLISH, "%.2f MB", mb)
    }
}
