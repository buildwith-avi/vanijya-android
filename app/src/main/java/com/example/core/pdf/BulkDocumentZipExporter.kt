package com.example.core.pdf

import android.content.Context
import com.example.core.database.CompanyEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Single billing document payload passed to [BulkDocumentZipExporter].
 */
data class BulkExportDocumentItem(
    val txn: TxnEntity,
    val lines: List<TxnLineEntity>,
    val charges: List<TxnChargeEntity> = emptyList(),
    val taxLines: List<TxnTaxLineEntity> = emptyList(),
    val party: PartyEntity? = null,
    val extraDetails: InvoicePdfExtraDetails = InvoicePdfExtraDetails(),
    val linkedDocs: List<TxnLinkEntity> = emptyList()
)

data class BulkExportProgress(
    val completed: Int,
    val total: Int,
    val currentFileName: String,
    val currentMonthFolder: String
)

data class BulkExportResult(
    val zipFile: File,
    val exportedCount: Int,
    val monthFolders: List<String>,
    val elapsedMs: Long
)

/**
 * Streams a date range of billing documents into a single offline ZIP archive organized with
 * **one sub-folder per month** (e.g. `2026-04_Apr/INV-0001_Apex-Packaging.pdf`).
 *
 * Memory safety:
 * Generates ONE PDF at a time into a single reusable temporary file, immediately streams its bytes
 * into [ZipOutputStream], and deletes the temporary file in `finally`. Exporting 200+ documents
 * never accumulates PDFs or bitmaps in RAM.
 */
object BulkDocumentZipExporter {

    private val monthFolderFormatter = SimpleDateFormat("yyyy-MM_MMM", Locale.ENGLISH)

    fun monthFolderName(epochMs: Long): String = synchronized(monthFolderFormatter) {
        monthFolderFormatter.format(Date(epochMs.coerceAtLeast(0L)))
    }

    fun exportDateRangeZipStreaming(
        context: Context,
        company: CompanyEntity?,
        documents: List<BulkExportDocumentItem>,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        zipFileName: String = "Vanijya_Documents_Export.zip",
        fromDateMs: Long? = null,
        toDateMs: Long? = null,
        allowedDocTypes: Set<String>? = null,
        isCancelled: () -> Boolean = { false },
        onProgress: (BulkExportProgress) -> Unit = {}
    ): Result<BulkExportResult> = runCatching {
        val startNs = System.nanoTime()
        val filtered = documents
            .asSequence()
            .filter { item ->
                val d = item.txn.txnDate
                (fromDateMs == null || d >= fromDateMs) &&
                    (toDateMs == null || d <= toDateMs) &&
                    (allowedDocTypes == null || item.txn.docType in allowedDocTypes)
            }
            .sortedBy { it.txn.txnDate }
            .toList()

        require(filtered.isNotEmpty()) { "No documents found in the selected date range" }

        val cleanZipName = if (zipFileName.endsWith(".zip", ignoreCase = true)) zipFileName else "$zipFileName.zip"
        val outZipFile = VanijyaPdfPrintAndShareHelper.resolveExportFile(context, cleanZipName)
        val scratchPdf = File(context.cacheDir, "exports/tmp_bulk_stream_${System.nanoTime()}.pdf")
        scratchPdf.parentFile?.mkdirs()

        val seenEntries = HashSet<String>(filtered.size * 2)
        val monthFolders = LinkedHashSet<String>()
        val ioBuffer = ByteArray(16_384)
        var exported = 0

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outZipFile), 65_536)).use { zos ->
                filtered.forEachIndexed { idx, item ->
                    if (isCancelled()) {
                        error("Export cancelled by user")
                    }
                    val folder = monthFolderName(item.txn.txnDate)
                    monthFolders.add(folder)

                    val basePdfName = VanijyaPdfPrintAndShareHelper.buildInvoicePdfFileName(
                        docNumber = item.txn.docNumber,
                        partyName = item.txn.partyName
                    )
                    var entryPath = "$folder/$basePdfName"
                    var suffix = 2
                    while (!seenEntries.add(entryPath)) {
                        val stem = basePdfName.removeSuffix(".pdf")
                        entryPath = "$folder/${stem}_$suffix.pdf"
                        suffix++
                    }

                    onProgress(
                        BulkExportProgress(
                            completed = idx,
                            total = filtered.size,
                            currentFileName = basePdfName,
                            currentMonthFolder = folder
                        )
                    )

                    // Generate one PDF at a time into the single scratch file
                    VanijyaDocumentPdfRouter.generateDocumentPdf(
                        context = context,
                        company = company,
                        txn = item.txn,
                        lines = item.lines,
                        charges = item.charges,
                        taxLines = item.taxLines,
                        party = item.party,
                        extraDetails = item.extraDetails,
                        printSettings = printSettings,
                        linkedDocs = item.linkedDocs,
                        outputFileOverride = scratchPdf
                    )

                    zos.putNextEntry(ZipEntry(entryPath))
                    FileInputStream(scratchPdf).use { input ->
                        var read = input.read(ioBuffer)
                        while (read > 0) {
                            zos.write(ioBuffer, 0, read)
                            read = input.read(ioBuffer)
                        }
                    }
                    zos.closeEntry()
                    exported++
                }
            }

            onProgress(
                BulkExportProgress(
                    completed = exported,
                    total = filtered.size,
                    currentFileName = cleanZipName,
                    currentMonthFolder = monthFolders.lastOrNull().orEmpty()
                )
            )
        } catch (t: Throwable) {
            runCatching { outZipFile.delete() }
            throw t
        } finally {
            runCatching { scratchPdf.delete() }
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
        BulkExportResult(
            zipFile = outZipFile,
            exportedCount = exported,
            monthFolders = monthFolders.toList(),
            elapsedMs = elapsedMs
        )
    }
}
