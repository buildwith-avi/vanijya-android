package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.VbkBackupEngine
import com.example.core.backup.VbkBackupOptions
import com.example.core.backup.VbkDestinationMode
import com.example.core.backup.VbkRestoreEngine
import com.example.core.backup.VbkRestoreMode
import com.example.core.database.AppPreferencesState
import com.example.core.database.CompanyEntity
import com.example.core.database.FirmDataSummary
import com.example.core.database.FirmDeleteEngine
import com.example.core.database.FirmDeleteGuardResult
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.AppRole
import com.example.core.model.SalesDocTypes
import com.example.feature.settings.FirmDeleteCautionSheet
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileInputStream

/**
 * Verifies Change 4 (Safe Delete for Firms):
 * - Owner-only, active-firm, and last-firm guards
 * - Empty firm inspection vs data-bearing firm inspection
 * - Soft delete -> 30-day Recently Deleted -> exact Restore
 * - Atomic Permanent Delete across every table + exclusive media cleanup + zero orphan rows +
 *   PRAGMA integrity_check & foreign_key_check + minimal firm_activity_log (zero business data)
 * - 30-day startup auto-purge
 * - Single-firm `.vbk` backup & restore as New Business
 * - Caution sheet UI gating (exact firm name + checkbox + PIN verification)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FirmSafeDeleteRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun makeCompany(id: String, name: String, logoPath: String = ""): CompanyEntity {
        val now = 1_776_211_200_000L
        return CompanyEntity(
            id = id,
            companyId = id,
            businessName = name,
            legalName = "$name LLP",
            gstin = "27AABCS1429B1Z5",
            stateCode = "27",
            stateName = "Maharashtra",
            logoUri = logoPath,
            createdAt = now,
            updatedAt = now
        )
    }

    @Test
    fun guards_blockActiveFirm_lastFirm_andNonOwnerRoles() {
        val firmA = makeCompany("comp_a", "Alpha Traders")
        val firmB = makeCompany("comp_b", "Beta Enterprises")

        val staffGuard = FirmDeleteEngine.checkCanDeleteFirm("comp_b", "comp_a", listOf(firmA, firmB), AppRole.SALESPERSON)
        assertTrue(staffGuard is FirmDeleteGuardResult.Blocked)

        val lastGuard = FirmDeleteEngine.checkCanDeleteFirm("comp_a", "comp_other", listOf(firmA), AppRole.OWNER)
        assertTrue(lastGuard is FirmDeleteGuardResult.Blocked)

        val activeGuard = FirmDeleteEngine.checkCanDeleteFirm("comp_a", "comp_a", listOf(firmA, firmB), AppRole.OWNER)
        assertTrue(activeGuard is FirmDeleteGuardResult.Blocked)
        assertTrue((activeGuard as FirmDeleteGuardResult.Blocked).reason.contains("Switch", ignoreCase = true))

        val allowed = FirmDeleteEngine.checkCanDeleteFirm("comp_b", "comp_a", listOf(firmA, firmB), AppRole.OWNER)
        assertEquals(FirmDeleteGuardResult.Allowed, allowed)
    }

    @Test
    fun softDelete_restore_atomicPermanentDelete_integrityChecks_andOtherFirmUntouched() = runBlocking {
        val now = 1_776_211_200_000L
        val mediaDirB = File(context.filesDir, "company_media/comp_b").apply { mkdirs() }
        val exclusiveLogoB = File(mediaDirB, "logo_b.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val mediaDirA = File(context.filesDir, "company_media/comp_a").apply { mkdirs() }
        val logoA = File(mediaDirA, "logo_a.png").apply { writeBytes(byteArrayOf(9, 8, 7, 6)) }

        val firmA = makeCompany("comp_a", "Alpha Traders", logoA.absolutePath)
        val firmB = makeCompany("comp_b", "Beta Enterprises", exclusiveLogoB.absolutePath)
        val emptyFirmC = makeCompany("comp_c", "Empty Branch")

        db.coreDao().upsertCompany(firmA)
        db.coreDao().upsertCompany(firmB)
        db.coreDao().upsertCompany(emptyFirmC)

        db.step2Dao().upsertParty(PartyEntity(id = "p_a", companyId = "comp_a", name = "Alpha Customer", createdAt = now, updatedAt = now))
        db.step2Dao().upsertParty(PartyEntity(id = "p_b", companyId = "comp_b", name = "Beta Secret Customer", createdAt = now, updatedAt = now))
        db.step2Dao().upsertItem(ItemEntity(id = "i_b", companyId = "comp_b", name = "Beta Widget", createdAt = now, updatedAt = now))
        db.step3ADao().upsertTxn(
            TxnEntity(
                id = "t_b",
                companyId = "comp_b",
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV/B/001",
                txnDate = now,
                partyId = "p_b",
                partyName = "Beta Secret Customer",
                grandTotalPaise = 118_000L,
                createdAt = now,
                updatedAt = now
            )
        )

        assertTrue(FirmDeleteEngine.inspectFirmData(context, db, "comp_c").isEmpty)
        val summaryB = FirmDeleteEngine.inspectFirmData(context, db, "comp_b")
        assertFalse(summaryB.isEmpty)
        assertEquals(1L, summaryB.partiesCount)
        assertEquals(1L, summaryB.itemsCount)
        assertEquals(1L, summaryB.documentsCount)

        // 1. Soft-delete Firm B -> disappears from active companies, appears in Recently Deleted
        val softResult = FirmDeleteEngine.softDeleteFirm(context, db, "comp_b", "comp_a", AppRole.OWNER, nowMs = now)
        assertTrue(softResult.isSuccess)
        assertFalse(db.coreDao().getCompaniesNow().any { it.id == "comp_b" })
        val deletedList = db.coreDao().getRecentlyDeletedCompaniesNow()
        assertEquals(1, deletedList.size)
        assertEquals("comp_b", deletedList.first().id)
        assertEquals(30, FirmDeleteEngine.daysRemainingBeforePurge(deletedList.first().deletedAtMs!!, now))

        // 2. Restore Firm B -> back in active firms with every record intact
        val restoreResult = FirmDeleteEngine.restoreFirm(db, "comp_b", AppRole.OWNER, nowMs = now + 5000L)
        assertTrue(restoreResult.isSuccess)
        assertTrue(db.coreDao().getCompaniesNow().any { it.id == "comp_b" })
        assertEquals(0, db.coreDao().getRecentlyDeletedCompaniesNow().size)
        assertEquals(1L, FirmDeleteEngine.inspectFirmData(context, db, "comp_b").documentsCount)

        // 3. Soft-delete again, then Permanently Delete Firm B
        FirmDeleteEngine.softDeleteFirm(context, db, "comp_b", "comp_a", AppRole.OWNER, nowMs = now + 10_000L)
        val purgeResult = FirmDeleteEngine.permanentlyDeleteFirm(
            context = context,
            database = db,
            companyId = "comp_b",
            actorRole = AppRole.OWNER,
            activeCompanyId = "comp_a",
            nowMs = now + 20_000L
        )
        assertTrue(purgeResult.isSuccess)

        val remaining = FirmDeleteEngine.countRemainingRowsForCompany(db, "comp_b")
        assertTrue("Expected zero remaining rows for purged firm, found $remaining", remaining.isEmpty())

        assertFalse("Exclusive logo for comp_b must be deleted", exclusiveLogoB.exists())
        assertTrue("Firm A logo must remain untouched", logoA.exists())
        assertTrue("Firm A must remain in active companies", db.coreDao().getCompaniesNow().any { it.id == "comp_a" })
        assertEquals(1L, FirmDeleteEngine.inspectFirmData(context, db, "comp_a").partiesCount)

        val logs = db.coreDao().getFirmActivityLogsNow()
        assertTrue(logs.any { it.action == "PERMANENTLY_DELETED" && it.firmName == "Beta Enterprises" })
        assertTrue(logs.none { it.summaryCounts.contains("Beta Secret Customer") || it.summaryCounts.contains("INV/B/001") })

        val sqlDb = db.openHelper.readableDatabase
        sqlDb.query("PRAGMA integrity_check").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("ok", c.getString(0).lowercase())
        }
        sqlDb.query("PRAGMA foreign_key_check").use { c ->
            assertEquals("Expected zero foreign key violations after purge", 0, c.count)
        }
    }

    @Test
    fun startupAutoPurge_purgesFirmsPast30DayRetention_andKeepsRecentOnes() = runBlocking {
        val now = 1_776_211_200_000L
        val firmActive = makeCompany("comp_keep", "Keep Corp")
        val firmRecentDel = makeCompany("comp_recent", "Recent Deleted")
        val firmExpiredDel = makeCompany("comp_expired", "Expired Deleted")
        db.coreDao().upsertCompany(firmActive)
        db.coreDao().upsertCompany(firmRecentDel)
        db.coreDao().upsertCompany(firmExpiredDel)

        FirmDeleteEngine.softDeleteFirm(context, db, "comp_recent", "comp_keep", AppRole.OWNER, nowMs = now - 10 * 86_400_000L)
        FirmDeleteEngine.softDeleteFirm(context, db, "comp_expired", "comp_keep", AppRole.OWNER, nowMs = now - 31 * 86_400_000L)

        val outcome = FirmDeleteEngine.purgeExpiredDeletedFirms(context, db, nowMs = now)
        assertEquals(listOf("comp_expired"), outcome.purgedCompanyIds)
        assertTrue(FirmDeleteEngine.countRemainingRowsForCompany(db, "comp_expired").isEmpty())
        assertEquals(1, db.coreDao().getRecentlyDeletedCompaniesNow().size)
        assertEquals("comp_recent", db.coreDao().getRecentlyDeletedCompaniesNow().first().id)
    }

    @Test
    fun singleFirmBackup_createsStandaloneVbk_thatRestoresAsNewBusiness() = runBlocking {
        val now = 1_776_211_200_000L
        val firmA = makeCompany("comp_a", "Alpha Traders")
        val firmB = makeCompany("comp_b", "Beta Standalone")
        db.coreDao().upsertCompany(firmA)
        db.coreDao().upsertCompany(firmB)
        db.step2Dao().upsertParty(PartyEntity(id = "p_a", companyId = "comp_a", name = "Alpha Party", createdAt = now, updatedAt = now))
        db.step2Dao().upsertParty(PartyEntity(id = "p_b", companyId = "comp_b", name = "Beta Party", createdAt = now, updatedAt = now))

        val outVbk = File(context.cacheDir, "single_firm_beta.vbk")
        val backupRes = VbkBackupEngine.createBackup(
            context = context,
            database = db,
            prefs = AppPreferencesState(activeCompanyId = "comp_a"),
            options = VbkBackupOptions(
                companyId = firmB.id,
                businessName = firmB.businessName,
                includeMedia = true,
                encryptWithPassword = false,
                destinationMode = VbkDestinationMode.SAF_FILE,
                outputFileOverride = outVbk,
                singleCompanyOnlyId = "comp_b"
            )
        )
        assertEquals(1, backupRes.manifest.companies.size)
        assertEquals("comp_b", backupRes.manifest.companies.first().id)
        assertTrue(outVbk.exists() && outVbk.length() > 0L)

        // Permanently delete comp_b from database
        FirmDeleteEngine.permanentlyDeleteFirm(context, db, "comp_b", AppRole.OWNER, "comp_a", nowMs = now + 1000L)
        assertTrue(FirmDeleteEngine.countRemainingRowsForCompany(db, "comp_b").isEmpty())

        // Restore the single-firm backup as a New Business -> Alpha remains intact & Beta is back!
        val session = VbkRestoreEngine.prepareRestoreSession(
            context = context,
            sourceFileName = outVbk.name,
            sourceSizeBytes = outVbk.length(),
            inputProvider = { FileInputStream(outVbk) },
            password = null,
            currentDatabase = db
        )
        try {
            val restoreRes = VbkRestoreEngine.executeRestore(
                context = context,
                liveDatabase = db,
                currentPrefs = AppPreferencesState(activeCompanyId = "comp_a"),
                session = session,
                mode = VbkRestoreMode.NEW_BUSINESS,
                createSafetySnapshot = false,
                strictReconciliation = false
            )
            assertEquals(VbkRestoreMode.NEW_BUSINESS, restoreRes.mode)
            val companiesAfter = db.coreDao().getCompaniesNow()
            assertTrue(companiesAfter.any { it.businessName == "Alpha Traders" })
            assertTrue(companiesAfter.any { it.businessName.contains("Beta Standalone") })
        } finally {
            session.cleanup()
            outVbk.delete()
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun cautionSheet_enforcesExactName_checkbox_andPinBeforeEnablingDelete() {
        val firm = makeCompany("comp_b", "Beta Enterprises")
        val summary = FirmDataSummary(
            companyId = "comp_b",
            businessName = "Beta Enterprises",
            partiesCount = 12,
            itemsCount = 45,
            documentsCount = 30,
            paymentsCount = 18,
            storageBytes = 256_000L
        )
        var confirmed = false

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                FirmDeleteCautionSheet(
                    company = firm,
                    summary = summary,
                    hasPinLock = true,
                    biometricEnabled = false,
                    onBackupSingleFirm = { _, _, _, cb -> cb(true, "Backed up") },
                    onVerifyPin = { pin, cb -> cb(pin == "123456") },
                    onBiometricVerify = { cb -> cb(false) },
                    onDismiss = {},
                    onConfirmDelete = { confirmed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("firm_delete_coral_warning").assertIsDisplayed()
        composeTestRule.onNodeWithTag("firm_delete_confirm_btn").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("firm_delete_name_input").performTextInput("Beta Enterprises")
        composeTestRule.onNodeWithTag("firm_delete_understand_checkbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("firm_delete_confirm_btn").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("firm_delete_pin_input").performTextInput("123456")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("firm_delete_confirm_btn").assertIsEnabled()
        composeTestRule.onNodeWithTag("firm_delete_confirm_btn").performClick()
        assertTrue(confirmed)
    }
}
