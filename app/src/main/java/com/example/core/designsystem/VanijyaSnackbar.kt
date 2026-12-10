package com.example.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class VanijyaSnackbarType {
    SUCCESS,
    ERROR,
    WARNING,
    INFO
}

class VanijyaSnackbarVisuals(
    override val message: String,
    val type: VanijyaSnackbarType = VanijyaSnackbarType.SUCCESS,
    override val actionLabel: String? = null,
    override val withDismissAction: Boolean = false,
    override val duration: SnackbarDuration = SnackbarDuration.Indefinite
) : SnackbarVisuals

@Stable
class VanijyaSnackbarController(
    val hostState: SnackbarHostState,
    private val scope: CoroutineScope
) {
    private var dismissJob: Job? = null

    fun show(
        message: String,
        type: VanijyaSnackbarType = VanijyaSnackbarType.SUCCESS,
        actionLabel: String? = null,
        durationMs: Long = if (actionLabel != null) 3500L else 2000L,
        onAction: (() -> Unit)? = null
    ) {
        dismissJob?.cancel()
        hostState.currentSnackbarData?.dismiss()
        scope.launch {
            val resultJob = launch {
                val res = hostState.showSnackbar(
                    VanijyaSnackbarVisuals(
                        message = message,
                        type = type,
                        actionLabel = actionLabel,
                        duration = SnackbarDuration.Indefinite
                    )
                )
                if (res == SnackbarResult.ActionPerformed) {
                    onAction?.invoke()
                }
            }
            dismissJob = launch {
                delay(durationMs)
                hostState.currentSnackbarData?.dismiss()
                resultJob.cancel()
            }
        }
    }
}

val LocalVanijyaSnackbar = staticCompositionLocalOf<VanijyaSnackbarController?> { null }

@Composable
fun rememberVanijyaSnackbarController(
    hostState: SnackbarHostState = remember { SnackbarHostState() }
): VanijyaSnackbarController {
    val scope = rememberCoroutineScope()
    return remember(hostState, scope) { VanijyaSnackbarController(hostState, scope) }
}

/**
 * Single reusable app-wide SnackbarHost styled strictly with neutral MaterialTheme tokens
 * (`inverseSurface` background, `inverseOnSurface` text, `inversePrimary` action link),
 * rounded 16dp corners, semantic leading icon, and live theme updates on Appearance change.
 */
@Composable
fun VanijyaSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    extraBottomPadding: Dp = 0.dp
) {
    val hasBottomNav = LocalHasBottomNavBar.current
    val effectiveBottom = vanijyaEffectiveBottomPadding(
        includeIme = true,
        extraBottom = (if (hasBottomNav) 96.dp else 12.dp) + extraBottomPadding,
        minSystemInset = 16.dp
    )

    SnackbarHost(
        hostState = hostState,
        modifier = modifier
            .windowInsetsPadding(vanijyaHorizontalBarInsets())
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = effectiveBottom
            )
            .testTag("vanijya_snackbar_host")
    ) { snackbarData ->
        VanijyaSnackbarCard(snackbarData = snackbarData)
    }
}

@Composable
fun VanijyaSnackbarCard(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier
) {
    val visuals = snackbarData.visuals
    val type = (visuals as? VanijyaSnackbarVisuals)?.type ?: VanijyaSnackbarType.SUCCESS
    val (icon, iconTint) = snackbarIconAndTint(type)

    // Always read live MaterialTheme tokens so theme switches re-style immediately
    val containerColor = MaterialTheme.colorScheme.inverseSurface
    val contentColor = MaterialTheme.colorScheme.inverseOnSurface
    val actionColor = MaterialTheme.colorScheme.inversePrimary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = 0.75.dp,
            color = contentColor.copy(alpha = 0.14f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .defaultMinSize(minHeight = 48.dp)
            .testTag("vanijya_snackbar_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = type.name,
                tint = iconTint,
                modifier = Modifier
                    .size(20.dp)
                    .testTag("vanijya_snackbar_icon_${type.name.lowercase()}")
            )
            Text(
                text = visuals.message,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val actionLabel = visuals.actionLabel
            if (!actionLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(2.dp))
                TextButton(
                    onClick = { snackbarData.performAction() },
                    modifier = Modifier.testTag("vanijya_snackbar_action_btn")
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = actionColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun snackbarIconAndTint(type: VanijyaSnackbarType): Pair<ImageVector, Color> = when (type) {
    VanijyaSnackbarType.SUCCESS -> Icons.Default.CheckCircle to EmeraldPrimary
    VanijyaSnackbarType.ERROR -> Icons.Default.Error to CoralError
    VanijyaSnackbarType.WARNING -> Icons.Default.Warning to AmberSale
    VanijyaSnackbarType.INFO -> Icons.Default.Info to PurchaseBlue
}
