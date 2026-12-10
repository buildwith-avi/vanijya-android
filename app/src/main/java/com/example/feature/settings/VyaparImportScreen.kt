package com.example.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.backup.DuplicateHandlingPolicy
import com.example.core.backup.LightweightTabularReader
import com.example.core.backup.ParsedTabularSheet
import com.example.core.backup.VyaparImportPreview
import com.example.core.backup.VyaparImportResult
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import java.io.File

// ============================================================================
// STEP 8B UI: GUIDED VYAPAR IMPORT WIZARD & 4-STEP "HOW BACKUP WORKS" HELP PAGE
// Strictly MaterialTheme.colorScheme tokens only (Light, Dark, AMOLED, 1.3x)
// ============================================================================

@Composable
fun VyaparImportCollapsibleSection(
    expandedSections: MutableMap<String, Boolean>,
    snackbar: VanijyaSnackbarController,
    props: Step8BBackupToolsProps
) {
    var showVyaparWizard by rememberSaveable { mutableStateOf(false) }

    CollapsibleSection(
        sectionKey = "data_vyapar_import",
        title = "Import from Vyapar",
        subtitle = "Guided offline import of Parties, Items, Stock & Balances",
        defaultExpanded = false,
        expandedStateMap = expandedSections,
        testTag = "settings_vyapar_import_section"
    ) {
        Text(
            text = "Switching from Vyapar? Export your Party Report, Item Report, and Opening Balances as Excel (.xlsx) or CSV in Vyapar and import them into Vanijya in one transaction.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        VanijyaButton(
            text = "Open Vyapar Import Guide",
            icon = Icons.Default.SwapHoriz,
            isOutlined = true,
            onClick = { showVyaparWizard = true },
            modifier = Modifier.fillMaxWidth(),
            testTag = "open_vyapar_import_btn"
        )
    }

    if (showVyaparWizard) {
        VyaparImportWizardSheet(
            snackbar = snackbar,
            props = props,
            onDismiss = { showVyaparWizard = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VyaparImportWizardSheet(
    snackbar: VanijyaSnackbarController,
    props: Step8BBackupToolsProps,
    onDismiss: () -> Unit,
    initialPreview: VyaparImportPreview? = null
) {
    val context = LocalContext.current
    var partiesSheet by remember { mutableStateOf<ParsedTabularSheet?>(null) }
    var itemsSheet by remember { mutableStateOf<ParsedTabularSheet?>(null) }
    var balancesSheet by remember { mutableStateOf<ParsedTabularSheet?>(null) }
    var preview by remember { mutableStateOf(initialPreview) }
    var duplicatePolicy by rememberSaveable { mutableStateOf(DuplicateHandlingPolicy.SKIP) }
    var result by remember { mutableStateOf<VyaparImportResult?>(null) }
    var isImporting by rememberSaveable { mutableStateOf(false) }

    fun refreshPreview(
        p: ParsedTabularSheet? = partiesSheet,
        i: ParsedTabularSheet? = itemsSheet,
        b: ParsedTabularSheet? = balancesSheet
    ) {
        if (p == null && i == null && b == null) {
            preview = null
            return
        }
        props.onPreviewVyaparImport(p, i, b) { res ->
            res.onSuccess { preview = it }
                .onFailure { snackbar.show(it.message ?: "Failed to parse Vyapar file", VanijyaSnackbarType.ERROR) }
        }
    }

    val partiesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val name = queryDisplayNameCompat(context, uri).ifBlank { "Vyapar_Parties.xlsx" }
            val sheet = LightweightTabularReader.parseFromUri(context, uri, name)
            partiesSheet = sheet
            refreshPreview(p = sheet)
        }.onFailure { snackbar.show(it.message ?: "Could not read Parties file", VanijyaSnackbarType.ERROR) }
    }
    val itemsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val name = queryDisplayNameCompat(context, uri).ifBlank { "Vyapar_Items.xlsx" }
            val sheet = LightweightTabularReader.parseFromUri(context, uri, name)
            itemsSheet = sheet
            refreshPreview(i = sheet)
        }.onFailure { snackbar.show(it.message ?: "Could not read Items file", VanijyaSnackbarType.ERROR) }
    }
    val balancesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val name = queryDisplayNameCompat(context, uri).ifBlank { "Vyapar_Balances.xlsx" }
            val sheet = LightweightTabularReader.parseFromUri(context, uri, name)
            balancesSheet = sheet
            refreshPreview(b = sheet)
        }.onFailure { snackbar.show(it.message ?: "Could not read Balances file", VanijyaSnackbarType.ERROR) }
    }

    fun shareErrorCsv(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(intent, "Share Vyapar Import Report")) }
    }

    val validTotal = (preview?.validPartyCount ?: 0) + (preview?.validItemCount ?: 0) + (preview?.validBalanceCount ?: 0)

    GlassSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("vyapar_import_sheet"),
        title = if (result != null) "Vyapar Import Report" else "Import from Vyapar",
        subtitle = "Best-effort offline import — existing records are never overwritten without asking",
        bottomBar = {
            BottomActionBar {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (result != null) {
                        if (result!!.errorCsvFile != null) {
                            VanijyaButton(
                                text = "Download Error CSV",
                                icon = Icons.Default.Share,
                                isOutlined = true,
                                onClick = { shareErrorCsv(result!!.errorCsvFile!!) },
                                modifier = Modifier.weight(1f),
                                testTag = "vyapar_share_error_csv_btn"
                            )
                        }
                        VanijyaButton(
                            text = "Done",
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            testTag = "vyapar_done_btn"
                        )
                    } else {
                        VanijyaButton(
                            text = "Cancel",
                            isOutlined = true,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f)
                        )
                        VanijyaButton(
                            text = if (isImporting) "Importing…" else "Import ($validTotal)",
                            icon = Icons.Default.UploadFile,
                            enabled = preview != null && validTotal > 0 && !isImporting,
                            onClick = {
                                isImporting = true
                                props.onCommitVyaparImport(preview!!, duplicatePolicy) { res ->
                                    isImporting = false
                                    res.onSuccess {
                                        result = it
                                        snackbar.show("Vyapar data imported in one transaction", VanijyaSnackbarType.SUCCESS)
                                    }.onFailure {
                                        snackbar.show(it.message ?: "Vyapar import failed", VanijyaSnackbarType.ERROR)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "vyapar_commit_import_btn"
                        )
                    }
                }
            }
        }
    ) {
        if (result != null) {
            val r = result!!
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Import complete", tint = MaterialTheme.colorScheme.secondary)
                    Text(
                        text = "Imported in one atomic transaction",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Parties: ${r.partiesCreated} created, ${r.partiesUpdated} updated", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Items (with stock & prices): ${r.itemsCreated} created, ${r.itemsUpdated} updated", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Opening balances applied: ${r.balancesApplied}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text("Skipped / Invalid rows: ${r.skippedCount} (${r.errorCount} invalid)", style = MaterialTheme.typography.bodySmall, color = if (r.skippedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (r.skippedRows.isNotEmpty()) {
                    Text(
                        text = "Skipped & invalid rows",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error
                    )
                    r.skippedRows.take(10).forEach { row ->
                        Text(
                            text = "${row.sourceKind} Row ${row.rowNumber} (${row.title}): ${row.error}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Step-by-step Vyapar export instructions
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "How to export from Vyapar",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "1. Open Vyapar > Reports > Party Report (All Parties) > Export to Excel or CSV.\n" +
                                "2. Open Reports > Item Report / Stock Summary > Export to Excel or CSV.\n" +
                                "3. Optional: export Party Statement / Opening Balances if kept in a separate file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                // 3 File Pickers
                VyaparFilePickerRow(
                    title = "1. Parties Report (.xlsx / .csv)",
                    fileName = preview?.partiesFileName.orEmpty(),
                    icon = Icons.Default.People,
                    onClick = { partiesPicker.launch(arrayOf("*/*")) },
                    testTag = "vyapar_pick_parties_btn"
                )
                VyaparFilePickerRow(
                    title = "2. Items & Stock Report (.xlsx / .csv)",
                    fileName = preview?.itemsFileName.orEmpty(),
                    icon = Icons.Default.Inventory2,
                    onClick = { itemsPicker.launch(arrayOf("*/*")) },
                    testTag = "vyapar_pick_items_btn"
                )
                VyaparFilePickerRow(
                    title = "3. Opening Balances (Optional)",
                    fileName = preview?.balancesFileName.orEmpty(),
                    icon = Icons.Default.AccountBalanceWallet,
                    onClick = { balancesPicker.launch(arrayOf("*/*")) },
                    testTag = "vyapar_pick_balances_btn"
                )

                // Mapping Preview & Summary
                preview?.let { p ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Detected mapping & import summary",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("vyapar_mapping_preview_header")
                    )

                    if (p.partyColumnMappings.isNotEmpty()) {
                        Text(
                            text = "Party columns: " + p.partyColumnMappings.entries.joinToString(", ") { "${it.key} <- ${it.value}" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (p.itemColumnMappings.isNotEmpty()) {
                        Text(
                            text = "Item columns: " + p.itemColumnMappings.entries.joinToString(", ") { "${it.key} <- ${it.value}" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusChip(status = "${p.validPartyCount} parties")
                        StatusChip(status = "${p.validItemCount} items")
                        if (p.errorCount > 0) StatusChip(status = "${p.errorCount} invalid")
                    }

                    // Duplicate policy (never overwrite without asking)
                    Text(
                        text = "If a party or item already exists in Vanijya",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DuplicateHandlingPolicy.entries.forEach { policy ->
                            FilterChip(
                                selected = duplicatePolicy == policy,
                                onClick = { duplicatePolicy = policy },
                                label = { Text(policy.label, maxLines = 1) },
                                modifier = Modifier.testTag("vyapar_dup_${policy.name.lowercase()}")
                            )
                        }
                    }

                    // Preview sample rows
                    p.allRows.take(6).forEach { row ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (row.error != null) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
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
                                        text = "${row.sourceKind}: ${row.title}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = row.error ?: row.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (row.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusChip(
                                    status = when {
                                        row.error != null -> "Invalid"
                                        row.isDuplicate -> "Existing"
                                        else -> "New"
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VyaparFilePickerRow(
    title: String,
    fileName: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (fileName.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = fileName.ifBlank { "No file chosen yet" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            VanijyaButton(
                text = if (fileName.isBlank()) "Pick" else "Change",
                isOutlined = true,
                onClick = onClick
            )
        }
    }
}

/**
 * 4-step "How backup works" help page displayed inside the Help sheet.
 */
@Composable
fun HowBackupWorksHelpCard(modifier: Modifier = Modifier) {
    val steps = listOf(
        Triple(
            "1. Create an encrypted .vbk file",
            "Open Settings > Data > Backup and Restore and tap Back up now. Choose a folder on your phone or share via Drive, WhatsApp, or Email. Set a strong password (AES-256-GCM).",
            Icons.Default.Backup
        ),
        Triple(
            "2. Keep copies in a safe place",
            "Vanijya has zero internet permission and never uploads your data. You own the .vbk file and are responsible for keeping a copy off your phone (for example on a pen drive, laptop, or personal cloud).",
            Icons.Default.Lock
        ),
        Triple(
            "3. Verify anytime without restoring",
            "Use 'Verify a backup file' to check your password and every SHA-256 checksum inside a .vbk archive without changing any live data.",
            Icons.Default.VerifiedUser
        ),
        Triple(
            "4. Restore on a new phone in seconds",
            "Install Vanijya on your new phone, tap 'Restore from backup' on the Welcome screen, pick your .vbk file, enter your password, and set a new app PIN. All firms, ledgers, photos, and settings return intact.",
            Icons.Default.Restore
        )
    )

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("help_how_backup_works_card"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "How backup works (4 steps)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            steps.forEach { (title, body, icon) ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
