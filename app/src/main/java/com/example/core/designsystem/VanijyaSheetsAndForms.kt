package com.example.core.designsystem

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVanijyaGlass
import kotlinx.coroutines.launch

/**
 * Tracks whether the current composition is already inside a glass card, modal sheet, or dialog
 * container so nested glass layers (which create white rectangular backing artifacts in Light theme)
 * automatically downgrade to flat, unblurred tonal containers.
 */
val LocalInsideGlassContainer = compositionLocalOf { false }

/**
 * Tracks whether the current composition is already inside a [BottomActionBar] or
 * [VanijyaBottomSheet] footer so IME / navigation-bar insets are NEVER applied more than once.
 */
val LocalInsideBottomActionBar = compositionLocalOf { false }

/**
 * Automatically scrolls the hosting scrollable container to bring the focused field cleanly into
 * view above the soft keyboard.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.bringIntoViewOnFocus(): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    this
        .bringIntoViewRequester(requester)
        .onFocusEvent { state ->
            if (state.isFocused) {
                scope.launch {
                    requester.bringIntoView()
                }
            }
        }
}

/**
 * Flat, zero-shadow, zero-blur card for use inside [VanijyaBottomSheet], dialogs, or nested inside
 * another [GlassCard]. Always clips to [RoundedCornerShape] BEFORE drawing background, border, or
 * click ripple so rectangular patches never leak outside rounded corners.
 */
@Composable
fun GlassCardFlat(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    accentTint: Color? = null,
    transparent: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = LocalVanijyaGlass.current
    val view = LocalView.current
    val shape = RoundedCornerShape(cornerRadius)
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val containerFill = when {
        transparent -> Color.Transparent
        accentTint != null -> accentTint.copy(alpha = if (glass.isDark) 0.14f else 0.08f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = accentTint?.copy(alpha = if (glass.isDark) 0.45f else 0.36f)
        ?: MaterialTheme.colorScheme.outlineVariant

    CompositionLocalProvider(
        LocalContentColor provides onSurfaceColor,
        LocalInsideGlassContainer provides true
    ) {
        Column(
            modifier = modifier
                .clip(shape)
                .background(containerFill, shape)
                .border(width = 1.dp, color = borderColor, shape = shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(role = Role.Button) {
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onClick()
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Single reusable modal bottom sheet across Vanijya (Bug A + Bug B fix):
 * - Sets [ModalBottomSheet] `contentWindowInsets = { WindowInsets(0) }` and handles insets in ONE place.
 * - Uses solid opaque `MaterialTheme.colorScheme.surface` (`tonalElevation = 0.dp`) and sets
 *   [LocalInsideGlassContainer] to `true` so inner cards never paint double-glass artifacts.
 * - Caps content root to at most 90% of the available screen height via [BoxWithConstraints].
 * - Pinned header (outside scroll) with title, optional subtitle, optional close button, and divider.
 * - Optional pinned [topContent] (e.g., search bar) directly above the scrolling body.
 * - Scrollable body (`scrollable = true` uses `verticalScroll`; `scrollable = false` lets callers
 *   place a `LazyColumn(Modifier.weight(1f))` without unbounded-height crashes).
 * - Pinned [bottomBar] wrapped in a single `navigationBars.union(ime)` inset + `consumeWindowInsets`
 *   guard with [LocalInsideBottomActionBar] set to `true` so IME padding can NEVER be applied twice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VanijyaBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    showCloseButton: Boolean = true,
    scrollable: Boolean = true,
    topContent: (@Composable ColumnScope.() -> Unit)? = null,
    bottomBar: (@Composable BoxScope.() -> Unit)? = null,
    sheetTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetContainer = MaterialTheme.colorScheme.surface
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = sheetContainer,
        contentColor = onSurfaceColor,
        tonalElevation = 0.dp,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = modifier
    ) {
        CompositionLocalProvider(
            LocalContentColor provides onSurfaceColor,
            LocalInsideGlassContainer provides true
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (sheetTestTag != null) Modifier.testTag(sheetTestTag) else Modifier)
            ) {
                val maxSheetHeight = if (maxHeight > 0.dp && maxHeight < Dp.Infinity) {
                    (maxHeight * 0.90f).coerceAtLeast(240.dp)
                } else {
                    Dp.Unspecified
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (maxSheetHeight != Dp.Unspecified) {
                                Modifier.heightIn(max = maxSheetHeight)
                            } else {
                                Modifier
                            }
                        )
                        .windowInsetsPadding(vanijyaHorizontalBarInsets())
                ) {
                    // 1. Pinned Header (never scrolls away)
                    if (!title.isNullOrBlank() || !subtitle.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = if (showCloseButton) 8.dp else 20.dp, top = 4.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (!title.isNullOrBlank()) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = onSurfaceColor,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.testTag("vanijya_sheet_title")
                                    )
                                }
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (showCloseButton) {
                                IconButton(
                                    onClick = onDismissRequest,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("vanijya_sheet_close_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Close",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }

                    // 2. Optional pinned top content (e.g., search field for picker/filter sheets)
                    if (topContent != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            content = topContent
                        )
                    }

                    // 3. Body (scrollable form OR LazyColumn container with bounded weight)
                    val bodyModifier = if (scrollable) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = 12.dp,
                                bottom = if (bottomBar == null) 16.dp else 12.dp
                            )
                            .then(
                                if (bottomBar == null) {
                                    Modifier
                                        .windowInsetsPadding(bottomInsets.only(WindowInsetsSides.Bottom))
                                        .consumeWindowInsets(bottomInsets.only(WindowInsetsSides.Bottom))
                                } else {
                                    Modifier
                                }
                            )
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(horizontal = 20.dp)
                            .then(
                                if (bottomBar == null) {
                                    Modifier
                                        .windowInsetsPadding(bottomInsets.only(WindowInsetsSides.Bottom))
                                        .consumeWindowInsets(bottomInsets.only(WindowInsetsSides.Bottom))
                                } else {
                                    Modifier
                                }
                            )
                    }

                    Column(
                        modifier = bodyModifier,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content
                    )

                    // 4. Pinned bottom action bar — applies IME + navigation bar insets ONCE
                    if (bottomBar != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Surface(
                            color = sheetContainer,
                            contentColor = onSurfaceColor,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CompositionLocalProvider(LocalInsideBottomActionBar provides true) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .windowInsetsPadding(bottomInsets.only(WindowInsetsSides.Bottom))
                                        .consumeWindowInsets(bottomInsets.only(WindowInsetsSides.Bottom))
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    content = bottomBar
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Single reusable full-screen form & picker shell across Vanijya (Bug A + Bug B fix):
 * - Solid opaque full-width top bar (`MaterialTheme.colorScheme.surface`) with a bottom divider
 *   so scrolled content NEVER shows or clips underneath.
 * - Optional [topBarBottomContent] (e.g., pinned search bar for Full-Screen Item Picker,
 *   Party Picker, and Global Search) inside the opaque top bar.
 * - Clean scrollable body (`scrollable = true` uses `verticalScroll`; `scrollable = false` lets
 *   callers host a `LazyColumn(Modifier.weight(1f))`).
 * - Optional pinned opaque [bottomBar] using [BottomActionBar] with single IME + navigation bar
 *   insets and `consumeWindowInsets`.
 */
@Composable
fun VanijyaFormScreen(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    navigationIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    navigationContentDescription: String = "Back",
    screenTestTag: String = "vanijya_form_screen",
    backButtonTestTag: String = "vanijya_form_back_btn",
    titleTestTag: String = "vanijya_form_title",
    scrollable: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    topBarActions: (@Composable RowScope.() -> Unit)? = null,
    topBarBottomContent: (@Composable ColumnScope.() -> Unit)? = null,
    bottomBar: (@Composable BoxScope.() -> Unit)? = null,
    bottomBarTestTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(onBack = onBack)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val topInsets = WindowInsets.statusBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    val bottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .only(WindowInsetsSides.Bottom)

    Surface(
        color = MaterialTheme.colorScheme.background,
        contentColor = onSurface,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxSize()
            .testTag(screenTestTag)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Opaque Top Bar + optional pinned search / filter row + crisp bottom divider
            Surface(
                color = MaterialTheme.colorScheme.surface,
                contentColor = onSurface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(topInsets)
                        .consumeWindowInsets(topInsets)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag(backButtonTestTag)
                            ) {
                                Icon(
                                    imageVector = navigationIcon,
                                    contentDescription = navigationContentDescription,
                                    tint = onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag(titleTestTag)
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (topBarActions != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                content = topBarActions
                            )
                        }
                    }
                    if (topBarBottomContent != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            content = topBarBottomContent
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // 2. Body
            if (scrollable) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(vanijyaHorizontalBarInsets())
                        .then(
                            if (bottomBar == null) {
                                Modifier
                                    .windowInsetsPadding(bottomInsets)
                                    .consumeWindowInsets(bottomInsets)
                            } else {
                                Modifier
                            }
                        )
                        .padding(contentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(vanijyaHorizontalBarInsets())
                        .then(
                            if (bottomBar == null) {
                                Modifier
                                    .windowInsetsPadding(bottomInsets)
                                    .consumeWindowInsets(bottomInsets)
                            } else {
                                Modifier
                            }
                        ),
                    content = content
                )
            }

            // 3. Pinned Opaque Bottom Action Bar (single IME + navBar inset handling)
            if (bottomBar != null) {
                BottomActionBar(
                    testTag = bottomBarTestTag,
                    content = bottomBar
                )
            }
        }
    }
}
