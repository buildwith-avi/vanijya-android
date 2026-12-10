package com.example.core.pdf

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.core.database.CompanyEntity
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Unified Offline Excel (`.xlsx` OpenXML) & CSV exporter driven directly by [ReportPdfDocumentSpec].
 *
 * Guarantees:
 * - Identical column order, headers, data rows, subtotal rows, and totals row as the PDF report
 * - Real Excel `.xlsx` with a **frozen header row** (`ySplit="1" state="frozen"`), bold accent-tinted
 *   header styling, and native right-aligned formatted numbers (`#,##0.00` / `#,##0`)
 * - 100% offline using pure `java.util.zip.ZipOutputStream` — zero network permissions or heavy POI deps
 */
object VanijyaReportSpreadsheetExporter {

    private data class FlattenedSheet(
        val headers: List<String>,
        val isNumericCol: List<Boolean>,
        val rows: List<Pair<List<Any?>, Boolean>> // (values, isBoldRow)
    )

    private fun flattenPrimaryTable(spec: ReportPdfDocumentSpec): FlattenedSheet {
        val activeCols = if (spec.columns.isNotEmpty()) {
            spec.columns
        } else {
            spec.extraSections.firstOrNull()?.columns.orEmpty()
        }
        val activeRows = if (spec.columns.isNotEmpty()) {
            spec.rows
        } else {
            spec.extraSections.firstOrNull()?.rows.orEmpty()
        }
        val activeFooter = if (spec.columns.isNotEmpty()) {
            spec.footerExportValues ?: spec.footerTotalsRow?.map { it.text }
        } else {
            spec.extraSections.firstOrNull()?.let { it.footerExportValues ?: it.footerTotalsRow?.map { c -> c.text } }
        }

        val headers = activeCols.map { it.header }
        val isNum = activeCols.map { it.isNumeric }
        val outRows = ArrayList<Pair<List<Any?>, Boolean>>(activeRows.size + 4)

        activeRows.forEach { r ->
            val isBold = r.style.forceBold ||
                r.style.kind == PdfTableRowKind.SUBTOTAL ||
                r.style.kind == PdfTableRowKind.GROUP_HEADER
            val vals = List(headers.size) { c -> r.exportValues.getOrNull(c) ?: r.cells.getOrNull(c)?.text.orEmpty() }
            outRows.add(vals to isBold)
        }
        if (activeFooter != null && headers.isNotEmpty()) {
            val fVals = List(headers.size) { c -> activeFooter.getOrNull(c) ?: "" }
            outRows.add(fVals to true)
        }
        return FlattenedSheet(headers, isNum, outRows)
    }

    /**
     * Generates a valid OpenXML `.xlsx` workbook with a frozen header row (`ySplit="1"`) and
     * formatted numeric cells matching [spec] column-for-column.
     */
    fun exportReportExcelXlsx(
        context: Context,
        company: CompanyEntity?,
        spec: ReportPdfDocumentSpec,
        outputFileOverride: File? = null
    ): File {
        val sheet = flattenPrimaryTable(spec)
        val cleanBase = sanitizeFileName("${spec.fileNameBase}_${spec.periodLabel.take(20)}")
        val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, "$cleanBase.xlsx")
        outFile.parentFile?.mkdirs()

        val sheetTitle = sanitizeSheetName(spec.title)
        val sheetXml = buildWorksheetXml(sheet)

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            writeZipEntry(zos, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zos, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zos, "xl/workbook.xml", buildWorkbookXml(sheetTitle))
            writeZipEntry(zos, "xl/_rels/workbook.xml.rels", WORKBOOK_RELS_XML)
            writeZipEntry(zos, "xl/styles.xml", STYLES_XML)
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml)
        }
        return outFile
    }

    /**
     * Generates an RFC-4180 UTF-8 CSV file with the exact same column order as the PDF & Excel exports.
     */
    fun exportReportCsv(
        context: Context,
        spec: ReportPdfDocumentSpec,
        outputFileOverride: File? = null
    ): File {
        val sheet = flattenPrimaryTable(spec)
        val cleanBase = sanitizeFileName("${spec.fileNameBase}_${spec.periodLabel.take(20)}")
        val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, "$cleanBase.csv")
        outFile.parentFile?.mkdirs()

        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for seamless Excel opening with ₹ & Hindi text
        sb.appendLine(sheet.headers.joinToString(",") { escapeCsv(it) })
        sheet.rows.forEach { (vals, _) ->
            sb.appendLine(vals.joinToString(",") { escapeCsv(formatCsvValue(it)) })
        }
        outFile.writeText(sb.toString(), StandardCharsets.UTF_8)
        return outFile
    }

    fun shareExcel(context: Context, file: File, chooserTitle: String = "Share Excel Report") {
        shareFile(context, file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", chooserTitle)
    }

    fun shareCsv(context: Context, file: File, chooserTitle: String = "Share CSV Report") {
        shareFile(context, file, "text/csv", chooserTitle)
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    private fun buildWorksheetXml(sheet: FlattenedSheet): String {
        val sb = StringBuilder(4096)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        // Frozen header row (Row 1 locked while scrolling vertically)
        sb.append("""<sheetViews><sheetView tabSelected="1" workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>""")
        sb.append("""<sheetFormatPr defaultRowHeight="18"/>""")

        // Auto-sized column widths
        if (sheet.headers.isNotEmpty()) {
            sb.append("<cols>")
            sheet.headers.forEachIndexed { idx, header ->
                val maxLen = maxOf(
                    header.length,
                    sheet.rows.take(80).maxOfOrNull { (vals, _) -> formatCsvValue(vals.getOrNull(idx)).length } ?: 8
                ).coerceIn(10, 42)
                val colNum = idx + 1
                sb.append("""<col min="$colNum" max="$colNum" width="${maxLen + 3}" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }

        sb.append("<sheetData>")

        // Row 1: Header row (style s="1" bold accent tint)
        sb.append("""<row r="1" ht="22" customHeight="1">""")
        sheet.headers.forEachIndexed { colIdx, header ->
            val ref = "${columnRef(colIdx)}1"
            sb.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${escapeXml(header)}</t></is></c>""")
        }
        sb.append("</row>")

        // Data & Subtotal / Total rows
        sheet.rows.forEachIndexed { rowOffset, (vals, isBold) ->
            val excelRow = rowOffset + 2
            sb.append("""<row r="$excelRow">""")
            vals.forEachIndexed { colIdx, rawVal ->
                val ref = "${columnRef(colIdx)}$excelRow"
                val parsedNum = parseExportNumber(rawVal, sheet.isNumericCol.getOrElse(colIdx) { false })
                if (parsedNum != null) {
                    val isInt = rawVal is Int || rawVal is Long
                    val styleIdx = when {
                        isInt && isBold -> 6
                        isInt -> 5
                        isBold -> 3
                        else -> 2
                    }
                    val numStr = if (isInt) {
                        parsedNum.toLong().toString()
                    } else {
                        String.format(Locale.US, "%.2f", parsedNum)
                    }
                    sb.append("""<c r="$ref" s="$styleIdx"><v>$numStr</v></c>""")
                } else {
                    val textVal = formatCsvValue(rawVal)
                    val styleIdx = if (isBold) 4 else 0
                    sb.append("""<c r="$ref" t="inlineStr" s="$styleIdx"><is><t>${escapeXml(textVal)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun parseExportNumber(value: Any?, isNumericCol: Boolean): Double? {
        return when (value) {
            is Number -> value.toDouble()
            is String -> {
                if (!isNumericCol) return null
                val cleaned = value.trim()
                    .removePrefix("₹")
                    .removePrefix("Rs.")
                    .removePrefix("Rs")
                    .replace(",", "")
                    .trim()
                if (cleaned.isEmpty() || cleaned == "-") return null
                cleaned.toDoubleOrNull()
            }
            else -> null
        }
    }

    private fun formatCsvValue(value: Any?): String = when (value) {
        null -> ""
        is Double -> String.format(Locale.US, "%.2f", value)
        is Float -> String.format(Locale.US, "%.2f", value)
        else -> value.toString()
    }

    private fun columnRef(zeroBasedIndex: Int): String {
        var idx = zeroBasedIndex
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.append(('A'.code + (idx % 26)).toChar())
            idx = idx / 26 - 1
        }
        return sb.reverse().toString()
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(StandardCharsets.UTF_8))
        zos.closeEntry()
    }

    private fun escapeXml(raw: String): String = buildString(raw.length + 8) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') append(ch)
            }
        }
    }

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\"", "\"\"")
        return if (cleaned.contains(",") || cleaned.contains("\n") || cleaned.contains("\"")) "\"$cleaned\"" else cleaned
    }

    private fun sanitizeFileName(raw: String): String = raw.trim()
        .replace(Regex("[^A-Za-z0-9_-]+"), "_")
        .trim('_')
        .ifBlank { "Vanijya_Report" }

    private fun sanitizeSheetName(raw: String): String = raw.trim()
        .replace(Regex("[\\\\/*?:\\[\\]]"), " ")
        .trim()
        .take(31)
        .ifBlank { "Report" }

    private fun buildWorkbookXml(sheetName: String): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""" +
            """<sheets><sheet name="${escapeXml(sheetName)}" sheetId="1" r:id="rId1"/></sheets></workbook>"""

    private const val CONTENT_TYPES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""" +
            """<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" +
            """<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""" +
            """</Types>"""

    private const val ROOT_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private const val WORKBOOK_RELS_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>""" +
            """<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""" +
            """</Relationships>"""

    // Styles:
    // 0 = Normal text
    // 1 = Bold white header on Indigo accent fill
    // 2 = Decimal number (#,##0.00) right-aligned
    // 3 = Bold decimal subtotal/total (#,##0.00) right-aligned with light fill
    // 4 = Bold text subtotal/total left-aligned with light fill
    // 5 = Integer (#,##0) right-aligned
    // 6 = Bold integer subtotal/total (#,##0) right-aligned with light fill
    private const val STYLES_XML =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<numFmts count="2">""" +
            """<numFmt numFmtId="164" formatCode="#,##0.00"/>""" +
            """<numFmt numFmtId="165" formatCode="#,##0"/>""" +
            """</numFmts>""" +
            """<fonts count="3">""" +
            """<font><sz val="10"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="10"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="10"/><color rgb="FF161925"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="4">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF2A2F72"/><bgColor indexed="64"/></patternFill></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FFEBF0F8"/><bgColor indexed="64"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="2">""" +
            """<border><left/><right/><top/><bottom/><diagonal/></border>""" +
            """<border><left style="thin"><color rgb="FFCED4DE"/></left><right style="thin"><color rgb="FFCED4DE"/></right><top style="thin"><color rgb="FFCED4DE"/></top><bottom style="thin"><color rgb="FFCED4DE"/></bottom><diagonal/></border>""" +
            """</borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="7">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>""" +
            """<xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="right"/></xf>""" +
            """<xf numFmtId="164" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="right"/></xf>""" +
            """<xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1"/>""" +
            """<xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="right"/></xf>""" +
            """<xf numFmtId="165" fontId="2" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyAlignment="1"><alignment horizontal="right"/></xf>""" +
            """</cellXfs>""" +
            """</styleSheet>"""
}
