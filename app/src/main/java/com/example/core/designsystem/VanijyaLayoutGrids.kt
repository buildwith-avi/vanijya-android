package com.example.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandOnDarkSurface
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.VioletPrimary

/**
 * Converts internal GST mode codes (e.g. REGULAR_GST, COMPOSITION, NON_GST) to plain-language labels.
 */
fun friendlyGstModeLabel(raw: String?): String = when (raw?.trim()?.uppercase()) {
    "REGULAR_GST", "REGULAR" -> "Regular GST"
    "COMPOSITION", "COMPOSITION_GST" -> "Composition"
    "NON_GST", "UNREGISTERED", "NONE", "" -> "Non-GST"
    else -> friendlyEnumLabel(raw)
}

/**
 * Converts internal payment mode tokens (e.g. BANK_NEFT, BANK_TRANSFER) to plain-language labels.
 */
fun friendlyPaymentModeLabel(raw: String?): String = when (raw?.trim()?.uppercase()) {
    "CASH" -> "Cash"
    "UPI" -> "UPI"
    "CARD" -> "Card"
    "BANK", "BANK_TRANSFER", "BANK_NEFT", "NEFT", "RTGS", "IMPS" -> "Bank transfer"
    "CHEQUE", "CHECK" -> "Cheque"
    "SPLIT" -> "Split"
    else -> friendlyEnumLabel(raw)
}

/**
 * Fallback formatter converting SNAKE_CASE enum identifiers into plain readable labels.
 */
fun friendlyEnumLabel(raw: String?): String {
    val clean = raw?.trim().orEmpty()
    if (clean.isEmpty()) return ""
    if (!clean.contains('_') && clean.any { it.isLowerCase() }) return clean
    return clean.split('_')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
            when (word.uppercase()) {
                "GST", "GSTIN", "HSN", "SAC", "UPI", "EMI", "ITR", "TDS", "TCS", "PF", "ESI", "PT", "CA", "PDF", "CSV", "FY", "PO", "SO", "RCM", "ITC" -> word.uppercase()
                else -> word.lowercase().replaceFirstChar { it.uppercase() }
            }
        }
}

/**
 * Equal-width segmented tab bar (Change 2):
 * - When [tabs] has 4 or fewer items, every segment shares the full width equally.
 * - When [tabs] has more than 4 items, segments scroll horizontally with a consistent minimum width
 *   and the selected segment automatically scrolls into view.
 * - Text is always single-line and centred.
 */
@Composable
fun EqualSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "equal_segment"
) {
    val glass = LocalVanijyaGlass.current
    val shape = RoundedCornerShape(16.dp)
    val itemShape = RoundedCornerShape(12.dp)

    if (tabs.size <= 4) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(glass.pillFill)
                .border(1.dp, glass.borderGradientStart, shape)
                .padding(4.dp)
                .testTag("${testTagPrefix}_bar"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(itemShape)
                        .background(if (selected) VioletPrimary else Color.Transparent)
                        .clickable { onTabSelected(idx) }
                        .padding(horizontal = if (tabs.size >= 4) 3.dp else 6.dp, vertical = 8.dp)
                        .testTag("${testTagPrefix}_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = if (tabs.size >= 4) 11.sp else 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) BrandOnDarkSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    } else {
        val listState = rememberLazyListState()
        LaunchedEffect(selectedIndex) {
            if (selectedIndex in tabs.indices) {
                listState.animateScrollToItem(selectedIndex)
            }
        }
        LazyRow(
            state = listState,
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(glass.pillFill)
                .border(1.dp, glass.borderGradientStart, shape)
                .padding(4.dp)
                .testTag("${testTagPrefix}_bar"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(tabs) { idx, label ->
                val selected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .widthIn(min = 84.dp)
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(itemShape)
                        .background(if (selected) VioletPrimary else Color.Transparent)
                        .clickable { onTabSelected(idx) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("${testTagPrefix}_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) BrandOnDarkSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

data class StatGridItem(
    val label: String,
    val value: String,
    val valueColor: Color? = null,
    val containerTint: Color? = null,
    val onClick: (() -> Unit)? = null,
    val testTag: String? = null
)

/**
 * Fixed-column equal-width, equal-row-height summary stat grid (Change 2).
 * Displays value above label, both centred, using flat tonal cells so it is safe inside GlassCard.
 */
@Composable
fun StatGrid(
    items: List<StatGridItem>,
    columns: Int,
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 8.dp,
    verticalGap: Dp = 8.dp,
    cellMinHeight: Dp = 64.dp,
    testTagPrefix: String = "stat_grid",
    testTag: String? = null
) {
    if (items.isEmpty() || columns <= 0) return
    val glass = LocalVanijyaGlass.current
    val insideGlass = LocalInsideGlassContainer.current
    val rows = items.chunked(columns)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag ?: "${testTagPrefix}_container"),
        verticalArrangement = Arrangement.spacedBy(verticalGap)
    ) {
        rows.forEachIndexed { rowIdx, rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(horizontalGap)
            ) {
                rowItems.forEachIndexed { colIdx, item ->
                    val globalIdx = rowIdx * columns + colIdx
                    val cellShape = RoundedCornerShape(14.dp)
                    val tint = item.containerTint
                    val fillColor = when {
                        tint != null -> tint.copy(alpha = if (glass.isDark) 0.16f else 0.10f)
                        insideGlass -> MaterialTheme.colorScheme.surfaceContainerLow
                        else -> glass.cardFill
                    }
                    val borderColor = when {
                        tint != null -> tint.copy(alpha = if (glass.isDark) 0.42f else 0.30f)
                        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = cellMinHeight)
                            .clip(cellShape)
                            .background(fillColor)
                            .border(1.dp, borderColor, cellShape)
                            .then(
                                if (item.onClick != null) Modifier.clickable(onClick = item.onClick) else Modifier
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag(item.testTag ?: "${testTagPrefix}_cell_$globalIdx"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = item.value,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = item.valueColor ?: MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

enum class EqualActionStyle {
    PRIMARY,
    TONAL,
    OUTLINED
}

data class EqualActionItem(
    val label: String,
    val icon: ImageVector? = null,
    val onClick: () -> Unit,
    val style: EqualActionStyle = EqualActionStyle.TONAL,
    val containerColor: Color? = null,
    val contentColor: Color? = null,
    val enabled: Boolean = true,
    val testTag: String? = null
)

/**
 * Row of action buttons with strictly equal widths, equal heights, and uniform 8dp gaps (Change 2).
 */
@Composable
fun EqualActionRow(
    actions: List<EqualActionItem>,
    modifier: Modifier = Modifier,
    gap: Dp = 8.dp,
    testTagPrefix: String = "equal_action",
    testTag: String? = null
) {
    if (actions.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag(testTag ?: "${testTagPrefix}_row"),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        actions.forEachIndexed { idx, action ->
            val cleanLabel = if (action.icon != null) sanitizeLeadingPlus(action.label) else action.label
            val btnModifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .defaultMinSize(minHeight = 48.dp)
                .testTag(action.testTag ?: "${testTagPrefix}_$idx")
            val btnShape = RoundedCornerShape(14.dp)
            val contentPad = PaddingValues(horizontal = 10.dp, vertical = 10.dp)

            when (action.style) {
                EqualActionStyle.PRIMARY -> {
                    androidx.compose.material3.Button(
                        onClick = action.onClick,
                        enabled = action.enabled,
                        shape = btnShape,
                        contentPadding = contentPad,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = action.containerColor ?: VioletPrimary,
                            contentColor = action.contentColor ?: BrandOnDarkSurface
                        ),
                        modifier = btnModifier
                    ) {
                        EqualActionButtonContent(icon = action.icon, label = cleanLabel)
                    }
                }
                EqualActionStyle.TONAL -> {
                    FilledTonalButton(
                        onClick = action.onClick,
                        enabled = action.enabled,
                        shape = btnShape,
                        contentPadding = contentPad,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = action.containerColor
                                ?: MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = action.contentColor
                                ?: MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = btnModifier
                    ) {
                        EqualActionButtonContent(icon = action.icon, label = cleanLabel)
                    }
                }
                EqualActionStyle.OUTLINED -> {
                    OutlinedButton(
                        onClick = action.onClick,
                        enabled = action.enabled,
                        shape = btnShape,
                        contentPadding = contentPad,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = action.contentColor ?: MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = btnModifier
                    ) {
                        EqualActionButtonContent(icon = action.icon, label = cleanLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun EqualActionButtonContent(
    icon: ImageVector?,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

data class ToolGridItem(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: () -> Unit,
    val id: String = label.lowercase().replace(" ", "_"),
    val subtitle: String? = null,
    val badgeText: String? = null,
    val testTag: String? = null
)

/**
 * Equal-sized business tool & feature tile grid (Change 2):
 * - 4 equal-width columns by default on phones, uniform tile heights per row, equal 8dp gaps.
 * - Centred icon badge above centred label (up to 2 lines).
 * - Safe both on glass canvases and inside modal sheets (auto-adapts via LocalInsideGlassContainer).
 */
@Composable
fun ToolGrid(
    items: List<ToolGridItem>,
    columns: Int = 4,
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 8.dp,
    verticalGap: Dp = 8.dp,
    tileMinHeight: Dp = 92.dp,
    showSubtitle: Boolean = false,
    testTagPrefix: String = "tool_grid",
    testTag: String? = null
) {
    if (items.isEmpty() || columns <= 0) return
    val glass = LocalVanijyaGlass.current
    val insideGlass = LocalInsideGlassContainer.current
    val rows = items.chunked(columns)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag ?: "${testTagPrefix}_container"),
        verticalArrangement = Arrangement.spacedBy(verticalGap)
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(horizontalGap)
            ) {
                rowItems.forEach { item ->
                    val tileShape = RoundedCornerShape(18.dp)
                    val tileBg = if (insideGlass) {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    } else {
                        glass.cardFill
                    }
                    val tileBorder = Brush.linearGradient(
                        colors = listOf(
                            item.tint.copy(alpha = if (glass.isDark) 0.40f else 0.28f),
                            glass.borderGradientEnd
                        )
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = tileMinHeight)
                            .clip(tileShape)
                            .background(tileBg)
                            .border(1.dp, tileBorder, tileShape)
                            .clickable(onClick = item.onClick)
                            .padding(horizontal = 4.dp, vertical = 10.dp)
                            .testTag(item.testTag ?: "${testTagPrefix}_${item.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(item.tint.copy(alpha = if (glass.isDark) 0.22f else 0.14f))
                                .border(
                                    1.dp,
                                    item.tint.copy(alpha = if (glass.isDark) 0.45f else 0.30f),
                                    RoundedCornerShape(13.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = item.tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 13.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (showSubtitle && !item.subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
