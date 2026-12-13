package com.example.core.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.backup.VbkDatabaseSnapshotHelper
import com.example.core.model.AppRole
import java.io.File
import java.util.UUID
import kotlin.math.ceil

/**
 * Snapshot of all records and storage owned by a single firm, used both to decide whether a firm
 * is empty (fast delete path) and to populate the coral caution summary before soft deletion.
 */
data class FirmDataSummary(
    val companyId: String,
    val businessName: String,
    val partiesCount: Long = 0L,
    val itemsCount: Long = 0L,
    val documentsCount: Long = 0L,
    val paymentsCount: Long = 0L,
    val expensesCount: Long = 0L,
    val employeesCount: Long = 0L,
    val attachmentsCount: Long = 0L,
    val otherFinanceCount: Long = 0L,
    val storageBytes: Long = 0L
) {
    val isEmpty: Boolean
        get() = partiesCount == 0L &&
            itemsCount == 0L &&
            documentsCount == 0L &&
            paymentsCount == 0L &&
            expensesCount == 0L &&
            employeesCount == 0L &&
            attachmentsCount == 0L &&
            otherFinanceCount == 0L

    fun shortCountsLabel(): String = buildString {
        append("$partiesCount parties")
        append(" • $itemsCount items")
        append(" • $documentsCount docs")
        append(" • $paymentsCount payments")
        if (employeesCount > 0L) append(" • $employeesCount staff")
        if (attachmentsCount > 0L) append(" • $attachmentsCount files")
    }

    fun formattedStorageSize(): String = when {
        storageBytes >= 1024L * 1024L -> String.format("%.1f MB", storageBytes / (1024.0 * 1024.0))
        storageBytes >= 1024L -> String.format("%.1f KB", storageBytes / 1024.0)
        else -> "$storageBytes B"
    }
}

sealed class FirmDeleteGuardResult {
    data object Allowed : FirmDeleteGuardResult()
    data class Blocked(val reason: String) : FirmDeleteGuardResult()
}

data class FirmPurgeOutcome(
    val purgedCompanyIds: List<String>,
    val deletedMediaFilesCount: Int
)

/**
 * Authoritative offline engine for Safe Firm Deletion, 30-day Recently Deleted retention,
 * exact Restoration, Atomic Permanent Deletion across every table & media file, and Startup Auto-Purge.
 */
object FirmDeleteEngine {

    const val RETENTION_DAYS: Int = 30
    const val RETENTION_MS: Long = RETENTION_DAYS * 86_400_000L

    private val INTERNAL_OR_GLOBAL_TABLES = setOf(
        "android_metadata",
        "room_master_table",
        "sqlite_sequence",
        "firm_activity_log"
    )

    private val MEDIA_PATH_QUERIES = listOf(
        "SELECT logo_uri, signature_uri FROM `company` WHERE id = ? OR company_id = ?",
        "SELECT image_uri FROM `item` WHERE company_id = ?",
        "SELECT local_path FROM `attachment` WHERE company_id = ?",
        "SELECT photo_uri FROM `employee` WHERE company_id = ?",
        "SELECT local_path FROM `employee_document` WHERE company_id = ?",
        "SELECT receipt_photo_uri, attachment_uri FROM `expense` WHERE company_id = ?",
        "SELECT attachment_uri FROM `cash_entry` WHERE company_id = ?",
        "SELECT attachment_uri FROM `bank_entry` WHERE company_id = ?"
    )

    private val OTHER_COMPANY_MEDIA_QUERIES = listOf(
        "SELECT logo_uri, signature_uri FROM `company` WHERE id != ? AND company_id != ?",
        "SELECT image_uri FROM `item` WHERE company_id != ?",
        "SELECT local_path FROM `attachment` WHERE company_id != ?",
        "SELECT photo_uri FROM `employee` WHERE company_id != ?",
        "SELECT local_path FROM `employee_document` WHERE company_id != ?",
        "SELECT receipt_photo_uri, attachment_uri FROM `expense` WHERE company_id != ?",
        "SELECT attachment_uri FROM `cash_entry` WHERE company_id != ?",
        "SELECT attachment_uri FROM `bank_entry` WHERE company_id != ?"
    )

    fun checkCanDeleteFirm(
        targetCompanyId: String,
        activeCompanyId: String,
        activeCompanies: List<CompanyEntity>,
        actorRole: AppRole
    ): FirmDeleteGuardResult {
        if (actorRole != AppRole.OWNER) {
            return FirmDeleteGuardResult.Blocked("Only the Owner can delete a firm.")
        }
        val activeOnly = activeCompanies.filter { !it.isDeleted && it.deletedAtMs == null }
        if (activeOnly.size <= 1) {
            return FirmDeleteGuardResult.Blocked("You cannot delete your last remaining firm.")
        }
        if (targetCompanyId == activeCompanyId) {
            return FirmDeleteGuardResult.Blocked("Switch to another firm first.")
        }
        return FirmDeleteGuardResult.Allowed
    }

    fun daysRemainingBeforePurge(deletedAtMs: Long, nowMs: Long = System.currentTimeMillis()): Int {
        val elapsed = (nowMs - deletedAtMs).coerceAtLeast(0L)
        val remaining = (RETENTION_MS - elapsed).coerceAtLeast(0L)
        return ceil(remaining / 86_400_000.0).toInt().coerceIn(0, RETENTION_DAYS)
    }

    fun inspectFirmData(
        context: Context,
        database: VanijyaDatabase,
        companyId: String
    ): FirmDataSummary {
        val db = database.openHelper.readableDatabase
        val businessName = runCatching {
            db.query("SELECT business_name FROM `company` WHERE id = ? LIMIT 1", arrayOf(companyId)).use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }
        }.getOrDefault("")

        fun countRows(table: String): Long = runCatching {
            db.query("SELECT COUNT(*) FROM `$table` WHERE company_id = ? AND is_deleted = 0", arrayOf(companyId)).use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
        }.getOrDefault(0L)

        val parties = countRows("party")
        val items = countRows("item")
        val docs = countRows("txn")
        val payments = countRows("payment")
        val expenses = countRows("expense")
        val employees = countRows("employee")
        val otherFinance = countRows("cash_entry") +
            countRows("bank_entry") +
            countRows("other_income") +
            countRows("loan") +
            countRows("fixed_asset")

        val mediaFiles = collectCompanyExclusiveMediaFiles(context, db, companyId, checkOtherCompanies = false)
        val dbAttachmentRows = countRows("attachment") + countRows("employee_document")
        val attachmentsCount = maxOf(dbAttachmentRows, mediaFiles.size.toLong())
        val storageBytes = mediaFiles.sumOf { it.length() } + estimateDbBytesForCompany(db, companyId)

        return FirmDataSummary(
            companyId = companyId,
            businessName = businessName,
            partiesCount = parties,
            itemsCount = items,
            documentsCount = docs,
            paymentsCount = payments,
            expensesCount = expenses,
            employeesCount = employees,
            attachmentsCount = attachmentsCount,
            otherFinanceCount = otherFinance,
            storageBytes = storageBytes
        )
    }

    /**
     * Soft-deletes a firm into 30-day Recently Deleted. Hidden immediately from all active firm lists,
     * reports, search, widgets, and background jobs.
     */
    fun softDeleteFirm(
        context: Context,
        database: VanijyaDatabase,
        companyId: String,
        activeCompanyId: String,
        actorRole: AppRole,
        nowMs: Long = System.currentTimeMillis()
    ): Result<FirmDataSummary> {
        val db = database.openHelper.writableDatabase
        val activeCompanies = queryActiveCompanies(db)
        val guard = checkCanDeleteFirm(companyId, activeCompanyId, activeCompanies, actorRole)
        if (guard is FirmDeleteGuardResult.Blocked) {
            return Result.failure(IllegalStateException(guard.reason))
        }
        val summary = inspectFirmData(context, database, companyId)
        database.runInTransaction {
            db.execSQL(
                "UPDATE `company` SET is_deleted = 1, deleted_at_ms = ?, updated_at = ? WHERE id = ?",
                arrayOf<Any>(nowMs, nowMs, companyId)
            )
            insertActivityLog(
                db = db,
                firmName = summary.businessName.ifBlank { companyId },
                action = "SOFT_DELETED",
                summaryCounts = summary.shortCountsLabel(),
                createdAt = nowMs
            )
        }
        return Result.success(summary)
    }

    /**
     * Restores a soft-deleted firm from 30-day Recently Deleted with all of its records untouched.
     */
    fun restoreFirm(
        database: VanijyaDatabase,
        companyId: String,
        actorRole: AppRole,
        nowMs: Long = System.currentTimeMillis()
    ): Result<String> {
        if (actorRole != AppRole.OWNER) {
            return Result.failure(IllegalStateException("Only the Owner can restore a deleted firm."))
        }
        val db = database.openHelper.writableDatabase
        val firmName = runCatching {
            db.query("SELECT business_name FROM `company` WHERE id = ? LIMIT 1", arrayOf(companyId)).use { c ->
                if (c.moveToFirst()) c.getString(0).orEmpty() else ""
            }
        }.getOrDefault("")
        if (firmName.isBlank()) {
            return Result.failure(IllegalStateException("Firm not found."))
        }
        database.runInTransaction {
            db.execSQL(
                "UPDATE `company` SET is_deleted = 0, deleted_at_ms = NULL, updated_at = ? WHERE id = ?",
                arrayOf<Any>(nowMs, companyId)
            )
            insertActivityLog(
                db = db,
                firmName = firmName,
                action = "RESTORED",
                summaryCounts = "Restored to active firms",
                createdAt = nowMs
            )
        }
        return Result.success(firmName)
    }

    /**
     * Atomically and permanently purges EVERY row belonging to [companyId] across ALL tables in
     * one SQLite transaction, rebuilds FTS virtual tables, deletes all exclusive media files on
     * disk, and retains ONLY a minimal `firm_activity_log` entry (firm name, date, counts; zero
     * business data).
     */
    fun permanentlyDeleteFirm(
        context: Context,
        database: VanijyaDatabase,
        companyId: String,
        actorRole: AppRole,
        activeCompanyId: String = "",
        isAutoPurge: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Result<Int> {
        if (!isAutoPurge && actorRole != AppRole.OWNER) {
            return Result.failure(IllegalStateException("Only the Owner can permanently delete a firm."))
        }
        val db = database.openHelper.writableDatabase
        if (!isAutoPurge && companyId == activeCompanyId) {
            return Result.failure(IllegalStateException("Switch to another firm first."))
        }

        val summary = inspectFirmData(context, database, companyId)
        val exclusiveFiles = collectCompanyExclusiveMediaFiles(context, db, companyId, checkOtherCompanies = true)
        val allUserTables = VbkDatabaseSnapshotHelper.listUserTables(db)

        database.runInTransaction {
            // Delete from every table that carries company_id (except firm_activity_log)
            allUserTables.forEach { table ->
                if (table in INTERNAL_OR_GLOBAL_TABLES) return@forEach
                val cols = getColumnNames(db, table)
                if (table == "company") {
                    db.execSQL("DELETE FROM `company` WHERE id = ? OR company_id = ?", arrayOf<Any>(companyId, companyId))
                } else if ("company_id" in cols) {
                    db.execSQL("DELETE FROM `$table` WHERE company_id = ?", arrayOf<Any>(companyId))
                }
            }

            // Rebuild FTS4 virtual tables so zero stale search tokens remain for the purged firm
            listOf("party_fts", "item_fts", "txn_fts").forEach { ftsTable ->
                runCatching {
                    db.execSQL("INSERT INTO `$ftsTable`(`$ftsTable`) VALUES('rebuild')")
                }
            }

            // Minimal global log entry (zero business data)
            insertActivityLog(
                db = db,
                firmName = summary.businessName.ifBlank { companyId },
                action = if (isAutoPurge) "AUTO_PURGED" else "PERMANENTLY_DELETED",
                summaryCounts = summary.shortCountsLabel(),
                createdAt = nowMs
            )
        }

        // Delete exclusive media files & per-company media folder after DB commit succeeds
        var deletedFiles = 0
        exclusiveFiles.forEach { file ->
            if (file.exists() && file.isFile && file.delete()) {
                deletedFiles++
            }
        }
        val companyMediaDir = File(context.filesDir, "company_media/$companyId")
        if (companyMediaDir.exists()) {
            companyMediaDir.walkBottomUp().forEach { f ->
                if (f.isFile && f.delete()) deletedFiles++ else if (f.isDirectory) f.delete()
            }
        }
        runCatching {
            val draftPrefs = context.getSharedPreferences("vanijya_process_drafts_v1", Context.MODE_PRIVATE)
            val editor = draftPrefs.edit()
            var removedDraft = false
            draftPrefs.all.keys.forEach { key ->
                if (key.contains(companyId)) {
                    editor.remove(key)
                    removedDraft = true
                }
            }
            if (removedDraft) editor.commit()
        }
        return Result.success(deletedFiles)
    }

    /**
     * Called on startup (and in tests): permanently purges every soft-deleted firm whose
     * 30-day retention window has elapsed.
     */
    fun purgeExpiredDeletedFirms(
        context: Context,
        database: VanijyaDatabase,
        nowMs: Long = System.currentTimeMillis()
    ): FirmPurgeOutcome {
        val db = database.openHelper.writableDatabase
        val cutoffMs = nowMs - RETENTION_MS
        val expiredIds = mutableListOf<String>()
        runCatching {
            db.query(
                "SELECT id FROM `company` WHERE is_deleted = 1 AND deleted_at_ms IS NOT NULL AND deleted_at_ms <= ?",
                arrayOf(cutoffMs.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    expiredIds += c.getString(0)
                }
            }
        }
        val purged = mutableListOf<String>()
        var totalFilesDeleted = 0
        expiredIds.forEach { id ->
            val res = permanentlyDeleteFirm(
                context = context,
                database = database,
                companyId = id,
                actorRole = AppRole.OWNER,
                isAutoPurge = true,
                nowMs = nowMs
            )
            res.onSuccess { files ->
                purged += id
                totalFilesDeleted += files
            }
        }
        return FirmPurgeOutcome(purgedCompanyIds = purged, deletedMediaFilesCount = totalFilesDeleted)
    }

    /**
     * Counts total remaining rows across EVERY table for [companyId] (used in integrity tests to
     * verify zero orphans after permanent deletion).
     */
    fun countRemainingRowsForCompany(database: VanijyaDatabase, companyId: String): Map<String, Long> {
        val db = database.openHelper.readableDatabase
        val counts = linkedMapOf<String, Long>()
        VbkDatabaseSnapshotHelper.listUserTables(db).forEach { table ->
            if (table in INTERNAL_OR_GLOBAL_TABLES) return@forEach
            val cols = getColumnNames(db, table)
            val cnt = when {
                table == "company" -> runCatching {
                    db.query("SELECT COUNT(*) FROM `company` WHERE id = ? OR company_id = ?", arrayOf(companyId, companyId))
                        .use { if (it.moveToFirst()) it.getLong(0) else 0L }
                }.getOrDefault(0L)
                "company_id" in cols -> runCatching {
                    db.query("SELECT COUNT(*) FROM `$table` WHERE company_id = ?", arrayOf(companyId))
                        .use { if (it.moveToFirst()) it.getLong(0) else 0L }
                }.getOrDefault(0L)
                else -> 0L
            }
            if (cnt > 0L) counts[table] = cnt
        }
        return counts
    }

    private fun queryActiveCompanies(db: SupportSQLiteDatabase): List<CompanyEntity> {
        val list = mutableListOf<CompanyEntity>()
        db.query("SELECT id, company_id, business_name, created_at, updated_at FROM `company` WHERE is_deleted = 0 AND deleted_at_ms IS NULL")
            .use { c ->
                while (c.moveToNext()) {
                    list += CompanyEntity(
                        id = c.getString(0),
                        companyId = c.getString(1),
                        businessName = c.getString(2),
                        createdAt = c.getLong(3),
                        updatedAt = c.getLong(4)
                    )
                }
            }
        return list
    }

    private fun insertActivityLog(
        db: SupportSQLiteDatabase,
        firmName: String,
        action: String,
        summaryCounts: String,
        createdAt: Long
    ) {
        db.execSQL(
            "INSERT INTO `firm_activity_log` (`id`, `firm_name`, `action`, `summary_counts`, `created_at`) VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any>(UUID.randomUUID().toString(), firmName, action, summaryCounts, createdAt)
        )
    }

    private fun getColumnNames(db: SupportSQLiteDatabase, table: String): Set<String> {
        val cols = hashSetOf<String>()
        runCatching {
            db.query("PRAGMA table_info(`$table`)").use { c ->
                while (c.moveToNext()) {
                    cols += c.getString(1)
                }
            }
        }
        return cols
    }

    private fun collectCompanyExclusiveMediaFiles(
        context: Context,
        db: SupportSQLiteDatabase,
        companyId: String,
        checkOtherCompanies: Boolean
    ): List<File> {
        val targetPaths = linkedSetOf<String>()
        MEDIA_PATH_QUERIES.forEach { sql ->
            val args = if (sql.contains("OR company_id = ?")) arrayOf(companyId, companyId) else arrayOf(companyId)
            runCatching {
                db.query(sql, args).use { c ->
                    while (c.moveToNext()) {
                        for (i in 0 until c.columnCount) {
                            val raw = c.getString(i).orEmpty().trim()
                            if (raw.isBlank()) continue
                            val clean = raw.removePrefix("file://")
                            if (clean.startsWith("/")) {
                                val f = File(clean)
                                if (f.exists() && f.isFile) {
                                    targetPaths += runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Also scan dedicated company_media/<companyId>/ folder
        val companyDir = File(context.filesDir, "company_media/$companyId")
        if (companyDir.exists() && companyDir.isDirectory) {
            companyDir.walkTopDown().filter { it.isFile }.forEach { f ->
                targetPaths += runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            }
        }

        if (checkOtherCompanies && targetPaths.isNotEmpty()) {
            val sharedByOthers = hashSetOf<String>()
            OTHER_COMPANY_MEDIA_QUERIES.forEach { sql ->
                val args = if (sql.contains("AND company_id != ?")) arrayOf(companyId, companyId) else arrayOf(companyId)
                runCatching {
                    db.query(sql, args).use { c ->
                        while (c.moveToNext()) {
                            for (i in 0 until c.columnCount) {
                                val raw = c.getString(i).orEmpty().trim()
                                if (raw.isBlank()) continue
                                val clean = raw.removePrefix("file://")
                                if (clean.startsWith("/")) {
                                    val f = File(clean)
                                    sharedByOthers += runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
                                }
                            }
                        }
                    }
                }
            }
            targetPaths.removeAll(sharedByOthers)
        }

        return targetPaths.map { File(it) }
    }

    private fun estimateDbBytesForCompany(db: SupportSQLiteDatabase, companyId: String): Long {
        var totalRows = 0L
        VbkDatabaseSnapshotHelper.listUserTables(db).forEach { table ->
            if (table in INTERNAL_OR_GLOBAL_TABLES) return@forEach
            val cols = getColumnNames(db, table)
            if ("company_id" in cols) {
                totalRows += runCatching {
                    db.query("SELECT COUNT(*) FROM `$table` WHERE company_id = ?", arrayOf(companyId))
                        .use { if (it.moveToFirst()) it.getLong(0) else 0L }
                }.getOrDefault(0L)
            }
        }
        return totalRows * 512L // conservative row footprint estimate in bytes
    }
}
