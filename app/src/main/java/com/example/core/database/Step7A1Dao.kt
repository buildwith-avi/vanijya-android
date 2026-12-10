package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface Step7A1Dao {

    // --- GST Settings ---
    @Query(
        """
        SELECT * FROM gst_setting
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY effective_from_ms DESC, updated_at DESC
        """
    )
    fun observeGstSettings(companyId: String): Flow<List<GstSettingEntity>>

    @Query(
        """
        SELECT * FROM gst_setting
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY effective_from_ms DESC, updated_at DESC
        """
    )
    suspend fun getGstSettingsOnce(companyId: String): List<GstSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGstSetting(setting: GstSettingEntity)

    @Query("UPDATE gst_setting SET is_active = 0, updated_at = :now WHERE company_id = :companyId AND id != :keepId")
    suspend fun deactivateOtherGstSettings(companyId: String, keepId: String, now: Long)

    @Transaction
    suspend fun saveGstSettingWithCompanySyncAtomic(
        setting: GstSettingEntity,
        updatedCompany: CompanyEntity?,
        auditLog: AuditLogEntity?
    ) {
        if (setting.isActive) {
            deactivateOtherGstSettings(setting.companyId, setting.id, setting.updatedAt)
        }
        upsertGstSetting(setting)
        if (updatedCompany != null) {
            upsertCompanyFromGst(updatedCompany)
        }
        if (auditLog != null) {
            insertAuditLogFromGst(auditLog)
        }
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCompanyFromGst(company: CompanyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogFromGst(auditLog: AuditLogEntity)

    // --- GST Return Snapshots ---
    @Query(
        """
        SELECT * FROM gst_return_snapshot
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY period_key DESC, updated_at DESC
        """
    )
    fun observeGstReturnSnapshots(companyId: String): Flow<List<GstReturnSnapshotEntity>>

    @Query(
        """
        SELECT * FROM gst_return_snapshot
        WHERE company_id = :companyId AND period_key = :periodKey AND return_type = :returnType AND is_deleted = 0
        LIMIT 1
        """
    )
    suspend fun findReturnSnapshot(companyId: String, periodKey: String, returnType: String): GstReturnSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGstReturnSnapshot(snapshot: GstReturnSnapshotEntity)

    @Transaction
    suspend fun saveGstReturnSnapshotAtomic(
        snapshot: GstReturnSnapshotEntity,
        auditLog: AuditLogEntity?
    ) {
        upsertGstReturnSnapshot(snapshot)
        if (auditLog != null) {
            insertAuditLogFromGst(auditLog)
        }
    }

    // --- GST Export Log ---
    @Query(
        """
        SELECT * FROM gst_export_log
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY exported_at DESC
        LIMIT 200
        """
    )
    fun observeGstExportLogs(companyId: String): Flow<List<GstExportLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGstExportLog(log: GstExportLogEntity)

    @Transaction
    suspend fun recordGstExportAtomic(
        exportLog: GstExportLogEntity,
        auditLog: AuditLogEntity?
    ) {
        insertGstExportLog(exportLog)
        if (auditLog != null) {
            insertAuditLogFromGst(auditLog)
        }
    }

    @Query("DELETE FROM gst_export_log")
    suspend fun clearGstExportLogs()

    @Query("DELETE FROM gst_return_snapshot")
    suspend fun clearGstReturnSnapshots()

    @Query("DELETE FROM gst_setting")
    suspend fun clearGstSettings()
}
