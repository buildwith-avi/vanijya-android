package com.example.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.vanijyaEffectiveBottomPadding
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaSwitchColors
import com.example.ui.theme.LocalVanijyaGlass
import com.example.core.pdf.PdfAccentColor
import com.example.core.pdf.PdfTemplate
import com.example.ui.theme.BrandOnDarkSurface
import com.example.ui.theme.CoralError
import com.example.ui.theme.PdfPaperBorder
import com.example.ui.theme.PdfPaperDivider
import com.example.ui.theme.PdfPaperInk
import com.example.ui.theme.PdfPaperMonochromeHeader
import com.example.ui.theme.PdfPaperMonochromeTint
import com.example.ui.theme.PdfPaperMutedInk
import com.example.ui.theme.PdfPaperRowAlt
import com.example.ui.theme.PdfPaperRowLight
import com.example.ui.theme.PdfPaperSurface

/**
 * Reusable glass card grouping related settings rows with an optional section heading above.
 */
@Composable
fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    sectionTitle: String? = null,
    contentPadding: PaddingValues = PaddingValues(vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!sectionTitle.isNullOrBlank()) {
            Text(
                text = sectionTitle.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            contentPadding = contentPadding
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

/**
 * Consistent clickable navigation/action row: min 56dp height, 16sp title, 12sp muted 1-line summary, chevron.
 */
@Composable
fun SettingsRow(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    showChevron: Boolean = true,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null,
    testTag: String? = null,
    onClick: (() -> Unit)? = null
) {
    val highlightBg by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 320),
        label = "settings_row_highlight"
    )
    val baseModifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 56.dp)
        .background(highlightBg)
        .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
        .alpha(if (enabled) 1f else 0.46f)
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!summary.isNullOrBlank()) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingContent != null) {
            trailingContent()
        }
        if (showChevron && onClick != null) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Consistent switch row: min 56dp height, 16sp title, 12sp muted helper line, Material 3 Switch.
 */
@Composable
fun SettingsSwitchRow(
    title: String,
    helperText: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val highlightBg by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 320),
        label = "settings_switch_highlight"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .background(highlightBg)
            .then(if (enabled) Modifier.clickable { onCheckedChange(!checked) } else Modifier)
            .alpha(if (enabled) 1f else 0.46f)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!helperText.isNullOrBlank()) {
                Text(
                    text = helperText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
            colors = vanijyaSwitchColors(),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

/**
 * Consistent dropdown/bottom-sheet picker row for choices of 5 or more options.
 */
@Composable
fun <T> SettingsDropdownRow(
    title: String,
    currentValueLabel: String,
    options: List<Pair<T, String>>,
    selectedValue: T,
    onSelect: (T) -> Unit,
    helperText: String? = null,
    icon: ImageVector? = null,
    highlighted: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null
) {
    var sheetOpen by remember { mutableStateOf(false) }

    SettingsRow(
        title = title,
        summary = if (helperText.isNullOrBlank()) currentValueLabel else "$currentValueLabel • $helperText",
        icon = icon,
        highlighted = highlighted,
        enabled = enabled,
        testTag = testTag,
        onClick = if (enabled) ({ sheetOpen = true }) else null
    )

    if (sheetOpen) {
        GlassSheet(
            onDismissRequest = { sheetOpen = false },
            title = title,
            subtitle = helperText ?: "Select an option"
        ) {
            options.forEachIndexed { idx, (value, label) ->
                val isSelected = value == selectedValue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else Color.Transparent
                        )
                        .clickable {
                            onSelect(value)
                            sheetOpen = false
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("${testTag ?: "dropdown"}_option_$idx"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact colour picker row with a coloured dot and the current colour name.
 */
@Composable
fun SettingsColorRow(
    title: String,
    colorName: String,
    colorInt: Int,
    isBlackAndWhite: Boolean = false,
    helperText: String? = null,
    highlighted: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val summaryText = buildString {
        append(if (isBlackAndWhite) "Black & White print ($colorName)" else colorName)
        if (!helperText.isNullOrBlank()) {
            append(" • ")
            append(helperText)
        }
    }
    SettingsRow(
        title = title,
        summary = summaryText,
        highlighted = highlighted,
        testTag = testTag,
        trailingContent = {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isBlackAndWhite) PdfPaperMonochromeHeader else Color(colorInt))
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = CircleShape
                    )
            )
        },
        onClick = onClick
    )
}

/**
 * Compact segmented/chip selector for 2 to 4 options.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SettingsSegmentedChoiceRow(
    title: String,
    options: List<Pair<T, String>>,
    selectedValue: T,
    onSelected: (T) -> Unit,
    helperText: String? = null,
    highlighted: Boolean = false,
    testTagPrefix: String = "choice"
) {
    val chipColors = vanijyaFilterChipColors()
    val highlightBg by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 320),
        label = "settings_choice_highlight"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(highlightBg)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!helperText.isNullOrBlank()) {
                Text(
                    text = helperText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, label) ->
                val selected = value == selectedValue
                FilterChip(
                    selected = selected,
                    onClick = { onSelected(value) },
                    label = {
                        Text(
                            text = label,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = chipColors,
                    modifier = Modifier.testTag("${testTagPrefix}_${value.toString().lowercase()}")
                )
            }
        }
    }
}

/**
 * Animated collapsible section with remembered open/closed state.
 */
@Composable
fun CollapsibleSection(
    sectionKey: String,
    title: String,
    subtitle: String? = null,
    defaultExpanded: Boolean = false,
    expandedStateMap: MutableMap<String, Boolean>,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val expanded = expandedStateMap[sectionKey] ?: defaultExpanded
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "collapsible_chevron_$sectionKey"
    )

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .clickable { expandedStateMap[sectionKey] = !expanded }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(chevronAngle)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(tween(150))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsRowDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content
                    )
                }
            }
        }
    }
}

/**
 * Reusable sub-screen container with:
 * - Back header (optional in two-pane mode)
 * - Unsaved changes guard ("Discard changes?" dialog on back)
 * - Pinned BottomActionBar (Save + Cancel) ONLY when hasUnsavedChanges == true
 * - Instant "Saved" snackbar host
 */
@Composable
fun SettingsSubScreenScaffold(
    title: String,
    subtitle: String? = null,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    hasUnsavedChanges: Boolean = false,
    onSave: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    screenTestTag: String = "settings_sub_screen",
    headerTrailing: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    var showDiscardDialog by remember { mutableStateOf(false) }

    val attemptBack = {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    if (showBackButton) {
        BackHandler(enabled = true) { attemptBack() }
    }

    val listBottomPad = vanijyaEffectiveBottomPadding(
        includeIme = false,
        extraBottom = 28.dp,
        minSystemInset = 16.dp
    )

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag(screenTestTag),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            VanijyaSnackbarHost(
                hostState = snackbarHostState,
                extraBottomPadding = if (hasUnsavedChanges) 4.dp else 0.dp
            )
        },
        bottomBar = {
            if (hasUnsavedChanges && onSave != null && onCancel != null) {
                BottomActionBar(
                    testTag = "settings_unsaved_bottom_bar"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VanijyaButton(
                            text = "Cancel",
                            isOutlined = true,
                            onClick = onCancel,
                            modifier = Modifier.weight(1f),
                            testTag = "settings_cancel_changes_btn"
                        )
                        VanijyaButton(
                            text = "Save",
                            onClick = onSave,
                            modifier = Modifier.weight(1.3f),
                            testTag = "settings_save_changes_btn"
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sub-screen top header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = attemptBack,
                        modifier = Modifier.testTag("settings_sub_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (headerTrailing != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    headerTrailing()
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = if (hasUnsavedChanges) 24.dp else listBottomPad
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Discard changes?",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "You have unsaved changes on this screen. Going back will discard them.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onCancel?.invoke()
                        onBack()
                    },
                    modifier = Modifier.testTag("settings_discard_confirm_btn")
                ) {
                    Text("Discard", color = CoralError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep editing", color = MaterialTheme.colorScheme.primary)
                }
            }
        )
    }
}

/**
 * Bottom sheet with a 6-colour swatch grid + Black & White toggle + live mini invoice preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoiceAccentColorPickerSheet(
    businessName: String,
    selectedColor: PdfAccentColor,
    blackAndWhite: Boolean,
    selectedTemplate: PdfTemplate,
    onSelectColor: (PdfAccentColor) -> Unit,
    onToggleBlackAndWhite: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    logoUri: String? = null
) {
    val context = LocalContext.current
    val logoBitmap = remember(logoUri) {
        com.example.core.pdf.CompanyMediaProcessor.loadCompanyBitmapSafe(context, logoUri, 128)
    }
    val activeHeaderColor = if (blackAndWhite) PdfPaperMonochromeHeader else Color(selectedColor.colorInt)
    val activeTintColor = if (blackAndWhite) PdfPaperMonochromeTint else Color(selectedColor.colorInt).copy(alpha = 0.12f)

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Invoice Accent Colour",
        subtitle = "Applies to invoices, estimates, challans, receipts & reports"
    ) {
        // Live mini invoice preview
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = PdfPaperSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("invoice_color_mini_preview")
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Header band
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(activeTintColor)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (logoBitmap != null && selectedTemplate != PdfTemplate.LETTERHEAD) {
                        Image(
                            bitmap = logoBitmap.asImageBitmap(),
                            contentDescription = "Business logo preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = businessName.ifBlank { "Shree Ganesh Traders" },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = PdfPaperInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "GSTIN 27AABCS1429B1Z5 • ${selectedTemplate.displayName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = PdfPaperMutedInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "TAX INVOICE",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = activeHeaderColor
                    )
                }

                // Mini table header + 2 sample rows
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(activeHeaderColor)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Item", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = BrandOnDarkSurface)
                    Text("GST", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = BrandOnDarkSurface)
                    Text("Amount", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = BrandOnDarkSurface)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Basmati Rice 25kg", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PdfPaperInk)
                    Text("5%", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = PdfPaperMutedInk)
                    Text("₹ 2,450.00", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold), color = PdfPaperInk)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(activeTintColor)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("GRAND TOTAL", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = activeHeaderColor)
                    Text("₹ 2,572.50", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = activeHeaderColor)
                }
            }
        }

        // 6-colour swatch grid (3 x 2)
        val rows = PdfAccentColor.entries.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { rowSwatches ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowSwatches.forEach { swatch ->
                        val isSelected = selectedColor == swatch && !blackAndWhite
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 0.75.dp,
                                color = if (isSelected) Color(swatch.colorInt) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectColor(swatch) }
                                .testTag("settings_color_swatch_${swatch.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(swatch.colorInt)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "${swatch.displayName} selected",
                                            tint = BrandOnDarkSurface,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = swatch.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsSwitchRow(
            title = "Black and white print",
            helperText = "Uses crisp borders and bold monochrome ink only",
            checked = blackAndWhite,
            onCheckedChange = onToggleBlackAndWhite,
            testTag = "settings_toggle_bw_print"
        )
    }
}

/**
 * Horizontally scrolling template cards with live wireframe preview thumbnails.
 */
@Composable
fun InvoiceTemplateThumbnailStrip(
    selectedTemplate: PdfTemplate,
    accentColorInt: Int,
    blackAndWhite: Boolean,
    onSelectTemplate: (PdfTemplate) -> Unit,
    logoUri: String? = null
) {
    val context = LocalContext.current
    val logoBitmap = remember(logoUri) {
        com.example.core.pdf.CompanyMediaProcessor.loadCompanyBitmapSafe(context, logoUri, 96)
    }
    val accent = if (blackAndWhite) PdfPaperMonochromeHeader else Color(accentColorInt)
    val glass = LocalVanijyaGlass.current

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_template_thumbnail_strip")
    ) {
        items(PdfTemplate.entries, key = { it.name }) { tpl ->
            val selected = tpl == selectedTemplate
            val isThermal = tpl == PdfTemplate.THERMAL_80MM || tpl == PdfTemplate.THERMAL_58MM
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                else glass.cardFill,
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .width(124.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onSelectTemplate(tpl) }
                    .testTag("settings_tpl_${tpl.name.lowercase()}")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Mini document thumbnail
                    Box(
                        modifier = Modifier
                            .width(if (isThermal) 58.dp else 88.dp)
                            .height(104.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(PdfPaperSurface)
                            .border(0.75.dp, PdfPaperBorder, RoundedCornerShape(6.dp))
                            .padding(6.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Top header variation per template (with live business logo when configured)
                            when (tpl) {
                                PdfTemplate.LETTERHEAD -> {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Box(Modifier.fillMaxWidth().height(2.dp).background(accent))
                                }
                                PdfTemplate.MODERN -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(16.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(accent)
                                            .padding(horizontal = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (logoBitmap != null) {
                                            Image(
                                                bitmap = logoBitmap.asImageBitmap(),
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(PdfPaperSurface)
                                            )
                                        }
                                        Box(Modifier.weight(1f).height(4.dp).background(BrandOnDarkSurface.copy(alpha = 0.7f)))
                                    }
                                }
                                PdfTemplate.MINIMAL -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (logoBitmap != null) {
                                            Image(
                                                bitmap = logoBitmap.asImageBitmap(),
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp))
                                            )
                                        }
                                        Box(Modifier.fillMaxWidth(0.55f).height(5.dp).background(PdfPaperMonochromeHeader))
                                    }
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(PdfPaperBorder))
                                }
                                PdfTemplate.THERMAL_80MM, PdfTemplate.THERMAL_58MM -> {
                                    if (logoBitmap != null) {
                                        Image(
                                            bitmap = logoBitmap.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .size(12.dp)
                                                .align(Alignment.CenterHorizontally)
                                                .clip(RoundedCornerShape(2.dp))
                                        )
                                    }
                                    Box(Modifier.fillMaxWidth().height(5.dp).background(PdfPaperMonochromeHeader))
                                    Box(Modifier.fillMaxWidth().height(1.dp).background(PdfPaperDivider))
                                }
                                else -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(12.dp)
                                            .background(accent.copy(alpha = 0.2f))
                                            .padding(horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (logoBitmap != null) {
                                            Image(
                                                bitmap = logoBitmap.asImageBitmap(),
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.size(10.dp).clip(RoundedCornerShape(2.dp))
                                            )
                                        }
                                        Box(Modifier.weight(1f).height(4.dp).background(accent.copy(alpha = 0.55f)))
                                    }
                                    Box(Modifier.fillMaxWidth().height(5.dp).background(accent))
                                }
                            }
                            // Simulated table lines
                            repeat(4) { idx ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (idx == 0) 6.dp else 5.dp)
                                        .background(
                                            if (idx % 2 == 0) PdfPaperRowLight else PdfPaperRowAlt
                                        )
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            // Bottom totals strip
                            Box(
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .fillMaxWidth(0.55f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent)
                            )
                        }
                    }

                    Text(
                        text = tpl.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
