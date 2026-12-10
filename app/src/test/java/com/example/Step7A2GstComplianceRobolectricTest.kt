package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.CompanyEntity
import com.example.core.database.EinvoiceInfoEntity
import com.example.core.database.EwayInfoEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.GstDueDateEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.PartyEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.VanijyaDatabase
import com.example.core.model.EinvoiceEwayEngine
import com.example.core.model.FinanceAlertNotificationHelper
import com.example.core.model.GstConstants
import com.example.core.model.GstFilingCalendarEngine
import com.example.core.model.GstPeriodHelper
import com.example.core.model.GstSupplyType
import com.example.core.model.Gstr2bReconciliationEngine
import com.example.core.model.Gstr9HelperEngine
import com.example.core.model.PostFilingDocChangeType
import com.example.core.model.SalesDocTypes
import com.example.core.model.Step7A2Constants
import com.example.core.pdf.ClassicGstInvoicePdfGenerator
import com.example.core.pdf.InvoicePdfExtraDetails
import com.example.core.pdf.PdfPrintSettings
import com.example.core.pdf.Step7A2GstExportEngine
import com.example.core.pdf.VanijyaReportPdfEngine
import com.example.core.pdf.VanijyaReportSpreadsheetExporter
import com.example.feature.gst.GstHubProps
import com.example.feature.gst.GstHubScreen
import com.example.feature.gst.GstScreenCallbacks
import com.example.feature.gst.GstScreenData
import com.example.feature.gst.GstSubView
import com.example.feature.reports.ReportFilterOptions
import com.example.feature.reports.ReportPdfCatalogHelper
import com.example.feature.reports.ReportsScreenData
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step7A2GstComplianceRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: VanijyaDatabase
    private val companyId = "comp_gst_7a2"

    private fun dateMs(year: Int, month1Based: Int, day: Int, hour: Int = 11): Long = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1Based - 1)
        set(Calendar.DAY_OF_MONTH, day)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun validGstinWithChecksum(first14: String): String {
        val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        var sum = 0
        for (i in 0 until 14) {
            val codePoint = alphabet.indexOf(first14[i])
            val factor = if (i % 2 == 0) 1 else 2
            val product = codePoint * factor
            sum += (product / 36) + (product % 36)
        }
        val checkCode = (36 - (sum % 36)) % 36
        return first14 + alphabet[checkCode]
    }

    private fun sampleCompany(): CompanyEntity = CompanyEntity(
        id = companyId,
        companyId = companyId,
        businessName = "Shree Ganesh Traders",
        legalName = "Shree Ganesh Traders Pvt. Ltd.",
        ownerName = "Ramesh Sharma",
        gstin = validGstinWithChecksum("27AABCS1429B1Z"),
        pan = "AABCS1429B",
        stateCode = "27",
        stateName = "Maharashtra",
        address = "Plot 42, Market Yard, Pune 411037",
        phone = "+91 98765 43210",
        email = "accounts@shreeganesh.in",
        gstMode = "REGULAR_GST",
        createdAt = dateMs(2026, 4, 1),
        updatedAt = dateMs(2026, 4, 1)
    )

    private fun sampleSetting(company: CompanyEntity = sampleCompany()): GstSettingEntity =
        GstConstants.defaultSetting(companyId, company).copy(
            gstin = company.gstin,
            stateCode = "27",
            stateName = "Maharashtra",
            stateGroup = Step7A2Constants.STATE_GROUP_1,
            registrationType = GstConstants.REG_REGULAR,
            filingFrequency = GstConstants.FREQ_MONTHLY,
            eInvoiceApplicable = true,
            ewayThresholdPaise = 5_000_000L, // ₹50,000
            gstr2bDateWindowDays = 7,
            gstr2bAmountTolerancePaise = 100L // ₹1.00
        )

    private fun sampleB2bParty(gstin: String): PartyEntity = PartyEntity(
        id = "party_b2b_1",
        companyId = companyId,
        name = "Apex Pune Distributors",
        partyType = "CUSTOMER",
        phone = "9822011223",
        gstin = gstin,
        stateCode = "27",
        stateName = "Maharashtra",
        createdAt = dateMs(2026, 4, 1),
        updatedAt = dateMs(2026, 4, 1)
    )

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    // -------------------------------------------------------------------------
    // TEST 1: Filing Calendar Statuses, Editable Due Dates & 1/Day Notification Rule
    // -------------------------------------------------------------------------
    @Test
    fun filingCalendar_editableDueDates_statuses_andOnePerDayDueNotification() {
        val company = sampleCompany()
        val setting = sampleSetting(company)
        val defaultRules = Step7A2Constants.defaultDueDates(companyId)

        // Override GSTR-1 Monthly due day from 11th -> 15th to prove due dates are editable data
        val customRules = defaultRules.map { rule ->
            if (rule.returnType == GstConstants.RETURN_GSTR1 && rule.filingFrequency == GstConstants.FREQ_MONTHLY) {
                rule.copy(dueDay = 15)
            } else {
                rule
            }
        }

        // Snapshot marking September 2026 GSTR-1 as Filed
        val sepFiledSnap = GstReturnSnapshotEntity(
            id = "snap_sep_g1",
            companyId = companyId,
            returnType = GstConstants.RETURN_GSTR1,
            periodKey = "2026-09",
            periodLabel = "September 2026",
            status = GstConstants.STATUS_FILED,
            arn = "AA2710260000123",
            filedDateMs = dateMs(2026, 10, 10)
        )

        // Evaluate on 12 Nov 2026:
        // - Oct 2026 GSTR-1 due on 15 Nov 2026 (custom rule) -> 3 days away -> DUE_SOON
        // - Oct 2026 GSTR-3B due on 20 Nov 2026 -> 8 days away -> UPCOMING
        // - Sep 2026 GSTR-1 -> FILED
        // - Sep 2026 GSTR-3B due on 20 Oct 2026 -> OVERDUE
        // - Annual FY 2026-27 GSTR-9 due on 31 Dec 2027 -> UPCOMING
        val nowNov12 = dateMs(2026, 11, 12)
        val calendar = GstFilingCalendarEngine.buildEnhancedCalendar(
            fyStartYear = 2026,
            setting = setting,
            dueRules = customRules,
            snapshots = listOf(sepFiledSnap),
            allTransactions = emptyList(),
            allTxnLines = emptyList(),
            allTxnTaxLines = emptyList(),
            allTxnLinks = emptyList(),
            allPayments = emptyList(),
            allExpenses = emptyList(),
            nowMs = nowNov12
        )

        val octG1 = calendar.first { it.periodKey == "2026-10" && it.returnType == GstConstants.RETURN_GSTR1 }
        val octG3b = calendar.first { it.periodKey == "2026-10" && it.returnType == GstConstants.RETURN_GSTR3B }
        val sepG1 = calendar.first { it.periodKey == "2026-09" && it.returnType == GstConstants.RETURN_GSTR1 }
        val sepG3b = calendar.first { it.periodKey == "2026-09" && it.returnType == GstConstants.RETURN_GSTR3B }
        val annualG9 = calendar.first { it.returnType == Step7A2Constants.RETURN_GSTR9 }

        val calCheck = Calendar.getInstance().apply { timeInMillis = octG1.dueDateMs }
        assertEquals("Editable due day must override default 11 -> 15", 15, calCheck.get(Calendar.DAY_OF_MONTH))
        assertEquals("DUE_SOON", octG1.status)
        assertEquals("UPCOMING", octG3b.status)
        assertEquals("FILED", sepG1.status)
        assertEquals("OVERDUE", sepG3b.status)
        assertEquals("UPCOMING", annualG9.status)

        // QRMP + IFF & Composition CMP-08 checks
        val qrmpSetting = setting.copy(filingFrequency = GstConstants.FREQ_QUARTERLY_QRMP, useIffForQrmp = true)
        val qrmpCal = GstFilingCalendarEngine.buildEnhancedCalendar(
            2026, qrmpSetting, defaultRules, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), nowNov12
        )
        assertTrue("QRMP with IFF enabled must include IFF periods", qrmpCal.any { it.returnType == Step7A2Constants.RETURN_IFF })

        val compSetting = setting.copy(registrationType = GstConstants.REG_COMPOSITION)
        val compCal = GstFilingCalendarEngine.buildEnhancedCalendar(
            2026, compSetting, defaultRules, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), nowNov12
        )
        assertTrue("Composition calendar must include CMP-08", compCal.any { it.returnType == GstConstants.RETURN_CMP08 })

        // Notification schedule rule: ONLY 3 days before due date and ON due date (max 1/day)
        // Mark all months before Oct 2026 as filed so Oct 2026 GSTR-1 (due 15 Nov) is the next unfiled return
        val priorFiledSnaps = (4..9).flatMap { m ->
            val pKey = "2026-${m.toString().padStart(2, '0')}"
            listOf(
                GstReturnSnapshotEntity("sf_g1_$m", companyId, GstConstants.RETURN_GSTR1, pKey, pKey, GstConstants.STATUS_FILED),
                GstReturnSnapshotEntity("sf_g3_$m", companyId, GstConstants.RETURN_GSTR3B, pKey, pKey, GstConstants.STATUS_FILED)
            )
        }
        val alert5DaysBefore = GstFilingCalendarEngine.evaluateNextDueAlert(setting, customRules, priorFiledSnaps, dateMs(2026, 11, 10))
        val alert3DaysBefore = GstFilingCalendarEngine.evaluateNextDueAlert(setting, customRules, priorFiledSnaps, dateMs(2026, 11, 12))
        val alert1DayBefore = GstFilingCalendarEngine.evaluateNextDueAlert(setting, customRules, priorFiledSnaps, dateMs(2026, 11, 14))
        val alertOnDueDate = GstFilingCalendarEngine.evaluateNextDueAlert(setting, customRules, priorFiledSnaps, dateMs(2026, 11, 15))

        assertTrue(alert3DaysBefore.hasAlert)
        assertFalse("Must NOT notify 5 days before", alert5DaysBefore.shouldNotifyToday)
        assertTrue("Must notify 3 days before", alert3DaysBefore.shouldNotifyToday)
        assertFalse("Must NOT notify 1 day before", alert1DayBefore.shouldNotifyToday)
        assertTrue("Must notify on due date", alertOnDueDate.shouldNotifyToday)

        // Verify 1/day throttle in FinanceAlertNotificationHelper (grant runtime POST_NOTIFICATIONS on API 33+)
        Shadows.shadowOf(context.applicationContext as Application)
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        context.getSharedPreferences("vanijya_finance_alerts_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val postedFirst = FinanceAlertNotificationHelper.postGstDueAlertIfEligible(context, alert3DaysBefore, nowMs = dateMs(2026, 11, 12, 9))
        val postedSecondSameDay = FinanceAlertNotificationHelper.postGstDueAlertIfEligible(context, alert3DaysBefore, nowMs = dateMs(2026, 11, 12, 18))
        val postedOnDueDate = FinanceAlertNotificationHelper.postGstDueAlertIfEligible(context, alertOnDueDate, nowMs = dateMs(2026, 11, 15, 9))
        assertTrue("First eligible notification on 3-days-before must post", postedFirst)
        assertFalse("Second notification on the same day must be suppressed (max 1/day)", postedSecondSameDay)
        assertTrue("Notification on due date (different day) must post", postedOnDueDate)
    }

    // -------------------------------------------------------------------------
    // TEST 2: Frozen Filing Snapshot + "Changed After Filing" Difference Report
    // -------------------------------------------------------------------------
    @Test
    fun markAsFiled_freezesSnapshot_andDetectsEditedAddedCancelledDocsAfterFiling() = runBlocking {
        val company = sampleCompany()
        val setting = sampleSetting(company)
        val period = GstPeriodHelper.monthlyPeriod(2026, 10)
        val custGstin = validGstinWithChecksum("27AACCM9988K1Z")

        val inv1 = TxnEntity(
            id = "txn_f_1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-101", txnDate = dateMs(2026, 10, 4), partyId = "p1",
            partyName = "Apex Pune Distributors", partyGstin = custGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            taxableSubtotalPaise = 10_000_000L, cgstTotalPaise = 900_000L, sgstTotalPaise = 900_000L,
            totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L
        )
        val inv2 = TxnEntity(
            id = "txn_f_2", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-102", txnDate = dateMs(2026, 10, 9), partyId = "p1",
            partyName = "Apex Pune Distributors", partyGstin = custGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            taxableSubtotalPaise = 5_000_000L, cgstTotalPaise = 450_000L, sgstTotalPaise = 450_000L,
            totalTaxPaise = 900_000L, grandTotalPaise = 5_900_000L
        )
        val initialTxns = listOf(inv1, inv2)

        val frozenSnap = GstFilingCalendarEngine.buildFrozenSnapshot(
            companyId = companyId,
            period = period,
            returnType = GstConstants.RETURN_GSTR1,
            status = GstConstants.STATUS_FILED,
            arn = "AA2711261234567",
            filedDateMs = dateMs(2026, 11, 10),
            notes = "Filed cleanly",
            setting = setting,
            allTransactions = initialTxns,
            allTxnLines = emptyList(),
            allTxnTaxLines = emptyList(),
            allTxnLinks = emptyList(),
            allPayments = emptyList(),
            allExpenses = emptyList()
        )

        // Persist in Room v11 and read back
        db.step7A1Dao().saveGstReturnSnapshotAtomic(frozenSnap, null)
        val savedSnap = db.step7A2Dao().getReturnSnapshotsOnce(companyId).first()
        assertEquals("AA2711261234567", savedSnap.arn)
        assertEquals(15_000_000L, savedSnap.taxableTotalPaise)

        // Before any edits -> no changes detected
        val cleanDiff = GstFilingCalendarEngine.detectChangesAfterFiling(
            snapshot = savedSnap,
            period = period,
            setting = setting,
            allTransactions = initialTxns,
            allTxnLines = emptyList(),
            allTxnTaxLines = emptyList(),
            allTxnLinks = emptyList(),
            allPayments = emptyList(),
            allExpenses = emptyList()
        )
        assertFalse("Unchanged books must report hasChanges == false", cleanDiff.hasChanges)
        assertTrue(cleanDiff.changedDocs.isEmpty())

        // Now EDIT inv1 (+₹20,000 taxable), CANCEL inv2 (-₹50,000 taxable), and ADD inv3 (+₹10,000 taxable)
        val editedInv1 = inv1.copy(
            taxableSubtotalPaise = 12_000_000L,
            cgstTotalPaise = 1_080_000L,
            sgstTotalPaise = 1_080_000L,
            totalTaxPaise = 2_160_000L,
            grandTotalPaise = 14_160_000L
        )
        val cancelledInv2 = inv2.copy(status = "Cancelled")
        val addedInv3 = TxnEntity(
            id = "txn_f_3", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-103", txnDate = dateMs(2026, 10, 22), partyId = "p1",
            partyName = "Apex Pune Distributors", partyGstin = custGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            taxableSubtotalPaise = 1_000_000L, cgstTotalPaise = 90_000L, sgstTotalPaise = 90_000L,
            totalTaxPaise = 180_000L, grandTotalPaise = 1_180_000L
        )

        val mutatedDiff = GstFilingCalendarEngine.detectChangesAfterFiling(
            snapshot = savedSnap,
            period = period,
            setting = setting,
            allTransactions = listOf(editedInv1, cancelledInv2, addedInv3),
            allTxnLines = emptyList(),
            allTxnTaxLines = emptyList(),
            allTxnLinks = emptyList(),
            allPayments = emptyList(),
            allExpenses = emptyList()
        )

        assertTrue("Post-filing changes must trigger Changed After Filing flag", mutatedDiff.hasChanges)
        // New taxable = 12L + 1L = 13L; Snapshot was 15L -> diff = -2L (-2,000,000 paise)
        assertEquals(13_000_000L, mutatedDiff.currentTaxablePaise)
        assertEquals(-2_000_000L, mutatedDiff.taxableDiffPaise)
        val changeTypes = mutatedDiff.changedDocs.map { it.changeType }.toSet()
        assertTrue("Must detect EDITED doc", PostFilingDocChangeType.EDITED in changeTypes)
        assertTrue("Must detect CANCELLED doc", PostFilingDocChangeType.CANCELLED in changeTypes)
        assertTrue("Must detect ADDED doc", PostFilingDocChangeType.ADDED in changeTypes)
    }

    // -------------------------------------------------------------------------
    // TEST 3: E-Invoice & E-Way Bill Helpers, Bulk JSON/ZIP & Invoice PDF (IRN + QR + EWB)
    // -------------------------------------------------------------------------
    @Test
    fun einvoiceAndEwayHelpers_validationExports_andInvoicePdfWithIrnQrAndEwb() = runBlocking {
        val company = sampleCompany()
        val setting = sampleSetting(company)
        val custGstin = validGstinWithChecksum("27AACCM9988K1Z")
        val party = sampleB2bParty(custGstin)

        val b2bInv = TxnEntity(
            id = "txn_ei_1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-2026-001", txnDate = dateMs(2026, 10, 5), partyId = party.id,
            partyName = party.name, partyGstin = custGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            supplyType = GstSupplyType.INTRA_STATE.name, classification = "B2B",
            taxableSubtotalPaise = 6_000_000L, cgstTotalPaise = 540_000L, sgstTotalPaise = 540_000L,
            totalTaxPaise = 1_080_000L, grandTotalPaise = 7_080_000L // ₹70,800 > ₹50,000 E-Way threshold
        )
        val b2bLine = TxnLineEntity(
            id = "ln_ei_1", companyId = companyId, txnId = b2bInv.id, lineIndex = 0,
            itemName = "Industrial Thermal Printer", hsnSacCode = "8443", qty = 6L, unit = "PCS",
            unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 6_000_000L,
            cgstPaise = 540_000L, sgstPaise = 540_000L, lineTotalPaise = 7_080_000L
        )
        val b2cInv = b2bInv.copy(id = "txn_b2c", docNumber = "INV-B2C-01", partyGstin = "", classification = "B2CS", grandTotalPaise = 1_000_000L)

        // Eligibility rules
        assertTrue("B2B Tax Invoice must be e-invoice eligible when switch is ON", EinvoiceEwayEngine.isEinvoiceEligible(setting, b2bInv))
        assertFalse("B2C invoice must NOT be e-invoice eligible", EinvoiceEwayEngine.isEinvoiceEligible(setting, b2cInv))
        assertFalse("No invoice eligible when e-invoice switch is OFF", EinvoiceEwayEngine.isEinvoiceEligible(setting.copy(eInvoiceApplicable = false), b2bInv))

        // Pre-export validation passes cleanly
        val eiVal = EinvoiceEwayEngine.validateEinvoiceForExport(company, setting, b2bInv, listOf(b2bLine), party)
        assertTrue("Valid B2B invoice must pass e-invoice validation: ${eiVal.errors}", eiVal.isValid)

        // Single JSON, Bulk Combined JSON & Bulk ZIP exports
        val singleJson = Step7A2GstExportEngine.exportSingleEinvoiceJson(context, company, setting, b2bInv, listOf(b2bLine), party)
        assertTrue(singleJson.file.exists())
        val singleArr = JSONArray(singleJson.jsonText)
        assertEquals(1, singleArr.length())
        assertEquals("INV-2026-001", singleArr.getJSONObject(0).getJSONObject("DocDtls").getString("No"))

        val bulkZip = Step7A2GstExportEngine.exportBulkEinvoice(
            context = context, company = company, setting = setting,
            txns = listOf(b2bInv), linesByTxn = mapOf(b2bInv.id to listOf(b2bLine)),
            partiesById = mapOf(party.id to party), asZip = true, rangeTag = "Oct2026"
        )
        assertTrue("Bulk ZIP must exist", bulkZip.file.exists() && bulkZip.file.name.endsWith(".zip"))
        val zipEntries = mutableListOf<String>()
        ZipInputStream(FileInputStream(bulkZip.file)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                zipEntries += e.name
                e = zis.nextEntry
            }
        }
        assertEquals(1, zipEntries.size)

        // E-Way Bill threshold warning (> ₹50,000 without EWB No)
        assertTrue("Invoice ₹70,800 without EWB must show E-way required warning", EinvoiceEwayEngine.isEwayRequiredWarning(setting, b2bInv, null))

        // Persist E-Invoice IRN & E-Way Bill info in Room v11
        val eiEntity = EinvoiceInfoEntity(
            id = "ei_1", companyId = companyId, txnId = b2bInv.id, docNumber = b2bInv.docNumber,
            status = Step7A2Constants.EINVOICE_IRN_ADDED,
            irn = "a1b2c3d4e5f60718293a4b5c6d7e8f9011223344556677889900aabbccddeeff",
            ackNo = "112610050098765", ackDateMs = dateMs(2026, 10, 5),
            signedQrText = "eyJhbGciOiJSUzI1NiJ9.VANJYA_SIGNED_QR_DEMO_PAYLOAD_27AABCS1429B1Z5"
        )
        val ewayEntity = EwayInfoEntity(
            id = "ew_1", companyId = companyId, txnId = b2bInv.id, docNumber = b2bInv.docNumber,
            ewayBillNo = "341009876543", ewayBillDateMs = dateMs(2026, 10, 5),
            validUntilMs = dateMs(2026, 10, 7),
            transporterName = "VRL Logistics", vehicleNo = "MH12AB4567",
            transportMode = Step7A2Constants.MODE_ROAD, distanceKm = 180,
            fromPlace = "Pune", fromPincode = "411037", fromStateCode = "27",
            toPlace = "Chakan", toPincode = "410501", toStateCode = "27"
        )
        db.step7A2Dao().saveEinvoiceInfoAtomic(eiEntity, null)
        db.step7A2Dao().saveEwayInfoAtomic(ewayEntity, null)

        val storedEi = db.step7A2Dao().findEinvoiceByTxnId(companyId, b2bInv.id)
        val storedEw = db.step7A2Dao().findEwayByTxnId(companyId, b2bInv.id)
        assertEquals(Step7A2Constants.EINVOICE_IRN_ADDED, EinvoiceEwayEngine.resolveEinvoiceStatus(storedEi))
        assertFalse("Once EWB No is stored, E-way required warning must clear", EinvoiceEwayEngine.isEwayRequiredWarning(setting, b2bInv, storedEw))

        // E-Way Bulk JSON export
        val ewayJson = Step7A2GstExportEngine.exportEwayBulkJson(
            context = context, company = company, setting = setting,
            entries = listOf(Triple(b2bInv, ewayEntity, listOf(b2bLine))),
            partiesById = mapOf(party.id to party), rangeTag = "Oct2026"
        )
        val ewayRoot = JSONObject(ewayJson.jsonText)
        assertEquals(1, ewayRoot.getJSONArray("billLists").length())
        assertEquals("MH12AB4567", ewayRoot.getJSONArray("billLists").getJSONObject(0).getString("vehicleNo"))

        // Render Classic GST Invoice PDF with IRN, Ack No, Signed QR & EWB No/Validity
        val pdfOut = File(context.cacheDir, "test_einvoice_eway_invoice.pdf")
        val pdfResult = ClassicGstInvoicePdfGenerator.generate(
            context = context,
            company = company,
            txn = b2bInv,
            lines = listOf(b2bLine),
            charges = emptyList(),
            taxLines = emptyList(),
            party = party,
            extraDetails = InvoicePdfExtraDetails(
                vehicleNo = ewayEntity.vehicleNo,
                transport = ewayEntity.transporterName,
                einvoiceIrn = eiEntity.irn,
                einvoiceAckNo = eiEntity.ackNo,
                einvoiceAckDateMs = eiEntity.ackDateMs,
                einvoiceSignedQr = eiEntity.signedQrText,
                ewayBillNo = ewayEntity.ewayBillNo,
                ewayValidUntilMs = ewayEntity.validUntilMs
            ),
            outputFileOverride = pdfOut,
            printSettings = PdfPrintSettings()
        )
        assertTrue("PDF must exist and start with %PDF-", pdfResult.file.exists() && pdfResult.file.readText(StandardCharsets.ISO_8859_1).startsWith("%PDF-"))
        assertEquals("Invoice PDF with E-Invoice & E-Way block must have zero overlaps", 0, pdfResult.audit.overlapCount)
        assertTrue("Invoice PDF must render at least 1 page", pdfResult.pageCount >= 1)
    }

    // -------------------------------------------------------------------------
    // TEST 4: GSTR-2B Offline Reconciliation (JSON & CSV) + Normalized Matching + Room v11
    // -------------------------------------------------------------------------
    @Test
    fun gstr2bReconciliation_jsonAndCsv_normalizedMatching_allFourBuckets_andRowActions() = runBlocking {
        // Invoice number normalization checks
        assertEquals(Gstr2bReconciliationEngine.normalizeInvoiceNumber("INV-0042"), Gstr2bReconciliationEngine.normalizeInvoiceNumber("inv 42"))
        assertEquals(Gstr2bReconciliationEngine.normalizeInvoiceNumber("AB/26-27/0007"), Gstr2bReconciliationEngine.normalizeInvoiceNumber("ab26277"))

        val company = sampleCompany()
        val setting = sampleSetting(company)
        val period = GstPeriodHelper.monthlyPeriod(2026, 10)
        val sup1Gstin = validGstinWithChecksum("27AAECS7766L1Z")
        val sup2Gstin = validGstinWithChecksum("24AADCG1234F1Z")
        val sup3Gstin = validGstinWithChecksum("29AAECK8899R1Z")

        // 3 Purchase Bills in Books:
        // 1. SUP-0042 (matches portal "sup 42" within ₹1 tolerance & date window) -> MATCHED
        // 2. GJ/26-27/009 (portal has ₹55,000 taxable vs books ₹50,000) -> MISMATCH
        // 3. BOOKS-ONLY-77 (not present in portal file) -> BOOKS_ONLY
        val purMatched = TxnEntity(
            id = "pur_m1", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-001", supplierBillNo = "SUP-0042", supplierBillDate = dateMs(2026, 10, 5),
            txnDate = dateMs(2026, 10, 6), partyId = "s1", partyName = "Western Hardware",
            partyGstin = sup1Gstin, placeOfSupplyStateCode = "27", itcEligible = true,
            taxableSubtotalPaise = 10_000_000L, cgstTotalPaise = 900_000L, sgstTotalPaise = 900_000L,
            totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L
        )
        val purMismatch = TxnEntity(
            id = "pur_m2", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-002", supplierBillNo = "GJ/26-27/009", supplierBillDate = dateMs(2026, 10, 8),
            txnDate = dateMs(2026, 10, 8), partyId = "s2", partyName = "Surat Components",
            partyGstin = sup2Gstin, placeOfSupplyStateCode = "27", itcEligible = true,
            taxableSubtotalPaise = 5_000_000L, igstTotalPaise = 900_000L,
            totalTaxPaise = 900_000L, grandTotalPaise = 5_900_000L
        )
        val purBooksOnly = TxnEntity(
            id = "pur_b3", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-003", supplierBillNo = "LOCAL-77", supplierBillDate = dateMs(2026, 10, 14),
            txnDate = dateMs(2026, 10, 14), partyId = "s1", partyName = "Western Hardware",
            partyGstin = sup1Gstin, placeOfSupplyStateCode = "27", itcEligible = true,
            taxableSubtotalPaise = 2_000_000L, cgstTotalPaise = 180_000L, sgstTotalPaise = 180_000L,
            totalTaxPaise = 360_000L, grandTotalPaise = 2_360_000L
        )
        val booksTxns = listOf(purMatched, purMismatch, purBooksOnly)
        booksTxns.forEach { db.step3ADao().upsertTxn(it) }

        // Portal GSTR-2B JSON with 3 invoices: 1 matched (normalized no + 50p diff within ₹1 tolerance), 1 mismatch, 1 portal-only
        val portalJson = """
            {
              "data": {
                "docdata": {
                  "b2b": [
                    {
                      "ctin": "$sup1Gstin",
                      "trdnm": "Western Hardware",
                      "inv": [
                        {
                          "inum": "sup 42",
                          "dt": "06-10-2026",
                          "pos": "27",
                          "rev": "N",
                          "itcavl": "Y",
                          "txval": 100000.50,
                          "cgst": 9000.00,
                          "sgst": 9000.00,
                          "igst": 0.00,
                          "cess": 0.00
                        }
                      ]
                    },
                    {
                      "ctin": "$sup2Gstin",
                      "trdnm": "Surat Components",
                      "inv": [
                        {
                          "inum": "GJ-26-27-9",
                          "dt": "08-10-2026",
                          "pos": "27",
                          "rev": "N",
                          "itcavl": "Y",
                          "txval": 55000.00,
                          "igst": 9900.00,
                          "cgst": 0.00,
                          "sgst": 0.00,
                          "cess": 0.00
                        }
                      ]
                    },
                    {
                      "ctin": "$sup3Gstin",
                      "trdnm": "Karnataka Packaging",
                      "inv": [
                        {
                          "inum": "KA-9001",
                          "dt": "12-10-2026",
                          "pos": "27",
                          "rev": "N",
                          "itcavl": "Y",
                          "txval": 30000.00,
                          "igst": 5400.00,
                          "cgst": 0.00,
                          "sgst": 0.00,
                          "cess": 0.00
                        }
                      ]
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val (fmt, parsedPortalRows) = Gstr2bReconciliationEngine.parseGstr2bFileBytes("GSTR2B_Oct2026.json", portalJson.toByteArray(StandardCharsets.UTF_8))
        assertEquals("JSON", fmt)
        assertEquals(3, parsedPortalRows.size)

        val reco = Gstr2bReconciliationEngine.reconcile(
            companyId = companyId, period = period, fileName = "GSTR2B_Oct2026.json",
            fileFormat = fmt, portalRows = parsedPortalRows, allTransactions = booksTxns, setting = setting
        )
        assertEquals(1, reco.importEntity.matchedCount)
        assertEquals(1, reco.importEntity.mismatchCount)
        assertEquals(1, reco.importEntity.portalOnlyCount)
        assertEquals(1, reco.importEntity.booksOnlyCount)

        val mismatchRow = reco.rows.first { it.matchStatus == Step7A2Constants.MATCH_MISMATCH }
        assertEquals("Mismatch taxable diff must be +₹5,000", 500_000L, mismatchRow.taxableDiffPaise)
        assertEquals("Mismatch tax diff must be +₹900", 90_000L, mismatchRow.taxDiffPaise)

        // Persist reconciliation atomically & test row actions (accept portal value + add note)
        db.step7A2Dao().saveGstr2bImportWithRowsAtomic(reco.importEntity, reco.rows, true, null)
        val storedRows = db.step7A2Dao().observeGstr2bRows(companyId).first()
        assertEquals(4, storedRows.size)

        val acceptedRow = mismatchRow.copy(
            actionTaken = Step7A2Constants.ACTION_ACCEPTED_PORTAL,
            matchStatus = Step7A2Constants.MATCH_MATCHED,
            note = "Verified against supplier tax invoice",
            updatedAt = System.currentTimeMillis()
        )
        db.step7A2Dao().updateGstr2bRowAndTxnAtomic(
            row = acceptedRow,
            updateTxnItc = true,
            acceptPortalAmountsOnTxn = true,
            newGrandTotalPaise = mismatchRow.taxablePaise + mismatchRow.portalTaxTotalPaise,
            auditLog = null
        )
        val updatedTxn = db.step3ADao().getTxnByIdNow(purMismatch.id)!!
        assertEquals("Accepting portal value must update purchase bill taxable in Room", 5_500_000L, updatedTxn.taxableSubtotalPaise)
        assertEquals("Accepting portal value must update purchase bill IGST in Room", 990_000L, updatedTxn.igstTotalPaise)

        // Also verify CSV parser produces valid rows
        val csvSample = """
            Supplier GSTIN,Supplier Name,Invoice Number,Invoice Date,Taxable Value,IGST,CGST,SGST,Cess,ITC Available
            $sup1Gstin,Western Hardware,SUP-0042,06-10-2026,100000,0,9000,9000,0,Y
        """.trimIndent()
        val (csvFmt, csvRows) = Gstr2bReconciliationEngine.parseGstr2bFileBytes("GSTR2B_Oct2026.csv", csvSample.toByteArray(StandardCharsets.UTF_8))
        assertEquals("CSV", csvFmt)
        assertEquals(1, csvRows.size)
        assertEquals(10_000_000L, csvRows.first().taxablePaise)
    }

    // -------------------------------------------------------------------------
    // TEST 5: GSTR-9 Helper Snapshot Reconciliation & All 6 New Step 7A-2 Reports (PDF/XLSX/CSV)
    // -------------------------------------------------------------------------
    @Test
    fun gstr9Helper_reconcilesWithMonthlySnapshots_andAllSixNewReportsRenderCleanly() {
        val company = sampleCompany()
        val setting = sampleSetting(company)
        val custGstin = validGstinWithChecksum("27AACCM9988K1Z")
        val supGstin = validGstinWithChecksum("27AAECS7766L1Z")

        val aprInv = TxnEntity(
            id = "g9_apr", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-APR-01", txnDate = dateMs(2026, 4, 15), partyId = "p1",
            partyName = "Apex Pune Distributors", partyGstin = custGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            taxableSubtotalPaise = 10_000_000L, cgstTotalPaise = 900_000L, sgstTotalPaise = 900_000L,
            totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L
        )
        val octInv = TxnEntity(
            id = "g9_oct", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-OCT-01", txnDate = dateMs(2026, 10, 12), partyId = "p1",
            partyName = "Apex Pune Distributors", partyGstin = custGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            taxableSubtotalPaise = 20_000_000L, cgstTotalPaise = 1_800_000L, sgstTotalPaise = 1_800_000L,
            totalTaxPaise = 3_600_000L, grandTotalPaise = 23_600_000L
        )
        val octPur = TxnEntity(
            id = "g9_pur", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PUR-OCT-01", supplierBillNo = "SUP-55", txnDate = dateMs(2026, 10, 10), partyId = "s1",
            partyName = "Western Hardware", partyGstin = supGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra", itcEligible = true,
            taxableSubtotalPaise = 8_000_000L, cgstTotalPaise = 720_000L, sgstTotalPaise = 720_000L,
            totalTaxPaise = 1_440_000L, grandTotalPaise = 9_440_000L
        )
        val lines = listOf(
            TxnLineEntity("l1", companyId, aprInv.id, 0, itemName = "Scanner", hsnSacCode = "8471", qty = 10L, unit = "PCS", unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 10_000_000L, cgstPaise = 900_000L, sgstPaise = 900_000L, lineTotalPaise = 11_800_000L),
            TxnLineEntity("l2", companyId, octInv.id, 0, itemName = "Scanner", hsnSacCode = "8471", qty = 20L, unit = "PCS", unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 20_000_000L, cgstPaise = 1_800_000L, sgstPaise = 1_800_000L, lineTotalPaise = 23_600_000L),
            TxnLineEntity("l3", companyId, octPur.id, 0, itemName = "Modules", hsnSacCode = "8517", qty = 8L, unit = "PCS", unitPricePaise = 1_000_000L, taxRateBps = 1800, taxablePaise = 8_000_000L, cgstPaise = 720_000L, sgstPaise = 720_000L, lineTotalPaise = 9_440_000L, itcEligible = true)
        )
        val txns = listOf(aprInv, octInv, octPur)

        // Build frozen monthly snapshots for April & October (GSTR-1 + GSTR-3B)
        val aprPeriod = GstPeriodHelper.monthlyPeriod(2026, 4)
        val octPeriod = GstPeriodHelper.monthlyPeriod(2026, 10)
        val snaps = listOf(
            GstFilingCalendarEngine.buildFrozenSnapshot(companyId, aprPeriod, GstConstants.RETURN_GSTR1, GstConstants.STATUS_FILED, "ARN1", dateMs(2026, 5, 10), "", setting, txns, lines, emptyList(), emptyList(), emptyList(), emptyList()),
            GstFilingCalendarEngine.buildFrozenSnapshot(companyId, octPeriod, GstConstants.RETURN_GSTR1, GstConstants.STATUS_FILED, "ARN2", dateMs(2026, 11, 10), "", setting, txns, lines, emptyList(), emptyList(), emptyList(), emptyList()),
            GstFilingCalendarEngine.buildFrozenSnapshot(companyId, aprPeriod, GstConstants.RETURN_GSTR3B, GstConstants.STATUS_FILED, "ARN3", dateMs(2026, 5, 19), "", setting, txns, lines, emptyList(), emptyList(), emptyList(), emptyList()),
            GstFilingCalendarEngine.buildFrozenSnapshot(companyId, octPeriod, GstConstants.RETURN_GSTR3B, GstConstants.STATUS_FILED, "ARN4", dateMs(2026, 11, 19), "", setting, txns, lines, emptyList(), emptyList(), emptyList(), emptyList())
        )

        val g9 = Gstr9HelperEngine.computeGstr9Helper(
            fyStartYear = 2026, setting = setting, allTransactions = txns, allTxnLines = lines,
            allTxnTaxLines = emptyList(), allTxnLinks = emptyList(), allPayments = emptyList(),
            allExpenses = emptyList(), allSnapshots = snaps
        )
        assertEquals(30_000_000L, g9.totalOutwardTaxablePaise)
        assertEquals(5_400_000L, g9.totalOutputTaxPaise)
        assertEquals(1_440_000L, g9.totalItcAvailedPaise)
        assertTrue("GSTR-9 must populate Table 17 HSN Outward", g9.table17HsnOutward.any { it.hsnCode == "8471" })
        assertTrue("GSTR-9 must populate Table 18 HSN Inward", g9.table18HsnInward.any { it.hsnCode == "8517" })
        assertTrue("Annual books totals must reconcile exactly with sum of monthly snapshots", g9.isReconciledWithSnapshots)

        // Render all 6 new Step 7A-2 Reports via ReportPdfCatalogHelper -> PDF + Excel + CSV
        val reportIds = listOf(
            "gst_filing_status",
            "gst_einvoice_register",
            "gst_eway_register",
            "gst_gstr2b_reconciliation",
            "gst_gstr9_helper",
            "gst_changes_after_filing"
        )
        val reportData = ReportsScreenData(
            activeCompany = company,
            transactions = txns,
            txnLines = lines,
            gstSettings = listOf(setting),
            gstDueDates = Step7A2Constants.defaultDueDates(companyId),
            gstReturnSnapshots = snaps,
            einvoiceInfos = listOf(EinvoiceInfoEntity("ei_r1", companyId, octInv.id, octInv.docNumber, Step7A2Constants.EINVOICE_IRN_ADDED, "IRN1234567890", "ACK999", dateMs(2026, 10, 12))),
            ewayInfos = listOf(EwayInfoEntity("ew_r1", companyId, octInv.id, octInv.docNumber, "341009876543", dateMs(2026, 10, 12), dateMs(2026, 10, 14), "VRL", "", "MH12AB4567"))
        )

        reportIds.forEach { rId ->
            val spec = ReportPdfCatalogHelper.buildReportSpec(
                reportId = rId,
                data = reportData,
                datePreset = "This Year",
                filters = ReportFilterOptions()
            )
            val pdfFile = File(context.cacheDir, "step7a2_report_$rId.pdf")
            val rendered = VanijyaReportPdfEngine.renderReportPdf(context, company, spec, PdfPrintSettings(), pdfFile)
            assertTrue("Report $rId PDF must exist", rendered.file.exists() && rendered.file.length() > 200L)
            assertEquals("Report $rId PDF must have zero layout overlaps", 0, rendered.audit.overlapCount)
            val xlsx = VanijyaReportSpreadsheetExporter.exportReportExcelXlsx(context, company, spec)
            val csv = VanijyaReportSpreadsheetExporter.exportReportCsv(context, spec)
            assertTrue("Report $rId XLSX must exist", xlsx.exists() && xlsx.length() > 200L)
            assertTrue("Report $rId CSV must exist", csv.exists() && csv.length() > 20L)
        }
    }

    // -------------------------------------------------------------------------
    // TEST 6: Compose UI Interactive Filing Flow + Light/Dark/AMOLED 1.3x Screenshots
    // -------------------------------------------------------------------------
    @Test
    fun composeUi_markPeriodAsFiled_andCaptureLightDarkAmoled13xScreenshots() {
        val company = sampleCompany()
        val setting = sampleSetting(company)
        val custGstin = validGstinWithChecksum("27AACCM9988K1Z")
        val sup1Gstin = validGstinWithChecksum("27AAECS7766L1Z")
        val sup2Gstin = validGstinWithChecksum("24AADCG1234F1Z")
        val sup3Gstin = validGstinWithChecksum("29AAECK8899R1Z")

        val inv1 = TxnEntity(
            id = "ui_inv_1", companyId = companyId, docType = SalesDocTypes.TAX_INVOICE,
            docNumber = "INV-UI-01", txnDate = dateMs(2026, 4, 10), partyId = "p1",
            partyName = "Apex Pune Distributors", partyGstin = custGstin,
            placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
            taxableSubtotalPaise = 10_000_000L, cgstTotalPaise = 900_000L, sgstTotalPaise = 900_000L,
            totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L
        )
        val pur1 = TxnEntity(
            id = "ui_pur_1", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-01", supplierBillNo = "SUP-0042", txnDate = dateMs(2026, 10, 6),
            partyId = "s1", partyName = "Western Hardware", partyGstin = sup1Gstin,
            placeOfSupplyStateCode = "27", itcEligible = true,
            taxableSubtotalPaise = 10_000_000L, cgstTotalPaise = 900_000L, sgstTotalPaise = 900_000L,
            totalTaxPaise = 1_800_000L, grandTotalPaise = 11_800_000L
        )
        val pur2 = TxnEntity(
            id = "ui_pur_2", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-02", supplierBillNo = "GJ-009", txnDate = dateMs(2026, 10, 8),
            partyId = "s2", partyName = "Surat Components", partyGstin = sup2Gstin,
            placeOfSupplyStateCode = "27", itcEligible = true,
            taxableSubtotalPaise = 5_000_000L, igstTotalPaise = 900_000L,
            totalTaxPaise = 900_000L, grandTotalPaise = 5_900_000L
        )
        val pur3 = TxnEntity(
            id = "ui_pur_3", companyId = companyId, docType = SalesDocTypes.PURCHASE_BILL,
            docNumber = "PB-03", supplierBillNo = "LOCAL-77", txnDate = dateMs(2026, 10, 14),
            partyId = "s1", partyName = "Western Hardware", partyGstin = sup1Gstin,
            placeOfSupplyStateCode = "27", itcEligible = true,
            taxableSubtotalPaise = 2_000_000L, cgstTotalPaise = 180_000L, sgstTotalPaise = 180_000L,
            totalTaxPaise = 360_000L, grandTotalPaise = 2_360_000L
        )

        val currentPeriod = GstPeriodHelper.currentPeriod(setting.filingFrequency)
        val portalDateFmt = SimpleDateFormat("dd-MM-yyyy", Locale.ENGLISH)
        val d1 = portalDateFmt.format(Date(currentPeriod.startMs + 86_400_000L))
        val d2 = portalDateFmt.format(Date(currentPeriod.startMs + 2 * 86_400_000L))
        val d3 = portalDateFmt.format(Date(currentPeriod.startMs + 3 * 86_400_000L))
        val samplePortalJson = """
            {"data":{"docdata":{"b2b":[
              {"ctin":"$sup1Gstin","trdnm":"Western Hardware","inv":[{"inum":"SUP-0042","dt":"$d1","pos":"27","rev":"N","itcavl":"Y","txval":100000,"cgst":9000,"sgst":9000,"igst":0}]},
              {"ctin":"$sup2Gstin","trdnm":"Surat Components","inv":[{"inum":"GJ-009","dt":"$d2","pos":"27","rev":"N","itcavl":"Y","txval":55000,"igst":9900,"cgst":0,"sgst":0}]},
              {"ctin":"$sup3Gstin","trdnm":"Karnataka Packaging","inv":[{"inum":"KA-9001","dt":"$d3","pos":"27","rev":"N","itcavl":"Y","txval":30000,"igst":5400,"cgst":0,"sgst":0}]}
            ]}}}
        """.trimIndent()
        val (_, parsedRows) = Gstr2bReconciliationEngine.parseGstr2bFileBytes("GSTR2B.json", samplePortalJson.toByteArray())
        val recoResult = Gstr2bReconciliationEngine.reconcile(
            companyId = companyId, period = currentPeriod, fileName = "GSTR2B_${currentPeriod.periodKey}.json",
            fileFormat = "JSON", portalRows = parsedRows,
            allTransactions = listOf(pur1.copy(txnDate = currentPeriod.startMs + 86_400_000L), pur2.copy(txnDate = currentPeriod.startMs + 2 * 86_400_000L), pur3.copy(txnDate = currentPeriod.startMs + 3 * 86_400_000L)),
            setting = setting
        )

        var capturedSnapshot: GstReturnSnapshotEntity? = null
        var activeTheme by mutableStateOf(ThemeMode.LIGHT)
        var activeSubView by mutableStateOf(GstSubView.CALENDAR)
        var rootViewRef: View? = null

        val gstData = GstScreenData(
            activeCompany = company,
            gstSettings = listOf(setting),
            transactions = listOf(inv1, pur1, pur2, pur3),
            gstDueDates = Step7A2Constants.defaultDueDates(companyId),
            gstr2bImports = listOf(recoResult.importEntity),
            gstr2bRows = recoResult.rows
        )

        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = activeTheme) {
                    rootViewRef = LocalView.current
                    Surface(color = MaterialTheme.colorScheme.background) {
                        androidx.compose.runtime.key(activeSubView) {
                            GstHubScreen(
                                props = GstHubProps(
                                    data = gstData,
                                    callbacks = GstScreenCallbacks(
                                        onSaveReturnSnapshot = { snap, done ->
                                            capturedSnapshot = snap
                                            done(snap)
                                        }
                                    )
                                ),
                                initialSubView = activeSubView
                            )
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Interactive test on Filing Calendar: click first FY April GSTR-1 card -> enter ARN -> Mark as Filed
        val nowCal = Calendar.getInstance()
        val fyStartYear = GstPeriodHelper.fyStartYearFor(nowCal.get(Calendar.YEAR), nowCal.get(Calendar.MONTH) + 1)
        val targetTag = "calendar_item_${fyStartYear}-04_${GstConstants.RETURN_GSTR1}"
        composeTestRule.onNodeWithTag("gst_filing_calendar_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag(targetTag).assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("calendar_arn_input").assertIsDisplayed().performTextClearance()
        composeTestRule.onNodeWithTag("calendar_arn_input").performTextInput("AA2711260099887")
        composeTestRule.onNodeWithTag("calendar_mark_filed_confirm_btn").performClick()
        composeTestRule.waitForIdle()

        assertNotNull("Mark as Filed must invoke onSaveReturnSnapshot", capturedSnapshot)
        assertEquals(GstConstants.STATUS_FILED, capturedSnapshot?.status)
        assertEquals("AA2711260099887", capturedSnapshot?.arn)

        // Screenshot capture helper at 1.3x font scale across Light, Dark & AMOLED
        val outDir = File("build/outputs/step7a2_screenshots").apply { mkdirs() }
        fun capturePng(fileName: String) {
            composeTestRule.waitForIdle()
            composeTestRule.runOnIdle {
                val target = rootViewRef?.rootView ?: rootViewRef ?: return@runOnIdle
                val w = target.width.coerceAtLeast(411)
                val h = target.height.coerceAtLeast(891)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                target.draw(Canvas(bmp))
                FileOutputStream(File(outDir, fileName)).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                bmp.recycle()
            }
        }

        val themes = listOf(
            ThemeMode.LIGHT to "light",
            ThemeMode.DARK to "dark",
            ThemeMode.AMOLED to "amoled"
        )

        // Capture Filing Calendar screenshots (Light, Dark, AMOLED @ 1.3x)
        activeSubView = GstSubView.CALENDAR
        themes.forEach { (mode, suffix) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("calendar_summary_card").assertIsDisplayed()
            capturePng("filing_calendar_${suffix}_130.png")
        }

        // Capture GSTR-2B Reconciliation screenshots (Light, Dark, AMOLED @ 1.3x)
        activeSubView = GstSubView.GSTR2B
        themes.forEach { (mode, suffix) ->
            activeTheme = mode
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("gstr2b_summary_card").assertIsDisplayed()
            capturePng("gstr2b_reco_${suffix}_130.png")
        }

        // Assert all 6 screenshots were written and are non-empty PNGs
        listOf(
            "filing_calendar_light_130.png",
            "filing_calendar_dark_130.png",
            "filing_calendar_amoled_130.png",
            "gstr2b_reco_light_130.png",
            "gstr2b_reco_dark_130.png",
            "gstr2b_reco_amoled_130.png"
        ).forEach { name ->
            val f = File(outDir, name)
            assertTrue("Screenshot $name must exist and be non-empty", f.exists() && f.length() > 1_000L)
        }
    }
}
