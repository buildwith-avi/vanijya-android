package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ============================================================================
// STEP 7B-1: BUSINESS REPORTS, FINANCIAL STATEMENTS & ACCOUNTING VIEW TABLES
//   1. opening_balance
//   2. capital_entry
//   3. account_head_mapping
//   4. fy_closing_snapshot
//   5. report_favourite
// All monetary columns are integer paise (Long) — never floating point.
// ============================================================================

@Entity(
    tableName = "opening_balance",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("head_type"),
        Index("account_ref_id"),
        Index("is_deleted")
    ]
)
data class OpeningBalanceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String, // e.g., "FY 2026-27"
    @ColumnInfo(name = "as_of_date_ms") val asOfDateMs: Long,
    @ColumnInfo(name = "head_type") val headType: String, // CASH, BANK, STOCK, DEBTORS, CREDITORS, LOAN_TAKEN, LOAN_GIVEN, FIXED_ASSET, CAPITAL, GST_ITC, GST_PAYABLE, OTHER_ASSET, OTHER_LIABILITY
    @ColumnInfo(name = "account_ref_id") val accountRefId: String = "", // e.g., bank_account.id
    @ColumnInfo(name = "account_name") val accountName: String,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long = 0L,
    @ColumnInfo(name = "side") val side: String = "ASSET", // ASSET, LIABILITY, EQUITY
    @ColumnInfo(name = "depreciation_rate_bps") val depreciationRateBps: Int = 0, // e.g. 1000 = 10.00% p.a. for FIXED_ASSET
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "capital_entry",
    indices = [
        Index("company_id"),
        Index("entry_type"),
        Index("entry_date_ms"),
        Index("bank_account_id"),
        Index("is_deleted")
    ]
)
data class CapitalEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "entry_type") val entryType: String, // CAPITAL_INTRODUCED, DRAWINGS
    @ColumnInfo(name = "entry_date_ms") val entryDateMs: Long,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "CASH", // CASH, BANK
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name") val bankAccountName: String = "",
    @ColumnInfo(name = "cash_entry_id") val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id") val bankEntryId: String = "",
    @ColumnInfo(name = "category") val category: String = "Capital Introduced", // Capital Introduced, Personal Withdrawal, Income Tax Paid, Other Drawing
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "account_head_mapping",
    indices = [
        Index("company_id"),
        Index("source_type"),
        Index("source_key"),
        Index("is_deleted")
    ]
)
data class AccountHeadMappingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "source_type") val sourceType: String, // EXPENSE_CATEGORY, PAYMENT_MODE, PARTY_TYPE, INCOME_TYPE
    @ColumnInfo(name = "source_key") val sourceKey: String,
    @ColumnInfo(name = "account_head") val accountHead: String, // DIRECT_EXPENSE, INDIRECT_EXPENSE, CASH_ACCOUNT, BANK_ACCOUNT, SUNDRY_DEBTORS, SUNDRY_CREDITORS, OTHER_INCOME
    @ColumnInfo(name = "statement_section") val statementSection: String = "PNL_INDIRECT", // TRADING_DIRECT, PNL_INDIRECT, BS_ASSET, BS_LIABILITY
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "fy_closing_snapshot",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("is_locked"),
        Index("is_deleted")
    ]
)
data class FyClosingSnapshotEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String, // e.g. "FY 2025-26"
    @ColumnInfo(name = "fy_start_ms") val fyStartMs: Long,
    @ColumnInfo(name = "fy_end_ms") val fyEndMs: Long,
    @ColumnInfo(name = "closed_at_ms") val closedAtMs: Long,
    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,
    @ColumnInfo(name = "closing_cash_paise") val closingCashPaise: Long = 0L,
    @ColumnInfo(name = "closing_bank_total_paise") val closingBankTotalPaise: Long = 0L,
    @ColumnInfo(name = "closing_stock_paise") val closingStockPaise: Long = 0L,
    @ColumnInfo(name = "closing_debtors_paise") val closingDebtorsPaise: Long = 0L,
    @ColumnInfo(name = "closing_creditors_paise") val closingCreditorsPaise: Long = 0L,
    @ColumnInfo(name = "closing_loans_taken_paise") val closingLoansTakenPaise: Long = 0L,
    @ColumnInfo(name = "closing_loans_given_paise") val closingLoansGivenPaise: Long = 0L,
    @ColumnInfo(name = "closing_fixed_assets_paise") val closingFixedAssetsPaise: Long = 0L,
    @ColumnInfo(name = "closing_gst_payable_paise") val closingGstPayablePaise: Long = 0L,
    @ColumnInfo(name = "closing_gst_itc_paise") val closingGstItcPaise: Long = 0L,
    @ColumnInfo(name = "net_profit_paise") val netProfitPaise: Long = 0L,
    @ColumnInfo(name = "drawings_paise") val drawingsPaise: Long = 0L,
    @ColumnInfo(name = "capital_introduced_paise") val capitalIntroducedPaise: Long = 0L,
    @ColumnInfo(name = "closing_capital_paise") val closingCapitalPaise: Long = 0L,
    @ColumnInfo(name = "checklist_json") val checklistJson: String = "{}",
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "report_favourite",
    indices = [
        Index("company_id"),
        Index(value = ["company_id", "report_id"], unique = true),
        Index("last_opened_at_ms")
    ]
)
data class ReportFavouriteEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "report_id") val reportId: String,
    @ColumnInfo(name = "is_favourite") val isFavourite: Boolean = false,
    @ColumnInfo(name = "last_opened_at_ms") val lastOpenedAtMs: Long = 0L,
    @ColumnInfo(name = "open_count") val openCount: Int = 0,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
)
