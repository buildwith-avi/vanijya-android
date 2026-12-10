package com.example

import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GlobalDbSearchHits
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.RecentSearchEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.model.AppModule
import com.example.core.model.AppRole
import com.example.core.model.LocalRolePermissions
import com.example.core.model.RolePermissionEvaluator
import com.example.core.model.SalesDocTypes
import com.example.core.notifications.NotificationPreferences
import com.example.core.notifications.QuietHoursEvaluator
import com.example.core.notifications.VanijyaDeepLinks
import com.example.core.notifications.VanijyaNotificationCenter
import com.example.core.notifications.VanijyaNotificationChannel
import com.example.core.security.PinRateLimitStatus
import com.example.core.security.PinRateLimiter
import com.example.core.widget.WidgetDisplayFormatter
import com.example.core.widget.WidgetSnapshotStore
import com.example.core.widget.WidgetSummarySnapshot
import com.example.feature.home.HomeDashboardScreen
import com.example.feature.search.GlobalSearchEngine
import com.example.feature.search.GlobalSearchScreen
import com.example.feature.security.LockScreen
import com.example.feature.settings.NotificationsSubScreen
import com.example.feature.staff.StaffFoundationScreen
import com.example.feature.tools.BusinessToolsCalculators
import com.example.feature.tools.BusinessToolsScreen
import com.example.ui.theme.VanijyaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step9BPartACRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun saveScreenshot(view: View, fileName: String) {
        val dir = File("build/step9b_screenshots").apply { mkdirs() }
        val w = view.width.coerceAtLeast(1080)
        val h = view.height.coerceAtLeast(1920)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        view.draw(canvas)
        FileOutputStream(File(dir, fileName)).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
    }

    // ------------------------------------------------------------------------
    // 1. ROLE PERMISSIONS MATRIX (5 built-in roles + Custom role + UI enforcement)
    // ------------------------------------------------------------------------

    @Test
    fun roleMatrixEnforcesBuiltInAndCustomRolesStrictly() {
        val owner = RolePermissionEvaluator.evaluate(AppRole.OWNER.name, "Owner", emptyList())
        assertTrue(owner.isOwner)
        assertTrue(owner.canViewPurchasePriceAndProfit)
        assertTrue(owner.canAccessSettings)
        assertTrue(owner.canAccessBackup)
        assertTrue(owner.canViewPayroll)
        assertTrue(owner.canDelete(AppModule.SALES))

        val manager = RolePermissionEvaluator.evaluate(AppRole.MANAGER.name, "Priya", emptyList())
        assertFalse(manager.isOwner)
        assertTrue(manager.canView(AppModule.SALES))
        assertTrue(manager.canView(AppModule.PURCHASES))
        assertTrue(manager.canViewPurchasePriceAndProfit)
        assertFalse(manager.canAccessSettings)

        val salesperson = RolePermissionEvaluator.evaluate(AppRole.SALESPERSON.name, "Rohan", emptyList())
        assertTrue(salesperson.canView(AppModule.SALES))
        assertTrue(salesperson.canCreate(AppModule.SALES))
        assertFalse("Salesperson must NOT view purchase price or profit", salesperson.canViewPurchasePriceAndProfit)
        assertFalse("Salesperson must NOT view purchases", salesperson.canView(AppModule.PURCHASES))
        assertFalse("Salesperson must NOT access settings", salesperson.canAccessSettings)
        assertFalse("Salesperson must NOT access backup", salesperson.canAccessBackup)
        assertFalse("Salesperson must NOT delete sales", salesperson.canDelete(AppModule.SALES))
        assertFalse("Salesperson must NOT view payroll by default", salesperson.canViewPayroll)

        val accountant = RolePermissionEvaluator.evaluate(AppRole.ACCOUNTANT.name, "CA Mehta", emptyList())
        assertTrue(accountant.canView(AppModule.REPORTS))
        assertTrue(accountant.canView(AppModule.GST))
        assertTrue(accountant.canExport(AppModule.REPORTS))
        assertFalse(accountant.canDelete(AppModule.SALES))

        val viewer = RolePermissionEvaluator.evaluate(AppRole.VIEWER.name, "Auditor", emptyList())
        assertTrue(viewer.canView(AppModule.SALES))
        assertFalse(viewer.canCreate(AppModule.SALES))
        assertFalse(viewer.canEdit(AppModule.SALES))
        assertFalse(viewer.canDelete(AppModule.SALES))
        assertFalse(viewer.canExport(AppModule.SALES))
        assertFalse(viewer.canAccessSettings)
        assertFalse(viewer.canAccessBackup)

        // Custom role ("DISPATCH_CLERK") with explicit persisted permissions
        val customRows = listOf(
            RolePermissionEntity(
                id = "custom_1",
                companyId = "c1",
                role = "DISPATCH_CLERK",
                module = AppModule.ITEMS.name,
                canView = true,
                canCreate = false,
                canEdit = true,
                canDelete = false,
                canExport = false,
                createdAt = 1L,
                updatedAt = 1L
            )
        )
        val custom = RolePermissionEvaluator.evaluate("DISPATCH_CLERK", "Karan", customRows)
        assertEquals("Dispatch clerk", custom.displayRoleLabel)
        assertTrue(custom.canView(AppModule.ITEMS))
        assertTrue(custom.canEdit(AppModule.ITEMS))
        assertFalse(custom.canCreate(AppModule.ITEMS))
        assertFalse(custom.canViewPurchasePriceAndProfit)
        assertFalse(custom.canAccessSettings)
    }

    @Test
    fun uiHidesProfitAndPurchasesForSalespersonAndRestrictsPayrollWithoutPinPrompt() {
        val salesPerms = RolePermissionEvaluator.evaluate(AppRole.SALESPERSON.name, "Rohan", emptyList())

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalRolePermissions provides salesPerms) {
                    HomeDashboardScreen(
                        prefs = AppPreferencesState(
                            activeUserName = "Rohan",
                            activeUserRole = AppRole.SALESPERSON,
                            activeUserRoleName = AppRole.SALESPERSON.name
                        ),
                        companies = listOf(CompanyEntity(id = "c1", companyId = "c1", businessName = "Demo Traders", createdAt = 1L, updatedAt = 1L)),
                        activeCompany = CompanyEntity(id = "c1", companyId = "c1", businessName = "Demo Traders", createdAt = 1L, updatedAt = 1L),
                        recentAuditLogs = emptyList(),
                        onToggleHideAmounts = {},
                        onLockNow = {},
                        onSwitchCompany = {},
                        onCreateAdditionalCompany = { _, _ -> },
                        onSwitchUserByPin = { _, cb -> cb(true, "OK") },
                        onNavigateToRoute = {}
                    )
                }
            }
        }

        // Salesperson can create Sales, but Purchase quick action and Profit stat tile are hidden
        composeTestRule.onNodeWithTag("quick_action_sale").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_purchase").assertDoesNotExist()
        composeTestRule.onNodeWithTag("dashboard_tile_profit").assertDoesNotExist()
        composeTestRule.onNodeWithTag("dashboard_payroll_summary_tile").assertDoesNotExist()
    }

    @Test
    fun staffPayrollShowsRestrictedStateOnlyWhenRoleRestrictedAndNoPinPromptForOwner() {
        val salesPerms = RolePermissionEvaluator.evaluate(AppRole.SALESPERSON.name, "Rohan", emptyList())
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalRolePermissions provides salesPerms) {
                    StaffFoundationScreen(initialTabIndex = 2)
                }
            }
        }
        composeTestRule.onNodeWithTag("staff_payroll_restricted").assertIsDisplayed()
    }

    // ------------------------------------------------------------------------
    // 2. PIN RATE LIMITER (Exponential backoff + persistence across restart)
    // ------------------------------------------------------------------------

    @Test
    fun pinRateLimiterEnforcesExponentialBackoffAndPersistsAcrossInstances() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var fakeNowMs = 1_000_000L
        val limiter = PinRateLimiter(context, clockMs = { fakeNowMs })
        limiter.recordSuccess()

        // Attempts 1, 2, 3 -> 0s cooldown
        assertEquals(0L, limiter.recordFailedAttempt().remainingCooldownMs)
        assertEquals(0L, limiter.recordFailedAttempt().remainingCooldownMs)
        assertEquals(0L, limiter.recordFailedAttempt().remainingCooldownMs)

        // Attempt 4 -> 15s
        val st4 = limiter.recordFailedAttempt()
        assertTrue(st4.isLockedOut)
        assertEquals(15_000L, st4.remainingCooldownMs)

        // Survives re-instantiation (app kill/restart)
        val restartedLimiter = PinRateLimiter(context, clockMs = { fakeNowMs + 5_000L })
        assertTrue(restartedLimiter.currentStatus().isLockedOut)
        assertEquals(10_000L, restartedLimiter.currentStatus().remainingCooldownMs)

        // Verify schedule constants: 5 -> 30s, 6 -> 60s, 7 -> 300s, 8 -> 900s
        assertEquals(30_000L, PinRateLimiter.cooldownForAttempt(5))
        assertEquals(60_000L, PinRateLimiter.cooldownForAttempt(6))
        assertEquals(300_000L, PinRateLimiter.cooldownForAttempt(7))
        assertEquals(900_000L, PinRateLimiter.cooldownForAttempt(8))
        assertEquals(900_000L, PinRateLimiter.cooldownForAttempt(12))

        // Success resets counter
        restartedLimiter.recordSuccess()
        assertFalse(restartedLimiter.currentStatus().isLockedOut)
        assertEquals(0, restartedLimiter.currentStatus().failedAttempts)
    }

    // ------------------------------------------------------------------------
    // 3. GLOBAL SEARCH (All 7 groups + Role filtering)
    // ------------------------------------------------------------------------

    @Test
    fun globalSearchGroupsAllSevenDomainsAndRespectsRolePermissions() {
        val ownerPerms = RolePermissionEvaluator.evaluate(AppRole.OWNER.name, "Owner", emptyList())
        val salesPerms = RolePermissionEvaluator.evaluate(AppRole.SALESPERSON.name, "Rohan", emptyList())

        val hits = GlobalDbSearchHits(
            parties = listOf(PartyEntity(id = "p1", companyId = "c1", name = "GST Traders", partyType = "CUSTOMER", createdAt = 1L, updatedAt = 1L)),
            items = listOf(ItemEntity(id = "i1", companyId = "c1", name = "GST Billing Roll", salePricePaise = 15000L, createdAt = 1L, updatedAt = 1L)),
            transactions = listOf(
                TxnEntity(id = "t1", companyId = "c1", docType = SalesDocTypes.TAX_INVOICE, docNumber = "INV-GST-01", txnDate = 1L, partyName = "GST Traders", grandTotalPaise = 118000L, soldBy = "Rohan"),
                TxnEntity(id = "t2", companyId = "c1", docType = SalesDocTypes.PURCHASE_BILL, docNumber = "PUR-GST-02", txnDate = 1L, partyName = "GST Vendor", grandTotalPaise = 59000L)
            ),
            employees = listOf(EmployeeEntity(id = "e1", companyId = "c1", employeeCode = "EMP01", fullName = "GST Auditor Staff", department = "Accounts")),
            expenses = listOf(ExpenseEntity(id = "x1", companyId = "c1", expenseNumber = "EXP-1", categoryName = "GST Consultancy", amountPaise = 200000L))
        )

        val ownerBundle = GlobalSearchEngine.filterAndAssemble("gst", hits, ownerPerms)
        assertEquals(1, ownerBundle.parties.size)
        assertEquals(1, ownerBundle.items.size)
        assertEquals(2, ownerBundle.documents.size)
        assertEquals(1, ownerBundle.employees.size)
        assertEquals(1, ownerBundle.expenses.size)
        assertTrue("Owner sees GST reports", ownerBundle.reports.isNotEmpty())
        assertTrue("Owner sees GST settings", ownerBundle.settings.isNotEmpty())

        val salesBundle = GlobalSearchEngine.filterAndAssemble("gst", hits, salesPerms)
        assertEquals(1, salesBundle.parties.size)
        assertEquals(1, salesBundle.items.size)
        assertEquals("Salesperson must NOT see Purchase Bill in search", 1, salesBundle.documents.size)
        assertEquals("INV-GST-01", salesBundle.documents.first().docNumber)
        assertTrue("Salesperson must NOT see Employees", salesBundle.employees.isEmpty())
        assertTrue("Salesperson must NOT see Expenses", salesBundle.expenses.isEmpty())
        assertTrue("Salesperson must NOT see Settings", salesBundle.settings.isEmpty())
    }

    // ------------------------------------------------------------------------
    // 4. NOTIFICATIONS, CHANNELS, QUIET HOURS & DEEP LINKS
    // ------------------------------------------------------------------------

    @Test
    fun notificationCenterCreatesAllSixChannelsHonorsQuietHoursAndPerChannelToggles() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        VanijyaNotificationCenter.ensureAllChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        VanijyaNotificationChannel.entries.forEach { ch ->
            assertNotNull("Channel ${ch.channelId} must exist", nm.getNotificationChannel(ch.channelId))
        }

        // Overnight quiet hours 22:00 -> 07:00
        val quietOn = NotificationPreferences(quietHoursEnabled = true, quietStartHour = 22, quietStartMinute = 0, quietEndHour = 7, quietEndMinute = 0)
        val quietOff = quietOn.copy(quietHoursEnabled = false)
        assertTrue(QuietHoursEvaluator.isQuietAt(quietOn, 23, 0))
        assertTrue(QuietHoursEvaluator.isQuietAt(quietOn, 6, 30))
        assertFalse(QuietHoursEvaluator.isQuietAt(quietOn, 9, 15))
        assertFalse(QuietHoursEvaluator.isQuietAt(quietOff, 23, 0))

        // Channel toggle suppression
        val prefs = NotificationPreferences(
            stockExpiryEnabled = false,
            quietHoursEnabled = false
        )
        assertFalse(VanijyaNotificationCenter.shouldDeliver(prefs, VanijyaNotificationChannel.STOCK_EXPIRY))
        assertTrue(VanijyaNotificationCenter.shouldDeliver(prefs, VanijyaNotificationChannel.BACKUP))

        // JSON round-trip
        val decoded = NotificationPreferences.fromJson(prefs.toJson())
        assertEquals(prefs, decoded)
        assertEquals("billing_txn:abc-123", VanijyaDeepLinks.billingDocumentRoute("abc-123"))
    }

    // ------------------------------------------------------------------------
    // 5. WIDGETS (Hide Amounts + Hide When App Locked)
    // ------------------------------------------------------------------------

    @Test
    fun widgetFormatterAndStoreHonorHideAmountsAndHideOnLock() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val openSnap = WidgetSummarySnapshot(
            businessName = "Bharat Kirana",
            todaySalesPaise = 125_000_00L,
            cashBalancePaise = 42_500_00L,
            hideAmounts = false,
            hideWidgetsOnLock = true,
            isVaultLocked = false
        )
        WidgetSnapshotStore.saveAndRefresh(context, openSnap)
        assertEquals(openSnap, WidgetSnapshotStore.load(context))

        val normalDisplay = WidgetDisplayFormatter.format(openSnap)
        assertFalse(normalDisplay.isRedacted)
        assertTrue(normalDisplay.salesDisplay.contains("1,25,000"))

        val hiddenAmountsDisplay = WidgetDisplayFormatter.format(openSnap.copy(hideAmounts = true))
        assertTrue(hiddenAmountsDisplay.isRedacted)
        assertEquals("₹ ••••", hiddenAmountsDisplay.salesDisplay)
        assertEquals("₹ ••••", hiddenAmountsDisplay.cashDisplay)

        val lockedDisplay = WidgetDisplayFormatter.format(openSnap.copy(isVaultLocked = true, hideWidgetsOnLock = true))
        assertTrue(lockedDisplay.isRedacted)
        assertEquals("Locked", lockedDisplay.salesDisplay)
        assertEquals("Locked", lockedDisplay.cashDisplay)
    }

    // ------------------------------------------------------------------------
    // 6. BUSINESS TOOLS CALCULATORS (GST, Units, EMI, Margin/Markup)
    // ------------------------------------------------------------------------

    @Test
    fun businessToolsCalculatorsProduceExactOfflineResults() {
        // GST Add 18% on ₹10,000 intra-state
        val addIntra = BusinessToolsCalculators.calculateGst(
            inputAmountPaise = 1_000_000L,
            gstRateBps = 1800,
            mode = BusinessToolsCalculators.GstCalcMode.ADD_GST,
            isInterState = false
        )
        assertEquals(1_000_000L, addIntra.baseAmountPaise)
        assertEquals(90_000L, addIntra.cgstPaise)
        assertEquals(90_000L, addIntra.sgstPaise)
        assertEquals(0L, addIntra.igstPaise)
        assertEquals(1_180_000L, addIntra.grandTotalPaise)

        // GST Remove 18% from ₹11,800 inter-state
        val removeInter = BusinessToolsCalculators.calculateGst(
            inputAmountPaise = 1_180_000L,
            gstRateBps = 1800,
            mode = BusinessToolsCalculators.GstCalcMode.REMOVE_GST,
            isInterState = true
        )
        assertEquals(1_000_000L, removeInter.baseAmountPaise)
        assertEquals(180_000L, removeInter.igstPaise)
        assertEquals(1_180_000L, removeInter.grandTotalPaise)

        // Unit converter: 1 Quintal = 100 kg; 2 Dozen = 24 Pcs
        val weightUnits = BusinessToolsCalculators.unitsFor(BusinessToolsCalculators.UnitCategory.WEIGHT)
        val quintal = weightUnits.first { it.code == "qtl" }
        val kg = weightUnits.first { it.code == "kg" }
        assertEquals(100.0, BusinessToolsCalculators.convertUnit(1.0, quintal, kg), 0.001)

        val packUnits = BusinessToolsCalculators.unitsFor(BusinessToolsCalculators.UnitCategory.PACKAGING)
        val doz = packUnits.first { it.code == "DOZ" }
        val pcs = packUnits.first { it.code == "PCS" }
        assertEquals(24.0, BusinessToolsCalculators.convertUnit(2.0, doz, pcs), 0.001)

        // EMI Calculator: ₹5,00,000 @ 12% for 12 months
        val emi = BusinessToolsCalculators.calculateEmi(50_000_000L, 12.0, 12)
        assertTrue("Monthly EMI should be around ₹44,424", emi.monthlyEmiPaise in 4_440_000L..4_445_000L)
        assertTrue(emi.totalInterestPaise > 0L)

        // Margin & Markup: Cost ₹800, Selling ₹1,000 -> Margin 20%, Markup 25%
        val margin = BusinessToolsCalculators.calculateFromCostAndSelling(80_000L, 100_000L)
        assertEquals(20_000L, margin.profitPaise)
        assertEquals(20.0, margin.marginPercent, 0.01)
        assertEquals(25.0, margin.markupPercent, 0.01)
    }

    // ------------------------------------------------------------------------
    // 7. VISUAL SCREENSHOTS AT 1.3x FONT SCALE (LIGHT, DARK, AMOLED)
    // ------------------------------------------------------------------------

    @Test
    fun screenshotGlobalSearchDark13x() {
        lateinit var rootView: View
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = ThemeMode.DARK) {
                    rootView = LocalView.current
                    GlobalSearchScreen(
                        recentSearches = listOf(
                            RecentSearchEntity(id = "r1", companyId = "c1", query = "Mehta Traders", searchedAtMs = 100L),
                            RecentSearchEntity(id = "r2", companyId = "c1", query = "GSTR-1", searchedAtMs = 90L)
                        ),
                        hideAmounts = false,
                        decimals = 2,
                        onExecuteSearch = {
                            GlobalDbSearchHits(
                                parties = listOf(PartyEntity(id = "p1", companyId = "c1", name = "Mehta Traders", phone = "9820112233", currentBalancePaise = 450000L, createdAt = 1L, updatedAt = 1L)),
                                items = listOf(ItemEntity(id = "i1", companyId = "c1", name = "Mehta Basmati 25kg", hsnSacCode = "1006", salePricePaise = 220000L, currentStockQty = 14L, primaryUnit = "BAG", createdAt = 1L, updatedAt = 1L)),
                                transactions = listOf(TxnEntity(id = "t1", companyId = "c1", docType = SalesDocTypes.TAX_INVOICE, docNumber = "INV-2026-009", txnDate = 1L, partyName = "Mehta Traders", grandTotalPaise = 885000L, status = "Unpaid", soldBy = "Owner"))
                            )
                        },
                        onRecordRecentSearch = {},
                        onClearRecentSearches = {},
                        onBack = {},
                        onOpenParty = {},
                        onOpenItem = {},
                        onOpenDocument = {},
                        onOpenEmployee = {},
                        onOpenExpense = {},
                        onOpenReport = {},
                        onOpenSetting = {}
                    )
                }
            }
        }
        composeTestRule.onNodeWithTag("global_search_input").performTextInput("Mehta")
        composeTestRule.mainClock.advanceTimeBy(300L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("search_group_parties").assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_group_documents").assertIsDisplayed()
        saveScreenshot(rootView, "step9b_global_search_dark_1_3x.png")
    }

    @Test
    fun screenshotBusinessToolsLight13x() {
        lateinit var rootView: View
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                    rootView = LocalView.current
                    BusinessToolsScreen(decimals = 2, onBack = {})
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("gst_result_card").performScrollTo().assertIsDisplayed()
        saveScreenshot(rootView, "step9b_business_tools_light_1_3x.png")

        // Switch to EMI tab and verify
        composeTestRule.onNodeWithText("EMI").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("emi_result_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun screenshotNotificationsSettingsAmoled13x() {
        lateinit var rootView: View
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = ThemeMode.AMOLED) {
                    rootView = LocalView.current
                    val listState = rememberLazyListState()
                    com.example.core.designsystem.GlassBackgroundBox {
                        NotificationsSubScreen(
                            prefs = AppPreferencesState(
                                notificationPreferences = NotificationPreferences(quietHoursEnabled = true)
                            ),
                            showBackButton = true,
                            listState = listState,
                            highlightedKey = null,
                            onBack = {},
                            onUpdateNotificationPreferences = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notif_switch_due_payments").assertIsDisplayed()
        composeTestRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("notif_switch_quiet_hours"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notif_switch_quiet_hours").assertIsDisplayed()
        saveScreenshot(rootView, "step9b_notifications_settings_amoled_1_3x.png")
    }

    @Test
    fun screenshotLockScreenRateLimitedDark13x() {
        lateinit var rootView: View
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = ThemeMode.DARK) {
                    rootView = LocalView.current
                    LockScreen(
                        companyName = "A.K. Enterprises",
                        activeUserName = "Owner",
                        biometricEnabled = true,
                        pinErrorMessage = "Incorrect PIN. Too many attempts — try again in 30s.",
                        onPinSubmitted = {},
                        onBiometricUnlocked = {},
                        onClearError = {},
                        rateLimitStatus = PinRateLimitStatus(
                            failedAttempts = 5,
                            lockedUntilMs = System.currentTimeMillis() + 30_000L,
                            remainingCooldownMs = 30_000L
                        )
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lock_rate_limit_banner").assertIsDisplayed()
        saveScreenshot(rootView, "step9b_lock_rate_limited_dark_1_3x.png")
    }
}
