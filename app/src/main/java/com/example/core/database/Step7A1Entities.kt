package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ============================================================================
// STEP 7A-1: GST SETTINGS, RETURN SNAPSHOTS & EXPORT HISTORY TABLES
// All monetary values are integer paise (Long) — never floating point.
// All tax rates, thresholds, due dates, HSN digit rules, set-off order and
// export schema versions are stored as editable data with effective_from_ms.
// ============================================================================

@Entity(
    tableName = "gst_setting",
    indices = [
        Index("company_id"),
        Index("effective_from_ms"),
        Index("is_active"),
        Index("is_deleted")
    ]
)
data class GstSettingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long,
    @ColumnInfo(name = "registration_type") val registrationType: String = "REGULAR", // REGULAR, COMPOSITION, UNREGISTERED
    @ColumnInfo(name = "gstin") val gstin: String = "",
    @ColumnInfo(name = "state_code") val stateCode: String = "27",
    @ColumnInfo(name = "state_name") val stateName: String = "Maharashtra",
    @ColumnInfo(name = "pan") val pan: String = "",
    @ColumnInfo(name = "filing_frequency") val filingFrequency: String = "MONTHLY", // MONTHLY, QUARTERLY_QRMP
    @ColumnInfo(name = "turnover_bracket") val turnoverBracket: String = "UP_TO_5CR", // UP_TO_5CR, ABOVE_5CR
    @ColumnInfo(name = "hsn_digits_up_to_5cr") val hsnDigitsUpTo5Cr: Int = 4,
    @ColumnInfo(name = "hsn_digits_above_5cr") val hsnDigitsAbove5Cr: Int = 6,
    @ColumnInfo(name = "hsn_mandatory_b2c") val hsnMandatoryB2c: Boolean = false,
    @ColumnInfo(name = "composition_rate_bps") val compositionRateBps: Int = 100, // 1.00% default; editable
    @ColumnInfo(name = "b2cl_threshold_paise") val b2clThresholdPaise: Long = 2_50_000_00L, // ₹2,50,000 editable
    @ColumnInfo(name = "e_invoice_applicable") val eInvoiceApplicable: Boolean = false,
    @ColumnInfo(name = "reverse_charge_default") val reverseChargeDefault: Boolean = false,
    @ColumnInfo(name = "fy_start_month") val fyStartMonth: Int = 4,
    @ColumnInfo(name = "gstr1_monthly_due_day") val gstr1MonthlyDueDay: Int = 11,
    @ColumnInfo(name = "gstr1_quarterly_due_day") val gstr1QuarterlyDueDay: Int = 13,
    @ColumnInfo(name = "gstr3b_monthly_due_day") val gstr3bMonthlyDueDay: Int = 20,
    @ColumnInfo(name = "gstr3b_quarterly_due_day") val gstr3bQuarterlyDueDay: Int = 22,
    @ColumnInfo(name = "cmp08_due_day") val cmp08DueDay: Int = 18,
    @ColumnInfo(name = "set_off_order") val setOffOrder: String = "IGST_CGST_SGST", // IGST_CGST_SGST, IGST_SGST_CGST
    @ColumnInfo(name = "gstr1_schema_version") val gstr1SchemaVersion: String = "GSTR1-v3.2",
    @ColumnInfo(name = "gstr3b_schema_version") val gstr3bSchemaVersion: String = "GSTR3B-v1.1",
    @ColumnInfo(name = "eway_threshold_paise") val ewayThresholdPaise: Long = 50_000_00L, // ₹50,000 editable
    @ColumnInfo(name = "state_group") val stateGroup: String = "GROUP_1", // GROUP_1 (22nd), GROUP_2 (24th) for QRMP GSTR-3B
    @ColumnInfo(name = "use_iff_for_qrmp") val useIffForQrmp: Boolean = true,
    @ColumnInfo(name = "einvoice_schema_version") val einvoiceSchemaVersion: String = "1.1",
    @ColumnInfo(name = "eway_schema_version") val ewaySchemaVersion: String = "1.0.0421",
    @ColumnInfo(name = "gstr2b_date_window_days") val gstr2bDateWindowDays: Int = 7,
    @ColumnInfo(name = "gstr2b_amount_tolerance_paise") val gstr2bAmountTolerancePaise: Long = 500L, // ₹5 editable
    @ColumnInfo(name = "notes") val notes: String = "Verify with current GST rules or your CA",
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "gst_return_snapshot",
    indices = [
        Index("company_id"),
        Index("period_key"),
        Index("return_type"),
        Index("status"),
        Index("is_deleted")
    ]
)
data class GstReturnSnapshotEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "period_key") val periodKey: String, // e.g. "2026-11" or "2026-27-Q3"
    @ColumnInfo(name = "period_label") val periodLabel: String, // e.g. "Nov 2026" or "Q3 FY 2026-27"
    @ColumnInfo(name = "return_type") val returnType: String, // GSTR1, GSTR3B, IFF, CMP08, GSTR9
    @ColumnInfo(name = "status") val status: String = "DRAFT", // DRAFT, FILED
    @ColumnInfo(name = "arn") val arn: String = "",
    @ColumnInfo(name = "filed_date_ms") val filedDateMs: Long = 0L,
    @ColumnInfo(name = "taxable_total_paise") val taxableTotalPaise: Long = 0L,
    @ColumnInfo(name = "cgst_total_paise") val cgstTotalPaise: Long = 0L,
    @ColumnInfo(name = "sgst_total_paise") val sgstTotalPaise: Long = 0L,
    @ColumnInfo(name = "igst_total_paise") val igstTotalPaise: Long = 0L,
    @ColumnInfo(name = "cess_total_paise") val cessTotalPaise: Long = 0L,
    @ColumnInfo(name = "itc_total_paise") val itcTotalPaise: Long = 0L,
    @ColumnInfo(name = "net_cash_payable_paise") val netCashPayablePaise: Long = 0L,
    @ColumnInfo(name = "doc_count") val docCount: Int = 0,
    @ColumnInfo(name = "doc_fingerprint") val docFingerprint: String = "",
    @ColumnInfo(name = "itc_igst_paise") val itcIgstPaise: Long = 0L,
    @ColumnInfo(name = "itc_cgst_paise") val itcCgstPaise: Long = 0L,
    @ColumnInfo(name = "itc_sgst_paise") val itcSgstPaise: Long = 0L,
    @ColumnInfo(name = "itc_cess_paise") val itcCessPaise: Long = 0L,
    @ColumnInfo(name = "doc_snapshots_json") val docSnapshotsJson: String = "[]",
    @ColumnInfo(name = "summary_json") val summaryJson: String = "{}",
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "gst_export_log",
    indices = [
        Index("company_id"),
        Index("period_key"),
        Index("return_type"),
        Index("exported_at"),
        Index("is_deleted")
    ]
)
data class GstExportLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "period_key") val periodKey: String,
    @ColumnInfo(name = "period_label") val periodLabel: String,
    @ColumnInfo(name = "return_type") val returnType: String, // GSTR1, GSTR3B, HSN_SUMMARY, REGISTER, CMP08
    @ColumnInfo(name = "export_format") val exportFormat: String, // JSON, XLSX, CSV, PDF
    @ColumnInfo(name = "schema_version") val schemaVersion: String = "",
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "file_uri") val fileUri: String = "",
    @ColumnInfo(name = "record_count") val recordCount: Int = 0,
    @ColumnInfo(name = "error_count") val errorCount: Int = 0,
    @ColumnInfo(name = "warning_count") val warningCount: Int = 0,
    @ColumnInfo(name = "exported_anyway") val exportedAnyway: Boolean = false,
    @ColumnInfo(name = "exported_at") val exportedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)
