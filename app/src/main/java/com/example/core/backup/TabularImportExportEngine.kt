package com.example.core.backup

import android.content.Context
import android.net.Uri
import android.util.Xml
import androidx.room.withTransaction
import com.example.core.database.EmployeeEntity
import com.example.core.database.ItemEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.SalaryStructureEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.StreamingTabularFileWriter
import kotlinx.coroutines.flow.first
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.roundToLong

// ============================================================================
// STEP 8B: OFFLINE EXCEL (.xlsx) & CSV EXPORT / IMPORT ENGINE
// - Zero external heavy libraries (pure Kotlin RFC-4180 CSV + OpenXML .xlsx)
// - Exports all 10 lists with formatted numbers/dates + ZIP-of-CSVs archive
// - Imports Parties, Items, Opening Stock & Balances, and Employees with:
//   downloadable templates, column mapping, row-error preview,
//   "Skip invalid rows", and Skip / Update / Create duplicates policy
// - Maintains 100% ledger parity (PartyLedgerEntry & StockLedger) on import
// ============================================================================

enum class ExportDataDomain(val label: String, val fileSlug: String) {
    PARTIES("Parties", "Parties"),
    ITEMS("Items", "Items"),
    STOCK("Stock Ledger", "Stock"),
    SALES("Sales", "Sales"),
    PURCHASES("Purchases", "Purchases"),
    PAYMENTS("Payments", "Payments"),
    EXPENSES("Expenses", "Expenses"),
    EMPLOYEES("Employees", "Employees"),
    ATTENDANCE("Attendance", "Attendance"),
    PAYROLL("Payroll", "Payroll")
}

enum class TabularFileFormat(val label: String, val extension: String, val mimeType: String) {
    EXCEL("Excel (.xlsx)", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    CSV("CSV (.csv)", "csv", "text/csv"),
    ZIP_CSV("All CSVs (.zip)", "zip", "application/zip")
}

enum class ImportDataDomain(val label: String, val fileSlug: String) {
    PARTIES("Parties", "Parties"),
    ITEMS("Items", "Items"),
    OPENING_STOCK_BALANCES("Opening Stock & Balances", "Opening_Stock_Balances"),
    EMPLOYEES("Employees", "Employees")
}

enum class DuplicateHandlingPolicy(val label: String, val subtitle: String) {
    SKIP("Skip existing", "Keep existing records untouched"),
    UPDATE("Update existing", "Update matching records with imported values"),
    CREATE_DUPLICATE("Create duplicates", "Always add as new records")
}

data class ImportFieldSpec(
    val key: String,
    val label: String,
    val required: Boolean = false,
    val aliases: List<String> = emptyList()
)

data class ParsedTabularSheet(
    val sourceFileName: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class ImportPreviewRow(
    val rowNumber: Int, // 1-based data row (Excel row = rowNumber + 1)
    val values: Map<String, String>,
    val error: String? = null,
    val isDuplicate: Boolean = false,
    val existingId: String? = null
)

data class ImportPreviewResult(
    val domain: ImportDataDomain,
    val sourceFileName: String,
    val headers: List<String>,
    val mapping: Map<String, Int>, // fieldKey -> header column index (-1 = unmapped)
    val rows: List<ImportPreviewRow>
) {
    val totalRows: Int get() = rows.size
    val validCount: Int get() = rows.count { it.error == null }
    val errorCount: Int get() = rows.count { it.error != null }
    val duplicateCount: Int get() = rows.count { it.error == null && it.isDuplicate }
}

data class ImportCommitResult(
    val domain: ImportDataDomain,
    val createdCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val errorCount: Int,
    val skippedRows: List<ImportPreviewRow>,
    val errorCsvFile: File? = null
)

data class ExportFileResult(
    val file: File,
    val fileName: String,
    val mimeType: String,
    val rowCount: Int
)

/**
 * Pure-Kotlin RFC-4180 CSV & OpenXML (.xlsx) reader.
 */
object LightweightTabularReader {

    fun parseFromUri(context: Context, uri: Uri, displayName: String): ParsedTabularSheet {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Could not open selected file.")
        return stream.use { parseStream(it, displayName) }
    }

    fun parseFile(file: File): ParsedTabularSheet =
        FileInputStream(file).use { parseStream(it, file.name) }

    fun parseStream(inputStream: InputStream, fileName: String): ParsedTabularSheet {
        val rawBytes = inputStream.readBytes()
        if (rawBytes.isEmpty()) return ParsedTabularSheet(fileName, emptyList(), emptyList())
        val isZip = rawBytes.size >= 4 &&
            rawBytes[0] == 0x50.toByte() && rawBytes[1] == 0x4B.toByte() &&
            (rawBytes[2] == 0x03.toByte() || rawBytes[2] == 0x05.toByte())
        val allRows = if (isZip || fileName.endsWith(".xlsx", ignoreCase = true)) {
            parseXlsxBytes(rawBytes)
        } else {
            parseCsvBytes(rawBytes)
        }
        val nonEmpty = allRows.filter { row -> row.any { it.isNotBlank() } }
        if (nonEmpty.isEmpty()) return ParsedTabularSheet(fileName, emptyList(), emptyList())
        val headers = nonEmpty.first().map { it.trim() }
        val dataRows = nonEmpty.drop(1).map { row ->
            List(headers.size) { idx -> row.getOrElse(idx) { "" }.trim() }
        }
        return ParsedTabularSheet(fileName, headers, dataRows)
    }

    fun parseCsvBytes(bytes: ByteArray): List<List<String>> {
        // Strip UTF-8 BOM if present
        val offset = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) 3 else 0
        val text = String(bytes, offset, bytes.size - offset, StandardCharsets.UTF_8)
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') {
                        cell.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cell.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                    }
                    '\r' -> {
                        if (i + 1 < text.length && text[i + 1] == '\n') i++
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(cell.toString())
                        cell.setLength(0)
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> cell.append(ch)
                }
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString())
            rows.add(currentRow.toList())
        }
        return rows
    }

    fun parseXlsxBytes(bytes: ByteArray): List<List<String>> {
        var sharedStringsBytes: ByteArray? = null
        var firstSheetBytes: ByteArray? = null
        var sheet1Bytes: ByteArray? = null

        ZipInputStream(BufferedInputStream(ByteArrayInputStream(bytes))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase(Locale.US)
                when {
                    name == "xl/sharedstrings.xml" -> sharedStringsBytes = zis.readBytes()
                    name == "xl/worksheets/sheet1.xml" -> sheet1Bytes = zis.readBytes()
                    firstSheetBytes == null && name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                        firstSheetBytes = zis.readBytes()
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val targetSheet = sheet1Bytes ?: firstSheetBytes ?: return emptyList()
        val sharedStrings = sharedStringsBytes?.let { parseSharedStringsXml(it) }.orEmpty()
        return parseWorksheetXml(targetSheet, sharedStrings)
    }

    private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inT = false
        val sb = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        sb.setLength(0)
                    }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inT = false
                    "si" -> {
                        result.add(sb.toString())
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow: MutableList<String>? = null
        var cellType = ""
        var cellColIndex = -1
        var inValue = false
        var inInlineText = false
        val textBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableListOf()
                    "c" -> {
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        cellColIndex = columnIndexFromCellRef(ref)
                        textBuf.setLength(0)
                    }
                    "v" -> inValue = true
                    "t" -> inInlineText = true
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) textBuf.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inInlineText = false
                    "c" -> {
                        val row = currentRow
                        if (row != null) {
                            val raw = textBuf.toString()
                            val resolved = when (cellType) {
                                "s" -> raw.trim().toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                "b" -> if (raw.trim() == "1") "TRUE" else "FALSE"
                                else -> raw
                            }
                            if (cellColIndex >= 0) {
                                while (row.size < cellColIndex) row.add("")
                                if (row.size == cellColIndex) row.add(resolved) else row[cellColIndex] = resolved
                            } else {
                                row.add(resolved)
                            }
                        }
                        textBuf.setLength(0)
                    }
                    "row" -> {
                        currentRow?.let { rows.add(it) }
                        currentRow = null
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromCellRef(ref: String): Int {
        if (ref.isBlank()) return -1
        var idx = 0
        var hasLetters = false
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                hasLetters = true
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                hasLetters = true
                idx = idx * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return if (hasLetters) idx - 1 else -1
    }
}

object TabularImportExportEngine {

    private val dateFmt = SimpleDateFormat("dd-MMM-yyyy", Locale.ENGLISH)

    fun formatRupees(paise: Long): String {
        val sign = if (paise < 0) "-" else ""
        val absP = abs(paise)
        return String.format(Locale.US, "%s%d.%02d", sign, absP / 100L, absP % 100L)
    }

    fun formatDate(epochMs: Long): String =
        if (epochMs > 0L) dateFmt.format(Date(epochMs)) else ""

    fun parseRupeesToPaise(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim()
            .replace("₹", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
        if (cleaned.isBlank()) return 0L
        val d = cleaned.toDoubleOrNull() ?: return 0L
        return (d * 100.0).roundToLong()
    }

    fun parseWholeQty(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0L
        val cleaned = raw.trim().replace(",", "").replace(" ", "")
        return cleaned.toLongOrNull() ?: cleaned.toDoubleOrNull()?.roundToLong() ?: 0L
    }

    fun parsePercentToBps(raw: String?): Int {
        if (raw.isNullOrBlank()) return 0
        val cleaned = raw.trim().replace("%", "").replace("GST", "", ignoreCase = true)
            .replace("@", "").replace(" ", "")
        val d = cleaned.toDoubleOrNull() ?: return 0
        return (d * 100.0).roundToLong().toInt().coerceIn(0, 10000)
    }

    // ------------------------------------------------------------------------
    // EXPORTS (10 domains -> Excel .xlsx, CSV .csv, or ZIP of all CSVs)
    // ------------------------------------------------------------------------

    suspend fun exportDomain(
        context: Context,
        database: VanijyaDatabase,
        companyId: String,
        businessName: String,
        domain: ExportDataDomain,
        format: TabularFileFormat
    ): ExportFileResult {
        val exportDir = File(context.filesDir, "vbk_share/exports").apply { mkdirs() }
        val safeBiz = businessName.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_').take(32).ifBlank { "Business" }
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())

        if (format == TabularFileFormat.ZIP_CSV) {
            return exportAllDomainsAsCsvZip(context, database, companyId, businessName)
        }

        val (headers, rows) = buildExportTable(database, companyId, domain)
        val fileName = "Vanijya_${domain.fileSlug}_${safeBiz}_${stamp}.${format.extension}"
        val outFile = File(exportDir, fileName)
        when (format) {
            TabularFileFormat.EXCEL -> StreamingTabularFileWriter.writeXlsxStreaming(
                outFile = outFile,
                sheetTitle = domain.label,
                headers = headers,
                rowCount = rows.size,
                rowProvider = { idx -> rows[idx] }
            )
            TabularFileFormat.CSV -> StreamingTabularFileWriter.writeCsvStreaming(
                outFile = outFile,
                headers = headers,
                rowCount = rows.size,
                rowProvider = { idx -> rows[idx].map { it.toString() } }
            )
            TabularFileFormat.ZIP_CSV -> Unit
        }
        return ExportFileResult(outFile, fileName, format.mimeType, rows.size)
    }

    suspend fun exportAllDomainsAsCsvZip(
        context: Context,
        database: VanijyaDatabase,
        companyId: String,
        businessName: String
    ): ExportFileResult {
        val exportDir = File(context.filesDir, "vbk_share/exports").apply { mkdirs() }
        val safeBiz = businessName.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_').take(32).ifBlank { "Business" }
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        val zipName = "Vanijya_AllData_CSV_${safeBiz}_${stamp}.zip"
        val zipFile = File(exportDir, zipName)
        var totalRows = 0
        val scratchDir = File(context.cacheDir, "csv_zip_${UUID.randomUUID()}").apply { mkdirs() }

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                ExportDataDomain.entries.forEach { domain ->
                    val (headers, rows) = buildExportTable(database, companyId, domain)
                    totalRows += rows.size
                    val csvFile = File(scratchDir, "${domain.fileSlug}.csv")
                    StreamingTabularFileWriter.writeCsvStreaming(
                        outFile = csvFile,
                        headers = headers,
                        rowCount = rows.size,
                        rowProvider = { idx -> rows[idx].map { it.toString() } }
                    )
                    zos.putNextEntry(ZipEntry("${domain.fileSlug}.csv"))
                    FileInputStream(csvFile).use { fis -> fis.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        } finally {
            scratchDir.deleteRecursively()
        }
        return ExportFileResult(zipFile, zipName, TabularFileFormat.ZIP_CSV.mimeType, totalRows)
    }

    private suspend fun buildExportTable(
        database: VanijyaDatabase,
        companyId: String,
        domain: ExportDataDomain
    ): Pair<List<String>, List<List<Any>>> {
        return when (domain) {
            ExportDataDomain.PARTIES -> {
                val list = database.step2Dao().observeParties(companyId).first().filter { !it.isDeleted }
                val headers = listOf(
                    "Party Name", "Party Type", "Phone", "Email", "GSTIN", "PAN",
                    "State", "Group", "Opening Balance (Rs)", "Balance Type", "Current Balance (Rs)", "Credit Limit (Rs)", "Credit Days"
                )
                headers to list.map { p ->
                    listOf<Any>(
                        p.name, p.partyType, p.phone, p.email, p.gstin, p.pan,
                        p.stateName, p.groupName, formatRupees(p.openingBalancePaise),
                        if (p.isToCollect) "To Collect" else "To Pay",
                        formatRupees(p.currentBalancePaise),
                        formatRupees(p.creditLimitPaise),
                        p.creditDays
                    )
                }
            }

            ExportDataDomain.ITEMS -> {
                val list = database.step2Dao().observeItems(companyId).first().filter { !it.isDeleted }
                val headers = listOf(
                    "Item Name", "Item Type", "Item Code", "HSN/SAC", "Category", "Unit",
                    "Sale Price (Rs)", "Purchase Price (Rs)", "MRP (Rs)", "Tax Rate (%)",
                    "Opening Stock", "Current Stock", "Min Alert Qty", "Barcode"
                )
                headers to list.map { it ->
                    listOf<Any>(
                        it.name, it.itemType, it.itemCode, it.hsnSacCode, it.categoryName, it.primaryUnit,
                        formatRupees(it.salePricePaise), formatRupees(it.purchasePricePaise), formatRupees(it.mrpPaise),
                        String.format(Locale.US, "%.2f", it.taxRateBps / 100.0),
                        it.openingStockQty, it.currentStockQty, it.minStockAlertQty, it.barcode
                    )
                }
            }

            ExportDataDomain.STOCK -> {
                val list = database.step2Dao().getAllStockLedgerNow(companyId).filter { !it.isDeleted }
                val headers = listOf(
                    "Date", "Item Name", "Godown", "Movement Type", "Voucher No", "Qty Change", "Closing Qty", "Unit Rate (Rs)", "Remarks"
                )
                headers to list.map { s ->
                    listOf<Any>(
                        formatDate(s.movementDate), s.itemName, s.warehouseName, s.movementType,
                        s.voucherNumber, s.qtyDelta, s.closingQty, formatRupees(s.unitRatePaise), s.remarks
                    )
                }
            }

            ExportDataDomain.SALES -> {
                val saleTypes = SalesDocTypes.salesRevenueTypes + setOf(
                    SalesDocTypes.SALE_ORDER, SalesDocTypes.ESTIMATE, SalesDocTypes.PROFORMA,
                    SalesDocTypes.DELIVERY_CHALLAN, SalesDocTypes.CREDIT_NOTE
                )
                val list = database.step3ADao().getTransactionsNow(companyId).filter {
                    !it.isDeleted && it.docType in saleTypes
                }
                val headers = listOf(
                    "Date", "Doc Type", "Invoice No", "Party Name", "GSTIN", "Taxable (Rs)",
                    "CGST (Rs)", "SGST (Rs)", "IGST (Rs)", "Total Tax (Rs)", "Grand Total (Rs)", "Paid (Rs)", "Balance (Rs)", "Status"
                )
                headers to list.map { t ->
                    listOf<Any>(
                        formatDate(t.txnDate), t.docType, t.docNumber, t.partyName, t.partyGstin,
                        formatRupees(t.taxableSubtotalPaise), formatRupees(t.cgstTotalPaise), formatRupees(t.sgstTotalPaise),
                        formatRupees(t.igstTotalPaise), formatRupees(t.totalTaxPaise), formatRupees(t.grandTotalPaise),
                        formatRupees(t.paidAmountPaise), formatRupees(t.balanceAmountPaise), t.status
                    )
                }
            }

            ExportDataDomain.PURCHASES -> {
                val purchaseTypes = setOf(
                    SalesDocTypes.PURCHASE_BILL, SalesDocTypes.PURCHASE_ORDER, SalesDocTypes.DEBIT_NOTE
                )
                val list = database.step3ADao().getTransactionsNow(companyId).filter {
                    !it.isDeleted && it.docType in purchaseTypes
                }
                val headers = listOf(
                    "Date", "Doc Type", "Bill No", "Supplier Name", "GSTIN", "Taxable (Rs)",
                    "CGST (Rs)", "SGST (Rs)", "IGST (Rs)", "Total Tax (Rs)", "Grand Total (Rs)", "Paid (Rs)", "Balance (Rs)", "Status"
                )
                headers to list.map { t ->
                    listOf<Any>(
                        formatDate(t.txnDate), t.docType, t.docNumber, t.partyName, t.partyGstin,
                        formatRupees(t.taxableSubtotalPaise), formatRupees(t.cgstTotalPaise), formatRupees(t.sgstTotalPaise),
                        formatRupees(t.igstTotalPaise), formatRupees(t.totalTaxPaise), formatRupees(t.grandTotalPaise),
                        formatRupees(t.paidAmountPaise), formatRupees(t.balanceAmountPaise), t.status
                    )
                }
            }

            ExportDataDomain.PAYMENTS -> {
                val list = database.step3ADao().observePayments(companyId).first().filter { !it.isDeleted }
                val headers = listOf(
                    "Date", "Payment No", "Type", "Party Name", "Amount (Rs)", "Discount (Rs)", "Mode", "Bank", "Reference", "Status"
                )
                headers to list.map { p ->
                    listOf<Any>(
                        formatDate(p.paymentDate), p.paymentNumber, p.paymentType, p.partyName,
                        formatRupees(p.totalAmountPaise), formatRupees(p.discountPaise),
                        p.primaryMode, p.bankAccountName, p.referenceNo, p.status
                    )
                }
            }

            ExportDataDomain.EXPENSES -> {
                val list = database.step5BDao().observeExpenses(companyId).first().filter { !it.isDeleted }
                val headers = listOf(
                    "Date", "Expense No", "Category", "Vendor", "Amount (Rs)", "GST (Rs)", "Mode", "Bill No", "Note"
                )
                headers to list.map { e ->
                    listOf<Any>(
                        formatDate(e.expenseDate), e.expenseNumber, e.categoryName, e.vendorName,
                        formatRupees(e.amountPaise), formatRupees(e.gstTotalPaise),
                        e.paymentMode, e.billNumber, e.note
                    )
                }
            }

            ExportDataDomain.EMPLOYEES -> {
                val list = database.step6BDao().getEmployeesNow(companyId).filter { !it.isDeleted }
                val headers = listOf(
                    "Employee Code", "Full Name", "Phone", "Email", "Department", "Role",
                    "Joining Date", "Salary Type", "Basic Pay (Rs)", "Monthly Gross (Rs)", "Monthly Net (Rs)", "Status", "PAN"
                )
                headers to list.map { e ->
                    listOf<Any>(
                        e.employeeCode, e.fullName, e.phone, e.email, e.department, e.role,
                        formatDate(e.joiningDateMs), e.salaryType, formatRupees(e.basicPayPaise),
                        formatRupees(e.monthlyGrossPaise), formatRupees(e.monthlyNetPaise), e.status, e.panNumber
                    )
                }
            }

            ExportDataDomain.ATTENDANCE -> {
                val employees = database.step6BDao().getEmployeesNow(companyId).associateBy { it.id }
                val list = database.step6ADao().observeAttendance(companyId).first().filter { !it.isDeleted }
                val headers = listOf("Date", "Month", "Employee Code", "Employee Name", "Status", "Check In", "Check Out", "Overtime (Min)", "Note")
                headers to list.map { a ->
                    val emp = employees[a.employeeId]
                    listOf<Any>(
                        formatDate(a.attendanceDateMs), a.monthKey, emp?.employeeCode.orEmpty(),
                        emp?.fullName ?: a.employeeId, a.status, a.checkInTime, a.checkOutTime, a.overtimeMinutes, a.note
                    )
                }
            }

            ExportDataDomain.PAYROLL -> {
                val list = database.step6BDao().observePayrollLines(companyId).first().filter { !it.isDeleted }
                val headers = listOf(
                    "Month", "Employee Code", "Employee Name", "Department", "Payable Days",
                    "Gross (Rs)", "PF (Rs)", "ESI (Rs)", "PT (Rs)", "Deductions (Rs)", "Net Pay (Rs)", "Paid (Rs)"
                )
                headers to list.map { l ->
                    listOf<Any>(
                        l.monthKey, l.employeeCode, l.employeeName, l.department,
                        String.format(Locale.US, "%.1f", l.payableDaysX10 / 10.0),
                        formatRupees(l.grossEarningsPaise), formatRupees(l.pfEmployeePaise),
                        formatRupees(l.esiEmployeePaise), formatRupees(l.ptPaise),
                        formatRupees(l.totalDeductionsPaise), formatRupees(l.netPayPaise), formatRupees(l.paidPaise)
                    )
                }
            }
        }
    }

    // ------------------------------------------------------------------------
    // IMPORT TEMPLATES & COLUMN SPECS
    // ------------------------------------------------------------------------

    fun fieldSpecsFor(domain: ImportDataDomain): List<ImportFieldSpec> = when (domain) {
        ImportDataDomain.PARTIES -> listOf(
            ImportFieldSpec("name", "Party Name", required = true, aliases = listOf("party name", "name", "customer name", "supplier name", "account name")),
            ImportFieldSpec("partyType", "Party Type", aliases = listOf("party type", "type", "category")),
            ImportFieldSpec("phone", "Phone", aliases = listOf("phone", "phone no", "phone no.", "mobile", "contact", "contact no")),
            ImportFieldSpec("email", "Email", aliases = listOf("email", "email id")),
            ImportFieldSpec("gstin", "GSTIN", aliases = listOf("gstin", "gst no", "gst number", "gstin/uin")),
            ImportFieldSpec("pan", "PAN", aliases = listOf("pan", "pan no")),
            ImportFieldSpec("stateName", "State", aliases = listOf("state", "state name", "place of supply")),
            ImportFieldSpec("openingBalance", "Opening Balance (Rs)", aliases = listOf("opening balance", "opening balance (rs)", "balance", "receivable balance", "to collect")),
            ImportFieldSpec("balanceType", "Balance Type", aliases = listOf("balance type", "dr/cr", "type of balance")),
            ImportFieldSpec("creditDays", "Credit Days", aliases = listOf("credit days", "payment terms"))
        )

        ImportDataDomain.ITEMS -> listOf(
            ImportFieldSpec("name", "Item Name", required = true, aliases = listOf("item name", "name", "product name", "description")),
            ImportFieldSpec("itemCode", "Item Code", aliases = listOf("item code", "sku", "code")),
            ImportFieldSpec("hsnSac", "HSN/SAC", aliases = listOf("hsn/sac", "hsn", "hsn code", "sac")),
            ImportFieldSpec("category", "Category", aliases = listOf("category", "item category", "group")),
            ImportFieldSpec("unit", "Unit", aliases = listOf("unit", "primary unit", "base unit", "uom")),
            ImportFieldSpec("salePrice", "Sale Price (Rs)", aliases = listOf("sale price", "sale price (rs)", "selling price", "rate")),
            ImportFieldSpec("purchasePrice", "Purchase Price (Rs)", aliases = listOf("purchase price", "purchase price (rs)", "cost price", "cost")),
            ImportFieldSpec("mrp", "MRP (Rs)", aliases = listOf("mrp", "mrp (rs)")),
            ImportFieldSpec("taxRate", "Tax Rate (%)", aliases = listOf("tax rate", "tax rate (%)", "gst %", "gst rate", "tax")),
            ImportFieldSpec("openingStock", "Opening Stock", aliases = listOf("opening stock", "stock qty", "current stock", "qty", "quantity")),
            ImportFieldSpec("minStock", "Min Alert Qty", aliases = listOf("min alert qty", "min stock", "reorder level"))
        )

        ImportDataDomain.OPENING_STOCK_BALANCES -> listOf(
            ImportFieldSpec("entryKind", "Entry Type (ITEM_STOCK / PARTY_BALANCE / ACCOUNT_HEAD)", required = true, aliases = listOf("entry type", "kind", "record type", "type")),
            ImportFieldSpec("name", "Item / Party / Account Name", required = true, aliases = listOf("name", "item / party / account name", "account name", "party name", "item name")),
            ImportFieldSpec("quantity", "Opening Stock Qty", aliases = listOf("opening stock qty", "opening stock", "qty", "quantity")),
            ImportFieldSpec("amount", "Amount / Value (Rs)", aliases = listOf("amount", "amount / value (rs)", "opening balance", "opening balance (rs)", "balance", "value")),
            ImportFieldSpec("side", "Side (TO_COLLECT / TO_PAY / ASSET / LIABILITY / EQUITY)", aliases = listOf("side", "balance type", "dr/cr")),
            ImportFieldSpec("headType", "Account Head (CASH / BANK / CAPITAL / LOAN_TAKEN)", aliases = listOf("account head", "head type", "head"))
        )

        ImportDataDomain.EMPLOYEES -> listOf(
            ImportFieldSpec("fullName", "Full Name", required = true, aliases = listOf("full name", "employee name", "name", "staff name")),
            ImportFieldSpec("employeeCode", "Employee Code", aliases = listOf("employee code", "emp code", "code", "id")),
            ImportFieldSpec("phone", "Phone", aliases = listOf("phone", "mobile", "phone no")),
            ImportFieldSpec("email", "Email", aliases = listOf("email", "email id")),
            ImportFieldSpec("department", "Department", aliases = listOf("department", "dept")),
            ImportFieldSpec("role", "Role", aliases = listOf("role", "designation", "job title")),
            ImportFieldSpec("salaryType", "Salary Type", aliases = listOf("salary type", "pay type")),
            ImportFieldSpec("basicPay", "Basic Pay (Rs)", aliases = listOf("basic pay", "basic pay (rs)", "basic", "salary", "monthly gross (rs)")),
            ImportFieldSpec("panNumber", "PAN", aliases = listOf("pan", "pan number"))
        )
    }

    fun generateImportTemplate(
        context: Context,
        domain: ImportDataDomain,
        format: TabularFileFormat = TabularFileFormat.CSV
    ): ExportFileResult {
        val dir = File(context.filesDir, "vbk_share/templates").apply { mkdirs() }
        val specs = fieldSpecsFor(domain)
        val headers = specs.map { it.label }
        val sampleRows: List<List<Any>> = when (domain) {
            ImportDataDomain.PARTIES -> listOf(
                listOf("Deccan Hardware Traders", "CUSTOMER", "9820112233", "accounts@deccan.in", "27AABCD1234E1Z5", "AABCD1234E", "Maharashtra", "15000.00", "To Collect", 30),
                listOf("Sahyadri Wholesale", "SUPPLIER", "9811223344", "billing@sahyadri.in", "27AABCS5678F1Z2", "AABCS5678F", "Maharashtra", "8500.00", "To Pay", 15)
            )
            ImportDataDomain.ITEMS -> listOf(
                listOf("LED Bulb 12W", "LED-12W", "9405", "Electricals", "PCS", "180.00", "120.00", "220.00", "18", 50, 10),
                listOf("Copper Wire Roll 90m", "CWR-90", "8544", "Cables", "ROLL", "1450.00", "1100.00", "1600.00", "18", 25, 5)
            )
            ImportDataDomain.OPENING_STOCK_BALANCES -> listOf(
                listOf("ITEM_STOCK", "LED Bulb 12W", 50, "120.00", "ASSET", "STOCK"),
                listOf("PARTY_BALANCE", "Deccan Hardware Traders", 0, "15000.00", "TO_COLLECT", "DEBTORS"),
                listOf("ACCOUNT_HEAD", "Opening Cash in Hand", 0, "45000.00", "ASSET", "CASH")
            )
            ImportDataDomain.EMPLOYEES -> listOf(
                listOf("Suresh Patil", "EMP-01", "9876501234", "suresh@company.in", "Sales", "Senior Executive", "MONTHLY", "22000.00", "ABCDE1234F"),
                listOf("Meena Kulkarni", "EMP-02", "9876505678", "meena@company.in", "Accounts", "Accountant", "MONTHLY", "28000.00", "FGHIJ5678K")
            )
        }
        val ext = if (format == TabularFileFormat.EXCEL) "xlsx" else "csv"
        val mime = if (format == TabularFileFormat.EXCEL) TabularFileFormat.EXCEL.mimeType else TabularFileFormat.CSV.mimeType
        val fileName = "Vanijya_Template_${domain.fileSlug}.$ext"
        val outFile = File(dir, fileName)
        if (format == TabularFileFormat.EXCEL) {
            StreamingTabularFileWriter.writeXlsxStreaming(outFile, domain.label, headers, sampleRows.size, { sampleRows[it] })
        } else {
            StreamingTabularFileWriter.writeCsvStreaming(outFile, headers, sampleRows.size, { sampleRows[it].map(Any::toString) })
        }
        return ExportFileResult(outFile, fileName, mime, sampleRows.size)
    }

    fun autoMapColumns(domain: ImportDataDomain, headers: List<String>): Map<String, Int> {
        val normalized = headers.map { it.trim().lowercase(Locale.US) }
        val result = linkedMapOf<String, Int>()
        val usedCols = mutableSetOf<Int>()
        fieldSpecsFor(domain).forEach { spec ->
            var matched = -1
            for (alias in spec.aliases) {
                val idx = normalized.indexOfFirst { idxVal -> idxVal == alias }
                if (idx >= 0 && idx !in usedCols) {
                    matched = idx
                    break
                }
            }
            if (matched < 0) {
                for (alias in spec.aliases) {
                    val idx = normalized.indexOfFirst { it.contains(alias) }
                    if (idx >= 0 && idx !in usedCols) {
                        matched = idx
                        break
                    }
                }
            }
            result[spec.key] = matched
            if (matched >= 0) usedCols.add(matched)
        }
        return result
    }

    suspend fun previewImport(
        database: VanijyaDatabase,
        companyId: String,
        domain: ImportDataDomain,
        sheet: ParsedTabularSheet,
        mapping: Map<String, Int>
    ): ImportPreviewResult {
        val existingParties = database.step2Dao().observeParties(companyId).first()
            .filter { !it.isDeleted }.associateBy { it.name.trim().lowercase(Locale.US) }
        val existingItems = database.step2Dao().observeItems(companyId).first()
            .filter { !it.isDeleted }.associateBy { it.name.trim().lowercase(Locale.US) }
        val existingEmployees = database.step6BDao().getEmployeesNow(companyId)
            .filter { !it.isDeleted }.associateBy { it.fullName.trim().lowercase(Locale.US) }

        val previewRows = sheet.rows.mapIndexed { idx, row ->
            val values = linkedMapOf<String, String>()
            mapping.forEach { (fieldKey, colIdx) ->
                values[fieldKey] = if (colIdx in row.indices) row[colIdx].trim() else ""
            }
            val (error, existingId) = validateRow(domain, values, existingParties, existingItems, existingEmployees)
            ImportPreviewRow(
                rowNumber = idx + 1,
                values = values,
                error = error,
                isDuplicate = existingId != null,
                existingId = existingId
            )
        }
        return ImportPreviewResult(
            domain = domain,
            sourceFileName = sheet.sourceFileName,
            headers = sheet.headers,
            mapping = mapping,
            rows = previewRows
        )
    }

    private fun validateRow(
        domain: ImportDataDomain,
        values: Map<String, String>,
        existingParties: Map<String, PartyEntity>,
        existingItems: Map<String, ItemEntity>,
        existingEmployees: Map<String, EmployeeEntity>
    ): Pair<String?, String?> {
        return when (domain) {
            ImportDataDomain.PARTIES -> {
                val name = values["name"].orEmpty()
                if (name.isBlank()) return "Missing Party Name" to null
                val gstin = values["gstin"].orEmpty().uppercase(Locale.US)
                if (gstin.isNotBlank() && gstin.length != 15) return "GSTIN must be 15 characters ($gstin)" to null
                val existing = existingParties[name.lowercase(Locale.US)]
                null to existing?.id
            }
            ImportDataDomain.ITEMS -> {
                val name = values["name"].orEmpty()
                if (name.isBlank()) return "Missing Item Name" to null
                val saleRaw = values["salePrice"].orEmpty()
                if (saleRaw.isNotBlank() && parseRupeesToPaise(saleRaw) < 0L) return "Negative sale price" to null
                val stockRaw = values["openingStock"].orEmpty()
                if (stockRaw.isNotBlank() && parseWholeQty(stockRaw) < 0L) return "Negative opening stock" to null
                val existing = existingItems[name.lowercase(Locale.US)]
                null to existing?.id
            }
            ImportDataDomain.OPENING_STOCK_BALANCES -> {
                val kind = values["entryKind"].orEmpty().uppercase(Locale.US)
                val name = values["name"].orEmpty()
                if (name.isBlank()) return "Missing Item/Party/Account Name" to null
                if (kind !in setOf("ITEM_STOCK", "PARTY_BALANCE", "ACCOUNT_HEAD")) {
                    return "Entry Type must be ITEM_STOCK, PARTY_BALANCE, or ACCOUNT_HEAD" to null
                }
                val existingId = when (kind) {
                    "ITEM_STOCK" -> existingItems[name.lowercase(Locale.US)]?.id
                    "PARTY_BALANCE" -> existingParties[name.lowercase(Locale.US)]?.id
                    else -> null
                }
                null to existingId
            }
            ImportDataDomain.EMPLOYEES -> {
                val fullName = values["fullName"].orEmpty()
                if (fullName.isBlank()) return "Missing Employee Name" to null
                val existing = existingEmployees[fullName.lowercase(Locale.US)]
                null to existing?.id
            }
        }
    }

    suspend fun commitImport(
        context: Context,
        database: VanijyaDatabase,
        companyId: String,
        fyStartMonth: Int,
        preview: ImportPreviewResult,
        skipInvalidRows: Boolean,
        duplicatePolicy: DuplicateHandlingPolicy
    ): ImportCommitResult {
        if (!skipInvalidRows && preview.errorCount > 0) {
            throw IllegalArgumentException("${preview.errorCount} row(s) have errors. Enable 'Skip invalid rows' or fix the file.")
        }

        val now = System.currentTimeMillis()
        val fyCode = FinancialYearRangeHelper.fyCodeFor(FinancialYearRangeHelper.fyStartYearFor(now, fyStartMonth))
        var created = 0
        var updated = 0
        var skipped = 0
        val skippedRows = mutableListOf<ImportPreviewRow>()

        database.withTransaction {
            val existingParties = database.step2Dao().observeParties(companyId).first()
                .filter { !it.isDeleted }.associateBy { it.id }.toMutableMap()
            val existingItems = database.step2Dao().observeItems(companyId).first()
                .filter { !it.isDeleted }.associateBy { it.id }.toMutableMap()
            val existingEmployees = database.step6BDao().getEmployeesNow(companyId)
                .filter { !it.isDeleted }.associateBy { it.id }.toMutableMap()
            val defaultWh = database.step2Dao().getWarehousesNow(companyId).firstOrNull { !it.isDeleted }
            val whId = defaultWh?.id ?: "wh_main"
            val whName = defaultWh?.name ?: "Main Godown"

            preview.rows.forEach { row ->
                if (row.error != null) {
                    skipped++
                    skippedRows.add(row)
                    return@forEach
                }
                if (row.isDuplicate && duplicatePolicy == DuplicateHandlingPolicy.SKIP) {
                    skipped++
                    skippedRows.add(row.copy(error = "Skipped duplicate"))
                    return@forEach
                }

                when (preview.domain) {
                    ImportDataDomain.PARTIES -> {
                        val v = row.values
                        val balPaise = abs(parseRupeesToPaise(v["openingBalance"]))
                        val balTypeStr = v["balanceType"].orEmpty().lowercase(Locale.US)
                        val isToCollect = !(balTypeStr.contains("pay") || balTypeStr.contains("cr") || v["openingBalance"].orEmpty().trim().startsWith("-"))
                        val signedBal = if (isToCollect) balPaise else -balPaise
                        val pTypeRaw = v["partyType"].orEmpty().uppercase(Locale.US)
                        val pType = when {
                            pTypeRaw.contains("SUPP") || pTypeRaw.contains("VEND") -> "SUPPLIER"
                            pTypeRaw.contains("BOTH") -> "BOTH"
                            else -> "CUSTOMER"
                        }
                        if (row.isDuplicate && duplicatePolicy == DuplicateHandlingPolicy.UPDATE && row.existingId != null) {
                            val existing = existingParties[row.existingId]
                            if (existing != null) {
                                val delta = signedBal - existing.currentBalancePaise
                                val updatedEntity = existing.copy(
                                    partyType = pType,
                                    phone = v["phone"].orEmpty().ifBlank { existing.phone },
                                    email = v["email"].orEmpty().ifBlank { existing.email },
                                    gstin = v["gstin"].orEmpty().uppercase(Locale.US).ifBlank { existing.gstin },
                                    pan = v["pan"].orEmpty().uppercase(Locale.US).ifBlank { existing.pan },
                                    stateName = v["stateName"].orEmpty().ifBlank { existing.stateName },
                                    openingBalancePaise = balPaise,
                                    isToCollect = isToCollect,
                                    currentBalancePaise = signedBal,
                                    creditDays = v["creditDays"].orEmpty().toIntOrNull() ?: existing.creditDays,
                                    updatedAt = now
                                )
                                database.step2Dao().upsertParty(updatedEntity)
                                if (delta != 0L) {
                                    database.step2Dao().upsertPartyLedgerEntry(
                                        PartyLedgerEntryEntity(
                                            id = "ple_imp_${UUID.randomUUID()}",
                                            companyId = companyId,
                                            partyId = updatedEntity.id,
                                            entryDate = now,
                                            voucherType = "OPENING_BALANCE",
                                            voucherNumber = "IMP-ADJ",
                                            debitPaise = if (delta > 0L) delta else 0L,
                                            creditPaise = if (delta < 0L) abs(delta) else 0L,
                                            runningBalancePaise = signedBal,
                                            notes = "Updated via CSV/Excel import",
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    )
                                }
                                updated++
                            }
                        } else {
                            val newId = "party_imp_${UUID.randomUUID()}"
                            val entity = PartyEntity(
                                id = newId,
                                companyId = companyId,
                                name = v["name"].orEmpty(),
                                partyType = pType,
                                phone = v["phone"].orEmpty(),
                                email = v["email"].orEmpty(),
                                gstin = v["gstin"].orEmpty().uppercase(Locale.US),
                                pan = v["pan"].orEmpty().uppercase(Locale.US),
                                stateName = v["stateName"].orEmpty().ifBlank { "Maharashtra" },
                                openingBalancePaise = balPaise,
                                isToCollect = isToCollect,
                                currentBalancePaise = signedBal,
                                creditDays = v["creditDays"].orEmpty().toIntOrNull() ?: 30,
                                createdAt = now,
                                updatedAt = now
                            )
                            database.step2Dao().upsertParty(entity)
                            if (signedBal != 0L) {
                                database.step2Dao().upsertPartyLedgerEntry(
                                    PartyLedgerEntryEntity(
                                        id = "ple_imp_${UUID.randomUUID()}",
                                        companyId = companyId,
                                        partyId = newId,
                                        entryDate = now,
                                        voucherType = "OPENING_BALANCE",
                                        voucherNumber = "IMP-OB",
                                        debitPaise = if (signedBal > 0L) signedBal else 0L,
                                        creditPaise = if (signedBal < 0L) abs(signedBal) else 0L,
                                        runningBalancePaise = signedBal,
                                        notes = "Opening balance imported",
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                )
                            }
                            created++
                        }
                    }

                    ImportDataDomain.ITEMS -> {
                        val v = row.values
                        val salePaise = parseRupeesToPaise(v["salePrice"])
                        val purchPaise = parseRupeesToPaise(v["purchasePrice"])
                        val mrpPaise = parseRupeesToPaise(v["mrp"])
                        val taxBps = if (v["taxRate"].isNullOrBlank()) 1800 else parsePercentToBps(v["taxRate"])
                        val openQty = parseWholeQty(v["openingStock"]).coerceAtLeast(0L)
                        val minQty = parseWholeQty(v["minStock"]).takeIf { !v["minStock"].isNullOrBlank() } ?: 5L

                        if (row.isDuplicate && duplicatePolicy == DuplicateHandlingPolicy.UPDATE && row.existingId != null) {
                            val existing = existingItems[row.existingId]
                            if (existing != null) {
                                val qtyDelta = openQty - existing.currentStockQty
                                val updatedEntity = existing.copy(
                                    itemCode = v["itemCode"].orEmpty().ifBlank { existing.itemCode },
                                    hsnSacCode = v["hsnSac"].orEmpty().ifBlank { existing.hsnSacCode },
                                    categoryName = v["category"].orEmpty().ifBlank { existing.categoryName },
                                    primaryUnit = v["unit"].orEmpty().ifBlank { existing.primaryUnit },
                                    salePricePaise = if (salePaise > 0L) salePaise else existing.salePricePaise,
                                    purchasePricePaise = if (purchPaise > 0L) purchPaise else existing.purchasePricePaise,
                                    mrpPaise = if (mrpPaise > 0L) mrpPaise else existing.mrpPaise,
                                    taxRateBps = taxBps,
                                    currentStockQty = openQty,
                                    minStockAlertQty = minQty,
                                    updatedAt = now
                                )
                                database.step2Dao().upsertItem(updatedEntity)
                                if (qtyDelta != 0L) {
                                    database.step2Dao().upsertStockLedgerEntry(
                                        StockLedgerEntity(
                                            id = "sl_imp_${UUID.randomUUID()}",
                                            companyId = companyId,
                                            itemId = updatedEntity.id,
                                            itemName = updatedEntity.name,
                                            warehouseId = whId,
                                            warehouseName = whName,
                                            movementType = if (qtyDelta > 0L) "ADJUSTMENT_ADD" else "ADJUSTMENT_REDUCE",
                                            voucherNumber = "IMP-ADJ",
                                            qtyDelta = qtyDelta,
                                            closingQty = openQty,
                                            unitRatePaise = updatedEntity.purchasePricePaise,
                                            movementDate = now,
                                            remarks = "Updated via CSV/Excel import",
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    )
                                }
                                updated++
                            }
                        } else {
                            val newId = "item_imp_${UUID.randomUUID()}"
                            val entity = ItemEntity(
                                id = newId,
                                companyId = companyId,
                                name = v["name"].orEmpty(),
                                itemCode = v["itemCode"].orEmpty(),
                                hsnSacCode = v["hsnSac"].orEmpty(),
                                categoryName = v["category"].orEmpty().ifBlank { "General" },
                                primaryUnit = v["unit"].orEmpty().ifBlank { "PCS" },
                                salePricePaise = salePaise,
                                purchasePricePaise = purchPaise,
                                mrpPaise = mrpPaise,
                                taxRateBps = taxBps,
                                openingStockQty = openQty,
                                openingStockDate = now,
                                currentStockQty = openQty,
                                minStockAlertQty = minQty,
                                warehouseId = whId,
                                warehouseName = whName,
                                createdAt = now,
                                updatedAt = now
                            )
                            database.step2Dao().upsertItem(entity)
                            if (openQty != 0L) {
                                database.step2Dao().upsertStockLedgerEntry(
                                    StockLedgerEntity(
                                        id = "sl_imp_${UUID.randomUUID()}",
                                        companyId = companyId,
                                        itemId = newId,
                                        itemName = entity.name,
                                        warehouseId = whId,
                                        warehouseName = whName,
                                        movementType = "OPENING",
                                        voucherNumber = "IMP-OB",
                                        qtyDelta = openQty,
                                        closingQty = openQty,
                                        unitRatePaise = purchPaise,
                                        movementDate = now,
                                        remarks = "Opening stock imported",
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                )
                            }
                            created++
                        }
                    }

                    ImportDataDomain.OPENING_STOCK_BALANCES -> {
                        val v = row.values
                        val kind = v["entryKind"].orEmpty().uppercase(Locale.US)
                        val name = v["name"].orEmpty()
                        val qty = parseWholeQty(v["quantity"])
                        val amtPaise = abs(parseRupeesToPaise(v["amount"]))
                        val side = v["side"].orEmpty().uppercase(Locale.US)
                        when (kind) {
                            "ITEM_STOCK" -> {
                                val target = row.existingId?.let { existingItems[it] }
                                if (target != null) {
                                    val delta = qty - target.currentStockQty
                                    database.step2Dao().upsertItem(target.copy(openingStockQty = qty, currentStockQty = qty, updatedAt = now))
                                    if (delta != 0L) {
                                        database.step2Dao().upsertStockLedgerEntry(
                                            StockLedgerEntity(
                                                id = "sl_ob_${UUID.randomUUID()}",
                                                companyId = companyId,
                                                itemId = target.id,
                                                itemName = target.name,
                                                warehouseId = whId,
                                                warehouseName = whName,
                                                movementType = "OPENING",
                                                voucherNumber = "IMP-OB",
                                                qtyDelta = delta,
                                                closingQty = qty,
                                                unitRatePaise = amtPaise.takeIf { it > 0L } ?: target.purchasePricePaise,
                                                movementDate = now,
                                                remarks = "Opening stock import",
                                                createdAt = now,
                                                updatedAt = now
                                            )
                                        )
                                    }
                                    updated++
                                } else {
                                    val newId = "item_ob_${UUID.randomUUID()}"
                                    database.step2Dao().upsertItem(
                                        ItemEntity(
                                            id = newId, companyId = companyId, name = name,
                                            purchasePricePaise = amtPaise, openingStockQty = qty,
                                            currentStockQty = qty, warehouseId = whId, warehouseName = whName,
                                            createdAt = now, updatedAt = now
                                        )
                                    )
                                    if (qty != 0L) {
                                        database.step2Dao().upsertStockLedgerEntry(
                                            StockLedgerEntity(
                                                id = "sl_ob_${UUID.randomUUID()}",
                                                companyId = companyId, itemId = newId, itemName = name,
                                                warehouseId = whId, warehouseName = whName, movementType = "OPENING",
                                                voucherNumber = "IMP-OB", qtyDelta = qty, closingQty = qty,
                                                unitRatePaise = amtPaise, movementDate = now,
                                                remarks = "Opening stock import", createdAt = now, updatedAt = now
                                            )
                                        )
                                    }
                                    created++
                                }
                            }
                            "PARTY_BALANCE" -> {
                                val isToCollect = !side.contains("PAY")
                                val signed = if (isToCollect) amtPaise else -amtPaise
                                val target = row.existingId?.let { existingParties[it] }
                                if (target != null) {
                                    val delta = signed - target.currentBalancePaise
                                    database.step2Dao().upsertParty(
                                        target.copy(openingBalancePaise = amtPaise, isToCollect = isToCollect, currentBalancePaise = signed, updatedAt = now)
                                    )
                                    if (delta != 0L) {
                                        database.step2Dao().upsertPartyLedgerEntry(
                                            PartyLedgerEntryEntity(
                                                id = "ple_ob_${UUID.randomUUID()}", companyId = companyId,
                                                partyId = target.id, entryDate = now, voucherType = "OPENING_BALANCE",
                                                voucherNumber = "IMP-OB",
                                                debitPaise = if (delta > 0L) delta else 0L,
                                                creditPaise = if (delta < 0L) abs(delta) else 0L,
                                                runningBalancePaise = signed, notes = "Opening balance import",
                                                createdAt = now, updatedAt = now
                                            )
                                        )
                                    }
                                    updated++
                                } else {
                                    val newId = "party_ob_${UUID.randomUUID()}"
                                    database.step2Dao().upsertParty(
                                        PartyEntity(
                                            id = newId, companyId = companyId, name = name,
                                            partyType = if (isToCollect) "CUSTOMER" else "SUPPLIER",
                                            openingBalancePaise = amtPaise, isToCollect = isToCollect,
                                            currentBalancePaise = signed, createdAt = now, updatedAt = now
                                        )
                                    )
                                    if (signed != 0L) {
                                        database.step2Dao().upsertPartyLedgerEntry(
                                            PartyLedgerEntryEntity(
                                                id = "ple_ob_${UUID.randomUUID()}", companyId = companyId,
                                                partyId = newId, entryDate = now, voucherType = "OPENING_BALANCE",
                                                voucherNumber = "IMP-OB",
                                                debitPaise = if (signed > 0L) signed else 0L,
                                                creditPaise = if (signed < 0L) abs(signed) else 0L,
                                                runningBalancePaise = signed, notes = "Opening balance import",
                                                createdAt = now, updatedAt = now
                                            )
                                        )
                                    }
                                    created++
                                }
                            }
                            else -> {
                                val headType = v["headType"].orEmpty().uppercase(Locale.US).ifBlank { "CASH" }
                                val obSide = when {
                                    side.contains("LIAB") -> "LIABILITY"
                                    side.contains("EQUITY") || headType == "CAPITAL" -> "EQUITY"
                                    else -> "ASSET"
                                }
                                database.step7B1Dao().upsertOpeningBalances(
                                    listOf(
                                        OpeningBalanceEntity(
                                            id = "ob_imp_${UUID.randomUUID()}",
                                            companyId = companyId,
                                            fyCode = fyCode,
                                            asOfDateMs = now,
                                            headType = headType,
                                            accountName = name,
                                            amountPaise = amtPaise,
                                            side = obSide,
                                            notes = "Imported via CSV/Excel",
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    )
                                )
                                created++
                            }
                        }
                    }

                    ImportDataDomain.EMPLOYEES -> {
                        val v = row.values
                        val basicPaise = parseRupeesToPaise(v["basicPay"])
                        val salType = v["salaryType"].orEmpty().uppercase(Locale.US)
                            .takeIf { it in setOf("MONTHLY", "DAILY", "HOURLY", "PIECE_RATE", "COMMISSION") }
                            ?: "MONTHLY"

                        if (row.isDuplicate && duplicatePolicy == DuplicateHandlingPolicy.UPDATE && row.existingId != null) {
                            val existing = existingEmployees[row.existingId]
                            if (existing != null) {
                                database.step6ADao().upsertEmployee(
                                    existing.copy(
                                        employeeCode = v["employeeCode"].orEmpty().ifBlank { existing.employeeCode },
                                        phone = v["phone"].orEmpty().ifBlank { existing.phone },
                                        email = v["email"].orEmpty().ifBlank { existing.email },
                                        department = v["department"].orEmpty().ifBlank { existing.department },
                                        role = v["role"].orEmpty().ifBlank { existing.role },
                                        salaryType = salType,
                                        basicPayPaise = if (basicPaise > 0L) basicPaise else existing.basicPayPaise,
                                        monthlyGrossPaise = if (basicPaise > 0L) basicPaise else existing.monthlyGrossPaise,
                                        monthlyNetPaise = if (basicPaise > 0L) basicPaise else existing.monthlyNetPaise,
                                        panNumber = v["panNumber"].orEmpty().uppercase(Locale.US).ifBlank { existing.panNumber },
                                        updatedAt = now
                                    )
                                )
                                updated++
                            }
                        } else {
                            val newId = "emp_imp_${UUID.randomUUID()}"
                            val code = v["employeeCode"].orEmpty().ifBlank { "EMP-${created + 101}" }
                            database.step6ADao().upsertEmployee(
                                EmployeeEntity(
                                    id = newId,
                                    companyId = companyId,
                                    employeeCode = code,
                                    fullName = v["fullName"].orEmpty(),
                                    phone = v["phone"].orEmpty(),
                                    email = v["email"].orEmpty(),
                                    department = v["department"].orEmpty().ifBlank { "General" },
                                    role = v["role"].orEmpty(),
                                    joiningDateMs = now,
                                    salaryType = salType,
                                    basicPayPaise = basicPaise,
                                    monthlyGrossPaise = basicPaise,
                                    monthlyNetPaise = basicPaise,
                                    panNumber = v["panNumber"].orEmpty().uppercase(Locale.US),
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                            database.step6ADao().upsertSalaryStructure(
                                SalaryStructureEntity(
                                    id = "sal_imp_${UUID.randomUUID()}",
                                    companyId = companyId,
                                    employeeId = newId,
                                    effectiveFromMs = now,
                                    salaryType = salType,
                                    basicPayPaise = basicPaise,
                                    createdAt = now,
                                    updatedAt = now
                                )
                            )
                            created++
                        }
                    }
                }
            }
        }

        val errFile = if (skippedRows.isNotEmpty()) {
            writeErrorCsv(context, "Import_${preview.domain.fileSlug}", skippedRows)
        } else null

        return ImportCommitResult(
            domain = preview.domain,
            createdCount = created,
            updatedCount = updated,
            skippedCount = skipped,
            errorCount = preview.errorCount,
            skippedRows = skippedRows,
            errorCsvFile = errFile
        )
    }

    fun writeErrorCsv(
        context: Context,
        prefix: String,
        rows: List<ImportPreviewRow>
    ): File {
        val dir = File(context.filesDir, "vbk_share/exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
        val outFile = File(dir, "Vanijya_${prefix}_SkippedRows_${stamp}.csv")
        val allKeys = rows.flatMap { it.values.keys }.distinct()
        val headers = listOf("Row #", "Reason") + allKeys
        StreamingTabularFileWriter.writeCsvStreaming(
            outFile = outFile,
            headers = headers,
            rowCount = rows.size,
            rowProvider = { idx ->
                val r = rows[idx]
                listOf("${r.rowNumber}", r.error.orEmpty()) + allKeys.map { r.values[it].orEmpty() }
            }
        )
        return outFile
    }
}
