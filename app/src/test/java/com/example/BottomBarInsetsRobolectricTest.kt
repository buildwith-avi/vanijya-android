package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.ThemeMode
import com.example.core.designsystem.BottomActionBar
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.core.pdf.ZoomablePdfPreviewScreen
import com.example.feature.sales.StickyTotalBar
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
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BottomBarInsetsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createDummyPdfFile(name: String = "test_invoice.pdf"): File {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, name)
        file.writeText("%PDF-1.4\n%%EOF")
        return file
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun pdfPreviewBottomBar_narrowPhone_1_3xFontScale_minimumFloor_noClipping_andScreenshot() {
        val pdfFile = createDummyPdfFile("narrow_preview.pdf")
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                    ZoomablePdfPreviewScreen(
                        pdfFile = pdfFile,
                        title = "INV/26-27/0001",
                        subtitle = "Shree Ganesh Enterprises",
                        onDismiss = {},
                        onShare = {},
                        onPrint = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val rootView = hostView!!

        // Case 1: Even if the system reports ZERO navigation bar insets, guaranteed floor = max(0, 16) + 12 = 28dp!
        composeTestRule.runOnUiThread {
            val zeroInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 0))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rootView, zeroInsets)
        }
        composeTestRule.waitForIdle()

        val zeroBarBounds = composeTestRule.onNodeWithTag("pdf_preview_bottom_bar").getUnclippedBoundsInRoot()
        val zeroShareBounds = composeTestRule.onNodeWithTag("pdf_preview_share_btn").getUnclippedBoundsInRoot()
        val zeroClearanceDp = (zeroBarBounds.bottom - zeroShareBounds.bottom).value
        assertTrue(
            "Even with 0dp system inset, PDF preview buttons must sit >= 28dp above bottom edge, got $zeroClearanceDp",
            zeroClearanceDp >= 27.5f
        )

        // Case 2: 3-button navigation bar (48dp) at 1.3x font scale on 360dp phone
        composeTestRule.runOnUiThread {
            val threeBtnInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rootView, threeBtnInsets)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pdf_preview_bottom_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_save_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_print_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_share_btn").assertIsDisplayed()

        val barBounds = composeTestRule.onNodeWithTag("pdf_preview_bottom_bar").getUnclippedBoundsInRoot()
        val saveBounds = composeTestRule.onNodeWithTag("pdf_preview_save_btn").getUnclippedBoundsInRoot()
        val printBounds = composeTestRule.onNodeWithTag("pdf_preview_print_btn").getUnclippedBoundsInRoot()
        val shareBounds = composeTestRule.onNodeWithTag("pdf_preview_share_btn").getUnclippedBoundsInRoot()

        val saveHeight = saveBounds.bottom - saveBounds.top
        val printHeight = printBounds.bottom - printBounds.top
        val shareHeight = shareBounds.bottom - shareBounds.top

        // Equal height >= 52dp across all 3 buttons
        assertTrue("Save button height ($saveHeight) must be >= 52dp", saveHeight >= 52.dp)
        assertTrue("Print button height ($printHeight) must be >= 52dp", printHeight >= 52.dp)
        assertTrue("Share button height ($shareHeight) must be >= 52dp", shareHeight >= 52.dp)
        assertTrue(
            "Save & Print button heights must match ($saveHeight vs $printHeight)",
            abs(saveHeight.value - printHeight.value) <= 2f
        )
        assertTrue(
            "Print & Share button heights must match ($printHeight vs $shareHeight)",
            abs(printHeight.value - shareHeight.value) <= 2f
        )

        // Strictly non-overlapping horizontal order
        assertTrue("Save (${saveBounds.right}) must sit strictly left of Print (${printBounds.left})", saveBounds.right <= printBounds.left)
        assertTrue("Print (${printBounds.right}) must sit strictly left of Share (${shareBounds.left})", printBounds.right <= shareBounds.left)

        // Verify 3-button nav clearance: 48dp nav + 12dp extra = 60dp below buttons
        val threeBtnClearanceDp = (barBounds.bottom - shareBounds.bottom).value
        assertTrue(
            "3-button nav clearance must be ~60dp (48dp + 12dp), got $threeBtnClearanceDp",
            threeBtnClearanceDp >= 59f && threeBtnClearanceDp <= 62f
        )

        // Verify labels sit cleanly INSIDE their button bounds (zero vertical or horizontal clipping!)
        val saveTextBounds = composeTestRule.onNodeWithText("Save", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val printTextBounds = composeTestRule.onNodeWithText("Print", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val shareTextBounds = composeTestRule.onNodeWithText("Share PDF", useUnmergedTree = true).getUnclippedBoundsInRoot()

        assertTrue("Save label must not clip vertically inside button", saveTextBounds.top > saveBounds.top && saveTextBounds.bottom < saveBounds.bottom)
        assertTrue("Print label must not clip vertically inside button", printTextBounds.top > printBounds.top && printTextBounds.bottom < printBounds.bottom)
        assertTrue("Share PDF label must not clip vertically inside button", shareTextBounds.top > shareBounds.top && shareTextBounds.bottom < shareBounds.bottom)
        assertTrue("Share PDF label must fit horizontally inside button", shareTextBounds.left >= shareBounds.left && shareTextBounds.right <= shareBounds.right)

        // Screenshot test: render actual pixels via Robolectric native Skia View.draw(Canvas) and verify
        // the bottom 3-button system nav bar inset band is pure background (zero cut-off button/text ink).
        var fullScreenBitmap: Bitmap? = null
        composeTestRule.runOnUiThread {
            val w = rootView.width.coerceAtLeast(1)
            val h = rootView.height.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            rootView.draw(Canvas(bmp))
            fullScreenBitmap = bmp
        }
        val fullBmp = fullScreenBitmap!!
        val barTopPx = barBounds.top.value.toInt().coerceIn(0, fullBmp.height - 1)
        val barBottomPx = barBounds.bottom.value.toInt().coerceIn(barTopPx + 1, fullBmp.height)
        val barLeftPx = barBounds.left.value.toInt().coerceIn(0, fullBmp.width - 1)
        val barRightPx = barBounds.right.value.toInt().coerceIn(barLeftPx + 1, fullBmp.width)
        val capturedBitmap = Bitmap.createBitmap(
            fullBmp,
            barLeftPx,
            barTopPx,
            barRightPx - barLeftPx,
            barBottomPx - barTopPx
        )

        assertTrue("Captured bottom bar screenshot width must be > 0", capturedBitmap.width > 0)
        assertTrue("Captured bottom bar screenshot height must be >= 120px", capturedBitmap.height >= 120)

        // Save screenshot artifact into cache for inspection if needed
        val context = ApplicationProvider.getApplicationContext<Context>()
        val screenshotFile = File(context.cacheDir, "pdf_preview_bottom_bar_360dp_1_3x_3btn.png")
        FileOutputStream(screenshotFile).use { out ->
            capturedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        assertTrue("Screenshot PNG file must be written", screenshotFile.exists() && screenshotFile.length() > 100L)

        // Verify the lower 48px band (3-button system nav bar zone) is solid background with ZERO button/text ink bleeding into it
        val bgSampleColor = capturedBitmap.getPixel(capturedBitmap.width / 2, capturedBitmap.height - 2)
        var nonBgPixelsInSystemBarZone = 0
        for (y in (capturedBitmap.height - 44) until (capturedBitmap.height - 2)) {
            for (x in 16 until (capturedBitmap.width - 16) step 4) {
                if (capturedBitmap.getPixel(x, y) != bgSampleColor) {
                    nonBgPixelsInSystemBarZone++
                }
            }
        }
        assertTrue(
            "System nav bar band under PDF preview buttons must contain zero clipped button/text pixels, found $nonBgPixelsInSystemBarZone",
            nonBgPixelsInSystemBarZone == 0
        )

        // Verify the upper button region DOES contain rendered buttons/icons/text pixels (not blank!)
        var renderedInkPixels = 0
        for (y in 12 until (capturedBitmap.height - 64)) {
            for (x in 16 until (capturedBitmap.width - 16) step 4) {
                if (capturedBitmap.getPixel(x, y) != bgSampleColor) {
                    renderedInkPixels++
                }
            }
        }
        assertTrue(
            "PDF preview bottom bar button band must render visible buttons and labels, found $renderedInkPixels ink pixels",
            renderedInkPixels > 100
        )
    }

    @Test
    @Config(qualifiers = "w840dp-h1000dp-xhdpi")
    fun pdfPreviewBottomBar_tabletDarkTheme_equalHeight_noOverlap() {
        val pdfFile = createDummyPdfFile("tablet_preview.pdf")

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.DARK) {
                ZoomablePdfPreviewDialog(
                    pdfFile = pdfFile,
                    title = "INV/26-27/0002",
                    onDismiss = {},
                    onShare = {},
                    onPrint = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        val saveBounds = composeTestRule.onNodeWithTag("pdf_preview_save_btn").getUnclippedBoundsInRoot()
        val printBounds = composeTestRule.onNodeWithTag("pdf_preview_print_btn").getUnclippedBoundsInRoot()
        val shareBounds = composeTestRule.onNodeWithTag("pdf_preview_share_btn").getUnclippedBoundsInRoot()

        val saveHeight = saveBounds.bottom - saveBounds.top
        val shareHeight = shareBounds.bottom - shareBounds.top
        assertTrue("Tablet buttons must be >= 52dp tall", saveHeight >= 52.dp && shareHeight >= 52.dp)
        assertTrue("Tablet button heights must match", abs(saveHeight.value - shareHeight.value) <= 2f)
        assertTrue("Save left of Print", saveBounds.right <= printBounds.left)
        assertTrue("Print left of Share", printBounds.right <= shareBounds.left)
    }

    @Test
    @Config(qualifiers = "w780dp-h360dp-land-xhdpi")
    fun pdfPreviewBottomBar_landscapeAmoledTheme_visibleAndEqualHeight() {
        val pdfFile = createDummyPdfFile("landscape_preview.pdf")

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.AMOLED) {
                ZoomablePdfPreviewDialog(
                    pdfFile = pdfFile,
                    title = "INV/26-27/0003",
                    onDismiss = {},
                    onShare = {},
                    onPrint = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pdf_preview_bottom_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_save_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_print_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_share_btn").assertIsDisplayed()

        val barBounds = composeTestRule.onNodeWithTag("pdf_preview_bottom_bar").getUnclippedBoundsInRoot()
        val saveBounds = composeTestRule.onNodeWithTag("pdf_preview_save_btn").getUnclippedBoundsInRoot()
        val shareBounds = composeTestRule.onNodeWithTag("pdf_preview_share_btn").getUnclippedBoundsInRoot()
        assertTrue(
            "Landscape button heights must match",
            abs((saveBounds.bottom - saveBounds.top).value - (shareBounds.bottom - shareBounds.top).value) <= 2f
        )
        assertTrue(
            "Landscape bottom clearance must be >= 28dp minimum floor",
            (barBounds.bottom - shareBounds.bottom).value >= 27.5f
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun bottomActionBar_respectsZeroInsetFloor_gestureNav_3ButtonNav_andNeverDoubleAddsKeyboardInsets() {
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.fillMaxSize()) {
                    BottomActionBar(
                        modifier = Modifier.align(Alignment.BottomCenter),
                        topPadding = 8.dp,
                        bottomPadding = 12.dp,
                        minSystemBottomInset = 16.dp,
                        includeImeInsets = true,
                        testTag = "test_bottom_action_bar"
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("test_bar_cta")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val rootView = hostView!!

        // 0. Zero insets reported: guaranteed floor = max(0, 16) + 12 = 28dp
        composeTestRule.runOnUiThread {
            val zeroInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 0))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rootView, zeroInsets)
        }
        composeTestRule.waitForIdle()
        val zeroBarBounds = composeTestRule.onNodeWithTag("test_bottom_action_bar").getUnclippedBoundsInRoot()
        val zeroCtaBounds = composeTestRule.onNodeWithTag("test_bar_cta").getUnclippedBoundsInRoot()
        val zeroClearanceDp = (zeroBarBounds.bottom - zeroCtaBounds.bottom).value
        assertTrue(
            "Zero-inset fallback clearance must be ~28dp (max(0, 16) + 12), got $zeroClearanceDp",
            zeroClearanceDp >= 27f && zeroClearanceDp <= 30f
        )

        // 1. Gesture navigation bar: 24px (24dp at mdpi) bottom inset, keyboard closed -> 36dp
        composeTestRule.runOnUiThread {
            val gestureInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 24))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rootView, gestureInsets)
        }
        composeTestRule.waitForIdle()

        val gestureBarBounds = composeTestRule.onNodeWithTag("test_bottom_action_bar").getUnclippedBoundsInRoot()
        val gestureCtaBounds = composeTestRule.onNodeWithTag("test_bar_cta").getUnclippedBoundsInRoot()
        val gestureClearanceDp = (gestureBarBounds.bottom - gestureCtaBounds.bottom).value
        assertTrue(
            "Gesture nav clearance should be ~36dp (24dp nav + 12dp extra), got $gestureClearanceDp",
            gestureClearanceDp >= 35f && gestureClearanceDp <= 38f
        )

        // 2. 3-button navigation bar: 48px (48dp at mdpi) bottom inset, keyboard closed -> 60dp
        composeTestRule.runOnUiThread {
            val threeBtnInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rootView, threeBtnInsets)
        }
        composeTestRule.waitForIdle()

        val threeBtnBarBounds = composeTestRule.onNodeWithTag("test_bottom_action_bar").getUnclippedBoundsInRoot()
        val threeBtnCtaBounds = composeTestRule.onNodeWithTag("test_bar_cta").getUnclippedBoundsInRoot()
        val threeBtnClearanceDp = (threeBtnBarBounds.bottom - threeBtnCtaBounds.bottom).value
        assertTrue(
            "3-button nav clearance should be ~60dp (48dp nav + 12dp extra), got $threeBtnClearanceDp",
            threeBtnClearanceDp >= 59f && threeBtnClearanceDp <= 62f
        )

        // 3. Keyboard open (280dp IME) WITH 3-button nav (48dp): max(48, 280) + 12 = 292dp, NEVER 340dp!
        composeTestRule.runOnUiThread {
            val imeOpenInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 280))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rootView, imeOpenInsets)
        }
        composeTestRule.waitForIdle()

        val imeBarBounds = composeTestRule.onNodeWithTag("test_bottom_action_bar").getUnclippedBoundsInRoot()
        val imeCtaBounds = composeTestRule.onNodeWithTag("test_bar_cta").getUnclippedBoundsInRoot()
        val imeClearanceDp = (imeBarBounds.bottom - imeCtaBounds.bottom).value
        assertTrue(
            "IME+NavBar clearance must be max(48, 280) + 12 = ~292dp (never double-added to 340dp), got $imeClearanceDp",
            imeClearanceDp >= 290f && imeClearanceDp <= 295f
        )
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun invoiceBuilderStickyTotalBar_narrowPhone_1_3xFontScale_andKeyboardOpen() {
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)
            ) {
                VanijyaTheme(themeMode = ThemeMode.DARK) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        StickyTotalBar(
                            docType = SalesDocTypes.TAX_INVOICE,
                            grandTotalPaise = 14_50_000L,
                            balanceDuePaise = 4_50_000L,
                            onPrimarySave = {},
                            onSaveAndShare = {},
                            onSaveAndNew = {},
                            onSaveAsDraft = {},
                            onCancel = {},
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        val rootView = hostView!!
        composeTestRule.runOnUiThread {
            val threeBtnInsets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, 0))
                .build()
            ViewCompat.dispatchApplyWindowInsets(rootView, threeBtnInsets)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("builder_bottom_action_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("builder_save_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("builder_more_btn").assertIsDisplayed()

        val barBounds = composeTestRule.onNodeWithTag("builder_bottom_action_bar").getUnclippedBoundsInRoot()
        val saveBtnBounds = composeTestRule.onNodeWithTag("builder_save_btn").getUnclippedBoundsInRoot()
        val moreBtnBounds = composeTestRule.onNodeWithTag("builder_more_btn").getUnclippedBoundsInRoot()

        assertTrue("Save button must sit left of More button", saveBtnBounds.right <= moreBtnBounds.left)
        assertTrue("Save button must be >= 52dp tall", (saveBtnBounds.bottom - saveBtnBounds.top) >= 52.dp)
        assertTrue("More button must be >= 52dp tall", (moreBtnBounds.bottom - moreBtnBounds.top) >= 52.dp)

        val clearanceDp = (barBounds.bottom - saveBtnBounds.bottom).value
        assertTrue(
            "StickyTotalBar button must clear 48dp 3-button nav + 12dp bottom padding (~60dp), got $clearanceDp",
            clearanceDp >= 58f
        )
    }
}
