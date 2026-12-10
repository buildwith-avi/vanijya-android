package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CompanyEntity
import com.example.core.database.DataIntegrityEngine
import com.example.core.database.DataIntegrityReport
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyNoteEntity
import com.example.core.database.SampleBusinessSeeder
import com.example.core.database.ThemeMode
import com.example.core.database.TxnLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.ReconciliationReport
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.pdf.BarcodeLabelPrintConfig
import com.example.core.pdf.BarcodeLabelsAndCataloguePdfGenerator
import com.example.core.pdf.CatalogueLayoutMode
import com.example.core.pdf.DigitalCatalogueConfig
import com.example.core.pdf.LabelPrintItem
import com.example.core.pdf.LabelSheetLayout
import com.example.feature.items.BarcodeLabelsScreen
import com.example.feature.items.DigitalCatalogueScreen
import com.example.feature.parties.PartyNotesFollowUpsCard
import com.example.feature.settings.DataIntegritySubScreen
import com.example.feature.settings.OfflineHelpCatalog
import com.example.feature.settings.OfflineHelpCentreSubScreen
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class Step9BPartDERobolectricTest {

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

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = "c1",
        companyId = "c1",
        businessName = "A.K. Enterprises",
        legalName = "A.K. Enterprises Pvt. Ltd.",
        ownerName = "Amit Kulkarni",
        address = "14 Linking Road, Bandra West, Mumbai 400050",
        phone = "9820012345",
        email = "billing@akenterprises.local",
        gstin = "27AABCA1234F1Z5",
        pan = "AABCA1234F",
        stateCode = "27",
        stateName = "Maharashtra",
        upiId = "ak.enterprises@upi",
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L
    )

    private fun sampleItems(): List<ItemEntity> {
        val now = 1_700_000_000_000L
        return listOf(
            ItemEntity(
                id = "it_1", companyId = "c1", name = "Thermal Receipt Roll 80mm (Pack of 10)",
                itemCode = "TR-8010", barcode = "8901001001015", hsnSacCode = "4811",
                categoryName = "POS Supplies", primaryUnit = "PKT",
                salePricePaise = 100_000L, purchasePricePaise = 72_000L, mrpPaise = 120_000L,
                taxRateBps = 1800, openingStockQty = 50L, currentStockQty = 30L, minStockAlertQty = 15L,
                createdAt = now, updatedAt = now
            ),
            ItemEntity(
                id = "it_2", companyId = "c1", name = "Wireless 2D Barcode Scanner",
                itemCode = "BS-2D01", barcode = "8901001001022", hsnSacCode = "8471",
                categoryName = "Hardware", primaryUnit = "PCS",
                salePricePaise = 250_000L, purchasePricePaise = 185_000L, mrpPaise = 299_900L,
                taxRateBps = 1800, openingStockQty = 12L, currentStockQty = 16L, minStockAlertQty = 5L,
                createdAt = now, updatedAt = now
            ),
            ItemEntity(
                id = "it_3", companyId = "c1", name = "Premium Basmati Rice 25kg Bag",
                itemCode = "BR-25KG", barcode = "8901001001039", hsnSacCode = "1006",
                categoryName = "Groceries", primaryUnit = "BAG",
                salePricePaise = 200_000L, purchasePricePaise = 165_000L, mrpPaise = 230_000L,
                taxRateBps = 500, openingStockQty = 20L, currentStockQty = 0L, minStockAlertQty = 10L,
                createdAt = now, updatedAt = now
            ),
            ItemEntity(
                id = "it_4", companyId = "c1", name = "Bluetooth 58mm Thermal Printer",
                itemCode = "TP-58BT", barcode = "8901001001053", hsnSacCode = "8443",
                categoryName = "Hardware", primaryUnit = "PCS",
                salePricePaise = 320_000L, purchasePricePaise = 240_000L, mrpPaise = 380_000L,
                taxRateBps = 1800, openingStockQty = 4L, currentStockQty = 4L, minStockAlertQty = 5L,
                createdAt = now, updatedAt = now
            )
        )
    }

    // ------------------------------------------------------------------------
    // 1. BARCODE & PRICE LABELS PDF GENERATOR (A4 24/40/65-up & Thermal 50x25mm)
    // ------------------------------------------------------------------------

    @Test
    fun barcodeLabelsPdfGeneratesMultiPageA4AndThermalLayouts() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val company = sampleCompany()
        val items = sampleItems()

        // A4 24-up with 28 labels -> 2 pages
        val res24 = BarcodeLabelsAndCataloguePdfGenerator.generateBarcodeLabelsPdf(
            context = context,
            company = company,
            items = listOf(LabelPrintItem(items[0], 14), LabelPrintItem(items[1], 14)),
            config = BarcodeLabelPrintConfig(
                layout = LabelSheetLayout.A4_24_UP,
                showBusinessName = true,
                showMrp = true,
                showHsnGst = true,
                showCutGuides = true
            )
        )
        assertTrue(res24.file.exists() && res24.file.length() > 0L)
        assertEquals(2, res24.pageCount)
        assertTrue(res24.audit.renderedTextChunks.any { it.contains("Thermal Receipt Roll") })

        // A4 40-up & 65-up
        val res40 = BarcodeLabelsAndCataloguePdfGenerator.generateBarcodeLabelsPdf(
            context = context,
            company = company,
            items = listOf(LabelPrintItem(items[0], 40)),
            config = BarcodeLabelPrintConfig(layout = LabelSheetLayout.A4_40_UP)
        )
        assertEquals(1, res40.pageCount)
        assertTrue(res40.file.length() > 0L)

        val res65 = BarcodeLabelsAndCataloguePdfGenerator.generateBarcodeLabelsPdf(
            context = context,
            company = company,
            items = listOf(LabelPrintItem(items[1], 70)),
            config = BarcodeLabelPrintConfig(layout = LabelSheetLayout.A4_65_UP)
        )
        assertEquals(2, res65.pageCount)
        assertTrue(res65.file.length() > 0L)

        // Thermal 50x25 mm roll -> 1 label per page
        val resThermal = BarcodeLabelsAndCataloguePdfGenerator.generateBarcodeLabelsPdf(
            context = context,
            company = company,
            items = listOf(LabelPrintItem(items[0], 3)),
            config = BarcodeLabelPrintConfig(layout = LabelSheetLayout.THERMAL_50X25)
        )
        assertTrue(resThermal.file.exists() && resThermal.file.length() > 0L)
        assertEquals(3, resThermal.pageCount)
    }

    // ------------------------------------------------------------------------
    // 2. DIGITAL PRODUCT CATALOGUE PDF GENERATOR (PHOTO GRID & PRICE LIST)
    // ------------------------------------------------------------------------

    @Test
    fun digitalProductCatalogueGeneratesPhotoGridAndPriceListWithUpiQr() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val company = sampleCompany()
        val manyItems = (1..10).map { idx ->
            sampleItems()[idx % sampleItems().size].copy(
                id = "cat_it_$idx",
                name = "Wholesale Product #$idx",
                itemCode = "SKU-00$idx"
            )
        }

        val gridResult = BarcodeLabelsAndCataloguePdfGenerator.generateProductCataloguePdf(
            context = context,
            company = company,
            items = manyItems,
            config = DigitalCatalogueConfig(
                title = "Festive Wholesale Catalogue",
                subtitle = "Hardware & POS Supplies",
                layoutMode = CatalogueLayoutMode.PHOTO_GRID,
                showUpiQr = true,
                showHsnGst = true,
                showStockStatus = true
            )
        )
        assertTrue(gridResult.file.exists() && gridResult.file.length() > 0L)
        assertTrue("Expected multi-page photo grid catalogue", gridResult.pageCount >= 2)
        assertTrue(gridResult.audit.renderedTextChunks.any { it.contains("Festive Wholesale Catalogue") })

        val priceListResult = BarcodeLabelsAndCataloguePdfGenerator.generateProductCataloguePdf(
            context = context,
            company = company,
            items = manyItems,
            config = DigitalCatalogueConfig(
                title = "Dealer Price List",
                layoutMode = CatalogueLayoutMode.PRICE_LIST,
                showUpiQr = true,
                showVanijyaFooter = true
            )
        )
        assertTrue(priceListResult.file.exists() && priceListResult.file.length() > 0L)
        assertTrue(priceListResult.pageCount >= 1)
        assertTrue(priceListResult.audit.renderedTextChunks.any { it.contains("Dealer Price List") })
    }

    // ------------------------------------------------------------------------
    // 3. SAMPLE BUSINESS ISOLATION + DATA INTEGRITY ENGINE + ORPHAN REPAIR
    // ------------------------------------------------------------------------

    @Test
    fun sampleBusinessIsReconciledAndDeletionPreservesRealCompanyData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            // Seed a real user business first
            val now = System.currentTimeMillis()
            val realCompany = sampleCompany()
            db.coreDao().upsertCompany(realCompany)
            db.step2Dao().upsertParty(
                PartyEntity(
                    id = "real_p1", companyId = realCompany.id, name = "Real Customer Ltd",
                    partyType = "CUSTOMER", phone = "9811111111",
                    openingBalancePaise = 0L, currentBalancePaise = 0L,
                    createdAt = now, updatedAt = now
                )
            )

            // Seed isolated Sample Business
            val seeded = SampleBusinessSeeder.seedSampleBusiness(db, now)
            assertEquals(SampleBusinessSeeder.SAMPLE_COMPANY_ID, seeded.id)

            // Full Data Integrity check on Sample Business must be 100% healthy!
            val sampleReport = DataIntegrityEngine.runFullDiagnostics(
                context = context,
                db = db,
                companyId = SampleBusinessSeeder.SAMPLE_COMPANY_ID
            )
            assertTrue("SQLite PRAGMA integrity_check must pass", sampleReport.sqliteIntegrityOk)
            assertEquals(0, sampleReport.foreignKeyViolationCount)
            assertEquals(0, sampleReport.partyBalanceMismatches)
            assertEquals(0, sampleReport.stockQtyMismatches)
            assertEquals(0, sampleReport.orphanTxnLineCount)
            assertEquals(0, sampleReport.negativeStockItemCount)
            assertTrue("Sample business should be 100% healthy", sampleReport.isHealthy)

            // Verify sample party notes exist & due follow-up query works
            val notes = db.step9BDao().observePartyNotesForCompany(SampleBusinessSeeder.SAMPLE_COMPANY_ID).first()
            assertEquals(3, notes.size)
            val dueNow = db.step9BDao().getDueFollowUpsNow(SampleBusinessSeeder.SAMPLE_COMPANY_ID, now)
            assertEquals(1, dueNow.size)

            // Inject an orphan txn_line into sample company and verify detection + repair
            db.step3ADao().upsertTxnLines(
                listOf(
                    TxnLineEntity(
                        id = "orphan_line_1",
                        companyId = SampleBusinessSeeder.SAMPLE_COMPANY_ID,
                        txnId = "non_existent_txn_id",
                        lineIndex = 0,
                        itemId = "",
                        itemName = "Orphan Ghost Item",
                        qty = 1L,
                        unitPricePaise = 10_000L,
                        taxablePaise = 10_000L,
                        lineTotalPaise = 10_000L,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            )
            val afterOrphan = DataIntegrityEngine.runFullDiagnostics(context, db, SampleBusinessSeeder.SAMPLE_COMPANY_ID)
            assertEquals(1, afterOrphan.orphanTxnLineCount)
            assertFalse(afterOrphan.isHealthy)

            val repairedCount = DataIntegrityEngine.repairOrphanTxnLines(db, SampleBusinessSeeder.SAMPLE_COMPANY_ID)
            assertEquals(1, repairedCount)
            val afterRepair = DataIntegrityEngine.runFullDiagnostics(context, db, SampleBusinessSeeder.SAMPLE_COMPANY_ID)
            assertEquals(0, afterRepair.orphanTxnLineCount)
            assertTrue(afterRepair.isHealthy)

            // Rebuild FTS4 & optimize database succeed cleanly
            assertTrue(DataIntegrityEngine.rebuildSearchIndexes(db))
            assertTrue(DataIntegrityEngine.optimizeDatabase(db))

            // Delete Sample Business -> must wipe sample company completely and leave real company untouched!
            assertTrue(SampleBusinessSeeder.deleteSampleBusiness(db))
            val remainingCompanies = db.coreDao().getCompaniesNow()
            assertEquals(1, remainingCompanies.size)
            assertEquals(realCompany.id, remainingCompanies.first().id)

            val remainingRealParties = db.step3ADao().getAllPartiesNow(realCompany.id)
            assertEquals(1, remainingRealParties.size)
            assertEquals("Real Customer Ltd", remainingRealParties.first().name)

            val remainingSampleParties = db.step3ADao().getAllPartiesNow(SampleBusinessSeeder.SAMPLE_COMPANY_ID)
            assertTrue(remainingSampleParties.isEmpty())
            val remainingSampleNotes = db.step9BDao().observePartyNotesForCompany(SampleBusinessSeeder.SAMPLE_COMPANY_ID).first()
            assertTrue(remainingSampleNotes.isEmpty())
        } finally {
            db.close()
        }
    }

    // ------------------------------------------------------------------------
    // 4. OFFLINE HELP CATALOG SEARCH & PARTY NOTES COMPOSABLE INTERACTION
    // ------------------------------------------------------------------------

    @Test
    fun offlineHelpCatalogCoversAllCategoriesAndMatchesKeywords() {
        assertTrue(OfflineHelpCatalog.articles.size >= 10)
        val gstHits = OfflineHelpCatalog.filter("GSTR", "All")
        assertTrue(gstHits.isNotEmpty())
        val backupHits = OfflineHelpCatalog.filter("vbk", "Backup & Security")
        assertTrue(backupHits.isNotEmpty())
        val emptyHits = OfflineHelpCatalog.filter("nonexistent_xyz_keyword", "All")
        assertTrue(emptyHits.isEmpty())
    }

    @Test
    fun partyNotesFollowUpsCardAllowsAddingAndTogglingNotes() {
        var addedText = ""
        var addedFollowUp: Long? = null
        var toggledId = ""
        var toggledState = false

        val party = PartyEntity(
            id = "p1", companyId = "c1", name = "Sharma Supermart",
            partyType = "CUSTOMER", createdAt = 1L, updatedAt = 1L
        )
        val existingNote = PartyNoteEntity(
            id = "n1", companyId = "c1", partyId = "p1", partyName = "Sharma Supermart",
            noteText = "Confirm cheque clearance",
            followUpAtMs = System.currentTimeMillis() + 86_400_000L,
            isCompleted = false, createdBy = "Owner", createdAt = 1L, updatedAt = 1L
        )

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                GlassBackgroundBox {
                    PartyNotesFollowUpsCard(
                        party = party,
                        notes = listOf(existingNote),
                        canCreateOrEdit = true,
                        onAddNote = { text, due ->
                            addedText = text
                            addedFollowUp = due
                        },
                        onToggleCompleted = { id, done ->
                            toggledId = id
                            toggledState = done
                        },
                        onDeleteNote = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("party_detail_notes_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirm cheque clearance").assertIsDisplayed()

        // Toggle existing note completed
        composeTestRule.onNodeWithTag("party_note_toggle_n1").performClick()
        assertEquals("n1", toggledId)
        assertTrue(toggledState)

        // Open composer and save a new follow-up note
        composeTestRule.onNodeWithTag("party_detail_add_note_btn").performClick()
        composeTestRule.onNodeWithTag("party_note_input").performTextInput("Call for ₹23,600 NEFT")
        composeTestRule.onNodeWithTag("party_note_offset_7").performClick()
        composeTestRule.onNodeWithTag("party_note_save_btn").performClick()

        assertEquals("Call for ₹23,600 NEFT", addedText)
        assertNotNull(addedFollowUp)
    }

    // ------------------------------------------------------------------------
    // 5. 1.3x FONT SCALE VISUAL SCREENSHOT VERIFICATION (Light, Dark, AMOLED)
    // ------------------------------------------------------------------------

    @Test
    fun screenshotBarcodeLabelsLight13x() {
        lateinit var rootView: View
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                    rootView = LocalView.current
                    BarcodeLabelsScreen(
                        company = sampleCompany(),
                        items = sampleItems(),
                        decimals = 2,
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("labels_generate_pdf_btn").assertIsDisplayed()
        saveScreenshot(rootView, "step9b_barcode_labels_light_1_3x.png")
    }

    @Test
    fun screenshotDigitalCatalogueDark13x() {
        lateinit var rootView: View
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = ThemeMode.DARK) {
                    rootView = LocalView.current
                    DigitalCatalogueScreen(
                        company = sampleCompany(),
                        items = sampleItems(),
                        decimals = 2,
                        showVanijyaFooter = true,
                        onBack = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("catalogue_generate_btn").assertIsDisplayed()
        saveScreenshot(rootView, "step9b_digital_catalogue_dark_1_3x.png")
    }

    @Test
    fun screenshotDataIntegrityAmoled13x() {
        lateinit var rootView: View
        val report = DataIntegrityReport(
            sqliteIntegrityOk = true,
            sqliteIntegrityMessage = "ok",
            foreignKeyViolationCount = 0,
            reconciliationReport = ReconciliationReport(
                checkedAtMs = System.currentTimeMillis(),
                partyRows = emptyList(),
                stockRows = emptyList()
            ),
            orphanTxnLineCount = 0,
            negativeStockItemCount = 0,
            missingDocNumberCount = 0,
            databaseSizeBytes = 512L * 1024L,
            schemaVersion = VanijyaDatabase.CURRENT_SCHEMA_VERSION
        )
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = ThemeMode.AMOLED) {
                    rootView = LocalView.current
                    GlassBackgroundBox {
                        DataIntegritySubScreen(
                            companies = listOf(sampleCompany()),
                            activeCompanyId = "c1",
                            integrityReport = report,
                            showBackButton = true,
                            listState = rememberLazyListState(),
                            onBack = {},
                            onRunDiagnostics = {},
                            onRepairBalancesAndOrphans = { cb -> cb(true, "Healthy") },
                            onRebuildSearchIndexes = { cb -> cb(true, "Rebuilt") },
                            onOptimizeDatabase = { cb -> cb(true, "Optimized") },
                            onLoadSampleBusiness = { cb -> cb(true, "Loaded") },
                            onDeleteSampleBusiness = { cb -> cb(true, "Removed") },
                            onSwitchToSampleBusiness = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("integrity_run_check_btn").assertIsDisplayed()
        saveScreenshot(rootView, "step9b_data_integrity_amoled_1_3x.png")
    }

    @Test
    fun screenshotHelpCentreDark13x() {
        lateinit var rootView: View
        composeTestRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = ThemeMode.DARK) {
                    rootView = LocalView.current
                    GlassBackgroundBox {
                        OfflineHelpCentreSubScreen(
                            showBackButton = true,
                            listState = rememberLazyListState(),
                            onBack = {},
                            onNavigateToRoute = {}
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("help_search_input").assertIsDisplayed()
        saveScreenshot(rootView, "step9b_help_centre_dark_1_3x.png")
    }
}
