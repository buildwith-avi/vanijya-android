package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.VbkBackupEngine
import com.example.core.backup.VbkBackupOptions
import com.example.core.backup.VbkDestinationMode
import com.example.core.backup.VbkRestoreEngine
import com.example.core.backup.VbkRestoreMode
import com.example.core.database.AppPreferencesState
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.SalesDocTypes
import com.example.core.pdf.CompanyMediaProcessor
import com.example.core.pdf.GstAndPayrollReportPdfGenerators
import com.example.core.pdf.PayslipDocumentInput
import com.example.core.pdf.PdfCellAlign
import com.example.core.pdf.PdfLogoSize
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.PdfReportGroup
import com.example.core.pdf.PdfTableCell
import com.example.core.pdf.PdfTableColumn
import com.example.core.pdf.PdfTemplate
import com.example.core.pdf.ReportDataRow
import com.example.core.pdf.ReportPdfDocumentSpec
import com.example.core.pdf.ThermalAndReceiptPdfGenerator
import com.example.core.pdf.VanijyaDocumentPdfRouter
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.ZoomablePdfPreviewScreen
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileInputStream

/**
 * Verifies Change 3 (Logo & Signature on Every Printable Document):
 * - Signature white-background removal -> transparent PNG + margin trim
 * - Finger-drawn Bezier signature rendering
 * - Logo square / rounded-square crop + sandbox storage
 * - Monochrome thermal bitmap conversion (strictly black & white)
 * - PDF generation across templates & document types (Invoice, Quotation, Delivery Challan,
 *   Payment Receipt, Expense Voucher, Cash Voucher, Payslip, Thermal 80mm with logo ON & NO signature,
 *   Report PDF with logo + optional report signature) + PdfPrintSettings per-doc/report serialization
 * - Logo & signature survival across `.vbk` backup & restore
 * - Friendly "Add your logo and signature" chip in PDF Preview when branding is missing
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LogoSignaturePdfRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var logoFile: File
    private lateinit var signatureFile: File
    private lateinit var brandedCompany: CompanyEntity

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val now = 1_776_211_200_000L

        val rawLogo = Bitmap.createBitmap(240, 180, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(16, 128, 96))
        }
        logoFile = CompanyMediaProcessor.saveProcessedLogo(context, "comp_brand", rawLogo, roundedSquare = true)
        rawLogo.recycle()

        val strokes = listOf(
            listOf(20f to 100f, 80f to 40f, 140f to 90f, 220f to 50f, 290f to 85f)
        )
        val sigBmp = CompanyMediaProcessor.renderSignatureStrokesToBitmap(strokes, 400, 180)
        signatureFile = CompanyMediaProcessor.saveProcessedSignature(context, "comp_brand", sigBmp, alreadyTransparentPad = true)
        sigBmp.recycle()

        brandedCompany = CompanyEntity(
            id = "comp_brand",
            companyId = "comp_brand",
            businessName = "Shree Ganesh Traders",
            legalName = "Shree Ganesh Traders Pvt. Ltd.",
            address = "Plot 42, MIDC, Mumbai 400093",
            phone = "9820123456",
            email = "billing@shreeganesh.in",
            gstin = "27AABCS1429B1Z5",
            stateCode = "27",
            stateName = "Maharashtra",
            logoUri = logoFile.absolutePath,
            signatureUri = signatureFile.absolutePath,
            signatoryName = "Ramesh Kulkarni",
            signatoryDesignation = "Managing Partner",
            createdAt = now,
            updatedAt = now
        )
    }

    @Test
    fun mediaProcessor_transparentSignature_trimmedMargins_roundedLogo_andMonochromeThermal() {
        // 1. White paper photo with dark ink stroke in the centre
        val paper = Bitmap.createBitmap(300, 160, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
        }
        val c = Canvas(paper)
        val inkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 25, 80)
            strokeWidth = 8f
            style = Paint.Style.STROKE
        }
        c.drawLine(90f, 70f, 210f, 90f, inkPaint)

        val transparent = CompanyMediaProcessor.convertSignatureToTransparentPng(paper)
        paper.recycle()

        assertTrue("Signature width should be trimmed below 260px, got ${transparent.width}", transparent.width < 260)
        assertTrue("Signature height should be trimmed below 120px, got ${transparent.height}", transparent.height < 120)
        assertEquals("Corner background must be transparent (alpha == 0)", 0, Color.alpha(transparent.getPixel(0, 0)))
        transparent.recycle()

        // 2. Rounded square logo has transparent corners & sandbox path
        assertTrue(logoFile.exists())
        val loadedLogo = CompanyMediaProcessor.loadCompanyBitmapSafe(context, logoFile.absolutePath, 256)
        assertNotNull(loadedLogo)
        assertEquals(loadedLogo!!.width, loadedLogo.height)
        assertEquals(0, Color.alpha(loadedLogo.getPixel(0, 0)))

        // 3. Monochrome thermal bitmap contains ONLY pure black and pure white pixels
        val mono = CompanyMediaProcessor.toMonochromeThermalBitmap(loadedLogo)
        for (y in 0 until mono.height step 4) {
            for (x in 0 until mono.width step 4) {
                val px = mono.getPixel(x, y)
                assertTrue("Thermal pixel must be pure BLACK or WHITE", px == Color.BLACK || px == Color.WHITE)
            }
        }
        loadedLogo.recycle()
        mono.recycle()
    }

    @Test
    fun printSettings_jsonRoundTrip_andAllPrintableDocumentsGenerateValidPdfs() {
        val now = 1_776_211_200_000L

        val settings = PdfPrintSettings(
            showLogo = true,
            showSignature = true,
            logoSize = PdfLogoSize.LARGE,
            showLogoOnThermalReceipt = true,
            showLogoByDocType = mapOf(SalesDocTypes.ESTIMATE to false),
            showSignatureByDocType = mapOf(SalesDocTypes.DELIVERY_CHALLAN to true, PdfPrintSettings.DOC_TYPE_PAYSLIP to true),
            showSignatureByReportGroup = mapOf(PdfReportGroup.SALES_BILLING.key to true)
        )
        // Verify JSON serialization round-trip preserves all new branding toggles
        val restoredSettings = PdfPrintSettings.fromJsonString(settings.toJsonString())
        assertEquals(PdfLogoSize.LARGE, restoredSettings.logoSize)
        assertTrue(restoredSettings.showLogoOnThermalReceipt)
        assertFalse(restoredSettings.shouldShowLogoFor(SalesDocTypes.ESTIMATE))
        assertTrue(restoredSettings.shouldShowLogoFor(SalesDocTypes.TAX_INVOICE))
        assertTrue(restoredSettings.shouldShowSignatureFor(PdfPrintSettings.DOC_TYPE_PAYSLIP))
        assertTrue(restoredSettings.shouldShowSignatureForReport("sale_report"))
        assertFalse(restoredSettings.shouldShowSignatureForReport("stock_summary"))

        val party = PartyEntity(
            id = "party_1",
            companyId = brandedCompany.id,
            name = "Apex Hardware Stores",
            gstin = "27AAACA1234B1Z2",
            stateCode = "27",
            stateName = "Maharashtra",
            createdAt = now,
            updatedAt = now
        )
        val line = TxnLineEntity(
            id = "ln_1",
            companyId = brandedCompany.id,
            txnId = "txn_1",
            lineIndex = 0,
            itemId = "it_1",
            itemName = "Industrial Copper Wire 50m",
            hsnSacCode = "8544",
            qty = 2L,
            unit = "ROLL",
            unitPricePaise = 250_000L,
            taxablePaise = 500_000L,
            taxRateBps = 1800,
            cgstPaise = 45_000L,
            sgstPaise = 45_000L,
            lineTotalPaise = 590_000L,
            createdAt = now,
            updatedAt = now
        )
        val baseTxn = TxnEntity(
            id = "txn_1",
            companyId = brandedCompany.id,
            docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV/26-27/001",
            txnDate = now,
            partyId = party.id,
            partyName = party.name,
            taxableSubtotalPaise = 500_000L,
            cgstTotalPaise = 45_000L,
            sgstTotalPaise = 45_000L,
            totalTaxPaise = 90_000L,
            grandTotalPaise = 590_000L,
            createdAt = now,
            updatedAt = now
        )

        // 1. All major invoice templates (Classic, Modern, Minimal, Compact A5, Letterhead)
        listOf(
            PdfTemplate.CLASSIC_GST,
            PdfTemplate.MODERN,
            PdfTemplate.MINIMAL,
            PdfTemplate.COMPACT_A5,
            PdfTemplate.LETTERHEAD
        ).forEach { tpl ->
            val res = VanijyaDocumentPdfRouter.generateDocumentPdf(
                context = context,
                company = brandedCompany,
                txn = baseTxn,
                lines = listOf(line),
                charges = emptyList(),
                taxLines = emptyList(),
                party = party,
                printSettings = settings,
                templateOverride = tpl
            )
            assertTrue("PDF for $tpl must exist and be valid", res.file.exists() && res.file.length() > 100L && res.pageCount >= 1)
        }

        // 2. Delivery Challan & Estimate/Quotation
        listOf(SalesDocTypes.DELIVERY_CHALLAN, SalesDocTypes.ESTIMATE, SalesDocTypes.PURCHASE_BILL, SalesDocTypes.CREDIT_NOTE).forEach { docType ->
            val res = VanijyaDocumentPdfRouter.generateDocumentPdf(
                context = context,
                company = brandedCompany,
                txn = baseTxn.copy(docType = docType, docNumber = "${docType.take(3)}/26-27/001"),
                lines = listOf(line),
                charges = emptyList(),
                taxLines = emptyList(),
                party = party,
                printSettings = settings
            )
            assertTrue("PDF for $docType must exist", res.file.exists() && res.pageCount >= 1)
        }

        // 3. Thermal 80mm & 58mm receipts (monochrome logo ON, zero crash, NO signature block)
        listOf(PdfTemplate.THERMAL_80MM, PdfTemplate.THERMAL_58MM).forEach { thermalTpl ->
            val res = VanijyaDocumentPdfRouter.generateDocumentPdf(
                context = context,
                company = brandedCompany,
                txn = baseTxn,
                lines = listOf(line),
                charges = emptyList(),
                taxLines = emptyList(),
                party = party,
                printSettings = settings,
                templateOverride = thermalTpl
            )
            assertTrue("Thermal $thermalTpl PDF must exist", res.file.exists() && res.pageCount >= 1)
        }

        // 4. Payment Receipt, Expense Voucher, Cash Voucher, and Payslip
        val paymentRes = ThermalAndReceiptPdfGenerator.generatePaymentReceiptPdf(
            context = context,
            company = brandedCompany,
            payment = PaymentEntity(
                id = "pay_1",
                companyId = brandedCompany.id,
                paymentType = SalesDocTypes.PAYMENT_IN,
                paymentNumber = "REC/26-27/001",
                paymentDate = now,
                partyId = party.id,
                partyName = party.name,
                totalAmountPaise = 50_000L,
                primaryMode = "UPI",
                createdAt = now,
                updatedAt = now
            ),
            allocations = emptyList(),
            party = party,
            printSettings = settings
        )
        assertTrue(paymentRes.file.exists() && paymentRes.pageCount >= 1)

        val expenseRes = ThermalAndReceiptPdfGenerator.generateExpenseVoucherPdf(
            context = context,
            company = brandedCompany,
            expense = ExpenseEntity(
                id = "exp_1",
                companyId = brandedCompany.id,
                categoryId = "cat_1",
                categoryName = "Office Rent",
                amountPaise = 250_000L,
                expenseDate = now,
                paymentMode = "BANK",
                createdAt = now,
                updatedAt = now
            ),
            printSettings = settings
        )
        assertTrue(expenseRes.file.exists() && expenseRes.pageCount >= 1)

        val cashRes = ThermalAndReceiptPdfGenerator.generateCashVoucherPdf(
            context = context,
            company = brandedCompany,
            cashEntry = CashEntryEntity(
                id = "cash_1",
                companyId = brandedCompany.id,
                direction = "IN",
                entryType = "CASH_IN",
                amountPaise = 100_000L,
                entryDate = now,
                note = "Counter cash receipt",
                createdAt = now,
                updatedAt = now
            ),
            printSettings = settings
        )
        assertTrue(cashRes.file.exists() && cashRes.pageCount >= 1)

        val payslipRes = GstAndPayrollReportPdfGenerators.generatePayslipPdf(
            context = context,
            company = brandedCompany,
            payslip = PayslipDocumentInput(
                payMonthLabel = "April 2026",
                payslipNumber = "PS-2026-04-001",
                employeeId = "EMP01",
                employeeName = "Suresh Patil",
                role = "Accountant",
                earnings = listOf("Basic Salary" to 3_000_000L, "HRA" to 500_000L),
                deductions = listOf("PF (Employee)" to 180_000L)
            ),
            printSettings = settings
        )
        assertTrue(payslipRes.file.exists() && payslipRes.pageCount >= 1)

        // 5. Report PDF with logo & optional report-group signature enabled
        val reportRes = VanijyaReportPdfEngine.renderReportPdf(
            context = context,
            company = brandedCompany,
            spec = ReportPdfDocumentSpec(
                reportId = "sale_report",
                title = "Sales Register",
                periodLabel = "01 Apr 2026 - 30 Apr 2026",
                columns = listOf(
                    PdfTableColumn("Invoice", 0.5f),
                    PdfTableColumn("Total", 0.5f, align = PdfCellAlign.RIGHT)
                ),
                rows = listOf(
                    ReportDataRow(listOf(PdfTableCell("INV/26-27/001"), PdfTableCell("₹5,900.00")))
                )
            ),
            printSettings = settings
        )
        assertTrue(reportRes.file.exists() && reportRes.pageCount >= 1)
    }

    @Test
    fun logoAndSignature_surviveVbkBackupAndRestore() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val outVbk = File(context.cacheDir, "branded_backup_test.vbk")
        try {
            db.coreDao().upsertCompany(brandedCompany)
            val backup = VbkBackupEngine.createBackup(
                context = context,
                database = db,
                prefs = AppPreferencesState(activeCompanyId = brandedCompany.id),
                options = VbkBackupOptions(
                    companyId = brandedCompany.id,
                    businessName = brandedCompany.businessName,
                    includeMedia = true,
                    encryptWithPassword = false,
                    destinationMode = VbkDestinationMode.SAF_FILE,
                    outputFileOverride = outVbk
                )
            )
            assertTrue("Backup must include logo & signature media files", backup.manifest.mediaCount >= 2)

            val session = VbkRestoreEngine.prepareRestoreSession(
                context = context,
                sourceFileName = outVbk.name,
                sourceSizeBytes = outVbk.length(),
                inputProvider = { FileInputStream(outVbk) },
                password = null,
                currentDatabase = db
            )
            try {
                val restoreRes = VbkRestoreEngine.executeRestore(
                    context = context,
                    liveDatabase = db,
                    currentPrefs = AppPreferencesState(activeCompanyId = brandedCompany.id),
                    session = session,
                    mode = VbkRestoreMode.NEW_BUSINESS,
                    createSafetySnapshot = false,
                    strictReconciliation = false
                )
                val restored = db.coreDao().getCompaniesNow().first { it.id == restoreRes.restoredCompanyId }
                assertTrue("Restored logo file must exist", restored.logoUri.isNotBlank() && File(restored.logoUri).exists())
                assertTrue("Restored signature file must exist", restored.signatureUri.isNotBlank() && File(restored.signatureUri).exists())
                assertEquals("Ramesh Kulkarni", restored.signatoryName)
                assertEquals("Managing Partner", restored.signatoryDesignation)
            } finally {
                session.cleanup()
            }
        } finally {
            outVbk.delete()
            db.close()
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp-mdpi")
    fun pdfPreview_showsFriendlyAddLogoAndSignatureChip_whenBrandingMissing() {
        val dummyPdf = File(context.cacheDir, "branding_prompt_test.pdf").apply {
            writeText("%PDF-1.4\n%%EOF")
        }
        var openedSetup = false

        composeTestRule.setContent {
            VanijyaTheme(themeMode = ThemeMode.LIGHT) {
                ZoomablePdfPreviewScreen(
                    pdfFile = dummyPdf,
                    title = "INV/26-27/001",
                    subtitle = "Shree Ganesh Traders",
                    onDismiss = {},
                    onShare = {},
                    onPrint = {},
                    showAddBrandingPrompt = true,
                    brandingPromptText = "Add your logo and signature",
                    onOpenBrandingSetup = { openedSetup = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("pdf_preview_add_branding_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pdf_preview_add_branding_chip").performClick()
        assertTrue("Tapping prompt chip must open Business Profile setup", openedSetup)
    }
}
