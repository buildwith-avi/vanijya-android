package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.core.model.CashBankConstants
import com.example.core.model.Money
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface Step5ADao {

    // ========================================================================
    // 1. OBSERVERS & DIRECT QUERIES
    // ========================================================================

    @Query("SELECT * FROM bank_account WHERE company_id = :companyId AND is_deleted = 0 ORDER BY is_default DESC, is_active DESC, account_name ASC")
    fun observeBankAccounts(companyId: String): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_account WHERE company_id = :companyId AND is_deleted = 0 ORDER BY is_default DESC, is_active DESC, account_name ASC")
    suspend fun getBankAccountsNow(companyId: String): List<BankAccountEntity>

    @Query("SELECT * FROM bank_account WHERE id = :accountId AND is_deleted = 0 LIMIT 1")
    suspend fun getBankAccountByIdNow(accountId: String): BankAccountEntity?

    @Query("SELECT * FROM cash_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY entry_date DESC, created_at DESC")
    fun observeCashEntries(companyId: String): Flow<List<CashEntryEntity>>

    @Query("SELECT * FROM cash_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY entry_date ASC, created_at ASC")
    suspend fun getCashEntriesChronologicalNow(companyId: String): List<CashEntryEntity>

    @Query("SELECT * FROM cash_entry WHERE id = :entryId AND is_deleted = 0 LIMIT 1")
    suspend fun getCashEntryByIdNow(entryId: String): CashEntryEntity?

    @Query("SELECT * FROM bank_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY entry_date DESC, created_at DESC")
    fun observeBankEntries(companyId: String): Flow<List<BankEntryEntity>>

    @Query("SELECT * FROM bank_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY entry_date ASC, created_at ASC")
    suspend fun getBankEntriesChronologicalNow(companyId: String): List<BankEntryEntity>

    @Query("SELECT * FROM bank_entry WHERE id = :entryId AND is_deleted = 0 LIMIT 1")
    suspend fun getBankEntryByIdNow(entryId: String): BankEntryEntity?

    @Query("SELECT * FROM bank_reconciliation WHERE company_id = :companyId AND is_deleted = 0 ORDER BY statement_date DESC, created_at DESC")
    fun observeBankReconciliations(companyId: String): Flow<List<BankReconciliationEntity>>

    @Query("SELECT * FROM setting WHERE company_id = :companyId AND setting_key LIKE 'cash_day_closing_%' AND is_deleted = 0")
    fun observeCashDayClosingSettings(companyId: String): Flow<List<SettingEntity>>

    // ========================================================================
    // 2. LOW-LEVEL UPSERTS & CLEARS
    // ========================================================================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankAccount(account: BankAccountEntity)

    @Query("UPDATE bank_account SET is_default = 0, updated_at = :updatedAt WHERE company_id = :companyId AND id != :keepAccountId AND is_deleted = 0")
    suspend fun clearOtherDefaultBankAccounts(companyId: String, keepAccountId: String, updatedAt: Long)

    @Query("UPDATE bank_account SET is_deleted = 1, updated_at = :updatedAt WHERE id = :accountId")
    suspend fun markBankAccountDeleted(accountId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashEntry(entry: CashEntryEntity)

    @Query("UPDATE cash_entry SET is_deleted = 1, updated_at = :updatedAt WHERE id = :entryId")
    suspend fun markCashEntryDeleted(entryId: String, updatedAt: Long)

    @Query("UPDATE cash_entry SET is_deleted = 1, updated_at = :updatedAt WHERE transfer_group_id = :groupId")
    suspend fun markCashEntriesDeletedByTransferGroup(groupId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntry(entry: BankEntryEntity)

    @Query("UPDATE bank_entry SET is_deleted = 1, updated_at = :updatedAt WHERE id = :entryId")
    suspend fun markBankEntryDeleted(entryId: String, updatedAt: Long)

    @Query("UPDATE bank_entry SET is_deleted = 1, updated_at = :updatedAt WHERE transfer_group_id = :groupId")
    suspend fun markBankEntriesDeletedByTransferGroup(groupId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankReconciliation(reconciliation: BankReconciliationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankReconciliations(reconciliations: List<BankReconciliationEntity>)

    @Query("UPDATE bank_reconciliation SET is_deleted = 1, updated_at = :updatedAt WHERE bank_entry_id = :bankEntryId")
    suspend fun markReconciliationDeletedForBankEntry(bankEntryId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSetting(setting: SettingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("DELETE FROM bank_reconciliation")
    suspend fun clearBankReconciliations()

    @Query("DELETE FROM bank_entry")
    suspend fun clearBankEntries()

    @Query("DELETE FROM cash_entry")
    suspend fun clearCashEntries()

    @Query("DELETE FROM bank_account")
    suspend fun clearBankAccounts()

    // ========================================================================
    // 3. ATOMIC MULTI-TABLE TRANSACTIONS
    // ========================================================================

    @Transaction
    suspend fun saveBankAccountInTransaction(
        account: BankAccountEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): BankAccountEntity {
        val now = System.currentTimeMillis()
        val existingList = getBankAccountsNow(account.companyId)
        val shouldBeDefault = account.isDefault || existingList.none { it.isDefault && it.id != account.id && it.isActive }
        val finalAccount = account.copy(
            isDefault = shouldBeDefault && account.isActive,
            updatedAt = now
        )
        if (finalAccount.isDefault) {
            clearOtherDefaultBankAccounts(account.companyId, finalAccount.id, now)
        }
        upsertBankAccount(finalAccount)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = account.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_BANK_ACCOUNT",
                entityType = "bank_account",
                entityId = finalAccount.id,
                summary = "Saved bank account '${finalAccount.accountName}' (${finalAccount.bankName}) • Opening ${Money(finalAccount.openingBalancePaise).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalAccount
    }

    @Transaction
    suspend fun saveCashEntryInTransaction(
        entry: CashEntryEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): CashEntryEntity {
        val now = System.currentTimeMillis()
        if (entry.entryType == CashBankConstants.TYPE_ADJUSTMENT) {
            require(entry.adjustmentReason.isNotBlank()) {
                "Cash Adjustment requires a mandatory reason."
            }
        }
        val finalEntry = entry.copy(
            amountPaise = entry.amountPaise.coerceAtLeast(0L),
            updatedAt = now
        )
        upsertCashEntry(finalEntry)
        val label = when {
            finalEntry.entryType == CashBankConstants.TYPE_ADJUSTMENT -> "Cash Adjustment (${finalEntry.direction}): ${finalEntry.adjustmentReason}"
            finalEntry.direction == CashBankConstants.DIR_IN -> "Cash In (${finalEntry.category})"
            else -> "Cash Out (${finalEntry.category})"
        }
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalEntry.companyId,
                userId = userId,
                userName = userName,
                action = if (finalEntry.entryType == CashBankConstants.TYPE_ADJUSTMENT) "CASH_ADJUSTMENT" else "SAVE_CASH_ENTRY",
                entityType = "cash_entry",
                entityId = finalEntry.id,
                summary = "$label • ${Money(finalEntry.amountPaise).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalEntry
    }

    @Transaction
    suspend fun deleteCashEntryInTransaction(
        companyId: String,
        entryId: String,
        userId: String = "owner",
        userName: String = "Owner"
    ) {
        val existing = getCashEntryByIdNow(entryId) ?: return
        val now = System.currentTimeMillis()
        if (existing.transferGroupId.isNotBlank()) {
            markCashEntriesDeletedByTransferGroup(existing.transferGroupId, now)
            markBankEntriesDeletedByTransferGroup(existing.transferGroupId, now)
        } else {
            markCashEntryDeleted(entryId, now)
        }
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "DELETE_CASH_ENTRY",
                entityType = "cash_entry",
                entityId = entryId,
                summary = "Deleted cash entry ${existing.entryNumber.ifBlank { existing.category }} (${Money(existing.amountPaise).formatIndian()})",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    @Transaction
    suspend fun saveBankEntryInTransaction(
        entry: BankEntryEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): BankEntryEntity {
        val now = System.currentTimeMillis()
        val account = getBankAccountByIdNow(entry.bankAccountId)
        val finalEntry = entry.copy(
            bankAccountName = account?.accountName ?: entry.bankAccountName,
            amountPaise = entry.amountPaise.coerceAtLeast(0L),
            updatedAt = now
        )
        upsertBankEntry(finalEntry)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalEntry.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_BANK_ENTRY",
                entityType = "bank_entry",
                entityId = finalEntry.id,
                summary = "${finalEntry.entryType} (${finalEntry.direction}) on ${finalEntry.bankAccountName} • ${Money(finalEntry.amountPaise).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalEntry
    }

    @Transaction
    suspend fun deleteBankEntryInTransaction(
        companyId: String,
        entryId: String,
        userId: String = "owner",
        userName: String = "Owner"
    ) {
        val existing = getBankEntryByIdNow(entryId) ?: return
        val now = System.currentTimeMillis()
        if (existing.transferGroupId.isNotBlank()) {
            markBankEntriesDeletedByTransferGroup(existing.transferGroupId, now)
            markCashEntriesDeletedByTransferGroup(existing.transferGroupId, now)
        } else {
            markBankEntryDeleted(entryId, now)
            markReconciliationDeletedForBankEntry(entryId, now)
        }
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "DELETE_BANK_ENTRY",
                entityType = "bank_entry",
                entityId = entryId,
                summary = "Deleted bank entry ${existing.entryNumber.ifBlank { existing.category }} (${Money(existing.amountPaise).formatIndian()})",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /**
     * Atomically records a transfer in ONE Room transaction:
     * - `fromBankAccountId == "CASH"` and `toBankAccountId != "CASH"` -> Cash Out + Bank Deposit (Cash deposited to Bank)
     * - `fromBankAccountId != "CASH"` and `toBankAccountId == "CASH"` -> Bank Withdrawal + Cash In (Cash withdrawn from Bank)
     * - Both bank accounts -> Source Bank Withdrawal + Destination Bank Deposit
     * Changes BOTH sides and nothing else.
     */
    @Transaction
    suspend fun recordTransferInTransaction(
        companyId: String,
        fromAccountId: String, // "CASH" or BankAccountEntity.id
        toAccountId: String,   // "CASH" or BankAccountEntity.id
        amountPaise: Long,
        transferDate: Long,
        referenceNo: String = "",
        note: String = "",
        userId: String = "owner",
        userName: String = "Owner"
    ): String {
        require(amountPaise > 0L) { "Transfer amount must be positive." }
        require(fromAccountId != toAccountId) { "Source and destination accounts must differ." }

        val now = System.currentTimeMillis()
        val groupId = "trf_${UUID.randomUUID()}"
        val voucherRef = referenceNo.ifBlank { "TRF-${(now % 100000L).toString().padStart(5, '0')}" }

        val fromAccount = if (fromAccountId == "CASH") null else getBankAccountByIdNow(fromAccountId)
        val toAccount = if (toAccountId == "CASH") null else getBankAccountByIdNow(toAccountId)
        val fromName = fromAccount?.accountName ?: "Cash Book"
        val toName = toAccount?.accountName ?: "Cash Book"

        // Outflow side
        if (fromAccountId == "CASH") {
            upsertCashEntry(
                CashEntryEntity(
                    id = "${groupId}_out",
                    companyId = companyId,
                    entryNumber = voucherRef,
                    entryDate = transferDate,
                    direction = CashBankConstants.DIR_OUT,
                    entryType = CashBankConstants.TYPE_TRANSFER_OUT,
                    amountPaise = amountPaise,
                    category = "Bank Transfer",
                    partyName = toName,
                    sourceType = CashBankConstants.SOURCE_TRANSFER,
                    sourceId = groupId,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = note.ifBlank { "Cash deposited to $toName" },
                    transferGroupId = groupId,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            upsertBankEntry(
                BankEntryEntity(
                    id = "${groupId}_out",
                    companyId = companyId,
                    bankAccountId = fromAccountId,
                    bankAccountName = fromName,
                    entryNumber = voucherRef,
                    entryDate = transferDate,
                    direction = CashBankConstants.DIR_WITHDRAWAL,
                    entryType = CashBankConstants.TYPE_TRANSFER_OUT,
                    paymentMode = if (toAccountId == "CASH") "CASH" else "TRANSFER",
                    amountPaise = amountPaise,
                    category = if (toAccountId == "CASH") "Cash Withdrawal" else "Internal Transfer",
                    partyName = toName,
                    sourceType = CashBankConstants.SOURCE_TRANSFER,
                    sourceId = groupId,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = note.ifBlank { "Transfer to $toName" },
                    transferGroupId = groupId,
                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        // Inflow side
        if (toAccountId == "CASH") {
            upsertCashEntry(
                CashEntryEntity(
                    id = "${groupId}_in",
                    companyId = companyId,
                    entryNumber = voucherRef,
                    entryDate = transferDate,
                    direction = CashBankConstants.DIR_IN,
                    entryType = CashBankConstants.TYPE_TRANSFER_IN,
                    amountPaise = amountPaise,
                    category = "Bank Transfer",
                    partyName = fromName,
                    sourceType = CashBankConstants.SOURCE_TRANSFER,
                    sourceId = groupId,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = note.ifBlank { "Cash withdrawn from $fromName" },
                    transferGroupId = groupId,
                    createdAt = now + 1L,
                    updatedAt = now + 1L
                )
            )
        } else {
            upsertBankEntry(
                BankEntryEntity(
                    id = "${groupId}_in",
                    companyId = companyId,
                    bankAccountId = toAccountId,
                    bankAccountName = toName,
                    entryNumber = voucherRef,
                    entryDate = transferDate,
                    direction = CashBankConstants.DIR_DEPOSIT,
                    entryType = CashBankConstants.TYPE_TRANSFER_IN,
                    paymentMode = if (fromAccountId == "CASH") "CASH" else "TRANSFER",
                    amountPaise = amountPaise,
                    category = if (fromAccountId == "CASH") "Bank Deposit" else "Internal Transfer",
                    partyName = fromName,
                    sourceType = CashBankConstants.SOURCE_TRANSFER,
                    sourceId = groupId,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = note.ifBlank { "Transfer from $fromName" },
                    transferGroupId = groupId,
                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                    createdAt = now + 1L,
                    updatedAt = now + 1L
                )
            )
        }

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "RECORD_TRANSFER",
                entityType = "transfer",
                entityId = groupId,
                summary = "Transferred ${Money(amountPaise).formatIndian()} from $fromName to $toName ($voucherRef)",
                createdAt = now,
                updatedAt = now
            )
        )
        return groupId
    }

    @Transaction
    suspend fun markBankEntryReconciledInTransaction(
        companyId: String,
        bankEntryId: String,
        cleared: Boolean,
        statementDate: Long,
        statementParticulars: String = "",
        statementReference: String = "",
        userId: String = "owner",
        userName: String = "Owner"
    ): BankEntryEntity? {
        val entry = getBankEntryByIdNow(bankEntryId) ?: return null
        val now = System.currentTimeMillis()
        val updated = entry.copy(
            reconciliationStatus = if (cleared) CashBankConstants.RECON_CLEARED else CashBankConstants.RECON_UNCLEARED,
            statementDate = if (cleared) statementDate else 0L,
            updatedAt = now
        )
        upsertBankEntry(updated)
        if (cleared) {
            upsertBankReconciliation(
                BankReconciliationEntity(
                    id = "recon_${entry.id}",
                    companyId = companyId,
                    bankAccountId = entry.bankAccountId,
                    bankEntryId = entry.id,
                    statementDate = statementDate,
                    statementParticulars = statementParticulars.ifBlank { entry.note.ifBlank { entry.partyName } },
                    statementReference = statementReference.ifBlank { entry.referenceNo },
                    statementAmountPaise = entry.amountPaise,
                    direction = entry.direction,
                    status = CashBankConstants.RECON_CLEARED,
                    matchedAt = now,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            markReconciliationDeletedForBankEntry(entry.id, now)
        }
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = if (cleared) "BANK_RECONCILE_CLEAR" else "BANK_RECONCILE_UNCLEAR",
                entityType = "bank_reconciliation",
                entityId = entry.id,
                summary = "Marked ${entry.bankAccountName} entry (${Money(entry.amountPaise).formatIndian()}) as ${updated.reconciliationStatus}",
                createdAt = now,
                updatedAt = now
            )
        )
        return updated
    }

    @Transaction
    suspend fun applyCsvReconciliationMatchesInTransaction(
        companyId: String,
        bankAccountId: String,
        matches: List<Triple<String, Long, Pair<String, String>>>, // (bankEntryId, statementDate, (particulars, ref))
        unmatchedRecords: List<BankReconciliationEntity>,
        userId: String = "owner",
        userName: String = "Owner"
    ): Int {
        val now = System.currentTimeMillis()
        var clearedCount = 0
        val reconList = mutableListOf<BankReconciliationEntity>()
        for ((entryId, stmtDate, details) in matches) {
            val entry = getBankEntryByIdNow(entryId) ?: continue
            upsertBankEntry(
                entry.copy(
                    reconciliationStatus = CashBankConstants.RECON_CLEARED,
                    statementDate = stmtDate,
                    updatedAt = now
                )
            )
            reconList += BankReconciliationEntity(
                id = "recon_${entry.id}",
                companyId = companyId,
                bankAccountId = bankAccountId,
                bankEntryId = entry.id,
                statementDate = stmtDate,
                statementParticulars = details.first,
                statementReference = details.second,
                statementAmountPaise = entry.amountPaise,
                direction = entry.direction,
                status = CashBankConstants.RECON_CLEARED,
                matchedAt = now,
                createdAt = now,
                updatedAt = now
            )
            clearedCount++
        }
        if (reconList.isNotEmpty()) upsertBankReconciliations(reconList)
        if (unmatchedRecords.isNotEmpty()) upsertBankReconciliations(unmatchedRecords)

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "BANK_CSV_RECONCILIATION",
                entityType = "bank_reconciliation",
                entityId = bankAccountId,
                summary = "Imported bank CSV: auto-cleared $clearedCount entry(ies), ${unmatchedRecords.size} unmatched row(s)",
                createdAt = now,
                updatedAt = now
            )
        )
        return clearedCount
    }

    @Transaction
    suspend fun saveCashDayClosingInTransaction(
        companyId: String,
        dayKey: String,
        serializedRecord: String,
        userId: String = "owner",
        userName: String = "Owner"
    ) {
        val now = System.currentTimeMillis()
        val key = "cash_day_closing_$dayKey"
        upsertSetting(
            SettingEntity(
                id = "${companyId}_$key",
                companyId = companyId,
                settingKey = key,
                settingValue = serializedRecord,
                createdAt = now,
                updatedAt = now
            )
        )
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "CASH_DAY_CLOSED",
                entityType = "cash_entry",
                entityId = key,
                summary = "Closed Cash Book for $dayKey",
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
