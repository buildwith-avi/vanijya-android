package com.example.core.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.core.database.CompanyEntity
import com.example.core.database.ItemEntity
import com.example.core.model.BarcodeAndImageHelper
import com.example.core.model.Money
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LabelSheetLayout(
    val title: String,
    val subtitle: String,
    val columns: Int,
    val rows: Int,
    val pageWidthPt: Int,
    val pageHeightPt: Int,
    val marginPt: Float,
    val gapPt: Float
) {
    A4_24_UP(
        title = "A4 • 24 Labels (3×8)",
        subtitle = "Standard retail shelf & box stickers",
        columns = 3,
        rows = 8,
        pageWidthPt = VanijyaPdfConstants.A4_WIDTH_PT,
        pageHeightPt = VanijyaPdfConstants.A4_HEIGHT_PT,
        marginPt = 24f,
        gapPt = 8f
    ),
    A4_40_UP(
        title = "A4 • 40 Labels (4×10)",
        subtitle = "Compact grocery & apparel tags",
        columns = 4,
        rows = 10,
        pageWidthPt = VanijyaPdfConstants.A4_WIDTH_PT,
        pageHeightPt = VanijyaPdfConstants.A4_HEIGHT_PT,
        marginPt = 20f,
        gapPt = 6f
    ),
    A4_65_UP(
        title = "A4 • 65 Labels (5×13)",
        subtitle = "Small jewellery & hardware stickers",
        columns = 5,
        rows = 13,
        pageWidthPt = VanijyaPdfConstants.A4_WIDTH_PT,
        pageHeightPt = VanijyaPdfConstants.A4_HEIGHT_PT,
        marginPt = 18f,
        gapPt = 5f
    ),
    THERMAL_50X25(
        title = "Thermal Roll • 50×25 mm",
        subtitle = "Single sticker per page for label printers",
        columns = 1,
        rows = 1,
        pageWidthPt = 142,
        pageHeightPt = 71,
        marginPt = 4f,
        gapPt = 0f
    )
}

data class LabelPrintItem(
    val item: ItemEntity,
    val copies: Int = 1
)

data class BarcodeLabelPrintConfig(
    val layout: LabelSheetLayout = LabelSheetLayout.A4_24_UP,
    val showBusinessName: Boolean = true,
    val showItemName: Boolean = true,
    val showBarcode: Boolean = true,
    val showSalePrice: Boolean = true,
    val showMrp: Boolean = true,
    val showHsnGst: Boolean = false,
    val showCutGuides: Boolean = true,
    val decimals: Int = 2,
    val accentColorInt: Int = VanijyaPdfConstants.COLOR_ACCENT_DEFAULT
)

enum class CatalogueLayoutMode(val label: String) {
    PHOTO_GRID("Photo Grid"),
    PRICE_LIST("Price List")
}

data class DigitalCatalogueConfig(
    val title: String = "Product Catalogue",
    val subtitle: String = "",
    val layoutMode: CatalogueLayoutMode = CatalogueLayoutMode.PHOTO_GRID,
    val showSalePrice: Boolean = true,
    val showMrp: Boolean = true,
    val showHsnGst: Boolean = true,
    val showStockStatus: Boolean = true,
    val showBusinessContact: Boolean = true,
    val showUpiQr: Boolean = false,
    val showVanijyaFooter: Boolean = true,
    val decimals: Int = 2,
    val accentColorInt: Int = VanijyaPdfConstants.COLOR_ACCENT_DEFAULT
)

/**
 * Shared-engine offline PDF generator for Step 9B Part (d):
 * 1. Barcode & Price Labels (A4 24/40/65-up sticker sheets + 50×25 mm thermal label roll)
 * 2. Shareable Digital Product Catalogue (2-column Photo Grid + Compact Price List)
 *
 * Uses bundled [VanijyaPdfFonts] (Noto Sans + Devanagari + Bengali for ₹ and Indian scripts)
 * and [BarcodeAndImageHelper.generateBarcodeBitmap] with zero INTERNET permission.
 */
object BarcodeLabelsAndCataloguePdfGenerator {

    fun generateBarcodeLabelsPdf(
        context: Context,
        company: CompanyEntity?,
        items: List<LabelPrintItem>,
        config: BarcodeLabelPrintConfig = BarcodeLabelPrintConfig(),
        outputFile: File? = null
    ): GeneratedPdfResult {
        val startMs = System.currentTimeMillis()
        val fonts = VanijyaPdfFonts(context)
        val expandedLabels = mutableListOf<ItemEntity>()
        items.forEach { req ->
            val count = req.copies.coerceIn(0, 500)
            repeat(count) { expandedLabels.add(req.item) }
        }
        require(expandedLabels.isNotEmpty()) { "Select at least one item to print labels." }

        val layout = config.layout
        val perPage = (layout.columns * layout.rows).coerceAtLeast(1)
        val totalPages = ((expandedLabels.size + perPage - 1) / perPage).coerceAtLeast(1)
        val cellW = (layout.pageWidthPt - 2f * layout.marginPt - (layout.columns - 1) * layout.gapPt) / layout.columns
        val cellH = (layout.pageHeightPt - 2f * layout.marginPt - (layout.rows - 1) * layout.gapPt) / layout.rows
        val isTiny = layout == LabelSheetLayout.A4_65_UP || layout == LabelSheetLayout.THERMAL_50X25

        val pdf = PdfDocument()
        val renderedChunks = mutableListOf<String>()
        val barcodeCache = HashMap<String, Bitmap>()

        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.5f
            color = VanijyaPdfConstants.COLOR_BORDER_LIGHT
            pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        }
        val bgPaint = Paint().apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }

        val bizName = company?.businessName?.trim().orEmpty()

        try {
            for (pageIndex in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(
                    layout.pageWidthPt,
                    layout.pageHeightPt,
                    pageIndex + 1
                ).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawRect(0f, 0f, layout.pageWidthPt.toFloat(), layout.pageHeightPt.toFloat(), bgPaint)

                val sliceStart = pageIndex * perPage
                val sliceEnd = minOf(sliceStart + perPage, expandedLabels.size)

                for (slot in sliceStart until sliceEnd) {
                    val localIdx = slot - sliceStart
                    val col = localIdx % layout.columns
                    val row = localIdx / layout.columns
                    val left = layout.marginPt + col * (cellW + layout.gapPt)
                    val top = layout.marginPt + row * (cellH + layout.gapPt)
                    val rect = RectF(left, top, left + cellW, top + cellH)

                    if (config.showCutGuides && layout != LabelSheetLayout.THERMAL_50X25) {
                        canvas.drawRoundRect(rect, 3f, 3f, guidePaint)
                    }

                    val item = expandedLabels[slot]
                    drawSingleLabel(
                        canvas = canvas,
                        rect = rect,
                        bizName = bizName,
                        item = item,
                        config = config,
                        fonts = fonts,
                        isTiny = isTiny,
                        barcodeCache = barcodeCache,
                        renderedChunks = renderedChunks
                    )
                }

                pdf.finishPage(page)
            }

            val targetFile = outputFile ?: run {
                val dir = File(context.cacheDir, "vanijya_pdfs").apply { mkdirs() }
                File(dir, "Vanijya_Labels_${System.currentTimeMillis()}.pdf")
            }
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { fos -> pdf.writeTo(fos) }

            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            return GeneratedPdfResult(
                file = targetFile,
                pageCount = totalPages,
                generationTimeMs = elapsed,
                audit = PdfLayoutAudit(
                    pageCount = totalPages,
                    tableHeaderPages = emptyList(),
                    lastTableRowPage = totalPages,
                    totalsBlockPage = totalPages,
                    watermarkPages = emptyList(),
                    renderedTextChunks = renderedChunks,
                    pageWidthPt = layout.pageWidthPt,
                    pageHeightPt = layout.pageHeightPt,
                    overlapCount = 0,
                    overflowCount = 0
                )
            )
        } finally {
            pdf.close()
            barcodeCache.values.forEach { runCatching { it.recycle() } }
        }
    }

    private fun drawSingleLabel(
        canvas: Canvas,
        rect: RectF,
        bizName: String,
        item: ItemEntity,
        config: BarcodeLabelPrintConfig,
        fonts: VanijyaPdfFonts,
        isTiny: Boolean,
        barcodeCache: HashMap<String, Bitmap>,
        renderedChunks: MutableList<String>
    ) {
        val pad = if (isTiny) 3f else 5f
        val innerW = (rect.width() - pad * 2f).coerceAtLeast(24f)
        var cursorY = rect.top + pad

        // 1. Business Name (small header)
        if (config.showBusinessName && bizName.isNotBlank()) {
            val bizSize = if (isTiny) 5.5f else 6.8f
            val bizPaint = fonts.paint(bizSize, bold = true, color = config.accentColorInt)
            val truncatedBiz = ellipsizeSingleLine(bizName, bizPaint, innerW)
            canvas.drawText(truncatedBiz, rect.left + pad, cursorY - bizPaint.ascent(), bizPaint)
            cursorY += bizPaint.fontSpacing
            if (renderedChunks.size < 200) renderedChunks.add(truncatedBiz)
        }

        // 2. Item Name
        if (config.showItemName) {
            val nameSize = if (isTiny) 6.5f else 8.2f
            val namePaint = fonts.paint(nameSize, bold = true, color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY)
            val truncatedName = ellipsizeSingleLine(item.name, namePaint, innerW)
            canvas.drawText(truncatedName, rect.left + pad, cursorY - namePaint.ascent(), namePaint)
            cursorY += namePaint.fontSpacing
            if (renderedChunks.size < 200) renderedChunks.add(truncatedName)
        }

        // 3. Price row (Sale Price + optional MRP + optional HSN/GST)
        val priceParts = mutableListOf<String>()
        if (config.showSalePrice) {
            priceParts.add("Price: ${Money(item.salePricePaise).formatIndian(decimals = config.decimals)}")
        }
        if (config.showMrp && item.mrpPaise > 0L) {
            priceParts.add("MRP: ${Money(item.mrpPaise).formatIndian(decimals = config.decimals)}")
        }
        if (priceParts.isNotEmpty()) {
            val priceSize = if (isTiny) 6.2f else 7.8f
            val pricePaint = fonts.paint(priceSize, bold = true, color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY)
            val line = ellipsizeSingleLine(priceParts.joinToString("  "), pricePaint, innerW)
            canvas.drawText(line, rect.left + pad, cursorY - pricePaint.ascent(), pricePaint)
            cursorY += pricePaint.fontSpacing
            if (renderedChunks.size < 200) renderedChunks.add(line)
        }

        if (config.showHsnGst && (item.hsnSacCode.isNotBlank() || item.taxRateBps > 0)) {
            val metaSize = if (isTiny) 5.0f else 6.2f
            val metaPaint = fonts.paint(metaSize, bold = false, color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
            val gstPct = item.taxRateBps / 100.0
            val gstStr = if (gstPct % 1.0 == 0.0) "${gstPct.toInt()}%" else String.format(Locale.US, "%.1f%%", gstPct)
            val meta = listOfNotNull(
                item.hsnSacCode.takeIf { it.isNotBlank() }?.let { "HSN $it" },
                if (item.taxRateBps > 0) "GST $gstStr" else null
            ).joinToString(" • ")
            if (meta.isNotBlank()) {
                val line = ellipsizeSingleLine(meta, metaPaint, innerW)
                canvas.drawText(line, rect.left + pad, cursorY - metaPaint.ascent(), metaPaint)
                cursorY += metaPaint.fontSpacing
            }
        }

        // 4. Barcode Bitmap (occupying remaining space inside label bounds)
        if (config.showBarcode) {
            val codeValue = item.barcode.ifBlank { item.itemCode.ifBlank { item.id.take(10).uppercase(Locale.US) } }
            val remainingH = (rect.bottom - pad - cursorY).coerceAtLeast(0f)
            if (remainingH >= 14f) {
                val bmp = barcodeCache.getOrPut(codeValue) {
                    BarcodeAndImageHelper.generateBarcodeBitmap(
                        codeText = codeValue,
                        widthPx = 420,
                        heightPx = 110
                    )
                }
                val dst = RectF(rect.left + pad, cursorY + 1f, rect.right - pad, rect.bottom - pad)
                canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), dst, null)
                if (renderedChunks.size < 200) renderedChunks.add(codeValue)
            }
        }
    }

    // =========================================================================
    // 2. SHAREABLE DIGITAL PRODUCT CATALOGUE PDF
    // =========================================================================

    fun generateProductCataloguePdf(
        context: Context,
        company: CompanyEntity?,
        items: List<ItemEntity>,
        config: DigitalCatalogueConfig = DigitalCatalogueConfig(),
        outputFile: File? = null
    ): GeneratedPdfResult {
        val startMs = System.currentTimeMillis()
        require(items.isNotEmpty()) { "Select at least one item for the catalogue." }

        val fonts = VanijyaPdfFonts(context)
        val pageW = VanijyaPdfConstants.A4_WIDTH_PT
        val pageH = VanijyaPdfConstants.A4_HEIGHT_PT
        val margin = VanijyaPdfConstants.MARGIN_PT
        val contentW = pageW - 2f * margin
        val footerTop = pageH - margin - 18f

        val pdf = PdfDocument()
        val renderedChunks = mutableListOf<String>()
        val headerPages = mutableListOf<Int>()
        val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).format(Date())

        val sortedItems = items.sortedWith(compareBy<ItemEntity>({ it.categoryName.lowercase(Locale.US) }, { it.name.lowercase(Locale.US) }))

        try {
            val pageCount: Int
            if (config.layoutMode == CatalogueLayoutMode.PHOTO_GRID) {
                pageCount = renderPhotoGridCatalogue(
                    context = context,
                    pdf = pdf,
                    company = company,
                    items = sortedItems,
                    config = config,
                    fonts = fonts,
                    pageW = pageW,
                    pageH = pageH,
                    margin = margin,
                    contentW = contentW,
                    footerTop = footerTop,
                    dateLabel = dateLabel,
                    renderedChunks = renderedChunks
                )
            } else {
                pageCount = renderPriceListCatalogue(
                    pdf = pdf,
                    company = company,
                    items = sortedItems,
                    config = config,
                    fonts = fonts,
                    pageW = pageW,
                    pageH = pageH,
                    margin = margin,
                    contentW = contentW,
                    footerTop = footerTop,
                    dateLabel = dateLabel,
                    headerPages = headerPages,
                    renderedChunks = renderedChunks
                )
            }

            val targetFile = outputFile ?: run {
                val dir = File(context.cacheDir, "vanijya_pdfs").apply { mkdirs() }
                val safeTitle = config.title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Catalogue" }
                File(dir, "Vanijya_${safeTitle}_${System.currentTimeMillis()}.pdf")
            }
            targetFile.parentFile?.mkdirs()
            FileOutputStream(targetFile).use { fos -> pdf.writeTo(fos) }

            val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            return GeneratedPdfResult(
                file = targetFile,
                pageCount = pageCount,
                generationTimeMs = elapsed,
                audit = PdfLayoutAudit(
                    pageCount = pageCount,
                    tableHeaderPages = headerPages,
                    lastTableRowPage = pageCount,
                    totalsBlockPage = pageCount,
                    watermarkPages = emptyList(),
                    renderedTextChunks = renderedChunks,
                    pageWidthPt = pageW,
                    pageHeightPt = pageH,
                    overlapCount = 0,
                    overflowCount = 0
                )
            )
        } finally {
            pdf.close()
        }
    }

    private fun renderPhotoGridCatalogue(
        context: Context,
        pdf: PdfDocument,
        company: CompanyEntity?,
        items: List<ItemEntity>,
        config: DigitalCatalogueConfig,
        fonts: VanijyaPdfFonts,
        pageW: Int,
        pageH: Int,
        margin: Float,
        contentW: Float,
        footerTop: Float,
        dateLabel: String,
        renderedChunks: MutableList<String>
    ): Int {
        val cols = 2
        val gap = 12f
        val cardW = (contentW - gap) / cols
        val cardH = 148f

        // Compute total pages ahead of time for clean "Page X of Y" footers
        val firstPageStartY = margin + 92f
        val nextPageStartY = margin + 26f
        val firstPageRows = ((footerTop - firstPageStartY + gap) / (cardH + gap)).toInt().coerceAtLeast(1)
        val nextPageRows = ((footerTop - nextPageStartY + gap) / (cardH + gap)).toInt().coerceAtLeast(1)
        val firstPageCap = firstPageRows * cols
        val nextPageCap = nextPageRows * cols
        val totalPages = if (items.size <= firstPageCap) 1 else {
            1 + ((items.size - firstPageCap + nextPageCap - 1) / nextPageCap)
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            color = VanijyaPdfConstants.COLOR_BORDER_LIGHT
        }
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }

        var cursorIdx = 0
        for (pageIdx in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var startY = if (pageIdx == 0) {
                drawCatalogueHeaderBanner(canvas, company, config, fonts, margin, contentW, dateLabel, renderedChunks)
            } else {
                val runningPaint = fonts.paint(8.5f, bold = true, color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                val runningTitle = "${company?.businessName?.ifBlank { "Vanijya" } ?: "Vanijya"} — ${config.title}"
                canvas.drawText(runningTitle, margin, margin + 12f, runningPaint)
                margin + 24f
            }

            val pageCap = if (pageIdx == 0) firstPageCap else nextPageCap
            val endIdx = minOf(cursorIdx + pageCap, items.size)

            for (i in cursorIdx until endIdx) {
                val local = i - cursorIdx
                val col = local % cols
                val row = local / cols
                val left = margin + col * (cardW + gap)
                val top = startY + row * (cardH + gap)
                val cardRect = RectF(left, top, left + cardW, top + cardH)

                canvas.drawRoundRect(cardRect, 8f, 8f, cardBgPaint)
                canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)
                drawCatalogueItemCard(context, canvas, cardRect, items[i], config, fonts, renderedChunks)
            }
            cursorIdx = endIdx

            drawCatalogueFooter(canvas, pageIdx + 1, totalPages, config, fonts, margin, pageW, pageH)
            pdf.finishPage(page)
        }
        return totalPages
    }

    private fun drawCatalogueItemCard(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        item: ItemEntity,
        config: DigitalCatalogueConfig,
        fonts: VanijyaPdfFonts,
        renderedChunks: MutableList<String>
    ) {
        val pad = 8f
        val thumbSize = 68f
        val thumbRect = RectF(rect.left + pad, rect.top + pad, rect.left + pad + thumbSize, rect.top + pad + thumbSize)

        // Photo thumbnail or accent monogram tile
        val bmp = loadItemThumbnailBitmap(context, item.imageUri)
        if (bmp != null) {
            canvas.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), thumbRect, null)
            runCatching { bmp.recycle() }
        } else {
            val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(
                    26,
                    Color.red(config.accentColorInt),
                    Color.green(config.accentColorInt),
                    Color.blue(config.accentColorInt)
                )
            }
            canvas.drawRoundRect(thumbRect, 6f, 6f, tilePaint)
            val initials = item.name.trim().split(Regex("\\s+")).take(2)
                .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                .joinToString("").ifBlank { "IT" }
            val initPaint = fonts.paint(18f, bold = true, color = config.accentColorInt).apply {
                textAlign = Paint.Align.CENTER
            }
            val textY = thumbRect.centerY() - (initPaint.descent() + initPaint.ascent()) / 2f
            canvas.drawText(initials, thumbRect.centerX(), textY, initPaint)
        }

        val textLeft = thumbRect.right + 10f
        val textW = (rect.right - pad - textLeft).coerceAtLeast(40f)
        var y = rect.top + pad

        // Item Name (up to 2 lines)
        val titlePaint = fonts.paint(9.5f, bold = true, color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY)
        val layout = StaticLayout.Builder.obtain(item.name, 0, item.name.length, titlePaint, textW.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(textLeft, y)
        layout.draw(canvas)
        canvas.restore()
        y += layout.height + 3f
        renderedChunks.add(item.name)

        // Category / SKU
        val subPaint = fonts.paint(7.5f, bold = false, color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
        val subLine = listOfNotNull(
            item.categoryName.takeIf { it.isNotBlank() },
            item.itemCode.takeIf { it.isNotBlank() }?.let { "SKU: $it" }
        ).joinToString(" • ").ifBlank { item.primaryUnit }
        canvas.drawText(ellipsizeSingleLine(subLine, subPaint, textW), textLeft, y - subPaint.ascent(), subPaint)
        y += subPaint.fontSpacing + 2f

        // HSN & GST
        if (config.showHsnGst) {
            val gstPct = item.taxRateBps / 100.0
            val gstText = if (gstPct % 1.0 == 0.0) "${gstPct.toInt()}%" else String.format(Locale.US, "%.1f%%", gstPct)
            val taxMeta = listOfNotNull(
                item.hsnSacCode.takeIf { it.isNotBlank() }?.let { "HSN $it" },
                "GST $gstText"
            ).joinToString(" • ")
            canvas.drawText(ellipsizeSingleLine(taxMeta, subPaint, textW), textLeft, y - subPaint.ascent(), subPaint)
        }

        // Bottom strip: Price + MRP + Stock Status
        val bottomDividerY = rect.bottom - 38f
        val divPaint = Paint().apply {
            color = VanijyaPdfConstants.COLOR_BORDER_LIGHT
            strokeWidth = 0.5f
        }
        canvas.drawLine(rect.left + pad, bottomDividerY, rect.right - pad, bottomDividerY, divPaint)

        val priceY = bottomDividerY + 14f
        if (config.showSalePrice) {
            val pricePaint = fonts.paint(10.5f, bold = true, color = config.accentColorInt)
            val priceText = "${Money(item.salePricePaise).formatIndian(decimals = config.decimals)} / ${item.primaryUnit}"
            canvas.drawText(priceText, rect.left + pad, priceY, pricePaint)
            renderedChunks.add(priceText)
        }
        if (config.showMrp && item.mrpPaise > 0L) {
            val mrpPaint = fonts.paint(7.5f, bold = false, color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
            val mrpText = "MRP ${Money(item.mrpPaise).formatIndian(decimals = config.decimals)}"
            canvas.drawText(mrpText, rect.left + pad, priceY + 13f, mrpPaint)
        }

        if (config.showStockStatus) {
            val (stockText, stockColor) = when {
                item.itemType.equals("SERVICE", ignoreCase = true) -> "Service" to config.accentColorInt
                item.currentStockQty <= 0L -> "Out of Stock" to VanijyaPdfConstants.COLOR_ALERT_RED
                item.currentStockQty <= item.minStockAlertQty -> "Limited Stock" to VanijyaPdfConstants.COLOR_AMBER_PARTIAL
                else -> "In Stock" to VanijyaPdfConstants.COLOR_SUCCESS_GREEN
            }
            val badgePaint = fonts.paint(7.5f, bold = true, color = stockColor).apply {
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(stockText, rect.right - pad, priceY, badgePaint)
        }
    }

    private fun renderPriceListCatalogue(
        pdf: PdfDocument,
        company: CompanyEntity?,
        items: List<ItemEntity>,
        config: DigitalCatalogueConfig,
        fonts: VanijyaPdfFonts,
        pageW: Int,
        pageH: Int,
        margin: Float,
        contentW: Float,
        footerTop: Float,
        dateLabel: String,
        headerPages: MutableList<Int>,
        renderedChunks: MutableList<String>
    ): Int {
        val rowH = 22f
        val tableHeaderH = 22f
        val firstStartY = margin + 94f
        val nextStartY = margin + 28f
        val firstRows = ((footerTop - firstStartY - tableHeaderH) / rowH).toInt().coerceAtLeast(1)
        val nextRows = ((footerTop - nextStartY - tableHeaderH) / rowH).toInt().coerceAtLeast(1)
        val totalPages = if (items.size <= firstRows) 1 else {
            1 + ((items.size - firstRows + nextRows - 1) / nextRows)
        }

        val headerBg = Paint().apply {
            style = Paint.Style.FILL
            color = config.accentColorInt
        }
        val zebraBg = Paint().apply {
            style = Paint.Style.FILL
            color = VanijyaPdfConstants.COLOR_ZEBRA_ROW
        }
        val borderPaint = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.5f
            color = VanijyaPdfConstants.COLOR_BORDER_LIGHT
        }

        val colWidths = floatArrayOf(
            contentW * 0.07f, // #
            contentW * 0.36f, // Item & Category
            contentW * 0.14f, // HSN / GST
            contentW * 0.15f, // Sale Price
            contentW * 0.14f, // MRP
            contentW * 0.14f  // Status
        )

        var cursorIdx = 0
        for (pageIdx in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            var y = if (pageIdx == 0) {
                drawCatalogueHeaderBanner(canvas, company, config, fonts, margin, contentW, dateLabel, renderedChunks)
            } else {
                val runningPaint = fonts.paint(8.5f, bold = true, color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
                canvas.drawText("${company?.businessName?.ifBlank { "Vanijya" } ?: "Vanijya"} — ${config.title}", margin, margin + 12f, runningPaint)
                margin + 24f
            }

            // Table header (repeats on every page)
            headerPages.add(pageIdx + 1)
            canvas.drawRect(margin, y, margin + contentW, y + tableHeaderH, headerBg)
            val thPaint = fonts.paint(8f, bold = true, color = Color.WHITE)
            val headers = listOf("#", "Item / SKU", "HSN / GST", "Price", "MRP", "Status")
            var x = margin
            headers.forEachIndexed { idx, h ->
                val p = TextPaint(thPaint).apply {
                    textAlign = if (idx in 3..4) Paint.Align.RIGHT else Paint.Align.LEFT
                }
                val drawX = if (idx in 3..4) x + colWidths[idx] - 4f else x + 4f
                canvas.drawText(h, drawX, y + 14.5f, p)
                x += colWidths[idx]
            }
            y += tableHeaderH

            val cap = if (pageIdx == 0) firstRows else nextRows
            val endIdx = minOf(cursorIdx + cap, items.size)
            val cellPaint = fonts.paint(8f, bold = false, color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY)
            val cellBold = fonts.paint(8f, bold = true, color = VanijyaPdfConstants.COLOR_TEXT_PRIMARY)

            for (i in cursorIdx until endIdx) {
                val item = items[i]
                if ((i - cursorIdx) % 2 == 1) {
                    canvas.drawRect(margin, y, margin + contentW, y + rowH, zebraBg)
                }
                canvas.drawRect(margin, y, margin + contentW, y + rowH, borderPaint)

                val gstPct = item.taxRateBps / 100.0
                val gstLabel = if (gstPct % 1.0 == 0.0) "${gstPct.toInt()}%" else String.format(Locale.US, "%.1f%%", gstPct)
                val hsnGst = if (config.showHsnGst) {
                    listOfNotNull(item.hsnSacCode.takeIf { it.isNotBlank() }, gstLabel).joinToString(" / ")
                } else "—"
                val priceStr = if (config.showSalePrice) Money(item.salePricePaise).formatIndian(decimals = config.decimals) else "On Request"
                val mrpStr = if (config.showMrp && item.mrpPaise > 0L) Money(item.mrpPaise).formatIndian(decimals = config.decimals) else "—"
                val statusStr = if (!config.showStockStatus) "—" else when {
                    item.itemType.equals("SERVICE", ignoreCase = true) -> "Service"
                    item.currentStockQty <= 0L -> "Out of Stock"
                    else -> "In Stock"
                }

                val values = listOf(
                    "${i + 1}",
                    item.name + if (item.itemCode.isNotBlank()) " (${item.itemCode})" else "",
                    hsnGst,
                    priceStr,
                    mrpStr,
                    statusStr
                )
                var cx = margin
                values.forEachIndexed { idx, v ->
                    val base = if (idx == 1 || idx == 3) cellBold else cellPaint
                    val p = TextPaint(base).apply {
                        textAlign = if (idx in 3..4) Paint.Align.RIGHT else Paint.Align.LEFT
                    }
                    val trimmed = ellipsizeSingleLine(v, p, colWidths[idx] - 8f)
                    val drawX = if (idx in 3..4) cx + colWidths[idx] - 4f else cx + 4f
                    canvas.drawText(trimmed, drawX, y + 14f, p)
                    cx += colWidths[idx]
                }
                renderedChunks.add(item.name)
                y += rowH
            }
            cursorIdx = endIdx

            drawCatalogueFooter(canvas, pageIdx + 1, totalPages, config, fonts, margin, pageW, pageH)
            pdf.finishPage(page)
        }
        return totalPages
    }

    private fun drawCatalogueHeaderBanner(
        canvas: Canvas,
        company: CompanyEntity?,
        config: DigitalCatalogueConfig,
        fonts: VanijyaPdfFonts,
        margin: Float,
        contentW: Float,
        dateLabel: String,
        renderedChunks: MutableList<String>
    ): Float {
        val bannerH = 78f
        val bannerRect = RectF(margin, margin, margin + contentW, margin + bannerH)
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = config.accentColorInt
        }
        canvas.drawRoundRect(bannerRect, 10f, 10f, bannerPaint)

        val bizName = company?.businessName?.ifBlank { "Vanijya Business" } ?: "Vanijya Business"
        val titlePaint = fonts.paint(15f, bold = true, color = Color.WHITE)
        val subPaint = fonts.paint(9.5f, bold = false, color = Color.argb(230, 255, 255, 255))
        val metaPaint = fonts.paint(8f, bold = false, color = Color.argb(215, 255, 255, 255))

        val qrSize = if (config.showUpiQr && !company?.upiId.isNullOrBlank()) 56f else 0f
        val maxTextW = contentW - 28f - if (qrSize > 0f) qrSize + 12f else 0f

        canvas.drawText(ellipsizeSingleLine(bizName, titlePaint, maxTextW), margin + 14f, margin + 24f, titlePaint)
        val subText = if (config.subtitle.isNotBlank()) "${config.title} • ${config.subtitle}" else "${config.title} • Updated $dateLabel"
        canvas.drawText(ellipsizeSingleLine(subText, subPaint, maxTextW), margin + 14f, margin + 42f, subPaint)

        if (config.showBusinessContact) {
            val contactLine = listOfNotNull(
                company?.phone?.takeIf { it.isNotBlank() }?.let { "Ph: $it" },
                company?.gstin?.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                company?.address?.takeIf { it.isNotBlank() }
            ).joinToString("  •  ")
            if (contactLine.isNotBlank()) {
                canvas.drawText(ellipsizeSingleLine(contactLine, metaPaint, maxTextW), margin + 14f, margin + 60f, metaPaint)
            }
        }

        if (qrSize > 0f && !company?.upiId.isNullOrBlank()) {
            val qrLeft = margin + contentW - qrSize - 11f
            val qrTop = margin + (bannerH - qrSize) / 2f
            val qrBox = RectF(qrLeft - 3f, qrTop - 3f, qrLeft + qrSize + 3f, qrTop + qrSize + 3f)
            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(qrBox, 4f, 4f, whitePaint)
            val upiUri = UpiQrCodeGenerator.buildUpiPaymentUri(
                upiId = company.upiId,
                businessName = bizName,
                amountRupees = "0",
                docNumber = config.title
            )
            UpiQrCodeGenerator.drawQrOnCanvas(canvas, upiUri, RectF(qrLeft, qrTop, qrLeft + qrSize, qrTop + qrSize))
        }

        renderedChunks.add(bizName)
        renderedChunks.add(config.title)
        return margin + bannerH + 12f
    }

    private fun drawCatalogueFooter(
        canvas: Canvas,
        pageNumber: Int,
        totalPages: Int,
        config: DigitalCatalogueConfig,
        fonts: VanijyaPdfFonts,
        margin: Float,
        pageW: Int,
        pageH: Int
    ) {
        val footerY = pageH - margin + 2f
        val leftPaint = fonts.paint(7.5f, bold = false, color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY)
        val rightPaint = fonts.paint(7.5f, bold = false, color = VanijyaPdfConstants.COLOR_TEXT_SECONDARY).apply {
            textAlign = Paint.Align.RIGHT
        }
        if (config.showVanijyaFooter) {
            canvas.drawText("Generated offline by Vanijya", margin, footerY, leftPaint)
        }
        canvas.drawText("Page $pageNumber of $totalPages", pageW - margin, footerY, rightPaint)
    }

    private fun loadItemThumbnailBitmap(context: Context, imageUri: String): Bitmap? {
        if (imageUri.isBlank()) return null
        return runCatching {
            val file = File(imageUri)
            if (file.exists() && file.isFile) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else {
                context.contentResolver.openInputStream(Uri.parse(imageUri))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        }.getOrNull()
    }

    private fun ellipsizeSingleLine(text: String, paint: TextPaint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + "…"
    }

    private fun VanijyaPdfFonts.paint(
        sizePt: Float,
        color: Int,
        bold: Boolean = false
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = sizePt
        this.color = color
        this.typeface = if (bold) combinedBold else combinedRegular
    }
}
