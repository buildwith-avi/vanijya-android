package com.example.core.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.database.AppPreferencesState
import com.example.core.database.AutoLockTimeout
import com.example.core.database.RoundingModeOption
import com.example.core.database.ThemeMode
import com.example.core.database.VanijyaDatabase
import com.example.core.model.AppRole
import com.example.core.model.StockCostingMethod
import com.example.core.pdf.PdfPrintSettings
import org.json.JSONObject
import java.io.File

// ============================================================================
// STEP 8A: CONSISTENT SQLITE SNAPSHOT, MEDIA COLLECTOR & SETTINGS SERIALIZER
// Exports a plain SQLite snapshot from the live SQLCipher-encrypted database
// without ever copying hardware-keystore-bound keys or PIN hashes.
// ============================================================================

data class VbkMediaEntry(
    val zipRelativePath: String, // e.g., "media/item_images/item_1.jpg"
    val sourceFile: File,
    val sizeBytes: Long
)

data class VbkSerializedSettings(
    val activeCompanyId: String,
    val activeUserName: String,
    val activeUserRole: String,
    val languageCode: String,
    val themeMode: String,
    val autoLockTimeout: String,
    val hideAmounts: Boolean,
    val blockScreenshots: Boolean,
    val invoicePrefix: String,
    val invoiceStartingNumber: Long,
    val fyStartMonth: Int,
    val roundingMode: String,
    val decimalPlaces: Int,
    val dateFormatPattern: String,
    val showVanijyaPdfFooter: Boolean,
    val pdfPrintSettingsJson: String,
    val stockCostingMethod: String,
    val extraPrefs: Map<String, String> = emptyMap()
) {
    fun toJsonString(): String = JSONObject().apply {
        put("activeCompanyId", activeCompanyId)
        put("activeUserName", activeUserName)
        put("activeUserRole", activeUserRole)
        put("languageCode", languageCode)
        put("themeMode", themeMode)
        put("autoLockTimeout", autoLockTimeout)
        put("hideAmounts", hideAmounts)
        put("blockScreenshots", blockScreenshots)
        // Biometric enrolment and PIN hashes are intentionally excluded (user creates a new PIN after restore)
        put("biometricEnabled", false)
        put("invoicePrefix", invoicePrefix)
        put("invoiceStartingNumber", invoiceStartingNumber)
        put("fyStartMonth", fyStartMonth)
        put("roundingMode", roundingMode)
        put("decimalPlaces", decimalPlaces)
        put("dateFormatPattern", dateFormatPattern)
        put("showVanijyaPdfFooter", showVanijyaPdfFooter)
        put("pdfPrintSettingsJson", pdfPrintSettingsJson)
        put("stockCostingMethod", stockCostingMethod)
        if (extraPrefs.isNotEmpty()) {
            put("extraPrefs", JSONObject().apply {
                extraPrefs.toSortedMap().forEach { (k, v) -> put(k, v) }
            })
        }
    }.toString(2)

    fun toAppPreferencesState(): AppPreferencesState {
        val roundOpt = runCatching { RoundingModeOption.valueOf(roundingMode) }
            .getOrDefault(RoundingModeOption.NEAREST)
        return AppPreferencesState(
            activeCompanyId = activeCompanyId,
            activeUserId = "",
            activeUserName = activeUserName.ifBlank { "Owner" },
            activeUserRole = runCatching { AppRole.valueOf(activeUserRole) }.getOrDefault(AppRole.OWNER),
            languageCode = languageCode.ifBlank { "en" },
            themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
            autoLockTimeout = runCatching { AutoLockTimeout.valueOf(autoLockTimeout) }
                .getOrDefault(AutoLockTimeout.ONE_MINUTE),
            hideAmounts = hideAmounts,
            blockScreenshots = blockScreenshots,
            biometricEnabled = false, // Always reset until user re-enrols on restored device
            invoicePrefix = invoicePrefix.ifBlank { "INV/26-27/" },
            invoiceStartingNumber = invoiceStartingNumber.coerceAtLeast(1L),
            fyStartMonth = fyStartMonth.coerceIn(1, 12),
            roundingMode = roundOpt,
            roundingNearestRupee = roundOpt == RoundingModeOption.NEAREST,
            decimalPlaces = decimalPlaces.coerceIn(0, 4),
            dateFormatPattern = dateFormatPattern.ifBlank { "dd MMM yyyy" },
            showVanijyaPdfFooter = showVanijyaPdfFooter,
            pdfPrintSettings = PdfPrintSettings.fromJsonString(pdfPrintSettingsJson, showVanijyaPdfFooter),
            stockCostingMethod = runCatching { StockCostingMethod.valueOf(stockCostingMethod) }
                .getOrDefault(StockCostingMethod.WEIGHTED_AVERAGE),
            onboardingCompleted = true
        )
    }

    companion object {
        fun fromAppPreferences(
            prefs: AppPreferencesState,
            extraPrefs: Map<String, String> = emptyMap()
        ): VbkSerializedSettings = VbkSerializedSettings(
            activeCompanyId = prefs.activeCompanyId,
            activeUserName = prefs.activeUserName,
            activeUserRole = prefs.activeUserRole.name,
            languageCode = prefs.languageCode,
            themeMode = prefs.themeMode.name,
            autoLockTimeout = prefs.autoLockTimeout.name,
            hideAmounts = prefs.hideAmounts,
            blockScreenshots = prefs.blockScreenshots,
            invoicePrefix = prefs.invoicePrefix,
            invoiceStartingNumber = prefs.invoiceStartingNumber,
            fyStartMonth = prefs.fyStartMonth,
            roundingMode = prefs.roundingMode.name,
            decimalPlaces = prefs.decimalPlaces,
            dateFormatPattern = prefs.dateFormatPattern,
            showVanijyaPdfFooter = prefs.showVanijyaPdfFooter,
            pdfPrintSettingsJson = prefs.pdfPrintSettings.toJsonString(),
            stockCostingMethod = prefs.stockCostingMethod.name,
            extraPrefs = extraPrefs
        )

        fun fromJsonString(json: String): VbkSerializedSettings {
            val obj = try {
                JSONObject(json)
            } catch (e: Exception) {
                throw VbkException(VbkErrorCode.CORRUPTED_OR_TRUNCATED, cause = e)
            }
            val extraObj = obj.optJSONObject("extraPrefs")
            val extras = linkedMapOf<String, String>()
            extraObj?.keys()?.forEach { k -> extras[k] = extraObj.optString(k, "") }
            return VbkSerializedSettings(
                activeCompanyId = obj.optString("activeCompanyId", ""),
                activeUserName = obj.optString("activeUserName", "Owner"),
                activeUserRole = obj.optString("activeUserRole", AppRole.OWNER.name),
                languageCode = obj.optString("languageCode", "en"),
                themeMode = obj.optString("themeMode", ThemeMode.SYSTEM.name),
                autoLockTimeout = obj.optString("autoLockTimeout", AutoLockTimeout.ONE_MINUTE.name),
                hideAmounts = obj.optBoolean("hideAmounts", false),
                blockScreenshots = obj.optBoolean("blockScreenshots", false),
                invoicePrefix = obj.optString("invoicePrefix", "INV/26-27/"),
                invoiceStartingNumber = obj.optLong("invoiceStartingNumber", 1L),
                fyStartMonth = obj.optInt("fyStartMonth", 4),
                roundingMode = obj.optString("roundingMode", RoundingModeOption.NEAREST.name),
                decimalPlaces = obj.optInt("decimalPlaces", 2),
                dateFormatPattern = obj.optString("dateFormatPattern", "dd MMM yyyy"),
                showVanijyaPdfFooter = obj.optBoolean("showVanijyaPdfFooter", true),
                pdfPrintSettingsJson = obj.optString("pdfPrintSettingsJson", ""),
                stockCostingMethod = obj.optString("stockCostingMethod", StockCostingMethod.WEIGHTED_AVERAGE.name),
                extraPrefs = extras
            )
        }
    }
}

object VbkDatabaseSnapshotHelper {

    private val INTERNAL_SQLITE_TABLES = setOf(
        "android_metadata",
        "room_master_table",
        "sqlite_sequence"
    )

    internal fun isExcludedFtsOrInternalTable(name: String): Boolean {
        if (name in INTERNAL_SQLITE_TABLES) return true
        val lower = name.lowercase()
        return lower.endsWith("_fts") ||
            lower.contains("_fts_")
    }

    /**
     * Produces a consistent plain (unencrypted) SQLite snapshot at [destPlainFile] from the live
     * [VanijyaDatabase] (which is SQLCipher-encrypted on Android devices and plain SQLite in JVM tests).
     * Scrubs `app_user.pin_hash` and `app_user.pin_salt` inside the snapshot so PIN credentials
     * are never exported.
     */
    fun exportConsistentPlainSnapshot(
        database: VanijyaDatabase,
        destPlainFile: File
    ) {
        destPlainFile.parentFile?.mkdirs()
        if (destPlainFile.exists()) VbkContainerCrypto.secureDeleteFile(destPlainFile)

        val liveDb = database.openHelper.writableDatabase
        // Flush WAL so the exported snapshot captures every committed transaction
        runCatching {
            liveDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        }

        val escapedPath = destPlainFile.absolutePath.replace("'", "''")
        val isSqlCipher = isSqlCipherDatabase(liveDb)

        if (isSqlCipher) {
            // SQLCipher transaction-safe plaintext export
            var attached = false
            try {
                liveDb.execSQL("ATTACH DATABASE '$escapedPath' AS vbk_plain KEY ''")
                attached = true
                liveDb.query("SELECT sqlcipher_export('vbk_plain')").use { it.moveToFirst() }
            } finally {
                if (attached) {
                    runCatching { liveDb.execSQL("DETACH DATABASE vbk_plain") }
                }
            }
        } else {
            // Standard SQLite consistent snapshot via VACUUM INTO (works on SQLite 3.27+ / Robolectric 36)
            val vacuumWorked = runCatching {
                liveDb.execSQL("VACUUM INTO '$escapedPath'")
                destPlainFile.exists() && destPlainFile.length() > 0L
            }.getOrDefault(false)

            if (!vacuumWorked) {
                copyLiveDbToPlainSqliteFallback(liveDb, destPlainFile)
            }
        }

        if (!destPlainFile.exists() || destPlainFile.length() == 0L) {
            throw VbkException(VbkErrorCode.UNKNOWN, "Failed to create consistent database snapshot.")
        }

        // Scrub PIN hashes and salts inside the plain snapshot (user sets a fresh PIN after restore)
        SQLiteDatabase.openDatabase(destPlainFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { plain ->
            runCatching {
                plain.execSQL("UPDATE `app_user` SET `pin_hash` = '', `pin_salt` = ''")
            }
            // Ensure schema version matches live DB
            val liveVersion = queryUserVersion(liveDb)
            if (liveVersion > 0 && plain.version != liveVersion) {
                plain.version = liveVersion
            }
            runCatching {
                plain.rawQuery("PRAGMA journal_mode = DELETE", null).use { it.moveToFirst() }
            }
        }
    }

    /**
     * Prunes a plain SQLite backup snapshot in-place so it contains ONLY rows belonging to
     * [targetCompanyId], producing a self-contained single-firm backup archive that can be
     * restored as a new business on any device.
     */
    fun prunePlainSnapshotToSingleCompany(
        plainDbFile: File,
        targetCompanyId: String
    ) {
        SQLiteDatabase.openDatabase(plainDbFile.absolutePath, null, SQLiteDatabase.OPEN_READWRITE).use { plain ->
            val tables = listUserTables(plain)
            plain.beginTransaction()
            try {
                tables.forEach { table ->
                    if (table == "firm_activity_log") {
                        plain.execSQL("DELETE FROM `firm_activity_log`")
                        return@forEach
                    }
                    val cols = hashSetOf<String>()
                    plain.rawQuery("PRAGMA table_info(`$table`)", null).use { c ->
                        while (c.moveToNext()) cols += c.getString(1)
                    }
                    when {
                        table == "company" -> {
                            plain.execSQL("DELETE FROM `company` WHERE id != ?", arrayOf(targetCompanyId))
                            // Ensure the backed-up single firm is active inside the backup
                            runCatching {
                                plain.execSQL(
                                    "UPDATE `company` SET is_deleted = 0, deleted_at_ms = NULL WHERE id = ?",
                                    arrayOf(targetCompanyId)
                                )
                            }
                        }
                        "company_id" in cols -> {
                            plain.execSQL("DELETE FROM `$table` WHERE company_id != ?", arrayOf(targetCompanyId))
                        }
                    }
                }
                plain.setTransactionSuccessful()
            } finally {
                if (plain.inTransaction()) plain.endTransaction()
            }
            runCatching { plain.execSQL("VACUUM") }
        }
    }

    private fun isSqlCipherDatabase(db: SupportSQLiteDatabase): Boolean {
        return runCatching {
            db.query("PRAGMA cipher_version").use { c ->
                c.moveToFirst() && !c.getString(0).isNullOrBlank()
            }
        }.getOrDefault(false)
    }

    private fun queryUserVersion(db: SupportSQLiteDatabase): Int {
        return runCatching {
            db.query("PRAGMA user_version").use { c ->
                if (c.moveToFirst()) c.getInt(0) else VanijyaDatabase.CURRENT_SCHEMA_VERSION
            }
        }.getOrDefault(VanijyaDatabase.CURRENT_SCHEMA_VERSION)
    }

    /**
     * Fallback transactional SQLite copier for older SQLite builds without VACUUM INTO.
     */
    private fun copyLiveDbToPlainSqliteFallback(liveDb: SupportSQLiteDatabase, destPlainFile: File) {
        if (destPlainFile.exists()) destPlainFile.delete()
        val destDb = SQLiteDatabase.openOrCreateDatabase(destPlainFile, null)
        try {
            destDb.beginTransaction()
            val createStmts = mutableListOf<String>()
            val tableNames = mutableListOf<String>()
            liveDb.query(
                "SELECT type, name, sql FROM sqlite_master WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%' ORDER BY CASE type WHEN 'table' THEN 0 ELSE 1 END"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val type = cursor.getString(0)
                    val name = cursor.getString(1)
                    val sql = cursor.getString(2)
                    if (name == "android_metadata") continue
                    createStmts += sql
                    if (type == "table") tableNames += name
                }
            }
            createStmts.forEach { sql -> destDb.execSQL(sql) }

            tableNames.forEach { table ->
                liveDb.query("SELECT * FROM `$table`").use { c ->
                    val colCount = c.columnCount
                    if (colCount <= 0) return@use
                    val cols = (0 until colCount).joinToString(",") { "`${c.getColumnName(it)}`" }
                    val placeholders = (0 until colCount).joinToString(",") { "?" }
                    val stmt = destDb.compileStatement("INSERT OR REPLACE INTO `$table` ($cols) VALUES ($placeholders)")
                    try {
                        while (c.moveToNext()) {
                            stmt.clearBindings()
                            for (i in 0 until colCount) {
                                when (c.getType(i)) {
                                    android.database.Cursor.FIELD_TYPE_NULL -> stmt.bindNull(i + 1)
                                    android.database.Cursor.FIELD_TYPE_INTEGER -> stmt.bindLong(i + 1, c.getLong(i))
                                    android.database.Cursor.FIELD_TYPE_FLOAT -> stmt.bindDouble(i + 1, c.getDouble(i))
                                    android.database.Cursor.FIELD_TYPE_STRING -> stmt.bindString(i + 1, c.getString(i))
                                    android.database.Cursor.FIELD_TYPE_BLOB -> stmt.bindBlob(i + 1, c.getBlob(i))
                                }
                            }
                            stmt.executeInsert()
                        }
                    } finally {
                        stmt.close()
                    }
                }
            }
            destDb.version = queryUserVersion(liveDb)
            destDb.setTransactionSuccessful()
        } finally {
            if (destDb.inTransaction()) destDb.endTransaction()
            destDb.close()
        }
    }

    fun listUserTables(db: SupportSQLiteDatabase): List<String> {
        val tables = mutableListOf<String>()
        db.query(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name"
        ).use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0)
                if (!isExcludedFtsOrInternalTable(name)) tables += name
            }
        }
        return tables
    }

    fun listUserTables(plainDb: SQLiteDatabase): List<String> {
        val tables = mutableListOf<String>()
        plainDb.rawQuery(
            "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0)
                if (!isExcludedFtsOrInternalTable(name)) tables += name
            }
        }
        return tables
    }

    fun readTableCounts(db: SupportSQLiteDatabase): Map<String, Long> {
        val counts = linkedMapOf<String, Long>()
        listUserTables(db).forEach { table ->
            val count = runCatching {
                db.query("SELECT COUNT(*) FROM `$table`").use { c ->
                    if (c.moveToFirst()) c.getLong(0) else 0L
                }
            }.getOrDefault(0L)
            counts[table] = count
        }
        return counts
    }

    fun readTableCountsFromPlainFile(plainDbFile: File): Map<String, Long> {
        val counts = linkedMapOf<String, Long>()
        SQLiteDatabase.openDatabase(plainDbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            listUserTables(db).forEach { table ->
                val count = runCatching {
                    db.rawQuery("SELECT COUNT(*) FROM `$table`", null).use { c ->
                        if (c.moveToFirst()) c.getLong(0) else 0L
                    }
                }.getOrDefault(0L)
                counts[table] = count
            }
        }
        return counts
    }

    fun computeAreaCounts(tableCounts: Map<String, Long>): VbkAreaCounts = VbkAreaCounts(
        companies = tableCounts["company"] ?: 0L,
        parties = tableCounts["party"] ?: 0L,
        items = tableCounts["item"] ?: 0L,
        documents = tableCounts["txn"] ?: 0L,
        payments = tableCounts["payment"] ?: 0L,
        expenses = tableCounts["expense"] ?: 0L,
        employees = tableCounts["employee"] ?: 0L,
        payrollRuns = tableCounts["payroll_run"] ?: 0L,
        fixedAssets = tableCounts["fixed_asset"] ?: 0L,
        gstSnapshots = tableCounts["gst_return_snapshot"] ?: 0L,
        tdsTcsEntries = (tableCounts["tds_entry"] ?: 0L) + (tableCounts["tcs_entry"] ?: 0L)
    )

    fun readCompaniesFromPlainFile(plainDbFile: File): List<VbkCompanySummary> {
        val list = mutableListOf<VbkCompanySummary>()
        SQLiteDatabase.openDatabase(plainDbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            runCatching {
                db.rawQuery(
                    "SELECT id, business_name, legal_name, gstin FROM `company` WHERE is_deleted = 0 ORDER BY created_at ASC",
                    null
                ).use { c ->
                    while (c.moveToNext()) {
                        list += VbkCompanySummary(
                            id = c.getString(0).orEmpty(),
                            businessName = c.getString(1).orEmpty(),
                            legalName = c.getString(2).orEmpty(),
                            gstin = c.getString(3).orEmpty()
                        )
                    }
                }
            }
        }
        return list
    }

    fun readSchemaVersionFromPlainFile(plainDbFile: File): Int {
        return SQLiteDatabase.openDatabase(plainDbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            db.version
        }
    }

    /**
     * Collects all user-owned media files (company logos, signatures, item images, expense receipts,
     * supplier bills, employee photos & documents, template assets, and attachment table targets).
     * Strictly excludes generated PDFs, `exports/`, `backups/`, and `cacheDir/`.
     */
    fun collectUserMediaFiles(
        context: Context,
        plainDbFile: File,
        singleCompanyOnlyId: String? = null
    ): List<VbkMediaEntry> {
        val filesDir = context.filesDir.canonicalFile
        val seenCanonical = linkedSetOf<String>()
        val result = mutableListOf<VbkMediaEntry>()

        fun addIfEligible(file: File, preferredSubdir: String? = null) {
            if (!file.exists() || !file.isFile) return
            val canonical = runCatching { file.canonicalFile }.getOrDefault(file)
            val canonicalPath = canonical.absolutePath
            if (canonicalPath in seenCanonical) return
            // Never include files from cacheDir, exports, or backups
            val cacheCanonical = runCatching { context.cacheDir.canonicalPath }.getOrDefault("")
            if (cacheCanonical.isNotEmpty() && canonicalPath.startsWith(cacheCanonical)) return
            val relUnderFiles = if (canonicalPath.startsWith(filesDir.absolutePath + File.separator)) {
                canonicalPath.removePrefix(filesDir.absolutePath + File.separator).replace('\\', '/')
            } else null
            if (relUnderFiles != null) {
                val topDir = relUnderFiles.substringBefore('/')
                if (topDir in VbkConstants.EXCLUDED_DIRS) return
                seenCanonical += canonicalPath
                result += VbkMediaEntry(
                    zipRelativePath = "${VbkConstants.MEDIA_PREFIX}$relUnderFiles",
                    sourceFile = canonical,
                    sizeBytes = canonical.length()
                )
            } else if (preferredSubdir != null) {
                // Referenced file outside standard filesDir (e.g. test temp dir) -> normalize into media/<subdir>/<name>
                seenCanonical += canonicalPath
                result += VbkMediaEntry(
                    zipRelativePath = "${VbkConstants.MEDIA_PREFIX}$preferredSubdir/${canonical.name}",
                    sourceFile = canonical,
                    sizeBytes = canonical.length()
                )
            }
        }

        // 1. Scan designated user media subdirectories inside filesDir (scoped when backing up a single firm)
        if (singleCompanyOnlyId.isNullOrBlank()) {
            VbkConstants.INCLUDED_MEDIA_DIRS.forEach { dirName ->
                val dir = File(filesDir, dirName)
                if (dir.exists() && dir.isDirectory) {
                    dir.walkTopDown().filter { it.isFile }.forEach { f -> addIfEligible(f) }
                }
            }
        } else {
            val singleCompanyMediaDir = File(filesDir, "company_media/$singleCompanyOnlyId")
            if (singleCompanyMediaDir.exists() && singleCompanyMediaDir.isDirectory) {
                singleCompanyMediaDir.walkTopDown().filter { it.isFile }.forEach { f -> addIfEligible(f) }
            }
        }

        // 2. Scan DB URI/path references (logo, signature, item images, attachments, employee photos/docs)
        val referenceQueries = listOf(
            "SELECT logo_uri, signature_uri FROM `company`" to "company_media",
            "SELECT image_uri FROM `item`" to "item_images",
            "SELECT local_path FROM `attachment` WHERE is_deleted = 0" to "party_attachments",
            "SELECT photo_uri FROM `employee` WHERE is_deleted = 0" to "employee_photos",
            "SELECT local_path FROM `employee_document` WHERE is_deleted = 0" to "employee_docs",
            "SELECT receipt_photo_uri FROM `expense` WHERE is_deleted = 0" to "expense_receipts",
            "SELECT attachment_uri FROM `expense` WHERE is_deleted = 0" to "expense_receipts",
            "SELECT attachment_uri FROM `cash_entry` WHERE is_deleted = 0" to "expense_receipts",
            "SELECT attachment_uri FROM `bank_entry` WHERE is_deleted = 0" to "expense_receipts"
        )
        SQLiteDatabase.openDatabase(plainDbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            referenceQueries.forEach { (sql, fallbackSubdir) ->
                runCatching {
                    db.rawQuery(sql, null).use { c ->
                        while (c.moveToNext()) {
                            for (i in 0 until c.columnCount) {
                                val raw = c.getString(i).orEmpty().trim()
                                if (raw.isBlank()) continue
                                val path = raw.removePrefix("file://")
                                if (path.startsWith("/")) {
                                    addIfEligible(File(path), fallbackSubdir)
                                }
                            }
                        }
                    }
                }
            }
        }

        return result.sortedBy { it.zipRelativePath }
    }
}
