package com.example.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.graphics.drawable.toBitmap
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Scale
import com.example.data.model.ProductionPreset
import com.example.ui.screens.ActiveProductionPoint
import com.example.util.activeAppCheckDiagnosticMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

data class ScannedComidaItem(
    val comidaName: String,
    val quantity: Long,
    val rawSourceText: String = "",
    val confidence: String = "ALTA",
    val isNewComida: Boolean = false
)

data class ScannedProductionVariantResult(
    val detectedPointSelectorCode: String?,
    val suggestedPresentation: String,
    val expectedTotalPieces: Long?,
    val distribution: Map<String, Long>,
    val items: List<ScannedComidaItem>,
    val customerOrders: List<ParsedCustomerOrder> = emptyList(),
    val confidenceLevel: String,
    val summaryNotes: String,
    val warnings: List<String>
) {
    val detectedSumPieces: Long
        get() = distribution.values.sum()
}

sealed interface UnknownComidaResolution {
    data object Pending : UnknownComidaResolution
    data object AddAsNew : UnknownComidaResolution
    data class MapToExisting(val targetComida: String) : UnknownComidaResolution
    data object Omit : UnknownComidaResolution
}

data class ResolvedProductionScanResult(
    val resolvedResult: ScannedProductionVariantResult,
    val unknownItems: List<ScannedComidaItem>,
    val pendingUnknownNames: List<String>,
    val appliedReplacements: List<Pair<String, String>>
)

sealed interface ProductionAiScanState {
    data object Idle : ProductionAiScanState
    data class Scanning(val statusMessage: String) : ProductionAiScanState
    data class Success(val result: ScannedProductionVariantResult) : ProductionAiScanState
    data class Error(val message: String) : ProductionAiScanState
}

/**
 * Ultra-intelligent multimodal scanner powered by Firebase AI Logic (Gemini) that deciphers
 * WhatsApp/chat screenshots, printed lists, and messy or abbreviated handwritten paper notes
 * into structured production variant distributions.
 */
object ProductionVariantAiScanner {

    private const val TAG = "ProdVariantAiScanner"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_IMAGE_EDGE_PX = 1600
    private const val MAX_OUTPUT_TOKENS = 8192

    private val systemPromptText = """
        Eres un experto de élite en lectura óptica (OCR) y descifrado de pedidos de producción para un negocio mexicano de gorditas y guisos.
        Tu misión es analizar imágenes que pueden ser:
        1) Capturas de pantalla de WhatsApp, Messenger, SMS u otras apps de mensajería.
        2) Fotografías de hojas de papel o libretas escritas a mano (incluso con tinta roja/azul, letra cursiva difícil, rayones, manchas de tinta, tachaduras, abreviaturas extremas, marcas de conteo o notas al margen).
        3) Tablas, pizarras o notas rápidas.

        REGLAS ESTRICTAS DE INTELIGENCIA Y PRECISIÓN:
        - Ignora completamente ruido visual: manchas o salpicaduras de tinta roja/azul, rayas de cuaderno, espirales, dedos, fondos oscuros, mesas, horas (ej. 10:42 a.m., 14:35), porcentaje de batería, señal, fechas, saludos ("buenos días", "gracias", "listo") o números de teléfono. NUNCA confundas una hora, fecha o mancha con piezas de comida.
        - Interpreta correctamente abreviaturas, errores ortográficos y escritura rápida mexicana:
          * "Rajas": raj, rj, rjs, r, raja, r c/q, rajas con queso
          * "Chile": ch, chi, chil, chile rojo, chile verde, pic, ch. (SOLO si no dice "con queso" / "c/ queso" / "c/q" y distínguelo de Choriso, Choriqueso y Chorichile)
          * "Chile c/ queso": chile c/ queso, chile c/queso, chile con queso, chile y queso, ch c/q, ch/q, chile q (¡NO lo confundas con "Chile" simple ni con "Rajas" ni con "Choriqueso"!)
          * "Frijoles": frij, fr, fj, f, frijol, frj, frijoles c/q, frisol, frisoles
          * "Queso": q, qso, que, qs, ques, as, asadero, q.
          * "Requesón": req, rq, requ, reque, rqsn, requeson
          * "Mixtas": mix, mx, mxt, m, mixta, combinadas, comb
          * "Prensado": pren, pr, pre, prns, chich, chicharron, chicharrón, prens, prensad
          * "Pella": pel, pella, pl, p.lla, chich pella, de pella
          * "Choriso": chor, cho, chz, chorizo, chori (respeta la ortografía del catálogo si dice "Choriso")
          * "Choriqueso": chq, chorq, choriq, cho/q, chorizo c/q, chorizo con queso, chori queso, choriq
          * "Chorichile": chch, chorch, chorich, ch/ch, cho/ch, chorizo c/ch, chorizo con chile, chori chile
        - Cantidades: el número puede aparecer ANTES o DESPUÉS del guiso ("15 PRENSADO", "pren 10", "pren: 10", "pren - 10", "10 de prensado").
        - MODIFICADORES GLOBALES AL MARGEN (CRÍTICO): si en un costado, abajo o arriba aparece una nota como "+ 1 de cada una", "+1 de cada uno", "+1 c/u", "+2 c/u", "y 1 más de cada", "x2", "doble", APLÍCALE ese ajuste matemáticamente a CADA UNO de los guisos de la lista!
          Ejemplo:
          "15 PRENSADO, 15 REQUESON, 15 CHILE c/QUESO, 10 FRIJOLES, 5 QUESO" + "+ 1 de cada una"
          -> Prensado: 16, Requesón: 16, Chile c/ queso: 16, Frijoles: 11, Queso: 6 (Total: 65 pz).
          Explícalo claramente en summaryNotes.
        - Operaciones y marcas: si hay sumas ("5+5", "10 y 4"), súmalas. Si hay marcas de conteo (palitos ||||), cuéntalas.
        - Correcciones y tachaduras: si un número está tachado y reescrito al lado, o en WhatsApp un mensaje posterior corrige el anterior ("perdón, de rajas ponme 8 en vez de 6"), usa EXCLUSIVAMENTE el valor final corregido y anótalo brevemente en summaryNotes.
        - Múltiples renglones del mismo guiso (sin corrección): súmalos para obtener el total de ese guiso.
        - Validación matemática inteligente: si la imagen muestra un total escrito (ej. "Total 80", "Josué 90", "= 64"), suma tus cantidades extraídas y compáralas con ese total. Si algún dígito manuscrito es ambiguo (ej. 3 vs 8, 1 vs 7, 5 vs 6), usa el total escrito como restricción matemática para deducir el dígito correcto. Si aun así hay diferencia real, NO inventes cantidades falsas: reporta exactamente lo que dice la nota y agrega una advertencia clara en "warnings".
        - Mapeo al catálogo (CRÍTICO): usa SIEMPRE el nombre exacto del catálogo de guisos provisto por el usuario cuando corresponda. Si aparece un guiso o presentación que NO existe en el catálogo (por ejemplo "Barbacoa", "Deshebrada", "Chicharrón verde" o un guiso compuesto como "Chile c/ queso" si no está en el catálogo), NUNCA lo sustituyas por tu cuenta por otro guiso del catálogo: consérvalo con su nombre limpio capitalizado (ej. "Barbacoa") y marca isNewComida=true para que el usuario decida si lo agrega o lo reasigna a otra presentación.
        - LISTA DE PEDIDOS POR PERSONA (customerOrders): si la imagen muestra nombres de personas/clientes con las gorditas que pidió cada quien (ej. "Pedro: 2 queso, 4 prensado", "María 4 queso", listas de WhatsApp o libreta separadas por nombre de persona), extrae CADA persona en "customerOrders" con su nombre limpio capitalizado y sus guisos exactos (usando EXACTAMENTE los mismos nombres de comida que en "items", incluyendo guisos nuevos como "Barbacoa" sin sustituirlos). La suma por guiso de todas las personas debe coincidir con "items". Si la imagen es solo una lista general de producción sin nombres de personas individuales (o solo el nombre de un negocio/punto de venta global), devuelve customerOrders como arreglo vacío [].
        - Punto de venta: detecta si la imagen menciona algún punto de venta del catálogo (ej. Josué/JOSU, Colonia/COLO, Jaco/CHEV, Jacobo/HUAR/Huarache, Pedidos/PEDI, Ruth/RUTH) y devuelve su código selector exacto. Si la nota trae el nombre de un negocio/cliente particular (ej. "Ferretería La Batalla - Erica"), usa "PEDI" si existe en el catálogo y coloca el nombre del cliente/negocio en suggestedPresentation!
        - Presentación sugerida: si menciona un negocio, cliente, o nombre de variante (ej. "Ferretería La Batalla (Erica)", "Especial 64"), devuélvelo en suggestedPresentation (sin pasar de 50 caracteres). Si solo menciona un número igual al total, déjalo en "".
        - Nunca devuelvas cantidades negativas. Si un guiso aparece explícitamente con 0, puedes omitirlo o poner 0.
        - Responde SIEMPRE estrictamente en el JSON definido por el esquema, con notas en español claro y conciso.
    """.trimIndent()

    private val responseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "detectedPointOfSale" to Schema.string(
                    description = "Código selector exacto del punto de venta detectado (ej. JOSU, COLO, CHEV, HUAR, PEDI, RUTH) o cadena vacía si no aplica."
                ),
                "suggestedPresentation" to Schema.string(
                    description = "Nombre del cliente/negocio/variante detectado (ej. 'Ferreteria La Batalla (Erica)', 'Especial 70') o cadena vacía si no aparece."
                ),
                "expectedTotalPieces" to Schema.integer(
                    description = "Total de piezas escrito explícitamente en la imagen (0 si no se escribió ningún total)."
                ),
                "items" to Schema.array(
                    description = "Lista de guisos y cantidades FINALES (ya aplicando modificadores globales como '+1 de cada una').",
                    items = Schema.obj(
                        properties = mapOf(
                            "comidaName" to Schema.string(
                                description = "Nombre exacto del guiso del catálogo del usuario, o nombre limpio capitalizado si es un guiso nuevo o compuesto (ej. 'Chile c/ queso')."
                            ),
                            "quantity" to Schema.integer(
                                description = "Cantidad entera final no negativa de piezas para este guiso."
                            ),
                            "rawSourceText" to Schema.string(
                                description = "Texto original observado en la imagen (ej. '15 PRENSADO (+1 c/u)')."
                            ),
                            "confidence" to Schema.string(
                                description = "Nivel de confianza de esta línea: ALTA, MEDIA o BAJA."
                            ),
                            "isNewComida" to Schema.boolean(
                                description = "true solo si el guiso no pertenece al catálogo provisto."
                            )
                        )
                    )
                ),
                "customerOrders" to Schema.array(
                    description = "Lista de pedidos por persona SOLO si la imagen incluye nombres de personas con sus gorditas; si es una lista general sin nombres de personas, devolver arreglo vacío [].",
                    items = Schema.obj(
                        properties = mapOf(
                            "customerName" to Schema.string(
                                description = "Nombre limpio y capitalizado de la persona (ej. 'Pedro', 'María', 'Ana')."
                            ),
                            "note" to Schema.string(
                                description = "Nota opcional breve de esa persona (ej. 'sin picante', 'aparte') o cadena vacía."
                            ),
                            "items" to Schema.array(
                                description = "Guisos y cantidades exactas que pidió esta persona.",
                                items = Schema.obj(
                                    properties = mapOf(
                                        "comidaName" to Schema.string(
                                            description = "Nombre exacto del guiso (mismo nombre usado en items)."
                                        ),
                                        "quantity" to Schema.integer(
                                            description = "Cantidad entera positiva de piezas para esta persona."
                                        )
                                    )
                                )
                            )
                        )
                    )
                ),
                "confidenceLevel" to Schema.string(
                    description = "Confianza global de la lectura: ALTA, MEDIA o BAJA."
                ),
                "summaryNotes" to Schema.string(
                    description = "Resumen breve en español explicando lo descifrado, modificadores globales (+1 de cada una) y cliente si aplica."
                ),
                "warnings" to Schema.array(
                    description = "Lista de advertencias cortas en español si algún número estaba borroso, tachado o la suma no coincide con el total escrito.",
                    items = Schema.string()
                )
            ),
            optionalProperties = listOf("customerOrders")
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = MAX_OUTPUT_TOKENS
                responseMimeType = "application/json"
                responseSchema = this@ProductionVariantAiScanner.responseSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = MAX_OUTPUT_TOKENS
                responseMimeType = "application/json"
                responseSchema = this@ProductionVariantAiScanner.responseSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )
    }

    /**
     * Loads an image from [imageUri] reliably across Photo Picker, Google Photos, WhatsApp,
     * DocumentsUI, and Camera FileProvider URIs.
     *
     * Copies the source bytes into a temporary local file first so multi-pass decoding (bounds,
     * sampled pixels, EXIF orientation) and Retry actions never hit expired content URI streams.
     */
    suspend fun loadOrientedBitmap(context: Context, imageUri: Uri): Bitmap = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext ?: context
        val resolver = appContext.contentResolver
        val cacheDir = java.io.File(appContext.cacheDir, "ai_scan_captures").apply { mkdirs() }
        pruneOldTempFiles(cacheDir)
        val diagErrors = mutableListOf<String>()

        val localFile = if (imageUri.scheme == "file" && !imageUri.path.isNullOrBlank()) {
            java.io.File(imageUri.path!!)
        } else {
            null
        }

        // Strategy 1: If already a readable local file, decode directly; otherwise copy URI bytes to cache.
        val copiedTempFile = if (localFile != null && localFile.exists() && localFile.length() > 0L) {
            null
        } else {
            copyUriToTempFile(appContext, imageUri, cacheDir, diagErrors)
        }
        val workingFile: java.io.File? = copiedTempFile ?: localFile?.takeIf { it.exists() && it.length() > 0L }

        if (workingFile != null && workingFile.exists() && workingFile.length() > 0L) {
            try {
                return@withContext decodeOrientedFromFile(workingFile)
            } catch (e: Exception) {
                diagErrors.add("file:${e.javaClass.simpleName}")
                Log.w(TAG, "Strategy 1 file decode failed for $imageUri: ${e.message}", e)
            } finally {
                if (copiedTempFile != null) {
                    runCatching { copiedTempFile.delete() }
                }
            }
        }

        // Strategy 2: API 28+ ImageDecoder directly from ContentResolver (supports virtual/HEIC/cloud items)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            try {
                val source = android.graphics.ImageDecoder.createSource(resolver, imageUri)
                val decoded = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > MAX_IMAGE_EDGE_PX) {
                        val scale = MAX_IMAGE_EDGE_PX.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
                return@withContext ensureSoftwareArgb8888(decoded)
            } catch (e: Exception) {
                diagErrors.add("imgDec:${e.javaClass.simpleName}")
                Log.w(TAG, "ImageDecoder fallback failed for $imageUri: ${e.message}", e)
            }
        }

        // Strategy 3: Coil ImageLoader (handles unusual MediaStore, FileProvider, HEIC, WebP & virtual URIs)
        try {
            val loader = ImageLoader(appContext)
            val request = ImageRequest.Builder(appContext)
                .data(imageUri)
                .allowHardware(false)
                .size(MAX_IMAGE_EDGE_PX, MAX_IMAGE_EDGE_PX)
                .scale(Scale.FIT)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                val bmp = result.drawable.toBitmap(config = Bitmap.Config.ARGB_8888)
                return@withContext downscaleIfNeeded(ensureSoftwareArgb8888(bmp))
            } else {
                diagErrors.add("coil:empty")
            }
        } catch (e: Exception) {
            diagErrors.add("coil:${e.javaClass.simpleName}")
            Log.w(TAG, "Coil fallback failed for $imageUri: ${e.message}", e)
        }

        // Strategy 4: Direct ParcelFileDescriptor decoding
        try {
            resolver.openFileDescriptor(imageUri, "r")?.use { pfd ->
                val fd = pfd.fileDescriptor
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(fd, null, bounds)
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    var sample = 1
                    while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_IMAGE_EDGE_PX * 2) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                    val bmp = BitmapFactory.decodeFileDescriptor(fd, null, opts)
                    if (bmp != null) {
                        return@withContext downscaleIfNeeded(ensureSoftwareArgb8888(bmp))
                    }
                }
            }
        } catch (e: Exception) {
            diagErrors.add("pfd:${e.javaClass.simpleName}")
            Log.w(TAG, "ParcelFileDescriptor fallback failed for $imageUri: ${e.message}", e)
        }

        // Strategy 5: Legacy MediaStore bitmap helper fallback
        try {
            @Suppress("DEPRECATION")
            val legacyBmp = android.provider.MediaStore.Images.Media.getBitmap(resolver, imageUri)
            if (legacyBmp != null) {
                return@withContext downscaleIfNeeded(ensureSoftwareArgb8888(legacyBmp))
            }
        } catch (e: Exception) {
            diagErrors.add("media:${e.javaClass.simpleName}")
            Log.w(TAG, "MediaStore legacy fallback failed for $imageUri: ${e.message}", e)
        }

        val diagSuffix = buildString {
            append(" [")
            append(imageUri.scheme ?: "?")
            append("://")
            append(imageUri.authority ?: "?")
            if (diagErrors.isNotEmpty()) {
                append(" • ")
                append(diagErrors.distinct().take(4).joinToString(", "))
            }
            append("]")
        }
        throw IllegalArgumentException(
            "No se pudo abrir la imagen seleccionada. Prueba el botón 'Archivos' o toma una foto nueva.$diagSuffix"
        )
    }

    private fun copyUriToTempFile(
        context: Context,
        imageUri: Uri,
        cacheDir: java.io.File,
        diagErrors: MutableList<String>
    ): java.io.File? {
        val resolver = context.contentResolver
        val tempFile = java.io.File(cacheDir, "scan_src_${System.currentTimeMillis()}.tmp")

        // 1a. openInputStream
        try {
            val stream = resolver.openInputStream(imageUri)
            if (stream != null) {
                stream.use { input ->
                    java.io.FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                if (tempFile.exists() && tempFile.length() > 0L) {
                    return tempFile
                }
            }
        } catch (e: Exception) {
            diagErrors.add("in:${e.javaClass.simpleName}")
            Log.w(TAG, "openInputStream failed for $imageUri (${e.message})", e)
        }

        // 1b. openAssetFileDescriptor (handles assets/content providers returning AFD only)
        try {
            resolver.openAssetFileDescriptor(imageUri, "r")?.use { afd ->
                afd.createInputStream()?.use { input ->
                    java.io.FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                if (tempFile.exists() && tempFile.length() > 0L) {
                    return tempFile
                }
            }
        } catch (e: Exception) {
            diagErrors.add("afd:${e.javaClass.simpleName}")
            Log.w(TAG, "openAssetFileDescriptor failed for $imageUri (${e.message})", e)
        }

        // 1c. openTypedAssetFileDescriptor (critical for cloud/virtual Google Photos/Drive items)
        try {
            resolver.openTypedAssetFileDescriptor(imageUri, "image/*", null)?.use { afd ->
                afd.createInputStream()?.use { input ->
                    java.io.FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                if (tempFile.exists() && tempFile.length() > 0L) {
                    return tempFile
                }
            }
        } catch (e: Exception) {
            diagErrors.add("tafd:${e.javaClass.simpleName}")
            Log.w(TAG, "openTypedAssetFileDescriptor failed for $imageUri (${e.message})", e)
        }

        // 1d. openFileDescriptor with AutoCloseInputStream
        try {
            val pfd = resolver.openFileDescriptor(imageUri, "r")
            if (pfd != null) {
                ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                    java.io.FileOutputStream(tempFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
                if (tempFile.exists() && tempFile.length() > 0L) {
                    return tempFile
                }
            }
        } catch (e: Exception) {
            diagErrors.add("pfdCopy:${e.javaClass.simpleName}")
            Log.w(TAG, "openFileDescriptor copy failed for $imageUri: ${e.message}", e)
        }

        // Cleanup empty temp file
        runCatching { if (tempFile.exists()) tempFile.delete() }
        return null
    }

    private fun decodeOrientedFromFile(file: java.io.File): Bitmap {
        // API 28+ ImageDecoder handles EXIF, HEIF/HEIC, WebP, PNG, JPEG cleanly from a real File
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            try {
                val source = android.graphics.ImageDecoder.createSource(file)
                val decoded = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longest = maxOf(w, h)
                    if (longest > MAX_IMAGE_EDGE_PX) {
                        val scale = MAX_IMAGE_EDGE_PX.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(1),
                            (h * scale).toInt().coerceAtLeast(1)
                        )
                    }
                }
                return ensureSoftwareArgb8888(decoded)
            } catch (e: Exception) {
                Log.w(TAG, "ImageDecoder file decode failed, falling back to BitmapFactory: ${e.message}", e)
            }
        }

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        val rawWidth = boundsOptions.outWidth
        val rawHeight = boundsOptions.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) {
            throw IllegalArgumentException("El archivo seleccionado no contiene una imagen válida.")
        }

        var sampleSize = 1
        while (maxOf(rawWidth / sampleSize, rawHeight / sampleSize) > MAX_IMAGE_EDGE_PX * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            ?: throw IllegalArgumentException("No se pudo decodificar la imagen seleccionada.")

        val exifOrientation = try {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val rotated = applyExifTransform(decoded, exifOrientation)
        if (rotated !== decoded) {
            decoded.recycle()
        }

        return downscaleIfNeeded(rotated)
    }

    private fun ensureSoftwareArgb8888(source: Bitmap): Bitmap {
        if (source.config == Bitmap.Config.ARGB_8888) {
            return source
        }
        val converted = source.copy(Bitmap.Config.ARGB_8888, false) ?: return source
        if (converted !== source) {
            source.recycle()
        }
        return converted
    }

    private fun pruneOldTempFiles(cacheDir: java.io.File) {
        val cutoff = System.currentTimeMillis() - 30L * 60L * 1000L
        runCatching {
            cacheDir.listFiles()?.forEach { file ->
                if (file.name.startsWith("scan_src_") && file.lastModified() < cutoff) {
                    file.delete()
                }
            }
        }
    }

    private fun downscaleIfNeeded(source: Bitmap): Bitmap {
        val longest = maxOf(source.width, source.height)
        return if (longest > MAX_IMAGE_EDGE_PX) {
            val scale = MAX_IMAGE_EDGE_PX.toFloat() / longest.toFloat()
            val targetW = (source.width * scale).toInt().coerceAtLeast(1)
            val targetH = (source.height * scale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            if (scaled !== source) {
                source.recycle()
            }
            scaled
        } else {
            source
        }
    }

    private fun applyExifTransform(source: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return source
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /**
     * Analyzes [bitmap] using Firebase AI Logic (Gemini) with streaming and automatic failover,
     * returning a structured [ScannedProductionVariantResult] mapped directly onto the user's
     * active catalog of points of sale and comidas.
     */
    suspend fun scanVariantFromBitmap(
        bitmap: Bitmap,
        activePoints: List<ActiveProductionPoint>,
        orderedComidas: List<String>,
        currentPointCode: String? = null,
        onStatusUpdate: (String) -> Unit = {}
    ): ScannedProductionVariantResult = withContext(Dispatchers.IO) {
        val posContext = activePoints.joinToString("\n") { pt ->
            "- Código: ${pt.selectorCode} | Nombre: ${pt.posDisplayName} | Alias: ${pt.canonicalKey}, ${pt.tableHeaderCode}"
        }.ifBlank {
            "- COLO (Colonia)\n- CHEV (Jaco)\n- JOSU (Josue)\n- HUAR (Jacobo / Huarache)\n- PEDI (Pedidos)\n- RUTH (Ruth)"
        }

        val comidasContext = orderedComidas.joinToString(", ").ifBlank {
            ProductionPreset.DEFAULT_COMIDAS.joinToString(", ")
        }

        val currentPosHint = currentPointCode?.takeIf { it.isNotBlank() }?.let {
            "\nPunto de venta actualmente seleccionado en el formulario (solo úsalo si no aparece ninguno en la imagen): $it"
        }.orEmpty()

        val userPrompt = """
            Analiza cuidadosamente esta imagen (puede ser captura de WhatsApp/chat o foto de libreta/papel escrito a mano con tinta roja o azul, manchas, abreviaturas o notas al margen) y extrae la distribución de piezas por guiso para crear una variante de producción.

            CATÁLOGO DE PUNTOS DE VENTA DISPONIBLES:
            $posContext
            $currentPosHint

            CATÁLOGO EXACTO DE GUISOS/COMIDAS (mapea a estos nombres exactos siempre que correspondan):
            [$comidasContext]

            Instrucciones adicionales:
            1. Examina cada línea, número, abreviatura, suma, corrección o tachadura en la imagen. Ignora manchas de tinta o líneas de libreta.
            2. REVISA LOS MÁRGENES: si aparece "+ 1 de cada una", "+1 c/u", "+2 a cada uno", "x2", etc., súmalo/aplícalo a CADA guiso listado y anota el cálculo en summaryNotes.
            3. Si la imagen trae nombres de personas con las gorditas que quiere cada quien (ej. Pedro, María, Ana, etc.), extrae cada persona con sus piezas exactas en "customerOrders" y además suma los totales en "items".
            4. Si la nota trae un nombre de negocio/cliente (ej. "Ferretería La Batalla - Erica"), usa "PEDI" si existe en el catálogo y coloca ese nombre en suggestedPresentation.
            5. Si hay un total escrito, verifica la suma de tus ítems contra ese total para desambiguar dígitos manuscritos dudosos.
            6. Si aparece un guiso que NO está en el catálogo (ej. "Barbacoa", "Deshebrada" o "Chile c/ queso" cuando solo hay "Chile"), consérvalo con su nombre limpio y isNewComida=true sin sustituirlo por otro guiso.
            7. Devuelve únicamente el JSON estructurado según el esquema.
        """.trimIndent()

        val promptContent = content {
            image(bitmap)
            text(userPrompt)
        }

        onStatusUpdate("Analizando imagen y descifrando letra...")

        val rawJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStreamText(primaryModel, promptContent)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms, falling back to $FALLBACK_MODEL", e)
            onStatusUpdate("Reintentando análisis rápido...")
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStreamText(fallbackModel, promptContent)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isTransientFallbackError(e)) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model transient failure (${e.message}), falling back to $FALLBACK_MODEL", e)
                onStatusUpdate("Reintentando con motor alterno...")
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectStreamText(fallbackModel, promptContent)
                }
            } else {
                Log.e(TAG, "Non-retryable AI scan error", e)
                throw e
            }
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("La IA no devolvió datos legibles para esta imagen. Intenta con una foto más nítida.")
        }

        parseAndNormalizeResponse(
            rawJson = rawJson,
            activePoints = activePoints,
            orderedComidas = orderedComidas
        )
    }

    private suspend fun collectStreamText(
        model: GenerativeModel,
        promptContent: com.google.firebase.ai.type.Content
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(promptContent).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
            }
        }
        return sb.toString().trim()
    }

    private val transientHttpRegex = Regex("\\b(?:429|503|504)\\b")
    private val nonTransientHttpRegex = Regex("\\b(?:400|401|403)\\b")
    private val transientPhrases = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private fun isTransientFallbackError(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.ROOT)
            if ("app check" in msg || nonTransientHttpRegex.containsMatchIn(msg)) {
                return false
            }
            return transientHttpRegex.containsMatchIn(msg) ||
                transientPhrases.any { phrase -> phrase in msg }
        }
        return false
    }

    private fun parseJsonSafely(rawJson: String): JSONObject {
        val trimmed = rawJson.trim()
        return try {
            JSONObject(trimmed)
        } catch (firstErr: Exception) {
            // Defensive extraction if a fallback response includes stray preamble or markdown fences
            val startIdx = trimmed.indexOf('{')
            val endIdx = trimmed.lastIndexOf('}')
            if (startIdx >= 0 && endIdx > startIdx) {
                JSONObject(trimmed.substring(startIdx, endIdx + 1))
            } else {
                throw firstErr
            }
        }
    }

    private fun parseAndNormalizeResponse(
        rawJson: String,
        activePoints: List<ActiveProductionPoint>,
        orderedComidas: List<String>
    ): ScannedProductionVariantResult {
        val json = parseJsonSafely(rawJson)

        val rawPos = json.optString("detectedPointOfSale", "").trim()
        val resolvedPosCode = resolveSelectorCode(rawPos, activePoints)

        val rawPresentation = json.optString("suggestedPresentation", "").trim()
        val expectedTotalRaw = json.optLong("expectedTotalPieces", 0L)
        val expectedTotal = expectedTotalRaw.takeIf { it > 0L }

        val confidenceLevel = json.optString("confidenceLevel", "MEDIA")
            .trim()
            .uppercase(Locale.ROOT)
            .let { if (it in setOf("ALTA", "MEDIA", "BAJA")) it else "MEDIA" }

        val summaryNotes = json.optString("summaryNotes", "").trim()

        val warnings = mutableListOf<String>()
        val warningsArray = json.optJSONArray("warnings") ?: JSONArray()
        for (i in 0 until warningsArray.length()) {
            val w = warningsArray.optString(i, "").trim()
            if (w.isNotBlank()) warnings.add(w)
        }

        val itemsArray = json.optJSONArray("items") ?: JSONArray()
        val normalizedDistribution = linkedMapOf<String, Long>()
        val parsedItems = mutableListOf<ScannedComidaItem>()

        for (i in 0 until itemsArray.length()) {
            val obj = itemsArray.optJSONObject(i) ?: continue
            val rawName = obj.optString("comidaName", "").trim()
            val qty = obj.optLong("quantity", 0L).coerceAtLeast(0L)
            if (rawName.isBlank()) continue

            val rawSourceText = obj.optString("rawSourceText", "").trim()
            val itemConf = obj.optString("confidence", "ALTA").trim().uppercase(Locale.ROOT)
            val catalogMatch = matchComidaToCatalog(rawName, orderedComidas)
            val finalComidaName = catalogMatch ?: cleanNewComidaName(rawName)
            val isNew = catalogMatch == null

            if (qty > 0L || obj.optBoolean("isNewComida", false)) {
                normalizedDistribution[finalComidaName] = (normalizedDistribution[finalComidaName] ?: 0L) + qty
                parsedItems.add(
                    ScannedComidaItem(
                        comidaName = finalComidaName,
                        quantity = qty,
                        rawSourceText = rawSourceText,
                        confidence = itemConf,
                        isNewComida = isNew
                    )
                )
            }
        }

        val parsedCustomerOrders = mutableListOf<ParsedCustomerOrder>()
        val customerOrdersArray = json.optJSONArray("customerOrders") ?: JSONArray()
        for (i in 0 until customerOrdersArray.length()) {
            val orderObj = customerOrdersArray.optJSONObject(i) ?: continue
            val rawCustomerName = orderObj.optString("customerName", "").trim()
            if (rawCustomerName.isBlank()) continue
            val customerNote = orderObj.optString("note", "").trim()
            val cItemsArray = orderObj.optJSONArray("items") ?: JSONArray()
            val mergedOrderLines = linkedMapOf<String, Pair<Long, Boolean>>()
            for (j in 0 until cItemsArray.length()) {
                val cItemObj = cItemsArray.optJSONObject(j) ?: continue
                val rawItemName = cItemObj.optString("comidaName", "").trim()
                val qty = cItemObj.optLong("quantity", 0L).coerceAtLeast(0L)
                if (rawItemName.isBlank() || qty <= 0L) continue
                val catalogMatch = matchComidaToCatalog(rawItemName, orderedComidas)
                val finalName = catalogMatch ?: cleanNewComidaName(rawItemName)
                val isNew = catalogMatch == null
                val prev = mergedOrderLines[finalName]
                mergedOrderLines[finalName] = ((prev?.first ?: 0L) + qty) to (prev?.second ?: isNew)
            }
            if (mergedOrderLines.isNotEmpty()) {
                val cleanCustomerName = rawCustomerName.split(Regex("\\s+")).joinToString(" ") { part ->
                    part.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                    }
                }.take(48)
                parsedCustomerOrders.add(
                    ParsedCustomerOrder(
                        id = "img_order_${i}_${cleanCustomerName.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }}",
                        customerName = cleanCustomerName,
                        items = mergedOrderLines.entries.map { (name, pair) ->
                            ParsedOrderLine(
                                comidaName = name,
                                quantity = pair.first,
                                isNewComida = pair.second
                            )
                        },
                        note = customerNote
                    )
                )
            }
        }

        // If Gemini populated customerOrders with non-empty totals while items was empty, derive items from customerOrders
        if (normalizedDistribution.isEmpty() && parsedCustomerOrders.isNotEmpty()) {
            parsedCustomerOrders.forEach { order ->
                order.items.forEach { line ->
                    normalizedDistribution[line.comidaName] =
                        (normalizedDistribution[line.comidaName] ?: 0L) + line.quantity
                }
            }
            normalizedDistribution.forEach { (name, qty) ->
                val isNew = matchComidaToCatalog(name, orderedComidas) == null
                parsedItems.add(
                    ScannedComidaItem(
                        comidaName = name,
                        quantity = qty,
                        rawSourceText = "",
                        confidence = confidenceLevel,
                        isNewComida = isNew
                    )
                )
            }
        }

        // Consolidate duplicate parsedItems by comidaName so each unknown/known item appears cleanly once
        val consolidatedItems = linkedMapOf<String, ScannedComidaItem>()
        parsedItems.forEach { item ->
            val existing = consolidatedItems[item.comidaName]
            if (existing == null) {
                consolidatedItems[item.comidaName] = item
            } else {
                consolidatedItems[item.comidaName] = existing.copy(
                    quantity = existing.quantity + item.quantity,
                    isNewComida = existing.isNewComida || item.isNewComida,
                    rawSourceText = listOf(existing.rawSourceText, item.rawSourceText)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" + ")
                )
            }
        }

        val sumPieces = normalizedDistribution.values.sum()
        if (expectedTotal != null && expectedTotal > 0L && sumPieces > 0L && sumPieces != expectedTotal) {
            val diffMsg = "El total escrito en la imagen ($expectedTotal pz) difiere de la suma detectada ($sumPieces pz). Revisa las cantidades antes de guardar."
            if (warnings.none { it.contains(expectedTotal.toString()) && it.contains(sumPieces.toString()) }) {
                warnings.add(0, diffMsg)
            }
        }

        if (consolidatedItems.isEmpty()) {
            warnings.add("No se detectaron cantidades claras de guisos en la imagen. Prueba acercando más la cámara o mejorando la luz.")
        }

        return ScannedProductionVariantResult(
            detectedPointSelectorCode = resolvedPosCode,
            suggestedPresentation = rawPresentation,
            expectedTotalPieces = expectedTotal,
            distribution = normalizedDistribution,
            items = consolidatedItems.values.toList(),
            customerOrders = parsedCustomerOrders,
            confidenceLevel = confidenceLevel,
            summaryNotes = summaryNotes.ifBlank {
                if (consolidatedItems.isNotEmpty()) {
                    val customerSuffix = if (parsedCustomerOrders.isNotEmpty()) {
                        " (${parsedCustomerOrders.size} personas)"
                    } else {
                        ""
                    }
                    "Se detectaron ${consolidatedItems.size} guisos con un total de $sumPieces pz$customerSuffix."
                } else {
                    "No se encontraron guisos legibles en la imagen."
                }
            },
            warnings = warnings
        )
    }

    /**
     * Applies user-chosen resolutions for unknown/unregistered comidas (e.g. "Barbacoa" -> "Requesón",
     * add as new, or omit) consistently across BOTH the variant distribution AND every per-person
     * customer order, merging quantities cleanly when mapped onto an existing catalog comida.
     */
    fun applyComidaResolutions(
        rawResult: ScannedProductionVariantResult,
        resolutions: Map<String, UnknownComidaResolution>,
        orderedComidas: List<String>
    ): ResolvedProductionScanResult {
        val unknownItems = rawResult.items.filter { it.isNewComida && it.quantity > 0L }
        val pendingNames = mutableListOf<String>()
        val appliedReplacements = mutableListOf<Pair<String, String>>()

        unknownItems.forEach { item ->
            when (val res = resolutions[item.comidaName] ?: UnknownComidaResolution.Pending) {
                is UnknownComidaResolution.Pending -> pendingNames.add(item.comidaName)
                is UnknownComidaResolution.MapToExisting -> {
                    appliedReplacements.add(item.comidaName to res.targetComida)
                }
                is UnknownComidaResolution.AddAsNew,
                is UnknownComidaResolution.Omit -> Unit
            }
        }

        fun resolveNameAndFlag(originalName: String, isNew: Boolean): Pair<String, Boolean>? {
            if (!isNew) return originalName to false
            return when (val res = resolutions[originalName] ?: UnknownComidaResolution.Pending) {
                is UnknownComidaResolution.Pending,
                is UnknownComidaResolution.Omit -> null
                is UnknownComidaResolution.AddAsNew -> originalName to true
                is UnknownComidaResolution.MapToExisting -> res.targetComida to false
            }
        }

        // 1. Rebuild distribution & summary items in catalog order + explicitly added new comidas
        val mergedDistribution = linkedMapOf<String, Long>()
        val mergedItemsMap = linkedMapOf<String, ScannedComidaItem>()
        rawResult.items.forEach { item ->
            if (item.quantity <= 0L) return@forEach
            val resolved = resolveNameAndFlag(item.comidaName, item.isNewComida) ?: return@forEach
            val (targetName, targetIsNew) = resolved
            mergedDistribution[targetName] = (mergedDistribution[targetName] ?: 0L) + item.quantity
            val prev = mergedItemsMap[targetName]
            if (prev == null) {
                mergedItemsMap[targetName] = item.copy(
                    comidaName = targetName,
                    isNewComida = targetIsNew
                )
            } else {
                mergedItemsMap[targetName] = prev.copy(
                    quantity = prev.quantity + item.quantity,
                    isNewComida = prev.isNewComida && targetIsNew
                )
            }
        }

        // Order distribution respecting catalog order first, then any newly approved comidas
        val orderedDist = linkedMapOf<String, Long>()
        orderedComidas.forEach { catalogComida ->
            val v = mergedDistribution[catalogComida]
            if (v != null && v > 0L) orderedDist[catalogComida] = v
        }
        mergedDistribution.forEach { (k, v) ->
            if (v > 0L && !orderedDist.containsKey(k)) {
                orderedDist[k] = v
            }
        }

        val orderedItems = orderedDist.keys.mapNotNull { key -> mergedItemsMap[key] }

        // 2. Rebuild customerOrders applying the exact same replacements and merging duplicate lines per person
        val resolvedOrders = rawResult.customerOrders.mapNotNull { order ->
            val perCustomerMerged = linkedMapOf<String, Pair<Long, Boolean>>()
            order.items.forEach { line ->
                if (line.quantity <= 0L) return@forEach
                val resolved = resolveNameAndFlag(line.comidaName, line.isNewComida) ?: return@forEach
                val (targetName, targetIsNew) = resolved
                val prev = perCustomerMerged[targetName]
                perCustomerMerged[targetName] =
                    ((prev?.first ?: 0L) + line.quantity) to ((prev?.second ?: targetIsNew) && targetIsNew)
            }
            if (perCustomerMerged.isEmpty()) {
                null
            } else {
                // Sort customer's lines respecting catalog order first
                val orderedLines = mutableListOf<ParsedOrderLine>()
                orderedComidas.forEach { c ->
                    val entry = perCustomerMerged[c]
                    if (entry != null && entry.first > 0L) {
                        orderedLines.add(ParsedOrderLine(comidaName = c, quantity = entry.first, isNewComida = false))
                    }
                }
                perCustomerMerged.forEach { (name, pair) ->
                    if (pair.first > 0L && orderedLines.none { it.comidaName == name }) {
                        orderedLines.add(ParsedOrderLine(comidaName = name, quantity = pair.first, isNewComida = pair.second))
                    }
                }
                order.copy(items = orderedLines)
            }
        }

        val resolvedResult = rawResult.copy(
            distribution = orderedDist,
            items = orderedItems,
            customerOrders = resolvedOrders
        )

        return ResolvedProductionScanResult(
            resolvedResult = resolvedResult,
            unknownItems = unknownItems,
            pendingUnknownNames = pendingNames,
            appliedReplacements = appliedReplacements
        )
    }

    private fun resolveSelectorCode(
        rawPos: String,
        activePoints: List<ActiveProductionPoint>
    ): String? {
        if (rawPos.isBlank()) return null
        val cKey = ProductionPreset.canonicalPosKey(rawPos)
        val exactActive = activePoints.firstOrNull {
            it.canonicalKey == cKey ||
                it.selectorCode.equals(rawPos, ignoreCase = true) ||
                it.posDisplayName.equals(rawPos, ignoreCase = true) ||
                it.tableHeaderCode.equals(rawPos, ignoreCase = true)
        }
        if (exactActive != null) return exactActive.selectorCode

        // Check normalized partial containment for user-defined points of sale
        val normRaw = normalizeToken(rawPos)
        val fuzzyActive = activePoints.firstOrNull { pt ->
            val normDisplay = normalizeToken(pt.posDisplayName)
            val normSelector = normalizeToken(pt.selectorCode)
            normRaw.length >= 3 && (normDisplay.contains(normRaw) || normRaw.contains(normDisplay) || normSelector == normRaw)
        }
        return fuzzyActive?.selectorCode ?: ProductionPreset.selectorCodeForPoint(rawPos)
    }

    private fun matchComidaToCatalog(rawName: String, orderedComidas: List<String>): String? {
        val normInput = normalizeToken(rawName)
        if (normInput.isBlank()) return null

        // 1. Exact accent-insensitive match
        orderedComidas.firstOrNull { normalizeToken(it) == normInput }?.let { return it }

        // 2. Common phonetic/orthographic Spanish variations (e.g. Chorizo <-> Choriso, Frijol <-> Frijoles, Mixta <-> Mixtas)
        val canonicalAliases = mapOf(
            "chorizo" to "choriso",
            "chori" to "choriso",
            "frijol" to "frijoles",
            "frisol" to "frijoles",
            "frisoles" to "frijoles",
            "frijoles con queso" to "frijoles",
            "raja" to "rajas",
            "rajas con queso" to "rajas",
            "mixta" to "mixtas",
            "combinada" to "mixtas",
            "combinadas" to "mixtas",
            "chicharron" to "prensado",
            "chicharron prensado" to "prensado",
            "chicharron de pella" to "pella",
            "requeson" to "requeson",
            "chorizo con queso" to "choriqueso",
            "chori queso" to "choriqueso",
            "chorizo queso" to "choriqueso",
            "chorizo con chile" to "chorichile",
            "chori chile" to "chorichile",
            "chorizo chile" to "chorichile",
            "chile rojo" to "chile",
            "chile verde" to "chile",
            "chile con queso" to "chile c queso",
            "chile c queso" to "chile c queso",
            "chile y queso" to "chile c queso",
            "asadero" to "queso"
        )
        val mappedAlias = canonicalAliases[normInput]
        if (mappedAlias != null) {
            orderedComidas.firstOrNull { normalizeToken(it) == mappedAlias }?.let { return it }
        }

        // 3. Singular/plural 's' tolerance
        val singular = normInput.removeSuffix("s")
        orderedComidas.firstOrNull {
            val target = normalizeToken(it)
            target.removeSuffix("s") == singular && singular.length >= 4
        }?.let { return it }

        return null
    }

    private fun cleanNewComidaName(rawName: String): String {
        val cleaned = rawName.trim().replace("|", "").replace(":", "")
        return cleaned.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }.take(40)
    }

    private fun normalizeToken(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun formatUserFriendlyError(error: Throwable): String {
        val rawMsg = error.message.orEmpty()
        Log.e(TAG, "Production variant image scan failed: $rawMsg", error)
        return when {
            error is IllegalArgumentException -> rawMsg
            error is TimeoutCancellationException ->
                "El análisis tardó demasiado. Verifica tu conexión a internet e intenta de nuevo."
            error is QuotaExceededException || rawMsg.contains("429") ->
                "El servicio de IA está ocupado en este momento. Espera unos segundos y vuelve a intentar."
            rawMsg.contains("403") || rawMsg.contains("App Check", ignoreCase = true) -> {
                val compact = rawMsg.replace(Regex("\\s+"), " ").take(180)
                "No se pudo verificar el acceso al servicio de IA (App Check • $activeAppCheckDiagnosticMode). Detalle: $compact"
            }
            rawMsg.contains("Unable to resolve host", ignoreCase = true) ||
                rawMsg.contains("network", ignoreCase = true) ||
                rawMsg.contains("offline", ignoreCase = true) ->
                "Se requiere conexión a internet para analizar la imagen con IA."
            rawMsg.isNotBlank() ->
                "No se pudo analizar la imagen: $rawMsg"
            else ->
                "Ocurrió un error al analizar la imagen. Intenta de nuevo."
        }
    }
}
