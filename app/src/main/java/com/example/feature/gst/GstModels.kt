package com.example.feature.gst

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.CompanyEntity
import com.example.core.database.EinvoiceInfoEntity
import com.example.core.database.EwayInfoEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GstDueDateEntity
import com.example.core.database.GstExportLogEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.Gstr2bImportEntity
import com.example.core.database.Gstr2bRowEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.model.GstConstants
import com.example.core.model.Gstr1TableId
import com.example.core.model.Money
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.PdfPrintSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GstSubView {
    HUB,
    GSTR1,
    GSTR3B,
    HSN,
    REGISTERS,
    TAX_PAYABLE,
    CALENDAR,
    VALIDATION,
    EXPORT,
    GST_DETAILS,
    GSTR2B,
    GSTR9,
    EINVOICE_EWAY
}

data class GstScreenData(
    val activeCompany: CompanyEntity? = null,
    val gstSettings: List<GstSettingEntity> = emptyList(),
    val gstReturnSnapshots: List<GstReturnSnapshotEntity> = emptyList(),
    val gstExportLogs: List<GstExportLogEntity> = emptyList(),
    val gstDueDates: List<GstDueDateEntity> = emptyList(),
    val einvoiceInfos: List<EinvoiceInfoEntity> = emptyList(),
    val ewayInfos: List<EwayInfoEntity> = emptyList(),
    val gstr2bImports: List<Gstr2bImportEntity> = emptyList(),
    val gstr2bRows: List<Gstr2bRowEntity> = emptyList(),
    val transactions: List<TxnEntity> = emptyList(),
    val txnLines: List<TxnLineEntity> = emptyList(),
    val txnTaxLines: List<TxnTaxLineEntity> = emptyList(),
    val txnLinks: List<TxnLinkEntity> = emptyList(),
    val payments: List<PaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val hideAmounts: Boolean = false,
    val decimals: Int = 2,
    val pdfPrintSettings: PdfPrintSettings = PdfPrintSettings()
)

data class GstScreenCallbacks(
    val onSaveGstSetting: (GstSettingEntity, (GstSettingEntity) -> Unit) -> Unit = { s, cb -> cb(s) },
    val onSaveReturnSnapshot: (GstReturnSnapshotEntity, (GstReturnSnapshotEntity) -> Unit) -> Unit = { s, cb -> cb(s) },
    val onRecordExportLog: (GstExportLogEntity, (GstExportLogEntity) -> Unit) -> Unit = { l, cb -> cb(l) },
    val onSaveGstDueDate: (GstDueDateEntity, (GstDueDateEntity) -> Unit) -> Unit = { d, cb -> cb(d) },
    val onSaveEinvoiceInfo: (EinvoiceInfoEntity, (EinvoiceInfoEntity) -> Unit) -> Unit = { e, cb -> cb(e) },
    val onSaveEwayInfo: (EwayInfoEntity, (EwayInfoEntity) -> Unit) -> Unit = { e, cb -> cb(e) },
    val onSaveGstr2bReconciliation: (Gstr2bImportEntity, List<Gstr2bRowEntity>, (Gstr2bImportEntity) -> Unit) -> Unit = { imp, _, cb -> cb(imp) },
    val onUpdateGstr2bRowAction: (Gstr2bRowEntity, Boolean, Boolean, (Gstr2bRowEntity) -> Unit) -> Unit = { r, _, _, cb -> cb(r) },
    val onOpenTransaction: (String) -> Unit = {},
    val onOpenExpense: (String) -> Unit = {},
    val onOpenSettingsGst: () -> Unit = {},
    val onBack: () -> Unit = {}
)

data class GstHubProps(
    val data: GstScreenData = GstScreenData(),
    val callbacks: GstScreenCallbacks = GstScreenCallbacks()
)

fun gstFormatMoney(paise: Long, hideAmounts: Boolean, decimals: Int = 2): String =
    if (hideAmounts) "₹ ••••" else Money(paise).formatIndian(decimals = decimals)

fun gstFormatRate(bps: Int): String =
    if (bps % 100 == 0) "${bps / 100}%" else String.format(Locale.ENGLISH, "%.2f%%", bps / 100.0)

fun gstFormatDate(ms: Long): String =
    if (ms > 0L) SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date(ms)) else "—"

@Composable
fun GstDisclaimerBanner(
    text: String = GstConstants.DISCLAIMER_VERIFY_RULES,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "GST verification note",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun GstKeyValueLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (boldValue) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = valueColor,
            maxLines = 1
        )
    }
}

@Composable
fun GstSourceDocumentsSheet(
    title: String,
    subtitle: String,
    transactions: List<TxnEntity>,
    expenses: List<ExpenseEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onOpenTransaction: (String) -> Unit,
    onOpenExpense: (String) -> Unit,
    onDismiss: () -> Unit
) {
    GlassSheet(
        onDismissRequest = onDismiss,
        title = title,
        subtitle = subtitle
    ) {
        if (transactions.isEmpty() && expenses.isEmpty()) {
            Text(
                text = "No source documents linked to this figure in the selected period.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            transactions.forEachIndexed { idx, txn ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onDismiss()
                            onOpenTransaction(txn.id)
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${txn.docNumber} • ${txn.partyName.ifBlank { "Cash / Walk-in" }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${SalesDocTypes.displayLabel(txn.docType)} • ${gstFormatDate(txn.txnDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = gstFormatMoney(txn.grandTotalPaise, hideAmounts, decimals),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open document",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < transactions.lastIndex || expenses.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
            expenses.forEachIndexed { idx, exp ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            onDismiss()
                            onOpenExpense(exp.id)
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${exp.billNumber.ifBlank { exp.expenseNumber.ifBlank { "Expense" } }} • ${exp.vendorName.ifBlank { exp.categoryName }}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "GST Expense (${if (exp.itcEligible) "ITC Eligible" else "Ineligible"}) • ${gstFormatDate(exp.expenseDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = gstFormatMoney(exp.gstTotalPaise, hideAmounts, decimals),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open expense",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < expenses.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
