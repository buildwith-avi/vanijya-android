package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Step 9B Room Entities (Database v16 — MIGRATION_15_16):
 * - External-content FTS4 virtual tables for instant global search across 100,000+ documents,
 *   parties, and items without duplicating row storage.
 * - Recent global search history table (`recent_search`).
 */
@Entity(
    tableName = "recent_search",
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["searched_at_ms"]),
        Index(value = ["is_deleted"])
    ]
)
data class RecentSearchEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "query") val query: String,
    @ColumnInfo(name = "searched_at_ms") val searchedAtMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Fts4(contentEntity = PartyEntity::class)
@Entity(tableName = "party_fts")
data class PartyFtsEntity(
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "phone") val phone: String,
    @ColumnInfo(name = "gstin") val gstin: String,
    @ColumnInfo(name = "group_name") val groupName: String
)

@Fts4(contentEntity = ItemEntity::class)
@Entity(tableName = "item_fts")
data class ItemFtsEntity(
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "item_code") val itemCode: String,
    @ColumnInfo(name = "hsn_sac_code") val hsnSacCode: String,
    @ColumnInfo(name = "category_name") val categoryName: String,
    @ColumnInfo(name = "brand") val brand: String
)

@Fts4(contentEntity = TxnEntity::class)
@Entity(tableName = "txn_fts")
data class TxnFtsEntity(
    @ColumnInfo(name = "doc_number") val docNumber: String,
    @ColumnInfo(name = "party_name") val partyName: String,
    @ColumnInfo(name = "party_gstin") val partyGstin: String,
    @ColumnInfo(name = "party_phone") val partyPhone: String,
    @ColumnInfo(name = "doc_type") val docType: String
)

/**
 * Step 9B Part (e) — Party Notes & Follow-ups (Room v17 — MIGRATION_16_17).
 * Stores timestamped call/payment/meeting notes per party with optional follow-up reminder dates.
 */
@Entity(
    tableName = "party_note",
    indices = [
        Index(value = ["company_id"]),
        Index(value = ["party_id"]),
        Index(value = ["follow_up_at_ms"]),
        Index(value = ["is_completed"]),
        Index(value = ["is_deleted"])
    ]
)
data class PartyNoteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "party_id") val partyId: String,
    @ColumnInfo(name = "party_name") val partyName: String = "",
    @ColumnInfo(name = "note_text") val noteText: String,
    @ColumnInfo(name = "follow_up_at_ms") val followUpAtMs: Long? = null,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "created_by") val createdBy: String = "Owner",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

