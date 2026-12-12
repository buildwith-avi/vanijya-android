package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.FirmDataSummary
import com.example.core.database.ThemeMode
import com.example.core.navigation.VanijyaMainShell
import com.example.core.pdf.ZoomablePdfPreviewScreen
import com.example.feature.reports.ReportsFoundationScreen
import com.example.feature.reports.ReportsScreenData
import com.example.feature.settings.FirmDeleteCautionSheet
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

/**
 * Screenshot & responsive layout verification suite at 360dp width and 1.3x font scale
 * across Light, Dark, and AMOLED themes for:
 * 1. Dashboard header + raised centre bottom-bar search
 * 2. Reports screen (no floating bottom bar)
 * 3. Signed Invoice PDF preview
 * 4. Firm Delete caution sheet
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FourChangesV2ScreenshotRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = "comp_ss",
        companyId = "comp_ss",
        businessName = "Shree Ganesh Enterprises",
        legalName = "Shree Ganesh Enterprises Pvt. Ltd.",
        gstin = "27AABCS1429B1Z5",
        stateCode = "27",
        stateName = "Maharashtra",
        signatoryName = "Ramesh Kulkarni",
        signatoryDesignation = "Partner",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun sampleOwner(): AppUserEntity = AppUserEntity(
        id = "user_1",
        companyId = "comp_ss",
        fullName = "Ramesh",
        role = "OWNER",
        pinHash = "",
        pinSalt = "",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun captureAndAssertViewScreenshot(view: View?, name: String) {
        assertTrue("Host view for $name must not be null", view != null)
        val w = view!!.width.coerceAtLeast(360)
        val h = view.height.coerceAtLeast(780)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        composeTestRule.runOnUiThread {
            view.draw(canvas)
        }
        val outDir = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "screenshots_4changes_v2").apply { mkdirs() }
        val outFile = File(outDir, "$name.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
        }
        bmp.recycle()
        assertTrue("Screenshot $name must be non-empty", outFile.exists() && outFile.length() > 512L)
    }

    @Test
    fun dashboardHeaderAndBottomSearch_rendersCleanlyInLightDarkAmoledAt360dpAnd1_3x() {
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = activeTheme) {
                    VanijyaMainShell(
                        prefs = AppPreferencesState(
                            onboardingCompleted = true,
                            activeCompanyId = "comp_ss",
                            activeUserId = "user_1",
                            themeMode = activeTheme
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

        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            composeTestRule.runOnUiThread { activeTheme = mode }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("dashboard_profile_avatar").assertIsDisplayed()
            composeTestRule.onNodeWithTag("bottom_bar_center_search_btn").assertIsDisplayed()
            captureAndAssertViewScreenshot(hostView, "dashboard_${mode.name.lowercase()}_360dp_1_3x")
        }
    }

    @Test
    fun reportsScreen_signedPdfPreview_andFirmDeleteCautionSheet_renderInLightDarkAmoledAt360dpAnd1_3x() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val company = sampleCompany()
        val dummyPdf = File(context.cacheDir, "signed_invoice_ss.pdf").apply {
            writeText("%PDF-1.4\n%%EOF")
        }
        val summary = FirmDataSummary(
            companyId = company.id,
            businessName = company.businessName,
            partiesCount = 15,
            itemsCount = 80,
            documentsCount = 42,
            paymentsCount = 29,
            storageBytes = 1_450_000L
        )

        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var activeScreen by mutableIntStateOf(0)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = activeTheme) {
                    when (activeScreen) {
                        0 -> ReportsFoundationScreen(
                            data = ReportsScreenData(activeCompany = company),
                            onBack = {}
                        )
                        1 -> ZoomablePdfPreviewScreen(
                            pdfFile = dummyPdf,
                            title = "INV/26-27/001",
                            subtitle = company.businessName,
                            onDismiss = {},
                            onShare = {},
                            onPrint = {},
                            showAddBrandingPrompt = true,
                            onOpenBrandingSetup = {}
                        )
                        else -> FirmDeleteCautionSheet(
                            company = company,
                            summary = summary,
                            hasPinLock = true,
                            biometricEnabled = false,
                            onBackupSingleFirm = { _, _, _, cb -> cb(true, "Saved") },
                            onVerifyPin = { _, cb -> cb(true) },
                            onBiometricVerify = { cb -> cb(true) },
                            onDismiss = {},
                            onConfirmDelete = {}
                        )
                    }
                }
            }
        }

        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            composeTestRule.runOnUiThread {
                activeTheme = mode
                activeScreen = 0
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("reports_hub_screen").assertIsDisplayed()
            captureAndAssertViewScreenshot(hostView, "reports_${mode.name.lowercase()}_360dp_1_3x")

            composeTestRule.runOnUiThread { activeScreen = 1 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("zoomable_pdf_preview_dialog").assertIsDisplayed()
            captureAndAssertViewScreenshot(hostView, "pdf_preview_${mode.name.lowercase()}_360dp_1_3x")

            composeTestRule.runOnUiThread { activeScreen = 2 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("firm_delete_caution_sheet").assertIsDisplayed()
            captureAndAssertViewScreenshot(hostView, "firm_delete_${mode.name.lowercase()}_360dp_1_3x")
        }
    }
}
