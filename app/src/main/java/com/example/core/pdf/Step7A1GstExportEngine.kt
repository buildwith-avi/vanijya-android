package com.example.core.pdf

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.core.model.GstExportSchemaConfig
import com.example.core.model.Gstr1Report
import com.example.core.model.Gstr3bReport
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 100% Offline GST Portal JSON Exporter (GSTR-1 & GSTR-3B) + SAF Save & FileProvider Share helper.
 *
 * - Never makes any network call or touches any external API.
 * - Field mapping & schema versions come from [GstExportSchemaConfig].
 * - Amounts are converted from integer paise to 2-decimal rupee numbers only at final JSON serialization.
 */
object Step7A1GstExportEngine {

    private val portalDateFmt = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH)

    private fun formatPortalDate(ms: Long): String =
        if (ms > 0L) portalDateFmt.format(Date(ms)) else ""

    private fun paiseToRupees2(paise: Long): Double {
        // Exact 2-decimal conversion from integer paise
        return paise / 100.0
    }

    private fun bpsToRatePercent(bps: Int): Double = bps / 100.0

    fun buildGstr1Json(
        report: Gstr1Report,
        config: GstExportSchemaConfig = GstExportSchemaConfig.fromSetting(report.setting)
    ): JSONObject {
        val root = JSONObject()
        root.put(config.gstinKey, report.setting.gstin.trim().uppercase())
        root.put(config.fpKey, report.period.fpCode)
        root.put(config.versionKey, config.gstr1SchemaVersion)
        root.put("hash", "hash")
        root.put(
            "_meta",
            JSONObject().apply {
                put("period_key", report.period.periodKey)
                put("period_label", report.period.label)
                put("fy", report.period.fyLabel)
                put("schema_version", config.gstr1SchemaVersion)
                put("generated_offline", true)
                put("note", config.disclaimerNote)
            }
        )

        // Table 4: B2B grouped by customer GSTIN (ctin)
        val b2bArray = JSONArray()
        report.table4B2bGroups.forEach { group ->
            val invArray = JSONArray()
            group.invoices.groupBy { it.txnId }.values.forEach { invRateRows ->
                val head = invRateRows.first()
                val itms = JSONArray()
                invRateRows.forEachIndexed { idx, row ->
                    val det = JSONObject().apply {
                        put("rt", bpsToRatePercent(row.taxRateBps))
                        put("txval", paiseToRupees2(row.taxablePaise))
                        if (row.igstPaise > 0L) put("iamt", paiseToRupees2(row.igstPaise))
                        if (row.cgstPaise > 0L) put("camt", paiseToRupees2(row.cgstPaise))
                        if (row.sgstPaise > 0L) put("samt", paiseToRupees2(row.sgstPaise))
                        if (row.cessPaise > 0L) put("csamt", paiseToRupees2(row.cessPaise))
                    }
                    itms.put(
                        JSONObject().apply {
                            put("num", (idx + 1) * 100)
                            put("itm_det", det)
                        }
                    )
                }
                invArray.put(
                    JSONObject().apply {
                        put("inum", head.invoiceNo)
                        put("idt", formatPortalDate(head.invoiceDateMs))
                        put("val", paiseToRupees2(head.invoiceValuePaise))
                        put("pos", head.posStateCode)
                        put("rchrg", if (head.isReverseCharge) "Y" else "N")
                        put("inv_typ", "R")
                        put("itms", itms)
                    }
                )
            }
            b2bArray.put(
                JSONObject().apply {
                    put("ctin", group.customerGstin)
                    put("inv", invArray)
                }
            )
        }
        root.put(config.b2bKey, b2bArray)

        // Table 5: B2CL grouped by POS
        val b2clArray = JSONArray()
        report.table5B2clRows.groupBy { it.posStateCode }.forEach { (pos, posRows) ->
            val invArr = JSONArray()
            posRows.groupBy { it.txnId }.values.forEach { invRateRows ->
                val head = invRateRows.first()
                val itms = JSONArray()
                invRateRows.forEachIndexed { idx, row ->
                    itms.put(
                        JSONObject().apply {
                            put("num", (idx + 1) * 100)
                            put(
                                "itm_det",
                                JSONObject().apply {
                                    put("rt", bpsToRatePercent(row.taxRateBps))
                                    put("txval", paiseToRupees2(row.taxablePaise))
                                    put("iamt", paiseToRupees2(row.igstPaise))
                                    put("csamt", paiseToRupees2(row.cessPaise))
                                }
                            )
                        }
                    )
                }
                invArr.put(
                    JSONObject().apply {
                        put("inum", head.invoiceNo)
                        put("idt", formatPortalDate(head.invoiceDateMs))
                        put("val", paiseToRupees2(head.invoiceValuePaise))
                        put("itms", itms)
                    }
                )
            }
            b2clArray.put(
                JSONObject().apply {
                    put("pos", pos)
                    put("inv", invArr)
                }
            )
        }
        root.put(config.b2clKey, b2clArray)

        // Table 6: Exports & SEZ grouped by export type
        val expArray = JSONArray()
        report.table6ExportRows.groupBy { it.exportType }.forEach { (expTyp, rows) ->
            val invArr = JSONArray()
            rows.groupBy { it.txnId }.values.forEach { invRows ->
                val head = invRows.first()
                val itms = JSONArray()
                invRows.forEach { r ->
                    itms.put(
                        JSONObject().apply {
                            put("rt", bpsToRatePercent(r.taxRateBps))
                            put("txval", paiseToRupees2(r.taxablePaise))
                            put("iamt", paiseToRupees2(r.igstPaise))
                            put("csamt", paiseToRupees2(r.cessPaise))
                        }
                    )
                }
                invArr.put(
                    JSONObject().apply {
                        put("inum", head.invoiceNo)
                        put("idt", formatPortalDate(head.invoiceDateMs))
                        put("val", paiseToRupees2(head.invoiceValuePaise))
                        if (head.shippingBillNo.isNotBlank()) put("sbnum", head.shippingBillNo)
                        if (head.shippingBillDateMs > 0L) put("sbdt", formatPortalDate(head.shippingBillDateMs))
                        put("itms", itms)
                    }
                )
            }
            expArray.put(
                JSONObject().apply {
                    put("exp_typ", expTyp)
                    put("inv", invArr)
                }
            )
        }
        root.put(config.expKey, expArray)

        // Table 7: B2CS
        val b2csArray = JSONArray()
        report.table7B2csRows.forEach { row ->
            b2csArray.put(
                JSONObject().apply {
                    put("sply_ty", row.supplyType)
                    put("pos", row.posStateCode)
                    put("typ", "OE")
                    put("rt", bpsToRatePercent(row.taxRateBps))
                    put("txval", paiseToRupees2(row.taxablePaise))
                    if (row.supplyType == "INTER") {
                        put("iamt", paiseToRupees2(row.igstPaise))
                    } else {
                        put("camt", paiseToRupees2(row.cgstPaise))
                        put("samt", paiseToRupees2(row.sgstPaise))
                    }
                    put("csamt", paiseToRupees2(row.cessPaise))
                }
            )
        }
        root.put(config.b2csKey, b2csArray)

        // Table 8: Nil / Exempt / Non-GST
        val nilInvArray = JSONArray()
        val splyCodeMap = mapOf(
            "INTER_REG" to "INTRB2B",
            "INTRA_REG" to "INTRAB2B",
            "INTER_UNREG" to "INTRB2C",
            "INTRA_UNREG" to "INTRAB2C"
        )
        report.table8NilExemptRows.forEach { row ->
            nilInvArray.put(
                JSONObject().apply {
                    put("sply_ty", splyCodeMap[row.bucketCode] ?: row.bucketCode)
                    put("nil_amt", paiseToRupees2(row.nilRatedPaise))
                    put("expt_amt", paiseToRupees2(row.exemptPaise))
                    put("ngsup_amt", paiseToRupees2(row.nonGstPaise))
                }
            )
        }
        root.put(config.nilKey, JSONObject().put("inv", nilInvArray))

        // Table 9B: CDNR
        val cdnrArray = JSONArray()
        report.table9bCdnrRows.groupBy { it.partyGstin }.forEach { (ctin, rows) ->
            val ntArray = JSONArray()
            rows.groupBy { it.txnId }.values.forEach { noteRows ->
                val head = noteRows.first()
                val itms = JSONArray()
                noteRows.forEachIndexed { idx, r ->
                    itms.put(
                        JSONObject().apply {
                            put("num", (idx + 1) * 100)
                            put(
                                "itm_det",
                                JSONObject().apply {
                                    put("rt", bpsToRatePercent(r.taxRateBps))
                                    put("txval", paiseToRupees2(r.taxablePaise))
                                    if (r.igstPaise > 0L) put("iamt", paiseToRupees2(r.igstPaise))
                                    if (r.cgstPaise > 0L) put("camt", paiseToRupees2(r.cgstPaise))
                                    if (r.sgstPaise > 0L) put("samt", paiseToRupees2(r.sgstPaise))
                                    if (r.cessPaise > 0L) put("csamt", paiseToRupees2(r.cessPaise))
                                }
                            )
                        }
                    )
                }
                ntArray.put(
                    JSONObject().apply {
                        put("nt_num", head.noteNumber)
                        put("nt_dt", formatPortalDate(head.noteDateMs))
                        put("ntty", head.noteType)
                        put("pos", head.posStateCode)
                        put("rchrg", if (head.isReverseCharge) "Y" else "N")
                        put("inv_typ", "R")
                        put("val", paiseToRupees2(head.noteValuePaise))
                        if (head.originalInvoiceNo.isNotBlank()) put("inum", head.originalInvoiceNo)
                        if (head.originalInvoiceDateMs > 0L) put("idt", formatPortalDate(head.originalInvoiceDateMs))
                        put("itms", itms)
                    }
                )
            }
            cdnrArray.put(
                JSONObject().apply {
                    put("ctin", ctin)
                    put("nt", ntArray)
                }
            )
        }
        root.put(config.cdnrKey, cdnrArray)

        // Table 9B: CDNUR
        val cdnurArray = JSONArray()
        report.table9bCdnurRows.groupBy { it.txnId }.values.forEach { noteRows ->
            val head = noteRows.first()
            val itms = JSONArray()
            noteRows.forEachIndexed { idx, r ->
                itms.put(
                    JSONObject().apply {
                        put("num", (idx + 1) * 100)
                        put(
                            "itm_det",
                            JSONObject().apply {
                                put("rt", bpsToRatePercent(r.taxRateBps))
                                put("txval", paiseToRupees2(r.taxablePaise))
                                put("iamt", paiseToRupees2(r.igstPaise))
                                put("csamt", paiseToRupees2(r.cessPaise))
                            }
                        )
                    }
                )
            }
            cdnurArray.put(
                JSONObject().apply {
                    put("typ", "B2CL")
                    put("nt_num", head.noteNumber)
                    put("nt_dt", formatPortalDate(head.noteDateMs))
                    put("ntty", head.noteType)
                    put("pos", head.posStateCode)
                    put("val", paiseToRupees2(head.noteValuePaise))
                    if (head.originalInvoiceNo.isNotBlank()) put("inum", head.originalInvoiceNo)
                    if (head.originalInvoiceDateMs > 0L) put("idt", formatPortalDate(head.originalInvoiceDateMs))
                    put("itms", itms)
                }
            )
        }
        root.put(config.cdnurKey, cdnurArray)

        // Table 11: Advances Received (at) & Adjusted (txpd)
        val atArray = JSONArray()
        val txpdArray = JSONArray()
        report.table11AdvanceRows.filter { it.kind == "RECEIVED" }.forEach { adv ->
            atArray.put(
                JSONObject().apply {
                    put("pos", adv.posStateCode)
                    put("sply_ty", "INTRA")
                    put(
                        "itms",
                        JSONArray().put(
                            JSONObject().apply {
                                put("rt", bpsToRatePercent(adv.taxRateBps))
                                put("ad_amt", paiseToRupees2(adv.grossAdvancePaise))
                                put("camt", paiseToRupees2(adv.cgstPaise))
                                put("samt", paiseToRupees2(adv.sgstPaise))
                                put("csamt", paiseToRupees2(adv.cessPaise))
                            }
                        )
                    )
                }
            )
        }
        report.table11AdvanceRows.filter { it.kind == "ADJUSTED" }.forEach { adv ->
            txpdArray.put(
                JSONObject().apply {
                    put("pos", adv.posStateCode)
                    put("sply_ty", "INTRA")
                    put(
                        "itms",
                        JSONArray().put(
                            JSONObject().apply {
                                put("rt", bpsToRatePercent(adv.taxRateBps))
                                put("ad_amt", paiseToRupees2(adv.grossAdvancePaise))
                                put("camt", paiseToRupees2(adv.cgstPaise))
                                put("samt", paiseToRupees2(adv.sgstPaise))
                                put("csamt", paiseToRupees2(adv.cessPaise))
                            }
                        )
                    )
                }
            )
        }
        root.put(config.atKey, atArray)
        root.put(config.txpdKey, txpdArray)

        // Table 12: Separate HSN B2B & HSN B2C summaries
        fun buildHsnArray(rows: List<com.example.core.model.Gstr1HsnRow>): JSONArray {
            val arr = JSONArray()
            rows.forEachIndexed { idx, row ->
                arr.put(
                    JSONObject().apply {
                        put("num", idx + 1)
                        put("hsn_sc", row.hsnCode)
                        put("desc", row.description.take(30))
                        put("uqc", row.uqc)
                        put("qty", row.totalQty)
                        put("rt", bpsToRatePercent(row.taxRateBps))
                        put("txval", paiseToRupees2(row.taxablePaise))
                        put("iamt", paiseToRupees2(row.igstPaise))
                        put("camt", paiseToRupees2(row.cgstPaise))
                        put("samt", paiseToRupees2(row.sgstPaise))
                        put("csamt", paiseToRupees2(row.cessPaise))
                    }
                )
            }
            return arr
        }
        root.put(
            config.hsnKey,
            JSONObject().apply {
                put(config.hsnB2bKey, buildHsnArray(report.table12HsnB2bRows))
                put(config.hsnB2cKey, buildHsnArray(report.table12HsnB2cRows))
            }
        )

        // Table 13: Documents Issued
        val docDetArray = JSONArray()
        report.table13DocSeriesRows.groupBy { it.natureOfDocument }.entries.forEachIndexed { idx, (_, seriesList) ->
            val docsArr = JSONArray()
            seriesList.forEachIndexed { sIdx, s ->
                docsArr.put(
                    JSONObject().apply {
                        put("num", sIdx + 1)
                        put("from", s.firstDocNo)
                        put("to", s.lastDocNo)
                        put("totnum", s.totalIssued)
                        put("cancel", s.cancelledCount)
                        put("net_issue", s.netIssued)
                    }
                )
            }
            docDetArray.put(
                JSONObject().apply {
                    put("doc_num", idx + 1)
                    put("docs", docsArr)
                }
            )
        }
        root.put(config.docIssueKey, JSONObject().put("doc_det", docDetArray))

        return root
    }

    fun buildGstr3bJson(
        report: Gstr3bReport,
        config: GstExportSchemaConfig = GstExportSchemaConfig.fromSetting(report.setting)
    ): JSONObject {
        val root = JSONObject()
        root.put(config.gstinKey, report.setting.gstin.trim().uppercase())
        root.put("ret_period", report.period.fpCode)
        root.put(config.versionKey, config.gstr3bSchemaVersion)
        root.put(
            "_meta",
            JSONObject().apply {
                put("period_key", report.period.periodKey)
                put("period_label", report.period.label)
                put("fy", report.period.fyLabel)
                put("schema_version", config.gstr3bSchemaVersion)
                put("set_off_order", report.taxPayable.setOffOrderUsed)
                put("generated_offline", true)
                put("note", config.disclaimerNote)
            }
        )

        fun rowByCode(code: String) = report.table31Rows.firstOrNull { it.code == code }
        fun sectionObj(code: String): JSONObject {
            val r = rowByCode(code)
            return JSONObject().apply {
                put("txval", paiseToRupees2(r?.taxablePaise ?: 0L))
                put("iamt", paiseToRupees2(r?.igstPaise ?: 0L))
                put("camt", paiseToRupees2(r?.cgstPaise ?: 0L))
                put("samt", paiseToRupees2(r?.sgstPaise ?: 0L))
                put("csamt", paiseToRupees2(r?.cessPaise ?: 0L))
            }
        }
        root.put(
            "sup_details",
            JSONObject().apply {
                put("osup_det", sectionObj("3.1(a)"))
                put("osup_zero", sectionObj("3.1(b)"))
                put("osup_nil_exmp", sectionObj("3.1(c)"))
                put("isup_rev", sectionObj("3.1(d)"))
                put("osup_nongst", sectionObj("3.1(e)"))
            }
        )

        val unregArr = JSONArray()
        report.table32Rows.forEach { r ->
            unregArr.put(
                JSONObject().apply {
                    put("category", r.recipientCategory)
                    put("pos", r.posStateCode)
                    put("txval", paiseToRupees2(r.taxablePaise))
                    put("iamt", paiseToRupees2(r.igstPaise))
                }
            )
        }
        root.put("inter_sup", JSONObject().put("unreg_details", unregArr))

        val itcArr = JSONArray()
        report.table4ItcRows.forEach { r ->
            itcArr.put(
                JSONObject().apply {
                    put("ty", r.code)
                    put("desc", r.label)
                    put("iamt", paiseToRupees2(r.igstPaise))
                    put("camt", paiseToRupees2(r.cgstPaise))
                    put("samt", paiseToRupees2(r.sgstPaise))
                    put("csamt", paiseToRupees2(r.cessPaise))
                }
            )
        }
        root.put("itc_elg", JSONObject().put("itc_avl", itcArr))

        val inwardArr = JSONArray()
        report.table5ExemptInwardRows.forEach { r ->
            inwardArr.put(
                JSONObject().apply {
                    put("desc", r.label)
                    put("inter", paiseToRupees2(r.interStatePaise))
                    put("intra", paiseToRupees2(r.intraStatePaise))
                }
            )
        }
        root.put("inward_sup", JSONObject().put("isup_details", inwardArr))

        val payableArr = JSONArray()
        report.taxPayable.rows.forEach { r ->
            payableArr.put(
                JSONObject().apply {
                    put("head", r.head)
                    put("output_tax", paiseToRupees2(r.outputTaxPaise))
                    put("itc_used", paiseToRupees2(r.totalItcUtilizedPaise))
                    put("rcm_cash", paiseToRupees2(r.rcmCashTaxPaise))
                    put("net_cash_payable", paiseToRupees2(r.netCashPayablePaise))
                    put("carry_forward_itc", paiseToRupees2(r.carryForwardItcPaise))
                }
            )
        }
        root.put(
            "tax_payable",
            JSONObject().apply {
                put("heads", payableArr)
                put("total_net_cash_payable", paiseToRupees2(report.taxPayable.totalNetCashPayablePaise))
                put("total_carry_forward_itc", paiseToRupees2(report.taxPayable.totalCarryForwardItcPaise))
            }
        )

        return root
    }

    fun writeJsonFile(
        context: Context,
        fileName: String,
        json: JSONObject,
        outputFileOverride: File? = null
    ): File {
        val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = outputFileOverride ?: VanijyaPdfPrintAndShareHelper.resolveExportFile(context, safeName)
        outFile.parentFile?.mkdirs()
        outFile.writeText(json.toString(2), StandardCharsets.UTF_8)
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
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

    fun copyFileToSafUri(context: Context, sourceFile: File, targetUri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } != null
        }.getOrDefault(false)
    }
}
