package com.example.feature.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.CompanyEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.BulkDocumentZipExporter
import com.example.core.pdf.BulkExportDocumentItem
import com.example.core.pdf.BulkExportProgress
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private enum class BulkDateRangeOption(val label: String) {
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    THIS_MONTH("This Month"),
    THIS_FY("This FY"),
    ALL("All Dates")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkPdfZipExportDialog(
    company: CompanyEntity?,
    transactions: List<TxnEntity>,
    txnLines: List<TxnLineEntity>,
    txnCharges: List<TxnChargeEntity>,
    txnTaxLines: List<TxnTaxLineEntity>,
    txnLinks: List<TxnLinkEntity>,
    parties: List<PartyEntity>,
    printSettings: PdfPrintSettings,
    onDismiss: () -> Unit,
    onExported: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val chipColors = vanijyaFilterChipColors()
    var selectedRange by remember { mutableStateOf(BulkDateRangeOption.THIS_MONTH) }
    var selectedDocFilter by remember { mutableStateOf("ALL") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var progressState by remember { mutableStateOf<BulkExportProgress?>(null) }
    var exportedZip by remember { mutableStateOf<File?>(null) }
    var exportedSummary by remember { mutableStateOf<String?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }

    val nowMs = remember { System.currentTimeMillis() }
    val matchingTxns = remember(transactions, selectedRange, selectedDocFilter) {
        val startMs = rangeStartEpochMs(selectedRange, nowMs)
        transactions.filter { txn ->
            !txn.isDeleted &&
                txn.txnDate >= startMs &&
                (selectedDocFilter == "ALL" || SalesDocTypes.segmentForDocType(txn.docType) == selectedDocFilter)
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!isExporting) onDismiss()
        },
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.FolderZip, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Bulk Export PDFs as ZIP", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bulk_zip_export_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isExporting) {
                    val prog = progressState
                    val total = (prog?.total ?: matchingTxns.size).coerceAtLeast(1)
                    val done = (prog?.completed ?: 0).coerceIn(0, total)
                    Text(
                        text = "Packaging $done of $total documents…",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LinearProgressIndicator(
                        progress = { done.toFloat() / total.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .testTag("bulk_zip_progress_bar")
                    )
                    if (!prog?.currentFileName.isNullOrBlank()) {
                        Text(
                            text = "${prog?.currentMonthFolder}/${prog?.currentFileName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Streaming one PDF at a time into monthly sub-folders to keep memory usage low.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (exportedZip != null) {
                    Text(
                        text = exportedSummary ?: "ZIP archive ready to share.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Organized into one sub-folder per month (e.g., 2026-04_Apr/INV-0001_Party.pdf).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Date Range",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BulkDateRangeOption.entries.forEach { opt ->
                            FilterChip(
                                selected = selectedRange == opt,
                                onClick = { selectedRange = opt; errorMsg = null },
                                label = { Text(opt.label) },
                                colors = chipColors,
                                modifier = Modifier.testTag("bulk_zip_range_${opt.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "Document Group",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "ALL" to "All Docs",
                            "Sales" to "Sales",
                            "Purchases" to "Purchases",
                            "Quotations" to "Quotations",
                            "Orders" to "Orders",
                            "Challans" to "Challans",
                            "Returns" to "Returns"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = selectedDocFilter == key,
                                onClick = { selectedDocFilter = key; errorMsg = null },
                                label = { Text(label) },
                                colors = chipColors
                            )
                        }
                    }

                    Text(
                        text = "${matchingTxns.size} document${if (matchingTxns.size == 1) "" else "s"} ready. Files are grouped by month inside one offline ZIP using your saved templates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                errorMsg?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            when {
                isExporting -> {
                    Button(
                        enabled = false,
                        onClick = {},
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Exporting…", maxLines = 1)
                    }
                }
                exportedZip != null -> {
                    Button(
                        onClick = {
                            val zip = exportedZip ?: return@Button
                            VanijyaPdfPrintAndShareHelper.shareZip(
                                context = context,
                                zipFile = zip,
                                chooserTitle = "Share Documents ZIP"
                            )
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("bulk_zip_share_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share ZIP", maxLines = 1)
                    }
                }
                else -> {
                    Button(
                        enabled = matchingTxns.isNotEmpty(),
                        onClick = {
                            cancelFlag.set(false)
                            errorMsg = null
                            isExporting = true
                            val linesByTxn = txnLines.groupBy { it.txnId }
                            val chargesByTxn = txnCharges.groupBy { it.txnId }
                            val taxLinesByTxn = txnTaxLines.groupBy { it.txnId }
                            val partyById = parties.associateBy { it.id }
                            val items = matchingTxns.map { doc ->
                                BulkExportDocumentItem(
                                    txn = doc,
                                    lines = linesByTxn[doc.id].orEmpty().sortedBy { it.lineIndex },
                                    charges = chargesByTxn[doc.id].orEmpty(),
                                    taxLines = taxLinesByTxn[doc.id].orEmpty(),
                                    party = partyById[doc.partyId] ?: parties.firstOrNull {
                                        it.name.equals(doc.partyName, ignoreCase = true)
                                    },
                                    linkedDocs = txnLinks.filter { it.sourceTxnId == doc.id || it.targetTxnId == doc.id }
                                )
                            }
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            val zipName = "Vanijya_Documents_${selectedRange.name.lowercase()}_$stamp.zip"
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    BulkDocumentZipExporter.exportDateRangeZipStreaming(
                                        context = context,
                                        company = company,
                                        documents = items,
                                        printSettings = printSettings,
                                        zipFileName = zipName,
                                        isCancelled = { cancelFlag.get() },
                                        onProgress = { prog ->
                                            progressState = prog
                                        }
                                    )
                                }
                                isExporting = false
                                res.onSuccess { result ->
                                    exportedZip = result.zipFile
                                    val monthsCount = result.monthFolders.size
                                    val msg = "Exported ${result.exportedCount} PDFs across $monthsCount month${if (monthsCount == 1) "" else "s"} to ${result.zipFile.name}"
                                    exportedSummary = msg
                                    onExported(msg)
                                    VanijyaPdfPrintAndShareHelper.shareZip(
                                        context = context,
                                        zipFile = result.zipFile,
                                        chooserTitle = "Share ${result.exportedCount} Documents ZIP"
                                    )
                                }.onFailure { err ->
                                    errorMsg = err.message ?: "Unable to create ZIP archive"
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("bulk_zip_confirm_btn")
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export ZIP (${matchingTxns.size})", maxLines = 1)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (isExporting) {
                        cancelFlag.set(true)
                    } else {
                        onDismiss()
                    }
                },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("bulk_zip_cancel_btn")
            ) {
                Text(if (exportedZip != null) "Close" else "Cancel", maxLines = 1)
            }
        }
    )
}

private fun rangeStartEpochMs(range: BulkDateRangeOption, nowMs: Long): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    return when (range) {
        BulkDateRangeOption.TODAY -> {
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }
        BulkDateRangeOption.LAST_7_DAYS -> nowMs - 7L * 86_400_000L
        BulkDateRangeOption.THIS_MONTH -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }
        BulkDateRangeOption.THIS_FY -> {
            val curMonth = cal.get(Calendar.MONTH)
            val fyStartYear = if (curMonth >= Calendar.APRIL) cal.get(Calendar.YEAR) else cal.get(Calendar.YEAR) - 1
            cal.set(fyStartYear, Calendar.APRIL, 1, 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }
        BulkDateRangeOption.ALL -> 0L
    }
}
