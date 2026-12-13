package com.example.core.pdf

import android.content.Context
import com.example.core.database.CompanyEntity
import com.example.core.database.EinvoiceInfoEntity
import com.example.core.database.EwayInfoEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.Gstr2bImportEntity
import com.example.core.database.Gstr2bRowEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.model.EnhancedGstFilingItem
import com.example.core.model.Gstr9HelperReport
import com.example.core.model.Money
import com.example.core.model.PostFilingDiffReport
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step7A2Constants
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// ============================================================================
// STEP 7A-2: OFFLINE E-INVOICE JSON, E-WAY BULK JSON & 6 GST REPORT SPEC BUILDERS
// Zero network calls. Versioned editable schemas. Shared VanijyaReportPdfEngine.
// ============================================================================

data class GstJsonExportResult(
    val file: File,
    val fileName: String,
    val jsonText: String,
    val schemaVersion: String,
    val recordCount: Int
)

data class EinvoiceSchemaConfig(
    val version: String = "1.1",
    val taxScheme: String = "GST"
)

data class EwaySchemaConfig(
    val version: String = "1.0.0421"
)

object Step7A2GstExportEngine {

    private val irpDateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
    private val fileDateFmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH)

    private fun paiseToRupeesNum(paise: Long): Double = paise / 100.0

    private fun extractPincode(address: String, fallback: String = "400001"): Int {
        val m = Regex("\\b\\d{6}\\b").find(address)
        return (m?.value ?: fallback.filter { it.isDigit() }.take(6)).toIntOrNull() ?: 400001
    }

    /**
     * Builds a NIC IRP-compatible offline E-Invoice JSON payload for a single invoice
     * using the editable versioned schema config.
     */
    fun buildEinvoiceJsonObject(
        company: CompanyEntity?,
        setting: GstSettingEntity,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        party: PartyEntity?,
        schemaConfig: EinvoiceSchemaConfig = EinvoiceSchemaConfig(version = setting.einvoiceSchemaVersion)
    ): JSONObject {
        val supGstin = setting.gstin.ifBlank { company?.gstin.orEmpty() }.trim().uppercase()
        val supState = setting.stateCode.ifBlank { company?.stateCode.orEmpty() }.let { if (it.isNotBlank()) it.padStart(2, '0') else "" }
        val buyerGstin = txn.partyGstin.trim().uppercase().ifBlank { "URP" }
        val pos = txn.placeOfSupplyStateCode.ifBlank { supState }.let { if (it.isNotBlank()) it.padStart(2, '0') else "" }
        val isExport = txn.supplyType.contains("EXPORT", ignoreCase = true)
        val supTyp = when {
            txn.supplyType.equals("EXPORT_WITH_TAX", true) -> "EXPWP"
            isExport -> "EXPWOP"
            txn.supplyType.equals("SEZ_WITH_TAX", true) -> "SEZWP"
            txn.supplyType.equals("SEZ_WITHOUT_TAX", true) -> "SEZWOP"
            else -> "B2B"
        }
        val docTyp = when (txn.docType) {
            SalesDocTypes.CREDIT_NOTE -> "CRN"
            SalesDocTypes.DEBIT_NOTE -> "DBN"
            else -> "INV"
        }

        val itemList = JSONArray()
        val activeLines = lines.filter { !it.isDeleted }
        activeLines.forEachIndexed { idx, ln ->
            itemList.put(
                JSONObject().apply {
                    put("SlNo", (idx + 1).toString())
                    put("PrdDesc", ln.itemName.take(300))
                    put("IsServc", if (ln.hsnSacCode.startsWith("99")) "Y" else "N")
                    put("HsnCd", ln.hsnSacCode.filter { it.isDigit() }.ifBlank { "0000" })
                    put("Qty", ln.qty.coerceAtLeast(1L))
                    put("Unit", ln.unit.ifBlank { "NOS" }.uppercase().take(8))
                    put("UnitPrice", paiseToRupeesNum(ln.unitPricePaise))
                    put("TotAmt", paiseToRupeesNum(ln.taxablePaise + ln.discountPaise))
                    put("Discount", paiseToRupeesNum(ln.discountPaise))
                    put("AssAmt", paiseToRupeesNum(ln.taxablePaise))
                    put("GstRt", ln.taxRateBps / 100.0)
                    put("IgstAmt", paiseToRupeesNum(ln.igstPaise))
                    put("CgstAmt", paiseToRupeesNum(ln.cgstPaise))
                    put("SgstAmt", paiseToRupeesNum(ln.sgstPaise))
                    put("CesRt", ln.cessBps / 100.0)
                    put("CesAmt", paiseToRupeesNum(ln.cessPaise))
                    put("TotItemVal", paiseToRupeesNum(ln.lineTotalPaise))
                }
            )
        }

        val supplierAddress = company?.address.orEmpty()
        val buyerLocation = txn.placeOfSupplyStateName.ifBlank { party?.stateName.orEmpty() }.ifBlank { "City" }

        return JSONObject().apply {
            put("Version", schemaConfig.version)
            put("_offline_note", "Prepared offline by Vanijya. Upload manually on GST IRP portal.")
            put("TranDtls", JSONObject().apply {
                put("TaxSch", schemaConfig.taxScheme)
                put("SupTyp", supTyp)
                put("RegRev", if (txn.isReverseCharge) "Y" else "N")
            })
            put("DocDtls", JSONObject().apply {
                put("Typ", docTyp)
                put("No", txn.docNumber.take(16))
                put("Dt", irpDateFmt.format(Date(txn.txnDate)))
            })
            put("SellerDtls", JSONObject().apply {
                put("Gstin", supGstin)
                put("LglNm", company?.businessName.orEmpty().ifBlank { "Supplier" })
                put("Addr1", supplierAddress.ifBlank { "Address" })
                put("Loc", setting.stateName.ifBlank { company?.stateName.orEmpty() }.ifBlank { "City" })
                put("Pin", extractPincode(supplierAddress))
                put("Stcd", supState)
            })
            put("BuyerDtls", JSONObject().apply {
                put("Gstin", buyerGstin)
                put("LglNm", txn.partyName.ifBlank { party?.name.orEmpty() }.ifBlank { "Buyer" })
                put("Pos", if (isExport) "96" else pos)
                put("Addr1", buyerLocation)
                put("Loc", buyerLocation)
                put("Pin", if (isExport) 999999 else extractPincode(party?.notes.orEmpty()))
                put("Stcd", if (isExport) "96" else pos)
            })
            put("ItemList", itemList)
            put("ValDtls", JSONObject().apply {
                put("AssVal", paiseToRupeesNum(txn.taxableSubtotalPaise))
                put("CgstVal", paiseToRupeesNum(txn.cgstTotalPaise))
                put("SgstVal", paiseToRupeesNum(txn.sgstTotalPaise))
                put("IgstVal", paiseToRupeesNum(txn.igstTotalPaise))
                put("CesVal", paiseToRupeesNum(txn.cessTotalPaise))
                put("OthChrg", paiseToRupeesNum(txn.additionalChargesTotalPaise))
                put("RndOffAmt", paiseToRupeesNum(txn.roundOffPaise))
                put("TotInvVal", paiseToRupeesNum(txn.grandTotalPaise))
            })
        }
    }

    fun exportSingleEinvoiceJson(
        context: Context,
        company: CompanyEntity?,
        setting: GstSettingEntity,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        party: PartyEntity?
    ): GstJsonExportResult {
        val dir = File(context.cacheDir, "gst_exports/einvoice").apply { mkdirs() }
        val safeNo = txn.docNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "EInvoice_${safeNo}_${fileDateFmt.format(Date())}.json")
        val arr = JSONArray().put(buildEinvoiceJsonObject(company, setting, txn, lines, party))
        val text = arr.toString(2)
        file.writeText(text, Charsets.UTF_8)
        return GstJsonExportResult(
            file = file,
            fileName = file.name,
            jsonText = text,
            schemaVersion = setting.einvoiceSchemaVersion,
            recordCount = 1
        )
    }

    /**
     * Bulk E-Invoice export for a date range as either a single combined JSON array file
     * or a ZIP archive containing one JSON file per invoice.
     */
    fun exportBulkEinvoice(
        context: Context,
        company: CompanyEntity?,
        setting: GstSettingEntity,
        txns: List<TxnEntity>,
        linesByTxn: Map<String, List<TxnLineEntity>>,
        partiesById: Map<String, PartyEntity>,
        asZip: Boolean,
        rangeTag: String
    ): GstJsonExportResult {
        val dir = File(context.cacheDir, "gst_exports/einvoice").apply { mkdirs() }
        val stamp = fileDateFmt.format(Date())
        val safeRange = rangeTag.replace(Regex("[^A-Za-z0-9_-]"), "_")

        if (asZip) {
            val zipFile = File(dir, "EInvoice_Bulk_${safeRange}_$stamp.zip")
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                txns.forEach { txn ->
                    val payload = JSONArray().put(
                        buildEinvoiceJsonObject(company, setting, txn, linesByTxn[txn.id].orEmpty(), partiesById[txn.partyId])
                    ).toString(2)
                    val entryName = "EInvoice_${txn.docNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")}.json"
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(payload.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            return GstJsonExportResult(
                file = zipFile,
                fileName = zipFile.name,
                jsonText = "",
                schemaVersion = setting.einvoiceSchemaVersion,
                recordCount = txns.size
            )
        } else {
            val combined = JSONArray()
            txns.forEach { txn ->
                combined.put(buildEinvoiceJsonObject(company, setting, txn, linesByTxn[txn.id].orEmpty(), partiesById[txn.partyId]))
            }
            val file = File(dir, "EInvoice_Bulk_${safeRange}_$stamp.json")
            val text = combined.toString(2)
            file.writeText(text, Charsets.UTF_8)
            return GstJsonExportResult(
                file = file,
                fileName = file.name,
                jsonText = text,
                schemaVersion = setting.einvoiceSchemaVersion,
                recordCount = txns.size
            )
        }
    }

    /**
     * Builds NIC E-Way Bill Bulk Upload JSON for one or more documents.
     */
    fun exportEwayBulkJson(
        context: Context,
        company: CompanyEntity?,
        setting: GstSettingEntity,
        entries: List<Triple<TxnEntity, EwayInfoEntity, List<TxnLineEntity>>>,
        partiesById: Map<String, PartyEntity>,
        rangeTag: String,
        schemaConfig: EwaySchemaConfig = EwaySchemaConfig(version = setting.ewaySchemaVersion)
    ): GstJsonExportResult {
        val supGstin = setting.gstin.ifBlank { company?.gstin.orEmpty() }.trim().uppercase()
        val supState = setting.stateCode.ifBlank { company?.stateCode.orEmpty() }.toIntOrNull() ?: 0
        val supplierAddress = company?.address.orEmpty()

        val billList = JSONArray()
        entries.forEach { (txn, eway, lines) ->
            val party = partiesById[txn.partyId]
            val itemList = JSONArray()
            lines.filter { !it.isDeleted }.forEachIndexed { idx, ln ->
                val halfRate = if (ln.igstPaise == 0L) (ln.taxRateBps / 200.0) else 0.0
                val igstRate = if (ln.igstPaise > 0L) (ln.taxRateBps / 100.0) else 0.0
                itemList.put(
                    JSONObject().apply {
                        put("itemNo", idx + 1)
                        put("productName", ln.itemName.take(100))
                        put("hsnCode", ln.hsnSacCode.filter { it.isDigit() }.toIntOrNull() ?: 0)
                        put("quantity", ln.qty.coerceAtLeast(1L))
                        put("qtyUnit", ln.unit.ifBlank { "NOS" }.uppercase().take(3))
                        put("taxableAmount", paiseToRupeesNum(ln.taxablePaise))
                        put("sgstRate", halfRate)
                        put("cgstRate", halfRate)
                        put("igstRate", igstRate)
                        put("cessRate", ln.cessBps / 100.0)
                    }
                )
            }
            val toState = eway.toStateCode.ifBlank { txn.placeOfSupplyStateCode }.toIntOrNull() ?: supState
            billList.put(
                JSONObject().apply {
                    put("userGstin", supGstin)
                    put("supplyType", eway.supplyType.ifBlank { "O" })
                    put("subSupplyType", eway.subSupplyType.toIntOrNull() ?: 1)
                    put("docType", if (txn.docType == SalesDocTypes.DELIVERY_CHALLAN) "CHL" else "INV")
                    put("docNo", txn.docNumber.take(16))
                    put("docDate", irpDateFmt.format(Date(txn.txnDate)))
                    put("fromGstin", supGstin)
                    put("fromTrdName", company?.businessName.orEmpty())
                    put("fromAddr1", supplierAddress)
                    put("fromPlace", eway.fromPlace.ifBlank { setting.stateName })
                    put("fromPincode", eway.fromPincode.toIntOrNull() ?: extractPincode(supplierAddress))
                    put("fromStateCode", eway.fromStateCode.toIntOrNull() ?: supState)
                    put("actualFromStateCode", eway.fromStateCode.toIntOrNull() ?: supState)
                    put("toGstin", txn.partyGstin.trim().uppercase().ifBlank { "URP" })
                    put("toTrdName", txn.partyName)
                    put("toAddr1", txn.placeOfSupplyStateName.ifBlank { party?.stateName.orEmpty() })
                    put("toPlace", eway.toPlace.ifBlank { txn.placeOfSupplyStateName })
                    put("toPincode", eway.toPincode.toIntOrNull() ?: extractPincode(party?.notes.orEmpty()))
                    put("toStateCode", toState)
                    put("actualToStateCode", toState)
                    put("totalValue", paiseToRupeesNum(txn.taxableSubtotalPaise))
                    put("cgstValue", paiseToRupeesNum(txn.cgstTotalPaise))
                    put("sgstValue", paiseToRupeesNum(txn.sgstTotalPaise))
                    put("igstValue", paiseToRupeesNum(txn.igstTotalPaise))
                    put("cessValue", paiseToRupeesNum(txn.cessTotalPaise))
                    put("totInvValue", paiseToRupeesNum(txn.grandTotalPaise))
                    put("transMode", Step7A2Constants.transportModeCode(eway.transportMode).toInt())
                    put("transDistance", eway.distanceKm.coerceAtLeast(1))
                    put("transporterName", eway.transporterName)
                    put("transporterId", eway.transporterId)
                    put("vehicleNo", eway.vehicleNo.uppercase())
                    put("vehicleType", "R")
                    put("itemList", itemList)
                }
            )
        }

        val root = JSONObject().apply {
            put("version", schemaConfig.version)
            put("_offline_note", "Prepared offline by Vanijya. Upload manually on NIC E-Way Bill portal.")
            put("billLists", billList)
        }

        val dir = File(context.cacheDir, "gst_exports/eway").apply { mkdirs() }
        val safeRange = rangeTag.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "EWayBill_${safeRange}_${fileDateFmt.format(Date())}.json")
        val text = root.toString(2)
        file.writeText(text, Charsets.UTF_8)
        return GstJsonExportResult(
            file = file,
            fileName = file.name,
            jsonText = text,
            schemaVersion = schemaConfig.version,
            recordCount = entries.size
        )
    }
}

// ============================================================================
// 6 NEW STEP 7A-2 REPORT GENERATORS (SHARED VanijyaReportPdfEngine & EXCEL/CSV)
// ============================================================================

object Step7A2GstReportPdfGenerators {

    private val dtFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
    private fun fDate(ms: Long): String = if (ms > 0L) dtFmt.format(Date(ms)) else "—"
    private fun fMoney(paise: Long): String = Money(paise).formatIndian()
    private fun toRupees(paise: Long): Double = paise / 100.0

    private fun dataRow(values: List<String>, bold: Boolean = false, exportVals: List<Any?> = values): ReportDataRow =
        ReportDataRow(
            cells = values.mapIndexed { idx, v -> PdfTableCell(v, bold = bold || idx == 0) },
            exportValues = exportVals
        )

    // 1. Filing Status Report
    fun buildFilingStatusReportSpec(
        items: List<EnhancedGstFilingItem>,
        periodLabel: String,
        filterSummary: String = ""
    ): ReportPdfDocumentSpec {
        val filed = items.count { it.status == "FILED" }
        val overdue = items.count { it.status == "OVERDUE" }
        val dueSoon = items.count { it.status == "DUE_SOON" }
        val changed = items.count { it.changedAfterFiling }

        val rows = items.map { item ->
            val netCash = item.snapshot?.netCashPayablePaise ?: 0L
            val statusStr = if (item.changedAfterFiling) "${item.statusLabel} (Changed!)" else item.statusLabel
            dataRow(
                values = listOf(
                    item.periodLabel,
                    item.returnType,
                    fDate(item.dueDateMs),
                    statusStr,
                    item.arn.ifBlank { "—" },
                    fDate(item.filedDateMs),
                    fMoney(netCash)
                ),
                exportVals = listOf(
                    item.periodLabel,
                    item.returnType,
                    fDate(item.dueDateMs),
                    statusStr,
                    item.arn.ifBlank { "—" },
                    fDate(item.filedDateMs),
                    toRupees(netCash)
                )
            )
        }
        return ReportPdfDocumentSpec(
            reportId = "gst_filing_status",
            title = "GST Filing Status Report",
            periodLabel = periodLabel,
            filtersApplied = filterSummary.ifBlank { Step7A2Constants.DISCLAIMER_DUE_DATES },
            kpiBoxes = listOf(
                ReportKpiBox("Total Returns", items.size.toString()),
                ReportKpiBox("Filed", filed.toString()),
                ReportKpiBox("Due Soon / Overdue", "$dueSoon / $overdue"),
                ReportKpiBox("Changed After Filing", changed.toString())
            ),
            columns = listOf(
                PdfTableColumn("Period", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Return", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Due Date", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Status", 17f, PdfCellAlign.LEFT),
                PdfTableColumn("ARN", 19f, PdfCellAlign.LEFT),
                PdfTableColumn("Filed Date", 12f, PdfCellAlign.LEFT),
                PdfTableColumn("Net Cash", 12f, PdfCellAlign.RIGHT)
            ),
            rows = rows,
            notesFooter = Step7A2Constants.DISCLAIMER_DUE_DATES
        )
    }

    // 2. E-invoice Register
    fun buildEinvoiceRegisterSpec(
        txns: List<TxnEntity>,
        einvoiceMap: Map<String, EinvoiceInfoEntity>,
        periodLabel: String,
        filterSummary: String = ""
    ): ReportPdfDocumentSpec {
        val irnAdded = txns.count { einvoiceMap[it.id]?.irn?.isNotBlank() == true }
        val jsonExp = txns.count { einvoiceMap[it.id]?.status == Step7A2Constants.EINVOICE_JSON_EXPORTED && einvoiceMap[it.id]?.irn.isNullOrBlank() }
        val pending = txns.size - irnAdded - jsonExp
        val grandTotal = txns.sumOf { it.grandTotalPaise }

        val rows = txns.map { t ->
            val info = einvoiceMap[t.id]
            val status = Step7A2Constants.einvoiceStatusLabel(
                when {
                    info?.irn?.isNotBlank() == true -> Step7A2Constants.EINVOICE_IRN_ADDED
                    info?.status == Step7A2Constants.EINVOICE_JSON_EXPORTED -> Step7A2Constants.EINVOICE_JSON_EXPORTED
                    else -> Step7A2Constants.EINVOICE_NOT_GENERATED
                }
            )
            val shortIrn = info?.irn?.take(16)?.let { if (info.irn.length > 16) "$it…" else it } ?: "—"
            val ackNo = info?.ackNo?.ifBlank { "—" } ?: "—"
            val ackDt = fDate(info?.ackDateMs ?: 0L)
            dataRow(
                values = listOf(t.docNumber, fDate(t.txnDate), t.partyName, t.partyGstin.ifBlank { "URP" }, status, shortIrn, ackNo, ackDt, fMoney(t.grandTotalPaise)),
                exportVals = listOf(t.docNumber, fDate(t.txnDate), t.partyName, t.partyGstin.ifBlank { "URP" }, status, info?.irn.orEmpty(), ackNo, ackDt, toRupees(t.grandTotalPaise))
            )
        }
        return ReportPdfDocumentSpec(
            reportId = "gst_einvoice_register",
            title = "E-Invoice Register",
            periodLabel = periodLabel,
            filtersApplied = filterSummary.ifBlank { "Offline IRP JSON & IRN tracking register" },
            kpiBoxes = listOf(
                ReportKpiBox("Eligible Docs", txns.size.toString()),
                ReportKpiBox("IRN Added", irnAdded.toString()),
                ReportKpiBox("JSON Exported", jsonExp.toString()),
                ReportKpiBox("Not Generated", pending.toString())
            ),
            columns = listOf(
                PdfTableColumn("Invoice No", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Date", 10f, PdfCellAlign.LEFT),
                PdfTableColumn("Party", 15f, PdfCellAlign.LEFT),
                PdfTableColumn("GSTIN", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Status", 10f, PdfCellAlign.LEFT),
                PdfTableColumn("IRN (Short)", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Ack No", 9f, PdfCellAlign.LEFT),
                PdfTableColumn("Ack Date", 9f, PdfCellAlign.LEFT),
                PdfTableColumn("Total", 10f, PdfCellAlign.RIGHT)
            ),
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true), PdfTableCell(""), PdfTableCell("${txns.size} docs"),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fMoney(grandTotal), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "", "${txns.size} docs", "", "", "", "", "", toRupees(grandTotal)),
            forceLandscape = true
        )
    }

    // 3. E-way Bill Register
    fun buildEwayRegisterSpec(
        txns: List<TxnEntity>,
        ewayMap: Map<String, EwayInfoEntity>,
        thresholdPaise: Long,
        periodLabel: String,
        filterSummary: String = ""
    ): ReportPdfDocumentSpec {
        val withEwb = txns.count { ewayMap[it.id]?.ewayBillNo?.isNotBlank() == true }
        val missingOverThreshold = txns.count { it.grandTotalPaise > thresholdPaise && ewayMap[it.id]?.ewayBillNo.isNullOrBlank() }
        val grandTotal = txns.sumOf { it.grandTotalPaise }

        val rows = txns.map { t ->
            val ew = ewayMap[t.id]
            val ewbStr = ew?.ewayBillNo?.ifBlank { if (t.grandTotalPaise > thresholdPaise) "MISSING!" else "—" }
                ?: if (t.grandTotalPaise > thresholdPaise) "MISSING!" else "—"
            val distStr = if ((ew?.distanceKm ?: 0) > 0) "${ew?.distanceKm} km" else "—"
            dataRow(
                values = listOf(
                    t.docNumber, fDate(t.txnDate), t.partyName, ewbStr, fDate(ew?.validUntilMs ?: 0L),
                    ew?.vehicleNo?.ifBlank { "—" } ?: "—", ew?.transportMode ?: "—", distStr, fMoney(t.grandTotalPaise)
                ),
                exportVals = listOf(
                    t.docNumber, fDate(t.txnDate), t.partyName, ewbStr, fDate(ew?.validUntilMs ?: 0L),
                    ew?.vehicleNo?.ifBlank { "—" } ?: "—", ew?.transportMode ?: "—", distStr, toRupees(t.grandTotalPaise)
                )
            )
        }
        return ReportPdfDocumentSpec(
            reportId = "gst_eway_register",
            title = "E-Way Bill Register",
            periodLabel = periodLabel,
            filtersApplied = filterSummary.ifBlank { "Threshold: ${fMoney(thresholdPaise)}" },
            kpiBoxes = listOf(
                ReportKpiBox("Documents", txns.size.toString()),
                ReportKpiBox("EWB Recorded", withEwb.toString()),
                ReportKpiBox("Missing (> Threshold)", missingOverThreshold.toString()),
                ReportKpiBox("Total Value", fMoney(grandTotal))
            ),
            columns = listOf(
                PdfTableColumn("Doc No", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Date", 10f, PdfCellAlign.LEFT),
                PdfTableColumn("Party", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("E-Way Bill No", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Valid Until", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Vehicle", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Mode", 8f, PdfCellAlign.LEFT),
                PdfTableColumn("Dist", 8f, PdfCellAlign.RIGHT),
                PdfTableColumn("Value", 11f, PdfCellAlign.RIGHT)
            ),
            rows = rows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true), PdfTableCell(""), PdfTableCell("${txns.size} docs"),
                PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fMoney(grandTotal), bold = true)
            ),
            footerExportValues = listOf("TOTAL", "", "${txns.size} docs", "", "", "", "", "", toRupees(grandTotal)),
            forceLandscape = true
        )
    }

    // 4. GSTR-2B Reconciliation Report
    fun buildGstr2bReconciliationSpec(
        importEntity: Gstr2bImportEntity?,
        rows: List<Gstr2bRowEntity>,
        periodLabel: String,
        filterSummary: String = ""
    ): ReportPdfDocumentSpec {
        val portalItc = rows.filter { it.matchStatus != Step7A2Constants.MATCH_BOOKS_ONLY && it.itcAvailableFlag != "N" }.sumOf { it.portalTaxTotalPaise }
        val booksItc = rows.filter { it.matchStatus != Step7A2Constants.MATCH_PORTAL_ONLY && it.itcEligible }.sumOf { it.booksTaxTotalPaise }
        val diff = portalItc - booksItc

        val tableRows = rows.map { r ->
            val stLabel = r.matchStatus.replace("_", " ")
            val itcLabel = if (r.itcEligible) "Eligible" else "Ineligible"
            dataRow(
                values = listOf(
                    r.supplierName.ifBlank { r.supplierGstin }, r.supplierGstin.ifBlank { "—" },
                    r.invoiceNumber, fDate(r.invoiceDateMs), stLabel,
                    fMoney(r.portalTaxTotalPaise), fMoney(r.booksTaxTotalPaise), fMoney(r.taxDiffPaise), itcLabel
                ),
                exportVals = listOf(
                    r.supplierName.ifBlank { r.supplierGstin }, r.supplierGstin.ifBlank { "—" },
                    r.invoiceNumber, fDate(r.invoiceDateMs), stLabel,
                    toRupees(r.portalTaxTotalPaise), toRupees(r.booksTaxTotalPaise), toRupees(r.taxDiffPaise), itcLabel
                )
            )
        }
        return ReportPdfDocumentSpec(
            reportId = "gst_gstr2b_reconciliation",
            title = "GSTR-2B ITC Reconciliation",
            periodLabel = periodLabel,
            filtersApplied = filterSummary.ifBlank { importEntity?.fileName?.let { "File: $it" } ?: "Offline 2B vs Purchase Books" },
            kpiBoxes = listOf(
                ReportKpiBox("Portal ITC (2B)", fMoney(portalItc)),
                ReportKpiBox("Books ITC", fMoney(booksItc)),
                ReportKpiBox("Variance (2B - Books)", fMoney(diff)),
                ReportKpiBox("Matched / Mismatch", "${rows.count { it.matchStatus == Step7A2Constants.MATCH_MATCHED }} / ${rows.count { it.matchStatus == Step7A2Constants.MATCH_MISMATCH }}")
            ),
            columns = listOf(
                PdfTableColumn("Supplier", 15f, PdfCellAlign.LEFT),
                PdfTableColumn("GSTIN", 13f, PdfCellAlign.LEFT),
                PdfTableColumn("Invoice No", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Date", 9f, PdfCellAlign.LEFT),
                PdfTableColumn("Status", 11f, PdfCellAlign.LEFT),
                PdfTableColumn("Portal Tax", 11f, PdfCellAlign.RIGHT),
                PdfTableColumn("Books Tax", 11f, PdfCellAlign.RIGHT),
                PdfTableColumn("Diff", 10f, PdfCellAlign.RIGHT),
                PdfTableColumn("ITC", 9f, PdfCellAlign.LEFT)
            ),
            rows = tableRows,
            footerTotalsRow = listOf(
                PdfTableCell("TOTAL", bold = true), PdfTableCell(""), PdfTableCell("${rows.size} rows"),
                PdfTableCell(""), PdfTableCell(""),
                PdfTableCell(fMoney(portalItc), bold = true), PdfTableCell(fMoney(booksItc), bold = true),
                PdfTableCell(fMoney(diff), bold = true), PdfTableCell("")
            ),
            footerExportValues = listOf("TOTAL", "", "${rows.size} rows", "", "", toRupees(portalItc), toRupees(booksItc), toRupees(diff), ""),
            forceLandscape = true
        )
    }

    // 5. GSTR-9 Helper Report
    fun buildGstr9HelperSpec(
        report: Gstr9HelperReport,
        filterSummary: String = ""
    ): ReportPdfDocumentSpec {
        val rows = buildList<ReportDataRow> {
            add(dataRow(listOf("PART II", "Table 4 & 5 — Outward Supplies", "", "", "", "", ""), bold = true))
            (report.table4OutwardTaxable + report.table5OutwardExempt).forEach { r ->
                add(
                    dataRow(
                        listOf(r.tableNo, r.description, fMoney(r.taxablePaise), fMoney(r.igstPaise), fMoney(r.cgstPaise), fMoney(r.sgstPaise), fMoney(r.cessPaise)),
                        exportVals = listOf(r.tableNo, r.description, toRupees(r.taxablePaise), toRupees(r.igstPaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise), toRupees(r.cessPaise))
                    )
                )
            }
            add(dataRow(listOf("PART III", "Table 6 & 7 — Input Tax Credit (ITC)", "", "", "", "", ""), bold = true))
            (report.table6ItcAvailed + report.table7ItcReversed).forEach { r ->
                add(
                    dataRow(
                        listOf(r.tableNo, r.description, "—", fMoney(r.igstPaise), fMoney(r.cgstPaise), fMoney(r.sgstPaise), fMoney(r.cessPaise)),
                        exportVals = listOf(r.tableNo, r.description, 0.0, toRupees(r.igstPaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise), toRupees(r.cessPaise))
                    )
                )
            }
            add(dataRow(listOf("PART IV", "Table 9 — Tax Payable & Paid", "", "", "", "", ""), bold = true))
            report.table9TaxPaid.forEach { r ->
                add(
                    dataRow(
                        listOf(r.tableNo, r.description, fMoney(r.taxablePaise), fMoney(r.igstPaise), fMoney(r.cgstPaise), fMoney(r.sgstPaise), fMoney(r.cessPaise)),
                        exportVals = listOf(r.tableNo, r.description, toRupees(r.taxablePaise), toRupees(r.igstPaise), toRupees(r.cgstPaise), toRupees(r.sgstPaise), toRupees(r.cessPaise))
                    )
                )
            }
            add(dataRow(listOf("CHECK", "Snapshot Difference Check (Books vs Filed Snapshots)", "", "", "", "", ""), bold = true))
            report.snapshotComparisonRows.forEach { d ->
                add(
                    dataRow(
                        listOf("DIFF", d.metricLabel, fMoney(d.booksAnnualPaise), fMoney(d.snapshotsSumPaise), fMoney(d.diffPaise), if (d.isMatched) "Matched" else "Diff!", ""),
                        exportVals = listOf("DIFF", d.metricLabel, toRupees(d.booksAnnualPaise), toRupees(d.snapshotsSumPaise), toRupees(d.diffPaise), if (d.isMatched) "Matched" else "Diff!", "")
                    )
                )
            }
        }
        return ReportPdfDocumentSpec(
            reportId = "gst_gstr9_helper",
            title = "GSTR-9 Annual Data Helper (CA Working)",
            periodLabel = report.fyLabel,
            filtersApplied = filterSummary.ifBlank { Step7A2Constants.DISCLAIMER_GSTR9 },
            kpiBoxes = listOf(
                ReportKpiBox("Outward Taxable", fMoney(report.totalOutwardTaxablePaise)),
                ReportKpiBox("Output Tax", fMoney(report.totalOutputTaxPaise)),
                ReportKpiBox("ITC Availed", fMoney(report.totalItcAvailedPaise)),
                ReportKpiBox("Net Cash Paid", fMoney(report.netTaxPaidCashPaise))
            ),
            columns = listOf(
                PdfTableColumn("Table", 9f, PdfCellAlign.LEFT),
                PdfTableColumn("Particulars", 31f, PdfCellAlign.LEFT),
                PdfTableColumn("Taxable / Books", 14f, PdfCellAlign.RIGHT),
                PdfTableColumn("IGST / Snap", 12f, PdfCellAlign.RIGHT),
                PdfTableColumn("CGST / Diff", 12f, PdfCellAlign.RIGHT),
                PdfTableColumn("SGST / Status", 12f, PdfCellAlign.RIGHT),
                PdfTableColumn("Cess", 10f, PdfCellAlign.RIGHT)
            ),
            rows = rows,
            notesFooter = Step7A2Constants.DISCLAIMER_GSTR9,
            forceLandscape = true
        )
    }

    // 6. Changes After Filing Report
    fun buildChangesAfterFilingSpec(
        diffs: List<PostFilingDiffReport>,
        periodLabel: String
    ): ReportPdfDocumentSpec {
        val changedOnly = diffs.filter { it.hasChanges }
        val rows = mutableListOf<ReportDataRow>()
        changedOnly.forEach { d ->
            rows += dataRow(
                values = listOf(
                    "${d.snapshot.returnType} (${d.snapshot.periodLabel})",
                    "ARN: ${d.snapshot.arn.ifBlank { "—" }}",
                    "Period Summary",
                    fMoney(d.snapshotTaxablePaise),
                    fMoney(d.currentTaxablePaise),
                    fMoney(d.taxableDiffPaise),
                    fMoney(d.outputTaxDiffPaise)
                ),
                bold = true,
                exportVals = listOf(
                    "${d.snapshot.returnType} (${d.snapshot.periodLabel})",
                    "ARN: ${d.snapshot.arn.ifBlank { "—" }}",
                    "Period Summary",
                    toRupees(d.snapshotTaxablePaise),
                    toRupees(d.currentTaxablePaise),
                    toRupees(d.taxableDiffPaise),
                    toRupees(d.outputTaxDiffPaise)
                )
            )
            d.changedDocs.forEach { ch ->
                rows += dataRow(
                    values = listOf(
                        d.snapshot.periodLabel,
                        ch.docNumber,
                        ch.changeType.label,
                        fMoney(ch.snapshotAmountPaise),
                        fMoney(ch.currentAmountPaise),
                        fMoney(ch.currentAmountPaise - ch.snapshotAmountPaise),
                        ch.detail
                    ),
                    exportVals = listOf(
                        d.snapshot.periodLabel,
                        ch.docNumber,
                        ch.changeType.label,
                        toRupees(ch.snapshotAmountPaise),
                        toRupees(ch.currentAmountPaise),
                        toRupees(ch.currentAmountPaise - ch.snapshotAmountPaise),
                        ch.detail
                    )
                )
            }
        }
        return ReportPdfDocumentSpec(
            reportId = "gst_changes_after_filing",
            title = "Changes After Filing Audit Report",
            periodLabel = periodLabel,
            filtersApplied = "Frozen filed snapshots vs current live books",
            kpiBoxes = listOf(
                ReportKpiBox("Filed Periods Checked", diffs.size.toString()),
                ReportKpiBox("Periods Changed", changedOnly.size.toString()),
                ReportKpiBox("Affected Docs", changedOnly.sumOf { it.changedDocs.size }.toString()),
                ReportKpiBox("Net Tax Variance", fMoney(changedOnly.sumOf { it.outputTaxDiffPaise }))
            ),
            columns = listOf(
                PdfTableColumn("Return / Period", 16f, PdfCellAlign.LEFT),
                PdfTableColumn("Document / ARN", 14f, PdfCellAlign.LEFT),
                PdfTableColumn("Change Type", 15f, PdfCellAlign.LEFT),
                PdfTableColumn("At Filing", 13f, PdfCellAlign.RIGHT),
                PdfTableColumn("Current", 13f, PdfCellAlign.RIGHT),
                PdfTableColumn("Variance", 13f, PdfCellAlign.RIGHT),
                PdfTableColumn("Tax Diff / Detail", 16f, PdfCellAlign.LEFT)
            ),
            rows = rows,
            forceLandscape = true
        )
    }
}
