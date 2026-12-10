package com.example.core.model

import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ============================================================================
// STEP 7A-1: PURE-KOTLIN GST RETURN, VALIDATION, SET-OFF & REGISTER ENGINE
// - Zero floating-point currency math: strictly integer paise (Long) and bps.
// - Zero UI or Android Context dependencies.
// - All tax thresholds, HSN rules, due dates, set-off order & schema versions
//   are driven from editable GstSettingEntity / GstExportSchemaConfig.
// ============================================================================

object GstConstants {
    const val DISCLAIMER_VERIFY_RULES = "Verify with current GST rules or your CA"

    const val REG_REGULAR = "REGULAR"
    const val REG_COMPOSITION = "COMPOSITION"
    const val REG_UNREGISTERED = "UNREGISTERED"

    const val FREQ_MONTHLY = "MONTHLY"
    const val FREQ_QUARTERLY_QRMP = "QUARTERLY_QRMP"

    const val TURNOVER_UP_TO_5CR = "UP_TO_5CR"
    const val TURNOVER_ABOVE_5CR = "ABOVE_5CR"

    const val SETOFF_IGST_CGST_SGST = "IGST_CGST_SGST"
    const val SETOFF_IGST_SGST_CGST = "IGST_SGST_CGST"

    const val RETURN_GSTR1 = "GSTR1"
    const val RETURN_GSTR3B = "GSTR3B"
    const val RETURN_CMP08 = "CMP08"

    const val STATUS_DRAFT = "DRAFT"
    const val STATUS_FILED = "FILED"

    fun defaultSetting(companyId: String, company: CompanyEntity?, now: Long = System.currentTimeMillis()): GstSettingEntity {
        val rawMode = company?.gstMode ?: "REGULAR_GST"
        val regType = when {
            rawMode.equals("COMPOSITION", ignoreCase = true) -> REG_COMPOSITION
            rawMode.equals("NON_GST", ignoreCase = true) || rawMode.equals("UNREGISTERED", ignoreCase = true) -> REG_UNREGISTERED
            else -> REG_REGULAR
        }
        val gstin = company?.gstin?.trim()?.uppercase().orEmpty()
        val detectedState = Validators.extractStateFromGstin(gstin)
        val detectedPan = Validators.extractPanFromGstin(gstin).orEmpty().ifBlank { company?.pan.orEmpty() }
        return GstSettingEntity(
            id = "gst_setting_default_$companyId",
            companyId = companyId,
            effectiveFromMs = fyStartMsForTimestamp(now, company?.fyStartMonth ?: 4),
            registrationType = regType,
            gstin = gstin,
            stateCode = detectedState?.code ?: company?.stateCode?.ifBlank { "27" } ?: "27",
            stateName = detectedState?.name ?: company?.stateName?.ifBlank { "Maharashtra" } ?: "Maharashtra",
            pan = detectedPan,
            filingFrequency = FREQ_MONTHLY,
            turnoverBracket = TURNOVER_UP_TO_5CR,
            hsnDigitsUpTo5Cr = 4,
            hsnDigitsAbove5Cr = 6,
            hsnMandatoryB2c = false,
            compositionRateBps = 100,
            b2clThresholdPaise = 2_50_000_00L,
            eInvoiceApplicable = false,
            reverseChargeDefault = false,
            fyStartMonth = company?.fyStartMonth ?: 4,
            gstr1MonthlyDueDay = 11,
            gstr1QuarterlyDueDay = 13,
            gstr3bMonthlyDueDay = 20,
            gstr3bQuarterlyDueDay = 22,
            cmp08DueDay = 18,
            setOffOrder = SETOFF_IGST_CGST_SGST,
            gstr1SchemaVersion = "GSTR1-v3.2",
            gstr3bSchemaVersion = "GSTR3B-v1.1",
            notes = DISCLAIMER_VERIFY_RULES,
            isActive = true,
            createdAt = now,
            updatedAt = now
        )
    }

    fun effectiveSetting(
        settings: List<GstSettingEntity>,
        asOfMs: Long,
        companyId: String,
        company: CompanyEntity?
    ): GstSettingEntity {
        val active = settings.filter { !it.isDeleted }
        if (active.isEmpty()) return defaultSetting(companyId, company, asOfMs)
        val applicable = active
            .filter { it.effectiveFromMs <= asOfMs }
            .sortedWith(compareByDescending<GstSettingEntity> { it.effectiveFromMs }.thenByDescending { it.updatedAt })
        return applicable.firstOrNull()
            ?: active.firstOrNull { it.isActive }
            ?: active.maxByOrNull { it.updatedAt }
            ?: defaultSetting(companyId, company, asOfMs)
    }

    fun requiredHsnDigits(setting: GstSettingEntity): Int =
        if (setting.turnoverBracket == TURNOVER_ABOVE_5CR) {
            setting.hsnDigitsAbove5Cr.coerceIn(4, 8)
        } else {
            setting.hsnDigitsUpTo5Cr.coerceIn(4, 8)
        }

    fun registrationLabel(type: String): String = when (type) {
        REG_COMPOSITION -> "Composition"
        REG_UNREGISTERED -> "Unregistered"
        else -> "Regular"
    }

    fun frequencyLabel(freq: String): String = when (freq) {
        FREQ_QUARTERLY_QRMP -> "Quarterly (QRMP)"
        else -> "Monthly"
    }

    fun settingsSummaryLine(setting: GstSettingEntity?): String {
        if (setting == null) return "GST: Regular, Monthly"
        val reg = registrationLabel(setting.registrationType)
        val freq = if (setting.registrationType == REG_COMPOSITION) "Quarterly"
        else if (setting.filingFrequency == FREQ_QUARTERLY_QRMP) "Quarterly" else "Monthly"
        val tail = setting.gstin.trim().uppercase().takeIf { it.length >= 3 }?.takeLast(3)
        return if (tail != null) {
            "GST: $reg, $freq, GSTIN ending $tail"
        } else {
            "GST: $reg, $freq"
        }
    }

    fun fyStartMsForTimestamp(timestampMs: Long, fyStartMonth1Based: Int = 4): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val currentMonth = cal.get(Calendar.MONTH) + 1
        val fyYear = if (currentMonth >= fyStartMonth1Based) cal.get(Calendar.YEAR) else cal.get(Calendar.YEAR) - 1
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, fyYear)
            set(Calendar.MONTH, (fyStartMonth1Based - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

/**
 * Editable export field mapping and schema version configuration (used by JSON, Excel & CSV exporters).
 */
data class GstExportSchemaConfig(
    val gstr1SchemaVersion: String = "GSTR1-v3.2",
    val gstr3bSchemaVersion: String = "GSTR3B-v1.1",
    val gstinKey: String = "gstin",
    val fpKey: String = "fp",
    val versionKey: String = "version",
    val b2bKey: String = "b2b",
    val b2clKey: String = "b2cl",
    val expKey: String = "exp",
    val b2csKey: String = "b2cs",
    val nilKey: String = "nil",
    val cdnrKey: String = "cdnr",
    val cdnurKey: String = "cdnur",
    val atKey: String = "at",
    val txpdKey: String = "txpd",
    val hsnKey: String = "hsn",
    val hsnB2bKey: String = "hsn_b2b",
    val hsnB2cKey: String = "hsn_b2c",
    val docIssueKey: String = "doc_issue",
    val disclaimerNote: String = GstConstants.DISCLAIMER_VERIFY_RULES
) {
    companion object {
        fun fromSetting(setting: GstSettingEntity): GstExportSchemaConfig = GstExportSchemaConfig(
            gstr1SchemaVersion = setting.gstr1SchemaVersion.ifBlank { "GSTR1-v3.2" },
            gstr3bSchemaVersion = setting.gstr3bSchemaVersion.ifBlank { "GSTR3B-v1.1" },
            disclaimerNote = setting.notes.ifBlank { GstConstants.DISCLAIMER_VERIFY_RULES }
        )
    }
}

// ============================================================================
// FILING PERIODS & CALENDAR
// ============================================================================

data class GstPeriod(
    val periodKey: String,     // "2026-11" (monthly) or "2026-27-Q3" (quarterly)
    val label: String,         // "Nov 2026" or "Q3 (Oct–Dec 2026)"
    val fyLabel: String,       // "FY 2026-27"
    val fpCode: String,        // "112026" (MMYYYY of end month for GST portal)
    val startMs: Long,
    val endMs: Long,
    val isQuarterly: Boolean,
    val endYear: Int,
    val endMonth1Based: Int
)

object GstPeriodHelper {
    private val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    fun fyStartYearFor(year: Int, month1Based: Int, fyStartMonth: Int = 4): Int =
        if (month1Based >= fyStartMonth) year else year - 1

    fun fyLabelFor(fyStartYear: Int): String =
        "FY $fyStartYear-${((fyStartYear + 1) % 100).toString().padStart(2, '0')}"

    fun currentPeriod(
        frequency: String,
        fyStartMonth: Int = 4,
        nowMs: Long = System.currentTimeMillis()
    ): GstPeriod {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val yr = cal.get(Calendar.YEAR)
        val mo = cal.get(Calendar.MONTH) + 1
        return if (frequency == GstConstants.FREQ_QUARTERLY_QRMP) {
            val fyYr = fyStartYearFor(yr, mo, fyStartMonth)
            val offset = (mo - fyStartMonth + 12) % 12
            val q = (offset / 3) + 1
            quarterlyPeriod(fyYr, q, fyStartMonth)
        } else {
            monthlyPeriod(yr, mo, fyStartMonth)
        }
    }

    fun monthlyPeriod(year: Int, month1Based: Int, fyStartMonth: Int = 4): GstPeriod {
        val safeMonth = month1Based.coerceIn(1, 12)
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, safeMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val fyYr = fyStartYearFor(year, safeMonth, fyStartMonth)
        val mStr = safeMonth.toString().padStart(2, '0')
        return GstPeriod(
            periodKey = "$year-$mStr",
            label = "${monthNames[safeMonth - 1]} $year",
            fyLabel = fyLabelFor(fyYr),
            fpCode = "$mStr$year",
            startMs = startCal.timeInMillis,
            endMs = endCal.timeInMillis,
            isQuarterly = false,
            endYear = year,
            endMonth1Based = safeMonth
        )
    }

    fun quarterlyPeriod(fyStartYear: Int, quarter1To4: Int, fyStartMonth: Int = 4): GstPeriod {
        val q = quarter1To4.coerceIn(1, 4)
        val startMonthOffset = (q - 1) * 3
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, fyStartYear)
            set(Calendar.MONTH, (fyStartMonth - 1) + startMonthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 2)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val sMo = startCal.get(Calendar.MONTH)
        val eMo = endCal.get(Calendar.MONTH)
        val eYr = endCal.get(Calendar.YEAR)
        val eMo1 = eMo + 1
        val fyShort = "$fyStartYear-${((fyStartYear + 1) % 100).toString().padStart(2, '0')}"
        return GstPeriod(
            periodKey = "$fyShort-Q$q",
            label = "Q$q (${monthNames[sMo]}–${monthNames[eMo]} $eYr)",
            fyLabel = fyLabelFor(fyStartYear),
            fpCode = "${eMo1.toString().padStart(2, '0')}$eYr",
            startMs = startCal.timeInMillis,
            endMs = endCal.timeInMillis,
            isQuarterly = true,
            endYear = eYr,
            endMonth1Based = eMo1
        )
    }

    fun periodsForFy(fyStartYear: Int, frequency: String, fyStartMonth: Int = 4): List<GstPeriod> {
        return if (frequency == GstConstants.FREQ_QUARTERLY_QRMP) {
            (1..4).map { q -> quarterlyPeriod(fyStartYear, q, fyStartMonth) }
        } else {
            (0 until 12).map { offset ->
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, fyStartYear)
                    set(Calendar.MONTH, (fyStartMonth - 1) + offset)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                monthlyPeriod(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, fyStartMonth)
            }
        }
    }

    fun dueDateForReturnMs(period: GstPeriod, returnType: String, setting: GstSettingEntity): Long {
        val dueDay = when (returnType) {
            GstConstants.RETURN_GSTR1 ->
                if (period.isQuarterly) setting.gstr1QuarterlyDueDay else setting.gstr1MonthlyDueDay
            GstConstants.RETURN_GSTR3B ->
                if (period.isQuarterly) setting.gstr3bQuarterlyDueDay else setting.gstr3bMonthlyDueDay
            GstConstants.RETURN_CMP08 -> setting.cmp08DueDay
            else -> setting.gstr3bMonthlyDueDay
        }.coerceIn(1, 28)

        return Calendar.getInstance().apply {
            set(Calendar.YEAR, period.endYear)
            set(Calendar.MONTH, period.endMonth1Based - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, dueDay)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

data class GstFilingDueItem(
    val periodKey: String,
    val periodLabel: String,
    val returnType: String,
    val dueDateMs: Long,
    val status: String, // FILED, OVERDUE, DUE_SOON, UPCOMING, DRAFT
    val arn: String = "",
    val filedDateMs: Long = 0L
)

// ============================================================================
// TAX HEAD AMOUNTS & TAX PAYABLE SET-OFF CALCULATOR
// ============================================================================

data class GstHeadAmounts(
    val igstPaise: Long = 0L,
    val cgstPaise: Long = 0L,
    val sgstPaise: Long = 0L,
    val cessPaise: Long = 0L
) {
    val totalPaise: Long get() = igstPaise + cgstPaise + sgstPaise + cessPaise

    operator fun plus(other: GstHeadAmounts): GstHeadAmounts = GstHeadAmounts(
        igstPaise = igstPaise + other.igstPaise,
        cgstPaise = cgstPaise + other.cgstPaise,
        sgstPaise = sgstPaise + other.sgstPaise,
        cessPaise = cessPaise + other.cessPaise
    )
}

data class GstHeadPayableRow(
    val head: String, // IGST, CGST, SGST, CESS
    val outputTaxPaise: Long,
    val itcAvailablePaise: Long,
    val itcUsedOwnHeadPaise: Long,
    val itcUsedCrossHeadPaise: Long,
    val rcmCashTaxPaise: Long,
    val netCashPayablePaise: Long,
    val carryForwardItcPaise: Long
) {
    val totalItcUtilizedPaise: Long get() = itcUsedOwnHeadPaise + itcUsedCrossHeadPaise
}

data class GstTaxPayableResult(
    val setOffOrderUsed: String,
    val rows: List<GstHeadPayableRow>,
    val totalOutputTaxPaise: Long,
    val totalItcAvailablePaise: Long,
    val totalItcUtilizedPaise: Long,
    val totalRcmCashPaise: Long,
    val totalNetCashPayablePaise: Long,
    val totalCarryForwardItcPaise: Long,
    val explanationSteps: List<String>
)

object GstTaxPayableCalculator {
    /**
     * Computes GST output liability vs Input Tax Credit set-off strictly in integer paise.
     * Legal set-off rules (editable order between IGST->CGST vs IGST->SGST):
     * 1. IGST ITC must first exhaust IGST liability. Remaining IGST ITC adjusts CGST then SGST (or SGST then CGST).
     * 2. CGST ITC adjusts remaining CGST liability, then remaining IGST liability (never SGST).
     * 3. SGST ITC adjusts remaining SGST liability, then remaining IGST liability (never CGST).
     * 4. Cess ITC adjusts only Cess liability.
     * 5. Reverse-charge (RCM) tax is payable strictly in cash (no ITC set-off).
     */
    fun compute(
        outputTax: GstHeadAmounts,
        itcAvailable: GstHeadAmounts,
        rcmLiability: GstHeadAmounts = GstHeadAmounts(),
        setOffOrder: String = GstConstants.SETOFF_IGST_CGST_SGST
    ): GstTaxPayableResult {
        val steps = mutableListOf<String>()

        var remOutIgst = outputTax.igstPaise.coerceAtLeast(0L)
        var remOutCgst = outputTax.cgstPaise.coerceAtLeast(0L)
        var remOutSgst = outputTax.sgstPaise.coerceAtLeast(0L)
        var remOutCess = outputTax.cessPaise.coerceAtLeast(0L)

        var remItcIgst = itcAvailable.igstPaise.coerceAtLeast(0L)
        var remItcCgst = itcAvailable.cgstPaise.coerceAtLeast(0L)
        var remItcSgst = itcAvailable.sgstPaise.coerceAtLeast(0L)
        var remItcCess = itcAvailable.cessPaise.coerceAtLeast(0L)

        // Track how each liability head was settled
        var igstOwnUsed = 0L
        var igstCrossUsed = 0L
        var cgstOwnUsed = 0L
        var cgstCrossUsed = 0L
        var sgstOwnUsed = 0L
        var sgstCrossUsed = 0L
        var cessOwnUsed = 0L

        // Step 1: Exhaust IGST ITC against IGST liability first
        val igstToIgst = minOf(remOutIgst, remItcIgst)
        remOutIgst -= igstToIgst
        remItcIgst -= igstToIgst
        igstOwnUsed += igstToIgst
        if (igstToIgst > 0L) {
            steps += "1. IGST ITC ${Money(igstToIgst).formatIndian()} adjusted against IGST output liability."
        }

        // Step 2: Remaining IGST ITC against CGST / SGST in configured order
        if (setOffOrder == GstConstants.SETOFF_IGST_SGST_CGST) {
            val igstToSgst = minOf(remOutSgst, remItcIgst)
            remOutSgst -= igstToSgst
            remItcIgst -= igstToSgst
            sgstCrossUsed += igstToSgst
            if (igstToSgst > 0L) {
                steps += "2a. Remaining IGST ITC ${Money(igstToSgst).formatIndian()} adjusted against SGST liability."
            }

            val igstToCgst = minOf(remOutCgst, remItcIgst)
            remOutCgst -= igstToCgst
            remItcIgst -= igstToCgst
            cgstCrossUsed += igstToCgst
            if (igstToCgst > 0L) {
                steps += "2b. Remaining IGST ITC ${Money(igstToCgst).formatIndian()} adjusted against CGST liability."
            }
        } else {
            val igstToCgst = minOf(remOutCgst, remItcIgst)
            remOutCgst -= igstToCgst
            remItcIgst -= igstToCgst
            cgstCrossUsed += igstToCgst
            if (igstToCgst > 0L) {
                steps += "2a. Remaining IGST ITC ${Money(igstToCgst).formatIndian()} adjusted against CGST liability."
            }

            val igstToSgst = minOf(remOutSgst, remItcIgst)
            remOutSgst -= igstToSgst
            remItcIgst -= igstToSgst
            sgstCrossUsed += igstToSgst
            if (igstToSgst > 0L) {
                steps += "2b. Remaining IGST ITC ${Money(igstToSgst).formatIndian()} adjusted against SGST liability."
            }
        }

        // Step 3: CGST ITC against CGST, then remaining IGST (never SGST)
        val cgstToCgst = minOf(remOutCgst, remItcCgst)
        remOutCgst -= cgstToCgst
        remItcCgst -= cgstToCgst
        cgstOwnUsed += cgstToCgst
        if (cgstToCgst > 0L) {
            steps += "3a. CGST ITC ${Money(cgstToCgst).formatIndian()} adjusted against CGST liability."
        }

        val cgstToIgst = minOf(remOutIgst, remItcCgst)
        remOutIgst -= cgstToIgst
        remItcCgst -= cgstToIgst
        igstCrossUsed += cgstToIgst
        if (cgstToIgst > 0L) {
            steps += "3b. Excess CGST ITC ${Money(cgstToIgst).formatIndian()} cross-adjusted against IGST liability."
        }

        // Step 4: SGST ITC against SGST, then remaining IGST (never CGST)
        val sgstToSgst = minOf(remOutSgst, remItcSgst)
        remOutSgst -= sgstToSgst
        remItcSgst -= sgstToSgst
        sgstOwnUsed += sgstToSgst
        if (sgstToSgst > 0L) {
            steps += "4a. SGST ITC ${Money(sgstToSgst).formatIndian()} adjusted against SGST liability."
        }

        val sgstToIgst = minOf(remOutIgst, remItcSgst)
        remOutIgst -= sgstToIgst
        remItcSgst -= sgstToIgst
        igstCrossUsed += sgstToIgst
        if (sgstToIgst > 0L) {
            steps += "4b. Excess SGST ITC ${Money(sgstToIgst).formatIndian()} cross-adjusted against IGST liability."
        }

        // Step 5: Cess ITC against Cess only
        val cessToCess = minOf(remOutCess, remItcCess)
        remOutCess -= cessToCess
        remItcCess -= cessToCess
        cessOwnUsed += cessToCess
        if (cessToCess > 0L) {
            steps += "5. Cess ITC ${Money(cessToCess).formatIndian()} adjusted against Cess liability."
        }

        val rcmIgst = rcmLiability.igstPaise.coerceAtLeast(0L)
        val rcmCgst = rcmLiability.cgstPaise.coerceAtLeast(0L)
        val rcmSgst = rcmLiability.sgstPaise.coerceAtLeast(0L)
        val rcmCess = rcmLiability.cessPaise.coerceAtLeast(0L)
        if (rcmLiability.totalPaise > 0L) {
            steps += "6. Reverse-charge (RCM) tax of ${Money(rcmLiability.totalPaise).formatIndian()} is payable strictly in cash."
        }

        if (steps.isEmpty()) {
            steps += "No GST output liability or Input Tax Credit recorded for this period."
        }

        val rows = listOf(
            GstHeadPayableRow(
                head = "IGST",
                outputTaxPaise = outputTax.igstPaise.coerceAtLeast(0L),
                itcAvailablePaise = itcAvailable.igstPaise.coerceAtLeast(0L),
                itcUsedOwnHeadPaise = igstOwnUsed,
                itcUsedCrossHeadPaise = igstCrossUsed,
                rcmCashTaxPaise = rcmIgst,
                netCashPayablePaise = remOutIgst + rcmIgst,
                carryForwardItcPaise = remItcIgst
            ),
            GstHeadPayableRow(
                head = "CGST",
                outputTaxPaise = outputTax.cgstPaise.coerceAtLeast(0L),
                itcAvailablePaise = itcAvailable.cgstPaise.coerceAtLeast(0L),
                itcUsedOwnHeadPaise = cgstOwnUsed,
                itcUsedCrossHeadPaise = cgstCrossUsed,
                rcmCashTaxPaise = rcmCgst,
                netCashPayablePaise = remOutCgst + rcmCgst,
                carryForwardItcPaise = remItcCgst
            ),
            GstHeadPayableRow(
                head = "SGST",
                outputTaxPaise = outputTax.sgstPaise.coerceAtLeast(0L),
                itcAvailablePaise = itcAvailable.sgstPaise.coerceAtLeast(0L),
                itcUsedOwnHeadPaise = sgstOwnUsed,
                itcUsedCrossHeadPaise = sgstCrossUsed,
                rcmCashTaxPaise = rcmSgst,
                netCashPayablePaise = remOutSgst + rcmSgst,
                carryForwardItcPaise = remItcSgst
            ),
            GstHeadPayableRow(
                head = "Cess",
                outputTaxPaise = outputTax.cessPaise.coerceAtLeast(0L),
                itcAvailablePaise = itcAvailable.cessPaise.coerceAtLeast(0L),
                itcUsedOwnHeadPaise = cessOwnUsed,
                itcUsedCrossHeadPaise = 0L,
                rcmCashTaxPaise = rcmCess,
                netCashPayablePaise = remOutCess + rcmCess,
                carryForwardItcPaise = remItcCess
            )
        )

        return GstTaxPayableResult(
            setOffOrderUsed = setOffOrder,
            rows = rows,
            totalOutputTaxPaise = rows.sumOf { it.outputTaxPaise },
            totalItcAvailablePaise = rows.sumOf { it.itcAvailablePaise },
            totalItcUtilizedPaise = rows.sumOf { it.totalItcUtilizedPaise },
            totalRcmCashPaise = rows.sumOf { it.rcmCashTaxPaise },
            totalNetCashPayablePaise = rows.sumOf { it.netCashPayablePaise },
            totalCarryForwardItcPaise = rows.sumOf { it.carryForwardItcPaise },
            explanationSteps = steps
        )
    }
}

// ============================================================================
// GSTR-1 DATA MODELS (TABLES 4, 5, 6, 7, 8, 9, 9B, 11, 12-B2B, 12-B2C, 13)
// ============================================================================

enum class Gstr1TableId(val code: String, val shortTitle: String, val fullTitle: String) {
    TABLE_4_B2B("4", "Table 4 (B2B)", "Table 4 – B2B Supplies"),
    TABLE_5_B2CL("5", "Table 5 (B2CL)", "Table 5 – B2C Large (> Threshold)"),
    TABLE_6_EXPORTS("6", "Table 6 (Exports)", "Table 6 – Exports & SEZ"),
    TABLE_7_B2CS("7", "Table 7 (B2CS)", "Table 7 – B2C Small Summary"),
    TABLE_8_NIL("8", "Table 8 (Nil/Ex)", "Table 8 – Nil, Exempt & Non-GST"),
    TABLE_9_AMEND("9", "Table 9 (Amend)", "Table 9 – Amendments"),
    TABLE_9B_CDN("9B", "Table 9B (CDNR/UR)", "Table 9B – Credit / Debit Notes"),
    TABLE_11_ADVANCES("11", "Table 11 (Adv)", "Table 11 – Advances Received / Adjusted"),
    TABLE_12_HSN_B2B("12-B2B", "Table 12 (HSN B2B)", "Table 12 – HSN Summary (B2B)"),
    TABLE_12_HSN_B2C("12-B2C", "Table 12 (HSN B2C)", "Table 12 – HSN Summary (B2C)"),
    TABLE_13_DOCS("13", "Table 13 (Docs)", "Table 13 – Documents Issued")
}

data class Gstr1B2bInvoiceRow(
    val txnId: String,
    val customerGstin: String,
    val customerName: String,
    val invoiceNo: String,
    val invoiceDateMs: Long,
    val invoiceValuePaise: Long,
    val posStateCode: String,
    val posStateName: String,
    val isReverseCharge: Boolean,
    val taxRateBps: Int,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val cessPaise: Long
)

data class Gstr1B2bPartyGroup(
    val customerGstin: String,
    val customerName: String,
    val invoices: List<Gstr1B2bInvoiceRow>,
    val totalInvoiceValuePaise: Long,
    val totalTaxablePaise: Long,
    val totalCgstPaise: Long,
    val totalSgstPaise: Long,
    val totalIgstPaise: Long,
    val totalCessPaise: Long
)

data class Gstr1B2clRow(
    val txnId: String,
    val invoiceNo: String,
    val invoiceDateMs: Long,
    val invoiceValuePaise: Long,
    val posStateCode: String,
    val posStateName: String,
    val taxRateBps: Int,
    val taxablePaise: Long,
    val igstPaise: Long,
    val cessPaise: Long
)

data class Gstr1ExportRow(
    val txnId: String,
    val exportType: String, // WPAY, WOPAY, SEWP, SEWOP
    val invoiceNo: String,
    val invoiceDateMs: Long,
    val invoiceValuePaise: Long,
    val shippingBillNo: String,
    val shippingBillDateMs: Long,
    val taxRateBps: Int,
    val taxablePaise: Long,
    val igstPaise: Long,
    val cessPaise: Long
)

data class Gstr1B2csSummaryRow(
    val supplyType: String, // INTRA, INTER
    val posStateCode: String,
    val posStateName: String,
    val taxRateBps: Int,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val cessPaise: Long,
    val sourceTxnIds: List<String>
)

data class Gstr1NilExemptRow(
    val bucketCode: String, // INTER_REG, INTRA_REG, INTER_UNREG, INTRA_UNREG
    val description: String,
    val nilRatedPaise: Long,
    val exemptPaise: Long,
    val nonGstPaise: Long,
    val sourceTxnIds: List<String>
) {
    val totalPaise: Long get() = nilRatedPaise + exemptPaise + nonGstPaise
}

data class Gstr1AmendmentRow(
    val txnId: String,
    val originalDocNo: String,
    val revisedDocNo: String,
    val revisedDateMs: Long,
    val partyGstin: String,
    val partyName: String,
    val taxablePaise: Long,
    val totalTaxPaise: Long
)

data class Gstr1CdnRow(
    val txnId: String,
    val isRegistered: Boolean, // true = CDNR, false = CDNUR
    val partyGstin: String,
    val partyName: String,
    val noteNumber: String,
    val noteDateMs: Long,
    val noteType: String, // "C" (Credit Note) or "D" (Debit Note)
    val originalInvoiceNo: String,
    val originalInvoiceDateMs: Long,
    val posStateCode: String,
    val posStateName: String,
    val isReverseCharge: Boolean,
    val taxRateBps: Int,
    val noteValuePaise: Long,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val cessPaise: Long
)

data class Gstr1AdvanceRow(
    val paymentId: String,
    val kind: String, // RECEIVED (11A), ADJUSTED (11B)
    val posStateCode: String,
    val posStateName: String,
    val taxRateBps: Int,
    val grossAdvancePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val cessPaise: Long
)

data class Gstr1HsnRow(
    val segment: String, // "B2B" or "B2C"
    val hsnCode: String,
    val rawHsnCode: String,
    val description: String,
    val uqc: String,
    val totalQty: Long,
    val totalValuePaise: Long,
    val taxRateBps: Int,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val cessPaise: Long,
    val sourceTxnIds: List<String>
)

data class Gstr1HsnReconciliation(
    val hsnB2bTaxablePaise: Long,
    val hsnB2cTaxablePaise: Long,
    val hsnTotalTaxablePaise: Long,
    val tablesNetTaxablePaise: Long,
    val taxableDiffPaise: Long,
    val hsnTotalTaxPaise: Long,
    val tablesNetTaxPaise: Long,
    val taxDiffPaise: Long,
    val isReconciled: Boolean
)

data class Gstr1DocumentSeriesRow(
    val natureOfDocument: String,
    val docTypeKey: String,
    val seriesPrefix: String,
    val firstDocNo: String,
    val lastDocNo: String,
    val totalIssued: Int,
    val cancelledCount: Int,
    val netIssued: Int,
    val sourceTxnIds: List<String>
)

data class Gstr1Report(
    val period: GstPeriod,
    val setting: GstSettingEntity,
    val table4B2bGroups: List<Gstr1B2bPartyGroup>,
    val table4B2bRows: List<Gstr1B2bInvoiceRow>,
    val table5B2clRows: List<Gstr1B2clRow>,
    val table6ExportRows: List<Gstr1ExportRow>,
    val table7B2csRows: List<Gstr1B2csSummaryRow>,
    val table8NilExemptRows: List<Gstr1NilExemptRow>,
    val table9AmendmentRows: List<Gstr1AmendmentRow>,
    val table9bCdnrRows: List<Gstr1CdnRow>,
    val table9bCdnurRows: List<Gstr1CdnRow>,
    val table11AdvanceRows: List<Gstr1AdvanceRow>,
    val table12HsnB2bRows: List<Gstr1HsnRow>,
    val table12HsnB2cRows: List<Gstr1HsnRow>,
    val table12Reconciliation: Gstr1HsnReconciliation,
    val table13DocSeriesRows: List<Gstr1DocumentSeriesRow>,
    val netOutwardTaxablePaise: Long,
    val netOutwardTax: GstHeadAmounts
)

// ============================================================================
// GSTR-3B & CMP-08 DATA MODELS
// ============================================================================

data class Gstr3bSection31Row(
    val code: String, // 3.1(a), 3.1(b), 3.1(c), 3.1(d), 3.1(e)
    val label: String,
    val taxablePaise: Long,
    val igstPaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val cessPaise: Long,
    val sourceTxnIds: List<String>
) {
    val totalTaxPaise: Long get() = igstPaise + cgstPaise + sgstPaise + cessPaise
}

data class Gstr3bSection32Row(
    val recipientCategory: String, // Unregistered, Composition, UIN
    val posStateCode: String,
    val posStateName: String,
    val taxablePaise: Long,
    val igstPaise: Long,
    val sourceTxnIds: List<String>
)

data class Gstr3bItcRow(
    val code: String, // 4(A)(3), 4(A)(5), 4(B), 4(C), 4(D)
    val label: String,
    val igstPaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val cessPaise: Long,
    val sourceTxnIds: List<String> = emptyList(),
    val sourceExpenseIds: List<String> = emptyList()
) {
    val totalPaise: Long get() = igstPaise + cgstPaise + sgstPaise + cessPaise
}

data class Gstr3bSection5Row(
    val label: String,
    val interStatePaise: Long,
    val intraStatePaise: Long,
    val sourceTxnIds: List<String>
)

data class Gstr3bReport(
    val period: GstPeriod,
    val setting: GstSettingEntity,
    val table31Rows: List<Gstr3bSection31Row>,
    val table32Rows: List<Gstr3bSection32Row>,
    val table4ItcRows: List<Gstr3bItcRow>,
    val table5ExemptInwardRows: List<Gstr3bSection5Row>,
    val outputTax: GstHeadAmounts,
    val netItcAvailable: GstHeadAmounts,
    val rcmLiability: GstHeadAmounts,
    val taxPayable: GstTaxPayableResult
)

data class Cmp08Report(
    val period: GstPeriod,
    val setting: GstSettingEntity,
    val outwardTaxableTurnoverPaise: Long,
    val inwardRcmSuppliesPaise: Long,
    val compositionRateBps: Int,
    val cgstPayablePaise: Long,
    val sgstPayablePaise: Long,
    val igstRcmPayablePaise: Long,
    val totalTaxPayablePaise: Long,
    val sourceTxnIds: List<String>
)

// ============================================================================
// PRE-EXPORT VALIDATION MODELS
// ============================================================================

enum class GstValidationSeverity(val label: String) {
    ERROR("Error"),
    WARNING("Warning"),
    INFO("Info")
}

enum class GstValidationTargetType {
    TXN,
    EXPENSE,
    PARTY,
    GST_SETTING
}

data class GstValidationIssue(
    val id: String,
    val code: String,
    val severity: GstValidationSeverity,
    val tableTag: String,
    val title: String,
    val detail: String,
    val docNumber: String = "",
    val targetType: GstValidationTargetType = GstValidationTargetType.TXN,
    val targetId: String = ""
)

data class GstValidationSummary(
    val issues: List<GstValidationIssue>,
    val errorCount: Int,
    val warningCount: Int,
    val infoCount: Int
) {
    val isCleanForExport: Boolean get() = errorCount == 0
    fun summaryBadgeText(): String = when {
        errorCount == 0 && warningCount == 0 -> "All checks passed"
        errorCount == 0 -> "$warningCount warning${if (warningCount == 1) "" else "s"}"
        warningCount == 0 -> "$errorCount error${if (errorCount == 1) "" else "s"}"
        else -> "$errorCount error${if (errorCount == 1) "" else "s"}, $warningCount warning${if (warningCount == 1) "" else "s"}"
    }

    fun hasIssuesForTable(tableCode: String): Boolean =
        issues.any { it.tableTag == tableCode && it.severity != GstValidationSeverity.INFO }
}

// ============================================================================
// PURE-KOTLIN COMPUTATION ENGINE
// ============================================================================

object Step7A1GstEngine {

    private val outwardSaleDocTypes = setOf(
        SalesDocTypes.TAX_INVOICE,
        SalesDocTypes.BILL_OF_SUPPLY,
        SalesDocTypes.CASH_SALE
    )

    private fun isOutwardSale(t: TxnEntity): Boolean = t.docType in outwardSaleDocTypes
    private fun isPurchaseBill(t: TxnEntity): Boolean = t.docType == SalesDocTypes.PURCHASE_BILL
    private fun isCancelled(t: TxnEntity): Boolean = t.status.equals("Cancelled", ignoreCase = true)

    private fun isOutwardCreditOrDebitNote(t: TxnEntity, txnById: Map<String, TxnEntity>, linksBySource: Map<String, List<TxnLinkEntity>>): Boolean {
        if (t.docType == SalesDocTypes.CREDIT_NOTE) return true
        if (t.docType == SalesDocTypes.DEBIT_NOTE) {
            // Purchase returns are Debit Notes linked to PURCHASE_BILL; outward sales Debit Notes link to Sales or carry customer type
            val linkedTarget = linksBySource[t.id].orEmpty().firstOrNull()?.let { txnById[it.targetTxnId] }
            return linkedTarget != null && isOutwardSale(linkedTarget)
        }
        return false
    }

    private fun isPurchaseDebitNote(t: TxnEntity, txnById: Map<String, TxnEntity>, linksBySource: Map<String, List<TxnLinkEntity>>): Boolean {
        if (t.docType != SalesDocTypes.DEBIT_NOTE) return false
        return !isOutwardCreditOrDebitNote(t, txnById, linksBySource)
    }

    private fun normalizeHsn(raw: String, requiredDigits: Int): String {
        val digits = raw.trim().filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return if (digits.length > requiredDigits) digits.substring(0, requiredDigits) else digits
    }

    private fun normalizeUqc(rawUnit: String): String {
        val u = rawUnit.trim().uppercase()
        return when (u) {
            "PCS", "PC", "PIECE", "PIECES" -> "PCS"
            "NOS", "NO", "NUMBERS" -> "NOS"
            "KG", "KGS", "KILOGRAM" -> "KGS"
            "GM", "GMS", "GRAM", "GRAMS" -> "GMS"
            "LTR", "LTRS", "LITRE", "LITRES" -> "LTR"
            "MTR", "MTRS", "METRE" -> "MTR"
            "BOX", "BOXES" -> "BOX"
            "BAG", "BAGS" -> "BAG"
            "DOZ", "DOZEN" -> "DOZ"
            "SET", "SETS" -> "SET"
            "PAC", "PACK", "PACKS" -> "PAC"
            "QTL", "QUINTAL" -> "QTL"
            "TON", "TONS", "MT" -> "TON"
            "" -> ""
            else -> u.take(6)
        }
    }

    private fun isExportSupply(supplyType: String): Boolean =
        supplyType.equals(GstSupplyType.EXPORT_WITH_TAX.name, ignoreCase = true) ||
            supplyType.equals(GstSupplyType.EXPORT_WITHOUT_TAX.name, ignoreCase = true) ||
            supplyType.equals("EXPORT", ignoreCase = true)

    private fun isSezSupply(supplyType: String): Boolean =
        supplyType.equals(GstSupplyType.SEZ_WITH_TAX.name, ignoreCase = true) ||
            supplyType.equals(GstSupplyType.SEZ_WITHOUT_TAX.name, ignoreCase = true) ||
            supplyType.equals("SEZ", ignoreCase = true)

    private fun isInterStateTxn(t: TxnEntity, supplierStateCode: String): Boolean {
        if (t.supplyType.equals(GstSupplyType.INTER_STATE.name, ignoreCase = true)) return true
        if (t.supplyType.equals(GstSupplyType.INTRA_STATE.name, ignoreCase = true)) return false
        val pos = t.placeOfSupplyStateCode.trim().padStart(2, '0')
        val sup = supplierStateCode.trim().padStart(2, '0')
        return pos.isNotBlank() && sup.isNotBlank() && pos != sup
    }

    private fun linesForTxn(
        txn: TxnEntity,
        linesByTxnId: Map<String, List<TxnLineEntity>>,
        taxLinesByTxnId: Map<String, List<TxnTaxLineEntity>>
    ): List<TxnLineEntity> {
        val explicit = linesByTxnId[txn.id].orEmpty().filter { !it.isDeleted }
        if (explicit.isNotEmpty()) return explicit
        val taxFallbacks = taxLinesByTxnId[txn.id].orEmpty().filter { !it.isDeleted }
        if (taxFallbacks.isNotEmpty()) {
            return taxFallbacks.mapIndexed { idx, tl ->
                val qtySafe = tl.totalQty.coerceAtLeast(1L)
                TxnLineEntity(
                    id = tl.id,
                    companyId = tl.companyId,
                    txnId = tl.txnId,
                    lineIndex = idx,
                    itemName = tl.description.ifBlank { "Goods / Services" },
                    hsnSacCode = tl.hsnSacCode,
                    unit = tl.uqc,
                    qty = qtySafe,
                    unitPricePaise = tl.taxablePaise / qtySafe,
                    taxCategory = if (tl.taxRateBps == 0 && tl.totalTaxPaise == 0L) GstTaxCategory.NIL_RATED.name else GstTaxCategory.TAXABLE.name,
                    taxRateBps = tl.taxRateBps,
                    taxablePaise = tl.taxablePaise,
                    cgstPaise = tl.cgstPaise,
                    sgstPaise = tl.sgstPaise,
                    igstPaise = tl.igstPaise,
                    cessPaise = tl.cessPaise,
                    lineTotalPaise = tl.taxablePaise + tl.totalTaxPaise
                )
            }
        }
        // Fallback single synthetic line from TxnEntity totals when invoice has no line rows
        val inferredRateBps = if (txn.taxableSubtotalPaise > 0L && txn.totalTaxPaise > 0L) {
            (((txn.cgstTotalPaise + txn.sgstTotalPaise + txn.igstTotalPaise) * 10_000L) / txn.taxableSubtotalPaise).toInt()
        } else 0
        val inferredCat = if (txn.docType == SalesDocTypes.BILL_OF_SUPPLY || (txn.totalTaxPaise == 0L && txn.classification.equals("NIL_EXEMPT", ignoreCase = true))) {
            GstTaxCategory.EXEMPT.name
        } else if (txn.totalTaxPaise == 0L) {
            GstTaxCategory.NIL_RATED.name
        } else GstTaxCategory.TAXABLE.name
        return listOf(
            TxnLineEntity(
                id = "synth_${txn.id}",
                companyId = txn.companyId,
                txnId = txn.id,
                itemName = txn.docNumber,
                hsnSacCode = "",
                unit = "PCS",
                qty = 1L,
                unitPricePaise = txn.taxableSubtotalPaise,
                taxCategory = inferredCat,
                taxRateBps = inferredRateBps,
                taxablePaise = txn.taxableSubtotalPaise,
                cgstPaise = txn.cgstTotalPaise,
                sgstPaise = txn.sgstTotalPaise,
                igstPaise = txn.igstTotalPaise,
                cessPaise = txn.cessTotalPaise,
                lineTotalPaise = txn.grandTotalPaise
            )
        )
    }

    private fun isNilExemptLine(line: TxnLineEntity): Boolean =
        line.taxCategory.equals(GstTaxCategory.NIL_RATED.name, ignoreCase = true) ||
            line.taxCategory.equals(GstTaxCategory.EXEMPT.name, ignoreCase = true) ||
            line.taxCategory.equals(GstTaxCategory.NON_GST.name, ignoreCase = true)

    private fun stateNameFor(code: String, fallback: String): String =
        Validators.indianStateMap[code.trim().padStart(2, '0')] ?: fallback.ifBlank { "State $code" }

    // ------------------------------------------------------------------------
    // 1. GSTR-1 ENGINE
    // ------------------------------------------------------------------------

    fun computeGstr1(
        period: GstPeriod,
        setting: GstSettingEntity,
        allTransactions: List<TxnEntity>,
        allTxnLines: List<TxnLineEntity>,
        allTxnTaxLines: List<TxnTaxLineEntity>,
        allTxnLinks: List<TxnLinkEntity>,
        allPayments: List<PaymentEntity>
    ): Gstr1Report {
        val activeTxns = allTransactions.filter { !it.isDeleted }
        val txnById = activeTxns.associateBy { it.id }
        val periodTxns = activeTxns.filter { it.txnDate in period.startMs..period.endMs }
        val nonCancelledPeriodTxns = periodTxns.filter { !isCancelled(it) }

        val linesByTxn = allTxnLines.filter { !it.isDeleted }.groupBy { it.txnId }
        val taxLinesByTxn = allTxnTaxLines.filter { !it.isDeleted }.groupBy { it.txnId }
        val linksBySource = allTxnLinks.filter { !it.isDeleted }.groupBy { it.sourceTxnId }

        val supplierState = setting.stateCode.ifBlank { "27" }
        val requiredHsnDigits = GstConstants.requiredHsnDigits(setting)

        val b2bRows = mutableListOf<Gstr1B2bInvoiceRow>()
        val b2clRows = mutableListOf<Gstr1B2clRow>()
        val exportRows = mutableListOf<Gstr1ExportRow>()
        val amendRows = mutableListOf<Gstr1AmendmentRow>()
        val cdnrRows = mutableListOf<Gstr1CdnRow>()
        val cdnurRows = mutableListOf<Gstr1CdnRow>()

        // Accumulator for Table 7 B2CS: key = (supplyType, posCode, rateBps)
        data class B2csAcc(
            var taxable: Long = 0L,
            var cgst: Long = 0L,
            var sgst: Long = 0L,
            var igst: Long = 0L,
            var cess: Long = 0L,
            val txnIds: MutableSet<String> = linkedSetOf()
        )
        val b2csMap = linkedMapOf<Triple<String, String, Int>, B2csAcc>()

        // Accumulator for Table 8 Nil/Exempt/Non-GST: 4 standard buckets
        data class NilAcc(
            var nilPaise: Long = 0L,
            var exemptPaise: Long = 0L,
            var nonGstPaise: Long = 0L,
            val txnIds: MutableSet<String> = linkedSetOf()
        )
        val nilBuckets = linkedMapOf(
            "INTER_REG" to NilAcc(),
            "INTRA_REG" to NilAcc(),
            "INTER_UNREG" to NilAcc(),
            "INTRA_UNREG" to NilAcc()
        )

        // Accumulators for Table 12 HSN split strictly by B2B vs B2C
        data class HsnAcc(
            val rawHsn: String,
            var description: String,
            val uqc: String,
            var qty: Long = 0L,
            var totalValue: Long = 0L,
            var taxable: Long = 0L,
            var cgst: Long = 0L,
            var sgst: Long = 0L,
            var igst: Long = 0L,
            var cess: Long = 0L,
            val txnIds: MutableSet<String> = linkedSetOf()
        )
        // Key = (normalizedHsn, uqc, taxRateBps)
        val hsnB2bMap = linkedMapOf<Triple<String, String, Int>, HsnAcc>()
        val hsnB2cMap = linkedMapOf<Triple<String, String, Int>, HsnAcc>()

        fun addToHsn(isB2b: Boolean, txnId: String, line: TxnLineEntity, sign: Long) {
            val map = if (isB2b) hsnB2bMap else hsnB2cMap
            val normHsn = normalizeHsn(line.hsnSacCode, requiredHsnDigits).ifBlank { "MISSING" }
            val uqc = normalizeUqc(line.unit).ifBlank { "OTH" }
            val rateBps = if (isNilExemptLine(line)) 0 else line.taxRateBps
            val key = Triple(normHsn, uqc, rateBps)
            val acc = map.getOrPut(key) {
                HsnAcc(
                    rawHsn = line.hsnSacCode.trim(),
                    description = line.itemName.ifBlank { "Goods / Services" },
                    uqc = uqc
                )
            }
            val lineTax = line.cgstPaise + line.sgstPaise + line.igstPaise + line.cessPaise
            acc.qty += sign * line.qty
            acc.taxable += sign * line.taxablePaise
            acc.cgst += sign * line.cgstPaise
            acc.sgst += sign * line.sgstPaise
            acc.igst += sign * line.igstPaise
            acc.cess += sign * line.cessPaise
            acc.totalValue += sign * (line.taxablePaise + lineTax)
            acc.txnIds.add(txnId)
        }

        // Process outward sales invoices & credit/debit notes
        nonCancelledPeriodTxns.sortedBy { it.txnDate }.forEach { txn ->
            val lines = linesForTxn(txn, linesByTxn, taxLinesByTxn)
            val posCode = txn.placeOfSupplyStateCode.trim().ifBlank { supplierState }.padStart(2, '0')
            val posName = stateNameFor(posCode, txn.placeOfSupplyStateName)
            val partyGstin = txn.partyGstin.trim().uppercase()
            val hasGstin = partyGstin.isNotBlank()
            val interState = isInterStateTxn(txn, supplierState)

            // Check Table 9 amendments
            val amendLink = linksBySource[txn.id].orEmpty().firstOrNull {
                it.relationship.equals("AMENDMENT", ignoreCase = true)
            }
            if (amendLink != null) {
                val orig = txnById[amendLink.targetTxnId]
                amendRows += Gstr1AmendmentRow(
                    txnId = txn.id,
                    originalDocNo = orig?.docNumber ?: amendLink.targetTxnId,
                    revisedDocNo = txn.docNumber,
                    revisedDateMs = txn.txnDate,
                    partyGstin = partyGstin,
                    partyName = txn.partyName,
                    taxablePaise = txn.taxableSubtotalPaise,
                    totalTaxPaise = txn.totalTaxPaise
                )
            }

            when {
                isOutwardSale(txn) -> {
                    val isExport = isExportSupply(txn.supplyType) || txn.classification.equals("EXPORT", ignoreCase = true)
                    val isSez = isSezSupply(txn.supplyType) || txn.classification.equals("SEZ", ignoreCase = true)
                    val isB2b = hasGstin || isSez || txn.classification.equals("B2B", ignoreCase = true)

                    // Split lines into taxable vs nil/exempt/non-GST
                    val taxableLines = lines.filter { !isNilExemptLine(it) }
                    val nilLines = lines.filter { isNilExemptLine(it) }

                    // Nil/Exempt lines always go into Table 8
                    if (nilLines.isNotEmpty()) {
                        val bucketKey = when {
                            interState && hasGstin -> "INTER_REG"
                            !interState && hasGstin -> "INTRA_REG"
                            interState && !hasGstin -> "INTER_UNREG"
                            else -> "INTRA_UNREG"
                        }
                        val acc = nilBuckets.getValue(bucketKey)
                        nilLines.forEach { l ->
                            when {
                                l.taxCategory.equals(GstTaxCategory.EXEMPT.name, ignoreCase = true) -> acc.exemptPaise += l.taxablePaise
                                l.taxCategory.equals(GstTaxCategory.NON_GST.name, ignoreCase = true) -> acc.nonGstPaise += l.taxablePaise
                                else -> acc.nilPaise += l.taxablePaise
                            }
                            acc.txnIds.add(txn.id)
                            addToHsn(isB2b = isB2b || isExport, txnId = txn.id, line = l, sign = 1L)
                        }
                    }

                    // Taxable lines grouped by taxRateBps for GSTR-1 portal structure
                    if (taxableLines.isNotEmpty()) {
                        taxableLines.forEach { l ->
                            addToHsn(isB2b = isB2b || isExport, txnId = txn.id, line = l, sign = 1L)
                        }
                        val byRate = taxableLines.groupBy { it.taxRateBps }
                        when {
                            isExport || isSez -> {
                                val expType = when {
                                    txn.supplyType.equals(GstSupplyType.EXPORT_WITH_TAX.name, ignoreCase = true) -> "WPAY"
                                    txn.supplyType.equals(GstSupplyType.EXPORT_WITHOUT_TAX.name, ignoreCase = true) -> "WOPAY"
                                    txn.supplyType.equals(GstSupplyType.SEZ_WITH_TAX.name, ignoreCase = true) -> "SEWP"
                                    txn.supplyType.equals(GstSupplyType.SEZ_WITHOUT_TAX.name, ignoreCase = true) -> "SEWOP"
                                    isSez && txn.totalTaxPaise > 0L -> "SEWP"
                                    isSez -> "SEWOP"
                                    txn.totalTaxPaise > 0L -> "WPAY"
                                    else -> "WOPAY"
                                }
                                byRate.forEach { (rateBps, rLines) ->
                                    exportRows += Gstr1ExportRow(
                                        txnId = txn.id,
                                        exportType = expType,
                                        invoiceNo = txn.docNumber,
                                        invoiceDateMs = txn.txnDate,
                                        invoiceValuePaise = txn.grandTotalPaise,
                                        shippingBillNo = txn.supplierBillNo,
                                        shippingBillDateMs = txn.supplierBillDate,
                                        taxRateBps = rateBps,
                                        taxablePaise = rLines.sumOf { it.taxablePaise },
                                        igstPaise = rLines.sumOf { it.igstPaise },
                                        cessPaise = rLines.sumOf { it.cessPaise }
                                    )
                                }
                            }
                            isB2b -> {
                                byRate.forEach { (rateBps, rLines) ->
                                    b2bRows += Gstr1B2bInvoiceRow(
                                        txnId = txn.id,
                                        customerGstin = partyGstin.ifBlank { "MISSING" },
                                        customerName = txn.partyName.ifBlank { "B2B Customer" },
                                        invoiceNo = txn.docNumber,
                                        invoiceDateMs = txn.txnDate,
                                        invoiceValuePaise = txn.grandTotalPaise,
                                        posStateCode = posCode,
                                        posStateName = posName,
                                        isReverseCharge = txn.isReverseCharge,
                                        taxRateBps = rateBps,
                                        taxablePaise = rLines.sumOf { it.taxablePaise },
                                        cgstPaise = rLines.sumOf { it.cgstPaise },
                                        sgstPaise = rLines.sumOf { it.sgstPaise },
                                        igstPaise = rLines.sumOf { it.igstPaise },
                                        cessPaise = rLines.sumOf { it.cessPaise }
                                    )
                                }
                            }
                            interState && txn.grandTotalPaise > setting.b2clThresholdPaise -> {
                                byRate.forEach { (rateBps, rLines) ->
                                    b2clRows += Gstr1B2clRow(
                                        txnId = txn.id,
                                        invoiceNo = txn.docNumber,
                                        invoiceDateMs = txn.txnDate,
                                        invoiceValuePaise = txn.grandTotalPaise,
                                        posStateCode = posCode,
                                        posStateName = posName,
                                        taxRateBps = rateBps,
                                        taxablePaise = rLines.sumOf { it.taxablePaise },
                                        igstPaise = rLines.sumOf { it.igstPaise },
                                        cessPaise = rLines.sumOf { it.cessPaise }
                                    )
                                }
                            }
                            else -> {
                                val stType = if (interState) "INTER" else "INTRA"
                                byRate.forEach { (rateBps, rLines) ->
                                    val acc = b2csMap.getOrPut(Triple(stType, posCode, rateBps)) { B2csAcc() }
                                    acc.taxable += rLines.sumOf { it.taxablePaise }
                                    acc.cgst += rLines.sumOf { it.cgstPaise }
                                    acc.sgst += rLines.sumOf { it.sgstPaise }
                                    acc.igst += rLines.sumOf { it.igstPaise }
                                    acc.cess += rLines.sumOf { it.cessPaise }
                                    acc.txnIds.add(txn.id)
                                }
                            }
                        }
                    }
                }

                isOutwardCreditOrDebitNote(txn, txnById, linksBySource) -> {
                    val isCredit = txn.docType == SalesDocTypes.CREDIT_NOTE
                    val noteSign = if (isCredit) -1L else 1L
                    val noteType = if (isCredit) "C" else "D"
                    val origTxn = linksBySource[txn.id].orEmpty().firstOrNull()?.let { txnById[it.targetTxnId] }
                    val isReg = hasGstin || txn.classification.equals("B2B", ignoreCase = true)

                    lines.forEach { l ->
                        addToHsn(isB2b = isReg, txnId = txn.id, line = l, sign = noteSign)
                    }

                    val byRate = lines.groupBy { if (isNilExemptLine(it)) 0 else it.taxRateBps }
                    byRate.forEach { (rateBps, rLines) ->
                        val row = Gstr1CdnRow(
                            txnId = txn.id,
                            isRegistered = isReg,
                            partyGstin = partyGstin,
                            partyName = txn.partyName.ifBlank { "Customer" },
                            noteNumber = txn.docNumber,
                            noteDateMs = txn.txnDate,
                            noteType = noteType,
                            originalInvoiceNo = origTxn?.docNumber.orEmpty(),
                            originalInvoiceDateMs = origTxn?.txnDate ?: 0L,
                            posStateCode = posCode,
                            posStateName = posName,
                            isReverseCharge = txn.isReverseCharge,
                            taxRateBps = rateBps,
                            noteValuePaise = txn.grandTotalPaise,
                            taxablePaise = rLines.sumOf { it.taxablePaise },
                            cgstPaise = rLines.sumOf { it.cgstPaise },
                            sgstPaise = rLines.sumOf { it.sgstPaise },
                            igstPaise = rLines.sumOf { it.igstPaise },
                            cessPaise = rLines.sumOf { it.cessPaise }
                        )
                        if (isReg) {
                            cdnrRows += row
                        } else if (interState && txn.grandTotalPaise > setting.b2clThresholdPaise || isExportSupply(txn.supplyType)) {
                            cdnurRows += row
                        } else {
                            // Unregistered B2CS credit/debit notes adjust Table 7 B2CS net summary
                            val stType = if (interState) "INTER" else "INTRA"
                            val acc = b2csMap.getOrPut(Triple(stType, posCode, rateBps)) { B2csAcc() }
                            acc.taxable += noteSign * rLines.sumOf { it.taxablePaise }
                            acc.cgst += noteSign * rLines.sumOf { it.cgstPaise }
                            acc.sgst += noteSign * rLines.sumOf { it.sgstPaise }
                            acc.igst += noteSign * rLines.sumOf { it.igstPaise }
                            acc.cess += noteSign * rLines.sumOf { it.cessPaise }
                            acc.txnIds.add(txn.id)
                            // Also keep visible in CDNUR if explicitly tracked or non-B2CS; keep B2CS net consistent
                        }
                    }
                }
            }
        }

        // Table 4 grouped by customer GSTIN
        val b2bGroups = b2bRows.groupBy { it.customerGstin }.map { (gstin, rows) ->
            Gstr1B2bPartyGroup(
                customerGstin = gstin,
                customerName = rows.first().customerName,
                invoices = rows.sortedBy { it.invoiceDateMs },
                totalInvoiceValuePaise = rows.distinctBy { it.txnId }.sumOf { it.invoiceValuePaise },
                totalTaxablePaise = rows.sumOf { it.taxablePaise },
                totalCgstPaise = rows.sumOf { it.cgstPaise },
                totalSgstPaise = rows.sumOf { it.sgstPaise },
                totalIgstPaise = rows.sumOf { it.igstPaise },
                totalCessPaise = rows.sumOf { it.cessPaise }
            )
        }.sortedBy { it.customerName }

        // Table 7 B2CS rows
        val b2csRows = b2csMap.map { (key, acc) ->
            val (supplyType, posCode, rateBps) = key
            Gstr1B2csSummaryRow(
                supplyType = supplyType,
                posStateCode = posCode,
                posStateName = stateNameFor(posCode, ""),
                taxRateBps = rateBps,
                taxablePaise = acc.taxable,
                cgstPaise = acc.cgst,
                sgstPaise = acc.sgst,
                igstPaise = acc.igst,
                cessPaise = acc.cess,
                sourceTxnIds = acc.txnIds.toList()
            )
        }.sortedWith(compareBy<Gstr1B2csSummaryRow> { it.posStateCode }.thenBy { it.taxRateBps })

        // Table 8 Nil/Exempt rows
        val nilDescriptions = mapOf(
            "INTER_REG" to "Inter-state supplies to registered persons",
            "INTRA_REG" to "Intra-state supplies to registered persons",
            "INTER_UNREG" to "Inter-state supplies to unregistered persons",
            "INTRA_UNREG" to "Intra-state supplies to unregistered persons"
        )
        val nilRows = nilBuckets.map { (key, acc) ->
            Gstr1NilExemptRow(
                bucketCode = key,
                description = nilDescriptions.getValue(key),
                nilRatedPaise = acc.nilPaise,
                exemptPaise = acc.exemptPaise,
                nonGstPaise = acc.nonGstPaise,
                sourceTxnIds = acc.txnIds.toList()
            )
        }

        // Table 11 Advances Received (11A) & Adjusted (11B) from PaymentEntity
        val advanceRows = mutableListOf<Gstr1AdvanceRow>()
        allPayments.filter {
            !it.isDeleted &&
                it.paymentType == SalesDocTypes.PAYMENT_IN &&
                it.paymentDate in period.startMs..period.endMs
        }.forEach { p ->
            if (p.unallocatedAdvancePaise > 0L) {
                advanceRows += Gstr1AdvanceRow(
                    paymentId = p.id,
                    kind = "RECEIVED",
                    posStateCode = supplierState,
                    posStateName = stateNameFor(supplierState, setting.stateName),
                    taxRateBps = 0,
                    grossAdvancePaise = p.unallocatedAdvancePaise,
                    cgstPaise = 0L,
                    sgstPaise = 0L,
                    igstPaise = 0L,
                    cessPaise = 0L
                )
            }
            val adjusted = (p.totalAmountPaise - p.unallocatedAdvancePaise).coerceAtLeast(0L)
            if (adjusted > 0L && p.notes.contains("advance", ignoreCase = true)) {
                advanceRows += Gstr1AdvanceRow(
                    paymentId = p.id,
                    kind = "ADJUSTED",
                    posStateCode = supplierState,
                    posStateName = stateNameFor(supplierState, setting.stateName),
                    taxRateBps = 0,
                    grossAdvancePaise = adjusted,
                    cgstPaise = 0L,
                    sgstPaise = 0L,
                    igstPaise = 0L,
                    cessPaise = 0L
                )
            }
        }

        // Table 12 HSN Summary — TWO separate lists (B2B and B2C)
        fun toHsnRows(segment: String, map: Map<Triple<String, String, Int>, HsnAcc>): List<Gstr1HsnRow> =
            map.map { (key, acc) ->
                val (normHsn, uqc, rateBps) = key
                Gstr1HsnRow(
                    segment = segment,
                    hsnCode = normHsn,
                    rawHsnCode = acc.rawHsn,
                    description = acc.description,
                    uqc = uqc,
                    totalQty = acc.qty,
                    totalValuePaise = acc.totalValue,
                    taxRateBps = rateBps,
                    taxablePaise = acc.taxable,
                    cgstPaise = acc.cgst,
                    sgstPaise = acc.sgst,
                    igstPaise = acc.igst,
                    cessPaise = acc.cess,
                    sourceTxnIds = acc.txnIds.toList()
                )
            }.sortedWith(compareBy<Gstr1HsnRow> { it.hsnCode }.thenBy { it.taxRateBps })

        val hsnB2bRows = toHsnRows("B2B", hsnB2bMap)
        val hsnB2cRows = toHsnRows("B2C", hsnB2cMap)

        // Net totals across Tables 4, 5, 6, 7, 8, 9B (CDNR/CDNUR)
        fun signedCdn(rows: List<Gstr1CdnRow>, selector: (Gstr1CdnRow) -> Long): Long =
            rows.sumOf { (if (it.noteType == "C") -1L else 1L) * selector(it) }

        val tablesNetTaxable =
            b2bRows.sumOf { it.taxablePaise } +
                b2clRows.sumOf { it.taxablePaise } +
                exportRows.sumOf { it.taxablePaise } +
                b2csRows.sumOf { it.taxablePaise } +
                nilRows.sumOf { it.totalPaise } +
                signedCdn(cdnrRows) { it.taxablePaise } +
                signedCdn(cdnurRows) { it.taxablePaise }

        val tablesNetCgst =
            b2bRows.sumOf { it.cgstPaise } +
                b2csRows.sumOf { it.cgstPaise } +
                signedCdn(cdnrRows) { it.cgstPaise } +
                signedCdn(cdnurRows) { it.cgstPaise }

        val tablesNetSgst =
            b2bRows.sumOf { it.sgstPaise } +
                b2csRows.sumOf { it.sgstPaise } +
                signedCdn(cdnrRows) { it.sgstPaise } +
                signedCdn(cdnurRows) { it.sgstPaise }

        val tablesNetIgst =
            b2bRows.sumOf { it.igstPaise } +
                b2clRows.sumOf { it.igstPaise } +
                exportRows.sumOf { it.igstPaise } +
                b2csRows.sumOf { it.igstPaise } +
                signedCdn(cdnrRows) { it.igstPaise } +
                signedCdn(cdnurRows) { it.igstPaise }

        val tablesNetCess =
            b2bRows.sumOf { it.cessPaise } +
                b2clRows.sumOf { it.cessPaise } +
                exportRows.sumOf { it.cessPaise } +
                b2csRows.sumOf { it.cessPaise } +
                signedCdn(cdnrRows) { it.cessPaise } +
                signedCdn(cdnurRows) { it.cessPaise }

        val tablesNetHead = GstHeadAmounts(tablesNetIgst, tablesNetCgst, tablesNetSgst, tablesNetCess)

        val hsnB2bTaxable = hsnB2bRows.sumOf { it.taxablePaise }
        val hsnB2cTaxable = hsnB2cRows.sumOf { it.taxablePaise }
        val hsnTotalTaxable = hsnB2bTaxable + hsnB2cTaxable
        val hsnTotalTax = (hsnB2bRows + hsnB2cRows).sumOf { it.cgstPaise + it.sgstPaise + it.igstPaise + it.cessPaise }
        val taxableDiff = hsnTotalTaxable - tablesNetTaxable
        val taxDiff = hsnTotalTax - tablesNetHead.totalPaise

        val hsnRecon = Gstr1HsnReconciliation(
            hsnB2bTaxablePaise = hsnB2bTaxable,
            hsnB2cTaxablePaise = hsnB2cTaxable,
            hsnTotalTaxablePaise = hsnTotalTaxable,
            tablesNetTaxablePaise = tablesNetTaxable,
            taxableDiffPaise = taxableDiff,
            hsnTotalTaxPaise = hsnTotalTax,
            tablesNetTaxPaise = tablesNetHead.totalPaise,
            taxDiffPaise = taxDiff,
            isReconciled = abs(taxableDiff) <= 100L && abs(taxDiff) <= 100L
        )

        // Table 13: Documents Issued (series-wise for Invoices, Credit Notes, Debit Notes, Delivery Challans)
        val docBuckets = listOf(
            "Invoices for outward supply" to { t: TxnEntity -> isOutwardSale(t) },
            "Credit Notes" to { t: TxnEntity -> t.docType == SalesDocTypes.CREDIT_NOTE },
            "Debit Notes" to { t: TxnEntity -> t.docType == SalesDocTypes.DEBIT_NOTE },
            "Delivery Challans" to { t: TxnEntity -> t.docType == SalesDocTypes.DELIVERY_CHALLAN }
        )
        val docSeriesRows = mutableListOf<Gstr1DocumentSeriesRow>()
        docBuckets.forEach { (nature, predicate) ->
            val docs = periodTxns.filter(predicate)
            if (docs.isEmpty()) return@forEach
            val byPrefix = docs.groupBy { extractSeriesPrefix(it.docNumber) }
            byPrefix.forEach { (prefix, sDocs) ->
                val sorted = sDocs.sortedWith(compareBy<TxnEntity> { extractTrailingNumber(it.docNumber) ?: Long.MAX_VALUE }.thenBy { it.docNumber })
                val cancelled = sorted.count { isCancelled(it) }
                docSeriesRows += Gstr1DocumentSeriesRow(
                    natureOfDocument = nature,
                    docTypeKey = sorted.first().docType,
                    seriesPrefix = prefix,
                    firstDocNo = sorted.first().docNumber,
                    lastDocNo = sorted.last().docNumber,
                    totalIssued = sorted.size,
                    cancelledCount = cancelled,
                    netIssued = (sorted.size - cancelled).coerceAtLeast(0),
                    sourceTxnIds = sorted.map { it.id }
                )
            }
        }

        return Gstr1Report(
            period = period,
            setting = setting,
            table4B2bGroups = b2bGroups,
            table4B2bRows = b2bRows,
            table5B2clRows = b2clRows,
            table6ExportRows = exportRows,
            table7B2csRows = b2csRows,
            table8NilExemptRows = nilRows,
            table9AmendmentRows = amendRows,
            table9bCdnrRows = cdnrRows,
            table9bCdnurRows = cdnurRows,
            table11AdvanceRows = advanceRows,
            table12HsnB2bRows = hsnB2bRows,
            table12HsnB2cRows = hsnB2cRows,
            table12Reconciliation = hsnRecon,
            table13DocSeriesRows = docSeriesRows,
            netOutwardTaxablePaise = tablesNetTaxable,
            netOutwardTax = tablesNetHead
        )
    }

    // ------------------------------------------------------------------------
    // 2. GSTR-3B ENGINE
    // ------------------------------------------------------------------------

    fun computeGstr3b(
        period: GstPeriod,
        setting: GstSettingEntity,
        allTransactions: List<TxnEntity>,
        allTxnLines: List<TxnLineEntity>,
        allTxnTaxLines: List<TxnTaxLineEntity>,
        allTxnLinks: List<TxnLinkEntity>,
        allExpenses: List<ExpenseEntity>
    ): Gstr3bReport {
        val activeTxns = allTransactions.filter { !it.isDeleted }
        val txnById = activeTxns.associateBy { it.id }
        val periodTxns = activeTxns.filter { !isCancelled(it) && it.txnDate in period.startMs..period.endMs }
        val periodExpenses = allExpenses.filter { !it.isDeleted && it.isGstEnabled && it.expenseDate in period.startMs..period.endMs }

        val linesByTxn = allTxnLines.filter { !it.isDeleted }.groupBy { it.txnId }
        val taxLinesByTxn = allTxnTaxLines.filter { !it.isDeleted }.groupBy { it.txnId }
        val linksBySource = allTxnLinks.filter { !it.isDeleted }.groupBy { it.sourceTxnId }
        val supplierState = setting.stateCode.ifBlank { "27" }

        // Table 3.1 buckets
        var t31aTaxable = 0L; var t31aIgst = 0L; var t31aCgst = 0L; var t31aSgst = 0L; var t31aCess = 0L
        val t31aIds = linkedSetOf<String>()

        var t31bTaxable = 0L; var t31bIgst = 0L; var t31bCess = 0L
        val t31bIds = linkedSetOf<String>()

        var t31cTaxable = 0L
        val t31cIds = linkedSetOf<String>()

        var t31dTaxable = 0L; var t31dIgst = 0L; var t31dCgst = 0L; var t31dSgst = 0L; var t31dCess = 0L
        val t31dIds = linkedSetOf<String>()

        var t31eTaxable = 0L
        val t31eIds = linkedSetOf<String>()

        // Table 3.2 inter-state unregistered / composition / UIN
        data class T32Acc(var taxable: Long = 0L, var igst: Long = 0L, val ids: MutableSet<String> = linkedSetOf())
        val t32Map = linkedMapOf<Pair<String, String>, T32Acc>() // (category, posCode)

        // Table 4 ITC
        var itcRcmIgst = 0L; var itcRcmCgst = 0L; var itcRcmSgst = 0L; var itcRcmCess = 0L
        val itcRcmIds = linkedSetOf<String>()

        var itcOtherIgst = 0L; var itcOtherCgst = 0L; var itcOtherSgst = 0L; var itcOtherCess = 0L
        val itcOtherTxnIds = linkedSetOf<String>()
        val itcOtherExpIds = linkedSetOf<String>()

        var itcRevIgst = 0L; var itcRevCgst = 0L; var itcRevSgst = 0L; var itcRevCess = 0L
        val itcRevIds = linkedSetOf<String>()

        var itcIneligIgst = 0L; var itcIneligCgst = 0L; var itcIneligSgst = 0L; var itcIneligCess = 0L
        val itcIneligTxnIds = linkedSetOf<String>()
        val itcIneligExpIds = linkedSetOf<String>()

        // Table 5 Exempt/Nil/Non-GST inward
        var t5ExemptInter = 0L; var t5ExemptIntra = 0L
        val t5ExemptIds = linkedSetOf<String>()
        var t5NonGstInter = 0L; var t5NonGstIntra = 0L
        val t5NonGstIds = linkedSetOf<String>()

        periodTxns.forEach { txn ->
            val lines = linesForTxn(txn, linesByTxn, taxLinesByTxn)
            val interState = isInterStateTxn(txn, supplierState)
            val posCode = txn.placeOfSupplyStateCode.trim().ifBlank { supplierState }.padStart(2, '0')

            when {
                isOutwardSale(txn) || isOutwardCreditOrDebitNote(txn, txnById, linksBySource) -> {
                    val sign = if (txn.docType == SalesDocTypes.CREDIT_NOTE) -1L else 1L
                    val isZeroRated = isExportSupply(txn.supplyType) || isSezSupply(txn.supplyType) ||
                        txn.classification.equals("EXPORT", ignoreCase = true) ||
                        txn.classification.equals("SEZ", ignoreCase = true)

                    lines.forEach { l ->
                        when {
                            l.taxCategory.equals(GstTaxCategory.NON_GST.name, ignoreCase = true) -> {
                                t31eTaxable += sign * l.taxablePaise
                                t31eIds.add(txn.id)
                            }
                            l.taxCategory.equals(GstTaxCategory.NIL_RATED.name, ignoreCase = true) ||
                                l.taxCategory.equals(GstTaxCategory.EXEMPT.name, ignoreCase = true) -> {
                                t31cTaxable += sign * l.taxablePaise
                                t31cIds.add(txn.id)
                            }
                            isZeroRated -> {
                                t31bTaxable += sign * l.taxablePaise
                                t31bIgst += sign * l.igstPaise
                                t31bCess += sign * l.cessPaise
                                t31bIds.add(txn.id)
                            }
                            else -> {
                                t31aTaxable += sign * l.taxablePaise
                                t31aIgst += sign * l.igstPaise
                                t31aCgst += sign * l.cgstPaise
                                t31aSgst += sign * l.sgstPaise
                                t31aCess += sign * l.cessPaise
                                t31aIds.add(txn.id)

                                // Table 3.2: Inter-state supplies to unregistered / composition
                                if (interState && txn.partyGstin.isBlank()) {
                                    val cat = if (txn.isComposition) "Composition Taxable Persons" else "Unregistered Persons"
                                    val acc = t32Map.getOrPut(cat to posCode) { T32Acc() }
                                    acc.taxable += sign * l.taxablePaise
                                    acc.igst += sign * l.igstPaise
                                    acc.ids.add(txn.id)
                                }
                            }
                        }
                    }
                }

                isPurchaseBill(txn) -> {
                    if (txn.isReverseCharge) {
                        t31dTaxable += txn.taxableSubtotalPaise
                        t31dIgst += txn.igstTotalPaise
                        t31dCgst += txn.cgstTotalPaise
                        t31dSgst += txn.sgstTotalPaise
                        t31dCess += txn.cessTotalPaise
                        t31dIds.add(txn.id)

                        if (txn.itcEligible) {
                            itcRcmIgst += txn.igstTotalPaise
                            itcRcmCgst += txn.cgstTotalPaise
                            itcRcmSgst += txn.sgstTotalPaise
                            itcRcmCess += txn.cessTotalPaise
                            itcRcmIds.add(txn.id)
                        } else {
                            itcIneligIgst += txn.igstTotalPaise
                            itcIneligCgst += txn.cgstTotalPaise
                            itcIneligSgst += txn.sgstTotalPaise
                            itcIneligCess += txn.cessTotalPaise
                            itcIneligTxnIds.add(txn.id)
                        }
                    } else {
                        lines.forEach { l ->
                            when {
                                l.taxCategory.equals(GstTaxCategory.NON_GST.name, ignoreCase = true) -> {
                                    if (interState) t5NonGstInter += l.taxablePaise else t5NonGstIntra += l.taxablePaise
                                    t5NonGstIds.add(txn.id)
                                }
                                l.taxCategory.equals(GstTaxCategory.NIL_RATED.name, ignoreCase = true) ||
                                    l.taxCategory.equals(GstTaxCategory.EXEMPT.name, ignoreCase = true) -> {
                                    if (interState) t5ExemptInter += l.taxablePaise else t5ExemptIntra += l.taxablePaise
                                    t5ExemptIds.add(txn.id)
                                }
                                else -> {
                                    val eligible = txn.itcEligible && l.itcEligible
                                    if (eligible) {
                                        itcOtherIgst += l.igstPaise
                                        itcOtherCgst += l.cgstPaise
                                        itcOtherSgst += l.sgstPaise
                                        itcOtherCess += l.cessPaise
                                        itcOtherTxnIds.add(txn.id)
                                    } else {
                                        itcIneligIgst += l.igstPaise
                                        itcIneligCgst += l.cgstPaise
                                        itcIneligSgst += l.sgstPaise
                                        itcIneligCess += l.cessPaise
                                        itcIneligTxnIds.add(txn.id)
                                    }
                                }
                            }
                        }
                    }
                }

                isPurchaseDebitNote(txn, txnById, linksBySource) -> {
                    // Purchase returns reverse previously availed ITC
                    if (txn.itcEligible && txn.totalTaxPaise > 0L) {
                        itcRevIgst += txn.igstTotalPaise
                        itcRevCgst += txn.cgstTotalPaise
                        itcRevSgst += txn.sgstTotalPaise
                        itcRevCess += txn.cessTotalPaise
                        itcRevIds.add(txn.id)
                    }
                }
            }
        }

        // GST Expenses contribute to Table 4 ITC (Eligible -> 4(A)(5), Ineligible -> 4(D))
        periodExpenses.forEach { exp ->
            if (exp.itcEligible) {
                itcOtherIgst += exp.igstPaise
                itcOtherCgst += exp.cgstPaise
                itcOtherSgst += exp.sgstPaise
                itcOtherExpIds.add(exp.id)
            } else {
                itcIneligIgst += exp.igstPaise
                itcIneligCgst += exp.cgstPaise
                itcIneligSgst += exp.sgstPaise
                itcIneligExpIds.add(exp.id)
            }
        }

        val table31Rows = listOf(
            Gstr3bSection31Row("3.1(a)", "Outward taxable supplies (other than zero-rated, nil & exempt)", t31aTaxable, t31aIgst, t31aCgst, t31aSgst, t31aCess, t31aIds.toList()),
            Gstr3bSection31Row("3.1(b)", "Outward taxable supplies (zero rated – Exports / SEZ)", t31bTaxable, t31bIgst, 0L, 0L, t31bCess, t31bIds.toList()),
            Gstr3bSection31Row("3.1(c)", "Other outward supplies (Nil rated, exempted)", t31cTaxable, 0L, 0L, 0L, 0L, t31cIds.toList()),
            Gstr3bSection31Row("3.1(d)", "Inward supplies (liable to reverse charge)", t31dTaxable, t31dIgst, t31dCgst, t31dSgst, t31dCess, t31dIds.toList()),
            Gstr3bSection31Row("3.1(e)", "Non-GST outward supplies", t31eTaxable, 0L, 0L, 0L, 0L, t31eIds.toList())
        )

        val table32Rows = t32Map.map { (key, acc) ->
            val (cat, posCode) = key
            Gstr3bSection32Row(
                recipientCategory = cat,
                posStateCode = posCode,
                posStateName = stateNameFor(posCode, ""),
                taxablePaise = acc.taxable,
                igstPaise = acc.igst,
                sourceTxnIds = acc.ids.toList()
            )
        }.sortedWith(compareBy<Gstr3bSection32Row> { it.recipientCategory }.thenBy { it.posStateCode })

        val netItc = GstHeadAmounts(
            igstPaise = (itcRcmIgst + itcOtherIgst - itcRevIgst).coerceAtLeast(0L),
            cgstPaise = (itcRcmCgst + itcOtherCgst - itcRevCgst).coerceAtLeast(0L),
            sgstPaise = (itcRcmSgst + itcOtherSgst - itcRevSgst).coerceAtLeast(0L),
            cessPaise = (itcRcmCess + itcOtherCess - itcRevCess).coerceAtLeast(0L)
        )

        val table4Rows = listOf(
            Gstr3bItcRow("4(A)(3)", "ITC Available – Inward supplies liable to reverse charge", itcRcmIgst, itcRcmCgst, itcRcmSgst, itcRcmCess, itcRcmIds.toList()),
            Gstr3bItcRow("4(A)(5)", "ITC Available – All other ITC (Purchases & GST Expenses)", itcOtherIgst, itcOtherCgst, itcOtherSgst, itcOtherCess, itcOtherTxnIds.toList(), itcOtherExpIds.toList()),
            Gstr3bItcRow("4(B)", "ITC Reversed (Purchase returns / debit notes)", itcRevIgst, itcRevCgst, itcRevSgst, itcRevCess, itcRevIds.toList()),
            Gstr3bItcRow("4(C)", "Net ITC Available (A − B)", netItc.igstPaise, netItc.cgstPaise, netItc.sgstPaise, netItc.cessPaise),
            Gstr3bItcRow("4(D)", "Ineligible ITC (Blocked / Non-ITC bills & expenses)", itcIneligIgst, itcIneligCgst, itcIneligSgst, itcIneligCess, itcIneligTxnIds.toList(), itcIneligExpIds.toList())
        )

        val table5Rows = listOf(
            Gstr3bSection5Row("From a supplier under Composition scheme, Exempt & Nil rated", t5ExemptInter, t5ExemptIntra, t5ExemptIds.toList()),
            Gstr3bSection5Row("Non-GST inward supplies", t5NonGstInter, t5NonGstIntra, t5NonGstIds.toList())
        )

        val outputTax = GstHeadAmounts(
            igstPaise = (t31aIgst + t31bIgst).coerceAtLeast(0L),
            cgstPaise = t31aCgst.coerceAtLeast(0L),
            sgstPaise = t31aSgst.coerceAtLeast(0L),
            cessPaise = (t31aCess + t31bCess).coerceAtLeast(0L)
        )
        val rcmLiability = GstHeadAmounts(t31dIgst, t31dCgst, t31dSgst, t31dCess)
        val payable = GstTaxPayableCalculator.compute(
            outputTax = outputTax,
            itcAvailable = netItc,
            rcmLiability = rcmLiability,
            setOffOrder = setting.setOffOrder
        )

        return Gstr3bReport(
            period = period,
            setting = setting,
            table31Rows = table31Rows,
            table32Rows = table32Rows,
            table4ItcRows = table4Rows,
            table5ExemptInwardRows = table5Rows,
            outputTax = outputTax,
            netItcAvailable = netItc,
            rcmLiability = rcmLiability,
            taxPayable = payable
        )
    }

    // ------------------------------------------------------------------------
    // 3. CMP-08 QUARTERLY COMPOSITION SUMMARY
    // ------------------------------------------------------------------------

    fun computeCmp08(
        period: GstPeriod,
        setting: GstSettingEntity,
        allTransactions: List<TxnEntity>
    ): Cmp08Report {
        val periodTxns = allTransactions.filter { !it.isDeleted && !isCancelled(it) && it.txnDate in period.startMs..period.endMs }
        val outwardSales = periodTxns.filter { isOutwardSale(it) }
        val creditNotes = periodTxns.filter { it.docType == SalesDocTypes.CREDIT_NOTE }
        val rcmPurchases = periodTxns.filter { isPurchaseBill(it) && it.isReverseCharge }

        val turnover = (outwardSales.sumOf { it.taxableSubtotalPaise } - creditNotes.sumOf { it.taxableSubtotalPaise }).coerceAtLeast(0L)
        val rateBps = setting.compositionRateBps.coerceAtLeast(0)
        val halfBps = rateBps / 2
        val cgst = divideHalfUp(turnover * halfBps.toLong(), 10_000L)
        val sgst = divideHalfUp(turnover * (rateBps - halfBps).toLong(), 10_000L)
        val rcmTaxable = rcmPurchases.sumOf { it.taxableSubtotalPaise }
        val rcmIgst = rcmPurchases.sumOf { it.igstTotalPaise + it.cgstTotalPaise + it.sgstTotalPaise }

        return Cmp08Report(
            period = period,
            setting = setting,
            outwardTaxableTurnoverPaise = turnover,
            inwardRcmSuppliesPaise = rcmTaxable,
            compositionRateBps = rateBps,
            cgstPayablePaise = cgst,
            sgstPayablePaise = sgst,
            igstRcmPayablePaise = rcmIgst,
            totalTaxPayablePaise = cgst + sgst + rcmIgst,
            sourceTxnIds = (outwardSales + creditNotes + rcmPurchases).map { it.id }
        )
    }

    // ------------------------------------------------------------------------
    // 4. PRE-EXPORT VALIDATION ENGINE (ALL 12+ CHECKS)
    // ------------------------------------------------------------------------

    fun validateForExport(
        period: GstPeriod,
        setting: GstSettingEntity,
        gstr1: Gstr1Report,
        periodTransactions: List<TxnEntity>,
        allTransactions: List<TxnEntity>,
        allTxnLines: List<TxnLineEntity>,
        allTxnLinks: List<TxnLinkEntity>,
        parties: List<PartyEntity> = emptyList()
    ): GstValidationSummary {
        val issues = mutableListOf<GstValidationIssue>()
        var seq = 1
        fun addIssue(
            code: String,
            severity: GstValidationSeverity,
            tableTag: String,
            title: String,
            detail: String,
            docNumber: String = "",
            targetType: GstValidationTargetType = GstValidationTargetType.TXN,
            targetId: String = ""
        ) {
            issues += GstValidationIssue(
                id = "val_${seq++}_$code",
                code = code,
                severity = severity,
                tableTag = tableTag,
                title = title,
                detail = detail,
                docNumber = docNumber,
                targetType = targetType,
                targetId = targetId
            )
        }

        val requiredHsnDigits = GstConstants.requiredHsnDigits(setting)
        val supplierState = setting.stateCode.ifBlank { "27" }
        val linesByTxn = allTxnLines.filter { !it.isDeleted }.groupBy { it.txnId }
        val linksBySource = allTxnLinks.filter { !it.isDeleted }.groupBy { it.sourceTxnId }
        val txnById = allTransactions.filter { !it.isDeleted }.associateBy { it.id }

        // Check 0: Own business GSTIN validity
        if (setting.registrationType != GstConstants.REG_UNREGISTERED) {
            if (setting.gstin.isBlank()) {
                addIssue(
                    code = "SUPPLIER_GSTIN_MISSING",
                    severity = GstValidationSeverity.ERROR,
                    tableTag = "SETTINGS",
                    title = "Business GSTIN is missing",
                    detail = "Enter your 15-character GSTIN in GST Details before exporting portal JSON.",
                    targetType = GstValidationTargetType.GST_SETTING,
                    targetId = setting.id
                )
            } else {
                val res = Validators.validateGstin(setting.gstin, verifyChecksumStrictly = true)
                if (res is Validators.ValidationResult.Invalid) {
                    addIssue(
                        code = "SUPPLIER_GSTIN_INVALID",
                        severity = GstValidationSeverity.ERROR,
                        tableTag = "SETTINGS",
                        title = "Invalid business GSTIN",
                        detail = res.reason,
                        targetType = GstValidationTargetType.GST_SETTING,
                        targetId = setting.id
                    )
                }
            }
        }

        val activeDocs = periodTransactions.filter { !it.isDeleted }
        val outwardDocs = activeDocs.filter {
            isOutwardSale(it) || isOutwardCreditOrDebitNote(it, txnById, linksBySource) || it.docType == SalesDocTypes.DELIVERY_CHALLAN
        }

        // Check 1: Documents dated outside selected period (defensive check when caller passes candidate list)
        outwardDocs.forEach { txn ->
            if (txn.txnDate !in period.startMs..period.endMs) {
                addIssue(
                    code = "DATE_OUTSIDE_PERIOD",
                    severity = GstValidationSeverity.ERROR,
                    tableTag = "4",
                    title = "Document dated outside ${period.label}",
                    detail = "${txn.docNumber} is dated ${formatShortDate(txn.txnDate)}, outside ${period.label}.",
                    docNumber = txn.docNumber,
                    targetId = txn.id
                )
            }
        }

        // Check 2: Cancelled documents flagged
        outwardDocs.filter { isCancelled(it) }.forEach { txn ->
            if (txn.grandTotalPaise != 0L || txn.totalTaxPaise != 0L || txn.taxableSubtotalPaise != 0L) {
                addIssue(
                    code = "CANCELLED_DOC_IN_PERIOD",
                    severity = GstValidationSeverity.INFO,
                    tableTag = "13",
                    title = "Cancelled document excluded from tax tables",
                    detail = "${txn.docNumber} is Cancelled — excluded from Tables 4–12 and counted as cancelled in Table 13.",
                    docNumber = txn.docNumber,
                    targetId = txn.id
                )
            }
        }

        // Check 3: Duplicate document numbers & series gaps (Table 13)
        val nonChallanOutward = outwardDocs.filter { it.docType != SalesDocTypes.DELIVERY_CHALLAN }
        nonChallanOutward.groupBy { it.docNumber.trim().uppercase() }.forEach { (docNo, dupes) ->
            if (docNo.isNotBlank() && dupes.size > 1) {
                addIssue(
                    code = "DUPLICATE_INVOICE_NO",
                    severity = GstValidationSeverity.ERROR,
                    tableTag = "13",
                    title = "Duplicate document number: $docNo",
                    detail = "Found ${dupes.size} documents sharing number $docNo in ${period.label}.",
                    docNumber = docNo,
                    targetId = dupes.first().id
                )
            }
        }
        nonChallanOutward.groupBy { it.docType to extractSeriesPrefix(it.docNumber) }.forEach { (key, sDocs) ->
            val numbers = sDocs.mapNotNull { doc -> extractTrailingNumber(doc.docNumber)?.let { it to doc } }
                .sortedBy { it.first }
            for (i in 1 until numbers.size) {
                val prev = numbers[i - 1].first
                val curr = numbers[i].first
                if (curr > prev + 1L) {
                    val missingCount = curr - prev - 1L
                    addIssue(
                        code = "INVOICE_NUMBER_GAP",
                        severity = GstValidationSeverity.WARNING,
                        tableTag = "13",
                        title = "Numbering gap in ${key.second.ifBlank { key.first }}",
                        detail = "Skipped $missingCount number(s) between ${numbers[i - 1].second.docNumber} and ${numbers[i].second.docNumber}.",
                        docNumber = numbers[i].second.docNumber,
                        targetId = numbers[i].second.id
                    )
                }
            }
        }

        // Per-document deep checks for non-cancelled outward & purchase docs
        activeDocs.filter { !isCancelled(it) }.forEach { txn ->
            val isSale = isOutwardSale(txn)
            val isOutCdn = isOutwardCreditOrDebitNote(txn, txnById, linksBySource)
            if (!isSale && !isOutCdn) return@forEach

            val lines = linesByTxn[txn.id].orEmpty()
            val gstin = txn.partyGstin.trim().uppercase()
            val posCode = txn.placeOfSupplyStateCode.trim().padStart(2, '0')
            val isB2b = gstin.isNotBlank() || txn.classification.equals("B2B", ignoreCase = true)
            val tableTag = when {
                isOutCdn -> "9B"
                isExportSupply(txn.supplyType) || isSezSupply(txn.supplyType) -> "6"
                isB2b -> "4"
                isInterStateTxn(txn, supplierState) && txn.grandTotalPaise > setting.b2clThresholdPaise -> "5"
                else -> "7"
            }

            // Check 4: Negative or zero values
            if (txn.taxableSubtotalPaise < 0L || txn.grandTotalPaise < 0L || txn.totalTaxPaise < 0L) {
                addIssue(
                    code = "NEGATIVE_VALUE",
                    severity = GstValidationSeverity.ERROR,
                    tableTag = tableTag,
                    title = "Negative value on ${txn.docNumber}",
                    detail = "Taxable or invoice total is negative. Use a Credit Note instead of negative amounts.",
                    docNumber = txn.docNumber,
                    targetId = txn.id
                )
            } else if (txn.taxableSubtotalPaise == 0L && txn.grandTotalPaise == 0L) {
                addIssue(
                    code = "ZERO_VALUE",
                    severity = GstValidationSeverity.WARNING,
                    tableTag = tableTag,
                    title = "Zero-value document: ${txn.docNumber}",
                    detail = "Document has ₹0 taxable and ₹0 total value.",
                    docNumber = txn.docNumber,
                    targetId = txn.id
                )
            }

            // Check 5: B2B GSTIN missing or invalid checksum
            if (isB2b) {
                if (gstin.isBlank()) {
                    addIssue(
                        code = "B2B_MISSING_GSTIN",
                        severity = GstValidationSeverity.ERROR,
                        tableTag = tableTag,
                        title = "Missing GSTIN on B2B ${txn.docNumber}",
                        detail = "${txn.partyName.ifBlank { "Party" }} is marked B2B but has no GSTIN.",
                        docNumber = txn.docNumber,
                        targetId = txn.id
                    )
                } else {
                    val vRes = Validators.validateGstin(gstin, verifyChecksumStrictly = true)
                    if (vRes is Validators.ValidationResult.Invalid) {
                        addIssue(
                            code = "INVALID_GSTIN",
                            severity = GstValidationSeverity.ERROR,
                            tableTag = tableTag,
                            title = "Invalid GSTIN on ${txn.docNumber}",
                            detail = "$gstin: ${vRes.reason}",
                            docNumber = txn.docNumber,
                            targetId = txn.id
                        )
                    } else {
                        // Check 6: GSTIN state code vs Place of Supply
                        val gstinState = gstin.substring(0, 2)
                        if (posCode.isNotBlank() && posCode != "00" && gstinState != posCode) {
                            addIssue(
                                code = "GSTIN_POS_MISMATCH",
                                severity = GstValidationSeverity.WARNING,
                                tableTag = tableTag,
                                title = "GSTIN state ($gstinState) differs from POS ($posCode)",
                                detail = "${txn.docNumber}: recipient GSTIN state is $gstinState (${stateNameFor(gstinState, "")}) while Place of Supply is $posCode (${stateNameFor(posCode, "")}). Verify ship-to state.",
                                docNumber = txn.docNumber,
                                targetId = txn.id
                            )
                        }
                    }
                }
            }

            // Check 7: B2C Large classification mismatch
            if (isSale && !isB2b && !isExportSupply(txn.supplyType) && !isSezSupply(txn.supplyType)) {
                val interState = isInterStateTxn(txn, supplierState)
                val shouldBeB2cl = interState && txn.grandTotalPaise > setting.b2clThresholdPaise
                val markedB2cl = txn.classification.equals("B2CL", ignoreCase = true)
                val markedB2cs = txn.classification.equals("B2CS", ignoreCase = true)
                if (shouldBeB2cl && markedB2cs) {
                    addIssue(
                        code = "B2CL_CLASSIFICATION_MISMATCH",
                        severity = GstValidationSeverity.ERROR,
                        tableTag = "5",
                        title = "B2C Large invoice marked as B2CS",
                        detail = "${txn.docNumber} is inter-state B2C above ${Money(setting.b2clThresholdPaise).formatIndian()} and belongs in Table 5 (B2CL).",
                        docNumber = txn.docNumber,
                        targetId = txn.id
                    )
                } else if (!shouldBeB2cl && markedB2cl) {
                    addIssue(
                        code = "B2CL_CLASSIFICATION_MISMATCH",
                        severity = GstValidationSeverity.ERROR,
                        tableTag = "7",
                        title = "Invoice marked B2CL does not meet threshold",
                        detail = "${txn.docNumber} is either intra-state or <= ${Money(setting.b2clThresholdPaise).formatIndian()} and belongs in Table 7 (B2CS).",
                        docNumber = txn.docNumber,
                        targetId = txn.id
                    )
                }
            }

            // Check 8: Credit / Debit notes without original invoice reference
            if (isOutCdn) {
                val hasOriginalRef = linksBySource[txn.id].orEmpty().any { txnById.containsKey(it.targetTxnId) }
                if (!hasOriginalRef) {
                    addIssue(
                        code = "CDN_MISSING_ORIG_INVOICE",
                        severity = GstValidationSeverity.ERROR,
                        tableTag = "9B",
                        title = "Credit/Debit note missing original invoice",
                        detail = "${txn.docNumber} is not linked to an original invoice number and date.",
                        docNumber = txn.docNumber,
                        targetId = txn.id
                    )
                }
            }

            // Check 9, 10, 11: Line-level HSN digits, UQC, and Tax Math (rate x taxable)
            lines.forEach { line ->
                val digits = line.hsnSacCode.trim().filter { it.isDigit() }
                val hsnTable = if (isB2b) "12-B2B" else "12-B2C"
                val hsnMandatory = isB2b || setting.hsnMandatoryB2c
                if (digits.isEmpty()) {
                    addIssue(
                        code = "MISSING_HSN",
                        severity = if (hsnMandatory) GstValidationSeverity.ERROR else GstValidationSeverity.WARNING,
                        tableTag = hsnTable,
                        title = "Missing HSN/SAC on ${txn.docNumber}",
                        detail = "Item '${line.itemName}' has no HSN/SAC code ($requiredHsnDigits digits required).",
                        docNumber = txn.docNumber,
                        targetId = txn.id
                    )
                } else if (digits.length < requiredHsnDigits) {
                    addIssue(
                        code = "HSN_DIGIT_COUNT",
                        severity = if (hsnMandatory) GstValidationSeverity.ERROR else GstValidationSeverity.WARNING,
                        tableTag = hsnTable,
                        title = "HSN '${digits}' has fewer than $requiredHsnDigits digits",
                        detail = "${txn.docNumber} (${line.itemName}): turnover bracket requires at least $requiredHsnDigits-digit HSN.",
                        docNumber = txn.docNumber,
                        targetId = txn.id
                    )
                }

                if (normalizeUqc(line.unit).isBlank()) {
                    addIssue(
                        code = "MISSING_UQC",
                        severity = GstValidationSeverity.WARNING,
                        tableTag = hsnTable,
                        title = "Missing UQC unit on ${txn.docNumber}",
                        detail = "Item '${line.itemName}' has no GST Unit Quantity Code (e.g., PCS, KGS, BOX).",
                        docNumber = txn.docNumber,
                        targetId = txn.id
                    )
                }

                // Tax math check: expected tax = taxable * taxRateBps / 10000 (tolerance ±100 paise = ₹1)
                if (!isNilExemptLine(line) && !setting.registrationType.equals(GstConstants.REG_COMPOSITION, ignoreCase = true) && !txn.isComposition) {
                    val expectedGst = divideHalfUp(line.taxablePaise * line.taxRateBps.toLong(), 10_000L)
                    val actualGst = line.cgstPaise + line.sgstPaise + line.igstPaise
                    if (abs(expectedGst - actualGst) > 100L) {
                        addIssue(
                            code = "TAX_MATH_MISMATCH",
                            severity = GstValidationSeverity.ERROR,
                            tableTag = tableTag,
                            title = "Tax calculation mismatch on ${txn.docNumber}",
                            detail = "${line.itemName}: expected GST ${Money(expectedGst).formatIndian()} (${line.taxRateBps / 100.0}% of ${Money(line.taxablePaise).formatIndian()}), found ${Money(actualGst).formatIndian()}.",
                            docNumber = txn.docNumber,
                            targetId = txn.id
                        )
                    }
                }
            }
        }

        // Check 12: Table 12 HSN reconciliation vs outward tables
        if (!gstr1.table12Reconciliation.isReconciled) {
            addIssue(
                code = "HSN_RECONCILIATION_MISMATCH",
                severity = GstValidationSeverity.ERROR,
                tableTag = "12-B2B",
                title = "Table 12 HSN totals do not reconcile",
                detail = "HSN taxable (${Money(gstr1.table12Reconciliation.hsnTotalTaxablePaise).formatIndian()}) differs from net outward tables (${Money(gstr1.table12Reconciliation.tablesNetTaxablePaise).formatIndian()}) by ${Money(abs(gstr1.table12Reconciliation.taxableDiffPaise)).formatIndian()}.",
                targetType = GstValidationTargetType.GST_SETTING,
                targetId = setting.id
            )
        }

        return GstValidationSummary(
            issues = issues.sortedBy { it.severity.ordinal },
            errorCount = issues.count { it.severity == GstValidationSeverity.ERROR },
            warningCount = issues.count { it.severity == GstValidationSeverity.WARNING },
            infoCount = issues.count { it.severity == GstValidationSeverity.INFO }
        )
    }

    // ------------------------------------------------------------------------
    // 5. FILING CALENDAR BUILDER
    // ------------------------------------------------------------------------

    fun buildFilingCalendar(
        fyStartYear: Int,
        setting: GstSettingEntity,
        snapshots: List<GstReturnSnapshotEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<GstFilingDueItem> {
        val freq = if (setting.registrationType == GstConstants.REG_COMPOSITION) {
            GstConstants.FREQ_QUARTERLY_QRMP
        } else setting.filingFrequency

        val periods = GstPeriodHelper.periodsForFy(fyStartYear, freq, setting.fyStartMonth)
        val snapMap = snapshots.filter { !it.isDeleted }.associateBy { it.periodKey to it.returnType }
        val returnTypes = if (setting.registrationType == GstConstants.REG_COMPOSITION) {
            listOf(GstConstants.RETURN_CMP08)
        } else {
            listOf(GstConstants.RETURN_GSTR1, GstConstants.RETURN_GSTR3B)
        }

        val items = mutableListOf<GstFilingDueItem>()
        periods.forEach { p ->
            returnTypes.forEach { rType ->
                val dueMs = GstPeriodHelper.dueDateForReturnMs(p, rType, setting)
                val snap = snapMap[p.periodKey to rType]
                val status = when {
                    snap?.status == GstConstants.STATUS_FILED -> "FILED"
                    dueMs < nowMs -> "OVERDUE"
                    dueMs - nowMs <= 7L * 24L * 60L * 60L * 1000L -> "DUE_SOON"
                    snap != null -> "DRAFT"
                    else -> "UPCOMING"
                }
                items += GstFilingDueItem(
                    periodKey = p.periodKey,
                    periodLabel = p.label,
                    returnType = rType,
                    dueDateMs = dueMs,
                    status = status,
                    arn = snap?.arn.orEmpty(),
                    filedDateMs = snap?.filedDateMs ?: 0L
                )
            }
        }
        return items.sortedBy { it.dueDateMs }
    }

    // ------------------------------------------------------------------------
    // HELPERS
    // ------------------------------------------------------------------------

    fun extractSeriesPrefix(docNumber: String): String {
        val trimmed = docNumber.trim()
        val idx = trimmed.indexOfLast { !it.isDigit() }
        return if (idx >= 0) trimmed.substring(0, idx + 1) else ""
    }

    fun extractTrailingNumber(docNumber: String): Long? {
        val trimmed = docNumber.trim()
        val idx = trimmed.indexOfLast { !it.isDigit() }
        val digits = if (idx >= 0) trimmed.substring(idx + 1) else trimmed
        return digits.toLongOrNull()
    }

    private fun divideHalfUp(numerator: Long, denominator: Long): Long {
        if (denominator == 0L) return 0L
        return (numerator + (denominator / 2L)) / denominator
    }

    private fun formatShortDate(ms: Long): String =
        SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(ms))
}
