package com.example.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.database.VanijyaDatabase
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.diagnostics.AppDiagnosticsStore
import com.example.core.diagnostics.DeviceResourceGuards
import com.example.core.security.BiometricAuthHelper
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Step 9C: On-Device Diagnostics & Error Log screen (`Settings > About > Diagnostics`).
 * Displays app/schema/storage/battery/hardware status and sanitized recent on-device errors
 * with a Copy button. Strictly offline — nothing is ever sent anywhere.
 */
@Composable
fun DiagnosticsSubScreen(
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbar = rememberVanijyaSnackbarController()
    var refreshTick by remember { mutableIntStateOf(0) }

    val storage = remember(refreshTick) { DeviceResourceGuards.checkStorageHealth(context) }
    val batteryPct = remember(refreshTick) { DeviceResourceGuards.getBatteryPercent(context) }
    val hardware = remember(refreshTick) { DeviceResourceGuards.probeHardwareCapabilities(context) }
    val entries = remember(refreshTick) { AppDiagnosticsStore.getEntries(context) }
    val timeFormatter = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.US) }

    SettingsSubScreenScaffold(
        title = "Diagnostics",
        subtitle = "100% on-device log — nothing is sent anywhere",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_diagnostics"
    ) {
        item(key = "diag_env_card") {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnostics_env_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.HealthAndSafety,
                                contentDescription = "Device environment",
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Device & Vault Status",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusChip(text = "Offline", color = EmeraldPrimary)
                    }

                    DiagRow("App version", "${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
                    DiagRow("Database schema", "Room v${VanijyaDatabase.CURRENT_SCHEMA_VERSION} (SQLCipher)")
                    DiagRow("Android API", "API ${Build.VERSION.SDK_INT}")
                    DiagRow(
                        "Internal storage",
                        "${storage.availableMb} MB free / ${storage.totalMb} MB",
                        highlightColor = if (storage.isLow) CoralError else EmeraldPrimary
                    )
                    DiagRow(
                        "Battery",
                        if (batteryPct >= 0) "$batteryPct%" else "Unavailable",
                        highlightColor = if (batteryPct in 0..15) AmberSale else MaterialTheme.colorScheme.onSurface
                    )
                    DiagRow(
                        "Biometric hardware",
                        when (hardware.biometricStatus) {
                            BiometricAuthHelper.BiometricStatus.AVAILABLE -> "Ready"
                            BiometricAuthHelper.BiometricStatus.NONE_ENROLLED -> "Not enrolled (PIN fallback)"
                            BiometricAuthHelper.BiometricStatus.NO_HARDWARE -> "No hardware (PIN fallback)"
                            BiometricAuthHelper.BiometricStatus.UNAVAILABLE -> "Unavailable (PIN fallback)"
                        }
                    )
                    DiagRow("Camera / Bluetooth", "${if (hardware.hasCamera) "Camera OK" else "No Camera"} • ${if (hardware.hasBluetooth) "BT OK" else "No BT"}")
                }
            }
        }

        item(key = "diag_actions") {
            SettingsGroupCard(sectionTitle = "Actions", contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VanijyaButton(
                        text = "Copy Non-Sensitive Diagnostics",
                        icon = Icons.Default.ContentCopy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("diagnostics_copy_btn"),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val text = AppDiagnosticsStore.formatForClipboard(context)
                            cm?.setPrimaryClip(ClipData.newPlainText("Vanijya Diagnostics", text))
                            snackbar.show("Diagnostics copied (no personal data included)", VanijyaSnackbarType.SUCCESS)
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VanijyaButton(
                            text = "Refresh",
                            icon = Icons.Default.Refresh,
                            isOutlined = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("diagnostics_refresh_btn"),
                            onClick = { refreshTick++ }
                        )
                        VanijyaButton(
                            text = "Clear Log",
                            icon = Icons.Default.DeleteOutline,
                            isOutlined = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("diagnostics_clear_btn"),
                            onClick = {
                                AppDiagnosticsStore.clear(context)
                                refreshTick++
                                snackbar.show("Diagnostics log cleared", VanijyaSnackbarType.INFO)
                            }
                        )
                    }
                }
            }
        }

        item(key = "diag_log_header") {
            Text(
                text = "Recent On-Device Events (${entries.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        if (entries.isEmpty()) {
            item(key = "diag_log_empty") {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No errors or warnings recorded. All local diagnostic messages automatically strip personal numbers, GSTIN, PAN, Aadhaar, and amounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(entries, key = { "${it.timestampMs}_${it.tag}_${it.message.hashCode()}" }) { entry ->
                val badgeColor = when (entry.level) {
                    "ERROR" -> CoralError
                    "WARN" -> AmberSale
                    else -> EmeraldPrimary
                }
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = entry.tag,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            StatusChip(text = entry.level, color = badgeColor)
                        }
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = timeFormatter.format(Date(entry.timestampMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagRow(
    label: String,
    value: String,
    highlightColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = highlightColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
