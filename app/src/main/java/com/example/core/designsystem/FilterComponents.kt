package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalVanijyaGlass

/**
 * Single selectable option inside a FilterDropdownChip or FilterSheet.
 */
data class FilterOption(
    val id: String,
    val label: String,
    val count: Int? = null,
    val badgeColor: Color? = null
)

/**
 * Specification for one dropdown/sheet filter in a FilterBar.
 */
data class FilterSpec(
    val key: String,
    val label: String,
    val options: List<FilterOption>,
    val selectedIds: Set<String>,
    val multiSelect: Boolean = false,
    val searchable: Boolean = false,
    val defaultOptionId: String? = null,
    val testTag: String
) {
    val isActive: Boolean
        get() = if (multiSelect) {
            selectedIds.isNotEmpty()
        } else {
            val selected = selectedIds.firstOrNull()
            selected != null && selected != defaultOptionId
        }

    fun activeValueSummary(): String {
        val selectedOptions = options.filter { it.id in selectedIds }
        if (selectedOptions.isEmpty()) return ""
        return if (selectedOptions.size == 1) {
            selectedOptions.first().label
        } else {
            "${selectedOptions.first().label} +${selectedOptions.size - 1}"
        }
    }
}

/**
 * Reusable compact filter dropdown chip:
 * - Inactive: "Label ▾"
 * - Active: highlighted accent pill showing "Label: Value" + small clear (×) button.
 * - Short single-select lists open an anchored DropdownMenu with checkmark & optional count badges.
 * - Searchable or multi-select lists open a GlassSheet with search, checkboxes, and Apply/Clear.
 */
@Composable
fun FilterDropdownChip(
    spec: FilterSpec,
    onSelectionChange: (Set<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalVanijyaGlass.current
    var dropdownExpanded by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }

    val isActive = spec.isActive
    val displayText = if (isActive) {
        "${spec.label}: ${spec.activeValueSummary()}"
    } else {
        spec.label
    }

    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        glass.pillFill
    }
    val contentColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    } else {
        glass.borderGradientStart
    }

    Box(modifier = modifier) {
        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .defaultMinSize(minHeight = 40.dp)
                .clip(RoundedCornerShape(999.dp))
                .semantics {
                    stateDescription = if (isActive) {
                        "Active filter: ${spec.activeValueSummary()}"
                    } else {
                        "Not filtered"
                    }
                }
                .clickable(role = Role.Button) {
                    if (spec.searchable || spec.multiSelect) {
                        sheetOpen = true
                    } else {
                        dropdownExpanded = true
                    }
                }
                .testTag(spec.testTag)
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 12.dp,
                    end = if (isActive) 6.dp else 10.dp,
                    top = 7.dp,
                    bottom = 7.dp
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 13.sp
                    ),
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )

                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                            .clickable {
                                val resetSet = if (!spec.multiSelect && spec.defaultOptionId != null) {
                                    setOf(spec.defaultOptionId)
                                } else {
                                    emptySet()
                                }
                                onSelectionChange(resetSet)
                            }
                            .testTag("${spec.testTag}_clear"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear ${spec.label}",
                            tint = contentColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Open ${spec.label}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Anchored single-select DropdownMenu for short lists
        if (!spec.searchable && !spec.multiSelect) {
            DropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false },
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.testTag("${spec.testTag}_menu")
            ) {
                spec.options.forEach { option ->
                    val isSelected = option.id in spec.selectedIds ||
                        (spec.selectedIds.isEmpty() && option.id == spec.defaultOptionId)
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (option.count != null) {
                                    Spacer(modifier = Modifier.width(10.dp))
                                    FilterCountBadge(
                                        count = option.count,
                                        accentColor = option.badgeColor
                                    )
                                }
                            }
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        onClick = {
                            dropdownExpanded = false
                            onSelectionChange(setOf(option.id))
                        },
                        modifier = Modifier.testTag("${spec.testTag}_option_${option.id}")
                    )
                }
            }
        }
    }

    // Searchable / Multi-select GlassSheet for long lists
    if (sheetOpen) {
        SearchableFilterPickerSheet(
            spec = spec,
            onDismiss = { sheetOpen = false },
            onApply = { updated ->
                onSelectionChange(updated)
                sheetOpen = false
            }
        )
    }
}

@Composable
private fun FilterCountBadge(
    count: Int,
    accentColor: Color? = null
) {
    val bg = (accentColor ?: MaterialTheme.colorScheme.primary).copy(alpha = 0.14f)
    val fg = accentColor ?: MaterialTheme.colorScheme.primary
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun SearchableFilterPickerSheet(
    spec: FilterSpec,
    onDismiss: () -> Unit,
    onApply: (Set<String>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var draftSelection by remember(spec.selectedIds) { mutableStateOf(spec.selectedIds) }

    val visibleOptions = remember(spec.options, query) {
        if (query.isBlank()) spec.options
        else spec.options.filter { it.label.contains(query.trim(), ignoreCase = true) }
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = spec.label,
        subtitle = if (spec.multiSelect) "Select one or more options" else "Choose an option",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton(
                        text = "Reset",
                        onClick = {
                            val resetSet = if (!spec.multiSelect && spec.defaultOptionId != null) {
                                setOf(spec.defaultOptionId)
                            } else {
                                emptySet()
                            }
                            onApply(resetSet)
                        },
                        isOutlined = true,
                        modifier = Modifier.weight(1f),
                        testTag = "${spec.testTag}_picker_reset"
                    )
                    VanijyaButton(
                        text = "Apply",
                        onClick = { onApply(draftSelection) },
                        modifier = Modifier.weight(1f),
                        testTag = "${spec.testTag}_picker_apply"
                    )
                }
            }
        }
    ) {
        if (spec.searchable) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search ${spec.label.lowercase()}") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = vanijyaTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${spec.testTag}_picker_search")
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(visibleOptions, key = { it.id }) { opt ->
                val selected = opt.id in draftSelection ||
                    (!spec.multiSelect && draftSelection.isEmpty() && opt.id == spec.defaultOptionId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (spec.multiSelect) {
                                draftSelection = if (opt.id in draftSelection) {
                                    draftSelection - opt.id
                                } else {
                                    draftSelection + opt.id
                                }
                            } else {
                                draftSelection = setOf(opt.id)
                                onApply(setOf(opt.id))
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("${spec.testTag}_option_${opt.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (spec.multiSelect) {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { checked ->
                                draftSelection = if (checked) draftSelection + opt.id else draftSelection - opt.id
                            },
                            colors = vanijyaCheckboxColors()
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    } else if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = opt.label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (opt.count != null) {
                        FilterCountBadge(count = opt.count, accentColor = opt.badgeColor)
                    }
                }
            }
        }
    }
}

/**
 * Reusable compact single-row FilterBar:
 * - "Filters" icon button with active count badge opening FilterSheet
 * - Horizontally scrollable compact FilterDropdownChips
 * - "Clear all" text button whenever any filter is active
 * - Result summary line directly underneath
 */
@Composable
fun FilterBar(
    filters: List<FilterSpec>,
    onFilterChange: (String, Set<String>) -> Unit,
    onClearAll: () -> Unit,
    resultSummary: String,
    testTagPrefix: String,
    modifier: Modifier = Modifier,
    onOpenFilterSheet: (() -> Unit)? = null
) {
    val glass = LocalVanijyaGlass.current
    val activeCount = filters.count { it.isActive }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_filter_bar"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onOpenFilterSheet != null) {
                val hasActive = activeCount > 0
                Surface(
                    color = if (hasActive) MaterialTheme.colorScheme.primaryContainer else glass.pillFill,
                    contentColor = if (hasActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (hasActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.72f) else glass.borderGradientStart
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenFilterSheet)
                        .testTag("${testTagPrefix}_open_sheet_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "All filters",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Filters",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        if (activeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .testTag("${testTagPrefix}_active_count_badge"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (activeCount > 0) {
                TextButton(
                    onClick = onClearAll,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .testTag("${testTagPrefix}_clear_all_btn")
                ) {
                    Text(
                        text = "Clear all",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            filters.forEach { spec ->
                FilterDropdownChip(
                    spec = spec,
                    onSelectionChange = { updated -> onFilterChange(spec.key, updated) }
                )
            }
        }

        // Result count line underneath
        Text(
            text = resultSummary,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .testTag("${testTagPrefix}_result_summary")
        )
    }
}

/**
 * Reusable "All Filters" GlassSheet containing every filter dropdown/selector with Reset & Apply pinned in BottomActionBar.
 */
@Composable
fun FilterSheet(
    title: String,
    filters: List<FilterSpec>,
    onApply: (Map<String, Set<String>>) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    testTagPrefix: String
) {
    var draftMap by remember(filters) {
        mutableStateOf(filters.associate { it.key to it.selectedIds })
    }

    val draftSpecs = remember(filters, draftMap) {
        filters.map { spec ->
            spec.copy(selectedIds = draftMap[spec.key] ?: spec.selectedIds)
        }
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = "Refine list with multiple filters",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton(
                        text = "Reset",
                        onClick = {
                            onReset()
                            onDismiss()
                        },
                        isOutlined = true,
                        modifier = Modifier.weight(1f),
                        testTag = "${testTagPrefix}_sheet_reset_btn"
                    )
                    VanijyaButton(
                        text = "Apply",
                        onClick = {
                            onApply(draftMap)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "${testTagPrefix}_sheet_apply_btn"
                    )
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_filter_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            draftSpecs.forEachIndexed { idx, spec ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FilterDropdownChip(
                        spec = spec.copy(testTag = "${spec.testTag}_sheet"),
                        onSelectionChange = { updated ->
                            draftMap = draftMap + (spec.key to updated)
                        }
                    )
                }
                if (idx < draftSpecs.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
            }
        }
    }
}
