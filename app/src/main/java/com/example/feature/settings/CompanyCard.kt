package com.example.feature.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.core.database.CompanyEntity
import com.example.core.designsystem.GlassSheet
import com.example.core.pdf.ClassicGstInvoicePdfGenerator
import java.io.File
import java.io.FileOutputStream

private val BrandCardIndigoStart = Color(0xFF1E1B5E)
private val BrandCardIndigoMid = Color(0xFF2B1F76)
private val BrandCardVioletEnd = Color(0xFF5B3FD9)
private val BrandCardGlow = Color(0xFF9F8BFF)
private val BrandCardGstEmerald = Color(0xFF34D399)

/**
 * Reusable Shareable Company Card in the Vanijya brand indigo-to-violet gradient.
 * Shows ONLY: logo (or monogram), company name, owner name, phone, email, and GSTIN (with "GST registered" chip).
 * Never displays address, PAN, bank details, or any other sensitive fields.
 * Automatically hides any empty line; shows a friendly "Add your details" prompt if contact/owner/GSTIN are empty.
 */
@Composable
fun CompanyCard(
    company: CompanyEntity?,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    showMadeWithVanijya: Boolean = false,
    onCardClick: (() -> Unit)? = null,
    onShareClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val companyName = company?.businessName?.trim().orEmpty().ifBlank { "Your Business" }
    val ownerName = company?.ownerName?.trim().orEmpty()
    val phone = company?.phone?.trim().orEmpty()
    val email = company?.email?.trim().orEmpty()
    val gstin = company?.gstin?.trim().orEmpty()

    val monogram = remember(companyName) {
        companyName
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "VN" }
    }

    val logoBitmap = remember(company?.logoUri) {
        val uri = company?.logoUri.orEmpty()
        if (uri.isNotBlank()) ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, uri, 256) else null
    }

    val hasAnyDetailLine = phone.isNotBlank() || email.isNotBlank() || gstin.isNotBlank()
    val shape = RoundedCornerShape(28.dp)
    val cardPadding = if (compact) 18.dp else 24.dp
    val logoSize = if (compact) 54.dp else 68.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(BrandCardIndigoStart, BrandCardIndigoMid, BrandCardVioletEnd),
                    start = Offset(0f, 0f),
                    end = Offset(1000f, 700f)
                )
            )
            .drawBehind {
                // Soft top-right ambient light glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BrandCardGlow.copy(alpha = 0.34f),
                            BrandCardGlow.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.14f),
                        radius = size.width * 0.56f
                    ),
                    radius = size.width * 0.56f,
                    center = Offset(size.width * 0.88f, size.height * 0.14f)
                )
                // Subtle bottom-left violet depth bloom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.08f, size.height * 0.92f),
                        radius = size.width * 0.42f
                    ),
                    radius = size.width * 0.42f,
                    center = Offset(size.width * 0.08f, size.height * 0.92f)
                )
            }
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.38f),
                        Color.White.copy(alpha = 0.14f)
                    )
                ),
                shape = shape
            )
            .then(
                if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier
            )
            .padding(cardPadding)
            .testTag("settings_company_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp)
        ) {
            // Top Row: Logo + Company Name & Owner Name + Share Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(logoSize)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.25.dp, Color.White.copy(alpha = 0.36f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (logoBitmap != null) {
                        Image(
                            bitmap = logoBitmap.asImageBitmap(),
                            contentDescription = "$companyName logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = monogram,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (compact) 19.sp else 24.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = companyName,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = if (compact) 19.sp else 24.sp,
                            lineHeight = if (compact) 23.sp else 28.sp
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("company_card_name")
                    )

                    if (ownerName.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.testTag("company_card_owner_row")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Owner",
                                tint = Color.White.copy(alpha = 0.78f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = ownerName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (compact) 13.sp else 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = Color.White.copy(alpha = 0.84f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (onShareClick != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = onShareClick,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .testTag("company_card_share_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share company card",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Thin subtle divider
            HorizontalDivider(
                thickness = 0.75.dp,
                color = Color.White.copy(alpha = 0.20f)
            )

            // Contact & GSTIN Details (hide every empty line)
            if (hasAnyDetailLine) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (phone.isNotBlank()) {
                        CompanyCardDetailLine(
                            icon = Icons.Default.Phone,
                            contentDescription = "Phone",
                            text = phone,
                            compact = compact,
                            testTag = "company_card_phone_row"
                        )
                    }
                    if (email.isNotBlank()) {
                        CompanyCardDetailLine(
                            icon = Icons.Default.Email,
                            contentDescription = "Email",
                            text = email,
                            compact = compact,
                            testTag = "company_card_email_row"
                        )
                    }
                    if (gstin.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("company_card_gstin_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "GSTIN",
                                tint = Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
                            )
                            Text(
                                text = gstin,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = if (compact) 13.sp else 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = BrandCardGstEmerald.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.75.dp, BrandCardGstEmerald.copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("company_card_gst_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "GST registered",
                                        tint = BrandCardGstEmerald,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "GST registered",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Friendly prompt when contact & GST details haven't been entered yet
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("company_card_add_details_prompt"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add your details",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Add owner name, phone, email & GSTIN for a shareable card",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Business profile",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            if (showMadeWithVanijya) {
                Text(
                    text = "Made with Vanijya",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.5.sp
                    ),
                    color = Color.White.copy(alpha = 0.62f),
                    modifier = Modifier
                        .align(Alignment.End)
                        .testTag("company_card_made_with_vanijya")
                )
            }
        }
    }
}

@Composable
private fun CompanyCardDetailLine(
    icon: ImageVector,
    contentDescription: String,
    text: String,
    compact: Boolean,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.82f),
            modifier = Modifier.size(if (compact) 16.dp else 18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = if (compact) 13.sp else 15.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color.White.copy(alpha = 0.94f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Bottom sheet opened by the top-right Share icon button on CompanyCard.
 */
@Composable
fun CompanyCardShareSheet(
    company: CompanyEntity?,
    onDismiss: () -> Unit,
    onShareAsImage: () -> Unit,
    onShareAsPdf: () -> Unit,
    onShareAsText: () -> Unit,
    onCopyDetails: () -> Unit,
    onEditDetails: () -> Unit
) {
    GlassSheet(
        onDismissRequest = onDismiss,
        title = "Share Company Card",
        subtitle = company?.businessName?.ifBlank { "Business contact card" } ?: "Business contact card"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("company_card_share_sheet"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ShareOptionRow(
                icon = Icons.Default.Image,
                title = "Share as image",
                subtitle = "High-resolution PNG card (1080px)",
                testTag = "company_card_share_image",
                onClick = {
                    onDismiss()
                    onShareAsImage()
                }
            )
            ShareOptionRow(
                icon = Icons.Default.PictureAsPdf,
                title = "Share as PDF",
                subtitle = "Clean printable PDF business card",
                testTag = "company_card_share_pdf",
                onClick = {
                    onDismiss()
                    onShareAsPdf()
                }
            )
            ShareOptionRow(
                icon = Icons.Default.Description,
                title = "Share as text",
                subtitle = "Plain-text name, owner, phone, email & GSTIN",
                testTag = "company_card_share_text",
                onClick = {
                    onDismiss()
                    onShareAsText()
                }
            )
            ShareOptionRow(
                icon = Icons.Default.ContentCopy,
                title = "Copy details",
                subtitle = "Copy formatted contact details to clipboard",
                testTag = "company_card_copy_details",
                onClick = {
                    onDismiss()
                    onCopyDetails()
                }
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
            ShareOptionRow(
                icon = Icons.Default.Edit,
                title = "Edit details",
                subtitle = "Update logo, owner name, phone, email or GSTIN",
                testTag = "company_card_edit_details",
                onClick = {
                    onDismiss()
                    onEditDetails()
                }
            )
        }
    }
}

@Composable
private fun ShareOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Offline renderer and Android share helper for the Vanijya Company Card.
 * Renders a crisp 1080px-wide PNG and PDF in fixed Vanijya brand colours regardless of app theme.
 */
object CompanyCardExporter {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun buildPlainText(company: CompanyEntity?): String {
        val name = company?.businessName?.trim().orEmpty().ifBlank { "Your Business" }
        val owner = company?.ownerName?.trim().orEmpty()
        val phone = company?.phone?.trim().orEmpty()
        val email = company?.email?.trim().orEmpty()
        val gstin = company?.gstin?.trim().orEmpty()

        return buildString {
            appendLine(name)
            if (owner.isNotBlank()) appendLine("Owner: $owner")
            if (phone.isNotBlank()) appendLine("Phone: $phone")
            if (email.isNotBlank()) appendLine("Email: $email")
            if (gstin.isNotBlank()) appendLine("GSTIN: $gstin (GST Registered)")
        }.trimEnd()
    }

    /**
     * Renders the Company Card into a high-resolution 1080px-wide PNG Bitmap in fixed Vanijya brand colours.
     */
    fun renderCompanyCardBitmap(
        context: Context,
        company: CompanyEntity?,
        showMadeWithVanijya: Boolean
    ): Bitmap {
        val width = 1080
        val companyName = company?.businessName?.trim().orEmpty().ifBlank { "Your Business" }
        val ownerName = company?.ownerName?.trim().orEmpty()
        val phone = company?.phone?.trim().orEmpty()
        val email = company?.email?.trim().orEmpty()
        val gstin = company?.gstin?.trim().orEmpty()

        val detailLines = buildList {
            if (phone.isNotBlank()) add("Phone" to phone)
            if (email.isNotBlank()) add("Email" to email)
            if (gstin.isNotBlank()) add("GSTIN" to gstin)
        }

        val topSectionHeight = 250
        val dividerGap = 44
        val detailHeight = if (detailLines.isEmpty()) 96 else detailLines.size * 68 + 16
        val footerHeight = if (showMadeWithVanijya) 64 else 24
        val height = (topSectionHeight + dividerGap + detailHeight + footerHeight + 60).coerceAtLeast(540)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Outer margin for rounded card aesthetics
        val pad = 28f
        val cardRect = RectF(pad, pad, width - pad, height - pad)
        val cornerRadius = 64f
        val clipPath = Path().apply {
            addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipPath(clipPath)

        // Brand indigo-to-violet gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cardRect.left,
                cardRect.top,
                cardRect.right,
                cardRect.bottom,
                intArrayOf(0xFF1E1B5E.toInt(), 0xFF2B1F76.toInt(), 0xFF5B3FD9.toInt()),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect, bgPaint)

        // Soft top-right radial light glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cardRect.right - 120f,
                cardRect.top + 80f,
                520f,
                intArrayOf(0x559F8BFF, 0x159F8BFF, 0x009F8BFF),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cardRect.right - 120f, cardRect.top + 80f, 520f, glowPaint)

        // Logo circle or monogram
        val logoRadius = 68f
        val logoCx = cardRect.left + 64f + logoRadius
        val logoCy = cardRect.top + 64f + logoRadius

        val logoCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x2BFFFFFF
        }
        canvas.drawCircle(logoCx, logoCy, logoRadius, logoCirclePaint)

        val logoBitmap = company?.logoUri?.takeIf { it.isNotBlank() }?.let {
            ClassicGstInvoicePdfGenerator.loadLocalBitmapSafe(context, it, 256)
        }
        if (logoBitmap != null) {
            canvas.save()
            val logoClip = Path().apply { addCircle(logoCx, logoCy, logoRadius - 3f, Path.Direction.CW) }
            canvas.clipPath(logoClip)
            val dst = RectF(
                logoCx - logoRadius,
                logoCy - logoRadius,
                logoCx + logoRadius,
                logoCy + logoRadius
            )
            canvas.drawBitmap(logoBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        } else {
            val monogram = companyName.split(Regex("\\s+")).filter { it.isNotBlank() }.take(2)
                .mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "VN" }
            val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFFFFFFF.toInt()
                textSize = 48f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val bounds = Rect()
            monoPaint.getTextBounds(monogram, 0, monogram.length, bounds)
            canvas.drawText(monogram, logoCx, logoCy - bounds.exactCenterY(), monoPaint)
        }

        val logoBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0x66FFFFFF
        }
        canvas.drawCircle(logoCx, logoCy, logoRadius, logoBorderPaint)

        // Company Name & Owner Name
        val textLeft = logoCx + logoRadius + 40f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 52f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val nameY = if (ownerName.isNotBlank()) logoCy - 6f else logoCy + 16f
        val clippedName = truncateToWidth(companyName, namePaint, cardRect.right - 64f - textLeft)
        canvas.drawText(clippedName, textLeft, nameY, namePaint)

        if (ownerName.isNotBlank()) {
            val ownerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xD8FFFFFF.toInt()
                textSize = 32f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val clippedOwner = truncateToWidth("Owner: $ownerName", ownerPaint, cardRect.right - 64f - textLeft)
            canvas.drawText(clippedOwner, textLeft, nameY + 48f, ownerPaint)
        }

        // Thin horizontal divider
        val dividerY = cardRect.top + 232f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x38FFFFFF
            strokeWidth = 2f
        }
        canvas.drawLine(cardRect.left + 64f, dividerY, cardRect.right - 64f, dividerY, dividerPaint)

        // Detail Lines
        var currentY = dividerY + 68f
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xB8FFFFFF.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 33f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        if (detailLines.isEmpty()) {
            canvas.drawText("Business Contact Card", cardRect.left + 64f, currentY, valuePaint)
        } else {
            detailLines.forEach { (label, value) ->
                canvas.drawText(label.uppercase(), cardRect.left + 64f, currentY, labelPaint)
                val valX = cardRect.left + 210f
                val maxValW = if (label == "GSTIN") (cardRect.right - valX - 310f) else (cardRect.right - valX - 64f)
                val clippedVal = truncateToWidth(value, valuePaint, maxValW.coerceAtLeast(180f))
                canvas.drawText(clippedVal, valX, currentY, valuePaint)

                if (label == "GSTIN") {
                    val textW = valuePaint.measureText(clippedVal)
                    val chipLeft = (valX + textW + 24f).coerceAtMost(cardRect.right - 290f)
                    val chipRect = RectF(chipLeft, currentY - 34f, chipLeft + 236f, currentY + 12f)
                    val chipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x3334D399 }
                    val chipBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 2f
                        color = 0x9934D399.toInt()
                    }
                    canvas.drawRoundRect(chipRect, 24f, 24f, chipBg)
                    canvas.drawRoundRect(chipRect, 24f, 24f, chipBorder)
                    val chipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFFFFFFFF.toInt()
                        textSize = 24f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    canvas.drawText("✓ GST registered", chipLeft + 20f, currentY - 3f, chipText)
                }
                currentY += 68f
            }
        }

        // Optional subtle "Made with Vanijya" footer
        if (showMadeWithVanijya) {
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x9EFFFFFF.toInt()
                textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("Made with Vanijya", cardRect.right - 64f, cardRect.bottom - 38f, footerPaint)
        }

        canvas.restore()

        // Crisp light border around rounded card
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0x55FFFFFF
        }
        canvas.drawRoundRect(cardRect, cornerRadius, cornerRadius, cardBorderPaint)

        return bitmap
    }

    fun renderCompanyCardPng(
        context: Context,
        company: CompanyEntity?,
        showMadeWithVanijya: Boolean
    ): File {
        val bitmap = renderCompanyCardBitmap(context, company, showMadeWithVanijya)
        val outFile = File(exportsDir(context), "vanijya_company_card.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        return outFile
    }

    fun generateCompanyCardPdf(
        context: Context,
        company: CompanyEntity?,
        showMadeWithVanijya: Boolean
    ): File {
        val cardBitmap = renderCompanyCardBitmap(context, company, showMadeWithVanijya)
        val outFile = File(exportsDir(context), "vanijya_company_card.pdf")
        val pdfDoc = PdfDocument()
        // A4 portrait at 72 dpi (595 x 842)
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas = page.canvas

        val margin = 42f
        val targetWidth = 595f - margin * 2
        val aspect = cardBitmap.height.toFloat() / cardBitmap.width.toFloat()
        val targetHeight = targetWidth * aspect
        val top = 96f
        val dst = RectF(margin, top, margin + targetWidth, top + targetHeight)
        canvas.drawBitmap(cardBitmap, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))

        pdfDoc.finishPage(page)
        FileOutputStream(outFile).use { fos ->
            pdfDoc.writeTo(fos)
        }
        pdfDoc.close()
        return outFile
    }

    fun shareImage(context: Context, imageFile: File, companyName: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$companyName — Business Card")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Company Card").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun sharePdf(context: Context, pdfFile: File, companyName: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$companyName — Business Card (PDF)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Company Card PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareText(context: Context, plainText: String, companyName: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$companyName — Business Details")
            putExtra(Intent.EXTRA_TEXT, plainText)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Business Details").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun copyToClipboard(context: Context, plainText: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Company Details", plainText))
    }

    private fun truncateToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end.coerceAtLeast(1)) + "…"
    }
}
