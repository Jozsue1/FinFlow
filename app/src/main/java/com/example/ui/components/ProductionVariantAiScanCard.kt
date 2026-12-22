package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.assistant.ProductionAiScanState
import com.example.assistant.ProductionVariantAiScanner
import com.example.assistant.ResolvedProductionScanResult
import com.example.assistant.ScannedProductionVariantResult
import com.example.assistant.UnknownComidaResolution
import com.example.ui.screens.ActiveProductionPoint
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.getLocalDebugAppCheckToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

enum class ProductionAiScanLaunchTrigger {
    NONE,
    GALLERY,
    CAMERA
}

/**
 * Interactive AI Image Scanner card embedded inside the Production Variant creation/editor dialog.
 * Supports:
 * - Zero-permission Android Photo Picker (WhatsApp screenshots, Messenger, gallery photos)
 * - Direct Camera capture with runtime CAMERA permission & FileProvider URI (handwritten paper notes)
 * - Zoomable image viewer so the user can visually cross-check decoded handwriting right while editing
 * - Transparent loading, decoded summary/abbreviations notes, mismatch warnings, and retryable errors.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductionVariantAiScanCard(
    activePoints: List<ActiveProductionPoint>,
    orderedComidas: List<String>,
    currentPointCode: String,
    whatsappPhone: String = "",
    initialAutoTrigger: ProductionAiScanLaunchTrigger = ProductionAiScanLaunchTrigger.NONE,
    onAutoTriggerConsumed: () -> Unit = {},
    onScanSuccess: (ScannedProductionVariantResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var scanState by remember { mutableStateOf<ProductionAiScanState>(ProductionAiScanState.Idle) }
    var rawScanResult by remember { mutableStateOf<ScannedProductionVariantResult?>(null) }
    var unknownResolutions by remember { mutableStateOf<Map<String, UnknownComidaResolution>>(emptyMap()) }
    var expandedUnknownName by remember { mutableStateOf<String?>(null) }
    var sortCustomerOrdersAlpha by remember { mutableStateOf(true) }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lastImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showZoomDialog by remember { mutableStateOf(false) }
    var showOrdersImageZoomDialog by remember { mutableStateOf(false) }
    var showDecodedDetails by remember { mutableStateOf(true) }
    var cameraPermissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    val resolvedScan: ResolvedProductionScanResult? = remember(rawScanResult, unknownResolutions, orderedComidas) {
        rawScanResult?.let { raw ->
            ProductionVariantAiScanner.applyComidaResolutions(
                rawResult = raw,
                resolutions = unknownResolutions,
                orderedComidas = orderedComidas
            )
        }
    }

    val generatedOrdersBitmap: Bitmap? = remember(resolvedScan, sortCustomerOrdersAlpha, currentPointCode) {
        val current = resolvedScan ?: return@remember null
        val orders = current.resolvedResult.customerOrders
        if (orders.isEmpty()) return@remember null
        val totals = current.resolvedResult.distribution.ifEmpty {
            linkedMapOf<String, Long>().apply {
                orders.forEach { order ->
                    order.items.forEach { line ->
                        this[line.comidaName] = (this[line.comidaName] ?: 0L) + line.quantity
                    }
                }
            }
        }
        val label = current.resolvedResult.suggestedPresentation
            .ifBlank { current.resolvedResult.detectedPointSelectorCode ?: currentPointCode }
        renderOrganizedOrdersBitmap(
            orders = orders,
            totalsByComida = totals,
            batchLabel = label,
            sortAlphabetically = sortCustomerOrdersAlpha,
            headerTitle = "LISTA PARA EMBOLSAR",
            appliedReplacements = current.appliedReplacements
        )
    }

    fun applyUnknownResolution(comidaName: String, resolution: UnknownComidaResolution) {
        val raw = rawScanResult ?: return
        val nextMap = unknownResolutions.toMutableMap().apply {
            this[comidaName] = resolution
        }
        unknownResolutions = nextMap
        val nextResolved = ProductionVariantAiScanner.applyComidaResolutions(
            rawResult = raw,
            resolutions = nextMap,
            orderedComidas = orderedComidas
        )
        expandedUnknownName = nextResolved.pendingUnknownNames.firstOrNull()
        scanState = ProductionAiScanState.Success(nextResolved.resolvedResult)
        onScanSuccess(nextResolved.resolvedResult)
    }

    fun runAiScan(imageUri: Uri, cachedBitmap: Bitmap? = null) {
        val isNewSelection = imageUri != lastImageUri
        lastImageUri = imageUri
        if (isNewSelection && cachedBitmap == null) {
            previewBitmap = null
        }
        cameraPermissionDeniedMsg = null
        scope.launch {
            scanState = ProductionAiScanState.Scanning("Preparando imagen...")
            try {
                val bitmap = cachedBitmap
                    ?: ProductionVariantAiScanner.loadOrientedBitmap(context, imageUri)
                previewBitmap = bitmap
                val result = ProductionVariantAiScanner.scanVariantFromBitmap(
                    bitmap = bitmap,
                    activePoints = activePoints,
                    orderedComidas = orderedComidas,
                    currentPointCode = currentPointCode,
                    onStatusUpdate = { statusMsg ->
                        scanState = ProductionAiScanState.Scanning(statusMsg)
                    }
                )
                rawScanResult = result
                val initialUnknowns = result.items
                    .filter { it.isNewComida && it.quantity > 0L }
                    .associate { it.comidaName to (UnknownComidaResolution.Pending as UnknownComidaResolution) }
                unknownResolutions = initialUnknowns
                expandedUnknownName = initialUnknowns.keys.firstOrNull()

                val initialResolved = ProductionVariantAiScanner.applyComidaResolutions(
                    rawResult = result,
                    resolutions = initialUnknowns,
                    orderedComidas = orderedComidas
                )
                scanState = ProductionAiScanState.Success(initialResolved.resolvedResult)
                showDecodedDetails = true
                onScanSuccess(initialResolved.resolvedResult)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                scanState = ProductionAiScanState.Error(
                    ProductionVariantAiScanner.formatUserFriendlyError(e)
                )
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runAiScan(uri)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            runAiScan(uri)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingCameraUri
        if (success && capturedUri != null) {
            runAiScan(capturedUri)
        }
    }

    fun launchCameraCapture() {
        try {
            val uri = createTempScanCameraUri(context)
            pendingCameraUri = uri
            cameraPermissionDeniedMsg = null
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            scanState = ProductionAiScanState.Error(
                "No se pudo abrir la cámara: ${e.message ?: "error desconocido"}"
            )
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            launchCameraCapture()
        } else {
            cameraPermissionDeniedMsg =
                "Permiso de cámara denegado. Puedes otorgarlo en Ajustes o usar 'Galería / Captura'."
        }
    }

    fun requestCameraAndCapture() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(initialAutoTrigger) {
        when (initialAutoTrigger) {
            ProductionAiScanLaunchTrigger.GALLERY -> {
                onAutoTriggerConsumed()
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
            ProductionAiScanLaunchTrigger.CAMERA -> {
                onAutoTriggerConsumed()
                requestCameraAndCapture()
            }
            ProductionAiScanLaunchTrigger.NONE -> Unit
        }
    }

    // Zoomable image viewer modal for reviewing messy handwritten paper while editing quantities
    if (showZoomDialog && previewBitmap != null) {
        ZoomableScannedImageDialog(
            bitmap = previewBitmap!!,
            onDismiss = { showZoomDialog = false }
        )
    }

    // Zoomable fullscreen viewer for the generated per-person bagging sheet image
    if (showOrdersImageZoomDialog && generatedOrdersBitmap != null) {
        ZoomableScannedImageDialog(
            bitmap = generatedOrdersBitmap,
            onDismiss = { showOrdersImageZoomDialog = false }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("production_ai_scan_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f),
        border = BorderStroke(
            1.dp,
            when (scanState) {
                is ProductionAiScanState.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                is ProductionAiScanState.Success -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rellenar desde Imagen con IA",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Descifra capturas de WhatsApp o notas escritas a mano con abreviaturas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Tappable thumbnail when an image is loaded
                previewBitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showZoomDialog = true }
                            .testTag("ai_scan_preview_thumbnail"),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Ver imagen escaneada ampliada",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .padding(3.dp)
                                .size(18.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Action Buttons Row (Photo Picker + Documents/Files fallback + Camera for Handwritten Paper)
            val isScanning = scanState is ProductionAiScanState.Scanning
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanning,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ai_scan_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Galería",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { openDocumentLauncher.launch(arrayOf("image/*")) },
                    enabled = !isScanning,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ai_scan_files_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Archivos",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { requestCameraAndCapture() },
                    enabled = !isScanning,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ai_scan_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Foto",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Camera Permission Denied Feedback
            cameraPermissionDeniedMsg?.let { deniedText ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = deniedText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Scanning Progress Indicator
            AnimatedVisibility(
                visible = scanState is ProductionAiScanState.Scanning,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val statusMsg = (scanState as? ProductionAiScanState.Scanning)?.statusMessage
                    ?: "Analizando imagen..."
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_scan_loading_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = statusMsg,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Interpretando guisos, abreviaturas y cantidades...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Transparent Error Banner with Retry
            AnimatedVisibility(
                visible = scanState is ProductionAiScanState.Error,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val errorText = (scanState as? ProductionAiScanState.Error)?.message.orEmpty()
                val isAppCheckError = BuildConfig.DEBUG && (
                    errorText.contains("App Check", ignoreCase = true) ||
                        errorText.contains("403")
                    )
                val localDebugToken = remember(context, isAppCheckError) {
                    if (isAppCheckError) getLocalDebugAppCheckToken(context) else null
                }
                var debugTokenCopied by remember(localDebugToken) { mutableStateOf(false) }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_scan_error_banner")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (isAppCheckError && !localDebugToken.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Autorizar este teléfono en App Check (1 sola vez)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = localDebugToken,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Firebase Console → gen-lang-client-0025093263 → App Check → Apps → FinFlow → ⋮ Manage debug tokens → Add debug token.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(localDebugToken))
                                            debugTokenCopied = true
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_scan_copy_debug_token_button")
                                    ) {
                                        Icon(
                                            imageVector = if (debugTokenCopied) Icons.Default.CheckCircle else Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (debugTokenCopied) "Token copiado al portapapeles" else "Copiar token de depuración",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        lastImageUri?.let { uri ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = { runAiScan(uri, cachedBitmap = previewBitmap) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_scan_retry_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reintentar", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Decoded AI Summary, Unknown-Variant Resolution & Per-Person Bagging Image
            AnimatedVisibility(
                visible = scanState is ProductionAiScanState.Success,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val successResult = resolvedScan?.resolvedResult
                    ?: (scanState as? ProductionAiScanState.Success)?.result
                val unknownItems = resolvedScan?.unknownItems.orEmpty()
                val pendingUnknowns = resolvedScan?.pendingUnknownNames.orEmpty()
                val appliedReplacements = resolvedScan?.appliedReplacements.orEmpty()

                if (successResult != null) {
                    val hasWarnings = successResult.warnings.isNotEmpty() || pendingUnknowns.isNotEmpty()
                    val badgeColor = when {
                        hasWarnings || successResult.confidenceLevel == "BAJA" ->
                            MaterialTheme.colorScheme.tertiaryContainer
                        successResult.confidenceLevel == "ALTA" ->
                            MaterialTheme.colorScheme.primaryContainer
                        else ->
                            MaterialTheme.colorScheme.secondaryContainer
                    }
                    val badgeTextColor = when {
                        hasWarnings || successResult.confidenceLevel == "BAJA" ->
                            MaterialTheme.colorScheme.onTertiaryContainer
                        successResult.confidenceLevel == "ALTA" ->
                            MaterialTheme.colorScheme.onPrimaryContainer
                        else ->
                            MaterialTheme.colorScheme.onSecondaryContainer
                    }
                    val emerald = Color(0xFF10B981)
                    val whatsAppGreen = Color(0xFF25D366)

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Interactive Unknown-Variant Resolution Cards (e.g. "Barbacoa" not in catalog)
                        if (unknownItems.isNotEmpty()) {
                            unknownItems.forEach { unknownItem ->
                                val resolution = unknownResolutions[unknownItem.comidaName]
                                    ?: UnknownComidaResolution.Pending
                                val isExpanded = resolution is UnknownComidaResolution.Pending ||
                                    expandedUnknownName == unknownItem.comidaName

                                if (isExpanded) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            1.5.dp,
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_scan_unknown_resolution_${unknownItem.comidaName}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.WarningAmber,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.tertiary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = "En la lista hay \"${unknownItem.comidaName}\" (${unknownItem.quantity} pz)",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                                    )
                                                    Text(
                                                        text = "Esta variante no está en tu lista. ¿La agrego o se asignará a otra variante esa cantidad?",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.9f)
                                                    )
                                                }
                                            }

                                            // Option A: Reassign / merge into an existing catalog variant
                                            if (orderedComidas.isNotEmpty()) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.SwapHoriz,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Text(
                                                            text = "Asignar y sumar a otra presentación:",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }

                                                    FlowRow(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        orderedComidas.forEach { targetComida ->
                                                            val isSelectedTarget =
                                                                (resolution as? UnknownComidaResolution.MapToExisting)?.targetComida == targetComida
                                                            val currentTargetQty = rawScanResult?.distribution?.get(targetComida) ?: 0L
                                                            Surface(
                                                                onClick = {
                                                                    applyUnknownResolution(
                                                                        unknownItem.comidaName,
                                                                        UnknownComidaResolution.MapToExisting(targetComida)
                                                                    )
                                                                },
                                                                shape = RoundedCornerShape(10.dp),
                                                                color = if (isSelectedTarget) {
                                                                    emerald
                                                                } else {
                                                                    MaterialTheme.colorScheme.surface
                                                                },
                                                                border = BorderStroke(
                                                                    1.dp,
                                                                    if (isSelectedTarget) emerald else MaterialTheme.colorScheme.outlineVariant
                                                                ),
                                                                modifier = Modifier
                                                                    .heightIn(min = 48.dp)
                                                                    .testTag("ai_scan_map_${unknownItem.comidaName}_to_$targetComida")
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                                ) {
                                                                    Text(
                                                                        text = targetComida,
                                                                        style = MaterialTheme.typography.labelMedium,
                                                                        fontWeight = FontWeight.Bold,
                                                                        color = if (isSelectedTarget) {
                                                                            Color(0xFF052E16)
                                                                        } else {
                                                                            MaterialTheme.colorScheme.onSurface
                                                                        }
                                                                    )
                                                                    if (currentTargetQty > 0L) {
                                                                        Text(
                                                                            text = "(+${unknownItem.quantity} → ${currentTargetQty + unknownItem.quantity})",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            fontFamily = JetBrainsMonoFamily,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = if (isSelectedTarget) {
                                                                                Color(0xFF052E16)
                                                                            } else {
                                                                                emerald
                                                                            }
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Option B & C: Add as new variant OR Omit
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        applyUnknownResolution(
                                                            unknownItem.comidaName,
                                                            UnknownComidaResolution.AddAsNew
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                    modifier = Modifier
                                                        .weight(1.3f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_scan_add_new_${unknownItem.comidaName}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Agregar nueva",
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                OutlinedButton(
                                                    onClick = {
                                                        applyUnknownResolution(
                                                            unknownItem.comidaName,
                                                            UnknownComidaResolution.Omit
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                    modifier = Modifier
                                                        .weight(0.9f)
                                                        .heightIn(min = 48.dp)
                                                        .testTag("ai_scan_omit_${unknownItem.comidaName}")
                                                ) {
                                                    Text(
                                                        text = "Omitir",
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Compact resolved summary pill with 1-tap "Cambiar"
                                    val resolutionLabel = when (resolution) {
                                        is UnknownComidaResolution.MapToExisting ->
                                            "\"${unknownItem.comidaName}\" (${unknownItem.quantity} pz) → sumado a ${resolution.targetComida}"
                                        is UnknownComidaResolution.AddAsNew ->
                                            "\"${unknownItem.comidaName}\" (${unknownItem.quantity} pz) agregada como nueva"
                                        is UnknownComidaResolution.Omit ->
                                            "\"${unknownItem.comidaName}\" (${unknownItem.quantity} pz) omitida"
                                        is UnknownComidaResolution.Pending -> ""
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = emerald.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, emerald.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = emerald,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = resolutionLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { expandedUnknownName = unknownItem.comidaName },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Cambiar",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Decoded Totals & Notes Card
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_scan_success_summary")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (hasWarnings) Icons.Default.WarningAmber else Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = if (hasWarnings) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (pendingUnknowns.isNotEmpty()) {
                                                "Pendiente confirmar ${pendingUnknowns.size} variante(s)"
                                            } else {
                                                "Formulario rellenado (${successResult.detectedSumPieces} pz)"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = badgeColor
                                    ) {
                                        Text(
                                            text = "Confianza ${successResult.confidenceLevel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeTextColor,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (showDecodedDetails) {
                                    if (successResult.items.isNotEmpty()) {
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            successResult.items.forEach { item ->
                                                val chipBg = if (item.isNewComida) {
                                                    MaterialTheme.colorScheme.secondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                                }
                                                val chipFg = if (item.isNewComida) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = chipBg
                                                ) {
                                                    Text(
                                                        text = buildString {
                                                            append("${item.comidaName}: ${item.quantity}")
                                                            if (item.isNewComida) append(" (nueva)")
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = chipFg,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (successResult.summaryNotes.isNotBlank()) {
                                        Text(
                                            text = successResult.summaryNotes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    successResult.warnings.forEach { warning ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "⚠ $warning",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = { showDecodedDetails = !showDecodedDetails },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (showDecodedDetails) "Ocultar notas" else "Ver notas IA",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (previewBitmap != null) {
                                        TextButton(
                                            onClick = { showZoomDialog = true },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ZoomIn,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Ver foto original",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Per-Person Bagging List & High-Readability Generated Image (when names appear in the image)
                        if (successResult.customerOrders.isNotEmpty() && generatedOrdersBitmap != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.2.dp, emerald.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_scan_customer_orders_panel")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Lista para embolsar (${successResult.customerOrders.size} personas)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = if (appliedReplacements.isNotEmpty()) {
                                                    "Reemplazos aplicados automáticamente"
                                                } else {
                                                    "Toca la imagen para verla en pantalla completa"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Surface(
                                            onClick = { sortCustomerOrdersAlpha = !sortCustomerOrdersAlpha },
                                            shape = CircleShape,
                                            color = if (sortCustomerOrdersAlpha) {
                                                emerald.copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLow
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (sortCustomerOrdersAlpha) emerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.SortByAlpha,
                                                    contentDescription = null,
                                                    tint = if (sortCustomerOrdersAlpha) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = if (sortCustomerOrdersAlpha) "A–Z" else "Lista",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (sortCustomerOrdersAlpha) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    // Clean generated packing sheet preview (tap to zoom fullscreen while bagging)
                                    Surface(
                                        onClick = { showOrdersImageZoomDialog = true },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0xFFEDF2F7),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("ai_scan_orders_image_preview")
                                    ) {
                                        Image(
                                            bitmap = generatedOrdersBitmap.asImageBitmap(),
                                            contentDescription = "Imagen limpia con lista de personas y gorditas para embolsar",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 520.dp)
                                        )
                                    }

                                    // Fullscreen / Save / Share WhatsApp actions
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { showOrdersImageZoomDialog = true },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_scan_zoom_orders_image_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ZoomIn,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Ampliar",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = { saveOrganizedOrdersToGallery(context, generatedOrdersBitmap) },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_scan_save_orders_image_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Download,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Guardar",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        FilledTonalButton(
                                            onClick = {
                                                shareOrganizedOrdersViaWhatsApp(
                                                    context = context,
                                                    bitmap = generatedOrdersBitmap,
                                                    rawPhone = whatsappPhone
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = whatsAppGreen.copy(alpha = 0.2f),
                                                contentColor = Color(0xFF15803D)
                                            ),
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("ai_scan_share_orders_image_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Share,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "WhatsApp",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun createTempScanCameraUri(context: Context): Uri {
    val capturesDir = File(context.cacheDir, "ai_scan_captures").apply { mkdirs() }
    val photoFile = File(capturesDir, "variant_scan_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        photoFile
    )
}

@Composable
private fun ZoomableScannedImageDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        offset = if (nextScale > 1f) {
                            Offset(offset.x + pan.x, offset.y + pan.y)
                        } else {
                            Offset.Zero
                        }
                    }
                }
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Imagen escaneada ampliada",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "Pellizca para hacer zoom",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                        .testTag("close_zoomable_ai_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar vista ampliada",
                        tint = Color.White
                    )
                }
            }
        }
    }
}
