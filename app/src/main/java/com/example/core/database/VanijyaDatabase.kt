package com.example.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        // Step 1 Core Foundation Tables (10)
        CompanyEntity::class,
        AppUserEntity::class,
        RolePermissionEntity::class,
        SettingEntity::class,
        NumberSeriesEntity::class,
        AuditLogEntity::class,
        AttachmentEntity::class,
        FinancialYearEntity::class,
        TaxRateEntity::class,
        HsnMasterEntity::class,
        // Step 2 Parties & Items/Stock Master Tables (19)
        PartyEntity::class,
        PartyAddressEntity::class,
        PartyGroupEntity::class,
        PartyLedgerEntryEntity::class,
        PartyCustomFieldEntity::class,
        ItemEntity::class,
        ItemCategoryEntity::class,
        ItemUnitEntity::class,
        UnitConversionEntity::class,
        ItemBatchEntity::class,
        ItemSerialEntity::class,
        ItemVariantEntity::class,
        WarehouseEntity::class,
        StockLedgerEntity::class,
        StockAdjustmentEntity::class,
        StockTransferEntity::class,
        ItemBundleEntity::class,
        PriceListEntity::class,
        PriceListItemEntity::class,
        // Step 3A Sales, GST Tax Lines, Links, Payments, Cheques & Recurring Tables (9)
        TxnEntity::class,
        TxnLineEntity::class,
        TxnChargeEntity::class,
        TxnTaxLineEntity::class,
        TxnLinkEntity::class,
        PaymentEntity::class,
        PaymentAllocationEntity::class,
        ChequeEntity::class,
        RecurringTemplateEntity::class,
        // Step 4A Purchases, FIFO Cost Layers & Production/Assembly Tables (3)
        StockCostLayerEntity::class,
        ProductionEntryEntity::class,
        ProductionMaterialEntity::class,
        // Step 5A Cash Book, Bank Accounts & Bank Reconciliation Tables (4)
        BankAccountEntity::class,
        CashEntryEntity::class,
        BankEntryEntity::class,
        BankReconciliationEntity::class,
        // Step 5B Expenses, Categories, Other Income, Budgets & Loans Tables (6)
        ExpenseCategoryEntity::class,
        ExpenseEntity::class,
        OtherIncomeEntity::class,
        BudgetEntity::class,
        LoanEntity::class,
        LoanScheduleEntity::class,
        // Step 6A Employees, Documents, Salary Structures, Attendance, Leave & Holidays Tables (8)
        EmployeeEntity::class,
        EmployeeDocumentEntity::class,
        SalaryStructureEntity::class,
        AttendanceEntity::class,
        LeaveTypeEntity::class,
        LeaveBalanceEntity::class,
        LeaveRequestEntity::class,
        HolidayEntity::class,
        // Step 6B Payroll, Advances, Recoveries, Payslips & Statutory Payroll Settings Tables (7)
        PayrollSettingEntity::class,
        PayrollRunEntity::class,
        PayrollLineEntity::class,
        PayrollPaymentEntity::class,
        AdvanceLoanEntity::class,
        AdvanceRecoveryEntity::class,
        PayslipEntity::class,
        // Step 7A-1 GST Settings, Return Snapshots & Export History Tables (3)
        GstSettingEntity::class,
        GstReturnSnapshotEntity::class,
        GstExportLogEntity::class,
        // Step 7A-2 Filing Calendar Due Dates, E-Invoice, E-Way Bill & GSTR-2B Tables (5)
        GstDueDateEntity::class,
        EinvoiceInfoEntity::class,
        EwayInfoEntity::class,
        Gstr2bImportEntity::class,
        Gstr2bRowEntity::class,
        // Step 7B-1 Business Reports, Financial Statements & Accounting View Tables (5)
        OpeningBalanceEntity::class,
        CapitalEntryEntity::class,
        AccountHeadMappingEntity::class,
        FyClosingSnapshotEntity::class,
        ReportFavouriteEntity::class,
        // Step 7B-2 Income-Tax Support Data Tables (11)
        TaxSettingEntity::class,
        LawSectionMapEntity::class,
        AssetBlockEntity::class,
        FixedAssetEntity::class,
        DepreciationEntryEntity::class,
        TdsSectionEntity::class,
        TdsEntryEntity::class,
        TcsEntryEntity::class,
        AdvanceTaxPaymentEntity::class,
        TaxSlabEntity::class,
        TaxInstalmentDateEntity::class,
        // Step 7B-3 ITR Data Sheet Notes & CA Pack History Tables (2)
        CaPackLogEntity::class,
        ItrDatasheetNoteEntity::class,
        // Step 8A Offline Backup & Restore History Tables (2)
        BackupLogEntity::class,
        RestoreLogEntity::class,
        // Step 9B Global Search FTS4 Virtual Tables, Recent Searches & Party Notes (5)
        RecentSearchEntity::class,
        PartyFtsEntity::class,
        ItemFtsEntity::class,
        TxnFtsEntity::class,
        PartyNoteEntity::class,
        // Firm Lifecycle Activity Log (1)
        FirmActivityLogEntity::class
    ],
    version = 19,
    exportSchema = true
)
abstract class VanijyaDatabase : RoomDatabase() {
    abstract fun coreDao(): CoreDao
    abstract fun step2Dao(): Step2Dao
    abstract fun step3ADao(): Step3ADao
    abstract fun step5ADao(): Step5ADao
    abstract fun step5BDao(): Step5BDao
    abstract fun step6ADao(): Step6ADao
    abstract fun step6BDao(): Step6BDao
    abstract fun step7A1Dao(): Step7A1Dao
    abstract fun step7A2Dao(): Step7A2Dao
    abstract fun step7B1Dao(): Step7B1Dao
    abstract fun step7B2Dao(): Step7B2Dao
    abstract fun step7B3Dao(): Step7B3Dao
    abstract fun step8ADao(): Step8ADao
    abstract fun step9BDao(): Step9BDao

    companion object {
        const val DATABASE_NAME = "vanijya_encrypted_v1.db"
        const val CURRENT_SCHEMA_VERSION = 19

        /**
         * Explicit non-destructive Room migration from v18 to v19.
         * Adds authorised signatory metadata (`signatory_name`, `signatory_designation`) and
         * 30-day soft-delete timestamp (`deleted_at_ms`) on `company`, plus the minimal global
         * `firm_activity_log` table.
         */
        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `company` ADD COLUMN `signatory_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `company` ADD COLUMN `signatory_designation` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `company` ADD COLUMN `deleted_at_ms` INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_company_deleted_at_ms` ON `company` (`deleted_at_ms`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `firm_activity_log` (
                        `id` TEXT NOT NULL,
                        `firm_name` TEXT NOT NULL,
                        `action` TEXT NOT NULL,
                        `summary_counts` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_firm_activity_log_created_at` ON `firm_activity_log` (`created_at`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v17 to v18 (Step 9C).
         * Adds composite covering/ordering indexes across hot billing, item picker,
         * party lookup, ledger, payment, expense, and attendance queries so 100,000+
         * document scrolling and 20,000+ item search run without full scans or temp B-trees.
         */
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Party & Party Ledger
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_party_company_deleted_name` ON `party` (`company_id`, `is_deleted`, `name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_party_company_type_name` ON `party` (`company_id`, `is_deleted`, `party_type`, `name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_party_company_phone` ON `party` (`company_id`, `is_deleted`, `phone`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_party_ledger_lookup` ON `party_ledger_entry` (`company_id`, `party_id`, `is_deleted`, `entry_date`)")

                // Item & Stock Ledger
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_item_company_deleted_name` ON `item` (`company_id`, `is_deleted`, `name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_item_company_code` ON `item` (`company_id`, `is_deleted`, `item_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_item_company_barcode` ON `item` (`company_id`, `is_deleted`, `barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_item_company_category` ON `item` (`company_id`, `is_deleted`, `category_name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_stock_ledger_lookup` ON `stock_ledger` (`company_id`, `item_id`, `is_deleted`, `movement_date`)")

                // Transactions, Lines & Payments (100k+ Paging 3 hot paths)
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_txn_billing_page` ON `txn` (`company_id`, `is_deleted`, `txn_date`, `created_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_txn_type_date` ON `txn` (`company_id`, `is_deleted`, `doc_type`, `txn_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_txn_party_date` ON `txn` (`company_id`, `is_deleted`, `party_id`, `txn_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_txn_status_date` ON `txn` (`company_id`, `is_deleted`, `status`, `txn_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_txn_line_txn` ON `txn_line` (`company_id`, `txn_id`, `is_deleted`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_txn_line_item` ON `txn_line` (`company_id`, `item_id`, `is_deleted`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_payment_company_date` ON `payment` (`company_id`, `is_deleted`, `payment_date`)")

                // Expenses & Attendance
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_expense_company_date` ON `expense` (`company_id`, `is_deleted`, `expense_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_company_date` ON `attendance` (`company_id`, `date_key`, `is_deleted`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `idx_attendance_company_month` ON `attendance` (`company_id`, `month_key`, `is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v16 to v17 (Step 9B Part e).
         * Creates `party_note` for timestamped party notes and follow-up reminders.
         */
        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `party_note` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `note_text` TEXT NOT NULL,
                        `follow_up_at_ms` INTEGER,
                        `is_completed` INTEGER NOT NULL,
                        `created_by` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_note_company_id` ON `party_note` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_note_party_id` ON `party_note` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_note_follow_up_at_ms` ON `party_note` (`follow_up_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_note_is_completed` ON `party_note` (`is_completed`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_note_is_deleted` ON `party_note` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v15 to v16 (Step 9B).
         * Creates `recent_search` and external-content FTS4 search tables (`party_fts`, `item_fts`,
         * `txn_fts`) with automatic sync triggers and initial index rebuild.
         */
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recent_search` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `query` TEXT NOT NULL,
                        `searched_at_ms` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_search_company_id` ON `recent_search` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_search_searched_at_ms` ON `recent_search` (`searched_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_search_is_deleted` ON `recent_search` (`is_deleted`)")

                // Party FTS4
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `party_fts` USING FTS4(`name` TEXT NOT NULL, `phone` TEXT NOT NULL, `gstin` TEXT NOT NULL, `group_name` TEXT NOT NULL, content=`party`)")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_party_fts_BEFORE_UPDATE BEFORE UPDATE ON `party` BEGIN DELETE FROM `party_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_party_fts_BEFORE_DELETE BEFORE DELETE ON `party` BEGIN DELETE FROM `party_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_party_fts_AFTER_UPDATE AFTER UPDATE ON `party` BEGIN INSERT INTO `party_fts`(`docid`, `name`, `phone`, `gstin`, `group_name`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`phone`, NEW.`gstin`, NEW.`group_name`); END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_party_fts_AFTER_INSERT AFTER INSERT ON `party` BEGIN INSERT INTO `party_fts`(`docid`, `name`, `phone`, `gstin`, `group_name`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`phone`, NEW.`gstin`, NEW.`group_name`); END")
                db.execSQL("INSERT INTO `party_fts`(`party_fts`) VALUES ('rebuild')")

                // Item FTS4
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `item_fts` USING FTS4(`name` TEXT NOT NULL, `item_code` TEXT NOT NULL, `hsn_sac_code` TEXT NOT NULL, `category_name` TEXT NOT NULL, `brand` TEXT NOT NULL, content=`item`)")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_item_fts_BEFORE_UPDATE BEFORE UPDATE ON `item` BEGIN DELETE FROM `item_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_item_fts_BEFORE_DELETE BEFORE DELETE ON `item` BEGIN DELETE FROM `item_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_item_fts_AFTER_UPDATE AFTER UPDATE ON `item` BEGIN INSERT INTO `item_fts`(`docid`, `name`, `item_code`, `hsn_sac_code`, `category_name`, `brand`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`item_code`, NEW.`hsn_sac_code`, NEW.`category_name`, NEW.`brand`); END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_item_fts_AFTER_INSERT AFTER INSERT ON `item` BEGIN INSERT INTO `item_fts`(`docid`, `name`, `item_code`, `hsn_sac_code`, `category_name`, `brand`) VALUES (NEW.`rowid`, NEW.`name`, NEW.`item_code`, NEW.`hsn_sac_code`, NEW.`category_name`, NEW.`brand`); END")
                db.execSQL("INSERT INTO `item_fts`(`item_fts`) VALUES ('rebuild')")

                // Txn FTS4
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `txn_fts` USING FTS4(`doc_number` TEXT NOT NULL, `party_name` TEXT NOT NULL, `party_gstin` TEXT NOT NULL, `party_phone` TEXT NOT NULL, `doc_type` TEXT NOT NULL, content=`txn`)")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_txn_fts_BEFORE_UPDATE BEFORE UPDATE ON `txn` BEGIN DELETE FROM `txn_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_txn_fts_BEFORE_DELETE BEFORE DELETE ON `txn` BEGIN DELETE FROM `txn_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_txn_fts_AFTER_UPDATE AFTER UPDATE ON `txn` BEGIN INSERT INTO `txn_fts`(`docid`, `doc_number`, `party_name`, `party_gstin`, `party_phone`, `doc_type`) VALUES (NEW.`rowid`, NEW.`doc_number`, NEW.`party_name`, NEW.`party_gstin`, NEW.`party_phone`, NEW.`doc_type`); END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_txn_fts_AFTER_INSERT AFTER INSERT ON `txn` BEGIN INSERT INTO `txn_fts`(`docid`, `doc_number`, `party_name`, `party_gstin`, `party_phone`, `doc_type`) VALUES (NEW.`rowid`, NEW.`doc_number`, NEW.`party_name`, NEW.`party_gstin`, NEW.`party_phone`, NEW.`doc_type`); END")
                db.execSQL("INSERT INTO `txn_fts`(`txn_fts`) VALUES ('rebuild')")
            }
        }

        /**
         * Explicit non-destructive Room migration from v14 to v15 (Step 8A).
         * Creates 2 tables: backup_log and restore_log.
         */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `backup_log` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `business_name` TEXT NOT NULL,
                        `file_name` TEXT NOT NULL,
                        `destination_label` TEXT NOT NULL,
                        `destination_uri` TEXT NOT NULL,
                        `local_path` TEXT NOT NULL,
                        `size_bytes` INTEGER NOT NULL,
                        `is_encrypted` INTEGER NOT NULL,
                        `include_media` INTEGER NOT NULL,
                        `total_records` INTEGER NOT NULL,
                        `media_count` INTEGER NOT NULL,
                        `schema_version` INTEGER NOT NULL,
                        `app_version` TEXT NOT NULL,
                        `record_counts_json` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `error_message` TEXT NOT NULL,
                        `created_at_ms` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_log_company_id` ON `backup_log` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_log_created_at_ms` ON `backup_log` (`created_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_log_status` ON `backup_log` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_backup_log_is_deleted` ON `backup_log` (`is_deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `restore_log` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `source_business_name` TEXT NOT NULL,
                        `source_file_name` TEXT NOT NULL,
                        `restore_mode` TEXT NOT NULL,
                        `source_schema_version` INTEGER NOT NULL,
                        `source_app_version` TEXT NOT NULL,
                        `total_records` INTEGER NOT NULL,
                        `media_count` INTEGER NOT NULL,
                        `safety_snapshot_path` TEXT NOT NULL,
                        `safety_snapshot_deleted` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `error_message` TEXT NOT NULL,
                        `restored_at_ms` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_restore_log_company_id` ON `restore_log` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_restore_log_restored_at_ms` ON `restore_log` (`restored_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_restore_log_status` ON `restore_log` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_restore_log_is_deleted` ON `restore_log` (`is_deleted`)")
            }
        }

        fun allMigrations(): Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
            MIGRATION_16_17,
            MIGRATION_17_18,
            MIGRATION_18_19
        )

        /**
         * Explicit non-destructive Room migration from v13 to v14 (Step 7B-3).
         * Creates 2 tables: ca_pack_log and itr_datasheet_note.
         */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ca_pack_log` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `law_version` TEXT NOT NULL,
                        `file_name` TEXT NOT NULL,
                        `local_path` TEXT NOT NULL,
                        `size_bytes` INTEGER NOT NULL,
                        `file_count` INTEGER NOT NULL,
                        `is_password_protected` INTEGER NOT NULL,
                        `sections_csv` TEXT NOT NULL,
                        `formats_csv` TEXT NOT NULL,
                        `checklist_summary` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `generated_at_ms` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ca_pack_log_company_id` ON `ca_pack_log` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ca_pack_log_fy_code` ON `ca_pack_log` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ca_pack_log_generated_at_ms` ON `ca_pack_log` (`generated_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ca_pack_log_is_deleted` ON `ca_pack_log` (`is_deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `itr_datasheet_note` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `section_key` TEXT NOT NULL,
                        `field_key` TEXT NOT NULL,
                        `has_override_amount` INTEGER NOT NULL,
                        `override_amount_paise` INTEGER NOT NULL,
                        `override_text` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `source_label` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_itr_datasheet_note_company_id` ON `itr_datasheet_note` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_itr_datasheet_note_fy_code` ON `itr_datasheet_note` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_itr_datasheet_note_section_key` ON `itr_datasheet_note` (`section_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_itr_datasheet_note_field_key` ON `itr_datasheet_note` (`field_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_itr_datasheet_note_is_deleted` ON `itr_datasheet_note` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v12 to v13 (Step 7B-2).
         * Creates 11 Income-Tax Support Data tables: tax_setting, law_section_map,
         * asset_block, fixed_asset, depreciation_entry, tds_section, tds_entry,
         * tcs_entry, advance_tax_payment, tax_slab, and tax_instalment_date.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. tax_setting
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tax_setting` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `law_version` TEXT NOT NULL,
                        `pan` TEXT NOT NULL,
                        `constitution` TEXT NOT NULL,
                        `tax_regime` TEXT NOT NULL,
                        `nature_of_business` TEXT NOT NULL,
                        `presumptive_enabled` INTEGER NOT NULL,
                        `include_gst_in_turnover` INTEGER NOT NULL,
                        `use_tax_depreciation_in_pnl` INTEGER NOT NULL,
                        `challan_as_tax_expense` INTEGER NOT NULL,
                        `presumptive_biz_digital_bps` INTEGER NOT NULL,
                        `presumptive_biz_other_bps` INTEGER NOT NULL,
                        `presumptive_prof_bps` INTEGER NOT NULL,
                        `presumptive_biz_limit_standard_paise` INTEGER NOT NULL,
                        `presumptive_biz_limit_digital_paise` INTEGER NOT NULL,
                        `presumptive_prof_limit_standard_paise` INTEGER NOT NULL,
                        `presumptive_prof_limit_digital_paise` INTEGER NOT NULL,
                        `digital_cash_limit_bps` INTEGER NOT NULL,
                        `transport_heavy_per_ton_month_paise` INTEGER NOT NULL,
                        `transport_other_per_vehicle_month_paise` INTEGER NOT NULL,
                        `transport_heavy_count` INTEGER NOT NULL,
                        `transport_heavy_tonnage_total` INTEGER NOT NULL,
                        `transport_other_count` INTEGER NOT NULL,
                        `transport_months_operated` INTEGER NOT NULL,
                        `tax_audit_turnover_limit_paise` INTEGER NOT NULL,
                        `tax_audit_digital_limit_paise` INTEGER NOT NULL,
                        `tax_audit_prof_limit_paise` INTEGER NOT NULL,
                        `books_turnover_limit_paise` INTEGER NOT NULL,
                        `books_income_limit_paise` INTEGER NOT NULL,
                        `depreciation_half_year_days` INTEGER NOT NULL,
                        `cess_bps` INTEGER NOT NULL,
                        `rebate_limit_new_paise` INTEGER NOT NULL,
                        `rebate_limit_old_paise` INTEGER NOT NULL,
                        `surcharge_rules_json` TEXT NOT NULL,
                        `gst_reco_notes` TEXT NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_setting_company_id` ON `tax_setting` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_setting_fy_code` ON `tax_setting` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_setting_is_deleted` ON `tax_setting` (`is_deleted`)")

                // 2. law_section_map
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `law_section_map` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `concept_key` TEXT NOT NULL,
                        `concept_title` TEXT NOT NULL,
                        `section_1961` TEXT NOT NULL,
                        `section_2025` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_law_section_map_company_id` ON `law_section_map` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_law_section_map_concept_key` ON `law_section_map` (`concept_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_law_section_map_category` ON `law_section_map` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_law_section_map_is_deleted` ON `law_section_map` (`is_deleted`)")

                // 3. asset_block
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `asset_block` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `tax_rate_bps` INTEGER NOT NULL,
                        `book_rate_bps` INTEGER NOT NULL,
                        `default_method` TEXT NOT NULL,
                        `half_year_days` INTEGER NOT NULL,
                        `law_version` TEXT NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_asset_block_company_id` ON `asset_block` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_asset_block_code` ON `asset_block` (`code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_asset_block_is_deleted` ON `asset_block` (`is_deleted`)")

                // 4. fixed_asset
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fixed_asset` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `block_id` TEXT NOT NULL,
                        `block_name` TEXT NOT NULL,
                        `purchase_date_ms` INTEGER NOT NULL,
                        `put_to_use_date_ms` INTEGER NOT NULL,
                        `cost_paise` INTEGER NOT NULL,
                        `vendor_party_id` TEXT NOT NULL,
                        `vendor_name` TEXT NOT NULL,
                        `bill_txn_id` TEXT NOT NULL,
                        `bill_number` TEXT NOT NULL,
                        `depreciation_method` TEXT NOT NULL,
                        `book_rate_bps` INTEGER NOT NULL,
                        `tax_rate_bps` INTEGER NOT NULL,
                        `residual_value_paise` INTEGER NOT NULL,
                        `location` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `is_disposed` INTEGER NOT NULL,
                        `disposal_date_ms` INTEGER NOT NULL,
                        `disposal_value_paise` INTEGER NOT NULL,
                        `disposal_gain_loss_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fixed_asset_company_id` ON `fixed_asset` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fixed_asset_block_id` ON `fixed_asset` (`block_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fixed_asset_put_to_use_date_ms` ON `fixed_asset` (`put_to_use_date_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fixed_asset_is_disposed` ON `fixed_asset` (`is_disposed`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fixed_asset_is_deleted` ON `fixed_asset` (`is_deleted`)")

                // 5. depreciation_entry
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `depreciation_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `block_id` TEXT NOT NULL,
                        `block_name` TEXT NOT NULL,
                        `tax_rate_bps` INTEGER NOT NULL,
                        `opening_wdv_paise` INTEGER NOT NULL,
                        `additions_gte_180_paise` INTEGER NOT NULL,
                        `additions_lt_180_paise` INTEGER NOT NULL,
                        `disposals_paise` INTEGER NOT NULL,
                        `tax_depreciation_paise` INTEGER NOT NULL,
                        `book_depreciation_paise` INTEGER NOT NULL,
                        `closing_wdv_paise` INTEGER NOT NULL,
                        `is_manual_override` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_depreciation_entry_company_id` ON `depreciation_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_depreciation_entry_fy_code` ON `depreciation_entry` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_depreciation_entry_block_id` ON `depreciation_entry` (`block_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_depreciation_entry_is_deleted` ON `depreciation_entry` (`is_deleted`)")

                // 6. tds_section
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tds_section` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `section_1961` TEXT NOT NULL,
                        `section_2025` TEXT NOT NULL,
                        `nature` TEXT NOT NULL,
                        `rate_individual_bps` INTEGER NOT NULL,
                        `rate_company_bps` INTEGER NOT NULL,
                        `no_pan_rate_bps` INTEGER NOT NULL,
                        `single_threshold_paise` INTEGER NOT NULL,
                        `annual_threshold_paise` INTEGER NOT NULL,
                        `keywords_csv` TEXT NOT NULL,
                        `is_tcs` INTEGER NOT NULL,
                        `law_version` TEXT NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_section_company_id` ON `tds_section` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_section_code` ON `tds_section` (`code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_section_is_tcs` ON `tds_section` (`is_tcs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_section_is_deleted` ON `tds_section` (`is_deleted`)")

                // 7. tds_entry
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tds_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `party_pan` TEXT NOT NULL,
                        `section_code` TEXT NOT NULL,
                        `section_label` TEXT NOT NULL,
                        `entry_date_ms` INTEGER NOT NULL,
                        `gross_amount_paise` INTEGER NOT NULL,
                        `rate_bps` INTEGER NOT NULL,
                        `tds_amount_paise` INTEGER NOT NULL,
                        `certificate_or_challan_no` TEXT NOT NULL,
                        `deposit_date_ms` INTEGER NOT NULL,
                        `bsr_code` TEXT NOT NULL,
                        `source_txn_id` TEXT NOT NULL,
                        `source_expense_id` TEXT NOT NULL,
                        `form26as_ais_amount_paise` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_entry_company_id` ON `tds_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_entry_fy_code` ON `tds_entry` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_entry_direction` ON `tds_entry` (`direction`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_entry_party_id` ON `tds_entry` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_entry_section_code` ON `tds_entry` (`section_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tds_entry_is_deleted` ON `tds_entry` (`is_deleted`)")

                // 8. tcs_entry
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tcs_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `party_pan` TEXT NOT NULL,
                        `section_code` TEXT NOT NULL,
                        `section_label` TEXT NOT NULL,
                        `entry_date_ms` INTEGER NOT NULL,
                        `gross_amount_paise` INTEGER NOT NULL,
                        `rate_bps` INTEGER NOT NULL,
                        `tcs_amount_paise` INTEGER NOT NULL,
                        `challan_or_cert_no` TEXT NOT NULL,
                        `deposit_date_ms` INTEGER NOT NULL,
                        `form26as_ais_amount_paise` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tcs_entry_company_id` ON `tcs_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tcs_entry_fy_code` ON `tcs_entry` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tcs_entry_direction` ON `tcs_entry` (`direction`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tcs_entry_party_id` ON `tcs_entry` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tcs_entry_is_deleted` ON `tcs_entry` (`is_deleted`)")

                // 9. advance_tax_payment
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `advance_tax_payment` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `instalment_label` TEXT NOT NULL,
                        `payment_date_ms` INTEGER NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `bsr_code` TEXT NOT NULL,
                        `challan_serial_no` TEXT NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `posting_type` TEXT NOT NULL,
                        `capital_entry_id` TEXT NOT NULL,
                        `expense_id` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_tax_payment_company_id` ON `advance_tax_payment` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_tax_payment_fy_code` ON `advance_tax_payment` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_tax_payment_payment_date_ms` ON `advance_tax_payment` (`payment_date_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_tax_payment_is_deleted` ON `advance_tax_payment` (`is_deleted`)")

                // 10. tax_slab
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tax_slab` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `law_version` TEXT NOT NULL,
                        `constitution` TEXT NOT NULL,
                        `regime` TEXT NOT NULL,
                        `slab_order` INTEGER NOT NULL,
                        `from_paise` INTEGER NOT NULL,
                        `to_paise` INTEGER NOT NULL,
                        `rate_bps` INTEGER NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_slab_company_id` ON `tax_slab` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_slab_fy_code` ON `tax_slab` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_slab_regime` ON `tax_slab` (`regime`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_slab_constitution` ON `tax_slab` (`constitution`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_slab_is_deleted` ON `tax_slab` (`is_deleted`)")

                // 11. tax_instalment_date
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tax_instalment_date` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `law_version` TEXT NOT NULL,
                        `scheme_type` TEXT NOT NULL,
                        `instalment_order` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `due_month` INTEGER NOT NULL,
                        `due_day` INTEGER NOT NULL,
                        `due_year_offset` INTEGER NOT NULL,
                        `cumulative_pct_bps` INTEGER NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_instalment_date_company_id` ON `tax_instalment_date` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_instalment_date_scheme_type` ON `tax_instalment_date` (`scheme_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_instalment_date_instalment_order` ON `tax_instalment_date` (`instalment_order`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tax_instalment_date_is_deleted` ON `tax_instalment_date` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v11 to v12 (Step 7B-1).
         * Adds sold_by on txn and creates opening_balance, capital_entry,
         * account_head_mapping, fy_closing_snapshot, and report_favourite tables.
         */
        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `txn` ADD COLUMN `sold_by` TEXT NOT NULL DEFAULT ''")

                // 1. opening_balance
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `opening_balance` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `as_of_date_ms` INTEGER NOT NULL,
                        `head_type` TEXT NOT NULL,
                        `account_ref_id` TEXT NOT NULL,
                        `account_name` TEXT NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `side` TEXT NOT NULL,
                        `depreciation_rate_bps` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opening_balance_company_id` ON `opening_balance` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opening_balance_fy_code` ON `opening_balance` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opening_balance_head_type` ON `opening_balance` (`head_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opening_balance_account_ref_id` ON `opening_balance` (`account_ref_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_opening_balance_is_deleted` ON `opening_balance` (`is_deleted`)")

                // 2. capital_entry
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `capital_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `entry_date_ms` INTEGER NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_capital_entry_company_id` ON `capital_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_capital_entry_entry_type` ON `capital_entry` (`entry_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_capital_entry_entry_date_ms` ON `capital_entry` (`entry_date_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_capital_entry_bank_account_id` ON `capital_entry` (`bank_account_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_capital_entry_is_deleted` ON `capital_entry` (`is_deleted`)")

                // 3. account_head_mapping
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `account_head_mapping` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `source_key` TEXT NOT NULL,
                        `account_head` TEXT NOT NULL,
                        `statement_section` TEXT NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_head_mapping_company_id` ON `account_head_mapping` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_head_mapping_source_type` ON `account_head_mapping` (`source_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_head_mapping_source_key` ON `account_head_mapping` (`source_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_head_mapping_is_deleted` ON `account_head_mapping` (`is_deleted`)")

                // 4. fy_closing_snapshot
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fy_closing_snapshot` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `fy_code` TEXT NOT NULL,
                        `fy_start_ms` INTEGER NOT NULL,
                        `fy_end_ms` INTEGER NOT NULL,
                        `closed_at_ms` INTEGER NOT NULL,
                        `is_locked` INTEGER NOT NULL,
                        `closing_cash_paise` INTEGER NOT NULL,
                        `closing_bank_total_paise` INTEGER NOT NULL,
                        `closing_stock_paise` INTEGER NOT NULL,
                        `closing_debtors_paise` INTEGER NOT NULL,
                        `closing_creditors_paise` INTEGER NOT NULL,
                        `closing_loans_taken_paise` INTEGER NOT NULL,
                        `closing_loans_given_paise` INTEGER NOT NULL,
                        `closing_fixed_assets_paise` INTEGER NOT NULL,
                        `closing_gst_payable_paise` INTEGER NOT NULL,
                        `closing_gst_itc_paise` INTEGER NOT NULL,
                        `net_profit_paise` INTEGER NOT NULL,
                        `drawings_paise` INTEGER NOT NULL,
                        `capital_introduced_paise` INTEGER NOT NULL,
                        `closing_capital_paise` INTEGER NOT NULL,
                        `checklist_json` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fy_closing_snapshot_company_id` ON `fy_closing_snapshot` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fy_closing_snapshot_fy_code` ON `fy_closing_snapshot` (`fy_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fy_closing_snapshot_is_locked` ON `fy_closing_snapshot` (`is_locked`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_fy_closing_snapshot_is_deleted` ON `fy_closing_snapshot` (`is_deleted`)")

                // 5. report_favourite
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `report_favourite` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `report_id` TEXT NOT NULL,
                        `is_favourite` INTEGER NOT NULL,
                        `last_opened_at_ms` INTEGER NOT NULL,
                        `open_count` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_report_favourite_company_id` ON `report_favourite` (`company_id`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_report_favourite_company_id_report_id` ON `report_favourite` (`company_id`, `report_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_report_favourite_last_opened_at_ms` ON `report_favourite` (`last_opened_at_ms`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v10 to v11 (Step 7A-2).
         * Extends gst_setting and gst_return_snapshot and creates gst_due_date,
         * einvoice_info, eway_info, gstr2b_import, and gstr2b_row tables.
         */
        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Extend gst_setting with editable e-way threshold, state group, IFF, schema & 2B tolerance configs
                db.execSQL("ALTER TABLE `gst_setting` ADD COLUMN `eway_threshold_paise` INTEGER NOT NULL DEFAULT 5000000")
                db.execSQL("ALTER TABLE `gst_setting` ADD COLUMN `state_group` TEXT NOT NULL DEFAULT 'GROUP_1'")
                db.execSQL("ALTER TABLE `gst_setting` ADD COLUMN `use_iff_for_qrmp` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `gst_setting` ADD COLUMN `einvoice_schema_version` TEXT NOT NULL DEFAULT '1.1'")
                db.execSQL("ALTER TABLE `gst_setting` ADD COLUMN `eway_schema_version` TEXT NOT NULL DEFAULT '1.0.0421'")
                db.execSQL("ALTER TABLE `gst_setting` ADD COLUMN `gstr2b_date_window_days` INTEGER NOT NULL DEFAULT 7")
                db.execSQL("ALTER TABLE `gst_setting` ADD COLUMN `gstr2b_amount_tolerance_paise` INTEGER NOT NULL DEFAULT 500")

                // Extend gst_return_snapshot for post-filing change detection & GSTR-9 ITC head checks
                db.execSQL("ALTER TABLE `gst_return_snapshot` ADD COLUMN `doc_count` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gst_return_snapshot` ADD COLUMN `doc_fingerprint` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `gst_return_snapshot` ADD COLUMN `itc_igst_paise` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gst_return_snapshot` ADD COLUMN `itc_cgst_paise` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gst_return_snapshot` ADD COLUMN `itc_sgst_paise` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gst_return_snapshot` ADD COLUMN `itc_cess_paise` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `gst_return_snapshot` ADD COLUMN `doc_snapshots_json` TEXT NOT NULL DEFAULT '[]'")

                // 1. gst_due_date
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gst_due_date` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `return_type` TEXT NOT NULL,
                        `filing_frequency` TEXT NOT NULL,
                        `state_group` TEXT NOT NULL,
                        `due_day` INTEGER NOT NULL,
                        `due_month_offset` INTEGER NOT NULL,
                        `annual_due_month` INTEGER NOT NULL,
                        `annual_due_day` INTEGER NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_due_date_company_id` ON `gst_due_date` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_due_date_return_type` ON `gst_due_date` (`return_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_due_date_filing_frequency` ON `gst_due_date` (`filing_frequency`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_due_date_state_group` ON `gst_due_date` (`state_group`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_due_date_is_deleted` ON `gst_due_date` (`is_deleted`)")

                // 2. einvoice_info
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `einvoice_info` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `txn_id` TEXT NOT NULL,
                        `doc_number` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `irn` TEXT NOT NULL,
                        `ack_no` TEXT NOT NULL,
                        `ack_date_ms` INTEGER NOT NULL,
                        `signed_qr_text` TEXT NOT NULL,
                        `schema_version` TEXT NOT NULL,
                        `last_json_file_name` TEXT NOT NULL,
                        `json_exported_at_ms` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_einvoice_info_company_id` ON `einvoice_info` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_einvoice_info_txn_id` ON `einvoice_info` (`txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_einvoice_info_status` ON `einvoice_info` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_einvoice_info_irn` ON `einvoice_info` (`irn`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_einvoice_info_is_deleted` ON `einvoice_info` (`is_deleted`)")

                // 3. eway_info
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `eway_info` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `txn_id` TEXT NOT NULL,
                        `doc_number` TEXT NOT NULL,
                        `eway_bill_no` TEXT NOT NULL,
                        `eway_bill_date_ms` INTEGER NOT NULL,
                        `valid_until_ms` INTEGER NOT NULL,
                        `transporter_name` TEXT NOT NULL,
                        `transporter_id` TEXT NOT NULL,
                        `vehicle_no` TEXT NOT NULL,
                        `transport_mode` TEXT NOT NULL,
                        `distance_km` INTEGER NOT NULL,
                        `from_place` TEXT NOT NULL,
                        `from_pincode` TEXT NOT NULL,
                        `from_state_code` TEXT NOT NULL,
                        `to_place` TEXT NOT NULL,
                        `to_pincode` TEXT NOT NULL,
                        `to_state_code` TEXT NOT NULL,
                        `supply_type` TEXT NOT NULL,
                        `sub_supply_type` TEXT NOT NULL,
                        `schema_version` TEXT NOT NULL,
                        `last_json_file_name` TEXT NOT NULL,
                        `json_exported_at_ms` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eway_info_company_id` ON `eway_info` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eway_info_txn_id` ON `eway_info` (`txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eway_info_eway_bill_no` ON `eway_info` (`eway_bill_no`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eway_info_valid_until_ms` ON `eway_info` (`valid_until_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_eway_info_is_deleted` ON `eway_info` (`is_deleted`)")

                // 4. gstr2b_import
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gstr2b_import` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `period_key` TEXT NOT NULL,
                        `period_label` TEXT NOT NULL,
                        `file_name` TEXT NOT NULL,
                        `file_format` TEXT NOT NULL,
                        `imported_at_ms` INTEGER NOT NULL,
                        `total_rows` INTEGER NOT NULL,
                        `matched_count` INTEGER NOT NULL,
                        `mismatch_count` INTEGER NOT NULL,
                        `portal_only_count` INTEGER NOT NULL,
                        `books_only_count` INTEGER NOT NULL,
                        `portal_itc_paise` INTEGER NOT NULL,
                        `books_itc_paise` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_import_company_id` ON `gstr2b_import` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_import_period_key` ON `gstr2b_import` (`period_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_import_imported_at_ms` ON `gstr2b_import` (`imported_at_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_import_is_deleted` ON `gstr2b_import` (`is_deleted`)")

                // 5. gstr2b_row
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gstr2b_row` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `import_id` TEXT NOT NULL,
                        `period_key` TEXT NOT NULL,
                        `supplier_gstin` TEXT NOT NULL,
                        `supplier_name` TEXT NOT NULL,
                        `invoice_number` TEXT NOT NULL,
                        `normalized_invoice_no` TEXT NOT NULL,
                        `invoice_date_ms` INTEGER NOT NULL,
                        `invoice_type` TEXT NOT NULL,
                        `pos_state_code` TEXT NOT NULL,
                        `is_reverse_charge` INTEGER NOT NULL,
                        `taxable_paise` INTEGER NOT NULL,
                        `igst_paise` INTEGER NOT NULL,
                        `cgst_paise` INTEGER NOT NULL,
                        `sgst_paise` INTEGER NOT NULL,
                        `cess_paise` INTEGER NOT NULL,
                        `itc_available_flag` TEXT NOT NULL,
                        `match_status` TEXT NOT NULL,
                        `matched_txn_id` TEXT NOT NULL,
                        `books_taxable_paise` INTEGER NOT NULL,
                        `books_igst_paise` INTEGER NOT NULL,
                        `books_cgst_paise` INTEGER NOT NULL,
                        `books_sgst_paise` INTEGER NOT NULL,
                        `books_cess_paise` INTEGER NOT NULL,
                        `taxable_diff_paise` INTEGER NOT NULL,
                        `tax_diff_paise` INTEGER NOT NULL,
                        `action_taken` TEXT NOT NULL,
                        `itc_eligible` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_row_company_id` ON `gstr2b_row` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_row_import_id` ON `gstr2b_row` (`import_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_row_period_key` ON `gstr2b_row` (`period_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_row_match_status` ON `gstr2b_row` (`match_status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_row_matched_txn_id` ON `gstr2b_row` (`matched_txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_row_supplier_gstin` ON `gstr2b_row` (`supplier_gstin`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gstr2b_row_is_deleted` ON `gstr2b_row` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v9 to v10 (Step 7A-1).
         * Creates gst_setting, gst_return_snapshot, and gst_export_log tables.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. gst_setting
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gst_setting` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `registration_type` TEXT NOT NULL,
                        `gstin` TEXT NOT NULL,
                        `state_code` TEXT NOT NULL,
                        `state_name` TEXT NOT NULL,
                        `pan` TEXT NOT NULL,
                        `filing_frequency` TEXT NOT NULL,
                        `turnover_bracket` TEXT NOT NULL,
                        `hsn_digits_up_to_5cr` INTEGER NOT NULL,
                        `hsn_digits_above_5cr` INTEGER NOT NULL,
                        `hsn_mandatory_b2c` INTEGER NOT NULL,
                        `composition_rate_bps` INTEGER NOT NULL,
                        `b2cl_threshold_paise` INTEGER NOT NULL,
                        `e_invoice_applicable` INTEGER NOT NULL,
                        `reverse_charge_default` INTEGER NOT NULL,
                        `fy_start_month` INTEGER NOT NULL,
                        `gstr1_monthly_due_day` INTEGER NOT NULL,
                        `gstr1_quarterly_due_day` INTEGER NOT NULL,
                        `gstr3b_monthly_due_day` INTEGER NOT NULL,
                        `gstr3b_quarterly_due_day` INTEGER NOT NULL,
                        `cmp08_due_day` INTEGER NOT NULL,
                        `set_off_order` TEXT NOT NULL,
                        `gstr1_schema_version` TEXT NOT NULL,
                        `gstr3b_schema_version` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_setting_company_id` ON `gst_setting` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_setting_effective_from_ms` ON `gst_setting` (`effective_from_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_setting_is_active` ON `gst_setting` (`is_active`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_setting_is_deleted` ON `gst_setting` (`is_deleted`)")

                // 2. gst_return_snapshot
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gst_return_snapshot` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `period_key` TEXT NOT NULL,
                        `period_label` TEXT NOT NULL,
                        `return_type` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `arn` TEXT NOT NULL,
                        `filed_date_ms` INTEGER NOT NULL,
                        `taxable_total_paise` INTEGER NOT NULL,
                        `cgst_total_paise` INTEGER NOT NULL,
                        `sgst_total_paise` INTEGER NOT NULL,
                        `igst_total_paise` INTEGER NOT NULL,
                        `cess_total_paise` INTEGER NOT NULL,
                        `itc_total_paise` INTEGER NOT NULL,
                        `net_cash_payable_paise` INTEGER NOT NULL,
                        `summary_json` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_return_snapshot_company_id` ON `gst_return_snapshot` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_return_snapshot_period_key` ON `gst_return_snapshot` (`period_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_return_snapshot_return_type` ON `gst_return_snapshot` (`return_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_return_snapshot_status` ON `gst_return_snapshot` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_return_snapshot_is_deleted` ON `gst_return_snapshot` (`is_deleted`)")

                // 3. gst_export_log
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `gst_export_log` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `period_key` TEXT NOT NULL,
                        `period_label` TEXT NOT NULL,
                        `return_type` TEXT NOT NULL,
                        `export_format` TEXT NOT NULL,
                        `schema_version` TEXT NOT NULL,
                        `file_name` TEXT NOT NULL,
                        `file_uri` TEXT NOT NULL,
                        `record_count` INTEGER NOT NULL,
                        `error_count` INTEGER NOT NULL,
                        `warning_count` INTEGER NOT NULL,
                        `exported_anyway` INTEGER NOT NULL,
                        `exported_at` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_export_log_company_id` ON `gst_export_log` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_export_log_period_key` ON `gst_export_log` (`period_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_export_log_return_type` ON `gst_export_log` (`return_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_export_log_exported_at` ON `gst_export_log` (`exported_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_gst_export_log_is_deleted` ON `gst_export_log` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v8 to v9 (Step 6B).
         * Creates payroll_setting, payroll_run, payroll_line, payroll_payment,
         * advance_loan, advance_recovery, and payslip tables.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. payroll_setting
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payroll_setting` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `working_days_mode` TEXT NOT NULL,
                        `pay_holidays` INTEGER NOT NULL,
                        `pay_weekly_offs` INTEGER NOT NULL,
                        `work_hours_per_day` INTEGER NOT NULL,
                        `overtime_multiplier_bps` INTEGER NOT NULL,
                        `late_days_per_half_day` INTEGER NOT NULL,
                        `payday_of_month` INTEGER NOT NULL,
                        `pf_enabled` INTEGER NOT NULL,
                        `pf_employee_bps` INTEGER NOT NULL,
                        `pf_employer_bps` INTEGER NOT NULL,
                        `pf_wage_ceiling_paise` INTEGER NOT NULL,
                        `esi_enabled` INTEGER NOT NULL,
                        `esi_employee_bps` INTEGER NOT NULL,
                        `esi_employer_bps` INTEGER NOT NULL,
                        `esi_gross_ceiling_paise` INTEGER NOT NULL,
                        `pt_enabled` INTEGER NOT NULL,
                        `pt_slabs_json` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_setting_company_id` ON `payroll_setting` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_setting_effective_from_ms` ON `payroll_setting` (`effective_from_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_setting_is_active` ON `payroll_setting` (`is_active`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_setting_is_deleted` ON `payroll_setting` (`is_deleted`)")

                // 2. payroll_run
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payroll_run` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `year_number` INTEGER NOT NULL,
                        `month_number` INTEGER NOT NULL,
                        `working_days_mode` TEXT NOT NULL,
                        `working_days_in_month` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `employee_count` INTEGER NOT NULL,
                        `total_gross_paise` INTEGER NOT NULL,
                        `total_deductions_paise` INTEGER NOT NULL,
                        `total_net_paise` INTEGER NOT NULL,
                        `total_paid_paise` INTEGER NOT NULL,
                        `total_pending_paise` INTEGER NOT NULL,
                        `approved_at` INTEGER NOT NULL,
                        `approved_by` TEXT NOT NULL,
                        `unlock_reason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_run_company_id` ON `payroll_run` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_run_month_key` ON `payroll_run` (`month_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_run_status` ON `payroll_run` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_run_is_deleted` ON `payroll_run` (`is_deleted`)")

                // 3. payroll_line
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payroll_line` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `payroll_run_id` TEXT NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_code` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `department` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `salary_type` TEXT NOT NULL,
                        `working_days` INTEGER NOT NULL,
                        `present_days_x10` INTEGER NOT NULL,
                        `paid_leave_days_x10` INTEGER NOT NULL,
                        `unpaid_leave_days_x10` INTEGER NOT NULL,
                        `holiday_days_x10` INTEGER NOT NULL,
                        `weekly_off_days_x10` INTEGER NOT NULL,
                        `absent_days_x10` INTEGER NOT NULL,
                        `half_days` INTEGER NOT NULL,
                        `late_days` INTEGER NOT NULL,
                        `payable_days_x10` INTEGER NOT NULL,
                        `units_worked_x10` INTEGER NOT NULL,
                        `overtime_minutes` INTEGER NOT NULL,
                        `basic_pay_paise` INTEGER NOT NULL,
                        `earned_basic_paise` INTEGER NOT NULL,
                        `hra_paise` INTEGER NOT NULL,
                        `other_allowances_paise` INTEGER NOT NULL,
                        `overtime_pay_paise` INTEGER NOT NULL,
                        `bonus_paise` INTEGER NOT NULL,
                        `incentive_paise` INTEGER NOT NULL,
                        `arrears_paise` INTEGER NOT NULL,
                        `gross_earnings_paise` INTEGER NOT NULL,
                        `pf_employee_paise` INTEGER NOT NULL,
                        `pf_employer_paise` INTEGER NOT NULL,
                        `esi_employee_paise` INTEGER NOT NULL,
                        `esi_employer_paise` INTEGER NOT NULL,
                        `pt_paise` INTEGER NOT NULL,
                        `tds_paise` INTEGER NOT NULL,
                        `other_deductions_paise` INTEGER NOT NULL,
                        `advance_recovery_paise` INTEGER NOT NULL,
                        `total_deductions_paise` INTEGER NOT NULL,
                        `round_off_paise` INTEGER NOT NULL,
                        `net_pay_paise` INTEGER NOT NULL,
                        `paid_paise` INTEGER NOT NULL,
                        `pending_paise` INTEGER NOT NULL,
                        `earnings_breakdown_json` TEXT NOT NULL,
                        `deductions_breakdown_json` TEXT NOT NULL,
                        `line_status` TEXT NOT NULL,
                        `payment_status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_line_company_id` ON `payroll_line` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_line_payroll_run_id` ON `payroll_line` (`payroll_run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_line_employee_id` ON `payroll_line` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_line_month_key` ON `payroll_line` (`month_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_line_line_status` ON `payroll_line` (`line_status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_line_payment_status` ON `payroll_line` (`payment_status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_line_is_deleted` ON `payroll_line` (`is_deleted`)")

                // 4. payroll_payment
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payroll_payment` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `payroll_run_id` TEXT NOT NULL,
                        `payroll_line_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `payment_date_ms` INTEGER NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `expense_id` TEXT NOT NULL,
                        `is_reversed` INTEGER NOT NULL,
                        `reversed_at` INTEGER NOT NULL,
                        `reversal_reason` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_company_id` ON `payroll_payment` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_payroll_run_id` ON `payroll_payment` (`payroll_run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_payroll_line_id` ON `payroll_payment` (`payroll_line_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_employee_id` ON `payroll_payment` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_month_key` ON `payroll_payment` (`month_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_payment_date_ms` ON `payroll_payment` (`payment_date_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_is_reversed` ON `payroll_payment` (`is_reversed`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payroll_payment_is_deleted` ON `payroll_payment` (`is_deleted`)")

                // 5. advance_loan
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `advance_loan` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_code` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `department` TEXT NOT NULL,
                        `advance_date_ms` INTEGER NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `recovered_paise` INTEGER NOT NULL,
                        `remaining_paise` INTEGER NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `recovery_plan` TEXT NOT NULL,
                        `emi_amount_paise` INTEGER NOT NULL,
                        `custom_schedule_json` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_loan_company_id` ON `advance_loan` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_loan_employee_id` ON `advance_loan` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_loan_status` ON `advance_loan` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_loan_advance_date_ms` ON `advance_loan` (`advance_date_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_loan_is_deleted` ON `advance_loan` (`is_deleted`)")

                // 6. advance_recovery
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `advance_recovery` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `advance_loan_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `payroll_run_id` TEXT NOT NULL,
                        `payroll_line_id` TEXT NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `recovery_date_ms` INTEGER NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `recovery_source` TEXT NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_recovery_company_id` ON `advance_recovery` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_recovery_advance_loan_id` ON `advance_recovery` (`advance_loan_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_recovery_employee_id` ON `advance_recovery` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_recovery_payroll_run_id` ON `advance_recovery` (`payroll_run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_recovery_payroll_line_id` ON `advance_recovery` (`payroll_line_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_recovery_month_key` ON `advance_recovery` (`month_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_advance_recovery_is_deleted` ON `advance_recovery` (`is_deleted`)")

                // 7. payslip
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payslip` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `payroll_run_id` TEXT NOT NULL,
                        `payroll_line_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_code` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `department` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `payslip_number` TEXT NOT NULL,
                        `working_days` INTEGER NOT NULL,
                        `present_days_x10` INTEGER NOT NULL,
                        `paid_leave_days_x10` INTEGER NOT NULL,
                        `unpaid_leave_days_x10` INTEGER NOT NULL,
                        `overtime_minutes` INTEGER NOT NULL,
                        `gross_earnings_paise` INTEGER NOT NULL,
                        `total_deductions_paise` INTEGER NOT NULL,
                        `net_pay_paise` INTEGER NOT NULL,
                        `earnings_json` TEXT NOT NULL,
                        `deductions_json` TEXT NOT NULL,
                        `bank_name` TEXT NOT NULL,
                        `bank_account_masked` TEXT NOT NULL,
                        `bank_ifsc` TEXT NOT NULL,
                        `pan_number` TEXT NOT NULL,
                        `payment_status` TEXT NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `payment_date_ms` INTEGER NOT NULL,
                        `payment_reference` TEXT NOT NULL,
                        `pdf_file_path` TEXT NOT NULL,
                        `generated_at` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payslip_company_id` ON `payslip` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payslip_payroll_run_id` ON `payslip` (`payroll_run_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payslip_payroll_line_id` ON `payslip` (`payroll_line_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payslip_employee_id` ON `payslip` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payslip_month_key` ON `payslip` (`month_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payslip_is_deleted` ON `payslip` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v7 to v8 (Step 6A).
         * Creates employee, employee_document, salary_structure, attendance,
         * leave_type, leave_balance, leave_request, and holiday tables.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. employee
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `employee` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `employee_code` TEXT NOT NULL,
                        `full_name` TEXT NOT NULL,
                        `photo_uri` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `dob_ms` INTEGER NOT NULL,
                        `gender` TEXT NOT NULL,
                        `emergency_contact_name` TEXT NOT NULL,
                        `emergency_contact_phone` TEXT NOT NULL,
                        `department` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `joining_date_ms` INTEGER NOT NULL,
                        `probation_end_ms` INTEGER NOT NULL,
                        `shift_timing` TEXT NOT NULL,
                        `weekly_off_days_csv` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `salary_type` TEXT NOT NULL,
                        `basic_pay_paise` INTEGER NOT NULL,
                        `monthly_gross_paise` INTEGER NOT NULL,
                        `monthly_net_paise` INTEGER NOT NULL,
                        `bank_name` TEXT NOT NULL,
                        `bank_account_no` TEXT NOT NULL,
                        `bank_ifsc` TEXT NOT NULL,
                        `upi_id` TEXT NOT NULL,
                        `default_payment_mode` TEXT NOT NULL,
                        `pan_number` TEXT NOT NULL,
                        `aadhaar_number` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_company_id` ON `employee` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_employee_code` ON `employee` (`employee_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_department` ON `employee` (`department`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_status` ON `employee` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_salary_type` ON `employee` (`salary_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_is_deleted` ON `employee` (`is_deleted`)")

                // 2. employee_document
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `employee_document` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `doc_type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `file_uri` TEXT NOT NULL,
                        `mime_type` TEXT NOT NULL,
                        `file_size_bytes` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_document_company_id` ON `employee_document` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_document_employee_id` ON `employee_document` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_document_doc_type` ON `employee_document` (`doc_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_employee_document_is_deleted` ON `employee_document` (`is_deleted`)")

                // 3. salary_structure
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `salary_structure` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `effective_from_ms` INTEGER NOT NULL,
                        `salary_type` TEXT NOT NULL,
                        `basic_pay_paise` INTEGER NOT NULL,
                        `allowances_json` TEXT NOT NULL,
                        `deductions_json` TEXT NOT NULL,
                        `gross_pay_paise` INTEGER NOT NULL,
                        `total_deductions_paise` INTEGER NOT NULL,
                        `net_pay_paise` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_salary_structure_company_id` ON `salary_structure` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_salary_structure_employee_id` ON `salary_structure` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_salary_structure_effective_from_ms` ON `salary_structure` (`effective_from_ms`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_salary_structure_is_deleted` ON `salary_structure` (`is_deleted`)")

                // 4. attendance
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `attendance` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `attendance_date_ms` INTEGER NOT NULL,
                        `date_key` INTEGER NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `leave_type_id` TEXT NOT NULL,
                        `check_in_time` TEXT NOT NULL,
                        `check_out_time` TEXT NOT NULL,
                        `overtime_minutes` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_company_id` ON `attendance` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_employee_id` ON `attendance` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_date_key` ON `attendance` (`date_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_month_key` ON `attendance` (`month_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_status` ON `attendance` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_is_deleted` ON `attendance` (`is_deleted`)")

                // 5. leave_type
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `leave_type` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `yearly_quota_days_x10` INTEGER NOT NULL,
                        `is_paid` INTEGER NOT NULL,
                        `is_system_default` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_type_company_id` ON `leave_type` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_type_is_active` ON `leave_type` (`is_active`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_type_is_deleted` ON `leave_type` (`is_deleted`)")

                // 6. leave_balance
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `leave_balance` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `leave_type_id` TEXT NOT NULL,
                        `year_number` INTEGER NOT NULL,
                        `allocated_days_x10` INTEGER NOT NULL,
                        `used_days_x10` INTEGER NOT NULL,
                        `carry_forward_days_x10` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_balance_company_id` ON `leave_balance` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_balance_employee_id` ON `leave_balance` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_balance_leave_type_id` ON `leave_balance` (`leave_type_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_balance_year_number` ON `leave_balance` (`year_number`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_balance_is_deleted` ON `leave_balance` (`is_deleted`)")

                // 7. leave_request
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `leave_request` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `employee_id` TEXT NOT NULL,
                        `employee_name` TEXT NOT NULL,
                        `leave_type_id` TEXT NOT NULL,
                        `leave_type_name` TEXT NOT NULL,
                        `start_date_key` INTEGER NOT NULL,
                        `end_date_key` INTEGER NOT NULL,
                        `start_date_ms` INTEGER NOT NULL,
                        `end_date_ms` INTEGER NOT NULL,
                        `days_x10` INTEGER NOT NULL,
                        `is_paid` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_request_company_id` ON `leave_request` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_request_employee_id` ON `leave_request` (`employee_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_request_leave_type_id` ON `leave_request` (`leave_type_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_request_status` ON `leave_request` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_leave_request_is_deleted` ON `leave_request` (`is_deleted`)")

                // 8. holiday
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `holiday` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `holiday_date_ms` INTEGER NOT NULL,
                        `date_key` INTEGER NOT NULL,
                        `year_number` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `holiday_type` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_holiday_company_id` ON `holiday` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_holiday_date_key` ON `holiday` (`date_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_holiday_year_number` ON `holiday` (`year_number`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_holiday_is_deleted` ON `holiday` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v6 to v7 (Step 5B).
         * Creates expense_category, expense, other_income, budget, loan, loan_schedule
         * and adds recurring-expense columns to recurring_template.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Extend existing recurring_template for recurring expenses
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `category_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `category_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `payment_mode` TEXT NOT NULL DEFAULT 'CASH'")
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `bank_account_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `bank_account_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `posting_mode` TEXT NOT NULL DEFAULT 'ASK_ME'")
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `is_gst_enabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `recurring_template` ADD COLUMN `itc_eligible` INTEGER NOT NULL DEFAULT 0")

                // 1. expense_category
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expense_category` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `icon_key` TEXT NOT NULL,
                        `color_hex` TEXT NOT NULL,
                        `is_system_default` INTEGER NOT NULL,
                        `is_payroll_linked` INTEGER NOT NULL,
                        `sort_order` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_category_company_id` ON `expense_category` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_category_name` ON `expense_category` (`name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_category_is_active` ON `expense_category` (`is_active`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_category_is_deleted` ON `expense_category` (`is_deleted`)")

                // 2. expense
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `expense` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `expense_number` TEXT NOT NULL,
                        `expense_date` INTEGER NOT NULL,
                        `category_id` TEXT NOT NULL,
                        `category_name` TEXT NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `taxable_paise` INTEGER NOT NULL,
                        `is_gst_enabled` INTEGER NOT NULL,
                        `gst_rate_bps` INTEGER NOT NULL,
                        `cgst_paise` INTEGER NOT NULL,
                        `sgst_paise` INTEGER NOT NULL,
                        `igst_paise` INTEGER NOT NULL,
                        `gst_total_paise` INTEGER NOT NULL,
                        `itc_eligible` INTEGER NOT NULL,
                        `vendor_party_id` TEXT NOT NULL,
                        `vendor_name` TEXT NOT NULL,
                        `vendor_gstin` TEXT NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `bill_number` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `receipt_photo_uri` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `source_id` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_company_id` ON `expense` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_expense_date` ON `expense` (`expense_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_category_id` ON `expense` (`category_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_vendor_party_id` ON `expense` (`vendor_party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_payment_mode` ON `expense` (`payment_mode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_source_id` ON `expense` (`source_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_is_deleted` ON `expense` (`is_deleted`)")

                // 3. other_income
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `other_income` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `income_number` TEXT NOT NULL,
                        `income_date` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `taxable_paise` INTEGER NOT NULL,
                        `is_gst_enabled` INTEGER NOT NULL,
                        `gst_rate_bps` INTEGER NOT NULL,
                        `cgst_paise` INTEGER NOT NULL,
                        `sgst_paise` INTEGER NOT NULL,
                        `igst_paise` INTEGER NOT NULL,
                        `gst_total_paise` INTEGER NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_other_income_company_id` ON `other_income` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_other_income_income_date` ON `other_income` (`income_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_other_income_category` ON `other_income` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_other_income_party_id` ON `other_income` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_other_income_is_deleted` ON `other_income` (`is_deleted`)")

                // 4. budget
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budget` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `category_id` TEXT NOT NULL,
                        `category_name` TEXT NOT NULL,
                        `month_key` TEXT NOT NULL,
                        `monthly_limit_paise` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_company_id` ON `budget` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_category_id` ON `budget` (`category_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_month_key` ON `budget` (`month_key`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_is_deleted` ON `budget` (`is_deleted`)")

                // 5. loan
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loan` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `loan_name` TEXT NOT NULL,
                        `loan_type` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `principal_paise` INTEGER NOT NULL,
                        `interest_rate_bps` INTEGER NOT NULL,
                        `interest_type` TEXT NOT NULL,
                        `start_date` INTEGER NOT NULL,
                        `tenure_months` INTEGER NOT NULL,
                        `emi_amount_paise` INTEGER NOT NULL,
                        `payment_day` INTEGER NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `outstanding_principal_paise` INTEGER NOT NULL,
                        `total_interest_paise` INTEGER NOT NULL,
                        `total_paid_principal_paise` INTEGER NOT NULL,
                        `total_paid_interest_paise` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_company_id` ON `loan` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_loan_type` ON `loan` (`loan_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_status` ON `loan` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_is_deleted` ON `loan` (`is_deleted`)")

                // 6. loan_schedule
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loan_schedule` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `loan_id` TEXT NOT NULL,
                        `installment_no` INTEGER NOT NULL,
                        `due_date` INTEGER NOT NULL,
                        `opening_principal_paise` INTEGER NOT NULL,
                        `principal_component_paise` INTEGER NOT NULL,
                        `interest_component_paise` INTEGER NOT NULL,
                        `emi_amount_paise` INTEGER NOT NULL,
                        `closing_principal_paise` INTEGER NOT NULL,
                        `paid_amount_paise` INTEGER NOT NULL,
                        `paid_date` INTEGER NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `cash_entry_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_schedule_company_id` ON `loan_schedule` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_schedule_loan_id` ON `loan_schedule` (`loan_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_schedule_due_date` ON `loan_schedule` (`due_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_schedule_status` ON `loan_schedule` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_schedule_is_deleted` ON `loan_schedule` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v5 to v6 (Step 5A).
         * Creates bank_account, cash_entry, bank_entry, bank_reconciliation tables
         * and adds bank_account_id / bank_account_name columns to payment & cheque.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `payment` ADD COLUMN `bank_account_id` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `payment` ADD COLUMN `bank_account_name` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `cheque` ADD COLUMN `bank_account_id` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bank_account` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `account_name` TEXT NOT NULL,
                        `bank_name` TEXT NOT NULL,
                        `account_number` TEXT NOT NULL,
                        `ifsc_code` TEXT NOT NULL,
                        `opening_balance_paise` INTEGER NOT NULL,
                        `opening_date` INTEGER NOT NULL,
                        `upi_id` TEXT NOT NULL,
                        `is_default` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_account_company_id` ON `bank_account` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_account_is_default` ON `bank_account` (`is_default`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_account_is_active` ON `bank_account` (`is_active`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_account_is_deleted` ON `bank_account` (`is_deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cash_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `entry_number` TEXT NOT NULL,
                        `entry_date` INTEGER NOT NULL,
                        `direction` TEXT NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `source_id` TEXT NOT NULL,
                        `source_number` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `adjustment_reason` TEXT NOT NULL,
                        `attachment_uri` TEXT NOT NULL,
                        `transfer_group_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_entry_company_id` ON `cash_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_entry_entry_date` ON `cash_entry` (`entry_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_entry_entry_type` ON `cash_entry` (`entry_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_entry_party_id` ON `cash_entry` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_entry_source_id` ON `cash_entry` (`source_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_entry_transfer_group_id` ON `cash_entry` (`transfer_group_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cash_entry_is_deleted` ON `cash_entry` (`is_deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bank_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_account_name` TEXT NOT NULL,
                        `entry_number` TEXT NOT NULL,
                        `entry_date` INTEGER NOT NULL,
                        `direction` TEXT NOT NULL,
                        `entry_type` TEXT NOT NULL,
                        `payment_mode` TEXT NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `category` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `source_id` TEXT NOT NULL,
                        `source_number` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `attachment_uri` TEXT NOT NULL,
                        `transfer_group_id` TEXT NOT NULL,
                        `reconciliation_status` TEXT NOT NULL,
                        `statement_date` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_company_id` ON `bank_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_bank_account_id` ON `bank_entry` (`bank_account_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_entry_date` ON `bank_entry` (`entry_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_entry_type` ON `bank_entry` (`entry_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_party_id` ON `bank_entry` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_source_id` ON `bank_entry` (`source_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_transfer_group_id` ON `bank_entry` (`transfer_group_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_reconciliation_status` ON `bank_entry` (`reconciliation_status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_entry_is_deleted` ON `bank_entry` (`is_deleted`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bank_reconciliation` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `bank_account_id` TEXT NOT NULL,
                        `bank_entry_id` TEXT NOT NULL,
                        `statement_date` INTEGER NOT NULL,
                        `statement_particulars` TEXT NOT NULL,
                        `statement_reference` TEXT NOT NULL,
                        `statement_amount_paise` INTEGER NOT NULL,
                        `direction` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `matched_at` INTEGER NOT NULL,
                        `import_batch_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_reconciliation_company_id` ON `bank_reconciliation` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_reconciliation_bank_account_id` ON `bank_reconciliation` (`bank_account_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_reconciliation_bank_entry_id` ON `bank_reconciliation` (`bank_entry_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_reconciliation_statement_date` ON `bank_reconciliation` (`statement_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_reconciliation_status` ON `bank_reconciliation` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bank_reconciliation_is_deleted` ON `bank_reconciliation` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v4 to v5.
         * Adds owner_name to company for the shareable Company Card and backups.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `company` ADD COLUMN `owner_name` TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * Explicit non-destructive Room migration from v3 to v4 (Step 4A).
         * Adds purchase/landed-cost/batch columns to txn & txn_line, plus
         * stock_cost_layer, production_entry, and production_material tables.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Add Step 4A purchase/landed-cost columns to txn
                db.execSQL("ALTER TABLE `txn` ADD COLUMN `supplier_bill_no` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `txn` ADD COLUMN `supplier_bill_date` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `txn` ADD COLUMN `itc_eligible` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `txn` ADD COLUMN `landed_cost_mode` TEXT NOT NULL DEFAULT 'BY_VALUE'")
                db.execSQL("ALTER TABLE `txn` ADD COLUMN `bill_photo_uri` TEXT NOT NULL DEFAULT ''")

                // 2. Add Step 4A per-line ITC, landed cost, and batch metadata columns to txn_line
                db.execSQL("ALTER TABLE `txn_line` ADD COLUMN `itc_eligible` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `txn_line` ADD COLUMN `landed_cost_paise` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `txn_line` ADD COLUMN `mfg_date` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `txn_line` ADD COLUMN `expiry_date` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `txn_line` ADD COLUMN `mrp_paise` INTEGER NOT NULL DEFAULT 0")

                // 3. Create stock_cost_layer (FIFO valuation & cost tracking)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_cost_layer` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `source_txn_id` TEXT NOT NULL,
                        `source_doc_number` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `layer_date` INTEGER NOT NULL,
                        `original_qty` INTEGER NOT NULL,
                        `remaining_qty` INTEGER NOT NULL,
                        `unit_cost_paise` INTEGER NOT NULL,
                        `batch_id` TEXT NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_cost_layer_company_id` ON `stock_cost_layer` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_cost_layer_item_id` ON `stock_cost_layer` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_cost_layer_source_txn_id` ON `stock_cost_layer` (`source_txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_cost_layer_layer_date` ON `stock_cost_layer` (`layer_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_cost_layer_is_deleted` ON `stock_cost_layer` (`is_deleted`)")

                // 4. Create production_entry (raw material to finished goods)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `production_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `voucher_number` TEXT NOT NULL,
                        `production_date` INTEGER NOT NULL,
                        `finished_item_id` TEXT NOT NULL,
                        `finished_item_name` TEXT NOT NULL,
                        `output_qty` INTEGER NOT NULL,
                        `output_unit` TEXT NOT NULL,
                        `total_material_cost_paise` INTEGER NOT NULL,
                        `overhead_cost_paise` INTEGER NOT NULL,
                        `total_cost_paise` INTEGER NOT NULL,
                        `unit_cost_paise` INTEGER NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `warehouse_name` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_entry_company_id` ON `production_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_entry_finished_item_id` ON `production_entry` (`finished_item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_entry_production_date` ON `production_entry` (`production_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_entry_is_deleted` ON `production_entry` (`is_deleted`)")

                // 5. Create production_material (consumed raw materials per production entry)
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `production_material` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `production_entry_id` TEXT NOT NULL,
                        `raw_item_id` TEXT NOT NULL,
                        `raw_item_name` TEXT NOT NULL,
                        `consumed_qty` INTEGER NOT NULL,
                        `unit` TEXT NOT NULL,
                        `unit_cost_paise` INTEGER NOT NULL,
                        `total_cost_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_material_company_id` ON `production_material` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_material_production_entry_id` ON `production_material` (`production_entry_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_material_raw_item_id` ON `production_material` (`raw_item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_production_material_is_deleted` ON `production_material` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v2 to v3.
         * Preserves all 29 v1+v2 tables and creates the 9 Step 3A tables.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. txn
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `txn` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `doc_type` TEXT NOT NULL,
                        `doc_number` TEXT NOT NULL,
                        `txn_date` INTEGER NOT NULL,
                        `due_date` INTEGER NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `party_gstin` TEXT NOT NULL,
                        `party_phone` TEXT NOT NULL,
                        `billing_address` TEXT NOT NULL,
                        `shipping_address` TEXT NOT NULL,
                        `place_of_supply_state_code` TEXT NOT NULL,
                        `place_of_supply_state_name` TEXT NOT NULL,
                        `supply_type` TEXT NOT NULL,
                        `classification` TEXT NOT NULL,
                        `is_reverse_charge` INTEGER NOT NULL,
                        `is_composition` INTEGER NOT NULL,
                        `gross_subtotal_paise` INTEGER NOT NULL,
                        `line_discount_total_paise` INTEGER NOT NULL,
                        `invoice_discount_bps` INTEGER NOT NULL,
                        `invoice_discount_paise` INTEGER NOT NULL,
                        `taxable_subtotal_paise` INTEGER NOT NULL,
                        `cgst_total_paise` INTEGER NOT NULL,
                        `sgst_total_paise` INTEGER NOT NULL,
                        `igst_total_paise` INTEGER NOT NULL,
                        `cess_total_paise` INTEGER NOT NULL,
                        `total_tax_paise` INTEGER NOT NULL,
                        `additional_charges_total_paise` INTEGER NOT NULL,
                        `tcs_bps` INTEGER NOT NULL,
                        `tcs_paise` INTEGER NOT NULL,
                        `tds_bps` INTEGER NOT NULL,
                        `tds_paise` INTEGER NOT NULL,
                        `round_off_paise` INTEGER NOT NULL,
                        `rounding_mode` TEXT NOT NULL,
                        `grand_total_paise` INTEGER NOT NULL,
                        `paid_amount_paise` INTEGER NOT NULL,
                        `balance_amount_paise` INTEGER NOT NULL,
                        `total_cost_paise` INTEGER NOT NULL,
                        `gross_profit_paise` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `cancel_reason` TEXT NOT NULL,
                        `payment_terms` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `terms_text` TEXT NOT NULL,
                        `signature_uri` TEXT NOT NULL,
                        `amount_in_words` TEXT NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `warehouse_name` TEXT NOT NULL,
                        `recurring_template_id` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_company_id` ON `txn` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_doc_type` ON `txn` (`doc_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_doc_number` ON `txn` (`doc_number`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_party_id` ON `txn` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_txn_date` ON `txn` (`txn_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_status` ON `txn` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_is_deleted` ON `txn` (`is_deleted`)")

                // 2. txn_line
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `txn_line` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `txn_id` TEXT NOT NULL,
                        `line_index` INTEGER NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `item_name` TEXT NOT NULL,
                        `item_code` TEXT NOT NULL,
                        `hsn_sac_code` TEXT NOT NULL,
                        `batch_id` TEXT NOT NULL,
                        `batch_number` TEXT NOT NULL,
                        `serial_numbers_csv` TEXT NOT NULL,
                        `qty` INTEGER NOT NULL,
                        `free_qty` INTEGER NOT NULL,
                        `unit` TEXT NOT NULL,
                        `unit_price_paise` INTEGER NOT NULL,
                        `purchase_cost_paise` INTEGER NOT NULL,
                        `tax_inclusive` INTEGER NOT NULL,
                        `discount_bps` INTEGER NOT NULL,
                        `discount_paise` INTEGER NOT NULL,
                        `tax_category` TEXT NOT NULL,
                        `tax_rate_bps` INTEGER NOT NULL,
                        `cess_bps` INTEGER NOT NULL,
                        `taxable_paise` INTEGER NOT NULL,
                        `cgst_paise` INTEGER NOT NULL,
                        `sgst_paise` INTEGER NOT NULL,
                        `igst_paise` INTEGER NOT NULL,
                        `cess_paise` INTEGER NOT NULL,
                        `line_total_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_line_company_id` ON `txn_line` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_line_txn_id` ON `txn_line` (`txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_line_item_id` ON `txn_line` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_line_hsn_sac_code` ON `txn_line` (`hsn_sac_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_line_is_deleted` ON `txn_line` (`is_deleted`)")

                // 3. txn_charge
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `txn_charge` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `txn_id` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `tax_rate_bps` INTEGER NOT NULL,
                        `cgst_paise` INTEGER NOT NULL,
                        `sgst_paise` INTEGER NOT NULL,
                        `igst_paise` INTEGER NOT NULL,
                        `total_charge_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_charge_company_id` ON `txn_charge` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_charge_txn_id` ON `txn_charge` (`txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_charge_is_deleted` ON `txn_charge` (`is_deleted`)")

                // 4. txn_tax_line
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `txn_tax_line` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `txn_id` TEXT NOT NULL,
                        `hsn_sac_code` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `uqc` TEXT NOT NULL,
                        `total_qty` INTEGER NOT NULL,
                        `taxable_paise` INTEGER NOT NULL,
                        `tax_rate_bps` INTEGER NOT NULL,
                        `cgst_paise` INTEGER NOT NULL,
                        `sgst_paise` INTEGER NOT NULL,
                        `igst_paise` INTEGER NOT NULL,
                        `cess_paise` INTEGER NOT NULL,
                        `total_tax_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_tax_line_company_id` ON `txn_tax_line` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_tax_line_txn_id` ON `txn_tax_line` (`txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_tax_line_hsn_sac_code` ON `txn_tax_line` (`hsn_sac_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_tax_line_is_deleted` ON `txn_tax_line` (`is_deleted`)")

                // 5. txn_link
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `txn_link` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `source_txn_id` TEXT NOT NULL,
                        `source_doc_type` TEXT NOT NULL,
                        `source_doc_number` TEXT NOT NULL,
                        `target_txn_id` TEXT NOT NULL,
                        `target_doc_type` TEXT NOT NULL,
                        `target_doc_number` TEXT NOT NULL,
                        `relationship` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_link_company_id` ON `txn_link` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_link_source_txn_id` ON `txn_link` (`source_txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_link_target_txn_id` ON `txn_link` (`target_txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_link_is_deleted` ON `txn_link` (`is_deleted`)")

                // 6. payment
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payment` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `payment_number` TEXT NOT NULL,
                        `payment_type` TEXT NOT NULL,
                        `payment_date` INTEGER NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `total_amount_paise` INTEGER NOT NULL,
                        `discount_paise` INTEGER NOT NULL,
                        `unallocated_advance_paise` INTEGER NOT NULL,
                        `primary_mode` TEXT NOT NULL,
                        `modes_split_json` TEXT NOT NULL,
                        `reference_no` TEXT NOT NULL,
                        `cheque_id` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_company_id` ON `payment` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_party_id` ON `payment` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_payment_date` ON `payment` (`payment_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_status` ON `payment` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_is_deleted` ON `payment` (`is_deleted`)")

                // 7. payment_allocation
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `payment_allocation` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `payment_id` TEXT NOT NULL,
                        `txn_id` TEXT NOT NULL,
                        `txn_doc_number` TEXT NOT NULL,
                        `allocated_amount_paise` INTEGER NOT NULL,
                        `discount_allowed_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocation_company_id` ON `payment_allocation` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocation_payment_id` ON `payment_allocation` (`payment_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocation_txn_id` ON `payment_allocation` (`txn_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_payment_allocation_is_deleted` ON `payment_allocation` (`is_deleted`)")

                // 8. cheque
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cheque` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `payment_id` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `cheque_type` TEXT NOT NULL,
                        `cheque_number` TEXT NOT NULL,
                        `bank_name` TEXT NOT NULL,
                        `ifsc_code` TEXT NOT NULL,
                        `cheque_date` INTEGER NOT NULL,
                        `due_date` INTEGER NOT NULL,
                        `amount_paise` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `deposited_date` INTEGER NOT NULL,
                        `cleared_or_bounced_date` INTEGER NOT NULL,
                        `bounce_charges_paise` INTEGER NOT NULL,
                        `bounce_reason` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cheque_company_id` ON `cheque` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cheque_payment_id` ON `cheque` (`payment_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cheque_party_id` ON `cheque` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cheque_status` ON `cheque` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cheque_due_date` ON `cheque` (`due_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cheque_is_deleted` ON `cheque` (`is_deleted`)")

                // 9. recurring_template
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recurring_template` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `template_title` TEXT NOT NULL,
                        `doc_type` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `party_name` TEXT NOT NULL,
                        `party_gstin` TEXT NOT NULL,
                        `place_of_supply_state_code` TEXT NOT NULL,
                        `place_of_supply_state_name` TEXT NOT NULL,
                        `frequency` TEXT NOT NULL,
                        `interval_days` INTEGER NOT NULL,
                        `next_run_date` INTEGER NOT NULL,
                        `last_generated_txn_id` TEXT NOT NULL,
                        `default_item_id` TEXT NOT NULL,
                        `default_item_name` TEXT NOT NULL,
                        `default_hsn_code` TEXT NOT NULL,
                        `default_qty` INTEGER NOT NULL,
                        `default_unit` TEXT NOT NULL,
                        `default_rate_paise` INTEGER NOT NULL,
                        `default_tax_rate_bps` INTEGER NOT NULL,
                        `estimated_grand_total_paise` INTEGER NOT NULL,
                        `auto_notify` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_template_company_id` ON `recurring_template` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_template_party_id` ON `recurring_template` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_template_next_run_date` ON `recurring_template` (`next_run_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_template_is_active` ON `recurring_template` (`is_active`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_template_is_deleted` ON `recurring_template` (`is_deleted`)")
            }
        }

        /**
         * Explicit non-destructive Room migration from v1 to v2.
         * Preserves all 10 existing v1 tables and creates the 19 Step 2 Parties and Items/Stock tables.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. party
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `party` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `party_type` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `alt_phone` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `gstin` TEXT NOT NULL,
                        `pan` TEXT NOT NULL,
                        `state_code` TEXT NOT NULL,
                        `state_name` TEXT NOT NULL,
                        `group_id` TEXT NOT NULL,
                        `group_name` TEXT NOT NULL,
                        `opening_balance_paise` INTEGER NOT NULL,
                        `is_to_collect` INTEGER NOT NULL,
                        `current_balance_paise` INTEGER NOT NULL,
                        `credit_limit_paise` INTEGER NOT NULL,
                        `credit_days` INTEGER NOT NULL,
                        `price_list_id` TEXT NOT NULL,
                        `price_list_name` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `birthday` TEXT NOT NULL,
                        `anniversary` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_company_id` ON `party` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_party_type` ON `party` (`party_type`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_group_id` ON `party` (`group_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_gstin` ON `party` (`gstin`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_is_deleted` ON `party` (`is_deleted`)")

                // 2. party_address
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `party_address` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `address_type` TEXT NOT NULL,
                        `label` TEXT NOT NULL,
                        `line1` TEXT NOT NULL,
                        `city` TEXT NOT NULL,
                        `state_code` TEXT NOT NULL,
                        `state_name` TEXT NOT NULL,
                        `pincode` TEXT NOT NULL,
                        `is_default` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_address_company_id` ON `party_address` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_address_party_id` ON `party_address` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_address_is_deleted` ON `party_address` (`is_deleted`)")

                // 3. party_group
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `party_group` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `discount_bps` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_group_company_id` ON `party_group` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_group_is_deleted` ON `party_group` (`is_deleted`)")

                // 4. party_ledger_entry
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `party_ledger_entry` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `entry_date` INTEGER NOT NULL,
                        `voucher_type` TEXT NOT NULL,
                        `voucher_number` TEXT NOT NULL,
                        `debit_paise` INTEGER NOT NULL,
                        `credit_paise` INTEGER NOT NULL,
                        `running_balance_paise` INTEGER NOT NULL,
                        `due_date` INTEGER NOT NULL,
                        `is_settled` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_ledger_entry_company_id` ON `party_ledger_entry` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_ledger_entry_party_id` ON `party_ledger_entry` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_ledger_entry_entry_date` ON `party_ledger_entry` (`entry_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_ledger_entry_is_deleted` ON `party_ledger_entry` (`is_deleted`)")

                // 5. party_custom_field
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `party_custom_field` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `party_id` TEXT NOT NULL,
                        `field_key` TEXT NOT NULL,
                        `field_value` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_custom_field_company_id` ON `party_custom_field` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_custom_field_party_id` ON `party_custom_field` (`party_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_party_custom_field_is_deleted` ON `party_custom_field` (`is_deleted`)")

                // 6. item
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `item_type` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `item_code` TEXT NOT NULL,
                        `hsn_sac_code` TEXT NOT NULL,
                        `category_id` TEXT NOT NULL,
                        `category_name` TEXT NOT NULL,
                        `brand` TEXT NOT NULL,
                        `primary_unit` TEXT NOT NULL,
                        `secondary_unit` TEXT NOT NULL,
                        `conversion_rate` INTEGER NOT NULL,
                        `sale_price_paise` INTEGER NOT NULL,
                        `purchase_price_paise` INTEGER NOT NULL,
                        `wholesale_price_paise` INTEGER NOT NULL,
                        `wholesale_min_qty` INTEGER NOT NULL,
                        `mrp_paise` INTEGER NOT NULL,
                        `tax_rate_bps` INTEGER NOT NULL,
                        `tax_inclusive` INTEGER NOT NULL,
                        `cess_bps` INTEGER NOT NULL,
                        `opening_stock_qty` INTEGER NOT NULL,
                        `opening_stock_date` INTEGER NOT NULL,
                        `current_stock_qty` INTEGER NOT NULL,
                        `min_stock_alert_qty` INTEGER NOT NULL,
                        `rack_location` TEXT NOT NULL,
                        `image_uri` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `track_batch` INTEGER NOT NULL,
                        `track_serial` INTEGER NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `warehouse_name` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_company_id` ON `item` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_category_id` ON `item` (`category_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_item_code` ON `item` (`item_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_barcode` ON `item` (`barcode`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_hsn_sac_code` ON `item` (`hsn_sac_code`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_is_deleted` ON `item` (`is_deleted`)")

                // 7. item_category
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_category` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_category_company_id` ON `item_category` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_category_is_deleted` ON `item_category` (`is_deleted`)")

                // 8. item_unit
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_unit` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `short_name` TEXT NOT NULL,
                        `full_name` TEXT NOT NULL,
                        `uqc_code` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_unit_company_id` ON `item_unit` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_unit_short_name` ON `item_unit` (`short_name`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_unit_is_deleted` ON `item_unit` (`is_deleted`)")

                // 9. unit_conversion
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `unit_conversion` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `base_unit` TEXT NOT NULL,
                        `secondary_unit` TEXT NOT NULL,
                        `multiplier` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_unit_conversion_company_id` ON `unit_conversion` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_unit_conversion_is_deleted` ON `unit_conversion` (`is_deleted`)")

                // 10. item_batch
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_batch` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `item_name` TEXT NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `warehouse_name` TEXT NOT NULL,
                        `batch_number` TEXT NOT NULL,
                        `mfg_date` INTEGER NOT NULL,
                        `expiry_date` INTEGER NOT NULL,
                        `opening_qty` INTEGER NOT NULL,
                        `available_qty` INTEGER NOT NULL,
                        `purchase_price_paise` INTEGER NOT NULL,
                        `sale_price_paise` INTEGER NOT NULL,
                        `mrp_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batch_company_id` ON `item_batch` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batch_item_id` ON `item_batch` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batch_warehouse_id` ON `item_batch` (`warehouse_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batch_expiry_date` ON `item_batch` (`expiry_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_batch_is_deleted` ON `item_batch` (`is_deleted`)")

                // 11. item_serial
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_serial` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `batch_id` TEXT NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `serial_or_imei` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `warranty_months` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_serial_company_id` ON `item_serial` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_serial_item_id` ON `item_serial` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_serial_serial_or_imei` ON `item_serial` (`serial_or_imei`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_serial_is_deleted` ON `item_serial` (`is_deleted`)")

                // 12. item_variant
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_variant` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `variant_name` TEXT NOT NULL,
                        `sku_code` TEXT NOT NULL,
                        `barcode` TEXT NOT NULL,
                        `sale_price_paise` INTEGER NOT NULL,
                        `purchase_price_paise` INTEGER NOT NULL,
                        `stock_qty` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_variant_company_id` ON `item_variant` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_variant_item_id` ON `item_variant` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_variant_is_deleted` ON `item_variant` (`is_deleted`)")

                // 13. warehouse
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `warehouse` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `address` TEXT NOT NULL,
                        `incharge_name` TEXT NOT NULL,
                        `phone` TEXT NOT NULL,
                        `is_primary` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_warehouse_company_id` ON `warehouse` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_warehouse_is_deleted` ON `warehouse` (`is_deleted`)")

                // 14. stock_ledger
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_ledger` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `item_name` TEXT NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `warehouse_name` TEXT NOT NULL,
                        `batch_id` TEXT NOT NULL,
                        `movement_type` TEXT NOT NULL,
                        `voucher_number` TEXT NOT NULL,
                        `qty_delta` INTEGER NOT NULL,
                        `closing_qty` INTEGER NOT NULL,
                        `unit_rate_paise` INTEGER NOT NULL,
                        `movement_date` INTEGER NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_ledger_company_id` ON `stock_ledger` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_ledger_item_id` ON `stock_ledger` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_ledger_warehouse_id` ON `stock_ledger` (`warehouse_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_ledger_movement_date` ON `stock_ledger` (`movement_date`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_ledger_is_deleted` ON `stock_ledger` (`is_deleted`)")

                // 15. stock_adjustment
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_adjustment` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `item_name` TEXT NOT NULL,
                        `warehouse_id` TEXT NOT NULL,
                        `warehouse_name` TEXT NOT NULL,
                        `adjustment_type` TEXT NOT NULL,
                        `qty` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `unit_cost_paise` INTEGER NOT NULL,
                        `adjustment_date` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_adjustment_company_id` ON `stock_adjustment` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_adjustment_item_id` ON `stock_adjustment` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_adjustment_warehouse_id` ON `stock_adjustment` (`warehouse_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_adjustment_is_deleted` ON `stock_adjustment` (`is_deleted`)")

                // 16. stock_transfer
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_transfer` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `transfer_number` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `item_name` TEXT NOT NULL,
                        `from_warehouse_id` TEXT NOT NULL,
                        `from_warehouse_name` TEXT NOT NULL,
                        `to_warehouse_id` TEXT NOT NULL,
                        `to_warehouse_name` TEXT NOT NULL,
                        `qty` INTEGER NOT NULL,
                        `transfer_date` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transfer_company_id` ON `stock_transfer` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transfer_item_id` ON `stock_transfer` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transfer_is_deleted` ON `stock_transfer` (`is_deleted`)")

                // 17. item_bundle
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_bundle` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `parent_item_id` TEXT NOT NULL,
                        `bundle_name` TEXT NOT NULL,
                        `component_item_id` TEXT NOT NULL,
                        `component_item_name` TEXT NOT NULL,
                        `component_qty` INTEGER NOT NULL,
                        `bundle_sale_price_paise` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_bundle_company_id` ON `item_bundle` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_bundle_parent_item_id` ON `item_bundle` (`parent_item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_bundle_is_deleted` ON `item_bundle` (`is_deleted`)")

                // 18. price_list
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `price_list` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `default_discount_bps` INTEGER NOT NULL,
                        `is_default` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_list_company_id` ON `price_list` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_list_is_deleted` ON `price_list` (`is_deleted`)")

                // 19. price_list_item
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `price_list_item` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `price_list_id` TEXT NOT NULL,
                        `item_id` TEXT NOT NULL,
                        `custom_sale_price_paise` INTEGER NOT NULL,
                        `min_order_qty` INTEGER NOT NULL,
                        `discount_bps` INTEGER NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_list_item_company_id` ON `price_list_item` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_list_item_price_list_id` ON `price_list_item` (`price_list_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_list_item_item_id` ON `price_list_item` (`item_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_price_list_item_is_deleted` ON `price_list_item` (`is_deleted`)")
            }
        }
    }
}
