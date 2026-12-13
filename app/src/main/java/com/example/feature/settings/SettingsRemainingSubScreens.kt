package com.example.feature.settings

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import com.example.BuildConfig
import com.example.R
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.AutoLockTimeout
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemUnitEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.ThemeMode
import com.example.core.database.UnitConversionEntity
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.designsystem.vanijyaCheckboxColors
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaSwitchColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.AppRole
import com.example.core.model.Money
import com.example.core.model.StockCostingMethod
import com.example.core.model.Validators
import com.example.core.security.BiometricAuthHelper
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import kotlinx.coroutines.launch

// ============================================================================
// GENERAL: APPEARANCE, LANGUAGE, NUMBERS & FORMAT
// ============================================================================

fun appLanguageDisplayName(code: String): String = when (code.lowercase()) {
    "hi" -> "हिन्दी (Hindi)"
    "bn" -> "বাংলা (Bengali)"
    "gu" -> "ગુજરાતી (Gujarati)"
    "mr" -> "मराठी (Marathi)"
    "ta" -> "தமிழ் (Tamil)"
    "te" -> "తెలుగు (Telugu)"
    "kn" -> "ಕನ್ನಡ (Kannada)"
    else -> "English"
}

@Composable
fun AppearanceSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateReduceGlassEffects: (Boolean) -> Unit = {}
) {
    val snackbar = rememberVanijyaSnackbarController()

    SettingsSubScreenScaffold(
        title = stringResource(R.string.settings_appearance_title),
        subtitle = "Theme: ${themeModeDisplayName(prefs.themeMode)}",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_appearance"
    ) {
        item {
            SettingsGroupCard(sectionTitle = stringResource(R.string.settings_theme_mode)) {
                SettingsSegmentedChoiceRow(
                    title = stringResource(R.string.settings_app_theme),
                    helperText = stringResource(R.string.settings_app_theme_helper),
                    options = listOf(
                        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
                        ThemeMode.LIGHT to stringResource(R.string.theme_light),
                        ThemeMode.DARK to stringResource(R.string.theme_dark),
                        ThemeMode.AMOLED to stringResource(R.string.theme_amoled)
                    ),
                    selectedValue = prefs.themeMode,
                    highlighted = highlightedKey == "theme_mode",
                    testTagPrefix = "settings_theme",
                    onSelected = { mode ->
                        onUpdateTheme(mode)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
        item {
            SettingsGroupCard(sectionTitle = stringResource(R.string.settings_visual_comfort)) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_reduce_glass_title),
                    helperText = stringResource(R.string.settings_reduce_glass_helper),
                    checked = prefs.reduceGlassEffects,
                    highlighted = highlightedKey == "reduce_glass_effects",
                    testTag = "settings_toggle_reduce_glass",
                    onCheckedChange = { reduce ->
                        onUpdateReduceGlassEffects(reduce)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
    }
}

@Composable
fun LanguageSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateLanguage: (String) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()

    SettingsSubScreenScaffold(
        title = stringResource(R.string.settings_language_title),
        subtitle = appLanguageDisplayName(prefs.languageCode),
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_language"
    ) {
        item {
            SettingsGroupCard(sectionTitle = stringResource(R.string.settings_display_language)) {
                SettingsSegmentedChoiceRow(
                    title = stringResource(R.string.settings_interface_language),
                    helperText = stringResource(R.string.settings_language_helper),
                    options = listOf(
                        "en" to "English",
                        "hi" to "हिन्दी (Hindi)",
                        "bn" to "বাংলা (Bengali)"
                    ),
                    selectedValue = prefs.languageCode,
                    highlighted = highlightedKey == "app_language",
                    testTagPrefix = "settings_lang",
                    onSelected = { lang ->
                        onUpdateLanguage(lang)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
        item {
            SettingsGroupCard(sectionTitle = stringResource(R.string.settings_regional_languages_title)) {
                SettingsSegmentedChoiceRow(
                    title = stringResource(R.string.settings_more_indian_languages),
                    helperText = stringResource(R.string.settings_regional_languages_helper),
                    options = listOf(
                        "gu" to "ગુજરાતી (Gujarati)",
                        "mr" to "मराठी (Marathi)",
                        "ta" to "தமிழ் (Tamil)",
                        "te" to "తెలుగు (Telugu)",
                        "kn" to "ಕನ್ನಡ (Kannada)"
                    ),
                    selectedValue = prefs.languageCode,
                    highlighted = highlightedKey == "app_language",
                    testTagPrefix = "settings_lang",
                    onSelected = { lang ->
                        onUpdateLanguage(lang)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
    }
}

@Composable
fun NumbersFormatSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateRoundingMode: (RoundingModeOption) -> Unit,
    onUpdateDecimals: (Int) -> Unit,
    onUpdateDateFormat: (String) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val sampleAmount = Money(123456750L).formatIndian(
        decimals = prefs.decimalPlaces,
        masked = false
    )

    SettingsSubScreenScaffold(
        title = "Numbers and format",
        subtitle = "Indian Lakh/Crore grouping ($sampleAmount)",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_numbers_format"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Rounding & Decimals") {
                SettingsSegmentedChoiceRow(
                    title = "Rounding mode",
                    helperText = "Applied to invoice totals in exact paise",
                    options = listOf(
                        RoundingModeOption.NEAREST to stringResource(R.string.settings_rounding_nearest),
                        RoundingModeOption.UP to stringResource(R.string.settings_rounding_up),
                        RoundingModeOption.DOWN to stringResource(R.string.settings_rounding_down)
                    ),
                    selectedValue = prefs.roundingMode,
                    highlighted = highlightedKey == "rounding_mode",
                    testTagPrefix = "rounding_chip",
                    onSelected = { mode ->
                        onUpdateRoundingMode(mode)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
                SettingsRowDivider()
                SettingsSegmentedChoiceRow(
                    title = "Decimal places",
                    helperText = "Preview: $sampleAmount",
                    options = listOf(
                        0 to "0 (₹1,250)",
                        1 to "1 (₹1,250.5)",
                        2 to "2 (₹1,250.50)"
                    ),
                    selectedValue = prefs.decimalPlaces,
                    highlighted = highlightedKey == "decimal_places",
                    testTagPrefix = "decimals_chip",
                    onSelected = { dec ->
                        onUpdateDecimals(dec)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Date Format") {
                SettingsSegmentedChoiceRow(
                    title = "Date display pattern",
                    options = listOf(
                        "dd MMM yyyy" to "dd MMM yyyy",
                        "dd/MM/yyyy" to "dd/MM/yyyy",
                        "dd-MM-yyyy" to "dd-MM-yyyy",
                        "yyyy-MM-dd" to "yyyy-MM-dd"
                    ),
                    selectedValue = prefs.dateFormatPattern,
                    testTagPrefix = "date_fmt_chip",
                    onSelected = { fmt ->
                        onUpdateDateFormat(fmt)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
    }
}

// ============================================================================
// BUSINESS: BUSINESS PROFILE & FIRMS
// ============================================================================

@Composable
fun BusinessProfileSubScreen(
    activeCompany: CompanyEntity?,
    showBackButton: Boolean,
    listState: LazyListState,
    expandedSections: MutableMap<String, Boolean>,
    onBack: () -> Unit,
    onSaveBusinessProfile: (CompanyEntity) -> Unit
) {
    val fieldColors = vanijyaTextFieldColors()
    val snackbar = rememberVanijyaSnackbarController()

    val initialName = activeCompany?.businessName ?: ""
    val initialOwner = activeCompany?.ownerName ?: ""
    val initialAddress = activeCompany?.address ?: ""
    val initialPhone = activeCompany?.phone ?: ""
    val initialEmail = activeCompany?.email ?: ""
    val initialGstin = activeCompany?.gstin ?: ""
    val initialPan = activeCompany?.pan ?: ""
    val initialStateCode = activeCompany?.stateCode.orEmpty()
    val initialStateName = activeCompany?.stateName.orEmpty()
    val initialLogoUri = activeCompany?.logoUri ?: ""
    val initialSigUri = activeCompany?.signatureUri ?: ""
    val initialSignatoryName = activeCompany?.signatoryName ?: ""
    val initialSignatoryDesignation = activeCompany?.signatoryDesignation ?: ""

    var bizName by remember(activeCompany?.id, initialName) { mutableStateOf(initialName) }
    var bizOwnerName by remember(activeCompany?.id, initialOwner) { mutableStateOf(initialOwner) }
    var bizAddress by remember(activeCompany?.id, initialAddress) { mutableStateOf(initialAddress) }
    var bizPhone by remember(activeCompany?.id, initialPhone) { mutableStateOf(initialPhone) }
    var bizEmail by remember(activeCompany?.id, initialEmail) { mutableStateOf(initialEmail) }
    var bizGstin by remember(activeCompany?.id, initialGstin) { mutableStateOf(initialGstin) }
    var bizPan by remember(activeCompany?.id, initialPan) { mutableStateOf(initialPan) }
    var bizStateCode by remember(activeCompany?.id, initialStateCode) { mutableStateOf(initialStateCode) }
    var bizStateName by remember(activeCompany?.id, initialStateName) { mutableStateOf(initialStateName) }
    var bizStateError by remember(activeCompany?.id) { mutableStateOf<String?>(null) }
    var bizLogoUri by remember(activeCompany?.id, initialLogoUri) { mutableStateOf(initialLogoUri) }
    var bizSignatureUri by remember(activeCompany?.id, initialSigUri) { mutableStateOf(initialSigUri) }
    var bizSignatoryName by remember(activeCompany?.id, initialSignatoryName) { mutableStateOf(initialSignatoryName) }
    var bizSignatoryDesignation by remember(activeCompany?.id, initialSignatoryDesignation) { mutableStateOf(initialSignatoryDesignation) }

    val gstinValidation = remember(bizGstin) { Validators.validateGstin(bizGstin) }
    val isGstRegisteredFirm = activeCompany?.gstMode in setOf("REGULAR_GST", "COMPOSITION") || bizGstin.isNotBlank()
    val hasUnsaved = bizName != initialName ||
        bizOwnerName != initialOwner ||
        bizAddress != initialAddress ||
        bizPhone != initialPhone ||
        bizEmail != initialEmail ||
        bizGstin != initialGstin ||
        bizPan != initialPan ||
        bizStateCode != initialStateCode ||
        bizStateName != initialStateName ||
        bizLogoUri != initialLogoUri ||
        bizSignatureUri != initialSigUri ||
        bizSignatoryName != initialSignatoryName ||
        bizSignatoryDesignation != initialSignatoryDesignation

    SettingsSubScreenScaffold(
        title = "Business profile",
        subtitle = bizName.ifBlank { "Trade name, owner, GSTIN & address" },
        showBackButton = showBackButton,
        onBack = onBack,
        hasUnsavedChanges = hasUnsaved,
        onSave = {
            if (activeCompany == null) return@SettingsSubScreenScaffold
            if (gstinValidation is Validators.ValidationResult.Invalid) {
                snackbar.show(gstinValidation.reason, VanijyaSnackbarType.ERROR)
                return@SettingsSubScreenScaffold
            }
            if (isGstRegisteredFirm && bizStateCode.isBlank()) {
                bizStateError = "Select your state"
                snackbar.show("Select your state to save a GST profile", VanijyaSnackbarType.ERROR)
                return@SettingsSubScreenScaffold
            }
            if (isGstRegisteredFirm && Validators.hasGstinStateMismatch(bizGstin, bizStateCode)) {
                bizStateError = "State does not match GSTIN"
                snackbar.show("State does not match GSTIN", VanijyaSnackbarType.ERROR)
                return@SettingsSubScreenScaffold
            }
            bizStateError = null
            onSaveBusinessProfile(
                activeCompany.copy(
                    businessName = bizName.trim().ifBlank { activeCompany.businessName },
                    ownerName = bizOwnerName.trim(),
                    address = bizAddress.trim(),
                    phone = bizPhone.trim(),
                    email = bizEmail.trim(),
                    gstin = bizGstin.trim().uppercase(),
                    pan = bizPan.trim().uppercase(),
                    stateCode = bizStateCode,
                    stateName = bizStateName,
                    logoUri = bizLogoUri,
                    signatureUri = bizSignatureUri,
                    signatoryName = bizSignatoryName.trim(),
                    signatoryDesignation = bizSignatoryDesignation.trim()
                )
            )
            snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
        },
        onCancel = {
            bizName = initialName
            bizOwnerName = initialOwner
            bizAddress = initialAddress
            bizPhone = initialPhone
            bizEmail = initialEmail
            bizGstin = initialGstin
            bizPan = initialPan
            bizStateCode = initialStateCode
            bizStateName = initialStateName
            bizLogoUri = initialLogoUri
            bizSignatureUri = initialSigUri
            bizSignatoryName = initialSignatoryName
            bizSignatoryDesignation = initialSignatoryDesignation
        },
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_business_profile"
    ) {
        // Section 1: open by default
        item {
            CollapsibleSection(
                sectionKey = "biz_identity",
                title = "Identity & GSTIN",
                subtitle = if (bizGstin.isNotBlank()) bizGstin else "Trade name, owner, GSTIN, PAN & state",
                defaultExpanded = true,
                expandedStateMap = expandedSections,
                testTag = "settings_biz_identity_section"
            ) {
                OutlinedTextField(
                    value = bizName,
                    onValueChange = { bizName = it },
                    label = { Text("Business / Trade Name") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_biz_name_input")
                )
                OutlinedTextField(
                    value = bizOwnerName,
                    onValueChange = { bizOwnerName = it },
                    label = { Text("Owner name") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_biz_owner_input")
                )
                OutlinedTextField(
                    value = bizGstin,
                    onValueChange = { raw ->
                        val upper = raw.uppercase().take(15)
                        bizGstin = upper
                        Validators.extractPanFromGstin(upper)?.let { bizPan = it }
                        if (upper.length == 15 && Validators.validateGstin(upper) is Validators.ValidationResult.Valid) {
                            Validators.extractStateFromGstin(upper)?.let { st ->
                                bizStateCode = st.code
                                bizStateName = st.name
                                bizStateError = null
                            }
                        }
                    },
                    label = { Text("GSTIN (15-character)") },
                    placeholder = { Text("Enter 15-character GSTIN") },
                    singleLine = true,
                    colors = fieldColors,
                    isError = gstinValidation is Validators.ValidationResult.Invalid,
                    supportingText = {
                        if (gstinValidation is Validators.ValidationResult.Invalid) {
                            Text(gstinValidation.reason, color = MaterialTheme.colorScheme.error)
                        }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_biz_gstin_input")
                )
                OutlinedTextField(
                    value = bizPan,
                    onValueChange = { bizPan = it.uppercase().take(10) },
                    label = { Text("PAN") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                com.example.core.designsystem.StatePickerField(
                    stateCode = bizStateCode,
                    stateName = bizStateName,
                    onStateSelected = { code, name ->
                        bizStateCode = code
                        bizStateName = name
                        bizStateError = null
                    },
                    label = "State / Place of Supply",
                    placeholder = "Select state",
                    errorText = bizStateError,
                    gstinForMismatchCheck = bizGstin,
                    includeOtherTerritory = true,
                    testTagPrefix = "settings_biz_state"
                )
            }
        }

        // Section 2: collapsed by default
        item {
            CollapsibleSection(
                sectionKey = "biz_contact",
                title = "Contact & Address",
                subtitle = bizPhone.ifBlank { "Address, phone & email" },
                defaultExpanded = false,
                expandedStateMap = expandedSections,
                testTag = "settings_biz_contact_section"
            ) {
                OutlinedTextField(
                    value = bizAddress,
                    onValueChange = { bizAddress = it },
                    label = { Text("Business Address") },
                    minLines = 2,
                    maxLines = 4,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = bizPhone,
                        onValueChange = { bizPhone = it.filter(Char::isDigit).take(10) },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bizEmail,
                        onValueChange = { bizEmail = it },
                        label = { Text("Email") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Section 3: Logo, Signature & Authorised Signatory
        item {
            val brandingSummary = when {
                bizLogoUri.isNotBlank() && bizSignatureUri.isNotBlank() -> "Logo & signature configured"
                bizLogoUri.isNotBlank() -> "Logo set • Add signature"
                bizSignatureUri.isNotBlank() -> "Signature set • Add logo"
                else -> "Add logo, draw or pick signature"
            }
            CollapsibleSection(
                sectionKey = "biz_branding",
                title = "Logo & Signature",
                subtitle = brandingSummary,
                defaultExpanded = true,
                expandedStateMap = expandedSections,
                testTag = "settings_biz_branding_section"
            ) {
                BusinessLogoAndSignatureEditor(
                    companyId = activeCompany?.id ?: "default",
                    logoUri = bizLogoUri,
                    signatureUri = bizSignatureUri,
                    onLogoUpdated = { path ->
                        bizLogoUri = path
                        if (activeCompany != null) {
                            onSaveBusinessProfile(
                                activeCompany.copy(
                                    businessName = bizName.trim().ifBlank { activeCompany.businessName },
                                    ownerName = bizOwnerName.trim(),
                                    address = bizAddress.trim(),
                                    phone = bizPhone.trim(),
                                    email = bizEmail.trim(),
                                    gstin = bizGstin.trim().uppercase(),
                                    pan = bizPan.trim().uppercase(),
                                    stateCode = bizStateCode,
                                    stateName = bizStateName,
                                    logoUri = path,
                                    signatureUri = bizSignatureUri,
                                    signatoryName = bizSignatoryName.trim(),
                                    signatoryDesignation = bizSignatoryDesignation.trim()
                                )
                            )
                        }
                    },
                    onSignatureUpdated = { path ->
                        bizSignatureUri = path
                        if (activeCompany != null) {
                            onSaveBusinessProfile(
                                activeCompany.copy(
                                    businessName = bizName.trim().ifBlank { activeCompany.businessName },
                                    ownerName = bizOwnerName.trim(),
                                    address = bizAddress.trim(),
                                    phone = bizPhone.trim(),
                                    email = bizEmail.trim(),
                                    gstin = bizGstin.trim().uppercase(),
                                    pan = bizPan.trim().uppercase(),
                                    stateCode = bizStateCode,
                                    stateName = bizStateName,
                                    logoUri = bizLogoUri,
                                    signatureUri = path,
                                    signatoryName = bizSignatoryName.trim(),
                                    signatoryDesignation = bizSignatoryDesignation.trim()
                                )
                            )
                        }
                    },
                    onStatusMessage = { msg -> snackbar.show(msg, VanijyaSnackbarType.SUCCESS) }
                )

                OutlinedTextField(
                    value = bizSignatoryName,
                    onValueChange = { bizSignatoryName = it },
                    label = { Text("Authorised signatory name (optional)") },
                    placeholder = { Text("e.g., Rajesh Sharma") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_biz_signatory_name_input")
                )

                OutlinedTextField(
                    value = bizSignatoryDesignation,
                    onValueChange = { bizSignatoryDesignation = it },
                    label = { Text("Designation (optional)") },
                    placeholder = { Text("e.g., Proprietor / Managing Director") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_biz_signatory_designation_input")
                )
            }
        }
    }
}

@Composable
fun FirmsSubScreen(
    companies: List<CompanyEntity>,
    activeCompany: CompanyEntity?,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit,
    onSwitchCompany: (CompanyEntity) -> Unit,
    onCreateAdditionalCompany: (String, String) -> Unit,
    onRestoreNewBusinessFromBackup: (Uri, String, Long) -> Unit = { _, _, _ -> },
    onEditFirm: (CompanyEntity) -> Unit = {},
    firmManagementProps: FirmManagementProps = FirmManagementProps()
) {
    val context = LocalContext.current
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()
    var showAddBusinessDialog by rememberSaveable { mutableStateOf(false) }
    var showRecentlyDeleted by rememberSaveable { mutableStateOf(false) }
    var deleteCandidateEmpty by remember { mutableStateOf<CompanyEntity?>(null) }
    var deleteCandidateWithData by remember { mutableStateOf<Pair<CompanyEntity, com.example.core.database.FirmDataSummary>?>(null) }
    val isOwner = firmManagementProps.activeRole == com.example.core.model.AppRole.OWNER

    if (showRecentlyDeleted) {
        FirmsRecentlyDeletedView(
            recentlyDeletedCompanies = firmManagementProps.recentlyDeletedCompanies,
            firmActivityLogs = firmManagementProps.firmActivityLogs,
            isOwner = isOwner,
            onBack = { showRecentlyDeleted = false },
            onRestoreFirm = { firm ->
                firmManagementProps.onRestoreFirm(firm.id) { ok, msg ->
                    snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                }
            },
            onPermanentlyDeleteFirm = { firm ->
                firmManagementProps.onPermanentlyDeleteFirm(firm.id) { ok, msg ->
                    snackbar.show(msg, if (ok) VanijyaSnackbarType.INFO else VanijyaSnackbarType.ERROR)
                }
            }
        )
        return
    }

    val restoreFirmPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            var name = "backup.vbk"
            var size = 0L
            runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (nIdx >= 0) name = c.getString(nIdx).orEmpty().ifBlank { "backup.vbk" }
                        if (sIdx >= 0) size = c.getLong(sIdx)
                    }
                }
            }
            onRestoreNewBusinessFromBackup(uri, name, size)
        }
    }

    SettingsSubScreenScaffold(
        title = "Firms",
        subtitle = "${companies.size} firm${if (companies.size == 1) "" else "s"} configured",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_firms",
        headerTrailing = {
            VanijyaButton(
                text = "Add firm",
                icon = Icons.Default.AddBusiness,
                onClick = { showAddBusinessDialog = true },
                testTag = "settings_add_business_btn"
            )
        }
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Your Businesses") {
                companies.forEachIndexed { idx, company ->
                    val isSelected = company.id == activeCompany?.id
                    var menuExpanded by remember(company.id) { mutableStateOf(false) }
                    val subtitle = buildString {
                        append(company.stateName)
                        append(" • ")
                        append(com.example.core.designsystem.friendlyGstModeLabel(company.gstMode))
                        if (company.gstin.isNotBlank()) {
                            append(" • ")
                            append(company.gstin)
                        }
                    }
                    SettingsRow(
                        title = company.businessName,
                        summary = subtitle,
                        showChevron = false,
                        trailingContent = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isSelected) {
                                    StatusChip(status = "Active")
                                }
                                Box {
                                    IconButton(
                                        onClick = { menuExpanded = true },
                                        modifier = Modifier.testTag("firm_menu_${company.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Firm actions for ${company.businessName}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    androidx.compose.material3.DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text("Edit") },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onEditFirm(company)
                                            },
                                            modifier = Modifier.testTag("firm_menu_edit_${company.id}")
                                        )
                                        if (!isSelected) {
                                            androidx.compose.material3.DropdownMenuItem(
                                                text = { Text("Switch to this firm") },
                                                leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onSwitchCompany(company)
                                                    snackbar.show("Switched to ${company.businessName}", VanijyaSnackbarType.SUCCESS)
                                                },
                                                modifier = Modifier.testTag("firm_menu_switch_${company.id}")
                                            )
                                        }
                                        if (isOwner) {
                                            androidx.compose.material3.DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = "Delete firm",
                                                        color = com.example.ui.theme.CoralError,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteForever,
                                                        contentDescription = null,
                                                        tint = com.example.ui.theme.CoralError
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    val guard = com.example.core.database.FirmDeleteEngine.checkCanDeleteFirm(
                                                        targetCompanyId = company.id,
                                                        activeCompanyId = activeCompany?.id.orEmpty(),
                                                        activeCompanies = companies,
                                                        actorRole = firmManagementProps.activeRole
                                                    )
                                                    when (guard) {
                                                        is com.example.core.database.FirmDeleteGuardResult.Blocked -> {
                                                            snackbar.show(guard.reason, VanijyaSnackbarType.INFO)
                                                        }
                                                        com.example.core.database.FirmDeleteGuardResult.Allowed -> {
                                                            firmManagementProps.onInspectFirmData(company.id) { summary ->
                                                                if (summary.isEmpty) {
                                                                    deleteCandidateEmpty = company
                                                                } else {
                                                                    deleteCandidateWithData = company to summary
                                                                }
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.testTag("firm_menu_delete_${company.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        testTag = "settings_firm_row_${company.id}",
                        onClick = {
                            if (!isSelected) {
                                onSwitchCompany(company)
                                snackbar.show("Switched to ${company.businessName}", VanijyaSnackbarType.SUCCESS)
                            }
                        }
                    )
                    if (idx < companies.lastIndex) {
                        SettingsRowDivider()
                    }
                }
            }
        }

        // Recently deleted (30-day recovery & permanent delete) + Firm activity log
        item {
            SettingsGroupCard(sectionTitle = "Recovery & Activity") {
                val delCount = firmManagementProps.recentlyDeletedCompanies.size
                SettingsRow(
                    title = "Recently deleted",
                    summary = if (delCount == 0) {
                        "Deleted firms stay recoverable for 30 days"
                    } else {
                        "$delCount firm${if (delCount == 1) "" else "s"} recoverable • Tap to restore or erase"
                    },
                    icon = Icons.Default.RestoreFromTrash,
                    trailingContent = if (delCount > 0) {
                        { StatusChip(text = "$delCount", color = com.example.ui.theme.CoralError) }
                    } else null,
                    testTag = "firms_recently_deleted_row",
                    onClick = { showRecentlyDeleted = true }
                )
            }
        }

        item {
            SettingsGroupCard(
                sectionTitle = "Restore Firm from Backup",
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "Import an existing business from a .vbk backup as an additional firm. Your existing businesses remain untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                VanijyaButton(
                    text = "Restore from backup",
                    icon = Icons.Default.Backup,
                    isOutlined = true,
                    onClick = { restoreFirmPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "firms_restore_from_backup_btn"
                )
            }
        }
    }

    // Empty firm fast-delete confirmation sheet
    deleteCandidateEmpty?.let { emptyFirm ->
        FirmDeleteEmptySheet(
            company = emptyFirm,
            onDismiss = { deleteCandidateEmpty = null },
            onConfirmDelete = {
                deleteCandidateEmpty = null
                firmManagementProps.onSoftDeleteFirm(emptyFirm.id) { ok, msg ->
                    snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                }
            }
        )
    }

    // Firm with data caution flow sheet
    deleteCandidateWithData?.let { (firm, summary) ->
        FirmDeleteCautionSheet(
            company = firm,
            summary = summary,
            hasPinLock = firmManagementProps.hasPinLock,
            biometricEnabled = firmManagementProps.biometricEnabled,
            onBackupSingleFirm = firmManagementProps.onBackupSingleFirm,
            onVerifyPin = firmManagementProps.onVerifyPin,
            onBiometricVerify = firmManagementProps.onBiometricVerify,
            onDismiss = { deleteCandidateWithData = null },
            onConfirmDelete = {
                deleteCandidateWithData = null
                firmManagementProps.onSoftDeleteFirm(firm.id) { ok, msg ->
                    snackbar.show(msg, if (ok) VanijyaSnackbarType.SUCCESS else VanijyaSnackbarType.ERROR)
                }
            }
        )
    }

    if (showAddBusinessDialog) {
        var newBizName by remember { mutableStateOf("") }
        var newBizGstin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddBusinessDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Add New Business", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newBizName,
                        onValueChange = { newBizName = it },
                        label = { Text("Business Name") },
                        singleLine = true,
                        colors = fieldColors
                    )
                    OutlinedTextField(
                        value = newBizGstin,
                        onValueChange = { newBizGstin = it.uppercase().take(15) },
                        label = { Text("GSTIN (Optional)") },
                        singleLine = true,
                        colors = fieldColors
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newBizName.isNotBlank()) {
                            onCreateAdditionalCompany(newBizName.trim(), newBizGstin.trim())
                            showAddBusinessDialog = false
                            snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                        }
                    }
                ) {
                    Text("Create", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddBusinessDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

// ============================================================================
// BILLING EXTRAS: PAYMENT MODES & BANK ACCOUNTS, UNITS
// ============================================================================

@Composable
fun PaymentModesBankSubScreen(
    activeCompany: CompanyEntity?,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onSaveBusinessProfile: (CompanyEntity) -> Unit
) {
    val fieldColors = vanijyaTextFieldColors()
    val snackbar = rememberVanijyaSnackbarController()

    val initialUpi = activeCompany?.upiId ?: ""
    val initialBankName = activeCompany?.bankName ?: ""
    val initialBankAcct = activeCompany?.bankAccountNo ?: ""
    val initialBankIfsc = activeCompany?.bankIfsc ?: ""

    var bizUpiId by remember(activeCompany?.id, initialUpi) { mutableStateOf(initialUpi) }
    var bizBankName by remember(activeCompany?.id, initialBankName) { mutableStateOf(initialBankName) }
    var bizBankAccount by remember(activeCompany?.id, initialBankAcct) { mutableStateOf(initialBankAcct) }
    var bizBankIfsc by remember(activeCompany?.id, initialBankIfsc) { mutableStateOf(initialBankIfsc) }

    val hasUnsaved = bizUpiId != initialUpi ||
        bizBankName != initialBankName ||
        bizBankAccount != initialBankAcct ||
        bizBankIfsc != initialBankIfsc

    SettingsSubScreenScaffold(
        title = "Payment modes and bank accounts",
        subtitle = bizBankName.ifBlank { "Bank details & offline UPI QR" },
        showBackButton = showBackButton,
        onBack = onBack,
        hasUnsavedChanges = hasUnsaved,
        onSave = {
            if (activeCompany != null) {
                onSaveBusinessProfile(
                    activeCompany.copy(
                        upiId = bizUpiId.trim(),
                        bankName = bizBankName.trim(),
                        bankAccountNo = bizBankAccount.trim(),
                        bankIfsc = bizBankIfsc.trim().uppercase()
                    )
                )
                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
            }
        },
        onCancel = {
            bizUpiId = initialUpi
            bizBankName = initialBankName
            bizBankAccount = initialBankAcct
            bizBankIfsc = initialBankIfsc
        },
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_payment_bank"
    ) {
        item {
            SettingsGroupCard(
                sectionTitle = "UPI & Bank Details on Invoices",
                contentPadding = PaddingValues(16.dp)
            ) {
                OutlinedTextField(
                    value = bizUpiId,
                    onValueChange = { bizUpiId = it },
                    label = { Text("UPI ID (for offline invoice QR)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_upi_id_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = bizBankName,
                    onValueChange = { bizBankName = it },
                    label = { Text("Bank Name") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = bizBankAccount,
                        onValueChange = { bizBankAccount = it.filter(Char::isDigit).take(20) },
                        label = { Text("Account No.") },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = bizBankIfsc,
                        onValueChange = { bizBankIfsc = it.uppercase().take(11) },
                        label = { Text("IFSC") },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.weight(0.9f)
                    )
                }
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Enabled Offline Payment Modes") {
                listOf(
                    "Cash" to "Instant cash ledger entry",
                    "UPI / QR" to "Scannable offline BHIM UPI QR code",
                    "Bank Transfer (NEFT / IMPS / RTGS)" to "Reconciled with Bank Statement",
                    "Cheque" to "Captures cheque number & clearing status",
                    "Card" to "POS / Debit / Credit card settlement"
                ).forEachIndexed { idx, (mode, desc) ->
                    SettingsRow(
                        title = mode,
                        summary = desc,
                        icon = Icons.Default.AccountBalance,
                        highlighted = highlightedKey == "bank_upi" && idx == 0,
                        showChevron = false
                    )
                    if (idx < 4) SettingsRowDivider()
                }
            }
        }
    }
}

@Composable
fun UnitsSubScreen(
    itemUnits: List<ItemUnitEntity>,
    unitConversions: List<UnitConversionEntity>,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit
) {
    val defaultUnits = remember {
        listOf(
            "PCS" to "Pieces (UQC: PCS-PIECES)",
            "KG" to "Kilograms (UQC: KGS-KILOGRAMS)",
            "BOX" to "Boxes (UQC: BOX-BOX)",
            "LTR" to "Litres (UQC: LTR-LITRES)",
            "BAG" to "Bags (UQC: BAG-BAGS)",
            "MTR" to "Metres (UQC: MTR-METERS)",
            "DOZ" to "Dozen (UQC: DOZ-DOZENS)"
        )
    }

    SettingsSubScreenScaffold(
        title = "Units",
        subtitle = "${if (itemUnits.isNotEmpty()) itemUnits.size else defaultUnits.size} GST units available",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        screenTestTag = "settings_sub_units"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "GST Measurement Units") {
                if (itemUnits.isNotEmpty()) {
                    itemUnits.forEachIndexed { idx, unit ->
                        SettingsRow(
                            title = "${unit.shortName} — ${unit.fullName}",
                            summary = if (unit.uqcCode.isNotBlank()) "GST UQC: ${unit.uqcCode}" else "Active billing unit",
                            showChevron = false
                        )
                        if (idx < itemUnits.lastIndex) SettingsRowDivider()
                    }
                } else {
                    defaultUnits.forEachIndexed { idx, (code, label) ->
                        SettingsRow(
                            title = code,
                            summary = label,
                            showChevron = false
                        )
                        if (idx < defaultUnits.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }

        if (unitConversions.isNotEmpty()) {
            item {
                SettingsGroupCard(sectionTitle = "Unit Conversions") {
                    unitConversions.forEachIndexed { idx, conv ->
                        SettingsRow(
                            title = "1 ${conv.baseUnit} = ${conv.multiplier} ${conv.secondaryUnit}",
                            summary = "Automatic secondary unit conversion",
                            showChevron = false
                        )
                        if (idx < unitConversions.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }
    }
}

// ============================================================================
// STOCK: STOCK SETTINGS & COSTING METHOD
// ============================================================================

@Composable
fun StockSettingsSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit,
    onNavigateCosting: () -> Unit
) {
    SettingsSubScreenScaffold(
        title = "Stock settings",
        subtitle = "Valuation: ${prefs.stockCostingMethod.label}",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        screenTestTag = "settings_sub_stock_settings"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Inventory Valuation") {
                SettingsRow(
                    title = "Costing method",
                    summary = prefs.stockCostingMethod.label,
                    icon = Icons.Default.Calculate,
                    testTag = "settings_stock_to_costing_row",
                    onClick = onNavigateCosting
                )
            }
        }
        item {
            SettingsGroupCard(sectionTitle = "Active Inventory Safeguards") {
                SettingsRow(
                    title = "Negative stock warnings",
                    summary = "Warns on sale when quantity exceeds available stock",
                    icon = Icons.Default.Inventory2,
                    showChevron = false
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Batch, serial & expiry tracking",
                    summary = "Captured automatically on purchase bills & stock adjustments",
                    icon = Icons.Default.Inventory2,
                    showChevron = false
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Multi-godown ledger",
                    summary = "Transfers and adjustments write balanced stock ledger entries",
                    icon = Icons.Default.Inventory2,
                    showChevron = false
                )
            }
        }
    }
}

@Composable
fun CostingMethodSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateStockCostingMethod: (StockCostingMethod) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()

    SettingsSubScreenScaffold(
        title = "Costing method",
        subtitle = prefs.stockCostingMethod.label,
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_costing_method"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Stock Valuation & COGS") {
                SettingsSegmentedChoiceRow(
                    title = "Valuation method",
                    helperText = "Used across Purchase Bills, COGS, Stock Valuation, and Production entries",
                    options = StockCostingMethod.entries.map { it to it.label },
                    selectedValue = prefs.stockCostingMethod,
                    highlighted = highlightedKey == "costing_method",
                    testTagPrefix = "costing_chip",
                    onSelected = { method ->
                        onUpdateStockCostingMethod(method)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
    }
}

// ============================================================================
// STAFF: ROLES & USERS, PAYROLL SETTINGS
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RolesUsersSubScreen(
    prefs: AppPreferencesState,
    users: List<AppUserEntity>,
    rolePermissions: List<RolePermissionEntity>,
    showBackButton: Boolean,
    listState: LazyListState,
    expandedSections: MutableMap<String, Boolean>,
    onBack: () -> Unit,
    onAddLocalUser: (String, AppRole, String, (Boolean, String) -> Unit) -> Unit,
    onAddCustomRoleWithUser: (String, String, String, List<RolePermissionEntity>, (Boolean, String) -> Unit) -> Unit = { _, _, _, _, cb -> cb(false, "") },
    onUpdateRolePermission: (RolePermissionEntity) -> Unit
) {
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()
    val chipColors = vanijyaFilterChipColors()

    var showAddUserDialog by rememberSaveable { mutableStateOf(false) }
    val allRoleKeys = remember(rolePermissions, users) {
        val builtIn = AppRole.entries.map { it.name }
        val extras = (rolePermissions.map { it.role } + users.map { it.role })
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() && it !in builtIn }
            .distinct()
            .sorted()
        builtIn + extras
    }
    var selectedRoleKey by rememberSaveable { mutableStateOf(AppRole.MANAGER.name) }

    SettingsSubScreenScaffold(
        title = "Roles and users",
        subtitle = "${users.size} local user${if (users.size == 1) "" else "s"} • ${allRoleKeys.size} roles",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_roles_users",
        headerTrailing = {
            VanijyaButton(
                text = "Add user",
                icon = Icons.Default.PersonAdd,
                onClick = { showAddUserDialog = true },
                testTag = "settings_add_user_btn"
            )
        }
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Local Accounts") {
                users.forEachIndexed { idx, user ->
                    val isCurrent = user.id == prefs.activeUserId
                    SettingsRow(
                        title = user.fullName,
                        summary = "Role: ${user.role}" + if (isCurrent) " • Active session" else "",
                        showChevron = false,
                        trailingContent = {
                            if (isCurrent) {
                                StatusChip(status = "Active")
                            }
                        }
                    )
                    if (idx < users.lastIndex) SettingsRowDivider()
                }
            }
        }

        item {
            CollapsibleSection(
                sectionKey = "rbac_permissions_matrix",
                title = "Role Permissions",
                subtitle = "Per-module View, Create, Edit, Delete & PDF controls (built-in & custom roles)",
                defaultExpanded = false,
                expandedStateMap = expandedSections,
                testTag = "settings_role_permissions_section"
            ) {
                val roleOptions = allRoleKeys.map { key ->
                    val label = AppRole.entries.firstOrNull { it.name == key }?.displayName
                        ?: key.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }
                    key to label
                }
                val currentLabel = roleOptions.firstOrNull { it.first == selectedRoleKey }?.second ?: selectedRoleKey
                SettingsDropdownRow(
                    title = "Role",
                    currentValueLabel = currentLabel,
                    options = roleOptions,
                    selectedValue = selectedRoleKey,
                    testTag = "settings_role_filter_dropdown",
                    onSelect = { selectedRoleKey = it }
                )
                val filteredPerms = rolePermissions.filter { it.role.equals(selectedRoleKey, ignoreCase = true) }
                filteredPerms.forEach { perm ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = perm.module,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SettingsPermissionCheckbox("View", perm.canView) {
                                onUpdateRolePermission(perm.copy(canView = it))
                                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                            }
                            SettingsPermissionCheckbox("Create", perm.canCreate) {
                                onUpdateRolePermission(perm.copy(canCreate = it))
                                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                            }
                            SettingsPermissionCheckbox("Edit", perm.canEdit) {
                                onUpdateRolePermission(perm.copy(canEdit = it))
                                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                            }
                            SettingsPermissionCheckbox("Delete", perm.canDelete) {
                                onUpdateRolePermission(perm.copy(canDelete = it))
                                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                            }
                            SettingsPermissionCheckbox("PDF", perm.canExport) {
                                onUpdateRolePermission(perm.copy(canExport = it))
                                snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddUserDialog) {
        var userName by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf(AppRole.SALESPERSON) }
        var useCustomRole by remember { mutableStateOf(false) }
        var customRoleName by remember { mutableStateOf("") }
        var userPin by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Add Local User & Role", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = userName,
                        onValueChange = { userName = it; errorMsg = null },
                        label = { Text("Full Name") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_new_user_name_input")
                    )
                    Text(
                        text = if (useCustomRole) "Base Permission Template" else "Select Role",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppRole.entries.forEach { role ->
                            val selected = !useCustomRole && selectedRole == role
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    useCustomRole = false
                                    selectedRole = role
                                },
                                label = {
                                    Text(
                                        text = role.displayName,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                colors = chipColors
                            )
                        }
                        FilterChip(
                            selected = useCustomRole,
                            onClick = { useCustomRole = true },
                            label = {
                                Text(
                                    text = "Custom Role",
                                    color = if (useCustomRole) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            colors = chipColors,
                            modifier = Modifier.testTag("settings_custom_role_chip")
                        )
                    }
                    if (useCustomRole) {
                        OutlinedTextField(
                            value = customRoleName,
                            onValueChange = { customRoleName = it; errorMsg = null },
                            label = { Text("Custom Role Name (e.g. Cashier)") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_custom_role_name_input")
                        )
                    }
                    OutlinedTextField(
                        value = userPin,
                        onValueChange = { userPin = it.filter(Char::isDigit).take(6); errorMsg = null },
                        label = { Text("Assign 6-Digit User PIN") },
                        singleLine = true,
                        colors = fieldColors,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_new_user_pin_input")
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (userName.isBlank() || userPin.length != 6) {
                            errorMsg = "Enter a name and a 6-digit PIN"
                        } else if (useCustomRole) {
                            if (customRoleName.isBlank()) {
                                errorMsg = "Enter a custom role name"
                            } else {
                                val templateRows = rolePermissions.filter {
                                    it.role == selectedRole.name
                                }.ifEmpty {
                                    val companyId = prefs.activeCompanyId.ifBlank { "default" }
                                    val now = System.currentTimeMillis()
                                    com.example.core.model.RolePermissionDefaults.defaultPermissionsForRole(selectedRole).map { mp ->
                                        com.example.core.database.RolePermissionEntity(
                                            id = java.util.UUID.randomUUID().toString(),
                                            companyId = companyId,
                                            role = selectedRole.name,
                                            module = mp.module.name,
                                            canView = mp.canView,
                                            canCreate = mp.canCreate,
                                            canEdit = mp.canEdit,
                                            canDelete = mp.canDelete,
                                            canExport = mp.canExport,
                                            createdAt = now,
                                            updatedAt = now
                                        )
                                    }
                                }
                                onAddCustomRoleWithUser(userName, customRoleName, userPin, templateRows) { ok, msg ->
                                    if (ok) {
                                        selectedRoleKey = customRoleName.trim().uppercase().replace(' ', '_')
                                        showAddUserDialog = false
                                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                                    } else {
                                        errorMsg = msg
                                    }
                                }
                            }
                        } else {
                            onAddLocalUser(userName, selectedRole, userPin) { ok, msg ->
                                if (ok) {
                                    showAddUserDialog = false
                                    snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                                } else {
                                    errorMsg = msg
                                }
                            }
                        }
                    }
                ) {
                    Text("Add User", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddUserDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun SettingsPermissionCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = vanijyaCheckboxColors()
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun PayrollSettingsSubScreen(
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit
) {
    SettingsSubScreenScaffold(
        title = "Payroll settings",
        subtitle = "Monthly Indian payroll & statutory defaults",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        screenTestTag = "settings_sub_payroll_settings"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Attendance & Statutory Rules") {
                SettingsRow(
                    title = "Pay cycle",
                    summary = "Monthly (1st to end of month) with attendance pro-rata",
                    icon = Icons.Default.Badge,
                    showChevron = false
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Statutory deductions",
                    summary = "PF, ESI, Professional Tax & TDS configured per employee in Staff",
                    icon = Icons.Default.Badge,
                    showChevron = false
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Salary slips & payouts",
                    summary = "Generated offline as PDF slips with automatic expense recording",
                    icon = Icons.Default.Badge,
                    showChevron = false
                )
            }
        }
    }
}

// ============================================================================
// SECURITY: APP LOCK & PRIVACY
// ============================================================================

@Composable
fun AppLockSubScreen(
    prefs: AppPreferencesState,
    hasStoredPin: Boolean = true,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit = { _, cb -> cb(true) },
    onSetAppLockEnabled: (Boolean) -> Unit = {},
    onCreatePinAndEnableAppLock: (String, Boolean, (Boolean, String) -> Unit) -> Unit = { _, _, cb -> cb(true, "App lock turned on") },
    onChangePin: (String, String, (Boolean, String) -> Unit) -> Unit,
    onUpdateBiometricEnabled: (Boolean) -> Unit,
    onUpdateAutoLock: (AutoLockTimeout) -> Unit
) {
    val context = LocalContext.current
    val snackbar = rememberVanijyaSnackbarController()
    val fieldColors = vanijyaTextFieldColors()
    var showChangePinDialog by rememberSaveable { mutableStateOf(false) }
    var showVerifyToDisableSheet by rememberSaveable { mutableStateOf(false) }
    var showDisableWarningSheet by rememberSaveable { mutableStateOf(false) }
    var showCreatePinSheet by rememberSaveable { mutableStateOf(false) }
    var showReusePinSheet by rememberSaveable { mutableStateOf(false) }

    SettingsSubScreenScaffold(
        title = "App lock",
        subtitle = if (prefs.appLockEnabled) "On • Auto-lock: ${prefs.autoLockTimeout.label}" else "Off",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_app_lock"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "App Lock") {
                SettingsSwitchRow(
                    title = "App lock",
                    helperText = "Ask for fingerprint or PIN when opening Vanijya",
                    icon = Icons.Default.Lock,
                    checked = prefs.appLockEnabled,
                    highlighted = highlightedKey == "app_lock_switch",
                    testTag = "settings_app_lock_switch",
                    onCheckedChange = { targetEnabled ->
                        if (!targetEnabled) {
                            if (hasStoredPin) {
                                val activity = context as? FragmentActivity
                                if (activity != null && prefs.biometricEnabled) {
                                    BiometricAuthHelper.promptBiometric(
                                        activity = activity,
                                        title = "Turn off App lock",
                                        subtitle = "Verify your identity before turning off App lock",
                                        onSuccess = { showDisableWarningSheet = true },
                                        onUsePinFallback = { showVerifyToDisableSheet = true }
                                    )
                                } else {
                                    showVerifyToDisableSheet = true
                                }
                            } else {
                                showDisableWarningSheet = true
                            }
                        } else {
                            if (hasStoredPin) {
                                showReusePinSheet = true
                            } else {
                                showCreatePinSheet = true
                            }
                        }
                    }
                )
            }
        }

        if (!prefs.appLockEnabled) {
            item {
                Text(
                    text = "Turn on App lock to change these",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .testTag("app_lock_disabled_note")
                )
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Unlock Options") {
                SettingsRow(
                    title = stringResource(R.string.settings_change_pin),
                    summary = "Update your 6-digit offline PIN",
                    icon = Icons.Default.LockReset,
                    highlighted = highlightedKey == "app_lock_pin",
                    enabled = prefs.appLockEnabled,
                    testTag = "settings_change_pin_btn",
                    onClick = { showChangePinDialog = true }
                )
                SettingsRowDivider()
                SettingsDropdownRow(
                    title = "Auto-lock timeout",
                    currentValueLabel = prefs.autoLockTimeout.label,
                    options = AutoLockTimeout.entries.map { it to it.label },
                    selectedValue = prefs.autoLockTimeout,
                    icon = Icons.Default.Timer,
                    enabled = prefs.appLockEnabled,
                    testTag = "settings_autolock_dropdown",
                    onSelect = { timeout ->
                        onUpdateAutoLock(timeout)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Biometric / Fingerprint unlock",
                    helperText = "Hardware fingerprint sensor with 6-digit PIN fallback",
                    icon = Icons.Default.Fingerprint,
                    checked = prefs.biometricEnabled,
                    enabled = prefs.appLockEnabled,
                    testTag = "settings_biometric_switch",
                    onCheckedChange = { enabled ->
                        onUpdateBiometricEnabled(enabled)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
    }

    // Sheet 1: Verify existing PIN before turning App lock OFF
    if (showVerifyToDisableSheet) {
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        GlassSheet(
            onDismissRequest = { showVerifyToDisableSheet = false },
            modifier = Modifier.testTag("app_lock_verify_pin_sheet"),
            title = "Confirm your current PIN",
            subtitle = "Enter your 6-digit PIN to turn off App lock",
            bottomBar = {
                SheetBottomActionBar(
                    primaryLabel = "Continue",
                    primaryEnabled = pinInput.length == 6,
                    primaryTestTag = "app_lock_verify_pin_confirm_btn",
                    onPrimaryClick = {
                        onVerifyPin(pinInput) { ok ->
                            if (ok) {
                                pinError = null
                                showVerifyToDisableSheet = false
                                showDisableWarningSheet = true
                            } else {
                                pinError = "Incorrect PIN. Try again."
                            }
                        }
                    },
                    secondaryLabel = "Cancel",
                    secondaryTestTag = "app_lock_verify_pin_cancel_btn",
                    onSecondaryClick = { showVerifyToDisableSheet = false }
                )
            }
        ) {
            OutlinedTextField(
                value = pinInput,
                onValueChange = {
                    pinInput = it.filter(Char::isDigit).take(6)
                    pinError = null
                },
                label = { Text("Current 6-digit PIN") },
                singleLine = true,
                isError = !pinError.isNullOrBlank(),
                supportingText = pinError?.let { err -> { Text(err, color = CoralError) } },
                colors = fieldColors,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_lock_verify_pin_input")
            )
        }
    }

    // Sheet 2: Warning before turning App lock OFF (keeps existing encrypted PIN stored for reuse)
    if (showDisableWarningSheet) {
        GlassSheet(
            onDismissRequest = { showDisableWarningSheet = false },
            modifier = Modifier.testTag("app_lock_turn_off_warning_sheet"),
            title = "Turn off App lock?",
            subtitle = "Your saved PIN stays stored so you can turn App lock back on anytime",
            bottomBar = {
                SheetBottomActionBar(
                    primaryLabel = "Turn off",
                    primaryTestTag = "app_lock_turn_off_confirm_btn",
                    onPrimaryClick = {
                        showDisableWarningSheet = false
                        onSetAppLockEnabled(false)
                        snackbar.show("App lock turned off", VanijyaSnackbarType.INFO)
                    },
                    secondaryLabel = "Cancel",
                    secondaryTestTag = "app_lock_turn_off_cancel_btn",
                    onSecondaryClick = { showDisableWarningSheet = false }
                )
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Warning",
                    tint = CoralError
                )
                Text(
                    text = "Anyone who opens this phone can open your business data",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    // Sheet 3: Turn ON when no PIN exists yet -> Create 6-digit PIN + optional fingerprint
    if (showCreatePinSheet) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var enableBio by rememberSaveable { mutableStateOf(true) }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        GlassSheet(
            onDismissRequest = { showCreatePinSheet = false },
            modifier = Modifier.testTag("app_lock_create_pin_sheet"),
            title = "Set up App lock",
            subtitle = "Create a 6-digit PIN to protect your business data",
            bottomBar = {
                SheetBottomActionBar(
                    primaryLabel = "Turn on App lock",
                    primaryEnabled = newPin.length == 6 && confirmPin.length == 6,
                    primaryTestTag = "app_lock_create_pin_confirm_btn",
                    onPrimaryClick = {
                        if (newPin != confirmPin) {
                            errorMsg = "PINs do not match"
                        } else {
                            onCreatePinAndEnableAppLock(newPin, enableBio) { ok, msg ->
                                if (ok) {
                                    showCreatePinSheet = false
                                    snackbar.show(msg, VanijyaSnackbarType.SUCCESS)
                                } else {
                                    errorMsg = msg
                                }
                            }
                        }
                    },
                    secondaryLabel = "Cancel",
                    secondaryTestTag = "app_lock_create_pin_cancel_btn",
                    onSecondaryClick = { showCreatePinSheet = false }
                )
            }
        ) {
            OutlinedTextField(
                value = newPin,
                onValueChange = { newPin = it.filter(Char::isDigit).take(6); errorMsg = null },
                label = { Text("New 6-digit PIN") },
                singleLine = true,
                colors = fieldColors,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_lock_create_pin_input")
            )
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { confirmPin = it.filter(Char::isDigit).take(6); errorMsg = null },
                label = { Text("Confirm 6-digit PIN") },
                singleLine = true,
                isError = !errorMsg.isNullOrBlank(),
                supportingText = errorMsg?.let { err -> { Text(err, color = CoralError) } },
                colors = fieldColors,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_lock_create_pin_confirm_input")
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { enableBio = !enableBio }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Also allow fingerprint unlock",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Falls back to your 6-digit PIN anytime",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enableBio,
                    onCheckedChange = { enableBio = it },
                    colors = vanijyaSwitchColors(),
                    modifier = Modifier.testTag("app_lock_create_pin_biometric_switch")
                )
            }
        }
    }

    // Sheet 4: Turn ON when a saved encrypted PIN already exists -> Reuse existing PIN
    if (showReusePinSheet) {
        GlassSheet(
            onDismissRequest = { showReusePinSheet = false },
            modifier = Modifier.testTag("app_lock_reenable_sheet"),
            title = "Turn on App lock?",
            subtitle = "Your previously saved 6-digit PIN will be reused",
            bottomBar = {
                SheetBottomActionBar(
                    primaryLabel = "Turn on App lock",
                    primaryTestTag = "app_lock_reenable_confirm_btn",
                    onPrimaryClick = {
                        showReusePinSheet = false
                        onSetAppLockEnabled(true)
                        snackbar.show("App lock turned on", VanijyaSnackbarType.SUCCESS)
                    },
                    secondaryLabel = "Cancel",
                    secondaryTestTag = "app_lock_reenable_cancel_btn",
                    onSecondaryClick = { showReusePinSheet = false }
                )
            }
        ) {
            Text(
                text = "Vanijya will ask for your existing 6-digit PIN or fingerprint when opening the app. You can change your PIN afterwards anytime.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }

    if (showChangePinDialog) {
        var currentPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePinDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Change 6-Digit PIN", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { currentPin = it.filter(Char::isDigit).take(6); errorMsg = null },
                        label = { Text("Current 6-Digit PIN") },
                        singleLine = true,
                        colors = fieldColors,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter(Char::isDigit).take(6); errorMsg = null },
                        label = { Text("New 6-Digit PIN") },
                        singleLine = true,
                        colors = fieldColors,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { confirmPin = it.filter(Char::isDigit).take(6); errorMsg = null },
                        label = { Text("Confirm New 6-Digit PIN") },
                        singleLine = true,
                        colors = fieldColors,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg!!, color = CoralError, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPin.length != 6 || newPin != confirmPin) {
                            errorMsg = "New PIN must be 6 digits and match confirmation"
                        } else {
                            onChangePin(currentPin, newPin) { ok, msg ->
                                if (ok) {
                                    showChangePinDialog = false
                                    snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                                } else {
                                    errorMsg = msg
                                }
                            }
                        }
                    }
                ) {
                    Text("Update PIN", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangePinDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
fun PrivacySubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    onBack: () -> Unit,
    onUpdateHideAmounts: (Boolean) -> Unit,
    onUpdateBlockScreenshots: (Boolean) -> Unit,
    onUpdateHideWidgetsOnLock: (Boolean) -> Unit = {}
) {
    val snackbar = rememberVanijyaSnackbarController()

    SettingsSubScreenScaffold(
        title = "Privacy",
        subtitle = if (prefs.hideAmounts) "Amounts masked" else "Display & screen protection",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_privacy"
    ) {
        item {
            SettingsGroupCard(sectionTitle = "Screen Privacy") {
                SettingsSwitchRow(
                    title = "Hide amounts (Privacy Mode)",
                    helperText = "Masks ₹ figures on dashboard & widgets as ₹ ••••••",
                    icon = Icons.Default.VisibilityOff,
                    checked = prefs.hideAmounts,
                    highlighted = highlightedKey == "privacy_hide_amounts",
                    testTag = "switch_hide_amounts",
                    onCheckedChange = { enabled ->
                        onUpdateHideAmounts(enabled)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Block screenshots",
                    helperText = "Prevents screenshots, screen recording & recents thumbnail preview",
                    icon = Icons.Default.Security,
                    checked = prefs.blockScreenshots,
                    testTag = "switch_block_screenshots",
                    onCheckedChange = { enabled ->
                        onUpdateBlockScreenshots(enabled)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Hide widgets on lock",
                    helperText = if (prefs.appLockEnabled) {
                        "Replaces today's sales and cash figures on home-screen widgets with \"Locked\" whenever the app is locked"
                    } else {
                        "Turn on App lock to change these"
                    },
                    icon = Icons.Default.Shield,
                    checked = prefs.hideWidgetsOnLock,
                    enabled = prefs.appLockEnabled,
                    highlighted = highlightedKey == "privacy_hide_widgets_on_lock",
                    testTag = "settings_toggle_hide_widgets_on_lock",
                    onCheckedChange = { enabled ->
                        onUpdateHideWidgetsOnLock(enabled)
                        snackbar.show("Saved", VanijyaSnackbarType.SUCCESS)
                    }
                )
            }
        }
    }
}

// ============================================================================
// DATA: BACKUP & RESTORE (+ RECONCILIATION SELF-CHECK), RESET APP
// ============================================================================

@Composable
fun BackupRestoreSubScreen(
    prefs: AppPreferencesState,
    activeCompany: CompanyEntity?,
    reconciliationProps: SettingsReconciliationProps,
    showBackButton: Boolean,
    listState: LazyListState,
    highlightedKey: String?,
    expandedSections: MutableMap<String, Boolean>,
    onBack: () -> Unit,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val fieldColors = vanijyaTextFieldColors()
    val snackbar = rememberVanijyaSnackbarController()

    var reconciliationFeedback by rememberSaveable { mutableStateOf<String?>(null) }
    var showAllReconciliationRows by rememberSaveable { mutableStateOf(false) }

    val recReport = reconciliationProps.report

    LaunchedEffect(highlightedKey) {
        if (highlightedKey == "reconciliation_check") {
            expandedSections["data_reconciliation"] = true
        }
    }

    SettingsSubScreenScaffold(
        title = "Backup and Restore",
        subtitle = "Encrypted .vbk archive & ledger reconciliation",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        snackbarHostState = snackbar.hostState,
        screenTestTag = "settings_sub_backup_restore"
    ) {
        item {
            BackupRestorePrimaryCardAndHistory(
                businessName = activeCompany?.businessName ?: "Business",
                biometricEnabled = prefs.biometricEnabled,
                props = reconciliationProps.step8AProps,
                snackbar = snackbar,
                expandedSections = expandedSections,
                onVerifyPin = onVerifyPin
            )
        }

        item {
            CollapsibleSection(
                sectionKey = "data_reconciliation",
                title = "Reconciliation Self-Check",
                subtitle = when {
                    recReport == null -> "Verify party balances & stock ledger integrity"
                    recReport.isAllOk -> "All accounts & stock items reconciled"
                    else -> "${recReport.totalMismatchCount} mismatch(es) found"
                },
                defaultExpanded = recReport != null && !recReport.isAllOk,
                expandedStateMap = expandedSections,
                testTag = "settings_reconciliation_card"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Checks party balances against ledger entries and item stock against stock ledger movements.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (recReport != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusChip(status = if (recReport.isAllOk) "OK" else "Mismatch")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VanijyaButton(
                        text = if (recReport == null) "Run Self-Check" else "Re-Check Now",
                        icon = Icons.Default.FactCheck,
                        containerColor = EmeraldPrimary,
                        onClick = {
                            reconciliationFeedback = null
                            reconciliationProps.onRunCheck()
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "settings_run_reconciliation_btn"
                    )
                    if (recReport != null && !recReport.isAllOk) {
                        VanijyaButton(
                            text = "Fix All (${recReport.totalMismatchCount})",
                            icon = Icons.Default.Build,
                            containerColor = CoralError,
                            onClick = {
                                reconciliationProps.onFixMismatches(null, null) { fixedParties, fixedItems ->
                                    reconciliationFeedback =
                                        "✓ Fixed $fixedParties party and $fixedItems stock mismatches (recorded in Audit Log)"
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "settings_fix_all_reconciliation_btn"
                        )
                    }
                }

                if (!reconciliationFeedback.isNullOrBlank()) {
                    Text(
                        text = reconciliationFeedback!!,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldPrimary,
                        modifier = Modifier.testTag("settings_reconciliation_feedback")
                    )
                }

                if (recReport != null) {
                    Text(
                        text = "Checked ${recReport.partyRows.size} parties (${recReport.partyMismatchCount} mismatch) • " +
                            "${recReport.stockRows.size} stock items (${recReport.stockMismatchCount} mismatch)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val partyRowsToShow = if (showAllReconciliationRows) {
                        recReport.partyRows.take(20)
                    } else {
                        recReport.partyRows.filter { !it.isOk }
                    }
                    val stockRowsToShow = if (showAllReconciliationRows) {
                        recReport.stockRows.take(20)
                    } else {
                        recReport.stockRows.filter { !it.isOk }
                    }

                    if (partyRowsToShow.isNotEmpty()) {
                        Text(
                            text = "Party Balance Checks",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        partyRowsToShow.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.partyName,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Stored ${Money(row.storedBalancePaise).formatIndian(masked = prefs.hideAmounts)} • " +
                                            "Ledger ${Money(row.ledgerSumPaise).formatIndian(masked = prefs.hideAmounts)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusChip(status = if (row.isOk) "OK" else "Mismatch")
                                if (!row.isOk) {
                                    TextButton(
                                        onClick = {
                                            reconciliationProps.onFixMismatches(setOf(row.partyId), emptySet()) { p, _ ->
                                                reconciliationFeedback = "✓ Fixed balance for ${row.partyName} ($p updated, logged to Audit Log)"
                                            }
                                        },
                                        modifier = Modifier.testTag("fix_party_${row.partyId}")
                                    ) {
                                        Text("Fix", color = CoralError, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (stockRowsToShow.isNotEmpty()) {
                        Text(
                            text = "Item Stock Checks",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        stockRowsToShow.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.itemName,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Stored ${row.storedQty} ${row.unit} • Ledger ${row.ledgerSumQty} ${row.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                StatusChip(status = if (row.isOk) "OK" else "Mismatch")
                                if (!row.isOk) {
                                    TextButton(
                                        onClick = {
                                            reconciliationProps.onFixMismatches(emptySet(), setOf(row.itemId)) { _, i ->
                                                reconciliationFeedback = "✓ Fixed stock for ${row.itemName} ($i updated, logged to Audit Log)"
                                            }
                                        },
                                        modifier = Modifier.testTag("fix_item_${row.itemId}")
                                    ) {
                                        Text("Fix", color = CoralError, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = { showAllReconciliationRows = !showAllReconciliationRows },
                        modifier = Modifier.testTag("settings_toggle_all_reconciliation_rows")
                    ) {
                        Text(
                            text = if (showAllReconciliationRows) "Show Mismatches Only" else "Inspect All Checked Accounts & Items",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ResetAppSubScreen(
    prefs: AppPreferencesState,
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit,
    onVerifyPinAndResetApp: (String, (Boolean) -> Unit) -> Unit,
    onBiometricResetApp: () -> Unit,
    onOpenBackupRestore: () -> Unit = {}
) {
    val context = LocalContext.current
    val fieldColors = vanijyaTextFieldColors()
    var showResetConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showResetPinDialog by rememberSaveable { mutableStateOf(false) }
    var confirmedIrreversible by rememberSaveable { mutableStateOf(false) }

    SettingsSubScreenScaffold(
        title = "Reset app",
        subtitle = "Permanent local data wipe",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        screenTestTag = "settings_sub_reset_app"
    ) {
        item {
            SettingsGroupCard(
                sectionTitle = "Recommended First Step",
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "Backups are never uploaded to any cloud. Before resetting this device, export a verified .vbk backup so you can restore later if needed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                VanijyaButton(
                    text = "Back up before resetting",
                    icon = Icons.Default.Backup,
                    isOutlined = true,
                    onClick = onOpenBackupRestore,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "reset_backup_first_btn"
                )
            }
        }

        item {
            SettingsGroupCard(
                sectionTitle = "Danger Zone",
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "Factory reset permanently deletes all local companies, invoices, purchases, stock ledgers, staff records, and preferences on this device. This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { confirmedIrreversible = !confirmedIrreversible }
                        .testTag("reset_confirm_checkbox_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = confirmedIrreversible,
                        onCheckedChange = { confirmedIrreversible = it },
                        modifier = Modifier.testTag("reset_confirm_checkbox")
                    )
                    Text(
                        text = "I understand all local business data will be permanently deleted",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(12.dp))
                VanijyaButton(
                    text = stringResource(R.string.settings_reset_app),
                    icon = Icons.Default.DeleteForever,
                    containerColor = MaterialTheme.colorScheme.error,
                    enabled = confirmedIrreversible,
                    onClick = { showResetConfirmDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "reset_app_button"
                )
            }
        }
    }

    if (showResetConfirmDialog) {
        var typedText by remember { mutableStateOf("") }
        val typedMatches = typedText.trim().equals("RESET", ignoreCase = true)
        GlassSheet(
            onDismissRequest = { showResetConfirmDialog = false },
            modifier = Modifier.testTag("reset_app_confirm_sheet"),
            title = "Type RESET to wipe app",
            subtitle = "This permanently removes all local data on this device",
            bottomBar = {
                if (!prefs.appLockEnabled) {
                    SheetBottomActionBar(
                        primaryLabel = "Wipe & Reset",
                        primaryEnabled = typedMatches,
                        primaryTestTag = "reset_app_typed_confirm_btn",
                        onPrimaryClick = {
                            showResetConfirmDialog = false
                            onBiometricResetApp()
                        },
                        secondaryLabel = "Cancel",
                        secondaryTestTag = "reset_app_confirm_cancel_btn",
                        onSecondaryClick = { showResetConfirmDialog = false }
                    )
                } else {
                    SheetBottomActionBar(
                        primaryLabel = "Proceed to Verify",
                        primaryEnabled = typedMatches,
                        primaryTestTag = "reset_confirm_proceed_btn",
                        onPrimaryClick = {
                            showResetConfirmDialog = false
                            val activity = context as? FragmentActivity
                            if (activity != null && prefs.biometricEnabled) {
                                BiometricAuthHelper.promptBiometric(
                                    activity = activity,
                                    title = "Confirm Reset",
                                    subtitle = "Authenticate to wipe local data",
                                    onSuccess = onBiometricResetApp,
                                    onUsePinFallback = { showResetPinDialog = true }
                                )
                            } else {
                                showResetPinDialog = true
                            }
                        },
                        secondaryLabel = "Cancel",
                        secondaryTestTag = "reset_app_confirm_cancel_btn",
                        onSecondaryClick = { showResetConfirmDialog = false }
                    )
                }
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (prefs.appLockEnabled) {
                        "This will permanently wipe all local companies, users, settings, keys, and ledgers on this device. Type RESET below, then verify your PIN or biometric:"
                    } else {
                        "App lock is currently off. This will permanently wipe all local companies, users, settings, keys, and ledgers. Type RESET below to confirm:"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = typedText,
                    onValueChange = { typedText = it },
                    label = { Text("Type RESET") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_app_typed_confirm_input")
                )
            }
        }
    }

    if (showResetPinDialog) {
        var pin by remember { mutableStateOf("") }
        var error by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showResetPinDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text("Verify 6-Digit PIN to Reset", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter your 6-digit PIN to wipe all local data and return to Onboarding:",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            pin = it.filter(Char::isDigit).take(6)
                            error = false
                        },
                        label = { Text("6-Digit PIN") },
                        singleLine = true,
                        isError = error,
                        colors = fieldColors,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    if (error) {
                        Text("Incorrect PIN", color = CoralError, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onVerifyPinAndResetApp(pin) { ok ->
                            if (ok) showResetPinDialog = false else error = true
                        }
                    }
                ) {
                    Text("Wipe & Reset", color = CoralError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetPinDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

// ============================================================================
// ABOUT
// ============================================================================

@Composable
fun AboutSubScreen(
    showBackButton: Boolean,
    listState: LazyListState,
    onBack: () -> Unit
) {
    SettingsSubScreenScaffold(
        title = "About",
        subtitle = "Vanijya v${BuildConfig.VERSION_NAME}",
        showBackButton = showBackButton,
        onBack = onBack,
        listState = listState,
        screenTestTag = "settings_sub_about"
    ) {
        item {
            SettingsGroupCard(
                sectionTitle = "Offline Privacy & Security",
                contentPadding = PaddingValues(16.dp)
            ) {
                Surface(
                    color = EmeraldPrimary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Works Fully Offline",
                            tint = EmeraldPrimary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_works_offline),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldPrimary
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.settings_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Backups are created only on your device and are never uploaded by Vanijya. You are responsible for keeping copies of your .vbk backup files safe and remembering your backup password.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("about_backup_responsibility_note")
                )
            }
        }

        item {
            SettingsGroupCard(sectionTitle = "Technical Details") {
                SettingsRow(
                    title = "Data protection",
                    summary = "256-bit on-device encryption",
                    showChevron = false
                )
                SettingsRowDivider()
                SettingsRow(
                    title = "Offline guarantee",
                    summary = "Works completely offline with no internet access",
                    showChevron = false
                )
            }
        }
    }
}

internal fun themeModeDisplayName(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "System"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
    ThemeMode.AMOLED -> "AMOLED"
}
