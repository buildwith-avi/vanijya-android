package com.example.core.pdf

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceRecoveryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollPaymentEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.PayslipEntity
import com.example.core.model.Money
import com.example.core.model.PayrollEngine
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Step 6B Live Payroll Report & Payslip Generators built exclusively on the shared
 * [VanijyaReportPdfEngine] and [GstAndPayrollReportPdfGenerators].
 *
 * Covers:
 * 1. Salary Register (live Room payroll_line, auto-landscape, handles 1 to 200+ staff)
 * 2. Payroll Cost Summary (by department & month with vector chart)
 * 3. Advance and Loan Ledger (live advance_loan + advance_recovery)
 * 4. PF / ESI / Professional Tax Summary (live employee + employer statutory challan)
 * 5. Employee Annual Summary (Indian Financial Year Apr–Mar month-by-month CA Form 16 helper)
 * 6. Salary Payments Report (disbursement register with cash/bank mode, ref & reversal status)
 * 7. PayslipEntity -> PayslipDocumentInput exact mapper + Bulk Payslips ZIP export & share
 */
object Step6BReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian().removePrefix("₹")
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian()
    private fun toRupeesDouble(paise: Long): Double = paise / 100.0

    /**
     * Converts a persisted [PayslipEntity] directly to [PayslipDocumentInput] using stored
     * integer-paise figures so the rendered PDF matches the approved payroll run to the exact paise.
     */
    fun toPayslipDocumentInput(payslip: PayslipEntity): PayslipDocumentInput {
        val (yr, mo) = Step6AConstants.parseMonthKey(payslip.monthKey)
        val monthLabel = Step6AConstants.formatMonthLabel(yr, mo)
        val earnings = PayrollEngine.parseBreakdownJson(payslip.earningsJson)
        val deductions = PayrollEngine.parseBreakdownJson(payslip.deductionsJson)
        val payDateStr = if (payslip.paymentDateMs > 0L) dateFmt.format(Date(payslip.paymentDateMs)) else ""
        return PayslipDocumentInput(
            payMonthLabel = monthLabel,
            payslipNumber = payslip.payslipNumber,
            employeeId = payslip.employeeCode.ifBlank { payslip.employeeId.take(8) },
            employeeName = payslip.employeeName,
            role = payslip.role.ifBlank { "Staff" },
            department = payslip.department.ifBlank { "General" },
            bankName = payslip.bankName,
            bankAccountNo = payslip.bankAccountMasked,
            bankIfsc = payslip.bankIfsc,
            panOrUan = payslip.panNumber,
            workingDays = payslip.workingDays,
            presentDays = payslip.presentDaysX10 / 10.0,
            leaveDays = (payslip.paidLeaveDaysX10 + payslip.unpaidLeaveDaysX10) / 10.0,
            paidLeaveDays = payslip.paidLeaveDaysX10 / 10.0,
            unpaidLeaveDays = payslip.unpaidLeaveDaysX10 / 10.0,
            overtimeHours = payslip.overtimeMinutes / 60.0,
            earnings = earnings,
            deductions = deductions,
            paymentStatus = payslip.paymentStatus,
            paymentMode = payslip.paymentMode,
            paymentDateStr = payDateStr,
            paymentReference = payslip.paymentReference,
            grossOverridePaise = payslip.grossEarningsPaise,
            deductionsOverridePaise = payslip.totalDeductionsPaise,
            netOverridePaise = payslip.netPayPaise,
            fileNameOverride = Step6BConstants.payslipFileName(yr, mo, payslip.employeeName)
        )
    }

    /**
     * Generates a single Payslip PDF from a [PayslipEntity] with exact naming
     * `Payslip_Nov-2026_Ravi-Kumar.pdf`.
     */
    fun generatePayslipPdfFromEntity(
        context: Context,
        company: CompanyEntity?,
        payslip: PayslipEntity,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val input = toPayslipDocumentInput(payslip)
        return GstAndPayrollReportPdfGenerators.generatePayslipPdf(
            context = context,
            company = company,
            payslip = input,
            printSettings = printSettings,
            outputFileOverride = outputFileOverride
        )
    }

    /**
     * Exports all payslips for a payroll run into a single `.zip` archive in the app's export
     * cache directory (offline, backup-safe, FileProvider-shareable).
     */
    fun exportAllPayslipsZip(
        context: Context,
        company: CompanyEntity?,
        payslips: List<PayslipEntity>,
        year: Int,
        month1Based: Int,
        printSettings: PdfPrintSettings = PdfPrintSettings()
    ): File {
        val monthShort = Step6BConstants.shortMonthLabel(year, month1Based)
        val zipFile = VanijyaPdfPrintAndShareHelper.resolveExportFile(
            context,
            "Payslips_${monthShort}.zip"
        )
        val tempDir = File(context.cacheDir, "payslips_zip_tmp_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                val usedNames = mutableSetOf<String>()
                payslips.filter { !it.isDeleted }.forEachIndexed { idx, slip ->
                    val baseName = Step6BConstants.payslipFileName(year, month1Based, slip.employeeName)
                    val uniqueName = if (usedNames.add(baseName)) {
                        baseName
                    } else {
                        baseName.removeSuffix(".pdf") + "_${idx + 1}.pdf"
                    }
                    val pdfFile = File(tempDir, uniqueName)
                    generatePayslipPdfFromEntity(
                        context = context,
                        company = company,
                        payslip = slip,
                        printSettings = printSettings,
                        outputFileOverride = pdfFile
                    )
                    if (pdfFile.exists() && pdfFile.length() > 0L) {
                        zos.putNextEntry(ZipEntry(uniqueName))
                        FileInputStream(pdfFile).use { fis -> fis.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }
        } finally {
            tempDir.deleteRecursively()
        }
        return zipFile
    }

    fun shareZipFile(context: Context, zipFile: File, title: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share $title"))
        }
    }

    // =========================================================================
    // 1. LIVE SALARY REGISTER (Auto-Landscape A4)
    // =========================================================================
    fun buildLiveSalaryRegisterSpec(
        payrollLines: List<PayrollLineEntity>,
        monthKey: String,
        departmentFilter: String = "All"
    ): ReportPdfDocumentSpec {
        val (yr, mo) = Step6AConstants.parseMonthKey(monthKey)
        val monthLabel = Step6AConstants.formatMonthLabel(yr, mo)
        val filtered = payrollLines.filter { line ->
            !line.isDeleted &&
                line.lineStatus != Step6BConstants.LINE_SKIPPED &&
                (monthKey.isBlank() || line.monthKey == monthKey) &&
                (departmentFilter == "All" || line.department.equals(departmentFilter, ignoreCase = true))
        }.sortedBy { it.employeeName }

        val rowsInput = filtered.map { toSalaryRegisterRow(it) }
        val base = GstAndPayrollReportPdfGenerators.buildSalaryRegisterSpec(rowsInput, monthLabel)
        val filterNote = buildString {
            append("${filtered.size} Staff • $monthLabel")
            if (departmentFilter != "All") append(" • Dept: $departmentFilter")
        }
        return base.copy(
            filtersApplied = filterNote,
            fileNameBase = "Salary-Register_${Step6BConstants.shortMonthLabel(yr, mo)}"
        )
    }

    private fun toSalaryRegisterRow(line: PayrollLineEntity): SalaryRegisterRowInput {
        val totalAllowances = line.otherAllowancesPaise + line.bonusPaise + line.incentivePaise + line.arrearsPaise
        return SalaryRegisterRowInput(
            employeeId = line.employeeCode.ifBlank { line.employeeId.take(8) },
            employeeName = line.employeeName,
            role = line.role.ifBlank { line.department },
            workingDays = line.workingDays,
            presentDays = line.payableDaysX10 / 10.0,
            basicPaise = line.earnedBasicPaise,
            hraPaise = line.hraPaise,
            allowancesPaise = totalAllowances,
            overtimePaise = line.overtimePayPaise,
            pfEmployeePaise = line.pfEmployeePaise,
            pfEmployerPaise = line.pfEmployerPaise,
            esiEmployeePaise = line.esiEmployeePaise,
            esiEmployerPaise = line.esiEmployerPaise,
            ptPaise = line.ptPaise + line.tdsPaise + line.otherDeductionsPaise,
            advanceDeductionPaise = line.advanceRecoveryPaise
        )
    }

    // =========================================================================
    // 2. PAYROLL COST SUMMARY (By Department & Month with Vector Chart)
    // =========================================================================
    fun buildPayrollCostSummarySpec(
        payrollRuns: List<PayrollRunEntity>,
        payrollLines: List<PayrollLineEntity>,
        periodLabel: String,
        departmentFilter: String = "All"
    ): ReportPdfDocumentSpec {
        val activeLines = payrollLines.filter { line ->
            !line.isDeleted &&
                line.lineStatus != Step6BConstants.LINE_SKIPPED &&
                (departmentFilter == "All" || line.department.equals(departmentFilter, ignoreCase = true))
        }

        val columns = listOf(
            PdfTableColumn("Month", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Department", 19f, PdfCellAlign.LEFT),
            PdfTableColumn("Staff", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Gross (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Deductions", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Net Pay (₹)", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Emplr PF+ESI", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Total CTC (₹)", 12f, PdfCellAlign.RIGHT)
        )

        val grouped = activeLines
            .groupBy { it.monthKey to it.department.ifBlank { "General" } }
            .entries
            .sortedWith(compareByDescending<Map.Entry<Pair<String, String>, List<PayrollLineEntity>>> { it.key.first }.thenBy { it.key.second })

        val rows = grouped.map { (key, list) ->
            val (mk, dept) = key
            val (yr, mo) = Step6AConstants.parseMonthKey(mk)
            val mShort = Step6BConstants.shortMonthLabel(yr, mo)
            val gross = list.sumOf { it.grossEarningsPaise }
            val ded = list.sumOf { it.totalDeductionsPaise }
            val net = list.sumOf { it.netPayPaise }
            val emplr = list.sumOf { it.pfEmployerPaise + it.esiEmployerPaise }
            val ctc = gross + emplr
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(mShort, bold = true),
                    PdfTableCell(dept),
                    PdfTableCell("${list.size}"),
                    PdfTableCell(fmtAmt(gross)),
                    PdfTableCell(fmtAmt(ded)),
                    PdfTableCell(fmtAmt(net), bold = true),
                    PdfTableCell(fmtAmt(emplr)),
                    PdfTableCell(fmtAmt(ctc), bold = true, textColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
                ),
                exportValues = listOf(mShort, dept, list.size, toRupeesDouble(gross), toRupeesDouble(ded), toRupeesDouble(net), toRupeesDouble(emplr), toRupeesDouble(ctc))
            )
        }

        val deptSlices = activeLines
            .groupBy { it.department.ifBlank { "General" } }
            .map { (dept, list) -> dept to list.sumOf { it.grossEarningsPaise + it.pfEmployerPaise + it.esiEmployerPaise } }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .take(8)

        val chart: ReportChartSpec? = if (deptSlices.isNotEmpty()) {
            ReportChartSpec.HorizontalSplitChart(
                title = "Payroll Cost by Department (Gross + Employer Contributions)",
                slices = deptSlices
            )
        } else null

        val totGross = activeLines.sumOf { it.grossEarningsPaise }
        val totDed = activeLines.sumOf { it.totalDeductionsPaise }
        val totNet = activeLines.sumOf { it.netPayPaise }
        val totEmplr = activeLines.sumOf { it.pfEmployerPaise + it.esiEmployerPaise }
        val totCtc = totGross + totEmplr
        val runCount = payrollRuns.count { !it.isDeleted }

        return ReportPdfDocumentSpec(
            reportId = "payroll_cost_summary",
            title = "Payroll Cost Summary",
            periodLabel = periodLabel,
            filtersApplied = "$runCount Payroll Run(s) • Dept: $departmentFilter",
            kpiBoxes = listOf(
                ReportKpiBox("Total Gross", fmtRupee(totGross)),
                ReportKpiBox("Employer PF+ESI", fmtRupee(totEmplr)),
                ReportKpiBox("Total Net Pay", fmtRupee(totNet), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Cost (CTC)", fmtRupee(totCtc))
            ),
            chart = chart,
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${grouped.size} Groups", bold = true),
                PdfTableCell("${activeLines.size}", bold = true),
                PdfTableCell(fmtAmt(totGross), bold = true),
                PdfTableCell(fmtAmt(totDed), bold = true),
                PdfTableCell(fmtAmt(totNet), bold = true),
                PdfTableCell(fmtAmt(totEmplr), bold = true),
                PdfTableCell(fmtAmt(totCtc), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${grouped.size} Groups", activeLines.size, toRupeesDouble(totGross), toRupeesDouble(totDed), toRupeesDouble(totNet), toRupeesDouble(totEmplr), toRupeesDouble(totCtc)),
            emptyMessage = "No payroll runs recorded yet. Run monthly payroll in the Staff tab.",
            fileNameBase = "Payroll-Cost-Summary"
        )
    }

    // =========================================================================
    // 3. LIVE ADVANCE AND LOAN LEDGER
    // =========================================================================
    fun buildLiveAdvanceLedgerSpec(
        advances: List<AdvanceLoanEntity>,
        recoveries: List<AdvanceRecoveryEntity>,
        periodLabel: String,
        departmentFilter: String = "All",
        employeeIdFilter: String? = null
    ): ReportPdfDocumentSpec {
        val filteredAdvs = advances.filter { adv ->
            !adv.isDeleted &&
                (departmentFilter == "All" || adv.department.equals(departmentFilter, ignoreCase = true)) &&
                (employeeIdFilter.isNullOrBlank() || adv.employeeId == employeeIdFilter)
        }
        val advIds = filteredAdvs.map { it.id }.toSet()
        val entries = mutableListOf<StaffAdvanceLedgerRowInput>()
        filteredAdvs.forEach { adv ->
            entries.add(
                StaffAdvanceLedgerRowInput(
                    dateMs = adv.advanceDateMs,
                    employeeId = adv.employeeCode.ifBlank { adv.employeeId.take(8) },
                    employeeName = adv.employeeName,
                    entryType = "ADVANCE_GIVEN",
                    remarks = buildString {
                        append(Step6BConstants.recoveryPlanLabel(adv.recoveryPlan))
                        if (adv.note.isNotBlank()) append(" • ${adv.note}")
                    },
                    givenPaise = adv.amountPaise,
                    recoveredPaise = 0L
                )
            )
        }
        recoveries.filter { !it.isDeleted && it.advanceLoanId in advIds }.forEach { rec ->
            val adv = filteredAdvs.firstOrNull { it.id == rec.advanceLoanId }
            entries.add(
                StaffAdvanceLedgerRowInput(
                    dateMs = rec.recoveryDateMs,
                    employeeId = adv?.employeeCode?.ifBlank { rec.employeeId.take(8) } ?: rec.employeeId.take(8),
                    employeeName = rec.employeeName,
                    entryType = if (rec.recoverySource == Step6BConstants.RECOVERY_PAYROLL_AUTO) "SALARY_RECOVERY" else "CASH_RETURN",
                    remarks = rec.note.ifBlank { if (rec.monthKey.isNotBlank()) "Payroll ${rec.monthKey}" else rec.paymentMode },
                    givenPaise = 0L,
                    recoveredPaise = rec.amountPaise
                )
            )
        }
        return GstAndPayrollReportPdfGenerators.buildAdvanceLedgerSpec(entries, periodLabel)
    }

    // =========================================================================
    // 4. LIVE PF / ESI / PROFESSIONAL TAX SUMMARY
    // =========================================================================
    fun buildLivePfEsiPtSummarySpec(
        payrollLines: List<PayrollLineEntity>,
        monthKey: String,
        departmentFilter: String = "All"
    ): ReportPdfDocumentSpec {
        val (yr, mo) = Step6AConstants.parseMonthKey(monthKey)
        val monthLabel = Step6AConstants.formatMonthLabel(yr, mo)
        val filtered = payrollLines.filter { line ->
            !line.isDeleted &&
                line.lineStatus != Step6BConstants.LINE_SKIPPED &&
                (monthKey.isBlank() || line.monthKey == monthKey) &&
                (departmentFilter == "All" || line.department.equals(departmentFilter, ignoreCase = true))
        }.sortedBy { it.employeeName }
        val rowsInput = filtered.map { line ->
            SalaryRegisterRowInput(
                employeeId = line.employeeCode.ifBlank { line.employeeId.take(8) },
                employeeName = line.employeeName,
                role = line.role,
                workingDays = line.workingDays,
                presentDays = line.payableDaysX10 / 10.0,
                basicPaise = line.earnedBasicPaise,
                hraPaise = line.hraPaise,
                allowancesPaise = line.otherAllowancesPaise,
                overtimePaise = line.overtimePayPaise,
                pfEmployeePaise = line.pfEmployeePaise,
                pfEmployerPaise = line.pfEmployerPaise,
                esiEmployeePaise = line.esiEmployeePaise,
                esiEmployerPaise = line.esiEmployerPaise,
                ptPaise = line.ptPaise,
                advanceDeductionPaise = line.advanceRecoveryPaise
            )
        }
        return GstAndPayrollReportPdfGenerators.buildPfEsiPtSummarySpec(rowsInput, monthLabel)
            .copy(
                notesFooter = "Verify statutory PF, ESI and Professional Tax rates & challan filing deadlines with a qualified professional.",
                fileNameBase = "PF-ESI-PT-Summary_${Step6BConstants.shortMonthLabel(yr, mo)}"
            )
    }

    // =========================================================================
    // 5. EMPLOYEE ANNUAL SUMMARY (Financial Year Apr–Mar, CA Form 16 Helper)
    // =========================================================================
    fun buildEmployeeAnnualSummarySpec(
        employees: List<EmployeeEntity>,
        payrollLines: List<PayrollLineEntity>,
        employeeIdFilter: String? = null,
        fyStartYear: Int = defaultCurrentFyStartYear()
    ): ReportPdfDocumentSpec {
        val fyMonthKeys = (4..12).map { Step6AConstants.toMonthKey(fyStartYear, it) } +
            (1..3).map { Step6AConstants.toMonthKey(fyStartYear + 1, it) }
        val fyLabel = "FY $fyStartYear-${(fyStartYear + 1).toString().takeLast(2)}"

        val targetEmp = employees.firstOrNull { !it.isDeleted && it.id == employeeIdFilter }
            ?: employees.firstOrNull { !it.isDeleted }

        val fyLines = payrollLines.filter { line ->
            !line.isDeleted &&
                line.lineStatus != Step6BConstants.LINE_SKIPPED &&
                line.monthKey in fyMonthKeys &&
                (targetEmp == null || employeeIdFilter.isNullOrBlank() || line.employeeId == targetEmp.id)
        }

        val columns = listOf(
            PdfTableColumn("Month", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Employee", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("Gross (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("PF (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("ESI (₹)", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("PT (₹)", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("TDS (₹)", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Other/Adv", 9f, PdfCellAlign.RIGHT),
            PdfTableColumn("Net Pay (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Paid (₹)", 9f, PdfCellAlign.RIGHT)
        )

        val rows = fyLines.sortedWith(compareBy<PayrollLineEntity> { it.monthKey }.thenBy { it.employeeName }).map { line ->
            val (yr, mo) = Step6AConstants.parseMonthKey(line.monthKey)
            val mShort = Step6BConstants.shortMonthLabel(yr, mo)
            val otherAdv = line.otherDeductionsPaise + line.advanceRecoveryPaise
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(mShort, bold = true),
                    PdfTableCell(line.employeeName, subText = line.employeeCode),
                    PdfTableCell(fmtAmt(line.grossEarningsPaise)),
                    PdfTableCell(fmtAmt(line.pfEmployeePaise)),
                    PdfTableCell(fmtAmt(line.esiEmployeePaise)),
                    PdfTableCell(fmtAmt(line.ptPaise)),
                    PdfTableCell(fmtAmt(line.tdsPaise)),
                    PdfTableCell(fmtAmt(otherAdv)),
                    PdfTableCell(fmtAmt(line.netPayPaise), bold = true),
                    PdfTableCell(fmtAmt(line.paidPaise), textColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
                ),
                exportValues = listOf(mShort, line.employeeName, toRupeesDouble(line.grossEarningsPaise), toRupeesDouble(line.pfEmployeePaise), toRupeesDouble(line.esiEmployeePaise), toRupeesDouble(line.ptPaise), toRupeesDouble(line.tdsPaise), toRupeesDouble(otherAdv), toRupeesDouble(line.netPayPaise), toRupeesDouble(line.paidPaise))
            )
        }

        val totGross = fyLines.sumOf { it.grossEarningsPaise }
        val totPf = fyLines.sumOf { it.pfEmployeePaise }
        val totEsi = fyLines.sumOf { it.esiEmployeePaise }
        val totPt = fyLines.sumOf { it.ptPaise }
        val totTds = fyLines.sumOf { it.tdsPaise }
        val totOther = fyLines.sumOf { it.otherDeductionsPaise + it.advanceRecoveryPaise }
        val totNet = fyLines.sumOf { it.netPayPaise }
        val totPaid = fyLines.sumOf { it.paidPaise }

        val empLabel = if (!employeeIdFilter.isNullOrBlank() && targetEmp != null) {
            "${targetEmp.fullName} (${targetEmp.employeeCode})${if (targetEmp.panNumber.isNotBlank()) " • PAN: ${targetEmp.panNumber}" else ""}"
        } else {
            "All Employees • $fyLabel (Form 16 Helper)"
        }

        return ReportPdfDocumentSpec(
            reportId = "employee_annual_summary",
            title = "Employee Annual Summary ($fyLabel)",
            periodLabel = fyLabel,
            filtersApplied = empLabel,
            kpiBoxes = listOf(
                ReportKpiBox("Annual Gross", fmtRupee(totGross)),
                ReportKpiBox("PF + PT", fmtRupee(totPf + totPt)),
                ReportKpiBox("Total TDS", fmtRupee(totTds)),
                ReportKpiBox("Annual Net Pay", fmtRupee(totNet), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("FY TOTAL", bold = true),
                PdfTableCell("${fyLines.size} months", bold = true),
                PdfTableCell(fmtAmt(totGross), bold = true),
                PdfTableCell(fmtAmt(totPf), bold = true),
                PdfTableCell(fmtAmt(totEsi), bold = true),
                PdfTableCell(fmtAmt(totPt), bold = true),
                PdfTableCell(fmtAmt(totTds), bold = true),
                PdfTableCell(fmtAmt(totOther), bold = true),
                PdfTableCell(fmtAmt(totNet), bold = true),
                PdfTableCell(fmtAmt(totPaid), bold = true)
            ),
            footerExportValues = listOf("FY TOTAL", "${fyLines.size} months", toRupeesDouble(totGross), toRupeesDouble(totPf), toRupeesDouble(totEsi), toRupeesDouble(totPt), toRupeesDouble(totTds), toRupeesDouble(totOther), toRupeesDouble(totNet), toRupeesDouble(totPaid)),
            notesFooter = "Annual payroll summary for CA Form 16 / income tax preparation. Verify final tax computation with a professional.",
            emptyMessage = "No payroll entries recorded for $fyLabel.",
            fileNameBase = "Employee-Annual-Summary_$fyLabel"
        )
    }

    // =========================================================================
    // 6. SALARY PAYMENTS REPORT (Disbursement Register)
    // =========================================================================
    fun buildSalaryPaymentsReportSpec(
        payments: List<PayrollPaymentEntity>,
        periodLabel: String,
        monthKeyFilter: String = ""
    ): ReportPdfDocumentSpec {
        val filtered = payments.filter { p ->
            !p.isDeleted && (monthKeyFilter.isBlank() || p.monthKey == monthKeyFilter)
        }.sortedByDescending { it.paymentDateMs }

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Employee", 20f, PdfCellAlign.LEFT),
            PdfTableColumn("Month", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Mode", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Account", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Reference", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Status", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Amount (₹)", 12f, PdfCellAlign.RIGHT)
        )

        val rows = filtered.map { p ->
            val dStr = dateFmt.format(Date(p.paymentDateMs))
            val (yr, mo) = Step6AConstants.parseMonthKey(p.monthKey)
            val mShort = Step6BConstants.shortMonthLabel(yr, mo)
            val acct = if (p.paymentMode.equals("CASH", ignoreCase = true)) "Cash in Hand" else p.bankAccountName.ifBlank { "Bank" }
            val statusStr = if (p.isReversed) "Reversed" else "Paid"
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(p.employeeName, bold = true),
                    PdfTableCell(mShort),
                    PdfTableCell(p.paymentMode),
                    PdfTableCell(acct),
                    PdfTableCell(p.referenceNo.ifBlank { "-" }),
                    PdfTableCell(statusStr, textColor = if (p.isReversed) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                    PdfTableCell(fmtAmt(p.amountPaise), bold = !p.isReversed)
                ),
                exportValues = listOf(dStr, p.employeeName, mShort, p.paymentMode, acct, p.referenceNo, statusStr, toRupeesDouble(p.amountPaise))
            )
        }

        val activePayments = filtered.filter { !it.isReversed }
        val reversedPayments = filtered.filter { it.isReversed }
        val totalPaid = activePayments.sumOf { it.amountPaise }
        val totalCash = activePayments.filter { it.paymentMode.equals("CASH", ignoreCase = true) }.sumOf { it.amountPaise }
        val totalBank = totalPaid - totalCash

        return ReportPdfDocumentSpec(
            reportId = "salary_payments_report",
            title = "Salary Payments Report",
            periodLabel = periodLabel,
            filtersApplied = "${activePayments.size} Paid • ${reversedPayments.size} Reversed",
            kpiBoxes = listOf(
                ReportKpiBox("Total Disbursed", fmtRupee(totalPaid), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Via Bank / UPI", fmtRupee(totalBank)),
                ReportKpiBox("Via Cash", fmtRupee(totalCash)),
                ReportKpiBox("Reversed", "${reversedPayments.size}")
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("NET PAID", bold = true),
                PdfTableCell("${activePayments.size} txns", bold = true),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totalPaid), bold = true)
            ),
            footerExportValues = listOf("NET PAID", "${activePayments.size} txns", "", "", "", "", "", toRupeesDouble(totalPaid)),
            emptyMessage = "No salary payments recorded for $periodLabel.",
            fileNameBase = "Salary-Payments-Report"
        )
    }

    fun defaultCurrentFyStartYear(nowMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val mo = cal.get(Calendar.MONTH) + 1
        val yr = cal.get(Calendar.YEAR)
        return if (mo >= 4) yr else yr - 1
    }
}
