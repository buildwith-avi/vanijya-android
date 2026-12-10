package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface Step7B2Dao {

    // --- 1. Tax Settings ---
    @Query("SELECT * FROM tax_setting WHERE company_id = :companyId AND is_deleted = 0 ORDER BY fy_code DESC")
    fun observeTaxSettings(companyId: String): Flow<List<TaxSettingEntity>>

    @Query("SELECT * FROM tax_setting WHERE company_id = :companyId AND is_deleted = 0 ORDER BY fy_code DESC")
    suspend fun getTaxSettingsOnce(companyId: String): List<TaxSettingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxSetting(item: TaxSettingEntity)

    @Query("UPDATE company SET pan = :pan, updated_at = :now WHERE id = :companyId")
    suspend fun syncCompanyPan(companyId: String, pan: String, now: Long)

    @Transaction
    suspend fun saveTaxSettingWithCompanySyncAtomic(
        setting: TaxSettingEntity,
        syncPanToCompany: Boolean,
        auditLog: AuditLogEntity?
    ) {
        upsertTaxSetting(setting)
        if (syncPanToCompany && setting.pan.isNotBlank()) {
            syncCompanyPan(setting.companyId, setting.pan, setting.updatedAt)
        }
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- 2. Law Section Mapping (1961 Act vs 2025 Act) ---
    @Query("SELECT * FROM law_section_map WHERE company_id = :companyId AND is_deleted = 0 ORDER BY category ASC, concept_title ASC")
    fun observeLawSectionMaps(companyId: String): Flow<List<LawSectionMapEntity>>

    @Query("SELECT * FROM law_section_map WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getLawSectionMapsOnce(companyId: String): List<LawSectionMapEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLawSectionMap(item: LawSectionMapEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLawSectionMaps(items: List<LawSectionMapEntity>)

    // --- 3. Asset Blocks & Fixed Assets ---
    @Query("SELECT * FROM asset_block WHERE company_id = :companyId AND is_deleted = 0 ORDER BY name ASC")
    fun observeAssetBlocks(companyId: String): Flow<List<AssetBlockEntity>>

    @Query("SELECT * FROM asset_block WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getAssetBlocksOnce(companyId: String): List<AssetBlockEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssetBlock(item: AssetBlockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAssetBlocks(items: List<AssetBlockEntity>)

    @Query("SELECT * FROM fixed_asset WHERE company_id = :companyId AND is_deleted = 0 ORDER BY put_to_use_date_ms DESC, name ASC")
    fun observeFixedAssets(companyId: String): Flow<List<FixedAssetEntity>>

    @Query("SELECT * FROM fixed_asset WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getFixedAssetsOnce(companyId: String): List<FixedAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFixedAsset(item: FixedAssetEntity)

    @Query("UPDATE fixed_asset SET is_deleted = 1, updated_at = :now WHERE id = :assetId")
    suspend fun softDeleteFixedAsset(assetId: String, now: Long)

    @Transaction
    suspend fun saveFixedAssetAtomic(asset: FixedAssetEntity, auditLog: AuditLogEntity?) {
        upsertFixedAsset(asset)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Transaction
    suspend fun deleteFixedAssetAtomic(assetId: String, now: Long, auditLog: AuditLogEntity?) {
        softDeleteFixedAsset(assetId, now)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- 4. Depreciation Entries ---
    @Query("SELECT * FROM depreciation_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY fy_code DESC, block_name ASC")
    fun observeDepreciationEntries(companyId: String): Flow<List<DepreciationEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDepreciationEntries(items: List<DepreciationEntryEntity>)

    @Transaction
    suspend fun saveDepreciationSnapshotAtomic(items: List<DepreciationEntryEntity>, auditLog: AuditLogEntity?) {
        if (items.isNotEmpty()) upsertDepreciationEntries(items)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- 5. TDS Sections, TDS Entries & TCS Entries ---
    @Query("SELECT * FROM tds_section WHERE company_id = :companyId AND is_deleted = 0 ORDER BY is_tcs ASC, code ASC")
    fun observeTdsSections(companyId: String): Flow<List<TdsSectionEntity>>

    @Query("SELECT * FROM tds_section WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getTdsSectionsOnce(companyId: String): List<TdsSectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTdsSection(item: TdsSectionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTdsSections(items: List<TdsSectionEntity>)

    @Query("SELECT * FROM tds_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY entry_date_ms DESC, created_at DESC")
    fun observeTdsEntries(companyId: String): Flow<List<TdsEntryEntity>>

    @Query("SELECT * FROM tds_entry WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getTdsEntriesOnce(companyId: String): List<TdsEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTdsEntry(item: TdsEntryEntity)

    @Query("UPDATE tds_entry SET is_deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteTdsEntry(id: String, now: Long)

    @Query("UPDATE tds_entry SET form26as_ais_amount_paise = :form26asAmountPaise, updated_at = :now WHERE id = :id")
    suspend fun updateTdsForm26AsAmount(id: String, form26asAmountPaise: Long, now: Long)

    @Transaction
    suspend fun saveTdsEntryAtomic(entry: TdsEntryEntity, auditLog: AuditLogEntity?) {
        upsertTdsEntry(entry)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Query("SELECT * FROM tcs_entry WHERE company_id = :companyId AND is_deleted = 0 ORDER BY entry_date_ms DESC, created_at DESC")
    fun observeTcsEntries(companyId: String): Flow<List<TcsEntryEntity>>

    @Query("SELECT * FROM tcs_entry WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getTcsEntriesOnce(companyId: String): List<TcsEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTcsEntry(item: TcsEntryEntity)

    @Query("UPDATE tcs_entry SET is_deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteTcsEntry(id: String, now: Long)

    @Query("UPDATE tcs_entry SET form26as_ais_amount_paise = :form26asAmountPaise, updated_at = :now WHERE id = :id")
    suspend fun updateTcsForm26AsAmount(id: String, form26asAmountPaise: Long, now: Long)

    @Transaction
    suspend fun saveTcsEntryAtomic(entry: TcsEntryEntity, auditLog: AuditLogEntity?) {
        upsertTcsEntry(entry)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- 6. Advance Tax Payments, Slabs & Instalment Dates ---
    @Query("SELECT * FROM advance_tax_payment WHERE company_id = :companyId AND is_deleted = 0 ORDER BY payment_date_ms DESC")
    fun observeAdvanceTaxPayments(companyId: String): Flow<List<AdvanceTaxPaymentEntity>>

    @Query("SELECT * FROM advance_tax_payment WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getAdvanceTaxPaymentsOnce(companyId: String): List<AdvanceTaxPaymentEntity>

    @Query("SELECT * FROM advance_tax_payment WHERE id = :id AND is_deleted = 0 LIMIT 1")
    suspend fun findAdvanceTaxPaymentById(id: String): AdvanceTaxPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdvanceTaxPayment(item: AdvanceTaxPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCapitalEntry(item: CapitalEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(item: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashEntry(item: CashEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntry(item: BankEntryEntity)

    @Query("UPDATE advance_tax_payment SET is_deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteAdvanceTaxPayment(id: String, now: Long)

    @Query("UPDATE capital_entry SET is_deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteCapitalEntry(id: String, now: Long)

    @Query("UPDATE expense SET is_deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteExpense(id: String, now: Long)

    @Query("UPDATE cash_entry SET is_deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteCashEntry(id: String, now: Long)

    @Query("UPDATE bank_entry SET is_deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteBankEntry(id: String, now: Long)

    /**
     * Atomically records an Advance Tax Challan:
     * - For Proprietors & Partners (postingType == "DRAWINGS"): posts to capital_entry (DRAWINGS) + cash/bank
     *   so it reduces Owner's Capital and NEVER reduces Net Profit on P&L.
     * - For Companies/LLPs where tax expense is appropriate (postingType == "TAX_EXPENSE"): posts to expense + cash/bank.
     */
    @Transaction
    suspend fun recordAdvanceTaxChallanAtomic(
        payment: AdvanceTaxPaymentEntity,
        capitalEntry: CapitalEntryEntity?,
        expense: ExpenseEntity?,
        cashEntry: CashEntryEntity?,
        bankEntry: BankEntryEntity?,
        auditLog: AuditLogEntity?
    ) {
        upsertAdvanceTaxPayment(payment)
        if (capitalEntry != null) upsertCapitalEntry(capitalEntry)
        if (expense != null) upsertExpense(expense)
        if (cashEntry != null) upsertCashEntry(cashEntry)
        if (bankEntry != null) upsertBankEntry(bankEntry)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Transaction
    suspend fun deleteAdvanceTaxChallanAtomic(
        paymentId: String,
        now: Long,
        auditLog: AuditLogEntity?
    ) {
        val existing = findAdvanceTaxPaymentById(paymentId) ?: return
        softDeleteAdvanceTaxPayment(paymentId, now)
        if (existing.capitalEntryId.isNotBlank()) softDeleteCapitalEntry(existing.capitalEntryId, now)
        if (existing.expenseId.isNotBlank()) softDeleteExpense(existing.expenseId, now)
        if (existing.cashEntryId.isNotBlank()) softDeleteCashEntry(existing.cashEntryId, now)
        if (existing.bankEntryId.isNotBlank()) softDeleteBankEntry(existing.bankEntryId, now)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Query("SELECT * FROM tax_slab WHERE company_id = :companyId AND is_deleted = 0 ORDER BY fy_code DESC, regime ASC, slab_order ASC")
    fun observeTaxSlabs(companyId: String): Flow<List<TaxSlabEntity>>

    @Query("SELECT * FROM tax_slab WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getTaxSlabsOnce(companyId: String): List<TaxSlabEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxSlab(item: TaxSlabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxSlabs(items: List<TaxSlabEntity>)

    @Query("SELECT * FROM tax_instalment_date WHERE company_id = :companyId AND is_deleted = 0 ORDER BY scheme_type ASC, instalment_order ASC")
    fun observeTaxInstalmentDates(companyId: String): Flow<List<TaxInstalmentDateEntity>>

    @Query("SELECT * FROM tax_instalment_date WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getTaxInstalmentDatesOnce(companyId: String): List<TaxInstalmentDateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxInstalmentDate(item: TaxInstalmentDateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxInstalmentDates(items: List<TaxInstalmentDateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    // --- Reset Helpers ---
    @Query("DELETE FROM tax_setting")
    suspend fun clearTaxSettings()

    @Query("DELETE FROM law_section_map")
    suspend fun clearLawSectionMaps()

    @Query("DELETE FROM asset_block")
    suspend fun clearAssetBlocks()

    @Query("DELETE FROM fixed_asset")
    suspend fun clearFixedAssets()

    @Query("DELETE FROM depreciation_entry")
    suspend fun clearDepreciationEntries()

    @Query("DELETE FROM tds_section")
    suspend fun clearTdsSections()

    @Query("DELETE FROM tds_entry")
    suspend fun clearTdsEntries()

    @Query("DELETE FROM tcs_entry")
    suspend fun clearTcsEntries()

    @Query("DELETE FROM advance_tax_payment")
    suspend fun clearAdvanceTaxPayments()

    @Query("DELETE FROM tax_slab")
    suspend fun clearTaxSlabs()

    @Query("DELETE FROM tax_instalment_date")
    suspend fun clearTaxInstalmentDates()
}
