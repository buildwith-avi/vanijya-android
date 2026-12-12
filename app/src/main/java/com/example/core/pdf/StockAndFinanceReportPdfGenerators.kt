package com.example.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.model.BankAccountCalculator
import com.example.core.model.BankStatementSummary
import com.example.core.model.CashBankConstants
import com.example.core.model.CashBookCalculator
import com.example.core.model.CashPeriodSummary
import com.example.core.model.Money
import com.example.core.model.RealTimeStockMetrics
import com.example.core.model.SalesDocTypes
import com.example.core.model.StockCostingMethod
import com.example.core.model.StockValuationEngine
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Expense voucher line input used by the Expense Report & Financial Statements when indirect
 * expenses are supplied alongside persisted Room transactions.
 */
data class ExpenseReportRowInput(
    val dateMs: Long,
    val voucherNo: String,
    val category: String,
    val description: String,
    val paymentMode: String,
    val amountPaise: Long,
    val gstPaise: Long = 0L
)

/**
 * Unified Report PDF & Spreadsheet Specifications for Stock & Inventory (including Visual Item
 * Price List & Photo Catalogue), Cash/Bank/Expense books, and Financial Statements
 * (Profit & Loss, Balance Sheet, Trial Balance, Cash Flow).
 */
object StockAndFinanceReportPdfGenerators {

    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    private fun fmtAmt(paise: Long): String = Money(paise).formatIndian(includeSymbol = false)
    private fun fmtRupee(paise: Long): String = Money(paise).formatIndian(includeSymbol = true)
    private fun toRupeesDouble(paise: Long): Double = paise / 100.0

    // -------------------------------------------------------------------------
    // 1. STOCK SUMMARY (with Category Subtotals & Active Costing Method)
    // -------------------------------------------------------------------------
    fun buildStockSummarySpec(
        items: List<ItemEntity>,
        metrics: RealTimeStockMetrics,
        periodLabel: String = "As on ${dateFmt.format(Date())}",
        filtersApplied: String = "All Categories • All Godowns",
        stockCostLayers: List<StockCostLayerEntity> = emptyList(),
        costingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE
    ): ReportPdfDocumentSpec {
        val activeItems = items.filter { !it.isDeleted }
        val grouped = activeItems.groupBy { it.categoryName.ifBlank { "General" } }.toSortedMap()

        val columns = listOf(
            PdfTableColumn("Sr", 6f, PdfCellAlign.CENTER, isNumeric = true),
            PdfTableColumn("Item Name", 28f, PdfCellAlign.LEFT),
            PdfTableColumn("HSN / SAC", 11f, PdfCellAlign.CENTER),
            PdfTableColumn("Stock Qty", 13f, PdfCellAlign.RIGHT),
            PdfTableColumn("Purchase Rate", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Sale Rate", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Stock Value (₹)", 14f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        var sr = 1
        var computedTotalCostVal = 0L
        var computedTotalRetailVal = 0L
        val showGroupSubtotals = grouped.size > 1
        grouped.forEach { (category, catItems) ->
            var catVal = 0L
            catItems.forEach { item ->
                val stockVal = StockValuationEngine.computeItemValuationPaise(item, stockCostLayers, costingMethod)
                val retailVal = if (item.itemType == "PRODUCT" && item.currentStockQty > 0L) {
                    item.currentStockQty * item.salePricePaise.coerceAtLeast(0L)
                } else 0L
                catVal += stockVal
                computedTotalCostVal += stockVal
                computedTotalRetailVal += retailVal
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell("$sr"),
                            PdfTableCell(item.name, subText = item.itemCode.takeIf { it.isNotBlank() }?.let { "SKU: $it" } ?: "", bold = true),
                            PdfTableCell(item.hsnSacCode.ifBlank { "-" }),
                            PdfTableCell("${item.currentStockQty} ${item.primaryUnit}"),
                            PdfTableCell(fmtAmt(item.purchasePricePaise)),
                            PdfTableCell(fmtAmt(item.salePricePaise)),
                            PdfTableCell(fmtAmt(stockVal), bold = true)
                        ),
                        exportValues = listOf(
                            sr, item.name, item.hsnSacCode.ifBlank { "-" }, item.currentStockQty,
                            toRupeesDouble(item.purchasePricePaise), toRupeesDouble(item.salePricePaise), toRupeesDouble(stockVal)
                        )
                    )
                )
                sr++
            }
            if (showGroupSubtotals) {
                val catQty = catItems.sumOf { it.currentStockQty }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(""),
                            PdfTableCell("Subtotal: $category (${catItems.size} SKUs)"),
                            PdfTableCell(""),
                            PdfTableCell("$catQty"),
                            PdfTableCell(""),
                            PdfTableCell(""),
                            PdfTableCell(fmtAmt(catVal))
                        ),
                        exportValues = listOf("", "Subtotal: $category", "", catQty, "", "", toRupeesDouble(catVal)),
                        style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                    )
                )
            }
        }

        val totQty = activeItems.sumOf { it.currentStockQty }
        val lowCount = activeItems.count { it.itemType == "PRODUCT" && it.currentStockQty <= it.minStockAlertQty }
        return ReportPdfDocumentSpec(
            reportId = "stock_summary",
            title = "Stock Summary Report",
            periodLabel = periodLabel,
            filtersApplied = "$filtersApplied • ${costingMethod.label}",
            kpiBoxes = listOf(
                ReportKpiBox("Total SKUs", "${activeItems.size}", "${activeItems.count { it.itemType == "PRODUCT" }} Products"),
                ReportKpiBox("Value at Cost", fmtRupee(computedTotalCostVal), costingMethod.label, valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Value at Sale", fmtRupee(computedTotalRetailVal)),
                ReportKpiBox("Low Stock", "$lowCount", "Expiring: ${metrics.expiringBatches.size}", valueColor = if (lowCount > 0) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell(""),
                PdfTableCell("TOTAL STOCK VALUE", bold = true),
                PdfTableCell(""),
                PdfTableCell("$totQty", bold = true),
                PdfTableCell(fmtAmt(computedTotalCostVal), bold = true),
                PdfTableCell(fmtAmt(computedTotalRetailVal), bold = true),
                PdfTableCell(fmtAmt(computedTotalCostVal), bold = true)
            ),
            footerExportValues = listOf("", "TOTAL STOCK VALUE", "", totQty, toRupeesDouble(computedTotalCostVal), toRupeesDouble(computedTotalRetailVal), toRupeesDouble(computedTotalCostVal)),
            emptyMessage = "No active inventory items found.",
            fileNameBase = "Stock-Summary"
        )
    }

    // -------------------------------------------------------------------------
    // 2. STOCK VALUATION (Weighted Average & FIFO Cost vs Retail & Margin)
    // -------------------------------------------------------------------------
    fun buildStockValuationSpec(
        items: List<ItemEntity>,
        metrics: RealTimeStockMetrics,
        periodLabel: String = "As on ${dateFmt.format(Date())}",
        stockCostLayers: List<StockCostLayerEntity> = emptyList(),
        costingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
        filtersApplied: String = "Products • Weighted Average & FIFO Valuation"
    ): ReportPdfDocumentSpec {
        val products = items.filter { !it.isDeleted && it.itemType != "SERVICE" }
        val columns = listOf(
            PdfTableColumn("Item Name", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Qty", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("Avg Rate", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Avg Value", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("FIFO Value", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Sale Value", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Est. Margin", 12f, PdfCellAlign.RIGHT)
        )

        var totQty = 0L
        var totAvgCost = 0L
        var totFifoCost = 0L
        var totSale = 0L

        val rows = products.map { item ->
            val q = item.currentStockQty.coerceAtLeast(0L)
            val avgV = StockValuationEngine.computeItemValuationPaise(item, stockCostLayers, StockCostingMethod.WEIGHTED_AVERAGE)
            val fifoV = StockValuationEngine.computeItemValuationPaise(item, stockCostLayers, StockCostingMethod.FIFO)
            val activeCostV = if (costingMethod == StockCostingMethod.FIFO) fifoV else avgV
            val saleV = q * item.salePricePaise.coerceAtLeast(0L)
            val margin = saleV - activeCostV

            totQty += q
            totAvgCost += avgV
            totFifoCost += fifoV
            totSale += saleV

            ReportDataRow(
                cells = listOf(
                    PdfTableCell(item.name, subText = item.warehouseName.ifBlank { "Main Godown" }, bold = true),
                    PdfTableCell(item.categoryName.ifBlank { "General" }),
                    PdfTableCell("$q ${item.primaryUnit}"),
                    PdfTableCell(fmtAmt(item.purchasePricePaise)),
                    PdfTableCell(fmtAmt(avgV), bold = costingMethod == StockCostingMethod.WEIGHTED_AVERAGE),
                    PdfTableCell(fmtAmt(fifoV), bold = costingMethod == StockCostingMethod.FIFO),
                    PdfTableCell(fmtAmt(saleV)),
                    PdfTableCell(fmtAmt(margin), bold = true, textColor = if (margin >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED)
                ),
                exportValues = listOf(
                    item.name,
                    item.categoryName.ifBlank { "General" },
                    q,
                    toRupeesDouble(item.purchasePricePaise),
                    toRupeesDouble(avgV),
                    toRupeesDouble(fifoV),
                    toRupeesDouble(saleV),
                    toRupeesDouble(margin)
                )
            )
        }

        val activeTotalCost = if (costingMethod == StockCostingMethod.FIFO) totFifoCost else totAvgCost
        val totMargin = totSale - activeTotalCost

        return ReportPdfDocumentSpec(
            reportId = "stock_valuation",
            title = "Stock Valuation Report (${costingMethod.label})",
            periodLabel = periodLabel,
            filtersApplied = "$filtersApplied • Method: ${costingMethod.label}",
            kpiBoxes = listOf(
                ReportKpiBox("Total Units", "$totQty", "${products.size} SKUs"),
                ReportKpiBox("Weighted Avg Value", fmtRupee(totAvgCost)),
                ReportKpiBox("FIFO Value", fmtRupee(totFifoCost)),
                ReportKpiBox("Est. Margin", fmtRupee(totMargin), "Sale: ${fmtRupee(totSale)}", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${products.size} SKUs", bold = true),
                PdfTableCell("$totQty", bold = true),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(totAvgCost), bold = true),
                PdfTableCell(fmtAmt(totFifoCost), bold = true),
                PdfTableCell(fmtAmt(totSale), bold = true),
                PdfTableCell(fmtAmt(totMargin), bold = true)
            ),
            footerExportValues = listOf(
                "TOTAL",
                "${products.size} SKUs",
                totQty,
                "",
                toRupeesDouble(totAvgCost),
                toRupeesDouble(totFifoCost),
                toRupeesDouble(totSale),
                toRupeesDouble(totMargin)
            ),
            emptyMessage = "No stock products to value.",
            fileNameBase = "Stock-Valuation"
        )
    }

    // -------------------------------------------------------------------------
    // 2B. DEAD STOCK REPORT (No Movement in N Days)
    // -------------------------------------------------------------------------
    fun buildDeadStockSpec(
        items: List<ItemEntity>,
        stockLedger: List<StockLedgerEntity>,
        noMovementDays: Int = 60,
        stockCostLayers: List<StockCostLayerEntity> = emptyList(),
        costingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
        periodLabel: String = "As on ${dateFmt.format(Date())}",
        filtersApplied: String = "No movement in $noMovementDays+ days",
        nowMs: Long = System.currentTimeMillis()
    ): ReportPdfDocumentSpec {
        val deadRows = StockValuationEngine.computeDeadStockItems(
            items = items,
            stockLedger = stockLedger,
            noMovementDays = noMovementDays,
            stockCostLayers = stockCostLayers,
            costingMethod = costingMethod,
            nowMs = nowMs
        )

        val columns = listOf(
            PdfTableColumn("Item Name", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Godown", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Stock Qty", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Last Moved", 12f, PdfCellAlign.CENTER),
            PdfTableColumn("Idle Days", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Tied-Up Value (₹)", 14f, PdfCellAlign.RIGHT)
        )

        var totQty = 0L
        var totValue = 0L
        val rows = deadRows.map { row ->
            val item = row.item
            totQty += item.currentStockQty
            totValue += row.stockValuePaise
            val lastMovedText = if (row.lastMovementDateMs > 0L) dateFmt.format(Date(row.lastMovementDateMs)) else "Opening"
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(item.name, subText = item.itemCode, bold = true),
                    PdfTableCell(item.categoryName.ifBlank { "General" }),
                    PdfTableCell(item.warehouseName.ifBlank { "Main Godown" }),
                    PdfTableCell("${item.currentStockQty} ${item.primaryUnit}"),
                    PdfTableCell(lastMovedText),
                    PdfTableCell("${row.daysWithoutMovement}d", bold = true, textColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                    PdfTableCell(fmtAmt(row.stockValuePaise), bold = true)
                ),
                exportValues = listOf(
                    item.name,
                    item.categoryName.ifBlank { "General" },
                    item.warehouseName.ifBlank { "Main Godown" },
                    item.currentStockQty,
                    lastMovedText,
                    row.daysWithoutMovement,
                    toRupeesDouble(row.stockValuePaise)
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "dead_stock",
            title = "Dead Stock Report ($noMovementDays+ Days Idle)",
            periodLabel = periodLabel,
            filtersApplied = "$filtersApplied • ${costingMethod.label}",
            kpiBoxes = listOf(
                ReportKpiBox("Dead SKUs", "${deadRows.size}", "Threshold: $noMovementDays days", valueColor = if (deadRows.isNotEmpty()) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Idle Units", "$totQty"),
                ReportKpiBox("Tied-Up Capital", fmtRupee(totValue), valueColor = if (totValue > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Valuation Basis", costingMethod.label)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL DEAD STOCK", bold = true),
                PdfTableCell("${deadRows.size} SKUs", bold = true),
                PdfTableCell(""),
                PdfTableCell("$totQty", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell(fmtAmt(totValue), bold = true)
            ),
            footerExportValues = listOf("TOTAL DEAD STOCK", "${deadRows.size} SKUs", "", totQty, "", "", toRupeesDouble(totValue)),
            emptyMessage = "No dead stock found — all active items moved within $noMovementDays days.",
            fileNameBase = "Dead-Stock"
        )
    }

    // -------------------------------------------------------------------------
    // 2C. EXPIRY REPORT (Batch Expiry Schedule & Value at Risk)
    // -------------------------------------------------------------------------
    fun buildExpiryReportSpec(
        batches: List<ItemBatchEntity>,
        items: List<ItemEntity>,
        horizonDays: Int = 90,
        periodLabel: String = "As on ${dateFmt.format(Date())}",
        filtersApplied: String = if (horizonDays > 0) "Expired & Expiring within $horizonDays days" else "All Expiry-Tracked Batches",
        nowMs: Long = System.currentTimeMillis()
    ): ReportPdfDocumentSpec {
        val expiryRows = StockValuationEngine.computeExpiryBatchRows(
            batches = batches,
            items = items,
            horizonDays = horizonDays,
            nowMs = nowMs
        )

        val columns = listOf(
            PdfTableColumn("Item Name", 25f, PdfCellAlign.LEFT),
            PdfTableColumn("Batch No.", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Expiry Date", 13f, PdfCellAlign.CENTER),
            PdfTableColumn("Days Left", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Status", 13f, PdfCellAlign.CENTER),
            PdfTableColumn("Qty", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Value at Risk (₹)", 15f, PdfCellAlign.RIGHT)
        )

        var totQty = 0L
        var totRisk = 0L
        val rows = expiryRows.map { row ->
            totQty += row.batch.availableQty
            totRisk += row.valueAtRiskPaise
            val expDateText = dateFmt.format(Date(row.batch.expiryDate))
            val statusColor = when {
                row.daysRemaining < 0 -> VanijyaPdfConstants.COLOR_ALERT_RED
                row.daysRemaining <= 30 -> VanijyaPdfConstants.COLOR_ALERT_RED
                else -> VanijyaPdfConstants.COLOR_TEXT_PRIMARY
            }
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(row.itemName, subText = row.categoryName, bold = true),
                    PdfTableCell(row.batch.batchNumber),
                    PdfTableCell(expDateText),
                    PdfTableCell(if (row.daysRemaining < 0) "${row.daysRemaining}d" else "+${row.daysRemaining}d", bold = true, textColor = statusColor),
                    PdfTableCell(row.statusLabel, bold = true, textColor = statusColor),
                    PdfTableCell("${row.batch.availableQty} ${row.unit}"),
                    PdfTableCell(fmtAmt(row.valueAtRiskPaise), bold = true)
                ),
                exportValues = listOf(
                    row.itemName,
                    row.batch.batchNumber,
                    expDateText,
                    row.daysRemaining,
                    row.statusLabel,
                    row.batch.availableQty,
                    toRupeesDouble(row.valueAtRiskPaise)
                )
            )
        }

        val expiredCount = expiryRows.count { it.daysRemaining < 0 }
        val expiring30Count = expiryRows.count { it.daysRemaining in 0..30 }

        return ReportPdfDocumentSpec(
            reportId = "expiry_report",
            title = "Batch Expiry Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Batches Listed", "${expiryRows.size}"),
                ReportKpiBox("Already Expired", "$expiredCount", valueColor = if (expiredCount > 0) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Expiring <=30d", "$expiring30Count", valueColor = if (expiring30Count > 0) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Value at Risk", fmtRupee(totRisk))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL AT RISK", bold = true),
                PdfTableCell("${expiryRows.size} Batches", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell("$totQty", bold = true),
                PdfTableCell(fmtAmt(totRisk), bold = true)
            ),
            footerExportValues = listOf("TOTAL AT RISK", "${expiryRows.size} Batches", "", "", "", totQty, toRupeesDouble(totRisk)),
            emptyMessage = "No batches matching the selected expiry window.",
            fileNameBase = "Expiry-Report"
        )
    }

    // -------------------------------------------------------------------------
    // 2D. ITEM-WISE PROFIT REPORT (Revenue vs COGS & Gross Margin %)
    // -------------------------------------------------------------------------
    fun buildItemWiseProfitSpec(
        transactions: List<TxnEntity>,
        txnLines: List<TxnLineEntity>,
        items: List<ItemEntity>,
        periodLabel: String = "This FY",
        filtersApplied: String = "Active Sales & Credit Notes"
    ): ReportPdfDocumentSpec {
        val profitRows = StockValuationEngine.computeItemWiseProfit(
            transactions = transactions,
            txnLines = txnLines,
            items = items
        )

        val columns = listOf(
            PdfTableColumn("Item Name", 25f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("Qty Sold", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Sales (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("COGS (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Gross Profit (₹)", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Margin %", 10f, PdfCellAlign.RIGHT)
        )

        var totQty = 0L
        var totRev = 0L
        var totCogs = 0L
        var totProfit = 0L

        val rows = profitRows.map { r ->
            totQty += r.qtySold
            totRev += r.salesRevenuePaise
            totCogs += r.cogsPaise
            totProfit += r.grossProfitPaise
            val marginPctStr = String.format(Locale.ENGLISH, "%.1f%%", r.marginBps / 100.0)
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(r.itemName, bold = true),
                    PdfTableCell(r.categoryName),
                    PdfTableCell("${r.qtySold} ${r.unit}"),
                    PdfTableCell(fmtAmt(r.salesRevenuePaise)),
                    PdfTableCell(fmtAmt(r.cogsPaise)),
                    PdfTableCell(
                        fmtAmt(r.grossProfitPaise),
                        bold = true,
                        textColor = if (r.grossProfitPaise >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED
                    ),
                    PdfTableCell(marginPctStr, bold = true)
                ),
                exportValues = listOf(
                    r.itemName,
                    r.categoryName,
                    r.qtySold,
                    toRupeesDouble(r.salesRevenuePaise),
                    toRupeesDouble(r.cogsPaise),
                    toRupeesDouble(r.grossProfitPaise),
                    r.marginBps / 100.0
                )
            )
        }

        val overallMarginPct = if (totRev > 0L) String.format(Locale.ENGLISH, "%.1f%%", (totProfit * 100.0) / totRev) else "0.0%"

        return ReportPdfDocumentSpec(
            reportId = "item_wise_profit",
            title = "Item-wise Profit Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("SKUs Sold", "${profitRows.size}", "$totQty Units"),
                ReportKpiBox("Sales Revenue", fmtRupee(totRev)),
                ReportKpiBox("Cost of Goods", fmtRupee(totCogs)),
                ReportKpiBox("Gross Profit", fmtRupee(totProfit), "Margin: $overallMarginPct", valueColor = if (totProfit >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${profitRows.size} SKUs", bold = true),
                PdfTableCell("$totQty", bold = true),
                PdfTableCell(fmtAmt(totRev), bold = true),
                PdfTableCell(fmtAmt(totCogs), bold = true),
                PdfTableCell(fmtAmt(totProfit), bold = true),
                PdfTableCell(overallMarginPct, bold = true)
            ),
            footerExportValues = listOf(
                "TOTAL",
                "${profitRows.size} SKUs",
                totQty,
                toRupeesDouble(totRev),
                toRupeesDouble(totCogs),
                toRupeesDouble(totProfit),
                if (totRev > 0L) (totProfit * 100.0) / totRev else 0.0
            ),
            emptyMessage = "No invoiced item sales recorded in the selected period.",
            fileNameBase = "Item-Wise-Profit"
        )
    }

    // -------------------------------------------------------------------------
    // 3. LOW STOCK REPORT
    // -------------------------------------------------------------------------
    fun buildLowStockSpec(
        items: List<ItemEntity>,
        periodLabel: String = "As on ${dateFmt.format(Date())}"
    ): ReportPdfDocumentSpec {
        val lowItems = items.filter {
            !it.isDeleted && it.itemType != "SERVICE" && it.currentStockQty <= it.minStockAlertQty
        }.sortedBy { it.currentStockQty - it.minStockAlertQty }

        val columns = listOf(
            PdfTableColumn("Item Name", 28f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Current Qty", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Min Alert", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Shortfall", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Est. Reorder Cost (₹)", 22f, PdfCellAlign.RIGHT)
        )

        var totShort = 0L
        var totReorderCost = 0L
        val rows = lowItems.map { item ->
            val short = (item.minStockAlertQty - item.currentStockQty).coerceAtLeast(1L)
            val cost = short * item.purchasePricePaise
            totShort += short
            totReorderCost += cost
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(item.name, subText = item.itemCode, bold = true),
                    PdfTableCell(item.categoryName.ifBlank { "General" }),
                    PdfTableCell("${item.currentStockQty} ${item.primaryUnit}", textColor = VanijyaPdfConstants.COLOR_ALERT_RED, bold = true),
                    PdfTableCell("${item.minStockAlertQty} ${item.primaryUnit}"),
                    PdfTableCell("$short ${item.primaryUnit}", bold = true),
                    PdfTableCell(fmtAmt(cost), bold = true)
                ),
                exportValues = listOf(item.name, item.categoryName, item.currentStockQty, item.minStockAlertQty, short, toRupeesDouble(cost))
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "low_stock",
            title = "Low Stock & Reorder Report",
            periodLabel = periodLabel,
            filtersApplied = "Items at or below minimum stock alert",
            kpiBoxes = listOf(
                ReportKpiBox("Low Stock SKUs", "${lowItems.size}", valueColor = if (lowItems.isNotEmpty()) VanijyaPdfConstants.COLOR_ALERT_RED else VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Out of Stock", "${lowItems.count { it.currentStockQty <= 0L }}"),
                ReportKpiBox("Total Shortfall Units", "$totShort"),
                ReportKpiBox("Est. Reorder Cost", fmtRupee(totReorderCost))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${lowItems.size} SKUs", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell("$totShort", bold = true),
                PdfTableCell(fmtAmt(totReorderCost), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${lowItems.size} SKUs", "", "", totShort, toRupeesDouble(totReorderCost)),
            emptyMessage = "All items are comfortably above minimum stock levels.",
            fileNameBase = "Low-Stock-Report"
        )
    }

    // -------------------------------------------------------------------------
    // 4. ITEM MOVEMENT LEDGER
    // -------------------------------------------------------------------------
    fun buildItemMovementLedgerSpec(
        movements: List<StockLedgerEntity>,
        periodLabel: String,
        filtersApplied: String = "All Items • All Warehouses"
    ): ReportPdfDocumentSpec {
        val sorted = movements.filter { !it.isDeleted }.sortedBy { it.movementDate }
        val totalIn = sorted.filter { it.qtyDelta > 0L }.sumOf { it.qtyDelta }
        val totalOut = sorted.filter { it.qtyDelta < 0L }.sumOf { abs(it.qtyDelta) }

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Item Name", 22f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher / Type", 18f, PdfCellAlign.LEFT),
            PdfTableColumn("Godown", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("In (+)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Out (-)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Closing Qty", 15f, PdfCellAlign.RIGHT)
        )

        val rows = sorted.map { m ->
            val dStr = dateFmt.format(Date(m.movementDate))
            val inQty = if (m.qtyDelta > 0L) m.qtyDelta else 0L
            val outQty = if (m.qtyDelta < 0L) abs(m.qtyDelta) else 0L
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(m.itemName.ifBlank { m.itemId }, bold = true),
                    PdfTableCell(m.voucherNumber.ifBlank { "-" }, subText = m.movementType.replace('_', ' ')),
                    PdfTableCell(m.warehouseName.ifBlank { "Main Godown" }),
                    PdfTableCell(if (inQty > 0L) "+$inQty" else "-", textColor = if (inQty > 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else null),
                    PdfTableCell(if (outQty > 0L) "-$outQty" else "-", textColor = if (outQty > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else null),
                    PdfTableCell("${m.closingQty}", bold = true)
                ),
                exportValues = listOf(dStr, m.itemName.ifBlank { m.itemId }, "${m.voucherNumber} (${m.movementType})", m.warehouseName, inQty, outQty, m.closingQty)
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "item_movement_ledger",
            title = "Item Movement Ledger",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Movements", "${sorted.size}"),
                ReportKpiBox("Total Inward (+)", "$totalIn", valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Outward (-)", "$totalOut", valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Net Change", "${totalIn - totalOut}")
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${sorted.size} entries", bold = true),
                PdfTableCell(""),
                PdfTableCell(""),
                PdfTableCell("+$totalIn", bold = true),
                PdfTableCell("-$totalOut", bold = true),
                PdfTableCell("Net: ${totalIn - totalOut}", bold = true)
            ),
            footerExportValues = listOf("TOTAL", "${sorted.size} entries", "", "", totalIn, totalOut, totalIn - totalOut),
            emptyMessage = "No stock ledger movements recorded for $periodLabel.",
            fileNameBase = "Item-Movement-Ledger"
        )
    }

    // -------------------------------------------------------------------------
    // 5. ITEM PRICE LIST & PHOTO CATALOGUE (Visual Grid + Matching Spreadsheet Spec)
    // -------------------------------------------------------------------------
    fun buildItemPriceListSpec(
        items: List<ItemEntity>,
        periodLabel: String = "Effective ${dateFmt.format(Date())}"
    ): ReportPdfDocumentSpec {
        val active = items.filter { !it.isDeleted }.sortedBy { it.name }
        val columns = listOf(
            PdfTableColumn("Item Name", 26f, PdfCellAlign.LEFT),
            PdfTableColumn("SKU", 11f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 13f, PdfCellAlign.LEFT),
            PdfTableColumn("HSN", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("GST %", 8f, PdfCellAlign.RIGHT),
            PdfTableColumn("MRP (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Wholesale (₹)", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Sale Price (₹)", 11f, PdfCellAlign.RIGHT)
        )
        val rows = active.map { item ->
            val gstLabel = "%.1f%%".format(Locale.US, item.taxRateBps / 100.0)
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(item.name, bold = true),
                    PdfTableCell(item.itemCode.ifBlank { "-" }),
                    PdfTableCell(item.categoryName.ifBlank { "General" }),
                    PdfTableCell(item.hsnSacCode.ifBlank { "-" }),
                    PdfTableCell(gstLabel),
                    PdfTableCell(fmtAmt(item.mrpPaise)),
                    PdfTableCell(fmtAmt(item.wholesalePricePaise)),
                    PdfTableCell(fmtAmt(item.salePricePaise), bold = true)
                ),
                exportValues = listOf(item.name, item.itemCode, item.categoryName, item.hsnSacCode, item.taxRateBps / 100.0, toRupeesDouble(item.mrpPaise), toRupeesDouble(item.wholesalePricePaise), toRupeesDouble(item.salePricePaise))
            )
        }
        return ReportPdfDocumentSpec(
            reportId = "item_price_catalogue",
            title = "Item Price List & Catalogue",
            periodLabel = periodLabel,
            filtersApplied = "${active.size} Active Catalogue Items",
            kpiBoxes = listOf(
                ReportKpiBox("Catalogue Items", "${active.size}"),
                ReportKpiBox("Categories", "${active.map { it.categoryName }.distinct().size}"),
                ReportKpiBox("Lowest Price", fmtRupee(active.minOfOrNull { it.salePricePaise } ?: 0L)),
                ReportKpiBox("Highest Price", fmtRupee(active.maxOfOrNull { it.salePricePaise } ?: 0L))
            ),
            columns = columns,
            rows = rows,
            emptyMessage = "No items in catalogue.",
            fileNameBase = "Item-Price-Catalogue"
        )
    }

    /**
     * Renders the visual **Item Price List & Photo Catalogue** PDF with product photos in a 3-column
     * card grid (gracefully showing a crisp monogram badge when an item has no photo attached).
     */
    fun generateItemCataloguePdf(
        context: Context,
        company: CompanyEntity?,
        items: List<ItemEntity>,
        periodLabel: String = "Effective ${dateFmt.format(Date())}",
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        outputFileOverride: File? = null
    ): GeneratedPdfResult {
        val startNs = System.nanoTime()
        val active = items.filter { !it.isDeleted }.sortedBy { it.name }
        val firmName = company?.businessName?.ifBlank { "Vanijya Business" } ?: "Vanijya Business"
        val builder = VanijyaPdfDocumentBuilder(
            context = context,
            accentColor = printSettings.effectiveAccentColor(),
            showVanijyaFooter = printSettings.showVanijyaFooter,
            footerLeftText = firmName,
            fontScale = printSettings.fontSize.scale,
            blackAndWhite = printSettings.blackAndWhitePrint
        )
        val logoBitmap = if (printSettings.showLogo) {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, company?.logoUri.orEmpty(), 320)
        } else null
        val loadedBitmaps = ArrayList<Bitmap>()

        try {
            VanijyaReportPdfEngine.drawReportHeaderAndMeta(
                builder = builder,
                company = company,
                logoBitmap = logoBitmap,
                reportTitle = "Item Price List & Catalogue",
                periodLabel = periodLabel,
                filtersApplied = "${active.size} Items • Visual Product Grid",
                generatedAtMs = System.currentTimeMillis(),
                logoSize = printSettings.logoSize
            )
            VanijyaReportPdfEngine.drawSummaryStrip(
                builder = builder,
                boxes = listOf(
                    ReportKpiBox("Total Products", "${active.size}"),
                    ReportKpiBox("Categories", "${active.map { it.categoryName.ifBlank { "General" } }.distinct().size}"),
                    ReportKpiBox("Price Range", "${fmtRupee(active.minOfOrNull { it.salePricePaise } ?: 0L)} – ${fmtRupee(active.maxOfOrNull { it.salePricePaise } ?: 0L)}")
                )
            )

            if (active.isEmpty()) {
                builder.drawBorderedSection(heightPt = 42f, fillColor = VanijyaPdfConstants.COLOR_ZEBRA_ROW) { topY, leftX, widthPt, _ ->
                    builder.drawTextInBox("No catalogue items available to display.", leftX + 10f, topY + 14f, widthPt - 20f, 8.5f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY, align = PdfCellAlign.CENTER)
                }
            } else {
                val cols = 3
                val gap = 8f
                val cardW = (builder.contentWidth - gap * (cols - 1)) / cols
                val cardH = 148f
                val imgH = 74f
                val accentTint = if (builder.blackAndWhite) VanijyaPdfConstants.COLOR_ZEBRA_ROW else VanijyaReportPdfEngine.tintColor(builder.effectiveAccentColor, 0.08f)

                val chunkedRows = active.chunked(cols)
                chunkedRows.forEach { rowItems ->
                    builder.ensureSpace(cardH + 6f)
                    val rowTop = builder.cursorY
                    rowItems.forEachIndexed { colIdx, item ->
                        val cx = builder.marginLeft + colIdx * (cardW + gap)
                        val itemBmp = item.imageUri.takeIf { it.isNotBlank() }?.let { uri ->
                            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, uri, 220)?.also { loadedBitmaps.add(it) }
                        }
                        val initials = item.name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "IT" }

                        builder.addDrawCommand { canvas ->
                            val cardRect = RectF(cx, rowTop, cx + cardW, rowTop + cardH)
                            val imgRect = RectF(cx + 4f, rowTop + 4f, cx + cardW - 4f, rowTop + 4f + imgH)
                            val imgBgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentTint; style = Paint.Style.FILL }
                            canvas.drawRoundRect(imgRect, 4f, 4f, imgBgP)

                            if (itemBmp != null && !itemBmp.isRecycled) {
                                canvas.drawBitmap(itemBmp, null, imgRect, Paint(Paint.FILTER_BITMAP_FLAG))
                            } else {
                                val monoP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = builder.effectiveAccentColor
                                    textSize = 20f
                                    typeface = builder.fonts.latinBold
                                    textAlign = Paint.Align.CENTER
                                }
                                canvas.drawText(initials, imgRect.centerX(), imgRect.centerY() + 7f, monoP)
                            }
                            canvas.drawRoundRect(cardRect, 5f, 5f, builder.borderPaint)
                        }

                        val txtW = cardW - 12f
                        var ty = rowTop + imgH + 8f
                        builder.drawTextInBox(item.name.take(38), cx + 6f, ty, txtW, 7.8f, VanijyaPdfConstants.COLOR_TEXT_PRIMARY, bold = true)
                        ty += 22f
                        val meta = buildString {
                            if (item.itemCode.isNotBlank()) append("SKU: ${item.itemCode}  ")
                            if (item.hsnSacCode.isNotBlank()) append("HSN: ${item.hsnSacCode}")
                        }.ifBlank { item.categoryName.ifBlank { "General" } }
                        builder.drawTextInBox(meta.take(30), cx + 6f, ty, txtW, 6.4f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                        ty += 11f
                        builder.drawTextInBox(
                            "${fmtRupee(item.salePricePaise)} / ${item.primaryUnit}",
                            cx + 6f, ty, txtW, 9.2f, builder.effectiveAccentColor, bold = true
                        )
                        ty += 13f
                        val gstTxt = "GST ${"%.0f".format(Locale.US, item.taxRateBps / 100.0)}%" +
                            if (item.mrpPaise > 0L) "  •  MRP ${fmtRupee(item.mrpPaise)}" else ""
                        builder.drawTextInBox(gstTxt, cx + 6f, ty, txtW, 6.3f, VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                    }
                    builder.advanceY(cardH + 8f)
                }
            }

            val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, "Item-Price-Catalogue.pdf")
            val result = builder.writeToFile(outFile)
            return result.copy(generationTimeMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L))
        } finally {
            logoBitmap?.takeIf { !it.isRecycled }?.recycle()
            loadedBitmaps.forEach { if (!it.isRecycled) it.recycle() }
        }
    }

    // -------------------------------------------------------------------------
    // 6 & 7. CASH BOOK & BANK STATEMENT
    // -------------------------------------------------------------------------
    fun buildCashOrBankBookSpec(
        payments: List<PaymentEntity>,
        isBank: Boolean,
        openingBalancePaise: Long,
        periodLabel: String,
        accountLabel: String = if (isBank) "Primary Business Bank Account" else "Cash in Hand"
    ): ReportPdfDocumentSpec {
        val filtered = payments.filter { p ->
            if (p.isDeleted) return@filter false
            val isCashMode = p.primaryMode.equals("CASH", ignoreCase = true)
            if (isBank) !isCashMode else isCashMode
        }.sortedBy { it.paymentDate }

        var running = openingBalancePaise
        var totIn = 0L
        var totOut = 0L

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher / Ref", 17f, PdfCellAlign.LEFT),
            PdfTableColumn("Party / Particulars", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Mode", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("Receipt (+)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Payment (-)", 12f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance (₹)", 13f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        rows.add(
            ReportDataRow(
                cells = listOf(
                    PdfTableCell("-"), PdfTableCell("OPENING"), PdfTableCell("Opening Balance B/F"),
                    PdfTableCell("-"), PdfTableCell("-"), PdfTableCell("-"), PdfTableCell(fmtAmt(running), bold = true)
                ),
                exportValues = listOf("-", "OPENING", "Opening Balance B/F", "-", 0.0, 0.0, toRupeesDouble(running)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.GROUP_HEADER, forceBold = true)
            )
        )

        filtered.forEach { p ->
            val dStr = dateFmt.format(Date(p.paymentDate))
            val isReceipt = p.paymentType.equals(SalesDocTypes.PAYMENT_IN, ignoreCase = true)
            val inAmt = if (isReceipt) p.totalAmountPaise else 0L
            val outAmt = if (!isReceipt) p.totalAmountPaise else 0L
            totIn += inAmt
            totOut += outAmt
            running += (inAmt - outAmt)
            rows.add(
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dStr),
                        PdfTableCell(p.paymentNumber, subText = p.referenceNo, bold = true),
                        PdfTableCell(p.partyName.ifBlank { "Counter Party" }, subText = p.notes),
                        PdfTableCell(p.primaryMode),
                        PdfTableCell(if (inAmt > 0L) fmtAmt(inAmt) else "-", textColor = if (inAmt > 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else null),
                        PdfTableCell(if (outAmt > 0L) fmtAmt(outAmt) else "-", textColor = if (outAmt > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else null),
                        PdfTableCell(fmtAmt(running), bold = true)
                    ),
                    exportValues = listOf(dStr, p.paymentNumber, p.partyName, p.primaryMode, toRupeesDouble(inAmt), toRupeesDouble(outAmt), toRupeesDouble(running))
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = if (isBank) "bank_statement" else "cash_book",
            title = if (isBank) "Bank Statement" else "Cash Book",
            periodLabel = periodLabel,
            filtersApplied = accountLabel,
            kpiBoxes = listOf(
                ReportKpiBox("Opening Balance", fmtRupee(openingBalancePaise)),
                ReportKpiBox("Total Receipts (+)", fmtRupee(totIn), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Payments (-)", fmtRupee(totOut), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Closing Balance", fmtRupee(running))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("CLOSING", bold = true),
                PdfTableCell("${filtered.size} entries", bold = true),
                PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totIn), bold = true),
                PdfTableCell(fmtAmt(totOut), bold = true),
                PdfTableCell(fmtAmt(running), bold = true)
            ),
            footerExportValues = listOf("CLOSING", "${filtered.size} entries", "", "", toRupeesDouble(totIn), toRupeesDouble(totOut), toRupeesDouble(running)),
            emptyMessage = "No ${if (isBank) "bank" else "cash"} transactions recorded for $periodLabel.",
            fileNameBase = if (isBank) "Bank-Statement" else "Cash-Book"
        )
    }

    // -------------------------------------------------------------------------
    // 8. EXPENSE REPORT (with Horizontal Expense Split Chart & Category Subtotals)
    // -------------------------------------------------------------------------
    fun buildExpenseReportSpec(
        expenses: List<ExpenseReportRowInput>,
        periodLabel: String,
        filtersApplied: String = "All Expense Categories"
    ): ReportPdfDocumentSpec {
        val grouped = expenses.groupBy { it.category.ifBlank { "General Expense" } }
            .entries.sortedByDescending { e -> e.value.sumOf { it.amountPaise } }

        val totalAmount = expenses.sumOf { it.amountPaise }
        val totalGst = expenses.sumOf { it.gstPaise }

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Voucher No", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 18f, PdfCellAlign.LEFT),
            PdfTableColumn("Description", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Mode", 10f, PdfCellAlign.CENTER),
            PdfTableColumn("GST (₹)", 10f, PdfCellAlign.RIGHT),
            PdfTableColumn("Amount (₹)", 12f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        val showCatSub = grouped.size > 1
        grouped.forEach { (cat, list) ->
            list.sortedBy { it.dateMs }.forEach { ex ->
                val dStr = dateFmt.format(Date(ex.dateMs))
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(dStr),
                            PdfTableCell(ex.voucherNo, bold = true),
                            PdfTableCell(cat),
                            PdfTableCell(ex.description.ifBlank { "-" }),
                            PdfTableCell(ex.paymentMode),
                            PdfTableCell(fmtAmt(ex.gstPaise)),
                            PdfTableCell(fmtAmt(ex.amountPaise), bold = true)
                        ),
                        exportValues = listOf(dStr, ex.voucherNo, cat, ex.description, ex.paymentMode, toRupeesDouble(ex.gstPaise), toRupeesDouble(ex.amountPaise))
                    )
                )
            }
            if (showCatSub) {
                val cGst = list.sumOf { it.gstPaise }
                val cAmt = list.sumOf { it.amountPaise }
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell("Subtotal"), PdfTableCell("${list.size}"), PdfTableCell(cat),
                            PdfTableCell(""), PdfTableCell(""), PdfTableCell(fmtAmt(cGst)), PdfTableCell(fmtAmt(cAmt))
                        ),
                        exportValues = listOf("Subtotal", list.size, cat, "", "", toRupeesDouble(cGst), toRupeesDouble(cAmt)),
                        style = PdfTableRowStyle(kind = PdfTableRowKind.SUBTOTAL, forceBold = true)
                    )
                )
            }
        }

        return ReportPdfDocumentSpec(
            reportId = "expense_report",
            title = "Expense Report",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Total Expenses", fmtRupee(totalAmount), "${expenses.size} vouchers", valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("GST Input on Exp.", fmtRupee(totalGst)),
                ReportKpiBox("Categories", "${grouped.size}"),
                ReportKpiBox("Top Category", grouped.firstOrNull()?.key ?: "-")
            ),
            chart = if (grouped.isNotEmpty()) {
                ReportChartSpec.HorizontalSplitChart(
                    title = "Expense Split by Category",
                    slices = grouped.map { it.key to it.value.sumOf { e -> e.amountPaise } }
                )
            } else null,
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${expenses.size}", bold = true),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totalGst), bold = true),
                PdfTableCell(fmtAmt(totalAmount), bold = true)
            ),
            footerExportValues = listOf("TOTAL", expenses.size, "", "", "", toRupeesDouble(totalGst), toRupeesDouble(totalAmount)),
            emptyMessage = "No business expenses recorded for $periodLabel.",
            fileNameBase = "Expense-Report"
        )
    }

    // -------------------------------------------------------------------------
    // 9. PROFIT AND LOSS STATEMENT (with P&L Grouped Bars Chart)
    // -------------------------------------------------------------------------
    fun buildProfitAndLossSpec(
        transactions: List<TxnEntity>,
        expenses: List<ExpenseReportRowInput>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val active = transactions.filter { !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) }
        val salesRevenue = active.filter { SalesDocTypes.segmentForDocType(it.docType) == "Sales" }.sumOf { it.taxableSubtotalPaise }
        val salesReturns = active.filter { it.docType == SalesDocTypes.CREDIT_NOTE }.sumOf { it.taxableSubtotalPaise }
        val netRevenue = salesRevenue - salesReturns
        val purchases = active.filter { SalesDocTypes.segmentForDocType(it.docType) == "Purchases" }.sumOf { it.taxableSubtotalPaise }
        val cogs = active.filter { SalesDocTypes.segmentForDocType(it.docType) == "Sales" }.sumOf { it.totalCostPaise }.takeIf { it > 0L } ?: purchases
        val grossProfit = netRevenue - cogs
        val indirectExp = expenses.sumOf { it.amountPaise }
        val netProfit = grossProfit - indirectExp

        val columns = listOf(
            PdfTableColumn("Particulars / Account Head", 52f, PdfCellAlign.LEFT),
            PdfTableColumn("Group", 24f, PdfCellAlign.LEFT),
            PdfTableColumn("Amount (₹)", 24f, PdfCellAlign.RIGHT)
        )

        val rows = listOf(
            ReportDataRow(listOf(PdfTableCell("TRADING ACCOUNT"), PdfTableCell("Section"), PdfTableCell("")), listOf("TRADING ACCOUNT", "Section", ""), PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("Sales Revenue (Taxable)"), PdfTableCell("Direct Income"), PdfTableCell(fmtAmt(salesRevenue))), listOf("Sales Revenue (Taxable)", "Direct Income", toRupeesDouble(salesRevenue))),
            ReportDataRow(listOf(PdfTableCell("Less: Sales Returns / Credit Notes"), PdfTableCell("Direct Income"), PdfTableCell("-${fmtAmt(salesReturns)}")), listOf("Less: Sales Returns / Credit Notes", "Direct Income", -toRupeesDouble(salesReturns))),
            ReportDataRow(listOf(PdfTableCell("Net Sales Revenue"), PdfTableCell("Subtotal"), PdfTableCell(fmtAmt(netRevenue))), listOf("Net Sales Revenue", "Subtotal", toRupeesDouble(netRevenue)), PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("Less: Cost of Goods Sold (COGS / Purchases)"), PdfTableCell("Direct Expense"), PdfTableCell(fmtAmt(cogs))), listOf("Cost of Goods Sold", "Direct Expense", toRupeesDouble(cogs))),
            ReportDataRow(listOf(PdfTableCell("Gross Profit"), PdfTableCell("Subtotal"), PdfTableCell(fmtAmt(grossProfit), textColor = if (grossProfit >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED)), listOf("Gross Profit", "Subtotal", toRupeesDouble(grossProfit)), PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("INDIRECT EXPENSES"), PdfTableCell("Section"), PdfTableCell("")), listOf("INDIRECT EXPENSES", "Section", ""), PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("Operating & Indirect Business Expenses"), PdfTableCell("Indirect Expense"), PdfTableCell(fmtAmt(indirectExp))), listOf("Operating & Indirect Business Expenses", "Indirect Expense", toRupeesDouble(indirectExp)))
        )

        return ReportPdfDocumentSpec(
            reportId = "pnl",
            title = "Profit & Loss Statement",
            periodLabel = periodLabel,
            filtersApplied = "Accrual Basis • Saved Ledger Values",
            kpiBoxes = listOf(
                ReportKpiBox("Net Revenue", fmtRupee(netRevenue)),
                ReportKpiBox("COGS / Direct", fmtRupee(cogs)),
                ReportKpiBox("Gross Profit", fmtRupee(grossProfit), valueColor = if (grossProfit >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Net Profit", fmtRupee(netProfit), valueColor = if (netProfit >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            chart = ReportChartSpec.GroupedBarChart(
                title = "Profit & Loss Overview",
                categories = listOf("Trading", "Operating"),
                seriesAName = "Income / Gross",
                seriesAPaise = listOf(netRevenue, grossProfit.coerceAtLeast(0L)),
                seriesBName = "Cost / Expense",
                seriesBPaise = listOf(cogs, indirectExp)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("NET PROFIT / (LOSS)", bold = true),
                PdfTableCell(if (netProfit >= 0L) "Surplus" else "Deficit", bold = true),
                PdfTableCell(fmtAmt(netProfit), bold = true, textColor = if (netProfit >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED)
            ),
            footerExportValues = listOf("NET PROFIT / (LOSS)", if (netProfit >= 0L) "Surplus" else "Deficit", toRupeesDouble(netProfit)),
            fileNameBase = "Profit-And-Loss"
        )
    }

    // -------------------------------------------------------------------------
    // 10. BALANCE SHEET
    // -------------------------------------------------------------------------
    fun buildBalanceSheetSpec(
        parties: List<PartyEntity>,
        metrics: RealTimeStockMetrics,
        cashBalancePaise: Long,
        bankBalancePaise: Long,
        netProfitPaise: Long,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val activeParties = parties.filter { !it.isDeleted }
        val receivables = activeParties.filter { it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise }
        val payables = activeParties.filter { it.currentBalancePaise < 0L }.sumOf { abs(it.currentBalancePaise) }
        val closingStock = metrics.totalStockValue.paise
        val totalAssets = cashBalancePaise + bankBalancePaise + receivables + closingStock
        val ownerCapital = (totalAssets - payables - netProfitPaise).coerceAtLeast(0L)
        val totalLiabEquity = payables + ownerCapital + netProfitPaise

        val columns = listOf(
            PdfTableColumn("Side", 18f, PdfCellAlign.LEFT),
            PdfTableColumn("Account Group / Particulars", 54f, PdfCellAlign.LEFT),
            PdfTableColumn("Amount (₹)", 28f, PdfCellAlign.RIGHT)
        )
        val rows = listOf(
            ReportDataRow(listOf(PdfTableCell("ASSETS"), PdfTableCell("Current Assets"), PdfTableCell("")), listOf("ASSETS", "Current Assets", ""), PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("Asset"), PdfTableCell("Cash in Hand"), PdfTableCell(fmtAmt(cashBalancePaise))), listOf("Asset", "Cash in Hand", toRupeesDouble(cashBalancePaise))),
            ReportDataRow(listOf(PdfTableCell("Asset"), PdfTableCell("Bank Accounts"), PdfTableCell(fmtAmt(bankBalancePaise))), listOf("Asset", "Bank Accounts", toRupeesDouble(bankBalancePaise))),
            ReportDataRow(listOf(PdfTableCell("Asset"), PdfTableCell("Sundry Debtors (Receivables)"), PdfTableCell(fmtAmt(receivables))), listOf("Asset", "Sundry Debtors (Receivables)", toRupeesDouble(receivables))),
            ReportDataRow(listOf(PdfTableCell("Asset"), PdfTableCell("Closing Stock Inventory (at Cost)"), PdfTableCell(fmtAmt(closingStock))), listOf("Asset", "Closing Stock Inventory (at Cost)", toRupeesDouble(closingStock))),
            ReportDataRow(listOf(PdfTableCell("Subtotal"), PdfTableCell("Total Assets"), PdfTableCell(fmtAmt(totalAssets))), listOf("Subtotal", "Total Assets", toRupeesDouble(totalAssets)), PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("LIABILITIES"), PdfTableCell("Liabilities & Capital"), PdfTableCell("")), listOf("LIABILITIES", "Liabilities & Capital", ""), PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("Liability"), PdfTableCell("Sundry Creditors (Payables)"), PdfTableCell(fmtAmt(payables))), listOf("Liability", "Sundry Creditors (Payables)", toRupeesDouble(payables))),
            ReportDataRow(listOf(PdfTableCell("Equity"), PdfTableCell("Capital Account (Balancing)"), PdfTableCell(fmtAmt(ownerCapital))), listOf("Equity", "Capital Account", toRupeesDouble(ownerCapital))),
            ReportDataRow(listOf(PdfTableCell("Equity"), PdfTableCell("Current Period Net Profit / (Loss)"), PdfTableCell(fmtAmt(netProfitPaise))), listOf("Equity", "Current Period Net Profit", toRupeesDouble(netProfitPaise)))
        )

        return ReportPdfDocumentSpec(
            reportId = "balancesheet",
            title = "Balance Sheet",
            periodLabel = periodLabel,
            filtersApplied = "Assets = Liabilities + Equity",
            kpiBoxes = listOf(
                ReportKpiBox("Total Assets", fmtRupee(totalAssets)),
                ReportKpiBox("Receivables", fmtRupee(receivables), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Payables", fmtRupee(payables), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Closing Stock", fmtRupee(closingStock))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("Total Liabilities & Equity", bold = true),
                PdfTableCell(fmtAmt(totalLiabEquity), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "Total Liabilities & Equity", toRupeesDouble(totalLiabEquity)),
            fileNameBase = "Balance-Sheet"
        )
    }

    // -------------------------------------------------------------------------
    // 11. TRIAL BALANCE
    // -------------------------------------------------------------------------
    fun buildTrialBalanceSpec(
        transactions: List<TxnEntity>,
        parties: List<PartyEntity>,
        metrics: RealTimeStockMetrics,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val activeTxns = transactions.filter { !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) }
        val sales = activeTxns.filter { SalesDocTypes.segmentForDocType(it.docType) == "Sales" }.sumOf { it.taxableSubtotalPaise }
        val purchases = activeTxns.filter { SalesDocTypes.segmentForDocType(it.docType) == "Purchases" }.sumOf { it.taxableSubtotalPaise }
        val outputGst = activeTxns.filter { SalesDocTypes.segmentForDocType(it.docType) == "Sales" }.sumOf { it.totalTaxPaise }
        val inputGst = activeTxns.filter { SalesDocTypes.segmentForDocType(it.docType) == "Purchases" }.sumOf { it.totalTaxPaise }
        val debtors = parties.filter { !it.isDeleted && it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise }
        val creditors = parties.filter { !it.isDeleted && it.currentBalancePaise < 0L }.sumOf { abs(it.currentBalancePaise) }
        val stock = metrics.totalStockValue.paise

        val rawAccounts = mutableListOf(
            Triple("Sundry Debtors (Receivables)", debtors, 0L),
            Triple("Sundry Creditors (Payables)", 0L, creditors),
            Triple("Closing Stock Inventory", stock, 0L),
            Triple("Sales Account (Output)", 0L, sales),
            Triple("Purchases Account", purchases, 0L),
            Triple("Output GST Payable", 0L, outputGst),
            Triple("Input GST Credit (ITC)", inputGst, 0L)
        )
        val rawDr = rawAccounts.sumOf { it.second }
        val rawCr = rawAccounts.sumOf { it.third }
        if (rawDr > rawCr) {
            rawAccounts.add(Triple("Capital / Cash Contra Balance", 0L, rawDr - rawCr))
        } else if (rawCr > rawDr) {
            rawAccounts.add(Triple("Cash & Bank Balances", rawCr - rawDr, 0L))
        }

        val totDr = rawAccounts.sumOf { it.second }
        val totCr = rawAccounts.sumOf { it.third }

        val columns = listOf(
            PdfTableColumn("Ledger Account", 52f, PdfCellAlign.LEFT),
            PdfTableColumn("Debit (₹)", 24f, PdfCellAlign.RIGHT),
            PdfTableColumn("Credit (₹)", 24f, PdfCellAlign.RIGHT)
        )
        val rows = rawAccounts.map { (name, dr, cr) ->
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(name, bold = true),
                    PdfTableCell(if (dr > 0L) fmtAmt(dr) else "-"),
                    PdfTableCell(if (cr > 0L) fmtAmt(cr) else "-")
                ),
                exportValues = listOf(name, toRupeesDouble(dr), toRupeesDouble(cr))
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "trial_balance",
            title = "Trial Balance",
            periodLabel = periodLabel,
            filtersApplied = "All General Ledger Groups",
            kpiBoxes = listOf(
                ReportKpiBox("Total Debits", fmtRupee(totDr)),
                ReportKpiBox("Total Credits", fmtRupee(totCr)),
                ReportKpiBox("Difference", fmtRupee(abs(totDr - totCr)), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN)
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL TRIAL BALANCE", bold = true),
                PdfTableCell(fmtAmt(totDr), bold = true),
                PdfTableCell(fmtAmt(totCr), bold = true)
            ),
            footerExportValues = listOf("TOTAL TRIAL BALANCE", toRupeesDouble(totDr), toRupeesDouble(totCr)),
            fileNameBase = "Trial-Balance"
        )
    }

    // -------------------------------------------------------------------------
    // 12. CASH FLOW STATEMENT
    // -------------------------------------------------------------------------
    fun buildCashFlowSpec(
        payments: List<PaymentEntity>,
        expenses: List<ExpenseReportRowInput>,
        openingCashAndBankPaise: Long,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val activePay = payments.filter { !it.isDeleted }
        val customerCollections = activePay.filter { it.paymentType.equals(SalesDocTypes.PAYMENT_IN, ignoreCase = true) }.sumOf { it.totalAmountPaise }
        val supplierPayments = activePay.filter { !it.paymentType.equals(SalesDocTypes.PAYMENT_IN, ignoreCase = true) }.sumOf { it.totalAmountPaise }
        val expenseOutflow = expenses.sumOf { it.amountPaise }
        val operatingNet = customerCollections - supplierPayments - expenseOutflow
        val closingCashAndBank = openingCashAndBankPaise + operatingNet

        val columns = listOf(
            PdfTableColumn("Cash Flow Activity", 58f, PdfCellAlign.LEFT),
            PdfTableColumn("Category", 20f, PdfCellAlign.LEFT),
            PdfTableColumn("Amount (₹)", 22f, PdfCellAlign.RIGHT)
        )
        val rows = listOf(
            ReportDataRow(listOf(PdfTableCell("OPERATING ACTIVITIES"), PdfTableCell("Section"), PdfTableCell("")), listOf("OPERATING ACTIVITIES", "Section", ""), PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("Cash & Bank Receipts from Customers"), PdfTableCell("Inflow"), PdfTableCell(fmtAmt(customerCollections))), listOf("Receipts from Customers", "Inflow", toRupeesDouble(customerCollections))),
            ReportDataRow(listOf(PdfTableCell("Payments to Suppliers"), PdfTableCell("Outflow"), PdfTableCell("-${fmtAmt(supplierPayments)}")), listOf("Payments to Suppliers", "Outflow", -toRupeesDouble(supplierPayments))),
            ReportDataRow(listOf(PdfTableCell("Operating Expenses Paid"), PdfTableCell("Outflow"), PdfTableCell("-${fmtAmt(expenseOutflow)}")), listOf("Operating Expenses Paid", "Outflow", -toRupeesDouble(expenseOutflow))),
            ReportDataRow(listOf(PdfTableCell("Net Cash from Operating Activities"), PdfTableCell("Subtotal"), PdfTableCell(fmtAmt(operatingNet))), listOf("Net Cash from Operating Activities", "Subtotal", toRupeesDouble(operatingNet)), PdfTableRowStyle(PdfTableRowKind.SUBTOTAL, forceBold = true)),
            ReportDataRow(listOf(PdfTableCell("Opening Cash & Bank Balance"), PdfTableCell("Opening"), PdfTableCell(fmtAmt(openingCashAndBankPaise))), listOf("Opening Cash & Bank Balance", "Opening", toRupeesDouble(openingCashAndBankPaise)))
        )

        return ReportPdfDocumentSpec(
            reportId = "cash_flow",
            title = "Cash Flow Statement",
            periodLabel = periodLabel,
            filtersApplied = "Direct Method • Cash & Bank Combined",
            kpiBoxes = listOf(
                ReportKpiBox("Opening Cash/Bank", fmtRupee(openingCashAndBankPaise)),
                ReportKpiBox("Total Inflows", fmtRupee(customerCollections), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Outflows", fmtRupee(supplierPayments + expenseOutflow), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Closing Cash/Bank", fmtRupee(closingCashAndBank))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("CLOSING CASH & BANK BALANCE", bold = true),
                PdfTableCell("Net: ${fmtRupee(operatingNet)}", bold = true),
                PdfTableCell(fmtAmt(closingCashAndBank), bold = true)
            ),
            footerExportValues = listOf("CLOSING CASH & BANK BALANCE", "", toRupeesDouble(closingCashAndBank)),
            fileNameBase = "Cash-Flow-Statement"
        )
    }

    // -------------------------------------------------------------------------
    // STEP 5A: REAL CASH BOOK PDF (Date, Reference, Particulars, Cash In, Cash Out, Balance)
    // -------------------------------------------------------------------------
    fun buildRealCashBookSpec(
        summary: CashPeriodSummary,
        periodLabel: String,
        filtersApplied: String = "All Cash Entries"
    ): ReportPdfDocumentSpec {
        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Reference", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Particulars", 30f, PdfCellAlign.LEFT),
            PdfTableColumn("Cash In", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Cash Out", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance", 14f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        rows.add(
            ReportDataRow(
                cells = listOf(
                    PdfTableCell("-"),
                    PdfTableCell("OPENING"),
                    PdfTableCell("Opening Balance B/F"),
                    PdfTableCell("-"),
                    PdfTableCell("-"),
                    PdfTableCell(fmtAmt(summary.openingBalancePaise), bold = true)
                ),
                exportValues = listOf("-", "OPENING", "Opening Balance B/F", 0.0, 0.0, toRupeesDouble(summary.openingBalancePaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.GROUP_HEADER, forceBold = true)
            )
        )

        summary.rows.forEach { row ->
            val e = row.entry
            val dStr = dateFmt.format(Date(e.entryDate))
            val ref = e.sourceNumber.ifBlank { e.referenceNo.ifBlank { e.entryNumber.ifBlank { "-" } } }
            val titlePart = buildString {
                if (e.entryType == CashBankConstants.TYPE_ADJUSTMENT) {
                    append("[ADJUSTMENT] ")
                }
                if (e.partyName.isNotBlank()) {
                    append(e.partyName)
                    if (e.category.isNotBlank()) append(" • ${e.category}")
                } else {
                    append(e.category.ifBlank { "Cash Entry" })
                }
            }
            val subPart = when {
                e.entryType == CashBankConstants.TYPE_ADJUSTMENT && e.adjustmentReason.isNotBlank() ->
                    "Reason: ${e.adjustmentReason}"
                e.note.isNotBlank() -> e.note
                else -> ""
            }
            rows.add(
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dStr),
                        PdfTableCell(ref, subText = e.entryType.replace("_", " "), bold = true),
                        PdfTableCell(titlePart, subText = subPart),
                        PdfTableCell(
                            if (row.cashInPaise > 0L) fmtAmt(row.cashInPaise) else "-",
                            textColor = if (row.cashInPaise > 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else null
                        ),
                        PdfTableCell(
                            if (row.cashOutPaise > 0L) fmtAmt(row.cashOutPaise) else "-",
                            textColor = if (row.cashOutPaise > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else null
                        ),
                        PdfTableCell(fmtAmt(row.runningBalancePaise), bold = true)
                    ),
                    exportValues = listOf(
                        dStr,
                        ref,
                        if (subPart.isNotBlank()) "$titlePart ($subPart)" else titlePart,
                        toRupeesDouble(row.cashInPaise),
                        toRupeesDouble(row.cashOutPaise),
                        toRupeesDouble(row.runningBalancePaise)
                    )
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "cash_book",
            title = "CASH BOOK",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Opening Cash", fmtRupee(summary.openingBalancePaise)),
                ReportKpiBox("Total Cash In", fmtRupee(summary.totalInPaise), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Cash Out", fmtRupee(summary.totalOutPaise), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Closing Cash", fmtRupee(summary.closingBalancePaise))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTALS", bold = true),
                PdfTableCell("${summary.rows.size} entries", bold = true),
                PdfTableCell("Closing Balance", bold = true),
                PdfTableCell(fmtAmt(summary.totalInPaise), bold = true),
                PdfTableCell(fmtAmt(summary.totalOutPaise), bold = true),
                PdfTableCell(fmtAmt(summary.closingBalancePaise), bold = true)
            ),
            footerExportValues = listOf(
                "TOTALS",
                "${summary.rows.size} entries",
                "Closing Balance",
                toRupeesDouble(summary.totalInPaise),
                toRupeesDouble(summary.totalOutPaise),
                toRupeesDouble(summary.closingBalancePaise)
            ),
            emptyMessage = "No cash entries recorded for $periodLabel.",
            fileNameBase = "Cash-Book"
        )
    }

    // -------------------------------------------------------------------------
    // STEP 5A: REAL BANK STATEMENT PDF (Date, Reference, Particulars, Deposit, Withdrawal, Balance)
    // -------------------------------------------------------------------------
    fun buildRealBankStatementSpec(
        summary: BankStatementSummary,
        periodLabel: String,
        filtersApplied: String = ""
    ): ReportPdfDocumentSpec {
        val maskedAcc = CashBankConstants.maskAccountNumber(summary.account.accountNumber)
        val accountHeader = "${summary.account.accountName} (${summary.account.bankName} $maskedAcc)"
        val effectiveFilter = if (filtersApplied.isNotBlank()) "$accountHeader • $filtersApplied" else accountHeader

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Reference", 16f, PdfCellAlign.LEFT),
            PdfTableColumn("Particulars", 30f, PdfCellAlign.LEFT),
            PdfTableColumn("Deposit", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Withdrawal", 14f, PdfCellAlign.RIGHT),
            PdfTableColumn("Balance", 14f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        rows.add(
            ReportDataRow(
                cells = listOf(
                    PdfTableCell("-"),
                    PdfTableCell("OPENING"),
                    PdfTableCell("Opening Balance B/F"),
                    PdfTableCell("-"),
                    PdfTableCell("-"),
                    PdfTableCell(fmtAmt(summary.openingBalancePaise), bold = true)
                ),
                exportValues = listOf("-", "OPENING", "Opening Balance B/F", 0.0, 0.0, toRupeesDouble(summary.openingBalancePaise)),
                style = PdfTableRowStyle(kind = PdfTableRowKind.GROUP_HEADER, forceBold = true)
            )
        )

        summary.rows.forEach { row ->
            val e = row.entry
            val dStr = dateFmt.format(Date(e.entryDate))
            val ref = e.referenceNo.ifBlank { e.sourceNumber.ifBlank { e.entryNumber.ifBlank { "-" } } }
            val titlePart = if (e.partyName.isNotBlank()) {
                "${e.partyName} • ${e.category}"
            } else {
                e.category.ifBlank { e.entryType.replace("_", " ") }
            }
            val reconTag = if (e.reconciliationStatus == CashBankConstants.RECON_CLEARED) "Cleared" else "Uncleared"
            val subPart = buildString {
                if (e.note.isNotBlank()) append(e.note)
                if (isNotEmpty()) append(" • ")
                append("${e.paymentMode} • $reconTag")
            }
            rows.add(
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell(dStr),
                        PdfTableCell(ref, subText = e.paymentMode, bold = true),
                        PdfTableCell(titlePart, subText = subPart),
                        PdfTableCell(
                            if (row.depositPaise > 0L) fmtAmt(row.depositPaise) else "-",
                            textColor = if (row.depositPaise > 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else null
                        ),
                        PdfTableCell(
                            if (row.withdrawalPaise > 0L) fmtAmt(row.withdrawalPaise) else "-",
                            textColor = if (row.withdrawalPaise > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else null
                        ),
                        PdfTableCell(fmtAmt(row.runningBalancePaise), bold = true)
                    ),
                    exportValues = listOf(
                        dStr,
                        ref,
                        "$titlePart ($subPart)",
                        toRupeesDouble(row.depositPaise),
                        toRupeesDouble(row.withdrawalPaise),
                        toRupeesDouble(row.runningBalancePaise)
                    )
                )
            )
        }

        return ReportPdfDocumentSpec(
            reportId = "bank_statement",
            title = "BANK STATEMENT",
            periodLabel = periodLabel,
            filtersApplied = effectiveFilter,
            kpiBoxes = listOf(
                ReportKpiBox("Opening Balance", fmtRupee(summary.openingBalancePaise)),
                ReportKpiBox("Total Deposits", fmtRupee(summary.totalDepositPaise), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Withdrawals", fmtRupee(summary.totalWithdrawalPaise), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Closing Balance", fmtRupee(summary.closingBalancePaise))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTALS", bold = true),
                PdfTableCell("${summary.rows.size} entries", bold = true),
                PdfTableCell("Closing Balance", bold = true),
                PdfTableCell(fmtAmt(summary.totalDepositPaise), bold = true),
                PdfTableCell(fmtAmt(summary.totalWithdrawalPaise), bold = true),
                PdfTableCell(fmtAmt(summary.closingBalancePaise), bold = true)
            ),
            footerExportValues = listOf(
                "TOTALS",
                "${summary.rows.size} entries",
                "Closing Balance",
                toRupeesDouble(summary.totalDepositPaise),
                toRupeesDouble(summary.totalWithdrawalPaise),
                toRupeesDouble(summary.closingBalancePaise)
            ),
            emptyMessage = "No bank entries recorded for ${summary.account.accountName} in $periodLabel.",
            fileNameBase = "Bank-Statement-${summary.account.accountName.replace(Regex("[^A-Za-z0-9]+"), "-")}"
        )
    }

    // -------------------------------------------------------------------------
    // STEP 5A: CASH FLOW BY CATEGORY & MONTH WITH GROUPED BAR CHART
    // -------------------------------------------------------------------------
    fun buildCashFlowFromBooksSpec(
        cashEntries: List<CashEntryEntity>,
        bankEntries: List<BankEntryEntity>,
        openingCashAndBankPaise: Long,
        periodLabel: String,
        filtersApplied: String = "Cash & Bank • Excludes Internal Transfers"
    ): ReportPdfDocumentSpec {
        data class FlowItem(val dateMs: Long, val category: String, val isInflow: Boolean, val amountPaise: Long)

        val items = mutableListOf<FlowItem>()
        cashEntries.filter {
            !it.isDeleted &&
                it.entryType != CashBankConstants.TYPE_TRANSFER_IN &&
                it.entryType != CashBankConstants.TYPE_TRANSFER_OUT
        }.forEach { e ->
            items += FlowItem(
                dateMs = e.entryDate,
                category = e.category.ifBlank { "General Cash" },
                isInflow = e.direction == CashBankConstants.DIR_IN,
                amountPaise = e.amountPaise
            )
        }
        bankEntries.filter {
            !it.isDeleted &&
                it.entryType != CashBankConstants.TYPE_TRANSFER_IN &&
                it.entryType != CashBankConstants.TYPE_TRANSFER_OUT
        }.forEach { e ->
            items += FlowItem(
                dateMs = e.entryDate,
                category = e.category.ifBlank { "General Bank" },
                isInflow = e.direction == CashBankConstants.DIR_DEPOSIT,
                amountPaise = e.amountPaise
            )
        }

        val totalInflow = items.filter { it.isInflow }.sumOf { it.amountPaise }
        val totalOutflow = items.filter { !it.isInflow }.sumOf { it.amountPaise }
        val netFlow = totalInflow - totalOutflow
        val closingBalance = openingCashAndBankPaise + netFlow

        // Monthly chart data
        val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val monthLabelFmt = SimpleDateFormat("MMM yy", Locale.ENGLISH)
        val byMonth = items.groupBy { monthKeyFmt.format(Date(it.dateMs)) }.toSortedMap()
        val monthLabels = mutableListOf<String>()
        val monthInflows = mutableListOf<Long>()
        val monthOutflows = mutableListOf<Long>()
        byMonth.forEach { (_, list) ->
            monthLabels += monthLabelFmt.format(Date(list.first().dateMs))
            monthInflows += list.filter { it.isInflow }.sumOf { it.amountPaise }
            monthOutflows += list.filter { !it.isInflow }.sumOf { it.amountPaise }
        }

        // Category breakdown table rows
        val columns = listOf(
            PdfTableColumn("Month / Category", 42f, PdfCellAlign.LEFT),
            PdfTableColumn("Inflows (₹)", 19f, PdfCellAlign.RIGHT),
            PdfTableColumn("Outflows (₹)", 19f, PdfCellAlign.RIGHT),
            PdfTableColumn("Net Flow (₹)", 20f, PdfCellAlign.RIGHT)
        )

        val rows = ArrayList<ReportDataRow>()
        rows.add(
            ReportDataRow(
                cells = listOf(PdfTableCell("BY CATEGORY"), PdfTableCell(""), PdfTableCell(""), PdfTableCell("")),
                exportValues = listOf("BY CATEGORY", "", "", ""),
                style = PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)
            )
        )
        items.groupBy { it.category }
            .entries
            .sortedByDescending { (_, list) -> list.sumOf { it.amountPaise } }
            .forEach { (cat, list) ->
                val inc = list.filter { it.isInflow }.sumOf { it.amountPaise }
                val out = list.filter { !it.isInflow }.sumOf { it.amountPaise }
                val net = inc - out
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(cat, bold = true),
                            PdfTableCell(if (inc > 0L) fmtAmt(inc) else "-", textColor = if (inc > 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else null),
                            PdfTableCell(if (out > 0L) fmtAmt(out) else "-", textColor = if (out > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else null),
                            PdfTableCell(fmtAmt(net), bold = true, textColor = if (net >= 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else VanijyaPdfConstants.COLOR_ALERT_RED)
                        ),
                        exportValues = listOf(cat, toRupeesDouble(inc), toRupeesDouble(out), toRupeesDouble(net))
                    )
                )
            }

        if (byMonth.isNotEmpty()) {
            rows.add(
                ReportDataRow(
                    cells = listOf(PdfTableCell("BY MONTH"), PdfTableCell(""), PdfTableCell(""), PdfTableCell("")),
                    exportValues = listOf("BY MONTH", "", "", ""),
                    style = PdfTableRowStyle(PdfTableRowKind.GROUP_HEADER, forceBold = true)
                )
            )
            byMonth.forEach { (_, list) ->
                val label = monthLabelFmt.format(Date(list.first().dateMs))
                val inc = list.filter { it.isInflow }.sumOf { it.amountPaise }
                val out = list.filter { !it.isInflow }.sumOf { it.amountPaise }
                val net = inc - out
                rows.add(
                    ReportDataRow(
                        cells = listOf(
                            PdfTableCell(label, bold = true),
                            PdfTableCell(if (inc > 0L) fmtAmt(inc) else "-"),
                            PdfTableCell(if (out > 0L) fmtAmt(out) else "-"),
                            PdfTableCell(fmtAmt(net), bold = true)
                        ),
                        exportValues = listOf(label, toRupeesDouble(inc), toRupeesDouble(out), toRupeesDouble(net))
                    )
                )
            }
        }

        return ReportPdfDocumentSpec(
            reportId = "cash_flow",
            title = "CASH FLOW STATEMENT",
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Opening Cash & Bank", fmtRupee(openingCashAndBankPaise)),
                ReportKpiBox("Total Inflows", fmtRupee(totalInflow), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Outflows", fmtRupee(totalOutflow), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Closing Cash & Bank", fmtRupee(closingBalance))
            ),
            chart = if (monthLabels.isNotEmpty()) {
                ReportChartSpec.GroupedBarChart(
                    title = "Monthly Cash & Bank Inflows vs Outflows",
                    categories = monthLabels,
                    seriesAName = "Inflows",
                    seriesAPaise = monthInflows,
                    seriesBName = "Outflows",
                    seriesBPaise = monthOutflows
                )
            } else null,
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("NET CASH FLOW", bold = true),
                PdfTableCell(fmtAmt(totalInflow), bold = true),
                PdfTableCell(fmtAmt(totalOutflow), bold = true),
                PdfTableCell(fmtAmt(netFlow), bold = true)
            ),
            footerExportValues = listOf("NET CASH FLOW", toRupeesDouble(totalInflow), toRupeesDouble(totalOutflow), toRupeesDouble(netFlow)),
            emptyMessage = "No cash or bank inflows/outflows recorded for $periodLabel.",
            fileNameBase = "Cash-Flow"
        )
    }

    // -------------------------------------------------------------------------
    // STEP 5A: UNIFIED DAY BOOK & ALL TRANSACTIONS (Sales + Purchases + Cash + Bank)
    // -------------------------------------------------------------------------
    fun buildUnifiedDayBookOrAllTransactionsSpec(
        reportId: String,
        title: String,
        transactions: List<TxnEntity>,
        cashEntries: List<CashEntryEntity>,
        bankEntries: List<BankEntryEntity>,
        periodLabel: String,
        filtersApplied: String = "Sales, Purchases, Cash & Bank Entries"
    ): ReportPdfDocumentSpec {
        data class UnifiedRow(
            val dateMs: Long,
            val ref: String,
            val type: String,
            val particulars: String,
            val modeOrBook: String,
            val inPaise: Long,
            val outPaise: Long
        )

        val combined = mutableListOf<UnifiedRow>()
        val linkedDocNumbers = mutableSetOf<String>()

        transactions.filter { !it.isDeleted && !it.status.equals("Cancelled", ignoreCase = true) }.forEach { t ->
            val isSaleLike = SalesDocTypes.segmentForDocType(t.docType) == "Sales" && t.docType != SalesDocTypes.CREDIT_NOTE
            linkedDocNumbers += t.docNumber
            combined += UnifiedRow(
                dateMs = t.txnDate,
                ref = t.docNumber,
                type = SalesDocTypes.displayLabel(t.docType),
                particulars = t.partyName.ifBlank { "Walk-in Party" },
                modeOrBook = t.status,
                inPaise = if (isSaleLike) t.grandTotalPaise else 0L,
                outPaise = if (!isSaleLike) t.grandTotalPaise else 0L
            )
        }

        cashEntries.filter { !it.isDeleted }.forEach { c ->
            combined += UnifiedRow(
                dateMs = c.entryDate,
                ref = c.sourceNumber.ifBlank { c.referenceNo.ifBlank { c.entryNumber.ifBlank { "CASH" } } },
                type = "Cash ${if (c.direction == CashBankConstants.DIR_IN) "In" else "Out"}",
                particulars = c.partyName.ifBlank { c.category }.let { if (c.note.isNotBlank()) "$it • ${c.note}" else it },
                modeOrBook = "Cash Book",
                inPaise = if (c.direction == CashBankConstants.DIR_IN) c.amountPaise else 0L,
                outPaise = if (c.direction == CashBankConstants.DIR_OUT) c.amountPaise else 0L
            )
        }

        bankEntries.filter { !it.isDeleted }.forEach { b ->
            combined += UnifiedRow(
                dateMs = b.entryDate,
                ref = b.referenceNo.ifBlank { b.sourceNumber.ifBlank { b.entryNumber.ifBlank { "BANK" } } },
                type = "Bank ${if (b.direction == CashBankConstants.DIR_DEPOSIT) "Deposit" else "Withdrawal"}",
                particulars = b.partyName.ifBlank { b.category }.let { if (b.note.isNotBlank()) "$it • ${b.note}" else it },
                modeOrBook = b.bankAccountName.ifBlank { b.paymentMode },
                inPaise = if (b.direction == CashBankConstants.DIR_DEPOSIT) b.amountPaise else 0L,
                outPaise = if (b.direction == CashBankConstants.DIR_WITHDRAWAL) b.amountPaise else 0L
            )
        }

        val sorted = combined.sortedBy { it.dateMs }
        val totalIn = sorted.sumOf { it.inPaise }
        val totalOut = sorted.sumOf { it.outPaise }

        val columns = listOf(
            PdfTableColumn("Date", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("Reference", 15f, PdfCellAlign.LEFT),
            PdfTableColumn("Type", 14f, PdfCellAlign.LEFT),
            PdfTableColumn("Particulars", 25f, PdfCellAlign.LEFT),
            PdfTableColumn("Book / Status", 12f, PdfCellAlign.LEFT),
            PdfTableColumn("In / Debit", 11f, PdfCellAlign.RIGHT),
            PdfTableColumn("Out / Credit", 11f, PdfCellAlign.RIGHT)
        )

        val rows = sorted.map { item ->
            val dStr = dateFmt.format(Date(item.dateMs))
            ReportDataRow(
                cells = listOf(
                    PdfTableCell(dStr),
                    PdfTableCell(item.ref, bold = true),
                    PdfTableCell(item.type),
                    PdfTableCell(item.particulars),
                    PdfTableCell(item.modeOrBook),
                    PdfTableCell(if (item.inPaise > 0L) fmtAmt(item.inPaise) else "-", textColor = if (item.inPaise > 0L) VanijyaPdfConstants.COLOR_SUCCESS_GREEN else null),
                    PdfTableCell(if (item.outPaise > 0L) fmtAmt(item.outPaise) else "-", textColor = if (item.outPaise > 0L) VanijyaPdfConstants.COLOR_ALERT_RED else null)
                ),
                exportValues = listOf(dStr, item.ref, item.type, item.particulars, item.modeOrBook, toRupeesDouble(item.inPaise), toRupeesDouble(item.outPaise))
            )
        }

        return ReportPdfDocumentSpec(
            reportId = reportId,
            title = title,
            periodLabel = periodLabel,
            filtersApplied = filtersApplied,
            kpiBoxes = listOf(
                ReportKpiBox("Total Entries", "${sorted.size}"),
                ReportKpiBox("Total Inflow / Sales", fmtRupee(totalIn), valueColor = VanijyaPdfConstants.COLOR_SUCCESS_GREEN),
                ReportKpiBox("Total Outflow / Purchases", fmtRupee(totalOut), valueColor = VanijyaPdfConstants.COLOR_ALERT_RED),
                ReportKpiBox("Net Position", fmtRupee(totalIn - totalOut))
            ),
            columns = columns,
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true),
                PdfTableCell("${sorted.size} rows", bold = true),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fmtAmt(totalIn), bold = true),
                PdfTableCell(fmtAmt(totalOut), bold = true)
            ),
            footerExportValues = listOf("TOTAL", sorted.size, "", "", "", toRupeesDouble(totalIn), toRupeesDouble(totalOut)),
            emptyMessage = "No transactions recorded for $periodLabel.",
            fileNameBase = title.replace(" ", "-")
        )
    }
}
