package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AttendanceEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.PayrollSettingEntity
import com.example.core.database.PayslipEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.SalaryStructureEntity
import com.example.core.database.ThemeMode
import com.example.core.database.VanijyaDatabase
import com.example.core.model.FinanceAlertNotificationHelper
import com.example.core.model.PayrollEngine
import com.example.core.model.PayrollLineOverrideInput
import com.example.core.model.PtSlab
import com.example.core.model.SalaryComponentLine
import com.example.core.model.SalaryComponentMode
import com.example.core.model.SalaryStructureCalculator
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.Step6BReportPdfGenerators
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.core.pdf.ZoomablePdfPreviewScreen
import com.example.feature.staff.AdvanceFormSubScreen
import com.example.feature.staff.PayrollSettingsEditorSubScreen
import com.example.feature.staff.StaffFoundationScreen
import com.example.feature.staff.StaffScreenCallbacks
import com.example.feature.staff.StaffScreenData
import com.example.feature.staff.StaffShellProps
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step6BPayrollAdvancesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_6b"
    private val baseMs = 1_775_000_000_000L // April 2026

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = companyId,
        companyId = companyId,
        businessName = "Shree Ganesh Traders",
        legalName = "Shree Ganesh Traders Pvt. Ltd.",
        ownerName = "Ramesh Sharma",
        gstin = "27AABCS1429B1Z5",
        pan = "AABCS1429B",
        stateCode = "27",
        stateName = "Maharashtra",
        address = "Plot 42, Market Yard, Pune 411037",
        phone = "+91 98765 43210",
        email = "accounts@shreeganesh.in",
        gstMode = "REGULAR_GST",
        bankName = "HDFC Bank",
        bankAccountNo = "50200011224821",
        bankIfsc = "HDFC0000123",
        upiId = "shreeganesh@hdfcbank",
        createdAt = baseMs,
        updatedAt = baseMs
    )

    private fun sampleBankAccount(): BankAccountEntity = BankAccountEntity(
        id = "bank_hdfc_1",
        companyId = companyId,
        accountName = "HDFC Current A/c",
        bankName = "HDFC Bank",
        accountNumber = "50200011224821",
        ifscCode = "HDFC0000123",
        upiId = "shreeganesh@hdfcbank",
        openingBalancePaise = 500_000_00L,
        isDefault = true,
        isActive = true,
        createdAt = baseMs,
        updatedAt = baseMs
    )

    private fun makeEmployee(
        id: String,
        code: String,
        name: String,
        department: String = "Sales",
        role: String = "Executive",
        salaryType: String = Step6AConstants.SALARY_MONTHLY,
        basicPaise: Long = 20_000_00L,
        allowances: List<SalaryComponentLine> = listOf(
            SalaryComponentLine("HRA", SalaryComponentMode.FIXED, amountPaise = 4_000_00L)
        ),
        deductions: List<SalaryComponentLine> = listOf(
            SalaryComponentLine("PF", SalaryComponentMode.PERCENT, percentBps = 1200)
        ),
        weeklyOffCsv: String = "SUN"
    ): Pair<EmployeeEntity, SalaryStructureEntity> {
        val computed = SalaryStructureCalculator.computeBreakdown(
            salaryType = salaryType,
            basicPayPaise = basicPaise,
            allowances = allowances,
            deductions = deductions
        )
        val emp = EmployeeEntity(
            id = id,
            companyId = companyId,
            employeeCode = code,
            fullName = name,
            phone = "9876543210",
            department = department,
            role = role,
            joiningDateMs = baseMs - 90L * 86_400_000L,
            shiftTiming = "09:30 AM - 06:30 PM",
            weeklyOffDaysCsv = weeklyOffCsv,
            status = Step6AConstants.STATUS_ACTIVE,
            salaryType = salaryType,
            basicPayPaise = basicPaise,
            monthlyGrossPaise = computed.grossPayPaise,
            monthlyNetPaise = computed.netPayPaise,
            bankName = "HDFC Bank",
            bankAccountNo = "50100044556677",
            bankIfsc = "HDFC0000123",
            defaultPaymentMode = "BANK",
            panNumber = "ABCDE1234F",
            aadhaarNumber = "123456789012",
            createdAt = baseMs,
            updatedAt = baseMs
        )
        val struct = SalaryStructureEntity(
            id = "sal_${id}_v1",
            companyId = companyId,
            employeeId = id,
            effectiveFromMs = baseMs - 60L * 86_400_000L,
            salaryType = salaryType,
            basicPayPaise = basicPaise,
            allowancesJson = SalaryStructureCalculator.serializeLines(allowances),
            deductionsJson = SalaryStructureCalculator.serializeLines(deductions),
            grossPayPaise = computed.grossPayPaise,
            totalDeductionsPaise = computed.totalDeductionsPaise,
            netPayPaise = computed.netPayPaise,
            notes = "Initial structure",
            createdAt = baseMs,
            updatedAt = baseMs
        )
        return emp to struct
    }

    private fun buildMonthAttendance(
        employee: EmployeeEntity,
        year: Int,
        month1Based: Int,
        overridesByDay: Map<Int, Pair<String, Int>> = emptyMap(), // day -> (status, otMinutes)
        holidays: List<HolidayEntity> = emptyList()
    ): List<AttendanceEntity> {
        val days = Step6AConstants.daysInMonth(year, month1Based)
        val monthKey = Step6AConstants.toMonthKey(year, month1Based)
        val holidayKeys = holidays.map { it.dateKey }.toSet()
        val offDays = employee.weeklyOffDaysCsv.split(",").mapNotNull { token ->
            when (token.trim().uppercase()) {
                "SUN" -> Calendar.SUNDAY
                "MON" -> Calendar.MONDAY
                "TUE" -> Calendar.TUESDAY
                "WED" -> Calendar.WEDNESDAY
                "THU" -> Calendar.THURSDAY
                "FRI" -> Calendar.FRIDAY
                "SAT" -> Calendar.SATURDAY
                else -> null
            }
        }.toSet()
        val list = mutableListOf<AttendanceEntity>()
        for (d in 1..days) {
            val dk = Step6AConstants.toDateKey(year, month1Based, d)
            val cal = Calendar.getInstance().apply { set(year, month1Based - 1, d, 9, 30, 0) }
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val ov = overridesByDay[d]
            if (ov != null) {
                list.add(
                    AttendanceEntity(
                        id = "att_${employee.id}_$dk",
                        companyId = companyId,
                        employeeId = employee.id,
                        attendanceDateMs = cal.timeInMillis,
                        dateKey = dk,
                        monthKey = monthKey,
                        status = ov.first,
                        overtimeMinutes = ov.second
                    )
                )
            } else if (dk !in holidayKeys && dow !in offDays) {
                list.add(
                    AttendanceEntity(
                        id = "att_${employee.id}_$dk",
                        companyId = companyId,
                        employeeId = employee.id,
                        attendanceDateMs = cal.timeInMillis,
                        dateKey = dk,
                        monthKey = monthKey,
                        status = Step6AConstants.ATT_PRESENT
                    )
                )
            }
        }
        return list
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.coreDao().upsertCompany(sampleCompany())
            db.step5ADao().upsertBankAccount(sampleBankAccount())
            db.step6ADao().seedDefaultLeaveTypesIfEmpty(companyId)
            db.step6BDao().seedDefaultPayrollSettingIfEmpty(companyId)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // TEST 1: PayrollEngine Monthly Attendance & Working-Days Modes
    // -------------------------------------------------------------------------
    @Test
    fun payrollEngine_monthlyProration_allThreeWorkingDaysModes_exactPaise() {
        val (emp, struct) = makeEmployee(
            id = "e_m1",
            code = "EMP-001",
            name = "Ravi Kumar",
            basicPaise = 24_000_00L,
            allowances = listOf(SalaryComponentLine("HRA", SalaryComponentMode.FIXED, amountPaise = 6_000_00L)),
            deductions = emptyList()
        )
        // November 2026 has 30 days (5 Sundays: 1, 8, 15, 22, 29 -> 25 working weekdays)
        val year = 2026
        val month = 11
        val holiday10 = HolidayEntity(
            id = "hol_nov10",
            companyId = companyId,
            holidayDateMs = Step6BConstants.monthEndEpochMs(year, month),
            dateKey = 20261110,
            yearNumber = year,
            name = "Diwali Holiday"
        )
        // 3 absences (days 2, 3, 4), 1 half-day (day 5), 1 paid leave (day 6), 1 holiday (day 10)
        val att = buildMonthAttendance(
            employee = emp,
            year = year,
            month1Based = month,
            overridesByDay = mapOf(
                2 to (Step6AConstants.ATT_ABSENT to 0),
                3 to (Step6AConstants.ATT_ABSENT to 0),
                4 to (Step6AConstants.ATT_ABSENT to 0),
                5 to (Step6AConstants.ATT_HALF_DAY to 0),
                6 to (Step6AConstants.ATT_PAID_LEAVE to 0)
            ),
            holidays = listOf(holiday10)
        )
        val baseSetting = Step6BConstants.buildDefaultPayrollSetting(companyId, baseMs)
            .copy(pfEnabled = false, esiEnabled = false, ptEnabled = false)

        // A) CALENDAR_DAYS (30 days): 30 - 3 abs - 0.5 half = 26.5 payable days (265 x10)
        // Basic = 24000 * 26.5 / 30 = 21200.00; HRA = 6000 * 26.5 / 30 = 5300.00; Gross = 26500.00
        val resCal = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId,
            payrollRunId = "r1",
            lineId = "l1",
            employee = emp,
            year = year,
            month1Based = month,
            salaryStructures = listOf(struct),
            attendanceRecords = att,
            holidays = listOf(holiday10),
            activeAdvances = emptyList(),
            setting = baseSetting.copy(workingDaysMode = Step6BConstants.WD_CALENDAR_DAYS),
            roundingMode = RoundingModeOption.NEAREST
        ).line
        assertEquals(30, resCal.workingDays)
        assertEquals(265, resCal.payableDaysX10)
        assertEquals(21_200_00L, resCal.earnedBasicPaise)
        assertEquals(5_300_00L, resCal.hraPaise)
        assertEquals(26_500_00L, resCal.grossEarningsPaise)
        assertEquals(26_500_00L, resCal.netPayPaise)

        // B) FIXED_26 (26 working days): worked (19 present + 0.5 half = 19.5) + 1 paid leave + 1 holiday = 21.5 days (215 x10)
        val res26 = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId,
            payrollRunId = "r2",
            lineId = "l2",
            employee = emp,
            year = year,
            month1Based = month,
            salaryStructures = listOf(struct),
            attendanceRecords = att,
            holidays = listOf(holiday10),
            activeAdvances = emptyList(),
            setting = baseSetting.copy(workingDaysMode = Step6BConstants.WD_FIXED_26),
            roundingMode = RoundingModeOption.NEAREST
        ).line
        assertEquals(26, res26.workingDays)
        assertEquals(215, res26.payableDaysX10)
        val expectedBasic26 = PayrollEngine.roundDiv(24_000_00L * 215L, 260L)
        val expectedHra26 = PayrollEngine.roundDiv(6_000_00L * 215L, 260L)
        assertEquals(expectedBasic26, res26.earnedBasicPaise)
        assertEquals(expectedHra26, res26.hraPaise)

        // C) WORKING_DAYS_EXCL_OFFS (30 - 5 Sun - 1 Hol = 24 working days): worked 19.5 + 1 PL = 20.5 days (205 x10)
        val resExcl = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId,
            payrollRunId = "r3",
            lineId = "l3",
            employee = emp,
            year = year,
            month1Based = month,
            salaryStructures = listOf(struct),
            attendanceRecords = att,
            holidays = listOf(holiday10),
            activeAdvances = emptyList(),
            setting = baseSetting.copy(workingDaysMode = Step6BConstants.WD_EXCL_OFFS),
            roundingMode = RoundingModeOption.NEAREST
        ).line
        assertEquals(24, resExcl.workingDays)
        assertEquals(205, resExcl.payableDaysX10)
        assertEquals(20_500_00L, resExcl.earnedBasicPaise) // 24000 * 20.5 / 24 = 20500 exact
        assertEquals(5_125_00L, resExcl.hraPaise)          // 6000 * 20.5 / 24 = 5125 exact
        assertEquals(25_625_00L, resExcl.grossEarningsPaise)

        // Full attendance under WORKING_DAYS_EXCL_OFFS yields exact 100% gross (30,000)
        val fullAtt = buildMonthAttendance(emp, year, month, holidays = listOf(holiday10))
        val resFull = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId,
            payrollRunId = "r4",
            lineId = "l4",
            employee = emp,
            year = year,
            month1Based = month,
            salaryStructures = listOf(struct),
            attendanceRecords = fullAtt,
            holidays = listOf(holiday10),
            activeAdvances = emptyList(),
            setting = baseSetting.copy(workingDaysMode = Step6BConstants.WD_EXCL_OFFS),
            roundingMode = RoundingModeOption.NEAREST
        ).line
        assertEquals(240, resFull.payableDaysX10)
        assertEquals(30_000_00L, resFull.grossEarningsPaise)
    }

    // -------------------------------------------------------------------------
    // TEST 2: Overtime, Daily-Wage, Hourly & Piece-Rate Calculations
    // -------------------------------------------------------------------------
    @Test
    fun payrollEngine_overtime_daily_hourly_and_pieceRate_exactPaise() {
        val setting = Step6BConstants.buildDefaultPayrollSetting(companyId, baseMs).copy(
            pfEnabled = false,
            esiEnabled = false,
            ptEnabled = false,
            workHoursPerDay = 8,
            overtimeMultiplierBps = 15_000 // 1.5x
        )

        // 1. Daily wage: ₹800/day, 10 days worked + 2h OT (hourly = 100, OT rate = 150 -> 300)
        val (empDaily, structDaily) = makeEmployee(
            id = "e_daily", code = "EMP-D1", name = "Suresh Yadav",
            salaryType = Step6AConstants.SALARY_DAILY, basicPaise = 800_00L,
            allowances = emptyList(), deductions = emptyList()
        )
        val lineDaily = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId, payrollRunId = "r1", lineId = "ld1",
            employee = empDaily, year = 2026, month1Based = 11,
            salaryStructures = listOf(structDaily), attendanceRecords = emptyList(),
            holidays = emptyList(), activeAdvances = emptyList(), setting = setting,
            override = PayrollLineOverrideInput(unitsWorkedX10 = 100, overtimeMinutes = 120, bonusPaise = 500_00L)
        ).line
        assertEquals(8_000_00L, lineDaily.earnedBasicPaise)
        assertEquals(300_00L, lineDaily.overtimePayPaise)
        assertEquals(500_00L, lineDaily.bonusPaise)
        assertEquals(8_800_00L, lineDaily.grossEarningsPaise)

        // 2. Hourly: ₹150/hr, 120.0 hrs + 4h OT @ 1.5x (4 * 150 * 1.5 = 900)
        val (empHourly, structHourly) = makeEmployee(
            id = "e_hour", code = "EMP-H1", name = "Meena Verma",
            salaryType = Step6AConstants.SALARY_HOURLY, basicPaise = 150_00L,
            allowances = emptyList(), deductions = emptyList()
        )
        val lineHourly = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId, payrollRunId = "r1", lineId = "lh1",
            employee = empHourly, year = 2026, month1Based = 11,
            salaryStructures = listOf(structHourly), attendanceRecords = emptyList(),
            holidays = emptyList(), activeAdvances = emptyList(), setting = setting,
            override = PayrollLineOverrideInput(unitsWorkedX10 = 1200, overtimeMinutes = 240)
        ).line
        assertEquals(18_000_00L, lineHourly.earnedBasicPaise)
        assertEquals(900_00L, lineHourly.overtimePayPaise)
        assertEquals(18_900_00L, lineHourly.grossEarningsPaise)

        // 3. Piece-rate: ₹45/piece, 250 pieces = ₹11,250 + ₹750 incentive = ₹12,000
        val (empPiece, structPiece) = makeEmployee(
            id = "e_piece", code = "EMP-P1", name = "Kiran Tailor",
            salaryType = Step6AConstants.SALARY_PIECE_RATE, basicPaise = 45_00L,
            allowances = emptyList(), deductions = emptyList()
        )
        val linePiece = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId, payrollRunId = "r1", lineId = "lp1",
            employee = empPiece, year = 2026, month1Based = 11,
            salaryStructures = listOf(structPiece), attendanceRecords = emptyList(),
            holidays = emptyList(), activeAdvances = emptyList(), setting = setting,
            override = PayrollLineOverrideInput(unitsWorkedX10 = 2500, incentivePaise = 750_00L)
        ).line
        assertEquals(11_250_00L, linePiece.earnedBasicPaise)
        assertEquals(750_00L, linePiece.incentivePaise)
        assertEquals(12_000_00L, linePiece.grossEarningsPaise)
    }

    // -------------------------------------------------------------------------
    // TEST 3: Statutory Ceilings (PF ₹15k, ESI ₹21k), Editable PT Slabs & Rounding
    // -------------------------------------------------------------------------
    @Test
    fun payrollEngine_statutoryCeilings_customPtSlabs_andRoundingModes() {
        val customSlabs = listOf(
            PtSlab(0L, 1_500_000L, 0L),
            PtSlab(1_500_001L, 2_500_000L, 15_000L), // ₹150
            PtSlab(2_500_001L, 99_999_999_999L, 25_000L) // ₹250
        )
        val setting = Step6BConstants.buildDefaultPayrollSetting(companyId, baseMs).copy(
            pfEnabled = true,
            pfEmployeeBps = 1200,
            pfEmployerBps = 1200,
            pfWageCeilingPaise = 1_500_000L, // ₹15,000 cap
            esiEnabled = true,
            esiEmployeeBps = 75, // 0.75%
            esiEmployerBps = 325, // 3.25%
            esiGrossCeilingPaise = 2_100_000L, // ₹21,000 ceiling
            ptEnabled = true,
            ptSlabsJson = PayrollEngine.serializePtSlabs(customSlabs)
        )

        // Employee A: Basic ₹25,000 + HRA ₹5,000 = ₹30,000 (> ₹21k ESI ceiling, > ₹15k PF ceiling)
        val (empHigh, structHigh) = makeEmployee(
            id = "e_high", code = "EMP-HI", name = "High Earner",
            basicPaise = 25_000_00L,
            allowances = listOf(SalaryComponentLine("HRA", SalaryComponentMode.FIXED, amountPaise = 5_000_00L)),
            deductions = listOf(
                SalaryComponentLine("PF", SalaryComponentMode.PERCENT, percentBps = 1200),
                SalaryComponentLine("ESI", SalaryComponentMode.PERCENT, percentBps = 75)
            )
        )
        val fullAttHigh = buildMonthAttendance(empHigh, 2026, 11)
        val lineHigh = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId, payrollRunId = "r1", lineId = "l_hi",
            employee = empHigh, year = 2026, month1Based = 11,
            salaryStructures = listOf(structHigh), attendanceRecords = fullAttHigh,
            holidays = emptyList(), activeAdvances = emptyList(), setting = setting
        ).line
        assertEquals(30_000_00L, lineHigh.grossEarningsPaise)
        assertEquals(1_800_00L, lineHigh.pfEmployeePaise) // capped at 12% of 15,000 = 1,800
        assertEquals(1_800_00L, lineHigh.pfEmployerPaise)
        assertEquals(0L, lineHigh.esiEmployeePaise) // ineligible above 21,000 gross
        assertEquals(0L, lineHigh.esiEmployerPaise)
        assertEquals(250_00L, lineHigh.ptPaise) // custom slab > 25k -> ₹250

        // Employee B: Basic ₹12,000 + HRA ₹6,000 = ₹18,000 (<= ₹21k ESI eligible, <= ₹15k PF uncapped)
        val (empLow, structLow) = makeEmployee(
            id = "e_low", code = "EMP-LO", name = "ESI Eligible Staff",
            basicPaise = 12_000_00L,
            allowances = listOf(SalaryComponentLine("HRA", SalaryComponentMode.FIXED, amountPaise = 6_000_00L)),
            deductions = listOf(
                SalaryComponentLine("PF", SalaryComponentMode.PERCENT, percentBps = 1200),
                SalaryComponentLine("ESI", SalaryComponentMode.PERCENT, percentBps = 75)
            )
        )
        val fullAttLow = buildMonthAttendance(empLow, 2026, 11)
        val lineLow = PayrollEngine.computeEmployeePayrollLine(
            companyId = companyId, payrollRunId = "r1", lineId = "l_lo",
            employee = empLow, year = 2026, month1Based = 11,
            salaryStructures = listOf(structLow), attendanceRecords = fullAttLow,
            holidays = emptyList(), activeAdvances = emptyList(), setting = setting
        ).line
        assertEquals(18_000_00L, lineLow.grossEarningsPaise)
        assertEquals(1_440_00L, lineLow.pfEmployeePaise) // 12% of 12,000 = 1,440
        assertEquals(135_00L, lineLow.esiEmployeePaise)  // 0.75% of 18,000 = 135
        assertEquals(585_00L, lineLow.esiEmployerPaise)  // 3.25% of 18,000 = 585
        assertEquals(150_00L, lineLow.ptPaise)           // custom slab 15k..25k -> ₹150

        // Rounding modes on raw net ₹10,000.40 (1_000_040 paise)
        assertEquals(1_000_000L to -40L, PayrollEngine.applyNetPayRounding(1_000_040L, RoundingModeOption.NEAREST))
        assertEquals(1_000_100L to 60L, PayrollEngine.applyNetPayRounding(1_000_040L, RoundingModeOption.UP))
        assertEquals(1_000_000L to -40L, PayrollEngine.applyNetPayRounding(1_000_040L, RoundingModeOption.DOWN))
        assertEquals(1_000_100L to 50L, PayrollEngine.applyNetPayRounding(1_000_050L, RoundingModeOption.NEAREST))
    }

    // -------------------------------------------------------------------------
    // TEST 4: Advance Recovery Over 3 Months + Manual Repayment
    // -------------------------------------------------------------------------
    @Test
    fun advanceLoan_autoRecoveryOver3Months_andManualRepayment_atomicLedgers() = runBlocking {
        val dao6A = db.step6ADao()
        val dao6B = db.step6BDao()
        val (emp, struct) = makeEmployee("emp_adv", "EMP-010", "Sunita Sharma", basicPaise = 20_000_00L)
        dao6A.saveEmployeeWithSalaryAndDocsInTransaction(emp, struct, emptyList(), "u1", "Owner")

        // Give ₹9,000 advance via BANK with FIXED_EMI ₹3,000/month
        val savedAdv = dao6B.saveAdvanceLoanInTransaction(
            AdvanceLoanEntity(
                id = "adv_3m",
                companyId = companyId,
                employeeId = emp.id,
                employeeCode = emp.employeeCode,
                employeeName = emp.fullName,
                department = emp.department,
                amountPaise = 9_000_00L,
                remainingPaise = 9_000_00L,
                advanceDateMs = baseMs,
                paymentMode = "BANK",
                bankAccountId = "bank_hdfc_1",
                recoveryPlan = Step6BConstants.PLAN_FIXED_EMI,
                emiAmountPaise = 3_000_00L,
                note = "Festival advance"
            )
        )
        assertTrue("Bank entry ID must be recorded", savedAdv.bankEntryId.isNotBlank())
        val bankEntries = db.step5ADao().observeBankEntries(companyId).first()
        assertTrue(
            "Staff advance must post bank WITHDRAWAL entry",
            bankEntries.any { it.id == savedAdv.bankEntryId && it.direction == "WITHDRAWAL" && it.amountPaise == 9_000_00L }
        )

        // Run & approve 3 consecutive months: Oct, Nov, Dec 2026
        val months = listOf(2026 to 10, 2026 to 11, 2026 to 12)
        val expectedRemainingAfter = listOf(6_000_00L, 3_000_00L, 0L)
        months.forEachIndexed { idx, (yr, mo) ->
            val att = buildMonthAttendance(emp, yr, mo)
            att.forEach { dao6A.upsertAttendance(it) }
            val draft = dao6B.createOrRefreshDraftPayrollRunInTransaction(companyId, yr, mo)
            val lines = dao6B.getPayrollLinesForRunNow(draft.id)
            assertEquals(1, lines.size)
            assertEquals("Month ${idx + 1} auto recovery must be ₹3,000", 3_000_00L, lines.first().advanceRecoveryPaise)

            dao6B.approvePayrollRunInTransaction(draft.id)
            val updatedAdv = dao6B.getAdvanceLoanByIdNow(savedAdv.id)!!
            assertEquals(expectedRemainingAfter[idx], updatedAdv.remainingPaise)
            val expectedStatus = if (idx == 2) Step6BConstants.ADVANCE_RECOVERED else Step6BConstants.ADVANCE_ACTIVE
            assertEquals(expectedStatus, updatedAdv.status)
        }

        val autoRecoveries = dao6B.getAdvanceRecoveriesForLoanNow(savedAdv.id)
        assertEquals(3, autoRecoveries.size)
        assertEquals(9_000_00L, autoRecoveries.sumOf { it.amountPaise })

        // Verify manual repayment on a second ₹5,000 CASH advance posts Cash IN entry & updates remaining
        val cashAdv = dao6B.saveAdvanceLoanInTransaction(
            AdvanceLoanEntity(
                id = "adv_cash",
                companyId = companyId,
                employeeId = emp.id,
                employeeCode = emp.employeeCode,
                employeeName = emp.fullName,
                department = emp.department,
                amountPaise = 5_000_00L,
                remainingPaise = 5_000_00L,
                advanceDateMs = baseMs,
                paymentMode = "CASH",
                recoveryPlan = Step6BConstants.PLAN_FULL_NEXT_SALARY,
                note = "Emergency cash"
            )
        )
        assertTrue(cashAdv.cashEntryId.isNotBlank())
        val manualRec = dao6B.recordManualAdvanceRepaymentInTransaction(
            advanceLoanId = cashAdv.id,
            amountPaise = 2_000_00L,
            paymentMode = "CASH",
            bankAccountId = "",
            repaymentDateMs = baseMs + 86_400_000L,
            referenceNo = "RCPT-01",
            note = "Partial cash return"
        )
        assertNotNull(manualRec)
        val afterManual = dao6B.getAdvanceLoanByIdNow(cashAdv.id)!!
        assertEquals(2_000_00L, afterManual.recoveredPaise)
        assertEquals(3_000_00L, afterManual.remainingPaise)
        assertEquals(Step6BConstants.ADVANCE_ACTIVE, afterManual.status)
        val cashEntries = db.step5ADao().observeCashEntries(companyId).first()
        assertTrue(cashEntries.any { it.id == manualRec!!.cashEntryId && it.direction == "IN" && it.amountPaise == 2_000_00L })
    }

    // -------------------------------------------------------------------------
    // TEST 5: Atomic Salary Payment, Reversal, Lock/Unlock Audit & Payroll Alert
    // -------------------------------------------------------------------------
    @Test
    fun payrollTransactions_lockUnlockAudit_payAndReverseAllThreeLedgers_andDueAlert() = runBlocking {
        val dao6A = db.step6ADao()
        val dao6B = db.step6BDao()
        val (emp, struct) = makeEmployee("emp_tx", "EMP-020", "Amit Deshmukh", basicPaise = 25_000_00L)
        dao6A.saveEmployeeWithSalaryAndDocsInTransaction(emp, struct, emptyList(), "u1", "Owner")
        buildMonthAttendance(emp, 2026, 11).forEach { dao6A.upsertAttendance(it) }

        val draft = dao6B.createOrRefreshDraftPayrollRunInTransaction(companyId, 2026, 11)
        val draftLine = dao6B.getPayrollLinesForRunNow(draft.id).first()

        // Approve & lock run
        val approved = dao6B.approvePayrollRunInTransaction(draft.id)!!
        assertEquals(Step6BConstants.RUN_APPROVED, approved.status)

        // Persisted payslip must match approved payroll line to the exact paise
        val slip = dao6B.getPayslipForLineNow(draftLine.id)!!
        assertEquals(draftLine.grossEarningsPaise, slip.grossEarningsPaise)
        assertEquals(draftLine.totalDeductionsPaise, slip.totalDeductionsPaise)
        assertEquals(draftLine.netPayPaise, slip.netPayPaise)

        // Editing a locked line must be refused (netPay unchanged)
        dao6B.updatePayrollLineInTransaction(draftLine.copy(bonusPaise = 5_000_00L, netPayPaise = draftLine.netPayPaise + 5_000_00L))
        val afterAttempt = dao6B.getPayrollLineByIdNow(draftLine.id)!!
        assertEquals("Locked run must reject line mutations", draftLine.netPayPaise, afterAttempt.netPayPaise)

        // Unlock with blank reason must NOT unlock
        val stillLocked = dao6B.unlockPayrollRunInTransaction(draft.id, "   ")!!
        assertEquals(Step6BConstants.RUN_APPROVED, stillLocked.status)

        // Unlock with valid reason moves back to DRAFT & logs audit_log
        val unlocked = dao6B.unlockPayrollRunInTransaction(draft.id, "Correcting overtime hours")!!
        assertEquals(Step6BConstants.RUN_DRAFT, unlocked.status)
        val logs = db.coreDao().observeRecentAuditLogs(companyId).first()
        assertTrue(
            "Unlock must write UNLOCK_PAYROLL_RUN audit log with reason",
            logs.any { it.action == "UNLOCK_PAYROLL_RUN" && it.summary.contains("Correcting overtime hours") }
        )

        // Re-approve for salary payment tests
        dao6B.approvePayrollRunInTransaction(draft.id)

        // Partial salary payment via BANK: ₹10,000
        val pay1 = dao6B.recordSalaryPaymentInTransaction(
            lineId = draftLine.id,
            amountPaise = 10_000_00L,
            paymentMode = "BANK",
            bankAccountId = "bank_hdfc_1",
            paymentDateMs = baseMs,
            referenceNo = "UTR-1001",
            note = "Part 1"
        )!!
        assertTrue(pay1.bankEntryId.isNotBlank())
        assertTrue(pay1.expenseId.isNotBlank())

        // Verify all three tables updated atomically: payroll_payment + bank_entry + Salaries & Wages expense
        val bankEntries1 = db.step5ADao().observeBankEntries(companyId).first()
        val expenses1 = db.step5BDao().observeExpenses(companyId).first()
        assertTrue(bankEntries1.any { it.id == pay1.bankEntryId && it.amountPaise == 10_000_00L && it.direction == "WITHDRAWAL" })
        assertTrue(expenses1.any { it.id == pay1.expenseId && it.amountPaise == 10_000_00L && it.categoryName == "Salaries and Wages" })

        val linePartial = dao6B.getPayrollLineByIdNow(draftLine.id)!!
        assertEquals(Step6BConstants.PAY_PARTIALLY_PAID, linePartial.paymentStatus)
        assertEquals(10_000_00L, linePartial.paidPaise)
        assertEquals(draftLine.netPayPaise - 10_000_00L, linePartial.pendingPaise)
        assertEquals(Step6BConstants.RUN_PARTIALLY_PAID, dao6B.getPayrollRunByIdNow(draft.id)!!.status)

        // Pay remaining via CASH -> run becomes PAID
        val pay2 = dao6B.recordSalaryPaymentInTransaction(
            lineId = draftLine.id,
            amountPaise = linePartial.pendingPaise,
            paymentMode = "CASH",
            bankAccountId = "",
            paymentDateMs = baseMs,
            referenceNo = "CASH-02",
            note = "Balance"
        )!!
        assertEquals(Step6BConstants.RUN_PAID, dao6B.getPayrollRunByIdNow(draft.id)!!.status)
        assertEquals(0L, dao6B.getPayrollLineByIdNow(draftLine.id)!!.pendingPaise)

        // Reverse pay1 -> atomically reverses payroll_payment, bank_entry AND expense
        val reversed = dao6B.reverseSalaryPaymentInTransaction(pay1.id, "Duplicate transfer")
        assertTrue(reversed)
        assertTrue(dao6B.getPayrollPaymentByIdNow(pay1.id)!!.isReversed)
        assertFalse(db.step5ADao().observeBankEntries(companyId).first().any { it.id == pay1.bankEntryId })
        assertFalse(db.step5BDao().observeExpenses(companyId).first().any { it.id == pay1.expenseId })
        val lineAfterRev = dao6B.getPayrollLineByIdNow(draftLine.id)!!
        assertEquals(10_000_00L, lineAfterRev.pendingPaise)
        assertEquals(Step6BConstants.PAY_PARTIALLY_PAID, lineAfterRev.paymentStatus)

        // Payroll due alert evaluation & once-a-day notification throttle
        val setting = dao6B.getPayrollSettingsNow(companyId).first().copy(paydayOfMonth = 5)
        val dec10Ms = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 10, 0, 0) }.timeInMillis
        val alertDue = PayrollEngine.evaluatePayrollDueAlert(listOf(emp), emptyList(), setting, dec10Ms)
        assertTrue(alertDue.isDue)
        assertEquals("Payroll for November 2026 not run yet", alertDue.message)

        // Once November 2026 run exists, alert clears
        val alertCleared = PayrollEngine.evaluatePayrollDueAlert(
            listOf(emp),
            listOf(dao6B.getPayrollRunByIdNow(draft.id)!!),
            setting,
            dec10Ms
        )
        assertFalse(alertCleared.isDue)

        // Throttle check (clears prefs first; note notification permission may be absent in Robolectric so verify idempotent boolean)
        context.getSharedPreferences("vanijya_step5b_alerts", Context.MODE_PRIVATE).edit().clear().commit()
        val firstSend = FinanceAlertNotificationHelper.postPayrollDueAlertIfEligible(context, alertDue, dec10Ms)
        val secondSend = FinanceAlertNotificationHelper.postPayrollDueAlertIfEligible(context, alertDue, dec10Ms)
        if (firstSend) assertFalse("Second notification on same day must be throttled", secondSend)
    }

    // -------------------------------------------------------------------------
    // TEST 6: Compose UI End-to-End Flow (Run Payroll -> Approve -> Preview Payslip)
    // -------------------------------------------------------------------------
    @Test
    fun composeUiFlow_runPayroll_approve_andOpenPayslipPreview_withoutBiometricOrPin() {
        val dao6A = db.step6ADao()
        val dao6B = db.step6BDao()
        val nowCal = Calendar.getInstance()
        val curYear = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH) + 1

        val pair1 = makeEmployee("ui_e1", "EMP-001", "Aarav Deshmukh", department = "Sales", basicPaise = 28_000_00L)
        val pair2 = makeEmployee("ui_e2", "EMP-002", "Priya Nair", department = "Accounts", basicPaise = 24_000_00L)
        val pair3 = makeEmployee("ui_e3", "EMP-003", "Rohan Patil", department = "Warehouse", basicPaise = 18_000_00L)

        runBlocking {
            listOf(pair1, pair2, pair3).forEach { (e, s) ->
                dao6A.saveEmployeeWithSalaryAndDocsInTransaction(e, s, emptyList(), "u1", "Owner")
                buildMonthAttendance(e, curYear, curMonth).forEach { dao6A.upsertAttendance(it) }
            }
        }

        var runsState by mutableStateOf<List<PayrollRunEntity>>(emptyList())
        var linesState by mutableStateOf<List<PayrollLineEntity>>(emptyList())
        var payslipsState by mutableStateOf<List<PayslipEntity>>(emptyList())

        val employees = listOf(pair1.first, pair2.first, pair3.first)
        val structures = listOf(pair1.second, pair2.second, pair3.second)
        val settings = runBlocking { dao6B.getPayrollSettingsNow(companyId) }

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                StaffFoundationScreen(
                    hideAmounts = false,
                    decimals = 2,
                    initialTabIndex = 2, // Payroll segment directly
                    staffProps = StaffShellProps(
                        data = StaffScreenData(
                            activeCompany = sampleCompany(),
                            employees = employees,
                            salaryStructures = structures,
                            payrollSettings = settings,
                            payrollRuns = runsState,
                            payrollLines = linesState,
                            payslips = payslipsState,
                            bankAccounts = listOf(sampleBankAccount())
                        ),
                        callbacks = StaffScreenCallbacks(
                            onRunDraftPayroll = { yr, mo, onDone ->
                                val run = runBlocking {
                                    dao6B.createOrRefreshDraftPayrollRunInTransaction(companyId, yr, mo)
                                }
                                runsState = runBlocking { dao6B.getPayrollRunsNow(companyId) }
                                linesState = runBlocking { dao6B.getPayrollLinesForRunNow(run.id) }
                                onDone(run)
                            },
                            onApprovePayrollRun = { runId, onDone ->
                                val app = runBlocking { dao6B.approvePayrollRunInTransaction(runId) }
                                runsState = runBlocking { dao6B.getPayrollRunsNow(companyId) }
                                linesState = runBlocking { dao6B.getPayrollLinesForRunNow(runId) }
                                payslipsState = runBlocking { dao6B.getPayslipsForRunNow(runId) }
                                onDone(app)
                            }
                        )
                    )
                )
            }
        }

        composeTestRule.waitForIdle()
        // 1. Tap "Run Payroll"
        composeTestRule.onNodeWithTag("run_payroll_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // 2. Verify all 3 employees are listed in the draft run
        composeTestRule.onNodeWithTag("payroll_line_card_EMP-001").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payroll_line_card_EMP-002").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payroll_line_card_EMP-003").assertIsDisplayed()

        // 3. Approve payroll run -> Payslip buttons appear
        composeTestRule.onNodeWithTag("approve_payroll_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("payslip_btn_EMP-001").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        // 4. Verify ZoomablePdfPreviewScreen opens with Payslip title (no PIN/biometric prompt)
        composeTestRule.onNodeWithText("Payslip — Aarav Deshmukh", substring = true).assertIsDisplayed()
    }

    // -------------------------------------------------------------------------
    // TEST 7: Payslip PDF, Bulk ZIP & All 6 Payroll Reports (1 & 200 Employees)
    // -------------------------------------------------------------------------
    @Test
    fun payslipPdf_bulkZip_andAllSixPayrollReports_1And200Employees_zeroOverlapAndExports() = runBlocking {
        val company = sampleCompany()
        val dao6A = db.step6ADao()
        val dao6B = db.step6BDao()

        val e1 = makeEmployee("p_1", "EMP-001", "Ravi Kumar", department = "Sales", basicPaise = 25_000_00L)
        val e2 = makeEmployee("p_2", "EMP-002", "Sneha Joshi", department = "Accounts", basicPaise = 20_000_00L)
        val e3 = makeEmployee("p_3", "EMP-003", "Vikram Singh", department = "Warehouse", basicPaise = 15_000_00L)
        listOf(e1, e2, e3).forEach { (emp, st) ->
            dao6A.saveEmployeeWithSalaryAndDocsInTransaction(emp, st, emptyList(), "u1", "Owner")
            buildMonthAttendance(emp, 2026, 11).forEach { dao6A.upsertAttendance(it) }
        }
        val adv = dao6B.saveAdvanceLoanInTransaction(
            AdvanceLoanEntity(
                id = "adv_rpt",
                companyId = companyId,
                employeeId = e1.first.id,
                employeeCode = e1.first.employeeCode,
                employeeName = e1.first.fullName,
                department = e1.first.department,
                amountPaise = 6_000_00L,
                remainingPaise = 6_000_00L,
                advanceDateMs = baseMs,
                paymentMode = "BANK",
                bankAccountId = "bank_hdfc_1",
                recoveryPlan = Step6BConstants.PLAN_FIXED_EMI,
                emiAmountPaise = 2_000_00L
            )
        )
        val run = dao6B.createOrRefreshDraftPayrollRunInTransaction(companyId, 2026, 11)
        dao6B.approvePayrollRunInTransaction(run.id)
        dao6B.payWholePayrollRunInTransaction(run.id, "BANK", "bank_hdfc_1", baseMs, "NEFT-2026", "Nov salaries")

        val payslips = dao6B.getPayslipsForRunNow(run.id)
        val lines = dao6B.getPayrollLinesForRunNow(run.id)
        val payments = dao6B.getPayrollPaymentsForRunNow(run.id)
        val recoveries = dao6B.getAdvanceRecoveriesForLoanNow(adv.id)
        assertEquals(3, payslips.size)

        // A) Single Payslip PDF naming + zero overlap + valid PDF
        val raviSlip = payslips.first { it.employeeName == "Ravi Kumar" }
        val slipResult = Step6BReportPdfGenerators.generatePayslipPdfFromEntity(
            context = context,
            company = company,
            payslip = raviSlip,
            printSettings = PdfPrintSettings()
        )
        assertValidPdfFile(slipResult.file)
        assertEquals("Payslip_Nov-2026_Ravi-Kumar.pdf", slipResult.file.name)
        assertEquals("Payslip PDF must have zero text overlaps", 0, slipResult.audit.overlapCount)

        // B) Bulk Payslips ZIP export containing all 3 PDFs
        val zipFile = Step6BReportPdfGenerators.exportAllPayslipsZip(
            context = context,
            company = company,
            payslips = payslips,
            year = 2026,
            month1Based = 11
        )
        assertTrue(zipFile.exists() && zipFile.length() > 300L)
        val zipEntries = mutableListOf<String>()
        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                zipEntries.add(e.name)
                e = zis.nextEntry
            }
        }
        assertEquals(3, zipEntries.size)
        assertTrue(zipEntries.contains("Payslip_Nov-2026_Ravi-Kumar.pdf"))

        // C) Salary Register PDF with 1 employee AND 200 employees (auto-landscape, repeating headers, 0 overlaps)
        val printSettings = PdfPrintSettings()
        val spec1 = Step6BReportPdfGenerators.buildLiveSalaryRegisterSpec(listOf(lines.first()), "2026-11")
        val res1 = VanijyaReportPdfEngine.renderReportPdf(context, company, spec1, printSettings)
        assertValidPdfFile(res1.file)
        assertEquals(0, res1.audit.overlapCount)
        assertTrue("Salary Register must have >8 columns for auto-landscape", spec1.columns.size > 8)

        val lines200 = (1..200).map { i ->
            lines[i % lines.size].copy(
                id = "pl_200_$i",
                employeeId = "e200_$i",
                employeeCode = "EMP-${i.toString().padStart(3, '0')}",
                employeeName = "Staff Member $i"
            )
        }
        val spec200 = Step6BReportPdfGenerators.buildLiveSalaryRegisterSpec(lines200, "2026-11")
        val res200 = VanijyaReportPdfEngine.renderReportPdf(context, company, spec200, printSettings)
        assertValidPdfFile(res200.file)
        assertEquals("200-employee Salary Register must have 0 overlaps", 0, res200.audit.overlapCount)
        assertTrue("200-employee Salary Register must paginate across multiple pages", res200.pageCount >= 4)
        assertEquals("Table headers must repeat on every page", res200.pageCount, res200.audit.tableHeaderPages.size)

        // D) All 6 Payroll Reports: PDF (0 overlaps) + Excel (.xlsx) + CSV
        val allSpecs = listOf(
            Step6BReportPdfGenerators.buildLiveSalaryRegisterSpec(lines, "2026-11"),
            Step6BReportPdfGenerators.buildPayrollCostSummarySpec(listOf(run), lines, "FY 2026-27"),
            Step6BReportPdfGenerators.buildLiveAdvanceLedgerSpec(listOf(adv), recoveries, "FY 2026-27"),
            Step6BReportPdfGenerators.buildLivePfEsiPtSummarySpec(lines, "2026-11"),
            Step6BReportPdfGenerators.buildEmployeeAnnualSummarySpec(listOf(e1.first, e2.first, e3.first), lines, fyStartYear = 2026),
            Step6BReportPdfGenerators.buildSalaryPaymentsReportSpec(payments, "November 2026")
        )
        allSpecs.forEach { spec ->
            val pdfRes = VanijyaReportPdfEngine.renderReportPdf(context, company, spec, printSettings)
            assertValidPdfFile(pdfRes.file)
            assertEquals("Zero overlap required for ${spec.reportId}", 0, pdfRes.audit.overlapCount)

            val xlsx = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, company, spec)
            assertTrue("XLSX must exist for ${spec.reportId}", xlsx.exists() && xlsx.length() > 150L)

            val csv = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
            assertTrue("CSV must exist for ${spec.reportId}", csv.exists() && csv.length() > 40L)
        }
    }

    // -------------------------------------------------------------------------
    // TEST 8: Screenshot Visual Audit (Light, Dark, AMOLED at 1.3x Font Scale)
    // -------------------------------------------------------------------------
    @Test
    fun screenshotAudit_payroll_advances_settings_lineSheet_andPayslip_LightDarkAmoled_130FontScale() {
        val dao6A = db.step6ADao()
        val dao6B = db.step6BDao()
        val nowCal = Calendar.getInstance()
        val curYear = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH) + 1

        val p1 = makeEmployee("ss_1", "EMP-001", "Aarav Deshmukh", department = "Sales", role = "Store Manager", basicPaise = 30_000_00L)
        val p2 = makeEmployee("ss_2", "EMP-002", "Priya Nair", department = "Accounts", role = "Accountant", basicPaise = 24_000_00L)
        val p3 = makeEmployee("ss_3", "EMP-003", "Rohan Patil", department = "Warehouse", role = "Stock Keeper", basicPaise = 18_000_00L)

        lateinit var run: PayrollRunEntity
        lateinit var lines: List<PayrollLineEntity>
        lateinit var payslips: List<PayslipEntity>
        lateinit var advances: List<AdvanceLoanEntity>
        lateinit var settings: List<PayrollSettingEntity>
        lateinit var payslipPdfFile: File

        runBlocking {
            listOf(p1, p2, p3).forEach { (e, s) ->
                dao6A.saveEmployeeWithSalaryAndDocsInTransaction(e, s, emptyList(), "u1", "Owner")
                buildMonthAttendance(e, curYear, curMonth).forEach { dao6A.upsertAttendance(it) }
            }
            dao6B.saveAdvanceLoanInTransaction(
                AdvanceLoanEntity(
                    id = "adv_ss_1",
                    companyId = companyId,
                    employeeId = p1.first.id,
                    employeeCode = p1.first.employeeCode,
                    employeeName = p1.first.fullName,
                    department = p1.first.department,
                    amountPaise = 12_000_00L,
                    remainingPaise = 12_000_00L,
                    advanceDateMs = baseMs,
                    paymentMode = "BANK",
                    bankAccountId = "bank_hdfc_1",
                    recoveryPlan = Step6BConstants.PLAN_FIXED_EMI,
                    emiAmountPaise = 3_000_00L,
                    note = "Home shifting advance"
                )
            )
            val draft = dao6B.createOrRefreshDraftPayrollRunInTransaction(companyId, curYear, curMonth)
            run = dao6B.approvePayrollRunInTransaction(draft.id)!!
            lines = dao6B.getPayrollLinesForRunNow(run.id)
            // Pay first employee partially so summary & line chips show Paid / Partially paid / Unpaid states
            dao6B.recordSalaryPaymentInTransaction(
                lineId = lines.first().id,
                amountPaise = 15_000_00L,
                paymentMode = "BANK",
                bankAccountId = "bank_hdfc_1",
                paymentDateMs = baseMs,
                referenceNo = "UTR-8891",
                note = "First tranche"
            )
            run = dao6B.getPayrollRunByIdNow(run.id)!!
            lines = dao6B.getPayrollLinesForRunNow(run.id)
            payslips = dao6B.getPayslipsForRunNow(run.id)
            advances = dao6B.getAdvanceLoansNow(companyId)
            settings = dao6B.getPayrollSettingsNow(companyId)
            payslipPdfFile = Step6BReportPdfGenerators.generatePayslipPdfFromEntity(
                context = context,
                company = sampleCompany(),
                payslip = payslips.first()
            ).file
        }

        val staffData = StaffScreenData(
            activeCompany = sampleCompany(),
            employees = listOf(p1.first, p2.first, p3.first),
            salaryStructures = listOf(p1.second, p2.second, p3.second),
            payrollSettings = settings,
            payrollRuns = listOf(run),
            payrollLines = lines,
            payslips = payslips,
            advanceLoans = advances,
            bankAccounts = listOf(sampleBankAccount())
        )

        val outDir = File("build/outputs/step6b_screenshots").apply { mkdirs() }
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var activeScreen by mutableStateOf("payroll_tab")
        var rootViewRef: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    Surface(color = MaterialTheme.colorScheme.background) {
                        when (activeScreen) {
                            "payroll_tab" -> StaffFoundationScreen(
                                hideAmounts = false,
                                decimals = 2,
                                initialTabIndex = 2,
                                staffProps = StaffShellProps(data = staffData)
                            )
                            "advances_tab" -> StaffFoundationScreen(
                                hideAmounts = false,
                                decimals = 2,
                                initialTabIndex = 3,
                                staffProps = StaffShellProps(data = staffData)
                            )
                            "payroll_settings" -> PayrollSettingsEditorSubScreen(
                                companyId = companyId,
                                payrollSettings = settings,
                                showBackButton = true,
                                onBack = {},
                                onSavePayrollSetting = { s, cb -> cb(s) }
                            )
                            "advance_form" -> AdvanceFormSubScreen(
                                companyId = companyId,
                                employees = listOf(p1.first, p2.first, p3.first),
                                bankAccounts = listOf(sampleBankAccount()),
                                onBack = {},
                                onSave = {}
                            )
                            else -> ZoomablePdfPreviewScreen(
                                pdfFile = payslipPdfFile,
                                title = "Payslip — ${payslips.first().employeeName}",
                                subtitle = payslips.first().payslipNumber,
                                onDismiss = {},
                                onShare = {},
                                onPrint = {}
                            )
                        }
                    }
                }
            }
        }

        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            activeTheme = mode

            activeScreen = "payroll_tab"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("payroll_tab_list").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "payroll_tab_${mode.name.lowercase()}_130.png"))

            activeScreen = "advances_tab"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("advances_tab_list").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "advances_tab_${mode.name.lowercase()}_130.png"))

            activeScreen = "payroll_settings"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("settings_sub_payroll_settings").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "payroll_settings_${mode.name.lowercase()}_130.png"))
        }

        // Advance form in Dark + Payslip preview in Light & Dark at 1.3x font scale
        activeTheme = ThemeMode.DARK
        activeScreen = "advance_form"
        composeTestRule.waitForIdle()
        captureAndAssertScreenshot(rootViewRef, File(outDir, "advance_form_dark_130.png"))

        activeTheme = ThemeMode.LIGHT
        activeScreen = "payslip_preview"
        composeTestRule.waitForIdle()
        captureAndAssertScreenshot(rootViewRef, File(outDir, "payslip_preview_light_130.png"))

        activeTheme = ThemeMode.DARK
        activeScreen = "payslip_preview"
        composeTestRule.waitForIdle()
        captureAndAssertScreenshot(rootViewRef, File(outDir, "payslip_preview_dark_130.png"))

        activeTheme = ThemeMode.AMOLED
        activeScreen = "payslip_preview"
        composeTestRule.waitForIdle()
        captureAndAssertScreenshot(rootViewRef, File(outDir, "payslip_preview_amoled_130.png"))
    }

    private fun assertValidPdfFile(file: File) {
        assertTrue("PDF file must exist: ${file.name}", file.exists())
        assertTrue("PDF file must be non-empty", file.length() > 150L)
        val hdr = ByteArray(5)
        FileInputStream(file).use { it.read(hdr) }
        assertEquals("%PDF-", String(hdr, StandardCharsets.US_ASCII))
    }

    private fun captureAndAssertScreenshot(view: View?, outFile: File) {
        assertNotNull("Root view must be attached for screenshot capture", view)
        val target = view!!.rootView
        val w = target.width.coerceAtLeast(411)
        val h = target.height.coerceAtLeast(891)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        target.draw(Canvas(bmp))
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
        assertTrue("Screenshot PNG must be non-empty: ${outFile.name}", outFile.exists() && outFile.length() > 500L)
        bmp.recycle()
    }
}
