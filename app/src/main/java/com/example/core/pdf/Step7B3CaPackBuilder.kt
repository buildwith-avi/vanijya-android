package com.example.core.pdf

import android.content.Context
import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceRecoveryEntity
import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AssetBlockEntity
import com.example.core.database.AttachmentEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.DepreciationEntryEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.ItemEntity
import com.example.core.database.ItrDatasheetNoteEntity
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.TaxInstalmentDateEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TaxSlabEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.model.CaPackBuildOptions
import com.example.core.model.CaPackBuildPhase
import com.example.core.model.CaPackBuildProgress
import com.example.core.model.CaPackManifestEntry
import com.example.core.model.CaPackProgressStep
import com.example.core.model.CaPackStepStatus
import com.example.core.model.FinancialStatementsEngine
import com.example.core.model.FinancialYearRangeHelper
import com.example.core.model.FyEndChecklistEngine
import com.example.core.model.FyEndChecklistReport
import com.example.core.model.GstPeriod
import com.example.core.model.Gstr1TableId
import com.example.core.model.ItrDataSheetEngine
import com.example.core.model.ItrDataSheetReport
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step7A1GstEngine
import com.example.core.model.Step7B2Constants
import com.example.core.model.Step7B3Constants
import com.example.core.model.StockCostingMethod
import com.example.core.model.TaxLawVersionResolver
import java.io.File
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CaPackInputData(
    val company: CompanyEntity?,
    val taxSetting: TaxSettingEntity,
    val lawMaps: List<LawSectionMapEntity> = emptyList(),
    val assetBlocks: List<AssetBlockEntity> = emptyList(),
    val fixedAssets: List<FixedAssetEntity> = emptyList(),
    val depreciationEntries: List<DepreciationEntryEntity> = emptyList(),
    val tdsEntries: List<TdsEntryEntity> = emptyList(),
    val tcsEntries: List<TcsEntryEntity> = emptyList(),
    val advanceTaxPayments: List<AdvanceTaxPaymentEntity> = emptyList(),
    val taxSlabs: List<TaxSlabEntity> = emptyList(),
    val taxInstalmentDates: List<TaxInstalmentDateEntity> = emptyList(),
    val transactions: List<TxnEntity> = emptyList(),
    val txnLines: List<TxnLineEntity> = emptyList(),
    val txnTaxLines: List<TxnTaxLineEntity> = emptyList(),
    val txnLinks: List<TxnLinkEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val otherIncomes: List<OtherIncomeEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val partyLedgerEntries: List<PartyLedgerEntryEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val stockCostLayers: List<StockCostLayerEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val bankEntries: List<BankEntryEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanSchedules: List<LoanScheduleEntity> = emptyList(),
    val employees: List<EmployeeEntity> = emptyList(),
    val payrollRuns: List<PayrollRunEntity> = emptyList(),
    val payrollLines: List<PayrollLineEntity> = emptyList(),
    val advanceLoans: List<AdvanceLoanEntity> = emptyList(),
    val advanceRecoveries: List<AdvanceRecoveryEntity> = emptyList(),
    val openingBalances: List<OpeningBalanceEntity> = emptyList(),
    val capitalEntries: List<CapitalEntryEntity> = emptyList(),
    val accountHeadMappings: List<AccountHeadMappingEntity> = emptyList(),
    val gstSettings: List<GstSettingEntity> = emptyList(),
    val gstReturnSnapshots: List<GstReturnSnapshotEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val datasheetNotes: List<ItrDatasheetNoteEntity> = emptyList(),
    val stockCostingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
    val lastBackupTimestampMs: Long = 0L,
    val fyStartMonth: Int = 4,
    val printSettings: PdfPrintSettings = PdfPrintSettings()
)

data class CaPackBuildResult(
    val buildId: String,
    val fyCode: String,
    val lawVersion: String,
    val outputFile: File,
    val fileName: String,
    val fileSizeBytes: Long,
    val totalFilesCount: Int,
    val isPasswordProtected: Boolean,
    val manifest: List<CaPackManifestEntry>,
    val indexSpec: ReportPdfDocumentSpec,
    val itrReport: ItrDataSheetReport,
    val checklist: FyEndChecklistReport
)

/**
 * Streaming, O(1)-memory CA Pack Builder for Step 7B-3.
 * Streams sections 01..11 into [VanijyaStreamingZipWriter], deletes scratch files immediately,
 * removes partial archives on cancellation, and generates `00_Index.pdf` matching the exact ZIP manifest.
 */
object Step7B3CaPackBuilder {

    private const val MAX_INDIVIDUAL_INVOICE_PDFS = 500
    private val monthFolderFmt = SimpleDateFormat("yyyy-MM_MMM", Locale.ENGLISH)

    fun resolveCaPacksDir(context: Context): File =
        File(context.filesDir, "exports/ca_packs").apply { mkdirs() }

    fun buildPack(
        context: Context,
        options: CaPackBuildOptions,
        input: CaPackInputData,
        outputDirOverride: File? = null,
        onProgress: (CaPackBuildProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): CaPackBuildResult {
        val buildId = UUID.randomUUID().toString()
        val ctx = TaxLawVersionResolver.resolveContext(options.fyCode)
        val fyWindow = FinancialYearRangeHelper.resolveRange("This FY", options.fyCode, input.fyStartMonth)
        val fyStartYear = FinancialYearRangeHelper.parseFyStartYear(options.fyCode, System.currentTimeMillis())

        val effectiveSections = options.selectedSections.toMutableSet().apply {
            if (options.includeInvoicePdfs) add(Step7B3Constants.PACK_SEC_10_INVOICES)
            if (options.includeAttachments) add(Step7B3Constants.PACK_SEC_11_ATTACHMENTS)
        }

        val stepList = mutableListOf<CaPackProgressStep>().apply {
            add(CaPackProgressStep("prepare", "Compute ITR Data Sheet & FY Checklist", CaPackStepStatus.PENDING))
            Step7B3Constants.ALL_PACK_SECTION_META.forEach { meta ->
                add(
                    CaPackProgressStep(
                        key = meta.id,
                        label = meta.title,
                        status = if (meta.id in effectiveSections) CaPackStepStatus.PENDING else CaPackStepStatus.SKIPPED
                    )
                )
            }
            add(CaPackProgressStep("index", "00_Index.pdf & Finalize Archive", CaPackStepStatus.PENDING))
        }

        val outDir = (outputDirOverride ?: resolveCaPacksDir(context)).apply { mkdirs() }
        val finalFileName = Step7B3Constants.buildCaPackFileName(
            fyCode = options.fyCode,
            businessName = input.company?.businessName ?: "Business"
        )
        val finalFile = File(outDir, finalFileName)
        val partFile = File(outDir, "$finalFileName.$buildId.part")
        val scratchDir = File(context.cacheDir, "ca_pack_tmp_$buildId").apply { mkdirs() }

        fun emitProgress(message: String, phase: CaPackBuildPhase = CaPackBuildPhase.RUNNING, error: String = "") {
            val totalActive = stepList.count { it.status != CaPackStepStatus.SKIPPED }.coerceAtLeast(1)
            val doneCount = stepList.count { it.status == CaPackStepStatus.DONE }
            val pct = when (phase) {
                CaPackBuildPhase.COMPLETED -> 100
                CaPackBuildPhase.RUNNING -> ((doneCount * 100) / totalActive).coerceIn(2, 98)
                else -> (doneCount * 100) / totalActive
            }
            onProgress(
                CaPackBuildProgress(
                    buildId = buildId,
                    fyCode = options.fyCode,
                    phase = phase,
                    percent = pct,
                    currentMessage = message,
                    steps = stepList.toList(),
                    outputFilePath = if (phase == CaPackBuildPhase.COMPLETED) finalFile.absolutePath else "",
                    outputFileName = finalFileName,
                    outputSizeBytes = if (phase == CaPackBuildPhase.COMPLETED && finalFile.exists()) finalFile.length() else 0L,
                    isPasswordProtected = options.isPasswordProtected,
                    errorMessage = error
                )
            )
        }

        fun markStep(key: String, status: CaPackStepStatus, detail: String = "") {
            val idx = stepList.indexOfFirst { it.key == key }
            if (idx >= 0) stepList[idx] = stepList[idx].copy(status = status, detail = detail)
        }

        fun checkCancel() {
            if (isCancelled()) throw CaPackCancelledException()
        }

        val manifest = mutableListOf<CaPackManifestEntry>()

        try {
            checkCancel()
            markStep("prepare", CaPackStepStatus.RUNNING, "Computing financial & tax summaries")
            emitProgress("Computing ITR Data Sheet & FY-End Checklist...")

            val resolvedBlocks = input.assetBlocks.ifEmpty {
                Step7B2Constants.defaultAssetBlocks(input.company?.id.orEmpty().ifBlank { options.companyId })
            }
            val resolvedMaps = input.lawMaps.ifEmpty {
                Step7B2Constants.defaultLawSectionMaps(input.company?.id.orEmpty().ifBlank { options.companyId })
            }

            val itrReport = ItrDataSheetEngine.compute(
                fyCode = options.fyCode,
                company = input.company,
                setting = input.taxSetting,
                lawMaps = resolvedMaps,
                assetBlocks = resolvedBlocks,
                fixedAssets = input.fixedAssets,
                depreciationEntries = input.depreciationEntries,
                tdsEntries = input.tdsEntries,
                tcsEntries = input.tcsEntries,
                advanceTaxPayments = input.advanceTaxPayments,
                taxSlabs = input.taxSlabs,
                taxInstalmentDates = input.taxInstalmentDates,
                transactions = input.transactions,
                payments = input.payments,
                expenses = input.expenses,
                otherIncomes = input.otherIncomes,
                parties = input.parties,
                items = input.items,
                stockCostLayers = input.stockCostLayers,
                bankAccounts = input.bankAccounts,
                cashEntries = input.cashEntries,
                bankEntries = input.bankEntries,
                loans = input.loans,
                loanSchedules = input.loanSchedules,
                payrollLines = input.payrollLines,
                advanceLoans = input.advanceLoans,
                openingBalances = input.openingBalances,
                capitalEntries = input.capitalEntries,
                accountHeadMappings = input.accountHeadMappings,
                gstReturnSnapshots = input.gstReturnSnapshots,
                datasheetNotes = input.datasheetNotes,
                stockCostingMethod = input.stockCostingMethod,
                fyStartMonth = input.fyStartMonth
            )

            val checklist = FyEndChecklistEngine.compute(
                fyCode = options.fyCode,
                company = input.company,
                transactions = input.transactions,
                bankEntries = input.bankEntries,
                items = input.items,
                parties = input.parties,
                partyLedgerEntries = input.partyLedgerEntries,
                gstSettings = input.gstSettings,
                gstReturnSnapshots = input.gstReturnSnapshots,
                fixedAssets = input.fixedAssets,
                tdsEntries = input.tdsEntries,
                tcsEntries = input.tcsEntries,
                balanceSheet = itrReport.balanceSheet,
                lastBackupTimestampMs = input.lastBackupTimestampMs,
                datasheetNotes = input.datasheetNotes,
                fyStartMonth = input.fyStartMonth
            )

            markStep("prepare", CaPackStepStatus.DONE, checklist.summaryLine)
            checkCancel()

            var indexSpecFinal: ReportPdfDocumentSpec? = null

            VanijyaStreamingZipWriter(
                outputFile = partFile,
                password = options.zipPassword.takeIf { it.isNotBlank() }
            ).use { zip ->

                fun writeReportFormats(
                    folder: String,
                    baseName: String,
                    description: String,
                    spec: ReportPdfDocumentSpec,
                    allowPdf: Boolean = options.includePdf,
                    allowExcel: Boolean = options.includeExcel,
                    allowCsv: Boolean = options.includeCsv
                ) {
                    checkCancel()
                    if (allowPdf) {
                        val tmpPdf = File(scratchDir, "$baseName.pdf")
                        try {
                            val res = VanijyaReportPdfEngine.renderReportPdf(context, input.company, spec, input.printSettings, tmpPdf)
                            val zipPath = "$folder/$baseName.pdf"
                            zip.addFileEntry(zipPath, res.file, isCancelled)
                            manifest += CaPackManifestEntry(zipPath, folder, description, "PDF", res.pageCount, res.file.length())
                        } finally {
                            tmpPdf.delete()
                        }
                    }
                    if (allowExcel) {
                        checkCancel()
                        val tmpXlsx = File(scratchDir, "$baseName.xlsx")
                        try {
                            VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, input.company, spec, tmpXlsx)
                            val zipPath = "$folder/$baseName.xlsx"
                            zip.addFileEntry(zipPath, tmpXlsx, isCancelled)
                            manifest += CaPackManifestEntry(zipPath, folder, "$description (Excel)", "XLSX", 0, tmpXlsx.length())
                        } finally {
                            tmpXlsx.delete()
                        }
                    }
                    if (allowCsv) {
                        checkCancel()
                        val tmpCsv = File(scratchDir, "$baseName.csv")
                        try {
                            VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec, tmpCsv)
                            val zipPath = "$folder/$baseName.csv"
                            zip.addFileEntry(zipPath, tmpCsv, isCancelled)
                            manifest += CaPackManifestEntry(zipPath, folder, "$description (CSV)", "CSV", 0, tmpCsv.length())
                        } finally {
                            tmpCsv.delete()
                        }
                    }
                }

                fun writeJsonEntry(folder: String, fileName: String, description: String, jsonText: String) {
                    checkCancel()
                    val bytes = jsonText.toByteArray(StandardCharsets.UTF_8)
                    val zipPath = "$folder/$fileName"
                    zip.addBytesEntry(zipPath, bytes, isCancelled)
                    manifest += CaPackManifestEntry(zipPath, folder, description, "JSON", 0, bytes.size.toLong())
                }

                val fyActiveTxns = input.transactions.filter {
                    !it.isDeleted && it.txnDate in fyWindow.startMs..fyWindow.endMs
                }

                // 01_Financial_Statements
                if (Step7B3Constants.PACK_SEC_01_FINANCIAL in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_01_FINANCIAL
                    markStep(folder, CaPackStepStatus.RUNNING, "P&L, Balance Sheet, Trial Balance, Cash Flow")
                    emitProgress("Building 01_Financial_Statements...")

                    writeReportFormats(folder, "Profit_and_Loss", "Profit and Loss Statement (${ctx.periodHeading})", Step7B1ReportPdfGenerators.buildProfitAndLossSpec(itrReport.pnlReport))
                    writeReportFormats(folder, "Balance_Sheet", "Balance Sheet as at FY end (${ctx.periodHeading})", Step7B1ReportPdfGenerators.buildBalanceSheetSpec(itrReport.balanceSheet))
                    val tb = FinancialStatementsEngine.computeTrialBalance(
                        window = fyWindow, fyStartMonth = input.fyStartMonth, costingMethod = input.stockCostingMethod, includeDepreciation = true,
                        openingBalances = input.openingBalances, capitalEntries = input.capitalEntries, transactions = input.transactions,
                        payments = input.payments, expenses = input.expenses, otherIncomes = input.otherIncomes, parties = input.parties,
                        items = input.items, costLayers = input.stockCostLayers, bankAccounts = input.bankAccounts, cashEntries = input.cashEntries,
                        bankEntries = input.bankEntries, loans = input.loans, payrollLines = input.payrollLines, advanceLoans = input.advanceLoans,
                        accountMappings = input.accountHeadMappings, fixedAssets = input.fixedAssets, assetBlocks = resolvedBlocks, taxSetting = input.taxSetting
                    )
                    writeReportFormats(folder, "Trial_Balance", "Trial Balance for ${ctx.periodHeading}", Step7B1ReportPdfGenerators.buildTrialBalanceSpec(tb))
                    val cf = FinancialStatementsEngine.computeCashFlowStatement(
                        window = fyWindow, openingBalances = input.openingBalances, capitalEntries = input.capitalEntries,
                        cashEntries = input.cashEntries, bankEntries = input.bankEntries, bankAccounts = input.bankAccounts,
                        loans = input.loans, loanSchedules = input.loanSchedules
                    )
                    writeReportFormats(folder, "Cash_Flow_Statement", "Cash Flow Statement (Operating, Investing, Financing)", Step7B1ReportPdfGenerators.buildCashFlowStatementSpec(cf))
                    markStep(folder, CaPackStepStatus.DONE, "4 financial statements")
                }

                // 02_Sales_and_Purchases (O(1) streaming for 50,000+ docs)
                if (Step7B3Constants.PACK_SEC_02_SALES_PURCHASE in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_02_SALES_PURCHASE
                    markStep(folder, CaPackStepStatus.RUNNING, "Registers & summaries")
                    emitProgress("Building 02_Sales_and_Purchases...")

                    val salesDocs = fyActiveTxns.filter {
                        !it.status.equals("Cancelled", ignoreCase = true) &&
                            (SalesDocTypes.segmentForDocType(it.docType) == "Sales" || it.docType == SalesDocTypes.CREDIT_NOTE)
                    }
                    val purchaseDocs = fyActiveTxns.filter {
                        !it.status.equals("Cancelled", ignoreCase = true) &&
                            (SalesDocTypes.segmentForDocType(it.docType) == "Purchases" || it.docType == SalesDocTypes.DEBIT_NOTE)
                    }

                    Step7B3CaPackSupportingSpecs.writeStreamingTxnRegister(
                        context, input.company, input.printSettings, scratchDir, zip, manifest,
                        folder, "Sale_Register", "Sale Register (${ctx.periodHeading})", ctx.periodHeading,
                        salesDocs, options, isCancelled
                    )
                    Step7B3CaPackSupportingSpecs.writeStreamingTxnRegister(
                        context, input.company, input.printSettings, scratchDir, zip, manifest,
                        folder, "Purchase_Register", "Purchase Register (${ctx.periodHeading})", ctx.periodHeading,
                        purchaseDocs, options, isCancelled
                    )
                    writeReportFormats(
                        folder, "Sales_and_Purchases_Summary", "Monthly Sales & Purchases Summary (${ctx.periodHeading})",
                        Step7B3CaPackSupportingSpecs.buildSalesPurchaseSummarySpec(salesDocs, purchaseDocs, ctx.periodHeading)
                    )
                    markStep(folder, CaPackStepStatus.DONE, "${salesDocs.size} sales • ${purchaseDocs.size} purchases")
                }

                // 03_GST
                if (Step7B3Constants.PACK_SEC_03_GST in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_03_GST
                    markStep(folder, CaPackStepStatus.RUNNING, "GSTR-1, 3B, HSN, Registers & JSON")
                    emitProgress("Building 03_GST...")

                    val gstSetting = input.gstSettings.firstOrNull { !it.isDeleted } ?: GstSettingEntity(
                        id = "default_gst_${options.companyId}",
                        companyId = options.companyId,
                        effectiveFromMs = fyWindow.startMs,
                        gstin = input.company?.gstin.orEmpty(),
                        stateCode = input.company?.stateCode.orEmpty().ifBlank { "27" },
                        stateName = input.company?.stateName.orEmpty().ifBlank { "Maharashtra" },
                        updatedAt = System.currentTimeMillis()
                    )
                    val fullFyGstPeriod = GstPeriod(
                        periodKey = options.fyCode.replace(" ", "_"),
                        label = ctx.periodHeading,
                        fyLabel = options.fyCode,
                        fpCode = "03${fyStartYear + 1}",
                        startMs = fyWindow.startMs,
                        endMs = fyWindow.endMs,
                        isQuarterly = false,
                        endYear = fyStartYear + 1,
                        endMonth1Based = 3
                    )

                    val gstrTxns = if (fyActiveTxns.size > Step7B3CaPackSupportingSpecs.LARGE_TABLE_STREAM_THRESHOLD) {
                        fyActiveTxns.take(Step7B3CaPackSupportingSpecs.LARGE_TABLE_STREAM_THRESHOLD)
                    } else {
                        fyActiveTxns
                    }
                    val gstr1 = Step7A1GstEngine.computeGstr1(fullFyGstPeriod, gstSetting, gstrTxns, input.txnLines, input.txnTaxLines, input.txnLinks, input.payments)
                    val gstr3b = Step7A1GstEngine.computeGstr3b(fullFyGstPeriod, gstSetting, gstrTxns, input.txnLines, input.txnTaxLines, input.txnLinks, input.expenses)

                    val gstExcelEnabled = options.includeExcel || options.includeGstJsonAndExcel
                    writeReportFormats(folder, "GSTR1_B2B_Summary", "GSTR-1 Table 4 B2B Outward Supplies", Step7A1GstReportPdfGenerators.buildGstr1TableSpec(gstr1, Gstr1TableId.TABLE_4_B2B), allowExcel = gstExcelEnabled)
                    writeReportFormats(folder, "GSTR3B_Summary", "GSTR-3B Liability & ITC Summary", Step7A1GstReportPdfGenerators.buildGstr3bFullSpec(gstr3b), allowExcel = gstExcelEnabled)
                    writeReportFormats(folder, "HSN_Summary", "GSTR-1 Table 12 Split HSN Summary (B2B & B2C)", Step7A1GstReportPdfGenerators.buildSplitHsnSummarySpec(gstr1), allowExcel = gstExcelEnabled)
                    writeReportFormats(folder, "Sale_GST_Register", "Outward Sale GST Register", Step7A1GstReportPdfGenerators.buildSaleGstRegisterSpec(gstrTxns, ctx.periodHeading), allowExcel = gstExcelEnabled)
                    writeReportFormats(folder, "Purchase_GST_Register", "Inward Purchase & Expense GST Register", Step7A1GstReportPdfGenerators.buildPurchaseGstRegisterSpec(gstrTxns, input.expenses, ctx.periodHeading), allowExcel = gstExcelEnabled)
                    writeReportFormats(folder, "GST_Filing_Status_and_Reco", "GST Filing Status & Turnover Reconciliation", Step7B2TaxReportPdfGenerators.buildGstTurnoverRecoSpec(itrReport.gstRecoReport), allowExcel = gstExcelEnabled)
                    if (options.includeGstJsonAndExcel) {
                        writeJsonEntry(folder, "GSTR1_${options.fyCode.replace(" ", "_")}.json", "GSTR-1 Offline Portal JSON", Step7A1GstExportEngine.buildGstr1Json(gstr1).toString(2))
                        writeJsonEntry(folder, "GSTR3B_${options.fyCode.replace(" ", "_")}.json", "GSTR-3B Offline Summary JSON", Step7A1GstExportEngine.buildGstr3bJson(gstr3b).toString(2))
                    }
                    markStep(folder, CaPackStepStatus.DONE, "GSTR-1, 3B, HSN & registers")
                }

                // 04_Parties
                if (Step7B3Constants.PACK_SEC_04_PARTIES in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_04_PARTIES
                    markStep(folder, CaPackStepStatus.RUNNING, "Debtors, Creditors & Ledgers")
                    emitProgress("Building 04_Parties...")

                    val activeParties = input.parties.filter { !it.isDeleted }
                    val debtors = activeParties.filter { it.currentBalancePaise > 0L }.sortedByDescending { it.currentBalancePaise }
                    val creditors = activeParties.filter { it.currentBalancePaise < 0L }.sortedBy { it.currentBalancePaise }

                    writeReportFormats(folder, "Sundry_Debtors_Year_End", "Sundry Debtors List with Year-End Receivable Balances", Step7B3CaPackSupportingSpecs.buildPartyBalancesSpec("Sundry Debtors (Receivables)", debtors, true, ctx.periodHeading))
                    writeReportFormats(folder, "Sundry_Creditors_Year_End", "Sundry Creditors List with Year-End Payable Balances", Step7B3CaPackSupportingSpecs.buildPartyBalancesSpec("Sundry Creditors (Payables)", creditors, false, ctx.periodHeading))
                    writeReportFormats(folder, "Party_Ledgers_Summary", "Party-Wise Ledger Entries & Closing Balances", Step7B3CaPackSupportingSpecs.buildPartyLedgerSummarySpec(activeParties, input.partyLedgerEntries, fyWindow.startMs, fyWindow.endMs, ctx.periodHeading))
                    markStep(folder, CaPackStepStatus.DONE, "${debtors.size} debtors • ${creditors.size} creditors")
                }

                // 05_Stock
                if (Step7B3Constants.PACK_SEC_05_STOCK in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_05_STOCK
                    markStep(folder, CaPackStepStatus.RUNNING, "Valuation & movement ledger")
                    emitProgress("Building 05_Stock...")

                    writeReportFormats(folder, "Stock_Summary_and_Valuation", "Year-End Stock Summary & Valuation (${input.stockCostingMethod.name})", Step7B3CaPackSupportingSpecs.buildStockSummarySpec(input.items, input.stockCostingMethod, ctx.periodHeading))
                    writeReportFormats(folder, "Stock_Movement_Ledger", "Stock Cost Layers & Movement Ledger", Step7B3CaPackSupportingSpecs.buildStockMovementSpec(input.items, input.stockCostLayers, ctx.periodHeading))
                    markStep(folder, CaPackStepStatus.DONE, "${input.items.count { !it.isDeleted }} items")
                }

                // 06_Cash_and_Bank
                if (Step7B3Constants.PACK_SEC_06_CASH_BANK in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_06_CASH_BANK
                    markStep(folder, CaPackStepStatus.RUNNING, "Cash book, bank statements & loans")
                    emitProgress("Building 06_Cash_and_Bank...")

                    val fyCash = input.cashEntries.filter { !it.isDeleted && it.entryDate in fyWindow.startMs..fyWindow.endMs }.sortedBy { it.entryDate }
                    val fyBank = input.bankEntries.filter { !it.isDeleted && it.entryDate in fyWindow.startMs..fyWindow.endMs }.sortedBy { it.entryDate }

                    writeReportFormats(folder, "Cash_Book", "Cash Book Register (${ctx.periodHeading})", Step7B3CaPackSupportingSpecs.buildCashBookSpec(fyCash, ctx.periodHeading))
                    writeReportFormats(folder, "Bank_Statements", "Consolidated Bank Statements (${ctx.periodHeading})", Step7B3CaPackSupportingSpecs.buildBankStatementsSpec(input.bankAccounts, fyBank, ctx.periodHeading))
                    writeReportFormats(folder, "Bank_Reconciliation", "Bank Reconciliation Status (Cleared vs Unreconciled)", Step7B3CaPackSupportingSpecs.buildBankRecoSpec(fyBank, ctx.periodHeading))
                    writeReportFormats(folder, "Loans_Summary", "Loans Borrowed & Lent Summary with Interest", Step7B3CaPackSupportingSpecs.buildLoansSummarySpec(input.loans, input.loanSchedules, ctx.periodHeading))
                    markStep(folder, CaPackStepStatus.DONE, "${fyCash.size} cash • ${fyBank.size} bank entries")
                }

                // 07_Expenses_and_Income
                if (Step7B3Constants.PACK_SEC_07_EXPENSES_INCOME in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_07_EXPENSES_INCOME
                    markStep(folder, CaPackStepStatus.RUNNING, "Expenses & other income")
                    emitProgress("Building 07_Expenses_and_Income...")

                    val fyExpenses = input.expenses.filter { !it.isDeleted && it.expenseDate in fyWindow.startMs..fyWindow.endMs }.sortedBy { it.expenseDate }
                    val fyOtherInc = input.otherIncomes.filter { !it.isDeleted && it.incomeDate in fyWindow.startMs..fyWindow.endMs }.sortedBy { it.incomeDate }

                    writeReportFormats(folder, "Expense_Register", "Detailed Expense Register (${ctx.periodHeading})", Step7B3CaPackSupportingSpecs.buildExpenseRegisterSpec(fyExpenses, ctx.periodHeading))
                    writeReportFormats(folder, "Other_Income_Register", "Other Income Register (${ctx.periodHeading})", Step7B3CaPackSupportingSpecs.buildOtherIncomeRegisterSpec(fyOtherInc, ctx.periodHeading))
                    markStep(folder, CaPackStepStatus.DONE, "${fyExpenses.size} expenses • ${fyOtherInc.size} other income")
                }

                // 08_Payroll
                if (Step7B3Constants.PACK_SEC_08_PAYROLL in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_08_PAYROLL
                    markStep(folder, CaPackStepStatus.RUNNING, "Salary, Advances, PF/ESI/PT & Annual")
                    emitProgress("Building 08_Payroll...")

                    val latestMonthKey = input.payrollRuns.filter { !it.isDeleted }.maxByOrNull { it.monthKey }?.monthKey
                        ?: String.format(Locale.ENGLISH, "%04d-03", fyStartYear + 1)

                    writeReportFormats(folder, "Salary_Register", "Payroll Salary Register (${ctx.periodHeading})", Step6BReportPdfGenerators.buildPayrollCostSummarySpec(input.payrollRuns, input.payrollLines, ctx.periodHeading))
                    writeReportFormats(folder, "Advance_Ledger", "Staff Advance & Recovery Ledger (${ctx.periodHeading})", Step6BReportPdfGenerators.buildLiveAdvanceLedgerSpec(input.advanceLoans, input.advanceRecoveries, ctx.periodHeading))
                    writeReportFormats(folder, "PF_ESI_PT_Summary", "Statutory PF, ESI & Professional Tax Summary", Step6BReportPdfGenerators.buildLivePfEsiPtSummarySpec(input.payrollLines, latestMonthKey))
                    writeReportFormats(folder, "Employee_Annual_Summaries", "Employee Annual Salary & Deduction Summary (${ctx.periodHeading})", Step6BReportPdfGenerators.buildEmployeeAnnualSummarySpec(input.employees, input.payrollLines, null, fyStartYear))
                    markStep(folder, CaPackStepStatus.DONE, "${input.employees.count { !it.isDeleted }} employees")
                }

                // 09_Income_Tax
                if (Step7B3Constants.PACK_SEC_09_INCOME_TAX in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_09_INCOME_TAX
                    markStep(folder, CaPackStepStatus.RUNNING, "ITR Data Sheet, Presumptive, Depr, TDS/TCS")
                    emitProgress("Building 09_Income_Tax...")

                    val tdsSecRef = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TDS_GENERAL, options.fyCode, resolvedMaps)
                    val tcsSecRef = TaxLawVersionResolver.sectionFor(Step7B2Constants.CONCEPT_TCS_GENERAL, options.fyCode, resolvedMaps)

                    writeReportFormats(folder, "ITR_Data_Sheet", "Complete 10-Section ITR Data Sheet (${ctx.periodHeading})", Step7B3ItrAndCaPackPdfGenerators.buildItrDataSheetSpec(itrReport))
                    writeReportFormats(folder, "Presumptive_Tax_Helper", "Presumptive Income Computation (${itrReport.presumptiveReport.activeSectionRef})", Step7B2TaxReportPdfGenerators.buildPresumptiveSummarySpec(itrReport.presumptiveReport))
                    writeReportFormats(folder, "Depreciation_Schedule", "Income-Tax Block WDV Depreciation Schedule (${itrReport.depreciationReport.depreciationSectionRef})", Step7B2TaxReportPdfGenerators.buildDepreciationScheduleSpec(itrReport.depreciationReport))
                    writeReportFormats(folder, "Fixed_Asset_Register", "Fixed Asset Register (${ctx.periodHeading})", Step7B2TaxReportPdfGenerators.buildFixedAssetRegisterSpec(ctx, input.fixedAssets, itrReport.depreciationReport.depreciationSectionRef))
                    writeReportFormats(folder, "TDS_Receivable_Ledger", "TDS Receivable & 26AS/AIS Reconciliation ($tdsSecRef)", Step7B2TaxReportPdfGenerators.buildTdsLedgerSpec(ctx, Step7B2Constants.TDS_RECEIVABLE, input.tdsEntries, tdsSecRef))
                    writeReportFormats(folder, "TDS_Payable_Ledger", "TDS Payable & Challan Deposit Ledger ($tdsSecRef)", Step7B2TaxReportPdfGenerators.buildTdsLedgerSpec(ctx, Step7B2Constants.TDS_PAYABLE, input.tdsEntries, tdsSecRef))
                    writeReportFormats(folder, "TCS_Ledger", "TCS Collected & Paid Ledger ($tcsSecRef)", Step7B2TaxReportPdfGenerators.buildTcsLedgerSpec(ctx, input.tcsEntries, tcsSecRef))
                    writeReportFormats(folder, "Advance_Tax_and_Challans", "Advance Tax Estimate & Self-Assessment Challans (${itrReport.advanceTaxReport.advanceTaxSectionRef})", Step7B2TaxReportPdfGenerators.buildAdvanceTaxSpec(itrReport.advanceTaxReport, input.advanceTaxPayments))
                    writeReportFormats(folder, "GST_Turnover_Reconciliation", "Books vs GST Filed Turnover Reconciliation", Step7B2TaxReportPdfGenerators.buildGstTurnoverRecoSpec(itrReport.gstRecoReport))
                    writeReportFormats(folder, "Capital_Drawings_and_Other_ITR_Data", "Owner Capital, Drawings, Bank Interest & Bank Accounts", Step7B2TaxReportPdfGenerators.buildOtherItrDataSpec(itrReport.otherItrReport))
                    markStep(folder, CaPackStepStatus.DONE, "10 income-tax schedules")
                }

                // 10_Invoices (Optional — month-wise sub-folders)
                if (Step7B3Constants.PACK_SEC_10_INVOICES in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_10_INVOICES
                    markStep(folder, CaPackStepStatus.RUNNING, "Month-wise invoice & bill PDFs")
                    emitProgress("Building 10_Invoices...")

                    val invoiceDocs = fyActiveTxns.filter {
                        !it.status.equals("Cancelled", ignoreCase = true) &&
                            it.docType in setOf(SalesDocTypes.TAX_INVOICE, SalesDocTypes.BILL_OF_SUPPLY, SalesDocTypes.CASH_SALE, SalesDocTypes.PURCHASE_BILL)
                    }.sortedBy { it.txnDate }.take(MAX_INDIVIDUAL_INVOICE_PDFS)

                    val linesByTxn = input.txnLines.filter { !it.isDeleted }.groupBy { it.txnId }
                    val taxByTxn = input.txnTaxLines.filter { !it.isDeleted }.groupBy { it.txnId }
                    val partyById = input.parties.associateBy { it.id }

                    var invCount = 0
                    invoiceDocs.forEach { doc ->
                        checkCancel()
                        val monthFolder = monthFolderFmt.format(Date(doc.txnDate))
                        val safeDocNo = doc.docNumber.replace(Regex("[^A-Za-z0-9_-]+"), "_").ifBlank { doc.id.take(10) }
                        val res = ClassicGstInvoicePdfGenerator.generate(
                            context = context, company = input.company, txn = doc,
                            lines = linesByTxn[doc.id].orEmpty(), charges = emptyList(),
                            taxLines = taxByTxn[doc.id].orEmpty(), party = partyById[doc.partyId]
                        )
                        try {
                            val zipPath = "$folder/$monthFolder/$safeDocNo.pdf"
                            zip.addFileEntry(zipPath, res.file, isCancelled)
                            manifest += CaPackManifestEntry(zipPath, "$folder/$monthFolder", "${doc.docType} ${doc.docNumber} — ${doc.partyName.ifBlank { "Party" }}", "PDF", res.pageCount, res.file.length())
                            invCount++
                        } finally {
                            if (res.file.absolutePath.contains("exports")) runCatching { res.file.delete() }
                        }
                    }
                    markStep(folder, CaPackStepStatus.DONE, "$invCount invoice/bill PDF(s)")
                }

                // 11_Attachments (Optional)
                if (Step7B3Constants.PACK_SEC_11_ATTACHMENTS in effectiveSections) {
                    val folder = Step7B3Constants.PACK_SEC_11_ATTACHMENTS
                    markStep(folder, CaPackStepStatus.RUNNING, "Receipts & local attachments")
                    emitProgress("Building 11_Attachments...")

                    val activeAtt = input.attachments.filter { !it.isDeleted }
                    var copiedCount = 0
                    val manifestCsvRows = mutableListOf<List<String>>()
                    activeAtt.forEachIndexed { idx, att ->
                        checkCancel()
                        val f = File(att.localPath)
                        val safeName = att.fileName.replace(Regex("[^A-Za-z0-9._-]+"), "_").ifBlank { "attachment_${idx + 1}.bin" }
                        if (f.exists() && f.isFile && f.canRead()) {
                            val zipPath = "$folder/${idx + 1}_$safeName"
                            zip.addFileEntry(zipPath, f, isCancelled)
                            manifest += CaPackManifestEntry(zipPath, folder, "Attachment (${att.ownerRecordType}): ${att.fileName}", "FILE", 0, f.length())
                            manifestCsvRows += listOf(att.ownerRecordType, att.ownerRecordId, att.fileName, att.mimeType, "INCLUDED", zipPath)
                            copiedCount++
                        } else {
                            manifestCsvRows += listOf(att.ownerRecordType, att.ownerRecordId, att.fileName, att.mimeType, "MISSING_ON_DISK", "")
                        }
                    }
                    val attCsvFile = File(scratchDir, "Attachments_Index.csv")
                    try {
                        StreamingTabularFileWriter.writeCsvStreaming(
                            outFile = attCsvFile,
                            headers = listOf("Record Type", "Record ID", "File Name", "MIME Type", "Status", "ZIP Path"),
                            rowCount = manifestCsvRows.size,
                            rowProvider = { manifestCsvRows[it] },
                            isCancelled = isCancelled
                        )
                        val zipPath = "$folder/Attachments_Index.csv"
                        zip.addFileEntry(zipPath, attCsvFile, isCancelled)
                        manifest += CaPackManifestEntry(zipPath, folder, "Index of local receipts & attachments", "CSV", 0, attCsvFile.length())
                    } finally {
                        attCsvFile.delete()
                    }
                    markStep(folder, CaPackStepStatus.DONE, "$copiedCount attachment file(s)")
                }

                // 00_Index.pdf (Master Cover + Exact ZIP TOC + Checklist + Assumptions)
                checkCancel()
                markStep("index", CaPackStepStatus.RUNNING, "Generating 00_Index.pdf")
                emitProgress("Generating 00_Index.pdf master cover & contents...")

                val indexSpec = Step7B3ItrAndCaPackPdfGenerators.buildCaPackIndexPdfSpec(
                    company = input.company,
                    setting = input.taxSetting,
                    itrReport = itrReport,
                    checklist = checklist,
                    manifest = manifest,
                    stockCostingMethod = input.stockCostingMethod,
                    isPasswordProtected = options.isPasswordProtected
                )
                indexSpecFinal = indexSpec
                val tmpIndexPdf = File(scratchDir, "00_Index.pdf")
                try {
                    val idxRes = VanijyaReportPdfEngine.renderReportPdf(context, input.company, indexSpec, input.printSettings, tmpIndexPdf)
                    zip.addFileEntry("00_Index.pdf", idxRes.file, isCancelled)
                } finally {
                    tmpIndexPdf.delete()
                }
            }

            checkCancel()
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            markStep("index", CaPackStepStatus.DONE, "${manifest.size + 1} files packed")
            emitProgress("CA Pack ready (${Step7B3ItrAndCaPackPdfGenerators.formatBytesCompact(finalFile.length())})", CaPackBuildPhase.COMPLETED)

            return CaPackBuildResult(
                buildId = buildId,
                fyCode = options.fyCode,
                lawVersion = ctx.lawVersion,
                outputFile = finalFile,
                fileName = finalFileName,
                fileSizeBytes = finalFile.length(),
                totalFilesCount = manifest.size + 1,
                isPasswordProtected = options.isPasswordProtected,
                manifest = manifest,
                indexSpec = indexSpecFinal!!,
                itrReport = itrReport,
                checklist = checklist
            )
        } catch (ce: CaPackCancelledException) {
            runCatching { partFile.delete() }
            runCatching { finalFile.delete() }
            emitProgress("CA Pack build cancelled — partial archive removed", CaPackBuildPhase.CANCELLED)
            throw ce
        } catch (t: Throwable) {
            runCatching { partFile.delete() }
            emitProgress(t.message ?: "CA Pack build failed", CaPackBuildPhase.FAILED, error = t.message ?: "Unknown error")
            throw t
        } finally {
            runCatching { scratchDir.deleteRecursively() }
        }
    }
}
