package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.core.model.CashBankConstants
import com.example.core.model.ExpenseGstCalculator
import com.example.core.model.LoanEmiCalculator
import com.example.core.model.Money
import com.example.core.model.RecurringExpenseEngine
import com.example.core.model.Step5BConstants
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class RecurringExpenseRunSummary(
    val autoPostedExpenses: List<ExpenseEntity> = emptyList(),
    val pendingAskMeTemplates: List<RecurringTemplateEntity> = emptyList()
)

@Dao
interface Step5BDao {

    // ========================================================================
    // 1. OBSERVERS & DIRECT QUERIES
    // ========================================================================

    @Query("SELECT * FROM expense_category WHERE company_id = :companyId AND is_deleted = 0 ORDER BY sort_order ASC, name ASC")
    fun observeExpenseCategories(companyId: String): Flow<List<ExpenseCategoryEntity>>

    @Query("SELECT * FROM expense_category WHERE company_id = :companyId AND is_deleted = 0 ORDER BY sort_order ASC, name ASC")
    suspend fun getExpenseCategoriesNow(companyId: String): List<ExpenseCategoryEntity>

    @Query("SELECT * FROM expense WHERE company_id = :companyId AND is_deleted = 0 ORDER BY expense_date DESC, created_at DESC")
    fun observeExpenses(companyId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expense WHERE company_id = :companyId AND is_deleted = 0 ORDER BY expense_date DESC, created_at DESC")
    suspend fun getExpensesNow(companyId: String): List<ExpenseEntity>

    @Query("SELECT * FROM expense WHERE id = :expenseId LIMIT 1")
    suspend fun getExpenseByIdAny(expenseId: String): ExpenseEntity?

    @Query("SELECT * FROM other_income WHERE company_id = :companyId AND is_deleted = 0 ORDER BY income_date DESC, created_at DESC")
    fun observeOtherIncomes(companyId: String): Flow<List<OtherIncomeEntity>>

    @Query("SELECT * FROM other_income WHERE company_id = :companyId AND is_deleted = 0 ORDER BY income_date DESC, created_at DESC")
    suspend fun getOtherIncomesNow(companyId: String): List<OtherIncomeEntity>

    @Query("SELECT * FROM other_income WHERE id = :incomeId LIMIT 1")
    suspend fun getOtherIncomeByIdAny(incomeId: String): OtherIncomeEntity?

    @Query("SELECT * FROM budget WHERE company_id = :companyId AND is_deleted = 0 ORDER BY category_name ASC")
    fun observeBudgets(companyId: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budget WHERE company_id = :companyId AND is_deleted = 0 ORDER BY category_name ASC")
    suspend fun getBudgetsNow(companyId: String): List<BudgetEntity>

    @Query("SELECT * FROM loan WHERE company_id = :companyId AND is_deleted = 0 ORDER BY status ASC, start_date DESC")
    fun observeLoans(companyId: String): Flow<List<LoanEntity>>

    @Query("SELECT * FROM loan WHERE company_id = :companyId AND is_deleted = 0 ORDER BY status ASC, start_date DESC")
    suspend fun getLoansNow(companyId: String): List<LoanEntity>

    @Query("SELECT * FROM loan WHERE id = :loanId AND is_deleted = 0 LIMIT 1")
    suspend fun getLoanByIdNow(loanId: String): LoanEntity?

    @Query("SELECT * FROM loan_schedule WHERE company_id = :companyId AND is_deleted = 0 ORDER BY due_date ASC, installment_no ASC")
    fun observeLoanSchedules(companyId: String): Flow<List<LoanScheduleEntity>>

    @Query("SELECT * FROM loan_schedule WHERE loan_id = :loanId AND is_deleted = 0 ORDER BY due_date ASC, installment_no ASC")
    suspend fun getLoanSchedulesForLoanNow(loanId: String): List<LoanScheduleEntity>

    @Query("SELECT * FROM loan_schedule WHERE id = :scheduleId AND is_deleted = 0 LIMIT 1")
    suspend fun getLoanScheduleByIdNow(scheduleId: String): LoanScheduleEntity?

    @Query("SELECT * FROM recurring_template WHERE company_id = :companyId AND doc_type = 'EXPENSE' AND is_deleted = 0 ORDER BY next_run_date ASC")
    fun observeRecurringExpenses(companyId: String): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_template WHERE company_id = :companyId AND doc_type = 'EXPENSE' AND is_deleted = 0 ORDER BY next_run_date ASC")
    suspend fun getRecurringExpensesNow(companyId: String): List<RecurringTemplateEntity>

    @Query("SELECT * FROM recurring_template WHERE id = :templateId AND is_deleted = 0 LIMIT 1")
    suspend fun getRecurringTemplateByIdNow(templateId: String): RecurringTemplateEntity?

    @Query("SELECT * FROM company WHERE id = :companyId LIMIT 1")
    suspend fun getCompanyByIdNow(companyId: String): CompanyEntity?

    @Query("SELECT * FROM bank_account WHERE company_id = :companyId AND is_deleted = 0 ORDER BY is_default DESC, is_active DESC, account_name ASC")
    suspend fun getBankAccountsNow(companyId: String): List<BankAccountEntity>

    @Query("SELECT * FROM bank_account WHERE id = :accountId AND is_deleted = 0 LIMIT 1")
    suspend fun getBankAccountByIdNow(accountId: String): BankAccountEntity?

    @Query("SELECT * FROM txn_tax_line WHERE txn_id = :txnId AND is_deleted = 0")
    suspend fun getTaxLinesForVoucherNow(txnId: String): List<TxnTaxLineEntity>

    // ========================================================================
    // 2. LOW-LEVEL UPSERTS & UPDATES
    // ========================================================================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenseCategories(categories: List<ExpenseCategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpenseCategory(category: ExpenseCategoryEntity)

    @Query("UPDATE expense_category SET is_deleted = 1, updated_at = :updatedAt WHERE id = :categoryId")
    suspend fun markExpenseCategoryDeleted(categoryId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Query("UPDATE expense SET is_deleted = :deleted, updated_at = :updatedAt WHERE id = :expenseId")
    suspend fun setExpenseDeletedFlag(expenseId: String, deleted: Boolean, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOtherIncome(income: OtherIncomeEntity)

    @Query("UPDATE other_income SET is_deleted = :deleted, updated_at = :updatedAt WHERE id = :incomeId")
    suspend fun setOtherIncomeDeletedFlag(incomeId: String, deleted: Boolean, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity)

    @Query("UPDATE budget SET is_deleted = 1, updated_at = :updatedAt WHERE id = :budgetId")
    suspend fun markBudgetDeleted(budgetId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoan(loan: LoanEntity)

    @Query("UPDATE loan SET is_deleted = 1, updated_at = :updatedAt WHERE id = :loanId")
    suspend fun markLoanDeleted(loanId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoanSchedule(row: LoanScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoanSchedules(rows: List<LoanScheduleEntity>)

    @Query("UPDATE loan_schedule SET is_deleted = 1, updated_at = :updatedAt WHERE loan_id = :loanId AND status != 'PAID'")
    suspend fun markUnpaidLoanSchedulesDeleted(loanId: String, updatedAt: Long)

    @Query("UPDATE loan_schedule SET is_deleted = 1, updated_at = :updatedAt WHERE loan_id = :loanId")
    suspend fun markAllLoanSchedulesDeleted(loanId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurringTemplate(template: RecurringTemplateEntity)

    @Query("UPDATE recurring_template SET is_deleted = 1, updated_at = :updatedAt WHERE id = :templateId")
    suspend fun markRecurringTemplateDeleted(templateId: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCashEntry(entry: CashEntryEntity)

    @Query("UPDATE cash_entry SET is_deleted = :deleted, updated_at = :updatedAt WHERE source_type = :sourceType AND source_id = :sourceId")
    suspend fun setCashEntryDeletedBySource(sourceType: String, sourceId: String, deleted: Boolean, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBankEntry(entry: BankEntryEntity)

    @Query("UPDATE bank_entry SET is_deleted = :deleted, updated_at = :updatedAt WHERE source_type = :sourceType AND source_id = :sourceId")
    suspend fun setBankEntryDeletedBySource(sourceType: String, sourceId: String, deleted: Boolean, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTaxLine(taxLine: TxnTaxLineEntity)

    @Query("UPDATE txn_tax_line SET is_deleted = :deleted, updated_at = :updatedAt WHERE txn_id = :txnId")
    suspend fun setTaxLinesDeletedByTxnId(txnId: String, deleted: Boolean, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("DELETE FROM loan_schedule")
    suspend fun clearLoanSchedules()

    @Query("DELETE FROM loan")
    suspend fun clearLoans()

    @Query("DELETE FROM budget")
    suspend fun clearBudgets()

    @Query("DELETE FROM other_income")
    suspend fun clearOtherIncomes()

    @Query("DELETE FROM expense")
    suspend fun clearExpenses()

    @Query("DELETE FROM expense_category")
    suspend fun clearExpenseCategories()

    // ========================================================================
    // 3. ATOMIC MULTI-TABLE TRANSACTIONS
    // ========================================================================

    @Transaction
    suspend fun seedDefaultExpenseCategoriesIfEmpty(companyId: String) {
        if (companyId.isBlank()) return
        val existing = getExpenseCategoriesNow(companyId)
        if (existing.isEmpty()) {
            upsertExpenseCategories(Step5BConstants.buildDefaultCategoryEntities(companyId))
        }
    }

    @Transaction
    suspend fun saveExpenseCategoryInTransaction(
        category: ExpenseCategoryEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): ExpenseCategoryEntity {
        val now = System.currentTimeMillis()
        val finalCat = category.copy(
            name = category.name.trim(),
            updatedAt = now
        )
        upsertExpenseCategory(finalCat)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalCat.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_EXPENSE_CATEGORY",
                entityType = "expense_category",
                entityId = finalCat.id,
                summary = "Saved expense category '${finalCat.name}'",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalCat
    }

    /**
     * Atomically writes the Expense, its GST tax lines (if enabled), and the Cash or Bank outflow entry
     * in ONE Room transaction. Editing an existing expense first reverses the prior cash/bank & tax rows.
     */
    @Transaction
    suspend fun saveExpenseInTransaction(
        expense: ExpenseEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): ExpenseEntity {
        val now = System.currentTimeMillis()
        val company = getCompanyByIdNow(expense.companyId)
        val expId = expense.id.ifBlank { "exp_${UUID.randomUUID()}" }
        val expNum = expense.expenseNumber.ifBlank { "EXP-${(now % 100000L).toString().padStart(5, '0')}" }

        // Reverse any old linked cash/bank/tax rows on edit
        setCashEntryDeletedBySource(Step5BConstants.SOURCE_EXPENSE, expId, true, now)
        setBankEntryDeletedBySource(Step5BConstants.SOURCE_EXPENSE, expId, true, now)
        setTaxLinesDeletedByTxnId(expId, true, now)

        val gstSplit = ExpenseGstCalculator.computeFromTotalInclusive(
            totalAmountPaise = expense.amountPaise,
            isGstEnabled = expense.isGstEnabled,
            gstRateBps = expense.gstRateBps,
            companyStateCode = company?.stateCode.orEmpty(),
            vendorGstin = expense.vendorGstin
        )

        val isCash = expense.paymentMode.uppercase() == "CASH"
        val resolvedBank = if (!isCash) {
            expense.bankAccountId.takeIf { it.isNotBlank() }?.let { getBankAccountByIdNow(it) }
                ?: getBankAccountsNow(expense.companyId).firstOrNull { it.isDefault && it.isActive }
                ?: getBankAccountsNow(expense.companyId).firstOrNull { it.isActive }
        } else null

        val cashEntryId = if (isCash) "ce_exp_$expId" else ""
        val bankEntryId = if (!isCash && resolvedBank != null) "be_exp_$expId" else ""

        val finalExpense = expense.copy(
            id = expId,
            expenseNumber = expNum,
            amountPaise = gstSplit.totalAmountPaise,
            taxablePaise = gstSplit.taxablePaise,
            cgstPaise = gstSplit.cgstPaise,
            sgstPaise = gstSplit.sgstPaise,
            igstPaise = gstSplit.igstPaise,
            gstTotalPaise = gstSplit.gstTotalPaise,
            bankAccountId = resolvedBank?.id ?: if (isCash) "" else expense.bankAccountId,
            bankAccountName = resolvedBank?.accountName ?: if (isCash) "" else expense.bankAccountName,
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            updatedAt = now,
            isDeleted = false
        )
        upsertExpense(finalExpense)

        if (finalExpense.isGstEnabled && finalExpense.gstTotalPaise > 0L) {
            upsertTaxLine(
                TxnTaxLineEntity(
                    id = "tax_exp_$expId",
                    companyId = finalExpense.companyId,
                    txnId = expId,
                    hsnSacCode = if (finalExpense.itcEligible) "ITC-EXP" else "EXP-GST",
                    description = "${finalExpense.categoryName} (${if (finalExpense.itcEligible) "ITC Eligible" else "Non-ITC"})",
                    uqc = "NOS",
                    totalQty = 1L,
                    taxablePaise = finalExpense.taxablePaise,
                    taxRateBps = finalExpense.gstRateBps,
                    cgstPaise = finalExpense.cgstPaise,
                    sgstPaise = finalExpense.sgstPaise,
                    igstPaise = finalExpense.igstPaise,
                    cessPaise = 0L,
                    totalTaxPaise = finalExpense.gstTotalPaise,
                    createdAt = now,
                    updatedAt = now,
                    isDeleted = false
                )
            )
        }

        if (isCash) {
            upsertCashEntry(
                CashEntryEntity(
                    id = cashEntryId,
                    companyId = finalExpense.companyId,
                    entryNumber = expNum,
                    entryDate = finalExpense.expenseDate,
                    direction = CashBankConstants.DIR_OUT,
                    entryType = CashBankConstants.TYPE_EXPENSE,
                    amountPaise = finalExpense.amountPaise,
                    category = finalExpense.categoryName,
                    partyId = finalExpense.vendorPartyId,
                    partyName = finalExpense.vendorName,
                    sourceType = Step5BConstants.SOURCE_EXPENSE,
                    sourceId = expId,
                    sourceNumber = expNum,
                    referenceNo = finalExpense.billNumber,
                    note = finalExpense.note.ifBlank { finalExpense.categoryName },
                    attachmentUri = finalExpense.receiptPhotoUri,
                    createdAt = now,
                    updatedAt = now,
                    isDeleted = false
                )
            )
        } else if (resolvedBank != null) {
            upsertBankEntry(
                BankEntryEntity(
                    id = bankEntryId,
                    companyId = finalExpense.companyId,
                    bankAccountId = resolvedBank.id,
                    bankAccountName = resolvedBank.accountName,
                    entryNumber = expNum,
                    entryDate = finalExpense.expenseDate,
                    direction = CashBankConstants.DIR_WITHDRAWAL,
                    entryType = CashBankConstants.TYPE_EXPENSE,
                    paymentMode = finalExpense.paymentMode.uppercase(),
                    amountPaise = finalExpense.amountPaise,
                    category = finalExpense.categoryName,
                    partyId = finalExpense.vendorPartyId,
                    partyName = finalExpense.vendorName,
                    sourceType = Step5BConstants.SOURCE_EXPENSE,
                    sourceId = expId,
                    sourceNumber = expNum,
                    referenceNo = finalExpense.billNumber,
                    note = finalExpense.note.ifBlank { finalExpense.categoryName },
                    attachmentUri = finalExpense.receiptPhotoUri,
                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                    createdAt = now,
                    updatedAt = now,
                    isDeleted = false
                )
            )
        }

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalExpense.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_EXPENSE",
                entityType = "expense",
                entityId = expId,
                summary = "Expense $expNum (${finalExpense.categoryName}) • ${Money(finalExpense.amountPaise).formatIndian()} via ${finalExpense.paymentMode}",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalExpense
    }

    @Transaction
    suspend fun deleteExpenseInTransaction(
        companyId: String,
        expenseId: String,
        userId: String = "owner",
        userName: String = "Owner"
    ) {
        val existing = getExpenseByIdAny(expenseId) ?: return
        val now = System.currentTimeMillis()
        setExpenseDeletedFlag(expenseId, true, now)
        setCashEntryDeletedBySource(Step5BConstants.SOURCE_EXPENSE, expenseId, true, now)
        setBankEntryDeletedBySource(Step5BConstants.SOURCE_EXPENSE, expenseId, true, now)
        setTaxLinesDeletedByTxnId(expenseId, true, now)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "DELETE_EXPENSE",
                entityType = "expense",
                entityId = expenseId,
                summary = "Deleted expense ${existing.expenseNumber} (${existing.categoryName}, ${Money(existing.amountPaise).formatIndian()}) & reversed ledger entry",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    @Transaction
    suspend fun restoreExpenseInTransaction(
        companyId: String,
        expenseId: String,
        userId: String = "owner",
        userName: String = "Owner"
    ) {
        val existing = getExpenseByIdAny(expenseId) ?: return
        saveExpenseInTransaction(existing.copy(isDeleted = false), userId, userName)
    }

    /**
     * Atomically writes Other Income, optional GST tax line, and Cash or Bank inflow entry.
     */
    @Transaction
    suspend fun saveOtherIncomeInTransaction(
        income: OtherIncomeEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): OtherIncomeEntity {
        val now = System.currentTimeMillis()
        val company = getCompanyByIdNow(income.companyId)
        val incId = income.id.ifBlank { "oinc_${UUID.randomUUID()}" }
        val incNum = income.incomeNumber.ifBlank { "INC-${(now % 100000L).toString().padStart(5, '0')}" }

        setCashEntryDeletedBySource(Step5BConstants.SOURCE_OTHER_INCOME, incId, true, now)
        setBankEntryDeletedBySource(Step5BConstants.SOURCE_OTHER_INCOME, incId, true, now)
        setTaxLinesDeletedByTxnId(incId, true, now)

        val gstSplit = ExpenseGstCalculator.computeFromTotalInclusive(
            totalAmountPaise = income.amountPaise,
            isGstEnabled = income.isGstEnabled,
            gstRateBps = income.gstRateBps,
            companyStateCode = company?.stateCode.orEmpty()
        )

        val isCash = income.paymentMode.uppercase() == "CASH"
        val resolvedBank = if (!isCash) {
            income.bankAccountId.takeIf { it.isNotBlank() }?.let { getBankAccountByIdNow(it) }
                ?: getBankAccountsNow(income.companyId).firstOrNull { it.isDefault && it.isActive }
                ?: getBankAccountsNow(income.companyId).firstOrNull { it.isActive }
        } else null

        val cashEntryId = if (isCash) "ce_inc_$incId" else ""
        val bankEntryId = if (!isCash && resolvedBank != null) "be_inc_$incId" else ""

        val finalIncome = income.copy(
            id = incId,
            incomeNumber = incNum,
            amountPaise = gstSplit.totalAmountPaise,
            taxablePaise = gstSplit.taxablePaise,
            cgstPaise = gstSplit.cgstPaise,
            sgstPaise = gstSplit.sgstPaise,
            igstPaise = gstSplit.igstPaise,
            gstTotalPaise = gstSplit.gstTotalPaise,
            bankAccountId = resolvedBank?.id ?: if (isCash) "" else income.bankAccountId,
            bankAccountName = resolvedBank?.accountName ?: if (isCash) "" else income.bankAccountName,
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            updatedAt = now,
            isDeleted = false
        )
        upsertOtherIncome(finalIncome)

        if (finalIncome.isGstEnabled && finalIncome.gstTotalPaise > 0L) {
            upsertTaxLine(
                TxnTaxLineEntity(
                    id = "tax_inc_$incId",
                    companyId = finalIncome.companyId,
                    txnId = incId,
                    hsnSacCode = "OTH-INC",
                    description = "Other Income: ${finalIncome.category}",
                    uqc = "NOS",
                    totalQty = 1L,
                    taxablePaise = finalIncome.taxablePaise,
                    taxRateBps = finalIncome.gstRateBps,
                    cgstPaise = finalIncome.cgstPaise,
                    sgstPaise = finalIncome.sgstPaise,
                    igstPaise = finalIncome.igstPaise,
                    cessPaise = 0L,
                    totalTaxPaise = finalIncome.gstTotalPaise,
                    createdAt = now,
                    updatedAt = now,
                    isDeleted = false
                )
            )
        }

        if (isCash) {
            upsertCashEntry(
                CashEntryEntity(
                    id = cashEntryId,
                    companyId = finalIncome.companyId,
                    entryNumber = incNum,
                    entryDate = finalIncome.incomeDate,
                    direction = CashBankConstants.DIR_IN,
                    entryType = Step5BConstants.TYPE_OTHER_INCOME,
                    amountPaise = finalIncome.amountPaise,
                    category = finalIncome.category,
                    partyId = finalIncome.partyId,
                    partyName = finalIncome.partyName,
                    sourceType = Step5BConstants.SOURCE_OTHER_INCOME,
                    sourceId = incId,
                    sourceNumber = incNum,
                    referenceNo = finalIncome.referenceNo,
                    note = finalIncome.note.ifBlank { "Other Income: ${finalIncome.category}" },
                    createdAt = now,
                    updatedAt = now,
                    isDeleted = false
                )
            )
        } else if (resolvedBank != null) {
            upsertBankEntry(
                BankEntryEntity(
                    id = bankEntryId,
                    companyId = finalIncome.companyId,
                    bankAccountId = resolvedBank.id,
                    bankAccountName = resolvedBank.accountName,
                    entryNumber = incNum,
                    entryDate = finalIncome.incomeDate,
                    direction = CashBankConstants.DIR_DEPOSIT,
                    entryType = Step5BConstants.TYPE_OTHER_INCOME,
                    paymentMode = finalIncome.paymentMode.uppercase(),
                    amountPaise = finalIncome.amountPaise,
                    category = finalIncome.category,
                    partyId = finalIncome.partyId,
                    partyName = finalIncome.partyName,
                    sourceType = Step5BConstants.SOURCE_OTHER_INCOME,
                    sourceId = incId,
                    sourceNumber = incNum,
                    referenceNo = finalIncome.referenceNo,
                    note = finalIncome.note.ifBlank { "Other Income: ${finalIncome.category}" },
                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                    createdAt = now,
                    updatedAt = now,
                    isDeleted = false
                )
            )
        }

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalIncome.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_OTHER_INCOME",
                entityType = "other_income",
                entityId = incId,
                summary = "Other Income $incNum (${finalIncome.category}) • ${Money(finalIncome.amountPaise).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalIncome
    }

    @Transaction
    suspend fun deleteOtherIncomeInTransaction(
        companyId: String,
        incomeId: String,
        userId: String = "owner",
        userName: String = "Owner"
    ) {
        val existing = getOtherIncomeByIdAny(incomeId) ?: return
        val now = System.currentTimeMillis()
        setOtherIncomeDeletedFlag(incomeId, true, now)
        setCashEntryDeletedBySource(Step5BConstants.SOURCE_OTHER_INCOME, incomeId, true, now)
        setBankEntryDeletedBySource(Step5BConstants.SOURCE_OTHER_INCOME, incomeId, true, now)
        setTaxLinesDeletedByTxnId(incomeId, true, now)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "DELETE_OTHER_INCOME",
                entityType = "other_income",
                entityId = incomeId,
                summary = "Deleted other income ${existing.incomeNumber} (${Money(existing.amountPaise).formatIndian()})",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    @Transaction
    suspend fun saveBudgetInTransaction(
        budget: BudgetEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): BudgetEntity {
        val now = System.currentTimeMillis()
        val finalBudget = budget.copy(updatedAt = now, isDeleted = false)
        upsertBudget(finalBudget)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalBudget.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_BUDGET",
                entityType = "budget",
                entityId = finalBudget.id,
                summary = "Set monthly budget for ${finalBudget.categoryName}: ${Money(finalBudget.monthlyLimitPaise).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalBudget
    }

    @Transaction
    suspend fun deleteBudgetInTransaction(
        companyId: String,
        budgetId: String,
        userId: String = "owner",
        userName: String = "Owner"
    ) {
        val now = System.currentTimeMillis()
        markBudgetDeleted(budgetId, now)
        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "DELETE_BUDGET",
                entityType = "budget",
                entityId = budgetId,
                summary = "Removed category budget",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /**
     * Atomically creates/updates a Loan Account and generates its full EMI schedule.
     */
    @Transaction
    suspend fun saveLoanWithScheduleInTransaction(
        loan: LoanEntity,
        userId: String = "owner",
        userName: String = "Owner"
    ): Pair<LoanEntity, List<LoanScheduleEntity>> {
        val now = System.currentTimeMillis()
        val loanId = loan.id.ifBlank { "loan_${UUID.randomUUID()}" }
        val existingSchedule = getLoanSchedulesForLoanNow(loanId)
        val hasPaidInstallments = existingSchedule.any { it.status == Step5BConstants.SCHEDULE_PAID }

        val finalSchedule: List<LoanScheduleEntity>
        val finalLoan: LoanEntity
        if (!hasPaidInstallments) {
            markAllLoanSchedulesDeleted(loanId, now)
            val generated = LoanEmiCalculator.generateSchedule(
                companyId = loan.companyId,
                loanId = loanId,
                principalPaise = loan.principalPaise,
                annualInterestRateBps = loan.interestRateBps,
                interestType = loan.interestType,
                startDateMs = loan.startDate,
                tenureMonths = loan.tenureMonths,
                paymentDay = loan.paymentDay,
                nowMs = now
            )
            finalSchedule = generated.schedule
            finalLoan = loan.copy(
                id = loanId,
                emiAmountPaise = generated.emiAmountPaise,
                outstandingPrincipalPaise = loan.principalPaise,
                totalInterestPaise = generated.totalInterestPaise,
                totalPaidPrincipalPaise = 0L,
                totalPaidInterestPaise = 0L,
                status = if (loan.principalPaise > 0L) Step5BConstants.LOAN_ACTIVE else Step5BConstants.LOAN_CLOSED,
                updatedAt = now,
                isDeleted = false
            )
            upsertLoan(finalLoan)
            upsertLoanSchedules(finalSchedule)
        } else {
            // Preserve existing paid schedule; update descriptive fields
            finalSchedule = existingSchedule
            finalLoan = loan.copy(id = loanId, updatedAt = now, isDeleted = false)
            upsertLoan(finalLoan)
        }

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = finalLoan.companyId,
                userId = userId,
                userName = userName,
                action = "SAVE_LOAN",
                entityType = "loan",
                entityId = loanId,
                summary = "${finalLoan.loanType} loan '${finalLoan.loanName}' • Principal ${Money(finalLoan.principalPaise).formatIndian()} • EMI ${Money(finalLoan.emiAmountPaise).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return finalLoan to finalSchedule
    }

    /**
     * Atomically pays a scheduled EMI: marks row PAID, posts Cash or Bank entry (outflow for BORROWED,
     * inflow for LENT), updates loan outstanding principal & paid totals, and logs to audit_log.
     */
    @Transaction
    suspend fun payLoanEmiInTransaction(
        companyId: String,
        loanId: String,
        scheduleId: String,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        note: String = "",
        userId: String = "owner",
        userName: String = "Owner"
    ): LoanScheduleEntity? {
        val loan = getLoanByIdNow(loanId) ?: return null
        val row = getLoanScheduleByIdNow(scheduleId) ?: return null
        if (row.status == Step5BConstants.SCHEDULE_PAID) return row

        val now = System.currentTimeMillis()
        val isCash = paymentMode.uppercase() == "CASH"
        val resolvedBank = if (!isCash) {
            bankAccountId.takeIf { it.isNotBlank() }?.let { getBankAccountByIdNow(it) }
                ?: loan.bankAccountId.takeIf { it.isNotBlank() }?.let { getBankAccountByIdNow(it) }
                ?: getBankAccountsNow(companyId).firstOrNull { it.isDefault && it.isActive }
                ?: getBankAccountsNow(companyId).firstOrNull { it.isActive }
        } else null

        val isBorrowed = loan.loanType == Step5BConstants.LOAN_BORROWED
        val cashEntryId = if (isCash) "ce_emi_${row.id}" else ""
        val bankEntryId = if (!isCash && resolvedBank != null) "be_emi_${row.id}" else ""
        val voucherRef = "EMI-${loan.loanName.take(6).uppercase()}-${row.installmentNo}"

        val updatedRow = row.copy(
            paidAmountPaise = row.emiAmountPaise,
            paidDate = paidDateMs,
            paymentMode = paymentMode.uppercase(),
            bankAccountId = resolvedBank?.id.orEmpty(),
            status = Step5BConstants.SCHEDULE_PAID,
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            note = note.ifBlank { "EMI #${row.installmentNo} for ${loan.loanName}" },
            updatedAt = now
        )
        upsertLoanSchedule(updatedRow)

        if (isCash) {
            upsertCashEntry(
                CashEntryEntity(
                    id = cashEntryId,
                    companyId = companyId,
                    entryNumber = voucherRef,
                    entryDate = paidDateMs,
                    direction = if (isBorrowed) CashBankConstants.DIR_OUT else CashBankConstants.DIR_IN,
                    entryType = Step5BConstants.TYPE_LOAN_EMI,
                    amountPaise = row.emiAmountPaise,
                    category = if (isBorrowed) "Loan EMI Paid" else "Loan EMI Received",
                    partyId = loan.partyId,
                    partyName = loan.partyName.ifBlank { loan.loanName },
                    sourceType = Step5BConstants.SOURCE_LOAN_EMI,
                    sourceId = row.id,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = updatedRow.note,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else if (resolvedBank != null) {
            upsertBankEntry(
                BankEntryEntity(
                    id = bankEntryId,
                    companyId = companyId,
                    bankAccountId = resolvedBank.id,
                    bankAccountName = resolvedBank.accountName,
                    entryNumber = voucherRef,
                    entryDate = paidDateMs,
                    direction = if (isBorrowed) CashBankConstants.DIR_WITHDRAWAL else CashBankConstants.DIR_DEPOSIT,
                    entryType = Step5BConstants.TYPE_LOAN_EMI,
                    paymentMode = paymentMode.uppercase(),
                    amountPaise = row.emiAmountPaise,
                    category = if (isBorrowed) "Loan EMI Paid" else "Loan EMI Received",
                    partyId = loan.partyId,
                    partyName = loan.partyName.ifBlank { loan.loanName },
                    sourceType = Step5BConstants.SOURCE_LOAN_EMI,
                    sourceId = row.id,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = updatedRow.note,
                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        // Recompute loan totals from persisted schedule
        val allRows = getLoanSchedulesForLoanNow(loanId)
        val paidRows = allRows.filter { it.status == Step5BConstants.SCHEDULE_PAID }
        val totalPaidPrincipal = paidRows.sumOf { it.principalComponentPaise }
        val totalPaidInterest = paidRows.sumOf { it.interestComponentPaise }
        val newOutstanding = (loan.principalPaise - totalPaidPrincipal).coerceAtLeast(0L)
        upsertLoan(
            loan.copy(
                outstandingPrincipalPaise = newOutstanding,
                totalPaidPrincipalPaise = totalPaidPrincipal,
                totalPaidInterestPaise = totalPaidInterest,
                status = if (newOutstanding == 0L) Step5BConstants.LOAN_CLOSED else Step5BConstants.LOAN_ACTIVE,
                updatedAt = now
            )
        )

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "PAY_LOAN_EMI",
                entityType = "loan_schedule",
                entityId = row.id,
                summary = "Paid EMI #${row.installmentNo} for '${loan.loanName}' • ${Money(row.emiAmountPaise).formatIndian()} via $paymentMode",
                createdAt = now,
                updatedAt = now
            )
        )
        return updatedRow
    }

    /**
     * Atomically records a Loan Prepayment toward principal, posts cash/bank entry, and regenerates
     * remaining unpaid EMI installments against the reduced principal.
     */
    @Transaction
    suspend fun recordLoanPrepaymentInTransaction(
        companyId: String,
        loanId: String,
        prepaymentAmountPaise: Long,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        note: String = "",
        userId: String = "owner",
        userName: String = "Owner"
    ): LoanEntity? {
        val loan = getLoanByIdNow(loanId) ?: return null
        val appliedPrepay = prepaymentAmountPaise.coerceIn(0L, loan.outstandingPrincipalPaise)
        if (appliedPrepay <= 0L) return loan

        val now = System.currentTimeMillis()
        val isCash = paymentMode.uppercase() == "CASH"
        val resolvedBank = if (!isCash) {
            bankAccountId.takeIf { it.isNotBlank() }?.let { getBankAccountByIdNow(it) }
                ?: loan.bankAccountId.takeIf { it.isNotBlank() }?.let { getBankAccountByIdNow(it) }
                ?: getBankAccountsNow(companyId).firstOrNull { it.isDefault && it.isActive }
                ?: getBankAccountsNow(companyId).firstOrNull { it.isActive }
        } else null

        val isBorrowed = loan.loanType == Step5BConstants.LOAN_BORROWED
        val existingRows = getLoanSchedulesForLoanNow(loanId)
        val unpaidRows = existingRows.filter { it.status != Step5BConstants.SCHEDULE_PAID && it.entryType == Step5BConstants.SCHEDULE_EMI }
        val maxInstNo = existingRows.maxOfOrNull { it.installmentNo } ?: 0
        val prepayRowId = "prepay_${loanId}_${UUID.randomUUID().toString().take(8)}"
        val cashEntryId = if (isCash) "ce_$prepayRowId" else ""
        val bankEntryId = if (!isCash && resolvedBank != null) "be_$prepayRowId" else ""
        val voucherRef = "PREP-${loan.loanName.take(6).uppercase()}"

        val newOutstanding = (loan.outstandingPrincipalPaise - appliedPrepay).coerceAtLeast(0L)
        val prepayRow = LoanScheduleEntity(
            id = prepayRowId,
            companyId = companyId,
            loanId = loanId,
            installmentNo = maxInstNo + 1,
            dueDate = paidDateMs,
            openingPrincipalPaise = loan.outstandingPrincipalPaise,
            principalComponentPaise = appliedPrepay,
            interestComponentPaise = 0L,
            emiAmountPaise = appliedPrepay,
            closingPrincipalPaise = newOutstanding,
            paidAmountPaise = appliedPrepay,
            paidDate = paidDateMs,
            paymentMode = paymentMode.uppercase(),
            bankAccountId = resolvedBank?.id.orEmpty(),
            entryType = Step5BConstants.SCHEDULE_PREPAYMENT,
            status = Step5BConstants.SCHEDULE_PAID,
            cashEntryId = cashEntryId,
            bankEntryId = bankEntryId,
            note = note.ifBlank { "Principal prepayment for ${loan.loanName}" },
            createdAt = now,
            updatedAt = now
        )

        // Delete old unpaid EMIs and insert prepayment + recalculated remaining EMIs
        markUnpaidLoanSchedulesDeleted(loanId, now)
        upsertLoanSchedule(prepayRow)

        val remainingMonths = unpaidRows.size.coerceAtLeast(1)
        val regenerated = if (newOutstanding > 0L) {
            LoanEmiCalculator.generateSchedule(
                companyId = companyId,
                loanId = loanId,
                principalPaise = newOutstanding,
                annualInterestRateBps = loan.interestRateBps,
                interestType = loan.interestType,
                startDateMs = paidDateMs,
                tenureMonths = remainingMonths,
                paymentDay = loan.paymentDay,
                startInstallmentNo = maxInstNo + 2,
                nowMs = now
            )
        } else null

        if (regenerated != null && regenerated.schedule.isNotEmpty()) {
            upsertLoanSchedules(regenerated.schedule)
        }

        if (isCash) {
            upsertCashEntry(
                CashEntryEntity(
                    id = cashEntryId,
                    companyId = companyId,
                    entryNumber = voucherRef,
                    entryDate = paidDateMs,
                    direction = if (isBorrowed) CashBankConstants.DIR_OUT else CashBankConstants.DIR_IN,
                    entryType = Step5BConstants.TYPE_LOAN_PREPAYMENT,
                    amountPaise = appliedPrepay,
                    category = if (isBorrowed) "Loan Prepayment" else "Loan Principal Repaid",
                    partyId = loan.partyId,
                    partyName = loan.partyName.ifBlank { loan.loanName },
                    sourceType = Step5BConstants.SOURCE_LOAN_PREPAYMENT,
                    sourceId = prepayRowId,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = prepayRow.note,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else if (resolvedBank != null) {
            upsertBankEntry(
                BankEntryEntity(
                    id = bankEntryId,
                    companyId = companyId,
                    bankAccountId = resolvedBank.id,
                    bankAccountName = resolvedBank.accountName,
                    entryNumber = voucherRef,
                    entryDate = paidDateMs,
                    direction = if (isBorrowed) CashBankConstants.DIR_WITHDRAWAL else CashBankConstants.DIR_DEPOSIT,
                    entryType = Step5BConstants.TYPE_LOAN_PREPAYMENT,
                    paymentMode = paymentMode.uppercase(),
                    amountPaise = appliedPrepay,
                    category = if (isBorrowed) "Loan Prepayment" else "Loan Principal Repaid",
                    partyId = loan.partyId,
                    partyName = loan.partyName.ifBlank { loan.loanName },
                    sourceType = Step5BConstants.SOURCE_LOAN_PREPAYMENT,
                    sourceId = prepayRowId,
                    sourceNumber = voucherRef,
                    referenceNo = voucherRef,
                    note = prepayRow.note,
                    reconciliationStatus = CashBankConstants.RECON_UNCLEARED,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

        val allUpdatedRows = getLoanSchedulesForLoanNow(loanId)
        val paidRows = allUpdatedRows.filter { it.status == Step5BConstants.SCHEDULE_PAID }
        val totalPaidPrincipal = paidRows.sumOf { it.principalComponentPaise }
        val totalPaidInterest = paidRows.sumOf { it.interestComponentPaise }
        val totalScheduledInterest = allUpdatedRows.sumOf { it.interestComponentPaise }

        val updatedLoan = loan.copy(
            outstandingPrincipalPaise = newOutstanding,
            emiAmountPaise = regenerated?.emiAmountPaise ?: loan.emiAmountPaise,
            totalInterestPaise = totalScheduledInterest,
            totalPaidPrincipalPaise = totalPaidPrincipal,
            totalPaidInterestPaise = totalPaidInterest,
            status = if (newOutstanding == 0L) Step5BConstants.LOAN_CLOSED else Step5BConstants.LOAN_ACTIVE,
            updatedAt = now
        )
        upsertLoan(updatedLoan)

        insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = companyId,
                userId = userId,
                userName = userName,
                action = "LOAN_PREPAYMENT",
                entityType = "loan",
                entityId = loanId,
                summary = "Recorded prepayment of ${Money(appliedPrepay).formatIndian()} on '${loan.loanName}' • New outstanding ${Money(newOutstanding).formatIndian()}",
                createdAt = now,
                updatedAt = now
            )
        )
        return updatedLoan
    }

    /**
     * Processes all due recurring expenses for [companyId] up to [nowMs]:
     * - AUTO_POST templates automatically create Expense + Tax + Cash/Bank entries and advance nextRunDate.
     * - ASK_ME templates are returned as pending reminders for local notification & 1-tap approval.
     */
    @Transaction
    suspend fun processDueRecurringExpensesInTransaction(
        companyId: String,
        nowMs: Long = System.currentTimeMillis(),
        userId: String = "owner",
        userName: String = "Owner"
    ): RecurringExpenseRunSummary {
        val templates = getRecurringExpensesNow(companyId)
        val due = RecurringExpenseEngine.getDueExpenseTemplates(templates, nowMs)
        val posted = mutableListOf<ExpenseEntity>()
        val pendingAsk = mutableListOf<RecurringTemplateEntity>()

        for (tmpl in due) {
            if (tmpl.postingMode == Step5BConstants.POSTING_AUTO) {
                var runMs = tmpl.nextRunDate
                var safetyGuard = 0
                var lastId = tmpl.lastGeneratedTxnId
                while (runMs <= nowMs && safetyGuard < 12) {
                    val created = saveExpenseInTransaction(
                        expense = ExpenseEntity(
                            id = "exp_rec_${tmpl.id}_$runMs",
                            companyId = companyId,
                            expenseDate = runMs,
                            categoryId = tmpl.categoryId,
                            categoryName = tmpl.categoryName.ifBlank { "Miscellaneous" },
                            amountPaise = tmpl.estimatedGrandTotalPaise.coerceAtLeast(tmpl.defaultRatePaise),
                            isGstEnabled = tmpl.isGstEnabled,
                            gstRateBps = if (tmpl.isGstEnabled) tmpl.defaultTaxRateBps else 0,
                            itcEligible = tmpl.itcEligible,
                            vendorPartyId = tmpl.partyId,
                            vendorName = tmpl.partyName,
                            vendorGstin = tmpl.partyGstin,
                            paymentMode = tmpl.paymentMode.ifBlank { "CASH" },
                            bankAccountId = tmpl.bankAccountId,
                            bankAccountName = tmpl.bankAccountName,
                            note = tmpl.notes.ifBlank { "Recurring: ${tmpl.templateTitle}" },
                            sourceType = Step5BConstants.SOURCE_RECURRING,
                            sourceId = tmpl.id
                        ),
                        userId = userId,
                        userName = userName
                    )
                    posted += created
                    lastId = created.id
                    runMs = RecurringExpenseEngine.computeNextRunDateMs(runMs, tmpl.frequency)
                    safetyGuard++
                }
                upsertRecurringTemplate(
                    tmpl.copy(
                        nextRunDate = runMs,
                        lastGeneratedTxnId = lastId,
                        updatedAt = nowMs
                    )
                )
            } else {
                pendingAsk += tmpl
            }
        }
        return RecurringExpenseRunSummary(
            autoPostedExpenses = posted,
            pendingAskMeTemplates = pendingAsk
        )
    }

    @Transaction
    suspend fun postSingleRecurringExpenseInTransaction(
        companyId: String,
        templateId: String,
        nowMs: Long = System.currentTimeMillis(),
        userId: String = "owner",
        userName: String = "Owner"
    ): ExpenseEntity? {
        val tmpl = getRecurringTemplateByIdNow(templateId) ?: return null
        val runMs = tmpl.nextRunDate.coerceAtMost(nowMs)
        val created = saveExpenseInTransaction(
            expense = ExpenseEntity(
                id = "exp_rec_${tmpl.id}_${UUID.randomUUID().toString().take(8)}",
                companyId = companyId,
                expenseDate = runMs,
                categoryId = tmpl.categoryId,
                categoryName = tmpl.categoryName.ifBlank { "Miscellaneous" },
                amountPaise = tmpl.estimatedGrandTotalPaise.coerceAtLeast(tmpl.defaultRatePaise),
                isGstEnabled = tmpl.isGstEnabled,
                gstRateBps = if (tmpl.isGstEnabled) tmpl.defaultTaxRateBps else 0,
                itcEligible = tmpl.itcEligible,
                vendorPartyId = tmpl.partyId,
                vendorName = tmpl.partyName,
                vendorGstin = tmpl.partyGstin,
                paymentMode = tmpl.paymentMode.ifBlank { "CASH" },
                bankAccountId = tmpl.bankAccountId,
                bankAccountName = tmpl.bankAccountName,
                note = tmpl.notes.ifBlank { "Recurring: ${tmpl.templateTitle}" },
                sourceType = Step5BConstants.SOURCE_RECURRING,
                sourceId = tmpl.id
            ),
            userId = userId,
            userName = userName
        )
        val nextDate = RecurringExpenseEngine.computeNextRunDateMs(tmpl.nextRunDate, tmpl.frequency)
        upsertRecurringTemplate(
            tmpl.copy(
                nextRunDate = nextDate,
                lastGeneratedTxnId = created.id,
                updatedAt = nowMs
            )
        )
        return created
    }
}
