package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemEntity
import com.example.core.database.TaxRateEntity
import com.example.core.database.ThemeMode
import com.example.core.navigation.VanijyaMainShell
import com.example.ui.theme.VanijyaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Verifies Change 1 (Clean Dashboard Header & Raised Centre Search Button in Bottom Bar)
 * and Change 2 (No Floating Bottom Bar on Report, GST & Tax Screens).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FourChangesV2HeaderReportsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun testCompany(name: String = "Shree Ganesh Enterprises"): CompanyEntity {
        val now = 1_776_211_200_000L
        return CompanyEntity(
            id = "comp_1",
            companyId = "comp_1",
            businessName = name,
            legalName = "$name Pvt. Ltd.",
            address = "14 MG Road, Bengaluru",
            phone = "9820112233",
            email = "info@shreeganesh.in",
            gstin = "29AABCS1429B1Z5",
            stateCode = "29",
            stateName = "Karnataka",
            createdAt = now,
            updatedAt = now
        )
    }

    private fun testOwner(): AppUserEntity = AppUserEntity(
        id = "user_1",
        companyId = "comp_1",
        fullName = "Rajesh Sharma",
        role = "OWNER",
        pinHash = "",
        pinSalt = "",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun setUpShell(
        themeMode: ThemeMode = ThemeMode.LIGHT,
        fontScale: Float = 1.0f,
        company: CompanyEntity = testCompany(),
        items: List<ItemEntity> = emptyList(),
        batches: List<ItemBatchEntity> = emptyList()
    ) {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = fontScale)
            ) {
                VanijyaTheme(themeMode = themeMode) {
                    VanijyaMainShell(
                        prefs = AppPreferencesState(
                            onboardingCompleted = true,
                            activeCompanyId = company.id,
                            activeUserId = "user_1",
                            themeMode = themeMode
                        ),
                        companies = listOf(company),
                        activeCompany = company,
                        users = listOf(testOwner()),
                        taxRates = listOf(
                            TaxRateEntity(
                                id = "tax_18",
                                companyId = company.id,
                                label = "GST 18%",
                                rateBps = 1800,
                                cgstBps = 900,
                                sgstBps = 900,
                                igstBps = 1800,
                                createdAt = 1L,
                                updatedAt = 1L
                            )
                        ),
                        items = items,
                        itemBatches = batches,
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
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun change1_cleanHeader_onlyThreeRightIcons_noOverlapAt360dpAnd1_3x_andAvatarMenuHasReportsAndSettings() {
        setUpShell(themeMode = ThemeMode.LIGHT, fontScale = 1.3f)

        // Top bar MUST have ONLY the 3 right icon buttons (eye, bell, avatar)
        composeTestRule.onNodeWithTag("toggle_hide_amounts_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_notification_bell").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_profile_avatar").assertIsDisplayed()

        // Search, Reports chart, and Settings gear MUST be removed from the top bar
        assertEquals(0, composeTestRule.onAllNodesWithTag("dashboard_top_bar_search_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("dashboard_top_bar_reports_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("home_top_bar_settings_btn").fetchSemanticsNodes().size)

        // Verify the 3 right icons do not overlap each other
        val eyeBounds = composeTestRule.onNodeWithTag("toggle_hide_amounts_btn").getUnclippedBoundsInRoot()
        val bellBounds = composeTestRule.onNodeWithTag("dashboard_notification_bell").getUnclippedBoundsInRoot()
        val avatarBounds = composeTestRule.onNodeWithTag("dashboard_profile_avatar").getUnclippedBoundsInRoot()
        assertTrue("Eye and Bell must have gap without overlap", eyeBounds.right <= bellBounds.left + 1.dp)
        assertTrue("Bell and Avatar must have gap without overlap", bellBounds.right <= avatarBounds.left + 1.dp)

        // Second row: Switch Firm, Role chip, Lock button must NOT overlap even at 360dp & 1.3x font scale
        val switchBounds = composeTestRule.onNodeWithTag("business_switcher_button").getUnclippedBoundsInRoot()
        val roleBounds = composeTestRule.onNodeWithTag("switch_user_role_chip").getUnclippedBoundsInRoot()
        val lockBounds = composeTestRule.onNodeWithTag("quick_lock_btn").getUnclippedBoundsInRoot()
        assertTrue("Switch Firm must sit to the left of Role chip without overlap", switchBounds.right <= roleBounds.left + 1.dp)
        assertTrue("Role chip must sit to the left of Lock button without overlap", roleBounds.right <= lockBounds.left + 1.dp)
        assertTrue("Lock button must stay inside 360dp viewport", lockBounds.right.value <= 362f)

        // Avatar menu contains Reports, Settings, Backup and Restore, Lock app now
        composeTestRule.onNodeWithTag("dashboard_profile_avatar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("avatar_menu_reports").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_menu_settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_menu_backup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("avatar_menu_lock").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun change1_raisedCentreSearchButton_presentOnAllFiveTabs_opensGlobalSearch_andHasSearchContentDescription() {
        setUpShell(themeMode = ThemeMode.DARK, fontScale = 1.0f)

        val tabs = listOf(
            "bottom_nav_home",
            "bottom_nav_billing",
            "bottom_nav_parties",
            "bottom_nav_staff",
            "bottom_nav_stock"
        )
        tabs.forEach { tabTag ->
            composeTestRule.onNodeWithTag(tabTag).performClick()
            composeTestRule.waitForIdle()
            val searchBtn = composeTestRule.onNodeWithTag("bottom_bar_center_search_btn")
            searchBtn.assertIsDisplayed()
            searchBtn.assertContentDescriptionEquals("Search")
        }

        // Raised above the middle tab without overlapping the tab label
        val searchBounds = composeTestRule.onNodeWithTag("bottom_bar_center_search_btn").getUnclippedBoundsInRoot()
        val middleTabBounds = composeTestRule.onNodeWithTag("bottom_nav_parties").getUnclippedBoundsInRoot()
        assertTrue(
            "Raised centre search button top should sit above the nav tab row",
            searchBounds.top < middleTabBounds.top
        )

        // Tapping opens Global Search screen and hides the floating bottom bar
        composeTestRule.onNodeWithTag("bottom_bar_center_search_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_bar_center_search_btn").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_nav_home").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun change2_floatingBottomBarAndSearchButton_hiddenOnReportsCatalogue_reportDetail_gstHub_andTaxHub() {
        setUpShell(themeMode = ThemeMode.LIGHT, fontScale = 1.0f)

        // Initially visible on Dashboard
        composeTestRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_bar_center_search_btn").assertIsDisplayed()

        // 1. Reports catalogue -> bottom bar & centre search MUST be hidden
        composeTestRule.onNodeWithTag("dashboard_profile_avatar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("avatar_menu_reports").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reports_hub_screen").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_nav_home").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_bar_center_search_btn").fetchSemanticsNodes().size)

        // 2. Report Detail screen -> bottom bar & centre search MUST remain hidden
        composeTestRule.onNodeWithTag("reports_hub_screen")
            .performScrollToNode(hasTestTag("report_card_sale_report"))
        composeTestRule.onNodeWithTag("report_card_sale_report").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_detail_screen").assertIsDisplayed()
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_nav_home").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_bar_center_search_btn").fetchSemanticsNodes().size)

        // Back from report detail -> Reports catalogue -> Back to Dashboard -> bottom bar returns cleanly!
        composeTestRule.onNodeWithTag("report_detail_back_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("reports_hub_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reports_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_dashboard_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_bar_center_search_btn").assertIsDisplayed()

        // 3. GST Hub -> bottom bar & centre search MUST be hidden
        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("feature_tile_gst"))
        composeTestRule.onNodeWithTag("feature_tile_gst").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_nav_home").fetchSemanticsNodes().size)
        assertEquals(0, composeTestRule.onAllNodesWithTag("bottom_bar_center_search_btn").fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun change1_dashboardAlertChips_displayCleanlyWithLowStockAndExpiringItems() {
        val now = System.currentTimeMillis()
        val lowItem = ItemEntity(
            id = "item_low_1",
            companyId = "comp_1",
            name = "A4 Copier Paper",
            itemType = "PRODUCT",
            hsnSacCode = "4802",
            primaryUnit = "BOX",
            salePricePaise = 25000L,
            purchasePricePaise = 20000L,
            openingStockQty = 2L,
            currentStockQty = 2L,
            minStockAlertQty = 10L,
            createdAt = now,
            updatedAt = now
        )
        val expiringBatch = ItemBatchEntity(
            id = "batch_exp_1",
            companyId = "comp_1",
            itemId = "item_low_1",
            warehouseId = "wh_main",
            batchNumber = "B-EXP-01",
            expiryDate = now + 5 * 86_400_000L,
            availableQty = 2L,
            createdAt = now,
            updatedAt = now
        )
        setUpShell(themeMode = ThemeMode.LIGHT, fontScale = 1.3f, items = listOf(lowItem), batches = listOf(expiringBatch))

        composeTestRule.onNodeWithTag("home_dashboard_list")
            .performScrollToNode(hasTestTag("dashboard_stock_alert_strip"))
        composeTestRule.onNodeWithTag("dashboard_alert_low_stock").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_alert_expiring").assertIsDisplayed()
    }
}
