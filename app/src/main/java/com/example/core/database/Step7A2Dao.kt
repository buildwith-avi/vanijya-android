package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface Step7A2Dao {

    // --- Editable GST Due Dates ---
    @Query(
        """
        SELECT * FROM gst_due_date
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY return_type ASC, filing_frequency ASC, state_group ASC
        """
    )
    fun observeGstDueDates(companyId: String): Flow<List<GstDueDateEntity>>

    @Query(
        """
        SELECT * FROM gst_due_date
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY return_type ASC, filing_frequency ASC, state_group ASC
        """
    )
    suspend fun getGstDueDatesOnce(companyId: String): List<GstDueDateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGstDueDate(item: GstDueDateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGstDueDates(items: List<GstDueDateEntity>)

    @Transaction
    suspend fun saveGstDueDateAtomic(item: GstDueDateEntity, auditLog: AuditLogEntity?) {
        upsertGstDueDate(item)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- E-Invoice Info ---
    @Query(
        """
        SELECT * FROM einvoice_info
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY updated_at DESC
        """
    )
    fun observeEinvoiceInfos(companyId: String): Flow<List<EinvoiceInfoEntity>>

    @Query(
        """
        SELECT * FROM einvoice_info
        WHERE company_id = :companyId AND txn_id = :txnId AND is_deleted = 0
        LIMIT 1
        """
    )
    suspend fun findEinvoiceByTxnId(companyId: String, txnId: String): EinvoiceInfoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEinvoiceInfo(info: EinvoiceInfoEntity)

    @Transaction
    suspend fun saveEinvoiceInfoAtomic(info: EinvoiceInfoEntity, auditLog: AuditLogEntity?) {
        upsertEinvoiceInfo(info)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- E-Way Bill Info ---
    @Query(
        """
        SELECT * FROM eway_info
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY updated_at DESC
        """
    )
    fun observeEwayInfos(companyId: String): Flow<List<EwayInfoEntity>>

    @Query(
        """
        SELECT * FROM eway_info
        WHERE company_id = :companyId AND txn_id = :txnId AND is_deleted = 0
        LIMIT 1
        """
    )
    suspend fun findEwayByTxnId(companyId: String, txnId: String): EwayInfoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEwayInfo(info: EwayInfoEntity)

    @Transaction
    suspend fun saveEwayInfoAtomic(info: EwayInfoEntity, auditLog: AuditLogEntity?) {
        upsertEwayInfo(info)
        if (auditLog != null) insertAuditLog(auditLog)
    }

    // --- GSTR-2B Imports & Rows ---
    @Query(
        """
        SELECT * FROM gstr2b_import
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY imported_at_ms DESC
        """
    )
    fun observeGstr2bImports(companyId: String): Flow<List<Gstr2bImportEntity>>

    @Query(
        """
        SELECT * FROM gstr2b_row
        WHERE company_id = :companyId AND is_deleted = 0
        ORDER BY match_status ASC, invoice_date_ms DESC, invoice_number ASC
        """
    )
    fun observeGstr2bRows(companyId: String): Flow<List<Gstr2bRowEntity>>

    @Query(
        """
        SELECT * FROM gstr2b_row
        WHERE company_id = :companyId AND import_id = :importId AND is_deleted = 0
        ORDER BY invoice_date_ms DESC, invoice_number ASC
        """
    )
    suspend fun getGstr2bRowsForImportOnce(companyId: String, importId: String): List<Gstr2bRowEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGstr2bImport(item: Gstr2bImportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGstr2bRows(rows: List<Gstr2bRowEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGstr2bRow(row: Gstr2bRowEntity)

    @Query(
        """
        UPDATE gstr2b_row SET is_deleted = 1, updated_at = :now
        WHERE company_id = :companyId AND period_key = :periodKey AND is_deleted = 0
        """
    )
    suspend fun softDeleteGstr2bRowsForPeriod(companyId: String, periodKey: String, now: Long)

    @Query(
        """
        UPDATE gstr2b_import SET is_deleted = 1, updated_at = :now
        WHERE company_id = :companyId AND period_key = :periodKey AND is_deleted = 0
        """
    )
    suspend fun softDeleteGstr2bImportsForPeriod(companyId: String, periodKey: String, now: Long)

    @Query(
        """
        UPDATE txn SET itc_eligible = :eligible, updated_at = :now
        WHERE id = :txnId
        """
    )
    suspend fun updateTxnItcEligibility(txnId: String, eligible: Boolean, now: Long)

    @Query(
        """
        UPDATE txn SET
            taxable_subtotal_paise = :taxablePaise,
            igst_total_paise = :igstPaise,
            cgst_total_paise = :cgstPaise,
            sgst_total_paise = :sgstPaise,
            cess_total_paise = :cessPaise,
            total_tax_paise = :totalTaxPaise,
            grand_total_paise = :grandTotalPaise,
            updated_at = :now
        WHERE id = :txnId
        """
    )
    suspend fun updateTxnTotalsFromPortal(
        txnId: String,
        taxablePaise: Long,
        igstPaise: Long,
        cgstPaise: Long,
        sgstPaise: Long,
        cessPaise: Long,
        totalTaxPaise: Long,
        grandTotalPaise: Long,
        now: Long
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Transaction
    suspend fun saveGstr2bImportWithRowsAtomic(
        importEntity: Gstr2bImportEntity,
        rows: List<Gstr2bRowEntity>,
        replaceExistingForPeriod: Boolean,
        auditLog: AuditLogEntity?
    ) {
        if (replaceExistingForPeriod) {
            softDeleteGstr2bRowsForPeriod(importEntity.companyId, importEntity.periodKey, importEntity.updatedAt)
            softDeleteGstr2bImportsForPeriod(importEntity.companyId, importEntity.periodKey, importEntity.updatedAt)
        }
        upsertGstr2bImport(importEntity)
        if (rows.isNotEmpty()) {
            upsertGstr2bRows(rows)
        }
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Transaction
    suspend fun updateGstr2bRowAndTxnAtomic(
        row: Gstr2bRowEntity,
        updateTxnItc: Boolean,
        acceptPortalAmountsOnTxn: Boolean,
        newGrandTotalPaise: Long,
        auditLog: AuditLogEntity?
    ) {
        upsertGstr2bRow(row)
        if (row.matchedTxnId.isNotBlank()) {
            if (updateTxnItc) {
                updateTxnItcEligibility(row.matchedTxnId, row.itcEligible, row.updatedAt)
            }
            if (acceptPortalAmountsOnTxn) {
                val portalTax = row.portalTaxTotalPaise
                updateTxnTotalsFromPortal(
                    txnId = row.matchedTxnId,
                    taxablePaise = row.taxablePaise,
                    igstPaise = row.igstPaise,
                    cgstPaise = row.cgstPaise,
                    sgstPaise = row.sgstPaise,
                    cessPaise = row.cessPaise,
                    totalTaxPaise = portalTax,
                    grandTotalPaise = newGrandTotalPaise,
                    now = row.updatedAt
                )
            }
        }
        if (auditLog != null) insertAuditLog(auditLog)
    }

    @Query("SELECT * FROM gst_return_snapshot WHERE company_id = :companyId AND is_deleted = 0")
    suspend fun getReturnSnapshotsOnce(companyId: String): List<GstReturnSnapshotEntity>

    @Query("DELETE FROM gstr2b_row")
    suspend fun clearGstr2bRows()

    @Query("DELETE FROM gstr2b_import")
    suspend fun clearGstr2bImports()

    @Query("DELETE FROM eway_info")
    suspend fun clearEwayInfos()

    @Query("DELETE FROM einvoice_info")
    suspend fun clearEinvoiceInfos()

    @Query("DELETE FROM gst_due_date")
    suspend fun clearGstDueDates()
}
