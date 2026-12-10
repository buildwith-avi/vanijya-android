package com.example.core.model

import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.StockLedgerEntity

data class PartyReconciliationRow(
    val partyId: String,
    val partyName: String,
    val partyType: String,
    val storedBalancePaise: Long,
    val ledgerSumPaise: Long,
    val diffPaise: Long,
    val isOk: Boolean
)

data class StockReconciliationRow(
    val itemId: String,
    val itemName: String,
    val unit: String,
    val storedQty: Long,
    val ledgerSumQty: Long,
    val diffQty: Long,
    val isOk: Boolean
)

data class ReconciliationReport(
    val checkedAtMs: Long,
    val partyRows: List<PartyReconciliationRow>,
    val stockRows: List<StockReconciliationRow>
) {
    val partyMismatchCount: Int get() = partyRows.count { !it.isOk }
    val stockMismatchCount: Int get() = stockRows.count { !it.isOk }
    val totalMismatchCount: Int get() = partyMismatchCount + stockMismatchCount
    val isAllOk: Boolean get() = totalMismatchCount == 0
}

/**
 * Pure offline reconciliation self-check engine.
 * Verifies:
 * 1. Every active party's stored `currentBalancePaise` equals the sum of its active
 *    `party_ledger_entry` rows (`debitPaise - creditPaise`).
 * 2. Every active product item's stored `currentStockQty` equals the sum of its active
 *    `stock_ledger` movements (`qtyDelta`).
 */
object ReconciliationEngine {

    fun evaluate(
        parties: List<PartyEntity>,
        partyLedgerEntries: List<PartyLedgerEntryEntity>,
        items: List<ItemEntity>,
        stockLedger: List<StockLedgerEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): ReconciliationReport {
        val ledgerByPartyId = partyLedgerEntries
            .filter { !it.isDeleted }
            .groupBy { it.partyId }

        val partyRows = parties
            .filter { !it.isDeleted }
            .sortedBy { it.name.lowercase() }
            .map { party ->
                val entries = ledgerByPartyId[party.id].orEmpty()
                val ledgerSum = entries.sumOf { it.debitPaise - it.creditPaise }
                val diff = party.currentBalancePaise - ledgerSum
                PartyReconciliationRow(
                    partyId = party.id,
                    partyName = party.name,
                    partyType = party.partyType,
                    storedBalancePaise = party.currentBalancePaise,
                    ledgerSumPaise = ledgerSum,
                    diffPaise = diff,
                    isOk = diff == 0L
                )
            }

        val stockLedgerByItemId = stockLedger
            .filter { !it.isDeleted }
            .groupBy { it.itemId }

        val stockRows = items
            .filter { !it.isDeleted && it.itemType == "PRODUCT" }
            .sortedBy { it.name.lowercase() }
            .map { item ->
                val entries = stockLedgerByItemId[item.id].orEmpty()
                val ledgerSum = entries.sumOf { it.qtyDelta }
                val diff = item.currentStockQty - ledgerSum
                StockReconciliationRow(
                    itemId = item.id,
                    itemName = item.name,
                    unit = item.primaryUnit,
                    storedQty = item.currentStockQty,
                    ledgerSumQty = ledgerSum,
                    diffQty = diff,
                    isOk = diff == 0L
                )
            }

        return ReconciliationReport(
            checkedAtMs = nowMs,
            partyRows = partyRows,
            stockRows = stockRows
        )
    }
}
