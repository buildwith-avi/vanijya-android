package com.example.feature.tools

import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Pure-Kotlin offline Business Tools calculators using integer paise for all currency outputs:
 * 1. GST Add / Remove Calculator (CGST + SGST vs IGST)
 * 2. Business Unit Converter (Weight, Length, Volume, Area, Indian Packaging)
 * 3. Loan EMI Calculator (Reducing Balance)
 * 4. Profit Margin & Markup Calculator (Forward and Target Selling Price)
 */
object BusinessToolsCalculators {

    // -------------------------------------------------------------------------
    // 1. GST ADD & REMOVE CALCULATOR (integer paise)
    // -------------------------------------------------------------------------

    enum class GstCalcMode(val label: String) {
        ADD_GST("Add GST"),
        REMOVE_GST("Remove GST")
    }

    data class GstCalcResult(
        val baseAmountPaise: Long,
        val gstRateBps: Int,
        val totalTaxPaise: Long,
        val cgstPaise: Long,
        val sgstPaise: Long,
        val igstPaise: Long,
        val grandTotalPaise: Long
    )

    fun calculateGst(
        inputAmountPaise: Long,
        gstRateBps: Int,
        mode: GstCalcMode,
        isInterState: Boolean
    ): GstCalcResult {
        val safeAmt = inputAmountPaise.coerceAtLeast(0L)
        val safeBps = gstRateBps.coerceIn(0, 10_000)

        val basePaise: Long
        val taxPaise: Long
        val totalPaise: Long

        if (mode == GstCalcMode.ADD_GST) {
            basePaise = safeAmt
            taxPaise = ((safeAmt.toDouble() * safeBps) / 10_000.0).roundToLong()
            totalPaise = basePaise + taxPaise
        } else {
            totalPaise = safeAmt
            basePaise = ((safeAmt.toDouble() * 10_000.0) / (10_000.0 + safeBps)).roundToLong()
            taxPaise = (totalPaise - basePaise).coerceAtLeast(0L)
        }

        val cgst = if (isInterState) 0L else taxPaise / 2L
        val sgst = if (isInterState) 0L else taxPaise - cgst
        val igst = if (isInterState) taxPaise else 0L

        return GstCalcResult(
            baseAmountPaise = basePaise,
            gstRateBps = safeBps,
            totalTaxPaise = taxPaise,
            cgstPaise = cgst,
            sgstPaise = sgst,
            igstPaise = igst,
            grandTotalPaise = totalPaise
        )
    }

    // -------------------------------------------------------------------------
    // 2. UNIT CONVERTER
    // -------------------------------------------------------------------------

    enum class UnitCategory(val label: String) {
        WEIGHT("Weight"),
        LENGTH("Length"),
        VOLUME("Volume"),
        AREA("Area"),
        PACKAGING("Packaging")
    }

    data class MeasurementUnit(
        val code: String,
        val name: String,
        val category: UnitCategory,
        val toBaseFactor: Double
    )

    val allUnits: List<MeasurementUnit> = listOf(
        // Weight (base = gram)
        MeasurementUnit("mg", "Milligram", UnitCategory.WEIGHT, 0.001),
        MeasurementUnit("g", "Gram", UnitCategory.WEIGHT, 1.0),
        MeasurementUnit("kg", "Kilogram", UnitCategory.WEIGHT, 1_000.0),
        MeasurementUnit("qtl", "Quintal (100 kg)", UnitCategory.WEIGHT, 100_000.0),
        MeasurementUnit("t", "Metric Tonne", UnitCategory.WEIGHT, 1_000_000.0),
        MeasurementUnit("lb", "Pound", UnitCategory.WEIGHT, 453.59237),
        // Length (base = meter)
        MeasurementUnit("mm", "Millimetre", UnitCategory.LENGTH, 0.001),
        MeasurementUnit("cm", "Centimetre", UnitCategory.LENGTH, 0.01),
        MeasurementUnit("m", "Metre", UnitCategory.LENGTH, 1.0),
        MeasurementUnit("km", "Kilometre", UnitCategory.LENGTH, 1_000.0),
        MeasurementUnit("in", "Inch", UnitCategory.LENGTH, 0.0254),
        MeasurementUnit("ft", "Foot", UnitCategory.LENGTH, 0.3048),
        // Volume (base = litre)
        MeasurementUnit("ml", "Millilitre", UnitCategory.VOLUME, 0.001),
        MeasurementUnit("L", "Litre", UnitCategory.VOLUME, 1.0),
        MeasurementUnit("gal", "US Gallon", UnitCategory.VOLUME, 3.785411784),
        // Area (base = sq. metre)
        MeasurementUnit("sq.ft", "Square Foot", UnitCategory.AREA, 0.09290304),
        MeasurementUnit("sq.m", "Square Metre", UnitCategory.AREA, 1.0),
        MeasurementUnit("sq.yd", "Square Yard (Gaj)", UnitCategory.AREA, 0.83612736),
        MeasurementUnit("acre", "Acre", UnitCategory.AREA, 4_046.8564224),
        // Packaging (base = piece)
        MeasurementUnit("PCS", "Piece", UnitCategory.PACKAGING, 1.0),
        MeasurementUnit("PAIR", "Pair (2)", UnitCategory.PACKAGING, 2.0),
        MeasurementUnit("DOZ", "Dozen (12)", UnitCategory.PACKAGING, 12.0),
        MeasurementUnit("SCORE", "Score (20)", UnitCategory.PACKAGING, 20.0),
        MeasurementUnit("GROSS", "Gross (144)", UnitCategory.PACKAGING, 144.0)
    )

    fun unitsFor(category: UnitCategory): List<MeasurementUnit> = allUnits.filter { it.category == category }

    fun convertUnit(value: Double, from: MeasurementUnit, to: MeasurementUnit): Double {
        if (from.category != to.category || to.toBaseFactor == 0.0) return 0.0
        val inBase = value * from.toBaseFactor
        return inBase / to.toBaseFactor
    }

    // -------------------------------------------------------------------------
    // 3. EMI CALCULATOR (integer paise)
    // -------------------------------------------------------------------------

    data class EmiCalcResult(
        val principalPaise: Long,
        val annualRatePercent: Double,
        val tenureMonths: Int,
        val monthlyEmiPaise: Long,
        val totalInterestPaise: Long,
        val totalPayablePaise: Long
    )

    fun calculateEmi(
        principalPaise: Long,
        annualRatePercent: Double,
        tenureMonths: Int
    ): EmiCalcResult {
        val p = principalPaise.coerceAtLeast(0L)
        val n = tenureMonths.coerceAtLeast(1)
        val rAnnual = annualRatePercent.coerceAtLeast(0.0)

        if (p == 0L) {
            return EmiCalcResult(0L, rAnnual, n, 0L, 0L, 0L)
        }
        val monthlyRate = rAnnual / 12.0 / 100.0
        val emiPaise = if (monthlyRate == 0.0) {
            (p.toDouble() / n).roundToLong()
        } else {
            val factor = (1.0 + monthlyRate).pow(n.toDouble())
            ((p.toDouble() * monthlyRate * factor) / (factor - 1.0)).roundToLong()
        }
        val totalPayable = emiPaise * n
        val totalInterest = (totalPayable - p).coerceAtLeast(0L)
        return EmiCalcResult(
            principalPaise = p,
            annualRatePercent = rAnnual,
            tenureMonths = n,
            monthlyEmiPaise = emiPaise,
            totalInterestPaise = totalInterest,
            totalPayablePaise = totalPayable
        )
    }

    // -------------------------------------------------------------------------
    // 4. PROFIT MARGIN & MARKUP CALCULATOR (integer paise)
    // -------------------------------------------------------------------------

    data class MarginMarkupResult(
        val costPaise: Long,
        val sellingPaise: Long,
        val profitPaise: Long,
        val marginPercent: Double,
        val markupPercent: Double
    )

    fun calculateFromCostAndSelling(costPaise: Long, sellingPaise: Long): MarginMarkupResult {
        val c = costPaise.coerceAtLeast(0L)
        val s = sellingPaise.coerceAtLeast(0L)
        val profit = s - c
        val marginPct = if (s > 0L) (profit.toDouble() * 100.0) / s.toDouble() else 0.0
        val markupPct = if (c > 0L) (profit.toDouble() * 100.0) / c.toDouble() else 0.0
        return MarginMarkupResult(
            costPaise = c,
            sellingPaise = s,
            profitPaise = profit,
            marginPercent = marginPct,
            markupPercent = markupPct
        )
    }

    fun calculateSellingForTargetMargin(costPaise: Long, targetMarginPercent: Double): MarginMarkupResult {
        val c = costPaise.coerceAtLeast(0L)
        val clamped = targetMarginPercent.coerceIn(0.0, 99.5)
        val selling = (c.toDouble() / (1.0 - clamped / 100.0)).roundToLong()
        return calculateFromCostAndSelling(c, selling)
    }

    fun calculateSellingForTargetMarkup(costPaise: Long, targetMarkupPercent: Double): MarginMarkupResult {
        val c = costPaise.coerceAtLeast(0L)
        val clamped = targetMarkupPercent.coerceAtLeast(0.0)
        val selling = (c.toDouble() * (1.0 + clamped / 100.0)).roundToLong()
        return calculateFromCostAndSelling(c, selling)
    }
}
