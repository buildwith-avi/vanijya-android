package com.example.feature.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.EqualSegmentedTabs
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.ToolGrid
import com.example.core.designsystem.ToolGridItem
import com.example.core.designsystem.dismissKeyboardOnTapOutside
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Money
import com.example.ui.theme.AmberSale
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun BusinessToolsScreen(
    decimals: Int = 2,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("GST", "Units", "EMI", "Margin")

    GlassBackgroundBox(
        modifier = Modifier
            .fillMaxSize()
            .dismissKeyboardOnTapOutside()
            .testTag("business_tools_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("tools_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Business Tools",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Offline GST, Unit, EMI & Margin calculators",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            EqualSegmentedTabs(
                tabs = tabs,
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                testTagPrefix = "tools_tab",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "tools_quick_grid") {
                    ToolGrid(
                        columns = 4,
                        items = listOf(
                            ToolGridItem("GST Calc", Icons.Default.Percent, EmeraldPrimary, { selectedTab = 0 }, testTag = "tools_tile_gst"),
                            ToolGridItem("Units", Icons.Default.Straighten, PurchaseBlue, { selectedTab = 1 }, testTag = "tools_tile_units"),
                            ToolGridItem("EMI Calc", Icons.Default.AccountBalance, VioletPrimary, { selectedTab = 2 }, testTag = "tools_tile_emi"),
                            ToolGridItem("Margin", Icons.Default.Calculate, AmberSale, { selectedTab = 3 }, testTag = "tools_tile_margin")
                        ),
                        testTag = "business_tools_grid"
                    )
                }
                item(key = "active_tool_$selectedTab") {
                    when (selectedTab) {
                        0 -> GstCalculatorCard(decimals = decimals)
                        1 -> UnitConverterCard()
                        2 -> EmiCalculatorCard(decimals = decimals)
                        else -> MarginMarkupCalculatorCard(decimals = decimals)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GstCalculatorCard(decimals: Int) {
    var amountText by remember { mutableStateOf("10000") }
    var mode by remember { mutableStateOf(BusinessToolsCalculators.GstCalcMode.ADD_GST) }
    var ratePercent by remember { mutableStateOf(18.0) }
    var customRateText by remember { mutableStateOf("") }
    var isInterState by remember { mutableStateOf(false) }

    val effectiveRate = customRateText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: ratePercent
    val inputPaise = ((amountText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val result = BusinessToolsCalculators.calculateGst(
        inputAmountPaise = inputPaise,
        gstRateBps = (effectiveRate * 100.0).roundToLong().toInt(),
        mode = mode,
        isInterState = isInterState
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "GST Calculator",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BusinessToolsCalculators.GstCalcMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) },
                            colors = vanijyaFilterChipColors(),
                            modifier = Modifier.testTag("gst_mode_${m.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(if (mode == BusinessToolsCalculators.GstCalcMode.ADD_GST) "Base Amount (₹)" else "GST-Inclusive Total (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gst_amount_input")
                )
                Text(
                    text = "GST Rate",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.0, 3.0, 5.0, 12.0, 18.0, 28.0, 40.0).forEach { slab ->
                        val label = if (slab % 1.0 == 0.0) "${slab.toInt()}%" else "$slab%"
                        FilterChip(
                            selected = customRateText.isBlank() && ratePercent == slab,
                            onClick = {
                                ratePercent = slab
                                customRateText = ""
                            },
                            label = { Text(label) },
                            colors = vanijyaFilterChipColors(),
                            modifier = Modifier.testTag("gst_slab_${slab.toInt()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = customRateText,
                    onValueChange = { customRateText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Custom GST % (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isInterState,
                        onClick = { isInterState = false },
                        label = { Text("Intra-state (CGST + SGST)") },
                        colors = vanijyaFilterChipColors()
                    )
                    FilterChip(
                        selected = isInterState,
                        onClick = { isInterState = true },
                        label = { Text("Inter-state (IGST)") },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth().testTag("gst_result_card")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolResultRow("Taxable Value", Money(result.baseAmountPaise).formatIndian(decimals = decimals))
                if (isInterState) {
                    ToolResultRow("IGST (${formatRate(effectiveRate)}%)", Money(result.igstPaise).formatIndian(decimals = decimals))
                } else {
                    val half = formatRate(effectiveRate / 2.0)
                    ToolResultRow("CGST ($half%)", Money(result.cgstPaise).formatIndian(decimals = decimals))
                    ToolResultRow("SGST ($half%)", Money(result.sgstPaise).formatIndian(decimals = decimals))
                }
                ToolResultRow("Total GST", Money(result.totalTaxPaise).formatIndian(decimals = decimals))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToolResultRow("Grand Total", Money(result.grandTotalPaise).formatIndian(decimals = decimals), emphasize = true)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnitConverterCard() {
    var category by remember { mutableStateOf(BusinessToolsCalculators.UnitCategory.WEIGHT) }
    val units = remember(category) { BusinessToolsCalculators.unitsFor(category) }
    var fromUnit by remember(category) { mutableStateOf(units.first()) }
    var toUnit by remember(category) { mutableStateOf(units.getOrElse(2) { units.last() }) }
    var valueText by remember { mutableStateOf("1") }

    val inputVal = valueText.toDoubleOrNull() ?: 0.0
    val converted = BusinessToolsCalculators.convertUnit(inputVal, fromUnit, toUnit)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Unit Converter",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BusinessToolsCalculators.UnitCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            colors = vanijyaFilterChipColors(),
                            modifier = Modifier.testTag("unit_cat_${cat.name.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Value (${fromUnit.name})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unit_value_input")
                )
                Text("From", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    units.forEach { u ->
                        FilterChip(
                            selected = fromUnit.code == u.code,
                            onClick = { fromUnit = u },
                            label = { Text(u.code) },
                            colors = vanijyaFilterChipColors()
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("To", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    IconButton(
                        onClick = {
                            val tmp = fromUnit
                            fromUnit = toUnit
                            toUnit = tmp
                        },
                        modifier = Modifier.testTag("unit_swap_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = "Swap units",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    units.forEach { u ->
                        FilterChip(
                            selected = toUnit.code == u.code,
                            onClick = { toUnit = u },
                            label = { Text(u.code) },
                            colors = vanijyaFilterChipColors()
                        )
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth().testTag("unit_result_card")) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Converted Result",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${formatDecimal(converted)} ${toUnit.code}",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${formatDecimal(inputVal)} ${fromUnit.name} = ${formatDecimal(converted)} ${toUnit.name}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmiCalculatorCard(decimals: Int) {
    var principalText by remember { mutableStateOf("500000") }
    var rateText by remember { mutableStateOf("10.5") }
    var tenureText by remember { mutableStateOf("24") }
    var inYears by remember { mutableStateOf(false) }

    val principalPaise = ((principalText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val rate = rateText.toDoubleOrNull() ?: 0.0
    val rawTenure = tenureText.toIntOrNull()?.coerceAtLeast(1) ?: 1
    val months = if (inYears) rawTenure * 12 else rawTenure
    val result = BusinessToolsCalculators.calculateEmi(principalPaise, rate, months)
    val principalRatio = if (result.totalPayablePaise > 0L) {
        (result.principalPaise.toFloat() / result.totalPayablePaise.toFloat()).coerceIn(0f, 1f)
    } else 1f

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "EMI Calculator",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Loan Principal (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("emi_principal_input")
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Annual Interest Rate (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("emi_rate_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = tenureText,
                        onValueChange = { tenureText = it.filter(Char::isDigit).take(3) },
                        label = { Text(if (inYears) "Tenure (Years)" else "Tenure (Months)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("emi_tenure_input")
                    )
                    FilterChip(
                        selected = !inYears,
                        onClick = { inYears = false },
                        label = { Text("Months") },
                        colors = vanijyaFilterChipColors()
                    )
                    FilterChip(
                        selected = inYears,
                        onClick = { inYears = true },
                        label = { Text("Years") },
                        colors = vanijyaFilterChipColors()
                    )
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth().testTag("emi_result_card")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolResultRow("Monthly EMI", Money(result.monthlyEmiPaise).formatIndian(decimals = decimals), emphasize = true)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToolResultRow("Principal", Money(result.principalPaise).formatIndian(decimals = decimals))
                ToolResultRow("Total Interest", Money(result.totalInterestPaise).formatIndian(decimals = decimals))
                ToolResultRow("Total Payable ($months mo)", Money(result.totalPayablePaise).formatIndian(decimals = decimals))
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { principalRatio },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = EmeraldPrimary,
                    trackColor = MaterialTheme.colorScheme.errorContainer
                )
                Text(
                    text = "Principal ${(principalRatio * 100).toInt()}% • Interest ${100 - (principalRatio * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MarginMarkupCalculatorCard(decimals: Int) {
    var calcMode by remember { mutableIntStateOf(0) } // 0 = Cost & Selling, 1 = Target Margin %, 2 = Target Markup %
    var costText by remember { mutableStateOf("800") }
    var secondText by remember { mutableStateOf("1000") }

    val costPaise = ((costText.toDoubleOrNull() ?: 0.0) * 100.0).roundToLong()
    val secondVal = secondText.toDoubleOrNull() ?: 0.0
    val result = when (calcMode) {
        1 -> BusinessToolsCalculators.calculateSellingForTargetMargin(costPaise, secondVal)
        2 -> BusinessToolsCalculators.calculateSellingForTargetMarkup(costPaise, secondVal)
        else -> BusinessToolsCalculators.calculateFromCostAndSelling(costPaise, (secondVal * 100.0).roundToLong())
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Profit Margin & Markup",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Cost & Price", "Target Margin %", "Target Markup %").forEachIndexed { idx, label ->
                        FilterChip(
                            selected = calcMode == idx,
                            onClick = {
                                calcMode = idx
                                secondText = when (idx) {
                                    1 -> "20"
                                    2 -> "25"
                                    else -> "1000"
                                }
                            },
                            label = { Text(label) },
                            colors = vanijyaFilterChipColors()
                        )
                    }
                }
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Cost Price (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("margin_cost_input")
                )
                OutlinedTextField(
                    value = secondText,
                    onValueChange = { secondText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = {
                        Text(
                            when (calcMode) {
                                1 -> "Target Profit Margin (%)"
                                2 -> "Target Markup (%)"
                                else -> "Selling Price (₹)"
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("margin_second_input")
                )
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth().testTag("margin_result_card")) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolResultRow("Selling Price", Money(result.sellingPaise).formatIndian(decimals = decimals), emphasize = true)
                ToolResultRow("Net Profit", Money(result.profitPaise).formatIndian(decimals = decimals))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToolResultRow("Profit Margin", String.format(Locale.US, "%.2f%%", result.marginPercent))
                ToolResultRow("Markup on Cost", String.format(Locale.US, "%.2f%%", result.markupPercent))
            }
        }
    }
}

@Composable
private fun ToolResultRow(label: String, value: String, emphasize: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodyMedium,
            color = if (emphasize) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = if (emphasize) MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (emphasize) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatRate(rate: Double): String =
    if (rate % 1.0 == 0.0) rate.toInt().toString() else String.format(Locale.US, "%.2f", rate)

private fun formatDecimal(value: Double): String {
    val rounded = String.format(Locale.US, "%.4f", value)
    return rounded.trimEnd('0').trimEnd('.')
}
