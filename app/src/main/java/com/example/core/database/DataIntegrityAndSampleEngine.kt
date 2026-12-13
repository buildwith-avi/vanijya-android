package com.example.core.database

import android.content.Context
import com.example.core.backup.VbkDatabaseSnapshotHelper
import com.example.core.model.ReconciliationEngine
import com.example.core.model.ReconciliationReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Complete offline health & integrity report for the active business database.
 */
data class DataIntegrityReport(
    val sqliteIntegrityOk: Boolean,
    val sqliteIntegrityMessage: String,
    val foreignKeyViolationCount: Int,
    val reconciliationReport: ReconciliationReport,
    val orphanTxnLineCount: Int,
    val negativeStockItemCount: Int,
    val missingDocNumberCount: Int,
    val databaseSizeBytes: Long,
    val schemaVersion: Int,
    val checkedAtMs: Long = System.currentTimeMillis()
) {
    val partyBalanceMismatches: Int get() = reconciliationReport.partyMismatchCount
    val stockQtyMismatches: Int get() = reconciliationReport.stockMismatchCount

    val totalIssueCount: Int
        get() = (if (sqliteIntegrityOk) 0 else 1) +
            foreignKeyViolationCount +
            partyBalanceMismatches +
            stockQtyMismatches +
            orphanTxnLineCount +
            negativeStockItemCount +
            missingDocNumberCount

    val isHealthy: Boolean get() = totalIssueCount == 0
}

/**
 * Offline Data Integrity & Repair tools (Step 9B Part e):
 * - SQLite PRAGMA integrity_check & foreign_key_check
 * - Party & Stock ledger balance verification (reusing [ReconciliationEngine])
 * - Orphan line item detection & safe soft-delete repair
 * - FTS4 global search index rebuild (`party_fts`, `item_fts`, `txn_fts`)
 * - Safe SQLite query planner optimization (`PRAGMA optimize` + `ANALYZE`)
 */
object DataIntegrityEngine {

    suspend fun runFullDiagnostics(
        context: Context,
        db: VanijyaDatabase,
        companyId: String
    ): DataIntegrityReport = withContext(Dispatchers.IO) {
        val sqlDb = db.openHelper.readableDatabase

        val integrityMsg = sqlDb.query("PRAGMA integrity_check").use { c ->
            if (c.moveToFirst()) c.getString(0).orEmpty() else "unknown"
        }
        val integrityOk = integrityMsg.equals("ok", ignoreCase = true)

        val fkViolations = sqlDb.query("PRAGMA foreign_key_check").use { c -> c.count }

        val s2 = db.step2Dao()
        val s9 = db.step9BDao()
        val reco = if (companyId.isBlank()) {
            ReconciliationReport(System.currentTimeMillis(), emptyList(), emptyList())
        } else {
            ReconciliationEngine.evaluate(
                parties = s2.getPartiesNow(companyId),
                partyLedgerEntries = s2.getAllPartyLedgerEntriesNow(companyId),
                items = s2.getItemsNow(companyId),
                stockLedger = s2.getAllStockLedgerNow(companyId)
            )
        }

        val orphans = if (companyId.isBlank()) 0 else runCatching { s9.countOrphanTxnLines(companyId) }.getOrDefault(0)
        val negStock = if (companyId.isBlank()) 0 else runCatching { s9.countNegativeStockItems(companyId) }.getOrDefault(0)
        val missingDocNo = if (companyId.isBlank()) 0 else runCatching { s9.countMissingDocNumberTxns(companyId) }.getOrDefault(0)

        val dbFile = context.getDatabasePath(VanijyaDatabase.DATABASE_NAME)
        val dbSize = if (dbFile != null && dbFile.exists()) dbFile.length() else 0L

        DataIntegrityReport(
            sqliteIntegrityOk = integrityOk,
            sqliteIntegrityMessage = integrityMsg,
            foreignKeyViolationCount = fkViolations,
            reconciliationReport = reco,
            orphanTxnLineCount = orphans,
            negativeStockItemCount = negStock,
            missingDocNumberCount = missingDocNo,
            databaseSizeBytes = dbSize,
            schemaVersion = VanijyaDatabase.CURRENT_SCHEMA_VERSION
        )
    }

    suspend fun rebuildSearchIndexes(db: VanijyaDatabase): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val sqlDb = db.openHelper.writableDatabase
            sqlDb.execSQL("INSERT INTO `party_fts`(`party_fts`) VALUES('rebuild')")
            sqlDb.execSQL("INSERT INTO `item_fts`(`item_fts`) VALUES('rebuild')")
            sqlDb.execSQL("INSERT INTO `txn_fts`(`txn_fts`) VALUES('rebuild')")
            true
        }.getOrDefault(false)
    }

    suspend fun optimizeDatabase(db: VanijyaDatabase): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val sqlDb = db.openHelper.writableDatabase
            sqlDb.execSQL("ANALYZE")
            sqlDb.query("PRAGMA optimize").use { /* consume */ }
            true
        }.getOrDefault(false)
    }

    suspend fun repairOrphanTxnLines(db: VanijyaDatabase, companyId: String): Int = withContext(Dispatchers.IO) {
        if (companyId.isBlank()) return@withContext 0
        val count = runCatching { db.step9BDao().countOrphanTxnLines(companyId) }.getOrDefault(0)
        if (count <= 0) return@withContext 0
        val now = System.currentTimeMillis()
        db.openHelper.writableDatabase.execSQL(
            """
            UPDATE txn_line
            SET is_deleted = 1, updated_at = ?
            WHERE company_id = ? AND is_deleted = 0
              AND txn_id NOT IN (SELECT id FROM txn WHERE company_id = ?)
            """.trimIndent(),
            arrayOf<Any>(now, companyId, companyId)
        )
        count
    }
}

