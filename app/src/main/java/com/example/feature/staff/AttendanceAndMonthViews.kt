package com.example.feature.staff

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.sp
import com.example.core.database.AttendanceEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.designsystem.BottomActionBar
import com.example.core.designsystem.EmptyState
import com.example.core.designsystem.EqualActionItem
import com.example.core.designsystem.EqualActionRow
import com.example.core.designsystem.EqualActionStyle
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.GlassSheet
import com.example.core.designsystem.GlassSubScreen
import com.example.core.designsystem.StatGrid
import com.example.core.designsystem.StatGridItem
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaButton
import com.example.core.designsystem.vanijyaTabListBottomPadding
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.AttendanceCalculator
import com.example.core.model.Step6AConstants
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LocalVanijyaGlass
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.VioletPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayAttendanceTabContent(
    employees: List<EmployeeEntity>,
    attendanceRecords: List<AttendanceEntity>,
    holidays: List<HolidayEntity>,
    leaveTypes: List<LeaveTypeEntity>,
    leaveBalances: List<LeaveBalanceEntity>,
    selectedDateKey: Int,
    onSelectDateKey: (Int) -> Unit,
    onMarkAllPresent: (Int) -> Unit,
    onMarkAttendance: (
        employeeId: String,
        dateKey: Int,
        status: String,
        leaveTypeId: String,
        checkInTime: String,
        checkOutTime: String,
        overtimeMinutes: Int,
        note: String
    ) -> Unit,
    onOpenMonthGrid: () -> Unit,
    onOpenLeaveAndHolidays: () -> Unit,
    onOpenAddEmployee: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = LocalVanijyaGlass.current
    var showCalendarPicker by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }

    val activeEmployees = remember(employees) {
        employees.filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            .sortedBy { it.fullName.lowercase() }
    }
    val attMap = remember(attendanceRecords, selectedDateKey) {
        attendanceRecords.filter { !it.isDeleted && it.dateKey == selectedDateKey }
            .associateBy { it.employeeId to it.dateKey }
    }
    val holidayMap = remember(holidays) {
        holidays.filter { !it.isDeleted }.associateBy { it.dateKey }
    }
    val dayHoliday = holidayMap[selectedDateKey]

    val summary = remember(activeEmployees, attendanceRecords, holidays, selectedDateKey) {
        AttendanceCalculator.computeDaySummary(activeEmployees, attendanceRecords, holidays, selectedDateKey)
    }

    // 7-day quick strip centered around selectedDateKey
    val dateStripKeys = remember(selectedDateKey) {
        val base = Step6AConstants.dateKeyToEpochMs(selectedDateKey)
        (-3..3).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = base
                add(Calendar.DAY_OF_MONTH, offset)
            }
            Step6AConstants.toDateKey(cal.timeInMillis)
        }
    }

    val listBottomPad = vanijyaTabListBottomPadding()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("staff_today_attendance_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = listBottomPad),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Date strip + calendar picker button
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Step6AConstants.formatDateKey(selectedDateKey, "EEE, dd MMM yyyy"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = { showCalendarPicker = true },
                        modifier = Modifier.testTag("attendance_calendar_picker_btn")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = "Pick date", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pick date")
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dowFmt = remember { SimpleDateFormat("EEE", Locale.ENGLISH) }
                    dateStripKeys.forEach { dk ->
                        val isSel = dk == selectedDateKey
                        val dt = Date(Step6AConstants.dateKeyToEpochMs(dk))
                        val isHol = holidayMap.containsKey(dk)
                        Surface(
                            color = if (isSel) MaterialTheme.colorScheme.primary else glass.pillFill,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    1.dp,
                                    when {
                                        isSel -> MaterialTheme.colorScheme.primary
                                        isHol -> VioletPrimary.copy(alpha = 0.55f)
                                        else -> glass.borderGradientStart
                                    },
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectDateKey(dk) }
                                .testTag("date_strip_$dk")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dowFmt.format(dt).take(2),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${dk % 100}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                if (dayHoliday != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Holiday: ${dayHoliday.name} (pre-filled for all staff — tap any employee to override)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = VioletPrimary
                    )
                }
            }
        }

        // 2. Summary Glass Card with header ring, 3x2 StatGrid, EqualActionRow & full-width tonal button
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("today_attendance_summary_card"),
                cornerRadius = 24.dp,
                accentTint = EmeraldPrimary,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Attendance summary (${summary.totalActiveStaff} active)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    AttendanceMiniRingChart(
                        present = summary.presentCount + summary.lateCount,
                        absent = summary.absentCount,
                        halfDay = summary.halfDayCount,
                        leave = summary.leaveCount,
                        total = summary.totalActiveStaff.coerceAtLeast(1)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                StatGrid(
                    columns = 3,
                    items = listOf(
                        StatGridItem("Present", "${summary.presentCount}", EmeraldPrimary, testTag = "att_stat_present"),
                        StatGridItem("Absent", "${summary.absentCount}", CoralError, testTag = "att_stat_absent"),
                        StatGridItem("Half-day", "${summary.halfDayCount}", AmberSale, testTag = "att_stat_halfday"),
                        StatGridItem("Leave", "${summary.leaveCount}", PurchaseBlue, testTag = "att_stat_leave"),
                        StatGridItem("Late", "${summary.lateCount}", AmberSale, testTag = "att_stat_late"),
                        StatGridItem("Unmarked", "${summary.unmarkedCount}", MaterialTheme.colorScheme.onSurfaceVariant, testTag = "att_stat_unmarked")
                    ),
                    testTag = "attendance_summary_stat_grid"
                )

                Spacer(modifier = Modifier.height(12.dp))
                EqualActionRow(
                    actions = listOf(
                        EqualActionItem(
                            label = "Mark all present",
                            icon = Icons.Default.CheckCircle,
                            onClick = { onMarkAllPresent(selectedDateKey) },
                            style = EqualActionStyle.PRIMARY,
                            enabled = activeEmployees.isNotEmpty(),
                            testTag = "mark_all_present_btn"
                        ),
                        EqualActionItem(
                            label = "Month view",
                            icon = Icons.Default.GridOn,
                            onClick = onOpenMonthGrid,
                            style = EqualActionStyle.OUTLINED,
                            testTag = "open_month_grid_btn"
                        )
                    ),
                    testTag = "attendance_summary_action_row"
                )

                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onOpenLeaveAndHolidays,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_leave_holidays_btn")
                ) {
                    Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Leave requests and holidays",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Employee rows with single-line status chip
        if (activeEmployees.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Default.People,
                    title = "No active employees yet",
                    description = "Add employees in the Employees tab to start marking daily attendance.",
                    actionLabel = "Add Employee",
                    onActionClick = onOpenAddEmployee
                )
            }
        } else {
            items(activeEmployees, key = { it.id }) { emp ->
                val resolved = AttendanceCalculator.resolveDayAttendance(emp, selectedDateKey, attMap, holidayMap)
                val statusColor = StaffColorTokens.colorForAttendanceStatus(resolved.effectiveStatus)
                val rec = resolved.explicitRecord
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("today_emp_row_${emp.id}"),
                    cornerRadius = 20.dp,
                    accentTint = if (resolved.effectiveStatus == Step6AConstants.ATT_UNMARKED) null else statusColor,
                    contentPadding = PaddingValues(12.dp),
                    onClick = { editingEmployee = emp }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EmployeeAvatar(name = emp.fullName, photoUri = emp.photoUri, size = 42.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = emp.fullName,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subLine = buildString {
                                append(emp.role.ifBlank { emp.department })
                                if (rec != null && rec.checkInTime.isNotBlank()) {
                                    append(" • In ${rec.checkInTime}")
                                    if (rec.checkOutTime.isNotBlank()) append("–${rec.checkOutTime}")
                                }
                                if ((rec?.overtimeMinutes ?: 0) > 0) {
                                    append(" • OT ${Step6AConstants.formatOvertimeMinutes(rec!!.overtimeMinutes)}")
                                }
                                if (resolved.isAutoPrefilled && resolved.holidayName != null) {
                                    append(" • ${resolved.holidayName}")
                                }
                            }
                            Text(
                                text = subLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusChip(
                            text = Step6AConstants.attendanceLabel(resolved.effectiveStatus),
                            color = statusColor,
                            modifier = Modifier.testTag("today_emp_status_${emp.id}")
                        )
                    }
                }
            }
        }
    }

    if (showCalendarPicker) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = Step6AConstants.dateKeyToEpochMs(selectedDateKey))
        DatePickerDialog(
            onDismissRequest = { showCalendarPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { ms -> onSelectDateKey(Step6AConstants.toDateKey(ms)) }
                    showCalendarPicker = false
                }) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarPicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dpState)
        }
    }

    editingEmployee?.let { emp ->
        val resolved = AttendanceCalculator.resolveDayAttendance(emp, selectedDateKey, attMap, holidayMap)
        AttendanceEditSheet(
            employee = emp,
            dateKey = selectedDateKey,
            currentStatus = resolved.effectiveStatus,
            existingRecord = resolved.explicitRecord,
            leaveTypes = leaveTypes,
            leaveBalances = leaveBalances,
            onDismiss = { editingEmployee = null },
            onSave = { status, leaveTypeId, checkIn, checkOut, otMin, note ->
                onMarkAttendance(emp.id, selectedDateKey, status, leaveTypeId, checkIn, checkOut, otMin, note)
                editingEmployee = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceEditSheet(
    employee: EmployeeEntity,
    dateKey: Int,
    currentStatus: String,
    existingRecord: AttendanceEntity?,
    leaveTypes: List<LeaveTypeEntity>,
    leaveBalances: List<LeaveBalanceEntity>,
    onDismiss: () -> Unit,
    onSave: (
        status: String,
        leaveTypeId: String,
        checkInTime: String,
        checkOutTime: String,
        overtimeMinutes: Int,
        note: String
    ) -> Unit
) {
    val glass = LocalVanijyaGlass.current
    var selectedStatus by remember(currentStatus) {
        mutableStateOf(
            if (currentStatus == Step6AConstants.ATT_UNMARKED) Step6AConstants.ATT_PRESENT else currentStatus
        )
    }
    val paidLeaveTypes = remember(leaveTypes) { leaveTypes.filter { !it.isDeleted && it.isActive && it.isPaid } }
    var selectedLeaveTypeId by remember(existingRecord, paidLeaveTypes) {
        mutableStateOf(existingRecord?.leaveTypeId?.ifBlank { paidLeaveTypes.firstOrNull()?.id.orEmpty() } ?: paidLeaveTypes.firstOrNull()?.id.orEmpty())
    }
    var checkIn by remember(existingRecord) { mutableStateOf(existingRecord?.checkInTime.orEmpty()) }
    var checkOut by remember(existingRecord) { mutableStateOf(existingRecord?.checkOutTime.orEmpty()) }
    var overtimeHoursText by remember(existingRecord) {
        val mins = existingRecord?.overtimeMinutes ?: 0
        mutableStateOf(if (mins > 0) (mins / 60.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(Locale.US, it) } else "")
    }
    var note by remember(existingRecord) { mutableStateOf(existingRecord?.note.orEmpty()) }

    val year = dateKey / 10000

    GlassSheet(
        onDismissRequest = onDismiss,
        title = employee.fullName,
        subtitle = "Attendance • ${Step6AConstants.formatDateKey(dateKey, "EEE, dd MMM yyyy")}",
        bottomBar = {
            VanijyaButton(
                text = "Save Attendance",
                icon = Icons.Default.Check,
                onClick = {
                    val otHrs = overtimeHoursText.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val otMins = kotlin.math.round(otHrs * 60.0).toInt()
                    onSave(
                        selectedStatus,
                        if (selectedStatus == Step6AConstants.ATT_PAID_LEAVE) selectedLeaveTypeId else "",
                        checkIn.trim(),
                        checkOut.trim(),
                        otMins,
                        note.trim()
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                testTag = "attendance_sheet_save_btn"
            )
        }
    ) {
        Text("Status", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Step6AConstants.allAttendanceStatuses.forEach { st ->
                val isSel = selectedStatus == st
                val tint = StaffColorTokens.colorForAttendanceStatus(st)
                Surface(
                    color = if (isSel) tint.copy(alpha = 0.22f) else glass.pillFill,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, if (isSel) tint else glass.borderGradientStart, RoundedCornerShape(14.dp))
                        .clickable { selectedStatus = st }
                        .testTag("att_status_opt_$st")
                ) {
                    Text(
                        text = Step6AConstants.attendanceLabel(st),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium),
                        color = if (isSel) tint else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (selectedStatus == Step6AConstants.ATT_PAID_LEAVE && paidLeaveTypes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Paid leave type", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                paidLeaveTypes.forEach { lt ->
                    val bal = leaveBalances.firstOrNull { !it.isDeleted && it.employeeId == employee.id && it.leaveTypeId == lt.id && it.yearNumber == year }
                    val avail = AttendanceCalculator.availableLeaveDaysX10(lt, bal)
                    val isSel = selectedLeaveTypeId == lt.id
                    Surface(
                        color = if (isSel) PurchaseBlue.copy(alpha = 0.20f) else glass.pillFill,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, if (isSel) PurchaseBlue else glass.borderGradientStart, RoundedCornerShape(12.dp))
                            .clickable { selectedLeaveTypeId = lt.id }
                    ) {
                        Text(
                            text = "${lt.name} (${Step6AConstants.formatDaysX10(avail)} left)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSel) PurchaseBlue else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = checkIn,
                onValueChange = { checkIn = it },
                label = { Text("Check-in (e.g. 09:30)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = checkOut,
                onValueChange = { checkOut = it },
                label = { Text("Check-out (e.g. 18:30)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = overtimeHoursText,
                onValueChange = { v -> overtimeHoursText = v.filter { it.isDigit() || it == '.' } },
                label = { Text("Overtime hours") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(0.8f)
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                colors = vanijyaTextFieldColors(),
                modifier = Modifier.weight(1.2f)
            )
        }
    }
}

@Composable
fun AllStaffMonthGridScreen(
    employees: List<EmployeeEntity>,
    attendanceRecords: List<AttendanceEntity>,
    holidays: List<HolidayEntity>,
    leaveTypes: List<LeaveTypeEntity>,
    leaveBalances: List<LeaveBalanceEntity>,
    onBack: () -> Unit,
    onMarkAttendance: (
        employeeId: String,
        dateKey: Int,
        status: String,
        leaveTypeId: String,
        checkInTime: String,
        checkOutTime: String,
        overtimeMinutes: Int,
        note: String
    ) -> Unit
) {
    val glass = LocalVanijyaGlass.current
    val now = remember { Calendar.getInstance() }
    var year by rememberSaveable { mutableIntStateOf(now.get(Calendar.YEAR)) }
    var month by rememberSaveable { mutableIntStateOf(now.get(Calendar.MONTH) + 1) }
    var editingCell by remember { mutableStateOf<Pair<EmployeeEntity, Int>?>(null) }

    val activeEmployees = remember(employees) {
        employees.filter { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE }
            .sortedBy { it.fullName.lowercase() }
    }
    val daysInMonth = Step6AConstants.daysInMonth(year, month)
    val monthlyRows = remember(activeEmployees, year, month, attendanceRecords, holidays) {
        activeEmployees.map { emp ->
            emp to AttendanceCalculator.computeEmployeeMonthlyTotals(emp, year, month, attendanceRecords, holidays)
        }
    }

    val hScroll = rememberScrollState()

    GlassSubScreen(
        onBack = onBack,
        title = "Month Attendance Grid",
        subtitle = "All staff • ${Step6AConstants.formatMonthLabel(year, month)}",
        screenTestTag = "all_staff_month_grid_screen",
        scrollable = false
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp, contentPadding = PaddingValues(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (month == 1) { month = 12; year-- } else month-- }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                        }
                        Text(
                            text = Step6AConstants.formatMonthLabel(year, month),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        IconButton(onClick = { if (month == 12) { month = 1; year++ } else month++ }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                        }
                    }
                    Text(
                        text = "P=Present • A=Absent • H=Half-day • L=Leave • W=Weekly-off • HO=Holiday • LT=Late (scroll right for days 1–$daysInMonth)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }

            if (monthlyRows.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.People,
                        title = "No active staff to display",
                        description = "Add employees first to view and edit the monthly calendar grid."
                    )
                }
            } else {
                // Header Row
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, contentPadding = PaddingValues(8.dp)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Employee",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.width(104.dp).padding(end = 6.dp)
                                )
                                Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                    for (d in 1..daysInMonth) {
                                        Text(
                                            text = "$d",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.width(30.dp)
                                        )
                                    }
                                    Text("P", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text("A", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CoralError, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text("H", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AmberSale, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    Text("L", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PurchaseBlue, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            monthlyRows.forEach { (emp, totals) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.width(104.dp).padding(end = 6.dp)) {
                                        Text(
                                            text = emp.fullName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = emp.role.ifBlank { emp.department },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                        for (d in 1..daysInMonth) {
                                            val resolved = totals.dayStatusMap[d]
                                            val st = resolved?.effectiveStatus ?: Step6AConstants.ATT_UNMARKED
                                            val tint = StaffColorTokens.colorForAttendanceStatus(st)
                                            val code = Step6AConstants.attendanceShortCode(st)
                                            val dk = Step6AConstants.toDateKey(year, month, d)
                                            Box(
                                                modifier = Modifier
                                                    .width(30.dp)
                                                    .height(28.dp)
                                                    .padding(horizontal = 2.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(tint.copy(alpha = if (st == Step6AConstants.ATT_UNMARKED) 0.08f else 0.22f))
                                                    .border(0.75.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                                    .clickable { editingCell = emp to dk },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = code,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = tint,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                        Text("${totals.presentDays + totals.lateDays}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = EmeraldPrimary, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                        Text("${totals.absentDays}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = CoralError, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                        Text("${totals.halfDays}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = AmberSale, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                        Text("${totals.totalLeaveDays}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = PurchaseBlue, textAlign = TextAlign.Center, modifier = Modifier.width(28.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingCell?.let { (emp, dk) ->
        val dayNum = dk % 100
        val resolved = monthlyRows.firstOrNull { it.first.id == emp.id }?.second?.dayStatusMap?.get(dayNum)
        AttendanceEditSheet(
            employee = emp,
            dateKey = dk,
            currentStatus = resolved?.effectiveStatus ?: Step6AConstants.ATT_UNMARKED,
            existingRecord = resolved?.explicitRecord,
            leaveTypes = leaveTypes,
            leaveBalances = leaveBalances,
            onDismiss = { editingCell = null },
            onSave = { status, leaveTypeId, checkIn, checkOut, otMin, note ->
                onMarkAttendance(emp.id, dk, status, leaveTypeId, checkIn, checkOut, otMin, note)
                editingCell = null
            }
        )
    }
}

@Composable
private fun SummaryStatItem(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AttendanceMiniRingChart(
    present: Int,
    absent: Int,
    halfDay: Int,
    leave: Int,
    total: Int
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val safeTotal = total.coerceAtLeast(1).toFloat()
    val pct = (((present + halfDay * 0.5f) / safeTotal) * 100f).toInt().coerceIn(0, 100)

    Box(modifier = Modifier.size(74.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Butt)
            drawArc(color = trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
            var start = -90f
            val slices = listOf(
                present to EmeraldPrimary,
                halfDay to AmberSale,
                leave to PurchaseBlue,
                absent to CoralError
            )
            slices.forEach { (value, color) ->
                if (value > 0) {
                    val sweep = (value / safeTotal) * 360f
                    drawArc(color = color, startAngle = start, sweepAngle = sweep, useCenter = false, style = stroke)
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Here",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
