package com.example.feature.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.backup.VbkConstants
import com.example.core.database.CompanyEntity
import com.example.core.database.FirmActivityLogEntity
import com.example.core.database.FirmDataSummary
import com.example.core.database.FirmDeleteEngine
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassCardFlat
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaCheckboxColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.AppRole
import com.example.ui.theme.CoralError
import com.example.ui.theme.DangerBorderLight
import com.example.ui.theme.DangerSurfaceLight
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.StatusCoralTextDark
import com.example.ui.theme.StatusEmeraldTextLight
import com.example.ui.theme.StatusRedTextLight
import com.example.ui.theme.LocalVanijyaGlass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FirmManagementProps(
    val recentlyDeletedCompanies: List<CompanyEntity> = emptyList(),
    val firmActivityLogs: List<FirmActivityLogEntity> = emptyList(),
    val activeRole: AppRole = AppRole.OWNER,
    val hasPinLock: Boolean = false,
    val biometricEnabled: Boolean = false,
    val onInspectFirmData: (String, (FirmDataSummary) -> Unit) -> Unit = { id, cb ->
        cb(FirmDataSummary(companyId = id, businessName = ""))
    },
    val onBackupSingleFirm: (CompanyEntity, Uri?, CharArray?, (Boolean, String) -> Unit) -> Unit = { _, _, _, cb ->
        cb(true, "Backed up")
    },
    val onSoftDeleteFirm: (String, (Boolean, String) -> Unit) -> Unit = { _, cb ->
        cb(true, "Moved to Recently Deleted")
    },
    val onRestoreFirm: (String, (Boolean, String) -> Unit) -> Unit = { _, cb ->
        cb(true, "Firm restored")
    },
    val onPermanentlyDeleteFirm: (String, (Boolean, String) -> Unit) -> Unit = { _, cb ->
        cb(true, "Firm permanently deleted")
    },
    val onVerifyPin: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(true) },
    val onBiometricVerify: ((Boolean) -> Unit) -> Unit = { cb -> cb(false) }
)

/**
 * Fast single confirmation sheet for deleting an empty firm (no transactions or master data).
 */
@Composable
fun FirmDeleteEmptySheet(
    company: CompanyEntity,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Delete empty firm?",
        subtitle = "${company.businessName} has no transactions or master data."
    ) {
        Text(
            text = "You can still restore this firm from Recently deleted for ${FirmDeleteEngine.RETENTION_DAYS} days.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VanijyaButton(
                text = "Cancel",
                isOutlined = true,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                testTag = "firm_delete_empty_cancel_btn"
            )
            VanijyaButton(
                text = "Delete",
                icon = Icons.Default.DeleteForever,
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                onClick = onConfirmDelete,
                modifier = Modifier.weight(1f),
                testTag = "firm_delete_empty_confirm_btn"
            )
        }
    }
}

/**
 * Caution flow sheet for deleting a firm that contains data:
 * (a) Coral warning summary with record counts & storage size + 30-day restore note
 * (b) Highlighted "Back up this firm first" creating a single-firm .vbk backup -> "Backed up" chip
 * (c) Exact firm name match + "I understand" checkbox
 * (d) PIN or biometric verification if app lock is configured
 */
@Composable
fun FirmDeleteCautionSheet(
    company: CompanyEntity,
    summary: FirmDataSummary,
    hasPinLock: Boolean,
    biometricEnabled: Boolean,
    onBackupSingleFirm: (CompanyEntity, Uri?, CharArray?, (Boolean, String) -> Unit) -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onBiometricVerify: ((Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val glass = LocalVanijyaGlass.current
    val fieldColors = vanijyaTextFieldColors()
    val coralBg = if (glass.isDark) CoralError.copy(alpha = 0.18f) else DangerSurfaceLight
    val coralBorder = if (glass.isDark) CoralError.copy(alpha = 0.55f) else DangerBorderLight.copy(alpha = 0.55f)
    val coralInk = if (glass.isDark) StatusCoralTextDark else StatusRedTextLight
    val successInk = if (glass.isDark) EmeraldPrimary else StatusEmeraldTextLight

    var isBackingUp by remember { mutableStateOf(false) }
    var isBackedUp by rememberSaveable(company.id) { mutableStateOf(false) }
    var backupStatusText by rememberSaveable(company.id) { mutableStateOf<String?>(null) }
    var showBackupPasswordPrompt by remember { mutableStateOf(false) }
    var pendingBackupUri by remember { mutableStateOf<Uri?>(null) }

    var typedName by rememberSaveable(company.id) { mutableStateOf("") }
    var understoodChecked by rememberSaveable(company.id) { mutableStateOf(false) }
    var pinInput by rememberSaveable(company.id) { mutableStateOf("") }
    var pinVerified by rememberSaveable(company.id) { mutableStateOf(!hasPinLock) }
    var pinError by remember { mutableStateOf<String?>(null) }

    val exactNameMatches = typedName.trim() == company.businessName.trim()
    val canDelete = exactNameMatches && understoodChecked && (!hasPinLock || pinVerified)

    val createBackupDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            pendingBackupUri = uri
            showBackupPasswordPrompt = true
        }
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Delete firm",
        subtitle = company.businessName
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("firm_delete_caution_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // (a) Coral warning summary with counts & 30-day recovery window
            Surface(
                color = coralBg,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, coralBorder, RoundedCornerShape(18.dp))
                    .testTag("firm_delete_coral_warning")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Warning",
                            tint = coralInk,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "This will remove everything in ${company.businessName}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = coralInk
                        )
                    }
                    FirmCountGrid(summary = summary, textColor = coralInk)
                    Text(
                        text = "You can restore it for ${FirmDeleteEngine.RETENTION_DAYS} days.",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = coralInk
                    )
                }
            }

            // (b) Highlighted "Back up this firm first" action
            GlassCardFlat(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                accentTint = if (isBackedUp) EmeraldPrimary else MaterialTheme.colorScheme.primary,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Recommended before deleting",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = backupStatusText ?: "Save a .vbk backup of only ${company.businessName}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isBackedUp) successInk else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isBackedUp) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(EmeraldPrimary.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("firm_delete_backed_up_chip"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Backed up",
                                tint = successInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Backed up",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = successInk
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                VanijyaButton(
                    text = if (isBackingUp) "Creating backup…" else if (isBackedUp) "Back up again" else "Back up this firm first",
                    icon = Icons.Default.Backup,
                    enabled = !isBackingUp,
                    onClick = {
                        val suggested = VbkConstants.buildBackupFileName(company.businessName)
                        runCatching {
                            createBackupDocLauncher.launch(suggested)
                        }.onFailure {
                            // Fallback for environments without SAF document picker (e.g. automated tests)
                            isBackingUp = true
                            onBackupSingleFirm(company, null, null) { ok, msg ->
                                isBackingUp = false
                                isBackedUp = ok
                                backupStatusText = msg
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "firm_delete_backup_first_btn"
                )
            }

            // (c) Type exact firm name + "I understand" checkbox
            OutlinedTextField(
                value = typedName,
                onValueChange = { typedName = it },
                label = { Text("Type \"${company.businessName}\" to confirm") },
                singleLine = true,
                colors = fieldColors,
                isError = typedName.isNotBlank() && !exactNameMatches,
                supportingText = {
                    if (typedName.isNotBlank() && !exactNameMatches) {
                        Text("Must match exact firm name", color = MaterialTheme.colorScheme.error)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("firm_delete_name_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { understoodChecked = !understoodChecked }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = understoodChecked,
                    onCheckedChange = { understoodChecked = it },
                    colors = vanijyaCheckboxColors(),
                    modifier = Modifier.testTag("firm_delete_understand_checkbox")
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "I understand this firm will be moved to Recently deleted for ${FirmDeleteEngine.RETENTION_DAYS} days and then permanently erased.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // (d) App Lock verification (PIN or fingerprint) if configured
            if (hasPinLock) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { raw ->
                                val digits = raw.filter(Char::isDigit).take(6)
                                pinInput = digits
                                pinError = null
                                if (digits.length >= 4) {
                                    onVerifyPin(digits) { ok ->
                                        pinVerified = ok
                                        pinError = if (ok) null else if (digits.length == 6) "Incorrect PIN" else null
                                    }
                                } else {
                                    pinVerified = false
                                }
                            },
                            label = { Text(if (pinVerified) "PIN verified" else "Enter Owner PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = fieldColors,
                            isError = pinError != null,
                            supportingText = {
                                if (pinError != null) {
                                    Text(pinError!!, color = MaterialTheme.colorScheme.error)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("firm_delete_pin_input")
                        )
                        if (biometricEnabled && !pinVerified) {
                            VanijyaButton(
                                text = "Use Biometric",
                                icon = Icons.Default.Fingerprint,
                                isOutlined = true,
                                onClick = {
                                    onBiometricVerify { ok ->
                                        if (ok) {
                                            pinVerified = true
                                            pinError = null
                                        } else {
                                            pinError = "Biometric verification unavailable or cancelled"
                                        }
                                    }
                                },
                                testTag = "firm_delete_biometric_btn"
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VanijyaButton(
                    text = "Cancel",
                    isOutlined = true,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    testTag = "firm_delete_cancel_btn"
                )
                VanijyaButton(
                    text = "Delete firm",
                    icon = Icons.Default.DeleteForever,
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    enabled = canDelete,
                    onClick = onConfirmDelete,
                    modifier = Modifier.weight(1.2f),
                    testTag = "firm_delete_confirm_btn"
                )
            }
        }
    }

    if (showBackupPasswordPrompt) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                showBackupPasswordPrompt = false
                pendingBackupUri = null
            },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Protect firm backup (optional)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a backup password to encrypt this .vbk archive with AES-256-GCM, or leave blank for an unencrypted archive.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pw,
                        onValueChange = { pw = it },
                        label = { Text("Backup password (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uri = pendingBackupUri
                        val pwChars = pw.takeIf { it.isNotEmpty() }?.toCharArray()
                        showBackupPasswordPrompt = false
                        pendingBackupUri = null
                        isBackingUp = true
                        onBackupSingleFirm(company, uri, pwChars) { ok, msg ->
                            isBackingUp = false
                            isBackedUp = ok
                            backupStatusText = msg
                        }
                    }
                ) {
                    Text("Create backup", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBackupPasswordPrompt = false
                        pendingBackupUri = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FirmCountGrid(
    summary: FirmDataSummary,
    textColor: Color
) {
    val items = listOf(
        "Parties" to summary.partiesCount.toString(),
        "Items" to summary.itemsCount.toString(),
        "Documents" to summary.documentsCount.toString(),
        "Payments" to summary.paymentsCount.toString(),
        "Employees" to summary.employeesCount.toString(),
        "Attachments" to summary.attachmentsCount.toString(),
        "Est. size" to summary.formattedStorageSize()
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { (label, value) ->
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = textColor
                        )
                    }
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * Settings > Business > Firms > Recently deleted screen.
 * Shows soft-deleted firms with days remaining, Restore, and permanent "Delete now" (with exact
 * typed confirmation), plus the minimal global Firm activity log.
 */
@Composable
fun FirmsRecentlyDeletedView(
    recentlyDeletedCompanies: List<CompanyEntity>,
    firmActivityLogs: List<FirmActivityLogEntity>,
    isOwner: Boolean,
    onBack: () -> Unit,
    onRestoreFirm: (CompanyEntity) -> Unit,
    onPermanentlyDeleteFirm: (CompanyEntity) -> Unit
) {
    BackHandler(onBack = onBack)
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    var purgeTarget by remember { mutableStateOf<CompanyEntity?>(null) }

    SettingsSubScreenScaffold(
        title = "Recently deleted",
        subtitle = "Kept for ${FirmDeleteEngine.RETENTION_DAYS} days before permanent erasure",
        showBackButton = true,
        onBack = onBack,
        listState = androidx.compose.foundation.lazy.rememberLazyListState(),
        snackbarHostState = snackbar.hostState,
        screenTestTag = "firms_recently_deleted_screen"
    ) {
        if (recentlyDeletedCompanies.isEmpty()) {
            item {
                SettingsGroupCard(
                    sectionTitle = "Deleted Firms",
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        text = "No recently deleted firms. Any firm you delete stays here for ${FirmDeleteEngine.RETENTION_DAYS} days so you can restore it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                SettingsGroupCard(sectionTitle = "Recoverable Firms (${recentlyDeletedCompanies.size})") {
                    recentlyDeletedCompanies.forEachIndexed { idx, firm ->
                        val daysLeft = FirmDeleteEngine.daysRemainingBeforePurge(
                            firm.deletedAtMs ?: System.currentTimeMillis()
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("recently_deleted_firm_${firm.id}"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = firm.businessName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$daysLeft day${if (daysLeft == 1) "" else "s"} left • ${firm.stateName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoralError
                                    )
                                }
                                StatusChip(text = "${daysLeft}d left", color = CoralError)
                            }
                            if (isOwner) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VanijyaButton(
                                        text = "Restore",
                                        icon = Icons.Default.RestoreFromTrash,
                                        onClick = {
                                            onRestoreFirm(firm)
                                            snackbar.show("Restored ${firm.businessName}", VanijyaSnackbarType.SUCCESS)
                                        },
                                        modifier = Modifier.weight(1f),
                                        testTag = "firm_restore_btn_${firm.id}"
                                    )
                                    VanijyaButton(
                                        text = "Delete now",
                                        icon = Icons.Default.DeleteForever,
                                        isOutlined = true,
                                        contentColor = MaterialTheme.colorScheme.error,
                                        onClick = { purgeTarget = firm },
                                        modifier = Modifier.weight(1f),
                                        testTag = "firm_purge_now_btn_${firm.id}"
                                    )
                                }
                            }
                        }
                        if (idx < recentlyDeletedCompanies.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }

        if (firmActivityLogs.isNotEmpty()) {
            item {
                SettingsGroupCard(sectionTitle = "Firm activity") {
                    firmActivityLogs.take(20).forEachIndexed { idx, log ->
                        val actionLabel = when (log.action) {
                            "SOFT_DELETED" -> "Moved to Recently deleted"
                            "RESTORED" -> "Restored"
                            "PERMANENTLY_DELETED" -> "Permanently deleted"
                            "AUTO_PURGED" -> "Auto-erased after 30 days"
                            else -> log.action
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("firm_activity_log_${log.id}"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${log.firmName} — $actionLabel",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = buildString {
                                        append(dateFmt.format(Date(log.createdAt)))
                                        if (log.summaryCounts.isNotBlank()) {
                                            append(" • ")
                                            append(log.summaryCounts)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < firmActivityLogs.take(20).lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        }
                    }
                }
            }
        }
    }

    // Typed-name confirmation dialog for permanent "Delete now"
    val target = purgeTarget
    if (target != null) {
        var typedConfirm by remember(target.id) { mutableStateOf("") }
        val exactMatch = typedConfirm.trim() == target.businessName.trim()
        AlertDialog(
            onDismissRequest = { purgeTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Permanently delete ${target.businessName}?",
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(
                    modifier = Modifier.testTag("firm_purge_confirm_dialog"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "This immediately erases every record, attachment, logo, and signature for ${target.businessName}. This cannot be undone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralError
                    )
                    OutlinedTextField(
                        value = typedConfirm,
                        onValueChange = { typedConfirm = it },
                        label = { Text("Type \"${target.businessName}\" to confirm") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("firm_purge_name_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = exactMatch,
                    onClick = {
                        val toPurge = target
                        purgeTarget = null
                        onPermanentlyDeleteFirm(toPurge)
                        snackbar.show("Permanently deleted ${toPurge.businessName}", VanijyaSnackbarType.INFO)
                    },
                    modifier = Modifier.testTag("firm_purge_confirm_btn")
                ) {
                    Text(
                        text = "Delete permanently",
                        color = if (exactMatch) CoralError else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { purgeTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
