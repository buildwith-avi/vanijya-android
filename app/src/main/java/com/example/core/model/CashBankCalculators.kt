package com.example.core.model

import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CashEntryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Pure-Kotlin integer-paise calculators for Cash Book, Bank Accounts, Dashboard Hero Card,
 * and Offline Bank Statement CSV Reconciliation. Zero floating-point currency math.
 */
object CashBankConstants {
    const val DIR_IN = "IN"
    const val DIR_OUT = "OUT"
    const val DIR_DEPOSIT = "DEPOSIT"
    const val DIR_WITHDRAWAL = "WITHDRAWAL"

    const val TYPE_SALE = "SALE"
    const val TYPE_PURCHASE = "PURCHASE"
    const val TYPE_PAYMENT_IN = "PAYMENT_IN"
    const val TYPE_PAYMENT_OUT = "PAYMENT_OUT"
    const val TYPE_CHEQUE_CLEAR = "CHEQUE_CLEAR"
    const val TYPE_EXPENSE = "EXPENSE"
    const val TYPE_PAYROLL = "PAYROLL"
    const val TYPE_MANUAL = "MANUAL"
    const val TYPE_ADJUSTMENT = "ADJUSTMENT"
    const val TYPE_DEPOSIT = "DEPOSIT"
    const val TYPE_WITHDRAWAL = "WITHDRAWAL"
    const val TYPE_TRANSFER_IN = "TRANSFER_IN"
    const val TYPE_TRANSFER_OUT = "TRANSFER_OUT"
    const val TYPE_BANK_CHARGE = "BANK_CHARGE"
    const val TYPE_INTEREST = "INTEREST"

    const val RECON_CLEARED = "CLEARED"
    const val RECON_UNCLEARED = "UNCLEARED"

    const val SOURCE_TXN = "TXN"
    const val SOURCE_PAYMENT = "PAYMENT"
    const val SOURCE_CHEQUE = "CHEQUE"
    const val SOURCE_TRANSFER = "TRANSFER"
    const val SOURCE_MANUAL = "MANUAL"
    const val SOURCE_ADJUSTMENT = "ADJUSTMENT"

    val defaultCashCategories: List<String> = listOf(
        "Sales Cash",
        "Customer Receipt",
        "Supplier Payment",
        "Shop Expenses",
        "Owner Drawing",
        "Capital Introduced",
        "Petty Cash",
        "Bank Transfer",
        "Cash Adjustment",
        "General"
    )

    val defaultBankCategories: List<String> = listOf(
        "Sales Settlement",
        "Customer Receipt",
        "Supplier Payment",
        "Bank Deposit",
        "Cash Withdrawal",
        "Internal Transfer",
        "Bank Charges",
        "Interest Credit",
        "Cheque Clearance",
        "General"
    )

    fun maskAccountNumber(accountNumber: String): String {
        val cleaned = accountNumber.trim()
        if (cleaned.isEmpty()) return "No A/C No."
        if (cleaned.length <= 4) return "••$cleaned"
        return "••${cleaned.takeLast(4)}"
    }

    fun isCashMode(mode: String): Boolean {
        return mode.trim().equals("CASH", ignoreCase = true)
    }

    fun isChequeMode(mode: String): Boolean {
        return mode.trim().equals("CHEQUE", ignoreCase = true)
    }

    fun parseModesSplit(modesSplitJson: String, primaryMode: String, fallbackTotalPaise: Long): List<Pair<String, Long>> {
        val raw = modesSplitJson.trim()
        if (raw.isBlank()) {
            return if (fallbackTotalPaise > 0L) listOf(primaryMode.ifBlank { "CASH" }.uppercase() to fallbackTotalPaise) else emptyList()
        }
        val parts = raw.split("|").mapNotNull { token ->
            val trimmed = token.trim()
            if (trimmed.isBlank()) return@mapNotNull null
            if (trimmed.contains(":")) {
                val mode = trimmed.substringBefore(":").trim().uppercase()
                val amt = trimmed.substringAfter(":").trim().toLongOrNull() ?: 0L
                if (mode.isNotBlank() && amt > 0L) mode to amt else null
            } else {
                // Single mode string without explicit amount (e.g. "CASH" or "UPI")
                trimmed.uppercase() to fallbackTotalPaise
            }
        }
        return if (parts.isNotEmpty()) parts else if (fallbackTotalPaise > 0L) listOf(primaryMode.ifBlank { "CASH" }.uppercase() to fallbackTotalPaise) else emptyList()
    }

    fun startOfDayMs(epochMs: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun endOfDayMs(epochMs: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMs
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun dayKey(epochMs: Long): String {
        return SimpleDateFormat("yyyyMMdd", Locale.US).format(epochMs)
    }
}

data class CashLedgerRow(
    val entry: CashEntryEntity,
    val cashInPaise: Long,
    val cashOutPaise: Long,
    val runningBalancePaise: Long
)

data class CashPeriodSummary(
    val openingBalancePaise: Long,
    val totalInPaise: Long,
    val totalOutPaise: Long,
    val closingBalancePaise: Long,
    val rows: List<CashLedgerRow>
)

data class CashDayClosingRecord(
    val dayKey: String,
    val dayStartMs: Long,
    val expectedClosingPaise: Long,
    val countedCashPaise: Long,
    val differencePaise: Long, // counted - expected (positive = surplus, negative = shortage)
    val closedAtMs: Long,
    val note: String = ""
) {
    fun toStorageString(): String = listOf(
        dayKey,
        dayStartMs.toString(),
        expectedClosingPaise.toString(),
        countedCashPaise.toString(),
        differencePaise.toString(),
        closedAtMs.toString(),
        note.replace("|", " ")
    ).joinToString("|")

    companion object {
        fun fromStorageString(raw: String): CashDayClosingRecord? {
            val parts = raw.split("|")
            if (parts.size < 6) return null
            return CashDayClosingRecord(
                dayKey = parts[0],
                dayStartMs = parts[1].toLongOrNull() ?: 0L,
                expectedClosingPaise = parts[2].toLongOrNull() ?: 0L,
                countedCashPaise = parts[3].toLongOrNull() ?: 0L,
                differencePaise = parts[4].toLongOrNull() ?: 0L,
                closedAtMs = parts[5].toLongOrNull() ?: 0L,
                note = parts.getOrNull(6).orEmpty()
            )
        }
    }
}

object CashBookCalculator {

    fun totalCashBalancePaise(allEntries: List<CashEntryEntity>): Long {
        var balance = 0L
        allEntries.forEach { entry ->
            if (!entry.isDeleted) {
                balance += if (entry.direction == CashBankConstants.DIR_IN) entry.amountPaise else -entry.amountPaise
            }
        }
        return balance
    }

    /**
     * Computes opening balance before [periodStartMs], chronological rows with running balance within
     * [periodStartMs]..[periodEndMs], and total in / out / closing balance.
     * Optional [displayPredicate] filters visible rows while preserving true opening/closing accounting
     * or computes filtered totals accurately.
     */
    fun computePeriodSummary(
        allEntries: List<CashEntryEntity>,
        periodStartMs: Long,
        periodEndMs: Long,
        displayPredicate: (CashEntryEntity) -> Boolean = { true }
    ): CashPeriodSummary {
        val activeChronological = allEntries
            .filter { !it.isDeleted }
            .sortedWith(compareBy<CashEntryEntity>({ it.entryDate }, { it.createdAt }, { it.id }))

        var openingBalance = 0L
        var runningBalance = 0L
        var totalIn = 0L
        var totalOut = 0L
        val rows = mutableListOf<CashLedgerRow>()

        for (entry in activeChronological) {
            val delta = if (entry.direction == CashBankConstants.DIR_IN) entry.amountPaise else -entry.amountPaise
            if (entry.entryDate < periodStartMs) {
                openingBalance += delta
                runningBalance = openingBalance
            } else if (entry.entryDate <= periodEndMs) {
                runningBalance += delta
                if (displayPredicate(entry)) {
                    val inAmt = if (entry.direction == CashBankConstants.DIR_IN) entry.amountPaise else 0L
                    val outAmt = if (entry.direction == CashBankConstants.DIR_OUT) entry.amountPaise else 0L
                    totalIn += inAmt
                    totalOut += outAmt
                    rows += CashLedgerRow(
                        entry = entry,
                        cashInPaise = inAmt,
                        cashOutPaise = outAmt,
                        runningBalancePaise = runningBalance
                    )
                }
            }
        }

        val closing = if (rows.isEmpty()) openingBalance else openingBalance + totalIn - totalOut
        // When unfiltered, runningBalance equals exact closing balance including all in-period entries.
        val finalClosing = if (displayPredicate == { true }) runningBalance else closing

        return CashPeriodSummary(
            openingBalancePaise = openingBalance,
            totalInPaise = totalIn,
            totalOutPaise = totalOut,
            closingBalancePaise = finalClosing,
            rows = rows
        )
    }

    /**
     * Unfiltered exact closing balance through [periodEndMs] (guaranteed invariant: equals sum of all cash entries up to periodEndMs).
     */
    fun exactBalanceAsOf(allEntries: List<CashEntryEntity>, asOfEndMs: Long): Long {
        var total = 0L
        allEntries.forEach { e ->
            if (!e.isDeleted && e.entryDate <= asOfEndMs) {
                total += if (e.direction == CashBankConstants.DIR_IN) e.amountPaise else -e.amountPaise
            }
        }
        return total
    }

    fun matchesTypeFilter(entry: CashEntryEntity, typeFilter: String): Boolean {
        return when (typeFilter) {
            "All", "" -> true
            "Sales" -> entry.entryType == CashBankConstants.TYPE_SALE
            "Purchases" -> entry.entryType == CashBankConstants.TYPE_PURCHASE
            "Payments" -> entry.entryType == CashBankConstants.TYPE_PAYMENT_IN || entry.entryType == CashBankConstants.TYPE_PAYMENT_OUT
            "Expenses" -> entry.entryType == CashBankConstants.TYPE_EXPENSE || entry.entryType == CashBankConstants.TYPE_PAYROLL
            "Manual" -> entry.entryType == CashBankConstants.TYPE_MANUAL || entry.entryType == CashBankConstants.TYPE_TRANSFER_IN || entry.entryType == CashBankConstants.TYPE_TRANSFER_OUT
            "Adjustment" -> entry.entryType == CashBankConstants.TYPE_ADJUSTMENT
            else -> entry.entryType.equals(typeFilter, ignoreCase = true)
        }
    }
}

data class BankLedgerRow(
    val entry: BankEntryEntity,
    val depositPaise: Long,
    val withdrawalPaise: Long,
    val runningBalancePaise: Long
)

data class BankAccountBalanceSnapshot(
    val account: BankAccountEntity,
    val currentBalancePaise: Long,
    val clearedBalancePaise: Long,
    val unclearedCount: Int,
    val unclearedNetPaise: Long,
    val miniTrendPoints: List<Float>
)

data class BankStatementSummary(
    val account: BankAccountEntity,
    val openingBalancePaise: Long,
    val totalDepositPaise: Long,
    val totalWithdrawalPaise: Long,
    val closingBalancePaise: Long,
    val clearedClosingBalancePaise: Long,
    val rows: List<BankLedgerRow>
)

object BankAccountCalculator {

    fun computeAccountBalancePaise(
        account: BankAccountEntity,
        allBankEntries: List<BankEntryEntity>
    ): Long {
        var balance = account.openingBalancePaise
        allBankEntries.forEach { e ->
            if (!e.isDeleted && e.bankAccountId == account.id) {
                balance += if (e.direction == CashBankConstants.DIR_DEPOSIT) e.amountPaise else -e.amountPaise
            }
        }
        return balance
    }

    fun computeAllAccountSnapshots(
        accounts: List<BankAccountEntity>,
        allBankEntries: List<BankEntryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<BankAccountBalanceSnapshot> {
        val activeEntriesByAccount = allBankEntries
            .filter { !it.isDeleted }
            .groupBy { it.bankAccountId }

        val dayMs = 86_400_000L
        val todayEnd = CashBankConstants.endOfDayMs(nowMs)

        return accounts.filter { !it.isDeleted }.map { acc ->
            val entries = activeEntriesByAccount[acc.id].orEmpty()
                .sortedWith(compareBy<BankEntryEntity>({ it.entryDate }, { it.createdAt }, { it.id }))
            var current = acc.openingBalancePaise
            var cleared = acc.openingBalancePaise
            var unclearedCount = 0
            var unclearedNet = 0L

            entries.forEach { e ->
                val delta = if (e.direction == CashBankConstants.DIR_DEPOSIT) e.amountPaise else -e.amountPaise
                current += delta
                if (e.reconciliationStatus == CashBankConstants.RECON_CLEARED) {
                    cleared += delta
                } else {
                    unclearedCount++
                    unclearedNet += delta
                }
            }

            // Build 7-day trend points normalized safely as Float for MiniTrendLine rendering
            val trendPoints = (6 downTo 0).map { daysAgo ->
                val cutoff = todayEnd - daysAgo * dayMs
                var balAtDay = if (acc.openingDate <= cutoff) acc.openingBalancePaise else acc.openingBalancePaise
                entries.forEach { e ->
                    if (e.entryDate <= cutoff) {
                        balAtDay += if (e.direction == CashBankConstants.DIR_DEPOSIT) e.amountPaise else -e.amountPaise
                    }
                }
                (balAtDay / 100L).toFloat()
            }

            BankAccountBalanceSnapshot(
                account = acc,
                currentBalancePaise = current,
                clearedBalancePaise = cleared,
                unclearedCount = unclearedCount,
                unclearedNetPaise = unclearedNet,
                miniTrendPoints = trendPoints
            )
        }
    }

    fun totalActiveBankBalancePaise(
        accounts: List<BankAccountEntity>,
        allBankEntries: List<BankEntryEntity>
    ): Long {
        return accounts
            .filter { !it.isDeleted && it.isActive }
            .sumOf { computeAccountBalancePaise(it, allBankEntries) }
    }

    fun computeBankStatement(
        account: BankAccountEntity,
        allBankEntries: List<BankEntryEntity>,
        periodStartMs: Long,
        periodEndMs: Long,
        displayPredicate: (BankEntryEntity) -> Boolean = { true }
    ): BankStatementSummary {
        val entries = allBankEntries
            .filter { !it.isDeleted && it.bankAccountId == account.id }
            .sortedWith(compareBy<BankEntryEntity>({ it.entryDate }, { it.createdAt }, { it.id }))

        var openingBalance = account.openingBalancePaise
        var runningBalance = account.openingBalancePaise
        var clearedBalance = account.openingBalancePaise
        var totalDeposit = 0L
        var totalWithdrawal = 0L
        val rows = mutableListOf<BankLedgerRow>()

        for (entry in entries) {
            val delta = if (entry.direction == CashBankConstants.DIR_DEPOSIT) entry.amountPaise else -entry.amountPaise
            if (entry.reconciliationStatus == CashBankConstants.RECON_CLEARED && entry.entryDate <= periodEndMs) {
                clearedBalance += delta
            }
            if (entry.entryDate < periodStartMs) {
                openingBalance += delta
                runningBalance = openingBalance
            } else if (entry.entryDate <= periodEndMs) {
                runningBalance += delta
                if (displayPredicate(entry)) {
                    val dep = if (entry.direction == CashBankConstants.DIR_DEPOSIT) entry.amountPaise else 0L
                    val wd = if (entry.direction == CashBankConstants.DIR_WITHDRAWAL) entry.amountPaise else 0L
                    totalDeposit += dep
                    totalWithdrawal += wd
                    rows += BankLedgerRow(
                        entry = entry,
                        depositPaise = dep,
                        withdrawalPaise = wd,
                        runningBalancePaise = runningBalance
                    )
                }
            }
        }

        return BankStatementSummary(
            account = account,
            openingBalancePaise = openingBalance,
            totalDepositPaise = totalDeposit,
            totalWithdrawalPaise = totalWithdrawal,
            closingBalancePaise = openingBalance + totalDeposit - totalWithdrawal,
            clearedClosingBalancePaise = clearedBalance,
            rows = rows
        )
    }

    fun matchesTypeFilter(entry: BankEntryEntity, typeFilter: String): Boolean {
        return when (typeFilter) {
            "All", "" -> true
            "Sales" -> entry.entryType == CashBankConstants.TYPE_SALE
            "Purchases" -> entry.entryType == CashBankConstants.TYPE_PURCHASE
            "Payments" -> entry.entryType == CashBankConstants.TYPE_PAYMENT_IN || entry.entryType == CashBankConstants.TYPE_PAYMENT_OUT
            "Cheques" -> entry.entryType == CashBankConstants.TYPE_CHEQUE_CLEAR || entry.paymentMode.equals("CHEQUE", ignoreCase = true)
            "Transfers" -> entry.entryType == CashBankConstants.TYPE_TRANSFER_IN || entry.entryType == CashBankConstants.TYPE_TRANSFER_OUT
            "Charges & Interest" -> entry.entryType == CashBankConstants.TYPE_BANK_CHARGE || entry.entryType == CashBankConstants.TYPE_INTEREST
            "Manual" -> entry.entryType == CashBankConstants.TYPE_DEPOSIT || entry.entryType == CashBankConstants.TYPE_WITHDRAWAL
            else -> entry.entryType.equals(typeFilter, ignoreCase = true)
        }
    }
}

// ============================================================================
// OFFLINE BANK STATEMENT CSV IMPORT & LOCAL RECONCILIATION AUTO-MATCHER
// ============================================================================

data class CsvColumnMapping(
    val dateColumnIndex: Int = 0,
    val particularsColumnIndex: Int = 1,
    val referenceColumnIndex: Int = -1,
    val debitColumnIndex: Int = 2,
    val creditColumnIndex: Int = 3,
    val signedAmountColumnIndex: Int = -1,
    val hasHeaderRow: Boolean = true
)

data class ParsedBankStatementCsvRow(
    val rowIndex: Int,
    val statementDateMs: Long,
    val rawDate: String,
    val particulars: String,
    val reference: String,
    val direction: String, // DEPOSIT | WITHDRAWAL
    val amountPaise: Long
)

data class BankReconciliationMatchCandidate(
    val csvRow: ParsedBankStatementCsvRow,
    val matchedEntry: BankEntryEntity,
    val dateDiffDays: Int
)

data class BankReconciliationMatchResult(
    val matchedPairs: List<BankReconciliationMatchCandidate>,
    val unmatchedCsvRows: List<ParsedBankStatementCsvRow>,
    val skippedRowCount: Int
)

object BankCsvReconciliationEngine {

    /**
     * Parses raw CSV text into rows of string columns (handles RFC-4180 quoted commas).
     */
    fun parseCsvGrid(csvText: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csvText.length) {
            val ch = csvText[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < csvText.length && csvText[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    currentRow += field.toString().trim()
                    field.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < csvText.length && csvText[i + 1] == '\n') {
                        i++
                    }
                    currentRow += field.toString().trim()
                    field.setLength(0)
                    if (currentRow.any { it.isNotBlank() }) {
                        result += currentRow.toList()
                    }
                    currentRow.clear()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += field.toString().trim()
            if (currentRow.any { it.isNotBlank() }) {
                result += currentRow.toList()
            }
        }
        return result
    }

    /**
     * Heuristically detects column indices from the CSV header row.
     */
    fun autoDetectMapping(grid: List<List<String>>): CsvColumnMapping {
        if (grid.isEmpty()) return CsvColumnMapping()
        val header = grid.first().map { it.trim().lowercase(Locale.US) }

        fun findCol(vararg keywords: String): Int =
            header.indexOfFirst { col -> keywords.any { kw -> col.contains(kw) } }

        val dateIdx = findCol("date", "txn date", "value date").takeIf { it >= 0 } ?: 0
        val descIdx = findCol("particular", "narration", "description", "remark", "detail").takeIf { it >= 0 }
            ?: if (header.size > 1) 1 else 0
        val refIdx = findCol("ref", "chq", "cheque", "utr", "instrument")
        val debitIdx = findCol("debit", "withdrawal", "dr", "paid out")
        val creditIdx = findCol("credit", "deposit", "cr", "paid in")
        val signedAmtIdx = if (debitIdx < 0 && creditIdx < 0) findCol("amount", "amt") else -1

        return CsvColumnMapping(
            dateColumnIndex = dateIdx,
            particularsColumnIndex = descIdx,
            referenceColumnIndex = refIdx,
            debitColumnIndex = if (debitIdx >= 0) debitIdx else if (signedAmtIdx < 0 && header.size > 2) 2 else -1,
            creditColumnIndex = if (creditIdx >= 0) creditIdx else if (signedAmtIdx < 0 && header.size > 3) 3 else -1,
            signedAmountColumnIndex = signedAmtIdx,
            hasHeaderRow = true
        )
    }

    /**
     * Exact integer-paise parser for CSV currency strings like "₹1,25,400.50", "-500", "(450.25)", "1200.5".
     * Zero floating-point arithmetic.
     */
    fun parseCurrencyToSignedPaise(raw: String): Long? {
        var cleaned = raw.trim()
        if (cleaned.isEmpty() || cleaned == "-" || cleaned.equals("null", ignoreCase = true)) return null

        var negative = false
        if (cleaned.startsWith("(") && cleaned.endsWith(")")) {
            negative = true
            cleaned = cleaned.substring(1, cleaned.length - 1).trim()
        }
        if (cleaned.endsWith("DR", ignoreCase = true)) {
            negative = true
            cleaned = cleaned.dropLast(2).trim()
        } else if (cleaned.endsWith("CR", ignoreCase = true)) {
            cleaned = cleaned.dropLast(2).trim()
        }
        cleaned = cleaned
            .replace("₹", "")
            .replace("INR", "", ignoreCase = true)
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
            .trim()

        if (cleaned.startsWith("-")) {
            negative = true
            cleaned = cleaned.substring(1)
        } else if (cleaned.startsWith("+")) {
            cleaned = cleaned.substring(1)
        }
        if (cleaned.isEmpty()) return null

        val parts = cleaned.split(".")
        if (parts.size > 2) return null
        val rupeesStr = parts[0].ifEmpty { "0" }
        val paiseRaw = if (parts.size == 2) parts[1] else "00"
        if (!rupeesStr.all { it.isDigit() } || !paiseRaw.all { it.isDigit() }) return null

        val rupees = rupeesStr.toLongOrNull() ?: return null
        val paise = when (paiseRaw.length) {
            0 -> 0L
            1 -> (paiseRaw.toLongOrNull() ?: 0L) * 10L
            else -> paiseRaw.substring(0, 2).toLongOrNull() ?: 0L
        }
        val totalPaise = rupees * 100L + paise
        return if (negative) -totalPaise else totalPaise
    }

    private val supportedDatePatterns = listOf(
        "dd/MM/yyyy",
        "dd-MM-yyyy",
        "yyyy-MM-dd",
        "dd MMM yyyy",
        "dd-MMM-yyyy",
        "dd/MM/yy",
        "dd-MM-yy",
        "MM/dd/yyyy"
    )

    fun parseDateMs(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        for (pattern in supportedDatePatterns) {
            val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val parsed = runCatching { sdf.parse(trimmed)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun extractStatementRows(
        grid: List<List<String>>,
        mapping: CsvColumnMapping
    ): Pair<List<ParsedBankStatementCsvRow>, Int> {
        val startIndex = if (mapping.hasHeaderRow) 1 else 0
        if (grid.size <= startIndex) return emptyList<ParsedBankStatementCsvRow>() to 0

        val parsed = mutableListOf<ParsedBankStatementCsvRow>()
        var skipped = 0

        for (r in startIndex until grid.size) {
            val row = grid[r]
            val rawDate = row.getOrNull(mapping.dateColumnIndex).orEmpty()
            val dateMs = parseDateMs(rawDate)
            if (dateMs == null) {
                skipped++
                continue
            }
            val particulars = row.getOrNull(mapping.particularsColumnIndex).orEmpty().ifBlank { "Bank Statement Entry" }
            val reference = if (mapping.referenceColumnIndex >= 0) row.getOrNull(mapping.referenceColumnIndex).orEmpty() else ""

            var direction: String? = null
            var amountPaise = 0L

            if (mapping.signedAmountColumnIndex >= 0) {
                val signed = parseCurrencyToSignedPaise(row.getOrNull(mapping.signedAmountColumnIndex).orEmpty())
                if (signed != null && signed != 0L) {
                    direction = if (signed > 0L) CashBankConstants.DIR_DEPOSIT else CashBankConstants.DIR_WITHDRAWAL
                    amountPaise = abs(signed)
                }
            } else {
                val credit = if (mapping.creditColumnIndex >= 0) {
                    parseCurrencyToSignedPaise(row.getOrNull(mapping.creditColumnIndex).orEmpty())?.let { abs(it) } ?: 0L
                } else 0L
                val debit = if (mapping.debitColumnIndex >= 0) {
                    parseCurrencyToSignedPaise(row.getOrNull(mapping.debitColumnIndex).orEmpty())?.let { abs(it) } ?: 0L
                } else 0L

                when {
                    credit > 0L -> {
                        direction = CashBankConstants.DIR_DEPOSIT
                        amountPaise = credit
                    }
                    debit > 0L -> {
                        direction = CashBankConstants.DIR_WITHDRAWAL
                        amountPaise = debit
                    }
                }
            }

            if (direction == null || amountPaise <= 0L) {
                skipped++
                continue
            }

            parsed += ParsedBankStatementCsvRow(
                rowIndex = r,
                statementDateMs = dateMs,
                rawDate = rawDate,
                particulars = particulars,
                reference = reference,
                direction = direction,
                amountPaise = amountPaise
            )
        }
        return parsed to skipped
    }

    /**
     * Matches imported CSV rows against uncleared `BankEntryEntity` rows by exact integer-paise amount,
     * matching direction (DEPOSIT/WITHDRAWAL), and date within [dateWindowDays] (default ±3 days).
     * Picks the closest-date candidate first and ensures 1-to-1 matching.
     */
    fun autoMatchRows(
        csvRows: List<ParsedBankStatementCsvRow>,
        unclearedEntries: List<BankEntryEntity>,
        dateWindowDays: Int = 3
    ): BankReconciliationMatchResult {
        val dayMs = 86_400_000L
        val availableEntries = unclearedEntries
            .filter { !it.isDeleted && it.reconciliationStatus != CashBankConstants.RECON_CLEARED }
            .toMutableList()

        val matched = mutableListOf<BankReconciliationMatchCandidate>()
        val unmatched = mutableListOf<ParsedBankStatementCsvRow>()

        for (csvRow in csvRows) {
            val csvDayStart = CashBankConstants.startOfDayMs(csvRow.statementDateMs)
            val candidates = availableEntries
                .filter { entry ->
                    entry.direction == csvRow.direction && entry.amountPaise == csvRow.amountPaise
                }
                .map { entry ->
                    val entryDayStart = CashBankConstants.startOfDayMs(entry.entryDate)
                    val diffDays = (abs(csvDayStart - entryDayStart) / dayMs).toInt()
                    val refBoost = if (csvRow.reference.isNotBlank() &&
                        (entry.referenceNo.equals(csvRow.reference, ignoreCase = true) ||
                            entry.sourceNumber.equals(csvRow.reference, ignoreCase = true))
                    ) 0 else 1
                    Triple(entry, diffDays, refBoost)
                }
                .filter { (_, diffDays, _) -> diffDays <= dateWindowDays }
                .sortedWith(compareBy({ it.third }, { it.second }, { it.first.entryDate }))

            val best = candidates.firstOrNull()
            if (best != null) {
                availableEntries.removeAll { it.id == best.first.id }
                matched += BankReconciliationMatchCandidate(
                    csvRow = csvRow,
                    matchedEntry = best.first,
                    dateDiffDays = best.second
                )
            } else {
                unmatched += csvRow
            }
        }

        return BankReconciliationMatchResult(
            matchedPairs = matched,
            unmatchedCsvRows = unmatched,
            skippedRowCount = 0
        )
    }
}
