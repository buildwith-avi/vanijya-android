package com.example.core.backup

import android.content.Context
import androidx.room.withTransaction
import com.example.core.database.ItemEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.VanijyaDatabase
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

// ============================================================================
// STEP 8B: BEST-EFFORT VYAPAR IMPORT ENGINE (OFFLINE)
// - Accepts Vyapar Excel (.xlsx) or CSV exports for:
//   1. Parties (Party Report / All Parties)
//   2. Items (Item Report / Stock Summary)
//   3. Opening Balances (optional separate Vyapar Party Balances sheet)
// - Auto-detects Vyapar column names, shows mapping preview & summary
// - Imports Parties, Items (with stock & prices) & Opening Balances in ONE
//   Room transaction with Skip / Update / Create duplicates policy
// - Produces a detailed result report + downloadable CSV of skipped/error rows
// ============================================================================

data class VyaparRowPreview(
    val sourceKind: String, // PARTY | ITEM | BALANCE
    val rowNumber: Int,
    val title: String,
    val detail: String,
    val values: Map<String, String>,
    val error: String? = null,
    val isDuplicate: Boolean = false,
    val existingId: String? = null
)

data class VyaparImportPreview(
    val partiesFileName: String = "",
    val itemsFileName: String = "",
    val balancesFileName: String = "",
    val partyColumnMappings: Map<String, String> = emptyMap(), // Vanijya field -> detected Vyapar header
    val itemColumnMappings: Map<String, String> = emptyMap(),
    val balanceColumnMappings: Map<String, String> = emptyMap(),
    val partyRows: List<VyaparRowPreview> = emptyList(),
    val itemRows: List<VyaparRowPreview> = emptyList(),
    val balanceRows: List<VyaparRowPreview> = emptyList()
) {
    val allRows: List<VyaparRowPreview> get() = partyRows + itemRows + balanceRows
    val validPartyCount: Int get() = partyRows.count { it.error == null }
    val validItemCount: Int get() = itemRows.count { it.error == null }
    val validBalanceCount: Int get() = balanceRows.count { it.error == null }
    val duplicateCount: Int get() = allRows.count { it.error == null && it.isDuplicate }
    val errorCount: Int get() = allRows.count { it.error != null }
}

data class VyaparImportResult(
    val partiesCreated: Int,
    val partiesUpdated: Int,
    val itemsCreated: Int,
    val itemsUpdated: Int,
    val balancesApplied: Int,
    val skippedCount: Int,
    val errorCount: Int,
    val skippedRows: List<VyaparRowPreview>,
    val errorCsvFile: File?
)

object VyaparImportEngine {

    private val PARTY_ALIASES: Map<String, List<String>> = linkedMapOf(
        "name" to listOf("party name", "name", "party", "customer name", "supplier name", "ledger name"),
        "phone" to listOf("phone no.", "phone no", "phone", "mobile", "mobile no", "contact no", "contact"),
        "email" to listOf("email", "email id", "e-mail"),
        "gstin" to listOf("gstin", "gst no", "gst number", "gstin/uin", "gstin no"),
        "address" to listOf("billing address", "address", "party address"),
        "receivable" to listOf("receivable balance", "to collect", "receivable", "dr balance", "debit balance"),
        "payable" to listOf("payable balance", "to pay", "payable", "cr balance", "credit balance"),
        "balance" to listOf("opening balance", "current balance", "balance", "closing balance"),
        "balanceType" to listOf("balance type", "to pay / to receive", "dr/cr", "type")
    )

    private val ITEM_ALIASES: Map<String, List<String>> = linkedMapOf(
        "name" to listOf("item name", "name", "product name", "item", "stock item"),
        "itemCode" to listOf("item code", "code", "sku", "item sku"),
        "hsn" to listOf("item hsn", "hsn", "hsn/sac", "hsn code", "sac"),
        "category" to listOf("category", "item category", "group"),
        "unit" to listOf("base unit", "unit", "primary unit", "uom"),
        "salePrice" to listOf("sale price", "selling price", "sale rate", "rate", "price"),
        "purchasePrice" to listOf("purchase price", "purchase rate", "cost price", "cost"),
        "mrp" to listOf("mrp", "max retail price"),
        "stockQty" to listOf("stock qty", "opening stock", "current stock", "opening stock qty", "stock quantity", "qty", "quantity"),
        "minStock" to listOf("min stock qty", "min stock", "minimum stock", "min alert qty"),
        "taxRate" to listOf("tax rate", "gst %", "gst rate", "tax %", "tax")
    )

    private val BALANCE_ALIASES: Map<String, List<String>> = linkedMapOf(
        "name" to listOf("party name", "name", "party", "ledger name"),
        "receivable" to listOf("receivable balance", "to collect", "receivable", "dr", "debit"),
        "payable" to listOf("payable balance", "to pay", "payable", "cr", "credit"),
        "balance" to listOf("opening balance", "balance", "amount", "closing balance"),
        "balanceType" to listOf("balance type", "dr/cr", "type")
    )

    private fun detectMapping(headers: List<String>, aliases: Map<String, List<String>>): Pair<Map<String, Int>, Map<String, String>> {
        val norm = headers.map { it.trim().lowercase(Locale.US) }
        val indexMap = linkedMapOf<String, Int>()
        val labelMap = linkedMapOf<String, String>()
        val used = mutableSetOf<Int>()
        aliases.forEach { (key, candidates) ->
            var idx = -1
            for (c in candidates) {
                val found = norm.indexOfFirst { it == c }
                if (found >= 0 && found !in used) {
                    idx = found
                    break
                }
            }
            if (idx < 0) {
                for (c in candidates) {
                    val found = norm.indexOfFirst { it.contains(c) }
                    if (found >= 0 && found !in used) {
                        idx = found
                        break
                    }
                }
            }
            if (idx >= 0) {
                indexMap[key] = idx
                labelMap[key] = headers[idx]
                used.add(idx)
            }
        }
        return indexMap to labelMap
    }

    suspend fun buildPreview(
        database: VanijyaDatabase,
        companyId: String,
        partiesSheet: ParsedTabularSheet? = null,
        itemsSheet: ParsedTabularSheet? = null,
        balancesSheet: ParsedTabularSheet? = null
    ): VyaparImportPreview {
        val existingParties = database.step2Dao().observeParties(companyId).first()
            .filter { !it.isDeleted }.associateBy { it.name.trim().lowercase(Locale.US) }
        val existingItems = database.step2Dao().observeItems(companyId).first()
            .filter { !it.isDeleted }.associateBy { it.name.trim().lowercase(Locale.US) }

        val partyColLabels = linkedMapOf<String, String>()
        val partyRows = mutableListOf<VyaparRowPreview>()
        if (partiesSheet != null && partiesSheet.headers.isNotEmpty()) {
            val (idxMap, labels) = detectMapping(partiesSheet.headers, PARTY_ALIASES)
            partyColLabels.putAll(labels)
            partiesSheet.rows.forEachIndexed { i, row ->
                val v = idxMap.mapValues { (_, c) -> row.getOrElse(c) { "" }.trim() }
                val name = v["name"].orEmpty()
                val gstin = v["gstin"].orEmpty().uppercase(Locale.US)
                val err = when {
                    name.isBlank() -> "Missing Party Name"
                    gstin.isNotBlank() && gstin.length != 15 -> "Invalid GSTIN length ($gstin)"
                    else -> null
                }
                val existing = existingParties[name.lowercase(Locale.US)]
                val signedPaise = resolveSignedBalancePaise(v)
                partyRows.add(
                    VyaparRowPreview(
                        sourceKind = "PARTY",
                        rowNumber = i + 1,
                        title = name.ifBlank { "Row ${i + 1}" },
                        detail = buildString {
                            if (v["phone"].orEmpty().isNotBlank()) append("${v["phone"]} • ")
                            append(if (signedPaise >= 0) "To Collect ₹${TabularImportExportEngine.formatRupees(signedPaise)}" else "To Pay ₹${TabularImportExportEngine.formatRupees(abs(signedPaise))}")
                        },
                        values = v,
                        error = err,
                        isDuplicate = existing != null,
                        existingId = existing?.id
                    )
                )
            }
        }

        val itemColLabels = linkedMapOf<String, String>()
        val itemRows = mutableListOf<VyaparRowPreview>()
        if (itemsSheet != null && itemsSheet.headers.isNotEmpty()) {
            val (idxMap, labels) = detectMapping(itemsSheet.headers, ITEM_ALIASES)
            itemColLabels.putAll(labels)
            itemsSheet.rows.forEachIndexed { i, row ->
                val v = idxMap.mapValues { (_, c) -> row.getOrElse(c) { "" }.trim() }
                val name = v["name"].orEmpty()
                val qty = TabularImportExportEngine.parseWholeQty(v["stockQty"])
                val salePaise = TabularImportExportEngine.parseRupeesToPaise(v["salePrice"])
                val err = when {
                    name.isBlank() -> "Missing Item Name"
                    salePaise < 0L -> "Negative Sale Price"
                    qty < 0L -> "Negative Stock Qty"
                    else -> null
                }
                val existing = existingItems[name.lowercase(Locale.US)]
                itemRows.add(
                    VyaparRowPreview(
                        sourceKind = "ITEM",
                        rowNumber = i + 1,
                        title = name.ifBlank { "Row ${i + 1}" },
                        detail = "Sale ₹${TabularImportExportEngine.formatRupees(salePaise)} • Stock $qty ${v["unit"].orEmpty().ifBlank { "PCS" }}",
                        values = v,
                        error = err,
                        isDuplicate = existing != null,
                        existingId = existing?.id
                    )
                )
            }
        }

        val balColLabels = linkedMapOf<String, String>()
        val balRows = mutableListOf<VyaparRowPreview>()
        if (balancesSheet != null && balancesSheet.headers.isNotEmpty()) {
            val (idxMap, labels) = detectMapping(balancesSheet.headers, BALANCE_ALIASES)
            balColLabels.putAll(labels)
            balancesSheet.rows.forEachIndexed { i, row ->
                val v = idxMap.mapValues { (_, c) -> row.getOrElse(c) { "" }.trim() }
                val name = v["name"].orEmpty()
                val signedPaise = resolveSignedBalancePaise(v)
                val err = if (name.isBlank()) "Missing Party Name in Balances sheet" else null
                val existing = existingParties[name.lowercase(Locale.US)]
                balRows.add(
                    VyaparRowPreview(
                        sourceKind = "BALANCE",
                        rowNumber = i + 1,
                        title = name.ifBlank { "Row ${i + 1}" },
                        detail = if (signedPaise >= 0) "Opening To Collect ₹${TabularImportExportEngine.formatRupees(signedPaise)}" else "Opening To Pay ₹${TabularImportExportEngine.formatRupees(abs(signedPaise))}",
                        values = v,
                        error = err,
                        isDuplicate = existing != null,
                        existingId = existing?.id
                    )
                )
            }
        }

        return VyaparImportPreview(
            partiesFileName = partiesSheet?.sourceFileName.orEmpty(),
            itemsFileName = itemsSheet?.sourceFileName.orEmpty(),
            balancesFileName = balancesSheet?.sourceFileName.orEmpty(),
            partyColumnMappings = partyColLabels,
            itemColumnMappings = itemColLabels,
            balanceColumnMappings = balColLabels,
            partyRows = partyRows,
            itemRows = itemRows,
            balanceRows = balRows
        )
    }

    /**
     * Imports all valid Parties, Items (with opening stock & prices), and Opening Balances
     * in ONE atomic Room transaction.
     */
    suspend fun commitVyaparImport(
        context: Context,
        database: VanijyaDatabase,
        companyId: String,
        preview: VyaparImportPreview,
        duplicatePolicy: DuplicateHandlingPolicy
    ): VyaparImportResult {
        val now = System.currentTimeMillis()
        var partiesCreated = 0
        var partiesUpdated = 0
        var itemsCreated = 0
        var itemsUpdated = 0
        var balancesApplied = 0
        var skipped = 0
        val skippedRows = mutableListOf<VyaparRowPreview>()

        database.withTransaction {
            val partiesByName = database.step2Dao().observeParties(companyId).first()
                .filter { !it.isDeleted }
                .associateBy { it.name.trim().lowercase(Locale.US) }
                .toMutableMap()
            val itemsByName = database.step2Dao().observeItems(companyId).first()
                .filter { !it.isDeleted }
                .associateBy { it.name.trim().lowercase(Locale.US) }
                .toMutableMap()
            val defaultWh = database.step2Dao().getWarehousesNow(companyId).firstOrNull { !it.isDeleted }
            val whId = defaultWh?.id ?: "wh_main"
            val whName = defaultWh?.name ?: "Main Godown"

            // 1. Parties
            preview.partyRows.forEach { row ->
                if (row.error != null) {
                    skipped++
                    skippedRows.add(row)
                    return@forEach
                }
                val v = row.values
                val name = v["name"].orEmpty()
                val key = name.lowercase(Locale.US)
                val existing = partiesByName[key]
                val signedPaise = resolveSignedBalancePaise(v)
                val isToCollect = signedPaise >= 0L
                val absPaise = abs(signedPaise)

                if (existing != null && duplicatePolicy == DuplicateHandlingPolicy.SKIP) {
                    skipped++
                    skippedRows.add(row.copy(error = "Skipped existing party"))
                    return@forEach
                }

                if (existing != null && duplicatePolicy == DuplicateHandlingPolicy.UPDATE) {
                    val delta = signedPaise - existing.currentBalancePaise
                    val updated = existing.copy(
                        phone = v["phone"].orEmpty().ifBlank { existing.phone },
                        email = v["email"].orEmpty().ifBlank { existing.email },
                        gstin = v["gstin"].orEmpty().uppercase(Locale.US).ifBlank { existing.gstin },
                        openingBalancePaise = absPaise,
                        isToCollect = isToCollect,
                        currentBalancePaise = signedPaise,
                        updatedAt = now
                    )
                    database.step2Dao().upsertParty(updated)
                    partiesByName[key] = updated
                    if (delta != 0L) {
                        database.step2Dao().upsertPartyLedgerEntry(
                            PartyLedgerEntryEntity(
                                id = "ple_vyp_${UUID.randomUUID()}",
                                companyId = companyId,
                                partyId = updated.id,
                                entryDate = now,
                                voucherType = "OPENING_BALANCE",
                                voucherNumber = "VYAPAR-OB",
                                debitPaise = if (delta > 0L) delta else 0L,
                                creditPaise = if (delta < 0L) abs(delta) else 0L,
                                runningBalancePaise = signedPaise,
                                notes = "Updated from Vyapar import",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                    partiesUpdated++
                } else {
                    val newId = "party_vyp_${UUID.randomUUID()}"
                    val created = PartyEntity(
                        id = newId,
                        companyId = companyId,
                        name = name,
                        partyType = if (isToCollect) "CUSTOMER" else "SUPPLIER",
                        phone = v["phone"].orEmpty(),
                        email = v["email"].orEmpty(),
                        gstin = v["gstin"].orEmpty().uppercase(Locale.US),
                        openingBalancePaise = absPaise,
                        isToCollect = isToCollect,
                        currentBalancePaise = signedPaise,
                        notes = "Imported from Vyapar",
                        createdAt = now,
                        updatedAt = now
                    )
                    database.step2Dao().upsertParty(created)
                    partiesByName[key] = created
                    if (signedPaise != 0L) {
                        database.step2Dao().upsertPartyLedgerEntry(
                            PartyLedgerEntryEntity(
                                id = "ple_vyp_${UUID.randomUUID()}",
                                companyId = companyId,
                                partyId = newId,
                                entryDate = now,
                                voucherType = "OPENING_BALANCE",
                                voucherNumber = "VYAPAR-OB",
                                debitPaise = if (signedPaise > 0L) signedPaise else 0L,
                                creditPaise = if (signedPaise < 0L) abs(signedPaise) else 0L,
                                runningBalancePaise = signedPaise,
                                notes = "Opening balance from Vyapar",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                    partiesCreated++
                }
            }

            // 2. Items with Stock & Prices
            preview.itemRows.forEach { row ->
                if (row.error != null) {
                    skipped++
                    skippedRows.add(row)
                    return@forEach
                }
                val v = row.values
                val name = v["name"].orEmpty()
                val key = name.lowercase(Locale.US)
                val existing = itemsByName[key]
                val salePaise = TabularImportExportEngine.parseRupeesToPaise(v["salePrice"])
                val purchPaise = TabularImportExportEngine.parseRupeesToPaise(v["purchasePrice"])
                val mrpPaise = TabularImportExportEngine.parseRupeesToPaise(v["mrp"])
                val qty = TabularImportExportEngine.parseWholeQty(v["stockQty"]).coerceAtLeast(0L)
                val minQty = TabularImportExportEngine.parseWholeQty(v["minStock"]).takeIf { !v["minStock"].isNullOrBlank() } ?: 5L
                val taxBps = if (v["taxRate"].isNullOrBlank()) 1800 else TabularImportExportEngine.parsePercentToBps(v["taxRate"])

                if (existing != null && duplicatePolicy == DuplicateHandlingPolicy.SKIP) {
                    skipped++
                    skippedRows.add(row.copy(error = "Skipped existing item"))
                    return@forEach
                }

                if (existing != null && duplicatePolicy == DuplicateHandlingPolicy.UPDATE) {
                    val delta = qty - existing.currentStockQty
                    val updated = existing.copy(
                        itemCode = v["itemCode"].orEmpty().ifBlank { existing.itemCode },
                        hsnSacCode = v["hsn"].orEmpty().ifBlank { existing.hsnSacCode },
                        categoryName = v["category"].orEmpty().ifBlank { existing.categoryName },
                        primaryUnit = v["unit"].orEmpty().ifBlank { existing.primaryUnit },
                        salePricePaise = if (salePaise > 0L) salePaise else existing.salePricePaise,
                        purchasePricePaise = if (purchPaise > 0L) purchPaise else existing.purchasePricePaise,
                        mrpPaise = if (mrpPaise > 0L) mrpPaise else existing.mrpPaise,
                        taxRateBps = taxBps,
                        currentStockQty = qty,
                        minStockAlertQty = minQty,
                        updatedAt = now
                    )
                    database.step2Dao().upsertItem(updated)
                    itemsByName[key] = updated
                    if (delta != 0L) {
                        database.step2Dao().upsertStockLedgerEntry(
                            StockLedgerEntity(
                                id = "sl_vyp_${UUID.randomUUID()}",
                                companyId = companyId,
                                itemId = updated.id,
                                itemName = updated.name,
                                warehouseId = whId,
                                warehouseName = whName,
                                movementType = if (delta > 0L) "ADJUSTMENT_ADD" else "ADJUSTMENT_REDUCE",
                                voucherNumber = "VYAPAR-STK",
                                qtyDelta = delta,
                                closingQty = qty,
                                unitRatePaise = updated.purchasePricePaise,
                                movementDate = now,
                                remarks = "Updated from Vyapar import",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                    itemsUpdated++
                } else {
                    val newId = "item_vyp_${UUID.randomUUID()}"
                    val created = ItemEntity(
                        id = newId,
                        companyId = companyId,
                        name = name,
                        itemCode = v["itemCode"].orEmpty(),
                        hsnSacCode = v["hsn"].orEmpty(),
                        categoryName = v["category"].orEmpty().ifBlank { "General" },
                        primaryUnit = v["unit"].orEmpty().ifBlank { "PCS" },
                        salePricePaise = salePaise,
                        purchasePricePaise = purchPaise,
                        mrpPaise = mrpPaise,
                        taxRateBps = taxBps,
                        openingStockQty = qty,
                        openingStockDate = now,
                        currentStockQty = qty,
                        minStockAlertQty = minQty,
                        warehouseId = whId,
                        warehouseName = whName,
                        description = "Imported from Vyapar",
                        createdAt = now,
                        updatedAt = now
                    )
                    database.step2Dao().upsertItem(created)
                    itemsByName[key] = created
                    if (qty != 0L) {
                        database.step2Dao().upsertStockLedgerEntry(
                            StockLedgerEntity(
                                id = "sl_vyp_${UUID.randomUUID()}",
                                companyId = companyId,
                                itemId = newId,
                                itemName = created.name,
                                warehouseId = whId,
                                warehouseName = whName,
                                movementType = "OPENING",
                                voucherNumber = "VYAPAR-OB",
                                qtyDelta = qty,
                                closingQty = qty,
                                unitRatePaise = purchPaise,
                                movementDate = now,
                                remarks = "Opening stock from Vyapar",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                    itemsCreated++
                }
            }

            // 3. Separate Opening Balances Sheet (if provided)
            preview.balanceRows.forEach { row ->
                if (row.error != null) {
                    skipped++
                    skippedRows.add(row)
                    return@forEach
                }
                val v = row.values
                val name = v["name"].orEmpty()
                val key = name.lowercase(Locale.US)
                val signedPaise = resolveSignedBalancePaise(v)
                val isToCollect = signedPaise >= 0L
                val absPaise = abs(signedPaise)
                val existing = partiesByName[key]

                if (existing != null) {
                    if (existing.currentBalancePaise != 0L && duplicatePolicy == DuplicateHandlingPolicy.SKIP) {
                        skipped++
                        skippedRows.add(row.copy(error = "Skipped existing non-zero balance"))
                        return@forEach
                    }
                    val delta = signedPaise - existing.currentBalancePaise
                    val updated = existing.copy(
                        openingBalancePaise = absPaise,
                        isToCollect = isToCollect,
                        currentBalancePaise = signedPaise,
                        updatedAt = now
                    )
                    database.step2Dao().upsertParty(updated)
                    partiesByName[key] = updated
                    if (delta != 0L) {
                        database.step2Dao().upsertPartyLedgerEntry(
                            PartyLedgerEntryEntity(
                                id = "ple_vypb_${UUID.randomUUID()}",
                                companyId = companyId,
                                partyId = updated.id,
                                entryDate = now,
                                voucherType = "OPENING_BALANCE",
                                voucherNumber = "VYAPAR-OB",
                                debitPaise = if (delta > 0L) delta else 0L,
                                creditPaise = if (delta < 0L) abs(delta) else 0L,
                                runningBalancePaise = signedPaise,
                                notes = "Opening balance from Vyapar balances file",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                    balancesApplied++
                } else {
                    val newId = "party_vypb_${UUID.randomUUID()}"
                    val created = PartyEntity(
                        id = newId,
                        companyId = companyId,
                        name = name,
                        partyType = if (isToCollect) "CUSTOMER" else "SUPPLIER",
                        openingBalancePaise = absPaise,
                        isToCollect = isToCollect,
                        currentBalancePaise = signedPaise,
                        notes = "Created from Vyapar balances import",
                        createdAt = now,
                        updatedAt = now
                    )
                    database.step2Dao().upsertParty(created)
                    partiesByName[key] = created
                    if (signedPaise != 0L) {
                        database.step2Dao().upsertPartyLedgerEntry(
                            PartyLedgerEntryEntity(
                                id = "ple_vypb_${UUID.randomUUID()}",
                                companyId = companyId,
                                partyId = newId,
                                entryDate = now,
                                voucherType = "OPENING_BALANCE",
                                voucherNumber = "VYAPAR-OB",
                                debitPaise = if (signedPaise > 0L) signedPaise else 0L,
                                creditPaise = if (signedPaise < 0L) abs(signedPaise) else 0L,
                                runningBalancePaise = signedPaise,
                                notes = "Opening balance from Vyapar",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                    partiesCreated++
                    balancesApplied++
                }
            }
        }

        val errFile = if (skippedRows.isNotEmpty()) {
            val mapped = skippedRows.map {
                ImportPreviewRow(
                    rowNumber = it.rowNumber,
                    values = linkedMapOf("Section" to it.sourceKind, "Name" to it.title) + it.values,
                    error = it.error
                )
            }
            TabularImportExportEngine.writeErrorCsv(context, "Vyapar_Import", mapped)
        } else null

        return VyaparImportResult(
            partiesCreated = partiesCreated,
            partiesUpdated = partiesUpdated,
            itemsCreated = itemsCreated,
            itemsUpdated = itemsUpdated,
            balancesApplied = balancesApplied,
            skippedCount = skipped,
            errorCount = preview.errorCount,
            skippedRows = skippedRows,
            errorCsvFile = errFile
        )
    }

    private fun resolveSignedBalancePaise(values: Map<String, String>): Long {
        val rec = abs(TabularImportExportEngine.parseRupeesToPaise(values["receivable"]))
        val pay = abs(TabularImportExportEngine.parseRupeesToPaise(values["payable"]))
        if (rec > 0L || pay > 0L) return rec - pay
        val rawBal = values["balance"].orEmpty()
        val parsed = TabularImportExportEngine.parseRupeesToPaise(rawBal)
        val typeHint = values["balanceType"].orEmpty().lowercase(Locale.US)
        return when {
            typeHint.contains("pay") || typeHint.contains("cr") -> -abs(parsed)
            typeHint.contains("rec") || typeHint.contains("collect") || typeHint.contains("dr") -> abs(parsed)
            else -> parsed
        }
    }
}
