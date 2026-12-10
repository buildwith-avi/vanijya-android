package com.example.feature.staff

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.database.AdvanceLoanEntity
import com.example.core.database.AdvanceRecoveryEntity
import com.example.core.database.AttendanceEntity
import com.example.core.database.AttendanceMutationUndoSnapshot
import com.example.core.database.BankAccountEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.EmployeeDocumentEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveRequestEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollPaymentEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.PayrollSettingEntity
import com.example.core.database.PayslipEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.SalaryStructureEntity
import com.example.core.model.Money
import com.example.core.model.StaffValidators
import com.example.core.model.Step6AConstants
import com.example.core.model.Step6BConstants
import com.example.core.pdf.PdfPrintSettings
import com.example.ui.theme.AmberSale
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.PurchaseBlue
import com.example.ui.theme.QuotationSlate
import com.example.ui.theme.VioletPrimary
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

data class StaffScreenData(
    val activeCompany: CompanyEntity? = null,
    val employees: List<EmployeeEntity> = emptyList(),
    val employeeDocuments: List<EmployeeDocumentEntity> = emptyList(),
    val salaryStructures: List<SalaryStructureEntity> = emptyList(),
    val attendanceRecords: List<AttendanceEntity> = emptyList(),
    val leaveTypes: List<LeaveTypeEntity> = emptyList(),
    val leaveBalances: List<LeaveBalanceEntity> = emptyList(),
    val leaveRequests: List<LeaveRequestEntity> = emptyList(),
    val holidays: List<HolidayEntity> = emptyList(),
    // Step 6B
    val payrollSettings: List<PayrollSettingEntity> = emptyList(),
    val payrollRuns: List<PayrollRunEntity> = emptyList(),
    val payrollLines: List<PayrollLineEntity> = emptyList(),
    val payrollPayments: List<PayrollPaymentEntity> = emptyList(),
    val advanceLoans: List<AdvanceLoanEntity> = emptyList(),
    val advanceRecoveries: List<AdvanceRecoveryEntity> = emptyList(),
    val payslips: List<PayslipEntity> = emptyList(),
    val bankAccounts: List<BankAccountEntity> = emptyList(),
    val roundingMode: RoundingModeOption = RoundingModeOption.NEAREST,
    val pdfPrintSettings: PdfPrintSettings = PdfPrintSettings()
)

data class StaffScreenCallbacks(
    val onSaveEmployee: (EmployeeEntity, SalaryStructureEntity, List<EmployeeDocumentEntity>, (EmployeeEntity) -> Unit) -> Unit = { e, _, _, cb -> cb(e) },
    val onToggleEmployeeStatus: (String, String, () -> Unit) -> Unit = { _, _, cb -> cb() },
    val onDeleteEmployee: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveEmployeeDocument: (EmployeeDocumentEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onDeleteEmployeeDocument: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onMarkAttendance: (
        employeeId: String,
        dateKey: Int,
        status: String,
        leaveTypeId: String,
        checkInTime: String,
        checkOutTime: String,
        overtimeMinutes: Int,
        note: String,
        onSaved: (AttendanceMutationUndoSnapshot?) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, cb -> cb(null) },
    val onUndoAttendance: (AttendanceMutationUndoSnapshot) -> Unit = {},
    val onMarkAllPresent: (Int, Boolean, (Int) -> Unit) -> Unit = { _, _, cb -> cb(0) },
    val onSaveLeaveType: (LeaveTypeEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveLeaveRequest: (LeaveRequestEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onSaveHoliday: (HolidayEntity, () -> Unit) -> Unit = { _, cb -> cb() },
    val onDeleteHoliday: (String, () -> Unit) -> Unit = { _, cb -> cb() },
    val onImportIndianHolidays: (Int, (Int) -> Unit) -> Unit = { _, cb -> cb(0) },
    // Step 6B
    val onRunDraftPayroll: (year: Int, month1Based: Int, onDone: (PayrollRunEntity?) -> Unit) -> Unit = { _, _, cb -> cb(null) },
    val onUpdatePayrollLine: (PayrollLineEntity, (PayrollRunEntity?) -> Unit) -> Unit = { _, cb -> cb(null) },
    val onApprovePayrollRun: (String, (PayrollRunEntity?) -> Unit) -> Unit = { _, cb -> cb(null) },
    val onUnlockPayrollRun: (String, String, (PayrollRunEntity?) -> Unit) -> Unit = { _, _, cb -> cb(null) },
    val onRecordSalaryPayment: (
        lineId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String,
        onDone: (PayrollPaymentEntity?) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, cb -> cb(null) },
    val onPayWholePayrollRun: (
        runId: String,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String,
        onDone: (Int) -> Unit
    ) -> Unit = { _, _, _, _, _, _, cb -> cb(0) },
    val onReverseSalaryPayment: (paymentId: String, reason: String, onDone: (Boolean) -> Unit) -> Unit = { _, _, cb -> cb(false) },
    val onSaveAdvanceLoan: (AdvanceLoanEntity, (AdvanceLoanEntity) -> Unit) -> Unit = { a, cb -> cb(a) },
    val onRecordManualAdvanceRepayment: (
        advanceLoanId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        repaymentDateMs: Long,
        referenceNo: String,
        note: String,
        onDone: (AdvanceRecoveryEntity?) -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, cb -> cb(null) },
    val onUpdatePayslipPdfPath: (payslipId: String, pdfPath: String) -> Unit = { _, _ -> }
)

data class StaffShellProps(
    val data: StaffScreenData = StaffScreenData(),
    val callbacks: StaffScreenCallbacks = StaffScreenCallbacks()
)

object StaffColorTokens {
    fun colorForAttendanceStatus(status: String): Color = when (status.uppercase(Locale.US)) {
        Step6AConstants.ATT_PRESENT -> EmeraldPrimary
        Step6AConstants.ATT_ABSENT -> CoralError
        Step6AConstants.ATT_HALF_DAY -> AmberSale
        Step6AConstants.ATT_PAID_LEAVE -> PurchaseBlue
        Step6AConstants.ATT_UNPAID_LEAVE -> GoldPrimary
        Step6AConstants.ATT_HOLIDAY -> VioletPrimary
        Step6AConstants.ATT_WEEKLY_OFF -> QuotationSlate
        Step6AConstants.ATT_LATE -> AmberSale
        else -> QuotationSlate.copy(alpha = 0.72f)
    }

    fun monogramAccent(seed: String): Color {
        val palette = listOf(VioletPrimary, EmeraldPrimary, PurchaseBlue, AmberSale, GoldPrimary)
        val idx = (seed.hashCode() and Int.MAX_VALUE) % palette.size
        return palette[idx]
    }

    fun colorForPayrollStatus(status: String): Color = when (status.uppercase(Locale.US)) {
        Step6BConstants.RUN_PAID, Step6BConstants.PAY_PAID, Step6BConstants.ADVANCE_RECOVERED -> EmeraldPrimary
        Step6BConstants.RUN_APPROVED -> PurchaseBlue
        Step6BConstants.RUN_PARTIALLY_PAID, Step6BConstants.PAY_PARTIALLY_PAID, Step6BConstants.LINE_ON_HOLD -> AmberSale
        Step6BConstants.RUN_DRAFT, Step6BConstants.ADVANCE_ACTIVE -> VioletPrimary
        Step6BConstants.LINE_SKIPPED -> QuotationSlate
        else -> QuotationSlate
    }
}

object StaffSandboxFileHelper {

    fun photosDir(context: Context): File =
        File(context.filesDir, "employee_photos").apply { mkdirs() }

    fun docsDir(context: Context): File =
        File(context.filesDir, "employee_docs").apply { mkdirs() }

    fun createTempCameraPhotoUri(context: Context): Pair<File, Uri> {
        val file = File(photosDir(context), "emp_cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    /**
     * Copies & compresses a gallery/camera image URI into app sandbox `filesDir/employee_photos/`.
     * Returns the absolute sandbox file path (backup-ready).
     */
    fun saveCompressedPhotoFromUri(context: Context, sourceUri: Uri): String? {
        return runCatching {
            val input = context.contentResolver.openInputStream(sourceUri) ?: return null
            val rawBytes = input.use { it.readBytes() }
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            var sample = 1
            val maxDim = 512
            while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
            val outFile = File(photosDir(context), "emp_${UUID.randomUUID().toString().take(10)}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            bitmap.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    fun compressExistingCameraFile(file: File): String? {
        if (!file.exists() || file.length() == 0L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var sample = 1
            while (opts.outWidth / sample > 512 || opts.outHeight / sample > 512) {
                sample *= 2
            }
            val bmp = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return file.absolutePath
            FileOutputStream(file).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
            }
            bmp.recycle()
            file.absolutePath
        }.getOrDefault(file.absolutePath)
    }

    /**
     * Copies an arbitrary local document (PDF or image) into app sandbox `filesDir/employee_docs/`.
     * Returns Triple(absolutePath, displayName, sizeBytes).
     */
    fun copyDocumentToSandbox(context: Context, sourceUri: Uri): Triple<String, String, Long>? {
        return runCatching {
            var displayName = "Document_${System.currentTimeMillis()}"
            context.contentResolver.query(sourceUri, null, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && cursor.moveToFirst()) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                }
            }
            val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val outFile = File(docsDir(context), "${UUID.randomUUID().toString().take(8)}_$safeName")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            Triple(outFile.absolutePath, displayName, outFile.length())
        }.getOrNull()
    }

    fun shareEmployeeProfile(context: Context, employee: EmployeeEntity, hideAmounts: Boolean) {
        val text = buildString {
            appendLine("Employee Profile — ${employee.fullName}")
            appendLine("ID: ${employee.employeeCode}")
            if (employee.role.isNotBlank()) appendLine("Role: ${employee.role}")
            appendLine("Department: ${employee.department}")
            appendLine("Status: ${employee.status}")
            if (employee.phone.isNotBlank()) appendLine("Phone: ${employee.phone}")
            if (employee.email.isNotBlank()) appendLine("Email: ${employee.email}")
            appendLine("Shift: ${employee.shiftTiming}")
            appendLine("Weekly off: ${employee.weeklyOffDaysCsv.ifBlank { "None" }}")
            if (!hideAmounts) {
                appendLine("Salary (${Step6AConstants.salaryTypeLabel(employee.salaryType)}): ${Money(employee.monthlyNetPaise).formatIndian()}")
            }
            if (employee.panNumber.isNotBlank()) appendLine("PAN: ${StaffValidators.maskPan(employee.panNumber)}")
            if (employee.aadhaarNumber.isNotBlank()) appendLine("Aadhaar: ${StaffValidators.maskAadhaar(employee.aadhaarNumber)}")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Employee Profile: ${employee.fullName}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share employee profile").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openOrShareDocumentFile(context: Context, filePath: String, mimeType: String) {
        val file = File(filePath)
        if (!file.exists()) return
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Share document").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

@Composable
fun EmployeeAvatar(
    name: String,
    photoUri: String,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val accent = remember(name) { StaffColorTokens.monogramAccent(name) }
    val bitmap = remember(photoUri) {
        if (photoUri.isNotBlank()) {
            val f = File(photoUri)
            if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() else null
        } else null
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = StaffValidators.initials(name),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
        }
    }
}
