package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.core.model.AttendanceCalculator
import com.example.core.model.Step6AConstants
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.UUID

data class AttendanceMutationUndoSnapshot(
    val previousRecord: AttendanceEntity?,
    val savedRecordId: String,
    val dateKey: Int,
    val employeeId: String
)

@Dao
interface Step6ADao {

    // =========================================================================
    // OBSERVERS
    // =========================================================================

    @Query("SELECT * FROM employee WHERE company_id = :companyId AND is_deleted = 0 ORDER BY full_name ASC")
    fun observeEmployees(companyId: String): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employee WHERE company_id = :companyId AND is_deleted = 0 ORDER BY full_name ASC")
    suspend fun getEmployeesNow(companyId: String): List<EmployeeEntity>

    @Query("SELECT * FROM employee WHERE id = :employeeId AND is_deleted = 0 LIMIT 1")
    suspend fun getEmployeeById(employeeId: String): EmployeeEntity?

    @Query("SELECT * FROM employee_document WHERE company_id = :companyId AND is_deleted = 0 ORDER BY created_at DESC")
    fun observeEmployeeDocuments(companyId: String): Flow<List<EmployeeDocumentEntity>>

    @Query("SELECT * FROM employee_document WHERE employee_id = :employeeId AND is_deleted = 0 ORDER BY created_at DESC")
    suspend fun getDocumentsForEmployeeNow(employeeId: String): List<EmployeeDocumentEntity>

    @Query("SELECT * FROM salary_structure WHERE company_id = :companyId AND is_deleted = 0 ORDER BY effective_from_ms DESC, created_at DESC")
    fun observeSalaryStructures(companyId: String): Flow<List<SalaryStructureEntity>>

    @Query("SELECT * FROM salary_structure WHERE employee_id = :employeeId AND is_deleted = 0 ORDER BY effective_from_ms DESC, created_at DESC")
    suspend fun getSalaryStructuresForEmployeeNow(employeeId: String): List<SalaryStructureEntity>

    @Query("SELECT * FROM attendance WHERE company_id = :companyId AND is_deleted = 0 ORDER BY date_key DESC, updated_at DESC")
    fun observeAttendance(companyId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE company_id = :companyId AND date_key = :dateKey AND is_deleted = 0")
    suspend fun getAttendanceForDateNow(companyId: String, dateKey: Int): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE company_id = :companyId AND employee_id = :employeeId AND date_key = :dateKey AND is_deleted = 0 LIMIT 1")
    suspend fun getAttendanceForEmployeeOnDate(companyId: String, employeeId: String, dateKey: Int): AttendanceEntity?

    @Query("SELECT * FROM attendance WHERE company_id = :companyId AND month_key = :monthKey AND is_deleted = 0")
    suspend fun getAttendanceForMonthNow(companyId: String, monthKey: String): List<AttendanceEntity>

    @Query("SELECT * FROM leave_type WHERE company_id = :companyId AND is_deleted = 0 ORDER BY sort_order ASC, name ASC")
    fun observeLeaveTypes(companyId: String): Flow<List<LeaveTypeEntity>>

    @Query("SELECT * FROM leave_type WHERE company_id = :companyId AND is_deleted = 0 ORDER BY sort_order ASC, name ASC")
    suspend fun getLeaveTypesNow(companyId: String): List<LeaveTypeEntity>

    @Query("SELECT * FROM leave_balance WHERE company_id = :companyId AND is_deleted = 0 ORDER BY year_number DESC")
    fun observeLeaveBalances(companyId: String): Flow<List<LeaveBalanceEntity>>

    @Query("SELECT * FROM leave_balance WHERE company_id = :companyId AND employee_id = :employeeId AND leave_type_id = :leaveTypeId AND year_number = :yearNumber AND is_deleted = 0 LIMIT 1")
    suspend fun getLeaveBalanceNow(
        companyId: String,
        employeeId: String,
        leaveTypeId: String,
        yearNumber: Int
    ): LeaveBalanceEntity?

    @Query("SELECT * FROM leave_balance WHERE company_id = :companyId AND employee_id = :employeeId AND year_number = :yearNumber AND is_deleted = 0")
    suspend fun getEmployeeLeaveBalancesForYearNow(
        companyId: String,
        employeeId: String,
        yearNumber: Int
    ): List<LeaveBalanceEntity>

    @Query("SELECT * FROM leave_request WHERE company_id = :companyId AND is_deleted = 0 ORDER BY start_date_key DESC, created_at DESC")
    fun observeLeaveRequests(companyId: String): Flow<List<LeaveRequestEntity>>

    @Query("SELECT * FROM holiday WHERE company_id = :companyId AND is_deleted = 0 ORDER BY date_key ASC")
    fun observeHolidays(companyId: String): Flow<List<HolidayEntity>>

    @Query("SELECT * FROM holiday WHERE company_id = :companyId AND is_deleted = 0 ORDER BY date_key ASC")
    suspend fun getHolidaysNow(companyId: String): List<HolidayEntity>

    // =========================================================================
    // LOW-LEVEL UPSERTS / UPDATES
    // =========================================================================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployee(entity: EmployeeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployeeDocument(entity: EmployeeDocumentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployeeDocuments(entities: List<EmployeeDocumentEntity>)

    @Query("UPDATE employee_document SET is_deleted = 1, updated_at = :nowMs WHERE id = :docId")
    suspend fun softDeleteEmployeeDocument(docId: String, nowMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSalaryStructure(entity: SalaryStructureEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(entity: AttendanceEntity)

    @Query("UPDATE attendance SET is_deleted = 1, updated_at = :nowMs WHERE id = :attendanceId")
    suspend fun softDeleteAttendance(attendanceId: String, nowMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaveType(entity: LeaveTypeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaveTypes(entities: List<LeaveTypeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaveBalance(entity: LeaveBalanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLeaveRequest(entity: LeaveRequestEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHoliday(entity: HolidayEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHolidays(entities: List<HolidayEntity>)

    @Query("UPDATE holiday SET is_deleted = 1, updated_at = :nowMs WHERE id = :holidayId")
    suspend fun softDeleteHoliday(holidayId: String, nowMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogInternal(log: AuditLogEntity)

    // =========================================================================
    // SEEDING
    // =========================================================================

    @Transaction
    suspend fun seedDefaultLeaveTypesIfEmpty(companyId: String) {
        if (companyId.isBlank()) return
        val existing = getLeaveTypesNow(companyId)
        if (existing.isNotEmpty()) return
        val now = System.currentTimeMillis()
        val seeded = Step6AConstants.defaultLeaveTypes.map { spec ->
            LeaveTypeEntity(
                id = "${companyId}_leave_${spec.key}",
                companyId = companyId,
                name = spec.name,
                code = spec.code,
                yearlyQuotaDaysX10 = spec.quotaDaysX10,
                isPaid = spec.isPaid,
                isSystemDefault = true,
                sortOrder = spec.sortOrder,
                isActive = true,
                createdAt = now,
                updatedAt = now,
                isDeleted = false
            )
        }
        upsertLeaveTypes(seeded)
    }

    // =========================================================================
    // TRANSACTIONAL EMPLOYEE & VERSIONED SALARY STRUCTURE WRITES
    // =========================================================================

    @Transaction
    suspend fun saveEmployeeWithSalaryAndDocsInTransaction(
        employee: EmployeeEntity,
        salaryStructure: SalaryStructureEntity,
        documents: List<EmployeeDocumentEntity>,
        userId: String,
        userName: String
    ): EmployeeEntity {
        val now = System.currentTimeMillis()
        seedDefaultLeaveTypesIfEmpty(employee.companyId)

        val existingEmp = getEmployeeById(employee.id)
        val existingStructures = getSalaryStructuresForEmployeeNow(employee.id)
        val latestStruct = existingStructures.firstOrNull()

        val salaryChanged = latestStruct == null ||
            latestStruct.salaryType != salaryStructure.salaryType ||
            latestStruct.basicPayPaise != salaryStructure.basicPayPaise ||
            latestStruct.allowancesJson != salaryStructure.allowancesJson ||
            latestStruct.deductionsJson != salaryStructure.deductionsJson ||
            latestStruct.grossPayPaise != salaryStructure.grossPayPaise ||
            latestStruct.totalDeductionsPaise != salaryStructure.totalDeductionsPaise ||
            latestStruct.netPayPaise != salaryStructure.netPayPaise ||
            latestStruct.effectiveFromMs != salaryStructure.effectiveFromMs

        if (salaryChanged) {
            // Always insert a new versioned salary_structure record so old payslips remain intact
            val versioned = salaryStructure.copy(
                id = if (latestStruct == null || latestStruct.id == salaryStructure.id) {
                    UUID.randomUUID().toString()
                } else {
                    salaryStructure.id
                },
                companyId = employee.companyId,
                employeeId = employee.id,
                createdAt = now,
                updatedAt = now,
                isDeleted = false
            )
            upsertSalaryStructure(versioned)
        }

        val syncedEmployee = employee.copy(
            salaryType = salaryStructure.salaryType,
            basicPayPaise = salaryStructure.basicPayPaise,
            monthlyGrossPaise = salaryStructure.grossPayPaise,
            monthlyNetPaise = salaryStructure.netPayPaise,
            createdAt = existingEmp?.createdAt ?: now,
            updatedAt = now,
            isDeleted = false
        )
        upsertEmployee(syncedEmployee)

        if (documents.isNotEmpty()) {
            upsertEmployeeDocuments(
                documents.map { doc ->
                    doc.copy(
                        companyId = employee.companyId,
                        employeeId = employee.id,
                        updatedAt = now,
                        isDeleted = false
                    )
                }
            )
        }

        // Ensure current-year leave balances exist for all active leave types
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val leaveTypes = getLeaveTypesNow(employee.companyId).filter { it.isActive }
        leaveTypes.forEach { lt ->
            val existingBal = getLeaveBalanceNow(employee.companyId, employee.id, lt.id, currentYear)
            if (existingBal == null) {
                upsertLeaveBalance(
                    LeaveBalanceEntity(
                        id = "${employee.companyId}_${employee.id}_${lt.id}_$currentYear",
                        companyId = employee.companyId,
                        employeeId = employee.id,
                        leaveTypeId = lt.id,
                        yearNumber = currentYear,
                        allocatedDaysX10 = lt.yearlyQuotaDaysX10,
                        usedDaysX10 = 0,
                        carryForwardDaysX10 = 0,
                        updatedAt = now,
                        isDeleted = false
                    )
                )
            }
        }

        insertAuditLogInternal(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = employee.companyId,
                userId = userId,
                userName = userName,
                action = if (existingEmp == null) "CREATE_EMPLOYEE" else "UPDATE_EMPLOYEE",
                entityType = "employee",
                entityId = syncedEmployee.id,
                summary = "${if (existingEmp == null) "Added" else "Updated"} employee ${syncedEmployee.fullName} (${syncedEmployee.employeeCode})",
                createdAt = now,
                updatedAt = now
            )
        )
        return syncedEmployee
    }

    @Transaction
    suspend fun toggleEmployeeStatusInTransaction(
        employeeId: String,
        newStatus: String,
        userId: String,
        userName: String
    ) {
        val emp = getEmployeeById(employeeId) ?: return
        val now = System.currentTimeMillis()
        upsertEmployee(emp.copy(status = newStatus, updatedAt = now))
        insertAuditLogInternal(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = emp.companyId,
                userId = userId,
                userName = userName,
                action = "EMPLOYEE_STATUS_CHANGE",
                entityType = "employee",
                entityId = emp.id,
                summary = "Marked ${emp.fullName} as $newStatus",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    @Transaction
    suspend fun deleteEmployeeInTransaction(
        employeeId: String,
        userId: String,
        userName: String
    ) {
        val emp = getEmployeeById(employeeId) ?: return
        val now = System.currentTimeMillis()
        upsertEmployee(emp.copy(isDeleted = true, updatedAt = now))
        insertAuditLogInternal(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = emp.companyId,
                userId = userId,
                userName = userName,
                action = "DELETE_EMPLOYEE",
                entityType = "employee",
                entityId = emp.id,
                summary = "Deleted employee ${emp.fullName} (${emp.employeeCode})",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    // =========================================================================
    // TRANSACTIONAL ATTENDANCE & LEAVE BALANCE ADJUSTMENT
    // =========================================================================

    private suspend fun adjustPaidLeaveBalanceInternal(
        companyId: String,
        employeeId: String,
        leaveTypeId: String,
        yearNumber: Int,
        deltaUsedDaysX10: Int,
        nowMs: Long
    ) {
        if (deltaUsedDaysX10 == 0) return
        val leaveTypes = getLeaveTypesNow(companyId).filter { it.isActive }
        val targetType = leaveTypes.firstOrNull { it.id == leaveTypeId }
            ?: leaveTypes.firstOrNull { it.isPaid }
            ?: return
        val existing = getLeaveBalanceNow(companyId, employeeId, targetType.id, yearNumber)
        if (existing == null) {
            upsertLeaveBalance(
                LeaveBalanceEntity(
                    id = "${companyId}_${employeeId}_${targetType.id}_$yearNumber",
                    companyId = companyId,
                    employeeId = employeeId,
                    leaveTypeId = targetType.id,
                    yearNumber = yearNumber,
                    allocatedDaysX10 = targetType.yearlyQuotaDaysX10,
                    usedDaysX10 = deltaUsedDaysX10.coerceAtLeast(0),
                    carryForwardDaysX10 = 0,
                    updatedAt = nowMs,
                    isDeleted = false
                )
            )
        } else {
            upsertLeaveBalance(
                existing.copy(
                    usedDaysX10 = (existing.usedDaysX10 + deltaUsedDaysX10).coerceAtLeast(0),
                    updatedAt = nowMs
                )
            )
        }
    }

    @Transaction
    suspend fun markAttendanceInTransaction(
        companyId: String,
        employeeId: String,
        dateKey: Int,
        status: String,
        leaveTypeId: String = "",
        checkInTime: String = "",
        checkOutTime: String = "",
        overtimeMinutes: Int = 0,
        note: String = "",
        userId: String = "",
        userName: String = ""
    ): AttendanceMutationUndoSnapshot {
        val now = System.currentTimeMillis()
        seedDefaultLeaveTypesIfEmpty(companyId)
        val year = dateKey / 10000
        val monthKey = Step6AConstants.monthKeyFromDateKey(dateKey)
        val dateMs = Step6AConstants.dateKeyToEpochMs(dateKey)
        val previous = getAttendanceForEmployeeOnDate(companyId, employeeId, dateKey)

        // Reverse previous PAID_LEAVE deduction if status or leaveType changed
        val wasPaidLeave = previous != null && previous.status == Step6AConstants.ATT_PAID_LEAVE
        val isNowPaidLeave = status == Step6AConstants.ATT_PAID_LEAVE

        val resolvedLeaveTypeId = if (isNowPaidLeave) {
            leaveTypeId.ifBlank {
                getLeaveTypesNow(companyId).firstOrNull { it.isActive && it.isPaid }?.id.orEmpty()
            }
        } else ""

        if (wasPaidLeave && (!isNowPaidLeave || previous!!.leaveTypeId != resolvedLeaveTypeId)) {
            adjustPaidLeaveBalanceInternal(
                companyId = companyId,
                employeeId = employeeId,
                leaveTypeId = previous!!.leaveTypeId,
                yearNumber = year,
                deltaUsedDaysX10 = -10,
                nowMs = now
            )
        }
        if (isNowPaidLeave && (!wasPaidLeave || previous!!.leaveTypeId != resolvedLeaveTypeId)) {
            adjustPaidLeaveBalanceInternal(
                companyId = companyId,
                employeeId = employeeId,
                leaveTypeId = resolvedLeaveTypeId,
                yearNumber = year,
                deltaUsedDaysX10 = 10,
                nowMs = now
            )
        }

        val recordId = previous?.id ?: "${companyId}_${employeeId}_$dateKey"
        val updated = AttendanceEntity(
            id = recordId,
            companyId = companyId,
            employeeId = employeeId,
            attendanceDateMs = dateMs,
            dateKey = dateKey,
            monthKey = monthKey,
            status = status,
            leaveTypeId = resolvedLeaveTypeId,
            checkInTime = checkInTime.trim(),
            checkOutTime = checkOutTime.trim(),
            overtimeMinutes = overtimeMinutes.coerceAtLeast(0),
            note = note.trim(),
            createdAt = previous?.createdAt ?: now,
            updatedAt = now,
            isDeleted = false
        )
        upsertAttendance(updated)

        return AttendanceMutationUndoSnapshot(
            previousRecord = previous,
            savedRecordId = recordId,
            dateKey = dateKey,
            employeeId = employeeId
        )
    }

    @Transaction
    suspend fun undoAttendanceMutationInTransaction(
        companyId: String,
        snapshot: AttendanceMutationUndoSnapshot
    ) {
        val now = System.currentTimeMillis()
        val year = snapshot.dateKey / 10000
        val current = getAttendanceForEmployeeOnDate(companyId, snapshot.employeeId, snapshot.dateKey)

        // Reverse current PAID_LEAVE if any
        if (current != null && current.status == Step6AConstants.ATT_PAID_LEAVE) {
            adjustPaidLeaveBalanceInternal(
                companyId = companyId,
                employeeId = snapshot.employeeId,
                leaveTypeId = current.leaveTypeId,
                yearNumber = year,
                deltaUsedDaysX10 = -10,
                nowMs = now
            )
        }
        val prev = snapshot.previousRecord
        if (prev == null) {
            softDeleteAttendance(snapshot.savedRecordId, now)
        } else {
            if (prev.status == Step6AConstants.ATT_PAID_LEAVE) {
                adjustPaidLeaveBalanceInternal(
                    companyId = companyId,
                    employeeId = snapshot.employeeId,
                    leaveTypeId = prev.leaveTypeId,
                    yearNumber = year,
                    deltaUsedDaysX10 = 10,
                    nowMs = now
                )
            }
            upsertAttendance(prev.copy(updatedAt = now, isDeleted = false))
        }
    }

    /**
     * Marks all ACTIVE employees as PRESENT for [dateKey].
     * Preserves any employee who already has an explicit record (unless [overwriteExisting] is true),
     * and creates 1 record per active employee who is not yet marked.
     * Returns the count of employees newly marked Present.
     */
    @Transaction
    suspend fun markAllPresentInTransaction(
        companyId: String,
        dateKey: Int,
        overwriteExisting: Boolean = false,
        userId: String = "",
        userName: String = ""
    ): Int {
        val now = System.currentTimeMillis()
        val activeEmployees = getEmployeesNow(companyId).filter { it.status == Step6AConstants.STATUS_ACTIVE }
        val existingForDay = getAttendanceForDateNow(companyId, dateKey).associateBy { it.employeeId }
        val monthKey = Step6AConstants.monthKeyFromDateKey(dateKey)
        val dateMs = Step6AConstants.dateKeyToEpochMs(dateKey)
        val year = dateKey / 10000

        var count = 0
        activeEmployees.forEach { emp ->
            val existing = existingForDay[emp.id]
            if (existing != null && !overwriteExisting) {
                return@forEach
            }
            if (existing != null && existing.status == Step6AConstants.ATT_PAID_LEAVE) {
                adjustPaidLeaveBalanceInternal(
                    companyId = companyId,
                    employeeId = emp.id,
                    leaveTypeId = existing.leaveTypeId,
                    yearNumber = year,
                    deltaUsedDaysX10 = -10,
                    nowMs = now
                )
            }
            val record = AttendanceEntity(
                id = existing?.id ?: "${companyId}_${emp.id}_$dateKey",
                companyId = companyId,
                employeeId = emp.id,
                attendanceDateMs = dateMs,
                dateKey = dateKey,
                monthKey = monthKey,
                status = Step6AConstants.ATT_PRESENT,
                leaveTypeId = "",
                checkInTime = existing?.checkInTime.orEmpty(),
                checkOutTime = existing?.checkOutTime.orEmpty(),
                overtimeMinutes = existing?.overtimeMinutes ?: 0,
                note = existing?.note.orEmpty(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                isDeleted = false
            )
            upsertAttendance(record)
            count++
        }

        if (count > 0) {
            insertAuditLogInternal(
                AuditLogEntity(
                    id = UUID.randomUUID().toString(),
                    companyId = companyId,
                    userId = userId,
                    userName = userName,
                    action = "MARK_ALL_PRESENT",
                    entityType = "attendance",
                    entityId = "$dateKey",
                    summary = "Marked $count active employee(s) Present on ${Step6AConstants.formatDateKey(dateKey)}",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        return count
    }

    // =========================================================================
    // TRANSACTIONAL LEAVE TYPES, REQUESTS & HOLIDAYS
    // =========================================================================

    @Transaction
    suspend fun saveLeaveTypeInTransaction(leaveType: LeaveTypeEntity) {
        val now = System.currentTimeMillis()
        upsertLeaveType(leaveType.copy(updatedAt = now, isDeleted = false))
        // Ensure active employees get a leave_balance row for current year if missing
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val employees = getEmployeesNow(leaveType.companyId)
        employees.forEach { emp ->
            val existing = getLeaveBalanceNow(leaveType.companyId, emp.id, leaveType.id, currentYear)
            if (existing == null) {
                upsertLeaveBalance(
                    LeaveBalanceEntity(
                        id = "${leaveType.companyId}_${emp.id}_${leaveType.id}_$currentYear",
                        companyId = leaveType.companyId,
                        employeeId = emp.id,
                        leaveTypeId = leaveType.id,
                        yearNumber = currentYear,
                        allocatedDaysX10 = leaveType.yearlyQuotaDaysX10,
                        usedDaysX10 = 0,
                        carryForwardDaysX10 = 0,
                        updatedAt = now,
                        isDeleted = false
                    )
                )
            } else {
                upsertLeaveBalance(
                    existing.copy(
                        allocatedDaysX10 = leaveType.yearlyQuotaDaysX10,
                        updatedAt = now
                    )
                )
            }
        }
    }

    @Transaction
    suspend fun saveLeaveRequestInTransaction(
        request: LeaveRequestEntity,
        userId: String = "",
        userName: String = ""
    ) {
        val now = System.currentTimeMillis()
        upsertLeaveRequest(request.copy(updatedAt = now, isDeleted = false))

        if (request.status == Step6AConstants.LEAVE_REQ_APPROVED) {
            // Mark attendance day-by-day across start..end (skipping weekly-off/holiday) and update leave_balance
            val emp = getEmployeeById(request.employeeId)
            val holidays = getHolidaysNow(request.companyId).associateBy { it.dateKey }
            val startCal = Calendar.getInstance().apply {
                timeInMillis = Step6AConstants.dateKeyToEpochMs(request.startDateKey)
            }
            val endKey = request.endDateKey.coerceAtLeast(request.startDateKey)
            var guard = 0
            while (guard < 60) {
                val dk = Step6AConstants.toDateKey(startCal.timeInMillis)
                if (dk > endKey) break
                val isSkip = holidays.containsKey(dk) || (emp != null && AttendanceCalculator.isWeeklyOff(emp, dk))
                if (!isSkip) {
                    markAttendanceInTransaction(
                        companyId = request.companyId,
                        employeeId = request.employeeId,
                        dateKey = dk,
                        status = if (request.isPaid) Step6AConstants.ATT_PAID_LEAVE else Step6AConstants.ATT_UNPAID_LEAVE,
                        leaveTypeId = if (request.isPaid) request.leaveTypeId else "",
                        note = request.reason.ifBlank { request.leaveTypeName },
                        userId = userId,
                        userName = userName
                    )
                }
                startCal.add(Calendar.DAY_OF_MONTH, 1)
                guard++
            }
        }

        insertAuditLogInternal(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                companyId = request.companyId,
                userId = userId,
                userName = userName,
                action = "LEAVE_REQUEST_${request.status}",
                entityType = "leave_request",
                entityId = request.id,
                summary = "${request.employeeName}: ${request.leaveTypeName} (${Step6AConstants.formatDaysX10(request.daysX10)}d) — ${request.status}",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    @Transaction
    suspend fun saveHolidayInTransaction(holiday: HolidayEntity) {
        val now = System.currentTimeMillis()
        upsertHoliday(holiday.copy(updatedAt = now, isDeleted = false))
    }

    @Transaction
    suspend fun importIndianHolidaysInTransaction(companyId: String, year: Int): Int {
        val now = System.currentTimeMillis()
        val existingDateKeys = getHolidaysNow(companyId).map { it.dateKey }.toSet()
        val toInsert = Step6AConstants.indianPublicHolidayPresets(year).mapNotNull { preset ->
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, preset.month)
                set(Calendar.DAY_OF_MONTH, preset.day)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val dk = Step6AConstants.toDateKey(cal.timeInMillis)
            if (existingDateKeys.contains(dk)) null
            else HolidayEntity(
                id = "${companyId}_hol_$dk",
                companyId = companyId,
                holidayDateMs = cal.timeInMillis,
                dateKey = dk,
                yearNumber = year,
                name = preset.name,
                holidayType = preset.type,
                notes = "Standard Indian Public Holiday",
                createdAt = now,
                updatedAt = now,
                isDeleted = false
            )
        }
        if (toInsert.isNotEmpty()) {
            upsertHolidays(toInsert)
        }
        return toInsert.size
    }

    // =========================================================================
    // FACTORY WIPE HELPERS
    // =========================================================================

    @Query("DELETE FROM employee_document")
    suspend fun clearEmployeeDocuments()

    @Query("DELETE FROM salary_structure")
    suspend fun clearSalaryStructures()

    @Query("DELETE FROM attendance")
    suspend fun clearAttendance()

    @Query("DELETE FROM leave_request")
    suspend fun clearLeaveRequests()

    @Query("DELETE FROM leave_balance")
    suspend fun clearLeaveBalances()

    @Query("DELETE FROM leave_type")
    suspend fun clearLeaveTypes()

    @Query("DELETE FROM holiday")
    suspend fun clearHolidays()

    @Query("DELETE FROM employee")
    suspend fun clearEmployees()
}
