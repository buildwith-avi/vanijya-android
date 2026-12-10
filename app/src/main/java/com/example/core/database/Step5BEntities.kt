package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "expense_category",
    indices = [
        Index("company_id"),
        Index("name"),
        Index("is_active"),
        Index("is_deleted")
    ]
)
data class ExpenseCategoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "icon_key") val iconKey: String = "RECEIPT",
    @ColumnInfo(name = "color_hex") val colorHex: String = "#5B3FD9",
    @ColumnInfo(name = "is_system_default") val isSystemDefault: Boolean = false,
    @ColumnInfo(name = "is_payroll_linked") val isPayrollLinked: Boolean = false,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "expense",
    indices = [
        Index("company_id"),
        Index("expense_date"),
        Index("category_id"),
        Index("vendor_party_id"),
        Index("payment_mode"),
        Index("source_id"),
        Index("is_deleted"),
        Index(value = ["company_id", "is_deleted", "expense_date"], name = "idx_expense_company_date")
    ]
)
data class ExpenseEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "expense_number") val expenseNumber: String = "",
    @ColumnInfo(name = "expense_date") val expenseDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "category_id") val categoryId: String = "",
    @ColumnInfo(name = "category_name") val categoryName: String = "Miscellaneous",
    @ColumnInfo(name = "amount_paise") val amountPaise: Long = 0L,
    @ColumnInfo(name = "taxable_paise") val taxablePaise: Long = 0L,
    @ColumnInfo(name = "is_gst_enabled") val isGstEnabled: Boolean = false,
    @ColumnInfo(name = "gst_rate_bps") val gstRateBps: Int = 0,
    @ColumnInfo(name = "cgst_paise") val cgstPaise: Long = 0L,
    @ColumnInfo(name = "sgst_paise") val sgstPaise: Long = 0L,
    @ColumnInfo(name = "igst_paise") val igstPaise: Long = 0L,
    @ColumnInfo(name = "gst_total_paise") val gstTotalPaise: Long = 0L,
    @ColumnInfo(name = "itc_eligible") val itcEligible: Boolean = false,
    @ColumnInfo(name = "vendor_party_id") val vendorPartyId: String = "",
    @ColumnInfo(name = "vendor_name") val vendorName: String = "",
    @ColumnInfo(name = "vendor_gstin") val vendorGstin: String = "",
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "CASH",
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name") val bankAccountName: String = "",
    @ColumnInfo(name = "bill_number") val billNumber: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "receipt_photo_uri") val receiptPhotoUri: String = "",
    @ColumnInfo(name = "source_type") val sourceType: String = "MANUAL", // MANUAL, RECURRING, PAYROLL
    @ColumnInfo(name = "source_id") val sourceId: String = "",
    @ColumnInfo(name = "cash_entry_id") val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id") val bankEntryId: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "other_income",
    indices = [
        Index("company_id"),
        Index("income_date"),
        Index("category"),
        Index("party_id"),
        Index("is_deleted")
    ]
)
data class OtherIncomeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "income_number") val incomeNumber: String = "",
    @ColumnInfo(name = "income_date") val incomeDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "category") val category: String = "Interest",
    @ColumnInfo(name = "amount_paise") val amountPaise: Long = 0L,
    @ColumnInfo(name = "taxable_paise") val taxablePaise: Long = 0L,
    @ColumnInfo(name = "is_gst_enabled") val isGstEnabled: Boolean = false,
    @ColumnInfo(name = "gst_rate_bps") val gstRateBps: Int = 0,
    @ColumnInfo(name = "cgst_paise") val cgstPaise: Long = 0L,
    @ColumnInfo(name = "sgst_paise") val sgstPaise: Long = 0L,
    @ColumnInfo(name = "igst_paise") val igstPaise: Long = 0L,
    @ColumnInfo(name = "gst_total_paise") val gstTotalPaise: Long = 0L,
    @ColumnInfo(name = "party_id") val partyId: String = "",
    @ColumnInfo(name = "party_name") val partyName: String = "",
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "BANK",
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name") val bankAccountName: String = "",
    @ColumnInfo(name = "reference_no") val referenceNo: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "cash_entry_id") val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id") val bankEntryId: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "budget",
    indices = [
        Index("company_id"),
        Index("category_id"),
        Index("month_key"),
        Index("is_deleted")
    ]
)
data class BudgetEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "category_id") val categoryId: String,
    @ColumnInfo(name = "category_name") val categoryName: String,
    @ColumnInfo(name = "month_key") val monthKey: String = "", // "" = recurring monthly default, or "YYYY-MM"
    @ColumnInfo(name = "monthly_limit_paise") val monthlyLimitPaise: Long = 0L,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "loan",
    indices = [
        Index("company_id"),
        Index("loan_type"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class LoanEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "loan_name") val loanName: String,
    @ColumnInfo(name = "loan_type") val loanType: String = "BORROWED", // BORROWED, LENT
    @ColumnInfo(name = "party_id") val partyId: String = "",
    @ColumnInfo(name = "party_name") val partyName: String = "",
    @ColumnInfo(name = "principal_paise") val principalPaise: Long = 0L,
    @ColumnInfo(name = "interest_rate_bps") val interestRateBps: Int = 1200, // 12.00% p.a.
    @ColumnInfo(name = "interest_type") val interestType: String = "REDUCING_BALANCE", // REDUCING_BALANCE, SIMPLE
    @ColumnInfo(name = "start_date") val startDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "tenure_months") val tenureMonths: Int = 12,
    @ColumnInfo(name = "emi_amount_paise") val emiAmountPaise: Long = 0L,
    @ColumnInfo(name = "payment_day") val paymentDay: Int = 5,
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name") val bankAccountName: String = "",
    @ColumnInfo(name = "outstanding_principal_paise") val outstandingPrincipalPaise: Long = 0L,
    @ColumnInfo(name = "total_interest_paise") val totalInterestPaise: Long = 0L,
    @ColumnInfo(name = "total_paid_principal_paise") val totalPaidPrincipalPaise: Long = 0L,
    @ColumnInfo(name = "total_paid_interest_paise") val totalPaidInterestPaise: Long = 0L,
    @ColumnInfo(name = "status") val status: String = "ACTIVE", // ACTIVE, CLOSED
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "loan_schedule",
    indices = [
        Index("company_id"),
        Index("loan_id"),
        Index("due_date"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class LoanScheduleEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "loan_id") val loanId: String,
    @ColumnInfo(name = "installment_no") val installmentNo: Int = 1,
    @ColumnInfo(name = "due_date") val dueDate: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "opening_principal_paise") val openingPrincipalPaise: Long = 0L,
    @ColumnInfo(name = "principal_component_paise") val principalComponentPaise: Long = 0L,
    @ColumnInfo(name = "interest_component_paise") val interestComponentPaise: Long = 0L,
    @ColumnInfo(name = "emi_amount_paise") val emiAmountPaise: Long = 0L,
    @ColumnInfo(name = "closing_principal_paise") val closingPrincipalPaise: Long = 0L,
    @ColumnInfo(name = "paid_amount_paise") val paidAmountPaise: Long = 0L,
    @ColumnInfo(name = "paid_date") val paidDate: Long = 0L,
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "",
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String = "",
    @ColumnInfo(name = "entry_type") val entryType: String = "EMI", // EMI, PREPAYMENT
    @ColumnInfo(name = "status") val status: String = "DUE", // DUE, PAID, OVERDUE
    @ColumnInfo(name = "cash_entry_id") val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id") val bankEntryId: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)
