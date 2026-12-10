package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Step 5A: Bank Accounts master table (`bank_account`).
 * Stores multiple company bank accounts with opening balance, UPI ID, IFSC, default flag and active switch.
 * All monetary figures are stored in integer paise (`Long`).
 */
@Entity(
    tableName = "bank_account",
    indices = [
        Index("company_id"),
        Index("is_default"),
        Index("is_active"),
        Index("is_deleted")
    ]
)
data class BankAccountEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "account_name") val accountName: String,
    @ColumnInfo(name = "bank_name") val bankName: String = "",
    @ColumnInfo(name = "account_number") val accountNumber: String = "",
    @ColumnInfo(name = "ifsc_code") val ifscCode: String = "",
    @ColumnInfo(name = "opening_balance_paise") val openingBalancePaise: Long = 0L,
    @ColumnInfo(name = "opening_date") val openingDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "upi_id") val upiId: String = "",
    @ColumnInfo(name = "is_default") val isDefault: Boolean = false,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

/**
 * Step 5A: Cash Book entries table (`cash_entry`).
 * Stores both automatic cash postings (from sales, purchases, payments, expenses, payroll)
 * and manual entries (Cash In, Cash Out, Cash Adjustment with mandatory reason, Bank<->Cash Transfer).
 */
@Entity(
    tableName = "cash_entry",
    indices = [
        Index("company_id"),
        Index("entry_date"),
        Index("entry_type"),
        Index("party_id"),
        Index("source_id"),
        Index("transfer_group_id"),
        Index("is_deleted")
    ]
)
data class CashEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "entry_number") val entryNumber: String = "",
    @ColumnInfo(name = "entry_date") val entryDate: Long,
    @ColumnInfo(name = "direction") val direction: String, // IN | OUT
    @ColumnInfo(name = "entry_type") val entryType: String, // SALE | PURCHASE | PAYMENT_IN | PAYMENT_OUT | EXPENSE | PAYROLL | MANUAL | ADJUSTMENT | TRANSFER_IN | TRANSFER_OUT
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "category") val category: String = "General",
    @ColumnInfo(name = "party_id") val partyId: String = "",
    @ColumnInfo(name = "party_name") val partyName: String = "",
    @ColumnInfo(name = "source_type") val sourceType: String = "MANUAL", // TXN | PAYMENT | TRANSFER | MANUAL | ADJUSTMENT | EXPENSE | PAYROLL
    @ColumnInfo(name = "source_id") val sourceId: String = "",
    @ColumnInfo(name = "source_number") val sourceNumber: String = "",
    @ColumnInfo(name = "reference_no") val referenceNo: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "adjustment_reason") val adjustmentReason: String = "",
    @ColumnInfo(name = "attachment_uri") val attachmentUri: String = "",
    @ColumnInfo(name = "transfer_group_id") val transferGroupId: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

/**
 * Step 5A: Bank Book entries table (`bank_entry`).
 * Stores automatic non-cash entries (Bank, UPI, Card, Net-banking, Cleared Cheque)
 * plus manual Deposit, Withdrawal, Bank<->Bank / Bank<->Cash Transfer, Bank Charges, and Interest.
 */
@Entity(
    tableName = "bank_entry",
    indices = [
        Index("company_id"),
        Index("bank_account_id"),
        Index("entry_date"),
        Index("entry_type"),
        Index("party_id"),
        Index("source_id"),
        Index("transfer_group_id"),
        Index("reconciliation_status"),
        Index("is_deleted")
    ]
)
data class BankEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String,
    @ColumnInfo(name = "bank_account_name") val bankAccountName: String = "",
    @ColumnInfo(name = "entry_number") val entryNumber: String = "",
    @ColumnInfo(name = "entry_date") val entryDate: Long,
    @ColumnInfo(name = "direction") val direction: String, // DEPOSIT | WITHDRAWAL
    @ColumnInfo(name = "entry_type") val entryType: String, // SALE | PURCHASE | PAYMENT_IN | PAYMENT_OUT | CHEQUE_CLEAR | EXPENSE | PAYROLL | DEPOSIT | WITHDRAWAL | TRANSFER_IN | TRANSFER_OUT | BANK_CHARGE | INTEREST
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "BANK", // UPI | BANK | CARD | NET_BANKING | CHEQUE | TRANSFER | CASH
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "category") val category: String = "General",
    @ColumnInfo(name = "party_id") val partyId: String = "",
    @ColumnInfo(name = "party_name") val partyName: String = "",
    @ColumnInfo(name = "source_type") val sourceType: String = "MANUAL", // TXN | PAYMENT | CHEQUE | TRANSFER | MANUAL | EXPENSE | PAYROLL
    @ColumnInfo(name = "source_id") val sourceId: String = "",
    @ColumnInfo(name = "source_number") val sourceNumber: String = "",
    @ColumnInfo(name = "reference_no") val referenceNo: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "attachment_uri") val attachmentUri: String = "",
    @ColumnInfo(name = "transfer_group_id") val transferGroupId: String = "",
    @ColumnInfo(name = "reconciliation_status") val reconciliationStatus: String = "UNCLEARED", // UNCLEARED | CLEARED
    @ColumnInfo(name = "statement_date") val statementDate: Long = 0L,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

/**
 * Step 5A: Bank Reconciliation audit & imported statement matching table (`bank_reconciliation`).
 * Tracks statement dates, matched book entries, and unmatched bank statement CSV rows.
 */
@Entity(
    tableName = "bank_reconciliation",
    indices = [
        Index("company_id"),
        Index("bank_account_id"),
        Index("bank_entry_id"),
        Index("statement_date"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class BankReconciliationEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String,
    @ColumnInfo(name = "bank_entry_id") val bankEntryId: String = "",
    @ColumnInfo(name = "statement_date") val statementDate: Long,
    @ColumnInfo(name = "statement_particulars") val statementParticulars: String = "",
    @ColumnInfo(name = "statement_reference") val statementReference: String = "",
    @ColumnInfo(name = "statement_amount_paise") val statementAmountPaise: Long = 0L,
    @ColumnInfo(name = "direction") val direction: String = "DEPOSIT", // DEPOSIT | WITHDRAWAL
    @ColumnInfo(name = "status") val status: String = "CLEARED", // CLEARED | UNMATCHED
    @ColumnInfo(name = "matched_at") val matchedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "import_batch_id") val importBatchId: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)
