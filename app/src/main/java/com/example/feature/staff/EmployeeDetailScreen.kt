package com.example.feature.staff

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceRecoveryEntity
import com.example.core.database.AttendanceEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeDocumentEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayslipEntity
import com.example.core.database.SalaryStructureEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.EmptyState
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.SegmentedTabs
import com.example.core.designsystem.EqualSegmentedTabs
import com.example.core.designsystem.EqualSegmentedTabs
import com.example.core.designsystem.StatusChip
import com.example.core.model.AttendanceCalculator
import com.example.core.model.Money
import com.example.core.model.SalaryStructureCalculator
import com.example.core.model.StaffValidators
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.Step6BReportPdfGenerators
import com.example.core.pdf.VanijyaPdfPrintAndShareHelper
import com.example.core.pdf.ZoomablePdfPreviewDialog
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun EmployeeDetailScreen(
    employee: EmployeeEntity,
    salaryStructures: List<SalaryStructureEntity>,
    attendanceRecords: List<AttendanceEntity>,
    holidays: List<HolidayEntity>,
    leaveTypes: List<LeaveTypeEntity>,
    leaveBalances: List<LeaveBalanceEntity>,
    documents: List<EmployeeDocumentEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleStatus: (String) -> Unit,
    onDelete: () -> Unit,
    onSaveDocument: (EmployeeDocumentEntity) -> Unit,
    onDeleteDocument: (String) -> Unit,
    onMarkDayAttendance: (
        dateKey: Int,
        status: String,
        leaveTypeId: String,
        checkIn: String,
        checkOut: String,
        overtimeMinutes: Int,
        note: String
    ) -> Unit,
    activeCompany: CompanyEntity? = null,
    payrollLines: List<PayrollLineEntity> = emptyList(),
    payslips: List<PayslipEntity> = emptyList(),
    advanceLoans: List<AdvanceLoanEntity> = emptyList(),
    advanceRecoveries: List<AdvanceRecoveryEntity> = emptyList(),
    pdfPrintSettings: PdfPrintSettings = PdfPrintSettings(),
    onClearAllowancesAndDeductions: ((SalaryStructureEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val glass = LocalVanijyaGlass.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var overflowOpen by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var pendingClearStructure by remember { mutableStateOf<SalaryStructureEntity?>(null) }

    val nowCal = remember { Calendar.getInstance() }
    var calYear by rememberSaveable { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var calMonth by rememberSaveable { mutableIntStateOf(nowCal.get(Calendar.MONTH) + 1) }
    var editingDateKey by remember { mutableStateOf<Int?>(null) }
    var previewPayslipFile by remember { mutableStateOf<File?>(null) }
    var previewPayslipTitle by remember { mutableStateOf("") }
    var previewPayslipSubtitle by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val empStructures = remember(salaryStructures, employee.id) {
        salaryStructures
            .filter { !it.isDeleted && it.employeeId == employee.id }
            .sortedWith(compareByDescending<SalaryStructureEntity> { it.effectiveFromMs }.thenByDescending { it.createdAt })
    }
    val empDocs = remember(documents, employee.id) {
        documents.filter { !it.isDeleted && it.employeeId == employee.id }
    }
    val empMonthly = remember(employee, calYear, calMonth, attendanceRecords, holidays) {
        AttendanceCalculator.computeEmployeeMonthlyTotals(
            employee = employee,
            year = calYear,
            month1Based = calMonth,
            attendanceRecords = attendanceRecords,
            holidays = holidays
        )
    }
    val empLines = remember(payrollLines, employee.id) {
        payrollLines.filter { !it.isDeleted && it.employeeId == employee.id && it.lineStatus != Step6BConstants.LINE_SKIPPED }
            .sortedByDescending { it.monthKey }
    }
    val empPayslipsByLine = remember(payslips, employee.id) {
        payslips.filter { !it.isDeleted && it.employeeId == employee.id }.associateBy { it.payrollLineId }
    }
    val fyStart = remember { Step6BReportPdfGenerators.defaultCurrentFyStartYear() }
    val fyKeys = remember(fyStart) {
        ((4..12).map { Step6AConstants.toMonthKey(fyStart, it) } +
            (1..3).map { Step6AConstants.toMonthKey(fyStart + 1, it) }).toSet()
    }
    val fyLines = remember(empLines, fyKeys) { empLines.filter { it.monthKey in fyKeys } }
    val fyGross = remember(fyLines) { fyLines.sumOf { it.grossEarningsPaise } }
    val fyNet = remember(fyLines) { fyLines.sumOf { it.netPayPaise } }
    val fyPaid = remember(fyLines) { fyLines.sumOf { it.paidPaise } }
    val empAdvs = remember(advanceLoans, employee.id) {
        advanceLoans.filter { !it.isDeleted && it.employeeId == employee.id }.sortedByDescending { it.advanceDateMs }
    }
    val empRecs = remember(advanceRecoveries, employee.id) {
        advanceRecoveries.filter { !it.isDeleted && it.employeeId == employee.id }.sortedByDescending { it.recoveryDateMs }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            StaffSandboxFileHelper.copyDocumentToSandbox(context, uri)?.let { (path, title, size) ->
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                onSaveDocument(
                    EmployeeDocumentEntity(
                        id = UUID.randomUUID().toString(),
                        companyId = employee.companyId,
                        employeeId = employee.id,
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

    val isActive = employee.status == Step6AConstants.STATUS_ACTIVE

    GlassSubScreen(
        onBack = onBack,
        title = employee.fullName,
        subtitle = "${employee.employeeCode} • ${employee.role.ifBlank { employee.department }}",
        screenTestTag = "employee_detail_screen",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Card with Overflow Actions Menu
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    accentTint = if (isActive) VioletPrimary else CoralError,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmployeeAvatar(name = employee.fullName, photoUri = employee.photoUri, size = 56.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = employee.fullName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                StatusChip(
                                    text = if (isActive) "Active" else "Inactive",
                                    color = if (isActive) EmeraldPrimary else CoralError
                                )
                            }
                            Text(
                                text = "${employee.department} • ${Step6AConstants.salaryTypeLabel(employee.salaryType)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AmountText(
                                amount = Money(if (employee.monthlyNetPaise > 0L) employee.monthlyNetPaise else employee.basicPayPaise),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = EmeraldPrimary,
                                decimals = decimals,
                                masked = hideAmounts
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { overflowOpen = true },
                                modifier = Modifier.testTag("employee_detail_overflow_btn")
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                            }
                            DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit") },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                    onClick = { overflowOpen = false; onEdit() }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isActive) "Mark inactive" else "Mark active") },
                                    leadingIcon = { Icon(Icons.Default.PersonOff, contentDescription = null) },
                                    onClick = {
                                        overflowOpen = false
                                        onToggleStatus(if (isActive) Step6AConstants.STATUS_INACTIVE else Step6AConstants.STATUS_ACTIVE)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share profile") },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = {
                                        overflowOpen = false
                                        StaffSandboxFileHelper.shareEmployeeProfile(context, employee, hideAmounts)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = CoralError) },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = CoralError) },
                                    onClick = { overflowOpen = false; showDeleteDialog = true }
                                )
                            }
                        }
                    }
                }
            }

            // 5 Tabs: Overview, Attendance, Salary, Advances, Documents
            item {
                EqualSegmentedTabs(
                    tabs = listOf("Overview", "Attendance", "Salary", "Advances", "Documents"),
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it },
                    testTagPrefix = "employee_detail_tab"
                )
            }

            when (selectedTab) {
                // TAB 0: OVERVIEW
                0 -> {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                            Text("Contact & Job", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(modifier = Modifier.height(8.dp))
                            DetailKeyValue("Employee ID", employee.employeeCode)
                            DetailKeyValue("Phone", employee.phone.ifBlank { "Not added" })
                            DetailKeyValue("Email", employee.email.ifBlank { "Not added" })
                            DetailKeyValue("Address", employee.address.ifBlank { "Not added" })
                            DetailKeyValue("Department", employee.department)
                            DetailKeyValue("Role", employee.role.ifBlank { "—" })
                            DetailKeyValue("Joining date", Step6AConstants.formatDateKey(Step6AConstants.toDateKey(employee.joiningDateMs)))
                            DetailKeyValue("Shift", employee.shiftTiming)
                            DetailKeyValue("Weekly off", employee.weeklyOffDaysCsv.ifBlank { "None" })
                            if (employee.emergencyContactName.isNotBlank() || employee.emergencyContactPhone.isNotBlank()) {
                                DetailKeyValue("Emergency", "${employee.emergencyContactName} ${employee.emergencyContactPhone}".trim())
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                            Text("Bank & Payment", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(modifier = Modifier.height(8.dp))
                            DetailKeyValue("Default mode", employee.defaultPaymentMode)
                            DetailKeyValue("Bank", employee.bankName.ifBlank { "Not added" })
                            DetailKeyValue(
                                "Account no.",
                                if (employee.bankAccountNo.isBlank()) "Not added"
                                else com.example.core.model.CashBankConstants.maskAccountNumber(employee.bankAccountNo)
                            )
                            DetailKeyValue("IFSC", employee.bankIfsc.ifBlank { "Not added" })
                            DetailKeyValue("UPI ID", employee.upiId.ifBlank { "Not added" })
                            if (employee.notes.isNotBlank()) {
                                HorizontalDivider(color = glass.subtleDivider, modifier = Modifier.padding(vertical = 8.dp))
                                Text("Notes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(employee.notes, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    // Leave balances summary on Overview
                    item {
                        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                            Text("Leave Balances ($currentYear)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(modifier = Modifier.height(8.dp))
                            if (leaveTypes.isEmpty()) {
                                Text("Default leave types will initialize automatically.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                leaveTypes.filter { it.isActive }.forEach { lt ->
                                    val bal = leaveBalances.firstOrNull { !it.isDeleted && it.employeeId == employee.id && it.leaveTypeId == lt.id && it.yearNumber == currentYear }
                                    val avail = AttendanceCalculator.availableLeaveDaysX10(lt, bal)
                                    val alloc = bal?.allocatedDaysX10 ?: lt.yearlyQuotaDaysX10
                                    val used = bal?.usedDaysX10 ?: 0
                                    DetailKeyValue(
                                        "${lt.name} (${lt.code})",
                                        "${Step6AConstants.formatDaysX10(avail)} left • ${Step6AConstants.formatDaysX10(used)} / ${Step6AConstants.formatDaysX10(alloc)} used"
                                    )
                                }
                            }
                        }
                    }
                }

                // TAB 1: ATTENDANCE (Per-employee Month Calendar + tap any day to edit)
                1 -> {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    if (calMonth == 1) { calMonth = 12; calYear-- } else calMonth--
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                                }
                                Text(
                                    text = Step6AConstants.formatMonthLabel(calYear, calMonth),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                IconButton(onClick = {
                                    if (calMonth == 12) { calMonth = 1; calYear++ } else calMonth++
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            // Monthly totals strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MiniCountBadge("Present", "${empMonthly.presentDays + empMonthly.lateDays}", EmeraldPrimary)
                                MiniCountBadge("Absent", "${empMonthly.absentDays}", CoralError)
                                MiniCountBadge("Half-day", "${empMonthly.halfDays}", AmberSale)
                                MiniCountBadge("Leave", "${empMonthly.totalLeaveDays}", PurchaseBlue)
                                MiniCountBadge("OT", Step6AConstants.formatOvertimeMinutes(empMonthly.overtimeMinutes), VioletPrimary)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            // Weekday header
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                                    Text(
                                        text = d,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val firstDowOffset = remember(calYear, calMonth) {
                                Calendar.getInstance().apply {
                                    set(Calendar.YEAR, calYear)
                                    set(Calendar.MONTH, calMonth - 1)
                                    set(Calendar.DAY_OF_MONTH, 1)
                                }.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
                            }
                            val daysInMonth = Step6AConstants.daysInMonth(calYear, calMonth)
                            val totalCells = ((firstDowOffset + daysInMonth + 6) / 7) * 7
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (rowStart in 0 until totalCells step 7) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        for (col in 0 until 7) {
                                            val dayNum = rowStart + col - firstDowOffset + 1
                                            if (dayNum in 1..daysInMonth) {
                                                val resolved = empMonthly.dayStatusMap[dayNum]
                                                val st = resolved?.effectiveStatus ?: Step6AConstants.ATT_UNMARKED
                                                val tint = StaffColorTokens.colorForAttendanceStatus(st)
                                                val code = Step6AConstants.attendanceShortCode(st)
                                                val dk = Step6AConstants.toDateKey(calYear, calMonth, dayNum)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(0.95f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(tint.copy(alpha = if (st == Step6AConstants.ATT_UNMARKED) 0.08f else 0.22f))
                                                        .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                                        .clickable { editingDateKey = dk }
                                                        .testTag("emp_cal_day_$dayNum"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(
                                                            text = "$dayNum",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = code,
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                            color = tint
                                                        )
                                                    }
                                                }
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Legend: P=Present • A=Absent • H=Half-day • L=Paid leave • UL=Unpaid • HO=Holiday • W=Weekly-off • LT=Late. Tap any day to edit.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // TAB 2: SALARY (Current Breakdown + Versioned Salary History)
                2 -> {
                    val activeStruct = empStructures.firstOrNull()
                    if (activeStruct == null) {
                        item {
                            EmptyState(
                                icon = Icons.Default.Payments,
                                title = "No salary structure recorded",
                                description = "Tap Edit in the menu to configure basic pay, allowances, and deductions."
                            )
                        }
                    } else {
                        val allows = SalaryStructureCalculator.parseLines(activeStruct.allowancesJson)
                        val deducts = SalaryStructureCalculator.parseLines(activeStruct.deductionsJson)
                        val nonZeroAllows = allows.mapNotNull { line ->
                            val amt = SalaryStructureCalculator.computeLinePaise(line, activeStruct.basicPayPaise)
                            if (amt > 0L) line to amt else null
                        }
                        val nonZeroDeducts = deducts.mapNotNull { line ->
                            val amt = SalaryStructureCalculator.computeLinePaise(line, activeStruct.basicPayPaise)
                            if (amt > 0L) line to amt else null
                        }
                        val baseSalaryLabel = when (activeStruct.salaryType) {
                            Step6AConstants.SALARY_DAILY -> "Daily wage"
                            Step6AConstants.SALARY_HOURLY -> "Hourly rate"
                            Step6AConstants.SALARY_PIECE_RATE -> "Rate per piece"
                            else -> "Monthly salary"
                        }
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, accentTint = EmeraldPrimary, contentPadding = PaddingValues(14.dp)) {
                                Text("Active Salary", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = "Effective from ${Step6AConstants.formatDateKey(Step6AConstants.toDateKey(activeStruct.effectiveFromMs))} • ${Step6AConstants.salaryTypeLabel(activeStruct.salaryType)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                AmountKeyValue(baseSalaryLabel, activeStruct.basicPayPaise, hideAmounts, decimals, bold = nonZeroAllows.isEmpty() && nonZeroDeducts.isEmpty())
                                if (nonZeroAllows.isNotEmpty()) {
                                    nonZeroAllows.forEach { (line, amt) ->
                                        AmountKeyValue("Allowance: ${line.name}", amt, hideAmounts, decimals)
                                    }
                                    HorizontalDivider(color = glass.subtleDivider, modifier = Modifier.padding(vertical = 6.dp))
                                    AmountKeyValue("Gross Pay", activeStruct.grossPayPaise, hideAmounts, decimals, bold = true)
                                }
                                if (nonZeroDeducts.isNotEmpty()) {
                                    nonZeroDeducts.forEach { (line, amt) ->
                                        AmountKeyValue("Deduction: ${line.name}", amt, hideAmounts, decimals, isDeduction = true)
                                    }
                                    HorizontalDivider(color = glass.subtleDivider, modifier = Modifier.padding(vertical = 6.dp))
                                    AmountKeyValue("Net Pay", activeStruct.netPayPaise, hideAmounts, decimals, bold = true)
                                }
                                if ((allows.isNotEmpty() || deducts.isNotEmpty()) && onClearAllowancesAndDeductions != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = { pendingClearStructure = activeStruct },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("employee_clear_allowances_deductions_btn")
                                    ) {
                                        Text("Clear allowances and deductions", color = CoralError)
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                text = "Salary Revision History (${empStructures.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(empStructures, key = { it.id }) { st ->
                            val stAllows = SalaryStructureCalculator.parseLines(st.allowancesJson)
                            val stDeducts = SalaryStructureCalculator.parseLines(st.deductionsJson)
                            val summaryNote = when {
                                st.notes.isNotBlank() -> st.notes
                                stAllows.isEmpty() && stDeducts.isEmpty() -> "Simple salary"
                                else -> "Revision"
                            }
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Effective ${Step6AConstants.formatDateKey(Step6AConstants.toDateKey(st.effectiveFromMs))}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "${Step6AConstants.salaryTypeLabel(st.salaryType)} • $summaryNote",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    AmountText(
                                        amount = Money(st.netPayPaise),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = EmeraldPrimary,
                                        decimals = decimals,
                                        masked = hideAmounts
                                    )
                                }
                            }
                        }
                    }

                    // Monthly Payslips & Financial Year Summary (Step 6B)
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            accentTint = PurchaseBlue,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Text(
                                text = "FY $fyStart-${(fyStart + 1).toString().takeLast(2)} Totals (${fyLines.size} mo)",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AmountKeyValue("FY Gross Earnings", fyGross, hideAmounts, decimals)
                            AmountKeyValue("FY Net Payable", fyNet, hideAmounts, decimals, bold = true)
                            AmountKeyValue("FY Paid to Date", fyPaid, hideAmounts, decimals)
                        }
                    }

                    if (empLines.isNotEmpty()) {
                        item {
                            Text(
                                text = "Monthly Payslips & Payments (${empLines.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(empLines, key = { "emp_pay_${it.id}" }) { line ->
                            val (y, m) = Step6AConstants.parseMonthKey(line.monthKey)
                            val mLabel = Step6AConstants.formatMonthLabel(y, m)
                            val slip = empPayslipsByLine[line.id]
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mLabel, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            text = "Paid ${if (hideAmounts) "₹••••" else Money(line.paidPaise).formatIndian(decimals = decimals)} • Pend ${if (hideAmounts) "₹••••" else Money(line.pendingPaise).formatIndian(decimals = decimals)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        AmountText(
                                            amount = Money(line.netPayPaise),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = EmeraldPrimary,
                                            decimals = decimals,
                                            masked = hideAmounts
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StatusChip(
                                            text = Step6BConstants.paymentStatusLabel(line.paymentStatus),
                                            color = StaffColorTokens.colorForPayrollStatus(line.paymentStatus)
                                        )
                                    }
                                }
                                if (slip != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            val generated = Step6BReportPdfGenerators.generatePayslipPdfFromEntity(
                                                context = context,
                                                company = activeCompany,
                                                payslip = slip,
                                                printSettings = pdfPrintSettings
                                            )
                                            previewPayslipTitle = "Payslip — ${employee.fullName}"
                                            previewPayslipSubtitle = "$mLabel • ${slip.payslipNumber}"
                                            previewPayslipFile = generated.file
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(40.dp)
                                            .testTag("emp_detail_payslip_${line.monthKey}")
                                    ) {
                                        Text("View Payslip PDF")
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 3: ADVANCES (Live Step 6B Advances & Recovery Ledger)
                3 -> {
                    if (empAdvs.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Default.Payments,
                                title = "No salary advances",
                                description = "Advances given to ${employee.fullName} and automatic payroll recoveries will appear here."
                            )
                        }
                    } else {
                        val totGiven = empAdvs.sumOf { it.amountPaise }
                        val totRec = empAdvs.sumOf { it.recoveredPaise }
                        val totRem = empAdvs.sumOf { it.remainingPaise }
                        item {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp,
                                accentTint = AmberSale,
                                contentPadding = PaddingValues(14.dp)
                            ) {
                                Text("Advance Balance Summary", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Spacer(modifier = Modifier.height(8.dp))
                                AmountKeyValue("Total Given", totGiven, hideAmounts, decimals)
                                AmountKeyValue("Recovered", totRec, hideAmounts, decimals)
                                AmountKeyValue("Remaining Balance", totRem, hideAmounts, decimals, bold = true, isDeduction = totRem > 0L)
                            }
                        }
                        items(empAdvs, key = { "emp_adv_${it.id}" }) { adv ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${dateFmt.format(Date(adv.advanceDateMs))} • ${Step6BConstants.recoveryPlanLabel(adv.recoveryPlan)}",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Given ${if (hideAmounts) "₹••••" else Money(adv.amountPaise).formatIndian(decimals = decimals)} via ${adv.paymentMode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        AmountText(
                                            amount = Money(adv.remainingPaise),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (adv.remainingPaise > 0L) CoralError else EmeraldPrimary,
                                            decimals = decimals,
                                            masked = hideAmounts
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StatusChip(
                                            text = if (adv.status == Step6BConstants.ADVANCE_RECOVERED) "Recovered" else "Active",
                                            color = StaffColorTokens.colorForPayrollStatus(adv.status)
                                        )
                                    }
                                }
                            }
                        }
                        if (empRecs.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Recovery Ledger (${empRecs.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(empRecs, key = { "emp_rec_${it.id}" }) { rec ->
                                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (rec.recoverySource == Step6BConstants.RECOVERY_PAYROLL_AUTO) "Payroll Auto Recovery" else "Manual Repayment",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                            )
                                            Text(
                                                text = "${dateFmt.format(Date(rec.recoveryDateMs))}${if (rec.note.isNotBlank()) " • ${rec.note}" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        AmountText(
                                            amount = Money(rec.amountPaise),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = EmeraldPrimary,
                                            decimals = decimals,
                                            masked = hideAmounts
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 4: DOCUMENTS
                4 -> {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22.dp, contentPadding = PaddingValues(14.dp)) {
                            Text("Identity Numbers", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Spacer(modifier = Modifier.height(6.dp))
                            DetailKeyValue("PAN", StaffValidators.maskPan(employee.panNumber))
                            DetailKeyValue("Aadhaar", StaffValidators.maskAadhaar(employee.aadhaarNumber))
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { docPickerLauncher.launch(arrayOf("application/pdf", "image/*")) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Attach Document (Photo or PDF)")
                            }
                        }
                    }
                    if (empDocs.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Default.Description,
                                title = "No attached documents",
                                description = "Store PAN cards, Aadhaar copies, or offer letters privately in your offline app sandbox."
                            )
                        }
                    } else {
                        items(empDocs, key = { it.id }) { doc ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(doc.title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${doc.docType} • ${(doc.fileSizeBytes / 1024L).coerceAtLeast(1L)} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row {
                                        IconButton(onClick = { StaffSandboxFileHelper.openOrShareDocumentFile(context, doc.fileUri, doc.mimeType) }) {
                                            Icon(Icons.Default.Share, contentDescription = "Share document")
                                        }
                                        IconButton(onClick = { onDeleteDocument(doc.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete document", tint = CoralError)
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

    // Tap any calendar day -> open compact attendance sheet
    editingDateKey?.let { dk ->
        val dayNum = dk % 100
        val resolved = empMonthly.dayStatusMap[dayNum]
        AttendanceEditSheet(
            employee = employee,
            dateKey = dk,
            currentStatus = resolved?.effectiveStatus ?: Step6AConstants.ATT_UNMARKED,
            existingRecord = resolved?.explicitRecord,
            leaveTypes = leaveTypes,
            leaveBalances = leaveBalances,
            onDismiss = { editingDateKey = null },
            onSave = { status, leaveTypeId, checkIn, checkOut, otMin, note ->
                onMarkDayAttendance(dk, status, leaveTypeId, checkIn, checkOut, otMin, note)
                editingDateKey = null
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Employee?") },
            text = { Text("Delete ${employee.fullName} (${employee.employeeCode})? Past attendance records remain intact in the database.") },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; onDelete() }) {
                    Text("Delete", color = CoralError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingClearStructure?.let { st ->
        AlertDialog(
            onDismissRequest = { pendingClearStructure = null },
            title = { Text("Clear allowances and deductions?") },
            text = {
                Text("Remove all saved allowances and deductions for ${employee.fullName} and pay only their base salary going forward?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingClearStructure = null
                        onClearAllowancesAndDeductions?.invoke(st)
                    },
                    modifier = Modifier.testTag("employee_clear_allowances_confirm_btn")
                ) {
                    Text("Clear", color = CoralError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearStructure = null }) { Text("Cancel") }
            }
        )
    }

    pendingClearStructure?.let { st ->
        AlertDialog(
            onDismissRequest = { pendingClearStructure = null },
            title = { Text("Clear allowances and deductions?") },
            text = {
                Text("Remove all saved allowances and deductions for ${employee.fullName} and pay only their base salary going forward?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingClearStructure = null
                        onClearAllowancesAndDeductions?.invoke(st)
                    },
                    modifier = Modifier.testTag("employee_clear_allowances_confirm_btn")
                ) {
                    Text("Clear", color = CoralError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingClearStructure = null }) { Text("Cancel") }
            }
        )
    }

    previewPayslipFile?.let { file ->
        ZoomablePdfPreviewDialog(
            pdfFile = file,
            title = previewPayslipTitle,
            subtitle = previewPayslipSubtitle,
            onDismiss = { previewPayslipFile = null },
            onShare = { f -> com.example.core.pdf.VanijyaPdfPrintAndShareHelper.sharePdf(context, f, previewPayslipTitle) },
            onPrint = { f -> com.example.core.pdf.VanijyaPdfPrintAndShareHelper.printPdf(context, f, previewPayslipTitle) }
        )
    }
}

@Composable
private fun DetailKeyValue(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun AmountKeyValue(
    label: String,
    paise: Long,
    hideAmounts: Boolean,
    decimals: Int,
    bold: Boolean = false,
    isDeduction: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        AmountText(
            amount = Money(paise),
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isDeduction) CoralError else MaterialTheme.colorScheme.onSurface,
            decimals = decimals,
            masked = hideAmounts
        )
    }
}

@Composable
private fun MiniCountBadge(label: String, count: String, tint: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
