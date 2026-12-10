package com.example.feature.tax

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.ItrDatasheetNoteEntity
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.model.ItrDataSheetReport
import com.example.core.model.ItrFieldRow
import com.example.core.model.ItrSectionCard
import com.example.core.model.Step7B3Constants
import com.example.core.pdf.Step7B3ItrAndCaPackPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.util.UUID

/**
 * Step 7B-3: ITR Data Sheet (`Tax Hub > ITR Data Sheet`).
 * Presents all 10 ordered collapsible glass sections a return preparer needs,
 * clearly tags every figure with its source (Books vs Manual), offers a "View details"
 * drill-down and inline Note/Override sheet, displays a "Form hint" card labelled as
 * hint-only (not advice), and exports as PDF and Excel (.xlsx).
 */
@Composable
fun ItrDataSheetScreen(
    report: ItrDataSheetReport,
    data: TaxScreenData,
    callbacks: TaxScreenCallbacks,
    snackbar: VanijyaSnackbarController,
    onDrillDown: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val companyId = data.activeCompany?.id.orEmpty().ifBlank { "default" }
    val expandedState = remember(report.lawContext.fyCode) {
        mutableStateMapOf<String, Boolean>().apply {
            put(Step7B3Constants.SEC_GENERAL_INFO, true)
            put(Step7B3Constants.SEC_PROFIT_AND_LOSS, true)
        }
    }
    var editingField by remember { mutableStateOf<ItrFieldRow?>(null) }

    GlassSubScreen(
        title = "ITR Data Sheet",
        subtitle = "${report.lawContext.periodHeading} • 10 Sections",
        onBack = onBack,
        scrollable = false
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("itr_datasheet_screen"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "law_banner") {
                    TaxLawDisclaimerBanner(lawContext = report.lawContext)
                }

                // Form Hint Card (Hint only — not advice)
                item(key = "form_hint_card") {
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("itr_form_hint_card"),
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = "Form hint",
                                        tint = VioletPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Return Form Hint",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusChip(
                                    text = "Hint Only",
                                    color = GoldPrimary
                                )
                            }
                            Text(
                                text = report.formHint.suggestedFormTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = report.formHint.rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = "Not advice",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = report.formHint.disclaimer,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Expand/Collapse All toggle bar
                item(key = "expand_controls") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Preparer Sections (Tap to expand)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val allExpanded = report.sections.all { expandedState[it.sectionKey] == true }
                        TextButton(
                            onClick = {
                                val next = !allExpanded
                                report.sections.forEach { expandedState[it.sectionKey] = next }
                            },
                            modifier = Modifier.testTag("itr_toggle_all_sections")
                        ) {
                            Text(if (allExpanded) "Collapse All" else "Expand All")
                        }
                    }
                }

                // 10 Collapsible Glass Section Cards
                items(report.sections, key = { it.sectionKey }) { sec ->
                    val isExpanded = expandedState[sec.sectionKey] == true
                    ItrCollapsibleSectionCard(
                        section = sec,
                        expanded = isExpanded,
                        hideAmounts = data.hideAmounts,
                        onToggle = { expandedState[sec.sectionKey] = !isExpanded },
                        onViewDetails = { onDrillDown(sec.drillDownTarget) },
                        onEditField = { editingField = it }
                    )
                }

                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(8.dp)) }
            }

            TaxBottomBar(
                secondaryLabel = "Export Excel",
                secondaryIcon = Icons.Default.TableView,
                secondaryTestTag = "itr_export_excel_btn",
                onSecondaryClick = {
                    runCatching {
                        val spec = Step7B3ItrAndCaPackPdfGenerators.buildItrDataSheetSpec(report)
                        val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, "XLSX")
                        VanijyaReportSpreadsheetExporter.shareExcel(context, file, "Share ITR Data Sheet (Excel)")
                        snackbar.showSuccess("ITR Data Sheet Excel exported: ${file.name}")
                    }.onFailure { snackbar.showError("Excel export failed: ${it.message}") }
                },
                primaryLabel = "Export PDF",
                primaryIcon = Icons.Default.PictureAsPdf,
                primaryTestTag = "itr_export_pdf_btn",
                onPrimaryClick = {
                    runCatching {
                        val spec = Step7B3ItrAndCaPackPdfGenerators.buildItrDataSheetSpec(report)
                        val file = exportTaxSpecFile(context, data.activeCompany, spec, data.pdfPrintSettings, "PDF")
                        VanijyaPdfPrintAndShareHelper.sharePdf(context, file, "ITR Data Sheet (${report.lawContext.fyCode})")
                        snackbar.showSuccess("ITR Data Sheet PDF exported: ${file.name}")
                    }.onFailure { snackbar.showError("PDF export failed: ${it.message}") }
                }
            )
        }
    }

    // Inline Field Manual Note / Override Sheet
    editingField?.let { field ->
        val existingNote = data.itrDatasheetNotes.firstOrNull {
            !it.isDeleted && it.fyCode == report.lawContext.fyCode &&
                it.sectionKey == field.sectionKey && it.fieldKey == field.fieldKey
        }
        ItrFieldNoteOverrideSheet(
            field = field,
            existing = existingNote,
            onDismiss = { editingField = null },
            onSave = { overrideAmt, hasAmtOverride, overrideText, noteText ->
                val now = System.currentTimeMillis()
                val entity = ItrDatasheetNoteEntity(
                    id = existingNote?.id ?: UUID.randomUUID().toString(),
                    companyId = companyId,
                    fyCode = report.lawContext.fyCode,
                    sectionKey = field.sectionKey,
                    fieldKey = field.fieldKey,
                    hasOverrideAmount = hasAmtOverride,
                    overrideAmountPaise = overrideAmt,
                    overrideText = overrideText,
                    sourceLabel = if (hasAmtOverride || overrideText.isNotBlank()) Step7B3Constants.SOURCE_MANUAL else Step7B3Constants.SOURCE_BOOKS,
                    note = noteText,
                    createdAt = existingNote?.createdAt ?: now,
                    updatedAt = now
                )
                callbacks.onSaveItrDatasheetNote(entity) {
                    editingField = null
                    snackbar.showSuccess("Saved note / override for ${field.label}")
                }
            },
            onResetToBooks = if (existingNote != null) {
                {
                    callbacks.onDeleteItrDatasheetNote(existingNote.id) {
                        editingField = null
                        snackbar.showInfo("Restored ${field.label} to Books value")
                    }
                }
            } else null
        )
    }
}

@Composable
private fun ItrCollapsibleSectionCard(
    section: ItrSectionCard,
    expanded: Boolean,
    hideAmounts: Boolean,
    onToggle: () -> Unit,
    onViewDetails: () -> Unit,
    onEditField: (ItrFieldRow) -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("itr_section_${section.sectionKey}"),
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Header row (always visible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${section.headlineLabel}: ${if (hideAmounts && section.headlineValue.contains("₹")) "₹ ••••" else section.headlineValue}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse section" else "Expand section",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Source pill + "View details" drill-down
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip(
                    text = if (section.hasManualOverride) "Books + Manual" else "Books",
                    color = if (section.hasManualOverride) GoldPrimary else EmeraldPrimary
                )
                TextButton(
                    onClick = onViewDetails,
                    modifier = Modifier.testTag("itr_view_details_${section.sectionKey}")
                ) {
                    Text("View details", fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open details",
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Expanded fields list
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    section.fields.forEach { field ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = field.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusChip(
                                        text = if (field.sourceType == Step7B3Constants.SOURCE_MANUAL) "Manual" else "Books",
                                        color = if (field.sourceType == Step7B3Constants.SOURCE_MANUAL) GoldPrimary else PurchaseBlue
                                    )
                                    Text(
                                        text = field.sourceDetail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (field.note.isNotBlank()) {
                                    Text(
                                        text = "Note: ${field.note}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (hideAmounts && field.isAmountField) "₹ ••••" else field.displayValue,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = { onEditField(field) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("itr_edit_${field.sectionKey}_${field.fieldKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Add note or override ${field.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItrFieldNoteOverrideSheet(
    field: ItrFieldRow,
    existing: ItrDatasheetNoteEntity?,
    onDismiss: () -> Unit,
    onSave: (overrideAmtPaise: Long, hasAmtOverride: Boolean, overrideText: String, note: String) -> Unit,
    onResetToBooks: (() -> Unit)?
) {
    var overrideAmtInput by remember(field) {
        mutableStateOf(
            if (existing?.hasOverrideAmount == true) formatPaiseForInput(existing.overrideAmountPaise) else ""
        )
    }
    var overrideTextInput by remember(field) {
        mutableStateOf(existing?.overrideText.orEmpty())
    }
    var noteInput by remember(field) {
        mutableStateOf(existing?.note.orEmpty())
    }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "CA Note / Manual Override",
        subtitle = field.label
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Value from Books: ${field.booksAmountPaise?.let { taxFormatMoney(it, false) } ?: field.displayValue}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (field.isAmountField) {
                OutlinedTextField(
                    value = overrideAmtInput,
                    onValueChange = { overrideAmtInput = it },
                    label = { Text("Manual Override Amount (₹ — optional)") },
                    supportingText = { Text("Leave blank to keep the automatic Books figure.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("itr_override_amount_input")
                )
            } else {
                OutlinedTextField(
                    value = overrideTextInput,
                    onValueChange = { overrideTextInput = it },
                    label = { Text("Manual Override Value (optional)") },
                    supportingText = { Text("Leave blank to keep the automatic Books text.") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("itr_override_text_input")
                )
            }
            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it },
                label = { Text("Note for CA / Return Preparer") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("itr_note_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onResetToBooks != null) {
                    VanijyaButton(
                        text = "Use Books",
                        isOutlined = true,
                        onClick = onResetToBooks,
                        testTag = "itr_reset_books_btn",
                        modifier = Modifier.weight(1f)
                    )
                }
                VanijyaButton(
                    text = "Save",
                    onClick = {
                        val hasAmt = field.isAmountField && overrideAmtInput.isNotBlank()
                        val amtPaise = if (hasAmt) parseRupeesToPaise(overrideAmtInput) else 0L
                        onSave(amtPaise, hasAmt, overrideTextInput.trim(), noteInput.trim())
                    },
                    testTag = "itr_save_note_btn",
                    modifier = Modifier.weight(1.2f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
