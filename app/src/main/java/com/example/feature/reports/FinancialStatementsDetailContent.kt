package com.example.feature.reports

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.ExpenseEntity
import com.example.core.database.TxnEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassCardFlat
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.model.BalanceSheetReport
import com.example.core.model.BusinessInsight
import com.example.core.model.CashFlowReport
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.InsightSeverity
import com.example.core.model.Money
import com.example.core.model.ProfitAndLossReport
import com.example.core.model.StatementLineItem
import com.example.core.model.TrialBalanceReport
import com.example.core.model.TrialBalanceRow
import com.example.core.pdf.ReportChartSpec
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Grouped callbacks for [ReportsFoundationScreen] to keep composable parameter counts compact
 * and respect the ART Compose parameter budget.
 */
data class ReportsScreenCallbacks(
    val onToggleFavourite: (String) -> Unit = {},
    val onRecordReportOpened: (String) -> Unit = {},
    val onOpenOpeningBalancesWizard: () -> Unit = {},
    val onOpenCloseFyScreen: () -> Unit = {}
)

/**
 * Local Offline Business Insights Card displayed on BOTH Dashboard and top of Reports.
 * Strictly zero network; every insight opens its matching report on tap.
 */
@Composable
fun BusinessInsightsCard(
    insights: List<BusinessInsight>,
    hideAmounts: Boolean = false,
    onOpenReport: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalVanijyaGlass.current
    if (insights.isEmpty()) {
        GlassCard(
            modifier = modifier
                .fillMaxWidth()
                .testTag("business_insights_empty_tip"),
            cornerRadius = 22.dp,
            accentTint = MaterialTheme.colorScheme.primary,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Insights,
                        contentDescription = "Business Insights",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Business Insights",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Create your first invoice or record an expense to see sales trends, margins, and overdue alerts here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("business_insights_card"),
        cornerRadius = 22.dp,
        accentTint = MaterialTheme.colorScheme.primary,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Insights,
                    contentDescription = "Business Insights",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Business Insights",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Offline highlights • Tap any insight to open report",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        insights.forEachIndexed { idx, insight ->
            if (idx > 0) {
                HorizontalDivider(
                    color = glass.subtleDivider,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            val dotColor = when (insight.severity) {
                InsightSeverity.POSITIVE -> EmeraldPrimary
                InsightSeverity.WARNING -> AmberSale
                InsightSeverity.NEUTRAL -> MaterialTheme.colorScheme.primary
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenReport(insight.targetReportId) }
                    .padding(vertical = 4.dp, horizontal = 4.dp)
                    .testTag("insight_row_${insight.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = insight.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hideAmounts && insight.subtitle.contains("₹")) "Tap to open detailed report" else insight.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val displayBadge = if (hideAmounts && insight.metricBadge.contains("₹")) "••••" else insight.metricBadge
                Surface(
                    color = dotColor.copy(alpha = 0.14f),
                    shape = CircleShape
                ) {
                    Text(
                        text = displayBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (insight.severity == InsightSeverity.NEUTRAL) MaterialTheme.colorScheme.primary else dotColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open ${insight.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Clean Compose vector chart card matching the PDF chart spec using strictly MaterialTheme colours.
 */
@Composable
fun ReportChartPreviewCard(
    chart: ReportChartSpec,
    hideAmounts: Boolean,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.tertiary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("report_chart_card"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = chart.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))

        when (chart) {
            is ReportChartSpec.GroupedBarChart -> {
                val maxVal = (chart.seriesAPaise + chart.seriesBPaise).maxOrNull()?.coerceAtLeast(1L) ?: 1L
                val count = chart.categories.size.coerceAtMost(8)
                if (count > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChartLegendDot(color = primaryColor, label = chart.seriesAName)
                        ChartLegendDot(color = secondaryColor, label = chart.seriesBName)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                    ) {
                        val slotW = size.width / count.toFloat()
                        val barW = (slotW * 0.30f).coerceAtMost(28f)
                        val gap = 4f
                        val chartH = size.height - 8f
                        for (i in 0 until count) {
                            val a = chart.seriesAPaise.getOrElse(i) { 0L }.coerceAtLeast(0L)
                            val b = chart.seriesBPaise.getOrElse(i) { 0L }.coerceAtLeast(0L)
                            val hA = (a.toFloat() / maxVal.toFloat()) * chartH
                            val hB = (b.toFloat() / maxVal.toFloat()) * chartH
                            val cx = i * slotW + slotW / 2f
                            if (hA > 0f) {
                                drawRoundRect(
                                    color = primaryColor,
                                    topLeft = Offset(cx - barW - gap / 2f, chartH - hA),
                                    size = Size(barW, hA.coerceAtLeast(4f)),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                            if (hB > 0f) {
                                drawRoundRect(
                                    color = secondaryColor,
                                    topLeft = Offset(cx + gap / 2f, chartH - hB),
                                    size = Size(barW, hB.coerceAtLeast(4f)),
                                    cornerRadius = CornerRadius(6f, 6f)
                                )
                            }
                        }
                        drawLine(
                            color = trackColor,
                            start = Offset(0f, chartH),
                            end = Offset(size.width, chartH),
                            strokeWidth = 2f
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        chart.categories.take(count).forEach { cat ->
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            is ReportChartSpec.HorizontalSplitChart -> {
                val slices = chart.slices.filter { it.second > 0L }.take(6)
                val maxSlice = slices.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
                val totalSlice = slices.sumOf { it.second }.coerceAtLeast(1L)
                if (slices.isEmpty()) {
                    Text(
                        text = "No positive values to plot in this period.",
                        style = MaterialTheme.typography.bodySmall,
                        color = labelColor
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        slices.forEachIndexed { idx, (label, value) ->
                            val frac = (value.toFloat() / maxSlice.toFloat()).coerceIn(0.04f, 1f)
                            val pct = (value * 100L) / totalSlice
                            val barColor = if (idx % 2 == 0) primaryColor else secondaryColor
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (hideAmounts) "•••• ($pct%)" else "${Money(value).formatIndian(decimals = 0)} ($pct%)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(trackColor)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is ReportChartSpec.AgingBucketChart -> {
                val maxVal = chart.buckets.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    chart.buckets.forEach { (label, value) ->
                        val frac = (value.toFloat() / maxVal.toFloat()).coerceIn(0.03f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.width(68.dp),
                                maxLines = 1
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(trackColor)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(primaryColor)
                                )
                            }
                            Text(
                                text = if (hideAmounts) "••••" else Money(value).formatIndian(decimals = 0),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            is ReportChartSpec.TrendLineChart -> {
                val count = chart.labels.size.coerceAtMost(chart.valuesPaise.size)
                val maxVal = chart.valuesPaise.maxOrNull()?.coerceAtLeast(1L) ?: 1L
                if (count > 0) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                    ) {
                        val stepX = if (count <= 1) size.width else size.width / (count - 1).toFloat()
                        val h = size.height - 12f
                        var prev: Offset? = null
                        for (i in 0 until count) {
                            val v = chart.valuesPaise[i].coerceAtLeast(0L)
                            val pt = Offset(i * stepX, h - (v.toFloat() / maxVal.toFloat()) * (h - 12f))
                            if (prev != null) {
                                drawLine(color = primaryColor, start = prev, end = pt, strokeWidth = 4f)
                            }
                            drawCircle(color = primaryColor, radius = 6f, center = pt)
                            prev = pt
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

// ============================================================================
// INTERACTIVE FINANCIAL STATEMENT VIEWS (WITH DRILL-DOWN)
// ============================================================================

@Composable
fun ProfitAndLossStatementView(
    pnl: ProfitAndLossReport,
    hideAmounts: Boolean,
    decimals: Int,
    onToggleDepreciation: (Boolean) -> Unit,
    onToggleCompare: (Boolean) -> Unit,
    onDrillDown: (StatementLineItem) -> Unit
) {
    val glass = LocalVanijyaGlass.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Statement Options Card
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Include depreciation",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Computed from Fixed Assets in Opening Balances",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = pnl.includeDepreciation,
                    onCheckedChange = onToggleDepreciation,
                    modifier = Modifier.testTag("pnl_include_depreciation_switch")
                )
            }
            HorizontalDivider(color = glass.subtleDivider, modifier = Modifier.padding(vertical = 6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Compare with previous period",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Prior: ${pnl.previousPeriodLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = pnl.compareWithPrevious,
                    onCheckedChange = onToggleCompare,
                    modifier = Modifier.testTag("pnl_compare_previous_switch")
                )
            }
        }

        // Trading Account Card
        StatementSectionCard(
            title = "Trading Account",
            subtitle = "Gross Margin: ${FinancialStatementsEngine.formatBpsPct(pnl.grossMarginBps)} • Stock: ${pnl.costingMethod.label}",
            rows = pnl.tradingRows,
            showComparison = pnl.compareWithPrevious,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = onDrillDown,
            testTag = "pnl_trading_card"
        )

        // Profit & Loss Account Card
        StatementSectionCard(
            title = "Profit & Loss Account",
            subtitle = "Net Margin: ${FinancialStatementsEngine.formatBpsPct(pnl.netMarginBps)} • Tap any figure to drill down",
            rows = pnl.pnlRows,
            showComparison = pnl.compareWithPrevious,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = onDrillDown,
            testTag = "pnl_indirect_card"
        )
    }
}

@Composable
fun BalanceSheetStatementView(
    bs: BalanceSheetReport,
    hideAmounts: Boolean,
    decimals: Int,
    onToggleDepreciation: (Boolean) -> Unit,
    onOpenOpeningBalancesWizard: () -> Unit,
    onDrillDown: (StatementLineItem) -> Unit
) {
    val asOfFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Explicit Balance Verification Banner (NEVER hidden!)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bs_balance_status_card"),
            cornerRadius = 18.dp,
            accentTint = if (bs.isBalanced) EmeraldPrimary else CoralError,
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (bs.isBalanced) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
                    contentDescription = if (bs.isBalanced) "Balanced" else "Opening balance difference",
                    tint = if (bs.isBalanced) EmeraldPrimary else CoralError,
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bs.isBalanced) "Balance Sheet Balanced" else "Difference in opening balances",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (bs.isBalanced) EmeraldPrimary else CoralError
                    )
                    Text(
                        text = if (bs.isBalanced) {
                            "As at ${asOfFmt.format(Date(bs.asOfDateMs))} • Total Assets equal Liabilities & Equity"
                        } else {
                            "Difference of ${if (hideAmounts) "₹••••" else Money(abs(bs.differencePaise)).formatIndian()}. Complete the Opening Balances wizard to reconcile."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusChip(status = if (bs.isBalanced) "Balanced" else "Unbalanced")
            }
            if (!bs.isBalanced) {
                Spacer(modifier = Modifier.height(10.dp))
                VanijyaButton(
                    text = "Open Opening Balances Wizard",
                    icon = Icons.Default.AccountBalance,
                    isOutlined = true,
                    onClick = onOpenOpeningBalancesWizard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bs_open_opening_balances_btn")
                )
            }
        }

        // Depreciation toggle
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Include depreciation on Fixed Assets",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Net Fixed Assets = Gross less period depreciation",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = bs.includeDepreciation,
                    onCheckedChange = onToggleDepreciation,
                    modifier = Modifier.testTag("bs_include_depreciation_switch")
                )
            }
        }

        StatementSectionCard(
            title = "Liabilities & Owner's Equity",
            subtitle = "Capital + Profit − Drawings + Liabilities",
            rows = bs.liabilityRows,
            showComparison = false,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = onDrillDown,
            testTag = "bs_liabilities_card"
        )

        StatementSectionCard(
            title = "Assets",
            subtitle = "Cash, Bank, Receivables, Stock (${bs.costingMethod.label}) & Fixed Assets",
            rows = bs.assetRows,
            showComparison = false,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = onDrillDown,
            testTag = "bs_assets_card"
        )
    }
}

@Composable
fun TrialBalanceStatementView(
    tb: TrialBalanceReport,
    hideAmounts: Boolean,
    decimals: Int,
    onDrillDown: (TrialBalanceRow) -> Unit
) {
    val glass = LocalVanijyaGlass.current
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trial_balance_card"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Trial Balance (${tb.rows.size} heads)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (tb.isBalanced) "Total Debits equal Total Credits" else "Difference: ${Money(abs(tb.differencePaise)).formatIndian()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (tb.isBalanced) EmeraldPrimary else CoralError
                )
            }
            StatusChip(status = if (tb.isBalanced) "Balanced" else "Diff")
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Text(
                text = "Account Head",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.4f)
            )
            Text(
                text = "Debit",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Credit",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
        HorizontalDivider(color = glass.subtleDivider)
        tb.rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clickable { onDrillDown(row) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.4f)) {
                    Text(
                        text = row.accountHead,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = row.group,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Text(
                    text = if (row.debitPaise > 0L) (if (hideAmounts) "•••" else Money(row.debitPaise).formatIndian(decimals = decimals, includeSymbol = false)) else "—",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (row.creditPaise > 0L) (if (hideAmounts) "•••" else Money(row.creditPaise).formatIndian(decimals = decimals, includeSymbol = false)) else "—",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = glass.subtleDivider.copy(alpha = 0.5f))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TOTAL",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1.4f)
            )
            Text(
                text = if (hideAmounts) "••••" else Money(tb.totalDebitPaise).formatIndian(decimals = decimals, includeSymbol = false),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (hideAmounts) "••••" else Money(tb.totalCreditPaise).formatIndian(decimals = decimals, includeSymbol = false),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun CashFlowStatementView(
    cf: CashFlowReport,
    hideAmounts: Boolean,
    decimals: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatementSectionCard(
            title = "Operating Activities",
            subtitle = "Net Operating: ${if (hideAmounts) "₹••••" else Money(cf.netOperatingPaise).formatIndian()}",
            rows = cf.operatingRows + StatementLineItem(
                "cf_net_op", "Net Cash from Operating Activities", "Operating", cf.netOperatingPaise, isSubtotal = true
            ),
            showComparison = false,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = {},
            testTag = "cf_operating_card"
        )
        StatementSectionCard(
            title = "Investing Activities",
            subtitle = "Net Investing: ${if (hideAmounts) "₹••••" else Money(cf.netInvestingPaise).formatIndian()}",
            rows = cf.investingRows + StatementLineItem(
                "cf_net_inv", "Net Cash from Investing Activities", "Investing", cf.netInvestingPaise, isSubtotal = true
            ),
            showComparison = false,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = {},
            testTag = "cf_investing_card"
        )
        StatementSectionCard(
            title = "Financing Activities",
            subtitle = "Net Financing: ${if (hideAmounts) "₹••••" else Money(cf.netFinancingPaise).formatIndian()}",
            rows = cf.financingRows + StatementLineItem(
                "cf_net_fin", "Net Cash from Financing Activities", "Financing", cf.netFinancingPaise, isSubtotal = true
            ),
            showComparison = false,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = {},
            testTag = "cf_financing_card"
        )
        StatementSectionCard(
            title = "Cash & Bank Reconciliation",
            subtitle = cf.periodLabel,
            rows = listOf(
                StatementLineItem("cf_open", "Opening Cash & Bank Balance", "Summary", cf.openingCashAndBankPaise),
                StatementLineItem("cf_change", "Net Increase / (Decrease) in Cash", "Summary", cf.netCashChangePaise, isSubtotal = true),
                StatementLineItem("cf_close", "Closing Cash & Bank Balance", "Summary", cf.closingCashAndBankPaise, isSubtotal = true, isHighlight = true)
            ),
            showComparison = false,
            hideAmounts = hideAmounts,
            decimals = decimals,
            onDrillDown = {},
            testTag = "cf_reconciliation_card"
        )
    }
}

@Composable
private fun StatementSectionCard(
    title: String,
    subtitle: String,
    rows: List<StatementLineItem>,
    showComparison: Boolean,
    hideAmounts: Boolean,
    decimals: Int,
    onDrillDown: (StatementLineItem) -> Unit,
    testTag: String
) {
    val glass = LocalVanijyaGlass.current
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        HorizontalDivider(color = glass.subtleDivider)
        rows.forEachIndexed { idx, row ->
            val bgModifier = if (row.isHighlight) {
                Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp)
            } else Modifier

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .then(bgModifier)
                    .then(
                        if (row.hasDrillDown) Modifier.clickable { onDrillDown(row) } else Modifier
                    )
                    .padding(vertical = 8.dp)
                    .testTag("stmt_row_${row.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.label,
                        style = if (row.isSubtotal || row.isHighlight) {
                            MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        } else {
                            MaterialTheme.typography.bodySmall
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (showComparison && row.previousAmountPaise != 0L) {
                        val deltaSign = if (row.variancePaise >= 0L) "+" else "-"
                        val prevText = if (hideAmounts) "Prev: •••" else "Prev: ${Money(row.previousAmountPaise).formatIndian(decimals = 0)} ($deltaSign${Money(abs(row.variancePaise)).formatIndian(decimals = 0)})"
                        Text(
                            text = prevText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (row.drillDownNote.isNotBlank() && !row.isHighlight) {
                        Text(
                            text = row.drillDownNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val amtColor = when {
                        row.id.contains("diff") -> CoralError
                        row.isHighlight && row.amountPaise < 0L -> CoralError
                        row.isHighlight -> EmeraldPrimary
                        row.amountPaise < 0L -> CoralError
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    AmountText(
                        amount = Money(row.amountPaise),
                        style = if (row.isSubtotal || row.isHighlight) {
                            MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        } else {
                            MaterialTheme.typography.labelLarge
                        },
                        color = amtColor,
                        decimals = decimals,
                        masked = hideAmounts
                    )
                    if (row.hasDrillDown) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Drill down into ${row.label}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (idx < rows.lastIndex && !row.isHighlight) {
                HorizontalDivider(color = glass.subtleDivider.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun StatementDrillDownSheet(
    title: String,
    note: String,
    txnIds: List<String>,
    expenseIds: List<String>,
    allTransactions: List<TxnEntity>,
    allExpenses: List<ExpenseEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onDismiss: () -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val matchedTxns = remember(txnIds, allTransactions) {
        val set = txnIds.toSet()
        allTransactions.filter { it.id in set }.sortedByDescending { it.txnDate }
    }
    val matchedExps = remember(expenseIds, allExpenses) {
        val set = expenseIds.toSet()
        allExpenses.filter { it.id in set }.sortedByDescending { it.expenseDate }
    }
    val glass = LocalVanijyaGlass.current

    GlassSheet(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = note.ifBlank { "${matchedTxns.size + matchedExps.size} underlying source record(s)" }
    ) {
        if (matchedTxns.isEmpty() && matchedExps.isEmpty()) {
            GlassCardFlat(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = note.ifBlank { "Derived from opening balances, stock valuation, or aggregated ledger entries." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            matchedTxns.take(40).forEach { t ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${t.docNumber} • ${t.partyName.ifBlank { "Walk-in" }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${dateFmt.format(Date(t.txnDate))} • ${t.docType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AmountText(
                        amount = Money(t.taxableSubtotalPaise.takeIf { it > 0L } ?: t.grandTotalPaise),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        decimals = decimals,
                        masked = hideAmounts
                    )
                }
                HorizontalDivider(color = glass.subtleDivider)
            }
            matchedExps.take(40).forEach { e ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${e.categoryName} • ${e.vendorName.ifBlank { e.expenseNumber }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${dateFmt.format(Date(e.expenseDate))} • ${e.paymentMode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AmountText(
                        amount = Money(e.amountPaise),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = CoralError,
                        decimals = decimals,
                        masked = hideAmounts
                    )
                }
                HorizontalDivider(color = glass.subtleDivider)
            }
        }
    }
}
