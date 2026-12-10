package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface Step7B3Dao {

    // ---- CA Pack Log ----
    @Query("SELECT * FROM ca_pack_log WHERE company_id = :companyId AND is_deleted = 0 ORDER BY generated_at_ms DESC")
    fun observeCaPackLogs(companyId: String): Flow<List<CaPackLogEntity>>

    @Query("SELECT * FROM ca_pack_log WHERE company_id = :companyId AND is_deleted = 0 ORDER BY generated_at_ms DESC")
    suspend fun getCaPackLogsOnce(companyId: String): List<CaPackLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCaPackLog(log: CaPackLogEntity)

    @Query("UPDATE ca_pack_log SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun softDeleteCaPackLog(id: String, updatedAt: Long)

    // ---- ITR Data Sheet Notes & Overrides ----
    @Query("SELECT * FROM itr_datasheet_note WHERE company_id = :companyId AND is_deleted = 0 ORDER BY section_key ASC, field_key ASC")
    fun observeItrDatasheetNotes(companyId: String): Flow<List<ItrDatasheetNoteEntity>>

    @Query("SELECT * FROM itr_datasheet_note WHERE company_id = :companyId AND fy_code = :fyCode AND is_deleted = 0 ORDER BY section_key ASC, field_key ASC")
    suspend fun getItrDatasheetNotesForFyOnce(companyId: String, fyCode: String): List<ItrDatasheetNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItrDatasheetNote(note: ItrDatasheetNoteEntity)

    @Query("UPDATE itr_datasheet_note SET is_deleted = 1, updated_at = :updatedAt WHERE id = :id")
    suspend fun softDeleteItrDatasheetNote(id: String, updatedAt: Long)

    // ---- Audit Helper ----
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog7B3(log: AuditLogEntity)

    @Transaction
    suspend fun recordCaPackLogAtomic(log: CaPackLogEntity, auditLog: AuditLogEntity?) {
        upsertCaPackLog(log)
        if (auditLog != null) insertAuditLog7B3(auditLog)
    }

    @Transaction
    suspend fun saveItrDatasheetNoteAtomic(note: ItrDatasheetNoteEntity, auditLog: AuditLogEntity?) {
        upsertItrDatasheetNote(note)
        if (auditLog != null) insertAuditLog7B3(auditLog)
    }

    // ---- Cross-table read helpers for FY-End Checklist & CA Pack ----
    @Query("SELECT * FROM party_ledger_entry WHERE company_id = :companyId ORDER BY entry_date ASC")
    fun observeAllPartyLedgerEntries(companyId: String): Flow<List<PartyLedgerEntryEntity>>

    @Query("SELECT * FROM party_ledger_entry WHERE company_id = :companyId ORDER BY entry_date ASC")
    suspend fun getAllPartyLedgerEntriesNow(companyId: String): List<PartyLedgerEntryEntity>

    @Query("DELETE FROM ca_pack_log")
    suspend fun clearCaPackLogs()

    @Query("DELETE FROM itr_datasheet_note")
    suspend fun clearItrDatasheetNotes()
}

