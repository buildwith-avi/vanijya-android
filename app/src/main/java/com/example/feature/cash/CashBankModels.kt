package com.example.feature.cash

import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.BankReconciliationEntity
import com.example.core.database.BudgetEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.ChequeEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.RecurringTemplateEntity
import com.example.core.database.SettingEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TdsSectionEntity
import com.example.core.database.TxnEntity
import com.example.core.model.CashBankConstants
import com.example.core.pdf.PdfPrintSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class CashBankTab(val label: String) {
    CASH_BOOK("Cash Book"),
    BANK("Bank"),
    EXPENSES("Expenses"),
    LOANS("Loans")
}

data class CashBankScreenData(
    val activeCompany: CompanyEntity? = null,
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val bankEntries: List<BankEntryEntity> = emptyList(),
    val bankReconciliations: List<BankReconciliationEntity> = emptyList(),
    val cheques: List<ChequeEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val transactions: List<TxnEntity> = emptyList(),
    val cashDayClosingSettings: List<SettingEntity> = emptyList(),
    // Step 5B
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val otherIncomes: List<OtherIncomeEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanSchedules: List<LoanScheduleEntity> = emptyList(),
    val recurringExpenses: List<RecurringTemplateEntity> = emptyList(),
    // Step 7B-1: Owner Capital & Drawings
    val capitalEntries: List<CapitalEntryEntity> = emptyList(),
    // Step 7B-2: Optional non-forcing TDS suggestion on Expenses
    val tdsSections: List<TdsSectionEntity> = emptyList(),
    val tdsEntries: List<TdsEntryEntity> = emptyList(),
    val hideAmounts: Boolean = false,
    val decimals: Int = 2,
    val pdfPrintSettings: PdfPrintSettings = PdfPrintSettings()
)

data class CashBankScreenCallbacks(
    val onSaveBankAccount: (BankAccountEntity) -> Unit = {},
    val onSaveCashEntry: (CashEntryEntity) -> Unit = {},
    val onDeleteCashEntry: (String) -> Unit = {},
    val onSaveBankEntry: (BankEntryEntity) -> Unit = {},
    val onDeleteBankEntry: (String) -> Unit = {},
    val onRecordTransfer: (
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        transferDate: Long,
        referenceNo: String,
        note: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    val onUpdateChequeStatus: (
        chequeId: String,
        newStatus: String,
        bounceChargesPaise: Long,
        bounceReason: String
    ) -> Unit = { _, _, _, _ -> },
    val onMarkBankEntryReconciled: (
        bankEntryId: String,
        cleared: Boolean,
        statementDate: Long,
        statementParticulars: String,
        statementReference: String
    ) -> Unit = { _, _, _, _, _ -> },
    val onApplyCsvReconciliationMatches: (
        bankAccountId: String,
        matches: List<Triple<String, Long, Pair<String, String>>>,
        unmatchedRecords: List<BankReconciliationEntity>,
        onDone: (Int) -> Unit
    ) -> Unit = { _, _, _, cb -> cb(0) },
    val onSaveCashDayClosing: (dayKey: String, serializedRecord: String) -> Unit = { _, _ -> },
    // Step 5B
    val onSaveExpenseCategory: (ExpenseCategoryEntity) -> Unit = {},
    val onSaveExpense: (ExpenseEntity) -> Unit = {},
    val onDeleteExpense: (String) -> Unit = {},
    val onRestoreExpense: (String) -> Unit = {},
    val onSaveOtherIncome: (OtherIncomeEntity) -> Unit = {},
    val onDeleteOtherIncome: (String) -> Unit = {},
    val onSaveBudget: (BudgetEntity) -> Unit = {},
    val onDeleteBudget: (String) -> Unit = {},
    val onSaveLoanWithSchedule: (LoanEntity) -> Unit = {},
    val onPayLoanEmi: (
        loanId: String,
        scheduleId: String,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String,
        note: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    val onRecordLoanPrepayment: (
        loanId: String,
        prepaymentPaise: Long,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String,
        note: String
    ) -> Unit = { _, _, _, _, _, _ -> },
    val onSaveRecurringExpense: (RecurringTemplateEntity) -> Unit = {},
    val onDeleteRecurringExpense: (String) -> Unit = {},
    val onPostRecurringExpenseNow: (String) -> Unit = {},
    // Step 7B-1: Owner Capital & Drawings
    val onRecordCapitalEntry: (
        entryType: String,
        amountPaise: Long,
        entryDateMs: Long,
        paymentMode: String,
        bankAccountId: String,
        bankAccountName: String,
        category: String,
        note: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    val onDeleteCapitalEntry: (String) -> Unit = {},
    val onSaveTdsEntry: (TdsEntryEntity) -> Unit = {},
    val onOpenSourceDocument: (sourceType: String, sourceId: String) -> Unit = { _, _ -> },
    val onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit = {},
    val onBack: () -> Unit = {}
)

/**
 * Bundled Cash & Bank shell properties so VanijyaMainShell stays well under Compose's ART 31-parameter limit.
 */
data class CashBankShellProps(
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val bankEntries: List<BankEntryEntity> = emptyList(),
    val bankReconciliations: List<BankReconciliationEntity> = emptyList(),
    val cashDayClosingSettings: List<SettingEntity> = emptyList(),
    // Step 5B
    val expenseCategories: List<ExpenseCategoryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val otherIncomes: List<OtherIncomeEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanSchedules: List<LoanScheduleEntity> = emptyList(),
    val recurringExpenses: List<RecurringTemplateEntity> = emptyList(),
    val onSaveBankAccount: (BankAccountEntity) -> Unit = {},
    val onSaveCashEntry: (CashEntryEntity) -> Unit = {},
    val onDeleteCashEntry: (String) -> Unit = {},
    val onSaveBankEntry: (BankEntryEntity) -> Unit = {},
    val onDeleteBankEntry: (String) -> Unit = {},
    val onRecordTransfer: (String, String, Long, Long, String, String) -> Unit = { _, _, _, _, _, _ -> },
    val onMarkBankEntryReconciled: (String, Boolean, Long, String, String) -> Unit = { _, _, _, _, _ -> },
    val onApplyCsvReconciliationMatches: (String, List<Triple<String, Long, Pair<String, String>>>, List<BankReconciliationEntity>, (Int) -> Unit) -> Unit = { _, _, _, cb -> cb(0) },
    val onSaveCashDayClosing: (String, String) -> Unit = { _, _ -> },
    val onDeletePayment: (String, String) -> Unit = { _, _ -> },
    val onSaveOrUpdateDocumentWithBank: ((
        com.example.core.database.TxnEntity,
        List<com.example.core.database.TxnLineEntity>,
        List<com.example.core.database.TxnChargeEntity>,
        List<com.example.core.database.TxnTaxLineEntity>,
        String?,
        String?,
        Long,
        String,
        String
    ) -> Unit)? = null,
    // Step 5B callbacks
    val onSaveExpenseCategory: (ExpenseCategoryEntity) -> Unit = {},
    val onSaveExpense: (ExpenseEntity) -> Unit = {},
    val onDeleteExpense: (String) -> Unit = {},
    val onRestoreExpense: (String) -> Unit = {},
    val onSaveOtherIncome: (OtherIncomeEntity) -> Unit = {},
    val onDeleteOtherIncome: (String) -> Unit = {},
    val onSaveBudget: (BudgetEntity) -> Unit = {},
    val onDeleteBudget: (String) -> Unit = {},
    val onSaveLoanWithSchedule: (LoanEntity) -> Unit = {},
    val onPayLoanEmi: (String, String, Long, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    val onRecordLoanPrepayment: (String, Long, Long, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    val onSaveRecurringExpense: (RecurringTemplateEntity) -> Unit = {},
    val onDeleteRecurringExpense: (String) -> Unit = {},
    val onPostRecurringExpenseNow: (String) -> Unit = {},
    // Step 7B-1: Owner Capital & Drawings
    val capitalEntries: List<CapitalEntryEntity> = emptyList(),
    val onRecordCapitalEntry: (String, Long, Long, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _, _ -> },
    val onDeleteCapitalEntry: (String) -> Unit = {},
    // Step 7B-2: Optional non-forcing TDS helper
    val tdsSections: List<TdsSectionEntity> = emptyList(),
    val tdsEntries: List<TdsEntryEntity> = emptyList(),
    val onSaveTdsEntry: (TdsEntryEntity) -> Unit = {}
)

/**
 * Compact snapshot passed into HomeDashboardScreen so the Hero Card, Summary Tiles,
 * Operational Alerts, and Notification Bell render 100% live Room-backed Cash, Bank,
 * Expense, Other Income, Budget, and Loan EMI data.
 */
data class CashBankDashboardSnapshot(
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val bankEntries: List<BankEntryEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val otherIncomes: List<OtherIncomeEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanSchedules: List<LoanScheduleEntity> = emptyList(),
    val txnLines: List<com.example.core.database.TxnLineEntity> = emptyList()
)

object CashBankUiUtils {
    /**
     * Exact integer-paise parser for user rupee input like "1250" or "1250.50". Zero floating-point math.
     */
    fun parseRupeesToPaise(raw: String): Long {
        val cleaned = raw.trim().replace(",", "").replace("₹", "").replace(" ", "")
        if (cleaned.isEmpty()) return 0L
        val negative = cleaned.startsWith("-")
        val unsigned = cleaned.removePrefix("-").removePrefix("+")
        val parts = unsigned.split(".")
        if (parts.size > 2) return 0L
        val rupees = parts[0].ifEmpty { "0" }.toLongOrNull() ?: return 0L
        val paiseStr = parts.getOrNull(1).orEmpty()
        val paise = when (paiseStr.length) {
            0 -> 0L
            1 -> (paiseStr.toLongOrNull() ?: 0L) * 10L
            else -> paiseStr.take(2).toLongOrNull() ?: 0L
        }
        val total = rupees * 100L + paise
        return if (negative) -total else total
    }

    fun formatDateShort(epochMs: Long): String {
        if (epochMs <= 0L) return "—"
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(epochMs))
    }

    fun formatDayPill(epochMs: Long): Pair<String, String> {
        val dayName = SimpleDateFormat("EEE", Locale.US).format(Date(epochMs))
        val dayNum = SimpleDateFormat("dd", Locale.US).format(Date(epochMs))
        return dayName to dayNum
    }

    fun formatMonthYear(epochMs: Long): String {
        return SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(epochMs))
    }

    /**
     * Resolves a date range preset into (startMs, endMs, periodLabel).
     * When preset == "Today" or "Selected Day", anchors to [selectedDayStartMs].
     */
    fun resolveDateRange(
        preset: String,
        selectedDayStartMs: Long,
        customStartMs: Long = selectedDayStartMs,
        customEndMs: Long = CashBankConstants.endOfDayMs(selectedDayStartMs)
    ): Triple<Long, Long, String> {
        val now = System.currentTimeMillis()
        val todayStart = CashBankConstants.startOfDayMs(now)
        val todayEnd = CashBankConstants.endOfDayMs(now)
        val dayMs = 86_400_000L

        return when (preset) {
            "Selected Day" -> {
                val start = CashBankConstants.startOfDayMs(selectedDayStartMs)
                val end = CashBankConstants.endOfDayMs(selectedDayStartMs)
                Triple(start, end, formatDateShort(start))
            }
            "Today" -> {
                val start = CashBankConstants.startOfDayMs(selectedDayStartMs)
                val end = CashBankConstants.endOfDayMs(selectedDayStartMs)
                val isActualToday = start == todayStart
                Triple(start, end, if (isActualToday) "Today (${formatDateShort(start)})" else formatDateShort(start))
            }
            "Yesterday" -> {
                val start = todayStart - dayMs
                val end = todayStart - 1L
                Triple(start, end, "Yesterday (${formatDateShort(start)})")
            }
            "7 days" -> {
                val start = todayStart - 6 * dayMs
                Triple(start, todayEnd, "Last 7 Days (${formatDateShort(start)} – ${formatDateShort(todayEnd)})")
            }
            "This month" -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = now
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val start = CashBankConstants.startOfDayMs(cal.timeInMillis)
                Triple(start, todayEnd, "This Month (${formatMonthYear(now)})")
            }
            "This FY" -> {
                val cal = Calendar.getInstance().apply { timeInMillis = now }
                val fyStartYear = if (cal.get(Calendar.MONTH) >= Calendar.APRIL) {
                    cal.get(Calendar.YEAR)
                } else {
                    cal.get(Calendar.YEAR) - 1
                }
                cal.set(fyStartYear, Calendar.APRIL, 1, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                Triple(start, todayEnd, "FY $fyStartYear–${(fyStartYear + 1).toString().takeLast(2)}")
            }
            "Custom" -> {
                val s = CashBankConstants.startOfDayMs(minOf(customStartMs, customEndMs))
                val e = CashBankConstants.endOfDayMs(maxOf(customStartMs, customEndMs))
                Triple(s, e, "${formatDateShort(s)} – ${formatDateShort(e)}")
            }
            else -> Triple(0L, Long.MAX_VALUE, "All Time")
        }
    }

    fun readableCashEntryType(entryType: String): String = when (entryType) {
        CashBankConstants.TYPE_SALE -> "Sale"
        CashBankConstants.TYPE_PURCHASE -> "Purchase"
        CashBankConstants.TYPE_PAYMENT_IN -> "Payment In"
        CashBankConstants.TYPE_PAYMENT_OUT -> "Payment Out"
        CashBankConstants.TYPE_EXPENSE -> "Expense"
        CashBankConstants.TYPE_PAYROLL -> "Payroll"
        CashBankConstants.TYPE_ADJUSTMENT -> "Adjustment"
        CashBankConstants.TYPE_TRANSFER_IN -> "Bank Transfer In"
        CashBankConstants.TYPE_TRANSFER_OUT -> "Bank Transfer Out"
        else -> "Manual"
    }

    fun readableBankEntryType(entryType: String): String = when (entryType) {
        CashBankConstants.TYPE_SALE -> "Sale"
        CashBankConstants.TYPE_PURCHASE -> "Purchase"
        CashBankConstants.TYPE_PAYMENT_IN -> "Payment In"
        CashBankConstants.TYPE_PAYMENT_OUT -> "Payment Out"
        CashBankConstants.TYPE_CHEQUE_CLEAR -> "Cheque Cleared"
        CashBankConstants.TYPE_EXPENSE -> "Expense"
        CashBankConstants.TYPE_PAYROLL -> "Payroll"
        CashBankConstants.TYPE_DEPOSIT -> "Deposit"
        CashBankConstants.TYPE_WITHDRAWAL -> "Withdrawal"
        CashBankConstants.TYPE_TRANSFER_IN -> "Transfer In"
        CashBankConstants.TYPE_TRANSFER_OUT -> "Transfer Out"
        CashBankConstants.TYPE_BANK_CHARGE -> "Bank Charges"
        CashBankConstants.TYPE_INTEREST -> "Interest Credit"
        else -> entryType
    }
}
