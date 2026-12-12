package com.example.core.pdf

import android.graphics.Color
import com.example.core.model.SalesDocTypes

enum class PdfTemplate(val displayName: String, val shortLabel: String) {
    CLASSIC_GST("Classic GST", "Classic"),
    MODERN("Modern", "Modern"),
    MINIMAL("Minimal", "Minimal"),
    COMPACT_A5("Compact A5", "A5"),
    LETTERHEAD("Letterhead", "Letterhead"),
    THERMAL_80MM("Thermal 80 mm", "80mm"),
    THERMAL_58MM("Thermal 58 mm", "58mm"),
    QUOTATION_PROFORMA("Quotation / Proforma", "Quote")
}

enum class PdfAccentColor(val displayName: String, val colorInt: Int) {
    INDIGO("Indigo", Color.rgb(42, 47, 114)),
    EMERALD("Emerald", Color.rgb(15, 138, 95)),
    NAVY("Navy", Color.rgb(22, 58, 95)),
    MAROON("Maroon", Color.rgb(123, 30, 58)),
    TEAL("Teal", Color.rgb(15, 118, 110)),
    CHARCOAL("Charcoal", Color.rgb(47, 53, 66))
}

enum class PdfPaperSize(val displayName: String, val widthPt: Int, val heightPt: Int, val defaultMarginPt: Float) {
    A4("A4", 595, 842, VanijyaPdfConstants.MARGIN_PT),
    A5("A5", 420, 595, 22f),
    LETTER("Letter", 612, 792, VanijyaPdfConstants.MARGIN_PT)
}

enum class PdfFontSize(val displayName: String, val scale: Float) {
    SMALL("Small", 0.88f),
    NORMAL("Normal", 1.0f),
    LARGE("Large", 1.12f)
}

enum class PdfLabelLanguage(val displayName: String) {
    ENGLISH("English"),
    HINDI("हिन्दी (Hindi)"),
    BENGALI("বাংলা (Bengali)")
}

enum class PdfShareMode(val displayName: String) {
    PDF("PDF file"),
    IMAGE("Image (PNG)")
}

enum class PdfCopyType(
    val displayName: String,
    val englishHeader: String,
    val hindiHeader: String,
    val bengaliHeader: String
) {
    ORIGINAL(
        "Original",
        "Original for Recipient",
        "मूल प्रति (प्राप्तकर्ता हेतु)",
        "মূল কপি (প্রাপকের জন্য)"
    ),
    DUPLICATE(
        "Duplicate",
        "Duplicate for Transporter",
        "द्वितीय प्रति (परिवहन हेतु)",
        "দ্বিতীয় কপি (পরিবহনের জন্য)"
    ),
    TRIPLICATE(
        "Triplicate",
        "Triplicate for Supplier",
        "तृतीय प्रति (आपूर्तिकर्ता हेतु)",
        "তৃতীয় কপি (সরবরাহকারীর জন্য)"
    );

    fun headerFor(language: PdfLabelLanguage): String = when (language) {
        PdfLabelLanguage.HINDI -> hindiHeader
        PdfLabelLanguage.BENGALI -> bengaliHeader
        PdfLabelLanguage.ENGLISH -> englishHeader
    }
}

enum class PdfLogoSize(
    val displayName: String,
    val standardPt: Float,
    val compactPt: Float,
    val reportPt: Float
) {
    SMALL("Small", 32f, 24f, 28f),
    MEDIUM("Medium", 44f, 32f, 36f),
    LARGE("Large", 56f, 40f, 44f)
}

enum class PdfReportGroup(val key: String, val displayName: String) {
    SALES_BILLING("sales_billing", "Sales & Billing Reports"),
    FINANCIAL_ACCOUNTING("financial_accounting", "Financial & Ledger Statements"),
    STOCK_INVENTORY("stock_inventory", "Stock & Inventory Reports"),
    CASH_EXPENSE("cash_expense", "Cash & Expense Reports"),
    GST_TAX("gst_tax", "GST & Tax Reports"),
    STAFF_PAYROLL("staff_payroll", "Staff & Payroll Reports");

    companion object {
        fun resolveForReportId(reportId: String): PdfReportGroup {
            val id = reportId.lowercase()
            return when {
                id.contains("gst") || id.contains("hsn") || id.contains("itr") ||
                    id.contains("tax") || id.contains("tds") || id.contains("eway") ||
                    id.contains("einvoice") || id.contains("rcm") || id.contains("itc") -> GST_TAX
                id.contains("staff") || id.contains("payroll") || id.contains("attendance") ||
                    id.contains("salary") || id.contains("payslip") || id.contains("pf_") ||
                    id.contains("esi_") -> STAFF_PAYROLL
                id.contains("stock") || id.contains("item") || id.contains("inventory") ||
                    id.contains("batch") || id.contains("expiry") || id.contains("godown") ||
                    id.contains("low_stock") -> STOCK_INVENTORY
                id.contains("cash") || id.contains("expense") || id.contains("bank") ||
                    id.contains("cheque") || id.contains("daybook") -> CASH_EXPENSE
                id.contains("profit") || id.contains("balance_sheet") || id.contains("trial") ||
                    id.contains("ledger") || id.contains("statement") || id.contains("receivable") ||
                    id.contains("payable") || id.contains("aging") || id.contains("party") -> FINANCIAL_ACCOUNTING
                else -> SALES_BILLING
            }
        }
    }
}

data class PdfPrintSettings(
    val templateByDocType: Map<String, PdfTemplate> = defaultTemplateMap(),
    val accentColor: PdfAccentColor = PdfAccentColor.INDIGO,
    val accentColorByDocType: Map<String, PdfAccentColor> = emptyMap(),
    val blackAndWhitePrint: Boolean = false,
    val showHsnColumn: Boolean = true,
    val showDiscountColumn: Boolean = true,
    val showUnitColumn: Boolean = true,
    val showGstAmountColumn: Boolean = true,
    val showSerialOrBatch: Boolean = true,
    val showEinvoiceBlock: Boolean = true,
    val showLogo: Boolean = true,
    val showSignature: Boolean = true,
    val logoSize: PdfLogoSize = PdfLogoSize.MEDIUM,
    val showLogoByDocType: Map<String, Boolean> = emptyMap(),
    val showSignatureByDocType: Map<String, Boolean> = emptyMap(),
    val showLogoOnThermalReceipt: Boolean = false,
    val showSignatureByReportGroup: Map<String, Boolean> = emptyMap(),
    val showUpiQr: Boolean = true,
    val showBankDetails: Boolean = true,
    val hidePricesOnChallan: Boolean = false,
    val defaultTermsText: String = "1. Goods once sold will not be taken back or exchanged.\n2. Subject to local jurisdiction.",
    val termsByDocType: Map<String, String> = emptyMap(),
    val footerText: String = "Thank you for your business",
    val thankYouLine: String = "Thank you for your business",
    val showVanijyaFooter: Boolean = true,
    val copies: Set<PdfCopyType> = setOf(PdfCopyType.ORIGINAL),
    val paperSize: PdfPaperSize = PdfPaperSize.A4,
    val fontSize: PdfFontSize = PdfFontSize.NORMAL,
    val labelLanguage: PdfLabelLanguage = PdfLabelLanguage.ENGLISH,
    val letterheadTopMarginMm: Float = 38f,
    val letterheadBottomMarginMm: Float = 20f,
    val defaultShareMode: PdfShareMode = PdfShareMode.PDF,
    val thermalPrinterName: String = "",
    val thermalPrinterAddress: String = "",
    val thermalPaperWidthMm: Int = 80
) {
    fun templateFor(docType: String): PdfTemplate {
        return templateByDocType[docType] ?: defaultTemplateFor(docType)
    }

    fun accentColorFor(docType: String): PdfAccentColor {
        return accentColorByDocType[docType] ?: accentColor
    }

    fun effectiveAccentColorFor(docType: String): Int =
        if (blackAndWhitePrint) Color.rgb(20, 20, 20) else accentColorFor(docType).colorInt

    fun shouldShowLogoFor(docType: String): Boolean =
        showLogo && (showLogoByDocType[docType] ?: true)

    fun shouldShowSignatureFor(docType: String): Boolean =
        showSignature && (showSignatureByDocType[docType] ?: true)

    fun shouldShowSignatureForReportGroup(group: PdfReportGroup): Boolean =
        showSignature && (showSignatureByReportGroup[group.key] ?: false)

    fun shouldShowSignatureForReport(reportId: String): Boolean =
        shouldShowSignatureForReportGroup(PdfReportGroup.resolveForReportId(reportId))

    fun termsFor(docType: String): String {
        val custom = termsByDocType[docType]?.trim().orEmpty()
        return if (custom.isNotBlank()) custom else defaultTermsText
    }

    fun effectiveFooterLeftText(): String {
        val defaultText = "Thank you for your business"
        val ty = thankYouLine.trim()
        val ft = footerText.trim()
        return when {
            ty.isBlank() && ft.isBlank() -> defaultText
            ty.isBlank() -> ft
            ft.isBlank() -> ty
            ty.equals(ft, ignoreCase = true) -> ty
            ft.equals(defaultText, ignoreCase = true) -> ty
            ty.equals(defaultText, ignoreCase = true) -> ft
            else -> "$ty • $ft"
        }
    }

    fun letterheadTopMarginPt(): Float =
        letterheadTopMarginMm.coerceIn(10f, 90f) * MM_TO_PT

    fun letterheadBottomMarginPt(): Float =
        letterheadBottomMarginMm.coerceIn(8f, 70f) * MM_TO_PT

    fun effectiveCopies(): List<PdfCopyType> {
        val ordered = PdfCopyType.entries.filter { it in copies }
        return ordered.ifEmpty { listOf(PdfCopyType.ORIGINAL) }
    }

    fun effectiveAccentColor(): Int =
        if (blackAndWhitePrint) Color.rgb(20, 20, 20) else accentColor.colorInt

    fun serializeTemplateMap(): String =
        templateByDocType.entries.joinToString(";") { "${it.key}=${it.value.name}" }

    fun serializeAccentColorMap(): String =
        accentColorByDocType.entries.joinToString(";") { "${it.key}=${it.value.name}" }

    fun serializeCopies(): String =
        effectiveCopies().joinToString(",") { it.name }

    fun toJsonString(): String = org.json.JSONObject().apply {
        put("templates", serializeTemplateMap())
        put("accentColor", accentColor.name)
        put("accentColorByDocType", serializeAccentColorMap())
        put("blackAndWhitePrint", blackAndWhitePrint)
        put("showHsnColumn", showHsnColumn)
        put("showDiscountColumn", showDiscountColumn)
        put("showUnitColumn", showUnitColumn)
        put("showGstAmountColumn", showGstAmountColumn)
        put("showSerialOrBatch", showSerialOrBatch)
        put("showEinvoiceBlock", showEinvoiceBlock)
        put("showLogo", showLogo)
        put("showSignature", showSignature)
        put("logoSize", logoSize.name)
        put("showLogoByDocType", org.json.JSONObject().apply {
            showLogoByDocType.forEach { (k, v) -> put(k, v) }
        })
        put("showSignatureByDocType", org.json.JSONObject().apply {
            showSignatureByDocType.forEach { (k, v) -> put(k, v) }
        })
        put("showLogoOnThermalReceipt", showLogoOnThermalReceipt)
        put("showSignatureByReportGroup", org.json.JSONObject().apply {
            showSignatureByReportGroup.forEach { (k, v) -> put(k, v) }
        })
        put("showUpiQr", showUpiQr)
        put("showBankDetails", showBankDetails)
        put("hidePricesOnChallan", hidePricesOnChallan)
        put("defaultTermsText", defaultTermsText)
        val termsObj = org.json.JSONObject()
        termsByDocType.forEach { (k, v) ->
            if (v.isNotBlank()) termsObj.put(k, v)
        }
        put("termsByDocType", termsObj)
        put("footerText", footerText)
        put("thankYouLine", thankYouLine)
        put("showVanijyaFooter", showVanijyaFooter)
        put("copies", serializeCopies())
        put("paperSize", paperSize.name)
        put("fontSize", fontSize.name)
        put("labelLanguage", labelLanguage.name)
        put("letterheadTopMarginMm", letterheadTopMarginMm.toDouble())
        put("letterheadBottomMarginMm", letterheadBottomMarginMm.toDouble())
        put("defaultShareMode", defaultShareMode.name)
        put("thermalPrinterName", thermalPrinterName)
        put("thermalPrinterAddress", thermalPrinterAddress)
        put("thermalPaperWidthMm", thermalPaperWidthMm)
    }.toString()

    companion object {
        private const val MM_TO_PT = 72f / 25.4f

        const val DOC_TYPE_EXPENSE = "EXPENSE_VOUCHER"
        const val DOC_TYPE_CASH_IN = "CASH_IN_VOUCHER"
        const val DOC_TYPE_CASH_OUT = "CASH_OUT_VOUCHER"
        const val DOC_TYPE_PAYSLIP = "PAYSLIP"

        private fun parseBooleanMap(obj: org.json.JSONObject?): Map<String, Boolean> {
            if (obj == null) return emptyMap()
            val out = LinkedHashMap<String, Boolean>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.optBoolean(k, true)
            }
            return out
        }

        fun fromJsonString(raw: String?, fallbackShowVanijyaFooter: Boolean = true): PdfPrintSettings {
            if (raw.isNullOrBlank()) return PdfPrintSettings(showVanijyaFooter = fallbackShowVanijyaFooter)
            return runCatching {
                val j = org.json.JSONObject(raw)
                val def = PdfPrintSettings(showVanijyaFooter = fallbackShowVanijyaFooter)
                val parsedTerms = LinkedHashMap<String, String>()
                j.optJSONObject("termsByDocType")?.let { obj ->
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = obj.optString(k, "")
                        if (v.isNotBlank()) parsedTerms[k] = v
                    }
                }
                val parsedFooter = j.optString("footerText", def.footerText)
                PdfPrintSettings(
                    templateByDocType = parseTemplateMap(j.optString("templates", "")),
                    accentColor = runCatching { PdfAccentColor.valueOf(j.optString("accentColor", def.accentColor.name)) }
                        .getOrDefault(def.accentColor),
                    accentColorByDocType = parseAccentColorMap(j.optString("accentColorByDocType", "")),
                    blackAndWhitePrint = j.optBoolean("blackAndWhitePrint", def.blackAndWhitePrint),
                    showHsnColumn = j.optBoolean("showHsnColumn", def.showHsnColumn),
                    showDiscountColumn = j.optBoolean("showDiscountColumn", def.showDiscountColumn),
                    showUnitColumn = j.optBoolean("showUnitColumn", def.showUnitColumn),
                    showGstAmountColumn = j.optBoolean("showGstAmountColumn", def.showGstAmountColumn),
                    showSerialOrBatch = j.optBoolean("showSerialOrBatch", def.showSerialOrBatch),
                    showEinvoiceBlock = j.optBoolean("showEinvoiceBlock", def.showEinvoiceBlock),
                    showLogo = j.optBoolean("showLogo", def.showLogo),
                    showSignature = j.optBoolean("showSignature", def.showSignature),
                    logoSize = runCatching { PdfLogoSize.valueOf(j.optString("logoSize", def.logoSize.name)) }
                        .getOrDefault(def.logoSize),
                    showLogoByDocType = parseBooleanMap(j.optJSONObject("showLogoByDocType")),
                    showSignatureByDocType = parseBooleanMap(j.optJSONObject("showSignatureByDocType")),
                    showLogoOnThermalReceipt = j.optBoolean("showLogoOnThermalReceipt", def.showLogoOnThermalReceipt),
                    showSignatureByReportGroup = parseBooleanMap(j.optJSONObject("showSignatureByReportGroup")),
                    showUpiQr = j.optBoolean("showUpiQr", def.showUpiQr),
                    showBankDetails = j.optBoolean("showBankDetails", def.showBankDetails),
                    hidePricesOnChallan = j.optBoolean("hidePricesOnChallan", def.hidePricesOnChallan),
                    defaultTermsText = j.optString("defaultTermsText", def.defaultTermsText),
                    termsByDocType = parsedTerms,
                    footerText = parsedFooter,
                    thankYouLine = j.optString("thankYouLine", parsedFooter.ifBlank { def.thankYouLine }),
                    showVanijyaFooter = j.optBoolean("showVanijyaFooter", fallbackShowVanijyaFooter),
                    copies = parseCopies(j.optString("copies", "")),
                    paperSize = runCatching { PdfPaperSize.valueOf(j.optString("paperSize", def.paperSize.name)) }
                        .getOrDefault(def.paperSize),
                    fontSize = runCatching { PdfFontSize.valueOf(j.optString("fontSize", def.fontSize.name)) }
                        .getOrDefault(def.fontSize),
                    labelLanguage = runCatching { PdfLabelLanguage.valueOf(j.optString("labelLanguage", def.labelLanguage.name)) }
                        .getOrDefault(def.labelLanguage),
                    letterheadTopMarginMm = j.optDouble("letterheadTopMarginMm", def.letterheadTopMarginMm.toDouble())
                        .toFloat().coerceIn(10f, 90f),
                    letterheadBottomMarginMm = j.optDouble("letterheadBottomMarginMm", def.letterheadBottomMarginMm.toDouble())
                        .toFloat().coerceIn(8f, 70f),
                    defaultShareMode = runCatching { PdfShareMode.valueOf(j.optString("defaultShareMode", def.defaultShareMode.name)) }
                        .getOrDefault(def.defaultShareMode),
                    thermalPrinterName = j.optString("thermalPrinterName", ""),
                    thermalPrinterAddress = j.optString("thermalPrinterAddress", ""),
                    thermalPaperWidthMm = j.optInt("thermalPaperWidthMm", 80).let { if (it <= 58) 58 else 80 }
                )
            }.getOrDefault(PdfPrintSettings(showVanijyaFooter = fallbackShowVanijyaFooter))
        }

        fun defaultTemplateFor(docType: String): PdfTemplate = when (docType) {
            SalesDocTypes.ESTIMATE, SalesDocTypes.PROFORMA -> PdfTemplate.QUOTATION_PROFORMA
            SalesDocTypes.CASH_SALE,
            SalesDocTypes.PAYMENT_IN,
            SalesDocTypes.PAYMENT_OUT,
            DOC_TYPE_EXPENSE,
            DOC_TYPE_CASH_IN,
            DOC_TYPE_CASH_OUT -> PdfTemplate.COMPACT_A5
            else -> PdfTemplate.CLASSIC_GST
        }

        fun defaultTemplateMap(): Map<String, PdfTemplate> = mapOf(
            SalesDocTypes.TAX_INVOICE to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.BILL_OF_SUPPLY to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.ESTIMATE to PdfTemplate.QUOTATION_PROFORMA,
            SalesDocTypes.PROFORMA to PdfTemplate.QUOTATION_PROFORMA,
            SalesDocTypes.SALE_ORDER to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.PURCHASE_ORDER to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.PURCHASE_BILL to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.DELIVERY_CHALLAN to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.CREDIT_NOTE to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.DEBIT_NOTE to PdfTemplate.CLASSIC_GST,
            SalesDocTypes.CASH_SALE to PdfTemplate.COMPACT_A5,
            SalesDocTypes.PAYMENT_IN to PdfTemplate.COMPACT_A5,
            SalesDocTypes.PAYMENT_OUT to PdfTemplate.COMPACT_A5,
            DOC_TYPE_EXPENSE to PdfTemplate.COMPACT_A5,
            DOC_TYPE_CASH_IN to PdfTemplate.COMPACT_A5,
            DOC_TYPE_CASH_OUT to PdfTemplate.COMPACT_A5
        )

        fun parseTemplateMap(raw: String?): Map<String, PdfTemplate> {
            val base = defaultTemplateMap().toMutableMap()
            if (raw.isNullOrBlank()) return base
            raw.split(";").forEach { entry ->
                val parts = entry.split("=")
                if (parts.size == 2) {
                    val tpl = runCatching { PdfTemplate.valueOf(parts[1].trim()) }.getOrNull()
                    if (tpl != null) base[parts[0].trim()] = tpl
                }
            }
            return base
        }

        fun parseAccentColorMap(raw: String?): Map<String, PdfAccentColor> {
            if (raw.isNullOrBlank()) return emptyMap()
            val out = LinkedHashMap<String, PdfAccentColor>()
            raw.split(";").forEach { entry ->
                val parts = entry.split("=")
                if (parts.size == 2) {
                    val color = runCatching { PdfAccentColor.valueOf(parts[1].trim()) }.getOrNull()
                    if (color != null) out[parts[0].trim()] = color
                }
            }
            return out
        }

        fun parseCopies(raw: String?): Set<PdfCopyType> {
            if (raw.isNullOrBlank()) return setOf(PdfCopyType.ORIGINAL)
            val parsed = raw.split(",")
                .mapNotNull { runCatching { PdfCopyType.valueOf(it.trim()) }.getOrNull() }
                .toSet()
            return parsed.ifEmpty { setOf(PdfCopyType.ORIGINAL) }
        }
    }
}

/**
 * Localized PDF labels supporting English, Hindi (Devanagari), and Bengali.
 */
class PdfLabels(private val language: PdfLabelLanguage) {
    private fun pick(en: String, hi: String, bn: String): String = when (language) {
        PdfLabelLanguage.HINDI -> hi
        PdfLabelLanguage.BENGALI -> bn
        PdfLabelLanguage.ENGLISH -> en
    }

    fun docTitle(docType: String, isBillOfSupply: Boolean): String = when {
        docType == SalesDocTypes.TAX_INVOICE && isBillOfSupply -> pick("BILL OF SUPPLY", "आपूर्ति बिल", "সরবরাহ বিল")
        docType == SalesDocTypes.TAX_INVOICE -> pick("TAX INVOICE", "कर चालान (TAX INVOICE)", "ট্যাক্স ইনভয়েস (TAX INVOICE)")
        docType == SalesDocTypes.BILL_OF_SUPPLY -> pick("BILL OF SUPPLY", "आपूर्ति बिल", "সরবরাহ বিল")
        docType == SalesDocTypes.CASH_SALE -> pick("CASH SALE / RETAIL BILL", "नकद बिक्री बिल", "নগদ বিক্রয় বিল")
        docType == SalesDocTypes.PURCHASE_BILL -> pick("PURCHASE BILL", "खरीद बिल", "ক্রয় বিল")
        docType == SalesDocTypes.ESTIMATE -> pick("QUOTATION", "कोटेशन", "কোটেশন")
        docType == SalesDocTypes.PROFORMA -> pick("PROFORMA INVOICE", "प्रोफॉर्मा इनवॉइस", "প্রফর্মা ইনভয়েস")
        docType == SalesDocTypes.SALE_ORDER -> pick("SALE ORDER", "बिक्री आदेश", "বিক্রয় অর্ডার")
        docType == SalesDocTypes.PURCHASE_ORDER -> pick("PURCHASE ORDER", "खरीद आदेश", "ক্রয় অর্ডার")
        docType == SalesDocTypes.DELIVERY_CHALLAN -> pick("DELIVERY CHALLAN", "डिलीवरी चालान", "ডেলিভারি চালান")
        docType == SalesDocTypes.CREDIT_NOTE -> pick("CREDIT NOTE", "क्रेडिट नोट (बिक्री वापसी)", "ক্রেডিট নোট (বিক্রয় ফেরত)")
        docType == SalesDocTypes.DEBIT_NOTE -> pick("DEBIT NOTE", "डेबिट नोट", "ডেবিট নোট")
        docType == SalesDocTypes.PAYMENT_IN -> pick("PAYMENT RECEIPT", "भुगतान रसीद", "পেমেন্ট রসিদ")
        docType == SalesDocTypes.PAYMENT_OUT -> pick("PAYMENT VOUCHER", "भुगतान वाउचर", "পেমেন্ট ভাউচার")
        docType == PdfPrintSettings.DOC_TYPE_EXPENSE -> pick("EXPENSE VOUCHER", "खर्च वाउचर", "ব্যয় ভাউচার")
        docType == PdfPrintSettings.DOC_TYPE_CASH_IN -> pick("CASH IN VOUCHER", "नकद प्राप्ति वाउचर", "নগদ প্রাপ্তি ভাউচার")
        docType == PdfPrintSettings.DOC_TYPE_CASH_OUT -> pick("CASH OUT VOUCHER", "नकद भुगतान वाउचर", "নগদ প্রদান ভাউচার")
        else -> SalesDocTypes.displayLabel(docType).uppercase()
    }

    val invoiceNo: String get() = pick("Invoice No", "बिल संख्या", "ইনভয়েস নং")
    val billNo: String get() = pick("Bill No", "खरीद बिल संख्या", "বিল নং")
    val quotationNo: String get() = pick("Quotation No", "कोटेशन संख्या", "কোটেশন নং")
    val orderNo: String get() = pick("Order No", "आदेश संख्या", "অর্ডার নং")
    val challanNo: String get() = pick("Challan No", "चालान संख्या", "চালান নং")
    val noteNo: String get() = pick("Note No", "नोट संख्या", "নোট নং")
    val receiptNo: String get() = pick("Receipt No", "रसीद संख्या", "রসিদ নং")
    val voucherNo: String get() = pick("Voucher No", "वाउचर संख्या", "ভাউচার নং")

    val invoiceDate: String get() = pick("Invoice Date", "दिनांक", "ইনভয়েস তারিখ")
    val quotationDate: String get() = pick("Quotation Date", "कोटेशन दिनांक", "কোটেশন তারিখ")
    val billDate: String get() = pick("Bill Date", "बिल दिनांक", "বিলের তারিখ")
    val challanDate: String get() = pick("Challan Date", "चालान दिनांक", "চালানের তারিখ")
    val orderDate: String get() = pick("Order Date", "आदेश दिनांक", "অর্ডারের তারিখ")
    val dueDate: String get() = pick("Due Date", "देय तिथि", "বকেয়া তারিখ")
    val deliveryDate: String get() = pick("Delivery Date", "डिलीवरी तिथि", "ডেলিভারির তারিখ")
    val validTill: String get() = pick("Valid Till", "वैध तिथि", "মেয়াদ পর্যন্ত")
    val placeOfSupply: String get() = pick("Place of Supply", "आपूर्ति का स्थान", "সরবরাহের স্থান")

    val vehicleNo: String get() = pick("Vehicle No", "वाहन संख्या", "গাড়ির নম্বর")
    val poNumber: String get() = pick("PO Number", "पीओ संख्या", "পিও নম্বর")
    val transport: String get() = pick("Transport", "परिवहन", "পরিবহন")
    val driver: String get() = pick("Driver", "चालक", "চালক")
    val origInvoiceNo: String get() = pick("Original Invoice No", "मूल बिल संख्या", "মূল ইনভয়েস নং")
    val origInvoiceDate: String get() = pick("Original Invoice Date", "मूल बिल दिनांक", "মূল ইনভয়েস তারিখ")
    val reason: String get() = pick("Reason", "कारण", "কারণ")
    val refundOrAdjust: String get() = pick("Refund / Adjust", "रिफंड / समायोजन", "রিফান্ড / সমন্বয়")
    val itcStatus: String get() = pick("ITC Status", "ITC पात्रता", "ITC যোগ্যতা")
    val itcEligible: String get() = pick("ITC Eligible", "ITC पात्र (Eligible)", "ITC যোগ্য (Eligible)")
    val itcIneligible: String get() = pick("Ineligible (Sec 17(5))", "ITC अपात्र (Sec 17(5))", "অযোগ্য (ধারা 17(5))")

    val billTo: String get() = pick("BILL TO", "बिल प्राप्तकर्ता", "ক্রেতা (BILL TO)")
    val preparedFor: String get() = pick("PREPARED FOR", "प्रस्ताव प्राप्तकर्ता (PREPARED FOR)", "যাঁর জন্য প্রস্তুত")
    val billFrom: String get() = pick("SUPPLIER / BILL FROM", "आपूर्तिकर्ता (SUPPLIER)", "সরবরাহকারী (SUPPLIER)")
    val shipTo: String get() = pick("SHIP TO", "डिलीवरी पता", "ডেলিভারির ঠিকানা")

    val colSr: String get() = pick("Sr", "क्र.", "ক্র.")
    val colItem: String get() = pick("Item and Description", "वस्तु एवं विवरण", "পণ্য ও বিবরণ")
    val colHsn: String get() = pick("HSN or SAC", "HSN/SAC", "HSN/SAC")
    val colQty: String get() = pick("Qty", "मात्रा", "পরিমাণ")
    val colUnit: String get() = pick("Unit", "इकाई", "একক")
    val colRate: String get() = pick("Rate", "दर", "দর")
    val colDiscount: String get() = pick("Discount", "छूट", "ছাড়")
    val colTaxable: String get() = pick("Taxable Value", "कर योग्य", "করযোগ্য মূল্য")
    val colGstPct: String get() = pick("GST %", "GST %", "GST %")
    val colIgstPct: String get() = pick("IGST %", "IGST %", "IGST %")
    val colGstAmt: String get() = pick("GST Amount", "GST राशि", "GST টাকা")
    val colIgstAmt: String get() = pick("IGST Amt", "IGST राशि", "IGST টাকা")
    val colAmount: String get() = pick("Amount", "कुल राशि", "মোট টাকা")

    val totalQty: String get() = pick("Total Qty", "कुल मात्रा", "মোট পরিমাণ")
    val amountInWords: String get() = pick("Amount in Words", "शब्दों में राशि", "কথায় মোট পরিমাণ")
    val subtotal: String get() = pick("Subtotal", "उप-योग", "উপ-মোট")
    val discount: String get() = pick("Discount", "छूट", "ছাড়")
    val taxableAmount: String get() = pick("Taxable Amount", "कर योग्य राशि", "করযোগ্য টাকা")
    val otherCharges: String get() = pick("Other Charges", "अन्य शुल्क", "অন্যান্য চার্জ")
    val roundOff: String get() = pick("Round Off", "राउंड ऑफ", "রাউন্ড অফ")
    val grandTotal: String get() = pick("GRAND TOTAL", "महायोग", "সর্বমোট")
    val amountReceived: String get() = pick("Amount Received", "प्राप्त राशि", "প্রাপ্ত টাকা")
    val amountPaid: String get() = pick("Amount Paid", "भुगतान राशि", "প্রদত্ত টাকা")
    val receivedFrom: String get() = pick("Received From", "प्राप्तकर्ता से (Party)", "যাঁর থেকে প্রাপ্ত")
    val paidTo: String get() = pick("Paid To", "भुगतान प्राप्तकर्ता (Payee)", "যাঁকে প্রদান করা হয়েছে")
    val balanceDue: String get() = pick("Balance Due", "बकाया राशि", "বকেয়া টাকা")
    val reverseChargeYes: String get() = pick("Reverse charge: Yes", "रिवर्स चार्ज: हाँ", "রিভার্স চার্জ: হ্যাঁ")

    val bankDetails: String get() = pick("BANK DETAILS", "बैंक विवरण", "ব্যাংকের বিবরণ")
    val termsAndConditions: String get() = pick("TERMS & CONDITIONS", "नियम एवं शर्तें", "শর্তাবলী")
    val termsOfOffer: String get() = pick("TERMS OF OFFER", "प्रस्ताव की शर्तें", "অফারের শর্তাবলী")
    val dispatchDetails: String get() = pick("DISPATCH DETAILS", "प्रेषण विवरण (DISPATCH DETAILS)", "পাঠানোর বিবরণ")
    val customerSignature: String get() = pick("Customer Signature", "ग्राहक के हस्ताक्षर", "ক্রেতার স্বাক্ষর")
    val acceptedBy: String get() = pick("Accepted by", "स्वीकृतकर्ता (Accepted by)", "গৃহীত হয়েছে")
    val receivedBy: String get() = pick("Received by", "प्राप्तकर्ता (Received by)", "গ্রহণকারী")
    val receiverSignature: String get() = pick("Receiver's Signature", "प्राप्तकर्ता के हस्ताक्षर", "গ্রহণকারীর স্বাক্ষর")
    val payeeSignature: String get() = pick("Payee's Signature", "भुगतान प्राप्तकर्ता हस्ताक्षर", "প্রাপকের স্বাক্ষর")
    val receiverName: String get() = pick("Name", "नाम", "নাম")
    val receiverDate: String get() = pick("Date", "दिनांक", "তারিখ")
    val authorisedSignatory: String get() = pick("Authorised Signatory", "अधिकृत हस्ताक्षरकर्ता", "অনুমোদিত স্বাক্ষরকারী")
    val scanToPayUpi: String get() = pick("Scan to Pay (UPI)", "UPI से भुगतान करें", "UPI দিয়ে পেমেন্ট করুন")
    val paymentMode: String get() = pick("Payment Mode", "भुगतान माध्यम", "পেমেন্টের মাধ্যম")
    val referenceNo: String get() = pick("Reference No", "संदर्भ संख्या", "রেফারেন্স নং")
    val settledInvoices: String get() = pick("Settled Invoices", "समायोजित बिल", "সমন্বিত ইনভয়েস")
}
