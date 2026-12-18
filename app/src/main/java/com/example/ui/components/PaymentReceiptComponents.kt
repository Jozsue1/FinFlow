package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.model.PaymentPlanReceipt
import com.example.ui.theme.isDarkThemeActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Encoded Base64 receipt ready for Firestore storage within the 1 MiB document budget.
 */
data class EncodedReceiptResult(
    val base64: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Int
)

private const val MAX_RECEIPT_BINARY_BYTES = 620_000
private const val INITIAL_MAX_EDGE_PX = 1920

/**
 * Reads a gallery image/screenshot [uri], corrects EXIF orientation, and adaptively
 * encodes it into high-clarity Base64 (WEBP_LOSSY on API 30+, JPEG on API 24-29)
 * strictly bounded below Firestore's 1 MiB document limit.
 */
suspend fun encodeReceiptUriToBase64(
    context: Context,
    uri: Uri
): Result<EncodedReceiptResult> = withContext(Dispatchers.IO) {
    try {
        val originalBitmap = decodeOrientedBitmap(context, uri)
            ?: return@withContext Result.failure(IllegalArgumentException("No se pudo leer la imagen seleccionada."))

        val format: Bitmap.CompressFormat
        val mimeType: String
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            format = Bitmap.CompressFormat.WEBP_LOSSY
            mimeType = "image/webp"
        } else {
            format = Bitmap.CompressFormat.JPEG
            mimeType = "image/jpeg"
        }

        val edgeSteps = listOf(INITIAL_MAX_EDGE_PX, 1600, 1320, 1080, 880, 720)
        val qualitySteps = listOf(92, 86, 80, 72, 64, 56, 48)

        var bestBytes: ByteArray? = null
        var bestWidth = originalBitmap.width
        var bestHeight = originalBitmap.height

        var currentBitmap: Bitmap = originalBitmap
        try {
            outer@ for (maxEdge in edgeSteps) {
                val scaled = scaleBitmapIfNeeded(originalBitmap, maxEdge)
                if (scaled !== currentBitmap && currentBitmap !== originalBitmap) {
                    currentBitmap.recycle()
                }
                currentBitmap = scaled

                for (quality in qualitySteps) {
                    val out = ByteArrayOutputStream()
                    currentBitmap.compress(format, quality, out)
                    val bytes = out.toByteArray()
                    bestBytes = bytes
                    bestWidth = currentBitmap.width
                    bestHeight = currentBitmap.height

                    val estimatedBase64Len = ((bytes.size + 2) / 3) * 4
                    if (bytes.size <= MAX_RECEIPT_BINARY_BYTES &&
                        estimatedBase64Len <= PaymentPlanReceipt.MAX_BASE64_LENGTH
                    ) {
                        break@outer
                    }
                }
            }
        } finally {
            if (currentBitmap !== originalBitmap && !currentBitmap.isRecycled) {
                currentBitmap.recycle()
            }
            if (!originalBitmap.isRecycled) {
                originalBitmap.recycle()
            }
        }

        val finalBytes = bestBytes
            ?: return@withContext Result.failure(IllegalStateException("Error al comprimir el comprobante."))
        val base64 = Base64.encodeToString(finalBytes, Base64.NO_WRAP)

        if (base64.length > PaymentPlanReceipt.MAX_BASE64_LENGTH ||
            finalBytes.size > PaymentPlanReceipt.MAX_BINARY_BYTES
        ) {
            return@withContext Result.failure(
                IllegalArgumentException("La imagen sigue siendo demasiado grande. Intenta con una captura más ligera.")
            )
        }

        Result.success(
            EncodedReceiptResult(
                base64 = base64,
                mimeType = mimeType,
                width = bestWidth.coerceAtLeast(1),
                height = bestHeight.coerceAtLeast(1),
                sizeBytes = finalBytes.size.coerceAtLeast(1)
            )
        )
    } catch (oom: OutOfMemoryError) {
        Result.failure(IllegalStateException("Memoria insuficiente para procesar la imagen.", oom))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

private fun decodeOrientedBitmap(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(resolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val w = info.size.width
            val h = info.size.height
            val longest = max(w, h)
            if (longest > INITIAL_MAX_EDGE_PX) {
                val ratio = INITIAL_MAX_EDGE_PX.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    (w * ratio).roundToInt().coerceAtLeast(1),
                    (h * ratio).roundToInt().coerceAtLeast(1)
                )
            }
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var inSampleSize = 1
    while (max(bounds.outWidth / inSampleSize, bounds.outHeight / inSampleSize) > INITIAL_MAX_EDGE_PX * 2) {
        inSampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
        this.inSampleSize = inSampleSize
        inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: return null

    val orientation = runCatching {
        resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        else -> return rawBitmap
    }
    val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
    if (rotated !== rawBitmap) {
        rawBitmap.recycle()
    }
    return rotated
}

private fun scaleBitmapIfNeeded(source: Bitmap, maxEdge: Int): Bitmap {
    val longest = max(source.width, source.height)
    if (longest <= maxEdge) return source
    val scale = maxEdge.toFloat() / longest.toFloat()
    val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
    val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, targetW, targetH, true)
}

fun decodeBase64ToBitmap(base64: String): Bitmap? {
    if (base64.isBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Throwable) {
        null
    }
}

/**
 * Decodes [base64] and shares it as a high-quality JPEG via Android's FileProvider & share sheet
 * for universal compatibility across WhatsApp, email, and gallery apps.
 */
suspend fun shareReceiptImage(
    context: Context,
    planLabel: String,
    base64: String
): Boolean = withContext(Dispatchers.IO) {
    try {
        val bitmap = decodeBase64ToBitmap(base64) ?: return@withContext false
        val sharedDir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val safeName = planLabel
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "pago" }
        val outFile = File(sharedDir, "comprobante_${safeName}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos)
            fos.flush()
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Comprobante de pago - $planLabel")
            putExtra(Intent.EXTRA_TEXT, "Comprobante de pago: $planLabel")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Compartir comprobante").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(chooser)
        }
        true
    } catch (_: Exception) {
        false
    }
}

@Composable
fun ReceiptConfirmationDialog(
    planLabel: String,
    isProcessingImage: Boolean,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onConfirmWithoutReceipt: () -> Unit,
    onChooseReceiptFromGallery: () -> Unit
) {
    val accentGreen = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF059669)
    val accentBg = if (isDarkThemeActive) Color(0xFF133329) else Color(0xFFD1FAE5)

    AlertDialog(
        onDismissRequest = { if (!isProcessingImage) onDismiss() },
        icon = {
            Surface(
                shape = CircleShape,
                color = accentBg,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = accentGreen,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "¿Tienes comprobante?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Puedes adjuntar una foto o captura de pantalla del pago \"$planLabel\" antes de guardarlo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (isProcessingImage) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Optimizando comprobante...",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onChooseReceiptFromGallery,
                enabled = !isProcessingImage,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentGreen,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("receipt_dialog_yes_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sí", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isProcessingImage,
                    modifier = Modifier.testTag("receipt_dialog_cancel_button")
                ) {
                    Text("Cancelar")
                }
                OutlinedButton(
                    onClick = onConfirmWithoutReceipt,
                    enabled = !isProcessingImage,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("receipt_dialog_no_button")
                ) {
                    Text("No", fontWeight = FontWeight.Bold)
                }
            }
        },
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.testTag("receipt_confirmation_dialog")
    )
}

@Composable
fun PaymentWithReceiptCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emerald = if (isDarkThemeActive) Color(0xFF34D399) else Color(0xFF059669)
    val cardBg = if (isDarkThemeActive) Color(0xFF102821) else Color(0xFFECFDF5)
    val badgeBg = if (isDarkThemeActive) Color(0xFF193F33) else Color(0xFFD1FAE5)

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, emerald.copy(alpha = 0.48f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("payment_with_receipt_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeBg,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = "Comprobante de pago",
                            tint = emerald,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Pago con comprobante",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = emerald
                        )
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = emerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Toca para ver o compartir la imagen guardada",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Abrir comprobante",
                tint = emerald,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun AttachReceiptOptionalCard(
    isProcessing: Boolean,
    onAttachClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = { if (!isProcessing) onAttachClick() },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("attach_receipt_optional_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = "Adjuntar comprobante",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = if (isProcessing) "Guardando comprobante..." else "Adjuntar comprobante",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Este pago no tiene comprobante todavía",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun ReceiptViewerDialog(
    planLabel: String,
    receipt: PaymentPlanReceipt?,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onShare: () -> Unit,
    onReplaceReceipt: () -> Unit,
    onDismiss: () -> Unit
) {
    val decodedBitmap by produceState<Bitmap?>(initialValue = null, key1 = receipt?.imageBase64) {
        val raw = receipt?.imageBase64
        value = if (!raw.isNullOrBlank()) {
            withContext(Dispatchers.IO) { decodeBase64ToBitmap(raw) }
        } else {
            null
        }
    }

    var scale by remember(receipt?.imageBase64) { mutableFloatStateOf(1f) }
    var offset by remember(receipt?.imageBase64) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = nextScale
        offset = if (nextScale > 1.02f) {
            offset + panChange
        } else {
            Offset.Zero
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xF5090D14))
                .testTag("receipt_viewer_dialog")
        ) {
            // Zoomable image area
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(receipt?.imageBase64) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .transformable(state = transformState),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = Color.White)
                            Text(
                                text = "Cargando comprobante...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                    decodedBitmap != null -> {
                        val bmp = decodedBitmap!!
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Comprobante de pago de $planLabel",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp, vertical = 84.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                                .testTag("receipt_viewer_image")
                        )
                    }
                    !errorMessage.isNullOrBlank() -> {
                        Column(
                            modifier = Modifier.padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = onRetry) {
                                    Text("Reintentar", color = Color.White)
                                }
                                Button(onClick = onReplaceReceipt) {
                                    Text("Cargar otro")
                                }
                            }
                        }
                    }
                    else -> {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            }

            // Top overlay header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("receipt_viewer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar comprobante"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pago con comprobante",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = planLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (decodedBitmap != null) {
                    IconButton(
                        onClick = onShare,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("receipt_viewer_share_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir comprobante"
                        )
                    }
                }
            }

            // Bottom overlay actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onReplaceReceipt,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("receipt_viewer_replace_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cambiar", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onShare,
                    enabled = decodedBitmap != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("receipt_viewer_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Compartir", fontWeight = FontWeight.Bold)
                }
            }

            // Subtle resolution / pinch hint
            if (receipt != null && receipt.sizeBytes > 0L && decodedBitmap != null) {
                val kb = min(max(receipt.sizeBytes / 1024L, 1L), 9999L)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.52f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 76.dp)
                ) {
                    Text(
                        text = "${receipt.width}×${receipt.height} • ${kb} KB • Pellizca o doble toque para zoom",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
