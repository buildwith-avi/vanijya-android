package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.core.model.CashBankConstants
import com.example.core.model.FifoLayerSnapshot
import com.example.core.model.LandedCostAllocationMode
import com.example.core.model.LandedCostLineInput
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import com.example.core.model.StockCostingMethod
import com.example.core.model.StockValuationEngine
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface Step3ADao {

    // ========================================================================
    // 1. OBSERVERS & QUERIES
    // ========================================================================

    @Query("SELECT * FROM txn WHERE company_id = :companyId AND is_deleted = 0 ORDER BY txn_date DESC, created_at DESC")
    fun observeTransactions(companyId: String): Flow<List<TxnEntity>>

    @Query("SELECT * FROM txn WHERE company_id = :companyId AND is_deleted = 0 ORDER BY txn_date DESC, created_at DESC")
    suspend fun getTransactionsNow(companyId: String): List<TxnEntity>

    @Query("SELECT * FROM txn WHERE id = :txnId AND is_deleted = 0 LIMIT 1")
    suspend fun getTxnByIdNow(txnId: String): TxnEntity?

    @Query("SELECT * FROM txn_line WHERE company_id = :companyId AND is_deleted = 0 ORDER BY txn_id ASC, line_index ASC")
    fun observeAllTxnLines(companyId: String): Flow<List<TxnLineEntity>>

    @Query("SELECT * FROM txn_line WHERE txn_id = :txnId AND is_deleted = 0 ORDER BY line_index ASC")
    suspend fun getTxnLinesForTxnNow(txnId: String): List<TxnLineEntity>

    @Query("SELECT * FROM txn_charge WHERE company_id = :companyId AND is_deleted = 0 ORDER BY created_at ASC")
    fun observeAllTxnCharges(companyId: String): Flow<List<TxnChargeEntity>>

    @Query("SELECT * FROM txn_charge WHERE txn_id = :txnId AND is_deleted = 0 ORDER BY created_at ASC")
    suspend fun getTxnChargesForTxnNow(txnId: String): List<TxnChargeEntity>

    @Query("SELECT * FROM txn_tax_line WHERE company_id = :companyId AND is_deleted = 0 ORDER BY hsn_sac_code ASC")
    fun observeAllTxnTaxLines(companyId: String): Flow<List<TxnTaxLineEntity>>

    @Query("SELECT * FROM txn_tax_line WHERE txn_id = :txnId AND is_deleted = 0 ORDER BY hsn_sac_code ASC")
    suspend fun getTxnTaxLinesForTxnNow(txnId: String): List<TxnTaxLineEntity>

    @Query("SELECT * FROM txn_link WHERE company_id = :companyId AND is_deleted = 0 ORDER BY created_at DESC")
    fun observeTxnLinks(companyId: String): Flow<List<TxnLinkEntity>>

    @Query("SELECT * FROM payment WHERE company_id = :companyId AND is_deleted = 0 ORDER BY payment_date DESC, created_at DESC")
    fun observePayments(companyId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payment WHERE id = :paymentId AND is_deleted = 0 LIMIT 1")
    suspend fun getPaymentByIdNow(paymentId: String): PaymentEntity?

    @Query("SELECT * FROM payment_allocation WHERE company_id = :companyId AND is_deleted = 0 ORDER BY created_at DESC")
    fun observeAllPaymentAllocations(companyId: String): Flow<List<PaymentAllocationEntity>>

    @Query("SELECT * FROM payment_allocation WHERE payment_id = :paymentId AND is_deleted = 0 ORDER BY created_at ASC")
    suspend fun getAllocationsForPaymentNow(paymentId: String): List<PaymentAllocationEntity>

    @Query("SELECT * FROM cheque WHERE company_id = :companyId AND is_deleted = 0 ORDER BY due_date ASC, created_at DESC")
    fun observeCheques(companyId: String): Flow<List<ChequeEntity>>

    @Query("SELECT * FROM cheque WHERE id = :chequeId AND is_deleted = 0 LIMIT 1")
    suspend fun getChequeByIdNow(chequeId: String): ChequeEntity?

    @Query("SELECT * FROM recurring_template WHERE company_id = :companyId AND is_deleted = 0 ORDER BY next_run_date ASC")
    fun observeRecurringTemplates(companyId: String): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_template WHERE company_id = :companyId AND is_deleted = 0 ORDER BY next_run_date ASC")
    suspend fun getRecurringTemplatesNow(companyId: String): List<RecurringTemplateEntity>

    // ========================================================================
    // 2. UPSERTS, DELETES & CROSS-TABLE HELPERS
    // ========================================================================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTxn(txn: TxnEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTxnLines(lines: List<TxnLineEntity>)

    @Query("DELETE FROM txn_line WHERE txn_id = :txnId")
    suspend fun deleteTxnLinesForTxn(txnId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTxnCharges(charges: List<TxnChargeEntity>)

    @Query("DELETE FROM txn_charge WHERE txn_id = :txnId")
    suspend fun deleteTxnChargesForTxn(txnId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTxnTaxLines(taxLines: List<TxnTaxLineEntity>)

    @Query("DELETE FROM txn_tax_line WHERE txn_id = :txnId")
    suspend fun deleteTxnTaxLinesForTxn(txnId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTxnLink(link: TxnLinkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPaymentAllocations(allocations: List<PaymentAllocationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheque(cheque: ChequeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurringTemplate(template: RecurringTemplateEntity)

    @Query("DELETE FROM recurring_template")
    suspend fun clearRecurringTemplates()

    @Query("DELETE FROM cheque")
    suspend fun clearCheques()

    @Query("DELETE FROM payment_allocation")
    suspend fun clearPaymentAllocations()

    @Query("DELETE FROM payment")
    suspend fun clearPayments()

    @Query("DELETE FROM txn_link")
    suspend fun clearTxnLinks()

    @Query("DELETE FROM txn_tax_line")
    suspend fun clearTxnTaxLines()

    @Query("DELETE FROM txn_charge")
    suspend fun clearTxnCharges()

    @Query("DELETE FROM txn_line")
    suspend fun clearTxnLines()

    @Query("DELETE FROM txn")
    suspend fun clearTransactions()

    // Cross-table helpers for atomic transactions
    @Query("SELECT * FROM number_series WHERE company_id = :companyId AND doc_type = :seriesDocType AND is_deleted = 0 ORDER BY updated_at DESC LIMIT 1")
    suspend fun getNumberSeriesForType(companyId: String, seriesDocType: String): NumberSeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNumberSeries(series: NumberSeriesEntity)

    @Query("SELECT * FROM item WHERE id = :itemId AND is_deleted = 0 LIMIT 1")
    suspend fun getItemById(itemId: String): ItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: ItemEntity)

    @Query("SELECT * FROM item_batch WHERE id = :batchId AND is_deleted = 0 LIMIT 1")
    suspend fun getBatchById(batchId: String): ItemBatchEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatch(batch: ItemBatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockLedger(entry: StockLedgerEntity)

    @Query("UPDATE stock_ledger SET is_deleted = 1, updated_at = :updatedAt WHERE company_id = :companyId AND voucher_number = :voucherNumber")
    suspend fun markStockLedgerDeletedByVoucher(companyId: String, voucherNumber: String, updatedAt: Long)

    @Query("SELECT * FROM party WHERE id = :partyId AND is_deleted = 0 LIMIT 1")
    suspend fun getPartyById(partyId: String): PartyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParty(party: PartyEntity)

    @Query("SELECT * FROM party_ledger_entry WHERE party_id = :partyId AND is_deleted = 0 ORDER BY entry_date ASC, created_at ASC")
    suspend fun getPartyLedgerEntriesNow(partyId: String): List<PartyLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPartyLedgerEntry(entry: PartyLedgerEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPartyLedgerEntries(entries: List<PartyLedgerEntryEntity>)

    @Query("UPDATE party_ledger_entry SET is_deleted = 1, updated_at = :updatedAt WHERE id = :entryId")
    suspend fun markPartyLedgerEntryDeleted(entryId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    // Step 4A Queries & Upserts: Stock Cost Layers (FIFO), Batches, Serials & Production
    @Query("SELECT * FROM stock_cost_layer WHERE company_id = :companyId AND is_deleted = 0 ORDER BY layer_date ASC, created_at ASC")
    fun observeStockCostLayers(companyId: String): Flow<List<StockCostLayerEntity>>

    @Query("SELECT * FROM stock_cost_layer WHERE company_id = :companyId AND item_id = :itemId AND is_deleted = 0 ORDER BY layer_date ASC, created_at ASC")
    suspend fun getCostLayersForItemNow(companyId: String, itemId: String): List<StockCostLayerEntity>

    @Query("SELECT * FROM stock_cost_layer WHERE company_id = :companyId AND item_id = :itemId AND remaining_qty > 0 AND is_deleted = 0 ORDER BY layer_date ASC, created_at ASC")
    suspend fun getActiveCostLayersForItemNow(companyId: String, itemId: String): List<StockCostLayerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockCostLayer(layer: StockCostLayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockCostLayers(layers: List<StockCostLayerEntity>)

    @Query("UPDATE stock_cost_layer SET is_deleted = 1, remaining_qty = 0, updated_at = :updatedAt WHERE source_txn_id = :sourceTxnId")
    suspend fun markCostLayersDeletedBySourceTxn(sourceTxnId: String, updatedAt: Long)

    @Query("DELETE FROM stock_cost_layer")
    suspend fun clearStockCostLayers()

    @Query("SELECT * FROM item_batch WHERE company_id = :companyId AND item_id = :itemId AND batch_number = :batchNumber AND is_deleted = 0 LIMIT 1")
    suspend fun findBatchByItemAndNumberNow(companyId: String, itemId: String, batchNumber: String): ItemBatchEntity?

    @Query("UPDATE item_batch SET is_deleted = 1, updated_at = :updatedAt WHERE id = :batchId")
    suspend fun markBatchDeleted(batchId: String, updatedAt: Long)

    @Query("SELECT * FROM item_serial WHERE company_id = :companyId AND item_id = :itemId AND is_deleted = 0")
    suspend fun getSerialsForItemNow(companyId: String, itemId: String): List<ItemSerialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSerial(serial: ItemSerialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSerials(serials: List<ItemSerialEntity>)

    @Query("UPDATE item_serial SET is_deleted = 1, updated_at = :updatedAt WHERE id LIKE :idPrefix")
    suspend fun markSerialsDeletedByPrefix(idPrefix: String, updatedAt: Long)

    @Query("UPDATE payment SET is_deleted = 1, updated_at = :updatedAt WHERE id = :paymentId")
    suspend fun markPaymentDeleted(paymentId: String, updatedAt: Long)

    @Query("UPDATE payment_allocation SET is_deleted = 1, updated_at = :updatedAt WHERE payment_id = :paymentId")
    suspend fun markPaymentAllocationsDeleted(paymentId: String, updatedAt: Long)

    @Query("SELECT * FROM production_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY production_date DESC, created_at DESC")
    fun observeProductionEntries(companyId: String): Flow<List<ProductionEntryEntity>>

    @Query("SELECT * FROM production_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY production_date DESC, created_at DESC")
    suspend fun getProductionEntriesNow(companyId: String): List<ProductionEntryEntity>

    @Query("SELECT * FROM production_material WHERE company_id = :companyId AND is_deleted = 0 ORDER BY created_at ASC")
    fun observeProductionMaterials(companyId: String): Flow<List<ProductionMaterialEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductionEntry(entry: ProductionEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProductionMaterials(materials: List<ProductionMaterialEntity>)

    @Query("DELETE FROM production_material")
    suspend fun clearProductionMaterials()

    @Query("DELETE FROM production_entry")
    suspend fun clearProductionEntries()

    // Step 5A Cross-table Cash & Bank helpers (executed inside the same Room @Transaction)
    @Query("SELECT * FROM bank_account WHERE company_id = :companyId AND is_active = 1 AND is_deleted = 0 ORDER BY is_default DESC, created_at ASC LIMIT 1")
    suspend fun getDefaultActiveBankAccountNow(companyId: String): BankAccountEntity?

    @Query("SELECT * FROM bank_account WHERE id = :accountId AND is_deleted = 0 LIMIT 1")
    suspend fun getBankAccountByIdInternal(accountId: String): BankAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankAccountInternal(account: BankAccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashEntryInternal(entry: CashEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntryInternal(entry: BankEntryEntity)

    @Query("UPDATE cash_entry SET is_deleted = 1, updated_at = :updatedAt WHERE source_id = :sourceId")
    suspend fun markCashEntriesDeletedBySourceId(sourceId: String, updatedAt: Long)

    @Query("UPDATE bank_entry SET is_deleted = 1, updated_at = :updatedAt WHERE source_id = :sourceId")
    suspend fun markBankEntriesDeletedBySourceId(sourceId: String, updatedAt: Long)

    @Query("UPDATE bank_reconciliation SET is_deleted = 1, updated_at = :updatedAt WHERE bank_entry_id IN (SELECT id FROM bank_entry WHERE source_id = :sourceId)")
    suspend fun markBankReconciliationDeletedBySourceId(sourceId: String, updatedAt: Long)

    // ========================================================================
    // 3. GAP-FREE NUMBER ALLOCATION WITH FINANCIAL-YEAR RESET
    // ========================================================================

    @Transaction
    suspend fun allocateGapFreeDocNumberInTransaction(
        companyId: String,
        docType: String,
        fyCode: String = "FY 2026-27",
        fallbackPrefix: String = "INV/26-27/",
        now: Long = System.currentTimeMillis()
    ): String {
        val seriesKey = SalesDocTypes.seriesDocTypeKey(docType)
        val existing = getNumberSeriesForType(companyId, seriesKey)

        if (existing == null) {
            val defaultPrefix = fallbackPrefix.ifBlank { SalesDocTypes.defaultPrefix(docType) }
            val newSeries = NumberSeriesEntity(
                id = "${companyId}_$seriesKey",
                companyId = companyId,
                docType = seriesKey,
                prefix = defaultPrefix,
                fyCode = fyCode,
                nextNumber = 2L,
                paddingDigits = 4,
                createdAt = now,
                updatedAt = now
            )
            upsertNumberSeries(newSeries)
            return "$defaultPrefix${1L.toString().padStart(4, '0')}"
        }

        // Reset sequence to 1 if financial year has changed
        if (existing.fyCode != fyCode && fyCode.isNotBlank()) {
            val resetSeries = existing.copy(
                fyCode = fyCode,
                nextNumber = 2L,
                updatedAt = now
            )
            upsertNumberSeries(resetSeries)
            return "${resetSeries.prefix}${1L.toString().padStart(resetSeries.paddingDigits.coerceAtLeast(3), '0')}"
        }

        val currentNo = existing.nextNumber.coerceAtLeast(1L)
        val formatted = "${existing.prefix}${currentNo.toString().padStart(existing.paddingDigits.coerceAtLeast(3), '0')}"
        upsertNumberSeries(existing.copy(nextNumber = currentNo + 1L, updatedAt = now))
        return formatted
    }

    // ========================================================================
    // 4. ATOMIC MULTI-TABLE TRANSACTION: SAVE OR EDIT SALES / BILLING DOCUMENT
    // ========================================================================

    @Transaction
    suspend fun saveOrUpdateSalesDocumentInTransaction(
        header: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        userId: String = "owner",
        userName: String = "Owner",
        sourceTxnIdForConversion: String? = null,
        conversionRelationship: String? = null,
        immediatePaymentReceivedPaise: Long = 0L,
        immediatePaymentModesJson: String = "CASH",
        immediatePaymentNumber: String? = null,
        costingMethod: String = StockCostingMethod.WEIGHTED_AVERAGE.name,
        immediateBankAccountId: String = ""
    ): TxnEntity {
        val now = System.currentTimeMillis()
        val existingTxn = getTxnByIdNow(header.id)
        val isEditing = existingTxn != null
        val isPurchaseBill = header.docType == SalesDocTypes.PURCHASE_BILL
        val isPurchaseOrder = header.docType == SalesDocTypes.PURCHASE_ORDER
        val isDebitNote = header.docType == SalesDocTypes.DEBIT_NOTE
        val isCreditNote = header.docType == SalesDocTypes.CREDIT_NOTE
        val resolvedCostingMethod = runCatching { StockCostingMethod.valueOf(costingMethod) }
            .getOrDefault(StockCostingMethod.WEIGHTED_AVERAGE)

        // 1. If editing an existing active document, reverse its previous stock, layers, batches, serials and party ledger effects first
        if (existingTxn != null && existingTxn.status != "Cancelled") {
            reverseDocumentEffectsInternal(existingTxn, now)
        }

        // 2. Allocate gap-free document number if blank
        val resolvedDocNumber = when {
            isEditing && existingTxn != null -> existingTxn.docNumber
            header.docNumber.isNotBlank() -> header.docNumber
            else -> allocateGapFreeDocNumberInTransaction(
                companyId = header.companyId,
                docType = header.docType,
                fallbackPrefix = SalesDocTypes.defaultPrefix(header.docType),
                now = now
            )
        }

        // 2b. Apportion landed costs (additional charges) across purchase lines if PURCHASE_BILL
        val landedCostMode = runCatching { LandedCostAllocationMode.valueOf(header.landedCostMode) }
            .getOrDefault(LandedCostAllocationMode.BY_VALUE)
        val totalAdditionalChargesPaise = charges.sumOf { it.amountPaise }.coerceAtLeast(0L)
        val hasPrepopulatedLandedCost = lines.any { it.landedCostPaise > 0L }
        val processedLines = if (isPurchaseBill && totalAdditionalChargesPaise > 0L && !hasPrepopulatedLandedCost && lines.isNotEmpty()) {
            val inputs = lines.mapIndexed { idx, line ->
                val baseVal = if (line.taxablePaise > 0L) line.taxablePaise else (line.qty.coerceAtLeast(0L) * line.unitPricePaise)
                LandedCostLineInput(
                    lineIndex = idx,
                    qty = line.qty,
                    freeQty = line.freeQty,
                    taxableValuePaise = baseVal
                )
            }
            val apportioned = StockValuationEngine.allocateLandedCostPaise(
                lines = inputs,
                totalChargesPaise = totalAdditionalChargesPaise,
                mode = landedCostMode
            )
            lines.mapIndexed { idx, line ->
                line.copy(landedCostPaise = apportioned.getOrElse(idx) { 0L })
            }
        } else {
            lines
        }

        val paidPaise = when {
            header.docType == SalesDocTypes.CASH_SALE -> header.grandTotalPaise
            immediatePaymentReceivedPaise > 0L -> immediatePaymentReceivedPaise.coerceAtMost(header.grandTotalPaise)
            existingTxn != null && !isEditing -> existingTxn.paidAmountPaise.coerceAtMost(header.grandTotalPaise)
            existingTxn != null -> header.paidAmountPaise.coerceIn(0L, header.grandTotalPaise)
            else -> header.paidAmountPaise.coerceIn(0L, header.grandTotalPaise)
        }
        val balancePaise = (header.grandTotalPaise - paidPaise).coerceAtLeast(0L)
        val resolvedStatus = when {
            header.status == "Cancelled" -> "Cancelled"
            header.status == "Converted" -> "Converted"
            isPurchaseOrder -> header.status.ifBlank { "Open" }
            isDebitNote -> when {
                header.status.equals("Refunded", ignoreCase = true) -> "Refunded"
                else -> "Adjusted"
            }
            isCreditNote -> when {
                header.status.equals("Refunded", ignoreCase = true) -> "Refunded"
                else -> "Adjusted"
            }
            paidPaise >= header.grandTotalPaise && header.grandTotalPaise > 0L -> "Paid"
            paidPaise > 0L -> "Partial"
            header.dueDate in 1 until now && SalesDocTypes.affectsPartyLedger(header.docType) -> "Overdue"
            else -> header.status.ifBlank { "Unpaid" }
        }

        var finalHeader = header.copy(
            docNumber = resolvedDocNumber,
            paidAmountPaise = paidPaise,
            balanceAmountPaise = balancePaise,
            status = resolvedStatus,
            updatedAt = now
        )

        // 3. Apply Stock Movements, Weighted-Average/FIFO Costing, Batches & Serials if document affects inventory
        val persistedLines = processedLines.toMutableList()
        var computedOutwardCogsPaise = 0L

        if (finalHeader.status != "Cancelled" && SalesDocTypes.affectsStock(finalHeader.docType)) {
            val isStockInward = SalesDocTypes.isInwardStock(finalHeader.docType)
            persistedLines.forEachIndexed { idx, line ->
                val item = getItemById(line.itemId)
                if (item != null && item.itemType == "PRODUCT") {
                    val unitMovementQty = line.qty.coerceAtLeast(0L) + line.freeQty.coerceAtLeast(0L)
                    if (unitMovementQty > 0L) {
                        val qtyDelta = if (isStockInward) unitMovementQty else -unitMovementQty
                        val oldStockQty = item.currentStockQty
                        val newStockQty = oldStockQty + qtyDelta
                        val warehouseId = finalHeader.warehouseId.ifBlank { item.warehouseId }
                        val warehouseName = finalHeader.warehouseName.ifBlank { item.warehouseName }

                        // Ensure an opening cost layer exists for pre-existing stock before first movement
                        ensureOpeningCostLayerInternal(
                            item = item,
                            referenceDate = finalHeader.txnDate,
                            now = now
                        )

                        var resolvedBatchId = line.batchId
                        var movementUnitCostPaise = line.unitPricePaise

                        if (isPurchaseBill) {
                            // Effective unit cost includes apportioned landed cost
                            val lineTaxableVal = if (line.taxablePaise > 0L) line.taxablePaise else (line.qty.coerceAtLeast(0L) * line.unitPricePaise)
                            val effectiveUnitCost = StockValuationEngine.effectiveUnitCostPaise(
                                taxableValuePaise = lineTaxableVal,
                                landedCostPaise = line.landedCostPaise,
                                totalUnits = unitMovementQty,
                                fallbackUnitPricePaise = line.unitPricePaise
                            )
                            movementUnitCostPaise = effectiveUnitCost

                            // Batch creation or update on Purchase Bill
                            if (line.batchNumber.isNotBlank()) {
                                val existingBatch = if (resolvedBatchId.isNotBlank()) {
                                    getBatchById(resolvedBatchId)
                                } else {
                                    findBatchByItemAndNumberNow(finalHeader.companyId, item.id, line.batchNumber.trim())
                                }
                                if (existingBatch != null) {
                                    resolvedBatchId = existingBatch.id
                                    upsertBatch(
                                        existingBatch.copy(
                                            availableQty = (existingBatch.availableQty + unitMovementQty).coerceAtLeast(0L),
                                            mfgDate = if (line.mfgDate > 0L) line.mfgDate else existingBatch.mfgDate,
                                            expiryDate = if (line.expiryDate > 0L) line.expiryDate else existingBatch.expiryDate,
                                            mrpPaise = if (line.mrpPaise > 0L) line.mrpPaise else existingBatch.mrpPaise,
                                            purchasePricePaise = effectiveUnitCost,
                                            updatedAt = now
                                        )
                                    )
                                } else {
                                    resolvedBatchId = "${finalHeader.id}_batch_${line.lineIndex}"
                                    upsertBatch(
                                        ItemBatchEntity(
                                            id = resolvedBatchId,
                                            companyId = finalHeader.companyId,
                                            itemId = item.id,
                                            itemName = item.name,
                                            warehouseId = warehouseId,
                                            warehouseName = warehouseName,
                                            batchNumber = line.batchNumber.trim(),
                                            mfgDate = line.mfgDate,
                                            expiryDate = line.expiryDate,
                                            openingQty = unitMovementQty,
                                            availableQty = unitMovementQty,
                                            purchasePricePaise = effectiveUnitCost,
                                            salePricePaise = item.salePricePaise,
                                            mrpPaise = if (line.mrpPaise > 0L) line.mrpPaise else item.mrpPaise,
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    )
                                }
                            } else if (resolvedBatchId.isNotBlank()) {
                                val batch = getBatchById(resolvedBatchId)
                                if (batch != null) {
                                    upsertBatch(
                                        batch.copy(
                                            availableQty = (batch.availableQty + unitMovementQty).coerceAtLeast(0L),
                                            purchasePricePaise = effectiveUnitCost,
                                            updatedAt = now
                                        )
                                    )
                                }
                            }

                            // Serial numbers created on Purchase Bill
                            val parsedSerials = parseSerialList(line.serialNumbersCsv)
                            if (parsedSerials.isNotEmpty()) {
                                val serialEntities = parsedSerials.mapIndexed { sIdx, serialCode ->
                                    ItemSerialEntity(
                                        id = "${finalHeader.id}_ser_${line.lineIndex}_$sIdx",
                                        companyId = finalHeader.companyId,
                                        itemId = item.id,
                                        batchId = resolvedBatchId,
                                        warehouseId = warehouseId,
                                        serialOrImei = serialCode,
                                        status = "IN_STOCK",
                                        warrantyMonths = 12,
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                }
                                upsertSerials(serialEntities)
                            }

                            // Create FIFO stock cost layer for this purchase line
                            upsertStockCostLayer(
                                StockCostLayerEntity(
                                    id = "${finalHeader.id}_layer_${line.lineIndex}",
                                    companyId = finalHeader.companyId,
                                    itemId = item.id,
                                    sourceTxnId = finalHeader.id,
                                    sourceDocNumber = finalHeader.docNumber,
                                    sourceType = "PURCHASE",
                                    layerDate = finalHeader.txnDate,
                                    originalQty = unitMovementQty,
                                    remainingQty = unitMovementQty,
                                    unitCostPaise = effectiveUnitCost,
                                    batchId = resolvedBatchId,
                                    warehouseId = warehouseId,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )

                            // Update item purchase price (Weighted Average vs FIFO) and stock qty
                            val updatedPurchasePricePaise = when (resolvedCostingMethod) {
                                StockCostingMethod.WEIGHTED_AVERAGE -> StockValuationEngine.computeWeightedAverageUnitCostPaise(
                                    existingQty = oldStockQty,
                                    existingUnitCostPaise = item.purchasePricePaise,
                                    addedQty = unitMovementQty,
                                    addedUnitCostPaise = effectiveUnitCost
                                )
                                StockCostingMethod.FIFO -> effectiveUnitCost
                            }
                            upsertItem(
                                item.copy(
                                    currentStockQty = newStockQty,
                                    purchasePricePaise = updatedPurchasePricePaise,
                                    mrpPaise = if (line.mrpPaise > 0L) line.mrpPaise else item.mrpPaise,
                                    updatedAt = now
                                )
                            )
                            persistedLines[idx] = line.copy(
                                batchId = resolvedBatchId,
                                purchaseCostPaise = effectiveUnitCost
                            )
                        } else if (isCreditNote) {
                            // Sale Return adds stock back + restores cost layer
                            val returnUnitCost = line.purchaseCostPaise.takeIf { it > 0L } ?: item.purchasePricePaise
                            movementUnitCostPaise = returnUnitCost
                            upsertItem(item.copy(currentStockQty = newStockQty, updatedAt = now))
                            if (resolvedBatchId.isNotBlank()) {
                                val batch = getBatchById(resolvedBatchId)
                                if (batch != null) {
                                    upsertBatch(batch.copy(availableQty = (batch.availableQty + unitMovementQty).coerceAtLeast(0L), updatedAt = now))
                                }
                            }
                            upsertStockCostLayer(
                                StockCostLayerEntity(
                                    id = "${finalHeader.id}_layer_${line.lineIndex}",
                                    companyId = finalHeader.companyId,
                                    itemId = item.id,
                                    sourceTxnId = finalHeader.id,
                                    sourceDocNumber = finalHeader.docNumber,
                                    sourceType = "RETURN",
                                    layerDate = finalHeader.txnDate,
                                    originalQty = unitMovementQty,
                                    remainingQty = unitMovementQty,
                                    unitCostPaise = returnUnitCost,
                                    batchId = resolvedBatchId,
                                    warehouseId = warehouseId,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                            updateSerialStatusesInternal(
                                companyId = finalHeader.companyId,
                                itemId = item.id,
                                serialCodes = parseSerialList(line.serialNumbersCsv),
                                targetStatus = "IN_STOCK",
                                now = now
                            )
                        } else {
                            // Outward movement: Sales (TAX_INVOICE, BILL_OF_SUPPLY, CASH_SALE), DELIVERY_CHALLAN, or Purchase Return (DEBIT_NOTE)
                            val activeLayers = getActiveCostLayersForItemNow(finalHeader.companyId, item.id)
                            val fifoResult = StockValuationEngine.consumeFifoLayers(
                                orderedLayers = activeLayers.map {
                                    FifoLayerSnapshot(
                                        layerId = it.id,
                                        remainingQty = it.remainingQty,
                                        unitCostPaise = it.unitCostPaise
                                    )
                                },
                                qtyToConsume = unitMovementQty,
                                fallbackUnitCostPaise = item.purchasePricePaise
                            )
                            if (fifoResult.consumptions.isNotEmpty()) {
                                val layerById = activeLayers.associateBy { it.id }
                                val updatedLayers = fifoResult.consumptions.mapNotNull { c ->
                                    layerById[c.layerId]?.copy(
                                        remainingQty = c.remainingQtyAfter,
                                        updatedAt = now
                                    )
                                }
                                if (updatedLayers.isNotEmpty()) {
                                    upsertStockCostLayers(updatedLayers)
                                }
                            }

                            val lineCogsPaise = when (resolvedCostingMethod) {
                                StockCostingMethod.FIFO -> fifoResult.totalCostPaise
                                StockCostingMethod.WEIGHTED_AVERAGE -> unitMovementQty * item.purchasePricePaise.coerceAtLeast(0L)
                            }
                            val lineUnitCostPaise = when (resolvedCostingMethod) {
                                StockCostingMethod.FIFO -> fifoResult.averageUnitCostPaise
                                StockCostingMethod.WEIGHTED_AVERAGE -> item.purchasePricePaise.coerceAtLeast(0L)
                            }
                            computedOutwardCogsPaise += lineCogsPaise
                            movementUnitCostPaise = if (isDebitNote) line.unitPricePaise else lineUnitCostPaise

                            upsertItem(item.copy(currentStockQty = newStockQty, updatedAt = now))

                            if (resolvedBatchId.isNotBlank()) {
                                val batch = getBatchById(resolvedBatchId)
                                if (batch != null) {
                                    upsertBatch(
                                        batch.copy(
                                            availableQty = (batch.availableQty - unitMovementQty).coerceAtLeast(0L),
                                            updatedAt = now
                                        )
                                    )
                                }
                            }

                            val targetSerialStatus = if (isDebitNote) "RETURNED" else "SOLD"
                            updateSerialStatusesInternal(
                                companyId = finalHeader.companyId,
                                itemId = item.id,
                                serialCodes = parseSerialList(line.serialNumbersCsv),
                                targetStatus = targetSerialStatus,
                                now = now
                            )

                            persistedLines[idx] = line.copy(purchaseCostPaise = lineUnitCostPaise)
                        }

                        upsertStockLedger(
                            StockLedgerEntity(
                                id = "${finalHeader.id}_stk_${line.lineIndex}",
                                companyId = finalHeader.companyId,
                                itemId = item.id,
                                itemName = item.name,
                                warehouseId = warehouseId,
                                warehouseName = warehouseName,
                                batchId = resolvedBatchId,
                                movementType = when (finalHeader.docType) {
                                    SalesDocTypes.PURCHASE_BILL -> "PURCHASE_IN"
                                    SalesDocTypes.DEBIT_NOTE -> "PURCHASE_RETURN_OUT"
                                    SalesDocTypes.CREDIT_NOTE -> "SALE_RETURN_IN"
                                    else -> "SALE_OUT"
                                },
                                voucherNumber = finalHeader.docNumber,
                                qtyDelta = qtyDelta,
                                closingQty = newStockQty,
                                unitRatePaise = movementUnitCostPaise,
                                movementDate = finalHeader.txnDate,
                                remarks = "${SalesDocTypes.displayLabel(finalHeader.docType)} (${finalHeader.partyName})",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                }
            }

            // Update Sale header COGS and gross profit when outward sale computed real COGS
            if (finalHeader.docType in setOf(SalesDocTypes.TAX_INVOICE, SalesDocTypes.BILL_OF_SUPPLY, SalesDocTypes.CASH_SALE)) {
                val effectiveCost = if (computedOutwardCogsPaise > 0L) computedOutwardCogsPaise else finalHeader.totalCostPaise
                finalHeader = finalHeader.copy(
                    totalCostPaise = effectiveCost,
                    grossProfitPaise = finalHeader.taxableSubtotalPaise - effectiveCost
                )
            }
        }

        // 4. Upsert header, lines, charges, tax lines
        upsertTxn(finalHeader)
        deleteTxnLinesForTxn(finalHeader.id)
        if (persistedLines.isNotEmpty()) {
            upsertTxnLines(persistedLines.map { it.copy(txnId = finalHeader.id, updatedAt = now) })
        }
        deleteTxnChargesForTxn(finalHeader.id)
        if (charges.isNotEmpty()) {
            upsertTxnCharges(charges.map { it.copy(txnId = finalHeader.id, updatedAt = now) })
        }
        deleteTxnTaxLinesForTxn(finalHeader.id)
        if (taxLines.isNotEmpty()) {
            upsertTxnTaxLines(taxLines.map { it.copy(txnId = finalHeader.id, updatedAt = now) })
        }

        // 5. Optional conversion link (`txn_link`)
        if (!sourceTxnIdForConversion.isNullOrBlank()) {
            val sourceTxn = getTxnByIdNow(sourceTxnIdForConversion)
            if (sourceTxn != null) {
                insertTxnLink(
                    TxnLinkEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = finalHeader.companyId,
                        sourceTxnId = sourceTxn.id,
                        sourceDocType = sourceTxn.docType,
                        sourceDocNumber = sourceTxn.docNumber,
                        targetTxnId = finalHeader.id,
                        targetDocType = finalHeader.docType,
                        targetDocNumber = finalHeader.docNumber,
                        relationship = conversionRelationship ?: "${sourceTxn.docType}_TO_${finalHeader.docType}",
                        createdAt = now
                    )
                )
                if (sourceTxn.docType == SalesDocTypes.PURCHASE_ORDER) {
                    upsertTxn(sourceTxn.copy(status = "Received", updatedAt = now))
                } else if (sourceTxn.docType in setOf(SalesDocTypes.ESTIMATE, SalesDocTypes.PROFORMA, SalesDocTypes.SALE_ORDER, SalesDocTypes.DELIVERY_CHALLAN)) {
                    upsertTxn(sourceTxn.copy(status = "Converted", updatedAt = now))
                }
            }
        }

        // 6. Apply Party Ledger Movement if document affects party khata
        if (finalHeader.status != "Cancelled" && finalHeader.partyId.isNotBlank() && SalesDocTypes.affectsPartyLedger(finalHeader.docType)) {
            val isCreditToParty = SalesDocTypes.isCreditToPartyLedger(finalHeader.docType)
            val debitPaise = if (isCreditToParty) 0L else finalHeader.grandTotalPaise
            val creditPaise = if (isCreditToParty) finalHeader.grandTotalPaise else 0L

            upsertPartyLedgerEntry(
                PartyLedgerEntryEntity(
                    id = "${finalHeader.id}_ple",
                    companyId = finalHeader.companyId,
                    partyId = finalHeader.partyId,
                    entryDate = finalHeader.txnDate,
                    voucherType = when (finalHeader.docType) {
                        SalesDocTypes.CREDIT_NOTE -> "CREDIT_NOTE"
                        SalesDocTypes.DEBIT_NOTE -> "DEBIT_NOTE"
                        SalesDocTypes.PURCHASE_BILL -> "PURCHASE_BILL"
                        else -> "SALE_INVOICE"
                    },
                    voucherNumber = finalHeader.docNumber,
                    debitPaise = debitPaise,
                    creditPaise = creditPaise,
                    runningBalancePaise = 0L,
                    dueDate = finalHeader.dueDate,
                    isSettled = balancePaise == 0L,
                    notes = "${SalesDocTypes.displayLabel(finalHeader.docType)} • ${finalHeader.classification}",
                    createdAt = now,
                    updatedAt = now
                )
            )

            // Immediate payment received (Sales -> PAYMENT_IN) or paid (Purchase -> PAYMENT_OUT)
            if (immediatePaymentReceivedPaise > 0L) {
                val payId = "${finalHeader.id}_imm_pay"
                val payType = if (isPurchaseBill) SalesDocTypes.PAYMENT_OUT else SalesDocTypes.PAYMENT_IN
                val payNo = immediatePaymentNumber ?: allocateGapFreeDocNumberInTransaction(
                    companyId = finalHeader.companyId,
                    docType = payType,
                    fallbackPrefix = SalesDocTypes.defaultPrefix(payType),
                    now = now
                )
                val allocatedAmt = immediatePaymentReceivedPaise.coerceAtMost(finalHeader.grandTotalPaise)
                val primaryModeResolved = immediatePaymentModesJson.substringBefore(":").ifBlank { "CASH" }.uppercase()
                val resolvedBank = if (!CashBankConstants.isCashMode(primaryModeResolved) || immediatePaymentModesJson.contains("|")) {
                    resolveOrEnsureBankAccountInternal(finalHeader.companyId, immediateBankAccountId, now)
                } else null

                val immPay = PaymentEntity(
                    id = payId,
                    companyId = finalHeader.companyId,
                    paymentNumber = payNo,
                    paymentType = payType,
                    paymentDate = finalHeader.txnDate,
                    partyId = finalHeader.partyId,
                    partyName = finalHeader.partyName,
                    totalAmountPaise = allocatedAmt,
                    discountPaise = 0L,
                    unallocatedAdvancePaise = 0L,
                    primaryMode = primaryModeResolved,
                    modesSplitJson = immediatePaymentModesJson,
                    referenceNo = "",
                    bankAccountId = resolvedBank?.id.orEmpty(),
                    bankAccountName = resolvedBank?.accountName.orEmpty(),
                    status = "Paid",
                    notes = if (isPurchaseBill) "Paid against ${finalHeader.docNumber}" else "Received against ${finalHeader.docNumber}",
                    createdAt = now,
                    updatedAt = now
                )
                upsertPayment(immPay)
                insertPaymentAllocations(
                    listOf(
                        PaymentAllocationEntity(
                            id = "${payId}_alloc_1",
                            companyId = finalHeader.companyId,
                            paymentId = payId,
                            txnId = finalHeader.id,
                            txnDocNumber = finalHeader.docNumber,
                            allocatedAmountPaise = allocatedAmt,
                            discountAllowedPaise = 0L,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                )
                upsertPartyLedgerEntry(
                    PartyLedgerEntryEntity(
                        id = "${payId}_ple",
                        companyId = finalHeader.companyId,
                        partyId = finalHeader.partyId,
                        entryDate = finalHeader.txnDate,
                        voucherType = payType,
                        voucherNumber = payNo,
                        debitPaise = if (isPurchaseBill) allocatedAmt else 0L,
                        creditPaise = if (isPurchaseBill) 0L else allocatedAmt,
                        runningBalancePaise = 0L,
                        dueDate = 0L,
                        isSettled = true,
                        notes = if (isPurchaseBill) "Immediate payment against ${finalHeader.docNumber}" else "Immediate receipt against ${finalHeader.docNumber}",
                        createdAt = now + 1L,
                        updatedAt = now + 1L
                    )
                )
                postCashAndBankEntriesForPaymentInternal(
                    payment = immPay,
                    entryTypeOverride = if (isPurchaseBill) CashBankConstants.TYPE_PURCHASE else CashBankConstants.TYPE_SALE,
                    sourceTypeOverride = CashBankConstants.SOURCE_TXN,
                    sourceIdOverride = payId,
                    sourceNumberOverride = finalHeader.docNumber,
                    now = now
                )
            } else if (finalHeader.docType == SalesDocTypes.CASH_SALE) {
                upsertPartyLedgerEntry(
                    PartyLedgerEntryEntity(
                        id = "${finalHeader.id}_cash_ple",
                        companyId = finalHeader.companyId,
                        partyId = finalHeader.partyId,
                        entryDate = finalHeader.txnDate,
                        voucherType = "PAYMENT_IN",
                        voucherNumber = "${finalHeader.docNumber}-CASH",
                        debitPaise = 0L,
                        creditPaise = finalHeader.grandTotalPaise,
                        runningBalancePaise = 0L,
                        dueDate = 0L,
                        isSettled = true,
                        notes = "Retail / Cash Sale immediate settlement",
                        createdAt = now + 1L,
                        updatedAt = now + 1L
                    )
                )
                if (finalHeader.grandTotalPaise > 0L) {
                    upsertCashEntryInternal(
                        CashEntryEntity(
                            id = "${finalHeader.id}_cash_sale_entry",
                            companyId = finalHeader.companyId,
                            entryNumber = finalHeader.docNumber,
                            entryDate = finalHeader.txnDate,
                            direction = CashBankConstants.DIR_IN,
                            entryType = CashBankConstants.TYPE_SALE,
                            amountPaise = finalHeader.grandTotalPaise,
                            category = "Sales Cash",
                            partyId = finalHeader.partyId,
                            partyName = finalHeader.partyName,
                            sourceType = CashBankConstants.SOURCE_TXN,
                            sourceId = finalHeader.id,
                            sourceNumber = finalHeader.docNumber,
                            referenceNo = finalHeader.docNumber,
                            note = "Cash Sale • ${finalHeader.partyName.ifBlank { "Walk-in Customer" }}",
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
            }

            recalculatePartyRunningBalanceInternal(finalHeader.partyId, now)
        } else if (finalHeader.status != "Cancelled" && finalHeader.docType == SalesDocTypes.CASH_SALE && finalHeader.grandTotalPaise > 0L) {
            // Walk-in Cash Sale without a saved party still posts to Cash Book
            upsertCashEntryInternal(
                CashEntryEntity(
                    id = "${finalHeader.id}_cash_sale_entry",
                    companyId = finalHeader.companyId,
                    entryNumber = finalHeader.docNumber,
                    entryDate = finalHeader.txnDate,
                    direction = CashBankConstants.DIR_IN,
                    entryType = CashBankConstants.TYPE_SALE,
                    amountPaise = finalHeader.grandTotalPaise,
                    category = "Sales Cash",
                    partyId = finalHeader.partyId,
                    partyName = finalHeader.partyName.ifBlank { "Walk-in Customer" },
                    sourceType = CashBankConstants.SOURCE_TXN,
                    sourceId = finalHeader.id,
                    sourceNumber = finalHeader.docNumber,
                    referenceNo = finalHeader.docNumber,
                    note = "Cash Sale • ${finalHeader.partyName.ifBlank { "Walk-in Customer" }}",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        // 7. Audit Log
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalHeader.companyId,
                userId = userId,
                userName = userName,
                action = if (isEditing) "EDIT_${finalHeader.docType}" else "CREATE_${finalHeader.docType}",
                entityType = "txn",
                entityId = finalHeader.id,
                summary = "${if (isEditing) "Edited" else "Created"} ${finalHeader.docNumber} (${finalHeader.partyName}) for ${Money(finalHeader.grandTotalPaise).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )

        return finalHeader
    }

    // ========================================================================
    // 5. ATOMIC MULTI-TABLE TRANSACTION: CANCEL DOCUMENT (KEEP NUMBER + REASON)
    // ========================================================================

    @Transaction
    suspend fun cancelDocumentInTransaction(
        companyId: String,
        txnId: String,
        cancelReason: String,
        userId: String = "owner",
        userName: String = "Owner"
    ): TxnEntity? {
        val existing = getTxnByIdNow(txnId) ?: return null
        if (existing.status == "Cancelled") return existing
        val now = System.currentTimeMillis()

        reverseDocumentEffectsInternal(existing, now)

        val cancelled = existing.copy(
            status = "Cancelled",
            cancelReason = cancelReason.ifBlank { "Cancelled by user" },
            balanceAmountPaise = 0L,
            updatedAt = now
        )
        upsertTxn(cancelled)

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "CANCEL_${existing.docType}",
                entityType = "txn",
                entityId = existing.id,
                summary = "Cancelled ${existing.docNumber} (${existing.partyName}). Reason: ${cancelled.cancelReason}",
                createdAt = now,
                updatedAt = now
            )
        )

        return cancelled
    }

    // ========================================================================
    // 6. ATOMIC MULTI-TABLE TRANSACTION: RECORD PAYMENT-IN WITH BILL-TO-BILL
    //    SETTLEMENT, MULTI-MODE SPLIT, DISCOUNT, ADVANCE & CHEQUE REGISTER
    // ========================================================================

    @Transaction
    suspend fun recordPaymentWithAllocationsInTransaction(
        payment: PaymentEntity,
        allocations: List<PaymentAllocationEntity>,
        cheque: ChequeEntity? = null,
        userId: String = "owner",
        userName: String = "Owner"
    ): PaymentEntity {
        val now = System.currentTimeMillis()
        val existingPayment = getPaymentByIdNow(payment.id)
        val isEditing = existingPayment != null

        // If editing an existing payment, atomically reverse its previous allocations, party ledger, and cash/bank entries first
        if (existingPayment != null) {
            reversePaymentEffectsInternal(existingPayment, now)
        }

        val allocatedPayNo = when {
            isEditing && existingPayment != null && payment.paymentNumber.isBlank() -> existingPayment.paymentNumber
            payment.paymentNumber.isBlank() -> allocateGapFreeDocNumberInTransaction(
                companyId = payment.companyId,
                docType = payment.paymentType,
                fallbackPrefix = SalesDocTypes.defaultPrefix(payment.paymentType),
                now = now
            )
            else -> payment.paymentNumber
        }

        val totalAllocated = allocations.sumOf { it.allocatedAmountPaise }
        val unallocatedAdvance = (payment.totalAmountPaise - totalAllocated).coerceAtLeast(0L)

        // Resolve bank account for any non-cash mode (defaulting to the company's default active bank account)
        val parsedModes = CashBankConstants.parseModesSplit(
            modesSplitJson = payment.modesSplitJson,
            primaryMode = payment.primaryMode,
            fallbackTotalPaise = payment.totalAmountPaise
        )
        val hasNonCashMode = parsedModes.any { !CashBankConstants.isCashMode(it.first) } || cheque != null
        val resolvedBank = if (hasNonCashMode) {
            resolveOrEnsureBankAccountInternal(
                companyId = payment.companyId,
                requestedBankAccountId = payment.bankAccountId.ifBlank { cheque?.bankAccountId.orEmpty() },
                now = now
            )
        } else null

        val finalPayment = payment.copy(
            paymentNumber = allocatedPayNo,
            unallocatedAdvancePaise = unallocatedAdvance,
            chequeId = cheque?.id ?: payment.chequeId,
            bankAccountId = resolvedBank?.id ?: payment.bankAccountId,
            bankAccountName = resolvedBank?.accountName ?: payment.bankAccountName,
            updatedAt = now
        )
        upsertPayment(finalPayment)

        if (allocations.isNotEmpty()) {
            val updatedAllocations = allocations.map {
                it.copy(
                    paymentId = finalPayment.id,
                    createdAt = now,
                    updatedAt = now
                )
            }
            insertPaymentAllocations(updatedAllocations)

            updatedAllocations.forEach { alloc ->
                val targetTxn = getTxnByIdNow(alloc.txnId)
                if (targetTxn != null && targetTxn.status != "Cancelled") {
                    val newPaid = (targetTxn.paidAmountPaise + alloc.allocatedAmountPaise + alloc.discountAllowedPaise)
                        .coerceAtMost(targetTxn.grandTotalPaise)
                    val newBalance = (targetTxn.grandTotalPaise - newPaid).coerceAtLeast(0L)
                    val newStatus = if (newBalance == 0L) "Paid" else "Partial"
                    upsertTxn(
                        targetTxn.copy(
                            paidAmountPaise = newPaid,
                            balanceAmountPaise = newBalance,
                            status = newStatus,
                            updatedAt = now
                        )
                    )
                }
            }
        }

        if (cheque != null) {
            upsertCheque(
                cheque.copy(
                    paymentId = finalPayment.id,
                    partyId = finalPayment.partyId,
                    partyName = finalPayment.partyName,
                    bankAccountId = resolvedBank?.id ?: cheque.bankAccountId,
                    updatedAt = now
                )
            )
        }

        if (finalPayment.partyId.isNotBlank()) {
            val isPaymentIn = finalPayment.paymentType == "PAYMENT_IN"
            val effectiveCredit = if (isPaymentIn) (finalPayment.totalAmountPaise + finalPayment.discountPaise) else 0L
            val effectiveDebit = if (!isPaymentIn) (finalPayment.totalAmountPaise + finalPayment.discountPaise) else 0L

            upsertPartyLedgerEntry(
                PartyLedgerEntryEntity(
                    id = "${finalPayment.id}_ple",
                    companyId = finalPayment.companyId,
                    partyId = finalPayment.partyId,
                    entryDate = finalPayment.paymentDate,
                    voucherType = finalPayment.paymentType,
                    voucherNumber = finalPayment.paymentNumber,
                    debitPaise = effectiveDebit,
                    creditPaise = effectiveCredit,
                    runningBalancePaise = 0L,
                    dueDate = 0L,
                    isSettled = true,
                    notes = "${finalPayment.primaryMode} ${if (isPaymentIn) "receipt" else "payment"} • ${finalPayment.notes}",
                    createdAt = now,
                    updatedAt = now
                )
            )
            recalculatePartyRunningBalanceInternal(finalPayment.partyId, now)
        }

        // Automatically post Cash / Bank book entries (Cheques post to bank only when marked CLEARED)
        postCashAndBankEntriesForPaymentInternal(
            payment = finalPayment,
            entryTypeOverride = finalPayment.paymentType,
            sourceTypeOverride = CashBankConstants.SOURCE_PAYMENT,
            sourceIdOverride = finalPayment.id,
            sourceNumberOverride = finalPayment.paymentNumber,
            now = now
        )

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalPayment.companyId,
                userId = userId,
                userName = userName,
                action = if (isEditing) "EDIT_${finalPayment.paymentType}" else "RECORD_${finalPayment.paymentType}",
                entityType = "payment",
                entityId = finalPayment.id,
                summary = "${if (isEditing) "Updated" else "Recorded"} ${finalPayment.paymentNumber} (${finalPayment.partyName}) for ${Money(finalPayment.totalAmountPaise).formatIndian()} via ${finalPayment.primaryMode}",
                createdAt = now,
                updatedAt = now
            )
        )

        return finalPayment
    }

    /**
     * Atomically deletes a payment and reverses its invoice allocations, party ledger effect,
     * and linked cash_entry / bank_entry rows in ONE Room transaction.
     */
    @Transaction
    suspend fun deletePaymentInTransaction(
        companyId: String,
        paymentId: String,
        reason: String = "",
        userId: String = "owner",
        userName: String = "Owner"
    ): Boolean {
        val existing = getPaymentByIdNow(paymentId) ?: return false
        val now = System.currentTimeMillis()
        reversePaymentEffectsInternal(existing, now)
        markPaymentDeleted(paymentId, now)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "DELETE_${existing.paymentType}",
                entityType = "payment",
                entityId = paymentId,
                summary = "Deleted ${existing.paymentNumber} (${existing.partyName}) for ${Money(existing.totalAmountPaise).formatIndian()}" +
                    if (reason.isNotBlank()) " • $reason" else "",
                createdAt = now,
                updatedAt = now
            )
        )
        return true
    }

    // ========================================================================
    // 7. ATOMIC MULTI-TABLE TRANSACTION: CHEQUE CLEARANCE & BOUNCED-CHEQUE
    //    REVERSAL (RESTORES INVOICE BALANCE + DEBITS PARTY LEDGER + BOUNCE FEE)
    // ========================================================================

    @Transaction
    suspend fun updateChequeStatusInTransaction(
        companyId: String,
        chequeId: String,
        newStatus: String,
        bounceChargesPaise: Long = 0L,
        bounceReason: String = "",
        userId: String = "owner",
        userName: String = "Owner"
    ): ChequeEntity? {
        val cheque = getChequeByIdNow(chequeId) ?: return null
        val now = System.currentTimeMillis()

        val resolvedBankForCheque = if (newStatus == "CLEARED") {
            resolveOrEnsureBankAccountInternal(companyId, cheque.bankAccountId, now)
        } else null

        val updatedCheque = cheque.copy(
            status = newStatus,
            bankAccountId = resolvedBankForCheque?.id ?: cheque.bankAccountId,
            depositedDate = if (newStatus == "DEPOSITED") now else cheque.depositedDate,
            clearedOrBouncedDate = if (newStatus == "CLEARED" || newStatus == "BOUNCED") now else cheque.clearedOrBouncedDate,
            bounceReason = if (newStatus == "BOUNCED") bounceReason.ifBlank { "Dishonoured / Insufficient Funds" } else cheque.bounceReason,
            bounceChargesPaise = if (newStatus == "BOUNCED") bounceChargesPaise.coerceAtLeast(0L) else cheque.bounceChargesPaise,
            updatedAt = now
        )
        upsertCheque(updatedCheque)

        if (newStatus == "CLEARED" && cheque.status != "CLEARED" && resolvedBankForCheque != null) {
            // Post cleared cheque into the target bank account
            val isReceivable = cheque.chequeType == "RECEIVABLE" || cheque.chequeType == "RECEIVED"
            upsertBankEntryInternal(
                BankEntryEntity(
                    id = "${cheque.id}_chq_bank",
                    companyId = companyId,
                    bankAccountId = resolvedBankForCheque.id,
                    bankAccountName = resolvedBankForCheque.accountName,
                    entryNumber = "CHQ-${cheque.chequeNumber}",
                    entryDate = now,
                    direction = if (isReceivable) CashBankConstants.DIR_DEPOSIT else CashBankConstants.DIR_WITHDRAWAL,
                    entryType = CashBankConstants.TYPE_CHEQUE_CLEAR,
                    paymentMode = "CHEQUE",
                    amountPaise = cheque.amountPaise,
                    category = "Cheque Clearance",
                    partyId = cheque.partyId,
                    partyName = cheque.partyName,
                    sourceType = CashBankConstants.SOURCE_CHEQUE,
                    sourceId = cheque.id,
                    sourceNumber = cheque.chequeNumber,
                    referenceNo = cheque.chequeNumber,
                    note = "Cheque #${cheque.chequeNumber} (${cheque.bankName}) cleared • ${cheque.partyName}",
                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (cheque.paymentId.isNotBlank()) {
                val payment = getPaymentByIdNow(cheque.paymentId)
                if (payment != null) {
                    upsertPayment(
                        payment.copy(
                            status = "Paid",
                            bankAccountId = resolvedBankForCheque.id,
                            bankAccountName = resolvedBankForCheque.accountName,
                            updatedAt = now
                        )
                    )
                }
            }
        }

        if (newStatus == "BOUNCED" && cheque.status != "BOUNCED") {
            // Remove any bank entry if this cheque had previously been cleared
            markBankReconciliationDeletedBySourceId(cheque.id, now)
            markBankEntriesDeletedBySourceId(cheque.id, now)

            // 1. Mark linked payment as BOUNCED and reverse its bill-to-bill allocations
            if (cheque.paymentId.isNotBlank()) {
                val payment = getPaymentByIdNow(cheque.paymentId)
                if (payment != null) {
                    upsertPayment(payment.copy(status = "BOUNCED", updatedAt = now))
                    markBankReconciliationDeletedBySourceId(payment.id, now)
                    markBankEntriesDeletedBySourceId(payment.id, now)
                    markCashEntriesDeletedBySourceId(payment.id, now)
                    val allocations = getAllocationsForPaymentNow(payment.id)
                    allocations.forEach { alloc ->
                        val inv = getTxnByIdNow(alloc.txnId)
                        if (inv != null && inv.status != "Cancelled") {
                            val restoredPaid = (inv.paidAmountPaise - alloc.allocatedAmountPaise - alloc.discountAllowedPaise).coerceAtLeast(0L)
                            val restoredBalance = (inv.grandTotalPaise - restoredPaid).coerceAtLeast(0L)
                            val restoredStatus = if (restoredPaid == 0L) "Unpaid" else "Partial"
                            upsertTxn(
                                inv.copy(
                                    paidAmountPaise = restoredPaid,
                                    balanceAmountPaise = restoredBalance,
                                    status = restoredStatus,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                }
            }

            // 2. Post Debit Reversal + Bounce Penalty in Party Ledger
            if (cheque.partyId.isNotBlank()) {
                val totalReversalPaise = cheque.amountPaise + bounceChargesPaise.coerceAtLeast(0L)
                val isReceivableCheque = cheque.chequeType == "RECEIVABLE" || cheque.chequeType == "RECEIVED"
                upsertPartyLedgerEntry(
                    PartyLedgerEntryEntity(
                        id = "${cheque.id}_bounce_ple",
                        companyId = companyId,
                        partyId = cheque.partyId,
                        entryDate = now,
                        voucherType = "DEBIT_NOTE",
                        voucherNumber = "CHQ-BNC-${cheque.chequeNumber}",
                        debitPaise = if (isReceivableCheque) totalReversalPaise else 0L,
                        creditPaise = if (!isReceivableCheque) totalReversalPaise else 0L,
                        runningBalancePaise = 0L,
                        dueDate = now,
                        isSettled = false,
                        notes = "Cheque #${cheque.chequeNumber} (${cheque.bankName}) bounced: ${updatedCheque.bounceReason}" +
                            if (bounceChargesPaise > 0L) " + Bounce charge ${Money(bounceChargesPaise).formatIndian()}" else "",
                        createdAt = now,
                        updatedAt = now
                    )
                )
                recalculatePartyRunningBalanceInternal(cheque.partyId, now)
            }
        }

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "CHEQUE_$newStatus",
                entityType = "cheque",
                entityId = cheque.id,
                summary = "Cheque #${cheque.chequeNumber} (${cheque.partyName}) marked $newStatus" +
                    if (newStatus == "CLEARED" && resolvedBankForCheque != null) " • Posted to ${resolvedBankForCheque.accountName}" else "",
                createdAt = now,
                updatedAt = now
            )
        )

        return updatedCheque
    }

    // ========================================================================
    // 8. ATOMIC MULTI-TABLE TRANSACTION: PRODUCTION / ASSEMBLY ENTRY
    //    (CONSUMES RAW MATERIALS -> PRODUCES FINISHED GOOD + UPDATES COST)
    // ========================================================================

    @Transaction
    suspend fun recordProductionEntryInTransaction(
        entry: ProductionEntryEntity,
        materials: List<ProductionMaterialEntity>,
        costingMethod: String = StockCostingMethod.WEIGHTED_AVERAGE.name,
        userId: String = "owner",
        userName: String = "Owner"
    ): ProductionEntryEntity {
        val now = System.currentTimeMillis()
        val resolvedMethod = runCatching { StockCostingMethod.valueOf(costingMethod) }
            .getOrDefault(StockCostingMethod.WEIGHTED_AVERAGE)

        val resolvedVoucherNo = if (entry.voucherNumber.isBlank()) {
            allocateGapFreeDocNumberInTransaction(
                companyId = entry.companyId,
                docType = "PRODUCTION",
                fallbackPrefix = "PRD/26-27/",
                now = now
            )
        } else {
            entry.voucherNumber
        }

        val persistedMaterials = mutableListOf<ProductionMaterialEntity>()
        var totalMaterialCostPaise = 0L

        materials.forEachIndexed { idx, mat ->
            val rawItem = getItemById(mat.rawItemId)
            val consumedQty = mat.consumedQty.coerceAtLeast(0L)
            if (rawItem != null && consumedQty > 0L) {
                ensureOpeningCostLayerInternal(rawItem, entry.productionDate, now)
                val activeLayers = getActiveCostLayersForItemNow(entry.companyId, rawItem.id)
                val fifoRes = StockValuationEngine.consumeFifoLayers(
                    orderedLayers = activeLayers.map {
                        FifoLayerSnapshot(it.id, it.remainingQty, it.unitCostPaise)
                    },
                    qtyToConsume = consumedQty,
                    fallbackUnitCostPaise = rawItem.purchasePricePaise
                )
                if (fifoRes.consumptions.isNotEmpty()) {
                    val layerMap = activeLayers.associateBy { it.id }
                    val updated = fifoRes.consumptions.mapNotNull { c ->
                        layerMap[c.layerId]?.copy(remainingQty = c.remainingQtyAfter, updatedAt = now)
                    }
                    if (updated.isNotEmpty()) upsertStockCostLayers(updated)
                }

                val matTotalCost = when (resolvedMethod) {
                    StockCostingMethod.FIFO -> fifoRes.totalCostPaise
                    StockCostingMethod.WEIGHTED_AVERAGE -> consumedQty * rawItem.purchasePricePaise.coerceAtLeast(0L)
                }
                val matUnitCost = when (resolvedMethod) {
                    StockCostingMethod.FIFO -> fifoRes.averageUnitCostPaise
                    StockCostingMethod.WEIGHTED_AVERAGE -> rawItem.purchasePricePaise.coerceAtLeast(0L)
                }
                totalMaterialCostPaise += matTotalCost

                val newRawQty = rawItem.currentStockQty - consumedQty
                upsertItem(rawItem.copy(currentStockQty = newRawQty, updatedAt = now))
                upsertStockLedger(
                    StockLedgerEntity(
                        id = "${entry.id}_raw_$idx",
                        companyId = entry.companyId,
                        itemId = rawItem.id,
                        itemName = rawItem.name,
                        warehouseId = entry.warehouseId.ifBlank { rawItem.warehouseId },
                        warehouseName = entry.warehouseName.ifBlank { rawItem.warehouseName },
                        batchId = "",
                        movementType = "PRODUCTION_OUT",
                        voucherNumber = resolvedVoucherNo,
                        qtyDelta = -consumedQty,
                        closingQty = newRawQty,
                        unitRatePaise = matUnitCost,
                        movementDate = entry.productionDate,
                        remarks = "Consumed for ${entry.finishedItemName} ($resolvedVoucherNo)",
                        createdAt = now,
                        updatedAt = now
                    )
                )
                persistedMaterials += mat.copy(
                    productionEntryId = entry.id,
                    rawItemName = rawItem.name,
                    unit = rawItem.primaryUnit,
                    unitCostPaise = matUnitCost,
                    totalCostPaise = matTotalCost,
                    updatedAt = now
                )
            }
        }

        val safeOutputQty = entry.outputQty.coerceAtLeast(1L)
        val totalCost = totalMaterialCostPaise + entry.overheadCostPaise.coerceAtLeast(0L)
        val unitOutputCost = ((totalCost) + (safeOutputQty / 2L)) / safeOutputQty

        val finishedItem = getItemById(entry.finishedItemId)
        if (finishedItem != null) {
            ensureOpeningCostLayerInternal(finishedItem, entry.productionDate, now)
            val oldQty = finishedItem.currentStockQty
            val newFinishedQty = oldQty + safeOutputQty
            val updatedCost = when (resolvedMethod) {
                StockCostingMethod.WEIGHTED_AVERAGE -> StockValuationEngine.computeWeightedAverageUnitCostPaise(
                    existingQty = oldQty,
                    existingUnitCostPaise = finishedItem.purchasePricePaise,
                    addedQty = safeOutputQty,
                    addedUnitCostPaise = unitOutputCost
                )
                StockCostingMethod.FIFO -> unitOutputCost
            }
            upsertItem(
                finishedItem.copy(
                    currentStockQty = newFinishedQty,
                    purchasePricePaise = updatedCost,
                    updatedAt = now
                )
            )
            upsertStockCostLayer(
                StockCostLayerEntity(
                    id = "${entry.id}_fg_layer",
                    companyId = entry.companyId,
                    itemId = finishedItem.id,
                    sourceTxnId = entry.id,
                    sourceDocNumber = resolvedVoucherNo,
                    sourceType = "PRODUCTION",
                    layerDate = entry.productionDate,
                    originalQty = safeOutputQty,
                    remainingQty = safeOutputQty,
                    unitCostPaise = unitOutputCost,
                    batchId = "",
                    warehouseId = entry.warehouseId.ifBlank { finishedItem.warehouseId },
                    createdAt = now,
                    updatedAt = now
                )
            )
            upsertStockLedger(
                StockLedgerEntity(
                    id = "${entry.id}_fg_in",
                    companyId = entry.companyId,
                    itemId = finishedItem.id,
                    itemName = finishedItem.name,
                    warehouseId = entry.warehouseId.ifBlank { finishedItem.warehouseId },
                    warehouseName = entry.warehouseName.ifBlank { finishedItem.warehouseName },
                    batchId = "",
                    movementType = "PRODUCTION_IN",
                    voucherNumber = resolvedVoucherNo,
                    qtyDelta = safeOutputQty,
                    closingQty = newFinishedQty,
                    unitRatePaise = unitOutputCost,
                    movementDate = entry.productionDate,
                    remarks = "Produced from ${persistedMaterials.size} raw materials ($resolvedVoucherNo)",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val finalEntry = entry.copy(
            voucherNumber = resolvedVoucherNo,
            finishedItemName = finishedItem?.name ?: entry.finishedItemName,
            outputUnit = finishedItem?.primaryUnit ?: entry.outputUnit,
            totalMaterialCostPaise = totalMaterialCostPaise,
            totalCostPaise = totalCost,
            unitCostPaise = unitOutputCost,
            updatedAt = now
        )
        upsertProductionEntry(finalEntry)
        if (persistedMaterials.isNotEmpty()) {
            upsertProductionMaterials(persistedMaterials)
        }

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalEntry.companyId,
                userId = userId,
                userName = userName,
                action = "RECORD_PRODUCTION",
                entityType = "production_entry",
                entityId = finalEntry.id,
                summary = "Produced ${finalEntry.outputQty} ${finalEntry.outputUnit} of ${finalEntry.finishedItemName} ($resolvedVoucherNo) at ${Money(unitOutputCost).formatIndian()}/unit",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalEntry
    }

    // ========================================================================
    // 9. INTERNAL REVERSAL, COST LAYER, SERIAL & RUNNING BALANCE HELPERS
    // ========================================================================

    suspend fun ensureOpeningCostLayerInternal(
        item: ItemEntity,
        referenceDate: Long,
        now: Long
    ) {
        if (item.currentStockQty <= 0L) return
        val existingLayers = getCostLayersForItemNow(item.companyId, item.id)
        if (existingLayers.isEmpty()) {
            upsertStockCostLayer(
                StockCostLayerEntity(
                    id = "${item.id}_opening_layer",
                    companyId = item.companyId,
                    itemId = item.id,
                    sourceTxnId = "OPENING_${item.id}",
                    sourceDocNumber = "OPENING",
                    sourceType = "OPENING",
                    layerDate = if (item.openingStockDate > 0L) item.openingStockDate else (referenceDate - 1000L),
                    originalQty = item.currentStockQty,
                    remainingQty = item.currentStockQty,
                    unitCostPaise = item.purchasePricePaise.coerceAtLeast(0L),
                    batchId = "",
                    warehouseId = item.warehouseId,
                    createdAt = now - 1000L,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun updateSerialStatusesInternal(
        companyId: String,
        itemId: String,
        serialCodes: List<String>,
        targetStatus: String,
        now: Long
    ) {
        if (serialCodes.isEmpty()) return
        val codeSet = serialCodes.map { it.trim().uppercase() }.toSet()
        val existing = getSerialsForItemNow(companyId, itemId)
        val matched = existing.filter { it.serialOrImei.trim().uppercase() in codeSet }
        if (matched.isNotEmpty()) {
            upsertSerials(matched.map { it.copy(status = targetStatus, updatedAt = now) })
        }
    }

    fun parseSerialList(csv: String): List<String> =
        csv.split(',', '\n', ';')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    suspend fun reverseDocumentEffectsInternal(existingTxn: TxnEntity, now: Long) {
        if (SalesDocTypes.affectsStock(existingTxn.docType)) {
            val wasStockInward = SalesDocTypes.isInwardStock(existingTxn.docType)
            val oldLines = getTxnLinesForTxnNow(existingTxn.id)

            // Soft-delete cost layers created by this purchase/credit-note BEFORE recomputing cost
            if (wasStockInward) {
                markCostLayersDeletedBySourceTxn(existingTxn.id, now)
                markSerialsDeletedByPrefix("${existingTxn.id}_ser_%", now)
            }

            oldLines.forEach { oldLine ->
                val item = getItemById(oldLine.itemId)
                if (item != null && item.itemType == "PRODUCT") {
                    val oldUnitQty = oldLine.qty.coerceAtLeast(0L) + oldLine.freeQty.coerceAtLeast(0L)
                    val reverseDelta = if (wasStockInward) -oldUnitQty else oldUnitQty
                    val restoredQty = item.currentStockQty + reverseDelta

                    if (!wasStockInward) {
                        // Restore consumed FIFO layers in reverse chronological order up to originalQty
                        val layers = getCostLayersForItemNow(existingTxn.companyId, item.id).reversed()
                        var qtyToRestore = oldUnitQty
                        val updatedLayers = mutableListOf<StockCostLayerEntity>()
                        for (layer in layers) {
                            if (qtyToRestore <= 0L) break
                            val room = (layer.originalQty - layer.remainingQty).coerceAtLeast(0L)
                            if (room > 0L) {
                                val giveBack = minOf(room, qtyToRestore)
                                updatedLayers += layer.copy(
                                    remainingQty = layer.remainingQty + giveBack,
                                    updatedAt = now
                                )
                                qtyToRestore -= giveBack
                            }
                        }
                        if (updatedLayers.isNotEmpty()) {
                            upsertStockCostLayers(updatedLayers)
                        }
                        // Restore serials marked SOLD/RETURNED back to IN_STOCK
                        updateSerialStatusesInternal(
                            companyId = existingTxn.companyId,
                            itemId = item.id,
                            serialCodes = parseSerialList(oldLine.serialNumbersCsv),
                            targetStatus = "IN_STOCK",
                            now = now
                        )
                    }

                    // Recompute purchasePricePaise from remaining active layers when reversing a purchase
                    val restoredCostPaise = if (existingTxn.docType == SalesDocTypes.PURCHASE_BILL) {
                        val remainingLayers = getActiveCostLayersForItemNow(existingTxn.companyId, item.id)
                        val totalLayerQty = remainingLayers.sumOf { it.remainingQty }
                        if (totalLayerQty > 0L) {
                            val totalLayerVal = remainingLayers.sumOf { it.remainingQty * it.unitCostPaise }
                            (totalLayerVal + (totalLayerQty / 2L)) / totalLayerQty
                        } else {
                            item.purchasePricePaise
                        }
                    } else {
                        item.purchasePricePaise
                    }

                    upsertItem(
                        item.copy(
                            currentStockQty = restoredQty,
                            purchasePricePaise = restoredCostPaise,
                            updatedAt = now
                        )
                    )

                    if (oldLine.batchId.isNotBlank()) {
                        val batch = getBatchById(oldLine.batchId)
                        if (batch != null) {
                            val newBatchQty = (batch.availableQty + reverseDelta).coerceAtLeast(0L)
                            if (wasStockInward && batch.id.startsWith("${existingTxn.id}_batch_") && newBatchQty == 0L) {
                                markBatchDeleted(batch.id, now)
                            } else {
                                upsertBatch(
                                    batch.copy(
                                        availableQty = newBatchQty,
                                        updatedAt = now
                                    )
                                )
                            }
                        }
                    }
                }
            }
            markStockLedgerDeletedByVoucher(existingTxn.companyId, existingTxn.docNumber, now)
        }

        if (existingTxn.partyId.isNotBlank() && SalesDocTypes.affectsPartyLedger(existingTxn.docType)) {
            markPartyLedgerEntryDeleted("${existingTxn.id}_ple", now)
            markPartyLedgerEntryDeleted("${existingTxn.id}_cash_ple", now)
            markPartyLedgerEntryDeleted("${existingTxn.id}_imm_pay_ple", now)
            markPaymentDeleted("${existingTxn.id}_imm_pay", now)
            markPaymentAllocationsDeleted("${existingTxn.id}_imm_pay", now)
            recalculatePartyRunningBalanceInternal(existingTxn.partyId, now)
        }
        // Reverse any Cash Book / Bank Book entries linked to this document or its immediate payment
        markCashEntriesDeletedBySourceId(existingTxn.id, now)
        markCashEntriesDeletedBySourceId("${existingTxn.id}_imm_pay", now)
        markBankReconciliationDeletedBySourceId(existingTxn.id, now)
        markBankReconciliationDeletedBySourceId("${existingTxn.id}_imm_pay", now)
        markBankEntriesDeletedBySourceId(existingTxn.id, now)
        markBankEntriesDeletedBySourceId("${existingTxn.id}_imm_pay", now)
    }

    suspend fun resolveOrEnsureBankAccountInternal(
        companyId: String,
        requestedBankAccountId: String,
        now: Long
    ): BankAccountEntity {
        if (requestedBankAccountId.isNotBlank()) {
            val requested = getBankAccountByIdInternal(requestedBankAccountId)
            if (requested != null) return requested
        }
        val defaultAcc = getDefaultActiveBankAccountNow(companyId)
        if (defaultAcc != null) return defaultAcc

        val fallback = BankAccountEntity(
            id = "${companyId}_bank_primary",
            companyId = companyId,
            accountName = "Primary Business Bank",
            bankName = "Business Current A/C",
            accountNumber = "",
            ifscCode = "",
            openingBalancePaise = 0L,
            openingDate = now,
            upiId = "",
            isDefault = true,
            isActive = true,
            notes = "Auto-created default bank account",
            createdAt = now,
            updatedAt = now
        )
        upsertBankAccountInternal(fallback)
        return fallback
    }

    suspend fun postCashAndBankEntriesForPaymentInternal(
        payment: PaymentEntity,
        entryTypeOverride: String,
        sourceTypeOverride: String,
        sourceIdOverride: String,
        sourceNumberOverride: String,
        now: Long
    ) {
        val isInflow = payment.paymentType != SalesDocTypes.PAYMENT_OUT
        val splits = CashBankConstants.parseModesSplit(
            modesSplitJson = payment.modesSplitJson,
            primaryMode = payment.primaryMode,
            fallbackTotalPaise = payment.totalAmountPaise
        )
        splits.forEachIndexed { idx, (mode, amountPaise) ->
            if (amountPaise <= 0L) return@forEachIndexed
            when {
                CashBankConstants.isCashMode(mode) -> {
                    upsertCashEntryInternal(
                        CashEntryEntity(
                            id = "${sourceIdOverride}_cash_$idx",
                            companyId = payment.companyId,
                            entryNumber = payment.paymentNumber,
                            entryDate = payment.paymentDate,
                            direction = if (isInflow) CashBankConstants.DIR_IN else CashBankConstants.DIR_OUT,
                            entryType = entryTypeOverride,
                            amountPaise = amountPaise,
                            category = when (entryTypeOverride) {
                                CashBankConstants.TYPE_SALE -> "Sales Cash"
                                CashBankConstants.TYPE_PURCHASE -> "Supplier Payment"
                                CashBankConstants.TYPE_PAYMENT_OUT -> "Supplier Payment"
                                else -> "Customer Receipt"
                            },
                            partyId = payment.partyId,
                            partyName = payment.partyName,
                            sourceType = sourceTypeOverride,
                            sourceId = sourceIdOverride,
                            sourceNumber = sourceNumberOverride,
                            referenceNo = payment.referenceNo.ifBlank { payment.paymentNumber },
                            note = payment.notes.ifBlank { "${if (isInflow) "Cash received from" else "Cash paid to"} ${payment.partyName}" },
                            createdAt = now + idx,
                            updatedAt = now + idx
                        )
                    )
                }
                CashBankConstants.isChequeMode(mode) -> {
                    // Cheques post to bank_entry only when marked CLEARED in the Cheque Register
                }
                else -> {
                    val bank = resolveOrEnsureBankAccountInternal(payment.companyId, payment.bankAccountId, now)
                    upsertBankEntryInternal(
                        BankEntryEntity(
                            id = "${sourceIdOverride}_bank_$idx",
                            companyId = payment.companyId,
                            bankAccountId = bank.id,
                            bankAccountName = bank.accountName,
                            entryNumber = payment.paymentNumber,
                            entryDate = payment.paymentDate,
                            direction = if (isInflow) CashBankConstants.DIR_DEPOSIT else CashBankConstants.DIR_WITHDRAWAL,
                            entryType = entryTypeOverride,
                            paymentMode = mode,
                            amountPaise = amountPaise,
                            category = when (entryTypeOverride) {
                                CashBankConstants.TYPE_SALE -> "Sales Settlement"
                                CashBankConstants.TYPE_PURCHASE -> "Supplier Payment"
                                CashBankConstants.TYPE_PAYMENT_OUT -> "Supplier Payment"
                                else -> "Customer Receipt"
                            },
                            partyId = payment.partyId,
                            partyName = payment.partyName,
                            sourceType = sourceTypeOverride,
                            sourceId = sourceIdOverride,
                            sourceNumber = sourceNumberOverride,
                            referenceNo = payment.referenceNo.ifBlank { payment.paymentNumber },
                            note = payment.notes.ifBlank { "$mode ${if (isInflow) "received from" else "paid to"} ${payment.partyName}" },
                            reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                            createdAt = now + idx,
                            updatedAt = now + idx
                        )
                    )
                }
            }
        }
    }

    suspend fun reversePaymentEffectsInternal(existingPayment: PaymentEntity, now: Long) {
        val oldAllocations = getAllocationsForPaymentNow(existingPayment.id)
        oldAllocations.forEach { alloc ->
            val targetTxn = getTxnByIdNow(alloc.txnId)
            if (targetTxn != null && targetTxn.status != "Cancelled") {
                val restoredPaid = (targetTxn.paidAmountPaise - alloc.allocatedAmountPaise - alloc.discountAllowedPaise).coerceAtLeast(0L)
                val restoredBalance = (targetTxn.grandTotalPaise - restoredPaid).coerceAtLeast(0L)
                val restoredStatus = when {
                    restoredPaid <= 0L -> "Unpaid"
                    restoredBalance <= 0L -> "Paid"
                    else -> "Partial"
                }
                upsertTxn(
                    targetTxn.copy(
                        paidAmountPaise = restoredPaid,
                        balanceAmountPaise = restoredBalance,
                        status = restoredStatus,
                        updatedAt = now
                    )
                )
            }
        }
        markPaymentAllocationsDeleted(existingPayment.id, now)
        markPartyLedgerEntryDeleted("${existingPayment.id}_ple", now)
        if (existingPayment.partyId.isNotBlank()) {
            recalculatePartyRunningBalanceInternal(existingPayment.partyId, now)
        }
        markCashEntriesDeletedBySourceId(existingPayment.id, now)
        markBankReconciliationDeletedBySourceId(existingPayment.id, now)
        markBankEntriesDeletedBySourceId(existingPayment.id, now)
    }

    suspend fun recalculatePartyRunningBalanceInternal(partyId: String, updatedAt: Long) {
        val party = getPartyById(partyId) ?: return
        val entries = getPartyLedgerEntriesNow(partyId)
        var runningPaise = 0L
        val updatedEntries = entries.map { entry ->
            runningPaise += (entry.debitPaise - entry.creditPaise)
            entry.copy(runningBalancePaise = runningPaise, updatedAt = updatedAt)
        }
        if (updatedEntries.isNotEmpty()) {
            upsertPartyLedgerEntries(updatedEntries)
        }
        upsertParty(
            party.copy(
                currentBalancePaise = runningPaise,
                updatedAt = updatedAt
            )
        )
    }

    // ========================================================================
    // STEP 4B: ATOMIC RECONCILIATION SELF-CHECK & FIX TRANSACTION
    // ========================================================================

    @Query("SELECT * FROM party WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getAllPartiesNow(companyId: String): List<PartyEntity>

    @Query("SELECT * FROM item WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getAllItemsNow(companyId: String): List<ItemEntity>

    @Query("SELECT * FROM stock_ledger WHERE item_id = :itemId AND is_deleted = 0 ORDER BY movement_date ASC, created_at ASC")
    suspend fun getStockLedgerForItemChronologicalNow(itemId: String): List<StockLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockLedgerEntries(entries: List<StockLedgerEntity>)

    /**
     * Atomically reconciles mismatched party balances (from `party_ledger_entry`) and
     * mismatched product item stock quantities (from `stock_ledger`) in ONE Room transaction,
     * recalculating chronological running balances / closing quantities and recording
     * a detailed `RECONCILIATION_FIX` entry in `audit_log`.
     *
     * Returns Pair(fixedPartyCount, fixedItemCount).
     */
    @Transaction
    suspend fun fixReconciliationMismatchesInTransaction(
        companyId: String,
        userId: String = "owner",
        userName: String = "Owner",
        partyIdsFilter: Set<String>? = null,
        itemIdsFilter: Set<String>? = null,
        now: Long = System.currentTimeMillis()
    ): Pair<Int, Int> {
        var fixedParties = 0
        var fixedItems = 0
        val changeSummaries = mutableListOf<String>()

        val parties = getAllPartiesNow(companyId)
        for (party in parties) {
            if (partyIdsFilter != null && party.id !in partyIdsFilter) continue
            val entries = getPartyLedgerEntriesNow(party.id)
            var runningPaise = 0L
            val updatedEntries = entries.map { entry ->
                runningPaise += (entry.debitPaise - entry.creditPaise)
                entry.copy(runningBalancePaise = runningPaise, updatedAt = now)
            }
            if (party.currentBalancePaise != runningPaise) {
                if (updatedEntries.isNotEmpty()) {
                    upsertPartyLedgerEntries(updatedEntries)
                }
                upsertParty(
                    party.copy(
                        currentBalancePaise = runningPaise,
                        updatedAt = now
                    )
                )
                fixedParties++
                changeSummaries += "Party '${party.name}': ${Money(party.currentBalancePaise).formatIndian()} -> ${Money(runningPaise).formatIndian()}"
            }
        }

        val items = getAllItemsNow(companyId).filter { it.itemType == "PRODUCT" }
        for (item in items) {
            if (itemIdsFilter != null && item.id !in itemIdsFilter) continue
            val movements = getStockLedgerForItemChronologicalNow(item.id)
            var runningQty = 0L
            val updatedMoves = movements.map { mv ->
                runningQty += mv.qtyDelta
                mv.copy(closingQty = runningQty, updatedAt = now)
            }
            if (item.currentStockQty != runningQty) {
                if (updatedMoves.isNotEmpty()) {
                    upsertStockLedgerEntries(updatedMoves)
                }
                upsertItem(
                    item.copy(
                        currentStockQty = runningQty,
                        updatedAt = now
                    )
                )
                fixedItems++
                changeSummaries += "Item '${item.name}': ${item.currentStockQty} -> $runningQty ${item.primaryUnit}"
            }
        }

        if (fixedParties > 0 || fixedItems > 0) {
            val detailPreview = changeSummaries.take(5).joinToString("; ")
            val moreSuffix = if (changeSummaries.size > 5) " (+${changeSummaries.size - 5} more)" else ""
            insertAuditLog(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    userId = userId,
                    userName = userName,
                    action = "RECONCILIATION_FIX",
                    entityType = "reconciliation",
                    entityId = companyId,
                    summary = "Reconciled $fixedParties party balance(s) and $fixedItems item stock qty(s): $detailPreview$moreSuffix",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        return fixedParties to fixedItems
    }
}
