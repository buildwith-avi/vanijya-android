package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ============================================================================
// STEP 7B-2: INCOME-TAX SUPPORT DATA TABLES (ROOM v13, MIGRATION_12_13)
//   1. tax_setting
//   2. law_section_map
//   3. fixed_asset
//   4. asset_block
//   5. depreciation_entry
//   6. tds_entry
//   7. tcs_entry
//   8. tds_section
//   9. advance_tax_payment
//  10. tax_slab
//  11. tax_instalment_date
// All money columns are strictly integer paise (Long). All rates are basis
// points (Int, 100 bps = 1.00%). All statutory rules carry effective_from_ms
// and law_version tags so nothing is hardcoded in UI.
// ============================================================================

@Entity(
    tableName = "tax_setting",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("is_deleted")
    ]
)
data class TaxSettingEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String, // e.g., "FY 2025-26", "FY 2026-27"
    @ColumnInfo(name = "law_version") val lawVersion: String = "ITA_2025", // ITA_1961 | ITA_2025
    @ColumnInfo(name = "pan") val pan: String = "",
    @ColumnInfo(name = "constitution") val constitution: String = "INDIVIDUAL_PROPRIETOR", // INDIVIDUAL_PROPRIETOR | PARTNERSHIP_FIRM | LLP | COMPANY
    @ColumnInfo(name = "tax_regime") val taxRegime: String = "NEW", // NEW | OLD
    @ColumnInfo(name = "nature_of_business") val natureOfBusiness: String = "TRADING", // TRADING | MANUFACTURING | SERVICES | PROFESSIONAL | TRANSPORT
    @ColumnInfo(name = "presumptive_enabled") val presumptiveEnabled: Boolean = false,
    @ColumnInfo(name = "include_gst_in_turnover") val includeGstInTurnover: Boolean = false, // Shipped default documented in DECISIONS.md
    @ColumnInfo(name = "use_tax_depreciation_in_pnl") val useTaxDepreciationInPnl: Boolean = false, // false = Book depreciation, true = Tax depreciation
    @ColumnInfo(name = "challan_as_tax_expense") val challanAsTaxExpense: Boolean = false, // false = DRAWINGS (Proprietor/Partner), true = Tax Expense (Company/LLP)
    // Editable presumptive rates & thresholds (defaults shipped as data)
    @ColumnInfo(name = "presumptive_biz_digital_bps") val presumptiveBizDigitalBps: Int = 600, // 6.00%
    @ColumnInfo(name = "presumptive_biz_other_bps") val presumptiveBizOtherBps: Int = 800, // 8.00%
    @ColumnInfo(name = "presumptive_prof_bps") val presumptiveProfBps: Int = 5000, // 50.00%
    @ColumnInfo(name = "presumptive_biz_limit_standard_paise") val presumptiveBizLimitStandardPaise: Long = 2_000_000_000L, // ₹2 Cr
    @ColumnInfo(name = "presumptive_biz_limit_digital_paise") val presumptiveBizLimitDigitalPaise: Long = 3_000_000_000L, // ₹3 Cr
    @ColumnInfo(name = "presumptive_prof_limit_standard_paise") val presumptiveProfLimitStandardPaise: Long = 500_000_000L, // ₹50 Lakh
    @ColumnInfo(name = "presumptive_prof_limit_digital_paise") val presumptiveProfLimitDigitalPaise: Long = 750_000_000L, // ₹75 Lakh
    @ColumnInfo(name = "digital_cash_limit_bps") val digitalCashLimitBps: Int = 500, // 5.00% max cash receipts
    @ColumnInfo(name = "transport_heavy_per_ton_month_paise") val transportHeavyPerTonMonthPaise: Long = 100_000L, // ₹1,000 / ton / month
    @ColumnInfo(name = "transport_other_per_vehicle_month_paise") val transportOtherPerVehicleMonthPaise: Long = 750_000L, // ₹7,500 / vehicle / month
    @ColumnInfo(name = "transport_heavy_count") val transportHeavyCount: Int = 0,
    @ColumnInfo(name = "transport_heavy_tonnage_total") val transportHeavyTonnageTotal: Int = 0,
    @ColumnInfo(name = "transport_other_count") val transportOtherCount: Int = 0,
    @ColumnInfo(name = "transport_months_operated") val transportMonthsOperated: Int = 12,
    // Editable Tax Audit & Books-of-Account thresholds
    @ColumnInfo(name = "tax_audit_turnover_limit_paise") val taxAuditTurnoverLimitPaise: Long = 1_000_000_000L, // ₹1 Cr
    @ColumnInfo(name = "tax_audit_digital_limit_paise") val taxAuditDigitalLimitPaise: Long = 10_000_000_000L, // ₹10 Cr (when cash <= 5%)
    @ColumnInfo(name = "tax_audit_prof_limit_paise") val taxAuditProfLimitPaise: Long = 500_000_000L, // ₹50 Lakh
    @ColumnInfo(name = "books_turnover_limit_paise") val booksTurnoverLimitPaise: Long = 250_000_000L, // ₹25 Lakh (Ind/HUF)
    @ColumnInfo(name = "books_income_limit_paise") val booksIncomeLimitPaise: Long = 25_000_000L, // ₹2.5 Lakh (Ind/HUF)
    // Depreciation & Cess / Rebate editable data
    @ColumnInfo(name = "depreciation_half_year_days") val depreciationHalfYearDays: Int = 180,
    @ColumnInfo(name = "cess_bps") val cessBps: Int = 400, // 4% Health & Education Cess
    @ColumnInfo(name = "rebate_limit_new_paise") val rebateLimitNewPaise: Long = 120_000_000L, // ₹12 Lakh (FY 25-26+ New Regime Ind)
    @ColumnInfo(name = "rebate_limit_old_paise") val rebateLimitOldPaise: Long = 50_000_000L, // ₹5 Lakh (Old Regime Ind)
    @ColumnInfo(name = "surcharge_rules_json") val surchargeRulesJson: String = "",
    @ColumnInfo(name = "gst_reco_notes") val gstRecoNotes: String = "",
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long = 0L,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "law_section_map",
    indices = [
        Index("company_id"),
        Index("concept_key"),
        Index("category"),
        Index("is_deleted")
    ]
)
data class LawSectionMapEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "concept_key") val conceptKey: String, // e.g., PRESUMPTIVE_BUSINESS, DEPRECIATION, TAX_AUDIT
    @ColumnInfo(name = "concept_title") val conceptTitle: String,
    @ColumnInfo(name = "section_1961") val section1961: String, // e.g., "Section 44AD"
    @ColumnInfo(name = "section_2025") val section2025: String, // e.g., "Section 58"
    @ColumnInfo(name = "category") val category: String = "GENERAL", // PRESUMPTIVE | DEPRECIATION | AUDIT | TDS_TCS | ADVANCE_TAX | REGIME
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long = 0L,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "asset_block",
    indices = [
        Index("company_id"),
        Index("code"),
        Index("is_deleted")
    ]
)
data class AssetBlockEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "code") val code: String, // e.g., COMPUTERS, FURNITURE, PLANT_MACHINERY, VEHICLES, BUILDINGS, INTANGIBLES
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "tax_rate_bps") val taxRateBps: Int, // e.g., 4000 = 40%, 1500 = 15%, 1000 = 10%
    @ColumnInfo(name = "book_rate_bps") val bookRateBps: Int, // Editable book rate
    @ColumnInfo(name = "default_method") val defaultMethod: String = "WDV", // WDV | SLM
    @ColumnInfo(name = "half_year_days") val halfYearDays: Int = 180,
    @ColumnInfo(name = "law_version") val lawVersion: String = "ITA_2025",
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long = 0L,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "fixed_asset",
    indices = [
        Index("company_id"),
        Index("block_id"),
        Index("put_to_use_date_ms"),
        Index("is_disposed"),
        Index("is_deleted")
    ]
)
data class FixedAssetEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "block_id") val blockId: String,
    @ColumnInfo(name = "block_name") val blockName: String,
    @ColumnInfo(name = "purchase_date_ms") val purchaseDateMs: Long,
    @ColumnInfo(name = "put_to_use_date_ms") val putToUseDateMs: Long,
    @ColumnInfo(name = "cost_paise") val costPaise: Long,
    @ColumnInfo(name = "vendor_party_id") val vendorPartyId: String = "",
    @ColumnInfo(name = "vendor_name") val vendorName: String = "",
    @ColumnInfo(name = "bill_txn_id") val billTxnId: String = "",
    @ColumnInfo(name = "bill_number") val billNumber: String = "",
    @ColumnInfo(name = "depreciation_method") val depreciationMethod: String = "WDV", // WDV | SLM
    @ColumnInfo(name = "book_rate_bps") val bookRateBps: Int = 1500,
    @ColumnInfo(name = "tax_rate_bps") val taxRateBps: Int = 1500,
    @ColumnInfo(name = "residual_value_paise") val residualValuePaise: Long = 0L,
    @ColumnInfo(name = "location") val location: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "is_disposed") val isDisposed: Boolean = false,
    @ColumnInfo(name = "disposal_date_ms") val disposalDateMs: Long = 0L,
    @ColumnInfo(name = "disposal_value_paise") val disposalValuePaise: Long = 0L,
    @ColumnInfo(name = "disposal_gain_loss_paise") val disposalGainLossPaise: Long = 0L,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "depreciation_entry",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("block_id"),
        Index("is_deleted")
    ]
)
data class DepreciationEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String,
    @ColumnInfo(name = "block_id") val blockId: String,
    @ColumnInfo(name = "block_name") val blockName: String,
    @ColumnInfo(name = "tax_rate_bps") val taxRateBps: Int = 1500,
    @ColumnInfo(name = "opening_wdv_paise") val openingWdvPaise: Long = 0L,
    @ColumnInfo(name = "additions_gte_180_paise") val additionsGte180Paise: Long = 0L,
    @ColumnInfo(name = "additions_lt_180_paise") val additionsLt180Paise: Long = 0L,
    @ColumnInfo(name = "disposals_paise") val disposalsPaise: Long = 0L,
    @ColumnInfo(name = "tax_depreciation_paise") val taxDepreciationPaise: Long = 0L,
    @ColumnInfo(name = "book_depreciation_paise") val bookDepreciationPaise: Long = 0L,
    @ColumnInfo(name = "closing_wdv_paise") val closingWdvPaise: Long = 0L,
    @ColumnInfo(name = "is_manual_override") val isManualOverride: Boolean = false,
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "tds_section",
    indices = [
        Index("company_id"),
        Index("code"),
        Index("is_tcs"),
        Index("is_deleted")
    ]
)
data class TdsSectionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "code") val code: String, // e.g., 194C, 194J, 194I_RENT, 194H, 194Q, 192, 206C_1H
    @ColumnInfo(name = "section_1961") val section1961: String, // e.g., "194C"
    @ColumnInfo(name = "section_2025") val section2025: String, // e.g., "393 (Contractors)"
    @ColumnInfo(name = "nature") val nature: String,
    @ColumnInfo(name = "rate_individual_bps") val rateIndividualBps: Int, // e.g., 100 = 1%
    @ColumnInfo(name = "rate_company_bps") val rateCompanyBps: Int, // e.g., 200 = 2%
    @ColumnInfo(name = "no_pan_rate_bps") val noPanRateBps: Int = 2000, // 20%
    @ColumnInfo(name = "single_threshold_paise") val singleThresholdPaise: Long = 0L,
    @ColumnInfo(name = "annual_threshold_paise") val annualThresholdPaise: Long = 0L,
    @ColumnInfo(name = "keywords_csv") val keywordsCsv: String = "",
    @ColumnInfo(name = "is_tcs") val isTcs: Boolean = false,
    @ColumnInfo(name = "law_version") val lawVersion: String = "ITA_2025",
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long = 0L,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "tds_entry",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("direction"),
        Index("party_id"),
        Index("section_code"),
        Index("is_deleted")
    ]
)
data class TdsEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String,
    @ColumnInfo(name = "direction") val direction: String, // RECEIVABLE | PAYABLE
    @ColumnInfo(name = "party_id") val partyId: String = "",
    @ColumnInfo(name = "party_name") val partyName: String,
    @ColumnInfo(name = "party_pan") val partyPan: String = "",
    @ColumnInfo(name = "section_code") val sectionCode: String,
    @ColumnInfo(name = "section_label") val sectionLabel: String = "",
    @ColumnInfo(name = "entry_date_ms") val entryDateMs: Long,
    @ColumnInfo(name = "gross_amount_paise") val grossAmountPaise: Long,
    @ColumnInfo(name = "rate_bps") val rateBps: Int = 0,
    @ColumnInfo(name = "tds_amount_paise") val tdsAmountPaise: Long,
    @ColumnInfo(name = "certificate_or_challan_no") val certificateOrChallanNo: String = "",
    @ColumnInfo(name = "deposit_date_ms") val depositDateMs: Long = 0L,
    @ColumnInfo(name = "bsr_code") val bsrCode: String = "",
    @ColumnInfo(name = "source_txn_id") val sourceTxnId: String = "",
    @ColumnInfo(name = "source_expense_id") val sourceExpenseId: String = "",
    @ColumnInfo(name = "form26as_ais_amount_paise") val form26asAisAmountPaise: Long = -1L, // -1L = not yet entered by user
    @ColumnInfo(name = "status") val status: String = "PENDING", // PENDING | DEPOSITED | VERIFIED
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "tcs_entry",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("direction"),
        Index("party_id"),
        Index("is_deleted")
    ]
)
data class TcsEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String,
    @ColumnInfo(name = "direction") val direction: String, // COLLECTED (Payable to Govt) | PAID (Receivable Credit)
    @ColumnInfo(name = "party_id") val partyId: String = "",
    @ColumnInfo(name = "party_name") val partyName: String,
    @ColumnInfo(name = "party_pan") val partyPan: String = "",
    @ColumnInfo(name = "section_code") val sectionCode: String,
    @ColumnInfo(name = "section_label") val sectionLabel: String = "",
    @ColumnInfo(name = "entry_date_ms") val entryDateMs: Long,
    @ColumnInfo(name = "gross_amount_paise") val grossAmountPaise: Long,
    @ColumnInfo(name = "rate_bps") val rateBps: Int = 0,
    @ColumnInfo(name = "tcs_amount_paise") val tcsAmountPaise: Long,
    @ColumnInfo(name = "challan_or_cert_no") val challanOrCertNo: String = "",
    @ColumnInfo(name = "deposit_date_ms") val depositDateMs: Long = 0L,
    @ColumnInfo(name = "form26as_ais_amount_paise") val form26asAisAmountPaise: Long = -1L,
    @ColumnInfo(name = "status") val status: String = "PENDING",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "advance_tax_payment",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("payment_date_ms"),
        Index("is_deleted")
    ]
)
data class AdvanceTaxPaymentEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String,
    @ColumnInfo(name = "instalment_label") val instalmentLabel: String = "Instalment 1",
    @ColumnInfo(name = "payment_date_ms") val paymentDateMs: Long,
    @ColumnInfo(name = "amount_paise") val amountPaise: Long,
    @ColumnInfo(name = "bsr_code") val bsrCode: String = "",
    @ColumnInfo(name = "challan_serial_no") val challanSerialNo: String = "",
    @ColumnInfo(name = "payment_mode") val paymentMode: String = "BANK", // BANK | CASH
    @ColumnInfo(name = "bank_account_id") val bankAccountId: String = "",
    @ColumnInfo(name = "bank_account_name") val bankAccountName: String = "",
    @ColumnInfo(name = "posting_type") val postingType: String = "DRAWINGS", // DRAWINGS | TAX_EXPENSE
    @ColumnInfo(name = "capital_entry_id") val capitalEntryId: String = "",
    @ColumnInfo(name = "expense_id") val expenseId: String = "",
    @ColumnInfo(name = "cash_entry_id") val cashEntryId: String = "",
    @ColumnInfo(name = "bank_entry_id") val bankEntryId: String = "",
    @ColumnInfo(name = "note") val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "tax_slab",
    indices = [
        Index("company_id"),
        Index("fy_code"),
        Index("regime"),
        Index("constitution"),
        Index("is_deleted")
    ]
)
data class TaxSlabEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "fy_code") val fyCode: String, // e.g. "DEFAULT_2025_26", "DEFAULT_2026_27", or specific "FY 2026-27"
    @ColumnInfo(name = "law_version") val lawVersion: String = "ITA_2025",
    @ColumnInfo(name = "constitution") val constitution: String = "INDIVIDUAL_PROPRIETOR",
    @ColumnInfo(name = "regime") val regime: String = "NEW", // NEW | OLD
    @ColumnInfo(name = "slab_order") val slabOrder: Int,
    @ColumnInfo(name = "from_paise") val fromPaise: Long,
    @ColumnInfo(name = "to_paise") val toPaise: Long, // -1L = No upper limit
    @ColumnInfo(name = "rate_bps") val rateBps: Int, // e.g., 0, 500, 1000, 1500, 2000, 2500, 3000
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long = 0L,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)

@Entity(
    tableName = "tax_instalment_date",
    indices = [
        Index("company_id"),
        Index("scheme_type"),
        Index("instalment_order"),
        Index("is_deleted")
    ]
)
data class TaxInstalmentDateEntity(
    @PrimaryKey
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "company_id") val companyId: String,
    @ColumnInfo(name = "law_version") val lawVersion: String = "ITA_2025",
    @ColumnInfo(name = "scheme_type") val schemeType: String = "STANDARD", // STANDARD | PRESUMPTIVE
    @ColumnInfo(name = "instalment_order") val instalmentOrder: Int,
    @ColumnInfo(name = "label") val label: String, // e.g. "Q1 (15 Jun)", "Presumptive (15 Mar)"
    @ColumnInfo(name = "due_month") val dueMonth: Int, // 1..12 (e.g., 6, 9, 12, 3)
    @ColumnInfo(name = "due_day") val dueDay: Int, // e.g., 15
    @ColumnInfo(name = "due_year_offset") val dueYearOffset: Int, // 0 = FY start yr, 1 = FY end yr (Jan-Mar)
    @ColumnInfo(name = "cumulative_pct_bps") val cumulativePctBps: Int, // 1500, 4500, 7500, 10000
    @ColumnInfo(name = "effective_from_ms") val effectiveFromMs: Long = 0L,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "is_deleted") val isDeleted: Boolean = false
)
