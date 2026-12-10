package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Step 6A Room Entities:
 * 1. employee
 * 2. employee_document
 * 3. salary_structure (versioned by effective_from_ms)
 * 4. attendance
 * 5. leave_type
 * 6. leave_balance
 * 7. leave_request
 * 8. holiday
 *
 * All money values are integer paise (Long) and day counts/quotas use integer tenths (days * 10)
 * so half-days and percentages never suffer from floating-point rounding drift.
 */

@Entity(
    tableName = "employee",
    indices = [
        Index("company_id"),
        Index("employee_code"),
        Index("department"),
        Index("status"),
        Index("salary_type"),
        Index("is_deleted")
    ]
)
data class EmployeeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "employee_code")
    val employeeCode: String,
    @ColumnInfo(name = "full_name")
    val fullName: String,
    @ColumnInfo(name = "photo_uri")
    val photoUri: String = "",
    @ColumnInfo(name = "phone")
    val phone: String = "",
    @ColumnInfo(name = "email")
    val email: String = "",
    @ColumnInfo(name = "address")
    val address: String = "",
    @ColumnInfo(name = "dob_ms")
    val dobMs: Long = 0L,
    @ColumnInfo(name = "gender")
    val gender: String = "",
    @ColumnInfo(name = "emergency_contact_name")
    val emergencyContactName: String = "",
    @ColumnInfo(name = "emergency_contact_phone")
    val emergencyContactPhone: String = "",
    // Job details
    @ColumnInfo(name = "department")
    val department: String = "General",
    @ColumnInfo(name = "role")
    val role: String = "",
    @ColumnInfo(name = "joining_date_ms")
    val joiningDateMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "probation_end_ms")
    val probationEndMs: Long = 0L,
    @ColumnInfo(name = "shift_timing")
    val shiftTiming: String = "09:30 AM - 06:30 PM",
    @ColumnInfo(name = "weekly_off_days_csv")
    val weeklyOffDaysCsv: String = "SUN",
    @ColumnInfo(name = "status")
    val status: String = "ACTIVE", // ACTIVE, INACTIVE
    // Current salary summary (synced with latest salary_structure)
    @ColumnInfo(name = "salary_type")
    val salaryType: String = "MONTHLY", // MONTHLY, DAILY, HOURLY, PIECE_RATE, COMMISSION
    @ColumnInfo(name = "basic_pay_paise")
    val basicPayPaise: Long = 0L,
    @ColumnInfo(name = "monthly_gross_paise")
    val monthlyGrossPaise: Long = 0L,
    @ColumnInfo(name = "monthly_net_paise")
    val monthlyNetPaise: Long = 0L,
    // Bank & payment
    @ColumnInfo(name = "bank_name")
    val bankName: String = "",
    @ColumnInfo(name = "bank_account_no")
    val bankAccountNo: String = "",
    @ColumnInfo(name = "bank_ifsc")
    val bankIfsc: String = "",
    @ColumnInfo(name = "upi_id")
    val upiId: String = "",
    @ColumnInfo(name = "default_payment_mode")
    val defaultPaymentMode: String = "BANK", // BANK, UPI, CASH, CHEQUE
    // Identity & Notes
    @ColumnInfo(name = "pan_number")
    val panNumber: String = "",
    @ColumnInfo(name = "aadhaar_number")
    val aadhaarNumber: String = "",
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
    tableName = "employee_document",
    indices = [
        Index("company_id"),
        Index("employee_id"),
        Index("doc_type"),
        Index("is_deleted")
    ]
)
data class EmployeeDocumentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "doc_type")
    val docType: String = "OTHER", // PAN, AADHAAR, ID_PROOF, OFFER_LETTER, OTHER
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "file_uri")
    val fileUri: String,
    @ColumnInfo(name = "mime_type")
    val mimeType: String = "image/jpeg",
    @ColumnInfo(name = "file_size_bytes")
    val fileSizeBytes: Long = 0L,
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
    tableName = "salary_structure",
    indices = [
        Index("company_id"),
        Index("employee_id"),
        Index("effective_from_ms"),
        Index("is_deleted")
    ]
)
data class SalaryStructureEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "effective_from_ms")
    val effectiveFromMs: Long,
    @ColumnInfo(name = "salary_type")
    val salaryType: String = "MONTHLY",
    @ColumnInfo(name = "basic_pay_paise")
    val basicPayPaise: Long = 0L,
    @ColumnInfo(name = "allowances_json")
    val allowancesJson: String = "[]",
    @ColumnInfo(name = "deductions_json")
    val deductionsJson: String = "[]",
    @ColumnInfo(name = "gross_pay_paise")
    val grossPayPaise: Long = 0L,
    @ColumnInfo(name = "total_deductions_paise")
    val totalDeductionsPaise: Long = 0L,
    @ColumnInfo(name = "net_pay_paise")
    val netPayPaise: Long = 0L,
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
    tableName = "attendance",
    indices = [
        Index("company_id"),
        Index("employee_id"),
        Index("date_key"),
        Index("month_key"),
        Index("status"),
        Index("is_deleted"),
        Index(value = ["company_id", "date_key", "is_deleted"], name = "idx_attendance_company_date"),
        Index(value = ["company_id", "month_key", "is_deleted"], name = "idx_attendance_company_month")
    ]
)
data class AttendanceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "attendance_date_ms")
    val attendanceDateMs: Long,
    @ColumnInfo(name = "date_key")
    val dateKey: Int, // YYYYMMDD e.g. 20261126
    @ColumnInfo(name = "month_key")
    val monthKey: String, // YYYY-MM e.g. "2026-11"
    @ColumnInfo(name = "status")
    val status: String, // PRESENT, ABSENT, HALF_DAY, PAID_LEAVE, UNPAID_LEAVE, HOLIDAY, WEEKLY_OFF, LATE
    @ColumnInfo(name = "leave_type_id")
    val leaveTypeId: String = "",
    @ColumnInfo(name = "check_in_time")
    val checkInTime: String = "",
    @ColumnInfo(name = "check_out_time")
    val checkOutTime: String = "",
    @ColumnInfo(name = "overtime_minutes")
    val overtimeMinutes: Int = 0,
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
    tableName = "leave_type",
    indices = [
        Index("company_id"),
        Index("is_active"),
        Index("is_deleted")
    ]
)
data class LeaveTypeEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "code")
    val code: String,
    @ColumnInfo(name = "yearly_quota_days_x10")
    val yearlyQuotaDaysX10: Int = 120, // 12.0 days
    @ColumnInfo(name = "is_paid")
    val isPaid: Boolean = true,
    @ColumnInfo(name = "is_system_default")
    val isSystemDefault: Boolean = false,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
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
    tableName = "leave_balance",
    indices = [
        Index("company_id"),
        Index("employee_id"),
        Index("leave_type_id"),
        Index("year_number"),
        Index("is_deleted")
    ]
)
data class LeaveBalanceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "leave_type_id")
    val leaveTypeId: String,
    @ColumnInfo(name = "year_number")
    val yearNumber: Int,
    @ColumnInfo(name = "allocated_days_x10")
    val allocatedDaysX10: Int = 0,
    @ColumnInfo(name = "used_days_x10")
    val usedDaysX10: Int = 0,
    @ColumnInfo(name = "carry_forward_days_x10")
    val carryForwardDaysX10: Int = 0,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "leave_request",
    indices = [
        Index("company_id"),
        Index("employee_id"),
        Index("leave_type_id"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class LeaveRequestEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "leave_type_id")
    val leaveTypeId: String,
    @ColumnInfo(name = "leave_type_name")
    val leaveTypeName: String,
    @ColumnInfo(name = "start_date_key")
    val startDateKey: Int,
    @ColumnInfo(name = "end_date_key")
    val endDateKey: Int,
    @ColumnInfo(name = "start_date_ms")
    val startDateMs: Long,
    @ColumnInfo(name = "end_date_ms")
    val endDateMs: Long,
    @ColumnInfo(name = "days_x10")
    val daysX10: Int,
    @ColumnInfo(name = "is_paid")
    val isPaid: Boolean = true,
    @ColumnInfo(name = "reason")
    val reason: String = "",
    @ColumnInfo(name = "status")
    val status: String = "APPROVED", // APPROVED, PENDING, REJECTED
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "holiday",
    indices = [
        Index("company_id"),
        Index("date_key"),
        Index("year_number"),
        Index("is_deleted")
    ]
)
data class HolidayEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "company_id")
    val companyId: String,
    @ColumnInfo(name = "holiday_date_ms")
    val holidayDateMs: Long,
    @ColumnInfo(name = "date_key")
    val dateKey: Int, // YYYYMMDD
    @ColumnInfo(name = "year_number")
    val yearNumber: Int,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "holiday_type")
    val holidayType: String = "PUBLIC", // PUBLIC, COMPANY, OPTIONAL
    @ColumnInfo(name = "notes")
    val notes: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false
)
