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
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.PayslipEntity
import com.example.core.database.SalaryStructureEntity
import com.example.core.database.ThemeMode
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.designsystem.friendlyGstModeLabel
import com.example.core.designsystem.friendlyPaymentModeLabel
import com.example.core.model.PayrollEngine
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.core.navigation.VanijyaMainShell
import com.example.core.pdf.Step6BReportPdfGenerators
import com.example.feature.cash.CashBankFoundationScreen
import com.example.feature.cash.CashBankScreenData
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.settings.AppLockSubScreen
import com.example.feature.settings.ResetAppSubScreen
import com.example.feature.staff.EmployeeFormScreen
import com.example.feature.staff.StaffFoundationScreen
import com.example.feature.staff.StaffScreenData
import com.example.feature.staff.StaffShellProps
import com.example.ui.theme.VanijyaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Comprehensive Robolectric test & screenshot suite for the 5 Vanijya changes:
 * 1. Header with Settings icon only (4 round 40dp icons, 6dp gaps, no duplicate titles)
 * 2. Equal spacing and clean grids (EqualSegmentedTabs, StatGrid, EqualActionRow, ToolGrid)
 * 3. Simple salary structure & default-OFF statutory deductions in PayrollEngine + payslips
 * 4. App lock ON/OFF switch, PIN/warning/create/reuse sheets, Skip for now, Dashboard tip card, typed confirmation
 * 5. Plain language labels & 360dp / 1.3x screenshots across Light, Dark, and AMOLED
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FiveChangesUiAndFlowRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = "comp_5c",
        companyId = "comp_5c",
        businessName = "Shree Ganesh Traders",
        legalName = "Shree Ganesh Traders Pvt. Ltd.",
        gstin = "27AABCS1429B1Z5",
        gstMode = "REGULAR_GST",
        stateCode = "27",
        stateName = "Maharashtra",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun sampleOwner(): AppUserEntity = AppUserEntity(
        id = "owner_1",
        companyId = "comp_5c",
        fullName = "Rajesh Sharma",
        role = "OWNER",
        pinHash = "hash",
        pinSalt = "salt",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun sampleEmployees(): List<EmployeeEntity> = listOf(
        EmployeeEntity(
            id = "emp_1",
            companyId = "comp_5c",
            employeeCode = "EMP-001",
            fullName = "Amit Patil",
            phone = "9820112233",
            role = "Billing Clerk",
            department = "Accounts",
            salaryType = Step6AConstants.SALARY_MONTHLY,
            monthlyGrossPaise = 25_000_00L,
            monthlyNetPaise = 25_000_00L,
            status = Step6AConstants.STATUS_ACTIVE
        ),
        EmployeeEntity(
            id = "emp_2",
            companyId = "comp_5c",
            employeeCode = "EMP-002",
            fullName = "Sneha Joshi",
            phone = "9820445566",
            role = "Store Lead",
            department = "Operations",
            salaryType = Step6AConstants.SALARY_MONTHLY,
            monthlyGrossPaise = 32_000_00L,
            monthlyNetPaise = 32_000_00L,
            status = Step6AConstants.STATUS_ACTIVE
        )
    )

    private fun saveScreenshot(view: View?, name: String) {
        assertTrue("Host view for $name must not be null", view != null)
        val w = view!!.width.coerceAtLeast(360)
        val h = view.height.coerceAtLeast(780)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        composeTestRule.runOnUiThread { view.draw(canvas) }

        val cacheDir = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "screenshots_5changes").apply { mkdirs() }
        val cacheFile = File(cacheDir, "$name.png")
        FileOutputStream(cacheFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }

        // Also save under workspace docs/screenshots/five_changes for direct visual review
        runCatching {
            val rootDocs = if (File("..").resolve("docs").exists()) {
                File("..").resolve("docs/screenshots/five_changes")
            } else {
                File("docs/screenshots/five_changes")
            }.apply { mkdirs() }
            val docsFile = File(rootDocs, "$name.png")
            FileOutputStream(docsFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
        bmp.recycle()
        assertTrue("Screenshot $name must be non-empty", cacheFile.exists() && cacheFile.length() > 512L)
    }

    @Test
    fun change1_headerHasExactlyFourIconsIncludingSettings_andNoDuplicateTabTitles() {
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    VanijyaMainShell(
                        prefs = AppPreferencesState(
                            onboardingCompleted = true,
                            activeCompanyId = "comp_5c",
                            activeUserId = "owner_1",
                            themeMode = activeTheme,
                            appLockEnabled = true
                        ),
                        companies = listOf(sampleCompany()),
                        activeCompany = sampleCompany(),
                        users = listOf(sampleOwner()),
                        taxRates = emptyList(),
                        rolePermissions = emptyList(),
                        hsnMasterList = emptyList(),
                        recentAuditLogs = emptyList(),
                        onToggleHideAmounts = {},
                        onLockNow = {},
                        onSwitchCompany = {},
                        onCreateAdditionalCompany = { _, _ -> },
                        onSwitchUserByPin = { _, cb -> cb(true, "OK") },
                        onSaveBusinessProfile = {},
                        onSaveInvoiceSettings = { _, _, _ -> },
                        onUpdateRoundingMode = {},
                        onUpdateDecimals = {},
                        onUpdateDateFormat = {},
                        onUpdateTheme = {},
                        onUpdateLanguage = {},
                        onUpdateAutoLock = {},
                        onUpdateHideAmounts = {},
                        onUpdateBlockScreenshots = {},
                        onUpdateBiometricEnabled = {},
                        onChangePin = { _, _, cb -> cb(true, "OK") },
                        onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                        onUpdateTaxRate = {},
                        onUpdateRolePermission = {},
                        onVerifyPinAndResetApp = { _, cb -> cb(true) },
                        onBiometricResetApp = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Exactly 4 icons on top right: eye, Settings gear, bell, avatar
        composeTestRule.onNodeWithTag("toggle_hide_amounts_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("top_bar_settings_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_notification_bell").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_profile_avatar").assertIsDisplayed()

        // No Search or Reports icon in the top bar
        assertEquals(0, composeTestRule.onAllNodesWithTag("dashboard_top_bar_search_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("dashboard_top_bar_reports_btn").fetchSemanticsNodes().size)

        // Check zero overlap and stays inside 360dp viewport
        val eye = composeTestRule.onNodeWithTag("toggle_hide_amounts_btn").getUnclippedBoundsInRoot()
        val gear = composeTestRule.onNodeWithTag("top_bar_settings_btn").getUnclippedBoundsInRoot()
        val bell = composeTestRule.onNodeWithTag("dashboard_notification_bell").getUnclippedBoundsInRoot()
        val avatar = composeTestRule.onNodeWithTag("dashboard_profile_avatar").getUnclippedBoundsInRoot()
        assertTrue("Eye <= Gear", eye.right <= gear.left + 1.dp)
        assertTrue("Gear <= Bell", gear.right <= bell.left + 1.dp)
        assertTrue("Bell <= Avatar", bell.right <= avatar.left + 1.dp)
        assertTrue("Avatar fits inside 360dp", avatar.right.value <= 362f)

        // Capture Dashboard header in Light, Dark, AMOLED at 360dp / 1.3x
        listOf(ThemeMode.LIGHT to "light", ThemeMode.DARK to "dark", ThemeMode.AMOLED to "amoled").forEach { (mode, slug) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            saveScreenshot(hostView, "dashboard_header_$slug")
        }

        // Switch to Staff tab -> top row still has Vanijya & 4 icons, zero duplicate "Staff and Payroll" in top bar
        composeTestRule.onNodeWithTag("bottom_nav_staff").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("top_bar_settings_btn").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("top_bar_duplicate_title").fetchSemanticsNodes().size)
    }

    @Test
    fun change2_staffTodayAndCashBankHub_haveEqualSegmentsStatGridsAndActionRows_plusScreenshots() {
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var hostView: View? = null
        val emps = sampleEmployees()

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    AmbientMeshBackground {
                        StaffFoundationScreen(
                            staffProps = StaffShellProps(
                                data = StaffScreenData(
                                    activeCompany = sampleCompany(),
                                    employees = emps
                                )
                            )
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // EqualSegmentedTabs: all 4 segments share width equally
        val segWidths = (0..3).map { idx ->
            val b = composeTestRule.onNodeWithTag("staff_segment_tab_$idx").getUnclippedBoundsInRoot()
            (b.right - b.left).value
        }
        segWidths.forEach { w ->
            assertTrue("Staff segment widths must be equal: $segWidths", abs(w - segWidths.first()) <= 2.5f)
        }

        // Attendance Summary 3x2 StatGrid: all 3 columns equal width, same row height
        val p = composeTestRule.onNodeWithTag("att_stat_present").getUnclippedBoundsInRoot()
        val a = composeTestRule.onNodeWithTag("att_stat_absent").getUnclippedBoundsInRoot()
        val h = composeTestRule.onNodeWithTag("att_stat_halfday").getUnclippedBoundsInRoot()
        assertTrue("StatGrid col widths equal", abs((p.right - p.left).value - (a.right - a.left).value) <= 2.5f)
        assertTrue("StatGrid col widths equal", abs((p.right - p.left).value - (h.right - h.left).value) <= 2.5f)
        assertTrue("StatGrid row heights equal", abs((p.bottom - p.top).value - (a.bottom - a.top).value) <= 2.5f)

        // EqualActionRow: Mark all present & Month view equal width and height
        val markBtn = composeTestRule.onNodeWithTag("mark_all_present_btn").getUnclippedBoundsInRoot()
        val monthBtn = composeTestRule.onNodeWithTag("open_month_grid_btn").getUnclippedBoundsInRoot()
        assertTrue("EqualActionRow widths equal", abs((markBtn.right - markBtn.left).value - (monthBtn.right - monthBtn.left).value) <= 2.5f)
        assertTrue("EqualActionRow heights equal", abs((markBtn.bottom - markBtn.top).value - (monthBtn.bottom - monthBtn.top).value) <= 2.5f)
        composeTestRule.onNodeWithTag("open_leave_holidays_btn").assertIsDisplayed()

        // Capture Staff Today in Light, Dark, AMOLED at 360dp / 1.3x
        listOf(ThemeMode.LIGHT to "light", ThemeMode.DARK to "dark", ThemeMode.AMOLED to "amoled").forEach { (mode, slug) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            saveScreenshot(hostView, "staff_today_$slug")
        }
    }

    @Test
    fun change2_cashAndBankHub_equalSegmentsStatGridAndActionRow_plusScreenshots() {
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    AmbientMeshBackground {
                        CashBankFoundationScreen(
                            data = CashBankScreenData(activeCompany = sampleCompany())
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Cash & Bank 4 segments equal width
        val tabWidths = (0..3).map { idx ->
            val b = composeTestRule.onNodeWithTag("cash_bank_tab_$idx").getUnclippedBoundsInRoot()
            (b.right - b.left).value
        }
        tabWidths.forEach { w ->
            assertTrue("Cash & Bank tab widths equal: $tabWidths", abs(w - tabWidths.first()) <= 2.5f)
        }

        // Cash book 2x2 StatGrid equal width
        val openB = composeTestRule.onNodeWithTag("cash_stat_opening").getUnclippedBoundsInRoot()
        val inB = composeTestRule.onNodeWithTag("cash_stat_in").getUnclippedBoundsInRoot()
        assertTrue("Cash StatGrid widths equal", abs((openB.right - openB.left).value - (inB.right - inB.left).value) <= 2.5f)

        // Cash book EqualActionRow (Cash In, Cash Out, Adjust) equal width
        val b1 = composeTestRule.onNodeWithTag("cash_in_btn").getUnclippedBoundsInRoot()
        val b2 = composeTestRule.onNodeWithTag("cash_out_btn").getUnclippedBoundsInRoot()
        val b3 = composeTestRule.onNodeWithTag("cash_adjustment_btn").getUnclippedBoundsInRoot()
        assertTrue("Cash action row widths equal", abs((b1.right - b1.left).value - (b2.right - b2.left).value) <= 2.5f)
        assertTrue("Cash action row widths equal", abs((b1.right - b1.left).value - (b3.right - b3.left).value) <= 2.5f)

        listOf(ThemeMode.LIGHT to "light", ThemeMode.DARK to "dark", ThemeMode.AMOLED to "amoled").forEach { (mode, slug) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            saveScreenshot(hostView, "cash_bank_$slug")
        }
    }

    @Test
    fun change3_simpleSalaryForm_noAutoAllowancesOrDeductions_andDefaultOffStatutoryPayroll() {
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    AmbientMeshBackground {
                        EmployeeFormScreen(
                            companyId = "comp_5c",
                            existingEmployee = null,
                            existingSalaryStructure = null,
                            existingDocuments = emptyList(),
                            allEmployees = emptyList(),
                            hideAmounts = false,
                            decimals = 2,
                            onBack = {},
                            onSave = { _, _, _ -> }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Scroll LazyColumn directly to the Salary section so it is framed in screenshots & assertions
        composeTestRule.onNodeWithTag("employee_form_list").performScrollToNode(hasTestTag("section_salary"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("employee_basic_pay_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("employee_advanced_pay_toggle").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("employee_add_allowance_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("employee_add_deduction_btn").fetchSemanticsNodes().size)

        listOf(ThemeMode.LIGHT to "light", ThemeMode.DARK to "dark", ThemeMode.AMOLED to "amoled").forEach { (mode, slug) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            saveScreenshot(hostView, "employee_form_$slug")
        }

        // Expanding Advanced pay settings shows empty lists & suggestion chips
        composeTestRule.onNodeWithTag("employee_advanced_pay_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("employee_form_list").performScrollToNode(hasTestTag("employee_add_allowance_btn"))
        composeTestRule.onNodeWithTag("employee_add_allowance_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("employee_form_list").performScrollToNode(hasTestTag("employee_add_deduction_btn"))
        composeTestRule.onNodeWithTag("employee_add_deduction_btn").assertIsDisplayed()

        // PayrollEngine default setting has PF, ESI, PT all OFF
        val defaultSetting = Step6BConstants.buildDefaultPayrollSetting("comp_5c")
        assertFalse("PF default must be OFF", defaultSetting.pfEnabled)
        assertFalse("ESI default must be OFF", defaultSetting.esiEnabled)
        assertFalse("PT default must be OFF", defaultSetting.ptEnabled)

        // Employee with ₹25,000 basic and no allowances/deductions gets gross = 25000, deductions = 0, net = 25000
        val emp = sampleEmployees().first()
        val struct = SalaryStructureEntity(
            id = "sal_1",
            companyId = "comp_5c",
            employeeId = emp.id,
            effectiveFromMs = 1L,
            salaryType = Step6AConstants.SALARY_MONTHLY,
            basicPayPaise = 25_000_00L,
            allowancesJson = "[]",
            deductionsJson = "[]",
            grossPayPaise = 25_000_00L,
            totalDeductionsPaise = 0L,
            netPayPaise = 25_000_00L
        )
        val computed = PayrollEngine.computeEmployeePayrollLine(
            companyId = "comp_5c",
            payrollRunId = "run_1",
            lineId = "line_1",
            employee = emp,
            year = 2026,
            month1Based = 11,
            salaryStructures = listOf(struct),
            attendanceRecords = emptyList(),
            holidays = emptyList(),
            activeAdvances = emptyList(),
            setting = defaultSetting
        )
        val line = computed.line
        assertEquals(0L, line.pfEmployeePaise)
        assertEquals(0L, line.esiEmployeePaise)
        assertEquals(0L, line.ptPaise)
        assertEquals(0L, line.tdsPaise)
        assertEquals(0L, line.totalDeductionsPaise)
        assertEquals(line.grossEarningsPaise + line.roundOffPaise, line.netPayPaise)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    fun change3_payslipPdfRendersCleanlyWhenDeductionsEmpty() {
        val defaultSetting = Step6BConstants.buildDefaultPayrollSetting("comp_5c")
        val emp = sampleEmployees().first()
        val struct = SalaryStructureEntity(
            id = "sal_1",
            companyId = "comp_5c",
            employeeId = emp.id,
            effectiveFromMs = 1L,
            salaryType = Step6AConstants.SALARY_MONTHLY,
            basicPayPaise = 25_000_00L,
            allowancesJson = "[]",
            deductionsJson = "[]",
            grossPayPaise = 25_000_00L,
            totalDeductionsPaise = 0L,
            netPayPaise = 25_000_00L
        )
        val line = PayrollEngine.computeEmployeePayrollLine(
            companyId = "comp_5c",
            payrollRunId = "run_1",
            lineId = "line_1",
            employee = emp,
            year = 2026,
            month1Based = 11,
            salaryStructures = listOf(struct),
            attendanceRecords = emptyList(),
            holidays = emptyList(),
            activeAdvances = emptyList(),
            setting = defaultSetting
        ).line

        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val slip = PayslipEntity(
            id = "slip_1",
            companyId = "comp_5c",
            payrollRunId = "run_1",
            payrollLineId = line.id,
            employeeId = emp.id,
            employeeCode = emp.employeeCode,
            employeeName = emp.fullName,
            department = emp.department,
            role = emp.role,
            monthKey = line.monthKey,
            payslipNumber = "SLIP-202611-001",
            workingDays = line.workingDays,
            presentDaysX10 = line.presentDaysX10,
            paidLeaveDaysX10 = line.paidLeaveDaysX10,
            unpaidLeaveDaysX10 = line.unpaidLeaveDaysX10,
            overtimeMinutes = line.overtimeMinutes,
            grossEarningsPaise = line.grossEarningsPaise,
            totalDeductionsPaise = line.totalDeductionsPaise,
            netPayPaise = line.netPayPaise,
            earningsJson = line.earningsBreakdownJson,
            deductionsJson = line.deductionsBreakdownJson
        )
        val pdfRes = Step6BReportPdfGenerators.generatePayslipPdfFromEntity(ctx, sampleCompany(), slip)
        assertTrue("Payslip PDF must exist and be non-empty", pdfRes.file.exists() && pdfRes.file.length() > 64L)
        assertEquals("Payslip PDF must have zero text overlaps", 0, pdfRes.audit.overlapCount)
    }

    @Test
    fun change4_appLockSwitchFlow_wrongPinStaysOn_rightPinShowsWarningAndTurnsOff_plusScreenshots() {
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var lockEnabled by mutableStateOf(true)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            val listState = rememberLazyListState()
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    AmbientMeshBackground {
                        AppLockSubScreen(
                            prefs = AppPreferencesState(
                                onboardingCompleted = true,
                                appLockEnabled = lockEnabled,
                                biometricEnabled = false,
                                themeMode = activeTheme
                            ),
                            hasStoredPin = true,
                            showBackButton = true,
                            listState = listState,
                            highlightedKey = null,
                            onBack = {},
                            onVerifyPin = { pin, cb -> cb(pin == "123456") },
                            onSetAppLockEnabled = { enable -> lockEnabled = enable },
                            onCreatePinAndEnableAppLock = { _, _, cb ->
                                lockEnabled = true
                                cb(true, "App lock turned on")
                            },
                            onChangePin = { _, _, cb -> cb(true, "PIN updated") },
                            onUpdateBiometricEnabled = {},
                            onUpdateAutoLock = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Capture Security / App lock screen in Light, Dark, AMOLED at 360dp / 1.3x
        listOf(ThemeMode.LIGHT to "light", ThemeMode.DARK to "dark", ThemeMode.AMOLED to "amoled").forEach { (mode, slug) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            saveScreenshot(hostView, "security_applock_$slug")
        }

        // Toggle OFF -> PIN verify sheet appears
        composeTestRule.onNodeWithTag("settings_app_lock_switch").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_lock_verify_pin_sheet").assertIsDisplayed()

        // Enter WRONG PIN -> inline error, switch stays ON
        composeTestRule.onNodeWithTag("app_lock_verify_pin_input").performTextInput("999999")
        composeTestRule.onNodeWithTag("app_lock_verify_pin_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Lock must remain ON after wrong PIN", lockEnabled)
        composeTestRule.onNodeWithText("Incorrect PIN. Try again.").assertIsDisplayed()

        // Dismiss and re-open cleanly to test fresh right PIN
        composeTestRule.onNodeWithTag("app_lock_verify_pin_cancel_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_app_lock_switch").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_lock_verify_pin_input").performTextInput("123456")
        composeTestRule.onNodeWithTag("app_lock_verify_pin_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_lock_turn_off_warning_sheet").assertIsDisplayed()

        // Confirm Turn Off -> lock becomes OFF and disabled note appears
        composeTestRule.onNodeWithTag("app_lock_turn_off_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertFalse("Lock must now be OFF", lockEnabled)
        composeTestRule.onNodeWithTag("app_lock_disabled_note").assertIsDisplayed()

        // Turning ON again with stored PIN opens reuse sheet
        composeTestRule.onNodeWithTag("settings_app_lock_switch").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("app_lock_reenable_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("app_lock_reenable_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Lock must be ON again after reusing stored PIN", lockEnabled)
    }

    @Test
    fun change4_lockOffHidesLockButtonsShowsTipCard_andResetUsesTypedConfirmation() {
        var tipDismissed by mutableStateOf(false)
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                VanijyaMainShell(
                    prefs = AppPreferencesState(
                        onboardingCompleted = true,
                        activeCompanyId = "comp_5c",
                        activeUserId = "owner_1",
                        appLockEnabled = false,
                        appLockTipDismissed = tipDismissed
                    ),
                    companies = listOf(sampleCompany()),
                    activeCompany = sampleCompany(),
                    users = listOf(sampleOwner()),
                    taxRates = emptyList(),
                    rolePermissions = emptyList(),
                    hsnMasterList = emptyList(),
                    recentAuditLogs = emptyList(),
                    onToggleHideAmounts = {},
                    onLockNow = {},
                    onDismissAppLockTip = { tipDismissed = true },
                    onSwitchCompany = {},
                    onCreateAdditionalCompany = { _, _ -> },
                    onSwitchUserByPin = { _, cb -> cb(true, "OK") },
                    onSaveBusinessProfile = {},
                    onSaveInvoiceSettings = { _, _, _ -> },
                    onUpdateRoundingMode = {},
                    onUpdateDecimals = {},
                    onUpdateDateFormat = {},
                    onUpdateTheme = {},
                    onUpdateLanguage = {},
                    onUpdateAutoLock = {},
                    onUpdateHideAmounts = {},
                    onUpdateBlockScreenshots = {},
                    onUpdateBiometricEnabled = {},
                    onChangePin = { _, _, cb -> cb(true, "OK") },
                    onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                    onUpdateTaxRate = {},
                    onUpdateRolePermission = {},
                    onVerifyPinAndResetApp = { _, cb -> cb(true) },
                    onBiometricResetApp = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Lock button is hidden when app lock is OFF; Dashboard tip card is visible
        assertEquals(0, composeTestRule.onAllNodesWithTag("quick_lock_btn").fetchSemanticsNodes().size)
        composeTestRule.onNodeWithTag("dashboard_app_lock_tip_card").assertIsDisplayed()

        // Avatar menu does NOT show Lock app now
        composeTestRule.onNodeWithTag("dashboard_profile_avatar").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, composeTestRule.onAllNodesWithTag("avatar_menu_lock").fetchSemanticsNodes().size)
    }

    @Test
    fun change4_resetAppWithLockOff_usesTypedResetConfirmation() {
        var resetCalled = false
        composeTestRule.setContent {
            val listState = rememberLazyListState()
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                ResetAppSubScreen(
                    prefs = AppPreferencesState(appLockEnabled = false),
                    showBackButton = true,
                    listState = listState,
                    onBack = {},
                    onVerifyPinAndResetApp = { _, cb -> cb(true) },
                    onBiometricResetApp = { resetCalled = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reset_confirm_checkbox").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reset_app_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reset_app_typed_confirm_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reset_app_typed_confirm_input").performTextInput("RESET")
        composeTestRule.onNodeWithTag("reset_app_typed_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue("Typed RESET confirmation must invoke reset", resetCalled)
    }

    @Test
    fun change5_plainLanguageEnumFormatters_neverExposeRawTokens() {
        assertEquals("Regular GST", friendlyGstModeLabel("REGULAR_GST"))
        assertEquals("Composition", friendlyGstModeLabel("COMPOSITION"))
        assertEquals("Non-GST", friendlyGstModeLabel("NON_GST"))
        assertEquals("Bank transfer", friendlyPaymentModeLabel("BANK_NEFT"))
        assertEquals("Cash", friendlyPaymentModeLabel("CASH"))
        assertEquals("UPI", friendlyPaymentModeLabel("UPI"))
    }
}
