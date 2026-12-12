package com.example.feature.staff

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.database.EmployeeDocumentEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.SalaryStructureEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Money
import com.example.core.model.SalaryComponentLine
import com.example.core.model.SalaryComponentMode
import com.example.core.model.SalaryStructureCalculator
import com.example.core.model.StaffValidators
import com.example.core.model.Step6AConstants
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.util.Locale
import java.util.UUID

private data class EditableSalaryRow(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mode: SalaryComponentMode = SalaryComponentMode.FIXED,
    val valueText: String = ""
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmployeeFormScreen(
    companyId: String,
    existingEmployee: EmployeeEntity?,
    existingSalaryStructure: SalaryStructureEntity?,
    existingDocuments: List<EmployeeDocumentEntity>,
    allEmployees: List<EmployeeEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onBack: () -> Unit,
    onSave: (EmployeeEntity, SalaryStructureEntity, List<EmployeeDocumentEntity>) -> Unit
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    BackHandler(onBack = onBack)

    val isEdit = existingEmployee != null
    val employeeId = remember(existingEmployee) { existingEmployee?.id ?: UUID.randomUUID().toString() }

    // Collapsible sections (Personal & Job open by default so form stays short and scannable)
    var personalExpanded by rememberSaveable { mutableStateOf(true) }
    var jobExpanded by rememberSaveable { mutableStateOf(true) }
    var salaryExpanded by rememberSaveable { mutableStateOf(true) }
    var bankExpanded by rememberSaveable { mutableStateOf(false) }
    var docsExpanded by rememberSaveable { mutableStateOf(false) }
    var notesExpanded by rememberSaveable { mutableStateOf(false) }

    // Personal
    var fullName by rememberSaveable { mutableStateOf(existingEmployee?.fullName.orEmpty()) }
    var photoUri by rememberSaveable { mutableStateOf(existingEmployee?.photoUri.orEmpty()) }
    var phone by rememberSaveable { mutableStateOf(existingEmployee?.phone.orEmpty()) }
    var email by rememberSaveable { mutableStateOf(existingEmployee?.email.orEmpty()) }
    var address by rememberSaveable { mutableStateOf(existingEmployee?.address.orEmpty()) }
    var dobText by rememberSaveable {
        mutableStateOf(
            if ((existingEmployee?.dobMs ?: 0L) > 0L) Step6AConstants.formatDateKey(Step6AConstants.toDateKey(existingEmployee!!.dobMs), "dd/MM/yyyy") else ""
        )
    }
    var gender by rememberSaveable { mutableStateOf(existingEmployee?.gender.orEmpty()) }
    var emergencyName by rememberSaveable { mutableStateOf(existingEmployee?.emergencyContactName.orEmpty()) }
    var emergencyPhone by rememberSaveable { mutableStateOf(existingEmployee?.emergencyContactPhone.orEmpty()) }

    // Job
    var employeeCode by rememberSaveable {
        mutableStateOf(existingEmployee?.employeeCode ?: Step6AConstants.nextEmployeeCode(allEmployees))
    }
    var department by rememberSaveable { mutableStateOf(existingEmployee?.department ?: "General") }
    var role by rememberSaveable { mutableStateOf(existingEmployee?.role.orEmpty()) }
    var joiningDateMs by rememberSaveable { mutableStateOf(existingEmployee?.joiningDateMs ?: System.currentTimeMillis()) }
    var probationMonthsText by rememberSaveable { mutableStateOf(if ((existingEmployee?.probationEndMs ?: 0L) > 0L) "3" else "") }
    var shiftTiming by rememberSaveable { mutableStateOf(existingEmployee?.shiftTiming ?: "09:30 AM - 06:30 PM") }
    var weeklyOffSet by remember {
        mutableStateOf(
            (existingEmployee?.weeklyOffDaysCsv ?: "SUN")
                .split(",")
                .map { it.trim().uppercase(Locale.US) }
                .filter { it.isNotBlank() }
                .toSet()
        )
    }
    var status by rememberSaveable { mutableStateOf(existingEmployee?.status ?: Step6AConstants.STATUS_ACTIVE) }

    // Salary
    var salaryType by rememberSaveable { mutableStateOf(existingSalaryStructure?.salaryType ?: existingEmployee?.salaryType ?: Step6AConstants.SALARY_MONTHLY) }
    var basicPayText by rememberSaveable {
        val paise = existingSalaryStructure?.basicPayPaise ?: existingEmployee?.basicPayPaise ?: 0L
        mutableStateOf(if (paise > 0L) (paise / 100L).toString() else "")
    }
    var effectiveFromMs by rememberSaveable {
        mutableStateOf(if (isEdit) System.currentTimeMillis() else joiningDateMs)
    }

    val allowanceRows = remember(existingSalaryStructure) {
        val parsed = existingSalaryStructure?.let { SalaryStructureCalculator.parseLines(it.allowancesJson) }.orEmpty()
        mutableStateListOf<EditableSalaryRow>().apply {
            parsed.forEach { line ->
                val txt = when (line.mode) {
                    SalaryComponentMode.FIXED -> if (line.amountPaise > 0L) (line.amountPaise / 100L).toString() else ""
                    SalaryComponentMode.PERCENT -> if (line.percentBps > 0) (line.percentBps / 100.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } else ""
                }
                add(EditableSalaryRow(name = line.name, mode = line.mode, valueText = txt))
            }
        }
    }

    val deductionRows = remember(existingSalaryStructure) {
        val parsed = existingSalaryStructure?.let { SalaryStructureCalculator.parseLines(it.deductionsJson) }.orEmpty()
        mutableStateListOf<EditableSalaryRow>().apply {
            parsed.forEach { line ->
                val txt = when (line.mode) {
                    SalaryComponentMode.FIXED -> if (line.amountPaise > 0L) (line.amountPaise / 100L).toString() else ""
                    SalaryComponentMode.PERCENT -> if (line.percentBps > 0) (line.percentBps / 100.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } else ""
                }
                add(EditableSalaryRow(name = line.name, mode = line.mode, valueText = txt))
            }
        }
    }
    var advancedPayExpanded by rememberSaveable { mutableStateOf(false) }
    var showClearPayComponentsDialog by rememberSaveable { mutableStateOf(false) }

    // Bank & Payment
    var bankName by rememberSaveable { mutableStateOf(existingEmployee?.bankName.orEmpty()) }
    var bankAccountNo by rememberSaveable { mutableStateOf(existingEmployee?.bankAccountNo.orEmpty()) }
    var bankIfsc by rememberSaveable { mutableStateOf(existingEmployee?.bankIfsc.orEmpty()) }
    var upiId by rememberSaveable { mutableStateOf(existingEmployee?.upiId.orEmpty()) }
    var defaultPaymentMode by rememberSaveable { mutableStateOf(existingEmployee?.defaultPaymentMode ?: "BANK") }

    // Documents & Notes
    var panNumber by rememberSaveable { mutableStateOf(existingEmployee?.panNumber.orEmpty()) }
    var aadhaarNumber by rememberSaveable { mutableStateOf(existingEmployee?.aadhaarNumber.orEmpty()) }
    val attachedDocs = remember(existingDocuments) {
        mutableStateListOf<EmployeeDocumentEntity>().apply { addAll(existingDocuments) }
    }
    var notes by rememberSaveable { mutableStateOf(existingEmployee?.notes.orEmpty()) }

    // Validation messages
    var validationError by remember { mutableStateOf<String?>(null) }

    // Camera & Photo Picker (zero-permission gallery via PickVisualMedia, runtime CAMERA for camera capture)
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            StaffSandboxFileHelper.saveCompressedPhotoFromUri(context, uri)?.let { savedPath ->
                photoUri = savedPath
            }
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) {
            pendingCameraFile?.let { file ->
                StaffSandboxFileHelper.compressExistingCameraFile(file)?.let { path ->
                    photoUri = path
                }
            }
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = StaffSandboxFileHelper.createTempCameraPhotoUri(context)
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        }
    }
    val docPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            StaffSandboxFileHelper.copyDocumentToSandbox(context, uri)?.let { (path, title, size) ->
                val mime = context.contentResolver.getType(uri) ?: if (title.endsWith(".pdf", true)) "application/pdf" else "image/jpeg"
                attachedDocs.add(
                    EmployeeDocumentEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = companyId,
                        employeeId = employeeId,
                        docType = if (mime.contains("pdf", true)) "OFFER_LETTER" else "ID_PROOF",
                        title = title,
                        fileUri = path,
                        mimeType = mime,
                        fileSizeBytes = size
                    )
                )
            }
        }
    }

    fun parseComponentLines(rows: List<EditableSalaryRow>): List<SalaryComponentLine> {
        return rows.filter { it.name.isNotBlank() }.map { r ->
            val numeric = r.valueText.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            when (r.mode) {
                SalaryComponentMode.FIXED -> SalaryComponentLine(
                    name = r.name.trim(),
                    mode = SalaryComponentMode.FIXED,
                    amountPaise = kotlin.math.round(numeric * 100.0).toLong(),
                    percentBps = 0
                )
                SalaryComponentMode.PERCENT -> SalaryComponentLine(
                    name = r.name.trim(),
                    mode = SalaryComponentMode.PERCENT,
                    amountPaise = 0L,
                    percentBps = kotlin.math.round(numeric * 100.0).toInt()
                )
            }
        }
    }

    val basicPayPaise = kotlin.math.round((basicPayText.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0) * 100.0).toLong()
    val liveAllowances = parseComponentLines(allowanceRows)
    val liveDeductions = parseComponentLines(deductionRows)
    val breakdown = SalaryStructureCalculator.computeBreakdown(
        salaryType = salaryType,
        basicPayPaise = basicPayPaise,
        allowances = liveAllowances,
        deductions = liveDeductions
    )

    fun attemptSave() {
        val trimmedName = fullName.trim()
        if (trimmedName.isEmpty()) {
            validationError = "Please enter the employee's full name."
            personalExpanded = true
            return
        }
        if (!StaffValidators.isValidPhone(phone)) {
            validationError = "Enter a valid 10-digit phone number."
            personalExpanded = true
            return
        }
        if (!StaffValidators.isValidIfsc(bankIfsc)) {
            validationError = "Invalid IFSC format (expected 11 characters, e.g. HDFC0001234)."
            bankExpanded = true
            return
        }
        if (!StaffValidators.isValidPan(panNumber)) {
            validationError = "Invalid PAN format (expected 10 characters, e.g. ABCDE1234F)."
            docsExpanded = true
            return
        }
        validationError = null

        val probationMonths = probationMonthsText.trim().toIntOrNull() ?: 0
        val probationEnd = if (probationMonths > 0) joiningDateMs + probationMonths * 30L * 24L * 3600L * 1000L else 0L

        val emp = EmployeeEntity(
            id = employeeId,
            companyId = companyId,
            employeeCode = employeeCode.trim().ifBlank { Step6AConstants.nextEmployeeCode(allEmployees) },
            fullName = trimmedName,
            photoUri = photoUri,
            phone = StaffValidators.normalizePhone(phone),
            email = email.trim(),
            address = address.trim(),
            dobMs = existingEmployee?.dobMs ?: 0L,
            gender = gender.trim(),
            emergencyContactName = emergencyName.trim(),
            emergencyContactPhone = StaffValidators.normalizePhone(emergencyPhone),
            department = department.trim().ifBlank { "General" },
            role = role.trim(),
            joiningDateMs = joiningDateMs,
            probationEndMs = probationEnd,
            shiftTiming = shiftTiming.trim().ifBlank { "09:30 AM - 06:30 PM" },
            weeklyOffDaysCsv = weeklyOffSet.joinToString(","),
            status = status,
            salaryType = salaryType,
            basicPayPaise = breakdown.basicPayPaise,
            monthlyGrossPaise = breakdown.grossPayPaise,
            monthlyNetPaise = breakdown.netPayPaise,
            bankName = bankName.trim(),
            bankAccountNo = bankAccountNo.trim(),
            bankIfsc = bankIfsc.trim().uppercase(Locale.US),
            upiId = upiId.trim(),
            defaultPaymentMode = defaultPaymentMode,
            panNumber = panNumber.trim().uppercase(Locale.US),
            aadhaarNumber = aadhaarNumber.filter { it.isDigit() }.take(12),
            notes = notes.trim()
        )
        val structure = SalaryStructureEntity(
            id = UUID.randomUUID().toString(),
            companyId = companyId,
            employeeId = employeeId,
            effectiveFromMs = effectiveFromMs,
            salaryType = salaryType,
            basicPayPaise = breakdown.basicPayPaise,
            allowancesJson = SalaryStructureCalculator.serializeLines(liveAllowances),
            deductionsJson = SalaryStructureCalculator.serializeLines(liveDeductions),
            grossPayPaise = breakdown.grossPayPaise,
            totalDeductionsPaise = breakdown.totalDeductionsPaise,
            netPayPaise = breakdown.netPayPaise,
            notes = if (isEdit) "Updated salary structure" else "Initial salary structure"
        )
        onSave(emp, structure, attachedDocs.toList())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(glass.backgroundGradientStart, glass.backgroundGradientMid, glass.backgroundGradientEnd)
                )
            )
            .testTag("employee_form_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar (opaque surface with divider so scrolled cards never bleed underneath)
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
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .testTag("employee_form_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEdit) "Edit Employee" else "Add Employee",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Stored locally and backup-ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("employee_form_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!validationError.isNullOrBlank()) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            accentTint = CoralError,
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Text(
                                text = validationError!!,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = CoralError
                            )
                        }
                    }
                }

                // 1. PERSONAL SECTION
                item {
                    CollapsibleFormSection(
                        title = "Personal details",
                        subtitle = fullName.ifBlank { "Name, photo, phone, address" },
                        icon = Icons.Default.Person,
                        expanded = personalExpanded,
                        onToggle = { personalExpanded = !personalExpanded },
                        testTag = "section_personal"
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            EmployeeAvatar(name = fullName.ifBlank { "New" }, photoUri = photoUri, size = 56.dp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            val (file, uri) = StaffSandboxFileHelper.createTempCameraPhotoUri(context)
                                            pendingCameraFile = file
                                            cameraLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    modifier = Modifier.testTag("employee_photo_camera_btn")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Camera", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.testTag("employee_photo_gallery_btn")
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gallery", maxLines = 1)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it; validationError = null },
                            label = { Text("Full name *") },
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("employee_name_input")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it.filter(Char::isDigit).take(12); validationError = null },
                                label = { Text("Phone (10 digits)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                isError = !StaffValidators.isValidPhone(phone),
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1f).testTag("employee_phone_input")
                            )
                            OutlinedTextField(
                                value = gender,
                                onValueChange = { gender = it },
                                label = { Text("Gender") },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Address") },
                            maxLines = 2,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = dobText,
                                onValueChange = { dobText = it },
                                label = { Text("DOB (DD/MM/YYYY)") },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = emergencyName,
                                onValueChange = { emergencyName = it },
                                label = { Text("Emergency contact") },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = emergencyPhone,
                            onValueChange = { emergencyPhone = it.filter(Char::isDigit).take(12) },
                            label = { Text("Emergency phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 2. JOB SECTION
                item {
                    CollapsibleFormSection(
                        title = "Job details",
                        subtitle = "$employeeCode • $department",
                        icon = Icons.Default.Badge,
                        expanded = jobExpanded,
                        onToggle = { jobExpanded = !jobExpanded },
                        testTag = "section_job"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = employeeCode,
                                onValueChange = { employeeCode = it.uppercase(Locale.US) },
                                label = { Text("Employee ID") },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(0.9f).testTag("employee_code_input")
                            )
                            OutlinedTextField(
                                value = role,
                                onValueChange = { role = it },
                                label = { Text("Role / Designation") },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1.1f).testTag("employee_role_input")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        // Department selector dropdown
                        var deptMenuOpen by remember { mutableStateOf(false) }
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = department,
                                onValueChange = { department = it },
                                label = { Text("Department") },
                                trailingIcon = {
                                    IconButton(onClick = { deptMenuOpen = true }) {
                                        Icon(Icons.Default.ExpandMore, contentDescription = "Pick department")
                                    }
                                },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            DropdownMenu(expanded = deptMenuOpen, onDismissRequest = { deptMenuOpen = false }) {
                                Step6AConstants.defaultDepartments.forEach { d ->
                                    DropdownMenuItem(text = { Text(d) }, onClick = { department = d; deptMenuOpen = false })
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = shiftTiming,
                                onValueChange = { shiftTiming = it },
                                label = { Text("Shift timing") },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1.2f)
                            )
                            OutlinedTextField(
                                value = probationMonthsText,
                                onValueChange = { probationMonthsText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Probation (mo)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Weekly-off days",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Step6AConstants.weekdayCodes.forEach { (code, _) ->
                                val selected = weeklyOffSet.contains(code)
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else glass.pillFill,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else glass.borderGradientStart,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            weeklyOffSet = if (selected) weeklyOffSet - code else weeklyOffSet + code
                                        }
                                        .testTag("weekly_off_$code")
                                ) {
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(Step6AConstants.STATUS_ACTIVE to "Active", Step6AConstants.STATUS_INACTIVE to "Inactive").forEach { (st, lbl) ->
                                val sel = status == st
                                Surface(
                                    color = if (sel) (if (st == Step6AConstants.STATUS_ACTIVE) EmeraldPrimary else CoralError).copy(alpha = 0.18f) else glass.pillFill,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { status = st }
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (sel) (if (st == Step6AConstants.STATUS_ACTIVE) EmeraldPrimary else CoralError) else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. SIMPLE SALARY SECTION (Salary type + Salary amount only; Advanced pay settings collapsed)
                item {
                    val simpleSalaryTypes = listOf(
                        Step6AConstants.SALARY_MONTHLY to "Monthly",
                        Step6AConstants.SALARY_DAILY to "Daily wage",
                        Step6AConstants.SALARY_HOURLY to "Hourly",
                        Step6AConstants.SALARY_PIECE_RATE to "Piece rate"
                    )
                    val salaryAmountLabel = when (salaryType) {
                        Step6AConstants.SALARY_DAILY -> "Daily wage"
                        Step6AConstants.SALARY_HOURLY -> "Hourly rate"
                        Step6AConstants.SALARY_PIECE_RATE -> "Rate per piece"
                        Step6AConstants.SALARY_COMMISSION -> "Base pay"
                        else -> "Monthly salary"
                    }
                    val hasPayExtras = allowanceRows.isNotEmpty() || deductionRows.isNotEmpty()

                    CollapsibleFormSection(
                        title = "Salary",
                        subtitle = "${Step6AConstants.salaryTypeLabel(salaryType)} • ${if (hideAmounts) "₹ •••••" else Money(breakdown.netPayPaise).formatIndian(decimals = decimals)}",
                        icon = Icons.Default.Payments,
                        expanded = salaryExpanded,
                        onToggle = { salaryExpanded = !salaryExpanded },
                        testTag = "section_salary"
                    ) {
                        Text(
                            text = "Salary type",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            simpleSalaryTypes.forEach { (code, lbl) ->
                                val selected = salaryType == code
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else glass.pillFill,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { salaryType = code }
                                        .testTag("salary_type_chip_$code")
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = basicPayText,
                            onValueChange = { v -> basicPayText = v.filter { it.isDigit() || it == '.' } },
                            label = { Text(salaryAmountLabel) },
                            prefix = { Text("₹ ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("employee_basic_pay_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = glass.subtleDivider)
                        Spacer(modifier = Modifier.height(6.dp))

                        // Collapsed by default: Advanced pay settings (Allowances & Deductions)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { advancedPayExpanded = !advancedPayExpanded }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("employee_advanced_pay_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Advanced pay settings",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasPayExtras) {
                                        "${allowanceRows.size} allowance(s) • ${deductionRows.size} deduction(s)"
                                    } else {
                                        "Optional allowances and deductions"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (advancedPayExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle advanced pay settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (advancedPayExpanded) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Allowances",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (allowanceRows.isEmpty()) {
                                Text(
                                    text = "No allowances added",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("employee_allowances_empty_text")
                                )
                            } else {
                                allowanceRows.forEachIndexed { idx, row ->
                                    SalaryComponentEditorRow(
                                        row = row,
                                        onChange = { updated -> allowanceRows[idx] = updated },
                                        onRemove = { allowanceRows.removeAt(idx) }
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("HRA", "DA", "Conveyance").forEach { suggestion ->
                                    Surface(
                                        color = glass.pillFill,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                allowanceRows.add(
                                                    EditableSalaryRow(
                                                        name = suggestion,
                                                        mode = SalaryComponentMode.FIXED,
                                                        valueText = ""
                                                    )
                                                )
                                            }
                                            .testTag("employee_suggest_allowance_$suggestion")
                                    ) {
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            TextButton(
                                onClick = {
                                    allowanceRows.add(
                                        EditableSalaryRow(
                                            name = "Allowance",
                                            mode = SalaryComponentMode.FIXED,
                                            valueText = ""
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("employee_add_allowance_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add allowance")
                            }

                            HorizontalDivider(color = glass.subtleDivider, modifier = Modifier.padding(vertical = 8.dp))

                            Text(
                                text = "Deductions",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (deductionRows.isEmpty()) {
                                Text(
                                    text = "No deductions added",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("employee_deductions_empty_text")
                                )
                            } else {
                                deductionRows.forEachIndexed { idx, row ->
                                    SalaryComponentEditorRow(
                                        row = row,
                                        onChange = { updated -> deductionRows[idx] = updated },
                                        onRemove = { deductionRows.removeAt(idx) }
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("PF", "ESI", "Professional tax").forEach { suggestion ->
                                    val tagKey = suggestion.replace(" ", "_")
                                    Surface(
                                        color = glass.pillFill,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                deductionRows.add(
                                                    EditableSalaryRow(
                                                        name = suggestion,
                                                        mode = SalaryComponentMode.FIXED,
                                                        valueText = ""
                                                    )
                                                )
                                            }
                                            .testTag("employee_suggest_deduction_$tagKey")
                                    ) {
                                        Text(
                                            text = suggestion,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            TextButton(
                                onClick = {
                                    deductionRows.add(
                                        EditableSalaryRow(
                                            name = "Deduction",
                                            mode = SalaryComponentMode.FIXED,
                                            valueText = ""
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("employee_add_deduction_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add deduction")
                            }

                            if (hasPayExtras) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text("Gross", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            AmountText(amount = Money(breakdown.grossPayPaise), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), masked = hideAmounts, decimals = decimals)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("Deductions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            AmountText(amount = Money(breakdown.totalDeductionsPaise), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = CoralError, masked = hideAmounts, decimals = decimals)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Net pay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            AmountText(amount = Money(breakdown.netPayPaise), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary, masked = hideAmounts, decimals = decimals)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { showClearPayComponentsDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("employee_form_clear_allowances_deductions_btn")
                                ) {
                                    Text("Clear allowances and deductions", color = CoralError)
                                }
                            }
                        }
                    }
                }

                // 4. BANK & PAYMENT SECTION
                item {
                    CollapsibleFormSection(
                        title = "Bank and payment",
                        subtitle = bankName.ifBlank { "Account, IFSC, UPI & default mode" },
                        icon = Icons.Default.AccountBalance,
                        expanded = bankExpanded,
                        onToggle = { bankExpanded = !bankExpanded },
                        testTag = "section_bank"
                    ) {
                        OutlinedTextField(
                            value = bankName,
                            onValueChange = { bankName = it },
                            label = { Text("Bank name") },
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = bankAccountNo,
                            onValueChange = { bankAccountNo = it.filter(Char::isDigit).take(22) },
                            label = { Text("Account number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = bankIfsc,
                                onValueChange = { bankIfsc = it.uppercase(Locale.US).take(11); validationError = null },
                                label = { Text("IFSC code") },
                                isError = !StaffValidators.isValidIfsc(bankIfsc),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1f).testTag("employee_ifsc_input")
                            )
                            OutlinedTextField(
                                value = upiId,
                                onValueChange = { upiId = it },
                                label = { Text("UPI ID") },
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Default payment mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Step6AConstants.paymentModes.forEach { (code, lbl) ->
                                val sel = defaultPaymentMode == code
                                Surface(
                                    color = if (sel) MaterialTheme.colorScheme.primaryContainer else glass.pillFill,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { defaultPaymentMode = code }
                                ) {
                                    Text(
                                        text = lbl,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. DOCUMENTS SECTION
                item {
                    CollapsibleFormSection(
                        title = "Documents",
                        subtitle = "${attachedDocs.size} file(s) • PAN & Aadhaar",
                        icon = Icons.Default.Description,
                        expanded = docsExpanded,
                        onToggle = { docsExpanded = !docsExpanded },
                        testTag = "section_documents"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = panNumber,
                                onValueChange = { panNumber = it.uppercase(Locale.US).take(10); validationError = null },
                                label = { Text("PAN") },
                                isError = !StaffValidators.isValidPan(panNumber),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1f).testTag("employee_pan_input")
                            )
                            OutlinedTextField(
                                value = aadhaarNumber,
                                onValueChange = { aadhaarNumber = it.filter(Char::isDigit).take(12) },
                                label = { Text("Aadhaar (12 digits)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = vanijyaTextFieldColors(),
                                modifier = Modifier.weight(1f).testTag("employee_aadhaar_input")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { docPickerLauncher.launch(arrayOf("application/pdf", "image/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Attach photo or PDF")
                        }
                        attachedDocs.forEachIndexed { idx, doc ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { attachedDocs.removeAt(idx) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove document", tint = CoralError)
                                }
                            }
                        }
                    }
                }

                // 6. NOTES SECTION
                item {
                    CollapsibleFormSection(
                        title = "Notes",
                        subtitle = notes.ifBlank { "Optional remarks" },
                        icon = Icons.Default.Notes,
                        expanded = notesExpanded,
                        onToggle = { notesExpanded = !notesExpanded },
                        testTag = "section_notes"
                    ) {
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes") },
                            minLines = 2,
                            maxLines = 4,
                            colors = vanijyaTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            BottomActionBar(testTag = "employee_form_bottom_bar") {
                VanijyaButton(
                    text = if (isEdit) "Save Changes" else "Save Employee",
                    icon = Icons.Default.Check,
                    onClick = { attemptSave() },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "employee_form_save_btn"
                )
            }
        }
    }

    if (showClearPayComponentsDialog) {
        AlertDialog(
            onDismissRequest = { showClearPayComponentsDialog = false },
            title = { Text("Clear allowances and deductions?") },
            text = {
                Text("This will remove all allowances and deductions for this employee and keep only their base salary.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        allowanceRows.clear()
                        deductionRows.clear()
                        showClearPayComponentsDialog = false
                    },
                    modifier = Modifier.testTag("employee_form_clear_confirm_btn")
                ) {
                    Text("Clear", color = CoralError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearPayComponentsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CollapsibleFormSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = VioletPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!expanded) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SalaryComponentEditorRow(
    row: EditableSalaryRow,
    onChange: (EditableSalaryRow) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = row.name,
            onValueChange = { onChange(row.copy(name = it)) },
            label = { Text("Name") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.weight(1.1f)
        )
        OutlinedTextField(
            value = row.valueText,
            onValueChange = { v -> onChange(row.copy(valueText = v.filter { it.isDigit() || it == '.' })) },
            label = { Text(if (row.mode == SalaryComponentMode.PERCENT) "%" else "₹") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.weight(0.7f)
        )
        Surface(
            color = PurchaseBlue.copy(alpha = 0.16f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    val next = if (row.mode == SalaryComponentMode.FIXED) SalaryComponentMode.PERCENT else SalaryComponentMode.FIXED
                    onChange(row.copy(mode = next))
                }
        ) {
            Text(
                text = if (row.mode == SalaryComponentMode.PERCENT) "%" else "₹",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = PurchaseBlue,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Delete, contentDescription = "Remove", tint = CoralError, modifier = Modifier.size(18.dp))
        }
    }
}
