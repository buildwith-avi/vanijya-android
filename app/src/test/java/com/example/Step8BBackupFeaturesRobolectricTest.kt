package com.example

import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.inspector.WindowInspector
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.AutoBackupEngine
import com.example.core.backup.AutoBackupFrequency
import com.example.core.backup.AutoBackupPasswordVault
import com.example.core.backup.AutoBackupRunOutcome
import com.example.core.backup.AutoBackupSettings
import com.example.core.backup.BackupHealthCalculator
import com.example.core.backup.BackupHealthLevel
import com.example.core.backup.DuplicateHandlingPolicy
import com.example.core.backup.ExportDataDomain
import com.example.core.backup.ImportDataDomain
import com.example.core.backup.LightweightTabularReader
import com.example.core.backup.ParsedTabularSheet
import com.example.core.backup.TabularFileFormat
import com.example.core.backup.TabularImportExportEngine
import com.example.core.backup.VbkBackupEngine
import com.example.core.backup.VbkBackupOptions
import com.example.core.backup.VbkDestinationMode
import com.example.core.backup.VbkErrorCode
import com.example.core.backup.VbkException
import com.example.core.backup.VbkRestoreEngine
import com.example.core.backup.VbkRestoreMode
import com.example.core.backup.VyaparImportEngine
import com.example.core.backup.VyaparImportPreview
import com.example.core.backup.VyaparRowPreview
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.BackupLogEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.CoreRepository
import com.example.core.database.EmployeeEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.RestoreLogEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.FinanceAlertNotificationHelper
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.StreamingTabularFileWriter
import com.example.core.security.PinHasher
import com.example.feature.onboarding.OnboardingFlowStage
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.settings.BackupRestoreSubScreen
import com.example.feature.settings.SettingsBackupRestoreProps
import com.example.feature.settings.SettingsReconciliationProps
import com.example.feature.settings.Step8BBackupToolsProps
import com.example.feature.settings.VbkRestoreUiStage
import com.example.feature.settings.VbkRestoreUiState
import com.example.feature.settings.VyaparImportWizardSheet
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Calendar
import java.util.UUID
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step8BBackupFeaturesRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private val openDbs = mutableListOf<VanijyaDatabase>()
    private val tempDirs = mutableListOf<File>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(context as android.app.Application).grantPermissions(
            android.Manifest.permission.POST_NOTIFICATIONS
        )
        AutoBackupPasswordVault.clearPassword(context)
        context.getSharedPreferences("vanijya_step5b_alerts", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("vanijya_app_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        openDbs.forEach { runCatching { it.close() } }
        openDbs.clear()
        tempDirs.forEach { runCatching { it.deleteRecursively() } }
        tempDirs.clear()
        AutoBackupPasswordVault.clearPassword(context)
    }

    private fun createTempDir(prefix: String): File =
        File(context.cacheDir, "${prefix}_${UUID.randomUUID()}").apply {
            mkdirs()
            tempDirs += this
        }

    private fun createDiskDb(name: String): VanijyaDatabase {
        context.deleteDatabase(name)
        val db = Room.databaseBuilder(context, VanijyaDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
        openDbs += db
        return db
    }

    private fun createRepo(db: VanijyaDatabase): CoreRepository = CoreRepository(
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
        database = db
    )

    private fun epoch(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private suspend fun seedBusinessDataset(
        db: VanijyaDatabase,
        companyId: String,
        businessName: String,
        gstin: String = "27AABCK1234F1Z5"
    ) {
        val now = epoch(2026, 4, 15)
        db.coreDao().upsertCompany(
            CompanyEntity(
                id = companyId,
                companyId = companyId,
                businessName = businessName,
                legalName = businessName,
                address = "14 MG Road, Pune",
                phone = "9822001122",
                email = "accounts@example.in",
                gstin = gstin,
                pan = "AABCK1234F",
                stateCode = "27",
                stateName = "Maharashtra",
                businessType = "Trading",
                gstMode = "REGULAR_GST",
                fyStartMonth = 4,
                createdAt = now,
                updatedAt = now
            )
        )
        val hashed = PinHasher.hashPin("123456")
        db.coreDao().upsertUser(
            AppUserEntity(
                id = "usr_$companyId",
                companyId = companyId,
                fullName = "Rajesh Owner",
                role = "OWNER",
                pinHash = hashed.hashHex,
                pinSalt = hashed.saltHex,
                isActive = true,
                createdAt = now,
                updatedAt = now
            )
        )
        val partyId = "pty_$companyId"
        db.step2Dao().upsertParty(
            PartyEntity(
                id = partyId,
                companyId = companyId,
                name = "Deccan Traders",
                partyType = "CUSTOMER",
                phone = "9820112233",
                gstin = "27AABCD1234E1Z5",
                stateCode = "27",
                stateName = "Maharashtra",
                openingBalancePaise = 500_000L,
                currentBalancePaise = 500_000L,
                creditDays = 30,
                createdAt = now,
                updatedAt = now
            )
        )
        db.step2Dao().upsertPartyLedgerEntry(
            PartyLedgerEntryEntity(
                id = "ple_$companyId",
                companyId = companyId,
                partyId = partyId,
                entryDate = now,
                voucherType = "OPENING_BALANCE",
                voucherNumber = "OB-1",
                debitPaise = 500_000L,
                creditPaise = 0L,
                runningBalancePaise = 500_000L,
                createdAt = now,
                updatedAt = now
            )
        )
        val itemId = "itm_$companyId"
        db.step2Dao().upsertItem(
            ItemEntity(
                id = itemId,
                companyId = companyId,
                name = "Copper Cable 2.5mm",
                itemCode = "CC-25",
                hsnSacCode = "8544",
                categoryName = "Electrical",
                primaryUnit = "ROLL",
                salePricePaise = 180_000L,
                purchasePricePaise = 140_000L,
                mrpPaise = 200_000L,
                taxRateBps = 1800,
                openingStockQty = 20L,
                currentStockQty = 20L,
                minStockAlertQty = 5L,
                createdAt = now,
                updatedAt = now
            )
        )
        db.step2Dao().upsertStockLedgerEntry(
            StockLedgerEntity(
                id = "sle_$companyId",
                companyId = companyId,
                itemId = itemId,
                itemName = "Copper Cable 2.5mm",
                warehouseId = "wh_main",
                warehouseName = "Main Warehouse",
                movementDate = now,
                movementType = "OPENING",
                voucherNumber = "OB-STK-1",
                qtyDelta = 20L,
                closingQty = 20L,
                unitRatePaise = 140_000L,
                remarks = "Opening stock",
                createdAt = now,
                updatedAt = now
            )
        )
        db.step3ADao().upsertTxn(
            TxnEntity(
                id = "txn_$companyId",
                companyId = companyId,
                docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV/26-27/0001",
                txnDate = now,
                partyId = partyId,
                partyName = "Deccan Traders",
                partyGstin = "27AABCD1234E1Z5",
                taxableSubtotalPaise = 100_000L,
                cgstTotalPaise = 9_000L,
                sgstTotalPaise = 9_000L,
                totalTaxPaise = 18_000L,
                grandTotalPaise = 118_000L,
                paidAmountPaise = 118_000L,
                balanceAmountPaise = 0L,
                status = "Paid",
                createdAt = now,
                updatedAt = now
            )
        )
        db.step6ADao().upsertEmployee(
            EmployeeEntity(
                id = "emp_$companyId",
                companyId = companyId,
                employeeCode = "EMP-01",
                fullName = "Anita Deshmukh",
                phone = "9876543210",
                department = "Accounts",
                role = "Senior Accountant",
                salaryType = "MONTHLY",
                joiningDateMs = now,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    // -------------------------------------------------------------------------
    // TEST 1: First-run restore end-to-end on a fresh install (no PIN gate ->
    // real restore -> set new PIN & biometric -> onboardingCompleted = true)
    // -------------------------------------------------------------------------
    @Test
    fun test1_firstRunRestoreEndToEnd_noPinPromptAndOpensDashboard() { runBlocking {
        val workDir = createTempDir("step8b_firstrun")
        val sourceDb = createDiskDb("step8b_src_${UUID.randomUUID()}.db")
        seedBusinessDataset(sourceDb, "comp_kaveri", "Kaveri Hardware & Electricals")

        val backupFile = File(workDir, "Vanijya-Backup_Kaveri_2026-04-15.vbk")
        val password = "Kaveri#2026".toCharArray()
        VbkBackupEngine.createBackup(
            context = context,
            database = sourceDb,
            prefs = AppPreferencesState(
                activeCompanyId = "comp_kaveri",
                onboardingCompleted = true,
                invoicePrefix = "KAV/26-27/"
            ),
            options = VbkBackupOptions(
                businessName = "Kaveri Hardware & Electricals",
                destinationMode = VbkDestinationMode.SAF_FILE,
                destinationLabel = backupFile.name,
                includeMedia = true,
                encryptWithPassword = true,
                outputFileOverride = backupFile
            ),
            password = password
        )
        assertTrue(backupFile.exists() && backupFile.length() > 500L)

        // Fresh install database (empty, onboardingCompleted = false, no PIN configured)
        val freshDb = createDiskDb("step8b_fresh_${UUID.randomUUID()}.db")
        val freshRepo = createRepo(freshDb)
        assertFalse("Fresh install must start with onboardingCompleted=false", freshRepo.appPrefs.value.onboardingCompleted)
        assertFalse("Fresh install must have no PIN lock configured", freshRepo.hasAppLockConfigured())

        // Prepare & execute restore on fresh install
        val session = VbkRestoreEngine.prepareRestoreSession(
            context = context,
            sourceFileName = backupFile.name,
            sourceSizeBytes = backupFile.length(),
            inputProvider = { FileInputStream(backupFile) },
            password = "Kaveri#2026".toCharArray(),
            currentDatabase = freshDb
        )
        assertEquals("Kaveri Hardware & Electricals", session.summary.primaryBusinessName)
        assertFalse("Fresh install has no existing data", session.summary.comparison.hasExistingData)

        val result = VbkRestoreEngine.executeRestore(
            context = context,
            liveDatabase = freshDb,
            currentPrefs = freshRepo.appPrefs.value,
            session = session,
            mode = VbkRestoreMode.REPLACE_ALL,
            createSafetySnapshot = false,
            strictReconciliation = true
        )
        // Fresh install keeps onboardingCompleted=false while asking for new PIN
        freshRepo.applyRestoredSettingsAndCompany(
            restoredSettings = result.restoredSettings,
            restoredCompanyId = result.restoredCompanyId,
            safetySnapshotPath = result.safetySnapshotPath,
            markOnboardingComplete = false
        )
        assertFalse(
            "Should stay in Light Glass first-run flow until new PIN step completes",
            freshRepo.appPrefs.value.onboardingCompleted
        )

        // Complete post-restore new PIN + biometric -> opens Dashboard directly
        freshRepo.configurePostRestorePinAndBiometric(newPin = "654321", enableBiometric = true)
        assertTrue("Dashboard opens directly after PIN setup", freshRepo.appPrefs.value.onboardingCompleted)
        assertTrue("Biometric enabled as requested", freshRepo.appPrefs.value.biometricEnabled)
        assertEquals("KAV/26-27/", freshRepo.appPrefs.value.invoicePrefix)
        assertEquals("comp_kaveri", freshRepo.appPrefs.value.activeCompanyId)
        assertEquals(1, freshDb.coreDao().getCompaniesNow().size)
        assertEquals(1, freshDb.step2Dao().observeParties("comp_kaveri").first().size)
        assertEquals(1, freshDb.step3ADao().getTransactionsNow("comp_kaveri").size)
        assertTrue("New 6-digit PIN must verify", freshRepo.verifyPinForActiveCompany("654321") != null)
        assertFalse("Old PIN from previous phone must NOT work", freshRepo.verifyPinForActiveCompany("123456") != null)
    } }

    // -------------------------------------------------------------------------
    // TEST 2: Switch Firm > Restore from backup ("Restore as a new business")
    // -------------------------------------------------------------------------
    @Test
    fun test2_switchFirmRestoreAsNewBusiness_addsSecondFirmWithoutCollision() { runBlocking {
        val workDir = createTempDir("step8b_newbiz")
        val firmADb = createDiskDb("step8b_firma_${UUID.randomUUID()}.db")
        seedBusinessDataset(firmADb, "comp_alpha", "Alpha Textiles Pvt Ltd", gstin = "27AABCA1111F1Z1")

        val backupFile = File(workDir, "Vanijya-Backup_Alpha.vbk")
        VbkBackupEngine.createBackup(
            context = context,
            database = firmADb,
            prefs = AppPreferencesState(activeCompanyId = "comp_alpha", onboardingCompleted = true),
            options = VbkBackupOptions(
                businessName = "Alpha Textiles Pvt Ltd",
                destinationMode = VbkDestinationMode.SAF_FILE,
                destinationLabel = backupFile.name,
                includeMedia = false,
                encryptWithPassword = false,
                outputFileOverride = backupFile
            ),
            password = null
        )

        val liveDb = createDiskDb("step8b_live_${UUID.randomUUID()}.db")
        seedBusinessDataset(liveDb, "comp_beta", "Beta Electronics", gstin = "27AABCB2222F1Z2")

        val session = VbkRestoreEngine.prepareRestoreSession(
            context = context,
            sourceFileName = backupFile.name,
            sourceSizeBytes = backupFile.length(),
            inputProvider = { FileInputStream(backupFile) },
            password = null,
            currentDatabase = liveDb
        )
        val result = VbkRestoreEngine.executeRestore(
            context = context,
            liveDatabase = liveDb,
            currentPrefs = AppPreferencesState(activeCompanyId = "comp_beta", onboardingCompleted = true),
            session = session,
            mode = VbkRestoreMode.NEW_BUSINESS,
            createSafetySnapshot = false,
            strictReconciliation = true
        )

        val allCompanies = liveDb.coreDao().getCompaniesNow()
        assertEquals("Both existing and restored firms must coexist", 2, allCompanies.size)
        assertTrue(allCompanies.any { it.businessName == "Beta Electronics" })
        assertTrue(allCompanies.any { it.businessName.contains("Alpha Textiles") })
        assertTrue("Restored company must receive a fresh non-colliding ID", result.restoredCompanyId != "comp_beta")
        assertEquals(1, liveDb.step2Dao().observeParties("comp_beta").first().size)
        assertEquals(1, liveDb.step2Dao().observeParties(result.restoredCompanyId).first().size)
    } }

    // -------------------------------------------------------------------------
    // TEST 3: Auto-Backup file creation, rotation keeping last N copies (never
    // deleting non-Vanijya files), Keystore password vault & lost-permission recovery
    // -------------------------------------------------------------------------
    @Test
    fun test3_autoBackupRotationAndLostPermissionRecovery() { runBlocking {
        val backupDir = createTempDir("step8b_autobackup")
        val unrelatedFile = File(backupDir, "personal_document_keep_me.pdf").apply {
            writeText("Do not delete me!")
        }

        val db = createDiskDb("step8b_auto_${UUID.randomUUID()}.db")
        seedBusinessDataset(db, "comp_auto", "Sahyadri Foods")

        // Store encrypted password in Keystore vault
        AutoBackupPasswordVault.savePassword(context, "AutoPass#99".toCharArray())
        assertTrue(AutoBackupPasswordVault.hasSavedPassword(context))

        val settings = AutoBackupSettings(
            enabled = true,
            folderTreeUri = "local://test",
            folderDisplayName = "AutoBackups",
            frequency = AutoBackupFrequency.DAILY,
            keepCopies = 3,
            useSavedPassword = true,
            hasSavedPassword = true
        )

        val baseTime = epoch(2026, 4, 1)
        // Run 5 auto-backups separated by 1 hour each -> rotation keeps ONLY newest 3 .vbk files
        for (i in 0 until 5) {
            val outcome = AutoBackupEngine.runAutoBackup(
                context = context,
                database = db,
                prefs = AppPreferencesState(activeCompanyId = "comp_auto", onboardingCompleted = true),
                settings = settings,
                businessName = "Sahyadri Foods",
                localDirectoryOverride = backupDir,
                nowMs = baseTime + i * 3_600_000L
            )
            assertTrue("Auto-backup #$i must succeed: $outcome", outcome is AutoBackupRunOutcome.Success)
        }

        val vbkFiles = backupDir.listFiles()?.filter { it.name.startsWith("Vanijya-Backup_") && it.name.endsWith(".vbk") }.orEmpty()
        assertEquals("Rotation must keep strictly last 3 Vanijya backups", 3, vbkFiles.size)
        assertTrue("Non-Vanijya file in same folder must NEVER be deleted", unrelatedFile.exists())

        // Verify newest auto-backup decrypts with the saved password
        val newest = vbkFiles.maxBy { it.lastModified() }
        val verifyReport = VbkRestoreEngine.verifyBackupFileOnly(
            context = context,
            sourceFileName = newest.name,
            sourceSizeBytes = newest.length(),
            inputProvider = { FileInputStream(newest) },
            password = "AutoPass#99".toCharArray()
        )
        assertTrue(verifyReport.isEncrypted)
        assertTrue(verifyReport.checksumsVerifiedCount > 0)

        // Lost folder permission handling (revoked SAF URI with no persisted grant)
        val lostOutcome = AutoBackupEngine.runAutoBackup(
            context = context,
            database = db,
            prefs = AppPreferencesState(activeCompanyId = "comp_auto", onboardingCompleted = true),
            settings = settings.copy(folderTreeUri = "content://com.android.externalstorage.documents/tree/primary%3ARevokedDir"),
            businessName = "Sahyadri Foods",
            localDirectoryOverride = null
        )
        assertTrue("Revoked SAF URI must return PermissionLost", lostOutcome is AutoBackupRunOutcome.PermissionLost)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        assertNotNull(
            "Lost folder permission must post clear re-pick folder notification",
            shadowNm.getNotification(FinanceAlertNotificationHelper.NOTIF_AUTO_BACKUP_PERMISSION_ID)
        )
    } }

    // -------------------------------------------------------------------------
    // TEST 4: Backup Health & Reminders (configured threshold + once-per-day)
    // -------------------------------------------------------------------------
    @Test
    fun test4_backupReminders_thresholdEvaluationAndOncePerDayThrottle() {
        val now = epoch(2026, 4, 20)
        val settings = AutoBackupSettings(reminderDays = 7)

        val freshHealth = BackupHealthCalculator.evaluate(
            lastBackupAtMs = now - 12L * 3_600_000L,
            latestLog = null,
            autoSettings = settings,
            nowMs = now
        )
        assertEquals(BackupHealthLevel.SAFE, freshHealth.level)
        assertFalse(freshHealth.shouldNotifyReminder)
        assertEquals("Last backup: 12 hours ago", freshHealth.relativeLabel)

        val dueHealth = BackupHealthCalculator.evaluate(
            lastBackupAtMs = now - 8L * 86_400_000L,
            latestLog = null,
            autoSettings = settings,
            nowMs = now
        )
        assertEquals(BackupHealthLevel.BACKUP_DUE, dueHealth.level)
        assertTrue(dueHealth.shouldNotifyReminder)
        assertEquals("Last backup: 8 days ago", dueHealth.relativeLabel)

        val neverHealth = BackupHealthCalculator.evaluate(
            lastBackupAtMs = 0L,
            latestLog = null,
            autoSettings = settings,
            nowMs = now
        )
        assertEquals(BackupHealthLevel.NEVER_BACKED_UP, neverHealth.level)
        assertTrue(neverHealth.shouldNotifyReminder)

        // Fire once-a-day notification
        assertTrue(FinanceAlertNotificationHelper.postBackupReminderIfEligible(context, dueHealth, nowMs = now))
        // Second call same day must be throttled
        assertFalse(FinanceAlertNotificationHelper.postBackupReminderIfEligible(context, dueHealth, nowMs = now + 3_600_000L))
        // Next day fires again
        assertTrue(FinanceAlertNotificationHelper.postBackupReminderIfEligible(context, dueHealth, nowMs = now + 25L * 3_600_000L))
    }

    // -------------------------------------------------------------------------
    // TEST 5: Offline CSV & Excel Export -> Import Round Trip + Invalid Row Skip
    // -------------------------------------------------------------------------
    @Test
    fun test5_csvAndExcelExportImportRoundTrip_withLedgerParityAndInvalidRowSkip() { runBlocking {
        val db = createDiskDb("step8b_tabular_${UUID.randomUUID()}.db")
        seedBusinessDataset(db, "comp_tab", "Maratha Metals")

        // 1. Export all 10 lists (CSV, Excel, and ZIP of CSVs)
        val partiesCsv = TabularImportExportEngine.exportDomain(
            context, db, "comp_tab", "Maratha Metals", ExportDataDomain.PARTIES, TabularFileFormat.CSV
        )
        assertTrue(partiesCsv.file.exists() && partiesCsv.rowCount == 1)

        val itemsXlsx = TabularImportExportEngine.exportDomain(
            context, db, "comp_tab", "Maratha Metals", ExportDataDomain.ITEMS, TabularFileFormat.EXCEL
        )
        assertTrue(itemsXlsx.file.exists() && itemsXlsx.rowCount == 1)

        val allZip = TabularImportExportEngine.exportDomain(
            context, db, "comp_tab", "Maratha Metals", ExportDataDomain.PARTIES, TabularFileFormat.ZIP_CSV
        )
        assertTrue(allZip.file.exists())
        ZipFile(allZip.file).use { zf ->
            assertEquals("ZIP must contain all 10 domain CSVs", ExportDataDomain.entries.size, zf.size())
        }

        // 2. Generate downloadable template & round-trip import Parties (Excel) + Items (CSV) + Employees (CSV) into a clean firm
        val targetDb = createDiskDb("step8b_tab_target_${UUID.randomUUID()}.db")
        seedBusinessDataset(targetDb, "comp_clean", "Clean Firm")

        val partiesTemplateXlsx = TabularImportExportEngine.generateImportTemplate(
            context, ImportDataDomain.PARTIES, TabularFileFormat.EXCEL
        )
        val parsedParties = LightweightTabularReader.parseFile(partiesTemplateXlsx.file)
        assertEquals(2, parsedParties.rows.size)
        val partyMap = TabularImportExportEngine.autoMapColumns(ImportDataDomain.PARTIES, parsedParties.headers)
        val partyPreview = TabularImportExportEngine.previewImport(targetDb, "comp_clean", ImportDataDomain.PARTIES, parsedParties, partyMap)
        val partyCommit = TabularImportExportEngine.commitImport(
            context, targetDb, "comp_clean", 4, partyPreview, skipInvalidRows = true, duplicatePolicy = DuplicateHandlingPolicy.SKIP
        )
        assertEquals(2, partyCommit.createdCount)
        assertTrue(targetDb.step2Dao().observeParties("comp_clean").first().any { it.name == "Deccan Hardware Traders" })
        // Verify ledger parity for imported party with opening balance
        val importedParty = targetDb.step2Dao().observeParties("comp_clean").first().first { it.name == "Deccan Hardware Traders" }
        assertEquals(1_500_000L, importedParty.currentBalancePaise)
        val ledgerEntries = targetDb.step2Dao().getPartyLedgerEntriesNow(importedParty.id)
        assertTrue(ledgerEntries.any { it.partyId == importedParty.id && it.debitPaise == 1_500_000L })

        // 3. Test CSV import with 1 valid row + 1 invalid row (missing name) + Skip invalid rows
        val itemsWithBadRow = ParsedTabularSheet(
            sourceFileName = "items_mixed.csv",
            headers = listOf("Item Name", "HSN/SAC", "Sale Price (Rs)", "Purchase Price (Rs)", "Tax Rate (%)", "Opening Stock"),
            rows = listOf(
                listOf("PVC Conduit Pipe", "3917", "250.00", "190.00", "18", "40"),
                listOf("", "3917", "100.00", "80.00", "18", "5") // Invalid: missing name
            )
        )
        val itemMap = TabularImportExportEngine.autoMapColumns(ImportDataDomain.ITEMS, itemsWithBadRow.headers)
        val itemPreview = TabularImportExportEngine.previewImport(targetDb, "comp_clean", ImportDataDomain.ITEMS, itemsWithBadRow, itemMap)
        assertEquals(1, itemPreview.validCount)
        assertEquals(1, itemPreview.errorCount)
        val itemCommit = TabularImportExportEngine.commitImport(
            context, targetDb, "comp_clean", 4, itemPreview, skipInvalidRows = true, duplicatePolicy = DuplicateHandlingPolicy.SKIP
        )
        assertEquals(1, itemCommit.createdCount)
        assertEquals(1, itemCommit.skippedCount)
        assertNotNull("Skipped rows must produce downloadable error CSV", itemCommit.errorCsvFile)
        assertTrue(itemCommit.errorCsvFile!!.exists())
        // Verify stock ledger parity for imported item
        val pvc = targetDb.step2Dao().observeItems("comp_clean").first().first { it.name == "PVC Conduit Pipe" }
        assertEquals(40L, pvc.currentStockQty)
        assertTrue(targetDb.step2Dao().getAllStockLedgerNow("comp_clean").any { it.itemId == pvc.id && it.qtyDelta == 40L })
    } }

    // -------------------------------------------------------------------------
    // TEST 6: Vyapar-style Excel & CSV Import (auto-detect, duplicate policy,
    // atomic transaction, downloadable error CSV)
    // -------------------------------------------------------------------------
    @Test
    fun test6_vyaparImport_autoDetectionDuplicatePolicyAndErrorCsv() { runBlocking {
        val workDir = createTempDir("step8b_vyapar")
        val db = createDiskDb("step8b_vyapar_${UUID.randomUUID()}.db")
        seedBusinessDataset(db, "comp_vyp", "Vyapar Migrated Traders")

        // Create a realistic Vyapar Party Report .xlsx (with 1 existing duplicate "Deccan Traders", 1 new party, 1 invalid row)
        val vyaparPartyXlsx = File(workDir, "Vyapar_Party_Report.xlsx")
        StreamingTabularFileWriter.writeXlsxStreaming(
            outFile = vyaparPartyXlsx,
            sheetTitle = "Party Report",
            headers = listOf("Party Name", "Phone No.", "GSTIN", "Email", "Receivable Balance", "Payable Balance"),
            rowCount = 3,
            rowProvider = { idx ->
                when (idx) {
                    0 -> listOf("Deccan Traders", "9820112233", "27AABCD1234E1Z5", "new@deccan.in", "9000.00", "0")
                    1 -> listOf("Konkan Distributors", "9811998877", "27AABCK9876E1Z4", "konkan@dist.in", "0", "12500.00")
                    else -> listOf("", "9999999999", "", "", "500.00", "0") // invalid blank party name
                }
            }
        )

        // Create a realistic Vyapar Item Report CSV
        val vyaparItemCsv = File(workDir, "Vyapar_Item_Report.csv").apply {
            writeText(
                "Item Name,Item Code,HSN,Sale Price,Purchase Price,Tax Rate,Stock Qty\n" +
                    "MCB Switch 16A,MCB-16,8536,320.00,240.00,GST@18%,60\n"
            )
        }

        val parsedParties = LightweightTabularReader.parseFile(vyaparPartyXlsx)
        val parsedItems = LightweightTabularReader.parseFile(vyaparItemCsv)

        val preview = VyaparImportEngine.buildPreview(
            database = db,
            companyId = "comp_vyp",
            partiesSheet = parsedParties,
            itemsSheet = parsedItems,
            balancesSheet = null
        )
        assertEquals(2, preview.validPartyCount)
        assertEquals(1, preview.duplicateCount)
        assertEquals(1, preview.errorCount)
        assertEquals(1, preview.validItemCount)

        // Commit with DuplicateHandlingPolicy.SKIP -> existing "Deccan Traders" MUST NOT be overwritten
        val resultSkip = VyaparImportEngine.commitVyaparImport(
            context = context,
            database = db,
            companyId = "comp_vyp",
            preview = preview,
            duplicatePolicy = DuplicateHandlingPolicy.SKIP
        )
        assertEquals(1, resultSkip.partiesCreated)
        assertEquals(0, resultSkip.partiesUpdated)
        assertEquals(1, resultSkip.itemsCreated)
        assertEquals("1 duplicate + 1 invalid row skipped", 2, resultSkip.skippedCount)
        assertEquals("1 invalid row recorded as error", 1, resultSkip.errorCount)
        assertNotNull("Must produce downloadable skipped-rows error CSV", resultSkip.errorCsvFile)
        assertTrue(resultSkip.errorCsvFile!!.readText().contains("Missing Party Name"))

        val existingDeccan = db.step2Dao().observeParties("comp_vyp").first().first { it.name == "Deccan Traders" }
        assertEquals("SKIP policy must leave existing balance untouched", 500_000L, existingDeccan.currentBalancePaise)
        val importedKonkan = db.step2Dao().observeParties("comp_vyp").first().first { it.name == "Konkan Distributors" }
        assertEquals("Payable balance stored as negative paise", -1_250_000L, importedKonkan.currentBalancePaise)
        val importedMcb = db.step2Dao().observeItems("comp_vyp").first().first { it.name == "MCB Switch 16A" }
        assertEquals(1800, importedMcb.taxRateBps)
        assertEquals(60L, importedMcb.currentStockQty)
    } }

    // -------------------------------------------------------------------------
    // TEST 7: Read-Only "Verify a backup file" Tool (checks password & checksums
    // without touching live database)
    // -------------------------------------------------------------------------
    @Test
    fun test7_verifyBackupFileOnly_checksIntegrityWithoutTouchingLiveDb() { runBlocking {
        val workDir = createTempDir("step8b_verify")
        val db = createDiskDb("step8b_verify_${UUID.randomUUID()}.db")
        seedBusinessDataset(db, "comp_ver", "Verifiable Goods")

        val backupFile = File(workDir, "Vanijya-Backup_Verifiable.vbk")
        VbkBackupEngine.createBackup(
            context = context,
            database = db,
            prefs = AppPreferencesState(activeCompanyId = "comp_ver", onboardingCompleted = true),
            options = VbkBackupOptions(
                businessName = "Verifiable Goods",
                destinationMode = VbkDestinationMode.SAF_FILE,
                destinationLabel = backupFile.name,
                includeMedia = false,
                encryptWithPassword = true,
                outputFileOverride = backupFile
            ),
            password = "Verify#77".toCharArray()
        )

        val report = VbkRestoreEngine.verifyBackupFileOnly(
            context = context,
            sourceFileName = backupFile.name,
            sourceSizeBytes = backupFile.length(),
            inputProvider = { FileInputStream(backupFile) },
            password = "Verify#77".toCharArray()
        )
        assertTrue(report.checksumsVerifiedCount > 0)
        assertTrue(report.isEncrypted)
        assertEquals("Verifiable Goods", report.summary.primaryBusinessName)
        assertTrue(report.summary.totalRecords > 0L)

        // Wrong password must fail cleanly
        try {
            VbkRestoreEngine.verifyBackupFileOnly(
                context = context,
                sourceFileName = backupFile.name,
                sourceSizeBytes = backupFile.length(),
                inputProvider = { FileInputStream(backupFile) },
                password = "WrongPassword".toCharArray()
            )
            fail("Expected wrong password to throw VbkException")
        } catch (e: VbkException) {
            assertEquals(VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED, e.code)
        }
    } }

    // -------------------------------------------------------------------------
    // TEST 8 & 9: Compose UI + 1.3x Font Scale Screenshot Verification
    // (Light, Dark, AMOLED): Backup Hub w/ Health Card & Auto-Backup,
    // First-Run Restore Light Glass, and Vyapar Import Preview
    // -------------------------------------------------------------------------
    @Test
    fun test8_composeUiAndScreenshotsAt130FontScale_LightDarkAmoled() {
        val nowMs = epoch(2026, 4, 20)
        val sampleCompany = CompanyEntity(
            id = "c1",
            companyId = "c1",
            businessName = "Kaveri Hardware & Electricals",
            legalName = "Kaveri Hardware & Electricals",
            stateCode = "27",
            stateName = "Maharashtra",
            gstMode = "REGULAR_GST",
            createdAt = nowMs,
            updatedAt = nowMs
        )
        val twoDaysAgo = nowMs - 2L * 86_400_000L
        val sampleLogs = listOf(
            BackupLogEntity(
                id = "b1",
                companyId = "c1",
                createdAtMs = twoDaysAgo,
                fileName = "Vanijya-Backup_Kaveri-Hardware_2026-04-18.vbk",
                sizeBytes = 6_420_000L,
                isEncrypted = true,
                destinationLabel = "Documents/VanijyaBackups",
                totalRecords = 1_420L,
                mediaCount = 24
            )
        )
        val autoSettings = AutoBackupSettings(
            enabled = true,
            folderTreeUri = "content://local/VanijyaBackups",
            folderDisplayName = "Documents/VanijyaBackups",
            frequency = AutoBackupFrequency.DAILY,
            hourOfDay = 21,
            minuteOfHour = 0,
            triggerAfterTransactions = 50,
            transactionsSinceLastBackup = 14,
            keepCopies = 7,
            useSavedPassword = true,
            hasSavedPassword = true,
            reminderDays = 7,
            lastAutoBackupAtMs = twoDaysAgo,
            lastAutoBackupStatus = "SUCCESS",
            lastAutoBackupMessage = "Saved Vanijya-Backup_Kaveri.vbk"
        )
        val health = BackupHealthCalculator.evaluate(twoDaysAgo, sampleLogs.first(), autoSettings, nowMs)
        val sampleVyaparPreview = VyaparImportPreview(
            partiesFileName = "Vyapar_Party_Report.xlsx",
            itemsFileName = "Vyapar_Item_Report.csv",
            partyColumnMappings = mapOf("Party Name" to "Party Name", "Phone" to "Phone No.", "GSTIN" to "GSTIN"),
            itemColumnMappings = mapOf("Item Name" to "Item Name", "HSN" to "HSN", "Sale Price" to "Sale Price"),
            partyRows = listOf(
                VyaparRowPreview("PARTY", 2, "Deccan Traders", "GSTIN: 27AABCD1234E1Z5 • Bal ₹9,000", emptyMap(), isDuplicate = true, existingId = "p1"),
                VyaparRowPreview("PARTY", 3, "Konkan Distributors", "Payable ₹12,500", emptyMap()),
                VyaparRowPreview("PARTY", 4, "(blank)", "Missing Party Name", emptyMap(), error = "Missing Party Name")
            ),
            itemRows = listOf(
                VyaparRowPreview("ITEM", 2, "MCB Switch 16A", "Sale ₹320 • GST 18% • Qty 60", emptyMap()),
                VyaparRowPreview("ITEM", 3, "Copper Cable 2.5mm", "Sale ₹1,800 • Qty 25", emptyMap(), isDuplicate = true, existingId = "i1")
            )
        )

        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var screenMode by mutableStateOf("BACKUP_HUB")
        var hostViewRef: View? = null

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    hostViewRef = LocalView.current
                    Surface(color = MaterialTheme.colorScheme.background) {
                        when (screenMode) {
                            "BACKUP_HUB" -> {
                                val listState = rememberLazyListState()
                                val expanded = remember {
                                    mutableStateMapOf(
                                        "data_auto_backup" to true,
                                        "data_vbk_history" to false
                                    )
                                }
                                BackupRestoreSubScreen(
                                    prefs = AppPreferencesState(
                                        onboardingCompleted = true,
                                        activeCompanyId = "c1",
                                        autoBackupSettings = autoSettings
                                    ),
                                    activeCompany = sampleCompany,
                                    reconciliationProps = SettingsReconciliationProps(
                                        step8AProps = SettingsBackupRestoreProps(
                                            backupLogs = sampleLogs,
                                            restoreLogs = emptyList(),
                                            lastBackupTimestampMs = twoDaysAgo,
                                            step8BProps = Step8BBackupToolsProps(
                                                autoBackupSettings = autoSettings,
                                                backupHealth = health
                                            )
                                        )
                                    ),
                                    showBackButton = true,
                                    listState = listState,
                                    highlightedKey = null,
                                    expandedSections = expanded,
                                    onBack = {},
                                    onVerifyPin = { _, cb -> cb(true) }
                                )
                            }
                            "FIRST_RUN_RESTORE" -> {
                                OnboardingScreen(
                                    onCompleteOnboarding = {},
                                    onLanguageSelected = {},
                                    initialStage = OnboardingFlowStage.RESTORE_BACKUP,
                                    restoreState = VbkRestoreUiState(
                                        stage = VbkRestoreUiStage.IDLE,
                                        selectedFileName = ""
                                    )
                                )
                            }
                            else -> {
                                VyaparImportWizardSheet(
                                    snackbar = com.example.core.designsystem.rememberVanijyaSnackbarController(),
                                    props = Step8BBackupToolsProps(),
                                    onDismiss = {},
                                    initialPreview = sampleVyaparPreview
                                )
                            }
                        }
                    }
                }
            }
        }

        // Assert Backup Health Card & Auto-Backup UI tags
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("backup_health_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_health_status_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_health_relative_label").assertIsDisplayed()

        val outDir = File("build/outputs/step8b_screenshots").apply { mkdirs() }
        fun capturePng(fileName: String, isModal: Boolean) {
            composeTestRule.waitForIdle()
            composeTestRule.runOnIdle {
                val target = if (isModal) {
                    runCatching { WindowInspector.getGlobalWindowViews().lastOrNull() }.getOrNull()
                        ?: hostViewRef?.rootView ?: hostViewRef
                } else {
                    hostViewRef?.rootView ?: hostViewRef
                } ?: return@runOnIdle
                val w = target.width.coerceAtLeast(411)
                val h = target.height.coerceAtLeast(891)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                target.draw(Canvas(bmp))
                FileOutputStream(File(outDir, fileName)).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                bmp.recycle()
            }
        }

        // 1. Backup & Restore Hub at 1.3x in Light, Dark, AMOLED
        listOf(
            ThemeMode.LIGHT to "light",
            ThemeMode.DARK to "dark",
            ThemeMode.AMOLED to "amoled"
        ).forEach { (theme, suffix) ->
            screenMode = "BACKUP_HUB"
            activeTheme = theme
            composeTestRule.waitForIdle()
            capturePng("backup_hub_${suffix}_130.png", isModal = false)
        }

        // 2. First-Run Restore Light Glass screen at 1.3x
        screenMode = "FIRST_RUN_RESTORE"
        activeTheme = ThemeMode.LIGHT
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_restore_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("restore_pick_file_button").assertIsDisplayed()
        capturePng("first_run_restore_light_130.png", isModal = false)

        // 3. Vyapar Import Preview Sheet at 1.3x in Light & Dark
        listOf(
            ThemeMode.LIGHT to "light",
            ThemeMode.DARK to "dark"
        ).forEach { (theme, suffix) ->
            screenMode = "VYAPAR_PREVIEW"
            activeTheme = theme
            composeTestRule.waitForIdle()
            capturePng("vyapar_import_preview_${suffix}_130.png", isModal = true)
        }

        val expectedFiles = listOf(
            "backup_hub_light_130.png",
            "backup_hub_dark_130.png",
            "backup_hub_amoled_130.png",
            "first_run_restore_light_130.png",
            "vyapar_import_preview_light_130.png",
            "vyapar_import_preview_dark_130.png"
        )
        expectedFiles.forEach { name ->
            val f = File(outDir, name)
            assertTrue("Screenshot $name must exist and be non-empty", f.exists() && f.length() > 1_000L)
        }
    }
}
