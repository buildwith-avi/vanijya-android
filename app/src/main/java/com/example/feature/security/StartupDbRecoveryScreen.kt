package com.example.feature.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.backup.VbkRestoreMode
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.diagnostics.AppDiagnosticsStore
import com.example.feature.settings.SharedRestoreFlowModalHost
import com.example.feature.settings.VbkRestoreUiStage
import com.example.feature.settings.VbkRestoreUiState
import com.example.ui.theme.CoralError

/**
 * Step 9C: Friendly startup database integrity recovery screen.
 * Shown if the encrypted SQLCipher vault fails startup quick_check or cannot be opened,
 * offering one-tap Restore from Backup (.vbk), Copy Diagnostics, or Confirmed Reset.
 */
@Composable
fun StartupDbRecoveryScreen(
    errorSummary: String,
    restoreState: VbkRestoreUiState,
    onPickRestoreUri: (android.net.Uri, String, Long) -> Unit,
    onSubmitRestorePassword: (CharArray) -> Unit,
    onExecuteRestore: (VbkRestoreMode) -> Unit,
    onCompletePostRestorePinSetup: (String?, Boolean, Boolean) -> Unit,
    onDismissRestoreFlow: () -> Unit,
    onRetryStartupCheck: () -> Unit,
    onConfirmResetVault: () -> Unit
) {
    val context = LocalContext.current
    val snackbar = rememberVanijyaSnackbarController()
    var showResetConfirm by remember { mutableStateOf(false) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var name = "vanijya_backup.vbk"
            var size = 0L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0) name = c.getString(nIdx) ?: name
                        if (sIdx >= 0) size = c.getLong(sIdx)
                    }
                }
            }
            onPickRestoreUri(uri, name, size)
        }
    }

    GlassBackgroundBox(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { VanijyaSnackbarHost(snackbar.hostState) },
            bottomBar = {
                BottomActionBar {
                    VanijyaButton(
                        text = "Restore from Backup (.vbk)",
                        icon = Icons.Default.Restore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("startup_recovery_restore_btn"),
                        onClick = { openBackupLauncher.launch(arrayOf("*/*")) }
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Database verification issue",
                    tint = CoralError,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = "Vault Integrity Check Needed",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Vanijya detected an issue while opening or verifying the encrypted local database. Your existing files have not been deleted — restore your latest .vbk backup to recover safely.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Diagnostic Summary (Non-Sensitive)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = AppDiagnosticsStore.sanitizeMessage(errorSummary.ifBlank { "SQLite quick_check reported an integrity error." }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                VanijyaButton(
                    text = "Copy Diagnostic Info",
                    icon = Icons.Default.ContentCopy,
                    isOutlined = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_recovery_copy_btn"),
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val payload = AppDiagnosticsStore.formatForClipboard(context)
                        cm?.setPrimaryClip(ClipData.newPlainText("Vanijya Diagnostics", payload))
                        snackbar.show("Non-sensitive diagnostics copied", VanijyaSnackbarType.INFO)
                    }
                )

                VanijyaButton(
                    text = "Retry Verification",
                    isOutlined = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_recovery_retry_btn"),
                    onClick = onRetryStartupCheck
                )

                TextButton(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.testTag("startup_recovery_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = CoralError,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Reset Vault & Start Fresh", color = CoralError)
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset corrupted vault?") },
            text = {
                Text("This clears the unreadable local database file and returns to First-Run Setup so you can set up a fresh business or restore a .vbk backup.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        onConfirmResetVault()
                    }
                ) {
                    Text("Reset & Start Fresh", color = CoralError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (restoreState.stage != VbkRestoreUiStage.IDLE) {
        SharedRestoreFlowModalHost(
            restoreState = restoreState,
            isFreshInstall = true,
            hasAppLockConfigured = false,
            biometricEnabled = false,
            onSubmitPassword = onSubmitRestorePassword,
            onExecuteRestore = onExecuteRestore,
            onCompletePostRestorePinSetup = onCompletePostRestorePinSetup,
            onDismiss = onDismissRestoreFlow,
            onOpenDashboardAfterRestore = onRetryStartupCheck
        )
    }
}
