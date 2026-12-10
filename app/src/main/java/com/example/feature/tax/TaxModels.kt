package com.example.feature.tax

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AssetBlockEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.DepreciationEntryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.ItemEntity
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.TaxInstalmentDateEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TaxSlabEntity
import com.example.core.database.AttachmentEntity
import com.example.core.database.CaPackLogEntity
import com.example.core.database.ItrDatasheetNoteEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TdsSectionEntity
import com.example.core.database.TxnEntity
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.model.CaPackBuildOptions
import com.example.core.model.CaPackBuildProgress
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarController
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.model.Money
import com.example.core.model.ResolvedTaxLawContext
import com.example.core.model.Step7B2Constants
import com.example.core.model.StockCostingMethod
import com.example.core.model.TdsSuggestionResult
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.ReportPdfDocumentSpec
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TaxSubView {
    HUB,
    ITR_DATA_SHEET,
    FY_CHECKLIST,
    CA_PACK_BUILDER,
    TAX_DETAILS,
    PRESUMPTIVE,
    ASSETS,
    TDS_TCS,
    ADVANCE_TAX,
    OTHER_DATA,
    GST_RECO
}

data class TaxScreenData(
    val activeCompany: CompanyEntity? = null,
    val fyStartMonth: Int = 4,
    val stockCostingMethod: StockCostingMethod = StockCostingMethod.WEIGHTED_AVERAGE,
    val hideAmounts: Boolean = false,
    val decimals: Int = 2,
    val pdfPrintSettings: PdfPrintSettings = PdfPrintSettings(),
    val lastBackupTimestampMs: Long = 0L,
    // Step 7B-2 tables
    val taxSettings: List<TaxSettingEntity> = emptyList(),
    val lawSectionMaps: List<LawSectionMapEntity> = emptyList(),
    val assetBlocks: List<AssetBlockEntity> = emptyList(),
    val fixedAssets: List<FixedAssetEntity> = emptyList(),
    val depreciationEntries: List<DepreciationEntryEntity> = emptyList(),
    val tdsSections: List<TdsSectionEntity> = emptyList(),
    val tdsEntries: List<TdsEntryEntity> = emptyList(),
    val tcsEntries: List<TcsEntryEntity> = emptyList(),
    val advanceTaxPayments: List<AdvanceTaxPaymentEntity> = emptyList(),
    val taxSlabs: List<TaxSlabEntity> = emptyList(),
    val taxInstalmentDates: List<TaxInstalmentDateEntity> = emptyList(),
    // Cross-module read-only data for books profit, balance sheet, turnover, bank interest & GST reco
    val transactions: List<TxnEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val otherIncomes: List<OtherIncomeEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val items: List<ItemEntity> = emptyList(),
    val stockCostLayers: List<StockCostLayerEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val cashEntries: List<CashEntryEntity> = emptyList(),
    val bankEntries: List<BankEntryEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val loanSchedules: List<LoanScheduleEntity> = emptyList(),
    val payrollLines: List<PayrollLineEntity> = emptyList(),
    val advanceLoans: List<AdvanceLoanEntity> = emptyList(),
    val openingBalances: List<OpeningBalanceEntity> = emptyList(),
    val capitalEntries: List<CapitalEntryEntity> = emptyList(),
    val accountHeadMappings: List<AccountHeadMappingEntity> = emptyList(),
    val gstSettings: List<GstSettingEntity> = emptyList(),
    val gstReturnSnapshots: List<GstReturnSnapshotEntity> = emptyList(),
    // Step 7B-3 data
    val partyLedgerEntries: List<PartyLedgerEntryEntity> = emptyList(),
    val attachments: List<AttachmentEntity> = emptyList(),
    val caPackLogs: List<CaPackLogEntity> = emptyList(),
    val itrDatasheetNotes: List<ItrDatasheetNoteEntity> = emptyList(),
    val caPackProgress: CaPackBuildProgress = CaPackBuildProgress()
)

data class TaxScreenCallbacks(
    val onSaveTaxSetting: (TaxSettingEntity, Boolean, () -> Unit) -> Unit = { _, _, cb -> cb() },
    val onSaveLawSectionMap: (LawSectionMapEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveAssetBlock: (AssetBlockEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveFixedAsset: (FixedAssetEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onDeleteFixedAsset: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveTdsSection: (TdsSectionEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveTdsEntry: (TdsEntryEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onDeleteTdsEntry: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onUpdateTdsForm26As: (String, Long, () -> Unit) -> Unit = { _, _, cb -> cb() },
    val onSaveTcsEntry: (TcsEntryEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onDeleteTcsEntry: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onUpdateTcsForm26As: (String, Long, () -> Unit) -> Unit = { _, _, cb -> cb() },
    val onRecordAdvanceTaxChallan: (
        fyCode: String,
        instalmentLabel: String,
        paymentDateMs: Long,
        amountPaise: Long,
        bsrCode: String,
        challanSerialNo: String,
        paymentMode: String,
        bankAccountId: String,
        bankAccountName: String,
        postAsTaxExpense: Boolean,
        note: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, cb -> cb() },
    val onDeleteAdvanceTaxChallan: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveTaxSlab: (TaxSlabEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveTaxInstalmentDate: (TaxInstalmentDateEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onOpenBackupSettings: () -> Unit = {},
    val onOpenReports: () -> Unit = {},
    val onSaveItrDatasheetNote: (ItrDatasheetNoteEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onDeleteItrDatasheetNote: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onStartCaPackBuild: (CaPackBuildOptions) -> Unit = {},
    val onCancelCaPackBuild: () -> Unit = {},
    val onResetCaPackProgress: () -> Unit = {},
    val onDeleteCaPackLog: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onNavigateExternalRoute: (String) -> Unit = {},
    val onBack: () -> Unit = {}
)

data class TaxHubProps(
    val data: TaxScreenData = TaxScreenData(),
    val callbacks: TaxScreenCallbacks = TaxScreenCallbacks()
)

data class Step7B2SettingsProps(
    val activeCompany: CompanyEntity? = null,
    val fyStartMonth: Int = 4,
    val taxSettings: List<TaxSettingEntity> = emptyList(),
    val lawSectionMaps: List<LawSectionMapEntity> = emptyList(),
    val assetBlocks: List<AssetBlockEntity> = emptyList(),
    val tdsSections: List<TdsSectionEntity> = emptyList(),
    val taxSlabs: List<TaxSlabEntity> = emptyList(),
    val taxInstalmentDates: List<TaxInstalmentDateEntity> = emptyList(),
    val onSaveTaxSetting: (TaxSettingEntity, Boolean, () -> Unit) -> Unit = { _, _, cb -> cb() },
    val onSaveLawSectionMap: (LawSectionMapEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveAssetBlock: (AssetBlockEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveTdsSection: (TdsSectionEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveTaxSlab: (TaxSlabEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveTaxInstalmentDate: (TaxInstalmentDateEntity, () -> Unit) -> Unit = { _, cb -> cb() }
)

fun taxFormatMoney(paise: Long, hideAmounts: Boolean, decimals: Int = 2): String =
    if (hideAmounts) "₹ ••••" else Money(paise).formatIndian(decimals = decimals)

fun taxFormatDate(epochMs: Long): String =
    if (epochMs <= 0L) "—" else SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(epochMs))

fun taxFormatBps(bps: Int): String {
    val w = bps / 100
    val f = bps % 100
    return if (f == 0) "$w%" else "$w.${f.toString().padStart(2, '0')}%"
}

fun parseRupeesToPaise(input: String): Long {
    val cleaned = input.replace(",", "").replace("₹", "").trim()
    if (cleaned.isBlank()) return 0L
    val neg = cleaned.startsWith("-")
    val unsigned = if (neg) cleaned.substring(1) else cleaned
    val parts = unsigned.split(".")
    val whole = parts.getOrNull(0)?.filter { it.isDigit() }?.toLongOrNull() ?: 0L
    val fracRaw = parts.getOrNull(1)?.filter { it.isDigit() }?.take(2)?.padEnd(2, '0') ?: "00"
    val frac = fracRaw.toLongOrNull() ?: 0L
    val paise = whole * 100L + frac
    return if (neg) -paise else paise
}

fun formatPaiseForInput(paise: Long): String {
    if (paise == 0L) return ""
    val whole = paise / 100L
    val frac = kotlin.math.abs(paise % 100L)
    return if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
}

fun exportTaxSpecFile(
    context: Context,
    company: CompanyEntity?,
    spec: ReportPdfDocumentSpec,
    printSettings: PdfPrintSettings,
    format: String // PDF | XLSX | CSV
): File {
    return when (format.uppercase(Locale.ENGLISH)) {
        "XLSX" -> VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, company, spec)
        "CSV" -> VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
        else -> VanijyaReportPdfEngine.renderReportPdf(context, company, spec, printSettings).file
    }
}

/**
 * Mandatory law-version & CA-verification banner shown on every Step 7B-2 tax screen.
 * Strictly displays a single active Act for the selected FY (never mixes 1961 & 2025).
 */
@Composable
fun TaxLawDisclaimerBanner(
    lawContext: ResolvedTaxLawContext,
    sectionRef: String = "",
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tax_law_disclaimer_banner"),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Policy,
                        contentDescription = "Applicable Income-tax Law",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = lawContext.periodHeading,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StatusChip(
                    text = if (lawContext.lawVersion == Step7B2Constants.LAW_2025) "2025 Act" else "1961 Act",
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = buildString {
                    append(lawContext.actDisplayName)
                    if (sectionRef.isNotBlank()) append(" • $sectionRef")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Disclaimer",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${Step7B2Constants.TAX_DISCLAIMER_NOTE}. Vanijya prepares support data offline and does not file returns.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

/**
 * Non-forcing TDS deduction suggestion banner used on Purchase Bill and Expense forms.
 * Never blocks saving; lets the user optionally record a TDS Payable entry in one tap or dismiss.
 */
@Composable
fun TdsSuggestionBanner(
    suggestion: TdsSuggestionResult,
    onRecordTds: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tds_suggestion_banner"),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = "TDS Suggestion",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Optional TDS Check: ${suggestion.activeLawSectionLabel}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("tds_suggestion_dismiss")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss TDS suggestion",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = "${suggestion.nature} • Suggested ${taxFormatBps(suggestion.appliedRateBps)} = ${Money(suggestion.suggestedTdsPaise).formatIndian()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${suggestion.thresholdReason}. ${Step7B2Constants.TAX_DISCLAIMER_NOTE}.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("tds_suggestion_skip_btn")
                ) {
                    Text("Ignore")
                }
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = onRecordTds,
                    modifier = Modifier.testTag("tds_suggestion_record_btn")
                ) {
                    Text("Record TDS Entry", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

internal fun VanijyaSnackbarController.showSuccess(message: String) =
    show(message = message, type = VanijyaSnackbarType.SUCCESS)

internal fun VanijyaSnackbarController.showError(message: String) =
    show(message = message, type = VanijyaSnackbarType.ERROR)

internal fun VanijyaSnackbarController.showInfo(message: String) =
    show(message = message, type = VanijyaSnackbarType.INFO)

/**
 * Thin wrapper around shared [BottomActionBar] rendering 1 or 2 [VanijyaButton] actions.
 */
@Composable
internal fun TaxBottomBar(
    primaryLabel: String,
    primaryIcon: ImageVector,
    primaryTestTag: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String? = null,
    secondaryIcon: ImageVector? = null,
    secondaryTestTag: String? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    BottomActionBar {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (secondaryLabel != null && onSecondaryClick != null) {
                VanijyaButton(
                    text = secondaryLabel,
                    icon = secondaryIcon,
                    isOutlined = true,
                    onClick = onSecondaryClick,
                    testTag = secondaryTestTag ?: "tax_secondary_btn",
                    modifier = Modifier.weight(1f)
                )
            }
            VanijyaButton(
                text = primaryLabel,
                icon = primaryIcon,
                onClick = onPrimaryClick,
                testTag = primaryTestTag,
                modifier = Modifier.weight(if (secondaryLabel != null) 1.25f else 1f)
            )
        }
    }
}

