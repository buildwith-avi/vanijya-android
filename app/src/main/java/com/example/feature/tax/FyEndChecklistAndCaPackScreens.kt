package com.example.feature.tax

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.database.CaPackLogEntity
import com.example.core.database.ItrDatasheetNoteEntity
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassCardFlat
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.model.CaPackBuildOptions
import com.example.core.model.CaPackBuildPhase
import com.example.core.model.CaPackBuildProgress
import com.example.core.model.CaPackStepStatus
import com.example.core.model.FyChecklistStatus
import com.example.core.model.FyEndChecklistItem
import com.example.core.model.FyEndChecklistReport
import com.example.core.model.Step7B3Constants
import com.example.core.pdf.Step7B3ItrAndCaPackPdfGenerators
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.io.FileInputStream
import java.util.UUID

// ============================================================================
// 1. FY-END CHECKLIST SCREEN (9 CHECKS BEFORE BUILDING CA PACK)
// ============================================================================

@Composable
fun FyEndChecklistScreen(
    report: FyEndChecklistReport,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onOpenTargetRoute: (String) -> Unit,
    onContinueToBuilder: () -> Unit,
    onBack: () -> Unit
) {
    val companyId = data.activeCompany?.id.orEmpty().ifBlank { "default" }

    GlassSubScreen(
        title = "FY-End Checklist",
        subtitle = "${report.lawContext.periodHeading} • Pre-Pack Review",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("fy_end_checklist_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "law_banner") {
                    TaxLawDisclaimerBanner(lawContext = report.lawContext)
                }

                item(key = "summary_card") {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Readiness Summary",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StatusChip(text = "${report.doneCount} Done", color = EmeraldPrimary)
                                StatusChip(text = "${report.attentionCount} Attention", color = MaterialTheme.colorScheme.error)
                                StatusChip(text = "${report.skippedCount} Skipped", color = GoldPrimary)
                            }
                            Text(
                                text = "Tap any item to review it in its module. You may continue to build the CA Pack even with unresolved items.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(report.items, key = { it.id }) { item ->
                    FyChecklistItemCard(
                        item = item,
                        onOpen = { onOpenTargetRoute(item.targetRoute) },
                        onToggleSkip = {
                            val existing = data.itrDatasheetNotes.firstOrNull {
                                !it.isDeleted && it.fyCode == report.fyCode &&
                                    it.sectionKey == Step7B3Constants.SEC_CHECKLIST_SKIP &&
                                    it.fieldKey == item.id
                            }
                            if (item.status == FyChecklistStatus.SKIPPED && existing != null) {
                                callbacks.onDeleteItrDatasheetNote(existing.id) {
                                    snackbar.showInfo("Restored '${item.title}' to checklist")
                                }
                            } else {
                                val now = System.currentTimeMillis()
                                callbacks.onSaveItrDatasheetNote(
                                    ItrDatasheetNoteEntity(
                                        id = existing?.id ?: UUID.randomUUID().toString(),
                                        companyId = companyId,
                                        fyCode = report.fyCode,
                                        sectionKey = Step7B3Constants.SEC_CHECKLIST_SKIP,
                                        fieldKey = item.id,
                                        sourceLabel = "SKIPPED",
                                        note = "Marked skipped before CA Pack build",
                                        createdAt = existing?.createdAt ?: now,
                                        updatedAt = now
                                    )
                                ) {
                                    snackbar.showInfo("Marked '${item.title}' as Skipped")
                                }
                            }
                        }
                    )
                }

                item(key = "bottom_pad") { Spacer(modifier = Modifier.height(8.dp)) }
            }

            TaxBottomBar(
                secondaryLabel = "Back",
                secondaryIcon = Icons.Default.Checklist,
                secondaryTestTag = "fy_checklist_back_btn",
                onSecondaryClick = onBack,
                primaryLabel = "Build Pack",
                primaryIcon = Icons.AutoMirrored.Filled.ArrowForward,
                primaryTestTag = "fy_checklist_continue_btn",
                onPrimaryClick = onContinueToBuilder
            )
        }
    }
}

@Composable
private fun FyChecklistItemCard(
    item: FyEndChecklistItem,
    onOpen: () -> Unit,
    onToggleSkip: () -> Unit
) {
    val chipColor = when (item.status) {
        FyChecklistStatus.DONE -> EmeraldPrimary
        FyChecklistStatus.NEEDS_ATTENTION -> MaterialTheme.colorScheme.error
        FyChecklistStatus.SKIPPED -> GoldPrimary
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("fy_checklist_item_${item.id}"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open ${item.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip(text = item.status.label, color = chipColor)
                if (item.status != FyChecklistStatus.DONE) {
                    TextButton(
                        onClick = onToggleSkip,
                        modifier = Modifier.testTag("fy_checklist_skip_${item.id}")
                    ) {
                        Text(if (item.status == FyChecklistStatus.SKIPPED) "Unskip" else "Skip for now")
                    }
                }
            }
        }
    }
}

// ============================================================================
// 2. CA PACK BUILDER SCREEN (SECTIONS, OPTIONS, PASSWORD, HISTORY, SUCCESS SHEET)
// ============================================================================

@Composable
fun CaPackBuilderScreen(
    selectedFy: String,
    fyOptions: List<String>,
    onFyChange: (String) -> Unit,
    checklist: FyEndChecklistReport,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onOpenChecklist: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val companyId = data.activeCompany?.id.orEmpty().ifBlank { "default" }
    val progress = data.caPackProgress

    // If a CA Pack build is actively running, show the Live Progress screen
    if (progress.phase == CaPackBuildPhase.RUNNING) {
        CaPackProgressScreen(
            progress = progress,
            onCancel = {
                callbacks.onCancelCaPackBuild()
                snackbar.showInfo("Cancelling CA Pack build...")
            },
            onBack = onBack
        )
        return
    }

    var selectedSections by rememberSaveable {
        mutableStateOf(Step7B3Constants.DEFAULT_SELECTED_PACK_SECTIONS.toList())
    }
    var includePdf by rememberSaveable { mutableStateOf(true) }
    var includeExcel by rememberSaveable { mutableStateOf(true) }
    var includeCsv by rememberSaveable { mutableStateOf(true) }
    var includeGstExports by rememberSaveable { mutableStateOf(true) }
    var zipPassword by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    // SAF "Save to Folder" launcher for exporting any completed CA Pack ZIP
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }
    val safSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val src = pendingSaveFile
        pendingSaveFile = null
        if (uri != null && src != null && src.exists()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(src).use { input -> input.copyTo(out) }
                }
                snackbar.showSuccess("Saved ${src.name} to chosen folder")
            }.onFailure {
                snackbar.showError("Save failed: ${it.message}")
            }
        }
    }

    val expectedFileName = remember(selectedFy, data.activeCompany?.businessName) {
        Step7B3Constants.buildCaPackFileName(selectedFy, data.activeCompany?.businessName ?: "Business")
    }

    GlassSubScreen(
        title = "CA Pack Builder",
        subtitle = "${checklist.lawContext.periodHeading} • Offline ZIP",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("ca_pack_builder_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // FY Selector + File Name Preview
                item(key = "fy_and_filename") {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Financial Year",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                FilterDropdownChip(
                                    spec = FilterSpec(
                                        key = "ca_pack_fy",
                                        label = selectedFy,
                                        options = fyOptions.map { FilterOption(it, it) },
                                        selectedIds = setOf(selectedFy),
                                        defaultOptionId = selectedFy,
                                        testTag = "ca_pack_fy_picker"
                                    ),
                                    onSelectionChange = { ids -> ids.firstOrNull()?.let(onFyChange) }
                                )
                            }
                            Text(
                                text = "Output archive: $expectedFileName",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Checklist: ${checklist.summaryLine}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onOpenChecklist,
                                    modifier = Modifier.testTag("ca_pack_review_checklist_btn")
                                ) {
                                    Text("Review")
                                }
                            }
                        }
                    }
                }

                item(key = "law_banner") {
                    TaxLawDisclaimerBanner(lawContext = checklist.lawContext)
                }

                // Contents Checkboxes (01..11; 00_Index.pdf always included)
                item(key = "sections_card") {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Pack Contents (00_Index.pdf always included)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        selectedSections = if (selectedSections.size == Step7B3Constants.ALL_PACK_SECTION_META.size) {
                                            Step7B3Constants.DEFAULT_SELECTED_PACK_SECTIONS.toList()
                                        } else {
                                            Step7B3Constants.ALL_PACK_SECTION_META.map { it.id }
                                        }
                                    },
                                    modifier = Modifier.testTag("ca_pack_toggle_all_sections")
                                ) {
                                    Text(if (selectedSections.size == Step7B3Constants.ALL_PACK_SECTION_META.size) "Core 01–09" else "Select All")
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Step7B3Constants.ALL_PACK_SECTION_META.forEach { meta ->
                                val checked = meta.id in selectedSections
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedSections = if (checked) {
                                                selectedSections - meta.id
                                            } else {
                                                selectedSections + meta.id
                                            }
                                        }
                                        .padding(vertical = 4.dp)
                                        .testTag("ca_pack_sec_${meta.id}"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedSections = if (isChecked) {
                                                (selectedSections + meta.id).distinct()
                                            } else {
                                                selectedSections - meta.id
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                                        Text(
                                            text = meta.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = meta.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Format & Security Options
                item(key = "options_card") {
                    GlassCard(contentPadding = PaddingValues(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Export Formats & Security",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            CaPackOptionSwitch("Include PDF reports", includePdf, "ca_pack_opt_pdf") { includePdf = it }
                            CaPackOptionSwitch("Include Excel (.xlsx) workbooks", includeExcel, "ca_pack_opt_excel") { includeExcel = it }
                            CaPackOptionSwitch("Include CSV data files", includeCsv, "ca_pack_opt_csv") { includeCsv = it }
                            CaPackOptionSwitch("Include GST JSON & Excel exports", includeGstExports, "ca_pack_opt_gst") { includeGstExports = it }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            OutlinedTextField(
                                value = zipPassword,
                                onValueChange = { zipPassword = it },
                                label = { Text("Optional ZIP Password (AES-256)") },
                                supportingText = { Text("Leave blank for standard ZIP, or set a password to encrypt the archive.") },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                leadingIcon = {
                                    Icon(Icons.Default.Lock, contentDescription = "ZIP Password", modifier = Modifier.size(18.dp))
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showPassword) "Hide password" else "Show password"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ca_pack_password_input")
                            )
                        }
                    }
                }

                // CA Pack History List
                item(key = "history_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "History",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "CA Pack History",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val activeLogs = data.caPackLogs.filter { !it.isDeleted }
                if (activeLogs.isEmpty()) {
                    item(key = "history_empty") {
                        GlassCard(contentPadding = PaddingValues(14.dp)) {
                            Text(
                                text = "No CA Packs generated yet. Build your first offline CA Pack above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(activeLogs, key = { it.id }) { log ->
                        CaPackHistoryCard(
                            log = log,
                            onShare = {
                                val file = File(log.localPath)
                                if (file.exists()) {
                                    shareZipFile(context, file)
                                } else {
                                    snackbar.showError("ZIP file no longer exists on device — rebuild pack")
                                }
                            },
                            onSaveToFolder = {
                                val file = File(log.localPath)
                                if (file.exists()) {
                                    pendingSaveFile = file
                                    safSaveLauncher.launch(log.fileName)
                                } else {
                                    snackbar.showError("ZIP file not found — rebuild pack")
                                }
                            }
                        )
                    }
                }

                item(key = "builder_bottom_pad") { Spacer(modifier = Modifier.height(8.dp)) }
            }

            TaxBottomBar(
                secondaryLabel = "FY Checklist",
                secondaryIcon = Icons.Default.Checklist,
                secondaryTestTag = "ca_pack_open_checklist_btn",
                onSecondaryClick = onOpenChecklist,
                primaryLabel = "Build CA Pack",
                primaryIcon = Icons.Default.Archive,
                primaryTestTag = "ca_pack_build_btn",
                onPrimaryClick = {
                    val chosen = selectedSections.toSet()
                    if (chosen.isEmpty()) {
                        snackbar.showError("Select at least one section to include in the CA Pack")
                        return@TaxBottomBar
                    }
                    if (!includePdf && !includeExcel && !includeCsv && !includeGstExports) {
                        snackbar.showError("Enable at least one output format (PDF, Excel, or CSV)")
                        return@TaxBottomBar
                    }
                    callbacks.onStartCaPackBuild(
                        CaPackBuildOptions(
                            companyId = companyId,
                            fyCode = selectedFy,
                            selectedSections = chosen,
                            includePdf = includePdf,
                            includeExcel = includeExcel,
                            includeCsv = includeCsv,
                            includeGstJsonAndExcel = includeGstExports,
                            includeInvoicePdfs = Step7B3Constants.PACK_SEC_10_INVOICES in chosen,
                            includeAttachments = Step7B3Constants.PACK_SEC_11_ATTACHMENTS in chosen,
                            zipPassword = zipPassword.trim()
                        )
                    )
                }
            )
        }
    }

    // Success Sheet when a build completes
    if (progress.phase == CaPackBuildPhase.COMPLETED && progress.outputFilePath.isNotBlank()) {
        CaPackSuccessSheet(
            progress = progress,
            onShare = {
                val f = File(progress.outputFilePath)
                if (f.exists()) shareZipFile(context, f) else snackbar.showError("Archive file missing")
            },
            onSaveToFolder = {
                val f = File(progress.outputFilePath)
                if (f.exists()) {
                    pendingSaveFile = f
                    safSaveLauncher.launch(progress.outputFileName.ifBlank { f.name })
                } else {
                    snackbar.showError("Archive file missing")
                }
            },
            onDismiss = { callbacks.onResetCaPackProgress() }
        )
    }
}

@Composable
private fun CaPackOptionSwitch(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CaPackHistoryCard(
    log: CaPackLogEntity,
    onShare: () -> Unit,
    onSaveToFolder: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ca_pack_history_${log.id}"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = log.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                StatusChip(
                    text = Step7B3ItrAndCaPackPdfGenerators.formatBytesCompact(log.sizeBytes),
                    color = PurchaseBlue
                )
            }
            Text(
                text = "${log.fyCode} • ${taxFormatDate(log.createdAt)} • ${log.fileCount} files",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (log.isPasswordProtected) {
                    StatusChip(text = "AES-256 Locked", color = VioletPrimary)
                } else {
                    StatusChip(text = "Standard ZIP", color = EmeraldPrimary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onSaveToFolder, modifier = Modifier.testTag("ca_pack_hist_save_${log.id}")) {
                        Text("Save")
                    }
                    TextButton(onClick = onShare, modifier = Modifier.testTag("ca_pack_hist_share_${log.id}")) {
                        Text("Share", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. LIVE CA PACK PROGRESS SCREEN (FOREGROUND WORKMANAGER + CANCEL)
// ============================================================================

@Composable
fun CaPackProgressScreen(
    progress: CaPackBuildProgress,
    onCancel: () -> Unit,
    onBack: () -> Unit
) {
    GlassSubScreen(
        title = "Building CA Pack",
        subtitle = "${progress.fyCode} • Streaming Offline ZIP",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("ca_pack_progress_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "progress_header") {
                    GlassCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = progress.currentMessage.ifBlank { "Preparing CA Pack..." },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                StatusChip(text = "${progress.percent}%", color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { (progress.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .testTag("ca_pack_progress_bar")
                            )
                            Text(
                                text = buildString {
                                    append("Streaming directly into ZIP archive for low memory usage.")
                                    if (progress.isPasswordProtected) append(" Encrypting with WinZip AES-256.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(progress.steps, key = { it.key }) { step ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ca_pack_step_${step.key}"),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val (icon, tint) = when (step.status) {
                                CaPackStepStatus.DONE -> Icons.Default.CheckCircle to EmeraldPrimary
                                CaPackStepStatus.RUNNING -> Icons.Default.Sync to MaterialTheme.colorScheme.primary
                                CaPackStepStatus.SKIPPED -> Icons.Default.RadioButtonUnchecked to MaterialTheme.colorScheme.outline
                                CaPackStepStatus.PENDING -> Icons.Default.HourglassEmpty to MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Icon(imageVector = icon, contentDescription = step.status.name, tint = tint, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (step.status == CaPackStepStatus.RUNNING) FontWeight.Bold else FontWeight.Medium,
                                    color = if (step.status == CaPackStepStatus.SKIPPED) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                )
                                if (step.detail.isNotBlank()) {
                                    Text(
                                        text = step.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusChip(
                                text = when (step.status) {
                                    CaPackStepStatus.DONE -> "Done"
                                    CaPackStepStatus.RUNNING -> "Running"
                                    CaPackStepStatus.SKIPPED -> "Skipped"
                                    CaPackStepStatus.PENDING -> "Pending"
                                },
                                color = tint
                            )
                        }
                    }
                }
            }

            TaxBottomBar(
                primaryLabel = "Cancel Build",
                primaryIcon = Icons.Default.Cancel,
                primaryTestTag = "ca_pack_cancel_btn",
                onPrimaryClick = onCancel
            )
        }
    }
}

// ============================================================================
// 4. CA PACK SUCCESS SHEET (FILE SIZE, SHARE, SAVE TO FOLDER VIA SAF)
// ============================================================================

@Composable
fun CaPackSuccessSheet(
    progress: CaPackBuildProgress,
    onShare: () -> Unit,
    onSaveToFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassSheet(
        onDismissRequest = onDismiss,
        title = "CA Pack Ready",
        subtitle = progress.fyCode
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ca_pack_success_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCardFlat(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = progress.outputFileName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusChip(
                            text = Step7B3ItrAndCaPackPdfGenerators.formatBytesCompact(progress.outputSizeBytes),
                            color = EmeraldPrimary
                        )
                        StatusChip(
                            text = if (progress.isPasswordProtected) "AES-256 Encrypted" else "Standard ZIP",
                            color = if (progress.isPasswordProtected) VioletPrimary else PurchaseBlue
                        )
                    }
                    Text(
                        text = "Includes 00_Index.pdf master contents matching every file inside the ZIP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VanijyaButton(
                    text = "Save to Folder",
                    icon = Icons.Default.FolderOpen,
                    isOutlined = true,
                    onClick = onSaveToFolder,
                    testTag = "ca_pack_save_saf_btn",
                    modifier = Modifier.weight(1f)
                )
                VanijyaButton(
                    text = "Share ZIP",
                    icon = Icons.Default.Share,
                    onClick = onShare,
                    testTag = "ca_pack_share_btn",
                    modifier = Modifier.weight(1f)
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.End)
                    .testTag("ca_pack_success_done_btn")
            ) {
                Text("Done")
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

private fun shareZipFile(context: Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            Intent.createChooser(intent, "Share Vanijya CA Pack").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}
