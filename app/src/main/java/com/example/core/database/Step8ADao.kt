package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface Step8ADao {

    @Query("SELECT * FROM backup_log WHERE is_deleted = 0 ORDER BY created_at_ms DESC LIMIT 100")
    fun observeBackupLogs(): Flow<List<BackupLogEntity>>

    @Query("SELECT * FROM backup_log WHERE is_deleted = 0 ORDER BY created_at_ms DESC LIMIT 100")
    suspend fun getBackupLogsOnce(): List<BackupLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBackupLog(entry: BackupLogEntity)

    @Query("UPDATE backup_log SET is_deleted = 1, updated_at = :nowMs WHERE id = :id")
    suspend fun softDeleteBackupLog(id: String, nowMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM backup_log")
    suspend fun clearBackupLogs()

    @Query("SELECT * FROM restore_log WHERE is_deleted = 0 ORDER BY restored_at_ms DESC LIMIT 100")
    fun observeRestoreLogs(): Flow<List<RestoreLogEntity>>

    @Query("SELECT * FROM restore_log WHERE is_deleted = 0 ORDER BY restored_at_ms DESC LIMIT 100")
    suspend fun getRestoreLogsOnce(): List<RestoreLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRestoreLog(entry: RestoreLogEntity)

    @Query("UPDATE restore_log SET safety_snapshot_deleted = 1, updated_at = :nowMs WHERE id = :id")
    suspend fun markSafetySnapshotDeleted(id: String, nowMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM restore_log")
    suspend fun clearRestoreLogs()
}
