package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ============================================================================
// STEP 8A: BACKUP & RESTORE LOG TABLES (Room v15 — MIGRATION_14_15)
// Tables: backup_log, restore_log
// ============================================================================

@Entity(
    tableName = "backup_log",
    indices = [
        Index("company_id"),
        Index("created_at_ms"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class BackupLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "business_name") val businessName: String = "",
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "destination_label") val destinationLabel: String = "Local Storage",
    @ColumnInfo(name = "destination_uri") val destinationUri: String = "",
    @ColumnInfo(name = "local_path") val localPath: String = "",
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long = 0L,
    @ColumnInfo(name = "is_encrypted") val isEncrypted: Boolean = true,
    @ColumnInfo(name = "include_media") val includeMedia: Boolean = true,
    @ColumnInfo(name = "total_records") val totalRecords: Long = 0L,
    @ColumnInfo(name = "media_count") val mediaCount: Int = 0,
    @ColumnInfo(name = "schema_version") val schemaVersion: Int = 15,
    @ColumnInfo(name = "app_version") val appVersion: String = "1.0.0",
    @ColumnInfo(name = "record_counts_json") val recordCountsJson: String = "{}",
    @ColumnInfo(name = "status") val status: String = "COMPLETED", // COMPLETED | FAILED | CANCELLED
    @ColumnInfo(name = "error_message") val errorMessage: String = "",
    @ColumnInfo(name = "created_at_ms") val createdAtMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "restore_log",
    indices = [
        Index("company_id"),
        Index("restored_at_ms"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class RestoreLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "source_business_name") val sourceBusinessName: String = "",
    @ColumnInfo(name = "source_file_name") val sourceFileName: String = "",
    @ColumnInfo(name = "restore_mode") val restoreMode: String = "REPLACE_ALL", // REPLACE_ALL | NEW_BUSINESS
    @ColumnInfo(name = "source_schema_version") val sourceSchemaVersion: Int = 15,
    @ColumnInfo(name = "source_app_version") val sourceAppVersion: String = "1.0.0",
    @ColumnInfo(name = "total_records") val totalRecords: Long = 0L,
    @ColumnInfo(name = "media_count") val mediaCount: Int = 0,
    @ColumnInfo(name = "safety_snapshot_path") val safetySnapshotPath: String = "",
    @ColumnInfo(name = "safety_snapshot_deleted") val safetySnapshotDeleted: Boolean = false,
    @ColumnInfo(name = "status") val status: String = "COMPLETED", // COMPLETED | FAILED | ROLLED_BACK
    @ColumnInfo(name = "error_message") val errorMessage: String = "",
    @ColumnInfo(name = "restored_at_ms") val restoredAtMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)
