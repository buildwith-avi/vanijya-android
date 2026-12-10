package com.example.feature.cash

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BankAccountEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Money
import com.example.core.model.Step7B1Constants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.VioletPrimary

/**
 * Owner Capital & Drawings summary card embedded inside Cash & Bank hub.
 * Drawings reduce Owner's Capital and NEVER reduce Business Profit on Profit & Loss.
 */
@Composable
fun OwnerCapitalDrawingsCard(
    capitalEntries: List<CapitalEntryEntity>,
    decimals: Int,
    hideAmounts: Boolean,
    onAddCapital: () -> Unit,
    onAddDrawing: () -> Unit,
    onDeleteEntry: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = remember(capitalEntries) {
        capitalEntries.filter { !it.isDeleted }.sortedByDescending { it.entryDateMs }
    }
    val totalIntroduced = remember(active) {
        active.filter { it.entryType == Step7B1Constants.CAPITAL_INTRODUCED }.sumOf { it.amountPaise }
    }
    val totalDrawings = remember(active) {
        active.filter { it.entryType == Step7B1Constants.DRAWINGS }.sumOf { it.amountPaise }
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("owner_capital_drawings_card"),
        cornerRadius = 22.dp,
        accentTint = VioletPrimary,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = "Owner Capital and Drawings",
                    tint = VioletPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Owner Capital & Drawings",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Drawings reduce Owner's Capital, never Business Profit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Capital Introduced", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(
                    amount = Money(totalIntroduced),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = EmeraldPrimary,
                    decimals = decimals,
                    masked = hideAmounts
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text("Owner Drawings", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(
                    amount = Money(totalDrawings),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = AmberSale,
                    decimals = decimals,
                    masked = hideAmounts
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VanijyaButton(
                text = "Capital In",
                icon = Icons.Default.ArrowDownward,
                isOutlined = true,
                onClick = onAddCapital,
                modifier = Modifier.weight(1f),
                testTag = "owner_capital_in_btn"
            )
            VanijyaButton(
                text = "Drawings",
                icon = Icons.Default.ArrowUpward,
                isOutlined = true,
                onClick = onAddDrawing,
                modifier = Modifier.weight(1f),
                testTag = "owner_drawings_btn"
            )
        }

        if (active.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(Modifier.height(6.dp))
            active.take(4).forEach { entry ->
                val isCapital = entry.entryType == Step7B1Constants.CAPITAL_INTRODUCED
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("capital_entry_row_${entry.id}"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusChip(status = if (isCapital) "Capital" else "Drawing")
                            Text(
                                text = entry.category.ifBlank { if (isCapital) "Capital Introduced" else "Personal Withdrawal" },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = buildString {
                                append(CashBankUiUtils.formatDateShort(entry.entryDateMs))
                                append(" • ")
                                append(if (entry.paymentMode == "BANK") entry.bankAccountName.ifBlank { "Bank" } else "Cash")
                                if (entry.note.isNotBlank()) {
                                    append(" • ")
                                    append(entry.note)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AmountText(
                            amount = Money(entry.amountPaise),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isCapital) EmeraldPrimary else CoralError,
                            decimals = decimals,
                            masked = hideAmounts
                        )
                        IconButton(
                            onClick = { onDeleteEntry(entry.id) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("capital_entry_delete_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete capital entry",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerCapitalEntrySheet(
    initialEntryType: String,
    bankAccounts: List<BankAccountEntity>,
    onDismiss: () -> Unit,
    onSave: (
        entryType: String,
        amountPaise: Long,
        entryDateMs: Long,
        paymentMode: String,
        bankAccountId: String,
        bankAccountName: String,
        category: String,
        note: String
    ) -> Unit
) {
    val glass = LocalVanijyaGlass.current
    val fieldColors = vanijyaTextFieldColors()
    val activeBanks = remember(bankAccounts) { bankAccounts.filter { !it.isDeleted && it.isActive } }

    var entryType by rememberSaveable(initialEntryType) { mutableStateOf(initialEntryType) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var paymentMode by rememberSaveable { mutableStateOf("CASH") }
    var selectedBankId by rememberSaveable { mutableStateOf(activeBanks.firstOrNull()?.id.orEmpty()) }
    var drawingCategory by rememberSaveable { mutableStateOf(Step7B1Constants.drawingCategories.first()) }
    var noteText by rememberSaveable { mutableStateOf("") }

    val isCapital = entryType == Step7B1Constants.CAPITAL_INTRODUCED

    GlassSheet(
        onDismissRequest = onDismiss,
        title = if (isCapital) "Capital Introduced" else "Owner Drawings",
        subtitle = if (isCapital) {
            "Record owner funds invested into the business"
        } else {
            "Record owner personal withdrawals (reduces Owner's Capital only)"
        }
    ) {
        // Type Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                Step7B1Constants.CAPITAL_INTRODUCED to "Capital Introduced",
                Step7B1Constants.DRAWINGS to "Drawings"
            ).forEach { (typeVal, label) ->
                val selected = entryType == typeVal
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else glass.pillFill,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else glass.borderGradientStart
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { entryType = typeVal }
                        .testTag("capital_type_${typeVal.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Accounting rule note
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Accounting rule",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Drawings reduce Owner's Capital on the Balance Sheet and are never counted as a business expense in Profit & Loss.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it },
            label = { Text("Amount (₹)") },
            singleLine = true,
            colors = fieldColors,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("capital_amount_input")
        )

        Spacer(Modifier.height(10.dp))

        // Mode: Cash or Bank
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterDropdownChip(
                spec = FilterSpec(
                    key = "capital_mode",
                    label = "Mode",
                    options = listOf(FilterOption("CASH", "Cash"), FilterOption("BANK", "Bank Account")),
                    selectedIds = setOf(paymentMode),
                    defaultOptionId = "CASH",
                    testTag = "capital_mode_dropdown"
                ),
                onSelectionChange = { ids -> ids.firstOrNull()?.let { paymentMode = it } }
            )
            if (paymentMode == "BANK" && activeBanks.isNotEmpty()) {
                FilterDropdownChip(
                    spec = FilterSpec(
                        key = "capital_bank",
                        label = "Bank",
                        options = activeBanks.map { FilterOption(it.id, it.accountName) },
                        selectedIds = setOf(selectedBankId.ifBlank { activeBanks.first().id }),
                        defaultOptionId = activeBanks.first().id,
                        testTag = "capital_bank_dropdown"
                    ),
                    onSelectionChange = { ids -> ids.firstOrNull()?.let { selectedBankId = it } }
                )
            }
        }

        if (!isCapital) {
            Spacer(Modifier.height(10.dp))
            FilterDropdownChip(
                spec = FilterSpec(
                    key = "drawing_category",
                    label = "Category",
                    options = Step7B1Constants.drawingCategories.map { FilterOption(it, it) },
                    selectedIds = setOf(drawingCategory),
                    defaultOptionId = Step7B1Constants.drawingCategories.first(),
                    testTag = "capital_drawing_category_dropdown"
                ),
                onSelectionChange = { ids -> ids.firstOrNull()?.let { drawingCategory = it } }
            )
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            label = { Text("Note / Reference (optional)") },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("capital_note_input")
        )

        Spacer(Modifier.height(14.dp))

        val parsedPaise = CashBankUiUtils.parseRupeesToPaise(amountText)
        VanijyaButton(
            text = if (isCapital) "Save Capital Entry" else "Save Drawing Entry",
            enabled = parsedPaise > 0L,
            onClick = {
                val chosenBank = if (paymentMode == "BANK") {
                    activeBanks.firstOrNull { it.id == selectedBankId } ?: activeBanks.firstOrNull()
                } else null
                onSave(
                    entryType,
                    parsedPaise,
                    System.currentTimeMillis(),
                    if (chosenBank != null) "BANK" else "CASH",
                    chosenBank?.id.orEmpty(),
                    chosenBank?.accountName.orEmpty(),
                    if (isCapital) "Capital Introduced" else drawingCategory,
                    noteText.trim()
                )
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "capital_save_btn"
        )
    }
}
