package com.example.feature.settings

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.vanijyaFilterChipColors
import com.example.core.pdf.CompanyMediaProcessor
import com.example.ui.theme.PdfPaperBorder
import com.example.ui.theme.PdfPaperMutedInk
import com.example.ui.theme.PdfPaperSurface
import com.example.ui.theme.SignatureInkBlack
import com.example.ui.theme.SignatureInkNavy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reusable Logo & Signature setup block for Business Profile and Invoice Branding settings.
 * Supports:
 * - Logo via Camera (gracefully checked for hardware), Gallery (PickVisualMedia), or File (OpenDocument),
 *   cropped to square or rounded square and compressed into app sandbox (`filesDir/company_media/`).
 * - Signature via finger-drawn Signature Pad (with Undo & Clear) or picked image (white background
 *   removed to transparent PNG, trimmed & scaled) stored in app sandbox.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessLogoAndSignatureEditor(
    companyId: String,
    logoUri: String,
    signatureUri: String,
    onLogoUpdated: (String) -> Unit,
    onSignatureUpdated: (String) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasCameraHardware = remember(context) {
        runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        }.getOrDefault(false)
    }

    var pendingLogoSourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showSignaturePad by remember { mutableStateOf(false) }
    var tempCameraFile by remember { mutableStateOf<File?>(null) }

    val logoPreviewBitmap = remember(logoUri) {
        CompanyMediaProcessor.loadCompanyBitmapSafe(context, logoUri, maxDimPx = 256)
    }
    val signaturePreviewBitmap = remember(signatureUri) {
        CompanyMediaProcessor.loadCompanyBitmapSafe(context, signatureUri, maxDimPx = 320)
    }

    fun handleIncomingLogoUri(uri: Uri?, deleteTempFile: File? = null) {
        if (uri == null) {
            runCatching { deleteTempFile?.delete() }
            return
        }
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                val decoded = CompanyMediaProcessor.decodeBitmapFromUri(context, uri, maxDimPx = 1024)
                runCatching { deleteTempFile?.delete() }
                decoded
            }
            if (bmp != null) {
                pendingLogoSourceBitmap?.takeIf { !it.isRecycled }?.recycle()
                pendingLogoSourceBitmap = bmp
            } else {
                onStatusMessage("Could not read selected image")
            }
        }
    }

    val logoGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handleIncomingLogoUri(uri) }

    val logoFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handleIncomingLogoUri(uri) }

    val logoCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = tempCameraFile
        tempCameraFile = null
        if (success && file != null && file.exists()) {
            handleIncomingLogoUri(Uri.fromFile(file), deleteTempFile = file)
        } else {
            runCatching { file?.delete() }
        }
    }

    val signatureGalleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedFile = withContext(Dispatchers.IO) {
                    val bmp = CompanyMediaProcessor.decodeBitmapFromUri(context, uri, maxDimPx = 1024)
                        ?: return@withContext null
                    try {
                        CompanyMediaProcessor.saveProcessedSignature(
                            context = context,
                            companyId = companyId,
                            source = bmp,
                            alreadyTransparentPad = false
                        )
                    } finally {
                        if (!bmp.isRecycled) bmp.recycle()
                    }
                }
                if (savedFile != null) {
                    onSignatureUpdated(savedFile.absolutePath)
                    onStatusMessage("Signature saved as transparent PNG")
                } else {
                    onStatusMessage("Could not process signature image")
                }
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Business Logo Block
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("biz_logo_setup_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(PdfPaperSurface)
                            .border(1.dp, PdfPaperBorder, RoundedCornerShape(14.dp))
                            .testTag("biz_logo_preview_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (logoPreviewBitmap != null) {
                            Image(
                                bitmap = logoPreviewBitmap.asImageBitmap(),
                                contentDescription = "Business logo preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = "No logo set",
                                tint = PdfPaperMutedInk,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Business Logo",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (logoPreviewBitmap != null) {
                                "Saved in app vault • included in backups"
                            } else {
                                "Shown on invoices, vouchers, reports & company card"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasCameraHardware) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val (file, uri) = CompanyMediaProcessor.createTempCameraCaptureTarget(context)
                                    tempCameraFile = file
                                    logoCameraLauncher.launch(uri)
                                }.onFailure {
                                    onStatusMessage("Camera unavailable on this device")
                                }
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("biz_logo_camera_btn")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            logoGalleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("biz_logo_gallery_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gallery")
                    }
                    OutlinedButton(
                        onClick = {
                            logoFilePicker.launch(arrayOf("image/*"))
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("biz_logo_file_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("File")
                    }
                    if (logoUri.isNotBlank()) {
                        TextButton(
                            onClick = {
                                CompanyMediaProcessor.deleteSandboxFileIfOwned(context, logoUri)
                                onLogoUpdated("")
                                onStatusMessage("Logo removed")
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("biz_logo_remove_btn")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }

        // 2. Authorised Signature Block
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("biz_signature_setup_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(PdfPaperSurface)
                            .border(1.dp, PdfPaperBorder, RoundedCornerShape(10.dp))
                            .testTag("biz_signature_preview_box"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (signaturePreviewBitmap != null) {
                            Image(
                                bitmap = signaturePreviewBitmap.asImageBitmap(),
                                contentDescription = "Authorised signature preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        } else {
                            Text(
                                text = "No sign",
                                style = MaterialTheme.typography.labelSmall,
                                color = PdfPaperMutedInk
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Authorised Signature",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (signaturePreviewBitmap != null) {
                                "Transparent PNG ready • prints cleanly on PDFs"
                            } else {
                                "Draw with finger or pick an image (white background removed)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSignaturePad = true },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("biz_signature_draw_btn")
                    ) {
                        Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Draw signature")
                    }
                    OutlinedButton(
                        onClick = {
                            signatureGalleryPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("biz_signature_pick_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick image")
                    }
                    if (signatureUri.isNotBlank()) {
                        TextButton(
                            onClick = {
                                CompanyMediaProcessor.deleteSandboxFileIfOwned(context, signatureUri)
                                onSignatureUpdated("")
                                onStatusMessage("Signature removed")
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("biz_signature_remove_btn")
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }

    // Logo Crop & Compress Dialog
    pendingLogoSourceBitmap?.let { srcBmp ->
        LogoCropAndConfirmDialog(
            sourceBitmap = srcBmp,
            onDismiss = {
                if (!srcBmp.isRecycled) srcBmp.recycle()
                pendingLogoSourceBitmap = null
            },
            onConfirmSave = { roundedSquare ->
                scope.launch {
                    val savedFile = withContext(Dispatchers.IO) {
                        try {
                            CompanyMediaProcessor.saveProcessedLogo(
                                context = context,
                                companyId = companyId,
                                source = srcBmp,
                                roundedSquare = roundedSquare
                            )
                        } finally {
                            if (!srcBmp.isRecycled) srcBmp.recycle()
                        }
                    }
                    pendingLogoSourceBitmap = null
                    onLogoUpdated(savedFile.absolutePath)
                    onStatusMessage("Logo cropped & saved")
                }
            }
        )
    }

    // Finger-Drawing Signature Pad Dialog
    if (showSignaturePad) {
        SignaturePadDialog(
            onDismiss = { showSignaturePad = false },
            onSaveBitmap = { renderedBmp ->
                scope.launch {
                    val savedFile = withContext(Dispatchers.IO) {
                        try {
                            CompanyMediaProcessor.saveProcessedSignature(
                                context = context,
                                companyId = companyId,
                                source = renderedBmp,
                                alreadyTransparentPad = true
                            )
                        } finally {
                            if (!renderedBmp.isRecycled) renderedBmp.recycle()
                        }
                    }
                    showSignaturePad = false
                    onSignatureUpdated(savedFile.absolutePath)
                    onStatusMessage("Signature saved")
                }
            }
        )
    }
}

/**
 * Lets the user choose Square vs Rounded Square crop for a business logo, previews the cropped
 * result live, and compresses it into the app sandbox.
 */
@Composable
fun LogoCropAndConfirmDialog(
    sourceBitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirmSave: (roundedSquare: Boolean) -> Unit
) {
    val chipColors = vanijyaFilterChipColors()
    var roundedSquare by remember { mutableStateOf(true) }
    val croppedPreview = remember(sourceBitmap, roundedSquare) {
        CompanyMediaProcessor.cropAndResizeLogo(sourceBitmap, roundedSquare = roundedSquare, maxDimPx = 320)
    }
    DisposableEffect(croppedPreview) {
        onDispose {
            if (!croppedPreview.isRecycled) croppedPreview.recycle()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crop Business Logo") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(168.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PdfPaperSurface)
                        .border(1.dp, PdfPaperBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = croppedPreview.asImageBitmap(),
                        contentDescription = "Cropped logo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !roundedSquare,
                        onClick = { roundedSquare = false },
                        label = { Text("Square") },
                        colors = chipColors,
                        modifier = Modifier.testTag("logo_crop_square_chip")
                    )
                    FilterChip(
                        selected = roundedSquare,
                        onClick = { roundedSquare = true },
                        label = { Text("Rounded square") },
                        colors = chipColors,
                        modifier = Modifier.testTag("logo_crop_rounded_chip")
                    )
                }
                Text(
                    text = "Compressed automatically for sharp PDFs & compact backups.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmSave(roundedSquare) },
                modifier = Modifier.testTag("logo_crop_save_btn")
            ) {
                Text("Save logo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Interactive finger-drawing signature pad with smooth quadratic strokes, Undo, Clear,
 * ink colour choice (Royal Blue / Black), and transparent PNG export.
 */
@Composable
fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onSaveBitmap: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(640, 260)) }
    var inkChoice by remember { mutableIntStateOf(0) } // 0 = Blue ink, 1 = Black ink

    val composeInkColor = if (inkChoice == 0) SignatureInkNavy else SignatureInkBlack
    val androidInkColor = if (inkChoice == 0) AndroidColor.rgb(18, 36, 84) else AndroidColor.rgb(20, 23, 31)
    val hasInk = strokes.isNotEmpty() || activeStroke.isNotEmpty()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("signature_pad_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Draw Authorised Signature",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sign smoothly with your finger; saved as transparent PNG",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            0 to SignatureInkNavy,
                            1 to SignatureInkBlack
                        ).forEach { (idx, color) ->
                            Surface(
                                shape = CircleShape,
                                color = color,
                                border = BorderStroke(
                                    width = if (inkChoice == idx) 2.5.dp else 1.dp,
                                    color = if (inkChoice == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                onClick = { inkChoice = idx },
                                modifier = Modifier
                                    .size(30.dp)
                                    .testTag("signature_pad_ink_$idx")
                            ) {}
                        }
                    }
                }

                // Paper-white drawing pad (consistent contrast in Light, Dark & AMOLED)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PdfPaperSurface)
                        .border(1.2.dp, PdfPaperBorder, RoundedCornerShape(16.dp))
                        .onSizeChanged { if (it.width > 0 && it.height > 0) canvasSize = it }
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                strokes.add(listOf(pos))
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    activeStroke = listOf(start)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val p = Offset(
                                        change.position.x.coerceIn(0f, size.width.toFloat()),
                                        change.position.y.coerceIn(0f, size.height.toFloat())
                                    )
                                    val last = activeStroke.lastOrNull()
                                    if (last == null || (p - last).getDistance() >= 2.5f) {
                                        activeStroke = activeStroke + p
                                    }
                                },
                                onDragEnd = {
                                    if (activeStroke.isNotEmpty()) {
                                        strokes.add(activeStroke)
                                        activeStroke = emptyList()
                                    }
                                },
                                onDragCancel = {
                                    if (activeStroke.isNotEmpty()) {
                                        strokes.add(activeStroke)
                                        activeStroke = emptyList()
                                    }
                                }
                            )
                        }
                        .testTag("signature_pad_canvas")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle signature baseline guide
                        val lineY = size.height * 0.78f
                        drawLine(
                            color = PdfPaperBorder,
                            start = Offset(24f, lineY),
                            end = Offset(size.width - 24f, lineY),
                            strokeWidth = 1.5f
                        )

                        fun drawSmoothStroke(pts: List<Offset>) {
                            if (pts.isEmpty()) return
                            if (pts.size == 1) {
                                drawCircle(color = composeInkColor, radius = 3.5f, center = pts[0])
                                return
                            }
                            val path = Path().apply {
                                moveTo(pts[0].x, pts[0].y)
                                for (i in 1 until pts.size) {
                                    val prev = pts[i - 1]
                                    val cur = pts[i]
                                    quadraticTo(
                                        prev.x,
                                        prev.y,
                                        (prev.x + cur.x) / 2f,
                                        (prev.y + cur.y) / 2f
                                    )
                                }
                                lineTo(pts.last().x, pts.last().y)
                            }
                            drawPath(
                                path = path,
                                color = composeInkColor,
                                style = Stroke(
                                    width = 6.5f,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        strokes.forEach { drawSmoothStroke(it) }
                        if (activeStroke.isNotEmpty()) drawSmoothStroke(activeStroke)
                    }

                    if (!hasInk) {
                        Text(
                            text = "Sign above this line",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = PdfPaperMutedInk,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp)
                        )
                    }
                }

                // Undo / Clear Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex)
                        },
                        enabled = strokes.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("signature_pad_undo_btn")
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Undo")
                    }
                    OutlinedButton(
                        onClick = {
                            strokes.clear()
                            activeStroke = emptyList()
                        },
                        enabled = hasInk,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("signature_pad_clear_btn")
                    ) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear")
                    }
                }

                // Cancel / Save Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val allStrokes = buildList {
                                strokes.forEach { st -> add(st.map { it.x to it.y }) }
                                if (activeStroke.isNotEmpty()) add(activeStroke.map { it.x to it.y })
                            }
                            val rendered = CompanyMediaProcessor.renderSignatureStrokesToBitmap(
                                strokes = allStrokes,
                                canvasWidthPx = canvasSize.width.coerceAtLeast(320),
                                canvasHeightPx = canvasSize.height.coerceAtLeast(160),
                                strokeWidthPx = 6.5f,
                                inkColor = androidInkColor
                            )
                            onSaveBitmap(rendered)
                        },
                        enabled = hasInk,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("signature_pad_save_btn")
                    ) {
                        Text("Save signature")
                    }
                }
            }
        }
    }
}
