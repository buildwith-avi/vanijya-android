package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.core.model.Money
import com.example.core.model.PayrollEngine
import com.example.core.model.PayrollLineOverrideInput
import com.example.core.model.Step5BConstants
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.min

/**
 * Step 6B DAO: Payroll Runs, Payroll Lines, Salary Payments, Staff Advances & Recoveries,
 * Payslips, and Versioned Statutory Payroll Settings.
 *
 * All multi-table mutations execute inside single atomic Room `@Transaction` methods.
 */
@Dao
interface Step6BDao {

    // ========================================================================
    // 1. OBSERVERS & QUERIES
    // ========================================================================

    @Query("SELECT * FROM payroll_setting WHERE company_id = :companyId AND is_deleted = 0 ORDER BY effective_from_ms DESC, updated_at DESC")
    fun observePayrollSettings(companyId: String): Flow<List<PayrollSettingEntity>>

    @Query("SELECT * FROM payroll_setting WHERE company_id = :companyId AND is_deleted = 0 ORDER BY effective_from_ms DESC, updated_at DESC")
    suspend fun getPayrollSettingsNow(companyId: String): List<PayrollSettingEntity>

    @Query("SELECT * FROM payroll_run WHERE company_id = :companyId AND is_deleted = 0 ORDER BY month_key DESC, created_at DESC")
    fun observePayrollRuns(companyId: String): Flow<List<PayrollRunEntity>>

    @Query("SELECT * FROM payroll_run WHERE company_id = :companyId AND is_deleted = 0 ORDER BY month_key DESC, created_at DESC")
    suspend fun getPayrollRunsNow(companyId: String): List<PayrollRunEntity>

    @Query("SELECT * FROM payroll_run WHERE company_id = :companyId AND month_key = :monthKey AND is_deleted = 0 LIMIT 1")
    suspend fun getPayrollRunByMonthNow(companyId: String, monthKey: String): PayrollRunEntity?

    @Query("SELECT * FROM payroll_run WHERE id = :runId AND is_deleted = 0 LIMIT 1")
    suspend fun getPayrollRunByIdNow(runId: String): PayrollRunEntity?

    @Query("SELECT * FROM payroll_line WHERE company_id = :companyId AND is_deleted = 0 ORDER BY month_key DESC, employee_name ASC")
    fun observePayrollLines(companyId: String): Flow<List<PayrollLineEntity>>

    @Query("SELECT * FROM payroll_line WHERE payroll_run_id = :runId AND is_deleted = 0 ORDER BY employee_name ASC")
    suspend fun getPayrollLinesForRunNow(runId: String): List<PayrollLineEntity>

    @Query("SELECT * FROM payroll_line WHERE id = :lineId AND is_deleted = 0 LIMIT 1")
    suspend fun getPayrollLineByIdNow(lineId: String): PayrollLineEntity?

    @Query("SELECT * FROM payroll_payment WHERE company_id = :companyId AND is_deleted = 0 ORDER BY payment_date_ms DESC, created_at DESC")
    fun observePayrollPayments(companyId: String): Flow<List<PayrollPaymentEntity>>

    @Query("SELECT * FROM payroll_payment WHERE payroll_run_id = :runId AND is_deleted = 0 ORDER BY payment_date_ms DESC, created_at DESC")
    suspend fun getPayrollPaymentsForRunNow(runId: String): List<PayrollPaymentEntity>

    @Query("SELECT * FROM payroll_payment WHERE id = :paymentId AND is_deleted = 0 LIMIT 1")
    suspend fun getPayrollPaymentByIdNow(paymentId: String): PayrollPaymentEntity?

    @Query("SELECT * FROM advance_loan WHERE company_id = :companyId AND is_deleted = 0 ORDER BY status ASC, advance_date_ms DESC")
    fun observeAdvanceLoans(companyId: String): Flow<List<AdvanceLoanEntity>>

    @Query("SELECT * FROM advance_loan WHERE company_id = :companyId AND is_deleted = 0 ORDER BY status ASC, advance_date_ms DESC")
    suspend fun getAdvanceLoansNow(companyId: String): List<AdvanceLoanEntity>

    @Query("SELECT * FROM advance_loan WHERE id = :advanceId AND is_deleted = 0 LIMIT 1")
    suspend fun getAdvanceLoanByIdNow(advanceId: String): AdvanceLoanEntity?

    @Query("SELECT * FROM advance_recovery WHERE company_id = :companyId AND is_deleted = 0 ORDER BY recovery_date_ms DESC, created_at DESC")
    fun observeAdvanceRecoveries(companyId: String): Flow<List<AdvanceRecoveryEntity>>

    @Query("SELECT * FROM advance_recovery WHERE payroll_run_id = :runId AND is_deleted = 0")
    suspend fun getAdvanceRecoveriesForRunNow(runId: String): List<AdvanceRecoveryEntity>

    @Query("SELECT * FROM advance_recovery WHERE advance_loan_id = :advanceId AND is_deleted = 0 ORDER BY recovery_date_ms DESC")
    suspend fun getAdvanceRecoveriesForLoanNow(advanceId: String): List<AdvanceRecoveryEntity>

    @Query("SELECT * FROM payslip WHERE company_id = :companyId AND is_deleted = 0 ORDER BY month_key DESC, employee_name ASC")
    fun observePayslips(companyId: String): Flow<List<PayslipEntity>>

    @Query("SELECT * FROM payslip WHERE payroll_run_id = :runId AND is_deleted = 0 ORDER BY employee_name ASC")
    suspend fun getPayslipsForRunNow(runId: String): List<PayslipEntity>

    @Query("SELECT * FROM payslip WHERE payroll_line_id = :lineId AND is_deleted = 0 LIMIT 1")
    suspend fun getPayslipForLineNow(lineId: String): PayslipEntity?

    // Helper read queries on existing tables needed inside atomic transactions
    @Query("SELECT * FROM employee WHERE company_id = :companyId AND is_deleted = 0 ORDER BY full_name ASC")
    suspend fun getEmployeesNow(companyId: String): List<EmployeeEntity>

    @Query("SELECT * FROM employee WHERE id = :employeeId LIMIT 1")
    suspend fun getEmployeeByIdNow(employeeId: String): EmployeeEntity?

    @Query("SELECT * FROM salary_structure WHERE company_id = :companyId AND is_deleted = 0 ORDER BY effective_from_ms DESC")
    suspend fun getSalaryStructuresNow(companyId: String): List<SalaryStructureEntity>

    @Query("SELECT * FROM attendance WHERE company_id = :companyId AND month_key = :monthKey AND is_deleted = 0")
    suspend fun getAttendanceForMonthNow(companyId: String, monthKey: String): List<AttendanceEntity>

    @Query("SELECT * FROM holiday WHERE company_id = :companyId AND year_number = :year AND is_deleted = 0")
    suspend fun getHolidaysForYearNow(companyId: String, year: Int): List<HolidayEntity>

    @Query("SELECT * FROM bank_account WHERE company_id = :companyId AND is_deleted = 0 ORDER BY is_default DESC, is_active DESC, account_name ASC")
    suspend fun getBankAccountsNow(companyId: String): List<BankAccountEntity>

    @Query("SELECT * FROM bank_account WHERE id = :accountId AND is_deleted = 0 LIMIT 1")
    suspend fun getBankAccountByIdNow(accountId: String): BankAccountEntity?

    @Query("SELECT * FROM expense_category WHERE company_id = :companyId AND is_deleted = 0 ORDER BY sort_order ASC")
    suspend fun getExpenseCategoriesNow(companyId: String): List<ExpenseCategoryEntity>

    // ========================================================================
    // 2. LOW-LEVEL UPSERTS & UPDATES
    // ========================================================================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayrollSetting(setting: PayrollSettingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayrollRun(run: PayrollRunEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayrollLine(line: PayrollLineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayrollLines(lines: List<PayrollLineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayrollPayment(payment: PayrollPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdvanceLoan(advance: AdvanceLoanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdvanceRecovery(recovery: AdvanceRecoveryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayslip(payslip: PayslipEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashEntry(entry: CashEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntry(entry: BankEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenseCategory(category: ExpenseCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("UPDATE cash_entry SET is_deleted = 1, updated_at = :updatedAt WHERE id = :entryId")
    suspend fun softDeleteCashEntryById(entryId: String, updatedAt: Long)

    @Query("UPDATE bank_entry SET is_deleted = 1, updated_at = :updatedAt WHERE id = :entryId")
    suspend fun softDeleteBankEntryById(entryId: String, updatedAt: Long)

    @Query("UPDATE expense SET is_deleted = 1, updated_at = :updatedAt WHERE id = :expenseId")
    suspend fun softDeleteExpenseById(expenseId: String, updatedAt: Long)

    @Query("UPDATE advance_recovery SET is_deleted = 1, updated_at = :updatedAt WHERE id = :recoveryId")
    suspend fun softDeleteAdvanceRecoveryById(recoveryId: String, updatedAt: Long)

    @Query("UPDATE payslip SET is_deleted = 1, updated_at = :updatedAt WHERE payroll_run_id = :runId")
    suspend fun softDeletePayslipsForRun(runId: String, updatedAt: Long)

    @Query("UPDATE payroll_line SET is_deleted = 1, updated_at = :updatedAt WHERE payroll_run_id = :runId")
    suspend fun softDeleteLinesForRun(runId: String, updatedAt: Long)

    @Query("UPDATE payslip SET pdf_file_path = :pdfPath, updated_at = :updatedAt WHERE id = :payslipId")
    suspend fun updatePayslipPdfPath(payslipId: String, pdfPath: String, updatedAt: Long)

    @Query("DELETE FROM payslip")
    suspend fun clearPayslips()

    @Query("DELETE FROM advance_recovery")
    suspend fun clearAdvanceRecoveries()

    @Query("DELETE FROM advance_loan")
    suspend fun clearAdvanceLoans()

    @Query("DELETE FROM payroll_payment")
    suspend fun clearPayrollPayments()

    @Query("DELETE FROM payroll_line")
    suspend fun clearPayrollLines()

    @Query("DELETE FROM payroll_run")
    suspend fun clearPayrollRuns()

    @Query("DELETE FROM payroll_setting")
    suspend fun clearPayrollSettings()

    // ========================================================================
    // 3. ATOMIC MULTI-TABLE TRANSACTIONS
    // ========================================================================

    @Transaction
    suspend fun seedDefaultPayrollSettingIfEmpty(companyId: String) {
        if (companyId.isBlank()) return
        val existing = getPayrollSettingsNow(companyId)
        if (existing.isEmpty()) {
            upsertPayrollSetting(Step6BConstants.buildDefaultPayrollSetting(companyId))
        }
    }

    @Transaction
    suspend fun savePayrollSettingInTransaction(
        setting: PayrollSettingEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): PayrollSettingEntity {
        val now = System.currentTimeMillis()
        val finalSetting = setting.copy(
            id = setting.id.ifBlank { "pset_${UUID.randomUUID()}" },
            updatedAt = now
        )
        upsertPayrollSetting(finalSetting)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalSetting.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_PAYROLL_SETTING",
                entityType = "payroll_setting",
                entityId = finalSetting.id,
                summary = "Updated payroll settings (${Step6BConstants.workingDaysModeLabel(finalSetting.workingDaysMode)}, payday ${finalSetting.paydayOfMonth})",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalSetting
    }

    /**
     * Creates a new DRAFT payroll run for [year]/[month1Based] (or refreshes an existing DRAFT run)
     * computing every active employee's line from attendance, active salary structure, advances,
     * and statutory settings effective on month-end in ONE atomic transaction.
     */
    @Transaction
    suspend fun createOrRefreshDraftPayrollRunInTransaction(
        companyId: String,
        year: Int,
        month1Based: Int,
        roundingMode: RoundingModeOption = RoundingModeOption.NEAREST,
        userId: String = "owner",
        userName: String = "Owner"
    ): PayrollRunEntity {
        seedDefaultPayrollSettingIfEmpty(companyId)
        val now = System.currentTimeMillis()
        val monthKey = Step6AConstants.toMonthKey(year, month1Based)
        val monthEndMs = Step6BConstants.monthEndEpochMs(year, month1Based)

        val existingRun = getPayrollRunByMonthNow(companyId, monthKey)
        // If already approved or paid, return existing run without overwriting locked lines
        if (existingRun != null && existingRun.status != Step6BConstants.RUN_DRAFT) {
            return existingRun
        }

        val runId = existingRun?.id ?: "prun_${UUID.randomUUID()}"
        val settings = getPayrollSettingsNow(companyId)
        val activeSetting = PayrollEngine.activeSettingForDate(settings, companyId, monthEndMs)
        val employees = getEmployeesNow(companyId).filter { it.status == Step6AConstants.STATUS_ACTIVE }
        val structures = getSalaryStructuresNow(companyId)
        val attendance = getAttendanceForMonthNow(companyId, monthKey)
        val holidays = getHolidaysForYearNow(companyId, year)
        val advances = getAdvanceLoansNow(companyId)
        val existingLinesByEmp = if (existingRun != null) {
            getPayrollLinesForRunNow(runId).associateBy { it.employeeId }
        } else {
            emptyMap()
        }

        val computedLines = employees.map { emp ->
            val prevLine = existingLinesByEmp[emp.id]
            val lineId = prevLine?.id ?: "pline_${UUID.randomUUID()}"
            val preservedOverride = if (prevLine != null && (prevLine.lineStatus != Step6BConstants.LINE_ACTIVE || prevLine.bonusPaise > 0L || prevLine.incentivePaise > 0L || prevLine.arrearsPaise > 0L || prevLine.note.isNotBlank())) {
                PayrollLineOverrideInput(
                    bonusPaise = prevLine.bonusPaise,
                    incentivePaise = prevLine.incentivePaise,
                    arrearsPaise = prevLine.arrearsPaise,
                    lineStatus = prevLine.lineStatus,
                    note = prevLine.note
                )
            } else {
                null
            }
            PayrollEngine.computeEmployeePayrollLine(
                companyId = companyId,
                payrollRunId = runId,
                lineId = lineId,
                employee = emp,
                year = year,
                month1Based = month1Based,
                salaryStructures = structures,
                attendanceRecords = attendance,
                holidays = holidays,
                activeAdvances = advances,
                setting = activeSetting,
                roundingMode = roundingMode,
                override = preservedOverride
            ).line
        }

        val activeLines = computedLines.filter { it.lineStatus != Step6BConstants.LINE_SKIPPED }
        val totalGross = activeLines.sumOf { it.grossEarningsPaise }
        val totalDed = activeLines.sumOf { it.totalDeductionsPaise }
        val totalNet = activeLines.sumOf { it.netPayPaise }
        val totalPaid = activeLines.sumOf { it.paidPaise }
        val totalPending = activeLines.sumOf { it.pendingPaise }
        val workingDaysInMonth = computedLines.firstOrNull()?.workingDays
            ?: when (activeSetting.workingDaysMode) {
                Step6BConstants.WD_FIXED_26 -> 26
                else -> Step6AConstants.daysInMonth(year, month1Based)
            }

        val savedRun = PayrollRunEntity(
            id = runId,
            companyId = companyId,
            monthKey = monthKey,
            yearNumber = year,
            monthNumber = month1Based,
            workingDaysMode = activeSetting.workingDaysMode,
            workingDaysInMonth = workingDaysInMonth,
            status = Step6BConstants.RUN_DRAFT,
            employeeCount = activeLines.size,
            totalGrossPaise = totalGross,
            totalDeductionsPaise = totalDed,
            totalNetPaise = totalNet,
            totalPaidPaise = totalPaid,
            totalPendingPaise = totalPending,
            notes = existingRun?.notes.orEmpty(),
            createdAt = existingRun?.createdAt ?: now,
            updatedAt = now
        )

        upsertPayrollRun(savedRun)
        if (computedLines.isNotEmpty()) {
            upsertPayrollLines(computedLines)
        }
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = if (existingRun == null) "CREATE_PAYROLL_RUN" else "REFRESH_PAYROLL_RUN",
                entityType = "payroll_run",
                entityId = runId,
                summary = "Prepared draft payroll for ${Step6AConstants.formatMonthLabel(year, month1Based)} (${activeLines.size} staff, Net ${Money(totalNet).formatIndian()})",
                createdAt = now,
                updatedAt = now
            )
        )
        return savedRun
    }

    /**
     * Updates a single DRAFT payroll line and recalculates the parent [PayrollRunEntity] totals
     * atomically in ONE transaction. Refuses edits if the run is locked (not DRAFT).
     */
    @Transaction
    suspend fun updatePayrollLineInTransaction(
        updatedLine: PayrollLineEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): PayrollRunEntity? {
        val run = getPayrollRunByIdNow(updatedLine.payrollRunId) ?: return null
        if (run.status != Step6BConstants.RUN_DRAFT) return run
        val now = System.currentTimeMillis()
        upsertPayrollLine(updatedLine.copy(updatedAt = now))
        val refreshedRun = recalculateRunSummary(run, now)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = run.companyId,
                userId = userId,
                userName = userName,
                action = "UPDATE_PAYROLL_LINE",
                entityType = "payroll_line",
                entityId = updatedLine.id,
                summary = "Edited payroll line for ${updatedLine.employeeName} (${updatedLine.lineStatus}, Net ${Money(updatedLine.netPayPaise).formatIndian()})",
                createdAt = now,
                updatedAt = now
            )
        )
        return refreshedRun
    }

    /**
     * Approves & locks a DRAFT payroll run:
     * 1. Changes status to APPROVED (or PARTIALLY_PAID/PAID if prior payments exist after an unlock).
     * 2. Generates / updates persistent [PayslipEntity] snapshots for every non-skipped employee line.
     * 3. Posts [AdvanceRecoveryEntity] rows (PAYROLL_AUTO) and deducts recovered amounts from [AdvanceLoanEntity].
     * 4. Writes an audit log entry — all in ONE atomic transaction.
     */
    @Transaction
    suspend fun approvePayrollRunInTransaction(
        runId: String,
        userId: String = "owner",
        userName: String = "Owner"
    ): PayrollRunEntity? {
        val run = getPayrollRunByIdNow(runId) ?: return null
        if (run.status != Step6BConstants.RUN_DRAFT) return run
        val now = System.currentTimeMillis()
        val lines = getPayrollLinesForRunNow(runId)
        val employeesById = getEmployeesNow(run.companyId).associateBy { it.id }
        val activeAdvances = getAdvanceLoansNow(run.companyId)
            .filter { it.status == Step6BConstants.ADVANCE_ACTIVE && it.remainingPaise > 0L }
            .toMutableList()

        // Generate payslips & apply automatic advance recoveries for non-skipped lines
        val monthShort = Step6BConstants.shortMonthLabel(run.yearNumber, run.monthNumber).uppercase()
        lines.forEachIndexed { idx, line ->
            if (line.lineStatus == Step6BConstants.LINE_SKIPPED) return@forEachIndexed
            val emp = employeesById[line.employeeId]

            // Apply advance recovery against employee's active advances (FIFO / planned)
            var toRecover = line.advanceRecoveryPaise.coerceAtLeast(0L)
            if (toRecover > 0L) {
                val empAdvs = activeAdvances
                    .filter { it.employeeId == line.employeeId && it.remainingPaise > 0L }
                    .sortedBy { it.advanceDateMs }
                for (adv in empAdvs) {
                    if (toRecover <= 0L) break
                    val deduct = min(adv.remainingPaise, toRecover)
                    if (deduct > 0L) {
                        val rec = AdvanceRecoveryEntity(
                            id = "advrec_${UUID.randomUUID()}",
                            companyId = run.companyId,
                            advanceLoanId = adv.id,
                            employeeId = line.employeeId,
                            employeeName = line.employeeName,
                            payrollRunId = runId,
                            payrollLineId = line.id,
                            monthKey = run.monthKey,
                            recoveryDateMs = now,
                            amountPaise = deduct,
                            recoverySource = Step6BConstants.RECOVERY_PAYROLL_AUTO,
                            paymentMode = "PAYROLL",
                            note = "Auto-recovered in ${Step6AConstants.formatMonthLabel(run.yearNumber, run.monthNumber)} payroll",
                            createdAt = now,
                            updatedAt = now
                        )
                        upsertAdvanceRecovery(rec)
                        val newRecovered = adv.recoveredPaise + deduct
                        val newRemaining = (adv.amountPaise - newRecovered).coerceAtLeast(0L)
                        val newStatus = if (newRemaining == 0L) Step6BConstants.ADVANCE_RECOVERED else Step6BConstants.ADVANCE_ACTIVE
                        val updatedAdv = adv.copy(
                            recoveredPaise = newRecovered,
                            remainingPaise = newRemaining,
                            status = newStatus,
                            updatedAt = now
                        )
                        upsertAdvanceLoan(updatedAdv)
                        val listIdx = activeAdvances.indexOfFirst { it.id == adv.id }
                        if (listIdx >= 0) activeAdvances[listIdx] = updatedAdv
                        toRecover -= deduct
                    }
                }
            }

            val existingSlip = getPayslipForLineNow(line.id)
            val slipNo = existingSlip?.payslipNumber ?: "PS-$monthShort-${(idx + 1).toString().padStart(3, '0')}"
            val slip = PayslipEntity(
                id = existingSlip?.id ?: "pslip_${UUID.randomUUID()}",
                companyId = run.companyId,
                payrollRunId = runId,
                payrollLineId = line.id,
                employeeId = line.employeeId,
                employeeCode = line.employeeCode,
                employeeName = line.employeeName,
                department = line.department,
                role = line.role,
                monthKey = run.monthKey,
                payslipNumber = slipNo,
                workingDays = line.workingDays,
                presentDaysX10 = line.presentDaysX10,
                paidLeaveDaysX10 = line.paidLeaveDaysX10,
                unpaidLeaveDaysX10 = line.unpaidLeaveDaysX10,
                overtimeMinutes = line.overtimeMinutes,
                grossEarningsPaise = line.grossEarningsPaise,
                totalDeductionsPaise = line.totalDeductionsPaise,
                netPayPaise = line.netPayPaise,
                earningsJson = line.earningsBreakdownJson,
                deductionsJson = line.deductionsBreakdownJson,
                bankName = emp?.bankName.orEmpty(),
                bankAccountMasked = Step6BConstants.maskBankAccount(emp?.bankAccountNo.orEmpty()),
                bankIfsc = emp?.bankIfsc.orEmpty(),
                panNumber = emp?.panNumber.orEmpty(),
                paymentStatus = line.paymentStatus,
                paymentMode = existingSlip?.paymentMode.orEmpty(),
                paymentDateMs = existingSlip?.paymentDateMs ?: 0L,
                paymentReference = existingSlip?.paymentReference.orEmpty(),
                pdfFilePath = existingSlip?.pdfFilePath.orEmpty(),
                generatedAt = now,
                createdAt = existingSlip?.createdAt ?: now,
                updatedAt = now
            )
            upsertPayslip(slip)
        }

        val activeLines = lines.filter { it.lineStatus != Step6BConstants.LINE_SKIPPED }
        val totalGross = activeLines.sumOf { it.grossEarningsPaise }
        val totalDed = activeLines.sumOf { it.totalDeductionsPaise }
        val totalNet = activeLines.sumOf { it.netPayPaise }
        val totalPaid = activeLines.sumOf { it.paidPaise }
        val totalPending = activeLines.sumOf { it.pendingPaise }
        val nextStatus = when {
            activeLines.isNotEmpty() && totalPending == 0L && totalPaid >= totalNet && totalNet > 0L -> Step6BConstants.RUN_PAID
            totalPaid > 0L -> Step6BConstants.RUN_PARTIALLY_PAID
            else -> Step6BConstants.RUN_APPROVED
        }

        val approvedRun = run.copy(
            status = nextStatus,
            employeeCount = activeLines.size,
            totalGrossPaise = totalGross,
            totalDeductionsPaise = totalDed,
            totalNetPaise = totalNet,
            totalPaidPaise = totalPaid,
            totalPendingPaise = totalPending,
            approvedAt = now,
            approvedBy = userName,
            updatedAt = now
        )
        upsertPayrollRun(approvedRun)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = run.companyId,
                userId = userId,
                userName = userName,
                action = "APPROVE_PAYROLL_RUN",
                entityType = "payroll_run",
                entityId = runId,
                summary = "Approved & locked ${Step6AConstants.formatMonthLabel(run.yearNumber, run.monthNumber)} payroll (${activeLines.size} payslips, Net ${Money(totalNet).formatIndian()})",
                createdAt = now,
                updatedAt = now
            )
        )
        return approvedRun
    }

    /**
     * Unlocks an APPROVED payroll run back to DRAFT with a mandatory reason logged to `audit_log`.
     * Atomically reverses any PAYROLL_AUTO advance recoveries back to the employee's advance balance.
     */
    @Transaction
    suspend fun unlockPayrollRunInTransaction(
        runId: String,
        reason: String,
        userId: String = "owner",
        userName: String = "Owner"
    ): PayrollRunEntity? {
        val run = getPayrollRunByIdNow(runId) ?: return null
        val trimmedReason = reason.trim()
        if (trimmedReason.isBlank()) return run
        val now = System.currentTimeMillis()

        // Reverse auto advance recoveries linked to this payroll run so re-approving does not double-deduct
        val autoRecoveries = getAdvanceRecoveriesForRunNow(runId)
            .filter { it.recoverySource == Step6BConstants.RECOVERY_PAYROLL_AUTO }
        autoRecoveries.forEach { rec ->
            softDeleteAdvanceRecoveryById(rec.id, now)
            val adv = getAdvanceLoanByIdNow(rec.advanceLoanId)
            if (adv != null) {
                val newRecovered = (adv.recoveredPaise - rec.amountPaise).coerceAtLeast(0L)
                val newRemaining = (adv.amountPaise - newRecovered).coerceAtLeast(0L)
                upsertAdvanceLoan(
                    adv.copy(
                        recoveredPaise = newRecovered,
                        remainingPaise = newRemaining,
                        status = if (newRemaining > 0L) Step6BConstants.ADVANCE_ACTIVE else Step6BConstants.ADVANCE_RECOVERED,
                        updatedAt = now
                    )
                )
            }
        }

        val unlockedRun = run.copy(
            status = Step6BConstants.RUN_DRAFT,
            unlockReason = trimmedReason,
            updatedAt = now
        )
        upsertPayrollRun(unlockedRun)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = run.companyId,
                userId = userId,
                userName = userName,
                action = "UNLOCK_PAYROLL_RUN",
                entityType = "payroll_run",
                entityId = runId,
                summary = "Unlocked ${Step6AConstants.formatMonthLabel(run.yearNumber, run.monthNumber)} payroll. Reason: $trimmedReason",
                createdAt = now,
                updatedAt = now
            )
        )
        return unlockedRun
    }

    /**
     * Pays salary for a SINGLE employee line (full or partial payment):
     * Writes `payroll_payment`, `cash_entry` OR `bank_entry`, AND an `expense` under
     * `"Salaries and Wages"`, updates `payroll_line`, `payroll_run`, `payslip`, and `audit_log`
     * in ONE atomic Room transaction.
     */
    @Transaction
    suspend fun recordSalaryPaymentInTransaction(
        lineId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String,
        userId: String = "owner",
        userName: String = "Owner"
    ): PayrollPaymentEntity? {
        if (amountPaise <= 0L) return null
        val line = getPayrollLineByIdNow(lineId) ?: return null
        if (line.lineStatus == Step6BConstants.LINE_SKIPPED || line.lineStatus == Step6BConstants.LINE_ON_HOLD) return null
        val run = getPayrollRunByIdNow(line.payrollRunId) ?: return null
        val payAmt = min(amountPaise, line.pendingPaise.coerceAtLeast(0L))
        if (payAmt <= 0L) return null

        val now = System.currentTimeMillis()
        val isCash = paymentMode.equals("CASH", ignoreCase = true)
        val resolvedBank = if (!isCash) {
            (if (bankAccountId.isNotBlank()) getBankAccountByIdNow(bankAccountId) else null)
                ?: getBankAccountsNow(run.companyId).firstOrNull { it.isDefault && it.isActive }
                ?: getBankAccountsNow(run.companyId).firstOrNull { it.isActive }
        } else null
        val finalBankId = resolvedBank?.id.orEmpty()
        val finalBankName = resolvedBank?.accountName.orEmpty()
        val effectiveIsCash = isCash || finalBankId.isBlank()
        val effectiveMode = if (effectiveIsCash) "CASH" else paymentMode.uppercase()

        val paymentId = "ppay_${UUID.randomUUID()}"
        val monthLabel = Step6AConstants.formatMonthLabel(run.yearNumber, run.monthNumber)
        val entryNum = "SAL-${(now % 100000L).toString().padStart(5, '0')}"

        // Ensure "Salaries and Wages" expense category exists and is linked
        val salaryCategory = ensureSalariesAndWagesCategory(run.companyId, now)

        // 1. Write Cash Book or Bank Ledger outflow entry
        var cashEntryId = ""
        var bankEntryId = ""
        if (effectiveIsCash) {
            cashEntryId = "ce_pay_${UUID.randomUUID()}"
            upsertCashEntry(
                CashEntryEntity(
                    id = cashEntryId,
                    companyId = run.companyId,
                    entryNumber = entryNum,
                    entryDate = paymentDateMs,
                    direction = "OUT",
                    entryType = "PAYROLL",
                    amountPaise = payAmt,
                    category = salaryCategory.name,
                    partyId = line.employeeId,
                    partyName = line.employeeName,
                    sourceType = Step6BConstants.SOURCE_PAYROLL_PAYMENT,
                    sourceId = paymentId,
                    sourceNumber = entryNum,
                    referenceNo = referenceNo.trim(),
                    note = note.trim().ifBlank { "Salary payment ($monthLabel) - ${line.employeeName}" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            bankEntryId = "be_pay_${UUID.randomUUID()}"
            upsertBankEntry(
                BankEntryEntity(
                    id = bankEntryId,
                    companyId = run.companyId,
                    bankAccountId = finalBankId,
                    bankAccountName = finalBankName,
                    entryNumber = entryNum,
                    entryDate = paymentDateMs,
                    direction = "WITHDRAWAL",
                    entryType = "PAYROLL",
                    paymentMode = effectiveMode,
                    amountPaise = payAmt,
                    category = salaryCategory.name,
                    partyId = line.employeeId,
                    partyName = line.employeeName,
                    sourceType = Step6BConstants.SOURCE_PAYROLL_PAYMENT,
                    sourceId = paymentId,
                    sourceNumber = entryNum,
                    referenceNo = referenceNo.trim(),
                    note = note.trim().ifBlank { "Salary payment ($monthLabel) - ${line.employeeName}" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        // 2. Write Expense under "Salaries and Wages" (automatically appears in Expense & P&L reports)
        val expenseId = "exp_pay_${UUID.randomUUID()}"
        upsertExpense(
            ExpenseEntity(
                id = expenseId,
                companyId = run.companyId,
                expenseNumber = entryNum,
                expenseDate = paymentDateMs,
                categoryId = salaryCategory.id,
                categoryName = salaryCategory.name,
                amountPaise = payAmt,
                taxablePaise = payAmt,
                isGstEnabled = false,
                gstRateBps = 0,
                vendorPartyId = line.employeeId,
                vendorName = line.employeeName,
                paymentMode = effectiveMode,
                bankAccountId = finalBankId,
                bankAccountName = finalBankName,
                billNumber = referenceNo.trim().ifBlank { "${run.monthKey}-${line.employeeCode}" },
                note = note.trim().ifBlank { "Salary paid for $monthLabel (${line.employeeName})" },
                sourceType = "PAYROLL",
                sourceId = paymentId,
                cashEntryId = cashEntryId,
                bankEntryId = bankEntryId,
                createdAt = now,
                updatedAt = now
            )
        )

        // 3. Write PayrollPaymentEntity
        val payment = PayrollPaymentEntity(
            id = paymentId,
            companyId = run.companyId,
            payrollRunId = run.id,
            payrollLineId = line.id,
            employeeId = line.employeeId,
            employeeName = line.employeeName,
            monthKey = run.monthKey,
            paymentDateMs = paymentDateMs,
            amountPaise = payAmt,
            paymentMode = effectiveMode,
            bankAccountId = finalBankId,
            bankAccountName = finalBankName,
            referenceNo = referenceNo.trim(),
            note = note.trim(),
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            expenseId = expenseId,
            createdAt = now,
            updatedAt = now
        )
        upsertPayrollPayment(payment)

        // 4. Update PayrollLineEntity & PayslipEntity
        val newPaid = line.paidPaise + payAmt
        val newPending = (line.netPayPaise - newPaid).coerceAtLeast(0L)
        val linePayStatus = when {
            newPending == 0L -> Step6BConstants.PAY_PAID
            newPaid > 0L -> Step6BConstants.PAY_PARTIALLY_PAID
            else -> Step6BConstants.PAY_UNPAID
        }
        upsertPayrollLine(
            line.copy(
                paidPaise = newPaid,
                pendingPaise = newPending,
                paymentStatus = linePayStatus,
                updatedAt = now
            )
        )
        getPayslipForLineNow(line.id)?.let { slip ->
            upsertPayslip(
                slip.copy(
                    paymentStatus = linePayStatus,
                    paymentMode = effectiveMode,
                    paymentDateMs = paymentDateMs,
                    paymentReference = referenceNo.trim(),
                    updatedAt = now
                )
            )
        }

        // 5. Update PayrollRunEntity totals & status
        recalculateRunSummary(run, now)

        // 6. Audit Log
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = run.companyId,
                userId = userId,
                userName = userName,
                action = "PAY_SALARY",
                entityType = "payroll_payment",
                entityId = paymentId,
                summary = "Paid ${Money(payAmt).formatIndian()} salary to ${line.employeeName} ($monthLabel) via $effectiveMode",
                createdAt = now,
                updatedAt = now
            )
        )
        return payment
    }

    /**
     * Pays all remaining pending ACTIVE lines in an approved payroll run in ONE atomic transaction.
     */
    @Transaction
    suspend fun payWholePayrollRunInTransaction(
        runId: String,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String,
        userId: String = "owner",
        userName: String = "Owner"
    ): Int {
        val run = getPayrollRunByIdNow(runId) ?: return 0
        if (run.status == Step6BConstants.RUN_DRAFT) return 0
        val lines = getPayrollLinesForRunNow(runId)
            .filter { it.lineStatus == Step6BConstants.LINE_ACTIVE && it.pendingPaise > 0L }
        var paidCount = 0
        lines.forEach { line ->
            val res = recordSalaryPaymentInTransaction(
                lineId = line.id,
                amountPaise = line.pendingPaise,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                paymentDateMs = paymentDateMs,
                referenceNo = referenceNo,
                note = note,
                userId = userId,
                userName = userName
            )
            if (res != null) paidCount++
        }
        return paidCount
    }

    /**
     * Reverses a salary payment atomically in ONE transaction:
     * Reverses the `payroll_payment`, soft-deletes the linked `cash_entry` or `bank_entry`,
     * soft-deletes the linked `"Salaries and Wages"` `expense`, restores pending balance on
     * `payroll_line`, `payslip`, and `payroll_run`, and writes `audit_log`.
     */
    @Transaction
    suspend fun reverseSalaryPaymentInTransaction(
        paymentId: String,
        reason: String = "Reversed by user",
        userId: String = "owner",
        userName: String = "Owner"
    ): Boolean {
        val payment = getPayrollPaymentByIdNow(paymentId) ?: return false
        if (payment.isReversed) return false
        val now = System.currentTimeMillis()

        // 1. Mark payroll_payment reversed
        upsertPayrollPayment(
            payment.copy(
                isReversed = true,
                reversedAt = now,
                reversalReason = reason.trim(),
                updatedAt = now
            )
        )

        // 2. Soft-delete linked cash_entry / bank_entry and Salaries & Wages expense
        if (payment.cashEntryId.isNotBlank()) softDeleteCashEntryById(payment.cashEntryId, now)
        if (payment.bankEntryId.isNotBlank()) softDeleteBankEntryById(payment.bankEntryId, now)
        if (payment.expenseId.isNotBlank()) softDeleteExpenseById(payment.expenseId, now)

        // 3. Recompute payroll_line & payslip paid/pending status
        val line = getPayrollLineByIdNow(payment.payrollLineId)
        if (line != null) {
            val newPaid = (line.paidPaise - payment.amountPaise).coerceAtLeast(0L)
            val newPending = (line.netPayPaise - newPaid).coerceAtLeast(0L)
            val newPayStatus = when {
                newPaid <= 0L -> Step6BConstants.PAY_UNPAID
                newPending == 0L -> Step6BConstants.PAY_PAID
                else -> Step6BConstants.PAY_PARTIALLY_PAID
            }
            upsertPayrollLine(
                line.copy(
                    paidPaise = newPaid,
                    pendingPaise = newPending,
                    paymentStatus = newPayStatus,
                    updatedAt = now
                )
            )
            getPayslipForLineNow(line.id)?.let { slip ->
                upsertPayslip(
                    slip.copy(
                        paymentStatus = newPayStatus,
                        paymentMode = if (newPaid <= 0L) "" else slip.paymentMode,
                        paymentDateMs = if (newPaid <= 0L) 0L else slip.paymentDateMs,
                        paymentReference = if (newPaid <= 0L) "" else slip.paymentReference,
                        updatedAt = now
                    )
                )
            }
        }

        // 4. Recompute payroll_run totals & status
        getPayrollRunByIdNow(payment.payrollRunId)?.let { run ->
            recalculateRunSummary(run, now)
        }

        // 5. Audit log
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = payment.companyId,
                userId = userId,
                userName = userName,
                action = "REVERSE_SALARY_PAYMENT",
                entityType = "payroll_payment",
                entityId = payment.id,
                summary = "Reversed salary payment ${Money(payment.amountPaise).formatIndian()} for ${payment.employeeName}. Reason: ${reason.trim()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return true
    }

    /**
     * Gives a new staff advance / loan AND posts the cash or bank outflow entry in ONE transaction.
     */
    @Transaction
    suspend fun saveAdvanceLoanInTransaction(
        advance: AdvanceLoanEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): AdvanceLoanEntity {
        val now = System.currentTimeMillis()
        val advId = advance.id.ifBlank { "adv_${UUID.randomUUID()}" }
        val isCash = advance.paymentMode.equals("CASH", ignoreCase = true)
        val resolvedBank = if (!isCash) {
            (if (advance.bankAccountId.isNotBlank()) getBankAccountByIdNow(advance.bankAccountId) else null)
                ?: getBankAccountsNow(advance.companyId).firstOrNull { it.isDefault && it.isActive }
                ?: getBankAccountsNow(advance.companyId).firstOrNull { it.isActive }
        } else null
        val finalBankId = resolvedBank?.id.orEmpty()
        val finalBankName = resolvedBank?.accountName.orEmpty()
        val effectiveIsCash = isCash || finalBankId.isBlank()
        val effectiveMode = if (effectiveIsCash) "CASH" else advance.paymentMode.uppercase()
        val entryNum = "ADV-${(now % 100000L).toString().padStart(5, '0')}"

        var cashEntryId = ""
        var bankEntryId = ""
        if (effectiveIsCash) {
            cashEntryId = "ce_adv_${UUID.randomUUID()}"
            upsertCashEntry(
                CashEntryEntity(
                    id = cashEntryId,
                    companyId = advance.companyId,
                    entryNumber = entryNum,
                    entryDate = advance.advanceDateMs,
                    direction = "OUT",
                    entryType = "PAYROLL",
                    amountPaise = advance.amountPaise,
                    category = "Staff Advance",
                    partyId = advance.employeeId,
                    partyName = advance.employeeName,
                    sourceType = Step6BConstants.SOURCE_STAFF_ADVANCE,
                    sourceId = advId,
                    sourceNumber = entryNum,
                    note = advance.note.ifBlank { "Staff advance given to ${advance.employeeName}" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            bankEntryId = "be_adv_${UUID.randomUUID()}"
            upsertBankEntry(
                BankEntryEntity(
                    id = bankEntryId,
                    companyId = advance.companyId,
                    bankAccountId = finalBankId,
                    bankAccountName = finalBankName,
                    entryNumber = entryNum,
                    entryDate = advance.advanceDateMs,
                    direction = "WITHDRAWAL",
                    entryType = "PAYROLL",
                    paymentMode = effectiveMode,
                    amountPaise = advance.amountPaise,
                    category = "Staff Advance",
                    partyId = advance.employeeId,
                    partyName = advance.employeeName,
                    sourceType = Step6BConstants.SOURCE_STAFF_ADVANCE,
                    sourceId = advId,
                    sourceNumber = entryNum,
                    note = advance.note.ifBlank { "Staff advance given to ${advance.employeeName}" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val finalAdvance = advance.copy(
            id = advId,
            recoveredPaise = advance.recoveredPaise.coerceAtLeast(0L),
            remainingPaise = (advance.amountPaise - advance.recoveredPaise).coerceAtLeast(0L),
            paymentMode = effectiveMode,
            bankAccountId = finalBankId,
            bankAccountName = finalBankName,
            status = if ((advance.amountPaise - advance.recoveredPaise) <= 0L) Step6BConstants.ADVANCE_RECOVERED else Step6BConstants.ADVANCE_ACTIVE,
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            createdAt = if (advance.createdAt > 0L) advance.createdAt else now,
            updatedAt = now
        )
        upsertAdvanceLoan(finalAdvance)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalAdvance.companyId,
                userId = userId,
                userName = userName,
                action = "GIVE_STAFF_ADVANCE",
                entityType = "advance_loan",
                entityId = advId,
                summary = "Staff advance ${Money(finalAdvance.amountPaise).formatIndian()} given to ${finalAdvance.employeeName} via $effectiveMode",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalAdvance
    }

    /**
     * Records a manual cash/bank repayment from an employee against an active staff advance
     * AND posts the cash or bank inflow entry in ONE transaction.
     */
    @Transaction
    suspend fun recordManualAdvanceRepaymentInTransaction(
        advanceLoanId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        repaymentDateMs: Long,
        referenceNo: String,
        note: String,
        userId: String = "owner",
        userName: String = "Owner"
    ): AdvanceRecoveryEntity? {
        if (amountPaise <= 0L) return null
        val adv = getAdvanceLoanByIdNow(advanceLoanId) ?: return null
        val repayAmt = min(amountPaise, adv.remainingPaise.coerceAtLeast(0L))
        if (repayAmt <= 0L) return null

        val now = System.currentTimeMillis()
        val recId = "advrec_${UUID.randomUUID()}"
        val isCash = paymentMode.equals("CASH", ignoreCase = true)
        val resolvedBank = if (!isCash) {
            (if (bankAccountId.isNotBlank()) getBankAccountByIdNow(bankAccountId) else null)
                ?: getBankAccountsNow(adv.companyId).firstOrNull { it.isDefault && it.isActive }
                ?: getBankAccountsNow(adv.companyId).firstOrNull { it.isActive }
        } else null
        val finalBankId = resolvedBank?.id.orEmpty()
        val finalBankName = resolvedBank?.accountName.orEmpty()
        val effectiveIsCash = isCash || finalBankId.isBlank()
        val effectiveMode = if (effectiveIsCash) "CASH" else paymentMode.uppercase()
        val entryNum = "ADVR-${(now % 100000L).toString().padStart(5, '0')}"

        var cashEntryId = ""
        var bankEntryId = ""
        if (effectiveIsCash) {
            cashEntryId = "ce_advr_${UUID.randomUUID()}"
            upsertCashEntry(
                CashEntryEntity(
                    id = cashEntryId,
                    companyId = adv.companyId,
                    entryNumber = entryNum,
                    entryDate = repaymentDateMs,
                    direction = "IN",
                    entryType = "PAYROLL",
                    amountPaise = repayAmt,
                    category = "Staff Advance Recovery",
                    partyId = adv.employeeId,
                    partyName = adv.employeeName,
                    sourceType = Step6BConstants.SOURCE_STAFF_ADVANCE_REPAYMENT,
                    sourceId = recId,
                    sourceNumber = entryNum,
                    referenceNo = referenceNo.trim(),
                    note = note.trim().ifBlank { "Manual advance repayment from ${adv.employeeName}" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            bankEntryId = "be_advr_${UUID.randomUUID()}"
            upsertBankEntry(
                BankEntryEntity(
                    id = bankEntryId,
                    companyId = adv.companyId,
                    bankAccountId = finalBankId,
                    bankAccountName = finalBankName,
                    entryNumber = entryNum,
                    entryDate = repaymentDateMs,
                    direction = "DEPOSIT",
                    entryType = "PAYROLL",
                    paymentMode = effectiveMode,
                    amountPaise = repayAmt,
                    category = "Staff Advance Recovery",
                    partyId = adv.employeeId,
                    partyName = adv.employeeName,
                    sourceType = Step6BConstants.SOURCE_STAFF_ADVANCE_REPAYMENT,
                    sourceId = recId,
                    sourceNumber = entryNum,
                    referenceNo = referenceNo.trim(),
                    note = note.trim().ifBlank { "Manual advance repayment from ${adv.employeeName}" },
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val recovery = AdvanceRecoveryEntity(
            id = recId,
            companyId = adv.companyId,
            advanceLoanId = adv.id,
            employeeId = adv.employeeId,
            employeeName = adv.employeeName,
            monthKey = Step6AConstants.toMonthKey(repaymentDateMs),
            recoveryDateMs = repaymentDateMs,
            amountPaise = repayAmt,
            recoverySource = Step6BConstants.RECOVERY_MANUAL,
            paymentMode = effectiveMode,
            bankAccountId = finalBankId,
            bankAccountName = finalBankName,
            referenceNo = referenceNo.trim(),
            note = note.trim(),
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            createdAt = now,
            updatedAt = now
        )
        upsertAdvanceRecovery(recovery)

        val newRecovered = adv.recoveredPaise + repayAmt
        val newRemaining = (adv.amountPaise - newRecovered).coerceAtLeast(0L)
        upsertAdvanceLoan(
            adv.copy(
                recoveredPaise = newRecovered,
                remainingPaise = newRemaining,
                status = if (newRemaining == 0L) Step6BConstants.ADVANCE_RECOVERED else Step6BConstants.ADVANCE_ACTIVE,
                updatedAt = now
            )
        )

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = adv.companyId,
                userId = userId,
                userName = userName,
                action = "MANUAL_ADVANCE_REPAYMENT",
                entityType = "advance_recovery",
                entityId = recId,
                summary = "Received ${Money(repayAmt).formatIndian()} advance repayment from ${adv.employeeName} via $effectiveMode",
                createdAt = now,
                updatedAt = now
            )
        )
        return recovery
    }

    // ========================================================================
    // INTERNAL HELPERS
    // ========================================================================

    private suspend fun ensureSalariesAndWagesCategory(
        companyId: String,
        now: Long
    ): ExpenseCategoryEntity {
        val cats = getExpenseCategoriesNow(companyId)
        val existing = cats.firstOrNull { it.isPayrollLinked }
            ?: cats.firstOrNull { it.name.equals("Salaries and Wages", ignoreCase = true) }
        if (existing != null) return existing
        val created = Step5BConstants.buildDefaultCategoryEntities(companyId)
            .firstOrNull { it.isPayrollLinked }
            ?: ExpenseCategoryEntity(
                id = "ecat_salaries_$companyId",
                companyId = companyId,
                name = "Salaries and Wages",
                iconKey = "BADGE",
                colorHex = "#5B3FD9",
                isSystemDefault = true,
                isPayrollLinked = true,
                sortOrder = 6,
                isActive = true,
                createdAt = now,
                updatedAt = now
            )
        upsertExpenseCategory(created)
        return created
    }

    private suspend fun recalculateRunSummary(
        run: PayrollRunEntity,
        now: Long
    ): PayrollRunEntity {
        val lines = getPayrollLinesForRunNow(run.id)
        val activeLines = lines.filter { it.lineStatus != Step6BConstants.LINE_SKIPPED }
        val totalGross = activeLines.sumOf { it.grossEarningsPaise }
        val totalDed = activeLines.sumOf { it.totalDeductionsPaise }
        val totalNet = activeLines.sumOf { it.netPayPaise }
        val totalPaid = activeLines.sumOf { it.paidPaise }
        val totalPending = activeLines.sumOf { it.pendingPaise }
        val nextStatus = when {
            run.status == Step6BConstants.RUN_DRAFT -> Step6BConstants.RUN_DRAFT
            activeLines.isNotEmpty() && totalPending == 0L && totalPaid >= totalNet && totalNet > 0L -> Step6BConstants.RUN_PAID
            totalPaid > 0L -> Step6BConstants.RUN_PARTIALLY_PAID
            else -> Step6BConstants.RUN_APPROVED
        }
        val updated = run.copy(
            status = nextStatus,
            employeeCount = activeLines.size,
            totalGrossPaise = totalGross,
            totalDeductionsPaise = totalDed,
            totalNetPaise = totalNet,
            totalPaidPaise = totalPaid,
            totalPendingPaise = totalPending,
            updatedAt = now
        )
        upsertPayrollRun(updated)
        return updated
    }
}
