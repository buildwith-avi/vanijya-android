package com.example.feature.settings

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.example.core.backup.PasswordStrength
import com.example.core.backup.PasswordStrengthEvaluator
import com.example.core.backup.VbkBackupEngine
import com.example.core.backup.VbkBackupOptions
import com.example.core.backup.VbkBackupProgressStep
import com.example.core.backup.VbkBackupUiProgress
import com.example.core.backup.VbkConstants
import com.example.core.backup.VbkDestinationMode
import com.example.core.backup.VbkOperationPhase
import com.example.core.backup.VbkRestoreMode
import com.example.core.backup.VbkRestorePreparedSession
import com.example.core.backup.VbkRestoreResult
import com.example.core.backup.VbkRestoreSummary
import com.example.core.database.BackupLogEntity
import com.example.core.database.RestoreLogEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.security.BiometricAuthHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
// STEP 8A: BACKUP & RESTORE UI SHEETS & SECTIONS
// Reuses GlassCard, GlassSheet, BottomActionBar, StatusChip, VanijyaSnackbarHost.
// Strictly uses MaterialTheme.colorScheme (Light, Dark, AMOLED, 1.3x font scale).
// ============================================================================

enum class VbkRestoreUiStage {
    IDLE,
    INSPECTING,
    PASSWORD_REQUIRED,
    SUMMARY_READY,
    RESTORING,
    COMPLETED_PIN_SETUP,
    ERROR
}

data class VbkRestoreUiState(
    val stage: VbkRestoreUiStage = VbkRestoreUiStage.IDLE,
    val selectedUriString: String = "",
    val selectedFileName: String = "",
    val selectedFileSizeBytes: Long = 0L,
    val isEncrypted: Boolean = false,
    val iterations: Int = VbkConstants.PBKDF2_ITERATIONS,
    val passwordError: String? = null,
    val progressPercent: Int = 0,
    val progressMessage: String = "",
    val steps: List<VbkBackupProgressStep> = emptyList(),
    val preparedSession: VbkRestorePreparedSession? = null,
    val result: VbkRestoreResult? = null,
    val errorMessage: String = "",
    val lockedMode: VbkRestoreMode? = null
)

data class SettingsBackupRestoreProps(
    val backupLogs: List<BackupLogEntity> = emptyList(),
    val restoreLogs: List<RestoreLogEntity> = emptyList(),
    val backupProgress: VbkBackupUiProgress = VbkBackupUiProgress(),
    val restoreState: VbkRestoreUiState = VbkRestoreUiState(),
    val lastBackupTimestampMs: Long = 0L,
    val pendingSafetySnapshotPath: String = "",
    val hasAppLockConfigured: Boolean = false,
    val isFreshInstall: Boolean = false,
    val interruptedRestoreRecovered: Boolean = false,
    val step8BProps: Step8BBackupToolsProps = Step8BBackupToolsProps(),
    val onStartBackup: (VbkBackupOptions, CharArray?) -> Unit = { _, _ -> },
    val onCancelBackup: () -> Unit = {},
    val onResetBackupProgress: () -> Unit = {},
    val onPickRestoreUri: (Uri, String, Long) -> Unit = { _, _, _ -> },
    val onPickRestoreUriForNewBusiness: (Uri, String, Long) -> Unit = { _, _, _ -> },
    val onSubmitRestorePassword: (CharArray) -> Unit = {},
    val onExecuteRestore: (VbkRestoreMode) -> Unit = {},
    val onCompletePostRestorePinSetup: (pin: String?, enableBiometric: Boolean, deleteSafetySnapshot: Boolean) -> Unit = { _, _, _ -> },
    val onDismissRestoreFlow: () -> Unit = {},
    val onDeleteSafetySnapshot: (logId: String, path: String) -> Unit = { _, _ -> },
    val onOpenDashboardAfterRestore: () -> Unit = {},
    val onDismissFirstInvoiceBackupTip: () -> Unit = {}
)

/**
 * Interactive "Backup now" sheet: destination picker (SAF File Picker vs Share Sheet),
 * optional AES-256-GCM password with strength meter & no-recovery warning (recommended default),
 * explicit unencrypted risk confirmation, and "Include attachments and images" switch.
 */
@Composable
fun BackupNowSheet(
    businessName: String,
    onDismiss: () -> Unit,
    onConfirmStart: (
        destinationMode: VbkDestinationMode,
        encryptWithPassword: Boolean,
        password: String,
        includeMedia: Boolean
    ) -> Unit
) {
    var destinationMode by rememberSaveable { mutableStateOf(VbkDestinationMode.SAF_FILE) }
    var encryptEnabled by rememberSaveable { mutableStateOf(true) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var confirmedNoPasswordRisk by rememberSaveable { mutableStateOf(false) }
    var includeMedia by rememberSaveable { mutableStateOf(true) }

    val strength = remember(password) { PasswordStrengthEvaluator.evaluate(password) }
    val passwordsMatch = password.isNotEmpty() && password == confirmPassword
    val canStart = if (encryptEnabled) {
        password.length >= 6 && passwordsMatch
    } else {
        confirmedNoPasswordRisk
    }

    val fieldColors = vanijyaTextFieldColors()
    val suggestedName = remember(businessName) { VbkConstants.buildBackupFileName(businessName) }

    GlassSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("backup_now_sheet"),
        title = "Backup Now",
        subtitle = suggestedName,
        bottomBar = {
            SheetBottomActionBar(
                primaryLabel = if (destinationMode == VbkDestinationMode.SAF_FILE) "Choose Folder" else "Backup & Share",
                primaryIcon = Icons.Default.Backup,
                primaryEnabled = canStart,
                primaryTestTag = "backup_now_start_btn",
                onPrimaryClick = {
                    onConfirmStart(destinationMode, encryptEnabled, password, includeMedia)
                },
                secondaryLabel = "Cancel",
                secondaryTestTag = "backup_now_cancel_btn",
                onSecondaryClick = onDismiss
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Destination Picker
            Text(
                text = "Destination",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DestinationOptionCard(
                    title = "Save to folder / file",
                    subtitle = "Choose any local folder via File Picker (SAF)",
                    icon = Icons.Default.FolderOpen,
                    selected = destinationMode == VbkDestinationMode.SAF_FILE,
                    onClick = { destinationMode = VbkDestinationMode.SAF_FILE },
                    testTag = "backup_dest_saf"
                )
                DestinationOptionCard(
                    title = "Share backup file (.vbk)",
                    subtitle = "Export and share via Share Sheet (WhatsApp, Drive, Email)",
                    icon = Icons.Default.Share,
                    selected = destinationMode == VbkDestinationMode.SHARE,
                    onClick = { destinationMode = VbkDestinationMode.SHARE },
                    testTag = "backup_dest_share"
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Password Protection (Recommended Default)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Encrypt with password",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusChip(status = "Recommended")
                    }
                    Text(
                        text = "AES-256-GCM • PBKDF2-SHA256 (600,000 rounds)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = encryptEnabled,
                    onCheckedChange = {
                        encryptEnabled = it
                        if (it) confirmedNoPasswordRisk = false
                    },
                    modifier = Modifier.testTag("backup_encrypt_switch")
                )
            }

            if (encryptEnabled) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Backup password (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_password_input")
                )

                // Strength Meter
                if (password.isNotEmpty()) {
                    val strengthColor = when (strength) {
                        PasswordStrength.STRONG -> MaterialTheme.colorScheme.primary
                        PasswordStrength.FAIR -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.error
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Password strength",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = strength.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = strengthColor,
                                modifier = Modifier.testTag("backup_password_strength")
                            )
                        }
                        LinearProgressIndicator(
                            progress = { strength.score },
                            color = strengthColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm backup password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = confirmPassword.isNotEmpty() && !passwordsMatch,
                    supportingText = if (confirmPassword.isNotEmpty() && !passwordsMatch) {
                        { Text("Passwords do not match") }
                    } else null,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_confirm_password_input")
                )

                // Mandatory No-Recovery Warning
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("backup_password_warning")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Password warning",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "If you lose this password the backup cannot be opened. We cannot recover it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            } else {
                // Strong warning when choosing NO password
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("backup_unencrypted_warning")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Unencrypted backup warning",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Warning: Without a password, anyone who gets this .vbk file can read all your business data, invoices, party balances, and staff records.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { confirmedNoPasswordRisk = !confirmedNoPasswordRisk }
                                .testTag("backup_confirm_no_password_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = confirmedNoPasswordRisk,
                                onCheckedChange = { confirmedNoPasswordRisk = it },
                                modifier = Modifier.testTag("backup_confirm_no_password_checkbox")
                            )
                            Text(
                                text = "I understand and want to continue without a password",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Include Media Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Include attachments and images",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Logo, signature, item photos, bill receipts & staff docs (excludes generated PDFs & caches)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = includeMedia,
                    onCheckedChange = { includeMedia = it },
                    modifier = Modifier.testTag("backup_include_media_switch")
                )
            }
        }
    }
}

@Composable
private fun DestinationOptionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Backup Progress & Success / Error Sheet.
 */
@Composable
fun BackupProgressAndResultSheet(
    progress: VbkBackupUiProgress,
    onCancel: () -> Unit,
    onShareLocalFile: (File) -> Unit,
    onDismiss: () -> Unit
) {
    when (progress.phase) {
        VbkOperationPhase.RUNNING -> {
            GlassSheet(
                onDismissRequest = {},
                modifier = Modifier.testTag("backup_progress_sheet"),
                title = "Creating Backup",
                subtitle = if (progress.isEncrypted) "Encrypted AES-256-GCM (.vbk)" else "Unencrypted (.vbk)",
                bottomBar = {
                    SheetBottomActionBar(
                        primaryLabel = "Cancel Backup",
                        primaryIcon = Icons.Default.Cancel,
                        primaryTestTag = "backup_progress_cancel_btn",
                        onPrimaryClick = onCancel
                    )
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = progress.message.ifBlank { "Preparing backup…" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip(status = "${progress.percent}%")
                    }
                    LinearProgressIndicator(
                        progress = { (progress.percent / 100f).coerceIn(0f, 1f) },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                    StepProgressChecklist(steps = progress.steps)
                }
            }
        }

        VbkOperationPhase.COMPLETED -> {
            val localFile = progress.localFilePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
            GlassSheet(
                onDismissRequest = onDismiss,
                modifier = Modifier.testTag("backup_success_sheet"),
                title = "Backup Verified",
                subtitle = progress.fileName,
                bottomBar = {
                    if (localFile != null) {
                        SheetBottomActionBar(
                            primaryLabel = "Share .vbk",
                            primaryIcon = Icons.Default.Share,
                            primaryTestTag = "backup_success_share_btn",
                            onPrimaryClick = { onShareLocalFile(localFile) },
                            secondaryLabel = "Done",
                            secondaryTestTag = "backup_success_done_btn",
                            onSecondaryClick = onDismiss
                        )
                    } else {
                        SheetBottomActionBar(
                            primaryLabel = "Done",
                            primaryIcon = Icons.Default.CheckCircle,
                            primaryTestTag = "backup_success_done_btn",
                            onPrimaryClick = onDismiss
                        )
                    }
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Backup complete",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Checksum verified after writing. Safe to copy or move to another phone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SummaryMetricRow("File size", VbkBackupEngine.formatBytes(progress.sizeBytes))
                    SummaryMetricRow("Destination", progress.destinationLabel)
                    SummaryMetricRow("Encryption", if (progress.isEncrypted) "AES-256-GCM (Password)" else "None")
                    SummaryMetricRow("Total records", "${progress.totalRecords} (${progress.areaCounts.documents} docs, ${progress.areaCounts.parties} parties, ${progress.areaCounts.items} items)")
                    SummaryMetricRow("Media files", "${progress.mediaCount} file(s)")
                }
            }
        }

        VbkOperationPhase.FAILED, VbkOperationPhase.CANCELLED -> {
            GlassSheet(
                onDismissRequest = onDismiss,
                modifier = Modifier.testTag("backup_error_sheet"),
                title = if (progress.phase == VbkOperationPhase.CANCELLED) "Backup Cancelled" else "Backup Failed",
                subtitle = "No partial files left behind",
                bottomBar = {
                    SheetBottomActionBar(
                        primaryLabel = "Close",
                        primaryTestTag = "backup_error_close_btn",
                        onPrimaryClick = onDismiss
                    )
                }
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Backup error",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = progress.errorMessage.ifBlank { progress.message },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        VbkOperationPhase.IDLE -> Unit
    }
}

/**
 * Password prompt sheet shown after reading the public header of an encrypted `.vbk` file.
 */
@Composable
fun RestorePasswordSheet(
    fileName: String,
    iterations: Int,
    errorMessage: String?,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    GlassSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("restore_password_sheet"),
        title = "Enter Backup Password",
        subtitle = fileName,
        bottomBar = {
            SheetBottomActionBar(
                primaryLabel = "Unlock & Verify",
                primaryIcon = Icons.Default.LockOpen,
                primaryEnabled = password.isNotEmpty(),
                primaryTestTag = "restore_password_submit_btn",
                onPrimaryClick = { onSubmit(password) },
                secondaryLabel = "Cancel",
                secondaryTestTag = "restore_password_cancel_btn",
                onSecondaryClick = onDismiss
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "This .vbk archive is encrypted with AES-256-GCM ($iterations PBKDF2 rounds). Enter the backup password to inspect and verify its contents.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Backup password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (showPassword) "Hide password" else "Show password"
                        )
                    }
                },
                isError = !errorMessage.isNullOrBlank(),
                supportingText = if (!errorMessage.isNullOrBlank()) {
                    { Text(errorMessage, modifier = Modifier.testTag("restore_password_error")) }
                } else null,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("restore_password_input")
            )
        }
    }
}

/**
 * Pre-restore Summary & Mode Selection Sheet shown AFTER decrypting and verifying all checksums,
 * BEFORE modifying any live database or media.
 */
@Composable
fun RestoreSummarySheet(
    summary: VbkRestoreSummary,
    isFreshInstall: Boolean,
    hasAppLockConfigured: Boolean,
    biometricEnabled: Boolean,
    lockedMode: VbkRestoreMode? = null,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onConfirmRestore: (VbkRestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedMode by rememberSaveable(lockedMode) {
        mutableStateOf(lockedMode ?: VbkRestoreMode.REPLACE_ALL)
    }
    var confirmedReplace by rememberSaveable { mutableStateOf(isFreshInstall) }
    var typedReplaceConfirm by rememberSaveable { mutableStateOf("") }
    var showPinGate by rememberSaveable { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    val needsExplicitReplaceConfirm = selectedMode == VbkRestoreMode.REPLACE_ALL &&
        summary.comparison.hasExistingData && !isFreshInstall
    val needsAuthGate = needsExplicitReplaceConfirm && hasAppLockConfigured
    val needsTypedConfirm = needsExplicitReplaceConfirm && !hasAppLockConfigured
    val restoreBtnEnabled = when {
        needsTypedConfirm -> confirmedReplace && typedReplaceConfirm.trim().equals("REPLACE", ignoreCase = true)
        needsExplicitReplaceConfirm -> confirmedReplace
        else -> true
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("restore_summary_sheet"),
        title = "Review Backup Before Restore",
        subtitle = summary.sourceFileName,
        bottomBar = {
            SheetBottomActionBar(
                primaryLabel = if (selectedMode == VbkRestoreMode.REPLACE_ALL) "Restore Data" else "Add Firm",
                primaryIcon = Icons.Default.Restore,
                primaryEnabled = restoreBtnEnabled && !showPinGate,
                primaryTestTag = "restore_summary_confirm_btn",
                onPrimaryClick = {
                    if (needsAuthGate) {
                        val activity = context as? FragmentActivity
                        if (activity != null && biometricEnabled) {
                            BiometricAuthHelper.promptBiometric(
                                activity = activity,
                                title = "Confirm Data Restore",
                                subtitle = "Authenticate to replace local business data",
                                onSuccess = { onConfirmRestore(selectedMode) },
                                onUsePinFallback = { showPinGate = true }
                            )
                        } else {
                            showPinGate = true
                        }
                    } else {
                        onConfirmRestore(selectedMode)
                    }
                },
                secondaryLabel = "Cancel",
                secondaryTestTag = "restore_summary_cancel_btn",
                onSecondaryClick = onDismiss
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Core Backup Metadata
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = summary.primaryBusinessName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        StatusChip(status = if (summary.isEncrypted) "Encrypted" else "Verified")
                    }
                    SummaryMetricRow("Backup date", summary.createdAtLocal)
                    SummaryMetricRow("App version", "v${summary.appVersionName}")
                    if (summary.willMigrateSchema) {
                        Text(
                            text = "Older backup format detected — will update automatically before restoring.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    SummaryMetricRow("Media files", "${summary.mediaCount} file(s) (${VbkBackupEngine.formatBytes(summary.mediaTotalBytes)})")
                }
            }

            // Record counts per area
            Text(
                text = "Records in backup (${summary.totalRecords} total)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SummaryMetricRow("Parties", "${summary.areaCounts.parties}")
                SummaryMetricRow("Items & Stock", "${summary.areaCounts.items}")
                SummaryMetricRow("Documents (Invoices & Bills)", "${summary.areaCounts.documents}")
                SummaryMetricRow("Payments & Expenses", "${summary.areaCounts.payments} payments • ${summary.areaCounts.expenses} expenses")
                SummaryMetricRow("Staff & Payroll", "${summary.areaCounts.employees} staff • ${summary.areaCounts.payrollRuns} payroll runs")
                SummaryMetricRow("Tax & Assets", "${summary.areaCounts.fixedAssets} assets • ${summary.areaCounts.gstSnapshots} GST • ${summary.areaCounts.tdsTcsEntries} TDS/TCS")
            }

            // Comparison with current data (when not fresh install)
            if (summary.comparison.hasExistingData && !isFreshInstall) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.testTag("restore_comparison_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Comparison with current data",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Current: ${summary.comparison.currentCounts.documents} invoices. Backup: ${summary.comparison.backupCounts.documents} invoices.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Current: ${summary.comparison.currentCounts.parties} parties, ${summary.comparison.currentCounts.items} items. Backup: ${summary.comparison.backupCounts.parties} parties, ${summary.comparison.backupCounts.items} items.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Restore mode picker
            Text(
                text = "Restore mode",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (lockedMode == null || lockedMode == VbkRestoreMode.REPLACE_ALL) {
                DestinationOptionCard(
                    title = VbkRestoreMode.REPLACE_ALL.label,
                    subtitle = "Takes a safety snapshot first, validates everything, then swaps atomically.",
                    icon = Icons.Default.Restore,
                    selected = selectedMode == VbkRestoreMode.REPLACE_ALL,
                    onClick = { if (lockedMode == null) selectedMode = VbkRestoreMode.REPLACE_ALL },
                    testTag = "restore_mode_replace_all"
                )
            }
            if ((summary.comparison.hasExistingData && !isFreshInstall && lockedMode == null) || lockedMode == VbkRestoreMode.NEW_BUSINESS) {
                DestinationOptionCard(
                    title = VbkRestoreMode.NEW_BUSINESS.label,
                    subtitle = "Adds a second firm with fresh IDs and leaves all existing businesses untouched.",
                    icon = Icons.Default.Backup,
                    selected = selectedMode == VbkRestoreMode.NEW_BUSINESS,
                    onClick = { if (lockedMode == null) selectedMode = VbkRestoreMode.NEW_BUSINESS },
                    testTag = "restore_mode_new_business"
                )
            }

            if (needsExplicitReplaceConfirm) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { confirmedReplace = !confirmedReplace }
                        .testTag("restore_confirm_replace_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmedReplace,
                        onCheckedChange = { confirmedReplace = it },
                        modifier = Modifier.testTag("restore_confirm_replace_checkbox")
                    )
                    Text(
                        text = "I understand this will replace all current data (an automatic safety snapshot will be saved first).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (needsTypedConfirm) {
                    OutlinedTextField(
                        value = typedReplaceConfirm,
                        onValueChange = { typedReplaceConfirm = it },
                        label = { Text("Type REPLACE to confirm") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_replace_typed_confirm_input")
                    )
                }
            }

            // Inline PIN re-authentication gate when replacing existing locked data
            if (showPinGate) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Confirm current app PIN to replace data",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                            label = { Text("6-digit App PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            isError = pinError != null,
                            supportingText = pinError?.let { { Text(it) } },
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("restore_reauth_pin_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showPinGate = false }) { Text("Cancel") }
                            TextButton(
                                enabled = pinInput.length == 6,
                                onClick = {
                                    onVerifyPin(pinInput) { ok ->
                                        if (ok) {
                                            pinError = null
                                            showPinGate = false
                                            onConfirmRestore(selectedMode)
                                        } else {
                                            pinError = "Incorrect PIN. Try again."
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("restore_reauth_pin_confirm_btn")
                            ) {
                                Text("Verify & Restore")
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Restore Progress Sheet (shows Safety Snapshot -> Temp DB & Migration -> Validation -> Atomic Swap).
 */
@Composable
fun RestoreProgressSheet(
    percent: Int,
    message: String,
    steps: List<VbkBackupProgressStep>
) {
    GlassSheet(
        onDismissRequest = {},
        modifier = Modifier.testTag("restore_progress_sheet"),
        title = "Restoring Backup",
        subtitle = "Validating before swapping live data"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.ifBlank { "Working…" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(status = "$percent%")
            }
            LinearProgressIndicator(
                progress = { (percent / 100f).coerceIn(0f, 1f) },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
            StepProgressChecklist(steps = steps)
        }
    }
}

/**
 * Post-Restore Success & New PIN / Biometric Setup Sheet.
 */
@Composable
fun RestoreSuccessAndPinSheet(
    result: VbkRestoreResult,
    onFinish: (newPin: String?, enableBiometric: Boolean, deleteSafetySnapshot: Boolean) -> Unit
) {
    var createNewPin by rememberSaveable { mutableStateOf(result.mode == VbkRestoreMode.REPLACE_ALL) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var enableBiometric by rememberSaveable { mutableStateOf(false) }
    var deleteSafety by rememberSaveable { mutableStateOf(false) }

    val pinValid = !createNewPin || (pin.length == 6 && pin == confirmPin)

    GlassSheet(
        onDismissRequest = {},
        modifier = Modifier.testTag("restore_success_sheet"),
        title = "Restore Complete",
        subtitle = result.restoredBusinessName,
        bottomBar = {
            SheetBottomActionBar(
                primaryLabel = "Open Dashboard",
                primaryIcon = Icons.Default.CheckCircle,
                primaryEnabled = pinValid,
                primaryTestTag = "restore_open_dashboard_btn",
                onPrimaryClick = {
                    onFinish(
                        if (createNewPin && result.mode == VbkRestoreMode.REPLACE_ALL) pin else null,
                        createNewPin && enableBiometric,
                        deleteSafety
                    )
                },
                secondaryLabel = if (result.mode == VbkRestoreMode.REPLACE_ALL) "Skip for now" else null,
                secondaryTestTag = if (result.mode == VbkRestoreMode.REPLACE_ALL) "restore_skip_pin_btn" else null,
                onSecondaryClick = if (result.mode == VbkRestoreMode.REPLACE_ALL) {
                    { onFinish(null, false, deleteSafety) }
                } else null
            )
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Restore succeeded",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${result.totalRecords} records & ${result.mediaCount} media files restored and validated.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            SummaryMetricRow("Documents", "${result.areaCounts.documents}")
            SummaryMetricRow("Parties & Items", "${result.areaCounts.parties} parties • ${result.areaCounts.items} items")
            if (result.validationReport.migratedFromVersion != result.validationReport.migratedToVersion) {
                SummaryMetricRow("Data format", "Updated to latest version")
            }

            if (result.safetySnapshotPath.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { deleteSafety = !deleteSafety },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = deleteSafety, onCheckedChange = { deleteSafety = it })
                    Text(
                        text = "Delete temporary safety snapshot now (you can also delete it later from Backup & Restore)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (result.mode == VbkRestoreMode.REPLACE_ALL) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Create a new 6-digit App PIN",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Old PIN & fingerprint are never carried across backups. Set a new PIN or keep none.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = createNewPin,
                        onCheckedChange = { createNewPin = it },
                        modifier = Modifier.testTag("restore_set_pin_switch")
                    )
                }
                if (createNewPin) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                        label = { Text("New 6-digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_new_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Confirm 6-digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = confirmPin.isNotEmpty() && confirmPin != pin,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_confirm_pin_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Enable fingerprint / biometric unlock",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(checked = enableBiometric, onCheckedChange = { enableBiometric = it })
                    }
                }
            }
        }
    }
}

@Composable
internal fun SheetBottomActionBar(
    primaryLabel: String,
    primaryIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    primaryEnabled: Boolean = true,
    primaryTestTag: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    secondaryTestTag: String? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!secondaryLabel.isNullOrBlank() && onSecondaryClick != null) {
            VanijyaButton(
                text = secondaryLabel,
                isOutlined = true,
                onClick = onSecondaryClick,
                modifier = Modifier.weight(1f),
                testTag = secondaryTestTag ?: "sheet_secondary_btn"
            )
        }
        VanijyaButton(
            text = primaryLabel,
            icon = primaryIcon,
            enabled = primaryEnabled,
            onClick = onPrimaryClick,
            modifier = Modifier.weight(1f),
            testTag = primaryTestTag
        )
    }
}

@Composable
private fun StepProgressChecklist(steps: List<VbkBackupProgressStep>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        steps.forEach { step ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (step.detail.isNotBlank()) {
                        Text(
                            text = step.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusChip(
                    status = when (step.status) {
                        "DONE" -> "Done"
                        "RUNNING" -> "Running"
                        "FAILED" -> "Failed"
                        else -> "Pending"
                    }
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f)
        )
    }
}

/**
 * Reusable Backup & Restore History Section + Safety Snapshot Banner + SAF Launchers
 * embedded inside `BackupRestoreSubScreen` (Settings > Data > Backup and Restore).
 */
@Composable
fun BackupRestorePrimaryCardAndHistory(
    businessName: String,
    biometricEnabled: Boolean,
    props: SettingsBackupRestoreProps,
    snackbar: VanijyaSnackbarController,
    expandedSections: MutableMap<String, Boolean>,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var showBackupNowSheet by rememberSaveable { mutableStateOf(false) }

    // Pending SAF CreateDocument payload (password held only in Compose memory until SAF returns)
    var pendingSafEncrypt by remember { mutableStateOf(true) }
    var pendingSafPassword by remember { mutableStateOf("") }
    var pendingSafIncludeMedia by remember { mutableStateOf(true) }

    val safCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) {
            snackbar.show("Backup destination cancelled", VanijyaSnackbarType.INFO)
            pendingSafPassword = ""
            return@rememberLauncherForActivityResult
        }
        val displayName = queryDisplayName(context, uri).ifBlank { VbkConstants.buildBackupFileName(businessName) }
        val pwChars = if (pendingSafEncrypt && pendingSafPassword.isNotEmpty()) pendingSafPassword.toCharArray() else null
        pendingSafPassword = ""
        props.onStartBackup(
            VbkBackupOptions(
                businessName = businessName,
                destinationMode = VbkDestinationMode.SAF_FILE,
                destinationUriString = uri.toString(),
                destinationLabel = displayName,
                includeMedia = pendingSafIncludeMedia,
                encryptWithPassword = pendingSafEncrypt
            ),
            pwChars
        )
    }

    val safOpenRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val (name, size) = queryDisplayNameAndSize(context, uri)
        props.onPickRestoreUri(uri, name.ifBlank { "backup.vbk" }, size)
    }

    fun shareVbkFile(file: File) {
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "Vanijya Offline Backup (${file.name})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Vanijya Backup (.vbk)"))
        }.onFailure {
            snackbar.show("Unable to share backup file", VanijyaSnackbarType.ERROR)
        }
    }

    // Interrupted restore banner if cleaned on startup
    if (props.interruptedRestoreRecovered) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = "Interrupted restore cleaned",
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "An interrupted previous restore was detected and cleaned safely. Your existing data remained intact.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    // Safety Snapshot cleanup offer banner
    if (props.pendingSafetySnapshotPath.isNotBlank() && File(props.pendingSafetySnapshotPath).exists()) {
        val snapFile = File(props.pendingSafetySnapshotPath)
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("safety_snapshot_banner")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Safety snapshot available",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusChip(status = VbkBackupEngine.formatBytes(snapFile.length()))
                }
                Text(
                    text = "Saved automatically before your last restore. Once you confirm your restored data looks right, you can remove it to free space.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VanijyaButton(
                    text = "Delete Safety Snapshot",
                    icon = Icons.Default.Delete,
                    isOutlined = true,
                    onClick = {
                        val latestLogId = props.restoreLogs.firstOrNull {
                            it.safetySnapshotPath == props.pendingSafetySnapshotPath
                        }?.id.orEmpty()
                        props.onDeleteSafetySnapshot(latestLogId, props.pendingSafetySnapshotPath)
                        snackbar.show("Safety snapshot deleted", VanijyaSnackbarType.SUCCESS)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "delete_safety_snapshot_btn"
                )
            }
        }
    }

    fun shareVbkUri(uri: Uri, fileName: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Vanijya Offline Backup ($fileName)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Vanijya Backup (.vbk)"))
        }.onFailure {
            snackbar.show("File moved or permission expired — locate it in your saved folder", VanijyaSnackbarType.INFO)
        }
    }

    // 1. Top Glass Backup Health Card (Safe / Backup due / Never backed up) + 2 primary buttons
    BackupHealthGlassCard(
        health = props.step8BProps.backupHealth,
        onBackupNow = { showBackupNowSheet = true },
        onRestoreBackup = { safOpenRestoreLauncher.launch(arrayOf("*/*")) }
    )

    // 2. Auto-Backup Section
    AutoBackupCollapsibleSection(
        settings = props.step8BProps.autoBackupSettings,
        expandedSections = expandedSections,
        snackbar = snackbar,
        onUpdateSettings = props.step8BProps.onUpdateAutoBackupSettings,
        onSavePassword = props.step8BProps.onSaveAutoBackupPassword,
        onClearPassword = props.step8BProps.onClearAutoBackupPassword,
        onRunAutoBackupNow = props.step8BProps.onRunAutoBackupNow
    )

    // 3. Backup History Section
    CollapsibleSection(
        sectionKey = "data_vbk_history",
        title = "Backup history",
        subtitle = "${props.backupLogs.size} backup(s) • ${props.restoreLogs.size} restore(s)",
        defaultExpanded = false,
        expandedStateMap = expandedSections,
        testTag = "settings_vbk_history_section"
    ) {
        Text(
            text = "Backup files live where you saved them on your device or external storage. Vanijya never uploads them.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("backup_history_local_note")
        )
        if (props.backupLogs.isEmpty() && props.restoreLogs.isEmpty()) {
            Text(
                text = "No backups or restores recorded yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
            props.backupLogs.take(15).forEach { log ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = log.fileName,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${fmt.format(Date(log.createdAtMs))} • ${VbkBackupEngine.formatBytes(log.sizeBytes)} • ${log.totalRecords} rec",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = log.destinationLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusChip(status = if (log.isEncrypted) "Encrypted" else "Not encrypted")
                            val localF = log.localPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
                            val safUri = log.destinationUri.takeIf { it.startsWith("content://") }?.let { Uri.parse(it) }
                            if (localF != null || safUri != null) {
                                IconButton(
                                    onClick = {
                                        if (localF != null) shareVbkFile(localF)
                                        else if (safUri != null) shareVbkUri(safUri, log.fileName)
                                    },
                                    modifier = Modifier.testTag("backup_history_share_${log.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share backup file",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (props.restoreLogs.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "Restore history",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Recent Restores",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                props.restoreLogs.take(5).forEach { rLog ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${rLog.sourceBusinessName} (${rLog.sourceFileName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${fmt.format(Date(rLog.restoredAtMs))} • ${rLog.totalRecords} records",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusChip(status = if (rLog.restoreMode == VbkRestoreMode.NEW_BUSINESS.name) "New Firm" else "Replaced")
                    }
                }
            }
        }
    }

    // 4. Export & Import (Excel and CSV)
    ExportImportCollapsibleSection(
        expandedSections = expandedSections,
        snackbar = snackbar,
        props = props.step8BProps
    )

    // 5. Import from Vyapar (Best Effort)
    VyaparImportCollapsibleSection(
        expandedSections = expandedSections,
        snackbar = snackbar,
        props = props.step8BProps
    )

    // 6. Verify a Backup File (Read-Only Integrity Check)
    VerifyBackupCollapsibleSection(
        expandedSections = expandedSections,
        snackbar = snackbar,
        props = props.step8BProps
    )

    // ---- Modal Sheets ----
    if (showBackupNowSheet) {
        BackupNowSheet(
            businessName = businessName,
            onDismiss = { showBackupNowSheet = false },
            onConfirmStart = { mode, encrypt, pw, includeMedia ->
                showBackupNowSheet = false
                if (mode == VbkDestinationMode.SAF_FILE) {
                    pendingSafEncrypt = encrypt
                    pendingSafPassword = pw
                    pendingSafIncludeMedia = includeMedia
                    safCreateLauncher.launch(VbkConstants.buildBackupFileName(businessName))
                } else {
                    val pwChars = if (encrypt && pw.isNotEmpty()) pw.toCharArray() else null
                    props.onStartBackup(
                        VbkBackupOptions(
                            businessName = businessName,
                            destinationMode = VbkDestinationMode.SHARE,
                            destinationLabel = "Share (.vbk)",
                            includeMedia = includeMedia,
                            encryptWithPassword = encrypt
                        ),
                        pwChars
                    )
                }
            }
        )
    }

    if (props.backupProgress.phase != VbkOperationPhase.IDLE) {
        BackupProgressAndResultSheet(
            progress = props.backupProgress,
            onCancel = props.onCancelBackup,
            onShareLocalFile = { shareVbkFile(it) },
            onDismiss = props.onResetBackupProgress
        )
    }

    if (props.restoreState.lockedMode != VbkRestoreMode.NEW_BUSINESS) {
        SharedRestoreFlowModalHost(
            restoreState = props.restoreState,
            isFreshInstall = props.isFreshInstall,
            hasAppLockConfigured = props.hasAppLockConfigured,
            biometricEnabled = biometricEnabled,
            onVerifyPin = onVerifyPin,
            onSubmitPassword = props.onSubmitRestorePassword,
            onExecuteRestore = props.onExecuteRestore,
            onCompletePostRestorePinSetup = props.onCompletePostRestorePinSetup,
            onDismiss = props.onDismissRestoreFlow,
            onOpenDashboardAfterRestore = props.onOpenDashboardAfterRestore
        )
    }
}

/**
 * Reusable modal host for the real `.vbk` restore engine, shared across:
 * 1) Welcome first-run "Restore from backup" (Light Glass theme, no PIN prompt)
 * 2) Settings > Data > Backup and Restore
 * 3) Avatar menu > "Backup and Restore"
 * 4) Switch Firm > Add firm > "Restore from backup" (locked to `NEW_BUSINESS` mode)
 */
@Composable
fun SharedRestoreFlowModalHost(
    restoreState: VbkRestoreUiState,
    isFreshInstall: Boolean,
    hasAppLockConfigured: Boolean,
    biometricEnabled: Boolean,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(true) },
    onSubmitPassword: (CharArray) -> Unit,
    onExecuteRestore: (VbkRestoreMode) -> Unit,
    onCompletePostRestorePinSetup: (pin: String?, enableBiometric: Boolean, deleteSafetySnapshot: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onOpenDashboardAfterRestore: () -> Unit
) {
    when (restoreState.stage) {
        VbkRestoreUiStage.INSPECTING -> {
            RestoreProgressSheet(
                percent = restoreState.progressPercent,
                message = restoreState.progressMessage.ifBlank { "Reading backup header & checksums…" },
                steps = restoreState.steps
            )
        }
        VbkRestoreUiStage.PASSWORD_REQUIRED -> {
            RestorePasswordSheet(
                fileName = restoreState.selectedFileName,
                iterations = restoreState.iterations,
                errorMessage = restoreState.passwordError,
                onSubmit = { pw -> onSubmitPassword(pw.toCharArray()) },
                onDismiss = onDismiss
            )
        }
        VbkRestoreUiStage.SUMMARY_READY -> {
            val summary = restoreState.preparedSession?.summary
            if (summary != null) {
                RestoreSummarySheet(
                    summary = summary,
                    isFreshInstall = isFreshInstall,
                    hasAppLockConfigured = if (isFreshInstall) false else hasAppLockConfigured,
                    biometricEnabled = if (isFreshInstall) false else biometricEnabled,
                    lockedMode = restoreState.lockedMode,
                    onVerifyPin = onVerifyPin,
                    onConfirmRestore = onExecuteRestore,
                    onDismiss = onDismiss
                )
            }
        }
        VbkRestoreUiStage.RESTORING -> {
            RestoreProgressSheet(
                percent = restoreState.progressPercent,
                message = restoreState.progressMessage,
                steps = restoreState.steps
            )
        }
        VbkRestoreUiStage.COMPLETED_PIN_SETUP -> {
            val res = restoreState.result
            if (res != null) {
                RestoreSuccessAndPinSheet(
                    result = res,
                    onFinish = { pin, bio, deleteSafety ->
                        onCompletePostRestorePinSetup(pin, bio, deleteSafety)
                        onOpenDashboardAfterRestore()
                    }
                )
            }
        }
        VbkRestoreUiStage.ERROR -> {
            GlassSheet(
                onDismissRequest = onDismiss,
                modifier = Modifier.testTag("restore_error_sheet"),
                title = "Cannot Restore Backup",
                subtitle = restoreState.selectedFileName,
                bottomBar = {
                    SheetBottomActionBar(
                        primaryLabel = "Close",
                        primaryTestTag = "restore_error_close_btn",
                        onPrimaryClick = onDismiss
                    )
                }
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Restore error",
                        tint = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = restoreState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        VbkRestoreUiStage.IDLE -> Unit
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String =
    queryDisplayNameAndSize(context, uri).first

private fun queryDisplayNameAndSize(context: android.content.Context, uri: Uri): Pair<String, Long> {
    var name = ""
    var size = 0L
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) name = c.getString(nameIdx).orEmpty()
                if (sizeIdx >= 0) size = c.getLong(sizeIdx)
            }
        }
    }
    return name to size
}
