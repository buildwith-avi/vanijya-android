package com.example.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.Validators

/**
 * Reusable searchable Indian State / UT / Export Territory picker field for Vanijya.
 *
 * - Always starts blank when [stateCode] is empty (shows "Select state" placeholder, never pre-selects).
 * - Displays chosen state with its 2-digit GST code, e.g. "West Bengal (19)".
 * - Supports a clear (x) button when selected.
 * - Shows required-field inline error ("Select your state") when [errorText] is provided.
 * - Shows a GSTIN mismatch warning chip ("State does not match GSTIN") when [gstinForMismatchCheck]
 *   has a valid 2-digit state code that differs from [stateCode].
 */
@Composable
fun StatePickerField(
    stateCode: String,
    stateName: String,
    onStateSelected: (code: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "State",
    placeholder: String = "Select state",
    supportingText: String? = null,
    errorText: String? = null,
    gstinForMismatchCheck: String = "",
    includeOtherTerritory: Boolean = false,
    includeOtherCountry: Boolean = false,
    allowClear: Boolean = true,
    enabled: Boolean = true,
    testTagPrefix: String = "state_picker"
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val displayValue = remember(stateCode, stateName) {
        Validators.formatStateDisplay(stateCode, stateName)
    }
    val hasGstinMismatch = remember(gstinForMismatchCheck, stateCode) {
        Validators.hasGstinStateMismatch(gstinForMismatchCheck, stateCode)
    }
    val gstinState = remember(gstinForMismatchCheck) {
        Validators.extractStateFromGstin(gstinForMismatchCheck)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            val isBlank = displayValue.isEmpty()
            val baseColors = vanijyaTextFieldColors()
            OutlinedTextField(
                value = if (isBlank) placeholder else displayValue,
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                label = { Text(label) },
                singleLine = true,
                isError = !errorText.isNullOrBlank() || hasGstinMismatch,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (!errorText.isNullOrBlank() || hasGstinMismatch) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (allowClear && enabled && stateCode.isNotBlank()) {
                            IconButton(
                                onClick = { onStateSelected("", "") },
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("${testTagPrefix}_clear")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear state",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = { if (enabled) sheetOpen = true },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("${testTagPrefix}_open_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Open state picker",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                supportingText = if (!errorText.isNullOrBlank() || !supportingText.isNullOrBlank()) {
                    {
                        Text(
                            text = errorText ?: supportingText.orEmpty(),
                            color = if (!errorText.isNullOrBlank()) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                } else {
                    null
                },
                colors = if (isBlank) {
                    baseColors.copy(
                        focusedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    baseColors
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_field")
            )

            // Full-field click overlay excluding trailing icon area so tapping the text area opens the sheet cleanly
            if (enabled) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(end = if (allowClear && stateCode.isNotBlank()) 96.dp else 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = placeholder
                        ) { sheetOpen = true }
                        .testTag("${testTagPrefix}_trigger")
                )
            }
        }

        if (hasGstinMismatch) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = gstinState != null) {
                        gstinState?.let { onStateSelected(it.code, it.name) }
                    }
                    .testTag("${testTagPrefix}_gstin_mismatch")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = "State mismatch warning",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "State does not match GSTIN",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        if (gstinState != null) {
                            Text(
                                text = "Tap to use ${gstinState.name} (${gstinState.code}) from GSTIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (sheetOpen) {
        StatePickerSheet(
            selectedStateCode = stateCode,
            includeOtherTerritory = includeOtherTerritory,
            includeOtherCountry = includeOtherCountry,
            allowClear = allowClear && stateCode.isNotBlank(),
            title = if (label.isNotBlank()) "Select $label" else "Select state",
            onSelect = { code, name ->
                onStateSelected(code, name)
                sheetOpen = false
            },
            onDismiss = { sheetOpen = false },
            testTagPrefix = testTagPrefix
        )
    }
}

/**
 * Reusable searchable bottom-sheet state list backed by [GlassSheet].
 * Never pre-selects any item when [selectedStateCode] is blank.
 */
@Composable
fun StatePickerSheet(
    selectedStateCode: String,
    onSelect: (code: String, name: String) -> Unit,
    onDismiss: () -> Unit,
    title: String = "Select state",
    subtitle: String = "Search by state name or 2-digit GST code",
    includeOtherTerritory: Boolean = false,
    includeOtherCountry: Boolean = false,
    allowClear: Boolean = false,
    supplierStateCodeHint: String = "",
    testTagPrefix: String = "state_picker"
) {
    var query by rememberSaveable { mutableStateOf("") }
    val allStates = remember(includeOtherTerritory, includeOtherCountry) {
        Validators.statePickerOptions(
            includeOtherTerritory = includeOtherTerritory,
            includeOtherCountry = includeOtherCountry
        )
    }
    val filtered = remember(allStates, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            allStates
        } else {
            allStates.filter { st ->
                st.name.contains(q, ignoreCase = true) || st.code.contains(q, ignoreCase = true)
            }
        }
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("${testTagPrefix}_sheet"),
        title = title,
        subtitle = subtitle
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search state or GST code (e.g. West Bengal, 19)") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search state"
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = { query = "" },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = vanijyaTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_search")
            )

            if (allowClear && selectedStateCode.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable { onSelect("", "") }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("${testTagPrefix}_sheet_clear"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Clear state selection",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching state or territory found",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .testTag("${testTagPrefix}_list"),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.code }) { state ->
                        val isSelected = selectedStateCode.isNotBlank() && selectedStateCode == state.code
                        val rowShape = RoundedCornerShape(12.dp)
                        val taxHint = when {
                            supplierStateCodeHint.isBlank() -> null
                            state.code == Validators.OTHER_COUNTRY.code -> "Export"
                            state.code == supplierStateCodeHint -> "Intra-state (CGST + SGST)"
                            else -> "Inter-state (IGST)"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(rowShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                    },
                                    shape = rowShape
                                )
                                .clickable { onSelect(state.code, state.name) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("${testTagPrefix}_option_${state.code}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${state.name} (${state.code})",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (taxHint != null) {
                                    Text(
                                        text = taxHint,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}
