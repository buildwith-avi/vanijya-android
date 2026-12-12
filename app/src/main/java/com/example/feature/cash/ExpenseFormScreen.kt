package com.example.feature.cash

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.BankAccountEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.PartyEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TdsSectionEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.LocalVanijyaSnackbar
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaAddButton
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.ExpenseGstCalculator
import com.example.core.model.Money
import com.example.core.model.Step5BConstants
import com.example.core.model.Step7B2Constants
import com.example.core.model.TaxLawVersionResolver
import com.example.core.model.TdsTcsCalculator
import com.example.feature.tax.TdsSuggestionBanner
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.util.UUID

/**
 * Full-screen Expense creation/editing form with pinned BottomActionBar Save.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormScreen(
    companyId: String,
    companyStateCode: String,
    existingExpense: ExpenseEntity? = null,
    categories: List<ExpenseCategoryEntity>,
    bankAccounts: List<BankAccountEntity>,
    parties: List<PartyEntity>,
    decimals: Int = 2,
    onSaveExpense: (ExpenseEntity) -> Unit,
    onSaveCategory: (ExpenseCategoryEntity) -> Unit,
    onDismiss: () -> Unit,
    tdsSections: List<TdsSectionEntity> = emptyList(),
    existingTdsEntries: List<TdsEntryEntity> = emptyList(),
    onRecordSuggestedTds: ((TdsEntryEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    val snackbar = LocalVanijyaSnackbar.current

    BackHandler(onBack = onDismiss)

    val activeCategories = remember(categories) {
        val list = categories.filter { !it.isDeleted && it.isActive }.sortedBy { it.sortOrder }
        list.ifEmpty { Step5BConstants.buildDefaultCategoryEntities(companyId.ifBlank { "default" }) }
    }
    val activeBanks = remember(bankAccounts) {
        bankAccounts.filter { !it.isDeleted && it.isActive }
    }
    val activeVendors = remember(parties) {
        parties.filter { !it.isDeleted }
    }

    var expenseDateMs by rememberSaveable {
        mutableLongStateOf(existingExpense?.expenseDate ?: System.currentTimeMillis())
    }
    var selectedCategoryId by rememberSaveable {
        mutableStateOf(
            existingExpense?.categoryId?.takeIf { it.isNotBlank() }
                ?: activeCategories.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedCategoryName by rememberSaveable {
        mutableStateOf(
            existingExpense?.categoryName?.takeIf { it.isNotBlank() }
                ?: activeCategories.firstOrNull()?.name ?: "Miscellaneous"
        )
    }
    var amountText by rememberSaveable {
        mutableStateOf(
            existingExpense?.amountPaise?.takeIf { it > 0L }?.let { paise ->
                if (paise % 100L == 0L) (paise / 100L).toString()
                else "${paise / 100L}.${(paise % 100L).toString().padStart(2, '0')}"
            } ?: ""
        )
    }
    var paymentMode by rememberSaveable {
        mutableStateOf(existingExpense?.paymentMode?.ifBlank { "CASH" } ?: "CASH")
    }
    var selectedBankId by rememberSaveable {
        mutableStateOf(
            existingExpense?.bankAccountId?.takeIf { it.isNotBlank() }
                ?: activeBanks.firstOrNull { it.isDefault }?.id
                ?: activeBanks.firstOrNull()?.id.orEmpty()
        )
    }
    var vendorPartyId by rememberSaveable { mutableStateOf(existingExpense?.vendorPartyId.orEmpty()) }
    var vendorName by rememberSaveable { mutableStateOf(existingExpense?.vendorName.orEmpty()) }
    var vendorGstin by rememberSaveable { mutableStateOf(existingExpense?.vendorGstin.orEmpty()) }
    var isGstEnabled by rememberSaveable { mutableStateOf(existingExpense?.isGstEnabled ?: false) }
    var gstRateBps by rememberSaveable { mutableIntStateOf(existingExpense?.gstRateBps?.takeIf { it > 0 } ?: 1800) }
    var itcEligible by rememberSaveable { mutableStateOf(existingExpense?.itcEligible ?: false) }
    var billNumber by rememberSaveable { mutableStateOf(existingExpense?.billNumber.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(existingExpense?.note.orEmpty()) }
    var receiptPhotoUri by rememberSaveable { mutableStateOf(existingExpense?.receiptPhotoUri.orEmpty()) }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showCategoryPicker by rememberSaveable { mutableStateOf(false) }
    var showAddCategorySheet by rememberSaveable { mutableStateOf(false) }
    var showVendorPicker by rememberSaveable { mutableStateOf(false) }
    var showBankPicker by rememberSaveable { mutableStateOf(false) }
    var dismissedTdsSuggestionKey by rememberSaveable { mutableStateOf("") }

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = ExpenseCategoryUiHelper.saveCompressedReceiptPhoto(context, uri)
            if (savedPath != null) {
                receiptPhotoUri = savedPath
                snackbar?.show("Receipt photo attached", VanijyaSnackbarType.SUCCESS)
            } else {
                snackbar?.show("Could not save receipt photo", VanijyaSnackbarType.ERROR)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            val savedPath = ExpenseCategoryUiHelper.saveCompressedReceiptPhoto(context, Uri.fromFile(file))
            file.delete()
            if (savedPath != null) {
                receiptPhotoUri = savedPath
                snackbar?.show("Receipt captured and compressed", VanijyaSnackbarType.SUCCESS)
            }
        }
        pendingCameraFile = null
    }

    val amountPaise = remember(amountText) { CashBankUiUtils.parseRupeesToPaise(amountText) }
    val gstSplit = remember(amountPaise, isGstEnabled, gstRateBps, companyStateCode, vendorGstin) {
        ExpenseGstCalculator.computeFromTotalInclusive(
            totalAmountPaise = amountPaise,
            isGstEnabled = isGstEnabled,
            gstRateBps = gstRateBps,
            companyStateCode = companyStateCode,
            vendorGstin = vendorGstin
        )
    }
    val selectedBank = remember(activeBanks, selectedBankId) {
        activeBanks.firstOrNull { it.id == selectedBankId } ?: activeBanks.firstOrNull()
    }
    val selectedCategoryObj = remember(activeCategories, selectedCategoryId, selectedCategoryName) {
        activeCategories.firstOrNull { it.id == selectedCategoryId }
            ?: activeCategories.firstOrNull { it.name.equals(selectedCategoryName, ignoreCase = true) }
    }
    val receiptBitmap = remember(receiptPhotoUri) {
        ExpenseCategoryUiHelper.decodeReceiptThumbnail(receiptPhotoUri, maxSizePx = 300)
    }

    val canSave = amountPaise > 0L && selectedCategoryName.isNotBlank() &&
        (paymentMode == "CASH" || activeBanks.isEmpty() || selectedBank != null)

    val triggerSave: () -> Unit = {
        if (amountPaise <= 0L) {
            snackbar?.show("Enter a valid expense amount", VanijyaSnackbarType.WARNING)
        } else {
            val now = System.currentTimeMillis()
            val isCash = paymentMode == "CASH"
            val chosenBank = if (isCash) null else selectedBank
            val entity = ExpenseEntity(
                id = existingExpense?.id ?: "exp_${UUID.randomUUID().toString().take(12)}",
                companyId = companyId,
                expenseNumber = existingExpense?.expenseNumber?.ifBlank { "EXP-${(now % 100000L).toString().padStart(5, '0')}" }
                    ?: "EXP-${(now % 100000L).toString().padStart(5, '0')}",
                expenseDate = expenseDateMs,
                categoryId = selectedCategoryObj?.id ?: selectedCategoryId,
                categoryName = selectedCategoryObj?.name ?: selectedCategoryName,
                amountPaise = amountPaise,
                taxablePaise = gstSplit.taxablePaise,
                isGstEnabled = isGstEnabled,
                gstRateBps = if (isGstEnabled) gstRateBps else 0,
                cgstPaise = gstSplit.cgstPaise,
                sgstPaise = gstSplit.sgstPaise,
                igstPaise = gstSplit.igstPaise,
                gstTotalPaise = gstSplit.gstTotalPaise,
                itcEligible = isGstEnabled && itcEligible,
                vendorPartyId = vendorPartyId,
                vendorName = vendorName.trim(),
                vendorGstin = vendorGstin.trim().uppercase(),
                paymentMode = paymentMode,
                bankAccountId = chosenBank?.id.orEmpty(),
                bankAccountName = chosenBank?.accountName.orEmpty(),
                billNumber = billNumber.trim(),
                note = note.trim(),
                receiptPhotoUri = receiptPhotoUri,
                sourceType = existingExpense?.sourceType ?: Step5BConstants.SOURCE_MANUAL,
                sourceId = existingExpense?.sourceId.orEmpty(),
                cashEntryId = existingExpense?.cashEntryId.orEmpty(),
                bankEntryId = existingExpense?.bankEntryId.orEmpty(),
                createdAt = existingExpense?.createdAt ?: now,
                updatedAt = now,
                isDeleted = false
            )
            onSaveExpense(entity)
            snackbar?.show(
                if (existingExpense == null) "Expense saved and posted to ledger" else "Expense updated",
                VanijyaSnackbarType.SUCCESS
            )
            onDismiss()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .testTag("expense_form_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (existingExpense == null) "Record Expense" else "Edit Expense",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Posts expense, GST tax lines & cash/bank entry together",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        bottomBar = {
            BottomActionBar(testTag = "expense_form_bottom_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VanijyaButton(
                        text = "Cancel",
                        onClick = onDismiss,
                        isOutlined = true,
                        modifier = Modifier.weight(1f),
                        testTag = "expense_cancel_btn"
                    )
                    VanijyaButton(
                        text = if (existingExpense == null) "Save Expense" else "Update Expense",
                        onClick = triggerSave,
                        enabled = canSave,
                        icon = Icons.Default.Check,
                        containerColor = EmeraldPrimary,
                        modifier = Modifier.weight(1.6f),
                        testTag = "expense_save_btn"
                    )
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        glass.backgroundGradientStart,
                        glass.backgroundGradientMid,
                        glass.backgroundGradientEnd
                    )
                )
            )
            .testTag("expense_form_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Primary Voucher Details (Date, Category, Amount)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Expense Details",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Date Selector
                        Surface(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(14.dp),
                            color = glass.pillFill,
                            border = BorderStroke(1.dp, glass.borderGradientStart),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("expense_date_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "Expense date",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Date",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = CashBankUiUtils.formatDateShort(expenseDateMs),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Category Selector
                        val catColor = ExpenseCategoryUiHelper.colorForHex(selectedCategoryObj?.colorHex ?: "#5B3FD9")
                        Surface(
                            onClick = { showCategoryPicker = true },
                            shape = RoundedCornerShape(14.dp),
                            color = glass.pillFill,
                            border = BorderStroke(1.dp, glass.borderGradientStart),
                            modifier = Modifier
                                .weight(1.3f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("expense_category_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(catColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = ExpenseCategoryUiHelper.iconForKey(selectedCategoryObj?.iconKey ?: "RECEIPT"),
                                        contentDescription = selectedCategoryName,
                                        tint = catColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Category",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = selectedCategoryName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Choose category",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { next ->
                            if (next.all { it.isDigit() || it == '.' }) amountText = next
                        },
                        label = { Text("Total Expense Amount (₹)") },
                        prefix = { Text("₹ ", fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = vanijyaTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_amount_input")
                    )

                    if (selectedCategoryObj?.isPayrollLinked == true) {
                        StatusChip(
                            text = "Linked with Payroll (Salaries & Wages)",
                            color = EmeraldPrimary
                        )
                    }
                }
            }

            // Optional non-forcing TDS suggestion banner (never blocks saving the expense)
            val expenseFyCode = remember(expenseDateMs) {
                TaxLawVersionResolver.fyCodeForDate(expenseDateMs)
            }
            val selectedVendorObj = remember(activeVendors, vendorPartyId, vendorName) {
                activeVendors.firstOrNull { it.id == vendorPartyId && vendorPartyId.isNotBlank() }
                    ?: activeVendors.firstOrNull { vendorName.isNotBlank() && it.name.equals(vendorName.trim(), ignoreCase = true) }
            }
            val vendorPanForTds = remember(selectedVendorObj, vendorGstin) {
                selectedVendorObj?.pan?.takeIf { it.isNotBlank() }
                    ?: vendorGstin.trim().uppercase().takeIf { it.length >= 12 }?.substring(2, 12).orEmpty()
            }
            val fyCumulativeVendorPaise = remember(existingTdsEntries, expenseFyCode, vendorPartyId, vendorName) {
                if (vendorPartyId.isBlank() && vendorName.isBlank()) 0L
                else existingTdsEntries
                    .filter {
                        !it.isDeleted &&
                            it.fyCode == expenseFyCode &&
                            it.direction == Step7B2Constants.TDS_PAYABLE &&
                            ((vendorPartyId.isNotBlank() && it.partyId == vendorPartyId) ||
                                (vendorName.isNotBlank() && it.partyName.equals(vendorName.trim(), ignoreCase = true)))
                    }
                    .sumOf { it.grossAmountPaise }
            }
            val tdsBasePaise = if (isGstEnabled && gstSplit.taxablePaise > 0L) gstSplit.taxablePaise else amountPaise
            val tdsSuggestion = remember(
                selectedCategoryName,
                note,
                tdsBasePaise,
                fyCumulativeVendorPaise,
                vendorPanForTds,
                vendorName,
                expenseFyCode,
                tdsSections
            ) {
                TdsTcsCalculator.suggestTdsForPurchaseOrExpense(
                    categoryOrDescription = "$selectedCategoryName $note",
                    amountPaise = tdsBasePaise,
                    fyCumulativeToPartyPaise = fyCumulativeVendorPaise,
                    partyPan = vendorPanForTds,
                    partyName = vendorName.ifBlank { "Vendor" },
                    fyCode = expenseFyCode,
                    sections = tdsSections,
                    isGoodsPurchase = false
                )
            }
            val tdsSuggestionKey = "${tdsSuggestion?.sectionCode}|$tdsBasePaise|${vendorName.trim()}"
            if (tdsSuggestion != null && onRecordSuggestedTds != null && dismissedTdsSuggestionKey != tdsSuggestionKey) {
                TdsSuggestionBanner(
                    suggestion = tdsSuggestion,
                    onRecordTds = {
                        val now = System.currentTimeMillis()
                        val entry = TdsEntryEntity(
                            id = "tds_exp_${UUID.randomUUID().toString().take(10)}",
                            companyId = companyId,
                            fyCode = expenseFyCode,
                            direction = Step7B2Constants.TDS_PAYABLE,
                            partyId = vendorPartyId,
                            partyName = vendorName.ifBlank { selectedCategoryName },
                            partyPan = vendorPanForTds,
                            sectionCode = tdsSuggestion.sectionCode,
                            sectionLabel = tdsSuggestion.activeLawSectionLabel,
                            entryDateMs = expenseDateMs,
                            grossAmountPaise = tdsBasePaise,
                            rateBps = tdsSuggestion.appliedRateBps,
                            tdsAmountPaise = tdsSuggestion.suggestedTdsPaise,
                            certificateOrChallanNo = billNumber.trim(),
                            sourceExpenseId = existingExpense?.id.orEmpty(),
                            form26asAisAmountPaise = -1L,
                            status = "PENDING",
                            note = "Suggested on expense ($selectedCategoryName)",
                            createdAt = now,
                            updatedAt = now
                        )
                        onRecordSuggestedTds(entry)
                        dismissedTdsSuggestionKey = tdsSuggestionKey
                        snackbar?.show(
                            "Recorded TDS ${tdsSuggestion.activeLawSectionLabel} (${Money(tdsSuggestion.suggestedTdsPaise).formatIndian()})",
                            VanijyaSnackbarType.SUCCESS
                        )
                    },
                    onDismiss = { dismissedTdsSuggestionKey = tdsSuggestionKey }
                )
            }

            // 2. Payment Mode & Bank Account
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Payment Mode & Account",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Step5BConstants.expensePaymentModes.forEach { mode ->
                            FilterChip(
                                selected = paymentMode == mode,
                                onClick = { paymentMode = mode },
                                label = { Text(mode, maxLines = 1) },
                                colors = vanijyaFilterChipColors(),
                                modifier = Modifier.testTag("expense_mode_${mode.lowercase()}")
                            )
                        }
                    }

                    if (paymentMode != "CASH") {
                        if (activeBanks.isEmpty()) {
                            Text(
                                text = "No bank account added yet. Entry will post to Cash Book unless you add a bank account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CoralError
                            )
                        } else {
                            Surface(
                                onClick = { showBankPicker = true },
                                shape = RoundedCornerShape(14.dp),
                                color = glass.pillFill,
                                border = BorderStroke(1.dp, glass.borderGradientStart),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("expense_bank_account_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Paid From Bank Account",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = selectedBank?.let {
                                                "${it.accountName} (${it.bankName.ifBlank { "Bank" }})"
                                            } ?: "Select bank account",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Select bank account",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. GST & ITC Section
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GST Invoice / Tax Breakdown",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Split taxable value & GST lines for Input Tax Credit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isGstEnabled,
                            onCheckedChange = { enabled ->
                                isGstEnabled = enabled
                                if (!enabled) itcEligible = false
                            },
                            modifier = Modifier.testTag("expense_gst_switch")
                        )
                    }

                    if (isGstEnabled) {
                        val gstRates = listOf(0 to "0%", 500 to "5%", 1200 to "12%", 1800 to "18%", 2800 to "28%", 4000 to "40%")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            gstRates.forEach { (bps, label) ->
                                FilterChip(
                                    selected = gstRateBps == bps,
                                    onClick = { gstRateBps = bps },
                                    label = { Text(label, maxLines = 1) },
                                    colors = vanijyaFilterChipColors(),
                                    modifier = Modifier.testTag("expense_gst_rate_$bps")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ITC Eligible",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Claim GST input tax credit in GSTR-3B & reports",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = itcEligible,
                                onCheckedChange = { itcEligible = it },
                                modifier = Modifier.testTag("expense_itc_switch")
                            )
                        }

                        OutlinedTextField(
                            value = vendorGstin,
                            onValueChange = { vendorGstin = it.uppercase().take(15) },
                            label = { Text("Vendor GSTIN (Optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            colors = vanijyaTextFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("expense_vendor_gstin_input")
                        )

                        if (amountPaise > 0L) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = glass.pillFill,
                                border = BorderStroke(1.dp, glass.borderGradientStart),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("Taxable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            Money(gstSplit.taxablePaise).formatIndian(decimals = decimals),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (gstSplit.isInterState) {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("IGST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                Money(gstSplit.igstPaise).formatIndian(decimals = decimals),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = PurchaseBlue
                                            )
                                        }
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("CGST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                Money(gstSplit.cgstPaise).formatIndian(decimals = decimals),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = PurchaseBlue
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("SGST", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                Money(gstSplit.sgstPaise).formatIndian(decimals = decimals),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = PurchaseBlue
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Vendor, Bill Number & Note
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Vendor & Bill Reference",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (activeVendors.isNotEmpty()) {
                            TextButton(
                                onClick = { showVendorPicker = true },
                                modifier = Modifier.testTag("expense_pick_vendor_btn")
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Choose Party")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = vendorName,
                        onValueChange = {
                            vendorName = it
                            if (it.isBlank()) vendorPartyId = ""
                        },
                        label = { Text("Vendor / Payee Name (Optional)") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_vendor_input")
                    )

                    OutlinedTextField(
                        value = billNumber,
                        onValueChange = { billNumber = it },
                        label = { Text("Vendor Bill / Receipt No. (Optional)") },
                        singleLine = true,
                        colors = vanijyaTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_bill_no_input")
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note / Description") },
                        minLines = 2,
                        maxLines = 4,
                        colors = vanijyaTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_note_input")
                    )
                }
            }

            // 5. Receipt Photo (Camera or Gallery — zero-permission PickVisualMedia)
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Receipt Photo (Stored Offline in Backup)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VanijyaButton(
                            text = "Camera",
                            onClick = {
                                val pair = ExpenseCategoryUiHelper.createCameraReceiptTempUri(context)
                                if (pair != null) {
                                    pendingCameraFile = pair.first
                                    cameraLauncher.launch(pair.second)
                                } else {
                                    snackbar?.show("Camera file provider unavailable", VanijyaSnackbarType.ERROR)
                                }
                            },
                            icon = Icons.Default.CameraAlt,
                            isOutlined = true,
                            modifier = Modifier.weight(1f),
                            testTag = "expense_receipt_camera_btn"
                        )
                        VanijyaButton(
                            text = "Gallery",
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            icon = Icons.Default.PhotoLibrary,
                            isOutlined = true,
                            modifier = Modifier.weight(1f),
                            testTag = "expense_receipt_gallery_btn"
                        )
                    }

                    if (receiptBitmap != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, glass.borderGradientStart, RoundedCornerShape(14.dp))
                        ) {
                            Image(
                                bitmap = receiptBitmap.asImageBitmap(),
                                contentDescription = "Attached expense receipt",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { receiptPhotoUri = "" },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                                    .testTag("expense_remove_receipt_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove receipt",
                                    tint = CoralError,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else if (receiptPhotoUri.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Receipt attached",
                                style = MaterialTheme.typography.bodySmall,
                                color = EmeraldPrimary
                            )
                            TextButton(onClick = { receiptPhotoUri = "" }) {
                                Text("Remove", color = CoralError)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Date Picker Dialog
    if (showDatePicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = expenseDateMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { expenseDateMs = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dpState)
        }
    }

    // Searchable Category Picker Sheet + "Add category"
    if (showCategoryPicker) {
        var catSearch by rememberSaveable { mutableStateOf("") }
        val filteredCats = remember(activeCategories, catSearch) {
            val q = catSearch.trim()
            if (q.isEmpty()) activeCategories
            else activeCategories.filter { it.name.contains(q, ignoreCase = true) }
        }
        GlassSheet(
            onDismissRequest = { showCategoryPicker = false },
            title = "Select Expense Category",
            subtitle = "Search or add a custom category"
        ) {
            OutlinedTextField(
                value = catSearch,
                onValueChange = { catSearch = it },
                placeholder = { Text("Search category...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            VanijyaAddButton(
                text = "Add category",
                onClick = {
                    showCategoryPicker = false
                    showAddCategorySheet = true
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "expense_form_add_category_btn"
            )
            filteredCats.forEach { cat ->
                val color = ExpenseCategoryUiHelper.colorForHex(cat.colorHex)
                val isSelected = cat.id == selectedCategoryId || cat.name.equals(selectedCategoryName, ignoreCase = true)
                Surface(
                    onClick = {
                        selectedCategoryId = cat.id
                        selectedCategoryName = cat.name
                        showCategoryPicker = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) color.copy(alpha = 0.14f) else glass.pillFill,
                    border = BorderStroke(1.dp, if (isSelected) color else glass.borderGradientStart),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = ExpenseCategoryUiHelper.iconForKey(cat.iconKey),
                                contentDescription = cat.name,
                                tint = color,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (cat.isPayrollLinked) {
                            StatusChip(text = "Payroll", color = EmeraldPrimary)
                        }
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = color)
                        }
                    }
                }
            }
        }
    }

    // Inline Add Category Sheet
    if (showAddCategorySheet) {
        ExpenseCategoryEditorSheet(
            companyId = companyId,
            existing = null,
            nextSortOrder = activeCategories.size,
            onSave = { newCat ->
                onSaveCategory(newCat)
                selectedCategoryId = newCat.id
                selectedCategoryName = newCat.name
                showAddCategorySheet = false
                snackbar?.show("Category \"${newCat.name}\" added", VanijyaSnackbarType.SUCCESS)
            },
            onDismiss = { showAddCategorySheet = false }
        )
    }

    // Vendor Party Picker Sheet
    if (showVendorPicker) {
        var partyQuery by rememberSaveable { mutableStateOf("") }
        val filteredParties = remember(activeVendors, partyQuery) {
            val q = partyQuery.trim()
            if (q.isEmpty()) activeVendors
            else activeVendors.filter {
                it.name.contains(q, ignoreCase = true) || it.phone.contains(q, ignoreCase = true)
            }
        }
        GlassSheet(
            onDismissRequest = { showVendorPicker = false },
            title = "Select Vendor Party"
        ) {
            OutlinedTextField(
                value = partyQuery,
                onValueChange = { partyQuery = it },
                placeholder = { Text("Search party...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            filteredParties.take(30).forEach { party ->
                Surface(
                    onClick = {
                        vendorPartyId = party.id
                        vendorName = party.name
                        if (party.gstin.isNotBlank()) vendorGstin = party.gstin
                        showVendorPicker = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = glass.pillFill,
                    border = BorderStroke(1.dp, glass.borderGradientStart),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(
                            text = party.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            party.phone.takeIf { it.isNotBlank() },
                            party.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    // Bank Account Picker Sheet
    if (showBankPicker) {
        GlassSheet(
            onDismissRequest = { showBankPicker = false },
            title = "Select Bank Account"
        ) {
            activeBanks.forEach { bank ->
                val isSelected = bank.id == selectedBank?.id
                Surface(
                    onClick = {
                        selectedBankId = bank.id
                        showBankPicker = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else glass.pillFill,
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else glass.borderGradientStart),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bank.accountName,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${bank.bankName.ifBlank { "Bank" }} • ${bank.accountNumber.takeLast(4).takeIf { it.isNotBlank() }?.let { "••••$it" } ?: "Active"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
