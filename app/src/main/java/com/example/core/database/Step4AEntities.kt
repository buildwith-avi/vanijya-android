package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ============================================================================
// STEP 4A: PURCHASES, FIFO COST LAYERS & PRODUCTION / ASSEMBLY TABLES
// Tables (3):
//   1. stock_cost_layer
//   2. production_entry
//   3. production_material
// All monetary values are integer paise (Long) — never floating point.
// ============================================================================

@Entity(
    tableName = "stock_cost_layer",
    indices = [
        Index("company_id"),
        Index("item_id"),
        Index("source_txn_id"),
        Index("layer_date"),
        Index("is_deleted")
    ]
)
data class StockCostLayerEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "source_txn_id") val sourceTxnId: String = "",
    @ColumnInfo(name = "source_doc_number") val sourceDocNumber: String = "",
    @ColumnInfo(name = "source_type") val sourceType: String = "PURCHASE", // PURCHASE, OPENING, PRODUCTION, RETURN
    @ColumnInfo(name = "layer_date") val layerDate: Long,
    @ColumnInfo(name = "original_qty") val originalQty: Long,
    @ColumnInfo(name = "remaining_qty") val remainingQty: Long,
    @ColumnInfo(name = "unit_cost_paise") val unitCostPaise: Long,
    @ColumnInfo(name = "batch_id") val batchId: String = "",
    @ColumnInfo(name = "warehouse_id") val warehouseId: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "production_entry",
    indices = [
        Index("company_id"),
        Index("finished_item_id"),
        Index("production_date"),
        Index("is_deleted")
    ]
)
data class ProductionEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "voucher_number") val voucherNumber: String,
    @ColumnInfo(name = "production_date") val productionDate: Long,
    @ColumnInfo(name = "finished_item_id") val finishedItemId: String,
    @ColumnInfo(name = "finished_item_name") val finishedItemName: String,
    @ColumnInfo(name = "output_qty") val outputQty: Long,
    @ColumnInfo(name = "output_unit") val outputUnit: String = "PCS",
    @ColumnInfo(name = "total_material_cost_paise") val totalMaterialCostPaise: Long = 0L,
    @ColumnInfo(name = "overhead_cost_paise") val overheadCostPaise: Long = 0L,
    @ColumnInfo(name = "total_cost_paise") val totalCostPaise: Long = 0L,
    @ColumnInfo(name = "unit_cost_paise") val unitCostPaise: Long = 0L,
    @ColumnInfo(name = "warehouse_id") val warehouseId: String = "",
    @ColumnInfo(name = "warehouse_name") val warehouseName: String = "Main Godown",
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "production_material",
    indices = [
        Index("company_id"),
        Index("production_entry_id"),
        Index("raw_item_id"),
        Index("is_deleted")
    ]
)
data class ProductionMaterialEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "production_entry_id") val productionEntryId: String,
    @ColumnInfo(name = "raw_item_id") val rawItemId: String,
    @ColumnInfo(name = "raw_item_name") val rawItemName: String,
    @ColumnInfo(name = "consumed_qty") val consumedQty: Long,
    @ColumnInfo(name = "unit") val unit: String = "PCS",
    @ColumnInfo(name = "unit_cost_paise") val unitCostPaise: Long = 0L,
    @ColumnInfo(name = "total_cost_paise") val totalCostPaise: Long = 0L,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)
