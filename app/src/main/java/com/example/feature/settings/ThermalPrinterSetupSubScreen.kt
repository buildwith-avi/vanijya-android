package com.example.feature.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.database.AppPreferencesState
import com.example.core.database.CompanyEntity
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.pdf.PairedBluetoothPrinter
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.ThermalEscPosPrinter
import com.example.core.pdf.ThermalPrintResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Settings > Billing > Invoice and print > Thermal Bluetooth printer.
 *
 * Offline Bluetooth Classic SPP thermal printer setup supporting 58 mm (384 px) and 80 mm (576 px)
 * ESC/POS raster printing (guaranteeing crisp `₹` and Hindi Devanagari output regardless of code page).
 */
@Composable
fun ThermalPrinterSetupSubScreen(
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit,
    onUpdatePdfPrintSettings: ((PdfPrintSettings) -> PdfPrintSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = rememberVanijyaSnackbarController()
    val ps = prefs.pdfPrintSettings

    var hasBtPerm by remember { mutableStateOf(ThermalEscPosPrinter.hasBluetoothPermissions(context)) }
    var btEnabled by remember { mutableStateOf(ThermalEscPosPrinter.isBluetoothEnabled(context)) }
    var pairedPrinters by remember { mutableStateOf<List<PairedBluetoothPrinter>>(emptyList()) }
    var isPrintingTest by remember { mutableStateOf(false) }

    fun refreshPrinters() {
        hasBtPerm = ThermalEscPosPrinter.hasBluetoothPermissions(context)
        btEnabled = ThermalEscPosPrinter.isBluetoothEnabled(context)
        pairedPrinters = if (hasBtPerm && btEnabled) {
            ThermalEscPosPrinter.listPairedPrinters(context)
        } else {
            emptyList()
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        refreshPrinters()
        if (granted) {
            snackbar.show("Bluetooth access granted", VanijyaSnackbarType.SUCCESS)
        } else {
            snackbar.show("Bluetooth permission denied. Android Print Framework remains available.", VanijyaSnackbarType.WARNING)
        }
    }

    LaunchedEffect(Unit) {
        refreshPrinters()
    }

    val savedPrinterSummary = if (ps.thermalPrinterAddress.isNotBlank()) {
        "${ps.thermalPrinterName.ifBlank { ps.thermalPrinterAddress }} • ${ps.thermalPaperWidthMm} mm"
    } else {
        "No default printer saved"
    }

    SettingsSubScreenScaffold(
        title = "Thermal Bluetooth printer",
        subtitle = savedPrinterSummary,
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_thermal_printer"
    ) {
        // 1. Paper width & Saved Default Printer
        item {
            SettingsGroupCard(sectionTitle = "Printer Paper & Default") {
                SettingsSegmentedChoiceRow(
                    title = "Paper width",
                    helperText = "58 mm (384 px raster) or 80 mm (576 px raster)",
                    options = listOf(58 to "58 mm", 80 to "80 mm"),
                    selectedValue = if (ps.thermalPaperWidthMm <= 58) 58 else 80,
                    testTagPrefix = "settings_thermal_width",
                    onSelected = { width ->
                        onUpdatePdfPrintSettings { it.copy(thermalPaperWidthMm = width) }
                        snackbar.show("Saved ${width} mm paper width", VanijyaSnackbarType.SUCCESS)
                    }
                )
                SettingsRowDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Default printer",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (ps.thermalPrinterAddress.isNotBlank()) {
                                "${ps.thermalPrinterName} (${ps.thermalPrinterAddress})"
                            } else {
                                "Select a paired Bluetooth printer below"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusChip(
                        text = if (ps.thermalPrinterAddress.isNotBlank()) "Saved" else "Not set",
                        color = if (ps.thermalPrinterAddress.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        // 2. Pair / Refresh & Test Print Actions
        item {
            SettingsGroupCard(
                sectionTitle = "Connection & Test Print",
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VanijyaButton(
                        text = if (hasBtPerm) "Refresh" else "Grant Access",
                        icon = if (hasBtPerm) Icons.Default.Refresh else Icons.Default.Bluetooth,
                        isOutlined = true,
                        onClick = {
                            val perms = ThermalEscPosPrinter.requiredBluetoothPermissions()
                            if (!hasBtPerm && perms.isNotEmpty()) {
                                btPermissionLauncher.launch(perms)
                            } else {
                                refreshPrinters()
                                snackbar.show("Found ${pairedPrinters.size} paired device(s)", VanijyaSnackbarType.INFO)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "thermal_refresh_printers_btn"
                    )
                    VanijyaButton(
                        text = "Pair Printer",
                        icon = Icons.Default.BluetoothSearching,
                        isOutlined = true,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }.onFailure {
                                snackbar.show("Open system Bluetooth settings to pair your printer", VanijyaSnackbarType.INFO)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "thermal_open_bt_settings_btn"
                    )
                }
                Spacer(Modifier.height(10.dp))
                VanijyaButton(
                    text = if (isPrintingTest) "Sending Test Print…" else "Test Print (${ps.thermalPaperWidthMm} mm)",
                    icon = Icons.Default.Print,
                    enabled = !isPrintingTest,
                    onClick = {
                        if (ps.thermalPrinterAddress.isBlank()) {
                            snackbar.show("Select a paired Bluetooth printer first, or use Android Print from Preview.", VanijyaSnackbarType.WARNING)
                            return@VanijyaButton
                        }
                        if (!hasBtPerm) {
                            val perms = ThermalEscPosPrinter.requiredBluetoothPermissions()
                            if (perms.isNotEmpty()) btPermissionLauncher.launch(perms)
                            return@VanijyaButton
                        }
                        isPrintingTest = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                ThermalEscPosPrinter.printTestReceipt(
                                    context = context,
                                    firmName = activeCompany?.businessName ?: "Vanijya Business",
                                    deviceAddress = ps.thermalPrinterAddress,
                                    printerName = ps.thermalPrinterName,
                                    paperWidthMm = ps.thermalPaperWidthMm
                                )
                            }
                            isPrintingTest = false
                            when (res) {
                                is ThermalPrintResult.Success ->
                                    snackbar.show("Test receipt sent to ${res.printerName}", VanijyaSnackbarType.SUCCESS)
                                ThermalPrintResult.BluetoothDisabled ->
                                    snackbar.show("Turn on Bluetooth to print. Android Print Framework still works.", VanijyaSnackbarType.WARNING)
                                ThermalPrintResult.PermissionDenied ->
                                    snackbar.show("Bluetooth permission is needed to connect to the printer.", VanijyaSnackbarType.WARNING)
                                ThermalPrintResult.BluetoothUnavailable ->
                                    snackbar.show("Bluetooth hardware not available on this device.", VanijyaSnackbarType.ERROR)
                                ThermalPrintResult.NoPrinterSelected ->
                                    snackbar.show("Select a paired thermal printer first.", VanijyaSnackbarType.WARNING)
                                is ThermalPrintResult.ConnectionFailed ->
                                    snackbar.show("Printer not reachable: ${res.reason}", VanijyaSnackbarType.ERROR)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "thermal_test_print_btn"
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Receipts render as crisp monochrome raster bitmaps so ₹ and Hindi print cleanly on any 58 mm or 80 mm ESC/POS printer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Paired Bluetooth Devices List
        item {
            SettingsGroupCard(sectionTitle = "Paired Bluetooth Devices") {
                if (!hasBtPerm) {
                    Text(
                        text = "Tap Grant Access above to list paired Bluetooth thermal printers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                } else if (!btEnabled) {
                    Text(
                        text = "Bluetooth is currently off. Turn on Bluetooth or use Android Print Framework / Share Sheet as fallback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                } else if (pairedPrinters.isEmpty()) {
                    Text(
                        text = "No paired Bluetooth devices found. Tap Pair Printer to pair your 58 mm or 80 mm printer, then tap Refresh.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                } else {
                    pairedPrinters.forEachIndexed { idx, device ->
                        if (idx > 0) SettingsRowDivider()
                        val isDefault = ps.thermalPrinterAddress.equals(device.address, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdatePdfPrintSettings {
                                        it.copy(
                                            thermalPrinterName = device.name,
                                            thermalPrinterAddress = device.address
                                        )
                                    }
                                    snackbar.show("Saved ${device.name} as default printer", VanijyaSnackbarType.SUCCESS)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("thermal_paired_device_$idx"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isDefault) Icons.Default.CheckCircle else Icons.Default.Bluetooth,
                                contentDescription = null,
                                tint = if (isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = device.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isDefault) {
                                StatusChip(text = "Default", color = MaterialTheme.colorScheme.primary)
                            } else if (device.isLikelyThermalPrinter) {
                                StatusChip(text = "Printer", color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
