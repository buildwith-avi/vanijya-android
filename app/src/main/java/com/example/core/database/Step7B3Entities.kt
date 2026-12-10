package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ============================================================================
// STEP 7B-3: ITR DATA SHEET NOTES & CA PACK EXPORT HISTORY TABLES
//   1. ca_pack_log        (Generated CA Pack ZIP history, size, password flag, status)
//   2. itr_datasheet_note (Manual notes, overrides per ITR field with source, checklist skips)
// All monetary columns are integer paise (Long) — never floating point.
// ============================================================================

@Entity(
    tableName = "ca_pack_log",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("generated_at_ms"),
        Index("is_deleted")
    ]
)
data class CaPackLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String, // e.g., "FY 2025-26", "FY 2026-27"
    @ColumnInfo(name = "law_version") val lawVersion: String = "ITA_2025", // ITA_1961 | ITA_2025
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "local_path") val localPath: String,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long = 0L,
    @ColumnInfo(name = "file_count") val fileCount: Int = 0,
    @ColumnInfo(name = "is_password_protected") val isPasswordProtected: Boolean = false,
    @ColumnInfo(name = "sections_csv") val sectionsCsv: String = "",
    @ColumnInfo(name = "formats_csv") val formatsCsv: String = "PDF,XLSX,CSV",
    @ColumnInfo(name = "checklist_summary") val checklistSummary: String = "",
    @ColumnInfo(name = "status") val status: String = "COMPLETED", // COMPLETED | CANCELLED | FAILED
    @ColumnInfo(name = "generated_at_ms") val generatedAtMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "itr_datasheet_note",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("section_key"),
        Index("field_key"),
        Index("is_deleted")
    ]
)
data class ItrDatasheetNoteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String,
    @ColumnInfo(name = "section_key") val sectionKey: String, // e.g., PROFIT_AND_LOSS, BALANCE_SHEET, CHECKLIST_SKIP
    @ColumnInfo(name = "field_key") val fieldKey: String, // e.g., net_profit, invoice_gaps
    @ColumnInfo(name = "has_override_amount") val hasOverrideAmount: Boolean = false,
    @ColumnInfo(name = "override_amount_paise") val overrideAmountPaise: Long = 0L,
    @ColumnInfo(name = "override_text") val overrideText: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "source_label") val sourceLabel: String = "MANUAL", // BOOKS | MANUAL | SKIPPED
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)
