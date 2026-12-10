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
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AttendanceEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.database.SalaryStructureEntity
import com.example.core.database.ThemeMode
import com.example.core.database.VanijyaDatabase
import com.example.core.model.AttendanceCalculator
import com.example.core.model.SalaryComponentLine
import com.example.core.model.SalaryComponentMode
import com.example.core.model.SalaryStructureCalculator
import com.example.core.model.StaffValidators
import com.example.core.model.Step6AConstants
import com.example.core.pdf.GstAndPayrollReportPdfGenerators
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.Step6AReportPdfGenerators
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.feature.staff.AllStaffMonthGridScreen
import com.example.feature.staff.EmployeeDetailScreen
import com.example.feature.staff.EmployeeFormScreen
import com.example.feature.staff.HolidaysSubScreen
import com.example.feature.staff.LeaveManagementSubScreen
import com.example.feature.staff.StaffFoundationScreen
import com.example.feature.staff.StaffScreenCallbacks
import com.example.feature.staff.StaffScreenData
import com.example.feature.staff.StaffShellProps
import com.example.ui.theme.VanijyaTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step6AStaffAttendanceRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_6a"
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

    private fun defaultLeaveTypeEntities(): List<LeaveTypeEntity> =
        Step6AConstants.defaultLeaveTypes.map { spec ->
            LeaveTypeEntity(
                id = "${companyId}_leave_${spec.key}",
                companyId = companyId,
                name = spec.name,
                code = spec.code,
                yearlyQuotaDaysX10 = spec.quotaDaysX10,
                isPaid = spec.isPaid,
                isSystemDefault = true,
                sortOrder = spec.sortOrder
            )
        }

    private fun makeEmployee(
        id: String,
        code: String,
        name: String,
        department: String = "Sales",
        role: String = "Executive",
        status: String = Step6AConstants.STATUS_ACTIVE,
        weeklyOffCsv: String = "SUN",
        basicPaise: Long = 20_000_00L
    ): Pair<EmployeeEntity, SalaryStructureEntity> {
        val allows = listOf(SalaryComponentLine("HRA", SalaryComponentMode.FIXED, amountPaise = 4_000_00L))
        val deducts = listOf(SalaryComponentLine("PF", SalaryComponentMode.PERCENT, percentBps = 1200))
        val computed = SalaryStructureCalculator.computeBreakdown(
            salaryType = Step6AConstants.SALARY_MONTHLY,
            basicPayPaise = basicPaise,
            allowances = allows,
            deductions = deducts
        )
        val emp = EmployeeEntity(
            id = id,
            companyId = companyId,
            employeeCode = code,
            fullName = name,
            phone = "9876543210",
            department = department,
            role = role,
            joiningDateMs = baseMs - 60L * 86_400_000L,
            shiftTiming = "09:30 AM - 06:30 PM",
            weeklyOffDaysCsv = weeklyOffCsv,
            status = status,
            salaryType = Step6AConstants.SALARY_MONTHLY,
            basicPayPaise = basicPaise,
            monthlyGrossPaise = computed.grossPayPaise,
            monthlyNetPaise = computed.netPayPaise,
            bankIfsc = "HDFC0000123",
            panNumber = "ABCDE1234F",
            aadhaarNumber = "123456789012",
            createdAt = baseMs,
            updatedAt = baseMs
        )
        val struct = SalaryStructureEntity(
            id = "sal_${id}_v1",
            companyId = companyId,
            employeeId = id,
            effectiveFromMs = baseMs - 30L * 86_400_000L,
            salaryType = Step6AConstants.SALARY_MONTHLY,
            basicPayPaise = basicPaise,
            allowancesJson = SalaryStructureCalculator.serializeLines(allows),
            deductionsJson = SalaryStructureCalculator.serializeLines(deducts),
            grossPayPaise = computed.grossPayPaise,
            totalDeductionsPaise = computed.totalDeductionsPaise,
            netPayPaise = computed.netPayPaise,
            notes = "Initial structure",
            createdAt = baseMs,
            updatedAt = baseMs
        )
        return emp to struct
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.coreDao().upsertCompany(sampleCompany())
            db.step6ADao().seedDefaultLeaveTypesIfEmpty(companyId)
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // TEST 1: Mark all present creates one record per active employee,
    //         skips inactive employees, and individual exceptions override it.
    // -------------------------------------------------------------------------
    @Test
    fun markAllPresent_createsOneRecordPerActiveEmployee_andExceptionsOverrideIt() = runBlocking {
        val dao = db.step6ADao()
        val (e1, s1) = makeEmployee("emp_1", "EMP-001", "Aarav Deshmukh")
        val (e2, s2) = makeEmployee("emp_2", "EMP-002", "Priya Nair")
        val (e3, s3) = makeEmployee("emp_3", "EMP-003", "Vikram Joshi", status = Step6AConstants.STATUS_INACTIVE)

        dao.saveEmployeeWithSalaryAndDocsInTransaction(e1, s1, emptyList(), "u1", "Owner")
        dao.saveEmployeeWithSalaryAndDocsInTransaction(e2, s2, emptyList(), "u1", "Owner")
        dao.saveEmployeeWithSalaryAndDocsInTransaction(e3, s3, emptyList(), "u1", "Owner")

        // 2026-04-06 is a Monday (not a Sunday weekly-off)
        val mondayKey = 20260406
        val markedCount = dao.markAllPresentInTransaction(
            companyId = companyId,
            dateKey = mondayKey,
            overwriteExisting = false,
            userId = "u1",
            userName = "Owner"
        )
        assertEquals("Only 2 active employees should be marked Present", 2, markedCount)

        val recordsAfterBulk = dao.getAttendanceForDateNow(companyId, mondayKey)
        assertEquals(2, recordsAfterBulk.size)
        assertTrue(recordsAfterBulk.all { it.status == Step6AConstants.ATT_PRESENT })
        assertFalse("Inactive employee must not be marked", recordsAfterBulk.any { it.employeeId == "emp_3" })

        // Now mark Priya as ABSENT (exception override)
        dao.markAttendanceInTransaction(
            companyId = companyId,
            employeeId = "emp_2",
            dateKey = mondayKey,
            status = Step6AConstants.ATT_ABSENT,
            note = "Called in sick"
        )

        val afterException = dao.getAttendanceForDateNow(companyId, mondayKey).associateBy { it.employeeId }
        assertEquals(Step6AConstants.ATT_PRESENT, afterException["emp_1"]?.status)
        assertEquals(Step6AConstants.ATT_ABSENT, afterException["emp_2"]?.status)

        // Running Mark all present again with overwriteExisting = false must preserve the Absent exception
        val secondBulk = dao.markAllPresentInTransaction(
            companyId = companyId,
            dateKey = mondayKey,
            overwriteExisting = false
        )
        assertEquals("Existing attendance should not be overwritten", 0, secondBulk)
        assertEquals(
            Step6AConstants.ATT_ABSENT,
            dao.getAttendanceForEmployeeOnDate(companyId, "emp_2", mondayKey)?.status
        )
    }

    // -------------------------------------------------------------------------
    // TEST 2: Holiday and weekly-off prefill attendance automatically;
    //         explicit attendance override wins.
    // -------------------------------------------------------------------------
    @Test
    fun holidayAndWeeklyOff_prefillAttendance_andExplicitOverrideWins() = runBlocking {
        val dao = db.step6ADao()
        val (emp, struct) = makeEmployee("emp_hw", "EMP-010", "Sneha Kulkarni", weeklyOffCsv = "SUN")
        dao.saveEmployeeWithSalaryAndDocsInTransaction(emp, struct, emptyList(), "u1", "Owner")

        // Add Republic Day holiday (2026-01-26 is Monday)
        val holiday = HolidayEntity(
            id = "hol_rep_2026",
            companyId = companyId,
            name = "Republic Day",
            dateKey = 20260126,
            holidayDateMs = Step6AConstants.dateKeyToEpochMs(20260126),
            yearNumber = 2026,
            holidayType = "PUBLIC"
        )
        dao.saveHolidayInTransaction(holiday)
        val holidayMap = dao.getHolidaysNow(companyId).associateBy { it.dateKey }
        val emptyAttMap = emptyMap<Pair<String, Int>, AttendanceEntity>()

        // 1) Holiday date prefills as HOLIDAY
        val resHoliday = AttendanceCalculator.resolveDayAttendance(emp, 20260126, emptyAttMap, holidayMap)
        assertEquals(Step6AConstants.ATT_HOLIDAY, resHoliday.effectiveStatus)
        assertTrue(resHoliday.isAutoPrefilled)
        assertEquals("Republic Day", resHoliday.holidayName)

        // 2) Sunday (2026-04-05 is Sunday) prefills as WEEKLY_OFF
        val resSunday = AttendanceCalculator.resolveDayAttendance(emp, 20260405, emptyAttMap, holidayMap)
        assertEquals(Step6AConstants.ATT_WEEKLY_OFF, resSunday.effectiveStatus)
        assertTrue(resSunday.isAutoPrefilled)

        // 3) Regular Monday (2026-04-06) with no record resolves as UNMARKED
        val resMonday = AttendanceCalculator.resolveDayAttendance(emp, 20260406, emptyAttMap, holidayMap)
        assertEquals(Step6AConstants.ATT_UNMARKED, resMonday.effectiveStatus)

        // 4) Explicit override on a Holiday (staff came in for holiday duty) wins!
        dao.markAttendanceInTransaction(
            companyId = companyId,
            employeeId = emp.id,
            dateKey = 20260126,
            status = Step6AConstants.ATT_PRESENT,
            overtimeMinutes = 120,
            note = "Festival stock audit"
        )
        val explicitMap = dao.getAttendanceForDateNow(companyId, 20260126).associateBy { it.employeeId to it.dateKey }
        val resOverride = AttendanceCalculator.resolveDayAttendance(emp, 20260126, explicitMap, holidayMap)
        assertEquals(Step6AConstants.ATT_PRESENT, resOverride.effectiveStatus)
        assertFalse(resOverride.isAutoPrefilled)
        assertEquals(120, resOverride.explicitRecord?.overtimeMinutes)
    }

    // -------------------------------------------------------------------------
    // TEST 3: Monthly attendance totals exactly match daily records.
    // -------------------------------------------------------------------------
    @Test
    fun monthlyAttendanceTotals_matchDailyRecords() = runBlocking {
        val dao = db.step6ADao()
        val (emp, struct) = makeEmployee("emp_mon", "EMP-020", "Rohan Patil", weeklyOffCsv = "SUN")
        dao.saveEmployeeWithSalaryAndDocsInTransaction(emp, struct, emptyList(), "u1", "Owner")

        val leaveTypes = dao.getLeaveTypesNow(companyId)
        val casualId = leaveTypes.first { it.code == "CL" }.id

        // Add 1 Holiday in April 2026: Ambedkar Jayanti on 2026-04-14 (Tuesday)
        dao.saveHolidayInTransaction(
            HolidayEntity(
                id = "hol_apr_14",
                companyId = companyId,
                name = "Ambedkar Jayanti",
                dateKey = 20260414,
                holidayDateMs = Step6AConstants.dateKeyToEpochMs(20260414),
                yearNumber = 2026
            )
        )

        // Mark specific working days in April 2026 (April 2026 has 30 days; Sundays = 5, 12, 19, 26 => 4 Sundays)
        // Mark 3 Present, 1 Late (with 45m OT), 2 Half Day, 1 Absent, 1 Paid Leave, 1 Unpaid Leave
        val presentKeys = listOf(20260401, 20260402, 20260403)
        presentKeys.forEach { dk ->
            dao.markAttendanceInTransaction(companyId, emp.id, dk, Step6AConstants.ATT_PRESENT, overtimeMinutes = 30)
        }
        dao.markAttendanceInTransaction(companyId, emp.id, 20260404, Step6AConstants.ATT_LATE, overtimeMinutes = 45)
        dao.markAttendanceInTransaction(companyId, emp.id, 20260406, Step6AConstants.ATT_HALF_DAY)
        dao.markAttendanceInTransaction(companyId, emp.id, 20260407, Step6AConstants.ATT_HALF_DAY)
        dao.markAttendanceInTransaction(companyId, emp.id, 20260408, Step6AConstants.ATT_ABSENT)
        dao.markAttendanceInTransaction(companyId, emp.id, 20260409, Step6AConstants.ATT_PAID_LEAVE, leaveTypeId = casualId)
        dao.markAttendanceInTransaction(companyId, emp.id, 20260410, Step6AConstants.ATT_UNPAID_LEAVE)

        val allRecords = dao.getAttendanceForMonthNow(companyId, "2026-04")
        val holidays = dao.getHolidaysNow(companyId)
        val totals = AttendanceCalculator.computeEmployeeMonthlyTotals(emp, 2026, 4, allRecords, holidays)

        assertEquals(3, totals.presentDays)
        assertEquals(1, totals.lateDays)
        assertEquals(2, totals.halfDays)
        assertEquals(1, totals.absentDays)
        assertEquals(1, totals.paidLeaveDays)
        assertEquals(1, totals.unpaidLeaveDays)
        assertEquals(1, totals.holidayDays)
        assertEquals(4, totals.weeklyOffDays)
        assertEquals(135, totals.overtimeMinutes) // 3*30 + 45

        val sumAllBuckets = totals.presentDays + totals.lateDays + totals.halfDays + totals.absentDays +
            totals.paidLeaveDays + totals.unpaidLeaveDays + totals.holidayDays + totals.weeklyOffDays + totals.unmarkedDays
        assertEquals("All buckets must sum exactly to 30 days in April", 30, sumAllBuckets)
        // Effective present days x10: (3 Present + 1 Late) * 10 + 2 HalfDay * 5 = 40 + 10 = 50
        assertEquals(50, totals.effectivePresentDaysX10)
    }

    // -------------------------------------------------------------------------
    // TEST 4: Paid leave decreases leave balance atomically; Undo restores it!
    // -------------------------------------------------------------------------
    @Test
    fun paidLeave_decreasesLeaveBalance_andUndoRestoresIt() = runBlocking {
        val dao = db.step6ADao()
        val (emp, struct) = makeEmployee("emp_lv", "EMP-030", "Meera Joshi")
        dao.saveEmployeeWithSalaryAndDocsInTransaction(emp, struct, emptyList(), "u1", "Owner")

        val leaveTypes = dao.getLeaveTypesNow(companyId)
        assertEquals("Default Casual, Sick, Earned leave types must exist", 3, leaveTypes.size)
        val casual = leaveTypes.first { it.code == "CL" } // Default 12 days => 120 x10

        val year = 2026
        val dateKey = 20260415
        val undo1 = dao.markAttendanceInTransaction(
            companyId = companyId,
            employeeId = emp.id,
            dateKey = dateKey,
            status = Step6AConstants.ATT_PAID_LEAVE,
            leaveTypeId = casual.id,
            note = "Family function"
        )
        val balAfterPaidLeave = dao.getLeaveBalanceNow(companyId, emp.id, casual.id, year)
        assertNotNull(balAfterPaidLeave)
        assertEquals("Used days must increase by 1.0 day (10 tenths)", 10, balAfterPaidLeave!!.usedDaysX10)
        assertEquals(
            "Available balance must decrease by 1.0 day",
            casual.yearlyQuotaDaysX10 - 10,
            AttendanceCalculator.availableLeaveDaysX10(casual, balAfterPaidLeave)
        )

        // Now Undo the attendance mutation -> restores attendance AND restores leave balance!
        dao.undoAttendanceMutationInTransaction(companyId, undo1)
        val balAfterUndo = dao.getLeaveBalanceNow(companyId, emp.id, casual.id, year)
        assertNotNull(balAfterUndo)
        assertEquals("Undo must restore usedDaysX10 back to 0", 0, balAfterUndo!!.usedDaysX10)
        assertEquals(null, dao.getAttendanceForEmployeeOnDate(companyId, emp.id, dateKey))

        // Mark Paid Leave again, then change it to PRESENT -> balance must also be refunded!
        dao.markAttendanceInTransaction(companyId, emp.id, dateKey, Step6AConstants.ATT_PAID_LEAVE, leaveTypeId = casual.id)
        assertEquals(10, dao.getLeaveBalanceNow(companyId, emp.id, casual.id, year)!!.usedDaysX10)

        dao.markAttendanceInTransaction(companyId, emp.id, dateKey, Step6AConstants.ATT_PRESENT)
        assertEquals(
            "Switching from PAID_LEAVE to PRESENT must refund used leave balance",
            0,
            dao.getLeaveBalanceNow(companyId, emp.id, casual.id, year)!!.usedDaysX10
        )
    }

    // -------------------------------------------------------------------------
    // TEST 5: Salary structure keeps versioned history when pay is edited.
    // -------------------------------------------------------------------------
    @Test
    fun salaryStructure_keepsVersionedHistoryOnPayEdit() = runBlocking {
        val dao = db.step6ADao()
        val (empV1, structV1) = makeEmployee("emp_sal", "EMP-040", "Karan Verma", basicPaise = 20_000_00L)
        dao.saveEmployeeWithSalaryAndDocsInTransaction(empV1, structV1, emptyList(), "u1", "Owner")

        val historyV1 = dao.getSalaryStructuresForEmployeeNow(empV1.id)
        assertEquals(1, historyV1.size)
        assertEquals(20_000_00L, historyV1.first().basicPayPaise)

        // Edit employee with a salary increment (₹25,000 basic + ₹5,000 HRA) effective later
        val newAllows = listOf(SalaryComponentLine("HRA", SalaryComponentMode.FIXED, amountPaise = 5_000_00L))
        val newDeducts = listOf(SalaryComponentLine("PF", SalaryComponentMode.PERCENT, percentBps = 1200))
        val computedV2 = SalaryStructureCalculator.computeBreakdown(
            salaryType = Step6AConstants.SALARY_MONTHLY,
            basicPayPaise = 25_000_00L,
            allowances = newAllows,
            deductions = newDeducts
        )
        val structV2 = SalaryStructureEntity(
            id = "sal_emp_sal_v2",
            companyId = companyId,
            employeeId = empV1.id,
            effectiveFromMs = baseMs + 10L * 86_400_000L,
            salaryType = Step6AConstants.SALARY_MONTHLY,
            basicPayPaise = 25_000_00L,
            allowancesJson = SalaryStructureCalculator.serializeLines(newAllows),
            deductionsJson = SalaryStructureCalculator.serializeLines(newDeducts),
            grossPayPaise = computedV2.grossPayPaise,
            totalDeductionsPaise = computedV2.totalDeductionsPaise,
            netPayPaise = computedV2.netPayPaise,
            notes = "Annual increment"
        )
        dao.saveEmployeeWithSalaryAndDocsInTransaction(empV1.copy(role = "Senior Executive"), structV2, emptyList(), "u1", "Owner")

        val historyV2 = dao.getSalaryStructuresForEmployeeNow(empV1.id)
        assertEquals("Editing pay must preserve previous version and append new revision", 2, historyV2.size)
        assertEquals(25_000_00L, historyV2[0].basicPayPaise) // Most recent first
        assertEquals(20_000_00L, historyV2[1].basicPayPaise) // Old version preserved

        // Check activeStructureForDate resolves old salary before increment and new salary after
        val pastActive = SalaryStructureCalculator.activeStructureForDate(historyV2, empV1.id, baseMs)
        val futureActive = SalaryStructureCalculator.activeStructureForDate(historyV2, empV1.id, baseMs + 15L * 86_400_000L)
        assertEquals(20_000_00L, pastActive?.basicPayPaise)
        assertEquals(25_000_00L, futureActive?.basicPayPaise)

        // Also assert validators & Aadhaar masking
        assertTrue(StaffValidators.isValidPhone("9876543210"))
        assertFalse(StaffValidators.isValidPhone("12345"))
        assertTrue(StaffValidators.isValidIfsc("HDFC0000123"))
        assertFalse(StaffValidators.isValidIfsc("BADIFSC"))
        assertTrue(StaffValidators.isValidPan("ABCDE1234F"))
        assertFalse(StaffValidators.isValidPan("12345ABCDE"))
        assertEquals("XXXX-XXXX-9012", StaffValidators.maskAadhaar("123456789012"))
    }

    // -------------------------------------------------------------------------
    // TEST 6: Compose UI test — adds an employee via EmployeeFormScreen and
    //         marks them Present on Today attendance tab.
    // -------------------------------------------------------------------------
    @Test
    fun composeUi_addsEmployeeAndMarksPresent() {
        var employeesState by mutableStateOf(emptyList<EmployeeEntity>())
        var structuresState by mutableStateOf(emptyList<SalaryStructureEntity>())
        var attendanceState by mutableStateOf(emptyList<AttendanceEntity>())
        val defaultLeaveTypes = defaultLeaveTypeEntities()

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                StaffFoundationScreen(
                    hideAmounts = false,
                    decimals = 2,
                    initialTabIndex = 1, // Open on Employees tab
                    staffProps = StaffShellProps(
                        data = StaffScreenData(
                            activeCompany = sampleCompany(),
                            employees = employeesState,
                            salaryStructures = structuresState,
                            attendanceRecords = attendanceState,
                            leaveTypes = defaultLeaveTypes
                        ),
                        callbacks = StaffScreenCallbacks(
                            onSaveEmployee = { emp, sal, _, onSaved ->
                                runBlocking {
                                    val saved = db.step6ADao().saveEmployeeWithSalaryAndDocsInTransaction(
                                        emp, sal, emptyList(), "u1", "Owner"
                                    )
                                    employeesState = db.step6ADao().getEmployeesNow(companyId)
                                    structuresState = db.step6ADao().getSalaryStructuresForEmployeeNow(saved.id)
                                    onSaved(saved)
                                }
                            },
                            onMarkAllPresent = { dk, overwrite, onDone ->
                                runBlocking {
                                    val cnt = db.step6ADao().markAllPresentInTransaction(companyId, dk, overwrite)
                                    attendanceState = db.step6ADao().getAttendanceForDateNow(companyId, dk)
                                    onDone(cnt)
                                }
                            }
                        )
                    )
                )
            }
        }

        // 1. Tap floating "Add Employee" button
        composeTestRule.onNodeWithTag("staff_add_employee_fab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("employee_form_screen").assertIsDisplayed()

        // 2. Fill required Name, Phone, Role, Basic Pay (scrolling LazyColumn to Salary section)
        composeTestRule.onNodeWithTag("employee_name_input").performTextInput("Deepak Sharma")
        composeTestRule.onNodeWithTag("employee_phone_input").performTextInput("9822011223")
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("employee_role_input"))
        composeTestRule.onNodeWithTag("employee_role_input").performTextInput("Store Manager")
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("employee_basic_pay_input"))
        composeTestRule.onNodeWithTag("employee_basic_pay_input").performTextClearance()
        composeTestRule.onNodeWithTag("employee_basic_pay_input").performTextInput("28000")

        // 3. Tap Save Employee on pinned BottomActionBar
        composeTestRule.onNodeWithTag("employee_form_save_btn").performClick()
        composeTestRule.waitForIdle()

        // 4. Verify employee was persisted to Room and appears in Employees list
        assertEquals(1, employeesState.size)
        assertEquals("Deepak Sharma", employeesState.first().fullName)
        composeTestRule.onNodeWithText("Deepak Sharma").assertIsDisplayed()

        // 5. Switch to Today segment and tap "Mark all present"
        composeTestRule.onNodeWithText("Today").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mark_all_present_btn").performClick()
        composeTestRule.waitForIdle()

        // 6. Verify attendance record created in Room with status PRESENT
        assertEquals(1, attendanceState.size)
        assertEquals(Step6AConstants.ATT_PRESENT, attendanceState.first().status)
    }

    // -------------------------------------------------------------------------
    // TEST 7: Step 6A PDFs (Daily Attendance, Monthly Attendance Sheet,
    //         Employee Attendance Summary, Leave Balance, Employee List)
    //         at 1, 40, and 300 rows: valid PDFs, repeating headers, 0 overlaps.
    // -------------------------------------------------------------------------
    @Test
    fun step6APdfs_1_40_300Rows_repeatHeadersAndZeroOverlaps() {
        val company = sampleCompany()
        val settings = PdfPrintSettings()
        val leaveTypes = defaultLeaveTypeEntities()
        val casual = leaveTypes.first { it.code == "CL" }
        val dateKey = 20260406 // Monday
        val dateMs = Step6AConstants.dateKeyToEpochMs(dateKey)

        listOf(1, 40, 300).forEach { count ->
            val employees = (1..count).map { idx ->
                makeEmployee(
                    id = "pdf_emp_$idx",
                    code = "EMP-${idx.toString().padStart(3, '0')}",
                    name = "Employee $idx",
                    department = if (idx % 2 == 0) "Sales" else "Operations",
                    role = "Associate",
                    basicPaise = 18_000_00L + (idx * 100_00L)
                ).first
            }
            val attendance = employees.map { emp ->
                AttendanceEntity(
                    id = "att_${emp.id}_$dateKey",
                    companyId = companyId,
                    employeeId = emp.id,
                    attendanceDateMs = dateMs,
                    dateKey = dateKey,
                    monthKey = "2026-04",
                    status = Step6AConstants.ATT_PRESENT,
                    checkInTime = "09:30 AM",
                    checkOutTime = "06:30 PM",
                    overtimeMinutes = if (emp.id.endsWith("0")) 60 else 0
                )
            }
            val balances = employees.map { emp ->
                LeaveBalanceEntity(
                    id = "bal_${emp.id}",
                    companyId = companyId,
                    employeeId = emp.id,
                    leaveTypeId = casual.id,
                    yearNumber = 2026,
                    allocatedDaysX10 = 120,
                    usedDaysX10 = 20,
                    carryForwardDaysX10 = 0
                )
            }

            // 1) Daily Attendance
            val dailySpec = Step6AReportPdfGenerators.buildDailyAttendanceSpec(
                employees = employees,
                attendanceRecords = attendance,
                holidays = emptyList(),
                dateKey = dateKey
            )
            val dailyPdf = VanijyaReportPdfEngine.renderReportPdf(context, company, dailySpec, settings)
            assertValidPdfFile(dailyPdf.file)
            assertEquals("Daily Attendance ($count) zero overlaps", 0, dailyPdf.audit.overlapCount)
            if (count >= 40) {
                assertTrue("Daily Attendance ($count) must paginate", dailyPdf.pageCount >= 2)
                assertEquals(dailyPdf.pageCount, dailyPdf.audit.tableHeaderPages.size)
            }

            // 2) Monthly Attendance Sheet (Landscape 1..31 Calendar Grid)
            val calRows = Step6AReportPdfGenerators.toCalendarGridRows(
                employees = employees,
                attendanceRecords = attendance,
                holidays = emptyList(),
                year = 2026,
                month1Based = 4
            )
            val monthlyCalPdf = GstAndPayrollReportPdfGenerators.generateAttendanceCalendarPdf(
                context = context,
                company = company,
                employees = calRows,
                daysInMonth = 30,
                monthLabel = "April 2026",
                printSettings = settings
            )
            assertValidPdfFile(monthlyCalPdf.file)
            assertEquals("Monthly Attendance Calendar ($count) zero overlaps", 0, monthlyCalPdf.audit.overlapCount)
            if (count >= 40) {
                assertTrue("Monthly Attendance Calendar ($count) must paginate", monthlyCalPdf.pageCount >= 2)
                assertEquals(
                    "Monthly Attendance Calendar must repeat grid header on every page",
                    monthlyCalPdf.pageCount,
                    monthlyCalPdf.audit.renderedTextChunks.count { it == "Employee" }
                )
            }

            // 3) Employee Attendance Summary
            val summarySpec = Step6AReportPdfGenerators.buildEmployeeAttendanceSummarySpec(
                employees = employees,
                attendanceRecords = attendance,
                holidays = emptyList(),
                year = 2026,
                month1Based = 4
            )
            val summaryPdf = VanijyaReportPdfEngine.renderReportPdf(context, company, summarySpec, settings)
            assertValidPdfFile(summaryPdf.file)
            assertEquals("Attendance Summary ($count) zero overlaps", 0, summaryPdf.audit.overlapCount)

            // 4) Leave Balance
            val leaveSpec = Step6AReportPdfGenerators.buildLeaveBalanceSpec(
                employees = employees,
                leaveTypes = leaveTypes,
                leaveBalances = balances,
                year = 2026
            )
            val leavePdf = VanijyaReportPdfEngine.renderReportPdf(context, company, leaveSpec, settings)
            assertValidPdfFile(leavePdf.file)
            assertEquals("Leave Balance ($count) zero overlaps", 0, leavePdf.audit.overlapCount)

            // 5) Employee List
            val listSpec = Step6AReportPdfGenerators.buildEmployeeListSpec(employees = employees)
            val listPdf = VanijyaReportPdfEngine.renderReportPdf(context, company, listSpec, settings)
            assertValidPdfFile(listPdf.file)
            assertEquals("Employee List ($count) zero overlaps", 0, listPdf.audit.overlapCount)
            if (count >= 40) {
                assertTrue("Employee List ($count) must paginate", listPdf.pageCount >= 2)
                assertEquals(listPdf.pageCount, listPdf.audit.tableHeaderPages.size)
            }
        }
    }

    // -------------------------------------------------------------------------
    // TEST 8: Screenshot tests in Light, Dark, and AMOLED at 1.3x font scale
    //         for Staff Tab, Employee Form, and All-Staff Month View.
    // -------------------------------------------------------------------------
    @Test
    fun screenshotAudit_staffTab_employeeForm_and_monthView_LightDarkAmoled_130FontScale() {
        val (e1, s1) = makeEmployee("ss_1", "EMP-001", "Aarav Deshmukh", department = "Sales", role = "Store Manager", basicPaise = 30_000_00L)
        val (e2, s2) = makeEmployee("ss_2", "EMP-002", "Priya Nair", department = "Accounts", role = "Accountant", basicPaise = 25_000_00L)
        val (e3, s3) = makeEmployee("ss_3", "EMP-003", "Rohan Patil", department = "Warehouse", role = "Stock Keeper", basicPaise = 18_000_00L)
        val employees = listOf(e1, e2, e3)
        val structures = listOf(s1, s2, s3)
        val leaveTypes = defaultLeaveTypeEntities()
        val nowMs = System.currentTimeMillis()
        val todayKey = Step6AConstants.toDateKey(nowMs)
        val monthKey = Step6AConstants.monthKeyFromDateKey(todayKey)
        val attendance = listOf(
            AttendanceEntity("att_ss_1", companyId, e1.id, nowMs, todayKey, monthKey, Step6AConstants.ATT_PRESENT, checkInTime = "09:20 AM"),
            AttendanceEntity("att_ss_2", companyId, e2.id, nowMs, todayKey, monthKey, Step6AConstants.ATT_HALF_DAY, checkInTime = "09:30 AM"),
            AttendanceEntity("att_ss_3", companyId, e3.id, nowMs, todayKey, monthKey, Step6AConstants.ATT_ABSENT)
        )
        val staffData = StaffScreenData(
            activeCompany = sampleCompany(),
            employees = employees,
            salaryStructures = structures,
            attendanceRecords = attendance,
            leaveTypes = leaveTypes
        )

        val outDir = File("build/outputs/step6a_screenshots").apply { mkdirs() }
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var activeScreen by mutableStateOf("staff_tab")
        var rootViewRef: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    when (activeScreen) {
                        "staff_tab" -> StaffFoundationScreen(
                            hideAmounts = false,
                            decimals = 2,
                            staffProps = StaffShellProps(data = staffData)
                        )
                        "employee_form" -> EmployeeFormScreen(
                            companyId = companyId,
                            existingEmployee = e1,
                            existingSalaryStructure = s1,
                            existingDocuments = emptyList(),
                            allEmployees = employees,
                            hideAmounts = false,
                            decimals = 2,
                            onSave = { _, _, _ -> },
                            onBack = {}
                        )
                        else -> AllStaffMonthGridScreen(
                            employees = employees,
                            attendanceRecords = attendance,
                            holidays = emptyList(),
                            leaveTypes = leaveTypes,
                            leaveBalances = emptyList(),
                            onBack = {},
                            onMarkAttendance = { _, _, _, _, _, _, _, _ -> }
                        )
                    }
                }
            }
        }

        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            activeTheme = mode

            activeScreen = "staff_tab"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("staff_foundation_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "staff_tab_${mode.name.lowercase()}_130.png"))

            activeScreen = "employee_form"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("employee_form_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "employee_form_${mode.name.lowercase()}_130.png"))

            activeScreen = "month_view"
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("all_staff_month_grid_screen").assertIsDisplayed()
            captureAndAssertScreenshot(rootViewRef, File(outDir, "month_view_${mode.name.lowercase()}_130.png"))
        }
    }

    // -------------------------------------------------------------------------
    // TEST 9: All Step 6A GlassSubScreens render cleanly without nested scroll crash
    // -------------------------------------------------------------------------
    @Test
    fun subScreens_renderWithoutNestedScrollCrash() {
        val (e1, s1) = makeEmployee("sub_1", "EMP-101", "Ananya Rao")
        val leaveTypes = defaultLeaveTypeEntities()
        var screen by mutableStateOf("detail")

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                when (screen) {
                    "detail" -> EmployeeDetailScreen(
                        employee = e1,
                        salaryStructures = listOf(s1),
                        documents = emptyList(),
                        attendanceRecords = emptyList(),
                        holidays = emptyList(),
                        leaveTypes = leaveTypes,
                        leaveBalances = emptyList(),
                        hideAmounts = false,
                        decimals = 2,
                        onBack = {},
                        onEdit = {},
                        onToggleStatus = {},
                        onDelete = {},
                        onSaveDocument = {},
                        onDeleteDocument = {},
                        onMarkDayAttendance = { _, _, _, _, _, _, _ -> }
                    )
                    "leave" -> LeaveManagementSubScreen(
                        companyId = companyId,
                        employees = listOf(e1),
                        leaveTypes = leaveTypes,
                        leaveBalances = emptyList(),
                        leaveRequests = emptyList(),
                        onBack = {},
                        onSaveLeaveType = {},
                        onSaveLeaveRequest = {},
                        onOpenHolidays = {}
                    )
                    else -> HolidaysSubScreen(
                        companyId = companyId,
                        holidays = emptyList(),
                        onBack = {},
                        onSaveHoliday = {},
                        onDeleteHoliday = {},
                        onImportIndianHolidays = {}
                    )
                }
            }
        }

        listOf(
            "detail" to "employee_detail_screen",
            "leave" to "leave_management_subscreen",
            "holidays" to "holidays_subscreen"
        ).forEach { (key, tag) ->
            screen = key
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }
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
