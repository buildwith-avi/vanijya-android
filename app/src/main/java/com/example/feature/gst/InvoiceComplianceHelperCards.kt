package com.example.feature.gst

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.CompanyEntity
import com.example.core.database.EinvoiceInfoEntity
import com.example.core.database.EwayInfoEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.FilterDropdownChip
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.EinvoiceEwayEngine
import com.example.core.model.Step7A2Constants
import com.example.core.pdf.Step7A2GstExportEngine
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reusable E-Invoice & E-Way Bill cards embedded in the Invoice Detail screen (`SalesFoundationScreen`).
 * - E-Invoice card appears ONLY when `gstSetting.eInvoiceApplicable == true` AND document is B2B/Export/CDN.
 * - E-Way Bill card appears on invoices and delivery challans with threshold warning chip.
 */
@Composable
fun InvoiceComplianceHelperSection(
    company: CompanyEntity?,
    gstSetting: GstSettingEntity,
    txn: TxnEntity,
    lines: List<TxnLineEntity>,
    party: PartyEntity?,
    einvoiceInfo: EinvoiceInfoEntity?,
    ewayInfo: EwayInfoEntity?,
    onSaveEinvoice: (EinvoiceInfoEntity) -> Unit,
    onSaveEway: (EwayInfoEntity) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH) }

    val showEinvoice = EinvoiceEwayEngine.isEinvoiceEligible(gstSetting, txn)
    val showEway = EinvoiceEwayEngine.supportsEwayBill(txn)

    var showIrnSheet by remember { mutableStateOf(false) }
    var showEwaySheet by remember { mutableStateOf(false) }
    var validationErrors by remember { mutableStateOf<List<String>>(emptyList()) }

    if (showEinvoice) {
        val status = EinvoiceEwayEngine.resolveEinvoiceStatus(einvoiceInfo)
        val statusColor = when (status) {
            Step7A2Constants.EINVOICE_IRN_ADDED -> EmeraldPrimary
            Step7A2Constants.EINVOICE_JSON_EXPORTED -> PurchaseBlue
            else -> AmberSale
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("invoice_detail_einvoice_card"),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "E-Invoice (Offline IRP Helper)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusChip(
                        text = Step7A2Constants.einvoiceStatusLabel(status),
                        color = statusColor
                    )
                }

                if (einvoiceInfo?.irn?.isNotBlank() == true) {
                    Text(
                        text = "IRN: ${einvoiceInfo.irn}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Ack No: ${einvoiceInfo.ackNo.ifBlank { "—" }} • Date: ${gstFormatDate(einvoiceInfo.ackDateMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Export JSON (schema v${gstSetting.einvoiceSchemaVersion}) to upload on the IRP portal, then enter the IRN & Signed QR to print on the PDF.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VanijyaButton(
                        text = "Export e-invoice JSON",
                        icon = Icons.Default.FileUpload,
                        isOutlined = true,
                        onClick = {
                            val check = EinvoiceEwayEngine.validateEinvoiceForExport(company, gstSetting, txn, lines, party)
                            if (!check.isValid) {
                                validationErrors = check.errors
                            } else {
                                val res = Step7A2GstExportEngine.exportSingleEinvoiceJson(context, company, gstSetting, txn, lines, party)
                                val updated = (einvoiceInfo ?: EinvoiceInfoEntity(
                                    id = "",
                                    companyId = txn.companyId,
                                    txnId = txn.id,
                                    docNumber = txn.docNumber
                                )).copy(
                                    status = if (einvoiceInfo?.irn?.isNotBlank() == true) Step7A2Constants.EINVOICE_IRN_ADDED else Step7A2Constants.EINVOICE_JSON_EXPORTED,
                                    schemaVersion = res.schemaVersion,
                                    lastJsonFileName = res.fileName,
                                    jsonExportedAtMs = System.currentTimeMillis()
                                )
                                onSaveEinvoice(updated)
                                VanijyaPdfPrintAndShareHelper.shareFile(context, res.file, "application/json", "Share E-Invoice JSON")
                                onMessage("Exported ${res.fileName} for manual IRP upload")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "invoice_export_einvoice_json_btn"
                    )
                    VanijyaButton(
                        text = if (einvoiceInfo?.irn?.isNotBlank() == true) "Edit IRN" else "Add IRN / QR",
                        icon = Icons.Default.QrCode2,
                        onClick = { showIrnSheet = true },
                        modifier = Modifier.weight(1f),
                        testTag = "invoice_add_irn_btn"
                    )
                }
            }
        }
    }

    if (showEway) {
        val needsWarning = EinvoiceEwayEngine.isEwayRequiredWarning(gstSetting, txn, ewayInfo)

        GlassCard(
            modifier = Modifier.fillMaxWidth().testTag("invoice_detail_eway_card"),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "E-Way Bill",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    when {
                        ewayInfo?.ewayBillNo?.isNotBlank() == true -> StatusChip(text = "EWB Added", color = EmeraldPrimary)
                        needsWarning -> StatusChip(text = "E-way required", color = CoralError)
                        else -> StatusChip(text = "Optional", color = PurchaseBlue)
                    }
                }

                if (ewayInfo != null) {
                    if (ewayInfo.ewayBillNo.isNotBlank()) {
                        Text(
                            text = "EWB No: ${ewayInfo.ewayBillNo} • Valid until ${gstFormatDate(ewayInfo.validUntilMs)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = EmeraldPrimary
                        )
                    }
                    Text(
                        text = "${ewayInfo.transportMode} • Vehicle: ${ewayInfo.vehicleNo.ifBlank { "—" }} • ${ewayInfo.distanceKm} km (${ewayInfo.fromPlace.ifBlank { "—" }} → ${ewayInfo.toPlace.ifBlank { "—" }})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = if (needsWarning) {
                            "Document value exceeds ${gstFormatMoney(gstSetting.ewayThresholdPaise, false, 0)} threshold. Add transport details & export E-Way JSON."
                        } else {
                            "Store transporter, vehicle, distance & E-Way Bill number to print on the PDF."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (needsWarning) CoralError else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VanijyaButton(
                        text = "Edit E-Way",
                        icon = Icons.Default.Edit,
                        isOutlined = true,
                        onClick = { showEwaySheet = true },
                        modifier = Modifier.weight(1f),
                        testTag = "invoice_edit_eway_btn"
                    )
                    VanijyaButton(
                        text = "Export JSON",
                        icon = Icons.Default.LocalShipping,
                        onClick = {
                            val check = EinvoiceEwayEngine.validateEwayForExport(company, gstSetting, txn, ewayInfo)
                            if (!check.isValid) {
                                validationErrors = check.errors
                            } else if (ewayInfo != null) {
                                val res = Step7A2GstExportEngine.exportEwayBulkJson(
                                    context,
                                    company,
                                    gstSetting,
                                    listOf(Triple(txn, ewayInfo, lines)),
                                    party?.let { mapOf(it.id to it) } ?: emptyMap(),
                                    txn.docNumber
                                )
                                onSaveEway(
                                    ewayInfo.copy(
                                        schemaVersion = res.schemaVersion,
                                        lastJsonFileName = res.fileName,
                                        jsonExportedAtMs = System.currentTimeMillis()
                                    )
                                )
                                VanijyaPdfPrintAndShareHelper.shareFile(context, res.file, "application/json", "Share E-Way Bill JSON")
                                onMessage("Exported ${res.fileName} for NIC E-Way upload")
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "invoice_export_eway_json_btn"
                    )
                }
            }
        }
    }

    // IRN & Signed QR Entry Sheet
    if (showIrnSheet) {
        var irnInput by remember(einvoiceInfo) { mutableStateOf(einvoiceInfo?.irn.orEmpty()) }
        var ackNoInput by remember(einvoiceInfo) { mutableStateOf(einvoiceInfo?.ackNo.orEmpty()) }
        var ackDateText by remember(einvoiceInfo) {
            mutableStateOf(
                dateFmt.format(Date(einvoiceInfo?.ackDateMs?.takeIf { it > 0L } ?: System.currentTimeMillis()))
            )
        }
        var signedQrInput by remember(einvoiceInfo) { mutableStateOf(einvoiceInfo?.signedQrText.orEmpty()) }

        GlassSheet(
            onDismissRequest = { showIrnSheet = false },
            title = "Enter E-Invoice IRN & QR",
            subtitle = "${txn.docNumber} • Printed on Classic GST PDF",
            bottomBar = {
                BottomActionBar {
                    VanijyaButton(
                        text = "Save E-Invoice Details",
                        onClick = {
                            val parsedAckMs = runCatching { dateFmt.parse(ackDateText.trim())?.time }.getOrNull() ?: System.currentTimeMillis()
                            val info = (einvoiceInfo ?: EinvoiceInfoEntity(
                                id = "",
                                companyId = txn.companyId,
                                txnId = txn.id,
                                docNumber = txn.docNumber
                            )).copy(
                                irn = irnInput.trim(),
                                ackNo = ackNoInput.trim(),
                                ackDateMs = parsedAckMs,
                                signedQrText = signedQrInput.trim()
                            )
                            onSaveEinvoice(info)
                            onMessage("Saved IRN & QR details for ${txn.docNumber}")
                            showIrnSheet = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "einvoice_save_irn_btn"
                    )
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = irnInput,
                    onValueChange = { irnInput = it.trim() },
                    label = { Text("IRN (64-character hash from portal)") },
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("einvoice_irn_input")
                )
                OutlinedTextField(
                    value = ackNoInput,
                    onValueChange = { ackNoInput = it.trim() },
                    label = { Text("Acknowledgement Number") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("einvoice_ack_no_input")
                )
                OutlinedTextField(
                    value = ackDateText,
                    onValueChange = { ackDateText = it },
                    label = { Text("Acknowledgement Date (DD-MM-YYYY)") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = signedQrInput,
                    onValueChange = { signedQrInput = it },
                    label = { Text("Signed QR Code Text (optional — paste or scan)") },
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    // E-Way Bill Form Sheet
    if (showEwaySheet) {
        var transporterName by remember(ewayInfo) { mutableStateOf(ewayInfo?.transporterName.orEmpty()) }
        var transporterId by remember(ewayInfo) { mutableStateOf(ewayInfo?.transporterId.orEmpty()) }
        var vehicleNo by remember(ewayInfo) { mutableStateOf(ewayInfo?.vehicleNo.orEmpty()) }
        var mode by remember(ewayInfo) { mutableStateOf(ewayInfo?.transportMode ?: Step7A2Constants.MODE_ROAD) }
        var distanceText by remember(ewayInfo) { mutableStateOf((ewayInfo?.distanceKm ?: 50).toString()) }
        var fromPlace by remember(ewayInfo) { mutableStateOf(ewayInfo?.fromPlace?.ifBlank { gstSetting.stateName } ?: gstSetting.stateName) }
        var fromPin by remember(ewayInfo) { mutableStateOf(ewayInfo?.fromPincode.orEmpty()) }
        var toPlace by remember(ewayInfo) { mutableStateOf(ewayInfo?.toPlace?.ifBlank { txn.placeOfSupplyStateName } ?: txn.placeOfSupplyStateName) }
        var toPin by remember(ewayInfo) { mutableStateOf(ewayInfo?.toPincode.orEmpty()) }
        var ewbNo by remember(ewayInfo) { mutableStateOf(ewayInfo?.ewayBillNo.orEmpty()) }
        var validDateText by remember(ewayInfo) {
            mutableStateOf(
                if ((ewayInfo?.validUntilMs ?: 0L) > 0L) dateFmt.format(Date(ewayInfo!!.validUntilMs)) else ""
            )
        }

        GlassSheet(
            onDismissRequest = { showEwaySheet = false },
            title = "E-Way Bill Details",
            subtitle = "${txn.docNumber} • Transport & EWB No",
            bottomBar = {
                BottomActionBar {
                    VanijyaButton(
                        text = "Save E-Way Details",
                        onClick = {
                            val validMs = runCatching { dateFmt.parse(validDateText.trim())?.time }.getOrNull() ?: 0L
                            val info = (ewayInfo ?: EwayInfoEntity(
                                id = "",
                                companyId = txn.companyId,
                                txnId = txn.id,
                                docNumber = txn.docNumber
                            )).copy(
                                transporterName = transporterName.trim(),
                                transporterId = transporterId.trim().uppercase(),
                                vehicleNo = vehicleNo.trim().uppercase(),
                                transportMode = mode,
                                distanceKm = (distanceText.toIntOrNull() ?: 0).coerceAtLeast(0),
                                fromPlace = fromPlace.trim(),
                                fromPincode = fromPin.filter { it.isDigit() }.take(6),
                                fromStateCode = gstSetting.stateCode,
                                toPlace = toPlace.trim(),
                                toPincode = toPin.filter { it.isDigit() }.take(6),
                                toStateCode = txn.placeOfSupplyStateCode,
                                ewayBillNo = ewbNo.trim(),
                                validUntilMs = validMs
                            )
                            onSaveEway(info)
                            onMessage("Saved E-Way Bill details for ${txn.docNumber}")
                            showEwaySheet = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "eway_save_btn"
                    )
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterDropdownChip(
                        spec = FilterSpec(
                            key = "eway_mode",
                            label = "Mode: $mode",
                            options = listOf(
                                FilterOption(Step7A2Constants.MODE_ROAD, "Road"),
                                FilterOption(Step7A2Constants.MODE_RAIL, "Rail"),
                                FilterOption(Step7A2Constants.MODE_AIR, "Air"),
                                FilterOption(Step7A2Constants.MODE_SHIP, "Ship")
                            ),
                            selectedIds = setOf(mode),
                            defaultOptionId = mode,
                            testTag = "eway_mode_filter"
                        ),
                        onSelectionChange = { ids -> ids.firstOrNull()?.let { mode = it } }
                    )
                    OutlinedTextField(
                        value = distanceText,
                        onValueChange = { distanceText = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("Distance (km)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = vehicleNo,
                    onValueChange = { vehicleNo = it.uppercase() },
                    label = { Text("Vehicle Number (e.g., MH12AB1234)") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = transporterName,
                    onValueChange = { transporterName = it },
                    label = { Text("Transporter Name") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = transporterId,
                    onValueChange = { transporterId = it.uppercase() },
                    label = { Text("Transporter ID / GSTIN (optional)") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fromPlace,
                        onValueChange = { fromPlace = it },
                        label = { Text("From Place") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fromPin,
                        onValueChange = { fromPin = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("From PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.weight(0.7f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = toPlace,
                        onValueChange = { toPlace = it },
                        label = { Text("To Place") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = toPin,
                        onValueChange = { toPin = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("To PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = ewbNo,
                    onValueChange = { ewbNo = it.filter { c -> c.isDigit() }.take(12) },
                    label = { Text("E-Way Bill Number (12 digits, after portal upload)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("eway_number_input")
                )
                OutlinedTextField(
                    value = validDateText,
                    onValueChange = { validDateText = it },
                    label = { Text("Valid Until (DD-MM-YYYY)") },
                    placeholder = { Text("15-10-2026") },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (validationErrors.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { validationErrors = emptyList() },
            title = { Text("Fix Required Fields Before Export") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    validationErrors.forEach { err ->
                        Text("• $err", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { validationErrors = emptyList() }) {
                    Text("OK")
                }
            }
        )
    }
}
