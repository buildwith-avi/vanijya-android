package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.ThemeMode
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.LocalInsideBottomActionBar
import com.example.core.designsystem.LocalInsideGlassContainer
import com.example.core.designsystem.VanijyaBottomSheet
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.bringIntoViewOnFocus
import com.example.core.navigation.VanijyaMainShell
import com.example.feature.cash.CashBankScreenCallbacks
import com.example.feature.cash.CashBankScreenData
import com.example.feature.cash.CashBookTab
import com.example.feature.sales.BillingLaunchAction
import com.example.feature.sales.FullScreenPartyPickerPage
import com.example.feature.sales.ItemEditSheet
import com.example.feature.sales.SalesFoundationScreen
import com.example.feature.sales.SalesScreenCallbacks
import com.example.feature.sales.SalesScreenConfig
import com.example.feature.sales.SalesScreenData
import com.example.core.database.GlobalDbSearchHits
import com.example.feature.search.GlobalSearchScreen
import com.example.ui.theme.VanijyaTheme
import org.junit.Assert.assertEquals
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
 * Automated verification suite for Bug A (white rectangular patches / ghost swipe / clipped top bars)
 * and Bug B (blank screen when keyboard opens):
 * 1. Static source-code scanner flagging any GlassCard nested inside GlassCard / GlassSheet / VanijyaBottomSheet,
 *    any BottomActionBar nested inside GlassSheet / VanijyaBottomSheet, and any unguarded SwipeToDismissBox.
 * 2. Runtime CompositionLocal nesting guard tests.
 * 3. Keyboard / IME inset simulation tests on Cash In/Out, Full-Screen Item Picker, Full-Screen Party Picker,
 *    Global Search, and VanijyaBottomSheet at 360dp width and 1.3x font scale.
 * 4. Light, Dark, and AMOLED screenshots for:
 *    - New Purchase billing builder (Bug A verification)
 *    - Switch Firm sheet (Bug A verification)
 *    - Keyboard-open Cash In sheet (Bug B verification)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h780dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BugABugBUiFixesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun locateSourceRoot(): File {
        val candidates = listOf(
            File("src/main/java/com/example"),
            File("app/src/main/java/com/example")
        )
        return candidates.firstOrNull { it.exists() && it.isDirectory }
            ?: error("Could not locate app/src/main/java/com/example from ${File(".").absolutePath}")
    }

    private fun sampleCompany(
        id: String = "comp_1",
        name: String = "Shree Ganesh Enterprises"
    ): CompanyEntity = CompanyEntity(
        id = id,
        companyId = id,
        businessName = name,
        legalName = "$name Pvt. Ltd.",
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
        companyId = "comp_1",
        fullName = "Ramesh",
        role = "OWNER",
        pinHash = "",
        pinSalt = "",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun sampleParties(): List<PartyEntity> = listOf(
        PartyEntity(
            id = "p_1",
            companyId = "comp_1",
            name = "Mahalaxmi Traders",
            partyType = "SUPPLIER",
            phone = "9820012345",
            gstin = "27AAACM1234F1Z2",
            stateCode = "27",
            stateName = "Maharashtra",
            currentBalancePaise = -425000L,
            createdAt = 1L,
            updatedAt = 1L
        ),
        PartyEntity(
            id = "p_2",
            companyId = "comp_1",
            name = "Apex Hardware Store",
            partyType = "CUSTOMER",
            phone = "9820099887",
            gstin = "27AAACA5566K1Z9",
            stateCode = "27",
            stateName = "Maharashtra",
            currentBalancePaise = 185000L,
            createdAt = 1L,
            updatedAt = 1L
        )
    )

    private fun sampleItems(): List<ItemEntity> = listOf(
        ItemEntity(
            id = "item_1",
            companyId = "comp_1",
            name = "LED Floodlight 50W",
            itemCode = "LED-50W",
            hsnSacCode = "9405",
            primaryUnit = "PCS",
            salePricePaise = 85000L,
            purchasePricePaise = 62000L,
            taxRateBps = 1800,
            currentStockQty = 45L,
            createdAt = 1L,
            updatedAt = 1L
        ),
        ItemEntity(
            id = "item_2",
            companyId = "comp_1",
            name = "Copper Wire Coil 90m",
            itemCode = "CW-90M",
            hsnSacCode = "8544",
            primaryUnit = "ROLL",
            salePricePaise = 195000L,
            purchasePricePaise = 152000L,
            taxRateBps = 1800,
            currentStockQty = 18L,
            createdAt = 1L,
            updatedAt = 1L
        )
    )

    private fun allAttachedRootViews(fallbackView: View?): List<View> {
        val result = runCatching {
            val wmgClass = Class.forName("android.view.WindowManagerGlobal")
            val instance = wmgClass.getMethod("getInstance").invoke(null)
            val mViewsField = wmgClass.getDeclaredField("mViews").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            (mViewsField.get(instance) as? List<View>).orEmpty()
        }.getOrDefault(emptyList())
        return if (result.isNotEmpty()) result else listOfNotNull(fallbackView?.rootView)
    }

    private fun dispatchSimulatedIme(view: View?, imeBottomPx: Int) {
        if (view == null) return
        composeTestRule.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, imeBottomPx))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .setVisible(WindowInsetsCompat.Type.ime(), imeBottomPx > 0)
                .build()
            allAttachedRootViews(view).forEach { root ->
                ViewCompat.dispatchApplyWindowInsets(root, insets)
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun captureScreenshot(view: View?, name: String) {
        assertTrue("Host view for $name must not be null", view != null)
        val w = view!!.width.coerceAtLeast(360)
        val h = view.height.coerceAtLeast(780)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        composeTestRule.runOnUiThread {
            val roots = allAttachedRootViews(view)
            roots.forEach { root ->
                if (root.visibility == View.VISIBLE && root.width > 0 && root.height > 0) {
                    val save = canvas.save()
                    val offsetY = (h - root.height).coerceAtLeast(0).toFloat()
                    canvas.translate(0f, offsetY)
                    root.draw(canvas)
                    canvas.restoreToCount(save)
                }
            }
        }
        val outDir = File("build/reports/bug_ab_screenshots").apply { mkdirs() }
        val outFile = File(outDir, "$name.png")
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
        }
        bmp.recycle()
        assertTrue("Screenshot $name must be written & non-empty", outFile.exists() && outFile.length() > 512L)
    }

    // =========================================================================
    // 1. STATIC LINT / UNIT TESTS: NO NESTED GLASS, NO NESTED BOTTOM ACTION BAR,
    //    NO AT-REST SWIPE-TO-DISMISS GHOST BACKGROUNDS
    // =========================================================================

    @Test
    fun staticAudit_noGlassCardNestedInsideGlassCardOrSheet_andNoBottomActionBarInsideSheet() {
        val root = locateSourceRoot()
        val glassCardNestingViolations = mutableListOf<String>()
        val bottomBarNestingViolations = mutableListOf<String>()

        data class ContainerFrame(val kind: String, val startLine: Int, val braceDepthAtOpen: Int)

        val callPattern = Regex("""\b(GlassCard|GlassSheet|VanijyaBottomSheet|BottomActionBar)\s*\(""")

        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filterNot { it.name == "VanijyaComponents.kt" || it.name == "VanijyaSheetsAndForms.kt" }
            .forEach { file ->
                val relPath = file.relativeTo(root).path
                val lines = file.readLines()
                var braceDepth = 0
                val stack = ArrayDeque<ContainerFrame>()
                var pendingKind: String? = null
                var pendingLine = 0
                var pendingParenDepth = 0
                var inBlockComment = false

                lines.forEachIndexed { idx, rawLine ->
                    val lineNo = idx + 1
                    // Strip line comments & string literals for accurate brace tracking
                    val cleaned = buildString {
                        var i = 0
                        var inStr = false
                        while (i < rawLine.length) {
                            val c = rawLine[i]
                            val next = rawLine.getOrNull(i + 1)
                            if (inBlockComment) {
                                if (c == '*' && next == '/') {
                                    inBlockComment = false
                                    i += 2
                                    continue
                                }
                                i++
                                continue
                            }
                            if (!inStr && c == '/' && next == '*') {
                                inBlockComment = true
                                i += 2
                                continue
                            }
                            if (!inStr && c == '/' && next == '/') break
                            if (c == '"' && (i == 0 || rawLine[i - 1] != '\\')) {
                                inStr = !inStr
                                append(' ')
                                i++
                                continue
                            }
                            if (!inStr) append(c)
                            i++
                        }
                    }

                    // Check for container calls on this line
                    callPattern.findAll(cleaned).forEach { match ->
                        val kind = match.groupValues[1]
                        if (kind == "GlassCard") {
                            val activeContainer = stack.lastOrNull()
                            if (activeContainer != null) {
                                glassCardNestingViolations += "$relPath:$lineNo — GlassCard nested inside ${activeContainer.kind} (opened at line ${activeContainer.startLine})"
                            }
                        } else if (kind == "BottomActionBar") {
                            val activeSheet = stack.lastOrNull { it.kind == "GlassSheet" || it.kind == "VanijyaBottomSheet" }
                            if (activeSheet != null) {
                                bottomBarNestingViolations += "$relPath:$lineNo — BottomActionBar nested inside ${activeSheet.kind} (opened at line ${activeSheet.startLine})"
                            }
                        }
                        if (kind == "GlassCard" || kind == "GlassSheet" || kind == "VanijyaBottomSheet") {
                            // Track the matching call + its trailing lambda block
                            pendingKind = kind
                            pendingLine = lineNo
                            pendingParenDepth = 0
                        }
                    }

                    // Track parentheses and braces character by character
                    for (ch in cleaned) {
                        when (ch) {
                            '(' -> if (pendingKind != null) pendingParenDepth++
                            ')' -> if (pendingKind != null && pendingParenDepth > 0) pendingParenDepth--
                            '{' -> {
                                braceDepth++
                                if (pendingKind != null && pendingParenDepth == 0) {
                                    stack.addLast(ContainerFrame(pendingKind!!, pendingLine, braceDepth))
                                    pendingKind = null
                                } else if (pendingKind != null && pendingParenDepth > 0) {
                                    // Lambda argument inside parameter list (e.g. bottomBar = { ... } inside GlassSheet(...))
                                    // Push the sheet early so BottomActionBar inside bottomBar = { ... } is detected!
                                    if (pendingKind == "GlassSheet" || pendingKind == "VanijyaBottomSheet") {
                                        val alreadyPushed = stack.lastOrNull()?.startLine == pendingLine
                                        if (!alreadyPushed) {
                                            stack.addLast(ContainerFrame(pendingKind!!, pendingLine, braceDepth - 1))
                                        }
                                    }
                                }
                            }
                            '}' -> {
                                // Pop frames whose body brace closed
                                while (stack.isNotEmpty() && stack.last().braceDepthAtOpen >= braceDepth) {
                                    // Keep sheet frame alive if still inside its param parens (e.g. closing bottomBar = { ... })
                                    if (pendingKind != null && stack.last().startLine == pendingLine && pendingParenDepth > 0) {
                                        break
                                    }
                                    stack.removeLast()
                                }
                                braceDepth = (braceDepth - 1).coerceAtLeast(0)
                            }
                        }
                    }
                    // If a GlassCard/Sheet call had no trailing lambda and parens closed without opening a body
                    if (pendingKind != null && pendingParenDepth == 0 && cleaned.trimEnd().endsWith(")")) {
                        // Could have `{` on next line, so wait unless next line doesn't start with `{`
                    }
                }
            }

        assertTrue(
            "Found nested GlassCard(s) inside GlassCard/GlassSheet/VanijyaBottomSheet (use GlassCardFlat instead):\n" +
                glassCardNestingViolations.joinToString("\n"),
            glassCardNestingViolations.isEmpty()
        )
        assertTrue(
            "Found BottomActionBar nested inside GlassSheet/VanijyaBottomSheet (sheet already renders pinned footer):\n" +
                bottomBarNestingViolations.joinToString("\n"),
            bottomBarNestingViolations.isEmpty()
        )
    }

    @Test
    fun staticAudit_swipeToDismissBackgroundsAreGuardedAgainstAtRestRendering() {
        val root = locateSourceRoot()
        val unguarded = mutableListOf<String>()
        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                if (text.contains("SwipeToDismissBox(")) {
                    val hasGuard = text.contains("dismissDirection") && text.contains("isSwiping")
                    if (!hasGuard) {
                        unguarded += file.relativeTo(root).path
                    }
                }
            }
        assertTrue(
            "Every SwipeToDismissBox must guard backgroundContent with dismissDirection / isSwiping so it never renders at rest. Unguarded: $unguarded",
            unguarded.isEmpty()
        )
    }

    // =========================================================================
    // 2. RUNTIME COMPOSITIONLOCAL GUARD VERIFICATION
    // =========================================================================

    @Test
    fun runtimeGuard_glassCardAndBottomActionBar_propagateCompositionLocals() {
        var innerGlassFlag = false
        var innerBottomBarFlag = false

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                Column(modifier = Modifier.fillMaxSize()) {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("outer_glass")) {
                        innerGlassFlag = LocalInsideGlassContainer.current
                        // Even if a caller accidentally nests GlassCard, it auto-downgrades cleanly
                        GlassCard(modifier = Modifier.fillMaxWidth().testTag("inner_auto_flat")) {
                            Text("Nested Content")
                        }
                    }
                    BottomActionBar(testTag = "outer_bottom_bar") {
                        innerBottomBarFlag = LocalInsideBottomActionBar.current
                        VanijyaButton(text = "Save", onClick = {}, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        assertTrue("LocalInsideGlassContainer must be true inside GlassCard", innerGlassFlag)
        assertTrue("LocalInsideBottomActionBar must be true inside BottomActionBar", innerBottomBarFlag)
        composeTestRule.onNodeWithTag("outer_glass").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inner_auto_flat").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nested Content").assertIsDisplayed()
    }

    // =========================================================================
    // 3. BUG B: KEYBOARD / IME OPEN VERIFICATION TESTS
    // =========================================================================

    @Test
    fun cashInSheet_withSimulatedImeOpenAndClosed_keepsTitleFieldAndSaveVisible() {
        var hostView: View? = null
        val company = sampleCompany()

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                    CashBookTab(
                        data = CashBankScreenData(activeCompany = company),
                        callbacks = CashBankScreenCallbacks()
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("cash_in_btn").performClick()
        composeTestRule.waitForIdle()

        // Verify sheet opens cleanly before IME
        composeTestRule.onNodeWithTag("cash_entry_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cash_entry_save_btn").assertIsDisplayed()

        // Simulate keyboard opening (~320dp) and typing an amount
        dispatchSimulatedIme(hostView, imeBottomPx = 320)
        composeTestRule.onNodeWithTag("cash_entry_amount_input").performClick()
        composeTestRule.onNodeWithTag("cash_entry_amount_input").performTextInput("2500")
        composeTestRule.waitForIdle()

        // Title, focused input, and Save button must ALL stay visible with non-zero bounds
        composeTestRule.onNodeWithText("Record Cash In").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cash_entry_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cash_entry_save_btn").assertIsDisplayed()

        val inputBounds = composeTestRule.onNodeWithTag("cash_entry_amount_input").getUnclippedBoundsInRoot()
        val saveBounds = composeTestRule.onNodeWithTag("cash_entry_save_btn").getUnclippedBoundsInRoot()
        assertTrue("Focused input must have positive height when IME is open", inputBounds.bottom > inputBounds.top)
        assertTrue("Save button must have positive height when IME is open", saveBounds.bottom > saveBounds.top)

        // Close simulated IME and verify no blank/stale state
        dispatchSimulatedIme(hostView, imeBottomPx = 0)
        composeTestRule.onNodeWithTag("cash_entry_amount_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cash_entry_save_btn").assertIsDisplayed()
    }

    @Test
    fun fullScreenItemPicker_withSimulatedImeOpen_keepsSearchAndConfirmVisible() {
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                ItemEditSheet(
                    isEditingExistingLine = false,
                    editingLineIndex = -1,
                    initialLine = null,
                    docType = "PURCHASE_BILL",
                    catalogItems = sampleItems(),
                    itemBatches = emptyList(),
                    taxRates = emptyList(),
                    onDismiss = {},
                    onSaveLine = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fullscreen_item_picker_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("item_picker_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("line_editor_confirm_btn").assertIsDisplayed()

        // Simulate IME open while searching in pinned top bar
        dispatchSimulatedIme(hostView, imeBottomPx = 320)
        composeTestRule.onNodeWithTag("item_picker_search_input").performClick()
        composeTestRule.onNodeWithTag("item_picker_search_input").performTextInput("LED")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("item_picker_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("line_editor_confirm_btn").assertIsDisplayed()

        // Close IME
        dispatchSimulatedIme(hostView, imeBottomPx = 0)
        composeTestRule.onNodeWithTag("item_picker_search_input").assertIsDisplayed()
    }

    @Test
    fun fullScreenPartyPicker_andGlobalSearch_withSimulatedImeOpen_stayVisible() {
        var hostView: View? = null
        var mode by mutableIntStateOf(0)

        composeTestRule.setContent {
            hostView = LocalView.current
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                if (mode == 0) {
                    FullScreenPartyPickerPage(
                        roleLabel = "Supplier",
                        parties = sampleParties(),
                        selectedPartyId = "p_1",
                        hideAmounts = false,
                        decimals = 2,
                        onSelectParty = {},
                        onAddNewParty = {},
                        onDismiss = {}
                    )
                } else {
                    GlobalSearchScreen(
                        recentSearches = emptyList(),
                        hideAmounts = false,
                        decimals = 2,
                        onExecuteSearch = { GlobalDbSearchHits(parties = sampleParties(), items = sampleItems()) },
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

        composeTestRule.waitForIdle()
        dispatchSimulatedIme(hostView, imeBottomPx = 320)
        composeTestRule.onNodeWithTag("party_picker_search_input").performClick()
        composeTestRule.onNodeWithTag("party_picker_search_input").performTextInput("Mahalaxmi")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("fullscreen_party_picker_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("party_picker_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("party_picker_new_party_btn").assertIsDisplayed()

        // Switch to Global Search with IME still open
        composeTestRule.runOnUiThread { mode = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("global_search_input").performClick()
        composeTestRule.onNodeWithTag("global_search_input").performTextInput("LED")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("global_search_input").assertIsDisplayed()

        dispatchSimulatedIme(hostView, imeBottomPx = 0)
        composeTestRule.onNodeWithTag("global_search_input").assertIsDisplayed()
    }

    // =========================================================================
    // 4. BUG A + BUG B VISUAL SCREENSHOT SUITE (LIGHT, DARK, AMOLED)
    //    (a) New Purchase builder (verifies opaque top bar & zero ghost "Remove")
    //    (b) Switch Firm sheet (verifies GlassCardFlat inside VanijyaBottomSheet)
    //    (c) Keyboard-open Cash In sheet (verifies non-blank IME layout)
    // =========================================================================

    @Test
    fun newPurchaseScreen_switchFirmSheet_andKeyboardOpenSheet_screenshotsInLightDarkAmoled() {
        val company1 = sampleCompany("comp_1", "Shree Ganesh Enterprises")
        val company2 = sampleCompany("comp_2", "Bharat Industrial Supplies")
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var screenIndex by mutableIntStateOf(0)
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            VanijyaTheme(themeMode = activeTheme) {
                when (screenIndex) {
                    0 -> SalesFoundationScreen(
                        config = SalesScreenConfig(
                            invoicePrefix = "INV",
                            initialSegmentIndex = 1,
                            launchAction = BillingLaunchAction.NEW_PURCHASE
                        ),
                        data = SalesScreenData(
                            activeCompany = company1,
                            parties = sampleParties(),
                            items = sampleItems()
                        ),
                        callbacks = SalesScreenCallbacks()
                    )
                    1 -> VanijyaMainShell(
                        prefs = AppPreferencesState(
                            onboardingCompleted = true,
                            activeCompanyId = company1.id,
                            activeUserId = "user_1",
                            themeMode = activeTheme
                        ),
                        companies = listOf(company1, company2),
                        activeCompany = company1,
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
                    else -> {
                        var amt by remember { mutableStateOf("4500") }
                        Box(modifier = Modifier.fillMaxSize()) {
                            VanijyaBottomSheet(
                                onDismissRequest = {},
                                title = "Cash In (Receipt)",
                                subtitle = "Records an inflow directly in the Cash Book",
                                sheetTestTag = "screenshot_keyboard_cash_sheet",
                                bottomBar = {
                                    VanijyaButton(
                                        text = "Save Cash In",
                                        onClick = {},
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "screenshot_keyboard_save_btn"
                                    )
                                }
                            ) {
                                OutlinedTextField(
                                    value = amt,
                                    onValueChange = { amt = it },
                                    label = { Text("Amount (₹)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bringIntoViewOnFocus()
                                        .testTag("screenshot_keyboard_amount_input")
                                )
                                Text(
                                    text = "Keyboard open: header, field & action remain visible.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.AMOLED).forEach { mode ->
            val tag = mode.name.lowercase()

            // (1) New Purchase screen
            composeTestRule.runOnUiThread {
                activeTheme = mode
                screenIndex = 0
            }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("builder_opaque_top_bar").assertIsDisplayed()
            // Bug A check: ghost "Remove" text from SwipeToDismissBox MUST NOT exist at rest
            val ghostRemoveCount = composeTestRule.onAllNodesWithText("Remove").fetchSemanticsNodes().size
            assertEquals("Swipe-to-dismiss 'Remove' must not be composed at rest on New Purchase", 0, ghostRemoveCount)
            captureScreenshot(hostView, "new_purchase_$tag")

            // (2) Switch Firm sheet
            composeTestRule.runOnUiThread { screenIndex = 1 }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("business_switcher_button").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("switch_firm_sheet").assertIsDisplayed()
            composeTestRule.onNodeWithTag("switch_firm_card_comp_1").assertIsDisplayed()
            captureScreenshot(hostView, "switch_firm_sheet_$tag")

            // (3) Keyboard-open Cash In sheet
            composeTestRule.runOnUiThread { screenIndex = 2 }
            composeTestRule.waitForIdle()
            dispatchSimulatedIme(hostView, imeBottomPx = 300)
            composeTestRule.onNodeWithTag("screenshot_keyboard_amount_input").assertIsDisplayed()
            composeTestRule.onNodeWithTag("screenshot_keyboard_save_btn").assertIsDisplayed()
            captureScreenshot(hostView, "keyboard_open_cash_sheet_$tag")
            dispatchSimulatedIme(hostView, imeBottomPx = 0)
        }
    }
}
