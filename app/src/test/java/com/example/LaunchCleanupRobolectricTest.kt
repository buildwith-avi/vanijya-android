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
import com.example.core.database.AppPreferencesState
import com.example.core.database.CompanyEntity
import com.example.core.database.CoreRepository
import com.example.core.database.PartyEntity
import com.example.core.database.ThemeMode
import com.example.core.database.VanijyaDatabase
import com.example.core.designsystem.RingChart
import com.example.core.diagnostics.DraftPersistenceStore
import com.example.core.model.BusinessInsightsEngine
import com.example.core.model.Money
import com.example.core.navigation.VanijyaMainShell
import com.example.core.pdf.ReportPdfDocumentSpec
import com.example.core.security.KeystoreSqlCipherManager
import com.example.core.security.VaultKeystoreException
import com.example.feature.onboarding.OnboardingFlowStage
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.reports.BusinessInsightsCard
import com.example.feature.security.StartupDbRecoveryScreen
import com.example.feature.settings.VbkRestoreUiState
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
import java.io.FileOutputStream

/**
 * End-to-end launch clean-up verification suite:
 * - Source-tree guard ensuring zero sample seeders / dummy businesses in app/src/main
 * - Brand-new install empty DB & Welcome routing
 * - Atomic idempotent company registration (double-tap safe, 1 company + 1 owner user, clean defaults only)
 * - Process-death draft recovery during Onboarding (without persisting PIN)
 * - Empty-data rendering across all 5 tabs, Business Insights tip, RingChart 0%, Getting Started card
 * - Reset App full wipe + clean second registration
 * - Keystore failure -> typed VaultKeystoreException + StartupDbRecoveryScreen
 * - Light, Dark, and AMOLED screenshots at 360dp / 1.3x font scale in docs/screenshots/launch_clean/
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LaunchCleanupRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private lateinit var repository: CoreRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        KeystoreSqlCipherManager.testKeystoreFailureOverride = null
        DraftPersistenceStore.clearDraft(context, "onboarding_setup_draft_v1")
        context.getSharedPreferences("vanijya_app_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CoreRepository(
            coreDao = db.coreDao(),
            context = context,
            step2Dao = db.step2Dao(),
            step3ADao = db.step3ADao(),
            step5ADao = db.step5ADao(),
            step5BDao = db.step5BDao(),
            step6ADao = db.step6ADao(),
            step6BDao = db.step6BDao(),
            step7A1Dao = db.step7A1Dao(),
            step7A2Dao = db.step7A2Dao(),
            step7B1Dao = db.step7B1Dao(),
            step7B2Dao = db.step7B2Dao(),
            step7B3Dao = db.step7B3Dao(),
            step8ADao = db.step8ADao(),
            step9BDao = db.step9BDao(),
            database = db
        )
    }

    @After
    fun tearDown() {
        KeystoreSqlCipherManager.testKeystoreFailureOverride = null
        db.close()
    }

    private fun saveScreenshot(view: View?, name: String) {
        assertNotNull("Host view for $name must not be null", view)
        val w = view!!.width.coerceAtLeast(360)
        val h = view.height.coerceAtLeast(780)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        composeTestRule.runOnUiThread { view.draw(canvas) }

        val cacheDir = File(context.cacheDir, "screenshots_launch_clean").apply { mkdirs() }
        val cacheFile = File(cacheDir, "$name.png")
        FileOutputStream(cacheFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }

        runCatching {
            val docsDir = if (File("..").resolve("docs").exists()) {
                File("..").resolve("docs/screenshots/launch_clean")
            } else {
                File("docs/screenshots/launch_clean")
            }.apply { mkdirs() }
            FileOutputStream(File(docsDir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
        }
        bmp.recycle()
        assertTrue("Screenshot $name must exist and be non-empty", cacheFile.exists() && cacheFile.length() > 512L)
    }

    @Test
    fun sourceTreeGuard_noSampleSeedersOrDummyBusinessNamesInMain() {
        val mainDir = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.exists() }
        assertNotNull("app/src/main directory must be locatable", mainDir)

        val forbidden = listOf(
            "SampleBusinessSeeder",
            "SAMPLE_COMPANY_ID",
            "Load sample business",
            "Try With Sample Business",
            "Shree Ganesh",
            "A.K. Enterprises",
            "Mehta Kirana",
            "ganeshtraders@"
        )
        val violations = mutableListOf<String>()
        mainDir!!.walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java", "xml") }
            .forEach { file ->
                val text = file.readText()
                forbidden.forEach { token ->
                    if (text.contains(token)) {
                        violations += "${file.relativeTo(mainDir)}: $token"
                    }
                }
            }
        assertTrue("Found forbidden sample/dummy tokens in src/main: $violations", violations.isEmpty())

        val assetsDir = File(mainDir, "assets")
        if (assetsDir.exists()) {
            val dataAssets = assetsDir.walkTopDown()
                .filter { it.isFile && it.extension.lowercase() in setOf("csv", "json", "db") }
                .map { it.name }
                .toList()
            assertEquals("Only bundled HSN reference CSV should exist in assets", listOf("hsn_sac_directory.csv"), dataAssets)
        }
    }

    @Test
    fun freshInstallDatabase_starts100PercentEmpty_andRoutesToWelcome() = runBlocking {
        assertTrue("Brand-new DB must have 0 companies", repository.observeCompanies().first().isEmpty())
        assertFalse("Fresh install must have onboardingCompleted == false", repository.appPrefs.value.onboardingCompleted)
        assertEquals("", repository.appPrefs.value.activeCompanyId)

        // Check zero operational rows across every key domain table
        val sqlDb = db.openHelper.readableDatabase
        listOf(
            "company", "app_user", "party", "item", "txn", "payment",
            "bank_account", "cash_entry", "employee", "expense",
            "audit_log", "backup_log", "recent_search"
        ).forEach { table ->
            val count = sqlDb.query("SELECT COUNT(*) FROM `$table`").use { c ->
                if (c.moveToFirst()) c.getLong(0) else -1L
            }
            assertEquals("Fresh install table '$table' must have 0 rows", 0L, count)
        }
    }

    @Test
    fun idempotentAtomicRegistration_doubleTapCreatesExactlyOneCompanyAndOneOwnerUser() = runBlocking {
        // Blank business name must be rejected cleanly
        var blankRejected = false
        try {
            repository.createBusinessWithDefaults(
                businessName = "   ",
                legalName = "",
                address = "",
                phone = "",
                email = "",
                gstin = "",
                pan = "",
                stateCode = "27",
                stateName = "Maharashtra",
                businessType = "Retail",
                gstMode = "REGULAR_GST",
                fyStartMonth = 4,
                upiId = "",
                bankName = "",
                bankAccountNo = "",
                bankIfsc = "",
                logoUri = "",
                signatureUri = "",
                ownerPin = "",
                biometricEnabled = false,
                appLockEnabled = false,
                languageCode = "en",
                setupOperationId = "op_blank"
            )
        } catch (_: IllegalArgumentException) {
            blankRejected = true
        }
        assertTrue("Blank business name must be rejected", blankRejected)

        // Rapid double-tap with identical setupOperationId creates EXACTLY 1 company & 1 owner user
        val opId = "setup_op_double_tap_1"
        val results = listOf(
            async {
                repository.createBusinessWithDefaults(
                    businessName = "Kiran Hardware",
                    legalName = "Kiran Hardware",
                    address = "Station Road, Nashik",
                    phone = "",
                    email = "",
                    gstin = "",
                    pan = "",
                    stateCode = "27",
                    stateName = "Maharashtra",
                    businessType = "Retail",
                    gstMode = "REGULAR_GST",
                    fyStartMonth = 4,
                    upiId = "",
                    bankName = "",
                    bankAccountNo = "",
                    bankIfsc = "",
                    logoUri = "",
                    signatureUri = "",
                    ownerPin = "654321",
                    biometricEnabled = false,
                    appLockEnabled = true,
                    languageCode = "en",
                    setupOperationId = opId
                )
            },
            async {
                repository.createBusinessWithDefaults(
                    businessName = "Kiran Hardware",
                    legalName = "Kiran Hardware",
                    address = "Station Road, Nashik",
                    phone = "",
                    email = "",
                    gstin = "",
                    pan = "",
                    stateCode = "27",
                    stateName = "Maharashtra",
                    businessType = "Retail",
                    gstMode = "REGULAR_GST",
                    fyStartMonth = 4,
                    upiId = "",
                    bankName = "",
                    bankAccountNo = "",
                    bankIfsc = "",
                    logoUri = "",
                    signatureUri = "",
                    ownerPin = "654321",
                    biometricEnabled = false,
                    appLockEnabled = true,
                    languageCode = "en",
                    setupOperationId = opId
                )
            }
        ).awaitAll()

        assertEquals("Both concurrent setup calls must resolve to the same company ID", results[0].id, results[1].id)
        val companies = repository.observeCompanies().first()
        assertEquals("Double-tap must create exactly 1 company", 1, companies.size)
        val cid = companies.first().id

        val users = repository.observeUsers(cid).first()
        assertEquals("Fresh company must have exactly 1 user (Owner only, zero dummy staff users)", 1, users.size)
        assertEquals("OWNER", users.first().role)

        // Zero dummy operational records
        assertTrue(repository.observeParties(cid).first().isEmpty())
        assertTrue(repository.observeItems(cid).first().isEmpty())
        assertTrue(repository.observeTransactions(cid).first().isEmpty())
        assertTrue(repository.observePayments(cid).first().isEmpty())
        assertTrue(repository.observeBankAccounts(cid).first().isEmpty())
        assertTrue(repository.observeCashEntries(cid).first().isEmpty())
        assertTrue(repository.observeEmployees(cid).first().isEmpty())
        assertTrue(repository.observeExpenses(cid).first().isEmpty())

        // Legitimate reference defaults ARE created
        assertTrue("Tax slabs must exist", repository.observeTaxRates(cid).first().isNotEmpty())
        assertTrue("Units must exist", repository.observeItemUnits(cid).first().isNotEmpty())
        assertTrue("Unit conversions must exist", repository.observeUnitConversions(cid).first().isNotEmpty())
        assertTrue("Default expense categories must exist", repository.observeExpenseCategories(cid).first().size >= 16)
        assertTrue("Number series must start at 1", repository.observeNumberSeries(cid).first().all { it.nextNumber == 1L })
        val payrollSetting = repository.observePayrollSettings(cid).first().firstOrNull()
        assertNotNull("Default payroll settings must exist", payrollSetting)
        assertFalse("PF must default OFF", payrollSetting!!.pfEnabled)
        assertFalse("ESI must default OFF", payrollSetting.esiEnabled)
        assertFalse("PT must default OFF", payrollSetting.ptEnabled)
    }

    @Test
    fun onboardingProcessDeathRecovery_restoresDraftStepAndName_withoutPersistingPin() {
        val draftJson = JSONObject().apply {
            put("stage", OnboardingFlowStage.SETUP_STEPS.name)
            put("currentStep", 1)
            put("businessName", "Sunrise Stationers")
            put("stateCode", "27")
            put("stateName", "Maharashtra")
        }.toString()
        DraftPersistenceStore.saveDraft(context, "onboarding_setup_draft_v1", draftJson)

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                OnboardingScreen(
                    onCompleteOnboarding = {},
                    onLanguageSelected = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        // Restored directly to Step 2 (index 1: Business details) with entered name intact
        composeTestRule.onNodeWithText("Sunrise Stationers").assertIsDisplayed()
        // Verify plaintext PIN is never stored in draft JSON
        val stored = DraftPersistenceStore.loadDraft(context, "onboarding_setup_draft_v1").orEmpty()
        assertFalse("Plaintext PIN must never be saved to onboarding draft", stored.contains("ownerPin"))
    }

    @Test
    fun emptyDataPass_insightsRingChartReportsAndGettingStarted() {
        // 1. BusinessInsightsEngine returns empty list on zero business data
        val emptyInsights = BusinessInsightsEngine.computeInsights(
            transactions = emptyList(),
            txnLines = emptyList(),
            items = emptyList(),
            parties = emptyList(),
            expenses = emptyList()
        )
        assertTrue("Empty business must produce 0 fake insights", emptyInsights.isEmpty())

        // 2. Default ReportPdfDocumentSpec empty message is "No data for this period."
        val spec = ReportPdfDocumentSpec(reportId = "sales_register", title = "Sales Register", periodLabel = "This Month")
        assertEquals("No data for this period.", spec.emptyMessage)

        // 3. BusinessInsightsCard renders getting-started tip & RingChart shows 0% (never 55%)
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                androidx.compose.foundation.layout.Column {
                    RingChart(cashAmount = Money(0L), bankAmount = Money(0L))
                    BusinessInsightsCard(insights = emptyList(), onOpenReport = {})
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("0%").assertIsDisplayed()
        composeTestRule.onNodeWithTag("business_insights_empty_tip").assertIsDisplayed()
    }

    @Test
    fun resetApp_wipesAllDataAndPrefs_andSecondFreshSetupWorksCleanly() = runBlocking {
        val firstCompany = repository.createBusinessWithDefaults(
            businessName = "First Firm",
            legalName = "First Firm",
            address = "Pune",
            phone = "",
            email = "",
            gstin = "",
            pan = "",
            stateCode = "27",
            stateName = "Maharashtra",
            businessType = "Retail",
            gstMode = "REGULAR_GST",
            fyStartMonth = 4,
            upiId = "",
            bankName = "",
            bankAccountNo = "",
            bankIfsc = "",
            logoUri = "",
            signatureUri = "",
            ownerPin = "112233",
            biometricEnabled = false,
            appLockEnabled = true,
            languageCode = "en",
            setupOperationId = "first_setup_op"
        )
        repository.savePartyWithDetails(
            PartyEntity(
                id = "p1",
                companyId = firstCompany.id,
                name = "Customer One",
                partyType = "CUSTOMER",
                createdAt = 1L,
                updatedAt = 1L
            ),
            emptyList(),
            emptyList()
        )
        DraftPersistenceStore.saveDraft(context, "onboarding_setup_draft_v1", """{"businessName":"Leftover"}""")

        // Perform full Reset App
        repository.resetEntireApp()

        assertTrue("All companies must be wiped after Reset App", repository.observeCompanies().first().isEmpty())
        assertFalse("onboardingCompleted must reset to false", repository.appPrefs.value.onboardingCompleted)
        assertEquals("", repository.appPrefs.value.activeCompanyId)
        assertEquals(null, DraftPersistenceStore.loadDraft(context, "onboarding_setup_draft_v1"))

        // Second fresh setup must work identically to a brand-new install
        val secondCompany = repository.createBusinessWithDefaults(
            businessName = "Second Fresh Firm",
            legalName = "Second Fresh Firm",
            address = "Jaipur",
            phone = "",
            email = "",
            gstin = "",
            pan = "",
            stateCode = "08",
            stateName = "Rajasthan",
            businessType = "Services",
            gstMode = "NON_GST",
            fyStartMonth = 4,
            upiId = "",
            bankName = "",
            bankAccountNo = "",
            bankIfsc = "",
            logoUri = "",
            signatureUri = "",
            ownerPin = "",
            biometricEnabled = false,
            appLockEnabled = false,
            languageCode = "hi",
            setupOperationId = "second_setup_op"
        )
        assertEquals(1, repository.observeCompanies().first().size)
        assertEquals("Second Fresh Firm", secondCompany.businessName)
        assertTrue(repository.observeParties(secondCompany.id).first().isEmpty())
    }

    @Test
    fun keystoreFailure_throwsTypedVaultKeystoreException_andRecoveryScreenRenders() {
        KeystoreSqlCipherManager.testKeystoreFailureOverride = RuntimeException("Simulated Keystore outage")
        var caughtVaultException = false
        try {
            KeystoreSqlCipherManager.getOrCreateDatabasePassphrase(context)
        } catch (_: VaultKeystoreException) {
            caughtVaultException = true
        } finally {
            KeystoreSqlCipherManager.testKeystoreFailureOverride = null
        }
        assertTrue("Keystore failure must raise VaultKeystoreException", caughtVaultException)

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.DARK) {
                StartupDbRecoveryScreen(
                    errorSummary = "Secure storage key could not be accessed.",
                    restoreState = VbkRestoreUiState(),
                    onPickRestoreUri = { _, _, _ -> },
                    onSubmitRestorePassword = {},
                    onExecuteRestore = {},
                    onCompletePostRestorePinSetup = { _, _, _ -> },
                    onDismissRestoreFlow = {},
                    onRetryStartupCheck = {},
                    onConfirmResetVault = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("startup_recovery_restore_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("startup_recovery_retry_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("startup_recovery_reset_btn").assertIsDisplayed()
    }

    @Test
    fun captureLaunchCleanScreenshots_welcomeAndAllFiveTabs_lightDarkAmoled_360dp_1_3x() {
        var hostView: View? = null
        var stageMode by mutableStateOf("WELCOME")
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        val cleanCompany = CompanyEntity(
            id = "clean_firm_1",
            companyId = "clean_firm_1",
            businessName = "My Business",
            legalName = "My Business",
            gstMode = "REGULAR_GST",
            stateCode = "27",
            stateName = "Maharashtra",
            createdAt = 1L,
            updatedAt = 1L
        )

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = activeTheme) {
                    if (stageMode == "WELCOME") {
                        OnboardingScreen(
                            onCompleteOnboarding = {},
                            onLanguageSelected = {},
                            initialStage = OnboardingFlowStage.WELCOME
                        )
                    } else if (stageMode == "SETUP_STEP_1") {
                        OnboardingScreen(
                            onCompleteOnboarding = {},
                            onLanguageSelected = {},
                            initialStage = OnboardingFlowStage.SETUP_STEPS,
                            initialStep = 1
                        )
                    } else {
                        VanijyaMainShell(
                            prefs = AppPreferencesState(
                                onboardingCompleted = true,
                                activeCompanyId = cleanCompany.id,
                                activeUserName = "Owner",
                                themeMode = activeTheme,
                                appLockEnabled = false,
                                appLockTipDismissed = true,
                                gettingStartedDismissed = false
                            ),
                            companies = listOf(cleanCompany),
                            activeCompany = cleanCompany,
                            users = emptyList(),
                            taxRates = emptyList(),
                            rolePermissions = emptyList(),
                            hsnMasterList = emptyList(),
                            recentAuditLogs = emptyList(),
                            onToggleHideAmounts = {},
                            onLockNow = {},
                            onSwitchCompany = {},
                            onCreateAdditionalCompany = { _, _ -> },
                            onSwitchUserByPin = { _, cb -> cb(true, "") },
                            onSaveBusinessProfile = {},
                            onSaveInvoiceSettings = { _, _, _ -> },
                            onUpdateRoundingMode = {},
                            onUpdateDecimals = {},
                            onUpdateDateFormat = {},
                            onUpdateShowVanijyaPdfFooter = {},
                            onUpdatePdfPrintSettings = {},
                            onUpdateStockCostingMethod = {},
                            onUpdateTheme = {},
                            onUpdateReduceGlassEffects = {},
                            onUpdateLanguage = {},
                            onUpdateAutoLock = {},
                            onSetAppLockEnabled = {},
                            onCreatePinAndEnableAppLock = { _, _, cb -> cb(true, "") },
                            onDismissAppLockTip = {},
                            onUpdateHideAmounts = {},
                            onUpdateBlockScreenshots = {},
                            onUpdateBiometricEnabled = {},
                            onChangePin = { _, _, cb -> cb(true, "") },
                            onAddLocalUser = { _, _, _, cb -> cb(true, "") },
                            onUpdateTaxRate = {},
                            onUpdateRolePermission = {},
                            onVerifyPin = { _, cb -> cb(true) },
                            onVerifyPinAndResetApp = { _, cb -> cb(true) },
                            onBiometricResetApp = {}
                        )
                    }
                }
            }
        }

        // 1. Welcome & Setup Step 1 (Light 360dp 1.3x)
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "01_welcome_light_360dp_1_3x")

        stageMode = "SETUP_STEP_1"
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "02_setup_business_light_360dp_1_3x")

        // 2. Empty Dashboard across Light, Dark, AMOLED + Getting Started card check
        stageMode = "SHELL"
        activeTheme = ThemeMode.LIGHT
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_getting_started_card").assertIsDisplayed()
        saveScreenshot(hostView, "03_dashboard_empty_light_360dp_1_3x")

        // Navigate across all 4 remaining main tabs with zero data in Light theme
        composeTestRule.onNodeWithTag("bottom_nav_billing").performClick()
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "04_billing_empty_light_360dp_1_3x")

        composeTestRule.onNodeWithTag("bottom_nav_parties").performClick()
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "05_parties_empty_light_360dp_1_3x")

        composeTestRule.onNodeWithTag("bottom_nav_staff").performClick()
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "06_staff_empty_light_360dp_1_3x")

        composeTestRule.onNodeWithTag("bottom_nav_stock").performClick()
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "07_stock_empty_light_360dp_1_3x")

        // Back to Dashboard in Dark & AMOLED
        composeTestRule.onNodeWithTag("bottom_nav_home").performClick()
        activeTheme = ThemeMode.DARK
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "08_dashboard_empty_dark_360dp_1_3x")

        activeTheme = ThemeMode.AMOLED
        composeTestRule.waitForIdle()
        saveScreenshot(hostView, "09_dashboard_empty_amoled_360dp_1_3x")
    }
}
