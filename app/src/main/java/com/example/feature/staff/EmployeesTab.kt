package com.example.feature.staff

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.database.EmployeeEntity
import com.example.core.designsystem.AmountText
import com.example.core.designsystem.EmptyState
import com.example.core.designsystem.FilterBar
import com.example.core.designsystem.FilterOption
import com.example.core.designsystem.FilterSheet
import com.example.core.designsystem.FilterSpec
import com.example.core.designsystem.GlassCard
import com.example.core.designsystem.StatGrid
import com.example.core.designsystem.StatGridItem
import com.example.core.designsystem.StatusChip
import com.example.core.designsystem.VanijyaExtendedFab
import com.example.core.designsystem.vanijyaFabInsets
import com.example.core.designsystem.vanijyaTabListBottomPadding
import com.example.core.designsystem.vanijyaTextFieldColors
import com.example.core.model.Money
import com.example.core.model.SalaryStructureCalculator
import com.example.core.model.Step6AConstants
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.VioletPrimary

@Composable
fun EmployeesTabContent(
    employees: List<EmployeeEntity>,
    hideAmounts: Boolean,
    decimals: Int,
    onAddEmployee: () -> Unit,
    onOpenEmployee: (EmployeeEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedStatus by rememberSaveable { mutableStateOf("ALL") }
    var selectedDept by rememberSaveable { mutableStateOf("ALL") }
    var selectedSalaryType by rememberSaveable { mutableStateOf("ALL") }
    var selectedSort by rememberSaveable { mutableStateOf("NAME_ASC") }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }

    val departments = remember(employees) {
        (Step6AConstants.defaultDepartments + employees.map { it.department }.filter { it.isNotBlank() })
            .distinct()
            .sorted()
    }

    val filterSpecs = remember(selectedStatus, selectedDept, selectedSalaryType, selectedSort, departments) {
        listOf(
            FilterSpec(
                key = "status",
                label = "Status",
                options = listOf(
                    FilterOption("ALL", "All"),
                    FilterOption(Step6AConstants.STATUS_ACTIVE, "Active"),
                    FilterOption(Step6AConstants.STATUS_INACTIVE, "Inactive")
                ),
                selectedIds = setOf(selectedStatus),
                defaultOptionId = "ALL",
                multiSelect = false,
                testTag = "employees_filter_status"
            ),
            FilterSpec(
                key = "dept",
                label = "Department",
                options = listOf(FilterOption("ALL", "All")) + departments.map { FilterOption(it, it) },
                selectedIds = setOf(selectedDept),
                defaultOptionId = "ALL",
                multiSelect = false,
                testTag = "employees_filter_dept"
            ),
            FilterSpec(
                key = "salary_type",
                label = "Salary type",
                options = listOf(FilterOption("ALL", "All")) + Step6AConstants.salaryTypeLabels.map { FilterOption(it.first, it.second) },
                selectedIds = setOf(selectedSalaryType),
                defaultOptionId = "ALL",
                multiSelect = false,
                testTag = "employees_filter_salary_type"
            ),
            FilterSpec(
                key = "sort",
                label = "Sort",
                options = listOf(
                    FilterOption("NAME_ASC", "Name A–Z"),
                    FilterOption("PAY_DESC", "Highest Pay"),
                    FilterOption("JOINED_DESC", "Newest Joined"),
                    FilterOption("CODE_ASC", "Employee ID")
                ),
                selectedIds = setOf(selectedSort),
                defaultOptionId = "NAME_ASC",
                multiSelect = false,
                testTag = "employees_filter_sort"
            )
        )
    }

    val filteredEmployees = remember(employees, searchQuery, selectedStatus, selectedDept, selectedSalaryType, selectedSort) {
        val q = searchQuery.trim().lowercase()
        employees
            .filter { !it.isDeleted }
            .filter { emp ->
                if (q.isNotEmpty()) {
                    emp.fullName.lowercase().contains(q) ||
                        emp.employeeCode.lowercase().contains(q) ||
                        emp.role.lowercase().contains(q) ||
                        emp.department.lowercase().contains(q) ||
                        emp.phone.contains(q)
                } else true
            }
            .filter { emp -> selectedStatus == "ALL" || emp.status == selectedStatus }
            .filter { emp -> selectedDept == "ALL" || emp.department.equals(selectedDept, ignoreCase = true) }
            .filter { emp -> selectedSalaryType == "ALL" || emp.salaryType == selectedSalaryType }
            .let { list ->
                when (selectedSort) {
                    "PAY_DESC" -> list.sortedByDescending { it.monthlyGrossPaise }
                    "JOINED_DESC" -> list.sortedByDescending { it.joiningDateMs }
                    "CODE_ASC" -> list.sortedBy { it.employeeCode }
                    else -> list.sortedBy { it.fullName.lowercase() }
                }
            }
    }

    val estimatedPayrollPaise = remember(filteredEmployees) {
        SalaryStructureCalculator.estimatedMonthlyPayrollPaise(filteredEmployees)
    }
    val totalsSummary = remember(filteredEmployees.size, estimatedPayrollPaise, hideAmounts, decimals) {
        val countLabel = if (filteredEmployees.size == 1) "1 employee" else "${filteredEmployees.size} employees"
        val payrollLabel = if (hideAmounts) "₹ •••••" else Money(estimatedPayrollPaise).formatIndian(decimals = decimals)
        "$countLabel, monthly payroll $payrollLabel"
    }

    val activeCount = remember(employees) { employees.count { !it.isDeleted && it.status == Step6AConstants.STATUS_ACTIVE } }
    val inactiveCount = remember(employees) { employees.count { !it.isDeleted && it.status != Step6AConstants.STATUS_ACTIVE } }
    val monthlyPayrollStr = if (hideAmounts) "₹ •••••" else Money(estimatedPayrollPaise).formatIndian(decimals = decimals)

    Box(modifier = modifier.fillMaxSize()) {
        val listBottomPad = vanijyaTabListBottomPadding(extraFabSpace = true)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("staff_employees_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = listBottomPad),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    accentTint = VioletPrimary,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    StatGrid(
                        columns = 3,
                        items = listOf(
                            StatGridItem("Active", "$activeCount", EmeraldPrimary, testTag = "employees_stat_active"),
                            StatGridItem("Inactive", "$inactiveCount", MaterialTheme.colorScheme.onSurfaceVariant, testTag = "employees_stat_inactive"),
                            StatGridItem("Monthly", monthlyPayrollStr, VioletPrimary, testTag = "employees_stat_monthly")
                        ),
                        testTag = "employees_summary_stat_grid"
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, ID, role or phone") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search employees") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    colors = vanijyaTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employees_search_field")
                )
            }

            item {
                FilterBar(
                    filters = filterSpecs,
                    onFilterChange = { key, selected ->
                        val picked = selected.firstOrNull() ?: return@FilterBar
                        when (key) {
                            "status" -> selectedStatus = picked
                            "dept" -> selectedDept = picked
                            "salary_type" -> selectedSalaryType = picked
                            "sort" -> selectedSort = picked
                        }
                    },
                    onClearAll = {
                        selectedStatus = "ALL"
                        selectedDept = "ALL"
                        selectedSalaryType = "ALL"
                        selectedSort = "NAME_ASC"
                    },
                    resultSummary = totalsSummary,
                    testTagPrefix = "employees",
                    onOpenFilterSheet = { showFilterSheet = true }
                )
            }

            if (filteredEmployees.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Default.People,
                        title = if (employees.isEmpty()) "No employees added yet" else "No matching employees",
                        description = if (employees.isEmpty()) {
                            "Add your staff members with job details, salary structure, and documents."
                        } else {
                            "Try clearing filters or adjusting your search query."
                        },
                        actionLabel = if (employees.isEmpty()) "Add Employee" else null,
                        onActionClick = if (employees.isEmpty()) onAddEmployee else null,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            } else {
                items(filteredEmployees, key = { it.id }) { emp ->
                    EmployeeListCard(
                        employee = emp,
                        hideAmounts = hideAmounts,
                        decimals = decimals,
                        onClick = { onOpenEmployee(emp) }
                    )
                }
            }
        }

        VanijyaExtendedFab(
            onClick = onAddEmployee,
            icon = Icons.Default.PersonAdd,
            text = "Add Employee",
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .vanijyaFabInsets()
                .testTag("staff_add_employee_fab")
        )
    }

    if (showFilterSheet) {
        FilterSheet(
            title = "Filter Employees",
            filters = filterSpecs,
            onApply = { map ->
                selectedStatus = map["status"]?.firstOrNull() ?: "ALL"
                selectedDept = map["dept"]?.firstOrNull() ?: "ALL"
                selectedSalaryType = map["salary_type"]?.firstOrNull() ?: "ALL"
                selectedSort = map["sort"]?.firstOrNull() ?: "NAME_ASC"
            },
            onReset = {
                selectedStatus = "ALL"
                selectedDept = "ALL"
                selectedSalaryType = "ALL"
                selectedSort = "NAME_ASC"
            },
            onDismiss = { showFilterSheet = false },
            testTagPrefix = "employees"
        )
    }
}

@Composable
private fun EmployeeListCard(
    employee: EmployeeEntity,
    hideAmounts: Boolean,
    decimals: Int,
    onClick: () -> Unit
) {
    val isActive = employee.status == Step6AConstants.STATUS_ACTIVE
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("employee_card_${employee.id}"),
        cornerRadius = 22.dp,
        accentTint = if (isActive) VioletPrimary else CoralError,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmployeeAvatar(
                name = employee.fullName,
                photoUri = employee.photoUri,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = employee.fullName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusChip(
                        text = if (isActive) "Active" else "Inactive",
                        color = if (isActive) EmeraldPrimary else CoralError
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(employee.role.ifBlank { employee.department })
                        if (employee.employeeCode.isNotBlank()) append(" • ${employee.employeeCode}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (employee.phone.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = employee.phone,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = employee.department,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${Step6AConstants.salaryTypeLabel(employee.salaryType)} • ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        AmountText(
                            amount = Money(if (employee.monthlyGrossPaise > 0L) employee.monthlyGrossPaise else employee.basicPayPaise),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            decimals = decimals,
                            masked = hideAmounts
                        )
                    }
                }
            }
        }
    }
}
