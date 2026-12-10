package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.TaxRateEntity
import com.example.core.database.ThemeMode
import com.example.core.pdf.PdfAccentColor
import com.example.feature.settings.SettingsDestination
import com.example.feature.settings.SettingsScreen
import com.example.ui.theme.VanijyaTheme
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
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsRedesignRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = "comp_1",
        companyId = "comp_1",
        businessName = "Shree Ganesh Traders",
        legalName = "Shree Ganesh Traders Pvt Ltd",
        gstin = "27AABCS1429B1Z5",
        pan = "AABCS1429B",
        stateCode = "27",
        stateName = "Maharashtra",
        address = "42 Market Yard, Pune",
        phone = "9876543210",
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
        TaxRateEntity("tax_0", "comp_1", "GST 0% (Exempt)", 0, 0, 0, 0, 0, true, 1_700_000_000_000L, 1_700_000_000_000L),
        TaxRateEntity("tax_5", "comp_1", "GST 5%", 500, 250, 250, 500, 0, true, 1_700_000_000_000L, 1_700_000_000_000L),
        TaxRateEntity("tax_12", "comp_1", "GST 12%", 1200, 600, 600, 1200, 0, true, 1_700_000_000_000L, 1_700_000_000_000L),
        TaxRateEntity("tax_18", "comp_1", "GST 18%", 1800, 900, 900, 1800, 0, true, 1_700_000_000_000L, 1_700_000_000_000L),
        TaxRateEntity("tax_28", "comp_1", "GST 28%", 2800, 1400, 1400, 2800, 0, true, 1_700_000_000_000L, 1_700_000_000_000L)
    )

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun searchTax_openTaxRates_addNewRate_appearsInList() {
        val company = sampleCompany()
        composeTestRule.setContent {
            var prefs by remember { mutableStateOf(AppPreferencesState(activeUserId = "user_1")) }
            var rates by remember { mutableStateOf(sampleTaxRates()) }

            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    prefs = prefs,
                    companies = listOf(company),
                    activeCompany = company,
                    users = sampleUsers(),
                    taxRates = rates,
                    rolePermissions = emptyList(),
                    onBack = {},
                    onUpdateTheme = { prefs = prefs.copy(themeMode = it) },
                    onUpdateLanguage = { prefs = prefs.copy(languageCode = it) },
                    onSaveBusinessProfile = {},
                    onSaveInvoiceSettings = { p, s, fy ->
                        prefs = prefs.copy(invoicePrefix = p, invoiceStartingNumber = s, fyStartMonth = fy)
                    },
                    onUpdateRoundingMode = { prefs = prefs.copy(roundingMode = it) },
                    onUpdateDecimals = { prefs = prefs.copy(decimalPlaces = it) },
                    onUpdateDateFormat = { prefs = prefs.copy(dateFormatPattern = it) },
                    onUpdatePdfPrintSettings = { transform ->
                        prefs = prefs.copy(pdfPrintSettings = transform(prefs.pdfPrintSettings))
                    },
                    onChangePin = { _, _, cb -> cb(true, "OK") },
                    onUpdateBiometricEnabled = { prefs = prefs.copy(biometricEnabled = it) },
                    onUpdateAutoLock = { prefs = prefs.copy(autoLockTimeout = it) },
                    onUpdateHideAmounts = { prefs = prefs.copy(hideAmounts = it) },
                    onUpdateBlockScreenshots = { prefs = prefs.copy(blockScreenshots = it) },
                    onAddLocalUser = { _, _, _, cb -> cb(true, "OK") },
                    onUpdateRolePermission = {},
                    onUpdateTaxRate = { updated ->
                        val exists = rates.any { it.id == updated.id }
                        rates = if (exists) {
                            rates.map { if (it.id == updated.id) updated else it }
                        } else {
                            rates + updated
                        }
                    },
                    onSwitchCompany = {},
                    onCreateAdditionalCompany = { _, _ -> },
                    onVerifyPinAndResetApp = { _, cb -> cb(true) },
                    onBiometricResetApp = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Search "tax" in main Settings search bar
        composeTestRule.onNodeWithTag("settings_search_input").performTextInput("tax")
        composeTestRule.waitForIdle()

        // 2. Tap Tax rates result
        composeTestRule.onNodeWithTag("settings_search_result_search_tax_rates").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_sub_tax_rates").assertIsDisplayed()

        // 3. Tap "Add rate" button (with Add icon, no leading "+")
        composeTestRule.onNodeWithTag("settings_add_tax_rate_btn").performClick()
        composeTestRule.waitForIdle()

        // 4. Fill in Rate (%) and Name in bottom sheet and Save
        composeTestRule.onNodeWithTag("tax_sheet_rate_input").performTextInput("14")
        composeTestRule.onNodeWithTag("tax_sheet_name_input").performTextInput("GST 14% Custom")
        composeTestRule.onNodeWithTag("tax_sheet_save_btn").performClick()
        composeTestRule.waitForIdle()

        // 5. Verify new rate appears in the Tax rates list
        composeTestRule.onNodeWithText("GST 14% Custom").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun changeInvoiceAccentColor_updatesTemplatesRowAndMainSummaryRow() {
        val company = sampleCompany()
        composeTestRule.setContent {
            var prefs by remember { mutableStateOf(AppPreferencesState(activeUserId = "user_1")) }

            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    prefs = prefs,
                    companies = listOf(company),
                    activeCompany = company,
                    users = sampleUsers(),
                    taxRates = sampleTaxRates(),
                    rolePermissions = emptyList(),
                    onBack = {},
                    onUpdateTheme = { prefs = prefs.copy(themeMode = it) },
                    onUpdateLanguage = { prefs = prefs.copy(languageCode = it) },
                    onSaveBusinessProfile = {},
                    onSaveInvoiceSettings = { _, _, _ -> },
                    onUpdateRoundingMode = {},
                    onUpdateDecimals = {},
                    onUpdateDateFormat = {},
                    onUpdatePdfPrintSettings = { transform ->
                        prefs = prefs.copy(pdfPrintSettings = transform(prefs.pdfPrintSettings))
                    },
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

        // Default accent is Indigo -> scroll to Invoice and print and open it
        composeTestRule.onNodeWithTag("settings_screen_list")
            .performScrollToNode(hasTestTag("settings_nav_invoice_print"))
        composeTestRule.onNodeWithText("Template: Classic GST, Indigo").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_nav_invoice_print").performClick()
        composeTestRule.waitForIdle()

        // Open Templates and colours
        composeTestRule.onNodeWithTag("settings_row_invoice_templates_colors").performClick()
        composeTestRule.waitForIdle()

        // Open Accent colour picker sheet & select Emerald
        composeTestRule.onNodeWithTag("settings_invoice_color_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_color_swatch_${PdfAccentColor.EMERALD.name.lowercase()}").performClick()
        composeTestRule.waitForIdle()

        // Summary on Templates and colours screen now shows Emerald
        composeTestRule.onNodeWithText("Classic GST • Emerald").assertIsDisplayed()

        // Navigate back to Invoice and print hub, then back to main Settings
        composeTestRule.onNodeWithTag("settings_sub_back_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Emerald • Classic GST").assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_sub_back_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_screen_list")
            .performScrollToNode(hasTestTag("settings_nav_invoice_print"))
        composeTestRule.onNodeWithText("Template: Classic GST, Emerald").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun numberingTextScreen_showsUnsavedBarOnlyWhenDirty_andPromptsDiscardOnBack() {
        val company = sampleCompany()
        composeTestRule.setContent {
            var prefs by remember { mutableStateOf(AppPreferencesState(activeUserId = "user_1")) }

            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(
                    prefs = prefs,
                    companies = listOf(company),
                    activeCompany = company,
                    users = sampleUsers(),
                    taxRates = sampleTaxRates(),
                    rolePermissions = emptyList(),
                    onBack = {},
                    onUpdateTheme = {},
                    onUpdateLanguage = {},
                    onSaveBusinessProfile = {},
                    onSaveInvoiceSettings = { p, s, fy ->
                        prefs = prefs.copy(invoicePrefix = p, invoiceStartingNumber = s, fyStartMonth = fy)
                    },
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
                    initialDestination = SettingsDestination.INVOICE_NUMBERING
                )
            }
        }
        composeTestRule.waitForIdle()

        // Unsaved bar is hidden initially
        composeTestRule.onNodeWithTag("settings_unsaved_bottom_bar").assertDoesNotExist()

        // Edit prefix -> unsaved bar appears with Save and Cancel
        composeTestRule.onNodeWithTag("settings_invoice_prefix_input").performTextClearance()
        composeTestRule.onNodeWithTag("settings_invoice_prefix_input").performTextInput("BILL/26/")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_unsaved_bottom_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_save_changes_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_cancel_changes_btn").assertIsDisplayed()

        // Back button prompts "Discard changes?"
        composeTestRule.onNodeWithTag("settings_sub_back_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Discard changes?").assertIsDisplayed()

        // Confirm discard returns to Invoice and print hub
        composeTestRule.onNodeWithTag("settings_discard_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_sub_invoice_print").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshotRender_mainAndThreeSubScreens_lightTheme_1_3xFontScale() {
        verifyThemeScreenshotsAtLargeFont(ThemeMode.LIGHT)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshotRender_mainAndThreeSubScreens_darkTheme_1_3xFontScale() {
        verifyThemeScreenshotsAtLargeFont(ThemeMode.DARK)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-mdpi")
    fun screenshotRender_mainAndThreeSubScreens_amoledTheme_1_3xFontScale() {
        verifyThemeScreenshotsAtLargeFont(ThemeMode.AMOLED)
    }

    private fun verifyThemeScreenshotsAtLargeFont(themeMode: ThemeMode) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val outDir = File(context.cacheDir, "settings_screenshots").apply { mkdirs() }
        val company = sampleCompany()
        var hostView: View? = null
        var destState by mutableStateOf<SettingsDestination?>(null)

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = themeMode) {
                    // Use key so switching test destinations renders fresh screen cleanly
                    androidx.compose.runtime.key(destState) {
                        SettingsScreen(
                            prefs = AppPreferencesState(themeMode = themeMode, activeUserId = "user_1"),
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
                            onBiometricResetApp = {},
                            initialDestination = destState
                        )
                    }
                }
            }
        }

        val screens: List<Pair<SettingsDestination?, String>> = listOf(
            null to "main_settings",
            SettingsDestination.INVOICE_PRINT_HUB to "invoice_print",
            SettingsDestination.TAX_RATES to "tax_rates",
            SettingsDestination.INVOICE_TEMPLATES_COLORS to "templates_colors"
        )

        screens.forEach { (dest, slug) ->
            destState = dest
            composeTestRule.waitForIdle()

            val expectedTag = when (dest) {
                null -> "settings_screen_list"
                SettingsDestination.INVOICE_PRINT_HUB -> "settings_sub_invoice_print"
                SettingsDestination.TAX_RATES -> "settings_sub_tax_rates"
                SettingsDestination.INVOICE_TEMPLATES_COLORS -> "settings_sub_templates_colors"
                else -> "settings_sub_screen"
            }
            composeTestRule.onNodeWithTag(expectedTag).assertIsDisplayed()

            val view = hostView!!
            assertTrue("Rendered view must have positive width", view.width > 0)
            assertTrue("Rendered view must have positive height", view.height > 0)

            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            composeTestRule.runOnUiThread {
                val canvas = Canvas(bitmap)
                view.draw(canvas)
            }
            val pngFile = File(outDir, "${slug}_${themeMode.name.lowercase()}_1_3x.png")
            FileOutputStream(pngFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, out)
            }
            bitmap.recycle()
            assertTrue("Screenshot PNG should be written and non-empty", pngFile.exists() && pngFile.length() > 500L)
        }
    }
}
