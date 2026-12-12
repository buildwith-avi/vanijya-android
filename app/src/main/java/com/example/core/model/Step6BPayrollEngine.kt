package com.example.core.model

import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AttendanceEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.PayrollSettingEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.SalaryStructureEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale
import kotlin.math.min

/**
 * Constants, editable statutory rate models, and pure-Kotlin integer-paise Payroll Calculation Engine
 * for Step 6B (Payroll, Advances & Payslips).
 *
 * Strictly zero floating-point currency math: all money is integer paise (Long),
 * days/units are integer tenths (x10), and percentages/multipliers are basis points (10_000 = 100%).
 */
object Step6BConstants {
    // Working days calculation modes
    const val WD_CALENDAR_DAYS = "CALENDAR_DAYS"
    const val WD_FIXED_26 = "FIXED_26"
    const val WD_EXCL_OFFS = "WORKING_DAYS_EXCL_OFFS"

    val workingDaysModeLabels = listOf(
        WD_CALENDAR_DAYS to "Calendar days (28–31)",
        WD_FIXED_26 to "Fixed 26 days",
        WD_EXCL_OFFS to "Excl. weekly-offs & holidays"
    )

    fun workingDaysModeLabel(mode: String): String =
        workingDaysModeLabels.firstOrNull { it.first == mode }?.second ?: "Calendar days"

    // Payroll Run Status
    const val RUN_DRAFT = "DRAFT"
    const val RUN_APPROVED = "APPROVED"
    const val RUN_PARTIALLY_PAID = "PARTIALLY_PAID"
    const val RUN_PAID = "PAID"

    fun runStatusLabel(status: String): String = when (status.uppercase(Locale.US)) {
        RUN_DRAFT -> "Draft"
        RUN_APPROVED -> "Approved"
        RUN_PARTIALLY_PAID -> "Partially paid"
        RUN_PAID -> "Paid"
        else -> "Draft"
    }

    // Payroll Line Status
    const val LINE_ACTIVE = "ACTIVE"
    const val LINE_SKIPPED = "SKIPPED"
    const val LINE_ON_HOLD = "ON_HOLD"

    fun lineStatusLabel(status: String): String = when (status.uppercase(Locale.US)) {
        LINE_ACTIVE -> "Active"
        LINE_SKIPPED -> "Skipped"
        LINE_ON_HOLD -> "On hold"
        else -> "Active"
    }

    // Payroll Payment Status
    const val PAY_UNPAID = "UNPAID"
    const val PAY_PARTIALLY_PAID = "PARTIALLY_PAID"
    const val PAY_PAID = "PAID"

    fun paymentStatusLabel(status: String): String = when (status.uppercase(Locale.US)) {
        PAY_PAID -> "Paid"
        PAY_PARTIALLY_PAID -> "Partially paid"
        else -> "Unpaid"
    }

    // Advance / Loan Recovery Plans
    const val PLAN_FULL_NEXT_SALARY = "FULL_NEXT_SALARY"
    const val PLAN_FIXED_EMI = "FIXED_EMI"
    const val PLAN_CUSTOM_SCHEDULE = "CUSTOM_SCHEDULE"

    val recoveryPlanLabels = listOf(
        PLAN_FULL_NEXT_SALARY to "Full next salary",
        PLAN_FIXED_EMI to "Fixed EMI",
        PLAN_CUSTOM_SCHEDULE to "Custom schedule"
    )

    fun recoveryPlanLabel(plan: String): String =
        recoveryPlanLabels.firstOrNull { it.first == plan }?.second ?: "Full next salary"

    // Advance Status
    const val ADVANCE_ACTIVE = "ACTIVE"
    const val ADVANCE_RECOVERED = "RECOVERED"

    // Advance Recovery Source
    const val RECOVERY_PAYROLL_AUTO = "PAYROLL_AUTO"
    const val RECOVERY_MANUAL = "MANUAL_REPAYMENT"

    // Source types for Cash/Bank/Expense atomic ledger links
    const val SOURCE_PAYROLL_PAYMENT = "PAYROLL_PAYMENT"
    const val SOURCE_STAFF_ADVANCE = "STAFF_ADVANCE"
    const val SOURCE_STAFF_ADVANCE_REPAYMENT = "STAFF_ADVANCE_REPAYMENT"

    const val STATUTORY_DISCLAIMER =
        "Statutory rates, ceilings, and Professional Tax slabs are configurable defaults. Verify rates with a professional."

    fun buildDefaultPayrollSetting(companyId: String, nowMs: Long = System.currentTimeMillis()): PayrollSettingEntity {
        val fyStartMs = Calendar.getInstance().apply {
            timeInMillis = nowMs
            val m = get(Calendar.MONTH)
            val fyStartYear = if (m >= Calendar.APRIL) get(Calendar.YEAR) else get(Calendar.YEAR) - 1
            set(fyStartYear, Calendar.APRIL, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return PayrollSettingEntity(
            id = "pset_default_$companyId",
            companyId = companyId,
            effectiveFromMs = fyStartMs,
            workingDaysMode = WD_CALENDAR_DAYS,
            payHolidays = true,
            payWeeklyOffs = true,
            workHoursPerDay = 8,
            overtimeMultiplierBps = 15_000, // 1.50x
            lateDaysPerHalfDay = 0,
            paydayOfMonth = 5,
            pfEnabled = false,
            pfEmployeeBps = 1_200,
            pfEmployerBps = 1_200,
            pfWageCeilingPaise = 1_500_000L, // Rs 15,000
            esiEnabled = false,
            esiEmployeeBps = 75,
            esiEmployerBps = 325,
            esiGrossCeilingPaise = 2_100_000L, // Rs 21,000
            ptEnabled = false,
            ptSlabsJson = PayrollEngine.serializePtSlabs(defaultPtSlabs),
            notes = STATUTORY_DISCLAIMER,
            isActive = true,
            createdAt = nowMs,
            updatedAt = nowMs
        )
    }

    val defaultPtSlabs: List<PtSlab> = listOf(
        PtSlab(minGrossPaise = 0L, maxGrossPaise = 750_000L, taxPaise = 0L),
        PtSlab(minGrossPaise = 750_001L, maxGrossPaise = 1_000_000L, taxPaise = 17_500L),
        PtSlab(minGrossPaise = 1_000_001L, maxGrossPaise = 99_999_999_999L, taxPaise = 20_000L)
    )

    fun maskBankAccount(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        if (digits.length <= 4) return "XXXX$digits"
        return "XXXX${digits.takeLast(4)}"
    }

    fun shortMonthLabel(year: Int, month1Based: Int): String {
        val names = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val m = names.getOrElse((month1Based - 1).coerceIn(0, 11)) { "Jan" }
        return "$m-$year"
    }

    fun payslipFileName(year: Int, month1Based: Int, employeeName: String): String {
        val shortMonth = shortMonthLabel(year, month1Based)
        val cleanEmp = employeeName
            .trim()
            .replace(Regex("[^A-Za-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "Employee" }
            .take(36)
        return "Payslip_${shortMonth}_${cleanEmp}.pdf"
    }

    fun monthEndEpochMs(year: Int, month1Based: Int): Long {
        val days = Step6AConstants.daysInMonth(year, month1Based)
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, days)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun currentIndianFyRange(nowMs: Long = System.currentTimeMillis()): Pair<String, String> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val startYear = if (m >= 4) y else y - 1
        return Step6AConstants.toMonthKey(startYear, 4) to Step6AConstants.toMonthKey(startYear + 1, 3)
    }

    fun currentMonthKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return Step6AConstants.toMonthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun fyLabelForStartYear(startYear: Int): String = "FY $startYear-${(startYear + 1) % 100}"
}

data class PtSlab(
    val minGrossPaise: Long,
    val maxGrossPaise: Long,
    val taxPaise: Long
)

data class CustomRecoveryInstallment(
    val monthKey: String,
    val amountPaise: Long
)

typealias AdvanceScheduleItem = CustomRecoveryInstallment

data class PayrollBreakdownEntry(
    val label: String,
    val amountPaise: Long
)

data class PayrollLineOverrideInput(
    val payableDaysX10: Int? = null,
    val unitsWorkedX10: Int? = null,
    val overtimeMinutes: Int? = null,
    val bonusPaise: Long = 0L,
    val incentivePaise: Long = 0L,
    val arrearsPaise: Long = 0L,
    val pfEmployeeOverridePaise: Long? = null,
    val esiEmployeeOverridePaise: Long? = null,
    val ptOverridePaise: Long? = null,
    val tdsOverridePaise: Long? = null,
    val otherDeductionsOverridePaise: Long? = null,
    val advanceRecoveryOverridePaise: Long? = null,
    val lineStatus: String = Step6BConstants.LINE_ACTIVE,
    val note: String = ""
)

data class AdvanceRecoveryPlanItem(
    val advanceLoanId: String,
    val plannedAmountPaise: Long
)

data class ComputedPayrollLineResult(
    val line: PayrollLineEntity,
    val plannedAdvanceRecoveries: List<AdvanceRecoveryPlanItem>
)

data class PayrollDueAlertState(
    val isDue: Boolean,
    val targetMonthKey: String,
    val targetMonthLabel: String,
    val message: String
)

object PayrollEngine {

    // =========================================================================
    // JSON HELPERS FOR PT SLABS, CUSTOM RECOVERY SCHEDULES & BREAKDOWN LINES
    // =========================================================================

    fun serializePtSlabs(slabs: List<PtSlab>): String {
        val arr = JSONArray()
        slabs.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("minGrossPaise", s.minGrossPaise)
                    put("maxGrossPaise", s.maxGrossPaise)
                    put("taxPaise", s.taxPaise)
                }
            )
        }
        return arr.toString()
    }

    fun parsePtSlabs(json: String): List<PtSlab> {
        if (json.isBlank()) return Step6BConstants.defaultPtSlabs
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        PtSlab(
                            minGrossPaise = o.optLong("minGrossPaise", 0L),
                            maxGrossPaise = o.optLong("maxGrossPaise", Long.MAX_VALUE),
                            taxPaise = o.optLong("taxPaise", 0L)
                        )
                    )
                }
            }.ifEmpty { Step6BConstants.defaultPtSlabs }
        }.getOrDefault(Step6BConstants.defaultPtSlabs)
    }

    fun serializeCustomSchedule(items: List<CustomRecoveryInstallment>): String {
        val arr = JSONArray()
        items.filter { it.monthKey.isNotBlank() && it.amountPaise > 0L }.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("monthKey", item.monthKey.trim())
                    put("amountPaise", item.amountPaise)
                }
            )
        }
        return arr.toString()
    }

    fun parseCustomSchedule(json: String): List<CustomRecoveryInstallment> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mk = o.optString("monthKey", "").trim()
                    val amt = o.optLong("amountPaise", 0L)
                    if (mk.isNotBlank() && amt > 0L) {
                        add(CustomRecoveryInstallment(mk, amt))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun serializeBreakdown(entries: List<PayrollBreakdownEntry>): String {
        val arr = JSONArray()
        entries.filter { it.label.isNotBlank() }.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("label", e.label)
                    put("amountPaise", e.amountPaise)
                }
            )
        }
        return arr.toString()
    }

    fun parseBreakdown(json: String): List<PayrollBreakdownEntry> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val lbl = o.optString("label", "")
                    val amt = o.optLong("amountPaise", 0L)
                    if (lbl.isNotBlank()) add(PayrollBreakdownEntry(lbl, amt))
                }
            }
        }.getOrDefault(emptyList())
    }

    // =========================================================================
    // SETTING RESOLUTION & INTEGER ROUNDING
    // =========================================================================

    fun parseBreakdownJson(json: String): List<Pair<String, Long>> =
        parseBreakdown(json).map { it.label to it.amountPaise }

    fun resolveActiveSetting(
        settings: List<PayrollSettingEntity>,
        companyId: String,
        asOfMs: Long = System.currentTimeMillis()
    ): PayrollSettingEntity = activeSettingForDate(settings, companyId, asOfMs)

    /**
     * Picks the latest active [PayrollSettingEntity] with `effectiveFromMs <= asOfEpochMs`,
     * falling back to the earliest setting or default settings.
     */
    fun activeSettingForDate(
        settings: List<PayrollSettingEntity>,
        companyId: String,
        asOfEpochMs: Long
    ): PayrollSettingEntity {
        val active = settings
            .filter { !it.isDeleted && it.isActive && (companyId.isBlank() || it.companyId == companyId) }
            .sortedWith(compareByDescending<PayrollSettingEntity> { it.effectiveFromMs }.thenByDescending { it.updatedAt })
        return active.firstOrNull { it.effectiveFromMs <= asOfEpochMs }
            ?: active.lastOrNull()
            ?: Step6BConstants.buildDefaultPayrollSetting(companyId, asOfEpochMs)
    }

    /**
     * Exact integer half-up division for non-negative numerators and positive denominators.
     */
    fun roundDiv(numerator: Long, denominator: Long): Long {
        if (denominator <= 0L || numerator == 0L) return 0L
        val sign = if (numerator < 0L) -1L else 1L
        val absNum = kotlin.math.abs(numerator)
        return sign * ((absNum + denominator / 2L) / denominator)
    }

    /**
     * Applies rupee-level rounding per Settings [RoundingModeOption] (`NEAREST`, `UP`, `DOWN`).
     * Returns Pair(roundedNetPaise, roundOffDeltaPaise).
     */
    fun applyNetPayRounding(
        rawNetPaise: Long,
        roundingMode: RoundingModeOption
    ): Pair<Long, Long> {
        if (rawNetPaise <= 0L) return 0L to 0L
        val rem = rawNetPaise % 100L
        if (rem == 0L) return rawNetPaise to 0L
        val rounded = when (roundingMode) {
            RoundingModeOption.NEAREST -> if (rem >= 50L) rawNetPaise + (100L - rem) else rawNetPaise - rem
            RoundingModeOption.UP -> rawNetPaise + (100L - rem)
            RoundingModeOption.DOWN -> rawNetPaise - rem
        }
        return rounded.coerceAtLeast(0L) to (rounded - rawNetPaise)
    }

    // =========================================================================
    // ADVANCE RECOVERY PLANNER
    // =========================================================================

    fun planAdvanceRecoveries(
        employeeAdvances: List<AdvanceLoanEntity>,
        monthKey: String
    ): List<AdvanceRecoveryPlanItem> {
        val active = employeeAdvances
            .filter { !it.isDeleted && it.status == Step6BConstants.ADVANCE_ACTIVE && it.remainingPaise > 0L }
            .sortedBy { it.advanceDateMs }
        return active.mapNotNull { adv ->
            val planned = when (adv.recoveryPlan) {
                Step6BConstants.PLAN_FULL_NEXT_SALARY -> adv.remainingPaise
                Step6BConstants.PLAN_FIXED_EMI -> {
                    val emi = if (adv.emiAmountPaise > 0L) adv.emiAmountPaise else adv.remainingPaise
                    min(emi, adv.remainingPaise)
                }
                Step6BConstants.PLAN_CUSTOM_SCHEDULE -> {
                    val sched = parseCustomSchedule(adv.customScheduleJson)
                    val matched = sched.firstOrNull { it.monthKey == monthKey }?.amountPaise ?: 0L
                    min(matched, adv.remainingPaise)
                }
                else -> adv.remainingPaise
            }.coerceAtLeast(0L)
            if (planned > 0L) AdvanceRecoveryPlanItem(adv.id, planned) else null
        }
    }

    // =========================================================================
    // PROFESSIONAL TAX LOOKUP
    // =========================================================================

    fun computeProfessionalTaxPaise(
        grossEarningsPaise: Long,
        setting: PayrollSettingEntity
    ): Long {
        if (!setting.ptEnabled || grossEarningsPaise <= 0L) return 0L
        val slabs = parsePtSlabs(setting.ptSlabsJson)
        val matched = slabs.firstOrNull { grossEarningsPaise in it.minGrossPaise..it.maxGrossPaise }
            ?: slabs.lastOrNull { grossEarningsPaise >= it.minGrossPaise }
        return (matched?.taxPaise ?: 0L).coerceAtLeast(0L)
    }

    // =========================================================================
    // CORE EMPLOYEE MONTHLY PAYROLL COMPUTATION
    // =========================================================================

    fun computeEmployeePayrollLine(
        companyId: String,
        payrollRunId: String,
        lineId: String,
        employee: EmployeeEntity,
        year: Int,
        month1Based: Int,
        salaryStructures: List<SalaryStructureEntity>,
        attendanceRecords: List<AttendanceEntity>,
        holidays: List<HolidayEntity>,
        activeAdvances: List<AdvanceLoanEntity>,
        setting: PayrollSettingEntity,
        roundingMode: RoundingModeOption = RoundingModeOption.NEAREST,
        override: PayrollLineOverrideInput? = null
    ): ComputedPayrollLineResult {
        val monthKey = Step6AConstants.toMonthKey(year, month1Based)
        val monthEndMs = Step6BConstants.monthEndEpochMs(year, month1Based)
        val calendarDays = Step6AConstants.daysInMonth(year, month1Based)

        // 1. Attendance totals for the employee in this month
        val att = AttendanceCalculator.computeEmployeeMonthlyTotals(
            employee = employee,
            year = year,
            month1Based = month1Based,
            attendanceRecords = attendanceRecords,
            holidays = holidays
        )

        // 2. Working days in month per setting
        val workingDays = when (setting.workingDaysMode) {
            Step6BConstants.WD_FIXED_26 -> 26
            Step6BConstants.WD_EXCL_OFFS -> (calendarDays - att.weeklyOffDays - att.holidayDays).coerceAtLeast(1)
            else -> calendarDays
        }

        // 3. Late penalty in tenths of a day (optional rule)
        val latePenaltyDaysX10 = if (setting.lateDaysPerHalfDay > 0 && att.lateDays >= setting.lateDaysPerHalfDay) {
            (att.lateDays / setting.lateDaysPerHalfDay) * 5
        } else {
            0
        }

        // 4. Payable days in tenths (x10)
        val workedDaysX10 = (att.presentDays + att.lateDays) * 10 + att.halfDays * 5
        val paidLeaveX10 = att.paidLeaveDays * 10
        val holidayX10 = if (setting.payHolidays) att.holidayDays * 10 else 0
        val weeklyOffX10 = if (setting.payWeeklyOffs) att.weeklyOffDays * 10 else 0

        val computedPayableDaysX10 = when (setting.workingDaysMode) {
            Step6BConstants.WD_EXCL_OFFS -> {
                // Working days already excludes weekly-offs & holidays; full attendance on all working days = 100%
                (workedDaysX10 + paidLeaveX10 - latePenaltyDaysX10).coerceAtLeast(0)
            }
            Step6BConstants.WD_FIXED_26 -> {
                // Fixed 26 excludes 4 weekly-offs; holidays remain paid if enabled
                (workedDaysX10 + paidLeaveX10 + holidayX10 - latePenaltyDaysX10).coerceAtLeast(0)
            }
            else -> {
                // Calendar days includes weekly-offs and holidays when paid
                (workedDaysX10 + paidLeaveX10 + holidayX10 + weeklyOffX10 - latePenaltyDaysX10).coerceAtLeast(0)
            }
        }
        val payableDaysX10 = (override?.payableDaysX10 ?: computedPayableDaysX10).coerceAtLeast(0)

        // 5. Resolve active salary structure in force on month end
        val activeStruct = SalaryStructureCalculator.activeStructureForDate(
            structures = salaryStructures,
            employeeId = employee.id,
            asOfEpochMs = monthEndMs
        )
        val salaryType = activeStruct?.salaryType ?: employee.salaryType
        val baseRatePaise = (activeStruct?.basicPayPaise ?: employee.basicPayPaise).coerceAtLeast(0L)
        val structureAllowances = activeStruct?.let { SalaryStructureCalculator.parseLines(it.allowancesJson) }.orEmpty()
        val structureDeductions = activeStruct?.let { SalaryStructureCalculator.parseLines(it.deductionsJson) }.orEmpty()

        val workHoursPerDay = setting.workHoursPerDay.coerceIn(1, 24)
        val overtimeMinutes = (override?.overtimeMinutes ?: att.overtimeMinutes).coerceAtLeast(0)

        // 6. Compute Base / Units Earnings + Allowances + Overtime
        val earningsList = ArrayList<PayrollBreakdownEntry>()
        val earnedBasicPaise: Long
        var hraPaise = 0L
        var otherAllowancesPaise = 0L
        val unitsWorkedX10: Int
        val hourlyRatePaise: Long

        when (salaryType) {
            Step6AConstants.SALARY_DAILY -> {
                unitsWorkedX10 = (override?.unitsWorkedX10 ?: (workedDaysX10 + paidLeaveX10)).coerceAtLeast(0)
                earnedBasicPaise = roundDiv(baseRatePaise * unitsWorkedX10.toLong(), 10L)
                hourlyRatePaise = roundDiv(baseRatePaise, workHoursPerDay.toLong())
                earningsList.add(PayrollBreakdownEntry("Daily Wage (${Step6AConstants.formatDaysX10(unitsWorkedX10)}d)", earnedBasicPaise))
                // Apply any fixed/percent allowances on earned basic
                structureAllowances.forEach { al ->
                    val amt = SalaryStructureCalculator.computeLinePaise(al, earnedBasicPaise)
                    if (amt > 0L) {
                        if (al.name.equals("HRA", ignoreCase = true)) hraPaise += amt else otherAllowancesPaise += amt
                        earningsList.add(PayrollBreakdownEntry(al.name, amt))
                    }
                }
            }
            Step6AConstants.SALARY_HOURLY -> {
                val defaultHoursX10 = workedDaysX10 * workHoursPerDay // e.g., 20 days (200) * 8h = 1600 -> 160.0 hrs
                unitsWorkedX10 = (override?.unitsWorkedX10 ?: defaultHoursX10).coerceAtLeast(0)
                earnedBasicPaise = roundDiv(baseRatePaise * unitsWorkedX10.toLong(), 10L)
                hourlyRatePaise = baseRatePaise
                earningsList.add(PayrollBreakdownEntry("Hourly Pay (${Step6AConstants.formatDaysX10(unitsWorkedX10)}h)", earnedBasicPaise))
                structureAllowances.forEach { al ->
                    val amt = SalaryStructureCalculator.computeLinePaise(al, earnedBasicPaise)
                    if (amt > 0L) {
                        if (al.name.equals("HRA", ignoreCase = true)) hraPaise += amt else otherAllowancesPaise += amt
                        earningsList.add(PayrollBreakdownEntry(al.name, amt))
                    }
                }
            }
            Step6AConstants.SALARY_PIECE_RATE, Step6AConstants.SALARY_COMMISSION -> {
                val defaultUnitsX10 = if (workedDaysX10 > 0) workedDaysX10 else 0
                unitsWorkedX10 = (override?.unitsWorkedX10 ?: defaultUnitsX10).coerceAtLeast(0)
                earnedBasicPaise = roundDiv(baseRatePaise * unitsWorkedX10.toLong(), 10L)
                hourlyRatePaise = roundDiv(baseRatePaise, workHoursPerDay.toLong())
                val lbl = if (salaryType == Step6AConstants.SALARY_PIECE_RATE) {
                    "Piece-rate (${Step6AConstants.formatDaysX10(unitsWorkedX10)} units)"
                } else {
                    "Commission (${Step6AConstants.formatDaysX10(unitsWorkedX10)} units)"
                }
                earningsList.add(PayrollBreakdownEntry(lbl, earnedBasicPaise))
                structureAllowances.forEach { al ->
                    val amt = SalaryStructureCalculator.computeLinePaise(al, earnedBasicPaise)
                    if (amt > 0L) {
                        if (al.name.equals("HRA", ignoreCase = true)) hraPaise += amt else otherAllowancesPaise += amt
                        earningsList.add(PayrollBreakdownEntry(al.name, amt))
                    }
                }
            }
            else -> {
                // MONTHLY salary: prorate basic & allowances by payableDays / workingDays
                unitsWorkedX10 = payableDaysX10
                val denom = workingDays.toLong() * 10L
                val fullAllowancesList = structureAllowances.map { al ->
                    al to SalaryStructureCalculator.computeLinePaise(al, baseRatePaise)
                }
                val monthlyGross = baseRatePaise + fullAllowancesList.sumOf { it.second }
                hourlyRatePaise = roundDiv(monthlyGross, workingDays.toLong() * workHoursPerDay.toLong())

                earnedBasicPaise = roundDiv(baseRatePaise * payableDaysX10.toLong(), denom)
                earningsList.add(PayrollBreakdownEntry("Basic Salary", earnedBasicPaise))

                fullAllowancesList.forEach { (al, fullAmt) ->
                    val earnedAmt = roundDiv(fullAmt * payableDaysX10.toLong(), denom)
                    if (earnedAmt > 0L) {
                        if (al.name.equals("HRA", ignoreCase = true)) hraPaise += earnedAmt else otherAllowancesPaise += earnedAmt
                        earningsList.add(PayrollBreakdownEntry(al.name, earnedAmt))
                    }
                }
            }
        }

        // 7. Overtime pay = (overtimeMinutes / 60) * hourlyRate * (overtimeMultiplierBps / 10000)
        val overtimePayPaise = if (overtimeMinutes > 0 && hourlyRatePaise > 0L && setting.overtimeMultiplierBps > 0) {
            roundDiv(
                overtimeMinutes.toLong() * hourlyRatePaise * setting.overtimeMultiplierBps.toLong(),
                60L * 10_000L
            )
        } else {
            0L
        }
        if (overtimePayPaise > 0L) {
            earningsList.add(PayrollBreakdownEntry("Overtime (${Step6AConstants.formatOvertimeMinutes(overtimeMinutes)})", overtimePayPaise))
        }

        val bonusPaise = (override?.bonusPaise ?: 0L).coerceAtLeast(0L)
        val incentivePaise = (override?.incentivePaise ?: 0L).coerceAtLeast(0L)
        val arrearsPaise = (override?.arrearsPaise ?: 0L).coerceAtLeast(0L)
        if (bonusPaise > 0L) earningsList.add(PayrollBreakdownEntry("Bonus", bonusPaise))
        if (incentivePaise > 0L) earningsList.add(PayrollBreakdownEntry("Incentive", incentivePaise))
        if (arrearsPaise > 0L) earningsList.add(PayrollBreakdownEntry("Arrears", arrearsPaise))

        val grossEarningsPaise = earnedBasicPaise + hraPaise + otherAllowancesPaise +
            overtimePayPaise + bonusPaise + incentivePaise + arrearsPaise

        // 8. Statutory & Custom Deductions (respecting editable caps & structure toggles)
        val pfStructLine = structureDeductions.firstOrNull {
            it.name.equals("PF", ignoreCase = true) || it.name.contains("Provident", ignoreCase = true)
        }
        val esiStructLine = structureDeductions.firstOrNull {
            it.name.equals("ESI", ignoreCase = true) || it.name.contains("ESIC", ignoreCase = true)
        }
        val ptStructLine = structureDeductions.firstOrNull {
            it.name.equals("PT", ignoreCase = true) || it.name.contains("Professional Tax", ignoreCase = true)
        }
        val tdsStructLine = structureDeductions.firstOrNull {
            it.name.equals("TDS", ignoreCase = true) || it.name.contains("Income Tax", ignoreCase = true)
        }

        // PF: only applied when explicitly entered on the employee (never auto-deducted or auto-filled for zero lines)
        val pfBasePaise = if (setting.pfEnabled && setting.pfWageCeilingPaise > 0L) {
            min(earnedBasicPaise, setting.pfWageCeilingPaise)
        } else {
            earnedBasicPaise
        }
        val computedPfEmp = when {
            grossEarningsPaise <= 0L -> 0L
            pfStructLine != null -> when (pfStructLine.mode) {
                SalaryComponentMode.FIXED -> pfStructLine.amountPaise.coerceAtLeast(0L)
                SalaryComponentMode.PERCENT -> {
                    if (pfStructLine.percentBps > 0) {
                        roundDiv(pfBasePaise * pfStructLine.percentBps.toLong(), 10_000L)
                    } else {
                        0L
                    }
                }
            }
            else -> 0L
        }
        val pfEmployeePaise = (override?.pfEmployeeOverridePaise ?: computedPfEmp).coerceAtLeast(0L)
        val pfEmployerPaise = if (pfEmployeePaise > 0L && setting.pfEnabled) {
            roundDiv(pfBasePaise * setting.pfEmployerBps.toLong(), 10_000L)
        } else {
            0L
        }

        // ESI: only applied when explicitly entered on the employee (respects statutory ceiling when ESI setting is on)
        val esiWithinCeiling = !setting.esiEnabled || setting.esiGrossCeilingPaise <= 0L || grossEarningsPaise <= setting.esiGrossCeilingPaise
        val esiEligible = grossEarningsPaise > 0L && esiWithinCeiling
        val computedEsiEmp = when {
            !esiEligible -> 0L
            esiStructLine != null -> when (esiStructLine.mode) {
                SalaryComponentMode.FIXED -> esiStructLine.amountPaise.coerceAtLeast(0L)
                SalaryComponentMode.PERCENT -> {
                    if (esiStructLine.percentBps > 0) {
                        roundDiv(grossEarningsPaise * esiStructLine.percentBps.toLong(), 10_000L)
                    } else {
                        0L
                    }
                }
            }
            else -> 0L
        }
        val esiEmployeePaise = (override?.esiEmployeeOverridePaise ?: computedEsiEmp).coerceAtLeast(0L)
        val esiEmployerPaise = if (esiEmployeePaise > 0L && setting.esiEnabled && esiEligible) {
            roundDiv(grossEarningsPaise * setting.esiEmployerBps.toLong(), 10_000L)
        } else {
            0L
        }

        // PT: uses explicit employee PT amount if entered > 0, else editable PT slabs only when company PT setting is ON
        val computedPt = when {
            grossEarningsPaise <= 0L -> 0L
            ptStructLine != null && ptStructLine.mode == SalaryComponentMode.FIXED && ptStructLine.amountPaise > 0L ->
                ptStructLine.amountPaise
            ptStructLine != null && ptStructLine.mode == SalaryComponentMode.PERCENT && ptStructLine.percentBps > 0 ->
                roundDiv(earnedBasicPaise * ptStructLine.percentBps.toLong(), 10_000L)
            setting.ptEnabled -> computeProfessionalTaxPaise(grossEarningsPaise, setting)
            else -> 0L
        }
        val ptPaise = (override?.ptOverridePaise ?: computedPt).coerceAtLeast(0L)

        // TDS
        val computedTds = if (tdsStructLine != null && grossEarningsPaise > 0L) {
            SalaryStructureCalculator.computeLinePaise(tdsStructLine, earnedBasicPaise)
        } else {
            0L
        }
        val tdsPaise = (override?.tdsOverridePaise ?: computedTds).coerceAtLeast(0L)

        // Custom / other deductions from salary structure
        val statutoryLines = setOfNotNull(pfStructLine, esiStructLine, ptStructLine, tdsStructLine)
        val customDedEntries = ArrayList<PayrollBreakdownEntry>()
        structureDeductions
            .filter { it !in statutoryLines }
            .forEach { d ->
                val amt = if (grossEarningsPaise > 0L) SalaryStructureCalculator.computeLinePaise(d, earnedBasicPaise) else 0L
                if (amt > 0L) customDedEntries.add(PayrollBreakdownEntry(d.name, amt))
            }
        val computedOtherDed = customDedEntries.sumOf { it.amountPaise }
        val otherDeductionsPaise = (override?.otherDeductionsOverridePaise ?: computedOtherDed).coerceAtLeast(0L)

        // 9. Advance Recovery (planned from active advances, capped to remaining & available net)
        val empAdvances = activeAdvances.filter { it.employeeId == employee.id }
        val plannedItems = planAdvanceRecoveries(empAdvances, monthKey)
        val totalRemainingAdvances = empAdvances.filter { !it.isDeleted && it.status == Step6BConstants.ADVANCE_ACTIVE }
            .sumOf { it.remainingPaise.coerceAtLeast(0L) }
        val plannedSum = plannedItems.sumOf { it.plannedAmountPaise }
        val statutoryAndOtherDed = pfEmployeePaise + esiEmployeePaise + ptPaise + tdsPaise + otherDeductionsPaise
        val netBeforeAdvance = (grossEarningsPaise - statutoryAndOtherDed).coerceAtLeast(0L)
        val desiredAdvanceRecovery = override?.advanceRecoveryOverridePaise ?: plannedSum
        val advanceRecoveryPaise = desiredAdvanceRecovery
            .coerceAtLeast(0L)
            .coerceAtMost(if (override?.advanceRecoveryOverridePaise != null) netBeforeAdvance else min(totalRemainingAdvances, netBeforeAdvance))

        // Adjust planned item allocations proportionally / FIFO to match effective advanceRecoveryPaise
        val allocatedRecoveries = ArrayList<AdvanceRecoveryPlanItem>()
        var remainingToAllocate = advanceRecoveryPaise
        plannedItems.forEach { item ->
            if (remainingToAllocate <= 0L) return@forEach
            val take = min(item.plannedAmountPaise, remainingToAllocate)
            if (take > 0L) {
                allocatedRecoveries.add(AdvanceRecoveryPlanItem(item.advanceLoanId, take))
                remainingToAllocate -= take
            }
        }
        if (remainingToAllocate > 0L) {
            // If user increased advance recovery manually above scheduled EMI, allocate FIFO across remaining active advances
            val usedByAdv = allocatedRecoveries.associate { it.advanceLoanId to it.plannedAmountPaise }.toMutableMap()
            empAdvances
                .filter { !it.isDeleted && it.status == Step6BConstants.ADVANCE_ACTIVE && it.remainingPaise > 0L }
                .sortedBy { it.advanceDateMs }
                .forEach { adv ->
                    if (remainingToAllocate <= 0L) return@forEach
                    val already = usedByAdv[adv.id] ?: 0L
                    val headroom = (adv.remainingPaise - already).coerceAtLeast(0L)
                    val extra = min(headroom, remainingToAllocate)
                    if (extra > 0L) {
                        val existingIdx = allocatedRecoveries.indexOfFirst { it.advanceLoanId == adv.id }
                        if (existingIdx >= 0) {
                            val prev = allocatedRecoveries[existingIdx]
                            allocatedRecoveries[existingIdx] = prev.copy(plannedAmountPaise = prev.plannedAmountPaise + extra)
                        } else {
                            allocatedRecoveries.add(AdvanceRecoveryPlanItem(adv.id, extra))
                        }
                        usedByAdv[adv.id] = already + extra
                        remainingToAllocate -= extra
                    }
                }
        }

        // Build itemized deductions list for Payslip & UI
        val deductionsList = ArrayList<PayrollBreakdownEntry>()
        if (pfEmployeePaise > 0L) deductionsList.add(PayrollBreakdownEntry("Provident Fund (PF)", pfEmployeePaise))
        if (esiEmployeePaise > 0L) deductionsList.add(PayrollBreakdownEntry("ESI (Employee)", esiEmployeePaise))
        if (ptPaise > 0L) deductionsList.add(PayrollBreakdownEntry("Professional Tax", ptPaise))
        if (tdsPaise > 0L) deductionsList.add(PayrollBreakdownEntry("TDS", tdsPaise))
        if (override?.otherDeductionsOverridePaise != null) {
            if (otherDeductionsPaise > 0L) deductionsList.add(PayrollBreakdownEntry("Other Deductions", otherDeductionsPaise))
        } else {
            deductionsList.addAll(customDedEntries)
        }
        if (advanceRecoveryPaise > 0L) deductionsList.add(PayrollBreakdownEntry("Advance Recovery", advanceRecoveryPaise))

        val totalDeductionsPaise = pfEmployeePaise + esiEmployeePaise + ptPaise + tdsPaise +
            otherDeductionsPaise + advanceRecoveryPaise
        val rawNetPaise = (grossEarningsPaise - totalDeductionsPaise).coerceAtLeast(0L)
        val (roundedNetPaise, roundOffPaise) = applyNetPayRounding(rawNetPaise, roundingMode)

        val lineStatus = override?.lineStatus ?: Step6BConstants.LINE_ACTIVE
        val now = System.currentTimeMillis()
        val lineEntity = PayrollLineEntity(
            id = lineId,
            companyId = companyId,
            payrollRunId = payrollRunId,
            monthKey = monthKey,
            employeeId = employee.id,
            employeeCode = employee.employeeCode,
            employeeName = employee.fullName,
            department = employee.department,
            role = employee.role,
            salaryType = salaryType,
            workingDays = workingDays,
            presentDaysX10 = (att.presentDays + att.lateDays) * 10 + att.halfDays * 5,
            paidLeaveDaysX10 = att.paidLeaveDays * 10,
            unpaidLeaveDaysX10 = att.unpaidLeaveDays * 10,
            holidayDaysX10 = att.holidayDays * 10,
            weeklyOffDaysX10 = att.weeklyOffDays * 10,
            absentDaysX10 = att.absentDays * 10,
            halfDays = att.halfDays,
            lateDays = att.lateDays,
            payableDaysX10 = payableDaysX10,
            unitsWorkedX10 = unitsWorkedX10,
            overtimeMinutes = overtimeMinutes,
            basicPayPaise = baseRatePaise,
            earnedBasicPaise = earnedBasicPaise,
            hraPaise = hraPaise,
            otherAllowancesPaise = otherAllowancesPaise,
            overtimePayPaise = overtimePayPaise,
            bonusPaise = bonusPaise,
            incentivePaise = incentivePaise,
            arrearsPaise = arrearsPaise,
            grossEarningsPaise = grossEarningsPaise,
            pfEmployeePaise = pfEmployeePaise,
            pfEmployerPaise = pfEmployerPaise,
            esiEmployeePaise = esiEmployeePaise,
            esiEmployerPaise = esiEmployerPaise,
            ptPaise = ptPaise,
            tdsPaise = tdsPaise,
            otherDeductionsPaise = otherDeductionsPaise,
            advanceRecoveryPaise = advanceRecoveryPaise,
            totalDeductionsPaise = totalDeductionsPaise,
            roundOffPaise = roundOffPaise,
            netPayPaise = roundedNetPaise,
            paidPaise = 0L,
            pendingPaise = if (lineStatus == Step6BConstants.LINE_SKIPPED) 0L else roundedNetPaise,
            earningsBreakdownJson = serializeBreakdown(earningsList),
            deductionsBreakdownJson = serializeBreakdown(deductionsList),
            lineStatus = lineStatus,
            paymentStatus = Step6BConstants.PAY_UNPAID,
            note = override?.note.orEmpty(),
            createdAt = now,
            updatedAt = now
        )
        return ComputedPayrollLineResult(
            line = lineEntity,
            plannedAdvanceRecoveries = if (lineStatus == Step6BConstants.LINE_SKIPPED) emptyList() else allocatedRecoveries
        )
    }

    /**
     * Recomputes a single edited [PayrollLineEntity] when the user adjusts days/units, overtime,
     * bonus, incentive, arrears, deductions, or advance recovery in the edit sheet.
     */
    fun recalculateEditedLine(
        existing: PayrollLineEntity,
        employee: EmployeeEntity,
        salaryStructures: List<SalaryStructureEntity>,
        attendanceRecords: List<AttendanceEntity>,
        holidays: List<HolidayEntity>,
        activeAdvances: List<AdvanceLoanEntity>,
        setting: PayrollSettingEntity,
        roundingMode: RoundingModeOption,
        override: PayrollLineOverrideInput
    ): ComputedPayrollLineResult {
        val (year, month) = Step6AConstants.parseMonthKey(existing.monthKey)
        val recomputed = computeEmployeePayrollLine(
            companyId = existing.companyId,
            payrollRunId = existing.payrollRunId,
            lineId = existing.id,
            employee = employee,
            year = year,
            month1Based = month,
            salaryStructures = salaryStructures,
            attendanceRecords = attendanceRecords,
            holidays = holidays,
            activeAdvances = activeAdvances,
            setting = setting,
            roundingMode = roundingMode,
            override = override
        )
        val paid = existing.paidPaise.coerceAtLeast(0L)
        val pending = if (override.lineStatus == Step6BConstants.LINE_SKIPPED) {
            0L
        } else {
            (recomputed.line.netPayPaise - paid).coerceAtLeast(0L)
        }
        val payStatus = when {
            override.lineStatus == Step6BConstants.LINE_SKIPPED -> Step6BConstants.PAY_UNPAID
            paid <= 0L -> Step6BConstants.PAY_UNPAID
            pending == 0L -> Step6BConstants.PAY_PAID
            else -> Step6BConstants.PAY_PARTIALLY_PAID
        }
        return recomputed.copy(
            line = recomputed.line.copy(
                paidPaise = paid,
                pendingPaise = pending,
                paymentStatus = payStatus,
                createdAt = existing.createdAt
            )
        )
    }

    /**
     * Lightweight single-line recalculation for live preview in the edit sheet (strictly integer paise).
     */
    fun recalculateEditedLine(
        original: PayrollLineEntity,
        override: PayrollLineOverrideInput,
        setting: PayrollSettingEntity,
        roundingMode: RoundingModeOption
    ): PayrollLineEntity {
        if (override.lineStatus == Step6BConstants.LINE_SKIPPED) {
            return original.copy(
                lineStatus = Step6BConstants.LINE_SKIPPED,
                note = override.note,
                earnedBasicPaise = 0L,
                hraPaise = 0L,
                otherAllowancesPaise = 0L,
                overtimePayPaise = 0L,
                bonusPaise = 0L,
                incentivePaise = 0L,
                arrearsPaise = 0L,
                grossEarningsPaise = 0L,
                pfEmployeePaise = 0L,
                pfEmployerPaise = 0L,
                esiEmployeePaise = 0L,
                esiEmployerPaise = 0L,
                ptPaise = 0L,
                tdsPaise = 0L,
                otherDeductionsPaise = 0L,
                advanceRecoveryPaise = 0L,
                totalDeductionsPaise = 0L,
                roundOffPaise = 0L,
                netPayPaise = 0L,
                pendingPaise = 0L,
                paymentStatus = Step6BConstants.PAY_UNPAID,
                earningsBreakdownJson = "[]",
                deductionsBreakdownJson = "[]",
                updatedAt = System.currentTimeMillis()
            )
        }

        val workingDays = original.workingDays.coerceAtLeast(1)
        val newPayableDaysX10 = (override.payableDaysX10 ?: original.payableDaysX10).coerceAtLeast(0)
        val newUnitsX10 = (override.unitsWorkedX10 ?: original.unitsWorkedX10).coerceAtLeast(0)
        val newOtMin = (override.overtimeMinutes ?: original.overtimeMinutes).coerceAtLeast(0)

        // Pro-rate basic, HRA & other allowances cleanly using exact integer ratio
        val earnedBasic = when (original.salaryType) {
            Step6AConstants.SALARY_MONTHLY -> {
                if (original.payableDaysX10 > 0) {
                    roundDiv(original.earnedBasicPaise * newPayableDaysX10.toLong(), original.payableDaysX10.toLong())
                } else {
                    roundDiv(original.basicPayPaise * newPayableDaysX10.toLong(), workingDays.toLong() * 10L)
                }
            }
            Step6AConstants.SALARY_DAILY, Step6AConstants.SALARY_HOURLY, Step6AConstants.SALARY_PIECE_RATE -> {
                roundDiv(original.basicPayPaise * newUnitsX10.toLong(), 10L)
            }
            else -> original.earnedBasicPaise
        }.coerceAtLeast(0L)

        val earnedHra = if (original.salaryType == Step6AConstants.SALARY_MONTHLY && original.payableDaysX10 > 0) {
            roundDiv(original.hraPaise * newPayableDaysX10.toLong(), original.payableDaysX10.toLong())
        } else {
            original.hraPaise
        }.coerceAtLeast(0L)

        val earnedOtherAllowances = if (original.salaryType == Step6AConstants.SALARY_MONTHLY && original.payableDaysX10 > 0) {
            roundDiv(original.otherAllowancesPaise * newPayableDaysX10.toLong(), original.payableDaysX10.toLong())
        } else {
            original.otherAllowancesPaise
        }.coerceAtLeast(0L)

        val workHoursPerDay = setting.workHoursPerDay.coerceIn(1, 24)
        val hourlyRatePaise = when (original.salaryType) {
            Step6AConstants.SALARY_HOURLY -> original.basicPayPaise
            Step6AConstants.SALARY_DAILY -> roundDiv(original.basicPayPaise, workHoursPerDay.toLong())
            else -> roundDiv(original.basicPayPaise, workingDays.toLong() * workHoursPerDay.toLong())
        }.coerceAtLeast(0L)
        val overtimePay = if (newOtMin > 0 && hourlyRatePaise > 0L) {
            roundDiv(hourlyRatePaise * newOtMin.toLong() * setting.overtimeMultiplierBps.toLong(), 60L * 10_000L)
        } else 0L

        val bonus = override.bonusPaise.coerceAtLeast(0L)
        val incentive = override.incentivePaise.coerceAtLeast(0L)
        val arrears = override.arrearsPaise.coerceAtLeast(0L)
        val gross = earnedBasic + earnedHra + earnedOtherAllowances + overtimePay + bonus + incentive + arrears

        val pfBasis = min(earnedBasic, setting.pfWageCeilingPaise.coerceAtLeast(0L))
        val pfEmp = override.pfEmployeeOverridePaise ?: if (setting.pfEnabled && original.pfEmployeePaise > 0L) {
            roundDiv(pfBasis * setting.pfEmployeeBps.toLong(), 10_000L)
        } else 0L
        val pfEmployer = if (setting.pfEnabled && original.pfEmployerPaise > 0L) {
            roundDiv(pfBasis * setting.pfEmployerBps.toLong(), 10_000L)
        } else 0L

        val esiEligible = setting.esiEnabled && gross > 0L && gross <= setting.esiGrossCeilingPaise && original.esiEmployeePaise > 0L
        val esiEmp = override.esiEmployeeOverridePaise ?: if (esiEligible) {
            roundDiv(gross * setting.esiEmployeeBps.toLong(), 10_000L)
        } else 0L
        val esiEmployer = if (esiEligible) {
            roundDiv(gross * setting.esiEmployerBps.toLong(), 10_000L)
        } else 0L

        val pt = override.ptOverridePaise ?: if (setting.ptEnabled && original.ptPaise > 0L) {
            computeProfessionalTaxPaise(gross, setting)
        } else 0L

        val tds = (override.tdsOverridePaise ?: original.tdsPaise).coerceAtLeast(0L)
        val otherDed = (override.otherDeductionsOverridePaise ?: original.otherDeductionsPaise).coerceAtLeast(0L)
        val advRec = (override.advanceRecoveryOverridePaise ?: original.advanceRecoveryPaise).coerceAtLeast(0L)

        val totalDed = pfEmp + esiEmp + pt + tds + otherDed + advRec
        val rawNet = (gross - totalDed).coerceAtLeast(0L)
        val (roundedNet, roundOff) = applyNetPayRounding(rawNet, roundingMode)

        val earningsEntries = buildList {
            if (earnedBasic > 0L) add(PayrollBreakdownEntry("Basic / Earned Pay", earnedBasic))
            if (earnedHra > 0L) add(PayrollBreakdownEntry("HRA", earnedHra))
            if (earnedOtherAllowances > 0L) add(PayrollBreakdownEntry("Allowances", earnedOtherAllowances))
            if (overtimePay > 0L) add(PayrollBreakdownEntry("Overtime", overtimePay))
            if (bonus > 0L) add(PayrollBreakdownEntry("Bonus", bonus))
            if (incentive > 0L) add(PayrollBreakdownEntry("Incentive", incentive))
            if (arrears > 0L) add(PayrollBreakdownEntry("Arrears", arrears))
        }
        val deductionEntries = buildList {
            if (pfEmp > 0L) add(PayrollBreakdownEntry("Provident Fund (PF)", pfEmp))
            if (esiEmp > 0L) add(PayrollBreakdownEntry("ESI", esiEmp))
            if (pt > 0L) add(PayrollBreakdownEntry("Professional Tax", pt))
            if (tds > 0L) add(PayrollBreakdownEntry("TDS", tds))
            if (otherDed > 0L) add(PayrollBreakdownEntry("Other Deductions", otherDed))
            if (advRec > 0L) add(PayrollBreakdownEntry("Advance Recovery", advRec))
        }

        val paid = original.paidPaise.coerceAtLeast(0L)
        val pending = (roundedNet - paid).coerceAtLeast(0L)
        val payStatus = when {
            paid <= 0L -> Step6BConstants.PAY_UNPAID
            pending == 0L -> Step6BConstants.PAY_PAID
            else -> Step6BConstants.PAY_PARTIALLY_PAID
        }

        return original.copy(
            lineStatus = override.lineStatus,
            payableDaysX10 = newPayableDaysX10,
            unitsWorkedX10 = newUnitsX10,
            overtimeMinutes = newOtMin,
            earnedBasicPaise = earnedBasic,
            hraPaise = earnedHra,
            otherAllowancesPaise = earnedOtherAllowances,
            overtimePayPaise = overtimePay,
            bonusPaise = bonus,
            incentivePaise = incentive,
            arrearsPaise = arrears,
            grossEarningsPaise = gross,
            pfEmployeePaise = pfEmp,
            pfEmployerPaise = pfEmployer,
            esiEmployeePaise = esiEmp,
            esiEmployerPaise = esiEmployer,
            ptPaise = pt,
            tdsPaise = tds,
            otherDeductionsPaise = otherDed,
            advanceRecoveryPaise = advRec,
            totalDeductionsPaise = totalDed,
            roundOffPaise = roundOff,
            netPayPaise = roundedNet,
            pendingPaise = pending,
            paymentStatus = payStatus,
            earningsBreakdownJson = serializeBreakdown(earningsEntries),
            deductionsBreakdownJson = serializeBreakdown(deductionEntries),
            note = override.note,
            updatedAt = System.currentTimeMillis()
        )
    }

    /**
     * Evaluates whether a Bell / Local notification should fire:
     * "Payroll for <month> not run yet" after the configured [PayrollSettingEntity.paydayOfMonth].
     */
    fun evaluatePayrollDueAlert(
        employees: List<EmployeeEntity>,
        payrollRuns: List<PayrollRunEntity>,
        setting: PayrollSettingEntity,
        nowMs: Long = System.currentTimeMillis()
    ): PayrollDueAlertState {
        val activeStaffCount = employees.count { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
        if (activeStaffCount == 0) {
            return PayrollDueAlertState(false, "", "", "")
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        val payday = setting.paydayOfMonth.coerceIn(1, 28)
        if (dayOfMonth <= payday) {
            return PayrollDueAlertState(false, "", "", "")
        }
        // If payday <= 10 (e.g., 5th of the month), companies typically pay the previous month's salary;
        // if payday > 10 (e.g., 28th), they pay the current month's salary.
        val targetCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            if (payday <= 10) add(Calendar.MONTH, -1)
        }
        val targetYear = targetCal.get(Calendar.YEAR)
        val targetMonth = targetCal.get(Calendar.MONTH) + 1
        val targetMonthKey = Step6AConstants.toMonthKey(targetYear, targetMonth)
        val targetLabel = Step6AConstants.formatMonthLabel(targetYear, targetMonth)

        val hasRun = payrollRuns.any { !it.isDeleted && it.monthKey == targetMonthKey }
        return if (!hasRun) {
            PayrollDueAlertState(
                isDue = true,
                targetMonthKey = targetMonthKey,
                targetMonthLabel = targetLabel,
                message = "Payroll for $targetLabel not run yet"
            )
        } else {
            PayrollDueAlertState(false, targetMonthKey, targetLabel, "")
        }
    }
}
