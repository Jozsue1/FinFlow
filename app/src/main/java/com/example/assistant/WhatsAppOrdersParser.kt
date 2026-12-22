package com.example.assistant

import android.util.Log
import com.example.data.model.ProductionPreset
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

data class ParsedOrderLine(
    val comidaName: String,
    val quantity: Long,
    val isNewComida: Boolean = false
)

data class ParsedCustomerOrder(
    val id: String,
    val customerName: String,
    val items: List<ParsedOrderLine>,
    val note: String = ""
) {
    val totalPieces: Long
        get() = items.sumOf { it.quantity }
}

data class ParsedWhatsAppOrdersBatch(
    val orders: List<ParsedCustomerOrder>,
    val totalsByComida: Map<String, Long>,
    val totalPieces: Long,
    val summaryNotes: String,
    val warnings: List<String>,
    val rawSourceText: String
)

sealed interface WhatsAppOrdersParseState {
    data object Idle : WhatsAppOrdersParseState
    data class Parsing(val statusMessage: String) : WhatsAppOrdersParseState
    data class Success(val batch: ParsedWhatsAppOrdersBatch) : WhatsAppOrdersParseState
    data class Error(val message: String) : WhatsAppOrdersParseState
}

/**
 * Parses copied WhatsApp text messages containing one or many customer orders (for example:
 * "pedro 2 queso 4 prensado, maria 4 queso ana 4 prensado y 3 queso") into structured per-customer
 * orders plus exact summed totals per comida for the Production tables.
 */
object WhatsAppOrdersParser {

    private const val TAG = "WaOrdersParser"
    private const val PRIMARY_MODEL = "gemini-4-hydrogen"
    private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L
    private const val MAX_OUTPUT_TOKENS = 8192

    private val systemPromptText = """
        Eres un experto de precisión en lectura de mensajes de WhatsApp de pedidos para un negocio mexicano de gorditas y guisos.
        El usuario pegará un texto copiado de WhatsApp con uno o varios clientes y sus pedidos (a veces sin comas, con saltos de línea, abreviaturas, errores ortográficos, fechas/horas de chat o correcciones).

        Ejemplo típico de entrada:
        "pedro 2 queso 4 prensado, maria 4 queso ana 4 prensado y 3 queso"
        Salida esperada:
        - Pedro: Queso 2, Prensado 4
        - María: Queso 4
        - Ana: Prensado 4, Queso 3

        REGLAS ESTRICTAS:
        1. Separa correctamente cada cliente y sus piezas aunque no haya comas o puntos entre ellos (detecta cuándo empieza un nombre de persona o negocio nuevo).
        2. Ignora completamente encabezados/ruido de WhatsApp: marcas de hora "[10:22 a. m., 21/12/2026] Juan:", "reenviado", saludos ("buenos días", "hola", "por favor", "gracias"), emojis o números de teléfono.
        3. Si el MISMO cliente aparece dos veces (ej. añade más piezas más abajo), unifica o suma sus cantidades en un solo cliente.
        4. Si un mensaje corrige explícitamente un pedido anterior ("perdón, Pedro mejor 5 de queso en vez de 2"), usa SOLO la cantidad final corregida y anótalo en summaryNotes.
        5. Si aparece un modificador global en un cliente o al final ("+1 de cada una", "+1 c/u", "doble", "x2"), aplícalo matemáticamente a cada guiso correspondiente.
        6. Interpreta correctamente abreviaturas mexicanas:
           * "Rajas": raj, rj, rjs, r, raja, r c/q, rajas con queso
           * "Chile": ch, chi, chil, chile rojo, chile verde (SOLO si no lleva queso)
           * "Chile c/ queso": chile c/ queso, chile con queso, chile y queso, ch c/q, ch/q
           * "Frijoles": frij, fr, fj, f, frijol, frj, frisoles
           * "Queso": q, qso, que, qs, ques, as, asadero
           * "Requesón": req, rq, requ, reque, rqsn, requeson
           * "Mixtas": mix, mx, mxt, m, mixta, combinadas, comb
           * "Prensado": pren, pr, pre, prns, chich, chicharron, chicharrón, prens
           * "Pella": pel, pella, pl, p.lla, chich pella
           * "Choriso": chor, cho, chz, chorizo, chori (respeta ortografía del catálogo)
           * "Choriqueso": chq, chorq, choriq, cho/q, chorizo c/q, chorizo con queso, chori queso
           * "Chorichile": chch, chorch, chorich, ch/ch, cho/ch, chorizo c/ch, chorizo con chile, chori chile
        7. Mapea cada guiso al nombre EXACTO del catálogo provisto por el usuario cuando corresponda. Si es un guiso nuevo o compuesto que no existe en el catálogo (ej. "Chile c/ queso"), déjalo limpio y capitalizado con isNewComida=true.
        8. Limpia y capitaliza los nombres de clientes (ej. "pedro" -> "Pedro", "maria" -> "María", "ferreteria la batalla" -> "Ferretería La Batalla"). Si el pedido no menciona ningún nombre de cliente, usa "Cliente 1", "Cliente 2", etc.
        9. Cantidad siempre entera positiva (> 0). Responde SIEMPRE estrictamente en el JSON definido por el esquema.
    """.trimIndent()

    private val responseSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "orders" to Schema.array(
                    description = "Lista de pedidos agrupados por cliente.",
                    items = Schema.obj(
                        properties = mapOf(
                            "customerName" to Schema.string(
                                description = "Nombre limpio y capitalizado del cliente o negocio (ej. 'Pedro', 'María', 'Ferretería La Batalla')."
                            ),
                            "items" to Schema.array(
                                description = "Lista de guisos y cantidades pedidas por este cliente.",
                                items = Schema.obj(
                                    properties = mapOf(
                                        "comidaName" to Schema.string(
                                            description = "Nombre exacto del guiso del catálogo del usuario, o nombre limpio capitalizado si es nuevo."
                                        ),
                                        "quantity" to Schema.integer(
                                            description = "Cantidad entera positiva de piezas."
                                        ),
                                        "isNewComida" to Schema.boolean(
                                            description = "true solo si el guiso no existe en el catálogo provisto."
                                        )
                                    )
                                )
                            ),
                            "note" to Schema.string(
                                description = "Nota breve opcional del pedido (ej. 'para las 10 am', 'sin picante') o cadena vacía."
                            )
                        )
                    )
                ),
                "summaryNotes" to Schema.string(
                    description = "Resumen corto en español de lo que se interpretó (abreviaturas, correcciones o clientes unidos)."
                ),
                "warnings" to Schema.array(
                    description = "Advertencias cortas si algún fragmento del mensaje resultó ambiguo.",
                    items = Schema.string()
                )
            )
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = generationConfig {
                temperature = 0.05f
                maxOutputTokens = MAX_OUTPUT_TOKENS
                responseMimeType = "application/json"
                responseSchema = this@WhatsAppOrdersParser.responseSchema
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
                temperature = 0.05f
                maxOutputTokens = MAX_OUTPUT_TOKENS
                responseMimeType = "application/json"
                responseSchema = this@WhatsAppOrdersParser.responseSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )
    }

    suspend fun parseOrdersMessage(
        rawMessage: String,
        orderedComidas: List<String>,
        onStatusUpdate: (String) -> Unit = {}
    ): ParsedWhatsAppOrdersBatch = withContext(Dispatchers.IO) {
        val cleanedInput = rawMessage.trim()
        if (cleanedInput.isBlank()) {
            throw IllegalArgumentException("Pega primero el mensaje de WhatsApp con los pedidos.")
        }

        val comidasContext = orderedComidas.joinToString(", ").ifBlank {
            ProductionPreset.DEFAULT_COMIDAS.joinToString(", ")
        }

        val userPrompt = """
            Extrae y ordena todos los pedidos de clientes de este mensaje de WhatsApp.

            CATÁLOGO EXACTO DE GUISOS/COMIDAS:
            [$comidasContext]

            MENSAJE DE WHATSAPP:
            \"\"\"
            $cleanedInput
            \"\"\"

            Devuelve exclusivamente el JSON estructurado con cada cliente y sus guisos exactos.
        """.trimIndent()

        onStatusUpdate("Ordenando clientes y sumando guisos...")

        val rawJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStreamText(primaryModel, userPrompt)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary orders parser timed out after ${PRIMARY_TIMEOUT_MS}ms, falling back", e)
            onStatusUpdate("Reintentando lectura rápida...")
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStreamText(fallbackModel, userPrompt)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isTransientFallbackError(e)) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary orders parser transient error (${e.message}), falling back", e)
                onStatusUpdate("Reintentando con motor alterno...")
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectStreamText(fallbackModel, userPrompt)
                }
            } else {
                Log.e(TAG, "Non-retryable WhatsApp orders parse error", e)
                throw e
            }
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("La IA no devolvió pedidos legibles. Revisa el texto e intenta de nuevo.")
        }

        normalizeAndReconcile(
            rawJson = rawJson,
            orderedComidas = orderedComidas,
            rawSourceText = cleanedInput
        )
    }

    /**
     * Deterministic, offline local parser for standard WhatsApp order messages such as:
     * "pedro 2 queso 4 prensado, maria 4 queso ana 4 prensado y 3 queso"
     *
     * Clearly labeled as non-AI local parsing ("sin IA") so users always know whether AI or
     * direct format parsing produced the result.
     */
    fun parseOrdersDirect(
        rawMessage: String,
        orderedComidas: List<String>
    ): ParsedWhatsAppOrdersBatch {
        val cleanedInput = rawMessage.trim()
        if (cleanedInput.isBlank()) {
            throw IllegalArgumentException("Pega primero el mensaje de WhatsApp con los pedidos.")
        }

        val catalog = orderedComidas.ifEmpty { ProductionPreset.DEFAULT_COMIDAS }
        val waHeaderRegex = Regex("""^\[\d{1,2}:\d{2}(?:\s*[ap]\.?\s*m\.?)?,?\s*[^\]]*]\s*[^:]+:\s*""", RegexOption.IGNORE_CASE)
        val waDashHeaderRegex = Regex("""^\d{1,2}/\d{1,2}/\d{2,4},?\s*\d{1,2}:\d{2}(?:\s*[ap]\.?\s*m\.?)?\s*[-–]\s*[^:]+:\s*""", RegexOption.IGNORE_CASE)
        val eachModifierRegex = Regex("""(?:\+|mas|más|y)?\s*(\d+)\s*(?:mas|más)?\s*(?:de\s+cada\s+un[ao]|c\s*/\s*u|por\s+cada\s+un[ao])""", RegexOption.IGNORE_CASE)

        val preCleanedLines = cleanedInput
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split('\n')
            .map { line ->
                line.trim()
                    .replace(waHeaderRegex, "")
                    .replace(waDashHeaderRegex, "")
                    .trim()
            }
            .filter { it.isNotBlank() }

        var globalAddEach = 0L
        val linesWithoutGlobalModifiers = preCleanedLines.mapNotNull { line ->
            val modMatch = eachModifierRegex.find(line)
            if (modMatch != null) {
                val addVal = modMatch.groupValues[1].toLongOrNull() ?: 0L
                val stripped = line.replace(eachModifierRegex, " ").trim()
                if (stripped.isBlank() || stripped.length <= 2) {
                    globalAddEach += addVal
                    null
                } else {
                    globalAddEach += addVal
                    stripped
                }
            } else {
                line
            }
        }

        val mergedByKey = linkedMapOf<String, MutableCustomerAccumulator>()
        var anonymousCounter = 0

        val noiseWords = setOf(
            "y", "e", "de", "del", "con", "para", "por", "favor", "porfavor", "porfa",
            "hola", "buenos", "buenas", "dias", "tardes", "noches", "gracias", "listo",
            "reenviado", "pedido", "pedidos", "pz", "pza", "pzas", "pieza", "piezas",
            "gordita", "gorditas", "me", "pones", "mandas", "manda", "quiero",
            "apunta", "anota", "son", "serian", "otro", "otra", "mas"
        )

        val numberWords = mapOf(
            "un" to 1L,
            "una" to 1L,
            "uno" to 1L,
            "dos" to 2L,
            "tres" to 3L,
            "cuatro" to 4L,
            "cinco" to 5L,
            "seis" to 6L,
            "siete" to 7L,
            "ocho" to 8L,
            "nueve" to 9L,
            "diez" to 10L
        )

        val guisoAliases = buildDirectGuisoAliasMap(catalog)
        val maxAliasWords = guisoAliases.keys.maxOfOrNull { it.split(" ").size } ?: 3

        fun matchGuisoAt(tokens: List<String>, startIdx: Int): Pair<String, Int>? {
            val maxLen = minOf(maxAliasWords, tokens.size - startIdx)
            for (len in maxLen downTo 1) {
                val phrase = tokens.subList(startIdx, startIdx + len).joinToString(" ")
                val hit = guisoAliases[phrase]
                if (hit != null) {
                    return hit to len
                }
            }
            return null
        }

        fun getOrCreateCustomer(rawName: String): MutableCustomerAccumulator {
            val cleaned = cleanCustomerName(rawName).ifBlank {
                anonymousCounter += 1
                "Cliente $anonymousCounter"
            }
            val key = normalizeToken(cleaned).ifBlank {
                anonymousCounter += 1
                "cliente_$anonymousCounter"
            }
            return mergedByKey.getOrPut(key) {
                MutableCustomerAccumulator(
                    id = "wa_local_${key.replace(" ", "_")}_${mergedByKey.size}",
                    displayName = cleaned
                )
            }
        }

        val segmentTextList = linesWithoutGlobalModifiers.flatMap { line ->
            line.split(Regex("[,;]+")).map { it.trim() }.filter { it.isNotBlank() }
        }

        var activeCustomer: MutableCustomerAccumulator? = null
        // IMPORTANT: Keep pendingNameTokens across comma/newline segments so formats like
        // "Juan , 1 prensado" or "Karen , 2 de chile con queso" properly switch customers!
        val pendingNameTokens = mutableListOf<String>()

        fun flushPendingNameIfPresent() {
            if (pendingNameTokens.isNotEmpty()) {
                val cleanedName = pendingNameTokens
                    .filterNot { it in noiseWords || it in numberWords }
                    .joinToString(" ")
                if (cleanedName.isNotBlank()) {
                    activeCustomer = getOrCreateCustomer(cleanedName)
                }
                pendingNameTokens.clear()
            }
        }

        segmentTextList.forEach { segment ->
            val normalizedSeg = segment
                .replace("+", " ")
                .replace(Regex("""(\d+)\s*([a-zA-ZáéíóúÁÉÍÓÚñÑ])"""), "$1 $2")
                .replace(Regex("""([a-zA-ZáéíóúÁÉÍÓÚñÑ])\s*(\d+)"""), "$1 $2")
                .replace(Regex("""c\s*/\s*q""", RegexOption.IGNORE_CASE), "c queso")
                .replace(Regex("""ch\s*/\s*q""", RegexOption.IGNORE_CASE), "ch queso")
                .replace(Regex("""ch\s*/\s*ch""", RegexOption.IGNORE_CASE), "ch chile")
                .replace(Regex("""[:\-–•]+"""), " ")

            val tokens = normalizedSeg
                .split(Regex("\\s+"))
                .map { normalizeToken(it) }
                .filter { it.isNotBlank() }

            if (tokens.isEmpty()) return@forEach

            var i = 0
            while (i < tokens.size) {
                val tok = tokens[i]
                val explicitNum = tok.toLongOrNull()
                val wordNum = if (explicitNum == null) numberWords[tok] else null

                // Only treat a number word ("una", "dos", etc.) as a quantity if followed by a guiso (or connector + guiso)
                val effectiveNum: Long? = when {
                    explicitNum != null && explicitNum > 0L -> explicitNum
                    wordNum != null -> {
                        var probe = i + 1
                        while (probe < tokens.size && tokens[probe] in setOf("de", "del", "con", "pz", "pza", "pzas", "pieza", "piezas")) {
                            probe++
                        }
                        if (probe < tokens.size && matchGuisoAt(tokens, probe) != null) wordNum else null
                    }
                    else -> null
                }

                if (effectiveNum != null) {
                    flushPendingNameIfPresent()

                    var lookIdx = i + 1
                    while (lookIdx < tokens.size && tokens[lookIdx] in setOf("de", "del", "con", "pz", "pza", "pzas", "pieza", "piezas")) {
                        lookIdx++
                    }
                    val match = if (lookIdx < tokens.size) matchGuisoAt(tokens, lookIdx) else null
                    if (match != null) {
                        val (comidaName, consumed) = match
                        val customer = activeCustomer ?: getOrCreateCustomer("").also { activeCustomer = it }
                        customer.quantities[comidaName] = (customer.quantities[comidaName] ?: 0L) + effectiveNum
                        i = lookIdx + consumed
                        continue
                    } else if (lookIdx < tokens.size && tokens[lookIdx].toLongOrNull() == null) {
                        val unknownToken = tokens[lookIdx]
                        if (unknownToken !in noiseWords && unknownToken !in numberWords && unknownToken.length >= 3) {
                            val customer = activeCustomer ?: getOrCreateCustomer("").also { activeCustomer = it }
                            val cleanNew = cleanNewComidaName(unknownToken)
                            customer.quantities[cleanNew] = (customer.quantities[cleanNew] ?: 0L) + effectiveNum
                            customer.newComidas.add(cleanNew)
                            i = lookIdx + 1
                            continue
                        }
                    }
                    i++
                    continue
                }

                if (tok in noiseWords) {
                    i++
                    continue
                }

                // Check for "guiso qty" pattern (e.g. "queso 2") when no pending customer name words exist
                val guisoMatch = matchGuisoAt(tokens, i)
                if (guisoMatch != null && pendingNameTokens.isEmpty()) {
                    val (comidaName, consumed) = guisoMatch
                    var afterIdx = i + consumed
                    while (afterIdx < tokens.size && tokens[afterIdx] in setOf("de", "pz", "pza", "pzas")) {
                        afterIdx++
                    }
                    val trailingQty = tokens.getOrNull(afterIdx)?.toLongOrNull()
                    if (trailingQty != null && trailingQty > 0L) {
                        val customer = activeCustomer ?: getOrCreateCustomer("").also { activeCustomer = it }
                        customer.quantities[comidaName] = (customer.quantities[comidaName] ?: 0L) + trailingQty
                        i = afterIdx + 1
                        continue
                    }
                }

                pendingNameTokens.add(tok)
                i++
            }
        }

        // Apply global "+N de cada una" if present
        if (globalAddEach > 0L) {
            mergedByKey.values.forEach { acc ->
                acc.quantities.keys.toList().forEach { key ->
                    val currentQty = acc.quantities[key] ?: 0L
                    if (currentQty > 0L) {
                        acc.quantities[key] = currentQty + globalAddEach
                    }
                }
            }
        }

        val finalOrders = mergedByKey.values.mapNotNull { acc ->
            val items = acc.quantities.entries
                .filter { it.value > 0L }
                .sortedWith(
                    compareBy<Map.Entry<String, Long>> { entry ->
                        val idx = catalog.indexOfFirst { it.equals(entry.key, ignoreCase = true) }
                        if (idx >= 0) idx else Int.MAX_VALUE
                    }.thenBy { it.key.lowercase(Locale.getDefault()) }
                )
                .map { (name, qty) ->
                    ParsedOrderLine(
                        comidaName = name,
                        quantity = qty,
                        isNewComida = name in acc.newComidas
                    )
                }
            if (items.isEmpty()) {
                null
            } else {
                ParsedCustomerOrder(
                    id = acc.id,
                    customerName = acc.displayName,
                    items = items
                )
            }
        }

        val warnings = mutableListOf<String>()
        if (finalOrders.isEmpty()) {
            warnings.add("No se detectaron pares cantidad + guiso. Ejemplo válido: pedro 2 queso 4 prensado, maria 3 frijoles.")
        }

        val summary = if (finalOrders.isNotEmpty()) {
            buildString {
                append("${finalOrders.size} clientes • ${finalOrders.sumOf { it.totalPieces }} piezas")
                if (globalAddEach > 0L) append(" (incluye +$globalAddEach de cada una)")
            }
        } else {
            "Sin pedidos válidos detectados."
        }

        return recalculateBatch(
            orders = finalOrders,
            orderedComidas = catalog,
            summaryNotes = summary,
            warnings = warnings,
            rawSourceText = cleanedInput
        )
    }

    private fun buildDirectGuisoAliasMap(catalog: List<String>): Map<String, String> {
        val map = linkedMapOf<String, String>()
        // Exact catalog entries first
        catalog.forEach { entry ->
            val norm = normalizeToken(entry)
            if (norm.isNotBlank()) {
                map[norm] = entry
                if (norm.endsWith("s") && norm.length >= 5) {
                    map.putIfAbsent(norm.removeSuffix("s"), entry)
                }
            }
        }

        fun resolveCatalogOrClean(targetNorm: String, fallbackLabel: String): String {
            return catalog.firstOrNull { normalizeToken(it) == targetNorm } ?: fallbackLabel
        }

        val aliasGroups = listOf(
            listOf("rajas", "raja", "raj", "rj", "rjs", "rajas con queso", "r c queso") to resolveCatalogOrClean("rajas", "Rajas"),
            listOf("chile c queso", "chile con queso", "chile y queso", "ch c queso", "ch queso", "chile q") to resolveCatalogOrClean("chile c queso", "Chile c/ queso"),
            listOf("chile", "ch", "chi", "chil", "chile rojo", "chile verde") to resolveCatalogOrClean("chile", "Chile"),
            listOf("frijoles", "frijol", "frij", "frj", "fr", "fj", "frisol", "frisoles", "frijoles con queso") to resolveCatalogOrClean("frijoles", "Frijoles"),
            listOf("queso", "qso", "que", "qs", "ques", "q", "asadero") to resolveCatalogOrClean("queso", "Queso"),
            listOf("requeson", "req", "rq", "requ", "reque", "rqsn") to resolveCatalogOrClean("requeson", "Requesón"),
            listOf("mixtas", "mixta", "mix", "mx", "mxt", "combinada", "combinadas", "comb") to resolveCatalogOrClean("mixtas", "Mixtas"),
            listOf("prensado", "prens", "pren", "pre", "prns", "pr", "chich", "chicharron", "chicharron prensado") to resolveCatalogOrClean("prensado", "Prensado"),
            listOf("pella", "pel", "pl", "chich pella", "chicharron de pella") to resolveCatalogOrClean("pella", "Pella"),
            listOf("choriqueso", "chq", "chorq", "choriq", "cho q", "chorizo con queso", "chori queso", "chorizo queso") to resolveCatalogOrClean("choriqueso", "Choriqueso"),
            listOf("chorichile", "chch", "chorch", "chorich", "cho ch", "ch chile", "chorizo con chile", "chori chile", "chorizo chile") to resolveCatalogOrClean("chorichile", "Chorichile"),
            listOf("choriso", "chorizo", "chor", "cho", "chz", "chori") to resolveCatalogOrClean("choriso", "Choriso")
        )

        aliasGroups.forEach { (aliases, targetName) ->
            aliases.forEach { alias ->
                map.putIfAbsent(normalizeToken(alias), targetName)
            }
        }
        return map
    }

    /**
     * Recomputes exact per-comida totals and grand total directly from [orders] so UI edits,
     * removals, and the generated image ALWAYS match mathematically.
     */
    fun recalculateBatch(
        orders: List<ParsedCustomerOrder>,
        orderedComidas: List<String>,
        summaryNotes: String,
        warnings: List<String>,
        rawSourceText: String
    ): ParsedWhatsAppOrdersBatch {
        val rawTotals = linkedMapOf<String, Long>()
        orders.forEach { order ->
            order.items.forEach { item ->
                if (item.quantity > 0L) {
                    rawTotals[item.comidaName] = (rawTotals[item.comidaName] ?: 0L) + item.quantity
                }
            }
        }

        // Keep standard catalog order first, then any custom guisos alphabetically
        val orderedTotals = linkedMapOf<String, Long>()
        orderedComidas.forEach { comida ->
            val qty = rawTotals[comida] ?: 0L
            if (qty > 0L) orderedTotals[comida] = qty
        }
        rawTotals.entries
            .filter { !orderedTotals.containsKey(it.key) && it.value > 0L }
            .sortedBy { it.key.lowercase(Locale.getDefault()) }
            .forEach { (k, v) -> orderedTotals[k] = v }

        return ParsedWhatsAppOrdersBatch(
            orders = orders,
            totalsByComida = orderedTotals,
            totalPieces = orderedTotals.values.sum(),
            summaryNotes = summaryNotes,
            warnings = warnings,
            rawSourceText = rawSourceText
        )
    }

    private fun normalizeAndReconcile(
        rawJson: String,
        orderedComidas: List<String>,
        rawSourceText: String
    ): ParsedWhatsAppOrdersBatch {
        val json = parseJsonSafely(rawJson)
        val ordersArray = json.optJSONArray("orders") ?: JSONArray()
        val summaryNotes = json.optString("summaryNotes", "").trim()

        val warnings = mutableListOf<String>()
        val warningsArray = json.optJSONArray("warnings") ?: JSONArray()
        for (i in 0 until warningsArray.length()) {
            val w = warningsArray.optString(i, "").trim()
            if (w.isNotBlank()) warnings.add(w)
        }

        // Merge duplicate customers case-insensitively while preserving order received
        val mergedByKey = linkedMapOf<String, MutableCustomerAccumulator>()

        for (i in 0 until ordersArray.length()) {
            val obj = ordersArray.optJSONObject(i) ?: continue
            val rawName = obj.optString("customerName", "").trim().ifBlank { "Cliente ${i + 1}" }
            val cleanName = cleanCustomerName(rawName)
            val normKey = normalizeToken(cleanName).ifBlank { "cliente_${i + 1}" }
            val note = obj.optString("note", "").trim()

            val acc = mergedByKey.getOrPut(normKey) {
                MutableCustomerAccumulator(
                    id = "wa_ord_${normKey.replace(" ", "_")}_$i",
                    displayName = cleanName
                )
            }
            if (note.isNotBlank()) {
                acc.notes.add(note)
            }

            val itemsArray = obj.optJSONArray("items") ?: JSONArray()
            for (j in 0 until itemsArray.length()) {
                val itemObj = itemsArray.optJSONObject(j) ?: continue
                val rawComida = itemObj.optString("comidaName", "").trim()
                val qty = itemObj.optLong("quantity", 0L).coerceAtLeast(0L)
                if (rawComida.isBlank() || qty <= 0L) continue

                val matched = matchComidaToCatalog(rawComida, orderedComidas)
                val finalComida = matched ?: cleanNewComidaName(rawComida)
                val isNew = matched == null

                acc.quantities[finalComida] = (acc.quantities[finalComida] ?: 0L) + qty
                if (isNew) acc.newComidas.add(finalComida)
            }
        }

        val finalOrders = mergedByKey.values.mapNotNull { acc ->
            val items = acc.quantities.entries
                .filter { it.value > 0L }
                .sortedWith(
                    compareBy<Map.Entry<String, Long>> { entry ->
                        val idx = orderedComidas.indexOfFirst { it.equals(entry.key, ignoreCase = true) }
                        if (idx >= 0) idx else Int.MAX_VALUE
                    }.thenBy { it.key.lowercase(Locale.getDefault()) }
                )
                .map { (name, qty) ->
                    ParsedOrderLine(
                        comidaName = name,
                        quantity = qty,
                        isNewComida = name in acc.newComidas
                    )
                }
            if (items.isEmpty()) {
                null
            } else {
                ParsedCustomerOrder(
                    id = acc.id,
                    customerName = acc.displayName,
                    items = items,
                    note = acc.notes.distinct().joinToString(" • ")
                )
            }
        }

        if (finalOrders.isEmpty()) {
            warnings.add("No se encontraron pedidos con cantidades válidas en el texto. Verifica que incluya nombres y números.")
        }

        val effectiveNotes = summaryNotes.ifBlank {
            if (finalOrders.isNotEmpty()) {
                "${finalOrders.size} clientes detectados • ${finalOrders.sumOf { it.totalPieces }} piezas totales."
            } else {
                "Sin pedidos válidos detectados."
            }
        }

        return recalculateBatch(
            orders = finalOrders,
            orderedComidas = orderedComidas,
            summaryNotes = effectiveNotes,
            warnings = warnings,
            rawSourceText = rawSourceText
        )
    }

    private class MutableCustomerAccumulator(
        val id: String,
        val displayName: String,
        val quantities: LinkedHashMap<String, Long> = linkedMapOf(),
        val newComidas: MutableSet<String> = linkedSetOf(),
        val notes: MutableList<String> = mutableListOf()
    )

    private suspend fun collectStreamText(
        model: GenerativeModel,
        prompt: String
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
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
            val startIdx = trimmed.indexOf('{')
            val endIdx = trimmed.lastIndexOf('}')
            if (startIdx >= 0 && endIdx > startIdx) {
                JSONObject(trimmed.substring(startIdx, endIdx + 1))
            } else {
                throw firstErr
            }
        }
    }

    private fun matchComidaToCatalog(rawName: String, orderedComidas: List<String>): String? {
        val normInput = normalizeToken(rawName)
        if (normInput.isBlank()) return null

        orderedComidas.firstOrNull { normalizeToken(it) == normInput }?.let { return it }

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
        val mapped = canonicalAliases[normInput]
        if (mapped != null) {
            orderedComidas.firstOrNull { normalizeToken(it) == mapped }?.let { return it }
        }

        val singular = normInput.removeSuffix("s")
        orderedComidas.firstOrNull {
            val target = normalizeToken(it)
            target.removeSuffix("s") == singular && singular.length >= 4
        }?.let { return it }

        return null
    }

    private fun cleanCustomerName(raw: String): String {
        return raw.trim()
            .replace(Regex("\\s+"), " ")
            .split(" ")
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            }
            .take(40)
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
        Log.e(TAG, "WhatsApp orders text parse failed: $rawMsg", error)
        return when {
            error is IllegalArgumentException -> rawMsg
            error is TimeoutCancellationException ->
                "El análisis tardó demasiado. Revisa tu conexión e intenta de nuevo."
            error is QuotaExceededException || rawMsg.contains("429") ->
                "El servicio de IA está ocupado en este momento. Espera unos segundos y reintenta."
            rawMsg.contains("403") || rawMsg.contains("App Check", ignoreCase = true) -> {
                val compact = rawMsg.replace(Regex("\\s+"), " ").take(180)
                "No se pudo verificar el acceso al servicio de IA (App Check • $activeAppCheckDiagnosticMode). Detalle: $compact"
            }
            rawMsg.contains("Unable to resolve host", ignoreCase = true) ||
                rawMsg.contains("network", ignoreCase = true) ||
                rawMsg.contains("offline", ignoreCase = true) ->
                "Se requiere conexión a internet para analizar con IA. Puedes usar 'Formato directo (sin IA)'."
            rawMsg.isNotBlank() ->
                "No se pudieron analizar los pedidos: $rawMsg"
            else ->
                "Ocurrió un error al analizar el mensaje. Intenta de nuevo."
        }
    }
}
