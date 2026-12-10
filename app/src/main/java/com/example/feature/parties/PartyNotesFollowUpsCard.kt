package com.example.feature.parties

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.database.PartyEntity
import com.example.core.database.PartyNoteEntity
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FOLLOW_UP_OFFSETS_DAYS = listOf(
    -1 to "No reminder",
    1 to "Tomorrow",
    3 to "+3 days",
    7 to "+7 days",
    15 to "+15 days"
)

/**
 * Step 9B Part (e): Party Notes & Follow-ups card shown inside Party Detail.
 * Supports free-text notes, scheduled follow-up reminders, completion toggle, and deletion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartyNotesFollowUpsCard(
    party: PartyEntity,
    notes: List<PartyNoteEntity>,
    canCreateOrEdit: Boolean,
    onAddNote: (noteText: String, followUpAtMs: Long?) -> Unit,
    onToggleCompleted: (noteId: String, completed: Boolean) -> Unit,
    onDeleteNote: (noteId: String) -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val nowMs = remember(notes) { System.currentTimeMillis() }
    var showComposer by rememberSaveable(party.id) { mutableStateOf(false) }
    var draftNote by rememberSaveable(party.id) { mutableStateOf("") }
    var selectedOffsetDays by rememberSaveable(party.id) { mutableIntStateOf(3) }

    val pendingCount = remember(notes) { notes.count { !it.isCompleted } }

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("party_detail_notes_card"),
        cornerRadius = 18.dp,
        accentTint = if (pendingCount > 0) GoldPrimary else PurchaseBlue,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = PurchaseBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Notes & Follow-ups",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (pendingCount > 0) {
                StatusChip(
                    text = "$pendingCount open",
                    color = GoldPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (notes.isEmpty()) {
            Text(
                text = "No notes or follow-up reminders for ${party.name} yet. Log payment promises, delivery instructions, or callback dates.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            notes.forEachIndexed { idx, note ->
                val isOverdue = !note.isCompleted && note.followUpAtMs != null && note.followUpAtMs < nowMs
                if (idx > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_note_row_${note.id}"),
                    verticalAlignment = Alignment.Top
                ) {
                    IconButton(
                        onClick = { onToggleCompleted(note.id, !note.isCompleted) },
                        enabled = canCreateOrEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("party_note_toggle_${note.id}")
                    ) {
                        Icon(
                            imageVector = if (note.isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = if (note.isCompleted) "Mark pending" else "Mark done",
                            tint = if (note.isCompleted) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = note.noteText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (note.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (note.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (note.followUpAtMs != null) {
                                val dueStr = dateFmt.format(Date(note.followUpAtMs))
                                StatusChip(
                                    text = when {
                                        note.isCompleted -> "Done • $dueStr"
                                        isOverdue -> "Overdue • $dueStr"
                                        else -> "Follow-up • $dueStr"
                                    },
                                    color = when {
                                        note.isCompleted -> EmeraldPrimary
                                        isOverdue -> CoralError
                                        else -> PurchaseBlue
                                    }
                                )
                            } else if (note.isCompleted) {
                                StatusChip(text = "Done", color = EmeraldPrimary)
                            }
                            if (note.createdBy.isNotBlank()) {
                                Text(
                                    text = "by ${note.createdBy}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (canCreateOrEdit) {
                        IconButton(
                            onClick = { onDeleteNote(note.id) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("party_note_delete_${note.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete note",
                                tint = CoralError
                            )
                        }
                    }
                }
            }
        }

        if (canCreateOrEdit) {
            Spacer(modifier = Modifier.height(10.dp))
            if (!showComposer) {
                VanijyaButton(
                    text = "Add Note / Follow-up",
                    icon = Icons.Default.Add,
                    isOutlined = true,
                    onClick = { showComposer = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "party_detail_add_note_btn"
                )
            } else {
                OutlinedTextField(
                    value = draftNote,
                    onValueChange = { draftNote = it },
                    label = { Text("Note or payment follow-up") },
                    placeholder = { Text("e.g. Call owner for NEFT transfer on Friday") },
                    minLines = 2,
                    maxLines = 4,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("party_note_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Follow-up reminder",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FOLLOW_UP_OFFSETS_DAYS.forEach { (days, label) ->
                        FilterChip(
                            selected = selectedOffsetDays == days,
                            onClick = { selectedOffsetDays = days },
                            label = { Text(label) },
                            colors = vanijyaFilterChipColors(),
                            modifier = Modifier.testTag("party_note_offset_$days")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VanijyaButton(
                        text = "Cancel",
                        isOutlined = true,
                        onClick = {
                            showComposer = false
                            draftNote = ""
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "party_note_cancel_btn"
                    )
                    VanijyaButton(
                        text = "Save Note",
                        onClick = {
                            val trimmed = draftNote.trim()
                            if (trimmed.isNotBlank()) {
                                val dueMs = if (selectedOffsetDays > 0) {
                                    System.currentTimeMillis() + selectedOffsetDays * 86_400_000L
                                } else {
                                    null
                                }
                                onAddNote(trimmed, dueMs)
                                draftNote = ""
                                showComposer = false
                            }
                        },
                        enabled = draftNote.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        testTag = "party_note_save_btn"
                    )
                }
            }
        }
    }
}
