package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import com.example.core.designsystem.GlassBackgroundBox
import com.example.core.designsystem.VanijyaVectorLogoMark
import com.example.core.designsystem.rememberReduceMotionEnabled
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.database.AppPreferencesState
import com.example.core.database.CompanyEntity
import com.example.core.database.ThemeMode
import com.example.core.model.CashBookCalculator
import com.example.core.model.SalesDocTypes
import com.example.core.navigation.Step9BShellProps
import com.example.core.navigation.VanijyaMainShell
import java.util.Calendar
import com.example.feature.cash.CashBankShellProps
import com.example.feature.gst.GstHubProps
import com.example.feature.gst.GstScreenCallbacks
import com.example.feature.gst.GstScreenData
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.security.LockScreen
import com.example.feature.settings.SettingsBackupRestoreProps
import com.example.feature.settings.SettingsReconciliationProps
import com.example.feature.settings.SettingsStep6BProps
import com.example.feature.settings.SettingsStep7A1Props
import com.example.feature.settings.Step7B1SettingsProps
import com.example.feature.settings.VbkRestoreUiState
import com.example.feature.staff.StaffScreenCallbacks
import com.example.feature.staff.StaffScreenData
import com.example.feature.staff.StaffShellProps
import com.example.feature.tax.Step7B2SettingsProps
import com.example.feature.tax.TaxHubProps
import com.example.feature.tax.TaxScreenCallbacks
import com.example.feature.tax.TaxScreenData
import com.example.ui.theme.VanijyaTheme

class MainActivity : AppCompatActivity() {

    private var pendingAlertRoute by mutableStateOf<String?>(null)
    private var pendingRecoveryRestore by mutableStateOf<Triple<Uri, String, Long>?>(null)

    @Volatile
    private var splashMaxHoldElapsed: Boolean = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("vanijya_alert_route")?.takeIf { it.isNotBlank() }?.let {
            pendingAlertRoute = it
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val app = application as VanijyaApp
        val initialSyncedTheme = com.example.ui.theme.ThemePreferenceMirror.read(app)
        com.example.ui.theme.ThemePreferenceMirror.applyAppCompatNightMode(initialSyncedTheme)

        val splashScreen = installSplashScreen()
        // Keep system splash briefly while background vault initialization finishes (max ~400ms),
        // then smoothly hand off to lightweight PreparingAppScreen if slower hardware is still opening SQLCipher.
        splashScreen.setKeepOnScreenCondition {
            !splashMaxHoldElapsed && app.startupVaultState.value is StartupVaultState.Checking
        }
        Handler(Looper.getMainLooper()).postDelayed({ splashMaxHoldElapsed = true }, 400L)

        super.onCreate(savedInstanceState)
        val systemNightNow = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val startDarkBars = com.example.ui.theme.ThemePreferenceMirror.isDarkEffective(initialSyncedTheme, systemNightNow)
        val barStyle = if (startDarkBars) {
            androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            androidx.activity.SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        pendingAlertRoute = intent?.getStringExtra("vanijya_alert_route")?.takeIf { it.isNotBlank() }

        setContent {
            val startupVaultState by app.startupVaultState.collectAsStateWithLifecycle()
            val vaultSessionVersion by app.vaultSessionVersion.collectAsStateWithLifecycle()
            val startupThemeMode = remember(vaultSessionVersion) {
                com.example.ui.theme.ThemePreferenceMirror.read(app)
            }

            when (val vaultState = startupVaultState) {
                is StartupVaultState.Checking -> {
                    VanijyaTheme(themeMode = startupThemeMode) {
                        PreparingAppScreen()
                    }
                }

                is StartupVaultState.Corrupted -> {
                    VanijyaTheme(themeMode = startupThemeMode) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.background
                        ) {
                            com.example.feature.security.StartupDbRecoveryScreen(
                                errorSummary = vaultState.summary,
                                restoreState = VbkRestoreUiState(),
                                onPickRestoreUri = { uri, name, size ->
                                    // Reset unreadable vault file cleanly, then immediately open restore for the picked .vbk
                                    pendingRecoveryRestore = Triple(uri, name, size)
                                    app.resetCorruptedVaultFileAndRecover()
                                },
                                onSubmitRestorePassword = {},
                                onExecuteRestore = {},
                                onCompletePostRestorePinSetup = { _, _, _ -> },
                                onDismissRestoreFlow = {},
                                onRetryStartupCheck = { app.verifyStartupVaultIntegrity() },
                                onConfirmResetVault = { app.resetCorruptedVaultFileAndRecover() }
                            )
                        }
                    }
                }

                is StartupVaultState.Healthy -> {
                    VanijyaHealthyAppContent(
                        activity = this@MainActivity,
                        app = app,
                        vaultSessionVersion = vaultSessionVersion,
                        pendingAlertRoute = pendingAlertRoute,
                        onConsumePendingAlertRoute = { pendingAlertRoute = null },
                        pendingRecoveryRestore = pendingRecoveryRestore,
                        onConsumePendingRecoveryRestore = { pendingRecoveryRestore = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun PreparingAppScreen() {
    GlassBackgroundBox(
        modifier = Modifier
            .fillMaxSize()
            .testTag("startup_preparing_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                VanijyaVectorLogoMark(size = 64.dp)
                Text(
                    text = "Vanijya",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Preparing your app",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VanijyaHealthyAppContent(
    activity: MainActivity,
    app: VanijyaApp,
    vaultSessionVersion: Int,
    pendingAlertRoute: String?,
    onConsumePendingAlertRoute: () -> Unit,
    pendingRecoveryRestore: Triple<Uri, String, Long>?,
    onConsumePendingRecoveryRestore: () -> Unit
) {
    val viewModel: VanijyaViewModel = viewModel(
        key = "vanijya_vm_$vaultSessionVersion",
        factory = VanijyaViewModel.provideFactory(app.coreRepository)
    )

    val prefs by viewModel.appPrefs.collectAsStateWithLifecycle()
    val companies by viewModel.companies.collectAsStateWithLifecycle()
    val isCompaniesLoaded by viewModel.isCompaniesLoaded.collectAsStateWithLifecycle()
    val isLocked by viewModel.isVaultLocked.collectAsStateWithLifecycle()
    val pinError by viewModel.pinErrorMessage.collectAsStateWithLifecycle()
    val pinRateLimitStatus by viewModel.pinRateLimitStatus.collectAsStateWithLifecycle()
    val isCompletingOnboarding by viewModel.isCompletingOnboarding.collectAsStateWithLifecycle()
    val onboardingError by viewModel.onboardingError.collectAsStateWithLifecycle()

    LaunchedEffect(pendingRecoveryRestore) {
        if (pendingRecoveryRestore != null) {
            val (uri, name, size) = pendingRecoveryRestore
            onConsumePendingRecoveryRestore()
            viewModel.pickRestoreUri(activity, uri, name, size)
        }
    }

    LaunchedEffect(prefs.blockScreenshots, isLocked, prefs.appLockEnabled) {
        // Only apply FLAG_SECURE when the user explicitly enables "Block screenshots";
        // applying FLAG_SECURE automatically on LockScreen blacks out virtual/streaming displays.
        if (prefs.blockScreenshots) {
            activity.window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        // On API 33+, suppress Recents thumbnails only when blocking screenshots or actively locked.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val hideRecentsPreview = prefs.blockScreenshots || (isLocked && prefs.appLockEnabled)
            runCatching { activity.setRecentsScreenshotEnabled(!hideRecentsPreview) }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackgrounded()
                Lifecycle.Event.ON_START -> viewModel.onAppResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val activeCompany = companies.firstOrNull { it.id == prefs.activeCompanyId }
        ?: companies.firstOrNull()

    val hasRegisteredBusiness = prefs.onboardingCompleted && companies.isNotEmpty()

    LaunchedEffect(prefs.themeMode) {
        com.example.ui.theme.ThemePreferenceMirror.writeAndApply(app, prefs.themeMode)
    }

    val rootThemeMode = prefs.themeMode

    VanijyaTheme(
        themeMode = rootThemeMode,
        reduceGlassEffects = prefs.reduceGlassEffects
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            if (!isCompaniesLoaded) {
                PreparingAppScreen()
            } else {
                val screenStage = when {
                    !hasRegisteredBusiness -> "ONBOARDING"
                    isLocked && prefs.appLockEnabled -> "LOCK_SCREEN"
                    else -> "DASHBOARD"
                }

                val onboardingRestoreState by viewModel.vbkRestoreUiState.collectAsStateWithLifecycle()
                val reduceMotion = rememberReduceMotionEnabled()

                Crossfade(
                    targetState = screenStage,
                    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
                    label = "root_flow"
                ) { stage ->
                    when (stage) {
                        "ONBOARDING" -> OnboardingScreen(
                            onCompleteOnboarding = { formData ->
                                viewModel.completeOnboarding(formData)
                            },
                            onLanguageSelected = { lang ->
                                viewModel.applyLanguage(lang)
                            },
                            isSubmitting = isCompletingOnboarding,
                            setupErrorMessage = onboardingError,
                            onClearSetupError = { viewModel.clearOnboardingError() },
                            onCompleteOnboardingWithOpId = { formData, opId ->
                                viewModel.completeOnboarding(formData, opId)
                            },
                            restoreState = onboardingRestoreState,
                            onPickRestoreUri = { uri, name, size ->
                                viewModel.pickRestoreUri(activity, uri, name, size)
                            },
                            onSubmitRestorePassword = { pwChars ->
                                viewModel.submitRestorePassword(activity, pwChars)
                            },
                            onExecuteRestore = { mode ->
                                viewModel.executePreparedRestore(activity, mode)
                            },
                            onCompletePostRestorePinSetup = { pin, enableBio, deleteSnap ->
                                viewModel.completePostRestorePinSetup(pin, enableBio, deleteSnap)
                            },
                            onDismissRestoreFlow = {
                                viewModel.dismissRestoreFlow()
                            },
                            onOpenDashboardAfterRestore = {}
                        )

                        "LOCK_SCREEN" -> LockScreen(
                            companyName = activeCompany?.businessName ?: "Vanijya Vault",
                            activeUserName = prefs.activeUserName,
                            biometricEnabled = prefs.biometricEnabled,
                            pinErrorMessage = pinError,
                            onPinSubmitted = { pin -> viewModel.unlockWithPin(pin) },
                            onBiometricUnlocked = { viewModel.unlockWithBiometric() },
                            onClearError = { viewModel.clearPinError() },
                            rateLimitStatus = pinRateLimitStatus,
                            onCooldownExpired = { viewModel.refreshPinRateLimitStatus() }
                        )

                        else -> MainShellHost(
                            activity = activity,
                            viewModel = viewModel,
                            prefs = prefs,
                            companies = companies,
                            activeCompany = activeCompany,
                            pendingAlertRoute = pendingAlertRoute,
                            onConsumePendingAlertRoute = onConsumePendingAlertRoute
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShellHost(
    activity: MainActivity,
    viewModel: VanijyaViewModel,
    prefs: AppPreferencesState,
    companies: List<CompanyEntity>,
    activeCompany: CompanyEntity?,
    pendingAlertRoute: String?,
    onConsumePendingAlertRoute: () -> Unit
) {
    val users by viewModel.users.collectAsStateWithLifecycle()
    val taxRates by viewModel.taxRates.collectAsStateWithLifecycle()
    val rolePermissions by viewModel.rolePermissions.collectAsStateWithLifecycle()
    val hsnMasterList by viewModel.hsnMasterList.collectAsStateWithLifecycle()
    val recentAuditLogs by viewModel.recentAuditLogs.collectAsStateWithLifecycle()

    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val partyAddresses by viewModel.partyAddresses.collectAsStateWithLifecycle()
    val partyGroups by viewModel.partyGroups.collectAsStateWithLifecycle()
    val partyCustomFields by viewModel.partyCustomFields.collectAsStateWithLifecycle()
    val partyLedgerEntries by viewModel.partyLedgerEntries.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val itemCategories by viewModel.itemCategories.collectAsStateWithLifecycle()
    val itemUnits by viewModel.itemUnits.collectAsStateWithLifecycle()
    val unitConversions by viewModel.unitConversions.collectAsStateWithLifecycle()
    val itemBatches by viewModel.itemBatches.collectAsStateWithLifecycle()
    val itemSerials by viewModel.itemSerials.collectAsStateWithLifecycle()
    val itemVariants by viewModel.itemVariants.collectAsStateWithLifecycle()
    val warehouses by viewModel.warehouses.collectAsStateWithLifecycle()
    val stockLedger by viewModel.stockLedger.collectAsStateWithLifecycle()
    val itemBundles by viewModel.itemBundles.collectAsStateWithLifecycle()
    val priceLists by viewModel.priceLists.collectAsStateWithLifecycle()

    val numberSeries by viewModel.numberSeries.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val txnLines by viewModel.txnLines.collectAsStateWithLifecycle()
    val txnCharges by viewModel.txnCharges.collectAsStateWithLifecycle()
    val txnTaxLines by viewModel.txnTaxLines.collectAsStateWithLifecycle()
    val txnLinks by viewModel.txnLinks.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val paymentAllocations by viewModel.paymentAllocations.collectAsStateWithLifecycle()
    val cheques by viewModel.cheques.collectAsStateWithLifecycle()
    val recurringTemplates by viewModel.recurringTemplates.collectAsStateWithLifecycle()
    val stockCostLayers by viewModel.stockCostLayers.collectAsStateWithLifecycle()
    val productionEntries by viewModel.productionEntries.collectAsStateWithLifecycle()
    val productionMaterials by viewModel.productionMaterials.collectAsStateWithLifecycle()

    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val partyNotes by viewModel.partyNotes.collectAsStateWithLifecycle()
    val dataIntegrityReport by viewModel.dataIntegrityReport.collectAsStateWithLifecycle()

    LaunchedEffect(prefs.activeCompanyId, users.size) {
        viewModel.refreshBackupRestoreSecurityMeta()
    }

    val reconciliationProps = collectReconciliationProps(activity, viewModel, prefs, activeCompany)
    val cashBankProps = collectCashBankProps(viewModel)
    val staffProps = collectStaffProps(viewModel, prefs, activeCompany)
    val gstProps = collectGstProps(viewModel, prefs, activeCompany)
    val taxProps = collectTaxProps(activity, viewModel, prefs, activeCompany)

    LaunchedEffect(
        activeCompany?.businessName,
        transactions,
        cashBankProps.cashEntries,
        prefs.hideAmounts,
        prefs.hideWidgetsOnLock
    ) {
        val todayStartMs = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val todaySalesPaise = transactions
            .filter {
                !it.isDeleted &&
                    it.status != "Cancelled" &&
                    SalesDocTypes.segmentForDocType(it.docType) == "Sales" &&
                    it.docType != SalesDocTypes.PURCHASE_BILL &&
                    it.txnDate >= todayStartMs
            }
            .sumOf { it.grandTotalPaise }
        val cashBalancePaise = CashBookCalculator.totalCashBalancePaise(cashBankProps.cashEntries)
        viewModel.syncWidgetSummarySnapshot(
            businessName = activeCompany?.businessName?.ifBlank { "Vanijya" } ?: "Vanijya",
            todaySalesPaise = todaySalesPaise,
            cashBalancePaise = cashBalancePaise
        )
    }

    VanijyaMainShell(
        prefs = prefs,
        companies = companies,
        activeCompany = activeCompany,
        users = users,
        taxRates = taxRates,
        rolePermissions = rolePermissions,
        hsnMasterList = hsnMasterList,
        recentAuditLogs = recentAuditLogs,
        onToggleHideAmounts = { viewModel.toggleHideAmounts() },
        onLockNow = { viewModel.lockVaultNow() },
        onSwitchCompany = { viewModel.switchCompany(it) },
        onCreateAdditionalCompany = { name, gstin ->
            viewModel.createAdditionalCompany(name, gstin)
        },
        onSwitchUserByPin = { pin, cb ->
            viewModel.switchUserByPin(pin, cb)
        },
        onSaveBusinessProfile = { viewModel.saveBusinessProfile(it) },
        onSaveInvoiceSettings = { prefix, startNo, fyMonth ->
            viewModel.saveInvoiceSettings(prefix, startNo, fyMonth)
        },
        onUpdateRoundingMode = { viewModel.updateRoundingMode(it) },
        onUpdateDecimals = { viewModel.updateDecimals(it) },
        onUpdateDateFormat = { viewModel.updateDateFormat(it) },
        onUpdateShowVanijyaPdfFooter = { viewModel.updateShowVanijyaPdfFooter(it) },
        onUpdatePdfPrintSettings = { viewModel.updatePdfPrintSettings(it) },
        onUpdateStockCostingMethod = { viewModel.setStockCostingMethod(it) },
        onUpdateTheme = { viewModel.updateTheme(it) },
        onUpdateReduceGlassEffects = { viewModel.updateReduceGlassEffects(it) },
        onUpdateLanguage = { viewModel.applyLanguage(it) },
        onUpdateAutoLock = { viewModel.updateAutoLock(it) },
        onSetAppLockEnabled = { viewModel.setAppLockEnabled(it) },
        onCreatePinAndEnableAppLock = { pin, bio, cb ->
            viewModel.createPinAndEnableAppLock(pin, bio, cb)
        },
        onDismissAppLockTip = { viewModel.dismissAppLockTip() },
        onUpdateHideAmounts = { viewModel.updateHideAmounts(it) },
        onUpdateBlockScreenshots = { viewModel.updateBlockScreenshots(it) },
        onUpdateBiometricEnabled = { viewModel.updateBiometricEnabled(it) },
        onChangePin = { cur, next, cb -> viewModel.changePin(cur, next, cb) },
        onAddLocalUser = { name, role, pin, cb ->
            viewModel.addLocalUser(name, role, pin, cb)
        },
        onUpdateTaxRate = { viewModel.updateTaxRate(it) },
        onUpdateRolePermission = { viewModel.updateRolePermission(it) },
        onVerifyPin = { pin, cb -> viewModel.verifyPinOnly(pin, cb) },
        onVerifyPinAndResetApp = { pin, cb ->
            viewModel.verifyPinAndResetApp(pin, cb)
        },
        onBiometricResetApp = { viewModel.resetAppAfterBiometric() },
        parties = parties,
        partyAddresses = partyAddresses,
        partyGroups = partyGroups,
        partyCustomFields = partyCustomFields,
        partyLedgerEntries = partyLedgerEntries,
        items = items,
        itemCategories = itemCategories,
        itemUnits = itemUnits,
        unitConversions = unitConversions,
        itemBatches = itemBatches,
        itemSerials = itemSerials,
        itemVariants = itemVariants,
        warehouses = warehouses,
        stockLedger = stockLedger,
        itemBundles = itemBundles,
        priceLists = priceLists,
        onSaveParty = { party, addresses, customFields ->
            viewModel.saveParty(party, addresses, customFields)
        },
        onRecordPartyLedgerMovement = { entry ->
            viewModel.recordPartyLedgerMovement(entry)
        },
        onDeleteParties = { ids ->
            viewModel.deleteParties(ids)
        },
        onBulkImportParties = { rows, cb ->
            viewModel.bulkImportParties(rows, cb)
        },
        onSaveItem = { item, initialBatch, variants, serials, bundles ->
            viewModel.saveItem(item, initialBatch, variants, serials, bundles)
        },
        onRecordStockAdjustment = { adjustment ->
            viewModel.recordStockAdjustment(adjustment)
        },
        onRecordStockTransfer = { transfer ->
            viewModel.recordStockTransfer(transfer)
        },
        onBulkUpdateItemPricesAndTax = { itemIds, priceChangeBps, newTaxBps, cb ->
            viewModel.bulkUpdateItemPricesAndTax(itemIds, priceChangeBps, newTaxBps, cb)
        },
        onBulkImportItems = { rows, cb ->
            viewModel.bulkImportItems(rows, cb)
        },
        onSaveItemCategory = { name, desc ->
            viewModel.saveItemCategory(name, desc)
        },
        onSaveWarehouse = { name, code, addr, incharge, phone ->
            viewModel.saveWarehouse(name, code, addr, incharge, phone)
        },
        numberSeries = numberSeries,
        transactions = transactions,
        txnLines = txnLines,
        txnCharges = txnCharges,
        txnTaxLines = txnTaxLines,
        txnLinks = txnLinks,
        payments = payments,
        paymentAllocations = paymentAllocations,
        cheques = cheques,
        recurringTemplates = recurringTemplates,
        onSaveOrUpdateDocument = { header, lines, charges, taxLines, srcId, rel, paidNow, modesJson ->
            viewModel.saveOrUpdateSalesDocument(
                header = header,
                lines = lines,
                charges = charges,
                taxLines = taxLines,
                sourceTxnIdForConversion = srcId,
                conversionRelationship = rel,
                immediatePaymentReceivedPaise = paidNow,
                immediatePaymentModesJson = modesJson
            )
        },
        onCancelDocument = { txnId, reason ->
            viewModel.cancelSalesDocument(txnId, reason)
        },
        onConvertDocument = { srcId, targetType ->
            viewModel.convertSalesDocument(srcId, targetType)
        },
        onRecordPayment = { payment, allocations, cheque ->
            viewModel.recordPaymentWithAllocations(payment, allocations, cheque)
        },
        onUpdateChequeStatus = { chequeId, status, penaltyPaise, reason ->
            viewModel.updateChequeStatus(chequeId, status, penaltyPaise, reason)
        },
        onSaveRecurringTemplate = { tpl ->
            viewModel.saveRecurringTemplate(tpl)
        },
        onRunRecurringNow = { tplId ->
            viewModel.runRecurringTemplateNow(tplId)
        },
        stockCostLayers = stockCostLayers,
        productionEntries = productionEntries,
        productionMaterials = productionMaterials,
        onRecordProductionEntry = { entry, mats ->
            viewModel.recordProductionEntry(entry, mats)
        },
        reconciliationProps = reconciliationProps,
        cashBankProps = cashBankProps,
        staffProps = staffProps,
        gstProps = gstProps,
        taxProps = taxProps,
        initialAlertRoute = pendingAlertRoute,
        onConsumeInitialAlertRoute = onConsumePendingAlertRoute,
        step9BProps = Step9BShellProps(
            recentSearches = recentSearches,
            onSearchGlobalDatabase = { q -> viewModel.searchGlobalDatabase(q) },
            onRecordRecentSearch = { q -> viewModel.recordRecentSearch(q) },
            onClearRecentSearches = { viewModel.clearRecentSearches() },
            onUpdateHideWidgetsOnLock = { enabled -> viewModel.updateHideWidgetsOnLock(enabled) },
            onUpdateNotificationPreferences = { next -> viewModel.updateNotificationPreferences(next) },
            onAddCustomRoleWithUser = { userName, roleName, pin, permissions, cb ->
                viewModel.addCustomRoleWithUser(userName, roleName, pin, permissions, cb)
            },
            partyNotes = partyNotes,
            onAddPartyNote = { partyId, partyName, noteText, followUpAtMs ->
                viewModel.addPartyNote(partyId, partyName, noteText, followUpAtMs)
            },
            onTogglePartyNoteCompleted = { noteId, completed ->
                viewModel.togglePartyNoteCompleted(noteId, completed)
            },
            onDeletePartyNote = { noteId ->
                viewModel.deletePartyNote(noteId)
            },
            dataIntegrityReport = dataIntegrityReport,
            onRunDataIntegrityDiagnostics = { viewModel.runDataIntegrityDiagnostics() },
            onRepairBalancesAndOrphans = { cb -> viewModel.repairBalancesAndOrphans(cb) },
            onRebuildSearchIndexes = { cb -> viewModel.rebuildSearchIndexes(cb) },
            onOptimizeDatabase = { cb -> viewModel.optimizeDatabase(cb) },
            onDismissGettingStarted = { viewModel.dismissGettingStartedCard() }
        )
    )
}

@Composable
private fun collectReconciliationProps(
    activity: MainActivity,
    viewModel: VanijyaViewModel,
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?
): SettingsReconciliationProps {
    val reconciliationReport by viewModel.reconciliationReport.collectAsStateWithLifecycle()
    val payrollSettings by viewModel.payrollSettings.collectAsStateWithLifecycle()
    val gstSettings by viewModel.gstSettings.collectAsStateWithLifecycle()
    val openingBalances by viewModel.openingBalances.collectAsStateWithLifecycle()
    val capitalEntries by viewModel.capitalEntries.collectAsStateWithLifecycle()
    val accountHeadMappings by viewModel.accountHeadMappings.collectAsStateWithLifecycle()
    val fyClosingSnapshots by viewModel.fyClosingSnapshots.collectAsStateWithLifecycle()
    val reportFavourites by viewModel.reportFavourites.collectAsStateWithLifecycle()
    val bankAccounts by viewModel.bankAccounts.collectAsStateWithLifecycle()
    val bankEntries by viewModel.bankEntries.collectAsStateWithLifecycle()
    val cashEntries by viewModel.cashEntries.collectAsStateWithLifecycle()
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val stockCostLayers by viewModel.stockCostLayers.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val expenseCategories by viewModel.expenseCategories.collectAsStateWithLifecycle()
    val otherIncomes by viewModel.otherIncomes.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val loanSchedules by viewModel.loanSchedules.collectAsStateWithLifecycle()
    val payrollLines by viewModel.payrollLines.collectAsStateWithLifecycle()
    val payrollPayments by viewModel.payrollPayments.collectAsStateWithLifecycle()
    val advanceLoans by viewModel.advanceLoans.collectAsStateWithLifecycle()

    val taxSettings by viewModel.taxSettings.collectAsStateWithLifecycle()
    val lawSectionMaps by viewModel.lawSectionMaps.collectAsStateWithLifecycle()
    val assetBlocks by viewModel.assetBlocks.collectAsStateWithLifecycle()
    val tdsSections by viewModel.tdsSections.collectAsStateWithLifecycle()
    val taxSlabs by viewModel.taxSlabs.collectAsStateWithLifecycle()
    val taxInstalmentDates by viewModel.taxInstalmentDates.collectAsStateWithLifecycle()

    val backupLogs by viewModel.backupLogs.collectAsStateWithLifecycle()
    val restoreLogs by viewModel.restoreLogs.collectAsStateWithLifecycle()
    val vbkBackupProgress by viewModel.vbkBackupProgress.collectAsStateWithLifecycle()
    val vbkRestoreUiState by viewModel.vbkRestoreUiState.collectAsStateWithLifecycle()
    val pendingSafetySnapshotPath by viewModel.pendingSafetySnapshotPath.collectAsStateWithLifecycle()
    val hasAppLockConfigured by viewModel.hasAppLockConfigured.collectAsStateWithLifecycle()
    val recentlyDeletedCompanies by viewModel.recentlyDeletedCompanies.collectAsStateWithLifecycle()
    val firmActivityLogs by viewModel.firmActivityLogs.collectAsStateWithLifecycle()

    return SettingsReconciliationProps(
        report = reconciliationReport,
        onRunCheck = { viewModel.runReconciliationCheck() },
        onFixMismatches = { partyIds, itemIds, onDone ->
            viewModel.fixReconciliationMismatches(partyIds, itemIds, onDone)
        },
        step6BProps = SettingsStep6BProps(
            payrollSettings = payrollSettings,
            onSavePayrollSetting = { setting, cb ->
                viewModel.savePayrollSetting(setting, cb)
            }
        ),
        step7A1Props = SettingsStep7A1Props(
            gstSettings = gstSettings,
            onSaveGstSetting = { setting, cb ->
                viewModel.saveGstSetting(setting, cb)
            }
        ),
        step7B1Props = Step7B1SettingsProps(
            openingBalances = openingBalances,
            capitalEntries = capitalEntries,
            accountHeadMappings = accountHeadMappings,
            fyClosingSnapshots = fyClosingSnapshots,
            bankAccounts = bankAccounts,
            bankEntries = bankEntries,
            cashEntries = cashEntries,
            parties = parties,
            items = items,
            stockCostLayers = stockCostLayers,
            transactions = transactions,
            payments = payments,
            expenses = expenses,
            expenseCategories = expenseCategories,
            otherIncomes = otherIncomes,
            loans = loans,
            loanSchedules = loanSchedules,
            payrollLines = payrollLines,
            payrollPayments = payrollPayments,
            advanceLoans = advanceLoans,
            onSaveOpeningBalances = { fyCode, entries, cb ->
                viewModel.saveOpeningBalancesForFy(fyCode, entries, cb)
            },
            onSaveAccountHeadMapping = { mapping, cb ->
                viewModel.saveAccountHeadMapping(mapping, cb)
            },
            onCloseFinancialYear = { snap, nextFy, nextObs, nextFyEnt, lockYr, cb ->
                viewModel.closeFinancialYear(snap, nextFy, nextObs, nextFyEnt, lockYr, cb)
            },
            onToggleFyLock = { fyCode, locked, reason, cb ->
                viewModel.toggleFyLock(fyCode, locked, reason, cb)
            },
            reportFavourites = reportFavourites,
            onToggleReportFavourite = { reportId ->
                viewModel.toggleReportFavourite(reportId)
            },
            onRecordReportOpened = { reportId ->
                viewModel.recordReportOpened(reportId)
            }
        ),
        step7B2Props = Step7B2SettingsProps(
            activeCompany = activeCompany,
            fyStartMonth = activeCompany?.fyStartMonth ?: prefs.fyStartMonth,
            taxSettings = taxSettings,
            lawSectionMaps = lawSectionMaps,
            assetBlocks = assetBlocks,
            tdsSections = tdsSections,
            taxSlabs = taxSlabs,
            taxInstalmentDates = taxInstalmentDates,
            onSaveTaxSetting = { setting, syncPan, cb ->
                viewModel.saveTaxSetting(setting, syncPan) { cb() }
            },
            onSaveLawSectionMap = { map, cb ->
                viewModel.saveLawSectionMap(map) { cb() }
            },
            onSaveAssetBlock = { block, cb ->
                viewModel.saveAssetBlock(block) { cb() }
            },
            onSaveTdsSection = { sec, cb ->
                viewModel.saveTdsSection(sec) { cb() }
            },
            onSaveTaxSlab = { slab, cb ->
                viewModel.saveTaxSlab(slab) { cb() }
            },
            onSaveTaxInstalmentDate = { inst, cb ->
                viewModel.saveTaxInstalmentDate(inst) { cb() }
            }
        ),
        step8AProps = SettingsBackupRestoreProps(
            backupLogs = backupLogs,
            restoreLogs = restoreLogs,
            backupProgress = vbkBackupProgress,
            restoreState = vbkRestoreUiState,
            lastBackupTimestampMs = viewModel.getLastBackupTimestampMs(),
            pendingSafetySnapshotPath = pendingSafetySnapshotPath,
            hasAppLockConfigured = hasAppLockConfigured,
            isFreshInstall = !prefs.onboardingCompleted,
            interruptedRestoreRecovered = (activity.application as? VanijyaApp)?.interruptedRestoreRecoveredOnStartup == true,
            step8BProps = com.example.feature.settings.Step8BBackupToolsProps(
                autoBackupSettings = prefs.autoBackupSettings,
                backupHealth = com.example.core.backup.BackupHealthCalculator.evaluate(
                    lastBackupAtMs = viewModel.getLastBackupTimestampMs(),
                    latestLog = backupLogs.firstOrNull(),
                    autoSettings = prefs.autoBackupSettings
                ),
                onUpdateAutoBackupSettings = { transform ->
                    viewModel.updateAutoBackupSettings(transform)
                },
                onSaveAutoBackupPassword = { chars ->
                    viewModel.saveAutoBackupPassword(activity, chars)
                },
                onClearAutoBackupPassword = {
                    viewModel.clearAutoBackupPassword(activity)
                },
                onRunAutoBackupNow = { cb ->
                    viewModel.runAutoBackupNow(activity, cb)
                },
                onInspectVbkHeaderForVerify = { uri, cb ->
                    viewModel.inspectVbkHeaderForVerify(activity, uri, cb)
                },
                onVerifyBackupFile = { uri, name, size, pw, cb ->
                    viewModel.verifyBackupFileOnly(activity, uri, name, size, pw, cb)
                },
                onExportTabular = { domain, format, cb ->
                    viewModel.exportTabularData(activity, domain, format, cb)
                },
                onGenerateTemplate = { domain, format, cb ->
                    viewModel.generateImportTemplate(activity, domain, format, cb)
                },
                onPreviewTabularImport = { domain, sheet, mapping, cb ->
                    viewModel.previewTabularImport(domain, sheet, mapping, cb)
                },
                onCommitTabularImport = { preview, skipInvalid, policy, cb ->
                    viewModel.commitTabularImport(activity, preview, skipInvalid, policy, cb)
                },
                onPreviewVyaparImport = { p, i, b, cb ->
                    viewModel.previewVyaparImport(p, i, b, cb)
                },
                onCommitVyaparImport = { preview, policy, cb ->
                    viewModel.commitVyaparImport(activity, preview, policy, cb)
                }
            ),
            onStartBackup = { options, pwChars ->
                viewModel.startVbkBackup(activity, options, pwChars)
            },
            onCancelBackup = {
                viewModel.cancelVbkBackup(activity)
            },
            onResetBackupProgress = {
                viewModel.resetVbkBackupProgress()
            },
            onPickRestoreUri = { uri, name, size ->
                viewModel.pickRestoreUri(activity, uri, name, size)
            },
            onPickRestoreUriForNewBusiness = { uri, name, size ->
                viewModel.pickRestoreUri(
                    context = activity,
                    uri = uri,
                    displayName = name,
                    sizeBytes = size,
                    lockedMode = com.example.core.backup.VbkRestoreMode.NEW_BUSINESS
                )
            },
            onSubmitRestorePassword = { pwChars ->
                viewModel.submitRestorePassword(activity, pwChars)
            },
            onExecuteRestore = { mode ->
                viewModel.executePreparedRestore(activity, mode)
            },
            onCompletePostRestorePinSetup = { pin, enableBio, deleteSnap ->
                viewModel.completePostRestorePinSetup(pin, enableBio, deleteSnap)
            },
            onDismissRestoreFlow = {
                viewModel.dismissRestoreFlow()
            },
            onDeleteSafetySnapshot = { logId, path ->
                viewModel.deleteSafetySnapshot(logId, path)
            },
            onDismissFirstInvoiceBackupTip = {
                viewModel.dismissFirstInvoiceBackupTip()
            }
        ),
        firmManagementProps = com.example.feature.settings.FirmManagementProps(
            recentlyDeletedCompanies = recentlyDeletedCompanies,
            firmActivityLogs = firmActivityLogs,
            activeRole = prefs.activeUserRole,
            hasPinLock = hasAppLockConfigured,
            biometricEnabled = prefs.biometricEnabled,
            onInspectFirmData = { companyId, cb ->
                viewModel.inspectFirmData(companyId, cb)
            },
            onBackupSingleFirm = { company, uri, pwChars, cb ->
                viewModel.backupSingleFirm(company, uri, pwChars, cb)
            },
            onSoftDeleteFirm = { companyId, cb ->
                viewModel.softDeleteFirm(companyId, cb)
            },
            onRestoreFirm = { companyId, cb ->
                viewModel.restoreFirm(companyId, cb)
            },
            onPermanentlyDeleteFirm = { companyId, cb ->
                viewModel.permanentlyDeleteFirm(companyId, cb)
            },
            onVerifyPin = { pin, cb ->
                viewModel.verifyPinOnly(pin, cb)
            },
            onBiometricVerify = { cb ->
                com.example.core.security.BiometricAuthHelper.promptBiometric(
                    activity = activity,
                    title = "Confirm firm deletion",
                    subtitle = "Verify your identity to delete this firm",
                    onSuccess = { cb(true) },
                    onUsePinFallback = { cb(false) }
                )
            }
        )
    )
}

@Composable
private fun collectCashBankProps(viewModel: VanijyaViewModel): CashBankShellProps {
    val bankAccounts by viewModel.bankAccounts.collectAsStateWithLifecycle()
    val cashEntries by viewModel.cashEntries.collectAsStateWithLifecycle()
    val bankEntries by viewModel.bankEntries.collectAsStateWithLifecycle()
    val bankReconciliations by viewModel.bankReconciliations.collectAsStateWithLifecycle()
    val cashDayClosingSettings by viewModel.cashDayClosingSettings.collectAsStateWithLifecycle()
    val expenseCategories by viewModel.expenseCategories.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val otherIncomes by viewModel.otherIncomes.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val loanSchedules by viewModel.loanSchedules.collectAsStateWithLifecycle()
    val recurringExpenses by viewModel.recurringExpenses.collectAsStateWithLifecycle()
    val capitalEntries by viewModel.capitalEntries.collectAsStateWithLifecycle()

    return CashBankShellProps(
        bankAccounts = bankAccounts,
        cashEntries = cashEntries,
        bankEntries = bankEntries,
        bankReconciliations = bankReconciliations,
        cashDayClosingSettings = cashDayClosingSettings,
        expenseCategories = expenseCategories,
        expenses = expenses,
        otherIncomes = otherIncomes,
        budgets = budgets,
        loans = loans,
        loanSchedules = loanSchedules,
        recurringExpenses = recurringExpenses,
        onSaveBankAccount = { viewModel.saveBankAccount(it) },
        onSaveCashEntry = { viewModel.saveCashEntry(it) },
        onDeleteCashEntry = { viewModel.deleteCashEntry(it) },
        onSaveBankEntry = { viewModel.saveBankEntry(it) },
        onDeleteBankEntry = { viewModel.deleteBankEntry(it) },
        onRecordTransfer = { fromId, toId, amt, date, ref, note ->
            viewModel.recordTransfer(fromId, toId, amt, date, ref, note)
        },
        onMarkBankEntryReconciled = { entryId, cleared, stmtDate, particulars, ref ->
            viewModel.markBankEntryReconciled(entryId, cleared, stmtDate, particulars, ref)
        },
        onApplyCsvReconciliationMatches = { accId, matches, unmatched, onDone ->
            viewModel.applyCsvReconciliationMatches(accId, matches, unmatched, onDone)
        },
        onSaveCashDayClosing = { _, serialized ->
            com.example.core.model.CashDayClosingRecord.fromStorageString(serialized)?.let { rec ->
                viewModel.saveCashDayClosing(rec)
            }
        },
        onDeletePayment = { payId, reason ->
            viewModel.deletePayment(payId, reason)
        },
        onSaveOrUpdateDocumentWithBank = { header, lines, charges, taxLines, srcId, rel, paidNow, modesJson, bankAccId ->
            viewModel.saveOrUpdateSalesDocument(
                header = header,
                lines = lines,
                charges = charges,
                taxLines = taxLines,
                sourceTxnIdForConversion = srcId,
                conversionRelationship = rel,
                immediatePaymentReceivedPaise = paidNow,
                immediatePaymentModesJson = modesJson,
                immediateBankAccountId = bankAccId
            )
        },
        onSaveExpenseCategory = { viewModel.saveExpenseCategory(it) },
        onSaveExpense = { viewModel.saveExpense(it) },
        onDeleteExpense = { viewModel.deleteExpense(it) },
        onRestoreExpense = { viewModel.restoreExpense(it) },
        onSaveOtherIncome = { viewModel.saveOtherIncome(it) },
        onDeleteOtherIncome = { viewModel.deleteOtherIncome(it) },
        onSaveBudget = { viewModel.saveBudget(it) },
        onDeleteBudget = { viewModel.deleteBudget(it) },
        onSaveLoanWithSchedule = { viewModel.saveLoanWithSchedule(it) },
        onPayLoanEmi = { loanId, schedId, paidDate, mode, bankId, note ->
            viewModel.payLoanEmi(loanId, schedId, paidDate, mode, bankId, note)
        },
        onRecordLoanPrepayment = { loanId, amt, paidDate, mode, bankId, note ->
            viewModel.recordLoanPrepayment(loanId, amt, paidDate, mode, bankId, note)
        },
        onSaveRecurringExpense = { viewModel.saveRecurringExpenseTemplate(it) },
        onDeleteRecurringExpense = { viewModel.deleteRecurringExpenseTemplate(it) },
        onPostRecurringExpenseNow = { viewModel.postRecurringExpenseNow(it) },
        capitalEntries = capitalEntries,
        onRecordCapitalEntry = { type, amt, dateMs, mode, bankId, bankName, cat, note ->
            viewModel.recordCapitalEntry(type, amt, dateMs, mode, bankId, bankName, cat, note)
        },
        onDeleteCapitalEntry = { viewModel.deleteCapitalEntry(it) }
    )
}

@Composable
private fun collectStaffProps(
    viewModel: VanijyaViewModel,
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?
): StaffShellProps {
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val employeeDocuments by viewModel.employeeDocuments.collectAsStateWithLifecycle()
    val salaryStructures by viewModel.salaryStructures.collectAsStateWithLifecycle()
    val attendanceRecords by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val leaveTypes by viewModel.leaveTypes.collectAsStateWithLifecycle()
    val leaveBalances by viewModel.leaveBalances.collectAsStateWithLifecycle()
    val leaveRequests by viewModel.leaveRequests.collectAsStateWithLifecycle()
    val holidays by viewModel.holidays.collectAsStateWithLifecycle()
    val payrollSettings by viewModel.payrollSettings.collectAsStateWithLifecycle()
    val payrollRuns by viewModel.payrollRuns.collectAsStateWithLifecycle()
    val payrollLines by viewModel.payrollLines.collectAsStateWithLifecycle()
    val payrollPayments by viewModel.payrollPayments.collectAsStateWithLifecycle()
    val advanceLoans by viewModel.advanceLoans.collectAsStateWithLifecycle()
    val advanceRecoveries by viewModel.advanceRecoveries.collectAsStateWithLifecycle()
    val payslips by viewModel.payslips.collectAsStateWithLifecycle()
    val bankAccounts by viewModel.bankAccounts.collectAsStateWithLifecycle()

    return StaffShellProps(
        data = StaffScreenData(
            activeCompany = activeCompany,
            employees = employees,
            employeeDocuments = employeeDocuments,
            salaryStructures = salaryStructures,
            attendanceRecords = attendanceRecords,
            leaveTypes = leaveTypes,
            leaveBalances = leaveBalances,
            leaveRequests = leaveRequests,
            holidays = holidays,
            payrollSettings = payrollSettings,
            payrollRuns = payrollRuns,
            payrollLines = payrollLines,
            payrollPayments = payrollPayments,
            advanceLoans = advanceLoans,
            advanceRecoveries = advanceRecoveries,
            payslips = payslips,
            bankAccounts = bankAccounts,
            roundingMode = prefs.roundingMode,
            pdfPrintSettings = prefs.pdfPrintSettings
        ),
        callbacks = StaffScreenCallbacks(
            onSaveEmployee = { emp, sal, docs, cb -> viewModel.saveEmployee(emp, sal, docs, cb) },
            onToggleEmployeeStatus = { id, status, cb -> viewModel.toggleEmployeeStatus(id, status, cb) },
            onDeleteEmployee = { id, cb -> viewModel.deleteEmployee(id, cb) },
            onSaveEmployeeDocument = { doc, cb -> viewModel.saveEmployeeDocument(doc, cb) },
            onDeleteEmployeeDocument = { id, cb -> viewModel.deleteEmployeeDocument(id, cb) },
            onMarkAttendance = { empId, dateKey, status, leaveTypeId, inTime, outTime, otMins, note, cb ->
                viewModel.markAttendance(
                    employeeId = empId,
                    dateKey = dateKey,
                    status = status,
                    leaveTypeId = leaveTypeId,
                    checkInTime = inTime,
                    checkOutTime = outTime,
                    overtimeMinutes = otMins,
                    note = note,
                    onSaved = cb
                )
            },
            onUndoAttendance = { snapshot -> viewModel.undoAttendanceMutation(snapshot) },
            onMarkAllPresent = { dateKey, overwrite, cb -> viewModel.markAllPresent(dateKey, overwrite, cb) },
            onSaveLeaveType = { lt, cb -> viewModel.saveLeaveType(lt, cb) },
            onSaveLeaveRequest = { req, cb -> viewModel.saveLeaveRequest(req, cb) },
            onSaveHoliday = { hol, cb -> viewModel.saveHoliday(hol, cb) },
            onDeleteHoliday = { id, cb -> viewModel.deleteHoliday(id, cb) },
            onImportIndianHolidays = { year, cb -> viewModel.importIndianHolidays(year, cb) },
            onRunDraftPayroll = { year, month, cb -> viewModel.runDraftPayroll(year, month, cb) },
            onUpdatePayrollLine = { line, cb -> viewModel.updatePayrollLine(line, cb) },
            onApprovePayrollRun = { runId, cb -> viewModel.approvePayrollRun(runId, cb) },
            onUnlockPayrollRun = { runId, reason, cb -> viewModel.unlockPayrollRun(runId, reason, cb) },
            onRecordSalaryPayment = { lineId, amountPaise, mode, bankId, dateMs, ref, note, cb ->
                viewModel.recordSalaryPayment(
                    lineId = lineId,
                    amountPaise = amountPaise,
                    paymentMode = mode,
                    bankAccountId = bankId,
                    paymentDateMs = dateMs,
                    referenceNo = ref,
                    note = note,
                    onDone = cb
                )
            },
            onPayWholePayrollRun = { runId, mode, bankId, dateMs, ref, note, cb ->
                viewModel.payWholePayrollRun(
                    runId = runId,
                    paymentMode = mode,
                    bankAccountId = bankId,
                    paymentDateMs = dateMs,
                    referenceNo = ref,
                    note = note,
                    onDone = cb
                )
            },
            onReverseSalaryPayment = { payId, reason, cb -> viewModel.reverseSalaryPayment(payId, reason, cb) },
            onSaveAdvanceLoan = { adv, cb -> viewModel.saveAdvanceLoan(adv, cb) },
            onRecordManualAdvanceRepayment = { advId, amt, mode, bankId, dateMs, ref, note, cb ->
                viewModel.recordManualAdvanceRepayment(
                    advanceLoanId = advId,
                    amountPaise = amt,
                    paymentMode = mode,
                    bankAccountId = bankId,
                    repaymentDateMs = dateMs,
                    referenceNo = ref,
                    note = note,
                    onDone = cb
                )
            },
            onUpdatePayslipPdfPath = { slipId, pdfPath -> viewModel.updatePayslipPdfPath(slipId, pdfPath) }
        )
    )
}

@Composable
private fun collectGstProps(
    viewModel: VanijyaViewModel,
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?
): GstHubProps {
    val gstSettings by viewModel.gstSettings.collectAsStateWithLifecycle()
    val gstReturnSnapshots by viewModel.gstReturnSnapshots.collectAsStateWithLifecycle()
    val gstExportLogs by viewModel.gstExportLogs.collectAsStateWithLifecycle()
    val gstDueDates by viewModel.gstDueDates.collectAsStateWithLifecycle()
    val einvoiceInfos by viewModel.einvoiceInfos.collectAsStateWithLifecycle()
    val ewayInfos by viewModel.ewayInfos.collectAsStateWithLifecycle()
    val gstr2bImports by viewModel.gstr2bImports.collectAsStateWithLifecycle()
    val gstr2bRows by viewModel.gstr2bRows.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val txnLines by viewModel.txnLines.collectAsStateWithLifecycle()
    val txnTaxLines by viewModel.txnTaxLines.collectAsStateWithLifecycle()
    val txnLinks by viewModel.txnLinks.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val parties by viewModel.parties.collectAsStateWithLifecycle()

    return GstHubProps(
        data = GstScreenData(
            activeCompany = activeCompany,
            gstSettings = gstSettings,
            gstReturnSnapshots = gstReturnSnapshots,
            gstExportLogs = gstExportLogs,
            gstDueDates = gstDueDates,
            einvoiceInfos = einvoiceInfos,
            ewayInfos = ewayInfos,
            gstr2bImports = gstr2bImports,
            gstr2bRows = gstr2bRows,
            transactions = transactions,
            txnLines = txnLines,
            txnTaxLines = txnTaxLines,
            txnLinks = txnLinks,
            payments = payments,
            expenses = expenses,
            parties = parties,
            hideAmounts = prefs.hideAmounts,
            decimals = prefs.decimalPlaces,
            pdfPrintSettings = prefs.pdfPrintSettings
        ),
        callbacks = GstScreenCallbacks(
            onSaveGstSetting = { setting, cb -> viewModel.saveGstSetting(setting, cb) },
            onSaveReturnSnapshot = { snapshot, cb -> viewModel.saveGstReturnSnapshot(snapshot, cb) },
            onRecordExportLog = { log, cb -> viewModel.recordGstExportLog(log, cb) },
            onSaveGstDueDate = { rule, cb -> viewModel.saveGstDueDate(rule, cb) },
            onSaveEinvoiceInfo = { info, cb -> viewModel.saveEinvoiceInfo(info, cb) },
            onSaveEwayInfo = { info, cb -> viewModel.saveEwayInfo(info, cb) },
            onSaveGstr2bReconciliation = { imp, rows, cb ->
                viewModel.saveGstr2bReconciliation(imp, rows, true, cb)
            },
            onUpdateGstr2bRowAction = { row, updateItc, acceptPortal, cb ->
                viewModel.updateGstr2bRowAction(row, updateItc, acceptPortal, cb)
            }
        )
    )
}

@Composable
private fun collectTaxProps(
    activity: MainActivity,
    viewModel: VanijyaViewModel,
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?
): TaxHubProps {
    val taxSettings by viewModel.taxSettings.collectAsStateWithLifecycle()
    val lawSectionMaps by viewModel.lawSectionMaps.collectAsStateWithLifecycle()
    val assetBlocks by viewModel.assetBlocks.collectAsStateWithLifecycle()
    val fixedAssets by viewModel.fixedAssets.collectAsStateWithLifecycle()
    val depreciationEntries by viewModel.depreciationEntries.collectAsStateWithLifecycle()
    val tdsSections by viewModel.tdsSections.collectAsStateWithLifecycle()
    val tdsEntries by viewModel.tdsEntries.collectAsStateWithLifecycle()
    val tcsEntries by viewModel.tcsEntries.collectAsStateWithLifecycle()
    val advanceTaxPayments by viewModel.advanceTaxPayments.collectAsStateWithLifecycle()
    val taxSlabs by viewModel.taxSlabs.collectAsStateWithLifecycle()
    val taxInstalmentDates by viewModel.taxInstalmentDates.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val otherIncomes by viewModel.otherIncomes.collectAsStateWithLifecycle()
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val items by viewModel.items.collectAsStateWithLifecycle()
    val stockCostLayers by viewModel.stockCostLayers.collectAsStateWithLifecycle()
    val bankAccounts by viewModel.bankAccounts.collectAsStateWithLifecycle()
    val cashEntries by viewModel.cashEntries.collectAsStateWithLifecycle()
    val bankEntries by viewModel.bankEntries.collectAsStateWithLifecycle()
    val loans by viewModel.loans.collectAsStateWithLifecycle()
    val loanSchedules by viewModel.loanSchedules.collectAsStateWithLifecycle()
    val payrollLines by viewModel.payrollLines.collectAsStateWithLifecycle()
    val advanceLoans by viewModel.advanceLoans.collectAsStateWithLifecycle()
    val openingBalances by viewModel.openingBalances.collectAsStateWithLifecycle()
    val capitalEntries by viewModel.capitalEntries.collectAsStateWithLifecycle()
    val accountHeadMappings by viewModel.accountHeadMappings.collectAsStateWithLifecycle()
    val gstSettings by viewModel.gstSettings.collectAsStateWithLifecycle()
    val gstReturnSnapshots by viewModel.gstReturnSnapshots.collectAsStateWithLifecycle()
    val partyLedgerEntries by viewModel.partyLedgerEntries.collectAsStateWithLifecycle()
    val attachments by viewModel.attachments.collectAsStateWithLifecycle()
    val caPackLogs by viewModel.caPackLogs.collectAsStateWithLifecycle()
    val itrDatasheetNotes by viewModel.itrDatasheetNotes.collectAsStateWithLifecycle()
    val caPackProgress by viewModel.caPackProgress.collectAsStateWithLifecycle()

    return TaxHubProps(
        data = TaxScreenData(
            activeCompany = activeCompany,
            fyStartMonth = activeCompany?.fyStartMonth ?: prefs.fyStartMonth,
            stockCostingMethod = prefs.stockCostingMethod,
            hideAmounts = prefs.hideAmounts,
            decimals = prefs.decimalPlaces,
            pdfPrintSettings = prefs.pdfPrintSettings,
            taxSettings = taxSettings,
            lawSectionMaps = lawSectionMaps,
            assetBlocks = assetBlocks,
            fixedAssets = fixedAssets,
            depreciationEntries = depreciationEntries,
            tdsSections = tdsSections,
            tdsEntries = tdsEntries,
            tcsEntries = tcsEntries,
            advanceTaxPayments = advanceTaxPayments,
            taxSlabs = taxSlabs,
            taxInstalmentDates = taxInstalmentDates,
            transactions = transactions,
            payments = payments,
            expenses = expenses,
            otherIncomes = otherIncomes,
            parties = parties,
            items = items,
            stockCostLayers = stockCostLayers,
            bankAccounts = bankAccounts,
            cashEntries = cashEntries,
            bankEntries = bankEntries,
            loans = loans,
            loanSchedules = loanSchedules,
            payrollLines = payrollLines,
            advanceLoans = advanceLoans,
            openingBalances = openingBalances,
            capitalEntries = capitalEntries,
            accountHeadMappings = accountHeadMappings,
            gstSettings = gstSettings,
            gstReturnSnapshots = gstReturnSnapshots,
            partyLedgerEntries = partyLedgerEntries,
            attachments = attachments,
            caPackLogs = caPackLogs,
            itrDatasheetNotes = itrDatasheetNotes,
            caPackProgress = caPackProgress,
            lastBackupTimestampMs = viewModel.getLastBackupTimestampMs()
        ),
        callbacks = TaxScreenCallbacks(
            onSaveTaxSetting = { setting, syncPan, cb -> viewModel.saveTaxSetting(setting, syncPan) { cb() } },
            onSaveLawSectionMap = { map, cb -> viewModel.saveLawSectionMap(map) { cb() } },
            onSaveAssetBlock = { block, cb -> viewModel.saveAssetBlock(block) { cb() } },
            onSaveFixedAsset = { asset, cb -> viewModel.saveFixedAsset(asset) { cb() } },
            onDeleteFixedAsset = { id, cb -> viewModel.deleteFixedAsset(id) { cb() } },
            onSaveTdsSection = { sec, cb -> viewModel.saveTdsSection(sec) { cb() } },
            onSaveTdsEntry = { entry, cb -> viewModel.saveTdsEntry(entry) { cb() } },
            onDeleteTdsEntry = { id, cb -> viewModel.deleteTdsEntry(id) { cb() } },
            onUpdateTdsForm26As = { id, amt, cb -> viewModel.updateTdsForm26AsAmount(id, amt) { cb() } },
            onSaveTcsEntry = { entry, cb -> viewModel.saveTcsEntry(entry) { cb() } },
            onDeleteTcsEntry = { id, cb -> viewModel.deleteTcsEntry(id) { cb() } },
            onUpdateTcsForm26As = { id, amt, cb -> viewModel.updateTcsForm26AsAmount(id, amt) { cb() } },
            onRecordAdvanceTaxChallan = { fyCode, label, dateMs, amt, bsr, challan, mode, bankId, bankName, asExp, note, cb ->
                viewModel.recordAdvanceTaxChallan(
                    fyCode = fyCode,
                    instalmentLabel = label,
                    paymentDateMs = dateMs,
                    amountPaise = amt,
                    bsrCode = bsr,
                    challanSerialNo = challan,
                    paymentMode = mode,
                    bankAccountId = bankId,
                    bankAccountName = bankName,
                    postAsTaxExpense = asExp,
                    note = note,
                    onSaved = { cb() }
                )
            },
            onDeleteAdvanceTaxChallan = { id, cb -> viewModel.deleteAdvanceTaxChallan(id) { cb() } },
            onSaveTaxSlab = { slab, cb -> viewModel.saveTaxSlab(slab) { cb() } },
            onSaveTaxInstalmentDate = { inst, cb -> viewModel.saveTaxInstalmentDate(inst) { cb() } },
            onSaveItrDatasheetNote = { note, cb -> viewModel.saveItrDatasheetNote(note) { cb() } },
            onDeleteItrDatasheetNote = { id, cb -> viewModel.deleteItrDatasheetNote(id) { cb() } },
            onStartCaPackBuild = { options -> viewModel.startCaPackBuild(activity.applicationContext, options) },
            onCancelCaPackBuild = { viewModel.cancelCaPackBuild(activity.applicationContext) },
            onResetCaPackProgress = { viewModel.resetCaPackProgress() },
            onDeleteCaPackLog = { id, cb -> viewModel.deleteCaPackLog(id) { cb() } }
        )
    )
}
