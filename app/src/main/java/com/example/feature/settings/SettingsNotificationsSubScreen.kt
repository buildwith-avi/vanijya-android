package com.example.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.database.AppPreferencesState
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.notifications.NotificationPreferences
import com.example.core.notifications.VanijyaNotificationChannel
import com.example.ui.theme.EmeraldPrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateNotificationPreferences: (NotificationPreferences) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val notif = prefs.notificationPreferences

    SettingsSubScreenScaffold(
        title = "Notifications",
        subtitle = "${notif.enabledChannelCount()} of ${VanijyaNotificationChannel.entries.size} channels active" +
            if (notif.quietHoursEnabled) " • Quiet ${notif.quietHoursLabel()}" else "",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_notifications"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Alert Channels") {
                SettingsSwitchRow(
                    title = "Due payments & overdue invoices",
                    helperText = "Overdue bills, cheques due, and loan EMIs",
                    checked = notif.duePaymentsEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPreferences(notif.withChannelEnabled(VanijyaNotificationChannel.DUE_PAYMENTS, it))
                        snackbar.show("Saved", VanijyaSnackbarType.INFO)
                    },
                    icon = Icons.Default.Payment,
                    highlighted = highlightedKey == "search_notifications",
                    testTag = "notif_switch_due_payments"
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Low stock & expiry alerts",
                    helperText = "Daily reorder thresholds and expiring batches",
                    checked = notif.stockExpiryEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPreferences(notif.withChannelEnabled(VanijyaNotificationChannel.STOCK_EXPIRY, it))
                        snackbar.show("Saved", VanijyaSnackbarType.INFO)
                    },
                    icon = Icons.Default.Inventory2,
                    testTag = "notif_switch_stock_expiry"
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "GST & tax due dates",
                    helperText = "GSTR-1/3B/CMP-08, advance tax & FY-end CA Pack reminders",
                    checked = notif.gstTaxEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPreferences(notif.withChannelEnabled(VanijyaNotificationChannel.GST_TAX, it))
                        snackbar.show("Saved", VanijyaSnackbarType.INFO)
                    },
                    icon = Icons.Default.AccountBalance,
                    testTag = "notif_switch_gst_tax"
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Staff & payroll reminders",
                    helperText = "Monthly payroll processing & attendance alerts",
                    checked = notif.payrollEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPreferences(notif.withChannelEnabled(VanijyaNotificationChannel.PAYROLL, it))
                        snackbar.show("Saved", VanijyaSnackbarType.INFO)
                    },
                    icon = Icons.Default.Badge,
                    testTag = "notif_switch_payroll"
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Backup & data safety",
                    helperText = "Backup overdue nudges and auto-backup status",
                    checked = notif.backupEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPreferences(notif.withChannelEnabled(VanijyaNotificationChannel.BACKUP, it))
                        snackbar.show("Saved", VanijyaSnackbarType.INFO)
                    },
                    icon = Icons.Default.Backup,
                    testTag = "notif_switch_backup"
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Recurring documents & budgets",
                    helperText = "Recurring invoices, recurring expenses & budget caps",
                    checked = notif.recurringEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPreferences(notif.withChannelEnabled(VanijyaNotificationChannel.RECURRING, it))
                        snackbar.show("Saved", VanijyaSnackbarType.INFO)
                    },
                    icon = Icons.Default.Repeat,
                    testTag = "notif_switch_recurring"
                )
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Quiet Hours", contentPadding = PaddingValues(bottom = 12.dp)) {
                SettingsSwitchRow(
                    title = "Enable quiet hours",
                    helperText = if (notif.quietHoursEnabled) {
                        "Suppresses local alerts during ${notif.quietHoursLabel()}"
                    } else {
                        "Pause local notifications overnight"
                    },
                    checked = notif.quietHoursEnabled,
                    onCheckedChange = {
                        onUpdateNotificationPreferences(notif.copy(quietHoursEnabled = it))
                        snackbar.show("Saved", VanijyaSnackbarType.INFO)
                    },
                    icon = Icons.Default.NotificationsOff,
                    highlighted = highlightedKey == "search_quiet_hours",
                    testTag = "notif_switch_quiet_hours"
                )
                if (notif.quietHoursEnabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Start hour",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(20, 21, 22, 23).forEach { hr ->
                                FilterChip(
                                    selected = notif.quietStartHour == hr,
                                    onClick = {
                                        onUpdateNotificationPreferences(notif.copy(quietStartHour = hr, quietStartMinute = 0))
                                        snackbar.show("Quiet hours updated", VanijyaSnackbarType.INFO)
                                    },
                                    label = { Text("%02d:00".format(hr)) },
                                    colors = vanijyaFilterChipColors(),
                                    modifier = Modifier.testTag("quiet_start_$hr")
                                )
                            }
                        }
                        Text(
                            text = "End hour",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(6, 7, 8, 9).forEach { hr ->
                                FilterChip(
                                    selected = notif.quietEndHour == hr,
                                    onClick = {
                                        onUpdateNotificationPreferences(notif.copy(quietEndHour = hr, quietEndMinute = 0))
                                        snackbar.show("Quiet hours updated", VanijyaSnackbarType.INFO)
                                    },
                                    label = { Text("%02d:00".format(hr)) },
                                    colors = vanijyaFilterChipColors(),
                                    modifier = Modifier.testTag("quiet_end_$hr")
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsGroupCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = "Zero promotional notifications",
                        tint = EmeraldPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "100% offline operational alerts only",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Vanijya never sends promotional or marketing notifications and has zero INTERNET permission.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
