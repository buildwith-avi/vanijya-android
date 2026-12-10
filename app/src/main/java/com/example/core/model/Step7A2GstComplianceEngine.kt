package com.example.core.model

import android.util.Xml
import com.example.core.database.CompanyEntity
import com.example.core.database.EinvoiceInfoEntity
import com.example.core.database.EwayInfoEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GstDueDateEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.Gstr2bImportEntity
import com.example.core.database.Gstr2bRowEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.abs

// ============================================================================
// STEP 7A-2: FILING CALENDAR, SNAPSHOT DIFFS, E-INVOICE, E-WAY, GSTR-2B & GSTR-9
// Pure-Kotlin engines — 100% offline, integer paise (Long), editable rules.
// ============================================================================

object Step7A2Constants {
    const val RETURN_IFF = "IFF"
    const val RETURN_GSTR9 = "GSTR9"

    const val STATE_GROUP_ALL = "ALL"
    const val STATE_GROUP_1 = "GROUP_1" // QRMP GSTR-3B 22nd (MH, GJ, KA, TN, AP, TS, KL, MP, CG, GA, etc.)
    const val STATE_GROUP_2 = "GROUP_2" // QRMP GSTR-3B 24th (DL, UP, RJ, HR, PB, WB, BR, JH, OR, AS, HP, UK, JK, etc.)

    const val EINVOICE_NOT_GENERATED = "NOT_GENERATED"
    const val EINVOICE_JSON_EXPORTED = "JSON_EXPORTED"
    const val EINVOICE_IRN_ADDED = "IRN_ADDED"

    const val MODE_ROAD = "ROAD"
    const val MODE_RAIL = "RAIL"
    const val MODE_AIR = "AIR"
    const val MODE_SHIP = "SHIP"

    const val MATCH_MATCHED = "MATCHED"
    const val MATCH_MISMATCH = "MISMATCH"
    const val MATCH_PORTAL_ONLY = "PORTAL_ONLY"
    const val MATCH_BOOKS_ONLY = "BOOKS_ONLY"

    const val ACTION_NONE = "NONE"
    const val ACTION_ACCEPTED_PORTAL = "ACCEPTED_PORTAL"
    const val ACTION_MARKED_ELIGIBLE = "MARKED_ELIGIBLE"
    const val ACTION_MARKED_INELIGIBLE = "MARKED_INELIGIBLE"

    const val DISCLAIMER_DUE_DATES = "Verify due dates on the portal"
    const val DISCLAIMER_GSTR9 = "Helper for your CA — not a GST portal filing. Verify all tables with current GST rules or your CA."

    private val group1States = setOf("22", "23", "24", "25", "26", "27", "29", "30", "31", "32", "33", "34", "35", "36", "37")

    fun defaultStateGroupFor(stateCode: String): String =
        if (stateCode.trim().padStart(2, '0') in group1States) STATE_GROUP_1 else STATE_GROUP_2

    fun einvoiceStatusLabel(status: String): String = when (status) {
        EINVOICE_IRN_ADDED -> "IRN added"
        EINVOICE_JSON_EXPORTED -> "JSON exported"
        else -> "Not generated"
    }

    fun transportModeCode(mode: String): String = when (mode.uppercase()) {
        MODE_RAIL -> "2"
        MODE_AIR -> "3"
        MODE_SHIP -> "4"
        else -> "1"
    }

    fun defaultDueDates(companyId: String, nowMs: Long = System.currentTimeMillis()): List<GstDueDateEntity> = listOf(
        GstDueDateEntity(
            id = "due_${companyId}_gstr1_m",
            companyId = companyId,
            returnType = GstConstants.RETURN_GSTR1,
            filingFrequency = GstConstants.FREQ_MONTHLY,
            stateGroup = STATE_GROUP_ALL,
            dueDay = 11,
            dueMonthOffset = 1,
            effectiveFromMs = nowMs,
            notes = DISCLAIMER_DUE_DATES
        ),
        GstDueDateEntity(
            id = "due_${companyId}_gstr1_q",
            companyId = companyId,
            returnType = GstConstants.RETURN_GSTR1,
            filingFrequency = GstConstants.FREQ_QUARTERLY_QRMP,
            stateGroup = STATE_GROUP_ALL,
            dueDay = 13,
            dueMonthOffset = 1,
            effectiveFromMs = nowMs,
            notes = DISCLAIMER_DUE_DATES
        ),
        GstDueDateEntity(
            id = "due_${companyId}_iff_q",
            companyId = companyId,
            returnType = RETURN_IFF,
            filingFrequency = GstConstants.FREQ_QUARTERLY_QRMP,
            stateGroup = STATE_GROUP_ALL,
            dueDay = 13,
            dueMonthOffset = 1,
            effectiveFromMs = nowMs,
            notes = "Optional B2B Invoice Furnishing Facility for M1 & M2 of quarter. $DISCLAIMER_DUE_DATES"
        ),
        GstDueDateEntity(
            id = "due_${companyId}_gstr3b_m",
            companyId = companyId,
            returnType = GstConstants.RETURN_GSTR3B,
            filingFrequency = GstConstants.FREQ_MONTHLY,
            stateGroup = STATE_GROUP_ALL,
            dueDay = 20,
            dueMonthOffset = 1,
            effectiveFromMs = nowMs,
            notes = DISCLAIMER_DUE_DATES
        ),
        GstDueDateEntity(
            id = "due_${companyId}_gstr3b_q_g1",
            companyId = companyId,
            returnType = GstConstants.RETURN_GSTR3B,
            filingFrequency = GstConstants.FREQ_QUARTERLY_QRMP,
            stateGroup = STATE_GROUP_1,
            dueDay = 22,
            dueMonthOffset = 1,
            effectiveFromMs = nowMs,
            notes = "QRMP Group 1 states. $DISCLAIMER_DUE_DATES"
        ),
        GstDueDateEntity(
            id = "due_${companyId}_gstr3b_q_g2",
            companyId = companyId,
            returnType = GstConstants.RETURN_GSTR3B,
            filingFrequency = GstConstants.FREQ_QUARTERLY_QRMP,
            stateGroup = STATE_GROUP_2,
            dueDay = 24,
            dueMonthOffset = 1,
            effectiveFromMs = nowMs,
            notes = "QRMP Group 2 states. $DISCLAIMER_DUE_DATES"
        ),
        GstDueDateEntity(
            id = "due_${companyId}_cmp08_q",
            companyId = companyId,
            returnType = GstConstants.RETURN_CMP08,
            filingFrequency = GstConstants.FREQ_QUARTERLY_QRMP,
            stateGroup = STATE_GROUP_ALL,
            dueDay = 18,
            dueMonthOffset = 1,
            effectiveFromMs = nowMs,
            notes = "Composition quarterly statement. $DISCLAIMER_DUE_DATES"
        ),
        GstDueDateEntity(
            id = "due_${companyId}_gstr9_a",
            companyId = companyId,
            returnType = RETURN_GSTR9,
            filingFrequency = "ANNUAL",
            stateGroup = STATE_GROUP_ALL,
            dueDay = 31,
            dueMonthOffset = 9,
            annualDueMonth = 12,
            annualDueDay = 31,
            effectiveFromMs = nowMs,
            notes = "Annual return due Dec 31 after FY close. $DISCLAIMER_DUE_DATES"
        )
    )
}

// ============================================================================
// 1. FILING CALENDAR, DUE-DATE ENGINE & POST-FILING DIFF ENGINE
// ============================================================================

enum class PostFilingDocChangeType(val label: String) {
    ADDED("Added after filing"),
    EDITED("Edited after filing"),
    CANCELLED("Cancelled after filing"),
    REMOVED("Removed after filing")
}

data class PostFilingDocChange(
    val txnId: String,
    val docNumber: String,
    val docType: String,
    val changeType: PostFilingDocChangeType,
    val snapshotAmountPaise: Long,
    val currentAmountPaise: Long,
    val detail: String
)

data class PostFilingDiffReport(
    val snapshot: GstReturnSnapshotEntity,
    val hasChanges: Boolean,
    val snapshotTaxablePaise: Long,
    val currentTaxablePaise: Long,
    val snapshotOutputTaxPaise: Long,
    val currentOutputTaxPaise: Long,
    val snapshotItcPaise: Long,
    val currentItcPaise: Long,
    val snapshotNetCashPaise: Long,
    val currentNetCashPaise: Long,
    val snapshotDocCount: Int,
    val currentDocCount: Int,
    val changedDocs: List<PostFilingDocChange>
) {
    val taxableDiffPaise: Long get() = currentTaxablePaise - snapshotTaxablePaise
    val outputTaxDiffPaise: Long get() = currentOutputTaxPaise - snapshotOutputTaxPaise
    val itcDiffPaise: Long get() = currentItcPaise - snapshotItcPaise
    val netCashDiffPaise: Long get() = currentNetCashPaise - snapshotNetCashPaise
}

data class EnhancedGstFilingItem(
    val periodKey: String,
    val periodLabel: String,
    val periodStartMs: Long,
    val periodEndMs: Long,
    val returnType: String, // GSTR1, GSTR3B, IFF, CMP08, GSTR9
    val dueDateMs: Long,
    val status: String, // UPCOMING, DUE_SOON, OVERDUE, FILED
    val statusLabel: String,
    val arn: String,
    val filedDateMs: Long,
    val snapshot: GstReturnSnapshotEntity?,
    val postFilingDiff: PostFilingDiffReport?
) {
    val changedAfterFiling: Boolean get() = postFilingDiff?.hasChanges == true
}

data class GstNextDueAlertState(
    val hasAlert: Boolean,
    val returnType: String = "",
    val periodLabel: String = "",
    val dueDateMs: Long = 0L,
    val daysUntilDue: Long = 999L,
    val status: String = "UPCOMING", // OVERDUE, DUE_SOON, UPCOMING
    val message: String = "",
    val shouldNotifyToday: Boolean = false
)

object GstFilingCalendarEngine {

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun effectiveDueRules(
        companyId: String,
        storedRules: List<GstDueDateEntity>
    ): List<GstDueDateEntity> {
        val activeStored = storedRules.filter { !it.isDeleted && it.isActive }
        val defaults = Step7A2Constants.defaultDueDates(companyId)
        if (activeStored.isEmpty()) return defaults
        val merged = defaults.associateBy { "${it.returnType}|${it.filingFrequency}|${it.stateGroup}" }.toMutableMap()
        activeStored.forEach { rule ->
            merged["${rule.returnType}|${rule.filingFrequency}|${rule.stateGroup}"] = rule
        }
        return merged.values.toList()
    }

    fun resolveDueDateMs(
        periodEndMs: Long,
        fyStartYear: Int,
        returnType: String,
        filingFrequency: String,
        stateGroup: String,
        rules: List<GstDueDateEntity>,
        setting: GstSettingEntity
    ): Long {
        if (returnType == Step7A2Constants.RETURN_GSTR9) {
            val rule = rules.firstOrNull { it.returnType == Step7A2Constants.RETURN_GSTR9 && !it.isDeleted }
            val month = (rule?.annualDueMonth ?: 12).coerceIn(1, 12)
            val day = (rule?.annualDueDay ?: 31).coerceIn(1, 31)
            val cal = Calendar.getInstance()
            cal.set(fyStartYear + 1, month - 1, 1, 23, 59, 59)
            cal.set(Calendar.MILLISECOND, 999)
            cal.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
            return cal.timeInMillis
        }

        val matchedRule = rules.firstOrNull {
            it.returnType == returnType && it.filingFrequency == filingFrequency && it.stateGroup == stateGroup && !it.isDeleted
        } ?: rules.firstOrNull {
            it.returnType == returnType && it.filingFrequency == filingFrequency && it.stateGroup == Step7A2Constants.STATE_GROUP_ALL && !it.isDeleted
        } ?: rules.firstOrNull {
            it.returnType == returnType && !it.isDeleted
        }

        val dueDay = matchedRule?.dueDay ?: when (returnType) {
            GstConstants.RETURN_GSTR1 -> if (filingFrequency == GstConstants.FREQ_QUARTERLY_QRMP) setting.gstr1QuarterlyDueDay else setting.gstr1MonthlyDueDay
            Step7A2Constants.RETURN_IFF -> 13
            GstConstants.RETURN_GSTR3B -> if (filingFrequency == GstConstants.FREQ_QUARTERLY_QRMP) {
                if (stateGroup == Step7A2Constants.STATE_GROUP_2) 24 else setting.gstr3bQuarterlyDueDay
            } else setting.gstr3bMonthlyDueDay
            GstConstants.RETURN_CMP08 -> setting.cmp08DueDay
            else -> 20
        }
        val monthOffset = (matchedRule?.dueMonthOffset ?: 1).coerceAtLeast(1)

        val cal = Calendar.getInstance().apply { timeInMillis = periodEndMs }
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, monthOffset)
        val clampedDay = dueDay.coerceIn(1, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        cal.set(Calendar.DAY_OF_MONTH, clampedDay)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun startOfDayMs(ms: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = ms }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun daysBetween(fromMs: Long, toMs: Long): Long =
        (startOfDayMs(toMs) - startOfDayMs(fromMs)) / DAY_MS

    fun computeStatus(dueDateMs: Long, snapshot: GstReturnSnapshotEntity?, nowMs: Long): Pair<String, String> {
        if (snapshot?.status == GstConstants.STATUS_FILED) return "FILED" to "Filed"
        val daysLeft = daysBetween(nowMs, dueDateMs)
        return when {
            daysLeft < 0L -> "OVERDUE" to "Overdue"
            daysLeft <= 3L -> "DUE_SOON" to "Due soon"
            else -> "UPCOMING" to "Upcoming"
        }
    }

    fun buildEnhancedCalendar(
        fyStartYear: Int,
        setting: GstSettingEntity,
        dueRules: List<GstDueDateEntity>,
        snapshots: List<GstReturnSnapshotEntity>,
        allTransactions: List<TxnEntity>,
        allTxnLines: List<TxnLineEntity>,
        allTxnTaxLines: List<TxnTaxLineEntity>,
        allTxnLinks: List<TxnLinkEntity>,
        allPayments: List<com.example.core.database.PaymentEntity>,
        allExpenses: List<ExpenseEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<EnhancedGstFilingItem> {
        val rules = effectiveDueRules(setting.companyId, dueRules)
        val snapMap = snapshots.filter { !it.isDeleted }.associateBy { it.periodKey to it.returnType }
        val stateGroup = setting.stateGroup.ifBlank { Step7A2Constants.defaultStateGroupFor(setting.stateCode) }
        val isComposition = setting.registrationType == GstConstants.REG_COMPOSITION
        val isQrmp = !isComposition && setting.filingFrequency == GstConstants.FREQ_QUARTERLY_QRMP
        val freq = if (isComposition || isQrmp) GstConstants.FREQ_QUARTERLY_QRMP else GstConstants.FREQ_MONTHLY

        val items = mutableListOf<EnhancedGstFilingItem>()

        if (isComposition) {
            val quarters = GstPeriodHelper.periodsForFy(fyStartYear, GstConstants.FREQ_QUARTERLY_QRMP, setting.fyStartMonth)
            quarters.forEach { q ->
                val snap = snapMap[q.periodKey to GstConstants.RETURN_CMP08]
                val dueMs = resolveDueDateMs(q.endMs, fyStartYear, GstConstants.RETURN_CMP08, freq, stateGroup, rules, setting)
                val (st, lbl) = computeStatus(dueMs, snap, nowMs)
                val diff = snap?.takeIf { it.status == GstConstants.STATUS_FILED }?.let {
                    detectChangesAfterFiling(it, q, setting, allTransactions, allTxnLines, allTxnTaxLines, allTxnLinks, allPayments, allExpenses)
                }
                items += EnhancedGstFilingItem(
                    periodKey = q.periodKey,
                    periodLabel = q.label,
                    periodStartMs = q.startMs,
                    periodEndMs = q.endMs,
                    returnType = GstConstants.RETURN_CMP08,
                    dueDateMs = dueMs,
                    status = st,
                    statusLabel = lbl,
                    arn = snap?.arn.orEmpty(),
                    filedDateMs = snap?.filedDateMs ?: 0L,
                    snapshot = snap,
                    postFilingDiff = diff
                )
            }
        } else {
            val mainPeriods = GstPeriodHelper.periodsForFy(fyStartYear, freq, setting.fyStartMonth)
            mainPeriods.forEach { p ->
                listOf(GstConstants.RETURN_GSTR1, GstConstants.RETURN_GSTR3B).forEach { rType ->
                    val snap = snapMap[p.periodKey to rType]
                    val dueMs = resolveDueDateMs(p.endMs, fyStartYear, rType, freq, stateGroup, rules, setting)
                    val (st, lbl) = computeStatus(dueMs, snap, nowMs)
                    val diff = snap?.takeIf { it.status == GstConstants.STATUS_FILED }?.let {
                        detectChangesAfterFiling(it, p, setting, allTransactions, allTxnLines, allTxnTaxLines, allTxnLinks, allPayments, allExpenses)
                    }
                    items += EnhancedGstFilingItem(
                        periodKey = p.periodKey,
                        periodLabel = p.label,
                        periodStartMs = p.startMs,
                        periodEndMs = p.endMs,
                        returnType = rType,
                        dueDateMs = dueMs,
                        status = st,
                        statusLabel = lbl,
                        arn = snap?.arn.orEmpty(),
                        filedDateMs = snap?.filedDateMs ?: 0L,
                        snapshot = snap,
                        postFilingDiff = diff
                    )
                }
            }

            // Optional IFF entries for M1 & M2 of each quarter when QRMP + useIffForQrmp
            if (isQrmp && setting.useIffForQrmp) {
                val months = GstPeriodHelper.periodsForFy(fyStartYear, GstConstants.FREQ_MONTHLY, setting.fyStartMonth)
                months.forEachIndexed { idx, m ->
                    val monthInQuarter = (idx % 3) + 1
                    if (monthInQuarter == 1 || monthInQuarter == 2) {
                        val snap = snapMap[m.periodKey to Step7A2Constants.RETURN_IFF]
                        val dueMs = resolveDueDateMs(m.endMs, fyStartYear, Step7A2Constants.RETURN_IFF, GstConstants.FREQ_QUARTERLY_QRMP, stateGroup, rules, setting)
                        val (st, lbl) = computeStatus(dueMs, snap, nowMs)
                        val diff = snap?.takeIf { it.status == GstConstants.STATUS_FILED }?.let {
                            detectChangesAfterFiling(it, m, setting, allTransactions, allTxnLines, allTxnTaxLines, allTxnLinks, allPayments, allExpenses)
                        }
                        items += EnhancedGstFilingItem(
                            periodKey = m.periodKey,
                            periodLabel = "${m.label} (IFF)",
                            periodStartMs = m.startMs,
                            periodEndMs = m.endMs,
                            returnType = Step7A2Constants.RETURN_IFF,
                            dueDateMs = dueMs,
                            status = st,
                            statusLabel = lbl,
                            arn = snap?.arn.orEmpty(),
                            filedDateMs = snap?.filedDateMs ?: 0L,
                            snapshot = snap,
                            postFilingDiff = diff
                        )
                    }
                }
            }

            // Annual GSTR-9 entry for the FY
            val fyStartPeriod = GstPeriodHelper.periodsForFy(fyStartYear, GstConstants.FREQ_MONTHLY, setting.fyStartMonth)
            val fyStartMs = fyStartPeriod.first().startMs
            val fyEndMs = fyStartPeriod.last().endMs
            val gstr9Key = "FY_${fyStartYear}_${(fyStartYear + 1) % 100}"
            val gstr9Snap = snapMap[gstr9Key to Step7A2Constants.RETURN_GSTR9]
            val gstr9DueMs = resolveDueDateMs(fyEndMs, fyStartYear, Step7A2Constants.RETURN_GSTR9, "ANNUAL", stateGroup, rules, setting)
            val (g9St, g9Lbl) = computeStatus(gstr9DueMs, gstr9Snap, nowMs)
            items += EnhancedGstFilingItem(
                periodKey = gstr9Key,
                periodLabel = GstPeriodHelper.fyLabelFor(fyStartYear),
                periodStartMs = fyStartMs,
                periodEndMs = fyEndMs,
                returnType = Step7A2Constants.RETURN_GSTR9,
                dueDateMs = gstr9DueMs,
                status = g9St,
                statusLabel = g9Lbl,
                arn = gstr9Snap?.arn.orEmpty(),
                filedDateMs = gstr9Snap?.filedDateMs ?: 0L,
                snapshot = gstr9Snap,
                postFilingDiff = null
            )
        }

        return items.sortedBy { it.dueDateMs }
    }

    /**
     * Evaluates the soonest unfiled GST return for Dashboard alert strip, Bell, and WorkManager.
     * Local notification triggers ONLY 3 days before due date or ON the due date (max 1/day).
     */
    fun evaluateNextDueAlert(
        setting: GstSettingEntity,
        dueRules: List<GstDueDateEntity>,
        snapshots: List<GstReturnSnapshotEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): GstNextDueAlertState {
        if (setting.registrationType == GstConstants.REG_UNREGISTERED) {
            return GstNextDueAlertState(hasAlert = false)
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val fyYear = GstPeriodHelper.fyStartYearFor(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, setting.fyStartMonth)
        val combined = buildEnhancedCalendar(
            fyStartYear = fyYear - 1,
            setting = setting,
            dueRules = dueRules,
            snapshots = snapshots,
            allTransactions = emptyList(),
            allTxnLines = emptyList(),
            allTxnTaxLines = emptyList(),
            allTxnLinks = emptyList(),
            allPayments = emptyList(),
            allExpenses = emptyList(),
            nowMs = nowMs
        ) + buildEnhancedCalendar(
            fyStartYear = fyYear,
            setting = setting,
            dueRules = dueRules,
            snapshots = snapshots,
            allTransactions = emptyList(),
            allTxnLines = emptyList(),
            allTxnTaxLines = emptyList(),
            allTxnLinks = emptyList(),
            allPayments = emptyList(),
            allExpenses = emptyList(),
            nowMs = nowMs
        )

        val unfiled = combined
            .filter { it.status != "FILED" && it.returnType != Step7A2Constants.RETURN_IFF }
            .filter { it.periodEndMs <= nowMs + 31L * DAY_MS } // relevant past/current periods
            .sortedBy { it.dueDateMs }

        // Prefer due-soon / today first, then most recent overdue, then next upcoming
        val chosen = unfiled.firstOrNull { daysBetween(nowMs, it.dueDateMs) in 0L..3L }
            ?: unfiled.lastOrNull { daysBetween(nowMs, it.dueDateMs) < 0L }
            ?: unfiled.firstOrNull { daysBetween(nowMs, it.dueDateMs) > 3L }
            ?: return GstNextDueAlertState(hasAlert = false)

        val daysLeft = daysBetween(nowMs, chosen.dueDateMs)
        val dueDateText = SimpleDateFormat("dd MMM", Locale.ENGLISH).format(Date(chosen.dueDateMs))
        val msg = when {
            daysLeft < 0L -> "${chosen.returnType} (${chosen.periodLabel}) overdue since $dueDateText"
            daysLeft == 0L -> "${chosen.returnType} (${chosen.periodLabel}) due today ($dueDateText)"
            daysLeft == 1L -> "${chosen.returnType} (${chosen.periodLabel}) due tomorrow ($dueDateText)"
            daysLeft <= 3L -> "${chosen.returnType} (${chosen.periodLabel}) due in $daysLeft days ($dueDateText)"
            else -> "Next GST: ${chosen.returnType} due $dueDateText"
        }
        val shouldNotify = (daysLeft == 3L || daysLeft == 0L)
        return GstNextDueAlertState(
            hasAlert = true,
            returnType = chosen.returnType,
            periodLabel = chosen.periodLabel,
            dueDateMs = chosen.dueDateMs,
            daysUntilDue = daysLeft,
            status = chosen.status,
            message = msg,
            shouldNotifyToday = shouldNotify
        )
    }

    /**
     * Builds a frozen snapshot when the user marks a return period as Filed (or saves Draft).
     */
    fun buildFrozenSnapshot(
        companyId: String,
        period: GstPeriod,
        returnType: String,
        status: String,
        arn: String,
        filedDateMs: Long,
        notes: String,
        setting: GstSettingEntity,
        allTransactions: List<TxnEntity>,
        allTxnLines: List<TxnLineEntity>,
        allTxnTaxLines: List<TxnTaxLineEntity>,
        allTxnLinks: List<TxnLinkEntity>,
        allPayments: List<com.example.core.database.PaymentEntity>,
        allExpenses: List<ExpenseEntity>
    ): GstReturnSnapshotEntity {
        val periodTxns = relevantTxnsForReturn(period, returnType, allTransactions)
        val docSnapJson = encodeDocSnapshots(periodTxns)
        val fingerprint = computeFingerprint(periodTxns)

        return when (returnType) {
            GstConstants.RETURN_GSTR1, Step7A2Constants.RETURN_IFF -> {
                val g1 = Step7A1GstEngine.computeGstr1(period, setting, allTransactions, allTxnLines, allTxnTaxLines, allTxnLinks, allPayments)
                GstReturnSnapshotEntity(
                    id = "",
                    companyId = companyId,
                    periodKey = period.periodKey,
                    periodLabel = period.label,
                    returnType = returnType,
                    status = status,
                    arn = arn.trim().uppercase(),
                    filedDateMs = if (status == GstConstants.STATUS_FILED) filedDateMs else 0L,
                    taxableTotalPaise = g1.netOutwardTaxablePaise,
                    cgstTotalPaise = g1.netOutwardTax.cgstPaise,
                    sgstTotalPaise = g1.netOutwardTax.sgstPaise,
                    igstTotalPaise = g1.netOutwardTax.igstPaise,
                    cessTotalPaise = g1.netOutwardTax.cessPaise,
                    docCount = periodTxns.size,
                    docFingerprint = fingerprint,
                    docSnapshotsJson = docSnapJson,
                    notes = notes
                )
            }
            GstConstants.RETURN_CMP08 -> {
                val cmp = Step7A1GstEngine.computeCmp08(period, setting, allTransactions)
                GstReturnSnapshotEntity(
                    id = "",
                    companyId = companyId,
                    periodKey = period.periodKey,
                    periodLabel = period.label,
                    returnType = returnType,
                    status = status,
                    arn = arn.trim().uppercase(),
                    filedDateMs = if (status == GstConstants.STATUS_FILED) filedDateMs else 0L,
                    taxableTotalPaise = cmp.outwardTaxableTurnoverPaise,
                    cgstTotalPaise = cmp.cgstPayablePaise,
                    sgstTotalPaise = cmp.sgstPayablePaise,
                    igstTotalPaise = cmp.igstRcmPayablePaise,
                    netCashPayablePaise = cmp.totalTaxPayablePaise,
                    docCount = periodTxns.size,
                    docFingerprint = fingerprint,
                    docSnapshotsJson = docSnapJson,
                    notes = notes
                )
            }
            else -> {
                val g3b = Step7A1GstEngine.computeGstr3b(period, setting, allTransactions, allTxnLines, allTxnTaxLines, allTxnLinks, allExpenses)
                GstReturnSnapshotEntity(
                    id = "",
                    companyId = companyId,
                    periodKey = period.periodKey,
                    periodLabel = period.label,
                    returnType = returnType,
                    status = status,
                    arn = arn.trim().uppercase(),
                    filedDateMs = if (status == GstConstants.STATUS_FILED) filedDateMs else 0L,
                    taxableTotalPaise = g3b.table31Rows.sumOf { it.taxablePaise },
                    cgstTotalPaise = g3b.outputTax.cgstPaise,
                    sgstTotalPaise = g3b.outputTax.sgstPaise,
                    igstTotalPaise = g3b.outputTax.igstPaise,
                    cessTotalPaise = g3b.outputTax.cessPaise,
                    itcTotalPaise = g3b.netItcAvailable.totalPaise,
                    itcIgstPaise = g3b.netItcAvailable.igstPaise,
                    itcCgstPaise = g3b.netItcAvailable.cgstPaise,
                    itcSgstPaise = g3b.netItcAvailable.sgstPaise,
                    itcCessPaise = g3b.netItcAvailable.cessPaise,
                    netCashPayablePaise = g3b.taxPayable.totalNetCashPayablePaise,
                    docCount = periodTxns.size,
                    docFingerprint = fingerprint,
                    docSnapshotsJson = docSnapJson,
                    notes = notes
                )
            }
        }
    }

    /**
     * Compares a frozen FILED snapshot against current live books in the same period.
     * Detects edited, added, or cancelled documents after filing and produces an exact diff report.
     */
    fun detectChangesAfterFiling(
        snapshot: GstReturnSnapshotEntity,
        period: GstPeriod,
        setting: GstSettingEntity,
        allTransactions: List<TxnEntity>,
        allTxnLines: List<TxnLineEntity>,
        allTxnTaxLines: List<TxnTaxLineEntity>,
        allTxnLinks: List<TxnLinkEntity>,
        allPayments: List<com.example.core.database.PaymentEntity>,
        allExpenses: List<ExpenseEntity>
    ): PostFilingDiffReport {
        val currentSnap = buildFrozenSnapshot(
            companyId = snapshot.companyId,
            period = period,
            returnType = snapshot.returnType,
            status = snapshot.status,
            arn = snapshot.arn,
            filedDateMs = snapshot.filedDateMs,
            notes = snapshot.notes,
            setting = setting,
            allTransactions = allTransactions,
            allTxnLines = allTxnLines,
            allTxnTaxLines = allTxnTaxLines,
            allTxnLinks = allTxnLinks,
            allPayments = allPayments,
            allExpenses = allExpenses
        )

        val currentPeriodTxns = relevantTxnsForReturn(period, snapshot.returnType, allTransactions)
        val savedDocs = decodeDocSnapshots(snapshot.docSnapshotsJson)
        val currentById = currentPeriodTxns.associateBy { it.id }
        val savedById = savedDocs.associateBy { it.id }

        val changes = mutableListOf<PostFilingDocChange>()

        // Detect ADDED, EDITED, CANCELLED documents
        currentPeriodTxns.forEach { txn ->
            val prev = savedById[txn.id]
            val isCancelledNow = txn.status.equals("Cancelled", ignoreCase = true)
            if (prev == null) {
                // Only flag as added if snapshot recorded doc list or txn created/updated after filing
                if (savedDocs.isNotEmpty() || snapshot.docCount == 0 || (snapshot.filedDateMs > 0L && txn.createdAt > snapshot.filedDateMs)) {
                    changes += PostFilingDocChange(
                        txnId = txn.id,
                        docNumber = txn.docNumber,
                        docType = txn.docType,
                        changeType = if (isCancelledNow) PostFilingDocChangeType.CANCELLED else PostFilingDocChangeType.ADDED,
                        snapshotAmountPaise = 0L,
                        currentAmountPaise = txn.grandTotalPaise,
                        detail = "${SalesDocTypes.displayLabel(txn.docType)} added for ${Money(txn.grandTotalPaise).formatIndian()}"
                    )
                }
            } else {
                val wasCancelled = prev.status.equals("Cancelled", ignoreCase = true)
                when {
                    !wasCancelled && isCancelledNow -> {
                        changes += PostFilingDocChange(
                            txnId = txn.id,
                            docNumber = txn.docNumber,
                            docType = txn.docType,
                            changeType = PostFilingDocChangeType.CANCELLED,
                            snapshotAmountPaise = prev.totalPaise,
                            currentAmountPaise = 0L,
                            detail = "Cancelled after filing (was ${Money(prev.totalPaise).formatIndian()})"
                        )
                    }
                    prev.taxablePaise != txn.taxableSubtotalPaise ||
                        prev.taxPaise != txn.totalTaxPaise ||
                        prev.totalPaise != txn.grandTotalPaise ||
                        prev.status != txn.status -> {
                        changes += PostFilingDocChange(
                            txnId = txn.id,
                            docNumber = txn.docNumber,
                            docType = txn.docType,
                            changeType = PostFilingDocChangeType.EDITED,
                            snapshotAmountPaise = prev.totalPaise,
                            currentAmountPaise = txn.grandTotalPaise,
                            detail = "Changed from ${Money(prev.totalPaise).formatIndian()} to ${Money(txn.grandTotalPaise).formatIndian()}"
                        )
                    }
                }
            }
        }

        // Detect REMOVED / soft-deleted documents
        savedDocs.forEach { prev ->
            if (!currentById.containsKey(prev.id)) {
                changes += PostFilingDocChange(
                    txnId = prev.id,
                    docNumber = prev.docNumber,
                    docType = prev.docType,
                    changeType = PostFilingDocChangeType.REMOVED,
                    snapshotAmountPaise = prev.totalPaise,
                    currentAmountPaise = 0L,
                    detail = "Deleted or moved out of period (was ${Money(prev.totalPaise).formatIndian()})"
                )
            }
        }

        val snapOutTax = snapshot.cgstTotalPaise + snapshot.sgstTotalPaise + snapshot.igstTotalPaise + snapshot.cessTotalPaise
        val currOutTax = currentSnap.cgstTotalPaise + currentSnap.sgstTotalPaise + currentSnap.igstTotalPaise + currentSnap.cessTotalPaise

        val totalsChanged = snapshot.taxableTotalPaise != currentSnap.taxableTotalPaise ||
            snapOutTax != currOutTax ||
            snapshot.itcTotalPaise != currentSnap.itcTotalPaise ||
            snapshot.netCashPayablePaise != currentSnap.netCashPayablePaise

        val fingerprintChanged = snapshot.docFingerprint.isNotBlank() && snapshot.docFingerprint != currentSnap.docFingerprint

        return PostFilingDiffReport(
            snapshot = snapshot,
            hasChanges = totalsChanged || fingerprintChanged || changes.isNotEmpty(),
            snapshotTaxablePaise = snapshot.taxableTotalPaise,
            currentTaxablePaise = currentSnap.taxableTotalPaise,
            snapshotOutputTaxPaise = snapOutTax,
            currentOutputTaxPaise = currOutTax,
            snapshotItcPaise = snapshot.itcTotalPaise,
            currentItcPaise = currentSnap.itcTotalPaise,
            snapshotNetCashPaise = snapshot.netCashPayablePaise,
            currentNetCashPaise = currentSnap.netCashPayablePaise,
            snapshotDocCount = snapshot.docCount,
            currentDocCount = currentSnap.docCount,
            changedDocs = changes
        )
    }

    private fun relevantTxnsForReturn(period: GstPeriod, returnType: String, allTransactions: List<TxnEntity>): List<TxnEntity> {
        val inPeriod = allTransactions.filter { !it.isDeleted && it.txnDate in period.startMs..period.endMs }
        return when (returnType) {
            GstConstants.RETURN_GSTR1, Step7A2Constants.RETURN_IFF -> inPeriod.filter {
                it.docType == SalesDocTypes.TAX_INVOICE ||
                    it.docType == SalesDocTypes.BILL_OF_SUPPLY ||
                    it.docType == SalesDocTypes.CASH_SALE ||
                    it.docType == SalesDocTypes.CREDIT_NOTE ||
                    it.docType == SalesDocTypes.DEBIT_NOTE
            }
            else -> inPeriod.filter {
                it.docType == SalesDocTypes.TAX_INVOICE ||
                    it.docType == SalesDocTypes.BILL_OF_SUPPLY ||
                    it.docType == SalesDocTypes.CASH_SALE ||
                    it.docType == SalesDocTypes.CREDIT_NOTE ||
                    it.docType == SalesDocTypes.DEBIT_NOTE ||
                    it.docType == SalesDocTypes.PURCHASE_BILL
            }
        }.sortedBy { it.id }
    }

    private data class SavedDocSnapshot(
        val id: String,
        val docNumber: String,
        val docType: String,
        val status: String,
        val taxablePaise: Long,
        val taxPaise: Long,
        val totalPaise: Long
    )

    private fun encodeDocSnapshots(txns: List<TxnEntity>): String {
        val arr = JSONArray()
        txns.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("no", t.docNumber)
                    put("dt", t.docType)
                    put("st", t.status)
                    put("tx", t.taxableSubtotalPaise)
                    put("tax", t.totalTaxPaise)
                    put("tot", t.grandTotalPaise)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeDocSnapshots(json: String): List<SavedDocSnapshot> = runCatching {
        val arr = JSONArray(json.ifBlank { "[]" })
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            SavedDocSnapshot(
                id = o.optString("id"),
                docNumber = o.optString("no"),
                docType = o.optString("dt"),
                status = o.optString("st"),
                taxablePaise = o.optLong("tx"),
                taxPaise = o.optLong("tax"),
                totalPaise = o.optLong("tot")
            )
        }
    }.getOrDefault(emptyList())

    private fun computeFingerprint(txns: List<TxnEntity>): String =
        txns.joinToString("|") { "${it.id}:${it.status}:${it.taxableSubtotalPaise}:${it.totalTaxPaise}:${it.grandTotalPaise}" }
            .hashCode()
            .toString()
}

// ============================================================================
// 2. E-INVOICE & E-WAY BILL HELPER VALIDATION ENGINE
// ============================================================================

data class ComplianceValidationResult(
    val isValid: Boolean,
    val errors: List<String>,
    val warnings: List<String> = emptyList()
)

object EinvoiceEwayEngine {

    /**
     * E-invoice applies ONLY when setting.eInvoiceApplicable == true AND
     * document is B2B, Export/SEZ, or Credit/Debit Note (and not Cancelled).
     */
    fun isEinvoiceEligible(setting: GstSettingEntity, txn: TxnEntity): Boolean {
        if (!setting.eInvoiceApplicable) return false
        if (txn.status.equals("Cancelled", ignoreCase = true)) return false
        val isEligibleType = txn.docType == SalesDocTypes.TAX_INVOICE ||
            txn.docType == SalesDocTypes.CREDIT_NOTE ||
            txn.docType == SalesDocTypes.DEBIT_NOTE
        if (!isEligibleType) return false
        val isB2b = txn.partyGstin.isNotBlank() || txn.classification.equals("B2B", ignoreCase = true)
        val isExportOrSez = txn.supplyType.contains("EXPORT", ignoreCase = true) ||
            txn.supplyType.contains("SEZ", ignoreCase = true) ||
            txn.classification.equals("EXPORT", ignoreCase = true) ||
            txn.classification.equals("SEZ", ignoreCase = true)
        return isB2b || isExportOrSez
    }

    fun resolveEinvoiceStatus(info: EinvoiceInfoEntity?): String = when {
        info == null -> Step7A2Constants.EINVOICE_NOT_GENERATED
        info.irn.isNotBlank() -> Step7A2Constants.EINVOICE_IRN_ADDED
        info.jsonExportedAtMs > 0L || info.status == Step7A2Constants.EINVOICE_JSON_EXPORTED -> Step7A2Constants.EINVOICE_JSON_EXPORTED
        else -> Step7A2Constants.EINVOICE_NOT_GENERATED
    }

    fun validateEinvoiceForExport(
        company: CompanyEntity?,
        setting: GstSettingEntity,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        party: PartyEntity?
    ): ComplianceValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (!setting.eInvoiceApplicable) {
            errors += "E-invoice switch is off in GST Details."
        }
        val supGstin = setting.gstin.ifBlank { company?.gstin.orEmpty() }.trim().uppercase()
        if (supGstin.length != 15) {
            errors += "Supplier 15-character GSTIN is required."
        } else if (Validators.validateGstin(supGstin, verifyChecksumStrictly = true) is Validators.ValidationResult.Invalid) {
            errors += "Supplier GSTIN ($supGstin) failed checksum validation."
        }
        if (company?.businessName.isNullOrBlank()) {
            errors += "Supplier legal business name is required."
        }
        if (setting.stateCode.isBlank()) {
            errors += "Supplier state code is required."
        }

        val isExport = txn.supplyType.contains("EXPORT", ignoreCase = true)
        val buyerGstin = txn.partyGstin.trim().uppercase()
        if (!isExport) {
            if (buyerGstin.length != 15) {
                errors += "Buyer 15-character GSTIN is required for B2B e-invoice."
            } else if (Validators.validateGstin(buyerGstin, verifyChecksumStrictly = true) is Validators.ValidationResult.Invalid) {
                errors += "Buyer GSTIN ($buyerGstin) failed checksum validation."
            }
        }
        if (txn.partyName.isBlank()) errors += "Buyer legal name is required."
        if (txn.docNumber.isBlank()) errors += "Document number is required."
        if (txn.docNumber.length > 16) errors += "Document number exceeds IRP 16-character limit (${txn.docNumber})."
        if (txn.txnDate <= 0L) errors += "Document date is required."
        if (txn.placeOfSupplyStateCode.isBlank() && !isExport) errors += "Place of Supply state code is required."
        if (txn.grandTotalPaise <= 0L) errors += "Document value must be greater than zero."

        val activeLines = lines.filter { !it.isDeleted }
        if (activeLines.isEmpty()) {
            errors += "At least one line item is required for e-invoice JSON."
        } else {
            val minDigits = GstConstants.requiredHsnDigits(setting)
            activeLines.forEachIndexed { idx, ln ->
                val digits = ln.hsnSacCode.filter { it.isDigit() }
                if (digits.length < minDigits) {
                    errors += "Line ${idx + 1} (${ln.itemName}): HSN must be at least $minDigits digits."
                }
                if (ln.unit.isBlank()) warnings += "Line ${idx + 1} (${ln.itemName}): missing UQC unit; defaulting to NOS."
            }
        }
        if (company?.address.isNullOrBlank()) warnings += "Supplier address is blank; portal may require full address & 6-digit PIN."
        if (party?.stateName.isNullOrBlank()) warnings += "Buyer state/address is blank; verify buyer PIN before portal upload."

        return ComplianceValidationResult(errors.isEmpty(), errors, warnings)
    }

    /**
     * E-way bill applies to outward invoices & delivery challans (and debit notes / purchases).
     * Warning chip shows when value exceeds editable setting.ewayThresholdPaise and no EWB No is stored.
     */
    fun supportsEwayBill(txn: TxnEntity): Boolean =
        !txn.status.equals("Cancelled", ignoreCase = true) && txn.docType in setOf(
            SalesDocTypes.TAX_INVOICE,
            SalesDocTypes.BILL_OF_SUPPLY,
            SalesDocTypes.CASH_SALE,
            SalesDocTypes.DELIVERY_CHALLAN,
            SalesDocTypes.DEBIT_NOTE,
            SalesDocTypes.PURCHASE_BILL
        )

    fun isEwayRequiredWarning(setting: GstSettingEntity, txn: TxnEntity, eway: EwayInfoEntity?): Boolean {
        if (!supportsEwayBill(txn)) return false
        val threshold = setting.ewayThresholdPaise.coerceAtLeast(1L)
        return txn.grandTotalPaise > threshold && eway?.ewayBillNo.isNullOrBlank()
    }

    fun validateEwayForExport(
        company: CompanyEntity?,
        setting: GstSettingEntity,
        txn: TxnEntity,
        eway: EwayInfoEntity?
    ): ComplianceValidationResult {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        if (eway == null) {
            return ComplianceValidationResult(false, listOf("Enter transport, distance, from and to places before exporting E-Way JSON."))
        }
        if (setting.gstin.ifBlank { company?.gstin.orEmpty() }.length != 15) {
            errors += "Supplier 15-character GSTIN is required."
        }
        if (eway.fromPlace.isBlank()) errors += "From place is required."
        if (eway.toPlace.isBlank()) errors += "To place is required."
        if (eway.distanceKm <= 0) errors += "Approximate distance (km) must be greater than 0."
        if (eway.transportMode == Step7A2Constants.MODE_ROAD && eway.vehicleNo.isBlank() && eway.transporterId.isBlank()) {
            errors += "Enter either Vehicle Number or Transporter ID for Road transport."
        }
        if (eway.fromPincode.length != 6) warnings += "From PIN code is not 6 digits; verify on portal."
        if (eway.toPincode.length != 6) warnings += "To PIN code is not 6 digits; verify on portal."
        return ComplianceValidationResult(errors.isEmpty(), errors, warnings)
    }
}

// ============================================================================
// 3. GSTR-2B OFFLINE PARSER & RECONCILIATION ENGINE
// ============================================================================

data class ParsedGstr2bPortalRow(
    val supplierGstin: String,
    val supplierName: String,
    val invoiceNumber: String,
    val invoiceDateMs: Long,
    val invoiceType: String = "B2B",
    val posStateCode: String = "",
    val isReverseCharge: Boolean = false,
    val taxablePaise: Long,
    val igstPaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val cessPaise: Long,
    val itcAvailableFlag: String = "Y"
)

data class Gstr2bReconcileResult(
    val importEntity: Gstr2bImportEntity,
    val rows: List<Gstr2bRowEntity>
)

object Gstr2bReconciliationEngine {

    /**
     * Normalises invoice numbers for fuzzy matching:
     * - Trims & uppercases
     * - Strips spaces, hyphens, slashes, dots, underscores
     * - Strips leading zeros in numeric runs (e.g. "INV-0042" -> "INV42", "000123" -> "123")
     */
    fun normalizeInvoiceNumber(raw: String): String {
        val upper = raw.trim().uppercase(Locale.ENGLISH)
        if (upper.isEmpty()) return ""
        // Strip leading zeros in each numeric segment BEFORE stripping separators
        // so "AB/26-27/0007" -> "AB/26-27/7" -> "AB26277" matches "ab26277" / "AB-26-27-7"
        val normalizedDigits = upper.replace(Regex("\\d+")) { m ->
            val stripped = m.value.trimStart('0')
            stripped.ifEmpty { "0" }
        }
        return normalizedDigits.replace(Regex("[^A-Z0-9]"), "")
    }

    /**
     * Parses a user-downloaded GSTR-2B file (JSON, XLSX, or CSV) 100% offline.
     */
    fun parseGstr2bFileBytes(fileName: String, bytes: ByteArray): Pair<String, List<ParsedGstr2bPortalRow>> {
        val lower = fileName.lowercase(Locale.ENGLISH)
        return when {
            lower.endsWith(".xlsx") || isZipMagic(bytes) -> "XLSX" to parseXlsx(bytes)
            lower.endsWith(".csv") -> "CSV" to parseCsv(bytes.toString(Charsets.UTF_8))
            else -> "JSON" to parseJson(bytes.toString(Charsets.UTF_8))
        }
    }

    private fun isZipMagic(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    fun parseJson(rawJson: String): List<ParsedGstr2bPortalRow> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val rows = mutableListOf<ParsedGstr2bPortalRow>()

        // Support root array of flat rows
        if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                parseFlatJsonObject(arr.optJSONObject(i))?.let { rows += it }
            }
            return rows
        }

        val root = JSONObject(trimmed)
        // Official GSTN GSTR-2B structure: { "data": { "docdata": { "b2b": [...], "cdnr": [...] } } }
        val docData = root.optJSONObject("data")?.optJSONObject("docdata")
            ?: root.optJSONObject("docdata")
            ?: root

        val b2b = docData.optJSONArray("b2b")
        if (b2b != null) {
            for (i in 0 until b2b.length()) {
                val sup = b2b.optJSONObject(i) ?: continue
                val ctin = sup.optString("ctin").trim().uppercase()
                val trdnm = sup.optString("trdnm").ifBlank { sup.optString("supplier_name") }
                val invs = sup.optJSONArray("inv") ?: continue
                for (j in 0 until invs.length()) {
                    val inv = invs.optJSONObject(j) ?: continue
                    val inum = inv.optString("inum")
                    val idt = parseFlexibleDateMs(inv.optString("dt").ifBlank { inv.optString("idt") })
                    val pos = inv.optString("pos")
                    val rev = inv.optString("rev").equals("Y", ignoreCase = true)
                    val itcAvl = inv.optString("itcavl", "Y")
                    var txval = 0L
                    var igst = 0L
                    var cgst = 0L
                    var sgst = 0L
                    var cess = 0L
                    val items = inv.optJSONArray("items")
                    if (items != null && items.length() > 0) {
                        for (k in 0 until items.length()) {
                            val itObj = items.optJSONObject(k) ?: continue
                            val det = itObj.optJSONObject("itm_det") ?: itObj
                            txval += parseRupeesToPaise(det.opt("txval"))
                            igst += parseRupeesToPaise(det.opt("igst") ?: det.opt("iamt"))
                            cgst += parseRupeesToPaise(det.opt("cgst") ?: det.opt("camt"))
                            sgst += parseRupeesToPaise(det.opt("sgst") ?: det.opt("samt"))
                            cess += parseRupeesToPaise(det.opt("cess") ?: det.opt("csamt"))
                        }
                    } else {
                        txval = parseRupeesToPaise(inv.opt("txval"))
                        igst = parseRupeesToPaise(inv.opt("igst") ?: inv.opt("iamt"))
                        cgst = parseRupeesToPaise(inv.opt("cgst") ?: inv.opt("camt"))
                        sgst = parseRupeesToPaise(inv.opt("sgst") ?: inv.opt("samt"))
                        cess = parseRupeesToPaise(inv.opt("cess") ?: inv.opt("csamt"))
                    }
                    if (inum.isNotBlank()) {
                        rows += ParsedGstr2bPortalRow(
                            supplierGstin = ctin,
                            supplierName = trdnm,
                            invoiceNumber = inum,
                            invoiceDateMs = idt,
                            invoiceType = "B2B",
                            posStateCode = pos,
                            isReverseCharge = rev,
                            taxablePaise = txval,
                            igstPaise = igst,
                            cgstPaise = cgst,
                            sgstPaise = sgst,
                            cessPaise = cess,
                            itcAvailableFlag = itcAvl
                        )
                    }
                }
            }
        }

        // Also parse CDNR if present
        val cdnr = docData.optJSONArray("cdnr")
        if (cdnr != null) {
            for (i in 0 until cdnr.length()) {
                val sup = cdnr.optJSONObject(i) ?: continue
                val ctin = sup.optString("ctin").trim().uppercase()
                val trdnm = sup.optString("trdnm")
                val nts = sup.optJSONArray("nt") ?: continue
                for (j in 0 until nts.length()) {
                    val nt = nts.optJSONObject(j) ?: continue
                    val ntNum = nt.optString("ntnum")
                    val dt = parseFlexibleDateMs(nt.optString("dt"))
                    val isCredit = nt.optString("typ").equals("C", ignoreCase = true)
                    val sign = if (isCredit) -1L else 1L
                    var txval = 0L
                    var igst = 0L
                    var cgst = 0L
                    var sgst = 0L
                    var cess = 0L
                    val items = nt.optJSONArray("items")
                    if (items != null && items.length() > 0) {
                        for (k in 0 until items.length()) {
                            val det = items.optJSONObject(k) ?: continue
                            txval += parseRupeesToPaise(det.opt("txval"))
                            igst += parseRupeesToPaise(det.opt("igst"))
                            cgst += parseRupeesToPaise(det.opt("cgst"))
                            sgst += parseRupeesToPaise(det.opt("sgst"))
                            cess += parseRupeesToPaise(det.opt("cess"))
                        }
                    } else {
                        txval = parseRupeesToPaise(nt.opt("txval"))
                        igst = parseRupeesToPaise(nt.opt("igst"))
                        cgst = parseRupeesToPaise(nt.opt("cgst"))
                        sgst = parseRupeesToPaise(nt.opt("sgst"))
                        cess = parseRupeesToPaise(nt.opt("cess"))
                    }
                    if (ntNum.isNotBlank()) {
                        rows += ParsedGstr2bPortalRow(
                            supplierGstin = ctin,
                            supplierName = trdnm,
                            invoiceNumber = ntNum,
                            invoiceDateMs = dt,
                            invoiceType = "CDNR",
                            posStateCode = nt.optString("pos"),
                            taxablePaise = sign * txval,
                            igstPaise = sign * igst,
                            cgstPaise = sign * cgst,
                            sgstPaise = sign * sgst,
                            cessPaise = sign * cess,
                            itcAvailableFlag = nt.optString("itcavl", "Y")
                        )
                    }
                }
            }
        }

        // Flat fallback: { "rows": [...] } or { "invoices": [...] }
        val flatArr = root.optJSONArray("rows") ?: root.optJSONArray("invoices")
        if (rows.isEmpty() && flatArr != null) {
            for (i in 0 until flatArr.length()) {
                parseFlatJsonObject(flatArr.optJSONObject(i))?.let { rows += it }
            }
        }

        return rows
    }

    private fun parseFlatJsonObject(o: JSONObject?): ParsedGstr2bPortalRow? {
        if (o == null) return null
        val inum = o.optString("invoice_number").ifBlank { o.optString("inum").ifBlank { o.optString("inv_no") } }
        if (inum.isBlank()) return null
        return ParsedGstr2bPortalRow(
            supplierGstin = o.optString("supplier_gstin").ifBlank { o.optString("gstin").ifBlank { o.optString("ctin") } }.trim().uppercase(),
            supplierName = o.optString("supplier_name").ifBlank { o.optString("trdnm").ifBlank { o.optString("party_name") } },
            invoiceNumber = inum,
            invoiceDateMs = parseFlexibleDateMs(o.optString("invoice_date").ifBlank { o.optString("dt").ifBlank { o.optString("date") } }),
            invoiceType = o.optString("invoice_type", "B2B"),
            posStateCode = o.optString("pos"),
            isReverseCharge = o.optBoolean("is_reverse_charge", o.optString("rev").equals("Y", true)),
            taxablePaise = parseRupeesToPaise(o.opt("taxable") ?: o.opt("txval")),
            igstPaise = parseRupeesToPaise(o.opt("igst") ?: o.opt("iamt")),
            cgstPaise = parseRupeesToPaise(o.opt("cgst") ?: o.opt("camt")),
            sgstPaise = parseRupeesToPaise(o.opt("sgst") ?: o.opt("samt")),
            cessPaise = parseRupeesToPaise(o.opt("cess") ?: o.opt("csamt")),
            itcAvailableFlag = o.optString("itc_available", "Y")
        )
    }

    fun parseCsv(csvText: String): List<ParsedGstr2bPortalRow> {
        val lines = csvText.lines().filter { it.isNotBlank() }
        if (lines.size < 2) return emptyList()
        val table = lines.map { splitCsvLine(it) }
        return parseTabularRows(table)
    }

    /**
     * Pure-Kotlin offline OpenXML (.xlsx) reader using ZipInputStream + XmlPullParser.
     */
    fun parseXlsx(bytes: ByteArray): List<ParsedGstr2bPortalRow> {
        val sharedStrings = mutableListOf<String>()
        var sheetXml: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    name.equals("xl/sharedStrings.xml", ignoreCase = true) -> {
                        parseSharedStringsXml(zis.readBytes(), sharedStrings)
                    }
                    name.startsWith("xl/worksheets/sheet", ignoreCase = true) && name.endsWith(".xml", ignoreCase = true) -> {
                        if (sheetXml == null || name.contains("sheet1", ignoreCase = true)) {
                            sheetXml = zis.readBytes()
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val xmlBytes = sheetXml ?: return emptyList()
        val grid = parseWorksheetXml(xmlBytes, sharedStrings)
        return parseTabularRows(grid)
    }

    private fun parseSharedStringsXml(xmlBytes: ByteArray, out: MutableList<String>) {
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
            var event = parser.eventType
            var insideSi = false
            val buf = StringBuilder()
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "si") {
                            insideSi = true
                            buf.setLength(0)
                        } else if (insideSi && parser.name == "t") {
                            buf.append(parser.nextText())
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "si") {
                            out += buf.toString()
                            insideSi = false
                        }
                    }
                }
                event = parser.next()
            }
        }
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
            var event = parser.eventType
            var currentRow = mutableListOf<String>()
            var cellType = ""
            var cellColIdx = -1
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "row" -> currentRow = mutableListOf()
                            "c" -> {
                                cellType = parser.getAttributeValue(null, "t").orEmpty()
                                val ref = parser.getAttributeValue(null, "r").orEmpty()
                                cellColIdx = excelColRefToIndex(ref)
                            }
                            "v", "t" -> {
                                val raw = parser.nextText()
                                val resolved = if (cellType == "s") {
                                    raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                } else raw
                                if (cellColIdx >= 0) {
                                    while (currentRow.size < cellColIdx) currentRow += ""
                                    if (cellColIdx == currentRow.size) currentRow += resolved else currentRow[cellColIdx] = resolved
                                } else {
                                    currentRow += resolved
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "row" && currentRow.any { it.isNotBlank() }) {
                            rows += currentRow.toList()
                        }
                    }
                }
                event = parser.next()
            }
        }
        return rows
    }

    private fun excelColRefToIndex(ref: String): Int {
        val letters = ref.takeWhile { it.isLetter() }.uppercase(Locale.ENGLISH)
        if (letters.isEmpty()) return -1
        var idx = 0
        letters.forEach { ch -> idx = idx * 26 + (ch - 'A' + 1) }
        return idx - 1
    }

    private fun parseTabularRows(grid: List<List<String>>): List<ParsedGstr2bPortalRow> {
        // Find header row containing GSTIN + Invoice
        val headerIdx = grid.indexOfFirst { row ->
            val joined = row.joinToString(" ").lowercase(Locale.ENGLISH)
            joined.contains("gstin") && (joined.contains("invoice") || joined.contains("inv"))
        }.takeIf { it >= 0 } ?: 0

        val header = grid.getOrNull(headerIdx)?.map { it.trim().lowercase(Locale.ENGLISH) } ?: return emptyList()
        fun colOf(vararg keys: String): Int = header.indexOfFirst { h -> keys.any { h.contains(it) } }

        val cGstin = colOf("gstin", "ctin")
        val cSupplier = colOf("trade", "supplier", "legal name", "party")
        val cInvNo = colOf("invoice no", "invoice number", "inv no", "inum", "bill no")
        val cInvDate = colOf("invoice date", "inv date", "date", "dt")
        val cTaxable = colOf("taxable")
        val cIgst = colOf("igst", "integrated")
        val cCgst = colOf("cgst", "central")
        val cSgst = colOf("sgst", "state", "utgst")
        val cCess = colOf("cess")
        val cRcm = colOf("reverse", "rcm")
        val cItc = colOf("itc avail", "itc")

        val out = mutableListOf<ParsedGstr2bPortalRow>()
        for (r in (headerIdx + 1) until grid.size) {
            val row = grid[r]
            fun cell(idx: Int): String = if (idx in row.indices) row[idx].trim() else ""
            val gstin = cell(cGstin).uppercase(Locale.ENGLISH)
            val invNo = cell(cInvNo)
            if (invNo.isBlank() || invNo.equals("Total", ignoreCase = true)) continue
            out += ParsedGstr2bPortalRow(
                supplierGstin = gstin,
                supplierName = cell(cSupplier),
                invoiceNumber = invNo,
                invoiceDateMs = parseFlexibleDateMs(cell(cInvDate)),
                isReverseCharge = cell(cRcm).startsWith("Y", ignoreCase = true),
                taxablePaise = parseRupeesToPaise(cell(cTaxable)),
                igstPaise = parseRupeesToPaise(cell(cIgst)),
                cgstPaise = parseRupeesToPaise(cell(cCgst)),
                sgstPaise = parseRupeesToPaise(cell(cSgst)),
                cessPaise = parseRupeesToPaise(cell(cCess)),
                itcAvailableFlag = cell(cItc).ifBlank { "Y" }.take(1).uppercase(Locale.ENGLISH)
            )
        }
        return out
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result += cur.toString().trim()
                    cur.setLength(0)
                }
                else -> cur.append(ch)
            }
        }
        result += cur.toString().trim()
        return result
    }

    private fun parseRupeesToPaise(raw: Any?): Long {
        if (raw == null) return 0L
        val str = raw.toString().trim().replace(",", "").replace("₹", "")
        if (str.isEmpty() || str == "-") return 0L
        val negative = str.startsWith("-")
        val clean = str.removePrefix("-").removePrefix("+")
        val parts = clean.split(".")
        val rupees = parts.getOrNull(0)?.filter { it.isDigit() }?.toLongOrNull() ?: 0L
        val fracStr = parts.getOrNull(1)?.filter { it.isDigit() }.orEmpty()
        val paisePart = when {
            fracStr.isEmpty() -> 0L
            fracStr.length == 1 -> (fracStr + "0").toLongOrNull() ?: 0L
            else -> fracStr.take(2).toLongOrNull() ?: 0L
        }
        val total = rupees * 100L + paisePart
        return if (negative) -total else total
    }

    fun parseFlexibleDateMs(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0L
        // Excel serial date number (e.g. 46312)
        clean.toDoubleOrNull()?.let { serial ->
            if (serial > 30_000.0 && serial < 70_000.0) {
                val baseCal = Calendar.getInstance().apply {
                    set(1899, Calendar.DECEMBER, 30, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return baseCal.timeInMillis + serial.toLong() * 24L * 60L * 60L * 1000L
            }
        }
        val patterns = listOf("dd-MM-yyyy", "dd/MM/yyyy", "yyyy-MM-dd", "dd MMM yyyy", "dd-MMM-yyyy", "dd-MMM-yy")
        for (p in patterns) {
            val parsed = runCatching { SimpleDateFormat(p, Locale.ENGLISH).apply { isLenient = false }.parse(clean)?.time }.getOrNull()
            if (parsed != null) return parsed
        }
        return 0L
    }

    /**
     * Reconciles parsed GSTR-2B portal rows against purchase bills in books.
     * Matching criteria: supplier GSTIN, normalized invoice number, editable date window, and editable amount tolerance.
     */
    fun reconcile(
        companyId: String,
        period: GstPeriod,
        fileName: String,
        fileFormat: String,
        portalRows: List<ParsedGstr2bPortalRow>,
        allTransactions: List<TxnEntity>,
        setting: GstSettingEntity,
        nowMs: Long = System.currentTimeMillis()
    ): Gstr2bReconcileResult {
        val importId = "gstr2b_imp_${UUID.randomUUID()}"
        val dateWindowMs = setting.gstr2bDateWindowDays.coerceAtLeast(0).toLong() * 24L * 60L * 60L * 1000L
        val tolerancePaise = setting.gstr2bAmountTolerancePaise.coerceAtLeast(0L)

        // Purchase bills in books (extended window around period start/end to catch timing shifts)
        val periodPurchases = allTransactions.filter { txn ->
            !txn.isDeleted &&
                !txn.status.equals("Cancelled", ignoreCase = true) &&
                txn.docType == SalesDocTypes.PURCHASE_BILL &&
                txn.txnDate in period.startMs..period.endMs
        }
        val allCandidatePurchases = allTransactions.filter { txn ->
            !txn.isDeleted &&
                !txn.status.equals("Cancelled", ignoreCase = true) &&
                txn.docType == SalesDocTypes.PURCHASE_BILL &&
                txn.txnDate in (period.startMs - dateWindowMs)..(period.endMs + dateWindowMs)
        }

        val matchedTxnIds = mutableSetOf<String>()
        val resultRows = mutableListOf<Gstr2bRowEntity>()

        portalRows.forEachIndexed { idx, pRow ->
            val normNo = normalizeInvoiceNumber(pRow.invoiceNumber)
            val pGstin = pRow.supplierGstin.trim().uppercase()

            val candidate = allCandidatePurchases.firstOrNull { txn ->
                if (txn.id in matchedTxnIds) return@firstOrNull false
                val txnGstin = txn.partyGstin.trim().uppercase()
                val gstinMatch = pGstin.isBlank() || txnGstin.isBlank() || pGstin == txnGstin
                if (!gstinMatch) return@firstOrNull false

                val bookNoPrimary = normalizeInvoiceNumber(txn.supplierBillNo)
                val bookNoFallback = normalizeInvoiceNumber(txn.docNumber)
                val invMatch = normNo.isNotBlank() && (normNo == bookNoPrimary || normNo == bookNoFallback)
                if (!invMatch) return@firstOrNull false

                val bookDate = if (txn.supplierBillDate > 0L) txn.supplierBillDate else txn.txnDate
                val dateOk = pRow.invoiceDateMs <= 0L || bookDate <= 0L || abs(pRow.invoiceDateMs - bookDate) <= dateWindowMs
                dateOk
            }

            if (candidate != null) {
                matchedTxnIds += candidate.id
                val portalTax = pRow.igstPaise + pRow.cgstPaise + pRow.sgstPaise + pRow.cessPaise
                val booksTax = candidate.igstTotalPaise + candidate.cgstTotalPaise + candidate.sgstTotalPaise + candidate.cessTotalPaise
                val taxableDiff = pRow.taxablePaise - candidate.taxableSubtotalPaise
                val taxDiff = portalTax - booksTax
                val isExact = abs(taxableDiff) <= tolerancePaise && abs(taxDiff) <= tolerancePaise
                resultRows += Gstr2bRowEntity(
                    id = "g2b_${importId}_$idx",
                    companyId = companyId,
                    importId = importId,
                    periodKey = period.periodKey,
                    supplierGstin = pGstin.ifBlank { candidate.partyGstin.uppercase() },
                    supplierName = pRow.supplierName.ifBlank { candidate.partyName },
                    invoiceNumber = pRow.invoiceNumber,
                    normalizedInvoiceNo = normNo,
                    invoiceDateMs = pRow.invoiceDateMs.takeIf { it > 0L } ?: candidate.txnDate,
                    invoiceType = pRow.invoiceType,
                    posStateCode = pRow.posStateCode.ifBlank { candidate.placeOfSupplyStateCode },
                    isReverseCharge = pRow.isReverseCharge,
                    taxablePaise = pRow.taxablePaise,
                    igstPaise = pRow.igstPaise,
                    cgstPaise = pRow.cgstPaise,
                    sgstPaise = pRow.sgstPaise,
                    cessPaise = pRow.cessPaise,
                    itcAvailableFlag = pRow.itcAvailableFlag,
                    matchStatus = if (isExact) Step7A2Constants.MATCH_MATCHED else Step7A2Constants.MATCH_MISMATCH,
                    matchedTxnId = candidate.id,
                    booksTaxablePaise = candidate.taxableSubtotalPaise,
                    booksIgstPaise = candidate.igstTotalPaise,
                    booksCgstPaise = candidate.cgstTotalPaise,
                    booksSgstPaise = candidate.sgstTotalPaise,
                    booksCessPaise = candidate.cessTotalPaise,
                    taxableDiffPaise = taxableDiff,
                    taxDiffPaise = taxDiff,
                    itcEligible = candidate.itcEligible && pRow.itcAvailableFlag != "N",
                    createdAt = nowMs,
                    updatedAt = nowMs
                )
            } else {
                val portalTax = pRow.igstPaise + pRow.cgstPaise + pRow.sgstPaise + pRow.cessPaise
                resultRows += Gstr2bRowEntity(
                    id = "g2b_${importId}_$idx",
                    companyId = companyId,
                    importId = importId,
                    periodKey = period.periodKey,
                    supplierGstin = pGstin,
                    supplierName = pRow.supplierName.ifBlank { pGstin },
                    invoiceNumber = pRow.invoiceNumber,
                    normalizedInvoiceNo = normNo,
                    invoiceDateMs = pRow.invoiceDateMs,
                    invoiceType = pRow.invoiceType,
                    posStateCode = pRow.posStateCode,
                    isReverseCharge = pRow.isReverseCharge,
                    taxablePaise = pRow.taxablePaise,
                    igstPaise = pRow.igstPaise,
                    cgstPaise = pRow.cgstPaise,
                    sgstPaise = pRow.sgstPaise,
                    cessPaise = pRow.cessPaise,
                    itcAvailableFlag = pRow.itcAvailableFlag,
                    matchStatus = Step7A2Constants.MATCH_PORTAL_ONLY,
                    taxableDiffPaise = pRow.taxablePaise,
                    taxDiffPaise = portalTax,
                    itcEligible = pRow.itcAvailableFlag != "N",
                    createdAt = nowMs,
                    updatedAt = nowMs
                )
            }
        }

        // Remaining purchase bills in books for this period not found in GSTR-2B portal file
        periodPurchases.filter { it.id !in matchedTxnIds }.forEachIndexed { bIdx, txn ->
            val booksTax = txn.igstTotalPaise + txn.cgstTotalPaise + txn.sgstTotalPaise + txn.cessTotalPaise
            val billNo = txn.supplierBillNo.ifBlank { txn.docNumber }
            resultRows += Gstr2bRowEntity(
                id = "g2b_${importId}_b_$bIdx",
                companyId = companyId,
                importId = importId,
                periodKey = period.periodKey,
                supplierGstin = txn.partyGstin.trim().uppercase(),
                supplierName = txn.partyName,
                invoiceNumber = billNo,
                normalizedInvoiceNo = normalizeInvoiceNumber(billNo),
                invoiceDateMs = txn.supplierBillDate.takeIf { it > 0L } ?: txn.txnDate,
                invoiceType = "B2B",
                posStateCode = txn.placeOfSupplyStateCode,
                isReverseCharge = txn.isReverseCharge,
                matchStatus = Step7A2Constants.MATCH_BOOKS_ONLY,
                matchedTxnId = txn.id,
                booksTaxablePaise = txn.taxableSubtotalPaise,
                booksIgstPaise = txn.igstTotalPaise,
                booksCgstPaise = txn.cgstTotalPaise,
                booksSgstPaise = txn.sgstTotalPaise,
                booksCessPaise = txn.cessTotalPaise,
                taxableDiffPaise = -txn.taxableSubtotalPaise,
                taxDiffPaise = -booksTax,
                itcEligible = txn.itcEligible,
                createdAt = nowMs,
                updatedAt = nowMs
            )
        }

        val portalItc = resultRows.filter { it.matchStatus != Step7A2Constants.MATCH_BOOKS_ONLY && it.itcAvailableFlag != "N" }
            .sumOf { it.portalTaxTotalPaise }
        val booksItc = resultRows.filter { it.matchStatus != Step7A2Constants.MATCH_PORTAL_ONLY && it.itcEligible }
            .sumOf { it.booksTaxTotalPaise }

        val importEntity = Gstr2bImportEntity(
            id = importId,
            companyId = companyId,
            periodKey = period.periodKey,
            periodLabel = period.label,
            fileName = fileName,
            fileFormat = fileFormat,
            importedAtMs = nowMs,
            totalRows = resultRows.size,
            matchedCount = resultRows.count { it.matchStatus == Step7A2Constants.MATCH_MATCHED },
            mismatchCount = resultRows.count { it.matchStatus == Step7A2Constants.MATCH_MISMATCH },
            portalOnlyCount = resultRows.count { it.matchStatus == Step7A2Constants.MATCH_PORTAL_ONLY },
            booksOnlyCount = resultRows.count { it.matchStatus == Step7A2Constants.MATCH_BOOKS_ONLY },
            portalItcPaise = portalItc,
            booksItcPaise = booksItc,
            createdAt = nowMs,
            updatedAt = nowMs
        )

        return Gstr2bReconcileResult(importEntity = importEntity, rows = resultRows)
    }
}

// ============================================================================
// 4. GSTR-9 ANNUAL DATA HELPER ENGINE (CA HELPER — NOT A FILING)
// ============================================================================

data class Gstr9TableRow(
    val tableNo: String, // e.g., "4A", "4B", "5D", "6B", "7E", "9"
    val description: String,
    val taxablePaise: Long,
    val igstPaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val cessPaise: Long
) {
    val totalTaxPaise: Long get() = igstPaise + cgstPaise + sgstPaise + cessPaise
}

data class Gstr9HsnRow(
    val hsnCode: String,
    val uqc: String,
    val totalQty: Long,
    val rateBps: Int,
    val taxablePaise: Long,
    val igstPaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val cessPaise: Long
) {
    val totalTaxPaise: Long get() = igstPaise + cgstPaise + sgstPaise + cessPaise
}

data class Gstr9SnapshotDiffRow(
    val metricLabel: String,
    val booksAnnualPaise: Long,
    val snapshotsSumPaise: Long
) {
    val diffPaise: Long get() = booksAnnualPaise - snapshotsSumPaise
    val isMatched: Boolean get() = diffPaise == 0L
}

data class Gstr9HelperReport(
    val fyStartYear: Int,
    val fyLabel: String,
    val fyStartMs: Long,
    val fyEndMs: Long,
    val table4OutwardTaxable: List<Gstr9TableRow>,
    val table5OutwardExempt: List<Gstr9TableRow>,
    val table6ItcAvailed: List<Gstr9TableRow>,
    val table7ItcReversed: List<Gstr9TableRow>,
    val table9TaxPaid: List<Gstr9TableRow>,
    val table17HsnOutward: List<Gstr9HsnRow>,
    val table18HsnInward: List<Gstr9HsnRow>,
    val snapshotComparisonRows: List<Gstr9SnapshotDiffRow>,
    val gstr1SnapshotsCount: Int,
    val gstr3bSnapshotsCount: Int,
    val totalOutwardTaxablePaise: Long,
    val totalOutputTaxPaise: Long,
    val totalItcAvailedPaise: Long,
    val totalItcReversedPaise: Long,
    val netTaxPaidCashPaise: Long
) {
    val isReconciledWithSnapshots: Boolean get() = snapshotComparisonRows.all { it.isMatched }
}

object Gstr9HelperEngine {

    fun computeGstr9Helper(
        fyStartYear: Int,
        setting: GstSettingEntity,
        allTransactions: List<TxnEntity>,
        allTxnLines: List<TxnLineEntity>,
        allTxnTaxLines: List<TxnTaxLineEntity>,
        allTxnLinks: List<TxnLinkEntity>,
        allPayments: List<com.example.core.database.PaymentEntity>,
        allExpenses: List<ExpenseEntity>,
        allSnapshots: List<GstReturnSnapshotEntity>
    ): Gstr9HelperReport {
        val monthlyPeriods = GstPeriodHelper.periodsForFy(fyStartYear, GstConstants.FREQ_MONTHLY, setting.fyStartMonth)
        val lastMonth = monthlyPeriods.last()
        val fyPeriod = GstPeriod(
            periodKey = "FY_${fyStartYear}_${(fyStartYear + 1) % 100}",
            label = GstPeriodHelper.fyLabelFor(fyStartYear),
            fyLabel = GstPeriodHelper.fyLabelFor(fyStartYear),
            fpCode = lastMonth.fpCode,
            startMs = monthlyPeriods.first().startMs,
            endMs = lastMonth.endMs,
            isQuarterly = false,
            endYear = lastMonth.endYear,
            endMonth1Based = lastMonth.endMonth1Based
        )

        val g1 = Step7A1GstEngine.computeGstr1(fyPeriod, setting, allTransactions, allTxnLines, allTxnTaxLines, allTxnLinks, allPayments)
        val g3b = Step7A1GstEngine.computeGstr3b(fyPeriod, setting, allTransactions, allTxnLines, allTxnTaxLines, allTxnLinks, allExpenses)

        // Table 4: Outward Taxable Supplies by Type
        val b2cTaxable = g1.table5B2clRows.sumOf { it.taxablePaise } + g1.table7B2csRows.sumOf { it.taxablePaise }
        val b2cIgst = g1.table5B2clRows.sumOf { it.igstPaise } + g1.table7B2csRows.sumOf { it.igstPaise }
        val b2cCgst = g1.table7B2csRows.sumOf { it.cgstPaise }
        val b2cSgst = g1.table7B2csRows.sumOf { it.sgstPaise }
        val b2cCess = g1.table5B2clRows.sumOf { it.cessPaise } + g1.table7B2csRows.sumOf { it.cessPaise }

        val b2bTaxable = g1.table4B2bRows.sumOf { it.taxablePaise }
        val b2bIgst = g1.table4B2bRows.sumOf { it.igstPaise }
        val b2bCgst = g1.table4B2bRows.sumOf { it.cgstPaise }
        val b2bSgst = g1.table4B2bRows.sumOf { it.sgstPaise }
        val b2bCess = g1.table4B2bRows.sumOf { it.cessPaise }

        val expTaxable = g1.table6ExportRows.sumOf { it.taxablePaise }
        val expIgst = g1.table6ExportRows.sumOf { it.igstPaise }
        val expCess = g1.table6ExportRows.sumOf { it.cessPaise }

        val cdnAll = g1.table9bCdnrRows + g1.table9bCdnurRows
        val cnRows = cdnAll.filter { it.noteType == "C" }
        val dnRows = cdnAll.filter { it.noteType == "D" }

        val rcmRow = g3b.table31Rows.firstOrNull { it.code == "3.1(d)" }

        val table4 = listOf(
            Gstr9TableRow("4A", "Supplies made to un-registered persons (B2C)", b2cTaxable, b2cIgst, b2cCgst, b2cSgst, b2cCess),
            Gstr9TableRow("4B", "Supplies made to registered persons (B2B)", b2bTaxable, b2bIgst, b2bCgst, b2bSgst, b2bCess),
            Gstr9TableRow("4C/4D", "Zero rated exports & SEZ supplies", expTaxable, expIgst, 0L, 0L, expCess),
            Gstr9TableRow("4G", "Inward supplies liable to Reverse Charge (RCM)", rcmRow?.taxablePaise ?: 0L, rcmRow?.igstPaise ?: 0L, rcmRow?.cgstPaise ?: 0L, rcmRow?.sgstPaise ?: 0L, rcmRow?.cessPaise ?: 0L),
            Gstr9TableRow("4I", "Credit Notes issued in respect of 4B–4E (-)", -cnRows.sumOf { it.taxablePaise }, -cnRows.sumOf { it.igstPaise }, -cnRows.sumOf { it.cgstPaise }, -cnRows.sumOf { it.sgstPaise }, -cnRows.sumOf { it.cessPaise }),
            Gstr9TableRow("4J", "Debit Notes issued in respect of 4B–4E (+)", dnRows.sumOf { it.taxablePaise }, dnRows.sumOf { it.igstPaise }, dnRows.sumOf { it.cgstPaise }, dnRows.sumOf { it.sgstPaise }, dnRows.sumOf { it.cessPaise })
        )

        // Table 5: Exempt / Nil / Non-GST Outward
        val table5 = listOf(
            Gstr9TableRow("5D", "Exempted outward supplies", g1.table8NilExemptRows.sumOf { it.exemptPaise }, 0L, 0L, 0L, 0L),
            Gstr9TableRow("5E", "Nil rated outward supplies", g1.table8NilExemptRows.sumOf { it.nilRatedPaise }, 0L, 0L, 0L, 0L),
            Gstr9TableRow("5F", "Non-GST outward supplies", g1.table8NilExemptRows.sumOf { it.nonGstPaise }, 0L, 0L, 0L, 0L)
        )

        // Table 6: ITC Availed & Table 7: ITC Reversed / Ineligible
        val itcOther = g3b.table4ItcRows.firstOrNull { it.code == "4(A)(5)" }
        val itcRcm = g3b.table4ItcRows.firstOrNull { it.code == "4(A)(3)" }
        val itcIneligible = g3b.table4ItcRows.firstOrNull { it.code == "4(D)" }
        val itcReversed = g3b.table4ItcRows.firstOrNull { it.code == "4(B)" }

        val table6 = listOf(
            Gstr9TableRow("6B", "Inward supplies (other than imports & RCM)", 0L, itcOther?.igstPaise ?: 0L, itcOther?.cgstPaise ?: 0L, itcOther?.sgstPaise ?: 0L, itcOther?.cessPaise ?: 0L),
            Gstr9TableRow("6C/6D", "Inward supplies liable to Reverse Charge (RCM)", 0L, itcRcm?.igstPaise ?: 0L, itcRcm?.cgstPaise ?: 0L, itcRcm?.sgstPaise ?: 0L, itcRcm?.cessPaise ?: 0L)
        )
        val table7 = listOf(
            Gstr9TableRow("7E", "ITC reversed / Sec 17(5) blocked credits", 0L, (itcIneligible?.igstPaise ?: 0L) + (itcReversed?.igstPaise ?: 0L), (itcIneligible?.cgstPaise ?: 0L) + (itcReversed?.cgstPaise ?: 0L), (itcIneligible?.sgstPaise ?: 0L) + (itcReversed?.sgstPaise ?: 0L), (itcIneligible?.cessPaise ?: 0L) + (itcReversed?.cessPaise ?: 0L))
        )

        // Table 9: Tax Payable & Paid (Cash + ITC)
        val payable = g3b.taxPayable
        val table9 = listOf(
            Gstr9TableRow("9-Payable", "Total Tax Payable (Output + RCM)", g1.netOutwardTaxablePaise, g3b.outputTax.igstPaise + g3b.rcmLiability.igstPaise, g3b.outputTax.cgstPaise + g3b.rcmLiability.cgstPaise, g3b.outputTax.sgstPaise + g3b.rcmLiability.sgstPaise, g3b.outputTax.cessPaise + g3b.rcmLiability.cessPaise),
            Gstr9TableRow("9-ITC", "Paid through Input Tax Credit (ITC)", 0L, payable.rows.firstOrNull { it.head == "IGST" }?.let { it.itcUsedOwnHeadPaise + it.itcUsedCrossHeadPaise } ?: 0L, payable.rows.firstOrNull { it.head == "CGST" }?.let { it.itcUsedOwnHeadPaise + it.itcUsedCrossHeadPaise } ?: 0L, payable.rows.firstOrNull { it.head == "SGST" }?.let { it.itcUsedOwnHeadPaise + it.itcUsedCrossHeadPaise } ?: 0L, payable.rows.firstOrNull { it.head == "CESS" }?.let { it.itcUsedOwnHeadPaise + it.itcUsedCrossHeadPaise } ?: 0L),
            Gstr9TableRow("9-Cash", "Paid through Cash Ledger", 0L, payable.rows.firstOrNull { it.head == "IGST" }?.netCashPayablePaise ?: 0L, payable.rows.firstOrNull { it.head == "CGST" }?.netCashPayablePaise ?: 0L, payable.rows.firstOrNull { it.head == "SGST" }?.netCashPayablePaise ?: 0L, payable.rows.firstOrNull { it.head == "CESS" }?.netCashPayablePaise ?: 0L)
        )

        // Table 17: HSN-wise Outward Summary (combined B2B + B2C)
        val hsnOutMap = linkedMapOf<Triple<String, String, Int>, MutableList<Gstr1HsnRow>>()
        (g1.table12HsnB2bRows + g1.table12HsnB2cRows).forEach { r ->
            hsnOutMap.getOrPut(Triple(r.hsnCode, r.uqc, r.taxRateBps)) { mutableListOf() }.add(r)
        }
        val table17 = hsnOutMap.map { (k, list) ->
            Gstr9HsnRow(
                hsnCode = k.first,
                uqc = k.second,
                totalQty = list.sumOf { it.totalQty },
                rateBps = k.third,
                taxablePaise = list.sumOf { it.taxablePaise },
                igstPaise = list.sumOf { it.igstPaise },
                cgstPaise = list.sumOf { it.cgstPaise },
                sgstPaise = list.sumOf { it.sgstPaise },
                cessPaise = list.sumOf { it.cessPaise }
            )
        }.sortedBy { it.hsnCode }

        // Table 18: HSN-wise Inward Summary (from Purchase Bills in FY)
        val purchaseTxns = allTransactions.filter {
            !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) &&
                it.docType == SalesDocTypes.PURCHASE_BILL && it.txnDate in fyPeriod.startMs..fyPeriod.endMs
        }
        val purchaseIds = purchaseTxns.map { it.id }.toSet()
        val inwardLines = allTxnLines.filter { !it.isDeleted && it.txnId in purchaseIds }
        val table18 = inwardLines
            .groupBy { Triple(it.hsnSacCode.ifBlank { "UNSPEC" }, it.unit.ifBlank { "NOS" }.uppercase(), it.taxRateBps) }
            .map { (k, list) ->
                Gstr9HsnRow(
                    hsnCode = k.first,
                    uqc = k.second,
                    totalQty = list.sumOf { it.qty },
                    rateBps = k.third,
                    taxablePaise = list.sumOf { it.taxablePaise },
                    igstPaise = list.sumOf { it.igstPaise },
                    cgstPaise = list.sumOf { it.cgstPaise },
                    sgstPaise = list.sumOf { it.sgstPaise },
                    cessPaise = list.sumOf { it.cessPaise }
                )
            }.sortedBy { it.hsnCode }

        // Difference check vs monthly/quarterly snapshots belonging to this FY
        val validPeriodKeys = (
            GstPeriodHelper.periodsForFy(fyStartYear, GstConstants.FREQ_MONTHLY, setting.fyStartMonth).map { it.periodKey } +
                GstPeriodHelper.periodsForFy(fyStartYear, GstConstants.FREQ_QUARTERLY_QRMP, setting.fyStartMonth).map { it.periodKey }
            ).toSet()

        val fySnapshots = allSnapshots.filter { !it.isDeleted && it.periodKey in validPeriodKeys }
        val g1Snaps = fySnapshots.filter { it.returnType == GstConstants.RETURN_GSTR1 }
        val g3bSnaps = fySnapshots.filter { it.returnType == GstConstants.RETURN_GSTR3B }

        val snapG1Taxable = g1Snaps.sumOf { it.taxableTotalPaise }
        val snapG1Tax = g1Snaps.sumOf { it.igstTotalPaise + it.cgstTotalPaise + it.sgstTotalPaise + it.cessTotalPaise }
        val snap3bTax = g3bSnaps.sumOf { it.igstTotalPaise + it.cgstTotalPaise + it.sgstTotalPaise + it.cessTotalPaise }
        val snap3bItc = g3bSnaps.sumOf { it.itcTotalPaise }
        val snap3bCash = g3bSnaps.sumOf { it.netCashPayablePaise }

        val diffRows = listOf(
            Gstr9SnapshotDiffRow("Outward Taxable (Books vs GSTR-1 Snapshots)", g1.netOutwardTaxablePaise, snapG1Taxable),
            Gstr9SnapshotDiffRow("Outward Tax (Books vs GSTR-1 Snapshots)", g1.netOutwardTax.totalPaise, snapG1Tax),
            Gstr9SnapshotDiffRow("Output Tax (Books vs GSTR-3B Snapshots)", g3b.outputTax.totalPaise, snap3bTax),
            Gstr9SnapshotDiffRow("Net ITC Availed (Books vs GSTR-3B Snapshots)", g3b.netItcAvailable.totalPaise, snap3bItc),
            Gstr9SnapshotDiffRow("Net Cash Tax Paid (Books vs GSTR-3B Snapshots)", payable.totalNetCashPayablePaise, snap3bCash)
        )

        return Gstr9HelperReport(
            fyStartYear = fyStartYear,
            fyLabel = fyPeriod.fyLabel,
            fyStartMs = fyPeriod.startMs,
            fyEndMs = fyPeriod.endMs,
            table4OutwardTaxable = table4,
            table5OutwardExempt = table5,
            table6ItcAvailed = table6,
            table7ItcReversed = table7,
            table9TaxPaid = table9,
            table17HsnOutward = table17,
            table18HsnInward = table18,
            snapshotComparisonRows = diffRows,
            gstr1SnapshotsCount = g1Snaps.size,
            gstr3bSnapshotsCount = g3bSnaps.size,
            totalOutwardTaxablePaise = g1.netOutwardTaxablePaise,
            totalOutputTaxPaise = g3b.outputTax.totalPaise,
            totalItcAvailedPaise = g3b.netItcAvailable.totalPaise,
            totalItcReversedPaise = table7.sumOf { it.totalTaxPaise },
            netTaxPaidCashPaise = payable.totalNetCashPayablePaise
        )
    }
}
