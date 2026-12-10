package com.example.core.model

import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AssetBlockEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.DepreciationEntryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TaxInstalmentDateEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TaxSlabEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TdsSectionEntity
import com.example.core.database.TxnEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// STEP 7B-2: INCOME-TAX SUPPORT DATA ENGINES (PURE KOTLIN, EXACT PAISE)
//   - Rules are DATA, NOT CODE (editable Room tables with effective_from_ms &
//     law_version tags). Every tax screen & PDF shows:
//     "Verify with the current law or your CA".
//   - Law versions NEVER mix in one report:
//     * Income-tax Act, 1961 -> up to FY 2025-26 ("FY 2025-26, AY 2026-27")
//     * Income-tax Act, 2025 -> from 1 Apr 2026 ("Tax Year 2026-27")
//   - Strictly integer paise (Long); zero floating-point money; 100% offline.
// ============================================================================

object Step7B2Constants {
    const val LAW_1961 = "ITA_1961"
    const val LAW_2025 = "ITA_2025"

    const val TAX_DISCLAIMER_NOTE = "Verify with the current law or your CA"

    // Constitutions
    const val CONST_INDIVIDUAL = "INDIVIDUAL_PROPRIETOR"
    const val CONST_PARTNERSHIP = "PARTNERSHIP_FIRM"
    const val CONST_LLP = "LLP"
    const val CONST_COMPANY = "COMPANY"

    val constitutionOptions = listOf(
        CONST_INDIVIDUAL to "Individual / Proprietor",
        CONST_PARTNERSHIP to "Partnership Firm",
        CONST_LLP to "LLP",
        CONST_COMPANY to "Private / Public Company"
    )

    // Tax Regimes
    const val REGIME_NEW = "NEW"
    const val REGIME_OLD = "OLD"

    // Nature of Business
    const val NATURE_TRADING = "TRADING"
    const val NATURE_MANUFACTURING = "MANUFACTURING"
    const val NATURE_SERVICES = "SERVICES"
    const val NATURE_PROFESSIONAL = "PROFESSIONAL"
    const val NATURE_TRANSPORT = "TRANSPORT"

    val natureOfBusinessOptions = listOf(
        NATURE_TRADING to "Trading / Retail / Wholesale",
        NATURE_MANUFACTURING to "Manufacturing",
        NATURE_SERVICES to "General Services",
        NATURE_PROFESSIONAL to "Specified Profession (44ADA / Sec 58)",
        NATURE_TRANSPORT to "Goods Carriage / Transport (44AE / Sec 58)"
    )

    // Law Section Map Concept Keys
    const val CONCEPT_PRESUMPTIVE_BUSINESS = "PRESUMPTIVE_BUSINESS"
    const val CONCEPT_PRESUMPTIVE_PROFESSION = "PRESUMPTIVE_PROFESSION"
    const val CONCEPT_PRESUMPTIVE_TRANSPORT = "PRESUMPTIVE_TRANSPORT"
    const val CONCEPT_DEPRECIATION = "DEPRECIATION"
    const val CONCEPT_BOOKS_OF_ACCOUNT = "BOOKS_OF_ACCOUNT"
    const val CONCEPT_TAX_AUDIT = "TAX_AUDIT"
    const val CONCEPT_TDS_SALARY = "TDS_SALARY"
    const val CONCEPT_TDS_GENERAL = "TDS_GENERAL"
    const val CONCEPT_TCS_GENERAL = "TCS_GENERAL"
    const val CONCEPT_ADVANCE_TAX = "ADVANCE_TAX"
    const val CONCEPT_ADVANCE_TAX_INTEREST = "ADVANCE_TAX_INTEREST"
    const val CONCEPT_NEW_REGIME = "NEW_TAX_REGIME"
    const val CONCEPT_REBATE = "REBATE_RESIDENT"
    const val CONCEPT_ITR_FORMS = "ITR_FORMS"

    // TDS / TCS Directions & Statuses
    const val TDS_RECEIVABLE = "RECEIVABLE"
    const val TDS_PAYABLE = "PAYABLE"
    const val TCS_COLLECTED = "COLLECTED"
    const val TCS_PAID = "PAID"

    const val POSTING_DRAWINGS = "DRAWINGS"
    const val POSTING_TAX_EXPENSE = "TAX_EXPENSE"

    const val SCHEME_STANDARD = "STANDARD"
    const val SCHEME_PRESUMPTIVE = "PRESUMPTIVE"

    private fun epochFor(year: Int, month1Based: Int, day: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    val EFF_APR_2025_MS: Long = epochFor(2025, 4, 1)
    val EFF_APR_2026_MS: Long = epochFor(2026, 4, 1)

    fun defaultTaxSetting(
        companyId: String,
        fyCode: String,
        pan: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): TaxSettingEntity {
        val lawVersion = TaxLawVersionResolver.resolveLawVersion(fyCode)
        val effMs = if (lawVersion == LAW_2025) EFF_APR_2026_MS else EFF_APR_2025_MS
        return TaxSettingEntity(
            id = "taxset_${companyId}_${fyCode.replace(" ", "_")}",
            companyId = companyId,
            fyCode = fyCode,
            lawVersion = lawVersion,
            pan = pan.trim().uppercase(Locale.ENGLISH),
            constitution = CONST_INDIVIDUAL,
            taxRegime = REGIME_NEW,
            natureOfBusiness = NATURE_TRADING,
            presumptiveEnabled = false,
            includeGstInTurnover = false, // Shipped default documented in DECISIONS.md
            useTaxDepreciationInPnl = false,
            challanAsTaxExpense = false,
            effectiveFromMs = effMs,
            createdAt = nowMs,
            updatedAt = nowMs
        )
    }

    fun resolveTaxSetting(
        settings: List<TaxSettingEntity>,
        companyId: String,
        fyCode: String,
        company: com.example.core.database.CompanyEntity? = null
    ): TaxSettingEntity {
        val resolvedCid = companyId.ifBlank { company?.id.orEmpty().ifBlank { "default" } }
        val lawVersion = TaxLawVersionResolver.resolveLawVersion(fyCode)
        return settings.firstOrNull { !it.isDeleted && it.fyCode == fyCode }
            ?: settings.firstOrNull { !it.isDeleted }?.copy(
                id = "taxset_${resolvedCid}_${fyCode.replace(" ", "_")}",
                fyCode = fyCode,
                lawVersion = lawVersion
            )
            ?: defaultTaxSetting(resolvedCid, fyCode, company?.pan.orEmpty())
    }

    fun defaultLawSectionMaps(
        companyId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<LawSectionMapEntity> = listOf(
        LawSectionMapEntity(
            "lsm_${companyId}_pres_biz", companyId, CONCEPT_PRESUMPTIVE_BUSINESS,
            "Presumptive Taxation — Business", "Section 44AD", "Section 58", "PRESUMPTIVE",
            "6% digital / 8% non-digital; ₹3 Cr if cash <= 5% else ₹2 Cr", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_pres_prof", companyId, CONCEPT_PRESUMPTIVE_PROFESSION,
            "Presumptive Taxation — Profession", "Section 44ADA", "Section 58", "PRESUMPTIVE",
            "50% of gross receipts; ₹75 L if cash <= 5% else ₹50 L", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_pres_trans", companyId, CONCEPT_PRESUMPTIVE_TRANSPORT,
            "Presumptive Taxation — Goods Carriage", "Section 44AE", "Section 58", "PRESUMPTIVE",
            "Up to 10 goods vehicles; ₹1,000/ton/month heavy, ₹7,500/month others", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_depr", companyId, CONCEPT_DEPRECIATION,
            "Depreciation on Block of Assets", "Section 32", "Section 33", "DEPRECIATION",
            "Block-wise WDV depreciation with 180-day half-rate rule", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_books", companyId, CONCEPT_BOOKS_OF_ACCOUNT,
            "Maintenance of Books of Account", "Section 44AA", "Section 62", "AUDIT",
            "Required above prescribed turnover/income thresholds or lower presumptive profit", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_audit", companyId, CONCEPT_TAX_AUDIT,
            "Tax Audit of Accounts", "Section 44AB", "Section 63", "AUDIT",
            "₹1 Cr standard / ₹10 Cr digital (<=5% cash) business; ₹50 L profession", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_tds_sal", companyId, CONCEPT_TDS_SALARY,
            "TDS on Salaries", "Section 192", "Section 392", "TDS_TCS",
            "Average slab rate deduction on taxable employee salary", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_tds_gen", companyId, CONCEPT_TDS_GENERAL,
            "TDS on Payments (Contract, Rent, Professional, Commission, Goods)",
            "Sections 194C / 194H / 194I / 194J / 194Q", "Section 393", "TDS_TCS",
            "Consolidated TDS rates and thresholds schedule", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_tcs_gen", companyId, CONCEPT_TCS_GENERAL,
            "Tax Collected at Source (TCS)", "Section 206C", "Section 394", "TDS_TCS",
            "TCS on specified goods, scrap, motor vehicles, high-value receipts", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_adv_tax", companyId, CONCEPT_ADVANCE_TAX,
            "Advance Tax Liability & Instalments", "Sections 208–211", "Sections 404–408", "ADVANCE_TAX",
            "Applicable when estimated net tax >= ₹10,000", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_adv_int", companyId, CONCEPT_ADVANCE_TAX_INTEREST,
            "Interest for Shortfall / Deferment of Advance Tax", "Sections 234B & 234C", "Sections 424 & 425", "ADVANCE_TAX",
            "Advisory reference for shortfall below 90% or instalment deferment", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_new_reg", companyId, CONCEPT_NEW_REGIME,
            "New Default Tax Regime", "Section 115BAC", "Section 202", "REGIME",
            "Default lower-slab regime without most Chapter VI-A deductions", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_rebate", companyId, CONCEPT_REBATE,
            "Tax Rebate for Resident Individuals", "Section 87A", "Section 156", "REGIME",
            "Up to ₹12 L taxable income under New Regime (FY 25-26+) / ₹5 L Old Regime", EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        LawSectionMapEntity(
            "lsm_${companyId}_forms", companyId, CONCEPT_ITR_FORMS,
            "Income Tax Return Forms", "ITR-3 / ITR-4 / ITR-5 / ITR-6", "Tax Year Return Forms (verify notified forms)", "GENERAL",
            "Return form family depends on constitution and presumptive election", EFF_APR_2026_MS, true, nowMs, nowMs
        )
    )

    fun defaultAssetBlocks(
        companyId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<AssetBlockEntity> = listOf(
        AssetBlockEntity("blk_${companyId}_computers", companyId, "COMPUTERS", "Computers & Software", 4000, 4000, "WDV", 180, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs),
        AssetBlockEntity("blk_${companyId}_plant", companyId, "PLANT_MACHINERY", "Plant & Machinery", 1500, 1500, "WDV", 180, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs),
        AssetBlockEntity("blk_${companyId}_vehicles", companyId, "VEHICLES", "Motor Vehicles", 1500, 1500, "WDV", 180, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs),
        AssetBlockEntity("blk_${companyId}_furniture", companyId, "FURNITURE", "Furniture & Fixtures", 1000, 1000, "WDV", 180, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs),
        AssetBlockEntity("blk_${companyId}_buildings", companyId, "BUILDINGS", "Buildings (Non-Residential)", 1000, 500, "WDV", 180, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs),
        AssetBlockEntity("blk_${companyId}_intangibles", companyId, "INTANGIBLES", "Intangible Assets (Licenses/Patents)", 2500, 2000, "WDV", 180, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs)
    )

    fun defaultTdsSections(
        companyId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<TdsSectionEntity> = listOf(
        TdsSectionEntity(
            "tds_${companyId}_194c", companyId, "194C", "194C", "393 (Contractors)",
            "Contractor / Job Work / Freight / Advertising", 100, 200, 2000,
            3_000_000L, 10_000_000L, // ₹30,000 single, ₹1,00,000 annual
            "contract,contractor,freight,transport,labour,labor,job work,printing,advertising,marketing,courier,catering,security,housekeeping",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tds_${companyId}_194h", companyId, "194H", "194H", "393 (Commission)",
            "Commission & Brokerage", 200, 200, 2000,
            0L, 2_000_000L, // ₹20,000 annual (FY 25-26+)
            "commission,brokerage,agent,broker,referral",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tds_${companyId}_194i_land", companyId, "194I_LAND", "194I(b)", "393 (Rent - Land/Building)",
            "Rent — Land, Shop, Office, Godown, Furniture", 1000, 1000, 2000,
            5_000_000L, 60_000_000L, // ₹50,000/month (FY 25-26+ threshold ₹50k/mo -> ₹6L annual reference)
            "rent,lease,shop rent,office rent,godown,warehouse,premises",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tds_${companyId}_194i_plant", companyId, "194I_PLANT", "194I(a)", "393 (Rent - Plant/Machinery)",
            "Rent — Plant, Machinery or Equipment", 200, 200, 2000,
            5_000_000L, 60_000_000L,
            "machinery rent,equipment hire,crane hire,generator rent,vehicle hire",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tds_${companyId}_194j_prof", companyId, "194J_PROF", "194J(b)", "393 (Professional Fees)",
            "Professional Services (CA, Legal, Audit, Consultancy)", 1000, 1000, 2000,
            0L, 5_000_000L, // ₹50,000 annual (FY 25-26+)
            "professional,audit,chartered accountant,ca fee,legal,advocate,lawyer,consultancy,consultant,architect,interior,design",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tds_${companyId}_194j_tech", companyId, "194J_TECH", "194J(a)", "393 (Technical Services)",
            "Fees for Technical Services / AMC / Software Support", 200, 200, 2000,
            0L, 5_000_000L,
            "technical,software,it support,amc,maintenance contract,cloud,hosting,web development",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tds_${companyId}_194q", companyId, "194Q", "194Q", "393 (Purchase of Goods)",
            "Purchase of Goods (Buyer Turnover > ₹10 Cr)", 10, 10, 500, // 0.1%, 5% no-PAN
            0L, 500_000_000L, // ₹50 Lakh annual per seller
            "purchase of goods,bulk purchase,raw material,merchandise,trading goods",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tds_${companyId}_192", companyId, "192", "192", "392 (Salaries)",
            "Salaries to Employees", 0, 0, 2000,
            0L, 40_000_000L,
            "salary,salaries,payroll,wages,staff",
            false, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        // TCS Sections
        TdsSectionEntity(
            "tcs_${companyId}_206c_1", companyId, "206C_1", "206C(1)", "394 (Scrap/Timber/Minerals)",
            "TCS on Sale of Scrap / Timber / Minerals", 100, 100, 500,
            0L, 0L,
            "scrap,timber,minerals,tendu,liquor",
            true, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        ),
        TdsSectionEntity(
            "tcs_${companyId}_206c_1f", companyId, "206C_1F", "206C(1F)", "394 (Motor Vehicle > ₹10L)",
            "TCS on Sale of Motor Vehicle exceeding ₹10 Lakh", 100, 100, 500,
            100_000_000L, 0L,
            "motor vehicle,car,luxury vehicle",
            true, LAW_2025, EFF_APR_2026_MS, true, nowMs, nowMs
        )
    )

    fun defaultTaxSlabs(
        companyId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<TaxSlabEntity> {
        val list = mutableListOf<TaxSlabEntity>()
        fun addSlab(
            key: String, fyKey: String, law: String, constType: String, regime: String,
            order: Int, fromRupees: Long, toRupees: Long, rateBps: Int, effMs: Long
        ) {
            list += TaxSlabEntity(
                id = "slab_${companyId}_$key",
                companyId = companyId,
                fyCode = fyKey,
                lawVersion = law,
                constitution = constType,
                regime = regime,
                slabOrder = order,
                fromPaise = fromRupees * 100L,
                toPaise = if (toRupees < 0L) -1L else toRupees * 100L,
                rateBps = rateBps,
                effectiveFromMs = effMs,
                createdAt = nowMs,
                updatedAt = nowMs
            )
        }

        // Individual/Proprietor — NEW Regime (FY 2025-26 under 1961 Act Sec 115BAC & FY 2026-27 under 2025 Act Sec 202)
        listOf(
            Triple("DEFAULT_1961", LAW_1961, EFF_APR_2025_MS),
            Triple("DEFAULT_2025", LAW_2025, EFF_APR_2026_MS)
        ).forEach { (fyKey, law, effMs) ->
            val p = if (law == LAW_2025) "25" else "61"
            addSlab("ind_new_${p}_1", fyKey, law, CONST_INDIVIDUAL, REGIME_NEW, 1, 0L, 400_000L, 0, effMs)
            addSlab("ind_new_${p}_2", fyKey, law, CONST_INDIVIDUAL, REGIME_NEW, 2, 400_000L, 800_000L, 500, effMs)
            addSlab("ind_new_${p}_3", fyKey, law, CONST_INDIVIDUAL, REGIME_NEW, 3, 800_000L, 1_200_000L, 1000, effMs)
            addSlab("ind_new_${p}_4", fyKey, law, CONST_INDIVIDUAL, REGIME_NEW, 4, 1_200_000L, 1_600_000L, 1500, effMs)
            addSlab("ind_new_${p}_5", fyKey, law, CONST_INDIVIDUAL, REGIME_NEW, 5, 1_600_000L, 2_000_000L, 2000, effMs)
            addSlab("ind_new_${p}_6", fyKey, law, CONST_INDIVIDUAL, REGIME_NEW, 6, 2_000_000L, 2_400_000L, 2500, effMs)
            addSlab("ind_new_${p}_7", fyKey, law, CONST_INDIVIDUAL, REGIME_NEW, 7, 2_400_000L, -1L, 3000, effMs)

            // Individual/Proprietor — OLD Regime
            addSlab("ind_old_${p}_1", fyKey, law, CONST_INDIVIDUAL, REGIME_OLD, 1, 0L, 250_000L, 0, effMs)
            addSlab("ind_old_${p}_2", fyKey, law, CONST_INDIVIDUAL, REGIME_OLD, 2, 250_000L, 500_000L, 500, effMs)
            addSlab("ind_old_${p}_3", fyKey, law, CONST_INDIVIDUAL, REGIME_OLD, 3, 500_000L, 1_000_000L, 2000, effMs)
            addSlab("ind_old_${p}_4", fyKey, law, CONST_INDIVIDUAL, REGIME_OLD, 4, 1_000_000L, -1L, 3000, effMs)

            // Partnership Firm / LLP — Flat 30%
            addSlab("firm_${p}_1", fyKey, law, CONST_PARTNERSHIP, REGIME_NEW, 1, 0L, -1L, 3000, effMs)
            addSlab("llp_${p}_1", fyKey, law, CONST_LLP, REGIME_NEW, 1, 0L, -1L, 3000, effMs)

            // Domestic Company — 22% (New / 115BAA) & 25% (Old / Small Co)
            addSlab("co_new_${p}_1", fyKey, law, CONST_COMPANY, REGIME_NEW, 1, 0L, -1L, 2200, effMs)
            addSlab("co_old_${p}_1", fyKey, law, CONST_COMPANY, REGIME_OLD, 1, 0L, -1L, 2500, effMs)
        }
        return list
    }

    fun defaultTaxInstalmentDates(
        companyId: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<TaxInstalmentDateEntity> = listOf(
        // Standard 4 instalments (15 Jun 15%, 15 Sep 45%, 15 Dec 75%, 15 Mar 100%)
        TaxInstalmentDateEntity("inst_${companyId}_std_1", companyId, LAW_2025, SCHEME_STANDARD, 1, "Instalment 1 (15 Jun)", 6, 15, 0, 1500, EFF_APR_2026_MS, true, nowMs, nowMs),
        TaxInstalmentDateEntity("inst_${companyId}_std_2", companyId, LAW_2025, SCHEME_STANDARD, 2, "Instalment 2 (15 Sep)", 9, 15, 0, 4500, EFF_APR_2026_MS, true, nowMs, nowMs),
        TaxInstalmentDateEntity("inst_${companyId}_std_3", companyId, LAW_2025, SCHEME_STANDARD, 3, "Instalment 3 (15 Dec)", 12, 15, 0, 7500, EFF_APR_2026_MS, true, nowMs, nowMs),
        TaxInstalmentDateEntity("inst_${companyId}_std_4", companyId, LAW_2025, SCHEME_STANDARD, 4, "Instalment 4 (15 Mar)", 3, 15, 1, 10000, EFF_APR_2026_MS, true, nowMs, nowMs),
        // Presumptive single instalment (15 Mar 100%)
        TaxInstalmentDateEntity("inst_${companyId}_pre_1", companyId, LAW_2025, SCHEME_PRESUMPTIVE, 1, "Presumptive Instalment (15 Mar)", 3, 15, 1, 10000, EFF_APR_2026_MS, true, nowMs, nowMs)
    )
}

// ============================================================================
// 1. PAN VALIDATOR & LAW VERSION RESOLVER (1961 ACT vs 2025 ACT — NEVER MIXED)
// ============================================================================

data class PanValidationResult(
    val isValid: Boolean,
    val normalizedPan: String,
    val holderTypeHint: String,
    val errorMessage: String? = null
)

object PanValidator {
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")

    fun validate(raw: String): PanValidationResult {
        val clean = raw.trim().uppercase(Locale.ENGLISH)
        if (clean.isBlank()) {
            return PanValidationResult(false, "", "", "PAN is not entered yet")
        }
        if (!PAN_REGEX.matches(clean)) {
            return PanValidationResult(false, clean, "", "PAN must be 10 characters (e.g., ABCDE1234F)")
        }
        val holder = when (clean[3]) {
            'P' -> "Individual / Proprietor"
            'F' -> "Partnership Firm / LLP"
            'C' -> "Company"
            'H' -> "Hindu Undivided Family (HUF)"
            'A' -> "Association of Persons (AOP)"
            'B' -> "Body of Individuals (BOI)"
            'T' -> "Trust"
            'L' -> "Local Authority"
            'G' -> "Government"
            else -> "Other Legal Entity"
        }
        return PanValidationResult(true, clean, holder, null)
    }
}

data class ResolvedTaxLawContext(
    val fyCode: String,
    val fyStartYear: Int,
    val lawVersion: String, // ITA_1961 | ITA_2025
    val actDisplayName: String,
    val periodHeading: String, // "FY 2025-26, AY 2026-27" or "Tax Year 2026-27"
    val disclaimerNote: String = Step7B2Constants.TAX_DISCLAIMER_NOTE
)

object TaxLawVersionResolver {

    fun fyCodeForDate(timestampMs: Long, fyStartMonth: Int = 4): String =
        FinancialYearRangeHelper.fyCodeFor(FinancialYearRangeHelper.fyStartYearFor(timestampMs, fyStartMonth))

    fun fyBoundsMs(fyCode: String, fyStartMonth: Int = 4): Pair<Long, Long> {
        val startYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, System.currentTimeMillis(), fyStartMonth)
        return FinancialYearRangeHelper.fyBoundsMs(startYr, fyStartMonth)
    }

    fun resolveLawVersion(fyCode: String, fallbackMs: Long = System.currentTimeMillis()): String {
        val startYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, fallbackMs)
        return if (startYr >= 2026) Step7B2Constants.LAW_2025 else Step7B2Constants.LAW_1961
    }

    fun resolveContext(fyCode: String, fallbackMs: Long = System.currentTimeMillis()): ResolvedTaxLawContext {
        val startYr = FinancialYearRangeHelper.parseFyStartYear(fyCode, fallbackMs)
        val next2 = ((startYr + 1) % 100).toString().padStart(2, '0')
        val normalizedFy = "FY $startYr-$next2"
        return if (startYr >= 2026) {
            ResolvedTaxLawContext(
                fyCode = normalizedFy,
                fyStartYear = startYr,
                lawVersion = Step7B2Constants.LAW_2025,
                actDisplayName = "Income-tax Act, 2025",
                periodHeading = "Tax Year $startYr-$next2"
            )
        } else {
            val ayNext2 = ((startYr + 2) % 100).toString().padStart(2, '0')
            ResolvedTaxLawContext(
                fyCode = normalizedFy,
                fyStartYear = startYr,
                lawVersion = Step7B2Constants.LAW_1961,
                actDisplayName = "Income-tax Act, 1961",
                periodHeading = "FY $startYr-$next2, AY ${startYr + 1}-$ayNext2"
            )
        }
    }

    /**
     * Strictly returns ONLY the section number for the active Act for [fyCode].
     * Never mixes 1961 and 2025 section numbers in the same report.
     */
    fun sectionFor(
        conceptKey: String,
        fyCode: String,
        maps: List<LawSectionMapEntity>
    ): String {
        val lawVersion = resolveLawVersion(fyCode)
        val matched = maps.firstOrNull { !it.isDeleted && it.isActive && it.conceptKey == conceptKey }
            ?: Step7B2Constants.defaultLawSectionMaps("default").firstOrNull { it.conceptKey == conceptKey }
        if (matched == null) return ""
        return if (lawVersion == Step7B2Constants.LAW_2025) matched.section2025 else matched.section1961
    }

    fun tdsSectionLabelFor(
        section: TdsSectionEntity,
        fyCode: String
    ): String {
        val lawVersion = resolveLawVersion(fyCode)
        return if (lawVersion == Step7B2Constants.LAW_2025) section.section2025 else section.section1961
    }
}

// ============================================================================
// 2. PRESUMPTIVE TAX HELPER (BUSINESS / PROFESSIONAL / TRANSPORT)
// ============================================================================

data class PresumptiveTaxReport(
    val lawContext: ResolvedTaxLawContext,
    val natureOfBusiness: String,
    val activeSectionRef: String,
    val booksAuditSectionRef: String,
    val booksMaintenanceSectionRef: String,
    val includeGstInTurnover: Boolean,
    val turnoverTaxablePaise: Long,
    val turnoverWithGstPaise: Long,
    val effectiveTurnoverPaise: Long,
    val digitalReceiptsPaise: Long,
    val cashReceiptsPaise: Long,
    val digitalTurnoverPaise: Long,
    val otherTurnoverPaise: Long,
    val cashReceiptsPctBps: Long,
    val qualifiesHigherDigitalLimit: Boolean,
    val applicableTurnoverLimitPaise: Long,
    val isEligibleByTurnover: Boolean,
    val eligibilityReason: String,
    val presumptiveProfitPaise: Long,
    val presumptiveFormulaSummary: String,
    val booksNetProfitPaise: Long,
    val profitDifferencePaise: Long, // booksNetProfit - presumptiveProfit
    val showLowProfitWarning: Boolean,
    val lowProfitWarningText: String,
    val taxAuditLikelyRequired: Boolean,
    val taxAuditLimitAppliedPaise: Long,
    val taxAuditNote: String,
    val booksMaintenanceLikelyRequired: Boolean,
    val booksMaintenanceNote: String
)

object PresumptiveTaxCalculator {

    private val digitalModes = setOf("UPI", "BANK", "CARD", "CHEQUE", "NEFT", "RTGS", "IMPS", "ONLINE")

    fun calculate(
        fyCode: String,
        setting: TaxSettingEntity,
        lawMaps: List<LawSectionMapEntity>,
        transactions: List<TxnEntity>,
        payments: List<PaymentEntity>,
        booksNetProfitPaise: Long,
        fyStartMonth: Int = 4
    ): PresumptiveTaxReport {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(ctx.fyStartYear, fyStartMonth)

        val activeTxns = transactions.filter {
            !it.isDeleted &&
                !it.status.equals("Cancelled", ignoreCase = true) &&
                !it.status.equals("Draft", ignoreCase = true) &&
                it.txnDate in fyStartMs..fyEndMs
        }
        val salesTxns = activeTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes }
        val creditNotes = activeTxns.filter { it.docType == SalesDocTypes.CREDIT_NOTE }

        val turnoverTaxable = (salesTxns.sumOf { it.taxableSubtotalPaise } - creditNotes.sumOf { it.taxableSubtotalPaise }).coerceAtLeast(0L)
        val turnoverWithGst = (salesTxns.sumOf { it.grandTotalPaise } - creditNotes.sumOf { it.grandTotalPaise }).coerceAtLeast(0L)
        val effectiveTurnover = if (setting.includeGstInTurnover) turnoverWithGst else turnoverTaxable

        // Derive Digital vs Cash receipts from PAYMENT_IN rows in FY (and paid cash/digital sales if no separate payment rows)
        val periodInPayments = payments.filter {
            !it.isDeleted && it.paymentType == SalesDocTypes.PAYMENT_IN && it.paymentDate in fyStartMs..fyEndMs
        }
        var digitalReceipts = 0L
        var cashReceipts = 0L
        if (periodInPayments.isNotEmpty()) {
            periodInPayments.forEach { p ->
                val mode = p.primaryMode.trim().uppercase(Locale.ENGLISH)
                if (mode in digitalModes) {
                    digitalReceipts += p.totalAmountPaise.coerceAtLeast(0L)
                } else {
                    cashReceipts += p.totalAmountPaise.coerceAtLeast(0L)
                }
            }
        } else {
            // Fallback to received amounts on sales invoices when receipts were captured inline on invoices
            salesTxns.forEach { t ->
                val rec = t.paidAmountPaise.coerceAtLeast(0L)
                if (rec > 0L) {
                    if (t.docType == SalesDocTypes.CASH_SALE) {
                        cashReceipts += rec
                    } else {
                        digitalReceipts += rec
                    }
                }
            }
        }

        val totalTrackedReceipts = digitalReceipts + cashReceipts
        val cashPctBps = when {
            totalTrackedReceipts > 0L -> (cashReceipts * 10_000L) / totalTrackedReceipts
            effectiveTurnover > 0L -> (cashReceipts * 10_000L) / effectiveTurnover
            else -> 0L
        }
        val qualifiesDigitalLimit = cashPctBps <= setting.digitalCashLimitBps.toLong()

        val digitalTurnover = minOf(effectiveTurnover, digitalReceipts)
        val otherTurnover = (effectiveTurnover - digitalTurnover).coerceAtLeast(0L)

        val isProfession = setting.natureOfBusiness == Step7B2Constants.NATURE_PROFESSIONAL
        val isTransport = setting.natureOfBusiness == Step7B2Constants.NATURE_TRANSPORT

        val activeConcept = when {
            isProfession -> Step7B2Constants.CONCEPT_PRESUMPTIVE_PROFESSION
            isTransport -> Step7B2Constants.CONCEPT_PRESUMPTIVE_TRANSPORT
            else -> Step7B2Constants.CONCEPT_PRESUMPTIVE_BUSINESS
        }
        val activeSection = TaxLawVersionResolver.sectionFor(activeConcept, fyCode, lawMaps)
        val auditSection = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TAX_AUDIT, fyCode, lawMaps)
        val booksSection = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_BOOKS_OF_ACCOUNT, fyCode, lawMaps)

        val limitPaise: Long
        val isEligible: Boolean
        val eligibilityReason: String
        val presumptiveProfit: Long
        val formulaSummary: String

        when {
            isProfession -> {
                limitPaise = if (qualifiesDigitalLimit) setting.presumptiveProfLimitDigitalPaise else setting.presumptiveProfLimitStandardPaise
                isEligible = effectiveTurnover <= limitPaise && setting.constitution != Step7B2Constants.CONST_COMPANY
                eligibilityReason = when {
                    setting.constitution == Step7B2Constants.CONST_COMPANY -> "Not available to Companies"
                    effectiveTurnover <= limitPaise -> "Eligible (Receipts within ${Money(limitPaise).formatIndian()})"
                    else -> "Receipts exceed ${Money(limitPaise).formatIndian()} limit"
                }
                presumptiveProfit = (effectiveTurnover * setting.presumptiveProfBps.toLong()) / 10_000L
                formulaSummary = "${formatBpsRate(setting.presumptiveProfBps)} of ${Money(effectiveTurnover).formatIndian()}"
            }
            isTransport -> {
                limitPaise = 0L
                val totalVehicles = setting.transportHeavyCount + setting.transportOtherCount
                isEligible = totalVehicles in 1..10
                eligibilityReason = when {
                    totalVehicles <= 0 -> "Enter vehicle count in Tax details to compute transport presumptive income"
                    totalVehicles <= 10 -> "Eligible ($totalVehicles goods vehicle(s) <= 10 limit)"
                    else -> "Not eligible ($totalVehicles vehicles exceed 10-vehicle cap)"
                }
                val months = setting.transportMonthsOperated.coerceIn(1, 12).toLong()
                val heavyIncome = setting.transportHeavyTonnageTotal.coerceAtLeast(0).toLong() * setting.transportHeavyPerTonMonthPaise * months
                val otherIncome = setting.transportOtherCount.coerceAtLeast(0).toLong() * setting.transportOtherPerVehicleMonthPaise * months
                presumptiveProfit = heavyIncome + otherIncome
                formulaSummary = "Heavy: ${setting.transportHeavyTonnageTotal}t × ${Money(setting.transportHeavyPerTonMonthPaise).formatIndian()} + Other: ${setting.transportOtherCount} × ${Money(setting.transportOtherPerVehicleMonthPaise).formatIndian()} × ${months}m"
            }
            else -> {
                limitPaise = if (qualifiesDigitalLimit) setting.presumptiveBizLimitDigitalPaise else setting.presumptiveBizLimitStandardPaise
                val validConst = setting.constitution == Step7B2Constants.CONST_INDIVIDUAL || setting.constitution == Step7B2Constants.CONST_PARTNERSHIP
                isEligible = validConst && effectiveTurnover <= limitPaise
                eligibilityReason = when {
                    !validConst -> "Only Individual / HUF / Partnership Firm (not LLP or Company) can opt under $activeSection"
                    effectiveTurnover <= limitPaise -> "Eligible (Turnover within ${Money(limitPaise).formatIndian()} ${if (qualifiesDigitalLimit) "digital" else "standard"} limit)"
                    else -> "Turnover exceeds ${Money(limitPaise).formatIndian()} limit"
                }
                val digProfit = (digitalTurnover * setting.presumptiveBizDigitalBps.toLong()) / 10_000L
                val othProfit = (otherTurnover * setting.presumptiveBizOtherBps.toLong()) / 10_000L
                presumptiveProfit = digProfit + othProfit
                formulaSummary = "${formatBpsRate(setting.presumptiveBizDigitalBps)} on digital (${Money(digitalTurnover).formatIndian()}) + ${formatBpsRate(setting.presumptiveBizOtherBps)} on other (${Money(otherTurnover).formatIndian()})"
            }
        }

        val diff = booksNetProfitPaise - presumptiveProfit
        val showLowProfitWarning = effectiveTurnover > 0L && booksNetProfitPaise < presumptiveProfit
        val lowProfitWarningText = if (showLowProfitWarning) {
            "Books profit (${Money(booksNetProfitPaise).formatIndian()}) is lower than presumptive profit (${Money(presumptiveProfit).formatIndian()}) under $activeSection. Declaring lower profit generally requires maintaining books ($booksSection) and Tax Audit ($auditSection) if total income exceeds basic exemption."
        } else {
            ""
        }

        val auditLimit = when {
            isProfession -> setting.taxAuditProfLimitPaise
            qualifiesDigitalLimit -> setting.taxAuditDigitalLimitPaise
            else -> setting.taxAuditTurnoverLimitPaise
        }
        val auditRequired = effectiveTurnover > auditLimit || (setting.presumptiveEnabled && showLowProfitWarning)
        val auditNote = when {
            effectiveTurnover > auditLimit -> "Turnover exceeds ${Money(auditLimit).formatIndian()} ($auditSection). Tax audit likely applies — verify with your CA."
            setting.presumptiveEnabled && showLowProfitWarning -> "Books profit is below presumptive threshold; verify $auditSection applicability with your CA."
            else -> "Turnover is within ${Money(auditLimit).formatIndian()} ($auditSection threshold)."
        }

        val booksRequired = effectiveTurnover > setting.booksTurnoverLimitPaise ||
            booksNetProfitPaise > setting.booksIncomeLimitPaise ||
            (setting.presumptiveEnabled && showLowProfitWarning)
        val booksNote = if (booksRequired) {
            "Turnover/income crosses editable $booksSection limits (${Money(setting.booksTurnoverLimitPaise).formatIndian()} turnover or ${Money(setting.booksIncomeLimitPaise).formatIndian()} income) — maintain full books."
        } else {
            "Within editable $booksSection thresholds."
        }

        return PresumptiveTaxReport(
            lawContext = ctx,
            natureOfBusiness = setting.natureOfBusiness,
            activeSectionRef = activeSection,
            booksAuditSectionRef = auditSection,
            booksMaintenanceSectionRef = booksSection,
            includeGstInTurnover = setting.includeGstInTurnover,
            turnoverTaxablePaise = turnoverTaxable,
            turnoverWithGstPaise = turnoverWithGst,
            effectiveTurnoverPaise = effectiveTurnover,
            digitalReceiptsPaise = digitalReceipts,
            cashReceiptsPaise = cashReceipts,
            digitalTurnoverPaise = digitalTurnover,
            otherTurnoverPaise = otherTurnover,
            cashReceiptsPctBps = cashPctBps,
            qualifiesHigherDigitalLimit = qualifiesDigitalLimit,
            applicableTurnoverLimitPaise = limitPaise,
            isEligibleByTurnover = isEligible,
            eligibilityReason = eligibilityReason,
            presumptiveProfitPaise = presumptiveProfit,
            presumptiveFormulaSummary = formulaSummary,
            booksNetProfitPaise = booksNetProfitPaise,
            profitDifferencePaise = diff,
            showLowProfitWarning = showLowProfitWarning,
            lowProfitWarningText = lowProfitWarningText,
            taxAuditLikelyRequired = auditRequired,
            taxAuditLimitAppliedPaise = auditLimit,
            taxAuditNote = auditNote,
            booksMaintenanceLikelyRequired = booksRequired,
            booksMaintenanceNote = booksNote
        )
    }

    private fun formatBpsRate(bps: Int): String {
        val whole = bps / 100
        val frac = bps % 100
        return if (frac == 0) "$whole%" else "$whole.${frac.toString().padStart(2, '0')}%"
    }
}

// ============================================================================
// 3. FIXED ASSET REGISTER & DEPRECIATION ENGINE (BOOK + TAX, 180-DAY RULE)
// ============================================================================

data class AssetDepreciationRow(
    val asset: FixedAssetEntity,
    val daysUsedInFy: Int,
    val isHalfRate: Boolean,
    val openingBookWdvPaise: Long,
    val bookDepreciationPaise: Long,
    val closingBookWdvPaise: Long,
    val disposalGainLossPaise: Long
)

data class BlockDepreciationRow(
    val blockId: String,
    val blockCode: String,
    val blockName: String,
    val taxRateBps: Int,
    val bookRateBps: Int,
    val halfYearDays: Int,
    val openingWdvPaise: Long,
    val additionsGte180Paise: Long,
    val additionsLt180Paise: Long,
    val disposalsPaise: Long,
    val taxDepreciationFullRatePaise: Long,
    val taxDepreciationHalfRatePaise: Long,
    val taxDepreciationPaise: Long,
    val bookDepreciationPaise: Long,
    val closingTaxWdvPaise: Long,
    val closingBookWdvPaise: Long,
    val blockShortTermCapitalGainPaise: Long,
    val assetCount: Int
)

data class DepreciationScheduleReport(
    val lawContext: ResolvedTaxLawContext,
    val depreciationSectionRef: String,
    val useTaxDepreciationInPnl: Boolean,
    val blockRows: List<BlockDepreciationRow>,
    val assetRows: List<AssetDepreciationRow>,
    val totalOpeningWdvPaise: Long,
    val totalAdditionsGte180Paise: Long,
    val totalAdditionsLt180Paise: Long,
    val totalDisposalsPaise: Long,
    val totalTaxDepreciationPaise: Long,
    val totalBookDepreciationPaise: Long,
    val totalClosingTaxWdvPaise: Long,
    val totalClosingBookWdvPaise: Long,
    val activePnlDepreciationPaise: Long,
    val activeBalanceSheetGrossPaise: Long,
    val activeBalanceSheetNetPaise: Long
)

object DepreciationScheduleEngine {
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun daysPutToUseInFy(putToUseDateMs: Long, fyStartMs: Long, fyEndMs: Long): Int {
        if (putToUseDateMs > fyEndMs) return 0
        val effectiveStart = maxOf(putToUseDateMs, fyStartMs)
        return (((fyEndMs - effectiveStart) / DAY_MS).toInt() + 1).coerceAtLeast(1)
    }

    fun computeSchedule(
        fyCode: String,
        blocks: List<AssetBlockEntity>,
        assets: List<FixedAssetEntity>,
        savedOverrides: List<DepreciationEntryEntity> = emptyList(),
        lawMaps: List<LawSectionMapEntity> = emptyList(),
        halfYearDaysDefault: Int = 180,
        useTaxDepreciationInPnl: Boolean = false,
        fyStartMonth: Int = 4
    ): DepreciationScheduleReport {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val targetFyYr = ctx.fyStartYear
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(targetFyYr, fyStartMonth)
        val totalDaysInFy = (((fyEndMs - fyStartMs) / DAY_MS).toInt() + 1).coerceAtLeast(365)

        val activeAssets = assets.filter { !it.isDeleted && it.putToUseDateMs <= fyEndMs }
        val activeBlocks = blocks.filter { !it.isDeleted && it.isActive }
        val overrideByBlock = savedOverrides
            .filter { !it.isDeleted && it.fyCode == ctx.fyCode && it.isManualOverride }
            .associateBy { it.blockId }

        // Group blocks (include synthetic block entries if an asset references a custom blockId)
        val blockMap = linkedMapOf<String, AssetBlockEntity>()
        activeBlocks.forEach { blockMap[it.id] = it }
        activeAssets.forEach { a ->
            if (!blockMap.containsKey(a.blockId)) {
                blockMap[a.blockId] = AssetBlockEntity(
                    id = a.blockId,
                    companyId = a.companyId,
                    code = a.blockId,
                    name = a.blockName.ifBlank { "General Block" },
                    taxRateBps = a.taxRateBps,
                    bookRateBps = a.bookRateBps,
                    defaultMethod = a.depreciationMethod,
                    halfYearDays = halfYearDaysDefault
                )
            }
        }

        val blockRows = mutableListOf<BlockDepreciationRow>()
        val assetRows = mutableListOf<AssetDepreciationRow>()

        blockMap.values.forEach { block ->
            val blockAssets = activeAssets.filter { it.blockId == block.id }
            val halfDays = block.halfYearDays.takeIf { it > 0 } ?: halfYearDaysDefault

            // 1. Compute Tax Block Opening WDV by rolling forward from earliest asset FY up to targetFyYr - 1
            val override = overrideByBlock[block.id]
            val openingTaxWdv = if (override != null) {
                override.openingWdvPaise
            } else {
                rollForwardBlockOpeningTaxWdv(block, blockAssets, targetFyYr, halfDays, fyStartMonth)
            }

            // 2. Current FY Additions (>= halfDays vs < halfDays) & Disposals
            var additionsGte = 0L
            var additionsLt = 0L
            var disposals = 0L

            blockAssets.forEach { asset ->
                val isAcquiredThisFy = asset.putToUseDateMs in fyStartMs..fyEndMs
                if (isAcquiredThisFy) {
                    val daysUsed = daysPutToUseInFy(asset.putToUseDateMs, fyStartMs, fyEndMs)
                    if (daysUsed < halfDays) {
                        additionsLt += asset.costPaise
                    } else {
                        additionsGte += asset.costPaise
                    }
                }
                if (asset.isDisposed && asset.disposalDateMs in fyStartMs..fyEndMs) {
                    disposals += asset.disposalValuePaise.coerceAtLeast(0L)
                }
            }

            val preDisposalPool = openingTaxWdv + additionsGte + additionsLt
            val blockStcg = (disposals - preDisposalPool).coerceAtLeast(0L)

            val fullRatePoolRaw = openingTaxWdv + additionsGte - disposals
            val fullRateBase = fullRatePoolRaw.coerceAtLeast(0L)
            val excessDisposal = (-fullRatePoolRaw).coerceAtLeast(0L)
            val halfRateBase = (additionsLt - excessDisposal).coerceAtLeast(0L)

            val taxDeprFull = (fullRateBase * block.taxRateBps.toLong()) / 10_000L
            val taxDeprHalf = (halfRateBase * block.taxRateBps.toLong()) / 20_000L
            val totalTaxDepr = taxDeprFull + taxDeprHalf
            val closingTaxWdv = (preDisposalPool - disposals - totalTaxDepr).coerceAtLeast(0L)

            // 3. Asset-wise Book Depreciation (WDV or SLM with residual value)
            var blockBookDepr = 0L
            var blockClosingBookWdv = 0L
            var activeCount = 0

            blockAssets.forEach { asset ->
                // Skip assets already disposed in a prior FY
                if (asset.isDisposed && asset.disposalDateMs > 0L && asset.disposalDateMs < fyStartMs) {
                    return@forEach
                }
                activeCount++
                val openBookWdv = computeAssetOpeningBookWdv(asset, targetFyYr, fyStartMonth)
                val isAddedThisFy = asset.putToUseDateMs in fyStartMs..fyEndMs
                val startInFy = if (isAddedThisFy) asset.putToUseDateMs else fyStartMs
                val isDisposedThisFy = asset.isDisposed && asset.disposalDateMs in fyStartMs..fyEndMs
                val endInFy = if (isDisposedThisFy) asset.disposalDateMs else fyEndMs
                val daysUsed = (((endInFy - startInFy) / DAY_MS).toInt() + 1).coerceIn(1, totalDaysInFy)
                val isHalf = isAddedThisFy && daysPutToUseInFy(asset.putToUseDateMs, fyStartMs, fyEndMs) < halfDays

                val baseWdv = if (isAddedThisFy) asset.costPaise else openBookWdv
                val depreciableRoom = (baseWdv - asset.residualValuePaise).coerceAtLeast(0L)
                val rawBookDepr = if (asset.depreciationMethod.equals("SLM", ignoreCase = true)) {
                    val annualSlm = ((asset.costPaise - asset.residualValuePaise).coerceAtLeast(0L) * asset.bookRateBps.toLong()) / 10_000L
                    (annualSlm * daysUsed.toLong()) / totalDaysInFy.toLong()
                } else {
                    val annualWdv = (baseWdv * asset.bookRateBps.toLong()) / 10_000L
                    (annualWdv * daysUsed.toLong()) / totalDaysInFy.toLong()
                }
                val assetBookDepr = rawBookDepr.coerceIn(0L, depreciableRoom)
                val wdvAfterDepr = (baseWdv - assetBookDepr).coerceAtLeast(0L)
                val gainLoss = if (isDisposedThisFy) asset.disposalValuePaise - wdvAfterDepr else 0L
                val closeBookWdv = if (isDisposedThisFy) 0L else wdvAfterDepr

                blockBookDepr += assetBookDepr
                blockClosingBookWdv += closeBookWdv

                assetRows += AssetDepreciationRow(
                    asset = asset,
                    daysUsedInFy = daysUsed,
                    isHalfRate = isHalf,
                    openingBookWdvPaise = if (isAddedThisFy) 0L else openBookWdv,
                    bookDepreciationPaise = assetBookDepr,
                    closingBookWdvPaise = closeBookWdv,
                    disposalGainLossPaise = gainLoss
                )
            }

            if (openingTaxWdv > 0L || additionsGte > 0L || additionsLt > 0L || disposals > 0L || activeCount > 0) {
                blockRows += BlockDepreciationRow(
                    blockId = block.id,
                    blockCode = block.code,
                    blockName = block.name,
                    taxRateBps = block.taxRateBps,
                    bookRateBps = block.bookRateBps,
                    halfYearDays = halfDays,
                    openingWdvPaise = openingTaxWdv,
                    additionsGte180Paise = additionsGte,
                    additionsLt180Paise = additionsLt,
                    disposalsPaise = disposals,
                    taxDepreciationFullRatePaise = taxDeprFull,
                    taxDepreciationHalfRatePaise = taxDeprHalf,
                    taxDepreciationPaise = totalTaxDepr,
                    bookDepreciationPaise = blockBookDepr,
                    closingTaxWdvPaise = closingTaxWdv,
                    closingBookWdvPaise = blockClosingBookWdv,
                    blockShortTermCapitalGainPaise = blockStcg,
                    assetCount = activeCount
                )
            }
        }

        val totOpen = blockRows.sumOf { it.openingWdvPaise }
        val totAddGte = blockRows.sumOf { it.additionsGte180Paise }
        val totAddLt = blockRows.sumOf { it.additionsLt180Paise }
        val totDisp = blockRows.sumOf { it.disposalsPaise }
        val totTaxDepr = blockRows.sumOf { it.taxDepreciationPaise }
        val totBookDepr = blockRows.sumOf { it.bookDepreciationPaise }
        val totCloseTax = blockRows.sumOf { it.closingTaxWdvPaise }
        val totCloseBook = blockRows.sumOf { it.closingBookWdvPaise }

        val activeDepr = if (useTaxDepreciationInPnl) totTaxDepr else totBookDepr
        val activeNet = if (useTaxDepreciationInPnl) totCloseTax else totCloseBook
        val activeGross = activeNet + activeDepr

        return DepreciationScheduleReport(
            lawContext = ctx,
            depreciationSectionRef = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_DEPRECIATION, fyCode, lawMaps),
            useTaxDepreciationInPnl = useTaxDepreciationInPnl,
            blockRows = blockRows,
            assetRows = assetRows,
            totalOpeningWdvPaise = totOpen,
            totalAdditionsGte180Paise = totAddGte,
            totalAdditionsLt180Paise = totAddLt,
            totalDisposalsPaise = totDisp,
            totalTaxDepreciationPaise = totTaxDepr,
            totalBookDepreciationPaise = totBookDepr,
            totalClosingTaxWdvPaise = totCloseTax,
            totalClosingBookWdvPaise = totCloseBook,
            activePnlDepreciationPaise = activeDepr,
            activeBalanceSheetGrossPaise = activeGross,
            activeBalanceSheetNetPaise = activeNet
        )
    }

    private fun rollForwardBlockOpeningTaxWdv(
        block: AssetBlockEntity,
        blockAssets: List<FixedAssetEntity>,
        targetFyYr: Int,
        halfDays: Int,
        fyStartMonth: Int
    ): Long {
        val priorAssets = blockAssets.filter {
            FinancialYearRangeHelper.fyStartYearFor(it.putToUseDateMs, fyStartMonth) < targetFyYr
        }
        if (priorAssets.isEmpty()) return 0L
        val earliestYr = priorAssets.minOf { FinancialYearRangeHelper.fyStartYearFor(it.putToUseDateMs, fyStartMonth) }
            .coerceAtLeast(targetFyYr - 25)
        var wdv = 0L
        for (yr in earliestYr until targetFyYr) {
            val (s, e) = FinancialYearRangeHelper.fyBoundsMs(yr, fyStartMonth)
            var addGte = 0L
            var addLt = 0L
            var disp = 0L
            priorAssets.forEach { a ->
                if (a.putToUseDateMs in s..e) {
                    val days = daysPutToUseInFy(a.putToUseDateMs, s, e)
                    if (days < halfDays) addLt += a.costPaise else addGte += a.costPaise
                }
                if (a.isDisposed && a.disposalDateMs in s..e) {
                    disp += a.disposalValuePaise.coerceAtLeast(0L)
                }
            }
            val pool = wdv + addGte + addLt
            val fullRaw = wdv + addGte - disp
            val fullBase = fullRaw.coerceAtLeast(0L)
            val excessDisp = (-fullRaw).coerceAtLeast(0L)
            val halfBase = (addLt - excessDisp).coerceAtLeast(0L)
            val depr = (fullBase * block.taxRateBps.toLong()) / 10_000L + (halfBase * block.taxRateBps.toLong()) / 20_000L
            wdv = (pool - disp - depr).coerceAtLeast(0L)
        }
        return wdv
    }

    private fun computeAssetOpeningBookWdv(
        asset: FixedAssetEntity,
        targetFyYr: Int,
        fyStartMonth: Int
    ): Long {
        val acqYr = FinancialYearRangeHelper.fyStartYearFor(asset.putToUseDateMs, fyStartMonth)
        if (acqYr >= targetFyYr) return asset.costPaise
        var wdv = asset.costPaise
        val startYr = acqYr.coerceAtLeast(targetFyYr - 25)
        for (yr in startYr until targetFyYr) {
            val (s, e) = FinancialYearRangeHelper.fyBoundsMs(yr, fyStartMonth)
            val totalDays = (((e - s) / DAY_MS).toInt() + 1).coerceAtLeast(365)
            val activeStart = if (yr == acqYr) maxOf(asset.putToUseDateMs, s) else s
            val daysUsed = (((e - activeStart) / DAY_MS).toInt() + 1).coerceIn(1, totalDays)
            val room = (wdv - asset.residualValuePaise).coerceAtLeast(0L)
            val raw = if (asset.depreciationMethod.equals("SLM", ignoreCase = true)) {
                val annual = ((asset.costPaise - asset.residualValuePaise).coerceAtLeast(0L) * asset.bookRateBps.toLong()) / 10_000L
                (annual * daysUsed.toLong()) / totalDays.toLong()
            } else {
                val annual = (wdv * asset.bookRateBps.toLong()) / 10_000L
                (annual * daysUsed.toLong()) / totalDays.toLong()
            }
            wdv = (wdv - raw.coerceIn(0L, room)).coerceAtLeast(asset.residualValuePaise)
        }
        return wdv
    }

    fun computeDisposalGainLoss(
        asset: FixedAssetEntity,
        disposalDateMs: Long,
        disposalValuePaise: Long,
        fyStartMonth: Int = 4
    ): Long {
        val fyYr = FinancialYearRangeHelper.fyStartYearFor(disposalDateMs, fyStartMonth)
        val openWdv = computeAssetOpeningBookWdv(asset, fyYr, fyStartMonth)
        val (s, e) = FinancialYearRangeHelper.fyBoundsMs(fyYr, fyStartMonth)
        val totalDays = (((e - s) / DAY_MS).toInt() + 1).coerceAtLeast(365)
        val startInFy = maxOf(asset.putToUseDateMs, s)
        val daysUsed = (((disposalDateMs - startInFy) / DAY_MS).toInt() + 1).coerceIn(1, totalDays)
        val room = (openWdv - asset.residualValuePaise).coerceAtLeast(0L)
        val depr = if (asset.depreciationMethod.equals("SLM", ignoreCase = true)) {
            val annual = ((asset.costPaise - asset.residualValuePaise).coerceAtLeast(0L) * asset.bookRateBps.toLong()) / 10_000L
            (annual * daysUsed.toLong()) / totalDays.toLong()
        } else {
            val annual = (openWdv * asset.bookRateBps.toLong()) / 10_000L
            (annual * daysUsed.toLong()) / totalDays.toLong()
        }.coerceIn(0L, room)
        val wdvOnDisposal = (openWdv - depr).coerceAtLeast(0L)
        return disposalValuePaise - wdvOnDisposal
    }
}

// ============================================================================
// 4. TDS & TCS CALCULATOR (NON-FORCING SUGGESTIONS + 26AS / AIS RECONCILIATION)
// ============================================================================

data class TdsSuggestionResult(
    val sectionCode: String,
    val activeLawSectionLabel: String,
    val nature: String,
    val appliedRateBps: Int,
    val suggestedTdsPaise: Long,
    val thresholdCrossed: Boolean,
    val thresholdReason: String,
    val isNoPanHigherRate: Boolean
)

data class Form26AsReconciliationRow(
    val id: String,
    val sourceType: String, // TDS_RECEIVABLE | TCS_PAID
    val partyName: String,
    val partyPan: String,
    val sectionLabel: String,
    val booksAmountPaise: Long,
    val form26asAmountPaise: Long, // -1L = not entered
    val differencePaise: Long, // books - form26as (0 if not entered)
    val status: String // MATCHED | MISMATCH | NOT_ENTERED
)

object TdsTcsCalculator {

    /**
     * Non-forcing TDS deduction suggestion helper for Purchase Bills and Expenses.
     * Never blocks saving; surfaces an optional one-tap "Record TDS" banner when a rule matches.
     */
    fun suggestTdsForPurchaseOrExpense(
        categoryOrDescription: String,
        amountPaise: Long,
        fyCumulativeToPartyPaise: Long,
        partyPan: String,
        partyName: String,
        fyCode: String,
        sections: List<TdsSectionEntity>,
        isGoodsPurchase: Boolean = false
    ): TdsSuggestionResult? {
        if (amountPaise <= 0L) return null
        val activeTds = sections.filter { !it.isDeleted && it.isActive && !it.isTcs }
        if (activeTds.isEmpty()) return null

        val needle = categoryOrDescription.trim().lowercase(Locale.ENGLISH)
        val matched = if (isGoodsPurchase) {
            activeTds.firstOrNull { it.code.equals("194Q", ignoreCase = true) }
        } else {
            activeTds.firstOrNull { sec ->
                sec.keywordsCsv.split(",")
                    .map { it.trim().lowercase(Locale.ENGLISH) }
                    .filter { it.isNotBlank() }
                    .any { kw -> needle.contains(kw) }
            }
        } ?: return null

        val cumulativeTotal = fyCumulativeToPartyPaise + amountPaise
        val singleExceeded = matched.singleThresholdPaise > 0L && amountPaise >= matched.singleThresholdPaise
        val annualExceeded = matched.annualThresholdPaise > 0L && cumulativeTotal >= matched.annualThresholdPaise
        if (!singleExceeded && !annualExceeded) return null

        val cleanPan = partyPan.trim().uppercase(Locale.ENGLISH)
        val panValid = PanValidator.validate(cleanPan).isValid
        val isCompanyOrFirm = if (panValid) {
            cleanPan[3] in setOf('C', 'F', 'A', 'B', 'T')
        } else {
            val lowerName = partyName.lowercase(Locale.ENGLISH)
            lowerName.contains("pvt") || lowerName.contains("ltd") || lowerName.contains("llp") || lowerName.contains("enterprises")
        }

        val baseRate = if (isCompanyOrFirm) matched.rateCompanyBps else matched.rateIndividualBps
        val useNoPan = !panValid && cleanPan.isBlank() && matched.noPanRateBps > baseRate
        // Suggest standard rate by default, while flagging missing PAN warning if absent
        val appliedRate = if (baseRate > 0) baseRate else matched.rateIndividualBps
        val tdsPaise = (amountPaise * appliedRate.toLong()) / 10_000L
        val label = TaxLawVersionResolver.tdsSectionLabelFor(matched, fyCode)

        val reason = buildString {
            if (singleExceeded) {
                append("Bill exceeds single threshold ${Money(matched.singleThresholdPaise).formatIndian()}")
            } else {
                append("FY cumulative (${Money(cumulativeTotal).formatIndian()}) crosses ${Money(matched.annualThresholdPaise).formatIndian()}")
            }
            if (useNoPan) {
                append(" • Party PAN missing (higher ${matched.noPanRateBps / 100}% rate may apply)")
            }
        }

        return TdsSuggestionResult(
            sectionCode = matched.code,
            activeLawSectionLabel = label,
            nature = matched.nature,
            appliedRateBps = appliedRate,
            suggestedTdsPaise = tdsPaise,
            thresholdCrossed = true,
            thresholdReason = reason,
            isNoPanHigherRate = useNoPan
        )
    }

    fun compute26AsReconciliation(
        fyCode: String,
        tdsEntries: List<TdsEntryEntity>,
        tcsEntries: List<TcsEntryEntity>
    ): List<Form26AsReconciliationRow> {
        val rows = mutableListOf<Form26AsReconciliationRow>()
        tdsEntries.filter { !it.isDeleted && it.fyCode == fyCode && it.direction == Step7B2Constants.TDS_RECEIVABLE }
            .forEach { e ->
                val entered = e.form26asAisAmountPaise >= 0L
                val diff = if (entered) e.tdsAmountPaise - e.form26asAisAmountPaise else 0L
                val st = when {
                    !entered -> "NOT_ENTERED"
                    diff == 0L -> "MATCHED"
                    else -> "MISMATCH"
                }
                rows += Form26AsReconciliationRow(
                    id = e.id,
                    sourceType = "TDS_RECEIVABLE",
                    partyName = e.partyName,
                    partyPan = e.partyPan,
                    sectionLabel = e.sectionLabel.ifBlank { e.sectionCode },
                    booksAmountPaise = e.tdsAmountPaise,
                    form26asAmountPaise = e.form26asAisAmountPaise,
                    differencePaise = diff,
                    status = st
                )
            }
        tcsEntries.filter { !it.isDeleted && it.fyCode == fyCode && it.direction == Step7B2Constants.TCS_PAID }
            .forEach { e ->
                val entered = e.form26asAisAmountPaise >= 0L
                val diff = if (entered) e.tcsAmountPaise - e.form26asAisAmountPaise else 0L
                val st = when {
                    !entered -> "NOT_ENTERED"
                    diff == 0L -> "MATCHED"
                    else -> "MISMATCH"
                }
                rows += Form26AsReconciliationRow(
                    id = e.id,
                    sourceType = "TCS_PAID",
                    partyName = e.partyName,
                    partyPan = e.partyPan,
                    sectionLabel = e.sectionLabel.ifBlank { e.sectionCode },
                    booksAmountPaise = e.tcsAmountPaise,
                    form26asAmountPaise = e.form26asAisAmountPaise,
                    differencePaise = diff,
                    status = st
                )
            }
        return rows
    }
}

// ============================================================================
// 5. ADVANCE TAX ESTIMATOR, INSTALMENT SCHEDULE & DUE-DATE ALERT ENGINE
// ============================================================================

data class SlabTaxLine(
    val slabLabel: String,
    val taxableInSlabPaise: Long,
    val rateBps: Int,
    val taxPaise: Long
)

data class AdvanceTaxInstalmentRow(
    val id: String,
    val order: Int,
    val label: String,
    val dueDateMs: Long,
    val dueDateLabel: String,
    val cumulativePctBps: Int,
    val cumulativeRequiredPaise: Long,
    val instalmentRequiredPaise: Long,
    val paidTillDueDatePaise: Long,
    val shortfallPaise: Long,
    val status: String // PAID | DUE_SOON | OVERDUE | UPCOMING | NOT_APPLICABLE
)

data class AdvanceTaxEstimateReport(
    val lawContext: ResolvedTaxLawContext,
    val advanceTaxSectionRef: String,
    val interestSectionRef: String,
    val regimeSectionRef: String,
    val rebateSectionRef: String,
    val constitution: String,
    val regime: String,
    val schemeType: String, // STANDARD | PRESUMPTIVE
    val businessIncomePaise: Long,
    val otherIncomePaise: Long,
    val deductionsPaise: Long,
    val taxableIncomePaise: Long,
    val slabBreakdown: List<SlabTaxLine>,
    val grossSlabTaxPaise: Long,
    val rebatePaise: Long,
    val surchargePaise: Long,
    val cessPaise: Long,
    val totalEstimatedTaxPaise: Long,
    val tdsCreditPaise: Long,
    val tcsCreditPaise: Long,
    val netTaxPayablePaise: Long,
    val advanceTaxApplicable: Boolean, // true when netTaxPayablePaise >= ₹10,000
    val totalAdvanceTaxPaidPaise: Long,
    val balanceTaxPayablePaise: Long,
    val instalments: List<AdvanceTaxInstalmentRow>,
    val interestRiskNote: String
)

data class AdvanceTaxDueAlertState(
    val hasAlert: Boolean = false,
    val fyCode: String = "",
    val instalmentLabel: String = "",
    val dueDateMs: Long = 0L,
    val dueDateLabel: String = "",
    val shortfallPaise: Long = 0L,
    val daysUntilDue: Int = 999,
    val isOverdue: Boolean = false,
    val shouldNotifyToday: Boolean = false, // true strictly 3 days before or on due date
    val message: String = ""
)

object AdvanceTaxEstimator {
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val ADVANCE_TAX_THRESHOLD_PAISE = 1_000_000L // ₹10,000
    private val dueFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    fun calculate(
        fyCode: String,
        setting: TaxSettingEntity,
        slabs: List<TaxSlabEntity>,
        instalmentDates: List<TaxInstalmentDateEntity>,
        lawMaps: List<LawSectionMapEntity>,
        payments: List<AdvanceTaxPaymentEntity>,
        tdsReceivablePaise: Long,
        tcsPaidCreditPaise: Long,
        businessIncomePaise: Long,
        otherIncomePaise: Long = 0L,
        deductionsPaise: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ): AdvanceTaxEstimateReport {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val safeBiz = businessIncomePaise.coerceAtLeast(0L)
        val safeOther = otherIncomePaise.coerceAtLeast(0L)
        val safeDed = deductionsPaise.coerceAtLeast(0L)
        val taxableIncome = (safeBiz + safeOther - safeDed).coerceAtLeast(0L)

        // Resolve matching editable slabs (specific FY -> lawVersion default -> fallback default)
        val effectiveRegime = if (setting.constitution == Step7B2Constants.CONST_PARTNERSHIP || setting.constitution == Step7B2Constants.CONST_LLP) {
            Step7B2Constants.REGIME_NEW
        } else {
            setting.taxRegime
        }
        val activeSlabs = resolveSlabsFor(ctx, setting.constitution, effectiveRegime, slabs)

        val breakdown = mutableListOf<SlabTaxLine>()
        var grossSlabTax = 0L
        activeSlabs.forEach { s ->
            val upper = if (s.toPaise < 0L) taxableIncome else minOf(taxableIncome, s.toPaise)
            val slice = (upper - s.fromPaise).coerceAtLeast(0L)
            val tax = (slice * s.rateBps.toLong()) / 10_000L
            grossSlabTax += tax
            val rangeLabel = if (s.toPaise < 0L) {
                "Above ${Money(s.fromPaise).formatIndian()}"
            } else {
                "${Money(s.fromPaise).formatIndian()} – ${Money(s.toPaise).formatIndian()}"
            }
            breakdown += SlabTaxLine(rangeLabel, slice, s.rateBps, tax)
        }

        // Resident Individual Rebate (editable limits in tax_setting)
        val rebate = if (setting.constitution == Step7B2Constants.CONST_INDIVIDUAL) {
            val rebateLimit = if (effectiveRegime == Step7B2Constants.REGIME_NEW) {
                setting.rebateLimitNewPaise
            } else {
                setting.rebateLimitOldPaise
            }
            if (taxableIncome <= rebateLimit) grossSlabTax else 0L
        } else {
            0L
        }
        val taxAfterRebate = (grossSlabTax - rebate).coerceAtLeast(0L)

        // Surcharge (progressive standard Indian tiers — integer paise)
        val surchargeBps = computeSurchargeBps(setting.constitution, effectiveRegime, taxableIncome)
        val surcharge = (taxAfterRebate * surchargeBps.toLong()) / 10_000L

        // Health & Education Cess (editable cessBps, default 400 = 4%)
        val cess = ((taxAfterRebate + surcharge) * setting.cessBps.toLong()) / 10_000L
        val totalTax = taxAfterRebate + surcharge + cess
        val netTax = (totalTax - tdsReceivablePaise - tcsPaidCreditPaise).coerceAtLeast(0L)
        val applicable = netTax >= ADVANCE_TAX_THRESHOLD_PAISE

        val fyPayments = payments.filter { !it.isDeleted && it.fyCode == ctx.fyCode }
        val totalPaid = fyPayments.sumOf { it.amountPaise }
        val balance = (netTax - totalPaid).coerceAtLeast(0L)

        val schemeType = if (setting.presumptiveEnabled) {
            Step7B2Constants.SCHEME_PRESUMPTIVE
        } else {
            Step7B2Constants.SCHEME_STANDARD
        }
        val schemeDates = instalmentDates
            .filter { !it.isDeleted && it.isActive && it.schemeType == schemeType }
            .sortedBy { it.instalmentOrder }
            .ifEmpty {
                Step7B2Constants.defaultTaxInstalmentDates("default")
                    .filter { it.schemeType == schemeType }
            }

        var prevCumReq = 0L
        val todayStart = startOfDayMs(nowMs)
        val rows = schemeDates.map { d ->
            val dueMs = dueDateEpochMs(ctx.fyStartYear, d.dueMonth, d.dueDay, d.dueYearOffset)
            val cumReq = (netTax * d.cumulativePctBps.toLong()) / 10_000L
            val incReq = (cumReq - prevCumReq).coerceAtLeast(0L)
            prevCumReq = cumReq
            val paidTillDue = fyPayments.filter { it.paymentDateMs <= dueMs + DAY_MS - 1L }.sumOf { it.amountPaise }
            val shortfall = (cumReq - maxOf(paidTillDue, totalPaid)).coerceAtLeast(0L)
            val daysUntil = ((startOfDayMs(dueMs) - todayStart) / DAY_MS).toInt()
            val status = when {
                !applicable -> "NOT_APPLICABLE"
                totalPaid >= cumReq -> "PAID"
                daysUntil < 0 -> "OVERDUE"
                daysUntil <= 7 -> "DUE_SOON"
                else -> "UPCOMING"
            }
            AdvanceTaxInstalmentRow(
                id = d.id,
                order = d.instalmentOrder,
                label = d.label,
                dueDateMs = dueMs,
                dueDateLabel = dueFmt.format(Date(dueMs)),
                cumulativePctBps = d.cumulativePctBps,
                cumulativeRequiredPaise = cumReq,
                instalmentRequiredPaise = incReq,
                paidTillDueDatePaise = paidTillDue,
                shortfallPaise = shortfall,
                status = status
            )
        }

        val advSec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_ADVANCE_TAX, fyCode, lawMaps)
        val intSec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_ADVANCE_TAX_INTEREST, fyCode, lawMaps)
        val regSec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_NEW_REGIME, fyCode, lawMaps)
        val rebSec = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_REBATE, fyCode, lawMaps)

        val hasPastShortfall = applicable && rows.any { row ->
            val daysUntil = ((startOfDayMs(row.dueDateMs) - todayStart) / DAY_MS).toInt()
            daysUntil < 0 && row.paidTillDueDatePaise < row.cumulativeRequiredPaise
        }
        val belowNinetyPct = applicable && totalPaid < (netTax * 9000L) / 10_000L
        val interestNote = when {
            !applicable -> "Estimated net tax (${Money(netTax).formatIndian()}) is below ₹10,000; advance tax instalments under $advSec are generally not triggered."
            hasPastShortfall -> "Advisory note: One or more past advance tax instalments show a shortfall. Interest risk under $intSec may apply — confirm exact computation with your CA."
            belowNinetyPct -> "Advisory note: Total advance tax paid (${Money(totalPaid).formatIndian()}) is below 90% of estimated net tax (${Money(netTax).formatIndian()}). Paying the balance before 31 March helps avoid $intSec interest — verify with your CA."
            else -> "Paid challans cover estimated advance tax instalments under $advSec. Re-verify final figures with your CA."
        }

        return AdvanceTaxEstimateReport(
            lawContext = ctx,
            advanceTaxSectionRef = advSec,
            interestSectionRef = intSec,
            regimeSectionRef = regSec,
            rebateSectionRef = rebSec,
            constitution = setting.constitution,
            regime = effectiveRegime,
            schemeType = schemeType,
            businessIncomePaise = safeBiz,
            otherIncomePaise = safeOther,
            deductionsPaise = safeDed,
            taxableIncomePaise = taxableIncome,
            slabBreakdown = breakdown,
            grossSlabTaxPaise = grossSlabTax,
            rebatePaise = rebate,
            surchargePaise = surcharge,
            cessPaise = cess,
            totalEstimatedTaxPaise = totalTax,
            tdsCreditPaise = tdsReceivablePaise,
            tcsCreditPaise = tcsPaidCreditPaise,
            netTaxPayablePaise = netTax,
            advanceTaxApplicable = applicable,
            totalAdvanceTaxPaidPaise = totalPaid,
            balanceTaxPayablePaise = balance,
            instalments = rows,
            interestRiskNote = interestNote
        )
    }

    fun computeNextDueAlert(
        report: AdvanceTaxEstimateReport,
        nowMs: Long = System.currentTimeMillis()
    ): AdvanceTaxDueAlertState {
        if (!report.advanceTaxApplicable) return AdvanceTaxDueAlertState(hasAlert = false)
        val todayStart = startOfDayMs(nowMs)
        val pending = report.instalments.filter { it.status != "PAID" && it.status != "NOT_APPLICABLE" && it.shortfallPaise > 0L }
        val target = pending.firstOrNull() ?: return AdvanceTaxDueAlertState(hasAlert = false)
        val daysUntil = ((startOfDayMs(target.dueDateMs) - todayStart) / DAY_MS).toInt()
        val isOverdue = daysUntil < 0
        val shouldNotify = daysUntil == 3 || daysUntil == 0
        val msg = when {
            isOverdue -> "Advance Tax ${target.label} overdue (${Money(target.shortfallPaise).formatIndian()} est. shortfall)"
            daysUntil == 0 -> "Advance Tax ${target.label} due today (${Money(target.shortfallPaise).formatIndian()})"
            else -> "Advance Tax ${target.label} due in $daysUntil day(s) — ${target.dueDateLabel}"
        }
        return AdvanceTaxDueAlertState(
            hasAlert = true,
            fyCode = report.lawContext.fyCode,
            instalmentLabel = target.label,
            dueDateMs = target.dueDateMs,
            dueDateLabel = target.dueDateLabel,
            shortfallPaise = target.shortfallPaise,
            daysUntilDue = daysUntil,
            isOverdue = isOverdue,
            shouldNotifyToday = shouldNotify,
            message = msg
        )
    }

    private fun resolveSlabsFor(
        ctx: ResolvedTaxLawContext,
        constitution: String,
        regime: String,
        slabs: List<TaxSlabEntity>
    ): List<TaxSlabEntity> {
        val active = slabs.filter { !it.isDeleted && it.constitution == constitution && it.regime == regime }
        val exactFy = active.filter { it.fyCode == ctx.fyCode }.sortedBy { it.slabOrder }
        if (exactFy.isNotEmpty()) return exactFy
        val byLaw = active.filter { it.lawVersion == ctx.lawVersion }.sortedBy { it.slabOrder }
        if (byLaw.isNotEmpty()) return byLaw
        val anyMatch = active.sortedBy { it.slabOrder }
        if (anyMatch.isNotEmpty()) return anyMatch
        return Step7B2Constants.defaultTaxSlabs("default")
            .filter { it.constitution == constitution && it.regime == regime && it.lawVersion == ctx.lawVersion }
            .sortedBy { it.slabOrder }
    }

    private fun computeSurchargeBps(constitution: String, regime: String, taxableIncomePaise: Long): Int {
        return when (constitution) {
            Step7B2Constants.CONST_INDIVIDUAL -> when {
                taxableIncomePaise > 5_000_000_000L -> if (regime == Step7B2Constants.REGIME_NEW) 2500 else 3700
                taxableIncomePaise > 2_000_000_000L -> 2500
                taxableIncomePaise > 1_000_000_000L -> 1500
                taxableIncomePaise > 500_000_000L -> 1000
                else -> 0
            }
            Step7B2Constants.CONST_PARTNERSHIP, Step7B2Constants.CONST_LLP -> {
                if (taxableIncomePaise > 1_000_000_000L) 1200 else 0
            }
            Step7B2Constants.CONST_COMPANY -> {
                if (regime == Step7B2Constants.REGIME_NEW) 1000 else when {
                    taxableIncomePaise > 10_000_000_000L -> 1200
                    taxableIncomePaise > 1_000_000_000L -> 700
                    else -> 0
                }
            }
            else -> 0
        }
    }

    private fun dueDateEpochMs(fyStartYear: Int, month1Based: Int, day: Int, yearOffset: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, fyStartYear + yearOffset)
            set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, day.coerceIn(1, 28))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun startOfDayMs(ts: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

// ============================================================================
// 6. OTHER DATA FOR RETURN & GST TURNOVER RECONCILIATION ENGINE
// ============================================================================

data class BankAccountItrRow(
    val bankAccountId: String,
    val accountName: String,
    val bankName: String,
    val accountNumberMasked: String,
    val ifscCode: String,
    val accountType: String,
    val openingBalancePaise: Long,
    val interestEarnedPaise: Long,
    val closingBalancePaise: Long
)

data class LoanItrSummaryRow(
    val loanId: String,
    val loanName: String,
    val lenderOrBorrower: String,
    val loanType: String, // BORROWED | LENT
    val principalPaise: Long,
    val outstandingPaise: Long,
    val interestInFyPaise: Long,
    val principalRepaidInFyPaise: Long
)

data class OtherItrDataReport(
    val lawContext: ResolvedTaxLawContext,
    val openingCapitalPaise: Long,
    val capitalIntroducedPaise: Long,
    val drawingsTotalPaise: Long,
    val advanceTaxDrawingsPaise: Long,
    val closingCapitalEstimatePaise: Long,
    val loansTaken: List<LoanItrSummaryRow>,
    val loansGiven: List<LoanItrSummaryRow>,
    val totalInterestPaidPaise: Long,
    val totalInterestReceivedPaise: Long,
    val bankAccountsOperated: List<BankAccountItrRow>,
    val totalBankInterestEarnedPaise: Long
)

data class GstTurnoverRecoPeriodRow(
    val periodKey: String,
    val periodLabel: String,
    val returnType: String,
    val booksTaxableTurnoverPaise: Long,
    val gstFiledTurnoverPaise: Long,
    val differencePaise: Long,
    val arn: String
)

data class GstTurnoverReconciliationReport(
    val lawContext: ResolvedTaxLawContext,
    val booksTaxableTurnoverPaise: Long,
    val booksGrossTurnoverWithGstPaise: Long,
    val gstFiledTurnoverTotalPaise: Long,
    val differencePaise: Long, // booksTaxable - gstFiled
    val isReconciled: Boolean,
    val periodRows: List<GstTurnoverRecoPeriodRow>,
    val userNotes: String
)

object OtherTaxDataAndGstRecoEngine {

    fun computeOtherItrData(
        fyCode: String,
        openingBalances: List<OpeningBalanceEntity>,
        capitalEntries: List<CapitalEntryEntity>,
        advanceTaxPayments: List<AdvanceTaxPaymentEntity>,
        loans: List<LoanEntity>,
        loanSchedules: List<LoanScheduleEntity>,
        bankAccounts: List<BankAccountEntity>,
        bankEntries: List<BankEntryEntity>,
        booksNetProfitPaise: Long,
        fyStartMonth: Int = 4
    ): OtherItrDataReport {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(ctx.fyStartYear, fyStartMonth)

        val fyOpen = openingBalances.filter { !it.isDeleted && it.fyCode == ctx.fyCode }
        val openCapital = fyOpen.filter { it.headType == Step7B1Constants.HEAD_CAPITAL }.sumOf { it.amountPaise }
        val fyCapEntries = capitalEntries.filter { !it.isDeleted && it.entryDateMs in fyStartMs..fyEndMs }
        val capIntro = fyCapEntries.filter { it.entryType == Step7B1Constants.CAPITAL_INTRODUCED }.sumOf { it.amountPaise }
        val drawings = fyCapEntries.filter { it.entryType == Step7B1Constants.DRAWINGS }.sumOf { it.amountPaise }
        val advTaxDrawings = advanceTaxPayments
            .filter { !it.isDeleted && it.fyCode == ctx.fyCode && it.postingType == Step7B2Constants.POSTING_DRAWINGS }
            .sumOf { it.amountPaise }
        val closeCap = openCapital + capIntro + booksNetProfitPaise - drawings

        val schedByLoan = loanSchedules
            .filter { !it.isDeleted && it.status == "PAID" && it.paidDate in fyStartMs..fyEndMs }
            .groupBy { it.loanId }

        val activeLoans = loans.filter { !it.isDeleted }
        val loanRows = activeLoans.map { loan ->
            val paidSchedules = schedByLoan[loan.id].orEmpty()
            LoanItrSummaryRow(
                loanId = loan.id,
                loanName = loan.loanName,
                lenderOrBorrower = loan.partyName.ifBlank { loan.loanName },
                loanType = loan.loanType,
                principalPaise = loan.principalPaise,
                outstandingPaise = loan.outstandingPrincipalPaise,
                interestInFyPaise = paidSchedules.sumOf { it.interestComponentPaise },
                principalRepaidInFyPaise = paidSchedules.sumOf { it.principalComponentPaise }
            )
        }
        val loansTaken = loanRows.filter { it.loanType == "BORROWED" }
        val loansGiven = loanRows.filter { it.loanType == "LENT" }

        val fyBankEntries = bankEntries.filter { !it.isDeleted && it.entryDate in fyStartMs..fyEndMs }
        val openBanksByRef = fyOpen.filter { it.headType == Step7B1Constants.HEAD_BANK }.associateBy { it.accountRefId }
        val bankRows = bankAccounts.filter { !it.isDeleted }.map { bank ->
            val entries = fyBankEntries.filter { it.bankAccountId == bank.id }
            val openBal = openBanksByRef[bank.id]?.amountPaise ?: bank.openingBalancePaise
            val netMov = entries.sumOf { if (it.direction == "DEPOSIT") it.amountPaise else -it.amountPaise }
            val interestEarned = entries.filter {
                it.direction == "DEPOSIT" && (
                    it.entryType.equals("INTEREST", ignoreCase = true) ||
                        it.category.contains("interest", ignoreCase = true) ||
                        it.note.contains("interest", ignoreCase = true)
                    )
            }.sumOf { it.amountPaise }
            val maskedAcc = bank.accountNumber.trim().let { acc ->
                if (acc.length > 4) "XXXX${acc.takeLast(4)}" else acc.ifBlank { "—" }
            }
            val inferredAccountType = if (bank.accountName.contains("saving", ignoreCase = true)) "Savings" else "Current"
            BankAccountItrRow(
                bankAccountId = bank.id,
                accountName = bank.accountName,
                bankName = bank.bankName.ifBlank { bank.accountName },
                accountNumberMasked = maskedAcc,
                ifscCode = bank.ifscCode.ifBlank { "—" },
                accountType = inferredAccountType,
                openingBalancePaise = openBal,
                interestEarnedPaise = interestEarned,
                closingBalancePaise = openBal + netMov
            )
        }

        return OtherItrDataReport(
            lawContext = ctx,
            openingCapitalPaise = openCapital,
            capitalIntroducedPaise = capIntro,
            drawingsTotalPaise = drawings,
            advanceTaxDrawingsPaise = advTaxDrawings,
            closingCapitalEstimatePaise = closeCap,
            loansTaken = loansTaken,
            loansGiven = loansGiven,
            totalInterestPaidPaise = loansTaken.sumOf { it.interestInFyPaise },
            totalInterestReceivedPaise = loansGiven.sumOf { it.interestInFyPaise },
            bankAccountsOperated = bankRows,
            totalBankInterestEarnedPaise = bankRows.sumOf { it.interestEarnedPaise }
        )
    }

    fun computeGstTurnoverReconciliation(
        fyCode: String,
        transactions: List<TxnEntity>,
        gstSnapshots: List<GstReturnSnapshotEntity>,
        userNotes: String = "",
        fyStartMonth: Int = 4
    ): GstTurnoverReconciliationReport {
        val ctx = TaxLawVersionResolver.resolveContext(fyCode)
        val (fyStartMs, fyEndMs) = FinancialYearRangeHelper.fyBoundsMs(ctx.fyStartYear, fyStartMonth)

        val activeTxns = transactions.filter {
            !it.isDeleted &&
                !it.status.equals("Cancelled", ignoreCase = true) &&
                !it.status.equals("Draft", ignoreCase = true) &&
                it.txnDate in fyStartMs..fyEndMs
        }
        val sales = activeTxns.filter { it.docType in SalesDocTypes.salesRevenueTypes }
        val cn = activeTxns.filter { it.docType == SalesDocTypes.CREDIT_NOTE }

        val booksTaxable = (sales.sumOf { it.taxableSubtotalPaise } - cn.sumOf { it.taxableSubtotalPaise }).coerceAtLeast(0L)
        val booksGross = (sales.sumOf { it.grandTotalPaise } - cn.sumOf { it.grandTotalPaise }).coerceAtLeast(0L)

        // Filter GST snapshots belonging to periods inside this FY (prefer GSTR-1 / CMP-08; fallback to GSTR-3B if no GSTR-1)
        val fySnapshots = gstSnapshots.filter { snap ->
            !snap.isDeleted &&
                snap.status.equals("FILED", ignoreCase = true) &&
                snapshotPeriodBelongsToFy(snap.periodKey, ctx.fyStartYear, fyStartMonth)
        }
        fun normType(raw: String): String = raw.replace("-", "").uppercase(Locale.ENGLISH)
        val primaryType = when {
            fySnapshots.any { normType(it.returnType) == "GSTR1" } -> "GSTR1"
            fySnapshots.any { normType(it.returnType) == "CMP08" } -> "CMP08"
            else -> "GSTR3B"
        }
        val selectedSnapshots = fySnapshots
            .filter { normType(it.returnType) == primaryType }
            .sortedBy { it.periodKey }

        val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val salesByMonth = sales.groupBy { monthFmt.format(Date(it.txnDate)) }
            .mapValues { (_, list) -> list.sumOf { it.taxableSubtotalPaise } }
        val cnByMonth = cn.groupBy { monthFmt.format(Date(it.txnDate)) }
            .mapValues { (_, list) -> list.sumOf { it.taxableSubtotalPaise } }

        val periodRows = selectedSnapshots.map { snap ->
            val booksMonth = ((salesByMonth[snap.periodKey] ?: 0L) - (cnByMonth[snap.periodKey] ?: 0L)).coerceAtLeast(0L)
            GstTurnoverRecoPeriodRow(
                periodKey = snap.periodKey,
                periodLabel = snap.periodLabel.ifBlank { snap.periodKey },
                returnType = snap.returnType,
                booksTaxableTurnoverPaise = booksMonth,
                gstFiledTurnoverPaise = snap.taxableTotalPaise,
                differencePaise = booksMonth - snap.taxableTotalPaise,
                arn = snap.arn
            )
        }

        val gstFiledTotal = selectedSnapshots.sumOf { it.taxableTotalPaise }
        val diff = booksTaxable - gstFiledTotal
        val reconciled = selectedSnapshots.isNotEmpty() && abs(diff) <= 100L // within ₹1 rounding

        return GstTurnoverReconciliationReport(
            lawContext = ctx,
            booksTaxableTurnoverPaise = booksTaxable,
            booksGrossTurnoverWithGstPaise = booksGross,
            gstFiledTurnoverTotalPaise = gstFiledTotal,
            differencePaise = diff,
            isReconciled = reconciled,
            periodRows = periodRows,
            userNotes = userNotes
        )
    }

    private fun snapshotPeriodBelongsToFy(periodKey: String, fyStartYear: Int, fyStartMonth: Int): Boolean {
        val parts = periodKey.trim().split("-")
        if (parts.size >= 2) {
            val yr = parts[0].toIntOrNull() ?: return false
            val mo = parts[1].toIntOrNull() ?: return false
            val computedFy = if (mo >= fyStartMonth) yr else yr - 1
            return computedFy == fyStartYear
        }
        return periodKey.contains(fyStartYear.toString())
    }
}

// ============================================================================
// 7. TAX READINESS CHECKLIST ENGINE
// ============================================================================

data class TaxReadinessChecklistItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val statusLabel: String, // single-line chip: Ready | Action needed | Pending | N/A
    val isReady: Boolean,
    val targetSubViewKey: String
)

object TaxReadinessChecklistEngine {
    private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L

    fun evaluate(
        balanceSheet: BalanceSheetReport,
        depreciationReport: DepreciationScheduleReport,
        fixedAssetCount: Int,
        tdsEntries: List<TdsEntryEntity>,
        tcsEntries: List<TcsEntryEntity>,
        advanceTaxReport: AdvanceTaxEstimateReport,
        gstRecoReport: GstTurnoverReconciliationReport,
        isGstRegistered: Boolean,
        lastBackupTimestampMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): List<TaxReadinessChecklistItem> {
        val booksOk = balanceSheet.isBalanced
        val assetsOk = fixedAssetCount > 0 || depreciationReport.totalOpeningWdvPaise > 0L
        val tdsCount = tdsEntries.count { !it.isDeleted && it.fyCode == advanceTaxReport.lawContext.fyCode } +
            tcsEntries.count { !it.isDeleted && it.fyCode == advanceTaxReport.lawContext.fyCode }
        val unmatched26As = TdsTcsCalculator.compute26AsReconciliation(
            advanceTaxReport.lawContext.fyCode, tdsEntries, tcsEntries
        ).count { it.status == "MISMATCH" }
        val tdsOk = tdsCount > 0 && unmatched26As == 0
        val advTaxOk = !advanceTaxReport.advanceTaxApplicable || advanceTaxReport.balanceTaxPayablePaise == 0L
        val gstOk = !isGstRegistered || gstRecoReport.isReconciled
        val backupOk = lastBackupTimestampMs > 0L && (nowMs - lastBackupTimestampMs) <= THIRTY_DAYS_MS

        return listOf(
            TaxReadinessChecklistItem(
                id = "chk_books",
                title = "Books reconciled",
                subtitle = if (booksOk) "Balance Sheet matches cleanly" else "Difference of ${Money(abs(balanceSheet.differencePaise)).formatIndian()} in opening balances",
                statusLabel = if (booksOk) "Ready" else "Review",
                isReady = booksOk,
                targetSubViewKey = "OTHER_DATA"
            ),
            TaxReadinessChecklistItem(
                id = "chk_assets",
                title = "Fixed assets entered",
                subtitle = if (assetsOk) "$fixedAssetCount asset(s) • Depr ${Money(depreciationReport.activePnlDepreciationPaise).formatIndian()}" else "Add fixed assets if business owns equipment/vehicles",
                statusLabel = if (assetsOk) "Ready" else "Pending",
                isReady = assetsOk,
                targetSubViewKey = "ASSETS"
            ),
            TaxReadinessChecklistItem(
                id = "chk_tds",
                title = "TDS entered",
                subtitle = when {
                    unmatched26As > 0 -> "$unmatched26As mismatch(es) vs Form 26AS / AIS"
                    tdsCount > 0 -> "$tdsCount TDS/TCS entry(s) logged"
                    else -> "Log TDS receivable/payable & match 26AS/AIS"
                },
                statusLabel = when {
                    unmatched26As > 0 -> "Mismatch"
                    tdsOk -> "Ready"
                    else -> "Pending"
                },
                isReady = tdsOk,
                targetSubViewKey = "TDS_TCS"
            ),
            TaxReadinessChecklistItem(
                id = "chk_adv_tax",
                title = "Advance tax entered",
                subtitle = when {
                    !advanceTaxReport.advanceTaxApplicable -> "Est. net tax under ₹10,000 threshold"
                    advTaxOk -> "Paid ${Money(advanceTaxReport.totalAdvanceTaxPaidPaise).formatIndian()} covers estimate"
                    else -> "Est. balance ${Money(advanceTaxReport.balanceTaxPayablePaise).formatIndian()}"
                },
                statusLabel = if (advTaxOk) "Ready" else "Due",
                isReady = advTaxOk,
                targetSubViewKey = "ADVANCE_TAX"
            ),
            TaxReadinessChecklistItem(
                id = "chk_gst",
                title = "GST reconciled",
                subtitle = when {
                    !isGstRegistered -> "Business marked unregistered for GST"
                    gstRecoReport.periodRows.isEmpty() -> "Mark filed GST periods to reconcile turnover"
                    gstOk -> "Books match filed GST turnover"
                    else -> "Diff ${Money(abs(gstRecoReport.differencePaise)).formatIndian()} vs GST filings"
                },
                statusLabel = when {
                    !isGstRegistered -> "N/A"
                    gstOk -> "Ready"
                    else -> "Review"
                },
                isReady = gstOk,
                targetSubViewKey = "GST_RECO"
            ),
            TaxReadinessChecklistItem(
                id = "chk_backup",
                title = "Backup taken",
                subtitle = if (backupOk) "Encrypted local backup verified within 30 days" else "Export an encrypted backup before sharing with CA",
                statusLabel = if (backupOk) "Ready" else "Pending",
                isReady = backupOk,
                targetSubViewKey = "BACKUP"
            )
        )
    }
}
