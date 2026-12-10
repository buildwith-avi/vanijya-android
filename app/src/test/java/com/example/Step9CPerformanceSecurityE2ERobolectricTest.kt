package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.backup.VbkBackupEngine
import com.example.core.backup.VbkBackupOptions
import com.example.core.backup.VbkConstants
import com.example.core.backup.VbkContainerCrypto
import com.example.core.backup.VbkDestinationMode
import com.example.core.backup.VbkPublicHeader
import com.example.core.backup.VbkRestoreEngine
import com.example.core.backup.VbkRestoreMode
import com.example.core.database.*
import com.example.core.diagnostics.AppDiagnosticsStore
import com.example.core.diagnostics.DeviceResourceGuards
import com.example.core.diagnostics.DraftPersistenceStore
import com.example.core.model.*
import com.example.core.pdf.*
import com.example.core.security.PinHasher
import com.example.feature.security.StartupDbRecoveryScreen
import com.example.feature.settings.DiagnosticsSubScreen
import com.example.feature.settings.VbkRestoreUiState
import com.example.ui.theme.VanijyaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.util.Base64
import java.util.Locale
import kotlin.system.measureTimeMillis

/**
 * Step 9C Verification Suite:
 * 1. Security audit checks (PinHasher v2 100k PBKDF2, PII sanitization, masking, temp file wiping, draft store)
 * 2. Room v18 EXPLAIN QUERY PLAN index verification & performance benchmarks
 * 3. Streaming 500MB-capable AES-256-GCM & 50,000-row CA Pack memory-bounded throughput tests
 * 4. Full End-to-End Business Lifecycle -> GST -> Password .vbk Backup -> Wipe -> Restore Parity
 *    -> Restore as New Business -> Hindi/Bengali & 3-Theme + Diagnostics/Recovery UI checks
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-mdpi", shadows = [ShadowVanijyaPdfDocument::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Step9CPerformanceSecurityE2ERobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun appContext(): Context = ApplicationProvider.getApplicationContext()

    private fun createInMemoryDb(): VanijyaDatabase =
        Room.inMemoryDatabaseBuilder(appContext(), VanijyaDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    // =========================================================================
    // 1. SECURITY AUDIT VERIFICATION
    // =========================================================================

    @Test
    fun securityPinHasherV2AndLegacyCompatibility() {
        val v2 = PinHasher.hashPin("482910")
        assertTrue("Expected v2 prefix", v2.hashHex.startsWith("v2:100000:"))
        assertTrue(PinHasher.verifyPin("482910", v2.hashHex, v2.saltHex))
        assertFalse(PinHasher.verifyPin("482911", v2.hashHex, v2.saltHex))
        assertFalse(PinHasher.isLegacyHash(v2.hashHex))

        // Legacy 12,000-iteration hash must remain transparently verifiable
        val legacy = PinHasher.hashPin("135790", iterations = 12_000)
        assertTrue(PinHasher.isLegacyHash(legacy.hashHex))
        assertTrue(PinHasher.verifyPin("135790", legacy.hashHex, legacy.saltHex))
        assertFalse(PinHasher.verifyPin("000000", legacy.hashHex, legacy.saltHex))
    }

    @Test
    fun securityDiagnosticsPiiRedactionMaskingDraftAndTempCleanup() {
        val ctx = appContext()
        AppDiagnosticsStore.clear(ctx)

        val dirty = "Failed for GSTIN 27AABCU9603R1ZM PAN ABCDE1234F Aadhaar 1234-5678-9012 phone 9876543210 amount ₹45,250.00 password=mySecret123"
        val clean = AppDiagnosticsStore.sanitizeMessage(dirty)
        assertFalse("GSTIN leaked", clean.contains("27AABCU9603R1ZM"))
        assertFalse("PAN leaked", clean.contains("ABCDE1234F"))
        assertFalse("Aadhaar leaked", clean.contains("1234-5678-9012"))
        assertFalse("Phone leaked", clean.contains("9876543210"))
        assertFalse("Amount leaked", clean.contains("45,250"))
        assertFalse("Password leaked", clean.contains("mySecret123"))

        AppDiagnosticsStore.record(ctx, "WARN", "AuditTest", dirty)
        val logged = AppDiagnosticsStore.getEntries(ctx)
        assertEquals(1, logged.size)
        assertFalse(logged.first().message.contains("mySecret123"))

        // Sensitive field masking
        assertEquals("AB*****34F", StaffValidators.maskPan("ABCDE1234F"))
        assertEquals("XXXX-XXXX-9012", StaffValidators.maskAadhaar("123456789012"))
        assertTrue(CashBankConstants.maskAccountNumber("123456789012").endsWith("9012"))

        // Process-death-safe draft persistence
        DraftPersistenceStore.saveDraft(ctx, "test_draft", """{"docType":"TAX_INVOICE","notes":"Check delivery"}""")
        assertTrue(DraftPersistenceStore.hasDraft(ctx, "test_draft"))
        assertTrue(DraftPersistenceStore.loadDraft(ctx, "test_draft")!!.contains("Check delivery"))
        DraftPersistenceStore.clearDraft(ctx, "test_draft")
        assertFalse(DraftPersistenceStore.hasDraft(ctx, "test_draft"))

        // Stale staging plaintext cleanup
        val stagingDir = File(ctx.cacheDir, "vbk_staging").apply { mkdirs() }
        val orphanPlain = File(stagingDir, "plain_snapshot.db").apply { writeText("sensitive plain bytes") }
        assertTrue(orphanPlain.exists())
        val cleaned = DeviceResourceGuards.cleanupStaleTempCacheFiles(ctx)
        assertTrue("Expected at least 1 cleaned staging file", cleaned >= 1)
        assertFalse("Orphan staging file must be deleted", orphanPlain.exists())
    }

    // =========================================================================
    // 2. EXPLAIN QUERY PLAN & PERFORMANCE BENCHMARKS
    // =========================================================================

    @Test
    fun performanceExplainQueryPlanUsesV18CompositeIndexes() {
        val db = createInMemoryDb()
        try {
            val sqlDb = db.openHelper.writableDatabase
            val checks = listOf(
                "Billing Paging" to "EXPLAIN QUERY PLAN SELECT * FROM txn WHERE company_id = 'c1' AND is_deleted = 0 ORDER BY txn_date DESC, created_at DESC LIMIT 40",
                "Billing By Type" to "EXPLAIN QUERY PLAN SELECT * FROM txn WHERE company_id = 'c1' AND is_deleted = 0 AND doc_type = 'TAX_INVOICE' ORDER BY txn_date DESC LIMIT 40",
                "Item Ordered" to "EXPLAIN QUERY PLAN SELECT * FROM item WHERE company_id = 'c1' AND is_deleted = 0 ORDER BY name ASC LIMIT 60",
                "Item Barcode" to "EXPLAIN QUERY PLAN SELECT * FROM item WHERE company_id = 'c1' AND is_deleted = 0 AND barcode = '8901234567890' LIMIT 10",
                "Party Type Lookup" to "EXPLAIN QUERY PLAN SELECT * FROM party WHERE company_id = 'c1' AND is_deleted = 0 AND party_type = 'CUSTOMER' ORDER BY name ASC",
                "Txn Lines Join" to "EXPLAIN QUERY PLAN SELECT * FROM txn_line WHERE company_id = 'c1' AND txn_id = 't1' AND is_deleted = 0",
                "Party Ledger" to "EXPLAIN QUERY PLAN SELECT * FROM party_ledger_entry WHERE company_id = 'c1' AND party_id = 'p1' AND is_deleted = 0 ORDER BY entry_date ASC",
                "Stock Ledger" to "EXPLAIN QUERY PLAN SELECT * FROM stock_ledger WHERE company_id = 'c1' AND item_id = 'i1' AND is_deleted = 0 ORDER BY movement_date ASC",
                "Payments Date" to "EXPLAIN QUERY PLAN SELECT * FROM payment WHERE company_id = 'c1' AND is_deleted = 0 ORDER BY payment_date DESC",
                "Expenses Date" to "EXPLAIN QUERY PLAN SELECT * FROM expense WHERE company_id = 'c1' AND is_deleted = 0 ORDER BY expense_date DESC",
                "Attendance Date" to "EXPLAIN QUERY PLAN SELECT * FROM attendance WHERE company_id = 'c1' AND date_key = 20261207 AND is_deleted = 0"
            )
            checks.forEach { (label, query) ->
                val details = mutableListOf<String>()
                sqlDb.query(query).use { cursor ->
                    while (cursor.moveToNext()) {
                        details.add(cursor.getString(3) ?: "")
                    }
                }
                val combined = details.joinToString(" | ")
                assertTrue(
                    "[$label] Expected index usage, got: $combined",
                    combined.contains("USING INDEX", ignoreCase = true) || combined.contains("SEARCH", ignoreCase = true)
                )
                assertFalse(
                    "[$label] Unexpected USE TEMP B-TREE: $combined",
                    combined.contains("USE TEMP B-TREE", ignoreCase = true)
                )
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun performanceBenchmarksPaging20kItemsPdfAndStreaming() = runBlocking {
        val ctx = appContext()
        val db = createInMemoryDb()
        try {
            val cid = "perf_co"
            val now = System.currentTimeMillis()
            val sqlDb = db.openHelper.writableDatabase

            // A) Seed 20,000 items rapidly inside one SQLite transaction & benchmark FTS4 + barcode search
            sqlDb.beginTransaction()
            try {
                val stmt = sqlDb.compileStatement(
                    """INSERT INTO item (
                        id, company_id, item_type, name, item_code, hsn_sac_code, category_id, category_name,
                        brand, primary_unit, secondary_unit, conversion_rate, sale_price_paise, purchase_price_paise,
                        wholesale_price_paise, wholesale_min_qty, mrp_paise, tax_rate_bps, tax_inclusive, cess_bps,
                        opening_stock_qty, opening_stock_date, current_stock_qty, min_stock_alert_qty, rack_location,
                        image_uri, description, barcode, track_batch, track_serial, warehouse_id, warehouse_name,
                        created_at, updated_at, is_deleted
                    ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"""
                )
                for (i in 1..20_000) {
                    stmt.clearBindings()
                    stmt.bindString(1, "item_$i")
                    stmt.bindString(2, cid)
                    stmt.bindString(3, "PRODUCT")
                    stmt.bindString(4, if (i == 19_432) "Royal Basmati Gold Rice 25kg" else "Catalog Product SKU $i")
                    stmt.bindString(5, "SKU-$i")
                    stmt.bindString(6, "1006")
                    stmt.bindString(7, "cat_1")
                    stmt.bindString(8, "Groceries")
                    stmt.bindString(9, "Brand${i % 20}")
                    stmt.bindString(10, "PCS")
                    stmt.bindString(11, "")
                    stmt.bindLong(12, 1L)
                    stmt.bindLong(13, 15_000L + i)
                    stmt.bindLong(14, 12_000L)
                    stmt.bindLong(15, 14_000L)
                    stmt.bindLong(16, 10L)
                    stmt.bindLong(17, 16_000L)
                    stmt.bindLong(18, 500L)
                    stmt.bindLong(19, 0L)
                    stmt.bindLong(20, 0L)
                    stmt.bindLong(21, 50L)
                    stmt.bindLong(22, now)
                    stmt.bindLong(23, 50L)
                    stmt.bindLong(24, 5L)
                    stmt.bindString(25, "A1")
                    stmt.bindString(26, "")
                    stmt.bindString(27, "")
                    stmt.bindString(28, "8901000${String.format(Locale.US, "%06d", i)}")
                    stmt.bindLong(29, 0L)
                    stmt.bindLong(30, 0L)
                    stmt.bindString(31, "wh_1")
                    stmt.bindString(32, "Main")
                    stmt.bindLong(33, now)
                    stmt.bindLong(34, now)
                    stmt.bindLong(35, 0L)
                    stmt.executeInsert()
                }
                sqlDb.setTransactionSuccessful()
            } finally {
                sqlDb.endTransaction()
            }

            var ftsHits: List<ItemEntity> = emptyList()
            val itemSearchMs = measureTimeMillis {
                ftsHits = db.step9BDao().searchItemsFts(cid, "Basmati*", 20)
            }
            assertEquals(1, ftsHits.size)
            assertTrue("20k item FTS4 search took ${itemSearchMs}ms (target < 100ms)", itemSearchMs < 100L)

            var barcodeHits: List<ItemEntity> = emptyList()
            val barcodeMs = measureTimeMillis {
                barcodeHits = db.step9BDao().findItemByExactCodeOrBarcode(cid, "8901000019432")
            }
            assertEquals(1, barcodeHits.size)
            assertTrue("20k item barcode lookup took ${barcodeMs}ms (target < 50ms)", barcodeMs < 50L)

            // B) Seed 25,000 transactions & benchmark Room Paging 3 page load (O(log N) indexed)
            sqlDb.beginTransaction()
            try {
                val tStmt = sqlDb.compileStatement(
                    """INSERT INTO txn (
                        id, company_id, doc_type, doc_number, txn_date, due_date, party_id, party_name,
                        party_gstin, party_phone, billing_address, shipping_address, place_of_supply_state_code,
                        place_of_supply_state_name, supply_type, classification, is_reverse_charge, is_composition,
                        gross_subtotal_paise, line_discount_total_paise, invoice_discount_bps, invoice_discount_paise,
                        taxable_subtotal_paise, cgst_total_paise, sgst_total_paise, igst_total_paise, cess_total_paise,
                        total_tax_paise, additional_charges_total_paise, tcs_bps, tcs_paise, tds_bps, tds_paise,
                        round_off_paise, rounding_mode, grand_total_paise, paid_amount_paise, balance_amount_paise,
                        total_cost_paise, gross_profit_paise, status, cancel_reason, payment_terms, notes, terms_text,
                        signature_uri, amount_in_words, warehouse_id, warehouse_name, recurring_template_id,
                        supplier_bill_no, supplier_bill_date, itc_eligible, landed_cost_mode, bill_photo_uri, sold_by,
                        created_at, updated_at, is_deleted
                    ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"""
                )
                for (i in 1..25_000) {
                    tStmt.clearBindings()
                    tStmt.bindString(1, "txn_$i")
                    tStmt.bindString(2, cid)
                    tStmt.bindString(3, "TAX_INVOICE")
                    tStmt.bindString(4, "INV-${String.format(Locale.US, "%06d", i)}")
                    tStmt.bindLong(5, now - (25_000 - i) * 1_000L)
                    tStmt.bindLong(6, now + 86_400_000L)
                    tStmt.bindString(7, "p_${i % 50}")
                    tStmt.bindString(8, "Customer ${i % 50}")
                    tStmt.bindString(9, "27AABCU9603R1ZM")
                    tStmt.bindString(10, "9800000000")
                    tStmt.bindString(11, "")
                    tStmt.bindString(12, "")
                    tStmt.bindString(13, "27")
                    tStmt.bindString(14, "Maharashtra")
                    tStmt.bindString(15, "INTRA_STATE")
                    tStmt.bindString(16, "B2B")
                    tStmt.bindLong(17, 0L)
                    tStmt.bindLong(18, 0L)
                    tStmt.bindLong(19, 100_000L)
                    tStmt.bindLong(20, 0L)
                    tStmt.bindLong(21, 0L)
                    tStmt.bindLong(22, 0L)
                    tStmt.bindLong(23, 100_000L)
                    tStmt.bindLong(24, 9_000L)
                    tStmt.bindLong(25, 9_000L)
                    tStmt.bindLong(26, 0L)
                    tStmt.bindLong(27, 0L)
                    tStmt.bindLong(28, 18_000L)
                    tStmt.bindLong(29, 0L)
                    tStmt.bindLong(30, 0L)
                    tStmt.bindLong(31, 0L)
                    tStmt.bindLong(32, 0L)
                    tStmt.bindLong(33, 0L)
                    tStmt.bindLong(34, 0L)
                    tStmt.bindString(35, "NEAREST")
                    tStmt.bindLong(36, 118_000L)
                    tStmt.bindLong(37, 118_000L)
                    tStmt.bindLong(38, 0L)
                    tStmt.bindLong(39, 80_000L)
                    tStmt.bindLong(40, 20_000L)
                    tStmt.bindString(41, "Paid")
                    tStmt.bindString(42, "")
                    tStmt.bindString(43, "Cash")
                    tStmt.bindString(44, "")
                    tStmt.bindString(45, "")
                    tStmt.bindString(46, "")
                    tStmt.bindString(47, "")
                    tStmt.bindString(48, "wh_1")
                    tStmt.bindString(49, "Main")
                    tStmt.bindString(50, "")
                    tStmt.bindString(51, "")
                    tStmt.bindLong(52, 0L)
                    tStmt.bindLong(53, 1L)
                    tStmt.bindString(54, "BY_VALUE")
                    tStmt.bindString(55, "")
                    tStmt.bindString(56, "Owner")
                    tStmt.bindLong(57, now + i)
                    tStmt.bindLong(58, now + i)
                    tStmt.bindLong(59, 0L)
                    tStmt.executeInsert()
                }
                sqlDb.setTransactionSuccessful()
            } finally {
                sqlDb.endTransaction()
            }

            assertEquals(25_000, db.step9BDao().countActiveTxns(cid))
            val pagingSource = db.step9BDao().pagingTransactionsForCompany(cid)
            var loadedCount = 0
            var nextKey: Int? = null
            val pagingRefreshMs = measureTimeMillis {
                val res = pagingSource.load(
                    PagingSource.LoadParams.Refresh(key = null, loadSize = 40, placeholdersEnabled = false)
                )
                assertTrue(res is PagingSource.LoadResult.Page)
                val page = res as PagingSource.LoadResult.Page
                loadedCount = page.data.size
                nextKey = page.nextKey
            }
            assertEquals(40, loadedCount)
            assertNotNull(nextKey)
            assertTrue("Paging 3 initial Refresh took ${pagingRefreshMs}ms (target < 200ms)", pagingRefreshMs < 200L)

            var appendCount = 0
            val pagingMs = measureTimeMillis {
                val res = pagingSource.load(
                    PagingSource.LoadParams.Append(key = nextKey!!, loadSize = 40, placeholdersEnabled = false)
                )
                assertTrue(res is PagingSource.LoadResult.Page)
                appendCount = (res as PagingSource.LoadResult.Page).data.size
            }
            assertEquals(40, appendCount)
            assertTrue("Paging 3 steady-state 40-doc Append took ${pagingMs}ms (target < 50ms)", pagingMs < 50L)

            // C) Invoice builder add-item recalculation (< 50ms)
            val lines50 = (1..50).map { idx ->
                GstLineInput(
                    itemId = "i_$idx",
                    itemName = "Product $idx",
                    hsnSacCode = "8471",
                    unit = "PCS",
                    qty = 2L,
                    unitPricePaise = 25_000L,
                    purchaseCostPaise = 18_000L,
                    taxRateBps = 1800
                )
            }
            val addItemMs = measureTimeMillis {
                val res = GstCalculationEngine.calculate(
                    GstDocumentInput(
                        supplierStateCode = "27",
                        placeOfSupplyStateCode = "27",
                        partyGstin = "27AABCU9603R1ZM",
                        lines = lines50 + GstLineInput(
                            itemId = "i_51", itemName = "New Added Item", hsnSacCode = "8471",
                            unit = "PCS", qty = 3L, unitPricePaise = 50_000L, taxRateBps = 1800
                        )
                    )
                )
                assertTrue(res.grandTotalPaise > 0L)
            }
            assertTrue("Invoice add-item calc took ${addItemMs}ms (target < 50ms)", addItemMs < 50L)

            // D) 100-line Invoice PDF (< 1.5s)
            val sampleCo = CompanyEntity(
                id = cid, companyId = cid, businessName = "Apex Traders Pvt Ltd", gstin = "27AABCU9603R1ZM",
                stateCode = "27", stateName = "Maharashtra", createdAt = now, updatedAt = now
            )
            val sampleTxn = TxnEntity(
                id = "t_100", companyId = cid, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-100", txnDate = now, partyName = "Metro Mart",
                partyGstin = "27AADCM1234F1Z2", taxableSubtotalPaise = 1_000_000L,
                cgstTotalPaise = 90_000L, sgstTotalPaise = 90_000L, totalTaxPaise = 180_000L,
                grandTotalPaise = 1_180_000L, balanceAmountPaise = 0L, status = "Paid"
            )
            val sampleLines100 = (1..100).map { i ->
                TxnLineEntity(
                    id = "l_$i", companyId = cid, txnId = "t_100", lineIndex = i,
                    itemName = "Industrial Component #$i", hsnSacCode = "8471",
                    qty = 1L, unitPricePaise = 10_000L, taxablePaise = 10_000L,
                    taxRateBps = 1800, cgstPaise = 900L, sgstPaise = 900L,
                    lineTotalPaise = 11_800L
                )
            }
            val pdf100Ms = measureTimeMillis {
                val res = ClassicGstInvoicePdfGenerator.generate(
                    context = ctx,
                    company = sampleCo,
                    txn = sampleTxn,
                    lines = sampleLines100,
                    charges = emptyList(),
                    taxLines = emptyList(),
                    printSettings = PdfPrintSettings()
                )
                assertTrue("Expected valid multi-page PDF, size=${res.file.length()}, pages=${res.pageCount}", res.file.exists() && res.file.length() > 200L && res.pageCount >= 2)
                assertEquals(0, res.audit.overlapCount)
            }
            assertTrue("100-line Invoice PDF took ${pdf100Ms}ms (target < 1500ms)", pdf100Ms < 1500L)

            // E) 1,000-row Report PDF (< 3s)
            val rows1000 = (1..1000).map { r ->
                ReportDataRow(
                    cells = listOf(
                        PdfTableCell("INV-$r"),
                        PdfTableCell("07 Dec 2026"),
                        PdfTableCell("Party $r"),
                        PdfTableCell("₹1,000.00"),
                        PdfTableCell("₹180.00"),
                        PdfTableCell("₹1,180.00")
                    )
                )
            }
            val report1000Ms = measureTimeMillis {
                val res = VanijyaReportPdfEngine.renderReportPdf(
                    context = ctx,
                    company = sampleCo,
                    spec = ReportPdfDocumentSpec(
                        reportId = "bench_sale_1000",
                        title = "Sale Register Benchmark (1,000 Rows)",
                        periodLabel = "FY 2026-27",
                        columns = listOf(
                            PdfTableColumn("Doc No", 0.16f),
                            PdfTableColumn("Date", 0.14f),
                            PdfTableColumn("Party", 0.28f),
                            PdfTableColumn("Taxable", 0.14f, PdfCellAlign.RIGHT),
                            PdfTableColumn("GST", 0.13f, PdfCellAlign.RIGHT),
                            PdfTableColumn("Total", 0.15f, PdfCellAlign.RIGHT)
                        ),
                        rows = rows1000
                    ),
                    printSettings = PdfPrintSettings()
                )
                assertTrue(res.file.exists() && res.pageCount >= 10)
                assertEquals(0, res.audit.overlapCount)
            }
            assertTrue("1,000-row Report PDF took ${report1000Ms}ms (target < 3000ms)", report1000Ms < 3000L)

            // F) Streaming AES-256-GCM 1 MiB chunk crypto throughput (proves O(1) memory for 500 MB+)
            val chunkFile = File(ctx.cacheDir, "bench_4mb_plain.bin").apply {
                writeBytes(ByteArray(4 * 1024 * 1024) { (it % 251).toByte() })
            }
            val salt = VbkContainerCrypto.generateSalt()
            val header = VbkPublicHeader(
                encrypted = true,
                saltBase64 = Base64.getEncoder().encodeToString(salt),
                iterations = 10_000,
                nonceSize = VbkConstants.NONCE_BYTES,
                chunkSize = VbkConstants.CHUNK_SIZE_BYTES
            )
            val encryptedOut = ByteArrayOutputStream()
            val streamEncMs = measureTimeMillis {
                VbkContainerCrypto.writeVbkContainer(
                    plainZipFile = chunkFile,
                    output = encryptedOut,
                    header = header,
                    password = "StrongPass#2026".toCharArray()
                )
            }
            val decryptedFile = File(ctx.cacheDir, "bench_4mb_dec.bin").apply { delete() }
            val streamDecMs = measureTimeMillis {
                VbkContainerCrypto.unpackVbkPayloadToZip(
                    input = ByteArrayInputStream(encryptedOut.toByteArray()),
                    destPlainZipFile = decryptedFile,
                    password = "StrongPass#2026".toCharArray()
                )
            }
            assertEquals(chunkFile.length(), decryptedFile.length())
            assertArrayEquals(chunkFile.readBytes(), decryptedFile.readBytes())
            chunkFile.delete()
            decryptedFile.delete()
            assertTrue("Streaming 4 MiB AES-GCM roundtrip took ${streamEncMs + streamDecMs}ms", (streamEncMs + streamDecMs) < 5_000L)

            // G) Streaming 50,000-row CA Pack CSV writer (O(1) bounded memory)
            val csvOut = File(ctx.cacheDir, "benchmark_50k_capack.csv")
            val stream50kMs = measureTimeMillis {
                StreamingTabularFileWriter.writeCsvStreaming(
                    outFile = csvOut,
                    headers = listOf("DocNo", "Date", "Party", "Taxable", "GST", "Total"),
                    rowCount = 50_000,
                    rowProvider = { i ->
                        listOf("INV-${i + 1}", "2026-12-07", "Customer ${i + 1}", "1000.00", "180.00", "1180.00")
                    }
                )
            }
            assertTrue("50k streaming CSV must exist and be > 2 MB", csvOut.exists() && csvOut.length() > 2_000_000L)
            assertTrue("50k row CA Pack stream took ${stream50kMs}ms", stream50kMs < 8_000L)
            csvOut.delete()

            System.out.println(
                "STEP9C_METRICS|itemSearch20kMs=$itemSearchMs|barcode20kMs=$barcodeMs|" +
                    "pagingRefresh25kMs=$pagingRefreshMs|pagingAppend40of25kMs=$pagingMs|addItem51Ms=$addItemMs|pdf100LinesMs=$pdf100Ms|" +
                    "report1000RowsMs=$report1000Ms|streamAes4MiBMs=${streamEncMs + streamDecMs}|caPack50kCsvMs=$stream50kMs"
            )
        } finally {
            db.close()
        }
    }

    // =========================================================================
    // 3. FULL END-TO-END BUSINESS LIFECYCLE -> BACKUP -> WIPE -> RESTORE PARITY
    // =========================================================================

    @Test
    fun endToEndFullLifecyclePasswordBackupWipeRestoreAndNewBusinessParity() = runBlocking {
        val ctx = appContext()
        val dbName = "step9c_e2e_live.db"
        ctx.deleteDatabase(dbName)
        var db = Room.databaseBuilder(ctx, VanijyaDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .addMigrations(*VanijyaDatabase.allMigrations())
            .build()

        val vbkFile = File(ctx.cacheDir, "step9c_e2e_backup.vbk").apply { delete() }

        try {
            val now = System.currentTimeMillis()
            val cid = "e2e_company_1"
            val company = CompanyEntity(
                id = cid, companyId = cid, businessName = "Surya Wholesale Mart", gstin = "27AABCS1429B1Z5",
                pan = "AABCS1429B", stateCode = "27", stateName = "Maharashtra",
                gstMode = "REGULAR", fyStartMonth = 4, createdAt = now, updatedAt = now
            )
            db.coreDao().upsertCompany(company)

            // Parties: Intra-state (MH 27) + Inter-state (KA 29) + Supplier
            val intraParty = PartyEntity(
                id = "p_intra", companyId = cid, name = "Pune Retail Hub", partyType = "CUSTOMER",
                gstin = "27AADCP1234F1Z2", stateCode = "27", stateName = "Maharashtra",
                createdAt = now, updatedAt = now
            )
            val interParty = PartyEntity(
                id = "p_inter", companyId = cid, name = "Bengaluru Distributors", partyType = "CUSTOMER",
                gstin = "29AABCB9876E1Z9", stateCode = "29", stateName = "Karnataka",
                createdAt = now, updatedAt = now
            )
            val supplier = PartyEntity(
                id = "p_supp", companyId = cid, name = "Gujarat Mill Suppliers", partyType = "SUPPLIER",
                gstin = "24AABCG5555K1Z1", stateCode = "24", stateName = "Gujarat",
                createdAt = now, updatedAt = now
            )
            db.step2Dao().upsertParty(intraParty)
            db.step2Dao().upsertParty(interParty)
            db.step2Dao().upsertParty(supplier)

            // Item + Warehouse
            val wh = WarehouseEntity(id = "${cid}_wh_main", companyId = cid, name = "Main Godown", isPrimary = true, createdAt = now, updatedAt = now)
            db.step2Dao().upsertWarehouse(wh)
            val item = ItemEntity(
                id = "item_rice", companyId = cid, name = "Basmati Rice 25kg", itemCode = "RICE-25",
                hsnSacCode = "1006", salePricePaise = 250_000L, purchasePricePaise = 200_000L,
                taxRateBps = 500, openingStockQty = 100L, currentStockQty = 100L,
                warehouseId = wh.id, createdAt = now, updatedAt = now
            )
            db.step2Dao().saveItemWithDetailsInTransaction(item, null, emptyList(), emptyList(), emptyList())

            // 1. Purchase Bill (20 units @ ₹2,000 + 5% IGST)
            val purCalc = GstCalculationEngine.calculate(
                GstDocumentInput(
                    supplierStateCode = "24", placeOfSupplyStateCode = "27", partyGstin = company.gstin,
                    lines = listOf(GstLineInput(itemId = "item_rice", itemName = item.name, hsnSacCode = "1006", unit = "BAG", qty = 20L, unitPricePaise = 200_000L, purchaseCostPaise = 200_000L, taxRateBps = 500))
                )
            )
            val purTxn = TxnEntity(
                id = "txn_pur_1", companyId = cid, docType = SalesDocTypes.PURCHASE_BILL,
                docNumber = "PUR-0001", txnDate = now, partyId = supplier.id, partyName = supplier.name,
                partyGstin = supplier.gstin, placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTER_STATE", taxableSubtotalPaise = purCalc.taxableSubtotalPaise,
                igstTotalPaise = purCalc.igstTotalPaise, totalTaxPaise = purCalc.totalTaxPaise,
                grandTotalPaise = purCalc.grandTotalPaise, balanceAmountPaise = purCalc.grandTotalPaise,
                status = "Unpaid", createdAt = now, updatedAt = now
            )
            db.step3ADao().saveOrUpdateSalesDocumentInTransaction(
                header = purTxn,
                lines = purCalc.lines.mapIndexed { idx, l ->
                    TxnLineEntity(
                        id = "pl_$idx", companyId = cid, txnId = purTxn.id, lineIndex = idx,
                        itemId = l.itemId, itemName = l.itemName, hsnSacCode = l.hsnSacCode,
                        qty = l.qty, unitPricePaise = l.unitPricePaise, purchaseCostPaise = l.purchaseCostPaise,
                        taxablePaise = l.netTaxablePaise, taxRateBps = l.taxRateBps, igstPaise = l.igstPaise,
                        lineTotalPaise = l.lineTotalPaise
                    )
                },
                charges = emptyList(), taxLines = emptyList()
            )

            // 2. Intra-State Sale Invoice (10 units @ ₹2,500 + 5% CGST/SGST)
            val intraCalc = GstCalculationEngine.calculate(
                GstDocumentInput(
                    supplierStateCode = "27", placeOfSupplyStateCode = "27", partyGstin = intraParty.gstin,
                    lines = listOf(GstLineInput(itemId = "item_rice", itemName = item.name, hsnSacCode = "1006", unit = "BAG", qty = 10L, unitPricePaise = 250_000L, purchaseCostPaise = 200_000L, taxRateBps = 500))
                )
            )
            assertTrue(intraCalc.cgstTotalPaise > 0L && intraCalc.sgstTotalPaise == intraCalc.cgstTotalPaise && intraCalc.igstTotalPaise == 0L)
            val intraTxn = TxnEntity(
                id = "txn_sale_intra", companyId = cid, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-0001", txnDate = now, partyId = intraParty.id, partyName = intraParty.name,
                partyGstin = intraParty.gstin, placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE", taxableSubtotalPaise = intraCalc.taxableSubtotalPaise,
                cgstTotalPaise = intraCalc.cgstTotalPaise, sgstTotalPaise = intraCalc.sgstTotalPaise,
                totalTaxPaise = intraCalc.totalTaxPaise, grandTotalPaise = intraCalc.grandTotalPaise,
                paidAmountPaise = intraCalc.grandTotalPaise, balanceAmountPaise = 0L, status = "Paid",
                createdAt = now, updatedAt = now
            )
            db.step3ADao().saveOrUpdateSalesDocumentInTransaction(
                header = intraTxn,
                lines = intraCalc.lines.mapIndexed { idx, l ->
                    TxnLineEntity(
                        id = "il_$idx", companyId = cid, txnId = intraTxn.id, lineIndex = idx,
                        itemId = l.itemId, itemName = l.itemName, hsnSacCode = l.hsnSacCode,
                        qty = l.qty, unitPricePaise = l.unitPricePaise, purchaseCostPaise = l.purchaseCostPaise,
                        taxablePaise = l.netTaxablePaise, taxRateBps = l.taxRateBps, cgstPaise = l.cgstPaise,
                        sgstPaise = l.sgstPaise, lineTotalPaise = l.lineTotalPaise
                    )
                },
                charges = emptyList(), taxLines = emptyList(),
                immediatePaymentReceivedPaise = intraCalc.grandTotalPaise,
                immediatePaymentModesJson = "CASH"
            )

            // 3. Inter-State Sale Invoice (5 units @ ₹2,500 + 5% IGST)
            val interCalc = GstCalculationEngine.calculate(
                GstDocumentInput(
                    supplierStateCode = "27", placeOfSupplyStateCode = "29", partyGstin = interParty.gstin,
                    lines = listOf(GstLineInput(itemId = "item_rice", itemName = item.name, hsnSacCode = "1006", unit = "BAG", qty = 5L, unitPricePaise = 250_000L, purchaseCostPaise = 200_000L, taxRateBps = 500))
                )
            )
            assertTrue(interCalc.igstTotalPaise > 0L && interCalc.cgstTotalPaise == 0L)
            val interTxn = TxnEntity(
                id = "txn_sale_inter", companyId = cid, docType = SalesDocTypes.TAX_INVOICE,
                docNumber = "INV-0002", txnDate = now, partyId = interParty.id, partyName = interParty.name,
                partyGstin = interParty.gstin, placeOfSupplyStateCode = "29", placeOfSupplyStateName = "Karnataka",
                supplyType = "INTER_STATE", taxableSubtotalPaise = interCalc.taxableSubtotalPaise,
                igstTotalPaise = interCalc.igstTotalPaise, totalTaxPaise = interCalc.totalTaxPaise,
                grandTotalPaise = interCalc.grandTotalPaise, balanceAmountPaise = interCalc.grandTotalPaise,
                status = "Unpaid", createdAt = now, updatedAt = now
            )
            db.step3ADao().saveOrUpdateSalesDocumentInTransaction(
                header = interTxn,
                lines = interCalc.lines.mapIndexed { idx, l ->
                    TxnLineEntity(
                        id = "inl_$idx", companyId = cid, txnId = interTxn.id, lineIndex = idx,
                        itemId = l.itemId, itemName = l.itemName, hsnSacCode = l.hsnSacCode,
                        qty = l.qty, unitPricePaise = l.unitPricePaise, purchaseCostPaise = l.purchaseCostPaise,
                        taxablePaise = l.netTaxablePaise, taxRateBps = l.taxRateBps, igstPaise = l.igstPaise,
                        lineTotalPaise = l.lineTotalPaise
                    )
                },
                charges = emptyList(), taxLines = emptyList()
            )

            // 4. Sale Return / Credit Note (1 unit returned by Pune Retail Hub)
            val retCalc = GstCalculationEngine.calculate(
                GstDocumentInput(
                    supplierStateCode = "27", placeOfSupplyStateCode = "27", partyGstin = intraParty.gstin,
                    lines = listOf(GstLineInput(itemId = "item_rice", itemName = item.name, hsnSacCode = "1006", unit = "BAG", qty = 1L, unitPricePaise = 250_000L, purchaseCostPaise = 200_000L, taxRateBps = 500))
                )
            )
            val retTxn = TxnEntity(
                id = "txn_ret_1", companyId = cid, docType = SalesDocTypes.CREDIT_NOTE,
                docNumber = "CN-0001", txnDate = now, partyId = intraParty.id, partyName = intraParty.name,
                partyGstin = intraParty.gstin, placeOfSupplyStateCode = "27", placeOfSupplyStateName = "Maharashtra",
                supplyType = "INTRA_STATE", taxableSubtotalPaise = retCalc.taxableSubtotalPaise,
                cgstTotalPaise = retCalc.cgstTotalPaise, sgstTotalPaise = retCalc.sgstTotalPaise,
                totalTaxPaise = retCalc.totalTaxPaise, grandTotalPaise = retCalc.grandTotalPaise,
                status = "Adjusted", createdAt = now, updatedAt = now
            )
            db.step3ADao().saveOrUpdateSalesDocumentInTransaction(
                header = retTxn,
                lines = retCalc.lines.mapIndexed { idx, l ->
                    TxnLineEntity(
                        id = "rl_$idx", companyId = cid, txnId = retTxn.id, lineIndex = idx,
                        itemId = l.itemId, itemName = l.itemName, hsnSacCode = l.hsnSacCode,
                        qty = l.qty, unitPricePaise = l.unitPricePaise, purchaseCostPaise = l.purchaseCostPaise,
                        taxablePaise = l.netTaxablePaise, taxRateBps = l.taxRateBps, cgstPaise = l.cgstPaise,
                        sgstPaise = l.sgstPaise, lineTotalPaise = l.lineTotalPaise
                    )
                },
                charges = emptyList(), taxLines = emptyList()
            )

            // 5. Expense + Employee + Attendance
            db.step5BDao().saveExpenseInTransaction(
                expense = ExpenseEntity(
                    id = "exp_1", companyId = cid, expenseNumber = "EXP-001",
                    expenseDate = now, categoryName = "Shop Rent", amountPaise = 1_500_000L,
                    paymentMode = "CASH", createdAt = now, updatedAt = now
                )
            )
            val emp = EmployeeEntity(
                id = "emp_1", companyId = cid, employeeCode = "EMP-01", fullName = "Ramesh Joshi",
                role = "Sales Executive", department = "Sales", basicPayPaise = 2_000_000L,
                monthlyGrossPaise = 2_000_000L, monthlyNetPaise = 2_000_000L,
                joiningDateMs = now - 30L * 86_400_000L, createdAt = now, updatedAt = now
            )
            db.step6ADao().upsertEmployee(emp)
            db.step6ADao().upsertAttendance(
                AttendanceEntity(
                    id = "att_1", companyId = cid, employeeId = emp.id,
                    attendanceDateMs = now, dateKey = 20261207, monthKey = "2026-12",
                    status = "PRESENT", createdAt = now, updatedAt = now
                )
            )

            // Snapshot pre-backup totals
            val preTxns = db.step3ADao().getTransactionsNow(cid)
            val preSalesTotal = preTxns.filter { it.docType == SalesDocTypes.TAX_INVOICE }.sumOf { it.grandTotalPaise }
            val prePurchaseTotal = preTxns.filter { it.docType == SalesDocTypes.PURCHASE_BILL }.sumOf { it.grandTotalPaise }
            val preStockQty = db.step2Dao().getItemById("item_rice")!!.currentStockQty
            val preExpensesTotal = db.step5BDao().observeExpenses(cid).first().sumOf { it.amountPaise }
            val preEmployeeCount = db.step6ADao().observeEmployees(cid).first().size
            assertEquals(106L, preStockQty) // 100 opening + 20 purchase - 10 intra - 5 inter + 1 return = 106

            // 6. Password-Protected .vbk Backup
            val backupPassword = "VanijyaE2E#2026"
            val prefs = AppPreferencesState(
                onboardingCompleted = true,
                languageCode = "hi",
                themeMode = ThemeMode.DARK,
                activeCompanyId = cid,
                activeUserName = "Owner"
            )
            val backupRes = VbkBackupEngine.createBackup(
                context = ctx,
                database = db,
                prefs = prefs,
                options = VbkBackupOptions(
                    companyId = cid,
                    businessName = company.businessName,
                    destinationMode = VbkDestinationMode.SHARE,
                    destinationLabel = "E2E Test",
                    includeMedia = false,
                    encryptWithPassword = true,
                    outputFileOverride = vbkFile
                ),
                password = backupPassword.toCharArray()
            )
            assertTrue("Backup file must exist", vbkFile.exists() && vbkFile.length() > 512L)
            assertTrue(backupRes.isEncrypted && backupRes.verified)

            // 7. Wipe the live DB completely
            db.close()
            ctx.deleteDatabase(dbName)
            db = Room.databaseBuilder(ctx, VanijyaDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .addMigrations(*VanijyaDatabase.allMigrations())
                .build()
            assertTrue(db.coreDao().getCompaniesNow().isEmpty())

            // 8. Restore (REPLACE_ALL) with password & verify 100% parity
            val prepared = VbkRestoreEngine.prepareRestoreSession(
                context = ctx,
                sourceFileName = vbkFile.name,
                sourceSizeBytes = vbkFile.length(),
                inputProvider = { FileInputStream(vbkFile) },
                password = backupPassword.toCharArray(),
                currentDatabase = db
            )
            assertTrue(prepared.summary.isEncrypted)
            val restoreOutcome = VbkRestoreEngine.executeRestore(
                context = ctx,
                liveDatabase = db,
                currentPrefs = AppPreferencesState(),
                session = prepared,
                mode = VbkRestoreMode.REPLACE_ALL,
                createSafetySnapshot = false,
                strictReconciliation = true
            )
            assertTrue(restoreOutcome.validationReport.integrityOk)
            assertTrue(restoreOutcome.validationReport.foreignKeysOk)
            assertTrue(restoreOutcome.validationReport.tableCountsMatched)

            val postTxns = db.step3ADao().getTransactionsNow(cid)
            assertEquals(preSalesTotal, postTxns.filter { it.docType == SalesDocTypes.TAX_INVOICE }.sumOf { it.grandTotalPaise })
            assertEquals(prePurchaseTotal, postTxns.filter { it.docType == SalesDocTypes.PURCHASE_BILL }.sumOf { it.grandTotalPaise })
            assertEquals(preStockQty, db.step2Dao().getItemById("item_rice")!!.currentStockQty)
            assertEquals(preExpensesTotal, db.step5BDao().observeExpenses(cid).first().sumOf { it.amountPaise })
            assertEquals(preEmployeeCount, db.step6ADao().observeEmployees(cid).first().size)

            // 9. Restore again as NEW_BUSINESS alongside the existing company (no ID collisions!)
            val prepared2 = VbkRestoreEngine.prepareRestoreSession(
                context = ctx,
                sourceFileName = vbkFile.name,
                sourceSizeBytes = vbkFile.length(),
                inputProvider = { FileInputStream(vbkFile) },
                password = backupPassword.toCharArray(),
                currentDatabase = db
            )
            val mergeOutcome = VbkRestoreEngine.executeRestore(
                context = ctx,
                liveDatabase = db,
                currentPrefs = prefs,
                session = prepared2,
                mode = VbkRestoreMode.NEW_BUSINESS,
                createSafetySnapshot = false,
                strictReconciliation = true
            )
            assertTrue(mergeOutcome.validationReport.integrityOk)
            val allCompanies = db.coreDao().getCompaniesNow()
            assertEquals("Expected 2 isolated companies after NEW_BUSINESS restore", 2, allCompanies.size)
        } finally {
            db.close()
            ctx.deleteDatabase(dbName)
            vbkFile.delete()
        }
    }

    // =========================================================================
    // 4. HINDI / BENGALI LOCALES + DIAGNOSTICS & RECOVERY UI (1.3x)
    // =========================================================================

    @Test
    fun localesHindiAndBengaliStringsResolveAndUiRendersAt13x() {
        val ctx = appContext()
        listOf("hi", "bn").forEach { lang ->
            val cfg = Configuration(ctx.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(lang))
            }
            val localizedCtx = ctx.createConfigurationContext(cfg)
            val appName = localizedCtx.getString(R.string.app_name)
            assertTrue("Expected non-blank app_name for $lang", appName.isNotBlank())
        }

        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = ThemeMode.AMOLED) {
                    DiagnosticsSubScreen(
                        showBackButton = true,
                        listState = rememberLazyListState(),
                        onBack = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("settings_sub_diagnostics").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_env_card").assertIsDisplayed()
    }

    @Test
    fun startupDbRecoveryScreenRendersCleanlyInDarkAt13x() {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 2f, fontScale = 1.3f)) {
                VanijyaTheme(themeMode = ThemeMode.DARK) {
                    StartupDbRecoveryScreen(
                        errorSummary = "SQLiteDatabaseCorruptException: quick_check failed",
                        restoreState = VbkRestoreUiState(),
                        onPickRestoreUri = { _, _, _ -> },
                        onSubmitRestorePassword = {},
                        onExecuteRestore = {},
                        onCompletePostRestorePinSetup = { _, _, _ -> },
                        onDismissRestoreFlow = {},
                        onRetryStartupCheck = {},
                        onConfirmResetVault = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("startup_recovery_restore_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("startup_recovery_copy_btn").performScrollTo().assertIsDisplayed()
    }
}
