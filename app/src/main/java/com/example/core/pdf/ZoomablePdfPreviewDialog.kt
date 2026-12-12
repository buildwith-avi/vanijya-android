package com.example.core.pdf

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.BottomActionBar
import com.example.ui.theme.PdfPaperSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private data class RenderedPdfPage(
    val bitmap: ImageBitmap,
    val aspectRatio: Float,
    val isNarrowReceipt: Boolean
)

/**
 * State model representing a full-screen PDF Preview destination hosted inside the main Activity
 * window (never in a separate Android Dialog window, so system status/navigation bar insets from
 * [androidx.activity.enableEdgeToEdge] are always delivered accurately).
 */
data class PdfPreviewRequest(
    val ownerId: String,
    val pdfFile: File,
    val title: String,
    val subtitle: String = "",
    val onDismiss: () -> Unit,
    val onShare: (File) -> Unit,
    val onPrint: (File) -> Unit,
    val onSavedToDownloads: ((String) -> Unit)? = null,
    val selectedTemplate: PdfTemplate? = null,
    val onSelectTemplate: ((PdfTemplate) -> Unit)? = null,
    val selectedAccentColor: PdfAccentColor? = null,
    val onSelectAccentColor: ((PdfAccentColor) -> Unit)? = null,
    val blackAndWhite: Boolean = false,
    val onToggleBlackAndWhite: ((Boolean) -> Unit)? = null,
    val defaultShareMode: PdfShareMode = PdfShareMode.PDF,
    val onShareAsImage: ((File) -> Unit)? = null,
    val onThermalPrint: ((File) -> Unit)? = null,
    val renderVersion: Int = 0,
    val showAddBrandingPrompt: Boolean = false,
    val brandingPromptText: String = "Add your logo and signature",
    val onOpenBrandingSetup: (() -> Unit)? = null
)

/**
 * Activity-window full-screen destination host for PDF Preview provided by `VanijyaMainShell`.
 */
@Stable
class PdfPreviewOverlayHost {
    var activeRequest by mutableStateOf<PdfPreviewRequest?>(null)
        private set

    fun show(request: PdfPreviewRequest) {
        activeRequest = request
    }

    fun clearIfOwner(ownerId: String) {
        if (activeRequest?.ownerId == ownerId) {
            activeRequest = null
        }
    }

    fun clearAll() {
        activeRequest?.onDismiss?.invoke()
        activeRequest = null
    }
}

val LocalPdfPreviewHost = staticCompositionLocalOf<PdfPreviewOverlayHost?> { null }

/**
 * Presents the full-screen zoomable PDF Preview destination inside the main Activity window
 * (NOT a separate Android `Dialog` window where `WindowInsets.navigationBars` can report 0).
 *
 * - Inside `VanijyaMainShell`, mounts into [LocalPdfPreviewHost] at the root of the Activity
 *   window above the top bar, tablet rail, and floating bottom navigation bar.
 * - When rendered standalone (e.g. in Compose UI / screenshot tests without `VanijyaMainShell`),
 *   renders [ZoomablePdfPreviewScreen] directly in the Activity content tree.
 */
@Composable
fun ZoomablePdfPreviewDialog(
    pdfFile: File,
    title: String,
    subtitle: String = "",
    onDismiss: () -> Unit,
    onShare: (File) -> Unit,
    onPrint: (File) -> Unit,
    onSavedToDownloads: ((String) -> Unit)? = null,
    selectedTemplate: PdfTemplate? = null,
    onSelectTemplate: ((PdfTemplate) -> Unit)? = null,
    selectedAccentColor: PdfAccentColor? = null,
    onSelectAccentColor: ((PdfAccentColor) -> Unit)? = null,
    blackAndWhite: Boolean = false,
    onToggleBlackAndWhite: ((Boolean) -> Unit)? = null,
    defaultShareMode: PdfShareMode = PdfShareMode.PDF,
    onShareAsImage: ((File) -> Unit)? = null,
    onThermalPrint: ((File) -> Unit)? = null,
    renderVersion: Int = 0,
    showAddBrandingPrompt: Boolean = false,
    brandingPromptText: String = "Add your logo and signature",
    onOpenBrandingSetup: (() -> Unit)? = null
) {
    val host = LocalPdfPreviewHost.current
    if (host != null) {
        val ownerId = remember { UUID.randomUUID().toString() }
        val request = PdfPreviewRequest(
            ownerId = ownerId,
            pdfFile = pdfFile,
            title = title,
            subtitle = subtitle,
            onDismiss = onDismiss,
            onShare = onShare,
            onPrint = onPrint,
            onSavedToDownloads = onSavedToDownloads,
            selectedTemplate = selectedTemplate,
            onSelectTemplate = onSelectTemplate,
            selectedAccentColor = selectedAccentColor,
            onSelectAccentColor = onSelectAccentColor,
            blackAndWhite = blackAndWhite,
            onToggleBlackAndWhite = onToggleBlackAndWhite,
            defaultShareMode = defaultShareMode,
            onShareAsImage = onShareAsImage,
            onThermalPrint = onThermalPrint,
            renderVersion = renderVersion,
            showAddBrandingPrompt = showAddBrandingPrompt,
            brandingPromptText = brandingPromptText,
            onOpenBrandingSetup = onOpenBrandingSetup
        )
        SideEffect {
            host.show(request)
        }
        DisposableEffect(host, ownerId) {
            onDispose {
                host.clearIfOwner(ownerId)
            }
        }
    } else {
        ZoomablePdfPreviewScreen(
            pdfFile = pdfFile,
            title = title,
            subtitle = subtitle,
            onDismiss = onDismiss,
            onShare = onShare,
            onPrint = onPrint,
            onSavedToDownloads = onSavedToDownloads,
            selectedTemplate = selectedTemplate,
            onSelectTemplate = onSelectTemplate,
            selectedAccentColor = selectedAccentColor,
            onSelectAccentColor = onSelectAccentColor,
            blackAndWhite = blackAndWhite,
            onToggleBlackAndWhite = onToggleBlackAndWhite,
            defaultShareMode = defaultShareMode,
            onShareAsImage = onShareAsImage,
            onThermalPrint = onThermalPrint,
            renderVersion = renderVersion,
            showAddBrandingPrompt = showAddBrandingPrompt,
            brandingPromptText = brandingPromptText,
            onOpenBrandingSetup = onOpenBrandingSetup
        )
    }
}

/**
 * Full-screen zoomable PDF Preview destination built with Material 3 [Scaffold] and reusable
 * [BottomActionBar], running inside the main Activity window (no separate Dialog window).
 *
 * Supports:
 * - Pinch-to-zoom, pan when zoomed, double-tap 1x/2x toggle, plus accessible Zoom In/Out buttons
 * - Live **Template Switcher** strip (Classic, Modern, Minimal, A5, Letterhead, 80mm, 58mm, Quote),
 *   **Accent Colour Picker** swatches, **B&W Print**, **PDF / Image** share mode toggle, and optional
 *   **Thermal Bluetooth Print** button
 * - Multi-page scrolling preview preserving exact paper aspect ratio (A4 Portrait/Landscape, A5, Letter, Thermal)
 * - Direct Share (FileProvider PDF or PNG), Print (Android Print Framework), and Save to Downloads
 */
@Composable
fun ZoomablePdfPreviewScreen(
    pdfFile: File,
    title: String,
    subtitle: String = "",
    onDismiss: () -> Unit,
    onShare: (File) -> Unit,
    onPrint: (File) -> Unit,
    onSavedToDownloads: ((String) -> Unit)? = null,
    selectedTemplate: PdfTemplate? = null,
    onSelectTemplate: ((PdfTemplate) -> Unit)? = null,
    selectedAccentColor: PdfAccentColor? = null,
    onSelectAccentColor: ((PdfAccentColor) -> Unit)? = null,
    blackAndWhite: Boolean = false,
    onToggleBlackAndWhite: ((Boolean) -> Unit)? = null,
    defaultShareMode: PdfShareMode = PdfShareMode.PDF,
    onShareAsImage: ((File) -> Unit)? = null,
    onThermalPrint: ((File) -> Unit)? = null,
    renderVersion: Int = 0,
    showAddBrandingPrompt: Boolean = false,
    brandingPromptText: String = "Add your logo and signature",
    onOpenBrandingSetup: (() -> Unit)? = null
) {
    BackHandler(onBack = onDismiss)
    var activeShareMode by remember(defaultShareMode) { mutableStateOf(defaultShareMode) }

    val context = LocalContext.current
    val loadKey = "${pdfFile.absolutePath}:$renderVersion:${pdfFile.lastModified()}"
    var renderedPages by remember(loadKey) { mutableStateOf<List<RenderedPdfPage>>(emptyList()) }
    var rawBitmaps by remember(loadKey) { mutableStateOf<List<Bitmap>>(emptyList()) }
    var isLoading by remember(loadKey) { mutableStateOf(true) }
    var renderError by remember(loadKey) { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(loadKey) {
        isLoading = true
        renderError = null
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val bitmaps = ArrayList<Bitmap>()
                val pagesOut = ArrayList<RenderedPdfPage>()
                ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount
                        for (i in 0 until count) {
                            renderer.openPage(i).use { page ->
                                val targetWidth = when {
                                    page.width <= 260 -> 720
                                    page.width <= 450 -> 960
                                    else -> 1200
                                }
                                val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                                val bmpW = targetWidth
                                val bmpH = (page.height * scale).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bitmaps.add(bmp)
                                pagesOut.add(
                                    RenderedPdfPage(
                                        bitmap = bmp.asImageBitmap(),
                                        aspectRatio = (page.width.toFloat() / page.height.coerceAtLeast(1).toFloat()).coerceIn(0.22f, 2f),
                                        isNarrowReceipt = page.width <= 260
                                    )
                                )
                            }
                        }
                    }
                }
                bitmaps to pagesOut
            }
        }
        loaded.onSuccess { (bmps, pagesOut) ->
            rawBitmaps = bmps
            renderedPages = pagesOut
            isLoading = false
        }.onFailure { err ->
            renderError = err.message ?: "Unable to preview PDF"
            isLoading = false
        }
    }

    DisposableEffect(loadKey) {
        onDispose {
            rawBitmaps.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("zoomable_pdf_preview_dialog"),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Top Bar (extends behind status bar while padding content safely inside statusBars + cutouts)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.statusBars
                                    .union(WindowInsets.displayCutout)
                                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("pdf_preview_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close PDF preview",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sub = buildString {
                                    if (subtitle.isNotBlank()) append(subtitle)
                                    if (selectedTemplate != null) {
                                        if (isNotEmpty()) append(" • ")
                                        append(selectedTemplate.displayName)
                                    }
                                    if (renderedPages.isNotEmpty()) {
                                        if (isNotEmpty()) append(" • ")
                                        append("${renderedPages.size} page${if (renderedPages.size == 1) "" else "s"}")
                                    }
                                    append(" • ${(zoomScale * 100).toInt()}%")
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (onThermalPrint != null) {
                                IconButton(
                                    onClick = { onThermalPrint(pdfFile) },
                                    modifier = Modifier.testTag("pdf_preview_thermal_print_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Bluetooth,
                                        contentDescription = "Print to thermal Bluetooth printer",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    zoomScale = (zoomScale - 0.5f).coerceAtLeast(1f)
                                    if (zoomScale <= 1f) panOffset = Offset.Zero
                                },
                                enabled = zoomScale > 1f,
                                modifier = Modifier.testTag("pdf_preview_zoom_out_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomOut,
                                    contentDescription = "Zoom out",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = {
                                    zoomScale = (zoomScale + 0.5f).coerceAtMost(3.5f)
                                },
                                enabled = zoomScale < 3.5f,
                                modifier = Modifier.testTag("pdf_preview_zoom_in_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = "Zoom in",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        // Live Controls Strip: Share Format + B&W Toggle + Accent Colour Picker + Optional Template Switcher
                        val showControlsRow = onSelectTemplate != null || onSelectAccentColor != null || onToggleBlackAndWhite != null || onShareAsImage != null
                        if (showControlsRow) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pdf_preview_template_switcher")
                            ) {
                                if (onShareAsImage != null) {
                                    item(key = "share_mode_toggle") {
                                        FilterChip(
                                            selected = activeShareMode == PdfShareMode.IMAGE,
                                            onClick = {
                                                activeShareMode = if (activeShareMode == PdfShareMode.PDF) PdfShareMode.IMAGE else PdfShareMode.PDF
                                            },
                                            label = {
                                                Text(if (activeShareMode == PdfShareMode.IMAGE) "Image" else "PDF")
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Image,
                                                    contentDescription = "Toggle PDF or Image share format",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            modifier = Modifier.testTag("pdf_preview_share_mode_chip")
                                        )
                                    }
                                }
                                if (onToggleBlackAndWhite != null) {
                                    item(key = "bw_toggle") {
                                        FilterChip(
                                            selected = blackAndWhite,
                                            onClick = { onToggleBlackAndWhite(!blackAndWhite) },
                                            label = { Text("B&W") },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.Contrast,
                                                    contentDescription = "Black and white print toggle",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            modifier = Modifier.testTag("pdf_preview_bw_chip")
                                        )
                                    }
                                }
                                if (onSelectAccentColor != null) {
                                    items(PdfAccentColor.entries, key = { "accent_${it.name}" }) { accent ->
                                        val isSelected = selectedAccentColor == accent && !blackAndWhite
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { onSelectAccentColor(accent) },
                                            label = { Text(accent.displayName) },
                                            leadingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(accent.colorInt))
                                                        .border(
                                                            width = if (isSelected) 1.5.dp else 0.5.dp,
                                                            color = MaterialTheme.colorScheme.outline,
                                                            shape = CircleShape
                                                        )
                                                )
                                            },
                                            modifier = Modifier.testTag("pdf_preview_accent_${accent.name.lowercase()}")
                                        )
                                    }
                                }
                                if (onSelectTemplate != null) {
                                    items(PdfTemplate.entries, key = { it.name }) { template ->
                                        FilterChip(
                                            selected = selectedTemplate == template,
                                            onClick = { onSelectTemplate(template) },
                                            label = { Text(template.shortLabel) },
                                            modifier = Modifier.testTag("pdf_preview_tpl_${template.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Friendly missing logo / signature prompt chip opening Business Profile
                if (showAddBrandingPrompt && onOpenBrandingSetup != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AssistChip(
                                onClick = onOpenBrandingSetup,
                                label = {
                                    Text(
                                        text = brandingPromptText,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Draw,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    leadingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("pdf_preview_add_branding_chip")
                            )
                        }
                    }
                }

                // Status banner (e.g. saved to Downloads)
                statusMessage?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Bottom Action Bar: Save | Print | Share PDF
            // Background extends all the way to the bottom edge behind the system navigation bar.
            // Guaranteed bottom padding = max(systemNavigationBarInset, 16.dp) + 12.dp (>= 28.dp) + 8.dp top.
            // Each button is >= 56.dp tall with explicit contentPadding and unconstrained growth for 1.3x font scale.
            BottomActionBar(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                topPadding = 8.dp,
                bottomPadding = 12.dp,
                minSystemBottomInset = 16.dp,
                horizontalPadding = 16.dp,
                includeImeInsets = false,
                testTag = "pdf_preview_bottom_bar"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val saved = VanijyaPdfPrintAndShareHelper.savePdfToDownloads(context, pdfFile)
                            saved.onSuccess { path ->
                                statusMessage = "Saved to $path"
                                onSavedToDownloads?.invoke(path)
                            }.onFailure { err ->
                                statusMessage = "Save failed: ${err.message}"
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("pdf_preview_save_btn")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Save",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onPrint(pdfFile) },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("pdf_preview_print_btn")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Print",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (activeShareMode == PdfShareMode.IMAGE && onShareAsImage != null) {
                                onShareAsImage(pdfFile)
                            } else {
                                onShare(pdfFile)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("pdf_preview_share_btn")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (activeShareMode == PdfShareMode.IMAGE && onShareAsImage != null) "Share Image" else "Share PDF",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        // Viewport fills below the top bar; LazyColumn receives bottom contentPadding equal to the
        // exact Scaffold-measured bottomBar height + 16.dp so the last page is never hidden behind it.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            } else {
                                zoomScale = 2f
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                        zoomScale = nextScale
                        panOffset = if (nextScale > 1f) {
                            Offset(
                                x = (panOffset.x + pan.x).coerceIn(-600f * (nextScale - 1f), 600f * (nextScale - 1f)),
                                y = (panOffset.y + pan.y).coerceIn(-800f * (nextScale - 1f), 800f * (nextScale - 1f))
                            )
                        } else {
                            Offset.Zero
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Rendering PDF preview…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                renderError != null -> {
                    Text(
                        text = renderError ?: "Unable to preview PDF",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = 24.dp,
                            bottom = innerPadding.calculateBottomPadding() + 24.dp
                        )
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("pdf_preview_pages_list")
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            ),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = innerPadding.calculateBottomPadding() + 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        itemsIndexed(renderedPages) { index, page ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val pageModifier = if (page.isNarrowReceipt) {
                                    Modifier
                                        .widthIn(max = 280.dp)
                                        .fillMaxWidth()
                                        .aspectRatio(page.aspectRatio)
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(page.aspectRatio)
                                }
                                Box(
                                    modifier = pageModifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(PdfPaperSurface)
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                ) {
                                    Image(
                                        bitmap = page.bitmap,
                                        contentDescription = "PDF Page ${index + 1} of ${renderedPages.size}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Page ${index + 1} of ${renderedPages.size}  •  Pinch or double-tap to zoom",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
