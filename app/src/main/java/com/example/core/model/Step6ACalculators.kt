package com.example.core.model

import com.example.core.database.AttendanceEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.database.SalaryStructureEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Step6AConstants {
    // Employee Status
    const val STATUS_ACTIVE = "ACTIVE"
    const val STATUS_INACTIVE = "INACTIVE"

    // Salary Types
    const val SALARY_MONTHLY = "MONTHLY"
    const val SALARY_DAILY = "DAILY"
    const val SALARY_HOURLY = "HOURLY"
    const val SALARY_PIECE_RATE = "PIECE_RATE"
    const val SALARY_COMMISSION = "COMMISSION"

    val salaryTypeLabels = listOf(
        SALARY_MONTHLY to "Monthly",
        SALARY_DAILY to "Daily wage",
        SALARY_HOURLY to "Hourly",
        SALARY_PIECE_RATE to "Piece-rate",
        SALARY_COMMISSION to "Commission"
    )

    fun salaryTypeLabel(code: String): String =
        salaryTypeLabels.firstOrNull { it.first.equals(code, ignoreCase = true) }?.second ?: "Monthly"

    // Payment Modes
    val paymentModes = listOf(
        "BANK" to "Bank Transfer",
        "UPI" to "UPI",
        "CASH" to "Cash",
        "CHEQUE" to "Cheque"
    )

    // Attendance Statuses
    const val ATT_PRESENT = "PRESENT"
    const val ATT_ABSENT = "ABSENT"
    const val ATT_HALF_DAY = "HALF_DAY"
    const val ATT_PAID_LEAVE = "PAID_LEAVE"
    const val ATT_UNPAID_LEAVE = "UNPAID_LEAVE"
    const val ATT_HOLIDAY = "HOLIDAY"
    const val ATT_WEEKLY_OFF = "WEEKLY_OFF"
    const val ATT_LATE = "LATE"
    const val ATT_UNMARKED = "UNMARKED"

    val allAttendanceStatuses = listOf(
        ATT_PRESENT,
        ATT_ABSENT,
        ATT_HALF_DAY,
        ATT_PAID_LEAVE,
        ATT_UNPAID_LEAVE,
        ATT_HOLIDAY,
        ATT_WEEKLY_OFF,
        ATT_LATE
    )

    fun attendanceLabel(status: String): String = when (status.uppercase(Locale.US)) {
        ATT_PRESENT -> "Present"
        ATT_ABSENT -> "Absent"
        ATT_HALF_DAY -> "Half-day"
        ATT_PAID_LEAVE -> "Paid leave"
        ATT_UNPAID_LEAVE -> "Unpaid leave"
        ATT_HOLIDAY -> "Holiday"
        ATT_WEEKLY_OFF -> "Weekly-off"
        ATT_LATE -> "Late"
        else -> "Unmarked"
    }

    fun attendanceShortCode(status: String): String = when (status.uppercase(Locale.US)) {
        ATT_PRESENT -> "P"
        ATT_ABSENT -> "A"
        ATT_HALF_DAY -> "H"
        ATT_PAID_LEAVE -> "L"
        ATT_UNPAID_LEAVE -> "UL"
        ATT_HOLIDAY -> "HO"
        ATT_WEEKLY_OFF -> "W"
        ATT_LATE -> "LT"
        else -> "-"
    }

    // Weekday codes for weekly_off_days_csv
    val weekdayCodes = listOf(
        "SUN" to Calendar.SUNDAY,
        "MON" to Calendar.MONDAY,
        "TUE" to Calendar.TUESDAY,
        "WED" to Calendar.WEDNESDAY,
        "THU" to Calendar.THURSDAY,
        "FRI" to Calendar.FRIDAY,
        "SAT" to Calendar.SATURDAY
    )

    // Default Departments
    val defaultDepartments = listOf(
        "Sales", "Accounts", "Operations", "Warehouse", "Delivery", "Admin", "Production", "General"
    )

    // Leave Request Statuses
    const val LEAVE_REQ_APPROVED = "APPROVED"
    const val LEAVE_REQ_PENDING = "PENDING"
    const val LEAVE_REQ_REJECTED = "REJECTED"

    // Default Leave Types (seeded once per company)
    data class DefaultLeaveTypeSpec(
        val key: String,
        val name: String,
        val code: String,
        val quotaDaysX10: Int,
        val isPaid: Boolean,
        val sortOrder: Int
    )

    val defaultLeaveTypes = listOf(
        DefaultLeaveTypeSpec("casual", "Casual", "CL", 120, true, 1),
        DefaultLeaveTypeSpec("sick", "Sick", "SL", 70, true, 2),
        DefaultLeaveTypeSpec("earned", "Earned", "EL", 150, true, 3)
    )

    // Standard Indian Public Holidays Preset (for any target year)
    data class HolidayPreset(val month: Int, val day: Int, val name: String, val type: String = "PUBLIC")

    fun indianPublicHolidayPresets(year: Int): List<HolidayPreset> = listOf(
        HolidayPreset(Calendar.JANUARY, 1, "New Year's Day", "OPTIONAL"),
        HolidayPreset(Calendar.JANUARY, 14, "Makar Sankranti / Pongal", "PUBLIC"),
        HolidayPreset(Calendar.JANUARY, 26, "Republic Day", "PUBLIC"),
        HolidayPreset(Calendar.MARCH, 4, "Holi", "PUBLIC"),
        HolidayPreset(Calendar.APRIL, 14, "Ambedkar Jayanti", "PUBLIC"),
        HolidayPreset(Calendar.MAY, 1, "Labour Day / Maharashtra Day", "PUBLIC"),
        HolidayPreset(Calendar.AUGUST, 15, "Independence Day", "PUBLIC"),
        HolidayPreset(Calendar.OCTOBER, 2, "Gandhi Jayanti", "PUBLIC"),
        HolidayPreset(Calendar.OCTOBER, 20, "Dussehra / Vijayadashami", "PUBLIC"),
        HolidayPreset(Calendar.NOVEMBER, 8, "Diwali", "PUBLIC"),
        HolidayPreset(Calendar.DECEMBER, 25, "Christmas Day", "PUBLIC")
    )

    // Date key helpers (YYYYMMDD local calendar integer — immune to DST/ms drift)
    fun toDateKey(epochMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return cal.get(Calendar.YEAR) * 10000 +
            (cal.get(Calendar.MONTH) + 1) * 100 +
            cal.get(Calendar.DAY_OF_MONTH)
    }

    fun toDateKey(year: Int, month1Based: Int, dayOfMonth: Int): Int =
        year * 10000 + month1Based * 100 + dayOfMonth

    fun dateKeyToEpochMs(dateKey: Int): Long {
        val year = dateKey / 10000
        val month1Based = (dateKey / 100) % 100
        val day = dateKey % 100
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, day.coerceIn(1, 31))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun toMonthKey(epochMs: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return toMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun toMonthKey(year: Int, month1Based: Int): String =
        "%04d-%02d".format(Locale.US, year, month1Based.coerceIn(1, 12))

    fun monthKeyFromDateKey(dateKey: Int): String =
        toMonthKey(dateKey / 10000, (dateKey / 100) % 100)

    fun parseMonthKey(monthKey: String): Pair<Int, Int> {
        val parts = monthKey.split("-")
        val now = Calendar.getInstance()
        val y = parts.getOrNull(0)?.toIntOrNull() ?: now.get(Calendar.YEAR)
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: (now.get(Calendar.MONTH) + 1)
        return y to m
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun formatMonthLabel(year: Int, month1Based: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
    }

    fun formatDateKey(dateKey: Int, pattern: String = "dd MMM yyyy"): String =
        SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(dateKeyToEpochMs(dateKey)))

    fun formatDaysX10(daysX10: Int): String {
        val whole = daysX10 / 10
        val tenth = kotlin.math.abs(daysX10 % 10)
        return if (tenth == 0) "$whole" else "$whole.$tenth"
    }

    fun formatOvertimeMinutes(minutes: Int): String {
        if (minutes <= 0) return "0h"
        val hrs = minutes / 60
        val rem = minutes % 60
        return when {
            rem == 0 -> "${hrs}h"
            hrs == 0 -> "${rem}m"
            else -> "${hrs}h ${rem}m"
        }
    }

    fun nextEmployeeCode(existing: List<EmployeeEntity>): String {
        val maxNum = existing
            .mapNotNull { Regex("(\\d+)$").find(it.employeeCode.trim())?.groupValues?.getOrNull(1)?.toIntOrNull() }
            .maxOrNull() ?: 0
        return "EMP-%03d".format(Locale.US, maxNum + 1)
    }
}

object StaffValidators {
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")

    fun normalizePhone(raw: String): String = raw.filter { it.isDigit() }

    fun isValidPhone(raw: String): Boolean {
        val digits = normalizePhone(raw)
        if (digits.isEmpty()) return true // optional when blank unless required
        return digits.length == 10 || (digits.length == 12 && digits.startsWith("91"))
    }

    fun isValidIfsc(raw: String): Boolean {
        val trimmed = raw.trim().uppercase(Locale.US)
        return trimmed.isEmpty() || IFSC_REGEX.matches(trimmed)
    }

    fun isValidPan(raw: String): Boolean {
        val trimmed = raw.trim().uppercase(Locale.US)
        return trimmed.isEmpty() || PAN_REGEX.matches(trimmed)
    }

    fun maskAadhaar(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 4) return if (digits.isEmpty()) "Not added" else "XXXX"
        val last4 = digits.takeLast(4)
        return "XXXX-XXXX-$last4"
    }

    fun maskPan(raw: String): String {
        val clean = raw.trim().uppercase(Locale.US)
        if (clean.isEmpty()) return "Not added"
        if (clean.length < 5) return "XXXXX"
        return "${clean.take(2)}*****${clean.takeLast(3)}"
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "ST"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
            else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
        }
    }
}

enum class SalaryComponentMode { FIXED, PERCENT }

data class SalaryComponentLine(
    val name: String,
    val mode: SalaryComponentMode = SalaryComponentMode.FIXED,
    val amountPaise: Long = 0L,
    val percentBps: Int = 0 // 1000 = 10.00% of basic pay
)

data class SalaryBreakdown(
    val salaryType: String,
    val basicPayPaise: Long,
    val allowances: List<Pair<SalaryComponentLine, Long>>,
    val deductions: List<Pair<SalaryComponentLine, Long>>,
    val totalAllowancesPaise: Long,
    val grossPayPaise: Long,
    val totalDeductionsPaise: Long,
    val netPayPaise: Long
)

object SalaryStructureCalculator {

    val defaultAllowanceTemplates = listOf(
        SalaryComponentLine("HRA", SalaryComponentMode.PERCENT, 0L, 4000), // 40%
        SalaryComponentLine("DA", SalaryComponentMode.FIXED, 0L, 0),
        SalaryComponentLine("Conveyance", SalaryComponentMode.FIXED, 0L, 0)
    )

    val defaultDeductionTemplates = listOf(
        SalaryComponentLine("PF", SalaryComponentMode.PERCENT, 0L, 1200), // 12%
        SalaryComponentLine("ESI", SalaryComponentMode.PERCENT, 0L, 75), // 0.75%
        SalaryComponentLine("Professional Tax", SalaryComponentMode.FIXED, 0L, 0),
        SalaryComponentLine("TDS", SalaryComponentMode.FIXED, 0L, 0)
    )

    fun serializeLines(lines: List<SalaryComponentLine>): String {
        val arr = JSONArray()
        lines.filter { it.name.isNotBlank() }.forEach { line ->
            val obj = JSONObject()
            obj.put("name", line.name.trim())
            obj.put("mode", line.mode.name)
            obj.put("amountPaise", line.amountPaise)
            obj.put("percentBps", line.percentBps)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun parseLines(json: String): List<SalaryComponentLine> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val mode = runCatching {
                        SalaryComponentMode.valueOf(obj.optString("mode", "FIXED"))
                    }.getOrDefault(SalaryComponentMode.FIXED)
                    add(
                        SalaryComponentLine(
                            name = obj.optString("name", ""),
                            mode = mode,
                            amountPaise = obj.optLong("amountPaise", 0L),
                            percentBps = obj.optInt("percentBps", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun computeLinePaise(line: SalaryComponentLine, basicPayPaise: Long): Long {
        return when (line.mode) {
            SalaryComponentMode.FIXED -> line.amountPaise.coerceAtLeast(0L)
            SalaryComponentMode.PERCENT -> {
                if (basicPayPaise <= 0L || line.percentBps <= 0) 0L
                else ((basicPayPaise * line.percentBps.toLong()) + 5_000L) / 10_000L
            }
        }
    }

    fun computeBreakdown(
        salaryType: String,
        basicPayPaise: Long,
        allowances: List<SalaryComponentLine>,
        deductions: List<SalaryComponentLine>
    ): SalaryBreakdown {
        val safeBasic = basicPayPaise.coerceAtLeast(0L)
        val computedAllowances = allowances
            .filter { it.name.isNotBlank() }
            .map { it to computeLinePaise(it, safeBasic) }
        val totalAllowances = computedAllowances.sumOf { it.second }
        val gross = safeBasic + totalAllowances
        val computedDeductions = deductions
            .filter { it.name.isNotBlank() }
            .map { it to computeLinePaise(it, safeBasic) }
        val totalDeductions = computedDeductions.sumOf { it.second }
        val net = (gross - totalDeductions).coerceAtLeast(0L)
        return SalaryBreakdown(
            salaryType = salaryType,
            basicPayPaise = safeBasic,
            allowances = computedAllowances,
            deductions = computedDeductions,
            totalAllowancesPaise = totalAllowances,
            grossPayPaise = gross,
            totalDeductionsPaise = totalDeductions,
            netPayPaise = net
        )
    }

    /**
     * Resolves the salary structure effective on [asOfEpochMs] (latest record with effectiveFromMs <= asOfEpochMs),
     * falling back to the earliest structure if all are future-dated.
     */
    fun activeStructureForDate(
        structures: List<SalaryStructureEntity>,
        employeeId: String,
        asOfEpochMs: Long = System.currentTimeMillis()
    ): SalaryStructureEntity? {
        val empStructs = structures
            .filter { !it.isDeleted && it.employeeId == employeeId }
            .sortedWith(compareByDescending<SalaryStructureEntity> { it.effectiveFromMs }.thenByDescending { it.createdAt })
        return empStructs.firstOrNull { it.effectiveFromMs <= asOfEpochMs } ?: empStructs.lastOrNull()
    }

    /**
     * Monthly payroll estimate across active employees in integer paise.
     * Monthly employees contribute monthlyNetPaise (or gross if net == 0);
     * Daily employees estimate 26 working days; Hourly estimate 208 hours.
     */
    fun estimatedMonthlyPayrollPaise(employees: List<EmployeeEntity>): Long {
        return employees
            .filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            .sumOf { emp ->
                val base = if (emp.monthlyGrossPaise > 0L) emp.monthlyGrossPaise else emp.basicPayPaise
                when (emp.salaryType) {
                    Step6AConstants.SALARY_DAILY -> base * 26L
                    Step6AConstants.SALARY_HOURLY -> base * 208L
                    else -> base
                }
            }
    }
}

data class ResolvedDayAttendance(
    val employeeId: String,
    val dateKey: Int,
    val effectiveStatus: String,
    val explicitRecord: AttendanceEntity?,
    val holidayName: String? = null,
    val isAutoPrefilled: Boolean = false
)

data class DayAttendanceSummary(
    val dateKey: Int,
    val totalActiveStaff: Int,
    val presentCount: Int,
    val lateCount: Int,
    val halfDayCount: Int,
    val absentCount: Int,
    val leaveCount: Int,
    val holidayOrWeekOffCount: Int,
    val unmarkedCount: Int
)

data class EmployeeMonthlyAttendanceTotals(
    val employeeId: String,
    val employeeName: String,
    val role: String,
    val department: String,
    val presentDays: Int,
    val lateDays: Int,
    val halfDays: Int,
    val absentDays: Int,
    val paidLeaveDays: Int,
    val unpaidLeaveDays: Int,
    val holidayDays: Int,
    val weeklyOffDays: Int,
    val unmarkedDays: Int,
    val overtimeMinutes: Int,
    val dayStatusMap: Map<Int, ResolvedDayAttendance>
) {
    val totalLeaveDays: Int get() = paidLeaveDays + unpaidLeaveDays
    val effectivePresentDaysX10: Int get() = (presentDays + lateDays) * 10 + halfDays * 5
}

object AttendanceCalculator {

    fun isWeeklyOff(employee: EmployeeEntity, dateKey: Int): Boolean {
        val offCodes = employee.weeklyOffDaysCsv
            .split(",")
            .map { it.trim().uppercase(Locale.US) }
            .filter { it.isNotBlank() }
            .toSet()
        if (offCodes.isEmpty()) return false
        val cal = Calendar.getInstance().apply { timeInMillis = Step6AConstants.dateKeyToEpochMs(dateKey) }
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        val dayCode = Step6AConstants.weekdayCodes.firstOrNull { it.second == dow }?.first ?: return false
        return offCodes.contains(dayCode)
    }

    /**
     * Resolves an employee's attendance for [dateKey]:
     * 1. Explicit [AttendanceEntity] record wins (overrides holiday/weekly-off).
     * 2. Declared [HolidayEntity] for [dateKey] pre-fills [Step6AConstants.ATT_HOLIDAY].
     * 3. Employee's configured weekly-off weekday pre-fills [Step6AConstants.ATT_WEEKLY_OFF].
     * 4. Otherwise [Step6AConstants.ATT_UNMARKED].
     */
    fun resolveDayAttendance(
        employee: EmployeeEntity,
        dateKey: Int,
        attendanceByEmpAndDay: Map<Pair<String, Int>, AttendanceEntity>,
        holidayByDateKey: Map<Int, HolidayEntity>
    ): ResolvedDayAttendance {
        val explicit = attendanceByEmpAndDay[employee.id to dateKey]?.takeIf { !it.isDeleted }
        if (explicit != null) {
            return ResolvedDayAttendance(
                employeeId = employee.id,
                dateKey = dateKey,
                effectiveStatus = explicit.status,
                explicitRecord = explicit,
                holidayName = holidayByDateKey[dateKey]?.name,
                isAutoPrefilled = false
            )
        }
        val holiday = holidayByDateKey[dateKey]?.takeIf { !it.isDeleted }
        if (holiday != null) {
            return ResolvedDayAttendance(
                employeeId = employee.id,
                dateKey = dateKey,
                effectiveStatus = Step6AConstants.ATT_HOLIDAY,
                explicitRecord = null,
                holidayName = holiday.name,
                isAutoPrefilled = true
            )
        }
        if (isWeeklyOff(employee, dateKey)) {
            return ResolvedDayAttendance(
                employeeId = employee.id,
                dateKey = dateKey,
                effectiveStatus = Step6AConstants.ATT_WEEKLY_OFF,
                explicitRecord = null,
                holidayName = null,
                isAutoPrefilled = true
            )
        }
        return ResolvedDayAttendance(
            employeeId = employee.id,
            dateKey = dateKey,
            effectiveStatus = Step6AConstants.ATT_UNMARKED,
            explicitRecord = null,
            holidayName = null,
            isAutoPrefilled = false
        )
    }

    fun computeDaySummary(
        employees: List<EmployeeEntity>,
        attendanceRecords: List<AttendanceEntity>,
        holidays: List<HolidayEntity>,
        dateKey: Int
    ): DayAttendanceSummary {
        val activeEmployees = employees.filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
        val attMap = attendanceRecords
            .filter { !it.isDeleted && it.dateKey == dateKey }
            .associateBy { it.employeeId to it.dateKey }
        val holMap = holidays
            .filter { !it.isDeleted && it.dateKey == dateKey }
            .associateBy { it.dateKey }

        var present = 0
        var late = 0
        var halfDay = 0
        var absent = 0
        var leave = 0
        var holOrOff = 0
        var unmarked = 0

        activeEmployees.forEach { emp ->
            when (resolveDayAttendance(emp, dateKey, attMap, holMap).effectiveStatus) {
                Step6AConstants.ATT_PRESENT -> present++
                Step6AConstants.ATT_LATE -> late++
                Step6AConstants.ATT_HALF_DAY -> halfDay++
                Step6AConstants.ATT_ABSENT -> absent++
                Step6AConstants.ATT_PAID_LEAVE, Step6AConstants.ATT_UNPAID_LEAVE -> leave++
                Step6AConstants.ATT_HOLIDAY, Step6AConstants.ATT_WEEKLY_OFF -> holOrOff++
                else -> unmarked++
            }
        }
        return DayAttendanceSummary(
            dateKey = dateKey,
            totalActiveStaff = activeEmployees.size,
            presentCount = present,
            lateCount = late,
            halfDayCount = halfDay,
            absentCount = absent,
            leaveCount = leave,
            holidayOrWeekOffCount = holOrOff,
            unmarkedCount = unmarked
        )
    }

    fun computeEmployeeMonthlyTotals(
        employee: EmployeeEntity,
        year: Int,
        month1Based: Int,
        attendanceRecords: List<AttendanceEntity>,
        holidays: List<HolidayEntity>
    ): EmployeeMonthlyAttendanceTotals {
        val daysInMonth = Step6AConstants.daysInMonth(year, month1Based)
        val monthKey = Step6AConstants.toMonthKey(year, month1Based)
        val attMap = attendanceRecords
            .filter { !it.isDeleted && it.employeeId == employee.id && it.monthKey == monthKey }
            .associateBy { it.employeeId to it.dateKey }
        val holMap = holidays
            .filter { !it.isDeleted }
            .associateBy { it.dateKey }

        val dayMap = LinkedHashMap<Int, ResolvedDayAttendance>()
        var present = 0
        var late = 0
        var halfDay = 0
        var absent = 0
        var paidLeave = 0
        var unpaidLeave = 0
        var holiday = 0
        var weeklyOff = 0
        var unmarked = 0
        var overtimeMinutes = 0

        for (day in 1..daysInMonth) {
            val dk = Step6AConstants.toDateKey(year, month1Based, day)
            val resolved = resolveDayAttendance(employee, dk, attMap, holMap)
            dayMap[day] = resolved
            overtimeMinutes += resolved.explicitRecord?.overtimeMinutes ?: 0
            when (resolved.effectiveStatus) {
                Step6AConstants.ATT_PRESENT -> present++
                Step6AConstants.ATT_LATE -> late++
                Step6AConstants.ATT_HALF_DAY -> halfDay++
                Step6AConstants.ATT_ABSENT -> absent++
                Step6AConstants.ATT_PAID_LEAVE -> paidLeave++
                Step6AConstants.ATT_UNPAID_LEAVE -> unpaidLeave++
                Step6AConstants.ATT_HOLIDAY -> holiday++
                Step6AConstants.ATT_WEEKLY_OFF -> weeklyOff++
                else -> unmarked++
            }
        }

        return EmployeeMonthlyAttendanceTotals(
            employeeId = employee.id,
            employeeName = employee.fullName,
            role = employee.role,
            department = employee.department,
            presentDays = present,
            lateDays = late,
            halfDays = halfDay,
            absentDays = absent,
            paidLeaveDays = paidLeave,
            unpaidLeaveDays = unpaidLeave,
            holidayDays = holiday,
            weeklyOffDays = weeklyOff,
            unmarkedDays = unmarked,
            overtimeMinutes = overtimeMinutes,
            dayStatusMap = dayMap
        )
    }

    fun availableLeaveDaysX10(
        leaveType: LeaveTypeEntity,
        balance: LeaveBalanceEntity?
    ): Int {
        val allocated = balance?.allocatedDaysX10 ?: leaveType.yearlyQuotaDaysX10
        val carry = balance?.carryForwardDaysX10 ?: 0
        val used = balance?.usedDaysX10 ?: 0
        return (allocated + carry - used).coerceAtLeast(0)
    }
}
