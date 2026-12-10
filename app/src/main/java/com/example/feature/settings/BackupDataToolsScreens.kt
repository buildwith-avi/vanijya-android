package com.example.feature.settings

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.backup.AutoBackupFrequency
import com.example.core.backup.AutoBackupRunOutcome
import com.example.core.backup.AutoBackupSettings
import com.example.core.backup.BackupHealthLevel
import com.example.core.backup.BackupHealthSummary
import com.example.core.backup.DuplicateHandlingPolicy
import com.example.core.backup.ExportDataDomain
import com.example.core.backup.ExportFileResult
import com.example.core.backup.ImportCommitResult
import com.example.core.backup.ImportDataDomain
import com.example.core.backup.ImportPreviewResult
import com.example.core.backup.ParsedTabularSheet
import com.example.core.backup.TabularFileFormat
import com.example.core.backup.TabularImportExportEngine
import com.example.core.backup.VbkBackupEngine
import com.example.core.backup.VbkVerificationReport
import com.example.core.backup.VyaparImportPreview
import com.example.core.backup.VyaparImportResult
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaTextFieldColors
import kotlinx.coroutines.launch
import java.io.File

// ============================================================================
// STEP 8B UI: BACKUP HEALTH CARD, DASHBOARD HEALTH & TIP CARDS,
// AUTO-BACKUP SECTION, VERIFY BACKUP TOOL, AND EXCEL/CSV EXPORT & IMPORT
// Strictly MaterialTheme.colorScheme tokens only (Light, Dark, AMOLED, 1.3x)
// ============================================================================

data class Step8BBackupToolsProps(
    val autoBackupSettings: AutoBackupSettings = AutoBackupSettings(),
    val backupHealth: BackupHealthSummary = BackupHealthSummary(
        level = BackupHealthLevel.NEVER_BACKED_UP,
        lastBackupAtMs = 0L,
        ageDays = Int.MAX_VALUE,
        relativeLabel = "Never backed up",
        lastSizeBytes = 0L,
        lastDestinationLabel = "Not configured",
        lastWasEncrypted = false,
        reminderDays = 7,
        shouldNotifyReminder = true,
        lastAutoBackupSummary = ""
    ),
    val onUpdateAutoBackupSettings: ((AutoBackupSettings) -> AutoBackupSettings) -> Unit = {},
    val onSaveAutoBackupPassword: (CharArray) -> Unit = {},
    val onClearAutoBackupPassword: () -> Unit = {},
    val onRunAutoBackupNow: ((AutoBackupRunOutcome) -> Unit) -> Unit = {},
    val onInspectVbkHeaderForVerify: (Uri, (Boolean, Int, String?) -> Unit) -> Unit = { _, _ -> },
    val onVerifyBackupFile: (Uri, String, Long, CharArray?, (Result<VbkVerificationReport>) -> Unit) -> Unit = { _, _, _, _, _ -> },
    val onExportTabular: (ExportDataDomain, TabularFileFormat, (Result<ExportFileResult>) -> Unit) -> Unit = { _, _, _ -> },
    val onGenerateTemplate: (ImportDataDomain, TabularFileFormat, (Result<ExportFileResult>) -> Unit) -> Unit = { _, _, _ -> },
    val onPreviewTabularImport: (ImportDataDomain, ParsedTabularSheet, Map<String, Int>, (Result<ImportPreviewResult>) -> Unit) -> Unit = { _, _, _, _ -> },
    val onCommitTabularImport: (ImportPreviewResult, Boolean, DuplicateHandlingPolicy, (Result<ImportCommitResult>) -> Unit) -> Unit = { _, _, _, _ -> },
    val onPreviewVyaparImport: (ParsedTabularSheet?, ParsedTabularSheet?, ParsedTabularSheet?, (Result<VyaparImportPreview>) -> Unit) -> Unit = { _, _, _, _ -> },
    val onCommitVyaparImport: (VyaparImportPreview, DuplicateHandlingPolicy, (Result<VyaparImportResult>) -> Unit) -> Unit = { _, _, _ -> }
)

/**
 * Top glass health card on Settings > Data > Backup and Restore.
 */
@Composable
fun BackupHealthGlassCard(
    health: BackupHealthSummary,
    onBackupNow: () -> Unit,
    onRestoreBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (health.level) {
        BackupHealthLevel.SAFE -> MaterialTheme.colorScheme.secondary
        BackupHealthLevel.BACKUP_DUE -> MaterialTheme.colorScheme.tertiary
        BackupHealthLevel.CRITICAL_OVERDUE, BackupHealthLevel.NEVER_BACKED_UP -> MaterialTheme.colorScheme.error
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_health_card"),
        cornerRadius = 24.dp,
        elevated = true,
        accentTint = accent,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Backup Health",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = health.relativeLabel,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        modifier = Modifier.testTag("backup_health_relative_label")
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusChip(
                    status = health.level.chipLabel,
                    modifier = Modifier.testTag("backup_health_status_chip")
                )
            }

            if (health.lastBackupAtMs > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            if (health.lastSizeBytes > 0L) {
                                append(VbkBackupEngine.formatBytes(health.lastSizeBytes))
                                append(" • ")
                            }
                            append(health.lastDestinationLabel)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(
                        status = if (health.lastWasEncrypted) "Encrypted" else "Not encrypted",
                        modifier = Modifier.testTag("backup_health_encryption_chip")
                    )
                }
            } else {
                Text(
                    text = "Backups are created strictly on your phone as portable .vbk files. Export your first copy to protect your business records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (health.lastAutoBackupSummary.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Autorenew,
                            contentDescription = "Auto-backup status",
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = health.lastAutoBackupSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("backup_health_auto_status")
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VanijyaButton(
                    text = "Back up now",
                    icon = Icons.Default.Backup,
                    onClick = onBackupNow,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "backup_now_btn"
                )
                VanijyaButton(
                    text = "Restore from backup",
                    icon = Icons.Default.Restore,
                    isOutlined = true,
                    onClick = onRestoreBackup,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "restore_vbk_btn"
                )
            }
        }
    }
}

/**
 * Dashboard backup-health card: turns Emerald -> Amber -> Coral as backup ages.
 */
@Composable
fun DashboardBackupHealthCard(
    health: BackupHealthSummary,
    onOpenBackupScreen: () -> Unit,
    onBackupNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (health.level) {
        BackupHealthLevel.SAFE -> MaterialTheme.colorScheme.secondary
        BackupHealthLevel.BACKUP_DUE -> MaterialTheme.colorScheme.tertiary
        BackupHealthLevel.CRITICAL_OVERDUE, BackupHealthLevel.NEVER_BACKED_UP -> MaterialTheme.colorScheme.error
    }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_backup_health_card"),
        cornerRadius = 22.dp,
        accentTint = accent,
        contentPadding = PaddingValues(14.dp),
        onClick = onOpenBackupScreen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (health.level == BackupHealthLevel.SAFE) Icons.Default.VerifiedUser else Icons.Default.Backup,
                        contentDescription = "Backup health",
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Data Backup",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusChip(status = health.level.chipLabel)
                    }
                    Text(
                        text = health.relativeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            VanijyaButton(
                text = "Back up now",
                onClick = onBackupNow,
                containerColor = accent,
                testTag = "dashboard_backup_now_btn"
            )
        }
    }
}

/**
 * First-run tip card displayed on Dashboard after the user creates their very first invoice
 * and hasn't taken a backup yet.
 */
@Composable
fun FirstInvoiceBackupTipCard(
    onBackupNow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("first_invoice_backup_tip_card"),
        cornerRadius = 22.dp,
        accentTint = MaterialTheme.colorScheme.primary,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        imageVector = Icons.Default.Backup,
                        contentDescription = "Create your first backup",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Create your first backup",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_first_invoice_tip_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss tip",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "You created your first invoice! Save an encrypted .vbk copy to your phone or Drive folder so your books stay safe if you ever switch phones.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            VanijyaButton(
                text = "Back up now",
                icon = Icons.Default.Backup,
                onClick = onBackupNow,
                modifier = Modifier.fillMaxWidth(),
                testTag = "first_invoice_tip_backup_btn"
            )
        }
    }
}

/**
 * Collapsible Auto-Backup section with SAF folder persistence, frequency, time, txn threshold,
 * rotation keep-count, Keystore-encrypted saved password, reminder days, and Run Now.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoBackupCollapsibleSection(
    settings: AutoBackupSettings,
    expandedSections: MutableMap<String, Boolean>,
    snackbar: VanijyaSnackbarController,
    onUpdateSettings: ((AutoBackupSettings) -> AutoBackupSettings) -> Unit,
    onSavePassword: (CharArray) -> Unit,
    onClearPassword: () -> Unit,
    onRunAutoBackupNow: ((AutoBackupRunOutcome) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var showPasswordSheet by rememberSaveable { mutableStateOf(false) }
    var isRunningNow by rememberSaveable { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(treeUri, flags) }
            val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull().orEmpty()
            val label = docId.substringAfterLast(':').ifBlank { docId.ifBlank { "Selected folder" } }
            onUpdateSettings {
                it.copy(
                    folderTreeUri = treeUri.toString(),
                    folderDisplayName = label,
                    lastAutoBackupStatus = if (it.lastAutoBackupStatus == "PERMISSION_LOST") "" else it.lastAutoBackupStatus
                )
            }
            snackbar.show("Auto-backup folder saved: $label", VanijyaSnackbarType.SUCCESS)
        }
    }

    CollapsibleSection(
        sectionKey = "data_auto_backup",
        title = "Auto-backup",
        subtitle = if (settings.enabled) {
            "${settings.frequency.label} at ${settings.formattedTime()} • Keep ${settings.keepCopies} copies"
        } else {
            "Off • Schedule automatic local .vbk backups"
        },
        defaultExpanded = false,
        expandedStateMap = expandedSections,
        testTag = "settings_auto_backup_section"
    ) {
        // Master toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable automatic backups",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Wi-Fi not needed, charging not needed — runs 100% offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.enabled,
                onCheckedChange = { on ->
                    if (on && settings.folderTreeUri.isBlank()) {
                        folderPicker.launch(null)
                    }
                    onUpdateSettings { it.copy(enabled = on) }
                },
                modifier = Modifier.testTag("auto_backup_enable_switch")
            )
        }

        if (settings.lastAutoBackupStatus == "PERMISSION_LOST") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Folder permission lost",
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Folder permission was lost. Pick your backup folder again to resume auto-backups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Destination folder
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { folderPicker.launch(null) }
                .testTag("auto_backup_folder_picker")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = "Destination folder",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Destination folder",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = settings.folderDisplayName.ifBlank { "Tap to choose folder (persisted permission)" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = if (settings.folderTreeUri.isBlank()) "Choose" else "Change",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Frequency & Time of day
        Text(
            text = "Frequency & time of day",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AutoBackupFrequency.entries.forEach { freq ->
                FilterChip(
                    selected = settings.frequency == freq,
                    onClick = { onUpdateSettings { it.copy(frequency = freq) } },
                    label = { Text(freq.label, maxLines = 1) },
                    modifier = Modifier.testTag("auto_backup_freq_${freq.name.lowercase()}")
                )
            }
            listOf(9 to "9:00 AM", 18 to "6:00 PM", 21 to "9:00 PM", 23 to "11:00 PM").forEach { (hr, lbl) ->
                FilterChip(
                    selected = settings.hourOfDay == hr,
                    onClick = { onUpdateSettings { it.copy(hourOfDay = hr, minuteOfHour = 0) } },
                    label = { Text(lbl, maxLines = 1) }
                )
            }
        }

        // Also back up after N new transactions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Also back up after N new transactions",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${settings.transactionsSinceLastBackup} / ${settings.triggerAfterTransactions} since last backup",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(25, 50, 100).forEach { n ->
                    FilterChip(
                        selected = settings.triggerAfterTransactions == n,
                        onClick = { onUpdateSettings { it.copy(triggerAfterTransactions = n) } },
                        label = { Text("$n", maxLines = 1) }
                    )
                }
            }
        }

        // Keep the last N copies
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Keep the last N copies",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Older Vanijya backups only are removed automatically",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(3, 7, 14).forEach { n ->
                    FilterChip(
                        selected = settings.keepCopies == n,
                        onClick = { onUpdateSettings { it.copy(keepCopies = n) } },
                        label = { Text("$n", maxLines = 1) }
                    )
                }
            }
        }

        // Reminder age threshold
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Remind if backup is older than",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Dashboard & daily notification alert",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(3, 7, 14, 30).forEach { d ->
                    FilterChip(
                        selected = settings.reminderDays == d,
                        onClick = { onUpdateSettings { it.copy(reminderDays = d) } },
                        label = { Text("${d}d", maxLines = 1) }
                    )
                }
            }
        }

        // Saved Keystore-encrypted password handling
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Encrypt auto-backups with saved password",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (settings.hasSavedPassword) {
                        "Password saved securely in Android Keystore (never shown)"
                    } else {
                        "No password saved — auto-backups will be unencrypted"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = settings.useSavedPassword && settings.hasSavedPassword,
                onCheckedChange = { on ->
                    if (on) {
                        showPasswordSheet = true
                    } else {
                        onUpdateSettings { it.copy(useSavedPassword = false) }
                    }
                },
                modifier = Modifier.testTag("auto_backup_password_switch")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { showPasswordSheet = true }) {
                Text(if (settings.hasSavedPassword) "Change saved password" else "Set password")
            }
            if (settings.hasSavedPassword) {
                TextButton(onClick = {
                    onClearPassword()
                    snackbar.show("Saved auto-backup password removed", VanijyaSnackbarType.INFO)
                }) {
                    Text("Remove password", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        if (settings.folderTreeUri.isNotBlank()) {
            VanijyaButton(
                text = if (isRunningNow) "Running auto-backup…" else "Run auto-backup now",
                icon = Icons.Default.Schedule,
                enabled = !isRunningNow,
                isOutlined = true,
                onClick = {
                    isRunningNow = true
                    onRunAutoBackupNow { outcome ->
                        isRunningNow = false
                        when (outcome) {
                            is AutoBackupRunOutcome.Success ->
                                snackbar.show("Auto-backup saved: ${outcome.fileName}", VanijyaSnackbarType.SUCCESS)
                            is AutoBackupRunOutcome.PermissionLost ->
                                snackbar.show(outcome.message, VanijyaSnackbarType.ERROR)
                            is AutoBackupRunOutcome.Failed ->
                                snackbar.show(outcome.message, VanijyaSnackbarType.ERROR)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "auto_backup_run_now_btn"
            )
        }
    }

    if (showPasswordSheet) {
        var pw by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        val valid = pw.length >= 6 && pw == confirm
        GlassSheet(
            onDismissRequest = { showPasswordSheet = false },
            title = "Auto-Backup Password",
            subtitle = "Stored encrypted with Android Keystore and never shown again",
            bottomBar = {
                BottomActionBar {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VanijyaButton(
                            text = "Cancel",
                            isOutlined = true,
                            onClick = { showPasswordSheet = false },
                            modifier = Modifier.weight(1f)
                        )
                        VanijyaButton(
                            text = "Save Password",
                            icon = Icons.Default.Lock,
                            enabled = valid,
                            onClick = {
                                onSavePassword(pw.toCharArray())
                                pw = ""
                                confirm = ""
                                showPasswordSheet = false
                                snackbar.show("Auto-backup password encrypted in Keystore", VanijyaSnackbarType.SUCCESS)
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "auto_backup_save_pw_btn"
                        )
                    }
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it },
                    label = { Text("Password (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = confirm.isNotEmpty() && confirm != pw,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "If you lose this password, your automatic .vbk backups cannot be opened. We cannot recover it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Collapsible "Export and import (Excel & CSV)" section.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportImportCollapsibleSection(
    expandedSections: MutableMap<String, Boolean>,
    snackbar: VanijyaSnackbarController,
    props: Step8BBackupToolsProps
) {
    val context = LocalContext.current
    var selectedExportDomain by rememberSaveable { mutableStateOf(ExportDataDomain.PARTIES) }
    var selectedImportDomain by rememberSaveable { mutableStateOf(ImportDataDomain.PARTIES) }
    var lastExported by remember { mutableStateOf<ExportFileResult?>(null) }
    var isBusy by rememberSaveable { mutableStateOf(false) }

    // Import wizard state
    var parsedSheet by remember { mutableStateOf<ParsedTabularSheet?>(null) }
    var mapping by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var previewResult by remember { mutableStateOf<ImportPreviewResult?>(null) }
    var commitResult by remember { mutableStateOf<ImportCommitResult?>(null) }

    fun shareFile(file: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share ${file.name}")) }
    }

    val importFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val name = queryDisplayNameCompat(context, uri).ifBlank { "import.csv" }
            val sheet = com.example.core.backup.LightweightTabularReader.parseFromUri(context, uri, name)
            if (sheet.headers.isEmpty()) {
                snackbar.show("Selected file has no header row or data", VanijyaSnackbarType.ERROR)
                return@rememberLauncherForActivityResult
            }
            val autoMap = TabularImportExportEngine.autoMapColumns(selectedImportDomain, sheet.headers)
            parsedSheet = sheet
            mapping = autoMap
            commitResult = null
            props.onPreviewTabularImport(selectedImportDomain, sheet, autoMap) { res ->
                res.onSuccess { previewResult = it }
                    .onFailure { snackbar.show(it.message ?: "Failed to read file", VanijyaSnackbarType.ERROR) }
            }
        }.onFailure {
            snackbar.show(it.message ?: "Could not parse selected file", VanijyaSnackbarType.ERROR)
        }
    }

    CollapsibleSection(
        sectionKey = "data_export_import",
        title = "Export and import (Excel & CSV)",
        subtitle = "Export all 10 registers or bulk-import masters offline",
        defaultExpanded = false,
        expandedStateMap = expandedSections,
        testTag = "settings_export_import_section"
    ) {
        // ---- EXPORT ----
        Text(
            text = "Export list to Excel or CSV",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExportDataDomain.entries.forEach { domain ->
                FilterChip(
                    selected = selectedExportDomain == domain,
                    onClick = { selectedExportDomain = domain },
                    label = { Text(domain.label, maxLines = 1) },
                    modifier = Modifier.testTag("export_domain_${domain.name.lowercase()}")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VanijyaButton(
                text = "Export Excel",
                icon = Icons.Default.TableChart,
                enabled = !isBusy,
                onClick = {
                    isBusy = true
                    props.onExportTabular(selectedExportDomain, TabularFileFormat.EXCEL) { res ->
                        isBusy = false
                        res.onSuccess {
                            lastExported = it
                            snackbar.show("Exported ${it.rowCount} rows to ${it.fileName}", VanijyaSnackbarType.SUCCESS)
                        }.onFailure {
                            snackbar.show(it.message ?: "Export failed", VanijyaSnackbarType.ERROR)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "export_excel_btn"
            )
            VanijyaButton(
                text = "Export CSV",
                icon = Icons.Default.Download,
                isOutlined = true,
                enabled = !isBusy,
                onClick = {
                    isBusy = true
                    props.onExportTabular(selectedExportDomain, TabularFileFormat.CSV) { res ->
                        isBusy = false
                        res.onSuccess {
                            lastExported = it
                            snackbar.show("Exported ${it.rowCount} rows to ${it.fileName}", VanijyaSnackbarType.SUCCESS)
                        }.onFailure {
                            snackbar.show(it.message ?: "Export failed", VanijyaSnackbarType.ERROR)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "export_csv_btn"
            )
        }
        VanijyaButton(
            text = "Export All Lists as ZIP of CSVs",
            icon = Icons.Default.Download,
            isOutlined = true,
            enabled = !isBusy,
            onClick = {
                isBusy = true
                props.onExportTabular(selectedExportDomain, TabularFileFormat.ZIP_CSV) { res ->
                    isBusy = false
                    res.onSuccess {
                        lastExported = it
                        snackbar.show("Exported ${it.rowCount} total rows to ${it.fileName}", VanijyaSnackbarType.SUCCESS)
                    }.onFailure {
                        snackbar.show(it.message ?: "Export failed", VanijyaSnackbarType.ERROR)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "export_all_csv_zip_btn"
        )

        lastExported?.let { exp ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = exp.fileName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${exp.rowCount} row(s) • ${VbkBackupEngine.formatBytes(exp.file.length())}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    TextButton(onClick = { shareFile(exp.file, exp.mimeType) }) {
                        Icon(Icons.Default.Share, contentDescription = "Share exported file", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // ---- IMPORT ----
        Text(
            text = "Import from CSV or Excel",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ImportDataDomain.entries.forEach { domain ->
                FilterChip(
                    selected = selectedImportDomain == domain,
                    onClick = { selectedImportDomain = domain },
                    label = { Text(domain.label, maxLines = 1) },
                    modifier = Modifier.testTag("import_domain_${domain.name.lowercase()}")
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VanijyaButton(
                text = "Download Template",
                icon = Icons.Default.Download,
                isOutlined = true,
                onClick = {
                    props.onGenerateTemplate(selectedImportDomain, TabularFileFormat.CSV) { res ->
                        res.onSuccess {
                            snackbar.show("Template ready: ${it.fileName}", VanijyaSnackbarType.SUCCESS)
                            shareFile(it.file, it.mimeType)
                        }.onFailure {
                            snackbar.show(it.message ?: "Template error", VanijyaSnackbarType.ERROR)
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                testTag = "download_import_template_btn"
            )
            VanijyaButton(
                text = "Pick CSV / Excel",
                icon = Icons.Default.UploadFile,
                onClick = { importFilePicker.launch(arrayOf("*/*")) },
                modifier = Modifier.weight(1f),
                testTag = "pick_import_file_btn"
            )
        }
    }

    // Column Mapping & Preview Sheet
    if (previewResult != null && parsedSheet != null) {
        TabularImportPreviewSheet(
            preview = previewResult!!,
            commitResult = commitResult,
            onChangeMapping = { fieldKey, newColIndex ->
                val updatedMap = mapping.toMutableMap().apply { put(fieldKey, newColIndex) }
                mapping = updatedMap
                props.onPreviewTabularImport(selectedImportDomain, parsedSheet!!, updatedMap) { res ->
                    res.onSuccess { previewResult = it }
                }
            },
            onCommit = { skipInvalid, dupPolicy ->
                props.onCommitTabularImport(previewResult!!, skipInvalid, dupPolicy) { res ->
                    res.onSuccess {
                        commitResult = it
                        snackbar.show(
                            "Imported ${it.createdCount} new, ${it.updatedCount} updated, ${it.skippedCount} skipped",
                            VanijyaSnackbarType.SUCCESS
                        )
                    }.onFailure {
                        snackbar.show(it.message ?: "Import failed", VanijyaSnackbarType.ERROR)
                    }
                }
            },
            onShareErrorCsv = { file -> shareFile(file, "text/csv") },
            onDismiss = {
                previewResult = null
                parsedSheet = null
                commitResult = null
            }
        )
    }
}

@Composable
private fun TabularImportPreviewSheet(
    preview: ImportPreviewResult,
    commitResult: ImportCommitResult?,
    onChangeMapping: (fieldKey: String, newColIndex: Int) -> Unit,
    onCommit: (skipInvalidRows: Boolean, duplicatePolicy: DuplicateHandlingPolicy) -> Unit,
    onShareErrorCsv: (File) -> Unit,
    onDismiss: () -> Unit
) {
    var skipInvalidRows by rememberSaveable { mutableStateOf(true) }
    var duplicatePolicy by rememberSaveable { mutableStateOf(DuplicateHandlingPolicy.SKIP) }
    val specs = remember(preview.domain) { TabularImportExportEngine.fieldSpecsFor(preview.domain) }

    GlassSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("tabular_import_preview_sheet"),
        title = if (commitResult != null) "Import Complete" else "Map Columns & Preview",
        subtitle = "${preview.domain.label} • ${preview.sourceFileName}",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (commitResult != null) {
                        if (commitResult.errorCsvFile != null) {
                            VanijyaButton(
                                text = "Share Error CSV",
                                icon = Icons.Default.Share,
                                isOutlined = true,
                                onClick = { onShareErrorCsv(commitResult.errorCsvFile) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        VanijyaButton(
                            text = "Done",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        VanijyaButton(
                            text = "Cancel",
                            isOutlined = true,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        VanijyaButton(
                            text = "Import (${preview.validCount})",
                            icon = Icons.Default.UploadFile,
                            enabled = preview.validCount > 0 && (skipInvalidRows || preview.errorCount == 0),
                            onClick = { onCommit(skipInvalidRows, duplicatePolicy) },
                            modifier = Modifier.weight(1f),
                            testTag = "tabular_import_commit_btn"
                        )
                    }
                }
            }
        }
    ) {
        if (commitResult != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Done", tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "${commitResult.createdCount} created • ${commitResult.updatedCount} updated • ${commitResult.skippedCount} skipped",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (commitResult.skippedRows.isNotEmpty()) {
                    Text(
                        text = "Skipped / Error rows (${commitResult.skippedRows.size})",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error
                    )
                    commitResult.skippedRows.take(10).forEach { r ->
                        Text(
                            text = "Row ${r.rowNumber}: ${r.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Summary strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusChip(status = "${preview.validCount} valid")
                    if (preview.errorCount > 0) StatusChip(status = "${preview.errorCount} errors")
                    if (preview.duplicateCount > 0) StatusChip(status = "${preview.duplicateCount} existing")
                }

                // Column Mapping Section
                Text(
                    text = "Column mapping",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                specs.forEach { spec ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val mappedIdx = preview.mapping[spec.key] ?: -1
                    val mappedLabel = if (mappedIdx in preview.headers.indices) preview.headers[mappedIdx] else "Not mapped"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .clickable { menuOpen = true }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (spec.required) "${spec.label} *" else spec.label,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Box {
                            Text(
                                text = mappedLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (mappedIdx >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Not mapped") },
                                    onClick = {
                                        menuOpen = false
                                        onChangeMapping(spec.key, -1)
                                    }
                                )
                                preview.headers.forEachIndexed { idx, header ->
                                    DropdownMenuItem(
                                        text = { Text(header) },
                                        onClick = {
                                            menuOpen = false
                                            onChangeMapping(spec.key, idx)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Duplicate Policy
                if (preview.duplicateCount > 0) {
                    Text(
                        text = "When a matching record already exists",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DuplicateHandlingPolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = duplicatePolicy == policy,
                                onClick = { duplicatePolicy = policy },
                                label = { Text(policy.label, maxLines = 1) }
                            )
                        }
                    }
                }

                // Skip invalid rows toggle
                if (preview.errorCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { skipInvalidRows = !skipInvalidRows },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = skipInvalidRows,
                            onCheckedChange = { skipInvalidRows = it },
                            modifier = Modifier.testTag("import_skip_invalid_checkbox")
                        )
                        Text(
                            text = "Skip invalid rows (${preview.errorCount}) and import valid rows",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Preview first 8 rows
                Text(
                    text = "Preview (${minOf(8, preview.rows.size)} of ${preview.rows.size} rows)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                preview.rows.take(8).forEach { r ->
                    val primaryText = r.values["name"] ?: r.values["fullName"] ?: "Row ${r.rowNumber}"
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (r.error != null) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Row ${r.rowNumber}: $primaryText",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (r.error != null) {
                                    Text(
                                        text = r.error,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            StatusChip(
                                status = when {
                                    r.error != null -> "Invalid"
                                    r.isDuplicate -> "Existing"
                                    else -> "Ready"
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Collapsible "Verify a backup file" tool: checks password & checksums and shows manifest summary
 * without modifying any live data.
 */
@Composable
fun VerifyBackupCollapsibleSection(
    expandedSections: MutableMap<String, Boolean>,
    snackbar: VanijyaSnackbarController,
    props: Step8BBackupToolsProps
) {
    val context = LocalContext.current
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var pendingName by remember { mutableStateOf("") }
    var pendingSize by remember { mutableStateOf(0L) }
    var needsPassword by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<VbkVerificationReport?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = queryDisplayNameCompat(context, uri).ifBlank { "backup.vbk" }
        val size = queryFileSizeCompat(context, uri)
        pendingUri = uri
        pendingName = name
        pendingSize = size
        passwordError = null
        report = null
        isVerifying = true
        props.onInspectVbkHeaderForVerify(uri) { isEnc, _, err ->
            if (err != null) {
                isVerifying = false
                snackbar.show(err, VanijyaSnackbarType.ERROR)
            } else if (isEnc) {
                isVerifying = false
                needsPassword = true
            } else {
                props.onVerifyBackupFile(uri, name, size, null) { res ->
                    isVerifying = false
                    res.onSuccess { report = it }
                        .onFailure { snackbar.show(it.message ?: "Verification failed", VanijyaSnackbarType.ERROR) }
                }
            }
        }
    }

    CollapsibleSection(
        sectionKey = "data_verify_backup",
        title = "Verify a backup file",
        subtitle = "Check password & SHA-256 checksums without restoring",
        defaultExpanded = false,
        expandedStateMap = expandedSections,
        testTag = "settings_verify_backup_section"
    ) {
        Text(
            text = "Pick any .vbk file to confirm it is intact, test your password, and preview its manifest counts without changing any data on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (isVerifying) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        VanijyaButton(
            text = if (isVerifying) "Verifying checksums…" else "Pick .vbk to Verify",
            icon = Icons.Default.VerifiedUser,
            isOutlined = true,
            enabled = !isVerifying,
            onClick = { picker.launch(arrayOf("*/*")) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "verify_backup_pick_btn"
        )
    }

    if (needsPassword && pendingUri != null) {
        RestorePasswordSheet(
            fileName = pendingName,
            iterations = com.example.core.backup.VbkConstants.PBKDF2_ITERATIONS,
            errorMessage = passwordError,
            onSubmit = { pw ->
                needsPassword = false
                isVerifying = true
                props.onVerifyBackupFile(pendingUri!!, pendingName, pendingSize, pw.toCharArray()) { res ->
                    isVerifying = false
                    res.onSuccess { report = it }
                        .onFailure { err ->
                            passwordError = err.message ?: "Wrong password or damaged file"
                            needsPassword = true
                        }
                }
            },
            onDismiss = { needsPassword = false }
        )
    }

    report?.let { r ->
        GlassSheet(
            onDismissRequest = { report = null },
            modifier = Modifier.testTag("verify_backup_result_sheet"),
            title = "Backup File Verified",
            subtitle = r.sourceFileName,
            bottomBar = {
                BottomActionBar {
                    VanijyaButton(
                        text = "Close",
                        onClick = { report = null },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "verify_result_close_btn"
                    )
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Verified", tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "All ${r.checksumsVerifiedCount} SHA-256 checksums passed. No live data was changed.",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                VerifyRow("Business", r.summary.primaryBusinessName)
                VerifyRow("Created", r.summary.createdAtLocal)
                VerifyRow("Encryption", if (r.isEncrypted) "AES-256-GCM (Password verified)" else "Unencrypted")
                VerifyRow("App / Schema", "v${r.summary.appVersionName} • Schema v${r.summary.dbSchemaVersion}")
                VerifyRow("Records", "${r.summary.totalRecords} total (${r.summary.areaCounts.parties} parties, ${r.summary.areaCounts.items} items, ${r.summary.areaCounts.documents} docs)")
                VerifyRow("Media files", "${r.summary.mediaCount} file(s) • ${VbkBackupEngine.formatBytes(r.summary.mediaTotalBytes)}")
            }
        }
    }
}

@Composable
private fun VerifyRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.62f)
        )
    }
}

internal fun queryDisplayNameCompat(context: android.content.Context, uri: Uri): String {
    var name = ""
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx).orEmpty()
            }
        }
    }
    return name
}

internal fun queryFileSizeCompat(context: android.content.Context, uri: Uri): Long {
    var size = 0L
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
                if (idx >= 0) size = c.getLong(idx)
            }
        }
    }
    return size
}
