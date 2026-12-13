package com.example

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.CompanyEntity
import com.example.core.database.CoreRepository
import com.example.core.database.GstSettingEntity
import com.example.core.database.PartyAddressEntity
import com.example.core.database.PartyEntity
import com.example.core.database.RecurringTemplateEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.designsystem.StatePickerField
import com.example.core.diagnostics.DraftPersistenceStore
import com.example.core.model.GstDocumentInput
import com.example.core.model.Validators
import com.example.feature.onboarding.OnboardingFlowStage
import com.example.feature.onboarding.OnboardingFormData
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.parties.PartiesFoundationScreen
import com.example.feature.sales.BillingLaunchAction
import com.example.feature.sales.SalesFoundationScreen
import com.example.feature.sales.SalesScreenCallbacks
import com.example.feature.sales.SalesScreenConfig
import com.example.feature.sales.SalesScreenData
import com.example.feature.tax.Step7B2SettingsProps
import com.example.feature.tax.TaxDetailsSettingsScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.LightBackground
import com.example.ui.theme.ThemePreferenceMirror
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
import java.io.File

/**
 * Verifies the two launch fixes and cleared pre-selected business choices:
 * 1. State starts blank everywhere (zero "Maharashtra"/"27" pre-selections or silent fallbacks),
 *    reusable StatePicker searches by name/code, supports clear & Other Territory/Export,
 *    auto-fills from valid GSTIN, warns & blocks mismatch, requires state for GST/Composition,
 *    shows missing business state banner in Invoice Builder, and defaults blank-party POS to
 *    business state with hint.
 * 2. App starts in Light theme on first launch even when device is in system Dark Mode,
 *    persists user theme choice across restarts, and resets to Light on Reset App.
 * 3. User-identity/business choices (GST mode, business category, party type, tax constitution &
 *    nature of business) start unselected while sensible technical defaults remain.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-mdpi")
class BlankStateAndLightThemeRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private lateinit var repository: CoreRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        DraftPersistenceStore.clearDraft(context, "onboarding_setup_draft_v1")
        context.getSharedPreferences("vanijya_app_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ThemePreferenceMirror.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_UNSPECIFIED)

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
        runBlocking { repository.resetEntireApp() }
        context.getSharedPreferences("vanijya_app_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(ThemePreferenceMirror.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_UNSPECIFIED)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun validWestBengalGstin(): String {
        val base14 = "19AAACH7409R1Z"
        return base14 + Validators.computeGstinCheckDigit(base14)
    }

    @Test
    fun entityAndModelDefaults_startBlankForStateAndBusinessChoicesAndLightTheme() {
        val company = CompanyEntity(
            id = "c1",
            companyId = "c1",
            businessName = "Test Firm",
            createdAt = 1L,
            updatedAt = 1L
        )
        assertEquals("", company.stateCode)
        assertEquals("", company.stateName)
        assertEquals("", company.gstMode)
        assertEquals("", company.businessType)
        // Sensible technical defaults preserved
        assertEquals(4, company.fyStartMonth)

        val party = PartyEntity(
            id = "p1",
            companyId = "c1",
            name = "Buyer",
            createdAt = 1L,
            updatedAt = 1L
        )
        assertEquals("", party.stateCode)
        assertEquals("", party.stateName)

        val address = PartyAddressEntity(
            id = "a1",
            companyId = "c1",
            partyId = "p1",
            createdAt = 1L,
            updatedAt = 1L
        )
        assertEquals("", address.stateCode)
        assertEquals("", address.stateName)

        val txn = TxnEntity(
            id = "t1",
            companyId = "c1",
            docType = "TAX_INVOICE",
            docNumber = "INV-1",
            txnDate = 1L,
            createdAt = 1L,
            updatedAt = 1L
        )
        assertEquals("", txn.placeOfSupplyStateCode)
        assertEquals("", txn.placeOfSupplyStateName)

        val recurring = RecurringTemplateEntity(
            id = "r1",
            companyId = "c1",
            templateTitle = "Monthly",
            nextRunDate = 1L
        )
        assertEquals("", recurring.placeOfSupplyStateCode)
        assertEquals("", recurring.placeOfSupplyStateName)

        val gstSetting = GstSettingEntity(id = "g1", companyId = "c1", effectiveFromMs = 1L)
        assertEquals("", gstSetting.stateCode)
        assertEquals("", gstSetting.stateName)

        val onboarding = OnboardingFormData()
        assertEquals("", onboarding.stateCode)
        assertEquals("", onboarding.stateName)
        assertEquals("", onboarding.gstMode)
        assertEquals("", onboarding.businessType)
        assertEquals("en", onboarding.languageCode)
        assertEquals(4, onboarding.fyStartMonth)

        val gstInput = GstDocumentInput(lines = emptyList())
        assertEquals("", gstInput.supplierStateCode)
        assertEquals("", gstInput.placeOfSupplyStateCode)

        val prefs = AppPreferencesState()
        assertEquals(ThemeMode.LIGHT, prefs.themeMode)
    }

    @Test
    fun sourceTreeGuard_noHardcodedMaharashtraOutsideStatutoryReferenceLists() {
        val mainDir = listOf(File("src/main/java"), File("app/src/main/java")).firstOrNull { it.exists() }
        assertNotNull("app/src/main/java must exist", mainDir)

        val allowedFiles = setOf("Validators.kt", "Step7A2GstComplianceEngine.kt")
        val violations = mutableListOf<String>()
        mainDir!!.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                if (file.name !in allowedFiles) {
                    val content = file.readText()
                    if (content.contains("Maharashtra")) {
                        violations += file.path
                    }
                }
            }
        assertTrue(
            "Unexpected 'Maharashtra' default/fallback found in main source: $violations",
            violations.isEmpty()
        )
    }

    @Test
    fun statePickerField_startsBlank_searchesByNameAndCode_supportsClearAndGstinMismatchFix() {
        var selectedCode by mutableStateOf("")
        var selectedName by mutableStateOf("")
        val gstin = validWestBengalGstin()

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                StatePickerField(
                    stateCode = selectedCode,
                    stateName = selectedName,
                    onStateSelected = { code, name ->
                        selectedCode = code
                        selectedName = name
                    },
                    gstinForMismatchCheck = gstin,
                    includeOtherTerritory = true,
                    includeOtherCountry = true,
                    testTagPrefix = "test_state"
                )
            }
        }
        composeTestRule.waitForIdle()

        // Starts blank with placeholder
        assertEquals("", selectedCode)
        composeTestRule.onNodeWithText("Select state").assertIsDisplayed()

        // Open sheet and verify special territories exist + search by code "97"
        composeTestRule.onNodeWithTag("test_state_trigger").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_state_sheet").assertIsDisplayed()

        composeTestRule.onNodeWithTag("test_state_search").performTextInput("97")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("test_state_option_97").assertIsDisplayed()
        composeTestRule.onNodeWithTag("test_state_option_97").performClick()
        composeTestRule.waitForIdle()
        assertEquals("97", selectedCode)

        // Mismatch chip appears because GSTIN starts with 19 (West Bengal) while state is 97
        composeTestRule.onNodeWithTag("test_state_gstin_mismatch").assertIsDisplayed()
        composeTestRule.onNodeWithText("State does not match GSTIN").assertIsDisplayed()

        // 1-tap fix on mismatch chip sets West Bengal (19)
        composeTestRule.onNodeWithTag("test_state_gstin_mismatch").performClick()
        composeTestRule.waitForIdle()
        assertEquals("19", selectedCode)
        assertEquals("West Bengal", selectedName)
        composeTestRule.onNodeWithTag("test_state_field").assertTextContains("West Bengal (19)")

        // Clear button resets back to blank
        composeTestRule.onNodeWithTag("test_state_clear").performClick()
        composeTestRule.waitForIdle()
        assertEquals("", selectedCode)
        assertEquals("", selectedName)
    }

    @Test
    fun onboarding_startsBlankState_autoFillsFromGstin_blocksMismatchAndRequiresStateForGst() {
        val wbGstin = validWestBengalGstin()

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                OnboardingScreen(
                    onCompleteOnboarding = {},
                    onLanguageSelected = {},
                    initialStage = OnboardingFlowStage.SETUP_STEPS,
                    initialStep = 1
                )
            }
        }
        composeTestRule.waitForIdle()

        // Zero Maharashtra pre-selected on Step 1
        assertTrue(composeTestRule.onAllNodesWithText("Maharashtra", substring = true).fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("Select state").assertIsDisplayed()

        // Enter business name and valid West Bengal GSTIN -> auto-fills West Bengal (19)
        composeTestRule.onNodeWithTag("onboarding_business_name").performTextInput("Sunrise Traders")
        composeTestRule.onNodeWithTag("onboarding_gstin_input").performTextInput(wbGstin)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("onboarding_state_field")
            .performScrollTo()
            .assertTextContains("West Bengal (19)")

        // Clear state and try to continue -> blocked with "Select your state" because GSTIN is entered
        composeTestRule.onNodeWithTag("onboarding_state_clear").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Select your state").assertIsDisplayed()

        // Re-pick West Bengal (19) via StatePickerSheet -> continue to Step 2
        composeTestRule.onNodeWithTag("onboarding_state_trigger").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_state_search").performTextInput("West Bengal")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_state_option_19").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Step 2: GST mode & business category are NOT pre-selected
        composeTestRule.onNodeWithTag("onboarding_business_type_placeholder").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_gst_mode_error").assertIsDisplayed()
    }

    @Test
    fun onboarding_nonGstAllowsBlankStateWithGentleTip_regularGstBlocksUntilStateSelected() {
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                OnboardingScreen(
                    onCompleteOnboarding = {},
                    onLanguageSelected = {},
                    initialStage = OnboardingFlowStage.SETUP_STEPS,
                    initialStep = 1
                )
            }
        }
        composeTestRule.waitForIdle()

        // Enter only business name (leave GSTIN and state blank) -> advance to Step 2
        composeTestRule.onNodeWithTag("onboarding_business_name").performTextInput("Local Retail")
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()

        // Choose Regular GST without state -> Continue must block and show "Select your state"
        composeTestRule.onNodeWithTag("gst_mode_REGULAR_GST").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Select your state").assertIsDisplayed()

        // Switch to Non-GST -> gentle tip appears and Continue advances to Step 3
        composeTestRule.onNodeWithTag("gst_mode_NON_GST").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_nongst_state_tip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_skip_pin_btn").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun invoiceBuilder_missingBusinessStateShowsBannerAndOpensBusinessProfile() {
        var openedBusinessProfile = false
        val companyWithoutState = CompanyEntity(
            id = "c_blank",
            companyId = "c_blank",
            businessName = "Blank State Traders",
            gstMode = "REGULAR_GST",
            stateCode = "",
            stateName = "",
            createdAt = 1L,
            updatedAt = 1L
        )

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                SalesFoundationScreen(
                    config = SalesScreenConfig(
                        invoicePrefix = "INV",
                        launchAction = BillingLaunchAction.NEW_SALE
                    ),
                    data = SalesScreenData(activeCompany = companyWithoutState),
                    callbacks = SalesScreenCallbacks(
                        onOpenBusinessProfile = { openedBusinessProfile = true }
                    )
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("builder_missing_business_state_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Set your business state to calculate GST").assertIsDisplayed()
        composeTestRule.onNodeWithTag("builder_open_business_profile_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue("Tapping Open Business profile must invoke callback", openedBusinessProfile)
    }

    @Test
    fun invoiceBuilder_blankPartyStateDefaultsToBusinessStateWithHint() {
        val wbCompany = CompanyEntity(
            id = "c_wb",
            companyId = "c_wb",
            businessName = "Bengal Traders",
            gstMode = "REGULAR_GST",
            stateCode = "19",
            stateName = "West Bengal",
            createdAt = 1L,
            updatedAt = 1L
        )
        val partyWithoutState = PartyEntity(
            id = "p_nostate",
            companyId = "c_wb",
            name = "Walkin Buyer",
            partyType = "CUSTOMER",
            stateCode = "",
            stateName = "",
            createdAt = 1L,
            updatedAt = 1L
        )

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                SalesFoundationScreen(
                    config = SalesScreenConfig(
                        invoicePrefix = "INV",
                        launchAction = BillingLaunchAction.NEW_SALE
                    ),
                    data = SalesScreenData(
                        activeCompany = wbCompany,
                        parties = listOf(partyWithoutState)
                    )
                )
            }
        }
        composeTestRule.waitForIdle()

        // No missing-business-state banner because company has state 19
        assertTrue(
            composeTestRule.onAllNodesWithText("Set your business state to calculate GST").fetchSemanticsNodes().isEmpty()
        )

        // Pick party with blank state -> shows intra-state fallback hint
        composeTestRule.onNodeWithTag("party_card_browse_all_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("party_picker_row_p_nostate").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("builder_party_state_missing_hint").assertIsDisplayed()
        composeTestRule.onNodeWithText("Party state not set, treated as same state").assertIsDisplayed()
    }

    @Test
    fun partyEditor_startsWithNoPreselectedPartyTypeOrState() {
        val company = CompanyEntity(
            id = "c1",
            companyId = "c1",
            businessName = "Firm",
            stateCode = "19",
            stateName = "West Bengal",
            createdAt = 1L,
            updatedAt = 1L
        )
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                PartiesFoundationScreen(
                    activeCompany = company,
                    openAddPartyOnLaunch = true
                )
            }
        }
        composeTestRule.waitForIdle()

        // Saving with a name but without choosing party type must block with explicit error
        composeTestRule.onNodeWithTag("party_form_name_input").performTextInput("Alpha Enterprises")
        composeTestRule.onNodeWithTag("party_form_save_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("party_form_error_text").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("Maharashtra", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun taxDetailsSettings_startsBlankConstitutionAndNatureWhenUnsaved() {
        var saved = false
        val company = CompanyEntity(
            id = "c1",
            companyId = "c1",
            businessName = "Firm",
            stateCode = "19",
            stateName = "West Bengal",
            createdAt = 1L,
            updatedAt = 1L
        )
        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                TaxDetailsSettingsScreen(
                    props = Step7B2SettingsProps(
                        activeCompany = company,
                        fyStartMonth = 4,
                        onSaveTaxSetting = { _, _, cb ->
                            saved = true
                            cb()
                        }
                    ),
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Select constitution").assertIsDisplayed()
        composeTestRule.onNodeWithText("Select nature of business").assertIsDisplayed()

        // Attempt to save without selecting -> blocked
        composeTestRule.onNodeWithTag("save_tax_details_button").performClick()
        composeTestRule.waitForIdle()
        assertFalse("Unsaved tax details must not save until constitution and nature are selected", saved)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h780dp-night-mdpi")
    fun freshInstall_startsInLightThemeEvenUnderSystemDarkMode_andPersistsChangesAndReset() = runBlocking {
        // Fresh install mirror + repository both default to ThemeMode.LIGHT
        assertEquals(ThemeMode.LIGHT, ThemePreferenceMirror.read(context))
        assertEquals(ThemeMode.LIGHT, repository.appPrefs.value.themeMode)
        assertFalse(ThemePreferenceMirror.isDarkEffective(ThemeMode.LIGHT, systemDark = true))
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, ThemePreferenceMirror.nightModeFor(ThemeMode.LIGHT))

        // Render VanijyaTheme with fresh default while Robolectric qualifier is `-night-` (system Dark Mode)
        var activeMode by mutableStateOf(ThemePreferenceMirror.read(context))
        var renderedBackground: Color? = null
        composeTestRule.setContent {
            VanijyaTheme(themeMode = activeMode) {
                renderedBackground = MaterialTheme.colorScheme.background
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(
            "Fresh install must render Light theme background even when system is in Dark Mode",
            LightBackground,
            renderedBackground
        )

        // Switching to DARK persists in both repository and synchronous mirror
        repository.updatePreferences { it.copy(themeMode = ThemeMode.DARK) }
        assertEquals(ThemeMode.DARK, repository.appPrefs.value.themeMode)
        assertEquals(ThemeMode.DARK, ThemePreferenceMirror.read(context))
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES, ThemePreferenceMirror.nightModeFor(ThemeMode.DARK))
        assertTrue(ThemePreferenceMirror.isDarkEffective(ThemeMode.DARK, systemDark = false))

        // Recompose with DARK and verify DarkBackground
        composeTestRule.runOnUiThread { activeMode = ThemePreferenceMirror.read(context) }
        composeTestRule.waitForIdle()
        assertEquals(DarkBackground, renderedBackground)

        // Switching to SYSTEM follows system dark mode
        repository.updatePreferences { it.copy(themeMode = ThemeMode.SYSTEM) }
        assertEquals(ThemeMode.SYSTEM, ThemePreferenceMirror.read(context))
        assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, ThemePreferenceMirror.nightModeFor(ThemeMode.SYSTEM))
        assertTrue(ThemePreferenceMirror.isDarkEffective(ThemeMode.SYSTEM, systemDark = true))

        // Reset entire app restores Light theme in both DataStore/prefs and synchronous mirror
        repository.resetEntireApp()
        assertEquals(ThemeMode.LIGHT, repository.appPrefs.value.themeMode)
        assertEquals(ThemeMode.LIGHT, ThemePreferenceMirror.read(context))
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.getDefaultNightMode())
        composeTestRule.runOnUiThread { activeMode = ThemePreferenceMirror.read(context) }
        composeTestRule.waitForIdle()
        assertEquals(LightBackground, renderedBackground)
    }
}
