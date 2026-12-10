package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ============================================================================
// STEP 7A-2: FILING CALENDAR DUE DATES, E-INVOICE, E-WAY BILL & GSTR-2B TABLES
// All monetary values are strictly integer paise (Long).
// All due dates, thresholds, schema versions and matching tolerances are
// editable data stored locally (100% offline, backup-ready).
// ============================================================================

@Entity(
    tableName = "gst_due_date",
    indices = [
        Index("company_id"),
        Index("return_type"),
        Index("filing_frequency"),
        Index("state_group"),
        Index("is_deleted")
    ]
)
data class GstDueDateEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "return_type") val returnType: String, // GSTR1, GSTR3B, IFF, CMP08, GSTR9
    @ColumnInfo(name = "filing_frequency") val filingFrequency: String, // MONTHLY, QUARTERLY_QRMP, ANNUAL
    @ColumnInfo(name = "state_group") val stateGroup: String = "ALL", // ALL, GROUP_1, GROUP_2
    @ColumnInfo(name = "due_day") val dueDay: Int = 20,
    @ColumnInfo(name = "due_month_offset") val dueMonthOffset: Int = 1, // +1 = following month after period end
    @ColumnInfo(name = "annual_due_month") val annualDueMonth: Int = 12, // 1..12 (Dec 31 for GSTR-9)
    @ColumnInfo(name = "annual_due_day") val annualDueDay: Int = 31,
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long = 0L,
    @ColumnInfo(name = "notes") val notes: String = "Verify due dates on the portal",
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "einvoice_info",
    indices = [
        Index("company_id"),
        Index("txn_id"),
        Index("status"),
        Index("irn"),
        Index("is_deleted")
    ]
)
data class EinvoiceInfoEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "txn_id") val txnId: String,
    @ColumnInfo(name = "doc_number") val docNumber: String = "",
    @ColumnInfo(name = "status") val status: String = "NOT_GENERATED", // NOT_GENERATED, JSON_EXPORTED, IRN_ADDED
    @ColumnInfo(name = "irn") val irn: String = "",
    @ColumnInfo(name = "ack_no") val ackNo: String = "",
    @ColumnInfo(name = "ack_date_ms") val ackDateMs: Long = 0L,
    @ColumnInfo(name = "signed_qr_text") val signedQrText: String = "",
    @ColumnInfo(name = "schema_version") val schemaVersion: String = "1.1",
    @ColumnInfo(name = "last_json_file_name") val lastJsonFileName: String = "",
    @ColumnInfo(name = "json_exported_at_ms") val jsonExportedAtMs: Long = 0L,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "eway_info",
    indices = [
        Index("company_id"),
        Index("txn_id"),
        Index("eway_bill_no"),
        Index("valid_until_ms"),
        Index("is_deleted")
    ]
)
data class EwayInfoEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "txn_id") val txnId: String,
    @ColumnInfo(name = "doc_number") val docNumber: String = "",
    @ColumnInfo(name = "eway_bill_no") val ewayBillNo: String = "",
    @ColumnInfo(name = "eway_bill_date_ms") val ewayBillDateMs: Long = 0L,
    @ColumnInfo(name = "valid_until_ms") val validUntilMs: Long = 0L,
    @ColumnInfo(name = "transporter_name") val transporterName: String = "",
    @ColumnInfo(name = "transporter_id") val transporterId: String = "",
    @ColumnInfo(name = "vehicle_no") val vehicleNo: String = "",
    @ColumnInfo(name = "transport_mode") val transportMode: String = "ROAD", // ROAD, RAIL, AIR, SHIP
    @ColumnInfo(name = "distance_km") val distanceKm: Int = 0,
    @ColumnInfo(name = "from_place") val fromPlace: String = "",
    @ColumnInfo(name = "from_pincode") val fromPincode: String = "",
    @ColumnInfo(name = "from_state_code") val fromStateCode: String = "",
    @ColumnInfo(name = "to_place") val toPlace: String = "",
    @ColumnInfo(name = "to_pincode") val toPincode: String = "",
    @ColumnInfo(name = "to_state_code") val toStateCode: String = "",
    @ColumnInfo(name = "supply_type") val supplyType: String = "O", // O = Outward, I = Inward
    @ColumnInfo(name = "sub_supply_type") val subSupplyType: String = "1", // 1 = Supply, 4 = Job Work, 8 = Others
    @ColumnInfo(name = "schema_version") val schemaVersion: String = "1.0.0421",
    @ColumnInfo(name = "last_json_file_name") val lastJsonFileName: String = "",
    @ColumnInfo(name = "json_exported_at_ms") val jsonExportedAtMs: Long = 0L,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "gstr2b_import",
    indices = [
        Index("company_id"),
        Index("period_key"),
        Index("imported_at_ms"),
        Index("is_deleted")
    ]
)
data class Gstr2bImportEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "period_key") val periodKey: String,
    @ColumnInfo(name = "period_label") val periodLabel: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "file_format") val fileFormat: String = "JSON", // JSON, XLSX, CSV
    @ColumnInfo(name = "imported_at_ms") val importedAtMs: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "total_rows") val totalRows: Int = 0,
    @ColumnInfo(name = "matched_count") val matchedCount: Int = 0,
    @ColumnInfo(name = "mismatch_count") val mismatchCount: Int = 0,
    @ColumnInfo(name = "portal_only_count") val portalOnlyCount: Int = 0,
    @ColumnInfo(name = "books_only_count") val booksOnlyCount: Int = 0,
    @ColumnInfo(name = "portal_itc_paise") val portalItcPaise: Long = 0L,
    @ColumnInfo(name = "books_itc_paise") val booksItcPaise: Long = 0L,
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "gstr2b_row",
    indices = [
        Index("company_id"),
        Index("import_id"),
        Index("period_key"),
        Index("match_status"),
        Index("matched_txn_id"),
        Index("supplier_gstin"),
        Index("is_deleted")
    ]
)
data class Gstr2bRowEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "import_id") val importId: String,
    @ColumnInfo(name = "period_key") val periodKey: String,
    @ColumnInfo(name = "supplier_gstin") val supplierGstin: String = "",
    @ColumnInfo(name = "supplier_name") val supplierName: String = "",
    @ColumnInfo(name = "invoice_number") val invoiceNumber: String = "",
    @ColumnInfo(name = "normalized_invoice_no") val normalizedInvoiceNo: String = "",
    @ColumnInfo(name = "invoice_date_ms") val invoiceDateMs: Long = 0L,
    @ColumnInfo(name = "invoice_type") val invoiceType: String = "B2B", // B2B, CDNR
    @ColumnInfo(name = "pos_state_code") val posStateCode: String = "",
    @ColumnInfo(name = "is_reverse_charge") val isReverseCharge: Boolean = false,
    @ColumnInfo(name = "taxable_paise") val taxablePaise: Long = 0L,
    @ColumnInfo(name = "igst_paise") val igstPaise: Long = 0L,
    @ColumnInfo(name = "cgst_paise") val cgstPaise: Long = 0L,
    @ColumnInfo(name = "sgst_paise") val sgstPaise: Long = 0L,
    @ColumnInfo(name = "cess_paise") val cessPaise: Long = 0L,
    @ColumnInfo(name = "itc_available_flag") val itcAvailableFlag: String = "Y", // Y / N
    @ColumnInfo(name = "match_status") val matchStatus: String = "PORTAL_ONLY", // MATCHED, MISMATCH, PORTAL_ONLY, BOOKS_ONLY
    @ColumnInfo(name = "matched_txn_id") val matchedTxnId: String = "",
    @ColumnInfo(name = "books_taxable_paise") val booksTaxablePaise: Long = 0L,
    @ColumnInfo(name = "books_igst_paise") val booksIgstPaise: Long = 0L,
    @ColumnInfo(name = "books_cgst_paise") val booksCgstPaise: Long = 0L,
    @ColumnInfo(name = "books_sgst_paise") val booksSgstPaise: Long = 0L,
    @ColumnInfo(name = "books_cess_paise") val booksCessPaise: Long = 0L,
    @ColumnInfo(name = "taxable_diff_paise") val taxableDiffPaise: Long = 0L,
    @ColumnInfo(name = "tax_diff_paise") val taxDiffPaise: Long = 0L,
    @ColumnInfo(name = "action_taken") val actionTaken: String = "NONE", // NONE, ACCEPTED_PORTAL, MARKED_ELIGIBLE, MARKED_INELIGIBLE
    @ColumnInfo(name = "itc_eligible") val itcEligible: Boolean = true,
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
) {
    val portalTaxTotalPaise: Long get() = igstPaise + cgstPaise + sgstPaise + cessPaise
    val booksTaxTotalPaise: Long get() = booksIgstPaise + booksCgstPaise + booksSgstPaise + booksCessPaise
}
