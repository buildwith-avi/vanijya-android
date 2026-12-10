package com.example.feature.items

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemEntity
import com.example.core.database.ProductionEntryEntity
import com.example.core.database.ProductionMaterialEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Money
import com.example.core.model.StockCostingMethod
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private data class DraftRawMaterialRow(
    val id: String = UUID.randomUUID().toString(),
    val itemId: String,
    val itemName: String,
    val unit: String,
    val unitCostPaise: Long,
    val availableQty: Long,
    val qtyText: String = "1"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductionAssemblyScreen(
    activeCompany: CompanyEntity?,
    items: List<ItemEntity>,
    productionEntries: List<ProductionEntryEntity>,
    productionMaterials: List<ProductionMaterialEntity>,
    costingMethod: StockCostingMethod,
    hideAmounts: Boolean = false,
    decimals: Int = 2,
    onRecordProductionEntry: (ProductionEntryEntity, List<ProductionMaterialEntity>) -> Unit,
    onBack: () -> Unit
) {
    val activeProducts = remember(items) {
        items.filter { !it.isDeleted && it.itemType == "PRODUCT" }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    var finishedItemId by remember(activeProducts) {
        mutableStateOf(activeProducts.firstOrNull()?.id ?: "")
    }
    val finishedItem = activeProducts.firstOrNull { it.id == finishedItemId }

    var producedQtyText by remember { mutableStateOf("10") }
    var overheadRupeesText by remember { mutableStateOf("0") }
    var notesText by remember { mutableStateOf("") }
    var errorBanner by remember { mutableStateOf<String?>(null) }
    var successBanner by remember { mutableStateOf<String?>(null) }

    val rawMaterials = remember(activeProducts) {
        mutableStateListOf<DraftRawMaterialRow>().apply {
            val defaultRaw = activeProducts.drop(1).firstOrNull() ?: activeProducts.firstOrNull()
            if (defaultRaw != null) {
                add(
                    DraftRawMaterialRow(
                        itemId = defaultRaw.id,
                        itemName = defaultRaw.name,
                        unit = defaultRaw.primaryUnit,
                        unitCostPaise = defaultRaw.purchasePricePaise.coerceAtLeast(0L),
                        availableQty = defaultRaw.currentStockQty,
                        qtyText = "2"
                    )
                )
            }
        }
    }

    val producedQty = (producedQtyText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
    val overheadPaise = (overheadRupeesText.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 100L
    val totalMaterialCostPaise = rawMaterials.sumOf { row ->
        val q = (row.qtyText.toLongOrNull() ?: 0L).coerceAtLeast(0L)
        q * row.unitCostPaise
    }
    val totalProductionCostPaise = totalMaterialCostPaise + overheadPaise
    val finishedUnitCostPaise = if (producedQty > 0L) {
        (totalProductionCostPaise + (producedQty / 2L)) / producedQty
    } else {
        0L
    }

    GlassSubScreen(
        title = "Production / Assembly",
        subtitle = "Convert raw materials into finished goods (${costingMethod.label})",
        onBack = onBack,
        screenTestTag = "production_assembly_screen",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!errorBanner.isNullOrBlank()) {
                item {
                    Surface(
                        color = CoralError.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorBanner!!,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = CoralError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            if (!successBanner.isNullOrBlank()) {
                item {
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = successBanner!!,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // 1. Finished Good Output Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    accentTint = EmeraldPrimary,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "Finished Good Output",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (activeProducts.isEmpty()) {
                        Text(
                            text = "Add product items in Stock first to record production.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeProducts.forEach { prod ->
                                FilterChip(
                                    selected = prod.id == finishedItemId,
                                    onClick = { finishedItemId = prod.id },
                                    label = { Text("${prod.name} (${prod.currentStockQty} ${prod.primaryUnit})") },
                                    colors = vanijyaFilterChipColors(),
                                    modifier = Modifier.testTag("production_fg_${prod.id}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = producedQtyText,
                            onValueChange = { producedQtyText = it.filter(Char::isDigit).take(7) },
                            label = { Text("Produced Qty (${finishedItem?.primaryUnit ?: "PCS"})") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("production_qty_input")
                        )
                        OutlinedTextField(
                            value = overheadRupeesText,
                            onValueChange = { overheadRupeesText = it.filter(Char::isDigit).take(8) },
                            label = { Text("Labour / Overhead (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("production_overhead_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = notesText,
                        onValueChange = { notesText = it },
                        label = { Text("Batch / Assembly Notes (Optional)") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 2. Raw Materials Consumed Card
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    accentTint = PurchaseBlue,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Raw Materials Consumed (${rawMaterials.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (activeProducts.isNotEmpty()) {
                            VanijyaButton(
                                text = "Add Material",
                                icon = Icons.Default.Add,
                                isOutlined = true,
                                onClick = {
                                    val candidate = activeProducts.firstOrNull { p ->
                                        p.id != finishedItemId && rawMaterials.none { it.itemId == p.id }
                                    } ?: activeProducts.first()
                                    rawMaterials.add(
                                        DraftRawMaterialRow(
                                            itemId = candidate.id,
                                            itemName = candidate.name,
                                            unit = candidate.primaryUnit,
                                            unitCostPaise = candidate.purchasePricePaise.coerceAtLeast(0L),
                                            availableQty = candidate.currentStockQty,
                                            qtyText = "1"
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("production_add_material_btn")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    rawMaterials.forEachIndexed { idx, row ->
                        val qtyVal = row.qtyText.toLongOrNull() ?: 0L
                        val rowCost = qtyVal * row.unitCostPaise
                        val isShort = qtyVal > row.availableQty
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeProducts.forEach { prod ->
                                    FilterChip(
                                        selected = row.itemId == prod.id,
                                        onClick = {
                                            rawMaterials[idx] = row.copy(
                                                itemId = prod.id,
                                                itemName = prod.name,
                                                unit = prod.primaryUnit,
                                                unitCostPaise = prod.purchasePricePaise.coerceAtLeast(0L),
                                                availableQty = prod.currentStockQty
                                            )
                                        },
                                        label = { Text(prod.name.take(20)) },
                                        colors = vanijyaFilterChipColors()
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = row.qtyText,
                                    onValueChange = { rawMaterials[idx] = row.copy(qtyText = it.filter(Char::isDigit).take(7)) },
                                    label = { Text("Qty (${row.unit})") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = vanijyaTextFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                Column(modifier = Modifier.weight(1.2f)) {
                                    Text(
                                        text = "On hand: ${row.availableQty} ${row.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isShort) CoralError else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    AmountText(
                                        amount = Money(rowCost),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        masked = hideAmounts,
                                        decimals = decimals
                                    )
                                }
                                if (rawMaterials.size > 1) {
                                    IconButton(
                                        onClick = { rawMaterials.removeAt(idx) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Remove material",
                                            tint = CoralError
                                        )
                                    }
                                }
                            }
                            if (idx < rawMaterials.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }

            // 3. Computed Cost Breakdown
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    accentTint = VioletPrimary,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "Computed Unit Cost Summary",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CostRow("Raw Materials Cost", Money(totalMaterialCostPaise), hideAmounts, decimals)
                    CostRow("Overhead / Labour", Money(overheadPaise), hideAmounts, decimals)
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    CostRow("Total Production Cost", Money(totalProductionCostPaise), hideAmounts, decimals, bold = true)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Finished Unit Cost (${finishedItem?.primaryUnit ?: "Unit"})",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary
                        )
                        AmountText(
                            amount = Money(finishedUnitCostPaise),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = EmeraldPrimary,
                            masked = hideAmounts,
                            decimals = decimals
                        )
                    }
                }
            }

            // 4. Recent Production History
            val activeEntries = productionEntries.filter { !it.isDeleted }
            if (activeEntries.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Production Entries (${activeEntries.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(activeEntries, key = { it.id }) { entry ->
                    val mats = productionMaterials.filter { it.productionEntryId == entry.id && !it.isDeleted }
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("production_history_${entry.voucherNumber}"),
                        cornerRadius = 18.dp,
                        accentTint = AmberSale,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.voucherNumber} • ${entry.finishedItemName}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${dateFmt.format(Date(entry.productionDate))} • Produced +${entry.outputQty} ${entry.outputUnit} • ${mats.size} raw material(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusChip(status = "Completed")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Unit Cost: ${Money(entry.unitCostPaise).formatIndian(decimals = decimals, masked = hideAmounts)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary
                            )
                            AmountText(
                                amount = Money(entry.totalCostPaise),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                masked = hideAmounts,
                                decimals = decimals
                            )
                        }
                    }
                }
            }
        }

        BottomActionBar {
            VanijyaButton(
                text = "Save Production Entry",
                icon = Icons.Default.Factory,
                onClick = {
                    errorBanner = null
                    val fg = finishedItem
                    if (fg == null) {
                        errorBanner = "Please select a finished good item."
                        return@VanijyaButton
                    }
                    if (producedQty <= 0L) {
                        errorBanner = "Produced quantity must be greater than zero."
                        return@VanijyaButton
                    }
                    val validMaterials = rawMaterials.mapNotNull { r ->
                        val q = r.qtyText.toLongOrNull() ?: 0L
                        if (r.itemId.isNotBlank() && q > 0L) r to q else null
                    }
                    if (validMaterials.isEmpty()) {
                        errorBanner = "Add at least one raw material with quantity > 0."
                        return@VanijyaButton
                    }
                    val now = System.currentTimeMillis()
                    val companyId = activeCompany?.id ?: "local"
                    val entryId = UUID.randomUUID().toString()
                    val voucherNo = "PRD/26-27/${(productionEntries.size + 1).toString().padStart(4, '0')}"

                    val entry = ProductionEntryEntity(
                        id = entryId,
                        companyId = companyId,
                        voucherNumber = voucherNo,
                        productionDate = now,
                        finishedItemId = fg.id,
                        finishedItemName = fg.name,
                        outputQty = producedQty,
                        outputUnit = fg.primaryUnit,
                        totalMaterialCostPaise = totalMaterialCostPaise,
                        overheadCostPaise = overheadPaise,
                        totalCostPaise = totalProductionCostPaise,
                        unitCostPaise = finishedUnitCostPaise,
                        notes = notesText.trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                    val matEntities = validMaterials.map { (row, q) ->
                        ProductionMaterialEntity(
                            id = UUID.randomUUID().toString(),
                            companyId = companyId,
                            productionEntryId = entryId,
                            rawItemId = row.itemId,
                            rawItemName = row.itemName,
                            consumedQty = q,
                            unit = row.unit,
                            unitCostPaise = row.unitCostPaise,
                            totalCostPaise = q * row.unitCostPaise,
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                    onRecordProductionEntry(entry, matEntities)
                    notesText = ""
                    overheadRupeesText = "0"
                    successBanner = "Recorded $voucherNo • Produced $producedQty ${fg.primaryUnit} of ${fg.name} @ ${Money(finishedUnitCostPaise).formatIndian(decimals = decimals)}"
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("production_save_btn")
            )
        }
    }
}

@Composable
private fun CostRow(
    label: String,
    amount: Money,
    hideAmounts: Boolean,
    decimals: Int,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        AmountText(
            amount = amount,
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            else MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            masked = hideAmounts,
            decimals = decimals
        )
    }
}
