package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Step 6B Room Entities (Database v9, MIGRATION_8_9):
 * 1. payroll_setting (editable statutory rates, ceilings, PT slabs & working-day rules with effective_from_ms)
 * 2. payroll_run (monthly payroll header)
 * 3. payroll_line (per-employee calculated & editable salary line)
 * 4. payroll_payment (per-employee or bulk salary disbursement, linked to cash_entry / bank_entry & expense)
 * 5. advance_loan (employee salary advances / staff loans)
 * 6. advance_recovery (auto-deducted in payroll or manual cash/bank repayment)
 * 7. payslip (persisted payslip snapshot generated from an approved payroll run)
 *
 * All money values are integer paise (Long); day counts/units are integer tenths (x10);
 * percentages and multipliers are basis points (10000 = 100%, 1200 = 12%, 75 = 0.75%, 15000 = 1.5x).
 */

@Entity(
    tableName = "payroll_setting",
    indices = [
        Index("company_id"),
        Index("effective_from_ms"),
        Index("is_active"),
        Index("is_deleted")
    ]
)
data class PayrollSettingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "effective_from_ms")
    val effectiveFromMs: Long,
    @ColumnInfo(name = "working_days_mode")
    val workingDaysMode: String = "CALENDAR_DAYS", // CALENDAR_DAYS, FIXED_26, WORKING_DAYS_EXCL_OFFS
    @ColumnInfo(name = "pay_holidays")
    val payHolidays: Boolean = true,
    @ColumnInfo(name = "pay_weekly_offs")
    val payWeeklyOffs: Boolean = true,
    @ColumnInfo(name = "work_hours_per_day")
    val workHoursPerDay: Int = 8,
    @ColumnInfo(name = "overtime_multiplier_bps")
    val overtimeMultiplierBps: Int = 15_000, // 1.50x hourly rate
    @ColumnInfo(name = "late_days_per_half_day")
    val lateDaysPerHalfDay: Int = 0, // 0 = no automatic late penalty; e.g. 3 = 3 lates deduct 0.5 day
    @ColumnInfo(name = "payday_of_month")
    val paydayOfMonth: Int = 5, // Day of month after which unpaid payroll triggers a bell/local alert
    @ColumnInfo(name = "pf_enabled")
    val pfEnabled: Boolean = false,
    @ColumnInfo(name = "pf_employee_bps")
    val pfEmployeeBps: Int = 1_200, // 12.00%
    @ColumnInfo(name = "pf_employer_bps")
    val pfEmployerBps: Int = 1_200, // 12.00%
    @ColumnInfo(name = "pf_wage_ceiling_paise")
    val pfWageCeilingPaise: Long = 1_500_000L, // Rs 15,000
    @ColumnInfo(name = "esi_enabled")
    val esiEnabled: Boolean = false,
    @ColumnInfo(name = "esi_employee_bps")
    val esiEmployeeBps: Int = 75, // 0.75%
    @ColumnInfo(name = "esi_employer_bps")
    val esiEmployerBps: Int = 325, // 3.25%
    @ColumnInfo(name = "esi_gross_ceiling_paise")
    val esiGrossCeilingPaise: Long = 2_100_000L, // Rs 21,000
    @ColumnInfo(name = "pt_enabled")
    val ptEnabled: Boolean = false,
    @ColumnInfo(name = "pt_slabs_json")
    val ptSlabsJson: String = "[{\"minGrossPaise\":0,\"maxGrossPaise\":750000,\"taxPaise\":0},{\"minGrossPaise\":750001,\"maxGrossPaise\":1000000,\"taxPaise\":17500},{\"minGrossPaise\":1000001,\"maxGrossPaise\":99999999999,\"taxPaise\":20000}]",
    @ColumnInfo(name = "notes")
    val notes: String = "Default statutory rates. Verify rates with a professional.",
    @ColumnInfo(name = "is_active")
    val isActive: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "payroll_run",
    indices = [
        Index("company_id"),
        Index("month_key"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class PayrollRunEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "month_key")
    val monthKey: String, // YYYY-MM e.g. "2026-11"
    @ColumnInfo(name = "year_number")
    val yearNumber: Int,
    @ColumnInfo(name = "month_number")
    val monthNumber: Int, // 1..12
    @ColumnInfo(name = "working_days_mode")
    val workingDaysMode: String = "CALENDAR_DAYS",
    @ColumnInfo(name = "working_days_in_month")
    val workingDaysInMonth: Int = 30,
    @ColumnInfo(name = "status")
    val status: String = "DRAFT", // DRAFT, APPROVED, PARTIALLY_PAID, PAID
    @ColumnInfo(name = "employee_count")
    val employeeCount: Int = 0,
    @ColumnInfo(name = "total_gross_paise")
    val totalGrossPaise: Long = 0L,
    @ColumnInfo(name = "total_deductions_paise")
    val totalDeductionsPaise: Long = 0L,
    @ColumnInfo(name = "total_net_paise")
    val totalNetPaise: Long = 0L,
    @ColumnInfo(name = "total_paid_paise")
    val totalPaidPaise: Long = 0L,
    @ColumnInfo(name = "total_pending_paise")
    val totalPendingPaise: Long = 0L,
    @ColumnInfo(name = "approved_at")
    val approvedAt: Long = 0L,
    @ColumnInfo(name = "approved_by")
    val approvedBy: String = "",
    @ColumnInfo(name = "unlock_reason")
    val unlockReason: String = "",
    @ColumnInfo(name = "notes")
    val notes: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "payroll_line",
    indices = [
        Index("company_id"),
        Index("payroll_run_id"),
        Index("employee_id"),
        Index("month_key"),
        Index("line_status"),
        Index("payment_status"),
        Index("is_deleted")
    ]
)
data class PayrollLineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "payroll_run_id")
    val payrollRunId: String,
    @ColumnInfo(name = "month_key")
    val monthKey: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_code")
    val employeeCode: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "department")
    val department: String = "General",
    @ColumnInfo(name = "role")
    val role: String = "",
    @ColumnInfo(name = "salary_type")
    val salaryType: String = "MONTHLY",
    @ColumnInfo(name = "working_days")
    val workingDays: Int = 30,
    @ColumnInfo(name = "present_days_x10")
    val presentDaysX10: Int = 0,
    @ColumnInfo(name = "paid_leave_days_x10")
    val paidLeaveDaysX10: Int = 0,
    @ColumnInfo(name = "unpaid_leave_days_x10")
    val unpaidLeaveDaysX10: Int = 0,
    @ColumnInfo(name = "holiday_days_x10")
    val holidayDaysX10: Int = 0,
    @ColumnInfo(name = "weekly_off_days_x10")
    val weeklyOffDaysX10: Int = 0,
    @ColumnInfo(name = "absent_days_x10")
    val absentDaysX10: Int = 0,
    @ColumnInfo(name = "half_days")
    val halfDays: Int = 0,
    @ColumnInfo(name = "late_days")
    val lateDays: Int = 0,
    @ColumnInfo(name = "payable_days_x10")
    val payableDaysX10: Int = 0,
    @ColumnInfo(name = "units_worked_x10")
    val unitsWorkedX10: Int = 0, // Used for DAILY, HOURLY, PIECE_RATE, COMMISSION
    @ColumnInfo(name = "overtime_minutes")
    val overtimeMinutes: Int = 0,
    @ColumnInfo(name = "basic_pay_paise")
    val basicPayPaise: Long = 0L, // Rate / Monthly Basic from salary_structure
    @ColumnInfo(name = "earned_basic_paise")
    val earnedBasicPaise: Long = 0L,
    @ColumnInfo(name = "hra_paise")
    val hraPaise: Long = 0L,
    @ColumnInfo(name = "other_allowances_paise")
    val otherAllowancesPaise: Long = 0L,
    @ColumnInfo(name = "overtime_pay_paise")
    val overtimePayPaise: Long = 0L,
    @ColumnInfo(name = "bonus_paise")
    val bonusPaise: Long = 0L,
    @ColumnInfo(name = "incentive_paise")
    val incentivePaise: Long = 0L,
    @ColumnInfo(name = "arrears_paise")
    val arrearsPaise: Long = 0L,
    @ColumnInfo(name = "gross_earnings_paise")
    val grossEarningsPaise: Long = 0L,
    @ColumnInfo(name = "pf_employee_paise")
    val pfEmployeePaise: Long = 0L,
    @ColumnInfo(name = "pf_employer_paise")
    val pfEmployerPaise: Long = 0L,
    @ColumnInfo(name = "esi_employee_paise")
    val esiEmployeePaise: Long = 0L,
    @ColumnInfo(name = "esi_employer_paise")
    val esiEmployerPaise: Long = 0L,
    @ColumnInfo(name = "pt_paise")
    val ptPaise: Long = 0L,
    @ColumnInfo(name = "tds_paise")
    val tdsPaise: Long = 0L,
    @ColumnInfo(name = "other_deductions_paise")
    val otherDeductionsPaise: Long = 0L,
    @ColumnInfo(name = "advance_recovery_paise")
    val advanceRecoveryPaise: Long = 0L,
    @ColumnInfo(name = "total_deductions_paise")
    val totalDeductionsPaise: Long = 0L,
    @ColumnInfo(name = "round_off_paise")
    val roundOffPaise: Long = 0L,
    @ColumnInfo(name = "net_pay_paise")
    val netPayPaise: Long = 0L,
    @ColumnInfo(name = "paid_paise")
    val paidPaise: Long = 0L,
    @ColumnInfo(name = "pending_paise")
    val pendingPaise: Long = 0L,
    @ColumnInfo(name = "earnings_breakdown_json")
    val earningsBreakdownJson: String = "[]",
    @ColumnInfo(name = "deductions_breakdown_json")
    val deductionsBreakdownJson: String = "[]",
    @ColumnInfo(name = "line_status")
    val lineStatus: String = "ACTIVE", // ACTIVE, SKIPPED, ON_HOLD
    @ColumnInfo(name = "payment_status")
    val paymentStatus: String = "UNPAID", // UNPAID, PARTIALLY_PAID, PAID
    @ColumnInfo(name = "note")
    val note: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "payroll_payment",
    indices = [
        Index("company_id"),
        Index("payroll_run_id"),
        Index("payroll_line_id"),
        Index("employee_id"),
        Index("month_key"),
        Index("payment_date_ms"),
        Index("is_reversed"),
        Index("is_deleted")
    ]
)
data class PayrollPaymentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "payroll_run_id")
    val payrollRunId: String,
    @ColumnInfo(name = "payroll_line_id")
    val payrollLineId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "month_key")
    val monthKey: String,
    @ColumnInfo(name = "payment_date_ms")
    val paymentDateMs: Long,
    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long,
    @ColumnInfo(name = "payment_mode")
    val paymentMode: String = "BANK", // CASH, BANK, UPI, CHEQUE
    @ColumnInfo(name = "bank_account_id")
    val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name")
    val bankAccountName: String = "",
    @ColumnInfo(name = "reference_no")
    val referenceNo: String = "",
    @ColumnInfo(name = "note")
    val note: String = "",
    @ColumnInfo(name = "cash_entry_id")
    val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id")
    val bankEntryId: String = "",
    @ColumnInfo(name = "expense_id")
    val expenseId: String = "",
    @ColumnInfo(name = "is_reversed")
    val isReversed: Boolean = false,
    @ColumnInfo(name = "reversed_at")
    val reversedAt: Long = 0L,
    @ColumnInfo(name = "reversal_reason")
    val reversalReason: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "advance_loan",
    indices = [
        Index("company_id"),
        Index("employee_id"),
        Index("status"),
        Index("advance_date_ms"),
        Index("is_deleted")
    ]
)
data class AdvanceLoanEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_code")
    val employeeCode: String = "",
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "department")
    val department: String = "General",
    @ColumnInfo(name = "advance_date_ms")
    val advanceDateMs: Long,
    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long,
    @ColumnInfo(name = "recovered_paise")
    val recoveredPaise: Long = 0L,
    @ColumnInfo(name = "remaining_paise")
    val remainingPaise: Long = amountPaise,
    @ColumnInfo(name = "payment_mode")
    val paymentMode: String = "CASH", // CASH, BANK, UPI, CHEQUE
    @ColumnInfo(name = "bank_account_id")
    val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name")
    val bankAccountName: String = "",
    @ColumnInfo(name = "recovery_plan")
    val recoveryPlan: String = "FULL_NEXT_SALARY", // FULL_NEXT_SALARY, FIXED_EMI, CUSTOM_SCHEDULE
    @ColumnInfo(name = "emi_amount_paise")
    val emiAmountPaise: Long = 0L,
    @ColumnInfo(name = "custom_schedule_json")
    val customScheduleJson: String = "[]", // [{"monthKey":"2026-12","amountPaise":500000}]
    @ColumnInfo(name = "status")
    val status: String = "ACTIVE", // ACTIVE, RECOVERED
    @ColumnInfo(name = "note")
    val note: String = "",
    @ColumnInfo(name = "cash_entry_id")
    val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id")
    val bankEntryId: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "advance_recovery",
    indices = [
        Index("company_id"),
        Index("advance_loan_id"),
        Index("employee_id"),
        Index("payroll_run_id"),
        Index("payroll_line_id"),
        Index("month_key"),
        Index("is_deleted")
    ]
)
data class AdvanceRecoveryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "advance_loan_id")
    val advanceLoanId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "payroll_run_id")
    val payrollRunId: String = "",
    @ColumnInfo(name = "payroll_line_id")
    val payrollLineId: String = "",
    @ColumnInfo(name = "month_key")
    val monthKey: String = "",
    @ColumnInfo(name = "recovery_date_ms")
    val recoveryDateMs: Long,
    @ColumnInfo(name = "amount_paise")
    val amountPaise: Long,
    @ColumnInfo(name = "recovery_source")
    val recoverySource: String = "PAYROLL_AUTO", // PAYROLL_AUTO, MANUAL_REPAYMENT
    @ColumnInfo(name = "payment_mode")
    val paymentMode: String = "PAYROLL", // PAYROLL, CASH, BANK, UPI
    @ColumnInfo(name = "bank_account_id")
    val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name")
    val bankAccountName: String = "",
    @ColumnInfo(name = "reference_no")
    val referenceNo: String = "",
    @ColumnInfo(name = "note")
    val note: String = "",
    @ColumnInfo(name = "cash_entry_id")
    val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id")
    val bankEntryId: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "payslip",
    indices = [
        Index("company_id"),
        Index("payroll_run_id"),
        Index("payroll_line_id"),
        Index("employee_id"),
        Index("month_key"),
        Index("is_deleted")
    ]
)
data class PayslipEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "payroll_run_id")
    val payrollRunId: String,
    @ColumnInfo(name = "payroll_line_id")
    val payrollLineId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_code")
    val employeeCode: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "department")
    val department: String = "General",
    @ColumnInfo(name = "role")
    val role: String = "",
    @ColumnInfo(name = "month_key")
    val monthKey: String,
    @ColumnInfo(name = "payslip_number")
    val payslipNumber: String,
    @ColumnInfo(name = "working_days")
    val workingDays: Int = 30,
    @ColumnInfo(name = "present_days_x10")
    val presentDaysX10: Int = 0,
    @ColumnInfo(name = "paid_leave_days_x10")
    val paidLeaveDaysX10: Int = 0,
    @ColumnInfo(name = "unpaid_leave_days_x10")
    val unpaidLeaveDaysX10: Int = 0,
    @ColumnInfo(name = "overtime_minutes")
    val overtimeMinutes: Int = 0,
    @ColumnInfo(name = "gross_earnings_paise")
    val grossEarningsPaise: Long = 0L,
    @ColumnInfo(name = "total_deductions_paise")
    val totalDeductionsPaise: Long = 0L,
    @ColumnInfo(name = "net_pay_paise")
    val netPayPaise: Long = 0L,
    @ColumnInfo(name = "earnings_json")
    val earningsJson: String = "[]",
    @ColumnInfo(name = "deductions_json")
    val deductionsJson: String = "[]",
    @ColumnInfo(name = "bank_name")
    val bankName: String = "",
    @ColumnInfo(name = "bank_account_masked")
    val bankAccountMasked: String = "",
    @ColumnInfo(name = "bank_ifsc")
    val bankIfsc: String = "",
    @ColumnInfo(name = "pan_number")
    val panNumber: String = "",
    @ColumnInfo(name = "payment_status")
    val paymentStatus: String = "UNPAID",
    @ColumnInfo(name = "payment_mode")
    val paymentMode: String = "",
    @ColumnInfo(name = "payment_date_ms")
    val paymentDateMs: Long = 0L,
    @ColumnInfo(name = "payment_reference")
    val paymentReference: String = "",
    @ColumnInfo(name = "pdf_file_path")
    val pdfFilePath: String = "",
    @ColumnInfo(name = "generated_at")
    val generatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)
