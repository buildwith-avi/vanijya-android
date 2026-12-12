package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemEntity
import com.example.core.database.TaxRateEntity
import com.example.core.database.ThemeMode
import com.example.core.navigation.VanijyaMainShell
import com.example.feature.items.ItemsFoundationScreen
import com.example.feature.items.ItemsScreenData
import com.example.feature.settings.CompanyCard
import com.example.feature.settings.SettingsDestination
import com.example.feature.settings.SettingsScreen
import com.example.ui.theme.VanijyaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FourChangesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun fullCompany(): CompanyEntity = CompanyEntity(
        id = "comp_1",
        companyId = "comp_1",
        businessName = "Shree Ganesh Traders",
        legalName = "Shree Ganesh Traders Pvt Ltd",
        ownerName = "Ramesh Sharma",
        gstin = "27AABCS1429B1Z5",
        pan = "AABCS1429B",
        stateCode = "27",
        stateName = "Maharashtra",
        address = "42 Market Yard, Pune",
        phone = "+91 98765 43210",
        email = "accounts@shreeganesh.in",
        gstMode = "REGULAR",
        upiId = "shreeganesh@upi",
        bankName = "HDFC Bank",
        bankAccountNo = "50200011223344",
        bankIfsc = "HDFC0001234",
        logoUri = "",
        signatureUri = "",
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L
    )

    private fun sampleItems(): List<ItemEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            ItemEntity(
                id = "item_normal",
                companyId = "comp_1",
                itemType = "PRODUCT",
                name = "Royal Basmati Rice 25kg",
                itemCode = "SKU-RICE-25",
                hsnSacCode = "1006",
                categoryName = "Kirana & Staples",
                brand = "Royal Harvest",
                primaryUnit = "BAG",
                salePricePaise = 2_450_00L,
                purchasePricePaise = 2_100_00L,
                taxRateBps = 500,
                openingStockQty = 40L,
                currentStockQty = 40L,
                minStockAlertQty = 10L,
                warehouseName = "Main Godown",
                createdAt = now,
                updatedAt = now
            ),
            ItemEntity(
                id = "item_low",
                companyId = "comp_1",
                itemType = "PRODUCT",
                name = "Cold Pressed Mustard Oil 1L",
                itemCode = "SKU-OIL-1L",
                hsnSacCode = "1514",
                categoryName = "Edible Oils",
                brand = "Kisan Pure",
                primaryUnit = "PCS",
                salePricePaise = 195_00L,
                purchasePricePaise = 160_00L,
                taxRateBps = 500,
                openingStockQty = 4L,
                currentStockQty = 4L,
                minStockAlertQty = 10L,
                warehouseName = "Main Godown",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun sampleExpiringBatch(): List<ItemBatchEntity> {
        val now = System.currentTimeMillis()
        return listOf(
            ItemBatchEntity(
                id = "batch_exp_1",
                companyId = "comp_1",
                itemId = "item_low",
                itemName = "Cold Pressed Mustard Oil 1L",
                batchNumber = "B-2026-09",
                mfgDate = now - 60L * 86_400_000L,
                expiryDate = now + 10L * 86_400_000L,
                availableQty = 4L,
                purchasePricePaise = 160_00L,
                mrpPaise = 210_00L,
                warehouseId = "wh_1",
                warehouseName = "Main Godown",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    private fun sampleUsers(): List<AppUserEntity> = listOf(
        AppUserEntity(
            id = "user_1",
            companyId = "comp_1",
            fullName = "Ramesh Sharma",
            role = "OWNER",
            pinHash = "hash",
            pinSalt = "salt",
            isActive = true,
            createdAt = 1_700_000_000_000L,
            updatedAt = 1_700_000_000_000L
        )
    )

    private fun sampleTaxRates(): List<TaxRateEntity> = listOf(
        TaxRateEntity("tax_5", "comp_1", "GST 5%", 500, 250, 250, 500, 0, true, 1_700_000_000_000L, 1_700_000_000_000L),
        TaxRateEntity("tax_18", "comp_1", "GST 18%", 1800, 900, 900, 1800, 0, true, 1_700_000_000_000L, 1_700_000_000_000L)
    )

    // =========================================================================
    // TEST 1: Sharing Company Card creates 1080px PNG & launches Share Intent
    // =========================================================================
    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun companyCard_shareAsImage_createsHighResPngAndLaunchesShareIntent() {
        val company = fullCompany()
        val app = ApplicationProvider.getApplicationContext<Application>()

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    prefs = AppPreferencesState(activeUserId = "user_1", showVanijyaPdfFooter = true),
                    companies = listOf(company),
                    activeCompany = company,
                    users = sampleUsers(),
                    taxRates = sampleTaxRates(),
                    rolePermissions = emptyList(),
                    onBack = {},
                    onUpdateTheme = {},
                    onUpdateLanguage = {},
                    onSaveBusinessProfile = {},
                    onSaveInvoiceSettings = { _, _, _ -> },
                    onUpdateRoundingMode = {},
                    onUpdateDecimals = {},
                    onUpdateDateFormat = {},
                    onChangePin = { _, _, cb -> cb(true, "OK") },
                    onUpdateBiometricEnabled = {},
                    onUpdateAutoLock = {},
                    onUpdateHideAmounts = {},
                    onUpdateBlockScreenshots = {},
                    onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                    onUpdateRolePermission = {},
                    onUpdateTaxRate = {},
                    onSwitchCompany = {},
                    onCreateAdditionalCompany = { _, _ -> },
                    onVerifyPinAndResetApp = { _, cb -> cb(true) },
                    onBiometricResetApp = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // CompanyCard is shown first at the top of Settings, above Search field
        composeTestRule.onNodeWithTag("settings_company_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("company_card_owner_row", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("company_card_phone_row", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("company_card_email_row", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("company_card_gstin_row", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("company_card_gst_chip", useUnmergedTree = true).assertIsDisplayed()

        // Tap Share icon button -> Share sheet -> Share as image
        composeTestRule.onNodeWithTag("company_card_share_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("company_card_share_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("company_card_share_image").performClick()
        composeTestRule.waitForIdle()

        // Verify PNG was rendered at 1080px width
        val pngFile = File(File(app.cacheDir, "exports"), "vanijya_company_card.png")
        assertTrue("Company card PNG must exist", pngFile.exists())
        assertTrue("Company card PNG must be non-empty", pngFile.length() > 2000L)
        val decoded = BitmapFactory.decodeFile(pngFile.absolutePath)
        assertNotNull("Decoded PNG must not be null", decoded)
        assertEquals(1080, decoded.width)

        // Verify share chooser intent was launched with image/png
        val startedIntent = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull("Share chooser intent must be started", startedIntent)
        assertEquals(Intent.ACTION_CHOOSER, startedIntent.action)
        @Suppress("DEPRECATION")
        val targetIntent = startedIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull("Wrapped ACTION_SEND intent must exist", targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent!!.action)
        assertEquals("image/png", targetIntent.type)
    }

    // =========================================================================
    // TEST 2: Company Card hides empty lines & never shows address/PAN/bank
    // =========================================================================
    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun companyCard_hidesEmptyLines_andNeverShowsAddressPanOrBankDetails() {
        val sparseCompany = fullCompany().copy(
            ownerName = "",
            phone = "",
            email = "",
            gstin = "",
            address = "99 Secret Address Road",
            pan = "ZZZPP1234K",
            bankName = "ICICI Bank",
            bankAccountNo = "998877665544"
        )

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.DARK) {
                CompanyCard(
                    company = sparseCompany,
                    onCardClick = {},
                    onShareClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Empty lines are hidden and friendly "Add your details" prompt is shown
        composeTestRule.onNodeWithTag("company_card_name", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("company_card_owner_row", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("company_card_phone_row", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("company_card_email_row", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("company_card_gstin_row", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("company_card_add_details_prompt", useUnmergedTree = true).assertIsDisplayed()

        // Sensitive fields (address, PAN, bank) must never be shown
        composeTestRule.onNodeWithText("99 Secret Address Road", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("ZZZPP1234K", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("998877665544", substring = true).assertDoesNotExist()
    }

    // =========================================================================
    // TEST 3: Bottom quick action bar removed from Settings, preserved elsewhere
    // =========================================================================
    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun settings_removesFloatingBottomNavBar_whileMainTabsKeepIt() {
        val company = fullCompany()
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                VanijyaMainShell(
                    prefs = AppPreferencesState(onboardingCompleted = true, activeUserId = "user_1"),
                    companies = listOf(company),
                    activeCompany = company,
                    users = sampleUsers(),
                    taxRates = sampleTaxRates(),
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
        composeTestRule.waitForIdle()

        // On Dashboard, floating bottom navigation bar IS displayed
        composeTestRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed()

        // Navigate to Settings via Avatar menu -> floating bottom bar must be GONE
        composeTestRule.onNodeWithTag("dashboard_profile_avatar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("avatar_menu_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_company_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bottom_nav_home").assertDoesNotExist()
    }

    // =========================================================================
    // TEST 4: Neutral Snackbar colour across Light/Dark/AMOLED & live theme switch
    // =========================================================================
    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun unifiedSnackbar_usesNeutralInverseColors_andFollowsThemeSwitchImmediately() {
        val company = fullCompany()
        var observedInverseSurface = Color.Unspecified
        var observedInverseOnSurface = Color.Unspecified

        composeTestRule.setContent {
            var prefs by remember {
                mutableStateOf(AppPreferencesState(activeUserId = "user_1", themeMode = ThemeMode.LIGHT))
            }
            VanijyaTheme(themeMode = prefs.themeMode) {
                observedInverseSurface = MaterialTheme.colorScheme.inverseSurface
                observedInverseOnSurface = MaterialTheme.colorScheme.inverseOnSurface

                SettingsScreen(
                    prefs = prefs,
                    companies = listOf(company),
                    activeCompany = company,
                    users = sampleUsers(),
                    taxRates = sampleTaxRates(),
                    rolePermissions = emptyList(),
                    onBack = {},
                    onUpdateTheme = { prefs = prefs.copy(themeMode = it) },
                    onUpdateLanguage = {},
                    onSaveBusinessProfile = {},
                    onSaveInvoiceSettings = { _, _, _ -> },
                    onUpdateRoundingMode = {},
                    onUpdateDecimals = {},
                    onUpdateDateFormat = {},
                    onChangePin = { _, _, cb -> cb(true, "OK") },
                    onUpdateBiometricEnabled = {},
                    onUpdateAutoLock = {},
                    onUpdateHideAmounts = {},
                    onUpdateBlockScreenshots = {},
                    onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                    onUpdateRolePermission = {},
                    onUpdateTaxRate = {},
                    onSwitchCompany = {},
                    onCreateAdditionalCompany = { _, _ -> },
                    onVerifyPinAndResetApp = { _, cb -> cb(true) },
                    onBiometricResetApp = {},
                    initialDestination = SettingsDestination.APPEARANCE
                )
            }
        }
        composeTestRule.waitForIdle()
        // Light theme neutral dark slate inverseSurface
        assertEquals(Color(0xFF1F2430), observedInverseSurface)
        assertEquals(Color(0xFFF8FAFC), observedInverseOnSurface)

        // Switch to Dark -> neutral light slate inverseSurface + "Saved" snackbar visible
        composeTestRule.onNodeWithTag("settings_theme_dark").performClick()
        composeTestRule.waitForIdle()
        assertEquals(Color(0xFFF1F5F9), observedInverseSurface)
        assertEquals(Color(0xFF111827), observedInverseOnSurface)
        composeTestRule.onNodeWithTag("vanijya_snackbar_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Saved").assertIsDisplayed()

        // Switch immediately to AMOLED -> AMOLED neutral light inverseSurface updated live
        composeTestRule.onNodeWithTag("settings_theme_amoled").performClick()
        composeTestRule.waitForIdle()
        assertEquals(Color(0xFFE5E7EB), observedInverseSurface)
        assertEquals(Color(0xFF090D16), observedInverseOnSurface)
        composeTestRule.onNodeWithTag("vanijya_snackbar_card").assertIsDisplayed()
    }

    // =========================================================================
    // TEST 5: Stock status dropdown filters to low-stock & Clear all restores
    // =========================================================================
    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun stockStatusDropdown_filtersToLowStock_andClearAllRestores() {
        val items = sampleItems()
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                ItemsFoundationScreen(
                    data = ItemsScreenData(
                        activeCompany = fullCompany(),
                        itemsList = items,
                        batchesList = sampleExpiringBatch()
                    ),
                    hideAmounts = false,
                    decimals = 2
                )
            }
        }
        composeTestRule.waitForIdle()

        // 3 top-level tabs only (Items, Categories, Movements)
        composeTestRule.onNodeWithTag("items_segment_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("items_segment_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("items_segment_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("items_segment_3").assertDoesNotExist()

        // Both items initially visible
        composeTestRule.onNodeWithText("Royal Basmati Rice 25kg").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cold Pressed Mustard Oil 1L").assertIsDisplayed()

        // Open Stock status dropdown -> select Low stock
        composeTestRule.onNodeWithTag("stock_filter_status").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stock_filter_status_option_low_stock").performClick()
        composeTestRule.waitForIdle()

        // Active chip shows "Stock status: Low stock", only low-stock item visible
        composeTestRule.onNodeWithTag("stock_filter_status").assertTextContains("Stock status: Low stock")
        composeTestRule.onNodeWithText("Cold Pressed Mustard Oil 1L").assertIsDisplayed()
        composeTestRule.onNodeWithText("Royal Basmati Rice 25kg").assertDoesNotExist()

        // Tap Clear all -> both items restored
        composeTestRule.onNodeWithTag("stock_clear_all_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Royal Basmati Rice 25kg").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cold Pressed Mustard Oil 1L").assertIsDisplayed()
    }

    // =========================================================================
    // TEST 6: Deep-link from Dashboard / notification low-stock alert
    // =========================================================================
    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun deepLinkFromLowStockAlert_opensStockItemsWithLowStockPreSelected() {
        val company = fullCompany()
        val items = sampleItems()

        composeTestRule.setContent {
            var pendingRoute by remember { mutableStateOf<String?>("stock_low_stock") }
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                VanijyaMainShell(
                    prefs = AppPreferencesState(onboardingCompleted = true, activeUserId = "user_1"),
                    companies = listOf(company),
                    activeCompany = company,
                    users = sampleUsers(),
                    taxRates = sampleTaxRates(),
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
                    onBiometricResetApp = {},
                    items = items,
                    itemBatches = sampleExpiringBatch(),
                    initialAlertRoute = pendingRoute,
                    onConsumeInitialAlertRoute = { pendingRoute = null }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Stock Items tab opened with Stock status: Low stock pre-selected
        composeTestRule.onNodeWithTag("items_stock_hub_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("stock_filter_status").assertTextContains("Stock status: Low stock")
        composeTestRule.onNodeWithText("Cold Pressed Mustard Oil 1L").assertIsDisplayed()
        composeTestRule.onNodeWithText("Royal Basmati Rice 25kg").assertDoesNotExist()
    }

    // =========================================================================
    // TEST 7-9: Screenshot tests in Light, Dark, AMOLED at 1.3x font scale
    // =========================================================================
    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshots_settingsTop_inLightDarkAmoledAt1_3xFontScale() {
        val company = fullCompany()
        val modes = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED)
        val outDir = screenshotDir()
        var currentTheme by mutableStateOf(ThemeMode.LIGHT)
        var capturedView: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = currentTheme) {
                    capturedView = LocalView.current
                    SettingsScreen(
                        prefs = AppPreferencesState(activeUserId = "user_1", themeMode = currentTheme),
                        companies = listOf(company),
                        activeCompany = company,
                        users = sampleUsers(),
                        taxRates = sampleTaxRates(),
                        rolePermissions = emptyList(),
                        onBack = {},
                        onUpdateTheme = { currentTheme = it },
                        onUpdateLanguage = {},
                        onSaveBusinessProfile = {},
                        onSaveInvoiceSettings = { _, _, _ -> },
                        onUpdateRoundingMode = {},
                        onUpdateDecimals = {},
                        onUpdateDateFormat = {},
                        onChangePin = { _, _, cb -> cb(true, "OK") },
                        onUpdateBiometricEnabled = {},
                        onUpdateAutoLock = {},
                        onUpdateHideAmounts = {},
                        onUpdateBlockScreenshots = {},
                        onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                        onUpdateRolePermission = {},
                        onUpdateTaxRate = {},
                        onSwitchCompany = {},
                        onCreateAdditionalCompany = { _, _ -> },
                        onVerifyPinAndResetApp = { _, cb -> cb(true) },
                        onBiometricResetApp = {}
                    )
                }
            }
        }

        modes.forEach { mode ->
            currentTheme = mode
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("settings_company_card").assertIsDisplayed()
            composeTestRule.onNodeWithTag("settings_search_input").assertIsDisplayed()
            val png = captureViewToPng(capturedView!!, File(outDir, "settings_top_${mode.name.lowercase()}_1_3x.png"))
            assertTrue("PNG ${png.name} must exist and be non-empty", png.exists() && png.length() > 1000L)
        }
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshots_stockFilterRowAndFilterSheet_inLightDarkAmoledAt1_3xFontScale() {
        val company = fullCompany()
        val items = sampleItems()
        val batches = sampleExpiringBatch()
        val modes = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED)
        val outDir = screenshotDir()
        var currentTheme by mutableStateOf(ThemeMode.LIGHT)
        var capturedView: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = currentTheme) {
                    capturedView = LocalView.current
                    ItemsFoundationScreen(
                        data = ItemsScreenData(
                            activeCompany = company,
                            itemsList = items,
                            batchesList = batches
                        ),
                        hideAmounts = false,
                        decimals = 2
                    )
                }
            }
        }

        modes.forEach { mode ->
            currentTheme = mode
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("stock_filter_bar").assertIsDisplayed()
            val rowPng = captureViewToPng(capturedView!!, File(outDir, "stock_filter_row_${mode.name.lowercase()}_1_3x.png"))
            assertTrue("PNG ${rowPng.name} must be non-empty", rowPng.exists() && rowPng.length() > 1000L)

            // Open FilterSheet, capture, and close via Apply
            composeTestRule.onNodeWithTag("stock_open_sheet_btn").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("stock_filter_sheet").assertIsDisplayed()
            val sheetPng = captureViewToPng(capturedView!!, File(outDir, "stock_filter_sheet_${mode.name.lowercase()}_1_3x.png"))
            assertTrue("PNG ${sheetPng.name} must be non-empty", sheetPng.exists() && sheetPng.length() > 1000L)

            composeTestRule.onNodeWithTag("stock_sheet_apply_btn").performClick()
            composeTestRule.waitForIdle()
        }
    }

    private fun screenshotDir(): File {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        return File(ctx.cacheDir, "four_changes_screenshots").apply { mkdirs() }
    }

    private fun captureViewToPng(view: View, file: File): File {
        val w = view.width.coerceAtLeast(411)
        val h = view.height.coerceAtLeast(891)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        view.draw(canvas)
        FileOutputStream(file).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        return file
    }
}
