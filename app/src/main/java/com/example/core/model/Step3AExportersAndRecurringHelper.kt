package com.example.core.model

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.database.CompanyEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.pdf.GeneratedPdfResult
import com.example.core.pdf.InvoicePdfExtraDetails
import com.example.core.pdf.PdfCellAlign
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.PdfTableCell
import com.example.core.pdf.PdfTableColumn
import com.example.core.pdf.PdfTemplate
import com.example.core.pdf.ThermalAndReceiptPdfGenerator
import com.example.core.pdf.VanijyaDocumentPdfRouter
import com.example.core.pdf.VanijyaPdfConstants
import com.example.core.pdf.VanijyaPdfDocumentBuilder
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Step 3A: Offline A4/A5/Thermal PDF & CSV Exporters for Sales Documents, Sale Report, and Bill-wise Profit,
 * plus Local Notification helper for Recurring Invoices.
 * All PDFs are generated through the single unified offline PDF layout engine ([VanijyaPdfDocumentBuilder]
 * and [VanijyaDocumentPdfRouter]).
 */
object Step3APdfAndCsvExporter {

    fun generateSalesVoucherPdf(
        context: Context,
        company: CompanyEntity?,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        party: PartyEntity? = null,
        extraDetails: InvoicePdfExtraDetails = InvoicePdfExtraDetails(),
        showVanijyaFooter: Boolean = true,
        printSettings: PdfPrintSettings? = null,
        templateOverride: PdfTemplate? = null,
        linkedDocs: List<TxnLinkEntity> = emptyList()
    ): GeneratedPdfResult = VanijyaDocumentPdfRouter.generateDocumentPdf(
        context = context,
        company = company,
        txn = txn,
        lines = lines,
        charges = charges,
        taxLines = taxLines,
        party = party,
        extraDetails = extraDetails,
        printSettings = printSettings ?: PdfPrintSettings(showVanijyaFooter = showVanijyaFooter),
        templateOverride = templateOverride,
        linkedDocs = linkedDocs
    )

    fun generatePaymentReceiptPdf(
        context: Context,
        company: CompanyEntity?,
        payment: PaymentEntity,
        allocations: List<PaymentAllocationEntity>,
        party: PartyEntity? = null,
        printSettings: PdfPrintSettings = PdfPrintSettings(),
        templateOverride: PdfTemplate? = null
    ): GeneratedPdfResult = ThermalAndReceiptPdfGenerator.generatePaymentReceiptPdf(
        context = context,
        company = company,
        payment = payment,
        allocations = allocations,
        party = party,
        printSettings = printSettings,
        templateOverride = templateOverride
    )

    fun exportAndShareSalesVoucherPdf(
        context: Context,
        company: CompanyEntity?,
        txn: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        party: PartyEntity? = null,
        showVanijyaFooter: Boolean = true,
        shareImmediately: Boolean = true,
        printSettings: PdfPrintSettings? = null,
        templateOverride: PdfTemplate? = null,
        linkedDocs: List<TxnLinkEntity> = emptyList()
    ): File {
        val result = generateSalesVoucherPdf(
            context = context,
            company = company,
            txn = txn,
            lines = lines,
            charges = charges,
            taxLines = taxLines,
            party = party,
            showVanijyaFooter = showVanijyaFooter,
            printSettings = printSettings,
            templateOverride = templateOverride,
            linkedDocs = linkedDocs
        )
        if (shareImmediately) {
            VanijyaPdfPrintAndShareHelper.sharePdf(
                context = context,
                file = result.file,
                chooserTitle = "Share ${txn.docNumber}",
                subject = "${SalesDocTypes.displayLabel(txn.docType)} ${txn.docNumber}"
            )
        }
        return result.file
    }

    fun exportAndShareSaleReportPdf(
        context: Context,
        company: CompanyEntity?,
        transactions: List<TxnEntity>,
        dateRangeLabel: String,
        showVanijyaFooter: Boolean = true,
        printSettings: PdfPrintSettings? = null,
        shareImmediately: Boolean = true
    ): File {
        val settings = printSettings ?: PdfPrintSettings(showVanijyaFooter = showVanijyaFooter)
        val spec = com.example.core.pdf.SalesAndPartyReportPdfGenerators.buildSaleReportSpec(
            transactions = transactions,
            periodLabel = dateRangeLabel
        )
        val result = com.example.core.pdf.VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = company,
            spec = spec,
            printSettings = settings
        )
        if (shareImmediately) {
            VanijyaPdfPrintAndShareHelper.sharePdf(context, result.file, "Share Sale Report PDF", "Sale Report ($dateRangeLabel)")
        }
        return result.file
    }

    fun exportAndShareBillWiseProfitPdf(
        context: Context,
        company: CompanyEntity?,
        transactions: List<TxnEntity>,
        dateRangeLabel: String,
        showVanijyaFooter: Boolean = true,
        printSettings: PdfPrintSettings? = null,
        shareImmediately: Boolean = true
    ): File {
        val settings = printSettings ?: PdfPrintSettings(showVanijyaFooter = showVanijyaFooter)
        val spec = com.example.core.pdf.SalesAndPartyReportPdfGenerators.buildBillWiseProfitSpec(
            transactions = transactions,
            periodLabel = dateRangeLabel
        )
        val result = com.example.core.pdf.VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = company,
            spec = spec,
            printSettings = settings
        )
        if (shareImmediately) {
            VanijyaPdfPrintAndShareHelper.sharePdf(context, result.file, "Share Bill-wise Profit PDF", "Bill-wise Profit ($dateRangeLabel)")
        }
        return result.file
    }

    fun exportSalesCsvAndShare(
        context: Context,
        transactions: List<TxnEntity>,
        fileNamePrefix: String = "Sales_Register"
    ): File {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("DocNumber,DocType,Date,PartyName,PartyGSTIN,SupplyType,Classification,TaxableValue,CGST,SGST,IGST,Cess,GrandTotal,Paid,Balance,GrossProfit,Status")
        transactions.filter { !it.isDeleted }.forEach { t ->
            sb.appendLine(
                listOf(
                    escapeCsv(t.docNumber),
                    escapeCsv(t.docType),
                    dateFmt.format(Date(t.txnDate)),
                    escapeCsv(t.partyName),
                    escapeCsv(t.partyGstin),
                    t.supplyType,
                    t.classification,
                    "%.2f".format(Locale.US, t.taxableSubtotalPaise / 100.0),
                    "%.2f".format(Locale.US, t.cgstTotalPaise / 100.0),
                    "%.2f".format(Locale.US, t.sgstTotalPaise / 100.0),
                    "%.2f".format(Locale.US, t.igstTotalPaise / 100.0),
                    "%.2f".format(Locale.US, t.cessTotalPaise / 100.0),
                    "%.2f".format(Locale.US, t.grandTotalPaise / 100.0),
                    "%.2f".format(Locale.US, t.paidAmountPaise / 100.0),
                    "%.2f".format(Locale.US, t.balanceAmountPaise / 100.0),
                    "%.2f".format(Locale.US, t.grossProfitPaise / 100.0),
                    t.status
                ).joinToString(",")
            )
        }
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(dir, "${fileNamePrefix}_${System.currentTimeMillis()}.csv")
        outFile.writeText(sb.toString())
        shareFileSafe(context, outFile, "text/csv", "Share $fileNamePrefix CSV")
        return outFile
    }

    private fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\"", "\"\"")
        return if (cleaned.contains(",") || cleaned.contains("\n")) "\"$cleaned\"" else cleaned
    }

    private fun shareFileSafe(context: Context, file: File, mimeType: String, chooserTitle: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(
                Intent.createChooser(intent, chooserTitle).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }
}

object RecurringInvoiceNotificationHelper {
    private const val CHANNEL_ID = "vanijya_recurring_invoices"

    fun postRecurringGeneratedNotification(
        context: Context,
        templateTitle: String,
        docNumber: String,
        partyName: String,
        amount: Money
    ) {
        val appPrefs = (context.applicationContext as? com.example.VanijyaApp)
            ?.coreRepository?.appPrefs?.value?.notificationPreferences
            ?: com.example.core.notifications.NotificationPreferences()
        com.example.core.notifications.VanijyaNotificationCenter.postNotification(
            context = context,
            channel = com.example.core.notifications.VanijyaNotificationChannel.RECURRING,
            notificationId = docNumber.hashCode(),
            title = "Recurring Invoice Generated: $docNumber",
            body = "$templateTitle for $partyName (${amount.formatIndian()}) saved to vault.",
            alertRoute = com.example.core.notifications.VanijyaDeepLinks.BILLING_RECURRING,
            prefsOverride = appPrefs
        )
    }
}
