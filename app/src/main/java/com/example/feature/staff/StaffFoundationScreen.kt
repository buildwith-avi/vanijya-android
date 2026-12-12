package com.example.feature.staff

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.database.EmployeeEntity
import com.example.core.database.SalaryStructureEntity
import com.example.core.designsystem.EmptyState
import com.example.core.designsystem.EqualSegmentedTabs
import com.example.core.designsystem.VanijyaSnackbarHost
import com.example.core.designsystem.VanijyaSnackbarType
import com.example.core.designsystem.rememberVanijyaSnackbarController
import com.example.core.model.AppModule
import com.example.core.model.LocalRolePermissions
import com.example.core.model.SalaryStructureCalculator
import com.example.core.model.Step6AConstants
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Step 6A Staff Hub:
 * Segments: Today, Employees, Payroll, Advances.
 * - Today & Employees are fully working, Room-backed, offline-first screens.
 * - Payroll & Advances render clean empty states (implemented in Step 6B).
 * - Zero biometric or PIN prompts inside Staff (only normal app lock applies).
 */
@Composable
fun StaffFoundationScreen(
    hideAmounts: Boolean = false,
    decimals: Int = 2,
    initialTabIndex: Int = 0,
    onFullScreenEditorOpenChange: (Boolean) -> Unit = {},
    reselectTrigger: Int = 0,
    staffProps: StaffShellProps = StaffShellProps()
) {
    val data = staffProps.data
    val callbacks = staffProps.callbacks
    val companyId = data.activeCompany?.id.orEmpty()
    val rolePerms = LocalRolePermissions.current

    var selectedSegment by rememberSaveable(initialTabIndex) {
        mutableIntStateOf(initialTabIndex.coerceIn(0, 3))
    }
    var selectedDateKey by rememberSaveable {
        mutableIntStateOf(Step6AConstants.toDateKey(System.currentTimeMillis()))
    }

    // Overlays
    var showEmployeeForm by rememberSaveable { mutableStateOf(false) }
    var editingEmployeeId by rememberSaveable { mutableStateOf<String?>(null) }
    var viewingEmployeeId by rememberSaveable { mutableStateOf<String?>(null) }
    var showMonthGrid by rememberSaveable { mutableStateOf(false) }
    var showLeaveManagement by rememberSaveable { mutableStateOf(false) }
    var showHolidays by rememberSaveable { mutableStateOf(false) }
    var showAdvanceForm by rememberSaveable { mutableStateOf(false) }
    var viewingAdvanceId by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbar = rememberVanijyaSnackbarController()
    val scope = rememberCoroutineScope()

    LaunchedEffect(reselectTrigger) {
        if (reselectTrigger > 0) {
            showEmployeeForm = false
            editingEmployeeId = null
            viewingEmployeeId = null
            showMonthGrid = false
            showLeaveManagement = false
            showHolidays = false
            showAdvanceForm = false
            viewingAdvanceId = null
            selectedSegment = 0
        }
    }

    // Notify shell when full-screen editors are open so bottom nav hides
    LaunchedEffect(showEmployeeForm, showAdvanceForm) {
        onFullScreenEditorOpenChange(showEmployeeForm || showAdvanceForm)
    }

    val viewingAdvance = remember(viewingAdvanceId, data.advanceLoans) {
        viewingAdvanceId?.let { id -> data.advanceLoans.firstOrNull { it.id == id && !it.isDeleted } }
    }

    val editingEmployee: EmployeeEntity? = remember(editingEmployeeId, data.employees) {
        editingEmployeeId?.let { id -> data.employees.firstOrNull { it.id == id && !it.isDeleted } }
    }
    val viewingEmployee: EmployeeEntity? = remember(viewingEmployeeId, data.employees) {
        viewingEmployeeId?.let { id -> data.employees.firstOrNull { it.id == id && !it.isDeleted } }
    }

    fun handleMarkAttendanceWithUndo(
        employeeId: String,
        dateKey: Int,
        status: String,
        leaveTypeId: String,
        checkInTime: String,
        checkOutTime: String,
        overtimeMinutes: Int,
        note: String
    ) {
        callbacks.onMarkAttendance(
            employeeId,
            dateKey,
            status,
            leaveTypeId,
            checkInTime,
            checkOutTime,
            overtimeMinutes,
            note
        ) { undoSnap ->
            scope.launch {
                val res = snackbar.hostState.showSnackbar(
                    message = "Saved",
                    actionLabel = if (undoSnap != null) "Undo" else null,
                    duration = SnackbarDuration.Short
                )
                if (res == SnackbarResult.ActionPerformed && undoSnap != null) {
                    callbacks.onUndoAttendance(undoSnap)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("staff_foundation_screen")
    ) {
        when {
            showEmployeeForm -> {
                val latestStruct = editingEmployee?.let { emp ->
                    SalaryStructureCalculator.activeStructureForDate(data.salaryStructures, emp.id)
                }
                val empDocs = editingEmployee?.let { emp ->
                    data.employeeDocuments.filter { !it.isDeleted && it.employeeId == emp.id }
                }.orEmpty()
                EmployeeFormScreen(
                    companyId = companyId,
                    existingEmployee = editingEmployee,
                    existingSalaryStructure = latestStruct,
                    existingDocuments = empDocs,
                    allEmployees = data.employees,
                    hideAmounts = hideAmounts,
                    decimals = decimals,
                    onBack = {
                        showEmployeeForm = false
                        editingEmployeeId = null
                    },
                    onSave = { emp, struct, docs ->
                        callbacks.onSaveEmployee(emp, struct, docs) { saved ->
                            showEmployeeForm = false
                            editingEmployeeId = null
                            snackbar.show("Saved ${saved.fullName}", VanijyaSnackbarType.SUCCESS)
                        }
                    }
                )
            }

            showHolidays -> {
                HolidaysSubScreen(
                    companyId = companyId,
                    holidays = data.holidays,
                    onBack = { showHolidays = false },
                    onSaveHoliday = { hol ->
                        callbacks.onSaveHoliday(hol) {
                            snackbar.show("Holiday saved", VanijyaSnackbarType.SUCCESS)
                        }
                    },
                    onDeleteHoliday = { id ->
                        callbacks.onDeleteHoliday(id) {
                            snackbar.show("Holiday removed", VanijyaSnackbarType.INFO)
                        }
                    },
                    onImportIndianHolidays = { yr ->
                        callbacks.onImportIndianHolidays(yr) { added ->
                            snackbar.show(
                                if (added > 0) "Imported $added Indian holidays for $yr" else "All standard holidays for $yr are already added",
                                VanijyaSnackbarType.SUCCESS
                            )
                        }
                    }
                )
            }

            showLeaveManagement -> {
                LeaveManagementSubScreen(
                    companyId = companyId,
                    employees = data.employees,
                    leaveTypes = data.leaveTypes,
                    leaveBalances = data.leaveBalances,
                    leaveRequests = data.leaveRequests,
                    onBack = { showLeaveManagement = false },
                    onOpenHolidays = { showHolidays = true },
                    onSaveLeaveType = { lt ->
                        callbacks.onSaveLeaveType(lt) {
                            snackbar.show("Leave type saved", VanijyaSnackbarType.SUCCESS)
                        }
                    },
                    onSaveLeaveRequest = { req ->
                        callbacks.onSaveLeaveRequest(req) {
                            snackbar.show("Leave recorded", VanijyaSnackbarType.SUCCESS)
                        }
                    }
                )
            }

            showMonthGrid -> {
                AllStaffMonthGridScreen(
                    employees = data.employees,
                    attendanceRecords = data.attendanceRecords,
                    holidays = data.holidays,
                    leaveTypes = data.leaveTypes,
                    leaveBalances = data.leaveBalances,
                    onBack = { showMonthGrid = false },
                    onMarkAttendance = { empId, dk, st, ltId, ci, co, ot, note ->
                        handleMarkAttendanceWithUndo(empId, dk, st, ltId, ci, co, ot, note)
                    }
                )
            }

            showAdvanceForm -> {
                AdvanceFormSubScreen(
                    companyId = companyId,
                    employees = data.employees,
                    bankAccounts = data.bankAccounts,
                    onBack = { showAdvanceForm = false },
                    onSave = { adv ->
                        callbacks.onSaveAdvanceLoan(adv) { saved ->
                            showAdvanceForm = false
                            snackbar.show("Recorded advance for ${saved.employeeName}", VanijyaSnackbarType.SUCCESS)
                        }
                    }
                )
            }

            viewingAdvance != null -> {
                AdvanceLedgerSubScreen(
                    advance = viewingAdvance,
                    recoveries = data.advanceRecoveries,
                    bankAccounts = data.bankAccounts,
                    hideAmounts = hideAmounts,
                    decimals = decimals,
                    onBack = { viewingAdvanceId = null },
                    onRecordManualRepayment = { advId, amt, mode, bankId, dateMs, ref, note ->
                        callbacks.onRecordManualAdvanceRepayment(advId, amt, mode, bankId, dateMs, ref, note) { rec ->
                            if (rec != null) {
                                snackbar.show("Recorded repayment & posted Cash/Bank inflow", VanijyaSnackbarType.SUCCESS)
                            }
                        }
                    }
                )
            }

            viewingEmployee != null -> {
                EmployeeDetailScreen(
                    employee = viewingEmployee,
                    salaryStructures = data.salaryStructures,
                    attendanceRecords = data.attendanceRecords,
                    holidays = data.holidays,
                    leaveTypes = data.leaveTypes,
                    leaveBalances = data.leaveBalances,
                    documents = data.employeeDocuments,
                    hideAmounts = hideAmounts,
                    decimals = decimals,
                    onBack = { viewingEmployeeId = null },
                    onEdit = {
                        editingEmployeeId = viewingEmployee.id
                        showEmployeeForm = true
                    },
                    onToggleStatus = { nextStatus ->
                        callbacks.onToggleEmployeeStatus(viewingEmployee.id, nextStatus) {
                            snackbar.show(
                                "Marked ${if (nextStatus == Step6AConstants.STATUS_ACTIVE) "Active" else "Inactive"}",
                                VanijyaSnackbarType.INFO
                            )
                        }
                    },
                    onDelete = {
                        val name = viewingEmployee.fullName
                        callbacks.onDeleteEmployee(viewingEmployee.id) {
                            viewingEmployeeId = null
                            snackbar.show("Deleted $name", VanijyaSnackbarType.INFO)
                        }
                    },
                    onSaveDocument = { doc ->
                        callbacks.onSaveEmployeeDocument(doc) {
                            snackbar.show("Document attached", VanijyaSnackbarType.SUCCESS)
                        }
                    },
                    onDeleteDocument = { docId ->
                        callbacks.onDeleteEmployeeDocument(docId) {
                            snackbar.show("Document removed", VanijyaSnackbarType.INFO)
                        }
                    },
                    onMarkDayAttendance = { dk, st, ltId, ci, co, ot, note ->
                        handleMarkAttendanceWithUndo(viewingEmployee.id, dk, st, ltId, ci, co, ot, note)
                    },
                    onClearAllowancesAndDeductions = { st ->
                        val empDocs = data.employeeDocuments.filter { !it.isDeleted && it.employeeId == viewingEmployee.id }
                        val updatedEmp = viewingEmployee.copy(
                            monthlyGrossPaise = st.basicPayPaise,
                            monthlyNetPaise = st.basicPayPaise,
                            updatedAt = System.currentTimeMillis()
                        )
                        val cleanStruct = SalaryStructureEntity(
                            id = UUID.randomUUID().toString(),
                            companyId = companyId,
                            employeeId = viewingEmployee.id,
                            effectiveFromMs = System.currentTimeMillis(),
                            salaryType = st.salaryType,
                            basicPayPaise = st.basicPayPaise,
                            allowancesJson = "[]",
                            deductionsJson = "[]",
                            grossPayPaise = st.basicPayPaise,
                            totalDeductionsPaise = 0L,
                            netPayPaise = st.basicPayPaise,
                            notes = "Cleared allowances and deductions"
                        )
                        callbacks.onSaveEmployee(updatedEmp, cleanStruct, empDocs) {
                            snackbar.show("Allowances and deductions cleared", VanijyaSnackbarType.SUCCESS)
                        }
                    },
                    activeCompany = data.activeCompany,
                    payrollLines = data.payrollLines,
                    payslips = data.payslips,
                    advanceLoans = data.advanceLoans,
                    advanceRecoveries = data.advanceRecoveries,
                    pdfPrintSettings = data.pdfPrintSettings
                )
            }

            else -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header + 4-Segment Tabs: Today, Employees, Payroll, Advances
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Text(
                            text = "Staff",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Attendance, employees, payroll and advances",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        EqualSegmentedTabs(
                            tabs = listOf("Today", "Employees", "Payroll", "Advances"),
                            selectedIndex = selectedSegment,
                            onTabSelected = { selectedSegment = it },
                            testTagPrefix = "staff_segment_tab"
                        )
                    }

                    when (selectedSegment) {
                        0 -> TodayAttendanceTabContent(
                            employees = data.employees,
                            attendanceRecords = data.attendanceRecords,
                            holidays = data.holidays,
                            leaveTypes = data.leaveTypes,
                            leaveBalances = data.leaveBalances,
                            selectedDateKey = selectedDateKey,
                            onSelectDateKey = { selectedDateKey = it },
                            onMarkAllPresent = { dk ->
                                callbacks.onMarkAllPresent(dk, false) { count ->
                                    snackbar.show(
                                        if (count > 0) "Marked $count staff present" else "All active staff already marked",
                                        VanijyaSnackbarType.SUCCESS
                                    )
                                }
                            },
                            onMarkAttendance = { empId, dk, st, ltId, ci, co, ot, note ->
                                handleMarkAttendanceWithUndo(empId, dk, st, ltId, ci, co, ot, note)
                            },
                            onOpenMonthGrid = { showMonthGrid = true },
                            onOpenLeaveAndHolidays = { showLeaveManagement = true },
                            onOpenAddEmployee = {
                                editingEmployeeId = null
                                showEmployeeForm = true
                            },
                            modifier = Modifier.weight(1f)
                        )

                        1 -> EmployeesTabContent(
                            employees = data.employees,
                            hideAmounts = hideAmounts,
                            decimals = decimals,
                            onAddEmployee = {
                                editingEmployeeId = null
                                showEmployeeForm = true
                            },
                            onOpenEmployee = { emp -> viewingEmployeeId = emp.id },
                            modifier = Modifier.weight(1f)
                        )

                        2 -> if (rolePerms.canViewPayroll) {
                            PayrollTabContent(
                                data = data,
                                callbacks = callbacks,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                onShowMessage = { msg, type -> snackbar.show(msg, type) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp)
                                    .testTag("staff_payroll_restricted"),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyState(
                                    icon = Icons.Default.Payments,
                                    title = "Payroll Restricted",
                                    description = "The Owner has restricted Payroll access for the ${rolePerms.displayRoleLabel} role."
                                )
                            }
                        }

                        3 -> if (rolePerms.canViewPayroll) {
                            AdvancesTabContent(
                                data = data,
                                hideAmounts = hideAmounts,
                                decimals = decimals,
                                onOpenAddAdvance = {
                                    if (rolePerms.canEditPayroll) {
                                        showAdvanceForm = true
                                    } else {
                                        snackbar.show("Read-only access for ${rolePerms.displayRoleLabel}", VanijyaSnackbarType.INFO)
                                    }
                                },
                                onOpenAdvanceLedger = { adv -> viewingAdvanceId = adv.id },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                EmptyState(
                                    icon = Icons.Default.AccountBalanceWallet,
                                    title = "Advances Restricted",
                                    description = "The Owner has restricted Staff Advances for the ${rolePerms.displayRoleLabel} role."
                                )
                            }
                        }
                    }
                }
            }
        }

        VanijyaSnackbarHost(
            hostState = snackbar.hostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (showEmployeeForm || showAdvanceForm) 88.dp else 84.dp)
        )
    }
}
