package com.example.core.backup

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.BuildConfig
import com.example.core.database.AppPreferencesState
import com.example.core.database.DatabaseModule
import com.example.core.database.RestoreLogEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.security.KeystoreSqlCipherManager
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipFile

// ============================================================================
// STEP 8A: OFFLINE .vbk RESTORE ENGINE
// Serves First-Run Restore, Settings Restore, and Add-Firm ("Restore as a new
// business") Restore using one authoritative, transaction-safe pipeline:
//   1) Inspect public header only
//   2) Decrypt & verify every SHA-256 checksum + manifest version checks
//   3) Build summary & current-vs-backup comparison before modifying anything
//   4) Automatic safety snapshot of existing data
//   5) Import into TEMPORARY database + re-encrypt with new phone key + Room migrations
//   6) 5-point validation: integrity_check, foreign_key_check, table counts,
//      party/stock reconciliation self-check, and media checksum verification
//   7) Atomic swap (REPLACE_ALL) OR full ID-remapped transactional merge (NEW_BUSINESS)
//   8) Startup interrupted-restore detector & cleaner
// ============================================================================

enum class VbkRestoreMode(val label: String) {
    REPLACE_ALL("Replace all data"),
    NEW_BUSINESS("Restore as a new business")
}

data class VbkRestoreComparison(
    val hasExistingData: Boolean,
    val currentCounts: VbkAreaCounts,
    val backupCounts: VbkAreaCounts
)

data class VbkRestoreSummary(
    val sourceFileName: String,
    val sourceSizeBytes: Long,
    val isEncrypted: Boolean,
    val primaryBusinessName: String,
    val companies: List<VbkCompanySummary>,
    val createdAtLocal: String,
    val createdAtUtc: String,
    val createdAtMs: Long,
    val appVersionName: String,
    val appVersionCode: Int,
    val dbSchemaVersion: Int,
    val financialYear: String,
    val deviceModel: String,
    val totalRecords: Long,
    val areaCounts: VbkAreaCounts,
    val mediaCount: Int,
    val mediaTotalBytes: Long,
    val willMigrateSchema: Boolean,
    val comparison: VbkRestoreComparison
)

data class VbkRestorePreparedSession(
    val sessionId: String,
    val stagingDir: File,
    val stagedPlainDbFile: File,
    val stagedMediaDir: File,
    val publicHeader: VbkPublicHeader,
    val manifest: VbkManifest,
    val settings: VbkSerializedSettings,
    val summary: VbkRestoreSummary
) {
    fun cleanup() {
        VbkContainerCrypto.secureDeleteDirectory(stagingDir)
    }
}

data class VbkRestoreValidationReport(
    val integrityOk: Boolean,
    val foreignKeysOk: Boolean,
    val tableCountsMatched: Boolean,
    val reconciliationPartyMismatches: Int,
    val reconciliationStockMismatches: Int,
    val mediaVerifiedCount: Int,
    val migratedFromVersion: Int,
    val migratedToVersion: Int
)

data class VbkRestoreResult(
    val restoreId: String,
    val mode: VbkRestoreMode,
    val restoredCompanyId: String,
    val restoredBusinessName: String,
    val restoredSettings: VbkSerializedSettings,
    val totalRecords: Long,
    val areaCounts: VbkAreaCounts,
    val mediaCount: Int,
    val safetySnapshotPath: String,
    val validationReport: VbkRestoreValidationReport
)

data class VbkVerificationReport(
    val sourceFileName: String,
    val sourceSizeBytes: Long,
    val isEncrypted: Boolean,
    val checksumsVerifiedCount: Int,
    val manifest: VbkManifest,
    val summary: VbkRestoreSummary
)

object VbkRestoreEngine {

    private const val MARKER_FILE_NAME = "RESTORE_IN_PROGRESS.marker"
    private const val STREAM_BUF = 64 * 1024

    // Columns holding foreign/reference IDs that must be remapped in NEW_BUSINESS mode
    private val REFERENCE_ID_COLUMNS = setOf(
        "company_id",
        "party_id",
        "item_id",
        "txn_id",
        "payment_id",
        "bank_account_id",
        "loan_id",
        "employee_id",
        "payroll_run_id",
        "payroll_line_id",
        "advance_loan_id",
        "block_id",
        "category_id",
        "warehouse_id",
        "from_warehouse_id",
        "to_warehouse_id",
        "group_id",
        "price_list_id",
        "owner_record_id",
        "source_id",
        "source_txn_id",
        "target_txn_id",
        "user_id",
        "leave_type_id",
        "import_id",
        "transfer_group_id",
        "account_ref_id",
        "vendor_party_id",
        "vendor_txn_id",
        "linked_txn_id",
        "linked_party_id",
        "bank_entry_id",
        "bundle_item_id",
        "component_item_id",
        "item_variant_id",
        "batch_id",
        "serial_id",
        "base_unit_id",
        "secondary_unit_id",
        "entity_id",
        "invoice_id",
        "deductor_party_id",
        "matched_txn_id",
        "expense_id",
        "default_bank_account_id"
    )

    // Columns holding local file paths / URIs that must be rewritten to the new device's filesDir
    private val MEDIA_PATH_COLUMNS = setOf(
        "logo_uri",
        "signature_uri",
        "image_uri",
        "local_path",
        "photo_uri",
        "receipt_photo_uri",
        "attachment_uri"
    )

    /**
     * Step (a): Reads ONLY the minimal unencrypted public header from a `.vbk` file or SAF Uri.
     */
    fun inspectPublicHeader(inputProvider: () -> InputStream): VbkPublicHeader {
        return inputProvider().use { VbkContainerCrypto.readPublicHeader(it) }
    }

    fun inspectPublicHeader(context: Context, uri: Uri): VbkPublicHeader {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw VbkException(VbkErrorCode.DESTINATION_UNAVAILABLE, "Unable to open selected backup file.")
        return stream.use { VbkContainerCrypto.readPublicHeader(it) }
    }

    /**
     * Step 8B: Read-only "Verify a backup file" check.
     * Validates password (if encrypted), AES-GCM authentication tags, and SHA-256 checksums
     * of every archive entry, returns the manifest summary, and securely deletes all temp files
     * without touching the live database or app settings.
     */
    fun verifyBackupFileOnly(
        context: Context,
        sourceFileName: String,
        sourceSizeBytes: Long,
        inputProvider: () -> InputStream,
        password: CharArray? = null,
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): VbkVerificationReport {
        val session = prepareRestoreSession(
            context = context,
            sourceFileName = sourceFileName,
            sourceSizeBytes = sourceSizeBytes,
            inputProvider = inputProvider,
            password = password,
            currentDatabase = null,
            onProgress = onProgress
        )
        return try {
            VbkVerificationReport(
                sourceFileName = sourceFileName,
                sourceSizeBytes = sourceSizeBytes,
                isEncrypted = session.publicHeader.encrypted,
                checksumsVerifiedCount = session.manifest.entryChecksums.size,
                manifest = session.manifest,
                summary = session.summary
            )
        } finally {
            session.cleanup()
        }
    }

    /**
     * Steps (b)-(d): Decrypts (if encrypted), verifies every SHA-256 checksum, enforces version
     * compatibility (rejects backups from newer app/schema versions), stages files in an isolated
     * directory, and computes the pre-restore summary with current-vs-backup comparison.
     */
    fun prepareRestoreSession(
        context: Context,
        sourceFileName: String,
        sourceSizeBytes: Long,
        inputProvider: () -> InputStream,
        password: CharArray? = null,
        currentDatabase: VanijyaDatabase? = null,
        currentAppVersionCode: Int = BuildConfig.VERSION_CODE,
        isCancelled: () -> Boolean = { false },
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): VbkRestorePreparedSession {
        val sessionId = UUID.randomUUID().toString()
        val stagingDir = File(context.filesDir, "vbk_restore_stage/$sessionId").apply { mkdirs() }
        val unpackedZip = File(stagingDir, "payload.zip")
        val stagedDb = File(stagingDir, "vanijya_snapshot.db")
        val stagedMediaDir = File(stagingDir, "media").apply { mkdirs() }

        try {
            onProgress(10, "Reading backup header & decrypting…")
            val header = inputProvider().use { input ->
                VbkContainerCrypto.unpackVbkPayloadToZip(
                    input = input,
                    destPlainZipFile = unpackedZip,
                    password = password,
                    isCancelled = isCancelled
                )
            }

            onProgress(40, "Verifying SHA-256 checksums…")
            val manifest = VbkBackupEngine.verifyPlainPayloadZip(unpackedZip, isCancelled)

            // Version guards: clearly handle backups created by a NEWER app or newer DB schema
            if (manifest.formatVersion > VbkConstants.CURRENT_FORMAT_VERSION ||
                manifest.dbSchemaVersion > VanijyaDatabase.CURRENT_SCHEMA_VERSION ||
                manifest.appVersionCode > currentAppVersionCode
            ) {
                throw VbkException(
                    VbkErrorCode.NEWER_APP_REQUIRED,
                    "This backup was created by a newer version of Vanijya (v${manifest.appVersionName}, schema v${manifest.dbSchemaVersion}). Please update the app first."
                )
            }

            onProgress(65, "Extracting verified snapshot & media…")
            val settingsJson: String
            ZipFile(unpackedZip).use { zf ->
                val dbEntry = zf.getEntry(VbkConstants.ENTRY_DATA_DB)
                    ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                extractEntryToFile(zf, dbEntry.name, stagedDb, isCancelled)

                val settingsEntry = zf.getEntry(VbkConstants.ENTRY_SETTINGS)
                    ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                settingsJson = zf.getInputStream(settingsEntry).bufferedReader(StandardCharsets.UTF_8).readText()

                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    if (isCancelled()) throw VbkCancelledException()
                    val entry = entries.nextElement()
                    if (entry.isDirectory || !entry.name.startsWith(VbkConstants.MEDIA_PREFIX)) continue
                    val rel = entry.name.removePrefix(VbkConstants.MEDIA_PREFIX)
                    // Zip-slip path traversal protection
                    if (rel.contains("..") || rel.startsWith("/")) {
                        throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                    }
                    val target = File(stagedMediaDir, rel)
                    if (!target.canonicalPath.startsWith(stagedMediaDir.canonicalPath + File.separator)) {
                        throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
                    }
                    extractEntryToFile(zf, entry.name, target, isCancelled)
                }
            }
            // No longer need the unpacked ZIP
            VbkContainerCrypto.secureDeleteFile(unpackedZip)

            val settings = VbkSerializedSettings.fromJsonString(settingsJson)

            onProgress(90, "Comparing with current data…")
            val currentCounts = if (currentDatabase != null) {
                val liveCounts = VbkDatabaseSnapshotHelper.readTableCounts(currentDatabase.openHelper.readableDatabase)
                VbkDatabaseSnapshotHelper.computeAreaCounts(liveCounts)
            } else {
                VbkAreaCounts()
            }
            val hasExisting = currentCounts.companies > 0L ||
                currentCounts.documents > 0L ||
                currentCounts.parties > 0L ||
                currentCounts.items > 0L

            val primaryName = manifest.companies.firstOrNull { it.id == settings.activeCompanyId }?.businessName
                ?: manifest.companies.firstOrNull()?.businessName
                ?: "Business"

            val summary = VbkRestoreSummary(
                sourceFileName = sourceFileName,
                sourceSizeBytes = sourceSizeBytes,
                isEncrypted = header.encrypted,
                primaryBusinessName = primaryName,
                companies = manifest.companies,
                createdAtLocal = manifest.createdAtLocal,
                createdAtUtc = manifest.createdAtUtc,
                createdAtMs = manifest.createdAtMs,
                appVersionName = manifest.appVersionName,
                appVersionCode = manifest.appVersionCode,
                dbSchemaVersion = manifest.dbSchemaVersion,
                financialYear = manifest.financialYear,
                deviceModel = manifest.deviceModel,
                totalRecords = manifest.totalRecords,
                areaCounts = manifest.areaCounts,
                mediaCount = manifest.mediaCount,
                mediaTotalBytes = manifest.mediaTotalBytes,
                willMigrateSchema = manifest.dbSchemaVersion < VanijyaDatabase.CURRENT_SCHEMA_VERSION,
                comparison = VbkRestoreComparison(
                    hasExistingData = hasExisting,
                    currentCounts = currentCounts,
                    backupCounts = manifest.areaCounts
                )
            )
            onProgress(100, "Backup verified and ready to restore")

            return VbkRestorePreparedSession(
                sessionId = sessionId,
                stagingDir = stagingDir,
                stagedPlainDbFile = stagedDb,
                stagedMediaDir = stagedMediaDir,
                publicHeader = header,
                manifest = manifest,
                settings = settings,
                summary = summary
            )
        } catch (t: Throwable) {
            VbkContainerCrypto.secureDeleteDirectory(stagingDir)
            if (t is VbkException || t is VbkCancelledException) throw t
            throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = t)
        }
    }

    /**
     * Steps (f)-(j): Executes the restore from a verified [VbkRestorePreparedSession]:
     * - Takes an automatic Safety Snapshot of current data (when existing data exists)
     * - Imports snapshot into a TEMPORARY new Room database (re-encrypting with new device's SQLCipher key
     *   when available and running Room migrations forward up to v15)
     * - Runs all 5 mandatory validations (integrity_check, foreign_key_check, table counts,
     *   party/stock reconciliation, and media checksums)
     * - Swaps atomically (`REPLACE_ALL`) OR imports with full ID remapping (`NEW_BUSINESS`)
     * - On ANY failure or interruption, rolls back completely so old data stays 100% intact.
     */
    fun executeRestore(
        context: Context,
        liveDatabase: VanijyaDatabase,
        currentPrefs: AppPreferencesState,
        session: VbkRestorePreparedSession,
        mode: VbkRestoreMode,
        createSafetySnapshot: Boolean = true,
        strictReconciliation: Boolean = true,
        injectFailureDuringSwapForTest: Boolean = false,
        onProgress: (percent: Int, message: String, steps: List<VbkBackupProgressStep>) -> Unit = { _, _, _ -> }
    ): VbkRestoreResult {
        val restoreId = UUID.randomUUID().toString()
        val steps = mutableListOf(
            VbkBackupProgressStep("safety", "Create automatic safety snapshot", "PENDING"),
            VbkBackupProgressStep("migrate", "Import to temp DB & run migrations", "PENDING"),
            VbkBackupProgressStep("validate", "Verify integrity, FKs, counts & media", "PENDING"),
            VbkBackupProgressStep("swap", if (mode == VbkRestoreMode.REPLACE_ALL) "Atomic swap of database & media" else "Import as new business (ID remap)", "PENDING")
        )
        fun updateStep(id: String, status: String, detail: String = "", pct: Int, msg: String) {
            val idx = steps.indexOfFirst { it.id == id }
            if (idx >= 0) steps[idx] = steps[idx].copy(status = status, detail = detail)
            onProgress(pct, msg, steps.toList())
        }

        val markerDir = File(context.filesDir, "vbk_restore_stage").apply { mkdirs() }
        val markerFile = File(markerDir, MARKER_FILE_NAME)
        val tempDbName = "vanijya_restore_temp_${session.sessionId.take(12)}.db"
        val tempDbFile = context.getDatabasePath(tempDbName)
        var tempRoomDb: VanijyaDatabase? = null
        var safetySnapshotPath = ""

        try {
            markerFile.writeText("restore_id=$restoreId\nstarted_at=${System.currentTimeMillis()}\nmode=${mode.name}")

            // 1. Automatic Safety Snapshot before changing live data
            if (createSafetySnapshot && session.summary.comparison.hasExistingData) {
                updateStep("safety", "RUNNING", "Backing up current data for safety…", 12, "Creating safety snapshot…")
                val safetyDir = File(context.filesDir, "backups").apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(Date())
                val safetyFile = File(safetyDir, "safety_snapshot_${stamp}.vbk")
                VbkBackupEngine.createBackup(
                    context = context,
                    database = liveDatabase,
                    prefs = currentPrefs,
                    options = VbkBackupOptions(
                        companyId = currentPrefs.activeCompanyId,
                        businessName = "SafetySnapshot",
                        destinationMode = VbkDestinationMode.SHARE,
                        destinationLabel = "Automatic Safety Snapshot",
                        includeMedia = true,
                        encryptWithPassword = false,
                        outputFileOverride = safetyFile
                    )
                )
                safetySnapshotPath = safetyFile.absolutePath
                updateStep("safety", "DONE", "Saved ${VbkBackupEngine.formatBytes(safetyFile.length())}", 25, "Safety snapshot ready")
            } else {
                updateStep("safety", "DONE", "Fresh install — no prior data to snapshot", 25, "No prior data")
            }

            // 2. Import plain snapshot into TEMPORARY Room DB + re-encrypt with NEW phone key + Room migrations
            updateStep("migrate", "RUNNING", "Migrating schema v${session.manifest.dbSchemaVersion} → v${VanijyaDatabase.CURRENT_SCHEMA_VERSION}…", 35, "Importing into temporary database…")
            tempDbFile.parentFile?.mkdirs()
            deleteSqliteFamily(tempDbFile)

            val useSqlCipherOnDevice = tryLoadSqlCipherForTempImport(context, session.stagedPlainDbFile, tempDbFile)
            if (!useSqlCipherOnDevice) {
                session.stagedPlainDbFile.copyTo(tempDbFile, overwrite = true)
            }

            tempRoomDb = DatabaseModule.openTemporaryDatabase(
                context = context,
                dbName = tempDbName,
                useSqlCipher = useSqlCipherOnDevice
            )
            // Force open so Room executes MIGRATION_x_y up to v15 now
            val migratedTempSqlDb = tempRoomDb.openHelper.writableDatabase
            val migratedToVersion = migratedTempSqlDb.version
            updateStep(
                "migrate",
                "DONE",
                "Schema v${session.manifest.dbSchemaVersion} → v$migratedToVersion ready",
                55,
                "Temporary database migrated"
            )

            // 3. 5-Point Validation on Temporary DB BEFORE touching live data
            updateStep("validate", "RUNNING", "Running integrity, FK, count, reconciliation & media checks…", 65, "Validating restored data…")
            val validationReport = validateMigratedTempDatabase(
                migratedDb = migratedTempSqlDb,
                session = session,
                migratedToVersion = migratedToVersion,
                strictReconciliation = strictReconciliation
            )
            updateStep(
                "validate",
                "DONE",
                "Integrity OK • FKs OK • ${validationReport.mediaVerifiedCount} media files OK",
                80,
                "All validation checks passed"
            )

            // 4. Atomic Swap (REPLACE_ALL) or ID-Remapped Transactional Import (NEW_BUSINESS)
            updateStep("swap", "RUNNING", "Committing validated data…", 88, "Finalising restore…")
            val restoredCompanyId: String
            val restoredBusinessName: String
            val restoredSettings: VbkSerializedSettings

            if (mode == VbkRestoreMode.REPLACE_ALL) {
                val mediaSwap = stageMediaReplaceAll(context, session.stagedMediaDir)
                try {
                    val liveSql = liveDatabase.openHelper.writableDatabase
                    replaceAllTablesAtomically(
                        sourceDb = migratedTempSqlDb,
                        targetDb = liveSql,
                        newFilesDir = context.filesDir,
                        injectFailureForTest = injectFailureDuringSwapForTest
                    )
                    // DB committed successfully -> discard .vbk_old media backups
                    mediaSwap.commit()
                } catch (t: Throwable) {
                    // Roll back media folders so old media stays 100% intact
                    mediaSwap.rollback()
                    throw t
                }
                restoredCompanyId = session.settings.activeCompanyId.ifBlank {
                    session.manifest.companies.firstOrNull()?.id.orEmpty()
                }
                restoredBusinessName = session.summary.primaryBusinessName
                restoredSettings = session.settings.copy(activeCompanyId = restoredCompanyId)
            } else {
                // NEW_BUSINESS mode: import with full ID remapping + non-colliding media prefixes
                val remapped = importAsNewBusinessAtomically(
                    context = context,
                    sourceDb = migratedTempSqlDb,
                    targetDb = liveDatabase.openHelper.writableDatabase,
                    stagedMediaDir = session.stagedMediaDir,
                    injectFailureForTest = injectFailureDuringSwapForTest
                )
                restoredCompanyId = remapped.first
                restoredBusinessName = remapped.second
                restoredSettings = currentPrefs.let { VbkSerializedSettings.fromAppPreferences(it) }
                    .copy(activeCompanyId = restoredCompanyId)
            }

            // Record RestoreLogEntry in the live database
            val nowMs = System.currentTimeMillis()
            runCatching {
                kotlinx.coroutines.runBlocking {
                    liveDatabase.step8ADao().upsertRestoreLog(
                        RestoreLogEntity(
                            id = restoreId,
                            companyId = restoredCompanyId,
                            sourceBusinessName = restoredBusinessName,
                            sourceFileName = session.summary.sourceFileName,
                            restoreMode = mode.name,
                            sourceSchemaVersion = session.manifest.dbSchemaVersion,
                            sourceAppVersion = session.manifest.appVersionName,
                            totalRecords = session.manifest.totalRecords,
                            mediaCount = session.manifest.mediaCount,
                            safetySnapshotPath = safetySnapshotPath,
                            safetySnapshotDeleted = safetySnapshotPath.isBlank(),
                            status = "COMPLETED",
                            restoredAtMs = nowMs,
                            createdAt = nowMs,
                            updatedAt = nowMs
                        )
                    )
                }
            }

            // Clean marker only after full commit
            runCatching { markerFile.delete() }
            updateStep("swap", "DONE", "Restore complete (${session.manifest.totalRecords} records)", 100, "Restore complete")

            return VbkRestoreResult(
                restoreId = restoreId,
                mode = mode,
                restoredCompanyId = restoredCompanyId,
                restoredBusinessName = restoredBusinessName,
                restoredSettings = restoredSettings,
                totalRecords = session.manifest.totalRecords,
                areaCounts = session.manifest.areaCounts,
                mediaCount = session.manifest.mediaCount,
                safetySnapshotPath = safetySnapshotPath,
                validationReport = validationReport
            )
        } catch (t: Throwable) {
            if (t is VbkException) throw t
            throw VbkException(
                VbkErrorCode.INTERRUPTED,
                t.message ?: VbkErrorCode.INTERRUPTED.defaultUserMessage,
                t
            )
        } finally {
            runCatching { tempRoomDb?.close() }
            deleteSqliteFamily(tempDbFile)
            session.cleanup()
            runCatching { if (markerFile.exists()) markerFile.delete() }
        }
    }

    /**
     * Detects and cleans any interrupted restore artifacts on app startup (leftover marker,
     * `.vbk_old` media backup folders, temp staging directories, or temp databases).
     * Returns true if an interrupted restore was detected and cleaned.
     */
    fun cleanupInterruptedRestoreOnStartup(context: Context): Boolean {
        var foundInterrupted = false
        val stageRoot = File(context.filesDir, "vbk_restore_stage")
        val markerFile = File(stageRoot, MARKER_FILE_NAME)
        if (markerFile.exists()) {
            foundInterrupted = true
        }

        // Restore any `.vbk_old` media directories left behind if process died mid-media-swap
        VbkConstants.INCLUDED_MEDIA_DIRS.forEach { dirName ->
            val oldDir = File(context.filesDir, "${dirName}.vbk_old")
            val liveDir = File(context.filesDir, dirName)
            if (oldDir.exists() && oldDir.isDirectory) {
                foundInterrupted = true
                if (liveDir.exists()) liveDir.deleteRecursively()
                oldDir.renameTo(liveDir)
            }
        }

        // Delete any leftover temp restore DBs
        val dbDir = context.getDatabasePath(VanijyaDatabase.DATABASE_NAME).parentFile
        dbDir?.listFiles()?.filter { it.name.startsWith("vanijya_restore_temp_") }?.forEach { f ->
            foundInterrupted = true
            VbkContainerCrypto.secureDeleteFile(f)
        }

        // Clean staging dir
        if (stageRoot.exists()) {
            VbkContainerCrypto.secureDeleteDirectory(stageRoot)
        }
        return foundInterrupted
    }

    fun deleteSafetySnapshot(path: String): Boolean {
        if (path.isBlank()) return false
        val f = File(path)
        if (!f.exists()) return true
        VbkContainerCrypto.secureDeleteFile(f)
        return !f.exists()
    }

    // ------------------------------------------------------------------------
    // SQLCipher re-encryption of plain snapshot into new device's key
    // ------------------------------------------------------------------------

    private fun tryLoadSqlCipherForTempImport(
        context: Context,
        plainSourceDb: File,
        encryptedDestDb: File
    ): Boolean {
        return try {
            System.loadLibrary("sqlcipher")
            val passphraseBytes = KeystoreSqlCipherManager.getOrCreateDatabasePassphrase(context)
            val hexKey = passphraseBytes.joinToString("") { "%02x".format(it) }
            val plainDb = net.zetetic.database.sqlcipher.SQLiteDatabase.openDatabase(
                plainSourceDb.absolutePath,
                "",
                null,
                net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READWRITE,
                null
            )
            var attached = false
            try {
                val escapedDest = encryptedDestDb.absolutePath.replace("'", "''")
                plainDb.execSQL("ATTACH DATABASE '$escapedDest' AS vbk_enc KEY \"x'$hexKey'\"")
                attached = true
                plainDb.rawQuery("SELECT sqlcipher_export('vbk_enc')", null).use { it.moveToFirst() }
                val srcVer = plainDb.version
                plainDb.execSQL("PRAGMA vbk_enc.user_version = $srcVer")
            } finally {
                if (attached) runCatching { plainDb.execSQL("DETACH DATABASE vbk_enc") }
                plainDb.close()
            }
            encryptedDestDb.exists() && encryptedDestDb.length() > 0L
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: Throwable) {
            deleteSqliteFamily(encryptedDestDb)
            false
        }
    }

    // ------------------------------------------------------------------------
    // 5-Point Validation Suite (runs on temporary DB before touching live data)
    // ------------------------------------------------------------------------

    private fun validateMigratedTempDatabase(
        migratedDb: SupportSQLiteDatabase,
        session: VbkRestorePreparedSession,
        migratedToVersion: Int,
        strictReconciliation: Boolean
    ): VbkRestoreValidationReport {
        // Check 1: SQLite integrity_check
        val integrityResult = migratedDb.query("PRAGMA integrity_check").use { c ->
            if (c.moveToFirst()) c.getString(0).orEmpty() else ""
        }
        val integrityOk = integrityResult.equals("ok", ignoreCase = true)
        if (!integrityOk) {
            throw VbkException(VbkErrorCode.VALIDATION_FAILED, "Database integrity check failed ($integrityResult).")
        }

        // Check 2: SQLite foreign_key_check
        val fkViolationCount = migratedDb.query("PRAGMA foreign_key_check").use { c -> c.count }
        if (fkViolationCount > 0) {
            throw VbkException(VbkErrorCode.VALIDATION_FAILED, "Foreign key check failed ($fkViolationCount violation(s)).")
        }

        // Check 3: Per-table record counts match manifest
        val actualCounts = VbkDatabaseSnapshotHelper.readTableCounts(migratedDb)
        session.manifest.tableCounts.forEach { (table, expectedCount) ->
            if (VbkDatabaseSnapshotHelper.isExcludedFtsOrInternalTable(table)) return@forEach
            val actual = actualCounts[table]
            if (actual == null || actual != expectedCount) {
                throw VbkException(
                    VbkErrorCode.VALIDATION_FAILED,
                    "Record count mismatch in '$table' (expected $expectedCount, found ${actual ?: -1})."
                )
            }
        }

        // Check 4: Party & Stock Reconciliation Self-Check
        val partyMismatches = countPartyReconciliationMismatches(migratedDb)
        val stockMismatches = countStockReconciliationMismatches(migratedDb)
        if (strictReconciliation && (partyMismatches > 0 || stockMismatches > 0)) {
            throw VbkException(
                VbkErrorCode.VALIDATION_FAILED,
                "Reconciliation check failed ($partyMismatches party, $stockMismatches stock mismatches)."
            )
        }

        // Check 5: All media files declared in manifest exist in staged media dir and match SHA-256
        var mediaVerified = 0
        session.manifest.entryChecksums.forEach { (entryPath, expectedSha) ->
            if (!entryPath.startsWith(VbkConstants.MEDIA_PREFIX)) return@forEach
            val rel = entryPath.removePrefix(VbkConstants.MEDIA_PREFIX)
            val file = File(session.stagedMediaDir, rel)
            if (!file.exists() || !file.isFile) {
                throw VbkException(VbkErrorCode.VALIDATION_FAILED, "Missing media file in backup: $rel")
            }
            val actualSha = VbkContainerCrypto.sha256File(file)
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                throw VbkException(VbkErrorCode.VALIDATION_FAILED, "Corrupted media file checksum: $rel")
            }
            mediaVerified++
        }

        return VbkRestoreValidationReport(
            integrityOk = true,
            foreignKeysOk = true,
            tableCountsMatched = true,
            reconciliationPartyMismatches = partyMismatches,
            reconciliationStockMismatches = stockMismatches,
            mediaVerifiedCount = mediaVerified,
            migratedFromVersion = session.manifest.dbSchemaVersion,
            migratedToVersion = migratedToVersion
        )
    }

    private fun countPartyReconciliationMismatches(db: SupportSQLiteDatabase): Int {
        val ledgerSums = mutableMapOf<String, Long>()
        runCatching {
            db.query(
                "SELECT party_id, COALESCE(SUM(debit_paise - credit_paise), 0) FROM `party_ledger_entry` WHERE is_deleted = 0 GROUP BY party_id"
            ).use { c ->
                while (c.moveToNext()) {
                    ledgerSums[c.getString(0)] = c.getLong(1)
                }
            }
        }
        var mismatches = 0
        runCatching {
            db.query("SELECT id, current_balance_paise FROM `party` WHERE is_deleted = 0").use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val stored = c.getLong(1)
                    val ledgerSum = ledgerSums[id] ?: 0L
                    if (stored != ledgerSum) mismatches++
                }
            }
        }
        return mismatches
    }

    private fun countStockReconciliationMismatches(db: SupportSQLiteDatabase): Int {
        val ledgerSums = mutableMapOf<String, Long>()
        runCatching {
            db.query(
                "SELECT item_id, COALESCE(SUM(qty_delta), 0) FROM `stock_ledger` WHERE is_deleted = 0 GROUP BY item_id"
            ).use { c ->
                while (c.moveToNext()) {
                    ledgerSums[c.getString(0)] = c.getLong(1)
                }
            }
        }
        var mismatches = 0
        runCatching {
            db.query("SELECT id, current_stock_qty FROM `item` WHERE is_deleted = 0 AND item_type = 'PRODUCT'").use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val stored = c.getLong(1)
                    val ledgerSum = ledgerSums[id] ?: 0L
                    if (stored != ledgerSum) mismatches++
                }
            }
        }
        return mismatches
    }

    // ------------------------------------------------------------------------
    // Atomic REPLACE_ALL table & media swap
    // ------------------------------------------------------------------------

    private fun replaceAllTablesAtomically(
        sourceDb: SupportSQLiteDatabase,
        targetDb: SupportSQLiteDatabase,
        newFilesDir: File,
        injectFailureForTest: Boolean
    ) {
        val targetTables = VbkDatabaseSnapshotHelper.listUserTables(targetDb)
        val sourceTables = VbkDatabaseSnapshotHelper.listUserTables(sourceDb).toSet()

        targetDb.beginTransaction()
        try {
            // Clear existing rows across all user tables inside the transaction
            targetTables.forEach { table ->
                targetDb.execSQL("DELETE FROM `$table`")
            }

            // Copy all rows from validated migrated temp DB into live DB
            targetTables.forEach { table ->
                if (table !in sourceTables) return@forEach
                val targetCols = getTableColumnNames(targetDb, table).toSet()
                sourceDb.query("SELECT * FROM `$table`").use { cursor ->
                    val cols = (0 until cursor.columnCount)
                        .map { it to cursor.getColumnName(it) }
                        .filter { it.second in targetCols }
                    if (cols.isEmpty()) return@use

                    val colListSql = cols.joinToString(",") { "`${it.second}`" }
                    val placeholders = cols.joinToString(",") { "?" }
                    val stmt = targetDb.compileStatement("INSERT OR REPLACE INTO `$table` ($colListSql) VALUES ($placeholders)")
                    try {
                        while (cursor.moveToNext()) {
                            stmt.clearBindings()
                            cols.forEachIndexed { bindIdx, (srcIdx, colName) ->
                                val sqlIdx = bindIdx + 1
                                when (cursor.getType(srcIdx)) {
                                    Cursor.FIELD_TYPE_NULL -> stmt.bindNull(sqlIdx)
                                    Cursor.FIELD_TYPE_INTEGER -> stmt.bindLong(sqlIdx, cursor.getLong(srcIdx))
                                    Cursor.FIELD_TYPE_FLOAT -> stmt.bindDouble(sqlIdx, cursor.getDouble(srcIdx))
                                    Cursor.FIELD_TYPE_BLOB -> stmt.bindBlob(sqlIdx, cursor.getBlob(srcIdx))
                                    Cursor.FIELD_TYPE_STRING -> {
                                        var strVal = cursor.getString(srcIdx)
                                        // Never restore PIN hashes/salts
                                        if (table == "app_user" && (colName == "pin_hash" || colName == "pin_salt")) {
                                            strVal = ""
                                        } else if (colName in MEDIA_PATH_COLUMNS) {
                                            strVal = rewriteMediaPathForDevice(strVal, newFilesDir, fileNamePrefix = "")
                                        }
                                        stmt.bindString(sqlIdx, strVal)
                                    }
                                }
                            }
                            stmt.executeInsert()
                        }
                    } finally {
                        stmt.close()
                    }
                }
            }

            if (injectFailureForTest) {
                throw VbkException(VbkErrorCode.INTERRUPTED, "Simulated mid-swap interruption for rollback test.")
            }

            targetDb.setTransactionSuccessful()
        } finally {
            targetDb.endTransaction()
        }
    }

    // ------------------------------------------------------------------------
    // Transactional NEW_BUSINESS import with full ID remapping
    // ------------------------------------------------------------------------

    private fun importAsNewBusinessAtomically(
        context: Context,
        sourceDb: SupportSQLiteDatabase,
        targetDb: SupportSQLiteDatabase,
        stagedMediaDir: File,
        injectFailureForTest: Boolean
    ): Pair<String, String> {
        val targetTables = VbkDatabaseSnapshotHelper.listUserTables(targetDb)
        val sourceTables = VbkDatabaseSnapshotHelper.listUserTables(sourceDb).toSet()

        // Pass 1: Collect every primary key `id` across all tables and assign fresh non-colliding UUIDs
        val idMap = HashMap<String, String>(1024)
        val companyNameByOldId = linkedMapOf<String, String>()
        val existingCompanyNames = hashSetOf<String>()
        runCatching {
            targetDb.query("SELECT business_name FROM `company` WHERE is_deleted = 0").use { c ->
                while (c.moveToNext()) existingCompanyNames += c.getString(0).orEmpty().trim().lowercase(Locale.US)
            }
        }

        var primaryOldCompanyId = ""
        if ("company" in sourceTables) {
            sourceDb.query("SELECT id, business_name FROM `company` ORDER BY created_at ASC").use { c ->
                while (c.moveToNext()) {
                    val oldId = c.getString(0)
                    val name = c.getString(1).orEmpty()
                    if (primaryOldCompanyId.isEmpty()) primaryOldCompanyId = oldId
                    companyNameByOldId[oldId] = name
                    idMap[oldId] = "comp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                }
            }
        }

        // Map all other table primary-key IDs (and transfer_group_id values)
        targetTables.forEach { table ->
            if (table !in sourceTables || table == "company") return@forEach
            val cols = getTableColumnNames(sourceDb, table).toSet()
            if ("id" in cols) {
                sourceDb.query("SELECT `id` FROM `$table`").use { c ->
                    while (c.moveToNext()) {
                        val oldId = c.getString(0)
                        if (!oldId.isNullOrBlank() && oldId !in idMap) {
                            idMap[oldId] = UUID.randomUUID().toString()
                        }
                    }
                }
            }
            if ("transfer_group_id" in cols) {
                sourceDb.query("SELECT DISTINCT `transfer_group_id` FROM `$table` WHERE `transfer_group_id` != ''").use { c ->
                    while (c.moveToNext()) {
                        val oldGrp = c.getString(0)
                        if (!oldGrp.isNullOrBlank() && oldGrp !in idMap) {
                            idMap[oldGrp] = UUID.randomUUID().toString()
                        }
                    }
                }
            }
        }

        val newPrimaryCompanyId = idMap[primaryOldCompanyId]
            ?: "comp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val mediaPrefix = "${newPrimaryCompanyId.take(12)}_"
        val rawName = companyNameByOldId[primaryOldCompanyId].orEmpty().ifBlank { "Restored Business" }
        val disambiguatedPrimaryName = if (rawName.trim().lowercase(Locale.US) in existingCompanyNames) {
            "$rawName (Restored)"
        } else rawName

        // Copy staged media into filesDir with non-colliding company prefix
        val copiedMediaFiles = mutableListOf<File>()
        try {
            if (stagedMediaDir.exists()) {
                stagedMediaDir.walkTopDown().filter { it.isFile }.forEach { src ->
                    val rel = src.relativeTo(stagedMediaDir).path.replace('\\', '/')
                    val parentRel = rel.substringBeforeLast('/', "")
                    val baseName = rel.substringAfterLast('/')
                    val destDir = if (parentRel.isNotBlank()) File(context.filesDir, parentRel) else context.filesDir
                    destDir.mkdirs()
                    val destFile = File(destDir, "$mediaPrefix$baseName")
                    src.copyTo(destFile, overwrite = true)
                    copiedMediaFiles += destFile
                }
            }

            // Pass 2: Insert every remapped row in ONE single atomic transaction
            targetDb.beginTransaction()
            try {
                targetTables.forEach { table ->
                    if (table !in sourceTables) return@forEach
                    // Skip global device-level history logs when adding as a second business
                    if (table == "backup_log" || table == "restore_log" || table == "firm_activity_log") return@forEach
                    val targetCols = getTableColumnNames(targetDb, table).toSet()
                    sourceDb.query("SELECT * FROM `$table`").use { cursor ->
                        val cols = (0 until cursor.columnCount)
                            .map { it to cursor.getColumnName(it) }
                            .filter { it.second in targetCols }
                        if (cols.isEmpty()) return@use

                        val colListSql = cols.joinToString(",") { "`${it.second}`" }
                        val placeholders = cols.joinToString(",") { "?" }
                        val stmt = targetDb.compileStatement("INSERT INTO `$table` ($colListSql) VALUES ($placeholders)")
                        try {
                            while (cursor.moveToNext()) {
                                stmt.clearBindings()
                                cols.forEachIndexed { bindIdx, (srcIdx, colName) ->
                                    val sqlIdx = bindIdx + 1
                                    when (cursor.getType(srcIdx)) {
                                        Cursor.FIELD_TYPE_NULL -> stmt.bindNull(sqlIdx)
                                        Cursor.FIELD_TYPE_INTEGER -> stmt.bindLong(sqlIdx, cursor.getLong(srcIdx))
                                        Cursor.FIELD_TYPE_FLOAT -> stmt.bindDouble(sqlIdx, cursor.getDouble(srcIdx))
                                        Cursor.FIELD_TYPE_BLOB -> stmt.bindBlob(sqlIdx, cursor.getBlob(srcIdx))
                                        Cursor.FIELD_TYPE_STRING -> {
                                            var strVal = cursor.getString(srcIdx)
                                            when {
                                                table == "app_user" && (colName == "pin_hash" || colName == "pin_salt") -> {
                                                    strVal = ""
                                                }
                                                colName == "id" -> {
                                                    strVal = idMap[strVal] ?: UUID.randomUUID().toString()
                                                }
                                                colName in REFERENCE_ID_COLUMNS -> {
                                                    if (strVal.isNotBlank() && strVal in idMap) {
                                                        strVal = idMap[strVal]!!
                                                    } else if (colName == "company_id" && strVal.isNotBlank()) {
                                                        strVal = newPrimaryCompanyId
                                                    }
                                                }
                                                table == "company" && colName == "business_name" && strVal.trim().lowercase(Locale.US) in existingCompanyNames -> {
                                                    strVal = "$strVal (Restored)"
                                                }
                                                colName in MEDIA_PATH_COLUMNS -> {
                                                    strVal = rewriteMediaPathForDevice(strVal, context.filesDir, fileNamePrefix = mediaPrefix)
                                                }
                                            }
                                            stmt.bindString(sqlIdx, strVal)
                                        }
                                    }
                                }
                                stmt.executeInsert()
                            }
                        } finally {
                            stmt.close()
                        }
                    }
                }

                if (injectFailureForTest) {
                    throw VbkException(VbkErrorCode.INTERRUPTED, "Simulated interruption during new-business restore.")
                }

                targetDb.setTransactionSuccessful()
            } finally {
                targetDb.endTransaction()
            }
            return newPrimaryCompanyId to disambiguatedPrimaryName
        } catch (t: Throwable) {
            // Roll back any copied media files for the failed new business
            copiedMediaFiles.forEach { runCatching { it.delete() } }
            throw t
        }
    }

    // ------------------------------------------------------------------------
    // Media atomic swap & cross-device path rewriter
    // ------------------------------------------------------------------------

    private class MediaSwapHandle(
        private val oldBackups: List<Pair<File, File>>, // (liveDir, oldBackupDir)
        private val createdLiveDirs: List<File>
    ) {
        fun commit() {
            oldBackups.forEach { (_, oldDir) -> runCatching { oldDir.deleteRecursively() } }
        }

        fun rollback() {
            createdLiveDirs.forEach { dir -> runCatching { dir.deleteRecursively() } }
            oldBackups.forEach { (liveDir, oldDir) ->
                runCatching {
                    if (liveDir.exists()) liveDir.deleteRecursively()
                    if (oldDir.exists()) oldDir.renameTo(liveDir)
                }
            }
        }
    }

    private fun stageMediaReplaceAll(context: Context, stagedMediaDir: File): MediaSwapHandle {
        val oldBackups = mutableListOf<Pair<File, File>>()
        val createdLive = mutableListOf<File>()

        val subdirsToSwap = (VbkConstants.INCLUDED_MEDIA_DIRS +
            stagedMediaDir.listFiles()?.filter { it.isDirectory }?.map { it.name }.orEmpty())
            .distinct()

        subdirsToSwap.forEach { dirName ->
            val liveDir = File(context.filesDir, dirName)
            val oldDir = File(context.filesDir, "${dirName}.vbk_old")
            if (oldDir.exists()) oldDir.deleteRecursively()
            if (liveDir.exists()) {
                if (!liveDir.renameTo(oldDir)) {
                    liveDir.copyRecursively(oldDir, overwrite = true)
                    liveDir.deleteRecursively()
                }
                oldBackups += liveDir to oldDir
            }
            val stagedSub = File(stagedMediaDir, dirName)
            if (stagedSub.exists() && stagedSub.isDirectory) {
                liveDir.mkdirs()
                stagedSub.copyRecursively(liveDir, overwrite = true)
                createdLive += liveDir
            }
        }
        return MediaSwapHandle(oldBackups, createdLive)
    }

    /**
     * Rewrites cross-phone absolute file paths (e.g. `/data/user/0/old/files/item_images/a.jpg`)
     * into the current device's `context.filesDir` (`<newFilesDir>/item_images/<prefix>a.jpg`).
     */
    internal fun rewriteMediaPathForDevice(rawPath: String, newFilesDir: File, fileNamePrefix: String): String {
        if (rawPath.isBlank()) return rawPath
        val hadFileScheme = rawPath.startsWith("file://")
        val clean = rawPath.removePrefix("file://").replace('\\', '/')
        if (!clean.startsWith("/")) return rawPath

        for (dirName in VbkConstants.INCLUDED_MEDIA_DIRS) {
            val marker = "/$dirName/"
            val idx = clean.lastIndexOf(marker)
            if (idx >= 0) {
                val tail = clean.substring(idx + marker.length)
                val parentPart = tail.substringBeforeLast('/', "")
                val fileName = tail.substringAfterLast('/')
                val prefixedName = if (fileNamePrefix.isNotEmpty()) "$fileNamePrefix$fileName" else fileName
                val dest = if (parentPart.isNotEmpty()) {
                    File(File(newFilesDir, dirName), "$parentPart/$prefixedName")
                } else {
                    File(File(newFilesDir, dirName), prefixedName)
                }
                return if (hadFileScheme) "file://${dest.absolutePath}" else dest.absolutePath
            }
        }
        // Fallback: if the file exists inside one of the restored media folders by filename
        val baseName = clean.substringAfterLast('/')
        if (baseName.isNotBlank()) {
            for (dirName in VbkConstants.INCLUDED_MEDIA_DIRS) {
                val candidate = File(File(newFilesDir, dirName), "$fileNamePrefix$baseName")
                if (candidate.exists()) {
                    return if (hadFileScheme) "file://${candidate.absolutePath}" else candidate.absolutePath
                }
            }
        }
        return rawPath
    }

    private fun getTableColumnNames(db: SupportSQLiteDatabase, table: String): List<String> {
        val cols = mutableListOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { c ->
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0) cols += c.getString(nameIdx)
            }
        }
        return cols
    }

    private fun extractEntryToFile(zf: ZipFile, entryName: String, destFile: File, isCancelled: () -> Boolean) {
        destFile.parentFile?.mkdirs()
        val entry = zf.getEntry(entryName) ?: throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED)
        val buf = ByteArray(STREAM_BUF)
        zf.getInputStream(entry).use { ins ->
            BufferedOutputStream(FileOutputStream(destFile), STREAM_BUF).use { bos ->
                while (true) {
                    if (isCancelled()) throw VbkCancelledException()
                    val n = ins.read(buf)
                    if (n < 0) break
                    bos.write(buf, 0, n)
                }
                bos.flush()
            }
        }
    }

    private fun deleteSqliteFamily(dbFile: File) {
        VbkContainerCrypto.secureDeleteFile(dbFile)
        VbkContainerCrypto.secureDeleteFile(File("${dbFile.absolutePath}-wal"))
        VbkContainerCrypto.secureDeleteFile(File("${dbFile.absolutePath}-shm"))
        VbkContainerCrypto.secureDeleteFile(File("${dbFile.absolutePath}-journal"))
    }
}
