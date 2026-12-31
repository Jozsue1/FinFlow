package com.example.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.TransactionType
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.RecurringExpensePattern
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.Normalizer
import java.util.Locale

import com.example.data.model.PaymentStatus
import java.util.Calendar

/**
 * Result of parsing a spoken or typed expense note (e.g. "4 de leche", "2 kilos de queso",
 * "Pagué 300 de gasolina", "$200 de queso").
 */
data class ParsedVoiceExpense(
    val rawTranscript: String,
    val reason: String,
    val amount: Double,
    val category: String,
    val matchedKeyword: String = "",
    val paymentStatus: PaymentStatus = PaymentStatus.PAID,
    val dateMillis: Long = System.currentTimeMillis(),
    val matchedProduct: InvestmentProduct? = null,
    val quantity: Double = 0.0,
    val unit: String = "",
    val unitPrice: Double = 0.0,
    val isQuantityBased: Boolean = false,
    val calculationSummary: String = ""
)

/**
 * Deterministic natural-language recognizer and amount/quantity extractor for Mexican Spanish voice
 * expense notes matching the Quick Commands ("Registros Rápidos") business logic:
 * - Recognizes catalog products (whole-word, longest match first so "queso" never matches "requesón").
 * - Distinguishes unit quantities ("4 de leche", "2 kilos de manteca", "uno punto cinco de queso",
 *   "medio kilo de chorizo") from direct monetary amounts ("$200 de queso", "300 pesos de gasolina",
 *   "350 de prensado").
 * - Multiplies quantity × pricePerUnit for unit quantities, or converts monetary amount ÷ pricePerUnit
 *   rounded strictly to at most 2 decimal digits (e.g. 1.45 kg).
 * - Defaults catalog/investment purchases to PENDING unless explicit paid markers ("pagué", "pagado",
 *   "efectivo") are spoken, mirroring Registros Rápidos.
 */
object VoiceExpenseParser {

    private val NUMBER_REGEX = Regex("""(?:\$\s*)?(\d{1,3}(?:,\d{3})+|\d+)(?:\.(\d{1,3}))?""")

    private val CURRENCY_MARKER_REGEX = Regex(
        """(?i)(?:\$|(?:\b(?:pesos|peso|pesitos|mxn|varos|varo)\b))"""
    )

    private val EXPLICIT_UNIT_REGEX = Regex(
        """(?i)\b(kilogramos|kilogramo|kilos|kilo|kg|gramos|gramo|gr|litros|litro|lts|lt|bultos|bulto|costales|costal|paquetes|paquete|paq|cajas|caja|piezas|pieza|pzas|pza|unidades|unidad|bolsas|bolsa)\b"""
    )

    private val ATTACHED_UNIT_NUMBER_REGEX = Regex(
        """(?i)\b(\d+(?:\.\d{1,3})?)\s*(kg|kilos?|kilogramos?|g|gr|gramos?|l|lt|lts|litros?|pza|pzas|piezas?|bultos?|costales?|paquetes?|cajas?|bolsas?|unidades?)\b"""
    )

    private val SPANISH_UNITS = mapOf(
        "un" to 1.0, "uno" to 1.0, "una" to 1.0,
        "dos" to 2.0, "tres" to 3.0, "cuatro" to 4.0, "cinco" to 5.0,
        "seis" to 6.0, "siete" to 7.0, "ocho" to 8.0, "nueve" to 9.0,
        "diez" to 10.0, "once" to 11.0, "doce" to 12.0, "trece" to 13.0,
        "catorce" to 14.0, "quince" to 15.0, "dieciseis" to 16.0,
        "diecisiete" to 17.0, "dieciocho" to 18.0, "diecinueve" to 19.0,
        "veinte" to 20.0, "veintiuno" to 21.0, "veintidos" to 22.0,
        "veintitres" to 23.0, "veinticuatro" to 24.0, "veinticinco" to 25.0,
        "veintiseis" to 26.0, "veintisiete" to 27.0, "veintiocho" to 28.0,
        "veintinueve" to 29.0,
        "treinta" to 30.0, "cuarenta" to 40.0, "cincuenta" to 50.0,
        "sesenta" to 60.0, "setenta" to 70.0, "ochenta" to 80.0, "noventa" to 90.0,
        "cien" to 100.0, "ciento" to 100.0, "doscientos" to 200.0,
        "trescientos" to 300.0, "cuatrocientos" to 400.0, "quinientos" to 500.0,
        "seiscientos" to 600.0, "setecientos" to 700.0, "ochocientos" to 800.0,
        "novecientos" to 900.0
    )

    private val FOOD_KEYWORDS = listOf(
        "gorditas", "gordita", "comida", "almuerzo", "desayuno", "cena", "tacos", "taco",
        "tortillas", "tortilla", "lonche", "refresco", "coca", "agua", "cafe", "pan",
        "restaurante", "antojitos", "comida rapida", "super", "despensa", "verdura",
        "fruta", "carne", "pollo", "queso", "huevo", "leche", "salsa", "frijoles", "alimento",
        "oxxo", "tienda", "hielo"
    )

    private val TRANSPORT_KEYWORDS = listOf(
        "gasolina", "gasolinera", "gasilna", "diesel", "uber", "didi", "taxi", "camion",
        "autobus", "pasaje", "flete", "envio", "transporte", "moto"
    )

    private val VEHICLE_KEYWORDS = listOf(
        "autolavado", "auto lavado", "lavado", "carwash", "car wash", "encerado", "pulido",
        "aspirado", "llanta", "llantas", "aceite", "mecanico", "taller", "vulcanizadora",
        "talacheria", "ponchadura", "alineacion", "balanceo", "frenos", "balatas", "afinacion",
        "refaccion", "refacciones", "verificacion", "tenencia", "refrendo", "placas",
        "caseta", "casetas", "peaje", "estacionamiento", "parquimetro", "aveo", "carro", "auto", "vehiculo"
    )

    private val INVESTMENT_KEYWORDS = listOf(
        "harina", "manteca", "maiz", "masa", "frijol", "chicharron", "guiso", "bolsa",
        "bolsas", "papel", "aluminio", "insumos", "insumo", "materia prima", "inversion",
        "proveedor", "bulto", "costal", "kilo", "kilos", "kg", "paquete", "caja",
        "gas", "tanque", "prensado", "chorizo", "requeson", "servilletas", "charolas", "vasos"
    )

    private val PAYROLL_KEYWORDS = listOf(
        "nomina", "sueldo", "salario", "raya", "adelanto", "empleado", "ayudante", "trabajador"
    )

    private val SERVICES_KEYWORDS = listOf(
        "luz", "cfe", "recibo", "internet", "telefono", "renta", "local", "agua potable",
        "mantenimiento", "limpieza", "servicio", "servicios", "basura", "celular", "recarga", "saldo"
    )

    private val PENDING_MARKERS = listOf(
        "pendiente", "debo", "fiado", "por pagar", "sin pagar", "credito", "a cuenta"
    )

    private val EXPLICIT_PAID_MARKERS = listOf(
        "pague", "pagado", "pagada", "ya pague", "ya lo pague",
        "efectivo", "en efectivo", "liquidado", "liquidada", "saldado", "contado"
    )

    private val ASSISTANT_WRAPPER_REGEX = Regex(
        """(?i)(?:^\s*(?:hey\s+google|ok\s+google|reproduce|reproducir|pon|poner|ponme|escucha|escuchar|busca|buscar|toca|tocar|abre|abrir|anota|anotar|registra|registrar|agrega|agregar|guarda|guardar|apunta|apuntar)\b\s*|\s*\b(?:en\s+)?fin\s*flow\b\s*$)"""
    )

    private val FILLER_TOKENS_REGEX = Regex(
        """(?i)\b(pague|pagué|pago|pagar|pagado|pagada|gaste|gasté|gasto|compre|compré|compra|comprar|debo|deber|registrar|registra|registro|anota|anotar|agrega|agregar|guarda|guardar|apunta|apuntar|mete|meter|pon|poner|ponme|reproduce|reproducir|escucha|escuchar|busca|buscar|finflow|heche|eche|eché|cargue|cargué|le|me|se|ya|lo|un|una|unos|unas|el|la|los|las|del|al|de|en|por|con|para|pesos|peso|pesitos|mxn|varos|varo|hoy|ayer|antier|anteayer|pendiente|fiado|efectivo|tarjeta|liquidado|contado|medio|media|cuarto|punto)\b"""
    )

    private val CLAUSE_NON_CONCEPT_WORDS = setOf(
        "de", "del", "en", "por", "para", "con", "a", "al", "el", "la", "los", "las",
        "un", "una", "unos", "unas", "y", "e", "o",
        "pesos", "peso", "pesitos", "mxn", "varos", "varo",
        "kg", "kilo", "kilos", "kilogramo", "kilogramos",
        "g", "gr", "gramo", "gramos",
        "l", "lt", "lts", "litro", "litros",
        "pza", "pzas", "pieza", "piezas",
        "bulto", "bultos", "costal", "costales",
        "paq", "paquete", "paquetes", "caja", "cajas",
        "bolsa", "bolsas", "unidad", "unidades",
        "pague", "pago", "pagar", "pagado", "pagada", "gaste", "gasto",
        "compre", "compra", "debo", "pendiente", "fiado", "efectivo", "contado",
        "liquidado", "hoy", "ayer", "antier", "anteayer",
        "medio", "media", "cuarto", "punto", "mas", "tambien", "ademas",
        "anota", "anotar", "registra", "registrar", "agrega", "agregar",
        "guarda", "guardar", "pon", "ponme", "reproduce", "finflow"
    )

    private val COMPOUND_NUMBER_Y_REGEX = Regex(
        """(?i)\b(treinta|cuarenta|cincuenta|sesenta|setenta|ochenta|noventa|\d+(?:\.\d+)?|un|uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|diez|kilo|kilos|kg|litro|litros|lt|lts|bulto|bultos|costal|costales|paquete|paquetes|caja|cajas|pieza|piezas|bolsa|bolsas)\s+y\s+(uno|una|dos|tres|cuatro|cinco|seis|siete|ocho|nueve|medio|media|cuarto)\b"""
    )

    fun normalizeForMatch(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale("es", "MX")), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }

    /**
     * Parses Spanish number words including compound amounts ("trescientos cincuenta",
     * "mil doscientos"), decimals ("uno punto cinco", "dos punto veinticinco"), and halves
     * ("medio kilo", "dos y medio", "un kilo y medio").
     */
    private fun extractSpanishWordAmount(normalizedInput: String): Pair<Double, List<String>> {
        // Handle "medio"/"media" standalone before a unit or product (e.g. "medio kilo de queso", "media caja")
        val halfStandaloneRegex = Regex("""\b(medio|media)\b""")
        val quarterStandaloneRegex = Regex("""\b(?:un\s+)?cuarto\b""")

        val tokens = normalizedInput.split(Regex("\\s+"))
        var total = 0.0
        var current = 0.0
        val matchedTokens = mutableListOf<String>()
        var readingDecimal = false
        var decimalStr = ""

        var idx = 0
        while (idx < tokens.size) {
            val rawToken = tokens[idx]
            val clean = rawToken.replace(Regex("[^a-z]"), "")
            idx++
            if (clean.isBlank()) continue

            if (readingDecimal) {
                val decVal = SPANISH_UNITS[clean]
                if (decVal != null) {
                    decimalStr += decVal.toInt().toString()
                    matchedTokens.add(rawToken)
                    continue
                } else {
                    readingDecimal = false
                    break
                }
            }

            if (clean == "punto" && matchedTokens.isNotEmpty()) {
                readingDecimal = true
                matchedTokens.add(rawToken)
                continue
            }

            if (clean == "y" && matchedTokens.isNotEmpty()) {
                val nextClean = tokens.getOrNull(idx)?.replace(Regex("[^a-z]"), "").orEmpty()
                if (nextClean == "medio" || nextClean == "media") {
                    current += 0.5
                    matchedTokens.add(rawToken)
                    matchedTokens.add(tokens[idx])
                    idx++
                    break
                }
                if (nextClean == "cuarto") {
                    current += 0.25
                    matchedTokens.add(rawToken)
                    matchedTokens.add(tokens[idx])
                    idx++
                    break
                }
                continue
            }

            if ((clean == "medio" || clean == "media") && matchedTokens.isEmpty()) {
                current = 0.5
                matchedTokens.add(rawToken)
                break
            }

            if (clean == "mil") {
                val multiplier = if (current > 0.0) current else 1.0
                total += multiplier * 1000.0
                current = 0.0
                matchedTokens.add(rawToken)
                continue
            }

            val unitVal = SPANISH_UNITS[clean]
            if (unitVal != null) {
                current += unitVal
                matchedTokens.add(rawToken)
            } else if (matchedTokens.isNotEmpty()) {
                // Allow "<unidad> y medio" pattern like "un kilo y medio"
                val nextClean = tokens.getOrNull(idx)?.replace(Regex("[^a-z]"), "").orEmpty()
                val nextNextClean = tokens.getOrNull(idx + 1)?.replace(Regex("[^a-z]"), "").orEmpty()
                if (EXPLICIT_UNIT_REGEX.matches(clean) && nextClean == "y" && (nextNextClean == "medio" || nextNextClean == "media")) {
                    current += 0.5
                    matchedTokens.add(tokens[idx])
                    matchedTokens.add(tokens[idx + 1])
                }
                break
            }
        }

        var finalAmount = total + current
        if (decimalStr.isNotEmpty()) {
            val decFraction = "0.$decimalStr".toDoubleOrNull() ?: 0.0
            finalAmount += decFraction
        }

        if (finalAmount <= 0.0) {
            if (halfStandaloneRegex.containsMatchIn(normalizedInput)) {
                return 0.5 to listOf("medio")
            }
            if (quarterStandaloneRegex.containsMatchIn(normalizedInput)) {
                return 0.25 to listOf("cuarto")
            }
        }

        return roundQuantity2Decimals(finalAmount) to matchedTokens
    }

    private fun hasWholeWordOrPhrase(haystack: String, needle: String): Boolean {
        if (needle.isBlank()) return false
        val escaped = Regex.escape(needle)
        return Regex("""(?:^|\s)$escaped(?:\s|$)""").containsMatchIn(haystack)
    }

    private fun findBestMatchingProduct(
        normalizedSearchSpace: String,
        investmentProducts: List<InvestmentProduct>
    ): InvestmentProduct? {
        val sorted = investmentProducts.sortedByDescending { it.name.length }
        // Pass 1: exact whole-word/phrase match (longest first so "requesón" beats "queso" and never collides)
        sorted.firstOrNull { prod ->
            val normProd = normalizeForMatch(prod.name)
            normProd.isNotBlank() && hasWholeWordOrPhrase(normalizedSearchSpace, normProd)
        }?.let { return it }

        // Pass 2: simple singular/plural variation for products >= 4 chars (e.g. "huevo" <-> "huevos")
        return sorted.firstOrNull { prod ->
            val normProd = normalizeForMatch(prod.name)
            if (normProd.length < 4) return@firstOrNull false
            val altPlural = if (normProd.endsWith("s")) normProd.dropLast(1) else "${normProd}s"
            altPlural.length >= 4 && hasWholeWordOrPhrase(normalizedSearchSpace, altPlural)
        }
    }

    fun parse(
        rawTranscript: String,
        customCategories: List<LedgerCategory> = emptyList(),
        investmentProducts: List<InvestmentProduct> = emptyList(),
        recurringPatterns: List<RecurringExpensePattern> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): ParsedVoiceExpense {
        var cleanedInput = rawTranscript.trim()
        repeat(2) {
            cleanedInput = cleanedInput.replace(ASSISTANT_WRAPPER_REGEX, " ").trim()
        }
        if (cleanedInput.isBlank()) {
            return ParsedVoiceExpense(
                rawTranscript = "",
                reason = "",
                amount = 0.0,
                category = "Transporte",
                paymentStatus = PaymentStatus.PAID,
                dateMillis = nowMillis
            )
        }

        val normalizedInput = normalizeForMatch(cleanedInput)

        // 0. Detect relative date ("ayer" / "antier")
        val resolvedDateMillis = when {
            hasWholeWordOrPhrase(normalizedInput, "antier") ||
                hasWholeWordOrPhrase(normalizedInput, "anteayer") -> {
                Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -2)
                }.timeInMillis
            }
            hasWholeWordOrPhrase(normalizedInput, "ayer") -> {
                Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -1)
                }.timeInMillis
            }
            else -> nowMillis
        }

        // 1. Detect currency markers and explicit measurement units
        val hasCurrencyMarker = CURRENCY_MARKER_REGEX.containsMatchIn(normalizedInput)
        val attachedUnitMatch = ATTACHED_UNIT_NUMBER_REGEX.find(normalizedInput)
        val explicitUnitRaw = attachedUnitMatch?.groupValues?.getOrNull(2)?.trim()?.ifBlank { null }
            ?: EXPLICIT_UNIT_REGEX.find(normalizedInput)?.groupValues?.getOrNull(1)?.trim()?.ifBlank { null }

        // 2. Extract spoken/numeric value (prefer explicit currency number if present, else unit-attached number, else first number/Spanish word)
        var extractedNumber = 0.0
        var matchedNumberToken = ""
        var matchedWordTokens: List<String> = emptyList()

        val regexMatches = NUMBER_REGEX.findAll(cleanedInput).toList()
        if (regexMatches.isNotEmpty()) {
            val pesosMatch = Regex(
                """(?:\$\s*)?(\d{1,3}(?:,\d{3})+|\d+)(?:\.(\d{1,3}))?\s*(?:pesos|peso|pesitos|mxn|varos|varo)\b""",
                RegexOption.IGNORE_CASE
            ).find(cleanedInput)
            val chosenRaw = pesosMatch?.value
                ?.replace(Regex("""(?i)\s*(?:pesos|peso|pesitos|mxn|varos|varo)\b"""), "")
                ?.trim()
                ?: attachedUnitMatch?.groupValues?.getOrNull(1)?.trim()
                ?: regexMatches.first().value
            val rawNum = chosenRaw.replace("$", "").replace(",", "").trim()
            extractedNumber = rawNum.toDoubleOrNull() ?: 0.0
            matchedNumberToken = chosenRaw

            // Handle hybrid "2 kilos y medio" / "1 y medio"
            if (Regex("""\b${Regex.escape(rawNum)}\b(?:\s+[a-z]+)?\s+y\s+(?:medio|media)\b""").containsMatchIn(normalizedInput)) {
                extractedNumber += 0.5
            } else if (Regex("""\b${Regex.escape(rawNum)}\b(?:\s+[a-z]+)?\s+y\s+cuarto\b""").containsMatchIn(normalizedInput)) {
                extractedNumber += 0.25
            }
        } else {
            val (wordAmount, wordTokens) = extractSpanishWordAmount(normalizedInput)
            if (wordAmount > 0.0) {
                extractedNumber = wordAmount
                matchedWordTokens = wordTokens
            }
        }

        // Handle "kilo y medio de queso" (implicit 1.5 when no leading number)
        if (extractedNumber <= 0.0 && explicitUnitRaw != null &&
            Regex("""\b${Regex.escape(explicitUnitRaw)}\s+y\s+(?:medio|media)\b""").containsMatchIn(normalizedInput)
        ) {
            extractedNumber = 1.5
        } else if (extractedNumber <= 0.0 && explicitUnitRaw != null &&
            Regex("""(?:^|\s)${Regex.escape(explicitUnitRaw)}\s+de\b""").containsMatchIn(normalizedInput)
        ) {
            // e.g. "litro de leche" / "kilo de queso" -> 1.0
            extractedNumber = 1.0
        }

        // 3. Extract clean concept/reason by removing the number, unit token, and filler words
        var concept = cleanedInput
        if (matchedNumberToken.isNotBlank()) {
            val idx = concept.indexOf(matchedNumberToken, ignoreCase = true)
            if (idx >= 0) {
                concept = concept.removeRange(idx, idx + matchedNumberToken.length)
            }
        } else if (matchedWordTokens.isNotEmpty()) {
            matchedWordTokens.forEach { token ->
                concept = concept.replace(Regex("""(?i)\b${Regex.escape(token)}\b"""), " ")
            }
        }
        concept = concept
            .replace(EXPLICIT_UNIT_REGEX, " ")
            .replace(FILLER_TOKENS_REGEX, " ")
            .replace("$", " ")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', ',', '.', '-', ':', ';', '¡', '!', '¿', '?')

        // Fix common speech/typo slip for "gasilna" -> "Gasolina"
        if (normalizeForMatch(concept) == "gasilna") {
            concept = "Gasolina"
        }

        var baseConceptName = if (concept.isNotBlank()) {
            concept.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale("es", "MX")) else it.toString() }
        } else {
            "Gasto por voz"
        }

        // 4. Automatic Category & Product Recognition (exact whole-word matching, longest product name first)
        val normalizedSearchSpace = normalizeForMatch("$baseConceptName $cleanedInput")
        var detectedCategory = "Otros"
        var matchedKeyword = ""
        val matchedProductObj = findBestMatchingProduct(normalizedSearchSpace, investmentProducts)

        val vehicleHit = VEHICLE_KEYWORDS.firstOrNull { kw -> hasWholeWordOrPhrase(normalizedSearchSpace, kw) }
        val transportHit = TRANSPORT_KEYWORDS.firstOrNull { kw -> hasWholeWordOrPhrase(normalizedSearchSpace, kw) }
        val foodHit = FOOD_KEYWORDS.firstOrNull { kw -> hasWholeWordOrPhrase(normalizedSearchSpace, kw) }
        val investmentHit = INVESTMENT_KEYWORDS.firstOrNull { kw -> hasWholeWordOrPhrase(normalizedSearchSpace, kw) }
        val payrollHit = PAYROLL_KEYWORDS.firstOrNull { kw -> hasWholeWordOrPhrase(normalizedSearchSpace, kw) }
        val serviceHit = SERVICES_KEYWORDS.firstOrNull { kw -> hasWholeWordOrPhrase(normalizedSearchSpace, kw) }
        val isOperationalExpense = vehicleHit != null || transportHit != null || payrollHit != null || serviceHit != null

        if (matchedProductObj != null) {
            detectedCategory = matchedProductObj.category.ifBlank { "Inversión" }
            matchedKeyword = matchedProductObj.name
            baseConceptName = matchedProductObj.name
        }

        // 4b. Check existing recurring patterns if no catalog product matched
        var matchedPatternObj: RecurringExpensePattern? = null
        if (matchedKeyword.isBlank()) {
            matchedPatternObj = recurringPatterns
                .sortedByDescending { it.reason.length }
                .firstOrNull { pattern ->
                    val normPattern = normalizeForMatch(pattern.reason)
                    normPattern.isNotBlank() && hasWholeWordOrPhrase(normalizedSearchSpace, normPattern)
                }
            if (matchedPatternObj != null) {
                detectedCategory = matchedPatternObj.category.ifBlank { "Inversión" }
                matchedKeyword = matchedPatternObj.reason
            }
        }

        // 4c. Check user custom categories by name
        if (matchedKeyword.isBlank()) {
            val customExpenseCats = customCategories.filter { it.type == TransactionType.EXPENSE.name }
            val matchedCustomCat = customExpenseCats.firstOrNull { cat ->
                val normCat = normalizeForMatch(cat.name)
                normCat.isNotBlank() && hasWholeWordOrPhrase(normalizedSearchSpace, normCat)
            }
            if (matchedCustomCat != null) {
                detectedCategory = matchedCustomCat.name
                matchedKeyword = matchedCustomCat.name
            }
        }

        // 4d. Built-in keyword dictionaries
        if (matchedKeyword.isBlank()) {
            when {
                vehicleHit != null -> {
                    detectedCategory = "Vehículo"
                    matchedKeyword = vehicleHit
                }
                transportHit != null -> {
                    detectedCategory = "Transporte"
                    matchedKeyword = if (transportHit == "gasilna") "gasolina" else transportHit
                }
                investmentHit != null -> {
                    detectedCategory = "Inversión"
                    matchedKeyword = investmentHit
                }
                foodHit != null -> {
                    detectedCategory = "Alimentos"
                    matchedKeyword = foodHit
                }
                payrollHit != null -> {
                    val hasPayrollCat = customCategories.any {
                        it.type == TransactionType.EXPENSE.name && normalizeForMatch(it.name) == "nomina"
                    }
                    detectedCategory = if (hasPayrollCat) "Nómina" else "Inversión"
                    matchedKeyword = payrollHit
                }
                serviceHit != null -> {
                    val matchedServiceCat = customCategories.firstOrNull {
                        it.type == TransactionType.EXPENSE.name &&
                            normalizeForMatch(it.name).contains("servicio")
                    }
                    detectedCategory = matchedServiceCat?.name ?: "Servicios"
                    matchedKeyword = serviceHit
                }
                else -> {
                    detectedCategory = "Inversión"
                }
            }
        }

        // 5. Determine whether the spoken number is a UNIT QUANTITY or a DIRECT MONETARY AMOUNT
        //    (matches WhatsAppCommandProcessor / Registros Rápidos business rules)
        val hasUnitPricedProduct = matchedProductObj != null &&
            !matchedProductObj.isFreeSale &&
            matchedProductObj.pricePerUnit > 0.0

        val isQuantityBased = when {
            matchedProductObj?.isFreeSale == true -> false
            matchedProductObj != null && matchedProductObj.pricePerUnit <= 0.0 -> false
            !explicitUnitRaw.isNullOrBlank() && hasUnitPricedProduct -> true
            hasCurrencyMarker -> false
            isOperationalExpense && matchedProductObj == null -> false
            extractedNumber > 0.0 && extractedNumber <= 30.0 && hasUnitPricedProduct -> true
            else -> false
        }

        // 6. Compute final monetary amount, 2-decimal unit quantity, clean reason, and calculation summary
        var finalAmount = 0.0
        var finalQuantity = 0.0
        var finalUnit = ""
        var finalUnitPrice = 0.0
        var finalReason = baseConceptName
        var calculationSummary = ""

        if (isQuantityBased && matchedProductObj != null) {
            var resolvedQty = extractedNumber
            var effectiveUnitKey = normalizeProductUnitKey(matchedProductObj.unit)

            // Smart grams -> kg conversion when user dictates e.g. "500 gramos de queso" for a kg product
            val spokenUnitLower = explicitUnitRaw?.lowercase(Locale("es", "MX")).orEmpty()
            val spokenIsGrams = spokenUnitLower in setOf("g", "gr", "gramo", "gramos")
            if (spokenIsGrams && effectiveUnitKey == "kg") {
                resolvedQty = extractedNumber / 1000.0
            } else if (!explicitUnitRaw.isNullOrBlank() && effectiveUnitKey.isBlank()) {
                effectiveUnitKey = normalizeProductUnitKey(explicitUnitRaw)
            }

            finalQuantity = roundQuantity2Decimals(resolvedQty)
            finalUnitPrice = matchedProductObj.pricePerUnit
            finalAmount = roundQuantity2Decimals(finalQuantity * finalUnitPrice)
            finalUnit = translateUnitToSpanish(effectiveUnitKey, 1.0)
            val qtyStr = formatQuantityMax2Decimals(finalQuantity)
            val unitPlural = translateUnitToSpanish(effectiveUnitKey, finalQuantity)
            finalReason = "${matchedProductObj.name} ($qtyStr $unitPlural)"
            calculationSummary = "$qtyStr $unitPlural × $${LedgerViewModel.formatAmount(finalUnitPrice)}/$finalUnit"
        } else {
            // Direct monetary amount (e.g. "Pagué 300 de gasolina", "$200 de queso", "350 de prensado")
            finalAmount = when {
                extractedNumber > 0.0 -> roundQuantity2Decimals(extractedNumber)
                matchedProductObj != null && matchedProductObj.pricePerUnit > 0.0 -> roundQuantity2Decimals(matchedProductObj.pricePerUnit)
                matchedPatternObj != null && matchedPatternObj.suggestedAmount > 0.0 -> roundQuantity2Decimals(matchedPatternObj.suggestedAmount)
                else -> 0.0
            }

            if (matchedProductObj != null) {
                if (matchedProductObj.isFreeSale) {
                    finalQuantity = 1.0
                    finalUnit = "venta_libre"
                    finalUnitPrice = finalAmount
                    finalReason = matchedProductObj.name
                    calculationSummary = "Venta libre • $${LedgerViewModel.formatAmount(finalAmount)}"
                } else if (matchedProductObj.pricePerUnit > 0.0 && finalAmount > 0.0) {
                    // Convert monetary amount to product unit strictly capped at 2 decimal digits (e.g. 1.45 kg)
                    val convertedQty = roundQuantity2Decimals(finalAmount / matchedProductObj.pricePerUnit)
                    finalQuantity = convertedQty
                    finalUnitPrice = matchedProductObj.pricePerUnit
                    finalUnit = translateUnitToSpanish(matchedProductObj.unit, 1.0)
                    val qtyStr = formatQuantityMax2Decimals(convertedQty)
                    val unitPlural = translateUnitToSpanish(matchedProductObj.unit, convertedQty)
                    finalReason = "${matchedProductObj.name} ($qtyStr $unitPlural)"
                    calculationSummary = "$qtyStr $unitPlural • $${LedgerViewModel.formatAmount(finalUnitPrice)}/$finalUnit"
                } else {
                    finalReason = matchedProductObj.name
                }
            }
        }

        // 7. Determine Payment Status (mirroring Registros Rápidos):
        //    - Explicit pending ("pendiente", "debo", "fiado") -> PENDING
        //    - Explicit paid ("pagué", "pagado", "efectivo") -> PAID
        //    - Otherwise: catalog products / Inversión default to PENDING; operational expenses default to PAID
        val hasExplicitPending = PENDING_MARKERS.any { marker -> hasWholeWordOrPhrase(normalizedInput, marker) }
        val hasExplicitPaid = EXPLICIT_PAID_MARKERS.any { marker -> hasWholeWordOrPhrase(normalizedInput, marker) }
        val isInvestmentOrCatalog = matchedProductObj != null ||
            detectedCategory.equals("Inversión", ignoreCase = true) ||
            detectedCategory.equals("Inversion", ignoreCase = true)

        val paymentStatus = when {
            hasExplicitPending -> PaymentStatus.PENDING
            hasExplicitPaid -> PaymentStatus.PAID
            isInvestmentOrCatalog -> PaymentStatus.PENDING
            else -> PaymentStatus.PAID
        }

        return ParsedVoiceExpense(
            rawTranscript = cleanedInput,
            reason = finalReason,
            amount = finalAmount,
            category = detectedCategory,
            matchedKeyword = matchedKeyword,
            paymentStatus = paymentStatus,
            dateMillis = resolvedDateMillis,
            matchedProduct = matchedProductObj,
            quantity = finalQuantity,
            unit = finalUnit,
            unitPrice = finalUnitPrice,
            isQuantityBased = isQuantityBased,
            calculationSummary = calculationSummary
        )
    }

    private fun isNumericOrWordNumberToken(rawToken: String): Boolean {
        val trimmed = rawToken.trim(',', '.', ';', ':', '¡', '!', '¿', '?')
        if (trimmed.isBlank()) return false
        val strippedDollar = trimmed.removePrefix("$")
        if (strippedDollar.isNotEmpty() && strippedDollar.first().isDigit()) return true
        val norm = normalizeForMatch(trimmed).replace(Regex("[^a-z]"), "")
        if (norm.isBlank()) return false
        return norm in SPANISH_UNITS || norm == "mil" || norm == "medio" || norm == "media" || norm == "cuarto"
    }

    private fun clauseHasAnyNumber(clause: String): Boolean {
        if (NUMBER_REGEX.containsMatchIn(clause)) return true
        return clause.split(Regex("\\s+")).any { isNumericOrWordNumberToken(it) }
    }

    private fun isConceptToken(rawToken: String): Boolean {
        if (isNumericOrWordNumberToken(rawToken)) return false
        val norm = normalizeForMatch(rawToken).replace(Regex("[^a-z]"), "")
        if (norm.length < 2) return false
        return norm !in CLAUSE_NON_CONCEPT_WORDS
    }

    /**
     * Splits a continuous spoken expense phrase (with or without commas) into individual atomic expense clauses.
     * Examples:
     * - "300 de prensado 4.5 de leche y 2 kg de manteca" -> ["300 de prensado", "4.5 de leche", "2 kg de manteca"]
     * - "2 kilos y medio de queso y 4 de leche" -> ["2 kilos y medio de queso", "4 de leche"]
     * - "prensado 300 leche 4.5 manteca 2 kg" -> ["prensado 300", "leche 4.5", "manteca 2 kg"]
     * - "una coca de 25" -> ["una coca de 25"] (kept intact!)
     */
    fun splitExpenseClauses(rawTranscript: String): List<String> {
        var cleaned = rawTranscript.trim()
        repeat(3) {
            cleaned = cleaned.replace(ASSISTANT_WRAPPER_REGEX, " ").trim()
        }
        if (cleaned.isBlank()) return emptyList()

        // 1. Temporarily protect compound Spanish numbers using "y" (e.g. "2 y medio", "treinta y cinco", "un kilo y medio")
        val sentinel = "__YNUM__"
        var protectedText = cleaned
        repeat(3) {
            protectedText = protectedText.replace(COMPOUND_NUMBER_Y_REGEX) { match ->
                "${match.groupValues[1]} $sentinel ${match.groupValues[2]}"
            }
        }

        // 2. Split on explicit list separators (newlines, semicolons, non-thousands commas, "también", "además")
        val primaryParts = protectedText
            .split(Regex("""(?i)(?:\r?\n|;|,(?!\d{3}\b)|\s+(?:tambi[eé]n|adem[aá]s)\s+)"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }

        // 3. Split each part on conjunctions " y " / " e " when both sides contain a number/quantity
        val conjunctionSplitParts = mutableListOf<String>()
        val conjRegex = Regex("""(?i)\s+(?:y|e)\s+""")
        for (part in primaryParts) {
            val pieces = part.split(conjRegex).map { it.trim() }.filter { it.isNotBlank() }
            if (pieces.size > 1) {
                val merged = mutableListOf<String>()
                for (piece in pieces) {
                    if (merged.isEmpty()) {
                        merged.add(piece)
                    } else if (clauseHasAnyNumber(merged.last()) && clauseHasAnyNumber(piece)) {
                        merged.add(piece)
                    } else {
                        merged[merged.lastIndex] = "${merged.last()} y $piece"
                    }
                }
                conjunctionSplitParts.addAll(merged)
            } else {
                conjunctionSplitParts.add(part)
            }
        }

        // 4. Split adjacent space-separated items (common in continuous speech without commas):
        //    e.g. "300 de prensado 4.5 de leche" or "prensado 300 leche 4.5"
        val finalClauses = mutableListOf<String>()
        val connectorBeforePrice = setOf("de", "por", "a", "en", "para", "del")

        for (part in conjunctionSplitParts) {
            val tokens = part.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.size < 3) {
                finalClauses.add(part.replace(sentinel, "y"))
                continue
            }

            val currentTokens = mutableListOf<String>()
            var hasNumber = false
            var hasConcept = false
            var conceptSeenBeforeNumber = false

            for (i in tokens.indices) {
                val token = tokens[i]
                val normToken = normalizeForMatch(token).replace(Regex("[^a-z0-9]"), "")
                val isSentinel = token == sentinel
                val isNum = !isSentinel && isNumericOrWordNumberToken(token)
                val isConcept = !isSentinel && isConceptToken(token)
                val prevNorm = currentTokens.lastOrNull()
                    ?.let { normalizeForMatch(it).replace(Regex("[^a-z]"), "") }
                    .orEmpty()

                val startsNewNumberFirstClause = isNum &&
                    hasNumber &&
                    hasConcept &&
                    prevNorm !in connectorBeforePrice &&
                    prevNorm != "y" &&
                    currentTokens.lastOrNull() != sentinel

                val hasNumberAhead = (i + 1 until tokens.size).any { idxAhead ->
                    tokens[idxAhead] != sentinel && isNumericOrWordNumberToken(tokens[idxAhead])
                }
                val startsNewProductFirstClause = isConcept &&
                    conceptSeenBeforeNumber &&
                    hasNumber &&
                    hasNumberAhead &&
                    prevNorm !in connectorBeforePrice

                if (startsNewNumberFirstClause || startsNewProductFirstClause) {
                    val flushed = currentTokens.joinToString(" ").replace(sentinel, "y").trim()
                    if (flushed.isNotBlank()) {
                        finalClauses.add(flushed)
                    }
                    currentTokens.clear()
                    hasNumber = false
                    hasConcept = false
                    conceptSeenBeforeNumber = false
                }

                currentTokens.add(token)
                if (isNum) {
                    hasNumber = true
                }
                if (isConcept) {
                    if (!hasNumber) {
                        conceptSeenBeforeNumber = true
                    }
                    hasConcept = true
                }
            }

            val remainder = currentTokens.joinToString(" ").replace(sentinel, "y").trim()
            if (remainder.isNotBlank()) {
                finalClauses.add(remainder)
            }
        }

        return finalClauses.filter { it.isNotBlank() }
    }

    /**
     * Parses one or multiple expenses from a single spoken phrase
     * (e.g. "300 de prensado 4.5 de leche y 2 kg de manteca").
     * Preserves global relative dates ("ayer", "antier") across all items when spoken once.
     */
    fun parseMultiple(
        rawTranscript: String,
        customCategories: List<LedgerCategory> = emptyList(),
        investmentProducts: List<InvestmentProduct> = emptyList(),
        recurringPatterns: List<RecurringExpensePattern> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<ParsedVoiceExpense> {
        val trimmed = rawTranscript.trim()
        if (trimmed.isBlank()) return emptyList()

        val normWhole = normalizeForMatch(trimmed)
        val globalDateMillis = when {
            hasWholeWordOrPhrase(normWhole, "antier") ||
                hasWholeWordOrPhrase(normWhole, "anteayer") -> {
                Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -2)
                }.timeInMillis
            }
            hasWholeWordOrPhrase(normWhole, "ayer") -> {
                Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -1)
                }.timeInMillis
            }
            else -> nowMillis
        }

        val clauses = splitExpenseClauses(trimmed)
        if (clauses.size <= 1) {
            val single = parse(
                rawTranscript = clauses.firstOrNull() ?: trimmed,
                customCategories = customCategories,
                investmentProducts = investmentProducts,
                recurringPatterns = recurringPatterns,
                nowMillis = nowMillis
            )
            return if (single.amount > 0.0) listOf(single) else emptyList()
        }

        val parsedItems = clauses.mapNotNull { clause ->
            val clauseNorm = normalizeForMatch(clause)
            val clauseHasOwnDate = hasWholeWordOrPhrase(clauseNorm, "ayer") ||
                hasWholeWordOrPhrase(clauseNorm, "antier") ||
                hasWholeWordOrPhrase(clauseNorm, "anteayer") ||
                hasWholeWordOrPhrase(clauseNorm, "hoy")
            val item = parse(
                rawTranscript = clause,
                customCategories = customCategories,
                investmentProducts = investmentProducts,
                recurringPatterns = recurringPatterns,
                nowMillis = if (clauseHasOwnDate) nowMillis else globalDateMillis
            )
            item.takeIf { it.amount > 0.0 }
        }

        if (parsedItems.isNotEmpty()) {
            return parsedItems
        }

        // Fallback to single parse if splitting yielded no valid amounts
        val fallback = parse(
            rawTranscript = trimmed,
            customCategories = customCategories,
            investmentProducts = investmentProducts,
            recurringPatterns = recurringPatterns,
            nowMillis = nowMillis
        )
        return if (fallback.amount > 0.0) listOf(fallback) else emptyList()
    }
}

/**
 * Interactive Voice Note Dialog that uses the device microphone (SpeechRecognizer + RecognizerIntent fallback)
 * to transcribe spoken expenses (e.g., "Gorditas 50 pesos"), automatically categorize them via keyword recognition,
 * and save the expense in one tap.
 */
@Composable
fun VoiceNoteExpenseDialog(
    customCategories: List<LedgerCategory>,
    investmentProducts: List<InvestmentProduct>,
    recurringPatterns: List<RecurringExpensePattern>,
    onDismiss: () -> Unit,
    onSaveExpense: (dateMillis: Long, category: String, reason: String, amount: Double, details: String) -> Unit
) {
    val context = LocalContext.current

    val availableCategories = remember(customCategories) {
        val core = listOf("Inversión", "Alimentos", "Transporte", "Vehículo", "Nómina", "Servicios")
        val userCats = customCategories
            .filter { it.type == TransactionType.EXPENSE.name }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
        (core + userCats).distinctBy { it.lowercase(Locale("es", "MX")) }
    }

    var transcriptText by rememberSaveable { mutableStateOf("") }
    var reasonText by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("Alimentos") }
    var matchedKeywordBadge by rememberSaveable { mutableStateOf("") }
    var calculationSummaryText by rememberSaveable { mutableStateOf("") }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }

    var isListening by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("Toca el micrófono y di por ejemplo: \"4 de leche\" o \"Gasolina 300\"") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun applyTranscript(newTranscript: String) {
        transcriptText = newTranscript
        val parsed = VoiceExpenseParser.parse(
            rawTranscript = newTranscript,
            customCategories = customCategories,
            investmentProducts = investmentProducts,
            recurringPatterns = recurringPatterns
        )
        reasonText = parsed.reason
        if (parsed.amount > 0.0) {
            amountText = formatQuantityMax2Decimals(parsed.amount)
        }
        selectedCategory = parsed.category
        matchedKeywordBadge = parsed.matchedKeyword
        calculationSummaryText = parsed.calculationSummary
        errorMessage = null
    }

    // Fallback Intent Launcher for devices without direct SpeechRecognizer service
    val speechIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                applyTranscript(spoken)
                statusMessage = "Nota transcrita y categorizada automáticamente"
            }
        } else {
            statusMessage = "Puedes dictar con el micrófono o escribir la nota abajo"
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else {
            null
        }
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                errorMessage = null
                statusMessage = "Escuchando... Di el gasto y el monto (ej. \"Gorditas 50 pesos\")"
            }

            override fun onBeginningOfSpeech() {
                isListening = true
            }

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                isListening = false
                statusMessage = "Procesando nota de voz..."
            }

            override fun onError(error: Int) {
                isListening = false
                statusMessage = "Toca el micrófono para dictar o edita el texto directamente"
            }

            override fun onResults(results: Bundle?) {
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val bestMatch = matches?.firstOrNull().orEmpty()
                if (bestMatch.isNotBlank()) {
                    applyTranscript(bestMatch)
                    statusMessage = "Nota transcrita y categorizada automáticamente"
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    applyTranscript(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }

        speechRecognizer?.setRecognitionListener(listener)

        onDispose {
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.destroy()
            }
        }
    }

    fun startVoiceCapture() {
        val recognitionIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di tu gasto, ej: Gorditas 50 pesos")
        }

        if (speechRecognizer != null) {
            runCatching {
                isListening = true
                speechRecognizer.startListening(recognitionIntent)
            }.onFailure {
                isListening = false
                runCatching { speechIntentLauncher.launch(recognitionIntent) }
            }
        } else {
            runCatching {
                speechIntentLauncher.launch(recognitionIntent)
            }.onFailure {
                isListening = false
                statusMessage = "Servicio de voz no disponible en este dispositivo. Escribe o usa un ejemplo rápido:"
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            isListening = false
            statusMessage = "Permiso de micrófono denegado. Puedes escribir tu nota de gasto abajo:"
        }
    }

    fun triggerMicrophone() {
        if (isListening) {
            runCatching { speechRecognizer?.stopListening() }
            isListening = false
            return
        }
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasAudioPermission) {
            startVoiceCapture()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Pulse animation while microphone is listening
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val micScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.14f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mic_scale_anim"
    )

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 540.dp,
        horizontalMargin = 14.dp,
        verticalMargin = 14.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("voice_note_expense_dialog"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Nota de Voz para Gasto",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Reconocimiento automático de categoría",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_voice_expense_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar"
                        )
                    }
                }

                // Microphone Hero Action Box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = if (isListening) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isListening) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp, horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(68.dp)
                                .scale(if (isListening) micScale else 1f)
                                .clip(CircleShape)
                                .clickable { triggerMicrophone() }
                                .testTag("voice_mic_record_button"),
                            shape = CircleShape,
                            color = if (isListening) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            shadowElevation = 6.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                    contentDescription = if (isListening) "Detener grabación" else "Iniciar nota de voz",
                                    tint = if (isListening) {
                                        MaterialTheme.colorScheme.onError
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    },
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        // Quick Voice Phrase Chips for 1-tap testing / quick dictation
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val samplePhrases = listOf(
                                "Gorditas 50 pesos",
                                "Gasolina 200 pesos",
                                "Harina 350 pesos",
                                "Refresco 35 pesos"
                            )
                            samplePhrases.forEachIndexed { idx, sample ->
                                FilterChip(
                                    selected = transcriptText.equals(sample, ignoreCase = true),
                                    onClick = { applyTranscript(sample) },
                                    label = {
                                        Text(
                                            text = "\"$sample\"",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    modifier = Modifier.testTag("voice_sample_chip_$idx")
                                )
                            }
                        }
                    }
                }

                // Editable Transcription Box (auto-parses on change)
                OutlinedTextField(
                    value = transcriptText,
                    onValueChange = { applyTranscript(it) },
                    label = { Text("Frase transcrita o dictada") },
                    placeholder = { Text("Ej. Gorditas 50 pesos") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (transcriptText.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    transcriptText = ""
                                    reasonText = ""
                                    amountText = ""
                                    matchedKeywordBadge = ""
                                }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar frase")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_transcript_input")
                )

                HorizontalDivider()

                // Auto-Categorized Result Fields
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Clasificación Automática",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (matchedKeywordBadge.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Clave: $matchedKeywordBadge",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Category Selector (Auto-selected by keyword recognition, user can also change)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedCategory,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Categoría detectada") },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Seleccionar categoría"
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { categoryDropdownExpanded = true }
                            .testTag("voice_category_selector")
                    )
                }

                if (categoryDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Categoría del gasto",
                        subtitle = "Clasificación automática por voz",
                        headerIcon = Icons.Default.Category,
                        accentColor = MaterialTheme.colorScheme.primary,
                        options = availableCategories.map { cat ->
                            PopupSelectorOption(
                                value = cat,
                                label = cat,
                                icon = resolveExpenseConceptIcon(cat, cat),
                                isSelected = cat == selectedCategory
                            )
                        },
                        onSelectOption = { cat ->
                            selectedCategory = cat
                            categoryDropdownExpanded = false
                        },
                        onDismiss = { categoryDropdownExpanded = false },
                        testTag = "voice_category_popup_dialog"
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = {
                            reasonText = it
                            errorMessage = null
                        },
                        label = { Text("Concepto") },
                        placeholder = { Text("Gorditas") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("voice_parsed_reason_input")
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            errorMessage = null
                        },
                        label = { Text("Monto ($)") },
                        placeholder = { Text("50") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("voice_parsed_amount_input")
                    )
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancelar")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val parsedAmount = amountText.replace(",", "").trim().toDoubleOrNull() ?: 0.0
                            val cleanReason = reasonText.trim()
                            if (cleanReason.isBlank()) {
                                errorMessage = "Indica el concepto del gasto (ej. Gorditas)"
                                return@Button
                            }
                            if (parsedAmount <= 0.0) {
                                errorMessage = "Indica un monto válido mayor a $0"
                                return@Button
                            }
                            val detailSummary = buildString {
                                if (calculationSummaryText.isNotBlank()) {
                                    append(calculationSummaryText)
                                    if (transcriptText.isNotBlank()) {
                                        append(" • Nota de voz: \"$transcriptText\"")
                                    }
                                } else if (transcriptText.isNotBlank()) {
                                    append("Nota de voz: \"$transcriptText\"")
                                } else {
                                    append("Registrado por nota de voz")
                                }
                            }
                            onSaveExpense(
                                System.currentTimeMillis(),
                                selectedCategory,
                                cleanReason,
                                parsedAmount,
                                detailSummary
                            )
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.testTag("save_voice_expense_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Guardar Gasto",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

