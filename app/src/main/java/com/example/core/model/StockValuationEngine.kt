package com.example.core.model

import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity

/**
 * User-selectable inventory valuation / costing methods.
 * Persisted in AppPreferencesState and applied across purchases, sales COGS, returns, and production.
 */
enum class StockCostingMethod(val label: String, val subtitle: String) {
    WEIGHTED_AVERAGE(
        label = "Weighted Average",
        subtitle = "Blends existing stock cost with every new purchase (incl. landed cost)"
    ),
    FIFO(
        label = "FIFO (First-In, First-Out)",
        subtitle = "Consumes oldest purchase cost layers first on sales & production"
    )
}

/**
 * How bill-level landed costs (freight, packing, duties) are apportioned across purchase lines.
 */
enum class LandedCostAllocationMode(val label: String) {
    BY_VALUE("By Value"),
    BY_QUANTITY("By Quantity")
}

data class LandedCostLineInput(
    val lineIndex: Int,
    val qty: Long,
    val freeQty: Long = 0L,
    val taxableValuePaise: Long
) {
    val totalUnits: Long get() = (qty.coerceAtLeast(0L) + freeQty.coerceAtLeast(0L))
}

data class FifoLayerSnapshot(
    val layerId: String,
    val remainingQty: Long,
    val unitCostPaise: Long
)

data class FifoLayerConsumption(
    val layerId: String,
    val consumedQty: Long,
    val remainingQtyAfter: Long,
    val unitCostPaise: Long,
    val costPaise: Long
)

data class FifoConsumptionResult(
    val consumptions: List<FifoLayerConsumption>,
    val totalCostPaise: Long,
    val averageUnitCostPaise: Long,
    val unallocatedQty: Long
)

data class NegativeStockWarning(
    val itemId: String,
    val itemName: String,
    val requestedQty: Long,
    val onHandQty: Long,
    val reservedQty: Long,
    val availableQty: Long,
    val shortfallQty: Long,
    val unit: String
)

/**
 * Pure integer-paise inventory valuation, landed-cost apportionment, FIFO layer consumption,
 * Sale-Order stock reservation, and negative-stock evaluation engine.
 * Zero floating-point arithmetic.
 */
object StockValuationEngine {

    /**
     * Apportions total landed cost (freight, packing, customs/duties) across purchase lines
     * using exact integer-paise math so the sum of apportioned amounts ALWAYS equals totalChargesPaise.
     */
    fun allocateLandedCostPaise(
        lines: List<LandedCostLineInput>,
        totalChargesPaise: Long,
        mode: LandedCostAllocationMode
    ): List<Long> {
        if (lines.isEmpty() || totalChargesPaise <= 0L) {
            return List(lines.size) { 0L }
        }
        val weights: List<Long> = when (mode) {
            LandedCostAllocationMode.BY_VALUE -> lines.map { it.taxableValuePaise.coerceAtLeast(0L) }
            LandedCostAllocationMode.BY_QUANTITY -> lines.map { it.totalUnits.coerceAtLeast(0L) }
        }
        val totalWeight = weights.sum()
        if (totalWeight <= 0L) {
            // Fallback to equal split if all weights are zero
            val baseShare = totalChargesPaise / lines.size
            val rem = totalChargesPaise - baseShare * lines.size
            return lines.indices.map { idx -> baseShare + if (idx == 0) rem else 0L }
        }

        val allocations = MutableList(lines.size) { idx ->
            val w = weights[idx]
            if (w <= 0L) 0L else (totalChargesPaise * w) / totalWeight
        }
        val allocatedSum = allocations.sum()
        val remainder = totalChargesPaise - allocatedSum
        if (remainder != 0L) {
            // Assign rounding remainder (a few paise) to the highest-weight line for deterministic accuracy
            val targetIdx = weights.indices.maxByOrNull { weights[it] } ?: 0
            allocations[targetIdx] = allocations[targetIdx] + remainder
        }
        return allocations
    }

    /**
     * Computes effective unit purchase cost in paise including apportioned landed cost.
     * Uses half-up integer division.
     */
    fun effectiveUnitCostPaise(
        taxableValuePaise: Long,
        landedCostPaise: Long,
        totalUnits: Long,
        fallbackUnitPricePaise: Long = 0L
    ): Long {
        if (totalUnits <= 0L) return fallbackUnitPricePaise.coerceAtLeast(0L)
        val totalCost = (taxableValuePaise + landedCostPaise).coerceAtLeast(0L)
        return (totalCost + (totalUnits / 2L)) / totalUnits
    }

    /**
     * Computes weighted-average unit purchase cost after adding new purchase stock.
     * If existing stock <= 0 (e.g. starting from 0 or recovering from negative stock),
     * adopts the incoming purchase unit cost directly.
     */
    fun computeWeightedAverageUnitCostPaise(
        existingQty: Long,
        existingUnitCostPaise: Long,
        addedQty: Long,
        addedUnitCostPaise: Long
    ): Long {
        val safeAddedQty = addedQty.coerceAtLeast(0L)
        if (safeAddedQty <= 0L) return existingUnitCostPaise.coerceAtLeast(0L)
        if (existingQty <= 0L || existingUnitCostPaise <= 0L) {
            return addedUnitCostPaise.coerceAtLeast(0L)
        }
        val existingValue = existingQty * existingUnitCostPaise
        val addedValue = safeAddedQty * addedUnitCostPaise.coerceAtLeast(0L)
        val totalQty = existingQty + safeAddedQty
        if (totalQty <= 0L) return addedUnitCostPaise.coerceAtLeast(0L)
        return ((existingValue + addedValue) + (totalQty / 2L)) / totalQty
    }

    /**
     * Consumes stock from FIFO layers in chronological order (oldest first).
     * Any qty exceeding available layers falls back to [fallbackUnitCostPaise].
     */
    fun consumeFifoLayers(
        orderedLayers: List<FifoLayerSnapshot>,
        qtyToConsume: Long,
        fallbackUnitCostPaise: Long
    ): FifoConsumptionResult {
        var remaining = qtyToConsume.coerceAtLeast(0L)
        if (remaining == 0L) {
            return FifoConsumptionResult(
                consumptions = emptyList(),
                totalCostPaise = 0L,
                averageUnitCostPaise = fallbackUnitCostPaise.coerceAtLeast(0L),
                unallocatedQty = 0L
            )
        }

        val consumptions = mutableListOf<FifoLayerConsumption>()
        var totalCost = 0L

        for (layer in orderedLayers) {
            if (remaining <= 0L) break
            val available = layer.remainingQty.coerceAtLeast(0L)
            if (available <= 0L) continue
            val take = minOf(available, remaining)
            val cost = take * layer.unitCostPaise.coerceAtLeast(0L)
            consumptions += FifoLayerConsumption(
                layerId = layer.layerId,
                consumedQty = take,
                remainingQtyAfter = available - take,
                unitCostPaise = layer.unitCostPaise.coerceAtLeast(0L),
                costPaise = cost
            )
            totalCost += cost
            remaining -= take
        }

        if (remaining > 0L) {
            totalCost += remaining * fallbackUnitCostPaise.coerceAtLeast(0L)
        }

        val avgUnit = ((totalCost) + (qtyToConsume / 2L)) / qtyToConsume
        return FifoConsumptionResult(
            consumptions = consumptions,
            totalCostPaise = totalCost,
            averageUnitCostPaise = avgUnit,
            unallocatedQty = remaining
        )
    }

    /**
     * Computes stock value of an item under the selected costing method.
     */
    fun computeItemValuationPaise(
        item: ItemEntity,
        activeLayers: List<StockCostLayerEntity>,
        method: StockCostingMethod
    ): Long {
        if (item.itemType != "PRODUCT" || item.currentStockQty <= 0L) return 0L
        return when (method) {
            StockCostingMethod.WEIGHTED_AVERAGE -> {
                item.currentStockQty * item.purchasePricePaise.coerceAtLeast(0L)
            }
            StockCostingMethod.FIFO -> {
                val itemLayers = activeLayers.filter {
                    !it.isDeleted && it.itemId == item.id && it.remainingQty > 0L
                }
                if (itemLayers.isEmpty()) {
                    item.currentStockQty * item.purchasePricePaise.coerceAtLeast(0L)
                } else {
                    val layerQty = itemLayers.sumOf { it.remainingQty }
                    val layerVal = itemLayers.sumOf { it.remainingQty * it.unitCostPaise.coerceAtLeast(0L) }
                    val extraQty = (item.currentStockQty - layerQty).coerceAtLeast(0L)
                    layerVal + (extraQty * item.purchasePricePaise.coerceAtLeast(0L))
                }
            }
        }
    }

    /**
     * Computes reserved stock quantities per item from all open/pending/partially-fulfilled Sale Orders.
     * Excludes Cancelled, Completed, and Converted Sale Orders (and optionally a specific editing txnId).
     */
    fun computeReservedQtyByItemId(
        transactions: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        txnLinks: List<com.example.core.database.TxnLinkEntity> = emptyList(),
        excludeTxnId: String? = null
    ): Map<String, Long> {
        val convertedSourceIds = txnLinks
            .filter { !it.isDeleted }
            .map { it.sourceTxnId }
            .toSet()

        val openSaleOrderIds = transactions
            .filter { txn ->
                !txn.isDeleted &&
                    txn.docType == SalesDocTypes.SALE_ORDER &&
                    txn.id != excludeTxnId &&
                    txn.id !in convertedSourceIds &&
                    !txn.status.equals("Cancelled", ignoreCase = true) &&
                    !txn.status.equals("Completed", ignoreCase = true) &&
                    !txn.status.equals("Converted", ignoreCase = true)
            }
            .map { it.id }
            .toSet()

        if (openSaleOrderIds.isEmpty()) return emptyMap()

        val reserved = mutableMapOf<String, Long>()
        txnLines.forEach { line ->
            if (!line.isDeleted && line.txnId in openSaleOrderIds && line.itemId.isNotBlank()) {
                val qty = (line.qty.coerceAtLeast(0L) + line.freeQty.coerceAtLeast(0L))
                if (qty > 0L) {
                    reserved[line.itemId] = (reserved[line.itemId] ?: 0L) + qty
                }
            }
        }
        return reserved
    }

    /**
     * Evaluates whether outward stock documents (Sales, Challans, Purchase Returns, Sale Orders)
     * would drive any product into negative available stock (accounting for reserved Sale Orders).
     */
    fun evaluateNegativeStockWarnings(
        docType: String,
        requestedQtyByItemId: Map<String, Long>,
        items: List<ItemEntity>,
        reservedQtyByItemId: Map<String, Long>
    ): List<NegativeStockWarning> {
        val checksAvailability = docType in setOf(
            SalesDocTypes.TAX_INVOICE,
            SalesDocTypes.BILL_OF_SUPPLY,
            SalesDocTypes.CASH_SALE,
            SalesDocTypes.DELIVERY_CHALLAN,
            SalesDocTypes.SALE_ORDER,
            SalesDocTypes.DEBIT_NOTE
        )
        if (!checksAvailability || requestedQtyByItemId.isEmpty()) return emptyList()

        val itemById = items.filter { !it.isDeleted && it.itemType == "PRODUCT" }.associateBy { it.id }
        val warnings = mutableListOf<NegativeStockWarning>()

        requestedQtyByItemId.forEach { (itemId, reqQty) ->
            if (reqQty <= 0L) return@forEach
            val item = itemById[itemId] ?: return@forEach
            val reserved = reservedQtyByItemId[itemId] ?: 0L
            val available = item.currentStockQty - reserved
            if (reqQty > available) {
                warnings += NegativeStockWarning(
                    itemId = item.id,
                    itemName = item.name,
                    requestedQty = reqQty,
                    onHandQty = item.currentStockQty,
                    reservedQty = reserved,
                    availableQty = available,
                    shortfallQty = reqQty - available.coerceAtLeast(0L),
                    unit = item.primaryUnit
                )
            }
        }
        return warnings
    }

    /**
     * Identifies Dead Stock: active PRODUCT items with stock > 0 that have had NO outward or inward
     * commercial movement within the last [noMovementDays] days.
     */
    fun computeDeadStockItems(
        items: List<ItemEntity>,
        stockLedger: List<StockLedgerEntity>,
        noMovementDays: Int = 60,
        stockCostLayers: List<StockCostLayerEntity> = emptyList(),
        costingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
        nowMs: Long = System.currentTimeMillis()
    ): List<DeadStockItemRow> {
        val dayMs = 86_400_000L
        val safeDays = noMovementDays.coerceAtLeast(1)
        val cutoffMs = nowMs - safeDays * dayMs

        val activeMovesByItem = stockLedger
            .filter { !it.isDeleted && it.movementType != "PRICE_REVISION" }
            .groupBy { it.itemId }

        return items
            .filter { !it.isDeleted && it.itemType == "PRODUCT" && it.currentStockQty > 0L }
            .mapNotNull { item ->
                val movements = activeMovesByItem[item.id].orEmpty()
                // Ignore pure OPENING if there are subsequent commercial movements; otherwise use OPENING/createdAt
                val nonOpeningMoves = movements.filter { it.movementType != "OPENING" }
                val lastMovementDateMs = when {
                    nonOpeningMoves.isNotEmpty() -> nonOpeningMoves.maxOf { it.movementDate }
                    movements.isNotEmpty() -> movements.maxOf { it.movementDate }
                    item.openingStockDate > 0L -> item.openingStockDate
                    else -> item.createdAt
                }
                if (lastMovementDateMs <= cutoffMs) {
                    val daysIdle = ((nowMs - lastMovementDateMs) / dayMs).coerceAtLeast(safeDays.toLong()).toInt()
                    val stockValue = computeItemValuationPaise(item, stockCostLayers, costingMethod)
                    DeadStockItemRow(
                        item = item,
                        lastMovementDateMs = lastMovementDateMs,
                        daysWithoutMovement = daysIdle,
                        stockValuePaise = stockValue
                    )
                } else {
                    null
                }
            }
            .sortedByDescending { it.stockValuePaise }
    }

    /**
     * Evaluates all active batches with an expiry date for the Expiry Report.
     * [horizonDays] <= 0 includes all batches with expiry dates; otherwise includes expired + expiring within [horizonDays].
     */
    fun computeExpiryBatchRows(
        batches: List<ItemBatchEntity>,
        items: List<ItemEntity>,
        horizonDays: Int = 90,
        nowMs: Long = System.currentTimeMillis()
    ): List<ExpiryBatchReportRow> {
        val dayMs = 86_400_000L
        val itemById = items.filter { !it.isDeleted }.associateBy { it.id }
        return batches
            .filter { !it.isDeleted && it.availableQty > 0L && it.expiryDate > 0L }
            .mapNotNull { batch ->
                val item = itemById[batch.itemId]
                val daysLeft = ((batch.expiryDate - nowMs) / dayMs).toInt()
                if (horizonDays > 0 && daysLeft > horizonDays) return@mapNotNull null
                val status = when {
                    daysLeft < 0 -> "Expired"
                    daysLeft <= 30 -> "Expiring 30d"
                    daysLeft <= 60 -> "Expiring 60d"
                    daysLeft <= 90 -> "Expiring 90d"
                    else -> "Safe"
                }
                val unitCost = batch.purchasePricePaise.takeIf { it > 0L }
                    ?: item?.purchasePricePaise?.coerceAtLeast(0L)
                    ?: 0L
                ExpiryBatchReportRow(
                    batch = batch,
                    itemName = item?.name ?: "Item ${batch.itemId.takeLast(6)}",
                    categoryName = item?.categoryName?.ifBlank { "General" } ?: "General",
                    unit = item?.primaryUnit ?: "PCS",
                    daysRemaining = daysLeft,
                    statusLabel = status,
                    valueAtRiskPaise = batch.availableQty * unitCost
                )
            }
            .sortedBy { it.batch.expiryDate }
    }

    /**
     * Computes item-wise gross profit from active Sale invoices & line items.
     * Uses exact integer paise math; margin is expressed in basis points (100 bps = 1.00%).
     */
    fun computeItemWiseProfit(
        transactions: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        items: List<ItemEntity>
    ): List<ItemProfitRow> {
        val saleTxnIds = transactions
            .filter {
                !it.isDeleted &&
                    it.status != "Cancelled" &&
                    it.docType in setOf(
                        SalesDocTypes.TAX_INVOICE,
                        SalesDocTypes.BILL_OF_SUPPLY,
                        SalesDocTypes.CASH_SALE
                    )
            }
            .map { it.id }
            .toSet()

        val creditNoteIds = transactions
            .filter { !it.isDeleted && it.status != "Cancelled" && it.docType == SalesDocTypes.CREDIT_NOTE }
            .map { it.id }
            .toSet()

        val itemById = items.filter { !it.isDeleted }.associateBy { it.id }

        data class Acc(
            var itemId: String,
            var itemName: String,
            var categoryName: String,
            var unit: String,
            var qtySold: Long = 0L,
            var salesRevenuePaise: Long = 0L,
            var cogsPaise: Long = 0L
        )

        val map = LinkedHashMap<String, Acc>()
        txnLines.filter { !it.isDeleted && (it.txnId in saleTxnIds || it.txnId in creditNoteIds) }
            .forEach { line ->
                val sign = if (line.txnId in creditNoteIds) -1L else 1L
                val key = line.itemId.ifBlank { line.itemName }
                val item = itemById[line.itemId]
                val acc = map.getOrPut(key) {
                    Acc(
                        itemId = line.itemId,
                        itemName = line.itemName.ifBlank { item?.name ?: "Item" },
                        categoryName = item?.categoryName?.ifBlank { "General" } ?: "General",
                        unit = line.unit.ifBlank { item?.primaryUnit ?: "PCS" }
                    )
                }
                val qty = line.qty.coerceAtLeast(0L)
                val unitCost = line.purchaseCostPaise.takeIf { it > 0L }
                    ?: item?.purchasePricePaise?.coerceAtLeast(0L)
                    ?: 0L
                val lineRevenue = if (line.taxablePaise > 0L) line.taxablePaise else (qty * line.unitPricePaise)
                val lineCogs = qty * unitCost

                acc.qtySold += sign * qty
                acc.salesRevenuePaise += sign * lineRevenue
                acc.cogsPaise += sign * lineCogs
            }

        return map.values.map { acc ->
            val profit = acc.salesRevenuePaise - acc.cogsPaise
            val marginBps = if (acc.salesRevenuePaise > 0L) {
                ((profit * 10_000L) / acc.salesRevenuePaise).toInt()
            } else {
                0
            }
            ItemProfitRow(
                itemId = acc.itemId,
                itemName = acc.itemName,
                categoryName = acc.categoryName,
                unit = acc.unit,
                qtySold = acc.qtySold,
                salesRevenuePaise = acc.salesRevenuePaise,
                cogsPaise = acc.cogsPaise,
                grossProfitPaise = profit,
                marginBps = marginBps
            )
        }.sortedByDescending { it.grossProfitPaise }
    }
}

data class DeadStockItemRow(
    val item: ItemEntity,
    val lastMovementDateMs: Long,
    val daysWithoutMovement: Int,
    val stockValuePaise: Long
)

data class ExpiryBatchReportRow(
    val batch: ItemBatchEntity,
    val itemName: String,
    val categoryName: String,
    val unit: String,
    val daysRemaining: Int,
    val statusLabel: String,
    val valueAtRiskPaise: Long
)

data class ItemProfitRow(
    val itemId: String,
    val itemName: String,
    val categoryName: String,
    val unit: String,
    val qtySold: Long,
    val salesRevenuePaise: Long,
    val cogsPaise: Long,
    val grossProfitPaise: Long,
    val marginBps: Int
)

