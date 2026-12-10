package com.example.feature.staff

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveRequestEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.EmptyState
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.SegmentedTabs
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.AttendanceCalculator
import com.example.core.model.Step6AConstants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.util.Calendar
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveManagementSubScreen(
    companyId: String,
    employees: List<EmployeeEntity>,
    leaveTypes: List<LeaveTypeEntity>,
    leaveBalances: List<LeaveBalanceEntity>,
    leaveRequests: List<LeaveRequestEntity>,
    onBack: () -> Unit,
    onOpenHolidays: () -> Unit,
    onSaveLeaveType: (LeaveTypeEntity) -> Unit,
    onSaveLeaveRequest: (LeaveRequestEntity) -> Unit
) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showAddLeaveRequestSheet by remember { mutableStateOf(false) }
    var editingLeaveType by remember { mutableStateOf<LeaveTypeEntity?>(null) }
    var showNewLeaveTypeSheet by remember { mutableStateOf(false) }

    val activeEmployees = remember(employees) {
        employees.filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
    }
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }

    GlassSubScreen(
        onBack = onBack,
        title = "Leave Management",
        subtitle = "Requests, employee balances & yearly quotas",
        screenTestTag = "leave_management_subscreen",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SegmentedTabs(
                    tabs = listOf("Requests", "Balances", "Leave Types"),
                    selectedIndex = tabIndex,
                    onTabSelected = { tabIndex = it }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tabIndex == 2) {
                        VanijyaButton(
                            text = "Add Leave Type",
                            icon = Icons.Default.Add,
                            onClick = { showNewLeaveTypeSheet = true },
                            modifier = Modifier.weight(1f),
                            testTag = "add_leave_type_btn"
                        )
                    } else {
                        VanijyaButton(
                            text = "Record Leave",
                            icon = Icons.Default.EventAvailable,
                            onClick = { showAddLeaveRequestSheet = true },
                            enabled = activeEmployees.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                            testTag = "record_leave_request_btn"
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenHolidays,
                        modifier = Modifier.weight(0.9f).testTag("leave_open_holidays_btn")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Holidays")
                    }
                }
            }

            when (tabIndex) {
                0 -> {
                    val activeReqs = leaveRequests.filter { !it.isDeleted }
                    if (activeReqs.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Default.EventAvailable,
                                title = "No leave requests recorded",
                                description = "Record approved or pending leave for any staff member. Approved leaves automatically update attendance and balances."
                            )
                        }
                    } else {
                        items(activeReqs, key = { it.id }) { req ->
                            val tint = when (req.status) {
                                Step6AConstants.LEAVE_REQ_APPROVED -> EmeraldPrimary
                                Step6AConstants.LEAVE_REQ_REJECTED -> CoralError
                                else -> AmberSale
                            }
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, accentTint = tint, contentPadding = PaddingValues(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.employeeName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        Text(
                                            text = "${req.leaveTypeName} • ${Step6AConstants.formatDateKey(req.startDateKey)} to ${Step6AConstants.formatDateKey(req.endDateKey)} (${Step6AConstants.formatDaysX10(req.daysX10)}d)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (req.reason.isNotBlank()) {
                                            Text(req.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    StatusChip(text = req.status.lowercase().replaceFirstChar { it.uppercase() }, color = tint)
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (activeEmployees.isEmpty()) {
                        item {
                            EmptyState(icon = Icons.Default.EventAvailable, title = "No active employees", description = "Add employees to track yearly leave balances.")
                        }
                    } else {
                        items(activeEmployees, key = { it.id }) { emp ->
                            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(14.dp)) {
                                Text("${emp.fullName} (${emp.employeeCode})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Spacer(modifier = Modifier.height(6.dp))
                                leaveTypes.filter { !it.isDeleted && it.isActive }.forEach { lt ->
                                    val bal = leaveBalances.firstOrNull { !it.isDeleted && it.employeeId == emp.id && it.leaveTypeId == lt.id && it.yearNumber == currentYear }
                                    val avail = AttendanceCalculator.availableLeaveDaysX10(lt, bal)
                                    val used = bal?.usedDaysX10 ?: 0
                                    val alloc = bal?.allocatedDaysX10 ?: lt.yearlyQuotaDaysX10
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${lt.name} (${lt.code})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = "${Step6AConstants.formatDaysX10(avail)} left (${Step6AConstants.formatDaysX10(used)}/${Step6AConstants.formatDaysX10(alloc)} used)",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (avail == 0) CoralError else EmeraldPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val activeTypes = leaveTypes.filter { !it.isDeleted }
                    items(activeTypes, key = { it.id }) { lt ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(14.dp),
                            onClick = { editingLeaveType = lt }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${lt.name} (${lt.code})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text(
                                        text = "${Step6AConstants.formatDaysX10(lt.yearlyQuotaDaysX10)} days/year • ${if (lt.isPaid) "Paid" else "Unpaid"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusChip(text = if (lt.isPaid) "Paid" else "Unpaid", color = if (lt.isPaid) PurchaseBlue else AmberSale)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLeaveRequestSheet && activeEmployees.isNotEmpty()) {
        RecordLeaveRequestSheet(
            companyId = companyId,
            employees = activeEmployees,
            leaveTypes = leaveTypes.filter { !it.isDeleted && it.isActive },
            onDismiss = { showAddLeaveRequestSheet = false },
            onSave = { req ->
                onSaveLeaveRequest(req)
                showAddLeaveRequestSheet = false
            }
        )
    }

    if (showNewLeaveTypeSheet || editingLeaveType != null) {
        LeaveTypeEditorSheet(
            companyId = companyId,
            existing = editingLeaveType,
            onDismiss = { showNewLeaveTypeSheet = false; editingLeaveType = null },
            onSave = { lt ->
                onSaveLeaveType(lt)
                showNewLeaveTypeSheet = false
                editingLeaveType = null
            }
        )
    }
}

@Composable
private fun RecordLeaveRequestSheet(
    companyId: String,
    employees: List<EmployeeEntity>,
    leaveTypes: List<LeaveTypeEntity>,
    onDismiss: () -> Unit,
    onSave: (LeaveRequestEntity) -> Unit
) {
    var selectedEmp by remember { mutableStateOf(employees.first()) }
    var empMenuOpen by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf(leaveTypes.firstOrNull()) }
    var typeMenuOpen by remember { mutableStateOf(false) }
    var daysText by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(Step6AConstants.LEAVE_REQ_APPROVED) }

    val todayKey = remember { Step6AConstants.toDateKey(System.currentTimeMillis()) }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Record Leave Request",
        subtitle = "Approved leaves automatically mark attendance & deduct balance",
        bottomBar = {
            BottomActionBar {
                VanijyaButton(
                    text = "Save Leave",
                    icon = Icons.Default.Check,
                    onClick = {
                        val lt = selectedType ?: return@VanijyaButton
                        val daysInt = (daysText.trim().toIntOrNull() ?: 1).coerceIn(1, 30)
                        val startMs = Step6AConstants.dateKeyToEpochMs(todayKey)
                        val endCal = Calendar.getInstance().apply {
                            timeInMillis = startMs
                            add(Calendar.DAY_OF_MONTH, daysInt - 1)
                        }
                        val endKey = Step6AConstants.toDateKey(endCal.timeInMillis)
                        onSave(
                            LeaveRequestEntity(
                                id = UUID.randomUUID().toString(),
                                companyId = companyId,
                                employeeId = selectedEmp.id,
                                employeeName = selectedEmp.fullName,
                                leaveTypeId = lt.id,
                                leaveTypeName = lt.name,
                                startDateKey = todayKey,
                                endDateKey = endKey,
                                startDateMs = startMs,
                                endDateMs = endCal.timeInMillis,
                                daysX10 = daysInt * 10,
                                isPaid = lt.isPaid,
                                reason = reason.trim(),
                                status = status
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = selectedEmp.fullName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Employee") },
                trailingIcon = {
                    IconButton(onClick = { empMenuOpen = true }) {
                        Icon(Icons.Default.ExpandMore, contentDescription = "Select employee")
                    }
                },
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.fillMaxWidth().clickable { empMenuOpen = true }
            )
            DropdownMenu(expanded = empMenuOpen, onDismissRequest = { empMenuOpen = false }) {
                employees.forEach { emp ->
                    DropdownMenuItem(text = { Text(emp.fullName) }, onClick = { selectedEmp = emp; empMenuOpen = false })
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = selectedType?.name ?: "Casual",
                onValueChange = {},
                readOnly = true,
                label = { Text("Leave type") },
                trailingIcon = {
                    IconButton(onClick = { typeMenuOpen = true }) {
                        Icon(Icons.Default.ExpandMore, contentDescription = "Select leave type")
                    }
                },
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.fillMaxWidth().clickable { typeMenuOpen = true }
            )
            DropdownMenu(expanded = typeMenuOpen, onDismissRequest = { typeMenuOpen = false }) {
                leaveTypes.forEach { lt ->
                    DropdownMenuItem(text = { Text("${lt.name} (${lt.code})") }, onClick = { selectedType = lt; typeMenuOpen = false })
                }
            }
        }
        OutlinedTextField(
            value = daysText,
            onValueChange = { daysText = it.filter(Char::isDigit).take(2) },
            label = { Text("Number of days (starting today)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Reason (optional)") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LeaveTypeEditorSheet(
    companyId: String,
    existing: LeaveTypeEntity?,
    onDismiss: () -> Unit,
    onSave: (LeaveTypeEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var code by remember { mutableStateOf(existing?.code.orEmpty()) }
    var quotaText by remember { mutableStateOf(if (existing != null) (existing.yearlyQuotaDaysX10 / 10).toString() else "10") }
    var isPaid by remember { mutableStateOf(existing?.isPaid ?: true) }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = if (existing != null) "Edit Leave Type" else "Add Leave Type",
        bottomBar = {
            BottomActionBar {
                VanijyaButton(
                    text = "Save Leave Type",
                    icon = Icons.Default.Check,
                    onClick = {
                        if (name.isBlank()) return@VanijyaButton
                        val qDays = (quotaText.trim().toIntOrNull() ?: 10).coerceIn(0, 365)
                        onSave(
                            LeaveTypeEntity(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                companyId = companyId,
                                name = name.trim(),
                                code = code.trim().uppercase(Locale.US).ifBlank { name.trim().take(2).uppercase(Locale.US) },
                                yearlyQuotaDaysX10 = qDays * 10,
                                isPaid = isPaid,
                                isSystemDefault = existing?.isSystemDefault ?: false,
                                sortOrder = existing?.sortOrder ?: 10,
                                isActive = true
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Leave type name") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase(Locale.US).take(4) },
                label = { Text("Code (e.g. CL)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = quotaText,
                onValueChange = { quotaText = it.filter(Char::isDigit).take(3) },
                label = { Text("Yearly quota (days)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Paid leave", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = isPaid, onCheckedChange = { isPaid = it })
        }
    }
}

/**
 * Reusable Holiday Calendar screen used in BOTH Settings > Staff > Holidays and Staff > Leave & Holidays.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HolidaysSubScreen(
    companyId: String,
    holidays: List<HolidayEntity>,
    onBack: () -> Unit,
    onSaveHoliday: (HolidayEntity) -> Unit,
    onDeleteHoliday: (String) -> Unit,
    onImportIndianHolidays: (Int) -> Unit
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    var selectedYear by rememberSaveable { mutableIntStateOf(currentYear) }
    var editingHoliday by remember { mutableStateOf<HolidayEntity?>(null) }
    var showAddSheet by remember { mutableStateOf(false) }

    val yearHolidays = remember(holidays, selectedYear) {
        holidays.filter { !it.isDeleted && it.yearNumber == selectedYear }.sortedBy { it.dateKey }
    }

    GlassSubScreen(
        onBack = onBack,
        title = "Holiday Calendar",
        subtitle = "Applies automatically to all staff attendance",
        screenTestTag = "holidays_subscreen",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VanijyaButton(
                        text = "Add Holiday",
                        icon = Icons.Default.Add,
                        onClick = { showAddSheet = true },
                        modifier = Modifier.weight(1f),
                        testTag = "add_holiday_btn"
                    )
                    OutlinedButton(
                        onClick = { onImportIndianHolidays(selectedYear) },
                        modifier = Modifier.weight(1.1f).testTag("import_indian_holidays_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import Indian List", maxLines = 1)
                    }
                }
            }

            if (yearHolidays.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.CalendarMonth,
                        title = "No holidays added for $selectedYear",
                        description = "Tap Import Indian List to add standard public holidays or add your own firm holidays."
                    )
                }
            } else {
                items(yearHolidays, key = { it.id }) { hol ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        accentTint = VioletPrimary,
                        contentPadding = PaddingValues(14.dp),
                        onClick = { editingHoliday = hol }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(hol.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    text = "${Step6AConstants.formatDateKey(hol.dateKey, "EEE, dd MMM yyyy")} • ${hol.holidayType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteHoliday(hol.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete holiday", tint = CoralError)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet || editingHoliday != null) {
        HolidayEditorSheet(
            companyId = companyId,
            existing = editingHoliday,
            defaultYear = selectedYear,
            onDismiss = { showAddSheet = false; editingHoliday = null },
            onSave = { hol ->
                onSaveHoliday(hol)
                showAddSheet = false
                editingHoliday = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HolidayEditorSheet(
    companyId: String,
    existing: HolidayEntity?,
    defaultYear: Int,
    onDismiss: () -> Unit,
    onSave: (HolidayEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var dateKey by remember { mutableIntStateOf(existing?.dateKey ?: Step6AConstants.toDateKey(System.currentTimeMillis())) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }

    GlassSheet(
        onDismissRequest = onDismiss,
        title = if (existing != null) "Edit Holiday" else "Add Holiday",
        bottomBar = {
            BottomActionBar {
                VanijyaButton(
                    text = "Save Holiday",
                    icon = Icons.Default.Check,
                    onClick = {
                        if (name.isBlank()) return@VanijyaButton
                        onSave(
                            HolidayEntity(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                companyId = companyId,
                                holidayDateMs = Step6AConstants.dateKeyToEpochMs(dateKey),
                                dateKey = dateKey,
                                yearNumber = dateKey / 10000,
                                name = name.trim(),
                                holidayType = existing?.holidayType ?: "PUBLIC",
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Holiday name *") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = { showDatePicker = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Date: ${Step6AConstants.formatDateKey(dateKey, "EEE, dd MMM yyyy")}")
        }
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Notes (optional)") },
            singleLine = true,
            colors = vanijyaTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = Step6AConstants.dateKeyToEpochMs(dateKey))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateKey = Step6AConstants.toDateKey(it) }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = state) }
    }
}
