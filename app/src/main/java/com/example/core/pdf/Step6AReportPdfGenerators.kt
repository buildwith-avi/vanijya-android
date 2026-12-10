package com.example.core.pdf

import com.example.core.database.AttendanceEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.model.AttendanceCalculator
import com.example.core.model.Money
import com.example.core.model.SalaryStructureCalculator
import com.example.core.model.StaffValidators
import com.example.core.model.Step6AConstants
import java.util.Calendar
import java.util.Locale

/**
 * Step 6A Report Specifications routed through the shared [VanijyaReportPdfEngine]
 * (header band, period & filters, accent header row, bold totals, repeating header on every page,
 * "Page X of Y", plus automatic .xlsx and CSV exports).
 *
 * Covers:
 * 1. Daily Attendance
 * 2. Monthly Attendance Sheet (feeds into existing GstAndPayrollReportPdfGenerators.generateAttendanceCalendarPdf)
 * 3. Employee Attendance Summary
 * 4. Leave Balance
 * 5. Employee List
 */
object Step6AReportPdfGenerators {

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(decimals = 2, includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(decimals = 2, includeSymbol = true)
    private fun toRupees(paise: Long): Double = paise / 100.0

    fun toCalendarGridRows(
        employees: List<EmployeeEntity>,
        attendanceRecords: List<AttendanceEntity>,
        holidays: List<HolidayEntity>,
        year: Int,
        month1Based: Int,
        departmentFilter: String = "All"
    ): List<EmployeeAttendanceRowInput> {
        val active = employees
            .filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            .filter { departmentFilter == "All" || it.department.equals(departmentFilter, ignoreCase = true) }
            .sortedBy { it.fullName.lowercase() }

        return active.map { emp ->
            val totals = AttendanceCalculator.computeEmployeeMonthlyTotals(emp, year, month1Based, attendanceRecords, holidays)
            val statusMap = totals.dayStatusMap.mapValues { (_, resolved) ->
                when (resolved.effectiveStatus) {
                    Step6AConstants.ATT_PRESENT, Step6AConstants.ATT_LATE -> AttendanceDayStatus.PRESENT
                    Step6AConstants.ATT_ABSENT -> AttendanceDayStatus.ABSENT
                    Step6AConstants.ATT_HALF_DAY -> AttendanceDayStatus.HALF_DAY
                    Step6AConstants.ATT_PAID_LEAVE, Step6AConstants.ATT_UNPAID_LEAVE -> AttendanceDayStatus.LEAVE
                    Step6AConstants.ATT_HOLIDAY, Step6AConstants.ATT_WEEKLY_OFF -> AttendanceDayStatus.WEEK_OFF
                    else -> AttendanceDayStatus.UNMARKED
                }
            }
            EmployeeAttendanceRowInput(
                employeeId = emp.employeeCode,
                employeeName = emp.fullName,
                role = emp.role.ifBlank { emp.department },
                dailyStatuses = statusMap,
                overtimeHours = totals.overtimeMinutes / 60.0
            )
        }
    }

    // 1. DAILY ATTENDANCE
    fun buildDailyAttendanceSpec(
        employees: List<EmployeeEntity>,
        attendanceRecords: List<AttendanceEntity>,
        holidays: List<HolidayEntity>,
        dateKey: Int = Step6AConstants.toDateKey(System.currentTimeMillis()),
        departmentFilter: String = "All",
        statusFilter: String = "All"
    ): ReportPdfDocumentSpec {
        val active = employees
            .filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            .filter { departmentFilter == "All" || it.department.equals(departmentFilter, ignoreCase = true) }
            .sortedBy { it.fullName.lowercase() }

        val attMap = attendanceRecords
            .filter { !it.isDeleted && it.dateKey == dateKey }
            .associateBy { it.employeeId to it.dateKey }
        val holMap = holidays.filter { !it.isDeleted }.associateBy { it.dateKey }

        val resolvedList = active.map { emp ->
            emp to AttendanceCalculator.resolveDayAttendance(emp, dateKey, attMap, holMap)
        }.filter { (_, res) ->
            statusFilter == "All" || res.effectiveStatus.equals(statusFilter, ignoreCase = true)
        }

        val presentCount = resolvedList.count { it.second.effectiveStatus == Step6AConstants.ATT_PRESENT || it.second.effectiveStatus == Step6AConstants.ATT_LATE }
        val absentCount = resolvedList.count { it.second.effectiveStatus == Step6AConstants.ATT_ABSENT }
        val leaveCount = resolvedList.count { it.second.effectiveStatus == Step6AConstants.ATT_PAID_LEAVE || it.second.effectiveStatus == Step6AConstants.ATT_UNPAID_LEAVE }
        val totalOtMin = resolvedList.sumOf { it.second.explicitRecord?.overtimeMinutes ?: 0 }

        val columns = listOf(
            PdfTableColumn("Emp ID", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Employee Name", 23f, PdfCellAlign.LEFT),
            PdfTableColumn("Department", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Status", 14f, PdfCellAlign.CENTER),
            PdfTableColumn("Check-In", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Check-Out", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("OT (hrs)", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Note", 10f, PdfCellAlign.LEFT)
        )

        val rows = resolvedList.map { (emp, res) ->
            val rec = res.explicitRecord
            val statusLabel = Step6AConstants.attendanceLabel(res.effectiveStatus)
            val otHrs = (rec?.overtimeMinutes ?: 0) / 60.0
            val noteText = rec?.note?.ifBlank { res.holidayName.orEmpty() } ?: res.holidayName.orEmpty()
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(emp.employeeCode),
                    PdfTableCell(emp.fullName, subText = emp.role, bold = true),
                    PdfTableCell(emp.department),
                    PdfTableCell(statusLabel, bold = true),
                    PdfTableCell(rec?.checkInTime?.ifBlank { "—" } ?: "—"),
                    PdfTableCell(rec?.checkOutTime?.ifBlank { "—" } ?: "—"),
                    PdfTableCell(if (otHrs > 0.0) "%.1f".format(Locale.US, otHrs) else "—"),
                    PdfTableCell(noteText.ifBlank { "—" })
                ),
                exportValues = listOf(
                    emp.employeeCode,
                    emp.fullName,
                    emp.department,
                    statusLabel,
                    rec?.checkInTime.orEmpty(),
                    rec?.checkOutTime.orEmpty(),
                    otHrs,
                    noteText
                )
            )
        }

        val dateLabel = Step6AConstants.formatDateKey(dateKey, "dd MMM yyyy")
        return ReportPdfDocumentSpec(
            reportId = "daily_attendance",
            title = "Daily Attendance Register",
            periodLabel = dateLabel,
            filtersApplied = "Dept: $departmentFilter • Status: $statusFilter",
            kpiBoxes = listOf(
                ReportKpiBox("Total Staff", "${resolvedList.size}"),
                ReportKpiBox("Present / Late", "$presentCount", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Absent", "$absentCount", valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Leave / OT", "$leaveCount L • ${Step6AConstants.formatOvertimeMinutes(totalOtMin)}")
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${resolvedList.size} Staff", bold = true),
                PdfTableCell(""),
                PdfTableCell("$presentCount P / $absentCount A", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell("%.1f".format(Locale.US, totalOtMin / 60.0), bold = true),
                PdfTableCell("")
            ),
            footerExportValues = listOf("TOTAL", resolvedList.size, "", "$presentCount P / $absentCount A", "", "", totalOtMin / 60.0, ""),
            emptyMessage = "No active employees found for $dateLabel.",
            fileNameBase = "Daily-Attendance-$dateKey"
        )
    }

    // 3. EMPLOYEE ATTENDANCE SUMMARY
    fun buildEmployeeAttendanceSummarySpec(
        employees: List<EmployeeEntity>,
        attendanceRecords: List<AttendanceEntity>,
        holidays: List<HolidayEntity>,
        year: Int,
        month1Based: Int,
        departmentFilter: String = "All"
    ): ReportPdfDocumentSpec {
        val active = employees
            .filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            .filter { departmentFilter == "All" || it.department.equals(departmentFilter, ignoreCase = true) }
            .sortedBy { it.fullName.lowercase() }

        val totalsList = active.map { emp ->
            emp to AttendanceCalculator.computeEmployeeMonthlyTotals(emp, year, month1Based, attendanceRecords, holidays)
        }

        val columns = listOf(
            PdfTableColumn("Emp ID", 10f, PdfCellAlign.LEFT),
            PdfTableColumn("Employee", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Dept", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Present", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Late", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Half", 7f, PdfCellAlign.RIGHT),
            PdfTableColumn("Absent", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Leave", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("HO/WO", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("OT (h)", 10f, PdfCellAlign.RIGHT)
        )

        val rows = totalsList.map { (emp, t) ->
            val otHrs = t.overtimeMinutes / 60.0
            val hoWo = t.holidayDays + t.weeklyOffDays
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(emp.employeeCode),
                    PdfTableCell(emp.fullName, subText = emp.role, bold = true),
                    PdfTableCell(emp.department),
                    PdfTableCell("${t.presentDays}", bold = true),
                    PdfTableCell("${t.lateDays}"),
                    PdfTableCell("${t.halfDays}"),
                    PdfTableCell("${t.absentDays}"),
                    PdfTableCell("${t.totalLeaveDays}"),
                    PdfTableCell("$hoWo"),
                    PdfTableCell("%.1f".format(Locale.US, otHrs))
                ),
                exportValues = listOf(
                    emp.employeeCode,
                    emp.fullName,
                    emp.department,
                    t.presentDays,
                    t.lateDays,
                    t.halfDays,
                    t.absentDays,
                    t.totalLeaveDays,
                    hoWo,
                    otHrs
                )
            )
        }

        val totP = totalsList.sumOf { it.second.presentDays }
        val totLt = totalsList.sumOf { it.second.lateDays }
        val totH = totalsList.sumOf { it.second.halfDays }
        val totA = totalsList.sumOf { it.second.absentDays }
        val totL = totalsList.sumOf { it.second.totalLeaveDays }
        val totHoWo = totalsList.sumOf { it.second.holidayDays + it.second.weeklyOffDays }
        val totOt = totalsList.sumOf { it.second.overtimeMinutes } / 60.0

        val monthLabel = Step6AConstants.formatMonthLabel(year, month1Based)
        return ReportPdfDocumentSpec(
            reportId = "employee_attendance_summary",
            title = "Employee Attendance Summary",
            periodLabel = monthLabel,
            filtersApplied = "Dept: $departmentFilter • ${active.size} Active Staff",
            kpiBoxes = listOf(
                ReportKpiBox("Total Staff", "${active.size}"),
                ReportKpiBox("Present Days", "${totP + totLt}", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Absent / Half", "$totA A • $totH H", valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Total OT", "%.1f hrs".format(Locale.US, totOt))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${active.size} Staff", bold = true),
                PdfTableCell(""),
                PdfTableCell("$totP", bold = true),
                PdfTableCell("$totLt", bold = true),
                PdfTableCell("$totH", bold = true),
                PdfTableCell("$totA", bold = true),
                PdfTableCell("$totL", bold = true),
                PdfTableCell("$totHoWo", bold = true),
                PdfTableCell("%.1f".format(Locale.US, totOt), bold = true)
            ),
            footerExportValues = listOf("TOTAL", active.size, "", totP, totLt, totH, totA, totL, totHoWo, totOt),
            emptyMessage = "No employee attendance summary data for $monthLabel.",
            fileNameBase = "Employee-Attendance-Summary-${year}_${month1Based}"
        )
    }

    // 4. LEAVE BALANCE
    fun buildLeaveBalanceSpec(
        employees: List<EmployeeEntity>,
        leaveTypes: List<LeaveTypeEntity>,
        leaveBalances: List<LeaveBalanceEntity>,
        year: Int = Calendar.getInstance().get(Calendar.YEAR),
        departmentFilter: String = "All"
    ): ReportPdfDocumentSpec {
        val activeEmps = employees
            .filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            .filter { departmentFilter == "All" || it.department.equals(departmentFilter, ignoreCase = true) }
            .sortedBy { it.fullName.lowercase() }
        val activeTypes = leaveTypes.filter { !it.isDeleted && it.isActive }

        val columns = listOf(
            PdfTableColumn("Emp ID", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Employee Name", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Leave Type", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("Allocated", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Carry Fwd", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Used", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Available", 12f, PdfCellAlign.RIGHT)
        )

        var totAlloc = 0
        var totCarry = 0
        var totUsed = 0
        var totAvail = 0

        val rows = buildList {
            activeEmps.forEach { emp ->
                activeTypes.forEach { lt ->
                    val bal = leaveBalances.firstOrNull { !it.isDeleted && it.employeeId == emp.id && it.leaveTypeId == lt.id && it.yearNumber == year }
                    val alloc = bal?.allocatedDaysX10 ?: lt.yearlyQuotaDaysX10
                    val carry = bal?.carryForwardDaysX10 ?: 0
                    val used = bal?.usedDaysX10 ?: 0
                    val avail = (alloc + carry - used).coerceAtLeast(0)
                    totAlloc += alloc
                    totCarry += carry
                    totUsed += used
                    totAvail += avail
                    add(
                        ReportDataRow(
                            cells = listOf(
                                PdfTableCell(emp.employeeCode),
                                PdfTableCell(emp.fullName, subText = emp.department, bold = true),
                                PdfTableCell("${lt.name} (${lt.code})"),
                                PdfTableCell(Step6AConstants.formatDaysX10(alloc)),
                                PdfTableCell(Step6AConstants.formatDaysX10(carry)),
                                PdfTableCell(Step6AConstants.formatDaysX10(used)),
                                PdfTableCell(Step6AConstants.formatDaysX10(avail), bold = true)
                            ),
                            exportValues = listOf(
                                emp.employeeCode,
                                emp.fullName,
                                lt.name,
                                alloc / 10.0,
                                carry / 10.0,
                                used / 10.0,
                                avail / 10.0
                            )
                        )
                    )
                }
            }
        }

        return ReportPdfDocumentSpec(
            reportId = "leave_balance",
            title = "Employee Leave Balance",
            periodLabel = "Calendar Year $year",
            filtersApplied = "Dept: $departmentFilter • ${activeEmps.size} Staff • ${activeTypes.size} Leave Types",
            kpiBoxes = listOf(
                ReportKpiBox("Employees", "${activeEmps.size}"),
                ReportKpiBox("Total Allocated", "${Step6AConstants.formatDaysX10(totAlloc)} d"),
                ReportKpiBox("Total Used", "${Step6AConstants.formatDaysX10(totUsed)} d"),
                ReportKpiBox("Available Balance", "${Step6AConstants.formatDaysX10(totAvail)} d", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${rows.size} Rows", bold = true),
                PdfTableCell(""),
                PdfTableCell(Step6AConstants.formatDaysX10(totAlloc), bold = true),
                PdfTableCell(Step6AConstants.formatDaysX10(totCarry), bold = true),
                PdfTableCell(Step6AConstants.formatDaysX10(totUsed), bold = true),
                PdfTableCell(Step6AConstants.formatDaysX10(totAvail), bold = true)
            ),
            footerExportValues = listOf("TOTAL", rows.size, "", totAlloc / 10.0, totCarry / 10.0, totUsed / 10.0, totAvail / 10.0),
            emptyMessage = "No leave balance records for $year.",
            fileNameBase = "Leave-Balance-$year"
        )
    }

    // 5. EMPLOYEE LIST
    fun buildEmployeeListSpec(
        employees: List<EmployeeEntity>,
        departmentFilter: String = "All",
        statusFilter: String = "All"
    ): ReportPdfDocumentSpec {
        val filtered = employees
            .filter { !it.isDeleted }
            .filter { departmentFilter == "All" || it.department.equals(departmentFilter, ignoreCase = true) }
            .filter { statusFilter == "All" || it.status.equals(statusFilter, ignoreCase = true) }
            .sortedBy { it.fullName.lowercase() }

        val columns = listOf(
            PdfTableColumn("Emp ID", 10f, PdfCellAlign.LEFT),
            PdfTableColumn("Name / Role", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Dept", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Phone", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Pay Type", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Gross (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Net (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 10f, PdfCellAlign.CENTER)
        )

        val rows = filtered.map { emp ->
            val gross = if (emp.monthlyGrossPaise > 0L) emp.monthlyGrossPaise else emp.basicPayPaise
            val net = if (emp.monthlyNetPaise > 0L) emp.monthlyNetPaise else gross
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(emp.employeeCode),
                    PdfTableCell(emp.fullName, subText = emp.role.ifBlank { StaffValidators.maskAadhaar(emp.aadhaarNumber) }, bold = true),
                    PdfTableCell(emp.department),
                    PdfTableCell(emp.phone.ifBlank { "—" }),
                    PdfTableCell(Step6AConstants.salaryTypeLabel(emp.salaryType)),
                    PdfTableCell(fmtAmt(gross)),
                    PdfTableCell(fmtAmt(net), bold = true),
                    PdfTableCell(if (emp.status == Step6AConstants.STATUS_ACTIVE) "Active" else "Inactive")
                ),
                exportValues = listOf(
                    emp.employeeCode,
                    emp.fullName,
                    emp.department,
                    emp.phone,
                    Step6AConstants.salaryTypeLabel(emp.salaryType),
                    toRupees(gross),
                    toRupees(net),
                    emp.status
                )
            )
        }

        val activeCount = filtered.count { it.status == Step6AConstants.STATUS_ACTIVE }
        val totalGross = filtered.sumOf { if (it.monthlyGrossPaise > 0L) it.monthlyGrossPaise else it.basicPayPaise }
        val totalNet = filtered.sumOf { if (it.monthlyNetPaise > 0L) it.monthlyNetPaise else it.basicPayPaise }
        val estMonthlyPayroll = SalaryStructureCalculator.estimatedMonthlyPayrollPaise(filtered)

        return ReportPdfDocumentSpec(
            reportId = "employee_list",
            title = "Employee Directory & Pay Summary",
            periodLabel = "As of ${Step6AConstants.formatDateKey(Step6AConstants.toDateKey(System.currentTimeMillis()))}",
            filtersApplied = "Dept: $departmentFilter • Status: $statusFilter",
            kpiBoxes = listOf(
                ReportKpiBox("Total Listed", "${filtered.size}"),
                ReportKpiBox("Active Staff", "$activeCount", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Est. Monthly Payroll", fmtRupee(estMonthlyPayroll)),
                ReportKpiBox("Total Net Base", fmtRupee(totalNet))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${filtered.size} Staff", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(totalGross), bold = true),
                PdfTableCell(fmtAmt(totalNet), bold = true),
                PdfTableCell("$activeCount Act", bold = true)
            ),
            footerExportValues = listOf("TOTAL", filtered.size, "", "", "", toRupees(totalGross), toRupees(totalNet), "$activeCount Active"),
            emptyMessage = "No employees match the selected filters.",
            fileNameBase = "Employee-List"
        )
    }
}
