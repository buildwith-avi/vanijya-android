package com.example.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.CompanyEntity
import com.example.core.database.DataIntegrityReport
import com.example.core.database.SampleBusinessSeeder
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaEmptyState
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import kotlinx.coroutines.launch
import java.util.Locale

// ============================================================================
// 1. DATA INTEGRITY, REPAIR & SAMPLE BUSINESS SUB-SCREEN
// ============================================================================

@Composable
fun DataIntegritySubScreen(
    companies: List<CompanyEntity>,
    activeCompanyId: String,
    integrityReport: DataIntegrityReport?,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onRepairBalancesAndOrphans: ((Boolean, String) -> Unit) -> Unit,
    onRebuildSearchIndexes: ((Boolean, String) -> Unit) -> Unit,
    onOptimizeDatabase: ((Boolean, String) -> Unit) -> Unit,
    onLoadSampleBusiness: ((Boolean, String) -> Unit) -> Unit,
    onDeleteSampleBusiness: ((Boolean, String) -> Unit) -> Unit,
    onSwitchToSampleBusiness: () -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    var isBusy by remember { mutableStateOf(false) }

    val hasSampleBusiness = remember(companies) {
        companies.any { SampleBusinessSeeder.isSampleCompany(it.id) }
    }
    val isCurrentlyOnSample = SampleBusinessSeeder.isSampleCompany(activeCompanyId)

    LaunchedEffect(activeCompanyId) {
        if (integrityReport == null) onRunDiagnostics()
    }

    SettingsSubScreenScaffold(
        title = "Data Integrity & Sample Data",
        subtitle = "SQLite health checks, ledger repair, FTS4 rebuild & demo firm",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_data_integrity"
    ) {
        // 1. Health summary card
        item(key = "integrity_health_card") {
            val healthy = integrityReport?.isHealthy == true
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("integrity_health_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (healthy) Icons.Default.HealthAndSafety else Icons.Default.Warning,
                                contentDescription = if (healthy) "Healthy" else "Needs attention",
                                tint = if (healthy) EmeraldPrimary else CoralError
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Database Health",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusChip(
                            text = when {
                                integrityReport == null -> "Checking"
                                healthy -> "Healthy"
                                else -> "${integrityReport.totalIssueCount} Issue(s)"
                            },
                            color = if (healthy) EmeraldPrimary else CoralError
                        )
                    }

                    if (integrityReport != null) {
                        IntegrityMetricRow(
                            "SQLite PRAGMA integrity_check",
                            if (integrityReport.sqliteIntegrityOk) "OK" else integrityReport.sqliteIntegrityMessage,
                            ok = integrityReport.sqliteIntegrityOk
                        )
                        IntegrityMetricRow(
                            "Foreign key violations",
                            integrityReport.foreignKeyViolationCount.toString(),
                            ok = integrityReport.foreignKeyViolationCount == 0
                        )
                        IntegrityMetricRow(
                            "Party ledger mismatches",
                            integrityReport.partyBalanceMismatches.toString(),
                            ok = integrityReport.partyBalanceMismatches == 0
                        )
                        IntegrityMetricRow(
                            "Stock ledger mismatches",
                            integrityReport.stockQtyMismatches.toString(),
                            ok = integrityReport.stockQtyMismatches == 0
                        )
                        IntegrityMetricRow(
                            "Orphan invoice lines",
                            integrityReport.orphanTxnLineCount.toString(),
                            ok = integrityReport.orphanTxnLineCount == 0
                        )
                        IntegrityMetricRow(
                            "Negative stock items",
                            integrityReport.negativeStockItemCount.toString(),
                            ok = integrityReport.negativeStockItemCount == 0
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val sizeKb = (integrityReport.databaseSizeBytes / 1024L).coerceAtLeast(1L)
                        Text(
                            text = "Schema v${integrityReport.schemaVersion} • Encrypted SQLCipher vault (${sizeKb} KB)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    VanijyaButton(
                        text = "Run Integrity Check",
                        icon = Icons.Default.HealthAndSafety,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("integrity_run_check_btn"),
                        onClick = {
                            onRunDiagnostics()
                            snackbar.show("Database integrity check completed", VanijyaSnackbarType.INFO)
                        }
                    )
                }
            }
        }

        // 2. Repair & Maintenance Tools
        item(key = "integrity_repair_tools") {
            SettingsGroupCard(sectionTitle = "Repair & Maintenance", contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VanijyaButton(
                        text = "Repair Ledger Balances & Orphan Rows",
                        icon = Icons.Default.Build,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("integrity_repair_balances_btn"),
                        onClick = {
                            isBusy = true
                            onRepairBalancesAndOrphans { ok, msg ->
                                isBusy = false
                                snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                            }
                        }
                    )
                    VanijyaButton(
                        text = "Rebuild Global Search Indexes (FTS4)",
                        icon = Icons.Default.Storage,
                        isOutlined = true,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("integrity_rebuild_fts_btn"),
                        onClick = {
                            isBusy = true
                            onRebuildSearchIndexes { ok, msg ->
                                isBusy = false
                                snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                            }
                        }
                    )
                    VanijyaButton(
                        text = "Optimize Query Planner (ANALYZE)",
                        icon = Icons.Default.Speed,
                        isOutlined = true,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("integrity_optimize_btn"),
                        onClick = {
                            isBusy = true
                            onOptimizeDatabase { ok, msg ->
                                isBusy = false
                                snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                            }
                        }
                    )
                }
            }
        }

        // 3. Isolated Sample Business Loader
        item(key = "sample_business_card") {
            SettingsGroupCard(sectionTitle = "Try With Sample Business", contentPadding = PaddingValues(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Science,
                            contentDescription = "Sample business",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = SampleBusinessSeeder.SAMPLE_COMPANY_NAME,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Explore invoices, GST, stock, barcode labels, staff & follow-ups in a separate demo firm. Never mixes with your real business data.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!hasSampleBusiness) {
                        VanijyaButton(
                            text = "Load Sample Business",
                            icon = Icons.Default.Science,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sample_business_load_btn"),
                            onClick = {
                                isBusy = true
                                onLoadSampleBusiness { ok, msg ->
                                    isBusy = false
                                    snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                                }
                            }
                        )
                    } else {
                        if (!isCurrentlyOnSample) {
                            VanijyaButton(
                                text = "Switch to Sample Business",
                                icon = Icons.AutoMirrored.Filled.OpenInNew,
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sample_business_switch_btn"),
                                onClick = {
                                    onSwitchToSampleBusiness()
                                    snackbar.show("Switched to Sample Business", VanijyaSnackbarType.INFO)
                                }
                            )
                        }
                        VanijyaButton(
                            text = "Delete Sample Business",
                            icon = Icons.Default.DeleteOutline,
                            isOutlined = true,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sample_business_delete_btn"),
                            onClick = {
                                isBusy = true
                                onDeleteSampleBusiness { ok, msg ->
                                    isBusy = false
                                    snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntegrityMetricRow(label: String, value: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (ok) EmeraldPrimary else CoralError,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (ok) EmeraldPrimary else CoralError,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// ============================================================================
// 2. SEARCHABLE OFFLINE HELP CENTRE
// ============================================================================

data class OfflineHelpArticle(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val keywords: String,
    val actionLabel: String? = null,
    val actionRoute: String? = null
)

object OfflineHelpCatalog {
    val categories: List<String> = listOf(
        "All",
        "Getting Started",
        "Billing & GST",
        "Stock & Labels",
        "Parties & Staff",
        "Tax & CA Pack",
        "Backup & Security"
    )

    val articles: List<OfflineHelpArticle> = listOf(
        OfflineHelpArticle(
            id = "help_first_invoice",
            category = "Billing & GST",
            title = "Create your first GST Tax Invoice & share PDF",
            summary = "Generate compliant CGST/SGST or IGST invoices with UPI QR code completely offline.",
            steps = listOf(
                "Open the Billing tab and tap New Sale (or use the launcher shortcut).",
                "Pick a customer, add items by search or barcode scan, and review auto-calculated CGST/SGST or IGST.",
                "Tap Save & Preview to inspect the PDF, switch among 8 templates, or share as PDF or WhatsApp-ready Image."
            ),
            keywords = "invoice bill gst cgst sgst igst pdf share whatsapp template upi qr",
            actionLabel = "Open Billing",
            actionRoute = "billing"
        ),
        OfflineHelpArticle(
            id = "help_thermal_print",
            category = "Billing & GST",
            title = "Connect a 58 mm or 80 mm Bluetooth Thermal Printer",
            summary = "Print crisp ₹ and Hindi/Bengali receipts over offline Bluetooth Classic SPP.",
            steps = listOf(
                "Pair your thermal printer once in Android Bluetooth settings.",
                "In Vanijya, go to Settings > Billing > Invoice and print > Thermal Bluetooth printer.",
                "Select your printer, choose 58 mm or 80 mm roll width, and tap Test Print."
            ),
            keywords = "thermal printer bluetooth 58mm 80mm esc pos receipt print",
            actionLabel = "Thermal Printer Setup",
            actionRoute = "settings_dest:INVOICE_THERMAL_PRINTER"
        ),
        OfflineHelpArticle(
            id = "help_gst_gstr2b",
            category = "Billing & GST",
            title = "Prepare GSTR-1, GSTR-3B & reconcile GSTR-2B offline",
            summary = "Export portal-ready GST JSON/CSV summaries and match supplier ITC bills locally.",
            steps = listOf(
                "Open GST Hub from the Dashboard to see your filing calendar and monthly/quarterly summary.",
                "Export GSTR-1 JSON or Excel summary for portal upload — Vanijya never uploads data automatically.",
                "In GSTR-2B Reconciliation, import your downloaded GSTR-2B JSON/CSV from the GST portal to spot matched, mismatched, and missing bills."
            ),
            keywords = "gst gstr1 gstr3b gstr2b itc json reconcile e-invoice eway bill",
            actionLabel = "Open GST Hub",
            actionRoute = "gst"
        ),
        OfflineHelpArticle(
            id = "help_barcode_labels",
            category = "Stock & Labels",
            title = "Print Barcode & Price Labels (A4 sheets or 50×25 mm)",
            summary = "Generate multi-page sticker sheets with barcodes, sale prices, MRP, and HSN.",
            steps = listOf(
                "Open Stock > Barcode Labels (or Tools).",
                "Pick A4 24-up, 40-up, 65-up, or Thermal 50×25 mm layout and toggle Business Name, MRP, or HSN/GST.",
                "Set copies per item (or tap Match Stock Qty) and tap Preview Labels PDF to print or save."
            ),
            keywords = "barcode label sticker price tag mrp a4 thermal print sku",
            actionLabel = "Open Barcode Labels",
            actionRoute = "barcode_labels"
        ),
        OfflineHelpArticle(
            id = "help_digital_catalogue",
            category = "Stock & Labels",
            title = "Create & share an offline Digital Product Catalogue",
            summary = "Send a branded Photo Grid or Price List catalogue with optional UPI QR on WhatsApp.",
            steps = listOf(
                "Open Stock > Digital Catalogue.",
                "Filter by category or In-stock only, choose Photo Grid or Price List, and toggle Price/MRP/UPI QR.",
                "Tap Preview & Share Catalogue and share as PDF or PNG images."
            ),
            keywords = "catalogue catalog product brochure photo grid price list share whatsapp",
            actionLabel = "Open Digital Catalogue",
            actionRoute = "digital_catalogue"
        ),
        OfflineHelpArticle(
            id = "help_party_followups",
            category = "Parties & Staff",
            title = "Track Party Notes & Payment Follow-up Reminders",
            summary = "Log call promises and due follow-up dates right inside each customer or supplier profile.",
            steps = listOf(
                "Open the Parties tab and tap any customer or supplier.",
                "Scroll to Notes & Follow-ups to add a timestamped call/payment note and pick a reminder date (+1d, +3d, +7d).",
                "Use the Follow-ups filter chip on the Parties list to focus on pending reminders and tick them off when done."
            ),
            keywords = "party note reminder follow up call payment due collection customer",
            actionLabel = "Open Parties",
            actionRoute = "parties"
        ),
        OfflineHelpArticle(
            id = "help_roles_pins",
            category = "Parties & Staff",
            title = "Multi-user Roles, Custom Roles & PIN Switching",
            summary = "Hide purchase prices, profit, payroll, and Settings from salespeople on a shared counter phone.",
            steps = listOf(
                "Go to Settings > Staff > Roles and users to add team members with 6-digit PINs or create a custom role.",
                "Toggle View, Create, Edit, Delete, and Export per module for each role.",
                "Tap the top-right avatar menu > Switch User to switch operators by PIN; invoices automatically record 'Sold by'."
            ),
            keywords = "role permission salesperson manager accountant viewer custom role pin switch user sold by",
            actionLabel = "Manage Roles & Users",
            actionRoute = "settings_dest:ROLES_USERS"
        ),
        OfflineHelpArticle(
            id = "help_ca_pack",
            category = "Tax & CA Pack",
            title = "Generate the ITR Data Sheet & One-Tap CA Pack ZIP",
            summary = "Hand your Chartered Accountant a complete offline ZIP of P&L, Balance Sheet, GST & TDS schedules.",
            steps = listOf(
                "Open Tax & ITR Hub from the Dashboard and select the Financial Year.",
                "Review the ITR Data Sheet, Presumptive Tax (44AD/44ADA), Fixed Assets Depreciation, TDS/TCS, and Advance Tax sections.",
                "Tap Generate CA Pack to export a single ZIP containing PDFs, Excel workbooks, and plain-text checklists."
            ),
            keywords = "itr tax ca pack chartered accountant balance sheet profit loss depreciation tds advance tax 44ad",
            actionLabel = "Open Tax & ITR Hub",
            actionRoute = "tax_itr"
        ),
        OfflineHelpArticle(
            id = "help_backup_restore",
            category = "Backup & Security",
            title = "How Encrypted Offline Backups (.vbk) & Restore Work",
            summary = "Move your entire SQLCipher vault and photos to a new phone without any cloud server.",
            steps = listOf(
                "Open Settings > Data > Backup and Restore and tap Back up now.",
                "Set a backup password (AES-256-GCM + Argon2id/PBKDF2) and save the .vbk file anywhere via Android's file picker (USB, SD card, Drive, or WhatsApp to self).",
                "Enable Auto-backup to rotate up to 7 local copies into a chosen folder automatically.",
                "On a new phone, tap Restore from backup on the Welcome screen, pick your .vbk file, enter the password, and set a new PIN."
            ),
            keywords = "backup restore vbk encrypted password auto backup new phone transfer offline",
            actionLabel = "Open Backup & Restore",
            actionRoute = "settings_backup"
        ),
        OfflineHelpArticle(
            id = "help_vyapar_import",
            category = "Getting Started",
            title = "Import Parties & Items from Vyapar or Excel/CSV",
            summary = "Migrate existing customers, products, and opening stock offline in minutes.",
            steps = listOf(
                "Export Party Report and Item Report as .xlsx or .csv from Vyapar (or download Vanijya's blank CSV template).",
                "Open Backup and Restore > Import from Vyapar (or Export and Import).",
                "Review auto-mapped columns, pick Skip/Update/Create for duplicates, and commit atomically."
            ),
            keywords = "vyapar import excel xlsx csv migrate parties items opening stock",
            actionLabel = "Open Import Tools",
            actionRoute = "settings_backup"
        ),
        OfflineHelpArticle(
            id = "help_data_integrity",
            category = "Backup & Security",
            title = "Check Database Integrity, Repair Balances & Rebuild Search",
            summary = "Run built-in SQLite health checks and fix ledger or FTS4 search index drift safely.",
            steps = listOf(
                "Open Settings > Data > Data Integrity & Sample Data.",
                "Tap Run Integrity Check to run SQLite PRAGMA integrity_check, foreign key verification, and party/stock ledger reconciliation.",
                "Use Repair Ledger Balances or Rebuild Global Search Indexes if any mismatch is reported."
            ),
            keywords = "integrity repair mismatch reconcile sqlite fts4 search rebuild vacuum optimize sample data",
            actionLabel = "Open Integrity Tools",
            actionRoute = "settings_dest:DATA_INTEGRITY"
        ),
        OfflineHelpArticle(
            id = "help_privacy_offline",
            category = "Getting Started",
            title = "100% Offline Privacy & Zero INTERNET Permission",
            summary = "Your books never leave your device unless you explicitly share a file.",
            steps = listOf(
                "Vanijya requests zero INTERNET permission — verified automatically at every build.",
                "Live data is encrypted at rest with SQLCipher using an Android Keystore key, plus optional Hide Amounts, Block Screenshots, and Lock-screen Widget Privacy.",
                "Wrong PIN attempts trigger persistent exponential-backoff cooldowns that survive app restarts."
            ),
            keywords = "privacy offline internet permission security sqlcipher keystore pin lock rate limit widget",
            actionLabel = "Security & Privacy",
            actionRoute = "settings_dest:PRIVACY"
        )
    )

    fun filter(query: String, category: String): List<OfflineHelpArticle> {
        val q = query.trim().lowercase(Locale.US)
        return articles.filter { article ->
            val catOk = category == "All" || article.category.equals(category, ignoreCase = true)
            val queryOk = q.isBlank() ||
                article.title.lowercase(Locale.US).contains(q) ||
                article.summary.lowercase(Locale.US).contains(q) ||
                article.keywords.lowercase(Locale.US).contains(q) ||
                article.steps.any { it.lowercase(Locale.US).contains(q) }
            catOk && queryOk
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineHelpCentreSubScreen(
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit,
    onNavigateToRoute: (String) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var expandedId by remember { mutableStateOf<String?>(OfflineHelpCatalog.articles.firstOrNull()?.id) }

    val matchingArticles = remember(query, selectedCategory) {
        OfflineHelpCatalog.filter(query, selectedCategory)
    }

    SettingsSubScreenScaffold(
        title = "Offline Help Centre",
        subtitle = "Plain-language guides • Works 100% offline",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_help_centre"
    ) {
        item(key = "help_search_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search guides (e.g., GST, backup, thermal, labels)") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("help_search_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OfflineHelpCatalog.categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) },
                            colors = vanijyaFilterChipColors(),
                            modifier = Modifier.testTag("help_cat_${cat.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "_")}")
                        )
                    }
                }
            }
        }

        if (matchingArticles.isEmpty()) {
            item(key = "help_empty") {
                VanijyaEmptyState(
                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                    title = "No matching guides",
                    description = "Try keywords like GST, backup, barcode, thermal, roles, or follow-up.",
                    modifier = Modifier.testTag("help_empty_state")
                )
            }
        } else {
            items(matchingArticles, key = { it.id }) { article ->
                val isExpanded = expandedId == article.id
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("help_article_${article.id}")
                        .clickable { expandedId = if (isExpanded) null else article.id }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = article.category.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = article.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = article.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse guide" else "Expand guide",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                article.steps.forEachIndexed { idx, step ->
                                    Text(
                                        text = "${idx + 1}. $step",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (!article.actionLabel.isNullOrBlank() && !article.actionRoute.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = { onNavigateToRoute(article.actionRoute) },
                                            modifier = Modifier.testTag("help_jump_${article.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(article.actionLabel)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
