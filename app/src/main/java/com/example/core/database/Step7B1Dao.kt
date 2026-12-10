package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface Step7B1Dao {

    // --- Opening Balances ---
    @Query(
        """
        SELECT * FROM opening_balance
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY fy_code DESC, side ASC, account_name ASC
        """
    )
    fun observeOpeningBalances(companyId: String): Flow<List<OpeningBalanceEntity>>

    @Query(
        """
        SELECT * FROM opening_balance
        WHERE company_id = :companyId AND fy_code = :fyCode AND is_deleted = 0
        ORDER BY side ASC, account_name ASC
        """
    )
    suspend fun getOpeningBalancesForFyOnce(companyId: String, fyCode: String): List<OpeningBalanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOpeningBalances(items: List<OpeningBalanceEntity>)

    @Query(
        """
        UPDATE opening_balance SET is_deleted = 1, updated_at = :now
        WHERE company_id = :companyId AND fy_code = :fyCode AND is_deleted = 0
        """
    )
    suspend fun softDeleteOpeningBalancesForFy(companyId: String, fyCode: String, now: Long)

    @Transaction
    suspend fun saveOpeningBalancesBatchAtomic(
        companyId: String,
        fyCode: String,
        entries: List<OpeningBalanceEntity>,
        auditLog: AuditLogEntity?
    ) {
        val now = System.currentTimeMillis()
        softDeleteOpeningBalancesForFy(companyId, fyCode, now)
        if (entries.isNotEmpty()) {
            upsertOpeningBalances(entries)
        }
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- Owner Capital & Drawings ---
    @Query(
        """
        SELECT * FROM capital_entry
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY entry_date_ms DESC, created_at DESC
        """
    )
    fun observeCapitalEntries(companyId: String): Flow<List<CapitalEntryEntity>>

    @Query(
        """
        SELECT * FROM capital_entry
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY entry_date_ms DESC
        """
    )
    suspend fun getCapitalEntriesOnce(companyId: String): List<CapitalEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCapitalEntry(entry: CapitalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashEntry(entry: CashEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntry(entry: BankEntryEntity)

    @Query("SELECT * FROM capital_entry WHERE id = :entryId AND is_deleted = 0 LIMIT 1")
    suspend fun getCapitalEntryById(entryId: String): CapitalEntryEntity?

    @Query("UPDATE capital_entry SET is_deleted = 1, updated_at = :now WHERE id = :entryId")
    suspend fun softDeleteCapitalEntry(entryId: String, now: Long)

    @Query("UPDATE cash_entry SET is_deleted = 1, updated_at = :now WHERE id = :cashEntryId")
    suspend fun softDeleteCashEntry(cashEntryId: String, now: Long)

    @Query("UPDATE bank_entry SET is_deleted = 1, updated_at = :now WHERE id = :bankEntryId")
    suspend fun softDeleteBankEntry(bankEntryId: String, now: Long)

    @Transaction
    suspend fun recordCapitalEntryWithCashBankAtomic(
        entry: CapitalEntryEntity,
        cashEntry: CashEntryEntity?,
        bankEntry: BankEntryEntity?,
        auditLog: AuditLogEntity?
    ) {
        upsertCapitalEntry(entry)
        if (cashEntry != null) {
            upsertCashEntry(cashEntry)
        }
        if (bankEntry != null) {
            upsertBankEntry(bankEntry)
        }
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Transaction
    suspend fun deleteCapitalEntryAtomic(
        entryId: String,
        now: Long,
        auditLog: AuditLogEntity?
    ) {
        val existing = getCapitalEntryById(entryId) ?: return
        softDeleteCapitalEntry(entryId, now)
        if (existing.cashEntryId.isNotBlank()) {
            softDeleteCashEntry(existing.cashEntryId, now)
        }
        if (existing.bankEntryId.isNotBlank()) {
            softDeleteBankEntry(existing.bankEntryId, now)
        }
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- Account Head Mappings ---
    @Query(
        """
        SELECT * FROM account_head_mapping
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY source_type ASC, source_key ASC
        """
    )
    fun observeAccountHeadMappings(companyId: String): Flow<List<AccountHeadMappingEntity>>

    @Query(
        """
        SELECT * FROM account_head_mapping
        WHERE company_id = :companyId AND is_deleted = 0
        """
    )
    suspend fun getAccountHeadMappingsOnce(companyId: String): List<AccountHeadMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccountHeadMapping(item: AccountHeadMappingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccountHeadMappings(items: List<AccountHeadMappingEntity>)

    @Transaction
    suspend fun saveAccountHeadMappingAtomic(item: AccountHeadMappingEntity, auditLog: AuditLogEntity?) {
        upsertAccountHeadMapping(item)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- FY Closing Snapshots & Year Locking ---
    @Query(
        """
        SELECT * FROM fy_closing_snapshot
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY fy_start_ms DESC
        """
    )
    fun observeFyClosingSnapshots(companyId: String): Flow<List<FyClosingSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFyClosingSnapshot(snapshot: FyClosingSnapshotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFinancialYear(fy: FinancialYearEntity)

    @Query(
        """
        UPDATE fy_closing_snapshot SET is_locked = :locked, updated_at = :now
        WHERE company_id = :companyId AND fy_code = :fyCode AND is_deleted = 0
        """
    )
    suspend fun updateSnapshotLock(companyId: String, fyCode: String, locked: Boolean, now: Long)

    @Query(
        """
        UPDATE financial_year SET is_locked = :locked, updated_at = :now
        WHERE company_id = :companyId AND fy_code = :fyCode AND is_deleted = 0
        """
    )
    suspend fun updateFinancialYearLock(companyId: String, fyCode: String, locked: Boolean, now: Long)

    @Transaction
    suspend fun closeFinancialYearAtomic(
        snapshot: FyClosingSnapshotEntity,
        nextFyCode: String,
        nextFyOpeningBalances: List<OpeningBalanceEntity>,
        nextFinancialYear: FinancialYearEntity?,
        lockClosedYear: Boolean,
        auditLog: AuditLogEntity?
    ) {
        val now = snapshot.updatedAt
        upsertFyClosingSnapshot(snapshot.copy(isLocked = lockClosedYear))
        updateFinancialYearLock(snapshot.companyId, snapshot.fyCode, lockClosedYear, now)
        if (nextFinancialYear != null) {
            upsertFinancialYear(nextFinancialYear)
        }
        softDeleteOpeningBalancesForFy(snapshot.companyId, nextFyCode, now)
        if (nextFyOpeningBalances.isNotEmpty()) {
            upsertOpeningBalances(nextFyOpeningBalances)
        }
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Transaction
    suspend fun toggleFyLockAtomic(
        companyId: String,
        fyCode: String,
        locked: Boolean,
        now: Long,
        auditLog: AuditLogEntity?
    ) {
        updateSnapshotLock(companyId, fyCode, locked, now)
        updateFinancialYearLock(companyId, fyCode, locked, now)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- Report Favourites & Recent History ---
    @Query(
        """
        SELECT * FROM report_favourite
        WHERE company_id = :companyId
        ORDER BY last_opened_at_ms DESC, report_id ASC
        """
    )
    fun observeReportFavourites(companyId: String): Flow<List<ReportFavouriteEntity>>

    @Query(
        """
        SELECT * FROM report_favourite
        WHERE company_id = :companyId AND report_id = :reportId
        LIMIT 1
        """
    )
    suspend fun findReportFavourite(companyId: String, reportId: String): ReportFavouriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReportFavourite(fav: ReportFavouriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReportFavourites(favs: List<ReportFavouriteEntity>)

    @Transaction
    suspend fun toggleReportFavouriteAtomic(companyId: String, reportId: String, now: Long) {
        val existing = findReportFavourite(companyId, reportId)
        val updated = if (existing != null) {
            existing.copy(isFavourite = !existing.isFavourite, updatedAt = now)
        } else {
            ReportFavouriteEntity(
                id = "rfav_${companyId}_$reportId",
                companyId = companyId,
                reportId = reportId,
                isFavourite = true,
                lastOpenedAtMs = 0L,
                openCount = 0,
                updatedAt = now
            )
        }
        upsertReportFavourite(updated)
    }

    @Transaction
    suspend fun recordReportOpenedAtomic(companyId: String, reportId: String, now: Long) {
        val existing = findReportFavourite(companyId, reportId)
        val updated = if (existing != null) {
            existing.copy(lastOpenedAtMs = now, openCount = existing.openCount + 1, updatedAt = now)
        } else {
            ReportFavouriteEntity(
                id = "rfav_${companyId}_$reportId",
                companyId = companyId,
                reportId = reportId,
                isFavourite = false,
                lastOpenedAtMs = now,
                openCount = 1,
                updatedAt = now
            )
        }
        upsertReportFavourite(updated)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("DELETE FROM opening_balance")
    suspend fun clearOpeningBalances()

    @Query("DELETE FROM capital_entry")
    suspend fun clearCapitalEntries()

    @Query("DELETE FROM account_head_mapping")
    suspend fun clearAccountHeadMappings()

    @Query("DELETE FROM fy_closing_snapshot")
    suspend fun clearFyClosingSnapshots()

    @Query("DELETE FROM report_favourite")
    suspend fun clearReportFavourites()
}
